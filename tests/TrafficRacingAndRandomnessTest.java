package com.impactvalley.mobile;

import java.lang.reflect.Field;

/** Verifies randomized traffic variety, fast drivers, and highway racing logic. */
public final class TrafficRacingAndRandomnessTest {
    private static final float DT = 1f / 60f;

    public static void main(String[] args) throws ReflectiveOperationException {
        randomizesAppearanceSpeedAndPersonalities();
        racerChallengesFastPlayerAndOvertakesSafely();
        aiRacersDuelEachOtherAndWeaveTraffic();
        casualTrafficEvadesWrongWayOncomingCar();
        casualTrafficYieldsPassingLaneToFastApproacher();
        highwayAiGivesLateralCushionToCloseSideCar();
        racerDraftsAndSlingshotsPastFastRival();
        remotePeerAwarenessAndAiDamageSync();
        circuitAiRespectsSideBySideAndBrakingEnvelope();
        randomizedLongHighwayRunStaysSafeAndVariesRecycledCars();
        System.out.println("Traffic racing and randomness tests passed");
    }

    private static void randomizesAppearanceSpeedAndPersonalities() {
        Simulation simA = new Simulation();
        simA.car.x = 3f;
        simA.car.z = -900f;
        simA.car.y = Simulation.terrainHeight(3f, -900f) + 1.075f;
        simA.randomizeTraffic(424242L);

        Simulation simSame = new Simulation();
        simSame.car.x = 3f;
        simSame.car.z = -900f;
        simSame.car.y = Simulation.terrainHeight(3f, -900f) + 1.075f;
        simSame.randomizeTraffic(424242L);

        Simulation simB = new Simulation();
        simB.car.x = 3f;
        simB.car.z = -900f;
        simB.car.y = Simulation.terrainHeight(3f, -900f) + 1.075f;
        simB.randomizeTraffic(999111L);

        int southRacers = 0, northRacers = 0;
        int paintDiffs = 0, speedDiffs = 0, styleDiffs = 0;
        float minInitSpeed = Float.POSITIVE_INFINITY;
        float maxInitSpeed = 0f;
        for (int i = 0; i < simA.trafficCars.length; i++) {
            Simulation.TrafficCar a = simA.trafficCars[i];
            Simulation.TrafficCar same = simSame.trafficCars[i];
            Simulation.TrafficCar b = simB.trafficCars[i];
            check(a.x == same.x && a.z == same.z && a.paintIndex == same.paintIndex
                            && a.racer == same.racer && a.speedKmh == same.speedKmh,
                    "equal seeds must reproduce randomized traffic state at car " + i);
            if (a.paintIndex != b.paintIndex) paintDiffs++;
            if (i < 20) {
                TrafficPlanner.Vehicle va = simA.trafficPlanner().vehicles[i];
                TrafficPlanner.Vehicle vb = simB.trafficPlanner().vehicles[i];
                if (va.driverStyle != vb.driverStyle || Math.abs(va.speedFactor - vb.speedFactor) > .02f)
                    styleDiffs++;
                if (Math.abs(a.speedKmh - b.speedKmh) > 1.5f) speedDiffs++;
                if (a.racer) {
                    if (i < 10) southRacers++;
                    else northRacers++;
                }
                minInitSpeed = Math.min(minInitSpeed, a.speedKmh);
                maxInitSpeed = Math.max(maxInitSpeed, a.speedKmh);
            }
        }
        check(southRacers >= 1 && northRacers >= 1,
                "each highway direction should have at least one racer: "
                        + southRacers + "/" + northRacers);
        check(paintDiffs >= 12,
                "different seeds should randomize traffic models and colors: " + paintDiffs);
        check(styleDiffs >= 10 && speedDiffs >= 10,
                "different seeds should randomize driver speeds/personalities: "
                        + styleDiffs + "/" + speedDiffs);
        check(maxInitSpeed > 90f && maxInitSpeed - minInitSpeed > 25f,
                "randomized highway traffic should start rolling with varied speeds: "
                        + minInitSpeed + ".." + maxInitSpeed + " km/h");
    }

    private static void racerChallengesFastPlayerAndOvertakesSafely() {
        TrafficPlanner planner = new TrafficPlanner(2);
        // Car 0: street racer approaching from behind on the inner lane.
        planner.configure(0, 3f, 1200f, -1, 0, 3);
        planner.configurePersonality(0, 0, 3, 1.32f, true,
                TrafficPlanner.paintIndexFor(2, 1));
        planner.setInitialSpeed(0, 32f);
        // Car 1: slow commuter ahead in the inner lane.
        planner.configure(1, 3f, 1110f, -1, 0, 0);
        planner.setInitialSpeed(1, 18.5f);

        float playerX = 8.5f;
        float playerZ = 1170f;
        float playerVz = -37.5f; // 135 km/h southbound alongside/ahead
        boolean engaged = false;
        boolean overtookSlow = false;
        float peakSpeedKmh = 0f;
        for (int tick = 0; tick < 60 * 12; tick++) {
            playerZ += playerVz * DT;
            planner.step(DT, playerX, playerZ, 0f, playerVz);
            TrafficPlanner.Vehicle racer = planner.vehicles[0];
            TrafficPlanner.Vehicle slow = planner.vehicles[1];
            if (racer.racing) engaged = true;
            peakSpeedKmh = Math.max(peakSpeedKmh, racer.speedKmh);
            if (racer.z < slow.z - 6f) overtookSlow = true;
            if (Math.abs(racer.x - slow.x) < 2.1f) {
                check(Math.abs(racer.z - slow.z) > 4.8f,
                        "racing car must keep safe gap around slow traffic");
            }
            if (Math.abs(racer.x - playerX) < 2.1f) {
                check(Math.abs(racer.z - playerZ) > 4.8f,
                        "racing car must keep safe gap around the player");
            }
        }
        check(engaged, "highway racer should engage when a fast player pulls nearby");
        check(peakSpeedKmh > 145f,
                "engaged racer should accelerate past standard highway cruise: " + peakSpeedKmh);
        check(overtookSlow,
                "racer should weave into the open lane to overtake slow traffic");

        // Move the player far away and verify racing state disengages cleanly.
        for (int tick = 0; tick < 60 * 5; tick++) {
            planner.step(DT, 8.5f, planner.vehicles[0].z + 300f, 0f, 0f);
        }
        check(!planner.vehicles[0].racing,
                "racer should disengage once no rival remains in range");
    }

    private static void aiRacersDuelEachOtherAndWeaveTraffic() {
        TrafficPlanner planner = new TrafficPlanner(3);
        planner.configure(0, 3f, 1400f, -1, 0, 3);
        planner.configurePersonality(0, 0, 3, 1.30f, true,
                TrafficPlanner.paintIndexFor(2, 0));
        planner.setInitialSpeed(0, 33f);

        planner.configure(1, 8.5f, 1370f, -1, 1, 3);
        planner.configurePersonality(1, 1, 3, 1.26f, true,
                TrafficPlanner.paintIndexFor(2, 2));
        planner.setInitialSpeed(1, 32f);

        // Slow commuter ahead in the outer lane to force an active weave.
        planner.configure(2, 8.5f, 1295f, -1, 1, 0);
        planner.setInitialSpeed(2, 18.5f);

        boolean bothEngaged = false;
        float peak0 = 0f, peak1 = 0f;
        boolean racer1PassedSlow = false;
        for (int tick = 0; tick < 60 * 10; tick++) {
            // Keep player parked off the road nearby so cars do not recycle.
            float focusZ = (planner.vehicles[0].z + planner.vehicles[1].z) * .5f;
            planner.step(DT, 40f, focusZ, 0f, 0f);
            TrafficPlanner.Vehicle r0 = planner.vehicles[0];
            TrafficPlanner.Vehicle r1 = planner.vehicles[1];
            TrafficPlanner.Vehicle slow = planner.vehicles[2];
            if (r0.racing && r1.racing) bothEngaged = true;
            peak0 = Math.max(peak0, r0.speedKmh);
            peak1 = Math.max(peak1, r1.speedKmh);
            if (r1.z < slow.z - 6f) racer1PassedSlow = true;
            for (int i = 0; i < 3; i++) {
                for (int j = i + 1; j < 3; j++) {
                    TrafficPlanner.Vehicle a = planner.vehicles[i];
                    TrafficPlanner.Vehicle b = planner.vehicles[j];
                    if (Math.abs(a.x - b.x) < 2.1f) {
                        check(Math.abs(a.z - b.z) > 4.8f,
                                "AI pack racers collided at tick " + tick);
                    }
                }
            }
        }
        check(bothEngaged, "two nearby highway racers should engage in an AI race");
        check(peak0 > 138f && peak1 > 138f,
                "AI pack racers should reach high race pace: " + peak0 + " / " + peak1);
        check(racer1PassedSlow,
                "outer-lane AI racer should switch lanes to overtake slow traffic");
    }

    private static void casualTrafficEvadesWrongWayOncomingCar() {
        TrafficPlanner planner = new TrafficPlanner(1);
        planner.configure(0, 3f, 620f, -1, 0, 1);
        planner.setInitialSpeed(0, 22f);

        float playerX = 3f;
        float playerZ = 520f;
        float playerVz = 34f; // Wrong-way head-on toward southbound AI!
        boolean sawEvade = false;
        boolean dodged = false;
        for (int tick = 0; tick < 60 * 3; tick++) {
            playerZ += playerVz * DT;
            planner.step(DT, playerX, playerZ, 0f, playerVz);
            TrafficPlanner.Vehicle v = planner.vehicles[0];
            if (v.evading) sawEvade = true;
            if (v.x > 6.2f) dodged = true;
            if (Math.abs(v.z - playerZ) < 4.5f) {
                check(Math.abs(v.x - playerX) > 2.2f,
                        "casual car must dodge clear of a wrong-way oncoming car: x=" + v.x);
            }
        }
        check(sawEvade && dodged,
                "casual AI should immediately evade a wrong-way oncoming vehicle");
    }

    private static void casualTrafficYieldsPassingLaneToFastApproacher() {
        TrafficPlanner planner = new TrafficPlanner(1);
        planner.configure(0, 8.5f, 700f, -1, 1, 0);
        planner.setInitialSpeed(0, 18.5f);

        float playerX = 8.5f;
        float playerZ = 752f;
        float playerVz = -40f; // Fast player closing rapidly from behind in outer lane
        boolean yielded = false;
        for (int tick = 0; tick < 60 * 4; tick++) {
            playerZ += playerVz * DT;
            planner.step(DT, playerX, playerZ, 0f, playerVz);
            if (planner.vehicles[0].x < 5.2f) yielded = true;
        }
        check(yielded,
                "casual car in passing lane should check mirrors and move over for a fast approacher: x="
                        + planner.vehicles[0].x);
    }

    private static void highwayAiGivesLateralCushionToCloseSideCar() {
        TrafficPlanner planner = new TrafficPlanner(1);
        planner.configure(0, 3f, 700f, -1, 0, 1);
        planner.setInitialSpeed(0, 21f);

        float playerZ = 700f;
        for (int tick = 0; tick < 60 * 2; tick++) {
            playerZ -= 21f * DT;
            // Player drifting uncomfortably close on the outer flank of inner-lane AI.
            planner.step(DT, 5.45f, playerZ, -0.8f, -21f);
        }
        check(planner.vehicles[0].x < 2.75f && planner.vehicles[0].x >= 1.9f,
                "AI should nudge smoothly away from a side-by-side car encroaching on its lane: x="
                        + planner.vehicles[0].x);
    }

    private static void racerDraftsAndSlingshotsPastFastRival() {
        TrafficPlanner planner = new TrafficPlanner(2);
        planner.configure(0, 3f, 1300f, -1, 0, 3);
        planner.configurePersonality(0, 0, 3, 1.30f, true,
                TrafficPlanner.paintIndexFor(2, 1));
        planner.setInitialSpeed(0, 34f);

        planner.configure(1, 3f, 1278f, -1, 0, 3);
        planner.configurePersonality(1, 0, 3, 1.24f, false,
                TrafficPlanner.paintIndexFor(0, 2));
        planner.setInitialSpeed(1, 33f);

        boolean pulledOut = false;
        boolean overtook = false;
        for (int tick = 0; tick < 60 * 8; tick++) {
            float focusZ = planner.vehicles[0].z;
            planner.step(DT, 40f, focusZ, 0f, 0f);
            TrafficPlanner.Vehicle racer = planner.vehicles[0];
            TrafficPlanner.Vehicle rival = planner.vehicles[1];
            if (racer.x > 6.0f) pulledOut = true;
            if (racer.z < rival.z - 5f) overtook = true;
            if (Math.abs(racer.x - rival.x) < 2.1f) {
                check(Math.abs(racer.z - rival.z) > 4.8f,
                        "slingshot overtake collided with rival");
            }
        }
        check(pulledOut && overtook,
                "racer should draft behind a fast rival and slingshot cleanly into the open lane");
    }

    private static void remotePeerAwarenessAndAiDamageSync() {
        Simulation sim = new Simulation();
        // Park local player far from the test collision.
        sim.car.x = 0f;
        sim.car.z = 1200f;
        sim.car.y = Simulation.terrainHeight(0f, 1200f) + 1.075f;
        for (Simulation.TrafficCar t : sim.trafficCars) t.active = false;

        Simulation.TrafficCar target = sim.trafficCars[0];
        target.active = true;
        target.x = 3f;
        target.z = 1150f;
        target.y = Simulation.terrainHeight(3f, 1150f) + 1.075f;
        target.yaw = 0f;
        target.damage = 0f;

        RemotePlayer peer = sim.remotePlayers[0];
        peer.applyNetworkState("peer-1", "Guest",
                3f, target.y, 1153.2f,
                0f, 0f, -24f,
                0f, 0f, 0f,
                0f, 86.4f,
                0, 1, 0, 0f, false, false);

        for (int tick = 0; tick < 12; tick++) {
            sim.step(DT, null);
        }
        check(target.damage > 0.08f,
                "host must apply collision damage when a remote multiplayer peer hits an AI car: "
                        + target.damage);

        float[] packed = new float[26 * Simulation.TRAFFIC_NET_STRIDE];
        int count = sim.packActiveTrafficState(packed);
        check(count >= 1, "active damaged AI car should pack for host broadcast");
        int meta = Math.round(packed[0]);
        int dmgQ = (meta >>> 16) & 0xf;
        check(dmgQ > 0, "packed multiplayer traffic metadata must carry synced AI damage");
    }

    private static void circuitAiRespectsSideBySideAndBrakingEnvelope() {
        int prevMap = RoadNetwork.activeMap();
        try {
            RoadNetwork.setActiveMap(RoadNetwork.MAP_NURBURGRING_GP);
            Simulation sim = new Simulation();
            sim.configureTraffic(Simulation.TRAFFIC_DENSITY_NORMAL,
                    Simulation.TRAFFIC_MODE_FAST, 123456L);
            // Park player off the racing line on the main straight and run 20 s of race-pace laps.
            NurburgringGpTrack.Query q = new NurburgringGpTrack.Query();
            float[] sample = new float[6];
            NurburgringGpTrack.sampleAlong(120f, 5.2f, sample);
            sim.car.x = sample[0];
            sim.car.z = sample[1];
            sim.car.y = sample[2] + 1.075f;
            sim.car.yaw = sample[3];
            int active = 0;
            for (Simulation.TrafficCar t : sim.trafficCars) if (t.active) active++;
            check(active >= 6, "circuit race mode should spawn active AI racers: " + active);
            float maxDamage = 0f;
            for (int tick = 0; tick < 60 * 20; tick++) {
                sim.step(DT, null);
                if (tick % 15 != 0) continue;
                for (Simulation.TrafficCar t : sim.trafficCars) {
                    if (!t.active) continue;
                    check(Float.isFinite(t.x) && Float.isFinite(t.y)
                                    && Float.isFinite(t.z) && Float.isFinite(t.speedKmh),
                            "circuit AI must remain finite");
                    NurburgringGpTrack.query(t.x, t.z, q);
                    check(q.nearTrack, "circuit AI must stay on track/corridor");
                    maxDamage = Math.max(maxDamage, t.damage);
                }
            }
            check(maxDamage < 0.25f,
                    "circuit race AI should brake and overtake cleanly without wrecking: maxDamage="
                            + maxDamage);
        } finally {
            RoadNetwork.setActiveMap(prevMap);
        }
    }

    private static void randomizedLongHighwayRunStaysSafeAndVariesRecycledCars()
            throws ReflectiveOperationException {
        runLongRandomizedDrive(false, 771234L);
        runLongRandomizedDrive(true, 882345L);
    }

    private static void runLongRandomizedDrive(boolean wet, long seed)
            throws ReflectiveOperationException {
        Simulation simulation = new Simulation();
        Field carVx = Simulation.Car.class.getDeclaredField("vx");
        Field carVz = Simulation.Car.class.getDeclaredField("vz");
        carVx.setAccessible(true);
        carVz.setAccessible(true);
        simulation.car.x = 11.4f;
        simulation.car.z = 900f;
        simulation.car.y = Simulation.terrainHeight(11.4f, 900f) + 1.075f;
        if (wet) simulation.weather.step(340f);
        simulation.randomizeTraffic(seed);

        int[] initialPaint = new int[20];
        for (int i = 0; i < 20; i++) initialPaint[i] = simulation.trafficCars[i].paintIndex;

        float slowestSeen = Float.POSITIVE_INFINITY;
        float fastestSeen = 0f;
        int paintChangesOnRecycle = 0;
        boolean[] paintChanged = new boolean[20];
        int racingSamples = 0;
        float minSameLaneGap = Float.POSITIVE_INFINITY;

        // Drive along the highway shoulder at ~128 km/h to exercise recycling and racing
        // without intentionally ramming traffic.
        float playerVz = -35.5f;
        for (int tick = 0; tick < 60 * 90; tick++) {
            simulation.car.x = 11.4f;
            simulation.car.z += playerVz * DT;
            simulation.car.y = Simulation.terrainHeight(simulation.car.x, simulation.car.z) + 1.075f;
            carVx.setFloat(simulation.car, 0f);
            carVz.setFloat(simulation.car, playerVz);
            simulation.car.speedKmh = Math.abs(playerVz) * 3.6f;
            simulation.step(DT, null);

            if (tick % 6 != 0) continue;
            for (int i = 0; i < 20; i++) {
                Simulation.TrafficCar car = simulation.trafficCars[i];
                check(car.active && Float.isFinite(car.x) && Float.isFinite(car.z)
                                && Float.isFinite(car.speedKmh),
                        "randomized highway car became invalid: " + i);
                float pavement = RoadNetwork.highwayHalfWidth(car.z) - Math.abs(car.x) - 1.05f;
                check(pavement > -.15f,
                        "randomized highway car left pavement: " + i + " at z=" + car.z + " x=" + car.x);
                if (Math.abs(car.z) > TrafficPlanner.MERGE_START + 60f) {
                    if (car.speedKmh > 15f) slowestSeen = Math.min(slowestSeen, car.speedKmh);
                    fastestSeen = Math.max(fastestSeen, car.speedKmh);
                }
                if (car.racing) racingSamples++;
                if (!paintChanged[i] && car.paintIndex != initialPaint[i]) {
                    paintChanged[i] = true;
                    paintChangesOnRecycle++;
                }
                for (int j = i + 1; j < 20; j++) {
                    Simulation.TrafficCar other = simulation.trafficCars[j];
                    if ((i < 10) != (j < 10) || Math.abs(car.x - other.x) > 2.05f) continue;
                    float gap = Math.abs(car.z - other.z);
                    minSameLaneGap = Math.min(minSameLaneGap, gap);
                    check(gap > 4.6f,
                            "randomized highway cars overlapped in lane: " + i + "/" + j
                                    + " gap=" + gap + " tick=" + tick);
                }
            }
        }
        System.out.printf("randomized %s run: speed=%.1f..%.1f km/h racingSamples=%d "
                        + "paintChanges=%d minGap=%.2f m%n",
                wet ? "wet" : "dry", slowestSeen, fastestSeen, racingSamples,
                paintChangesOnRecycle, minSameLaneGap);
        check(paintChangesOnRecycle >= 6,
                "recycled highway cars should change models/colors over a long drive: "
                        + paintChangesOnRecycle);
        if (!wet) {
            check(fastestSeen > 125f && slowestSeen < 82f,
                    "dry randomized highway should show wide speed variety: "
                            + slowestSeen + ".." + fastestSeen);
            check(racingSamples > 0,
                    "fast highway drive should trigger at least one racer engagement");
        } else {
            check(fastestSeen > 95f && fastestSeen < 145f,
                    "wet randomized highway should stay faster than commuters yet rain-limited: "
                            + fastestSeen);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
