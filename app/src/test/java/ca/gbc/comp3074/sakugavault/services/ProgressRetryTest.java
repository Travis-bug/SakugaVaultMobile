package ca.gbc.comp3074.sakugavault.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.lifecycle.LiveData;
import androidx.work.ListenableWorker;

import org.junit.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.api.SakugaVaultApi;
import ca.gbc.comp3074.sakugavault.api.dto.CursorPagedResult;
import ca.gbc.comp3074.sakugavault.api.dto.UpsertWatchHistoryRequestDto;
import ca.gbc.comp3074.sakugavault.api.dto.WatchHistoryEntryDto;
import ca.gbc.comp3074.sakugavault.data.local.CachedHistoryDao;
import ca.gbc.comp3074.sakugavault.data.local.CachedHistoryEntry;
import ca.gbc.comp3074.sakugavault.services.watch.ProgressRetryScheduler;
import ca.gbc.comp3074.sakugavault.services.watch.ProgressSyncWorker;
import ca.gbc.comp3074.sakugavault.services.watch.WatchHistoryService;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.ResponseBody;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Unit tests for offline progress retry queueing and user-scoped worker preconditions. */
public class ProgressRetryTest {

    private static final Executor DIRECT = Runnable::run;

    @Test
    public void historySaveProgress_networkErrorUpdatesLocalCacheAndQueuesWork() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        historyDao.rows.add(cachedHistory("u1", "a1", "Frieren", 1, 10, 1440, false, "2026-12-01T10:00:00Z"));
        FakeScheduler scheduler = new FakeScheduler();
        ApiAnswers answers = new ApiAnswers().withSaveProgress(CallResult.networkFailure());

        WatchHistoryService service = new WatchHistoryService(
                proxyApi(answers), historyDao, scheduler, () -> "u1", DIRECT, DIRECT);

        service.saveProgress("a1", 2, 480, 1440, false);

        assertEquals(1, scheduler.queued.size());
        assertEquals("u1", scheduler.queued.get(0).userId);
        assertEquals("a1", scheduler.queued.get(0).request.animeId);
        assertEquals(2, scheduler.queued.get(0).request.episodeNumber);
        assertEquals(480, scheduler.queued.get(0).request.positionSeconds);
        assertEquals(2, historyDao.rows.get(0).episodeNumber);
        assertEquals(480, historyDao.rows.get(0).positionSeconds);
    }

    @Test
    public void historySaveProgress_httpErrorDoesNotQueueWork() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        FakeScheduler scheduler = new FakeScheduler();
        ApiAnswers answers = new ApiAnswers().withSaveProgress(CallResult.httpError(400));

        WatchHistoryService service = new WatchHistoryService(
                proxyApi(answers), historyDao, scheduler, () -> "u1", DIRECT, DIRECT);

        service.saveProgress("a1", 2, 480, 1440, false);

        assertTrue(scheduler.queued.isEmpty());
    }

    @Test
    public void historySaveProgressAndFlush_networkErrorQueuesWorkAndReleasesWaiters() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        FakeScheduler scheduler = new FakeScheduler();
        ApiAnswers answers = new ApiAnswers()
                .withSaveProgress(CallResult.networkFailure())
                .withHistory(CallResult.networkFailure());

        WatchHistoryService service = new WatchHistoryService(
                proxyApi(answers), historyDao, scheduler, () -> "u1", DIRECT, DIRECT);

        service.saveProgressAndFlush("a1", 5, 900, 1440, true);
        assertEquals(1, scheduler.queued.size());
        assertEquals("u1", scheduler.queued.get(0).userId);
        assertEquals(5, scheduler.queued.get(0).request.episodeNumber);
        assertTrue(scheduler.queued.get(0).request.completed);

        // Confirm pendingFlushes was released so subsequent getMyHistory runs immediately.
        ResultBox<List<WatchHistoryEntryDto>> box = new ResultBox<>();
        service.getMyHistory(20, box);
        assertNotNull(box.error);
        assertTrue(box.error.isNetworkError());
    }

    @Test
    public void historySaveProgressAndFlush_whenWorkerRetriesDoesNotRequeue() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        FakeScheduler scheduler = new FakeScheduler();
        ApiAnswers answers = new ApiAnswers().withSaveProgress(CallResult.networkFailure());

        WatchHistoryService service = new WatchHistoryService(
                proxyApi(answers), historyDao, scheduler, () -> "u1", DIRECT, DIRECT);

        ResultBox<Void> callbackBox = new ResultBox<>();
        service.saveProgressAndFlush("a1", 5, 900, 1440, false, callbackBox, false);

        assertTrue(scheduler.queued.isEmpty());
        assertNotNull(callbackBox.error);
        assertTrue(callbackBox.error.isNetworkError());
    }

    @Test
    public void workerPreconditions_sameUserSignedInProceeds() {
        assertNull(ProgressSyncWorker.evaluatePreconditions("u1", "a1", true, "u1"));
    }

    @Test
    public void workerPreconditions_differentUserSignedInDropsWork() {
        assertEquals(
                ListenableWorker.Result.success(),
                ProgressSyncWorker.evaluatePreconditions("u1", "a1", true, "u2"));
    }

    @Test
    public void workerPreconditions_signedOutRetriesLater() {
        assertEquals(
                ListenableWorker.Result.retry(),
                ProgressSyncWorker.evaluatePreconditions("u1", "a1", false, ""));
    }

    private static CachedHistoryEntry cachedHistory(String userId, String id, String title, int ep,
                                                    int pos, int dur, boolean done, String watchedAt) {
        CachedHistoryEntry entry = new CachedHistoryEntry();
        entry.userId = userId;
        entry.animeId = id;
        entry.title = title;
        entry.episodeNumber = ep;
        entry.positionSeconds = pos;
        entry.durationSeconds = dur;
        entry.completed = done;
        entry.lastWatchedAt = watchedAt;
        return entry;
    }

    private static final class ResultBox<T> implements ApiCallback<T> {
        T value;
        ApiError error;

        @Override
        public void onSuccess(T result) {
            value = result;
        }

        @Override
        public void onError(ApiError apiError) {
            error = apiError;
        }
    }

    private static final class FakeHistoryDao extends CachedHistoryDao {
        final List<CachedHistoryEntry> rows = new ArrayList<>();

        @Override
        public void upsertAll(List<CachedHistoryEntry> entries) {
            for (CachedHistoryEntry incoming : entries) {
                rows.removeIf(existing -> existing.userId.equals(incoming.userId)
                        && existing.animeId.equals(incoming.animeId));
                rows.add(incoming);
            }
        }

        @Override
        public void clearAll(String userId) {
            rows.removeIf(existing -> existing.userId.equals(userId));
        }

        @Override
        public void clearAllUsers() {
            rows.clear();
        }

        @Override
        public LiveData<List<CachedHistoryEntry>> observeAll(String userId) {
            return null;
        }

        @Override
        public List<CachedHistoryEntry> getAll(String userId) {
            List<CachedHistoryEntry> out = new ArrayList<>();
            for (CachedHistoryEntry row : rows) {
                if (row.userId.equals(userId)) {
                    out.add(row);
                }
            }
            return out;
        }

        @Override
        public int updateProgress(String userId, String animeId, int episodeNumber,
                                  int positionSeconds, int durationSeconds, boolean completed) {
            for (CachedHistoryEntry row : rows) {
                if (row.userId.equals(userId) && row.animeId.equals(animeId)) {
                    row.episodeNumber = episodeNumber;
                    row.positionSeconds = positionSeconds;
                    row.durationSeconds = durationSeconds;
                    row.completed = completed;
                    return 1;
                }
            }
            return 0;
        }
    }

    private static final class QueuedProgress {
        final String userId;
        final UpsertWatchHistoryRequestDto request;

        QueuedProgress(String userId, UpsertWatchHistoryRequestDto request) {
            this.userId = userId;
            this.request = request;
        }
    }

    private static final class FakeScheduler implements ProgressRetryScheduler {
        final List<QueuedProgress> queued = new ArrayList<>();

        @Override
        public void enqueue(String userId, String animeId, int episodeNumber, int positionSeconds,
                            int durationSeconds, boolean completed) {
            queued.add(new QueuedProgress(userId, new UpsertWatchHistoryRequestDto(
                    animeId, episodeNumber, positionSeconds, durationSeconds, completed)));
        }

        @Override
        public void cancelAll() {
            queued.clear();
        }
    }

    private static final class ApiAnswers {
        CallResult<CursorPagedResult<WatchHistoryEntryDto>> history;
        CallResult<WatchHistoryEntryDto> saveProgress;
        CallResult<Void> flushHistory = CallResult.ok(null);

        ApiAnswers withHistory(CallResult<CursorPagedResult<WatchHistoryEntryDto>> c) {
            this.history = c;
            return this;
        }

        ApiAnswers withSaveProgress(CallResult<WatchHistoryEntryDto> c) {
            this.saveProgress = c;
            return this;
        }
    }

    private static SakugaVaultApi proxyApi(ApiAnswers answers) {
        return (SakugaVaultApi) Proxy.newProxyInstance(
                SakugaVaultApi.class.getClassLoader(),
                new Class<?>[]{SakugaVaultApi.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "myHistory":
                            return new FakeCall<>(answers.history);
                        case "saveProgress":
                            return new FakeCall<>(answers.saveProgress);
                        case "flushHistory":
                            return new FakeCall<>(answers.flushHistory);
                        default:
                            throw new UnsupportedOperationException("Unexpected API call: " + method.getName());
                    }
                });
    }

    private static final class CallResult<T> {
        final T body;
        final int errorCode;
        final IOException networkError;

        private CallResult(T body, int errorCode, IOException networkError) {
            this.body = body;
            this.errorCode = errorCode;
            this.networkError = networkError;
        }

        static <T> CallResult<T> ok(T body) {
            return new CallResult<>(body, 0, null);
        }

        static <T> CallResult<T> httpError(int code) {
            return new CallResult<>(null, code, null);
        }

        static <T> CallResult<T> networkFailure() {
            return new CallResult<>(null, 0, new IOException("offline"));
        }
    }

    private static final class FakeCall<T> implements Call<T> {
        private final CallResult<T> result;

        FakeCall(CallResult<T> result) {
            this.result = result;
        }

        @Override
        public void enqueue(Callback<T> callback) {
            if (result.networkError != null) {
                callback.onFailure(this, result.networkError);
            } else if (result.errorCode > 0) {
                callback.onResponse(this, Response.error(result.errorCode,
                        ResponseBody.create("", MediaType.get("application/json"))));
            } else {
                callback.onResponse(this, Response.success(result.body));
            }
        }

        @Override
        public Response<T> execute() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isExecuted() {
            return false;
        }

        @Override
        public void cancel() {
        }

        @Override
        public boolean isCanceled() {
            return false;
        }

        @Override
        public Call<T> clone() {
            return new FakeCall<>(result);
        }

        @Override
        public Request request() {
            return new Request.Builder().url("http://localhost/").build();
        }

        @Override
        public Timeout timeout() {
            return Timeout.NONE;
        }
    }
}
