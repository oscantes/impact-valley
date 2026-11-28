package com.impactvalley.mobile;

/** Four disc brakes with rotor and pad heat, wear, cooling, and fade. */
final class BrakeModel {
    static final int WHEEL_COUNT = 4;
    static final float AMBIENT_C = 22f;

    static final class State {
        final float[] rotorC = new float[WHEEL_COUNT];
        final float[] padC = new float[WHEEL_COUNT];
        final float[] padWear = new float[WHEEL_COUNT];
        final float[] effectiveTorque = new float[WHEEL_COUNT];
        float fluidC;
        float pedalFactor;

        State() { reset(); }

        void reset() {
            fluidC = AMBIENT_C;
            pedalFactor = 1f;
            for (int i = 0; i < WHEEL_COUNT; i++) {
                rotorC[i] = AMBIENT_C;
                padC[i] = AMBIENT_C;
                padWear[i] = 0f;
                effectiveTorque[i] = 0f;
            }
        }
    }

    private BrakeModel() { }

    /**
     * Cools one wheel and returns the torque available to the wheel solver.
     * The hydraulic command can fade with overheated pads or fluid; the rear
     * parking brake is a separate mechanical cable and therefore avoids fluid
     * fade. Call finishWheel after the wheel solver so ABS-reduced torque heats
     * the rotor by the work actually done at the spinning wheel.
     */
    static float stepWheel(State state, int wheel, float dt,
                           float hydraulicCommandNm, float parkingCommandNm,
                           float roadSpeedMps,
                           float rainIntensity, int upgradeLevel) {
        checkWheel(wheel);
        if (dt <= 0f) return state.effectiveTorque[wheel];
        float upgrade = clamp(upgradeLevel, 0, 5);
        float rotor = state.rotorC[wheel];
        float pad = state.padC[wheel];
        float wear = state.padWear[wheel];

        // Road speed helps cool the exposed rotor. Rain removes extra heat,
        // particularly at speed, but cannot cool a rotor below ambient.
        float airSpeed = Math.abs(roadSpeedMps);
        float rain = clamp(rainIntensity, 0f, 1f);
        float rotorCooling = (.018f + .00155f * airSpeed
                + rain * (.013f + .0010f * airSpeed))
                * (1f + .085f * upgrade);
        float padCooling = .010f + .00027f * airSpeed;
        rotor += (AMBIENT_C - rotor) * Math.min(1f, rotorCooling * dt);
        pad += (AMBIENT_C - pad) * Math.min(1f, padCooling * dt);

        // Performance pads keep their friction after ordinary stock pads fade.
        // A worn pad still stops the car, but has less bite and generates more
        // heat for the same wheel speed.
        float fadeStart = 405f + 42f * upgrade;
        float fadeEnd = 770f + 53f * upgrade;
        float padFade = 1f - .67f * smoothstep(fadeStart, fadeEnd,
                .65f * pad + .35f * rotor);
        float rotorFade = 1f - .19f * smoothstep(620f + 40f * upgrade,
                950f + 45f * upgrade, rotor);
        float wearFactor = 1f - .38f * wear;
        state.pedalFactor = fluidFactor(state.fluidC, upgradeLevel);
        float hydraulic = Math.max(0f, hydraulicCommandNm)
                * padFade * rotorFade * wearFactor * state.pedalFactor;
        float mechanical = Math.max(0f, parkingCommandNm)
                * (.72f + .28f * wearFactor) * padFade;
        float effective = hydraulic + mechanical;
        state.effectiveTorque[wheel] = effective;

        return effective;
    }

    /**
     * Accumulates brake friction work after ABS and wheel rotation are solved.
     * Applied torque is the return from stepWheel multiplied by the wheel
     * solver's ABS pressure. Mean angular speed avoids heating a newly locked
     * wheel for the entire slice at its speed before lockup.
     */
    static void finishWheel(State state, int wheel, float dt,
                            float appliedBrakeTorqueNm,
                            float angularBefore, float angularAfter,
                            int upgradeLevel) {
        checkWheel(wheel);
        if (dt <= 0f) return;
        float upgrade = clamp(upgradeLevel, 0, 5);
        float rotor = state.rotorC[wheel];
        float pad = state.padC[wheel];
        float wear = state.padWear[wheel];
        float angular = .5f * (Math.abs(angularBefore) + Math.abs(angularAfter));
        float frictionPowerW = Math.min(260000f,
                Math.max(0f, appliedBrakeTorqueNm) * angular);
        float rotorShare = wheel < 2 ? .84f : .79f;
        float rotorHeatCapacity = (wheel < 2 ? 3750f : 3150f)
                * (1f + .20f * upgrade);
        float padHeatCapacity = (wheel < 2 ? 1580f : 1420f)
                * (1f + .12f * upgrade);
        float heatJ = frictionPowerW * dt;
        rotor += heatJ * rotorShare / rotorHeatCapacity;
        pad += heatJ * (1f - rotorShare) / padHeatCapacity;

        // The pad and rotor equilibrate over seconds. Heat reaches the fluid
        // through the caliper on a longer timescale, making sustained descents
        // more damaging than an isolated hard stop.
        float exchange = (pad - rotor) * Math.min(1f, .085f * dt);
        pad -= exchange;
        rotor += exchange * padHeatCapacity / rotorHeatCapacity;
        state.rotorC[wheel] = clamp(rotor, AMBIENT_C, 1100f);
        state.padC[wheel] = clamp(pad, AMBIENT_C, 1000f);

        float heatWear = 1f + 2.2f * smoothstep(380f, 720f, pad);
        state.padWear[wheel] = clamp(wear + heatJ * heatWear
                / (2.5e8f * (1f + .13f * upgrade)), 0f, 1f);
    }

    /** Call once after all four wheel updates. */
    static void finishStep(State state, float dt, float roadSpeedMps,
                           float rainIntensity, int upgradeLevel) {
        if (dt <= 0f) return;
        float averageCaliper = 0f;
        for (int i = 0; i < WHEEL_COUNT; i++)
            averageCaliper += .65f * state.padC[i] + .35f * state.rotorC[i];
        averageCaliper *= .25f;
        float upgrade = clamp(upgradeLevel, 0, 5);
        float conduction = .005f / (1f + .11f * upgrade);
        float cooling = .002f + Math.abs(roadSpeedMps) * .00011f
                + clamp(rainIntensity, 0f, 1f) * .002f;
        state.fluidC += ((averageCaliper - state.fluidC) * conduction
                + (AMBIENT_C - state.fluidC) * cooling) * dt;
        state.fluidC = clamp(state.fluidC, AMBIENT_C, 300f);
        state.pedalFactor = fluidFactor(state.fluidC, upgradeLevel);
    }

    static float fluidFactor(float fluidC, int upgradeLevel) {
        float upgrade = clamp(upgradeLevel, 0, 5);
        float boilingC = 172f + 16f * upgrade;
        return clamp(1f - .58f * smoothstep(boilingC,
                boilingC + 55f, fluidC), .42f, 1f);
    }

    static float averageRotorC(State state) {
        return (state.rotorC[0] + state.rotorC[1]
                + state.rotorC[2] + state.rotorC[3]) * .25f;
    }

    private static float smoothstep(float start, float end, float value) {
        float t = clamp((value - start) / (end - start), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static void checkWheel(int wheel) {
        if (wheel < 0 || wheel >= WHEEL_COUNT)
            throw new IndexOutOfBoundsException("wheel " + wheel);
    }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }
}
