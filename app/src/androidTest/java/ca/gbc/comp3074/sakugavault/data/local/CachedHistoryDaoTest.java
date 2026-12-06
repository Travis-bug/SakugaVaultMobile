package ca.gbc.comp3074.sakugavault.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.database.Cursor;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Integration tests for the cached watch history (table "CachedHistoryEntry").
 * Runs against a real SQLite database on the emulator, kept in memory so nothing is left behind.
 */
@RunWith(AndroidJUnit4.class)
public class CachedHistoryDaoTest {

    private SakugaVaultDatabase db;
    private CachedHistoryDao dao;

    @Before
    public void openDatabase() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, SakugaVaultDatabase.class)
                .allowMainThreadQueries()
                .build();
        dao = db.cachedHistoryDao();
    }

    @After
    public void closeDatabase() {
        db.close();
    }

    private static CachedHistoryEntry entry(String userId, String animeId, int episode, String lastWatchedAt) {
        CachedHistoryEntry e = new CachedHistoryEntry();
        e.userId = userId;
        e.animeId = animeId;
        e.title = "Title of " + animeId;
        e.posterImageUrl = "https://example.com/" + animeId + ".jpg";
        e.episodeNumber = episode;
        e.positionSeconds = 300;
        e.durationSeconds = 1440;
        e.completed = false;
        e.lastWatchedAt = lastWatchedAt;
        return e;
    }

    /**
     * Reads the current value of a LiveData (observers must be attached on the main thread).
     * The observer removes itself once it has the value. If we left it attached, Room would keep
     * refreshing the LiveData in the background, and when @After closes the database in the middle
     * of a refresh the whole test run crashes ("Exception while computing database live data").
     */
    private static <T> T value(LiveData<T> liveData) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        Observer<T> observer = new Observer<T>() {
            @Override
            public void onChanged(T v) {
                result.set(v);
                latch.countDown();
                liveData.removeObserver(this); // onChanged runs on the main thread, so this is too
            }
        };
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> liveData.observeForever(observer));
        assertTrue("LiveData never delivered a value", latch.await(5, TimeUnit.SECONDS));
        return result.get();
    }

    private int rowCount() {
        try (Cursor c = db.query("SELECT COUNT(*) FROM CachedHistoryEntry", null)) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    private static List<String> ids(List<CachedHistoryEntry> entries) {
        List<String> out = new ArrayList<>();
        for (CachedHistoryEntry e : entries) {
            out.add(e.animeId);
        }
        return out;
    }

    @Test
    public void upsertAllStoresEveryField() throws InterruptedException {
        CachedHistoryEntry saved = entry("u1", "a1", 7, "2026-11-28T19:30:00Z");
        saved.positionSeconds = 845;
        saved.durationSeconds = 1420;
        saved.completed = true;
        dao.upsertAll(Arrays.asList(saved));

        List<CachedHistoryEntry> all = value(dao.observeAll("u1"));
        assertEquals(1, all.size());
        CachedHistoryEntry back = all.get(0);
        assertEquals("u1", back.userId);
        assertEquals("a1", back.animeId);
        assertEquals("Title of a1", back.title);
        assertEquals("https://example.com/a1.jpg", back.posterImageUrl);
        assertEquals(7, back.episodeNumber);
        assertEquals(845, back.positionSeconds);
        assertEquals(1420, back.durationSeconds);
        assertTrue(back.completed);
        assertEquals("2026-11-28T19:30:00Z", back.lastWatchedAt);
    }

    @Test
    public void watchingANewEpisodeUpdatesTheSameRow() throws InterruptedException {
        dao.upsertAll(Arrays.asList(entry("u1", "a1", 1, "2026-11-01T10:00:00Z")));
        dao.upsertAll(Arrays.asList(entry("u1", "a1", 2, "2026-11-02T10:00:00Z")));

        assertEquals("one row per show", 1, rowCount());
        assertEquals(2, value(dao.observeAll("u1")).get(0).episodeNumber);
    }

    @Test
    public void observeAllShowsMostRecentlyWatchedFirst() throws InterruptedException {
        dao.upsertAll(Arrays.asList(
                entry("u1", "old", 1, "2026-10-01T08:00:00Z"),
                entry("u1", "never", 1, null),
                entry("u1", "new", 1, "2026-11-30T21:15:00Z"),
                entry("u1", "mid", 1, "2026-11-15T12:00:00Z")));

        assertEquals("entries with no date go last",
                Arrays.asList("new", "mid", "old", "never"), ids(value(dao.observeAll("u1"))));
    }

    @Test
    public void replaceAllSwapsTheOldHistoryForTheNewOne() throws InterruptedException {
        dao.upsertAll(Arrays.asList(
                entry("u1", "old1", 1, "2026-11-01T10:00:00Z"),
                entry("u1", "old2", 1, "2026-11-02T10:00:00Z")));

        dao.replaceAll("u1", Arrays.asList(entry("u1", "new1", 3, "2026-12-01T10:00:00Z")));

        assertEquals(Arrays.asList("new1"), ids(value(dao.observeAll("u1"))));
    }

    @Test
    public void replaceAllWithAnEmptyListClearsTheHistory() {
        dao.upsertAll(Arrays.asList(entry("u1", "a1", 1, "2026-11-01T10:00:00Z")));

        dao.replaceAll("u1", new ArrayList<>());

        assertEquals(0, rowCount());
    }

    @Test
    public void replaceAllThatFailsHalfwayKeepsTheOldHistory() throws InterruptedException {
        dao.upsertAll(Arrays.asList(
                entry("u1", "old1", 1, "2026-11-02T10:00:00Z"),
                entry("u1", "old2", 1, "2026-11-01T10:00:00Z")));

        // The second entry breaks the NOT NULL rule on "title", so the insert fails after the clear.
        CachedHistoryEntry broken = entry("u1", "bad", 1, "2026-12-01T10:00:00Z");
        //noinspection ConstantConditions
        broken.title = null;
        try {
            dao.replaceAll("u1", Arrays.asList(entry("u1", "new1", 1, "2026-12-01T09:00:00Z"), broken));
            fail("replaceAll should have thrown on the broken entry");
        } catch (RuntimeException expected) {
            // the transaction rolls back, so the clear is undone too
        }

        assertEquals("a failed refresh must not leave half-written history",
                Arrays.asList("old1", "old2"), ids(value(dao.observeAll("u1"))));
    }

    @Test
    public void eachUserHasSeparateCachedHistory() throws InterruptedException {
        dao.upsertAll(Arrays.asList(
                entry("u1", "a1", 1, "2026-11-01T10:00:00Z"),
                entry("u2", "b1", 2, "2026-11-02T10:00:00Z"),
                entry("u2", "b2", 3, "2026-11-03T10:00:00Z")));

        dao.replaceAll("u1", Arrays.asList(entry("u1", "a2", 4, "2026-11-04T10:00:00Z")));

        assertEquals(Arrays.asList("a2"), ids(value(dao.observeAll("u1"))));
        assertEquals(Arrays.asList("b2", "b1"), ids(value(dao.observeAll("u2"))));

        dao.clearAll("u1");
        assertTrue(value(dao.observeAll("u1")).isEmpty());
        assertEquals(Arrays.asList("b2", "b1"), ids(value(dao.observeAll("u2"))));
    }

    @Test
    public void clearAllEmptiesTheUsersTable() {
        dao.upsertAll(Arrays.asList(
                entry("u1", "a1", 1, "2026-11-01T10:00:00Z"),
                entry("u2", "b1", 1, "2026-11-02T10:00:00Z")));

        dao.clearAllUsers();

        assertEquals(0, rowCount());
    }
}
