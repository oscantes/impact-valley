package com.impactvalley.mobile;

import java.util.Arrays;

/** Host CPU cost per complete fixed physics step, including all AI cars. */
public final class SimulationFrameBenchmark {
    private static final float STEP = 1f / 60f;
    private static final int WARMUP_STEPS = 1200;
    private static final int MEASURE_STEPS = 6000;
    private static volatile float checksum;

    public static void main(String[] args) {
        benchmark("highway drive with traffic", highway(), true);
        benchmark("parked beside facility", facility(), false);
        benchmark("ten loose parts", debris(), false);
    }

    private static Simulation highway() {
        Simulation simulation = new Simulation();
        simulation.car.x = 3f;
        simulation.car.z = 1400f;
        simulation.car.y = Simulation.terrainHeight(3f, 1400f) + 1.075f;
        simulation.car.yaw = 0f;
        return simulation;
    }

    private static Simulation facility() {
        Simulation simulation = new Simulation();
        simulation.car.x = 85f;
        simulation.car.z = 80f;
        simulation.car.y = Simulation.terrainHeight(85f, 80f) + 1.075f;
        return simulation;
    }

    private static Simulation debris() {
        Simulation simulation = facility();
        simulation.car.x = 100f;
        simulation.car.z = 1100f;
        simulation.car.y = Simulation.terrainHeight(100f, 1100f) + 1.075f;
        for (int i = 0; i < simulation.car.detachedParts.length; i++) {
            Simulation.DetachedPart part = simulation.car.detachedParts[i];
            part.active = true;
            part.x = 100f + (i % 5) * 1.2f;
            part.z = 1100f + (i / 5) * 1.8f;
            part.y = Simulation.terrainHeight(part.x, part.z) + .8f;
            part.vx = (i - 5) * 1.7f;
            part.vz = (i % 3 - 1) * 2.1f;
        }
        return simulation;
    }

    private static void benchmark(String name, Simulation simulation, boolean driving) {
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = driving ? .78f : 0f;
        for (int i = 0; i < WARMUP_STEPS; i++) simulation.step(STEP, controls);
        long[] samples = new long[MEASURE_STEPS];
        for (int i = 0; i < samples.length; i++) {
            long start = System.nanoTime();
            simulation.step(STEP, controls);
            samples[i] = System.nanoTime() - start;
        }
        checksum += simulation.car.x + simulation.car.z
                + simulation.trafficCars[simulation.trafficCars.length - 1].z;
        Arrays.sort(samples);
        double medianMs = samples[samples.length / 2] / 1e6;
        double p99Ms = samples[(int) (samples.length * .99)] / 1e6;
        System.out.printf("%s: %.3f ms median, %.3f ms p99, traffic=%d, active debris=%d%n",
                name, medianMs, p99Ms, simulation.trafficCars.length,
                countActiveParts(simulation));
        System.out.printf("  player=(%.1f, %.1f), checksum=%.1f%n",
                simulation.car.x, simulation.car.z, checksum);
    }

    private static int countActiveParts(Simulation simulation) {
        int active = 0;
        for (Simulation.DetachedPart part : simulation.car.detachedParts)
            if (part.active) active++;
        return active;
    }
}
