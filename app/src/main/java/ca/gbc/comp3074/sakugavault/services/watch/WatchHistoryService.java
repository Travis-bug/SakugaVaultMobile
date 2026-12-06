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

    private final SakugaVaultApi api;
    private final CachedHistoryDao cache;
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
                userIdSupplier(context),
                Executors.newSingleThreadExecutor(),
                new Handler(Looper.getMainLooper())::post
        );
    }

    @VisibleForTesting
    public WatchHistoryService(SakugaVaultApi api, CachedHistoryDao cache,
                               Supplier<String> userIdSupplier, Executor io, Executor main) {
        this.api = api;
        this.cache = cache;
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
        UpsertWatchHistoryRequestDto request = new UpsertWatchHistoryRequestDto(
                animeId, episodeNumber, Math.max(0, positionSeconds), Math.max(0, durationSeconds), completed);
        ApiClient.enqueue(api.saveProgress(request), ignoreResult());
    }

    @Override
    public void saveProgressAndFlush(String animeId, int episodeNumber, int positionSeconds, int durationSeconds,
                                     boolean completed) {
        pendingFlushes++;
        UpsertWatchHistoryRequestDto request = new UpsertWatchHistoryRequestDto(
                animeId, episodeNumber, Math.max(0, positionSeconds), Math.max(0, durationSeconds), completed);
        ApiClient.enqueue(api.saveProgress(request), new ApiCallback<WatchHistoryEntryDto>() {
            @Override
            public void onSuccess(WatchHistoryEntryDto result) {
                flushThenRelease();
            }

            @Override
            public void onError(ApiError error) {
                flushThenRelease();
            }
        });
    }

    private void flushThenRelease() {
        ApiClient.enqueue(api.flushHistory(), new ApiCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                release();
            }

            @Override
            public void onError(ApiError error) {
                release();
            }
        });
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
