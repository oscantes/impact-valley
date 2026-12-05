package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** Deterministic integration checks for driving, traffic, upgrades, crashes, and repair. */
public final class SimulationSmokeTest {
    private static final float STEP = 1f / 60f;
    private static final float CRASH_WALL_X = -34f;
    private static final float CRASH_WALL_APPROACH_Z = -68.2f;

    public static void main(String[] args) throws Exception {
        drivesAndBrakes();
        carResetKeepsTheWeatherAndClock();
        shiftsIntoHigherForwardGears();
        highwayStaysOpenAndLevel();
        reversesAndRespondsToUnevenGround();
        trafficMovesAndCanBeHit();
        trafficSurvivesLongHighwayRun();
        carCrossesFiveKilometresOfStreamedHighway();
        vehicleChoicesDriveAndCrashDifferently();
        upgradesChangeDrivingAndDamage();
        turboSpoolsAndUpgradeLevelsClamp();
        crashLocationAndEnergyMatter();
        structuralCageKeepsDamageLocalAndStable();
        repairAndRepeatRemainStable();
        multiplayerRegionDamageAndHornBindingsWork();
        System.out.println("Simulation smoke tests passed");
    }

    private static void multiplayerRegionDamageAndHornBindingsWork() {
        ControlBindings bindings = new ControlBindings();
        check(ControlBindings.ACTION_COUNT >= 15, "ControlBindings should include ACT_HORN");
        check("KeyH".equals(bindings.keyCode(ControlBindings.ACT_HORN)),
                "ACT_HORN default key should be KeyH");
        check(bindings.gamepadButton(ControlBindings.ACT_HORN) == ControlBindings.GP_DPAD_RIGHT,
                "ACT_HORN default gamepad button should be GP_DPAD_RIGHT");

        Simulation simulation = new Simulation();
        check(simulation.packRegionDamage() == 0, "fresh car should have zero packed region damage");
        simulation.applyRemoteBump(0f, 14f, 18f);
        int packed = simulation.packRegionDamage();
        check(packed != 0, "remote impact should produce non-zero packed region damage");
        check(simulation.car.damageEventSeq > 0, "impact should increment damageEventSeq");

        RemotePlayer peer = new RemotePlayer();
        peer.applyNetworkState("p1", "Racer",
                5f, 1.1f, -8f, 0f, 0f, -12f,
                0f, 0f, 0f, 0.1f, 45f,
                2, 1, 1 << Simulation.PART_HOOD, 0.1f,
                false, true, true, true,
                4800f, 0.85f, 0.7f, 0.65f, 122f, packed, 3, 1);
        check(peer.hornActive && peer.engineRunning, "extended flags should unpack cleanly");
        check(peer.packedRegionDamage == (packed & 0x00ffffff), "packed region damage should round-trip");
        check(peer.pendingSparkBurst == 0f, "first packet should not fire false crash sparks");
        peer.applyNetworkState("p1", "Racer",
                5f, 1.1f, -10f, 0f, 0f, -8f,
                0f, 0f, 0f, 0.1f, 30f,
                2, 1, 1 << Simulation.PART_HOOD, 0.35f,
                true, true, false, true,
                3200f, 0.2f, 0.2f, 0.1f, 124f, packed, 3, 2);
        check(peer.pendingSparkBurst > 0.4f, "subsequent impactSeq jump should trigger remote sparks");
        peer.setChatBubble("3-honk roll race!");
        check("3-honk roll race!".equals(peer.chatBubbleText) && peer.chatBubbleSeconds > 4f,
                "chat bubble should attach to peer");
        peer.interpolate(5f);
        check(peer.chatBubbleSeconds == 0f && peer.chatBubbleText.isEmpty(),
                "chat bubble should expire cleanly");
    }

    private static void carResetKeepsTheWeatherAndClock() {
        Simulation simulation = new Simulation();
        simulation.weather.step(360f);
        float previousLight = simulation.weather.lightLevel();
        float previousRain = simulation.weather.rainIntensity();
        float previousWetness = simulation.weather.asphaltWetness();
        double previousTime = simulation.weather.elapsedSeconds();
        simulation.car.x = 14f;
        simulation.car.speedKmh = 80f;
        // Mutate a movable obstacle and an active traffic car to ensure resetCar() leaves the world alone.
        Simulation.Obstacle obstacle = Simulation.OBSTACLES[0];
        float savedObsX = obstacle.x + 3.5f;
        float savedObsIntegrity = 0.25f;
        obstacle.x = savedObsX;
        obstacle.integrity = savedObsIntegrity;
        Simulation.TrafficCar traffic = simulation.trafficCars[0];
        float savedTrafficX = traffic.x + 4.2f;
        float savedTrafficZ = traffic.z + 18.5f;
        traffic.x = savedTrafficX;
        traffic.z = savedTrafficZ;
        simulation.resetCar();
        check(simulation.weather.elapsedSeconds() == previousTime,
                "resetting the car must not restart the day-night clock");
        check(simulation.weather.lightLevel() == previousLight
                        && simulation.weather.rainIntensity() == previousRain
                        && simulation.weather.asphaltWetness() == previousWetness,
                "resetting the car must retain sky and road moisture");
        check(obstacle.x == savedObsX && obstacle.integrity == savedObsIntegrity,
                "resetting the car must not reset world obstacles");
        check(traffic.x == savedTrafficX && traffic.z == savedTrafficZ,
                "resetting the car must not reset AI traffic");
        check(simulation.car.x == 0f && simulation.car.speedKmh == 0f,
                "resetting the car still stops it at the start");
        simulation.reset();
        check(simulation.weather.elapsedSeconds() == 0.0
                        && simulation.weather.asphaltWetness() == 0f,
                "a new drive restarts its forecast and clock");
        check(obstacle.integrity == 1f,
                "a full simulation reset restores world obstacles");
    }

    private static void reversesAndRespondsToUnevenGround() {
        Simulation simulation = new Simulation();
        Simulation.Controls controls = new Simulation.Controls();
        controls.brake = 1f;
        for (int i = 0; i < 120; i++) simulation.step(STEP, controls);
        check(simulation.car.gear == -1, "brake at a stop should engage reverse");
        check(simulation.car.speedKmh < -2f, "reverse gear should move backward");

        simulation.reset();
        simulation.car.x = 34f;
        simulation.car.z = 9f;
        simulation.car.y = Simulation.terrainHeight(34f, 9f) + 1.075f;
        simulation.car.yaw = 0.45f;
        for (int i = 0; i < 80; i++) simulation.step(STEP, new Simulation.Controls());
        float min = 1f, max = 0f;
        for (float compression : simulation.car.suspension) {
            min = Math.min(min, compression);
            max = Math.max(max, compression);
        }
        check(max - min > 0.01f, "independent suspensions should react differently to uneven ground");
    }

    private static void drivesAndBrakes() {
        Simulation simulation = new Simulation();
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 180; i++) simulation.step(STEP, controls);
        check(simulation.car.z < 11f, "throttle should move the car forward");
        check(simulation.car.speedKmh > 8f, "throttle should produce road speed");
        float speed = simulation.car.speedKmh;
        controls.throttle = 0f;
        controls.brake = 1f;
        for (int i = 0; i < 90; i++) simulation.step(STEP, controls);
        check(Math.abs(simulation.car.speedKmh) < speed, "braking should reduce speed");
        for (float compression : simulation.car.suspension) {
            check(compression >= 0f && compression <= 1f, "wheel compression range");
        }
    }

    private static void shiftsIntoHigherForwardGears() {
        Simulation simulation = new Simulation();
        simulation.car.z = 75f;
        simulation.car.y = Simulation.terrainHeight(0f, 75f) + 1.075f;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        int highestGear = simulation.car.gear;
        for (int i = 0; i < 1200 && highestGear < 2; i++) {
            simulation.step(STEP, controls);
            highestGear = Math.max(highestGear, simulation.car.gear);
        }
        check(highestGear >= 2, "automatic transmission should engage a higher forward gear");
    }

    private static void highwayStaysOpenAndLevel() throws Exception {
        for (float z : new float[]{-1050f, -700f, -140f, -72f, 0f, 140f, 700f, 1050f}) {
            check(Math.abs(Simulation.terrainHeight(0f, z)) < 0.0001f,
                    "highway center should remain level over the full route");
            check(Math.abs(Simulation.terrainHeight(7f, z)) < 0.0001f,
                    "highway driving lane should remain paved over the full route");
        }
        check(Simulation.highwayHalfWidth(500f) > Simulation.highwayHalfWidth(0f),
                "long highway should widen beyond the test area");

        Simulation simulation = new Simulation();
        simulation.car.z = -64f;
        simulation.car.y = Simulation.terrainHeight(0f, -64f) + 1.075f;
        setPrivateFloat(simulation.car, "vz", -15f);
        for (int i = 0; i < 90; i++) simulation.step(STEP, null);
        check(simulation.car.z < -74f, "player should be able to drive through the old crash-wall site");
        check(simulation.car.damageEvents.isEmpty(), "highway center should have no hidden crash wall");
    }

    private static void trafficMovesAndCanBeHit() throws Exception {
        Simulation simulation = new Simulation();
        check(simulation.trafficCars.length >= 2, "map should start with several AI cars");
        float startingZ = simulation.trafficCars[0].z;
        for (int i = 0; i < 180; i++) simulation.step(STEP, null);
        check(Math.abs(simulation.trafficCars[0].z - startingZ) > 3f,
                "AI car should drive along its route without player input");
        for (Simulation.TrafficCar traffic : simulation.trafficCars) {
            check(traffic.active && Float.isFinite(traffic.x) && Float.isFinite(traffic.z),
                    "traffic should stay active and numerically stable");
        }

        simulation.reset();
        Simulation.TrafficCar target = simulation.trafficCars[0];
        simulation.car.x = target.x;
        simulation.car.z = target.z + 6f;
        simulation.car.y = Simulation.terrainHeight(simulation.car.x, simulation.car.z) + 1.075f;
        setPrivateFloat(simulation.car, "vz", -16f);
        for (int i = 0; i < 90 && simulation.car.damageEvents.isEmpty(); i++) {
            simulation.step(STEP, null);
        }
        check(!simulation.car.damageEvents.isEmpty(), "hitting an AI car should dent the player car");
        check(target.damage > 0f, "hitting an AI car should damage the AI car");
    }

    private static void trafficSurvivesLongHighwayRun() {
        Simulation simulation = new Simulation();
        check(simulation.trafficCars.length >= 10, "highway needs enough cars to keep traffic in view");
        simulation.car.z = 1100f;
        simulation.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        simulation.car.upgradeEngine = 5;
        simulation.car.upgradeTurbo = 5;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        int minimumNearby = Integer.MAX_VALUE;
        int steps = 0;
        while (1100f - simulation.car.z < 1100f && steps < 7200) {
            // Keep the test driver between the opposing traffic lanes. A
            // hands-off car drifts into a passing car under crosswind by 200 km/h.
            controls.steer = Math.max(-.12f, Math.min(.12f,
                    -simulation.car.x * .025f - simulation.car.yaw * .7f));
            simulation.step(STEP, controls);
            steps++;
            if (steps % 120 != 0) continue;
            check(Float.isFinite(simulation.car.x) && Float.isFinite(simulation.car.y)
                            && Float.isFinite(simulation.car.z) && Float.isFinite(simulation.car.yaw)
                            && Float.isFinite(simulation.car.speedKmh),
                    "player physics should stay finite during a long speed run");
            int nearby = 0;
            for (Simulation.TrafficCar traffic : simulation.trafficCars) {
                check(traffic.active && Float.isFinite(traffic.x) && Float.isFinite(traffic.y)
                                && Float.isFinite(traffic.z) && Float.isFinite(traffic.speedKmh),
                        "traffic should stay active and finite after recycling");
                if (Math.abs(traffic.z - simulation.car.z) < 430f) nearby++;
            }
            minimumNearby = Math.min(minimumNearby, nearby);
        }
        check(1100f - simulation.car.z >= 1100f,
                "player should complete a run longer than one kilometre");
        check(minimumNearby >= 8, "recycled traffic should remain near the player for the full run");
    }

    private static void carCrossesFiveKilometresOfStreamedHighway() {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.car.z = 5000f;
        simulation.car.y = Simulation.terrainHeight(0f, 5000f) + 1.075f;
        simulation.car.upgradeEngine = 5;
        simulation.car.upgradeTurbo = 5;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        int steps = 0;
        while (5000f - simulation.car.z < 5000f && steps < 24000) {
            // A tiny lane-centering correction counters deterministic wind drift.
            // The separate traffic test deliberately leaves collision handling active.
            controls.steer = Math.max(-.12f, Math.min(.12f,
                    -simulation.car.x * .025f - simulation.car.yaw * .7f));
            simulation.step(STEP, controls);
            steps++;
            if (steps % 120 == 0) {
                check(Float.isFinite(simulation.car.x) && Float.isFinite(simulation.car.z)
                                && Float.isFinite(simulation.car.speedKmh),
                        "far-highway vehicle state stays finite");
                check(Math.abs(simulation.car.x) < 12f,
                        "lane-centred car stays on the streamed highway");
            }
        }
        check(5000f - simulation.car.z >= 5000f,
                "player can cross five kilometres of streamed highway");
    }

    private static void vehicleChoicesDriveAndCrashDifferently() throws Exception {
        float[] distance = new float[3];
        float[] heading = new float[3];
        float[] dentDepth = new float[3];
        float[] crateSpeed = new float[3];
        for (int type = 0; type < 3; type++) {
            Simulation straight = new Simulation();
            straight.selectVehicle(type);
            for (Simulation.TrafficCar traffic : straight.trafficCars) traffic.active = false;
            straight.car.z = 700f;
            straight.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
            Simulation.Controls throttle = new Simulation.Controls();
            throttle.throttle = 1f;
            for (int i = 0; i < 180; i++) straight.step(STEP, throttle);
            distance[type] = 700f - straight.car.z;

            Simulation turn = new Simulation();
            turn.selectVehicle(type);
            for (Simulation.TrafficCar traffic : turn.trafficCars) traffic.active = false;
            turn.car.z = 700f;
            turn.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
            setPrivateFloat(turn.car, "vz", -14f);
            Simulation.Controls steer = new Simulation.Controls();
            steer.steer = 0.65f;
            for (int i = 0; i < 60; i++) turn.step(STEP, steer);
            heading[type] = Math.abs(turn.car.yaw);

            Simulation crash = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z,
                    0f, -17f, 0, type);
            check(!crash.car.damageEvents.isEmpty(), "each vehicle should deform in a wall crash");
            dentDepth[type] = crash.car.damageEvents.get(0).depth;
            crateSpeed[type] = crateSpeedAfterImpact(type);
        }
        check(distance[2] > distance[0] + 0.3f,
                "sports coupe should accelerate farther than sedan on the same straight");
        check(Math.abs(distance[1] - distance[0]) > 0.3f,
                "pickup and sedan should accelerate differently");
        check(heading[2] > heading[0] && heading[0] > heading[1],
                "coupe should turn more eagerly than sedan, with pickup turning least");
        check(dentDepth[1] < dentDepth[0] && dentDepth[0] < dentDepth[2],
                "pickup should crush less than sedan, while coupe crushes more");
        check(crateSpeed[1] > crateSpeed[2] + 0.1f,
                "heavier pickup should transfer more momentum to a movable crate than coupe");

        Simulation selection = new Simulation();
        selection.car.upgradeEngine = 4;
        selection.selectVehicle(2);
        check(selection.car.vehicleType == 2 && selection.car.upgradeEngine == 4,
                "garage vehicle selection should preserve purchased parts");
    }

    private static float crateSpeedAfterImpact(int vehicleType) throws Exception {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(vehicleType);
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.car.x = -22f;
        simulation.car.z = -60f;
        simulation.car.y = Simulation.terrainHeight(-22f, -60f) + 1.075f;
        setPrivateFloat(simulation.car, "vz", -12f);
        Simulation.Obstacle crate = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind == Simulation.Obstacle.CRATE
                    && Math.abs(obstacle.x + 22f) < 0.01f
                    && Math.abs(obstacle.z + 64f) < 0.01f) crate = obstacle;
        }
        check(crate != null, "movable crash crate should be on the test road");
        for (int i = 0; i < 30 && Math.abs(crate.vz) < 0.01f; i++) simulation.step(STEP, null);
        return Math.abs(crate.vz);
    }

    private static void upgradesChangeDrivingAndDamage() throws Exception {
        Simulation stock = new Simulation();
        Simulation upgraded = new Simulation();
        upgraded.car.upgradeEngine = 2;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 120; i++) {
            stock.step(STEP, controls);
            upgraded.step(STEP, controls);
        }
        check(upgraded.car.speedKmh > stock.car.speedKmh + 0.5f,
                "engine upgrade should increase acceleration");
        upgraded.reset();
        check(upgraded.car.upgradeEngine == 2, "garage upgrades should survive vehicle reset");

        Simulation stockCrash = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z, 0f, -17f);
        Simulation reinforcedCrash = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z, 0f, -17f, 5);
        check(!reinforcedCrash.car.damageEvents.isEmpty(), "reinforced car should still show damage");
        check(reinforcedCrash.car.damageEvents.get(0).depth < stockCrash.car.damageEvents.get(0).depth,
                "structure upgrade should reduce dent depth for the same crash");
    }

    private static void turboSpoolsAndUpgradeLevelsClamp() throws Exception {
        Simulation stock = new Simulation();
        Simulation stageOne = new Simulation();
        Simulation turbo = new Simulation();
        Simulation overLimit = new Simulation();
        // Compare powertrains on an empty straight; traffic has its own tests.
        for (Simulation.TrafficCar car : stock.trafficCars) car.active = false;
        for (Simulation.TrafficCar car : stageOne.trafficCars) car.active = false;
        for (Simulation.TrafficCar car : turbo.trafficCars) car.active = false;
        for (Simulation.TrafficCar car : overLimit.trafficCars) car.active = false;
        stock.car.z = stageOne.car.z = turbo.car.z = overLimit.car.z = 700f;
        stock.car.y = stageOne.car.y = turbo.car.y = overLimit.car.y
                = Simulation.terrainHeight(0f, 700f) + 1.075f;
        stageOne.car.upgradeTurbo = 1;
        turbo.car.upgradeTurbo = 5;
        overLimit.car.upgradeTurbo = 99;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 1200; i++) {
            stock.step(STEP, controls);
            stageOne.step(STEP, controls);
            turbo.step(STEP, controls);
            overLimit.step(STEP, controls);
        }
        check(stock.car.turboSpool < 0.001f,
                "a stock naturally aspirated car should produce no turbo boost");
        check(turbo.car.turboSpool > 0.1f, "turbo should build boost under sustained throttle");
        check(stageOne.car.z < stock.car.z && turbo.car.z < stageOne.car.z,
                "turbo stages should increase distance covered during the same acceleration run");
        check(turbo.car.speedKmh > stock.car.speedKmh + 0.5f,
                "stage-five turbo should increase sustained highway speed");
        check(Math.abs(turbo.car.speedKmh - overLimit.car.speedKmh) < 0.01f,
                "turbo levels above five should behave like stage five");
        controls.throttle = 0f;
        float charged = turbo.car.turboSpool;
        for (int i = 0; i < 90; i++) turbo.step(STEP, controls);
        check(turbo.car.turboSpool < charged * 0.5f,
                "turbo should shed boost promptly after throttle release");

        Simulation stageFiveCrash = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z, 0f, -17f, 5);
        Simulation overLimitCrash = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z, 0f, -17f, 99);
        check(!stageFiveCrash.car.damageEvents.isEmpty(), "stage-five crash should create visible damage");
        check(!overLimitCrash.car.damageEvents.isEmpty(), "over-limit stage crash should create visible damage");
        check(Math.abs(stageFiveCrash.car.damageEvents.get(0).depth
                - overLimitCrash.car.damageEvents.get(0).depth) < 0.0001f,
                "structure levels above five should behave like stage five");
    }

    private static void crashLocationAndEnergyMatter() throws Exception {
        Simulation low = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z, 0f, -6f);
        Simulation high = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z, 0f, -21f);
        check(!low.car.damageEvents.isEmpty(), "moderate frontal collision should dent body");
        check(!high.car.damageEvents.isEmpty(), "severe frontal collision should dent body");
        Simulation.DamageEvent lowDent = low.car.damageEvents.get(0);
        Simulation.DamageEvent highDent = high.car.damageEvents.get(0);
        check(lowDent.localZ < -1.0f, "front wall should damage front structure");
        check(highDent.depth > lowDent.depth, "more impact speed should create deeper deformation");
        check(high.car.engineHealth < low.car.engineHealth, "greater frontal crash should damage engine more");

        Simulation side = collisionAt(-12.7f, -62f, -15f, 0f);
        check(!side.car.damageEvents.isEmpty(), "side collision should dent body");
        check(side.car.damageEvents.get(0).localX < -0.55f, "left barrier should damage left side");
    }

    private static void structuralCageKeepsDamageLocalAndStable() throws Exception {
        Simulation frontal = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z, 0f, -17f);
        Simulation side = collisionAt(-12.7f, -62f, -15f, 0f);
        check(frontal.car.structuralNodes.length >= 100, "body should use a detailed structural cage");
        float front = 0f, rear = 0f, left = 0f, right = 0f;
        for (Simulation.StructuralNode node : frontal.car.structuralNodes) {
            float deformation = Math.abs(node.plasticX) + Math.abs(node.plasticY)
                    + Math.abs(node.plasticZ);
            if (node.restZ < -1f) front += deformation;
            if (node.restZ > 1f) rear += deformation;
        }
        for (Simulation.StructuralNode node : side.car.structuralNodes) {
            float deformation = Math.abs(node.plasticX) + Math.abs(node.plasticY)
                    + Math.abs(node.plasticZ);
            if (node.restX < -0.5f) left += deformation;
            if (node.restX > 0.5f) right += deformation;
        }
        check(front > rear * 3f + 0.01f, "frontal impact should mainly deform front nodes");
        check(left > right * 3f + 0.01f, "left-side impact should mainly deform left nodes");

        float[] frontSample = new float[3], rearSample = new float[3];
        frontal.car.sampleStructuralDisplacement(0f, 0f, -2f, frontSample, 0);
        frontal.car.sampleStructuralDisplacement(0f, 0f, 2f, rearSample, 0);
        check(vectorLength(frontSample) > vectorLength(rearSample) + 0.001f,
                "rendered front mesh should inherit more crash deformation than rear mesh");

        Simulation repeated = new Simulation();
        for (int cycle = 0; cycle < 8; cycle++) {
            repeated.car.x = CRASH_WALL_X;
            repeated.car.z = CRASH_WALL_APPROACH_Z;
            repeated.car.y = Simulation.terrainHeight(CRASH_WALL_X, CRASH_WALL_APPROACH_Z) + 1.075f;
            repeated.car.yaw = repeated.car.pitch = repeated.car.roll = 0f;
            setPrivateFloat(repeated.car, "vx", 0f);
            setPrivateFloat(repeated.car, "vz", -17f);
            for (int i = 0; i < 24; i++) repeated.step(STEP, null);
        }
        check(repeated.car.damageEvents.size() >= 4,
                "repeated impacts should accumulate visible body damage");
        for (Simulation.StructuralNode node : repeated.car.structuralNodes) {
            check(Float.isFinite(node.x) && Float.isFinite(node.y) && Float.isFinite(node.z)
                            && Float.isFinite(node.plasticX) && Float.isFinite(node.plasticY)
                            && Float.isFinite(node.plasticZ),
                    "structural cage should remain finite after repeated impacts");
            check(Math.abs(node.x - node.restX) < 3f && Math.abs(node.y - node.restY) < 3f
                            && Math.abs(node.z - node.restZ) < 3f,
                    "structural cage should not explode after repeated impacts");
        }
    }

    private static float vectorLength(float[] vector) {
        return (float) Math.sqrt(vector[0] * vector[0] + vector[1] * vector[1]
                + vector[2] * vector[2]);
    }

    private static Simulation collisionAt(float x, float z, float vx, float vz) throws Exception {
        return collisionAt(x, z, vx, vz, 0);
    }

    private static Simulation collisionAt(float x, float z, float vx, float vz,
                                          int structureLevel) throws Exception {
        return collisionAt(x, z, vx, vz, structureLevel, 0);
    }

    private static Simulation collisionAt(float x, float z, float vx, float vz,
                                          int structureLevel, int vehicleType) throws Exception {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(vehicleType);
        simulation.car.upgradeStructure = structureLevel;
        simulation.car.x = x;
        simulation.car.z = z;
        simulation.car.y = Simulation.terrainHeight(x, z) + 1.075f;
        setPrivateFloat(simulation.car, "vx", vx);
        setPrivateFloat(simulation.car, "vz", vz);
        Simulation.Controls controls = new Simulation.Controls();
        for (int i = 0; i < 24 && simulation.car.damageEvents.isEmpty(); i++) {
            simulation.step(STEP, controls);
        }
        return simulation;
    }

    private static void repairAndRepeatRemainStable() throws Exception {
        Simulation simulation = collisionAt(CRASH_WALL_X, CRASH_WALL_APPROACH_Z, 0f, -17f);
        check(!simulation.car.damageEvents.isEmpty(), "test setup should damage car");
        simulation.repair();
        check(simulation.car.damageEvents.isEmpty(), "repair should remove deformation events");
        check(simulation.car.engineHealth == 1f, "repair should restore engine");
        for (int cycle = 0; cycle < 5; cycle++) {
            simulation.reset();
            Simulation.Controls controls = new Simulation.Controls();
            controls.throttle = 1f;
            controls.steer = cycle % 2 == 0 ? 0.45f : -0.45f;
            for (int i = 0; i < 180; i++) simulation.step(STEP, controls);
            check(Float.isFinite(simulation.car.x) && Float.isFinite(simulation.car.y)
                    && Float.isFinite(simulation.car.z) && Float.isFinite(simulation.car.yaw),
                    "repeated play should remain numerically stable");
        }
    }

    private static void setPrivateFloat(Object target, String name, float value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.setFloat(target, value);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
