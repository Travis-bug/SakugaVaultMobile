package ca.gbc.comp3074.sakugavault.services.watch;

/**
 * Schedules background retries for watch progress that could not be sent while offline.
 */
public interface ProgressRetryScheduler {

    void enqueue(String userId, String animeId, int episodeNumber, int positionSeconds,
                 int durationSeconds, boolean completed);

    void cancelAll();
}
