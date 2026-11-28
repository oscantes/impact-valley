package com.impactvalley.mobile;

/** Physics-level checks for vertical road reactions without Android classes. */
public final class SuspensionModelTest {
    private static final float DT = 1f / 120f;
    private static final float MASS = 1540f;

    public static void main(String[] args) {
        staticWeightIsSupported();
        compressionAndReboundUseDifferentDamping();
        roadStepActsThroughTheDamper();
        axleBarTransfersButConservesLoad();
        droopingWheelCannotCarryRoadLoad();
        progressiveBumpStopCatchesAHardLanding();
        impactDegradesOnlyTheHitCorner();
        upgradeChangesTheActualRoadReaction();
        longFixedStepSequenceRemainsBoundedAndRepeatable();
        System.out.println("Suspension model tests passed");
    }

    private static void staticWeightIsSupported() {
        SuspensionModel.State state = levelState();
        float staticLength = SuspensionModel.REST_LENGTH_M
                - MASS * 9.81f / (4f * 33000f);
        for (int wheel = 0; wheel < 4; wheel++) {
            state.strutLengthM[wheel] = staticLength;
        }
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        float total = 0f;
        for (int wheel = 0; wheel < 4; wheel++) {
            check(close(state.normalForceN[wheel], MASS * 9.81f / 4f, .02f),
                    "a stationary strut should carry a quarter of the sedan");
            check(state.compression[wheel] > .35f
                            && state.compression[wheel] < .5f,
                    "static suspension travel should leave room in both directions");
            total += state.normalForceN[wheel];
        }
        check(close(total, MASS * 9.81f, .05f),
                "four static wheels should balance vehicle weight");
    }

    private static void compressionAndReboundUseDifferentDamping() {
        SuspensionModel.State steady = levelState();
        SuspensionModel.State compressing = levelState();
        SuspensionModel.State extending = levelState();
        for (int wheel = 0; wheel < 4; wheel++) {
            steady.strutLengthM[wheel] = .43f;
            compressing.strutLengthM[wheel] = .43f;
            extending.strutLengthM[wheel] = .43f;
            compressing.mountVerticalSpeedMps[wheel] = -1.5f;
            extending.mountVerticalSpeedMps[wheel] = 1.5f;
        }
        SuspensionModel.step(steady, DT, MASS, 1f, 1f, 0);
        SuspensionModel.step(compressing, DT, MASS, 1f, 1f, 0);
        SuspensionModel.step(extending, DT, MASS, 1f, 1f, 0);
        check(compressing.normalForceN[0] > steady.normalForceN[0] + 2000f,
                "compression damper should catch a descending body");
        check(extending.normalForceN[0] < steady.normalForceN[0] - 2500f,
                "rebound damper should resist an ascending body");
        check(compressing.strutSpeedMps[0] < 0f
                        && extending.strutSpeedMps[0] > 0f,
                "travel speed sign must distinguish compression from extension");
    }

    private static void roadStepActsThroughTheDamper() {
        SuspensionModel.State curb = levelState();
        SuspensionModel.State level = levelState();
        SuspensionModel.step(curb, DT, MASS, 1f, 1f, 0);
        SuspensionModel.step(level, DT, MASS, 1f, 1f, 0);
        curb.strutLengthM[0] = level.strutLengthM[0] = .40f;
        curb.roadHeightM[0] = .08f;
        SuspensionModel.step(curb, DT, MASS, 1f, 1f, 0);
        SuspensionModel.step(level, DT, MASS, 1f, 1f, 0);
        check(curb.roadVerticalSpeedMps[0] > 9f,
                "a short curb should create an upward road velocity");
        check(curb.normalForceN[0] > level.normalForceN[0] + 5000f,
                "curb velocity should add a short damper reaction");
        check(close(curb.normalForceN[1], level.normalForceN[1], .01f),
                "a curb at one front tire should not change the other tire's road input");

        float forceAfterCurb = curb.normalForceN[0];
        SuspensionModel.step(curb, DT, MASS, 1f, 1f, 0);
        check(curb.normalForceN[0] < forceAfterCurb - 5000f,
                "the damper impulse should end when road height stops changing");
        curb.roadHeightM[0] = 3.5f;
        SuspensionModel.step(curb, DT, MASS, 1f, 1f, 0);
        check(curb.roadVerticalSpeedMps[0] == 0f,
                "a teleport across terrain layers must not fake a violent curb");
    }

    private static void axleBarTransfersButConservesLoad() {
        SuspensionModel.State state = levelState();
        state.strutLengthM[0] = .40f;
        state.strutLengthM[1] = .50f;
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        float unbarredLeft = 33000f * (.58f - .40f);
        float unbarredRight = 33000f * (.58f - .50f);
        check(close(state.normalForceN[0] - unbarredLeft, 880f, .05f),
                "front bar should push the more compressed left corner upward");
        check(close(unbarredRight - state.normalForceN[1], 880f, .05f),
                "front bar should take the same load off the opposite corner");
        check(close(state.normalForceN[0] + state.normalForceN[1],
                unbarredLeft + unbarredRight, .05f),
                "anti-roll force must conserve total supported axle load");
        check(close(state.normalForceN[2], state.normalForceN[3], .01f),
                "front roll should not create rear axle asymmetry by itself");
    }

    private static void droopingWheelCannotCarryRoadLoad() {
        SuspensionModel.State state = levelState();
        state.strutLengthM[0] = .75f;
        state.strutLengthM[1] = .48f;
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        check(state.normalForceN[0] == 0f,
                "a fully extended tire should have no road reaction");
        check(state.compression[0] == 0f,
                "full droop must be reflected in wheel animation");
        check(close(state.normalForceN[1], 33000f * (.58f - .48f), .01f),
                "anti-roll bar must not borrow force from an airborne tire");
    }

    private static void progressiveBumpStopCatchesAHardLanding() {
        SuspensionModel.State state = levelState();
        state.strutLengthM[0] = .19f;
        state.strutLengthM[1] = .19f;
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        float atStopStart = state.normalForceN[0];
        check(state.bumpStopForceN[0] == 0f,
                "bump rubber should not engage before the stop threshold");
        state.strutLengthM[0] = .11f;
        state.strutLengthM[1] = .11f;
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        check(state.bumpStopForceN[0] > 7000f,
                "the progressive stop should absorb deep compression");
        check(state.normalForceN[0] > atStopStart + 9000f,
                "hard landing should produce more support than spring travel alone");
        check(state.compression[0] == 1f,
                "wheel animation should stop at full compression");
        state.strutLengthM[0] = state.strutLengthM[1] = -.5f;
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        check(state.normalForceN[0] == 28000f,
                "contact load must be capped under a deeply intersecting surface");
    }

    private static void impactDegradesOnlyTheHitCorner() {
        SuspensionModel.State state = levelState();
        for (int wheel = 0; wheel < 4; wheel++) state.strutLengthM[wheel] = .44f;
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        float intact = state.normalForceN[0];
        SuspensionModel.applyImpact(state, 0, 1f);
        check(state.springHealth[0] < 1f && state.damperHealth[0] < .8f,
                "a major wheel impact should bend the spring and damage the damper");
        check(state.rideHeightLossM[0] > .04f,
                "a bent corner should lose ride height");
        check(state.springHealth[1] == 1f && state.rideHeightLossM[1] == 0f,
                "impact should affect only its own wheel");
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        check(state.normalForceN[0] < intact - 500f,
                "strut damage should lower support at unchanged ride height");
        state.repairWheel(0);
        SuspensionModel.step(state, DT, MASS, 1f, 1f, 0);
        check(close(state.normalForceN[0], intact, .01f),
                "garage repair should restore the damaged strut response");
    }

    private static void upgradeChangesTheActualRoadReaction() {
        SuspensionModel.State stock = levelState();
        SuspensionModel.State upgraded = levelState();
        for (int wheel = 0; wheel < 4; wheel++) {
            stock.strutLengthM[wheel] = .42f;
            upgraded.strutLengthM[wheel] = .42f;
            stock.mountVerticalSpeedMps[wheel] = -1f;
            upgraded.mountVerticalSpeedMps[wheel] = -1f;
        }
        SuspensionModel.step(stock, DT, MASS, 1f, 1f, 0);
        SuspensionModel.step(upgraded, DT, MASS, 1f, 1f, 5);
        check(upgraded.normalForceN[0] > stock.normalForceN[0] * 1.2f,
                "level-five suspension should provide a substantial stronger reaction");
    }

    private static void longFixedStepSequenceRemainsBoundedAndRepeatable() {
        SuspensionModel.State a = levelState();
        SuspensionModel.State b = levelState();
        for (int tick = 0; tick < 12000; tick++) {
            for (int wheel = 0; wheel < 4; wheel++) {
                float phase = tick * .037f + wheel * 1.7f;
                float road = .03f * (float) Math.sin(phase * .2f);
                float length = .44f + .11f * (float) Math.sin(phase);
                float speed = .11f * .037f * 120f * (float) Math.cos(phase);
                a.roadHeightM[wheel] = b.roadHeightM[wheel] = road;
                a.strutLengthM[wheel] = b.strutLengthM[wheel] = length;
                a.mountVerticalSpeedMps[wheel]
                        = b.mountVerticalSpeedMps[wheel] = speed;
            }
            SuspensionModel.step(a, DT, MASS, 1f, 1f, 2);
            SuspensionModel.step(b, DT, MASS, 1f, 1f, 2);
            for (int wheel = 0; wheel < 4; wheel++) {
                check(Float.isFinite(a.normalForceN[wheel])
                                && a.normalForceN[wheel] >= 0f
                                && a.normalForceN[wheel] <= 28000f,
                        "long rough-road drive should keep loads finite and bounded");
                check(Float.floatToIntBits(a.normalForceN[wheel])
                                == Float.floatToIntBits(b.normalForceN[wheel]),
                        "identical fixed-step inputs should be exactly repeatable");
            }
        }
    }

    private static SuspensionModel.State levelState() {
        SuspensionModel.State state = new SuspensionModel.State();
        for (int wheel = 0; wheel < 4; wheel++) state.strutLengthM[wheel] = .46f;
        return state;
    }

    private static boolean close(float actual, float expected, float tolerance) {
        return Math.abs(actual - expected) <= tolerance;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
