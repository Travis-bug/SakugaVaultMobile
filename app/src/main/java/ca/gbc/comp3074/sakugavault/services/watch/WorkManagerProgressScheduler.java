package ca.gbc.comp3074.sakugavault.services.watch;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.WorkRequest;

import java.util.concurrent.TimeUnit;

/**
 * Uses WorkManager to queue unsent watch progress per user until network connectivity returns.
 * Unique work per (userId, animeId, episodeNumber) with REPLACE keeps only the latest position.
 */
public final class WorkManagerProgressScheduler implements ProgressRetryScheduler {

    static final String TAG = "progress_sync";
    static final String KEY_USER_ID = "userId";
    static final String KEY_ANIME_ID = "animeId";
    static final String KEY_EPISODE = "episodeNumber";
    static final String KEY_POSITION = "positionSeconds";
    static final String KEY_DURATION = "durationSeconds";
    static final String KEY_COMPLETED = "completed";

    private final Context appContext;

    public WorkManagerProgressScheduler(Context context) {
        this.appContext = context.getApplicationContext();
    }

    @Override
    public void enqueue(String userId, String animeId, int episodeNumber, int positionSeconds,
                        int durationSeconds, boolean completed) {
        if (userId == null || userId.trim().isEmpty()
                || animeId == null || animeId.trim().isEmpty()) {
            return;
        }
        Data input = new Data.Builder()
                .putString(KEY_USER_ID, userId)
                .putString(KEY_ANIME_ID, animeId)
                .putInt(KEY_EPISODE, episodeNumber)
                .putInt(KEY_POSITION, Math.max(0, positionSeconds))
                .putInt(KEY_DURATION, Math.max(0, durationSeconds))
                .putBoolean(KEY_COMPLETED, completed)
                .build();

        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ProgressSyncWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,
                        WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
                .setInputData(input)
                .addTag(TAG)
                .build();

        WorkManager.getInstance(appContext).enqueueUniqueWork(
                uniqueWorkName(userId, animeId, episodeNumber),
                ExistingWorkPolicy.REPLACE,
                request
        );
    }

    @Override
    public void cancelAll() {
        try {
            WorkManager.getInstance(appContext).cancelAllWorkByTag(TAG);
        } catch (IllegalStateException ignored) {
            // WorkManager is not initialized in plain unit-test environments.
        }
    }

    static String uniqueWorkName(String userId, String animeId, int episodeNumber) {
        return "progress_sync_" + userId + "_" + animeId + "_" + episodeNumber;
    }
}
