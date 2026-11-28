package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** Swept loose-part contacts with a moving service-road AI car. */
public final class DetachedDebrisTrafficTest {
    private static final float STEP = 1f / 120f;
    private static final Field TRAFFIC_VZ = trafficVelocityZ();

    public static void main(String[] args) throws Exception {
        movingCarMeetsWheel();
        manyPartsDoNotPunishTraffic();
        fastCrossing(false);
        fastCrossing(true);
        System.out.println("Detached debris traffic tests passed");
    }

    private static void manyPartsDoNotPunishTraffic() throws Exception {
        Simulation simulation = preparedSimulation();
        Simulation.TrafficCar traffic = simulation.trafficCars[22];
        float initialSpeed = TRAFFIC_VZ.getFloat(traffic);
        for (Simulation.DetachedPart part : simulation.car.detachedParts) {
            part.active = true;
            part.x = traffic.x;
            part.z = traffic.z + 3.1f;
            part.y = traffic.y - .30f;
            part.vx = part.vy = part.vz = 0f;
        }
        for (int step = 0; step < 20; step++) simulation.step(STEP, null);
        int thrown = 0;
        for (Simulation.DetachedPart part : simulation.car.detachedParts)
            if (part.vz > 1f) thrown++;
        float speedChange = Math.abs(TRAFFIC_VZ.getFloat(traffic) - initialSpeed);
        System.out.printf("ten-part AI contact: thrown=%d aiSpeedChange=%.2f "
                        + "damage=%.3f events=%d%n", thrown, speedChange,
                traffic.damage, simulation.car.damageEvents.size());
        check(thrown >= 7, "several loose parts failed to contact moving AI");
        check(speedChange < 1.2f && traffic.damage < .05f
                        && simulation.car.damageEvents.isEmpty(),
                "multiple loose parts must not shove or repeatedly damage AI");
    }

    private static void movingCarMeetsWheel() throws Exception {
        Simulation simulation = preparedSimulation();
        Simulation.TrafficCar traffic = simulation.trafficCars[22];
        Simulation.DetachedPart wheel =
                simulation.car.detachedParts[Simulation.PART_FRONT_LEFT_WHEEL];
        float initialSpeed = TRAFFIC_VZ.getFloat(traffic);
        check(initialSpeed > 3f, "AI car must be moving toward the wheel");
        wheel.active = true;
        wheel.x = traffic.x;
        wheel.z = traffic.z + 2.75f;
        wheel.y = traffic.y - .30f;
        wheel.vx = wheel.vy = wheel.vz = 0f;
        boolean contacted = false;
        for (int step = 0; step < 20; step++) {
            simulation.step(STEP, null);
            if (wheel.vz > 1f) contacted = true;
        }
        float speedChange = Math.abs(TRAFFIC_VZ.getFloat(traffic) - initialSpeed);
        System.out.printf("moving AI contact: aiSpeed=%.2f->%.2f m/s "
                        + "wheelVz=%.2f damage=%.3f%n", initialSpeed,
                TRAFFIC_VZ.getFloat(traffic), wheel.vz, traffic.damage);
        check(contacted, "moving AI car passed through a stationary wheel");
        check(speedChange < 1.2f, "small wheel knocked AI car unrealistically");
        check(traffic.damage < .05f && simulation.car.damageEvents.isEmpty(),
                "routine loose-part contact must not spam body damage");
    }

    private static void fastCrossing(boolean elevated) throws Exception {
        Simulation simulation = preparedSimulation();
        Simulation.TrafficCar traffic = simulation.trafficCars[22];
        Simulation.DetachedPart wheel =
                simulation.car.detachedParts[Simulation.PART_FRONT_LEFT_WHEEL];
        wheel.active = true;
        wheel.x = traffic.x - 2.2f;
        wheel.z = traffic.z;
        wheel.y = traffic.y + (elevated ? 3f : -.30f);
        wheel.vx = 500f;
        wheel.vy = wheel.vz = 0f;
        simulation.step(STEP, null);
        System.out.printf("%s AI crossing: wheelX=%.3f aiX=%.3f vx=%.2f%n",
                elevated ? "elevated" : "fast", wheel.x, traffic.x, wheel.vx);
        if (elevated) {
            check(wheel.x > traffic.x + 1.45f && wheel.vx > 400f,
                    "elevated wheel falsely struck AI body");
        } else {
            check(wheel.x < traffic.x - 1.20f && wheel.vx < 0f,
                    "wheel tunneled through moving AI body in one physics slice");
        }
    }

    private static Simulation preparedSimulation() {
        Simulation simulation = new Simulation();
        simulation.car.z = 2000f;
        simulation.car.y = Simulation.terrainHeight(0f, 2000f) + 1.075f;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) obstacle.active = false;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.trafficCars[22].active = true;
        for (int step = 0; step < 240; step++) simulation.step(STEP, null);
        return simulation;
    }

    private static Field trafficVelocityZ() {
        try {
            Field field = Simulation.TrafficCar.class.getDeclaredField("vz");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
