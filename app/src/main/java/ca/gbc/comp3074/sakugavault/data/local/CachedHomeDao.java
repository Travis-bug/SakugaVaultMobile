package ca.gbc.comp3074.sakugavault.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Upsert;

import java.util.List;

/** SQL for the cached Home feed (table "CachedHomeItem"). Room writes the code behind these. */
@Dao
public abstract class CachedHomeDao {

    @Upsert
    public abstract void upsertAll(List<CachedHomeItem> items);

    @Query("DELETE FROM CachedHomeItem")
    public abstract void clearAll();

    /**
     * Swaps the old saved feed for a new one. It's one transaction, so if something fails
     * halfway we keep the old feed instead of ending up with half of the new one.
     */
    @Transaction
    public void replaceAll(List<CachedHomeItem> items) {
        clearAll();
        upsertAll(items);
    }

    /** The saved feed: hero items first, then each genre row in back-end order. LiveData updates the screen when it changes. */
    @Query("SELECT * FROM CachedHomeItem ORDER BY is_hero DESC, row_index ASC, position ASC")
    public abstract LiveData<List<CachedHomeItem>> observeAll();

    /** One-shot read of the saved feed for offline fallback off the main thread. */
    @Query("SELECT * FROM CachedHomeItem ORDER BY is_hero DESC, row_index ASC, position ASC")
    public abstract List<CachedHomeItem> getAll();
}
