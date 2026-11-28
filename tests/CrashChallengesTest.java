package com.impactvalley.mobile;

/** Behavioral checks for the selectable proving-ground runs. */
public final class CrashChallengesTest {
    private static int assertions;

    public static void main(String[] args) {
        catalogAndReset();
        wallTestsMeasureFrontDamageAndSpeed();
        cleanHighwaySprintRequiresDistance();
        brakingRunMeasuresChassisMovement();
        bridgeAndParkingRequireCorrectPlace();
        gravelRouteRequiresTrailTravel();
        System.out.println("Crash challenge tests passed (" + assertions + " assertions)");
    }

    private static void catalogAndReset() {
        check(CrashChallenges.count() == 7, "Seven different runs are available");
        for (int i = 0; i < CrashChallenges.count(); i++) {
            CrashChallenges.Challenge c = CrashChallenges.challenge(i);
            check(c.name.length() > 3 && c.objective.length() > 12,
                    "Every run has a readable objective");
            check(c.timeLimit > 20f, "Every run has a practical time limit");
        }
        CrashChallenges runs = new CrashChallenges();
        Simulation sim = new Simulation();
        runs.start(CrashChallenges.WALL_TEST, sim.car);
        check(runs.status == CrashChallenges.RUNNING, "Starting enters running state");
        runs.abandon();
        check(runs.status == CrashChallenges.IDLE, "Abandoning restores free drive");
    }

    private static void wallTestsMeasureFrontDamageAndSpeed() {
        Simulation sim = new Simulation();
        Simulation.Car car = sim.car;
        CrashChallenges runs = new CrashChallenges();
        runs.start(CrashChallenges.WALL_TEST, car);
        car.x = -34f;
        car.z = -64f;
        car.speedKmh = 72f;
        runs.sample(car, null, 1f / 60f);
        car.z = -69.7f;
        car.speedKmh = 8f;
        car.structuralHealth = .80f;
        car.damageEvents.add(new Simulation.DamageEvent(0f, 0f, -2.0f,
                .9f, .24f, 0f, 0f, -1f));
        runs.sample(car, null, 1f / 60f);
        check(runs.status == CrashChallenges.COMPLETED,
                "A measured frontal wall hit completes the run");
        check(runs.impactSpeedKmh >= 72f, "Preimpact speed is captured");
        check(runs.bestScore(CrashChallenges.WALL_TEST) > 0f,
                "A successful run saves a score");

        car.damageEvents.clear();
        car.structuralHealth = 1f;
        runs.start(CrashChallenges.OFFSET_TEST, car);
        car.x = 25f;
        car.z = -43f;
        car.speedKmh = 25f;
        runs.sample(car, null, 1f / 60f);
        car.damageEvents.add(new Simulation.DamageEvent(0f, 0f, -1.8f,
                .8f, .16f, 0f, 0f, -1f));
        runs.sample(car, null, 1f / 60f);
        check(runs.status == CrashChallenges.FAILED,
                "A below-target impact fails instead of awarding a score");
    }

    private static void cleanHighwaySprintRequiresDistance() {
        Simulation sim = new Simulation();
        Simulation.Car car = sim.car;
        CrashChallenges runs = new CrashChallenges();
        runs.start(CrashChallenges.HIGHWAY_SPRINT, car);
        car.x = -3f;
        car.z = 650f;
        car.speedKmh = 90f;
        runs.sample(car, null, 1f / 60f);
        car.z = -351f;
        runs.sample(car, null, 1f / 60f);
        check(runs.status == CrashChallenges.FAILED,
                "Teleporting to the finish cannot complete a sprint");

        runs.start(CrashChallenges.HIGHWAY_SPRINT, car);
        car.z = 650f;
        runs.sample(car, null, 1f / 60f);
        for (int i = 0; i < 2405; i++) {
            car.z -= 25f / 60f;
            runs.sample(car, null, 1f / 60f);
        }
        check(runs.status == CrashChallenges.COMPLETED,
                "One kilometre of clean chassis travel completes the sprint");
        check(runs.bestTime(CrashChallenges.HIGHWAY_SPRINT) < 45f,
                "The best clean time is retained");
    }

    private static void brakingRunMeasuresChassisMovement() {
        Simulation sim = new Simulation();
        Simulation.Car car = sim.car;
        Simulation.Controls controls = new Simulation.Controls();
        CrashChallenges runs = new CrashChallenges();
        runs.start(CrashChallenges.BRAKING_TEST, car);
        car.x = -3f;
        car.z = 650f;
        car.speedKmh = 100f;
        runs.sample(car, controls, 1f / 60f);
        controls.brake = 1f;
        for (int i = 0; i < 120 && runs.status == CrashChallenges.RUNNING; i++) {
            car.speedKmh = Math.max(0f, 100f - i * .85f);
            car.z -= car.speedKmh / 3.6f / 60f;
            runs.sample(car, controls, 1f / 60f);
        }
        check(runs.status == CrashChallenges.COMPLETED,
                "A real 100-to-zero brake event completes");
        check(runs.brakingDistanceMetres > 10f && runs.brakingDistanceMetres < 60f,
                "Braking metres follow chassis movement");
    }

    private static void bridgeAndParkingRequireCorrectPlace() {
        Simulation sim = new Simulation();
        Simulation.Car car = sim.car;
        CrashChallenges runs = new CrashChallenges();
        runs.start(CrashChallenges.BRIDGE_RUN, car);
        car.x = -210f;
        car.z = RoadNetwork.BRIDGE_Z;
        car.y = RoadNetwork.terrainHeight(car.x, car.z) + 1.075f;
        car.speedKmh = 72f;
        runs.sample(car, null, 1f / 60f);
        for (int i = 0; i < 825 && runs.status == CrashChallenges.RUNNING; i++) {
            car.x += .5f;
            float deck = RoadNetwork.bridgeDeckHeight(car.x, car.z);
            car.y = Float.isNaN(deck)
                    ? RoadNetwork.terrainHeight(car.x, car.z) + 1.075f
                    : deck + 1.075f;
            runs.sample(car, null, 1f / 60f);
        }
        check(runs.status == CrashChallenges.COMPLETED,
                "Crossing the real deck completes the bridge run");

        runs.start(CrashChallenges.REST_PARKING, car);
        car.x = 185f;
        car.z = -40f;
        car.speedKmh = 0f;
        for (int i = 0; i < 120; i++) runs.sample(car, null, 1f / 60f);
        check(runs.status == CrashChallenges.COMPLETED,
                "Holding a stopped car in the rest bay completes parking");
    }

    private static void gravelRouteRequiresTrailTravel() {
        Simulation sim = new Simulation();
        Simulation.Car car = sim.car;
        CrashChallenges runs = new CrashChallenges();
        runs.start(CrashChallenges.TRAIL_RUN, car);
        car.x = -22f;
        car.z = -68f;
        car.speedKmh = 55f;
        runs.sample(car, null, 1f / 60f);
        // Follow the RoadNetwork centreline instead of making the test rely on
        // a hardcoded straight line that misses the mountain trail.
        int trailRoute = -1;
        for (int route = 0; route < RoadNetwork.routeCount(); route++)
            if (RoadNetwork.routeKind(route) == RoadNetwork.DIRT_TRAIL) trailRoute = route;
        check(trailRoute >= 0, "Gravel trail route exists");
        for (int p = 1; p < RoadNetwork.routePointCount(trailRoute)
                && runs.status == CrashChallenges.RUNNING; p++) {
            float toX = RoadNetwork.routePointX(trailRoute, p);
            float toZ = RoadNetwork.routePointZ(trailRoute, p);
            float dx = toX - car.x;
            float dz = toZ - car.z;
            int steps = Math.max(1, (int) Math.ceil(Math.hypot(dx, dz) / .4));
            float stepX = dx / steps, stepZ = dz / steps;
            for (int i = 0; i < steps; i++) {
                car.x += stepX;
                car.z += stepZ;
                runs.sample(car, null, 1f / 60f);
            }
        }
        check(runs.status == CrashChallenges.COMPLETED,
                "Driving the actual gravel trail completes the descent");
        check(runs.trailMetres >= 250f, "The run records gravel travel");
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
