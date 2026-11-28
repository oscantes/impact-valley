package com.impactvalley.mobile;

import java.lang.reflect.Method;

/** A damaged bumper becomes bounded physical debris and appears in replay. */
public final class DetachedBumperTest {
    private static final float STEP = 1f / 120f;
    private static final Method ADD_DAMAGE;

    static {
        try {
            ADD_DAMAGE = Simulation.class.getDeclaredMethod("addDamage",
                    float.class, float.class, float.class, float.class,
                    float.class, float.class, float.class, float.class);
            ADD_DAMAGE.setAccessible(true);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    public static void main(String[] args) throws Exception {
        thresholdAndIndependentEnds();
        debrisFallsAndRepairReattaches();
        replayCapturesDetachmentAndMotion();
        System.out.println("Detached bumper tests passed");
    }

    private static void thresholdAndIndependentEnds() throws Exception {
        Simulation simulation = new Simulation();
        simulation.car.x = 10f;
        simulation.car.z = 20f;
        simulation.car.yaw = (float) Math.PI * .5f;
        impact(simulation, -.3f, -1.9f, .30f, 18f);
        check(!simulation.car.detachedParts[0].active,
                "moderate front damage should leave bumper attached");
        impact(simulation, -.3f, -1.9f, .23f, 18f);
        Simulation.DetachedPart front = simulation.car.detachedParts[0];
        check(front.active && !simulation.car.detachedParts[1].active,
                "front detaches only after accumulated front damage crosses the limit");
        near(front.x, 12.5f, .06f, "front starts at the world nose");
        near(front.z, 20f, .06f, "front respects vehicle yaw");
        float firstX = front.x;
        impact(simulation, .5f, -1.8f, .25f, 22f);
        near(front.x, firstX, .0001f, "later hits cannot respawn the same part");
        impact(simulation, .2f, 1.9f, .34f, 16f);
        check(!simulation.car.detachedParts[1].active,
                "rear bumper stays on until its own damage threshold");
        impact(simulation, .2f, 1.9f, .26f, 16f);
        check(simulation.car.detachedParts[1].active,
                "rear bumper detaches independently after cumulative damage");
        near(simulation.car.detachedParts[1].x, 7.5f, .15f,
                "rear starts at the world tail");
    }

    private static void debrisFallsAndRepairReattaches() throws Exception {
        Simulation simulation = new Simulation();
        simulation.car.z = 500f;
        simulation.car.y = Simulation.terrainHeight(0f, 500f) + 1.075f;
        impact(simulation, .65f, -1.8f, .55f, 20f);
        Simulation.DetachedPart part = simulation.car.detachedParts[0];
        check(part.active, "large impact should detach at once");
        float launchY = part.y;
        float launchZ = part.z;
        for (int i = 0; i < 600; i++) simulation.step(STEP, null);
        check(part.z < launchZ - 2f, "debris retains forward crash momentum");
        check(Float.isFinite(part.x) && Float.isFinite(part.y)
                        && Float.isFinite(part.z) && Float.isFinite(part.roll),
                "debris remains finite after repeated ground contacts");
        check(part.y < launchY + 1f,
                "gravity brings bumper close to its starting height");
        check(part.y >= RoadNetwork.drivingSurfaceHeight(part.x, part.z, part.y) + .099f,
                "bumper does not sink through the road");
        simulation.repair();
        check(!part.active && simulation.car.frontBumperDamage == 0f,
                "repair removes debris and restores the attached bumper");
        impact(simulation, 0f, -1.8f, .55f, 20f);
        check(part.active, "repaired bumper can detach again");
        simulation.reset();
        check(!part.active && simulation.car.rearBumperDamage == 0f,
                "full reset clears all detached pieces");
    }

    private static void replayCapturesDetachmentAndMotion() throws Exception {
        Simulation simulation = new Simulation();
        simulation.car.z = 500f;
        simulation.car.y = Simulation.terrainHeight(0f, 500f) + 1.075f;
        ReplayBuffer replay = new ReplayBuffer(simulation, 3, 2);
        ReplayBuffer.Frame frame = replay.newFrame();
        replay.record(simulation, 0f);
        impact(simulation, 0f, -1.9f, .55f, 18f);
        replay.record(simulation, .5f);
        Simulation.DetachedPart live = simulation.car.detachedParts[0];
        float firstZ = live.z;
        for (int i = 0; i < 60; i++) simulation.step(STEP, null);
        replay.record(simulation, .5f);
        float laterZ = live.z;
        check(replay.beginPlayback(), "recorded crash should be replayable");
        replay.seek(.25f);
        replay.sample(frame);
        check(!frame.detachedPartActive[0],
                "debris appears only after the captured crash frame");
        replay.seek(.5f);
        replay.sample(frame);
        check(frame.detachedPartActive[0] && !frame.detachedPartActive[1],
                "front and rear debris visibility is recorded separately");
        near(frame.detachedPartPose[2], firstZ, .001f,
                "first crashed frame retains its debris position");
        replay.seek(.75f);
        replay.sample(frame);
        near(frame.detachedPartPose[2], (firstZ + laterZ) * .5f, .005f,
                "moving debris interpolates between captured frames");
        float liveZ = live.z;
        frame.detachedPartPose[2] = -999f;
        replay.sample(frame);
        near(live.z, liveZ, .0001f,
                "sampling never changes the live detached part");
        replay.endPlayback();
    }

    private static void impact(Simulation simulation, float x, float z,
                               float depth, float speed) throws Exception {
        ADD_DAMAGE.invoke(simulation, x, .08f, z, 0f, 0f,
                z < 0f ? 1f : -1f, depth, speed);
    }

    private static void near(float actual, float expected, float tolerance, String message) {
        check(Math.abs(actual - expected) <= tolerance,
                message + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
