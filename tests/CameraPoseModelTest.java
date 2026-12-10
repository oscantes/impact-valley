package com.impactvalley.mobile;

/** Checks head look and display interpolation without Android or a GPU. */
public final class CameraPoseModelTest {
    public static void main(String[] args) {
        followsBothEndsOfThePhysicsInterval();
        advancesSmoothlyAcrossTwoDisplayFramesPerStep();
        crossesYawWrapWithoutSpinning();
        snapsOnResetAndSettlesWhenPaused();
        cockpitLookTurnsAroundTheDriverSeat();
        cockpitLookRotatesFull360Degrees();
        chaseOrbitKeepsTheCarAtItsCenter();
        followRigKeepsCarCenteredAtHighSpeed();
        freeRigDetachesAndFliesAlongViewBasis();
        actorInterpolationMatchesPlayerIntervalAndSnapsOnRecycle();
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

    private static void cockpitLookRotatesFull360Degrees() {
        float[] target = new float[3];
        float eyeX = -.35f, eyeY = 1.43f, eyeZ = .06f;
        float pi = (float) Math.PI;
        CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                pi * .5f, .24f, 12f, target);
        check(target[0] > eyeX + 11.9f, "90-degree cockpit yaw should face straight right");
        close(target[2], eyeZ, "90-degree cockpit yaw has zero forward component");

        CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                pi, .24f, 12f, target);
        close(target[0], eyeX, "180-degree cockpit yaw stays centered laterally");
        check(target[2] > eyeZ + 11.9f, "180-degree cockpit yaw should face straight backward");

        CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                -pi * .5f, .24f, 12f, target);
        check(target[0] < eyeX - 11.9f, "-90-degree cockpit yaw should face straight left");

        CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                2f * pi, .24f, 12f, target);
        close(target[0], eyeX, "360-degree cockpit yaw wraps back to center");
        check(target[2] < eyeZ - 11.9f, "360-degree cockpit yaw faces straight ahead again");
    }

    private static void followRigKeepsCarCenteredAtHighSpeed() {
        CameraPoseModel.FollowRig rig = new CameraPoseModel.FollowRig();
        float[] offset = new float[3];
        float[] cam = new float[3];
        float[] tgt = new float[3];
        float dt = 1f / 60f;
        float speedMetersPerSec = 55f; // ~198 km/h
        float carZ = 0f;
        float expectedHoriz = CameraSettings.DEFAULT_ORBIT_DISTANCE
                * (float) Math.cos(CameraSettings.DEFAULT_ORBIT_PITCH_DEG * Math.PI / 180.0);
        for (int i = 0; i < 120; i++) {
            carZ -= speedMetersPerSec * dt;
            CameraPoseModel.chaseOrbitOffset(0f, 0f, .24f, offset);
            rig.update(0f, 0f, carZ,
                    offset[0], offset[1], offset[2],
                    0f, 1.05f, 0f,
                    dt, cam, tgt);
            close(tgt[0], 0f, "follow target stays centered laterally at speed");
            close(tgt[2], carZ, "follow target must not lag behind car moving forward");
            close(cam[2] - carZ, expectedHoriz,
                    "follow camera must keep exact orbit trail distance at speed");
        }
        // Turning the car smoothly trails the orbit angle while preserving radius
        CameraPoseModel.chaseOrbitOffset(1.2f, 0f, .24f, offset);
        rig.update(0f, 0f, carZ,
                offset[0], offset[1], offset[2],
                0f, 1.05f, 0f,
                dt, cam, tgt);
        float radius = (float) Math.hypot(cam[0], cam[2] - carZ);
        close(radius, expectedHoriz, "turning must preserve orbit radius around car");
        check(cam[0] < -0.1f && cam[0] > offset[0],
                "turning should smoothly trail rather than snap instantly");
    }

    private static void freeRigDetachesAndFliesAlongViewBasis() {
        CameraPoseModel.FreeRig rig = new CameraPoseModel.FreeRig();
        float[] cam = new float[3];
        float[] tgt = new float[3];
        rig.attachFrom(2f, 4f, 10f, 2f, 4f, -2f);
        rig.writeCamera(cam, tgt);
        close(cam[0], 2f, "free cam attaches at exact current x");
        close(cam[1], 4f, "free cam attaches at exact current y");
        close(cam[2], 10f, "free cam attaches at exact current z");
        close(tgt[0], 2f, "free cam preserves straight-ahead look x");
        close(tgt[1], 4f, "free cam preserves straight-ahead look y");
        close(tgt[2], -2f, "free cam preserves straight-ahead look z");

        // Fly forward along -Z for 1 second
        for (int i = 0; i < 60; i++) {
            rig.step(1f, 0f, 0f, 20f, 1f / 60f, 0.3f);
        }
        check(rig.z < -5f, "free cam forward should fly toward -Z");
        close(rig.x, 2f, "pure forward flight keeps x steady");

        // Rotate right 90 degrees (+pi/2) and fly forward -> moves toward +X
        rig.rotate((float) (Math.PI * 0.5), 0f);
        float beforeX = rig.x;
        for (int i = 0; i < 60; i++) {
            rig.step(1f, 0f, 0f, 20f, 1f / 60f, 0.3f);
        }
        check(rig.x > beforeX + 12f, "flying forward after turning right should move +X");

        // Ground clamp keeps free cam above terrain floor
        for (int i = 0; i < 60; i++) {
            rig.step(0f, 0f, -1f, 30f, 1f / 60f, 1.5f);
        }
        check(rig.y >= 1.5f - 1e-4f, "free cam must not clip below minimum ground clearance");

        // Pitch clamps cleanly without flipping over the poles
        rig.rotate(0f, 5f);
        check(rig.pitch <= CameraPoseModel.FreeRig.MAX_PITCH + 1e-4f,
                "free cam pitch must clamp below vertical pole");
    }

    private static void actorInterpolationMatchesPlayerIntervalAndSnapsOnRecycle() {
        CameraPoseModel playerModel = new CameraPoseModel();
        CameraPoseModel.Pose playerDrawn = new CameraPoseModel.Pose();
        float[] npcDrawn = new float[5];

        // Side-by-side cars moving at identical speed (30 m/s -> 0.5m per 60 Hz step)
        playerModel.captureInterval(0f, 1.075f, 0f, 0f, 0f, 0f,
                0f, 1.075f, -0.5f, 0f, 0f, 0f, true);
        for (float t : new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}) {
            playerModel.sample(t, playerDrawn);
            CameraPoseModel.interpolateActorPose(
                    3.2f, 1.075f, 0f, 3.10f, 10f,
                    3.2f, 1.075f, -0.5f, -3.10f, 11.4f,
                    true, t, npcDrawn);
            close(npcDrawn[2] - playerDrawn.z, 0f,
                    "moving traffic car must have zero longitudinal jitter relative to player at t=" + t);
            check(Math.abs(npcDrawn[3]) > 3f,
                    "traffic yaw interpolation must follow short path across +/-pi");
        }
        close(npcDrawn[4], 11.4f, "wheelSpin reaches latest tick at t=1");

        // Highway recycle teleport (> 6m jump) must snap cleanly instead of streaking
        CameraPoseModel.interpolateActorPose(
                3f, 1.075f, -450f, 0f, 50f,
                3f, 1.075f, 380f, 0f, 51f,
                true, 0.5f, npcDrawn);
        close(npcDrawn[2], 380f, "recycled traffic car must snap immediately");
    }

    private static void chaseOrbitKeepsTheCarAtItsCenter() {
        float[] offset = new float[3];
        float[] shifted = new float[3];
        float expectedHoriz = CameraSettings.DEFAULT_ORBIT_DISTANCE
                * (float) Math.cos(CameraSettings.DEFAULT_ORBIT_PITCH_DEG * Math.PI / 180.0);
        CameraPoseModel.chaseOrbitOffset(.4f, 0f, .24f, offset);
        CameraPoseModel.chaseOrbitOffset(.4f, .7f, .24f, shifted);
        close((float) Math.hypot(offset[0], offset[2]), expectedHoriz,
                "default orbit eye is centered around the car");
        close((float) Math.hypot(shifted[0], shifted[2]), expectedHoriz,
                "yaw orbit should preserve radius around the car");
        close(offset[1], shifted[1],
                "turning around the car should not move the eye vertically");
        check(offset[1] < 2.0f && offset[1] > 1.3f,
                "default orbit height should stay low behind the car, not overhead");
        check(Math.abs(offset[0] - shifted[0]) > 1f,
                "yaw drag should turn the eye around the vehicle");
        CameraPoseModel.chaseOrbitOffset(.4f, .7f, .7f, shifted);
        check(shifted[1] > offset[1] + .5f,
                "higher pitch should lift the orbit camera");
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
