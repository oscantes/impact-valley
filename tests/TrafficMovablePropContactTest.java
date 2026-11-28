package com.impactvalley.mobile;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** A traffic car transfers a bounded impulse to loose props but respects fixed scenery and height. */
public final class TrafficMovablePropContactTest {
    private static final float STEP = 1f / 120f;
    private static final Field VX;
    private static final Field VZ;
    private static final Field PREVIOUS_X;
    private static final Field PREVIOUS_Z;
    private static final Field PROP_PREVIOUS_X;
    private static final Field PROP_PREVIOUS_Z;
    private static final Method CONTACT;

    static {
        try {
            VX = field("vx");
            VZ = field("vz");
            PREVIOUS_X = field("previousX");
            PREVIOUS_Z = field("previousZ");
            PROP_PREVIOUS_X = Simulation.Obstacle.class.getDeclaredField("previousX");
            PROP_PREVIOUS_Z = Simulation.Obstacle.class.getDeclaredField("previousZ");
            PROP_PREVIOUS_X.setAccessible(true);
            PROP_PREVIOUS_Z.setAccessible(true);
            CONTACT = Simulation.class.getDeclaredMethod("collideTrafficObstacle",
                    Simulation.TrafficCar.class, Simulation.Obstacle.class);
            CONTACT.setAccessible(true);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        localTrafficPushesBarrel();
        fastTrafficCannotTunnelThroughCrate();
        fixedBarrierStaysFixed();
        elevatedTrafficClearsProp();
        System.out.println("Traffic movable prop contact tests passed");
    }

    private static void localTrafficPushesBarrel() throws ReflectiveOperationException {
        Simulation simulation = preparedSimulation();
        Simulation.TrafficCar traffic = simulation.trafficCars[22];
        Simulation.Obstacle barrel = obstacle(Simulation.Obstacle.BARREL);
        traffic.active = barrel.active = true;
        traffic.x = barrel.x = 148f;
        traffic.z = -286f;
        traffic.y = Simulation.terrainHeight(traffic.x, traffic.z) + 1.075f;
        traffic.yaw = (float) Math.PI;
        traffic.speedKmh = 12f * 3.6f;
        VZ.setFloat(traffic, 12f);
        barrel.z = -280f;
        float initialBarrelZ = barrel.z;
        float peakBarrelV = 0f;
        for (int tick = 0; tick < 100; tick++) {
            simulation.step(STEP, null);
            peakBarrelV = Math.max(peakBarrelV, barrel.vz);
            if (peakBarrelV > 1f) break;
        }
        System.out.printf("traffic-barrel: propV=%.2f m/s propTravel=%.3f m trafficZ=%.2f%n",
                peakBarrelV, barrel.z - initialBarrelZ, traffic.z);
        check(peakBarrelV > 1f, "local AI did not transfer momentum to the barrel");
        check(peakBarrelV < 26f && traffic.damage < .3f,
                "ordinary traffic contact launched a prop or severely damaged AI");
    }

    private static void fastTrafficCannotTunnelThroughCrate()
            throws ReflectiveOperationException {
        Simulation simulation = preparedSimulation();
        Simulation.TrafficCar traffic = simulation.trafficCars[22];
        Simulation.Obstacle crate = obstacle(Simulation.Obstacle.CRATE);
        crate.active = true;
        crate.x = traffic.x = 148f;
        crate.z = -280f;
        PROP_PREVIOUS_X.setFloat(crate, crate.x);
        PROP_PREVIOUS_Z.setFloat(crate, crate.z);
        traffic.yaw = (float) Math.PI;
        traffic.y = Simulation.terrainHeight(traffic.x, traffic.z) + 1.075f;
        traffic.z = -276.2f;
        PREVIOUS_X.setFloat(traffic, traffic.x);
        PREVIOUS_Z.setFloat(traffic, -283.8f);
        // The 7.6 m crossing represents one 120 Hz stress slice.
        VZ.setFloat(traffic, 912f);
        contact(simulation, traffic, crate);
        float gap = crate.z - traffic.z - 2.12f - crate.depth * .5f;
        System.out.printf("fast traffic-crate: gap=%.3f m trafficVz=%.2f crateVz=%.2f%n",
                gap, VZ.getFloat(traffic), crate.vz);
        check(gap > -.02f, "fast AI crossed through the crate in one slice");
        check(crate.vz > 2f && crate.vz < 28f,
                "fast AI did not give the crate a bounded forward impulse");
        check(VZ.getFloat(traffic) < 30f,
                "fast contact retained an implausible inward AI speed");
    }

    private static void fixedBarrierStaysFixed() throws ReflectiveOperationException {
        Simulation simulation = preparedSimulation();
        Simulation.TrafficCar traffic = simulation.trafficCars[22];
        Simulation.Obstacle barrier = obstacle(Simulation.Obstacle.BARRIER);
        barrier.active = true;
        float initialX = barrier.x, initialZ = barrier.z;
        traffic.x = barrier.x - 2.55f;
        traffic.z = barrier.z;
        traffic.y = Simulation.terrainHeight(traffic.x, traffic.z) + 1.075f;
        traffic.yaw = (float) Math.PI * .5f;
        VX.setFloat(traffic, 12f);
        contact(simulation, traffic, barrier);
        check(traffic.x <= barrier.x - barrier.width * .5f - 2.12f + .01f,
                "fixed barrier did not separate the traffic car");
        check(VX.getFloat(traffic) <= 0f, "fixed barrier failed to stop inward AI velocity");
        check(barrier.x == initialX && barrier.z == initialZ && barrier.vx == 0f,
                "fixed barrier moved during traffic impact");
    }

    private static void elevatedTrafficClearsProp() throws ReflectiveOperationException {
        Simulation simulation = preparedSimulation();
        Simulation.TrafficCar traffic = simulation.trafficCars[22];
        Simulation.Obstacle barrel = obstacle(Simulation.Obstacle.BARREL);
        barrel.active = true;
        barrel.x = traffic.x = 148f;
        barrel.z = traffic.z = -280f;
        PROP_PREVIOUS_X.setFloat(barrel, barrel.x);
        PROP_PREVIOUS_Z.setFloat(barrel, barrel.z);
        traffic.y = Simulation.terrainHeight(traffic.x, traffic.z) + 4f;
        VZ.setFloat(traffic, 10f);
        contact(simulation, traffic, barrel);
        check(traffic.x == barrel.x && traffic.z == barrel.z,
                "airborne AI was displaced by a low prop");
        check(VZ.getFloat(traffic) == 10f && barrel.vx == 0f && barrel.vz == 0f,
                "airborne AI exchanged momentum with a low prop");
    }

    private static Simulation preparedSimulation() {
        Simulation simulation = new Simulation();
        simulation.car.x = 0f;
        simulation.car.z = 2000f;
        simulation.car.y = Simulation.terrainHeight(0f, 2000f) + 1.075f;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) obstacle.active = false;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        return simulation;
    }

    private static Simulation.Obstacle obstacle(int kind) {
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES)
            if (obstacle.kind == kind) return obstacle;
        throw new AssertionError("Missing obstacle kind " + kind);
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field result = Simulation.TrafficCar.class.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static void contact(Simulation simulation, Simulation.TrafficCar traffic,
                                Simulation.Obstacle obstacle) throws ReflectiveOperationException {
        CONTACT.invoke(simulation, traffic, obstacle);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
