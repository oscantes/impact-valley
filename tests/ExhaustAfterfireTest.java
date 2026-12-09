package com.impactvalley.mobile;

/** Verifies realistic exhaust afterfire timings across redline hold, lift-off, upshifts, and downshifts. */
public final class ExhaustAfterfireTest {
    private static final float STEP = 1f / 60f;

    public static void main(String[] args) {
        redlineHoldDoesNotBangForTenSeconds();
        smoothAnalogLiftOffStillTriggersOverrun();
        hardUpshiftBangsWhileGentleShiftStaysQuiet();
        downshiftDelaysPopUntilAfterBlip();
        System.out.println("Exhaust afterfire tests passed");
    }

    private static Simulation setupTunedCoupe(int ecuStage, int turboStage) {
        Simulation sim = new Simulation();
        sim.selectVehicle(2); // Sport Coupe
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        sim.car.z = 3000f;
        sim.car.y = Simulation.terrainHeight(0f, 3000f) + 1.075f;
        sim.car.upgradeEcu = ecuStage;
        sim.car.upgradeTurbo = turboStage;
        sim.car.manualGearbox = true;
        return sim;
    }

    private static void redlineHoldDoesNotBangForTenSeconds() {
        // Mild street tune (stage 1): initial bounce on hitting redline, then silent during 10s hold
        Simulation mild = setupTunedCoupe(1, 1);
        Simulation.Controls ctrl = new Simulation.Controls();
        ctrl.throttle = 1f;
        int mildEntryCount = 0;
        int mildSustainedCount = 0;
        int prevSeq = mild.car.afterfireCounter;
        float redlineTimer = 0f;
        for (int i = 0; i < 840; i++) { // 14s total in 1st gear
            mild.step(STEP, ctrl);
            boolean hitRedline = mild.car.rpm >= 7150f;
            if (hitRedline) redlineTimer += STEP;
            if (mild.car.afterfireCounter != prevSeq) {
                prevSeq = mild.car.afterfireCounter;
                if (redlineTimer <= 1.2f) mildEntryCount++;
                else mildSustainedCount++;
            }
        }
        check(redlineTimer >= 9.5f, "1st gear WOT should stay at redline >= 9.5s: " + redlineTimer);
        check(mildEntryCount >= 1 && mildEntryCount <= 4,
                "mild tune should fire brief redline-entry burst (1..4): " + mildEntryCount);
        check(mildSustainedCount == 0,
                "mild tune must not keep banging during 10s redline hold: " + mildSustainedCount);

        // Max race tune (stage 5): initial burst then only rare sporadic sputters, never continuous 10s barrage
        Simulation race = setupTunedCoupe(5, 5);
        int raceEntryCount = 0;
        int raceSustainedCount = 0;
        prevSeq = race.car.afterfireCounter;
        redlineTimer = 0f;
        for (int i = 0; i < 840; i++) {
            race.step(STEP, ctrl);
            boolean hitRedline = race.car.rpm >= 7550f;
            if (hitRedline) redlineTimer += STEP;
            if (race.car.afterfireCounter != prevSeq) {
                prevSeq = race.car.afterfireCounter;
                if (redlineTimer <= 1.2f) raceEntryCount++;
                else raceSustainedCount++;
            }
        }
        check(redlineTimer >= 9.5f, "race tune should stay at redline >= 9.5s: " + redlineTimer);
        check(raceEntryCount >= 2 && raceEntryCount <= 7,
                "race tune should fire crisp limiter-entry burst (2..7): " + raceEntryCount);
        check(raceSustainedCount <= 9,
                "race tune must not machine-gun bangs across 10s redline hold: " + raceSustainedCount);
    }

    private static void smoothAnalogLiftOffStillTriggersOverrun() {
        Simulation sim = setupTunedCoupe(3, 3);
        sim.car.manualGearbox = false;
        Simulation.Controls ctrl = new Simulation.Controls();
        ctrl.throttle = 0.90f;
        for (int i = 0; i < 240; i++) sim.step(STEP, ctrl);

        // Smooth 0.25s analog release (never drops >0.26 in a single 16ms frame)
        for (int i = 0; i < 15; i++) {
            ctrl.throttle = 0.90f * (1f - (i + 1) / 15f);
            sim.step(STEP, ctrl);
        }
        ctrl.throttle = 0f;
        int seqAtLift = sim.car.afterfireCounter;
        // First 45ms should respect manifold transit delay before firing overrun pops
        for (int i = 0; i < 3; i++) sim.step(STEP, ctrl);
        int popsDuringDelay = sim.car.afterfireCounter - seqAtLift;

        for (int i = 0; i < 120; i++) sim.step(STEP, ctrl);
        int popsOverCoast = sim.car.afterfireCounter - seqAtLift;
        check(popsDuringDelay <= 1, "overrun should wait briefly for exhaust transit: " + popsDuringDelay);
        check(popsOverCoast >= 2 && popsOverCoast <= 10,
                "smooth lift-off from high load should crackle 2..10 times: " + popsOverCoast);

        // Getting back on throttle stops overrun immediately
        ctrl.throttle = 0.45f;
        for (int i = 0; i < 6; i++) sim.step(STEP, ctrl);
        int seqOnThrottle = sim.car.afterfireCounter;
        for (int i = 0; i < 24; i++) sim.step(STEP, ctrl);
        check(sim.car.afterfireCounter == seqOnThrottle,
                "getting back on throttle must stop overrun pops immediately");
    }

    private static void hardUpshiftBangsWhileGentleShiftStaysQuiet() {
        Simulation hard = setupTunedCoupe(4, 3);
        Simulation.Controls ctrl = new Simulation.Controls();
        ctrl.throttle = 1f;
        for (int i = 0; i < 240 && hard.car.rpm < 6900f; i++) hard.step(STEP, ctrl);
        check(hard.car.rpm >= 6900f && hard.car.exhaustHeat > 0.25f,
                "hard pull should reach high rpm and heat: rpm=" + hard.car.rpm + " heat=" + hard.car.exhaustHeat);
        int seqBefore = hard.car.afterfireCounter;
        hard.requestShift(1);
        hard.step(STEP, ctrl);
        check(hard.car.gear == 2, "manual shift should enter 2nd gear");
        check(hard.car.afterfireCounter == seqBefore + 1 && hard.car.afterfireIntensity >= 0.55f,
                "high-RPM WOT upshift should fire a strong ignition-cut bang: count="
                        + (hard.car.afterfireCounter - seqBefore) + " int=" + hard.car.afterfireIntensity);

        Simulation gentle = setupTunedCoupe(1, 0);
        ctrl.throttle = 0.25f;
        for (int i = 0; i < 90; i++) gentle.step(STEP, ctrl);
        int gentleSeqBefore = gentle.car.afterfireCounter;
        gentle.requestShift(1);
        gentle.step(STEP, ctrl);
        check(gentle.car.afterfireCounter == gentleSeqBefore,
                "low-throttle gentle shift on mild build must not bang");
    }

    private static void downshiftDelaysPopUntilAfterBlip() {
        Simulation sim = setupTunedCoupe(3, 2);
        Simulation.Controls ctrl = new Simulation.Controls();
        ctrl.throttle = 0.95f;
        for (int i = 0; i < 200; i++) sim.step(STEP, ctrl);
        sim.requestShift(1);
        for (int i = 0; i < 80; i++) sim.step(STEP, ctrl);
        ctrl.throttle = 0f;
        ctrl.brake = 0.45f;
        for (int i = 0; i < 15; i++) sim.step(STEP, ctrl);
        int seqBefore = sim.car.afterfireCounter;
        sim.requestShift(-1);
        sim.step(STEP, ctrl);
        check(sim.car.afterfireCounter == seqBefore,
                "downshift should not bang on frame 0 before rev-match blip");
        for (int i = 0; i < 30; i++) sim.step(STEP, ctrl);
        check(sim.car.afterfireCounter > seqBefore,
                "downshift should burble/pop after rev-match blip settles");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
