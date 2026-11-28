package com.impactvalley.mobile;

/** Repeatable integrated road drive for power, braking, and thermal tuning. */
public final class DriveBenchmark {
    private static final float STEP = 1f / 60f;
    private static final String[] NAMES = {
            "Sedan", "Pickup", "Sports coupe"
    };

    public static void main(String[] args) {
        System.out.println("Vehicle,Setup,0-100 s,0-160 s,30 s km/h,"
                + "Gear,30 s stop m,Brake rotor C,Engine C,Travel m,Sim ms");
        for (int type = 0; type < NAMES.length; type++) {
            run(type, false);
            run(type, true);
        }
    }

    private static void run(int type, boolean tuned) {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(type);
        for (Simulation.TrafficCar traffic : simulation.trafficCars)
            traffic.active = false;
        Simulation.Car car = simulation.car;
        car.x = 0f;
        car.z = 1100f;
        car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        if (tuned) {
            car.upgradeEngine = 5;
            car.upgradeEcu = 5;
            car.upgradeTurbo = 5;
            car.upgradeTransmission = 5;
            car.upgradeTires = 5;
            car.upgradeBrakes = 5;
            car.upgradeCooling = 5;
        }

        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        float to100 = Float.NaN;
        float to160 = Float.NaN;
        float startZ = car.z;
        long begin = System.nanoTime();
        for (int frame = 1; frame <= 1800; frame++) {
            simulation.step(STEP, controls);
            float time = frame * STEP;
            if (Float.isNaN(to100) && car.speedKmh >= 100f) to100 = time;
            if (Float.isNaN(to160) && car.speedKmh >= 160f) to160 = time;
        }
        float cruiseSpeed = car.speedKmh;
        int gear = car.gear;
        float engineC = car.engineTemperature;
        float travel = startZ - car.z;
        controls.throttle = 0f;
        controls.brake = 1f;
        float brakeStartZ = car.z;
        float brakingDistance = Float.NaN;
        for (int frame = 0; frame < 15 * 60; frame++) {
            simulation.step(STEP, controls);
            if (car.speedKmh < 2f) {
                brakingDistance = brakeStartZ - car.z;
                break;
            }
        }
        float elapsedMs = (System.nanoTime() - begin) * 1e-6f;
        System.out.printf(java.util.Locale.US,
                "%s,%s,%.2f,%.2f,%.1f,%d,%.1f,%.1f,%.1f,%.0f,%.1f%n",
                NAMES[type], tuned ? "Level 5" : "Stock", to100, to160,
                cruiseSpeed, gear, brakingDistance,
                BrakeModel.averageRotorC(car.brakes), engineC,
                travel, elapsedMs);
    }
}
