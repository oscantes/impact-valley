package com.impactvalley.mobile;

/** Loose panels and wheels must interact without crossing or false air contacts. */
public final class DetachedDebrisPairTest {
    private static final float STEP = 1f / 120f;

    public static void main(String[] args) {
        movingWheelPushesBumper();
        fastOpposingWheels(false);
        fastOpposingWheels(true);
        System.out.println("Detached debris pair tests passed");
    }

    private static void movingWheelPushesBumper() {
        Simulation simulation = prepared();
        Simulation.DetachedPart wheel = part(simulation,
                Simulation.PART_FRONT_LEFT_WHEEL, 30f, .7f, 18f);
        Simulation.DetachedPart bumper = part(simulation,
                Simulation.PART_FRONT_BUMPER, 33f, .7f, 0f);
        float peakBumperVx = 0f;
        float minimumGap = Float.POSITIVE_INFINITY;
        for (int step = 0; step < 35; step++) {
            simulation.step(STEP, null);
            peakBumperVx = Math.max(peakBumperVx, bumper.vx);
            minimumGap = Math.min(minimumGap, bumper.x - wheel.x - 1.19f);
        }
        System.out.printf("wheel-bumper: minGap=%.3fm bumperPeakVx=%.2fm/s%n",
                minimumGap, peakBumperVx);
        check(minimumGap > -.05f, "wheel passed through the loose bumper");
        check(peakBumperVx > 2f && peakBumperVx < 30f,
                "wheel did not give the bumper a bounded push");
        check(simulation.car.damageEvents.isEmpty(),
                "part-to-part contact generated vehicle crash events");
    }

    private static void fastOpposingWheels(boolean elevated) {
        Simulation simulation = prepared();
        Simulation.DetachedPart first = part(simulation,
                Simulation.PART_FRONT_LEFT_WHEEL, 30f, .7f, 500f);
        Simulation.DetachedPart second = part(simulation,
                Simulation.PART_FRONT_RIGHT_WHEEL, 36f,
                elevated ? 3.7f : .7f, -500f);
        simulation.step(STEP, null);
        float gap = second.x - first.x - .78f;
        System.out.printf("%s opposing wheels: gap=%.3fm vx=%.2f/%.2fm/s%n",
                elevated ? "elevated" : "fast", gap, first.vx, second.vx);
        if (elevated) {
            check(first.x > second.x && first.vx > 400f && second.vx < -400f,
                    "vertically separated wheels falsely collided");
        } else {
            check(gap > -.05f,
                    "opposing wheels tunneled through one another in one slice");
            check(first.vx < 0f && second.vx > 0f
                            && Math.abs(first.vx) < 50f && Math.abs(second.vx) < 50f,
                    "high-speed response launched or failed to bounce loose wheels");
        }
    }

    private static Simulation.DetachedPart part(Simulation simulation, int slot,
                                                float x, float height, float vx) {
        Simulation.DetachedPart part = simulation.car.detachedParts[slot];
        part.active = true;
        part.x = x;
        part.z = 40f;
        part.y = Simulation.terrainHeight(x, part.z) + height;
        part.vx = vx;
        return part;
    }

    private static Simulation prepared() {
        Simulation simulation = new Simulation();
        simulation.car.x = 0f;
        simulation.car.z = 2000f;
        simulation.car.y = Simulation.terrainHeight(0f, 2000f) + 1.075f;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) obstacle.active = false;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        return simulation;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
