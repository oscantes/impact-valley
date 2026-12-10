package com.impactvalley.mobile;

/**
 * Four independent struts with progressive bump stops and axle anti-roll bars.
 * The caller fills the input arrays on {@link State}, calls {@link #step}, then
 * applies each contact load at its wheel mount. Wheel order is front left,
 * front right, rear left, rear right. All measurements use metres, seconds,
 * kilograms, and newtons; one State is owned by one car.
 *
 * <p>The body integrator supplies pitch and roll through strut lengths and
 * mount speeds. This class only computes vertical tire contact reactions, so
 * its anti-roll correction conserves axle force whenever both tires touch.</p>
 */
final class SuspensionModel {
    static final int WHEEL_COUNT = 4;
    static final float REST_LENGTH_M = .58f;
    static final float MIN_LENGTH_M = .12f;
    static final float MAX_LENGTH_M = .70f;
    private static final float BUMP_STOP_START_M = .19f;
    private static final float MAX_CONTACT_FORCE_N = 28000f;
    private static final float MAX_ROAD_SPEED_MPS = 12f;

    static final class State {
        /** Inputs refreshed by the body integrator immediately before step. */
        final float[] strutLengthM = new float[WHEEL_COUNT];
        final float[] mountVerticalSpeedMps = new float[WHEEL_COUNT];
        final float[] roadHeightM = new float[WHEEL_COUNT];
        final float[] wheelDamage = new float[WHEEL_COUNT];

        /** Contact force on each tire and equal upward reaction on its mount. */
        final float[] normalForceN = new float[WHEEL_COUNT];
        /** 0 at full droop and 1 at the hard compression limit. */
        final float[] compression = new float[WHEEL_COUNT];
        /** Signed extension speed; negative means the strut is compressing. */
        final float[] strutSpeedMps = new float[WHEEL_COUNT];
        final float[] bumpStopForceN = new float[WHEEL_COUNT];
        final float[] roadVerticalSpeedMps = new float[WHEEL_COUNT];

        /** Persistent strut condition. Heavy wheel hits can reduce support. */
        final float[] springHealth = new float[WHEEL_COUNT];
        final float[] damperHealth = new float[WHEEL_COUNT];
        final float[] rideHeightLossM = new float[WHEEL_COUNT];
        /** Driver-tuned ride height offset in metres (negative lowers, positive lifts). */
        final float[] rideHeightOffsetM = new float[WHEEL_COUNT];

        private final float[] previousRoadHeightM = new float[WHEEL_COUNT];
        private final boolean[] hasRoadSample = new boolean[WHEEL_COUNT];

        State() { reset(); }

        /** Full respawn: clear input history so a teleport creates no road kick. */
        void reset() {
            for (int i = 0; i < WHEEL_COUNT; i++) {
                strutLengthM[i] = REST_LENGTH_M + rideHeightOffsetM[i];
                mountVerticalSpeedMps[i] = 0f;
                roadHeightM[i] = 0f;
                wheelDamage[i] = 0f;
                normalForceN[i] = 0f;
                compression[i] = 0f;
                strutSpeedMps[i] = 0f;
                bumpStopForceN[i] = 0f;
                roadVerticalSpeedMps[i] = 0f;
                previousRoadHeightM[i] = 0f;
                hasRoadSample[i] = false;
                repairWheel(i);
            }
        }

        /** Garage repair keeps the current road sample and body position. */
        void repair() {
            for (int i = 0; i < WHEEL_COUNT; i++) repairWheel(i);
        }

        void repairWheel(int wheel) {
            checkWheel(wheel);
            springHealth[wheel] = 1f;
            damperHealth[wheel] = 1f;
            rideHeightLossM[wheel] = 0f;
        }
    }

    private SuspensionModel() { }

    /**
     * Evaluate one fixed physics slice without heap allocation. The road height
     * derivative makes a curb or pothole act on the damper as well as the spring.
     * A one-metre terrain discontinuity is treated as a teleport instead of a
     * physical road velocity; ordinary curbs remain active.
     */
    static void step(State state, float dt, float massKg, float springFactor,
                     float damperFactor, int suspensionUpgrade) {
        step(state, dt, massKg, springFactor, damperFactor, suspensionUpgrade, 0.10f);
    }

    static void step(State state, float dt, float massKg, float springFactor,
                     float damperFactor, int suspensionUpgrade, float arbBalance) {
        if (!(dt > 0f) || !Float.isFinite(dt)) return;
        int upgrade = Math.max(0, Math.min(5, suspensionUpgrade));
        float massScale = clamp(finite(massKg, 1540f) / 1540f, .45f, 2.8f);
        float springBase = 33000f * clamp(finite(springFactor, 1f), .5f, 2f)
                * (1f + .06f * upgrade);
        float damperBase = 3800f * clamp(finite(damperFactor, 1f), .5f, 2f)
                * (1f + .06f * upgrade);

        for (int i = 0; i < WHEEL_COUNT; i++) {
            float length = clamp(finite(state.strutLengthM[i], MAX_LENGTH_M),
                    -1f, 2f);
            float roadHeight = finite(state.roadHeightM[i], 0f);
            float roadSpeed = 0f;
            if (state.hasRoadSample[i]) {
                float heightChange = roadHeight - state.previousRoadHeightM[i];
                if (Math.abs(heightChange) < 1f) {
                    roadSpeed = clamp(heightChange / dt,
                            -MAX_ROAD_SPEED_MPS, MAX_ROAD_SPEED_MPS);
                }
            }
            state.previousRoadHeightM[i] = roadHeight;
            state.hasRoadSample[i] = true;
            state.roadVerticalSpeedMps[i] = roadSpeed;

            float mountSpeed = clamp(finite(state.mountVerticalSpeedMps[i], 0f),
                    -35f, 35f);
            float strutSpeed = clamp(mountSpeed - roadSpeed, -35f, 35f);
            state.strutSpeedMps[i] = strutSpeed;
            state.compression[i] = clamp((MAX_LENGTH_M - length)
                    / (MAX_LENGTH_M - MIN_LENGTH_M), 0f, 1f);
            state.bumpStopForceN[i] = 0f;
            state.normalForceN[i] = 0f;
            if (length >= MAX_LENGTH_M) continue;

            float hitDamage = clamp(finite(state.wheelDamage[i], 0f), 0f, 1f);
            float spring = springBase * state.springHealth[i]
                    * (1f - .43f * hitDamage);
            float damper = damperBase * state.damperHealth[i]
                    * (1f - .48f * hitDamage);
            float effectiveRest = REST_LENGTH_M
                    + clamp(finite(state.rideHeightOffsetM[i], 0f), -0.10f, 0.10f)
                    - state.rideHeightLossM[i];
            float springForce = spring * (effectiveRest - length);
            float stopDeflection = Math.max(0f, BUMP_STOP_START_M - length);
            float stopForce = stopDeflection * (84000f + 180000f * stopDeflection);
            state.bumpStopForceN[i] = stopForce;

            // Digressive damping resists a fast bump without generating an
            // unlimited spike. Rebound uses the stronger valve setting.
            float damperForce;
            if (strutSpeed < 0f) {
                float compressionSpeed = -strutSpeed;
                damperForce = damper * compressionSpeed
                        / (1f + compressionSpeed / 3.8f);
            } else {
                damperForce = -1.13f * damper * strutSpeed
                        / (1f + strutSpeed / 4.5f);
                // In a real sprung+unsprung wheel assembly, tire carcass pressure keeps
                // the contact patch loaded while spring compression remains positive on
                // smooth pavement; rebound damping resists chassis lift without yanking
                // the wheel instantaneously to zero normal force during brake pitch.
                float activeSupport = Math.max(0f, springForce + stopForce);
                if (activeSupport > 0f && roadSpeed >= -0.25f) {
                    damperForce = Math.max(damperForce, -0.74f * activeSupport);
                }
            }
            state.normalForceN[i] = clamp(springForce + stopForce + damperForce,
                    0f, MAX_CONTACT_FORCE_N);
        }

        // A twisting anti-roll bar transfers load across each axle. The spring
        // model already includes body pitch and roll, so the bar adds only its
        // own pair of equal and opposite reactions. One airborne tire cannot
        // provide a balancing road reaction, hence the contact check.
        float arbShift = clamp(finite(arbBalance, 0.10f) - 0.10f, -0.40f, 0.25f);
        float frontArb = 8800f * (1f + arbShift * 1.15f);
        float rearArb = 6200f * (1f - arbShift * 1.15f);
        applyAntiRoll(state, 0, 1, frontArb * massScale * (1f + .07f * upgrade));
        applyAntiRoll(state, 2, 3, rearArb * massScale * (1f + .07f * upgrade));
    }

    /** A collision near a wheel permanently bends a strut until repaired. */
    static void applyImpact(State state, int wheel, float severity) {
        checkWheel(wheel);
        float hit = clamp(finite(severity, 0f), 0f, 1f);
        state.springHealth[wheel] = clamp(state.springHealth[wheel]
                - .17f * Math.max(0f, hit - .12f), .52f, 1f);
        state.damperHealth[wheel] = clamp(state.damperHealth[wheel]
                - .39f * Math.max(0f, hit - .18f), .20f, 1f);
        state.rideHeightLossM[wheel] = clamp(state.rideHeightLossM[wheel]
                + .065f * Math.max(0f, hit - .30f), 0f, .16f);
    }

    private static void applyAntiRoll(State state, int left, int right,
                                      float stiffnessNPerM) {
        if (state.normalForceN[left] <= 0f || state.normalForceN[right] <= 0f)
            return;
        float difference = state.strutLengthM[right] - state.strutLengthM[left];
        float transfer = stiffnessNPerM * difference;
        // Respect both contact limits while preserving axle total load.
        transfer = clamp(transfer,
                Math.max(-state.normalForceN[left],
                        state.normalForceN[right] - MAX_CONTACT_FORCE_N),
                Math.min(state.normalForceN[right],
                        MAX_CONTACT_FORCE_N - state.normalForceN[left]));
        state.normalForceN[left] += transfer;
        state.normalForceN[right] -= transfer;
    }

    private static float finite(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static void checkWheel(int wheel) {
        if (wheel < 0 || wheel >= WHEEL_COUNT)
            throw new IndexOutOfBoundsException("wheel " + wheel);
    }
}
