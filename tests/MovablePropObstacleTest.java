package com.impactvalley.mobile;

/** A barrel pushed toward a fixed barrier must remain on the near side. */
public final class MovablePropObstacleTest {
    private static final float STEP = 1f / 60f;

    public static void main(String[] args) {
        ordinaryRollStopsAtBarrier();
        oneFrameSweepStopsAtBarrier();
        System.out.println("Movable prop static obstacle tests passed");
    }

    private static void ordinaryRollStopsAtBarrier() {
        Simulation simulation = new Simulation();
        simulation.car.x = 0f;
        simulation.car.z = 800f;
        simulation.car.y = Simulation.terrainHeight(0f, 800f) + 1.075f;
        Simulation.Obstacle barrel = null;
        Simulation.Obstacle barrier = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind == Simulation.Obstacle.BARREL
                    && Math.abs(obstacle.x - 16f) < .01f
                    && Math.abs(obstacle.z + 31f) < .01f) barrel = obstacle;
            if (obstacle.kind == Simulation.Obstacle.BARRIER
                    && Math.abs(obstacle.x - 20f) < .01f
                    && Math.abs(obstacle.z + 31f) < .01f) barrier = obstacle;
        }
        if (barrel == null || barrier == null)
            throw new AssertionError("Expected barrel and barrier in the crash facility");
        float nearFace = barrier.x - barrier.width * .5f;
        barrel.vx = 22f;
        float furthest = barrel.x;
        for (int i = 0; i < 120; i++) {
            simulation.step(STEP, null);
            furthest = Math.max(furthest, barrel.x);
        }
        System.out.printf("barrel barrier: center maxX=%.3f nearFace=%.3f endVx=%.3f%n",
                furthest, nearFace, barrel.vx);
        if (furthest < 16.5f)
            throw new AssertionError("Barrel never reached the barrier");
        if (furthest + barrel.width * .5f > nearFace + .05f)
            throw new AssertionError("Barrel penetrated the fixed barrier");
    }

    private static void oneFrameSweepStopsAtBarrier() {
        Simulation simulation = new Simulation();
        simulation.car.x = 0f;
        simulation.car.z = 800f;
        simulation.car.y = Simulation.terrainHeight(0f, 800f) + 1.075f;
        Simulation.Obstacle barrel = null;
        Simulation.Obstacle barrier = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind == Simulation.Obstacle.BARREL
                    && Math.abs(obstacle.z + 31f) < .01f
                    && Math.abs(obstacle.x - 16f) < .01f) barrel = obstacle;
            if (obstacle.kind == Simulation.Obstacle.BARRIER
                    && Math.abs(obstacle.z + 31f) < .01f
                    && Math.abs(obstacle.x - 20f) < .01f) barrier = obstacle;
        }
        if (barrel == null || barrier == null)
            throw new AssertionError("Expected crash-facility sweep fixtures");
        barrel.x = 18.5f;
        barrel.vx = 200f;
        float nearFace = barrier.x - barrier.width * .5f;
        simulation.step(STEP, null);
        System.out.printf("fast barrel sweep: centerX=%.3f nearFace=%.3f reboundVx=%.2f%n",
                barrel.x, nearFace, barrel.vx);
        if (barrel.x + barrel.width * .5f > nearFace + .01f)
            throw new AssertionError("Fast barrel crossed the barrier in one step");
        if (barrel.vx >= 0f)
            throw new AssertionError("Fast barrel did not rebound from the barrier");
    }
}
