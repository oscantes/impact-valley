package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** Physical collision sweep across bodies, speed ranges, and structure upgrades. */
public final class ActualImpactSweepProbe {
    private static final float DT = 1f / 120f;
    private static final Field VX = field("vx"), VY = field("vy"), VZ = field("vz");
    private static final Field YAW_RATE = field("yawRate");
    private static final Field PITCH_RATE = field("pitchRate"), ROLL_RATE = field("rollRate");
    private static final String[] NAMES = {"sedan", "pickup", "coupe"};
    private static final String[] HITS = {"front", "rear", "left", "right", "wheel", "roof"};

    public static void main(String[] args) throws Exception {
        for (int vehicle = 0; vehicle < 3; vehicle++) {
            Result[][] stock = new Result[HITS.length][2];
            for (int upgrade : new int[]{0, 5}) {
                for (int hit = 0; hit < HITS.length; hit++) {
                    int speedIndex = 0;
                    for (int speed : new int[]{12, 38}) {
                        Result result = strike(vehicle, upgrade, hit, speed);
                        System.out.printf("%s structure=%d %-5s %2d m/s: events=%d "
                                        + "front=%.2f rear=%.2f doors=%.2f "
                                        + "wheel=%.2f roof=%.2f health=%.2f "
                                        + "detached=%d peak=%.1f m/s finite=%s%n",
                                NAMES[vehicle], upgrade, HITS[hit], speed, result.events,
                                result.front, result.rear, result.doors, result.wheel,
                                result.roof, result.health, result.detached, result.peak,
                                result.finite);
                        check(result.finite && result.peak < 90f,
                                "nonfinite or unstable " + NAMES[vehicle] + " " + HITS[hit]);
                        check(result.events > 0,
                                "physical " + HITS[hit] + " strike did not create crash damage");
                        if (hit == 0 || hit == 1 || hit == 4)
                            check(result.roof < .05f,
                                    "horizontal body impact damaged the roof: " + result.roof);
                        if (hit == 5) {
                            check(result.roof > .1f,
                                    "roof-first landing did not crush the roof");
                            check(result.front + result.rear < .05f && result.wheel < .05f,
                                    "roof-first landing damaged bumper/wheel corners");
                        }
                        if (upgrade == 0) stock[hit][speedIndex] = result;
                        else check(result.health >= stock[hit][speedIndex].health,
                                "level 5 structure weakened the cage after a matched impact");
                        speedIndex++;
                    }
                }
                repeatedWallRepairs(vehicle, upgrade);
            }
            repeatedRoofRepair(vehicle);
        }
        System.out.println("Actual impact sweep passed");
    }

    private static void repeatedWallRepairs(int vehicle, int upgrade) throws Exception {
        Simulation sim = new Simulation();
        sim.selectVehicle(vehicle);
        sim.car.upgradeStructure = upgrade;
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES)
            obstacle.active = obstacle.kind == Simulation.Obstacle.CONCRETE
                    && near(obstacle.x, -34f) && near(obstacle.z, -72f);
        float firstDamage = -1f;
        for (int cycle = 0; cycle < 3; cycle++) {
            position(sim.car, -34f, -60f, 0f, 0f, 0f, -38f);
            for (int step = 0; step < 240 && sim.car.damageEvents.isEmpty(); step++)
                sim.step(DT, null);
            float damage = sim.car.frontBumperDamage + sim.car.hoodDamage;
            check(!sim.car.damageEvents.isEmpty() && damage > .5f,
                    "repaired car did not register its next physical wall hit");
            if (cycle == 0) firstDamage = damage;
            else check(Math.abs(damage - firstDamage) < .04f,
                    "repair changed the response to an identical wall impact");
            sim.repair();
            check(sim.car.damageEvents.isEmpty() && sim.car.frontBumperDamage == 0f
                            && sim.car.hoodDamage == 0f && sim.car.structuralHealth == 1f,
                    "repair did not restore the body and structural cage");
            for (Simulation.DetachedPart part : sim.car.detachedParts)
                check(!part.active, "repair left crash debris detached");
        }
        System.out.printf("%s structure=%d: three wall crashes and repairs, "
                        + "repeat damage=%.2f%n", NAMES[vehicle], upgrade, firstDamage);
    }

    private static void repeatedRoofRepair(int vehicle) throws Exception {
        Simulation sim = new Simulation();
        sim.selectVehicle(vehicle);
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) obstacle.active = false;
        for (int cycle = 0; cycle < 2; cycle++) {
            position(sim.car, 0f, 500f, 0f, 0f, -12f, 0f);
            sim.car.roll = (float) Math.PI;
            for (int step = 0; step < 60 && sim.car.damageEvents.isEmpty(); step++)
                sim.step(DT, null);
            check(sim.car.roofDamage > .1f,
                    "roof-first contact after repair produced no damage: " + NAMES[vehicle]
                            + " cycle " + cycle);
            sim.repair();
        }
        System.out.printf("%s: immediate repeated roof repairs passed%n", NAMES[vehicle]);
    }

    private static Result strike(int vehicle, int upgrade, int hit, int speed) throws Exception {
        Simulation sim = new Simulation();
        sim.selectVehicle(vehicle);
        sim.car.upgradeStructure = upgrade;
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        Simulation.Obstacle target = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            obstacle.active = false;
            if (hit == 0 || hit == 1) {
                if (obstacle.kind == Simulation.Obstacle.CONCRETE
                        && near(obstacle.x, -34f) && near(obstacle.z, -72f)) target = obstacle;
            } else if (hit == 2 || hit == 3) {
                float wantedX = hit == 2 ? -15f : 15f;
                if (obstacle.kind == Simulation.Obstacle.BARRIER
                        && near(obstacle.x, wantedX) && near(obstacle.z, -62f)) target = obstacle;
            } else if (hit == 4) {
                if (obstacle.kind == Simulation.Obstacle.BUILDING
                        && near(obstacle.x, 200.2f) && near(obstacle.z, -95f)) target = obstacle;
            }
        }
        if (hit != 5 && target == null) throw new AssertionError("target missing");
        if (target != null) target.active = true;
        Simulation.Car car = sim.car;
        switch (hit) {
            case 0: position(car, -34f, -60f, 0f, 0f, 0f, -speed); break;
            case 1: position(car, -34f, -84f, 0f, 0f, 0f, speed); break;
            case 2: position(car, -9f, -62f, 0f, -speed, 0f, 0f); break;
            case 3: position(car, 9f, -62f, 0f, speed, 0f, 0f); break;
            case 4: position(car, 199.5f, -85f, 0f, 0f, 0f, -speed); break;
            default:
                position(car, 0f, 500f, 0f, 0f, -speed, 0f);
                car.y += 2.1f;
                car.roll = (float) Math.PI;
                break;
        }
        Result result = new Result();
        result.finite = true;
        for (int frame = 0; frame < 240; frame++) {
            sim.step(DT, null);
            float vx = VX.getFloat(car), vy = VY.getFloat(car), vz = VZ.getFloat(car);
            result.peak = Math.max(result.peak,
                    (float) Math.sqrt(vx * vx + vy * vy + vz * vz));
            result.finite &= Float.isFinite(car.x) && Float.isFinite(car.y)
                    && Float.isFinite(car.z) && Float.isFinite(vx)
                    && Float.isFinite(vy) && Float.isFinite(vz)
                    && Float.isFinite(car.pitch) && Float.isFinite(car.roll)
                    && Float.isFinite(car.yaw);
            if (car.damageEvents.size() > 0 && frame > 30) break;
        }
        result.events = car.damageEvents.size();
        result.front = car.frontBumperDamage + car.hoodDamage;
        result.rear = car.rearBumperDamage + car.trunkDamage;
        result.doors = car.leftDoorDamage + car.rightDoorDamage;
        result.wheel = 0f;
        for (float damage : car.wheelDamage) result.wheel += damage;
        result.roof = car.roofDamage;
        result.health = car.structuralHealth;
        for (Simulation.DetachedPart part : car.detachedParts)
            if (part.active) result.detached++;
        return result;
    }

    private static void position(Simulation.Car car, float x, float z, float yaw,
                                 float vx, float vy, float vz) throws Exception {
        car.x = x;
        car.z = z;
        car.y = Simulation.terrainHeight(x, z) + 1.075f;
        car.yaw = yaw;
        car.roll = car.pitch = 0f;
        YAW_RATE.setFloat(car, 0f);
        PITCH_RATE.setFloat(car, 0f);
        ROLL_RATE.setFloat(car, 0f);
        VX.setFloat(car, vx);
        VY.setFloat(car, vy);
        VZ.setFloat(car, vz);
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) < .01f; }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Field field(String name) {
        try {
            Field result = Simulation.Car.class.getDeclaredField(name);
            result.setAccessible(true);
            return result;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static final class Result {
        int events, detached;
        float front, rear, doors, wheel, roof, health, peak;
        boolean finite;
    }
}
