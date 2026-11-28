package com.impactvalley.mobile;

/** Full-vehicle steering response at the player's reported highway speed. */
public final class HighwayHandlingTest {
    private static final float DT = 1f / 60f;

    public static void main(String[] args) {
        for (int type = 0; type < 3; type++) {
            for (boolean wet : new boolean[]{false, true}) {
                Run right = drive(type, true, .25f, wet, 180);
                Run left = drive(type, true, -.25f, wet, 180);
                Run uncontrolled = drive(type, false, .25f, wet, 180);
                check(right.startKmh >= 99f && left.startKmh >= 99f,
                        "each car reaches the requested 100 km/h test speed");
                check(right.yaw > .08f && left.yaw < -.08f,
                        "left/right steering should rotate the nose in the requested direction");
                check(right.roll > .002f && left.roll < -.002f,
                        "the body should lean outward from either turn");
                check(right.peakSlip < .20f && left.peakSlip < .20f,
                        "quarter steering should not slide at 100 km/h");
                check(Math.abs(right.bodyRightMps) < 1f
                                && Math.abs(left.bodyRightMps) < 1f,
                        "the body should follow the corner without large sideslip");
                check(right.escFrames < 20 && left.escFrames < 20,
                        "ordinary highway steering should not continuously engage ESC");
                check(right.peakSlip <= uncontrolled.peakSlip + .04f,
                        "enabled ESC must not create more tire slip than disabled ESC");
                check(right.x > (wet ? 4.4f : 6.0f)
                                && left.x < (wet ? -4.4f : -6.0f),
                        "quarter input at 100 km/h should visibly move across the lane");
                check(Math.abs(right.x) < 10f && Math.abs(left.x) < 10f,
                        "the 3-second turn should remain on highway pavement");
                System.out.printf("type=%d wet=%s 100 km/h x=%+.2f/%+.2f yaw=%+.3f/%+.3f roll=%+.3f/%+.3f slip=%.3f/%.3f ESC=%d/%d%n",
                        type, wet, right.x, left.x, right.yaw, left.yaw, right.roll, left.roll,
                        right.peakSlip, left.peakSlip, right.escFrames,
                        left.escFrames);
            }
            Run full = drive(type, true, 1f, false, 48);
            check(full.peakSlip < .25f && Math.abs(full.bodyRightMps) < 1.5f,
                    "a sudden full touch input must start a controlled highway turn");
        }
        System.out.println("Highway handling tests passed");
    }

    private static Run drive(int type, boolean esc, float steer,
                             boolean wet, int turnFrames) {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(type);
        for (Simulation.TrafficCar traffic : simulation.trafficCars)
            traffic.active = false;
        simulation.car.x = 0f;
        simulation.car.z = 1100f;
        simulation.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        simulation.car.stabilityControlEnabled = esc;
        if (wet) simulation.weather.step(340f);
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 2400 && simulation.car.speedKmh < 100f; i++)
            simulation.step(DT, controls);
        Run result = new Run();
        result.startKmh = simulation.car.speedKmh;
        controls.throttle = .26f;
        controls.steer = steer;
        float previousX = simulation.car.x, previousZ = simulation.car.z;
        for (int i = 0; i < turnFrames; i++) {
            previousX = simulation.car.x;
            previousZ = simulation.car.z;
            simulation.step(DT, controls);
            for (float slip : simulation.car.tireSlip)
                result.peakSlip = Math.max(result.peakSlip, slip);
            if (simulation.car.stabilityState.intervening) result.escFrames++;
        }
        result.x = simulation.car.x;
        result.yaw = simulation.car.yaw;
        result.roll = simulation.car.roll;
        result.bodyRightMps = (float) (((simulation.car.x - previousX) / DT)
                * Math.cos(result.yaw) + ((simulation.car.z - previousZ) / DT)
                * Math.sin(result.yaw));
        check(Float.isFinite(result.x) && Float.isFinite(result.roll)
                        && Float.isFinite(result.bodyRightMps),
                "integrated chassis state remains finite");
        return result;
    }

    private static final class Run {
        float startKmh, x, yaw, roll, peakSlip, bodyRightMps;
        int escFrames;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
