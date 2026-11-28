package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** End-to-end dry and wet circulation for both north-frontage AI cars. */
public final class TrafficNorthFrontageLongRunTest {
    private static final float STEP = 1f / 60f;

    public static void main(String[] args) throws ReflectiveOperationException {
        Run dry = run(false);
        Run wet = run(true);
        check(dry.wetness < .05f && wet.wetness > .8f,
                "dry and wet road states were not established");
        check(wet.cruiseKmh < dry.cruiseKmh * .92f,
                "frontage traffic did not reduce cruise speed on wet asphalt: "
                        + dry.cruiseKmh + " vs " + wet.cruiseKmh);
        float dryGap = followingGap(false);
        float wetGap = followingGap(true);
        check(wetGap > dryGap + 2f,
                "wet following did not allow a larger gap: " + dryGap + " vs " + wetGap);
        System.out.println("North frontage long-run traffic test passed");
    }

    private static float followingGap(boolean storm) throws ReflectiveOperationException {
        Simulation simulation = new Simulation();
        simulation.car.x = 0f;
        simulation.car.z = 3000f;
        simulation.car.y = Simulation.terrainHeight(0f, 3000f) + 1.075f;
        if (storm) simulation.weather.step(340f);
        Simulation.TrafficCar leader = simulation.trafficCars[24];
        Simulation.TrafficCar follower = simulation.trafficCars[25];
        Field waypoint = Simulation.TrafficCar.class.getDeclaredField("waypoint");
        Field velocityZ = Simulation.TrafficCar.class.getDeclaredField("vz");
        waypoint.setAccessible(true);
        velocityZ.setAccessible(true);
        leader.x = follower.x = 148f;
        leader.z = 650f;
        follower.z = 620f;
        leader.yaw = follower.yaw = (float) Math.PI;
        leader.y = Simulation.terrainHeight(leader.x, leader.z) + 1.075f;
        follower.y = Simulation.terrainHeight(follower.x, follower.z) + 1.075f;
        waypoint.setInt(leader, 3);
        waypoint.setInt(follower, 3);
        velocityZ.setFloat(leader, 9f);
        velocityZ.setFloat(follower, 16f);
        leader.speedKmh = 9f * 3.6f;
        follower.speedKmh = 16f * 3.6f;
        leader.damage = .45f; // Stable slower traffic in the same lane.
        float minimumGap = leader.z - follower.z;
        for (int tick = 0; tick < 20 * 60; tick++) {
            simulation.step(STEP, null);
            minimumGap = Math.min(minimumGap, leader.z - follower.z);
        }
        System.out.printf("frontage %s following: minGap=%.2fm finalGap=%.2fm "
                        + "lead=%.1f follower=%.1f km/h%n",
                storm ? "wet" : "dry", minimumGap, leader.z - follower.z,
                leader.speedKmh, follower.speedKmh);
        check(minimumGap > 5.5f && leader.z > follower.z
                        && follower.damage < .02f,
                "frontage follower collided with or passed its leader");
        return minimumGap;
    }

    private static Run run(boolean storm) {
        Simulation simulation = new Simulation();
        check(simulation.trafficCars.length == 26, "two frontage cars were not seeded");
        simulation.car.x = 0f;
        simulation.car.z = 3000f;
        simulation.car.y = Simulation.terrainHeight(0f, 3000f) + 1.075f;
        if (storm) simulation.weather.step(340f);
        Run result = new Run();
        result.wetness = simulation.weather.asphaltWetness();
        for (int i = 0; i < 2; i++) {
            Simulation.TrafficCar traffic = simulation.trafficCars[24 + i];
            result.minX[i] = result.maxX[i] = traffic.x;
            result.minZ[i] = result.maxZ[i] = traffic.z;
        }
        for (int tick = 0; tick < 240 * 60; tick++) {
            simulation.step(STEP, null);
            if (tick % 30 != 0) continue;
            Simulation.TrafficCar first = simulation.trafficCars[24];
            Simulation.TrafficCar second = simulation.trafficCars[25];
            result.minSeparation = Math.min(result.minSeparation,
                    (float) Math.hypot(first.x - second.x, first.z - second.z));
            for (int i = 0; i < 2; i++) {
                Simulation.TrafficCar traffic = simulation.trafficCars[24 + i];
                check(traffic.active && Float.isFinite(traffic.x)
                                && Float.isFinite(traffic.z)
                                && Float.isFinite(traffic.speedKmh),
                        "frontage car lost valid traffic state: " + (24 + i));
                result.minX[i] = Math.min(result.minX[i], traffic.x);
                result.maxX[i] = Math.max(result.maxX[i], traffic.x);
                result.minZ[i] = Math.min(result.minZ[i], traffic.z);
                result.maxZ[i] = Math.max(result.maxZ[i], traffic.z);
                if (traffic.z > 1240f) result.northTurns[i] = true;
                if (traffic.z < 360f) result.southTurns[i] = true;
                if (RoadNetwork.asphaltBlend(traffic.x, traffic.z) < .5f)
                    result.offCenter[i]++;
                if (cornerOffPavement(traffic)) result.offCorner[i]++;
                if (Math.abs(traffic.speedKmh) < 3.6f) {
                    result.currentStall[i]++;
                    result.peakStall[i] = Math.max(result.peakStall[i],
                            result.currentStall[i]);
                } else result.currentStall[i] = 0;
                if (tick < 45 * 60 && traffic.z > 500f && traffic.z < 1100f) {
                    result.cruiseKmh += Math.max(0f, traffic.speedKmh);
                    result.cruiseSamples++;
                }
            }
        }
        result.cruiseKmh /= Math.max(1, result.cruiseSamples);
        for (int i = 0; i < 2; i++) {
            Simulation.TrafficCar traffic = simulation.trafficCars[24 + i];
            System.out.printf("frontage %s car%d x=%.1f..%.1f z=%.1f..%.1f "
                            + "offCenter=%d/480 offCorner=%d/480 maxStall=%.1fs damage=%.2f%n",
                    storm ? "wet" : "dry", 24 + i, result.minX[i], result.maxX[i],
                    result.minZ[i], result.maxZ[i], result.offCenter[i],
                    result.offCorner[i], result.peakStall[i] * .5f, traffic.damage);
            check(result.northTurns[i] && result.southTurns[i]
                            && result.maxZ[i] - result.minZ[i] > 850f,
                    "frontage car failed to complete both turnarounds: " + (24 + i));
            check(result.offCenter[i] == 0 && result.offCorner[i] < 24,
                    "frontage car wandered off paved road: " + (24 + i));
            check(result.peakStall[i] < 20,
                    "frontage car stalled near a turnaround: " + (24 + i));
            check(traffic.damage < .15f,
                    "routine frontage circulation accumulated crash damage");
        }
        System.out.printf("frontage %s: minimum separation=%.2fm "
                        + "initial cruise=%.1f km/h wetness=%.2f%n",
                storm ? "wet" : "dry", result.minSeparation,
                result.cruiseKmh, result.wetness);
        check(result.minSeparation > 3.5f,
                "frontage traffic crossed too closely at a turnaround");
        check(result.cruiseSamples > 40,
                "not enough straight-road samples for speed comparison");
        return result;
    }

    private static boolean cornerOffPavement(Simulation.TrafficCar car) {
        float c = (float) Math.cos(car.yaw), s = (float) Math.sin(car.yaw);
        for (int side = -1; side <= 1; side += 2) {
            for (int end = -1; end <= 1; end += 2) {
                float x = car.x + side * .96f * c + end * 2.12f * s;
                float z = car.z + side * .96f * s - end * 2.12f * c;
                if (RoadNetwork.asphaltBlend(x, z) < .5f) return true;
            }
        }
        return false;
    }

    private static final class Run {
        final float[] minX = new float[2], maxX = new float[2];
        final float[] minZ = new float[2], maxZ = new float[2];
        final int[] offCenter = new int[2], offCorner = new int[2];
        final int[] currentStall = new int[2], peakStall = new int[2];
        final boolean[] northTurns = new boolean[2], southTurns = new boolean[2];
        float minSeparation = Float.POSITIVE_INFINITY;
        float cruiseKmh, wetness;
        int cruiseSamples;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
