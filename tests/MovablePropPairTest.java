package com.impactvalley.mobile;

/** A pushed barrel must transfer momentum to another movable prop without crossing it. */
public final class MovablePropPairTest {
    private static final float STEP = 1f / 120f;

    public static void main(String[] args) {
        moderateBarrelIntoCrate();
        fastBarrelIntoBarrel(400f);
        fastBarrelIntoBarrel(500f);
        System.out.println("Movable prop pair tests passed");
    }

    private static void moderateBarrelIntoCrate() {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle barrel = find(Simulation.Obstacle.BARREL, 13f);
        Simulation.Obstacle crate = find(Simulation.Obstacle.CRATE, -22f);
        barrel.active = crate.active = true;
        barrel.x = 30f;
        barrel.z = 40f;
        crate.x = 33f;
        crate.z = 40f;
        barrel.vx = 25f;
        float peakCrateSpeed = 0f;
        float minimumGap = Float.POSITIVE_INFINITY;
        for (int i = 0; i < 30; i++) {
            simulation.step(STEP, null);
            peakCrateSpeed = Math.max(peakCrateSpeed, crate.vx);
            minimumGap = Math.min(minimumGap,
                    crate.x - barrel.x - (barrel.width + crate.width) * .5f);
        }
        System.out.printf("barrel-crate: minGap=%.3f cratePeakVx=%.2f%n",
                minimumGap, peakCrateSpeed);
        check(minimumGap > -.045f, "barrel penetrated or crossed the crate");
        check(peakCrateSpeed > 1f, "barrel did not transfer momentum to the crate");
        check(peakCrateSpeed < 26f, "barrel launched the crate unrealistically");
    }

    private static void fastBarrelIntoBarrel(float speed) {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle first = find(Simulation.Obstacle.BARREL, 13f);
        Simulation.Obstacle second = find(Simulation.Obstacle.BARREL, 16f);
        first.active = second.active = true;
        first.x = 30f;
        first.z = 40f;
        second.x = 33f;
        second.z = 40f;
        first.vx = speed;
        simulation.step(STEP, null);
        float gap = second.x - first.x - (first.width + second.width) * .5f;
        System.out.printf("%.0f m/s barrel-barrel: gap=%.3f firstVx=%.2f secondVx=%.2f%n",
                speed, gap, first.vx, second.vx);
        check(gap > -.045f, "barrel tunneled through another barrel in one slice");
        check(second.vx > 1f, "fast barrel failed to move the struck barrel");
        check(first.vx < 30f && second.vx < 30f,
                "fast contact launched a prop at an implausible speed");
        check(Float.isFinite(first.vx) && Float.isFinite(second.vx),
                "prop response became non-finite");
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

    private static Simulation.Obstacle find(int kind, float startX) {
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind == kind && Math.abs(obstacle.x - startX) < .01f)
                return obstacle;
        }
        throw new AssertionError("Expected movable prop is missing");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
