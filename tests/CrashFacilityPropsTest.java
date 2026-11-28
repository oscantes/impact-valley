package com.impactvalley.mobile;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Cones can be pushed and the short barriers only fracture under a real impact. */
public final class CrashFacilityPropsTest {
    private static final float STEP = 1f / 120f;
    private static final Field CAR_VZ = field(Simulation.Car.class, "vz");
    private static final Field TRAFFIC_VZ = field(Simulation.TrafficCar.class, "vz");
    private static final Method TRAFFIC_CONTACT = trafficContact();

    public static void main(String[] args) throws ReflectiveOperationException {
        facilityPlacement();
        playerPushesCone();
        gentleBarrierTouchStaysIntact();
        hardPlayerContactFracturesBarrier();
        hardTrafficContactFracturesBarrier();
        replayAndResetPreserveNewProps();
        System.out.println("Crash facility prop tests passed");
    }

    private static void facilityPlacement() {
        new Simulation();
        int cones = 0, barriers = 0;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind == Simulation.Obstacle.CONE) {
                if (obstacle.z < 0f) cones++;
                check(obstacle.width == .42f && obstacle.depth == .42f
                                && obstacle.height == .76f,
                        "cone collision dimensions differ from rendered cone");
            } else if (obstacle.kind == Simulation.Obstacle.BREAKABLE_BARRIER) {
                barriers++;
                check(obstacle.width == 2.4f && obstacle.depth == .55f
                                && obstacle.height == .82f,
                        "short barrier collision dimensions differ from rendered barrier");
            } else continue;
            check(!(Math.abs(obstacle.x) < 11f && obstacle.z > -100f
                            && obstacle.z < 100f),
                    "new prop blocks the AI highway lanes");
            check(Math.abs(obstacle.z + 20f) > 9f,
                    "new prop blocks the facility AI crossing");
        }
        check(cones == 4 && barriers == 2,
                "expected four facility cones and two short barriers");
    }

    private static void playerPushesCone() throws ReflectiveOperationException {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle cone = obstacle(Simulation.Obstacle.CONE, 11.5f);
        cone.active = true;
        startPlayer(simulation, cone.x, cone.z + 3.4f, 11f);
        float startZ = cone.z, peakSpeed = 0f;
        for (int tick = 0; tick < 180; tick++) {
            simulation.step(STEP, null);
            peakSpeed = Math.max(peakSpeed, (float) Math.hypot(cone.vx, cone.vz));
        }
        System.out.printf("facility cone: peak=%.2f m/s travel=%.2f m carVz=%.2f%n",
                peakSpeed, cone.z - startZ, CAR_VZ.getFloat(simulation.car));
        check(peakSpeed > 2f && cone.z < startZ - .25f,
                "player collision did not move the traffic cone");
        check(peakSpeed <= 35.01f && Float.isFinite(cone.z),
                "light cone gained an unbounded impact speed");
    }

    private static void gentleBarrierTouchStaysIntact()
            throws ReflectiveOperationException {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle barrier = obstacle(Simulation.Obstacle.BREAKABLE_BARRIER, 14f);
        barrier.active = true;
        startPlayer(simulation, barrier.x, barrier.z + 3.15f, 2.4f);
        float initialIntegrity = barrier.integrity;
        for (int tick = 0; tick < 90; tick++) simulation.step(STEP, null);
        System.out.printf("gentle short barrier: active=%s integrity=%.2f carZ=%.2f%n",
                barrier.active, barrier.integrity, simulation.car.z);
        check(barrier.active && barrier.integrity >= initialIntegrity - .01f,
                "gentle contact fractured or weakened the short barrier");
        check(simulation.car.z > barrier.z + barrier.depth * .5f + 2.15f,
                "gentle contact passed through an intact barrier");
    }

    private static void hardPlayerContactFracturesBarrier()
            throws ReflectiveOperationException {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle barrier = obstacle(Simulation.Obstacle.BREAKABLE_BARRIER, 14f);
        barrier.active = true;
        startPlayer(simulation, barrier.x, barrier.z + 4.5f, 14f);
        int contactTick = -1;
        for (int tick = 0; tick < 100; tick++) {
            simulation.step(STEP, null);
            if (!barrier.active) {
                contactTick = tick;
                break;
            }
        }
        System.out.printf("hard short barrier: fractureTick=%d integrity=%.2f carZ=%.2f%n",
                contactTick, barrier.integrity, simulation.car.z);
        check(contactTick >= 0 && barrier.integrity == 0f,
                "hard player collision did not fracture the barrier");
        check(Float.isFinite(simulation.car.z) && CAR_VZ.getFloat(simulation.car) < -2f,
                "fracture stopped or destabilized the player car");
    }

    private static void hardTrafficContactFracturesBarrier()
            throws ReflectiveOperationException {
        Simulation simulation = preparedSimulation();
        Simulation.Obstacle barrier = obstacle(Simulation.Obstacle.BREAKABLE_BARRIER, 14f);
        Simulation.TrafficCar traffic = simulation.trafficCars[22];
        barrier.active = true;
        traffic.active = true;
        traffic.x = barrier.x;
        traffic.z = barrier.z + 2.3f;
        traffic.y = Simulation.terrainHeight(traffic.x, traffic.z) + 1.075f;
        traffic.yaw = 0f;
        TRAFFIC_VZ.setFloat(traffic, -12f);
        TRAFFIC_CONTACT.invoke(simulation, traffic, barrier);
        check(!barrier.active && barrier.integrity == 0f,
                "hard AI collision did not fracture the barrier");
        check(traffic.z < barrier.z + 2.7f,
                "fractured barrier still teleported AI back to its near face");
    }

    private static void replayAndResetPreserveNewProps() {
        Simulation simulation = new Simulation();
        int coneIndex = index(Simulation.Obstacle.CONE, -25.2f);
        int barrierIndex = index(Simulation.Obstacle.BREAKABLE_BARRIER, 14f);
        Simulation.Obstacle cone = Simulation.OBSTACLES[coneIndex];
        Simulation.Obstacle barrier = Simulation.OBSTACLES[barrierIndex];
        float startX = cone.x;
        ReplayBuffer replay = new ReplayBuffer(simulation, 2, 60);
        ReplayBuffer.Frame frame = replay.newFrame();
        replay.record(simulation, 0f);
        cone.x += 1.5f;
        barrier.active = false;
        replay.record(simulation, 1f / 60f);
        check(replay.beginPlayback(), "new props were not recorded");
        replay.seek(1f / 60f);
        check(replay.sample(frame), "new prop replay frame was unavailable");
        check(frame.obstacleCount == Simulation.OBSTACLES.length,
                "replay dropped new obstacle slots");
        check(Math.abs(frame.obstacleX[coneIndex] - cone.x) < .001f
                        && !frame.obstacleActive[barrierIndex],
                "replay missed moved cone or fractured barrier");
        replay.endPlayback();
        simulation.reset();
        check(cone.active && barrier.active && barrier.integrity == 1f
                        && Math.abs(cone.x - startX) < .001f,
                "reset did not restore facility props");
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

    private static void startPlayer(Simulation simulation, float x, float z, float speed)
            throws ReflectiveOperationException {
        simulation.car.x = x;
        simulation.car.z = z;
        simulation.car.y = Simulation.terrainHeight(x, z) + 1.075f;
        simulation.car.yaw = 0f;
        CAR_VZ.setFloat(simulation.car, -speed);
    }

    private static Simulation.Obstacle obstacle(int kind, float x) {
        return Simulation.OBSTACLES[index(kind, x)];
    }

    private static int index(int kind, float x) {
        for (int i = 0; i < Simulation.OBSTACLES.length; i++) {
            Simulation.Obstacle obstacle = Simulation.OBSTACLES[i];
            if (obstacle.kind == kind && Math.abs(obstacle.x - x) < .01f) return i;
        }
        throw new AssertionError("Missing facility obstacle " + kind + " at " + x);
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field result = owner.getDeclaredField(name);
            result.setAccessible(true);
            return result;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static Method trafficContact() {
        try {
            Method result = Simulation.class.getDeclaredMethod("collideTrafficObstacle",
                    Simulation.TrafficCar.class, Simulation.Obstacle.class);
            result.setAccessible(true);
            return result;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
