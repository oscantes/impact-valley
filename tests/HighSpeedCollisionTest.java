package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** Regression checks for fast contacts with the authored crash obstacles. */
public final class HighSpeedCollisionTest {
    /** Matches MainActivity's 60 Hz update; Simulation subdivides each call. */
    private static final float STEP = 1f / 60f;
    private static final Field VX = field("vx");
    private static final Field VZ = field("vz");

    public static void main(String[] args) throws Exception {
        run("concrete wall", Simulation.Obstacle.CONCRETE,
                -34f, -60f, 0f, 0f, -88.89f, -34f, -72f, 55f);
        run("side barrier", Simulation.Obstacle.BARRIER,
                9f, -31f, (float) (Math.PI / 2), 88.89f, 0f, 20f, -31f, 55f);
        run("thin rail", Simulation.Obstacle.RAIL,
                0f, 11f, (float) (Math.PI / 2), 88.89f, 0f, 8.8f, 11f, 55f);
        run("thin rail at 250 km/h", Simulation.Obstacle.RAIL,
                0f, 11f, (float) (Math.PI / 2), 69.44f, 0f, 8.8f, 11f, 55f);
        run("concrete post", Simulation.Obstacle.BUILDING,
                200.2f, -84f, 0f, 0f, -88.89f, 200.2f, -95f, 55f);
        run("crate", Simulation.Obstacle.CRATE,
                -22f, -56f, 0f, 0f, -88.89f, -22f, -64f, 80f);
        run("tree", Simulation.Obstacle.TREE,
                -31f, -76f, 0f, 0f, -88.89f, -31f, -83f, 42f);
        repeatedRailStrikes();
        System.out.println("High speed collision checks passed");
    }

    private static void run(String name, int kind, float startX, float startZ,
                            float yaw, float velocityX, float velocityZ,
                            float obstacleX, float obstacleZ, float maxFinalSpeed)
            throws Exception {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        Simulation.Obstacle target = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            obstacle.active = false;
            if (obstacle.kind == kind && Math.abs(obstacle.x - obstacleX) < .01f
                    && Math.abs(obstacle.z - obstacleZ) < .01f) target = obstacle;
        }
        check(target != null, name + " obstacle was not found");
        target.active = true;

        Simulation.Car car = simulation.car;
        car.x = startX;
        car.z = startZ;
        car.y = Simulation.terrainHeight(startX, startZ) + 1.075f;
        car.yaw = yaw;
        VX.setFloat(car, velocityX);
        VZ.setFloat(car, velocityZ);

        boolean contacted = false;
        float initialDamage = bodyDamage(car);
        float peakSpeed = 0f;
        for (int i = 0; i < 90; i++) {
            simulation.step(STEP, null);
            float vx = VX.getFloat(car), vz = VZ.getFloat(car);
            float speed = (float) Math.hypot(vx, vz);
            peakSpeed = Math.max(peakSpeed, speed);
            check(Float.isFinite(car.x) && Float.isFinite(car.y) && Float.isFinite(car.z)
                            && Float.isFinite(vx) && Float.isFinite(vz)
                            && Float.isFinite(car.yaw) && Float.isFinite(car.pitch)
                            && Float.isFinite(car.roll), name + " became nonfinite at step " + i);
            if (kind != Simulation.Obstacle.CRATE && kind != Simulation.Obstacle.BARREL) {
                float signedSide = velocityX != 0f
                        ? Math.signum(startX - target.x) * (car.x - target.x)
                        : Math.signum(startZ - target.z) * (car.z - target.z);
                check(signedSide > 0f, name + " crossed its solid obstacle at step " + i);
            }
            contacted |= bodyDamage(car) > initialDamage + .01f;
        }
        float finalSpeed = (float) Math.hypot(VX.getFloat(car), VZ.getFloat(car));
        System.out.printf("%s: contact=%s final=(%.2f, %.2f) speed=%.2f m/s "
                        + "peak=%.2f damage=%.2f events=%d%n",
                name, contacted, car.x, car.z, finalSpeed,
                peakSpeed, bodyDamage(car), car.damageEvents.size());
        check(contacted, name + " failed to register an impact");
        check(finalSpeed < maxFinalSpeed, name + " retained implausibly high speed");
        check(peakSpeed < 120f, name + " gained unstable speed");
    }

    private static void repeatedRailStrikes() throws Exception {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        Simulation.Obstacle rail = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            obstacle.active = false;
            if (obstacle.kind == Simulation.Obstacle.RAIL
                    && Math.abs(obstacle.x - 8.8f) < .01f
                    && Math.abs(obstacle.z - 11f) < .01f) rail = obstacle;
        }
        check(rail != null, "repeated strike rail was not found");
        rail.active = true;
        Simulation.Car car = simulation.car;
        float maxNodeDisplacement = 0f;
        for (int strike = 0; strike < 12; strike++) {
            car.x = 0f;
            car.z = 11f;
            car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
            car.yaw = (float) (Math.PI / 2);
            VX.setFloat(car, 69.44f);
            VZ.setFloat(car, 0f);
            for (int frame = 0; frame < 48; frame++) {
                simulation.step(1f / 60f, null);
                float vx = VX.getFloat(car), vz = VZ.getFloat(car);
                check(Float.isFinite(car.x) && Float.isFinite(car.y)
                                && Float.isFinite(car.z) && Float.isFinite(vx)
                                && Float.isFinite(vz) && Float.isFinite(car.yaw)
                                && Float.isFinite(car.pitch) && Float.isFinite(car.roll),
                        "repeated rail strike became nonfinite: " + strike + ", " + frame);
                check(car.x < rail.x, "rail was tunneled through on strike " + strike);
                check(Math.hypot(vx, vz) < 120f,
                        "repeated rail strike gained unstable speed: " + strike);
                for (Simulation.StructuralNode node : car.structuralNodes) {
                    check(Float.isFinite(node.x) && Float.isFinite(node.y)
                                    && Float.isFinite(node.z),
                            "structural node became nonfinite on strike " + strike);
                    float distance = (float) Math.sqrt(
                            (node.x - node.restX) * (node.x - node.restX)
                                    + (node.y - node.restY) * (node.y - node.restY)
                                    + (node.z - node.restZ) * (node.z - node.restZ));
                    maxNodeDisplacement = Math.max(maxNodeDisplacement, distance);
                }
            }
        }
        System.out.printf("12 repeated 250 km/h rail strikes: max node shift=%.2f m "
                        + "damage=%.2f events=%d%n",
                maxNodeDisplacement, bodyDamage(car), car.damageEvents.size());
        check(maxNodeDisplacement < 8f,
                "structural cage diverged after repeated impacts");
        check(car.damageEvents.size() >= 10,
                "repeated contacts did not record damage");
    }

    private static float bodyDamage(Simulation.Car car) {
        return car.frontBumperDamage + car.rearBumperDamage + car.hoodDamage
                + car.trunkDamage + car.leftDoorDamage + car.rightDoorDamage
                + car.roofDamage;
    }

    private static Field field(String name) {
        try {
            Field result = Simulation.Car.class.getDeclaredField(name);
            result.setAccessible(true);
            return result;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
