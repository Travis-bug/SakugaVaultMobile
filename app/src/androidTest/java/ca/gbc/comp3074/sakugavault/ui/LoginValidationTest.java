package ca.gbc.comp3074.sakugavault.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import android.content.Context;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.rule.GrantPermissionRule;

import com.google.android.material.textfield.TextInputLayout;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import ca.gbc.comp3074.sakugavault.LoginActivity;
import ca.gbc.comp3074.sakugavault.R;
import ca.gbc.comp3074.sakugavault.api.LocalNetworkAccess;
import ca.gbc.comp3074.sakugavault.data.SessionStore;

/**
 * Espresso tests for the Sign In form's checks (FR-01).
 * These don't need the back end: the form is checked on the phone before anything is sent.
 *
 * How we know the API wasn't called: LoginActivity.submit() shows the spinner and disables the
 * button (setLoading(true)) right before it calls the auth service. So if the spinner is still
 * hidden and the button still works after tapping Sign In, the code stopped before the API call.
 */
@RunWith(AndroidJUnit4.class)
public class LoginValidationTest {

    // Android 17 asks for local network access when the login screen opens. A system dialog
    // would cover the screen and break Espresso, so the permission is granted up front.
    @Rule
    public GrantPermissionRule localNetwork = GrantPermissionRule.grant(LocalNetworkAccess.PERMISSION);

    private ActivityScenario<LoginActivity> scenario;

    @Before
    public void openSignedOut() {
        // If a session is saved, LoginActivity skips straight to Home, so sign out locally first.
        Context context = ApplicationProvider.getApplicationContext();
        SessionStore.clear(context);
        scenario = ActivityScenario.launch(LoginActivity.class);
    }

    @After
    public void close() {
        scenario.close();
    }

    /** Matches a TextInputLayout that shows this error text under the field. */
    private static Matcher<View> hasFieldError(String expected) {
        return new BoundedMatcher<View, TextInputLayout>(TextInputLayout.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("field error \"" + expected + "\"");
            }

            @Override
            protected boolean matchesSafely(TextInputLayout layout) {
                return layout.getError() != null && expected.equals(layout.getError().toString());
            }
        };
    }

    /** Matches a TextInputLayout with no error showing. */
    private static Matcher<View> hasNoFieldError() {
        return new BoundedMatcher<View, TextInputLayout>(TextInputLayout.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("no field error");
            }

            @Override
            protected boolean matchesSafely(TextInputLayout layout) {
                return layout.getError() == null;
            }
        };
    }

    /** The spinner is hidden and Sign In can still be pressed, so no request was started. */
    private static void assertNoApiCall() {
        onView(withId(R.id.progress)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        onView(withId(R.id.btnSubmit)).check(matches(isEnabled()));
    }

    @Test
    public void shortPasswordShowsAFieldErrorAndDoesNotCallTheApi() {
        onView(withId(R.id.etIdentifier)).perform(replaceText("zuheb"), closeSoftKeyboard());
        onView(withId(R.id.etPassword)).perform(replaceText("seven77"), closeSoftKeyboard()); // 7 characters
        onView(withId(R.id.btnSubmit)).perform(click());

        onView(withId(R.id.tilPassword)).check(matches(hasFieldError("Password must be at least 8 characters")));
        onView(withId(R.id.tilIdentifier)).check(matches(hasNoFieldError()));
        onView(withId(R.id.tvError))
                .check(matches(isDisplayed()))
                .check(matches(withText("Couldn't sign in. Check your username and password.")));
        assertNoApiCall();
    }

    @Test
    public void emptyUsernameShowsItsOwnError() {
        // the password is fine here, so the only error should be the username one
        onView(withId(R.id.etPassword)).perform(replaceText("longenough1"), closeSoftKeyboard());
        onView(withId(R.id.btnSubmit)).perform(click());

        onView(withId(R.id.tilIdentifier)).check(matches(hasFieldError("Enter your username or email")));
        onView(withId(R.id.tilPassword)).check(matches(hasNoFieldError()));
        assertNoApiCall();
    }
}
