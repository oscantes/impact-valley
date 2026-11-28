package com.impactvalley.mobile;

/** Coolant heat balance with a thermostat, radiator airflow, and electric fan. */
public final class EngineThermalModel {
    private EngineThermalModel() { }

    /**
     * Advances one coolant temperature. Rates are expressed in degrees C per
     * second before the lumped engine/coolant thermal-mass factor is applied.
     * A closed thermostat limits radiator flow near normal operating temperature.
     */
    public static float step(float temperatureC, float rpm, float throttle,
                             float turboSpool, float speedMps, float ambientC,
                             int coolingLevel,
                             float frontDamage, float hoodDamage, float dt) {
        if (!(dt > 0f) || !Float.isFinite(dt)) return finite(temperatureC, 82f);
        dt = Math.min(dt, .05f);
        float temperature = clamp(finite(temperatureC, 82f), 20f, 165f);
        float revFraction = clamp(finite(rpm, 900f) / 6500f, 0f, 1.3f);
        float load = clamp(finite(throttle, 0f), 0f, 1f)
                * (.45f + .55f * revFraction);
        float boost = clamp(finite(turboSpool, 0f), 0f, 1f);
        float heat = .85f + 2.6f * load + 1.5f * boost;

        float thermostat = smoothstep(83f, 103f, temperature);
        float ambient = clamp(finite(ambientC, 22f), -20f, 50f);
        float airflow = .014f + .00085f * clamp(finite(speedMps, 0f), 0f, 110f);
        float fan = .012f * smoothstep(95f, 112f, temperature);
        int level = Math.max(0, Math.min(5, coolingLevel));
        float radiatorIntegrity = clamp(1f - .35f * clamp(finite(frontDamage, 0f), 0f, 1f)
                - .45f * clamp(finite(hoodDamage, 0f), 0f, 1f), .35f, 1f);
        float cooling = (airflow * (1f + .13f * level) + fan)
                * Math.max(0f, temperature - ambient)
                * thermostat * radiatorIntegrity;
        return clamp(temperature + (heat - cooling) * .35f * dt, 20f, 165f);
    }

    private static float finite(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    private static float smoothstep(float low, float high, float x) {
        float t = clamp((x - low) / (high - low), 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
