package com.example.um_aquamate;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assume.assumeFalse;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CampusMapTest {

    @Test
    public void missingKeyShowsSetupAndAllowsReturnFromDetails() {
        assumeFalse(InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getResources().getBoolean(R.bool.maps_api_key_configured));

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.mapSetupMessage))
                    .check(matches(withText(R.string.map_setup_message)));
            onView(withId(R.id.btnOpenCampusMap)).check(matches(isDisplayed()));
            onView(withId(R.id.btnOpenPinDetail)).perform(click());
            onView(withText(R.string.detail_title)).check(matches(isDisplayed()));
            pressBack();
            onView(withId(R.id.mapSetupMessage)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void mapScreenSurvivesActivityRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.recreate();
            onView(withId(R.id.mapArea)).check(matches(isDisplayed()));
            onView(withId(R.id.btnOpenPinDetail)).perform(click());
            onView(withText(R.string.detail_title)).check(matches(isDisplayed()));
        }
    }
}
