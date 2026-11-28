package com.impactvalley.mobile;

/** Fixed-step traffic regression tests, runnable without the Android SDK. */
public final class TrafficPlannerTest {
    private static final float DT = 1f / 60f;

    public static void main(String[] args) {
        holdsFollowingGapsThroughTheMerge();
        queuesBehindSuddenlySlowTraffic();
        mergesOnlyWhenTheDestinationHasRoom();
        waitsForFastTrafficClosingFromBehind();
        yieldsToAStoppedPlayer();
        watchesForAPlayerCrossingItsTargetLane();
        recyclesForAnEndlessHighwayRun();
        recoversFromAnImportedCollision();
        populatesHighwayAndLocalRoads();
        separatesLongAIBodiesAfterContact();
        System.out.println("Traffic planner tests passed");
    }

    private static void queuesBehindSuddenlySlowTraffic() {
        TrafficPlanner planner = new TrafficPlanner(4);
        for (int i = 0; i < 4; i++) {
            planner.configure(i, 3f, 380f + i * 18f, -1, 0, 3);
            planner.vehicles[i].vz = -26f;
        }
        planner.vehicles[0].damage = 1f;
        planner.vehicles[0].vz = -7f;
        float minimumGap = Float.POSITIVE_INFINITY;
        for (int tick = 0; tick < 60 * 18; tick++) {
            planner.step(DT, 0f, 0f, 0f, 0f);
            for (int i = 1; i < 4; i++) {
                TrafficPlanner.Vehicle follower = planner.vehicles[i];
                TrafficPlanner.Vehicle lead = planner.vehicles[i - 1];
                if (Math.abs(follower.x - lead.x) > 2.05f) continue;
                float gap = Math.abs(follower.z - lead.z);
                minimumGap = Math.min(minimumGap, gap);
                check(gap > 4.8f,
                        "a fast follower must brake for suddenly slow traffic: " + gap
                                + " at " + tick + " for " + i);
            }
        }
        check(minimumGap < 18f,
                "damaged-leader test must force a real following queue");
    }

    private static void holdsFollowingGapsThroughTheMerge() {
        TrafficPlanner planner = new TrafficPlanner(24);
        for (int i = 0; i < 24; i++) {
            int direction = i < 12 ? -1 : 1;
            int local = i % 12;
            int lane = local & 1;
            float x = -direction * (lane == 0
                    ? TrafficPlanner.INNER_LANE : TrafficPlanner.OUTER_LANE);
            float z = direction < 0 ? 470f - local * 57f
                    : -470f + local * 57f;
            planner.configure(i, x, z, direction, lane, i);
        }
        float smallestGap = Float.POSITIVE_INFINITY;
        for (int step = 0; step < 60 * 75; step++) {
            planner.step(DT, 0f, 0f, 0f, 0f);
            if (step % 5 != 0) continue;
            for (int i = 0; i < planner.vehicles.length; i++) {
                TrafficPlanner.Vehicle a = planner.vehicles[i];
                checkFinite(a);
                check(a.x * a.direction < -1.8f,
                        "a highway car must stay on its carriageway");
                for (int j = i + 1; j < planner.vehicles.length; j++) {
                    TrafficPlanner.Vehicle b = planner.vehicles[j];
                    if (a.direction != b.direction || !a.active || !b.active
                            || Math.abs(a.x - b.x) > 2.05f) continue;
                    float gap = Math.abs(a.z - b.z);
                    smallestGap = Math.min(smallestGap, gap);
                    check(gap > 4.8f, "same-lane cars must not stack up");
                }
            }
        }
        check(smallestGap < 60f,
                "test must exercise following rather than only distant cars");
    }

    private static void mergesOnlyWhenTheDestinationHasRoom() {
        TrafficPlanner planner = new TrafficPlanner(3);
        planner.configure(0, 8.5f, 238f, -1, 1, 2);
        planner.configure(1, 3f, 237f, -1, 0, 0);
        planner.configure(2, 3f, 210f, -1, 0, 1);
        planner.vehicles[0].vz = -19f;
        planner.vehicles[1].vz = -18f;
        planner.vehicles[2].vz = -19f;
        for (int i = 0; i < 30; i++) planner.step(DT, 0f, 0f, 0f, 0f);
        check(planner.vehicles[0].x > 7.2f,
                "merging car must wait while an inner-lane car is beside it");

        boolean merged = false;
        for (int i = 0; i < 60 * 12; i++) {
            planner.step(DT, 0f, 0f, 0f, 0f);
            TrafficPlanner.Vehicle outer = planner.vehicles[0];
            if (outer.x < 4.2f) merged = true;
            for (int j = 1; j < 3; j++) {
                TrafficPlanner.Vehicle inner = planner.vehicles[j];
                if (Math.abs(inner.x - outer.x) < 2.1f)
                    check(Math.abs(inner.z - outer.z) > 4.8f,
                            "merge must preserve a car-length gap");
            }
        }
        check(merged, "outer traffic should eventually merge into a safe gap");
    }

    private static void waitsForFastTrafficClosingFromBehind() {
        TrafficPlanner planner = new TrafficPlanner(3);
        planner.configure(0, 3f, 320f, -1, 0, 2);
        planner.configure(1, 3f, 300f, -1, 0, 0);
        planner.configure(2, 8.5f, 370f, -1, 1, 3);
        planner.vehicles[0].vz = -8f;
        planner.vehicles[1].vz = -8f;
        planner.vehicles[2].vz = -27f;

        planner.step(DT, 0f, 0f, 0f, 0f);
        check(planner.vehicles[0].targetLaneX == 3f,
                "a slower car must not enter a lane that fast traffic will reach before the crossing finishes");

        // The faster car has an unobstructed outer lane and should pass while
        // the first car follows its inner-lane leader.
        boolean overtook = false;
        for (int tick = 0; tick < 60 * 5; tick++) {
            planner.step(DT, 0f, 0f, 0f, 0f);
            TrafficPlanner.Vehicle changer = planner.vehicles[0];
            TrafficPlanner.Vehicle fast = planner.vehicles[2];
            if ((fast.z - changer.z) * changer.direction > 0f) overtook = true;
            if (Math.abs(fast.z - changer.z) < 5f) {
                check(Math.abs(fast.x - changer.x) > 2.1f,
                        "the passing car needs a full body width of lateral clearance");
            }
        }
        check(overtook, "the fast outer-lane car should have room to pass");

        TrafficPlanner crossingWindow = new TrafficPlanner(3);
        crossingWindow.configure(0, 3f, 320f, -1, 0, 2);
        crossingWindow.configure(1, 3f, 300f, -1, 0, 0);
        crossingWindow.configure(2, 8.5f, 400f, -1, 1, 3);
        crossingWindow.vehicles[0].vz = 0f;
        crossingWindow.vehicles[1].vz = -8f;
        crossingWindow.vehicles[2].vz = -40f;
        crossingWindow.step(DT, 0f, 0f, 0f, 0f);
        check(crossingWindow.vehicles[0].targetLaneX == 3f,
                "a car that crosses the entire merge window before the lane change ends must still block it");
    }

    private static void yieldsToAStoppedPlayer() {
        TrafficPlanner planner = new TrafficPlanner(2);
        planner.configure(0, 3f, 390f, -1, 0, 3);
        planner.configure(1, 8.5f, 355f, -1, 1, 0);
        planner.vehicles[0].vz = -25f;
        planner.vehicles[1].vz = -18f;
        float playerZ = 310f;
        float closest = Float.POSITIVE_INFINITY;
        boolean changedLane = false;
        for (int i = 0; i < 60 * 10; i++) {
            planner.step(DT, 3f, playerZ, 0f, 0f);
            TrafficPlanner.Vehicle follower = planner.vehicles[0];
            if (Math.abs(follower.x - 3f) < 2.5f && follower.z >= playerZ)
                closest = Math.min(closest, follower.z - playerZ);
            if (Math.abs(follower.z - playerZ) < 4.6f)
                check(Math.abs(follower.x - 3f) > 2.4f,
                        "traffic passing the player needs lateral clearance");
            if (follower.x > 6f) changedLane = true;
        }
        check(closest > 4.5f,
                "traffic in the player's lane must brake before contact: " + closest);
        check(changedLane || planner.vehicles[0].forwardSpeed() < 1f,
                "traffic should change lane or stop for the player");
    }

    private static void watchesForAPlayerCrossingItsTargetLane() {
        TrafficPlanner crossing = new TrafficPlanner(2);
        TrafficPlanner clear = new TrafficPlanner(2);
        for (TrafficPlanner planner : new TrafficPlanner[]{crossing, clear}) {
            planner.configure(0, 3f, 320f, -1, 0, 3);
            planner.configure(1, 3f, 300f, -1, 0, 0);
            planner.vehicles[0].vz = -24f;
            planner.vehicles[1].vz = -10f;
        }
        crossing.step(DT, 0f, 315f, 6f, 0f);
        clear.step(DT, 0f, 315f, 0f, 0f);
        check(crossing.vehicles[0].targetLaneX == 3f,
                "a player moving into the outer lane should block a lane change");
        check(clear.vehicles[0].targetLaneX == 8.5f,
                "the same lane change should proceed when the target lane is clear");
    }

    private static void recyclesForAnEndlessHighwayRun() {
        TrafficPlanner planner = new TrafficPlanner(20);
        for (int i = 0; i < planner.vehicles.length; i++) {
            int direction = i < 10 ? -1 : 1;
            int local = i % 10;
            int lane = local % 2;
            planner.configure(i, -direction * (lane == 0 ? 3f : 8.5f),
                    direction < 0 ? -400f + local * 79f
                            : 400f - local * 79f,
                    direction, lane, i);
        }
        float playerZ = 900f;
        int fewestNearby = Integer.MAX_VALUE;
        for (int i = 0; i < 60 * 95; i++) {
            playerZ -= 37f * DT;
            planner.step(DT, 0f, playerZ, 0f, -37f);
            if (i % 120 != 0) continue;
            int nearby = 0;
            for (TrafficPlanner.Vehicle v : planner.vehicles) {
                checkFinite(v);
                check(v.active, "every configured highway car remains active");
                if (Math.abs(v.z - playerZ) < TrafficPlanner.STREAM_RADIUS) nearby++;
            }
            fewestNearby = Math.min(fewestNearby, nearby);
        }
        check(fewestNearby >= 18,
                "recycled traffic must remain visible during a multi-kilometre run");
        int recycleCount = 0;
        for (TrafficPlanner.Vehicle v : planner.vehicles)
            recycleCount += v.recycleCount();
        check(recycleCount > 15, "long-drive test must actually recycle traffic");
    }

    private static void recoversFromAnImportedCollision() {
        TrafficPlanner planner = new TrafficPlanner(1);
        planner.configure(0, 3f, -260f, -1, 0, 1);
        planner.synchronize(0, 14f, -260f, Float.NaN, Float.NaN, 0.8f, true);
        planner.step(DT, 0f, 0f, 0f, 0f);
        TrafficPlanner.Vehicle car = planner.vehicles[0];
        checkFinite(car);
        check(car.x < 9.1f && car.x > 1.8f,
                "a collision-shoved car should steer back within the carriageway");
        for (int i = 0; i < 60 * 10; i++) planner.step(DT, 0f, 0f, 0f, 0f);
        check(car.forwardSpeed() > 5f,
                "damaged traffic should regain motion after a collision");
    }

    private static void populatesHighwayAndLocalRoads() {
        Simulation simulation = new Simulation();
        check(simulation.trafficCars.length == 26,
                "the expanded map should have 26 independently simulated AI cars");
        int southbound = 0, northbound = 0, highway = 0;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) {
            check(traffic.active, "every authored traffic car should spawn active");
            if (RoadNetwork.roadKind(traffic.x, traffic.z, traffic.y)
                    == RoadNetwork.HIGHWAY) {
                highway++;
                if (traffic.x > 0f) southbound++;
                else northbound++;
            }
        }
        check(highway == 20 && southbound == 10 && northbound == 10,
                "twenty highway cars should span both directions and both lanes");

        Simulation.TrafficCar service = simulation.trafficCars[22];
        Simulation.TrafficCar rest = simulation.trafficCars[23];
        Simulation.TrafficCar frontageNorth = simulation.trafficCars[24];
        Simulation.TrafficCar frontageSouth = simulation.trafficCars[25];
        check(RoadNetwork.roadKind(service.x, service.z, service.y)
                        == RoadNetwork.EAST_SERVICE,
                "a local car should start on the eastern service road");
        check(RoadNetwork.roadKind(rest.x, rest.z, rest.y)
                        == RoadNetwork.REST_AREA,
                "a local car should use the paved rest area");
        check(RoadNetwork.roadKind(frontageNorth.x, frontageNorth.z, frontageNorth.y)
                        == RoadNetwork.NORTH_FRONTAGE
                        && RoadNetwork.roadKind(frontageSouth.x, frontageSouth.z,
                        frontageSouth.y) == RoadNetwork.NORTH_FRONTAGE,
                "two local cars should start on the north frontage road");
        float serviceMinZ = service.z, serviceMaxZ = service.z;
        float restMinX = rest.x, restMaxX = rest.x;
        float restMinZ = rest.z, restMaxZ = rest.z;
        for (int tick = 0; tick < 60 * 65; tick++) {
            simulation.step(DT, null);
            if (tick % 30 != 0) continue;
            for (Simulation.TrafficCar traffic : simulation.trafficCars) {
                check(Float.isFinite(traffic.x) && Float.isFinite(traffic.y)
                                && Float.isFinite(traffic.z) && Float.isFinite(traffic.yaw)
                                && Float.isFinite(traffic.speedKmh),
                        "the denser physical traffic population must remain finite");
                check(traffic.active, "traffic should remain active during a local drive");
            }
            serviceMinZ = Math.min(serviceMinZ, service.z);
            serviceMaxZ = Math.max(serviceMaxZ, service.z);
            restMinX = Math.min(restMinX, rest.x);
            restMaxX = Math.max(restMaxX, rest.x);
            restMinZ = Math.min(restMinZ, rest.z);
            restMaxZ = Math.max(restMaxZ, rest.z);
            check(RoadNetwork.asphaltBlend(service.x, service.z) > .5f,
                    "service traffic should follow the paved service road");
            check(RoadNetwork.asphaltBlend(rest.x, rest.z) > .5f,
                    "rest traffic should remain on the paved lot");
        }
        check(serviceMaxZ - serviceMinZ > 220f,
                "service traffic should traverse a substantial part of the road");
        check(restMaxX - restMinX > 25f && restMaxZ - restMinZ > 16f,
                "rest traffic should traverse the parking circuit");
    }

    private static void separatesLongAIBodiesAfterContact() {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars)
            traffic.active = false;
        Simulation.TrafficCar lead = simulation.trafficCars[20];
        Simulation.TrafficCar follower = simulation.trafficCars[21];
        lead.active = follower.active = true;
        lead.x = follower.x = -29f;
        lead.z = -13f;
        follower.z = -17f;
        lead.y = follower.y = Simulation.terrainHeight(-29f, -17f) + 1.075f;
        lead.yaw = follower.yaw = 0f;
        simulation.step(DT, null);
        check(Math.abs(lead.z - follower.z) > 4.20f,
                "physical AI bodies must separate when their noses overlap");
    }

    private static void checkFinite(TrafficPlanner.Vehicle v) {
        check(Float.isFinite(v.x) && Float.isFinite(v.z)
                        && Float.isFinite(v.vx) && Float.isFinite(v.vz)
                        && Float.isFinite(v.yaw) && Float.isFinite(v.speedKmh),
                "traffic state must remain finite");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
