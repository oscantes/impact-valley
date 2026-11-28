package com.impactvalley.mobile;

/** Swept loose-part contacts with movable barrels and crates. */
public final class DetachedDebrisPropTest {
    private static final float STEP = 1f / 120f;

    public static void main(String[] args) {
        moderateWheelIntoBarrel();
        movingBarrelMeetsWheel();
        fastBumperIntoCrate(false);
        fastBumperIntoCrate(true);
        System.out.println("Detached debris prop tests passed");
    }

    private static void moderateWheelIntoBarrel() {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle barrel = activateProp(Simulation.Obstacle.BARREL);
        Simulation.DetachedPart wheel = simulation.car.detachedParts[Simulation.PART_FRONT_LEFT_WHEEL];
        seedPart(wheel, barrel, 18f, .58f);
        float peakBarrelSpeed = 0f;
        float minimumGap = Float.POSITIVE_INFINITY;
        for (int i = 0; i < 24; i++) {
            simulation.step(STEP, null);
            peakBarrelSpeed = Math.max(peakBarrelSpeed, barrel.vx);
            minimumGap = Math.min(minimumGap,
                    barrel.x - wheel.x - barrel.width * .5f - .39f);
        }
        System.out.printf("wheel-barrel: minGap=%.3f barrelPeakVx=%.2f%n",
                minimumGap, peakBarrelSpeed);
        check(minimumGap > -.05f, "wheel passed through the barrel");
        check(peakBarrelSpeed > .4f, "wheel failed to move the barrel");
        check(peakBarrelSpeed < 8f, "wheel launched the barrel too quickly");
        check(simulation.car.damageEvents.isEmpty(), "loose wheel generated crash-event spam");
    }

    private static void fastBumperIntoCrate(boolean elevated) {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle crate = activateProp(Simulation.Obstacle.CRATE);
        Simulation.DetachedPart bumper = simulation.car.detachedParts[Simulation.PART_FRONT_BUMPER];
        seedPart(bumper, crate, 500f, elevated ? 3.5f : .58f);
        simulation.step(STEP, null);
        float gap = crate.x - bumper.x - crate.width * .5f - .80f;
        System.out.printf("%s bumper-crate: gap=%.3f crateVx=%.2f bumperVx=%.2f%n",
                elevated ? "elevated" : "fast", gap, crate.vx, bumper.vx);
        if (elevated) {
            check(bumper.x > crate.x + 1f && crate.vx == 0f,
                    "airborne bumper falsely struck the crate below it");
        } else {
            check(gap > -.05f, "bumper tunneled through the crate in one slice");
            check(crate.vx > .4f && crate.vx < 8f,
                    "bumper did not give the crate a bounded push");
        }
        check(simulation.car.damageEvents.isEmpty(), "debris contact generated crash events");
    }

    private static void movingBarrelMeetsWheel() {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle barrel = activateProp(Simulation.Obstacle.BARREL);
        Simulation.DetachedPart wheel = simulation.car.detachedParts[Simulation.PART_FRONT_LEFT_WHEEL];
        seedPart(wheel, barrel, 0f, .58f);
        wheel.x = barrel.x + 2.4f;
        barrel.vx = 22f;
        float peakWheelSpeed = 0f;
        float minimumGap = Float.POSITIVE_INFINITY;
        for (int i = 0; i < 20; i++) {
            simulation.step(STEP, null);
            peakWheelSpeed = Math.max(peakWheelSpeed, wheel.vx);
            minimumGap = Math.min(minimumGap,
                    wheel.x - barrel.x - barrel.width * .5f - .39f);
        }
        System.out.printf("moving barrel-wheel: minGap=%.3f wheelPeakVx=%.2f%n",
                minimumGap, peakWheelSpeed);
        check(minimumGap > -.05f, "moving barrel passed through a stationary wheel");
        check(peakWheelSpeed > 2f, "moving barrel failed to displace the wheel");
        check(simulation.car.damageEvents.isEmpty(), "barrel-wheel contact generated crash events");
    }

    private static void seedPart(Simulation.DetachedPart part,
                                 Simulation.Obstacle prop, float vx, float heightAboveGround) {
        part.active = true;
        part.x = prop.x - 2.4f;
        part.z = prop.z;
        part.y = Simulation.terrainHeight(prop.x, prop.z) + heightAboveGround;
        part.vx = vx;
        part.vy = part.vz = 0f;
    }

    private static Simulation.Obstacle activateProp(int kind) {
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind == kind) {
                obstacle.active = true;
                obstacle.x = 30f;
                obstacle.z = 40f;
                return obstacle;
            }
        }
        throw new AssertionError("Expected movable prop is missing");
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

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
