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
        updateAbsPressure(state, wheel, dt, radians, groundSpeed, groundAbs,
                brakeTorque, absEnabled);
        float appliedBrake = brakeTorque * state.absPressure[wheel];

        float rotationSign = Math.abs(radians) > .1f ? Math.signum(radians)
                : Math.abs(groundSpeed) > .05f ? Math.signum(groundSpeed)
                : Math.signum(axleTorque);
        float dragTorque = .24f * radians;
        float freeRadians = radians + (axleTorque - rotationSign * appliedBrake - dragTorque)
                * dt / WHEEL_INERTIA;
        if (appliedBrake > Math.abs(axleTorque)
                && rotationSign != 0f && freeRadians * rotationSign < 0f) {
            freeRadians = 0f;
        }

        if (tireCapacity <= 0f) {
            state.wheelRadians[wheel] = clamp(freeRadians, -450f, 450f);
            state.slipRatio[wheel] = clamp((freeRadians * WHEEL_RADIUS - groundSpeed)
                    / Math.max(2f, groundAbs), -4f, 4f);
            return 0f;
        }
        float kineticScale = kineticLongitudinalScale(state.slipRatio[wheel]);
        float effectiveCap = tireCapacity * kineticScale;
        float remainingGrip = (float) Math.sqrt(Math.max(0f,
                effectiveCap * effectiveCap - lateralForce * lateralForce));
        float requiredForce = (freeRadians * WHEEL_RADIUS - groundSpeed)
                * WHEEL_INERTIA / (WHEEL_RADIUS * WHEEL_RADIUS * dt);
        float contactForce = clamp(requiredForce, -remainingGrip, remainingGrip);
        float nextRadians = freeRadians
                - contactForce * WHEEL_RADIUS * dt / WHEEL_INERTIA;
        if (appliedBrake > Math.abs(axleTorque) + Math.abs(contactForce) * WHEEL_RADIUS
                && rotationSign != 0f && nextRadians * rotationSign <= 0f) {
            nextRadians = 0f;
        }
        state.wheelRadians[wheel] = clamp(nextRadians, -450f, 450f);
        state.slipRatio[wheel] = clamp((state.wheelRadians[wheel] * WHEEL_RADIUS
                - groundSpeed) / Math.max(2f, groundAbs), -4f, 4f);
        return contactForce;
    }

    /**
     * Solves combined longitudinal + lateral contact forces on a single friction
     * ellipse (Kamm's circle) without allocating. Braking and drive share grip
     * fairly with cornering instead of letting lateral force starve the brakes,
     * and locked wheels smoothly lose directional steering into isotropic slide.
     *
     * @param outForces receives {@code [longitudinalForceN, lateralForceN]} in wheel axes
     */
    static void stepWheelCombined(State state, int wheel, float dt,
                                  float groundSpeed, float lateralSpeed,
                                  float tireCapacity, float desiredLateralForce,
                                  float maxLateralCap, float axleTorque,
                                  float brakeTorque, boolean absEnabled,
                                  float[] outForces) {
        float radians = state.wheelRadians[wheel];
        float groundAbs = Math.abs(groundSpeed);
        updateAbsPressure(state, wheel, dt, radians, groundSpeed, groundAbs,
                brakeTorque, absEnabled);
        float appliedBrake = brakeTorque * state.absPressure[wheel];

        float rotationSign = Math.abs(radians) > .1f ? Math.signum(radians)
                : Math.abs(groundSpeed) > .05f ? Math.signum(groundSpeed)
                : Math.signum(axleTorque);
        float dragTorque = .24f * radians;
        float freeRadians = radians + (axleTorque - rotationSign * appliedBrake - dragTorque)
                * dt / WHEEL_INERTIA;
        if (appliedBrake > Math.abs(axleTorque)
                && rotationSign != 0f && freeRadians * rotationSign < 0f) {
            freeRadians = 0f;
        }

        if (tireCapacity <= 0f) {
            state.wheelRadians[wheel] = clamp(freeRadians, -450f, 450f);
            state.slipRatio[wheel] = clamp((freeRadians * WHEEL_RADIUS - groundSpeed)
                    / Math.max(2f, groundAbs), -4f, 4f);
            outForces[0] = 0f;
            outForces[1] = 0f;
            return;
        }

        float prevSlip = state.slipRatio[wheel];
        float kineticScale = kineticLongitudinalScale(prevSlip);
        float maxLongCap = Math.max(1f, tireCapacity * kineticScale);
        float maxLatCap = Math.max(1f, Math.min(tireCapacity, maxLateralCap));

        float requiredLong = (freeRadians * WHEEL_RADIUS - groundSpeed)
                * WHEEL_INERTIA / (WHEEL_RADIUS * WHEEL_RADIUS * dt);

        // Share the friction ellipse using the driver's requested brake/drive
        // demand (pre-ABS) so ABS modulation cannot spiral down its own grip budget.
        float demandLong = Math.abs(requiredLong);
        if (brakeTorque > 1f && groundAbs > 0.35f) {
            float requestedBrakeForce = brakeTorque / WHEEL_RADIUS;
            demandLong = Math.max(demandLong, requestedBrakeForce);
        }
        if (Math.abs(axleTorque) > 1f) {
            float requestedDriveForce = Math.abs(axleTorque) / WHEEL_RADIUS;
            demandLong = Math.max(demandLong, requestedDriveForce);
        }
        float nx = clamp(demandLong / maxLongCap, 0f, 1.55f);
        // Active longitudinal wheelspin/lockup also eats into lateral capacity.
        float excessSlip = Math.max(0f, Math.abs(prevSlip) - 0.14f);
        nx = Math.max(nx, clamp(excessSlip * 1.65f, 0f, 1.55f));

        float clampedLat = clamp(desiredLateralForce, -maxLatCap, maxLatCap);
        float ny = Math.abs(clampedLat) / maxLatCap;
        float combined = (float) Math.hypot(nx, ny);

        float longBudget;
        float lateralForce;
        if (combined > 1f) {
            float inv = 1f / combined;
            lateralForce = clampedLat * inv;
            longBudget = maxLongCap * (nx * inv);
            // Keep a modest free-rolling margin for unloaded unbraked wheels so
            // they keep spinning cleanly through sharp corners.
            if (appliedBrake < 1f && Math.abs(axleTorque) < 1f) {
                longBudget = Math.max(longBudget, tireCapacity * 0.16f);
            }
        } else {
            lateralForce = clampedLat;
            float latFrac = clamp(Math.abs(lateralForce) / tireCapacity, 0f, 0.995f);
            longBudget = maxLongCap * (float) Math.sqrt(Math.max(0f, 1f - latFrac * latFrac));
        }

        // Ensure the combined output never exceeds the friction circle.
        float maxCircleLong = (float) Math.sqrt(Math.max(0f,
                tireCapacity * tireCapacity - lateralForce * lateralForce));
        longBudget = Math.min(longBudget, maxCircleLong);
        float contactLong = clamp(requiredLong, -longBudget, longBudget);

        float nextRadians = freeRadians
                - contactLong * WHEEL_RADIUS * dt / WHEEL_INERTIA;
        if (appliedBrake > Math.abs(axleTorque) + Math.abs(contactLong) * WHEEL_RADIUS
                && rotationSign != 0f && nextRadians * rotationSign <= 0f) {
            nextRadians = 0f;
        }
        state.wheelRadians[wheel] = clamp(nextRadians, -450f, 450f);
        float nextSlip = clamp((state.wheelRadians[wheel] * WHEEL_RADIUS
                - groundSpeed) / Math.max(2f, groundAbs), -4f, 4f);
        state.slipRatio[wheel] = nextSlip;

        // A locked braking wheel has no rolling directional preference: its contact
        // force smoothly transitions toward isotropic kinetic sliding opposite to
        // the wheel's ground velocity vector (authentic straight-line lockup plow).
        float brakingSlipMag = groundAbs > 1.2f
                ? Math.max(0f, (groundAbs - state.wheelRadians[wheel] * Math.signum(groundSpeed) * WHEEL_RADIUS)
                / Math.max(2f, groundAbs)) : 0f;
        if (brakingSlipMag > 0.25f && brakeTorque > 50f) {
            float lockBlend = smoothstep(0.25f, 0.92f, brakingSlipMag);
            float patchSpeed = (float) Math.hypot(groundSpeed, lateralSpeed);
            if (patchSpeed > 0.5f) {
                float slideMag = tireCapacity * kineticLongitudinalScale(nextSlip);
                float slideLong = -(groundSpeed / patchSpeed) * slideMag;
                float slideLat = -(lateralSpeed / patchSpeed) * slideMag;
                contactLong += (slideLong - contactLong) * lockBlend;
                lateralForce += (slideLat - lateralForce) * lockBlend;
            }
        }

        outForces[0] = contactLong;
        outForces[1] = lateralForce;
    }

    private static void updateAbsPressure(State state, int wheel, float dt,
                                          float radians, float groundSpeed,
                                          float groundAbs, float brakeTorque,
                                          boolean absEnabled) {
        if (absEnabled && brakeTorque > 0f && groundAbs > 3f) {
            float rollingRadians = radians * Math.signum(groundSpeed);
            float brakingSlip = (groundAbs - rollingRadians * WHEEL_RADIUS)
                    / Math.max(3f, groundAbs);
            // Proportional slip-target ABS: holds optimal ~10-14% threshold slip
            // without collapsing brake pressure during combined turning + braking.
            float excess = clamp((brakingSlip - 0.095f) / 0.18f, 0f, 1f);
            float target = 1f - 0.90f * excess;
            float rate = target < state.absPressure[wheel] ? 26f : 14f;
            state.absPressure[wheel] += (target - state.absPressure[wheel])
                    * Math.min(1f, dt * rate);
        } else {
            state.absPressure[wheel] = 1f;
        }
    }

    private static float kineticLongitudinalScale(float slipRatio) {
        // Real rubber peaks around 10-14% slip and loses ~20% grip when locked
        // or heavily spinning, making threshold/ABS braking outperform lockup.
        return 1f - 0.20f * smoothstep(0.14f, 0.85f, Math.abs(slipRatio));
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f);
        return t * t * (3f - 2f * t);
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
