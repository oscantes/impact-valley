package com.impactvalley.mobile;

/** Checks the clock, twilight transitions, and automatic lighting over a day. */
public final class DayNightCycleTest {
    private static int checks;

    public static void main(String[] args) {
        WeatherSystem weather = new WeatherSystem(137L);
        near(weather.timeOfDayHours(), 12f, .001f, "the drive starts in daylight");
        check(weather.daylightFraction() > .99f, "afternoon starts at full daylight");
        check(weather.lightLevel() > .7f, "the starting scene is bright");
        check(!weather.headlightsRequired(), "headlights start off in daylight");

        float previous = weather.lightLevel();
        for (int second = 1; second <= 1080; second++) {
            weather.step(1f);
            float light = weather.lightLevel();
            check(Float.isFinite(light) && light >= .08f && light <= 1f,
                    "ambient light stays finite and bounded");
            check(Math.abs(light - previous) < .035f,
                    "twilight and weather must not pop between seconds");
            previous = light;
            if (second == 360) {
                check(weather.daylightFraction() == 0f, "the sun has set by 20:00");
                check(light < .2f, "night reduces scene brightness");
                check(weather.headlightsRequired(), "headlights turn on at night");
            }
            if (second == 900) {
                check(weather.daylightFraction() > .85f, "sunrise restores daylight");
                check(!weather.headlightsRequired(), "headlights turn off after sunrise");
            }
        }
        near(weather.timeOfDayHours(), 12f, .001f, "the clock wraps after one day");
        check(weather.daylightFraction() > .99f, "daylight returns after the cycle");

        WeatherSystem replay = new WeatherSystem(137L);
        replay.step(1080f);
        near(replay.lightLevel(), weather.lightLevel(), .0001f,
                "catch-up reproduces the same final sky");
        weather.reset();
        near(weather.timeOfDayHours(), 12f, .001f, "reset restarts the clock");
        check(!weather.headlightsRequired(), "reset returns to daytime lighting");
        System.out.println("Day-night cycle tests passed (" + checks + " checks)");
    }

    private static void near(float actual, float expected, float tolerance,
                             String reason) {
        check(Math.abs(actual - expected) <= tolerance,
                reason + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean truth, String reason) {
        checks++;
        if (!truth) throw new AssertionError(reason);
    }
}
