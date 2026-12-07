package ca.gbc.comp3074.sakugavault.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.room.Room;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.rule.GrantPermissionRule;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;

import ca.gbc.comp3074.sakugavault.R;
import ca.gbc.comp3074.sakugavault.WatchListActivity;
import ca.gbc.comp3074.sakugavault.api.LocalNetworkAccess;
import ca.gbc.comp3074.sakugavault.data.SessionStore;
import ca.gbc.comp3074.sakugavault.data.local.SakugaVaultDatabase;
import ca.gbc.comp3074.sakugavault.data.local.WatchListDao;
import ca.gbc.comp3074.sakugavault.data.local.WatchListMetadata;
import ca.gbc.comp3074.sakugavault.data.local.WatchListTitle;
import ca.gbc.comp3074.sakugavault.services.AppServices;

/**
 * Espresso tests for the My Watchlist screen (FR-10), using an in-memory Room database.
 *
 * The screen gets its data from AppServices.watchList() -> WatchListService -> SakugaVaultDatabase.get(),
 * and both of those keep their instance in a private static field with no setter. So the test
 * swaps the fields with reflection (test code only, nothing in app/src/main changed) and puts the
 * old values back afterwards. If someone renames those fields, this test needs the new names.
 */
@RunWith(AndroidJUnit4.class)
public class WatchListScreenTest {

    // same as the other UI tests: stop the Android 17 local network dialog from covering the screen
    @Rule
    public GrantPermissionRule localNetwork = GrantPermissionRule.grant(LocalNetworkAccess.PERMISSION);

    private SakugaVaultDatabase db;
    private WatchListDao dao;
    private String userId;
    private Object oldDatabase;
    private Object oldWatchListService;
    private ActivityScenario<WatchListActivity> scenario;

    @Before
    public void seedAndOpen() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        // signed out, so the user id is "" (the service reads rows for whoever is signed in)
        SessionStore.clear(context);
        userId = SessionStore.userId(context);

        db = Room.inMemoryDatabaseBuilder(context, SakugaVaultDatabase.class).build();
        dao = db.watchListDao();

        // point the app at the in-memory database, and make AppServices build a new
        // WatchListService (an older one could still be holding the real database)
        oldDatabase = swapStatic(SakugaVaultDatabase.class, "instance", db);
        oldWatchListService = swapStatic(AppServices.class, "watchList", null);

        // added out of order on purpose, the screen should still show newest first
        // (the test runs off the main thread, so Room is fine with these writes)
        save("older", "Older Show", 1_000L);
        save("newest", "Newest Show", 3_000L);
        save("middle", "Middle Show", 2_000L);

        scenario = ActivityScenario.launch(WatchListActivity.class);
    }

    @After
    public void restore() throws Exception {
        scenario.close();
        swapStatic(AppServices.class, "watchList", oldWatchListService);
        swapStatic(SakugaVaultDatabase.class, "instance", oldDatabase);
        db.close();
    }

    /** Sets a private static field and gives back what was in it before. */
    private static Object swapStatic(Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        Object old = field.get(null);
        field.set(null, value);
        return old;
    }

    private void save(String animeId, String name, long addedAt) {
        WatchListTitle title = new WatchListTitle();
        title.userId = userId;
        title.animeId = animeId;
        title.title = name;
        title.posterImageUrl = null; // no poster, so Glide doesn't try the network
        title.videoLink = "/watch/" + animeId;
        title.addedAt = addedAt;

        WatchListMetadata metadata = new WatchListMetadata();
        metadata.userId = userId;
        metadata.animeId = animeId;
        metadata.episodeCount = 12;
        metadata.runtimeMinutes = 24;
        metadata.savedAt = addedAt;

        dao.save(title, metadata);
    }

    /**
     * Room loads and deletes on background threads that Espresso doesn't wait for,
     * so this keeps retrying the check for up to 5 seconds before giving up.
     */
    private static void eventually(Runnable check) {
        long giveUpAt = SystemClock.uptimeMillis() + 5_000;
        while (true) {
            try {
                check.run();
                return;
            } catch (AssertionError e) {
                if (SystemClock.uptimeMillis() > giveUpAt) {
                    throw e;
                }
                SystemClock.sleep(100);
            }
        }
    }

    /** Matches the list when the row at this position shows this title. */
    private static Matcher<View> hasTitleAt(int position, String expected) {
        return new BoundedMatcher<View, RecyclerView>(RecyclerView.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("row " + position + " titled \"" + expected + "\"");
            }

            @Override
            protected boolean matchesSafely(RecyclerView list) {
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
                if (holder == null) {
                    return false;
                }
                TextView title = holder.itemView.findViewById(R.id.wlTitle);
                return expected.contentEquals(title.getText());
            }
        };
    }

    /** Matches the list when it has exactly this many rows. */
    private static Matcher<View> hasRowCount(int count) {
        return new BoundedMatcher<View, RecyclerView>(RecyclerView.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText(count + " rows");
            }

            @Override
            protected boolean matchesSafely(RecyclerView list) {
                return list.getAdapter() != null && list.getAdapter().getItemCount() == count;
            }
        };
    }

    /** Taps the Remove button inside one row (we don't have espresso-contrib's RecyclerViewActions). */
    private static ViewAction tapRemoveAt(int position) {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(RecyclerView.class);
            }

            @Override
            public String getDescription() {
                return "tap Remove on row " + position;
            }

            @Override
            public void perform(UiController uiController, View view) {
                RecyclerView list = (RecyclerView) view;
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
                if (holder == null) {
                    throw new AssertionError("row " + position + " isn't on screen");
                }
                holder.itemView.findViewById(R.id.btnRemove).performClick();
                uiController.loopMainThreadUntilIdle();
            }
        };
    }

    @Test
    public void seededRowsShowNewestFirst() {
        eventually(() -> onView(withId(R.id.tvHeader)).check(matches(withText("My Watchlist (3)"))));

        onView(withId(R.id.watchList))
                .check(matches(hasRowCount(3)))
                .check(matches(hasTitleAt(0, "Newest Show")))
                .check(matches(hasTitleAt(1, "Middle Show")))
                .check(matches(hasTitleAt(2, "Older Show")));
    }

    @Test
    public void removeDeletesOnlyThatRow() {
        eventually(() -> onView(withId(R.id.tvHeader)).check(matches(withText("My Watchlist (3)"))));

        // row 1 is "Middle Show" (newest first)
        onView(withId(R.id.watchList)).perform(tapRemoveAt(1));
        onView(withText("Remove from watchlist?")).inRoot(isDialog()).check(matches(isDisplayed()));
        onView(withText("“Middle Show” will be removed from this phone's watchlist."))
                .inRoot(isDialog()).check(matches(isDisplayed()));
        onView(withText("Remove")).inRoot(isDialog()).perform(click());

        // the delete runs on the service's own thread, then Room's LiveData redraws the list
        eventually(() -> onView(withId(R.id.tvHeader)).check(matches(withText("My Watchlist (2)"))));
        onView(withId(R.id.watchList))
                .check(matches(hasRowCount(2)))
                .check(matches(hasTitleAt(0, "Newest Show")))
                .check(matches(hasTitleAt(1, "Older Show")));

        // and it's really gone from the database, not just hidden
        assertNull(dao.find(userId, "middle"));
        assertNotNull(dao.find(userId, "newest"));
        assertNotNull(dao.find(userId, "older"));
    }
}
