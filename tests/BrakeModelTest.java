package com.impactvalley.mobile;

/** Integration checks for repeated stops, fade, and upgrade thermal capacity. */
public final class BrakeModelTest {
    private static int assertions;

    public static void main(String[] args) {
        BrakeModel.State stock = new BrakeModel.State();
        BrakeModel.State track = new BrakeModel.State();
        near(stock.rotorC[0], BrakeModel.AMBIENT_C, .001f, "cold rotor");
        near(stock.padC[0], BrakeModel.AMBIENT_C, .001f, "cold pad");
        near(BrakeModel.stepWheel(stock, 0, 1f / 120f,
                1700f, 0f, 30f, 0f, 0),
                1700f, .01f, "cold brake torque");

        for (int i = 0; i < 2400; i++) {
            for (int wheel = 0; wheel < 4; wheel++) {
                float stockTorque = BrakeModel.stepWheel(stock, wheel, 1f / 120f,
                        wheel < 2 ? 1700f : 1350f, 0f, 30f, 0f, 0);
                float trackTorque = BrakeModel.stepWheel(track, wheel, 1f / 120f,
                        wheel < 2 ? 1700f : 1350f, 0f, 30f, 0f, 5);
                BrakeModel.finishWheel(stock, wheel, 1f / 120f,
                        stockTorque, 82f, 82f, 0);
                BrakeModel.finishWheel(track, wheel, 1f / 120f,
                        trackTorque, 82f, 82f, 5);
            }
            BrakeModel.finishStep(stock, 1f / 120f, 30f, 0f, 0);
            BrakeModel.finishStep(track, 1f / 120f, 30f, 0f, 5);
        }
        check(stock.rotorC[0] > 250f, "repeated stops heat rotor");
        check(stock.padC[0] > 100f, "repeated stops heat pad");
        check(stock.effectiveTorque[0] < 1700f,
                "stock brake fades when sustained");
        check(track.effectiveTorque[0] > stock.effectiveTorque[0],
                "upgraded brake retains more torque");
        check(track.rotorC[0] < stock.rotorC[0],
                "larger upgraded rotor absorbs heat");
        check(stock.padWear[0] > 0f, "heavy braking wears pad");
        check(track.padWear[0] < stock.padWear[0],
                "upgrade pad wears more slowly");
        check(Float.isFinite(stock.fluidC), "fluid finite");
        float hot = stock.rotorC[0];

        for (int i = 0; i < 120 * 35; i++) {
            BrakeModel.stepWheel(stock, 0, 1f / 120f,
                    0f, 0f, 29f, 1f, 0);
            BrakeModel.finishWheel(stock, 0, 1f / 120f,
                    0f, 75f, 75f, 0);
            BrakeModel.finishStep(stock, 1f / 120f, 29f, 1f, 0);
        }
        check(stock.rotorC[0] < hot, "wet cruise cools rotor");
        check(stock.rotorC[0] >= BrakeModel.AMBIENT_C,
                "rotor cannot cool below ambient");

        BrakeModel.State boiled = new BrakeModel.State();
        boiled.fluidC = 240f;
        float hydraulic = BrakeModel.stepWheel(boiled, 2, 1f / 120f,
                1300f, 0f, 12f, 0f, 0);
        float parking = BrakeModel.stepWheel(boiled, 3, 1f / 120f,
                0f, 1800f, 12f, 0f, 0);
        check(hydraulic < 1000f, "boiled fluid weakens pedal");
        check(parking > hydraulic, "mechanical parking brake still operates");
        check(BrakeModel.fluidFactor(240f, 5)
                > BrakeModel.fluidFactor(240f, 0),
                "upgrade raises fluid boiling margin");

        absBrakingHeatFollowsAppliedTorque();

        BrakeModel.State reset = new BrakeModel.State();
        reset.rotorC[1] = 800f;
        reset.padWear[1] = .7f;
        reset.fluidC = 230f;
        reset.reset();
        near(reset.rotorC[1], BrakeModel.AMBIENT_C, .001f,
                "repair restores rotor temperature");
        near(reset.padWear[1], 0f, .001f, "repair replaces pads");
        near(reset.fluidC, BrakeModel.AMBIENT_C, .001f,
                "repair replaces fluid");
        System.out.println("Brake model tests passed (" + assertions + " assertions)");
    }

    private static void absBrakingHeatFollowsAppliedTorque() {
        BrakeModel.State fullPressure = new BrakeModel.State();
        BrakeModel.State absReleased = new BrakeModel.State();
        float dt = 1f / 120f;
        for (int tick = 0; tick < 600; tick++) {
            float requestedFull = BrakeModel.stepWheel(fullPressure, 0, dt,
                    1700f, 0f, 29f, 0f, 0);
            float requestedAbs = BrakeModel.stepWheel(absReleased, 0, dt,
                    1700f, 0f, 29f, 0f, 0);
            BrakeModel.finishWheel(fullPressure, 0, dt,
                    requestedFull, 80f, 80f, 0);
            BrakeModel.finishWheel(absReleased, 0, dt,
                    requestedAbs * .24f, 80f, 80f, 0);
        }
        check(fullPressure.rotorC[0] > absReleased.rotorC[0] + 90f,
                "ABS release should heat the rotor only by applied friction work");
        check(fullPressure.padWear[0] > absReleased.padWear[0] * 3f,
                "ABS release should reduce pad wear with applied torque");
        near(fullPressure.effectiveTorque[0], absReleased.effectiveTorque[0],
                2f, "the tire solver receives nearly the same requested brake torque");

        BrakeModel.State lockedInOneSlice = new BrakeModel.State();
        BrakeModel.State spinningForOneSlice = new BrakeModel.State();
        BrakeModel.finishWheel(lockedInOneSlice, 0, dt,
                1700f, 80f, 0f, 0);
        BrakeModel.finishWheel(spinningForOneSlice, 0, dt,
                1700f, 80f, 80f, 0);
        check(lockedInOneSlice.rotorC[0] < spinningForOneSlice.rotorC[0] - .1f,
                "a wheel that locks during the slice should generate less rotor heat");
    }

    private static void near(float actual, float expected, float tolerance,
                             String message) {
        check(Math.abs(actual - expected) <= tolerance,
                message + ": " + actual + " vs " + expected);
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
