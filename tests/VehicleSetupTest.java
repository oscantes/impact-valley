package com.impactvalley.mobile;

/** Garage settings must survive service and preserve tire damage. */
public final class VehicleSetupTest {
    public static void main(String[] args) {
        coldTargetsAccountForWarmCarcasses();
        reapplicationRestoresTargetsAfterService();
        changingOneAxleDoesNotInflateTheOther();
        settingsRespectGarageLimits();
        System.out.println("Vehicle setup tests passed");
    }

    private static void coldTargetsAccountForWarmCarcasses() {
        Simulation simulation = new Simulation();
        VehicleSetup setup = new VehicleSetup(180, 280, false, true, false);
        Simulation.Car car = simulation.car;
        car.tires.carcassC[0] = 75f;
        car.tires.carcassC[1] = 75f;
        car.tires.carcassC[2] = 75f;
        car.tires.carcassC[3] = 75f;
        car.tires.sidewallDamage[0] = .5f;
        car.tires.leakRatePerSecond[0] = .02f;
        setup.apply(car);

        check(car.tires.coldPressureKpa[0] == 180f
                        && car.tires.coldPressureKpa[3] == 280f,
                "front and rear targets should differ");
        check(car.tires.pressureKpa[0] > 180f,
                "a warm front tire should read above its cold target");
        check(car.tires.pressureKpa[2] > 320f
                        && close(car.tires.gasFraction[2], 1f),
                "a hot tire can exceed the inflator's 320 kPa input cap");
        check(car.tires.sidewallDamage[0] == .5f
                        && car.tires.leakRatePerSecond[0] == .02f,
                "garage inflation must not heal a puncture");
        check(!car.absEnabled && car.tractionControlEnabled
                        && !car.stabilityControlEnabled,
                "saved assist choices should reach the physics state");
    }

    private static void reapplicationRestoresTargetsAfterService() {
        Simulation simulation = new Simulation();
        VehicleSetup setup = new VehicleSetup(210, 250, true, false, true);
        simulation.repair();
        setup.apply(simulation.car);
        check(close(simulation.car.tires.pressureKpa[0], 210f)
                        && close(simulation.car.tires.pressureKpa[3], 250f),
                "repair should be followed by the chosen axle inflation");
        check(!simulation.car.tractionControlEnabled,
                "traction control choice should return after repair");
        simulation.selectVehicle(2);
        setup.apply(simulation.car);
        check(close(simulation.car.tires.pressureKpa[0], 210f)
                        && close(simulation.car.tires.pressureKpa[3], 250f),
                "vehicle selection should keep the garage setup");
    }

    private static void changingOneAxleDoesNotInflateTheOther() {
        Simulation simulation = new Simulation();
        VehicleSetup setup = new VehicleSetup(230, 230, true, true, true);
        Simulation.Car car = simulation.car;
        TireModel.applyImpact(car.tires, 3, 1f);
        float rearPressure = car.tires.pressureKpa[3];
        setup.setPressure(0, 249);
        setup.applyPressure(car, 0);
        check(setup.frontColdPressureKpa == 250,
                "pressure should snap to the ten kPa garage step");
        check(close(car.tires.pressureKpa[0], 250f),
                "front adjustment should take effect immediately");
        check(close(car.tires.pressureKpa[3], rearPressure),
                "front adjustment must not top up a punctured rear tire");
    }

    private static void settingsRespectGarageLimits() {
        check(VehicleSetup.normalizePressure(-500) == 180,
                "implausibly low saved pressure should be clamped");
        check(VehicleSetup.normalizePressure(900) == 280,
                "implausibly high saved pressure should be clamped");
        check(VehicleSetup.normalizePressure(230) == 230,
                "stock tire pressure should remain unchanged");
    }

    private static boolean close(float a, float b) {
        return Math.abs(a - b) < .02f;
    }

    private static void check(boolean passes, String message) {
        if (!passes) throw new AssertionError(message);
    }
}
