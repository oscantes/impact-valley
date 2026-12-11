package com.impactvalley.mobile;

/** Fixed-step tire behavior tests without Android classes or the renderer. */
public final class TireModelTest {
    private static final float STEP = 1f / 120f;

    public static void main(String[] args) {
        cruisingWarmsTireAndPressure();
        burnoutHeatsAndWearsTread();
        punctureLeaksUntilRepaired();
        upgradeImprovesGripAndDurability();
        airborneTireDoesNotWear();
        rollingResistanceRespondsToRoadAndPressure();
        fixedStepRatesAreStable();
        System.out.println("Tire model tests passed");
    }

    private static void cruisingWarmsTireAndPressure() {
        TireModel.State state = new TireModel.State();
        float coldGrip = TireModel.gripMultiplier(state, 0, 0);
        for (int tick = 0; tick < 180 * 120; tick++) {
            TireModel.step(state, 0, STEP, 4000f, 30f, 0f, 30f, 1.07f, 0);
        }
        check(state.treadC[0] > TireModel.AMBIENT_C + 5f,
                "cruising should warm the contact patch");
        check(state.carcassC[0] > TireModel.AMBIENT_C + 7f,
                "rolling deflection should warm the casing");
        check(state.pressureKpa[0] > TireModel.DEFAULT_COLD_PRESSURE_KPA,
                "warm inflation pressure should rise");
        check(TireModel.gripMultiplier(state, 0, 0) > coldGrip,
                "normal warmup should improve cold tire grip");
        check(state.wear[0] > 0f && state.wear[0] < .005f,
                "clean highway cruising should wear slowly");
    }

    private static void burnoutHeatsAndWearsTread() {
        TireModel.State state = new TireModel.State();
        float freshGrip = TireModel.gripMultiplier(state, 2, 0);
        for (int tick = 0; tick < 50 * 120; tick++) {
            TireModel.step(state, 2, STEP, 4200f, 0f, 0f, 45f, 1.07f, 0);
        }
        float hotGrip = TireModel.gripMultiplier(state, 2, 0);
        check(state.treadC[2] > 95f, "stationary wheel spin should heat tread");
        check(state.wear[2] > .25f, "a sustained burnout should visibly wear tread");
        check(hotGrip < freshGrip * .88f,
                "hot, worn tire should have less grip than fresh tire");
        float peakTread = state.treadC[2];
        for (int tick = 0; tick < 90 * 120; tick++) {
            TireModel.step(state, 2, STEP, 0f, 0f, 0f, 0f, 1.07f, 0);
        }
        check(state.treadC[2] < peakTread - 20f,
                "tread should cool after the burnout ends");
        check(state.wear[2] >= .25f, "cooling cannot restore worn rubber");
    }

    private static void punctureLeaksUntilRepaired() {
        TireModel.State state = new TireModel.State();
        TireModel.applyImpact(state, 1, 1f);
        check(state.sidewallDamage[1] > .3f,
                "major wheel hit should damage the sidewall");
        check(state.leakRatePerSecond[1] > 0f,
                "major wheel hit should puncture the tire");
        for (int tick = 0; tick < 60 * 120; tick++) {
            TireModel.step(state, 1, STEP, 0f, 0f, 0f, 0f, 1.07f, 0);
        }
        float lowPressure = state.pressureKpa[1];
        check(lowPressure < 140f,
                "punctured tire should lose pressure over one minute: " + lowPressure);
        check(TireModel.gripMultiplier(state, 1, 0)
                        < TireModel.gripMultiplier(state, 0, 0) * .8f,
                "puncture and sidewall damage should reduce grip");
        TireModel.inflate(state, 1, 230f);
        check(Math.abs(state.pressureKpa[1] - 230f) < .01f,
                "warm inflation should reach requested current pressure");
        for (int tick = 0; tick < 30 * 120; tick++) {
            TireModel.step(state, 1, STEP, 0f, 0f, 0f, 0f, 1.07f, 0);
        }
        check(state.pressureKpa[1] < 180f,
                "inflation should not seal a punctured sidewall");
        state.repairWheel(1);
        check(state.pressureKpa[1] == TireModel.DEFAULT_COLD_PRESSURE_KPA
                        && state.leakRatePerSecond[1] == 0f
                        && state.sidewallDamage[1] == 0f,
                "repair should restore one tire without replacing all four");
    }

    private static void upgradeImprovesGripAndDurability() {
        TireModel.State standard = new TireModel.State();
        TireModel.State rally = new TireModel.State();
        TireModel.State sport = new TireModel.State();
        TireModel.State raceSlick = new TireModel.State();
        for (int tick = 0; tick < 30 * 120; tick++) {
            TireModel.step(standard, 3, STEP, 4000f, 20f, 2.5f, 34f, .86f,
                    TireModel.COMPOUND_STANDARD);
            TireModel.step(rally, 3, STEP, 4000f, 20f, 2.5f, 34f, .86f,
                    TireModel.COMPOUND_RALLY);
            TireModel.step(sport, 3, STEP, 4000f, 20f, 2.5f, 34f, .86f,
                    TireModel.COMPOUND_SPORT);
            TireModel.step(raceSlick, 3, STEP, 4000f, 20f, 2.5f, 34f, .86f,
                    TireModel.COMPOUND_RACE_SLICK);
        }
        // BeamNG-style compound trade-off: softer race slicks deliver much higher
        // dry tarmac grip and stiffer sidewalls, while wearing faster than
        // touring/rally compounds and giving up gravel traction to rally tires.
        check(raceSlick.wear[3] > standard.wear[3] * 1.25f,
                "softer race slicks should wear faster under sustained slip than standard rubber");
        check(rally.wear[3] <= standard.wear[3],
                "reinforced rally tires should be at least as durable as standard tires");
        check(TireModel.gripMultiplier(raceSlick, 3, TireModel.COMPOUND_RACE_SLICK)
                        > TireModel.gripMultiplier(sport, 3, TireModel.COMPOUND_SPORT) * 1.15f
                        && TireModel.gripMultiplier(sport, 3, TireModel.COMPOUND_SPORT)
                        > TireModel.gripMultiplier(standard, 3, TireModel.COMPOUND_STANDARD) * 1.05f,
                "race slicks should clearly outperform sport and standard tires on dry tarmac");
        float rallyGravel = TireModel.gripMultiplier(new TireModel.State(), 0, TireModel.COMPOUND_RALLY)
                * TireModel.surfaceGripScale(TireModel.COMPOUND_RALLY, 0f, 1f);
        float slickGravel = TireModel.gripMultiplier(new TireModel.State(), 0, TireModel.COMPOUND_RACE_SLICK)
                * TireModel.surfaceGripScale(TireModel.COMPOUND_RACE_SLICK, 0f, 1f);
        check(rallyGravel > slickGravel * 1.25f,
                "rally tires should substantially outperform race slicks on gravel");
        check(TireModel.corneringStiffnessScale(TireModel.COMPOUND_RACE_SLICK)
                        > TireModel.corneringStiffnessScale(TireModel.COMPOUND_STANDARD),
                "race slicks should have stiffer sidewalls than standard tires");

        // Dedicated rain compound: cools & lasts in wet weather, overheats & wears fast on dry tarmac.
        TireModel.State wetDry = new TireModel.State();
        TireModel.State wetRain = new TireModel.State();
        for (int tick = 0; tick < 30 * 120; tick++) {
            TireModel.step(wetDry, 0, STEP, 4000f, 24f, 3.0f, 36f, 1.07f,
                    TireModel.COMPOUND_WET, 0f);
            TireModel.step(wetRain, 0, STEP, 4000f, 24f, 3.0f, 36f, 1.07f,
                    TireModel.COMPOUND_WET, 1f);
        }
        check(wetDry.treadC[0] > wetRain.treadC[0] + 10f,
                "wet tires should run significantly hotter on dry tarmac than in rain");
        check(wetDry.wear[0] > wetRain.wear[0] * 1.6f,
                "wet tires should wear much faster on dry tarmac than on wet roads");
        check(TireModel.gripMultiplier(wetRain, 0, TireModel.COMPOUND_WET)
                        > TireModel.gripMultiplier(wetDry, 0, TireModel.COMPOUND_WET),
                "overheated wet tires on dry tarmac should lose grip relative to rain-cooled wet tires");
    }

    private static void airborneTireDoesNotWear() {
        TireModel.State state = new TireModel.State();
        for (int tick = 0; tick < 60 * 120; tick++) {
            TireModel.step(state, 0, STEP, 0f, 35f, 0f, 100f, .65f, 0);
        }
        check(state.wear[0] == 0f,
                "an airborne wheel cannot scrape tread against the ground");
        check(state.treadC[0] == TireModel.AMBIENT_C,
                "free wheel spin alone should not create contact heat");
    }

    private static void rollingResistanceRespondsToRoadAndPressure() {
        TireModel.State state = new TireModel.State();
        float paved = TireModel.rollingResistanceN(state, 0, 4000f, 25f, 1.07f);
        float grass = TireModel.rollingResistanceN(state, 0, 4000f, 25f, .65f);
        check(paved < 0f && grass < paved * 2f,
                "rough ground should cost substantially more rolling force");
        TireModel.applyImpact(state, 0, 1f);
        for (int tick = 0; tick < 80 * 120; tick++) {
            TireModel.step(state, 0, STEP, 0f, 0f, 0f, 0f, 1.07f, 0);
        }
        float flat = TireModel.rollingResistanceN(state, 0, 4000f, 25f, 1.07f);
        check(flat < paved * 1.5f,
                "low pressure should increase rolling resistance");
        check(TireModel.rollingResistanceN(state, 0, 4000f, -25f, 1.07f) > 0f,
                "rolling resistance should oppose reverse travel too");
        check(TireModel.rollingResistanceN(state, 0, 4000f, 0f, 1.07f) == 0f,
                "stationary tire should have no rolling drag force");
    }

    private static void fixedStepRatesAreStable() {
        TireModel.State at120Hz = new TireModel.State();
        TireModel.State at60Hz = new TireModel.State();
        for (int tick = 0; tick < 40 * 120; tick++) {
            TireModel.step(at120Hz, 0, STEP, 3900f, 24f, 1.2f, 28f, .86f, 2);
        }
        for (int tick = 0; tick < 40 * 60; tick++) {
            TireModel.step(at60Hz, 0, 1f / 60f, 3900f, 24f, 1.2f, 28f, .86f, 2);
        }
        check(Math.abs(at120Hz.treadC[0] - at60Hz.treadC[0]) < .15f,
                "temperature should be stable across common fixed-step rates");
        check(Math.abs(at120Hz.wear[0] - at60Hz.wear[0]) < .001f,
                "wear should be stable across common fixed-step rates");
        check(Float.isFinite(at120Hz.pressureKpa[0])
                        && Float.isFinite(at120Hz.treadC[0]),
                "long fixed-step runs should remain finite");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
