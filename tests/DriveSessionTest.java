package com.impactvalley.mobile;

/** Checks timing against chassis motion rather than wheel spin or teleports. */
public final class DriveSessionTest {
    private static final float DT = 1f / 60f;

    public static void main(String[] args) {
        launchAndQuarterMile();
        brakingAndCrashInterrupt();
        teleportDoesNotAwardDistance();
        bridgeDeckDoesNotCountAsAirborne();
        System.out.println("Drive session tests passed");
    }

    private static void launchAndQuarterMile() {
        Simulation.Car car = new Simulation().car;
        DriveSession session = new DriveSession();
        Simulation.Controls controls = new Simulation.Controls();
        for (int i = 0; i < 40; i++) session.sample(car, controls, DT);
        for (int i = 0; i < 1200; i++) {
            car.speedKmh = Math.min(150f, 5f + i * .35f);
            car.z -= car.speedKmh / 3.6f * DT;
            car.wheelSpin[2] = i * 50f;
            session.sample(car, controls, DT);
        }
        check(session.launches == 1, "a standing start should arm exactly one launch");
        check(session.bestZeroToHundredSeconds > 2f
                        && session.bestZeroToHundredSeconds < 10f,
                "0-100 time should follow the speed crossing");
        check(Float.isFinite(session.bestQuarterMileSeconds)
                        && session.bestQuarterMileSeconds > 10f,
                "quarter mile should use travelled distance");
        check(session.distanceMetres < 1000f,
                "spinning wheels must not add artificial distance");
        check(session.peakSpeedKmh == 150f, "top speed should record the peak");
    }

    private static void brakingAndCrashInterrupt() {
        Simulation.Car car = new Simulation().car;
        DriveSession session = new DriveSession();
        Simulation.Controls controls = new Simulation.Controls();
        car.speedKmh = 110f;
        session.sample(car, controls, DT);
        controls.brake = 1f;
        for (int speed = 109; speed >= 0; speed--) {
            car.speedKmh = speed;
            car.z -= speed / 3.6f * DT;
            session.sample(car, controls, DT);
        }
        check(Float.isFinite(session.bestHundredToZeroMetres)
                        && session.bestHundredToZeroMetres > 10f,
                "braking distance should be recorded from chassis motion");
        float clean = session.currentCleanRunMetres;
        check(clean > 0f, "clean distance should accumulate before a crash");
        car.damageEvents.add(new Simulation.DamageEvent(.7f, .2f, -1.8f,
                .7f, .19f, -1f, 0f, 0f));
        session.sample(car, controls, DT);
        check(session.crashes == 1 && session.currentCleanRunMetres == 0f,
                "impact should reset the clean run once");
        session.sample(car, controls, DT);
        check(session.crashes == 1, "one damage event must not be counted twice");
    }

    private static void teleportDoesNotAwardDistance() {
        Simulation.Car car = new Simulation().car;
        DriveSession session = new DriveSession();
        session.sample(car, null, DT);
        car.z += 5f;
        session.sample(car, null, DT);
        check(session.currentCleanRunMetres > 4.9f,
                "ordinary movement should extend the clean run");
        car.z += 1000f;
        car.speedKmh = 0f;
        session.sample(car, null, DT);
        check(session.distanceMetres < 5.1f, "reset teleport should not award 1000 metres");
        check(session.currentCleanRunMetres == 0f,
                "reset teleport should end the clean run");
        session.reset();
        check(session.crashes == 0 && session.distanceMetres == 0f,
                "session reset should clear measurements");
    }

    private static void bridgeDeckDoesNotCountAsAirborne() {
        Simulation.Car car = new Simulation().car;
        DriveSession session = new DriveSession();
        car.x = 0f;
        car.z = RoadNetwork.BRIDGE_Z;
        car.y = RoadNetwork.BRIDGE_CLEARANCE + 1.075f;
        for (int i = 0; i < car.wheelLoad.length; i++) car.wheelLoad[i] = 0f;
        for (int i = 0; i < 20; i++) session.sample(car, null, DT);
        check(session.airborneSeconds == 0f,
                "a car resting on the bridge deck should not count as airborne");
        car.y += 1f;
        for (int i = 0; i < 20; i++) session.sample(car, null, DT);
        check(session.airborneSeconds > 0f,
                "a car above the bridge deck should count as airborne");
    }

    private static void check(boolean pass, String description) {
        if (!pass) throw new AssertionError(description);
    }
}
