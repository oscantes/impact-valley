package com.impactvalley.mobile;

/** Cross-platform game controller shared by Android MainActivity and Web host. */
public final class GameController implements HudOverlay.Actions {
    public static final int KEY_NONE = 0;
    public static final int KEY_LEFT = 1;
    public static final int KEY_RIGHT = 2;
    public static final int KEY_UP = 3;
    public static final int KEY_DOWN = 4;
    public static final int KEY_SPACE = 5;
    public static final int KEY_E = 6;
    public static final int KEY_Q = 7;
    public static final int KEY_C = 8;
    public static final int KEY_V = 9;
    public static final int KEY_R = 10;
    public static final int KEY_T = 11;
    public static final int KEY_P = 12;
    public static final int KEY_ESCAPE = 13;
    public static final int KEY_I = 14;
    public static final int KEY_BRACKET_LEFT = 15;
    public static final int KEY_BRACKET_RIGHT = 16;

    public static final int GP_A = 0;
    public static final int GP_B = 1;
    public static final int GP_X = 2;
    public static final int GP_Y = 3;
    public static final int GP_LB = 4;
    public static final int GP_RB = 5;
    public static final int GP_BACK = 6;
    public static final int GP_START = 7;
    public static final int GP_R3 = 8;
    public static final int GP_DPAD_LEFT = 9;
    public static final int GP_DPAD_RIGHT = 10;
    public static final int GP_DPAD_DOWN = 11;
    public static final int GP_L3 = 12;
    public static final int GP_DPAD_UP = 13;

    public interface Host {
        void onSceneRenderingChanged(boolean continuous);
        void requestRender();
        void requestOverlayRedraw();
        void onExitRequested();
        default void onHapticGearShift(int newGear) { }
        default void onHapticImpact(float strength) { }
        default void onTiltModeSelected() { }
        default void onControlModeChanged(int mode) { }
        default boolean onGamepadQuickChat(int button) { return false; }
        default void onMultiplayerRequested() { }
        default void onHostMapChanged(int mapId) { }
        default void onHostTrafficEnabledChanged(boolean enabled) { }
    }

    private static final float FIXED_STEP = 1f / 60f;
    public static final float AFK_CINEMATIC_TIMEOUT_SECONDS = 60f;
    public static final float IGNITION_LONG_PRESS_SECONDS = 0.35f;
    public static final float RESET_LONG_PRESS_SECONDS = 0.30f;
    private static final int IGNITION_SRC_TOUCH = 0;
    private static final int IGNITION_SRC_KEY = 1;
    private static final int IGNITION_SRC_GAMEPAD = 2;
    private static final int RESET_SRC_TOUCH = 0;
    private static final int RESET_SRC_KEY = 1;
    private static final int RESET_SRC_GAMEPAD = 2;

    public final Simulation simulation;
    public final GameRenderer renderer;
    public final HudOverlay overlay;
    private final AudioOutput audio;
    private final PreferenceStore preferences;
    private final Host host;

    private final Simulation.Controls controls = new Simulation.Controls();
    private final DriveSession session = new DriveSession();
    private final CrashChallenges challenges = new CrashChallenges();
    private final RouteNavigator navigator = new RouteNavigator();
    private final DamageReport damageReport = new DamageReport();
    private final VehicleUpgradeCatalog upgradeCatalog = new VehicleUpgradeCatalog();
    private final GaragePresetCatalog garagePresets = new GaragePresetCatalog();
    private HandlingTestArea.Session handlingSession;
    private int activePresetSlot = -1;
    private float recordedAcceleration = -1f;
    private float recordedBraking = -1f;
    private boolean recordedHandlingFinish;
    private final ReplayBuffer replay;
    private final VehicleRewindBuffer rewindBuffer = new VehicleRewindBuffer();
    private final VehicleRewindBuffer.Sample rewindSample = new VehicleRewindBuffer.Sample();
    private boolean replayRunning;
    private boolean replayReturnToPause;

    private final VehicleSetup vehicleSetup;
    private final ControlBindings bindings = new ControlBindings();
    private boolean active;
    private boolean sceneRendering;
    private boolean multiplayerActive;
    private boolean keyLeft;
    private boolean keyRight;
    private boolean keyAccelerate;
    private boolean keyBrake;
    private boolean keyHandbrake;
    private boolean keyHorn;
    private boolean gpHorn;
    private boolean touchHorn;
    private boolean keyLookBack;
    private boolean gpLookBack;
    private boolean keyFreeCamUp;
    private boolean keyFreeCamDown;
    private boolean keyFreeCamFast;
    private boolean keyFreeCamSlow;
    private int lastSeenFreeCamSerial;
    private float idleSeconds;
    private boolean ignitionTouchHeld;
    private boolean ignitionKeyHeld;
    private boolean ignitionGamepadHeld;
    private float ignitionHoldSeconds;
    private boolean ignitionLongPressTriggered;
    private boolean resetTouchHeld;
    private boolean resetKeyHeld;
    private boolean resetGamepadHeld;
    private float resetHoldSeconds;
    private boolean rewindingActive;
    private boolean gamepadConnected;
    private float gpSteer;
    private float gpLeftY;
    private float gpThrottle;
    private float gpBrake;
    private float gpHandbrake;
    private boolean gpHandbrakeHeld;
    private float gpOrbitX;
    private float gpOrbitY;
    private float gpRawLeftX;
    private float gpRawRightX;
    private float gpRawRightY;
    private float gpLeftCenter;
    private float gpRightCenterX;
    private float gpRightCenterY;
    private float gpLeftDeadzone = 0.10f;
    private float gpRightDeadzone = 0.25f;
    private boolean gpFovDownHeld;
    private boolean gpFovUpHeld;
    private float gpFovHoldSeconds;
    private boolean gpFovDirty;
    private int gpMenuDpadButton = -1;
    private int gpMenuDpadDx;
    private int gpMenuDpadDy;
    private float gpMenuDpadHoldSeconds;
    private float gpMenuDpadRepeatSeconds;
    private long previousFrameNanos;
    private float accumulator;
    private Simulation.DamageEvent lastSoundImpact;
    private int lastAudioAfterfireCounter = -1;
    private int lastHapticGear = Integer.MIN_VALUE;
    private int activeSpawnIndex;
    private int driveStartedMapId = RoadNetwork.MAP_IMPACT_VALLEY;
    private int impactValleyTrafficDensity = Simulation.TRAFFIC_DENSITY_NORMAL;
    private int impactValleyTrafficMode = Simulation.TRAFFIC_MODE_STANDARD;
    private int circuitTrafficDensity = Simulation.TRAFFIC_DENSITY_OFF;
    private int circuitTrafficMode = Simulation.TRAFFIC_MODE_STANDARD;
    private long trafficSeedSerial;

    public GameController(GlApi gl, AudioOutput audio, PreferenceStore preferences,
                          Host host, String platformBadge,
                          String exitTitle, String exitSubtitle) {
        this.audio = audio;
        this.preferences = preferences;
        this.host = host;

        this.simulation = new Simulation();
        this.simulation.randomizeTraffic(nextTrafficSeed());
        this.renderer = new GameRenderer(simulation, gl);
        this.overlay = new HudOverlay(simulation, renderer, this, host::requestOverlayRedraw);
        if (platformBadge != null) overlay.setPlatformBadge(platformBadge);
        if (exitTitle != null && exitSubtitle != null) overlay.setExitButton(exitTitle, exitSubtitle);
        overlay.setDriveSession(session);
        overlay.setGaragePresets(garagePresets);
        overlay.setUpgradeCatalog(upgradeCatalog);
        overlay.setChallenges(challenges);
        overlay.setRouteNavigator(navigator);
        renderer.setRouteNavigator(navigator);
        overlay.setDamageReport(damageReport);
        bindings.load(preferences);
        overlay.setControlBindings(bindings);

        restorePresets();
        int savedVehicleType = VehicleCatalog.clampId(preferences.getInt("vehicle_type", 0));
        vehicleSetup = new VehicleSetup(
                preferences.getInt("front_cold_pressure_kpa",
                        VehicleSetup.STOCK_PRESSURE_KPA),
                preferences.getInt("rear_cold_pressure_kpa",
                        VehicleSetup.STOCK_PRESSURE_KPA),
                preferences.getInt("brake_bias_front_pct",
                        VehicleSetup.STOCK_BRAKE_BIAS_PCT),
                preferences.getInt("brake_force_pct",
                        VehicleSetup.STOCK_BRAKE_FORCE_PCT),
                preferences.getInt("lsd_lock_pct",
                        VehicleSetup.STOCK_LSD_LOCK_PCT),
                preferences.getInt("arb_balance_pct",
                        VehicleSetup.STOCK_ARB_BALANCE_PCT),
                preferences.getInt("max_steer_angle_deg",
                        VehicleSetup.STOCK_STEER_ANGLE_DEG),
                preferences.getInt("front_wheel_offset_mm_" + savedVehicleType,
                        VehicleSetup.STOCK_WHEEL_OFFSET_MM),
                preferences.getInt("rear_wheel_offset_mm_" + savedVehicleType,
                        VehicleSetup.STOCK_WHEEL_OFFSET_MM),
                preferences.getInt("front_ride_height_mm_" + savedVehicleType,
                        VehicleSetup.STOCK_RIDE_HEIGHT_MM),
                preferences.getInt("rear_ride_height_mm_" + savedVehicleType,
                        VehicleSetup.STOCK_RIDE_HEIGHT_MM),
                preferences.getBoolean("abs_enabled", true),
                preferences.getBoolean("traction_control_enabled", true),
                preferences.getBoolean("stability_control_enabled", true));
        overlay.setVehicleSetup(vehicleSetup.frontColdPressureKpa,
                vehicleSetup.rearColdPressureKpa,
                vehicleSetup.brakeBiasFrontPct,
                vehicleSetup.brakeForcePct,
                vehicleSetup.lsdLockPct,
                vehicleSetup.arbBalancePct,
                vehicleSetup.maxSteerAngleDeg,
                vehicleSetup.frontWheelOffsetMm,
                vehicleSetup.rearWheelOffsetMm,
                vehicleSetup.frontRideHeightMm,
                vehicleSetup.rearRideHeightMm,
                vehicleSetup.absEnabled,
                vehicleSetup.tractionControlEnabled,
                vehicleSetup.stabilityControlEnabled);
        for (int i = 0; i < CrashChallenges.count(); i++) {
            challenges.restoreBest(i,
                    preferences.getFloat("challenge_score_" + i, 0f),
                    preferences.getFloat("challenge_time_" + i,
                            Float.POSITIVE_INFINITY));
        }
        for (int v = 0; v < 3; v++) {
            simulation.lapTimer.restoreBestLap(v,
                    preferences.getFloat("best_lap_ngp_v" + v, Float.POSITIVE_INFINITY));
        }
        int savedMap = preferences.getInt("active_map", RoadNetwork.MAP_IMPACT_VALLEY);
        RoadNetwork.setActiveMap(savedMap);
        driveStartedMapId = RoadNetwork.activeMap();
        if (RoadNetwork.isCircuitMap()) {
            simulation.configureTraffic(circuitTrafficDensity, circuitTrafficMode, nextTrafficSeed());
        }
        int savedQuality = clampInt(preferences.getInt("quality", GraphicsSettings.HIGH),
                GraphicsSettings.LOW, GraphicsSettings.HIGH);
        boolean legacyManual = preferences.getBoolean("manual_gearbox", false);
        int savedTransmissionMode = GearboxModel.normalizeMode(preferences.getInt(
                "transmission_mode",
                legacyManual ? GearboxModel.MODE_MANUAL : GearboxModel.MODE_AUTO_DRIVE));
        overlay.setSettings(
                savedQuality,
                preferences.getInt("paint", 0),
                preferences.getInt("control_mode", 0),
                preferences.getFloat("steering_sensitivity", 0.68f),
                preferences.getFloat("sound_volume", 0.8f),
                savedTransmissionMode == GearboxModel.MODE_MANUAL,
                preferences.getBoolean("auto_wipers", true),
                preferences.getBoolean("menu_clicks", true));
        overlay.setTransmissionMode(savedTransmissionMode);
        GraphicsSettings savedGraphics = new GraphicsSettings(savedQuality);
        savedGraphics.setViewDistance(preferences.getInt("gfx_view_distance", savedQuality));
        savedGraphics.setTerrainDetail(preferences.getInt("gfx_terrain_detail", savedQuality));
        savedGraphics.setWorldScenery(preferences.getInt("gfx_world_scenery", savedQuality));
        savedGraphics.setSkyAndWeather(preferences.getInt("gfx_sky_weather", savedQuality));
        overlay.setGraphicsSettings(savedGraphics);
        overlay.setRearViewMirrorEnabled(preferences.getBoolean("rear_view_mirror", true));
        overlay.setSideMirrorsEnabled(preferences.getBoolean("side_mirrors", true));
        float legacyMinimapSize = preferences.getFloat("hud_minimap_size", 1.0f);
        overlay.setHudPanelVisibility(
                preferences.getBoolean("hud_show_telemetry", true),
                preferences.getBoolean("hud_show_electronics", true),
                preferences.getBoolean("hud_show_performance", true),
                preferences.getBoolean("hud_show_weather", true),
                preferences.getBoolean("hud_show_minimap", true),
                preferences.getBoolean("hud_show_speedometer", true),
                preferences.getBoolean("hud_show_controls", true),
                preferences.getBoolean("hud_show_pedals", true),
                preferences.getBoolean("hud_show_handbrake", true),
                preferences.getBoolean("hud_show_shifter", true),
                preferences.getFloat("hud_minimap_width", legacyMinimapSize),
                preferences.getFloat("hud_minimap_height", legacyMinimapSize));
        float[] savedHudOx = new float[HudOverlay.HUD_ELEMENT_COUNT];
        float[] savedHudOy = new float[HudOverlay.HUD_ELEMENT_COUNT];
        for (int i = 0; i < HudOverlay.HUD_ELEMENT_COUNT; i++) {
            savedHudOx[i] = preferences.getFloat("hud_ox_" + i, 0f);
            savedHudOy[i] = preferences.getFloat("hud_oy_" + i, 0f);
        }
        overlay.setHudElementOffsets(savedHudOx, savedHudOy);
        overlay.setSfxVolume(preferences.getFloat("sfx_volume", 0.6f));
        overlay.setMenuMusicVolume(preferences.getFloat("menu_music_volume", 0.75f));
        float speedSensitiveSteering = clamp(
                preferences.getFloat("speed_sensitive_steering", 0.35f), 0f, 1f);
        overlay.setSpeedSensitiveSteering(speedSensitiveSteering);
        gpLeftDeadzone = clamp(preferences.getFloat("gp_deadzone_left", 0.10f),
                0f, HudOverlay.MAX_STICK_DEADZONE);
        gpRightDeadzone = clamp(preferences.getFloat("gp_deadzone_right", 0.25f),
                0f, HudOverlay.MAX_STICK_DEADZONE);
        gpLeftCenter = clamp(preferences.getFloat("gp_center_lx", 0f), -0.5f, 0.5f);
        gpRightCenterX = clamp(preferences.getFloat("gp_center_rx", 0f), -0.5f, 0.5f);
        gpRightCenterY = clamp(preferences.getFloat("gp_center_ry", 0f), -0.5f, 0.5f);
        overlay.setGamepadDeadzones(gpLeftDeadzone, gpRightDeadzone);
        synchronized (simulation) {
            simulation.selectVehicle(savedVehicleType);
            simulation.setTransmissionMode(savedTransmissionMode);
            int savedControlMode = preferences.getInt("control_mode", 0);
            simulation.setRealisticAutoGearbox(savedControlMode == HudOverlay.CONTROLS_GAMEPAD
                    || savedControlMode == HudOverlay.CONTROLS_KEYBOARD);
            simulation.car.speedSensitiveSteering = speedSensitiveSteering;
            vehicleSetup.apply(simulation.car);
        }
        overlay.setVehicleType(savedVehicleType);
        for (int vehicle = 0; vehicle < VehicleUpgradeCatalog.VEHICLE_COUNT; vehicle++) {
            for (int part = 0; part < VehicleUpgradeCatalog.PART_COUNT; part++) {
                int legacy = preferences.getInt("upgrade_" + part, 0);
                int stage = preferences.getInt("upgrade_" + vehicle + "_" + part, legacy);
                upgradeCatalog.setStage(vehicle, part, stage);
            }
        }
        synchronized (simulation) {
            upgradeCatalog.applyTo(savedVehicleType, simulation.car);
            positionAtSpawn(0);
            simulation.settleStaticSuspension();
        }
        overlay.setUpgradeLevels(upgradeCatalog.stagesFor(savedVehicleType));
        replay = new ReplayBuffer(simulation);
        renderer.setReplayBuffer(replay);
        overlay.setReplayBuffer(replay);
        renderer.quality = overlay.getQuality();
        renderer.graphics = overlay.getGraphicsSettings();
        renderer.autoWipersEnabled = overlay.areAutoWipersEnabled();
        renderer.rearViewMirrorEnabled = overlay.isRearViewMirrorEnabled();
        renderer.sideMirrorsEnabled = overlay.areSideMirrorsEnabled();
        renderer.paintIndex = overlay.getPaintIndex();
        CameraSettings savedCamera = new CameraSettings();
        savedCamera.setOrbitDistance(preferences.getFloat("camera_orbit_distance",
                CameraSettings.DEFAULT_ORBIT_DISTANCE));
        savedCamera.setOrbitPitchDeg(preferences.getFloat("camera_orbit_pitch_deg",
                CameraSettings.DEFAULT_ORBIT_PITCH_DEG));
        savedCamera.setFovOffsetDeg(preferences.getFloat("camera_fov_offset",
                CameraSettings.DEFAULT_FOV_OFFSET_DEG));
        savedCamera.setFollowStiffness(preferences.getFloat("camera_follow_stiffness",
                CameraSettings.DEFAULT_FOLLOW_STIFFNESS));
        savedCamera.setSpeedFovDeg(preferences.getFloat("camera_speed_fov_deg",
                CameraSettings.DEFAULT_SPEED_FOV_DEG));
        savedCamera.autoCenter = preferences.getBoolean("camera_auto_center",
                CameraSettings.DEFAULT_AUTO_CENTER);
        renderer.setCameraSettings(savedCamera);
        overlay.setCameraSettings(savedCamera);
        if (audio != null) {
            audio.setVolume(overlay.getSoundVolume());
            audio.setSfxVolume(overlay.getSfxVolume());
            audio.setMenuMusicVolume(overlay.getMenuMusicVolume());
            audio.setUiClicksEnabled(overlay.areMenuClicksEnabled());
            audio.setVehicleType(savedVehicleType);
            audio.setCockpit(renderer.cameraMode == 2);
        }
    }

    private void restorePresets() {
        for (int vehicle = 0; vehicle < VehicleUpgradeCatalog.VEHICLE_COUNT; vehicle++) {
            for (int slot = 0; slot < GaragePresetCatalog.SLOTS_PER_VEHICLE; slot++) {
                String key = presetKey(vehicle, slot);
                if (!preferences.getBoolean(key + "saved", false)) continue;
                int[] stages = new int[VehicleUpgradeCatalog.PART_COUNT];
                for (int part = 0; part < stages.length; part++)
                    stages[part] = preferences.getInt(key + "part_" + part, 0);
                GaragePresetCatalog.Preset preset = new GaragePresetCatalog.Preset(
                        stages,
                        preferences.getInt(key + "front_kpa", VehicleSetup.STOCK_PRESSURE_KPA),
                        preferences.getInt(key + "rear_kpa", VehicleSetup.STOCK_PRESSURE_KPA),
                        preferences.getInt(key + "brake_bias", VehicleSetup.STOCK_BRAKE_BIAS_PCT),
                        preferences.getInt(key + "brake_force", VehicleSetup.STOCK_BRAKE_FORCE_PCT),
                        preferences.getInt(key + "lsd_lock", VehicleSetup.STOCK_LSD_LOCK_PCT),
                        preferences.getInt(key + "arb_balance", VehicleSetup.STOCK_ARB_BALANCE_PCT),
                        preferences.getInt(key + "max_steer_angle", VehicleSetup.STOCK_STEER_ANGLE_DEG),
                        preferences.getInt(key + "front_offset_mm", VehicleSetup.STOCK_WHEEL_OFFSET_MM),
                        preferences.getInt(key + "rear_offset_mm", VehicleSetup.STOCK_WHEEL_OFFSET_MM),
                        preferences.getInt(key + "front_ride_mm", VehicleSetup.STOCK_RIDE_HEIGHT_MM),
                        preferences.getInt(key + "rear_ride_mm", VehicleSetup.STOCK_RIDE_HEIGHT_MM),
                        preferences.getBoolean(key + "abs", true),
                        preferences.getBoolean(key + "tc", true),
                        preferences.getBoolean(key + "esc", true),
                        preferences.getInt(key + "paint", 0));
                preset.zeroTo100Seconds = preferences.getFloat(key + "zero_100", -1f);
                preset.brake100to0Meters = preferences.getFloat(key + "brake_100_0", -1f);
                preset.skidpadScore = preferences.getFloat(key + "skidpad", -1f);
                preset.slalomSeconds = preferences.getFloat(key + "slalom", -1f);
                garagePresets.put(vehicle, slot, preset);
            }
        }
    }

    private void persistPreset(int vehicle, int slot) {
        GaragePresetCatalog.Preset preset = garagePresets.get(vehicle, slot);
        if (preset == null) return;
        String key = presetKey(vehicle, slot);
        preferences.putBoolean(key + "saved", true);
        preferences.putInt(key + "front_kpa", preset.frontPressureKpa);
        preferences.putInt(key + "rear_kpa", preset.rearPressureKpa);
        preferences.putInt(key + "brake_bias", preset.brakeBiasFrontPct);
        preferences.putInt(key + "brake_force", preset.brakeForcePct);
        preferences.putInt(key + "lsd_lock", preset.lsdLockPct);
        preferences.putInt(key + "arb_balance", preset.arbBalancePct);
        preferences.putInt(key + "max_steer_angle", preset.maxSteerAngleDeg);
        preferences.putInt(key + "front_offset_mm", preset.frontWheelOffsetMm);
        preferences.putInt(key + "rear_offset_mm", preset.rearWheelOffsetMm);
        preferences.putInt(key + "front_ride_mm", preset.frontRideHeightMm);
        preferences.putInt(key + "rear_ride_mm", preset.rearRideHeightMm);
        preferences.putBoolean(key + "abs", preset.abs);
        preferences.putBoolean(key + "tc", preset.tractionControl);
        preferences.putBoolean(key + "esc", preset.stabilityControl);
        preferences.putInt(key + "paint", preset.paint);
        preferences.putFloat(key + "zero_100", preset.zeroTo100Seconds);
        preferences.putFloat(key + "brake_100_0", preset.brake100to0Meters);
        preferences.putFloat(key + "skidpad", preset.skidpadScore);
        preferences.putFloat(key + "slalom", preset.slalomSeconds);
        for (int part = 0; part < preset.upgrades.length; part++)
            preferences.putInt(key + "part_" + part, preset.upgrades[part]);
        preferences.flush();
    }

    private static String presetKey(int vehicle, int slot) {
        return "preset_" + vehicle + "_" + slot + "_";
    }

    private void recordHandlingResults() {
        if (handlingSession == null || activePresetSlot < 0) return;
        int vehicle = simulation.car.vehicleType;
        HandlingTestArea.Telemetry result = handlingSession.telemetry();
        if (!result.complete || !result.valid) return;
        boolean changed = false;
        if (result.zeroTo100Seconds > 0f && recordedAcceleration < 0f) {
            garagePresets.recordAcceleration(vehicle, activePresetSlot,
                    result.zeroTo100Seconds);
            recordedAcceleration = result.zeroTo100Seconds;
            changed = true;
        }
        if (result.brake100to0Meters > 0f
                && (recordedBraking < 0f || result.brake100to0Meters < recordedBraking)) {
            garagePresets.recordBraking(vehicle, activePresetSlot,
                    result.brake100to0Meters);
            recordedBraking = result.brake100to0Meters;
            changed = true;
        }
        if (result.complete && !recordedHandlingFinish) {
            recordedHandlingFinish = true;
            if (result.valid && result.mode == HandlingTestArea.SKIDPAD)
                garagePresets.recordSkidpad(vehicle, activePresetSlot, result.score);
            if (result.valid && result.mode == HandlingTestArea.SLALOM)
                garagePresets.recordSlalom(vehicle, activePresetSlot,
                        result.elapsedSeconds);
            changed = true;
        }
        if (changed) persistPreset(vehicle, activePresetSlot);
    }

    public void onResume() {
        if (overlay.isPausedView() || overlay.isHudEditing()) host.requestRender();
        if (audio != null && overlay.isDriving()) audio.start();
        active = true;
        previousFrameNanos = 0L;
        accumulator = 0f;
    }

    public void onPause() {
        pauseForInterruption();
        active = false;
    }

    public void onDestroy() {
        if (audio != null) audio.release();
    }

    public void releaseTransientControls() {
        keyLeft = keyRight = keyAccelerate = keyBrake = keyHandbrake = false;
        keyHorn = gpHorn = touchHorn = false;
        keyLookBack = gpLookBack = false;
        renderer.setLookBackActive(false);
        overlay.setHornActive(false);
        if (audio != null) audio.setHorn(false);
        keyFreeCamUp = keyFreeCamDown = keyFreeCamFast = keyFreeCamSlow = false;
        cancelIgnitionPress();
        cancelResetPress();
        gpSteer = gpLeftY = gpThrottle = gpBrake = gpHandbrake = gpOrbitX = gpOrbitY = 0f;
        gpHandbrakeHeld = false;
        gpFovDownHeld = gpFovUpHeld = false;
        gpFovHoldSeconds = 0f;
        clearMenuDpadHold();
        flushFovPreference();
        overlay.setGamepadInputPreview(0f, 0f, 0f, 0f);
        overlay.releaseTransientControls();
        accumulator = 0f;
        previousFrameNanos = 0L;
    }

    public boolean isGamepadConnected() {
        return gamepadConnected;
    }

    public void setGamepadConnected(boolean connected, String name) {
        gamepadConnected = connected;
        if (!connected) {
            gpSteer = gpLeftY = gpThrottle = gpBrake = gpHandbrake = gpOrbitX = gpOrbitY = 0f;
            gpHandbrakeHeld = false;
            gpHorn = false;
            updateHornAudioState();
            gpLookBack = false;
            updateLookBackState();
            gpFovDownHeld = gpFovUpHeld = false;
            gpFovHoldSeconds = 0f;
            clearMenuDpadHold();
            flushFovPreference();
            if (ignitionGamepadHeld) {
                ignitionGamepadHeld = false;
                if (!isIgnitionHeld()) {
                    ignitionHoldSeconds = 0f;
                    ignitionLongPressTriggered = false;
                    overlay.setIgnitionButtonState(false, 0f);
                }
            }
            if (resetGamepadHeld) {
                resetGamepadHeld = false;
                if (!isResetHeld()) {
                    finishOrCancelResetPress(false);
                }
            }
        }
        overlay.setGamepadStatus(connected, name);
    }

    public void setGamepadAnalog(float steer, float throttle, float brake, float handbrake,
                                 float orbitX, float orbitY) {
        gpRawLeftX = Float.isFinite(steer) ? clamp(steer, -1f, 1f) : 0f;
        gpRawRightX = Float.isFinite(orbitX) ? clamp(orbitX, -1f, 1f) : 0f;
        gpRawRightY = Float.isFinite(orbitY) ? clamp(orbitY, -1f, 1f) : 0f;
        float adjLeft = clamp(gpRawLeftX - gpLeftCenter, -1f, 1f);
        gpSteer = applyAxisDeadzone(adjLeft, gpLeftDeadzone);
        gpThrottle = clamp(throttle, 0f, 1f);
        gpBrake = clamp(brake, 0f, 1f);
        gpHandbrake = Math.max(clamp(handbrake, 0f, 1f), gpHandbrakeHeld ? 1f : 0f);
        float rx = clamp(gpRawRightX - gpRightCenterX, -1f, 1f);
        float ry = clamp(gpRawRightY - gpRightCenterY, -1f, 1f);
        float rMag = (float) Math.hypot(rx, ry);
        if (rMag <= gpRightDeadzone || rMag <= 0.0001f) {
            gpOrbitX = 0f;
            gpOrbitY = 0f;
        } else {
            float scaled = Math.min(1f, (rMag - gpRightDeadzone) / Math.max(0.01f, 1f - gpRightDeadzone));
            float curved = scaled * scaled;
            gpOrbitX = (rx / rMag) * curved;
            gpOrbitY = (ry / rMag) * curved;
        }
        overlay.setGamepadInputPreview(gpSteer, gpThrottle, gpBrake, gpHandbrake);
        overlay.setGamepadStickTelemetry(adjLeft, rx, ry, gpOrbitX, gpOrbitY);
        if (Math.abs(gpSteer) > 0.01f || gpThrottle > 0.01f || gpBrake > 0.01f
                || gpHandbrake > 0.01f || Math.abs(gpOrbitX) > 0.01f || Math.abs(gpOrbitY) > 0.01f) {
            notifyUserInput();
        }
    }

    public void setGamepadLeftY(float leftY) {
        float raw = Float.isFinite(leftY) ? clamp(leftY, -1f, 1f) : 0f;
        gpLeftY = applyAxisDeadzone(raw, gpLeftDeadzone);
        if (Math.abs(gpLeftY) > 0.01f) {
            notifyUserInput();
        }
    }

    /** Resets the AFK idle timer and exits AFK cinematic view back to the active camera. */
    public void notifyUserInput() {
        idleSeconds = 0f;
        if (renderer.isAfkCinematicActive()) {
            renderer.setAfkCinematicActive(false);
            if (audio != null) audio.setCockpit(!renderer.isFreeCameraActive() && renderer.cameraMode == 2);
            host.requestOverlayRedraw();
        }
    }

    private static float applyAxisDeadzone(float value, float deadzone) {
        if (!Float.isFinite(value)) return 0f;
        float clamped = clamp(value, -1f, 1f);
        float mag = Math.abs(clamped);
        if (mag <= deadzone) return 0f;
        float scaled = Math.min(1f, (mag - deadzone) / Math.max(0.01f, 1f - deadzone));
        return clamped < 0f ? -scaled : scaled;
    }

    public boolean onGamepadButtonDown(int button) {
        notifyUserInput();
        if (overlay.isCapturingGamepadBind()) {
            if (button == GP_START) {
                overlay.cancelBindingCapture();
            } else {
                int action = overlay.capturingAction();
                bindings.setGamepadBinding(action, button);
                bindings.save(preferences);
                overlay.cancelBindingCapture();
                if (audio != null && overlay.areMenuClicksEnabled()) audio.playUiClick();
            }
            host.requestOverlayRedraw();
            return true;
        }
        if (overlay.isCapturingKeybind()) {
            if (button == GP_B || button == GP_START) {
                overlay.cancelBindingCapture();
                host.requestOverlayRedraw();
            }
            return true;
        }
        if (overlay.isReplaying()) {
            switch (button) {
                case GP_A: onReplayToggleRequested(); return true;
                case GP_B:
                case GP_START: onReplayExitRequested(); return true;
                case GP_LB: beginFovAdjust(-1); return true;
                case GP_RB: beginFovAdjust(1); return true;
                case GP_DPAD_LEFT: onReplayNudgeRequested(-5f); return true;
                case GP_DPAD_RIGHT: onReplayNudgeRequested(5f); return true;
                case GP_Y: onCamera(); return true;
                case GP_R3: onCameraViewReset(); return true;
                default: return false;
            }
        }
        if (!overlay.isDriving()) {
            if (overlay.isOnMap() && bindings.actionForGamepad(button) == ControlBindings.ACT_MAP) {
                clearMenuDpadHold();
                onMapClosed();
                return true;
            }
            switch (button) {
                case GP_START:
                    clearMenuDpadHold();
                    if (overlay.isOnMainMenu()) onPlay();
                    else handleBackNavigation();
                    return true;
                case GP_A:
                    clearMenuDpadHold();
                    return overlay.onMenuGamepadSelect();
                case GP_B:
                    clearMenuDpadHold();
                    if (!overlay.isOnMainMenu()) {
                        handleBackNavigation();
                        return true;
                    }
                    return false;
                case GP_DPAD_UP:
                    beginMenuDpadHold(button, 0, -1);
                    return true;
                case GP_DPAD_DOWN:
                    beginMenuDpadHold(button, 0, 1);
                    return true;
                case GP_DPAD_LEFT:
                    beginMenuDpadHold(button, -1, 0);
                    return true;
                case GP_DPAD_RIGHT:
                    beginMenuDpadHold(button, 1, 0);
                    return true;
                case GP_R3:
                    if (overlay.isPausedView()) {
                        onCameraViewReset();
                        return true;
                    }
                    return false;
                case GP_Y:
                    if (overlay.isPausedView()) {
                        onCamera();
                        return true;
                    }
                    return false;
                case GP_LB:
                    if (overlay.isPausedView()) {
                        beginFovAdjust(-1);
                        return true;
                    }
                    return overlay.onMenuGamepadShoulder(-1);
                case GP_RB:
                    if (overlay.isPausedView()) {
                        beginFovAdjust(1);
                        return true;
                    }
                    return overlay.onMenuGamepadShoulder(1);
                default:
                    return false;
            }
        }
        if (button == GP_START) {
            onMenuRequested();
            return true;
        }
        if (host.onGamepadQuickChat(button)) {
            return true;
        }
        int action = bindings.actionForGamepad(button);
        switch (action) {
            case ControlBindings.ACT_HANDBRAKE:
                gpHandbrakeHeld = true;
                gpHandbrake = 1f;
                overlay.setGamepadInputPreview(gpSteer, gpThrottle, gpBrake, gpHandbrake);
                return true;
            case ControlBindings.ACT_SHIFT_UP: onShiftRequested(1); return true;
            case ControlBindings.ACT_SHIFT_DOWN: onShiftRequested(-1); return true;
            case ControlBindings.ACT_CAMERA: onCamera(); return true;
            case ControlBindings.ACT_RESET_VIEW: onCameraViewReset(); return true;
            case ControlBindings.ACT_IGNITION: beginIgnitionPress(IGNITION_SRC_GAMEPAD); return true;
            case ControlBindings.ACT_REPAIR: onRepair(); return true;
            case ControlBindings.ACT_RESET_CAR: beginResetPress(RESET_SRC_GAMEPAD); return true;
            case ControlBindings.ACT_FOV_DOWN: beginFovAdjust(-1); return true;
            case ControlBindings.ACT_FOV_UP: beginFovAdjust(1); return true;
            case ControlBindings.ACT_HORN:
                gpHorn = true;
                updateHornAudioState();
                return true;
            case ControlBindings.ACT_LOOK_BACK:
                gpLookBack = true;
                updateLookBackState();
                return true;
            case ControlBindings.ACT_MAP:
                onMapRequested();
                return true;
            default: return false;
        }
    }

    public boolean onGamepadButtonUp(int button) {
        if (button == gpMenuDpadButton) {
            clearMenuDpadHold();
            if (!overlay.isDriving()) return true;
        }
        int action = bindings.actionForGamepad(button);
        if (action == ControlBindings.ACT_HANDBRAKE) {
            gpHandbrakeHeld = false;
            gpHandbrake = 0f;
            overlay.setGamepadInputPreview(gpSteer, gpThrottle, gpBrake, gpHandbrake);
            return true;
        }
        if (action == ControlBindings.ACT_IGNITION) {
            endIgnitionPress(IGNITION_SRC_GAMEPAD);
            return true;
        }
        if (action == ControlBindings.ACT_RESET_CAR) {
            endResetPress(RESET_SRC_GAMEPAD);
            return true;
        }
        if (action == ControlBindings.ACT_FOV_DOWN || (gpFovDownHeld && button == GP_LB)) {
            endFovAdjust(-1);
            return true;
        }
        if (action == ControlBindings.ACT_FOV_UP || (gpFovUpHeld && button == GP_RB)) {
            endFovAdjust(1);
            return true;
        }
        if (action == ControlBindings.ACT_HORN) {
            gpHorn = false;
            updateHornAudioState();
            return true;
        }
        if (action == ControlBindings.ACT_LOOK_BACK) {
            gpLookBack = false;
            updateLookBackState();
            return true;
        }
        return false;
    }

    private void beginMenuDpadHold(int button, int dx, int dy) {
        gpMenuDpadButton = button;
        gpMenuDpadDx = dx;
        gpMenuDpadDy = dy;
        gpMenuDpadHoldSeconds = 0f;
        gpMenuDpadRepeatSeconds = 0f;
        overlay.onMenuGamepadDirection(dx, dy);
    }

    private void clearMenuDpadHold() {
        gpMenuDpadButton = -1;
        gpMenuDpadDx = 0;
        gpMenuDpadDy = 0;
        gpMenuDpadHoldSeconds = 0f;
        gpMenuDpadRepeatSeconds = 0f;
    }

    private void beginFovAdjust(int direction) {
        if (direction < 0) gpFovDownHeld = true;
        else gpFovUpHeld = true;
        gpFovHoldSeconds = 0f;
        if (gpFovDownHeld && gpFovUpHeld) {
            resetCameraFov();
        } else {
            applyFovDelta(direction * 2f, true);
        }
    }

    private void endFovAdjust(int direction) {
        if (direction < 0) gpFovDownHeld = false;
        else gpFovUpHeld = false;
        gpFovHoldSeconds = 0f;
        flushFovPreference();
    }

    private void applyFovDelta(float deltaDegrees, boolean persistNow) {
        float fov = renderer.adjustFov(deltaDegrees);
        overlay.setCameraSettings(renderer.cameraSettings);
        gpFovDirty = true;
        if (persistNow) flushFovPreference();
        overlay.showFovFeedback(fov, Math.abs(renderer.fovOffset) < 0.25f);
        if (overlay.isPausedView()) host.requestRender();
        host.requestOverlayRedraw();
    }

    private void resetCameraFov() {
        float fov = renderer.setFovOffset(0f);
        overlay.setCameraSettings(renderer.cameraSettings);
        gpFovDirty = true;
        flushFovPreference();
        overlay.showFovFeedback(fov, true);
        if (overlay.isPausedView()) host.requestRender();
        host.requestOverlayRedraw();
    }

    private void flushFovPreference() {
        if (!gpFovDirty) return;
        gpFovDirty = false;
        preferences.putFloat("camera_fov_offset", renderer.fovOffset);
        preferences.flush();
    }

    private float shapedGamepadSteer() {
        float mag = Math.abs(gpSteer);
        if (mag <= 0.0001f) return 0f;
        // Progressive BeamNG-style stick curve: smooth fine control around center
        // at highway speeds (150+ km/h) while still reaching full lock cleanly.
        float exponent = 2.85f - 1.45f * overlay.getSteeringSensitivity();
        float shaped = (float) Math.pow(mag, exponent);
        return gpSteer < 0f ? -shaped : shaped;
    }

    public void pauseForInterruption() {
        releaseTransientControls();
        if (overlay.isDriving()) overlay.showPausedView();
        if (overlay.isReplaying()) {
            replayRunning = false;
            overlay.setReplayRunning(false);
        }
        if (audio != null) audio.pause();
    }

    public boolean isSceneRendering() {
        return overlay.isDriving() || overlay.isReplaying()
                || overlay.isPausedView() || overlay.isInGameMenu()
                || overlay.isHudEditing() || overlay.isOnGarage();
    }

    public void tick(long frameTimeNanos) {
        if (!active) return;
        boolean simulateWorld = overlay.isDriving()
                || (multiplayerActive && (overlay.isInGameMenu() || overlay.isOnGarage()));
        boolean renderScene = simulateWorld || overlay.isReplaying() || overlay.isOnGarage();
        if (renderScene != sceneRendering) {
            host.onSceneRenderingChanged(renderScene);
            if (renderScene) host.requestRender();
            sceneRendering = renderScene;
        }
        if (audio != null) {
            audio.setMenuMusicAllowed(!overlay.isPausedView() && !overlay.isReplaying());
        }
        renderer.setFrameTimeNanos(frameTimeNanos);
        float frameDt = previousFrameNanos != 0L
                ? Math.min(0.10f, Math.max(0f, (frameTimeNanos - previousFrameNanos) * 1.0e-9f))
                : 0f;
        if (frameDt > 0f && overlay.tickTransientFeedback(frameDt)) {
            host.requestOverlayRedraw();
        }
        if (frameDt > 0f && overlay.isMainMenu()) {
            overlay.advanceMainMenuAnimation(frameDt);
            host.requestOverlayRedraw();
        }
        if (frameDt > 0f && !overlay.isDriving() && !overlay.isReplaying()
                && gpMenuDpadButton >= 0) {
            gpMenuDpadHoldSeconds += frameDt;
            if (gpMenuDpadHoldSeconds >= 0.34f) {
                gpMenuDpadRepeatSeconds += frameDt;
                while (gpMenuDpadRepeatSeconds >= 0.11f) {
                    gpMenuDpadRepeatSeconds -= 0.11f;
                    overlay.onMenuGamepadDirection(gpMenuDpadDx, gpMenuDpadDy);
                }
            }
        } else if (overlay.isDriving() && gpMenuDpadButton >= 0) {
            clearMenuDpadHold();
        }
        if (frameDt > 0f
                && (overlay.isDriving() || overlay.isReplaying() || overlay.isPausedView())
                && (gpFovDownHeld ^ gpFovUpHeld)) {
            gpFovHoldSeconds += frameDt;
            if (gpFovHoldSeconds >= 0.24f) {
                float dir = gpFovUpHeld ? 1f : -1f;
                applyFovDelta(dir * 26f * frameDt, false);
            }
        }
        if (frameDt > 0f && isSceneRendering() && renderer.isFreeCameraActive()) {
            if (Math.abs(gpOrbitX) > 0.001f || Math.abs(gpOrbitY) > 0.001f) {
                renderer.rotateFreeCamera(gpOrbitX * 2.2f * frameDt, -gpOrbitY * 1.6f * frameDt);
            }
            float fwd = (keyAccelerate ? 1f : 0f) - (keyBrake ? 1f : 0f)
                    - (gamepadConnected ? gpLeftY : 0f);
            float right = (keyRight ? 1f : 0f) - (keyLeft ? 1f : 0f)
                    + (gamepadConnected ? gpSteer : 0f);
            float up = (keyFreeCamUp ? 1f : 0f) - (keyFreeCamDown ? 1f : 0f)
                    + (gamepadConnected ? (gpThrottle - gpBrake) : 0f);
            float flySpeed = keyFreeCamFast ? 48f : keyFreeCamSlow ? 5.5f : 16f;
            renderer.stepFreeCamera(fwd, right, up, flySpeed, frameDt);
        } else if (frameDt > 0f
                && (overlay.isDriving() || overlay.isReplaying()
                        || overlay.isPausedView() || overlay.isOnGarage())
                && (Math.abs(gpOrbitX) > 0.001f || Math.abs(gpOrbitY) > 0.001f)) {
            if (overlay.isOnGarage()) {
                renderer.adjustSetupCameraOrbit(gpOrbitX * 2.2f * frameDt,
                        gpOrbitY * 1.6f * frameDt);
                host.requestRender();
            } else {
            int camMode = renderer.cameraMode;
            // Third-person cameras orbit the eye around the car (negative orbitYaw
            // turns the view right, negative orbitPitch lowers the eye to look up),
            // whereas first-person cameras rotate the look target directly.
            boolean thirdPersonOrbit = camMode == 0 || camMode == 3 || camMode == 4;
            float yawSign = thirdPersonOrbit ? -1f : 1f;
            float pitchSign = thirdPersonOrbit ? 1f : -1f;
            float nextYaw = renderer.orbitYaw + yawSign * gpOrbitX * 2.2f * frameDt;
            if (camMode == 0) {
                nextYaw = clamp(nextYaw, -0.85f, 0.85f);
            } else if (camMode == 1) {
                nextYaw = clamp(nextYaw, -1.25f, 1.25f);
            } else {
                float pi = (float) Math.PI;
                while (nextYaw > pi) nextYaw -= 2f * pi;
                while (nextYaw < -pi) nextYaw += 2f * pi;
            }
            float minPitch = camMode == 0 ? -0.4f
                    : camMode == 1 ? -0.26f
                    : camMode == 2 ? -0.225f
                    : camMode == 3 ? -0.2f : -0.26f;
            float maxPitch = camMode == 0 ? 0.9f
                    : camMode == 1 ? 0.79f
                    : camMode == 2 ? 0.825f
                    : camMode == 3 ? 1.18f : 1.04f;
            renderer.orbitYaw = nextYaw;
            renderer.orbitPitch = clamp(renderer.orbitPitch + pitchSign * gpOrbitY * 1.6f * frameDt,
                    minPitch, maxPitch);
            if (overlay.isPausedView()) host.requestRender();
            }
        }
        if (frameDt > 0f && overlay.isDriving()
                && !renderer.isFreeCameraActive() && !rewindingActive) {
            if (keyLeft || keyRight || keyAccelerate || keyBrake || keyHandbrake) {
                notifyUserInput();
            } else {
                idleSeconds += frameDt;
                if (idleSeconds >= AFK_CINEMATIC_TIMEOUT_SECONDS
                        && !renderer.isAfkCinematicActive()) {
                    renderer.setAfkCinematicActive(true);
                    if (audio != null) audio.setCockpit(false);
                    host.requestOverlayRedraw();
                }
            }
        } else {
            idleSeconds = 0f;
            if (renderer.isAfkCinematicActive()) {
                renderer.setAfkCinematicActive(false);
                if (audio != null) audio.setCockpit(!renderer.isFreeCameraActive() && renderer.cameraMode == 2);
            }
        }
        int freeSerial = renderer.freeCameraMutationSerial();
        if (freeSerial != lastSeenFreeCamSerial) {
            lastSeenFreeCamSerial = freeSerial;
            if (overlay.isPausedView()) host.requestRender();
        }
        if (previousFrameNanos != 0L && simulateWorld) {
            float elapsed = Math.min(0.10f, (frameTimeNanos - previousFrameNanos) * 1.0e-9f);
            updateIgnitionHold(Math.max(0f, elapsed));
            updateResetHold(Math.max(0f, elapsed));
            if (rewindingActive) {
                accumulator = 0f;
            } else {
                accumulator += Math.max(0f, elapsed);
            }
            int steps = 0;
            while (!rewindingActive && accumulator >= FIXED_STEP && steps < 6) {
                if (renderer.isFreeCameraActive() || overlay.isInGameMenu() || overlay.isOnGarage()) {
                    controls.steer = 0f;
                    controls.throttle = 0f;
                    controls.brake = 0f;
                    controls.handbrake = 0f;
                } else {
                    overlay.fillControls(controls);
                    if (keyLeft) controls.steer -= 1f;
                    if (keyRight) controls.steer += 1f;
                    if (gamepadConnected) {
                        controls.steer += shapedGamepadSteer();
                        controls.throttle = Math.max(controls.throttle, gpThrottle);
                        controls.brake = Math.max(controls.brake, gpBrake);
                        controls.handbrake = Math.max(controls.handbrake, gpHandbrake);
                    }
                    controls.steer = clamp(controls.steer, -1f, 1f);
                    if (keyAccelerate) controls.throttle = 1f;
                    if (keyBrake) controls.brake = 1f;
                    if (keyHandbrake) controls.handbrake = 1f;
                }
                synchronized (simulation) {
                    simulation.step(FIXED_STEP, controls);
                    replay.record(simulation, FIXED_STEP);
                    Simulation.Car car = simulation.car;
                    rewindBuffer.record(car, FIXED_STEP);
                    session.sample(car, controls, FIXED_STEP);
                    if (handlingSession != null) {
                        float tireSlip = Math.max(Math.max(car.tireSlip[0], car.tireSlip[1]),
                                Math.max(car.tireSlip[2], car.tireSlip[3]));
                        handlingSession.update(FIXED_STEP, car.x, car.z,
                                Math.abs(car.speedKmh) / 3.6f, tireSlip,
                                car.stabilityState.intervening ? 1f : 0f,
                                controls.brake, car.gear, car.engineTorqueNm);
                        recordHandlingResults();
                    }
                    navigator.update(car.x, car.z, car.y, car.yaw);
                    if (navigator.hasArrived()) {
                        String arrivedDest = navigator.destinationName();
                        navigator.clear();
                        overlay.showNavigationArrivedFeedback(arrivedDest);
                        if (audio != null && overlay.areMenuClicksEnabled()) audio.playUiClick();
                    }
                    int priorChallengeStatus = challenges.status;
                    challenges.sample(car, controls, FIXED_STEP);
                    if (priorChallengeStatus != CrashChallenges.COMPLETED
                            && challenges.status == CrashChallenges.COMPLETED) {
                        preferences.putFloat("challenge_score_" + challenges.selected,
                                challenges.bestScore(challenges.selected));
                        preferences.putFloat("challenge_time_" + challenges.selected,
                                challenges.bestTime(challenges.selected));
                        preferences.flush();
                    }
                    if (simulation.lapTimer.consumeBestLapDirty()) {
                        int vt = car.vehicleType;
                        preferences.putFloat("best_lap_ngp_v" + vt,
                                simulation.lapTimer.bestLapForVehicle(vt));
                        preferences.flush();
                    }
                    if (audio != null) {
                        audio.setSurface(Simulation.offroadBlend(car.x, car.z));
                        audio.setKerbRumble(car.kerbRumble);
                        audio.setWeather(simulation.weather.rainIntensity(),
                                simulation.weather.asphaltWetness());
                        audio.setTurboLevel(Simulation.effectiveTurboLevel(
                                car.vehicleType, car.upgradeTurbo));
                        audio.setDynamics(controls.brake,
                                Math.max(Math.max(car.tireSlip[0], car.tireSlip[1]),
                                        Math.max(car.tireSlip[2], car.tireSlip[3])));
                        audio.setVehicle(car.rpm, car.speedKmh,
                                controls.throttle, controls.handbrake,
                                car.gear, car.turboSpool);
                        audio.setTrafficSnapshot(car.x, car.z, car.yaw,
                                car.speedKmh, simulation.audioSnapshotCars());
                        audio.setHorn(isHornActive());
                        audio.setRemotePeersSnapshot(simulation.remotePlayers);
                        Simulation.DamageEvent latest = car.damageEvents.isEmpty() ? null
                                : car.damageEvents.get(car.damageEvents.size() - 1);
                        if (latest != null && latest != lastSoundImpact) {
                            float impactNorm = clamp(latest.depth / 0.48f, 0.18f, 1f);
                            audio.impact(impactNorm,
                                    latest.localY > 0.35f ? AudioOutput.IMPACT_GLASS
                                            : AudioOutput.IMPACT_METAL, latest.localX);
                            host.onHapticImpact(impactNorm);
                        }
                        lastSoundImpact = latest;
                        if (lastAudioAfterfireCounter < 0) {
                            lastAudioAfterfireCounter = car.afterfireCounter;
                        } else if (car.afterfireCounter != lastAudioAfterfireCounter) {
                            lastAudioAfterfireCounter = car.afterfireCounter;
                            audio.exhaustBackfire(car.afterfireIntensity);
                        }
                    }
                    if (lastHapticGear != Integer.MIN_VALUE && car.gear != lastHapticGear) {
                        host.onHapticGearShift(car.gear);
                    }
                    lastHapticGear = car.gear;
                    accumulator -= FIXED_STEP;
                    if (steps == 5) accumulator = 0f;
                    renderer.renderInterpolation = clamp(
                            accumulator / FIXED_STEP, 0f, 1f);
                }
                steps++;
            }
        } else if (previousFrameNanos != 0L && overlay.isReplaying()) {
            float elapsed = Math.min(0.10f,
                    Math.max(0f, (frameTimeNanos - previousFrameNanos) * 1.0e-9f));
            if (replayRunning) {
                synchronized (simulation) {
                    replayRunning = replay.advance(elapsed);
                }
                overlay.setReplayRunning(replayRunning);
            }
        } else if (!overlay.isDriving()) {
            if (isIgnitionHeld()) cancelIgnitionPress();
            if (isResetHeld() || rewindingActive) cancelResetPress();
            accumulator = 0f;
        }
        synchronized (simulation) {
            renderer.rewindingActive = rewindingActive;
            renderer.renderInterpolation = simulateWorld
                    && previousFrameNanos != 0L && !rewindingActive
                    ? clamp(accumulator / FIXED_STEP, 0f, 1f) : 1f;
        }
        previousFrameNanos = frameTimeNanos;
        if (overlay.isDriving() || overlay.isReplaying()) {
            host.requestOverlayRedraw();
        }
    }

    public boolean onRawKeyDown(String code, boolean isRepeat) {
        return onRawKeyDown(code, isRepeat, false);
    }

    public boolean onRawKeyDown(String code, boolean isRepeat, boolean ctrlPressed) {
        if (code == null || code.isEmpty()) return false;
        notifyUserInput();
        if (overlay.isCapturingKeybind()) {
            if (!isRepeat) {
                if ("Escape".equals(code)) {
                    overlay.cancelBindingCapture();
                } else {
                    int action = overlay.capturingAction();
                    bindings.setKeyBinding(action, code);
                    bindings.save(preferences);
                    overlay.cancelBindingCapture();
                    if (audio != null && overlay.areMenuClicksEnabled()) audio.playUiClick();
                }
                host.requestOverlayRedraw();
            }
            return true;
        }
        if (overlay.isCapturingGamepadBind() && "Escape".equals(code)) {
            if (!isRepeat) {
                overlay.cancelBindingCapture();
                host.requestOverlayRedraw();
            }
            return true;
        }
        if (ctrlPressed && isSceneRendering()
                && ("KeyC".equals(code) || bindings.actionForKey(code) == ControlBindings.ACT_CAMERA)) {
            if (!isRepeat) onToggleFreeCamera();
            return true;
        }
        if (renderer.isFreeCameraActive() && isSceneRendering()) {
            int fcAction = bindings.actionForKey(code);
            if ("KeyW".equals(code) || "ArrowUp".equals(code)
                    || fcAction == ControlBindings.ACT_THROTTLE) {
                keyAccelerate = true; return true;
            }
            if ("KeyS".equals(code) || "ArrowDown".equals(code)
                    || fcAction == ControlBindings.ACT_BRAKE) {
                keyBrake = true; return true;
            }
            if ("KeyA".equals(code) || "ArrowLeft".equals(code)
                    || fcAction == ControlBindings.ACT_STEER_LEFT) {
                keyLeft = true; return true;
            }
            if ("KeyD".equals(code) || "ArrowRight".equals(code)
                    || fcAction == ControlBindings.ACT_STEER_RIGHT) {
                keyRight = true; return true;
            }
            if ("KeyE".equals(code) || "Space".equals(code)) {
                keyFreeCamUp = true; return true;
            }
            if ("KeyQ".equals(code)) {
                keyFreeCamDown = true; return true;
            }
            if ("ShiftLeft".equals(code) || "ShiftRight".equals(code)) {
                keyFreeCamFast = true; return true;
            }
            if ("AltLeft".equals(code) || "AltRight".equals(code)) {
                keyFreeCamSlow = true; return true;
            }
            if (fcAction == ControlBindings.ACT_FOV_DOWN || "BracketLeft".equals(code)) {
                applyFovDelta(-2f, true); return true;
            }
            if (fcAction == ControlBindings.ACT_FOV_UP || "BracketRight".equals(code)) {
                applyFovDelta(2f, true); return true;
            }
            if (fcAction == ControlBindings.ACT_CAMERA || "KeyC".equals(code)) {
                if (!isRepeat) onCamera();
                return true;
            }
            if (fcAction == ControlBindings.ACT_RESET_VIEW || "KeyV".equals(code)) {
                if (!isRepeat) onCameraViewReset();
                return true;
            }
            if ("KeyP".equals(code) || "Escape".equals(code)) {
                if (!isRepeat) handleBackNavigation();
                return true;
            }
        }
        if (overlay.isReplaying()) {
            int action = bindings.actionForKey(code);
            if (action == ControlBindings.ACT_FOV_DOWN || "BracketLeft".equals(code)) {
                applyFovDelta(-2f, true); return true;
            }
            if (action == ControlBindings.ACT_FOV_UP || "BracketRight".equals(code)) {
                applyFovDelta(2f, true); return true;
            }
            if (isRepeat) return true;
            if ("Escape".equals(code) || "KeyP".equals(code)) { onReplayExitRequested(); return true; }
            if ("Space".equals(code)) { onReplayToggleRequested(); return true; }
            if ("ArrowLeft".equals(code) || "KeyA".equals(code)) { onReplayNudgeRequested(-5f); return true; }
            if ("ArrowRight".equals(code) || "KeyD".equals(code)) { onReplayNudgeRequested(5f); return true; }
            if (action == ControlBindings.ACT_CAMERA || "KeyC".equals(code)) { onCamera(); return true; }
            if (action == ControlBindings.ACT_RESET_VIEW || "KeyV".equals(code)) { onCameraViewReset(); return true; }
            return true;
        }
        if (!overlay.isDriving()) {
            if (overlay.isOnGarage()) {
                int action = bindings.actionForKey(code);
                if (action == ControlBindings.ACT_FOV_DOWN || "BracketLeft".equals(code)) {
                    applyFovDelta(-2f, true); return true;
                }
                if (action == ControlBindings.ACT_FOV_UP || "BracketRight".equals(code)) {
                    applyFovDelta(2f, true); return true;
                }
                if (action == ControlBindings.ACT_RESET_VIEW || "KeyV".equals(code)) {
                    if (!isRepeat) renderer.resetSetupCamera();
                    return true;
                }
                if ("ArrowUp".equals(code)) { overlay.onMenuGamepadDirection(0, -1); return true; }
                if ("ArrowDown".equals(code)) { overlay.onMenuGamepadDirection(0, 1); return true; }
                if ("ArrowLeft".equals(code)) { overlay.onMenuGamepadDirection(-1, 0); return true; }
                if ("ArrowRight".equals(code)) { overlay.onMenuGamepadDirection(1, 0); return true; }
                if ("Enter".equals(code) || "Space".equals(code)) {
                    if (!isRepeat) overlay.onMenuGamepadSelect();
                    return true;
                }
                if ("KeyQ".equals(code)) {
                    if (!isRepeat) overlay.onMenuGamepadShoulder(-1);
                    return true;
                }
                if ("KeyE".equals(code)) {
                    if (!isRepeat) overlay.onMenuGamepadShoulder(1);
                    return true;
                }
            }
            if (overlay.isPausedView()) {
                int action = bindings.actionForKey(code);
                if (action == ControlBindings.ACT_FOV_DOWN || "BracketLeft".equals(code)) {
                    applyFovDelta(-2f, true); return true;
                }
                if (action == ControlBindings.ACT_FOV_UP || "BracketRight".equals(code)) {
                    applyFovDelta(2f, true); return true;
                }
                if (action == ControlBindings.ACT_CAMERA || "KeyC".equals(code)) {
                    if (!isRepeat) onCamera();
                    return true;
                }
                if (action == ControlBindings.ACT_RESET_VIEW || "KeyV".equals(code)) {
                    if (!isRepeat) onCameraViewReset();
                    return true;
                }
            }
            if (overlay.isOnMap() && bindings.actionForKey(code) == ControlBindings.ACT_MAP) {
                if (!isRepeat) onMapClosed();
                return true;
            }
            if ("KeyP".equals(code) || "Escape".equals(code)) {
                if (!isRepeat) handleBackNavigation();
                return true;
            }
            return false;
        }
        if ("Escape".equals(code)) {
            if (!isRepeat) handleBackNavigation();
            return true;
        }
        int action = bindings.actionForKey(code);
        switch (action) {
            case ControlBindings.ACT_STEER_LEFT: keyLeft = true; return true;
            case ControlBindings.ACT_STEER_RIGHT: keyRight = true; return true;
            case ControlBindings.ACT_THROTTLE: keyAccelerate = true; return true;
            case ControlBindings.ACT_BRAKE: keyBrake = true; return true;
            case ControlBindings.ACT_HANDBRAKE: keyHandbrake = true; return true;
            case ControlBindings.ACT_FOV_DOWN: applyFovDelta(-2f, true); return true;
            case ControlBindings.ACT_FOV_UP: applyFovDelta(2f, true); return true;
            case ControlBindings.ACT_SHIFT_UP:
                if (!isRepeat) onShiftRequested(1);
                return true;
            case ControlBindings.ACT_SHIFT_DOWN:
                if (!isRepeat) onShiftRequested(-1);
                return true;
            case ControlBindings.ACT_CAMERA:
                if (!isRepeat) onCamera();
                return true;
            case ControlBindings.ACT_RESET_VIEW:
                if (!isRepeat) onCameraViewReset();
                return true;
            case ControlBindings.ACT_RESET_CAR:
                if (!isRepeat) beginResetPress(RESET_SRC_KEY);
                return true;
            case ControlBindings.ACT_REPAIR:
                if (!isRepeat) onRepair();
                return true;
            case ControlBindings.ACT_IGNITION:
                if (!isRepeat) beginIgnitionPress(IGNITION_SRC_KEY);
                return true;
            case ControlBindings.ACT_HORN:
                keyHorn = true;
                updateHornAudioState();
                return true;
            case ControlBindings.ACT_LOOK_BACK:
                keyLookBack = true;
                updateLookBackState();
                return true;
            case ControlBindings.ACT_MAP:
                if (!isRepeat) onMapRequested();
                return true;
            default:
                if ("KeyP".equals(code)) {
                    if (!isRepeat) handleBackNavigation();
                    return true;
                }
                return false;
        }
    }

    public boolean onRawKeyUp(String code) {
        if (code == null || code.isEmpty()) return false;
        boolean handled = false;
        if ("KeyE".equals(code) || "Space".equals(code)) {
            if (keyFreeCamUp) { keyFreeCamUp = false; handled = true; }
        }
        if ("KeyQ".equals(code)) {
            if (keyFreeCamDown) { keyFreeCamDown = false; handled = true; }
        }
        if ("ShiftLeft".equals(code) || "ShiftRight".equals(code)) {
            if (keyFreeCamFast) { keyFreeCamFast = false; handled = true; }
        }
        if ("AltLeft".equals(code) || "AltRight".equals(code)) {
            if (keyFreeCamSlow) { keyFreeCamSlow = false; handled = true; }
        }
        if ("KeyW".equals(code) || "ArrowUp".equals(code)) keyAccelerate = false;
        if ("KeyS".equals(code) || "ArrowDown".equals(code)) keyBrake = false;
        if ("KeyA".equals(code) || "ArrowLeft".equals(code)) keyLeft = false;
        if ("KeyD".equals(code) || "ArrowRight".equals(code)) keyRight = false;
        int action = bindings.actionForKey(code);
        switch (action) {
            case ControlBindings.ACT_STEER_LEFT: keyLeft = false; return true;
            case ControlBindings.ACT_STEER_RIGHT: keyRight = false; return true;
            case ControlBindings.ACT_THROTTLE: keyAccelerate = false; return true;
            case ControlBindings.ACT_BRAKE: keyBrake = false; return true;
            case ControlBindings.ACT_HANDBRAKE: keyHandbrake = false; return true;
            case ControlBindings.ACT_IGNITION: endIgnitionPress(IGNITION_SRC_KEY); return true;
            case ControlBindings.ACT_RESET_CAR: endResetPress(RESET_SRC_KEY); return true;
            case ControlBindings.ACT_HORN:
                keyHorn = false;
                updateHornAudioState();
                return true;
            case ControlBindings.ACT_LOOK_BACK:
                keyLookBack = false;
                updateLookBackState();
                return true;
            default: return handled;
        }
    }

    private static String legacyKeyCode(int key) {
        switch (key) {
            case KEY_LEFT: return "KeyA";
            case KEY_RIGHT: return "KeyD";
            case KEY_UP: return "KeyW";
            case KEY_DOWN: return "KeyS";
            case KEY_SPACE: return "Space";
            case KEY_E: return "KeyE";
            case KEY_Q: return "KeyQ";
            case KEY_C: return "KeyC";
            case KEY_V: return "KeyV";
            case KEY_R: return "KeyR";
            case KEY_T: return "KeyT";
            case KEY_I: return "KeyI";
            case KEY_BRACKET_LEFT: return "BracketLeft";
            case KEY_BRACKET_RIGHT: return "BracketRight";
            case KEY_P: return "KeyP";
            case KEY_ESCAPE: return "Escape";
            default: return "";
        }
    }

    public boolean onKeyDown(int key, boolean isRepeat) {
        return onRawKeyDown(legacyKeyCode(key), isRepeat);
    }

    public boolean onKeyUp(int key) {
        return onRawKeyUp(legacyKeyCode(key));
    }

    public void handleBackNavigation() {
        if (overlay.isReplaying()) {
            onReplayExitRequested();
        } else if (overlay.isHudEditing()) {
            onHudLayoutCancelled();
        } else if (overlay.isOnDamageMenu()) {
            onDamageClosed();
        } else if (overlay.isDriving()) {
            onPauseRequested();
        } else if (overlay.isPaused()) {
            onResumeRequested();
        } else if (overlay.isOnGarage()) {
            overlay.closeGarage();
        } else if (overlay.isOnSettings()) {
            overlay.closeSettings();
        } else if (overlay.isOnTrafficMenu()) {
            overlay.closeTrafficMenu();
        } else if (overlay.isOnMap()) {
            onMapClosed();
        } else if (overlay.isOnChallenges()) {
            overlay.closeChallenges();
        } else if (!overlay.isOnMainMenu()) {
            overlay.showMainMenu();
        } else {
            host.onExitRequested();
        }
    }

    @Override public void onPlay() { startDrive(0); }
    @Override public void onPlayAt(int spawnIndex) { startDrive(spawnIndex); }

    private void startDrive(int spawnIndex) {
        handlingSession = null;
        overlay.setHandlingSession(null);
        driveStartedMapId = RoadNetwork.activeMap();
        activeSpawnIndex = clampInt(spawnIndex, 0, HudOverlay.mapSpawnCount() - 1);
        synchronized (simulation) {
            replay.clear();
            rewindBuffer.clear();
            int wantDensity = RoadNetwork.isCircuitMap() ? circuitTrafficDensity : impactValleyTrafficDensity;
            int wantMode = RoadNetwork.isCircuitMap() ? circuitTrafficMode : impactValleyTrafficMode;
            simulation.trafficDensity = wantDensity;
            simulation.trafficMode = wantMode;
            simulation.reset();
            if (!multiplayerActive) {
                simulation.weather.randomize(nextTrafficSeed()
                        ^ (RoadNetwork.activeMap() * 0x9E3779B97F4A7C15L));
            }
            vehicleSetup.apply(simulation.car);
            positionAtSpawn(activeSpawnIndex);
            simulation.settleStaticSuspension();
            simulation.randomizeTraffic(nextTrafficSeed());
            session.reset();
            challenges.abandon();
            replay.record(simulation, 0f);
            rewindBuffer.record(simulation.car, 0f);
        }
        renderer.exitFreeCamera();
        renderer.resetVisualPose();
        lastSoundImpact = null;
        lastHapticGear = simulation.car.gear;
        navigator.clear();
        overlay.showGame();
        if (audio != null) audio.start();
        previousFrameNanos = 0L;
        accumulator = 0f;
    }

    @Override
    public void onMapSelected(int mapId) {
        selectWorldMap(mapId, true);
    }

    private void selectWorldMap(int mapId, boolean notifyHost) {
        int clamped = mapId == RoadNetwork.MAP_NURBURGRING_GP
                ? RoadNetwork.MAP_NURBURGRING_GP : RoadNetwork.MAP_IMPACT_VALLEY;
        if (RoadNetwork.activeMap() == clamped) return;
        RoadNetwork.setActiveMap(clamped);
        preferences.putInt("active_map", clamped);
        preferences.flush();
        navigator.clear();
        overlay.resetSelectedMapSpawn();
        boolean resetShowroom = !overlay.isDriving() && !overlay.isPaused() && !overlay.isInGameMenu();
        synchronized (simulation) {
            int wantDensity = RoadNetwork.isCircuitMap() ? circuitTrafficDensity : impactValleyTrafficDensity;
            int wantMode = RoadNetwork.isCircuitMap() ? circuitTrafficMode : impactValleyTrafficMode;
            simulation.trafficDensity = wantDensity;
            simulation.trafficMode = wantMode;
            if (resetShowroom) {
                simulation.reset();
                upgradeCatalog.applyTo(simulation.car.vehicleType, simulation.car);
                vehicleSetup.apply(simulation.car);
                positionAtSpawn(0);
                simulation.settleStaticSuspension();
            }
        }
        if (resetShowroom) renderer.resetVisualPose();
        if (notifyHost) host.onHostMapChanged(clamped);
        host.requestOverlayRedraw();
    }

    @Override
    public void onTrafficDensityChanged(int density) {
        if (multiplayerActive && simulation.multiplayerTrafficGuest) return;
        int clamped = clampInt(density, Simulation.TRAFFIC_DENSITY_OFF, Simulation.TRAFFIC_DENSITY_HEAVY);
        if (RoadNetwork.isCircuitMap()) circuitTrafficDensity = clamped;
        else impactValleyTrafficDensity = clamped;
        boolean notifyMpTraffic = false;
        boolean mpTrafficEnabled = clamped > Simulation.TRAFFIC_DENSITY_OFF;
        synchronized (simulation) {
            if (multiplayerActive && !simulation.multiplayerTrafficGuest) {
                simulation.multiplayerTrafficSuppressed = !mpTrafficEnabled;
                notifyMpTraffic = true;
            }
            int mode = RoadNetwork.isCircuitMap() ? circuitTrafficMode : impactValleyTrafficMode;
            simulation.configureTraffic(clamped, mode, nextTrafficSeed());
        }
        if (notifyMpTraffic) host.onHostTrafficEnabledChanged(mpTrafficEnabled);
        host.requestOverlayRedraw();
    }

    @Override
    public void onTrafficModeChanged(int mode) {
        if (multiplayerActive && simulation.multiplayerTrafficGuest) return;
        int clamped = mode == Simulation.TRAFFIC_MODE_FAST
                ? Simulation.TRAFFIC_MODE_FAST : Simulation.TRAFFIC_MODE_STANDARD;
        if (RoadNetwork.isCircuitMap()) circuitTrafficMode = clamped;
        else impactValleyTrafficMode = clamped;
        synchronized (simulation) {
            int density = RoadNetwork.isCircuitMap() ? circuitTrafficDensity : impactValleyTrafficDensity;
            simulation.configureTraffic(density, clamped, nextTrafficSeed());
        }
        host.requestOverlayRedraw();
    }

    @Override
    public void onTrafficRespawnRequested() {
        if (multiplayerActive && simulation.multiplayerTrafficGuest) return;
        boolean notifyMpTraffic = false;
        synchronized (simulation) {
            int density = RoadNetwork.isCircuitMap() ? circuitTrafficDensity : impactValleyTrafficDensity;
            int mode = RoadNetwork.isCircuitMap() ? circuitTrafficMode : impactValleyTrafficMode;
            if (density <= Simulation.TRAFFIC_DENSITY_OFF) {
                density = Simulation.TRAFFIC_DENSITY_NORMAL;
                if (RoadNetwork.isCircuitMap()) circuitTrafficDensity = density;
                else impactValleyTrafficDensity = density;
            }
            if (multiplayerActive && !simulation.multiplayerTrafficGuest) {
                simulation.multiplayerTrafficSuppressed = false;
                notifyMpTraffic = true;
            }
            simulation.configureTraffic(density, mode, nextTrafficSeed());
        }
        if (notifyMpTraffic) host.onHostTrafficEnabledChanged(true);
        host.requestOverlayRedraw();
    }

    @Override
    public void onChallengeSelected(int challengeIndex) {
        if (challengeIndex < 0 || challengeIndex >= CrashChallenges.count()) return;
        selectWorldMap(RoadNetwork.MAP_IMPACT_VALLEY, true);
        driveStartedMapId = RoadNetwork.MAP_IMPACT_VALLEY;
        handlingSession = null;
        overlay.setHandlingSession(null);
        synchronized (simulation) {
            replay.clear();
            rewindBuffer.clear();
            simulation.reset();
            vehicleSetup.apply(simulation.car);
            positionAtChallenge(challengeIndex);
            session.reset();
            challenges.start(challengeIndex, simulation.car);
            replay.record(simulation, 0f);
            rewindBuffer.record(simulation.car, 0f);
        }
        renderer.exitFreeCamera();
        renderer.resetVisualPose();
        lastSoundImpact = null;
        lastHapticGear = simulation.car.gear;
        navigator.clear();
        overlay.showGame();
        if (audio != null) audio.start();
        previousFrameNanos = 0L;
        accumulator = 0f;
    }

    @Override
    public void onHandlingSelected(int mode) {
        if (mode < HandlingTestArea.DRAG || mode > HandlingTestArea.SLALOM) return;
        selectWorldMap(RoadNetwork.MAP_IMPACT_VALLEY, true);
        driveStartedMapId = RoadNetwork.MAP_IMPACT_VALLEY;
        handlingSession = new HandlingTestArea.Session(mode);
        overlay.setHandlingSession(handlingSession);
        recordedAcceleration = recordedBraking = -1f;
        recordedHandlingFinish = false;
        synchronized (simulation) {
            replay.clear();
            rewindBuffer.clear();
            simulation.reset();
            vehicleSetup.apply(simulation.car);
            positionAtHandling(mode);
            simulation.randomizeTraffic(nextTrafficSeed());
            session.reset();
            challenges.abandon();
            replay.record(simulation, 0f);
            rewindBuffer.record(simulation.car, 0f);
        }
        renderer.exitFreeCamera();
        renderer.resetVisualPose();
        lastSoundImpact = null;
        lastHapticGear = simulation.car.gear;
        navigator.clear();
        overlay.showGame();
        if (audio != null) audio.start();
        previousFrameNanos = 0L;
        accumulator = 0f;
    }

    private void positionAtHandling(int mode) {
        positionAtWorld(HandlingTestArea.startX(mode),
                HandlingTestArea.startZ(mode), HandlingTestArea.startYaw(mode));
    }

    private void positionAtSpawn(int index) {
        positionAtWorld(HudOverlay.mapSpawnX(index),
                HudOverlay.mapSpawnZ(index), HudOverlay.mapSpawnYaw(index));
    }

    private void positionAtChallenge(int index) {
        CrashChallenges.Challenge challenge = CrashChallenges.challenge(index);
        positionAtWorld(challenge.spawnX, challenge.spawnZ, challenge.spawnYaw);
    }

    private void positionAtWorld(float x, float z, float yaw) {
        Simulation.Car car = simulation.car;
        car.x = x;
        car.z = z;
        car.yaw = yaw;
        float deck = RoadNetwork.bridgeDeckHeight(car.x, car.z);
        float heightHint = Float.isNaN(deck)
                ? RoadNetwork.terrainHeight(car.x, car.z) + 1.075f
                : deck + 1.075f;
        car.y = RoadNetwork.drivingSurfaceHeight(car.x, car.z, heightHint) + 1.075f;
    }

    @Override public void onPauseRequested() {
        releaseTransientControls();
        overlay.showPausedView();
        if (audio != null) audio.pause();
    }
    @Override public void onMenuRequested() {
        releaseTransientControls();
        overlay.showPauseMenu();
        if (audio != null) audio.pause();
    }
    @Override public void onHudEditRequested() {
        releaseTransientControls();
        overlay.showHudEditor();
        if (audio != null) audio.pause();
        host.requestRender();
    }
    @Override public void onHudLayoutSaved(boolean telemetry, boolean electronics,
                                           boolean performance, boolean weather,
                                           boolean minimap, boolean mirror,
                                           boolean speedometer, boolean controls,
                                           boolean pedals, boolean handbrake, boolean shifter,
                                           float minimapWidth, float minimapHeight,
                                           float[] offsetX, float[] offsetY) {
        renderer.rearViewMirrorEnabled = mirror;
        preferences.putBoolean("hud_show_telemetry", telemetry);
        preferences.putBoolean("hud_show_electronics", electronics);
        preferences.putBoolean("hud_show_performance", performance);
        preferences.putBoolean("hud_show_weather", weather);
        preferences.putBoolean("hud_show_minimap", minimap);
        preferences.putBoolean("rear_view_mirror", mirror);
        preferences.putBoolean("hud_show_speedometer", speedometer);
        preferences.putBoolean("hud_show_controls", controls);
        preferences.putBoolean("hud_show_pedals", pedals);
        preferences.putBoolean("hud_show_handbrake", handbrake);
        preferences.putBoolean("hud_show_shifter", shifter);
        preferences.putFloat("hud_minimap_width", minimapWidth);
        preferences.putFloat("hud_minimap_height", minimapHeight);
        if (offsetX != null && offsetY != null) {
            int n = Math.min(HudOverlay.HUD_ELEMENT_COUNT,
                    Math.min(offsetX.length, offsetY.length));
            for (int i = 0; i < n; i++) {
                preferences.putFloat("hud_ox_" + i, offsetX[i]);
                preferences.putFloat("hud_oy_" + i, offsetY[i]);
            }
        }
        preferences.flush();
        onResumeRequested();
    }
    @Override public void onHudLayoutCancelled() {
        onResumeRequested();
    }
    @Override public void onMapRequested() {
        releaseTransientControls();
        overlay.showMapFromDrive();
        if (audio != null) audio.pause();
        accumulator = 0f;
        previousFrameNanos = 0L;
    }
    @Override public void onNavigateToSpawn(int spawnIndex) {
        int clamped = clampInt(spawnIndex, 0, HudOverlay.mapSpawnCount() - 1);
        float goalX = HudOverlay.mapSpawnX(clamped);
        float goalZ = HudOverlay.mapSpawnZ(clamped);
        float goalY = HudOverlay.mapSpawnY(clamped);
        String goalName = HudOverlay.mapSpawnName(clamped);
        synchronized (simulation) {
            Simulation.Car car = simulation.car;
            navigator.planToPoint(car.x, car.z, car.y, goalName, goalX, goalZ, goalY);
            navigator.update(car.x, car.z, car.y, car.yaw);
            if (navigator.hasArrived()) {
                String arrivedDest = navigator.destinationName();
                navigator.clear();
                overlay.showNavigationArrivedFeedback(arrivedDest);
            } else {
                overlay.clearNavigationArrivedFeedback();
            }
        }
        overlay.showGame();
        accumulator = 0f;
        previousFrameNanos = 0L;
        if (audio != null && active) audio.start();
        host.requestOverlayRedraw();
    }
    @Override public void onRouteCleared() {
        synchronized (simulation) {
            navigator.clear();
        }
        overlay.clearNavigationArrivedFeedback();
        host.requestOverlayRedraw();
    }
    @Override public void onMapClosed() {
        boolean returningToDrive = overlay.isMapReturnToDrive();
        if (returningToDrive && RoadNetwork.activeMap() != driveStartedMapId) {
            startDrive(0);
            return;
        }
        overlay.closeMap();
        if (returningToDrive) {
            accumulator = 0f;
            previousFrameNanos = 0L;
            if (audio != null && active) audio.start();
        }
    }
    @Override public void onDamageRequested() {
        synchronized (simulation) {
            damageReport.capture(simulation.car);
            overlay.captureBrakeInspection(simulation.car.brakes);
        }
        overlay.showDamageMenu();
    }
    @Override public void onDamageClosed() { overlay.showPauseMenu(); }
    @Override public void onMultiplayerRequested() { host.onMultiplayerRequested(); }
    @Override public void onReplayRequested() {
        synchronized (simulation) {
            if (!replay.beginPlayback()) return;
            replayRunning = replay.durationSeconds() > 0f;
        }
        replayReturnToPause = overlay.isPaused();
        keyLeft = keyRight = keyAccelerate = keyBrake = keyHandbrake = false;
        overlay.setReplayRunning(replayRunning);
        overlay.showReplay();
        if (audio != null) audio.pause();
        accumulator = 0f;
        previousFrameNanos = 0L;
    }
    @Override public void onReplayExitRequested() {
        synchronized (simulation) { replay.endPlayback(); }
        replayRunning = false;
        overlay.setReplayRunning(false);
        if (replayReturnToPause) overlay.showPauseMenu();
        else overlay.showGame();
        keyLeft = keyRight = keyAccelerate = keyBrake = keyHandbrake = false;
        accumulator = 0f;
        previousFrameNanos = 0L;
        if (audio != null && active && !replayReturnToPause) audio.start();
        replayReturnToPause = false;
    }
    @Override public void onReplayToggleRequested() {
        if (!overlay.isReplaying()) return;
        replayRunning = !replayRunning;
        if (replayRunning && replay.playbackSeconds() >= replay.durationSeconds())
            replay.seek(0f);
        overlay.setReplayRunning(replayRunning);
    }
    @Override public void onReplaySeekRequested(float fraction) {
        if (!overlay.isReplaying()) return;
        synchronized (simulation) {
            replay.seek(clamp(fraction, 0f, 1f) * replay.durationSeconds());
        }
        replayRunning = false;
        overlay.setReplayRunning(false);
    }
    @Override public void onReplayNudgeRequested(float seconds) {
        if (!overlay.isReplaying()) return;
        synchronized (simulation) {
            replay.seek(replay.playbackSeconds() + seconds);
        }
        replayRunning = false;
        overlay.setReplayRunning(false);
    }
    @Override public void onResumeRequested() {
        overlay.showGame();
        previousFrameNanos = 0L;
        if (audio != null) audio.start();
    }
    @Override public void onMainMenuRequested() {
        renderer.exitFreeCamera();
        challenges.abandon();
        handlingSession = null;
        overlay.setHandlingSession(null);
        synchronized (simulation) {
            replay.clear();
            rewindBuffer.clear();
            simulation.reset();
            upgradeCatalog.applyTo(simulation.car.vehicleType, simulation.car);
            vehicleSetup.apply(simulation.car);
            positionAtSpawn(0);
            simulation.settleStaticSuspension();
        }
        renderer.resetVisualPose();
        overlay.showMainMenu();
        if (audio != null) audio.pause();
    }
    @Override public void onExitRequested() { host.onExitRequested(); }

    @Override
    public void onReset() {
        releaseTransientControls();
        synchronized (simulation) {
            replay.clear();
            if (challenges.selected >= 0 || handlingSession != null) {
                rewindBuffer.clear();
                simulation.reset();
                vehicleSetup.apply(simulation.car);
                if (challenges.selected >= 0) {
                    positionAtChallenge(challenges.selected);
                    challenges.start(challenges.selected, simulation.car);
                } else {
                    positionAtHandling(handlingSession.telemetry().mode);
                    handlingSession.reset();
                    recordedAcceleration = recordedBraking = -1f;
                    recordedHandlingFinish = false;
                }
                simulation.settleStaticSuspension();
                rewindBuffer.record(simulation.car, 0f);
            } else {
                simulation.resetCarInPlace();
                vehicleSetup.apply(simulation.car);
                simulation.settleStaticSuspension();
            }
            replanRouteFromCar();
            replay.record(simulation, 0f);
        }
        renderer.exitFreeCamera();
        renderer.resetVisualPose();
        lastSoundImpact = null;
        lastHapticGear = simulation.car.gear;
    }

    private long nextTrafficSeed() {
        long z = System.currentTimeMillis() * 0x9E3779B97F4A7C15L
                ^ System.nanoTime()
                ^ (++trafficSeedSerial * 0xBF58476D1CE4E5B9L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    @Override
    public void onRepair() {
        synchronized (simulation) {
            simulation.repair();
            vehicleSetup.apply(simulation.car);
            challenges.interrupt("Repair ended the scored run");
            replay.clear();
            replay.record(simulation, 0f);
        }
    }

    @Override public void onCamera() {
        renderer.nextCamera();
        keyFreeCamUp = keyFreeCamDown = keyFreeCamFast = keyFreeCamSlow = false;
        if (audio != null) audio.setCockpit(!renderer.isFreeCameraActive() && renderer.cameraMode == 2);
        if (overlay.isPausedView()) host.requestRender();
        host.requestOverlayRedraw();
    }

    public void onToggleFreeCamera() {
        if (renderer.isFreeCameraActive()) {
            renderer.exitFreeCamera();
        } else {
            renderer.enterFreeCamera();
        }
        keyFreeCamUp = keyFreeCamDown = keyFreeCamFast = keyFreeCamSlow = false;
        if (audio != null) audio.setCockpit(!renderer.isFreeCameraActive() && renderer.cameraMode == 2);
        if (overlay.isPausedView()) host.requestRender();
        host.requestOverlayRedraw();
    }

    @Override public void onCameraViewReset() {
        renderer.resetCameraView();
        if (overlay.isPausedView()) host.requestRender();
    }

    @Override public void onMenuClick() {
        if (audio != null) audio.playUiClick();
    }

    @Override public void onMenuClicksChanged(boolean enabled) {
        if (audio != null) audio.setUiClicksEnabled(enabled);
        preferences.putBoolean("menu_clicks", enabled);
        preferences.flush();
    }

    @Override
    public void onQualityChanged(int quality) {
        renderer.quality = quality;
        preferences.putInt("quality", quality);
        preferences.flush();
    }

    @Override
    public void onGraphicsSettingsChanged(GraphicsSettings settings) {
        GraphicsSettings copy = new GraphicsSettings(settings);
        renderer.graphics = copy;
        int preset = copy.matchingPreset();
        if (preset >= 0) {
            renderer.quality = preset;
            preferences.putInt("quality", preset);
        }
        preferences.putInt("gfx_view_distance", copy.viewDistance);
        preferences.putInt("gfx_terrain_detail", copy.terrainDetail);
        preferences.putInt("gfx_world_scenery", copy.worldScenery);
        preferences.putInt("gfx_sky_weather", copy.skyAndWeather);
        preferences.flush();
    }

    @Override
    public void onCameraSettingsChanged(CameraSettings settings) {
        CameraSettings copy = new CameraSettings(settings);
        renderer.setCameraSettings(copy);
        preferences.putFloat("camera_orbit_distance", copy.orbitDistance);
        preferences.putFloat("camera_orbit_pitch_deg", copy.orbitPitchDeg);
        preferences.putFloat("camera_fov_offset", copy.fovOffsetDeg);
        preferences.putFloat("camera_follow_stiffness", copy.followStiffness);
        preferences.putFloat("camera_speed_fov_deg", copy.speedFovDeg);
        preferences.putBoolean("camera_auto_center", copy.autoCenter);
        preferences.flush();
        if (overlay.isPausedView()) host.requestRender();
    }

    @Override
    public void onAutoWipersChanged(boolean enabled) {
        renderer.autoWipersEnabled = enabled;
        preferences.putBoolean("auto_wipers", enabled);
        preferences.flush();
    }

    @Override
    public void onRearViewMirrorChanged(boolean enabled) {
        renderer.rearViewMirrorEnabled = enabled;
        preferences.putBoolean("rear_view_mirror", enabled);
        preferences.flush();
    }

    @Override
    public void onSideMirrorsChanged(boolean enabled) {
        renderer.sideMirrorsEnabled = enabled;
        preferences.putBoolean("side_mirrors", enabled);
        preferences.flush();
    }

    @Override
    public void onPaintChanged(int paint) {
        setActivePresetSlot(-1);
        renderer.paintIndex = paint;
        synchronized (simulation) { replay.clear(); replay.record(simulation, 0f); }
        preferences.putInt("paint", paint);
        preferences.flush();
        host.requestRender();
        host.requestOverlayRedraw();
    }

    @Override
    public void onControlModeChanged(int mode) {
        overlay.setTiltSteer(0f);
        synchronized (simulation) {
            simulation.setRealisticAutoGearbox(mode == HudOverlay.CONTROLS_GAMEPAD
                    || mode == HudOverlay.CONTROLS_KEYBOARD);
        }
        preferences.putInt("control_mode", mode);
        preferences.flush();
        host.onControlModeChanged(mode);
        if (mode == HudOverlay.CONTROLS_TILT) host.onTiltModeSelected();
    }

    @Override
    public void onTransmissionModeChanged(int mode) {
        int normalized = GearboxModel.normalizeMode(mode);
        synchronized (simulation) {
            simulation.setTransmissionMode(normalized);
        }
        preferences.putInt("transmission_mode", normalized);
        preferences.putBoolean("manual_gearbox", normalized == GearboxModel.MODE_MANUAL);
        preferences.flush();
    }

    @Override
    public void onTirePressureChanged(int axle, int coldPressureKpa) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int pressure = vehicleSetup.setPressure(axle, coldPressureKpa);
            vehicleSetup.applyPressure(simulation.car, axle);
            preferences.putInt(axle == 0 ? "front_cold_pressure_kpa"
                    : "rear_cold_pressure_kpa", pressure);
            preferences.flush();
        }
    }

    @Override
    public void onBrakeBiasChanged(int frontPercent) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int bias = vehicleSetup.setBrakeBiasFrontPct(frontPercent);
            vehicleSetup.applyHandling(simulation.car);
            preferences.putInt("brake_bias_front_pct", bias);
            preferences.flush();
        }
    }

    @Override
    public void onBrakeForceChanged(int forcePercent) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int force = vehicleSetup.setBrakeForcePct(forcePercent);
            vehicleSetup.applyHandling(simulation.car);
            preferences.putInt("brake_force_pct", force);
            preferences.flush();
        }
    }

    @Override
    public void onLsdLockChanged(int lockPercent) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int lock = vehicleSetup.setLsdLockPct(lockPercent);
            vehicleSetup.applyHandling(simulation.car);
            preferences.putInt("lsd_lock_pct", lock);
            preferences.flush();
        }
    }

    @Override
    public void onArbBalanceChanged(int balancePercent) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int balance = vehicleSetup.setArbBalancePct(balancePercent);
            vehicleSetup.applyHandling(simulation.car);
            preferences.putInt("arb_balance_pct", balance);
            preferences.flush();
        }
    }

    @Override
    public void onMaxSteerAngleChanged(int angleDeg) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int angle = vehicleSetup.setMaxSteerAngleDeg(angleDeg);
            vehicleSetup.applyHandling(simulation.car);
            preferences.putInt("max_steer_angle_deg", angle);
            preferences.flush();
        }
    }

    @Override
    public void onFrontWheelOffsetChanged(int offsetMm) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int offset = vehicleSetup.setWheelOffsetMm(0, offsetMm);
            vehicleSetup.applyHandling(simulation.car);
            preferences.putInt("front_wheel_offset_mm_" + simulation.car.vehicleType, offset);
            preferences.flush();
        }
    }

    @Override
    public void onRearWheelOffsetChanged(int offsetMm) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int offset = vehicleSetup.setWheelOffsetMm(1, offsetMm);
            vehicleSetup.applyHandling(simulation.car);
            preferences.putInt("rear_wheel_offset_mm_" + simulation.car.vehicleType, offset);
            preferences.flush();
        }
    }

    @Override
    public void onFrontRideHeightChanged(int heightMm) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int prevFront = simulation.car.frontRideHeightMm;
            int prevRear = simulation.car.rearRideHeightMm;
            int height = vehicleSetup.setRideHeightMm(0, heightMm);
            vehicleSetup.applyHandling(simulation.car);
            if (!multiplayerActive) {
                simulation.previewRideHeightDelta(prevFront, prevRear);
            }
            preferences.putInt("front_ride_height_mm_" + simulation.car.vehicleType, height);
            preferences.flush();
        }
    }

    @Override
    public void onRearRideHeightChanged(int heightMm) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            int prevFront = simulation.car.frontRideHeightMm;
            int prevRear = simulation.car.rearRideHeightMm;
            int height = vehicleSetup.setRideHeightMm(1, heightMm);
            vehicleSetup.applyHandling(simulation.car);
            if (!multiplayerActive) {
                simulation.previewRideHeightDelta(prevFront, prevRear);
            }
            preferences.putInt("rear_ride_height_mm_" + simulation.car.vehicleType, height);
            preferences.flush();
        }
    }

    @Override
    public void onResetSetupHandlingRequested() {
        setActivePresetSlot(-1);
        int vehicleType;
        synchronized (simulation) {
            vehicleType = simulation.car.vehicleType;
            int prevFront = simulation.car.frontRideHeightMm;
            int prevRear = simulation.car.rearRideHeightMm;
            vehicleSetup.resetHandlingToStock();
            vehicleSetup.apply(simulation.car);
            if (!multiplayerActive) {
                simulation.previewRideHeightDelta(prevFront, prevRear);
            }
        }
        preferences.putInt("front_cold_pressure_kpa", vehicleSetup.frontColdPressureKpa);
        preferences.putInt("rear_cold_pressure_kpa", vehicleSetup.rearColdPressureKpa);
        preferences.putInt("brake_bias_front_pct", vehicleSetup.brakeBiasFrontPct);
        preferences.putInt("brake_force_pct", vehicleSetup.brakeForcePct);
        preferences.putInt("lsd_lock_pct", vehicleSetup.lsdLockPct);
        preferences.putInt("arb_balance_pct", vehicleSetup.arbBalancePct);
        preferences.putInt("max_steer_angle_deg", vehicleSetup.maxSteerAngleDeg);
        preferences.putInt("front_wheel_offset_mm_" + vehicleType, vehicleSetup.frontWheelOffsetMm);
        preferences.putInt("rear_wheel_offset_mm_" + vehicleType, vehicleSetup.rearWheelOffsetMm);
        preferences.putInt("front_ride_height_mm_" + vehicleType, vehicleSetup.frontRideHeightMm);
        preferences.putInt("rear_ride_height_mm_" + vehicleType, vehicleSetup.rearRideHeightMm);
        preferences.flush();
    }

    @Override
    public void onAbsChanged(boolean enabled) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            vehicleSetup.absEnabled = enabled;
            vehicleSetup.applyAssists(simulation.car);
        }
        preferences.putBoolean("abs_enabled", enabled);
        preferences.flush();
    }

    @Override
    public void onTractionControlChanged(boolean enabled) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            vehicleSetup.tractionControlEnabled = enabled;
            vehicleSetup.applyAssists(simulation.car);
        }
        preferences.putBoolean("traction_control_enabled", enabled);
        preferences.flush();
    }

    @Override
    public void onStabilityControlChanged(boolean enabled) {
        setActivePresetSlot(-1);
        synchronized (simulation) {
            vehicleSetup.stabilityControlEnabled = enabled;
            vehicleSetup.applyAssists(simulation.car);
        }
        preferences.putBoolean("stability_control_enabled", enabled);
        preferences.flush();
    }

    @Override
    public void onShiftRequested(int direction) {
        synchronized (simulation) {
            simulation.requestShift(direction);
        }
    }

    private boolean isIgnitionHeld() {
        return ignitionTouchHeld || ignitionKeyHeld || ignitionGamepadHeld;
    }

    private void beginIgnitionPress(int source) {
        if (!overlay.isDriving()) return;
        boolean wasHeld = isIgnitionHeld();
        if (source == IGNITION_SRC_TOUCH) ignitionTouchHeld = true;
        else if (source == IGNITION_SRC_KEY) ignitionKeyHeld = true;
        else if (source == IGNITION_SRC_GAMEPAD) ignitionGamepadHeld = true;
        if (!wasHeld) {
            ignitionHoldSeconds = 0f;
            ignitionLongPressTriggered = false;
        }
        overlay.setIgnitionButtonState(true,
                clamp(ignitionHoldSeconds / IGNITION_LONG_PRESS_SECONDS, 0f, 1f));
        host.requestOverlayRedraw();
    }

    private void endIgnitionPress(int source) {
        boolean wasSourceHeld = source == IGNITION_SRC_TOUCH ? ignitionTouchHeld
                : source == IGNITION_SRC_KEY ? ignitionKeyHeld
                : source == IGNITION_SRC_GAMEPAD && ignitionGamepadHeld;
        if (!wasSourceHeld) return;
        if (source == IGNITION_SRC_TOUCH) ignitionTouchHeld = false;
        else if (source == IGNITION_SRC_KEY) ignitionKeyHeld = false;
        else if (source == IGNITION_SRC_GAMEPAD) ignitionGamepadHeld = false;
        if (!isIgnitionHeld()) {
            boolean shouldToggle = !ignitionLongPressTriggered && overlay.isDriving();
            ignitionHoldSeconds = 0f;
            ignitionLongPressTriggered = false;
            overlay.setIgnitionButtonState(false, 0f);
            if (shouldToggle) {
                onIgnitionToggle();
            } else {
                host.requestOverlayRedraw();
            }
        }
    }

    private void cancelIgnitionPress() {
        ignitionTouchHeld = false;
        ignitionKeyHeld = false;
        ignitionGamepadHeld = false;
        ignitionHoldSeconds = 0f;
        ignitionLongPressTriggered = false;
        overlay.setIgnitionButtonState(false, 0f);
    }

    private void updateIgnitionHold(float dt) {
        if (!isIgnitionHeld()) return;
        ignitionHoldSeconds += dt;
        if (!ignitionLongPressTriggered
                && ignitionHoldSeconds >= IGNITION_LONG_PRESS_SECONDS) {
            ignitionLongPressTriggered = true;
            onEngineStartRequested();
        }
        overlay.setIgnitionButtonState(true,
                clamp(ignitionHoldSeconds / IGNITION_LONG_PRESS_SECONDS, 0f, 1f));
    }

    private boolean isResetHeld() {
        return resetTouchHeld || resetKeyHeld || resetGamepadHeld;
    }

    private void beginResetPress(int source) {
        if (!overlay.isDriving()) return;
        boolean wasHeld = isResetHeld();
        if (source == RESET_SRC_TOUCH) resetTouchHeld = true;
        else if (source == RESET_SRC_KEY) resetKeyHeld = true;
        else if (source == RESET_SRC_GAMEPAD) resetGamepadHeld = true;
        if (!wasHeld) {
            resetHoldSeconds = 0f;
            rewindingActive = false;
        }
        overlay.setResetButtonState(true,
                clamp(resetHoldSeconds / RESET_LONG_PRESS_SECONDS, 0f, 1f),
                rewindingActive, rewindBuffer.progressFraction(), false);
        host.requestOverlayRedraw();
    }

    private void endResetPress(int source) {
        boolean wasSourceHeld = source == RESET_SRC_TOUCH ? resetTouchHeld
                : source == RESET_SRC_KEY ? resetKeyHeld
                : source == RESET_SRC_GAMEPAD && resetGamepadHeld;
        if (!wasSourceHeld) return;
        if (source == RESET_SRC_TOUCH) resetTouchHeld = false;
        else if (source == RESET_SRC_KEY) resetKeyHeld = false;
        else if (source == RESET_SRC_GAMEPAD) resetGamepadHeld = false;
        if (!isResetHeld()) {
            finishOrCancelResetPress(true);
        }
    }

    private void finishOrCancelResetPress(boolean allowShortReset) {
        boolean wasRewinding = rewindingActive;
        rewindingActive = false;
        renderer.rewindingActive = false;
        resetHoldSeconds = 0f;
        overlay.setResetButtonState(false, 0f, false, 0f, false);
        if (wasRewinding) {
            synchronized (simulation) {
                rewindBuffer.endRewind();
                replay.clear();
                replay.record(simulation, 0f);
            }
            lastSoundImpact = null;
            lastHapticGear = simulation.car.gear;
            accumulator = 0f;
            host.requestOverlayRedraw();
        } else if (allowShortReset && overlay.isDriving()) {
            if (audio != null && overlay.areMenuClicksEnabled()) audio.playUiClick();
            onReset();
        } else {
            host.requestOverlayRedraw();
        }
    }

    private void cancelResetPress() {
        resetTouchHeld = false;
        resetKeyHeld = false;
        resetGamepadHeld = false;
        if (rewindingActive || resetHoldSeconds > 0f) {
            finishOrCancelResetPress(false);
        } else {
            overlay.setResetButtonState(false, 0f, false, 0f, false);
        }
    }

    private void updateResetHold(float dt) {
        if (!isResetHeld()) return;
        resetHoldSeconds += dt;
        if (!rewindingActive && resetHoldSeconds >= RESET_LONG_PRESS_SECONDS) {
            rewindingActive = true;
            synchronized (simulation) {
                simulation.repair();
                vehicleSetup.apply(simulation.car);
                challenges.interrupt("Rewind ended the scored run");
                rewindBuffer.beginRewind();
            }
            if (audio != null && overlay.areMenuClicksEnabled()) audio.playUiClick();
            host.onHapticGearShift(0);
        }
        if (rewindingActive) {
            boolean atStart = true;
            float frac = 0f;
            synchronized (simulation) {
                if (rewindBuffer.stepRewind(dt, rewindSample)) {
                    simulation.applyRewindPose(rewindSample.x, rewindSample.y,
                            rewindSample.z, rewindSample.yaw, rewindSample.steer);
                    atStart = rewindSample.atStart;
                    frac = rewindBuffer.progressFraction();
                } else {
                    Simulation.Car car = simulation.car;
                    simulation.applyRewindPose(car.x, car.y, car.z, car.yaw, 0f);
                }
                Simulation.Car car = simulation.car;
                navigator.update(car.x, car.z, car.y, car.yaw);
                if (audio != null) {
                    audio.setSurface(Simulation.offroadBlend(car.x, car.z));
                    audio.setDynamics(0f, 0f);
                    audio.setVehicle(car.rpm, 0f, 0f, 0f, car.gear, 0f);
                }
            }
            overlay.setResetButtonState(true, 1f, true, frac, atStart);
        } else {
            overlay.setResetButtonState(true,
                    clamp(resetHoldSeconds / RESET_LONG_PRESS_SECONDS, 0f, 1f),
                    false, 0f, false);
        }
    }

    @Override
    public void onResetButtonDown() {
        beginResetPress(RESET_SRC_TOUCH);
    }

    @Override
    public void onResetButtonUp() {
        endResetPress(RESET_SRC_TOUCH);
    }

    @Override
    public void onResetButtonCancel() {
        if (!resetTouchHeld) return;
        resetTouchHeld = false;
        if (!isResetHeld()) {
            finishOrCancelResetPress(false);
        }
    }

    @Override
    public void onIgnitionButtonDown() {
        beginIgnitionPress(IGNITION_SRC_TOUCH);
    }

    @Override
    public void onIgnitionButtonUp() {
        endIgnitionPress(IGNITION_SRC_TOUCH);
    }

    @Override
    public void onIgnitionButtonCancel() {
        if (!ignitionTouchHeld) return;
        ignitionTouchHeld = false;
        if (!isIgnitionHeld()) {
            ignitionHoldSeconds = 0f;
            ignitionLongPressTriggered = false;
            overlay.setIgnitionButtonState(false, 0f);
            host.requestOverlayRedraw();
        }
    }

    @Override
    public void onIgnitionToggle() {
        synchronized (simulation) {
            simulation.toggleIgnition();
        }
        if (audio != null && overlay.areMenuClicksEnabled()) audio.playUiClick();
        host.onHapticGearShift(0);
        host.requestOverlayRedraw();
    }

    public void onEngineStartRequested() {
        boolean started;
        synchronized (simulation) {
            started = simulation.startEngine();
        }
        if (started) {
            if (audio != null && overlay.areMenuClicksEnabled()) audio.playUiClick();
            host.onHapticGearShift(0);
        }
        host.requestOverlayRedraw();
    }

    @Override
    public void onSteeringSensitivityChanged(float sensitivity) {
        preferences.putFloat("steering_sensitivity", sensitivity);
        preferences.flush();
    }

    @Override
    public void onSpeedSensitiveSteeringChanged(float value) {
        float clamped = clamp(value, 0f, 1f);
        synchronized (simulation) {
            simulation.car.speedSensitiveSteering = clamped;
        }
        preferences.putFloat("speed_sensitive_steering", clamped);
        preferences.flush();
    }

    @Override
    public void onParkingBrakeToggle() {
        synchronized (simulation) {
            simulation.toggleParkingBrake();
        }
        if (audio != null && overlay.areMenuClicksEnabled()) audio.playUiClick();
        host.requestOverlayRedraw();
    }

    @Override
    public void onResetBindingsRequested() {
        bindings.resetToDefaults();
        bindings.save(preferences);
        overlay.cancelBindingCapture();
        host.requestOverlayRedraw();
    }

    @Override
    public void onGamepadDeadzoneChanged(float leftDeadzone, float rightDeadzone) {
        gpLeftDeadzone = clamp(leftDeadzone, 0f, HudOverlay.MAX_STICK_DEADZONE);
        gpRightDeadzone = clamp(rightDeadzone, 0f, HudOverlay.MAX_STICK_DEADZONE);
        preferences.putFloat("gp_deadzone_left", gpLeftDeadzone);
        preferences.putFloat("gp_deadzone_right", gpRightDeadzone);
        preferences.flush();
        if (gamepadConnected) {
            setGamepadAnalog(gpRawLeftX, gpThrottle, gpBrake, gpHandbrake, gpRawRightX, gpRawRightY);
        }
    }

    @Override
    public void onGamepadRecenterRequested() {
        gpLeftCenter = clamp(gpRawLeftX, -0.5f, 0.5f);
        gpRightCenterX = clamp(gpRawRightX, -0.5f, 0.5f);
        gpRightCenterY = clamp(gpRawRightY, -0.5f, 0.5f);
        preferences.putFloat("gp_center_lx", gpLeftCenter);
        preferences.putFloat("gp_center_rx", gpRightCenterX);
        preferences.putFloat("gp_center_ry", gpRightCenterY);
        preferences.flush();
        setGamepadAnalog(gpRawLeftX, gpThrottle, gpBrake, gpHandbrake, gpRawRightX, gpRawRightY);
        host.requestOverlayRedraw();
    }

    @Override
    public void onSoundVolumeChanged(float volume) {
        if (audio != null) audio.setVolume(volume);
        preferences.putFloat("sound_volume", volume);
        preferences.flush();
    }

    @Override
    public void onSfxVolumeChanged(float volume) {
        if (audio != null) audio.setSfxVolume(volume);
        preferences.putFloat("sfx_volume", volume);
        preferences.flush();
    }

    @Override
    public void onMenuMusicVolumeChanged(float volume) {
        if (audio != null) audio.setMenuMusicVolume(volume);
        preferences.putFloat("menu_music_volume", volume);
        preferences.flush();
    }

    @Override
    public void onUpgradeChanged(int part, int level) {
        if (part < 0 || part >= VehicleUpgradeCatalog.PART_COUNT) return;
        setActivePresetSlot(-1);
        int vehicle;
        synchronized (simulation) {
            vehicle = simulation.car.vehicleType;
            upgradeCatalog.setStage(vehicle, part, level);
            upgradeCatalog.applyTo(vehicle, simulation.car);
            replay.clear();
            replay.record(simulation, 0f);
        }
        preferences.putInt("upgrade_" + vehicle + "_" + part,
                upgradeCatalog.stage(vehicle, part));
        preferences.flush();
        host.requestRender();
    }

    private void setActivePresetSlot(int slot) {
        activePresetSlot = slot;
        overlay.setActivePresetSlot(slot);
        recordedAcceleration = recordedBraking = -1f;
        recordedHandlingFinish = false;
    }

    @Override
    public void onPresetSave(int slot) {
        if (slot < 0 || slot >= GaragePresetCatalog.SLOTS_PER_VEHICLE) return;
        int vehicle = simulation.car.vehicleType;
        garagePresets.save(vehicle, slot, upgradeCatalog.stagesFor(vehicle),
                vehicleSetup, overlay.getPaintIndex());
        persistPreset(vehicle, slot);
        setActivePresetSlot(slot);
    }

    @Override
    public void onPresetLoad(int slot) {
        if (slot < 0 || slot >= GaragePresetCatalog.SLOTS_PER_VEHICLE) return;
        int vehicle = simulation.car.vehicleType;
        GaragePresetCatalog.Preset preset = garagePresets.get(vehicle, slot);
        if (preset == null) return;
        synchronized (simulation) {
            for (int part = 0; part < preset.upgrades.length; part++) {
                upgradeCatalog.setStage(vehicle, part, preset.upgrades[part]);
                preferences.putInt("upgrade_" + vehicle + "_" + part,
                        upgradeCatalog.stage(vehicle, part));
            }
            upgradeCatalog.applyTo(vehicle, simulation.car);
            vehicleSetup.frontColdPressureKpa = preset.frontPressureKpa;
            vehicleSetup.rearColdPressureKpa = preset.rearPressureKpa;
            vehicleSetup.brakeBiasFrontPct = preset.brakeBiasFrontPct;
            vehicleSetup.brakeForcePct = preset.brakeForcePct;
            vehicleSetup.lsdLockPct = preset.lsdLockPct;
            vehicleSetup.arbBalancePct = preset.arbBalancePct;
            vehicleSetup.maxSteerAngleDeg = preset.maxSteerAngleDeg;
            vehicleSetup.frontWheelOffsetMm = preset.frontWheelOffsetMm;
            vehicleSetup.rearWheelOffsetMm = preset.rearWheelOffsetMm;
            int prevFront = simulation.car.frontRideHeightMm;
            int prevRear = simulation.car.rearRideHeightMm;
            vehicleSetup.frontRideHeightMm = preset.frontRideHeightMm;
            vehicleSetup.rearRideHeightMm = preset.rearRideHeightMm;
            vehicleSetup.absEnabled = preset.abs;
            vehicleSetup.tractionControlEnabled = preset.tractionControl;
            vehicleSetup.stabilityControlEnabled = preset.stabilityControl;
            vehicleSetup.apply(simulation.car);
            if (!multiplayerActive) {
                simulation.previewRideHeightDelta(prevFront, prevRear);
            }
            replay.clear();
            replay.record(simulation, 0f);
        }
        renderer.paintIndex = preset.paint;
        overlay.setPaintIndex(preset.paint);
        overlay.setUpgradeLevels(preset.upgrades);
        overlay.setVehicleSetup(preset.frontPressureKpa, preset.rearPressureKpa,
                preset.brakeBiasFrontPct, preset.brakeForcePct,
                preset.lsdLockPct, preset.arbBalancePct,
                preset.maxSteerAngleDeg, preset.frontWheelOffsetMm, preset.rearWheelOffsetMm,
                preset.frontRideHeightMm, preset.rearRideHeightMm,
                preset.abs, preset.tractionControl, preset.stabilityControl);
        preferences.putInt("paint", preset.paint);
        preferences.putInt("front_cold_pressure_kpa", preset.frontPressureKpa);
        preferences.putInt("rear_cold_pressure_kpa", preset.rearPressureKpa);
        preferences.putInt("brake_bias_front_pct", preset.brakeBiasFrontPct);
        preferences.putInt("brake_force_pct", preset.brakeForcePct);
        preferences.putInt("lsd_lock_pct", preset.lsdLockPct);
        preferences.putInt("arb_balance_pct", preset.arbBalancePct);
        preferences.putInt("max_steer_angle_deg", preset.maxSteerAngleDeg);
        preferences.putInt("front_wheel_offset_mm_" + vehicle, preset.frontWheelOffsetMm);
        preferences.putInt("rear_wheel_offset_mm_" + vehicle, preset.rearWheelOffsetMm);
        preferences.putInt("front_ride_height_mm_" + vehicle, preset.frontRideHeightMm);
        preferences.putInt("rear_ride_height_mm_" + vehicle, preset.rearRideHeightMm);
        preferences.putBoolean("abs_enabled", preset.abs);
        preferences.putBoolean("traction_control_enabled", preset.tractionControl);
        preferences.putBoolean("stability_control_enabled", preset.stabilityControl);
        preferences.flush();
        setActivePresetSlot(slot);
        if (handlingSession != null) onReset();
    }

    @Override
    public void onVehicleChanged(int vehicleType) {
        vehicleType = VehicleCatalog.clampId(vehicleType);
        setActivePresetSlot(-1);
        synchronized (simulation) {
            replay.clear();
            rewindBuffer.clear();
            simulation.selectVehicle(vehicleType);
            upgradeCatalog.applyTo(vehicleType, simulation.car);
            vehicleSetup.setWheelOffsetMm(0, preferences.getInt(
                    "front_wheel_offset_mm_" + vehicleType, VehicleSetup.STOCK_WHEEL_OFFSET_MM));
            vehicleSetup.setWheelOffsetMm(1, preferences.getInt(
                    "rear_wheel_offset_mm_" + vehicleType, VehicleSetup.STOCK_WHEEL_OFFSET_MM));
            vehicleSetup.setRideHeightMm(0, preferences.getInt(
                    "front_ride_height_mm_" + vehicleType, VehicleSetup.STOCK_RIDE_HEIGHT_MM));
            vehicleSetup.setRideHeightMm(1, preferences.getInt(
                    "rear_ride_height_mm_" + vehicleType, VehicleSetup.STOCK_RIDE_HEIGHT_MM));
            vehicleSetup.apply(simulation.car);
            if (challenges.selected >= 0) {
                positionAtChallenge(challenges.selected);
                challenges.start(challenges.selected, simulation.car);
            } else if (handlingSession != null) {
                positionAtHandling(handlingSession.telemetry().mode);
                handlingSession.reset();
            } else {
                positionAtSpawn(activeSpawnIndex);
            }
            simulation.settleStaticSuspension();
            replanRouteFromCar();
            replay.record(simulation, 0f);
            rewindBuffer.record(simulation.car, 0f);
        }
        renderer.exitFreeCamera();
        renderer.resetVisualPose();
        lastSoundImpact = null;
        overlay.setVehicleType(vehicleType);
        overlay.setUpgradeLevels(upgradeCatalog.stagesFor(vehicleType));
        overlay.setVehicleSetup(vehicleSetup.frontColdPressureKpa,
                vehicleSetup.rearColdPressureKpa,
                vehicleSetup.brakeBiasFrontPct,
                vehicleSetup.brakeForcePct,
                vehicleSetup.lsdLockPct,
                vehicleSetup.arbBalancePct,
                vehicleSetup.maxSteerAngleDeg,
                vehicleSetup.frontWheelOffsetMm,
                vehicleSetup.rearWheelOffsetMm,
                vehicleSetup.frontRideHeightMm,
                vehicleSetup.rearRideHeightMm,
                vehicleSetup.absEnabled,
                vehicleSetup.tractionControlEnabled,
                vehicleSetup.stabilityControlEnabled);
        if (audio != null) audio.setVehicleType(vehicleType);
        preferences.putInt("vehicle_type", vehicleType);
        preferences.flush();
        host.requestRender();
    }

    private void replanRouteFromCar() {
        if (!navigator.hasRoute()) return;
        Simulation.Car car = simulation.car;
        navigator.replan(car.x, car.z, car.y, car.yaw);
    }

    /** Enters free drive configured for a multiplayer room (staggered spawn offset by slot). */
    public void enterMultiplayerRoom(int slotIndex, boolean suppressTraffic) {
        enterMultiplayerRoom(slotIndex, suppressTraffic, RoadNetwork.activeMap());
    }

    /** Enters a multiplayer room synced to the host's active map with staggered grid spawn. */
    public void enterMultiplayerRoom(int slotIndex, boolean suppressTraffic, int mapId) {
        multiplayerActive = true;
        boolean isGuest = slotIndex > 0;
        boolean mapChanged = RoadNetwork.activeMap() != mapId;
        selectWorldMap(mapId, false);
        synchronized (simulation) {
            simulation.setMultiplayerTrafficGuest(isGuest);
            simulation.setMultiplayerTrafficSuppressed(suppressTraffic);
        }
        if (!overlay.isDriving() || mapChanged) {
            startDrive(0);
            positionForMultiplayerSlot(slotIndex);
        }
    }

    /** Applies a host-initiated map switch to all connected multiplayer peers. */
    public void applyMultiplayerMap(int mapId, int slotIndex) {
        int clamped = mapId == RoadNetwork.MAP_NURBURGRING_GP
                ? RoadNetwork.MAP_NURBURGRING_GP : RoadNetwork.MAP_IMPACT_VALLEY;
        boolean mapChanged = RoadNetwork.activeMap() != clamped;
        selectWorldMap(clamped, false);
        if (mapChanged || overlay.isDriving() || overlay.isPaused()) {
            synchronized (simulation) {
                simulation.clearRemotePlayers();
            }
            startDrive(0);
            positionForMultiplayerSlot(slotIndex);
        }
    }

    private void positionForMultiplayerSlot(int slotIndex) {
        if (slotIndex <= 0 && !RoadNetwork.isCircuitMap()) return;
        synchronized (simulation) {
            if (RoadNetwork.isCircuitMap()) {
                float[] gridPose = new float[3];
                NurburgringGpTrack.gridSlotPose(slotIndex, gridPose);
                positionAtWorld(gridPose[0], gridPose[1], gridPose[2]);
            } else {
                int lane = slotIndex % 2 == 1 ? 1 : -1;
                int row = (slotIndex + 1) / 2;
                float x = lane * 3.6f;
                float z = 15f + row * 7.5f;
                positionAtWorld(x, z, 0f);
            }
        }
        renderer.exitFreeCamera();
        renderer.resetVisualPose();
    }

    /** Leaves a multiplayer room, clearing remote cars and restoring local AI traffic. */
    public void leaveMultiplayerRoom() {
        multiplayerActive = false;
        synchronized (simulation) {
            simulation.clearRemotePlayers();
            simulation.setMultiplayerTrafficGuest(false);
            simulation.setMultiplayerTrafficSuppressed(false);
        }
    }

    public boolean isMultiplayerActive() {
        return multiplayerActive;
    }

    public void setMultiplayerTrafficSuppressed(boolean suppressed) {
        synchronized (simulation) {
            if (!suppressed && !simulation.multiplayerTrafficGuest
                    && simulation.trafficDensity <= Simulation.TRAFFIC_DENSITY_OFF) {
                simulation.trafficDensity = Simulation.TRAFFIC_DENSITY_NORMAL;
                if (RoadNetwork.isCircuitMap()) circuitTrafficDensity = Simulation.TRAFFIC_DENSITY_NORMAL;
                else impactValleyTrafficDensity = Simulation.TRAFFIC_DENSITY_NORMAL;
            }
            simulation.setMultiplayerTrafficSuppressed(suppressed);
        }
        host.requestOverlayRedraw();
    }

    public void applyRemoteTrafficSnapshot(int count, float[] data) {
        synchronized (simulation) {
            simulation.applyRemoteTrafficSnapshot(count, data);
        }
    }

    public boolean isHornActive() {
        return overlay.isDriving() && (keyHorn || gpHorn || touchHorn);
    }

    private void updateLookBackState() {
        renderer.setLookBackActive(overlay.isDriving() && (keyLookBack || gpLookBack));
    }

    public float currentThrottle() {
        return controls.throttle;
    }

    private void updateHornAudioState() {
        boolean activeNow = isHornActive();
        overlay.setHornActive(activeNow);
        if (audio != null) audio.setHorn(activeNow);
    }

    @Override
    public void onHornButtonChanged(boolean active) {
        touchHorn = active;
        updateHornAudioState();
    }

    public void applyRemotePlayerState(int slot, String peerId, String name,
                                       float x, float y, float z,
                                       float vx, float vy, float vz,
                                       float yaw, float pitch, float roll,
                                       float steer, float speedKmh,
                                       int vehicleType, int paintIndex,
                                       int detachedMask, float damage,
                                       boolean brakeLight, boolean headlights) {
        if (slot < 0 || slot >= simulation.remotePlayers.length) return;
        synchronized (simulation) {
            simulation.remotePlayers[slot].applyNetworkState(
                    peerId, name, x, y, z, vx, vy, vz,
                    yaw, pitch, roll, steer, speedKmh,
                    vehicleType, paintIndex, detachedMask, damage,
                    brakeLight, headlights);
        }
    }

    public void applyRemotePlayerState(int slot, String peerId, String name,
                                       float x, float y, float z,
                                       float vx, float vy, float vz,
                                       float yaw, float pitch, float roll,
                                       float steer, float speedKmh,
                                       int vehicleType, int paintIndex,
                                       int detachedMask, float damage,
                                       boolean brakeLight, boolean headlights,
                                       boolean hornActive, boolean engineRunning,
                                       float rpm, float throttle,
                                       float turboSpool, float tireSlip,
                                       float engineTemp, int packedRegionDamage,
                                       int turboLevel, int impactSeq) {
        applyRemotePlayerState(slot, peerId, name, x, y, z, vx, vy, vz,
                yaw, pitch, roll, steer, speedKmh, vehicleType, paintIndex,
                detachedMask, damage, brakeLight, headlights, hornActive,
                engineRunning, rpm, throttle, turboSpool, tireSlip,
                engineTemp, packedRegionDamage, turboLevel, impactSeq, 0, 0);
    }

    public void applyRemotePlayerState(int slot, String peerId, String name,
                                       float x, float y, float z,
                                       float vx, float vy, float vz,
                                       float yaw, float pitch, float roll,
                                       float steer, float speedKmh,
                                       int vehicleType, int paintIndex,
                                       int detachedMask, float damage,
                                       boolean brakeLight, boolean headlights,
                                       boolean hornActive, boolean engineRunning,
                                       float rpm, float throttle,
                                       float turboSpool, float tireSlip,
                                       float engineTemp, int packedRegionDamage,
                                       int turboLevel, int impactSeq,
                                       int frontWheelOffsetMm, int rearWheelOffsetMm) {
        applyRemotePlayerState(slot, peerId, name, x, y, z, vx, vy, vz,
                yaw, pitch, roll, steer, speedKmh, vehicleType, paintIndex,
                detachedMask, damage, brakeLight, headlights, hornActive,
                engineRunning, rpm, throttle, turboSpool, tireSlip,
                engineTemp, packedRegionDamage, turboLevel, impactSeq,
                frontWheelOffsetMm, rearWheelOffsetMm, 0, 0);
    }

    public void applyRemotePlayerState(int slot, String peerId, String name,
                                       float x, float y, float z,
                                       float vx, float vy, float vz,
                                       float yaw, float pitch, float roll,
                                       float steer, float speedKmh,
                                       int vehicleType, int paintIndex,
                                       int detachedMask, float damage,
                                       boolean brakeLight, boolean headlights,
                                       boolean hornActive, boolean engineRunning,
                                       float rpm, float throttle,
                                       float turboSpool, float tireSlip,
                                       float engineTemp, int packedRegionDamage,
                                       int packedVisualUpgrades, int impactSeq,
                                       int frontWheelOffsetMm, int rearWheelOffsetMm,
                                       int frontRideHeightMm, int rearRideHeightMm) {
        applyRemotePlayerState(slot, peerId, name, x, y, z, vx, vy, vz,
                yaw, pitch, roll, steer, speedKmh, vehicleType, paintIndex,
                detachedMask, damage, brakeLight, headlights, hornActive,
                engineRunning, rpm, throttle, turboSpool, tireSlip,
                engineTemp, packedRegionDamage, packedVisualUpgrades, impactSeq,
                frontWheelOffsetMm, rearWheelOffsetMm,
                frontRideHeightMm, rearRideHeightMm, 0f);
    }

    public void applyRemotePlayerState(int slot, String peerId, String name,
                                       float x, float y, float z,
                                       float vx, float vy, float vz,
                                       float yaw, float pitch, float roll,
                                       float steer, float speedKmh,
                                       int vehicleType, int paintIndex,
                                       int detachedMask, float damage,
                                       boolean brakeLight, boolean headlights,
                                       boolean hornActive, boolean engineRunning,
                                       float rpm, float throttle,
                                       float turboSpool, float tireSlip,
                                       float engineTemp, int packedRegionDamage,
                                       int packedVisualUpgrades, int impactSeq,
                                       int frontWheelOffsetMm, int rearWheelOffsetMm,
                                       int frontRideHeightMm, int rearRideHeightMm,
                                       float yawRate) {
        if (slot < 0 || slot >= simulation.remotePlayers.length) return;
        synchronized (simulation) {
            simulation.remotePlayers[slot].applyNetworkState(
                    peerId, name, x, y, z, vx, vy, vz,
                    yaw, pitch, roll, steer, speedKmh,
                    vehicleType, paintIndex, detachedMask, damage,
                    brakeLight, headlights, hornActive, engineRunning,
                    rpm, throttle, turboSpool, tireSlip,
                    engineTemp, packedRegionDamage, packedVisualUpgrades, impactSeq,
                    frontWheelOffsetMm, rearWheelOffsetMm,
                    frontRideHeightMm, rearRideHeightMm, yawRate);
        }
    }

    public void setRemotePlayerChatBubble(int slot, String text) {
        if (slot < 0 || slot >= simulation.remotePlayers.length) return;
        synchronized (simulation) {
            RemotePlayer p = simulation.remotePlayers[slot];
            if (p.active) p.setChatBubble(text);
        }
    }

    public void removeRemotePlayer(int slot) {
        if (slot < 0 || slot >= simulation.remotePlayers.length) return;
        synchronized (simulation) {
            simulation.remotePlayers[slot].reset();
        }
    }

    public void applyRemoteBump(float dvx, float dvz, float impactStrength) {
        synchronized (simulation) {
            simulation.applyRemoteBump(dvx, dvz, impactStrength);
        }
        if (impactStrength > 1.8f) {
            float norm = clamp(impactStrength / 14f, 0.2f, 1f);
            if (audio != null) audio.impact(norm, AudioOutput.IMPACT_METAL, 0f);
            host.onHapticImpact(norm);
        }
    }

    public void syncWeatherElapsed(double hostElapsedSeconds) {
        synchronized (simulation) {
            simulation.weather.syncElapsed(hostElapsedSeconds);
        }
    }

    /** Teleports the local car neatly 8.5 metres behind the selected remote peer. */
    public void teleportToRemotePlayer(int slot) {
        if (slot < 0 || slot >= simulation.remotePlayers.length) return;
        synchronized (simulation) {
            RemotePlayer target = simulation.remotePlayers[slot];
            if (!target.active) return;
            float backX = target.x - (float) Math.sin(target.yaw) * 8.5f;
            float backZ = target.z + (float) Math.cos(target.yaw) * 8.5f;
            simulation.stopCarMotion();
            positionAtWorld(backX, backZ, target.yaw);
        }
        renderer.exitFreeCamera();
        renderer.resetVisualPose();
        if (!overlay.isDriving()) {
            overlay.showGame();
            if (audio != null) audio.start();
        }
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static int clampInt(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
