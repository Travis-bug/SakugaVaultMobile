package ca.gbc.comp3074.sakugavault.services.profile;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.VisibleForTesting;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiClient;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.api.SakugaVaultApi;
import ca.gbc.comp3074.sakugavault.api.dto.CurrentUserDto;
import ca.gbc.comp3074.sakugavault.api.dto.ProfileSummaryDto;
import ca.gbc.comp3074.sakugavault.api.dto.WatchHistoryEntryDto;
import ca.gbc.comp3074.sakugavault.data.SessionStore;
import ca.gbc.comp3074.sakugavault.data.local.CachedHistoryDao;
import ca.gbc.comp3074.sakugavault.data.local.CachedHistoryEntry;
import ca.gbc.comp3074.sakugavault.data.local.SakugaVaultDatabase;
import ca.gbc.comp3074.sakugavault.services.watch.WatchHistoryService;

public final class ProfileService implements IProfileService {

    private final SakugaVaultApi api;
    private final CachedHistoryDao historyDao;
    private final OfflineProfileCache.Store statsStore;
    private final Supplier<CurrentUserDto> currentUserSupplier;
    private final Executor io;
    private final Executor main;

    public ProfileService(Context context) {
        this(
                ApiClient.api(context),
                SakugaVaultDatabase.get(context).cachedHistoryDao(),
                OfflineProfileCache.forContext(context),
                userSupplier(context),
                Executors.newSingleThreadExecutor(),
                new Handler(Looper.getMainLooper())::post
        );
    }

    @VisibleForTesting
    public ProfileService(SakugaVaultApi api, CachedHistoryDao historyDao, OfflineProfileCache.Store statsStore,
                          Supplier<CurrentUserDto> currentUserSupplier, Executor io, Executor main) {
        this.api = api;
        this.historyDao = historyDao;
        this.statsStore = statsStore;
        this.currentUserSupplier = currentUserSupplier;
        this.io = io;
        this.main = main;
    }

    @Override
    public void getMyProfile(ApiCallback<ProfileSummaryDto> callback) {
        ApiClient.enqueue(api.myProfile(), new ApiCallback<ProfileSummaryDto>() {
            @Override
            public void onSuccess(ProfileSummaryDto summary) {
                if (summary == null) {
                    callback.onSuccess(null);
                    return;
                }
                summary.fromCache = false;
                CurrentUserDto current = summary.user != null ? summary.user : currentUserSupplier.get();
                String userId = current != null && current.id != null ? current.id : "";
                List<CachedHistoryEntry> rows = WatchHistoryService.toCachedEntries(userId, summary.recentHistory);
                io.execute(() -> {
                    try {
                        statsStore.save(userId, new OfflineProfileCache.Stats(
                                summary.continueWatchingCount,
                                summary.completedEntriesCount,
                                summary.commentsCount));
                        if (!rows.isEmpty()) {
                            historyDao.upsertAll(rows);
                        }
                    } catch (RuntimeException ignored) {
                        // Cache write failure must not block showing the live profile.
                    }
                    main.execute(() -> callback.onSuccess(summary));
                });
            }

            @Override
            public void onError(ApiError error) {
                if (error != null && error.isNetworkError()) {
                    io.execute(() -> {
                        CurrentUserDto user = currentUserSupplier.get();
                        String userId = user != null && user.id != null ? user.id : "";
                        List<CachedHistoryEntry> cached = null;
                        OfflineProfileCache.Stats stats = null;
                        try {
                            cached = historyDao.getAll(userId);
                            stats = statsStore.load(userId);
                        } catch (RuntimeException ignored) {
                            // Fall through to reporting the original network error.
                        }
                        boolean hasHistory = cached != null && !cached.isEmpty();
                        if (hasHistory || stats != null) {
                            ProfileSummaryDto fallback = buildCachedSummary(user, cached, stats);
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

    private static ProfileSummaryDto buildCachedSummary(CurrentUserDto user,
                                                        List<CachedHistoryEntry> cached,
                                                        OfflineProfileCache.Stats stats) {
        ProfileSummaryDto summary = new ProfileSummaryDto();
        summary.fromCache = true;
        summary.user = user;
        List<WatchHistoryEntryDto> history = WatchHistoryService.fromCachedEntries(cached, 0);
        summary.recentHistory = history;
        if (stats != null) {
            summary.continueWatchingCount = stats.continueWatchingCount;
            summary.completedEntriesCount = stats.completedEntriesCount;
            summary.commentsCount = stats.commentsCount;
        } else {
            int inProgress = 0;
            int completed = 0;
            for (WatchHistoryEntryDto entry : history) {
                if (entry.completed) {
                    completed++;
                } else {
                    inProgress++;
                }
            }
            summary.continueWatchingCount = inProgress;
            summary.completedEntriesCount = completed;
            summary.commentsCount = 0;
        }
        return summary;
    }

    private static Supplier<CurrentUserDto> userSupplier(Context context) {
        Context app = context.getApplicationContext();
        return () -> sessionUser(app);
    }

    private static CurrentUserDto sessionUser(Context context) {
        if (!SessionStore.isSignedIn(context)) {
            return null;
        }
        CurrentUserDto user = new CurrentUserDto();
        user.id = SessionStore.userId(context);
        user.displayName = SessionStore.displayName(context);
        user.userName = SessionStore.userName(context);
        user.email = SessionStore.email(context);
        return user;
    }
}
