package ca.gbc.comp3074.sakugavault.services.watch;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.VisibleForTesting;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiClient;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.api.SakugaVaultApi;
import ca.gbc.comp3074.sakugavault.api.dto.CursorPagedResult;
import ca.gbc.comp3074.sakugavault.api.dto.UpsertWatchHistoryRequestDto;
import ca.gbc.comp3074.sakugavault.api.dto.WatchHistoryEntryDto;
import ca.gbc.comp3074.sakugavault.data.SessionStore;
import ca.gbc.comp3074.sakugavault.data.local.CachedHistoryDao;
import ca.gbc.comp3074.sakugavault.data.local.CachedHistoryEntry;
import ca.gbc.comp3074.sakugavault.data.local.SakugaVaultDatabase;

public final class WatchHistoryService implements IWatchHistoryService {

    private static final ProgressRetryScheduler NO_OP_SCHEDULER = new ProgressRetryScheduler() {
        @Override
        public void enqueue(String userId, String animeId, int episodeNumber,
                            int positionSeconds, int durationSeconds, boolean completed) {
        }

        @Override
        public void cancelAll() {
        }
    };

    private final SakugaVaultApi api;
    private final CachedHistoryDao cache;
    private final ProgressRetryScheduler scheduler;
    private final Supplier<String> userIdSupplier;
    private final Executor io;
    private final Executor main;

    /** Save-then-flush sequences still running. History reads wait for them (all on the main thread). */
    private int pendingFlushes = 0;
    private final List<Runnable> waitingForFlush = new ArrayList<>();

    public WatchHistoryService(Context context) {
        this(
                ApiClient.api(context),
                SakugaVaultDatabase.get(context).cachedHistoryDao(),
                new WorkManagerProgressScheduler(context),
                userIdSupplier(context),
                Executors.newSingleThreadExecutor(),
                new Handler(Looper.getMainLooper())::post
        );
    }

    @VisibleForTesting
    public WatchHistoryService(SakugaVaultApi api, CachedHistoryDao cache,
                               Supplier<String> userIdSupplier, Executor io, Executor main) {
        this(api, cache, NO_OP_SCHEDULER, userIdSupplier, io, main);
    }

    @VisibleForTesting
    public WatchHistoryService(SakugaVaultApi api, CachedHistoryDao cache, ProgressRetryScheduler scheduler,
                               Supplier<String> userIdSupplier, Executor io, Executor main) {
        this.api = api;
        this.cache = cache;
        this.scheduler = scheduler;
        this.userIdSupplier = userIdSupplier;
        this.io = io;
        this.main = main;
    }

    private static Supplier<String> userIdSupplier(Context context) {
        Context app = context.getApplicationContext();
        return () -> SessionStore.userId(app);
    }

    @Override
    public void getMyHistory(int pageSize, ApiCallback<List<WatchHistoryEntryDto>> callback) {
        Runnable load = () -> loadHistory(pageSize, callback);
        if (pendingFlushes > 0) {
            waitingForFlush.add(load); // wait, so the list includes the progress that was just saved
        } else {
            load.run();
        }
    }

    private void loadHistory(int pageSize, ApiCallback<List<WatchHistoryEntryDto>> callback) {
        final String userId = currentUserId();
        ApiClient.enqueue(api.myHistory(pageSize, null), new ApiCallback<CursorPagedResult<WatchHistoryEntryDto>>() {
            @Override
            public void onSuccess(CursorPagedResult<WatchHistoryEntryDto> page) {
                List<WatchHistoryEntryDto> items = page == null || page.items == null
                        ? new ArrayList<>()
                        : page.items;
                for (WatchHistoryEntryDto item : items) {
                    if (item != null) {
                        item.fromCache = false;
                    }
                }
                List<CachedHistoryEntry> rows = toCachedEntries(userId, items);
                io.execute(() -> {
                    try {
                        cache.replaceAll(userId, rows);
                    } catch (RuntimeException ignored) {
                        // Cache write failure must not block showing live watch history.
                    }
                    main.execute(() -> callback.onSuccess(items));
                });
            }

            @Override
            public void onError(ApiError error) {
                if (error != null && error.isNetworkError()) {
                    io.execute(() -> {
                        List<CachedHistoryEntry> cached = null;
                        try {
                            cached = cache.getAll(userId);
                        } catch (RuntimeException ignored) {
                            // Fall through to reporting the original network error.
                        }
                        if (cached != null && !cached.isEmpty()) {
                            List<WatchHistoryEntryDto> fallback = fromCachedEntries(cached, pageSize);
                            main.execute(() -> callback.onSuccess(fallback));
                        } else {
                            main.execute(() -> callback.onError(error));
                        }
                    });
                    return;
                }
                callback.onError(error);
            }
        });
    }

    @Override
    public void saveProgress(String animeId, int episodeNumber, int positionSeconds, int durationSeconds,
                             boolean completed) {
        UpsertWatchHistoryRequestDto request = buildRequest(
                animeId, episodeNumber, positionSeconds, durationSeconds, completed);
        ApiClient.enqueue(api.saveProgress(request), new ApiCallback<WatchHistoryEntryDto>() {
            @Override
            public void onSuccess(WatchHistoryEntryDto result) {
            }

            @Override
            public void onError(ApiError error) {
                if (error != null && error.isNetworkError()) {
                    handleOfflineProgress(request, true);
                }
            }
        });
    }

    @Override
    public void saveProgressAndFlush(String animeId, int episodeNumber, int positionSeconds, int durationSeconds,
                                     boolean completed) {
        saveProgressAndFlush(animeId, episodeNumber, positionSeconds, durationSeconds, completed, null, true);
    }

    @VisibleForTesting
    public void saveProgressAndFlush(String animeId, int episodeNumber, int positionSeconds, int durationSeconds,
                                     boolean completed, ApiCallback<Void> callback, boolean queueOnNetworkError) {
        pendingFlushes++;
        UpsertWatchHistoryRequestDto request = buildRequest(
                animeId, episodeNumber, positionSeconds, durationSeconds, completed);
        ApiClient.enqueue(api.saveProgress(request), new ApiCallback<WatchHistoryEntryDto>() {
            @Override
            public void onSuccess(WatchHistoryEntryDto result) {
                flushThenRelease(request, null, callback, queueOnNetworkError);
            }

            @Override
            public void onError(ApiError error) {
                if (error != null && error.isNetworkError()) {
                    handleOfflineProgress(request, queueOnNetworkError);
                    release();
                    if (callback != null) {
                        callback.onError(error);
                    }
                    return;
                }
                flushThenRelease(request, error, callback, queueOnNetworkError);
            }
        });
    }

    private void flushThenRelease(UpsertWatchHistoryRequestDto request, ApiError saveError,
                                  ApiCallback<Void> callback, boolean queueOnNetworkError) {
        ApiClient.enqueue(api.flushHistory(), new ApiCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                release();
                if (callback != null) {
                    if (saveError != null) {
                        callback.onError(saveError);
                    } else {
                        callback.onSuccess(null);
                    }
                }
            }

            @Override
            public void onError(ApiError flushError) {
                if (flushError != null && flushError.isNetworkError()) {
                    handleOfflineProgress(request, queueOnNetworkError);
                }
                release();
                if (callback != null) {
                    callback.onError(saveError != null ? saveError : flushError);
                }
            }
        });
    }

    private void handleOfflineProgress(UpsertWatchHistoryRequestDto request, boolean queueRetry) {
        final String userId = currentUserId();
        io.execute(() -> {
            try {
                cache.updateProgress(
                        userId,
                        request.animeId,
                        request.episodeNumber,
                        request.positionSeconds,
                        request.durationSeconds,
                        request.completed);
            } catch (RuntimeException ignored) {
                // Local cache update failure should not stop queueing the retry.
            }
        });
        if (queueRetry) {
            scheduler.enqueue(
                    userId,
                    request.animeId,
                    request.episodeNumber,
                    request.positionSeconds,
                    request.durationSeconds,
                    request.completed);
        }
    }

    private String currentUserId() {
        String id = userIdSupplier.get();
        return id == null ? "" : id;
    }

    private void release() {
        pendingFlushes = Math.max(0, pendingFlushes - 1);
        if (pendingFlushes == 0 && !waitingForFlush.isEmpty()) {
            List<Runnable> ready = new ArrayList<>(waitingForFlush);
            waitingForFlush.clear();
            for (Runnable load : ready) {
                load.run();
            }
        }
    }

    @Override
    public void flush() {
        ApiClient.enqueue(api.flushHistory(), ignoreResult());
    }

    private static UpsertWatchHistoryRequestDto buildRequest(String animeId, int episodeNumber,
                                                             int positionSeconds, int durationSeconds,
                                                             boolean completed) {
        return new UpsertWatchHistoryRequestDto(
                animeId, episodeNumber, Math.max(0, positionSeconds), Math.max(0, durationSeconds), completed);
    }

    public static List<CachedHistoryEntry> toCachedEntries(String userId, List<WatchHistoryEntryDto> items) {
        List<CachedHistoryEntry> rows = new ArrayList<>();
        if (items == null) {
            return rows;
        }
        String safeUserId = userId == null ? "" : userId;
        for (WatchHistoryEntryDto dto : items) {
            if (dto == null || dto.animeId == null || dto.animeId.trim().isEmpty()) {
                continue;
            }
            CachedHistoryEntry row = new CachedHistoryEntry();
            row.userId = safeUserId;
            row.animeId = dto.animeId;
            row.title = dto.animeTitle == null ? "Untitled" : dto.animeTitle;
            row.posterImageUrl = dto.posterImageUrl;
            row.episodeNumber = dto.episodeNumber;
            row.positionSeconds = dto.positionSeconds;
            row.durationSeconds = dto.durationSeconds;
            row.completed = dto.completed;
            row.lastWatchedAt = dto.lastWatchedAtUtc;
            rows.add(row);
        }
        return rows;
    }

    public static List<WatchHistoryEntryDto> fromCachedEntries(List<CachedHistoryEntry> rows, int limit) {
        List<WatchHistoryEntryDto> dtos = new ArrayList<>();
        if (rows == null) {
            return dtos;
        }
        int max = limit > 0 ? Math.min(limit, rows.size()) : rows.size();
        for (int i = 0; i < max; i++) {
            CachedHistoryEntry row = rows.get(i);
            if (row == null) {
                continue;
            }
            WatchHistoryEntryDto dto = new WatchHistoryEntryDto();
            dto.animeId = row.animeId;
            dto.animeTitle = row.title;
            dto.posterImageUrl = row.posterImageUrl;
            dto.episodeNumber = row.episodeNumber;
            dto.positionSeconds = row.positionSeconds;
            dto.durationSeconds = row.durationSeconds;
            dto.completed = row.completed;
            dto.lastWatchedAtUtc = row.lastWatchedAt;
            dto.fromCache = true;
            dtos.add(dto);
        }
        return dtos;
    }

    private static <T> ApiCallback<T> ignoreResult() {
        return new ApiCallback<T>() {
            @Override
            public void onSuccess(T result) {
            }

            @Override
            public void onError(ApiError error) {
            }
        };
    }
}
