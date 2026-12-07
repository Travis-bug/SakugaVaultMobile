package ca.gbc.comp3074.sakugavault.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.lifecycle.LiveData;

import org.junit.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.api.SakugaVaultApi;
import ca.gbc.comp3074.sakugavault.api.dto.CurrentUserDto;
import ca.gbc.comp3074.sakugavault.api.dto.CursorPagedResult;
import ca.gbc.comp3074.sakugavault.api.dto.ProfileSummaryDto;
import ca.gbc.comp3074.sakugavault.api.dto.WatchHistoryEntryDto;
import ca.gbc.comp3074.sakugavault.data.local.CachedHistoryDao;
import ca.gbc.comp3074.sakugavault.data.local.CachedHistoryEntry;
import ca.gbc.comp3074.sakugavault.services.profile.OfflineProfileCache;
import ca.gbc.comp3074.sakugavault.services.profile.ProfileService;
import ca.gbc.comp3074.sakugavault.services.watch.WatchHistoryService;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.ResponseBody;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Unit tests for WatchHistoryService.getMyHistory and ProfileService offline caching. */
public class ProfileOfflineTest {

    private static final Executor DIRECT = Runnable::run;

    @Test
    public void historyGetMyHistory_successWritesCacheAndNetworkErrorFallsBackWithLimit() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        ApiAnswers answers = new ApiAnswers();
        CursorPagedResult<WatchHistoryEntryDto> page = new CursorPagedResult<>();
        page.items = Arrays.asList(
                historyDto("a1", "Frieren", 3, 200, 1440, false, "2026-12-01T10:00:00Z"),
                historyDto("a2", "Dandadan", 1, 1440, 1440, true, "2026-11-30T10:00:00Z")
        );
        answers.withHistory(CallResult.ok(page));

        WatchHistoryService service = new WatchHistoryService(
                proxyApi(answers), historyDao, () -> "u1", DIRECT, DIRECT);

        ResultBox<List<WatchHistoryEntryDto>> onlineBox = new ResultBox<>();
        service.getMyHistory(20, onlineBox);
        assertNull(onlineBox.error);
        assertEquals(2, historyDao.rows.size());
        assertFalse(onlineBox.value.get(0).fromCache);

        answers.withHistory(CallResult.networkFailure());
        ResultBox<List<WatchHistoryEntryDto>> offlineBox = new ResultBox<>();
        service.getMyHistory(1, offlineBox);
        assertNull(offlineBox.error);
        assertEquals(1, offlineBox.value.size());
        assertTrue(offlineBox.value.get(0).fromCache);
        assertEquals("a1", offlineBox.value.get(0).animeId);

        // User u2 must not see u1's cached history.
        WatchHistoryService otherUserService = new WatchHistoryService(
                proxyApi(answers), historyDao, () -> "u2", DIRECT, DIRECT);
        ResultBox<List<WatchHistoryEntryDto>> otherBox = new ResultBox<>();
        otherUserService.getMyHistory(20, otherBox);
        assertNull(otherBox.value);
        assertNotNull(otherBox.error);
        assertTrue(otherBox.error.isNetworkError());
    }

    @Test
    public void historyGetMyHistory_cacheWriteFailureStillDeliversSuccess() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        historyDao.throwOnWrite = true;
        CursorPagedResult<WatchHistoryEntryDto> page = new CursorPagedResult<>();
        page.items = Collections.singletonList(
                historyDto("a1", "Frieren", 3, 200, 1440, false, "2026-12-01T10:00:00Z"));

        WatchHistoryService service = new WatchHistoryService(
                proxyApi(new ApiAnswers().withHistory(CallResult.ok(page))),
                historyDao, () -> "u1", DIRECT, DIRECT);

        ResultBox<List<WatchHistoryEntryDto>> box = new ResultBox<>();
        service.getMyHistory(20, box);

        assertNull(box.error);
        assertNotNull(box.value);
        assertEquals(1, box.value.size());
    }

    @Test
    public void profileGetMyProfile_successCachesStatsAndNetworkErrorFallsBack() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        FakeStatsStore statsStore = new FakeStatsStore();
        CurrentUserDto user = sampleUser();
        ProfileSummaryDto live = sampleProfile(user);

        ApiAnswers answers = new ApiAnswers().withProfile(CallResult.ok(live));
        ProfileService service = new ProfileService(
                proxyApi(answers), historyDao, statsStore, () -> user, DIRECT, DIRECT);

        ResultBox<ProfileSummaryDto> onlineBox = new ResultBox<>();
        service.getMyProfile(onlineBox);
        assertNull(onlineBox.error);
        assertFalse(onlineBox.value.fromCache);
        assertEquals(1, historyDao.rows.size());
        assertNotNull(statsStore.load("u1"));

        answers.withProfile(CallResult.networkFailure());
        ResultBox<ProfileSummaryDto> offlineBox = new ResultBox<>();
        service.getMyProfile(offlineBox);
        assertNull(offlineBox.error);
        assertNotNull(offlineBox.value);
        assertTrue(offlineBox.value.fromCache);
        assertEquals(3, offlineBox.value.continueWatchingCount);
        assertEquals(7, offlineBox.value.completedEntriesCount);
        assertEquals(12, offlineBox.value.commentsCount);
        assertEquals(1, offlineBox.value.recentHistory.size());
        assertEquals("Frieren", offlineBox.value.recentHistory.get(0).animeTitle);
    }

    @Test
    public void profileGetMyProfile_cacheWriteFailureStillDeliversSuccess() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        historyDao.throwOnWrite = true;
        FakeStatsStore statsStore = new FakeStatsStore();
        CurrentUserDto user = sampleUser();
        ProfileSummaryDto live = sampleProfile(user);

        ProfileService service = new ProfileService(
                proxyApi(new ApiAnswers().withProfile(CallResult.ok(live))),
                historyDao, statsStore, () -> user, DIRECT, DIRECT);

        ResultBox<ProfileSummaryDto> box = new ResultBox<>();
        service.getMyProfile(box);

        assertNull(box.error);
        assertNotNull(box.value);
        assertFalse(box.value.fromCache);
    }

    @Test
    public void profileGetMyProfile_networkErrorWithNoCacheReportsError() {
        FakeHistoryDao historyDao = new FakeHistoryDao();
        FakeStatsStore statsStore = new FakeStatsStore();
        ProfileService service = new ProfileService(
                proxyApi(new ApiAnswers().withProfile(CallResult.networkFailure())),
                historyDao, statsStore, () -> null, DIRECT, DIRECT);

        ResultBox<ProfileSummaryDto> box = new ResultBox<>();
        service.getMyProfile(box);

        assertNull(box.value);
        assertNotNull(box.error);
        assertTrue(box.error.isNetworkError());
    }

    private static CurrentUserDto sampleUser() {
        CurrentUserDto user = new CurrentUserDto();
        user.id = "u1";
        user.displayName = "Travis";
        user.userName = "travis";
        user.email = "t@example.com";
        return user;
    }

    private static ProfileSummaryDto sampleProfile(CurrentUserDto user) {
        ProfileSummaryDto live = new ProfileSummaryDto();
        live.user = user;
        live.continueWatchingCount = 3;
        live.completedEntriesCount = 7;
        live.commentsCount = 12;
        live.recentHistory = Collections.singletonList(
                historyDto("a1", "Frieren", 4, 300, 1440, false, "2026-12-01T12:00:00Z"));
        return live;
    }

    private static WatchHistoryEntryDto historyDto(String id, String title, int ep, int pos,
                                                   int dur, boolean done, String watchedAt) {
        WatchHistoryEntryDto dto = new WatchHistoryEntryDto();
        dto.animeId = id;
        dto.animeTitle = title;
        dto.episodeNumber = ep;
        dto.positionSeconds = pos;
        dto.durationSeconds = dur;
        dto.completed = done;
        dto.lastWatchedAtUtc = watchedAt;
        return dto;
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
        boolean throwOnWrite;

        @Override
        public void upsertAll(List<CachedHistoryEntry> entries) {
            if (throwOnWrite) {
                throw new IllegalStateException("disk full");
            }
            for (CachedHistoryEntry incoming : entries) {
                rows.removeIf(existing -> existing.userId.equals(incoming.userId)
                        && existing.animeId.equals(incoming.animeId));
                rows.add(incoming);
            }
        }

        @Override
        public void clearAll(String userId) {
            if (throwOnWrite) {
                throw new IllegalStateException("disk full");
            }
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
            return 0;
        }
    }

    private static final class FakeStatsStore implements OfflineProfileCache.Store {
        private String storedUserId;
        private OfflineProfileCache.Stats stats;

        @Override
        public void save(String userId, OfflineProfileCache.Stats value) {
            this.storedUserId = userId;
            this.stats = value;
        }

        @Override
        public OfflineProfileCache.Stats load(String userId) {
            return userId != null && userId.equals(storedUserId) ? stats : null;
        }

        @Override
        public void clear() {
            storedUserId = null;
            stats = null;
        }
    }

    private static final class ApiAnswers {
        CallResult<CursorPagedResult<WatchHistoryEntryDto>> history;
        CallResult<ProfileSummaryDto> profile;

        ApiAnswers withHistory(CallResult<CursorPagedResult<WatchHistoryEntryDto>> c) {
            this.history = c;
            return this;
        }

        ApiAnswers withProfile(CallResult<ProfileSummaryDto> c) {
            this.profile = c;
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
                        case "myProfile":
                            return new FakeCall<>(answers.profile);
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
