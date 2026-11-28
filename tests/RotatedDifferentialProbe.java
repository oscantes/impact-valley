package com.impactvalley.mobile;

/** Measures axle response at a split shoulder before and after rotating the car. */
public final class RotatedDifferentialProbe {
    public static void main(String[] args) {
        float[] speedDifference = new float[2];
        int scenario = 0;
        for (float yaw : new float[]{0f, (float) (Math.PI * .5)}) {
            Simulation sim = new Simulation();
            for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
            for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) obstacle.active = false;
            sim.car.x = 12.3f;
            sim.car.z = 300f;
            sim.car.y = Simulation.terrainHeight(12.3f, 300f) + 3.075f;
            sim.car.yaw = yaw;
            sim.car.upgradeDifferential = 5;
            sim.car.stabilityControlEnabled = false;
            sim.car.tractionControlEnabled = false;
            Simulation.Controls controls = new Simulation.Controls();
            controls.throttle = 1f;
            sim.step(1f / 120f, controls);
            System.out.printf("yaw=%.3f rear wheel speed L=%.4f R=%.4f rad/s "
                            + "load L=%.0f R=%.0f N%n", yaw,
                    sim.car.wheelAngularSpeed[2], sim.car.wheelAngularSpeed[3],
                    sim.car.wheelLoad[2], sim.car.wheelLoad[3]);
            speedDifference[scenario++] = Math.abs(sim.car.wheelAngularSpeed[2]
                    - sim.car.wheelAngularSpeed[3]);
        }
        check(speedDifference[0] > .15f,
                "a true rear-wheel split surface should produce differential bias");
        check(speedDifference[1] < .03f,
                "rotating both rear wheels onto pavement should remove the false bias: "
                        + speedDifference[1]);
        System.out.println("Rotated differential sample passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
