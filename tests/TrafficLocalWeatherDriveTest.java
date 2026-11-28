package com.impactvalley.mobile;

/** Checks that paved local traffic actually uses wet-road planning in Simulation. */
public final class TrafficLocalWeatherDriveTest {
    private static final float STEP = 1f / 60f;

    public static void main(String[] args) {
        float drySpeed = serviceRoadCruise(false);
        float wetSpeed = serviceRoadCruise(true);
        System.out.printf("service-road cruise: dry=%.2f wet=%.2f km/h%n",
                drySpeed, wetSpeed);
        if (drySpeed < 43f || drySpeed > 54f)
            throw new AssertionError("Dry service car did not reach its road speed");
        if (wetSpeed > drySpeed - 8f || wetSpeed < 29f)
            throw new AssertionError("Wet service car did not slow sensibly");
        System.out.println("Local traffic wet-road drive passed");
    }

    private static float serviceRoadCruise(boolean wet) {
        Simulation simulation = new Simulation();
        for (int index = 0; index < simulation.trafficCars.length; index++)
            if (index != 22) simulation.trafficCars[index].active = false;
        simulation.car.x = 0f;
        simulation.car.z = 1000f;
        simulation.car.y = Simulation.terrainHeight(0f, 1000f) + 1.075f;
        if (wet) simulation.weather.step(340f);
        float total = 0f;
        int samples = 0;
        for (int frame = 0; frame < 600; frame++) {
            simulation.step(STEP, null);
            if (frame >= 420) {
                total += simulation.trafficCars[22].speedKmh;
                samples++;
            }
        }
        if (wet && simulation.weather.asphaltWetness() < .8f)
            throw new AssertionError("Wet test did not reach saturated asphalt");
        return total / samples;
    }
}
