package com.impactvalley.mobile;

/** Fixed-step proving-ground measurements from repeatable synthetic drives. */
public final class HandlingTestAreaTest {
    private static int assertions;

    public static void main(String[] args) {
        startsFaceTheirCourses();
        dragRunMeasuresLaunchAndRunoff();
        slalomRequiresAlternatingPasses();
        skidpadNeedsOneOnRadiusLap();
        brakingDistanceTracksAContinuousStop();
        System.out.println("Handling test area passed (" + assertions + " assertions)");
    }

    private static void startsFaceTheirCourses() {
        near(HandlingTestArea.startX(HandlingTestArea.DRAG),
                HandlingTestArea.DRAG_X, .001f, "drag start x");
        near(HandlingTestArea.startZ(HandlingTestArea.DRAG),
                HandlingTestArea.DRAG_START_Z, .001f, "drag staged at line");
        near(HandlingTestArea.startYaw(HandlingTestArea.DRAG),
                (float) Math.PI, .001f, "drag starts northbound");
        near(HandlingTestArea.startYaw(HandlingTestArea.SKIDPAD),
                (float) (Math.PI / 2), .001f,
                "skidpad start is tangential to a circle");
        check(HandlingTestArea.slalomConeX(0) < HandlingTestArea.SLALOM_X
                        && HandlingTestArea.slalomConeX(1) > HandlingTestArea.SLALOM_X,
                "slalom cones alternate around lane center");
    }

    private static void dragRunMeasuresLaunchAndRunoff() {
        HandlingTestArea.Session session = new HandlingTestArea.Session(
                HandlingTestArea.DRAG);
        float dt = .02f, speed = 0f, z = HandlingTestArea.DRAG_START_Z;
        session.update(dt, HandlingTestArea.DRAG_X, z, 0f,
                0f, 0f, 0f, 1, 0f);
        for (int step = 0; step < 2400 && !session.telemetry().complete; step++) {
            speed = Math.min(80f, speed + 6f * dt);
            z += speed * dt;
            int gear = speed < 20f ? 1 : speed < 35f ? 2
                    : speed < 50f ? 3 : speed < 65f ? 4 : 5;
            session.update(dt, HandlingTestArea.DRAG_X, z, speed,
                    .035f, 0f, 0f, gear, 450f);
        }
        HandlingTestArea.Telemetry result = session.telemetry();
        check(result.complete && result.valid,
                "full strip run finishes without a false off-course penalty");
        near(result.zeroTo100Seconds, 100f / 3.6f / 6f - .5f / 6f,
                .16f, "staged 0–100 uses car motion instead of rolling gate");
        near(result.hundredTo200Seconds, 100f / 3.6f / 6f,
                .16f, "100–200 threshold interpolation");
        check(result.distanceM > 1500f && result.distanceM < 1700f,
                "run measures the 1.6 km strip");
        check(result.peakSpeedKmh >= 285f,
                "strip is long enough to reach the capped high speed");
        check(result.score > 0f && result.score <= 100f,
                "clean timed run gets a bounded comparison score");
        check(result.gear == 5 && result.gearChanges == 4,
                "run records actual upshifts without counting staged first gear");
        near(result.peakEngineTorqueNm, 450f, .001f,
                "run captures actual peak engine torque input");
        near(result.averageEngineTorqueNm, 450f, 1f,
                "run averages measured engine torque over time");
        check(HandlingTestArea.DRAG_END_Z - HandlingTestArea.DRAG_FINISH_Z
                        >= 350f,
                "runoff remains paved beyond the timing line");
    }

    private static void slalomRequiresAlternatingPasses() {
        HandlingTestArea.Session clean = new HandlingTestArea.Session(
                HandlingTestArea.SLALOM);
        HandlingTestArea.Session straight = new HandlingTestArea.Session(
                HandlingTestArea.SLALOM);
        float z = HandlingTestArea.startZ(HandlingTestArea.SLALOM);
        clean.update(.1f, HandlingTestArea.SLALOM_X, z, 15f, 0f, 0f, 0f);
        straight.update(.1f, HandlingTestArea.SLALOM_X, z, 15f, 0f, 0f, 0f);
        for (int step = 0; step < 500 && !clean.telemetry().complete; step++) {
            z += 1.5f;
            float phase = (float) (Math.PI * (z - 900f) / 60f);
            float weavingX = HandlingTestArea.SLALOM_X
                    + 2.6f * (float) Math.cos(phase);
            clean.update(.1f, weavingX, z, 15f, .08f, 0f, 0f);
            straight.update(.1f, HandlingTestArea.SLALOM_X, z, 15f,
                    .02f, 0f, 0f);
        }
        check(clean.telemetry().complete && clean.telemetry().valid,
                "alternating passes produce a valid slalom result");
        check(clean.telemetry().gatesCleared == HandlingTestArea.SLALOM_GATE_COUNT
                        && clean.telemetry().missedGates == 0,
                "each cone is checked at its crossing rather than after the run");
        check(straight.telemetry().complete && !straight.telemetry().valid,
                "driving straight through the markers does not count as a slalom");
        check(straight.telemetry().missedGates
                        == HandlingTestArea.SLALOM_GATE_COUNT
                        && straight.telemetry().score == 0f,
                "missed cone sides invalidate the comparison score");
    }

    private static void skidpadNeedsOneOnRadiusLap() {
        HandlingTestArea.Session clean = new HandlingTestArea.Session(
                HandlingTestArea.SKIDPAD);
        HandlingTestArea.Session offRadius = new HandlingTestArea.Session(
                HandlingTestArea.SKIDPAD);
        float angle = (float) (-Math.PI / 2);
        float initialX = HandlingTestArea.SKIDPAD_X;
        float initialZ = HandlingTestArea.startZ(HandlingTestArea.SKIDPAD);
        clean.update(.02f, initialX, initialZ, 0f, 0f, 0f, 0f);
        offRadius.update(.02f, initialX, initialZ, 0f, 0f, 0f, 0f);
        for (int step = 0; step < 1300 && !clean.telemetry().complete; step++) {
            angle += .02f * 12f / HandlingTestArea.SKIDPAD_TARGET_RADIUS;
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            clean.update(.02f, HandlingTestArea.SKIDPAD_X
                            + HandlingTestArea.SKIDPAD_TARGET_RADIUS * cos,
                    HandlingTestArea.SKIDPAD_Z
                            + HandlingTestArea.SKIDPAD_TARGET_RADIUS * sin,
                    12f, .06f, 0f, 0f);
            float outerRadius = step == 0
                    ? HandlingTestArea.SKIDPAD_TARGET_RADIUS : 48f;
            offRadius.update(.02f, HandlingTestArea.SKIDPAD_X + outerRadius * cos,
                    HandlingTestArea.SKIDPAD_Z + outerRadius * sin,
                    12f, .06f, 0f, 0f);
        }
        check(clean.telemetry().complete && clean.telemetry().valid
                        && clean.telemetry().lapCount == 1,
                "one continuous target-radius lap finishes the skidpad");
        check(clean.telemetry().firstLapSeconds > 17f
                        && clean.telemetry().firstLapSeconds < 19f,
                "lap timer follows physical radius and speed");
        check(offRadius.telemetry().complete && !offRadius.telemetry().valid
                        && offRadius.telemetry().score == 0f,
                "cutting a different radius invalidates the lap");
    }

    private static void brakingDistanceTracksAContinuousStop() {
        HandlingTestArea.Session braking = new HandlingTestArea.Session(
                HandlingTestArea.DRAG);
        float dt = .02f, z = 2400f, speed = 30f;
        braking.update(dt, HandlingTestArea.DRAG_X, z, speed, 0f, 0f, 1f);
        for (int step = 0; step < 300 && speed > 0f; step++) {
            float next = Math.max(0f, speed - 6f * dt);
            z += (speed + next) * .5f * dt;
            speed = next;
            braking.update(dt, HandlingTestArea.DRAG_X, z, speed,
                    0f, 0f, 1f);
        }
        float expected = (100f / 3.6f) * (100f / 3.6f) / 12f;
        near(braking.telemetry().brake100to0Meters, expected,
                1.5f, "100–0 stopping distance uses threshold crossings");
        near(braking.telemetry().brake100to0Seconds,
                (100f / 3.6f) / 6f, .15f,
                "100–0 stop time is recorded");

        HandlingTestArea.Session released = new HandlingTestArea.Session(
                HandlingTestArea.DRAG);
        z = 2400f;
        speed = 30f;
        released.update(dt, HandlingTestArea.DRAG_X, z, speed, 0f, 0f, 1f);
        for (int step = 0; step < 300 && speed > 0f; step++) {
            float next = Math.max(0f, speed - 6f * dt);
            z += (speed + next) * .5f * dt;
            speed = next;
            released.update(dt, HandlingTestArea.DRAG_X, z, speed,
                    0f, 0f, speed < 20f ? 0f : 1f);
        }
        check(released.telemetry().brake100to0Meters < 0f,
                "releasing brake before stop does not produce a benchmark");
    }

    private static void near(float actual, float expected, float tolerance,
                             String message) {
        check(Math.abs(actual - expected) <= tolerance,
                message + ": " + actual + " versus " + expected);
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
