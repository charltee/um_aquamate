package com.example.um_aquamate;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.webkit.WebView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicBoolean;

@RunWith(AndroidJUnit4.class)
public class CampusMapTest {

    @Test
    public void sampleDetailsCanBeOpenedAndReturnedFromCampusMap() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.mapArea)).check(matches(isDisplayed()));
            onView(withId(R.id.btnRecenterCampus)).check(matches(isDisplayed()));
            onView(withId(R.id.btnOpenPinDetail)).perform(click());
            onView(withText(R.string.detail_title)).check(matches(isDisplayed()));
            pressBack();
            onView(withId(R.id.mapArea)).check(matches(isDisplayed()));
            onView(withId(R.id.btnRecenterCampus)).perform(click());
        }
    }

    @Test
    public void mapScreenSurvivesActivityRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.recreate();
            onView(withId(R.id.mapArea)).check(matches(isDisplayed()));
            onView(withId(R.id.btnRecenterCampus)).perform(click());
            onView(withId(R.id.btnOpenPinDetail)).perform(click());
            onView(withText(R.string.detail_title)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void failedMapPageOffersRetry() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                WebView map = activity.findViewById(R.id.campusMapWebView);
                map.stopLoading();
                // A blocked local port fails deterministically without a remote test service.
                map.loadUrl("https://127.0.0.1:1/");
            });
            waitUntilShown(scenario, R.id.btnRetryMap);
            onView(withId(R.id.mapErrorMessage))
                    .check(matches(withText(R.string.map_error_message)));
            onView(withId(R.id.btnOpenCampusMap)).check(matches(isDisplayed()));
            onView(withId(R.id.btnRetryMap)).perform(click());
            waitUntilShown(scenario, R.id.campusMapWebView);
        }
    }

    private static void waitUntilShown(ActivityScenario<MainActivity> scenario, int viewId) {
        AtomicBoolean shown = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 10000;
        do {
            scenario.onActivity(activity -> shown.set(activity.findViewById(viewId).isShown()));
            if (shown.get()) {
                return;
            }
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        assertTrue("Expected the map state to become visible", shown.get());
    }
}
