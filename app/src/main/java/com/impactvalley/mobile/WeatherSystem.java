package com.impactvalley.mobile;

/**
 * Deterministic local weather and road moisture for the fixed-step simulation.
 *
 * <p>Forecasts are a pure function of seed and elapsed simulation time. A storm
 * approaches through cloud cover before the rain reaches the road. The three
 * ground materials store water independently, so the driving penalty continues
 * after the sky clears. The asphalt water film is a separate reservoir because
 * hydroplaning needs sustained heavy rain and road speed, not merely damp tires.
 * A single instance belongs to the world, and every per-frame operation avoids
 * object allocation.</p>
 */
public final class WeatherSystem {
    public static final int CLEAR = 0;
    public static final int OVERCAST = 1;
    public static final int DRIZZLE = 2;
    public static final int RAIN = 3;
    public static final int HEAVY_RAIN = 4;

    private static final String[] CONDITION_NAMES = {
            "Clear", "Overcast", "Drizzle", "Rain", "Heavy rain"
    };
    private static final double WEATHER_CELL_SECONDS = 340.0;
    private static final float MAX_RAIN_MM_PER_HOUR = 38f;
    private static final float MAX_ROAD_FILM_MM = 12f;
    private static final float MAX_INTEGRATION_STEP = 2f;
    private static final long SEED_MIX = 0x9E3779B97F4A7C15L;
    /** One complete in-game day takes eighteen minutes of driving time. */
    public static final float DAY_CYCLE_SECONDS = 1080f;
    public static final float START_TIME_HOURS = 12f;

    private long seed;
    private boolean allowInitialRain;
    private double elapsedSeconds;
    private float rainIntensity;
    private float cloudCover;
    private float lightLevel;
    private float daylightFraction;
    private float visibilityMeters;
    private float temperatureC;
    private float asphaltWetness;
    private float gravelWetness;
    private float grassWetness;
    private float asphaltWaterFilmMm;

    public WeatherSystem(long seed) {
        this.seed = seed;
        reset();
    }

    /** Replays the same weather from dry roads and the start of the forecast. */
    public void reset() {
        elapsedSeconds = 0.0;
        asphaltWetness = 0f;
        gravelWetness = 0f;
        grassWetness = 0f;
        asphaltWaterFilmMm = 0f;
        updateSky();
        if (allowInitialRain && rainIntensity > 0.04f) {
            asphaltWetness = clamp(rainIntensity * 0.68f, 0f, 0.85f);
            gravelWetness = clamp(rainIntensity * 0.58f, 0f, 0.80f);
            grassWetness = clamp(rainIntensity * 0.58f, 0f, 0.80f);
            asphaltWaterFilmMm = clamp(rainIntensity * 2.4f, 0f, MAX_ROAD_FILM_MM);
            updateSky();
        }
    }

    /** Assigns a fresh random weather seed and enables immediate random rain states for a new drive. */
    public void randomize(long newSeed) {
        this.seed = newSeed;
        this.allowInitialRain = true;
        reset();
    }

    public long seed() { return seed; }

    /**
     * Advances water storage. The bounded internal integration step prevents a
     * pause or slow frame from skipping a complete change in precipitation.
     */
    public void step(float seconds) {
        if (!Float.isFinite(seconds) || seconds <= 0f) return;
        // A single application frame should never advance by an entire day.
        // Capping a corrupt delta also keeps recovery work finite.
        seconds = Math.min(seconds, 3600f);
        double left = seconds;
        while (left > 0.000001) {
            float part = (float) Math.min(left, MAX_INTEGRATION_STEP);
            float incomingRain = rainAt(elapsedSeconds + part * .5);
            float incomingCloud = cloudAt(elapsedSeconds + part * .5,
                    incomingRain);
            float drying = 1f - incomingRain;
            float sunDrying = 1f + .40f
                    * daylightAt(elapsedSeconds + part * .5)
                    * (1f - incomingCloud);

            asphaltWetness = integrateReservoir(asphaltWetness,
                    .052f * incomingRain,
                    .0038f * drying * sunDrying, part);
            gravelWetness = integrateReservoir(gravelWetness,
                    .033f * incomingRain,
                    .0018f * drying * sunDrying, part);
            grassWetness = integrateReservoir(grassWetness,
                    .043f * incomingRain,
                    .0011f * drying * sunDrying, part);

            // Rain adds millimetres of water; crowned pavement drains even in
            // a storm. Sun and wind accelerate draining after rain stops.
            float rainMmPerSecond = MAX_RAIN_MM_PER_HOUR
                    * incomingRain / 3600f;
            float drainPerSecond = .00145f + .0032f * drying
                    * sunDrying;
            float filmDecay = (float) Math.exp(-drainPerSecond * part);
            asphaltWaterFilmMm = clamp(asphaltWaterFilmMm * filmDecay
                    + rainMmPerSecond * (1f - filmDecay)
                    / drainPerSecond, 0f, MAX_ROAD_FILM_MM);

            elapsedSeconds += part;
            left -= part;
        }
        updateSky();
    }

    /** Seconds since reset, using a double so long drives retain smooth fades. */
    public double elapsedSeconds() { return elapsedSeconds; }

    /** Aligns guest weather & day-night cycle with a multiplayer room host. */
    public void syncElapsed(double targetSeconds) {
        if (!Double.isFinite(targetSeconds) || targetSeconds < 0.0) return;
        double delta = targetSeconds - elapsedSeconds;
        if (Math.abs(delta) < 1.25) return;
        if (delta > 0.0 && delta <= 60.0) {
            step((float) delta);
        } else {
            elapsedSeconds = targetSeconds;
            updateSky();
        }
    }

    /** 0 for no rain and 1 for a downpour of about 38 mm/h. */
    public float rainIntensity() { return rainIntensity; }

    public float rainRateMmPerHour() {
        return MAX_RAIN_MM_PER_HOUR * rainIntensity;
    }

    public float cloudCover() { return cloudCover; }

    /** Linear sunlight level for a shader or scene-light multiplier. */
    public float lightLevel() { return lightLevel; }

    /** 0 at night and 1 in full daylight, with smooth dawn and dusk. */
    public float daylightFraction() { return daylightFraction; }

    /** Local in-game hour, from 0 inclusive to 24 exclusive. */
    public float timeOfDayHours() { return hourAt(elapsedSeconds); }

    /** Automatic exterior and instrument lighting follows the ambient sky. */
    public boolean headlightsRequired() { return lightLevel < .45f; }

    /** Meteorological sight distance, kept finite for fog and spray rendering. */
    public float visibilityMeters() { return visibilityMeters; }

    /** Ambient Celsius temperature for later tire and engine cooling. */
    public float temperatureC() { return temperatureC; }

    /** Typical water film over pavement, in millimetres. */
    public float asphaltWaterFilmMm() { return asphaltWaterFilmMm; }

    /** A forecast independent of current road moisture, useful in a HUD. */
    public float forecastRainIntensity(float secondsAhead) {
        if (!Float.isFinite(secondsAhead)) return rainIntensity;
        return rainAt(Math.max(0.0, elapsedSeconds + secondsAhead));
    }

    public int condition() {
        if (rainIntensity >= .73f) return HEAVY_RAIN;
        if (rainIntensity >= .35f) return RAIN;
        if (rainIntensity >= .045f) return DRIZZLE;
        return cloudCover >= .56f ? OVERCAST : CLEAR;
    }

    public String conditionName() { return CONDITION_NAMES[condition()]; }

    /** Surface moisture remains after rain and is independent of tire state. */
    public float asphaltWetness() { return asphaltWetness; }

    public float gravelWetness() { return gravelWetness; }

    public float grassWetness() { return grassWetness; }

    public float wetness(int surface) {
        if (surface == RoadNetwork.SURFACE_ASPHALT) return asphaltWetness;
        if (surface == RoadNetwork.SURFACE_GRAVEL) return gravelWetness;
        return grassWetness;
    }

    /**
     * Multiplies RoadNetwork's dry material grip. Rain reduces pavement friction,
     * while a deep film and fast tires add a distinct hydroplaning loss. Grooved
     * standard and rally tires evacuate water best, while semi-slicks and race
     * slicks lose significantly more wet traction and hydroplane earlier.
     * Speed is the tire contact speed in metres per second.
     */
    public float gripMultiplier(int surface, float speedMps,
                                int tireUpgradeLevel) {
        float speed = Float.isFinite(speedMps)
                ? clamp(Math.abs(speedMps), 0f, 150f) : 0f;
        if (surface == RoadNetwork.SURFACE_ASPHALT) {
            float film = smoothstep(1.2f, 5.0f, asphaltWaterFilmMm);
            float speedFactor = smoothstep(17f, 37f, speed);
            float wetPenalty = TireModel.wetPenalty(tireUpgradeLevel);
            float hydroScale = TireModel.hydroplaneScale(tireUpgradeLevel);
            float wetFloor = TireModel.wetFloor(tireUpgradeLevel);
            float grip = 1f - wetPenalty * asphaltWetness
                    - .26f * film * speedFactor * hydroScale;
            return clamp(grip, wetFloor, 1f);
        }
        if (surface == RoadNetwork.SURFACE_GRAVEL)
            return clamp(1f - .17f * gravelWetness, .78f, 1f);
        return clamp(1f - .16f * grassWetness, .80f, 1f);
    }

    /** A fast spatial blend for road shoulders where materials overlap. */
    public float gripMultiplier(float asphaltBlend, float gravelBlend,
                                float speedMps, int tireUpgradeLevel) {
        float asphalt = clamp(asphaltBlend, 0f, 1f);
        float gravel = clamp(gravelBlend, 0f, 1f - asphalt);
        float grass = 1f - asphalt - gravel;
        return asphalt * gripMultiplier(RoadNetwork.SURFACE_ASPHALT,
                speedMps, tireUpgradeLevel)
                + gravel * gripMultiplier(RoadNetwork.SURFACE_GRAVEL,
                speedMps, tireUpgradeLevel)
                + grass * gripMultiplier(RoadNetwork.SURFACE_GRASS,
                speedMps, tireUpgradeLevel);
    }

    /** Wet soil and gravel cost more rolling energy than wet pavement. */
    public float rollingResistanceMultiplier(int surface) {
        if (surface == RoadNetwork.SURFACE_ASPHALT)
            return 1f + .06f * asphaltWetness
                    + .02f * clamp(asphaltWaterFilmMm / 5f, 0f, 1f);
        if (surface == RoadNetwork.SURFACE_GRAVEL)
            return 1f + .12f * gravelWetness;
        return 1f + .30f * grassWetness;
    }

    /** 0..1 visible tire spray; on dirt this can tint a dust emitter darker. */
    public float sprayIntensity(int surface, float speedMps) {
        float speed = Float.isFinite(speedMps)
                ? Math.abs(speedMps) : 0f;
        float wet = wetness(surface);
        if (surface == RoadNetwork.SURFACE_ASPHALT)
            wet = clamp(wet + .12f * asphaltWaterFilmMm, 0f, 1f);
        return wet * smoothstep(4f, 25f, speed);
    }

    /** Storm winds can scale the existing deterministic gust field. */
    public float windStrengthMultiplier() {
        return 1f + .45f * rainIntensity + .15f * cloudCover;
    }

    private void updateSky() {
        rainIntensity = rainAt(elapsedSeconds);
        cloudCover = cloudAt(elapsedSeconds, rainIntensity);
        daylightFraction = daylightAt(elapsedSeconds);
        float daylightSky = clamp(.99f - .28f * cloudCover
                - .13f * rainIntensity, .55f, 1f);
        float nightSky = clamp(.16f - .045f * cloudCover
                - .022f * rainIntensity, .085f, .16f);
        lightLevel = lerp(nightSky, daylightSky, daylightFraction);
        visibilityMeters = clamp(4300f - 3200f * rainIntensity
                * rainIntensity - 470f * cloudCover
                - 280f * clamp(asphaltWaterFilmMm / 5f, 0f, 1f),
                450f, 4300f);
        temperatureC = 23f - 4.0f * cloudCover
                - 1.7f * rainIntensity + 1.6f * daylightFraction;
    }

    private static float hourAt(double time) {
        double phase = time % DAY_CYCLE_SECONDS;
        return (float) ((START_TIME_HOURS
                + phase * 24.0 / DAY_CYCLE_SECONDS) % 24.0);
    }

    private static float daylightAt(double time) {
        float hour = hourAt(time);
        float sunrise = smoothstep(5.5f, 7.25f, hour);
        float sunset = 1f - smoothstep(17.5f, 19.25f, hour);
        return sunrise * sunset;
    }

    private float rainAt(double time) {
        if (!allowInitialRain && time <= 0.0) return 0f;
        double t = Math.max(0.0, time);
        long cell = (long) Math.floor(t / WEATHER_CELL_SECONDS);
        double phase = (t - cell * WEATHER_CELL_SECONDS)
                / WEATHER_CELL_SECONDS;
        float change = smoothstep(.49f, .83f, (float) phase);
        return targetRain(cell) * (1f - change)
                + targetRain(cell + 1L) * change;
    }

    private float cloudAt(double time, float rainNow) {
        long cell = Math.max(0L, (long) Math.floor(time / WEATHER_CELL_SECONDS));
        float phase = (float) ((time - cell * WEATHER_CELL_SECONDS)
                / WEATHER_CELL_SECONDS);
        float passingCloud = lerp(cloudTarget(cell), cloudTarget(cell + 1L),
                smoothstep(0f, 1f, phase));
        float approachingRain = rainAt(time + 85.0);
        return clamp(Math.max(passingCloud,
                Math.max(.31f + .63f * rainNow,
                        .20f + .67f * approachingRain)), .08f, 1f);
    }

    private float targetRain(long cell) {
        if (!allowInitialRain && cell <= 0L) return 0f;
        long key = allowInitialRain ? (seed + (cell + 17L) * SEED_MIX) : (seed + cell * SEED_MIX);
        int draw = (int) ((mix64(key) >>> 1) % 100L);
        if (draw < 32) return 0f;
        if (draw < 52) return .0f;
        if (draw < 71) return .22f;
        if (draw < 87) return .52f;
        if (draw < 97) return .78f;
        return 1f;
    }

    private float cloudTarget(long cell) {
        long bits = mix64(seed ^ ((cell + 73L) * SEED_MIX));
        float variability = (float) ((bits >>> 40) & 0xFFFFFFL)
                / 16777215f;
        return .12f + .42f * variability;
    }

    private static long mix64(long value) {
        value ^= value >>> 30;
        value *= 0xBF58476D1CE4E5B9L;
        value ^= value >>> 27;
        value *= 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static float integrateReservoir(float present, float wetRate,
                                            float dryRate, float seconds) {
        float rate = wetRate + dryRate;
        if (rate < .0000001f) return present;
        float equilibrium = wetRate / rate;
        return clamp(equilibrium + (present - equilibrium)
                * (float) Math.exp(-rate * seconds), 0f, 1f);
    }

    private static float smoothstep(float low, float high, float value) {
        float t = clamp((value - low) / (high - low), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float clamp(float value, float low, float high) {
        if (!Float.isFinite(value)) return low;
        return Math.max(low, Math.min(high, value));
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }
}
