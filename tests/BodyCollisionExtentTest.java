package com.impactvalley.mobile;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Compares the first rigid-wall response with each rendered rear shell edge. */
public final class BodyCollisionExtentTest {
    private static final Field VZ = velocityZ();
    private static final Field VX = velocityX();
    private static final Method COLLIDE_TRAFFIC = collideTraffic();
    private static final float WALL_NEAR_FACE_Z = -72.65f;
    private static final float WALL_FAR_FACE_Z = -71.35f;
    // Outer painted shell edges in the three renderer body meshes.
    private static final float[] FRONT_SHELL_Z = {2.43f, 2.48f, 2.46f};
    private static final float[] REAR_SHELL_Z = {2.42f, 2.58f, 2.44f};

    public static void main(String[] args) throws Exception {
        float largestRearPenetration = checkWallContact(true);
        float largestFrontPenetration = checkWallContact(false);
        float turnedRearPenetration = checkTurnedRearContact();
        float largestTrafficOverlap = checkTrafficRearContact();
        check(largestRearPenetration < .08f,
                "rear shell enters the rigid wall before collision response: "
                        + largestRearPenetration + " m");
        check(largestFrontPenetration < .08f,
                "front shell enters the rigid wall before collision response: "
                        + largestFrontPenetration + " m");
        check(turnedRearPenetration < .08f,
                "turned pickup rear enters barrier before collision response: "
                        + turnedRearPenetration + " m");
        check(largestTrafficOverlap < .025f,
                "player rear shell overlaps traffic after response: "
                        + largestTrafficOverlap + " m");
        System.out.printf("Body collision extent passed: maximum wall overlap rear=%.3f "
                        + "front=%.3f m%n", largestRearPenetration, largestFrontPenetration);
    }

    private static float checkWallContact(boolean rear) throws Exception {
        float largestPenetration = 0f;
        for (int vehicle = 0; vehicle < 3; vehicle++) {
            Simulation sim = new Simulation();
            sim.selectVehicle(vehicle);
            for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
            for (Simulation.Obstacle obstacle : Simulation.OBSTACLES)
                obstacle.active = obstacle.kind == Simulation.Obstacle.CONCRETE
                        && Math.abs(obstacle.x + 34f) < .01f
                        && Math.abs(obstacle.z + 72f) < .01f;
            Simulation.Car car = sim.car;
            car.x = -34f;
            car.z = rear ? -78f : -66f;
            car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
            car.yaw = 0f;
            VZ.setFloat(car, rear ? 8f : -8f);
            boolean contacted = false;
            for (int step = 0; step < 600; step++) {
                float before = VZ.getFloat(car);
                sim.step(1f / 240f, null);
                if (rear ? VZ.getFloat(car) < before - .5f
                        : VZ.getFloat(car) > before + .5f) {
                    contacted = true;
                    break;
                }
            }
            check(contacted, (rear ? "rear" : "front")
                    + " wall response missing for vehicle " + vehicle);
            float penetration = rear
                    ? car.z + REAR_SHELL_Z[vehicle] - WALL_NEAR_FACE_Z
                    : WALL_FAR_FACE_Z - (car.z - FRONT_SHELL_Z[vehicle]);
            largestPenetration = Math.max(largestPenetration, penetration);
            System.out.printf("vehicle=%d %s contact centerZ=%.3f shell=%.2f "
                            + "visible penetration=%.3f m pitch=%.3f%n",
                    vehicle, rear ? "rear" : "front", car.z,
                    rear ? REAR_SHELL_Z[vehicle] : FRONT_SHELL_Z[vehicle],
                    penetration, car.pitch);
        }
        return largestPenetration;
    }

    private static float checkTrafficRearContact() throws Exception {
        float largestOverlap = 0f;
        for (int vehicle = 0; vehicle < 3; vehicle++) {
            Simulation sim = new Simulation();
            sim.selectVehicle(vehicle);
            Simulation.Car car = sim.car;
            Simulation.TrafficCar traffic = sim.trafficCars[0];
            traffic.x = car.x = -34f;
            traffic.z = -72f;
            traffic.yaw = car.yaw = 0f;
            traffic.y = car.y = Simulation.terrainHeight(-34f, -72f) + 1.075f;
            // The rear shell is already 15 cm into the traffic car's front.
            car.z = traffic.z - 2.12f - REAR_SHELL_Z[vehicle] + .15f;
            VZ.setFloat(car, 8f);
            COLLIDE_TRAFFIC.invoke(sim, traffic);
            float overlap = car.z + REAR_SHELL_Z[vehicle] - (traffic.z - 2.12f);
            largestOverlap = Math.max(largestOverlap, overlap);
            System.out.printf("vehicle=%d traffic rear overlap after contact=%.3f m%n",
                    vehicle, overlap);
        }
        return largestOverlap;
    }

    private static float checkTurnedRearContact() throws Exception {
        Simulation sim = new Simulation();
        sim.selectVehicle(1);
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES)
            obstacle.active = obstacle.kind == Simulation.Obstacle.BARRIER
                    && Math.abs(obstacle.x + 15f) < .01f
                    && Math.abs(obstacle.z + 62f) < .01f;
        Simulation.Car car = sim.car;
        car.x = -9f;
        car.z = -62f;
        car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
        car.yaw = (float) (Math.PI * .5);
        VX.setFloat(car, -8f);
        boolean contacted = false;
        for (int step = 0; step < 600; step++) {
            float before = VX.getFloat(car);
            sim.step(1f / 240f, null);
            if (VX.getFloat(car) > before + .5f) {
                contacted = true;
                break;
            }
        }
        check(contacted, "pickup rear contact missing at 90-degree yaw");
        // Local rear +Z points to world -X when yaw is 90 degrees.
        float penetration = -14.5f - (car.x - REAR_SHELL_Z[1]);
        System.out.printf("pickup rear at 90 degrees: centerX=%.3f "
                + "visible penetration=%.3f m%n", car.x, penetration);
        return penetration;
    }

    private static Field velocityZ() {
        try {
            Field field = Simulation.Car.class.getDeclaredField("vz");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static Field velocityX() {
        try {
            Field field = Simulation.Car.class.getDeclaredField("vx");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static Method collideTraffic() {
        try {
            Method method = Simulation.class.getDeclaredMethod("collideTraffic",
                    Simulation.TrafficCar.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
