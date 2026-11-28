package com.impactvalley.mobile;

/** Garage installs stay attached to their vehicle when the driver switches cars. */
public final class VehicleUpgradeCatalogTest {
    public static void main(String[] args) {
        VehicleUpgradeCatalog garage = new VehicleUpgradeCatalog();
        Simulation simulation = new Simulation();
        for (int part = 0; part < VehicleUpgradeCatalog.PART_COUNT; part++)
            garage.setStage(0, part, part % 6);
        garage.applyTo(0, simulation.car);
        assertInstalled(garage.stagesFor(0), simulation.car);

        simulation.selectVehicle(1);
        garage.applyTo(1, simulation.car);
        assertInstalled(new int[VehicleUpgradeCatalog.PART_COUNT], simulation.car);
        garage.setStage(1, 3, 3);
        garage.setStage(1, 5, 5);
        garage.applyTo(1, simulation.car);
        check(simulation.car.upgradeBrakes == 3 && simulation.car.upgradeTurbo == 5,
                "pickup has its own brake and turbo stages");

        simulation.selectVehicle(0);
        garage.applyTo(0, simulation.car);
        assertInstalled(garage.stagesFor(0), simulation.car);
        check(garage.stage(1, 5) == 5 && garage.stage(0, 5) == 5,
                "switching cars retains each saved turbo stage");
        garage.setStage(0, 5, 2);
        check(garage.stage(1, 5) == 5, "one car's edit must not alter another car");

        int[] copy = garage.stagesFor(1);
        copy[5] = 0;
        check(garage.stage(1, 5) == 5, "UI snapshot cannot mutate saved garage");
        garage.setStage(2, 5, 99);
        garage.setStage(2, 3, -4);
        check(garage.stage(2, 5) == 5 && garage.stage(2, 3) == 0,
                "corrupt or old preference values are clamped");
        System.out.println("Per-vehicle garage upgrade tests passed");
    }

    private static void assertInstalled(int[] stage, Simulation.Car car) {
        int[] actual = {
                car.upgradeEngine, car.upgradeTires, car.upgradeSuspension,
                car.upgradeBrakes, car.upgradeStructure, car.upgradeTurbo,
                car.upgradeEcu, car.upgradeTransmission, car.upgradeDifferential,
                car.upgradeAero, car.upgradeCooling, car.upgradeSteering
        };
        for (int part = 0; part < actual.length; part++)
            check(actual[part] == stage[part], "part " + part + " applied incorrectly");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
