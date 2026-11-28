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
        TireModel.State stock = new TireModel.State();
        TireModel.State upgraded = new TireModel.State();
        for (int tick = 0; tick < 30 * 120; tick++) {
            TireModel.step(stock, 3, STEP, 4000f, 20f, 2.5f, 34f, .86f, 0);
            TireModel.step(upgraded, 3, STEP, 4000f, 20f, 2.5f, 34f, .86f, 5);
        }
        check(upgraded.wear[3] < stock.wear[3] * .7f,
                "top tire upgrade should extend tread life under the same slip");
        check(TireModel.gripMultiplier(upgraded, 3, 5)
                        > TireModel.gripMultiplier(stock, 3, 0) * 1.2f,
                "top tire upgrade should provide a measurable grip gain");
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
