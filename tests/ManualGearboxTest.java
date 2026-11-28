package com.impactvalley.mobile;

/** Sequential selector safety and its effect on the same vehicle physics as auto mode. */
public final class ManualGearboxTest {
    private static final float STEP = 1f / 60f;
    private static final float[] RATIOS = {0f, 3.5f, 2.12f, 1.44f, 1.05f, .82f, .67f};

    public static void main(String[] args) {
        selectorGuardsDirectionAndEngineSpeed();
        shiftInterruptionAndQueuedRequest();
        neutralFreeRevAndManualReverse();
        modeAndResetBehavior();
        System.out.println("Manual gearbox tests passed");
    }

    private static void selectorGuardsDirectionAndEngineSpeed() {
        check(next(1, -1, 15f) == 0, "first should select neutral while rolling");
        check(next(0, -1, 15f) == 0, "reverse must be blocked while moving forward");
        check(next(0, -1, .3f) == -1, "reverse should engage at walking speed");
        check(next(-1, 1, -12f) == 0, "reverse should release to neutral");
        check(next(0, 1, -12f) == 0, "first must not engage while rolling backward");
        check(next(0, 1, 0f) == 1, "first should engage at rest");
        check(next(6, 1, 20f) == 6, "sixth is the highest gear");
        check(next(-1, -1, 0f) == -1, "reverse is the lowest gear");
        check(next(5, -1, 70f) == 5,
                "downshift must be blocked if wheel speed would over-rev the engine");
        check(next(5, -1, 25f) == 4, "safe highway downshift should engage");
        check(next(3, 0, 10f) == 3, "only one-step requests are accepted");
        check(GearboxModel.shiftSeconds(2, 3, 5)
                        < GearboxModel.shiftSeconds(2, 3, 0),
                "transmission upgrade should shorten clutch interruption");
    }

    private static void shiftInterruptionAndQueuedRequest() {
        Simulation simulation = emptyHighway();
        simulation.setManualGearbox(true);
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 480; i++) simulation.step(STEP, controls);
        check(simulation.car.gear == 1,
                "sequential mode must retain first until the driver shifts");
        check(simulation.car.speedKmh > 20f, "test car should reach shifting speed");

        simulation.requestShift(1);
        simulation.step(STEP, controls);
        check(simulation.car.gear == 2, "one shift-up tap should select second");
        simulation.requestShift(1);
        simulation.step(STEP, controls);
        check(simulation.car.gear == 2, "clutch cooldown should prevent an instant second shift");
        for (int i = 0; i < 40; i++) simulation.step(STEP, controls);
        check(simulation.car.gear == 3, "queued request should select third after clutch release");
        check(simulation.car.rpm >= 0f && Float.isFinite(simulation.car.rpm),
                "shifted engine speed must remain finite");
    }

    private static void neutralFreeRevAndManualReverse() {
        PowertrainModel.State state = new PowertrainModel.State();
        for (int i = 0; i < 120; i++) {
            PowertrainModel.stepEngine(state, 1f / 120f, 1f, 325f, 1f,
                    7200f, 0f, 3.65f, .87f, 0f, .36f, false);
        }
        check(PowertrainModel.engineRpm(state) > 3000f,
                "neutral should allow the engine to rev without converter load");
        check(state.axleTorque == 0f, "neutral should transmit no axle torque");

        Simulation simulation = emptyHighway();
        simulation.setManualGearbox(true);
        Simulation.Controls controls = new Simulation.Controls();
        controls.brake = 1f;
        for (int i = 0; i < 40; i++) simulation.step(STEP, controls);
        check(simulation.car.gear == 1,
                "braking at a stop must not silently change manual gear");
        controls.brake = 0f;
        simulation.requestShift(-1);
        simulation.step(STEP, controls);
        check(simulation.car.gear == 0, "first downshift should select neutral");
        for (int i = 0; i < 30; i++) simulation.step(STEP, controls);
        simulation.requestShift(-1);
        simulation.step(STEP, controls);
        check(simulation.car.gear == -1, "second downshift at rest should select reverse");
        controls.throttle = 1f;
        for (int i = 0; i < 150; i++) simulation.step(STEP, controls);
        check(simulation.car.speedKmh < -3f,
                "GO pedal should accelerate backwards in manual reverse");
        float reverseSpeed = Math.abs(simulation.car.speedKmh);
        controls.throttle = 0f;
        controls.brake = 1f;
        for (int i = 0; i < 60; i++) simulation.step(STEP, controls);
        check(Math.abs(simulation.car.speedKmh) < reverseSpeed,
                "BRAKE pedal should slow manual reverse");
    }

    private static void modeAndResetBehavior() {
        Simulation simulation = emptyHighway();
        check(!simulation.car.manualGearbox, "automatic mode should be the default");
        simulation.setManualGearbox(true);
        simulation.requestShift(-1);
        simulation.step(STEP, null);
        check(simulation.car.gear == 0, "manual downshift should enter neutral");
        simulation.setManualGearbox(false);
        check(simulation.car.gear == 1,
                "restoring automatic from neutral should engage first");
        simulation.setManualGearbox(true);
        simulation.selectVehicle(2);
        check(simulation.car.manualGearbox && simulation.car.gear == 1,
                "vehicle switching should keep gearbox mode and reset the selector");
        simulation.requestShift(-1);
        simulation.reset();
        simulation.step(STEP, null);
        check(simulation.car.manualGearbox && simulation.car.gear == 1,
                "reset should retain mode but discard a queued shift");
    }

    private static Simulation emptyHighway() {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.car.z = 700f;
        simulation.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        return simulation;
    }

    private static int next(int gear, int direction, float speed) {
        return GearboxModel.requestedGear(gear, direction, speed,
                RATIOS, 3.65f, 7200f, .36f);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
