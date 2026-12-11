package com.impactvalley.mobile;

/** Deterministic engine and wheel tests independent of the Android renderer. */
public final class PowertrainTest {
    private static final float STEP = 1f / 120f;

    public static void main(String[] args) {
        freeRevAndStallSpeed();
        automaticShiftSchedule();
        automaticCruiseKickdownAndSportMode();
        engineBrakingTransfersTorque();
        engineBrakingSlowsTheCar();
        tireSlipAndTractionControl();
        antiLockBrakingReleasesPressure();
        vehicleProfilesStayDistinct();
        System.out.println("Powertrain tests passed");
    }

    private static void freeRevAndStallSpeed() {
        PowertrainModel.State state = new PowertrainModel.State();
        for (int i = 0; i < 240; i++) {
            PowertrainModel.stepEngine(state, STEP, 1f, 325f, 1f,
                    7200f, 3.5f, 3.65f, .87f, 0f, .36f, false);
        }
        float rpm = PowertrainModel.engineRpm(state);
        check(rpm > 1800f && rpm < 4700f,
                "engine should rev against a stationary torque converter: " + rpm);
        check(state.axleTorque > 0f, "converter should send launch torque to the axle");
        for (int i = 0; i < 300; i++) {
            PowertrainModel.stepEngine(state, STEP, 0f, 325f, 1f,
                    7200f, 3.5f, 3.65f, .87f, 0f, .36f, false);
        }
        check(PowertrainModel.engineRpm(state) > 650f
                        && PowertrainModel.engineRpm(state) < 1100f,
                "idle controller should recover after a free rev");
    }

    private static void automaticShiftSchedule() {
        float[] ratios = {0f, 3.5f, 2.12f, 1.44f, 1.05f, .82f, .67f};
        check(PowertrainModel.nextForwardGear(1, 6800f, 0f, 1f, ratios,
                        3.65f, 6200f, 2250f, .36f) == 1,
                "free revving at a standstill must not command second gear");
        check(PowertrainModel.nextForwardGear(1, 6800f, 18f, 1f, ratios,
                        3.65f, 6200f, 2250f, .36f) == 2,
                "road speed and engine speed should permit an upshift");
        check(PowertrainModel.nextForwardGear(3, 1200f, 5f, 1f, ratios,
                        3.65f, 6200f, 2250f, .36f) == 2,
                "slowing down should request a lower gear");
        check(PowertrainModel.nextForwardGear(5, 4100f, 49f, .15f, ratios,
                        3.65f, 6200f, 2250f, .36f) == 6,
                "light throttle at highway speed should select sixth for cruising");
        PowertrainModel.AutoShiftState auto = new PowertrainModel.AutoShiftState();
        check(PowertrainModel.stepAutoShift(auto, STEP, 6, 1900f, 27.8f, 1f, 0f,
                        0f, 0f, ratios, 3.65f, 6180f, 2250f, 7200f, .36f, false, true) == 3,
                "full throttle kickdown from sixth at 100 km/h should skip-shift to third");
        auto.reset();
        check(PowertrainModel.stepAutoShift(auto, STEP, 5, 2200f, 27.8f, .76f, 0f,
                        0f, 0f, ratios, 3.65f, 6180f, 2250f, 7200f, .36f, false, true) == 4,
                "firm partial throttle at 100 km/h should downshift smoothly to fourth");
    }

    private static void automaticCruiseKickdownAndSportMode() {
        // 1) Relaxed partial-throttle cruise reaches 5th/6th, then sudden 100% throttle kicks down decisively.
        Simulation sim = new Simulation();
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        sim.car.z = 700f;
        sim.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 660; i++) sim.step(1f / 60f, controls);
        // Settle into relaxed highway cruise (~28% throttle on gamepad)
        controls.throttle = 0.28f;
        for (int i = 0; i < 360; i++) sim.step(1f / 60f, controls);
        int cruiseGear = sim.car.gear;
        float cruiseSpeed = sim.car.speedKmh;
        check(cruiseGear >= 5 && cruiseSpeed > 90f,
                "relaxed partial-throttle cruising should settle into 5th/6th: gear="
                        + cruiseGear + " speed=" + cruiseSpeed);

        // Suddenly stomp to 100% throttle: must kick down quickly without over-revving or hunting.
        controls.throttle = 1f;
        int lowestKickdownGear = cruiseGear;
        int gearChangesDuringPull = 0;
        int prevGear = cruiseGear;
        for (int i = 0; i < 90; i++) {
            sim.step(1f / 60f, controls);
            lowestKickdownGear = Math.min(lowestKickdownGear, sim.car.gear);
            if (sim.car.gear != prevGear) {
                gearChangesDuringPull++;
                prevGear = sim.car.gear;
            }
            check(sim.car.rpm < 7450f,
                    "kickdown must not over-rev the engine: rpm=" + sim.car.rpm);
        }
        check(lowestKickdownGear <= cruiseGear - 2,
                "sudden 100% throttle from cruising in gear " + cruiseGear
                        + " should kick down at least 2 gears: lowest=" + lowestKickdownGear
                        + " at " + cruiseSpeed + " km/h");
        check(gearChangesDuringPull <= 3,
                "kickdown pull should not hunt rapidly between gears: changes="
                        + gearChangesDuringPull);

        // 2) Lift-off from brisk acceleration holds the gear briefly instead of immediately upshifting.
        Simulation holdSim = new Simulation();
        for (Simulation.TrafficCar traffic : holdSim.trafficCars) traffic.active = false;
        holdSim.car.z = 1200f;
        holdSim.car.y = Simulation.terrainHeight(0f, 1200f) + 1.075f;
        Simulation.Controls holdCtrl = new Simulation.Controls();
        holdCtrl.throttle = 1f;
        for (int i = 0; i < 360; i++) holdSim.step(1f / 60f, holdCtrl);
        int briskGear = holdSim.car.gear;
        holdCtrl.throttle = 0.16f;
        for (int i = 0; i < 20; i++) holdSim.step(1f / 60f, holdCtrl);
        check(holdSim.car.gear == briskGear,
                "sudden lift-off after hard pull should hold gear briefly instead of instant upshift: "
                        + briskGear + " -> " + holdSim.car.gear);

        // 3) Sport mode keeps lower gear / higher RPM during moderate throttle and downshifts under braking.
        Simulation driveSim = new Simulation();
        Simulation sportSim = new Simulation();
        sportSim.setTransmissionMode(GearboxModel.MODE_AUTO_SPORT);
        check(!sportSim.car.manualGearbox
                        && sportSim.getTransmissionMode() == GearboxModel.MODE_AUTO_SPORT,
                "sport mode must stay automatic and report MODE_AUTO_SPORT");
        for (Simulation.TrafficCar traffic : driveSim.trafficCars) traffic.active = false;
        for (Simulation.TrafficCar traffic : sportSim.trafficCars) traffic.active = false;
        driveSim.car.z = sportSim.car.z = 1200f;
        driveSim.car.y = sportSim.car.y = Simulation.terrainHeight(0f, 1200f) + 1.075f;
        Simulation.Controls modCtrl = new Simulation.Controls();
        modCtrl.throttle = 0.45f;
        for (int i = 0; i < 540; i++) {
            driveSim.step(1f / 60f, modCtrl);
            sportSim.step(1f / 60f, modCtrl);
        }
        check(sportSim.car.gear <= driveSim.car.gear && sportSim.car.rpm > driveSim.car.rpm + 250f,
                "sport mode should hold higher revs under moderate throttle: sport="
                        + sportSim.car.gear + "@" + sportSim.car.rpm
                        + " vs drive=" + driveSim.car.gear + "@" + driveSim.car.rpm);

        // Brake firmly from highway speed in Sport mode: must downshift proactively.
        modCtrl.throttle = 1f;
        modCtrl.brake = 0f;
        for (int i = 0; i < 660; i++) sportSim.step(1f / 60f, modCtrl);
        int preBrakeSportGear = sportSim.car.gear;
        check(preBrakeSportGear >= 3,
                "sport mode highway run should reach at least 3rd gear before braking test: "
                        + preBrakeSportGear);
        modCtrl.throttle = 0f;
        modCtrl.brake = 0.65f;
        for (int i = 0; i < 210; i++) sportSim.step(1f / 60f, modCtrl);
        check(sportSim.car.gear < preBrakeSportGear,
                "sport mode should proactively downshift under firm braking: "
                        + preBrakeSportGear + " -> " + sportSim.car.gear);

        // Mode persists through reset and vehicle switch.
        sportSim.selectVehicle(2);
        sportSim.reset();
        check(sportSim.getTransmissionMode() == GearboxModel.MODE_AUTO_SPORT
                        && !sportSim.car.manualGearbox,
                "sport mode should persist through vehicle switches and resets");

        // 4) Sport mode WOT launch on RWD M4 Coupe (even with TCS off / wheelspin) must NEVER stutter 1->2->1.
        Simulation launchSim = new Simulation();
        launchSim.selectVehicle(2); // Vortex M4 Coupe
        launchSim.setTransmissionMode(GearboxModel.MODE_AUTO_SPORT);
        launchSim.car.tractionControlEnabled = false;
        for (Simulation.TrafficCar traffic : launchSim.trafficCars) traffic.active = false;
        launchSim.car.z = 700f;
        launchSim.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        Simulation.Controls launchCtrl = new Simulation.Controls();
        launchCtrl.throttle = 1f;
        int maxLaunchGear = 1;
        for (int i = 0; i < 600; i++) {
            launchSim.step(1f / 60f, launchCtrl);
            check(launchSim.car.gear >= maxLaunchGear,
                    "sport WOT launch must never stutter back down a gear: was "
                            + maxLaunchGear + ", dropped to " + launchSim.car.gear
                            + " at frame " + i + " (" + launchSim.car.speedKmh + " km/h)");
            maxLaunchGear = Math.max(maxLaunchGear, launchSim.car.gear);
        }
        check(maxLaunchGear >= 3, "sport WOT launch should climb cleanly through gears: " + maxLaunchGear);

        // Direct wheelspin TCU guard: high engine RPM from spinning rear tires at low road speed must NOT upshift.
        PowertrainModel.AutoShiftState spinState = new PowertrainModel.AutoShiftState();
        float[] m4Ratios = {0f, 3.40f, 2.18f, 1.52f, 1.17f, .92f, .74f};
        check(PowertrainModel.stepAutoShift(spinState, STEP, 1, 7200f, 11f, 1f, 0f,
                        0f, 0.65f, m4Ratios, 3.55f, 6950f, 2750f, 7600f, .36f, true, true) == 1,
                "heavy rear wheelspin at low ground speed must hold 1st gear instead of short-shifting");

        // 5) Per-car shift durations: classic/utility cars shift more relaxed than M4, supercar shifts tightest.
        float classicShift = GearboxModel.autoShiftSeconds(1, 2, 0, false, 1.56f);
        float m4Shift = GearboxModel.autoShiftSeconds(1, 2, 0, false, 0.95f);
        float supercarShift = GearboxModel.autoShiftSeconds(1, 2, 0, false, 0.64f);
        float m4SportShift = GearboxModel.autoShiftSeconds(1, 2, 0, true, 0.95f);
        check(classicShift > m4Shift + 0.15f,
                "classic cruiser should shift noticeably more relaxed than M4: " + classicShift + " vs " + m4Shift);
        check(supercarShift < m4Shift - 0.08f,
                "supercar should shift tighter than M4: " + supercarShift + " vs " + m4Shift);
        check(m4SportShift < m4Shift,
                "sport mode should tighten shift duration vs drive mode: " + m4SportShift + " vs " + m4Shift);

        // 6) Realistic Auto (gamepad/keyboard): brake never enters R; X->N->R and A->N->D work; throttle drives R.
        Simulation realAuto = new Simulation();
        realAuto.setRealisticAutoGearbox(true);
        for (Simulation.TrafficCar traffic : realAuto.trafficCars) traffic.active = false;
        realAuto.car.z = 700f;
        realAuto.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        Simulation.Controls raCtrl = new Simulation.Controls();
        raCtrl.brake = 1f;
        for (int i = 0; i < 40; i++) realAuto.step(1f / 60f, raCtrl);
        check(realAuto.car.gear == 1,
                "realistic auto must NOT shift to reverse when holding brake: gear=" + realAuto.car.gear);
        raCtrl.brake = 0f;
        realAuto.requestShift(-1);
        realAuto.step(1f / 60f, raCtrl);
        check(realAuto.car.gear == 0, "first X press in realistic auto should select Neutral: " + realAuto.car.gear);
        for (int i = 0; i < 35; i++) realAuto.step(1f / 60f, raCtrl);
        realAuto.requestShift(-1);
        realAuto.step(1f / 60f, raCtrl);
        check(realAuto.car.gear == -1, "second X press at stop should select Reverse: " + realAuto.car.gear);
        raCtrl.throttle = 1f;
        for (int i = 0; i < 90; i++) realAuto.step(1f / 60f, raCtrl);
        check(realAuto.car.speedKmh < -3f,
                "throttle in realistic auto Reverse should accelerate backward: " + realAuto.car.speedKmh);
        float revSpeed = Math.abs(realAuto.car.speedKmh);
        raCtrl.throttle = 0f;
        raCtrl.brake = 1f;
        for (int i = 0; i < 45; i++) realAuto.step(1f / 60f, raCtrl);
        check(Math.abs(realAuto.car.speedKmh) < revSpeed,
                "brake in realistic auto Reverse should slow the car down");

        // 7) Arcade Auto (touchscreen): brake acts as brake while still moving, then engages R after full stop.
        Simulation arcAuto = new Simulation();
        arcAuto.setRealisticAutoGearbox(false);
        for (Simulation.TrafficCar traffic : arcAuto.trafficCars) traffic.active = false;
        arcAuto.car.z = 700f;
        arcAuto.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        Simulation.Controls arcCtrl = new Simulation.Controls();
        arcCtrl.throttle = 1f;
        for (int i = 0; i < 60; i++) arcAuto.step(1f / 60f, arcCtrl);
        arcCtrl.throttle = 0f;
        arcCtrl.brake = 1f;
        for (int i = 0; i < 15; i++) {
            arcAuto.step(1f / 60f, arcCtrl);
            if (arcAuto.car.speedKmh > 1.5f) {
                check(arcAuto.car.gear > 0,
                        "arcade auto must not enter reverse while still rolling forward: speed="
                                + arcAuto.car.speedKmh);
            }
        }
        for (int i = 0; i < 180; i++) arcAuto.step(1f / 60f, arcCtrl);
        check(arcAuto.car.gear == -1, "arcade auto should engage reverse after coming to a full stop");

        // 8) Launch Control: activates on M4 when holding brake + throttle at standstill, stays off on Valley 100.
        Simulation lcSim = new Simulation();
        lcSim.selectVehicle(2); // Vortex M4 Coupe
        lcSim.setRealisticAutoGearbox(true);
        for (Simulation.TrafficCar traffic : lcSim.trafficCars) traffic.active = false;
        lcSim.car.z = 700f;
        lcSim.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        Simulation.Controls lcCtrl = new Simulation.Controls();
        lcCtrl.brake = 1f;
        lcCtrl.throttle = 1f;
        for (int i = 0; i < 90; i++) lcSim.step(1f / 60f, lcCtrl);
        check(lcSim.car.launchControlActive, "M4 should activate Launch Control when holding brake + throttle at stop");
        check(lcSim.car.rpm > 3200f && lcSim.car.rpm < 4200f,
                "M4 Launch Control should hold 2-step RPM near 3800: " + lcSim.car.rpm);
        check(Math.abs(lcSim.car.speedKmh) < 1.5f,
                "brakes must hold car stationary while Launch Control is armed: " + lcSim.car.speedKmh);
        lcCtrl.brake = 0f;
        for (int i = 0; i < 90; i++) lcSim.step(1f / 60f, lcCtrl);
        check(!lcSim.car.launchControlActive && lcSim.car.speedKmh > 20f,
                "releasing brake should launch cleanly and clear launchControlActive: speed=" + lcSim.car.speedKmh);

        Simulation noLcSim = new Simulation();
        noLcSim.selectVehicle(0); // Valley 100 Sedan (no Launch Control)
        noLcSim.setRealisticAutoGearbox(true);
        for (Simulation.TrafficCar traffic : noLcSim.trafficCars) traffic.active = false;
        noLcSim.car.z = 700f;
        noLcSim.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        lcCtrl.brake = 1f;
        lcCtrl.throttle = 1f;
        for (int i = 0; i < 60; i++) noLcSim.step(1f / 60f, lcCtrl);
        check(!noLcSim.car.launchControlActive,
                "Valley 100 Sedan should not activate Launch Control");
    }

    private static void engineBrakingTransfersTorque() {
        PowertrainModel.State state = new PowertrainModel.State();
        float roadSpeed = 17f;
        state.wheelRadians[2] = state.wheelRadians[3]
                = roadSpeed / PowertrainModel.WHEEL_RADIUS;
        state.engineRadians = roadSpeed / PowertrainModel.WHEEL_RADIUS
                * 2.12f * 3.65f;
        float axleTorque = 0f;
        for (int i = 0; i < 80; i++) {
            axleTorque = PowertrainModel.stepEngine(state, STEP, 0f, 300f,
                    1f, 7200f, 2.12f, 3.65f, .87f, roadSpeed, .36f, false);
        }
        check(axleTorque < -80f,
                "closed throttle should feed drag torque back through the wheels: " + axleTorque);
        check(Float.isFinite(PowertrainModel.engineRpm(state)),
                "engine speed should remain finite under wheel back drive");
    }

    private static void tireSlipAndTractionControl() {
        PowertrainModel.State state = new PowertrainModel.State();
        state.axleTorque = 5600f;
        for (int i = 0; i < 80; i++) {
            PowertrainModel.stepWheel(state, 2, STEP, 2f, 1400f,
                    0f, state.axleTorque * .5f, 0f, true);
            PowertrainModel.stepWheel(state, 3, STEP, 2f, 1400f,
                    0f, state.axleTorque * .5f, 0f, true);
            PowertrainModel.finishWheelStep(state, STEP, 1f, true);
        }
        check(state.wheelRadians[2] * PowertrainModel.WHEEL_RADIUS > 2.5f,
                "overpowering a low-grip surface should visibly spin the tire");
        check(state.tractionCut > .3f,
                "traction control should reduce torque after sustained positive slip");
        for (int i = 0; i < 150; i++) {
            state.slipRatio[2] = state.slipRatio[3] = 0f;
            PowertrainModel.finishWheelStep(state, STEP, 1f, true);
        }
        check(state.tractionCut < .02f, "traction control should recover when grip returns");
    }

    private static void engineBrakingSlowsTheCar() {
        Simulation running = new Simulation();
        Simulation failed = new Simulation();
        for (Simulation.TrafficCar traffic : running.trafficCars) traffic.active = false;
        for (Simulation.TrafficCar traffic : failed.trafficCars) traffic.active = false;
        running.car.z = failed.car.z = 700f;
        running.car.y = failed.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 900; i++) {
            running.step(1f / 60f, controls);
            failed.step(1f / 60f, controls);
        }
        failed.car.engineHealth = 0f;
        controls.throttle = 0f;
        for (int i = 0; i < 180; i++) {
            running.step(1f / 60f, controls);
            failed.step(1f / 60f, controls);
        }
        check(running.car.speedKmh < failed.car.speedKmh - .25f,
                "engine drag should slow a closed-throttle car more than a failed engine: "
                        + running.car.speedKmh + " versus " + failed.car.speedKmh);
    }

    private static void antiLockBrakingReleasesPressure() {
        PowertrainModel.State state = new PowertrainModel.State();
        state.wheelRadians[0] = 16f / PowertrainModel.WHEEL_RADIUS;
        for (int i = 0; i < 50; i++) {
            PowertrainModel.stepWheel(state, 0, STEP, 16f,
                    1200f, 0f, 0f, 2800f, true);
        }
        check(state.absPressure[0] < .9f,
                "ABS should release hydraulic pressure on a locking wheel");
        check(state.wheelRadians[0] > 0f,
                "ABS should let the wheel resume rotation on low grip");
    }

    private static void vehicleProfilesStayDistinct() {
        float[] distance = new float[3];
        for (int type = 0; type < 3; type++) {
            Simulation sim = new Simulation();
            sim.selectVehicle(type);
            for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
            sim.car.z = 700f;
            sim.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
            Simulation.Controls controls = new Simulation.Controls();
            controls.throttle = 1f;
            for (int i = 0; i < 180; i++) sim.step(1f / 60f, controls);
            distance[type] = 700f - sim.car.z;
        }
        check(distance[2] > distance[0] + .3f,
                "coupe should outaccelerate sedan: " + distances(distance));
        check(Math.abs(distance[1] - distance[0]) > .3f,
                "pickup and sedan should feel distinct: " + distances(distance));
        Simulation top = new Simulation();
        for (Simulation.TrafficCar traffic : top.trafficCars) traffic.active = false;
        top.car.z = 700f;
        top.car.y = Simulation.terrainHeight(0f, 700f) + 1.075f;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        int highestGear = 1;
        for (int i = 0; i < 3600; i++) {
            top.step(1f / 60f, controls);
            highestGear = Math.max(highestGear, top.car.gear);
            if (i % 120 == 0) {
                check(Float.isFinite(top.car.rpm) && top.car.rpm >= 0f,
                        "engine RPM must remain finite during a sustained speed run");
                for (int wheel = 0; wheel < 4; wheel++) {
                    check(Float.isFinite(top.car.wheelAngularSpeed[wheel])
                                    && Math.abs(top.car.wheelAngularSpeed[wheel]) <= 450f,
                            "wheel angular speed must stay finite and bounded");
                    check(top.car.tireSlip[wheel] >= 0f && top.car.tireSlip[wheel] <= 1f,
                            "reported tire slip must remain normalized");
                }
            }
        }
        check(top.car.speedKmh > 145f && highestGear >= 4,
                "full throttle should reach fast highway speed through several gears");
        controls.throttle = .15f;
        for (int i = 0; i < 300; i++) {
            top.step(1f / 60f, controls);
            highestGear = Math.max(highestGear, top.car.gear);
        }
        check(highestGear == 6,
                "light throttle after a speed run should select sixth gear: reached "
                        + highestGear + " at " + top.car.speedKmh + " km/h");
    }

    private static String distances(float[] d) {
        return "sedan=" + d[0] + ", pickup=" + d[1] + ", coupe=" + d[2];
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
