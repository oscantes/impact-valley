package com.impactvalley.mobile;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Wheel loss requires a severe mount hit and changes driving and replay. */
public final class DetachedWheelTest {
    private static final float STEP = 1f / 120f;
    private static final Method ADD_DAMAGE;
    private static final Field BODY_VZ;

    static {
        try {
            ADD_DAMAGE = Simulation.class.getDeclaredMethod("addDamage",
                    float.class, float.class, float.class, float.class,
                    float.class, float.class, float.class, float.class);
            ADD_DAMAGE.setAccessible(true);
            BODY_VZ = Simulation.Car.class.getDeclaredField("vz");
            BODY_VZ.setAccessible(true);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    public static void main(String[] args) throws Exception {
        localizedThreshold();
        roadContactAndRepair();
        replayKeepsMissingWheelAndDebris();
        System.out.println("Detached wheel tests passed");
    }

    private static void localizedThreshold() throws Exception {
        Simulation simulation = new Simulation();
        simulation.car.x = 0f;
        simulation.car.z = 500f;
        simulation.car.y = Simulation.terrainHeight(0f, 500f) + 1.075f;
        impact(simulation, .88f, -1.48f, .58f, 8f);
        impact(simulation, .88f, -1.48f, .58f, 8f);
        check(simulation.car.wheelDamage[1] >= .92f,
                "repeated slow hits can bend a mount severely");
        check(!simulation.car.detachedParts[3].active,
                "a slow collision alone cannot tear off the wheel");
        impact(simulation, .88f, -1.48f, .23f, 15f);
        check(simulation.car.detachedParts[3].active,
                "a severe localized strike tears the weakened front right mount");
        for (int i = 0; i < 4; i++) {
            if (i != 1) check(!simulation.car.detachedParts[i + 2].active,
                    "unstruck wheels remain attached");
        }
        near(simulation.car.detachedParts[3].x, .88f, .15f,
                "detached wheel launches from the correct side");
        near(simulation.car.detachedParts[3].z, 498.52f, .15f,
                "detached wheel launches at the correct axle");

        Simulation rear = new Simulation();
        rear.car.z = 500f;
        rear.car.y = Simulation.terrainHeight(0f, 500f) + 1.075f;
        impact(rear, -.88f, 1.45f, 1f, 20f);
        check(rear.car.detachedParts[4].active,
                "a strong rear left impact releases only its wheel");
        check(!rear.car.detachedParts[2].active && !rear.car.detachedParts[3].active
                        && !rear.car.detachedParts[5].active,
                "wheel release must stay local to the struck corner");
    }

    private static void roadContactAndRepair() throws Exception {
        Simulation damaged = new Simulation();
        Simulation intact = new Simulation();
        for (Simulation simulation : new Simulation[]{damaged, intact}) {
            simulation.car.z = 900f;
            simulation.car.y = Simulation.terrainHeight(0f, 900f) + 1.075f;
            BODY_VZ.setFloat(simulation.car, -22f);
        }
        impact(damaged, -.88f, -1.48f, 1f, 20f);
        check(damaged.car.detachedParts[2].active,
                "test impact should remove the front left wheel");
        float launchX = damaged.car.detachedParts[2].x;
        for (int i = 0; i < 120; i++) {
            damaged.step(STEP, null);
            intact.step(STEP, null);
        }
        check(damaged.car.wheelLoad[0] == 0f,
                "missing wheel cannot provide suspension support");
        check(damaged.car.detachedParts[2].x < launchX - 1f,
                "loose wheel departs outward under impact momentum");
        check(Float.isFinite(damaged.car.x) && Float.isFinite(damaged.car.y)
                        && Float.isFinite(damaged.car.speedKmh),
                "vehicle remains numerically stable on three wheels");
        check(Math.abs(damaged.car.speedKmh) + 2f < Math.abs(intact.car.speedKmh)
                        && Math.abs(damaged.car.roll) > .015f,
                "lost support must lean the chassis and scrape away speed: "
                        + damaged.car.speedKmh + " versus " + intact.car.speedKmh
                        + ", roll=" + damaged.car.roll);
        Simulation.DetachedPart wheel = damaged.car.detachedParts[2];
        check(wheel.y >= RoadNetwork.drivingSurfaceHeight(wheel.x, wheel.z, wheel.y) + .409f,
                "wheel debris rests above ground at its physical radius");
        damaged.repair();
        check(!wheel.active && damaged.car.wheelDamage[0] == 0f,
                "repair reattaches the wheel and clears permanent mount damage");
        damaged.step(STEP, null);
        check(damaged.car.wheelLoad[0] > 0f,
                "repaired wheel can carry load again");
        impact(damaged, -.88f, -1.48f, 1f, 20f);
        check(wheel.active, "a repaired wheel can detach in a later crash");
        damaged.reset();
        check(!wheel.active, "full reset removes wheel debris");
    }

    private static void replayKeepsMissingWheelAndDebris() throws Exception {
        Simulation simulation = new Simulation();
        simulation.car.z = 500f;
        simulation.car.y = Simulation.terrainHeight(0f, 500f) + 1.075f;
        ReplayBuffer tape = new ReplayBuffer(simulation, 3, 2);
        ReplayBuffer.Frame frame = tape.newFrame();
        tape.record(simulation, 0f);
        impact(simulation, .88f, 1.45f, 1f, 18f);
        tape.record(simulation, .5f);
        float firstX = simulation.car.detachedParts[5].x;
        for (int i = 0; i < 60; i++) simulation.step(STEP, null);
        tape.record(simulation, .5f);
        float laterX = simulation.car.detachedParts[5].x;
        tape.beginPlayback();
        tape.seek(.25f);
        tape.sample(frame);
        check(!frame.detachedPartActive[5],
                "wheel is still attached before the recorded crash");
        tape.seek(.5f);
        tape.sample(frame);
        check(frame.detachedPartActive[5] && !frame.detachedPartActive[4],
                "recording distinguishes the rear right wheel from the others");
        near(frame.detachedPartPose[5 * ReplayBuffer.DETACHED_PART_STRIDE],
                firstX, .001f, "crash frame retains wheel debris position");
        tape.seek(.75f);
        tape.sample(frame);
        near(frame.detachedPartPose[5 * ReplayBuffer.DETACHED_PART_STRIDE],
                (firstX + laterX) * .5f, .005f,
                "replay interpolates the airborne wheel motion");
        tape.endPlayback();
    }

    private static void impact(Simulation simulation, float x, float z,
                               float depth, float speed) throws Exception {
        ADD_DAMAGE.invoke(simulation, x, .06f, z, -Math.signum(x), 0f,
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
