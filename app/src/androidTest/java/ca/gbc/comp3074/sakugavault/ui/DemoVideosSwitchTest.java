package ca.gbc.comp3074.sakugavault.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isNotChecked;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.rule.GrantPermissionRule;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.ArrayList;

import ca.gbc.comp3074.sakugavault.R;
import ca.gbc.comp3074.sakugavault.WatchActivity;
import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.api.LocalNetworkAccess;
import ca.gbc.comp3074.sakugavault.api.dto.EpisodeListResponseDto;
import ca.gbc.comp3074.sakugavault.api.dto.ResolvedPlaybackDto;
import ca.gbc.comp3074.sakugavault.api.dto.WatchPageDto;
import ca.gbc.comp3074.sakugavault.data.PlaybackPrefs;
import ca.gbc.comp3074.sakugavault.services.AppServices;
import ca.gbc.comp3074.sakugavault.services.watch.IWatchPageService;

/**
 * Espresso tests for the "Demo videos" switch on the title page (saved in PlaybackPrefs).
 *
 * The switch sits inside the details panel, which only shows once GET /api/watch/{id} works.
 * The back end is off for these tests, so a small fake page service is swapped into
 * AppServices.watchPage with reflection (test code only, nothing in app/src/main changed),
 * the same way WatchListScreenTest swaps the database. The old service is put back afterwards.
 *
 * "Restart" here means closing the activity and opening a brand new one. recreate() wouldn't
 * prove anything, because the switch saves its own checked state in the instance state bundle.
 */
@RunWith(AndroidJUnit4.class)
public class DemoVideosSwitchTest {

    // same as the other UI tests: stop the Android 17 local network dialog from covering the screen
    @Rule
    public GrantPermissionRule localNetwork = GrantPermissionRule.grant(LocalNetworkAccess.PERMISSION);

    private static final String TEST_ID = "test-anime";

    private Context context;
    private Object oldWatchPageService;
    private ActivityScenario<WatchActivity> scenario;

    /** Pretends to be the back end: one made-up title, and nothing else works. */
    private static class FakeWatchPageService implements IWatchPageService {
        private final Handler main = new Handler(Looper.getMainLooper());

        @Override
        public void getWatchPage(String animeId, ApiCallback<WatchPageDto> callback) {
            WatchPageDto page = new WatchPageDto();
            page.id = TEST_ID;
            page.title = "Test Show";
            page.synopsis = "Made up for the Demo videos test.";
            page.runtimeMinutes = 24;
            page.episodeCount = 12;
            page.subAvailable = true;
            page.seasons = new ArrayList<>();
            page.comments = new ArrayList<>();
            page.similarAnime = new ArrayList<>();
            // the real service answers later on the main thread, so the fake does too
            main.post(() -> callback.onSuccess(page));
        }

        @Override
        public void getEpisodes(String animeId, ApiCallback<EpisodeListResponseDto> callback) {
            main.post(() -> callback.onError(new ApiError(0, "No back end in this test.")));
        }

        @Override
        public void resolvePlayback(String animeId, int episode, boolean dub,
                                    ApiCallback<ResolvedPlaybackDto> callback) {
            // with Demo videos off the page asks for a live stream; failing makes it fall back to a demo
            main.post(() -> callback.onError(new ApiError(0, "No back end in this test.")));
        }
    }

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        // start from the default (on), whatever an earlier run left behind
        PlaybackPrefs.setUseDemoVideos(context, true);
        oldWatchPageService = swapStatic(AppServices.class, "watchPage", new FakeWatchPageService());
    }

    @After
    public void tearDown() throws Exception {
        if (scenario != null) {
            scenario.close();
        }
        swapStatic(AppServices.class, "watchPage", oldWatchPageService);
        PlaybackPrefs.setUseDemoVideos(context, true); // put the default back for the next test
    }

    /** Sets a private static field and gives back what was in it before. */
    private static Object swapStatic(Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        Object old = field.get(null);
        field.set(null, value);
        return old;
    }

    /** Opens a brand new title page and waits until the fake title is showing. */
    private void openTitlePage() {
        Intent intent = new Intent(context, WatchActivity.class);
        intent.putExtra("anime_id", TEST_ID); // same key WatchActivity.start() uses (EXTRA_ID is private)
        scenario = ActivityScenario.launch(intent);
        onView(withId(R.id.tvTitle)).check(matches(withText("Test Show")));
    }

    /** Closes the page and opens a fresh one, so nothing comes from saved instance state. */
    private void restartTitlePage() {
        scenario.close();
        openTitlePage();
    }

    @Test
    public void turningDemoVideosOffIsRememberedAfterARestart() {
        openTitlePage();
        onView(withId(R.id.switchDemo)).perform(scrollTo()).check(matches(isChecked())); // default is on

        onView(withId(R.id.switchDemo)).perform(click());
        onView(withId(R.id.switchDemo)).check(matches(isNotChecked()));
        assertFalse(PlaybackPrefs.useDemoVideos(context));

        restartTitlePage();
        onView(withId(R.id.switchDemo))
                .perform(scrollTo())
                .check(matches(isDisplayed()))
                .check(matches(isNotChecked()));
        assertFalse(PlaybackPrefs.useDemoVideos(context));
    }

    @Test
    public void turningDemoVideosBackOnIsRememberedToo() {
        // the switch reads PlaybackPrefs when the page opens, so start it off
        PlaybackPrefs.setUseDemoVideos(context, false);
        openTitlePage();
        onView(withId(R.id.switchDemo)).perform(scrollTo()).check(matches(isNotChecked()));

        onView(withId(R.id.switchDemo)).perform(click());
        onView(withId(R.id.switchDemo)).check(matches(isChecked()));
        assertTrue(PlaybackPrefs.useDemoVideos(context));

        restartTitlePage();
        onView(withId(R.id.switchDemo)).perform(scrollTo()).check(matches(isChecked()));
        assertTrue(PlaybackPrefs.useDemoVideos(context));
    }
}
