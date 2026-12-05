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

    @Query("DELETE FROM CachedHistoryEntry")
    public abstract void clearAll();

    /**
     * Swaps the old saved history for a new one. It's one transaction, so if something fails
     * halfway we keep the old history instead of ending up with half of the new one.
     */
    @Transaction
    public void replaceAll(List<CachedHistoryEntry> entries) {
        clearAll();
        upsertAll(entries);
    }

    /** The saved history, most recently watched first. LiveData updates the screen when it changes. */
    @Query("SELECT * FROM CachedHistoryEntry ORDER BY last_watched_at DESC")
    public abstract LiveData<List<CachedHistoryEntry>> observeAll();
}
