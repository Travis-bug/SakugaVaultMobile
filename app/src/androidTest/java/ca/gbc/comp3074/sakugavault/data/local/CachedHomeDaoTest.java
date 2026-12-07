package ca.gbc.comp3074.sakugavault.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
 * Integration tests for the cached Home feed (table "CachedHomeItem").
 * Runs against a real SQLite database on the emulator, kept in memory so nothing is left behind.
 */
@RunWith(AndroidJUnit4.class)
public class CachedHomeDaoTest {

    private SakugaVaultDatabase db;
    private CachedHomeDao dao;

    @Before
    public void openDatabase() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, SakugaVaultDatabase.class)
                .allowMainThreadQueries()
                .build();
        dao = db.cachedHomeDao();
    }

    @After
    public void closeDatabase() {
        db.close();
    }

    private static CachedHomeItem hero(String animeId, int position) {
        return item(animeId, "", true, 0, position);
    }

    private static CachedHomeItem rowItem(String genre, String animeId, int position) {
        return item(animeId, genre, false, 0, position);
    }

    private static CachedHomeItem rowItem(String genre, String animeId, int rowIndex, int position) {
        return item(animeId, genre, false, rowIndex, position);
    }

    private static CachedHomeItem item(String animeId, String genre, boolean isHero,
                                       int rowIndex, int position) {
        CachedHomeItem i = new CachedHomeItem();
        i.animeId = animeId;
        i.title = "Title of " + animeId;
        i.posterImageUrl = "https://example.com/" + animeId + ".jpg";
        i.genreRow = genre;
        i.isHero = isHero;
        i.rowIndex = rowIndex;
        i.position = position;
        i.cachedAt = 1000;
        return i;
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
        try (Cursor c = db.query("SELECT COUNT(*) FROM CachedHomeItem", null)) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    /** Short "hero:a1" / "Action:a2" labels so the order is easy to check in one assert. */
    private static List<String> labels(List<CachedHomeItem> items) {
        List<String> out = new ArrayList<>();
        for (CachedHomeItem i : items) {
            out.add((i.isHero ? "hero" : i.genreRow) + ":" + i.animeId);
        }
        return out;
    }

    @Test
    public void upsertAllStoresEveryField() throws InterruptedException {
        CachedHomeItem saved = rowItem("Action", "a1", 2, 3);
        saved.cachedAt = 123456789L;
        dao.upsertAll(Arrays.asList(saved));

        List<CachedHomeItem> all = value(dao.observeAll());
        assertEquals(1, all.size());
        CachedHomeItem back = all.get(0);
        assertEquals("a1", back.animeId);
        assertEquals("Title of a1", back.title);
        assertEquals("https://example.com/a1.jpg", back.posterImageUrl);
        assertEquals("Action", back.genreRow);
        assertFalse(back.isHero);
        assertEquals(2, back.rowIndex);
        assertEquals(3, back.position);
        assertEquals(123456789L, back.cachedAt);
    }

    @Test
    public void upsertingTheSameItemAgainUpdatesInsteadOfDuplicating() throws InterruptedException {
        dao.upsertAll(Arrays.asList(rowItem("Action", "a1", 0)));
        CachedHomeItem changed = rowItem("Action", "a1", 5);
        changed.title = "New title";
        dao.upsertAll(Arrays.asList(changed));

        assertEquals(1, rowCount());
        CachedHomeItem back = value(dao.observeAll()).get(0);
        assertEquals("New title", back.title);
        assertEquals(5, back.position);
    }

    @Test
    public void theSameShowCanBeInTheHeroAndInSeveralRows() {
        dao.upsertAll(Arrays.asList(
                hero("a1", 0),
                rowItem("Action", "a1", 0),
                rowItem("Drama", "a1", 2)));

        assertEquals("all three rows are kept, the key is (is_hero, genre_row, anime_id)", 3, rowCount());
    }

    @Test
    public void observeAllShowsHeroFirstThenEachRowByRowIndexAndPosition() throws InterruptedException {
        dao.upsertAll(Arrays.asList(
                rowItem("Action", "x2", 1, 1),
                rowItem("Romance", "r1", 0, 1),
                hero("h2", 1),
                rowItem("Romance", "r0", 0, 0),
                hero("h1", 0),
                rowItem("Action", "x1", 1, 0)));

        assertEquals(
                Arrays.asList("hero:h1", "hero:h2", "Romance:r0", "Romance:r1", "Action:x1", "Action:x2"),
                labels(value(dao.observeAll())));
    }

    @Test
    public void replaceAllSwapsTheOldFeedForTheNewOne() throws InterruptedException {
        dao.upsertAll(Arrays.asList(hero("old1", 0), rowItem("Action", "old2", 0)));

        dao.replaceAll(Arrays.asList(hero("new1", 0), rowItem("Comedy", "new2", 0)));

        assertEquals(Arrays.asList("hero:new1", "Comedy:new2"), labels(value(dao.observeAll())));
    }

    @Test
    public void replaceAllWithAnEmptyListClearsTheFeed() {
        dao.upsertAll(Arrays.asList(hero("a1", 0), rowItem("Action", "a2", 0)));

        dao.replaceAll(new ArrayList<>());

        assertEquals(0, rowCount());
    }

    @Test
    public void replaceAllThatFailsHalfwayKeepsTheOldFeed() throws InterruptedException {
        dao.upsertAll(Arrays.asList(hero("old1", 0), rowItem("Action", "old2", 0)));

        // The second item breaks the NOT NULL rule on "title", so the insert fails after the clear.
        CachedHomeItem broken = rowItem("Action", "bad", 1);
        //noinspection ConstantConditions
        broken.title = null;
        try {
            dao.replaceAll(Arrays.asList(hero("new1", 0), broken));
            fail("replaceAll should have thrown on the broken item");
        } catch (RuntimeException expected) {
            // the transaction rolls back, so the clear is undone too
        }

        assertEquals("a failed refresh must not leave a half-written feed",
                Arrays.asList("hero:old1", "Action:old2"), labels(value(dao.observeAll())));
    }

    @Test
    public void clearAllEmptiesTheTable() {
        dao.upsertAll(Arrays.asList(hero("a1", 0), rowItem("Action", "a2", 0)));

        dao.clearAll();

        assertEquals(0, rowCount());
    }
}
