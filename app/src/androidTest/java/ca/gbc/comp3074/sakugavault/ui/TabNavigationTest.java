package ca.gbc.comp3074.sakugavault.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.rule.GrantPermissionRule;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import ca.gbc.comp3074.sakugavault.MainActivity;
import ca.gbc.comp3074.sakugavault.R;
import ca.gbc.comp3074.sakugavault.api.LocalNetworkAccess;
import ca.gbc.comp3074.sakugavault.data.SessionStore;

/**
 * Espresso tests for the bottom bar on the main screen (Home, Search, Profile).
 * MainActivity doesn't check for a session, and it only sends you to sign in on a 401,
 * so with the back end off the screens still open (Home just can't load its posters).
 */
@RunWith(AndroidJUnit4.class)
public class TabNavigationTest {

    // same as the login test: stop the Android 17 local network dialog from covering the screen
    @Rule
    public GrantPermissionRule localNetwork = GrantPermissionRule.grant(LocalNetworkAccess.PERMISSION);

    private ActivityScenario<MainActivity> scenario;

    @Before
    public void openMainScreen() {
        // signed out on purpose, so Profile always shows the "Guest" name
        Context context = ApplicationProvider.getApplicationContext();
        SessionStore.clear(context);
        scenario = ActivityScenario.launch(MainActivity.class);
    }

    @After
    public void close() {
        // put the rotation back so the next test starts in portrait
        scenario.onActivity(activity ->
                activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED));
        scenario.close();
    }

    /** Matches the bottom bar when this tab is the selected one. */
    private static Matcher<View> hasSelectedTab(int itemId) {
        return new BoundedMatcher<View, BottomNavigationView>(BottomNavigationView.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("selected tab id " + itemId);
            }

            @Override
            protected boolean matchesSafely(BottomNavigationView nav) {
                return nav.getSelectedItemId() == itemId;
            }
        };
    }

    @Test
    public void bottomBarGoesHomeThenSearchThenProfile() {
        // Home is the first tab when the app opens
        onView(withId(R.id.bottomNav)).check(matches(hasSelectedTab(R.id.nav_home)));
        onView(withId(R.id.btnSearch)).check(matches(isDisplayed()));

        onView(withId(R.id.nav_search)).perform(click());
        onView(withId(R.id.bottomNav)).check(matches(hasSelectedTab(R.id.nav_search)));
        onView(withId(R.id.etSearch)).check(matches(isDisplayed()));

        onView(withId(R.id.nav_profile)).perform(click());
        onView(withId(R.id.bottomNav)).check(matches(hasSelectedTab(R.id.nav_profile)));
        onView(withId(R.id.tvDisplayName))
                .check(matches(isDisplayed()))
                .check(matches(withText("Guest")));
    }

    @Test
    public void selectedTabSurvivesRotation() {
        onView(withId(R.id.nav_search)).perform(click());
        onView(withId(R.id.etSearch)).check(matches(isDisplayed()));

        // MainActivity doesn't handle config changes itself, so this really destroys
        // and rebuilds the activity, same as turning the phone sideways
        scenario.onActivity(activity ->
                activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));

        // the onView checks wait for the new activity, then we make sure it actually turned
        onView(withId(R.id.bottomNav)).check(matches(hasSelectedTab(R.id.nav_search)));
        scenario.onActivity(activity -> assertEquals(Configuration.ORIENTATION_LANDSCAPE,
                activity.getResources().getConfiguration().orientation));

        // still on Search, not reset back to Home
        onView(withId(R.id.etSearch)).check(matches(isDisplayed()));
    }
}
