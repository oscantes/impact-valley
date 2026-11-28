package com.impactvalley.mobile;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** A rotating body corner must carry collision speed even at zero center speed. */
public final class RotationalImpactTest {
    private static final Field VX = field("vx");
    private static final Field VZ = field("vz");
    private static final Field YAW_RATE = field("yawRate");
    private static final Method COLLIDE_OBSTACLE;

    static {
        try {
            COLLIDE_OBSTACLE = Simulation.class.getDeclaredMethod("collideObstacle",
                    Simulation.Obstacle.class);
            COLLIDE_OBSTACLE.setAccessible(true);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    public static void main(String[] args) throws Exception {
        spinningCornerHitsRail();
        System.out.println("Rotational impact tests passed");
    }

    private static void spinningCornerHitsRail() throws Exception {
        Simulation simulation = new Simulation();
        Simulation.Car car = simulation.car;
        car.x = 7.4f;
        car.z = 11f;
        car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
        car.yaw = .22f;
        VX.setFloat(car, 0f);
        VZ.setFloat(car, 0f);
        YAW_RATE.setFloat(car, 3.4f);

        Simulation.Obstacle rail = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind == Simulation.Obstacle.RAIL
                    && Math.abs(obstacle.x - 8.8f) < .01f
                    && Math.abs(obstacle.z - 11f) < .01f) rail = obstacle;
        }
        if (rail == null) throw new AssertionError("test rail missing");
        COLLIDE_OBSTACLE.invoke(simulation, rail);

        if (car.frontBumperDamage < .05f)
            throw new AssertionError("front corner spinning into the rail had no bumper damage: "
                    + car.frontBumperDamage);
        if (YAW_RATE.getFloat(car) >= 3.4f)
            throw new AssertionError("rail failed to slow the incoming rotation");
        if (!(VX.getFloat(car) < -0.1f))
            throw new AssertionError("rail failed to push the vehicle center away");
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
}
