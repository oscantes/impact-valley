package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** Exercises contact detection, impulse transfer, and damage in a real wall collision. */
public final class CrashScenarioTest {
    private static final float STEP = 1f / 120f;
    private static final float WALL_X = -34f;
    private static final float START_Z = -60f;
    private static final Field VELOCITY_Z;

    static {
        try {
            VELOCITY_Z = Simulation.Car.class.getDeclaredField("vz");
            VELOCITY_Z.setAccessible(true);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    public static void main(String[] args) throws Exception {
        CrashResult gentle = crash(6f, 0f);
        CrashResult moderate = crash(17f, 0f);
        CrashResult severe = crash(38f, 0f);
        check(gentle.impacted && moderate.impacted && severe.impacted,
                "the collision solver must detect the wall at every tested speed");
        check(moderate.frontDamage > gentle.frontDamage + .12f,
                "a moderate collision should bend the front more than a parking-speed contact");
        check(severe.frontDamage > moderate.frontDamage + .10f,
                "a severe collision should crush the front more than a moderate collision");
        check(severe.engineLoss > moderate.engineLoss + .10f,
                "crash severity must affect mechanical damage as well as appearance");
        check(severe.structuralLoss > gentle.structuralLoss + .08f,
                "a fast wall strike must weaken the structural cage more");

        CrashResult side = crash(20f, (float) (Math.PI * .5));
        check(side.impacted && side.doorDamage > .25f,
                "a side-on wall collision should deform a door");
        check(side.engineLoss < moderate.engineLoss * .6f,
                "a central side impact should harm the engine less than a frontal strike");

        CrashResult rear = crash(20f, (float) Math.PI);
        check(rear.impacted && rear.rearDamage > .25f,
                "a rear-first wall collision should deform the rear body");
        check(rear.engineLoss < moderate.engineLoss * .6f,
                "a rear impact should leave the front engine comparatively intact");
        System.out.println("Real wall crash scenario tests passed");
    }

    private static CrashResult crash(float metresPerSecond, float yaw) throws Exception {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        Simulation.Car car = simulation.car;
        car.x = WALL_X;
        car.z = START_Z;
        car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
        car.yaw = yaw;
        VELOCITY_Z.setFloat(car, -metresPerSecond);

        boolean impacted = false;
        for (int i = 0; i < 240; i++) {
            simulation.step(STEP, null);
            impacted |= car.frontBumperDamage + car.rearBumperDamage
                    + car.leftDoorDamage + car.rightDoorDamage > .01f;
            if (impacted && i > 25) break;
        }
        CrashResult result = new CrashResult();
        result.impacted = impacted;
        result.frontDamage = car.frontBumperDamage + car.hoodDamage;
        result.rearDamage = car.rearBumperDamage + car.trunkDamage;
        result.doorDamage = car.leftDoorDamage + car.rightDoorDamage;
        result.engineLoss = 1f - car.engineHealth;
        result.structuralLoss = 1f - car.structuralHealth;
        return result;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class CrashResult {
        boolean impacted;
        float frontDamage, rearDamage, doorDamage, engineLoss, structuralLoss;
    }
}
