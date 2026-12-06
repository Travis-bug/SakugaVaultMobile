package ca.gbc.comp3074.sakugavault.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

/**
 * Tests the upgrade from database version 1 (watchlist only) to version 2 (watchlist + offline cache).
 *
 * We don't export Room schemas (exportSchema = false), so instead of MigrationTestHelper this test
 * builds a version 1 database by hand with plain SQLite, puts watchlist rows in it, and then lets Room
 * open it. Room runs MIGRATION_1_2 and then checks every table against the entities, so if the
 * migration SQL was wrong, opening the database would throw.
 */
@RunWith(AndroidJUnit4.class)
public class SakugaVaultDatabaseMigrationTest {

    private static final String DB_NAME = "migration-test.db";

    // The version 1 tables, copied exactly from Room's generated code (SakugaVaultDatabase_Impl).
    // WatchListTitle and WatchListMetadata haven't changed since version 1, and Room makes no indices for them.
    private static final String V1_CREATE_TITLE =
            "CREATE TABLE IF NOT EXISTS `Title` (`user_id` TEXT NOT NULL, `anime_id` TEXT NOT NULL, "
                    + "`title` TEXT NOT NULL, `poster_image_url` TEXT, `video_link` TEXT NOT NULL, "
                    + "`added_at` INTEGER NOT NULL, PRIMARY KEY(`user_id`, `anime_id`))";

    private static final String V1_CREATE_METADATA =
            "CREATE TABLE IF NOT EXISTS `Metadata` (`user_id` TEXT NOT NULL, `anime_id` TEXT NOT NULL, "
                    + "`synopsis` TEXT, `backdrop_image_url` TEXT, `episode_count` INTEGER NOT NULL, "
                    + "`runtime_minutes` INTEGER NOT NULL, `sub_available` INTEGER NOT NULL, "
                    + "`dub_available` INTEGER NOT NULL, `audio_languages` TEXT, `subtitle_languages` TEXT, "
                    + "`metadata_synced_at` TEXT, `saved_at` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`user_id`, `anime_id`), "
                    + "FOREIGN KEY(`user_id`, `anime_id`) REFERENCES `Title`(`user_id`, `anime_id`) "
                    + "ON UPDATE NO ACTION ON DELETE CASCADE )";

    private Context context;
    private SakugaVaultDatabase db;

    @Before
    public void startClean() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(DB_NAME);
    }

    @After
    public void cleanUp() {
        if (db != null) {
            db.close();
        }
        context.deleteDatabase(DB_NAME);
    }

    /** Makes a version 1 database file with two watchlist shows in it, like an install from before this update. */
    private void createVersion1DatabaseWithWatchlist() {
        SQLiteDatabase v1 = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DB_NAME), null);
        try {
            v1.execSQL(V1_CREATE_TITLE);
            v1.execSQL(V1_CREATE_METADATA);

            v1.execSQL("INSERT INTO Title (user_id, anime_id, title, poster_image_url, video_link, added_at)"
                    + " VALUES ('u1', 'a1', 'Frieren', 'https://example.com/a1.jpg', '/watch/a1', 1000)");
            v1.execSQL("INSERT INTO Metadata (user_id, anime_id, synopsis, backdrop_image_url, episode_count,"
                    + " runtime_minutes, sub_available, dub_available, audio_languages, subtitle_languages,"
                    + " metadata_synced_at, saved_at)"
                    + " VALUES ('u1', 'a1', 'Synopsis of a1', NULL, 28, 24, 1, 0, 'ja', 'en',"
                    + " '2026-11-20T10:00:00Z', 1001)");

            v1.execSQL("INSERT INTO Title (user_id, anime_id, title, poster_image_url, video_link, added_at)"
                    + " VALUES ('u1', 'a2', 'Mob Psycho 100', NULL, '/watch/a2', 2000)");
            v1.execSQL("INSERT INTO Metadata (user_id, anime_id, synopsis, backdrop_image_url, episode_count,"
                    + " runtime_minutes, sub_available, dub_available, audio_languages, subtitle_languages,"
                    + " metadata_synced_at, saved_at)"
                    + " VALUES ('u1', 'a2', 'Synopsis of a2', NULL, 12, 24, 1, 1, 'ja, en', 'en', NULL, 2001)");

            v1.setVersion(1);
        } finally {
            v1.close();
        }
    }

    private SakugaVaultDatabase openWithMigration() {
        return Room.databaseBuilder(context, SakugaVaultDatabase.class, DB_NAME)
                .addMigrations(SakugaVaultDatabase.MIGRATION_1_2)
                .allowMainThreadQueries()
                .build();
    }

    private int rowCount(String table) {
        try (Cursor c = db.query("SELECT COUNT(*) FROM " + table, null)) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    @Test
    public void upgradingFromVersion1KeepsTheWatchlist() {
        createVersion1DatabaseWithWatchlist();

        db = openWithMigration();
        WatchListDao watchList = db.watchListDao();

        // the first query opens the database, which runs the migration and Room's schema check
        WatchListEntry frieren = watchList.find("u1", "a1");
        assertNotNull("the watchlist show from version 1 should still be there", frieren);
        assertEquals("Frieren", frieren.title.title);
        assertEquals("/watch/a1", frieren.title.videoLink);
        assertEquals(1000, frieren.title.addedAt);
        assertEquals("Synopsis of a1", frieren.metadata.synopsis);
        assertEquals(28, frieren.metadata.episodeCount);
        assertEquals("2026-11-20T10:00:00Z", frieren.metadata.metadataSyncedAt);

        WatchListEntry mob = watchList.find("u1", "a2");
        assertNotNull(mob);
        assertNull(mob.title.posterImageUrl);
        assertTrue(mob.metadata.dubAvailable);

        assertEquals(2, rowCount("Title"));
        assertEquals(2, rowCount("Metadata"));
        assertEquals(2, db.getOpenHelper().getReadableDatabase().getVersion());
    }

    @Test
    public void afterTheUpgradeTheNewCacheTablesWork() {
        createVersion1DatabaseWithWatchlist();
        db = openWithMigration();

        CachedHomeItem item = new CachedHomeItem();
        item.animeId = "a1";
        item.title = "Frieren";
        item.genreRow = "Fantasy";
        item.position = 0;
        item.cachedAt = 5000;
        db.cachedHomeDao().replaceAll(Arrays.asList(item));

        CachedHistoryEntry entry = new CachedHistoryEntry();
        entry.userId = "u1";
        entry.animeId = "a1";
        entry.title = "Frieren";
        entry.episodeNumber = 3;
        entry.lastWatchedAt = "2026-12-01T20:00:00Z";
        db.cachedHistoryDao().replaceAll("u1", Arrays.asList(entry));

        assertEquals(1, rowCount("CachedHomeItem"));
        assertEquals(1, rowCount("CachedHistoryEntry"));
        assertEquals("writing to the cache must not touch the watchlist", 2, rowCount("Title"));
    }

    @Test
    public void afterTheUpgradeDeletingAShowStillDeletesItsMetadata() {
        createVersion1DatabaseWithWatchlist();
        db = openWithMigration();

        assertEquals(1, db.watchListDao().delete("u1", "a1"));

        assertEquals(1, rowCount("Title"));
        assertEquals("ON DELETE CASCADE should still work after the migration", 1, rowCount("Metadata"));
    }

    @Test
    public void withoutTheMigrationRoomRefusesToOpenInsteadOfWipingTheWatchlist() {
        createVersion1DatabaseWithWatchlist();

        // no addMigrations() and no fallbackToDestructiveMigration()
        SakugaVaultDatabase noMigration = Room.databaseBuilder(context, SakugaVaultDatabase.class, DB_NAME)
                .allowMainThreadQueries()
                .build();
        try {
            noMigration.watchListDao().find("u1", "a1");
            fail("Room should refuse to open a version 1 database without a migration");
        } catch (IllegalStateException expected) {
            // Room says a migration from 1 to 2 was required but not found
        } finally {
            noMigration.close();
        }

        // the watchlist rows are still in the file, nothing was wiped
        SQLiteDatabase raw = SQLiteDatabase.openDatabase(
                context.getDatabasePath(DB_NAME).getPath(), null, SQLiteDatabase.OPEN_READONLY);
        try (Cursor c = raw.rawQuery("SELECT COUNT(*) FROM Title", null)) {
            c.moveToFirst();
            assertEquals(2, c.getInt(0));
        } finally {
            raw.close();
        }
    }
}
