package com.impactvalley.mobile;

/** Fixed-input checks for stability interventions and the drift escape path. */
public final class StabilityControlModelTest {
    private static final float DT = 1f / 120f;
    private static final float[] CONTACT = {3800f, 3800f, 3800f, 3800f};

    public static void main(String[] args) {
        straightAndSettledCornerNeedNoCorrection();
        oversteerBrakesTheOutsideFront();
        understeerBrakesTheInsideRear();
        saturatedFrontTiresDoNotGetRearBrakeYaw();
        sideslipChangesTheRecoveryDemand();
        gripLimitsRequestedYawRate();
        interventionUsesHysteresis();
        lowSpeedReverseAndHandbrakeLeaveTheDriverAlone();
        absentWheelContactCannotBrakeThatWheel();
        torqueAndBrakeCommandsStayBounded();
        fixedInputsAreDeterministic();
        badSensorSamplesCannotPoisonTheSolver();
        System.out.println("Stability control tests passed");
    }

    private static void straightAndSettledCornerNeedNoCorrection() {
        StabilityControlModel.State state = new StabilityControlModel.State();
        drive(state, 150, 25f, 0f, 0f, 0f, 1.05f, 0f, .8f, CONTACT);
        noBrake(state, "straight cruise");
        near(state.engineTorqueScale, 1f, .0001f, "straight cruise torque");
        check(!state.intervening, "straight cruise must not engage ESC");

        StabilityControlModel.step(state, DT, true, 20f, 0f,
                .032f, 0f, 1.05f, 0f, .5f, CONTACT);
        float settledYaw = state.targetYawRateRadS;
        state.reset();
        drive(state, 150, 20f, 0f, .032f, settledYaw,
                1.05f, 0f, .5f, CONTACT);
        noBrake(state, "settled gentle corner");
        check(!state.intervening, "ordinary corner must not engage ESC");
    }

    private static void oversteerBrakesTheOutsideFront() {
        StabilityControlModel.State state = new StabilityControlModel.State();
        drive(state, 130, 23f, 0f, 0f, .85f, 1f, 0f, .85f, CONTACT);
        check(state.intervening, "rightward spin should engage ESC");
        check(state.selectedWheel == StabilityControlModel.FRONT_LEFT,
                "rightward spin needs front-left braking");
        check(state.brakeCommandNm[0] > 400f,
                "rightward spin should produce useful correction");
        zeroOtherWheels(state, 0, "rightward spin");
        check(state.engineTorqueScale < .9f,
                "throttle should be trimmed during a spin");

        state.reset();
        drive(state, 130, 23f, 0f, 0f, -.85f, 1f, 0f, .85f, CONTACT);
        check(state.selectedWheel == StabilityControlModel.FRONT_RIGHT,
                "leftward spin needs front-right braking");
        check(state.brakeCommandNm[1] > 400f,
                "leftward spin should produce useful correction");
        zeroOtherWheels(state, 1, "leftward spin");
    }

    private static void understeerBrakesTheInsideRear() {
        StabilityControlModel.State state = new StabilityControlModel.State();
        drive(state, 130, 20f, 0f, .035f, 0f, 1f, 0f, .8f, CONTACT);
        check(state.targetYawRateRadS > .20f,
                "right steering should request meaningful positive yaw");
        check(state.selectedWheel == StabilityControlModel.REAR_RIGHT,
                "right understeer needs rear-right braking");
        check(state.brakeCommandNm[3] > 200f,
                "right understeer should receive useful brake torque");
        zeroOtherWheels(state, 3, "right understeer");

        state.reset();
        drive(state, 130, 20f, 0f, -.035f, 0f, 1f, 0f, .8f, CONTACT);
        check(state.selectedWheel == StabilityControlModel.REAR_LEFT,
                "left understeer needs rear-left braking");
        check(state.brakeCommandNm[2] > 200f,
                "left understeer should receive useful brake torque");
        zeroOtherWheels(state, 2, "left understeer");
    }

    private static void saturatedFrontTiresDoNotGetRearBrakeYaw() {
        StabilityControlModel.State state = new StabilityControlModel.State();
        drive(state, 130, 27.8f, 0f, .12f, 0f, 1f, 0f, .8f, CONTACT);
        check(state.intervening, "large understeer still engages torque control");
        check(state.selectedWheel == -1,
                "inside-rear brake cannot rotate tires at the grip limit");
        noBrake(state, "saturated understeer");
        check(state.engineTorqueScale < .9f,
                "ESC should reduce propulsion while front grip recovers");
    }

    private static void sideslipChangesTheRecoveryDemand() {
        StabilityControlModel.State aligned = new StabilityControlModel.State();
        StabilityControlModel.State sliding = new StabilityControlModel.State();
        drive(aligned, 130, 20f, 0f, .02f, .38f,
                1f, 0f, .7f, CONTACT);
        drive(sliding, 130, 20f, -4.8f, .02f, .38f,
                1f, 0f, .7f, CONTACT);
        check(sliding.sideslipRad < -.2f,
                "rightward spin should show negative body-axis sideslip");
        check(sliding.targetYawRateRadS < aligned.targetYawRateRadS - .10f,
                "sideslip should ask for earlier spin recovery");
        check(sliding.brakeCommandNm[StabilityControlModel.FRONT_LEFT]
                        > aligned.brakeCommandNm[StabilityControlModel.FRONT_LEFT] + 100f,
                "spin recovery should strengthen when the tail steps out");
    }

    private static void gripLimitsRequestedYawRate() {
        StabilityControlModel.State dry = new StabilityControlModel.State();
        StabilityControlModel.State wet = new StabilityControlModel.State();
        StabilityControlModel.step(dry, DT, true, 30f, 0f,
                .16f, 0f, 1.05f, 0f, .6f, CONTACT);
        StabilityControlModel.step(wet, DT, true, 30f, 0f,
                .16f, 0f, .48f, 0f, .6f, CONTACT);
        check(dry.targetYawRateRadS > wet.targetYawRateRadS + .10f,
                "wet road should limit requested highway yaw");
        check(wet.targetYawRateRadS > 0f,
                "grip limit must preserve the steering direction");
    }

    private static void interventionUsesHysteresis() {
        StabilityControlModel.State state = new StabilityControlModel.State();
        drive(state, 120, 20f, 0f, 0f, .4f, 1f, 0f, .7f, CONTACT);
        check(state.intervening, "large yaw error must engage ESC");
        drive(state, 120, 20f, 0f, 0f, .14f, 1f, 0f, .7f, CONTACT);
        check(state.intervening,
                "moderate residual yaw should hold intervention to avoid chatter");
        drive(state, 120, 20f, 0f, 0f, .02f, 1f, 0f, .7f, CONTACT);
        check(!state.intervening, "near-zero yaw error should release ESC");
        noBrake(state, "settled recovery");
    }

    private static void lowSpeedReverseAndHandbrakeLeaveTheDriverAlone() {
        StabilityControlModel.State state = new StabilityControlModel.State();
        drive(state, 120, 22f, 0f, 0f, .8f, 1f, 0f, .9f, CONTACT);
        check(state.brakeCommandNm[0] > 0f, "setup must engage controller");

        StabilityControlModel.step(state, DT, true, 4f, 0f,
                .3f, .8f, 1f, 0f, .9f, CONTACT);
        noBrake(state, "parking speed");
        near(state.engineTorqueScale, 1f, 0f, "parking speed torque");
        drive(state, 120, -15f, 0f, .3f, .8f, 1f, 0f, .9f, CONTACT);
        noBrake(state, "reverse");

        drive(state, 120, 22f, 0f, 0f, .8f, 1f, .8f, .9f, CONTACT);
        noBrake(state, "intentional handbrake drift");
        near(state.engineTorqueScale, 1f, 0f,
                "handbrake drift torque must remain available");
        drive(state, 120, 22f, 0f, 0f, .8f, 1f, 0f, .9f, CONTACT);
        StabilityControlModel.step(state, DT, false, 22f, 0f,
                0f, .8f, 1f, 0f, .9f, CONTACT);
        noBrake(state, "driver-disabled controller");
    }

    private static void absentWheelContactCannotBrakeThatWheel() {
        float[] loads = {0f, 3800f, 3800f, 3800f};
        StabilityControlModel.State state = new StabilityControlModel.State();
        drive(state, 130, 23f, 0f, 0f, .85f, 1f, 0f, .8f, loads);
        noBrake(state, "airborne front-left wheel");
        check(state.selectedWheel == -1,
                "unloaded correction wheel cannot create a yaw moment");
    }

    private static void torqueAndBrakeCommandsStayBounded() {
        StabilityControlModel.State state = new StabilityControlModel.State();
        drive(state, 250, 70f, 18f, .65f, -4f,
                1.5f, 0f, 1f, CONTACT);
        check(state.engineTorqueScale >= .63f && state.engineTorqueScale <= 1f,
                "engine cut must leave enough power to remain driveable");
        for (float command : state.brakeCommandNm)
            check(command >= 0f && command <= 881f,
                    "supplementary braking must stay within caliper authority");
    }

    private static void fixedInputsAreDeterministic() {
        StabilityControlModel.State one = new StabilityControlModel.State();
        StabilityControlModel.State two = new StabilityControlModel.State();
        for (int frame = 0; frame < 300; frame++) {
            float yaw = frame < 60 ? 0f : frame < 180 ? .68f : .07f;
            float lateral = frame < 100 ? 0f : -2.3f;
            StabilityControlModel.step(one, DT, true, 26f, lateral,
                    .04f, yaw, .9f, 0f, .75f, CONTACT);
            StabilityControlModel.step(two, DT, true, 26f, lateral,
                    .04f, yaw, .9f, 0f, .75f, CONTACT);
            near(one.engineTorqueScale, two.engineTorqueScale, 0f,
                    "identical torque path at frame " + frame);
            near(one.yawErrorRadS, two.yawErrorRadS, 0f,
                    "identical yaw path at frame " + frame);
            for (int wheel = 0; wheel < 4; wheel++)
                near(one.brakeCommandNm[wheel], two.brakeCommandNm[wheel], 0f,
                        "identical brake path at frame " + frame);
        }
    }

    private static void badSensorSamplesCannotPoisonTheSolver() {
        StabilityControlModel.State state = new StabilityControlModel.State();
        float[] loads = {Float.NaN, Float.POSITIVE_INFINITY, -500f, 3800f};
        drive(state, 120, 20f, Float.NaN, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NaN, 0f,
                Float.POSITIVE_INFINITY, loads);
        check(Float.isFinite(state.targetYawRateRadS)
                        && Float.isFinite(state.yawErrorRadS)
                        && Float.isFinite(state.engineTorqueScale),
                "bad sensor values must leave controller state finite");
        for (float command : state.brakeCommandNm)
            check(Float.isFinite(command), "bad sensor values must leave brakes finite");
        StabilityControlModel.step(state, Float.NaN, true, 20f, 0f,
                0f, .9f, 1f, 0f, 1f, CONTACT);
        check(Float.isFinite(state.engineTorqueScale),
                "bad frame duration must not corrupt controller state");
    }

    private static void drive(StabilityControlModel.State state, int frames,
                              float forward, float lateral, float steer, float yaw,
                              float grip, float handbrake, float throttle,
                              float[] normalLoads) {
        for (int i = 0; i < frames; i++)
            StabilityControlModel.step(state, DT, true, forward, lateral,
                    steer, yaw, grip, handbrake, throttle, normalLoads);
    }

    private static void zeroOtherWheels(StabilityControlModel.State state,
                                        int selected, String reason) {
        for (int wheel = 0; wheel < 4; wheel++) {
            if (wheel != selected)
                near(state.brakeCommandNm[wheel], 0f, .01f,
                        reason + " other wheel " + wheel);
        }
    }

    private static void noBrake(StabilityControlModel.State state, String reason) {
        for (int wheel = 0; wheel < 4; wheel++)
            near(state.brakeCommandNm[wheel], 0f, .01f,
                    reason + " wheel " + wheel);
    }

    private static void near(float actual, float expected, float tolerance,
                             String reason) {
        check(Math.abs(actual - expected) <= tolerance,
                reason + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
