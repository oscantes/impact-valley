package com.impactvalley.mobile;

/** Emergency following response when a stationary car appears in the lane. */
public final class TrafficBrakingTest {
    private static final float DT = 1f / 60f;

    public static void main(String[] args) {
        stopsForAReachableSuddenCutIn();
        System.out.println("Traffic braking tests passed");
    }

    private static void stopsForAReachableSuddenCutIn() {
        TrafficPlanner planner = new TrafficPlanner(2);
        planner.configure(0, 3f, 400f, -1, 0, 3);
        planner.configure(1, 8.5f, 400f, -1, 1, 3);
        planner.vehicles[0].vz = -27f;
        planner.vehicles[1].vz = -27f;

        // The outer car blocks an escape lane. At 45 m the inner car can still
        // stop with the planner's emergency brake, but not its comfort brake.
        float stationaryPlayerZ = 355f;
        for (int tick = 0; tick < 60 * 5; tick++) {
            planner.synchronize(1, 8.5f, planner.vehicles[0].z,
                    0f, -27f, 0f, true);
            planner.step(DT, 3f, stationaryPlayerZ, 0f, 0f);
            float clearance = planner.vehicles[0].z - stationaryPlayerZ;
            check(clearance > 5.2f,
                    "traffic must stop before the stationary player's body: "
                            + clearance + " at tick " + tick + " speed "
                            + planner.vehicles[0].forwardSpeed() + " x "
                            + planner.vehicles[0].x);
        }
        check(planner.vehicles[0].forwardSpeed() < 1f,
                "traffic should settle at a stop behind the player");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
