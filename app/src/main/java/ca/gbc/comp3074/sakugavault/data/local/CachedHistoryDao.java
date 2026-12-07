package ca.gbc.comp3074.sakugavault.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Upsert;

import java.util.List;

/** SQL for the cached watch history (table "CachedHistoryEntry"). Room writes the code behind these. */
@Dao
public abstract class CachedHistoryDao {

    @Upsert
    public abstract void upsertAll(List<CachedHistoryEntry> entries);

    @Query("DELETE FROM CachedHistoryEntry WHERE user_id = :userId")
    public abstract void clearAll(String userId);

    @Query("DELETE FROM CachedHistoryEntry")
    public abstract void clearAllUsers();

    /**
     * Swaps the old saved history for a new one for this user. It's one transaction, so if
     * something fails halfway we keep the old history instead of ending up with half of the new one.
     */
    @Transaction
    public void replaceAll(String userId, List<CachedHistoryEntry> entries) {
        clearAll(userId);
        upsertAll(entries);
    }

    /** The saved history for one user, most recently watched first. LiveData updates the screen when it changes. */
    @Query("SELECT * FROM CachedHistoryEntry WHERE user_id = :userId ORDER BY last_watched_at DESC")
    public abstract LiveData<List<CachedHistoryEntry>> observeAll(String userId);

    /** One-shot read of the saved history for one user for offline fallback off the main thread. */
    @Query("SELECT * FROM CachedHistoryEntry WHERE user_id = :userId ORDER BY last_watched_at DESC")
    public abstract List<CachedHistoryEntry> getAll(String userId);

    /** Updates an already-cached show's episode and position when progress is saved offline. */
    @Query("UPDATE CachedHistoryEntry SET episode_number = :episodeNumber, "
            + "position_seconds = :positionSeconds, duration_seconds = :durationSeconds, "
            + "completed = :completed WHERE user_id = :userId AND anime_id = :animeId")
    public abstract int updateProgress(String userId, String animeId, int episodeNumber,
                                       int positionSeconds, int durationSeconds, boolean completed);
}
