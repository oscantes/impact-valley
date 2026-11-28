package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** Exercises the physics surface selector on both levels of the county crossing. */
public final class BridgeDriveTest {
    private static final float STEP = 1f / 60f;

    public static void main(String[] args) throws Exception {
        passesUnderCountyRoad();
        climbsAndCrossesBridgeDeck();
        System.out.println("Bridge drive tests passed");
    }

    private static void passesUnderCountyRoad() throws Exception {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        Simulation.Car car = simulation.car;
        car.x = 0f;
        car.z = RoadNetwork.BRIDGE_Z + 16f;
        car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
        setVelocity(car, "vz", -19f);
        for (int i = 0; i < 120; i++) simulation.step(STEP, null);
        check(car.z < RoadNetwork.BRIDGE_Z - 8f,
                "highway car should pass below the county road; z=" + car.z);
        check(car.y < 2.5f,
                "driving underneath should not snap the car onto the raised deck; y=" + car.y);
        check(car.damageEvents.isEmpty(),
                "the open underpass must not act as an invisible crash wall");
    }

    private static void climbsAndCrossesBridgeDeck() {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        Simulation.Car car = simulation.car;
        car.x = -131f;
        car.z = RoadNetwork.BRIDGE_Z;
        car.y = RoadNetwork.drivingSurfaceHeight(car.x, car.z, 2f) + 1.075f;
        car.yaw = (float) (Math.PI * .5);
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = .85f;
        boolean crossedCenter = false;
        for (int i = 0; i < 2100 && car.x < 35f; i++) {
            simulation.step(STEP, controls);
            check(Float.isFinite(car.x) && Float.isFinite(car.y),
                    "bridge drive should remain numerically stable");
            if (Math.abs(car.x) < 3f) {
                crossedCenter = true;
                check(car.y > RoadNetwork.BRIDGE_CLEARANCE + .4f,
                        "car crossing the middle should remain on the raised deck; y=" + car.y);
            }
        }
        check(crossedCenter && car.x > 30f,
                "player should be able to climb and cross the bridge; x=" + car.x);
        check(Math.abs(car.z - RoadNetwork.BRIDGE_Z) < 6f,
                "straight steering should remain on the bridge road; z=" + car.z);
    }

    private static void setVelocity(Simulation.Car car, String fieldName, float value)
            throws Exception {
        Field field = Simulation.Car.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.setFloat(car, value);
    }

    private static void check(boolean pass, String description) {
        if (!pass) throw new AssertionError(description);
    }
}
