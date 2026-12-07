package ca.gbc.comp3074.sakugavault.services.watch;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.data.SessionStore;
import ca.gbc.comp3074.sakugavault.services.AppServices;

/**
 * Retries a queued watch-progress save and flushes it to the server via saveProgressAndFlush.
 */
public final class ProgressSyncWorker extends Worker {

    private static final long TIMEOUT_SECONDS = 60;

    public ProgressSyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context app = getApplicationContext();
        Data input = getInputData();
        String queuedUserId = input.getString(WorkManagerProgressScheduler.KEY_USER_ID);
        String animeId = input.getString(WorkManagerProgressScheduler.KEY_ANIME_ID);
        Result early = evaluatePreconditions(
                queuedUserId,
                animeId,
                SessionStore.isSignedIn(app),
                SessionStore.userId(app));
        if (early != null) {
            return early;
        }

        int episode = input.getInt(WorkManagerProgressScheduler.KEY_EPISODE, 1);
        int position = input.getInt(WorkManagerProgressScheduler.KEY_POSITION, 0);
        int duration = input.getInt(WorkManagerProgressScheduler.KEY_DURATION, 0);
        boolean completed = input.getBoolean(WorkManagerProgressScheduler.KEY_COMPLETED, false);

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ApiError> errorRef = new AtomicReference<>();

        new Handler(Looper.getMainLooper()).post(() -> {
            IWatchHistoryService service = AppServices.watchHistory(app);
            ApiCallback<Void> callback = new ApiCallback<Void>() {
                @Override
                public void onSuccess(Void result) {
                    latch.countDown();
                }

                @Override
                public void onError(ApiError error) {
                    errorRef.set(error);
                    latch.countDown();
                }
            };
            if (service instanceof WatchHistoryService) {
                ((WatchHistoryService) service).saveProgressAndFlush(
                        animeId, episode, position, duration, completed, callback, false);
            } else {
                service.saveProgressAndFlush(animeId, episode, position, duration, completed);
                latch.countDown();
            }
        });

        try {
            if (!latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                return Result.retry();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.retry();
        }

        ApiError error = errorRef.get();
        if (error == null) {
            return Result.success();
        }
        if (error.isNetworkError() || error.status == 429 || error.status >= 500) {
            return Result.retry();
        }
        return Result.failure();
    }

    /**
     * Checks whether this queued job should run for the active session.
     * Returns null when the queued user is signed in and the job should proceed;
     * Result.retry() when nobody is signed in yet; Result.success() (drop) when a
     * different user is signed in; and Result.failure() for malformed input data.
     */
    @VisibleForTesting
    @Nullable
    public static Result evaluatePreconditions(@Nullable String queuedUserId,
                                               @Nullable String animeId,
                                               boolean signedIn,
                                               @Nullable String currentUserId) {
        if (animeId == null || animeId.trim().isEmpty()
                || queuedUserId == null || queuedUserId.trim().isEmpty()) {
            return Result.failure();
        }
        if (!signedIn) {
            return Result.retry();
        }
        if (!queuedUserId.equals(currentUserId)) {
            return Result.success();
        }
        return null;
    }
}
