package com.impactvalley.mobile;

/** Saved tunes keep their own parts and measured results across vehicle slots. */
public final class GaragePresetCatalogTest {
    public static void main(String[] args) {
        GaragePresetCatalog catalog = new GaragePresetCatalog();
        VehicleSetup setup = new VehicleSetup(230, 250, true, false, true);
        setup.setBrakeForcePct(85);
        setup.setWheelOffsetMm(0, -70);
        setup.setWheelOffsetMm(1, -60);
        setup.setRideHeightMm(0, -50);
        setup.setRideHeightMm(1, -40);
        int[] stages = new int[VehicleUpgradeCatalog.PART_COUNT];
        stages[5] = 4;
        stages[3] = 3;
        catalog.save(2, 1, stages, setup, 3);
        stages[5] = 0;
        GaragePresetCatalog.Preset saved = catalog.get(2, 1);
        check(saved.upgrades[5] == 4, "saving must copy the upgrade array");
        check(saved.brakeForcePct == 85, "saving must preserve brake force percentage");
        check(saved.frontWheelOffsetMm == -70 && saved.rearWheelOffsetMm == -60,
                "saving must preserve front and rear wheel offsets");
        check(saved.frontRideHeightMm == -50 && saved.rearRideHeightMm == -40,
                "saving must preserve front and rear ride heights");
        saved.upgrades[5] = 1;
        check(catalog.get(2, 1).upgrades[5] == 4,
                "UI snapshots must not mutate the saved tune");
        check(catalog.get(2, 0) == null && catalog.get(1, 1) == null,
                "slots and vehicles must be independent");

        catalog.recordAcceleration(2, 1, 5.8f);
        catalog.recordAcceleration(2, 1, 6.2f);
        catalog.recordBraking(2, 1, 41.5f);
        catalog.recordBraking(2, 1, 39.8f);
        catalog.recordSkidpad(2, 1, 72f);
        catalog.recordSkidpad(2, 1, 60f);
        catalog.recordSlalom(2, 1, 24f);
        catalog.recordSlalom(2, 1, 22.5f);
        saved = catalog.get(2, 1);
        check(saved.zeroTo100Seconds == 5.8f && saved.brake100to0Meters == 39.8f,
                "lower acceleration and stopping results are best");
        check(saved.skidpadScore == 72f && saved.slalomSeconds == 22.5f,
                "higher skidpad score and lower slalom time are best");

        int[] sameTune = saved.upgrades.clone();
        catalog.save(2, 1, sameTune, setup, 3);
        check(catalog.get(2, 1).zeroTo100Seconds == 5.8f,
                "saving an unchanged setup must retain its benchmark");
        setup.setBrakeForcePct(110);
        check(!catalog.get(2, 1).matches(sameTune, setup, 3),
                "changing brake force must invalidate the loaded preset");
        setup.setBrakeForcePct(85);
        sameTune[5] = 5;
        catalog.save(2, 1, sameTune, setup, 3);
        check(catalog.get(2, 1).zeroTo100Seconds < 0f,
                "changing the tune must discard its prior benchmark");
        check(!catalog.get(2, 1).matches(saved.upgrades, setup, 3),
                "a changed upgrade must invalidate the loaded preset");
        System.out.println("Garage preset catalog tests passed");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
