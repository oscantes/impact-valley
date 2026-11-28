package com.impactvalley.mobile;

/** Thermal scenarios guard against impossible highway cooling and ineffective upgrades. */
public final class EngineThermalModelTest {
    private static final float DT = 1f / 120f;

    public static void main(String[] args) {
        float highway = run(82f, 5300f, 1f, .75f, 80f, 0, 0f, 0f, 90f);
        float upgraded = run(82f, 5300f, 1f, .75f, 80f, 5, 0f, 0f, 90f);
        check(highway > 82f && highway < 112f,
                "a full-throttle highway run should stay warm but avoid overheating: " + highway);
        check(upgraded >= 83f && upgraded < highway - .7f,
                "radiator upgrades should lower load temperature without overcooling: " + upgraded);

        float crawling = run(82f, 5300f, 1f, .75f, 3f, 0, 0f, 0f, 90f);
        float damaged = run(82f, 5300f, 1f, .75f, 30f, 0, 1f, 1f, 90f);
        float intact = run(82f, 5300f, 1f, .75f, 30f, 0, 0f, 0f, 90f);
        check(crawling > highway + 12f,
                "a low-airflow loaded engine should run hotter than on the open road");
        check(damaged > intact + 7f,
                "a crushed front cooling pack should materially raise temperature");

        float idle = run(82f, 900f, 0f, 0f, 0f, 0, 0f, 0f, 90f);
        check(idle >= 82f && idle < 110f,
                "the thermostat should keep a stopped engine near its operating range");
        check(Float.isFinite(EngineThermalModel.step(Float.NaN, Float.NaN,
                1f, Float.NaN, Float.NaN, Float.NaN, 99,
                Float.NaN, Float.NaN, DT)),
                "malformed state must not poison the physics step");
        System.out.printf(java.util.Locale.US,
                "Engine thermal scenarios passed: highway %.1f C, upgraded %.1f C, "
                        + "crawl %.1f C, damaged %.1f C, idle %.1f C%n",
                highway, upgraded, crawling, damaged, idle);
    }

    private static float run(float initial, float rpm, float throttle,
                             float boost, float speed, int coolingLevel,
                             float frontDamage, float hoodDamage, float seconds) {
        float temperature = initial;
        for (int tick = 0; tick < (int) (seconds / DT); tick++)
            temperature = EngineThermalModel.step(temperature, rpm, throttle,
                    boost, speed, 22f, coolingLevel, frontDamage, hoodDamage, DT);
        return temperature;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
