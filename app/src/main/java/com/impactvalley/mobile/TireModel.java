package com.impactvalley.mobile;

/**
 * Four independent tires with tread heat, carcass heat, wear, inflation, and
 * sidewall damage. The caller owns one State per vehicle and updates each wheel
 * once per fixed physics step, after the wheel angular speed has been solved.
 */
final class TireModel {
    static final int WHEEL_COUNT = 4;
    static final float AMBIENT_C = 22f;
    static final float DEFAULT_COLD_PRESSURE_KPA = 230f;

    /** BeamNG-style tire compounds stored in car.upgradeTires (0..5). */
    static final int COMPOUND_STANDARD = 0;
    static final int COMPOUND_WET = 1;
    static final int COMPOUND_RALLY = 2;
    static final int COMPOUND_SPORT = 3;
    static final int COMPOUND_SEMI_SLICK = 4;
    static final int COMPOUND_RACE_SLICK = 5;
    static final int COMPOUND_COUNT = 6;

    private static final String[] COMPOUND_NAMES = {
            "STANDARD", "WET (RAIN)", "RALLY", "SPORT", "SEMI-SLICK", "RACE SLICK"
    };
    private static final String[] COMPOUND_SHORT_NAMES = {
            "STANDARD", "WET", "RALLY", "SPORT", "SEMI-SLICK", "RACE SLICK"
    };
    private static final String[] COMPOUND_DESCRIPTIONS = {
            "All-season street · balanced dry/wet grip & long tread life",
            "Full rain tire · best wet & standing-water grip, overheats on dry",
            "Off-road / gravel · best dirt & grass grip, soft on tarmac",
            "UHP street · +14% dry grip, crisp turn-in, usable in light rain",
            "Track-day R-compound · +30% dry grip, needs heat, poor in rain",
            "Competition slick · +46% peak dry grip, cold-slippery, hydroplanes"
    };
    private static final float[] COMPOUND_DRY_GRIP = {
            1.00f, 0.95f, 0.90f, 1.14f, 1.30f, 1.46f
    };
    private static final float[] COMPOUND_GRAVEL_SCALE = {
            1.00f, 1.14f, 1.38f, 0.86f, 0.62f, 0.50f
    };
    private static final float[] COMPOUND_GRASS_SCALE = {
            1.02f, 1.12f, 1.40f, 0.90f, 0.76f, 0.69f
    };
    private static final float[] COMPOUND_STIFFNESS = {
            0.95f, 0.90f, 0.84f, 1.12f, 1.28f, 1.40f
    };
    private static final float[] COMPOUND_PACEJKA_E = {
            -0.22f, -0.20f, -0.24f, -0.16f, -0.09f, -0.04f
    };
    private static final float[] COMPOUND_ROLL_RESIST_SCALE = {
            1.00f, 1.08f, 1.12f, 0.98f, 0.96f, 0.94f
    };
    private static final float[] COMPOUND_OPT_TEMP_C = {
            45f, 34f, 48f, 56f, 74f, 82f
    };
    private static final float[] COMPOUND_HOT_MARGIN_C = {
            24f, 16f, 24f, 22f, 20f, 18f
    };
    private static final float[] COMPOUND_COLD_PENALTY = {
            0.0012f, 0.0008f, 0.0012f, 0.0016f, 0.0022f, 0.0026f
    };
    private static final float[] COMPOUND_HOT_PENALTY = {
            0.0030f, 0.0055f, 0.0030f, 0.0032f, 0.0036f, 0.0040f
    };
    private static final float[] COMPOUND_WEAR_RATE = {
            0.80f, 1.45f, 0.78f, 1.05f, 1.35f, 1.50f
    };
    private static final float[] COMPOUND_WET_PENALTY = {
            0.20f, 0.06f, 0.16f, 0.25f, 0.44f, 0.62f
    };
    private static final float[] COMPOUND_HYDROPLANE_SCALE = {
            0.88f, 0.34f, 0.68f, 1.00f, 1.55f, 2.15f
    };
    private static final float[] COMPOUND_WET_FLOOR = {
            0.48f, 0.78f, 0.56f, 0.45f, 0.28f, 0.18f
    };

    private static final float ATMOSPHERE_KPA = 101.325f;
    private static final float KELVIN_OFFSET = 273.15f;
    private static final float GAS_REFERENCE_K = AMBIENT_C + KELVIN_OFFSET;

    static int normalizeCompound(int compound) {
        return Math.max(0, Math.min(COMPOUND_COUNT - 1, compound));
    }

    static String compoundName(int compound) {
        return COMPOUND_NAMES[normalizeCompound(compound)];
    }

    static String compoundShortName(int compound) {
        return COMPOUND_SHORT_NAMES[normalizeCompound(compound)];
    }

    static String compoundDescription(int compound) {
        return COMPOUND_DESCRIPTIONS[normalizeCompound(compound)];
    }

    static float corneringStiffnessScale(int compound) {
        return COMPOUND_STIFFNESS[normalizeCompound(compound)];
    }

    static float pacejkaCurvatureE(int compound) {
        return COMPOUND_PACEJKA_E[normalizeCompound(compound)];
    }

    static float rollingResistanceScale(int compound) {
        return COMPOUND_ROLL_RESIST_SCALE[normalizeCompound(compound)];
    }

    static float surfaceGripScale(int compound, float asphaltBlend, float gravelBlend) {
        int c = normalizeCompound(compound);
        float asphalt = clamp(asphaltBlend, 0f, 1f);
        float gravel = clamp(gravelBlend, 0f, 1f - asphalt);
        float grass = Math.max(0f, 1f - asphalt - gravel);
        return asphalt + gravel * COMPOUND_GRAVEL_SCALE[c]
                + grass * COMPOUND_GRASS_SCALE[c];
    }

    static float wetPenalty(int compound) {
        return COMPOUND_WET_PENALTY[normalizeCompound(compound)];
    }

    static float hydroplaneScale(int compound) {
        return COMPOUND_HYDROPLANE_SCALE[normalizeCompound(compound)];
    }

    static float wetFloor(int compound) {
        return COMPOUND_WET_FLOOR[normalizeCompound(compound)];
    }

    static final class State {
        final float[] treadC = new float[WHEEL_COUNT];
        final float[] carcassC = new float[WHEEL_COUNT];
        /** Fraction of the originally inflated gas mass still inside the tire. */
        final float[] gasFraction = new float[WHEEL_COUNT];
        /** Tire pressure above atmosphere, in kilopascals. */
        final float[] pressureKpa = new float[WHEEL_COUNT];
        /** 0 is fresh tread; 1 is worn to the casing. */
        final float[] wear = new float[WHEEL_COUNT];
        /** 0 is an intact sidewall; 1 is failed. */
        final float[] sidewallDamage = new float[WHEEL_COUNT];
        final float[] leakRatePerSecond = new float[WHEEL_COUNT];
        final float[] coldPressureKpa = new float[WHEEL_COUNT];

        State() {
            reset();
        }

        void reset() {
            for (int wheel = 0; wheel < WHEEL_COUNT; wheel++) repairWheel(wheel);
        }

        void repairWheel(int wheel) {
            checkWheel(wheel);
            treadC[wheel] = AMBIENT_C;
            carcassC[wheel] = AMBIENT_C;
            gasFraction[wheel] = 1f;
            pressureKpa[wheel] = DEFAULT_COLD_PRESSURE_KPA;
            wear[wheel] = 0f;
            sidewallDamage[wheel] = 0f;
            leakRatePerSecond[wheel] = 0f;
            coldPressureKpa[wheel] = DEFAULT_COLD_PRESSURE_KPA;
        }
    }

    private TireModel() { }

    /**
     * Advances one wheel without allocating. Speeds are signed metres/second in
     * the wheel's rolling/lateral axes. A spinning wheel heats the tire even when
     * the vehicle is stationary; an airborne wheel cools without wearing.
     * Road grip is the material baseline returned by RoadNetwork.surfaceGrip.
     */
    static void step(State state, int wheel, float dt, float normalForceN,
                     float longitudinalSpeedMps, float lateralSpeedMps,
                     float wheelSurfaceSpeedMps, float roadGrip,
                     int tireUpgradeLevel) {
        step(state, wheel, dt, normalForceN, longitudinalSpeedMps, lateralSpeedMps,
                wheelSurfaceSpeedMps, roadGrip, tireUpgradeLevel, 0f);
    }

    static void step(State state, int wheel, float dt, float normalForceN,
                     float longitudinalSpeedMps, float lateralSpeedMps,
                     float wheelSurfaceSpeedMps, float roadGrip,
                     int tireUpgradeLevel, float surfaceWetness) {
        checkWheel(wheel);
        if (dt <= 0f) return;
        float ambient = AMBIENT_C;
        float wetness = clamp(surfaceWetness, 0f, 1f);
        float speed = hypot(longitudinalSpeedMps, lateralSpeedMps);
        float roughness = roughness(roadGrip);
        float load = clamp(normalForceN, 0f, 28000f);
        float slide = load > 0f ? Math.min(85f,
                hypot(wheelSurfaceSpeedMps - longitudinalSpeedMps,
                        lateralSpeedMps)) : 0f;

        // Rolling deflection warms the casing. Sliding mostly heats the tread;
        // standing water cools the contact patch, keeping rain tires in window
        // while dry tarmac pushes soft wet compounds into overheating.
        float rollingPowerW = load * speed * (.012f + .015f * roughness);
        float slidingPowerW = load * clamp(roadGrip, .45f, 1.2f) * slide;
        float tread = state.treadC[wheel];
        float carcass = state.carcassC[wheel];
        float waterCooling = load > 0f ? wetness * (.055f + .0038f * speed) : 0f;
        float treadRate = .14f * slidingPowerW / 8000f
                + .20f * rollingPowerW / 8000f
                + .035f * (carcass - tread)
                - (.008f + .00035f * speed + .002f * roughness + waterCooling)
                * (tread - ambient);
        float casingRate = .035f * slidingPowerW / 8500f
                + .82f * rollingPowerW / 8500f
                + .015f * (tread - carcass)
                - (.002f + .00004f * speed) * (carcass - ambient);
        state.treadC[wheel] = clamp(tread + treadRate * dt, -20f, 180f);
        state.carcassC[wheel] = clamp(carcass + casingRate * dt, -20f, 145f);

        // Ordinary distance wears slowly; locked-wheel and burnout energy is
        // expensive. Soft wet rubber wears rapidly on dry pavement, while water
        // lubricates and cools the tread in rain.
        int compound = normalizeCompound(tireUpgradeLevel);
        float optC = COMPOUND_OPT_TEMP_C[compound];
        float heatWear = 1f + clamp((state.treadC[wheel] - (optC + 30f)) / 55f, 0f, 1.4f);
        float wearRate = COMPOUND_WEAR_RATE[compound];
        if (compound == COMPOUND_WET) {
            wearRate *= 1f - 0.48f * wetness;
        }
        float distanceWear = load > 0f ? speed * dt
                * (1.0e-7f + 1.2e-7f * roughness) : 0f;
        float slidingWear = slidingPowerW * dt * heatWear / 25000000f;
        state.wear[wheel] = clamp(state.wear[wheel]
                + (distanceWear + slidingWear) * wearRate, 0f, 1f);

        // Pressure is calculated from the remaining gas mass and casing
        // temperature with the ideal-gas ratio. A puncture continues to leak.
        state.gasFraction[wheel] = clamp(state.gasFraction[wheel]
                * Math.max(0f, 1f - state.leakRatePerSecond[wheel] * dt), 0f, 1f);
        updatePressure(state, wheel);
    }

    /** Multiplier for the material grip already computed by RoadNetwork. */
    static float gripMultiplier(State state, int wheel, int tireUpgradeLevel) {
        checkWheel(wheel);
        int compound = normalizeCompound(tireUpgradeLevel);
        float optimumC = COMPOUND_OPT_TEMP_C[compound];
        float temperature = state.treadC[wheel];
        float coldPenalty = COMPOUND_COLD_PENALTY[compound]
                * Math.max(0f, optimumC - temperature);
        float hotPenalty = COMPOUND_HOT_PENALTY[compound]
                * Math.max(0f, temperature - optimumC - COMPOUND_HOT_MARGIN_C[compound]);
        float temperatureFactor = clamp(1f - coldPenalty - hotPenalty, .58f, 1f);

        float pressure = state.pressureKpa[wheel];
        float lowPressure = clamp((230f - pressure) / 230f, 0f, 1f);
        float highPressure = clamp((pressure - 260f) / 130f, 0f, 1f);
        float pressureFactor = 1f - .43f * lowPressure - .09f * highPressure;
        float wearFactor = 1f - .44f * state.wear[wheel];
        float sidewallFactor = 1f - .26f * state.sidewallDamage[wheel];
        return clamp(COMPOUND_DRY_GRIP[compound] * temperatureFactor
                * pressureFactor * wearFactor * sidewallFactor, .18f, 1.56f);
    }

    /** Signed force opposing rolling motion; asphalt, gravel, grass differ. */
    static float rollingResistanceN(State state, int wheel, float normalForceN,
                                    float speedMps, float roadGrip) {
        checkWheel(wheel);
        if (normalForceN <= 0f || Math.abs(speedMps) < .08f) return 0f;
        float roughness = roughness(roadGrip);
        float lowPressure = clamp((190f - state.pressureKpa[wheel]) / 190f,
                0f, 1f);
        float coefficient = (.012f + .025f * roughness)
                * (1f + 1.8f * lowPressure + .30f * state.sidewallDamage[wheel]);
        return -Math.signum(speedMps) * normalForceN * coefficient;
    }

    /** One-time hit, with severity from 0 to 1. Significant hits can puncture. */
    static void applyImpact(State state, int wheel, float severity) {
        checkWheel(wheel);
        float hit = clamp(severity, 0f, 1f);
        state.sidewallDamage[wheel] = clamp(state.sidewallDamage[wheel]
                + .52f * Math.max(0f, hit - .20f), 0f, 1f);
        state.leakRatePerSecond[wheel] = clamp(state.leakRatePerSecond[wheel]
                + .018f * Math.max(0f, hit - .45f), 0f, .035f);
        state.gasFraction[wheel] *= 1f - .16f * Math.max(0f, hit - .65f);
        updatePressure(state, wheel);
    }

    /** Inflates a warm tire to the requested current gauge pressure. */
    static void inflate(State state, int wheel, float pressureKpa) {
        checkWheel(wheel);
        float target = clamp(pressureKpa, 100f, 320f);
        float gasTemperatureK = state.carcassC[wheel] + KELVIN_OFFSET;
        state.gasFraction[wheel] = clamp((target + ATMOSPHERE_KPA)
                * GAS_REFERENCE_K
                / ((state.coldPressureKpa[wheel] + ATMOSPHERE_KPA)
                * gasTemperatureK), 0f, 2f);
        updatePressure(state, wheel);
    }

    private static void updatePressure(State state, int wheel) {
        float absolute = (state.coldPressureKpa[wheel] + ATMOSPHERE_KPA)
                * state.gasFraction[wheel]
                * (state.carcassC[wheel] + KELVIN_OFFSET) / GAS_REFERENCE_K;
        state.pressureKpa[wheel] = clamp(absolute - ATMOSPHERE_KPA, 0f, 400f);
    }

    private static float roughness(float roadGrip) {
        // RoadNetwork's dry asphalt, gravel, and grass values are 1.07/.86/.65.
        return clamp((1.07f - roadGrip) / .42f, 0f, 1f);
    }

    private static float hypot(float x, float y) {
        return (float) Math.sqrt(x * x + y * y);
    }

    private static int upgradeLevel(int level) {
        return Math.max(0, Math.min(5, level));
    }

    private static void checkWheel(int wheel) {
        if (wheel < 0 || wheel >= WHEEL_COUNT)
            throw new IndexOutOfBoundsException("wheel " + wheel);
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
