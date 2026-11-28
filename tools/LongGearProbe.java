package com.impactvalley.mobile;

import java.util.Locale;

/** Records actual automatic shift points during a long straight run and lift. */
public final class LongGearProbe {
    private static final float STEP = 1f / 60f;
    private static final String[] NAMES = {"Sedan", "Pickup", "Sports coupe"};

    public static void main(String[] args) {
        for (int vehicle = 0; vehicle < NAMES.length; vehicle++) run(vehicle);
    }

    private static void run(int type) {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(type);
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        Simulation.Car car = simulation.car;
        car.x = 0f;
        car.z = 1100f;
        car.y = Simulation.terrainHeight(car.x, car.z) + 1.075f;
        Simulation.Controls controls = new Simulation.Controls();
        int lastGear = car.gear;
        float maxSpeed = 0f;
        System.out.println(NAMES[type] + " 120-second full throttle, then 20-second half throttle");
        for (int frame = 1; frame <= 140 * 60; frame++) {
            controls.throttle = frame <= 120 * 60 ? 1f : .5f;
            controls.steer = Math.max(-.15f, Math.min(.15f,
                    -car.x * .018f - car.yaw * .7f));
            simulation.step(STEP, controls);
            maxSpeed = Math.max(maxSpeed, car.speedKmh);
            if (car.gear != lastGear) {
                System.out.printf(Locale.US,
                        "  %5.2f s gear %d -> %d at %.1f km/h and %.0f rpm%n",
                        frame * STEP, lastGear, car.gear, car.speedKmh, car.rpm);
                lastGear = car.gear;
            }
            if (type == 2 && frame >= 65 * 60 && frame <= 82 * 60
                    && frame % 60 == 0) {
                System.out.printf(Locale.US,
                        "  state %3d s: x=%.1f z=%.1f yaw=%.2f speed=%.1f"
                                + " rpm=%.0f slip=%.2f%n",
                        frame / 60, car.x, car.z, car.yaw, car.speedKmh,
                        car.rpm,
                        Math.max(Math.max(car.tireSlip[0], car.tireSlip[1]),
                                Math.max(car.tireSlip[2], car.tireSlip[3])));
            }
        }
        System.out.printf(Locale.US, "  max %.1f km/h; final %.1f km/h, gear %d%n",
                maxSpeed, car.speedKmh, car.gear);
    }
}
