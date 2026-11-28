package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** Local-route traffic must wait outside the highway, then use the next gap. */
public final class FacilityJunctionYieldTest {
    public static void main(String[] args) throws Exception {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;

        Simulation.TrafficCar through = simulation.trafficCars[0];
        through.active = true;
        through.x = 3f;
        through.z = -23f;
        through.y = Simulation.terrainHeight(through.x, through.z) + 1.075f;
        through.yaw = 0f;
        setFloat(through, "vx", 0f);
        setFloat(through, "vz", 0f);

        Simulation.TrafficCar local = simulation.trafficCars[20];
        local.active = true;
        local.x = -21f;
        local.z = -23f;
        local.y = Simulation.terrainHeight(local.x, local.z) + 1.075f;
        local.yaw = (float) (Math.PI * .5);
        local.speedKmh = 30.6f;
        setFloat(local, "vx", 8.5f);
        setFloat(local, "vz", 0f);
        for (int tick = 0; tick < 60; tick++) simulation.step(1f / 60f, null);
        check(local.x < -14f,
                "facility traffic should remain outside the highway while yielding: x="
                        + local.x);
        check(local.speedKmh < 15f,
                "facility traffic should brake for a highway car: speed=" + local.speedKmh);
        for (int tick = 0; tick < 60; tick++) simulation.step(1f / 60f, null);
        for (int tick = 0; tick < 60 * 10; tick++)
            simulation.step(1f / 60f, null);
        check(local.x > 20f,
                "facility traffic should cross after the through car clears: x=" + local.x);
        check(local.damage < .15f,
                "a routine yield should avoid collision damage: " + local.damage);
        System.out.printf("Facility junction yield passed: x=%.1f m damage=%.2f%n",
                local.x, local.damage);
    }

    private static void setFloat(Simulation.TrafficCar car, String name, float value)
            throws ReflectiveOperationException {
        Field field = Simulation.TrafficCar.class.getDeclaredField(name);
        field.setAccessible(true);
        field.setFloat(car, value);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
