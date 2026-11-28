package com.impactvalley.mobile;

/** Wet-highway speed, gap, and braking checks without Android dependencies. */
public final class TrafficPlannerWeatherTest {
    private static final float DT = 1f / 60f;

    public static void main(String[] args) {
        wetRoadReducesCruiseAndClampsInputs();
        wetRoadKeepsMoreFollowingSpace();
        wetRoadBoundsEmergencyBraking();
        wetQueueRemainsSeparatedAndFinite();
        localRoadCarsSlowAndFollowEarlierInRain();
        localRoadStopsWithinAvailableGrip();
        System.out.println("Traffic planner weather tests passed");
    }

    private static void wetRoadReducesCruiseAndClampsInputs() {
        float dry = soloCruise(0f);
        float wet = soloCruise(1f);
        check(dry > 26f && dry < 28f, "dry cruise changed: " + dry);
        check(wet > 20f && wet < 22f, "wet cruise is not sensible: " + wet);
        check(wet < dry - 5f, "wet car should cruise slower than dry car");
        near(soloCruise(-4f), dry, .0001f, "negative wetness clamps dry");
        near(soloCruise(Float.NaN), dry, .0001f, "NaN wetness remains finite");
        near(soloCruise(Float.POSITIVE_INFINITY), dry, .0001f,
                "infinite wetness remains finite");
        near(soloCruise(4f), wet, .0001f, "wetness above one clamps fully wet");
    }

    private static float soloCruise(float wetness) {
        TrafficPlanner planner = new TrafficPlanner(1);
        planner.configure(0, 8.5f, 2000f, -1, 1, 3);
        planner.setWetAsphalt(wetness);
        for (int tick = 0; tick < 1200; tick++)
            planner.step(DT, 1000f, planner.vehicles[0].z, 0f, 0f);
        return planner.vehicles[0].forwardSpeed();
    }

    private static void wetRoadKeepsMoreFollowingSpace() {
        float dryGap = followingGap(0f);
        float wetGap = followingGap(1f);
        check(dryGap > 8f && dryGap < 65f, "dry setup did not follow: " + dryGap);
        check(wetGap > dryGap + 8f,
                "wet headway should preserve more room: dry=" + dryGap
                        + " wet=" + wetGap);
    }

    private static float followingGap(float wetness) {
        TrafficPlanner planner = new TrafficPlanner(2);
        planner.configure(0, 8.5f, 1700f, -1, 1, 3);
        planner.configure(1, 8.5f, 1780f, -1, 1, 3);
        planner.setWetAsphalt(wetness);
        planner.vehicles[0].vz = -15f;
        planner.vehicles[1].vz = -24f;
        for (int tick = 0; tick < 1800; tick++) {
            // The imported leader keeps a fixed speed while the follower plans.
            planner.vehicles[0].vz = -15f;
            planner.step(DT, 1000f, planner.vehicles[0].z, 0f, 0f);
            TrafficPlanner.Vehicle lead = planner.vehicles[0];
            TrafficPlanner.Vehicle follower = planner.vehicles[1];
            check(Float.isFinite(lead.z) && Float.isFinite(follower.z),
                    "following position must stay finite");
            check(follower.z - lead.z > 5f,
                    "following car touched its leader at tick " + tick);
        }
        return planner.vehicles[1].z - planner.vehicles[0].z;
    }

    private static void wetRoadBoundsEmergencyBraking() {
        TrafficPlanner wet = new TrafficPlanner(1);
        wet.configure(0, 3f, 400f, -1, 0, 3);
        wet.vehicles[0].vz = -26f;
        wet.setWetAsphalt(1f);
        wet.step(DT, 3f, 390f, 0f, 0f);
        float deceleration = (26f - wet.vehicles[0].forwardSpeed()) / DT;
        near(deceleration, 12f * .65f, .001f,
                "wet emergency braking stays within available grip");

        TrafficPlanner dry = new TrafficPlanner(1);
        dry.configure(0, 3f, 400f, -1, 0, 3);
        dry.vehicles[0].vz = -26f;
        dry.step(DT, 3f, 390f, 0f, 0f);
        check(dry.vehicles[0].forwardSpeed() < wet.vehicles[0].forwardSpeed(),
                "wet car cannot have dry emergency deceleration");
    }

    private static void wetQueueRemainsSeparatedAndFinite() {
        TrafficPlanner planner = new TrafficPlanner(7);
        planner.setWetAsphalt(1f);
        for (int i = 0; i < planner.vehicles.length; i++) {
            planner.configure(i, 8.5f, 3000f + i * 55f, -1, 1, i);
            planner.vehicles[i].vz = -23f;
        }
        planner.vehicles[0].damage = 1f;
        planner.vehicles[0].vz = -7f;
        float closest = Float.POSITIVE_INFINITY;
        for (int tick = 0; tick < 1800; tick++) {
            planner.step(DT, 1000f, planner.vehicles[0].z, 0f, 0f);
            for (int i = 0; i < planner.vehicles.length; i++) {
                TrafficPlanner.Vehicle car = planner.vehicles[i];
                check(Float.isFinite(car.x) && Float.isFinite(car.z)
                                && Float.isFinite(car.vx) && Float.isFinite(car.vz)
                                && Float.isFinite(car.speedKmh),
                        "wet queue generated a non-finite state at tick " + tick);
                if (i == 0) continue;
                float gap = car.z - planner.vehicles[i - 1].z;
                closest = Math.min(closest, gap);
                check(gap > 4.8f,
                        "wet queue bodies overlapped at tick " + tick + ": " + gap);
            }
        }
        check(closest < 55f, "wet queue did not exercise following");
    }

    private static void localRoadCarsSlowAndFollowEarlierInRain() {
        float dryCruise = TrafficPlanner.localRoadCruise(14f, 0f);
        float wetCruise = TrafficPlanner.localRoadCruise(14f, 1f);
        near(dryCruise, 14f, .0001f, "local dry service-road speed");
        check(wetCruise < 11f && wetCruise > 10f,
                "local service-road speed should fall in rain: " + wetCruise);
        float dryFollow = TrafficPlanner.localRoadFollowingSpeed(
                dryCruise, 18f, 10f, 7f, 0f);
        float wetFollow = TrafficPlanner.localRoadFollowingSpeed(
                wetCruise, 18f, 10f, 7f, 1f);
        check(wetFollow < dryFollow - 3f,
                "wet local car should leave a longer moving gap: dry="
                        + dryFollow + " wet=" + wetFollow);
        check(TrafficPlanner.localRoadBrake(1f) < TrafficPlanner.localRoadBrake(0f),
                "wet local car should have less braking grip");
        check(TrafficPlanner.localRoadAcceleration(1f)
                        < TrafficPlanner.localRoadAcceleration(0f),
                "wet local car should accelerate more gently");
        near(TrafficPlanner.localRoadCruise(14f, Float.NaN), dryCruise, .0001f,
                "invalid wetness defaults to dry local behavior");
        near(TrafficPlanner.localRoadCruise(14f, 2f), wetCruise, .0001f,
                "local wetness clamps at fully wet");
        near(TrafficPlanner.localRoadFollowingSpeed(14f, Float.NaN,
                Float.NaN, Float.NaN, 1f), 14f, .0001f,
                "invalid follower measurements remain finite");
    }

    private static void localRoadStopsWithinAvailableGrip() {
        float dryGap = stoppedLeadGap(0f);
        float wetGap = stoppedLeadGap(1f);
        check(dryGap > 4.9f && dryGap < 7f,
                "dry local car should stop at a body-length gap: " + dryGap);
        check(wetGap > dryGap + .6f,
                "wet local car should stop farther back: dry=" + dryGap
                        + " wet=" + wetGap);
    }

    private static float stoppedLeadGap(float wetness) {
        float speed = TrafficPlanner.localRoadCruise(14f, wetness);
        float gap = 50f;
        float brake = TrafficPlanner.localRoadBrake(wetness);
        float acceleration = TrafficPlanner.localRoadAcceleration(wetness);
        for (int tick = 0; tick < 60 * 15; tick++) {
            float wanted = TrafficPlanner.localRoadFollowingSpeed(
                    TrafficPlanner.localRoadCruise(14f, wetness),
                    gap, speed, 0f, wetness);
            speed += Math.max(-brake * DT, Math.min(acceleration * DT,
                    wanted - speed));
            gap -= speed * DT;
            check(gap > 4.85f,
                    "local car reached a stopped lead at tick " + tick
                            + " with wetness=" + wetness + " gap=" + gap);
        }
        return gap;
    }

    private static void near(float actual, float expected, float tolerance,
                             String message) {
        check(Float.isFinite(actual) && Math.abs(actual - expected) <= tolerance,
                message + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
