package com.impactvalley.mobile;


/** Scalable landscape HUD, menus, and independent multi-touch driving controls. */
public final class HudOverlay {
    public interface Actions {
        void onPlay();
        void onPlayAt(int spawnIndex);
        void onHandlingSelected(int mode);
        void onChallengeSelected(int challengeIndex);
        void onPresetSave(int slot);
        void onPresetLoad(int slot);
        void onPauseRequested();
        void onMenuRequested();
        void onResumeRequested();
        void onMapRequested();
        void onNavigateToSpawn(int spawnIndex);
        void onRouteCleared();
        void onMapClosed();
        void onDamageRequested();
        void onDamageClosed();
        void onReplayRequested();
        void onReplayExitRequested();
        void onReplayToggleRequested();
        void onReplaySeekRequested(float fraction);
        void onReplayNudgeRequested(float seconds);
        void onMainMenuRequested();
        void onExitRequested();
        void onReset();
        void onResetButtonDown();
        void onResetButtonUp();
        void onResetButtonCancel();
        void onRepair();
        void onCamera();
        void onCameraViewReset();
        void onMenuClick();
        void onMenuClicksChanged(boolean enabled);
        void onQualityChanged(int quality);
        default void onGraphicsSettingsChanged(GraphicsSettings settings) { }
        void onRearViewMirrorChanged(boolean enabled);
        default void onSideMirrorsChanged(boolean enabled) { }
        void onAutoWipersChanged(boolean enabled);
        void onPaintChanged(int paint);
        void onControlModeChanged(int mode);
        void onTransmissionModeChanged(int mode);
        void onTirePressureChanged(int axle, int coldPressureKpa);
        void onBrakeBiasChanged(int frontPercent);
        default void onBrakeForceChanged(int forcePercent) { }
        void onLsdLockChanged(int lockPercent);
        void onArbBalanceChanged(int balancePercent);
        void onMaxSteerAngleChanged(int angleDeg);
        default void onFrontWheelOffsetChanged(int offsetMm) { }
        default void onRearWheelOffsetChanged(int offsetMm) { }
        default void onFrontRideHeightChanged(int heightMm) { }
        default void onRearRideHeightChanged(int heightMm) { }
        void onResetSetupHandlingRequested();
        void onAbsChanged(boolean enabled);
        void onTractionControlChanged(boolean enabled);
        void onStabilityControlChanged(boolean enabled);
        void onShiftRequested(int direction);
        void onIgnitionToggle();
        void onIgnitionButtonDown();
        void onIgnitionButtonUp();
        void onIgnitionButtonCancel();
        void onSteeringSensitivityChanged(float sensitivity);
        void onSpeedSensitiveSteeringChanged(float value);
        void onParkingBrakeToggle();
        default void onHornButtonChanged(boolean active) { }
        void onResetBindingsRequested();
        void onGamepadDeadzoneChanged(float leftDeadzone, float rightDeadzone);
        void onGamepadRecenterRequested();
        void onSoundVolumeChanged(float volume);
        void onSfxVolumeChanged(float volume);
        default void onMenuMusicVolumeChanged(float volume) { }
        void onUpgradeChanged(int part, int level);
        void onVehicleChanged(int vehicleType);
        default void onMultiplayerRequested() { }
        default void onMapSelected(int mapId) { }
        default void onTrafficDensityChanged(int density) { }
        default void onTrafficModeChanged(int mode) { }
        default void onTrafficRespawnRequested() { }
        default void onHudEditRequested() { }
        default void onHudLayoutSaved(boolean telemetry, boolean electronics,
                                      boolean performance, boolean weather,
                                      boolean minimap, boolean mirror,
                                      boolean speedometer, boolean controls,
                                      boolean pedals, boolean handbrake, boolean shifter,
                                      float minimapWidth, float minimapHeight,
                                      float[] offsetX, float[] offsetY) { }
        default void onHudLayoutCancelled() { }
        default void onCameraSettingsChanged(CameraSettings settings) { }
    }

    public static final int CONTROLS_BUTTONS = 0;
    public static final int CONTROLS_WHEEL = 1;
    public static final int CONTROLS_TILT = 2;
    public static final int CONTROLS_SLIDER = 3;
    public static final int CONTROLS_GAMEPAD = 4;
    public static final int CONTROLS_KEYBOARD = 5;

    private static final int WHITE = UiCanvas.rgb(236, 247, 249);
    private static final int MUTED = UiCanvas.rgb(144, 171, 181);
    private static final int CYAN = UiCanvas.rgb(45, 216, 222);
    private static final int ORANGE = UiCanvas.rgb(255, 172, 68);
    private static final int GREEN = UiCanvas.rgb(88, 214, 141);
    private static final int RED = UiCanvas.rgb(248, 103, 91);
    private static final int PANEL = UiCanvas.argb(222, 12, 28, 36);
    private static final int PANEL_SOFT = UiCanvas.argb(178, 15, 34, 42);
    private static final int MAX_UPGRADE_LEVEL = 5;
    private static final int UPGRADES_PER_PAGE = 6;
    /** Part IDs stay stable so existing saved garage levels keep their meaning. */
    private static final int[] UPGRADE_DISPLAY_ORDER = {
            0, 5, 1, 2, 3, 4,
            6, 7, 8, 9, 10, 11
    };
    private static final String[] UPGRADE_NAMES = {
            "ENGINE", "TIRE COMPOUND", "SUSPENSION", "BRAKES", "CHASSIS", "TURBO",
            "ECU", "TRANSMISSION", "DIFFERENTIAL", "AERO", "COOLING", "STEERING"
    };
    private static final String[] UPGRADE_DESCRIPTIONS = {
            "+10% base engine torque per stage",
            "BeamNG-style tire compound: dry/wet/gravel grip, stiffness & wear",
            "+6% spring and damper strength per stage",
            "+12% hydraulic brake torque per stage; less fade",
            "Reinforced body resists permanent crash damage",
            "+8% torque per stage at full boost",
            "Broader torque band and a higher redline",
            "Faster shifts with less drivetrain loss",
            "Puts more drive torque onto gripping wheels",
            "Adds downforce as speed rises",
            "Better heat control protects sustained power",
            "Faster response and more steering angle"
    };
    private static final String[] VEHICLE_NAMES = {
            "VALLEY 100", "RIDGELINE 4X4", "VORTEX M4",
            "STERN 300", "KORAL 45", "APEX GT"
    };
    private static final String[] VEHICLE_ROLES = {
            "EURO SEDAN", "OFF-ROAD 4X4", "SPORT COUPE",
            "CLASSIC RWD", "HOT HATCH", "SUPERCAR"
    };
    private static final String[] COMPASS_POINTS = {
            "N", "NE", "E", "SE", "S", "SW", "W", "NW"
    };
    private static final String[] VEHICLE_FULL_NAMES = {
            "VALLEY 100 SEDAN", "RIDGELINE 4X4 SUV", "VORTEX M4 COUPE",
            "STERN 300 CLASSIC", "KORAL 45 HOT HATCH", "APEX GT SUPERCAR"
    };
    private static final String[] VEHICLE_DESCRIPTIONS = {
            "Balanced Euro sport sedan with crisp turn-in",
            "Heavy torque-rich 4x4 built for impacts and trails",
            "Wide-track twin-turbo coupe built for speed & drift",
            "Plush 80s Euro cruiser with soft travel & long hood",
            "Featherweight short-wheelbase hatch with snappy turn-in",
            "Ultra-low aerodynamic GT with 8400 RPM redline"
    };
    /** Comparative showroom bars; in-game physics uses each vehicle's full tuning sheet. */
    private static final float[][] VEHICLE_STATS = {
            { 0.62f, 0.68f, 0.64f },
            { 0.48f, 0.52f, 0.88f },
            { 0.86f, 0.82f, 0.54f },
            { 0.56f, 0.60f, 0.72f },
            { 0.58f, 0.76f, 0.44f },
            { 0.96f, 0.94f, 0.46f }
    };

    private static final class MapSpawn {
        final String name, description;
        final float x, z, yaw;

        MapSpawn(String name, String description, float x, float z, float yaw) {
            this.name = name;
            this.description = description;
            this.x = x;
            this.z = z;
            this.yaw = yaw;
        }
    }

    private static final MapSpawn[] MAP_SPAWNS = {
            new MapSpawn("CRASH FACILITY", "Test walls, ramps and the main junction",
                    0f, 15f, 0f),
            new MapSpawn("NORTHBOUND HIGHWAY", "Four-lane open straight heading north",
                    -3.3f, 320f, (float) Math.PI),
            new MapSpawn("SOUTHBOUND HIGHWAY", "Speed run toward the county crossing",
                    3.3f, -355f, 0f),
            new MapSpawn("REST AREA", "Parked beside the fuel stop and services",
                    RoadNetwork.parkingStallX(3), RoadNetwork.parkingStallZ(3),
                    RoadNetwork.parkingStallYaw(3)),
            new MapSpawn("SCENIC ROAD", "Western hillside bend and gravel trail",
                    RoadNetwork.routePointX(7, 10), RoadNetwork.routePointZ(7, 10),
                    routeYaw(7, 10)),
            new MapSpawn("BRIDGE DECK", "Raised road over the four-lane highway",
                    RoadNetwork.routePointX(5, 5), RoadNetwork.routePointZ(5, 5),
                    routeYaw(5, 5)),
            new MapSpawn("NORTH FRONTAGE", "Long asphalt loop back to the highway",
                    145f, 1100f, (float) Math.PI),
            new MapSpawn("DOWNTOWN CITY", "Dense city blocks, avenues, crosswalks & skyline",
                    CityDistrict.SPAWN_X, CityDistrict.SPAWN_Z, CityDistrict.SPAWN_YAW)
    };

    private static final MapSpawn[] NGP_SPAWNS = makeNgpSpawns();

    private static MapSpawn[] makeNgpSpawns() {
        MapSpawn[] list = new MapSpawn[NurburgringGpTrack.SPAWN_COUNT];
        for (int i = 0; i < list.length; i++) {
            NurburgringGpTrack.SpawnPoint sp = NurburgringGpTrack.spawn(i);
            list[i] = new MapSpawn(sp.name, sp.description, sp.x, sp.z, sp.yaw);
        }
        return list;
    }

    private static MapSpawn[] activeSpawns() {
        return RoadNetwork.isCircuitMap() ? NGP_SPAWNS : MAP_SPAWNS;
    }

    static int mapSpawnCount() { return activeSpawns().length; }
    static String mapSpawnName(int index) {
        MapSpawn[] list = activeSpawns();
        return list[Math.max(0, Math.min(list.length - 1, index))].name;
    }
    static float mapSpawnX(int index) {
        MapSpawn[] list = activeSpawns();
        return list[Math.max(0, Math.min(list.length - 1, index))].x;
    }
    static float mapSpawnZ(int index) {
        MapSpawn[] list = activeSpawns();
        return list[Math.max(0, Math.min(list.length - 1, index))].z;
    }
    static float mapSpawnY(int index) {
        float x = mapSpawnX(index);
        float z = mapSpawnZ(index);
        float deck = RoadNetwork.bridgeDeckHeight(x, z);
        return Float.isNaN(deck) ? RoadNetwork.terrainHeight(x, z) : deck;
    }
    static float mapSpawnYaw(int index) {
        MapSpawn[] list = activeSpawns();
        return list[Math.max(0, Math.min(list.length - 1, index))].yaw;
    }

    private static float routeYaw(int route, int point) {
        int next = Math.min(point + 1, RoadNetwork.routePointCount(route) - 1);
        float dx = RoadNetwork.routePointX(route, next) - RoadNetwork.routePointX(route, point);
        float dz = RoadNetwork.routePointZ(route, next) - RoadNetwork.routePointZ(route, point);
        return (float) Math.atan2(dx, -dz);
    }

    private static final int ROLE_LEFT = 1;
    private static final int ROLE_RIGHT = 2;
    private static final int ROLE_WHEEL = 3;
    private static final int ROLE_GAS = 4;
    private static final int ROLE_BRAKE = 5;
    private static final int ROLE_HANDBRAKE = 6;
    private static final int ROLE_ORBIT = 7;
    private static final int ROLE_SENSITIVITY = 8;
    private static final int ROLE_VOLUME = 9;
    private static final int ROLE_REPLAY_SCRUB = 10;
    private static final int ROLE_PEDAL_FLOAT = 11;
    private static final int ROLE_STEERING_SLIDER = 12;
    private static final int ROLE_LEFT_DEADZONE = 13;
    private static final int ROLE_RIGHT_DEADZONE = 14;
    private static final int ROLE_SFX_VOLUME = 15;
    private static final int ROLE_IGNITION = 16;
    private static final int ROLE_SPEED_STEERING = 17;
    private static final int ROLE_RESET = 18;
    public static final int HUD_TELEMETRY = 0;
    public static final int HUD_ELECTRONICS = 1;
    public static final int HUD_PERFORMANCE = 2;
    public static final int HUD_WEATHER = 3;
    public static final int HUD_MINIMAP = 4;
    public static final int HUD_MIRROR = 5;
    public static final int HUD_SPEEDOMETER = 6;
    public static final int HUD_CONTROLS = 7;
    public static final int HUD_PEDALS = 8;
    public static final int HUD_HANDBRAKE = 9;
    public static final int HUD_SHIFTER = 10;
    public static final int HUD_ELEMENT_COUNT = 11;
    private static final float HUD_SNAP_THRESHOLD = 14f;
    private static final float HUD_SNAP_GAP = 12f;

    private static final int ROLE_HORN = 19;
    private static final int ROLE_MENU_MUSIC_VOLUME = 20;
    private static final int ROLE_MINIMAP_RESIZE = 21;
    private static final int ROLE_HUD_DRAG = 22;
    private static final int ROLE_CAM_DISTANCE = 23;
    private static final int ROLE_CAM_PITCH = 24;
    private static final int ROLE_CAM_FOV = 25;
    private static final int ROLE_CAM_STIFFNESS = 26;
    private static final int ROLE_CAM_SPEED_FOV = 27;
    public static final float MAX_STICK_DEADZONE = 0.60f;

    private enum Screen { MAIN, GARAGE, MAP, HANDLING,
        CHALLENGES, SETTINGS, TRAFFIC,
        GAME, PAUSED_GAME, PAUSE, HUD_EDIT, REPLAY, DAMAGE }

    private final Simulation simulation;
    private final GameRenderer renderer;
    private final Actions actions;
    private DriveSession driveSession;
    private HandlingTestArea.Session handlingSession;
    private GaragePresetCatalog garagePresets;
    private VehicleUpgradeCatalog upgradeCatalog;
    private CrashChallenges challenges;
    private RouteNavigator navigator;
    private DamageReport damageReport;
    private ReplayBuffer replayBuffer;
    private ReplayBuffer.Frame replayUiFrame;
    private boolean replayRunning;
    private final Runnable invalidateCallback;
    private final PointerMap pointers = new PointerMap();
    private static final int face = UiCanvas.FONT_REGULAR;
    private static final int faceBold = UiCanvas.FONT_BOLD;
    private static final int faceNarrow = UiCanvas.FONT_NARROW;
    private String platformBadge = "ANDROID  \u2022  FREE DRIVE";
    private String revisionBadge = "";
    private String exitButtonTitle = "EXIT";
    private String exitButtonSubtitle = "CLOSE GAME";
    private int viewWidth;
    private int viewHeight;

    private Screen screen = Screen.MAIN;
    private Screen garageReturnScreen = Screen.MAIN;
    private static final int GARAGE_TAB_VEHICLE = 0;
    private static final int GARAGE_TAB_PARTS = 1;
    private static final int GARAGE_TAB_SETUP = 2;
    private static final int GARAGE_TAB_PRESETS = 3;
    private static final int GARAGE_TAB_COUNT = 4;
    private static final float DOCK_PANEL_L = 28f;
    private static final float DOCK_PANEL_R = 948f;
    private static final float DOCK_CONTENT_L = 56f;
    private static final float DOCK_CONTENT_R = 920f;
    private int garageTab = GARAGE_TAB_VEHICLE;
    private Screen settingsReturnScreen = Screen.MAIN;
    private Screen mapReturnScreen = Screen.MAIN;
    private Screen challengesReturnScreen = Screen.MAIN;
    private static final int SETTINGS_TAB_GRAPHICS = 0;
    private static final int SETTINGS_TAB_CAMERA = 1;
    private static final int SETTINGS_TAB_CONTROLS = 2;
    private static final int SETTINGS_TAB_KEYBINDS = 3;
    private static final int SETTINGS_TAB_AUDIO = 4;
    private static final int SETTINGS_TAB_COUNT = 5;
    private static final float SETTINGS_CTRL_X = 1140f;
    private static final float GFX_ROW_TOP = 392f;
    private static final float GFX_ROW_STEP = 64f;
    private static final float SETTINGS_SLIDER_RIGHT = 2110f;
    private static final float SETTINGS_SLIDER_WIDTH = SETTINGS_SLIDER_RIGHT - SETTINGS_CTRL_X;

    private int settingsCategory = SETTINGS_TAB_GRAPHICS;
    private ControlBindings controlBindings;
    private int capturingAction = -1;
    private boolean capturingGamepad;
    private int vehicleType;
    private int selectedMapSpawn;
    private int selectedChallenge;
    private int upgradePage;
    private int quality = 2;
    private final GraphicsSettings graphicsSettings = new GraphicsSettings();
    private final CameraSettings cameraSettings = new CameraSettings();
    private boolean rearViewMirrorEnabled = true;
    private boolean sideMirrorsEnabled = true;
    private boolean autoWipersEnabled = true;
    private boolean menuClicksEnabled = true;
    private boolean hudShowTelemetry = true;
    private boolean hudShowElectronics = true;
    private boolean hudShowPerformance = true;
    private boolean hudShowWeather = true;
    private boolean hudShowMinimap = true;
    private boolean hudShowSpeedometer = true;
    private boolean hudShowControls = true;
    private boolean hudShowPedals = true;
    private boolean hudShowHandbrake = true;
    private boolean hudShowShifter = true;
    private float hudMinimapWidthScale = MINIMAP_SIZE_DEFAULT;
    private float hudMinimapHeightScale = MINIMAP_SIZE_DEFAULT;
    private boolean draftHudShowTelemetry = true;
    private boolean draftHudShowElectronics = true;
    private boolean draftHudShowPerformance = true;
    private boolean draftHudShowWeather = true;
    private boolean draftHudShowMinimap = true;
    private boolean draftHudShowMirror = true;
    private boolean draftHudShowSpeedometer = true;
    private boolean draftHudShowControls = true;
    private boolean draftHudShowPedals = true;
    private boolean draftHudShowHandbrake = true;
    private boolean draftHudShowShifter = true;
    private float draftHudMinimapWidthScale = MINIMAP_SIZE_DEFAULT;
    private float draftHudMinimapHeightScale = MINIMAP_SIZE_DEFAULT;
    private final float[] hudOffsetX = new float[HUD_ELEMENT_COUNT];
    private final float[] hudOffsetY = new float[HUD_ELEMENT_COUNT];
    private final float[] draftHudOffsetX = new float[HUD_ELEMENT_COUNT];
    private final float[] draftHudOffsetY = new float[HUD_ELEMENT_COUNT];
    private int dragHudElement = -1;
    private float dragHudStartX;
    private float dragHudStartY;
    private float dragHudOriginOx;
    private float dragHudOriginOy;
    private float snapGuideX = Float.NaN;
    private float snapGuideY = Float.NaN;
    private final float[] tmpHudRect = new float[4];
    private final float[] tmpOtherRect = new float[4];
    private int paintIndex;
    private int selectedHandlingMode;
    private int activePresetSlot = -1;
    private int setupTab;
    private int controlMode = CONTROLS_BUTTONS;
    private int transmissionMode = GearboxModel.MODE_AUTO_DRIVE;
    private boolean manualGearbox;
    private int frontColdPressureKpa = VehicleSetup.STOCK_PRESSURE_KPA;
    private int rearColdPressureKpa = VehicleSetup.STOCK_PRESSURE_KPA;
    private int brakeBiasFrontPct = VehicleSetup.STOCK_BRAKE_BIAS_PCT;
    private int brakeForcePct = VehicleSetup.STOCK_BRAKE_FORCE_PCT;
    private int lsdLockPct = VehicleSetup.STOCK_LSD_LOCK_PCT;
    private int arbBalancePct = VehicleSetup.STOCK_ARB_BALANCE_PCT;
    private int maxSteerAngleDeg = VehicleSetup.STOCK_STEER_ANGLE_DEG;
    private int frontWheelOffsetMm = VehicleSetup.STOCK_WHEEL_OFFSET_MM;
    private int rearWheelOffsetMm = VehicleSetup.STOCK_WHEEL_OFFSET_MM;
    private int frontRideHeightMm = VehicleSetup.STOCK_RIDE_HEIGHT_MM;
    private int rearRideHeightMm = VehicleSetup.STOCK_RIDE_HEIGHT_MM;
    private boolean absEnabled = true;
    private boolean tractionControlEnabled = true;
    private boolean stabilityControlEnabled = true;
    private final float[] brakeRotorC = new float[4];
    private float brakeFluidC;
    private float brakePedalFactor = 1f;
    private float sensitivity = 0.68f;
    private float speedSensitiveSteering = 0.50f;
    private float leftStickDeadzone = 0.18f;
    private float rightStickDeadzone = 0.25f;
    private float volume = 0.8f;
    private float sfxVolume = 0.6f;
    private float menuMusicVolume = 0.75f;
    private final int[] upgradeLevels = new int[12];
    private final float[] trafficMapCoordinates;
    private final float[] remoteMapCoordinates = new float[RemotePlayer.MAX_REMOTE_PLAYERS * 3];
    private final String[] remoteNames = new String[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final boolean[] remoteActive = new boolean[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final boolean[] remoteHorn = new boolean[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final String[] remoteChatText = new String[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final float[] remoteChatSeconds = new float[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final float[] remoteInterpPose = new float[3];
    private final float[] projectedTag = new float[2];
    private static final int LIME = UiCanvas.rgb(82, 242, 155);
    private float tiltSteer;
    private float wheelSteer;
    private float sliderSteer;
    private boolean gamepadConnected;
    private String gamepadName = "";
    private float gamepadSteerPreview;
    private float gamepadThrottlePreview;
    private float gamepadBrakePreview;
    private float gamepadHandbrakePreview;
    private float gamepadRawLeftX;
    private float gamepadRawRightX;
    private float gamepadRawRightY;
    private float gamepadOrbitPreviewX;
    private float gamepadOrbitPreviewY;
    private boolean leftPressed;
    private boolean rightPressed;
    private boolean gasPressed;
    private boolean brakePressed;
    private boolean handbrakePressed;
    private boolean hornActive;
    private boolean ignitionButtonPressed;
    private float ignitionHoldProgress;
    private boolean resetButtonPressed;
    private float resetHoldProgress;
    private boolean rewindingActive;
    private float rewindTrailFraction;
    private boolean rewindAtStart;
    private float lastOrbitX;
    private float lastOrbitY;
    private float fovToastDegrees;
    private float fovToastSeconds;
    private boolean fovToastDefault;
    private float navArrivedToastSeconds;
    private String navArrivedDestination = "";
    private boolean multiplayerAvailable;
    private boolean multiplayerConnected;
    private String multiplayerStatusText = "";
    private float mainMenuAnimTime;
    private float minimapScale = MINIMAP_BASE_SCALE;
    private long lastMinimapFrameNanos;
    private final MenuTarget[] menuTargets = new MenuTarget[48];
    private int menuTargetCount;
    private int menuFocusId = -1;
    private boolean menuFocusVisible;
    private float unitsPerPixel = 1f;
    private float canvasWidth = 2400f;
    private float canvasHeight = 1080f;
    private int safeLeftPixels;
    private int safeTopPixels;
    private int safeRightPixels;
    private int safeBottomPixels;

    public HudOverlay(Simulation simulation, GameRenderer renderer, Actions actions,
                      Runnable invalidateCallback) {
        this.simulation = simulation;
        this.renderer = renderer;
        this.actions = actions;
        this.invalidateCallback = invalidateCallback;
        this.trafficMapCoordinates = new float[simulation.trafficCars.length * 2];
        for (int i = 0; i < menuTargets.length; i++) menuTargets[i] = new MenuTarget();
    }

    public void setPlatformBadge(String badge) {
        if (badge != null) {
            this.platformBadge = badge;
            invalidate();
        }
    }

    public void setRevisionBadge(String revision) {
        this.revisionBadge = revision == null ? "" : revision.trim();
        invalidate();
    }

    public void setExitButton(String title, String subtitle) {
        if (title != null) this.exitButtonTitle = title;
        if (subtitle != null) this.exitButtonSubtitle = subtitle;
        invalidate();
    }

    private void invalidate() {
        if (invalidateCallback != null) invalidateCallback.run();
    }

    public void setSettings(int quality, int paintIndex, int controlMode,
                            float sensitivity, float volume, boolean manualGearbox,
                            boolean autoWipersEnabled, boolean menuClicksEnabled) {
        this.quality = Math.max(0, Math.min(2, quality));
        this.graphicsSettings.applyPreset(this.quality);
        this.paintIndex = Math.max(0, Math.min(4, paintIndex));
        this.controlMode = Math.max(0, Math.min(CONTROLS_KEYBOARD, controlMode));
        this.sensitivity = clamp(sensitivity, 0f, 1f);
        this.volume = clamp(volume, 0f, 1f);
        this.manualGearbox = manualGearbox;
        this.transmissionMode = manualGearbox
                ? GearboxModel.MODE_MANUAL : GearboxModel.MODE_AUTO_DRIVE;
        this.autoWipersEnabled = autoWipersEnabled;
        this.menuClicksEnabled = menuClicksEnabled;
        invalidate();
    }

    public void setTransmissionMode(int mode) {
        this.transmissionMode = GearboxModel.normalizeMode(mode);
        this.manualGearbox = this.transmissionMode == GearboxModel.MODE_MANUAL;
        invalidate();
    }

    private void selectTransmissionMode(int nextMode) {
        int normalized = GearboxModel.normalizeMode(nextMode);
        menuClick();
        if (normalized != transmissionMode) {
            transmissionMode = normalized;
            manualGearbox = normalized == GearboxModel.MODE_MANUAL;
            actions.onTransmissionModeChanged(normalized);
        }
        invalidate();
    }

    public int getQuality() { return quality; }
    public GraphicsSettings getGraphicsSettings() { return new GraphicsSettings(graphicsSettings); }
    public void setGraphicsSettings(GraphicsSettings settings) {
        if (settings != null) {
            this.graphicsSettings.copyFrom(settings);
            int preset = this.graphicsSettings.matchingPreset();
            if (preset >= 0) this.quality = preset;
            invalidate();
        }
    }
    public boolean isRearViewMirrorEnabled() { return rearViewMirrorEnabled; }
    public void setRearViewMirrorEnabled(boolean enabled) {
        this.rearViewMirrorEnabled = enabled;
        invalidate();
    }
    public boolean areSideMirrorsEnabled() { return sideMirrorsEnabled; }
    public void setSideMirrorsEnabled(boolean enabled) {
        this.sideMirrorsEnabled = enabled;
        invalidate();
    }
    public boolean areAutoWipersEnabled() { return autoWipersEnabled; }
    public boolean areMenuClicksEnabled() { return menuClicksEnabled; }
    public int getPaintIndex() { return paintIndex; }
    public void setPaintIndex(int paint) {
        paintIndex = Math.max(0, Math.min(4, paint));
        invalidate();
    }
    public int getControlMode() { return controlMode; }
    public float getSteeringSensitivity() { return sensitivity; }
    public float getSpeedSensitiveSteering() { return speedSensitiveSteering; }
    public void setSpeedSensitiveSteering(float value) {
        this.speedSensitiveSteering = clamp(value, 0f, 1f);
        invalidate();
    }
    public float getLeftStickDeadzone() { return leftStickDeadzone; }
    public float getRightStickDeadzone() { return rightStickDeadzone; }

    public void setGamepadDeadzones(float left, float right) {
        this.leftStickDeadzone = clamp(left, 0f, MAX_STICK_DEADZONE);
        this.rightStickDeadzone = clamp(right, 0f, MAX_STICK_DEADZONE);
        invalidate();
    }
    public boolean isDriving() { return screen == Screen.GAME; }
    public boolean isReplaying() { return screen == Screen.REPLAY; }
    public boolean isPaused() { return screen == Screen.PAUSED_GAME || screen == Screen.PAUSE; }
    public boolean isPausedView() { return screen == Screen.PAUSED_GAME; }
    public boolean isInGameMenu() { return screen == Screen.PAUSE; }
    public boolean isHudEditing() { return screen == Screen.HUD_EDIT; }
    public boolean isOnDamageMenu() { return screen == Screen.DAMAGE; }
    public boolean isOnMainMenu() { return screen == Screen.MAIN; }
    public boolean isOnUpgradeMenu() { return screen == Screen.GARAGE && garageTab == GARAGE_TAB_PARTS; }
    public boolean isOnGarage() { return screen == Screen.GARAGE; }
    public boolean isOnSetup() { return screen == Screen.GARAGE && garageTab == GARAGE_TAB_SETUP; }
    public boolean isOnPresets() { return screen == Screen.GARAGE && garageTab == GARAGE_TAB_PRESETS; }
    public boolean isOnHandlingMenu() { return screen == Screen.HANDLING; }
    public boolean isOnSettings() { return screen == Screen.SETTINGS; }
    public boolean isOnMap() { return screen == Screen.MAP; }
    public boolean isOnTrafficMenu() { return screen == Screen.TRAFFIC; }
    public boolean isOnChallenges() { return screen == Screen.CHALLENGES; }
    public float getSoundVolume() { return volume; }
    public float getSfxVolume() { return sfxVolume; }
    public void setSfxVolume(float value) {
        this.sfxVolume = clamp(value, 0f, 1f);
        invalidate();
    }
    public float getMenuMusicVolume() { return menuMusicVolume; }
    public void setMenuMusicVolume(float value) {
        this.menuMusicVolume = clamp(value, 0f, 1f);
        invalidate();
    }

    /** Keep every visible control and its touch target outside camera cutouts. */
    public void setSafeInsets(int left, int top, int right, int bottom) {
        left = Math.max(0, left);
        top = Math.max(0, top);
        right = Math.max(0, right);
        bottom = Math.max(0, bottom);
        if (safeLeftPixels == left && safeTopPixels == top
                && safeRightPixels == right && safeBottomPixels == bottom) return;
        safeLeftPixels = left;
        safeTopPixels = top;
        safeRightPixels = right;
        safeBottomPixels = bottom;
        renderer.setSafeInsets(left, top, right, bottom);
        pointers.clear();
        wheelSteer = 0f;
        sliderSteer = 0f;
        dragHudElement = -1;
        snapGuideX = Float.NaN;
        snapGuideY = Float.NaN;
        updatePressedStates();
        invalidate();
    }

    public void setDriveSession(DriveSession session) {
        driveSession = session;
        invalidate();
    }

    public void setHandlingSession(HandlingTestArea.Session session) {
        handlingSession = session;
        invalidate();
    }

    public void setGaragePresets(GaragePresetCatalog presets) {
        garagePresets = presets;
        invalidate();
    }

    public void setUpgradeCatalog(VehicleUpgradeCatalog catalog) {
        upgradeCatalog = catalog;
        invalidate();
    }

    public void setActivePresetSlot(int slot) {
        activePresetSlot = slot;
        invalidate();
    }

    public void setChallenges(CrashChallenges value) {
        challenges = value;
        invalidate();
    }

    public void setRouteNavigator(RouteNavigator value) {
        navigator = value;
        invalidate();
    }

    public void setDamageReport(DamageReport value) {
        damageReport = value;
        invalidate();
    }

    public void setControlBindings(ControlBindings value) {
        controlBindings = value;
        invalidate();
    }

    public boolean isCapturingKeybind() {
        return screen == Screen.SETTINGS && settingsCategory == SETTINGS_TAB_KEYBINDS
                && capturingAction >= 0 && !capturingGamepad;
    }

    public boolean isCapturingGamepadBind() {
        return screen == Screen.SETTINGS && settingsCategory == SETTINGS_TAB_KEYBINDS
                && capturingAction >= 0 && capturingGamepad;
    }

    public int capturingAction() {
        return capturingAction;
    }

    public void cancelBindingCapture() {
        if (capturingAction >= 0) {
            capturingAction = -1;
            capturingGamepad = false;
            invalidate();
        }
    }

    public void setReplayBuffer(ReplayBuffer value) {
        replayBuffer = value;
        replayUiFrame = value == null ? null : value.newFrame();
        invalidate();
    }

    public void setReplayRunning(boolean value) {
        if (replayRunning == value) return;
        replayRunning = value;
        invalidate();
    }

    public void setTiltSteer(float value) {
        tiltSteer = clamp(value, -1f, 1f);
    }

    public void setIgnitionButtonState(boolean pressed, float holdProgress) {
        float clamped = clamp(holdProgress, 0f, 1f);
        if (ignitionButtonPressed == pressed
                && Math.abs(ignitionHoldProgress - clamped) < 0.005f) return;
        ignitionButtonPressed = pressed;
        ignitionHoldProgress = clamped;
        invalidate();
    }

    public void setResetButtonState(boolean pressed, float holdProgress,
                                    boolean rewinding, float trailFraction,
                                    boolean atStart) {
        float clampedHold = clamp(holdProgress, 0f, 1f);
        float clampedTrail = clamp(trailFraction, 0f, 1f);
        if (resetButtonPressed == pressed
                && rewindingActive == rewinding
                && rewindAtStart == atStart
                && Math.abs(resetHoldProgress - clampedHold) < 0.005f
                && Math.abs(rewindTrailFraction - clampedTrail) < 0.005f) return;
        resetButtonPressed = pressed;
        resetHoldProgress = clampedHold;
        rewindingActive = rewinding;
        rewindTrailFraction = clampedTrail;
        rewindAtStart = atStart;
        invalidate();
    }

    public void setHornActive(boolean active) {
        if (this.hornActive == active) return;
        this.hornActive = active;
        invalidate();
    }

    public void setGamepadStatus(boolean connected, String name) {
        String clean = name == null ? "" : name.trim();
        if (this.gamepadConnected == connected && this.gamepadName.equals(clean)) return;
        this.gamepadConnected = connected;
        this.gamepadName = clean;
        if (connected) {
            menuFocusVisible = true;
            if (menuFocusId < 0) menuFocusId = defaultMenuFocusId(screen);
        } else {
            menuFocusVisible = false;
            gamepadSteerPreview = 0f;
            gamepadThrottlePreview = 0f;
            gamepadBrakePreview = 0f;
            gamepadHandbrakePreview = 0f;
            gamepadRawLeftX = 0f;
            gamepadRawRightX = 0f;
            gamepadRawRightY = 0f;
            gamepadOrbitPreviewX = 0f;
            gamepadOrbitPreviewY = 0f;
        }
        invalidate();
    }

    public void setGamepadInputPreview(float steer, float throttle, float brake, float handbrake) {
        gamepadSteerPreview = clamp(steer, -1f, 1f);
        gamepadThrottlePreview = clamp(throttle, 0f, 1f);
        gamepadBrakePreview = clamp(brake, 0f, 1f);
        gamepadHandbrakePreview = clamp(handbrake, 0f, 1f);
    }

    public void setGamepadStickTelemetry(float rawLeftX, float rawRightX, float rawRightY,
                                         float filteredOrbitX, float filteredOrbitY) {
        gamepadRawLeftX = clamp(rawLeftX, -1f, 1f);
        gamepadRawRightX = clamp(rawRightX, -1f, 1f);
        gamepadRawRightY = clamp(rawRightY, -1f, 1f);
        gamepadOrbitPreviewX = clamp(filteredOrbitX, -1f, 1f);
        gamepadOrbitPreviewY = clamp(filteredOrbitY, -1f, 1f);
    }

    public CameraSettings getCameraSettings() {
        return new CameraSettings(cameraSettings);
    }

    public void setCameraSettings(CameraSettings settings) {
        cameraSettings.copyFrom(settings);
    }

    public void showFovFeedback(float fovDegrees, boolean isDefault) {
        fovToastDegrees = fovDegrees;
        fovToastDefault = isDefault;
        fovToastSeconds = 1.65f;
        invalidate();
    }

    public void showNavigationArrivedFeedback(String destinationName) {
        navArrivedDestination = destinationName == null ? "DESTINATION" : destinationName;
        navArrivedToastSeconds = 2.6f;
        invalidate();
    }

    public void clearNavigationArrivedFeedback() {
        if (navArrivedToastSeconds > 0f || !navArrivedDestination.isEmpty()) {
            navArrivedToastSeconds = 0f;
            navArrivedDestination = "";
            invalidate();
        }
    }

    public void setMultiplayerAvailable(boolean available) {
        if (this.multiplayerAvailable != available) {
            this.multiplayerAvailable = available;
            invalidate();
        }
    }

    public void setMultiplayerStatus(boolean connected, String statusText) {
        String clean = statusText == null ? "" : statusText;
        if (this.multiplayerConnected != connected || !this.multiplayerStatusText.equals(clean)) {
            this.multiplayerConnected = connected;
            this.multiplayerStatusText = clean;
            invalidate();
        }
    }

    public boolean isMainMenu() {
        return screen == Screen.MAIN;
    }

    public void advanceMainMenuAnimation(float dt) {
        if (dt <= 0f) return;
        mainMenuAnimTime = (mainMenuAnimTime + dt) % 3600f;
    }

    public boolean tickTransientFeedback(float dt) {
        if (dt <= 0f) return false;
        boolean changed = false;
        if (fovToastSeconds > 0f) {
            fovToastSeconds = Math.max(0f, fovToastSeconds - dt);
            changed = true;
        }
        if (navArrivedToastSeconds > 0f) {
            navArrivedToastSeconds = Math.max(0f, navArrivedToastSeconds - dt);
            if (navArrivedToastSeconds <= 0f) navArrivedDestination = "";
            changed = true;
        }
        return changed;
    }

    public void showGame() { changeScreen(Screen.GAME); }
    public void showPausedView() { changeScreen(Screen.PAUSED_GAME); }
    public void showReplay() { changeScreen(Screen.REPLAY); }
    public void showDamageMenu() { changeScreen(Screen.DAMAGE); }
    public void showPauseMenu() { changeScreen(Screen.PAUSE); }
    public void showHudEditor() {
        draftHudShowTelemetry = hudShowTelemetry;
        draftHudShowElectronics = hudShowElectronics;
        draftHudShowPerformance = hudShowPerformance;
        draftHudShowWeather = hudShowWeather;
        draftHudShowMinimap = hudShowMinimap;
        draftHudShowMirror = rearViewMirrorEnabled;
        draftHudShowSpeedometer = hudShowSpeedometer;
        draftHudShowControls = hudShowControls;
        draftHudShowPedals = hudShowPedals;
        draftHudShowHandbrake = hudShowHandbrake;
        draftHudShowShifter = hudShowShifter;
        draftHudMinimapWidthScale = hudMinimapWidthScale;
        draftHudMinimapHeightScale = hudMinimapHeightScale;
        System.arraycopy(hudOffsetX, 0, draftHudOffsetX, 0, HUD_ELEMENT_COUNT);
        System.arraycopy(hudOffsetY, 0, draftHudOffsetY, 0, HUD_ELEMENT_COUNT);
        dragHudElement = -1;
        snapGuideX = Float.NaN;
        snapGuideY = Float.NaN;
        changeScreen(Screen.HUD_EDIT);
    }
    public void setHudPanelVisibility(boolean telemetry, boolean electronics,
                                      boolean performance, boolean weather,
                                      boolean minimap, boolean speedometer,
                                      boolean controls, boolean pedals,
                                      boolean handbrake, boolean shifter,
                                      float minimapWidth, float minimapHeight) {
        this.hudShowTelemetry = telemetry;
        this.hudShowElectronics = electronics;
        this.hudShowPerformance = performance;
        this.hudShowWeather = weather;
        this.hudShowMinimap = minimap;
        this.hudShowSpeedometer = speedometer;
        this.hudShowControls = controls;
        this.hudShowPedals = pedals;
        this.hudShowHandbrake = handbrake;
        this.hudShowShifter = shifter;
        this.hudMinimapWidthScale = clamp(minimapWidth, MINIMAP_WIDTH_MIN, MINIMAP_WIDTH_MAX);
        this.hudMinimapHeightScale = clamp(minimapHeight, MINIMAP_HEIGHT_MIN, MINIMAP_HEIGHT_MAX);
        invalidate();
    }
    public void setHudElementOffsets(float[] offsetX, float[] offsetY) {
        if (offsetX != null && offsetY != null) {
            int n = Math.min(HUD_ELEMENT_COUNT, Math.min(offsetX.length, offsetY.length));
            for (int i = 0; i < n; i++) {
                hudOffsetX[i] = Float.isFinite(offsetX[i]) ? offsetX[i] : 0f;
                hudOffsetY[i] = Float.isFinite(offsetY[i]) ? offsetY[i] : 0f;
            }
        }
        syncVirtualMirrorOffset();
        invalidate();
    }
    private float activeHudOffsetX(int element) {
        return screen == Screen.HUD_EDIT ? draftHudOffsetX[element] : hudOffsetX[element];
    }
    private float activeHudOffsetY(int element) {
        return screen == Screen.HUD_EDIT ? draftHudOffsetY[element] : hudOffsetY[element];
    }
    private void syncVirtualMirrorOffset() {
        renderer.virtualMirrorOffsetX = activeHudOffsetX(HUD_MIRROR);
        renderer.virtualMirrorOffsetY = activeHudOffsetY(HUD_MIRROR);
    }
    private void commitHudEditor() {
        hudShowTelemetry = draftHudShowTelemetry;
        hudShowElectronics = draftHudShowElectronics;
        hudShowPerformance = draftHudShowPerformance;
        hudShowWeather = draftHudShowWeather;
        hudShowMinimap = draftHudShowMinimap;
        rearViewMirrorEnabled = draftHudShowMirror;
        hudShowSpeedometer = draftHudShowSpeedometer;
        hudShowControls = draftHudShowControls;
        hudShowPedals = draftHudShowPedals;
        hudShowHandbrake = draftHudShowHandbrake;
        hudShowShifter = draftHudShowShifter;
        hudMinimapWidthScale = clamp(draftHudMinimapWidthScale, MINIMAP_WIDTH_MIN, MINIMAP_WIDTH_MAX);
        hudMinimapHeightScale = clamp(draftHudMinimapHeightScale, MINIMAP_HEIGHT_MIN, MINIMAP_HEIGHT_MAX);
        System.arraycopy(draftHudOffsetX, 0, hudOffsetX, 0, HUD_ELEMENT_COUNT);
        System.arraycopy(draftHudOffsetY, 0, hudOffsetY, 0, HUD_ELEMENT_COUNT);
        dragHudElement = -1;
        snapGuideX = Float.NaN;
        snapGuideY = Float.NaN;
        syncVirtualMirrorOffset();
        actions.onHudLayoutSaved(hudShowTelemetry, hudShowElectronics,
                hudShowPerformance, hudShowWeather,
                hudShowMinimap, rearViewMirrorEnabled,
                hudShowSpeedometer, hudShowControls,
                hudShowPedals, hudShowHandbrake, hudShowShifter,
                hudMinimapWidthScale, hudMinimapHeightScale,
                hudOffsetX, hudOffsetY);
    }
    private void cancelHudEditor() {
        dragHudElement = -1;
        snapGuideX = Float.NaN;
        snapGuideY = Float.NaN;
        actions.onHudLayoutCancelled();
    }
    public void showMainMenu() { changeScreen(Screen.MAIN); }
    public void showGarage() {
        if (screen == Screen.PAUSE) garageReturnScreen = Screen.PAUSE;
        else if (screen == Screen.MAIN) garageReturnScreen = Screen.MAIN;
        garageTab = GARAGE_TAB_VEHICLE;
        changeScreen(Screen.GARAGE);
    }
    public void closeGarage() { changeScreen(garageReturnScreen); }
    public void showSetup() {
        if (screen == Screen.PAUSE) garageReturnScreen = Screen.PAUSE;
        else if (screen == Screen.MAIN) garageReturnScreen = Screen.MAIN;
        garageTab = GARAGE_TAB_SETUP;
        changeScreen(Screen.GARAGE);
    }
    public void closeSetup() { closeGarage(); }
    public void showSettings() {
        if (screen == Screen.PAUSE) settingsReturnScreen = Screen.PAUSE;
        else if (screen == Screen.MAIN) settingsReturnScreen = Screen.MAIN;
        changeScreen(Screen.SETTINGS);
    }
    public void closeSettings() { changeScreen(settingsReturnScreen); }
    public void showMap() {
        if (screen == Screen.PAUSE) mapReturnScreen = Screen.PAUSE;
        else if (screen == Screen.GAME) mapReturnScreen = Screen.GAME;
        else if (screen == Screen.MAIN) mapReturnScreen = Screen.MAIN;
        changeScreen(Screen.MAP);
    }
    public void showMapFromDrive() {
        mapReturnScreen = Screen.GAME;
        changeScreen(Screen.MAP);
    }
    public boolean isMapReturnToDrive() { return mapReturnScreen == Screen.GAME; }
    public void closeMap() { changeScreen(mapReturnScreen); }
    public void showTrafficMenu() { changeScreen(Screen.TRAFFIC); }
    public void closeTrafficMenu() { changeScreen(Screen.PAUSE); }
    public void resetSelectedMapSpawn() { selectedMapSpawn = 0; invalidate(); }

    public void showChallenges() {
        if (screen == Screen.PAUSE) challengesReturnScreen = Screen.PAUSE;
        else if (screen == Screen.MAIN) challengesReturnScreen = Screen.MAIN;
        changeScreen(Screen.CHALLENGES);
    }
    public void closeChallenges() { changeScreen(challengesReturnScreen); }

    public void setVehicleType(int type) {
        vehicleType = VehicleCatalog.clampId(type);
        invalidate();
    }

    public void setVehicleSetup(int frontColdPressureKpa, int rearColdPressureKpa,
                                int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
                                int maxSteerAngleDeg,
                                boolean absEnabled, boolean tractionControlEnabled,
                                boolean stabilityControlEnabled) {
        setVehicleSetup(frontColdPressureKpa, rearColdPressureKpa,
                brakeBiasFrontPct, lsdLockPct, arbBalancePct, maxSteerAngleDeg,
                VehicleSetup.STOCK_WHEEL_OFFSET_MM, VehicleSetup.STOCK_WHEEL_OFFSET_MM,
                absEnabled, tractionControlEnabled, stabilityControlEnabled);
    }

    public void setVehicleSetup(int frontColdPressureKpa, int rearColdPressureKpa,
                                int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
                                int maxSteerAngleDeg, int frontWheelOffsetMm,
                                int rearWheelOffsetMm,
                                boolean absEnabled, boolean tractionControlEnabled,
                                boolean stabilityControlEnabled) {
        setVehicleSetup(frontColdPressureKpa, rearColdPressureKpa,
                brakeBiasFrontPct, lsdLockPct, arbBalancePct, maxSteerAngleDeg,
                frontWheelOffsetMm, rearWheelOffsetMm,
                VehicleSetup.STOCK_RIDE_HEIGHT_MM, VehicleSetup.STOCK_RIDE_HEIGHT_MM,
                absEnabled, tractionControlEnabled, stabilityControlEnabled);
    }

    public void setVehicleSetup(int frontColdPressureKpa, int rearColdPressureKpa,
                                int brakeBiasFrontPct, int lsdLockPct, int arbBalancePct,
                                int maxSteerAngleDeg, int frontWheelOffsetMm,
                                int rearWheelOffsetMm, int frontRideHeightMm,
                                int rearRideHeightMm,
                                boolean absEnabled, boolean tractionControlEnabled,
                                boolean stabilityControlEnabled) {
        setVehicleSetup(frontColdPressureKpa, rearColdPressureKpa,
                brakeBiasFrontPct, VehicleSetup.STOCK_BRAKE_FORCE_PCT,
                lsdLockPct, arbBalancePct, maxSteerAngleDeg,
                frontWheelOffsetMm, rearWheelOffsetMm,
                frontRideHeightMm, rearRideHeightMm,
                absEnabled, tractionControlEnabled, stabilityControlEnabled);
    }

    public void setVehicleSetup(int frontColdPressureKpa, int rearColdPressureKpa,
                                int brakeBiasFrontPct, int brakeForcePct,
                                int lsdLockPct, int arbBalancePct,
                                int maxSteerAngleDeg, int frontWheelOffsetMm,
                                int rearWheelOffsetMm, int frontRideHeightMm,
                                int rearRideHeightMm,
                                boolean absEnabled, boolean tractionControlEnabled,
                                boolean stabilityControlEnabled) {
        this.frontColdPressureKpa = VehicleSetup.normalizePressure(frontColdPressureKpa);
        this.rearColdPressureKpa = VehicleSetup.normalizePressure(rearColdPressureKpa);
        this.brakeBiasFrontPct = VehicleSetup.normalizeBrakeBias(brakeBiasFrontPct);
        this.brakeForcePct = VehicleSetup.normalizeBrakeForce(brakeForcePct);
        this.lsdLockPct = VehicleSetup.normalizeLsdLock(lsdLockPct);
        this.arbBalancePct = VehicleSetup.normalizeArbBalance(arbBalancePct);
        this.maxSteerAngleDeg = VehicleSetup.normalizeSteerAngle(maxSteerAngleDeg);
        this.frontWheelOffsetMm = VehicleSetup.normalizeWheelOffsetMm(frontWheelOffsetMm);
        this.rearWheelOffsetMm = VehicleSetup.normalizeWheelOffsetMm(rearWheelOffsetMm);
        this.frontRideHeightMm = VehicleSetup.normalizeRideHeightMm(frontRideHeightMm);
        this.rearRideHeightMm = VehicleSetup.normalizeRideHeightMm(rearRideHeightMm);
        this.absEnabled = absEnabled;
        this.tractionControlEnabled = tractionControlEnabled;
        this.stabilityControlEnabled = stabilityControlEnabled;
        invalidate();
    }

    private void changeTireCompound(int stepDirection) {
        int next = TireModel.normalizeCompound(upgradeLevels[1] + stepDirection);
        if (next == upgradeLevels[1]) return;
        menuClick();
        upgradeLevels[1] = next;
        actions.onUpgradeChanged(1, next);
        invalidate();
    }

    private void changePressure(int axle, int stepDirection) {
        int oldPressure = axle == 0 ? frontColdPressureKpa : rearColdPressureKpa;
        int nextPressure = VehicleSetup.normalizePressure(oldPressure
                + stepDirection * VehicleSetup.PRESSURE_STEP_KPA);
        if (nextPressure == oldPressure) return;
        menuClick();
        if (axle == 0) frontColdPressureKpa = nextPressure;
        else rearColdPressureKpa = nextPressure;
        actions.onTirePressureChanged(axle, nextPressure);
        invalidate();
    }

    private void changeBrakeBias(int stepDirection) {
        int next = VehicleSetup.normalizeBrakeBias(brakeBiasFrontPct
                + stepDirection * VehicleSetup.BRAKE_BIAS_STEP_PCT);
        if (next == brakeBiasFrontPct) return;
        menuClick();
        brakeBiasFrontPct = next;
        actions.onBrakeBiasChanged(next);
        invalidate();
    }

    private void changeBrakeForce(int stepDirection) {
        int next = VehicleSetup.normalizeBrakeForce(brakeForcePct
                + stepDirection * VehicleSetup.BRAKE_FORCE_STEP_PCT);
        if (next == brakeForcePct) return;
        menuClick();
        brakeForcePct = next;
        actions.onBrakeForceChanged(next);
        invalidate();
    }

    private void changeLsdLock(int stepDirection) {
        int next = VehicleSetup.normalizeLsdLock(lsdLockPct
                + stepDirection * VehicleSetup.LSD_LOCK_STEP_PCT);
        if (next == lsdLockPct) return;
        menuClick();
        lsdLockPct = next;
        actions.onLsdLockChanged(next);
        invalidate();
    }

    private void changeArbBalance(int stepDirection) {
        int next = VehicleSetup.normalizeArbBalance(arbBalancePct
                + stepDirection * VehicleSetup.ARB_BALANCE_STEP_PCT);
        if (next == arbBalancePct) return;
        menuClick();
        arbBalancePct = next;
        actions.onArbBalanceChanged(next);
        invalidate();
    }

    private void changeMaxSteerAngle(int stepDirection) {
        int next = VehicleSetup.normalizeSteerAngle(maxSteerAngleDeg
                + stepDirection * VehicleSetup.STEER_ANGLE_STEP_DEG);
        if (next == maxSteerAngleDeg) return;
        menuClick();
        maxSteerAngleDeg = next;
        actions.onMaxSteerAngleChanged(next);
        invalidate();
    }

    private void changeWheelOffset(int axle, int stepDirection) {
        int oldOffset = axle == 0 ? frontWheelOffsetMm : rearWheelOffsetMm;
        int next = VehicleSetup.normalizeWheelOffsetMm(oldOffset
                + stepDirection * VehicleSetup.WHEEL_OFFSET_STEP_MM);
        if (next == oldOffset) return;
        menuClick();
        if (axle == 0) {
            frontWheelOffsetMm = next;
            actions.onFrontWheelOffsetChanged(next);
        } else {
            rearWheelOffsetMm = next;
            actions.onRearWheelOffsetChanged(next);
        }
        invalidate();
    }

    private static String formatSignedMm(int mm) {
        if (mm == 0) return "0 MM";
        return (mm > 0 ? "+" : "") + mm + " MM";
    }

    private void changeRideHeight(int axle, int stepDirection) {
        int oldHeight = axle == 0 ? frontRideHeightMm : rearRideHeightMm;
        int next = VehicleSetup.normalizeRideHeightMm(oldHeight
                + stepDirection * VehicleSetup.RIDE_HEIGHT_STEP_MM);
        if (next == oldHeight) return;
        menuClick();
        if (axle == 0) {
            frontRideHeightMm = next;
            actions.onFrontRideHeightChanged(next);
        } else {
            rearRideHeightMm = next;
            actions.onRearRideHeightChanged(next);
        }
        invalidate();
    }

    private void resetSetupHandling() {
        menuClick();
        frontColdPressureKpa = VehicleSetup.STOCK_PRESSURE_KPA;
        rearColdPressureKpa = VehicleSetup.STOCK_PRESSURE_KPA;
        brakeBiasFrontPct = VehicleSetup.STOCK_BRAKE_BIAS_PCT;
        brakeForcePct = VehicleSetup.STOCK_BRAKE_FORCE_PCT;
        lsdLockPct = VehicleSetup.STOCK_LSD_LOCK_PCT;
        arbBalancePct = VehicleSetup.STOCK_ARB_BALANCE_PCT;
        maxSteerAngleDeg = VehicleSetup.STOCK_STEER_ANGLE_DEG;
        frontWheelOffsetMm = VehicleSetup.STOCK_WHEEL_OFFSET_MM;
        rearWheelOffsetMm = VehicleSetup.STOCK_WHEEL_OFFSET_MM;
        frontRideHeightMm = VehicleSetup.STOCK_RIDE_HEIGHT_MM;
        rearRideHeightMm = VehicleSetup.STOCK_RIDE_HEIGHT_MM;
        actions.onResetSetupHandlingRequested();
        invalidate();
    }

    private boolean hasAnyUpgradeInstalled() {
        for (int level : upgradeLevels) {
            if (level > 0) return true;
        }
        return false;
    }

    private void resetUpgradePartsToStock() {
        if (!hasAnyUpgradeInstalled()) return;
        menuClick();
        for (int part = 0; part < upgradeLevels.length; part++) {
            if (upgradeLevels[part] != 0) {
                upgradeLevels[part] = 0;
                actions.onUpgradeChanged(part, 0);
            }
        }
        invalidate();
    }

    public void captureBrakeInspection(BrakeModel.State brakes) {
        System.arraycopy(brakes.rotorC, 0, brakeRotorC, 0, brakeRotorC.length);
        brakeFluidC = brakes.fluidC;
        brakePedalFactor = brakes.pedalFactor;
        invalidate();
    }

    public void setUpgradeLevels(int[] levels) {
        for (int i = 0; i < upgradeLevels.length && i < levels.length; i++) {
            upgradeLevels[i] = Math.max(0, Math.min(MAX_UPGRADE_LEVEL, levels[i]));
        }
        invalidate();
    }

    public void fillControls(Simulation.Controls out) {
        if (controlMode == CONTROLS_GAMEPAD || controlMode == CONTROLS_KEYBOARD) {
            out.steer = 0f;
        } else if (controlMode == CONTROLS_WHEEL) {
            out.steer = clamp(wheelSteer, -1f, 1f);
        } else if (controlMode == CONTROLS_TILT) {
            out.steer = clamp(tiltSteer * (0.65f + sensitivity), -1f, 1f);
        } else if (controlMode == CONTROLS_SLIDER) {
            out.steer = clamp(sliderSteer, -1f, 1f);
        } else {
            out.steer = (rightPressed ? 1f : 0f) - (leftPressed ? 1f : 0f);
        }
        out.throttle = gasPressed ? 1f : 0f;
        out.brake = brakePressed ? 1f : 0f;
        out.handbrake = handbrakePressed ? 1f : 0f;
    }

    /** Android may stop delivering pointer-up events when another window takes focus. */
    public void releaseTransientControls() {
        boolean hadIgnition = hasRole(ROLE_IGNITION);
        boolean hadReset = hasRole(ROLE_RESET);
        pointers.clear();
        wheelSteer = 0f;
        sliderSteer = 0f;
        dragHudElement = -1;
        snapGuideX = Float.NaN;
        snapGuideY = Float.NaN;
        tiltSteer = 0f;
        if (hadIgnition) actions.onIgnitionButtonCancel();
        if (hadReset) actions.onResetButtonCancel();
        updatePressedStates();
        invalidate();
    }

    private void changeScreen(Screen next) {
        boolean hadIgnition = hasRole(ROLE_IGNITION);
        boolean hadReset = hasRole(ROLE_RESET);
        if (screen != next) {
            capturingAction = -1;
            capturingGamepad = false;
        }
        screen = next;
        menuFocusId = defaultMenuFocusId(next);
        renderer.virtualMirrorVisible = (next == Screen.GAME || next == Screen.HUD_EDIT);
        renderer.setSetupCameraActive(next == Screen.GARAGE);
        syncVirtualMirrorOffset();
        pointers.clear();
        wheelSteer = 0f;
        sliderSteer = 0f;
        dragHudElement = -1;
        snapGuideX = Float.NaN;
        snapGuideY = Float.NaN;
        if (hadIgnition) actions.onIgnitionButtonCancel();
        if (hadReset) actions.onResetButtonCancel();
        updatePressedStates();
        invalidate();
    }

    public void draw(UiCanvas canvas, int widthPx, int heightPx) {
        this.viewWidth = widthPx;
        this.viewHeight = heightPx;
        float scale = viewportScale();
        if (scale <= 0f) return;
        unitsPerPixel = 1f / scale;
        canvasWidth = (viewWidth - safeLeftPixels - safeRightPixels) * unitsPerPixel;
        canvasHeight = (viewHeight - safeTopPixels - safeBottomPixels) * unitsPerPixel;
        if (screen != Screen.GAME && screen != Screen.PAUSED_GAME
                && screen != Screen.HUD_EDIT && screen != Screen.REPLAY
                && screen != Screen.GARAGE
                && (safeLeftPixels | safeTopPixels | safeRightPixels | safeBottomPixels) != 0) {
            canvas.fillLinearGradient(0f, 0f, viewWidth, viewHeight,
                    UiCanvas.argb(242, 6, 20, 29), UiCanvas.argb(206, 10, 33, 41),
                    0f, 0f, viewWidth, viewHeight);
        }
        canvas.save();
        canvas.translate(safeLeftPixels, safeTopPixels);
        canvas.scale(scale, scale);
        if (screen == Screen.GAME) {
            drawHud(canvas, false);
        } else if (screen == Screen.HUD_EDIT) {
            drawHud(canvas, true);
            drawMenuFocusOverlay(canvas);
        } else if (screen == Screen.PAUSED_GAME) {
            drawPausedView(canvas);
            drawMenuFocusOverlay(canvas);
        } else if (screen == Screen.REPLAY) {
            drawReplay(canvas);
        } else if (screen == Screen.GARAGE) {
            drawGarageDock(canvas);
            drawMenuFocusOverlay(canvas);
        } else {
            drawMenuBackground(canvas);
            switch (screen) {
                case MAIN: drawMainMenu(canvas); break;
                case MAP: drawMap(canvas); break;
                case HANDLING: drawHandlingMenu(canvas); break;
                case CHALLENGES: drawChallengeMenu(canvas); break;
                case SETTINGS: drawSettings(canvas); break;
                case TRAFFIC: drawTrafficMenu(canvas); break;
                case PAUSE: drawPauseMenu(canvas); break;
                case DAMAGE: drawDamageMenu(canvas); break;
                default: break;
            }
            drawMenuFocusOverlay(canvas);
        }
        canvas.restore();
    }

    private static final float VIRTUAL_MIRROR_W = 540f;
    private static final float VIRTUAL_MIRROR_H = 152f;
    private static final float VIRTUAL_MIRROR_TOP = 112f;
    private static final float VIRTUAL_MIRROR_INSET = 6f;

    private static final float LOCAL_MAP_TOP = 112f;
    private static final float LOCAL_MAP_RIGHT_MARGIN = 14f;
    private static final float LOCAL_MAP_PAD = 10f;
    private static final float LOCAL_MAP_HEADER_H = 30f;
    private static final float LOCAL_MAP_VIEW_W = 300f;
    private static final float LOCAL_MAP_VIEW_H = 180f; // 5:3 rectangular minimap
    private static final float LOCAL_MAP_FOOTER_H = 28f;
    private static final float MINIMAP_WIDTH_MIN = 0.70f;
    private static final float MINIMAP_WIDTH_MAX = 2.20f;
    private static final float MINIMAP_HEIGHT_MIN = 0.70f;
    private static final float MINIMAP_HEIGHT_MAX = 2.40f;
    private static final float MINIMAP_SIZE_DEFAULT = 1.0f;
    private static final float MINIMAP_SIZE_STEP = 0.10f;
    private float activeMinimapWidthScale() {
        return screen == Screen.HUD_EDIT ? draftHudMinimapWidthScale : hudMinimapWidthScale;
    }
    private float activeMinimapHeightScale() {
        return screen == Screen.HUD_EDIT ? draftHudMinimapHeightScale : hudMinimapHeightScale;
    }
    private float localMapViewW() { return LOCAL_MAP_VIEW_W * activeMinimapWidthScale(); }
    private float localMapViewH() { return LOCAL_MAP_VIEW_H * activeMinimapHeightScale(); }
    private float localMapPanelW() { return localMapViewW() + LOCAL_MAP_PAD * 2f; }
    private float localMapBottom() {
        return LOCAL_MAP_TOP + LOCAL_MAP_HEADER_H + localMapViewH() + LOCAL_MAP_FOOTER_H;
    }
    private static final float MINIMAP_BASE_SCALE = 1.24f;
    private static final float MINIMAP_HIGH_SPEED_SCALE = 0.84f;
    private static final float MINIMAP_ZOOM_OUT_SPEED_KMH = 45f;
    private static final float MINIMAP_ZOOM_IN_SPEED_KMH = 25f;
    private boolean minimapZoomedOut;

    /** Shared virtual mirror NDC rect [left, bottom, right, top] matching the HUD bezel. */
    static boolean computeVirtualMirrorNdc(int viewW, int viewH,
                                           int safeL, int safeT, int safeR, int safeB,
                                           float offsetX, float offsetY,
                                           float[] outNdc) {
        float usableW = viewW - safeL - safeR;
        float usableH = viewH - safeT - safeB;
        if (usableW <= 0f || usableH <= 0f || viewW <= 0 || viewH <= 0) return false;
        float scale = Math.min(usableW / 2400f, usableH / 1080f);
        if (scale <= 0f) return false;
        float cWidth = usableW / scale;
        float left = cWidth * 0.5f - VIRTUAL_MIRROR_W * 0.5f + offsetX + VIRTUAL_MIRROR_INSET;
        float right = cWidth * 0.5f + VIRTUAL_MIRROR_W * 0.5f + offsetX - VIRTUAL_MIRROR_INSET;
        float top = VIRTUAL_MIRROR_TOP + offsetY + VIRTUAL_MIRROR_INSET;
        float bottom = VIRTUAL_MIRROR_TOP + VIRTUAL_MIRROR_H + offsetY - VIRTUAL_MIRROR_INSET;
        float pxL = safeL + left * scale;
        float pxR = safeL + right * scale;
        float pyT = safeT + top * scale;
        float pyB = safeT + bottom * scale;
        outNdc[0] = (pxL / viewW) * 2f - 1f;
        outNdc[1] = 1f - (pyB / viewH) * 2f;
        outNdc[2] = (pxR / viewW) * 2f - 1f;
        outNdc[3] = 1f - (pyT / viewH) * 2f;
        return true;
    }

    private float viewportScale() {
        float width = viewWidth - safeLeftPixels - safeRightPixels;
        float height = viewHeight - safeTopPixels - safeBottomPixels;
        if (width <= 0f || height <= 0f) return 0f;
        return Math.min(width / 2400f, height / 1080f);
    }

    private void drawMenuBackground(UiCanvas canvas) {
        canvas.fillLinearGradient(0f, 0f, canvasWidth, canvasHeight,
                UiCanvas.argb(242, 6, 20, 29), UiCanvas.argb(206, 10, 33, 41),
                0f, 0f, canvasWidth, canvasHeight);
        if (screen == Screen.MAIN) {
            drawMainMenuBackgroundAnim(canvas);
        }
        fill(canvas, 0f, 0f, 12f, canvasHeight, CYAN);
        if (screen == Screen.MAIN) {
            float barPulseY = ((mainMenuAnimTime * 115f) % (canvasHeight + 360f)) - 180f;
            canvas.fillLinearGradient(0f, barPulseY - 160f, 0f, barPulseY + 160f,
                    UiCanvas.argb(0, 224, 253, 255), UiCanvas.argb(135, 224, 253, 255),
                    0f, Math.max(0f, barPulseY - 160f), 12f, Math.min(canvasHeight, barPulseY));
            canvas.fillLinearGradient(0f, barPulseY, 0f, barPulseY + 160f,
                    UiCanvas.argb(135, 224, 253, 255), UiCanvas.argb(0, 224, 253, 255),
                    0f, Math.max(0f, barPulseY), 12f, Math.min(canvasHeight, barPulseY + 160f));
        }
        fill(canvas, 70f, 1030f, canvasWidth - 70f, 1034f, UiCanvas.argb(125, 45, 216, 222));
        if (screen == Screen.MAIN) {
            float span = Math.max(200f, canvasWidth - 140f);
            float cometX = 70f + ((mainMenuAnimTime * 210f) % (span + 440f)) - 220f;
            float tailL = Math.max(70f, cometX - 180f);
            float headR = Math.min(canvasWidth - 70f, cometX + 180f);
            if (cometX > tailL) {
                canvas.fillLinearGradient(tailL, 1030f, cometX, 1030f,
                        UiCanvas.argb(0, 200, 252, 255), UiCanvas.argb(215, 225, 253, 255),
                        tailL, 1029f, Math.min(canvasWidth - 70f, cometX), 1035f);
            }
            if (headR > cometX) {
                canvas.fillLinearGradient(cometX, 1030f, headR, 1030f,
                        UiCanvas.argb(215, 225, 253, 255), UiCanvas.argb(0, 200, 252, 255),
                        Math.max(70f, cometX), 1029f, headR, 1035f);
            }
        }
        label(canvas, "IMPACT VALLEY", 90f, 100f, 55f, WHITE, faceNarrow, UiCanvas.ALIGN_LEFT);
        label(canvas, "MOBILE  /  OPEN WORLD CRASH LAB", 92f, 142f, 21f, CYAN, faceBold,
                UiCanvas.ALIGN_LEFT);
        label(canvas, platformBadge, canvasWidth - 82f, 96f, 21f, MUTED,
                faceBold, UiCanvas.ALIGN_RIGHT);
        if (!revisionBadge.isEmpty()) {
            label(canvas, revisionBadge, canvasWidth - 82f, 134f, 18f, CYAN,
                    faceBold, UiCanvas.ALIGN_RIGHT);
        }
    }

    /** Subtle vsync-synced ambient light, blueprint grid, and proving-ground telemetry waves. */
    private void drawMainMenuBackgroundAnim(UiCanvas canvas) {
        float w = canvasWidth;
        float h = canvasHeight;
        float t = mainMenuAnimTime;

        canvas.save();
        canvas.clipRect(0f, 0f, w, h);

        // 1) Slow breathing studio-garage ambient light blooms
        float c1x = w * 0.74f + (float) Math.sin(t * 0.24f) * 145f;
        float c1y = h * 0.28f + (float) Math.cos(t * 0.19f) * 75f;
        circle(canvas, c1x, c1y, 540f, UiCanvas.argb(9, 45, 216, 222));
        circle(canvas, c1x, c1y, 355f, UiCanvas.argb(12, 45, 216, 222));
        circle(canvas, c1x, c1y, 195f, UiCanvas.argb(14, 140, 240, 245));

        float c2x = w * 0.46f + (float) Math.cos(t * 0.17f + 1.1f) * 185f;
        float c2y = h * 0.84f + (float) Math.sin(t * 0.21f) * 58f;
        circle(canvas, c2x, c2y, 440f, UiCanvas.argb(7, 255, 172, 68));
        circle(canvas, c2x, c2y, 265f, UiCanvas.argb(10, 45, 216, 222));

        // 2) Gently drifting proving-ground engineering grid
        float gridStep = 128f;
        float offsetX = -((t * 14f) % gridStep);
        float offsetY = -((t * 5.5f) % gridStep);
        int gridColor = UiCanvas.argb(12, 95, 195, 206);
        for (float gx = offsetX; gx < w + gridStep; gx += gridStep) {
            line(canvas, gx, 0f, gx, h, gridColor, 1.2f);
        }
        for (float gy = offsetY; gy < h + gridStep; gy += gridStep) {
            line(canvas, 0f, gy, w, gy, gridColor, 1.2f);
        }

        // 3) Soft angled showroom sheen gliding across the backdrop
        float sweepPhase = (t * 0.11f) % 1f;
        float sweepX = -320f + sweepPhase * (w + 960f);
        float sweepFade = (float) Math.sin(sweepPhase * Math.PI);
        int sheenAlpha = Math.round(13f * sweepFade);
        if (sheenAlpha > 0) {
            line(canvas, sweepX, 0f, sweepX - 380f, h,
                    UiCanvas.argb(sheenAlpha, 175, 244, 248), 110f);
            line(canvas, sweepX + 74f, 0f, sweepX - 306f, h,
                    UiCanvas.argb(Math.max(1, sheenAlpha / 2), 45, 216, 222), 36f);
        }

        // 4) Delicate flowing telemetry / test-track contour waves + gliding nodes
        int segments = 26;
        float startX = w * 0.34f;
        float spanX = w - startX + 40f;
        for (int wave = 0; wave < 3; wave++) {
            float baseY = h * (0.24f + wave * 0.27f);
            float amp = 26f + wave * 11f;
            float freq = 0.0028f + wave * 0.0007f;
            float speed = 0.65f + wave * 0.22f;
            int waveColor = wave == 1
                    ? UiCanvas.argb(20, 255, 172, 68)
                    : UiCanvas.argb(22, 45, 216, 222);
            float prevX = startX;
            float prevY = baseY + (float) Math.sin(prevX * freq - t * speed + wave * 1.4f) * amp;
            for (int s = 1; s <= segments; s++) {
                float u = s / (float) segments;
                float nx = startX + spanX * u;
                float ny = baseY + (float) Math.sin(nx * freq - t * speed + wave * 1.4f) * amp;
                line(canvas, prevX, prevY, nx, ny, waveColor, 1.8f);
                prevX = nx;
                prevY = ny;
            }
            // Soft gliding telemetry dot along each contour wave
            float dotU = ((t * (0.055f + wave * 0.014f) + wave * 0.33f) % 1f);
            float dotX = startX + spanX * dotU;
            float dotY = baseY + (float) Math.sin(dotX * freq - t * speed + wave * 1.4f) * amp;
            float dotFade = (float) Math.sin(dotU * Math.PI);
            int glowA = Math.round(42f * dotFade);
            int coreA = Math.round(145f * dotFade);
            if (coreA > 4) {
                int rC = wave == 1 ? 255 : 45;
                int gC = wave == 1 ? 172 : 216;
                int bC = wave == 1 ? 68 : 222;
                circle(canvas, dotX, dotY, 16f, UiCanvas.argb(glowA, rC, gC, bC));
                circle(canvas, dotX, dotY, 4.2f, UiCanvas.argb(coreA, 232, 252, 255));
            }
        }

        canvas.restore();
    }

    private void drawMainMenu(UiCanvas canvas) {
        label(canvas, "DRIVE. TEST. DEFORM.", 94f, 252f, 58f, WHITE, faceNarrow,
                UiCanvas.ALIGN_LEFT);
        label(canvas, "A connected proving ground for vehicle dynamics and impact testing.",
                96f, 294f, 25f, MUTED, face, UiCanvas.ALIGN_LEFT);
        if (multiplayerAvailable) {
            float top = 342f;
            float btnH = 78f;
            float step = 89f;
            String playSub = RoadNetwork.mapName(RoadNetwork.activeMap());
            menuButton(canvas, 95f, top, 940f, top + btnH, "PLAY", playSub, true);
            String mpCaption = multiplayerConnected && !multiplayerStatusText.isEmpty()
                    ? multiplayerStatusText : "CREATE OR JOIN P2P ROOM";
            drawMultiplayerMenuButton(canvas, 95f, top + step, 940f, top + step + btnH,
                    "MULTIPLAYER", mpCaption, multiplayerConnected);
            menuButton(canvas, 95f, top + step * 2f, 940f, top + step * 2f + btnH,
                    "GARAGE", "VEHICLES, PAINT, PARTS & SETUP", false);
            menuButton(canvas, 95f, top + step * 3f, 940f, top + step * 3f + btnH,
                    "MAP", "SWITCH MAP & STARTING POINT", false);
            menuButton(canvas, 95f, top + step * 4f, 940f, top + step * 4f + btnH,
                    "CHALLENGES", "CRASH + DRIVING TESTS", false);
            menuButton(canvas, 95f, top + step * 5f, 940f, top + step * 5f + btnH,
                    "SETTINGS", "CONTROLS + GRAPHICS", false);
            menuButton(canvas, 95f, top + step * 6f, 940f, top + step * 6f + btnH,
                    exitButtonTitle, exitButtonSubtitle, false);
        } else {
            String playSub = RoadNetwork.mapName(RoadNetwork.activeMap());
            menuButton(canvas, 95f, 352f, 940f, 440f, "PLAY", playSub, true);
            menuButton(canvas, 95f, 451f, 940f, 539f, "GARAGE", "VEHICLES, PAINT, PARTS & SETUP", false);
            menuButton(canvas, 95f, 550f, 940f, 638f, "MAP", "SWITCH MAP & STARTING POINT", false);
            menuButton(canvas, 95f, 649f, 940f, 737f, "CHALLENGES", "CRASH + DRIVING TESTS", false);
            menuButton(canvas, 95f, 748f, 940f, 836f, "SETTINGS", "CONTROLS + GRAPHICS", false);
            menuButton(canvas, 95f, 847f, 940f, 935f, exitButtonTitle, exitButtonSubtitle, false);
        }

        float x = Math.max(1090f, canvasWidth - 1090f);
        float cardBottom = multiplayerAvailable ? 954f : 925f;
        float pillTop = multiplayerAvailable ? 810f : 792f;
        round(canvas, x, 342f, canvasWidth - 95f, cardBottom, 34f, PANEL_SOFT);
        strokeRound(canvas, x, 342f, canvasWidth - 95f, cardBottom, 34f,
                UiCanvas.argb(105, 45, 216, 222), 2f);
        label(canvas, RoadNetwork.isCircuitMap() ? "NÜRBURGRING GP" : "THE TEST GROUNDS",
                x + 50f, 420f, 37f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        if (RoadNetwork.isCircuitMap()) {
            label(canvas, "5.15 KM FIA GP CIRCUIT", x + 50f, 495f, 25f, CYAN, faceBold,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "15 turns  \u2022  57 m elevation  \u2022  banked corners", x + 50f, 530f, 23f, MUTED, face,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "TRACK DAY & HOTLAP", x + 50f, 605f, 25f, CYAN, faceBold,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "Live sectors  \u2022  lap delta  \u2022  spawnable AI", x + 50f, 640f, 23f, MUTED,
                    face, UiCanvas.ALIGN_LEFT);
            label(canvas, "3D KERBS & BARRIERS", x + 50f, 715f, 25f, CYAN, faceBold,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "Rumble kerbs  \u2022  gravel traps  \u2022  Armco walls", x + 50f, 750f, 23f, MUTED, face,
                    UiCanvas.ALIGN_LEFT);
        } else {
            label(canvas, "CRASH FACILITY", x + 50f, 495f, 25f, CYAN, faceBold,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "Walls  \u2022  ramps  \u2022  barriers", x + 50f, 530f, 23f, MUTED, face,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "ROAD NETWORK", x + 50f, 605f, 25f, CYAN, faceBold,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "Long straights  \u2022  junctions  \u2022  AI traffic", x + 50f, 640f, 23f, MUTED,
                    face, UiCanvas.ALIGN_LEFT);
            label(canvas, "ROUGH TERRAIN", x + 50f, 715f, 25f, CYAN, faceBold,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "Dirt  \u2022  hills  \u2022  jumps", x + 50f, 750f, 23f, MUTED, face,
                    UiCanvas.ALIGN_LEFT);
        }
        pill(canvas, x + 50f, pillTop, canvasWidth - 145f, pillTop + 92f,
                "HANDLING TEST AREA", true);
    }

    private void drawMultiplayerMenuButton(UiCanvas canvas, float l, float t, float r, float b,
                                           String title, String caption, boolean live) {
        round(canvas, l, t, r, b, 25f, live ? UiCanvas.argb(210, 14, 62, 52) : PANEL);
        strokeRound(canvas, l, t, r, b, 25f,
                live ? LIME : UiCanvas.argb(120, 45, 216, 222), 2f);
        fill(canvas, l + 1f, t + 16f, l + 8f, b - 16f, live ? LIME : CYAN);
        label(canvas, title, l + 36f, t + (b - t) * 0.54f, 34f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, caption, r - 31f, t + (b - t) * 0.55f, 18f,
                live ? LIME : MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private static final String[] GARAGE_TAB_NAMES = {
            "VEHICLES", "PARTS", "SETUP", "PRESETS"
    };

    private static float dockTabWidth() {
        return (DOCK_CONTENT_R - DOCK_CONTENT_L - 10f * (GARAGE_TAB_COUNT - 1)) / GARAGE_TAB_COUNT;
    }

    private static float dockTabLeft(int tab) {
        return DOCK_CONTENT_L + tab * (dockTabWidth() + 10f);
    }

    private static float dockVehicleCardWidth() {
        return (DOCK_CONTENT_R - DOCK_CONTENT_L - 28f) / 3f;
    }

    private static float dockVehicleCardLeft(int index) {
        return DOCK_CONTENT_L + (index % 3) * (dockVehicleCardWidth() + 14f);
    }

    private static float dockVehicleCardTop(int index) {
        return 196f + (index / 3) * (200f + 14f);
    }

    private static float dockPaintX(int index) {
        return 480f + index * 96f;
    }

    private void compactPill(UiCanvas canvas, float l, float t, float r, float b,
                             String text, boolean primary, float fontSize) {
        round(canvas, l, t, r, b, 18f, primary ? UiCanvas.rgb(23, 121, 128) : PANEL);
        strokeRound(canvas, l, t, r, b, 18f, primary ? CYAN :
                UiCanvas.argb(130, 98, 143, 153), 2f);
        label(canvas, text, (l + r) * 0.5f, (t + b) * 0.5f + fontSize * 0.36f,
                fontSize, WHITE, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawGarageDock(UiCanvas canvas) {
        round(canvas, DOCK_PANEL_L, 24f, DOCK_PANEL_R, canvasHeight - 24f, 26f,
                UiCanvas.argb(226, 7, 22, 31));
        strokeRound(canvas, DOCK_PANEL_L, 24f, DOCK_PANEL_R, canvasHeight - 24f, 26f,
                UiCanvas.argb(125, 45, 216, 222), 1.8f);

        VehicleCatalog.Entry sel = VehicleCatalog.get(vehicleType);
        label(canvas, "GARAGE & SETUP", DOCK_CONTENT_L, 74f, 46f, WHITE,
                faceNarrow, UiCanvas.ALIGN_LEFT);
        label(canvas, "Live 3D preview · saved per vehicle & tune slot",
                DOCK_CONTENT_L + 2f, 102f, 16.5f, MUTED, face, UiCanvas.ALIGN_LEFT);

        label(canvas, sel.shortName, DOCK_CONTENT_R, 64f, 21f, CYAN,
                faceBold, UiCanvas.ALIGN_RIGHT);
        String paintLabel = paintName(paintIndex);
        int headerHp = effectivePowerHp(vehicleType);
        String metaLabel = headerHp + " HP  ·  " + sel.drivetrain + "  ·  " + paintLabel;
        label(canvas, metaLabel, DOCK_CONTENT_R, 94f, 15.5f, WHITE,
                faceBold, UiCanvas.ALIGN_RIGHT);
        circle(canvas, DOCK_CONTENT_R - metaLabel.length() * 7.8f - 12f, 88f, 7f,
                palette(paintIndex));

        float tabW = dockTabWidth();
        for (int t = 0; t < GARAGE_TAB_COUNT; t++) {
            float tl = dockTabLeft(t);
            compactPill(canvas, tl, 120f, tl + tabW, 176f,
                    GARAGE_TAB_NAMES[t], garageTab == t, 20f);
        }

        switch (garageTab) {
            case GARAGE_TAB_PARTS:
                drawGaragePartsTab(canvas);
                break;
            case GARAGE_TAB_SETUP:
                drawGarageSetupTab(canvas);
                break;
            case GARAGE_TAB_PRESETS:
                drawGaragePresetsTab(canvas);
                break;
            default:
                drawGarageVehicleTab(canvas, sel);
                break;
        }

        pill(canvas, DOCK_CONTENT_L, 954f, 320f, 1030f, "BACK", false);
        if (garageTab == GARAGE_TAB_SETUP) {
            pill(canvas, 344f, 954f, DOCK_CONTENT_R, 1030f, "RESET TO STOCK", false);
        } else if (garageTab == GARAGE_TAB_PARTS) {
            boolean anyParts = hasAnyUpgradeInstalled();
            compactPill(canvas, 344f, 954f, DOCK_CONTENT_R, 1030f,
                    "RESET PARTS TO STOCK", anyParts, 24f);
        } else {
            String driveLabel = garageReturnScreen == Screen.PAUSE ? "RESUME DRIVE" : "DRIVE NOW";
            pill(canvas, 344f, 954f, DOCK_CONTENT_R, 1030f, driveLabel, true);
        }

        // Live 3D viewport camera reset pill & orbit hint in the open right area
        round(canvas, canvasWidth - 364f, 26f, canvasWidth - 28f, 102f, 22f,
                UiCanvas.argb(180, 6, 23, 31));
        compactPill(canvas, canvasWidth - 344f, 38f, canvasWidth - 48f, 90f,
                "RESET VIEW", false, 22f);
        float viewCenter = (DOCK_PANEL_R + canvasWidth) * 0.5f;
        round(canvas, viewCenter - 390f, canvasHeight - 74f,
                viewCenter + 390f, canvasHeight - 28f, 16f,
                UiCanvas.argb(170, 6, 23, 31));
        label(canvas, "DRAG 3D VIEW TO ORBIT  •  RIGHT STICK OR [ / ] TO INSPECT",
                viewCenter, canvasHeight - 44f, 16f, CYAN, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private int upgradeStageFor(int type, int part) {
        if (type == vehicleType && part >= 0 && part < upgradeLevels.length) {
            return upgradeLevels[part];
        }
        if (upgradeCatalog != null && type >= 0 && type < VehicleUpgradeCatalog.VEHICLE_COUNT
                && part >= 0 && part < VehicleUpgradeCatalog.PART_COUNT) {
            return upgradeCatalog.stage(type, part);
        }
        return 0;
    }

    private int effectivePowerHp(int type) {
        VehicleCatalog.Entry entry = VehicleCatalog.get(type);
        int eng = upgradeStageFor(type, 0);
        int turbo = upgradeStageFor(type, 5);
        int ecu = upgradeStageFor(type, 6);
        float scale = (1f + 0.10f * eng) * (1f + 0.08f * turbo) * (1f + 0.037f * ecu);
        return Math.round(entry.powerHp * scale);
    }

    private int installedPerformanceStages(int type) {
        int total = 0;
        for (int p = 0; p < VehicleUpgradeCatalog.PART_COUNT; p++) {
            if (p != 1) total += upgradeStageFor(type, p);
        }
        return total;
    }

    private void drawGarageVehicleTab(UiCanvas canvas, VehicleCatalog.Entry sel) {
        float cardW = dockVehicleCardWidth();
        float cardH = 200f;
        for (int type = 0; type < VehicleCatalog.COUNT; type++) {
            VehicleCatalog.Entry entry = VehicleCatalog.get(type);
            float left = dockVehicleCardLeft(type);
            float top = dockVehicleCardTop(type);
            float right = left + cardW;
            float bottom = top + cardH;
            boolean selected = vehicleType == type;

            round(canvas, left, top, right, bottom, 16f,
                    selected ? UiCanvas.argb(232, 17, 74, 84) : UiCanvas.argb(215, 13, 21, 28));
            strokeRound(canvas, left, top, right, bottom, 16f,
                    selected ? CYAN : UiCanvas.argb(92, 91, 139, 148),
                    selected ? 3.5f : 1.6f);

            float imgL = left + 7f, imgT = top + 7f, imgR = right - 7f, imgB = top + 141f;
            round(canvas, imgL, imgT, imgR, imgB, 11f, UiCanvas.argb(245, 16, 24, 34));
            boolean drawn = canvas.drawImage(entry.thumbPath, imgL, imgT, imgR, imgB, 11f);
            if (!drawn) {
                round(canvas, imgL + 30f, imgT + 46f, imgR - 30f, imgB - 28f, 12f,
                        UiCanvas.argb(180, (entry.previewAccentArgb >>> 16) & 255,
                                (entry.previewAccentArgb >>> 8) & 255, entry.previewAccentArgb & 255));
                label(canvas, entry.shortName, (imgL + imgR) * 0.5f, (imgT + imgB) * 0.56f, 18f,
                        WHITE, faceBold, UiCanvas.ALIGN_CENTER);
            }

            round(canvas, imgR - 56f, imgT + 7f, imgR - 7f, imgT + 31f, 7f,
                    UiCanvas.argb(205, 8, 16, 24));
            strokeRound(canvas, imgR - 56f, imgT + 7f, imgR - 7f, imgT + 31f, 7f,
                    UiCanvas.argb(130, 45, 216, 222), 1.2f);
            label(canvas, entry.drivetrain, imgR - 31.5f, imgT + 24f, 13.5f,
                    CYAN, faceBold, UiCanvas.ALIGN_CENTER);

            if (selected) {
                round(canvas, imgL + 7f, imgT + 7f, imgL + 84f, imgT + 31f, 7f, CYAN);
                label(canvas, "ACTIVE", imgL + 45.5f, imgT + 24f, 12.5f,
                        UiCanvas.rgb(8, 22, 26), faceBold, UiCanvas.ALIGN_CENTER);
            }

            int cardHp = effectivePowerHp(type);
            int cardStages = installedPerformanceStages(type);
            boolean tuned = cardStages > 0 || upgradeStageFor(type, 1) != 0;
            label(canvas, entry.shortName, left + 13f, top + 166f, 20f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, cardHp + " HP · " + entry.weightKg + " KG",
                    left + 13f, top + 189f, 14f, selected || tuned ? CYAN : MUTED,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, VEHICLE_ROLES[type], right - 12f, top + 189f, 12.5f,
                    UiCanvas.argb(190, 172, 198, 206), faceBold, UiCanvas.ALIGN_RIGHT);
        }

        // Specs & live performance bars
        round(canvas, DOCK_CONTENT_L, 622f, DOCK_CONTENT_R, 792f, 18f, PANEL);
        label(canvas, sel.fullName, DOCK_CONTENT_L + 22f, 654f, 22f, CYAN,
                faceBold, UiCanvas.ALIGN_LEFT);
        int selHp = effectivePowerHp(vehicleType);
        int selStages = installedPerformanceStages(vehicleType);
        int selCompound = upgradeStageFor(vehicleType, 1);
        boolean selTuned = selStages > 0 || selCompound != 0;
        String specBadge = selTuned
                ? (selHp > sel.powerHp ? sel.powerHp + "→" + selHp + " HP  ·  " : selHp + " HP  ·  ")
                        + selStages + " STG  ·  " + TireModel.compoundShortName(selCompound)
                : VEHICLE_ROLES[vehicleType] + "  ·  STOCK";
        label(canvas, specBadge, DOCK_CONTENT_R - 22f, 654f, 15.5f,
                selTuned ? CYAN : MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, sel.tagline, DOCK_CONTENT_L + 22f, 681f, 15.5f, WHITE,
                face, UiCanvas.ALIGN_LEFT);

        float[] stats = VEHICLE_STATS[vehicleType];
        float barL = DOCK_CONTENT_L + 165f;
        float barR = DOCK_CONTENT_R - 22f;
        drawGarageStat(canvas, DOCK_CONTENT_L + 22f, barL, barR, 718f, "ACCEL", Math.min(1f,
                stats[0] + 0.018f * (upgradeLevels[0] + upgradeLevels[5])
                        + 0.012f * (upgradeLevels[6] + upgradeLevels[7] + upgradeLevels[8])));
        drawGarageStat(canvas, DOCK_CONTENT_L + 22f, barL, barR, 748f, "HANDLING", Math.min(1f,
                stats[1] + 0.016f * (upgradeLevels[1] + upgradeLevels[2] + upgradeLevels[11])
                        + 0.012f * (upgradeLevels[8] + upgradeLevels[9])));
        drawGarageStat(canvas, DOCK_CONTENT_L + 22f, barL, barR, 778f, "STRUCTURE", Math.min(1f,
                stats[2] + 0.055f * upgradeLevels[4]));

        // Live Exterior Paint swatches
        round(canvas, DOCK_CONTENT_L, 806f, DOCK_CONTENT_R, 936f, 18f, PANEL);
        label(canvas, "EXTERIOR PAINT", DOCK_CONTENT_L + 22f, 846f, 21f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, paintName(paintIndex), DOCK_CONTENT_L + 22f, 878f, 20f, CYAN,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "Updates car body & bumpers live in 3D", DOCK_CONTENT_L + 22f,
                908f, 14.5f, MUTED, face, UiCanvas.ALIGN_LEFT);
        for (int i = 0; i < 5; i++) {
            float cx = dockPaintX(i);
            float cy = 871f;
            circle(canvas, cx, cy, 30f, palette(i));
            circleStroke(canvas, cx, cy, 36f, i == paintIndex ? CYAN :
                    UiCanvas.argb(90, 236, 247, 249), i == paintIndex ? 4.5f : 1.8f);
        }
    }

    private void drawGarageStat(UiCanvas canvas, float labelX, float barL, float barR,
                                float y, String name, float value) {
        label(canvas, name, labelX, y, 16.5f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        slimMeter(canvas, barL, y - 13f, barR, value, CYAN);
    }

    private void drawGaragePartsTab(UiCanvas canvas) {
        float tabMid = (DOCK_CONTENT_L + DOCK_CONTENT_R) * 0.5f;
        compactPill(canvas, DOCK_CONTENT_L, 192f, tabMid - 8f, 244f,
                "POWER & CHASSIS", upgradePage == 0, 20f);
        compactPill(canvas, tabMid + 8f, 192f, DOCK_CONTENT_R, 244f,
                "CONTROL & AERO", upgradePage == 1, 20f);

        for (int row = 0; row < UPGRADES_PER_PAGE; row++) {
            int part = UPGRADE_DISPLAY_ORDER[upgradePage * UPGRADES_PER_PAGE + row];
            float top = 258f + row * 112f;
            float height = 98f;
            round(canvas, DOCK_CONTENT_L, top, DOCK_CONTENT_R, top + height, 15f, PANEL);
            label(canvas, UPGRADE_NAMES[part], 78f, top + 36f, 21f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);

            String desc = part == 1
                    ? TireModel.compoundDescription(upgradeLevels[part])
                    : UPGRADE_DESCRIPTIONS[part];
            label(canvas, desc, 78f, top + 73f, 14.5f, MUTED, face, UiCanvas.ALIGN_LEFT);

            float meterX = 290f;
            if (part == 1) {
                int selected = TireModel.normalizeCompound(upgradeLevels[part]);
                for (int grade = 0; grade < TireModel.COMPOUND_COUNT; grade++) {
                    int color = grade == selected
                            ? (grade == TireModel.COMPOUND_WET ? 0xFF38BDF8
                            : grade == TireModel.COMPOUND_RALLY ? GREEN
                            : grade >= TireModel.COMPOUND_SEMI_SLICK ? ORANGE : CYAN)
                            : UiCanvas.argb(85, 144, 171, 181);
                    round(canvas, meterX + grade * 35f, top + 22f,
                            meterX + grade * 35f + 29f, top + 34f, 5f, color);
                }
                int labelColor = selected == TireModel.COMPOUND_WET ? 0xFF38BDF8
                        : selected == TireModel.COMPOUND_RALLY ? GREEN
                        : selected >= TireModel.COMPOUND_SEMI_SLICK ? ORANGE : CYAN;
                label(canvas, TireModel.compoundName(selected), 694f, top + 36f,
                        19f, labelColor, faceBold, UiCanvas.ALIGN_RIGHT);
            } else {
                for (int stage = 0; stage < MAX_UPGRADE_LEVEL; stage++) {
                    int color = stage < upgradeLevels[part]
                            ? CYAN : UiCanvas.argb(85, 144, 171, 181);
                    round(canvas, meterX + stage * 42f, top + 23f,
                            meterX + stage * 42f + 35f, top + 33f, 5f, color);
                }
                String stageLabel = upgradeLevels[part] == 0 ? "STOCK"
                        : "STAGE " + upgradeLevels[part] + " / " + MAX_UPGRADE_LEVEL;
                label(canvas, stageLabel, 694f, top + 36f, 19f, CYAN,
                        faceBold, UiCanvas.ALIGN_RIGHT);
            }

            pill(canvas, 712f, top + 14f, 804f, top + height - 14f,
                    "−", upgradeLevels[part] > 0);
            pill(canvas, 818f, top + 14f, 910f, top + height - 14f,
                    "+", upgradeLevels[part] < MAX_UPGRADE_LEVEL);
        }
    }

    private void drawGarageSetupTab(UiCanvas canvas) {
        float tabMid = (DOCK_CONTENT_L + DOCK_CONTENT_R) * 0.5f;
        compactPill(canvas, DOCK_CONTENT_L, 192f, tabMid - 8f, 244f,
                "STANCE & TIRES", setupTab == 0, 20f);
        compactPill(canvas, tabMid + 8f, 192f, DOCK_CONTENT_R, 244f,
                "CHASSIS & ASSISTS", setupTab == 1, 20f);

        if (setupTab == 0) {
            float[] live = simulation.car.tires.pressureKpa;
            int compound = TireModel.normalizeCompound(upgradeLevels[1]);
            drawSetupRow(canvas, 258f, 85f, "TIRE COMPOUND",
                    TireModel.compoundDescription(compound),
                    TireModel.compoundShortName(compound),
                    compound > 0,
                    compound < TireModel.COMPOUND_COUNT - 1);
            drawSetupRow(canvas, 355f, 85f, "FRONT TIRE",
                    "LIVE " + Math.round(live[0]) + " / " + Math.round(live[1])
                            + " KPA · 230–250 OPTIMAL",
                    frontColdPressureKpa + " KPA",
                    frontColdPressureKpa > VehicleSetup.MIN_PRESSURE_KPA,
                    frontColdPressureKpa < VehicleSetup.MAX_PRESSURE_KPA);
            drawSetupRow(canvas, 452f, 85f, "REAR TIRE",
                    "LIVE " + Math.round(live[2]) + " / " + Math.round(live[3])
                            + " KPA · 230–250 OPTIMAL",
                    rearColdPressureKpa + " KPA",
                    rearColdPressureKpa > VehicleSetup.MIN_PRESSURE_KPA,
                    rearColdPressureKpa < VehicleSetup.MAX_PRESSURE_KPA);
            drawSetupRow(canvas, 549f, 85f, "FRONT WHEEL OFFSET",
                    "Negative = tucked inward · Positive = wider track",
                    formatSignedMm(frontWheelOffsetMm),
                    frontWheelOffsetMm > VehicleSetup.MIN_WHEEL_OFFSET_MM,
                    frontWheelOffsetMm < VehicleSetup.MAX_WHEEL_OFFSET_MM);
            drawSetupRow(canvas, 646f, 85f, "REAR WHEEL OFFSET",
                    "Negative = tucked inward · Positive = wider track",
                    formatSignedMm(rearWheelOffsetMm),
                    rearWheelOffsetMm > VehicleSetup.MIN_WHEEL_OFFSET_MM,
                    rearWheelOffsetMm < VehicleSetup.MAX_WHEEL_OFFSET_MM);
            drawSetupRow(canvas, 743f, 85f, "FRONT RIDE HEIGHT",
                    "Negative = lowered stance · Positive = raised clearance",
                    formatSignedMm(frontRideHeightMm),
                    frontRideHeightMm > VehicleSetup.MIN_RIDE_HEIGHT_MM,
                    frontRideHeightMm < VehicleSetup.MAX_RIDE_HEIGHT_MM);
            drawSetupRow(canvas, 840f, 85f, "REAR RIDE HEIGHT",
                    "Negative = lowered stance · Positive = raised clearance",
                    formatSignedMm(rearRideHeightMm),
                    rearRideHeightMm > VehicleSetup.MIN_RIDE_HEIGHT_MM,
                    rearRideHeightMm < VehicleSetup.MAX_RIDE_HEIGHT_MM);
        } else {
            drawSetupRow(canvas, 256f, 66f, "BRAKE BIAS",
                    "Higher = stable understeer · Lower = trail rotation",
                    brakeBiasFrontPct + "% FRONT",
                    brakeBiasFrontPct > VehicleSetup.MIN_BRAKE_BIAS_PCT,
                    brakeBiasFrontPct < VehicleSetup.MAX_BRAKE_BIAS_PCT);
            drawSetupRow(canvas, 330f, 66f, "BRAKE FORCE",
                    "Lower = threshold control · Higher = sharper bite",
                    brakeForcePct + "% FORCE",
                    brakeForcePct > VehicleSetup.MIN_BRAKE_FORCE_PCT,
                    brakeForcePct < VehicleSetup.MAX_BRAKE_FORCE_PCT);
            String lsdLabel = lsdLockPct == 0 ? "0% OPEN"
                    : lsdLockPct >= 100 ? "100% LOCKED" : lsdLockPct + "% LSD";
            drawSetupRow(canvas, 404f, 66f, "LSD LOCK",
                    "Open = smooth turn-in · High = drift rear lock",
                    lsdLabel,
                    lsdLockPct > VehicleSetup.MIN_LSD_LOCK_PCT,
                    lsdLockPct < VehicleSetup.MAX_LSD_LOCK_PCT);
            String arbLabel = arbBalancePct == 0 ? "NEUTRAL"
                    : arbBalancePct > 0 ? "+" + arbBalancePct + "% FRONT"
                    : "+" + (-arbBalancePct) + "% REAR";
            drawSetupRow(canvas, 478f, 66f, "ARB BALANCE",
                    "Front = stable understeer · Rear = sharper rotation",
                    arbLabel,
                    arbBalancePct > VehicleSetup.MIN_ARB_BALANCE_PCT,
                    arbBalancePct < VehicleSetup.MAX_ARB_BALANCE_PCT);
            drawSetupRow(canvas, 552f, 66f, "STEERING ANGLE",
                    "Lower = calm control · Higher = tighter drift lock",
                    maxSteerAngleDeg + "° LOCK",
                    maxSteerAngleDeg > VehicleSetup.MIN_STEER_ANGLE_DEG,
                    maxSteerAngleDeg < VehicleSetup.MAX_STEER_ANGLE_DEG);

            round(canvas, DOCK_CONTENT_L, 628f, DOCK_CONTENT_R, 724f, 16f, PANEL);
            float btnL = DOCK_CONTENT_L + 20f;
            float btnR = DOCK_CONTENT_R - 20f;
            float modeGap = 10f;
            float modeW = (btnR - btnL - modeGap * 2f) / 3f;
            label(canvas, "TRANSMISSION", btnL, 658f, 20.5f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            String modeHint = transmissionMode == GearboxModel.MODE_AUTO_SPORT
                    ? "High revs · brake downshifts"
                    : transmissionMode == GearboxModel.MODE_MANUAL
                    ? "Manual sequential shifting"
                    : "Smooth cruise · kickdown";
            label(canvas, modeHint, btnR, 656f, 15f,
                    transmissionMode == GearboxModel.MODE_AUTO_SPORT
                            ? UiCanvas.argb(255, 255, 206, 68) : MUTED,
                    face, UiCanvas.ALIGN_RIGHT);
            compactPill(canvas, btnL, 670f, btnL + modeW, 714f, "AUTO D",
                    transmissionMode == GearboxModel.MODE_AUTO_DRIVE, 19f);
            compactPill(canvas, btnL + modeW + modeGap, 670f,
                    btnL + modeW * 2f + modeGap, 714f, "SPORT S",
                    transmissionMode == GearboxModel.MODE_AUTO_SPORT, 19f);
            compactPill(canvas, btnL + modeW * 2f + modeGap * 2f, 670f, btnR, 714f,
                    "SEQUENTIAL", transmissionMode == GearboxModel.MODE_MANUAL, 19f);

            round(canvas, DOCK_CONTENT_L, 734f, DOCK_CONTENT_R, 932f, 16f, PANEL);
            label(canvas, "ANTI-LOCK BRAKES", btnL, 766f, 20f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "Prevents wheel lockup under hard braking.",
                    btnL, 790f, 14.5f, MUTED, face, UiCanvas.ALIGN_LEFT);
            compactPill(canvas, btnR - 184f, 744f, btnR, 794f,
                    absEnabled ? "ABS ON" : "ABS OFF", absEnabled, 20f);

            label(canvas, "TRACTION CONTROL", btnL, 830f, 20f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "Cuts engine torque when driven wheels spin.",
                    btnL, 854f, 14.5f, MUTED, face, UiCanvas.ALIGN_LEFT);
            compactPill(canvas, btnR - 184f, 808f, btnR, 858f,
                    tractionControlEnabled ? "TCS ON" : "TCS OFF", tractionControlEnabled, 20f);

            label(canvas, "STABILITY CONTROL", btnL, 894f, 20f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "Brakes individual wheels to calm a slide.",
                    btnL, 918f, 14.5f, MUTED, face, UiCanvas.ALIGN_LEFT);
            compactPill(canvas, btnR - 184f, 872f, btnR, 922f,
                    stabilityControlEnabled ? "ESC ON" : "ESC OFF",
                    stabilityControlEnabled, 20f);
        }
    }

    private void drawGaragePresetsTab(UiCanvas canvas) {
        label(canvas, "TUNE SLOTS  ·  " + VEHICLE_FULL_NAMES[vehicleType],
                DOCK_CONTENT_L + 4f, 224f, 19f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "3 SLOTS PER CAR", DOCK_CONTENT_R - 4f, 224f, 16f,
                MUTED, faceBold, UiCanvas.ALIGN_RIGHT);

        for (int slot = 0; slot < GaragePresetCatalog.SLOTS_PER_VEHICLE; slot++) {
            float top = 252f + slot * 228f;
            float bottom = top + 212f;
            GaragePresetCatalog.Preset preset = garagePresets == null ? null
                    : garagePresets.get(vehicleType, slot);
            boolean active = slot == activePresetSlot;
            round(canvas, DOCK_CONTENT_L, top, DOCK_CONTENT_R, bottom, 18f,
                    active ? UiCanvas.argb(215, 16, 66, 72) : PANEL);
            strokeRound(canvas, DOCK_CONTENT_L, top, DOCK_CONTENT_R, bottom, 18f,
                    active ? CYAN : UiCanvas.argb(80, 91, 139, 148), active ? 2.8f : 1.4f);

            label(canvas, "SLOT " + (slot + 1) + (active ? "  •  ACTIVE" : ""),
                    DOCK_CONTENT_L + 24f, top + 48f, 23f, active ? CYAN : WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);

            if (preset != null) {
                circle(canvas, DOCK_CONTENT_L + 296f, top + 40f, 10f, palette(preset.paint));
                circleStroke(canvas, DOCK_CONTENT_L + 296f, top + 40f, 12f,
                        UiCanvas.argb(140, 236, 247, 249), 1.5f);
                label(canvas, paintName(preset.paint), DOCK_CONTENT_L + 318f, top + 47f,
                        16f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
            }

            compactPill(canvas, DOCK_CONTENT_R - 294f, top + 16f,
                    DOCK_CONTENT_R - 156f, top + 74f, "SAVE", false, 20f);
            compactPill(canvas, DOCK_CONTENT_R - 144f, top + 16f,
                    DOCK_CONTENT_R - 18f, top + 74f, "LOAD", preset != null, 20f);

            fill(canvas, DOCK_CONTENT_L + 22f, top + 86f,
                    DOCK_CONTENT_R - 22f, top + 88f, UiCanvas.argb(70, 144, 171, 181));

            if (preset == null) {
                label(canvas, "Empty slot · Save your current parts, paint, stance & setup.",
                        DOCK_CONTENT_L + 24f, top + 132f, 18.5f, WHITE, face, UiCanvas.ALIGN_LEFT);
                label(canvas, "Run Handling Test Area with an active slot to record benchmarks.",
                        DOCK_CONTENT_L + 24f, top + 168f, 15.5f, MUTED, face, UiCanvas.ALIGN_LEFT);
            } else {
                int installedStages = 0;
                for (int i = 0; i < preset.upgrades.length; i++) {
                    if (i != 1) installedStages += preset.upgrades[i];
                }
                String compoundName = preset.upgrades.length > 1
                        ? TireModel.compoundShortName(preset.upgrades[1]) : "STANDARD";
                label(canvas, installedStages + " stages  ·  "
                                + compoundName + "  ·  "
                                + preset.frontPressureKpa + "/"
                                + preset.rearPressureKpa + " kPa  ·  "
                                + (preset.abs ? "ABS " : "")
                                + (preset.tractionControl ? "TC " : "")
                                + (preset.stabilityControl ? "ESC" : ""),
                        DOCK_CONTENT_L + 24f, top + 122f, 18f, WHITE, face, UiCanvas.ALIGN_LEFT);
                label(canvas, "0–100 " + presetTime(preset.zeroTo100Seconds)
                                + "    ·    100–0 " + presetDistance(preset.brake100to0Meters)
                                + "    ·    SLALOM " + presetTime(preset.slalomSeconds)
                                + "    ·    SKIDPAD " + presetScore(preset.skidpadScore),
                        DOCK_CONTENT_L + 24f, top + 158f, 17.5f, CYAN,
                        faceBold, UiCanvas.ALIGN_LEFT);
                label(canvas, "BIAS " + preset.brakeBiasFrontPct + "%  ·  LSD "
                                + preset.lsdLockPct + "%  ·  OFFSET "
                                + formatSignedMm(preset.frontWheelOffsetMm) + "/"
                                + formatSignedMm(preset.rearWheelOffsetMm) + "  ·  HEIGHT "
                                + formatSignedMm(preset.frontRideHeightMm) + "/"
                                + formatSignedMm(preset.rearRideHeightMm),
                        DOCK_CONTENT_L + 24f, top + 190f, 14.5f, MUTED,
                        face, UiCanvas.ALIGN_LEFT);
            }
        }
    }

    private void stepUpgradePart(int row, int delta) {
        if (row < 0 || row >= UPGRADES_PER_PAGE) return;
        int part = UPGRADE_DISPLAY_ORDER[upgradePage * UPGRADES_PER_PAGE + row];
        int next = Math.max(0, Math.min(MAX_UPGRADE_LEVEL, upgradeLevels[part] + delta));
        if (next != upgradeLevels[part]) {
            menuClick();
            upgradeLevels[part] = next;
            actions.onUpgradeChanged(part, next);
            invalidate();
        }
    }

    private void stepSetupRow(int row, int delta) {
        if (setupTab == 0) {
            switch (row) {
                case 0: changeTireCompound(delta); break;
                case 1: changePressure(0, delta); break;
                case 2: changePressure(1, delta); break;
                case 3: changeWheelOffset(0, delta); break;
                case 4: changeWheelOffset(1, delta); break;
                case 5: changeRideHeight(0, delta); break;
                case 6: changeRideHeight(1, delta); break;
                default: break;
            }
        } else {
            switch (row) {
                case 0: changeBrakeBias(delta); break;
                case 1: changeBrakeForce(delta); break;
                case 2: changeLsdLock(delta); break;
                case 3: changeArbBalance(delta); break;
                case 4: changeMaxSteerAngle(delta); break;
                default: break;
            }
        }
    }

    private void triggerGarageFooterAction() {
        if (garageTab == GARAGE_TAB_SETUP) {
            resetSetupHandling();
        } else if (garageTab == GARAGE_TAB_PARTS) {
            resetUpgradePartsToStock();
        } else {
            menuClick();
            if (garageReturnScreen == Screen.PAUSE) actions.onResumeRequested();
            else actions.onPlay();
        }
    }

    private void touchGarageDockDown(int id, float x, float y, float w) {
        if (in(x, y, w - 344f, 38f, w - 48f, 90f)) {
            menuClick();
            renderer.resetSetupCamera();
            return;
        }
        if (x > DOCK_PANEL_R) {
            if (!hasRole(ROLE_ORBIT)) {
                pointers.put(id, ROLE_ORBIT);
                lastOrbitX = x;
                lastOrbitY = y;
            }
            return;
        }
        if (in(x, y, DOCK_CONTENT_L, 954f, 320f, 1030f)) {
            menuClick();
            closeGarage();
            return;
        }
        if (in(x, y, 344f, 954f, DOCK_CONTENT_R, 1030f)) {
            triggerGarageFooterAction();
            return;
        }
        float tabW = dockTabWidth();
        for (int t = 0; t < GARAGE_TAB_COUNT; t++) {
            float tl = dockTabLeft(t);
            if (in(x, y, tl, 120f, tl + tabW, 176f)) {
                if (garageTab != t) {
                    menuClick();
                    garageTab = t;
                    menuFocusId = 1000 + t;
                }
                return;
            }
        }
        if (garageTab == GARAGE_TAB_VEHICLE) {
            float cardW = dockVehicleCardWidth();
            for (int type = 0; type < VehicleCatalog.COUNT; type++) {
                float left = dockVehicleCardLeft(type);
                float top = dockVehicleCardTop(type);
                if (in(x, y, left, top, left + cardW, top + 200f)) {
                    if (type != vehicleType) {
                        menuClick();
                        vehicleType = type;
                        actions.onVehicleChanged(type);
                    }
                    return;
                }
            }
            if (y >= 806f && y <= 936f) {
                for (int i = 0; i < 5; i++) {
                    if (distance(x, y, dockPaintX(i), 871f) <= 44f) {
                        menuClick();
                        paintIndex = i;
                        actions.onPaintChanged(i);
                        return;
                    }
                }
            }
        } else if (garageTab == GARAGE_TAB_PARTS) {
            float tabMid = (DOCK_CONTENT_L + DOCK_CONTENT_R) * 0.5f;
            if (in(x, y, DOCK_CONTENT_L, 192f, tabMid - 8f, 244f)) {
                if (upgradePage != 0) {
                    menuClick();
                    upgradePage = 0;
                    menuFocusId = 200;
                }
                return;
            }
            if (in(x, y, tabMid + 8f, 192f, DOCK_CONTENT_R, 244f)) {
                if (upgradePage != 1) {
                    menuClick();
                    upgradePage = 1;
                    menuFocusId = 201;
                }
                return;
            }
            for (int row = 0; row < UPGRADES_PER_PAGE; row++) {
                float top = 258f + row * 112f;
                if (in(x, y, 712f, top + 14f, 804f, top + 84f)) {
                    stepUpgradePart(row, -1);
                    return;
                }
                if (in(x, y, 818f, top + 14f, 910f, top + 84f)) {
                    stepUpgradePart(row, 1);
                    return;
                }
            }
        } else if (garageTab == GARAGE_TAB_SETUP) {
            float tabMid = (DOCK_CONTENT_L + DOCK_CONTENT_R) * 0.5f;
            if (in(x, y, DOCK_CONTENT_L, 192f, tabMid - 8f, 244f)) {
                if (setupTab != 0) {
                    menuClick();
                    setupTab = 0;
                    menuFocusId = 300;
                }
                return;
            }
            if (in(x, y, tabMid + 8f, 192f, DOCK_CONTENT_R, 244f)) {
                if (setupTab != 1) {
                    menuClick();
                    setupTab = 1;
                    menuFocusId = 301;
                }
                return;
            }
            if (setupTab == 0) {
                for (int row = 0; row < 7; row++) {
                    float top = 258f + row * 97f;
                    if (in(x, y, 712f, top + 12f, 804f, top + 73f)) {
                        stepSetupRow(row, -1);
                        return;
                    }
                    if (in(x, y, 818f, top + 12f, 910f, top + 73f)) {
                        stepSetupRow(row, 1);
                        return;
                    }
                }
            } else {
                for (int row = 0; row < 5; row++) {
                    float top = 256f + row * 74f;
                    if (in(x, y, 712f, top + 9f, 804f, top + 57f)) {
                        stepSetupRow(row, -1);
                        return;
                    }
                    if (in(x, y, 818f, top + 9f, 910f, top + 57f)) {
                        stepSetupRow(row, 1);
                        return;
                    }
                }
                float btnL = DOCK_CONTENT_L + 20f;
                float btnR = DOCK_CONTENT_R - 20f;
                float modeGap = 10f;
                float modeW = (btnR - btnL - modeGap * 2f) / 3f;
                if (in(x, y, btnL, 670f, btnL + modeW, 714f)) {
                    selectTransmissionMode(GearboxModel.MODE_AUTO_DRIVE);
                } else if (in(x, y, btnL + modeW + modeGap, 670f,
                        btnL + modeW * 2f + modeGap, 714f)) {
                    selectTransmissionMode(GearboxModel.MODE_AUTO_SPORT);
                } else if (in(x, y, btnL + modeW * 2f + modeGap * 2f, 670f, btnR, 714f)) {
                    selectTransmissionMode(GearboxModel.MODE_MANUAL);
                } else if (in(x, y, btnR - 184f, 744f, btnR, 794f)) {
                    menuClick();
                    absEnabled = !absEnabled;
                    actions.onAbsChanged(absEnabled);
                    invalidate();
                } else if (in(x, y, btnR - 184f, 808f, btnR, 858f)) {
                    menuClick();
                    tractionControlEnabled = !tractionControlEnabled;
                    actions.onTractionControlChanged(tractionControlEnabled);
                    invalidate();
                } else if (in(x, y, btnR - 184f, 872f, btnR, 922f)) {
                    menuClick();
                    stabilityControlEnabled = !stabilityControlEnabled;
                    actions.onStabilityControlChanged(stabilityControlEnabled);
                    invalidate();
                }
            }
        } else if (garageTab == GARAGE_TAB_PRESETS) {
            for (int slot = 0; slot < GaragePresetCatalog.SLOTS_PER_VEHICLE; slot++) {
                float top = 252f + slot * 228f;
                if (in(x, y, DOCK_CONTENT_R - 294f, top + 16f,
                        DOCK_CONTENT_R - 156f, top + 74f)) {
                    menuClick();
                    actions.onPresetSave(slot);
                    return;
                }
                if (in(x, y, DOCK_CONTENT_R - 144f, top + 16f,
                        DOCK_CONTENT_R - 18f, top + 74f)
                        && garagePresets != null
                        && garagePresets.get(vehicleType, slot) != null) {
                    menuClick();
                    actions.onPresetLoad(slot);
                    return;
                }
            }
        }
    }

    private void addGarageDockMenuTargets(float w) {
        float tabW = dockTabWidth();
        for (int t = 0; t < GARAGE_TAB_COUNT; t++) {
            float tl = dockTabLeft(t);
            addMenuTarget(1000 + t, tl, 120f, tl + tabW, 176f, 18f, false, false);
        }
        if (garageTab == GARAGE_TAB_VEHICLE) {
            float cardW = dockVehicleCardWidth();
            for (int type = 0; type < VehicleCatalog.COUNT; type++) {
                float left = dockVehicleCardLeft(type);
                float top = dockVehicleCardTop(type);
                addMenuTarget(type, left, top, left + cardW, top + 200f, 16f, false, false);
            }
            for (int i = 0; i < 5; i++) {
                float cx = dockPaintX(i);
                addMenuTarget(10 + i, cx - 30f, 871f - 30f,
                        cx + 30f, 871f + 30f, 30f, true, false);
            }
        } else if (garageTab == GARAGE_TAB_PARTS) {
            float tabMid = (DOCK_CONTENT_L + DOCK_CONTENT_R) * 0.5f;
            addMenuTarget(200, DOCK_CONTENT_L, 192f, tabMid - 8f, 244f, 18f, false, false);
            addMenuTarget(201, tabMid + 8f, 192f, DOCK_CONTENT_R, 244f, 18f, false, false);
            for (int row = 0; row < UPGRADES_PER_PAGE; row++) {
                float top = 258f + row * 112f;
                addMenuTarget(row * 2, 712f, top + 14f, 804f, top + 84f, 18f, false, false);
                addMenuTarget(row * 2 + 1, 818f, top + 14f, 910f, top + 84f, 18f, false, false);
            }
        } else if (garageTab == GARAGE_TAB_SETUP) {
            float tabMid = (DOCK_CONTENT_L + DOCK_CONTENT_R) * 0.5f;
            addMenuTarget(300, DOCK_CONTENT_L, 192f, tabMid - 8f, 244f, 18f, false, false);
            addMenuTarget(301, tabMid + 8f, 192f, DOCK_CONTENT_R, 244f, 18f, false, false);
            if (setupTab == 0) {
                for (int row = 0; row < 7; row++) {
                    float top = 258f + row * 97f;
                    addMenuTarget(row * 2, 712f, top + 12f, 804f, top + 73f, 14f, false, false);
                    addMenuTarget(row * 2 + 1, 818f, top + 12f, 910f, top + 73f, 14f, false, false);
                }
            } else {
                for (int row = 0; row < 5; row++) {
                    float top = 256f + row * 74f;
                    addMenuTarget(20 + row * 2, 712f, top + 9f, 804f, top + 57f, 14f, false, false);
                    addMenuTarget(20 + row * 2 + 1, 818f, top + 9f, 910f, top + 57f, 14f, false, false);
                }
                float btnL = DOCK_CONTENT_L + 20f;
                float btnR = DOCK_CONTENT_R - 20f;
                float modeGap = 10f;
                float modeW = (btnR - btnL - modeGap * 2f) / 3f;
                addMenuTarget(30, btnL, 670f, btnL + modeW, 714f, 18f, false, false);
                addMenuTarget(31, btnL + modeW + modeGap, 670f,
                        btnL + modeW * 2f + modeGap, 714f, 18f, false, false);
                addMenuTarget(32, btnL + modeW * 2f + modeGap * 2f, 670f, btnR, 714f, 18f, false, false);
                addMenuTarget(40, btnR - 184f, 744f, btnR, 794f, 18f, false, false);
                addMenuTarget(41, btnR - 184f, 808f, btnR, 858f, 18f, false, false);
                addMenuTarget(42, btnR - 184f, 872f, btnR, 922f, 18f, false, false);
            }
        } else if (garageTab == GARAGE_TAB_PRESETS) {
            for (int slot = 0; slot < GaragePresetCatalog.SLOTS_PER_VEHICLE; slot++) {
                float top = 252f + slot * 228f;
                addMenuTarget(400 + slot * 2, DOCK_CONTENT_R - 294f, top + 16f,
                        DOCK_CONTENT_R - 156f, top + 74f, 18f, false, false);
                if (garagePresets != null && garagePresets.get(vehicleType, slot) != null) {
                    addMenuTarget(400 + slot * 2 + 1, DOCK_CONTENT_R - 144f, top + 16f,
                            DOCK_CONTENT_R - 18f, top + 74f, 18f, false, false);
                }
            }
        }
        addMenuTarget(99, DOCK_CONTENT_L, 954f, 320f, 1030f, 21f, false, false);
        addMenuTarget(90, 344f, 954f, DOCK_CONTENT_R, 1030f, 21f, false, false);
        addMenuTarget(91, w - 344f, 38f, w - 48f, 90f, 18f, false, false);
    }

    private boolean activateGarageDockTarget(int id) {
        if (id >= 1000 && id < 1000 + GARAGE_TAB_COUNT) {
            int nextTab = id - 1000;
            if (garageTab != nextTab) {
                garageTab = nextTab;
                menuClick();
            }
            invalidate();
            return true;
        }
        if (id == 99) {
            menuClick();
            closeGarage();
            invalidate();
            return true;
        }
        if (id == 90) {
            triggerGarageFooterAction();
            invalidate();
            return true;
        }
        if (id == 91) {
            menuClick();
            renderer.resetSetupCamera();
            invalidate();
            return true;
        }
        if (garageTab == GARAGE_TAB_VEHICLE) {
            if (id >= 0 && id < VehicleCatalog.COUNT && id != vehicleType) {
                menuClick();
                vehicleType = id;
                actions.onVehicleChanged(id);
            } else if (id >= 10 && id < 15) {
                menuClick();
                paintIndex = id - 10;
                actions.onPaintChanged(paintIndex);
            }
        } else if (garageTab == GARAGE_TAB_PARTS) {
            if (id == 200 || id == 201) {
                upgradePage = id - 200;
                menuClick();
            } else if (id >= 0 && id < UPGRADES_PER_PAGE * 2) {
                stepUpgradePart(id / 2, (id & 1) == 0 ? -1 : 1);
            }
        } else if (garageTab == GARAGE_TAB_SETUP) {
            if (id == 300 || id == 301) {
                setupTab = id - 300;
                menuClick();
            } else if (id >= 0 && id <= 13) {
                stepSetupRow(id / 2, (id & 1) == 0 ? -1 : 1);
            } else if (id >= 20 && id <= 29) {
                stepSetupRow((id - 20) / 2, (id & 1) == 0 ? -1 : 1);
            } else if (id >= 30 && id <= 32) {
                int nextMode = id == 30 ? GearboxModel.MODE_AUTO_DRIVE
                        : id == 31 ? GearboxModel.MODE_AUTO_SPORT
                        : GearboxModel.MODE_MANUAL;
                selectTransmissionMode(nextMode);
            } else if (id == 40) {
                menuClick();
                absEnabled = !absEnabled;
                actions.onAbsChanged(absEnabled);
            } else if (id == 41) {
                menuClick();
                tractionControlEnabled = !tractionControlEnabled;
                actions.onTractionControlChanged(tractionControlEnabled);
            } else if (id == 42) {
                menuClick();
                stabilityControlEnabled = !stabilityControlEnabled;
                actions.onStabilityControlChanged(stabilityControlEnabled);
            }
        } else if (garageTab == GARAGE_TAB_PRESETS) {
            if (id >= 400 && id < 400 + GaragePresetCatalog.SLOTS_PER_VEHICLE * 2) {
                int rel = id - 400;
                int slot = rel / 2;
                boolean isLoad = (rel & 1) == 1;
                if (isLoad) {
                    if (garagePresets != null && garagePresets.get(vehicleType, slot) != null) {
                        menuClick();
                        actions.onPresetLoad(slot);
                    }
                } else {
                    menuClick();
                    actions.onPresetSave(slot);
                }
            }
        }
        invalidate();
        return true;
    }

    private static String presetTime(float value) {
        return value > 0f && Float.isFinite(value)
                ? Math.round(value * 10f) / 10f + "s" : "--";
    }

    private static String presetDistance(float value) {
        return value > 0f && Float.isFinite(value)
                ? Math.round(value) + "m" : "--";
    }

    private static String presetScore(float value) {
        return value >= 0f && Float.isFinite(value)
                ? String.valueOf(Math.round(value)) : "--";
    }

    private void drawHandlingMenu(UiCanvas canvas) {
        label(canvas, "HANDLING TEST AREA", 92f, 235f, 66f, WHITE,
                faceNarrow, UiCanvas.ALIGN_LEFT);
        label(canvas, "Measured runs on dedicated asphalt. Use the same car tune to compare setups.",
                96f, 273f, 23f, MUTED, face, UiCanvas.ALIGN_LEFT);
        String[] names = { "DRAG STRIP", "SKIDPAD", "SLALOM" };
        String[] descriptions = {
                "Straight acceleration to 100 and 200 km/h, then brake to a stop.",
                "Circle at the grip limit and measure sustained control.",
                "Thread nine marked gates without crossing the wrong side."
        };
        for (int mode = 0; mode < 3; mode++) {
            float top = 315f + mode * 188f;
            boolean selected = selectedHandlingMode == mode;
            round(canvas, 95f, top, 1130f, top + 165f, 25f,
                    selected ? UiCanvas.argb(210, 20, 85, 93) : PANEL_SOFT);
            strokeRound(canvas, 95f, top, 1130f, top + 165f, 25f,
                    selected ? CYAN : UiCanvas.argb(80, 91, 139, 148), selected ? 3f : 1f);
            label(canvas, names[mode], 145f, top + 62f, 32f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, descriptions[mode], 145f, top + 113f, 21f,
                    selected ? CYAN : MUTED, face, UiCanvas.ALIGN_LEFT);
        }
        float panelLeft = Math.max(1210f, canvasWidth - 1160f);
        round(canvas, panelLeft, 315f, canvasWidth - 95f, 856f, 30f, PANEL_SOFT);
        label(canvas, "PROVING GROUND", panelLeft + 55f, 395f, 35f,
                WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, names[selectedHandlingMode], panelLeft + 55f, 477f,
                30f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "Live HUD: time, speed, tire slip and ESC intervention.",
                panelLeft + 55f, 535f, 23f, WHITE, face, UiCanvas.ALIGN_LEFT);
        label(canvas, "Results are saved to the active garage preset.",
                panelLeft + 55f, 578f, 23f, MUTED, face, UiCanvas.ALIGN_LEFT);
        pill(canvas, panelLeft + 55f, 715f, canvasWidth - 150f, 815f,
                "START TEST", true);
        pill(canvas, 90f, canvasHeight - 130f, 355f, canvasHeight - 49f,
                "BACK", false);
    }

    private void drawSetupRow(UiCanvas canvas, float top, float height, String title,
                              String subtitle, String value,
                              boolean canDecrease, boolean canIncrease) {
        round(canvas, DOCK_CONTENT_L, top, DOCK_CONTENT_R, top + height, 15f, PANEL);
        label(canvas, title, 78f, top + height * 0.38f, 20.5f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, subtitle, 78f, top + height * 0.72f, 14.5f, MUTED,
                face, UiCanvas.ALIGN_LEFT);
        label(canvas, value, 690f, top + height * 0.58f, 21f, CYAN,
                faceBold, UiCanvas.ALIGN_RIGHT);
        float pad = height >= 86f ? 14f : height >= 78f ? 12f : 9f;
        pill(canvas, 712f, top + pad, 804f, top + height - pad, "−", canDecrease);
        pill(canvas, 818f, top + pad, 910f, top + height - pad, "+", canIncrease);
    }

    private void drawMap(UiCanvas canvas) {
        boolean inDrive = mapReturnScreen != Screen.MAIN;
        boolean circuit = RoadNetwork.isCircuitMap();
        MapSpawn[] spawns = activeSpawns();
        selectedMapSpawn = Math.max(0, Math.min(spawns.length - 1, selectedMapSpawn));
        RouteNavigator route = circuit ? null : navigator;
        boolean hasRoute = route != null && route.hasRoute();
        String activeRouteName = hasRoute ? route.destinationName() : null;

        label(canvas, circuit ? "NÜRBURGRING GP" : (inDrive ? "MAP & NAVIGATION" : "MAP SELECTION"),
                92f, 245f, 62f, WHITE, faceNarrow, UiCanvas.ALIGN_LEFT);

        // World Selector tabs in top-right header
        float tabR = canvasWidth - 90f;
        float tabW = 340f;
        float tabGap = 16f;
        float ngpTabL = tabR - tabW;
        float ivTabL = ngpTabL - tabGap - tabW;
        drawWorldTab(canvas, ivTabL, 186f, ivTabL + tabW, 260f,
                "IMPACT VALLEY", "OPEN WORLD", !circuit);
        drawWorldTab(canvas, ngpTabL, 186f, tabR, 260f,
                "NÜRBURGRING GP", "5.15 KM CIRCUIT", circuit);

        round(canvas, 90f, 290f, canvasWidth - 90f, 922f, 34f, PANEL_SOFT);
        float mapX = 150f;
        float mapY = 345f;
        float mapW = Math.min(1100f, canvasWidth * .47f);
        float mapH = 510f;
        round(canvas, mapX, mapY, mapX + mapW, mapY + mapH, 28f,
                circuit ? UiCanvas.rgb(24, 54, 48) : UiCanvas.rgb(32, 67, 65));
        canvas.save();
        canvas.clipRect(mapX + 8f, mapY + 8f, mapX + mapW - 8f,
                mapY + mapH - 8f);

        float carX, carZ, carYaw;
        synchronized (simulation) {
            carX = simulation.car.x;
            carZ = simulation.car.z;
            carYaw = simulation.car.yaw;
        }

        if (circuit) {
            // Draw Nürburgring GP closed circuit silhouette, pit lane & S/F marker
            int segs = NurburgringGpTrack.segmentCount();
            for (int i = 0; i < segs; i += 2) {
                int j = (i + 2) % segs;
                float x0 = ngpMapScreenX(NurburgringGpTrack.segmentX(i), mapX, mapW);
                float y0 = ngpMapScreenY(NurburgringGpTrack.segmentZ(i), mapY, mapH);
                float x1 = ngpMapScreenX(NurburgringGpTrack.segmentX(j), mapX, mapW);
                float y1 = ngpMapScreenY(NurburgringGpTrack.segmentZ(j), mapY, mapH);
                line(canvas, x0, y0, x1, y1, UiCanvas.rgb(19, 34, 34), 17f);
            }
            for (int i = 0; i < segs; i += 2) {
                int j = (i + 2) % segs;
                float x0 = ngpMapScreenX(NurburgringGpTrack.segmentX(i), mapX, mapW);
                float y0 = ngpMapScreenY(NurburgringGpTrack.segmentZ(i), mapY, mapH);
                float x1 = ngpMapScreenX(NurburgringGpTrack.segmentX(j), mapX, mapW);
                float y1 = ngpMapScreenY(NurburgringGpTrack.segmentZ(j), mapY, mapH);
                int segCol = NurburgringGpTrack.segmentDistance(i) < NurburgringGpTrack.SECTOR_1_END
                        ? UiCanvas.rgb(92, 118, 128)
                        : (NurburgringGpTrack.segmentDistance(i) < NurburgringGpTrack.SECTOR_2_END
                        ? UiCanvas.rgb(104, 130, 122) : UiCanvas.rgb(112, 116, 132));
                line(canvas, x0, y0, x1, y1, segCol, 10.5f);
            }
            // Pit lane
            int pitCount = NurburgringGpTrack.pitPointCount();
            for (int i = 0; i < pitCount - 1; i++) {
                float x0 = ngpMapScreenX(NurburgringGpTrack.pitPointX(i), mapX, mapW);
                float y0 = ngpMapScreenY(NurburgringGpTrack.pitPointZ(i), mapY, mapH);
                float x1 = ngpMapScreenX(NurburgringGpTrack.pitPointX(i + 1), mapX, mapW);
                float y1 = ngpMapScreenY(NurburgringGpTrack.pitPointZ(i + 1), mapY, mapH);
                line(canvas, x0, y0, x1, y1, UiCanvas.rgb(176, 194, 198), 4.5f);
            }
            // Start / Finish line tick
            float sfX = ngpMapScreenX(0f, mapX, mapW);
            float sfY = ngpMapScreenY(0f, mapY, mapH);
            line(canvas, sfX - 13f, sfY, sfX + 13f, sfY, RED, 5f);
            line(canvas, sfX - 13f, sfY - 4f, sfX + 13f, sfY - 4f, WHITE, 2.5f);

            // Active AI traffic & multiplayer drivers on the circuit overview
            for (int i = 0; i < trafficMapCoordinates.length / 2; i++) {
                float txCoord = trafficMapCoordinates[i * 2];
                if (Float.isNaN(txCoord)) continue;
                float tzCoord = trafficMapCoordinates[i * 2 + 1];
                circle(canvas, ngpMapScreenX(txCoord, mapX, mapW),
                        ngpMapScreenY(tzCoord, mapY, mapH), 6f, ORANGE);
            }
            for (int i = 0; i < remoteActive.length; i++) {
                if (!remoteActive[i]) continue;
                circle(canvas, ngpMapScreenX(remoteMapCoordinates[i * 3], mapX, mapW),
                        ngpMapScreenY(remoteMapCoordinates[i * 3 + 2], mapY, mapH), 8f, LIME);
            }
        } else {
            // The long highway is analytic; every branch below uses the same indexed
            // centerline points as RoadNetwork and the 3D world renderer.
            float highwayX = mapScreenX(0f, mapX, mapW);
            line(canvas, highwayX, mapY, highwayX, mapY + mapH,
                    UiCanvas.rgb(31, 46, 49), 53f);
            line(canvas, highwayX, mapY, highwayX, mapY + mapH,
                    UiCanvas.rgb(65, 80, 84), 44f);
            for (float z = -900f; z < 1800f; z += 70f) {
                float y0 = mapScreenY(z, mapY, mapH);
                float y1 = mapScreenY(z + 30f, mapY, mapH);
                line(canvas, highwayX - 10f, y0, highwayX - 10f, y1,
                        UiCanvas.argb(155, 229, 234, 230), 2f);
                line(canvas, highwayX + 10f, y0, highwayX + 10f, y1,
                        UiCanvas.argb(155, 229, 234, 230), 2f);
            }
            line(canvas, highwayX, mapY, highwayX, mapY + mapH, ORANGE, 2.5f);
            float lotLeft = mapScreenX(RoadNetwork.REST_X - RoadNetwork.REST_HALF_X,
                    mapX, mapW);
            float lotRight = mapScreenX(RoadNetwork.REST_X + RoadNetwork.REST_HALF_X,
                    mapX, mapW);
            float lotTop = mapScreenY(RoadNetwork.REST_Z + RoadNetwork.REST_HALF_Z,
                    mapY, mapH);
            float lotBottom = mapScreenY(RoadNetwork.REST_Z - RoadNetwork.REST_HALF_Z,
                    mapY, mapH);
            round(canvas, lotLeft, lotTop, lotRight, lotBottom, 7f,
                    UiCanvas.rgb(81, 91, 91));
            for (CityDistrict.Block block : CityDistrict.BLOCKS) {
                float bx0 = mapScreenX(block.minX, mapX, mapW);
                float bx1 = mapScreenX(block.maxX, mapX, mapW);
                float by0 = mapScreenY(block.maxZ, mapY, mapH);
                float by1 = mapScreenY(block.minZ, mapY, mapH);
                round(canvas, bx0, by0, bx1, by1, 3f,
                        block.plaza ? UiCanvas.rgb(47, 94, 72) : UiCanvas.rgb(55, 76, 82));
            }
            for (int road = 0; road < RoadNetwork.routeCount(); road++) {
                if (RoadNetwork.routeKind(road) != RoadNetwork.COUNTY_BRIDGE)
                    drawOverviewRoute(canvas, road, mapX, mapY, mapW, mapH);
            }
            // County Road crosses on a separate raised deck and reads above the highway.
            for (int road = 0; road < RoadNetwork.routeCount(); road++) {
                if (RoadNetwork.routeKind(road) == RoadNetwork.COUNTY_BRIDGE)
                    drawOverviewRoute(canvas, road, mapX, mapY, mapW, mapH);
            }

            // Draw active navigation path on the overview map
            synchronized (simulation) {
                if (hasRoute) {
                    int wpCount = route.waypointCount();
                    int startWp = route.nextWaypointIndex();
                    float prevX = mapScreenX(route.routeStartX(), mapX, mapW);
                    float prevY = mapScreenY(route.routeStartZ(), mapY, mapH);
                    for (int i = startWp; i < wpCount; i++) {
                        float wx = mapScreenX(route.waypointX(i), mapX, mapW);
                        float wy = mapScreenY(route.waypointZ(i), mapY, mapH);
                        line(canvas, prevX, prevY, wx, wy, UiCanvas.argb(120, 45, 216, 222), 11f);
                        line(canvas, prevX, prevY, wx, wy, CYAN, 5f);
                        prevX = wx;
                        prevY = wy;
                    }
                    float destX = mapScreenX(route.destinationX(), mapX, mapW);
                    float destY = mapScreenY(route.destinationZ(), mapY, mapH);
                    if (wpCount > 0 && Math.hypot(
                            route.waypointX(wpCount - 1) - route.destinationX(),
                            route.waypointZ(wpCount - 1) - route.destinationZ()) <= 28f) {
                        line(canvas, prevX, prevY, destX, destY, CYAN, 5f);
                    }
                    circleStroke(canvas, destX, destY, 27f, ORANGE, 3.5f);
                }
            }
        }

        for (int i = 0; i < spawns.length; i++) {
            MapSpawn spawn = spawns[i];
            float markerX = circuit ? ngpMapScreenX(spawn.x, mapX, mapW) : mapScreenX(spawn.x, mapX, mapW);
            float markerY = circuit ? ngpMapScreenY(spawn.z, mapY, mapH) : mapScreenY(spawn.z, mapY, mapH);
            boolean selected = i == selectedMapSpawn;
            boolean isGoal = activeRouteName != null && activeRouteName.equals(spawn.name);
            int fillColor = selected ? CYAN : isGoal ? ORANGE : UiCanvas.rgb(228, 244, 244);
            int ringColor = isGoal ? ORANGE : selected ? WHITE : UiCanvas.argb(160, 8, 26, 31);
            circle(canvas, markerX, markerY, selected ? 19f : 15f, fillColor);
            circleStroke(canvas, markerX, markerY, selected ? 24f : 19f,
                    ringColor, selected || isGoal ? 3f : 2.5f);
            label(canvas, String.valueOf(i + 1), markerX, markerY + 6.5f,
                    19f, UiCanvas.rgb(6, 30, 38), faceBold, UiCanvas.ALIGN_CENTER);
        }

        // Live player vehicle marker with heading arrow (clamped inside map frame if far out)
        if (inDrive) {
            float rawCarX = circuit ? ngpMapScreenX(carX, mapX, mapW) : mapScreenX(carX, mapX, mapW);
            float rawCarY = circuit ? ngpMapScreenY(carZ, mapY, mapH) : mapScreenY(carZ, mapY, mapH);
            float drawCarX = clamp(rawCarX, mapX + 24f, mapX + mapW - 24f);
            float drawCarY = clamp(rawCarY, mapY + 24f, mapY + mapH - 24f);
            float dirX = (float) Math.sin(carYaw);
            float dirY = circuit ? -(float) Math.cos(carYaw) : (float) Math.cos(carYaw);
            float perpX = -dirY;
            float perpY = dirX;
            circle(canvas, drawCarX, drawCarY, 17f, UiCanvas.argb(185, 6, 23, 31));
            circle(canvas, drawCarX, drawCarY, 12.5f, LIME);
            circleStroke(canvas, drawCarX, drawCarY, 17f, LIME, 2.5f);
            float tipX = drawCarX + dirX * 22f;
            float tipY = drawCarY + dirY * 22f;
            line(canvas, drawCarX, drawCarY, tipX, tipY, WHITE, 4f);
            line(canvas, tipX - dirX * 8f + perpX * 6.5f, tipY - dirY * 8f + perpY * 6.5f,
                    tipX, tipY, WHITE, 3.2f);
            line(canvas, tipX - dirX * 8f - perpX * 6.5f, tipY - dirY * 8f - perpY * 6.5f,
                    tipX, tipY, WHITE, 3.2f);
        }

        canvas.restore();
        label(canvas, "N \u2191", mapX + mapW - 50f, mapY + 42f, 22f,
                WHITE, faceBold, UiCanvas.ALIGN_CENTER);
        if (circuit) {
            label(canvas, "START / FINISH", ngpMapScreenX(0f, mapX, mapW) + 54f,
                    ngpMapScreenY(25f, mapY, mapH), 16f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "MERCEDES ARENA", ngpMapScreenX(210f * NurburgringGpTrack.SCALE_XZ, mapX, mapW),
                    ngpMapScreenY(-615f * NurburgringGpTrack.SCALE_XZ, mapY, mapH), 16f, CYAN, faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "FORD-KURVE", ngpMapScreenX(565f * NurburgringGpTrack.SCALE_XZ, mapX, mapW),
                    ngpMapScreenY(-605f * NurburgringGpTrack.SCALE_XZ, mapY, mapH), 15.5f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "DUNLOP-KEHRE", ngpMapScreenX(755f * NurburgringGpTrack.SCALE_XZ, mapX, mapW) - 18f,
                    ngpMapScreenY(-65f * NurburgringGpTrack.SCALE_XZ, mapY, mapH), 16f, ORANGE, faceBold, UiCanvas.ALIGN_RIGHT);
            label(canvas, "SCHUMACHER-S", ngpMapScreenX(695f * NurburgringGpTrack.SCALE_XZ, mapX, mapW) - 8f,
                    ngpMapScreenY(295f * NurburgringGpTrack.SCALE_XZ, mapY, mapH), 16f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
            label(canvas, "NGK SCHIKANE", ngpMapScreenX(145f * NurburgringGpTrack.SCALE_XZ, mapX, mapW),
                    ngpMapScreenY(608f * NurburgringGpTrack.SCALE_XZ, mapY, mapH), 16f, CYAN, faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "FULL FIA GP  \u2022  5.15 KM  \u2022  15 TURNS  \u2022  CLOCKWISE  \u2022  57 M ELEVATION",
                    mapX + 18f, 887f, 17f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        } else {
            label(canvas, "CRASH LAB", mapScreenX(-45f, mapX, mapW) - 105f,
                    mapScreenY(15f, mapY, mapH) - 24f, 20f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "WEST SCENIC", mapScreenX(-175f, mapX, mapW) - 40f,
                    mapScreenY(-320f, mapY, mapH), 20f, WHITE,
                    faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "GRAVEL TRAIL", mapScreenX(-65f, mapX, mapW) - 80f,
                    mapScreenY(-215f, mapY, mapH), 18f, ORANGE,
                    faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "REST AREA", mapScreenX(RoadNetwork.REST_X, mapX, mapW),
                    mapScreenY(RoadNetwork.REST_Z, mapY, mapH) - 37f, 18f,
                    WHITE, faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "EAST SERVICE", mapScreenX(145f, mapX, mapW) + 62f,
                    mapScreenY(-365f, mapY, mapH), 18f, WHITE,
                    faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "COUNTY BRIDGE", mapScreenX(-175f, mapX, mapW),
                    mapScreenY(RoadNetwork.BRIDGE_Z, mapY, mapH) - 19f,
                    19f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "NORTH FRONTAGE", mapScreenX(145f, mapX, mapW) - 20f,
                    mapScreenY(1100f, mapY, mapH) - 28f, 18f, WHITE,
                    faceBold, UiCanvas.ALIGN_RIGHT);
            label(canvas, "DOWNTOWN CITY", mapScreenX(-162f, mapX, mapW),
                    mapScreenY(915f, mapY, mapH), 19f, CYAN,
                    faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, inDrive
                            ? "GREEN ARROW: YOUR CAR  \u2022  CYAN LINE: ROUTE  \u2022  TAP A NUMBER TO SELECT"
                            : "ROUTE OVERVIEW  \u2022  SELECT A NUMBER OR A START BELOW",
                    mapX + 18f, 887f, 17.5f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        }
        float tx = mapX + mapW + 90f;
        float right = canvasWidth - 150f;
        label(canvas, circuit ? "TRACK SPAWNS" : (inDrive ? "NAVIGATE OR SPAWN" : "CHOOSE A START"),
                tx, 399f, 38f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        if (circuit) {
            String bestText;
            synchronized (simulation) {
                float best = simulation.lapTimer.bestLapForVehicle(vehicleType);
                bestText = Float.isFinite(best)
                        ? "BEST LAP (" + VEHICLE_NAMES[vehicleType] + "): " + LapTimer.formatTime(best)
                        : "NO RECORDED BEST LAP YET  \u2022  OPEN PAUSE > TRAFFIC FOR TRACK DAY AI";
            }
            label(canvas, bestText, tx, 431f, 19f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        } else {
            label(canvas, inDrive
                            ? "Select a location to set GPS navigation or spawn there"
                            : "Downtown city grid, highway, frontage loop and scenic roads",
                    tx, 431f, 20f, MUTED, face, UiCanvas.ALIGN_LEFT);
        }
        float rowStep = circuit ? 55f : 44f;
        float rowH = circuit ? 50f : 41f;
        for (int i = 0; i < spawns.length; i++) {
            MapSpawn spawn = spawns[i];
            float top = 444f + i * rowStep;
            boolean selected = i == selectedMapSpawn;
            boolean isGoal = activeRouteName != null && activeRouteName.equals(spawn.name);
            round(canvas, tx, top, right, top + rowH, 11f,
                    selected ? UiCanvas.argb(222, 23, 84, 90) : PANEL);
            if (selected) strokeRound(canvas, tx, top, right, top + rowH,
                    11f, CYAN, 2.5f);
            else if (isGoal) strokeRound(canvas, tx, top, right, top + rowH,
                    11f, ORANGE, 2f);
            label(canvas, String.valueOf(i + 1) + "  " + spawn.name,
                    tx + 20f, top + (circuit ? 22f : 19f), 19f,
                    selected ? CYAN : isGoal ? ORANGE : WHITE, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, spawn.description, tx + 20f, top + (circuit ? 42f : 36f), 15f,
                    MUTED, face, UiCanvas.ALIGN_LEFT);
            if (isGoal) {
                label(canvas, "ACTIVE ROUTE", right - 18f, top + 24f, 14f,
                        ORANGE, faceBold, UiCanvas.ALIGN_RIGHT);
            }
        }
        if (inDrive && !circuit) {
            float midX = (tx + right) * 0.5f;
            pill(canvas, tx, 807f, midX - 10f, 887f, "START NAVIGATION", true);
            pill(canvas, midX + 10f, 807f, right, 887f, "SPAWN HERE", false);
        } else {
            pill(canvas, tx, 807f, right, 887f,
                    circuit ? "DRIVE NÜRBURGRING GP" : "DRIVE FROM SELECTED START", true);
        }
        pill(canvas, 90f, canvasHeight - 130f, 355f, canvasHeight - 49f, "BACK", false);
        if (!circuit && (inDrive || hasRoute)) {
            float clrL = 390f, clrR = 735f;
            float clrT = canvasHeight - 130f, clrB = canvasHeight - 49f;
            round(canvas, clrL, clrT, clrR, clrB, 21f,
                    hasRoute ? UiCanvas.argb(220, 68, 42, 18) : UiCanvas.argb(140, 16, 30, 36));
            strokeRound(canvas, clrL, clrT, clrR, clrB, 21f,
                    hasRoute ? ORANGE : UiCanvas.argb(80, 98, 143, 153), 2f);
            label(canvas, "CLEAR ROUTE", (clrL + clrR) * 0.5f, (clrT + clrB) * 0.5f + 10f,
                    25f, hasRoute ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
            if (hasRoute) {
                label(canvas, "NAVIGATING TO " + activeRouteName + "  \u2022  "
                                + formatRouteDistance(route.distanceRemainingMetres()),
                        770f, (clrT + clrB) * 0.5f + 9f, 22f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
            }
        }
    }

    private void drawWorldTab(UiCanvas canvas, float l, float t, float r, float b,
                              String title, String subtitle, boolean active) {
        round(canvas, l, t, r, b, 18f, active ? UiCanvas.argb(232, 18, 86, 94) : PANEL);
        strokeRound(canvas, l, t, r, b, 18f,
                active ? CYAN : UiCanvas.argb(90, 91, 139, 148), active ? 3f : 1.8f);
        label(canvas, title, (l + r) * 0.5f, t + 33f, 23f,
                active ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
        label(canvas, subtitle, (l + r) * 0.5f, t + 58f, 15f,
                active ? CYAN : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private static float ngpMapScreenX(float worldX, float mapX, float mapW) {
        float spanX = NurburgringGpTrack.MAX_X - NurburgringGpTrack.MIN_X;
        float pad = 42f;
        float u = (worldX - NurburgringGpTrack.MIN_X) / Math.max(1f, spanX);
        return mapX + pad + u * (mapW - pad * 2f);
    }

    private static float ngpMapScreenY(float worldZ, float mapY, float mapH) {
        float spanZ = NurburgringGpTrack.MAX_Z - NurburgringGpTrack.MIN_Z;
        float pad = 34f;
        float v = (worldZ - NurburgringGpTrack.MIN_Z) / Math.max(1f, spanZ);
        return mapY + pad + v * (mapH - pad * 2f);
    }

    private void drawChallengeMenu(UiCanvas canvas) {
        label(canvas, "PROVING GROUND", 92f, 245f, 68f, WHITE,
                faceNarrow, UiCanvas.ALIGN_LEFT);
        label(canvas, "Repeatable runs use live vehicle physics, traffic and damage",
                96f, 282f, 23f, MUTED, face, UiCanvas.ALIGN_LEFT);
        float listRight = Math.min(canvasWidth * .53f, 1260f);
        for (int i = 0; i < CrashChallenges.count(); i++) {
            CrashChallenges.Challenge challenge = CrashChallenges.challenge(i);
            float top = 310f + i * 81f;
            boolean selected = i == selectedChallenge;
            round(canvas, 90f, top, listRight, top + 72f, 17f,
                    selected ? UiCanvas.argb(226, 22, 79, 85) : PANEL_SOFT);
            if (selected) strokeRound(canvas, 90f, top, listRight,
                    top + 72f, 17f, CYAN, 2.8f);
            label(canvas, String.valueOf(i + 1), 126f, top + 44f, 29f,
                    selected ? CYAN : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, challenge.name, 169f, top + 37f, 28f,
                    WHITE, faceBold, UiCanvas.ALIGN_LEFT);
            float best = challenges == null ? 0f : challenges.bestScore(i);
            label(canvas, best > 0f ? "BEST " + Math.round(best) : "NEW",
                    listRight - 25f, top + 43f, 20f,
                    best > 0f ? ORANGE : MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
        }
        CrashChallenges.Challenge chosen = CrashChallenges.challenge(selectedChallenge);
        float rightX = listRight + 32f;
        float rightR = canvasWidth - 90f;
        round(canvas, rightX, 310f, rightR, 879f, 28f, PANEL_SOFT);
        label(canvas, "TEST " + (selectedChallenge + 1) + " / "
                        + CrashChallenges.count(), rightX + 40f, 375f, 23f,
                CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, chosen.name, rightX + 40f, 437f, 42f,
                WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, chosen.objective, rightX + 40f, 492f, 25f,
                MUTED, face, UiCanvas.ALIGN_LEFT);
        fill(canvas, rightX + 40f, 525f, rightR - 40f, 527f,
                UiCanvas.argb(95, 144, 171, 181));
        label(canvas, "START POINT", rightX + 40f, 574f, 19f,
                MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        String location = selectedChallenge == CrashChallenges.BRIDGE_RUN
                ? "COUNTY BRIDGE WEST" : selectedChallenge == CrashChallenges.TRAIL_RUN
                ? "GRAVEL TRAIL" : selectedChallenge == CrashChallenges.REST_PARKING
                ? "REST AREA" : selectedChallenge == CrashChallenges.HIGHWAY_SPRINT
                || selectedChallenge == CrashChallenges.BRAKING_TEST
                ? "SOUTH HIGHWAY" : "CRASH FACILITY";
        label(canvas, location, rightX + 40f, 610f, 27f,
                WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "TIME LIMIT", rightX + 40f, 664f, 19f,
                MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, Math.round(chosen.timeLimit) + " SECONDS", rightX + 40f,
                700f, 27f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        float bestScore = challenges == null ? 0f
                : challenges.bestScore(selectedChallenge);
        label(canvas, bestScore > 0f ? "PERSONAL BEST  " + Math.round(bestScore)
                        + " / 100" : "NO COMPLETED RUN YET",
                rightX + 40f, 754f, 22f,
                bestScore > 0f ? ORANGE : MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        pill(canvas, rightX + 40f, 784f, rightR - 40f, 858f,
                "START SELECTED TEST", true);
        pill(canvas, 90f, canvasHeight - 130f, 355f,
                canvasHeight - 49f, "BACK", false);
    }

    private void drawOverviewRoute(UiCanvas canvas, int route,
                                   float mapX, float mapY, float mapW, float mapH) {
        int kind = RoadNetwork.routeKind(route);
        int roadColor = RoadNetwork.routeSurface(route) == RoadNetwork.SURFACE_GRAVEL
                ? UiCanvas.rgb(157, 128, 86) : kind == RoadNetwork.COUNTY_BRIDGE
                ? UiCanvas.rgb(128, 159, 165) : UiCanvas.rgb(76, 93, 97);
        float width = Math.max(7f, RoadNetwork.routeHalfWidth(route) * 2f);
        for (int point = 0; point + 1 < RoadNetwork.routePointCount(route); point++) {
            float x0 = mapScreenX(RoadNetwork.routePointX(route, point), mapX, mapW);
            float y0 = mapScreenY(RoadNetwork.routePointZ(route, point), mapY, mapH);
            float x1 = mapScreenX(RoadNetwork.routePointX(route, point + 1), mapX, mapW);
            float y1 = mapScreenY(RoadNetwork.routePointZ(route, point + 1), mapY, mapH);
            line(canvas, x0, y0, x1, y1, UiCanvas.rgb(31, 46, 49), width + 4f);
            line(canvas, x0, y0, x1, y1, roadColor, width);
        }
    }

    private float mapScreenX(float worldX, float mapX, float mapW) {
        return mapX + mapW * .46f + worldX * mapW / 600f;
    }

    private float mapScreenY(float worldZ, float mapY, float mapH) {
        return mapY + (1800f - worldZ) * mapH / 2700f;
    }

    private void drawSettings(UiCanvas canvas) {
        label(canvas, "SETTINGS", 92f, 236f, 62f, WHITE, faceNarrow,
                UiCanvas.ALIGN_LEFT);
        label(canvas, "Configure graphics, controls, gamepad and audio preferences.",
                95f, 268f, 21f, MUTED, face, UiCanvas.ALIGN_LEFT);

        // Left category sidebar
        float sideL = 90f, sideR = 540f, topY = 286f, botY = 932f;
        round(canvas, sideL, topY, sideR, botY, 28f, PANEL_SOFT);
        strokeRound(canvas, sideL, topY, sideR, botY, 28f,
                UiCanvas.argb(85, 45, 216, 222), 1.5f);
        label(canvas, "CATEGORIES", 124f, 338f, 19f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);

        String[] tabTitles = { "GRAPHICS", "CAMERA", "CONTROLS", "KEYBINDS", "AUDIO" };
        String[] tabSubs = {
                "QUALITY, MIRROR & WIPERS",
                "ORBIT, FOV & FOLLOW RIG",
                "STEERING MODES, GAMEPAD & INPUT",
                "KEYBOARD & GAMEPAD KEYS",
                "VOLUME, MUSIC & EFFECTS"
        };
        for (int i = 0; i < tabTitles.length; i++) {
            float t = 356f + i * 108f;
            float b = t + 96f;
            boolean active = settingsCategory == i;
            round(canvas, 114f, t, 516f, b, 18f,
                    active ? UiCanvas.argb(226, 20, 88, 96) : PANEL);
            strokeRound(canvas, 114f, t, 516f, b, 18f,
                    active ? CYAN : UiCanvas.argb(85, 91, 139, 148), active ? 2.5f : 1.5f);
            if (active) {
                fill(canvas, 115f, t + 16f, 121f, b - 16f, CYAN);
            }
            label(canvas, tabTitles[i], 144f, t + 45f, 27f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, tabSubs[i], 144f, t + 75f, 15.5f,
                    active ? CYAN : MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        }

        // Right detail panel
        float panelL = 580f, panelR = canvasWidth - 90f;
        round(canvas, panelL, topY, panelR, botY, 28f, PANEL_SOFT);
        strokeRound(canvas, panelL, topY, panelR, botY, 28f,
                UiCanvas.argb(85, 45, 216, 222), 1.5f);
        label(canvas, tabTitles[settingsCategory], panelL + 46f, 352f, 34f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        String badge = settingsCategory == SETTINGS_TAB_GRAPHICS ? "DISPLAY & VISUALS"
                : settingsCategory == SETTINGS_TAB_CAMERA ? "ORBIT, FOV & FOLLOW"
                : settingsCategory == SETTINGS_TAB_CONTROLS ? "DRIVING INPUT"
                : settingsCategory == SETTINGS_TAB_KEYBINDS
                ? (capturingAction >= 0
                ? (capturingGamepad ? "PRESS ANY GAMEPAD BUTTON..." : "PRESS ANY KEYBOARD KEY...")
                : "CLICK A BINDING TO REMAP")
                : "SOUND MIX";
        int badgeColor = settingsCategory == SETTINGS_TAB_KEYBINDS && capturingAction >= 0 ? ORANGE : CYAN;
        label(canvas, badge, panelR - 46f, 350f, 19f, badgeColor,
                faceBold, UiCanvas.ALIGN_RIGHT);
        fill(canvas, panelL + 46f, 374f, panelR - 46f, 376f,
                UiCanvas.argb(95, 144, 171, 181));

        float cardL = panelL + 40f;
        float cardR = panelR - 40f;

        if (settingsCategory == SETTINGS_TAB_GRAPHICS) {
            float y0 = GFX_ROW_TOP;
            drawCompactSettingCard(canvas, cardL, y0, cardR, y0 + 58f,
                    "QUALITY PRESET",
                    graphicsSettings.isCustom()
                            ? "Custom mix — pick a preset to reset all"
                            : "Sets all graphics options below");
            compactOptionRow(canvas, SETTINGS_CTRL_X, y0 + 8f,
                    GraphicsSettings.THREE_LEVEL_LABELS, graphicsSettings.matchingPreset());

            float y1 = GFX_ROW_TOP + GFX_ROW_STEP;
            drawCompactSettingCard(canvas, cardL, y1, cardR, y1 + 58f,
                    "VIEW DISTANCE", "Fog, terrain horizon, traffic & buildings");
            compactOptionRow(canvas, SETTINGS_CTRL_X, y1 + 8f,
                    GraphicsSettings.VIEW_DISTANCE_LABELS, graphicsSettings.viewDistance);

            float y2 = GFX_ROW_TOP + GFX_ROW_STEP * 2f;
            drawCompactSettingCard(canvas, cardL, y2, cardR, y2 + 58f,
                    "TERRAIN DETAIL", "Ground mesh density & road surface wear");
            compactOptionRow(canvas, SETTINGS_CTRL_X, y2 + 8f,
                    GraphicsSettings.THREE_LEVEL_LABELS, graphicsSettings.terrainDetail);

            float y3 = GFX_ROW_TOP + GFX_ROW_STEP * 3f;
            drawCompactSettingCard(canvas, cardL, y3, cardR, y3 + 58f,
                    "WORLD SCENERY", "Trees, street lamps, gantries & props");
            compactOptionRow(canvas, SETTINGS_CTRL_X, y3 + 8f,
                    GraphicsSettings.THREE_LEVEL_LABELS, graphicsSettings.worldScenery);

            float y4 = GFX_ROW_TOP + GFX_ROW_STEP * 4f;
            drawCompactSettingCard(canvas, cardL, y4, cardR, y4 + 58f,
                    "SKY & WEATHER FX", "Sky clouds, rain density & wheel spray");
            compactOptionRow(canvas, SETTINGS_CTRL_X, y4 + 8f,
                    GraphicsSettings.THREE_LEVEL_LABELS, graphicsSettings.skyAndWeather);

            float y5 = GFX_ROW_TOP + GFX_ROW_STEP * 5f;
            drawCompactSettingCard(canvas, cardL, y5, cardR, y5 + 58f,
                    "REAR-VIEW MIRROR", "Live 3D cockpit & virtual rear camera");
            compactOptionTwo(canvas, SETTINGS_CTRL_X, y5 + 8f, "OFF", "ON", rearViewMirrorEnabled);

            float y6 = GFX_ROW_TOP + GFX_ROW_STEP * 6f;
            drawCompactSettingCard(canvas, cardL, y6, cardR, y6 + 58f,
                    "SIDE MIRRORS", "Live 3D cockpit wing mirrors");
            compactOptionTwo(canvas, SETTINGS_CTRL_X, y6 + 8f, "OFF", "ON", sideMirrorsEnabled);

            float y7 = GFX_ROW_TOP + GFX_ROW_STEP * 7f;
            drawCompactSettingCard(canvas, cardL, y7, cardR, y7 + 58f,
                    "AUTO WIPERS", "Clears rain off the cockpit windshield");
            compactOptionTwo(canvas, SETTINGS_CTRL_X, y7 + 8f, "OFF", "ON", autoWipersEnabled);
        } else if (settingsCategory == SETTINGS_TAB_CAMERA) {
            drawCameraTab(canvas, cardL, cardR);
        } else if (settingsCategory == SETTINGS_TAB_CONTROLS) {
            drawControlsTab(canvas, cardL, cardR);
        } else if (settingsCategory == SETTINGS_TAB_KEYBINDS) {
            drawKeybindsTab(canvas, cardL, cardR);
        } else {
            drawSettingCard(canvas, cardL, 406f, cardR, 508f,
                    "MASTER VOLUME", "Engine, tires, traffic & crash volume");
            drawSlider(canvas, SETTINGS_CTRL_X, 431f, SETTINGS_SLIDER_RIGHT, volume, ORANGE);
            label(canvas, Math.round(volume * 100f) + "%",
                    SETTINGS_SLIDER_RIGHT + 45f, 466f, 25f, ORANGE, faceBold, UiCanvas.ALIGN_LEFT);

            drawSettingCard(canvas, cardL, 526f, cardR, 628f,
                    "SOUND EFFECT VOLUME", "Rain & environmental effects volume");
            drawSlider(canvas, SETTINGS_CTRL_X, 551f, SETTINGS_SLIDER_RIGHT, sfxVolume, ORANGE);
            label(canvas, Math.round(sfxVolume * 100f) + "%",
                    SETTINGS_SLIDER_RIGHT + 45f, 586f, 25f, ORANGE, faceBold, UiCanvas.ALIGN_LEFT);

            drawSettingCard(canvas, cardL, 646f, cardR, 748f,
                    "MENU MUSIC VOLUME", "Menu & garage soundtrack volume");
            drawSlider(canvas, SETTINGS_CTRL_X, 671f, SETTINGS_SLIDER_RIGHT, menuMusicVolume, ORANGE);
            label(canvas, Math.round(menuMusicVolume * 100f) + "%",
                    SETTINGS_SLIDER_RIGHT + 45f, 706f, 25f, ORANGE, faceBold, UiCanvas.ALIGN_LEFT);

            drawSettingCard(canvas, cardL, 766f, cardR, 868f,
                    "MENU CLICK SOUND", "Audio feedback on menu button taps");
            optionTwo(canvas, SETTINGS_CTRL_X, 791f, "OFF", "ON", menuClicksEnabled);
        }

        pill(canvas, 90f, canvasHeight - 130f, 355f, canvasHeight - 49f, "BACK", false);
        if (settingsCategory == SETTINGS_TAB_KEYBINDS) {
            String footerHint = capturingAction >= 0
                    ? "LISTENING FOR " + ControlBindings.actionName(capturingAction)
                            + "  \u2022  PRESS ESC OR START TO CANCEL"
                    : "CLICK ANY KEYBOARD OR GAMEPAD CELL TO REBIND  \u2022  SAVED AUTOMATICALLY";
            label(canvas, footerHint, (355f + canvasWidth - 455f) * 0.5f,
                    canvasHeight - 80f, 19f, capturingAction >= 0 ? ORANGE : MUTED,
                    faceBold, UiCanvas.ALIGN_CENTER);
            pill(canvas, canvasWidth - 455f, canvasHeight - 130f,
                    canvasWidth - 90f, canvasHeight - 49f, "RESET DEFAULTS", false);
        } else if (settingsCategory == SETTINGS_TAB_CAMERA) {
            label(canvas, "USE [ / ] OR GAMEPAD LB + D-PAD TO ADJUST FOV LIVE WHILE DRIVING",
                    (355f + canvasWidth - 455f) * 0.5f,
                    canvasHeight - 80f, 18.5f, MUTED, faceBold, UiCanvas.ALIGN_CENTER);
            pill(canvas, canvasWidth - 455f, canvasHeight - 130f,
                    canvasWidth - 90f, canvasHeight - 49f, "RESET DEFAULTS", false);
        }
    }

    private static final float CAM_ROW_TOP = 398f;
    private static final float CAM_ROW_STEP = 86f;
    private static final float CAM_ROW_H = 74f;

    private void drawCameraTab(UiCanvas canvas, float cardL, float cardR) {
        float y0 = CAM_ROW_TOP;
        float distNorm = (cameraSettings.orbitDistance - CameraSettings.MIN_ORBIT_DISTANCE)
                / (CameraSettings.MAX_ORBIT_DISTANCE - CameraSettings.MIN_ORBIT_DISTANCE);
        drawSettingCard(canvas, cardL, y0, cardR, y0 + CAM_ROW_H,
                "ORBIT DISTANCE", "Camera distance behind the vehicle");
        drawSlider(canvas, SETTINGS_CTRL_X, y0 + 13f, SETTINGS_SLIDER_RIGHT, distNorm, CYAN);
        int distTenths = Math.round(cameraSettings.orbitDistance * 10f);
        label(canvas, (distTenths / 10) + "." + (distTenths % 10) + " m",
                SETTINGS_SLIDER_RIGHT + 36f, y0 + 47f, 24f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);

        float y1 = CAM_ROW_TOP + CAM_ROW_STEP;
        float pitchNorm = (cameraSettings.orbitPitchDeg - CameraSettings.MIN_ORBIT_PITCH_DEG)
                / (CameraSettings.MAX_ORBIT_PITCH_DEG - CameraSettings.MIN_ORBIT_PITCH_DEG);
        drawSettingCard(canvas, cardL, y1, cardR, y1 + CAM_ROW_H,
                "ORBIT ANGLE", "Default vertical elevation behind the car");
        drawSlider(canvas, SETTINGS_CTRL_X, y1 + 13f, SETTINGS_SLIDER_RIGHT, pitchNorm, CYAN);
        label(canvas, Math.round(cameraSettings.orbitPitchDeg) + "\u00B0",
                SETTINGS_SLIDER_RIGHT + 36f, y1 + 47f, 24f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);

        float y2 = CAM_ROW_TOP + CAM_ROW_STEP * 2f;
        float fovNorm = (cameraSettings.fovOffsetDeg - CameraSettings.MIN_FOV_OFFSET_DEG)
                / (CameraSettings.MAX_FOV_OFFSET_DEG - CameraSettings.MIN_FOV_OFFSET_DEG);
        float effectiveFov = GameRenderer.baseFovForMode(0) + cameraSettings.fovOffsetDeg;
        drawSettingCard(canvas, cardL, y2, cardR, y2 + CAM_ROW_H,
                "FIELD OF VIEW", "Base camera FOV (applied across all views)");
        drawSlider(canvas, SETTINGS_CTRL_X, y2 + 13f, SETTINGS_SLIDER_RIGHT, fovNorm, ORANGE);
        label(canvas, Math.round(effectiveFov) + "\u00B0",
                SETTINGS_SLIDER_RIGHT + 36f, y2 + 47f, 24f, ORANGE, faceBold, UiCanvas.ALIGN_LEFT);

        float y3 = CAM_ROW_TOP + CAM_ROW_STEP * 3f;
        drawSettingCard(canvas, cardL, y3, cardR, y3 + CAM_ROW_H,
                "FOLLOW STIFFNESS", "How tightly the orbit camera tracks turns");
        drawSlider(canvas, SETTINGS_CTRL_X, y3 + 13f, SETTINGS_SLIDER_RIGHT,
                cameraSettings.followStiffness, CYAN);
        label(canvas, Math.round(cameraSettings.followStiffness * 100f) + "%",
                SETTINGS_SLIDER_RIGHT + 36f, y3 + 47f, 24f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);

        float y4 = CAM_ROW_TOP + CAM_ROW_STEP * 4f;
        float speedFovNorm = (cameraSettings.speedFovDeg - CameraSettings.MIN_SPEED_FOV_DEG)
                / (CameraSettings.MAX_SPEED_FOV_DEG - CameraSettings.MIN_SPEED_FOV_DEG);
        drawSettingCard(canvas, cardL, y4, cardR, y4 + CAM_ROW_H,
                "SPEED FOV EFFECT", "Dynamic FOV widening at high speed");
        drawSlider(canvas, SETTINGS_CTRL_X, y4 + 13f, SETTINGS_SLIDER_RIGHT, speedFovNorm, ORANGE);
        label(canvas, "+" + Math.round(cameraSettings.speedFovDeg) + "\u00B0",
                SETTINGS_SLIDER_RIGHT + 36f, y4 + 47f, 24f, ORANGE, faceBold, UiCanvas.ALIGN_LEFT);

        float y5 = CAM_ROW_TOP + CAM_ROW_STEP * 5f;
        drawSettingCard(canvas, cardL, y5, cardR, y5 + CAM_ROW_H,
                "ORBIT AUTO-CENTER", "Gently re-centers manual orbit while driving");
        optionTwo(canvas, SETTINGS_CTRL_X, y5 + 11f, "OFF", "ON", cameraSettings.autoCenter);
    }

    private static final String[] CONTROL_MODE_NAMES = {
            "BUTTONS", "WHEEL", "TILT", "SLIDER", "GAMEPAD", "KEYBOARD"
    };
    private static final String[] CONTROL_MODE_DESCRIPTIONS = {
            "On-screen steer arrows beside the pedals.",
            "Drag the on-screen steering wheel.",
            "Tilt your device to steer (iOS asks for motion access).",
            "Drag a horizontal slider to steer.",
            "",
            "Steer with A/D or arrow keys. No on-screen controls."
    };
    private static final float CTL_COMMON_SPEED_TOP = 398f;
    private static final float CTL_COMMON_SPEED_BOT = 482f;
    private static final float CTL_TAB_TOP = 504f;
    private static final float CTL_TAB_HEIGHT = 60f;
    private static final float CTL_STATUS_TOP = 578f;
    private static final float CTL_STATUS_BOT = 634f;
    private static final float CTL_ROW_TOP = 646f;
    private static final float CTL_ROW_STEP = 88f;
    private static final float CTL_CARD_HEIGHT = 76f;

    private float controlsTabLeft(int index, float cardL, float cardR) {
        float gap = 10f;
        float tabW = (cardR - cardL - gap * (CONTROL_MODE_NAMES.length - 1)) / CONTROL_MODE_NAMES.length;
        return cardL + index * (tabW + gap);
    }

    private float controlsTabRight(int index, float cardL, float cardR) {
        float gap = 10f;
        float tabW = (cardR - cardL - gap * (CONTROL_MODE_NAMES.length - 1)) / CONTROL_MODE_NAMES.length;
        return controlsTabLeft(index, cardL, cardR) + tabW;
    }

    private static float controlsRowTop(int row) {
        return CTL_ROW_TOP + row * CTL_ROW_STEP;
    }

    private void applyControlModeTab(int mode) {
        controlMode = mode;
        wheelSteer = 0f;
        sliderSteer = 0f;
        actions.onControlModeChanged(controlMode);
    }

    private void drawControlsTab(UiCanvas canvas, float cardL, float cardR) {
        // 1. Common settings at the top (applies to every steering mode)
        drawSettingCard(canvas, cardL, CTL_COMMON_SPEED_TOP, cardR, CTL_COMMON_SPEED_BOT,
                "SPEED-SENSITIVE STEERING", "Reduces max steer angle at high speed (0% = OFF)");
        drawSlider(canvas, SETTINGS_CTRL_X, CTL_COMMON_SPEED_TOP + 16f, SETTINGS_SLIDER_RIGHT,
                speedSensitiveSteering, CYAN);
        boolean speedOff = speedSensitiveSteering <= 0.005f;
        label(canvas, speedOff ? "OFF" : Math.round(speedSensitiveSteering * 100f) + "%",
                SETTINGS_SLIDER_RIGHT + 45f, CTL_COMMON_SPEED_TOP + 51f, 25f,
                speedOff ? ORANGE : CYAN, faceBold, UiCanvas.ALIGN_LEFT);

        fill(canvas, cardL, 492f, cardR, 494f, UiCanvas.argb(95, 144, 171, 181));

        // 2. Steering mode tabs (selecting a tab activates that steering mode)
        for (int i = 0; i < CONTROL_MODE_NAMES.length; i++) {
            float l = controlsTabLeft(i, cardL, cardR);
            float r = controlsTabRight(i, cardL, cardR);
            boolean active = controlMode == i;
            round(canvas, l, CTL_TAB_TOP, r, CTL_TAB_TOP + CTL_TAB_HEIGHT, 16f,
                    active ? UiCanvas.rgb(20, 103, 111) : PANEL);
            strokeRound(canvas, l, CTL_TAB_TOP, r, CTL_TAB_TOP + CTL_TAB_HEIGHT, 16f,
                    active ? CYAN : UiCanvas.argb(90, 98, 143, 153), active ? 2.5f : 1.5f);
            float textX = (l + r) * 0.5f;
            if (i == CONTROLS_GAMEPAD) {
                int dot = gamepadConnected ? LIME : active ? ORANGE : MUTED;
                circle(canvas, l + 22f, CTL_TAB_TOP + CTL_TAB_HEIGHT * 0.5f, 7f, dot);
                textX += 10f;
            }
            label(canvas, CONTROL_MODE_NAMES[i], textX, CTL_TAB_TOP + 38f, 20f,
                    active ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
        }

        // 3. Dedicated settings for the selected steering mode
        if (controlMode == CONTROLS_GAMEPAD) {
            drawGamepadControlsSection(canvas, cardL, cardR);
        } else {
            drawSettingCard(canvas, cardL, CTL_STATUS_TOP, cardR, CTL_STATUS_TOP + 92f,
                    CONTROL_MODE_NAMES[controlMode] + " STEERING",
                    CONTROL_MODE_DESCRIPTIONS[controlMode]);
            if (controlMode == CONTROLS_TILT) {
                float sensTop = 688f;
                drawSettingCard(canvas, cardL, sensTop, cardR, sensTop + 92f,
                        "TILT SENSITIVITY", "Adjusts how far you tilt to reach full steering lock");
                drawSlider(canvas, SETTINGS_CTRL_X, sensTop + 20f, SETTINGS_SLIDER_RIGHT,
                        sensitivity, CYAN);
                label(canvas, Math.round(sensitivity * 100f) + "%",
                        SETTINGS_SLIDER_RIGHT + 45f, sensTop + 55f, 25f, CYAN,
                        faceBold, UiCanvas.ALIGN_LEFT);
            }
        }
    }

    private void drawGamepadControlsSection(UiCanvas canvas, float cardL, float cardR) {
        int accent = gamepadConnected ? LIME : ORANGE;
        round(canvas, cardL, CTL_STATUS_TOP, cardR, CTL_STATUS_BOT, 16f, PANEL);
        strokeRound(canvas, cardL, CTL_STATUS_TOP, cardR, CTL_STATUS_BOT, 16f, accent, 2.2f);
        circle(canvas, cardL + 28f, (CTL_STATUS_TOP + CTL_STATUS_BOT) * 0.5f, 7f, accent);
        String statusText = gamepadConnected
                ? "CONNECTED  \u2022  " + shortGamepadName(gamepadName)
                : "NO GAMEPAD DETECTED  \u2022  CONNECT CONTROLLER & PRESS ANY BUTTON";
        label(canvas, statusText, cardL + 48f, CTL_STATUS_TOP + 35f, 19.5f, accent,
                faceBold, UiCanvas.ALIGN_LEFT);
        if (gamepadConnected) {
            int rawLsPct = Math.round(Math.abs(gamepadRawLeftX) * 100f);
            int rawRsPct = Math.round(Math.min(1f,
                    (float) Math.hypot(gamepadRawRightX, gamepadRawRightY)) * 100f);
            boolean lsActive = Math.abs(gamepadSteerPreview) > 0.005f;
            boolean rsActive = Math.hypot(gamepadOrbitPreviewX, gamepadOrbitPreviewY) > 0.005f;
            String live = "LS " + rawLsPct + "% (" + (lsActive ? "ACT" : "DEAD")
                    + ")  RS " + rawRsPct + "% (" + (rsActive ? "ACT" : "DEAD") + ")";
            label(canvas, live, cardR - 275f, CTL_STATUS_TOP + 35f, 17.5f,
                    (lsActive || rsActive) ? ORANGE : CYAN, faceBold, UiCanvas.ALIGN_RIGHT);

            round(canvas, cardR - 255f, CTL_STATUS_TOP + 8f, cardR - 14f, CTL_STATUS_BOT - 8f,
                    12f, UiCanvas.rgb(20, 103, 111));
            strokeRound(canvas, cardR - 255f, CTL_STATUS_TOP + 8f, cardR - 14f, CTL_STATUS_BOT - 8f,
                    12f, CYAN, 2f);
            label(canvas, "RECENTER STICKS", cardR - 134.5f, CTL_STATUS_TOP + 35f, 17f,
                    WHITE, faceBold, UiCanvas.ALIGN_CENTER);
        }

        float row0 = controlsRowTop(0);
        drawSettingCard(canvas, cardL, row0, cardR, row0 + CTL_CARD_HEIGHT,
                "STICK SENSITIVITY", "Left-stick steering curve & center precision");
        drawSlider(canvas, SETTINGS_CTRL_X, row0 + 12f, SETTINGS_SLIDER_RIGHT,
                sensitivity, CYAN);
        label(canvas, Math.round(sensitivity * 100f) + "%",
                SETTINGS_SLIDER_RIGHT + 45f, row0 + 47f, 25f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);

        float row1 = controlsRowTop(1);
        drawSettingCard(canvas, cardL, row1, cardR, row1 + CTL_CARD_HEIGHT,
                "LEFT STICK DEADZONE", "Ignores small left-stick center drift");
        drawSlider(canvas, SETTINGS_CTRL_X, row1 + 12f, SETTINGS_SLIDER_RIGHT,
                leftStickDeadzone / MAX_STICK_DEADZONE, CYAN);
        label(canvas, Math.round(leftStickDeadzone * 100f) + "%",
                SETTINGS_SLIDER_RIGHT + 45f, row1 + 47f, 25f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);

        float row2 = controlsRowTop(2);
        drawSettingCard(canvas, cardL, row2, cardR, row2 + CTL_CARD_HEIGHT,
                "RIGHT STICK DEADZONE", "Ignores small right-stick center drift");
        drawSlider(canvas, SETTINGS_CTRL_X, row2 + 12f, SETTINGS_SLIDER_RIGHT,
                rightStickDeadzone / MAX_STICK_DEADZONE, LIME);
        label(canvas, Math.round(rightStickDeadzone * 100f) + "%",
                SETTINGS_SLIDER_RIGHT + 45f, row2 + 47f, 25f, LIME, faceBold, UiCanvas.ALIGN_LEFT);

        label(canvas, gamepadHintSummary(true), (cardL + cardR) * 0.5f,
                controlsRowTop(3) + 10f, 15f, gamepadConnected ? WHITE : MUTED,
                faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void touchControlsTabDown(int id, float x, float y, float cardL, float cardR) {
        float cx = SETTINGS_CTRL_X;
        if (in(x, y, cx - 35f, CTL_COMMON_SPEED_TOP, SETTINGS_SLIDER_RIGHT + 35f, CTL_COMMON_SPEED_BOT)) {
            pointers.put(id, ROLE_SPEED_STEERING);
            setSpeedSteering((x - cx) / SETTINGS_SLIDER_WIDTH);
            return;
        }
        if (between(y, CTL_TAB_TOP, CTL_TAB_TOP + CTL_TAB_HEIGHT)) {
            for (int i = 0; i < CONTROL_MODE_NAMES.length; i++) {
                if (between(x, controlsTabLeft(i, cardL, cardR), controlsTabRight(i, cardL, cardR))) {
                    menuClick();
                    applyControlModeTab(i);
                    return;
                }
            }
            return;
        }
        if (controlMode == CONTROLS_GAMEPAD) {
            if (gamepadConnected && in(x, y, cardR - 255f, CTL_STATUS_TOP + 8f,
                    cardR - 14f, CTL_STATUS_BOT - 8f)) {
                menuClick();
                actions.onGamepadRecenterRequested();
                return;
            }
            float row0 = controlsRowTop(0);
            float row1 = controlsRowTop(1);
            float row2 = controlsRowTop(2);
            if (in(x, y, cx - 35f, row0, SETTINGS_SLIDER_RIGHT + 35f, row0 + CTL_CARD_HEIGHT)) {
                pointers.put(id, ROLE_SENSITIVITY);
                setSensitivity((x - cx) / SETTINGS_SLIDER_WIDTH);
            } else if (in(x, y, cx - 35f, row1, SETTINGS_SLIDER_RIGHT + 35f, row1 + CTL_CARD_HEIGHT)) {
                pointers.put(id, ROLE_LEFT_DEADZONE);
                setLeftStickDeadzone(((x - cx) / SETTINGS_SLIDER_WIDTH) * MAX_STICK_DEADZONE);
            } else if (in(x, y, cx - 35f, row2, SETTINGS_SLIDER_RIGHT + 35f, row2 + CTL_CARD_HEIGHT)) {
                pointers.put(id, ROLE_RIGHT_DEADZONE);
                setRightStickDeadzone(((x - cx) / SETTINGS_SLIDER_WIDTH) * MAX_STICK_DEADZONE);
            }
        } else if (controlMode == CONTROLS_TILT) {
            float sensTop = 688f;
            if (in(x, y, cx - 35f, sensTop, SETTINGS_SLIDER_RIGHT + 35f, sensTop + 92f)) {
                pointers.put(id, ROLE_SENSITIVITY);
                setSensitivity((x - cx) / SETTINGS_SLIDER_WIDTH);
            }
        }
    }

    private void addControlsMenuTargets(float cardL, float cardR) {
        float cx = SETTINGS_CTRL_X;
        addMenuTarget(231, cx - 22f, CTL_COMMON_SPEED_TOP + 12f, SETTINGS_SLIDER_RIGHT + 22f,
                CTL_COMMON_SPEED_BOT - 12f, 14f, false, true);
        for (int i = 0; i < CONTROL_MODE_NAMES.length; i++) {
            addMenuTarget(200 + i, controlsTabLeft(i, cardL, cardR), CTL_TAB_TOP,
                    controlsTabRight(i, cardL, cardR), CTL_TAB_TOP + CTL_TAB_HEIGHT,
                    16f, false, false);
        }
        if (controlMode == CONTROLS_GAMEPAD) {
            if (gamepadConnected) {
                addMenuTarget(240, cardR - 255f, CTL_STATUS_TOP + 8f, cardR - 14f,
                        CTL_STATUS_BOT - 8f, 12f, false, false);
            }
            float row0 = controlsRowTop(0);
            float row1 = controlsRowTop(1);
            float row2 = controlsRowTop(2);
            addMenuTarget(230, cx - 22f, row0 + 10f, SETTINGS_SLIDER_RIGHT + 22f,
                    row0 + CTL_CARD_HEIGHT - 10f, 14f, false, true);
            addMenuTarget(232, cx - 22f, row1 + 10f, SETTINGS_SLIDER_RIGHT + 22f,
                    row1 + CTL_CARD_HEIGHT - 10f, 14f, false, true);
            addMenuTarget(233, cx - 22f, row2 + 10f, SETTINGS_SLIDER_RIGHT + 22f,
                    row2 + CTL_CARD_HEIGHT - 10f, 14f, false, true);
        } else if (controlMode == CONTROLS_TILT) {
            float sensTop = 688f;
            addMenuTarget(230, cx - 22f, sensTop + 16f, SETTINGS_SLIDER_RIGHT + 22f,
                    sensTop + 76f, 14f, false, true);
        }
    }

    private void selectControlsTabTarget(int id) {
        if (id >= 200 && id < 200 + CONTROL_MODE_NAMES.length) {
            menuClick();
            applyControlModeTab(id - 200);
        } else if (id == 240 && gamepadConnected && controlMode == CONTROLS_GAMEPAD) {
            menuClick();
            actions.onGamepadRecenterRequested();
        }
    }

    private static final int KEYBIND_ROWS_PER_COL = (ControlBindings.ACTION_COUNT + 1) / 2;
    private static final float KEYBIND_ROW_STEP = 54f;
    private static final float KEYBIND_ROW_H = 48f;

    private void drawKeybindsTab(UiCanvas canvas, float cardL, float cardR) {
        float colGap = 28f;
        float colW = (cardR - cardL - colGap) * 0.5f;
        for (int col = 0; col < 2; col++) {
            float colL = cardL + col * (colW + colGap);
            float kbL = colL + colW - 404f;
            float kbR = colL + colW - 210f;
            float gpL = colL + colW - 198f;
            float gpR = colL + colW - 12f;
            label(canvas, "ACTION", colL + 20f, 404f, 16.5f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "KEYBOARD", (kbL + kbR) * 0.5f, 404f, 16.5f, CYAN, faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, "GAMEPAD", (gpL + gpR) * 0.5f, 404f, 16.5f, LIME, faceBold, UiCanvas.ALIGN_CENTER);

            for (int row = 0; row < KEYBIND_ROWS_PER_COL; row++) {
                int action = col * KEYBIND_ROWS_PER_COL + row;
                if (action >= ControlBindings.ACTION_COUNT) continue;
                float top = 412f + row * KEYBIND_ROW_STEP;
                float bot = top + KEYBIND_ROW_H;
                round(canvas, colL, top, colL + colW, bot, 13f, PANEL);
                strokeRound(canvas, colL, top, colL + colW, bot, 13f,
                        UiCanvas.argb(72, 91, 139, 148), 1.3f);
                label(canvas, ControlBindings.actionName(action), colL + 20f, top + 31f,
                        18f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);

                // Keyboard binding button
                boolean capKb = capturingAction == action && !capturingGamepad;
                String kbText = capKb ? "PRESS KEY..."
                        : controlBindings != null ? controlBindings.keyLabel(action) : "---";
                int kbFill = capKb ? UiCanvas.argb(225, 118, 66, 12) : UiCanvas.argb(200, 14, 46, 54);
                int kbStroke = capKb ? ORANGE : UiCanvas.argb(120, 45, 216, 222);
                int kbColor = capKb ? ORANGE : "---".equals(kbText) ? MUTED : WHITE;
                round(canvas, kbL, top + 5f, kbR, bot - 5f, 10f, kbFill);
                strokeRound(canvas, kbL, top + 5f, kbR, bot - 5f, 10f, kbStroke, capKb ? 2.6f : 1.5f);
                label(canvas, kbText, (kbL + kbR) * 0.5f, top + 30f, 16.5f, kbColor,
                        faceBold, UiCanvas.ALIGN_CENTER);

                // Gamepad binding button
                boolean analog = ControlBindings.isGamepadAnalogAction(action);
                boolean capGp = capturingAction == action && capturingGamepad;
                String gpText = capGp ? "PRESS BTN..."
                        : controlBindings != null ? controlBindings.gamepadLabel(action) : "---";
                int gpFill = analog ? UiCanvas.argb(120, 12, 24, 30)
                        : capGp ? UiCanvas.argb(225, 118, 66, 12)
                        : UiCanvas.argb(200, 14, 52, 42);
                int gpStroke = analog ? UiCanvas.argb(60, 91, 139, 148)
                        : capGp ? ORANGE : UiCanvas.argb(125, 82, 242, 155);
                int gpColor = analog ? MUTED : capGp ? ORANGE : "---".equals(gpText) ? MUTED : WHITE;
                round(canvas, gpL, top + 5f, gpR, bot - 5f, 10f, gpFill);
                strokeRound(canvas, gpL, top + 5f, gpR, bot - 5f, 10f, gpStroke, capGp ? 2.6f : 1.5f);
                label(canvas, gpText, (gpL + gpR) * 0.5f, top + 30f, analog ? 14.5f : 16.5f, gpColor,
                        faceBold, UiCanvas.ALIGN_CENTER);
            }
        }
    }

    private String gamepadHintSummary(boolean includePause) {
        String ign = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_IGNITION) : "L3";
        String hb = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_HANDBRAKE) : "B";
        String su = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_SHIFT_UP) : "A";
        String sd = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_SHIFT_DOWN) : "X";
        String cam = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_CAMERA) : "Y";
        String fd = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_FOV_DOWN) : "LB";
        String fu = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_FOV_UP) : "RB";
        String rst = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_RESET_CAR) : "D-LEFT";
        String rep = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_REPAIR) : "D-DOWN";
        String hrn = controlBindings != null ? controlBindings.gamepadLabel(ControlBindings.ACT_HORN) : "D-RIGHT";
        String tail = includePause ? "START: MENU" : "RS: ORBIT";
        return "LS: STEER  \u2022  " + ign + ": IGN/START  \u2022  RT/LT: GAS/BRAKE  \u2022  "
                + hb + ": HANDBRAKE  \u2022  " + su + "/" + sd + ": SHIFT  \u2022  "
                + cam + ": CAM  \u2022  " + fd + "/" + fu + ": FOV  \u2022  "
                + rst + ": RESET/REWIND  \u2022  " + hrn + ": HORN  \u2022  "
                + rep + ": REPAIR  \u2022  " + tail;
    }

    private void drawSettingCard(UiCanvas canvas, float l, float t, float r, float b,
                                 String title, String description) {
        round(canvas, l, t, r, b, 20f, PANEL);
        strokeRound(canvas, l, t, r, b, 20f, UiCanvas.argb(75, 91, 139, 148), 1.5f);
        float midY = (t + b) * 0.5f;
        label(canvas, title, l + 28f, midY - 4f, 24f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, description, l + 28f, midY + 26f, 17.5f, MUTED, face, UiCanvas.ALIGN_LEFT);
    }

    private static String shortGamepadName(String raw) {
        if (raw == null || raw.isEmpty()) return "STANDARD CONTROLLER";
        String clean = raw.replaceAll("\\s+", " ").trim();
        if (clean.length() > 48) clean = clean.substring(0, 45) + "...";
        return clean.toUpperCase();
    }

    private void drawPauseMenu(UiCanvas canvas) {
        float leftL = 90f;
        float contentW = canvasWidth - 180f;
        float leftW = Math.min(1180f, contentW * 0.54f);
        float leftR = leftL + leftW;
        float rightL = leftR + 40f;
        float rightR = canvasWidth - 90f;

        float structure;
        float engine;
        String weatherCondition;
        synchronized (simulation) {
            structure = clamp(simulation.car.structuralHealth, 0f, 1f);
            engine = clamp(simulation.car.engineHealth, 0f, 1f);
            weatherCondition = simulation.weather.conditionName();
        }
        String modeLabel = handlingSession != null ? "HANDLING TEST"
                : challenges != null && challenges.selected >= 0
                && challenges.status != CrashChallenges.IDLE
                ? CrashChallenges.challenge(challenges.selected).name : "FREE DRIVE";

        label(canvas, "MENU", 92f, 244f, 66f, WHITE, faceNarrow,
                UiCanvas.ALIGN_LEFT);
        label(canvas, VEHICLE_FULL_NAMES[vehicleType] + "  \u2022  "
                + RoadNetwork.mapName(RoadNetwork.activeMap()) + "  \u2022  " + modeLabel,
                95f, 280f, 23f, MUTED, face, UiCanvas.ALIGN_LEFT);

        // Left column: Resume CTA + grouped Vehicle & Settings navigation
        menuButton(canvas, leftL, 310f, leftR, 414f,
                "RESUME DRIVE", "RETURN TO THE ROAD", true);

        round(canvas, leftL, 442f, leftR, 965f, 28f, PANEL_SOFT);
        strokeRound(canvas, leftL, 442f, leftR, 965f, 28f,
                UiCanvas.argb(90, 45, 216, 222), 1.5f);
        label(canvas, "VEHICLE & SETTINGS", leftL + 36f, 480f, 21f, CYAN,
                faceBold, UiCanvas.ALIGN_LEFT);
        fill(canvas, leftL + 36f, 496f, leftR - 36f, 498f,
                UiCanvas.argb(95, 144, 171, 181));
        float btnL = leftL + 32f;
        float btnR = leftR - 32f;
        menuButton(canvas, btnL, 512f, btnR, 588f,
                "SETTINGS", "CONTROLS, GRAPHICS & AUDIO", false);
        menuButton(canvas, btnL, 600f, btnR, 676f,
                "HUD", "SHOW OR HIDE DRIVING PANELS", false);
        menuButton(canvas, btnL, 688f, btnR, 764f,
                "GARAGE", "VEHICLES, PAINT, PARTS & PRESETS", false);
        menuButton(canvas, btnL, 776f, btnR, 852f,
                "VEHICLE SETUP", "STANCE, TIRES, CHASSIS & ASSISTS", false);
        menuButton(canvas, btnL, 864f, btnR, 940f,
                "DAMAGE INSPECTION", "STRUCTURE, TIRES & BRAKES", false);

        // Right column top card: Live drive status summary
        round(canvas, rightL, 310f, rightR, 592f, 28f, PANEL_SOFT);
        strokeRound(canvas, rightL, 310f, rightR, 592f, 28f,
                UiCanvas.argb(90, 45, 216, 222), 1.5f);
        label(canvas, "CURRENT DRIVE", rightL + 36f, 354f, 21f, CYAN,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, VEHICLE_FULL_NAMES[vehicleType], rightR - 36f, 354f, 21f, WHITE,
                faceBold, UiCanvas.ALIGN_RIGHT);
        fill(canvas, rightL + 36f, 372f, rightR - 36f, 374f,
                UiCanvas.argb(95, 144, 171, 181));
        label(canvas, "STRUCTURE", rightL + 36f, 418f, 22f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        meter(canvas, rightL + 220f, 398f, rightR - 125f, structure,
                structure < 0.35f ? RED : CYAN);
        label(canvas, Math.round(structure * 100f) + "%", rightR - 36f, 418f, 22f,
                structure < 0.35f ? RED : WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, "ENGINE", rightL + 36f, 468f, 22f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        meter(canvas, rightL + 220f, 448f, rightR - 125f, engine,
                engine < 0.35f ? RED : CYAN);
        label(canvas, Math.round(engine * 100f) + "%", rightR - 36f, 468f, 22f,
                engine < 0.35f ? RED : WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        fill(canvas, rightL + 36f, 496f, rightR - 36f, 498f,
                UiCanvas.argb(80, 144, 171, 181));
        label(canvas, "WEATHER  " + weatherCondition, rightL + 36f, 534f, 19f,
                WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        String routeLabel = navigator != null && navigator.hasRoute()
                ? navigator.destinationName() : "NONE";
        label(canvas, "ROUTE  " + routeLabel, rightR - 36f, 534f, 19f,
                navigator != null && navigator.hasRoute() ? CYAN : MUTED,
                faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, "GEARBOX  " + (manualGearbox ? "SEQUENTIAL" : "AUTOMATIC"),
                rightL + 36f, 568f, 19f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "STEERING  " + controlModeName(controlMode),
                rightR - 36f, 568f, 19f, MUTED, faceBold, UiCanvas.ALIGN_RIGHT);

        // Right column bottom card: Switch activity or exit to Main Menu
        round(canvas, rightL, 618f, rightR, 965f, 28f, PANEL_SOFT);
        strokeRound(canvas, rightL, 618f, rightR, 965f, 28f,
                UiCanvas.argb(75, 91, 139, 148), 1.5f);
        label(canvas, "WORLD & SESSION", rightL + 36f, 662f, 21f, MUTED,
                faceBold, UiCanvas.ALIGN_LEFT);
        fill(canvas, rightL + 36f, 680f, rightR - 36f, 682f,
                UiCanvas.argb(95, 144, 171, 181));
        float rBtnL = rightL + 32f;
        float rBtnR = rightR - 32f;
        float midX = (rBtnL + rBtnR) * 0.5f;
        float thirdW = (rBtnR - rBtnL - 28f) / 3f;
        String trafficCaption;
        boolean trafficLive;
        synchronized (simulation) {
            int activeAi = simulation.activeTrafficCount();
            trafficLive = activeAi > 0;
            if (simulation.multiplayerTrafficSuppressed) {
                trafficCaption = "OFF (MP ROOM)";
            } else if (!trafficLive) {
                trafficCaption = RoadNetwork.isCircuitMap() ? "OFF \u2022 HOTLAP" : "OFF \u2022 CLEAR";
            } else {
                String modeName = RoadNetwork.isCircuitMap()
                        ? (simulation.trafficMode == Simulation.TRAFFIC_MODE_FAST ? "RACE" : "TRACK DAY")
                        : (simulation.trafficMode == Simulation.TRAFFIC_MODE_FAST ? "FAST" : "NORMAL");
                trafficCaption = activeAi + " \u2022 " + modeName;
            }
        }
        drawPauseCompactButton(canvas, rBtnL, 702f, rBtnL + thirdW, 804f,
                "MAP", "WORLD & SPAWN");
        drawPauseCompactAccentedButton(canvas, rBtnL + thirdW + 14f, 702f,
                rBtnL + thirdW * 2f + 14f, 804f,
                "TRAFFIC", trafficCaption,
                trafficLive ? LIME : CYAN,
                trafficLive ? UiCanvas.argb(205, 16, 56, 48) : PANEL,
                trafficLive ? LIME : MUTED);
        drawPauseCompactButton(canvas, rBtnL + thirdW * 2f + 28f, 702f, rBtnR, 804f,
                "CHALLENGES", "DRIVE TESTS");
        if (multiplayerAvailable) {
            String mpCaption = multiplayerConnected && !multiplayerStatusText.isEmpty()
                    ? multiplayerStatusText : "P2P ROOM & DRIVERS";
            drawPauseCompactAccentedButton(canvas, rBtnL, 828f, midX - 12f, 930f,
                    "MULTIPLAYER", mpCaption,
                    multiplayerConnected ? LIME : CYAN,
                    multiplayerConnected ? UiCanvas.argb(205, 14, 60, 50) : PANEL,
                    multiplayerConnected ? LIME : MUTED);
            drawPauseCompactAccentedButton(canvas, midX + 12f, 828f, rBtnR, 930f,
                    "MAIN MENU", "LEAVE CURRENT DRIVE",
                    ORANGE, PANEL, ORANGE);
        } else {
            round(canvas, rBtnL, 828f, rBtnR, 930f, 22f, PANEL);
            strokeRound(canvas, rBtnL, 828f, rBtnR, 930f, 22f,
                    UiCanvas.argb(140, 255, 172, 68), 2f);
            fill(canvas, rBtnL + 1f, 846f, rBtnL + 8f, 912f, ORANGE);
            label(canvas, "MAIN MENU", rBtnL + 36f, 885f, 32f, WHITE,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "LEAVE CURRENT DRIVE", rBtnR - 30f, 885f, 18f,
                    ORANGE, faceBold, UiCanvas.ALIGN_RIGHT);
        }
    }

    private void drawPauseCompactButton(UiCanvas canvas, float l, float t, float r, float b,
                                        String title, String caption) {
        drawPauseCompactAccentedButton(canvas, l, t, r, b, title, caption, CYAN, PANEL, MUTED);
    }

    private void drawPauseCompactAccentedButton(UiCanvas canvas, float l, float t, float r, float b,
                                                String title, String caption,
                                                int accent, int bg, int captionColor) {
        round(canvas, l, t, r, b, 22f, bg);
        int border = accent == ORANGE ? UiCanvas.argb(145, 255, 172, 68)
                : accent == LIME ? LIME
                : UiCanvas.argb(110, 91, 139, 148);
        strokeRound(canvas, l, t, r, b, 22f, border, 2f);
        fill(canvas, l + 1f, t + 16f, l + 7f, b - 16f, accent);
        label(canvas, title, l + 28f, t + 45f, 28f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, caption, l + 28f, t + 79f, 17f, captionColor,
                faceBold, UiCanvas.ALIGN_LEFT);
    }

    /** BeamNG-style AI Traffic spawning, density & pace control screen. */
    private void drawTrafficMenu(UiCanvas canvas) {
        boolean circuit = RoadNetwork.isCircuitMap();
        int density;
        int mode;
        int activeCount;
        boolean mpSuppressed;
        synchronized (simulation) {
            density = simulation.trafficDensity;
            mode = simulation.trafficMode;
            activeCount = simulation.activeTrafficCount();
            mpSuppressed = simulation.multiplayerTrafficSuppressed;
        }
        boolean active = activeCount > 0 && !mpSuppressed;

        label(canvas, "AI TRAFFIC", 92f, 245f, 66f, WHITE, faceNarrow, UiCanvas.ALIGN_LEFT);
        label(canvas, circuit
                        ? "NÜRBURGRING GP  \u2022  Spawn Track Day or Race Pace AI cars lapping the circuit"
                        : "IMPACT VALLEY  \u2022  Spawn, clear or tune highway & local AI traffic",
                95f, 282f, 22f, MUTED, face, UiCanvas.ALIGN_LEFT);

        float leftL = 90f;
        float leftR = Math.min(1380f, canvasWidth * 0.62f);
        float rightL = leftR + 36f;
        float rightR = canvasWidth - 90f;

        round(canvas, leftL, 312f, leftR, 916f, 30f, PANEL_SOFT);
        strokeRound(canvas, leftL, 312f, leftR, 916f, 30f,
                UiCanvas.argb(95, 45, 216, 222), 1.8f);

        // Quick action row: SPAWN / CLEAR + RESPAWN
        float btnL = leftL + 36f;
        float btnR = leftR - 36f;
        float btnMid = (btnL + btnR) * 0.5f;
        round(canvas, btnL, 350f, btnMid - 12f, 444f, 20f,
                active ? UiCanvas.argb(225, 110, 32, 30) : UiCanvas.argb(232, 16, 102, 78));
        strokeRound(canvas, btnL, 350f, btnMid - 12f, 444f, 20f,
                active ? RED : LIME, 2.5f);
        label(canvas, active ? "CLEAR ALL TRAFFIC" : "SPAWN TRAFFIC",
                (btnL + btnMid - 12f) * 0.5f, 408f, 28f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);

        round(canvas, btnMid + 12f, 350f, btnR, 444f, 20f, PANEL);
        strokeRound(canvas, btnMid + 12f, 350f, btnR, 444f, 20f, CYAN, 2.2f);
        label(canvas, "RESPAWN TRAFFIC",
                (btnMid + 12f + btnR) * 0.5f, 408f, 28f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);

        // Density selector
        label(canvas, "TRAFFIC DENSITY", btnL, 502f, 22f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        String[] dNames = { "OFF", "LIGHT", "NORMAL", "HEAVY" };
        String[] dSubs = circuit
                ? new String[]{ "SOLO HOTLAP", "4 CARS", "8 CARS", "14 CARS" }
                : new String[]{ "EMPTY ROADS", "8 CARS", "26 CARS", "26 + RACERS" };
        float dW = (btnR - btnL - 36f) / 4f;
        for (int i = 0; i < 4; i++) {
            float l = btnL + i * (dW + 12f);
            float r = l + dW;
            boolean sel = density == i && !mpSuppressed;
            round(canvas, l, 524f, r, 636f, 18f,
                    sel ? UiCanvas.argb(228, 20, 88, 96) : PANEL);
            strokeRound(canvas, l, 524f, r, 636f, 18f,
                    sel ? CYAN : UiCanvas.argb(85, 91, 139, 148), sel ? 3f : 1.6f);
            label(canvas, dNames[i], (l + r) * 0.5f, 574f, 25f,
                    sel ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
            label(canvas, dSubs[i], (l + r) * 0.5f, 610f, 16f,
                    sel ? CYAN : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
        }

        // AI Behavior Mode selector
        label(canvas, "AI DRIVING BEHAVIOR", btnL, 698f, 22f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        float mW = (btnR - btnL - 20f) * 0.5f;
        String m0Title = circuit ? "TRACK DAY" : "NORMAL TRAFFIC";
        String m0Sub = circuit
                ? "Mixed Coupes, Sedans & Pickups lapping at realistic track-day pace"
                : "Everyday highway & local drivers with standard cruising speeds";
        String m1Title = circuit ? "RACE PACE" : "FAST / RACERS";
        String m1Sub = circuit
                ? "Fast Coupes & Sedans pushing close to the racing line & late braking"
                : "Higher highway speeds and more assertive street racers";
        for (int i = 0; i < 2; i++) {
            float l = btnL + i * (mW + 20f);
            float r = l + mW;
            boolean sel = mode == i;
            round(canvas, l, 720f, r, 868f, 20f,
                    sel ? UiCanvas.argb(228, 22, 86, 94) : PANEL);
            strokeRound(canvas, l, 720f, r, 868f, 20f,
                    sel ? CYAN : UiCanvas.argb(85, 91, 139, 148), sel ? 3f : 1.6f);
            label(canvas, i == 0 ? m0Title : m1Title, l + 26f, 772f, 27f,
                    sel ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, i == 0 ? m0Sub : m1Sub, l + 26f, 816f, 16.5f,
                    sel ? CYAN : MUTED, face, UiCanvas.ALIGN_LEFT);
        }

        // Right summary card
        round(canvas, rightL, 312f, rightR, 916f, 30f, PANEL_SOFT);
        strokeRound(canvas, rightL, 312f, rightR, 916f, 30f,
                UiCanvas.argb(80, 91, 139, 148), 1.6f);
        label(canvas, "LIVE TRAFFIC STATUS", rightL + 36f, 368f, 22f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        fill(canvas, rightL + 36f, 386f, rightR - 36f, 388f, UiCanvas.argb(95, 144, 171, 181));
        label(canvas, "ACTIVE VEHICLES", rightL + 36f, 444f, 20f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, String.valueOf(activeCount), rightR - 36f, 448f, 44f,
                active ? LIME : WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, "MAP", rightL + 36f, 514f, 20f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, RoadNetwork.mapName(RoadNetwork.activeMap()), rightR - 36f, 514f, 22f,
                WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, "PACE MODE", rightL + 36f, 566f, 20f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, mode == 0 ? m0Title : m1Title, rightR - 36f, 566f, 22f,
                CYAN, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, "MODELS", rightL + 36f, 618f, 20f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "SEDAN \u2022 PICKUP \u2022 COUPE", rightR - 36f, 618f, 20f,
                WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        fill(canvas, rightL + 36f, 654f, rightR - 36f, 656f, UiCanvas.argb(80, 144, 171, 181));
        if (multiplayerConnected) {
            boolean mpGuest;
            synchronized (simulation) {
                mpGuest = simulation.multiplayerTrafficGuest;
            }
            label(canvas, mpGuest ? "HOST CONTROLS ROOM TRAFFIC" : "SYNCED ROOM AI TRAFFIC",
                    rightL + 36f, 706f, 20f,
                    mpGuest ? ORANGE : LIME, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, mpGuest
                            ? "AI traffic cars are simulated and synced"
                            : "Spawn, density & pace sync live to all",
                    rightL + 36f, 742f, 18f, MUTED, face, UiCanvas.ALIGN_LEFT);
            label(canvas, mpGuest
                            ? "live from the room host to all drivers."
                            : "connected drivers in this room.",
                    rightL + 36f, 770f, 18f, MUTED, face, UiCanvas.ALIGN_LEFT);
        } else {
            label(canvas, "TIP", rightL + 36f, 706f, 20f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, circuit
                            ? "Use RESPAWN TRAFFIC any time a pileup"
                            : "Clear traffic for clean top-speed tests,",
                    rightL + 36f, 742f, 18f, MUTED, face, UiCanvas.ALIGN_LEFT);
            label(canvas, circuit
                            ? "blocks a corner or switch OFF for hotlaps."
                            : "or pick FAST for high-speed highway duels.",
                    rightL + 36f, 770f, 18f, MUTED, face, UiCanvas.ALIGN_LEFT);
        }

        pill(canvas, 90f, canvasHeight - 130f, 355f, canvasHeight - 49f, "BACK", false);
    }

    private static String controlModeName(int mode) {
        switch (mode) {
            case CONTROLS_WHEEL: return "WHEEL";
            case CONTROLS_TILT: return "TILT";
            case CONTROLS_SLIDER: return "SLIDER";
            case CONTROLS_GAMEPAD: return "GAMEPAD";
            case CONTROLS_KEYBOARD: return "KEYBOARD";
            default: return "BUTTONS";
        }
    }

    /** The paused road and cockpit remain visible behind these small controls. */
    private void drawPausedView(UiCanvas canvas) {
        float w = canvasWidth;
        round(canvas, w - 590f, 20f, w - 25f, 114f, 25f,
                UiCanvas.argb(175, 6, 23, 31));
        drawTopPill(canvas, w - 544f, "RESET VIEW", CYAN);
        drawTopPill(canvas, w - 375f, "RESUME", CYAN);
        drawTopPill(canvas, w - 206f, "MENU", ORANGE);
        round(canvas, w * .5f - 186f, 29f, w * .5f + 186f, 106f, 24f,
                UiCanvas.argb(160, 6, 23, 31));
        label(canvas, renderer.isFreeCameraActive() ? "PAUSED  \u2022  FREE CAM" : "PAUSED",
                w * .5f, 81f, renderer.isFreeCameraActive() ? 28f : 34f,
                renderer.isFreeCameraActive() ? CYAN : WHITE,
                faceNarrow, UiCanvas.ALIGN_CENTER);
        if (fovToastSeconds > 0f) {
            drawFovBadge(canvas, w * 0.5f, 122f);
        }
        if (renderer.isFreeCameraActive()) {
            float h = canvasHeight;
            round(canvas, w * 0.5f - 620f, h - 66f, w * 0.5f + 620f, h - 18f, 18f,
                    UiCanvas.argb(170, 6, 23, 31));
            strokeRound(canvas, w * 0.5f - 620f, h - 66f, w * 0.5f + 620f, h - 18f, 18f,
                    UiCanvas.argb(115, 45, 216, 222), 1.6f);
            label(canvas,
                    "FREE CAM  \u2022  WASD / LS: FLY  \u2022  Q/E or LT/RT: DOWN/UP  \u2022  SHIFT: FAST  \u2022  DRAG / RS: LOOK  \u2022  C: RETURN",
                    w * 0.5f, h - 35f, 16.5f, CYAN, faceBold, UiCanvas.ALIGN_CENTER);
        }
    }

    private static String formatRouteDistance(float metres) {
        if (metres >= 1000f) {
            int tenths = Math.round(metres / 100f);
            return (tenths / 10) + "." + (tenths % 10) + " KM";
        }
        return Math.round(metres) + " M";
    }

    private void drawDamageMenu(UiCanvas canvas) {
        DamageReport report = damageReport;
        label(canvas, "DAMAGE INSPECTION", 92f, 211f, 65f, WHITE,
                faceNarrow, UiCanvas.ALIGN_LEFT);
        label(canvas, "Live measurements from the vehicle structure and tires",
                96f, 252f, 23f, MUTED, face, UiCanvas.ALIGN_LEFT);
        round(canvas, 90f, 290f, canvasWidth - 90f, 920f, 30f, PANEL_SOFT);
        if (report == null) return;

        int serviceColor = report.serviceClass == DamageReport.CRITICAL ? RED
                : report.serviceClass == DamageReport.LIMITED ? ORANGE : CYAN;
        label(canvas, "SERVICE STATUS", 130f, 347f, 22f, MUTED,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, report.serviceName(), 380f, 348f, 34f, serviceColor,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "FRACTURED BEAMS  " + report.fracturedBeams,
                770f, 347f, 23f, report.fracturedBeams > 0 ? ORANGE : WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "IMPACTS  " + report.impactCount,
                1200f, 347f, 23f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "MAX BEND  "
                        + Math.round(report.maximumNodeDeflectionMetres * 100f) + " CM",
                1570f, 347f, 23f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        fill(canvas, 130f, 365f, canvasWidth - 130f, 368f,
                UiCanvas.argb(115, 132, 177, 183));

        label(canvas, "BODY REGIONS", 135f, 411f, 27f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        for (int i = 0; i < 6; i++) {
            float y = 460f + i * 65f;
            float severity = report.regionSeverity[i];
            int accent = severity > .65f ? RED : severity > .25f ? ORANGE : CYAN;
            label(canvas, DamageReport.regionName(i), 140f, y, 21f,
                    WHITE, faceBold, UiCanvas.ALIGN_LEFT);
            meter(canvas, 460f, y - 20f, 880f, severity, accent);
            label(canvas, Math.round(severity * 100f) + "% DAMAGE", 1010f,
                    y, 20f, accent, faceBold, UiCanvas.ALIGN_RIGHT);
        }
        label(canvas, "CHASSIS  " + Math.round(report.structureHealth * 100f)
                        + "%   ENGINE  " + Math.round(report.engineHealth * 100f)
                        + "%   COOLANT  " + Math.round(report.engineTemperatureC)
                        + "°C   TRACTION  "
                        + Math.round(report.tractionEstimate * 100f) + "%",
                140f, 831f, 22f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        StringBuilder missingParts = new StringBuilder("DETACHED PARTS");
        if (report.frontBumperDetached) missingParts.append("  •  FRONT BUMPER");
        if (report.rearBumperDetached) missingParts.append("  •  REAR BUMPER");
        if (report.hoodDetached) missingParts.append("  •  HOOD");
        if (report.trunkDetached) missingParts.append(report.vehicleType == 1
                ? "  •  TAILGATE" : "  •  TRUNK LID");
        boolean sidePanelMissing = report.leftDoorDetached || report.rightDoorDetached;
        if (missingParts.length() == "DETACHED PARTS".length() && !sidePanelMissing)
            missingParts.append("  •  NONE");
        label(canvas, missingParts.toString(), 140f, 861f, 18f,
                MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        if (sidePanelMissing) {
            StringBuilder doors = new StringBuilder("SIDE PANELS");
            if (report.leftDoorDetached) doors.append("  •  LEFT DOOR");
            if (report.rightDoorDetached) doors.append("  •  RIGHT DOOR");
            label(canvas, doors.toString(), 140f, 891f, 18f,
                    MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        }

        label(canvas, "WHEELS AND TIRES", 1130f, 411f, 27f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, TireModel.compoundName(simulation.car.upgradeTires) + " COMPOUND",
                canvasWidth - 130f, 411f, 21f, CYAN,
                faceBold, UiCanvas.ALIGN_RIGHT);
        String[] wheelNames = { "FRONT LEFT", "FRONT RIGHT", "REAR LEFT", "REAR RIGHT" };
        for (int i = 0; i < 4; i++) {
            float y = 430f + i * 95f;
            float x = 1130f;
            int accent = report.wheelDetached[i] || report.tirePressureKpa[i] < 120f
                    || report.wheelDamage[i] > .55f ? RED
                    : report.wheelDamage[i] > .2f || report.tireWear[i] > .65f
                    ? ORANGE : CYAN;
            round(canvas, x, y, canvasWidth - 130f, y + 82f, 16f, PANEL);
            label(canvas, wheelNames[i], x + 24f, y + 34f, 23f, accent,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, Math.round(report.tirePressureKpa[i]) + " KPA",
                    x + 290f, y + 34f, 22f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, Math.round(report.tireTemperatureC[i]) + "°C",
                    x + 460f, y + 34f, 22f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "WEAR " + Math.round(report.tireWear[i] * 100f) + "%",
                    x + 620f, y + 34f, 21f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "WHEEL " + Math.round(report.wheelDamage[i] * 100f)
                            + "%  •  ALIGN "
                            + Math.round(report.wheelAlignmentDegrees[i] * 10f) / 10f
                            + "°  •  SIDEWALL "
                            + Math.round(report.sidewallDamage[i] * 100f) + "%"
                            + (report.wheelDetached[i] ? "  •  DETACHED" : ""),
                    x + 24f, y + 65f, 19f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        }
        int frontRotorC = Math.round((brakeRotorC[0] + brakeRotorC[1]) * .5f);
        int rearRotorC = Math.round((brakeRotorC[2] + brakeRotorC[3]) * .5f);
        label(canvas, "BRAKE ROTORS  F " + frontRotorC + "°C  /  R " + rearRotorC
                        + "°C     FLUID " + Math.round(brakeFluidC)
                        + "°C     PEDAL " + Math.round(brakePedalFactor * 100f) + "%",
                1130f, 839f, 19f, brakePedalFactor < .75f ? ORANGE : CYAN,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "GLASS  " + Math.round(report.glassDamage * 100f)
                        + "%     AERO  " + Math.round(report.aeroDamage * 100f)
                        + "%     STEERING BIAS  "
                        + Math.round(report.steeringBiasDegrees * 10f) / 10f + "°",
                1130f, 872f, 20f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        pill(canvas, 90f, canvasHeight - 130f, 355f,
                canvasHeight - 49f, "BACK", false);
        pill(canvas, canvasWidth - 505f, canvasHeight - 130f,
                canvasWidth - 90f, canvasHeight - 49f, "REPAIR CAR", true);
    }

    private void drawHud(UiCanvas canvas, boolean editing) {
        float w = canvasWidth;
        float h = canvasHeight;
        // Sleek top HUD bar hugging the top edge
        round(canvas, 14f, 12f, w - 14f, 94f, 18f, UiCanvas.argb(188, 7, 19, 27));
        strokeRound(canvas, 14f, 12f, w - 14f, 94f, 18f,
                editing ? UiCanvas.argb(140, 45, 216, 222) : UiCanvas.argb(72, 45, 216, 222),
                editing ? 2f : 1.5f);
        fill(canvas, 34f, 13f, w - 34f, 14.5f, UiCanvas.argb(46, 220, 248, 252));
        if (editing) {
            label(canvas, "HUD LAYOUT", 34f, 51f, 30f, WHITE, faceNarrow,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, "DRAG PANELS TO MOVE (AUTO-SNAPS)  \u2022  CLICK CHECKBOXES TO SHOW / HIDE",
                    35f, 76f, 14.5f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
            drawHudEditTopButton(canvas, w - 760f, w - 590f, "RESET POS",
                    UiCanvas.argb(175, 16, 40, 50), UiCanvas.argb(110, 144, 171, 181), WHITE);
            drawHudEditTopButton(canvas, w - 574f, w - 404f, "SHOW ALL",
                    UiCanvas.argb(175, 16, 40, 50), UiCanvas.argb(110, 144, 171, 181), WHITE);
            drawHudEditTopButton(canvas, w - 388f, w - 218f, "CANCEL",
                    UiCanvas.argb(190, 42, 24, 18), ORANGE, ORANGE);
            drawHudEditTopButton(canvas, w - 202f, w - 32f, "SAVE",
                    UiCanvas.argb(235, 23, 121, 128), CYAN, WHITE);
        } else {
            label(canvas, RoadNetwork.isCircuitMap() ? "NÜRBURGRING GP" : "IMPACT VALLEY",
                    34f, 51f, 30f, WHITE, faceNarrow,
                    UiCanvas.ALIGN_LEFT);
            label(canvas, RoadNetwork.isCircuitMap() ? "FIA GP CIRCUIT" : "TEST GROUNDS",
                    35f, 76f, 14.5f, CYAN, faceBold,
                    UiCanvas.ALIGN_LEFT);
            if (rewindingActive) {
                drawRewindBadge(canvas, w * 0.50f, 22f);
            } else if (fovToastSeconds > 0f) {
                drawFovBadge(canvas, w * 0.50f, 22f);
            } else {
                String camLabel = renderer.isFreeCameraActive()
                        ? "FREE CAMERA"
                        : renderer.isAfkCinematicActive()
                        ? "AFK CINEMATIC"
                        : cameraName(renderer.cameraMode);
                int camColor = (renderer.isFreeCameraActive() || renderer.isAfkCinematicActive())
                        ? CYAN : WHITE;
                round(canvas, w * 0.50f - 146f, 28f, w * 0.50f + 146f, 78f, 14f,
                        UiCanvas.argb(140, 12, 32, 42));
                strokeRound(canvas, w * 0.50f - 146f, 28f, w * 0.50f + 146f, 78f, 14f,
                        UiCanvas.argb(65, 132, 186, 198), 1.2f);
                label(canvas, camLabel, w * 0.50f, 61f,
                        20f, camColor, faceBold, UiCanvas.ALIGN_CENTER);
            }
            drawHudTopPill(canvas, 396f, 118f, "MAP", CYAN);
            drawHudTopPill(canvas, 526f, 154f, "RESET VIEW", CYAN);
            drawHudHornTopPill(canvas, 692f, 106f);
            drawHudTopPill(canvas, w - 940f, 142f, "REPLAY", CYAN);
            drawHudTopPill(canvas, w - 786f, 142f, "REPAIR", CYAN);
            drawHudResetTopPill(canvas, w - 632f, 142f);
            drawHudTopPill(canvas, w - 478f, 142f, "CAMERA", WHITE);
            drawHudTopPill(canvas, w - 324f, 142f, "PAUSE", ORANGE);
            drawHudTopPill(canvas, w - 170f, 142f, "MENU", WHITE);
        }

        float speed;
        float rpm;
        int gear;
        int selectedVehicle;
        int turboStage;
        int coolingStage;
        int ecuStage;
        float turboSpool;
        float engineTemperature;
        float carX, carZ, carYaw;
        float structure;
        float engine;
        String weatherCondition;
        float rainIntensity;
        float asphaltWetness;
        String shiftWarning;
        float shiftWarningSeconds;
        boolean absOn;
        boolean absIntervening;
        boolean tcsOn;
        boolean tcsIntervening;
        boolean stabilityEnabled;
        boolean stabilityIntervening;
        boolean ignitionOn;
        boolean engineRunning;
        float starterSeconds;
        boolean parkingBrakeLatched;
        synchronized (simulation) {
            speed = simulation.car.speedKmh;
            rpm = simulation.car.rpm;
            gear = simulation.car.gear;
            selectedVehicle = simulation.car.vehicleType;
            turboStage = simulation.car.upgradeTurbo;
            turboSpool = simulation.car.turboSpool;
            coolingStage = simulation.car.upgradeCooling;
            ecuStage = simulation.car.upgradeEcu;
            engineTemperature = simulation.car.engineTemperature;
            carX = simulation.car.x;
            carZ = simulation.car.z;
            carYaw = simulation.car.yaw;
            structure = simulation.car.structuralHealth;
            engine = simulation.car.engineHealth;
            weatherCondition = simulation.weather.conditionName();
            rainIntensity = simulation.weather.rainIntensity();
            asphaltWetness = simulation.weather.asphaltWetness();
            shiftWarning = simulation.car.shiftWarning;
            shiftWarningSeconds = simulation.car.shiftWarningSeconds;
            absOn = simulation.car.absEnabled;
            absIntervening = absOn && simulation.car.absActive;
            tcsOn = simulation.car.tractionControlEnabled;
            tcsIntervening = tcsOn && simulation.car.tractionControlActive;
            stabilityEnabled = simulation.car.stabilityControlEnabled;
            stabilityIntervening = stabilityEnabled
                    && simulation.car.stabilityControlActive;
            ignitionOn = simulation.car.ignitionOn;
            engineRunning = simulation.car.engineRunning;
            starterSeconds = simulation.car.starterSeconds;
            parkingBrakeLatched = simulation.car.parkingBrakeLatched;
            for (int i = 0; i < simulation.trafficCars.length; i++) {
                Simulation.TrafficCar traffic = simulation.trafficCars[i];
                trafficMapCoordinates[i * 2] = traffic.active ? traffic.x : Float.NaN;
                trafficMapCoordinates[i * 2 + 1] = traffic.z;
            }
            for (int i = 0; i < simulation.remotePlayers.length && i < remoteActive.length; i++) {
                RemotePlayer remote = simulation.remotePlayers[i];
                remoteActive[i] = remote.active;
                if (remote.active) {
                    remoteMapCoordinates[i * 3] = remote.x;
                    remoteMapCoordinates[i * 3 + 1] = remote.y;
                    remoteMapCoordinates[i * 3 + 2] = remote.z;
                    remoteNames[i] = remote.name;
                    remoteHorn[i] = remote.hornActive;
                    remoteChatText[i] = remote.chatBubbleText;
                    remoteChatSeconds[i] = remote.chatBubbleSeconds;
                }
            }
        }
        float renderCarX = renderer.hasRenderedCarPose() ? renderer.renderedCarX() : carX;
        float renderCarZ = renderer.hasRenderedCarPose() ? renderer.renderedCarZ() : carZ;
        float renderCarYaw = renderer.hasRenderedCarPose() ? renderer.renderedCarYaw() : carYaw;
        drawRemoteNameplates(canvas, w, h, renderCarX, renderCarZ);
        boolean showTelemetry = editing ? draftHudShowTelemetry : hudShowTelemetry;
        boolean showElectronics = editing ? draftHudShowElectronics : hudShowElectronics;
        boolean showPerformance = editing ? draftHudShowPerformance : hudShowPerformance;
        boolean showWeather = editing ? draftHudShowWeather : hudShowWeather;
        boolean showMinimap = editing ? draftHudShowMinimap : hudShowMinimap;
        boolean showMirror = editing ? draftHudShowMirror : rearViewMirrorEnabled;
        boolean showSpeedometer = editing ? draftHudShowSpeedometer : hudShowSpeedometer;
        boolean showControls = editing ? draftHudShowControls : hudShowControls;
        boolean showPedals = editing ? draftHudShowPedals : hudShowPedals;
        boolean showHandbrake = editing ? draftHudShowHandbrake : hudShowHandbrake;
        boolean showShifter = editing ? draftHudShowShifter : hudShowShifter;
        if (showTelemetry) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_TELEMETRY), activeHudOffsetY(HUD_TELEMETRY));
            drawVehicleTelemetryCard(canvas, structure, engine,
                    selectedVehicle, turboStage, turboSpool, coolingStage, engineTemperature);
            canvas.restore();
        }
        if (editing) {
            hudActiveRect(HUD_TELEMETRY, tmpHudRect);
            drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                    16f, "VEHICLE TELEMETRY", showTelemetry, false, dragHudElement == HUD_TELEMETRY);
        }
        if (showElectronics) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_ELECTRONICS), activeHudOffsetY(HUD_ELECTRONICS));
            drawElectronicsCard(canvas, absOn, absIntervening,
                    tcsOn, tcsIntervening, stabilityEnabled, stabilityIntervening,
                    ignitionOn, engineRunning, starterSeconds, engine, parkingBrakeLatched);
            canvas.restore();
        }
        if (editing) {
            hudActiveRect(HUD_ELECTRONICS, tmpHudRect);
            drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                    16f, "ELECTRONICS & ASSISTS", showElectronics, false, dragHudElement == HUD_ELECTRONICS);
        }
        if (showPerformance) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_PERFORMANCE), activeHudOffsetY(HUD_PERFORMANCE));
            drawDriveStats(canvas);
            canvas.restore();
        }
        if (editing) {
            hudActiveRect(HUD_PERFORMANCE, tmpHudRect);
            drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                    16f, handlingSession != null ? "HANDLING TEST" : "PERFORMANCE",
                    showPerformance, false, dragHudElement == HUD_PERFORMANCE);
        }
        if (showWeather) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_WEATHER), activeHudOffsetY(HUD_WEATHER));
            drawWeatherHud(canvas, weatherCondition, rainIntensity, asphaltWetness);
            canvas.restore();
        }
        if (editing) {
            hudActiveRect(HUD_WEATHER, tmpHudRect);
            drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                    14f, "WEATHER", showWeather, false, dragHudElement == HUD_WEATHER);
        }
        if (showMinimap) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_MINIMAP), activeHudOffsetY(HUD_MINIMAP));
            drawLocalMap(canvas, w, renderCarX, renderCarZ, renderCarYaw, Math.abs(speed));
            canvas.restore();
        }
        if (editing) {
            hudActiveRect(HUD_MINIMAP, tmpHudRect);
            drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                    16f, "MINIMAP", showMinimap, true, dragHudElement == HUD_MINIMAP);
            drawMinimapResizeControls(canvas, tmpHudRect[0], tmpHudRect[2], tmpHudRect[3]);
        }
        if (showMirror && renderer.cameraMode != 2
                && !renderer.isFreeCameraActive() && !renderer.isAfkCinematicActive()) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_MIRROR), activeHudOffsetY(HUD_MIRROR));
            drawVirtualMirrorBezel(canvas, w);
            canvas.restore();
        }
        if (editing) {
            hudActiveRect(HUD_MIRROR, tmpHudRect);
            drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                    16f, "REAR-VIEW MIRROR", showMirror, false, dragHudElement == HUD_MIRROR);
        }
        drawNavigationHud(canvas, w);
        drawChallengeHud(canvas, w);
        if (RoadNetwork.isCircuitMap() && !editing) {
            drawCircuitLapHud(canvas, w);
        }
        float gaugeCx = hudGaugeCenterX(w) + activeHudOffsetX(HUD_SPEEDOMETER);
        float gaugeCy = h - 206f + activeHudOffsetY(HUD_SPEEDOMETER);
        if (showSpeedometer && renderer.cameraMode != 2) {
            drawGauge(canvas, gaugeCx, gaugeCy, Math.abs(speed), rpm, gear,
                    selectedVehicle, ecuStage, transmissionMode,
                    ignitionOn, engineRunning, starterSeconds, engine,
                    simulation.car.launchControlActive);
        }
        if (editing) {
            hudActiveRect(HUD_SPEEDOMETER, tmpHudRect);
            drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                    22f, "SPEEDOMETER", showSpeedometer, true, dragHudElement == HUD_SPEEDOMETER);
        }
        if (controlMode != CONTROLS_KEYBOARD) {
            drawDrivingControls(canvas, shiftWarning, shiftWarningSeconds, parkingBrakeLatched,
                    showControls, showPedals, showHandbrake, showShifter);
        }
        if (editing) {
            if (isHudElementApplicable(HUD_CONTROLS)) {
                hudActiveRect(HUD_CONTROLS, tmpHudRect);
                String steerTitle = controlMode == CONTROLS_GAMEPAD ? "GAMEPAD INPUT"
                        : controlMode == CONTROLS_SLIDER ? "STEERING SLIDER"
                        : controlMode == CONTROLS_WHEEL ? "STEERING WHEEL"
                        : controlMode == CONTROLS_TILT ? "TILT STEER" : "STEERING";
                drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                        22f, steerTitle, showControls, false, dragHudElement == HUD_CONTROLS);
            }
            if (isHudElementApplicable(HUD_PEDALS)) {
                hudActiveRect(HUD_PEDALS, tmpHudRect);
                drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                        22f, "PEDALS", showPedals, true, dragHudElement == HUD_PEDALS);
            }
            if (isHudElementApplicable(HUD_HANDBRAKE)) {
                hudActiveRect(HUD_HANDBRAKE, tmpHudRect);
                drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                        20f, "HANDBRAKE", showHandbrake, true, dragHudElement == HUD_HANDBRAKE);
            }
            if (isHudElementApplicable(HUD_SHIFTER)) {
                hudActiveRect(HUD_SHIFTER, tmpHudRect);
                drawHudEditBoxOverlay(canvas, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                        20f, "SHIFT UP / DOWN", showShifter, true, dragHudElement == HUD_SHIFTER);
            }
            if (dragHudElement >= 0) {
                if (!Float.isNaN(snapGuideX)) {
                    line(canvas, snapGuideX, 100f, snapGuideX, h,
                            UiCanvas.argb(215, 255, 172, 68), 2f);
                }
                if (!Float.isNaN(snapGuideY)) {
                    line(canvas, 0f, snapGuideY, w, snapGuideY,
                            UiCanvas.argb(215, 255, 172, 68), 2f);
                }
            }
        }
    }

    private void hudBaseRect(int element, float[] out) {
        float w = canvasWidth;
        float h = canvasHeight;
        switch (element) {
            case HUD_TELEMETRY:
                out[0] = 14f; out[1] = 112f; out[2] = 434f; out[3] = 324f; return;
            case HUD_ELECTRONICS:
                out[0] = 14f; out[1] = 336f; out[2] = 434f; out[3] = 452f; return;
            case HUD_PERFORMANCE:
                out[0] = 14f; out[1] = 464f; out[2] = 434f; out[3] = 606f; return;
            case HUD_WEATHER:
                out[0] = 14f; out[1] = 618f; out[2] = 434f; out[3] = 672f; return;
            case HUD_MINIMAP: {
                float mapR = w - LOCAL_MAP_RIGHT_MARGIN;
                out[0] = mapR - localMapPanelW();
                out[1] = LOCAL_MAP_TOP;
                out[2] = mapR;
                out[3] = localMapBottom();
                return;
            }
            case HUD_MIRROR: {
                float mirrorL = w * 0.5f - VIRTUAL_MIRROR_W * 0.5f;
                out[0] = mirrorL;
                out[1] = VIRTUAL_MIRROR_TOP;
                out[2] = mirrorL + VIRTUAL_MIRROR_W;
                out[3] = VIRTUAL_MIRROR_TOP + VIRTUAL_MIRROR_H;
                return;
            }
            case HUD_SPEEDOMETER: {
                float cx = hudGaugeCenterX(w);
                float cy = h - 206f;
                out[0] = cx - 166f; out[1] = cy - 154f;
                out[2] = cx + 154f; out[3] = cy + 152f;
                return;
            }
            case HUD_CONTROLS: {
                if (controlMode == CONTROLS_GAMEPAD) {
                    out[0] = 45f; out[1] = h - 224f; out[2] = 495f; out[3] = h - 76f;
                } else if (controlMode == CONTROLS_BUTTONS) {
                    out[0] = steerLeftX() - 104f; out[1] = h - 284f;
                    out[2] = steerRightX() + 104f; out[3] = h - 76f;
                } else if (controlMode == CONTROLS_WHEEL) {
                    out[0] = 118f; out[1] = h - 367f; out[2] = 432f; out[3] = h - 14f;
                } else if (controlMode == CONTROLS_SLIDER) {
                    out[0] = 45f; out[1] = h - 284f; out[2] = 525f; out[3] = h - 112f;
                } else {
                    float tiltL = manualGearbox ? 232f : 28f;
                    float tiltR = manualGearbox ? 520f : 386f;
                    out[0] = tiltL; out[1] = h - 196f; out[2] = tiltR; out[3] = h - 86f;
                }
                return;
            }
            case HUD_PEDALS:
                out[0] = brakeX() - 108f; out[1] = h - 303f;
                out[2] = gasX() + 123f; out[3] = h - 57f;
                return;
            case HUD_HANDBRAKE:
                out[0] = w - 268f; out[1] = h - 503f;
                out[2] = w - 112f; out[3] = h - 325f;
                return;
            default: {
                float sx = shiftX();
                float sr = shiftButtonRadius();
                out[0] = sx - sr - 8f; out[1] = shiftUpY() - sr - 30f;
                out[2] = sx + sr + 8f; out[3] = shiftDownY() + sr + 8f;
            }
        }
    }

    private boolean isHudElementApplicable(int element) {
        if (element < HUD_CONTROLS) return true;
        if (controlMode == CONTROLS_KEYBOARD) return false;
        if (element == HUD_CONTROLS) return true;
        if (controlMode == CONTROLS_GAMEPAD) return false;
        if (element == HUD_SHIFTER) return manualGearbox;
        return true;
    }

    private void hudActiveRect(int element, float[] out) {
        hudBaseRect(element, out);
        float ox = activeHudOffsetX(element);
        float oy = activeHudOffsetY(element);
        out[0] += ox;
        out[1] += oy;
        out[2] += ox;
        out[3] += oy;
    }

    private static boolean hudCheckboxOnLeft(int element) {
        return element == HUD_MINIMAP || element == HUD_SPEEDOMETER
                || element == HUD_PEDALS || element == HUD_HANDBRAKE || element == HUD_SHIFTER;
    }

    private void hudCheckboxRect(float l, float t, float r, float b,
                                 boolean preferLeft, float[] out) {
        float cbL;
        if (preferLeft) {
            cbL = (l - 54f >= 8f) ? (l - 54f) : (r + 10f);
        } else {
            cbL = (r + 54f <= canvasWidth - 8f) ? (r + 10f) : (l - 54f);
        }
        cbL = clamp(cbL, 8f, Math.max(8f, canvasWidth - 52f));
        float cbT = (b - t) <= 60f ? (t + b) * 0.5f - 22f : t + 6f;
        cbT = clamp(cbT, 102f, Math.max(102f, canvasHeight - 52f));
        out[0] = cbL;
        out[1] = cbT;
        out[2] = cbL + 44f;
        out[3] = cbT + 44f;
    }

    private boolean inHudCheckbox(int element, float x, float y) {
        hudActiveRect(element, tmpHudRect);
        hudCheckboxRect(tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                hudCheckboxOnLeft(element), tmpOtherRect);
        return in(x, y, tmpOtherRect[0] - 6f, tmpOtherRect[1] - 6f,
                tmpOtherRect[2] + 6f, tmpOtherRect[3] + 6f);
    }

    private void toggleDraftHudElement(int element) {
        switch (element) {
            case HUD_TELEMETRY: draftHudShowTelemetry = !draftHudShowTelemetry; break;
            case HUD_ELECTRONICS: draftHudShowElectronics = !draftHudShowElectronics; break;
            case HUD_PERFORMANCE: draftHudShowPerformance = !draftHudShowPerformance; break;
            case HUD_WEATHER: draftHudShowWeather = !draftHudShowWeather; break;
            case HUD_MINIMAP: draftHudShowMinimap = !draftHudShowMinimap; break;
            case HUD_MIRROR: draftHudShowMirror = !draftHudShowMirror; break;
            case HUD_SPEEDOMETER: draftHudShowSpeedometer = !draftHudShowSpeedometer; break;
            case HUD_CONTROLS: draftHudShowControls = !draftHudShowControls; break;
            case HUD_PEDALS: draftHudShowPedals = !draftHudShowPedals; break;
            case HUD_HANDBRAKE: draftHudShowHandbrake = !draftHudShowHandbrake; break;
            case HUD_SHIFTER: draftHudShowShifter = !draftHudShowShifter; break;
            default: break;
        }
    }

    private void applyHudDragWithSnap(int element, float rawOx, float rawOy) {
        hudBaseRect(element, tmpHudRect);
        float baseL = tmpHudRect[0], baseT = tmpHudRect[1];
        float baseR = tmpHudRect[2], baseB = tmpHudRect[3];
        float boxW = baseR - baseL;
        float boxH = baseB - baseT;

        float minL = 8f;
        float maxL = Math.max(minL, canvasWidth - 8f - boxW);
        float minT = 102f;
        float maxT = Math.max(minT, canvasHeight - 8f - boxH);
        float l = clamp(baseL + rawOx, minL, maxL);
        float t = clamp(baseT + rawOy, minT, maxT);
        float r = l + boxW;
        float b = t + boxH;
        float cx = (l + r) * 0.5f;
        float cy = (t + b) * 0.5f;

        float bestDx = Float.POSITIVE_INFINITY;
        float bestSnapX = Float.NaN;
        float bestDy = Float.POSITIVE_INFINITY;
        float bestSnapY = Float.NaN;

        float[] screenX = { 14f, canvasWidth * 0.5f, canvasWidth - 14f };
        for (float sx : screenX) {
            float dL = sx - l;
            if (Math.abs(dL) < HUD_SNAP_THRESHOLD && Math.abs(dL) < Math.abs(bestDx)) {
                bestDx = dL; bestSnapX = sx;
            }
            float dC = sx - cx;
            if (Math.abs(dC) < HUD_SNAP_THRESHOLD && Math.abs(dC) < Math.abs(bestDx)) {
                bestDx = dC; bestSnapX = sx;
            }
            float dR = sx - r;
            if (Math.abs(dR) < HUD_SNAP_THRESHOLD && Math.abs(dR) < Math.abs(bestDx)) {
                bestDx = dR; bestSnapX = sx;
            }
        }
        float[] screenY = { 112f, canvasHeight - 14f };
        for (float sy : screenY) {
            float dT = sy - t;
            if (Math.abs(dT) < HUD_SNAP_THRESHOLD && Math.abs(dT) < Math.abs(bestDy)) {
                bestDy = dT; bestSnapY = sy;
            }
            float dB = sy - b;
            if (Math.abs(dB) < HUD_SNAP_THRESHOLD && Math.abs(dB) < Math.abs(bestDy)) {
                bestDy = dB; bestSnapY = sy;
            }
        }

        for (int other = 0; other < HUD_ELEMENT_COUNT; other++) {
            if (other == element || !isHudElementApplicable(other)) continue;
            hudActiveRect(other, tmpOtherRect);
            float ol = tmpOtherRect[0], ot = tmpOtherRect[1];
            float or = tmpOtherRect[2], ob = tmpOtherRect[3];
            float ocx = (ol + or) * 0.5f;
            float ocy = (ot + ob) * 0.5f;

            float[][] xPairs = {
                    { ol - l, ol },
                    { or - r, or },
                    { ocx - cx, ocx },
                    { (or + HUD_SNAP_GAP) - l, or + HUD_SNAP_GAP },
                    { (ol - HUD_SNAP_GAP) - r, ol - HUD_SNAP_GAP }
            };
            for (float[] p : xPairs) {
                if (Math.abs(p[0]) < HUD_SNAP_THRESHOLD && Math.abs(p[0]) < Math.abs(bestDx)) {
                    bestDx = p[0]; bestSnapX = p[1];
                }
            }
            float[][] yPairs = {
                    { ot - t, ot },
                    { ob - b, ob },
                    { ocy - cy, ocy },
                    { (ob + HUD_SNAP_GAP) - t, ob + HUD_SNAP_GAP },
                    { (ot - HUD_SNAP_GAP) - b, ot - HUD_SNAP_GAP }
            };
            for (float[] p : yPairs) {
                if (Math.abs(p[0]) < HUD_SNAP_THRESHOLD && Math.abs(p[0]) < Math.abs(bestDy)) {
                    bestDy = p[0]; bestSnapY = p[1];
                }
            }
        }

        if (!Float.isNaN(bestSnapX)) {
            l = clamp(l + bestDx, minL, maxL);
        }
        if (!Float.isNaN(bestSnapY)) {
            t = clamp(t + bestDy, minT, maxT);
        }
        draftHudOffsetX[element] = l - baseL;
        draftHudOffsetY[element] = t - baseT;
        snapGuideX = bestSnapX;
        snapGuideY = bestSnapY;
        if (element == HUD_MIRROR) syncVirtualMirrorOffset();
    }

    private float hudGaugeCenterX(float w) {
        return (controlMode == CONTROLS_GAMEPAD || controlMode == CONTROLS_KEYBOARD)
                ? w - 220f : brakeX() - 315f;
    }

    private void drawMinimapResizeControls(UiCanvas canvas, float mapL, float mapR, float mapB) {
        // Exterior bottom-left corner drag handle (outside the minimap border so HUD text stays clear)
        float hL = mapL - 48f;
        float hT = mapB + 8f;
        float hR = mapL - 8f;
        float hB = mapB + 48f;
        round(canvas, hL, hT, hR, hB, 10f, UiCanvas.argb(225, 12, 42, 52));
        strokeRound(canvas, hL, hT, hR, hB, 10f, CYAN, 2f);
        // Diagonal free-resize icon (top-right <-> bottom-left)
        line(canvas, hL + 10f, hB - 10f, hR - 10f, hT + 10f, WHITE, 2.4f);
        line(canvas, hL + 10f, hB - 10f, hL + 10f, hB - 20f, CYAN, 2.2f);
        line(canvas, hL + 10f, hB - 10f, hL + 20f, hB - 10f, CYAN, 2.2f);
        line(canvas, hR - 10f, hT + 10f, hR - 20f, hT + 10f, CYAN, 2.2f);
        line(canvas, hR - 10f, hT + 10f, hR - 10f, hT + 20f, CYAN, 2.2f);

        // Compact W & H stepper bars directly below the minimap (outside borders)
        drawMinimapAxisStepper(canvas, mapL, mapR, mapB + 8f, "W",
                draftHudMinimapWidthScale, MINIMAP_WIDTH_MIN, MINIMAP_WIDTH_MAX);
        drawMinimapAxisStepper(canvas, mapL, mapR, mapB + 48f, "H",
                draftHudMinimapHeightScale, MINIMAP_HEIGHT_MIN, MINIMAP_HEIGHT_MAX);
    }

    private void drawMinimapAxisStepper(UiCanvas canvas, float mapL, float mapR, float barT,
                                        String axisLabel, float value, float min, float max) {
        float barB = barT + 34f;
        round(canvas, mapL, barT, mapR, barB, 10f, UiCanvas.argb(205, 7, 20, 29));
        strokeRound(canvas, mapL, barT, mapR, barB, 10f,
                UiCanvas.argb(120, 45, 216, 222), 1.5f);
        boolean canShrink = value > min + 0.005f;
        boolean canGrow = value < max - 0.005f;
        round(canvas, mapL + 4f, barT + 4f, mapL + 44f, barB - 4f, 7f,
                canShrink ? UiCanvas.argb(220, 20, 96, 104) : UiCanvas.argb(140, 18, 34, 42));
        label(canvas, "-", mapL + 24f, barT + 24f, 24f,
                canShrink ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
        round(canvas, mapR - 44f, barT + 4f, mapR - 4f, barB - 4f, 7f,
                canGrow ? UiCanvas.argb(220, 20, 96, 104) : UiCanvas.argb(140, 18, 34, 42));
        label(canvas, "+", mapR - 24f, barT + 24f, 24f,
                canGrow ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
        int pct = Math.round(value * 100f);
        label(canvas, axisLabel + "  " + pct + "%", (mapL + mapR) * 0.5f, barT + 23f,
                15.5f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawHudEditTopButton(UiCanvas canvas, float l, float r, String text,
                                      int bgColor, int borderColor, int textColor) {
        round(canvas, l, 22f, r, 84f, 15f, bgColor);
        strokeRound(canvas, l, 22f, r, 84f, 15f, borderColor, 2f);
        label(canvas, text, (l + r) * 0.5f, 61f, 22f, textColor,
                faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawHudEditBoxOverlay(UiCanvas canvas, float l, float t, float r, float b,
                                       float radius, String title, boolean checked,
                                       boolean checkboxOnLeft, boolean dragging) {
        if (!checked) {
            round(canvas, l, t, r, b, radius, UiCanvas.argb(185, 7, 19, 27));
            strokeRound(canvas, l, t, r, b, radius,
                    dragging ? ORANGE : UiCanvas.argb(110, 144, 171, 181),
                    dragging ? 3f : 1.8f);
            float midY = (t + b) * 0.5f + 7f;
            label(canvas, title, l + 20f, midY, 18f, MUTED,
                    faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "HIDDEN", r - 18f, midY, 16f, ORANGE,
                    faceBold, UiCanvas.ALIGN_RIGHT);
        } else {
            strokeRound(canvas, l, t, r, b, radius,
                    dragging ? ORANGE : UiCanvas.argb(190, 45, 216, 222),
                    dragging ? 3.2f : 2.4f);
        }
        hudCheckboxRect(l, t, r, b, checkboxOnLeft, tmpOtherRect);
        float cbL = tmpOtherRect[0];
        float cbT = tmpOtherRect[1];
        float cbR = tmpOtherRect[2];
        float cbB = tmpOtherRect[3];
        round(canvas, cbL, cbT, cbR, cbB, 11f,
                checked ? UiCanvas.argb(235, 23, 121, 128) : UiCanvas.argb(185, 10, 24, 32));
        strokeRound(canvas, cbL, cbT, cbR, cbB, 11f,
                checked ? CYAN : UiCanvas.argb(135, 144, 171, 181), 2.2f);
        if (checked) {
            float cx = (cbL + cbR) * 0.5f;
            float cy = (cbT + cbB) * 0.5f;
            line(canvas, cx - 10f, cy + 1f, cx - 3f, cy + 8f, WHITE, 3.6f);
            line(canvas, cx - 3f, cy + 8f, cx + 11f, cy - 8f, WHITE, 3.6f);
        }
    }

    private void drawHudCard(UiCanvas canvas, float l, float t, float r, float b,
                             float radius, int accentColor) {
        round(canvas, l, t, r, b, radius, UiCanvas.argb(176, 7, 20, 29));
        strokeRound(canvas, l, t, r, b, radius,
                UiCanvas.argb(72, 132, 186, 198), 1.5f);
        fill(canvas, l + radius, t + 1f, r - radius, t + 2.2f,
                UiCanvas.argb(42, 224, 248, 252));
        if (accentColor != 0) {
            round(canvas, l + 1.5f, t + 14f, l + 5f, b - 14f, 2f, accentColor);
        }
    }

    private void drawVehicleTelemetryCard(UiCanvas canvas, float structure, float engine,
                                          int vehicleType, int turboStage, float turboSpool,
                                          int coolingStage, float engineTemperature) {
        float l = 14f, r = 434f;
        int accent = (structure < 0.35f || engine < 0.35f || engineTemperature >= 135f)
                ? RED : engineTemperature >= 115f ? ORANGE : CYAN;
        drawHudCard(canvas, l, 112f, r, 324f, 16f, accent);

        label(canvas, "BODY", l + 20f, 146f, 17f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        slimMeter(canvas, l + 114f, 134f, r - 80f, clamp(structure, 0f, 1f),
                structure < 0.35f ? RED : CYAN);
        label(canvas, Math.round(clamp(structure, 0f, 1f) * 100f) + "%",
                r - 18f, 146f, 18.5f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);

        label(canvas, "ENGINE", l + 20f, 184f, 17f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        slimMeter(canvas, l + 114f, 172f, r - 80f, clamp(engine, 0f, 1f),
                engine < 0.35f ? RED : CYAN);
        label(canvas, Math.round(clamp(engine, 0f, 1f) * 100f) + "%",
                r - 18f, 184f, 18.5f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);

        fill(canvas, l + 20f, 204f, r - 18f, 205.5f, UiCanvas.argb(65, 144, 171, 181));

        boolean hasTurbo = Simulation.effectiveTurboLevel(vehicleType, turboStage) > 0;
        String turboLabel = turboStage > 0 ? "STAGE " + turboStage
                : (hasTurbo ? "TWIN-TURBO" : "STOCK");
        label(canvas, "TURBO", l + 20f, 234f, 17f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, turboLabel,
                r - 18f, 234f, 16.5f, hasTurbo ? ORANGE : MUTED,
                faceBold, UiCanvas.ALIGN_RIGHT);
        slimMeter(canvas, l + 20f, 248f, r - 96f,
                hasTurbo ? clamp(turboSpool, 0f, 1f) : 0f, ORANGE);
        label(canvas, hasTurbo
                        ? Math.round(clamp(turboSpool, 0f, 1f) * 100f) + "%" : "N/A",
                r - 18f, 260f, 16.5f, hasTurbo ? WHITE : MUTED,
                faceBold, UiCanvas.ALIGN_RIGHT);

        fill(canvas, l + 20f, 276f, r - 18f, 277.5f, UiCanvas.argb(65, 144, 171, 181));

        label(canvas, "TEMP", l + 20f, 307f, 17f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        int tempColor = engineTemperature >= 135f ? RED
                : engineTemperature >= 115f ? ORANGE : CYAN;
        label(canvas, Math.round(engineTemperature) + "\u00B0C  \u2022  COOL " + coolingStage,
                r - 18f, 307f, 18f, tempColor, faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private void drawElectronicsCard(UiCanvas canvas,
                                     boolean absOn, boolean absActive,
                                     boolean tcsOn, boolean tcsActive,
                                     boolean escOn, boolean escActive,
                                     boolean ignitionOn, boolean engineRunning,
                                     float starterSeconds, float engineHealth,
                                     boolean parkingBrakeLatched) {
        drawHudCard(canvas, 14f, 336f, 434f, 452f, 16f,
                parkingBrakeLatched ? RED : engineRunning ? LIME : ORANGE);
        drawAssistChip(canvas, 24f, 346f, 148f, 388f, "ABS", absOn, absActive);
        drawAssistChip(canvas, 162f, 346f, 286f, 388f, "TCS", tcsOn, tcsActive);
        drawAssistChip(canvas, 300f, 346f, 424f, 388f, "ESC", escOn, escActive);
        drawIgnitionChip(canvas, 24f, 398f, 286f, 442f,
                ignitionOn, engineRunning, starterSeconds, engineHealth);
        drawParkChip(canvas, 300f, 398f, 424f, 442f, parkingBrakeLatched);
    }

    private void drawAssistChip(UiCanvas canvas, float left, float top, float right, float bottom,
                                String name, boolean enabled, boolean active) {
        int fillColor;
        int strokeColor;
        float strokeWidth;
        int dotColor;
        int nameColor;
        int stateColor;
        String stateText;
        if (enabled && active) {
            fillColor = UiCanvas.argb(225, 110, 62, 12);
            strokeColor = ORANGE;
            strokeWidth = 2.4f;
            dotColor = ORANGE;
            nameColor = WHITE;
            stateColor = ORANGE;
            stateText = "ACT";
        } else if (enabled) {
            fillColor = UiCanvas.argb(175, 12, 46, 54);
            strokeColor = UiCanvas.argb(120, 45, 216, 222);
            strokeWidth = 1.5f;
            dotColor = CYAN;
            nameColor = WHITE;
            stateColor = CYAN;
            stateText = "ON";
        } else {
            fillColor = UiCanvas.argb(145, 12, 22, 28);
            strokeColor = UiCanvas.argb(80, 144, 171, 181);
            strokeWidth = 1.3f;
            dotColor = UiCanvas.argb(115, 144, 171, 181);
            nameColor = MUTED;
            stateColor = RED;
            stateText = "OFF";
        }
        round(canvas, left, top, right, bottom, 10f, fillColor);
        strokeRound(canvas, left, top, right, bottom, 10f, strokeColor, strokeWidth);
        float centerY = (top + bottom) * 0.5f;
        circle(canvas, left + 14f, centerY, 4.5f, dotColor);
        label(canvas, name, left + 25f, centerY + 6f, 16.5f, nameColor,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, stateText, right - 10f, centerY + 5.5f, 15.5f, stateColor,
                faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private void drawIgnitionChip(UiCanvas canvas, float left, float top, float right, float bottom,
                                  boolean ignitionOn, boolean engineRunning,
                                  float starterSeconds, float engineHealth) {
        int fillColor;
        int strokeColor;
        float strokeWidth;
        int dotColor;
        int stateColor;
        String stateText;
        if (!ignitionOn) {
            fillColor = UiCanvas.argb(150, 14, 22, 28);
            strokeColor = UiCanvas.argb(115, 248, 103, 91);
            strokeWidth = 1.6f;
            dotColor = RED;
            stateColor = RED;
            stateText = "OFF \u2022 HOLD";
        } else if (starterSeconds > 0f) {
            fillColor = UiCanvas.argb(220, 105, 62, 12);
            strokeColor = ORANGE;
            strokeWidth = 2.4f;
            dotColor = ORANGE;
            stateColor = ORANGE;
            stateText = "CRANKING";
        } else if (engineRunning) {
            fillColor = UiCanvas.argb(180, 12, 54, 42);
            strokeColor = LIME;
            strokeWidth = 1.8f;
            dotColor = LIME;
            stateColor = LIME;
            stateText = "RUNNING";
        } else if (engineHealth < 0.07f) {
            fillColor = UiCanvas.argb(210, 96, 26, 22);
            strokeColor = RED;
            strokeWidth = 2.2f;
            dotColor = RED;
            stateColor = RED;
            stateText = "STALLED";
        } else {
            fillColor = UiCanvas.argb(190, 56, 44, 14);
            strokeColor = ORANGE;
            strokeWidth = 1.9f;
            dotColor = ORANGE;
            stateColor = ORANGE;
            stateText = "HOLD START";
        }
        round(canvas, left, top, right, bottom, 10f, fillColor);
        if (ignitionButtonPressed && !engineRunning && starterSeconds <= 0f
                && ignitionHoldProgress > 0.01f) {
            float fillRight = left + (right - left) * clamp(ignitionHoldProgress, 0f, 1f);
            round(canvas, left, top, Math.max(left + 12f, fillRight), bottom, 10f,
                    UiCanvas.argb(150, 255, 172, 68));
            strokeColor = ORANGE;
            strokeWidth = 2.4f;
        } else if (ignitionButtonPressed) {
            round(canvas, left, top, right, bottom, 10f, UiCanvas.argb(45, 236, 247, 249));
            strokeWidth += 0.6f;
        }
        strokeRound(canvas, left, top, right, bottom, 10f, strokeColor, strokeWidth);
        float centerY = (top + bottom) * 0.5f;
        circle(canvas, left + 16f, centerY, 5f, dotColor);
        label(canvas, "IGN", left + 28f, centerY + 6f, 17f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, stateText, right - 12f, centerY + 6f, 15.5f, stateColor,
                faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private void drawParkChip(UiCanvas canvas, float left, float top, float right, float bottom,
                              boolean latched) {
        int fillColor = latched ? UiCanvas.argb(215, 96, 24, 22) : UiCanvas.argb(145, 12, 22, 28);
        int strokeColor = latched ? RED : UiCanvas.argb(80, 144, 171, 181);
        round(canvas, left, top, right, bottom, 10f, fillColor);
        strokeRound(canvas, left, top, right, bottom, 10f, strokeColor, latched ? 2.2f : 1.3f);
        float centerY = (top + bottom) * 0.5f;
        circle(canvas, left + 14f, centerY, 4.5f, latched ? RED : UiCanvas.argb(115, 144, 171, 181));
        label(canvas, "P", left + 26f, centerY + 6f, 17f, latched ? WHITE : MUTED,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, latched ? "PARK" : "OFF", right - 10f, centerY + 5.5f, 15.5f,
                latched ? RED : MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private void drawReplay(UiCanvas canvas) {
        float w = canvasWidth, h = canvasHeight;
        ReplayBuffer tape = replayBuffer;
        ReplayBuffer.Frame frame = replayUiFrame;
        float elapsed = tape == null ? 0f : tape.playbackSeconds();
        float duration = tape == null ? 0f : tape.durationSeconds();
        boolean hasFrame = tape != null && frame != null && tape.sample(frame);

        round(canvas, 28f, 24f, w - 28f, 111f, 24f,
                UiCanvas.argb(180, 5, 21, 29));
        label(canvas, "INSTANT REPLAY", 58f, 73f, 34f, CYAN,
                faceNarrow, UiCanvas.ALIGN_LEFT);
        label(canvas, "LAST " + Math.round(duration) + " SEC  •  LIVE DRIVE PAUSED",
                375f, 70f, 21f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        drawTopPill(canvas, w - 375f, "CAMERA", WHITE);
        drawTopPill(canvas, w - 206f, "EXIT", ORANGE);
        drawTopPill(canvas, w - 544f, "RESET VIEW", CYAN);
        if (fovToastSeconds > 0f) {
            drawFovBadge(canvas, w * 0.5f, 122f);
        }

        float top = h - 245f;
        round(canvas, 30f, top, w - 30f, h - 24f, 27f,
                UiCanvas.argb(212, 6, 25, 34));
        label(canvas, replayRunning ? "PLAYING" : "PAUSED", 76f, top + 43f,
                23f, replayRunning ? CYAN : ORANGE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, formatReplayTime(elapsed) + " / " + formatReplayTime(duration),
                w - 71f, top + 43f, 24f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        if (hasFrame) {
            label(canvas, Math.round(Math.abs(frame.speedKmh)) + " KM/H   "
                            + replayGear(frame.gear) + "   BODY "
                            + Math.round(clamp(frame.structuralHealth, 0f, 1f) * 100f) + "%",
                    w * .5f, top + 43f, 23f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);
        }

        replayButton(canvas, 70f, h - 175f, 250f, h - 72f, "-5 SEC", false);
        replayButton(canvas, 265f, h - 175f, 455f, h - 72f,
                replayRunning ? "PAUSE" : "PLAY", true);
        replayButton(canvas, 470f, h - 175f, 650f, h - 72f, "+5 SEC", false);

        float left = replayTimelineLeft(w), right = replayTimelineRight(w);
        float fraction = duration <= 0f ? 0f : clamp(elapsed / duration, 0f, 1f);
        round(canvas, left, h - 145f, right, h - 123f, 11f,
                UiCanvas.argb(220, 83, 107, 113));
        if (fraction > 0f) round(canvas, left, h - 145f,
                left + (right - left) * fraction, h - 123f, 11f, CYAN);
        for (int i = 0; i <= 4; i++) {
            float tickX = left + (right - left) * i / 4f;
            line(canvas, tickX, h - 159f, tickX, h - 112f,
                    UiCanvas.argb(170, 222, 241, 244), 2f);
            label(canvas, Math.round(duration * i / 4f) + "s", tickX, h - 78f,
                    17f, MUTED, faceBold, UiCanvas.ALIGN_CENTER);
        }
        circle(canvas, left + (right - left) * fraction, h - 134f, 19f, WHITE);
        circleStroke(canvas, left + (right - left) * fraction, h - 134f,
                18f, CYAN, 4f);
        label(canvas, "DRAG TIMELINE TO SCRUB  •  CAMERA CHANGES THE VIEW",
                (left + right) * .5f, h - 37f, 18f, MUTED, face, UiCanvas.ALIGN_CENTER);
    }

    private void replayButton(UiCanvas canvas, float left, float top, float right,
                              float bottom, String title, boolean selected) {
        round(canvas, left, top, right, bottom, 23f,
                selected ? UiCanvas.argb(228, 23, 121, 128) : PANEL);
        strokeRound(canvas, left, top, right, bottom, 23f,
                selected ? CYAN : UiCanvas.argb(140, 91, 139, 148), 2f);
        label(canvas, title, (left + right) * .5f, top + 62f,
                26f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private static float replayTimelineLeft(float width) {
        return Math.max(700f, width * .30f);
    }

    private static float replayTimelineRight(float width) {
        return width - 285f;
    }

    private static String formatReplayTime(float seconds) {
        int tenths = Math.max(0, Math.round(seconds * 10f));
        int secondPart = (tenths / 10) % 60;
        return (tenths / 600) + ":" + (secondPart < 10 ? "0" : "")
                + secondPart + "." + tenths % 10;
    }

    private static String replayGear(int gear) {
        return gear < 0 ? "REV" : gear == 0 ? "NEUTRAL" : "GEAR " + gear;
    }

    private void drawChallengeHud(UiCanvas canvas, float width) {
        CrashChallenges active = challenges;
        if (active == null || active.selected < 0 || active.status == CrashChallenges.IDLE)
            return;
        float left = width - 580f;
        float right = width - 14f;
        CrashChallenges.Challenge challenge = CrashChallenges.challenge(active.selected);
        int accent = active.status == CrashChallenges.COMPLETED ? CYAN
                : active.status == CrashChallenges.FAILED ? RED : ORANGE;
        drawHudCard(canvas, left, 412f, right, 538f, 16f, accent);
        label(canvas, active.status == CrashChallenges.RUNNING ? "LIVE TEST" :
                        active.status == CrashChallenges.COMPLETED ? "TEST COMPLETE" :
                                "TEST ENDED",
                left + 20f, 444f, 17f, accent, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, challenge.name, right - 18f, 444f, 18f,
                WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, active.progressText(), left + 20f, 480f, 20f,
                WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        String footer = active.status == CrashChallenges.COMPLETED
                ? "SCORE " + Math.round(active.resultScore) + "/100  \u2022  RESET TO RETRY"
                : active.status == CrashChallenges.FAILED ? "RESET TO RETRY"
                : Math.round(active.elapsedSeconds) + " / "
                + Math.round(challenge.timeLimit) + " SEC";
        label(canvas, footer, left + 20f, 514f, 16.5f,
                accent, faceBold, UiCanvas.ALIGN_LEFT);
    }

    private void drawDriveStats(UiCanvas canvas) {
        if (handlingSession != null) {
            HandlingTestArea.Telemetry test = handlingSession.telemetry();
            if (test != null) {
                drawHandlingStats(canvas, test);
                return;
            }
        }
        DriveSession session = driveSession;
        if (session == null) return;
        float l = 14f, r = 434f;
        drawHudCard(canvas, l, 464f, r, 606f, 16f,
                session.isLaunchActive() ? CYAN : UiCanvas.argb(120, 45, 216, 222));
        label(canvas, "PERFORMANCE", l + 20f, 493f, 17f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "TOP " + Math.round(session.peakSpeedKmh) + " KM/H",
                r - 18f, 493f, 17.5f, CYAN, faceBold, UiCanvas.ALIGN_RIGHT);
        fill(canvas, l + 20f, 505f, r - 18f, 506.5f,
                UiCanvas.argb(65, 144, 171, 181));
        label(canvas, "0\u2013100", l + 20f, 533f, 16f, MUTED,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, formattedTime(session.bestZeroToHundredSeconds),
                206f, 533f, 18f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, "1/4 MI", 232f, 533f, 16f, MUTED,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, formattedTime(session.bestQuarterMileSeconds),
                r - 18f, 533f, 18f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, "CRASHES  " + session.crashes, l + 20f, 563f,
                16.5f, session.crashes > 0 ? ORANGE : WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "CLEAN  " + Math.round(session.longestCleanRunMetres) + " M",
                r - 18f, 563f, 16.5f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        if (session.isLaunchActive()) {
            label(canvas, "RUN " + formattedTime(session.currentLaunchSeconds())
                            + "  \u2022  " + Math.round(session.currentLaunchDistanceMetres()) + " M",
                    l + 20f, 591f, 16.5f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        } else {
            label(canvas, "STOP BRIEFLY TO ARM TIMED RUN", l + 20f, 591f,
                    14.5f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        }
    }

    private void drawHandlingStats(UiCanvas canvas, HandlingTestArea.Telemetry test) {
        String name = test.mode == HandlingTestArea.DRAG ? "DRAG STRIP"
                : test.mode == HandlingTestArea.SKIDPAD ? "SKIDPAD" : "SLALOM";
        float l = 14f, r = 434f;
        drawHudCard(canvas, l, 464f, r, 606f, 16f, test.complete ? CYAN : ORANGE);
        label(canvas, name, l + 20f, 493f, 17f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, test.complete ? "COMPLETE" : "LIVE TEST", r - 18f, 493f,
                16.5f, test.complete ? CYAN : ORANGE, faceBold, UiCanvas.ALIGN_RIGHT);
        fill(canvas, l + 20f, 505f, r - 18f, 506.5f,
                UiCanvas.argb(65, 144, 171, 181));
        label(canvas, "TIME " + presetTime(test.elapsedSeconds), l + 20f, 533f,
                17f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "TOP " + Math.round(test.peakSpeedKmh) + " KM/H", r - 18f, 533f,
                17f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        label(canvas, "SLIP " + Math.round(test.averageSlip * 100f) + "% \u2022 "
                        + (test.engineTorqueNm < 0f ? "--"
                        : Math.round(test.engineTorqueNm) + " Nm"),
                l + 20f, 563f, 16f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "G" + test.gear + "/" + test.gearChanges + " \u2022 ESC "
                        + presetTime(test.escActiveSeconds), r - 18f, 563f,
                15.5f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
        String result = test.mode == HandlingTestArea.DRAG
                ? "0\u2013100 " + presetTime(test.zeroTo100Seconds)
                        + "  \u2022  100\u20130 " + presetDistance(test.brake100to0Meters)
                : test.mode == HandlingTestArea.SKIDPAD
                ? "LAPS " + test.lapCount + "  \u2022  SCORE " + Math.round(test.score)
                : "GATES " + test.gatesCleared + "/9  \u2022  MISSED " + test.missedGates;
        label(canvas, result, l + 20f, 591f, 15.5f,
                test.valid ? CYAN : ORANGE, faceBold, UiCanvas.ALIGN_LEFT);
    }

    private void drawWeatherHud(UiCanvas canvas, String condition,
                                float rain, float wetness) {
        float l = 14f, r = 434f;
        int accent = rain > .35f ? ORANGE : CYAN;
        drawHudCard(canvas, l, 618f, r, 672f, 14f, accent);
        circle(canvas, l + 28f, 645f, 4.5f, accent);
        label(canvas, condition.toUpperCase(), l + 42f, 652f, 17f,
                accent, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "WET " + Math.round(wetness * 100f)
                        + "%  \u2022  RAIN " + Math.round(rain * 100f) + "%",
                r - 18f, 652f, 16f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private static String formattedTime(float seconds) {
        if (!Float.isFinite(seconds)) return "--";
        int tenths = Math.round(seconds * 10f);
        return (tenths / 10) + "." + (tenths % 10) + " S";
    }

    private void drawRemoteNameplates(UiCanvas canvas, float w, float h,
                                      float carX, float carZ) {
        for (int i = 0; i < remoteActive.length; i++) {
            if (!remoteActive[i]) continue;
            float rx, ry, rz;
            if (renderer.renderedRemotePose(i, remoteInterpPose)) {
                rx = remoteInterpPose[0];
                ry = remoteInterpPose[1];
                rz = remoteInterpPose[2];
            } else {
                rx = remoteMapCoordinates[i * 3];
                ry = remoteMapCoordinates[i * 3 + 1];
                rz = remoteMapCoordinates[i * 3 + 2];
            }
            float dist = (float) Math.hypot(rx - carX, rz - carZ);
            if (dist > 420f) continue;
            if (!renderer.projectWorldToScreen(rx, ry + 1.48f, rz, projectedTag)) continue;
            float sx = projectedTag[0] * w;
            float sy = projectedTag[1] * h;
            if (sx < 60f || sx > w - 60f || sy < 118f || sy > h - 80f) continue;
            boolean honking = remoteHorn[i];
            String tag = remoteNames[i] == null ? "Driver" : remoteNames[i];
            if (dist >= 18f) tag = tag + "  " + Math.round(dist) + "M";
            if (honking) tag = tag + "  (( ))";
            float pillHalf = Math.max(62f, tag.length() * 6.8f + 18f);
            round(canvas, sx - pillHalf, sy - 34f, sx + pillHalf, sy - 2f,
                    12f, honking ? UiCanvas.argb(215, 72, 42, 10) : UiCanvas.argb(182, 6, 23, 31));
            strokeRound(canvas, sx - pillHalf, sy - 34f, sx + pillHalf, sy - 2f,
                    12f, honking ? ORANGE : LIME, honking ? 2.5f : 2f);
            label(canvas, tag, sx, sy - 11f, 20f, honking ? ORANGE : WHITE, faceBold, UiCanvas.ALIGN_CENTER);

            String bubble = remoteChatText[i];
            float bubbleTime = remoteChatSeconds[i];
            if (bubble != null && !bubble.isEmpty() && bubbleTime > 0f) {
                float alpha = clamp(bubbleTime / 0.7f, 0f, 1f);
                int bgA = Math.round(215f * alpha);
                int borderA = Math.round(230f * alpha);
                int textA = Math.round(255f * alpha);
                float bHalf = Math.max(82f, Math.min(280f, bubble.length() * 6.4f + 22f));
                float bTop = sy - 76f;
                float bBot = sy - 41f;
                round(canvas, sx - bHalf, bTop, sx + bHalf, bBot,
                        13f, UiCanvas.argb(bgA, 8, 30, 42));
                strokeRound(canvas, sx - bHalf, bTop, sx + bHalf, bBot,
                        13f, UiCanvas.argb(borderA, 45, 216, 222), 1.8f);
                label(canvas, bubble, sx, bBot - 10f, 18.5f,
                        UiCanvas.argb(textA, 236, 247, 249), faceBold, UiCanvas.ALIGN_CENTER);
            }
        }
    }

    private float targetMinimapScale(float speedKmh) {
        float speed = Float.isFinite(speedKmh) ? Math.abs(speedKmh) : 0f;
        if (!minimapZoomedOut && speed >= MINIMAP_ZOOM_OUT_SPEED_KMH) {
            minimapZoomedOut = true;
        } else if (minimapZoomedOut && speed <= MINIMAP_ZOOM_IN_SPEED_KMH) {
            minimapZoomedOut = false;
        }
        return minimapZoomedOut ? MINIMAP_HIGH_SPEED_SCALE : MINIMAP_BASE_SCALE;
    }

    private float updateMinimapScale(float speedKmh) {
        float target = targetMinimapScale(speedKmh);
        long now = System.nanoTime();
        if (lastMinimapFrameNanos == 0L) {
            minimapScale = target;
            lastMinimapFrameNanos = now;
            return minimapScale;
        }
        float dt = (now - lastMinimapFrameNanos) * 1e-9f;
        lastMinimapFrameNanos = now;
        if (!(dt > 0f) || dt > 0.25f) {
            minimapScale = target;
        } else {
            float alpha = 1f - (float) Math.exp(-dt * 3.8f);
            minimapScale += (target - minimapScale) * alpha;
        }
        return minimapScale;
    }

    /** Live lap timer, sector splits, best-lap delta & track-limits card for Nürburgring GP. */
    private void drawCircuitLapHud(UiCanvas canvas, float w) {
        boolean timingStarted;
        boolean outLap;
        boolean lapInvalid;
        int lapNum;
        int sector;
        float curLap;
        float lastLap;
        float bestLap;
        boolean hasDelta;
        float delta;
        float s1, s2, s3;
        boolean hasBanner;
        String banner;
        int bannerColor;
        synchronized (simulation) {
            LapTimer lt = simulation.lapTimer;
            timingStarted = lt.isTimingStarted();
            outLap = lt.isOutLap();
            lapInvalid = lt.isLapInvalid();
            lapNum = lt.lapCount() + 1;
            sector = lt.currentSector();
            curLap = lt.currentLapSeconds();
            lastLap = lt.lastLapSeconds();
            bestLap = lt.bestLapSeconds();
            hasDelta = lt.hasLiveDelta();
            delta = lt.liveDeltaSeconds();
            s1 = lt.sectorTime(0);
            s2 = lt.sectorTime(1);
            s3 = lt.lastSectorTime(2);
            hasBanner = lt.hasBanner();
            banner = lt.bannerText();
            bannerColor = lt.bannerColor();
        }

        float l = 450f, t = 112f, r = 774f, b = 294f;
        drawHudCard(canvas, l, t, r, b, 16f, lapInvalid ? 2 : 0);
        label(canvas, "LAP " + lapNum + "  \u2022  S" + (sector + 1),
                l + 16f, t + 26f, 16.5f, CYAN, faceBold, UiCanvas.ALIGN_LEFT);
        if (outLap) {
            label(canvas, "OUT-LAP", r - 16f, t + 26f, 15.5f, ORANGE, faceBold, UiCanvas.ALIGN_RIGHT);
        } else if (lapInvalid) {
            label(canvas, "OFF-TRACK", r - 16f, t + 26f, 15.5f, RED, faceBold, UiCanvas.ALIGN_RIGHT);
        } else if (hasDelta) {
            int dCol = delta <= 0f ? LIME : RED;
            label(canvas, LapTimer.formatDelta(delta), r - 16f, t + 26f, 17f,
                    dCol, faceBold, UiCanvas.ALIGN_RIGHT);
        } else {
            label(canvas, timingStarted ? "FLYING" : "ARMED", r - 16f, t + 26f, 15f,
                    timingStarted ? LIME : MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
        }

        label(canvas, timingStarted ? LapTimer.formatTime(curLap) : "0:00.00",
                l + 16f, t + 74f, 40f, lapInvalid ? ORANGE : WHITE, faceBold, UiCanvas.ALIGN_LEFT);

        fill(canvas, l + 16f, t + 90f, r - 16f, t + 92f, UiCanvas.argb(80, 144, 171, 181));
        label(canvas, "BEST", l + 16f, t + 118f, 15.5f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, Float.isFinite(bestLap) ? LapTimer.formatTime(bestLap) : "--:--.--",
                r - 16f, t + 118f, 17.5f, Float.isFinite(bestLap) ? LIME : MUTED,
                faceBold, UiCanvas.ALIGN_RIGHT);

        label(canvas, "LAST", l + 16f, t + 144f, 15.5f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, lastLap > 0f ? LapTimer.formatTime(lastLap) : "--:--.--",
                r - 16f, t + 144f, 17.5f, WHITE, faceBold, UiCanvas.ALIGN_RIGHT);

        String secLine = "S1 " + (s1 > 0f ? LapTimer.formatTime(s1) : "--:--")
                + "   S2 " + (s2 > 0f ? LapTimer.formatTime(s2) : "--:--")
                + "   S3 " + (s3 > 0f ? LapTimer.formatTime(s3) : "--:--");
        label(canvas, secLine, (l + r) * 0.5f, t + 171f, 13.5f, MUTED,
                faceBold, UiCanvas.ALIGN_CENTER);

        if (hasBanner) {
            float bw = 440f;
            float bl = w * 0.5f - bw * 0.5f;
            float bt = 278f;
            round(canvas, bl, bt, bl + bw, bt + 44f, 14f, UiCanvas.argb(226, 8, 22, 30));
            strokeRound(canvas, bl, bt, bl + bw, bt + 44f, 14f, bannerColor, 2.2f);
            label(canvas, banner, w * 0.5f, bt + 29f, 20f, bannerColor, faceBold, UiCanvas.ALIGN_CENTER);
        }
    }

    private void drawLocalMap(UiCanvas canvas, float width,
                              float carX, float carZ, float carYaw, float speedKmh) {
        float panelR = width - LOCAL_MAP_RIGHT_MARGIN;
        float panelL = panelR - localMapPanelW();
        float panelB = localMapBottom();
        drawHudCard(canvas, panelL, LOCAL_MAP_TOP, panelR, panelB, 16f, 0);
        int heading = ((Math.round((float) Math.toDegrees(carYaw)) + 180) % 360 + 360) % 360;
        String compass = COMPASS_POINTS[((heading + 23) / 45) % 8];
        String mapHeader = RoadNetwork.isCircuitMap() ? "NÜRBURGRING GP" : "LOCAL MAP";
        label(canvas, mapHeader, panelL + 14f, LOCAL_MAP_TOP + 23f, 16f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, compass + "  " + heading + "\u00B0", panelR - 14f, LOCAL_MAP_TOP + 23f,
                15.5f, CYAN, faceBold, UiCanvas.ALIGN_RIGHT);
        float left = panelL + LOCAL_MAP_PAD;
        float top = LOCAL_MAP_TOP + LOCAL_MAP_HEADER_H;
        float right = panelR - LOCAL_MAP_PAD;
        float bottom = top + localMapViewH();
        round(canvas, left, top, right, bottom, 11f, UiCanvas.rgb(22, 50, 54));
        strokeRound(canvas, left, top, right, bottom, 11f,
                UiCanvas.argb(80, 132, 186, 198), 1.4f);
        float playerX = (left + right) * 0.5f;
        float playerY = top + (bottom - top) * 0.55f;
        float scale = updateMinimapScale(speedKmh);
        float halfDiag = (float) Math.hypot(
                Math.max(playerX - left, right - playerX),
                Math.max(playerY - top, bottom - playerY));
        float span = halfDiag + 90f;
        float highwayU = -carX * scale;
        float roadHalf = Simulation.highwayHalfWidth(carZ) * scale;

        canvas.save();
        canvas.clipRect(left, top, right, bottom);

        // Rotate the map around the car by -carYaw so the car stays steady facing UP
        // and the world rotates smoothly with the driving direction.
        canvas.save();
        canvas.translate(playerX, playerY);
        canvas.rotate((float) Math.toDegrees(-carYaw));

        if (RoadNetwork.isCircuitMap()) {
            int segs = NurburgringGpTrack.segmentCount();
            float trackStroke = Math.max(4.5f, 15f * scale);
            float borderStroke = trackStroke + 4f;
            float bound = halfDiag + borderStroke + 12f;
            for (int i = 0; i < segs; i += 2) {
                int j = (i + 2) % segs;
                float u0 = (NurburgringGpTrack.segmentX(i) - carX) * scale;
                float v0 = (NurburgringGpTrack.segmentZ(i) - carZ) * scale;
                float u1 = (NurburgringGpTrack.segmentX(j) - carX) * scale;
                float v1 = (NurburgringGpTrack.segmentZ(j) - carZ) * scale;
                if ((u0 < -bound && u1 < -bound) || (u0 > bound && u1 > bound)
                        || (v0 < -bound && v1 < -bound) || (v0 > bound && v1 > bound)) continue;
                line(canvas, u0, v0, u1, v1, UiCanvas.rgb(22, 34, 38), borderStroke);
                line(canvas, u0, v0, u1, v1, UiCanvas.rgb(86, 102, 108), trackStroke);
            }
            int pitCount = NurburgringGpTrack.pitPointCount();
            float pitStroke = Math.max(2.5f, 9f * scale);
            for (int i = 0; i < pitCount - 1; i++) {
                float u0 = (NurburgringGpTrack.pitPointX(i) - carX) * scale;
                float v0 = (NurburgringGpTrack.pitPointZ(i) - carZ) * scale;
                float u1 = (NurburgringGpTrack.pitPointX(i + 1) - carX) * scale;
                float v1 = (NurburgringGpTrack.pitPointZ(i + 1) - carZ) * scale;
                if ((u0 < -bound && u1 < -bound) || (u0 > bound && u1 > bound)
                        || (v0 < -bound && v1 < -bound) || (v0 > bound && v1 > bound)) continue;
                line(canvas, u0, v0, u1, v1, UiCanvas.rgb(122, 138, 144), pitStroke);
            }
            float sfU = -carX * scale;
            float sfV = -carZ * scale;
            if (Math.abs(sfU) <= bound && Math.abs(sfV) <= bound) {
                line(canvas, sfU - 8f * scale, sfV, sfU + 8f * scale, sfV, RED, 4f);
            }
        } else {
            fill(canvas, highwayU - roadHalf, -span, highwayU + roadHalf, span,
                    UiCanvas.rgb(65, 79, 83));
            fill(canvas, highwayU - 1f, -span, highwayU + 1f, span, ORANGE);
            float junctionV = (-20f - carZ) * scale;
            fill(canvas, (-45f - carX) * scale, junctionV - 6.5f * scale,
                    (45f - carX) * scale, junctionV + 6.5f * scale,
                    UiCanvas.rgb(65, 79, 83));
            float lotLeft = (RoadNetwork.REST_X - RoadNetwork.REST_HALF_X - carX) * scale;
            float lotRight = (RoadNetwork.REST_X + RoadNetwork.REST_HALF_X - carX) * scale;
            float lotTop = (RoadNetwork.REST_Z - RoadNetwork.REST_HALF_Z - carZ) * scale;
            float lotBottom = (RoadNetwork.REST_Z + RoadNetwork.REST_HALF_Z - carZ) * scale;
            fill(canvas, lotLeft, lotTop, lotRight, lotBottom, UiCanvas.rgb(78, 85, 87));
            for (CityDistrict.Building building : CityDistrict.BUILDINGS) {
                float bu = (building.x - carX) * scale;
                float bv = (building.z - carZ) * scale;
                float hw = building.width * .5f * scale;
                float hd = building.depth * .5f * scale;
                if (Math.abs(bu) > halfDiag + hw || Math.abs(bv) > halfDiag + hd) continue;
                fill(canvas, bu - hw, bv - hd, bu + hw, bv + hd, UiCanvas.rgb(42, 60, 66));
            }

            for (int pass = 0; pass < 2; pass++) {
                boolean drawBridges = pass == 1;
                for (int route = 0; route < RoadNetwork.routeCount(); route++) {
                    int kind = RoadNetwork.routeKind(route);
                    if ((kind == RoadNetwork.COUNTY_BRIDGE) != drawBridges) continue;
                    int color = RoadNetwork.routeSurface(route) == RoadNetwork.SURFACE_GRAVEL
                            ? UiCanvas.rgb(163, 133, 91) : kind == RoadNetwork.COUNTY_BRIDGE
                            ? UiCanvas.rgb(126, 154, 159) : UiCanvas.rgb(77, 91, 96);
                    float stroke = Math.max(2f, RoadNetwork.routeHalfWidth(route) * scale * 2f);
                    float bound = halfDiag + stroke;
                    for (int point = 0; point < RoadNetwork.routePointCount(route) - 1; point++) {
                        float u0 = (RoadNetwork.routePointX(route, point) - carX) * scale;
                        float v0 = (RoadNetwork.routePointZ(route, point) - carZ) * scale;
                        float u1 = (RoadNetwork.routePointX(route, point + 1) - carX) * scale;
                        float v1 = (RoadNetwork.routePointZ(route, point + 1) - carZ) * scale;
                        if ((u0 < -bound && u1 < -bound) || (u0 > bound && u1 > bound)
                                || (v0 < -bound && v1 < -bound) || (v0 > bound && v1 > bound)) continue;
                        line(canvas, u0, v0, u1, v1, color, stroke);
                    }
                }
            }
        }
        if (navigator != null && navigator.hasRoute()) {
            synchronized (simulation) {
                if (navigator.hasRoute()) {
                    int wpCount = navigator.waypointCount();
                    int startWp = navigator.nextWaypointIndex();
                    float anchorX = navigator.routeStartX();
                    float anchorZ = navigator.routeStartZ();
                    if (startWp > 0 && startWp < wpCount) {
                        float ax = navigator.waypointX(startWp - 1);
                        float az = navigator.waypointZ(startWp - 1);
                        float bx = navigator.waypointX(startWp);
                        float bz = navigator.waypointZ(startWp);
                        float sdx = bx - ax, sdz = bz - az;
                        float len2 = sdx * sdx + sdz * sdz;
                        if (len2 > 0.01f) {
                            float t = clamp(((carX - ax) * sdx + (carZ - az) * sdz) / len2, 0f, 1f);
                            anchorX = ax + sdx * t;
                            anchorZ = az + sdz * t;
                        }
                    }
                    float prevU = (anchorX - carX) * scale;
                    float prevV = (anchorZ - carZ) * scale;
                    float bound = halfDiag + 16f;
                    for (int i = startWp; i < wpCount; i++) {
                        float nu = (navigator.waypointX(i) - carX) * scale;
                        float nv = (navigator.waypointZ(i) - carZ) * scale;
                        if (!((prevU < -bound && nu < -bound) || (prevU > bound && nu > bound)
                                || (prevV < -bound && nv < -bound) || (prevV > bound && nv > bound))) {
                            line(canvas, prevU, prevV, nu, nv, UiCanvas.argb(120, 45, 216, 222), 10f);
                            line(canvas, prevU, prevV, nu, nv, CYAN, 5f);
                        }
                        prevU = nu;
                        prevV = nv;
                    }
                    float destU = (navigator.destinationX() - carX) * scale;
                    float destV = (navigator.destinationZ() - carZ) * scale;
                    if (wpCount > 0 && Math.hypot(
                            navigator.waypointX(wpCount - 1) - navigator.destinationX(),
                            navigator.waypointZ(wpCount - 1) - navigator.destinationZ()) <= 28f
                            && !((prevU < -bound && destU < -bound) || (prevU > bound && destU > bound)
                            || (prevV < -bound && destV < -bound) || (prevV > bound && destV > bound))) {
                        line(canvas, prevU, prevV, destU, destV, CYAN, 5f);
                    }
                    if (Math.abs(destU) <= bound && Math.abs(destV) <= bound) {
                        circle(canvas, destU, destV, 8.5f, ORANGE);
                        circleStroke(canvas, destU, destV, 11f, WHITE, 2f);
                    }
                }
            }
        }
        for (int i = 0; i < trafficMapCoordinates.length / 2; i++) {
            float trafficX = trafficMapCoordinates[i * 2];
            if (Float.isNaN(trafficX)) continue;
            float trafficZ = trafficMapCoordinates[i * 2 + 1];
            float tu = (trafficX - carX) * scale;
            float tv = (trafficZ - carZ) * scale;
            if (Math.abs(tu) > halfDiag + 8f || Math.abs(tv) > halfDiag + 8f) continue;
            circle(canvas, tu, tv, 5.5f, ORANGE);
        }
        for (int i = 0; i < remoteActive.length; i++) {
            if (!remoteActive[i]) continue;
            float rx = remoteMapCoordinates[i * 3];
            float rz = remoteMapCoordinates[i * 3 + 2];
            float ru = (rx - carX) * scale;
            float rv = (rz - carZ) * scale;
            if (Math.abs(ru) > halfDiag + 12f || Math.abs(rv) > halfDiag + 12f) continue;
            circle(canvas, ru, rv, 8.5f, WHITE);
            circle(canvas, ru, rv, 6.5f, LIME);
        }
        canvas.restore();

        // Steady player marker pointing straight UP (direction of travel)
        circle(canvas, playerX, playerY, 9f, CYAN);
        circleStroke(canvas, playerX, playerY, 10f, UiCanvas.argb(180, 6, 23, 31), 2f);
        line(canvas, playerX, playerY, playerX, playerY - 20f, WHITE, 4f);
        line(canvas, playerX - 6.5f, playerY - 10.5f, playerX, playerY - 20f, WHITE, 3.2f);
        line(canvas, playerX + 6.5f, playerY - 10.5f, playerX, playerY - 20f, WHITE, 3.2f);

        // Orbiting upright North indicator around the minimap border (+Z is North)
        float northDirX = (float) Math.sin(carYaw);
        float northDirY = (float) Math.cos(carYaw);
        float insetX = (northDirX >= 0f ? right - playerX : playerX - left) - 15f;
        float insetY = (northDirY >= 0f ? bottom - playerY : playerY - top) - 15f;
        float edgeT = Math.min(
                Math.abs(northDirX) > 1e-4f ? insetX / Math.abs(northDirX) : 1e6f,
                Math.abs(northDirY) > 1e-4f ? insetY / Math.abs(northDirY) : 1e6f);
        float northX = playerX + northDirX * edgeT;
        float northY = playerY + northDirY * edgeT;
        circle(canvas, northX, northY, 11.5f, UiCanvas.argb(205, 6, 23, 31));
        circleStroke(canvas, northX, northY, 11.5f, UiCanvas.argb(160, 255, 172, 68), 1.5f);
        label(canvas, "N", northX, northY + 5.5f, 15f, ORANGE,
                faceBold, UiCanvas.ALIGN_CENTER);

        canvas.restore();

        int metres = Math.round((float) Math.hypot(carX, carZ - 15f));
        String distance = metres >= 1000 ?
                (metres / 1000) + "." + (metres % 1000 / 100) + " KM" :
                metres + " M";
        float footerY = panelB - 9f;
        label(canvas, "START  " + distance, panelL + 14f, footerY,
                15f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "TAP MAP", panelR - 14f, footerY,
                13.5f, MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private void drawVirtualMirrorBezel(UiCanvas canvas, float width) {
        float left = width * 0.5f - VIRTUAL_MIRROR_W * 0.5f;
        float right = left + VIRTUAL_MIRROR_W;
        float top = VIRTUAL_MIRROR_TOP;
        float bottom = top + VIRTUAL_MIRROR_H;
        // Transparent center lets the live WebGL rear-view camera show cleanly through.
        strokeRound(canvas, left + 2f, top + 2f, right - 2f, bottom - 2f,
                14f, UiCanvas.argb(242, 7, 19, 26), 11f);
        strokeRound(canvas, left - 3f, top - 3f, right + 3f, bottom + 3f,
                16f, UiCanvas.argb(120, 45, 216, 222), 1.8f);
        float tagHalf = 56f;
        round(canvas, width * 0.5f - tagHalf, top - 9f, width * 0.5f + tagHalf, top + 9f,
                8f, UiCanvas.argb(235, 8, 22, 30));
        strokeRound(canvas, width * 0.5f - tagHalf, top - 9f, width * 0.5f + tagHalf, top + 9f,
                8f, UiCanvas.argb(115, 45, 216, 222), 1.3f);
        label(canvas, "REAR VIEW", width * 0.5f, top + 4.5f, 12f, CYAN,
                faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawNavigationHud(UiCanvas canvas, float width) {
        RouteNavigator route = navigator;
        boolean hasActiveRoute = route != null && route.hasRoute();
        if (!hasActiveRoute && navArrivedToastSeconds <= 0f) return;

        float left = width * 0.5f + VIRTUAL_MIRROR_W * 0.5f + 16f;
        float right = width - LOCAL_MAP_RIGHT_MARGIN - localMapPanelW() - 14f;
        if (right - left < 316f) {
            left = right - 316f;
        }
        float top = VIRTUAL_MIRROR_TOP;
        float bottom = VIRTUAL_MIRROR_TOP + VIRTUAL_MIRROR_H;

        if (!hasActiveRoute) {
            float fade = clamp(navArrivedToastSeconds / 0.55f, 0f, 1f);
            int bgA = Math.round(176f * fade);
            int borderA = Math.round(115f * fade);
            int iconBgA = Math.round(215f * fade);
            int accentFade = UiCanvas.argb(Math.round(255f * fade), 82, 242, 155);
            int whiteFade = UiCanvas.argb(Math.round(255f * fade), 236, 247, 249);
            int mutedFade = UiCanvas.argb(Math.round(220f * fade), 144, 171, 181);

            round(canvas, left, top, right, bottom, 16f, UiCanvas.argb(bgA, 7, 24, 28));
            strokeRound(canvas, left, top, right, bottom, 16f,
                    UiCanvas.argb(borderA, 82, 242, 155), 1.6f);
            round(canvas, left + 1.5f, top + 14f, left + 5f, bottom - 14f, 2f, accentFade);

            float iconL = left + 18f;
            float iconT = top + 25f;
            float iconSize = 102f;
            round(canvas, iconL, iconT, iconL + iconSize, iconT + iconSize, 14f,
                    UiCanvas.argb(iconBgA, 11, 38, 36));
            strokeRound(canvas, iconL, iconT, iconL + iconSize, iconT + iconSize, 14f,
                    UiCanvas.argb(borderA, 82, 242, 155), 1.5f);
            drawNavigationArrow(canvas, iconL + iconSize * 0.5f, iconT + iconSize * 0.5f,
                    0f, true, accentFade);

            float textL = iconL + iconSize + 18f;
            label(canvas, navArrivedDestination, textL, top + 40f,
                    18f, accentFade, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "ARRIVED", textL, top + 84f,
                    27f, whiteFade, faceBold, UiCanvas.ALIGN_LEFT);
            label(canvas, "ROUTE CLEARED", textL, top + 122f,
                    16.5f, mutedFade, faceBold, UiCanvas.ALIGN_LEFT);
            return;
        }

        boolean arrived = route.hasArrived();
        float turnAngle = route.turnAngleRadians();
        int accent = arrived ? LIME : CYAN;

        drawHudCard(canvas, left, top, right, bottom, 16f, accent);

        // Left graphical turn-arrow badge
        float iconL = left + 18f;
        float iconT = top + 25f;
        float iconSize = 102f;
        round(canvas, iconL, iconT, iconL + iconSize, iconT + iconSize, 14f,
                UiCanvas.argb(215, 11, 34, 44));
        strokeRound(canvas, iconL, iconT, iconL + iconSize, iconT + iconSize, 14f,
                UiCanvas.argb(110, arrived ? 82 : 45, arrived ? 242 : 216, arrived ? 155 : 222), 1.5f);
        drawNavigationArrow(canvas, iconL + iconSize * 0.5f, iconT + iconSize * 0.5f,
                turnAngle, arrived, accent);

        // Right concise text & distance
        float textL = iconL + iconSize + 18f;
        label(canvas, route.destinationName(), textL, top + 40f,
                18f, accent, faceBold, UiCanvas.ALIGN_LEFT);
        String shortCue = arrived ? "ARRIVED"
                : turnAngle > 1.45f ? "U-TURN RIGHT"
                : turnAngle < -1.45f ? "U-TURN LEFT"
                : turnAngle > 0.35f ? "TURN RIGHT"
                : turnAngle < -0.35f ? "TURN LEFT" : "STRAIGHT AHEAD";
        label(canvas, shortCue, textL, top + 84f,
                27f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, arrived ? "0 M" : formatRouteDistance(route.distanceRemainingMetres()),
                textL, top + 124f, 24f, ORANGE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, "TAP FOR MAP", right - 18f, top + 123f,
                14.5f, MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private void drawNavigationArrow(UiCanvas canvas, float cx, float cy,
                                     float angle, boolean arrived, int color) {
        if (arrived) {
            circleStroke(canvas, cx, cy, 24f, color, 5f);
            circle(canvas, cx, cy, 9f, color);
            return;
        }
        if (angle > 1.45f || angle < -1.45f) {
            // U-turn arrow
            float dir = angle > 0f ? 1f : -1f;
            float x0 = cx - dir * 16f;
            float x1 = cx + dir * 16f;
            line(canvas, x0, cy + 26f, x0, cy - 10f, color, 6f);
            canvas.strokeArc(cx - 16f, cy - 26f, cx + 16f, cy + 6f, 180f, 180f, color, 6f);
            line(canvas, x1, cy - 10f, x1, cy + 20f, color, 6f);
            line(canvas, x1 - 12f, cy + 8f, x1, cy + 22f, color, 5.5f);
            line(canvas, x1 + 12f, cy + 8f, x1, cy + 22f, color, 5.5f);
        } else if (angle > 0.35f) {
            // Right turn elbow arrow
            line(canvas, cx - 16f, cy + 28f, cx - 16f, cy - 8f, color, 6.5f);
            line(canvas, cx - 18f, cy - 8f, cx + 22f, cy - 8f, color, 6.5f);
            line(canvas, cx + 8f, cy - 22f, cx + 24f, cy - 8f, color, 6f);
            line(canvas, cx + 8f, cy + 6f, cx + 24f, cy - 8f, color, 6f);
        } else if (angle < -0.35f) {
            // Left turn elbow arrow
            line(canvas, cx + 16f, cy + 28f, cx + 16f, cy - 8f, color, 6.5f);
            line(canvas, cx + 18f, cy - 8f, cx - 22f, cy - 8f, color, 6.5f);
            line(canvas, cx - 8f, cy - 22f, cx - 24f, cy - 8f, color, 6f);
            line(canvas, cx - 8f, cy + 6f, cx - 24f, cy - 8f, color, 6f);
        } else {
            // Straight ahead arrow
            line(canvas, cx, cy + 28f, cx, cy - 24f, color, 6.5f);
            line(canvas, cx - 16f, cy - 8f, cx, cy - 26f, color, 6f);
            line(canvas, cx + 16f, cy - 8f, cx, cy - 26f, color, 6f);
        }
    }

    private void drawGauge(UiCanvas canvas, float cx, float cy, float speed,
                           float rpm, int gear, int vehicleType, int ecuStage,
                           int transMode, boolean ignitionOn,
                           boolean engineRunning, float starterSeconds,
                           float engineHealth, boolean launchControlActive) {
        float redline = (vehicleType == 1 ? 6200f :
                vehicleType == 2 ? 7600f : 7200f) + ecuStage * 100f;
        float rpmFraction = clamp(rpm / redline, 0f, 1f);
        int rpmArcColor = !ignitionOn ? MUTED
                : rpm >= redline * 0.94f ? RED
                : rpm >= redline * 0.86f ? ORANGE : CYAN;
        float outerR = 152f;
        float arcR = 128f;
        float startDeg = 162f;
        float sweepDeg = 216f;

        // Smoked glass dial housing + subtle metallic outer bezel
        circle(canvas, cx, cy, outerR, UiCanvas.argb(202, 6, 18, 26));
        circleStroke(canvas, cx, cy, outerR - 1f, UiCanvas.argb(110, 96, 146, 160), 2.4f);
        circleStroke(canvas, cx, cy, 108f, UiCanvas.argb(38, 180, 213, 219), 1.4f);

        // Background track & redline zone
        canvas.strokeArc(cx - arcR, cy - arcR, cx + arcR, cy + arcR,
                startDeg, sweepDeg, UiCanvas.argb(115, 58, 86, 96), 11f);
        canvas.strokeArc(cx - arcR, cy - arcR, cx + arcR, cy + arcR,
                startDeg + 0.86f * sweepDeg, 0.14f * sweepDeg,
                UiCanvas.argb(170, 248, 103, 91), 11f);

        // Radial 1000-RPM tick marks
        int maxThousand = (int) Math.floor(redline / 1000f);
        for (int t = 0; t <= maxThousand; t++) {
            float frac = clamp((t * 1000f) / redline, 0f, 1f);
            float rad = (float) Math.toRadians(startDeg + frac * sweepDeg);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            int tickColor = frac >= 0.86f ? RED : UiCanvas.argb(150, 198, 224, 232);
            line(canvas, cx + cos * 110f, cy + sin * 110f,
                    cx + cos * 120f, cy + sin * 120f, tickColor, 2.2f);
        }

        // Glowing active RPM arc + live tip dot
        if (rpmFraction > 0.005f) {
            int glowColor = !ignitionOn ? UiCanvas.argb(35, 144, 171, 181)
                    : rpm >= redline * 0.94f ? UiCanvas.argb(58, 248, 103, 91)
                    : rpm >= redline * 0.86f ? UiCanvas.argb(58, 255, 172, 68)
                    : UiCanvas.argb(54, 45, 216, 222);
            canvas.strokeArc(cx - arcR, cy - arcR, cx + arcR, cy + arcR,
                    startDeg, rpmFraction * sweepDeg, glowColor, 22f);
            canvas.strokeArc(cx - arcR, cy - arcR, cx + arcR, cy + arcR,
                    startDeg, rpmFraction * sweepDeg, rpmArcColor, 13f);
            float tipRad = (float) Math.toRadians(startDeg + rpmFraction * sweepDeg);
            float tipX = cx + (float) Math.cos(tipRad) * arcR;
            float tipY = cy + (float) Math.sin(tipRad) * arcR;
            circle(canvas, tipX, tipY, 7.5f, WHITE);
            circleStroke(canvas, tipX, tipY, 8.5f, rpmArcColor, 2.2f);
        }

        // Digital speed center readout
        label(canvas, Integer.toString(Math.round(speed)), cx, cy + 8f,
                68f, WHITE, faceNarrow, UiCanvas.ALIGN_CENTER);
        label(canvas, "KM/H", cx, cy + 38f, 16.5f, CYAN, faceBold, UiCanvas.ALIGN_CENTER);

        // Live RPM / engine status tucked cleanly opposite the bottom-left gear pod
        String rpmLabel = !ignitionOn ? "IGN OFF"
                : starterSeconds > 0f ? "STARTING"
                : !engineRunning ? (engineHealth < 0.07f ? "STALLED" : "HOLD START")
                : launchControlActive ? "LAUNCH CTRL"
                : Math.round(rpm) + " RPM";
        int rpmColor = !ignitionOn ? RED
                : starterSeconds > 0f ? ORANGE
                : !engineRunning ? (engineHealth < 0.07f ? RED : ORANGE)
                : launchControlActive ? UiCanvas.argb(255, 255, 206, 68)
                : MUTED;
        label(canvas, rpmLabel, cx + 28f, cy + 94f, 18.5f, rpmColor,
                faceBold, UiCanvas.ALIGN_CENTER);

        // Integrated Gear + Transmission Mode pod at the bottom-left of the circle
        float podL = cx - 160f;
        float podT = cy + 54f;
        float podR = cx - 50f;
        float podB = cy + 144f;
        float podCx = (podL + podR) * 0.5f;
        boolean manual = transMode == GearboxModel.MODE_MANUAL;
        boolean sport = transMode == GearboxModel.MODE_AUTO_SPORT;
        int sportGold = UiCanvas.argb(255, 255, 206, 68);
        int podBorder = !ignitionOn ? UiCanvas.argb(110, 144, 171, 181)
                : manual ? ORANGE : sport ? sportGold : CYAN;
        int gearColor = !ignitionOn ? MUTED
                : gear < 0 ? RED
                : manual ? ORANGE : sport ? sportGold : WHITE;
        round(canvas, podL, podT, podR, podB, 16f, UiCanvas.argb(236, 9, 25, 34));
        strokeRound(canvas, podL, podT, podR, podB, 16f, podBorder, 2.2f);
        fill(canvas, podL + 16f, podT + 1f, podR - 16f, podT + 3.2f, podBorder);
        label(canvas, gear < 0 ? "R" : gear == 0 ? "N" : Integer.toString(gear),
                podCx, podT + 48f, 40f, gearColor, faceBold, UiCanvas.ALIGN_CENTER);
        fill(canvas, podL + 16f, podT + 60f, podR - 16f, podT + 61.5f,
                UiCanvas.argb(72, 144, 171, 181));
        String modeLabel = manual ? "SEQ" : sport ? "SPORT" : "AUTO D";
        label(canvas, modeLabel, podCx, podT + 82f,
                15.5f, !ignitionOn ? MUTED : manual ? ORANGE : sport ? sportGold : CYAN,
                faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawDrivingControls(UiCanvas canvas, String shiftWarning,
                                     float shiftWarningSeconds, boolean parkingBrakeLatched,
                                     boolean showSteer, boolean showPedals,
                                     boolean showHandbrake, boolean showShifter) {
        float h = canvasHeight;
        float w = canvasWidth;
        if (renderer.isFreeCameraActive()) {
            round(canvas, w * 0.5f - 620f, h - 66f, w * 0.5f + 620f, h - 18f, 18f,
                    UiCanvas.argb(170, 6, 23, 31));
            strokeRound(canvas, w * 0.5f - 620f, h - 66f, w * 0.5f + 620f, h - 18f, 18f,
                    UiCanvas.argb(115, 45, 216, 222), 1.6f);
            label(canvas,
                    "FREE CAM  \u2022  WASD / LS: FLY  \u2022  Q/E or LT/RT: DOWN/UP  \u2022  SHIFT: FAST  \u2022  DRAG / RS: LOOK  \u2022  C: RETURN",
                    w * 0.5f, h - 35f, 16.5f, CYAN, faceBold, UiCanvas.ALIGN_CENTER);
            return;
        }
        if (controlMode == CONTROLS_KEYBOARD) {
            return;
        }
        if (controlMode == CONTROLS_GAMEPAD) {
            if (showSteer) {
                canvas.save();
                canvas.translate(activeHudOffsetX(HUD_CONTROLS), activeHudOffsetY(HUD_CONTROLS));
                drawGamepadDrivingHud(canvas, shiftWarning, shiftWarningSeconds, parkingBrakeLatched);
                canvas.restore();
            }
            return;
        }
        if (showSteer) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_CONTROLS), activeHudOffsetY(HUD_CONTROLS));
            float leftX = steerLeftX();
            float rightX = steerRightX();
            float steerY = h - 180f;
            if (controlMode == CONTROLS_BUTTONS) {
                control(canvas, leftX, steerY, 100f, "<", leftPressed, CYAN);
                control(canvas, rightX, steerY, 100f, ">", rightPressed, CYAN);
            } else if (controlMode == CONTROLS_WHEEL) {
                float x = 275f;
                float y = h - 210f;
                circle(canvas, x, y, 153f, UiCanvas.argb(145, 6, 24, 34));
                circleStroke(canvas, x, y, 137f, CYAN, 8f);
                circleStroke(canvas, x, y, 44f, CYAN, 6.5f);
                line(canvas, x, y - 44f, x, y - 135f, CYAN, 7.5f);
                line(canvas, x - 39f, y + 20f, x - 121f, y + 64f, CYAN, 7.5f);
                line(canvas, x + 39f, y + 20f, x + 121f, y + 64f, CYAN, 7.5f);
                label(canvas, "STEER", x, y + 190f, 19f, MUTED, faceBold,
                        UiCanvas.ALIGN_CENTER);
            } else if (controlMode == CONTROLS_SLIDER) {
                float left = steeringSliderLeft();
                float right = steeringSliderRight();
                float y = steeringSliderY();
                float center = (left + right) * 0.5f;
                float thumb = center + sliderSteer * (right - left) * 0.5f;
                drawHudCard(canvas, 45f, h - 284f, 525f, h - 112f, 22f, CYAN);
                label(canvas, "STEERING SLIDER", center, h - 242f, 20f, WHITE,
                        faceBold, UiCanvas.ALIGN_CENTER);
                round(canvas, left, y - 8f, right, y + 8f, 8f,
                        UiCanvas.argb(220, 72, 107, 113));
                line(canvas, center, y - 24f, center, y + 24f, WHITE, 2.5f);
                if (sliderSteer != 0f) {
                    round(canvas, Math.min(center, thumb), y - 8f,
                            Math.max(center, thumb), y + 8f, 8f, CYAN);
                }
                circle(canvas, thumb, y, 28f, CYAN);
                circleStroke(canvas, thumb, y, 29f, WHITE, 2f);
                label(canvas, "L", left - 24f, y + 8f, 18f, MUTED,
                        faceBold, UiCanvas.ALIGN_CENTER);
                label(canvas, "R", right + 24f, y + 8f, 18f, MUTED,
                        faceBold, UiCanvas.ALIGN_CENTER);
            } else {
                // Tilt steering indicator: tucked neatly beside left shift buttons when sequential
                float tiltL = manualGearbox ? 232f : 28f;
                float tiltR = manualGearbox ? 520f : 386f;
                float tiltT = h - 196f;
                float tiltB = h - 86f;
                float tiltCx = (tiltL + tiltR) * 0.5f;
                drawHudCard(canvas, tiltL, tiltT, tiltR, tiltB, 18f, CYAN);
                label(canvas, "TILT STEER", tiltCx, tiltT + 38f, 20f, WHITE,
                        faceBold, UiCanvas.ALIGN_CENTER);
                slimMeter(canvas, tiltL + 26f, tiltT + 64f, tiltR - 26f,
                        (tiltSteer + 1f) * 0.5f, CYAN);
                line(canvas, tiltCx, tiltT + 58f, tiltCx, tiltT + 82f, WHITE, 2f);
            }
            canvas.restore();
        }
        if (showPedals) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_PEDALS), activeHudOffsetY(HUD_PEDALS));
            control(canvas, brakeX(), h - 180f, 104f, "BRAKE", brakePressed, RED);
            label(canvas, manualGearbox ? "STOP" : "REVERSE", brakeX(), h - 126f, 16f, WHITE,
                    faceBold, UiCanvas.ALIGN_CENTER);
            control(canvas, gasX(), h - 180f, 119f, "GO", gasPressed, CYAN);
            canvas.restore();
        }
        if (showHandbrake) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_HANDBRAKE), activeHudOffsetY(HUD_HANDBRAKE));
            control(canvas, w - 190f, h - 425f, 74f, parkingBrakeLatched ? "PARK" : "HB",
                    handbrakePressed || parkingBrakeLatched, parkingBrakeLatched ? RED : ORANGE);
            label(canvas, parkingBrakeLatched ? "PARKING BRAKE" : "HANDBRAKE",
                    w - 190f, h - 333f, 15.5f, parkingBrakeLatched ? RED : MUTED,
                    faceBold, UiCanvas.ALIGN_CENTER);
            canvas.restore();
        }
        if (manualGearbox && showShifter) {
            canvas.save();
            canvas.translate(activeHudOffsetX(HUD_SHIFTER), activeHudOffsetY(HUD_SHIFTER));
            float sx = shiftX();
            float sr = shiftButtonRadius();
            control(canvas, sx, shiftUpY(), sr, "UP", false, CYAN);
            control(canvas, sx, shiftDownY(), sr, "DOWN", false, ORANGE);
            label(canvas, "SHIFT", sx, shiftUpY() - sr - 14f,
                    15.5f, MUTED, faceBold, UiCanvas.ALIGN_CENTER);
            if (shiftWarningSeconds > 0f) {
                float warnX = controlMode == CONTROLS_TILT ? 376f : sx;
                float warnY = controlMode == CONTROLS_TILT ? h - 216f : shiftUpY() - sr - 42f;
                label(canvas, shiftWarning, warnX, warnY,
                        18f, ORANGE, faceBold, UiCanvas.ALIGN_CENTER);
            }
            canvas.restore();
        }
    }

    private void drawGamepadDrivingHud(UiCanvas canvas, String shiftWarning,
                                       float shiftWarningSeconds, boolean parkingBrakeLatched) {
        float h = canvasHeight;
        float w = canvasWidth;
        float left = 45f;
        float top = h - 224f;
        float right = 495f;
        float bottom = h - 76f;
        round(canvas, left, top, right, bottom, 22f, UiCanvas.argb(150, 6, 23, 31));
        strokeRound(canvas, left, top, right, bottom, 22f,
                gamepadConnected ? UiCanvas.argb(135, 82, 242, 155)
                        : UiCanvas.argb(145, 255, 172, 68), 2f);
        circle(canvas, left + 26f, top + 28f, 6.5f, gamepadConnected ? LIME : ORANGE);
        label(canvas, gamepadConnected ? "GAMEPAD" : "NO GAMEPAD",
                left + 44f, top + 35f, 20f, gamepadConnected ? LIME : ORANGE,
                faceBold, UiCanvas.ALIGN_LEFT);
        if (parkingBrakeLatched) {
            label(canvas, "PARK BRAKE", right - 22f, top + 35f, 19f,
                    RED, faceBold, UiCanvas.ALIGN_RIGHT);
        } else if (gamepadHandbrakePreview > 0.5f) {
            label(canvas, "HANDBRAKE", right - 22f, top + 35f, 19f,
                    ORANGE, faceBold, UiCanvas.ALIGN_RIGHT);
        } else if (manualGearbox) {
            label(canvas, "A / X SHIFT", right - 22f, top + 35f, 18f,
                    MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
        } else {
            label(canvas, "A / X  D·N·R", right - 22f, top + 35f, 18f,
                    MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
        }
        // Steer bar centered
        float barLeft = left + 108f;
        float barRight = right - 24f;
        float barCenter = (barLeft + barRight) * 0.5f;
        label(canvas, "STEER", left + 22f, top + 74f, 17f, MUTED,
                faceBold, UiCanvas.ALIGN_LEFT);
        round(canvas, barLeft, top + 59f, barRight, top + 73f, 7f,
                UiCanvas.argb(192, 60, 84, 90));
        line(canvas, barCenter, top + 55f, barCenter, top + 77f, WHITE, 2f);
        if (Math.abs(gamepadSteerPreview) > 0.01f) {
            float steerEnd = barCenter + gamepadSteerPreview * (barRight - barCenter);
            round(canvas, Math.min(barCenter, steerEnd), top + 59f,
                    Math.max(barCenter, steerEnd), top + 73f, 7f, CYAN);
        }
        // Throttle & Brake bars
        float halfGap = 14f;
        float midX = (barLeft + barRight) * 0.5f;
        label(canvas, "RT / LT", left + 22f, top + 118f, 17f, MUTED,
                faceBold, UiCanvas.ALIGN_LEFT);
        meter(canvas, barLeft, top + 101f, midX - halfGap * 0.5f,
                gamepadThrottlePreview, LIME);
        meter(canvas, midX + halfGap * 0.5f, top + 101f, barRight,
                gamepadBrakePreview, RED);
        if ((manualGearbox || controlMode == CONTROLS_GAMEPAD)
                && shiftWarningSeconds > 0f && shiftWarning != null) {
            label(canvas, shiftWarning, (left + right) * 0.5f, top - 16f,
                    20f, ORANGE, faceBold, UiCanvas.ALIGN_CENTER);
        }
    }

    private void drawFovBadge(UiCanvas canvas, float centerX, float top) {
        float halfW = 152f;
        float bottom = top + 64f;
        round(canvas, centerX - halfW, top, centerX + halfW, bottom, 18f,
                UiCanvas.argb(215, 8, 34, 44));
        strokeRound(canvas, centerX - halfW, top, centerX + halfW, bottom, 18f,
                CYAN, 2.2f);
        String text = "FOV  " + Math.round(fovToastDegrees) + "\u00B0"
                + (fovToastDefault ? "  DEF" : "");
        label(canvas, text, centerX, top + 31f, 22f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);
        float frac = clamp((fovToastDegrees - GameRenderer.MIN_FOV)
                / (GameRenderer.MAX_FOV - GameRenderer.MIN_FOV), 0f, 1f);
        float barL = centerX - halfW + 24f;
        float barR = centerX + halfW - 24f;
        round(canvas, barL, top + 43f, barR, top + 53f, 5f,
                UiCanvas.argb(175, 58, 86, 94));
        if (frac > 0f) {
            round(canvas, barL, top + 43f, barL + (barR - barL) * frac, top + 53f,
                    5f, CYAN);
        }
    }

    private void drawRewindBadge(UiCanvas canvas, float centerX, float top) {
        float halfW = 168f;
        float bottom = top + 64f;
        round(canvas, centerX - halfW, top, centerX + halfW, bottom, 18f,
                UiCanvas.argb(226, 48, 28, 10));
        strokeRound(canvas, centerX - halfW, top, centerX + halfW, bottom, 18f,
                ORANGE, 2.4f);
        String text = rewindAtStart ? "\u00AB TRAIL START" : "\u00AB REWINDING";
        label(canvas, text, centerX, top + 31f, 22f, ORANGE, faceBold, UiCanvas.ALIGN_CENTER);
        float barL = centerX - halfW + 24f;
        float barR = centerX + halfW - 24f;
        round(canvas, barL, top + 43f, barR, top + 53f, 5f,
                UiCanvas.argb(175, 96, 62, 24));
        if (rewindTrailFraction > 0f) {
            round(canvas, barL, top + 43f,
                    barL + (barR - barL) * clamp(rewindTrailFraction, 0f, 1f),
                    top + 53f, 5f, ORANGE);
        }
    }

    private void drawHudResetTopPill(UiCanvas canvas, float x, float pillW) {
        int bg = rewindingActive ? UiCanvas.argb(225, 110, 62, 12) : UiCanvas.argb(178, 13, 33, 42);
        int border = (rewindingActive || resetButtonPressed)
                ? ORANGE : UiCanvas.argb(95, 132, 186, 198);
        round(canvas, x, 24f, x + pillW, 82f, 14f, bg);
        if (resetButtonPressed && !rewindingActive && resetHoldProgress > 0.01f) {
            float fillRight = x + pillW * clamp(resetHoldProgress, 0f, 1f);
            round(canvas, x, 24f, Math.max(x + 14f, fillRight), 82f, 14f,
                    UiCanvas.argb(145, 255, 172, 68));
        }
        strokeRound(canvas, x, 24f, x + pillW, 82f, 14f, border,
                (rewindingActive || resetButtonPressed) ? 2.4f : 1.5f);
        label(canvas, rewindingActive ? "REWIND" : "RESET", x + pillW * 0.5f, 60f, 18.5f,
                rewindingActive ? ORANGE : WHITE, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawHudHornTopPill(UiCanvas canvas, float x, float pillW) {
        int bg = hornActive ? UiCanvas.argb(232, 118, 72, 12) : UiCanvas.argb(178, 13, 33, 42);
        int border = hornActive ? ORANGE : UiCanvas.argb(105, 45, 216, 222);
        round(canvas, x, 24f, x + pillW, 82f, 14f, bg);
        strokeRound(canvas, x, 24f, x + pillW, 82f, 14f, border, hornActive ? 2.4f : 1.5f);
        fill(canvas, x + 14f, 25f, x + pillW - 14f, 26.2f, UiCanvas.argb(38, 224, 248, 252));
        label(canvas, "HORN", x + pillW * 0.5f, 60f, 18.5f,
                hornActive ? WHITE : CYAN, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawHudTopPill(UiCanvas canvas, float x, float pillW, String text, int color) {
        int border = color == ORANGE ? UiCanvas.argb(120, 255, 172, 68)
                : color == CYAN ? UiCanvas.argb(105, 45, 216, 222)
                : UiCanvas.argb(95, 160, 198, 208);
        round(canvas, x, 24f, x + pillW, 82f, 14f, UiCanvas.argb(178, 13, 33, 42));
        strokeRound(canvas, x, 24f, x + pillW, 82f, 14f, border, 1.5f);
        fill(canvas, x + 14f, 25f, x + pillW - 14f, 26.2f, UiCanvas.argb(38, 224, 248, 252));
        label(canvas, text, x + pillW * 0.5f, 60f, 18.5f, color, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawTopPill(UiCanvas canvas, float x, String text, int color) {
        int border = color == ORANGE ? UiCanvas.argb(120, 255, 172, 68)
                : UiCanvas.argb(100, 45, 216, 222);
        round(canvas, x, 37f, x + 156f, 96f, 16f, UiCanvas.argb(182, 13, 33, 42));
        strokeRound(canvas, x, 37f, x + 156f, 96f, 16f, border, 1.8f);
        label(canvas, text, x + 78f, 75f, 19.5f, color, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void control(UiCanvas canvas, float x, float y, float r, String text,
                         boolean pressed, int accent) {
        circle(canvas, x, y, r, pressed ? UiCanvas.argb(215, 23, 75, 84) :
                UiCanvas.argb(156, 7, 22, 31));
        circleStroke(canvas, x, y, r - 10f, UiCanvas.argb(42, 220, 245, 250), 1.6f);
        circleStroke(canvas, x, y, r - 2.5f, pressed ? WHITE : accent, pressed ? 6f : 3.5f);
        label(canvas, text, x, y + (text.length() == 1 ? 21f : 10f),
                text.length() == 1 ? 62f : (r < 74f ? 23f : 26f),
                pressed ? WHITE : accent, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void menuButton(UiCanvas canvas, float l, float t, float r, float b,
                            String title, String caption, boolean primary) {
        round(canvas, l, t, r, b, 25f, primary ? UiCanvas.argb(231, 23, 121, 128) : PANEL);
        strokeRound(canvas, l, t, r, b, 25f, primary ? CYAN :
                UiCanvas.argb(110, 91, 139, 148), 2f);
        fill(canvas, l + 1f, t + 18f, l + 8f, b - 18f, primary ? WHITE : CYAN);
        label(canvas, title, l + 36f, t + (b - t) * 0.53f, 35f, WHITE,
                faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, caption, r - 31f, t + (b - t) * 0.54f, 18f,
                primary ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_RIGHT);
    }

    private void pill(UiCanvas canvas, float l, float t, float r, float b,
                      String text, boolean primary) {
        round(canvas, l, t, r, b, 21f, primary ? UiCanvas.rgb(23, 121, 128) : PANEL);
        strokeRound(canvas, l, t, r, b, 21f, primary ? CYAN :
                UiCanvas.argb(130, 98, 143, 153), 2f);
        label(canvas, text, (l + r) * 0.5f, (t + b) * 0.5f + 10f,
                26f, WHITE, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void upgradeStep(UiCanvas canvas, float l, float t, float r, float b,
                             String text, boolean enabled) {
        round(canvas, l, t, r, b, 21f,
                enabled ? UiCanvas.rgb(23, 121, 128) : UiCanvas.argb(130, 22, 42, 49));
        strokeRound(canvas, l, t, r, b, 21f,
                enabled ? CYAN : UiCanvas.argb(80, 98, 143, 153), 2f);
        label(canvas, text, (l + r) * 0.5f, (t + b) * 0.5f + 11f,
                33f, enabled ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
    }

    private void drawCompactSettingCard(UiCanvas canvas, float l, float t, float r, float b,
                                        String title, String subtitle) {
        round(canvas, l, t, r, b, 15f, PANEL);
        strokeRound(canvas, l, t, r, b, 15f, UiCanvas.argb(65, 118, 155, 166), 1.5f);
        label(canvas, title, l + 24f, t + 25f, 20.5f, WHITE, faceBold, UiCanvas.ALIGN_LEFT);
        label(canvas, subtitle, l + 24f, t + 47f, 14f, MUTED, face, UiCanvas.ALIGN_LEFT);
    }

    private void compactOptionRow(UiCanvas canvas, float x, float y, String[] labels, int selected) {
        float step = labels.length == 4 ? 260f : 340f;
        float width = labels.length == 4 ? 245f : 310f;
        for (int i = 0; i < labels.length; i++) {
            float left = x + i * step;
            float right = left + width;
            round(canvas, left, y, right, y + 42f, 12f,
                    i == selected ? UiCanvas.rgb(20, 103, 111) : PANEL);
            strokeRound(canvas, left, y, right, y + 42f, 12f,
                    i == selected ? CYAN : UiCanvas.argb(90, 98, 143, 153), 2f);
            label(canvas, labels[i], (left + right) * 0.5f, y + 28f,
                    19.5f, i == selected ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
        }
    }

    private void compactOptionTwo(UiCanvas canvas, float x, float y, String first,
                                  String second, boolean selectedSecond) {
        for (int i = 0; i < 2; i++) {
            float left = x + i * 510f;
            float right = left + 475f;
            boolean selected = selectedSecond == (i == 1);
            round(canvas, left, y, right, y + 42f, 12f,
                    selected ? UiCanvas.rgb(20, 103, 111) : PANEL);
            strokeRound(canvas, left, y, right, y + 42f, 12f,
                    selected ? CYAN : UiCanvas.argb(90, 98, 143, 153), 2f);
            label(canvas, i == 0 ? first : second, (left + right) * .5f,
                    y + 28f, 19.5f, selected ? WHITE : MUTED,
                    faceBold, UiCanvas.ALIGN_CENTER);
        }
    }

    private void optionRow(UiCanvas canvas, float x, float y, String[] labels, int selected) {
        float step = labels.length == 6 ? 173f : labels.length == 5 ? 208f
                : labels.length == 4 ? 260f : 340f;
        float width = labels.length == 6 ? 163f : labels.length == 5 ? 196f
                : labels.length == 4 ? 245f : 310f;
        float fontSize = labels.length == 6 ? 17.5f : labels.length == 5 ? 19.5f : 21.5f;
        for (int i = 0; i < labels.length; i++) {
            float left = x + i * step;
            float right = left + width;
            round(canvas, left, y, right, y + 52f, 15f,
                    i == selected ? UiCanvas.rgb(20, 103, 111) : PANEL);
            strokeRound(canvas, left, y, right, y + 52f, 15f,
                    i == selected ? CYAN : UiCanvas.argb(90, 98, 143, 153), 2f);
            label(canvas, labels[i], (left + right) * 0.5f, y + 34f,
                    fontSize, i == selected ? WHITE : MUTED, faceBold, UiCanvas.ALIGN_CENTER);
        }
    }

    private void optionTwo(UiCanvas canvas, float x, float y, String first,
                           String second, boolean selectedSecond) {
        for (int i = 0; i < 2; i++) {
            float left = x + i * 510f;
            float right = left + 475f;
            boolean selected = selectedSecond == (i == 1);
            round(canvas, left, y, right, y + 52f, 15f,
                    selected ? UiCanvas.rgb(20, 103, 111) : PANEL);
            strokeRound(canvas, left, y, right, y + 52f, 15f,
                    selected ? CYAN : UiCanvas.argb(90, 98, 143, 153), 2f);
            label(canvas, i == 0 ? first : second, (left + right) * .5f,
                    y + 34f, 21.5f, selected ? WHITE : MUTED,
                    faceBold, UiCanvas.ALIGN_CENTER);
        }
    }

    private void drawSlider(UiCanvas canvas, float left, float y, float right,
                            float fraction, int accent) {
        fraction = clamp(fraction, 0f, 1f);
        round(canvas, left, y + 20f, right, y + 32f, 6f,
                UiCanvas.argb(165, 72, 107, 113));
        round(canvas, left, y + 20f, left + (right - left) * fraction, y + 32f,
                6f, accent);
        circle(canvas, left + (right - left) * fraction, y + 26f, 21f, accent);
        circleStroke(canvas, left + (right - left) * fraction, y + 26f, 22f,
                WHITE, 2f);
    }

    private void drawStat(UiCanvas canvas, float x, float y, String name, float value) {
        label(canvas, name, x, y, 23f, MUTED, faceBold, UiCanvas.ALIGN_LEFT);
        meter(canvas, x + 265f, y - 22f, x + 825f, value, CYAN);
    }

    private float paintCircleX(float rightX, int index) {
        float panelWidth = canvasWidth - 90f - rightX;
        return rightX + 80f + index * (panelWidth - 160f) * 0.25f;
    }

    private float paintCircleRadius(float rightX) {
        float spacing = (canvasWidth - 90f - rightX - 160f) * 0.25f;
        return Math.min(58f, spacing * 0.41f);
    }

    private void meter(UiCanvas canvas, float left, float top, float right,
                       float value, int accent) {
        round(canvas, left, top, right, top + 18f, 9f,
                UiCanvas.argb(192, 32, 54, 62));
        if (value > 0f) round(canvas, left, top,
                left + (right - left) * clamp(value, 0f, 1f), top + 18f, 9f, accent);
    }

    private void slimMeter(UiCanvas canvas, float left, float top, float right,
                           float value, int accent) {
        float h = 12f;
        round(canvas, left, top, right, top + h, 6f, UiCanvas.argb(200, 18, 38, 46));
        strokeRound(canvas, left, top, right, top + h, 6f,
                UiCanvas.argb(55, 144, 171, 181), 1f);
        float clamped = clamp(value, 0f, 1f);
        if (clamped > 0.005f) {
            float fillR = Math.max(left + h, left + (right - left) * clamped);
            round(canvas, left, top, fillR, top + h, 6f, accent);
        }
    }

    public void onPointerDown(int id, float px, float py, int widthPx, int heightPx) {
        this.viewWidth = widthPx;
        this.viewHeight = heightPx;
        float scale = viewportScale();
        if (scale <= 0f) return;
        unitsPerPixel = 1f / scale;
        canvasWidth = (viewWidth - safeLeftPixels - safeRightPixels) * unitsPerPixel;
        canvasHeight = (viewHeight - safeTopPixels - safeBottomPixels) * unitsPerPixel;
        float x = (px - safeLeftPixels) * unitsPerPixel;
        float y = (py - safeTopPixels) * unitsPerPixel;
        if (screen == Screen.GAME) touchGameDown(id, x, y);
        else if (screen == Screen.HUD_EDIT) {
            if (!gamepadConnected) menuFocusVisible = false;
            touchHudEditDown(id, x, y);
        } else if (screen == Screen.PAUSED_GAME) {
            if (!gamepadConnected) menuFocusVisible = false;
            touchPausedViewDown(id, x, y);
        } else if (screen == Screen.REPLAY) touchReplayDown(id, x, y);
        else {
            if (!gamepadConnected) menuFocusVisible = false;
            touchMenuDown(id, x, y);
        }
        invalidate();
    }

    public void onPointerMove(int id, float px, float py, int widthPx, int heightPx) {
        this.viewWidth = widthPx;
        this.viewHeight = heightPx;
        float scale = viewportScale();
        if (scale <= 0f) return;
        unitsPerPixel = 1f / scale;
        canvasWidth = (viewWidth - safeLeftPixels - safeRightPixels) * unitsPerPixel;
        canvasHeight = (viewHeight - safeTopPixels - safeBottomPixels) * unitsPerPixel;
        int role = pointers.get(id, 0);
        if (role == 0) return;
        float x = (px - safeLeftPixels) * unitsPerPixel;
        float y = (py - safeTopPixels) * unitsPerPixel;
        if (role == ROLE_WHEEL) {
            wheelSteer = clamp((x - 275f) / 122f, -1f, 1f);
        } else if (role == ROLE_STEERING_SLIDER) {
            sliderSteer = steeringSliderValue(x);
        } else if (role == ROLE_GAS || role == ROLE_BRAKE
                || role == ROLE_PEDAL_FLOAT) {
            int next = pedalRoleAt(x, y);
            pointers.put(id, next == 0 ? ROLE_PEDAL_FLOAT : next);
        } else if (role == ROLE_ORBIT) {
            if (screen == Screen.GARAGE) {
                renderer.adjustSetupCameraOrbit((x - lastOrbitX) * 0.0065f,
                        -(y - lastOrbitY) * 0.0045f);
            } else if (renderer.isFreeCameraActive()) {
                renderer.rotateFreeCamera((x - lastOrbitX) * 0.0055f,
                        -(y - lastOrbitY) * 0.0045f);
            } else {
                renderer.orbitYaw += (x - lastOrbitX) * 0.006f;
                renderer.orbitPitch = clamp(renderer.orbitPitch -
                        (y - lastOrbitY) * 0.0045f, -0.4f, 1.25f);
            }
            lastOrbitX = x;
            lastOrbitY = y;
        } else if (role == ROLE_SENSITIVITY) {
            setSensitivity((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_SPEED_STEERING) {
            setSpeedSteering((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_VOLUME) {
            setVolume((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_SFX_VOLUME) {
            updateSfxVolume((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_MENU_MUSIC_VOLUME) {
            updateMenuMusicVolume((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_CAM_DISTANCE) {
            setCamDistanceNorm((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_CAM_PITCH) {
            setCamPitchNorm((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_CAM_FOV) {
            setCamFovNorm((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_CAM_STIFFNESS) {
            setCamStiffnessNorm((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_CAM_SPEED_FOV) {
            setCamSpeedFovNorm((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH);
        } else if (role == ROLE_LEFT_DEADZONE) {
            setLeftStickDeadzone(((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH) * MAX_STICK_DEADZONE);
        } else if (role == ROLE_RIGHT_DEADZONE) {
            setRightStickDeadzone(((x - SETTINGS_CTRL_X) / SETTINGS_SLIDER_WIDTH) * MAX_STICK_DEADZONE);
        } else if (role == ROLE_MINIMAP_RESIZE) {
            float mapR = canvasWidth - LOCAL_MAP_RIGHT_MARGIN + draftHudOffsetX[HUD_MINIMAP];
            float mapT = LOCAL_MAP_TOP + draftHudOffsetY[HUD_MINIMAP];
            float targetMapL = x + 28f;
            float targetMapB = y - 28f;
            float widthScale = (mapR - targetMapL - LOCAL_MAP_PAD * 2f) / LOCAL_MAP_VIEW_W;
            float heightScale = (targetMapB - mapT - LOCAL_MAP_HEADER_H - LOCAL_MAP_FOOTER_H)
                    / LOCAL_MAP_VIEW_H;
            draftHudMinimapWidthScale = clamp(widthScale, MINIMAP_WIDTH_MIN, MINIMAP_WIDTH_MAX);
            draftHudMinimapHeightScale = clamp(heightScale, MINIMAP_HEIGHT_MIN, MINIMAP_HEIGHT_MAX);
        } else if (role == ROLE_HUD_DRAG && dragHudElement >= 0) {
            applyHudDragWithSnap(dragHudElement,
                    dragHudOriginOx + (x - dragHudStartX),
                    dragHudOriginOy + (y - dragHudStartY));
        } else if (role == ROLE_REPLAY_SCRUB) {
            actions.onReplaySeekRequested((x - replayTimelineLeft(canvasWidth)) /
                    Math.max(1f, replayTimelineRight(canvasWidth)
                            - replayTimelineLeft(canvasWidth)));
        }
        updatePressedStates();
        invalidate();
    }

    public void onPointerUp(int id) {
        int releasedRole = pointers.get(id, 0);
        if (releasedRole == ROLE_WHEEL) wheelSteer = 0f;
        if (releasedRole == ROLE_STEERING_SLIDER) sliderSteer = 0f;
        if (releasedRole == ROLE_HUD_DRAG) {
            dragHudElement = -1;
            snapGuideX = Float.NaN;
            snapGuideY = Float.NaN;
        }
        pointers.delete(id);
        if (releasedRole == ROLE_IGNITION && !hasRole(ROLE_IGNITION)) {
            actions.onIgnitionButtonUp();
        }
        if (releasedRole == ROLE_RESET && !hasRole(ROLE_RESET)) {
            actions.onResetButtonUp();
        }
        if (releasedRole == ROLE_HORN && !hasRole(ROLE_HORN)) {
            actions.onHornButtonChanged(false);
        }
        updatePressedStates();
        invalidate();
    }

    public void onPointerCancel() {
        boolean hadIgnition = hasRole(ROLE_IGNITION);
        boolean hadReset = hasRole(ROLE_RESET);
        boolean hadHorn = hasRole(ROLE_HORN);
        pointers.clear();
        wheelSteer = 0f;
        sliderSteer = 0f;
        dragHudElement = -1;
        snapGuideX = Float.NaN;
        snapGuideY = Float.NaN;
        if (hadIgnition) actions.onIgnitionButtonCancel();
        if (hadReset) actions.onResetButtonCancel();
        if (hadHorn) actions.onHornButtonChanged(false);
        updatePressedStates();
        invalidate();
    }
    private void menuClick() {
        if (menuClicksEnabled) actions.onMenuClick();
    }

    private void touchGameDown(int id, float x, float y) {
        float w = canvasWidth;
        float h = canvasHeight;
        if (y >= 16f && y <= 92f) {
            if (between(x, 396f, 514f)) { menuClick(); actions.onMapRequested(); return; }
            if (between(x, 526f, 680f)) { menuClick(); actions.onCameraViewReset(); return; }
            if (between(x, 692f, 798f)) {
                boolean firstPress = !hasRole(ROLE_HORN);
                pointers.put(id, ROLE_HORN);
                if (firstPress) actions.onHornButtonChanged(true);
                return;
            }
            if (between(x, w - 170f, w - 28f)) { menuClick(); actions.onMenuRequested(); return; }
            if (between(x, w - 324f, w - 182f)) { menuClick(); actions.onPauseRequested(); return; }
            if (between(x, w - 478f, w - 336f)) { menuClick(); actions.onCamera(); return; }
            if (between(x, w - 632f, w - 490f)) {
                boolean firstPress = !hasRole(ROLE_RESET);
                pointers.put(id, ROLE_RESET);
                if (firstPress) actions.onResetButtonDown();
                return;
            }
            if (between(x, w - 786f, w - 644f)) { menuClick(); actions.onRepair(); return; }
            if (between(x, w - 940f, w - 798f)) { menuClick(); actions.onReplayRequested(); return; }
        }
        float mapPanelR = w - LOCAL_MAP_RIGHT_MARGIN + hudOffsetX[HUD_MINIMAP];
        float mapPanelL = mapPanelR - localMapPanelW();
        float mapPanelT = LOCAL_MAP_TOP + hudOffsetY[HUD_MINIMAP];
        float mapPanelB = localMapBottom() + hudOffsetY[HUD_MINIMAP];
        if (hudShowMinimap && in(x, y, mapPanelL, mapPanelT, mapPanelR, mapPanelB)) {
            menuClick();
            actions.onMapRequested();
            return;
        }
        if (navigator != null && navigator.hasRoute()) {
            float navR = mapPanelL - 14f;
            float navL = Math.min(navR - 316f, w * 0.5f + VIRTUAL_MIRROR_W * 0.5f + 16f);
            if (in(x, y, navL, VIRTUAL_MIRROR_TOP, navR, VIRTUAL_MIRROR_TOP + VIRTUAL_MIRROR_H)) {
                menuClick();
                actions.onMapRequested();
                return;
            }
        }
        if (hudShowElectronics) {
            float ex = x - hudOffsetX[HUD_ELECTRONICS];
            float ey = y - hudOffsetY[HUD_ELECTRONICS];
            if (in(ex, ey, 24f, 346f, 148f, 388f)) {
                menuClick();
                absEnabled = !absEnabled;
                actions.onAbsChanged(absEnabled);
                return;
            }
            if (in(ex, ey, 162f, 346f, 286f, 388f)) {
                menuClick();
                tractionControlEnabled = !tractionControlEnabled;
                actions.onTractionControlChanged(tractionControlEnabled);
                return;
            }
            if (in(ex, ey, 300f, 346f, 424f, 388f)) {
                menuClick();
                stabilityControlEnabled = !stabilityControlEnabled;
                actions.onStabilityControlChanged(stabilityControlEnabled);
                return;
            }
            if (in(ex, ey, 24f, 398f, 286f, 442f)) {
                boolean firstPress = !hasRole(ROLE_IGNITION);
                pointers.put(id, ROLE_IGNITION);
                if (firstPress) actions.onIgnitionButtonDown();
                return;
            }
            if (in(ex, ey, 300f, 398f, 424f, 442f)) {
                menuClick();
                actions.onParkingBrakeToggle();
                return;
            }
        }
        if (renderer.isFreeCameraActive()) {
            if (y > 96f && !hasRole(ROLE_ORBIT)) {
                pointers.put(id, ROLE_ORBIT);
                lastOrbitX = x;
                lastOrbitY = y;
            }
            updatePressedStates();
            return;
        }
        if (controlMode == CONTROLS_GAMEPAD || controlMode == CONTROLS_KEYBOARD) {
            if (y > 96f && !hasRole(ROLE_ORBIT)) {
                pointers.put(id, ROLE_ORBIT);
                lastOrbitX = x;
                lastOrbitY = y;
            }
            updatePressedStates();
            return;
        }
        if (manualGearbox && hudShowShifter) {
            float sx = x - hudOffsetX[HUD_SHIFTER];
            float sy = y - hudOffsetY[HUD_SHIFTER];
            float hitR = shiftButtonRadius() + 12f;
            if (distance(sx, sy, shiftX(), shiftUpY()) <= hitR) {
                actions.onShiftRequested(1);
                return;
            }
            if (distance(sx, sy, shiftX(), shiftDownY()) <= hitR) {
                actions.onShiftRequested(-1);
                return;
            }
        }
        int pedalRole = hudShowPedals
                ? pedalRoleAt(x - hudOffsetX[HUD_PEDALS], y - hudOffsetY[HUD_PEDALS]) : 0;
        float hbx = x - hudOffsetX[HUD_HANDBRAKE];
        float hby = y - hudOffsetY[HUD_HANDBRAKE];
        float stx = x - hudOffsetX[HUD_CONTROLS];
        float sty = y - hudOffsetY[HUD_CONTROLS];
        if (pedalRole != 0) {
            pointers.put(id, pedalRole);
        } else if (hudShowHandbrake && distance(hbx, hby, w - 190f, h - 425f) <= 90f) {
            pointers.put(id, ROLE_HANDBRAKE);
        } else if (hudShowControls && controlMode == CONTROLS_BUTTONS &&
                (distance(stx, sty, steerLeftX(), h - 180f) <= 116f
                        || distance(stx, sty, steerRightX(), h - 180f) <= 116f)) {
            float leftDistance = distance(stx, sty, steerLeftX(), h - 180f);
            float rightDistance = distance(stx, sty, steerRightX(), h - 180f);
            pointers.put(id, rightDistance < leftDistance ? ROLE_RIGHT : ROLE_LEFT);
        } else if (hudShowControls && controlMode == CONTROLS_WHEEL &&
                distance(stx, sty, 275f, h - 210f) <= 160f && !hasRole(ROLE_WHEEL)) {
            pointers.put(id, ROLE_WHEEL);
            wheelSteer = clamp((stx - 275f) / 122f, -1f, 1f);
        } else if (hudShowControls && controlMode == CONTROLS_SLIDER &&
                in(stx, sty, 65f, h - 305f, 525f, h - 108f)
                && !hasRole(ROLE_STEERING_SLIDER)) {
            pointers.put(id, ROLE_STEERING_SLIDER);
            sliderSteer = steeringSliderValue(stx);
        } else if (x > 505f && x < w - 520f && y > 115f && y < h - 90f &&
                !hasRole(ROLE_ORBIT)) {
            pointers.put(id, ROLE_ORBIT);
            lastOrbitX = x;
            lastOrbitY = y;
        }
        updatePressedStates();
    }

    private void touchHudEditDown(int id, float x, float y) {
        float w = canvasWidth;
        if (y >= 16f && y <= 92f) {
            if (between(x, w - 760f, w - 590f)) {
                menuClick();
                for (int i = 0; i < HUD_ELEMENT_COUNT; i++) {
                    draftHudOffsetX[i] = 0f;
                    draftHudOffsetY[i] = 0f;
                }
                draftHudMinimapWidthScale = MINIMAP_SIZE_DEFAULT;
                draftHudMinimapHeightScale = MINIMAP_SIZE_DEFAULT;
                syncVirtualMirrorOffset();
                return;
            }
            if (between(x, w - 574f, w - 404f)) {
                menuClick();
                draftHudShowTelemetry = true;
                draftHudShowElectronics = true;
                draftHudShowPerformance = true;
                draftHudShowWeather = true;
                draftHudShowMinimap = true;
                draftHudShowMirror = true;
                draftHudShowSpeedometer = true;
                draftHudShowControls = true;
                draftHudShowPedals = true;
                draftHudShowHandbrake = true;
                draftHudShowShifter = true;
                return;
            }
            if (between(x, w - 388f, w - 218f)) {
                menuClick();
                cancelHudEditor();
                return;
            }
            if (between(x, w - 202f, w - 32f)) {
                menuClick();
                commitHudEditor();
                return;
            }
        }
        hudActiveRect(HUD_MINIMAP, tmpHudRect);
        float mapL = tmpHudRect[0], mapR = tmpHudRect[2], mapB = tmpHudRect[3];
        float wBarT = mapB + 8f;
        float wBarB = wBarT + 34f;
        float hBarT = mapB + 48f;
        float hBarB = hBarT + 34f;
        if (in(x, y, mapL - 52f, mapB + 4f, mapL - 4f, mapB + 52f)) {
            pointers.put(id, ROLE_MINIMAP_RESIZE);
            return;
        }
        if (in(x, y, mapL, wBarT, mapL + 48f, wBarB)) {
            menuClick();
            draftHudMinimapWidthScale = clamp(
                    Math.round((draftHudMinimapWidthScale - MINIMAP_SIZE_STEP) * 20f) / 20f,
                    MINIMAP_WIDTH_MIN, MINIMAP_WIDTH_MAX);
            return;
        }
        if (in(x, y, mapR - 48f, wBarT, mapR, wBarB)) {
            menuClick();
            draftHudMinimapWidthScale = clamp(
                    Math.round((draftHudMinimapWidthScale + MINIMAP_SIZE_STEP) * 20f) / 20f,
                    MINIMAP_WIDTH_MIN, MINIMAP_WIDTH_MAX);
            return;
        }
        if (in(x, y, mapL, hBarT, mapL + 48f, hBarB)) {
            menuClick();
            draftHudMinimapHeightScale = clamp(
                    Math.round((draftHudMinimapHeightScale - MINIMAP_SIZE_STEP) * 20f) / 20f,
                    MINIMAP_HEIGHT_MIN, MINIMAP_HEIGHT_MAX);
            return;
        }
        if (in(x, y, mapR - 48f, hBarT, mapR, hBarB)) {
            menuClick();
            draftHudMinimapHeightScale = clamp(
                    Math.round((draftHudMinimapHeightScale + MINIMAP_SIZE_STEP) * 20f) / 20f,
                    MINIMAP_HEIGHT_MIN, MINIMAP_HEIGHT_MAX);
            return;
        }
        for (int i = 0; i < HUD_ELEMENT_COUNT; i++) {
            if (!isHudElementApplicable(i)) continue;
            if (inHudCheckbox(i, x, y)) {
                menuClick();
                toggleDraftHudElement(i);
                return;
            }
        }
        for (int i = HUD_ELEMENT_COUNT - 1; i >= 0; i--) {
            if (!isHudElementApplicable(i)) continue;
            hudActiveRect(i, tmpHudRect);
            if (in(x, y, tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3])) {
                dragHudElement = i;
                dragHudStartX = x;
                dragHudStartY = y;
                dragHudOriginOx = draftHudOffsetX[i];
                dragHudOriginOy = draftHudOffsetY[i];
                snapGuideX = Float.NaN;
                snapGuideY = Float.NaN;
                pointers.put(id, ROLE_HUD_DRAG);
                return;
            }
        }
    }

    private void touchPausedViewDown(int id, float x, float y) {
        float w = canvasWidth;
        if (y >= 30f && y <= 104f) {
            if (between(x, w - 544f, w - 388f)) {
                menuClick();
                actions.onCameraViewReset();
            } else if (between(x, w - 375f, w - 219f)) {
                menuClick();
                actions.onResumeRequested();
            } else if (between(x, w - 206f, w - 50f)) {
                menuClick();
                actions.onMenuRequested();
            }
            return;
        }
        if (y > 115f && !hasRole(ROLE_ORBIT)) {
            pointers.put(id, ROLE_ORBIT);
            lastOrbitX = x;
            lastOrbitY = y;
        }
    }

    private void touchReplayDown(int id, float x, float y) {
        float w = canvasWidth, h = canvasHeight;
        if (y >= 30f && y <= 104f) {
            if (between(x, w - 544f, w - 388f)) {
                menuClick();
                actions.onCameraViewReset();
                return;
            }
            if (between(x, w - 206f, w - 50f)) {
                menuClick();
                actions.onReplayExitRequested();
                return;
            }
            if (between(x, w - 375f, w - 219f)) {
                menuClick();
                actions.onCamera();
                return;
            }
        }
        if (in(x, y, 70f, h - 175f, 250f, h - 72f)) {
            menuClick();
            actions.onReplayNudgeRequested(-5f);
        } else if (in(x, y, 265f, h - 175f, 455f, h - 72f)) {
            menuClick();
            actions.onReplayToggleRequested();
        } else if (in(x, y, 470f, h - 175f, 650f, h - 72f)) {
            menuClick();
            actions.onReplayNudgeRequested(5f);
        } else if (in(x, y, replayTimelineLeft(w) - 25f, h - 182f,
                replayTimelineRight(w) + 25f, h - 76f)) {
            pointers.put(id, ROLE_REPLAY_SCRUB);
            actions.onReplaySeekRequested((x - replayTimelineLeft(w)) /
                    Math.max(1f, replayTimelineRight(w) - replayTimelineLeft(w)));
        } else if (y > 115f && y < h - 250f && !hasRole(ROLE_ORBIT)) {
            pointers.put(id, ROLE_ORBIT);
            lastOrbitX = x;
            lastOrbitY = y;
        }
    }

    private void touchMenuDown(int id, float x, float y) {
        float w = canvasWidth;
        float h = canvasHeight;
        if (screen == Screen.MAIN) {
            if (multiplayerAvailable) {
                float top = 342f;
                float btnH = 78f;
                float step = 89f;
                if (in(x, y, 95f, top, 940f, top + btnH)) { menuClick(); actions.onPlay(); }
                else if (in(x, y, 95f, top + step, 940f, top + step + btnH)) { menuClick(); actions.onMultiplayerRequested(); }
                else if (in(x, y, 95f, top + step * 2f, 940f, top + step * 2f + btnH)) { menuClick(); showGarage(); }
                else if (in(x, y, 95f, top + step * 3f, 940f, top + step * 3f + btnH)) { menuClick(); showMap(); }
                else if (in(x, y, 95f, top + step * 4f, 940f, top + step * 4f + btnH)) { menuClick(); showChallenges(); }
                else if (in(x, y, 95f, top + step * 5f, 940f, top + step * 5f + btnH)) { menuClick(); showSettings(); }
                else if (in(x, y, 95f, top + step * 6f, 940f, top + step * 6f + btnH)) { menuClick(); actions.onExitRequested(); }
                else if (in(x, y, Math.max(1090f, w - 1090f) + 50f,
                        810f, w - 145f, 902f)) {
                    menuClick(); changeScreen(Screen.HANDLING);
                }
            } else {
                if (in(x, y, 95f, 352f, 940f, 440f)) { menuClick(); actions.onPlay(); }
                else if (in(x, y, 95f, 451f, 940f, 539f)) { menuClick(); showGarage(); }
                else if (in(x, y, 95f, 550f, 940f, 638f)) { menuClick(); showMap(); }
                else if (in(x, y, 95f, 649f, 940f, 737f)) { menuClick(); showChallenges(); }
                else if (in(x, y, 95f, 748f, 940f, 836f)) { menuClick(); showSettings(); }
                else if (in(x, y, 95f, 847f, 940f, 935f)) { menuClick(); actions.onExitRequested(); }
                else if (in(x, y, Math.max(1090f, w - 1090f) + 50f,
                        792f, w - 145f, 884f)) {
                    menuClick(); changeScreen(Screen.HANDLING);
                }
            }
        } else if (screen == Screen.PAUSE) {
            float leftL = 90f;
            float contentW = w - 180f;
            float leftW = Math.min(1180f, contentW * 0.54f);
            float leftR = leftL + leftW;
            float rightL = leftR + 40f;
            float rightR = w - 90f;
            float btnL = leftL + 32f;
            float btnR = leftR - 32f;
            float rBtnL = rightL + 32f;
            float rBtnR = rightR - 32f;
            float midX = (rBtnL + rBtnR) * 0.5f;
            float thirdW = (rBtnR - rBtnL - 28f) / 3f;
            if (in(x, y, leftL, 310f, leftR, 414f)) {
                menuClick(); actions.onResumeRequested();
            } else if (in(x, y, btnL, 512f, btnR, 588f)) {
                menuClick(); showSettings();
            } else if (in(x, y, btnL, 600f, btnR, 676f)) {
                menuClick(); actions.onHudEditRequested();
            } else if (in(x, y, btnL, 688f, btnR, 764f)) {
                menuClick(); showGarage();
            } else if (in(x, y, btnL, 776f, btnR, 852f)) {
                menuClick(); showSetup();
            } else if (in(x, y, btnL, 864f, btnR, 940f)) {
                menuClick(); actions.onDamageRequested();
            } else if (in(x, y, rBtnL, 702f, rBtnL + thirdW, 804f)) {
                menuClick(); showMap();
            } else if (in(x, y, rBtnL + thirdW + 14f, 702f, rBtnL + thirdW * 2f + 14f, 804f)) {
                menuClick(); showTrafficMenu();
            } else if (in(x, y, rBtnL + thirdW * 2f + 28f, 702f, rBtnR, 804f)) {
                menuClick(); showChallenges();
            } else if (multiplayerAvailable && in(x, y, rBtnL, 828f, midX - 12f, 930f)) {
                menuClick(); actions.onMultiplayerRequested();
            } else if (multiplayerAvailable && in(x, y, midX + 12f, 828f, rBtnR, 930f)) {
                menuClick(); actions.onMainMenuRequested();
            } else if (!multiplayerAvailable && in(x, y, rBtnL, 828f, rBtnR, 930f)) {
                menuClick(); actions.onMainMenuRequested();
            }
        } else if (screen == Screen.TRAFFIC) {
            if (in(x, y, 90f, h - 130f, 355f, h - 49f)) {
                menuClick(); closeTrafficMenu();
                return;
            }
            float leftL = 90f;
            float leftR = Math.min(1380f, w * 0.62f);
            float btnL = leftL + 36f;
            float btnR = leftR - 36f;
            float btnMid = (btnL + btnR) * 0.5f;
            if (in(x, y, btnL, 350f, btnMid - 12f, 444f)) {
                menuClick();
                boolean currentlyActive;
                synchronized (simulation) {
                    currentlyActive = simulation.activeTrafficCount() > 0 && !simulation.multiplayerTrafficSuppressed;
                }
                actions.onTrafficDensityChanged(currentlyActive
                        ? Simulation.TRAFFIC_DENSITY_OFF : Simulation.TRAFFIC_DENSITY_NORMAL);
                invalidate();
                return;
            }
            if (in(x, y, btnMid + 12f, 350f, btnR, 444f)) {
                menuClick();
                actions.onTrafficRespawnRequested();
                invalidate();
                return;
            }
            float dW = (btnR - btnL - 36f) / 4f;
            for (int i = 0; i < 4; i++) {
                float l = btnL + i * (dW + 12f);
                if (in(x, y, l, 524f, l + dW, 636f)) {
                    menuClick();
                    actions.onTrafficDensityChanged(i);
                    invalidate();
                    return;
                }
            }
            float mW = (btnR - btnL - 20f) * 0.5f;
            for (int i = 0; i < 2; i++) {
                float l = btnL + i * (mW + 20f);
                if (in(x, y, l, 720f, l + mW, 868f)) {
                    menuClick();
                    actions.onTrafficModeChanged(i);
                    invalidate();
                    return;
                }
            }
        } else if (screen == Screen.DAMAGE) {
            if (in(x, y, 90f, h - 130f, 355f, h - 49f)) {
                menuClick();
                actions.onDamageClosed();
            } else if (in(x, y, w - 505f, h - 130f, w - 90f, h - 49f)) {
                menuClick();
                actions.onRepair();
                actions.onDamageRequested();
            }
        } else if (screen == Screen.GARAGE) {
            touchGarageDockDown(id, x, y, w);
        } else if (screen == Screen.HANDLING) {
            if (in(x, y, 90f, h - 130f, 355f, h - 49f)) {
                menuClick(); changeScreen(Screen.MAIN);
            } else if (in(x, y, Math.max(1210f, w - 1160f) + 55f,
                    715f, w - 150f, 815f)) {
                menuClick(); actions.onHandlingSelected(selectedHandlingMode);
            } else {
                for (int mode = 0; mode < 3; mode++) {
                    float top = 315f + mode * 188f;
                    if (in(x, y, 95f, top, 1130f, top + 165f)) {
                        menuClick(); selectedHandlingMode = mode; break;
                    }
                }
            }
        } else if (screen == Screen.CHALLENGES) {
            if (in(x, y, 90f, h - 130f, 355f, h - 49f)) {
                menuClick();
                closeChallenges();
            } else {
                float listRight = Math.min(w * .53f, 1260f);
                float rightX = listRight + 32f;
                if (in(x, y, rightX + 40f, 784f, w - 130f, 858f)) {
                    menuClick();
                    actions.onChallengeSelected(selectedChallenge);
                    return;
                }
                for (int i = 0; i < CrashChallenges.count(); i++) {
                    float top = 310f + i * 81f;
                    if (in(x, y, 90f, top, listRight, top + 72f)) {
                        menuClick();
                        selectedChallenge = i;
                        break;
                    }
                }
            }
        } else if (screen == Screen.MAP) {
            boolean inDrive = mapReturnScreen != Screen.MAIN;
            boolean circuit = RoadNetwork.isCircuitMap();
            MapSpawn[] spawns = activeSpawns();
            boolean hasRoute = !circuit && navigator != null && navigator.hasRoute();
            // World Selector tabs
            float tabR = w - 90f;
            float tabW = 340f;
            float tabGap = 16f;
            float ngpTabL = tabR - tabW;
            float ivTabL = ngpTabL - tabGap - tabW;
            if (in(x, y, ivTabL, 186f, ivTabL + tabW, 260f)) {
                if (circuit) {
                    menuClick();
                    selectedMapSpawn = 0;
                    actions.onMapSelected(RoadNetwork.MAP_IMPACT_VALLEY);
                    invalidate();
                }
                return;
            }
            if (in(x, y, ngpTabL, 186f, tabR, 260f)) {
                if (!circuit) {
                    menuClick();
                    selectedMapSpawn = 0;
                    actions.onMapSelected(RoadNetwork.MAP_NURBURGRING_GP);
                    invalidate();
                }
                return;
            }
            if (in(x, y, 90f, h - 130f, 355f, h - 49f)) {
                menuClick(); actions.onMapClosed();
            } else if (!circuit && (inDrive || hasRoute) && in(x, y, 390f, h - 130f, 735f, h - 49f)) {
                if (hasRoute) {
                    menuClick();
                    actions.onRouteCleared();
                }
            } else {
                float mapX = 150f, mapY = 345f;
                float mapW = Math.min(1100f, w * .47f), mapH = 510f;
                float tx = mapX + mapW + 90f;
                float right = w - 150f;
                if (inDrive && !circuit) {
                    float midX = (tx + right) * 0.5f;
                    if (in(x, y, tx, 807f, midX - 10f, 887f)) {
                        menuClick();
                        actions.onNavigateToSpawn(selectedMapSpawn);
                        return;
                    }
                    if (in(x, y, midX + 10f, 807f, right, 887f)) {
                        menuClick();
                        actions.onPlayAt(selectedMapSpawn);
                        return;
                    }
                } else if (in(x, y, tx, 807f, right, 887f)) {
                    menuClick();
                    actions.onPlayAt(selectedMapSpawn);
                    return;
                }
                float rowStep = circuit ? 55f : 44f;
                float rowH = circuit ? 50f : 41f;
                for (int i = 0; i < spawns.length; i++) {
                    float top = 444f + i * rowStep;
                    MapSpawn spawn = spawns[i];
                    float markerX = circuit ? ngpMapScreenX(spawn.x, mapX, mapW) : mapScreenX(spawn.x, mapX, mapW);
                    float markerY = circuit ? ngpMapScreenY(spawn.z, mapY, mapH) : mapScreenY(spawn.z, mapY, mapH);
                    if (in(x, y, tx, top, right, top + rowH)
                            || (in(x, y, mapX, mapY, mapX + mapW, mapY + mapH)
                            && distance(x, y, markerX, markerY) <= 28f)) {
                        menuClick();
                        selectedMapSpawn = i;
                        break;
                    }
                }
            }
        } else if (screen == Screen.SETTINGS) {
            if (in(x, y, 90f, h - 130f, 355f, h - 49f)) {
                menuClick();
                cancelBindingCapture();
                closeSettings();
                return;
            }
            if (settingsCategory == SETTINGS_TAB_KEYBINDS
                    && in(x, y, w - 455f, h - 130f, w - 90f, h - 49f)) {
                menuClick();
                actions.onResetBindingsRequested();
                return;
            }
            if (settingsCategory == SETTINGS_TAB_CAMERA
                    && in(x, y, w - 455f, h - 130f, w - 90f, h - 49f)) {
                menuClick();
                cameraSettings.resetDefaults();
                actions.onCameraSettingsChanged(getCameraSettings());
                return;
            }
            // Left sidebar category tabs
            if (between(x, 114f, 516f)) {
                for (int i = 0; i < SETTINGS_TAB_COUNT; i++) {
                    float t = 356f + i * 108f;
                    if (between(y, t, t + 96f)) {
                        if (settingsCategory != i) {
                            menuClick();
                            cancelBindingCapture();
                            settingsCategory = i;
                        }
                        return;
                    }
                }
            }
            float cx = SETTINGS_CTRL_X;
            float cardL = 620f;
            float cardR = w - 130f;
            if (settingsCategory == SETTINGS_TAB_GRAPHICS) {
                for (int row = 0; row < 8; row++) {
                    float btnTop = GFX_ROW_TOP + row * GFX_ROW_STEP + 8f;
                    if (!between(y, btnTop, btnTop + 42f)) continue;
                    if (row == 0 && x >= cx && x <= cx + 990f) {
                        int col = (int) ((x - cx) / 340f);
                        if (col >= 0 && col < 3 && x <= cx + col * 340f + 310f) {
                            menuClick();
                            quality = col;
                            graphicsSettings.applyPreset(col);
                            actions.onQualityChanged(quality);
                            actions.onGraphicsSettingsChanged(getGraphicsSettings());
                        }
                    } else if (row == 1 && x >= cx && x <= cx + 1025f) {
                        int col = (int) ((x - cx) / 260f);
                        if (col >= 0 && col < 4 && x <= cx + col * 260f + 245f) {
                            menuClick();
                            graphicsSettings.setViewDistance(col);
                            actions.onGraphicsSettingsChanged(getGraphicsSettings());
                        }
                    } else if (row == 2 && x >= cx && x <= cx + 990f) {
                        int col = (int) ((x - cx) / 340f);
                        if (col >= 0 && col < 3 && x <= cx + col * 340f + 310f) {
                            menuClick();
                            graphicsSettings.setTerrainDetail(col);
                            actions.onGraphicsSettingsChanged(getGraphicsSettings());
                        }
                    } else if (row == 3 && x >= cx && x <= cx + 990f) {
                        int col = (int) ((x - cx) / 340f);
                        if (col >= 0 && col < 3 && x <= cx + col * 340f + 310f) {
                            menuClick();
                            graphicsSettings.setWorldScenery(col);
                            actions.onGraphicsSettingsChanged(getGraphicsSettings());
                        }
                    } else if (row == 4 && x >= cx && x <= cx + 990f) {
                        int col = (int) ((x - cx) / 340f);
                        if (col >= 0 && col < 3 && x <= cx + col * 340f + 310f) {
                            menuClick();
                            graphicsSettings.setSkyAndWeather(col);
                            actions.onGraphicsSettingsChanged(getGraphicsSettings());
                        }
                    } else if (row == 5) {
                        boolean next = rearViewMirrorEnabled;
                        if (between(x, cx, cx + 475f)) { menuClick(); next = false; }
                        else if (between(x, cx + 510f, cx + 985f)) { menuClick(); next = true; }
                        if (next != rearViewMirrorEnabled) {
                            rearViewMirrorEnabled = next;
                            actions.onRearViewMirrorChanged(next);
                        }
                    } else if (row == 6) {
                        boolean next = sideMirrorsEnabled;
                        if (between(x, cx, cx + 475f)) { menuClick(); next = false; }
                        else if (between(x, cx + 510f, cx + 985f)) { menuClick(); next = true; }
                        if (next != sideMirrorsEnabled) {
                            sideMirrorsEnabled = next;
                            actions.onSideMirrorsChanged(next);
                        }
                    } else if (row == 7) {
                        boolean next = autoWipersEnabled;
                        if (between(x, cx, cx + 475f)) { menuClick(); next = false; }
                        else if (between(x, cx + 510f, cx + 985f)) { menuClick(); next = true; }
                        if (next != autoWipersEnabled) {
                            autoWipersEnabled = next;
                            actions.onAutoWipersChanged(next);
                        }
                    }
                    break;
                }
                } else if (settingsCategory == SETTINGS_TAB_CAMERA) {
                touchCameraTabDown(id, x, y);
            } else if (settingsCategory == SETTINGS_TAB_CONTROLS) {
                touchControlsTabDown(id, x, y, cardL, cardR);
            } else if (settingsCategory == SETTINGS_TAB_KEYBINDS) {
                float colGap = 28f;
                float colW = (cardR - cardL - colGap) * 0.5f;
                boolean hitCell = false;
                for (int col = 0; col < 2 && !hitCell; col++) {
                    float colL = cardL + col * (colW + colGap);
                    float kbL = colL + colW - 404f;
                    float kbR = colL + colW - 210f;
                    float gpL = colL + colW - 198f;
                    float gpR = colL + colW - 12f;
                    for (int row = 0; row < KEYBIND_ROWS_PER_COL; row++) {
                        int action = col * KEYBIND_ROWS_PER_COL + row;
                        if (action >= ControlBindings.ACTION_COUNT) continue;
                        float top = 412f + row * KEYBIND_ROW_STEP;
                        float bot = top + KEYBIND_ROW_H;
                        if (in(x, y, kbL, top + 5f, kbR, bot - 5f)) {
                            menuClick();
                            if (capturingAction == action && !capturingGamepad) {
                                cancelBindingCapture();
                            } else {
                                capturingAction = action;
                                capturingGamepad = false;
                            }
                            hitCell = true;
                            break;
                        }
                        if (!ControlBindings.isGamepadAnalogAction(action)
                                && in(x, y, gpL, top + 5f, gpR, bot - 5f)) {
                            menuClick();
                            if (capturingAction == action && capturingGamepad) {
                                cancelBindingCapture();
                            } else {
                                capturingAction = action;
                                capturingGamepad = true;
                            }
                            hitCell = true;
                            break;
                        }
                    }
                }
                if (!hitCell && capturingAction >= 0) {
                    cancelBindingCapture();
                }
            } else {
                if (in(x, y, cx - 35f, 427f, SETTINGS_SLIDER_RIGHT + 35f, 489f)) {
                    pointers.put(id, ROLE_VOLUME);
                    setVolume((x - cx) / SETTINGS_SLIDER_WIDTH);
                } else if (in(x, y, cx - 35f, 547f, SETTINGS_SLIDER_RIGHT + 35f, 609f)) {
                    pointers.put(id, ROLE_SFX_VOLUME);
                    updateSfxVolume((x - cx) / SETTINGS_SLIDER_WIDTH);
                } else if (in(x, y, cx - 35f, 667f, SETTINGS_SLIDER_RIGHT + 35f, 729f)) {
                    pointers.put(id, ROLE_MENU_MUSIC_VOLUME);
                    updateMenuMusicVolume((x - cx) / SETTINGS_SLIDER_WIDTH);
                } else if (between(y, 791f, 843f)) {
                    boolean next = menuClicksEnabled;
                    boolean tapped = false;
                    if (between(x, cx, cx + 475f)) { next = false; tapped = true; }
                    else if (between(x, cx + 510f, cx + 985f)) { next = true; tapped = true; }
                    if (tapped && menuClicksEnabled) menuClick();
                    if (next != menuClicksEnabled) {
                        menuClicksEnabled = next;
                        actions.onMenuClicksChanged(next);
                        if (next) menuClick();
                    }
                }
            }
        }
    }

    private void touchCameraTabDown(int id, float x, float y) {
        float cx = SETTINGS_CTRL_X;
        float y0 = CAM_ROW_TOP;
        float y1 = CAM_ROW_TOP + CAM_ROW_STEP;
        float y2 = CAM_ROW_TOP + CAM_ROW_STEP * 2f;
        float y3 = CAM_ROW_TOP + CAM_ROW_STEP * 3f;
        float y4 = CAM_ROW_TOP + CAM_ROW_STEP * 4f;
        float y5 = CAM_ROW_TOP + CAM_ROW_STEP * 5f;
        if (in(x, y, cx - 35f, y0 + 6f, SETTINGS_SLIDER_RIGHT + 35f, y0 + CAM_ROW_H - 6f)) {
            pointers.put(id, ROLE_CAM_DISTANCE);
            setCamDistanceNorm((x - cx) / SETTINGS_SLIDER_WIDTH);
        } else if (in(x, y, cx - 35f, y1 + 6f, SETTINGS_SLIDER_RIGHT + 35f, y1 + CAM_ROW_H - 6f)) {
            pointers.put(id, ROLE_CAM_PITCH);
            setCamPitchNorm((x - cx) / SETTINGS_SLIDER_WIDTH);
        } else if (in(x, y, cx - 35f, y2 + 6f, SETTINGS_SLIDER_RIGHT + 35f, y2 + CAM_ROW_H - 6f)) {
            pointers.put(id, ROLE_CAM_FOV);
            setCamFovNorm((x - cx) / SETTINGS_SLIDER_WIDTH);
        } else if (in(x, y, cx - 35f, y3 + 6f, SETTINGS_SLIDER_RIGHT + 35f, y3 + CAM_ROW_H - 6f)) {
            pointers.put(id, ROLE_CAM_STIFFNESS);
            setCamStiffnessNorm((x - cx) / SETTINGS_SLIDER_WIDTH);
        } else if (in(x, y, cx - 35f, y4 + 6f, SETTINGS_SLIDER_RIGHT + 35f, y4 + CAM_ROW_H - 6f)) {
            pointers.put(id, ROLE_CAM_SPEED_FOV);
            setCamSpeedFovNorm((x - cx) / SETTINGS_SLIDER_WIDTH);
        } else if (between(y, y5 + 11f, y5 + 63f)) {
            boolean next = cameraSettings.autoCenter;
            if (between(x, cx, cx + 475f)) { menuClick(); next = false; }
            else if (between(x, cx + 510f, cx + 985f)) { menuClick(); next = true; }
            if (next != cameraSettings.autoCenter) {
                cameraSettings.autoCenter = next;
                actions.onCameraSettingsChanged(getCameraSettings());
            }
        }
    }

    private void setCamDistanceNorm(float norm) {
        float val = CameraSettings.MIN_ORBIT_DISTANCE
                + clamp(norm, 0f, 1f) * (CameraSettings.MAX_ORBIT_DISTANCE - CameraSettings.MIN_ORBIT_DISTANCE);
        val = Math.round(val * 10f) / 10f;
        if (Math.abs(val - cameraSettings.orbitDistance) >= 0.05f) {
            cameraSettings.setOrbitDistance(val);
            actions.onCameraSettingsChanged(getCameraSettings());
        }
    }

    private void setCamPitchNorm(float norm) {
        float val = CameraSettings.MIN_ORBIT_PITCH_DEG
                + clamp(norm, 0f, 1f) * (CameraSettings.MAX_ORBIT_PITCH_DEG - CameraSettings.MIN_ORBIT_PITCH_DEG);
        val = Math.round(val);
        if (Math.abs(val - cameraSettings.orbitPitchDeg) >= 0.5f) {
            cameraSettings.setOrbitPitchDeg(val);
            actions.onCameraSettingsChanged(getCameraSettings());
        }
    }

    private void setCamFovNorm(float norm) {
        float val = CameraSettings.MIN_FOV_OFFSET_DEG
                + clamp(norm, 0f, 1f) * (CameraSettings.MAX_FOV_OFFSET_DEG - CameraSettings.MIN_FOV_OFFSET_DEG);
        val = Math.round(val);
        if (Math.abs(val - cameraSettings.fovOffsetDeg) >= 0.5f) {
            cameraSettings.setFovOffsetDeg(val);
            actions.onCameraSettingsChanged(getCameraSettings());
        }
    }

    private void setCamStiffnessNorm(float norm) {
        float val = Math.round(clamp(norm, 0f, 1f) * 20f) / 20f;
        if (Math.abs(val - cameraSettings.followStiffness) >= 0.02f) {
            cameraSettings.setFollowStiffness(val);
            actions.onCameraSettingsChanged(getCameraSettings());
        }
    }

    private void setCamSpeedFovNorm(float norm) {
        float val = CameraSettings.MIN_SPEED_FOV_DEG
                + clamp(norm, 0f, 1f) * (CameraSettings.MAX_SPEED_FOV_DEG - CameraSettings.MIN_SPEED_FOV_DEG);
        val = Math.round(val);
        if (Math.abs(val - cameraSettings.speedFovDeg) >= 0.5f) {
            cameraSettings.setSpeedFovDeg(val);
            actions.onCameraSettingsChanged(getCameraSettings());
        }
    }

    private void setSensitivity(float value) {
        float next = clamp(value, 0f, 1f);
        if (Math.abs(next - sensitivity) >= 0.003f) {
            sensitivity = next;
            actions.onSteeringSensitivityChanged(next);
        }
    }

    private void setSpeedSteering(float value) {
        float next = clamp(value, 0f, 1f);
        if (next < 0.02f) next = 0f;
        if (next > 0.98f) next = 1f;
        if (Math.abs(next - speedSensitiveSteering) >= 0.003f) {
            speedSensitiveSteering = next;
            actions.onSpeedSensitiveSteeringChanged(next);
        }
    }

    private void setLeftStickDeadzone(float value) {
        float next = Math.round(clamp(value, 0f, MAX_STICK_DEADZONE) * 100f) / 100f;
        if (Math.abs(next - leftStickDeadzone) >= 0.005f) {
            leftStickDeadzone = next;
            actions.onGamepadDeadzoneChanged(leftStickDeadzone, rightStickDeadzone);
        }
    }

    private void setRightStickDeadzone(float value) {
        float next = Math.round(clamp(value, 0f, MAX_STICK_DEADZONE) * 100f) / 100f;
        if (Math.abs(next - rightStickDeadzone) >= 0.005f) {
            rightStickDeadzone = next;
            actions.onGamepadDeadzoneChanged(leftStickDeadzone, rightStickDeadzone);
        }
    }

    private void setVolume(float value) {
        float next = clamp(value, 0f, 1f);
        if (Math.abs(next - volume) >= 0.003f) {
            volume = next;
            actions.onSoundVolumeChanged(next);
        }
    }

    private void updateSfxVolume(float value) {
        float next = clamp(value, 0f, 1f);
        if (Math.abs(next - sfxVolume) >= 0.003f) {
            sfxVolume = next;
            actions.onSfxVolumeChanged(next);
        }
    }

    private void updateMenuMusicVolume(float value) {
        float next = clamp(value, 0f, 1f);
        if (Math.abs(next - menuMusicVolume) >= 0.003f) {
            menuMusicVolume = next;
            actions.onMenuMusicVolumeChanged(next);
        }
    }

    private void updatePressedStates() {
        leftPressed = hasRole(ROLE_LEFT);
        rightPressed = hasRole(ROLE_RIGHT);
        gasPressed = hasRole(ROLE_GAS);
        brakePressed = hasRole(ROLE_BRAKE);
        handbrakePressed = hasRole(ROLE_HANDBRAKE);
    }

    private int pedalRoleAt(float x, float y) {
        float pedalY = canvasHeight - 180f;
        float brakeDistance = distance(x, y, brakeX(), pedalY);
        float gasDistance = distance(x, y, gasX(), pedalY);
        // The enlarged touch margins overlap in compact layouts. The visible
        // brake circle takes priority, followed by the visible gas circle.
        if (brakeDistance <= 104f) return ROLE_BRAKE;
        if (gasDistance <= 119f) return ROLE_GAS;
        if (brakeDistance <= 119f) return ROLE_BRAKE;
        if (gasDistance <= 132f) return ROLE_GAS;
        return 0;
    }

    private boolean hasRole(int role) {
        for (int i = 0; i < pointers.size(); i++) {
            if (pointers.valueAt(i) == role) return true;
        }
        return false;
    }

    private float steerLeftX() { return 165f; }
    private float steeringSliderLeft() { return 125f; }
    private float steeringSliderRight() { return 465f; }
    private float steeringSliderY() { return canvasHeight - 186f; }
    private float steeringSliderValue(float x) {
        float center = (steeringSliderLeft() + steeringSliderRight()) * 0.5f;
        return clamp((x - center) / (steeringSliderRight() - center), -1f, 1f);
    }
    private float steerRightX() { return 395f; }
    private float gasX() { return canvasWidth - 160f; }
    private float brakeX() { return canvasWidth - 420f; }

    private float shiftButtonRadius() { return controlMode == CONTROLS_TILT ? 68f : 66f; }
    private float shiftX() { return controlMode == CONTROLS_TILT ? 136f : brakeX(); }
    private float shiftUpY() { return controlMode == CONTROLS_TILT ? canvasHeight - 306f : canvasHeight - 538f; }
    private float shiftDownY() { return controlMode == CONTROLS_TILT ? canvasHeight - 140f : canvasHeight - 378f; }

    private static String cameraName(int mode) {
        switch (mode % 3) {
            case 1: return "HOOD CAMERA";
            case 2: return "DRIVER CAMERA";
            default: return "ORBIT CAMERA";
        }
    }

    private static int palette(int index) {
        switch (index) {
            case 1: return UiCanvas.rgb(185, 56, 63);
            case 2: return UiCanvas.rgb(219, 165, 70);
            case 3: return UiCanvas.rgb(203, 212, 221);
            case 4: return UiCanvas.rgb(52, 60, 82);
            default: return UiCanvas.rgb(38, 164, 173);
        }
    }

    private static String paintName(int index) {
        switch (index) {
            case 1: return "SIGNAL RED";
            case 2: return "SUNSET GOLD";
            case 3: return "ARCTIC SILVER";
            case 4: return "GRAPHITE";
            default: return "VALLEY TEAL";
        }
    }

    private void fill(UiCanvas c, float l, float t, float r, float b, int color) {
        c.fillRect(l, t, r, b, color);
    }

    private void round(UiCanvas c, float l, float t, float r, float b, float radius, int color) {
        c.fillRoundRect(l, t, r, b, radius, color);
    }

    private void strokeRound(UiCanvas c, float l, float t, float r, float b,
                             float radius, int color, float width) {
        c.strokeRoundRect(l, t, r, b, radius, color, width);
    }

    private void circle(UiCanvas c, float x, float y, float radius, int color) {
        c.fillCircle(x, y, radius, color);
    }

    private void circleStroke(UiCanvas c, float x, float y, float radius,
                              int color, float width) {
        c.strokeCircle(x, y, radius, color, width);
    }

    private void line(UiCanvas c, float x1, float y1, float x2, float y2,
                      int color, float width) {
        c.drawLine(x1, y1, x2, y2, color, width);
    }

    private void label(UiCanvas c, String text, float x, float y, float size,
                       int color, int font, int align) {
        c.drawText(text, x, y, size, color, font, align);
    }

    private static final class MenuTarget {
        int id;
        float left, top, right, bottom, radius;
        boolean circle;
        boolean slider;
    }

    private void addMenuTarget(int id, float l, float t, float r, float b,
                               float radius, boolean circle, boolean slider) {
        if (menuTargetCount >= menuTargets.length) return;
        MenuTarget target = menuTargets[menuTargetCount++];
        target.id = id;
        target.left = l;
        target.top = t;
        target.right = r;
        target.bottom = b;
        target.radius = radius;
        target.circle = circle;
        target.slider = slider;
    }

    private int defaultMenuFocusId(Screen targetScreen) {
        if (targetScreen == null) return -1;
        switch (targetScreen) {
            case PAUSED_GAME: return 2; // RESUME
            case HUD_EDIT: return 0; // first HUD panel checkbox
            case MAIN: return 0; // PLAY
            case PAUSE: return 0; // RESUME DRIVE
            case GARAGE: return 1000 + garageTab;
            case MAP: return selectedMapSpawn;
            case HANDLING: return selectedHandlingMode;
            case CHALLENGES: return selectedChallenge;
            case DAMAGE: return 50; // REPAIR
            case TRAFFIC: return 0; // SPAWN / CLEAR TRAFFIC
            case SETTINGS: return 100 + settingsCategory;
            default: return -1;
        }
    }

    private void rebuildMenuTargets() {
        menuTargetCount = 0;
        float w = canvasWidth;
        float h = canvasHeight;
        if (screen == Screen.PAUSED_GAME) {
            addMenuTarget(1, w - 544f, 37f, w - 388f, 96f, 18f, false, false);
            addMenuTarget(2, w - 375f, 37f, w - 219f, 96f, 18f, false, false);
            addMenuTarget(3, w - 206f, 37f, w - 50f, 96f, 18f, false, false);
        } else if (screen == Screen.HUD_EDIT) {
            for (int i = 0; i < HUD_ELEMENT_COUNT; i++) {
                if (!isHudElementApplicable(i)) continue;
                hudActiveRect(i, tmpHudRect);
                hudCheckboxRect(tmpHudRect[0], tmpHudRect[1], tmpHudRect[2], tmpHudRect[3],
                        hudCheckboxOnLeft(i), tmpOtherRect);
                float l = Math.min(tmpHudRect[0], tmpOtherRect[0]);
                float t = Math.min(tmpHudRect[1], tmpOtherRect[1]);
                float r = Math.max(tmpHudRect[2], tmpOtherRect[2]);
                float b = Math.max(tmpHudRect[3], tmpOtherRect[3]);
                int targetId = (i == HUD_SHIFTER) ? 14 : i;
                addMenuTarget(targetId, l, t, r, b, i == HUD_WEATHER ? 14f : 16f, false, false);
            }
            hudActiveRect(HUD_MINIMAP, tmpHudRect);
            float mapL = tmpHudRect[0], mapR = tmpHudRect[2], mapB = tmpHudRect[3];
            float wBarT = mapB + 8f;
            float wBarB = wBarT + 34f;
            float hBarT = mapB + 48f;
            float hBarB = hBarT + 34f;
            addMenuTarget(20, mapL + 4f, wBarT + 4f, mapL + 44f, wBarB - 4f, 7f, false, false);
            addMenuTarget(21, mapR - 44f, wBarT + 4f, mapR - 4f, wBarB - 4f, 7f, false, false);
            addMenuTarget(22, mapL + 4f, hBarT + 4f, mapL + 44f, hBarB - 4f, 7f, false, false);
            addMenuTarget(23, mapR - 44f, hBarT + 4f, mapR - 4f, hBarB - 4f, 7f, false, false);
            addMenuTarget(13, w - 760f, 22f, w - 590f, 84f, 15f, false, false);
            addMenuTarget(10, w - 574f, 22f, w - 404f, 84f, 15f, false, false);
            addMenuTarget(11, w - 388f, 22f, w - 218f, 84f, 15f, false, false);
            addMenuTarget(12, w - 202f, 22f, w - 32f, 84f, 15f, false, false);
        } else if (screen == Screen.MAIN) {
            float rightPanelX = Math.max(1090f, w - 1090f);
            if (multiplayerAvailable) {
                float top = 342f;
                float btnH = 78f;
                float step = 89f;
                addMenuTarget(0, 95f, top, 940f, top + btnH, 25f, false, false);
                addMenuTarget(7, 95f, top + step, 940f, top + step + btnH, 25f, false, false);
                addMenuTarget(1, 95f, top + step * 2f, 940f, top + step * 2f + btnH, 25f, false, false);
                addMenuTarget(2, 95f, top + step * 3f, 940f, top + step * 3f + btnH, 25f, false, false);
                addMenuTarget(3, 95f, top + step * 4f, 940f, top + step * 4f + btnH, 25f, false, false);
                addMenuTarget(4, 95f, top + step * 5f, 940f, top + step * 5f + btnH, 25f, false, false);
                addMenuTarget(5, 95f, top + step * 6f, 940f, top + step * 6f + btnH, 25f, false, false);
                addMenuTarget(6, rightPanelX + 50f, 810f, w - 145f, 902f, 21f, false, false);
            } else {
                addMenuTarget(0, 95f, 352f, 940f, 440f, 25f, false, false);
                addMenuTarget(1, 95f, 451f, 940f, 539f, 25f, false, false);
                addMenuTarget(2, 95f, 550f, 940f, 638f, 25f, false, false);
                addMenuTarget(3, 95f, 649f, 940f, 737f, 25f, false, false);
                addMenuTarget(4, 95f, 748f, 940f, 836f, 25f, false, false);
                addMenuTarget(5, 95f, 847f, 940f, 935f, 25f, false, false);
                addMenuTarget(6, rightPanelX + 50f, 792f, w - 145f, 884f, 21f, false, false);
            }
        } else if (screen == Screen.PAUSE) {
            float leftL = 90f;
            float contentW = w - 180f;
            float leftW = Math.min(1180f, contentW * 0.54f);
            float leftR = leftL + leftW;
            float rightL = leftR + 40f;
            float rightR = w - 90f;
            float btnL = leftL + 32f;
            float btnR = leftR - 32f;
            float rBtnL = rightL + 32f;
            float rBtnR = rightR - 32f;
            float midX = (rBtnL + rBtnR) * 0.5f;
            float thirdW = (rBtnR - rBtnL - 28f) / 3f;
            addMenuTarget(0, leftL, 310f, leftR, 414f, 25f, false, false);
            addMenuTarget(1, btnL, 512f, btnR, 588f, 25f, false, false);
            addMenuTarget(9, btnL, 600f, btnR, 676f, 25f, false, false);
            addMenuTarget(2, btnL, 688f, btnR, 764f, 25f, false, false);
            addMenuTarget(3, btnL, 776f, btnR, 852f, 25f, false, false);
            addMenuTarget(4, btnL, 864f, btnR, 940f, 25f, false, false);
            addMenuTarget(5, rBtnL, 702f, rBtnL + thirdW, 804f, 22f, false, false);
            addMenuTarget(10, rBtnL + thirdW + 14f, 702f, rBtnL + thirdW * 2f + 14f, 804f, 22f, false, false);
            addMenuTarget(6, rBtnL + thirdW * 2f + 28f, 702f, rBtnR, 804f, 22f, false, false);
            if (multiplayerAvailable) {
                addMenuTarget(8, rBtnL, 828f, midX - 12f, 930f, 22f, false, false);
                addMenuTarget(7, midX + 12f, 828f, rBtnR, 930f, 22f, false, false);
            } else {
                addMenuTarget(7, rBtnL, 828f, rBtnR, 930f, 22f, false, false);
            }
        } else if (screen == Screen.TRAFFIC) {
            float leftL = 90f;
            float leftR = Math.min(1380f, w * 0.62f);
            float btnL = leftL + 36f;
            float btnR = leftR - 36f;
            float btnMid = (btnL + btnR) * 0.5f;
            addMenuTarget(0, btnL, 350f, btnMid - 12f, 444f, 20f, false, false);
            addMenuTarget(1, btnMid + 12f, 350f, btnR, 444f, 20f, false, false);
            float dW = (btnR - btnL - 36f) / 4f;
            for (int i = 0; i < 4; i++) {
                float l = btnL + i * (dW + 12f);
                addMenuTarget(10 + i, l, 524f, l + dW, 636f, 18f, false, false);
            }
            float mW = (btnR - btnL - 20f) * 0.5f;
            for (int i = 0; i < 2; i++) {
                float l = btnL + i * (mW + 20f);
                addMenuTarget(20 + i, l, 720f, l + mW, 868f, 20f, false, false);
            }
            addMenuTarget(99, 90f, h - 130f, 355f, h - 49f, 21f, false, false);
        } else if (screen == Screen.GARAGE) {
            addGarageDockMenuTargets(w);
        } else if (screen == Screen.MAP) {
            boolean inDrive = mapReturnScreen != Screen.MAIN;
            boolean circuit = RoadNetwork.isCircuitMap();
            MapSpawn[] spawns = activeSpawns();
            boolean hasRoute = !circuit && navigator != null && navigator.hasRoute();
            float tabR = w - 90f;
            float tabW = 340f;
            float tabGap = 16f;
            float ngpTabL = tabR - tabW;
            float ivTabL = ngpTabL - tabGap - tabW;
            addMenuTarget(70, ivTabL, 186f, ivTabL + tabW, 260f, 18f, false, false);
            addMenuTarget(71, ngpTabL, 186f, tabR, 260f, 18f, false, false);
            float mapX = 150f;
            float mapW = Math.min(1100f, w * .47f);
            float tx = mapX + mapW + 90f;
            float right = w - 150f;
            float rowStep = circuit ? 55f : 44f;
            float rowH = circuit ? 50f : 41f;
            for (int i = 0; i < spawns.length; i++) {
                float top = 444f + i * rowStep;
                addMenuTarget(i, tx, top, right, top + rowH, 11f, false, false);
            }
            if (inDrive && !circuit) {
                float midX = (tx + right) * 0.5f;
                addMenuTarget(50, tx, 807f, midX - 10f, 887f, 21f, false, false);
                addMenuTarget(51, midX + 10f, 807f, right, 887f, 21f, false, false);
            } else {
                addMenuTarget(50, tx, 807f, right, 887f, 21f, false, false);
            }
            addMenuTarget(99, 90f, h - 130f, 355f, h - 49f, 21f, false, false);
            if ((inDrive || hasRoute) && hasRoute) {
                addMenuTarget(98, 390f, h - 130f, 735f, h - 49f, 21f, false, false);
            }
        } else if (screen == Screen.HANDLING) {
            for (int mode = 0; mode < 3; mode++) {
                float top = 315f + mode * 188f;
                addMenuTarget(mode, 95f, top, 1130f, top + 165f, 25f, false, false);
            }
            float panelLeft = Math.max(1210f, w - 1160f);
            addMenuTarget(50, panelLeft + 55f, 715f, w - 150f, 815f, 21f, false, false);
            addMenuTarget(99, 90f, h - 130f, 355f, h - 49f, 21f, false, false);
        } else if (screen == Screen.CHALLENGES) {
            float listRight = Math.min(w * .53f, 1260f);
            float rightX = listRight + 32f;
            for (int i = 0; i < CrashChallenges.count(); i++) {
                float top = 310f + i * 81f;
                addMenuTarget(i, 90f, top, listRight, top + 72f, 17f, false, false);
            }
            addMenuTarget(50, rightX + 40f, 784f, w - 130f, 858f, 21f, false, false);
            addMenuTarget(99, 90f, h - 130f, 355f, h - 49f, 21f, false, false);
        } else if (screen == Screen.DAMAGE) {
            addMenuTarget(99, 90f, h - 130f, 355f, h - 49f, 21f, false, false);
            addMenuTarget(50, w - 505f, h - 130f, w - 90f, h - 49f, 21f, false, false);
        } else if (screen == Screen.SETTINGS) {
            for (int i = 0; i < SETTINGS_TAB_COUNT; i++) {
                float t = 356f + i * 108f;
                addMenuTarget(100 + i, 114f, t, 516f, t + 96f, 18f, false, false);
            }
            float cx = SETTINGS_CTRL_X;
            float cardL = 620f;
            float cardR = w - 130f;
            if (settingsCategory == SETTINGS_TAB_GRAPHICS) {
                float b0 = GFX_ROW_TOP + 8f;
                for (int i = 0; i < 3; i++) {
                    addMenuTarget(200 + i, cx + i * 340f, b0, cx + i * 340f + 310f, b0 + 42f, 12f, false, false);
                }
                float b1 = GFX_ROW_TOP + GFX_ROW_STEP + 8f;
                for (int i = 0; i < 4; i++) {
                    addMenuTarget(230 + i, cx + i * 260f, b1, cx + i * 260f + 245f, b1 + 42f, 12f, false, false);
                }
                float b2 = GFX_ROW_TOP + GFX_ROW_STEP * 2f + 8f;
                for (int i = 0; i < 3; i++) {
                    addMenuTarget(240 + i, cx + i * 340f, b2, cx + i * 340f + 310f, b2 + 42f, 12f, false, false);
                }
                float b3 = GFX_ROW_TOP + GFX_ROW_STEP * 3f + 8f;
                for (int i = 0; i < 3; i++) {
                    addMenuTarget(250 + i, cx + i * 340f, b3, cx + i * 340f + 310f, b3 + 42f, 12f, false, false);
                }
                float b4 = GFX_ROW_TOP + GFX_ROW_STEP * 4f + 8f;
                for (int i = 0; i < 3; i++) {
                    addMenuTarget(260 + i, cx + i * 340f, b4, cx + i * 340f + 310f, b4 + 42f, 12f, false, false);
                }
                float b5 = GFX_ROW_TOP + GFX_ROW_STEP * 5f + 8f;
                addMenuTarget(210, cx, b5, cx + 475f, b5 + 42f, 12f, false, false);
                addMenuTarget(211, cx + 510f, b5, cx + 985f, b5 + 42f, 12f, false, false);
                float b6 = GFX_ROW_TOP + GFX_ROW_STEP * 6f + 8f;
                addMenuTarget(215, cx, b6, cx + 475f, b6 + 42f, 12f, false, false);
                addMenuTarget(216, cx + 510f, b6, cx + 985f, b6 + 42f, 12f, false, false);
                float b7 = GFX_ROW_TOP + GFX_ROW_STEP * 7f + 8f;
                addMenuTarget(220, cx, b7, cx + 475f, b7 + 42f, 12f, false, false);
                addMenuTarget(221, cx + 510f, b7, cx + 985f, b7 + 42f, 12f, false, false);
                } else if (settingsCategory == SETTINGS_TAB_CAMERA) {
                for (int r = 0; r < 5; r++) {
                    float rowY = CAM_ROW_TOP + r * CAM_ROW_STEP;
                    addMenuTarget(270 + r, cx - 22f, rowY + 12f,
                            SETTINGS_SLIDER_RIGHT + 22f, rowY + CAM_ROW_H - 12f, 14f, false, true);
                }
                float y5 = CAM_ROW_TOP + CAM_ROW_STEP * 5f;
                addMenuTarget(275, cx, y5 + 11f, cx + 475f, y5 + 63f, 15f, false, false);
                addMenuTarget(276, cx + 510f, y5 + 11f, cx + 985f, y5 + 63f, 15f, false, false);
                addMenuTarget(98, w - 455f, h - 130f, w - 90f, h - 49f, 21f, false, false);
            } else if (settingsCategory == SETTINGS_TAB_CONTROLS) {
                addControlsMenuTargets(cardL, cardR);
            } else if (settingsCategory == SETTINGS_TAB_KEYBINDS) {
                float colGap = 28f;
                float colW = (cardR - cardL - colGap) * 0.5f;
                for (int col = 0; col < 2; col++) {
                    float colL = cardL + col * (colW + colGap);
                    float kbL = colL + colW - 404f;
                    float kbR = colL + colW - 210f;
                    float gpL = colL + colW - 198f;
                    float gpR = colL + colW - 12f;
                    for (int row = 0; row < KEYBIND_ROWS_PER_COL; row++) {
                        int action = col * KEYBIND_ROWS_PER_COL + row;
                        if (action >= ControlBindings.ACTION_COUNT) continue;
                        float top = 412f + row * KEYBIND_ROW_STEP;
                        float bot = top + KEYBIND_ROW_H;
                        addMenuTarget(300 + action * 2, kbL, top + 5f, kbR, bot - 5f, 10f, false, false);
                        if (!ControlBindings.isGamepadAnalogAction(action)) {
                            addMenuTarget(300 + action * 2 + 1, gpL, top + 5f, gpR, bot - 5f, 10f, false, false);
                        }
                    }
                }
                addMenuTarget(98, w - 455f, h - 130f, w - 90f, h - 49f, 21f, false, false);
            } else {
                addMenuTarget(234, cx - 22f, 430f, SETTINGS_SLIDER_RIGHT + 22f, 484f, 14f, false, true);
                addMenuTarget(235, cx - 22f, 550f, SETTINGS_SLIDER_RIGHT + 22f, 604f, 14f, false, true);
                addMenuTarget(236, cx - 22f, 670f, SETTINGS_SLIDER_RIGHT + 22f, 724f, 14f, false, true);
                addMenuTarget(222, cx, 791f, cx + 475f, 843f, 15f, false, false);
                addMenuTarget(223, cx + 510f, 791f, cx + 985f, 843f, 15f, false, false);
            }
            addMenuTarget(99, 90f, h - 130f, 355f, h - 49f, 21f, false, false);
        }
    }

    private MenuTarget findMenuTarget(int id) {
        for (int i = 0; i < menuTargetCount; i++) {
            if (menuTargets[i].id == id) return menuTargets[i];
        }
        return null;
    }

    private MenuTarget ensureValidMenuFocus() {
        rebuildMenuTargets();
        if (menuTargetCount == 0) return null;
        MenuTarget cur = findMenuTarget(menuFocusId);
        if (cur != null) return cur;
        int defId = defaultMenuFocusId(screen);
        cur = findMenuTarget(defId);
        if (cur == null) cur = menuTargets[0];
        menuFocusId = cur.id;
        return cur;
    }

    private void syncFocusSideEffects(int focusId) {
        if (screen == Screen.MAP && focusId >= 0 && focusId < MAP_SPAWNS.length) {
            selectedMapSpawn = focusId;
        } else if (screen == Screen.HANDLING && focusId >= 0 && focusId < 3) {
            selectedHandlingMode = focusId;
        } else if (screen == Screen.CHALLENGES && focusId >= 0 && focusId < CrashChallenges.count()) {
            selectedChallenge = focusId;
        } else if (screen == Screen.GARAGE && focusId >= 1000 && focusId < 1000 + GARAGE_TAB_COUNT) {
            garageTab = focusId - 1000;
        } else if (screen == Screen.GARAGE && garageTab == GARAGE_TAB_PARTS && (focusId == 200 || focusId == 201)) {
            upgradePage = focusId - 200;
        } else if (screen == Screen.GARAGE && garageTab == GARAGE_TAB_SETUP && (focusId == 300 || focusId == 301)) {
            setupTab = focusId - 300;
        } else if (screen == Screen.SETTINGS && focusId >= 100 && focusId < 100 + SETTINGS_TAB_COUNT) {
            int nextTab = focusId - 100;
            if (settingsCategory != nextTab) {
                cancelBindingCapture();
                settingsCategory = nextTab;
            }
        }
    }

    private boolean adjustFocusedSlider(int focusId, int dir) {
        float step = dir > 0 ? 0.05f : -0.05f;
        float dzStep = dir > 0 ? 0.02f : -0.02f;
        switch (focusId) {
            case 230:
                setSensitivity(Math.round((sensitivity + step) * 20f) / 20f);
                menuClick();
                invalidate();
                return true;
            case 231:
                setSpeedSteering(Math.round((speedSensitiveSteering + step) * 20f) / 20f);
                menuClick();
                invalidate();
                return true;
            case 232:
                setLeftStickDeadzone(leftStickDeadzone + dzStep);
                menuClick();
                invalidate();
                return true;
            case 233:
                setRightStickDeadzone(rightStickDeadzone + dzStep);
                menuClick();
                invalidate();
                return true;
            case 234:
                setVolume(Math.round((volume + step) * 20f) / 20f);
                menuClick();
                invalidate();
                return true;
            case 235:
                updateSfxVolume(Math.round((sfxVolume + step) * 20f) / 20f);
                menuClick();
                invalidate();
                return true;
            case 236:
                updateMenuMusicVolume(Math.round((menuMusicVolume + step) * 20f) / 20f);
                menuClick();
                invalidate();
                return true;
            case 270:
                cameraSettings.setOrbitDistance(
                        Math.round((cameraSettings.orbitDistance + dir * 0.5f) * 10f) / 10f);
                actions.onCameraSettingsChanged(getCameraSettings());
                menuClick();
                invalidate();
                return true;
            case 271:
                cameraSettings.setOrbitPitchDeg(Math.round(cameraSettings.orbitPitchDeg + dir * 1f));
                actions.onCameraSettingsChanged(getCameraSettings());
                menuClick();
                invalidate();
                return true;
            case 272:
                cameraSettings.setFovOffsetDeg(Math.round(cameraSettings.fovOffsetDeg + dir * 2f));
                actions.onCameraSettingsChanged(getCameraSettings());
                menuClick();
                invalidate();
                return true;
            case 273:
                cameraSettings.setFollowStiffness(
                        Math.round((cameraSettings.followStiffness + step) * 20f) / 20f);
                actions.onCameraSettingsChanged(getCameraSettings());
                menuClick();
                invalidate();
                return true;
            case 274:
                cameraSettings.setSpeedFovDeg(Math.round(cameraSettings.speedFovDeg + dir * 1f));
                actions.onCameraSettingsChanged(getCameraSettings());
                menuClick();
                invalidate();
                return true;
            default:
                return false;
        }
    }

    /** Moves gamepad menu focus in direction (dx, dy), or adjusts a focused slider horizontally. */
    public boolean onMenuGamepadDirection(int dx, int dy) {
        if (screen == Screen.GAME || screen == Screen.REPLAY) return false;
        menuFocusVisible = true;
        MenuTarget cur = ensureValidMenuFocus();
        if (cur == null) return false;
        if (cur.slider && dx != 0) {
            return adjustFocusedSlider(cur.id, dx);
        }
        // Pressing Right from a Settings sidebar tab enters that tab's first control directly.
        if (screen == Screen.SETTINGS && cur.id >= 100 && cur.id < 100 + SETTINGS_TAB_COUNT && dx > 0) {
            for (int i = 0; i < menuTargetCount; i++) {
                if (menuTargets[i].id >= 200) {
                    menuFocusId = menuTargets[i].id;
                    menuClick();
                    invalidate();
                    return true;
                }
            }
        }
        // Pressing Up from Settings BACK returns to the active sidebar tab without switching tabs.
        if (screen == Screen.SETTINGS && cur.id == 99 && dy < 0) {
            menuFocusId = 100 + settingsCategory;
            menuClick();
            invalidate();
            return true;
        }
        float cx = (cur.left + cur.right) * 0.5f;
        float cy = (cur.top + cur.bottom) * 0.5f;
        boolean inSettingsPanel = screen == Screen.SETTINGS && cur.id >= 200;
        MenuTarget best = null;
        float bestScore = Float.POSITIVE_INFINITY;
        for (int i = 0; i < menuTargetCount; i++) {
            MenuTarget cand = menuTargets[i];
            if (cand == cur) continue;
            if (inSettingsPanel && cand.id >= 100 && cand.id < 100 + SETTINGS_TAB_COUNT) {
                continue;
            }
            float tx = (cand.left + cand.right) * 0.5f;
            float ty = (cand.top + cand.bottom) * 0.5f;
            boolean overlapX = Math.min(cur.right, cand.right) > Math.max(cur.left, cand.left) + 2f;
            boolean overlapY = Math.min(cur.bottom, cand.bottom) > Math.max(cur.top, cand.top) + 2f;
            boolean valid;
            if (dx > 0) {
                valid = tx > cx + 4f && (cand.left >= cur.right - 8f || (overlapY && cand.right > cur.right + 4f));
            } else if (dx < 0) {
                valid = tx < cx - 4f && (cand.right <= cur.left + 8f || (overlapY && cand.left < cur.left - 4f));
            } else if (dy > 0) {
                valid = ty > cy + 4f && (cand.top >= cur.bottom - 8f || (overlapX && cand.bottom > cur.bottom + 4f));
            } else {
                valid = ty < cy - 4f && (cand.bottom <= cur.top + 8f || (overlapX && cand.top < cur.top - 4f));
            }
            if (!valid) continue;
            float alongGap;
            float perpGap;
            boolean overlap;
            if (dx != 0) {
                alongGap = dx > 0 ? Math.max(0f, cand.left - cur.right) : Math.max(0f, cur.left - cand.right);
                overlap = overlapY;
                perpGap = overlapY ? 0f : Math.max(0f, Math.max(cur.top - cand.bottom, cand.top - cur.bottom));
            } else {
                alongGap = dy > 0 ? Math.max(0f, cand.top - cur.bottom) : Math.max(0f, cur.top - cand.bottom);
                overlap = overlapX;
                perpGap = overlapX ? 0f : Math.max(0f, Math.max(cur.left - cand.right, cand.left - cur.right));
            }
            float centerAlong = (tx - cx) * dx + (ty - cy) * dy;
            float centerPerp = Math.abs((tx - cx) * dy + (ty - cy) * dx);
            float score = alongGap + perpGap * 2.5f + centerAlong * 0.15f + centerPerp * (overlap ? 0.12f : 0.35f);
            if (score < bestScore) {
                bestScore = score;
                best = cand;
            }
        }
        // Pressing Left from the left-most control in a Settings tab returns to the active tab.
        if (best == null && inSettingsPanel && dx < 0) {
            menuFocusId = 100 + settingsCategory;
            menuClick();
            invalidate();
            return true;
        }
        if (best != null) {
            menuFocusId = best.id;
            syncFocusSideEffects(best.id);
            menuClick();
            invalidate();
            return true;
        }
        return false;
    }

    /** Switches category tabs (Garage or Settings) with LB / RB. */
    public boolean onMenuGamepadShoulder(int dir) {
        if (screen == Screen.GARAGE) {
            menuFocusVisible = true;
            garageTab = (garageTab + (dir > 0 ? 1 : GARAGE_TAB_COUNT - 1)) % GARAGE_TAB_COUNT;
            menuFocusId = 1000 + garageTab;
            menuClick();
            invalidate();
            return true;
        }
        if (screen == Screen.SETTINGS) {
            menuFocusVisible = true;
            int next = (settingsCategory + (dir > 0 ? 1 : SETTINGS_TAB_COUNT - 1)) % SETTINGS_TAB_COUNT;
            if (next != settingsCategory) {
                cancelBindingCapture();
                settingsCategory = next;
                menuFocusId = 100 + settingsCategory;
                menuClick();
                invalidate();
            }
            return true;
        }
        return false;
    }

    /** Activates the currently focused menu control (gamepad A button). */
    public boolean onMenuGamepadSelect() {
        if (screen == Screen.GAME || screen == Screen.REPLAY) return false;
        menuFocusVisible = true;
        MenuTarget cur = ensureValidMenuFocus();
        if (cur == null) return false;
        int id = cur.id;
        if (screen == Screen.PAUSED_GAME) {
            menuClick();
            if (id == 1) actions.onCameraViewReset();
            else if (id == 2) actions.onResumeRequested();
            else if (id == 3) actions.onMenuRequested();
            return true;
        }
        if (screen == Screen.HUD_EDIT) {
            menuClick();
            if (id == 0) draftHudShowTelemetry = !draftHudShowTelemetry;
            else if (id == 1) draftHudShowElectronics = !draftHudShowElectronics;
            else if (id == 2) draftHudShowPerformance = !draftHudShowPerformance;
            else if (id == 3) draftHudShowWeather = !draftHudShowWeather;
            else if (id == 4) draftHudShowMinimap = !draftHudShowMinimap;
            else if (id == 5) draftHudShowMirror = !draftHudShowMirror;
            else if (id == 6) draftHudShowSpeedometer = !draftHudShowSpeedometer;
            else if (id == 7) draftHudShowControls = !draftHudShowControls;
            else if (id == 8) draftHudShowPedals = !draftHudShowPedals;
            else if (id == 9) draftHudShowHandbrake = !draftHudShowHandbrake;
            else if (id == 14) draftHudShowShifter = !draftHudShowShifter;
            else if (id == 20) {
                draftHudMinimapWidthScale = clamp(
                        Math.round((draftHudMinimapWidthScale - MINIMAP_SIZE_STEP) * 20f) / 20f,
                        MINIMAP_WIDTH_MIN, MINIMAP_WIDTH_MAX);
            } else if (id == 21) {
                draftHudMinimapWidthScale = clamp(
                        Math.round((draftHudMinimapWidthScale + MINIMAP_SIZE_STEP) * 20f) / 20f,
                        MINIMAP_WIDTH_MIN, MINIMAP_WIDTH_MAX);
            } else if (id == 22) {
                draftHudMinimapHeightScale = clamp(
                        Math.round((draftHudMinimapHeightScale - MINIMAP_SIZE_STEP) * 20f) / 20f,
                        MINIMAP_HEIGHT_MIN, MINIMAP_HEIGHT_MAX);
            } else if (id == 23) {
                draftHudMinimapHeightScale = clamp(
                        Math.round((draftHudMinimapHeightScale + MINIMAP_SIZE_STEP) * 20f) / 20f,
                        MINIMAP_HEIGHT_MIN, MINIMAP_HEIGHT_MAX);
            } else if (id == 13) {
                for (int i = 0; i < HUD_ELEMENT_COUNT; i++) {
                    draftHudOffsetX[i] = 0f;
                    draftHudOffsetY[i] = 0f;
                }
                draftHudMinimapWidthScale = MINIMAP_SIZE_DEFAULT;
                draftHudMinimapHeightScale = MINIMAP_SIZE_DEFAULT;
                syncVirtualMirrorOffset();
            } else if (id == 10) {
                draftHudShowTelemetry = true;
                draftHudShowElectronics = true;
                draftHudShowPerformance = true;
                draftHudShowWeather = true;
                draftHudShowMinimap = true;
                draftHudShowMirror = true;
                draftHudShowSpeedometer = true;
                draftHudShowControls = true;
                draftHudShowPedals = true;
                draftHudShowHandbrake = true;
                draftHudShowShifter = true;
            } else if (id == 11) {
                cancelHudEditor();
            } else if (id == 12) {
                commitHudEditor();
            }
            invalidate();
            return true;
        }
        if (screen == Screen.MAIN) {
            menuClick();
            if (id == 0) actions.onPlay();
            else if (id == 7) actions.onMultiplayerRequested();
            else if (id == 1) showGarage();
            else if (id == 2) showMap();
            else if (id == 3) showChallenges();
            else if (id == 4) showSettings();
            else if (id == 5) actions.onExitRequested();
            else if (id == 6) changeScreen(Screen.HANDLING);
            return true;
        }
        if (screen == Screen.PAUSE) {
            menuClick();
            if (id == 0) actions.onResumeRequested();
            else if (id == 1) showSettings();
            else if (id == 9) actions.onHudEditRequested();
            else if (id == 2) showGarage();
            else if (id == 3) showSetup();
            else if (id == 4) actions.onDamageRequested();
            else if (id == 5) showMap();
            else if (id == 10) showTrafficMenu();
            else if (id == 6) showChallenges();
            else if (id == 8) actions.onMultiplayerRequested();
            else if (id == 7) actions.onMainMenuRequested();
            return true;
        }
        if (screen == Screen.TRAFFIC) {
            menuClick();
            if (id == 99) closeTrafficMenu();
            else if (id == 0) {
                boolean activeNow;
                synchronized (simulation) {
                    activeNow = simulation.activeTrafficCount() > 0 && !simulation.multiplayerTrafficSuppressed;
                }
                actions.onTrafficDensityChanged(activeNow
                        ? Simulation.TRAFFIC_DENSITY_OFF : Simulation.TRAFFIC_DENSITY_NORMAL);
            } else if (id == 1) actions.onTrafficRespawnRequested();
            else if (id >= 10 && id < 14) actions.onTrafficDensityChanged(id - 10);
            else if (id == 20 || id == 21) actions.onTrafficModeChanged(id - 20);
            invalidate();
            return true;
        }
        if (screen == Screen.GARAGE) {
            return activateGarageDockTarget(id);
        }
        if (screen == Screen.MAP) {
            menuClick();
            boolean inDrive = mapReturnScreen != Screen.MAIN;
            boolean circuit = RoadNetwork.isCircuitMap();
            MapSpawn[] spawns = activeSpawns();
            if (id == 70) {
                selectedMapSpawn = 0;
                actions.onMapSelected(RoadNetwork.MAP_IMPACT_VALLEY);
                invalidate();
            } else if (id == 71) {
                selectedMapSpawn = 0;
                actions.onMapSelected(RoadNetwork.MAP_NURBURGRING_GP);
                invalidate();
            } else if (id == 99) actions.onMapClosed();
            else if (id == 98 && !circuit) actions.onRouteCleared();
            else if (id == 51) actions.onPlayAt(selectedMapSpawn);
            else if (id == 50) {
                if (inDrive && !circuit) actions.onNavigateToSpawn(selectedMapSpawn);
                else actions.onPlayAt(selectedMapSpawn);
            } else if (id >= 0 && id < spawns.length) {
                selectedMapSpawn = id;
                if (inDrive && !circuit) actions.onNavigateToSpawn(selectedMapSpawn);
                else actions.onPlayAt(selectedMapSpawn);
            }
            return true;
        }
        if (screen == Screen.HANDLING) {
            menuClick();
            if (id == 99) changeScreen(Screen.MAIN);
            else {
                if (id >= 0 && id < 3) selectedHandlingMode = id;
                actions.onHandlingSelected(selectedHandlingMode);
            }
            return true;
        }
        if (screen == Screen.CHALLENGES) {
            menuClick();
            if (id == 99) closeChallenges();
            else {
                if (id >= 0 && id < CrashChallenges.count()) selectedChallenge = id;
                actions.onChallengeSelected(selectedChallenge);
            }
            return true;
        }
        if (screen == Screen.DAMAGE) {
            menuClick();
            if (id == 99) actions.onDamageClosed();
            else if (id == 50) {
                actions.onRepair();
                actions.onDamageRequested();
            }
            return true;
        }
        if (screen == Screen.SETTINGS) {
            if (id == 99) {
                menuClick();
                cancelBindingCapture();
                closeSettings();
                return true;
            }
            if (id == 98 && settingsCategory == SETTINGS_TAB_KEYBINDS) {
                menuClick();
                actions.onResetBindingsRequested();
                invalidate();
                return true;
            }
            if (id == 98 && settingsCategory == SETTINGS_TAB_CAMERA) {
                menuClick();
                cameraSettings.resetDefaults();
                actions.onCameraSettingsChanged(getCameraSettings());
                invalidate();
                return true;
            }
            if (id >= 100 && id < 100 + SETTINGS_TAB_COUNT) {
                int tab = id - 100;
                if (settingsCategory != tab) {
                    cancelBindingCapture();
                    settingsCategory = tab;
                }
                rebuildMenuTargets();
                for (int i = 0; i < menuTargetCount; i++) {
                    if (menuTargets[i].id >= 200) {
                        menuFocusId = menuTargets[i].id;
                        break;
                    }
                }
                menuClick();
                invalidate();
                return true;
            }
            if (settingsCategory == SETTINGS_TAB_GRAPHICS) {
                if (id >= 200 && id <= 202) {
                    menuClick();
                    quality = id - 200;
                    graphicsSettings.applyPreset(quality);
                    actions.onQualityChanged(quality);
                    actions.onGraphicsSettingsChanged(getGraphicsSettings());
                } else if (id >= 230 && id <= 233) {
                    menuClick();
                    graphicsSettings.setViewDistance(id - 230);
                    actions.onGraphicsSettingsChanged(getGraphicsSettings());
                } else if (id >= 240 && id <= 242) {
                    menuClick();
                    graphicsSettings.setTerrainDetail(id - 240);
                    actions.onGraphicsSettingsChanged(getGraphicsSettings());
                } else if (id >= 250 && id <= 252) {
                    menuClick();
                    graphicsSettings.setWorldScenery(id - 250);
                    actions.onGraphicsSettingsChanged(getGraphicsSettings());
                } else if (id >= 260 && id <= 262) {
                    menuClick();
                    graphicsSettings.setSkyAndWeather(id - 260);
                    actions.onGraphicsSettingsChanged(getGraphicsSettings());
                } else if (id == 210 || id == 211) {
                    boolean next = id == 211;
                    menuClick();
                    if (next != rearViewMirrorEnabled) {
                        rearViewMirrorEnabled = next;
                        actions.onRearViewMirrorChanged(next);
                    }
                } else if (id == 215 || id == 216) {
                    boolean next = id == 216;
                    menuClick();
                    if (next != sideMirrorsEnabled) {
                        sideMirrorsEnabled = next;
                        actions.onSideMirrorsChanged(next);
                    }
                } else if (id == 220 || id == 221) {
                    boolean next = id == 221;
                    menuClick();
                    if (next != autoWipersEnabled) {
                        autoWipersEnabled = next;
                        actions.onAutoWipersChanged(next);
                    }
                }
                } else if (settingsCategory == SETTINGS_TAB_CAMERA) {
                if (id == 275 || id == 276) {
                    boolean next = id == 276;
                    menuClick();
                    if (next != cameraSettings.autoCenter) {
                        cameraSettings.autoCenter = next;
                        actions.onCameraSettingsChanged(getCameraSettings());
                    }
                }
            } else if (settingsCategory == SETTINGS_TAB_CONTROLS) {
                selectControlsTabTarget(id);
            } else if (settingsCategory == SETTINGS_TAB_KEYBINDS) {
                if (id >= 300 && id < 300 + ControlBindings.ACTION_COUNT * 2) {
                    int action = (id - 300) / 2;
                    boolean forGamepad = ((id - 300) & 1) == 1;
                    menuClick();
                    if (capturingAction == action && capturingGamepad == forGamepad) {
                        cancelBindingCapture();
                    } else {
                        capturingAction = action;
                        capturingGamepad = forGamepad;
                    }
                }
            } else {
                if (id == 222 || id == 223) {
                    boolean next = id == 223;
                    if (menuClicksEnabled) menuClick();
                    if (next != menuClicksEnabled) {
                        menuClicksEnabled = next;
                        actions.onMenuClicksChanged(next);
                        if (next) menuClick();
                    }
                }
            }
            invalidate();
            return true;
        }
        return false;
    }

    private void drawMenuFocusOverlay(UiCanvas canvas) {
        if (!menuFocusVisible && !gamepadConnected) return;
        MenuTarget cur = ensureValidMenuFocus();
        if (cur == null) return;
        if (cur.circle) {
            float cx = (cur.left + cur.right) * 0.5f;
            float cy = (cur.top + cur.bottom) * 0.5f;
            circleStroke(canvas, cx, cy, cur.radius + 13f, UiCanvas.argb(125, 255, 172, 68), 8f);
            circleStroke(canvas, cx, cy, cur.radius + 13f, ORANGE, 3.8f);
        } else {
            float pad = 4f;
            float r = cur.radius + 3f;
            strokeRound(canvas, cur.left - pad, cur.top - pad,
                    cur.right + pad, cur.bottom + pad, r,
                    UiCanvas.argb(125, 255, 172, 68), 9f);
            strokeRound(canvas, cur.left - pad, cur.top - pad,
                    cur.right + pad, cur.bottom + pad, r,
                    ORANGE, 3.6f);
        }
        if (screen != Screen.PAUSED_GAME) {
            String hint = cur.slider
                    ? "D-PAD L/R: ADJUST  \u2022  D-PAD U/D: MOVE  \u2022  B: BACK"
                    : (screen == Screen.SETTINGS || screen == Screen.GARAGE)
                    ? "D-PAD: NAVIGATE  \u2022  LB/RB: TAB  \u2022  A: SELECT  \u2022  B: BACK"
                    : screen == Screen.MAIN
                    ? "D-PAD: NAVIGATE  \u2022  A: SELECT"
                    : "D-PAD: NAVIGATE  \u2022  A: SELECT  \u2022  B: BACK";
            float hintX = screen == Screen.GARAGE
                    ? (DOCK_PANEL_L + DOCK_PANEL_R) * 0.5f : canvasWidth * 0.5f;
            float hintY = screen == Screen.GARAGE ? canvasHeight - 8f : canvasHeight - 16f;
            label(canvas, hint, hintX, hintY, 16.5f,
                    ORANGE, faceBold, UiCanvas.ALIGN_CENTER);
        }
    }

    private static final class PointerMap {
        private int[] keys = new int[16];
        private int[] values = new int[16];
        private int count;

        void put(int key, int value) {
            for (int i = 0; i < count; i++) {
                if (keys[i] == key) { values[i] = value; return; }
            }
            if (count == keys.length) {
                int[] nk = new int[keys.length * 2];
                int[] nv = new int[values.length * 2];
                System.arraycopy(keys, 0, nk, 0, count);
                System.arraycopy(values, 0, nv, 0, count);
                keys = nk;
                values = nv;
            }
            keys[count] = key;
            values[count] = value;
            count++;
        }

        int get(int key, int fallback) {
            for (int i = 0; i < count; i++) {
                if (keys[i] == key) return values[i];
            }
            return fallback;
        }

        void delete(int key) {
            for (int i = 0; i < count; i++) {
                if (keys[i] == key) {
                    count--;
                    keys[i] = keys[count];
                    values[i] = values[count];
                    return;
                }
            }
        }

        void clear() { count = 0; }
        int size() { return count; }
        int valueAt(int index) { return values[index]; }
    }
    private static boolean in(float x, float y, float l, float t, float r, float b) {
        return x >= l && x <= r && y >= t && y <= b;
    }

    private static boolean between(float value, float min, float max) {
        return value >= min && value <= max;
    }

    private static float distance(float x, float y, float x2, float y2) {
        float dx = x - x2;
        float dy = y - y2;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
