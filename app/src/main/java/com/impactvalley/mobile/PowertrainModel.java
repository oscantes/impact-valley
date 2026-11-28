package com.impactvalley.mobile;

/** Engine, torque converter, wheel rotation, and tire longitudinal contact. */
final class PowertrainModel {
    static final float WHEEL_RADIUS = 0.36f;
    private static final float RPM_TO_RADIANS = (float) (2.0 * Math.PI / 60.0);
    private static final float RADIANS_TO_RPM = 1f / RPM_TO_RADIANS;
    private static final float IDLE_RADIANS = 900f * RPM_TO_RADIANS;
    private static final float CRANK_RADIANS = 340f * RPM_TO_RADIANS;
    private static final float WHEEL_INERTIA = 1.8f;

    /** Persistent state is owned by one vehicle and reused on every physics slice. */
    static final class State {
        float engineRadians;
        float axleTorque;
        float tractionCut;
        final float[] wheelRadians = new float[4];
        final float[] slipRatio = new float[4];
        final float[] absPressure = new float[4];

        State() {
            reset();
        }

        void reset() {
            engineRadians = IDLE_RADIANS;
            axleTorque = 0f;
            tractionCut = 0f;
            for (int i = 0; i < 4; i++) {
                wheelRadians[i] = 0f;
                slipRatio[i] = 0f;
                absPressure[i] = 1f;
            }
        }
    }

    private PowertrainModel() { }

    static float engineRpm(State state) {
        return state.engineRadians * RADIANS_TO_RPM;
    }

    /** Returns signed torque for the rear axle; negative torque drives reverse. */
    static float stepEngine(State state, float dt, float throttle, float availableTorque,
                            float engineHealth, float redlineRpm, float ratio,
                            float finalDrive, float efficiency, float roadSpeed,
                            float engineInertia, boolean shifting) {
        return stepEngine(state, dt, throttle, availableTorque, engineHealth,
                redlineRpm, ratio, finalDrive, efficiency, roadSpeed,
                engineInertia, shifting, true, false);
    }

    /** Returns signed torque for the rear axle with explicit ignition and starter state. */
    static float stepEngine(State state, float dt, float throttle, float availableTorque,
                            float engineHealth, float redlineRpm, float ratio,
                            float finalDrive, float efficiency, float roadSpeed,
                            float engineInertia, boolean shifting,
                            boolean ignitionOn, boolean cranking) {
        float signedRatio = ratio * finalDrive;
        float turbineRadians = .5f * (state.wheelRadians[2] + state.wheelRadians[3])
                * signedRatio;
        // Let the converter multiply torque for launch, then lock up on the road.
        // Without highway lockup, the boost package leaves the engine hundreds
        // of RPM above shaft speed even when the driven tires have full grip.
        float roadSpeedAbs = Math.abs(roadSpeed);
        float coupling = .88f + Math.min(13f, roadSpeedAbs * 1.45f);
        coupling *= .18f + .82f * throttle;
        float lockup = clamp((roadSpeedAbs - 18f) / 16f, 0f, 1f);
        coupling *= 1f + 3f * lockup * lockup * (3f - 2f * lockup);
        if (shifting) coupling *= .25f;
        if (ratio == 0f) coupling = 0f;
        // The previous fixed 650 Nm cap was lower than the full upgrade's
        // combustion torque. Once saturated, its excess torque could only rev
        // the engine while axle torque stayed flat. Size converter capacity to
        // the installed engine and leave headroom for launch multiplication.
        float converterCapacity = Math.max(650f,
                Math.min(1600f, Math.max(0f, availableTorque) * 1.4f + 70f));
        float converterTorque = clamp((state.engineRadians - turbineRadians) * coupling,
                -converterCapacity, converterCapacity);

        float rpm = engineRpm(state);
        float limiter = redlineRpm + 130f;
        float combustion = availableTorque * throttle
                * clamp((limiter - rpm) / 240f, 0f, 1f);
        if (shifting) combustion *= .28f;
        float idleTorque = clamp((IDLE_RADIANS - state.engineRadians) * .95f + 31f,
                0f, 118f);
        float friction = 22f + .055f * state.engineRadians
                + (1f - throttle) * .026f * state.engineRadians;
        if (!ignitionOn) {
            combustion = 0f;
            idleTorque = 0f;
            converterTorque = 0f;
        } else if (cranking) {
            combustion = 0f;
            idleTorque = clamp((CRANK_RADIANS - state.engineRadians) * 1.45f + 46f,
                    0f, 118f);
            converterTorque = 0f;
        } else if (engineHealth < .07f) {
            combustion = 0f;
            idleTorque = 0f;
            converterTorque = 0f;
        }
        state.engineRadians += (combustion + idleTorque - friction - converterTorque)
                / Math.max(.25f, engineInertia) * dt;
        state.engineRadians = clamp(state.engineRadians, 0f,
                (redlineRpm + 260f) * RPM_TO_RADIANS);
        if (!ignitionOn && state.engineRadians < 0.25f) {
            state.engineRadians = 0f;
        }

        float torqueMultiplication = 1f + .45f * clamp(
                (state.engineRadians - Math.max(0f, turbineRadians))
                        / Math.max(IDLE_RADIANS, state.engineRadians), 0f, 1f);
        state.axleTorque = converterTorque * torqueMultiplication
                * signedRatio * efficiency * (1f - state.tractionCut);
        return state.axleTorque;
    }

    /**
     * Solves a wheel's torque balance and its contact force together. An unsaturated
     * tire rolls at ground speed; once grip is exceeded its remaining angular
     * momentum becomes visible wheel spin or lockup.
     */
    static float stepWheel(State state, int wheel, float dt, float groundSpeed,
                           float tireCapacity, float lateralForce, float axleTorque,
                           float brakeTorque, boolean absEnabled) {
        float radians = state.wheelRadians[wheel];
        float groundAbs = Math.abs(groundSpeed);
        if (absEnabled && brakeTorque > 0f && groundAbs > 3f) {
            float rollingRadians = radians * Math.signum(groundSpeed);
            float brakingSlip = (groundAbs - rollingRadians * WHEEL_RADIUS)
                    / Math.max(3f, groundAbs);
            float target = brakingSlip > .17f ? .24f : 1f;
            float rate = target < state.absPressure[wheel] ? 19f : 5f;
            state.absPressure[wheel] += (target - state.absPressure[wheel])
                    * Math.min(1f, dt * rate);
        } else {
            state.absPressure[wheel] = 1f;
        }
        brakeTorque *= state.absPressure[wheel];

        float rotationSign = Math.abs(radians) > .1f ? Math.signum(radians)
                : Math.abs(groundSpeed) > .05f ? Math.signum(groundSpeed)
                : Math.signum(axleTorque);
        float dragTorque = .24f * radians;
        float freeRadians = radians + (axleTorque - rotationSign * brakeTorque - dragTorque)
                * dt / WHEEL_INERTIA;
        if (brakeTorque > Math.abs(axleTorque)
                && rotationSign != 0f && freeRadians * rotationSign < 0f) {
            freeRadians = 0f;
        }

        if (tireCapacity <= 0f) {
            state.wheelRadians[wheel] = clamp(freeRadians, -450f, 450f);
            state.slipRatio[wheel] = clamp((freeRadians * WHEEL_RADIUS - groundSpeed)
                    / Math.max(2f, groundAbs), -4f, 4f);
            return 0f;
        }
        float remainingGrip = (float) Math.sqrt(Math.max(0f,
                tireCapacity * tireCapacity - lateralForce * lateralForce));
        float requiredForce = (freeRadians * WHEEL_RADIUS - groundSpeed)
                * WHEEL_INERTIA / (WHEEL_RADIUS * WHEEL_RADIUS * dt);
        float contactForce = clamp(requiredForce, -remainingGrip, remainingGrip);
        state.wheelRadians[wheel] = clamp(freeRadians
                - contactForce * WHEEL_RADIUS * dt / WHEEL_INERTIA, -450f, 450f);
        state.slipRatio[wheel] = clamp((state.wheelRadians[wheel] * WHEEL_RADIUS
                - groundSpeed) / Math.max(2f, groundAbs), -4f, 4f);
        return contactForce;
    }

    static void finishWheelStep(State state, float dt, float throttle,
                                boolean tractionControlEnabled) {
        float target = 0f;
        if (tractionControlEnabled && throttle > .12f) {
            float direction = Math.signum(state.axleTorque);
            float drivenSlip = Math.max(state.slipRatio[2] * direction,
                    state.slipRatio[3] * direction);
            target = clamp((drivenSlip - .12f) * 1.1f, 0f, .72f);
        }
        float response = target > state.tractionCut ? 7f : 3f;
        state.tractionCut += (target - state.tractionCut)
                * Math.min(1f, dt * response);
    }

    static int nextForwardGear(int gear, float rpm, float forwardSpeed, float throttle,
                               float[] ratios, float finalDrive, float upshiftRpm,
                               float downshiftRpm, float wheelRadius) {
        if (gear < 1 || gear >= ratios.length) return 1;
        float roadRpm = Math.max(0f, forwardSpeed) / wheelRadius
                * ratios[gear] * finalDrive * RADIANS_TO_RPM;
        float lowShiftRpm = downshiftRpm * (.68f + .32f * throttle);
        float highShiftRpm = 2400f + (upshiftRpm - 2400f)
                * (float) Math.pow(throttle, .65);
        float nextRoadRpm = gear < ratios.length - 1
                ? roadRpm * ratios[gear + 1] / ratios[gear] : 0f;
        if (throttle > .06f && gear < ratios.length - 1 && rpm > highShiftRpm
                && roadRpm > highShiftRpm * .72f && forwardSpeed > 5f
                && nextRoadRpm > lowShiftRpm + 250f) {
            return gear + 1;
        }
        if (gear > 1 && roadRpm < lowShiftRpm) {
            return gear - 1;
        }
        return gear;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
