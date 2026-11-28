package com.impactvalley.mobile;

/** Checks head look and display interpolation without Android or a GPU. */
public final class CameraPoseModelTest {
    public static void main(String[] args) {
        followsBothEndsOfThePhysicsInterval();
        advancesSmoothlyAcrossTwoDisplayFramesPerStep();
        crossesYawWrapWithoutSpinning();
        snapsOnResetAndSettlesWhenPaused();
        cockpitLookTurnsAroundTheDriverSeat();
        chaseOrbitKeepsTheCarAtItsCenter();
        System.out.println("Camera pose model tests passed");
    }

    private static void advancesSmoothlyAcrossTwoDisplayFramesPerStep() {
        CameraPoseModel model = new CameraPoseModel();
        CameraPoseModel.Pose drawn = new CameraPoseModel.Pose();
        model.capture(0f, 1f, 0f, 0f, 0f, 0f, 0L);
        model.capture(1f, 1f, 0f, 0f, 0f, 0f, 16_666_667L);
        model.sample(0f, drawn);
        float first = drawn.x;
        model.capture(1f, 1f, 0f, 0f, 0f, 0f, 25_000_000L);
        model.sample(.5f, drawn);
        float second = drawn.x;
        model.capture(2f, 1f, 0f, 0f, 0f, 0f, 33_333_334L);
        model.sample(0f, drawn);
        float third = drawn.x;
        check(first < second && second < third,
                "two display frames per physics step must move steadily forward");
        close(second, .5f, "120 Hz middle frame");
        close(third, 1f, "next physics step starts where the last one ended");
    }

    private static void followsBothEndsOfThePhysicsInterval() {
        CameraPoseModel model = new CameraPoseModel();
        CameraPoseModel.Pose drawn = new CameraPoseModel.Pose();
        model.capture(0f, 1f, 0f, 0f, 0f, 0f, 0L);
        model.capture(1f, 1.1f, -2f, .1f, .08f, -.06f, 16_666_667L);

        model.sample(0f, drawn);
        close(drawn.x, 0f, "start of tick uses previous position");
        close(drawn.z, 0f, "start of tick uses previous depth");
        model.sample(.5f, drawn);
        close(drawn.x, .5f, "half tick moves car halfway");
        close(drawn.z, -1f, "half tick moves car halfway forward");
        close(drawn.pitch, .04f, "body pitch shares the car pose");
        model.sample(1f, drawn);
        close(drawn.x, 1f, "end of tick reaches latest physics position");
        close(drawn.roll, -.06f, "body roll reaches latest physics value");
    }

    private static void crossesYawWrapWithoutSpinning() {
        CameraPoseModel model = new CameraPoseModel();
        CameraPoseModel.Pose drawn = new CameraPoseModel.Pose();
        model.capture(0f, 1f, 0f, 3.10f, 0f, 0f, 0L);
        model.capture(0f, 1f, 0f, -3.10f, 0f, 0f, 16_666_667L);
        model.sample(.5f, drawn);
        check(Math.abs(drawn.yaw) > 3f,
                "crossing +/-pi should follow the short path, not face backward");
    }

    private static void snapsOnResetAndSettlesWhenPaused() {
        CameraPoseModel model = new CameraPoseModel();
        CameraPoseModel.Pose drawn = new CameraPoseModel.Pose();
        model.capture(0f, 1f, 0f, 0f, 0f, 0f, 0L);
        model.capture(1f, 1f, 0f, 0f, 0f, 0f, 16_666_667L);
        model.capture(1f, 1f, 0f, 0f, 0f, 0f, 150_000_000L);
        model.sample(0f, drawn);
        close(drawn.x, 1f, "paused view must not jump to an old state");

        model.capture(40f, 1f, 0f, 0f, 0f, 0f, 166_666_667L);
        model.sample(0f, drawn);
        close(drawn.x, 40f, "reset teleport must appear immediately");
    }

    private static void cockpitLookTurnsAroundTheDriverSeat() {
        float[] target = new float[3];
        float eyeX = -.35f, eyeY = 1.43f, eyeZ = .06f;
        CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                0f, .24f, 12f, target);
        close(target[0], eyeX, "default head look stays centered");
        check(target[1] < eyeY - .35f && target[1] > eyeY - .5f,
                "default cockpit view should look gently down at the instruments");
        check(target[2] < eyeZ - 11.9f, "default head look faces the road");

        CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                .7f, .24f, 12f, target);
        check(target[0] > eyeX + 6f, "right drag rotates sightline right");
        close(distance(eyeX, eyeY, eyeZ, target), 12f,
                "head look must keep the eye fixed");
        CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                -.7f, .24f, 12f, target);
        check(target[0] < eyeX - 6f, "left drag rotates sightline left");
        CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                0f, .55f, 12f, target);
        check(target[1] > eyeY + 3f, "vertical drag tilts sightline");
    }

    private static void chaseOrbitKeepsTheCarAtItsCenter() {
        float[] offset = new float[3];
        float[] shifted = new float[3];
        CameraPoseModel.chaseOrbitOffset(.4f, 0f, .24f, offset);
        CameraPoseModel.chaseOrbitOffset(.4f, .7f, .24f, shifted);
        close((float) Math.hypot(offset[0], offset[2]), 6.2f,
                "default chase eye is centered around the car");
        close((float) Math.hypot(shifted[0], shifted[2]), 6.2f,
                "yaw orbit should preserve radius around the car");
        close(offset[1], shifted[1],
                "turning around the car should not move the eye vertically");
        check(Math.abs(offset[0] - shifted[0]) > 1f,
                "yaw drag should turn the eye around the vehicle");
        CameraPoseModel.chaseOrbitOffset(.4f, .7f, .7f, shifted);
        check(shifted[1] > offset[1] + .5f,
                "higher pitch should lift the chase camera");
    }

    private static float distance(float x, float y, float z, float[] target) {
        float dx = target[0] - x, dy = target[1] - y, dz = target[2] - z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void close(float value, float expected, String message) {
        check(Math.abs(value - expected) < .001f,
                message + ": expected " + expected + ", got " + value);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
