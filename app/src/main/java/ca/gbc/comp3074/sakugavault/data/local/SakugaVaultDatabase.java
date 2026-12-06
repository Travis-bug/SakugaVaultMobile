package ca.gbc.comp3074.sakugavault.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * The app's Room (SQLite) database.
 * Version 1: the watchlist, tables "Title" and "Metadata".
 * Version 2: adds the offline cache, tables "CachedHomeItem" and "CachedHistoryEntry".
 */
@Database(
        entities = {WatchListTitle.class, WatchListMetadata.class,
                CachedHomeItem.class, CachedHistoryEntry.class},
        version = 2,
        exportSchema = false)
public abstract class SakugaVaultDatabase extends RoomDatabase {

    /**
     * Upgrades a version 1 database to version 2 by just creating the two new cache tables.
     * It doesn't touch "Title" or "Metadata", so the user's watchlist is kept.
     * (We don't use fallbackToDestructiveMigration because that would delete the watchlist.)
     * The SQL has to match exactly what Room expects for the entities, or Room throws when it opens the db.
     */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL(CREATE_CACHED_HOME_ITEM_SQL);
            db.execSQL(CREATE_CACHED_HISTORY_ENTRY_SQL);
        }
    };

    // Copied from the code Room generates for these entities (SakugaVaultDatabase_Impl).
    // If you change a field in CachedHomeItem or CachedHistoryEntry, this SQL (and the db version) has to change too.
    static final String CREATE_CACHED_HOME_ITEM_SQL =
            "CREATE TABLE IF NOT EXISTS `CachedHomeItem` ("
                    + "`anime_id` TEXT NOT NULL, `title` TEXT NOT NULL, `poster_image_url` TEXT, "
                    + "`genre_row` TEXT NOT NULL, `is_hero` INTEGER NOT NULL, `row_index` INTEGER NOT NULL, "
                    + "`position` INTEGER NOT NULL, `cached_at` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`is_hero`, `genre_row`, `anime_id`))";

    static final String CREATE_CACHED_HISTORY_ENTRY_SQL =
            "CREATE TABLE IF NOT EXISTS `CachedHistoryEntry` ("
                    + "`user_id` TEXT NOT NULL, `anime_id` TEXT NOT NULL, `title` TEXT NOT NULL, "
                    + "`poster_image_url` TEXT, `episode_number` INTEGER NOT NULL, "
                    + "`position_seconds` INTEGER NOT NULL, `duration_seconds` INTEGER NOT NULL, "
                    + "`completed` INTEGER NOT NULL, `last_watched_at` TEXT, "
                    + "PRIMARY KEY(`user_id`, `anime_id`))";

    private static volatile SakugaVaultDatabase instance;

    public abstract WatchListDao watchListDao();

    public abstract CachedHomeDao cachedHomeDao();

    public abstract CachedHistoryDao cachedHistoryDao();

    /** Only one database instance is created for the whole app. */
    public static SakugaVaultDatabase get(Context context) {
        if (instance == null) {
            synchronized (SakugaVaultDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(),
                                    SakugaVaultDatabase.class, "sakugavault.db")
                            .addMigrations(MIGRATION_1_2)
                            .build();
                }
            }
        }
        return instance;
    }
}
