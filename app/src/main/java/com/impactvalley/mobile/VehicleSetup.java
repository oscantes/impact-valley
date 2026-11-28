package com.impactvalley.mobile;

/** Driver-adjustable tire inflation and electronic assists shared across cars. */
final class VehicleSetup {
    static final int MIN_PRESSURE_KPA = 180;
    static final int MAX_PRESSURE_KPA = 280;
    static final int PRESSURE_STEP_KPA = 10;
    static final int STOCK_PRESSURE_KPA = 230;

    int frontColdPressureKpa;
    int rearColdPressureKpa;
    boolean absEnabled;
    boolean tractionControlEnabled;
    boolean stabilityControlEnabled;

    VehicleSetup(int frontPressureKpa, int rearPressureKpa,
                 boolean absEnabled, boolean tractionControlEnabled,
                 boolean stabilityControlEnabled) {
        frontColdPressureKpa = normalizePressure(frontPressureKpa);
        rearColdPressureKpa = normalizePressure(rearPressureKpa);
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

    void apply(Simulation.Car car) {
        applyPressure(car, 0);
        applyPressure(car, 1);
        applyAssists(car);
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
}
