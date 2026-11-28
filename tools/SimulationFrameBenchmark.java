package com.impactvalley.mobile;

import java.util.Arrays;
import java.util.Locale;

/** Measures a complete physics frame with all 24 AI cars present. */
public final class SimulationFrameBenchmark {
    private static final int WARMUP_FRAMES = 900;
    private static final int MEASURED_FRAMES = 3600;
    private static final float STEP = 1f / 60f;

    public static void main(String[] args) {
        System.out.println("Scenario,Frames,Median ms,P95 ms,P99 ms,Max ms,Speed km/h,AI active,Debris active");
        run("Highway cruise", 0f, 850f, 0f, false);
        run("Facility", -24f, -18f, 0f, false);
        run("Ten loose parts", -24f, -18f, 0f, true);
    }

    private static void run(String name, float startX, float startZ, float startYaw,
                            boolean looseParts) {
        Simulation sim = new Simulation();
        sim.car.x = startX;
        sim.car.z = startZ;
        sim.car.y = Simulation.terrainHeight(startX, startZ) + 1.075f;
        sim.car.yaw = startYaw;
        if (looseParts) {
            for (int i = 0; i < sim.car.detachedParts.length; i++) {
                Simulation.DetachedPart part = sim.car.detachedParts[i];
                part.active = true;
                part.x = -34f + (i % 3) * .7f;
                part.z = -64f - (i / 3) * .4f;
                part.y = Simulation.terrainHeight(part.x, part.z) + 1.2f;
                part.vz = -8f - i;
            }
        }
        Simulation.Controls controls = new Simulation.Controls();
        long[] durations = new long[MEASURED_FRAMES];
        for (int frame = 0; frame < WARMUP_FRAMES + MEASURED_FRAMES; frame++) {
            controls.throttle = frame % 840 < 650 ? .78f : .15f;
            controls.brake = frame % 840 >= 780 ? .35f : 0f;
            float laneCorrection = -sim.car.x * .018f - sim.car.yaw * .7f;
            controls.steer = Math.max(-.15f, Math.min(.15f, laneCorrection));
            long before = System.nanoTime();
            sim.step(STEP, controls);
            if (frame >= WARMUP_FRAMES)
                durations[frame - WARMUP_FRAMES] = System.nanoTime() - before;
            if (!Float.isFinite(sim.car.x) || !Float.isFinite(sim.car.y)
                    || !Float.isFinite(sim.car.z) || !Float.isFinite(sim.car.speedKmh))
                throw new AssertionError(name + " became nonfinite at frame " + frame);
        }
        Arrays.sort(durations);
        int activeTraffic = 0;
        for (Simulation.TrafficCar traffic : sim.trafficCars)
            if (traffic.active) activeTraffic++;
        int activeDebris = 0;
        for (Simulation.DetachedPart part : sim.car.detachedParts)
            if (part.active) activeDebris++;
        System.out.printf(Locale.US, "%s,%d,%.3f,%.3f,%.3f,%.3f,%.1f,%d,%d%n",
                name, durations.length, milliseconds(durations[durations.length / 2]),
                milliseconds(durations[index(durations, .95f)]),
                milliseconds(durations[index(durations, .99f)]),
                milliseconds(durations[durations.length - 1]),
                sim.car.speedKmh, activeTraffic, activeDebris);
    }

    private static int index(long[] values, float percentile) {
        return Math.min(values.length - 1, (int) Math.ceil(values.length * percentile) - 1);
    }

    private static double milliseconds(long nanoseconds) {
        return nanoseconds * 1e-6;
    }
}
