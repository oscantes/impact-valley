package com.impactvalley.mobile;

/** Three independent tune slots per vehicle with measured proving-ground results. */
public final class GaragePresetCatalog {
    public static final int SLOTS_PER_VEHICLE = 3;

    public static final class Preset {
        public final int[] upgrades;
        public final int frontPressureKpa, rearPressureKpa, paint;
        public final int brakeBiasFrontPct, brakeForcePct, lsdLockPct, arbBalancePct, maxSteerAngleDeg;
        public final int frontWheelOffsetMm, rearWheelOffsetMm;
        public final int frontRideHeightMm, rearRideHeightMm;
        public final boolean abs, tractionControl, stabilityControl;
        public float zeroTo100Seconds = -1f;
        public float brake100to0Meters = -1f;
        public float skidpadScore = -1f;
        public float slalomSeconds = -1f;

        Preset(int[] upgrades, int frontPressureKpa, int rearPressureKpa,
               boolean abs, boolean tractionControl, boolean stabilityControl,
               int paint) {
            this(upgrades, frontPressureKpa, rearPressureKpa,
                    VehicleSetup.STOCK_BRAKE_BIAS_PCT, VehicleSetup.STOCK_LSD_LOCK_PCT,
                    VehicleSetup.STOCK_ARB_BALANCE_PCT, VehicleSetup.STOCK_STEER_ANGLE_DEG,
                    abs, tractionControl, stabilityControl, paint);
        }

        Preset(int[] upgrades, int frontPressureKpa, int rearPressureKpa,
               int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
               boolean abs, boolean tractionControl, boolean stabilityControl,
               int paint) {
            this(upgrades, frontPressureKpa, rearPressureKpa,
                    brakeBiasFrontPct, lsdLockPct, arbBalancePct,
                    VehicleSetup.STOCK_STEER_ANGLE_DEG,
                    abs, tractionControl, stabilityControl, paint);
        }

        Preset(int[] upgrades, int frontPressureKpa, int rearPressureKpa,
               int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
               int maxSteerAngleDeg,
               boolean abs, boolean tractionControl, boolean stabilityControl,
               int paint) {
            this(upgrades, frontPressureKpa, rearPressureKpa,
                    brakeBiasFrontPct, lsdLockPct, arbBalancePct, maxSteerAngleDeg,
                    VehicleSetup.STOCK_WHEEL_OFFSET_MM, VehicleSetup.STOCK_WHEEL_OFFSET_MM,
                    abs, tractionControl, stabilityControl, paint);
        }

        Preset(int[] upgrades, int frontPressureKpa, int rearPressureKpa,
               int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
               int maxSteerAngleDeg, int frontWheelOffsetMm, int rearWheelOffsetMm,
               boolean abs, boolean tractionControl, boolean stabilityControl,
               int paint) {
            this(upgrades, frontPressureKpa, rearPressureKpa,
                    brakeBiasFrontPct, lsdLockPct, arbBalancePct, maxSteerAngleDeg,
                    frontWheelOffsetMm, rearWheelOffsetMm,
                    VehicleSetup.STOCK_RIDE_HEIGHT_MM, VehicleSetup.STOCK_RIDE_HEIGHT_MM,
                    abs, tractionControl, stabilityControl, paint);
        }

        Preset(int[] upgrades, int frontPressureKpa, int rearPressureKpa,
               int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
               int maxSteerAngleDeg, int frontWheelOffsetMm, int rearWheelOffsetMm,
               int frontRideHeightMm, int rearRideHeightMm,
               boolean abs, boolean tractionControl, boolean stabilityControl,
               int paint) {
            this(upgrades, frontPressureKpa, rearPressureKpa,
                    brakeBiasFrontPct, VehicleSetup.STOCK_BRAKE_FORCE_PCT, lsdLockPct, arbBalancePct,
                    maxSteerAngleDeg, frontWheelOffsetMm, rearWheelOffsetMm,
                    frontRideHeightMm, rearRideHeightMm,
                    abs, tractionControl, stabilityControl, paint);
        }

        Preset(int[] upgrades, int frontPressureKpa, int rearPressureKpa,
               int brakeBiasFrontPct, int brakeForcePct, int lsdLockPct, int arbBalancePct,
               int maxSteerAngleDeg, int frontWheelOffsetMm, int rearWheelOffsetMm,
               int frontRideHeightMm, int rearRideHeightMm,
               boolean abs, boolean tractionControl, boolean stabilityControl,
               int paint) {
            if (upgrades == null || upgrades.length != VehicleUpgradeCatalog.PART_COUNT)
                throw new IllegalArgumentException("one stage per upgrade is required");
            this.upgrades = upgrades.clone();
            for (int i = 0; i < this.upgrades.length; i++)
                this.upgrades[i] = clamp(this.upgrades[i], 0, VehicleUpgradeCatalog.MAX_STAGE);
            this.frontPressureKpa = VehicleSetup.normalizePressure(frontPressureKpa);
            this.rearPressureKpa = VehicleSetup.normalizePressure(rearPressureKpa);
            this.brakeBiasFrontPct = VehicleSetup.normalizeBrakeBias(brakeBiasFrontPct);
            this.brakeForcePct = VehicleSetup.normalizeBrakeForce(brakeForcePct);
            this.lsdLockPct = VehicleSetup.normalizeLsdLock(lsdLockPct);
            this.arbBalancePct = VehicleSetup.normalizeArbBalance(arbBalancePct);
            this.maxSteerAngleDeg = VehicleSetup.normalizeSteerAngle(maxSteerAngleDeg);
            this.frontWheelOffsetMm = VehicleSetup.normalizeWheelOffsetMm(frontWheelOffsetMm);
            this.rearWheelOffsetMm = VehicleSetup.normalizeWheelOffsetMm(rearWheelOffsetMm);
            this.frontRideHeightMm = VehicleSetup.normalizeRideHeightMm(frontRideHeightMm);
            this.rearRideHeightMm = VehicleSetup.normalizeRideHeightMm(rearRideHeightMm);
            this.abs = abs;
            this.tractionControl = tractionControl;
            this.stabilityControl = stabilityControl;
            this.paint = clamp(paint, 0, 4);
        }

        public Preset copy() {
            Preset copy = new Preset(upgrades, frontPressureKpa, rearPressureKpa,
                    brakeBiasFrontPct, brakeForcePct, lsdLockPct, arbBalancePct, maxSteerAngleDeg,
                    frontWheelOffsetMm, rearWheelOffsetMm,
                    frontRideHeightMm, rearRideHeightMm,
                    abs, tractionControl, stabilityControl, paint);
            copy.zeroTo100Seconds = zeroTo100Seconds;
            copy.brake100to0Meters = brake100to0Meters;
            copy.skidpadScore = skidpadScore;
            copy.slalomSeconds = slalomSeconds;
            return copy;
        }

        /** Results belong to a tune only while every adjustable part still matches. */
        public boolean matches(int[] stages, VehicleSetup setup, int paintIndex) {
            if (stages == null || setup == null || stages.length != upgrades.length)
                return false;
            if (frontPressureKpa != setup.frontColdPressureKpa
                    || rearPressureKpa != setup.rearColdPressureKpa
                    || brakeBiasFrontPct != setup.brakeBiasFrontPct
                    || brakeForcePct != setup.brakeForcePct
                    || lsdLockPct != setup.lsdLockPct
                    || arbBalancePct != setup.arbBalancePct
                    || maxSteerAngleDeg != setup.maxSteerAngleDeg
                    || frontWheelOffsetMm != setup.frontWheelOffsetMm
                    || rearWheelOffsetMm != setup.rearWheelOffsetMm
                    || frontRideHeightMm != setup.frontRideHeightMm
                    || rearRideHeightMm != setup.rearRideHeightMm
                    || abs != setup.absEnabled
                    || tractionControl != setup.tractionControlEnabled
                    || stabilityControl != setup.stabilityControlEnabled
                    || paint != paintIndex) return false;
            for (int i = 0; i < upgrades.length; i++)
                if (upgrades[i] != stages[i]) return false;
            return true;
        }
    }

    private final Preset[][] presets = new Preset[VehicleUpgradeCatalog.VEHICLE_COUNT]
            [SLOTS_PER_VEHICLE];

    public Preset get(int vehicle, int slot) {
        check(vehicle, slot);
        Preset preset = presets[vehicle][slot];
        return preset == null ? null : preset.copy();
    }

    public void put(int vehicle, int slot, Preset preset) {
        check(vehicle, slot);
        presets[vehicle][slot] = preset == null ? null : preset.copy();
    }

    public void save(int vehicle, int slot, int[] upgrades, VehicleSetup setup,
                     int paint) {
        check(vehicle, slot);
        if (setup == null) throw new NullPointerException("setup");
        Preset old = presets[vehicle][slot];
        Preset next = new Preset(upgrades, setup.frontColdPressureKpa,
                setup.rearColdPressureKpa, setup.brakeBiasFrontPct,
                setup.brakeForcePct, setup.lsdLockPct, setup.arbBalancePct,
                setup.maxSteerAngleDeg, setup.frontWheelOffsetMm, setup.rearWheelOffsetMm,
                setup.frontRideHeightMm, setup.rearRideHeightMm,
                setup.absEnabled, setup.tractionControlEnabled,
                setup.stabilityControlEnabled, paint);
        // Saving an unchanged setup retains its measured results. Changing any
        // part creates a new tune, so old benchmark times cannot be reused.
        if (old != null && old.matches(upgrades, setup, paint)) {
            next.zeroTo100Seconds = old.zeroTo100Seconds;
            next.brake100to0Meters = old.brake100to0Meters;
            next.skidpadScore = old.skidpadScore;
            next.slalomSeconds = old.slalomSeconds;
        }
        presets[vehicle][slot] = next;
    }

    public void recordAcceleration(int vehicle, int slot, float seconds) {
        Preset preset = require(vehicle, slot);
        if (seconds > 0f && Float.isFinite(seconds)
                && (preset.zeroTo100Seconds < 0f || seconds < preset.zeroTo100Seconds))
            preset.zeroTo100Seconds = seconds;
    }

    public void recordBraking(int vehicle, int slot, float meters) {
        Preset preset = require(vehicle, slot);
        if (meters > 0f && Float.isFinite(meters)
                && (preset.brake100to0Meters < 0f || meters < preset.brake100to0Meters))
            preset.brake100to0Meters = meters;
    }

    public void recordSkidpad(int vehicle, int slot, float score) {
        Preset preset = require(vehicle, slot);
        if (score >= 0f && Float.isFinite(score) && score > preset.skidpadScore)
            preset.skidpadScore = score;
    }

    public void recordSlalom(int vehicle, int slot, float seconds) {
        Preset preset = require(vehicle, slot);
        if (seconds > 0f && Float.isFinite(seconds)
                && (preset.slalomSeconds < 0f || seconds < preset.slalomSeconds))
            preset.slalomSeconds = seconds;
    }

    private Preset require(int vehicle, int slot) {
        check(vehicle, slot);
        if (presets[vehicle][slot] == null)
            throw new IllegalStateException("preset slot is empty");
        return presets[vehicle][slot];
    }

    private static void check(int vehicle, int slot) {
        if (vehicle < 0 || vehicle >= VehicleUpgradeCatalog.VEHICLE_COUNT
                || slot < 0 || slot >= SLOTS_PER_VEHICLE)
            throw new IndexOutOfBoundsException("vehicle " + vehicle + ", slot " + slot);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
