package com.impactvalley.mobile;

/** Checks that the forecast changes full-vehicle stopping, not only HUD text. */
public final class WeatherDriveTest {
    private static final float DT = 1f / 60f;

    public static void main(String[] args) {
        Run dry = run(false);
        Run wet = run(true);
        check(dry.startSpeedKmh > 95f && dry.startSpeedKmh < 125f,
                "Dry car reaches highway speed: " + dry.startSpeedKmh);
        check(wet.startSpeedKmh > 95f && wet.startSpeedKmh < 125f,
                "Wet car reaches highway speed: " + wet.startSpeedKmh);
        check(Math.abs(wet.startSpeedKmh - dry.startSpeedKmh) < 6f,
                "Braking comparison begins at similar speed");
        check(wet.wetness > .8f && wet.rainIntensity > .6f,
                "The weather run is a real wet-road simulation");
        check(dry.wetness < .01f && dry.rainIntensity < .01f,
                "Control run has dry pavement");
        check(Float.isFinite(dry.stopDistanceM)
                        && Float.isFinite(wet.stopDistanceM),
                "Integrated stopping remains numerically stable");
        check(wet.stopDistanceM > dry.stopDistanceM * 1.12f,
                "Wet asphalt lengthens 100-0 stopping: "
                        + dry.stopDistanceM + "m dry, "
                        + wet.stopDistanceM + "m wet");
        System.out.println("Wet-road drive test passed: " + dry.stopDistanceM
                + "m dry, " + wet.stopDistanceM + "m wet");
    }

    private static Run run(boolean storm) {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars)
            traffic.active = false;
        simulation.car.x = 0f;
        simulation.car.z = 1000f;
        simulation.car.y = Simulation.terrainHeight(0f, 1000f) + 1.075f;
        if (storm) simulation.weather.step(340f);

        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 30 * 60; i++) {
            simulation.step(DT, controls);
            if (simulation.car.speedKmh > 105f) break;
        }
        Run result = new Run();
        result.startSpeedKmh = simulation.car.speedKmh;
        result.wetness = simulation.weather.asphaltWetness();
        result.rainIntensity = simulation.weather.rainIntensity();
        float startZ = simulation.car.z;
        controls.throttle = 0f;
        controls.brake = 1f;
        boolean stopped = false;
        for (int i = 0; i < 12 * 60; i++) {
            simulation.step(DT, controls);
            if (simulation.car.speedKmh < 2f) {
                stopped = true;
                break;
            }
        }
        check(stopped, "Car stops within twelve seconds");
        result.stopDistanceM = startZ - simulation.car.z;
        return result;
    }

    private static final class Run {
        float startSpeedKmh;
        float stopDistanceM;
        float wetness;
        float rainIntensity;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
