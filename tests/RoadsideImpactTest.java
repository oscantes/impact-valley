package com.impactvalley.mobile;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Roadside fixtures have collision bodies, yield to impacts, and reset. */
public final class RoadsideImpactTest {
    private static final float STEP = 1f / 60f;
    private static final Field CAR_VX = field(Simulation.Car.class, "vx");
    private static final Field TRAFFIC_VX = field(Simulation.TrafficCar.class, "vx");
    private static final Method COLLIDE = collisionMethod();
    private static final Method TRAFFIC_COLLIDE = trafficCollisionMethod();

    public static void main(String[] args) throws Exception {
        placementLeavesTheHighwayOpen();
        gentleContactsStayIntact();
        fastContactsBreakAndDamageTheCar();
        aiContactsBreakTheSameFixtures();
        resetRestoresBrokenFixtures();
        slalomConesHaveCollisionBodies();
        System.out.println("Roadside impact tests passed");
    }

    private static void placementLeavesTheHighwayOpen() {
        new Simulation();
        int[] counts = new int[4];
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            int slot = fixtureSlot(obstacle.kind);
            if (slot < 0) continue;
            counts[slot]++;
            float clearToAsphalt = Math.abs(obstacle.x) - obstacle.width * .5f
                    - Simulation.highwayHalfWidth(obstacle.z);
            check(clearToAsphalt >= 3f,
                    "roadside fixture reaches the highway: kind=" + obstacle.kind
                            + " z=" + obstacle.z + " clearance=" + clearToAsphalt);
            for (int xStep = -1; xStep <= 1; xStep++) {
                for (int zStep = -1; zStep <= 1; zStep++) {
                    float sampleX = obstacle.x + xStep * obstacle.width * .5f;
                    float sampleZ = obstacle.z + zStep * obstacle.depth * .5f;
                    float clearToAnyRoad = RoadNetwork.roadEdgeDistance(sampleX, sampleZ);
                    check(clearToAnyRoad >= .5f,
                            "roadside fixture reaches another road: kind=" + obstacle.kind
                                    + " x=" + sampleX + " z=" + sampleZ
                                    + " clearance=" + clearToAnyRoad);
                }
            }
            check(obstacle.z < -200f || obstacle.z > 200f,
                    "fixture blocks the main junction or crash facility");
        }
        for (int kind = 0; kind < counts.length; kind++)
            check(counts[kind] >= 8, "expected multiple physical fixtures of kind " + kind);
    }

    private static void gentleContactsStayIntact() throws Exception {
        for (int kind : fixtureKinds()) {
            Simulation simulation = isolatedSimulation();
            Simulation.Obstacle target = firstFixture(kind);
            target.active = true;
            float side = Math.signum(target.x);
            simulation.car.x = target.x - side;
            simulation.car.z = target.z;
            simulation.car.y = Simulation.terrainHeight(
                    simulation.car.x, simulation.car.z) + 1.075f;
            simulation.car.yaw = 0f;
            CAR_VX.setFloat(simulation.car, side * 2f);
            COLLIDE.invoke(simulation, target);
            check(target.active && target.integrity == 1f,
                    "gentle contact damaged fixture kind " + kind);
            check(Float.isFinite(simulation.car.x),
                    "gentle contact destabilized the car at fixture kind " + kind);
        }
    }

    private static void fastContactsBreakAndDamageTheCar() throws Exception {
        for (int kind : fixtureKinds()) {
            Simulation simulation = isolatedSimulation();
            Simulation.Obstacle target = firstFixture(kind);
            target.active = true;
            float side = Math.signum(target.x);
            Simulation.Car car = simulation.car;
            car.x = target.x - side * 4.6f;
            car.z = target.z;
            car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
            car.yaw = side * (float) (Math.PI / 2);
            CAR_VX.setFloat(car, side * 38f);
            float initialDamage = bodyDamage(car);
            int contactTick = -1;
            for (int tick = 0; tick < 35; tick++) {
                simulation.step(STEP, null);
                if (!target.active) {
                    contactTick = tick;
                    break;
                }
            }
            System.out.printf("roadside kind=%d breakTick=%d integrity=%.2f damage=%.3f%n",
                    kind, contactTick, target.integrity, bodyDamage(car) - initialDamage);
            check(contactTick >= 0 && target.integrity == 0f,
                    "fast car did not break fixture kind " + kind);
            check(bodyDamage(car) > initialDamage,
                    "fixture kind " + kind + " broke without car damage");
            check(Float.isFinite(car.x) && Float.isFinite(car.y)
                            && Float.isFinite(car.z) && Float.isFinite(CAR_VX.getFloat(car)),
                    "fixture kind " + kind + " made the car state nonfinite");
        }
    }

    private static void resetRestoresBrokenFixtures() {
        Simulation simulation = new Simulation();
        Simulation.Obstacle target = firstFixture(Simulation.Obstacle.ROAD_SIGN);
        float x = target.x, z = target.z;
        target.x += 2f;
        target.z -= 3f;
        target.integrity = 0f;
        target.active = false;
        simulation.reset();
        check(target.active && target.integrity == 1f
                        && target.x == x && target.z == z,
                "reset did not restore a broken roadside sign");
    }

    private static void aiContactsBreakTheSameFixtures() throws Exception {
        for (int kind : fixtureKinds()) {
            Simulation simulation = isolatedSimulation();
            Simulation.Obstacle target = firstFixture(kind);
            target.active = true;
            Simulation.TrafficCar traffic = simulation.trafficCars[0];
            float side = Math.signum(target.x);
            traffic.active = true;
            traffic.x = target.x - side;
            traffic.z = target.z;
            traffic.y = Simulation.terrainHeight(traffic.x, traffic.z) + 1.075f;
            traffic.yaw = 0f;
            TRAFFIC_VX.setFloat(traffic, side * 38f);
            TRAFFIC_COLLIDE.invoke(simulation, traffic, target);
            check(!target.active && target.integrity == 0f,
                    "AI impact did not break fixture kind " + kind);
            check(Float.isFinite(traffic.x) && Float.isFinite(traffic.z),
                    "AI fixture impact made traffic position nonfinite");
        }
    }

    private static void slalomConesHaveCollisionBodies() {
        new Simulation();
        int found = 0;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind != Simulation.Obstacle.CONE) continue;
            for (int gate = 0; gate < HandlingTestArea.SLALOM_GATE_COUNT; gate++) {
                if (Math.abs(obstacle.x - HandlingTestArea.slalomConeX(gate)) < .001f
                        && Math.abs(obstacle.z - HandlingTestArea.slalomGateZ(gate)) < .001f) {
                    found++;
                    check(obstacle.active && obstacle.width > 0f && obstacle.height > 0f,
                            "slalom cone has no active collision body");
                }
            }
        }
        check(found == HandlingTestArea.SLALOM_GATE_COUNT,
                "some slalom cones lack collision bodies");
    }

    private static Simulation isolatedSimulation() {
        Simulation simulation = new Simulation();
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) obstacle.active = false;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        return simulation;
    }

    private static Simulation.Obstacle firstFixture(int kind) {
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES)
            if (obstacle.kind == kind) return obstacle;
        throw new AssertionError("No fixture with kind " + kind);
    }

    private static int[] fixtureKinds() {
        return new int[]{Simulation.Obstacle.ROAD_SIGN, Simulation.Obstacle.WOOD_FENCE,
                Simulation.Obstacle.LIGHT_POLE, Simulation.Obstacle.GUARDRAIL};
    }

    private static int fixtureSlot(int kind) {
        int[] kinds = fixtureKinds();
        for (int slot = 0; slot < kinds.length; slot++)
            if (kinds[slot] == kind) return slot;
        return -1;
    }

    private static float bodyDamage(Simulation.Car car) {
        return car.frontBumperDamage + car.rearBumperDamage + car.hoodDamage
                + car.trunkDamage + car.leftDoorDamage + car.rightDoorDamage
                + car.roofDamage;
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static Method collisionMethod() {
        try {
            Method method = Simulation.class.getDeclaredMethod("collideObstacle",
                    Simulation.Obstacle.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static Method trafficCollisionMethod() {
        try {
            Method method = Simulation.class.getDeclaredMethod("collideTrafficObstacle",
                    Simulation.TrafficCar.class, Simulation.Obstacle.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
