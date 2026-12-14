package com.impactvalley.mobile;

/** Checks weather continuity, material water storage, and wet-road dynamics. */
public final class WeatherSystemTest {
    private static int checks;

    public static void main(String[] args) {
        sameSeedAndElapsedTimeReproduceTheSky();
        differentSeedsGiveDifferentForecasts();
        forecastsFadeWithoutBoundaryJumps();
        rainWetsThreeMaterialsAtDifferentRates();
        wetRoadsStaySlipperyAfterTheStorm();
        standingWaterPenalizesFastTires();
        blendedShouldersAndSprayStayBounded();
        invalidElapsedTimeCannotAdvanceTheWeather();
        randomizedWeatherVariesAcrossSeedsAndPreWetsRoad();
        System.out.println("Weather system tests passed (" + checks + " checks)");
    }

    private static void sameSeedAndElapsedTimeReproduceTheSky() {
        WeatherSystem first = new WeatherSystem(49713L);
        WeatherSystem again = new WeatherSystem(49713L);
        for (int i = 0; i < 140; i++) {
            first.step(5f);
            again.step(5f);
            near(first.rainIntensity(), again.rainIntensity(), 0f,
                    "identical seeds must repeat rain");
            near(first.asphaltWetness(), again.asphaltWetness(), 0f,
                    "identical seeds must repeat road moisture");
        }
        float rain = first.rainIntensity();
        float film = first.asphaltWaterFilmMm();
        first.reset();
        first.step(700f);
        near(first.rainIntensity(), rain, .00001f,
                "reset must replay the same storm");
        near(first.asphaltWaterFilmMm(), film, .0001f,
                "reset must replay drainage");

        WeatherSystem oneStep = new WeatherSystem(49713L);
        oneStep.step(700f);
        near(oneStep.asphaltWetness(), first.asphaltWetness(), .0001f,
                "bounded catch-up should match repeated updates");
        near(oneStep.asphaltWaterFilmMm(), film, .0001f,
                "water film should not depend on outer step partition");
    }

    private static void differentSeedsGiveDifferentForecasts() {
        WeatherSystem first = new WeatherSystem(91L);
        WeatherSystem second = new WeatherSystem(92L);
        boolean different = false;
        for (int time = 250; time < 5000; time += 125) {
            if (Math.abs(first.forecastRainIntensity(time)
                    - second.forecastRainIntensity(time)) > .05f) {
                different = true;
                break;
            }
        }
        check(different, "different seeds should produce different storms");
    }

    private static void forecastsFadeWithoutBoundaryJumps() {
        WeatherSystem weather = stormThenClear();
        float before = weather.forecastRainIntensity(339.9f);
        float after = weather.forecastRainIntensity(340.1f);
        near(before, after, .001f, "rain must be continuous at cell edges");
        float previous = weather.forecastRainIntensity(0f);
        for (int second = 1; second <= 1100; second++) {
            float rain = weather.forecastRainIntensity(second);
            check(rain >= 0f && rain <= 1f,
                    "forecast intensity must stay normalized");
            check(Math.abs(rain - previous) < .02f,
                    "storm transitions must be gradual");
            previous = rain;
        }
        check(weather.forecastRainIntensity(350f) >= .75f,
                "selected storm should become heavy");
        check(weather.forecastRainIntensity(1050f) < .01f,
                "selected storm should eventually clear");
    }

    private static void rainWetsThreeMaterialsAtDifferentRates() {
        WeatherSystem weather = stormThenClear();
        check(weather.wetness(RoadNetwork.SURFACE_ASPHALT) == 0f,
                "pavement starts dry");
        weather.step(235f);
        check(weather.rainIntensity() > .2f,
                "the forecast reaches a growing storm");
        check(weather.wetness(RoadNetwork.SURFACE_ASPHALT) > .15f,
                "pavement must wet within a realistic first rain minute");
        check(weather.wetness(RoadNetwork.SURFACE_ASPHALT)
                        > weather.wetness(RoadNetwork.SURFACE_GRAVEL),
                "pavement should acquire surface water before porous gravel");
        weather.step(470f);
        check(weather.wetness(RoadNetwork.SURFACE_ASPHALT) > .9f,
                "sustained heavy rain should soak pavement");
        check(weather.wetness(RoadNetwork.SURFACE_GRAVEL) > .8f,
                "sustained rain should soak gravel");
        check(weather.wetness(RoadNetwork.SURFACE_GRASS) > .85f,
                "sustained rain should soak soil and grass");
        check(weather.asphaltWaterFilmMm() > 1.5f,
                "sustained heavy rain should build a standing film");
        check(weather.rainRateMmPerHour() > 20f,
                "heavy rain should have a meaningful rainfall rate");
        check(weather.visibilityMeters() < 3000f,
                "heavy rain should reduce sight distance");
        check(weather.lightLevel() < .8f,
                "storm clouds should darken the scene");
    }

    private static void wetRoadsStaySlipperyAfterTheStorm() {
        WeatherSystem weather = stormThenClear();
        weather.step(700f);
        float wetGrip = weather.gripMultiplier(
                RoadNetwork.SURFACE_ASPHALT, 10f, 0);
        float saturatedFilm = weather.asphaltWaterFilmMm();
        weather.step(400f);
        check(weather.rainIntensity() < .01f,
                "sky should clear in the chosen forecast");
        check(weather.wetness(RoadNetwork.SURFACE_ASPHALT) > .2f,
                "road moisture should outlast precipitation");
        check(weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 10f, 0)
                        > wetGrip,
                "pavement should regain grip while drying");
        check(weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 10f, 0)
                        < 1f,
                "a recently soaked road should not instantly regain dry grip");
        check(weather.wetness(RoadNetwork.SURFACE_GRASS)
                        > weather.wetness(RoadNetwork.SURFACE_ASPHALT),
                "soil should retain moisture longer than asphalt");
        check(weather.asphaltWaterFilmMm() < saturatedFilm,
                "the water film must drain after rain stops");
    }

    private static void standingWaterPenalizesFastTires() {
        WeatherSystem weather = stormThenClear();
        near(weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 60f, 0),
                1f, 0f, "dry pavement should have no weather grip penalty");
        weather.step(700f);
        float slow = weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT,
                8f, 0);
        float fast = weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT,
                50f, 0);
        check(fast < slow - .05f,
                "fast tires should lose extra grip on pooled water");
        check(weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 50f,
                        TireModel.COMPOUND_WET) > weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 50f,
                        TireModel.COMPOUND_RALLY),
                "dedicated wet tires should evacuate standing water better than rally tires");
        check(weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 50f,
                        TireModel.COMPOUND_RALLY) > fast,
                "deep-grooved rally tires should evacuate standing water better than standard tires");
        check(weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 50f,
                        TireModel.COMPOUND_RACE_SLICK) < fast - .08f,
                "grooveless race slicks should hydroplane significantly worse than standard tires");
        TireModel.State cold = new TireModel.State();
        float wetCombined = TireModel.gripMultiplier(cold, 0, TireModel.COMPOUND_WET)
                * weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 30f, TireModel.COMPOUND_WET);
        float stdCombined = TireModel.gripMultiplier(cold, 0, TireModel.COMPOUND_STANDARD)
                * weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 30f, TireModel.COMPOUND_STANDARD);
        float slickCombined = TireModel.gripMultiplier(cold, 0, TireModel.COMPOUND_RACE_SLICK)
                * weather.gripMultiplier(RoadNetwork.SURFACE_ASPHALT, 30f, TireModel.COMPOUND_RACE_SLICK);
        check(wetCombined > stdCombined && stdCombined > slickCombined,
                "in heavy rain at speed, wet tires must beat standard and standard must beat race slicks");
        check(weather.gripMultiplier(RoadNetwork.SURFACE_GRAVEL, 50f, 0)
                        > fast,
                "porous gravel should avoid asphalt hydroplaning penalty");
        check(weather.rollingResistanceMultiplier(
                        RoadNetwork.SURFACE_GRASS) >
                        weather.rollingResistanceMultiplier(
                                RoadNetwork.SURFACE_ASPHALT),
                "wet soil should waste more rolling energy than pavement");
    }

    private static void blendedShouldersAndSprayStayBounded() {
        WeatherSystem weather = stormThenClear();
        weather.step(700f);
        float pavement = weather.gripMultiplier(
                RoadNetwork.SURFACE_ASPHALT, 30f, 0);
        float gravel = weather.gripMultiplier(
                RoadNetwork.SURFACE_GRAVEL, 30f, 0);
        float mix = weather.gripMultiplier(.5f, .5f, 30f, 0);
        near(mix, (pavement + gravel) * .5f, .00001f,
                "shoulder grip should blend material responses");
        check(weather.sprayIntensity(RoadNetwork.SURFACE_ASPHALT, 25f)
                        > weather.sprayIntensity(RoadNetwork.SURFACE_ASPHALT, 2f),
                "spray should rise with speed");
        check(weather.sprayIntensity(RoadNetwork.SURFACE_ASPHALT, 25f)
                        <= 1f,
                "spray amount must stay normalized");
        check(weather.windStrengthMultiplier() > 1f,
                "storm should increase the available wind factor");
        check(weather.condition() == WeatherSystem.HEAVY_RAIN,
                "heavy rain should be named consistently");
        check(weather.conditionName().equals("Heavy rain"),
                "condition label should match the classified sky");
    }

    private static void invalidElapsedTimeCannotAdvanceTheWeather() {
        WeatherSystem weather = new WeatherSystem(74L);
        weather.step(20f);
        double elapsed = weather.elapsedSeconds();
        weather.step(-5f);
        weather.step(Float.NaN);
        weather.step(Float.POSITIVE_INFINITY);
        near((float) weather.elapsedSeconds(), (float) elapsed, 0f,
                "invalid delta time cannot advance weather");
        check(Float.isFinite(weather.gripMultiplier(
                        RoadNetwork.SURFACE_ASPHALT, Float.NaN, 99)),
                "invalid wheel speed cannot produce nonfinite grip");
    }

    private static void randomizedWeatherVariesAcrossSeedsAndPreWetsRoad() {
        WeatherSystem weather = new WeatherSystem(0x51A7E2026L);
        int dryStarts = 0;
        int wetStarts = 0;
        for (long seed = 1L; seed <= 80L; seed++) {
            weather.randomize(seed * 0x9E3779B97F4A7C15L);
            if (weather.rainIntensity() <= 0.01f) {
                dryStarts++;
                near(weather.asphaltWetness(), 0f, 0.0001f,
                        "dry randomized start must begin with dry asphalt");
            } else {
                wetStarts++;
                check(weather.asphaltWetness() > 0.10f,
                        "rainy randomized start must pre-wet asphalt");
                check(weather.asphaltWaterFilmMm() > 0.2f,
                        "rainy randomized start must initialize road water film");
            }
        }
        check(dryStarts > 15 && wetStarts > 15,
                "randomized weather must produce both dry and rainy map starts");
    }

    private static WeatherSystem stormThenClear() {
        for (long seed = 1; seed < 10000; seed++) {
            WeatherSystem weather = new WeatherSystem(seed);
            if (weather.forecastRainIntensity(340f) >= .75f
                    && weather.forecastRainIntensity(680f) >= .75f
                    && weather.forecastRainIntensity(1020f) == 0f)
                return weather;
        }
        throw new AssertionError("no deterministic storm seed found");
    }

    private static void near(float actual, float expected, float tolerance,
                             String reason) {
        check(Math.abs(actual - expected) <= tolerance,
                reason + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean truth, String reason) {
        checks++;
        if (!truth) throw new AssertionError(reason);
    }
}
