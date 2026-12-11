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

    /**
     * Persistent automatic-transmission controller state (BeamNG-style aggression,
     * lift-off/cornering gear hold, anti-hunting timers, and downshift rev-match flag).
     */
    static final class AutoShiftState {
        float aggression;
        float prevThrottle;
        float upshiftThrottle;
        float liftOffHoldSeconds;
        float postDownshiftHoldSeconds;
        float postUpshiftHoldSeconds;
        boolean lastShiftDown;

        AutoShiftState() {
            reset();
        }

        void reset() {
            aggression = 0f;
            prevThrottle = 0f;
            upshiftThrottle = 0f;
            liftOffHoldSeconds = 0f;
            postDownshiftHoldSeconds = 0f;
            postUpshiftHoldSeconds = 0f;
            lastShiftDown = false;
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
        return stepEngine(state, dt, throttle, availableTorque, engineHealth,
                redlineRpm, ratio, finalDrive, efficiency, roadSpeed,
                engineInertia, shifting, false, ignitionOn, cranking);
    }

    /** Returns signed torque for the rear axle with ignition, starter, and rev-match state. */
    static float stepEngine(State state, float dt, float throttle, float availableTorque,
                            float engineHealth, float redlineRpm, float ratio,
                            float finalDrive, float efficiency, float roadSpeed,
                            float engineInertia, boolean shifting, boolean downshiftBlip,
                            boolean ignitionOn, boolean cranking) {
        return stepEngine(state, dt, throttle, availableTorque, engineHealth,
                redlineRpm, ratio, finalDrive, efficiency, roadSpeed,
                engineInertia, shifting, downshiftBlip, 0f, ignitionOn, cranking);
    }

    /** Returns signed torque for the rear axle with optional 2-step launch-control RPM hold. */
    static float stepEngine(State state, float dt, float throttle, float availableTorque,
                            float engineHealth, float redlineRpm, float ratio,
                            float finalDrive, float efficiency, float roadSpeed,
                            float engineInertia, boolean shifting, boolean downshiftBlip,
                            float launchControlRpm, boolean ignitionOn, boolean cranking) {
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
        boolean launchHold = launchControlRpm > 0f && ignitionOn && !cranking && engineHealth >= .07f;
        if (launchHold) coupling *= .10f;
        if (ratio == 0f) coupling = 0f;
        // The previous fixed 650 Nm cap was lower than the full upgrade's
        // combustion torque. Once saturated, its excess torque could only rev
        // the engine while axle torque stayed flat. Size converter capacity to
        // the installed engine and leave headroom for launch multiplication.
        float converterCapacity = Math.max(650f,
                Math.min(1600f, Math.max(0f, availableTorque) * 1.4f + 70f));
        // Closed-throttle overrun cannot exceed realistic engine compression/pumping drag
        // (slipper clutch / torque-converter overrun), preventing violent rear-axle lockup
        // spikes on high-speed braking downshifts while keeping natural engine braking.
        float throttleBlend = clamp(throttle / 0.18f, 0f, 1f);
        float maxEngineBrakeTorque = clamp(95f + 0.18f * Math.max(0f, availableTorque)
                + 0.04f * state.engineRadians, 115f, 235f);
        float negativeCapacity = maxEngineBrakeTorque
                + (converterCapacity - maxEngineBrakeTorque) * throttleBlend;
        float converterTorque = clamp((state.engineRadians - turbineRadians) * coupling,
                -negativeCapacity, converterCapacity);

        float rpm = engineRpm(state);
        float limiter = launchHold ? launchControlRpm : (redlineRpm + 130f);
        float limiterWindow = launchHold ? 150f : 240f;
        float combustion = availableTorque * throttle
                * clamp((limiter - rpm) / limiterWindow, 0f, 1f);
        if (shifting) {
            if (downshiftBlip && ratio > 0f && turbineRadians > state.engineRadians) {
                // Crisp rev-match throttle blip during a downshift so engine speed
                // rises smoothly to meet the lower gear instead of bogging or chirping.
                float rpmGap = (turbineRadians - state.engineRadians) * RADIANS_TO_RPM;
                float blipThrottle = clamp(rpmGap / 1400f, 0.22f, 0.78f);
                float blipCombustion = availableTorque * blipThrottle
                        * clamp((limiter - rpm) / 240f, 0f, 1f);
                combustion = Math.max(combustion * .35f, blipCombustion);
            } else {
                combustion *= .28f;
            }
        }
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
                tireCapacity, brakeTorque, absEnabled);
        float appliedBrake = brakeTorque * state.absPressure[wheel];

        float rotationSign = Math.abs(radians) > .1f ? Math.signum(radians)
                : Math.abs(groundSpeed) > .05f ? Math.signum(groundSpeed)
                : Math.signum(axleTorque);
        // MSR (Engine Drag Torque Control): when ABS is actively modulating a driven wheel
        // under braking, trim retarding engine-overrun torque alongside hydraulic pressure
        // so closed-throttle engine drag cannot pull the unloaded rear axle into lockup.
        float effectiveAxleTorque = axleTorque;
        if (absEnabled && brakeTorque > 10f && rotationSign != 0f
                && axleTorque * rotationSign < 0f) {
            effectiveAxleTorque *= state.absPressure[wheel];
        }
        float dragTorque = .24f * radians;
        float freeRadians = radians + (effectiveAxleTorque - rotationSign * appliedBrake - dragTorque)
                * dt / WHEEL_INERTIA;
        if (appliedBrake > Math.abs(effectiveAxleTorque)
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
        if (appliedBrake > Math.abs(effectiveAxleTorque) + Math.abs(contactForce) * WHEEL_RADIUS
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
                tireCapacity, brakeTorque, absEnabled);
        float appliedBrake = brakeTorque * state.absPressure[wheel];

        float rotationSign = Math.abs(radians) > .1f ? Math.signum(radians)
                : Math.abs(groundSpeed) > .05f ? Math.signum(groundSpeed)
                : Math.signum(axleTorque);
        float effectiveAxleTorque = axleTorque;
        if (absEnabled && brakeTorque > 10f && rotationSign != 0f
                && axleTorque * rotationSign < 0f) {
            effectiveAxleTorque *= state.absPressure[wheel];
        }
        float dragTorque = .24f * radians;
        float freeRadians = radians + (effectiveAxleTorque - rotationSign * appliedBrake - dragTorque)
                * dt / WHEEL_INERTIA;
        if (appliedBrake > Math.abs(effectiveAxleTorque)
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

        // Share the friction ellipse using both applied longitudinal force demand and
        // actual contact-patch longitudinal slip ratio (brush/Pacejka combined-slip model).
        // Peak longitudinal grip occurs around ~11% slip, so a wheel at threshold braking
        // is already utilizing ~100% of its contact patch longitudinally and must soften
        // lateral cornering stiffness symmetrically instead of hooking the front end.
        float demandLong = Math.abs(requiredLong);
        if (appliedBrake > 1f && groundAbs > 0.35f) {
            float requestedBrakeForce = appliedBrake / WHEEL_RADIUS;
            demandLong = Math.max(demandLong, requestedBrakeForce);
        }
        if (Math.abs(effectiveAxleTorque) > 1f) {
            float requestedDriveForce = Math.abs(effectiveAxleTorque) / WHEEL_RADIUS;
            demandLong = Math.max(demandLong, requestedDriveForce);
        }
        float forceNx = demandLong / maxLongCap;
        float brakeBlend = smoothstep(25f, 180f, appliedBrake);
        float instantSlip = groundAbs > 0.5f
                ? Math.abs(radians * WHEEL_RADIUS - groundSpeed) / Math.max(2f, groundAbs)
                : 0f;
        float activeSlip = Math.max(Math.abs(prevSlip), instantSlip * 0.85f);
        float driveSlipNx = Math.max(0f, Math.abs(prevSlip) - 0.14f) * 1.65f;
        float brakeSlipNx = activeSlip / 0.115f;
        float slipNx = driveSlipNx + (brakeSlipNx - driveSlipNx) * brakeBlend;
        float nx = clamp(Math.max(forceNx, slipNx), 0f, 1.55f + 0.65f * brakeBlend);

        float clampedLat = clamp(desiredLateralForce, -maxLatCap, maxLatCap);
        // Brush-model combined-slip softening: under heavy braking utilization,
        // lateral force transitions from pure-cornering Pacejka stiffness toward the
        // physical slip-vector share sy / hypot(nx, sy) so front threshold braking
        // naturally washes into stable understeer rather than over-rotating the nose.
        float tanAlpha = Math.abs(lateralSpeed) / Math.max(1.1f, groundAbs);
        float sy = clamp(tanAlpha / 0.108f, 0f, 2.2f);
        float slipCombined = (float) Math.hypot(nx, Math.max(0.001f, sy));
        float slipShareLat = slipCombined > 1f
                ? maxLatCap * (sy / slipCombined)
                : maxLatCap * sy;
        float longSaturation = brakeBlend
                * smoothstep(0.38f, 1.02f, nx)
                * smoothstep(2.0f, 7.5f, groundAbs);
        float softenedLatMag = Math.abs(clampedLat) * (1f - longSaturation)
                + Math.min(Math.abs(clampedLat), slipShareLat) * longSaturation;
        float effectiveDesiredLat = Math.signum(clampedLat) * softenedLatMag;

        float ny = Math.abs(effectiveDesiredLat) / maxLatCap;
        float nxCap = 1.55f - 0.20f * brakeBlend;
        float combined = (float) Math.hypot(Math.min(nx, nxCap), ny);

        float longBudget;
        float lateralForce;
        if (combined > 1f) {
            float inv = 1f / combined;
            lateralForce = effectiveDesiredLat * inv;
            longBudget = maxLongCap * (Math.min(nx, nxCap) * inv);
            // Keep a modest free-rolling margin for unloaded unbraked wheels so
            // they keep spinning cleanly through sharp corners.
            if (appliedBrake < 1f && Math.abs(effectiveAxleTorque) < 1f) {
                longBudget = Math.max(longBudget, tireCapacity * 0.16f);
            }
        } else {
            lateralForce = effectiveDesiredLat;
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
        if (appliedBrake > Math.abs(effectiveAxleTorque) + Math.abs(contactLong) * WHEEL_RADIUS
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
                                          float groundAbs, float tireCapacity,
                                          float brakeTorque, boolean absEnabled) {
        if (absEnabled && brakeTorque > 0f && groundAbs > 2.2f) {
            float rollingRadians = radians * Math.signum(groundSpeed);
            float brakingSlip = (groundAbs - rollingRadians * WHEEL_RADIUS)
                    / Math.max(2.5f, groundAbs);
            // 4-channel ABS with EBD (Electronic Brakeforce Distribution):
            // front holds ~10.5% peak threshold slip while rear targets a more
            // conservative ~7.0% slip so the rear axle always retains lateral stability.
            float targetSlip = wheel < 2 ? 0.105f : 0.070f;
            float gripTorqueCap = Math.max(0f, tireCapacity) * WHEEL_RADIUS;
            float eqPressure = clamp(gripTorqueCap / Math.max(1f, brakeTorque), 0.015f, 1f);
            float target;
            if (brakingSlip <= targetSlip) {
                float approach = smoothstep(targetSlip * 0.45f, targetSlip, brakingSlip);
                float preLimit = Math.min(1f, eqPressure * (wheel < 2 ? 1.06f : 0.96f));
                target = 1f + (preLimit - 1f) * approach;
            } else {
                float excess = clamp((brakingSlip - targetSlip) / 0.14f, 0f, 1f);
                target = clamp(eqPressure * (1f - 0.88f * excess), 0.01f, 1f);
            }
            float rate = target < state.absPressure[wheel] ? 48f : 26f;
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

    /**
     * Updates automatic-transmission aggression/timers and chooses the next forward gear
     * when {@code canShift} is true. Models BeamNG.drive-style adaptive shift scheduling:
     * relaxed early upshifts at light partial throttle, decisive single/multi-gear kickdown
     * on firm/full throttle or sudden pedal stab, braking downshifts, lift-off/cornering
     * gear hold, wheelspin protection, and anti-hunting hysteresis.
     */
    static int stepAutoShift(AutoShiftState state, float dt, int gear, float rpm,
                             float forwardSpeed, float throttle, float brake,
                             float lateralAccelMps2, float maxDrivenSlip,
                             float[] ratios, float finalDrive,
                             float upshiftRpm, float downshiftRpm, float redlineRpm,
                             float wheelRadius, boolean sportMode, boolean canShift) {
        if (gear < 1 || gear >= ratios.length) return 1;
        float safeDt = Math.max(1e-4f, dt);
        float t = clamp(throttle, 0f, 1f);
        float b = clamp(brake, 0f, 1f);
        float throttleRate = (t - state.prevThrottle) / safeDt;
        state.prevThrottle = t;

        // 1) Update BeamNG-style driving aggression (fast rise, gradual decay).
        float demand = sportMode ? (float) Math.pow(t, 0.85) : t;
        if (throttleRate > 1.2f && t > 0.42f) {
            demand = Math.max(demand, clamp(t + Math.min(0.35f, (throttleRate - 1.2f) * 0.14f), 0f, 1f));
        }
        if (b > 0.28f && forwardSpeed > 8f) {
            demand = Math.max(demand, clamp(0.40f + 0.55f * b, 0f, 1f));
        }
        float latG = Math.abs(lateralAccelMps2) / 9.81f;
        if (latG > 0.28f && forwardSpeed > 10f) {
            demand = Math.max(demand, clamp((latG - 0.22f) * 0.95f, 0f, 0.86f));
        }
        float aggFloor = sportMode ? 0.56f : 0f;
        float targetAgg = clamp(Math.max(aggFloor, demand), 0f, 1f);
        float aggRate;
        if (targetAgg > state.aggression) {
            aggRate = sportMode ? 9.5f : 6.5f;
        } else {
            aggRate = sportMode ? 0.24f : ((t < 0.08f && b < 0.08f) ? 0.78f : 0.68f);
        }
        state.aggression += (targetAgg - state.aggression) * Math.min(1f, safeDt * aggRate);

        // 2) Lift-off gear hold (don't immediately upshift when lifting off for a corner).
        if (throttleRate < -1.4f && state.aggression > 0.44f && forwardSpeed > 11f) {
            state.liftOffHoldSeconds = Math.max(state.liftOffHoldSeconds,
                    sportMode ? 1.75f : 0.90f);
        }
        state.liftOffHoldSeconds = Math.max(0f, state.liftOffHoldSeconds - safeDt);
        state.postDownshiftHoldSeconds = Math.max(0f, state.postDownshiftHoldSeconds - safeDt);
        state.postUpshiftHoldSeconds = Math.max(0f, state.postUpshiftHoldSeconds - safeDt);

        if (!canShift) return gear;

        float roadRpm = Math.max(0f, forwardSpeed) / wheelRadius
                * ratios[gear] * finalDrive * RADIANS_TO_RPM;
        float rpmSpan = Math.max(1200f, upshiftRpm - downshiftRpm);
        float effAgg = Math.max(state.aggression, t);

        // Convex upshift curve: relaxed early shifts at 15-35% throttle, steep climb to redline at WOT.
        float shiftCurve = sportMode
                ? (float) Math.pow(effAgg, 0.72)
                : (effAgg * effAgg * 0.72f + effAgg * 0.28f);
        float minUpshift = sportMode
                ? (downshiftRpm + rpmSpan * 0.30f)
                : Math.max(1950f, downshiftRpm * 0.88f);
        float highShiftRpm = minUpshift + (upshiftRpm - minUpshift) * shiftCurve;

        // Minimum lugging floor (allows relaxed 5th/6th cruising in Drive, keeps revs up in Sport).
        float luggingRpm = sportMode
                ? Math.max(2050f, downshiftRpm * 0.92f)
                : Math.max(1350f, downshiftRpm * 0.62f);
        float lowShiftRpm = luggingRpm + (downshiftRpm - luggingRpm) * clamp(effAgg * 1.15f, 0f, 1f);

        // Safe landing ceiling for any downshift (never over-rev, never hunt back up immediately).
        float maxSafeDownshiftRpm = Math.min(redlineRpm * 0.88f,
                upshiftRpm * (sportMode ? 0.86f : 0.82f));
        float antiHuntCeiling = Math.min(maxSafeDownshiftRpm, highShiftRpm - 620f);

        // 3) Kickdown on firm/full throttle or rapid throttle stab (supports multi-gear skip-shift).
        float kickStart = sportMode ? 0.45f : 0.62f;
        float kickSpan = sportMode ? 0.40f : 0.33f;
        float kickIntensity = clamp((t - kickStart) / kickSpan, 0f, 1f);
        if (throttleRate > 1.8f && t >= (sportMode ? 0.42f : 0.55f)) {
            kickIntensity = Math.max(kickIntensity, clamp(t * 0.85f, 0f, 1f));
        }
        if (gear > 1 && kickIntensity > 0.05f && b < 0.12f) {
            float desiredLandingCeiling = lowShiftRpm
                    + (antiHuntCeiling - lowShiftRpm) * kickIntensity;
            float triggerRpm = lowShiftRpm
                    + (maxSafeDownshiftRpm * 0.74f - lowShiftRpm) * kickIntensity;
            // After a recent upshift, never kick back down on steady/held throttle;
            // only override if the driver meaningfully increased throttle after the shift.
            boolean throttleIncreasedAfterUpshift = (t - state.upshiftThrottle) > 0.25f;
            boolean allowAfterUpshift = state.postUpshiftHoldSeconds <= 0f
                    || (kickIntensity >= 0.55f && throttleIncreasedAfterUpshift);
            if (allowAfterUpshift && roadRpm < triggerRpm) {
                int bestGear = gear;
                for (int candidate = gear - 1; candidate >= 1; candidate--) {
                    float candidateRpm = roadRpm * ratios[candidate] / ratios[gear];
                    if (candidateRpm <= desiredLandingCeiling && candidateRpm <= antiHuntCeiling) {
                        bestGear = candidate;
                    } else {
                        break;
                    }
                }
                if (bestGear < gear) {
                    state.lastShiftDown = true;
                    state.postDownshiftHoldSeconds = sportMode ? 1.15f : 0.85f;
                    state.postUpshiftHoldSeconds = 0f;
                    return bestGear;
                }
            }
        }

        // 4) Active braking downshifts (sequential 1-gear-at-a-time rev-matched engine braking,
        // inhibited when rear driven tires are already slipping under heavy braking).
        float brakeThresh = sportMode ? 0.16f : 0.32f;
        if (gear > 1 && b >= brakeThresh && t < 0.15f && forwardSpeed > 6f
                && maxDrivenSlip < 0.11f) {
            float brakeLandingCeiling = Math.min(maxSafeDownshiftRpm,
                    downshiftRpm + rpmSpan * (sportMode ? (0.36f + 0.30f * b) : (0.18f + 0.24f * b)));
            float brakeTriggerRpm = downshiftRpm
                    + rpmSpan * (sportMode ? (0.20f + 0.16f * b) : (0.04f + 0.12f * b));
            float lowerRpm = roadRpm * ratios[gear - 1] / ratios[gear];
            if (roadRpm < brakeTriggerRpm && lowerRpm <= brakeLandingCeiling) {
                state.lastShiftDown = true;
                state.postDownshiftHoldSeconds = sportMode ? 0.90f : 0.55f;
                state.postUpshiftHoldSeconds = 0f;
                return gear - 1;
            }
        }

        // 5) Normal deceleration / lugging downshift.
        if (gear > 1 && roadRpm < lowShiftRpm) {
            int bestGear = gear - 1;
            // If speed dropped rapidly during a shift cooldown, catch up cleanly.
            while (bestGear > 1) {
                float lowerRpm = roadRpm * ratios[bestGear - 1] / ratios[gear];
                if (roadRpm * ratios[bestGear] / ratios[gear] < luggingRpm
                        && lowerRpm <= maxSafeDownshiftRpm) {
                    bestGear--;
                } else {
                    break;
                }
            }
            state.lastShiftDown = true;
            state.postDownshiftHoldSeconds = 0.45f;
            state.postUpshiftHoldSeconds = 0f;
            return bestGear;
        }

        // 6) Upshift (respecting true vehicle speed, wheelspin inhibit, lift-off/cornering hold).
        // Real sports car TCUs compare driven vs non-driven wheel speed: spinning rear tires
        // must NOT trigger an early upshift, and at high throttle true road-speed RPM must
        // clear the kickdown ceiling so the gearbox can never stutter 1->2->1.
        boolean nearRedline = rpm > upshiftRpm * 0.96f;
        boolean spinningHard = maxDrivenSlip > 0.22f;
        boolean roadSpeedAtRedline = roadRpm >= upshiftRpm * 0.94f;
        boolean upshiftHeld = (state.liftOffHoldSeconds > 0f
                || state.postDownshiftHoldSeconds > 0f
                || (latG > 0.55f && t < 0.75f))
                && !roadSpeedAtRedline;
        // Require true ground-speed RPM to clear the kickdown ceiling under hard throttle
        // so 1->2->1 hunting is impossible, while still permitting normal torque-converter
        // slip when the driven tires have full grip.
        float minRoadRpmForUpshift = highShiftRpm * (0.74f + 0.08f * t);
        if (t > 0.65f) {
            minRoadRpmForUpshift = Math.max(minRoadRpmForUpshift, maxSafeDownshiftRpm + 150f);
        }
        float nextRoadRpm = gear < ratios.length - 1
                ? roadRpm * ratios[gear + 1] / ratios[gear] : 0f;
        if (!upshiftHeld && (!spinningHard || roadSpeedAtRedline)
                && t > 0.05f && b < 0.10f
                && gear < ratios.length - 1
                && rpm > highShiftRpm
                && roadRpm > minRoadRpmForUpshift
                && forwardSpeed > 4.5f
                && nextRoadRpm > luggingRpm + 180f) {
            state.lastShiftDown = false;
            state.upshiftThrottle = t;
            state.postUpshiftHoldSeconds = 0.65f;
            return gear + 1;
        }
        return gear;
    }

    static int nextForwardGear(int gear, float rpm, float forwardSpeed, float throttle,
                               float[] ratios, float finalDrive, float upshiftRpm,
                               float downshiftRpm, float wheelRadius) {
        if (gear < 1 || gear >= ratios.length) return 1;
        float t = clamp(throttle, 0f, 1f);
        float roadRpm = Math.max(0f, forwardSpeed) / wheelRadius
                * ratios[gear] * finalDrive * RADIANS_TO_RPM;
        float luggingRpm = Math.max(1350f, downshiftRpm * 0.62f);
        float lowShiftRpm = luggingRpm + (downshiftRpm - luggingRpm) * t;
        float minUpshift = Math.max(1950f, downshiftRpm * 0.88f);
        float shiftCurve = t * t * 0.56f + t * 0.44f;
        float highShiftRpm = minUpshift + (upshiftRpm - minUpshift) * shiftCurve;

        // Stateless single-step kickdown support for firm/full throttle.
        float kickIntensity = clamp((t - 0.62f) / 0.33f, 0f, 1f);
        if (gear > 1 && kickIntensity > 0.05f) {
            float maxSafeRpm = upshiftRpm * 0.82f;
            float antiHuntCeiling = Math.min(maxSafeRpm, highShiftRpm - 620f);
            float desiredLandingCeiling = lowShiftRpm
                    + (antiHuntCeiling - lowShiftRpm) * kickIntensity;
            float triggerRpm = lowShiftRpm
                    + (maxSafeRpm * 0.74f - lowShiftRpm) * kickIntensity;
            float lowerRpm = roadRpm * ratios[gear - 1] / ratios[gear];
            if (roadRpm < triggerRpm
                    && lowerRpm <= desiredLandingCeiling
                    && lowerRpm <= antiHuntCeiling) {
                return gear - 1;
            }
        }

        float nextRoadRpm = gear < ratios.length - 1
                ? roadRpm * ratios[gear + 1] / ratios[gear] : 0f;
        if (t > .06f && gear < ratios.length - 1 && rpm > highShiftRpm
                && roadRpm > highShiftRpm * .72f && forwardSpeed > 5f
                && nextRoadRpm > luggingRpm + 180f) {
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
