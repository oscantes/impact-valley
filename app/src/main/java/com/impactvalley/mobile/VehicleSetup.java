package com.impactvalley.mobile;

/** Driver-adjustable tire inflation, chassis balance, diff, brakes, and assists. */
final class VehicleSetup {
    static final int MIN_PRESSURE_KPA = 180;
    static final int MAX_PRESSURE_KPA = 280;
    static final int PRESSURE_STEP_KPA = 10;
    static final int STOCK_PRESSURE_KPA = 230;

    static final int MIN_BRAKE_BIAS_PCT = 55;
    static final int MAX_BRAKE_BIAS_PCT = 85;
    static final int BRAKE_BIAS_STEP_PCT = 5;
    static final int STOCK_BRAKE_BIAS_PCT = 75;

    static final int MIN_BRAKE_FORCE_PCT = 50;
    static final int MAX_BRAKE_FORCE_PCT = 130;
    static final int BRAKE_FORCE_STEP_PCT = 5;
    static final int STOCK_BRAKE_FORCE_PCT = 100;

    static final int MIN_LSD_LOCK_PCT = 0;
    static final int MAX_LSD_LOCK_PCT = 100;
    static final int LSD_LOCK_STEP_PCT = 10;
    static final int STOCK_LSD_LOCK_PCT = 40;

    static final int MIN_ARB_BALANCE_PCT = -30;
    static final int MAX_ARB_BALANCE_PCT = 30;
    static final int ARB_BALANCE_STEP_PCT = 10;
    static final int STOCK_ARB_BALANCE_PCT = 10;

    static final int MIN_STEER_ANGLE_DEG = 16;
    static final int MAX_STEER_ANGLE_DEG = 40;
    static final int STEER_ANGLE_STEP_DEG = 2;
    static final int STOCK_STEER_ANGLE_DEG = 28;

    static final int MIN_WHEEL_OFFSET_MM = -100;
    static final int MAX_WHEEL_OFFSET_MM = 100;
    static final int WHEEL_OFFSET_STEP_MM = 10;
    static final int STOCK_WHEEL_OFFSET_MM = 0;

    static final int MIN_RIDE_HEIGHT_MM = -80;
    static final int MAX_RIDE_HEIGHT_MM = 80;
    static final int RIDE_HEIGHT_STEP_MM = 10;
    static final int STOCK_RIDE_HEIGHT_MM = 0;

    int frontColdPressureKpa;
    int rearColdPressureKpa;
    int brakeBiasFrontPct;
    int brakeForcePct;
    int lsdLockPct;
    int arbBalancePct;
    int maxSteerAngleDeg;
    int frontWheelOffsetMm;
    int rearWheelOffsetMm;
    int frontRideHeightMm;
    int rearRideHeightMm;
    boolean absEnabled;
    boolean tractionControlEnabled;
    boolean stabilityControlEnabled;

    VehicleSetup(int frontPressureKpa, int rearPressureKpa,
                 boolean absEnabled, boolean tractionControlEnabled,
                 boolean stabilityControlEnabled) {
        this(frontPressureKpa, rearPressureKpa,
                STOCK_BRAKE_BIAS_PCT, STOCK_LSD_LOCK_PCT, STOCK_ARB_BALANCE_PCT,
                STOCK_STEER_ANGLE_DEG, STOCK_WHEEL_OFFSET_MM, STOCK_WHEEL_OFFSET_MM,
                STOCK_RIDE_HEIGHT_MM, STOCK_RIDE_HEIGHT_MM,
                absEnabled, tractionControlEnabled, stabilityControlEnabled);
    }

    VehicleSetup(int frontPressureKpa, int rearPressureKpa,
                 int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
                 boolean absEnabled, boolean tractionControlEnabled,
                 boolean stabilityControlEnabled) {
        this(frontPressureKpa, rearPressureKpa,
                brakeBiasFrontPct, lsdLockPct, arbBalancePct,
                STOCK_STEER_ANGLE_DEG, STOCK_WHEEL_OFFSET_MM, STOCK_WHEEL_OFFSET_MM,
                STOCK_RIDE_HEIGHT_MM, STOCK_RIDE_HEIGHT_MM,
                absEnabled, tractionControlEnabled, stabilityControlEnabled);
    }

    VehicleSetup(int frontPressureKpa, int rearPressureKpa,
                 int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
                 int maxSteerAngleDeg,
                 boolean absEnabled, boolean tractionControlEnabled,
                 boolean stabilityControlEnabled) {
        this(frontPressureKpa, rearPressureKpa,
                brakeBiasFrontPct, lsdLockPct, arbBalancePct,
                maxSteerAngleDeg, STOCK_WHEEL_OFFSET_MM, STOCK_WHEEL_OFFSET_MM,
                STOCK_RIDE_HEIGHT_MM, STOCK_RIDE_HEIGHT_MM,
                absEnabled, tractionControlEnabled, stabilityControlEnabled);
    }

    VehicleSetup(int frontPressureKpa, int rearPressureKpa,
                 int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
                 int maxSteerAngleDeg, int frontWheelOffsetMm, int rearWheelOffsetMm,
                 boolean absEnabled, boolean tractionControlEnabled,
                 boolean stabilityControlEnabled) {
        this(frontPressureKpa, rearPressureKpa,
                brakeBiasFrontPct, lsdLockPct, arbBalancePct,
                maxSteerAngleDeg, frontWheelOffsetMm, rearWheelOffsetMm,
                STOCK_RIDE_HEIGHT_MM, STOCK_RIDE_HEIGHT_MM,
                absEnabled, tractionControlEnabled, stabilityControlEnabled);
    }

    VehicleSetup(int frontPressureKpa, int rearPressureKpa,
                 int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
                 int maxSteerAngleDeg, int frontWheelOffsetMm, int rearWheelOffsetMm,
                 int frontRideHeightMm, int rearRideHeightMm,
                 boolean absEnabled, boolean tractionControlEnabled,
                 boolean stabilityControlEnabled) {
        this(frontPressureKpa, rearPressureKpa,
                brakeBiasFrontPct, STOCK_BRAKE_FORCE_PCT, lsdLockPct, arbBalancePct,
                maxSteerAngleDeg, frontWheelOffsetMm, rearWheelOffsetMm,
                frontRideHeightMm, rearRideHeightMm,
                absEnabled, tractionControlEnabled, stabilityControlEnabled);
    }

    VehicleSetup(int frontPressureKpa, int rearPressureKpa,
                 int brakeBiasFrontPct, int brakeForcePct, int lsdLockPct, int arbBalancePct,
                 int maxSteerAngleDeg, int frontWheelOffsetMm, int rearWheelOffsetMm,
                 int frontRideHeightMm, int rearRideHeightMm,
                 boolean absEnabled, boolean tractionControlEnabled,
                 boolean stabilityControlEnabled) {
        frontColdPressureKpa = normalizePressure(frontPressureKpa);
        rearColdPressureKpa = normalizePressure(rearPressureKpa);
        this.brakeBiasFrontPct = normalizeBrakeBias(brakeBiasFrontPct);
        this.brakeForcePct = normalizeBrakeForce(brakeForcePct);
        this.lsdLockPct = normalizeLsdLock(lsdLockPct);
        this.arbBalancePct = normalizeArbBalance(arbBalancePct);
        this.maxSteerAngleDeg = normalizeSteerAngle(maxSteerAngleDeg);
        this.frontWheelOffsetMm = normalizeWheelOffsetMm(frontWheelOffsetMm);
        this.rearWheelOffsetMm = normalizeWheelOffsetMm(rearWheelOffsetMm);
        this.frontRideHeightMm = normalizeRideHeightMm(frontRideHeightMm);
        this.rearRideHeightMm = normalizeRideHeightMm(rearRideHeightMm);
        this.absEnabled = absEnabled;
        this.tractionControlEnabled = tractionControlEnabled;
        this.stabilityControlEnabled = stabilityControlEnabled;
    }

    int setPressure(int axle, int requestedKpa) {
        int pressure = normalizePressure(requestedKpa);
        if (axle == 0) frontColdPressureKpa = pressure;
        else if (axle == 1) rearColdPressureKpa = pressure;
        else throw new IllegalArgumentException("axle must be front or rear");
        return pressure;
    }

    int setBrakeBiasFrontPct(int requestedPct) {
        brakeBiasFrontPct = normalizeBrakeBias(requestedPct);
        return brakeBiasFrontPct;
    }

    int setBrakeForcePct(int requestedPct) {
        brakeForcePct = normalizeBrakeForce(requestedPct);
        return brakeForcePct;
    }

    int setLsdLockPct(int requestedPct) {
        lsdLockPct = normalizeLsdLock(requestedPct);
        return lsdLockPct;
    }

    int setArbBalancePct(int requestedPct) {
        arbBalancePct = normalizeArbBalance(requestedPct);
        return arbBalancePct;
    }

    int setMaxSteerAngleDeg(int requestedDeg) {
        maxSteerAngleDeg = normalizeSteerAngle(requestedDeg);
        return maxSteerAngleDeg;
    }

    int setWheelOffsetMm(int axle, int requestedMm) {
        int offset = normalizeWheelOffsetMm(requestedMm);
        if (axle == 0) frontWheelOffsetMm = offset;
        else if (axle == 1) rearWheelOffsetMm = offset;
        else throw new IllegalArgumentException("axle must be front or rear");
        return offset;
    }

    int setRideHeightMm(int axle, int requestedMm) {
        int height = normalizeRideHeightMm(requestedMm);
        if (axle == 0) frontRideHeightMm = height;
        else if (axle == 1) rearRideHeightMm = height;
        else throw new IllegalArgumentException("axle must be front or rear");
        return height;
    }

    void resetHandlingToStock() {
        frontColdPressureKpa = STOCK_PRESSURE_KPA;
        rearColdPressureKpa = STOCK_PRESSURE_KPA;
        brakeBiasFrontPct = STOCK_BRAKE_BIAS_PCT;
        brakeForcePct = STOCK_BRAKE_FORCE_PCT;
        lsdLockPct = STOCK_LSD_LOCK_PCT;
        arbBalancePct = STOCK_ARB_BALANCE_PCT;
        maxSteerAngleDeg = STOCK_STEER_ANGLE_DEG;
        frontWheelOffsetMm = STOCK_WHEEL_OFFSET_MM;
        rearWheelOffsetMm = STOCK_WHEEL_OFFSET_MM;
        frontRideHeightMm = STOCK_RIDE_HEIGHT_MM;
        rearRideHeightMm = STOCK_RIDE_HEIGHT_MM;
    }

    void apply(Simulation.Car car) {
        applyPressure(car, 0);
        applyPressure(car, 1);
        applyHandling(car);
        applyAssists(car);
    }

    void applyHandling(Simulation.Car car) {
        car.brakeBiasFront = brakeBiasFrontPct / 100f;
        car.brakeForce = brakeForcePct / 100f;
        car.lsdLock = lsdLockPct / 100f;
        car.arbBalance = arbBalancePct / 100f;
        car.maxSteerAngleDeg = maxSteerAngleDeg;
        car.frontWheelOffsetMm = frontWheelOffsetMm;
        car.rearWheelOffsetMm = rearWheelOffsetMm;
        car.frontRideHeightMm = frontRideHeightMm;
        car.rearRideHeightMm = rearRideHeightMm;
        Simulation.syncStrutRideHeight(car);
    }

    void applyPressure(Simulation.Car car, int axle) {
        if (axle != 0 && axle != 1)
            throw new IllegalArgumentException("axle must be front or rear");
        int pressure = axle == 0 ? frontColdPressureKpa : rearColdPressureKpa;
        for (int wheel = axle * 2; wheel < axle * 2 + 2; wheel++) {
            TireModel.State tires = car.tires;
            tires.coldPressureKpa[wheel] = pressure;
            float casingC = tires.carcassC[wheel];
            float warmGaugeKpa = (pressure + 101.325f)
                    * (casingC + 273.15f)
                    / (TireModel.AMBIENT_C + 273.15f) - 101.325f;
            // Inflate changes only gas mass. Damage, tread wear and an existing
            // leak remain, while hot tires receive the correct cold gas mass.
            TireModel.inflate(tires, wheel, Math.min(320f, warmGaugeKpa));
            if (warmGaugeKpa > 320f) {
                // Inflate caps its requested current pressure at 320 kPa. A
                // hot tire may legitimately exceed that with a 280 kPa cold fill.
                tires.gasFraction[wheel] = 1f;
                tires.pressureKpa[wheel] = Math.min(400f, warmGaugeKpa);
            }
        }
    }

    void applyAssists(Simulation.Car car) {
        car.absEnabled = absEnabled;
        car.tractionControlEnabled = tractionControlEnabled;
        car.stabilityControlEnabled = stabilityControlEnabled;
    }

    static int normalizePressure(int requestedKpa) {
        int bounded = Math.max(MIN_PRESSURE_KPA,
                Math.min(MAX_PRESSURE_KPA, requestedKpa));
        return MIN_PRESSURE_KPA + Math.round(
                (bounded - MIN_PRESSURE_KPA) / (float) PRESSURE_STEP_KPA)
                * PRESSURE_STEP_KPA;
    }

    static int normalizeBrakeBias(int requestedPct) {
        int bounded = Math.max(MIN_BRAKE_BIAS_PCT,
                Math.min(MAX_BRAKE_BIAS_PCT, requestedPct));
        return MIN_BRAKE_BIAS_PCT + Math.round(
                (bounded - MIN_BRAKE_BIAS_PCT) / (float) BRAKE_BIAS_STEP_PCT)
                * BRAKE_BIAS_STEP_PCT;
    }

    static int normalizeBrakeForce(int requestedPct) {
        int bounded = Math.max(MIN_BRAKE_FORCE_PCT,
                Math.min(MAX_BRAKE_FORCE_PCT, requestedPct));
        return MIN_BRAKE_FORCE_PCT + Math.round(
                (bounded - MIN_BRAKE_FORCE_PCT) / (float) BRAKE_FORCE_STEP_PCT)
                * BRAKE_FORCE_STEP_PCT;
    }

    static int normalizeLsdLock(int requestedPct) {
        int bounded = Math.max(MIN_LSD_LOCK_PCT,
                Math.min(MAX_LSD_LOCK_PCT, requestedPct));
        return MIN_LSD_LOCK_PCT + Math.round(
                (bounded - MIN_LSD_LOCK_PCT) / (float) LSD_LOCK_STEP_PCT)
                * LSD_LOCK_STEP_PCT;
    }

    static int normalizeArbBalance(int requestedPct) {
        int bounded = Math.max(MIN_ARB_BALANCE_PCT,
                Math.min(MAX_ARB_BALANCE_PCT, requestedPct));
        return MIN_ARB_BALANCE_PCT + Math.round(
                (bounded - MIN_ARB_BALANCE_PCT) / (float) ARB_BALANCE_STEP_PCT)
                * ARB_BALANCE_STEP_PCT;
    }

    static int normalizeSteerAngle(int requestedDeg) {
        int bounded = Math.max(MIN_STEER_ANGLE_DEG,
                Math.min(MAX_STEER_ANGLE_DEG, requestedDeg));
        return MIN_STEER_ANGLE_DEG + Math.round(
                (bounded - MIN_STEER_ANGLE_DEG) / (float) STEER_ANGLE_STEP_DEG)
                * STEER_ANGLE_STEP_DEG;
    }

    static int normalizeWheelOffsetMm(int requestedMm) {
        int bounded = Math.max(MIN_WHEEL_OFFSET_MM,
                Math.min(MAX_WHEEL_OFFSET_MM, requestedMm));
        return MIN_WHEEL_OFFSET_MM + Math.round(
                (bounded - MIN_WHEEL_OFFSET_MM) / (float) WHEEL_OFFSET_STEP_MM)
                * WHEEL_OFFSET_STEP_MM;
    }

    static int normalizeRideHeightMm(int requestedMm) {
        int bounded = Math.max(MIN_RIDE_HEIGHT_MM,
                Math.min(MAX_RIDE_HEIGHT_MM, requestedMm));
        return MIN_RIDE_HEIGHT_MM + Math.round(
                (bounded - MIN_RIDE_HEIGHT_MM) / (float) RIDE_HEIGHT_STEP_MM)
                * RIDE_HEIGHT_STEP_MM;
    }
}
