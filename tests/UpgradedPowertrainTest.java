package com.impactvalley.mobile;

/** Checks that the strongest garage builds put their power into the road. */
public final class UpgradedPowertrainTest {
    private static final float STEP = 1f / 60f;
    private static final float RPM_PER_RADIAN = (float) (60.0 / (2.0 * Math.PI));
    private static final float[] FINAL_DRIVE = {3.65f, 3.90f, 3.55f, 3.46f, 4.05f, 3.42f};
    private static final float[][] RATIOS = {
            {0f, 3.50f, 2.12f, 1.44f, 1.05f, .82f, .67f},
            {0f, 3.97f, 2.42f, 1.55f, 1.11f, .84f, .68f},
            {0f, 3.40f, 2.18f, 1.52f, 1.17f, .92f, .74f},
            {0f, 3.62f, 2.16f, 1.41f, 1.02f, .80f, .65f},
            {0f, 3.58f, 2.18f, 1.48f, 1.10f, .87f, .72f},
            {0f, 3.22f, 2.14f, 1.54f, 1.19f, .95f, .78f}
    };

    private static final class Run {
        float speed10, speed20, speed30;
        float shaftError20, shaftError30;
        float rearSlip30, rollingError30, health30;
        int gear30;
    }

    public static void main(String[] args) {
        boostedConverterLocksAtHighwaySpeed();
        everyFullUpgradeAcceleratesWithoutConverterFlare();
        System.out.println("Upgraded powertrain tests passed");
    }

    private static void boostedConverterLocksAtHighwaySpeed() {
        PowertrainModel.State state = new PowertrainModel.State();
        float speedMps = 75f;
        state.wheelRadians[2] = state.wheelRadians[3]
                = speedMps / PowertrainModel.WHEEL_RADIUS;
        state.engineRadians = 7600f / RPM_PER_RADIAN;
        float ratio = .74f, finalDrive = 3.55f;
        for (int frame = 0; frame < 360; frame++)
            PowertrainModel.stepEngine(state, 1f / 120f, 1f, 1050f,
                    1f, 8100f, ratio, finalDrive, .95f, speedMps,
                    .36f, false);
        float turbineRpm = state.wheelRadians[2] * ratio * finalDrive
                * RPM_PER_RADIAN;
        float engineRpm = PowertrainModel.engineRpm(state);
        check(Math.abs(engineRpm - turbineRpm) < 300f,
                "boosted engine should couple to the gearbox at speed: engine "
                        + engineRpm + " versus turbine " + turbineRpm);
        check(state.axleTorque > 2000f,
                "converter must transfer the boosted engine's torque to the axle");
    }

    private static void everyFullUpgradeAcceleratesWithoutConverterFlare() {
        for (int type = 0; type < VehicleUpgradeCatalog.VEHICLE_COUNT; type++) {
            Run stock = drive(type, false);
            Run full = drive(type, true);
            check(full.speed10 > stock.speed10 + 25f,
                    "full upgrade should improve launch speed for car " + type);
            check(full.speed20 > stock.speed20 + 40f,
                    "full upgrade should still pull during rolling acceleration for car "
                            + type + ": " + full.speed20 + " versus " + stock.speed20);
            check(full.speed30 > full.speed20 + 8f,
                    "full upgrade should keep accelerating beyond 20 seconds for car "
                            + type);
            check(full.shaftError20 < 330f && full.shaftError30 < 330f,
                    "engine should stay near rear axle shaft speed for car " + type
                            + ": 20 s=" + full.shaftError20
                            + " rpm, 30 s=" + full.shaftError30 + " rpm");
            check(full.rearSlip30 < .08f && full.rollingError30 < 5f,
                    "power should reach the road without sustained wheelspin for car "
                            + type);
            check(full.health30 > .98f && full.gear30 >= 5,
                    "highway drive should keep engine healthy and use upper gears for car "
                            + type);
        }
    }

    private static Run drive(int type, boolean upgraded) {
        Simulation sim = new Simulation();
        sim.selectVehicle(type);
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        sim.car.z = 3000f;
        sim.car.y = Simulation.terrainHeight(0f, 3000f) + 1.075f;
        if (upgraded) {
            VehicleUpgradeCatalog garage = new VehicleUpgradeCatalog();
            for (int part = 0; part < VehicleUpgradeCatalog.PART_COUNT; part++)
                garage.setStage(type, part, VehicleUpgradeCatalog.MAX_STAGE);
            garage.applyTo(type, sim.car);
        }
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        Run result = new Run();
        for (int frame = 1; frame <= 1800; frame++) {
            sim.step(STEP, controls);
            if (frame == 600) result.speed10 = sim.car.speedKmh;
            if (frame == 1200) {
                result.speed20 = sim.car.speedKmh;
                result.shaftError20 = shaftError(type, sim.car);
            }
        }
        Simulation.Car car = sim.car;
        result.speed30 = car.speedKmh;
        result.shaftError30 = shaftError(type, car);
        result.rearSlip30 = .5f * (car.tireSlip[2] + car.tireSlip[3]);
        result.rollingError30 = Math.abs(.5f
                * (car.wheelAngularSpeed[2] + car.wheelAngularSpeed[3])
                * PowertrainModel.WHEEL_RADIUS * 3.6f - car.speedKmh);
        result.health30 = car.engineHealth;
        result.gear30 = car.gear;
        return result;
    }

    private static float shaftError(int type, Simulation.Car car) {
        float wheelRadians = .5f * (car.wheelAngularSpeed[2]
                + car.wheelAngularSpeed[3]);
        float turbineRpm = wheelRadians * RATIOS[type][car.gear]
                * FINAL_DRIVE[type] * RPM_PER_RADIAN;
        return Math.abs(car.rpm - turbineRpm);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
