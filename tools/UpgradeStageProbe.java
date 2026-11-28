package com.impactvalley.mobile;

import java.util.Locale;

/** Measures how each powertrain stage changes a real straight-road acceleration run. */
public final class UpgradeStageProbe {
    private static final float STEP = 1f / 60f;
    private static final String[] VEHICLES = {"Sedan", "Pickup", "Sports coupe"};
    private static final String[] PARTS = {
            "Engine", "Turbo", "ECU", "Transmission", "Differential"
    };

    public static void main(String[] args) {
        System.out.println("Vehicle,Part,Stage,0-100 s,0-160 s,20 s km/h,20 s m,Gear");
        for (int vehicle = 0; vehicle < VEHICLES.length; vehicle++) {
            for (int part = 0; part < PARTS.length; part++) {
                for (int stage = 0; stage <= 5; stage++) {
                    Result result = run(vehicle, part, stage);
                    System.out.printf(Locale.US, "%s,%s,%d,%.2f,%.2f,%.1f,%.0f,%d%n",
                            VEHICLES[vehicle], PARTS[part], stage,
                            result.to100, result.to160, result.speed, result.distance,
                            result.gear);
                }
            }
        }
    }

    private static Result run(int vehicle, int part, int stage) {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(vehicle);
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        Simulation.Car car = simulation.car;
        car.x = 0f;
        car.z = 1100f;
        car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
        switch (part) {
            case 0: car.upgradeEngine = stage; break;
            case 1: car.upgradeTurbo = stage; break;
            case 2: car.upgradeEcu = stage; break;
            case 3: car.upgradeTransmission = stage; break;
            case 4: car.upgradeDifferential = stage; break;
            default: throw new IllegalArgumentException("part");
        }
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        Result result = new Result();
        result.to100 = Float.NaN;
        result.to160 = Float.NaN;
        float startZ = car.z;
        for (int frame = 1; frame <= 1200; frame++) {
            simulation.step(STEP, controls);
            if (Float.isNaN(result.to100) && car.speedKmh >= 100f)
                result.to100 = frame * STEP;
            if (Float.isNaN(result.to160) && car.speedKmh >= 160f)
                result.to160 = frame * STEP;
        }
        result.speed = car.speedKmh;
        result.distance = startZ - car.z;
        result.gear = car.gear;
        return result;
    }

    private static final class Result {
        float to100, to160, speed, distance;
        int gear;
    }
}
