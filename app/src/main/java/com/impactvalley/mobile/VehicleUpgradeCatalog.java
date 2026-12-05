package com.impactvalley.mobile;

/** Installed garage parts for each vehicle, independent of transient crash damage. */
public final class VehicleUpgradeCatalog {
    public static final int VEHICLE_COUNT = VehicleCatalog.COUNT;
    public static final int PART_COUNT = 12;
    public static final int MAX_STAGE = 5;

    private final int[][] stages = new int[VEHICLE_COUNT][PART_COUNT];

    public int stage(int vehicle, int part) {
        checkVehicle(vehicle);
        checkPart(part);
        return stages[vehicle][part];
    }

    public void setStage(int vehicle, int part, int stage) {
        checkVehicle(vehicle);
        checkPart(part);
        stages[vehicle][part] = Math.max(0, Math.min(MAX_STAGE, stage));
    }

    public int[] stagesFor(int vehicle) {
        checkVehicle(vehicle);
        return stages[vehicle].clone();
    }

    /** Applies a complete setup, clearing stages left installed by the prior car. */
    public void applyTo(int vehicle, Simulation.Car car) {
        checkVehicle(vehicle);
        if (car == null) throw new NullPointerException("car");
        if (car.vehicleType != vehicle)
            throw new IllegalArgumentException("car is not vehicle " + vehicle);
        int[] level = stages[vehicle];
        car.upgradeEngine = level[0];
        car.upgradeTires = level[1];
        car.upgradeSuspension = level[2];
        car.upgradeBrakes = level[3];
        car.upgradeStructure = level[4];
        car.upgradeTurbo = level[5];
        car.upgradeEcu = level[6];
        car.upgradeTransmission = level[7];
        car.upgradeDifferential = level[8];
        car.upgradeAero = level[9];
        car.upgradeCooling = level[10];
        car.upgradeSteering = level[11];
    }

    private static void checkVehicle(int vehicle) {
        if (vehicle < 0 || vehicle >= VEHICLE_COUNT)
            throw new IndexOutOfBoundsException("vehicle " + vehicle);
    }

    private static void checkPart(int part) {
        if (part < 0 || part >= PART_COUNT)
            throw new IndexOutOfBoundsException("part " + part);
    }
}
