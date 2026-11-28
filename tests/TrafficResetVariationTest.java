package com.impactvalley.mobile;

/** Traffic should respawn on valid road positions without repeating one fixed layout. */
public final class TrafficResetVariationTest {
    private static final float DT = 1f / 60f;
    private static final float[] PLAYER_X = {
            0f, 0f, 0f, 0f, 0f, RoadNetwork.REST_X, 145f, -210f
    };
    private static final float[] PLAYER_Z = {
            15f, 500f, -500f, -1400f, -20f, RoadNetwork.REST_Z, 600f,
            RoadNetwork.BRIDGE_Z
    };

    public static void main(String[] args) {
        Simulation simulation = new Simulation();
        float[] firstX = new float[simulation.trafficCars.length];
        float[] firstZ = new float[simulation.trafficCars.length];
        simulation.randomizeTraffic(918247L);
        inspectSpawn(simulation);
        snapshot(simulation, firstX, firstZ);

        simulation.reset();
        simulation.randomizeTraffic(918247L);
        inspectSpawn(simulation);
        for (int i = 0; i < firstX.length; i++) {
            check(firstX[i] == simulation.trafficCars[i].x
                            && firstZ[i] == simulation.trafficCars[i].z,
                    "equal seeds should reproduce a traffic layout at car " + i);
        }

        simulation.reset();
        simulation.randomizeTraffic(635191L);
        inspectSpawn(simulation);
        int changed = 0;
        for (int i = 0; i < firstX.length; i++) {
            Simulation.TrafficCar car = simulation.trafficCars[i];
            if (Math.hypot(car.x - firstX[i], car.z - firstZ[i]) > 2f) changed++;
        }
        check(changed >= 22,
                "a fresh reset should move nearly all traffic, moved " + changed);

        // Exercise the narrow proving ground, wide straight, rest area, and
        // distant highway to catch seed-dependent overlaps or off-road starts.
        for (int sample = 0; sample < 64; sample++) {
            simulation.reset();
            simulation.car.x = PLAYER_X[sample % PLAYER_X.length];
            simulation.car.z = PLAYER_Z[sample % PLAYER_Z.length];
            simulation.car.y = Simulation.terrainHeight(
                    simulation.car.x, simulation.car.z) + 1.075f;
            simulation.randomizeTraffic(0xACED589L + sample * 7907L);
            inspectSpawn(simulation);
        }

        // A distant highway spawn should have nearby traffic immediately, with
        // no planner recycling caused by its original central-map positions.
        simulation.reset();
        simulation.car.x = 0f;
        simulation.car.z = -1400f;
        simulation.car.y = Simulation.terrainHeight(0f, -1400f) + 1.075f;
        simulation.randomizeTraffic(778991L);
        inspectSpawn(simulation);
        float[] beforeZ = new float[20];
        for (int i = 0; i < beforeZ.length; i++) beforeZ[i] = simulation.trafficCars[i].z;
        for (int tick = 0; tick < 60; tick++) simulation.step(DT, null);
        for (int i = 0; i < beforeZ.length; i++) {
            Simulation.TrafficCar traffic = simulation.trafficCars[i];
            check(Math.abs(traffic.z - beforeZ[i]) < 40f,
                    "randomized highway car immediately teleported: " + i);
            check(traffic.damage < .05f,
                    "randomized highway car started in a collision: " + i);
        }
        System.out.println("Traffic reset variation test passed");
    }

    private static void inspectSpawn(Simulation simulation) {
        Simulation.TrafficCar[] cars = simulation.trafficCars;
        for (int i = 0; i < cars.length; i++) {
            Simulation.TrafficCar car = cars[i];
            check(car.active && Float.isFinite(car.x) && Float.isFinite(car.z)
                            && Float.isFinite(car.yaw),
                    "invalid AI reset state: " + i);
            check(RoadNetwork.asphaltBlend(car.x, car.z) > .72f,
                    "AI reset outside asphalt: " + i + " at " + car.x + "," + car.z);
            if (i < 20) {
                check(Math.abs(car.z - simulation.car.z) < TrafficPlanner.STREAM_RADIUS,
                        "highway AI outside streaming radius at reset: " + i);
            }
            float playerGap = (float) Math.hypot(car.x - simulation.car.x,
                    car.z - simulation.car.z);
            float minimumPlayerGap = i < 20 ? 24f : i == 23 ? 9f : 20f;
            check(playerGap > minimumPlayerGap,
                    "AI spawned on player: " + i);
            for (int j = 0; j < i; j++) {
                Simulation.TrafficCar other = cars[j];
                float gap = (float) Math.hypot(car.x - other.x, car.z - other.z);
                check(gap > 5.4f,
                        "AI spawned on AI: " + i + "/" + j);
                if (Math.abs(car.x - other.x) < 2.4f) {
                    check(gap > 10.5f,
                            "traffic spawned too close in one lane: " + i + "/" + j);
                }
            }
        }
    }

    private static void snapshot(Simulation simulation, float[] xs, float[] zs) {
        for (int i = 0; i < xs.length; i++) {
            xs[i] = simulation.trafficCars[i].x;
            zs[i] = simulation.trafficCars[i].z;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
