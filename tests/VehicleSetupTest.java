package com.impactvalley.mobile;

/** Garage settings must survive service and preserve tire damage. */
public final class VehicleSetupTest {
    public static void main(String[] args) {
        coldTargetsAccountForWarmCarcasses();
        reapplicationRestoresTargetsAfterService();
        changingOneAxleDoesNotInflateTheOther();
        settingsRespectGarageLimits();
        assistActiveFlagsReflectInterventionAndToggles();
        ignitionToggleStopsAndRestartsEngine();
        speedSensitiveSteeringControlsHighSpeedTurn();
        handbrakeLatchesWhenStationaryAndIsMomentaryWhenMoving();
        controlBindingsDefaultDpadLeftResetAndRebindPersistence();
        vehicleRewindRestoresPreviousPlacementWithoutResettingEnvironment();
        resetCarInPlaceRepairsAndKeepsLatestPosition();
        lateralBreakawayDriftAndControlledBodyRoll();
        handbrakeProvidesStrongRearDecelerationAndDriftInitiation();
        hardBrakingStaysStableAndCounterSteerCatchesDrift();
        fastSTurnWithoutBrakingStaysComposedAndSetupParametersTunePhysics();
        wheelOffsetClampsAppliesToPhysicsAndReducesRollWhenWidened();
        rideHeightClampsSettlesPreviewsAndReducesRollWhenLowered();
        combinedSlipBrakingAndAbsOutperformLockupAndRespondToBias();
        highSpeedRaceSlickBrakingStaysStableAndBrakeForceScalesTorque();
        carsAccelerateCleanlyOnDryAndWetGrass();
        System.out.println("Vehicle setup tests passed");
    }

    private static void carsAccelerateCleanlyOnDryAndWetGrass() {
        Simulation sim = new Simulation();
        sim.selectVehicle(2);
        sim.car.upgradeTires = TireModel.COMPOUND_RACE_SLICK;
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        RoadNetwork.setActiveMap(RoadNetwork.MAP_IMPACT_VALLEY);
        sim.car.x = 60f;
        sim.car.z = 1100f;
        sim.car.y = Simulation.terrainHeight(60f, 1100f) + 1.075f;
        sim.weather.step(340f);
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 360; i++) sim.step(1f / 60f, controls);
        check(sim.car.speedKmh > 40f,
                "even race-slick coupe on wet grass should accelerate cleanly (> 40 km/h in 6s): "
                        + sim.car.speedKmh);

        // Also verify M4 on wet race slicks can crawl out of a Nurburgring GP gravel trap
        // instead of pinning at 1.4 km/h.
        RoadNetwork.setActiveMap(RoadNetwork.MAP_NURBURGRING_GP);
        Simulation trapSim = new Simulation();
        trapSim.selectVehicle(2);
        trapSim.car.upgradeTires = TireModel.COMPOUND_RACE_SLICK;
        for (Simulation.TrafficCar traffic : trapSim.trafficCars) traffic.active = false;
        trapSim.car.x = 204f;
        trapSim.car.z = -124f;
        trapSim.car.y = Simulation.terrainHeight(204f, -124f) + 1.075f;
        trapSim.weather.step(340f);
        Simulation.Controls trapCtrl = new Simulation.Controls();
        for (int i = 0; i < 20; i++) trapSim.step(1f / 60f, trapCtrl);
        trapCtrl.throttle = 1f;
        for (int i = 0; i < 300; i++) trapSim.step(1f / 60f, trapCtrl);
        RoadNetwork.setActiveMap(RoadNetwork.MAP_IMPACT_VALLEY);
        check(trapSim.car.speedKmh > 12f,
                "race-slick M4 should be able to crawl out of a wet gravel trap (> 12 km/h in 5s): "
                        + trapSim.car.speedKmh);
    }

    private static void combinedSlipBrakingAndAbsOutperformLockupAndRespondToBias() {
        // 1) Straight 120->0 km/h braking: proportional ABS should stop shorter than
        //    locked wheels with ABS OFF (kinetic sliding friction dropoff).
        float absDist = measureStraightBrakeDistance(0, 0.75f, true, TireModel.COMPOUND_STANDARD);
        float lockedDist = measureStraightBrakeDistance(0, 0.75f, false, TireModel.COMPOUND_STANDARD);
        check(absDist < lockedDist - 3.5f,
                "proportional ABS should beat locked-wheel stopping distance: abs="
                        + absDist + "m vs locked=" + lockedDist + "m");

        // 2) Race slicks on dry asphalt should dramatically shorten braking distance vs standard.
        float slickDist = measureStraightBrakeDistance(2, 0.75f, true, TireModel.COMPOUND_RACE_SLICK);
        float stdCoupeDist = measureStraightBrakeDistance(2, 0.75f, true, TireModel.COMPOUND_STANDARD);
        check(slickDist < stdCoupeDist * 0.80f,
                "race slicks should stop substantially shorter than standard tires: slick="
                        + slickDist + "m vs std=" + stdCoupeDist + "m");

        // 3) Braking while turning with ABS ON: must maintain strong combined deceleration
        //    (not collapse to ~0.5G), and high front bias (85%) must wash out / understeer
        //    more than rear-shifted bias (60%).
        float[] lowBias = measureTurnBrake(2, 0.60f, true);
        float[] highBias = measureTurnBrake(2, 0.85f, true);
        check(highBias[0] > 0.82f && lowBias[0] > 0.85f,
                "turning + ABS braking must retain strong combined deceleration: 60%="
                        + lowBias[0] + "G, 85%=" + highBias[0] + "G");
        check(highBias[1] < lowBias[1] * 0.75f,
                "85% front brake bias should reduce cornering curvature (understeer) vs 60% bias: "
                        + highBias[1] + " vs " + lowBias[1]);
    }

    private static void highSpeedRaceSlickBrakingStaysStableAndBrakeForceScalesTorque() {
        // 1) High-speed (>210-280 km/h) full braking on Race Slicks with 85% Front Brake Bias
        //    under held steering & trail-braking must never kick the rear out into a spin,
        //    both with assists ON and with ABS/ESC completely OFF.
        int[] testVehicles = { 2, 5 }; // RWD Coupe & RWD Supercar
        for (int vehicleType : testVehicles) {
            for (int assistCase = 0; assistCase < 2; assistCase++) {
                boolean assistsOn = assistCase == 0;
                Simulation sim = new Simulation();
                sim.selectVehicle(vehicleType);
                sim.car.upgradeEngine = 5;
                sim.car.upgradeTurbo = 5;
                sim.car.upgradeEcu = 5;
                sim.car.upgradeTires = TireModel.COMPOUND_RACE_SLICK;
                sim.car.upgradeBrakes = 4;
                sim.car.upgradeSuspension = 4;
                sim.car.brakeBiasFront = 0.85f;
                sim.car.brakeForce = 1.00f;
                sim.car.absEnabled = assistsOn;
                sim.car.tractionControlEnabled = assistsOn;
                sim.car.stabilityControlEnabled = assistsOn;
                for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
                RoadNetwork.setActiveMap(RoadNetwork.MAP_IMPACT_VALLEY);
                sim.car.x = 0f;
                sim.car.z = 1350f;
                sim.car.y = Simulation.terrainHeight(0f, 1350f) + 1.075f;
                sim.settleStaticSuspension();

                Simulation.Controls c = new Simulation.Controls();
                c.throttle = 1f;
                float targetSpeedKmh = vehicleType == 5 ? 275f : 230f;
                for (int i = 0; i < 900 && sim.car.speedKmh < targetSpeedKmh; i++) {
                    sim.step(1f / 60f, c);
                }
                check(sim.car.speedKmh >= targetSpeedKmh - 5f,
                        "vehicle " + vehicleType + " should reach high speed before braking probe: "
                                + sim.car.speedKmh);

                // Establish turn-in then slam 100% brakes while trail-steering.
                c.throttle = 0.2f;
                c.steer = 0.22f;
                for (int i = 0; i < 12; i++) sim.step(1f / 60f, c);

                float vStart = (float) Math.hypot(sim.carVx(), sim.carVz());
                c.throttle = 0f;
                c.brake = 1f;
                c.steer = 0.16f;
                float peakSideslipRad = 0f;
                int brakeFrames = 120;
                for (int i = 0; i < brakeFrames; i++) {
                    if (i > 60) c.steer = 0.08f;
                    sim.step(1f / 60f, c);
                    float cos = (float) Math.cos(sim.car.yaw);
                    float sin = (float) Math.sin(sim.car.yaw);
                    float fwd = sim.carVx() * sin - sim.carVz() * cos;
                    float right = sim.carVx() * cos + sim.carVz() * sin;
                    if (Math.abs(fwd) > 8f) {
                        float beta = (float) Math.abs(Math.atan2(right, Math.abs(fwd)));
                        peakSideslipRad = Math.max(peakSideslipRad, beta);
                    }
                }
                float vEnd = (float) Math.hypot(sim.carVx(), sim.carVz());
                float avgDecelG = (vStart - vEnd) / (brakeFrames * (1f / 60f) * 9.81f);
                check(Math.toDegrees(peakSideslipRad) < 4.0,
                        "high-speed Race Slick + 85% front bias full braking must stay planted (vehicle="
                                + vehicleType + ", assists=" + assistsOn + "): peakBeta="
                                + Math.toDegrees(peakSideslipRad) + " deg");
                check(avgDecelG > (assistsOn ? 1.05f : 0.85f),
                        "high-speed Race Slick braking must deliver strong deceleration (vehicle="
                                + vehicleType + ", assists=" + assistsOn + "): " + avgDecelG + " G");
            }
        }

        // 2) Tunable Brake Force multiplier physically scales braking torque:
        //    on high-grip Race Slicks + stock calipers (torque-limited at 50% force),
        //    100% brake force stops substantially shorter than 50% brake force.
        float halfForceDist = measureStraightBrakeDistanceWithForce(2, 0.75f, 0.50f, true,
                TireModel.COMPOUND_RACE_SLICK, 0);
        float stockForceDist = measureStraightBrakeDistanceWithForce(2, 0.75f, 1.00f, true,
                TireModel.COMPOUND_RACE_SLICK, 0);
        check(stockForceDist < halfForceDist * 0.72f,
                "100% brake force should stop substantially shorter than 50% brake force on slicks: 100%="
                        + stockForceDist + "m vs 50%=" + halfForceDist + "m");
    }

    private static float measureStraightBrakeDistanceWithForce(
            int type, float bias, float brakeForce, boolean abs, int compound, int brakeStage) {
        Simulation sim = new Simulation();
        sim.selectVehicle(type);
        sim.car.upgradeTires = compound;
        sim.car.upgradeBrakes = brakeStage;
        sim.car.brakeBiasFront = bias;
        sim.car.brakeForce = brakeForce;
        sim.car.absEnabled = abs;
        sim.car.stabilityControlEnabled = false;
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        sim.car.x = 0f;
        sim.car.z = 1100f;
        sim.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls c = new Simulation.Controls();
        c.throttle = 1f;
        for (int i = 0; i < 2400 && sim.car.speedKmh < 130f; i++) sim.step(1f / 60f, c);
        float z0 = sim.car.z;
        c.throttle = 0f;
        c.brake = 1f;
        for (int i = 0; i < 800 && sim.car.speedKmh > 1f; i++) sim.step(1f / 60f, c);
        return Math.abs(sim.car.z - z0);
    }

    private static float measureStraightBrakeDistance(int type, float bias, boolean abs, int compound) {
        Simulation sim = new Simulation();
        sim.selectVehicle(type);
        sim.car.upgradeTires = compound;
        sim.car.upgradeBrakes = compound >= TireModel.COMPOUND_SEMI_SLICK ? 3 : 0;
        sim.car.brakeBiasFront = bias;
        sim.car.absEnabled = abs;
        sim.car.stabilityControlEnabled = false;
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        sim.car.x = 0f;
        sim.car.z = 1100f;
        sim.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls c = new Simulation.Controls();
        c.throttle = 1f;
        for (int i = 0; i < 2400 && sim.car.speedKmh < 120f; i++) sim.step(1f / 60f, c);
        float z0 = sim.car.z;
        c.throttle = 0f;
        c.brake = 1f;
        for (int i = 0; i < 600 && sim.car.speedKmh > 1f; i++) sim.step(1f / 60f, c);
        return Math.abs(sim.car.z - z0);
    }

    private static float[] measureTurnBrake(int type, float bias, boolean abs) {
        Simulation sim = new Simulation();
        sim.selectVehicle(type);
        sim.car.brakeBiasFront = bias;
        sim.car.absEnabled = abs;
        sim.car.stabilityControlEnabled = false;
        sim.car.speedSensitiveSteering = 0.5f;
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        sim.car.x = 0f;
        sim.car.z = 1100f;
        sim.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls c = new Simulation.Controls();
        c.throttle = 1f;
        for (int i = 0; i < 2400 && sim.car.speedKmh < 100f; i++) sim.step(1f / 60f, c);
        c.throttle = 0.25f;
        c.steer = 0.6f;
        for (int i = 0; i < 25; i++) sim.step(1f / 60f, c);
        float vStart = (float) Math.hypot(sim.carVx(), sim.carVz());
        float yawStart = sim.car.yaw;
        c.throttle = 0f;
        c.brake = 1f;
        int ticks = 36;
        for (int i = 0; i < ticks; i++) sim.step(1f / 60f, c);
        float vEnd = (float) Math.hypot(sim.carVx(), sim.carVz());
        float avgDecelG = (vStart - vEnd) / (ticks * (1f / 60f) * 9.81f);
        float yawDelta = Math.abs(sim.car.yaw - yawStart);
        return new float[]{ avgDecelG, yawDelta };
    }

    private static void fastSTurnWithoutBrakingStaysComposedAndSetupParametersTunePhysics() {
        // 1) High-speed S-turn without any brake applied and assists OFF must not snap-oversteer.
        Simulation sTurn = new Simulation();
        sTurn.selectVehicle(2);
        sTurn.car.upgradeEngine = 5;
        sTurn.car.upgradeTurbo = 5;
        sTurn.car.upgradeEcu = 5;
        sTurn.car.upgradeDifferential = 3;
        sTurn.car.absEnabled = false;
        sTurn.car.tractionControlEnabled = false;
        sTurn.car.stabilityControlEnabled = false;
        sTurn.car.speedSensitiveSteering = 0.50f;
        for (Simulation.TrafficCar traffic : sTurn.trafficCars) traffic.active = false;
        sTurn.car.x = 0f;
        sTurn.car.z = 1100f;
        sTurn.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls sc = new Simulation.Controls();
        sc.throttle = 1f;
        for (int i = 0; i < 400 && sTurn.car.speedKmh < 110f; i++) {
            sTurn.step(1f / 60f, sc);
        }
        sc.throttle = 0.4f;
        sc.steer = -1f;
        float peakSTurnSlip = 0f;
        for (int i = 0; i < 35; i++) {
            sTurn.step(1f / 60f, sc);
            float c = (float) Math.cos(sTurn.car.yaw), s = (float) Math.sin(sTurn.car.yaw);
            float fwd = sTurn.carVx() * s - sTurn.carVz() * c;
            float right = sTurn.carVx() * c + sTurn.carVz() * s;
            peakSTurnSlip = Math.max(peakSTurnSlip,
                    (float) Math.abs(Math.atan2(right, Math.max(2f, Math.abs(fwd)))));
        }
        sc.steer = 1f;
        for (int i = 0; i < 60; i++) {
            sTurn.step(1f / 60f, sc);
            float c = (float) Math.cos(sTurn.car.yaw), s = (float) Math.sin(sTurn.car.yaw);
            float fwd = sTurn.carVx() * s - sTurn.carVz() * c;
            float right = sTurn.carVx() * c + sTurn.carVz() * s;
            peakSTurnSlip = Math.max(peakSTurnSlip,
                    (float) Math.abs(Math.atan2(right, Math.max(2f, Math.abs(fwd)))));
        }
        check(peakSTurnSlip < 0.09f,
                "110 km/h S-turn without brakes should stay composed (< 5 deg): "
                        + Math.toDegrees(peakSTurnSlip) + " deg");

        // 2) Tunable VehicleSetup handling parameters clamp, apply, and reset cleanly.
        VehicleSetup setup = new VehicleSetup(230, 230, 50, 35, 120, -45, 12,
                0, 0, 0, 0, true, true, true);
        check(setup.brakeBiasFrontPct == VehicleSetup.MIN_BRAKE_BIAS_PCT,
                "brake bias should clamp to min 55%");
        check(setup.brakeForcePct == VehicleSetup.MIN_BRAKE_FORCE_PCT,
                "brake force should clamp to min 50%");
        check(VehicleSetup.normalizeBrakeForce(148) == VehicleSetup.MAX_BRAKE_FORCE_PCT
                        && VehicleSetup.normalizeBrakeForce(83) == 85,
                "brake force should clamp to max 130% and snap to 5% steps");
        check(setup.lsdLockPct == VehicleSetup.MAX_LSD_LOCK_PCT,
                "LSD lock should clamp to max 100%");
        check(setup.arbBalancePct == VehicleSetup.MIN_ARB_BALANCE_PCT,
                "ARB balance should clamp to min -30%");
        check(setup.maxSteerAngleDeg == VehicleSetup.MIN_STEER_ANGLE_DEG,
                "max steering angle should clamp to min 16 deg");
        Simulation sim = new Simulation();
        setup.apply(sim.car);
        check(close(sim.car.brakeBiasFront, 0.55f)
                        && close(sim.car.brakeForce, 0.50f)
                        && close(sim.car.lsdLock, 1.0f)
                        && close(sim.car.arbBalance, -0.30f)
                        && close(sim.car.maxSteerAngleDeg, 16f),
                "tuned handling setup must reach Simulation.Car");

        // Changing handling setup must distinguish presets in GaragePresetCatalog.
        GaragePresetCatalog presets = new GaragePresetCatalog();
        int[] stages = new int[VehicleUpgradeCatalog.PART_COUNT];
        presets.save(0, 0, stages, setup, 0);
        check(presets.get(0, 0).matches(stages, setup, 0),
                "saved preset should match identical handling setup");
        setup.setBrakeForcePct(95);
        check(!presets.get(0, 0).matches(stages, setup, 0),
                "changing brake force must invalidate prior preset match");
        setup.setBrakeForcePct(VehicleSetup.MIN_BRAKE_FORCE_PCT);
        setup.setMaxSteerAngleDeg(36);
        check(!presets.get(0, 0).matches(stages, setup, 0),
                "changing steering angle must invalidate prior preset match");
        setup.setMaxSteerAngleDeg(16);
        setup.setLsdLockPct(20);
        check(!presets.get(0, 0).matches(stages, setup, 0),
                "changing LSD lock must invalidate prior preset match");
        setup.setLsdLockPct(VehicleSetup.MAX_LSD_LOCK_PCT);
        setup.setWheelOffsetMm(0, -70);
        check(!presets.get(0, 0).matches(stages, setup, 0),
                "changing front wheel offset must invalidate prior preset match");
        setup.setWheelOffsetMm(0, VehicleSetup.STOCK_WHEEL_OFFSET_MM);
        setup.setRideHeightMm(0, -50);
        check(!presets.get(0, 0).matches(stages, setup, 0),
                "changing front ride height must invalidate prior preset match");

        setup.resetHandlingToStock();
        setup.apply(sim.car);
        check(setup.brakeBiasFrontPct == VehicleSetup.STOCK_BRAKE_BIAS_PCT
                        && setup.brakeForcePct == VehicleSetup.STOCK_BRAKE_FORCE_PCT
                        && setup.lsdLockPct == VehicleSetup.STOCK_LSD_LOCK_PCT
                        && setup.arbBalancePct == VehicleSetup.STOCK_ARB_BALANCE_PCT
                        && setup.maxSteerAngleDeg == VehicleSetup.STOCK_STEER_ANGLE_DEG
                        && setup.frontWheelOffsetMm == VehicleSetup.STOCK_WHEEL_OFFSET_MM
                        && setup.rearWheelOffsetMm == VehicleSetup.STOCK_WHEEL_OFFSET_MM
                        && setup.frontRideHeightMm == VehicleSetup.STOCK_RIDE_HEIGHT_MM
                        && setup.rearRideHeightMm == VehicleSetup.STOCK_RIDE_HEIGHT_MM
                        && close(sim.car.brakeBiasFront, 0.75f)
                        && close(sim.car.brakeForce, 1.00f)
                        && close(sim.car.lsdLock, 0.40f)
                        && close(sim.car.arbBalance, 0.10f)
                        && close(sim.car.maxSteerAngleDeg, 28f)
                        && sim.car.frontWheelOffsetMm == 0
                        && sim.car.rearWheelOffsetMm == 0
                        && sim.car.frontRideHeightMm == 0
                        && sim.car.rearRideHeightMm == 0,
                "resetHandlingToStock should restore stock brake bias, brake force, LSD lock, ARB balance, steering angle, wheel offsets, and ride heights");
    }

    private static void wheelOffsetClampsAppliesToPhysicsAndReducesRollWhenWidened() {
        VehicleSetup setup = new VehicleSetup(230, 230, 75, 40, 10, 28, -145, 165, true, true, true);
        check(setup.frontWheelOffsetMm == VehicleSetup.MIN_WHEEL_OFFSET_MM
                        && setup.rearWheelOffsetMm == VehicleSetup.MAX_WHEEL_OFFSET_MM,
                "wheel offset constructor should clamp to [-100, +100] mm");
        check(VehicleSetup.normalizeWheelOffsetMm(-73) == -70
                        && VehicleSetup.normalizeWheelOffsetMm(46) == 50,
                "wheel offset should snap to 10 mm steps");

        Simulation narrowSim = new Simulation();
        narrowSim.selectVehicle(2);
        for (Simulation.TrafficCar traffic : narrowSim.trafficCars) traffic.active = false;
        narrowSim.car.x = 0f;
        narrowSim.car.z = 1100f;
        narrowSim.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        setup.setWheelOffsetMm(0, -100);
        setup.setWheelOffsetMm(1, -100);
        setup.apply(narrowSim.car);
        check(Math.abs(Simulation.wheelLocalX(narrowSim.car, 0) - (-0.78f)) < 1e-4f
                        && Math.abs(Simulation.wheelLocalX(narrowSim.car, 3) - 0.78f) < 1e-4f,
                "negative offset should pull both left and right wheels inward");

        Simulation wideSim = new Simulation();
        wideSim.selectVehicle(2);
        for (Simulation.TrafficCar traffic : wideSim.trafficCars) traffic.active = false;
        wideSim.car.x = 0f;
        wideSim.car.z = 1100f;
        wideSim.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        setup.setWheelOffsetMm(0, 100);
        setup.setWheelOffsetMm(1, 100);
        setup.apply(wideSim.car);
        check(Math.abs(Simulation.wheelLocalX(wideSim.car, 0) - (-0.98f)) < 1e-4f
                        && Math.abs(Simulation.wheelLocalX(wideSim.car, 3) - 0.98f) < 1e-4f,
                "positive offset should push both left and right wheels outward");

        float narrowRoll = measureCornerPeakRoll(narrowSim);
        float wideRoll = measureCornerPeakRoll(wideSim);
        check(wideRoll < narrowRoll * 0.85f,
                "wider wheel offset should noticeably reduce cornering body roll: wide="
                        + Math.toDegrees(wideRoll) + " deg vs narrow=" + Math.toDegrees(narrowRoll) + " deg");

        ReplayBuffer replay = new ReplayBuffer(wideSim, 2, 10);
        replay.record(wideSim, 0.1f);
        replay.beginPlayback();
        ReplayBuffer.Frame frame = replay.newFrame();
        check(replay.sample(frame) && frame.frontWheelOffsetMm == 100 && frame.rearWheelOffsetMm == 100,
                "replay frames should preserve tuned wheel offsets");
    }

    private static float measureCornerPeakRoll(Simulation sim) {
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 200 && sim.car.speedKmh < 75f; i++) sim.step(1f / 60f, controls);
        controls.throttle = 0.2f;
        controls.steer = 0.85f;
        float peakRoll = 0f;
        for (int i = 0; i < 60; i++) {
            sim.step(1f / 60f, controls);
            peakRoll = Math.max(peakRoll, Math.abs(sim.car.roll));
        }
        return peakRoll;
    }

    private static void rideHeightClampsSettlesPreviewsAndReducesRollWhenLowered() {
        VehicleSetup setup = new VehicleSetup(230, 230, 75, 40, 10, 28, 0, 0, -140, 130, true, true, true);
        check(setup.frontRideHeightMm == VehicleSetup.MIN_RIDE_HEIGHT_MM
                        && setup.rearRideHeightMm == VehicleSetup.MAX_RIDE_HEIGHT_MM,
                "ride height constructor should clamp to [-80, +80] mm");
        check(VehicleSetup.normalizeRideHeightMm(-54) == -50
                        && VehicleSetup.normalizeRideHeightMm(66) == 70,
                "ride height should snap to 10 mm steps");

        Simulation lowSim = new Simulation();
        lowSim.selectVehicle(2);
        for (Simulation.TrafficCar traffic : lowSim.trafficCars) traffic.active = false;
        lowSim.car.x = 0f;
        lowSim.car.z = 1100f;
        setup.setRideHeightMm(0, -60);
        setup.setRideHeightMm(1, -60);
        setup.apply(lowSim.car);
        lowSim.settleStaticSuspension();
        float lowStaticY = lowSim.car.y;
        float lowStaticComp = lowSim.car.suspension[0];

        Simulation highSim = new Simulation();
        highSim.selectVehicle(2);
        for (Simulation.TrafficCar traffic : highSim.trafficCars) traffic.active = false;
        highSim.car.x = 0f;
        highSim.car.z = 1100f;
        setup.setRideHeightMm(0, 60);
        setup.setRideHeightMm(1, 60);
        setup.apply(highSim.car);
        highSim.settleStaticSuspension();
        float highStaticY = highSim.car.y;
        float highStaticComp = highSim.car.suspension[0];

        check(Math.abs((highStaticY - lowStaticY) - 0.12f) < 0.005f,
                "raising vs lowering by +-60 mm should shift resting chassis height by 120 mm: delta="
                        + (highStaticY - lowStaticY));
        check(lowStaticComp > highStaticComp + 0.18f,
                "lower ride height should increase strut compression so wheel stays planted: low="
                        + lowStaticComp + " vs high=" + highStaticComp);

        // Preview delta when paused must match settled height and rake immediately.
        int prevF = lowSim.car.frontRideHeightMm;
        int prevR = lowSim.car.rearRideHeightMm;
        setup.setRideHeightMm(0, -60);
        setup.setRideHeightMm(1, 60);
        setup.applyHandling(lowSim.car);
        lowSim.previewRideHeightDelta(prevF, prevR);
        check(lowSim.car.pitch < -0.02f,
                "lifting rear relative to front should produce forward rake (negative pitch): "
                        + lowSim.car.pitch);

        // Lowered ride height lowers CG roll arm and reduces peak cornering roll.
        setup.setRideHeightMm(0, -70);
        setup.setRideHeightMm(1, -70);
        setup.apply(lowSim.car);
        lowSim.settleStaticSuspension();
        float lowRoll = measureCornerPeakRoll(lowSim);

        setup.setRideHeightMm(0, 70);
        setup.setRideHeightMm(1, 70);
        setup.apply(highSim.car);
        highSim.settleStaticSuspension();
        float highRoll = measureCornerPeakRoll(highSim);
        check(lowRoll < highRoll * 0.90f,
                "lowered ride height should reduce cornering body roll: low="
                        + Math.toDegrees(lowRoll) + " deg vs high=" + Math.toDegrees(highRoll) + " deg");

        ReplayBuffer replay = new ReplayBuffer(lowSim, 2, 10);
        replay.record(lowSim, 0.1f);
        replay.beginPlayback();
        ReplayBuffer.Frame frame = replay.newFrame();
        check(replay.sample(frame) && frame.frontRideHeightMm == -70 && frame.rearRideHeightMm == -70,
                "replay frames should preserve tuned ride heights");
    }

    private static void hardBrakingStaysStableAndCounterSteerCatchesDrift() {
        // 1) Heavy braking with slight steering and all assists OFF must stay stable (no braking spin).
        Simulation brakeSim = new Simulation();
        brakeSim.selectVehicle(2);
        brakeSim.car.absEnabled = false;
        brakeSim.car.tractionControlEnabled = false;
        brakeSim.car.stabilityControlEnabled = false;
        brakeSim.car.speedSensitiveSteering = 0.5f;
        for (Simulation.TrafficCar traffic : brakeSim.trafficCars) traffic.active = false;
        brakeSim.car.x = 0f;
        brakeSim.car.z = 1100f;
        brakeSim.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls bc = new Simulation.Controls();
        bc.throttle = 1f;
        for (int i = 0; i < 400 && brakeSim.car.speedKmh < 110f; i++) {
            brakeSim.step(1f / 60f, bc);
        }
        bc.throttle = 0f;
        bc.brake = 1f;
        bc.steer = 0.15f;
        float peakBrakeSideslip = 0f;
        for (int i = 0; i < 120 && brakeSim.car.speedKmh > 15f; i++) {
            brakeSim.step(1f / 60f, bc);
            float c = (float) Math.cos(brakeSim.car.yaw);
            float s = (float) Math.sin(brakeSim.car.yaw);
            float fwd = brakeSim.carVx() * s - brakeSim.carVz() * c;
            float right = brakeSim.carVx() * c + brakeSim.carVz() * s;
            float slip = (float) Math.abs(Math.atan2(right, Math.max(3f, Math.abs(fwd))));
            if (slip > peakBrakeSideslip) peakBrakeSideslip = slip;
        }
        check(peakBrakeSideslip < 0.12f,
                "hard braking with gentle turn should stay stable without spinning: "
                        + Math.toDegrees(peakBrakeSideslip) + " deg");

        // 2) Heavy coasting turn at speed with assists OFF must track cleanly without
        //    snap-oversteer drifting.
        Simulation turnSim = new Simulation();
        turnSim.selectVehicle(2);
        turnSim.car.absEnabled = false;
        turnSim.car.tractionControlEnabled = false;
        turnSim.car.stabilityControlEnabled = false;
        turnSim.car.speedSensitiveSteering = 0.5f;
        for (Simulation.TrafficCar traffic : turnSim.trafficCars) traffic.active = false;
        turnSim.car.x = 0f;
        turnSim.car.z = 1100f;
        turnSim.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls tc = new Simulation.Controls();
        tc.throttle = 1f;
        for (int i = 0; i < 400 && turnSim.car.speedKmh < 90f; i++) {
            turnSim.step(1f / 60f, tc);
        }
        tc.throttle = 0f;
        tc.steer = 1.0f;
        float peakTurnSideslip = 0f;
        for (int i = 0; i < 120; i++) {
            turnSim.step(1f / 60f, tc);
            float c = (float) Math.cos(turnSim.car.yaw);
            float s = (float) Math.sin(turnSim.car.yaw);
            float fwd = turnSim.carVx() * s - turnSim.carVz() * c;
            float right = turnSim.carVx() * c + turnSim.carVz() * s;
            float slip = (float) Math.abs(Math.atan2(right, Math.max(3f, Math.abs(fwd))));
            if (slip > peakTurnSideslip) peakTurnSideslip = slip;
        }
        check(peakTurnSideslip < 0.10f,
                "heavy coasting turn should stay planted without snap-oversteer: "
                        + Math.toDegrees(peakTurnSideslip) + " deg");

        // 3) Counter-steering during an active drift must turn the wheels past the slide
        //    and recover significantly cleaner than holding neutral steering.
        float caughtSlip = runDriftRecovery(true);
        float uncaughtSlip = runDriftRecovery(false);
        check(caughtSlip < uncaughtSlip * 0.60f && caughtSlip < 0.14f,
                "counter-steering should effectively catch a drift: caught="
                        + Math.toDegrees(caughtSlip) + " deg vs neutral="
                        + Math.toDegrees(uncaughtSlip) + " deg");
    }

    private static float runDriftRecovery(boolean counterSteer) {
        Simulation sim = new Simulation();
        sim.selectVehicle(2);
        sim.car.upgradeEngine = 5;
        sim.car.upgradeTurbo = 5;
        sim.car.upgradeEcu = 5;
        sim.car.upgradeDifferential = 3;
        sim.car.absEnabled = false;
        sim.car.tractionControlEnabled = false;
        sim.car.stabilityControlEnabled = false;
        sim.car.speedSensitiveSteering = 0.50f;
        for (Simulation.TrafficCar traffic : sim.trafficCars) traffic.active = false;
        sim.car.x = 0f;
        sim.car.z = 1100f;
        sim.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls ctrl = new Simulation.Controls();
        ctrl.throttle = 1f;
        for (int i = 0; i < 240 && sim.car.speedKmh < 80f; i++) {
            sim.step(1f / 60f, ctrl);
        }
        // Kick out the tail to the right by steering left + brief handbrake + power.
        ctrl.steer = -0.9f;
        ctrl.handbrake = 1f;
        ctrl.throttle = 0.6f;
        for (int i = 0; i < 24; i++) sim.step(1f / 60f, ctrl);
        ctrl.handbrake = 0f;
        ctrl.throttle = 1f;
        for (int i = 0; i < 18; i++) sim.step(1f / 60f, ctrl);

        // Now lift throttle and either counter-steer into the slide or stay neutral (0).
        ctrl.throttle = 0f;
        float finalSlip = 0f;
        for (int i = 0; i < 60; i++) {
            float c = (float) Math.cos(sim.car.yaw);
            float s = (float) Math.sin(sim.car.yaw);
            float fwd = sim.carVx() * s - sim.carVz() * c;
            float right = sim.carVx() * c + sim.carVz() * s;
            float signedSlip = (float) Math.atan2(right, Math.max(2f, Math.abs(fwd)));
            if (counterSteer) {
                ctrl.steer = Math.abs(signedSlip) < 0.05f ? 0f
                        : Math.max(-1f, Math.min(1f, signedSlip / 0.42f));
            } else {
                ctrl.steer = 0f;
            }
            sim.step(1f / 60f, ctrl);
            c = (float) Math.cos(sim.car.yaw);
            s = (float) Math.sin(sim.car.yaw);
            fwd = sim.carVx() * s - sim.carVz() * c;
            right = sim.carVx() * c + sim.carVz() * s;
            finalSlip = (float) Math.abs(Math.atan2(right, Math.max(2f, Math.abs(fwd))));
        }
        return finalSlip;
    }

    private static void handbrakeProvidesStrongRearDecelerationAndDriftInitiation() {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.car.x = 0f;
        simulation.car.z = 1100f;
        simulation.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 600 && simulation.car.speedKmh < 80f; i++) {
            simulation.step(1f / 60f, controls);
        }
        float speedBefore = simulation.car.speedKmh;
        check(speedBefore >= 78f, "sedan should reach 80 km/h before handbrake test");

        // Pull handbrake straight for 1.5 seconds: should lock rear wheels and shed
        // substantial speed (~15-30 km/h) without stopping instantaneously.
        controls.throttle = 0f;
        controls.handbrake = 1f;
        for (int i = 0; i < 90; i++) {
            simulation.step(1f / 60f, controls);
        }
        float dropKmh = speedBefore - simulation.car.speedKmh;
        check(dropKmh > 14f && dropKmh < 40f,
                "1.5s handbrake from 80 km/h should produce realistic 0.30-0.55G deceleration: drop="
                        + dropKmh + " km/h");
        check(Math.abs(simulation.car.wheelAngularSpeed[2]) < 5f
                        && Math.abs(simulation.car.wheelAngularSpeed[3]) < 5f,
                "moving handbrake should decisively lock the rear wheels");
    }

    private static void lateralBreakawayDriftAndControlledBodyRoll() {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(2); // Vortex Coupe
        simulation.car.upgradeEngine = 5;
        simulation.car.upgradeTurbo = 5;
        simulation.car.upgradeEcu = 5;
        simulation.car.upgradeDifferential = 3;
        simulation.car.absEnabled = false;
        simulation.car.tractionControlEnabled = false;
        simulation.car.stabilityControlEnabled = false;
        simulation.car.speedSensitiveSteering = 0.25f;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.car.x = 0f;
        simulation.car.z = 1100f;
        simulation.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;

        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 180 && simulation.car.speedKmh < 75f; i++) {
            simulation.step(1f / 60f, controls);
        }
        // Turn sharply left under full power with all assists off -> should initiate
        // genuine lateral slip (power-oversteer drift) without locking the inside front wheel
        // or leaning excessively.
        controls.steer = -0.85f;
        controls.throttle = 1f;
        float peakSideslipRad = 0f;
        float peakAbsRoll = 0f;
        float peakInsideFrontSlipRatio = 0f;
        for (int i = 0; i < 90; i++) {
            simulation.step(1f / 60f, controls);
            float c = (float) Math.cos(simulation.car.yaw);
            float s = (float) Math.sin(simulation.car.yaw);
            float fwd = simulation.carVx() * s - simulation.carVz() * c;
            float right = simulation.carVx() * c + simulation.carVz() * s;
            float sideslip = (float) Math.abs(Math.atan2(right, Math.max(2f, Math.abs(fwd))));
            if (sideslip > peakSideslipRad) peakSideslipRad = sideslip;
            if (Math.abs(simulation.car.roll) > peakAbsRoll) peakAbsRoll = Math.abs(simulation.car.roll);
            float frontWheelSpeed = simulation.car.wheelAngularSpeed[0] * PowertrainModel.WHEEL_RADIUS;
            float steerAngle = simulation.car.visualSteerAngle;
            float wheelGroundLongSpeed = fwd * (float) Math.cos(steerAngle)
                    + right * (float) Math.sin(steerAngle);
            float frontSlipRatio = Math.abs(frontWheelSpeed - wheelGroundLongSpeed)
                    / Math.max(3f, Math.abs(wheelGroundLongSpeed));
            if (frontSlipRatio > peakInsideFrontSlipRatio) peakInsideFrontSlipRatio = frontSlipRatio;
        }
        check(peakSideslipRad > 0.14f,
                "full-throttle turn with assists off should initiate lateral drift (sideslip > 8 deg): "
                        + Math.toDegrees(peakSideslipRad) + " deg");
        check(peakAbsRoll < 0.085f,
                "sports coupe body roll in sharp turn should stay poised (< 5 deg): "
                        + Math.toDegrees(peakAbsRoll) + " deg");
        check(peakInsideFrontSlipRatio < 0.25f,
                "unloaded inside front wheel should keep rolling instead of locking up: slip="
                        + peakInsideFrontSlipRatio);
    }

    private static void resetCarInPlaceRepairsAndKeepsLatestPosition() {
        Simulation simulation = new Simulation();
        simulation.weather.step(240f);
        double savedClock = simulation.weather.elapsedSeconds();
        simulation.car.x = 144f;
        simulation.car.z = 420f;
        simulation.car.y = Simulation.terrainHeight(144f, 420f) + 3.5f;
        simulation.car.yaw = 1.25f;
        simulation.car.pitch = 0.7f;
        simulation.car.roll = 2.8f;
        simulation.car.speedKmh = 95f;
        simulation.car.structuralHealth = 0.2f;
        simulation.car.engineHealth = 0.03f;
        simulation.car.detachedParts[Simulation.PART_FRONT_BUMPER].active = true;
        Simulation.Obstacle obstacle = Simulation.OBSTACLES[0];
        float savedObsX = obstacle.x + 2.8f;
        obstacle.x = savedObsX;
        obstacle.integrity = 0.3f;
        Simulation.TrafficCar traffic = simulation.trafficCars[0];
        float savedTrafficZ = traffic.z + 15f;
        traffic.z = savedTrafficZ;

        simulation.resetCarInPlace();

        check(Math.abs(simulation.car.x - 144f) < 1e-4f
                        && Math.abs(simulation.car.z - 420f) < 1e-4f
                        && Math.abs(simulation.car.yaw - 1.25f) < 1e-4f,
                "resetCarInPlace must keep the car's latest x/z/yaw position");
        check(simulation.car.pitch == 0f && simulation.car.roll == 0f
                        && simulation.car.speedKmh == 0f,
                "resetCarInPlace must upright and stop the car");
        check(simulation.car.structuralHealth == 1f && simulation.car.engineHealth == 1f
                        && !simulation.car.detachedParts[Simulation.PART_FRONT_BUMPER].active,
                "resetCarInPlace must fully repair damage and reattach detached parts");
        check(simulation.car.ignitionOn && simulation.car.engineRunning,
                "resetCarInPlace must leave the engine running and ready to drive");
        check(simulation.weather.elapsedSeconds() == savedClock
                        && obstacle.x == savedObsX && obstacle.integrity == 0.3f
                        && traffic.z == savedTrafficZ,
                "resetCarInPlace must not reset environment obstacles, traffic, or weather");
    }

    private static void vehicleRewindRestoresPreviousPlacementWithoutResettingEnvironment() {
        Simulation simulation = new Simulation();
        VehicleRewindBuffer rewind = new VehicleRewindBuffer();
        VehicleRewindBuffer.Sample sample = new VehicleRewindBuffer.Sample();
        Simulation.Controls controls = new Simulation.Controls();
        rewind.record(simulation.car, 0f);
        float startZ = simulation.car.z;

        // Drive forward for 3 seconds while recording trail samples.
        controls.throttle = 1f;
        for (int i = 0; i < 180; i++) {
            simulation.step(1f / 60f, controls);
            rewind.record(simulation.car, 1f / 60f);
        }
        float furthestZ = simulation.car.z;
        int movingCount = rewind.count();
        check(furthestZ < startZ - 15f && movingCount > 15,
                "driving should record a multi-sample rewind trail: count=" + movingCount);

        // Simulate crashing & sitting stationary for 2 seconds: stationary pause must not bloat trail.
        simulation.car.speedKmh = 0f;
        simulation.car.pitch = 0.6f;
        simulation.car.roll = 2.5f;
        simulation.car.structuralHealth = 0.35f;
        for (int i = 0; i < 120; i++) {
            rewind.record(simulation.car, 1f / 60f);
        }
        check(rewind.count() == movingCount,
                "stationary pause must not pile up duplicate rewind samples");

        // Mutate environment (obstacle + traffic) to verify rewind never resets the world.
        Simulation.Obstacle obstacle = Simulation.OBSTACLES[0];
        float obsX = obstacle.x + 2.2f;
        obstacle.x = obsX;
        obstacle.integrity = 0.4f;
        Simulation.TrafficCar traffic = simulation.trafficCars[0];
        float trafficZ = traffic.z + 11f;
        traffic.z = trafficZ;

        // Hold rewind briefly: car moves backward along its trail, upright and repaired.
        simulation.repair();
        check(rewind.beginRewind(), "beginRewind should succeed with recorded trail");
        for (int i = 0; i < 30; i++) {
            check(rewind.stepRewind(1f / 60f, sample), "stepRewind should yield a pose");
            simulation.applyRewindPose(sample.x, sample.y, sample.z, sample.yaw, sample.steer);
        }
        float midRewindZ = simulation.car.z;
        check(midRewindZ > furthestZ + 3f && midRewindZ < startZ,
                "partial rewind should move car back along previous path: midZ=" + midRewindZ
                        + " furthestZ=" + furthestZ + " startZ=" + startZ);
        check(simulation.car.pitch == 0f && simulation.car.roll == 0f
                        && simulation.car.speedKmh == 0f && simulation.car.structuralHealth == 1f,
                "rewound car should be upright, stopped, and repaired");
        check(obstacle.x == obsX && obstacle.integrity == 0.4f && traffic.z == trafficZ,
                "rewinding car must not reset environment obstacles or traffic");

        // Release and rewind again: should continue backward all the way to start of trail.
        rewind.endRewind();
        check(rewind.beginRewind(), "second rewind should continue from trimmed trail");
        for (int i = 0; i < 240; i++) {
            rewind.stepRewind(1f / 60f, sample);
            simulation.applyRewindPose(sample.x, sample.y, sample.z, sample.yaw, sample.steer);
        }
        check(sample.atStart && Math.abs(simulation.car.z - startZ) < 0.25f,
                "continuing rewind should reach start of trail: z=" + simulation.car.z
                        + " startZ=" + startZ + " atStart=" + sample.atStart);
        rewind.endRewind();
    }

    private static void controlBindingsDefaultDpadLeftResetAndRebindPersistence() {
        ControlBindings bindings = new ControlBindings();
        check(bindings.gamepadButton(ControlBindings.ACT_RESET_CAR) == ControlBindings.GP_DPAD_LEFT,
                "default gamepad reset/rewind should be D-Pad Left");
        check(bindings.actionForGamepad(ControlBindings.GP_DPAD_LEFT) == ControlBindings.ACT_RESET_CAR,
                "D-Pad Left should resolve to ACT_RESET_CAR");
        check("D-LEFT".equals(bindings.gamepadLabel(ControlBindings.ACT_RESET_CAR)),
                "D-Pad Left label should read D-LEFT");
        check(bindings.gamepadButton(ControlBindings.ACT_REPAIR) == ControlBindings.GP_DPAD_DOWN,
                "default gamepad repair should be D-Pad Down");

        // Rebinding a key or gamepad button clears any duplicate owner.
        bindings.setKeyBinding(ControlBindings.ACT_REPAIR, "KeyR");
        check(bindings.actionForKey("KeyR") == ControlBindings.ACT_REPAIR,
                "rebound KeyR should map to ACT_REPAIR");
        check("".equals(bindings.keyCode(ControlBindings.ACT_RESET_CAR)),
                "previous owner of KeyR should be unbound to avoid conflicts");

        bindings.setGamepadBinding(ControlBindings.ACT_CAMERA, ControlBindings.GP_DPAD_LEFT);
        check(bindings.actionForGamepad(ControlBindings.GP_DPAD_LEFT) == ControlBindings.ACT_CAMERA,
                "rebound D-Pad Left should map to ACT_CAMERA");
        check(bindings.gamepadButton(ControlBindings.ACT_RESET_CAR) == ControlBindings.GP_UNBOUND,
                "previous owner of D-Pad Left should be unbound to avoid conflicts");

        // Persistence round-trip through PreferenceStore.
        java.util.HashMap<String, String> store = new java.util.HashMap<>();
        PreferenceStore prefs = new PreferenceStore() {
            @Override public int getInt(String k, int d) {
                return store.containsKey(k) ? Integer.parseInt(store.get(k)) : d;
            }
            @Override public float getFloat(String k, float d) { return d; }
            @Override public boolean getBoolean(String k, boolean d) { return d; }
            @Override public String getString(String k, String d) {
                return store.containsKey(k) ? store.get(k) : d;
            }
            @Override public void putInt(String k, int v) { store.put(k, Integer.toString(v)); }
            @Override public void putFloat(String k, float v) { }
            @Override public void putBoolean(String k, boolean v) { }
            @Override public void putString(String k, String v) { store.put(k, v); }
            @Override public void flush() { }
        };
        bindings.save(prefs);
        ControlBindings reloaded = new ControlBindings();
        reloaded.load(prefs);
        check("KeyR".equals(reloaded.keyCode(ControlBindings.ACT_REPAIR)),
                "saved keyboard binding should reload");
        check(reloaded.gamepadButton(ControlBindings.ACT_CAMERA) == ControlBindings.GP_DPAD_LEFT,
                "saved gamepad binding should reload");
        reloaded.resetToDefaults();
        check(reloaded.gamepadButton(ControlBindings.ACT_RESET_CAR) == ControlBindings.GP_DPAD_LEFT,
                "resetToDefaults should restore D-Pad Left for reset/rewind");

        // Legacy v1 defaults (D-Left Repair, D-Down Reset) migrate cleanly to v2.
        store.clear();
        store.put("bind_gp_" + ControlBindings.ACT_REPAIR,
                Integer.toString(ControlBindings.GP_DPAD_LEFT));
        store.put("bind_gp_" + ControlBindings.ACT_RESET_CAR,
                Integer.toString(ControlBindings.GP_DPAD_DOWN));
        ControlBindings migrated = new ControlBindings();
        migrated.load(prefs);
        check(migrated.gamepadButton(ControlBindings.ACT_RESET_CAR) == ControlBindings.GP_DPAD_LEFT
                        && migrated.gamepadButton(ControlBindings.ACT_REPAIR) == ControlBindings.GP_DPAD_DOWN,
                "legacy v1 D-Pad Left/Down defaults should migrate to D-Left Reset/Rewind");
    }

    private static void speedSensitiveSteeringControlsHighSpeedTurn() {
        float steerAtMax = measureHighSpeedSteerAngle(1.0f);
        float steerAtMid = measureHighSpeedSteerAngle(0.5f);
        float steerAtOff = measureHighSpeedSteerAngle(0.0f);
        check(steerAtMid > steerAtMax * 2.2f,
                "50% speed-sensitive steering should allow noticeably more high-speed steering than 100%: "
                        + steerAtMid + " vs " + steerAtMax);
        check(steerAtOff > steerAtMid * 2.2f,
                "0% (OFF) speed-sensitive steering should allow much more high-speed steering than 50%: "
                        + steerAtOff + " vs " + steerAtMid);
    }

    private static float measureHighSpeedSteerAngle(float speedSensitivity) {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(2);
        simulation.car.upgradeEngine = 5;
        simulation.car.upgradeTurbo = 5;
        simulation.car.speedSensitiveSteering = speedSensitivity;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.car.x = 0f;
        simulation.car.z = 1100f;
        simulation.car.y = Simulation.terrainHeight(0f, 1100f) + 1.075f;
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 600 && simulation.car.speedKmh < 160f; i++) {
            simulation.step(1f / 60f, controls);
        }
        check(simulation.car.speedKmh >= 150f,
                "coupe should reach high speed before steering probe: " + simulation.car.speedKmh);
        controls.throttle = 0.25f;
        controls.steer = 1f;
        for (int i = 0; i < 30; i++) {
            simulation.step(1f / 60f, controls);
        }
        return Math.abs(simulation.car.visualSteerAngle);
    }

    private static void handbrakeLatchesWhenStationaryAndIsMomentaryWhenMoving() {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        Simulation.Controls controls = new Simulation.Controls();

        // Stationary tap latches the parking brake ON even after release.
        check(!simulation.car.parkingBrakeLatched, "parking brake starts released");
        controls.handbrake = 1f;
        simulation.step(1f / 60f, controls);
        check(simulation.car.parkingBrakeLatched,
                "pressing handbrake while stationary should latch parking brake");
        controls.handbrake = 0f;
        for (int i = 0; i < 30; i++) simulation.step(1f / 60f, controls);
        check(simulation.car.parkingBrakeLatched,
                "parking brake must stay latched after releasing the button");

        // Second tap releases the parking brake cleanly.
        controls.handbrake = 1f;
        simulation.step(1f / 60f, controls);
        check(!simulation.car.parkingBrakeLatched,
                "pressing handbrake again should release the latched parking brake");
        controls.handbrake = 0f;
        simulation.step(1f / 60f, controls);
        check(!simulation.car.parkingBrakeLatched,
                "parking brake should stay released after unlatching");

        // Accelerate to moving speed, then pull and release handbrake: must be temporary only.
        controls.throttle = 1f;
        for (int i = 0; i < 120; i++) simulation.step(1f / 60f, controls);
        check(simulation.car.speedKmh > 25f,
                "car should be moving before momentary handbrake check");
        controls.throttle = 0f;
        controls.handbrake = 1f;
        for (int i = 0; i < 15; i++) {
            simulation.step(1f / 60f, controls);
            check(!simulation.car.parkingBrakeLatched,
                    "pulling handbrake while moving must not latch parking brake");
        }
        controls.handbrake = 0f;
        simulation.step(1f / 60f, controls);
        check(!simulation.car.parkingBrakeLatched,
                "releasing moving handbrake must leave parking brake unlatched");
    }

    private static void ignitionToggleStopsAndRestartsEngine() {
        Simulation simulation = new Simulation();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        check(simulation.car.ignitionOn && simulation.car.engineRunning,
                "fresh vehicle should spawn with ignition on and engine running");

        boolean next = simulation.toggleIgnition();
        check(!next && !simulation.car.ignitionOn && !simulation.car.engineRunning,
                "toggling ignition off should shut down ignition and combustion");

        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 120; i++) {
            simulation.step(1f / 60f, controls);
        }
        check(simulation.car.rpm < 1f,
                "engine RPM should drop to 0 when ignition is off: " + simulation.car.rpm);
        check(Math.abs(simulation.car.speedKmh) < 0.5f,
                "throttle must not propel car with ignition off: " + simulation.car.speedKmh);

        // Verify engine audio stays completely quiet at 0 RPM.
        VehicleSoundSynth synth = new VehicleSoundSynth();
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.rpm = 0f;
        frame.speedKmh = 0f;
        frame.throttle = 1f;
        frame.volume = 1f;
        frame.sfxVolume = 0f;
        short[] pcm = new short[2048];
        for (int i = 0; i < 30; i++) synth.renderStereo(pcm, frame);
        double energy = 0.0;
        for (short s : pcm) energy += (double) s * s;
        double rms = Math.sqrt(energy / pcm.length);
        check(rms < 2.0, "engine synth should be silent when ignition is off: rms=" + rms);

        // Short press (toggleIgnition) turns ignition ON without starting the engine.
        boolean ignOnOnly = simulation.toggleIgnition();
        check(ignOnOnly && simulation.car.ignitionOn && !simulation.car.engineRunning
                        && simulation.car.starterSeconds == 0f,
                "toggling ignition on should power ignition without cranking starter");
        controls.throttle = 1f;
        for (int i = 0; i < 60; i++) {
            simulation.step(1f / 60f, controls);
        }
        check(simulation.car.ignitionOn && !simulation.car.engineRunning && simulation.car.rpm < 1f,
                "engine must remain off at 0 RPM when only ignition is on: rpm=" + simulation.car.rpm);
        check(Math.abs(simulation.car.speedKmh) < 0.5f,
                "throttle must not propel car when only ignition is on: " + simulation.car.speedKmh);

        // Another short press toggles ignition back OFF cleanly.
        boolean ignBackOff = simulation.toggleIgnition();
        check(!ignBackOff && !simulation.car.ignitionOn && !simulation.car.engineRunning,
                "toggling ignition from ignition-only state should turn ignition off");

        // Long press (startEngine) from OFF powers ignition and cranks until engine catches.
        boolean crankedFromOff = simulation.startEngine();
        check(crankedFromOff && simulation.car.ignitionOn && simulation.car.starterSeconds > 0f,
                "long press startEngine from off should power ignition and engage starter");
        controls.throttle = 0f;
        for (int i = 0; i < 60; i++) {
            simulation.step(1f / 60f, controls);
        }
        check(simulation.car.engineRunning && simulation.car.rpm > 650f,
                "engine should catch and idle after cranking from off: rpm=" + simulation.car.rpm);

        // Long press while already running must be a no-op and leave engine running.
        boolean crankedWhileRunning = simulation.startEngine();
        check(!crankedWhileRunning && simulation.car.engineRunning
                        && simulation.car.starterSeconds == 0f,
                "startEngine while already running should not re-engage starter");

        // Shut off -> turn ignition ON -> long press starts engine -> car drives normally.
        simulation.toggleIgnition();
        simulation.toggleIgnition();
        check(simulation.car.ignitionOn && !simulation.car.engineRunning,
                "ignition should be on with engine off before starting");
        boolean crankedFromIgnOn = simulation.startEngine();
        check(crankedFromIgnOn && simulation.car.ignitionOn && simulation.car.starterSeconds > 0f,
                "long press startEngine with ignition on should engage the starter");
        controls.throttle = 0f;
        for (int i = 0; i < 60; i++) {
            simulation.step(1f / 60f, controls);
        }
        check(simulation.car.engineRunning && simulation.car.rpm > 650f,
                "engine should catch and idle after cranking: rpm=" + simulation.car.rpm);
        controls.throttle = 1f;
        for (int i = 0; i < 120; i++) {
            simulation.step(1f / 60f, controls);
        }
        check(simulation.car.speedKmh > 25f,
                "car should accelerate normally after restarting engine: " + simulation.car.speedKmh);
    }

    private static void assistActiveFlagsReflectInterventionAndToggles() {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(2);
        simulation.car.upgradeEngine = 5;
        simulation.car.upgradeTurbo = 5;
        simulation.car.upgradeEcu = 5;
        simulation.car.upgradeBrakes = 5;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.car.x = 0f;
        simulation.car.z = 1000f;
        simulation.car.y = Simulation.terrainHeight(0f, 1000f) + 1.075f;
        VehicleSetup allOn = new VehicleSetup(230, 230, true, true, true);
        allOn.apply(simulation.car);

        Simulation.Controls controls = new Simulation.Controls();
        // Wet rain makes launch wheelspin and ABS threshold easy to trigger cleanly.
        simulation.weather.step(340f);
        boolean sawTcsActive = false;
        controls.throttle = 1f;
        for (int i = 0; i < 180; i++) {
            simulation.step(1f / 60f, controls);
            if (simulation.car.tractionControlActive) sawTcsActive = true;
        }
        check(sawTcsActive,
                "TCS active flag should assert during hard wet launch with TCS enabled");

        // Now slam the brakes from speed to verify ABS active flag.
        boolean sawAbsActive = false;
        controls.throttle = 0f;
        controls.brake = 1f;
        for (int i = 0; i < 120; i++) {
            simulation.step(1f / 60f, controls);
            if (simulation.car.absActive) sawAbsActive = true;
        }
        check(sawAbsActive,
                "ABS active flag should assert during hard wet braking with ABS enabled");

        // Verify disabled assists never report active intervention.
        simulation.reset();
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        simulation.car.x = 0f;
        simulation.car.z = 1000f;
        simulation.car.y = Simulation.terrainHeight(0f, 1000f) + 1.075f;
        VehicleSetup allOff = new VehicleSetup(230, 230, false, false, false);
        allOff.apply(simulation.car);
        simulation.weather.step(340f);
        controls.throttle = 1f;
        controls.brake = 0f;
        for (int i = 0; i < 120; i++) {
            simulation.step(1f / 60f, controls);
            check(!simulation.car.tractionControlActive
                            && !simulation.car.absActive
                            && !simulation.car.stabilityControlActive,
                    "disabled assists must not report active intervention");
        }
        controls.throttle = 0f;
        controls.brake = 1f;
        for (int i = 0; i < 90; i++) {
            simulation.step(1f / 60f, controls);
            check(!simulation.car.absActive && !simulation.car.stabilityControlActive,
                    "disabled ABS/ESC must stay inactive under hard braking");
        }
    }

    private static void coldTargetsAccountForWarmCarcasses() {
        Simulation simulation = new Simulation();
        VehicleSetup setup = new VehicleSetup(180, 280, false, true, false);
        Simulation.Car car = simulation.car;
        car.tires.carcassC[0] = 75f;
        car.tires.carcassC[1] = 75f;
        car.tires.carcassC[2] = 75f;
        car.tires.carcassC[3] = 75f;
        car.tires.sidewallDamage[0] = .5f;
        car.tires.leakRatePerSecond[0] = .02f;
        setup.apply(car);

        check(car.tires.coldPressureKpa[0] == 180f
                        && car.tires.coldPressureKpa[3] == 280f,
                "front and rear targets should differ");
        check(car.tires.pressureKpa[0] > 180f,
                "a warm front tire should read above its cold target");
        check(car.tires.pressureKpa[2] > 320f
                        && close(car.tires.gasFraction[2], 1f),
                "a hot tire can exceed the inflator's 320 kPa input cap");
        check(car.tires.sidewallDamage[0] == .5f
                        && car.tires.leakRatePerSecond[0] == .02f,
                "garage inflation must not heal a puncture");
        check(!car.absEnabled && car.tractionControlEnabled
                        && !car.stabilityControlEnabled,
                "saved assist choices should reach the physics state");
    }

    private static void reapplicationRestoresTargetsAfterService() {
        Simulation simulation = new Simulation();
        VehicleSetup setup = new VehicleSetup(210, 250, true, false, true);
        simulation.repair();
        setup.apply(simulation.car);
        check(close(simulation.car.tires.pressureKpa[0], 210f)
                        && close(simulation.car.tires.pressureKpa[3], 250f),
                "repair should be followed by the chosen axle inflation");
        check(!simulation.car.tractionControlEnabled,
                "traction control choice should return after repair");
        simulation.selectVehicle(2);
        setup.apply(simulation.car);
        check(close(simulation.car.tires.pressureKpa[0], 210f)
                        && close(simulation.car.tires.pressureKpa[3], 250f),
                "vehicle selection should keep the garage setup");
    }

    private static void changingOneAxleDoesNotInflateTheOther() {
        Simulation simulation = new Simulation();
        VehicleSetup setup = new VehicleSetup(230, 230, true, true, true);
        Simulation.Car car = simulation.car;
        TireModel.applyImpact(car.tires, 3, 1f);
        float rearPressure = car.tires.pressureKpa[3];
        setup.setPressure(0, 249);
        setup.applyPressure(car, 0);
        check(setup.frontColdPressureKpa == 250,
                "pressure should snap to the ten kPa garage step");
        check(close(car.tires.pressureKpa[0], 250f),
                "front adjustment should take effect immediately");
        check(close(car.tires.pressureKpa[3], rearPressure),
                "front adjustment must not top up a punctured rear tire");
    }

    private static void settingsRespectGarageLimits() {
        check(VehicleSetup.normalizePressure(-500) == 180,
                "implausibly low saved pressure should be clamped");
        check(VehicleSetup.normalizePressure(900) == 280,
                "implausibly high saved pressure should be clamped");
        check(VehicleSetup.normalizePressure(230) == 230,
                "stock tire pressure should remain unchanged");
    }

    private static boolean close(float a, float b) {
        return Math.abs(a - b) < .02f;
    }

    private static void check(boolean passes, String message) {
        if (!passes) throw new AssertionError(message);
    }
}
