package com.impactvalley.mobile;

/**
 * Electronic stability control for a four-wheel, forward-driving vehicle.
 * Positive steering and yaw turn the nose toward the vehicle's right. Wheel
 * order is front left, front right, rear left, rear right. The caller supplies
 * body-axis speeds and the most recent normal load of each wheel once per
 * fixed physics slice. No object is allocated while stepping.
 *
 * <p>The controller compares the measured yaw rate with a grip-limited bicycle
 * model and also reacts to sideslip. It brakes the outside front wheel to
 * arrest oversteer or the inside rear wheel to help an understeering car turn.
 * Modest torque reduction helps the tires recover without overriding the
 * driver's steering. Handbrake use disables intervention for deliberate drifts.
 */
final class StabilityControlModel {
    static final int FRONT_LEFT = 0;
    static final int FRONT_RIGHT = 1;
    static final int REAR_LEFT = 2;
    static final int REAR_RIGHT = 3;

    private static final float WHEELBASE_M = 2.93f;
    private static final float GRAVITY = 9.81f;
    private static final float MIN_SPEED_MPS = 6f;
    private static final float FULL_SPEED_MPS = 11f;
    private static final float ENGAGE_ERROR_RAD_S = .19f;
    private static final float RELEASE_ERROR_RAD_S = .095f;
    private static final float MAX_FRONT_BRAKE_NM = 880f;
    private static final float MAX_REAR_BRAKE_NM = 690f;

    static final class State {
        /** Supplementary hydraulic command; add before BrakeModel.stepWheel. */
        final float[] brakeCommandNm = new float[4];
        /** Multiply available engine torque by this before stepEngine. */
        float engineTorqueScale = 1f;
        /** Exposed for dashboard diagnostics and deterministic tests. */
        float targetYawRateRadS;
        float sideslipRad;
        float yawErrorRadS;
        boolean intervening;
        int selectedWheel = -1;

        private float filteredError;
        private float torqueCut;

        void reset() {
            for (int wheel = 0; wheel < 4; wheel++) brakeCommandNm[wheel] = 0f;
            engineTorqueScale = 1f;
            targetYawRateRadS = 0f;
            sideslipRad = 0f;
            yawErrorRadS = 0f;
            intervening = false;
            selectedWheel = -1;
            filteredError = 0f;
            torqueCut = 0f;
        }
    }

    private StabilityControlModel() { }

    /**
     * Computes supplemental brake commands and an engine torque scale.
     * gripCoefficient is the effective road/tire friction estimate, near 1 on
     * dry asphalt and lower on wet roads or gravel. A null load array means
     * every wheel has ordinary contact; an array must contain four entries.
     *
     * <p>At low speed, in reverse, or with the handbrake pulled, output is
     * cleared immediately. Call reset after a vehicle reset or repair.
     */
    static void step(State state, float dt, boolean enabled,
                     float forwardSpeedMps, float lateralSpeedMps,
                     float steeringAngleRad, float measuredYawRateRadS,
                     float gripCoefficient, float handbrake, float throttle,
                     float[] normalLoadN) {
        if (state == null) throw new IllegalArgumentException("state");
        if (normalLoadN != null && normalLoadN.length < 4)
            throw new IllegalArgumentException("four wheel loads required");
        if (!Float.isFinite(dt) || dt <= 0f) return;

        float forward = finite(forwardSpeedMps);
        float lateral = finite(lateralSpeedMps);
        float steer = clamp(finite(steeringAngleRad), -.65f, .65f);
        float yaw = clamp(finite(measuredYawRateRadS), -4f, 4f);
        float grip = clamp(finite(gripCoefficient), .25f, 1.5f);
        float parking = clamp(finite(handbrake), 0f, 1f);
        float pedal = clamp(finite(throttle), 0f, 1f);
        if (!enabled || forward <= MIN_SPEED_MPS || parking >= .18f) {
            state.reset();
            return;
        }

        float speedAuthority = smoothstep(MIN_SPEED_MPS, FULL_SPEED_MPS, forward);
        float handbrakeAuthority = 1f - smoothstep(.05f, .18f, parking);
        float authority = speedAuthority * handbrakeAuthority;

        // The steering demand cannot require more lateral acceleration than
        // the tires can plausibly supply. This prevents a large steering angle
        // at highway speed from triggering the controller continuously.
        float kinematicYaw = forward * (float) Math.tan(steer) / WHEELBASE_M;
        float gripYawLimit = .80f * grip * GRAVITY / Math.max(7f, forward);
        float lateralDemandFraction = Math.abs(kinematicYaw) * forward
                / Math.max(.1f, grip * GRAVITY);
        float desired = clamp(kinematicYaw, -gripYawLimit, gripYawLimit);

        // Body-right velocity is positive when velocity points right of the
        // nose. A negative slip angle during a right spin asks for less yaw.
        float slip = (float) Math.atan2(lateral, Math.max(3f, forward));
        slip = clamp(slip, -.55f, .55f);
        desired = clamp(desired + .62f * slip,
                -gripYawLimit * 1.15f, gripYawLimit * 1.15f);
        float error = yaw - desired;
        state.targetYawRateRadS = desired;
        state.sideslipRad = slip;
        state.filteredError += (error - state.filteredError)
                * Math.min(1f, dt * 12f);
        state.yawErrorRadS = state.filteredError;

        float magnitude = Math.abs(state.filteredError);
        if (state.intervening) {
            if (magnitude <= RELEASE_ERROR_RAD_S) state.intervening = false;
        } else if (magnitude >= ENGAGE_ERROR_RAD_S) {
            state.intervening = true;
        }

        float brakeTargetNm = 0f;
        float cutTarget = 0f;
        int selected = -1;
        if (state.intervening) {
            float correction = -state.filteredError;
            // Counter-steering against an active spin (yaw opposite to desired turn rate)
            // or an outward-swinging tail (yaw * slip < 0) is always oversteer, never understeer.
            boolean activeOversteerSpin = yaw * desired < -0.01f
                    || yaw * slip < -0.015f;
            boolean understeer = !activeOversteerSpin
                    && Math.abs(desired) >= .07f
                    && desired * correction > 0f;
            // An inside-rear brake can rotate a moderately understeering car.
            // At highway speed, when the steering request already exceeds tire grip,
            // that yaw impulse only makes the saturated car slide further sideways;
            // at low-to-mid cornering speeds it still provides clean torque-vectoring bite.
            float understeerDemandCap = .75f + .60f * (1f - smoothstep(14f, 22f, forward));
            boolean rearBrakeHasAuthority = lateralDemandFraction < understeerDemandCap
                    && Math.abs(slip) < .10f;
            selected = understeer && !rearBrakeHasAuthority ? -1
                    : correction > 0f
                    ? (understeer ? REAR_RIGHT : FRONT_RIGHT)
                    : (understeer ? REAR_LEFT : FRONT_LEFT);

            // In body coordinates a right-hand brake force makes positive yaw.
            // Rear right helps a right turn; front left arrests a right spin.
            float intensity = clamp((magnitude - RELEASE_ERROR_RAD_S) / .45f,
                    0f, 1f);
            float load = selected < 0 ? 0f : normalLoadN == null ? 3800f
                    : Math.max(0f, finite(normalLoadN[selected]));
            float loadAuthority = smoothstep(200f, 2800f, load);
            brakeTargetNm = (understeer ? MAX_REAR_BRAKE_NM
                    : MAX_FRONT_BRAKE_NM) * intensity * authority * loadAuthority;
            if (pedal > .20f) {
                cutTarget = (understeer ? (rearBrakeHasAuthority ? .22f : .35f)
                        : .36f) * intensity
                        * authority * smoothstep(.20f, .70f, pedal);
            }
            if (brakeTargetNm < .5f) selected = -1;
        }

        state.selectedWheel = selected;
        for (int wheel = 0; wheel < 4; wheel++) {
            float target = wheel == selected ? brakeTargetNm : 0f;
            float rate = target > state.brakeCommandNm[wheel] ? 12f : 24f;
            state.brakeCommandNm[wheel] += (target - state.brakeCommandNm[wheel])
                    * Math.min(1f, dt * rate);
            if (state.brakeCommandNm[wheel] < .01f)
                state.brakeCommandNm[wheel] = 0f;
        }
        float cutRate = cutTarget > state.torqueCut ? 7f : 15f;
        state.torqueCut += (cutTarget - state.torqueCut)
                * Math.min(1f, dt * cutRate);
        state.engineTorqueScale = 1f - state.torqueCut;
    }

    private static float finite(float value) {
        return Float.isFinite(value) ? value : 0f;
    }

    private static float smoothstep(float start, float end, float value) {
        float t = clamp((value - start) / (end - start), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
