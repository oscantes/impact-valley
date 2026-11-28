package com.impactvalley.mobile;

/** Long local-route and junction audit using the real simulation update path. */
public final class TrafficLocalLongRunProbe {
    public static void main(String[] args) {
        Simulation simulation = new Simulation();
        // Automatic idle creep can carry the player through the facility over
        // this four-minute audit. Keep the route probe clear of player contact.
        simulation.car.z = 2000f;
        simulation.car.y = Simulation.terrainHeight(simulation.car.x,
                simulation.car.z) + 1.075f;
        float[] minX = new float[4], maxX = new float[4];
        float[] minZ = new float[4], maxZ = new float[4];
        int[] offPavement = new int[4], turnSamples = new int[4];
        float[] previousYaw = new float[4];
        int[] lowSpeedSamples = new int[4], peakStall = new int[4];
        int[] currentStall = new int[4];
        for (int i = 0; i < 4; i++) {
            Simulation.TrafficCar car = simulation.trafficCars[20 + i];
            minX[i] = maxX[i] = car.x;
            minZ[i] = maxZ[i] = car.z;
            previousYaw[i] = car.yaw;
        }
        for (int tick = 0; tick < 60 * 240; tick++) {
            simulation.step(1f / 60f, null);
            if (tick % 30 != 0) continue;
            for (int i = 0; i < 4; i++) {
                Simulation.TrafficCar car = simulation.trafficCars[20 + i];
                if (!car.active || !Float.isFinite(car.x) || !Float.isFinite(car.z))
                    throw new AssertionError("bad local traffic state " + i + " at " + tick);
                minX[i] = Math.min(minX[i], car.x);
                maxX[i] = Math.max(maxX[i], car.x);
                minZ[i] = Math.min(minZ[i], car.z);
                maxZ[i] = Math.max(maxZ[i], car.z);
                if (RoadNetwork.asphaltBlend(car.x, car.z) < .5f) offPavement[i]++;
                float turn = Math.abs(car.yaw - previousYaw[i]);
                if (turn > Math.PI) turn = (float) (2d * Math.PI - turn);
                if (turn > .12f) turnSamples[i]++;
                previousYaw[i] = car.yaw;
                if (Math.abs(car.speedKmh) < 3.6f) {
                    lowSpeedSamples[i]++;
                    currentStall[i]++;
                    peakStall[i] = Math.max(peakStall[i], currentStall[i]);
                } else currentStall[i] = 0;
            }
        }
        for (int i = 0; i < 4; i++) {
            System.out.printf("local %d route=%d rangeX=%.1f..%.1f rangeZ=%.1f..%.1f "
                            + "offPavement=%d/480 turnSamples=%d slow=%d/480 "
                            + "maxStall=%.1fs damage=%.2f%n",
                    i + 20, i < 2 ? 1 : i == 2 ? 3 : 4, minX[i], maxX[i],
                    minZ[i], maxZ[i], offPavement[i], turnSamples[i],
                    lowSpeedSamples[i], peakStall[i] * .5f,
                    simulation.trafficCars[20 + i].damage);
            Simulation.TrafficCar car = simulation.trafficCars[20 + i];
            check(offPavement[i] == 0,
                    "local traffic must remain on pavement: car " + (20 + i));
            check(peakStall[i] < 20,
                    "local traffic must not remain stalled: car " + (20 + i)
                            + " for " + peakStall[i] * .5f + " s");
            check(car.damage < .2f,
                    "routine local traffic should not accumulate crash damage: car "
                            + (20 + i) + " damage=" + car.damage);
        }
        check(maxX[0] - minX[0] > 70f && maxX[1] - minX[1] > 70f,
                "both facility cars should complete repeated junction crossings");
        check(maxZ[2] - minZ[2] > 600f,
                "service traffic should drive the long route and both turnarounds");
        check(maxX[3] - minX[3] > 35f && maxZ[3] - minZ[3] > 20f,
                "rest-stop traffic should circulate across the paved lot");
        System.out.println("Long local traffic run passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
