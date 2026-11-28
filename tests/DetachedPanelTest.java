package com.impactvalley.mobile;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Severe localized hits release the visible shell panels, including in replay. */
public final class DetachedPanelTest {
    private static final float STEP = 1f / 120f;
    private static final Method ADD_DAMAGE;
    private static final Field BODY_VX;
    private static final Field BODY_VZ;

    static {
        try {
            ADD_DAMAGE = Simulation.class.getDeclaredMethod("addDamage",
                    float.class, float.class, float.class, float.class,
                    float.class, float.class, float.class, float.class);
            ADD_DAMAGE.setAccessible(true);
            BODY_VX = Simulation.Car.class.getDeclaredField("vx");
            BODY_VZ = Simulation.Car.class.getDeclaredField("vz");
            BODY_VX.setAccessible(true);
            BODY_VZ.setAccessible(true);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    public static void main(String[] args) throws Exception {
        localizedThresholdsAndLaunchDirections();
        lowSpeedAndReinforcementKeepPanelsAttached();
        realObstacleStrikesReleasePanels();
        allPanelsLandAndRepairReattaches();
        uprightPanelsKeepTheirGroundClearance();
        pickupTailgateUsesItsOwnBodyPosition();
        replayPreservesAllFourPanels();
        inspectionReportsMissingPanels();
        System.out.println("Detached panel tests passed");
    }

    private static void localizedThresholdsAndLaunchDirections() throws Exception {
        Simulation sim = isolatedSimulation();
        sim.car.x = 10f;
        sim.car.yaw = (float) Math.PI * .5f;
        impact(sim, 0f, .10f, -1.80f, .35f, 17f);
        impact(sim, 0f, .10f, -1.80f, .35f, 17f);
        check(!sim.car.detachedParts[Simulation.PART_HOOD].active,
                "two front dents below the threshold retain the hood");
        impact(sim, .2f, .10f, -1.80f, .18f, 17f);
        Simulation.DetachedPart hood = sim.car.detachedParts[Simulation.PART_HOOD];
        check(hood.active && !sim.car.detachedParts[Simulation.PART_TRUNK].active,
                "front strikes release only the hood");
        near(hood.x, 11.72f, .04f, "hood begins at the rotated front deck");
        near(hood.z, 500f, .04f, "hood position rotates with the chassis");
        check(hood.vx > 0f, "hood departs forward along the rotated nose");
        float firstX = hood.x;
        impact(sim, -.3f, .10f, -1.80f, .30f, 20f);
        near(hood.x, firstX, .0001f, "a detached hood cannot respawn on later hits");

        impact(sim, 0f, .10f, 1.80f, .44f, 17f);
        check(!sim.car.detachedParts[Simulation.PART_TRUNK].active,
                "the first rear hit only dents the trunk");
        impact(sim, 0f, .10f, 1.80f, .44f, 17f);
        Simulation.DetachedPart trunk = sim.car.detachedParts[Simulation.PART_TRUNK];
        check(trunk.active, "cumulative rear damage releases the trunk");
        near(trunk.x, 8.28f, .05f, "trunk begins at the rotated rear deck");
        check(trunk.vx < 0f, "trunk departs toward the rotated tail");

        impact(sim, -.90f, .55f, 0f, .34f, 18f);
        impact(sim, -.90f, .55f, 0f, .34f, 18f);
        Simulation.DetachedPart left = sim.car.detachedParts[Simulation.PART_LEFT_DOOR];
        check(left.active && !sim.car.detachedParts[Simulation.PART_RIGHT_DOOR].active,
                "left side strikes do not release the right door");
        check(left.vz < 0f, "left door exits the rotated left side");
        impact(sim, .90f, .55f, 0f, .34f, 18f);
        impact(sim, .90f, .55f, 0f, .34f, 18f);
        Simulation.DetachedPart right = sim.car.detachedParts[Simulation.PART_RIGHT_DOOR];
        check(right.active && right.vz > 0f,
                "right door releases independently toward the opposite side");
        check(sim.car.detachedParts.length == ReplayBuffer.DETACHED_PART_COUNT,
                "physics and replay agree on the permanent debris slots");
    }

    private static void lowSpeedAndReinforcementKeepPanelsAttached() throws Exception {
        Simulation sim = isolatedSimulation();
        sim.car.hoodDamage = .74f;
        impact(sim, 0f, .10f, -1.80f, .20f, 6f);
        check(!sim.car.detachedParts[Simulation.PART_HOOD].active,
                "a parking-speed scrape cannot release an already bent hood");
        impact(sim, 0f, .10f, -1.80f, .17f, 13f);
        check(sim.car.detachedParts[Simulation.PART_HOOD].active,
                "a subsequent hard localized front hit can release it");

        Simulation stock = isolatedSimulation();
        Simulation reinforced = isolatedSimulation();
        reinforced.car.upgradeStructure = 5;
        impact(stock, -.9f, .55f, 0f, .70f, 20f);
        impact(reinforced, -.9f, .55f, 0f, .70f, 20f);
        check(stock.car.detachedParts[Simulation.PART_LEFT_DOOR].active,
                "a large side strike can release a stock door");
        check(!reinforced.car.detachedParts[Simulation.PART_LEFT_DOOR].active,
                "a reinforced shell withstands the same strike");
    }

    /** Covers the full contact solver, rather than invoking the damage hook. */
    private static void realObstacleStrikesReleasePanels() throws Exception {
        obstacleStrike("front wall", -34f, -60f, 0f, -36f,
                -34f, -72f, Simulation.PART_HOOD, true);
        obstacleStrike("rear wall", -34f, -84f, 0f, 36f,
                -34f, -72f, Simulation.PART_TRUNK, true);
        obstacleStrike("left barrier", -9f, -62f, -31f, 0f,
                -15f, -62f, Simulation.PART_LEFT_DOOR, true);
        obstacleStrike("right barrier", 9f, -62f, 31f, 0f,
                15f, -62f, Simulation.PART_RIGHT_DOOR, true);
        obstacleStrike("moderate front wall", -34f, -60f, 0f, -15f,
                -34f, -72f, Simulation.PART_HOOD, false);
    }

    private static void obstacleStrike(String name, float startX, float startZ,
                                       float vx, float vz, float obstacleX,
                                       float obstacleZ, int expectedPart,
                                       boolean shouldDetach) throws Exception {
        Simulation sim = new Simulation();
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        Simulation.Obstacle target = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            obstacle.active = false;
            if (Math.abs(obstacle.x - obstacleX) < .01f
                    && Math.abs(obstacle.z - obstacleZ) < .01f) target = obstacle;
        }
        check(target != null, name + " obstacle exists");
        target.active = true;
        sim.car.x = startX;
        sim.car.z = startZ;
        sim.car.y = Simulation.terrainHeight(startX, startZ) + 1.075f;
        BODY_VX.setFloat(sim.car, vx);
        BODY_VZ.setFloat(sim.car, vz);
        for (int frame = 0; frame < 120; frame++) {
            sim.step(1f / 60f, null);
            if (shouldDetach && sim.car.detachedParts[expectedPart].active) break;
        }
        check(!sim.car.damageEvents.isEmpty(), name + " registered no crash damage");
        check(sim.car.detachedParts[expectedPart].active == shouldDetach,
                name + " panel release mismatched crash severity; "
                        + "events=" + sim.car.damageEvents.size()
                        + ", hood=" + sim.car.hoodDamage
                        + ", trunk=" + sim.car.trunkDamage
                        + ", left=" + sim.car.leftDoorDamage
                        + ", right=" + sim.car.rightDoorDamage);
    }

    private static void allPanelsLandAndRepairReattaches() throws Exception {
        Simulation sim = isolatedSimulation();
        releaseAllPanels(sim);
        float[] initialX = new float[4];
        float[] initialZ = new float[4];
        for (int i = 0; i < 4; i++) {
            Simulation.DetachedPart part = sim.car.detachedParts[Simulation.PART_HOOD + i];
            initialX[i] = part.x;
            initialZ[i] = part.z;
        }
        for (int step = 0; step < 480; step++) sim.step(STEP, null);
        for (int i = 0; i < 4; i++) {
            Simulation.DetachedPart part = sim.car.detachedParts[Simulation.PART_HOOD + i];
            check(part.active && Float.isFinite(part.x) && Float.isFinite(part.y)
                            && Float.isFinite(part.z) && Float.isFinite(part.pitch),
                    "all four pieces stay finite through repeated road contact");
            check(Math.abs(part.x - initialX[i]) + Math.abs(part.z - initialZ[i]) > .4f,
                    "each panel carries away crash momentum");
            check(part.y >= RoadNetwork.drivingSurfaceHeight(part.x, part.z, part.y)
                            + .052f,
                    "thin panels do not sink through the road");
        }
        sim.repair();
        for (int i = Simulation.PART_HOOD; i <= Simulation.PART_RIGHT_DOOR; i++)
            check(!sim.car.detachedParts[i].active,
                    "repair reattaches every shell panel");
        check(sim.car.hoodDamage == 0f && sim.car.trunkDamage == 0f
                        && sim.car.leftDoorDamage == 0f && sim.car.rightDoorDamage == 0f,
                "repair resets the matching panel damage");
        releaseAllPanels(sim);
        check(sim.car.detachedParts[Simulation.PART_HOOD].active,
                "repaired panels can detach in a later crash");
        sim.reset();
        for (int i = Simulation.PART_HOOD; i <= Simulation.PART_RIGHT_DOOR; i++)
            check(!sim.car.detachedParts[i].active,
                    "reset restores every panel on the car");
    }

    private static void pickupTailgateUsesItsOwnBodyPosition() throws Exception {
        Simulation sim = isolatedSimulation();
        sim.selectVehicle(1);
        sim.car.z = 500f;
        sim.car.y = Simulation.terrainHeight(0f, 500f) + 1.075f;
        impact(sim, 0f, .10f, 2f, .45f, 19f);
        impact(sim, 0f, .10f, 2f, .45f, 19f);
        impact(sim, 0f, .10f, 2f, .45f, 19f);
        Simulation.DetachedPart tailgate = sim.car.detachedParts[Simulation.PART_TRUNK];
        check(tailgate.active, "the pickup can release its rear tailgate");
        near(tailgate.z, 502.56f, .04f,
                "pickup tailgate starts at its raised rear edge");
    }

    private static void uprightPanelsKeepTheirGroundClearance() throws Exception {
        Simulation sim = isolatedSimulation();
        impact(sim, -.9f, .55f, 0f, .70f, 19f);
        Simulation.DetachedPart door = sim.car.detachedParts[Simulation.PART_LEFT_DOOR];
        door.pitch = door.roll = door.pitchRate = door.rollRate = 0f;
        door.vx = door.vy = door.vz = 0f;
        door.y = RoadNetwork.drivingSurfaceHeight(door.x, door.z, door.y) + .01f;
        sim.step(STEP, null);
        check(door.y >= RoadNetwork.drivingSurfaceHeight(door.x, door.z, door.y) + .39f,
                "an upright detached door rests above the road by its half height");

        sim.selectVehicle(1);
        impact(sim, 0f, .10f, 2f, .45f, 19f);
        impact(sim, 0f, .10f, 2f, .45f, 19f);
        impact(sim, 0f, .10f, 2f, .45f, 19f);
        Simulation.DetachedPart tailgate = sim.car.detachedParts[Simulation.PART_TRUNK];
        tailgate.pitch = tailgate.roll = tailgate.pitchRate = tailgate.rollRate = 0f;
        tailgate.vx = tailgate.vy = tailgate.vz = 0f;
        tailgate.y = RoadNetwork.drivingSurfaceHeight(tailgate.x, tailgate.z,
                tailgate.y) + .01f;
        sim.step(STEP, null);
        check(tailgate.y >= RoadNetwork.drivingSurfaceHeight(tailgate.x, tailgate.z,
                        tailgate.y) + .40f,
                "an upright pickup tailgate does not pass through the road");
    }

    private static void replayPreservesAllFourPanels() throws Exception {
        Simulation sim = isolatedSimulation();
        ReplayBuffer replay = new ReplayBuffer(sim, 3, 2);
        ReplayBuffer.Frame frame = replay.newFrame();
        check(frame.detachedPartActive.length == 10 && frame.detachedPartPose.length == 60,
                "replay reserves storage for all ten physical pieces");
        replay.record(sim, 0f);
        releaseAllPanels(sim);
        replay.record(sim, .5f);
        float firstHoodZ = sim.car.detachedParts[Simulation.PART_HOOD].z;
        for (int step = 0; step < 60; step++) sim.step(STEP, null);
        replay.record(sim, .5f);
        float laterHoodZ = sim.car.detachedParts[Simulation.PART_HOOD].z;
        check(replay.beginPlayback(), "the panel crash has replay footage");
        replay.seek(.25f);
        replay.sample(frame);
        for (int i = Simulation.PART_HOOD; i <= Simulation.PART_RIGHT_DOOR; i++)
            check(!frame.detachedPartActive[i],
                    "shell panels appear at the captured impact boundary");
        replay.seek(.5f);
        replay.sample(frame);
        for (int i = Simulation.PART_HOOD; i <= Simulation.PART_RIGHT_DOOR; i++)
            check(frame.detachedPartActive[i],
                    "replay records each detached shell panel independently");
        replay.seek(.75f);
        replay.sample(frame);
        int hoodZ = Simulation.PART_HOOD * ReplayBuffer.DETACHED_PART_STRIDE + 2;
        near(frame.detachedPartPose[hoodZ], (firstHoodZ + laterHoodZ) * .5f,
                .01f, "the detached hood continues moving between replay frames");
        float liveZ = sim.car.detachedParts[Simulation.PART_HOOD].z;
        frame.detachedPartPose[hoodZ] = -999f;
        replay.sample(frame);
        near(sim.car.detachedParts[Simulation.PART_HOOD].z, liveZ, .0001f,
                "replay sampling does not alter the live hood");
        replay.endPlayback();
    }

    private static void inspectionReportsMissingPanels() {
        Simulation sim = isolatedSimulation();
        DamageReport report = new DamageReport();
        for (int i = Simulation.PART_HOOD; i <= Simulation.PART_RIGHT_DOOR; i++)
            sim.car.detachedParts[i].active = true;
        report.capture(sim.car);
        check(report.hoodDetached && report.trunkDetached
                        && report.leftDoorDetached && report.rightDoorDetached,
                "inspection identifies each missing body panel");
        for (int region = DamageReport.FRONT; region <= DamageReport.RIGHT_SIDE; region++)
            check(report.regionSeverity[region] >= .9f,
                    "missing body panels raise their local inspection severity");
        check(report.serviceClass == DamageReport.LIMITED,
                "a structurally intact car with missing panels still needs service");
        sim.repair();
        report.capture(sim.car);
        check(!report.hoodDetached && !report.trunkDetached
                        && !report.leftDoorDetached && !report.rightDoorDetached,
                "inspection clears all missing panel flags after repair");
    }

    private static Simulation isolatedSimulation() {
        Simulation sim = new Simulation();
        sim.car.z = 500f;
        sim.car.y = Simulation.terrainHeight(0f, 500f) + 1.075f;
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        return sim;
    }

    private static void releaseAllPanels(Simulation sim) throws Exception {
        impact(sim, 0f, .10f, -1.8f, .45f, 19f);
        impact(sim, 0f, .10f, -1.8f, .45f, 19f);
        impact(sim, 0f, .10f, 1.8f, .45f, 19f);
        impact(sim, 0f, .10f, 1.8f, .45f, 19f);
        impact(sim, -.9f, .55f, 0f, .35f, 19f);
        impact(sim, -.9f, .55f, 0f, .35f, 19f);
        impact(sim, .9f, .55f, 0f, .35f, 19f);
        impact(sim, .9f, .55f, 0f, .35f, 19f);
        for (int i = Simulation.PART_HOOD; i <= Simulation.PART_RIGHT_DOOR; i++)
            check(sim.car.detachedParts[i].active,
                    "test crash released every shell panel");
    }

    private static void impact(Simulation sim, float x, float y, float z,
                               float depth, float speed) throws Exception {
        ADD_DAMAGE.invoke(sim, x, y, z, 0f, y > .2f ? 0f : 1f,
                z < -1.15f ? 1f : z > 1.15f ? -1f : 0f, depth, speed);
    }

    private static void near(float actual, float expected, float tolerance, String message) {
        check(Math.abs(actual - expected) <= tolerance,
                message + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
