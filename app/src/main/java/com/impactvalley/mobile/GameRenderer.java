package com.impactvalley.mobile;


import java.util.ArrayList;


/** Procedural GLES3 world and a deformable, original four-door sedan. */
public final class GameRenderer {
    private static final int STRIDE = 11;
    private static final int BYTES = STRIDE * 4;
    private static final float DEG = 57.2957795f;
    private static final int[] PALETTE = {
            0xFF26A4AD, 0xFFB9383F, 0xFFDBA546, 0xFFCBD4DD, 0xFF343C52
    };

    private final Simulation simulation;
    private final GlApi gl;
    private volatile ReplayBuffer replayBuffer;
    private ReplayBuffer.Frame replayFrame;
    private boolean snapshotIsReplay;
    private int replayDamageRevision = Integer.MIN_VALUE;
    public static final float MIN_FOV = 35f;
    public static final float MAX_FOV = 115f;
    public static final float MIN_FOV_OFFSET = -28f;
    public static final float MAX_FOV_OFFSET = 38f;

    public volatile int cameraMode = 0;
    public volatile float orbitYaw = 0f;
    public volatile float orbitPitch = 0.24f;
    public volatile float fovOffset = 0f;
    private volatile boolean freeCamActive;
    private volatile boolean afkCinematicActive;
    private volatile boolean lookBackActive;
    private volatile boolean setupCameraActive;
    public volatile float setupOrbitYaw = 2.42f;
    public volatile float setupOrbitPitch = 0.14f;
    public volatile float setupCameraDistance = 4.55f;
    private volatile long afkOrbitEpochMillis;
    private volatile int freeCamMutationSerial;
    private final Object freeCamLock = new Object();
    private final CameraPoseModel.FreeRig freeRig = new CameraPoseModel.FreeRig();
    private volatile int cameraResetGeneration;
    private int appliedCameraResetGeneration;
    /** UI thread publishes the elapsed fraction of the current 60 Hz physics tick. */
    public volatile float renderInterpolation = 1f;
    private float snapshotInterpolation = 1f;
    private volatile int poseResetGeneration;
    private int appliedPoseResetGeneration;
    public volatile GraphicsSettings graphics = new GraphicsSettings();
    public volatile CameraSettings cameraSettings = new CameraSettings();
    public volatile int quality = GraphicsSettings.HIGH;
    public volatile int paintIndex = 0;
    /** The controls menu may park the blades even while rain is falling. */
    public volatile boolean autoWipersEnabled = true;
    /** Renders live 3D cockpit mirror and virtual rear-view camera when enabled. */
    public volatile boolean rearViewMirrorEnabled = true;
    /** Renders live 3D left & right side mirrors in cockpit view when enabled. */
    public volatile boolean sideMirrorsEnabled = true;
    /** Set by HudOverlay while on the driving HUD so the virtual mirror matches its bezel. */
    public volatile boolean virtualMirrorVisible = false;
    public volatile float virtualMirrorOffsetX = 0f;
    public volatile float virtualMirrorOffsetY = 0f;
    private volatile int safeLeftPixels, safeTopPixels, safeRightPixels, safeBottomPixels;
    /** Set to a nonzero ARGB value to override paintIndex. */
    public volatile int paintColor = 0;
    /** True while continuous BeamNG-style rewind recovery is active; renders player car at half opacity. */
    public volatile boolean rewindingActive = false;

    private static final int MIRROR_WIDTH = 360;
    private static final int MIRROR_HEIGHT = 100;
    private static final int SIDE_MIRROR_WIDTH = 224;
    private static final int SIDE_MIRROR_HEIGHT = 112;
    private static final int VCOUNT = VehicleCatalog.COUNT;
    private static final float[][] SIDE_MIRROR_SPECS = buildSideMirrorSpecs();

    private static float[][] buildSideMirrorSpecs() {
        float[][] out = new float[VCOUNT][5];
        for (int i = 0; i < VCOUNT; i++) {
            int style = VehicleCatalog.styleOf(i);
            if (style == VehicleCatalog.STYLE_UTILITY) {
                out[i] = new float[]{ 1.10f, 1.36f, -0.780f, 0.098f, 0.052f };
            } else if (style == VehicleCatalog.STYLE_COUPE) {
                out[i] = new float[]{ 1.04f, 1.17f, -0.720f, 0.090f, 0.044f };
            } else {
                out[i] = new float[]{ 1.04f, 1.27f, -0.760f, 0.092f, 0.046f };
            }
        }
        return out;
    }

    private int program, uMvp, uModel, uCamera, uTint, uAlpha, uFog, uFogColor, uLight, uWetness;
    private int uHeadlightOrigin, uHeadlightDirection, uHeadlightPower;
    private int uTaillightOrigin, uTaillightPower;
    private int skyProgram, skyVao, uSkyHorizon, uSkyCloud, uSkyRain, uSkyYaw,
            uSkyPitch, uSkyTime, uSkyLight;
    private int mirrorProgram, uMirrorMvp, uMirrorTex, uMirrorTint;
    private int mirrorFbo, mirrorTex, mirrorDepthRb;
    private final int[] sideMirrorFbos = new int[2];
    private final int[] sideMirrorTexs = new int[2];
    private final int[] sideMirrorDepthRbs = new int[2];
    private int virtualMirrorVao, virtualMirrorVbo;
    private final int[] cockpitMirrorVaos = new int[VCOUNT];
    private final int[] cockpitMirrorVbos = new int[VCOUNT];
    private final int[][] cockpitSideMirrorVaos = new int[VCOUNT][2];
    private final int[][] cockpitSideMirrorVbos = new int[VCOUNT][2];
    private final int[] flexCockpitMirrorVaos = new int[VCOUNT];
    private final int[] flexCockpitMirrorVbos = new int[VCOUNT];
    private final int[][] flexCockpitSideMirrorVaos = new int[VCOUNT][2];
    private final int[][] flexCockpitSideMirrorVbos = new int[VCOUNT][2];
    private final float[] sideMirrorModel = new float[16];
    private final float[] mirrorView = new float[16];
    private final float[] mirrorProjection = new float[16];
    private final float[] savedViewProjection = new float[16];
    private final float[] mirrorMatrix = new float[16];
    private final float[] mirrorCam = new float[3];
    private final float[] mirrorTarget = new float[3];
    private final float[] mirrorUp = new float[3];
    private final float[] mirrorNdc = new float[4];
    private int width = 1, height = 1;
    private long previousFrameNanos;
    private volatile long externalFrameTimeNanos;
    private float carRewindOpacity = 1f;
    private volatile float publishedCarX, publishedCarZ, publishedCarYaw;
    private volatile boolean publishedCarPoseValid;
    private final float[] projection = new float[16];
    private final float[] view = new float[16];
    private final float[] viewProjection = new float[16];
    private final float[] model = new float[16];
    private final float[] effectModel = new float[16];
    private final float[] mvp = new float[16];
    private final float[] carModel = new float[16];
    private final float[] trafficModel = new float[16];
    private final float[] wheelModel = new float[16];
    private final NurburgringGpTrack.Query surfaceLiftQuery = new NurburgringGpTrack.Query();
    private final float[] instrumentModel = new float[16];
    private final float[] camera = new float[3];
    private final float[] target = new float[3];
    private final float[] desiredCamera = new float[3];
    private final float[] desiredTarget = new float[3];
    private final float[] cameraUp = {0f, 1f, 0f};
    private final float[] desiredUp = {0f, 1f, 0f};
    private boolean cameraReady;
    private float continuousSkyYaw;
    private boolean skyYawReady;
    private final CameraPoseModel poseModel = new CameraPoseModel();
    private final CameraPoseModel.Pose renderPose = new CameraPoseModel.Pose();
    private final CameraPoseModel.FollowRig followRig = new CameraPoseModel.FollowRig();
    private final float[] cockpitLookDir = new float[3];
    private final float[] cockpitLocalLook = new float[3];
    private final float[] chaseOrbitOffset = new float[3];

    private static final int TERRAIN_TILE_SIZE = 96;
    private Mesh[] terrainTiles = new Mesh[0];
    private int[] terrainTileXs = new int[0], terrainTileZs = new int[0];
    private int terrainCenterTileX = Integer.MIN_VALUE, terrainCenterTileZ = Integer.MIN_VALUE;
    private Mesh[] highwayDetailTiles = new Mesh[0];
    private int[] highwayDetailTileZs = new int[0];
    private Mesh details, worldNightGlow, body, cockpitBody, windows, trim, interior, wheel, shadow;
    private Mesh[] cityChunks = new Mesh[0];
    private final float[][] cityChunkBounds = new float[5][6];
    private Mesh crate, barrel, trafficCone, breakableBarrier;
    private Mesh roadSign, woodFence, lightPole, guardrail;
    private final Mesh[] playerBodies = new Mesh[VCOUNT];
    private final Mesh[] playerCockpitBodies = new Mesh[VCOUNT];
    private final Mesh[] playerCockpitTrim = new Mesh[VCOUNT];
    private final Mesh[] playerFrontBumperPaint = new Mesh[VCOUNT];
    private final Mesh[] playerRearBumperPaint = new Mesh[VCOUNT];
    private final boolean[] hasFlexbody = new boolean[VCOUNT];
    private final float[] flexbodyWheelTrackX = new float[VCOUNT];
    private final float[] flexbodyFrontWheelZ = new float[VCOUNT];
    private final float[] flexbodyRearWheelZ = new float[VCOUNT];
    private final FlexbodyMeshLoader.Pack[] pendingFlexbodyPacks = new FlexbodyMeshLoader.Pack[VCOUNT];
    private final Object flexbodyLock = new Object();
    private boolean surfaceReady;
    // Traffic shells have their own immutable GPU buffers. A player dent can
    // never bleed into an NPC car that happens to share the same body style.
    private final Mesh[] trafficBodies = new Mesh[VCOUNT], trafficScars = new Mesh[VCOUNT];
    private final Mesh[] remoteDeformedBodies = new Mesh[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final int[] remoteDeformedType = new int[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final int[] remoteDeformedDamage = new int[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final int[] remoteDeformedPanels = new int[RemotePlayer.MAX_REMOTE_PLAYERS];
    private final Mesh[] playerWindows = new Mesh[VCOUNT], playerTrim = new Mesh[VCOUNT], playerInterior = new Mesh[VCOUNT];
    private final Mesh[] playerCockpitInterior = new Mesh[VCOUNT];
    private final Mesh[] playerFrontBumper = new Mesh[VCOUNT], playerRearBumper = new Mesh[VCOUNT];
    private final Mesh[] playerCockpitFrame = new Mesh[VCOUNT], playerCockpitGlass = new Mesh[VCOUNT];
    private final Mesh[] playerFlexCockpitGlass = new Mesh[VCOUNT];
    private final Mesh[] playerSteeringWheels = new Mesh[VCOUNT];
    private final Mesh[] playerFlexGaugeCluster = new Mesh[VCOUNT];
    private final Mesh[] playerFlexGaugeBacklight = new Mesh[VCOUNT];
    private final Mesh[][] playerCockpitSideMirrorHousing = new Mesh[VCOUNT][2];
    private final Mesh[] playerInstrumentBacklight = new Mesh[VCOUNT];
    private final Mesh[][] playerLitHeadlights = new Mesh[VCOUNT][2];
    private final Mesh[][] playerUnlitHeadlights = new Mesh[VCOUNT][2];
    private final Mesh[][] playerHeadlightDrl = new Mesh[VCOUNT][2];
    private final Mesh[][] playerHeadlightGlow = new Mesh[VCOUNT][2];
    private final Mesh[] playerRunningTailLights = new Mesh[VCOUNT];
    private final Mesh[] playerUnlitTailLights = new Mesh[VCOUNT];
    private final Mesh[] playerTailLightGlow = new Mesh[VCOUNT];
    private final Mesh[] playerBrakeLightGlow = new Mesh[VCOUNT];
    private final Mesh[] playerGlassCracks = new Mesh[VCOUNT];
    private final Mesh[][] damagedHeadlights = new Mesh[VCOUNT][2];
    private final Mesh[] playerWheels = new Mesh[VCOUNT];
    private final Mesh[] playerBrakeLights = new Mesh[VCOUNT];
    private final Mesh[] playerWindowFixed = new Mesh[VCOUNT], playerTrimFixed = new Mesh[VCOUNT];
    private final Mesh[][] playerDoorGlass = new Mesh[VCOUNT][4];
    private final Mesh[][] playerPanelTrim = new Mesh[VCOUNT][4];
    private final Mesh[][] detachedPanels = new Mesh[VCOUNT][4];
    private final Mesh[][] detachedPanelGlass = new Mesh[VCOUNT][4];
    private final Mesh[][] detachedPanelTrim = new Mesh[VCOUNT][4];
    private final Mesh[][] panelScars = new Mesh[VCOUNT][4];
    private final Mesh[][] aeroFront = new Mesh[VCOUNT][6], aeroRear = new Mesh[VCOUNT][6];
    private final Mesh[][] turboFront = new Mesh[VCOUNT][6], turboRear = new Mesh[VCOUNT][6];
    private final Mesh[][] wheelUpgradeTrim = new Mesh[VCOUNT][6], cabinStructure = new Mesh[VCOUNT][6];
    private int vehicleType = -1;
    private int terrainQuality = -1;
    private int terrainRadius = -1;
    private int loadedMapId = -1;
    private int highwayDetailsTileZ = Integer.MIN_VALUE;
    private int highwayDetailsQuality = -1;
    private int highwayDetailsRadius = -1;
    private Mesh frontBumper, rearBumper, glassCracks;
    private Mesh cockpitFrame, cockpitGlass, steeringWheel, gaugeNeedle;
    private final Mesh[] gaugeDigits = new Mesh[10];
    private Mesh gaugeReverse, gaugeNeutral;
    private Mesh ignitionLampOn, ignitionLampWarn;
    private final ArrayList<Impact> impacts = new ArrayList<>();
    private Simulation.DamageEvent lastDamageEvent;
    private Simulation.DamageEvent lastEffectDamageEvent;
    private Impact pendingEffectImpact;
    private int renderedImpacts = -1;
    private int renderedPanelMask = -1;
    private final float[] suspension = new float[4];
    private final float[] wheelSpin = new float[4];
    private final float[] wheelDamage = new float[4];
    private final float[] tireSlip = new float[4];
    private boolean brakeLight;
    private boolean ignitionOn = true, engineRunning = true;
    private final float[] obstacleX = new float[Simulation.OBSTACLES.length];
    private final float[] obstacleZ = new float[Simulation.OBSTACLES.length];
    private final float[] obstacleIntegrity = new float[Simulation.OBSTACLES.length];
    private final boolean[] obstacleActive = new boolean[Simulation.OBSTACLES.length];
    private float[] structuralField = new float[90000];
    private float[] nodeState = new float[0];
    private boolean nodeStateValid;
    private float carX, carY, carZ, carYaw, carPitch, carRoll, speed, rpm, visualSteer;
    private float carPrevX, carPrevY, carPrevZ, carPrevYaw, carPrevPitch, carPrevRoll;
    private boolean carPrevValid;
    private final float[] actorInterpPose = new float[5];
    private int gear;
    private float glassDamage, frontBumperDamage, rearBumperDamage, aeroDamage;
    private final float[] detachedPartPose =
            new float[ReplayBuffer.DETACHED_PART_COUNT * ReplayBuffer.DETACHED_PART_STRIDE];
    private final boolean[] detachedPartActive =
            new boolean[ReplayBuffer.DETACHED_PART_COUNT];
    private float roofDamage, leftDoorDamage, rightDoorDamage, trunkDamage;
    private int aeroLevel, turboLevel, wheelVisualLevel, structureLevel;
    private int frontWheelOffsetMm, rearWheelOffsetMm;
    private float weatherRain, weatherCloud, weatherLight = 1f;
    private float headlightVisualLevel;
    private float wiperPhase, wiperAmplitude, prevWiperSweep = 0.06f;
    private float rainFlowPhase;
    private static final int MAX_WINDSHIELD_DROPS = 160;
    private final float[] dropletClearedUntil = new float[MAX_WINDSHIELD_DROPS];
    private final float[] windshieldCorners = new float[12];
    private final float[] headlightOrigin = new float[3];
    private final float[] taillightOrigin = new float[3];
    private float weatherVisibility = 4300f, asphaltWetness, gravelWetness;
    private float grassWetness, asphaltWaterFilm, weatherVisualTime;
    private TrafficSnapshot[] traffic = new TrafficSnapshot[0];
    private final RemoteSnapshot[] remotes = makeRemoteSnapshots();
    private final float[] publishedViewProjection = new float[16];
    private volatile boolean viewProjectionPublished;

    private static RemoteSnapshot[] makeRemoteSnapshots() {
        RemoteSnapshot[] arr = new RemoteSnapshot[RemotePlayer.MAX_REMOTE_PLAYERS];
        for (int i = 0; i < arr.length; i++) arr[i] = new RemoteSnapshot();
        return arr;
    }

    private static final class RemoteSnapshot {
        boolean active;
        float x, y, z, yaw, pitch, roll, steer, wheelSpin, damage;
        float prevX, prevY, prevZ, prevYaw, prevPitch, prevRoll, prevSteer, prevWheelSpin;
        boolean prevValid;
        int vehicleType, paintIndex, detachedMask, packedRegionDamage;
        int frontWheelOffsetMm, rearWheelOffsetMm;
        int frontRideHeightMm, rearRideHeightMm;
        int aeroLevel, turboLevel, structureLevel, wheelVisualLevel;
        float aeroDamage;
        float speedKmh, tireSlip, engineTemp;
        final float[] regionDamage = new float[6];
        float pendingSparkBurst;
        float engineSmokeAcc, tireSmokeAcc;
        boolean brakeLight, headlights;
    }

    /** Copies the current vsync-interpolated 3D pose of an active remote peer for HUD nameplates. */
    public boolean renderedRemotePose(int slot, float[] outXYZ) {
        if (slot < 0 || slot >= remotes.length || outXYZ == null || outXYZ.length < 3) return false;
        RemoteSnapshot r = remotes[slot];
        if (!r.active) return false;
        outXYZ[0] = r.x;
        outXYZ[1] = r.y;
        outXYZ[2] = r.z;
        return true;
    }

    /** Projects a 3D world point to normalized [0..1] screen coordinates (Y top-down). */
    public boolean projectWorldToScreen(float x, float y, float z, float[] outNormXY) {
        if (!viewProjectionPublished || outNormXY == null || outNormXY.length < 2) return false;
        float clipX, clipY, clipZ, clipW;
        synchronized (publishedViewProjection) {
            clipX = publishedViewProjection[0] * x + publishedViewProjection[4] * y
                    + publishedViewProjection[8] * z + publishedViewProjection[12];
            clipY = publishedViewProjection[1] * x + publishedViewProjection[5] * y
                    + publishedViewProjection[9] * z + publishedViewProjection[13];
            clipZ = publishedViewProjection[2] * x + publishedViewProjection[6] * y
                    + publishedViewProjection[10] * z + publishedViewProjection[14];
            clipW = publishedViewProjection[3] * x + publishedViewProjection[7] * y
                    + publishedViewProjection[11] * z + publishedViewProjection[15];
        }
        if (clipW <= 0.25f) return false;
        float ndcX = clipX / clipW;
        float ndcY = clipY / clipW;
        float ndcZ = clipZ / clipW;
        if (ndcZ < -1.05f || ndcZ > 1.05f || ndcX < -1.15f || ndcX > 1.15f
                || ndcY < -1.15f || ndcY > 1.15f) {
            return false;
        }
        outNormXY[0] = (ndcX + 1f) * 0.5f;
        outNormXY[1] = (1f - ndcY) * 0.5f;
        return true;
    }
    private static final int MAX_SKIDS = 896, MAX_PARTICLES = 384;
    private static final int MAX_RAIN_STREAKS = 96, MAX_SPRAY_PARTICLES = 360;
    private final SkidSegment[] skidSegments = new SkidSegment[MAX_SKIDS];
    private final Particle[] particles = new Particle[MAX_PARTICLES];
    private final SprayParticle[] sprayParticles = new SprayParticle[MAX_SPRAY_PARTICLES];
    private final float[] wheelPreviousX = new float[4], wheelPreviousZ = new float[4];
    private final float[] wheelPreviousGroundY = new float[4];
    private final float[] smokeAccumulator = new float[4];
    private final float[] sprayMistAcc = new float[4], sprayDropAcc = new float[4];
    private final boolean[] wheelPreviousValid = new boolean[4];
    private final float[] effectImpactWorld = new float[3];
    private int skidCursor, particleCursor, sprayCursor, effectRandom = 0x25C6B5D1;
    private float effectTime, previousEffectCarX, previousEffectCarZ;
    private float smoothCarVx, smoothCarVz, trafficSprayAcc;
    private boolean previousEffectCarValid, smoothCarVelValid;
    private int lastRenderedAfterfireCounter = -1;
    private float pendingAfterfireIntensity;
    private final float[] exhaustTipWorld = new float[3];
    private EffectMesh skidMesh, particleMesh, weatherMesh, windshieldMesh, navMesh;
    private volatile RouteNavigator routeNavigator;
    private final float[] navPtsX = new float[256];
    private final float[] navPtsY = new float[256];
    private final float[] navPtsZ = new float[256];
    private int navPointCount;
    private boolean navActive;
    private boolean navArrived;
    private float navDestX, navDestY, navDestZ;
    private static final int NAV_SMOOTH_CAP = 512;
    private final float[] navSmoothX = new float[NAV_SMOOTH_CAP];
    private final float[] navSmoothY = new float[NAV_SMOOTH_CAP];
    private final float[] navSmoothZ = new float[NAV_SMOOTH_CAP];
    private final float[] navTanX = new float[NAV_SMOOTH_CAP];
    private final float[] navTanZ = new float[NAV_SMOOTH_CAP];
    private final float[] navDistToDest = new float[NAV_SMOOTH_CAP];
    private final float[] navTurnAlert = new float[NAV_SMOOTH_CAP];
    private final float[] navTurnSign = new float[NAV_SMOOTH_CAP];
    private final int[] navTurnNodeIndex = new int[32];
    private final float[] navTurnNodeRad = new float[32];
    private int navSmoothCount;
    private int navTurnNodeCount;
    private final float[] navSampleA = new float[7];
    private final float[] navSampleB = new float[7];
    private final float[] navSampleC = new float[7];
    private final float[] navRibbonPrev = new float[7];
    private final float[] navRibbonCurr = new float[7];
    private float navAnimTime;

    public GameRenderer(Simulation simulation, GlApi gl) {
        this.gl = gl;
        this.simulation = simulation;
        for (int i = 0; i < skidSegments.length; i++) skidSegments[i] = new SkidSegment();
        for (int i = 0; i < particles.length; i++) particles[i] = new Particle();
        for (int i = 0; i < sprayParticles.length; i++) sprayParticles[i] = new SprayParticle();
    }

    /** Assign once before the surface starts. The playback frame belongs to the GL thread. */
    public void setReplayBuffer(ReplayBuffer replay) {
        replayBuffer = replay;
        replayFrame = replay == null ? null : replay.newFrame();
    }

    /** Shares the live road-graph route navigator for 3D road guidance chevrons and trail. */
    public void setRouteNavigator(RouteNavigator navigator) {
        routeNavigator = navigator;
    }

    /** Supplies the display vsync timestamp (in nanoseconds) so animations stay locked to refresh rate. */
    public void setFrameTimeNanos(long frameTimeNanos) {
        this.externalFrameTimeNanos = frameTimeNanos;
    }

    public boolean hasRenderedCarPose() { return publishedCarPoseValid; }
    public float renderedCarX() { return publishedCarX; }
    public float renderedCarZ() { return publishedCarZ; }
    public float renderedCarYaw() { return publishedCarYaw; }

    public void nextCamera() {
        if (afkCinematicActive) {
            setAfkCinematicActive(false);
            return;
        }
        if (freeCamActive) {
            exitFreeCamera();
            return;
        }
        cameraMode = (cameraMode + 1) % 3;
        cameraResetGeneration++;
    }

    public void setAfkCinematicActive(boolean active) {
        if (afkCinematicActive == active) return;
        if (active) {
            afkOrbitEpochMillis = uptimeMillis();
        }
        afkCinematicActive = active;
        cameraResetGeneration++;
    }

    public boolean isAfkCinematicActive() {
        return afkCinematicActive;
    }

    public void setLookBackActive(boolean active) {
        if (lookBackActive == active) return;
        lookBackActive = active;
        cameraResetGeneration++;
    }

    public boolean isLookBackActive() {
        return lookBackActive;
    }

    public void setSetupCameraActive(boolean active) {
        if (setupCameraActive == active) return;
        setupCameraActive = active;
        if (active) {
            resetSetupCamera();
        } else {
            cameraResetGeneration++;
        }
    }

    public boolean isSetupCameraActive() {
        return setupCameraActive;
    }

    public void resetSetupCamera() {
        setupOrbitYaw = 2.42f;
        setupOrbitPitch = 0.14f;
        setupCameraDistance = 4.55f;
        cameraResetGeneration++;
    }

    public void adjustSetupCameraOrbit(float deltaYaw, float deltaPitch) {
        float nextYaw = setupOrbitYaw + deltaYaw;
        float pi = (float) Math.PI;
        while (nextYaw > pi) nextYaw -= 2f * pi;
        while (nextYaw < -pi) nextYaw += 2f * pi;
        setupOrbitYaw = nextYaw;
        setupOrbitPitch = clamp(setupOrbitPitch + deltaPitch, -0.04f, 0.95f);
    }

    /** Detaches into a BeamNG-style free camera starting at the active camera's pose. */
    public void enterFreeCamera() {
        synchronized (freeCamLock) {
            if (freeCamActive) return;
            if (cameraReady) {
                freeRig.attachFrom(camera[0], camera[1], camera[2],
                        target[0], target[1], target[2]);
            } else {
                float sx = (float) Math.sin(carYaw), cz = (float) Math.cos(carYaw);
                freeRig.attachFrom(carX - sx * 6.2f, carY + 2.1f, carZ + cz * 6.2f,
                        carX, carY, carZ);
            }
            freeCamActive = true;
            freeCamMutationSerial++;
        }
    }

    /** Returns directly to the last camera mode and its saved position around the car. */
    public void exitFreeCamera() {
        synchronized (freeCamLock) {
            if (!freeCamActive) return;
            freeCamActive = false;
            freeCamMutationSerial++;
        }
        cameraResetGeneration++;
    }

    public boolean isFreeCameraActive() {
        return freeCamActive;
    }

    public int freeCameraMutationSerial() {
        return freeCamMutationSerial;
    }

    public void rotateFreeCamera(float deltaYaw, float deltaPitch) {
        synchronized (freeCamLock) {
            if (!freeCamActive) return;
            freeRig.rotate(deltaYaw, deltaPitch);
            freeCamMutationSerial++;
        }
    }

    public boolean stepFreeCamera(float forwardInput, float rightInput, float upInput,
                                  float speedMetersPerSec, float dt) {
        synchronized (freeCamLock) {
            if (!freeCamActive) return false;
            boolean hadInput = Math.abs(forwardInput) > 0.001f
                    || Math.abs(rightInput) > 0.001f
                    || Math.abs(upInput) > 0.001f;
            if (!hadInput && !freeRig.isMoving()) return false;
            float minY = Simulation.terrainHeight(freeRig.x, freeRig.z) + 0.30f;
            freeRig.step(forwardInput, rightInput, upInput, speedMetersPerSec, dt, minY);
            float groundAfter = Simulation.terrainHeight(freeRig.x, freeRig.z) + 0.30f;
            if (freeRig.y < groundAfter) freeRig.y = groundAfter;
            freeCamMutationSerial++;
            return true;
        }
    }

    /** Restores the selected camera's forward view without switching cameras. */
    public void resetCameraView() {
        if (freeCamActive) {
            synchronized (freeCamLock) {
                freeRig.lookAt(carX, carY, carZ);
                freeCamMutationSerial++;
            }
            return;
        }
        orbitYaw = 0f;
        orbitPitch = .24f;
        cameraResetGeneration++;
    }

    public static float baseFovForMode(int mode) {
        return mode == 2 ? 74f : mode == 1 ? 68f : 63f;
    }

    public float currentBaseFov() {
        int mode = (freeCamActive || afkCinematicActive) ? 0 : cameraMode;
        return clamp(baseFovForMode(mode) + fovOffset, MIN_FOV, MAX_FOV);
    }

    public float setFovOffset(float offsetDegrees) {
        fovOffset = clamp(offsetDegrees, MIN_FOV_OFFSET, MAX_FOV_OFFSET);
        cameraSettings.setFovOffsetDeg(fovOffset);
        return currentBaseFov();
    }

    public float adjustFov(float deltaDegrees) {
        float base = baseFovForMode((freeCamActive || afkCinematicActive) ? 0 : cameraMode);
        float minOffset = Math.max(MIN_FOV_OFFSET, MIN_FOV - base);
        float maxOffset = Math.min(MAX_FOV_OFFSET, MAX_FOV - base);
        fovOffset = clamp(fovOffset + deltaDegrees, minOffset, maxOffset);
        cameraSettings.setFovOffsetDeg(fovOffset);
        return clamp(base + fovOffset, MIN_FOV, MAX_FOV);
    }

    public void setCameraSettings(CameraSettings settings) {
        CameraSettings copy = new CameraSettings(settings);
        cameraSettings = copy;
        fovOffset = clamp(copy.fovOffsetDeg, MIN_FOV_OFFSET, MAX_FOV_OFFSET);
    }

    /** Invalidates GL pose history after a user reset or a new drive starts. */
    public void resetVisualPose() {
        poseResetGeneration++;
    }

    /** Shares safe display insets so the virtual mirror aligns pixel-for-pixel with the HUD bezel. */
    public void setSafeInsets(int left, int top, int right, int bottom) {
        safeLeftPixels = Math.max(0, left);
        safeTopPixels = Math.max(0, top);
        safeRightPixels = Math.max(0, right);
        safeBottomPixels = Math.max(0, bottom);
    }

    public void onSurfaceCreated() {
        gl.glClearColor(0.69f, 0.81f, 0.91f, 1f);
        gl.glEnable(GlApi.GL_DEPTH_TEST);
        gl.glDepthFunc(GlApi.GL_LEQUAL);
        gl.glDisable(GlApi.GL_CULL_FACE);
        gl.glEnable(GlApi.GL_BLEND);
        gl.glBlendFunc(GlApi.GL_SRC_ALPHA, GlApi.GL_ONE_MINUS_SRC_ALPHA);
        Mat4.setIdentityM(effectModel, 0);
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER);
        uMvp = gl.glGetUniformLocation(program, "uMvp");
        uModel = gl.glGetUniformLocation(program, "uModel");
        uCamera = gl.glGetUniformLocation(program, "uCamera");
        uTint = gl.glGetUniformLocation(program, "uTint");
        uAlpha = gl.glGetUniformLocation(program, "uAlpha");
        uFog = gl.glGetUniformLocation(program, "uFogEnd");
        uFogColor = gl.glGetUniformLocation(program, "uFogColor");
        uLight = gl.glGetUniformLocation(program, "uLight");
        uWetness = gl.glGetUniformLocation(program, "uWetness");
        uHeadlightOrigin = gl.glGetUniformLocation(program, "uHeadlightOrigin");
        uHeadlightDirection = gl.glGetUniformLocation(program, "uHeadlightDirection");
        uHeadlightPower = gl.glGetUniformLocation(program, "uHeadlightPower");
        uTaillightOrigin = gl.glGetUniformLocation(program, "uTaillightOrigin");
        uTaillightPower = gl.glGetUniformLocation(program, "uTaillightPower");
        skyProgram = createProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER);
        uSkyHorizon = gl.glGetUniformLocation(skyProgram, "uHorizon");
        uSkyCloud = gl.glGetUniformLocation(skyProgram, "uCloud");
        uSkyRain = gl.glGetUniformLocation(skyProgram, "uRain");
        uSkyYaw = gl.glGetUniformLocation(skyProgram, "uYaw");
        uSkyPitch = gl.glGetUniformLocation(skyProgram, "uPitch");
        uSkyTime = gl.glGetUniformLocation(skyProgram, "uTime");
        uSkyLight = gl.glGetUniformLocation(skyProgram, "uLight");
        skyVao = gl.glGenVertexArray();
        initRearViewMirrorResources();
        terrainTiles = new Mesh[0];
        terrainTileXs = terrainTileZs = new int[0];
        terrainQuality = -1;
        terrainRadius = -1;
        terrainCenterTileX = terrainCenterTileZ = Integer.MIN_VALUE;
        highwayDetailsTileZ = Integer.MIN_VALUE;
        highwayDetailsQuality = -1;
        highwayDetailsRadius = -1;
        highwayDetailTiles = new Mesh[0];
        highwayDetailTileZs = new int[0];
        loadedMapId = RoadNetwork.activeMap();
        details = (RoadNetwork.isCircuitMap()
                ? buildNurburgringGpDetails() : buildDetails()).upload(gl, false);
        worldNightGlow = (RoadNetwork.isCircuitMap()
                ? buildNurburgringGpNightGlow() : new Builder()).upload(gl, false);
        buildCityChunks();
        Builder[] styleBuilders = {buildBody(), buildPickupBody(), buildCoupeBody()};
        for (int type = 0; type < VCOUNT; type++) {
            int style = VehicleCatalog.styleOf(type);
            Builder sb = styleBuilders[style];
            playerBodies[type] = sb.upload(gl, true);
            playerBodies[type].configurePanelRegions(type);
            playerCockpitBodies[type] = sb.selectCockpitFront(style).upload(gl, true);
            playerCockpitBodies[type].configurePanelRegions(type);
            for (int region = 0; region < 4; region++)
                detachedPanels[type][region] = sb
                        .selectPanel(style, region, Builder.BODY, true).upload(gl, false);
            trafficBodies[type] = sb.upload(gl, false);
        }
        body = playerBodies[0];
        cockpitBody = playerCockpitBodies[0];
        for (int i = 0; i < remoteDeformedBodies.length; i++) {
            remoteDeformedBodies[i] = null;
            remoteDeformedType[i] = -1;
            remoteDeformedDamage[i] = 0;
            remoteDeformedPanels[i] = 0;
        }
        steeringWheel = buildSteeringWheel().upload(gl, false);
        for (int type = 0; type < VCOUNT; type++) {
            playerSteeringWheels[type] = buildVehicleSteeringWheel(type).upload(gl, false);
            playerFlexGaugeCluster[type] = buildFlexGaugeCluster(type, false).upload(gl, false);
            playerFlexGaugeBacklight[type] = buildFlexGaugeCluster(type, true).upload(gl, false);
        }
        gaugeNeedle = buildGaugeNeedle().upload(gl, false);
        for (int digit = 0; digit < gaugeDigits.length; digit++)
            gaugeDigits[digit] = buildGaugeDigit(digit).upload(gl, false);
        gaugeReverse = buildGaugeLetter('R', 0xFFF0A56D).upload(gl, false);
        gaugeNeutral = buildGaugeLetter('N', 0xFF8AE1D9).upload(gl, false);
        ignitionLampOn = buildIndicatorLamp(0xFF52F29B).upload(gl, false);
        ignitionLampWarn = buildIndicatorLamp(0xFFFFAC44).upload(gl, false);
        shadow = buildShadow().upload(gl, false);
        crate = buildCrate().upload(gl, false);
        barrel = buildBarrel().upload(gl, false);
        trafficCone = buildTrafficCone().upload(gl, false);
        breakableBarrier = buildBreakableBarrier().upload(gl, false);
        roadSign = buildRoadSign().upload(gl, false);
        woodFence = buildWoodFence().upload(gl, false);
        lightPole = buildLightPole().upload(gl, false);
        guardrail = buildGuardrail().upload(gl, false);
        for (int type = 0; type < VCOUNT; type++) {
            int style = VehicleCatalog.styleOf(type);
            Builder variantWindows = style == 0 ? buildWindows() : buildVariantWindows(style);
            Builder variantTrim = style == 0 ? buildTrim() : buildVariantTrim(style);
            playerWindows[type] = variantWindows.upload(gl, false);
            playerTrim[type] = variantTrim.upload(gl, false);
            playerCockpitTrim[type] = playerTrim[type];
            buildPlayerPanelAccessories(type, variantWindows, variantTrim);
            playerInterior[type] = buildInterior(type, false).upload(gl, false);
            playerCockpitInterior[type] = buildInterior(type, true).upload(gl, false);
            playerFrontBumper[type] = (style == 0 ? buildBumper(true) : buildVariantBumper(style, true)).upload(gl, false);
            playerRearBumper[type] = (style == 0 ? buildBumper(false) : buildVariantBumper(style, false)).upload(gl, false);
            playerFrontBumperPaint[type] = null;
            playerRearBumperPaint[type] = null;
            playerCockpitFrame[type] = (style == 0 ? buildCockpitFrame() : buildVariantCockpitFrame(style)).upload(gl, false);
            playerCockpitGlass[type] = (style == 0 ? buildCockpitGlass() : buildVariantCockpitGlass(style)).upload(gl, false);
            playerGlassCracks[type] = (style == 0 ? buildGlassCracks() : buildVariantGlassCracks(style)).upload(gl, false);
            playerWheels[type] = (style == 0 ? buildWheel() : buildVariantWheel(style)).upload(gl, false);
            for (int side = 0; side < 2; side++) {
                playerCockpitSideMirrorHousing[type][side] =
                        buildCockpitSideMirrorHousing(type, side == 0 ? -1f : 1f).upload(gl, false);
            }
            playerBrakeLights[type] = buildBrakeLights(style).upload(gl, false);
            playerRunningTailLights[type] = buildRunningTailLights(style).upload(gl, false);
            playerInstrumentBacklight[type] = buildInstrumentBacklight(type).upload(gl, false);
            trafficScars[type] = buildTrafficScars(style).upload(gl, false);
            for (int side = 0; side < 2; side++) {
                damagedHeadlights[type][side] =
                        buildDamagedHeadlight(style, side == 0 ? -1f : 1f).upload(gl, false);
                playerLitHeadlights[type][side] =
                        buildLitHeadlight(style, side == 0 ? -1f : 1f).upload(gl, false);
            }
            for (int panel = 0; panel < 4; panel++)
                panelScars[type][panel] = buildPanelScars(style, panel).upload(gl, false);
            for (int level = 1; level <= 5; level++) {
                aeroFront[type][level] = buildAeroFront(style, level).upload(gl, false);
                aeroRear[type][level] = buildAeroRear(style, level).upload(gl, false);
                turboFront[type][level] = buildTurboFront(style, level).upload(gl, false);
                turboRear[type][level] = buildTurboRear(style, level).upload(gl, false);
                wheelUpgradeTrim[type][level] = buildWheelUpgradeTrim(style, level).upload(gl, false);
                cabinStructure[type][level] = buildCabinStructure(style, level).upload(gl, false);
            }
        }
        windows = playerWindows[0];
        trim = playerTrim[0];
        interior = playerInterior[0];
        wheel = playerWheels[0];
        frontBumper = playerFrontBumper[0];
        rearBumper = playerRearBumper[0];
        cockpitFrame = playerCockpitFrame[0];
        cockpitGlass = playerCockpitGlass[0];
        glassCracks = playerGlassCracks[0];
        surfaceReady = true;
        applyPendingFlexbodyPacks();
        skidMesh = new EffectMesh(gl, MAX_SKIDS * 6);
        particleMesh = new EffectMesh(gl, MAX_PARTICLES * 18);
        weatherMesh = new EffectMesh(gl, MAX_RAIN_STREAKS * 6 + MAX_SPRAY_PARTICLES * 18);
        windshieldMesh = new EffectMesh(gl, (MAX_WINDSHIELD_DROPS * 5 + 96) * 6);
        navMesh = new EffectMesh(gl, 2048 * 6);
        clearEffects();
        weatherVisualTime = 0f;
        navAnimTime = 0f;
        wiperPhase = wiperAmplitude = 0f;
        prevWiperSweep = 0.06f;
        rainFlowPhase = 0f;
        for (int i = 0; i < dropletClearedUntil.length; i++)
            dropletClearedUntil[i] = 0f;
        vehicleType = -1;
        renderedImpacts = -1;
        renderedPanelMask = -1;
        nodeStateValid = false;
        snapshotIsReplay = false;
        replayDamageRevision = Integer.MIN_VALUE;
        cameraReady = false;
        followRig.reset();
        skyYawReady = false;
        previousFrameNanos = 0;
        poseModel.reset();
    }

    /** Keeps the intact vehicle cheap to draw while preparing exact door and trim cutouts. */
    private void buildPlayerPanelAccessories(int type, Builder glass, Builder trimBuilder) {
        playerWindowFixed[type] = glass.selectPanel(type, BodyPanelRegion.NONE,
                Builder.GLASS, false).upload(gl, false);
        playerTrimFixed[type] = trimBuilder.selectPanel(type, BodyPanelRegion.NONE,
                Builder.TRIM, false).upload(gl, false);
        for (int region = 0; region < 4; region++) {
            playerPanelTrim[type][region] = trimBuilder.selectPanel(type, region,
                    Builder.TRIM, false).upload(gl, false);
            detachedPanelTrim[type][region] = trimBuilder.selectPanel(type, region,
                    Builder.TRIM, true).upload(gl, false);
            if (region == BodyPanelRegion.LEFT_DOOR || region == BodyPanelRegion.RIGHT_DOOR) {
                playerDoorGlass[type][region] = glass.selectPanel(type, region,
                        Builder.GLASS, false).upload(gl, false);
                detachedPanelGlass[type][region] = glass.selectPanel(type, region,
                        Builder.GLASS, true).upload(gl, false);
            }
        }
    }

    private static float panelCenterX(int type, int region) {
        int style = VehicleCatalog.styleOf(type);
        if (region < BodyPanelRegion.LEFT_DOOR) return 0f;
        float side = region == BodyPanelRegion.LEFT_DOOR ? -1f : 1f;
        return side * (style == 1 ? .97f : style == 2 ? .93f : .91f);
    }

    private static float panelCenterY(int type, int region) {
        int style = VehicleCatalog.styleOf(type);
        if (region == BodyPanelRegion.HOOD)
            return style == 1 ? 1.05f : style == 2 ? .93f : 1.02f;
        if (region == BodyPanelRegion.TRUNK)
            return style == 1 || style == 2 ? .91f : 1.02f;
        return style == 1 ? .78f : style == 2 ? .70f : .76f;
    }

    private static float panelCenterZ(int type, int region) {
        int style = VehicleCatalog.styleOf(type);
        if (region == BodyPanelRegion.HOOD) return style == 1 ? -1.82f : -1.72f;
        if (region == BodyPanelRegion.TRUNK) return style == 1 ? 2.56f : 1.72f;
        return style == 1 ? -.16f : 0f;
    }

    private static int trimPanelRegion(int type, float x, float y, float z) {
        int region = BodyPanelRegion.at(type, x, y, z);
        if (region != BodyPanelRegion.NONE) return region;
        int style = VehicleCatalog.styleOf(type);
        float rear = style == 1 ? .57f : style == 2 ? .63f : 1.04f;
        if (Math.abs(x) > .84f && z > -.88f && z < rear
                && y > .68f && y < 1.29f)
            return x < 0f ? BodyPanelRegion.LEFT_DOOR : BodyPanelRegion.RIGHT_DOOR;
        return BodyPanelRegion.NONE;
    }

    public void onSurfaceChanged(int width, int height) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        gl.glViewport(0, 0, this.width, this.height);
    }

    /** Queues a parsed binary .ivmesh flexbody car pack for upload on the GL thread. */
    public void queueFlexbodyPack(int type, FlexbodyMeshLoader.Pack pack) {
        if (type < 0 || type >= VCOUNT || pack == null) return;
        synchronized (flexbodyLock) {
            pendingFlexbodyPacks[type] = pack;
        }
    }

    public boolean isFlexbodyLoaded(int type) {
        return type >= 0 && type < VCOUNT && hasFlexbody[type];
    }

    private void applyPendingFlexbodyPacks() {
        if (!surfaceReady) return;
        for (int type = 0; type < VCOUNT; type++) {
            FlexbodyMeshLoader.Pack pack;
            synchronized (flexbodyLock) {
                pack = pendingFlexbodyPacks[type];
                pendingFlexbodyPacks[type] = null;
            }
            if (pack != null) installFlexbodyPackOnGl(type, pack);
        }
    }

    private void installFlexbodyPackOnGl(int type, FlexbodyMeshLoader.Pack pack) {
        VehicleCatalog.Entry entry = VehicleCatalog.get(type);
        float[] rawPaint = pack.sectionVertices[FlexbodyMeshLoader.SEC_BODY_PAINT];
        byte[] rawPaintReg = pack.sectionRegions[FlexbodyMeshLoader.SEC_BODY_PAINT];
        float[] rawTrim = pack.sectionVertices[FlexbodyMeshLoader.SEC_TRIM];
        byte[] rawTrimReg = pack.sectionRegions[FlexbodyMeshLoader.SEC_TRIM];
        float[] rawGlass = pack.sectionVertices[FlexbodyMeshLoader.SEC_GLASS];
        byte[] rawGlassReg = pack.sectionRegions[FlexbodyMeshLoader.SEC_GLASS];
        float[] rawHead = pack.sectionVertices[FlexbodyMeshLoader.SEC_HEADLIGHTS];
        float[] rawTail = pack.sectionVertices[FlexbodyMeshLoader.SEC_BRAKELIGHTS];
        float[] rawWheel = pack.sectionVertices[FlexbodyMeshLoader.SEC_WHEEL];
        float[] rawInt = pack.sectionVertices[FlexbodyMeshLoader.SEC_INTERIOR];

        if (rawPaint == null || rawPaint.length == 0) return;

        // 1. Main deformable paint shell (excluding detachable front/rear bumpers)
        byte[][] shellRegHolder = new byte[1][];
        float[] shellVerts = FlexbodyMeshLoader.filterShellWithoutBumpers(rawPaint, rawPaintReg, shellRegHolder);
        Mesh newBody = uploadFloatArray(shellVerts, true);
        newBody.panelRegions = shellRegHolder[0];
        newBody.smoothFlexbody = true;

        // 2. Cockpit-visible deformable front hood & fenders (strictly ahead of windshield sill)
        byte[][] cockpitRegHolder = new byte[1][];
        float cockpitMaxZ = CockpitSightline.windshieldSillZ(type) + 0.04f;
        float cockpitMaxY = entry.windshieldTopY - 0.14f;
        float[] cockpitPaintVerts = FlexbodyMeshLoader.filterCockpitFront(
                rawPaint, rawPaintReg, cockpitMaxZ, cockpitMaxY, cockpitRegHolder);
        Mesh newCockpitBody = uploadFloatArray(cockpitPaintVerts, true);
        newCockpitBody.panelRegions = cockpitRegHolder[0];
        newCockpitBody.smoothFlexbody = true;

        // Replace dynamic player bodies & static traffic shell
        disposeIfNonNull(playerBodies[type]);
        disposeIfNonNull(playerCockpitBodies[type]);
        disposeIfNonNull(trafficBodies[type]);
        playerBodies[type] = newBody;
        playerCockpitBodies[type] = newCockpitBody;
        trafficBodies[type] = uploadFloatArray(rawPaint, false);

        // 3. Detached painted panels (hood, trunk/hatch, left door, right door)
        for (int region = 0; region < 4; region++) {
            float cx = panelCenterX(type, region);
            float cy = panelCenterY(type, region);
            float cz = panelCenterZ(type, region);
            float[] pVerts = FlexbodyMeshLoader.filterByRegion(rawPaint, rawPaintReg, region, true, cx, cy, cz);
            disposeIfNonNull(detachedPanels[type][region]);
            detachedPanels[type][region] = uploadFloatArray(pVerts, false);
        }

        // 4. Exterior trim (split into fixed + per-panel + cockpit-safe front trim)
        byte[][] trimShellReg = new byte[1][];
        float[] trimShell = FlexbodyMeshLoader.filterShellWithoutBumpers(rawTrim, rawTrimReg, trimShellReg);
        if (playerCockpitTrim[type] != null && playerCockpitTrim[type] != playerTrim[type]) {
            playerCockpitTrim[type].dispose(gl);
        }
        disposeIfNonNull(playerTrim[type]);
        disposeIfNonNull(playerTrimFixed[type]);
        playerTrim[type] = uploadFloatArray(trimShell, false);
        playerTrimFixed[type] = uploadFloatArray(
                FlexbodyMeshLoader.filterByRegion(trimShell, trimShellReg[0], FlexbodyMeshLoader.REG_FIXED, false, 0, 0, 0), false);
        byte[][] cockpitTrimReg = new byte[1][];
        float[] cockpitTrimVerts = FlexbodyMeshLoader.filterCockpitFront(
                rawTrim, rawTrimReg, cockpitMaxZ, cockpitMaxY, cockpitTrimReg);
        playerCockpitTrim[type] = uploadFloatArray(cockpitTrimVerts, false);
        for (int region = 0; region < 4; region++) {
            float cx = panelCenterX(type, region);
            float cy = panelCenterY(type, region);
            float cz = panelCenterZ(type, region);
            disposeIfNonNull(playerPanelTrim[type][region]);
            disposeIfNonNull(detachedPanelTrim[type][region]);
            playerPanelTrim[type][region] = uploadFloatArray(
                    FlexbodyMeshLoader.filterByRegion(trimShell, trimShellReg[0], region, false, 0, 0, 0), false);
            detachedPanelTrim[type][region] = uploadFloatArray(
                    FlexbodyMeshLoader.filterByRegion(trimShell, trimShellReg[0], region, true, cx, cy, cz), false);
        }

        // 5. Detachable front & rear bumpers (painted fascia + unpainted trim)
        float[] fbPaint = FlexbodyMeshLoader.filterByRegion(rawPaint, rawPaintReg, FlexbodyMeshLoader.REG_FRONT_BUMPER, false, 0, 0, 0);
        float[] fbTrim = FlexbodyMeshLoader.filterByRegion(rawTrim, rawTrimReg, FlexbodyMeshLoader.REG_FRONT_BUMPER, false, 0, 0, 0);
        float[] rbPaint = FlexbodyMeshLoader.filterByRegion(rawPaint, rawPaintReg, FlexbodyMeshLoader.REG_REAR_BUMPER, false, 0, 0, 0);
        float[] rbTrim = FlexbodyMeshLoader.filterByRegion(rawTrim, rawTrimReg, FlexbodyMeshLoader.REG_REAR_BUMPER, false, 0, 0, 0);
        disposeIfNonNull(playerFrontBumper[type]);
        disposeIfNonNull(playerRearBumper[type]);
        disposeIfNonNull(playerFrontBumperPaint[type]);
        disposeIfNonNull(playerRearBumperPaint[type]);
        playerFrontBumper[type] = uploadFloatArray(fbTrim, false);
        playerRearBumper[type] = uploadFloatArray(rbTrim, false);
        playerFrontBumperPaint[type] = uploadFloatArray(fbPaint, false);
        playerRearBumperPaint[type] = uploadFloatArray(rbPaint, false);

        // 6. Exterior glass (fixed windshield/rear + door glass) + crystal-clear cockpit glass from the REAL 3D glass mesh
        if (rawGlass != null && rawGlass.length > 0) {
            float[] cleanedGlass = cleanLampCoverGlass(type, rawGlass);
            disposeIfNonNull(playerWindows[type]);
            disposeIfNonNull(playerWindowFixed[type]);
            disposeIfNonNull(playerFlexCockpitGlass[type]);
            playerWindows[type] = uploadFloatArray(cleanedGlass, false);
            playerWindowFixed[type] = uploadFloatArray(
                    FlexbodyMeshLoader.filterByRegion(cleanedGlass, rawGlassReg, FlexbodyMeshLoader.REG_FIXED, false, 0, 0, 0), false);
            float[] clearCockpitGlass = new float[cleanedGlass.length];
            System.arraycopy(cleanedGlass, 0, clearCockpitGlass, 0, cleanedGlass.length);
            for (int k = 0; k + 10 < clearCockpitGlass.length; k += STRIDE) {
                clearCockpitGlass[k + 6] = 0.68f;
                clearCockpitGlass[k + 7] = 0.84f;
                clearCockpitGlass[k + 8] = 0.92f;
                clearCockpitGlass[k + 9] = 0.13f; // crisp transparent cockpit tint with specular sheen
                clearCockpitGlass[k + 10] = 0.90f;
            }
            playerFlexCockpitGlass[type] = uploadFloatArray(clearCockpitGlass, false);
            for (int region = 0; region < 4; region++) {
                float cx = panelCenterX(type, region);
                float cy = panelCenterY(type, region);
                float cz = panelCenterZ(type, region);
                disposeIfNonNull(playerDoorGlass[type][region]);
                disposeIfNonNull(detachedPanelGlass[type][region]);
                playerDoorGlass[type][region] = uploadFloatArray(
                        FlexbodyMeshLoader.filterByRegion(cleanedGlass, rawGlassReg, region, false, 0, 0, 0), false);
                detachedPanelGlass[type][region] = uploadFloatArray(
                        FlexbodyMeshLoader.filterByRegion(cleanedGlass, rawGlassReg, region, true, cx, cy, cz), false);
            }
        }

        // 7. Wheel mesh & exact wheel arch anchors
        if (rawWheel != null && rawWheel.length > 0) {
            disposeIfNonNull(playerWheels[type]);
            playerWheels[type] = uploadFloatArray(rawWheel, false);
        }
        flexbodyWheelTrackX[type] = pack.wheelTrackX > 0.4f ? pack.wheelTrackX : entry.wheelTrackX;
        flexbodyFrontWheelZ[type] = pack.frontWheelZ < -0.5f ? pack.frontWheelZ : entry.frontWheelZ;
        flexbodyRearWheelZ[type] = pack.rearWheelZ > 0.5f ? pack.rearWheelZ : entry.rearWheelZ;

        // 8. Exterior-visible interior & real 3D steering wheel from flexbody pack
        if (rawInt != null && rawInt.length > 0) {
            disposeIfNonNull(playerInterior[type]);
            playerInterior[type] = uploadFloatArray(rawInt, false);
        }
        float[] rawSteer = pack.sectionVertices[FlexbodyMeshLoader.SEC_STEERING_WHEEL];
        if (rawSteer != null && rawSteer.length > 0) {
            disposeIfNonNull(playerSteeringWheels[type]);
            playerSteeringWheels[type] = uploadFloatArray(rawSteer, false);
        }

        // 9. Headlights & taillights: split front/rear cleanly, upgrade to HDR automotive LEDs/halogen,
        //    add genuine BMW M4 LED DRLs & 3D L-shaped OLED taillights, and build additive glow halos.
        boolean modernLed = (type == 2 || type == 5);
        float[] frontHead = (rawHead != null && rawHead.length > 0) ? filterByZ(rawHead, false, 0.25f) : new float[0];
        float[] misclassifiedRear = (rawHead != null && rawHead.length > 0) ? filterByZ(rawHead, true, 0.25f) : new float[0];
        float[] combinedTail = concatVerts(rawTail, misclassifiedRear);

        for (int side = 0; side < 2; side++) {
            float sign = side == 0 ? -1f : 1f;
            disposeIfNonNull(playerLitHeadlights[type][side]);
            disposeIfNonNull(playerUnlitHeadlights[type][side]);
            disposeIfNonNull(playerHeadlightDrl[type][side]);
            disposeIfNonNull(playerHeadlightGlow[type][side]);

            if (frontHead.length > 0) {
                float[] sideRaw = filterSideX(frontHead, side == 0 ? -1 : 1);
                float[] litVerts = modernLed
                        ? restyleLampVerts(sideRaw, 0.94f, 0.98f, 1.00f, 1f, 3.25f)
                        : restyleLampVerts(sideRaw, 1.00f, 0.94f, 0.78f, 1f, 3.12f);
                float[] unlitVerts = modernLed
                        ? restyleLampVerts(sideRaw, 0.26f, 0.30f, 0.36f, 1f, 0.88f)
                        : restyleLampVerts(sideRaw, 0.56f, 0.58f, 0.60f, 1f, 0.82f);
                if (type == 2) {
                    // BMW M4 Laserlight: keep clean dark projector housing + sculpted twin-hex LEDs & blue laser accent
                    float[] m4Lit = buildM4FrontLedSignature(sign, false).toArray();
                    litVerts = concatVerts(restyleLampVerts(sideRaw, 0.82f, 0.90f, 1.00f, 1f, 2.75f), m4Lit);
                    playerHeadlightDrl[type][side] = buildM4FrontLedSignature(sign, true).upload(gl, false);
                } else {
                    playerHeadlightDrl[type][side] = null;
                }
                playerLitHeadlights[type][side] = uploadFloatArray(litVerts, false);
                playerUnlitHeadlights[type][side] = uploadFloatArray(unlitVerts, false);
            } else if (type == 4) {
                // Koral 45 (Yugo): pack has 0 lamp tris, so fit crisp rectangular halogen lamps flush on fascia
                playerLitHeadlights[type][side] = buildFittedCar4Headlight(sign, true).upload(gl, false);
                playerUnlitHeadlights[type][side] = buildFittedCar4Headlight(sign, false).upload(gl, false);
                playerHeadlightDrl[type][side] = null;
            } else {
                playerLitHeadlights[type][side] = buildLitHeadlight(entry.bodyStyle, sign).upload(gl, false);
                playerUnlitHeadlights[type][side] = null;
                playerHeadlightDrl[type][side] = null;
            }
            playerHeadlightGlow[type][side] = buildVehicleHeadlightGlow(type, sign).upload(gl, false);
        }

        disposeIfNonNull(playerBrakeLights[type]);
        disposeIfNonNull(playerRunningTailLights[type]);
        disposeIfNonNull(playerUnlitTailLights[type]);
        disposeIfNonNull(playerTailLightGlow[type]);
        disposeIfNonNull(playerBrakeLightGlow[type]);

        if (combinedTail.length > 0) {
            float[] runVerts = modernLed
                    ? restyleLampVerts(combinedTail, 0.96f, 0.05f, 0.04f, 1f, 3.05f)
                    : restyleLampVerts(combinedTail, 0.96f, 0.10f, 0.06f, 1f, 3.05f);
            float[] brakeVerts = modernLed
                    ? restyleLampVerts(combinedTail, 1.00f, 0.13f, 0.05f, 1f, 3.65f)
                    : restyleLampVerts(combinedTail, 1.00f, 0.18f, 0.07f, 1f, 3.55f);
            float[] unlitVerts = restyleLampVerts(combinedTail, 0.34f, 0.04f, 0.04f, 1f, 0.86f);
            if (type == 2) {
                // BMW M4: genuine 3D L-shaped OLED taillight blades + intense brake LED array & 3rd brake light
                runVerts = concatVerts(
                        restyleLampVerts(combinedTail, 0.72f, 0.03f, 0.03f, 1f, 2.75f),
                        buildM4RearLedSignature(false).toArray());
                brakeVerts = concatVerts(
                        restyleLampVerts(combinedTail, 1.00f, 0.10f, 0.04f, 1f, 3.45f),
                        buildM4RearLedSignature(true).toArray());
            } else if (type == 5) {
                // Apex GT: sleek full-width supercar rear LED lightblade
                runVerts = concatVerts(runVerts, buildApexGtRearLedBar(false).toArray());
                brakeVerts = concatVerts(brakeVerts, buildApexGtRearLedBar(true).toArray());
            }
            playerRunningTailLights[type] = uploadFloatArray(runVerts, false);
            playerBrakeLights[type] = uploadFloatArray(brakeVerts, false);
            playerUnlitTailLights[type] = uploadFloatArray(unlitVerts, false);
        } else if (type == 4) {
            playerRunningTailLights[type] = buildFittedCar4TailLight(false, true).upload(gl, false);
            playerBrakeLights[type] = buildFittedCar4TailLight(true, true).upload(gl, false);
            playerUnlitTailLights[type] = buildFittedCar4TailLight(false, false).upload(gl, false);
        } else {
            playerRunningTailLights[type] = buildRunningTailLights(entry.bodyStyle).upload(gl, false);
            playerBrakeLights[type] = buildBrakeLights(entry.bodyStyle).upload(gl, false);
            playerUnlitTailLights[type] = null;
        }
        playerTailLightGlow[type] = buildVehicleTailLightGlow(type, false).upload(gl, false);
        playerBrakeLightGlow[type] = buildVehicleTailLightGlow(type, true).upload(gl, false);

        hasFlexbody[type] = true;
        // Invalidate cached remote deformed peers of this type so they upgrade immediately
        for (int s = 0; s < remoteDeformedBodies.length; s++) {
            if (remoteDeformedType[s] == type) {
                if (remoteDeformedBodies[s] != null) remoteDeformedBodies[s].dispose(gl);
                remoteDeformedBodies[s] = null;
                remoteDeformedType[s] = -1;
            }
        }
        if (vehicleType == type) {
            body = playerBodies[type];
            cockpitBody = playerCockpitBodies[type];
            renderedImpacts = -1;
            renderedPanelMask = -1;
            nodeStateValid = false;
        }
    }

    private void disposeIfNonNull(Mesh mesh) {
        if (mesh != null) mesh.dispose(gl);
    }

    private Mesh uploadFloatArray(float[] verts, boolean dynamic) {
        Mesh mesh = new Mesh(verts == null ? new float[0] : verts, dynamic);
        if (mesh.count == 0) return mesh;
        mesh.vao = gl.glGenVertexArray();
        gl.glBindVertexArray(mesh.vao);
        mesh.vbo = gl.glGenBuffer();
        gl.glBindBuffer(GlApi.GL_ARRAY_BUFFER, mesh.vbo);
        gl.glBufferDataFloats(GlApi.GL_ARRAY_BUFFER, verts, verts.length,
                dynamic ? GlApi.GL_DYNAMIC_DRAW : GlApi.GL_STATIC_DRAW);
        gl.glEnableVertexAttribArray(0); gl.glVertexAttribPointer(0, 3, GlApi.GL_FLOAT, false, BYTES, 0);
        gl.glEnableVertexAttribArray(1); gl.glVertexAttribPointer(1, 3, GlApi.GL_FLOAT, false, BYTES, 3 * 4);
        gl.glEnableVertexAttribArray(2); gl.glVertexAttribPointer(2, 4, GlApi.GL_FLOAT, false, BYTES, 6 * 4);
        gl.glEnableVertexAttribArray(3); gl.glVertexAttribPointer(3, 1, GlApi.GL_FLOAT, false, BYTES, 10 * 4);
        gl.glBindVertexArray(0);
        return mesh;
    }

    private static float[] filterSideX(float[] verts, int sideSign) {
        int triCount = verts.length / (3 * STRIDE);
        int keep = 0;
        for (int t = 0; t < triCount; t++) {
            int i = t * 3 * STRIDE;
            float cx = (verts[i] + verts[i + STRIDE] + verts[i + STRIDE * 2]) / 3f;
            if ((sideSign < 0 && cx <= 0f) || (sideSign > 0 && cx > 0f)) keep++;
        }
        float[] out = new float[keep * 3 * STRIDE];
        int o = 0;
        for (int t = 0; t < triCount; t++) {
            int i = t * 3 * STRIDE;
            float cx = (verts[i] + verts[i + STRIDE] + verts[i + STRIDE * 2]) / 3f;
            if ((sideSign < 0 && cx <= 0f) || (sideSign > 0 && cx > 0f)) {
                System.arraycopy(verts, i, out, o, 3 * STRIDE);
                o += 3 * STRIDE;
            }
        }
        return out;
    }

    /** Separates front (Z < zSplit) and rear (Z >= zSplit) triangles so misclassified rear LEDs move to taillights. */
    private static float[] filterByZ(float[] verts, boolean keepRear, float zSplit) {
        if (verts == null || verts.length == 0) return new float[0];
        int triCount = verts.length / (3 * STRIDE);
        int keep = 0;
        for (int t = 0; t < triCount; t++) {
            int i = t * 3 * STRIDE;
            float cz = (verts[i + 2] + verts[i + STRIDE + 2] + verts[i + STRIDE * 2 + 2]) / 3f;
            if (keepRear ? (cz >= zSplit) : (cz < zSplit)) keep++;
        }
        float[] out = new float[keep * 3 * STRIDE];
        int o = 0;
        for (int t = 0; t < triCount; t++) {
            int i = t * 3 * STRIDE;
            float cz = (verts[i + 2] + verts[i + STRIDE + 2] + verts[i + STRIDE * 2 + 2]) / 3f;
            if (keepRear ? (cz >= zSplit) : (cz < zSplit)) {
                System.arraycopy(verts, i, out, o, 3 * STRIDE);
                o += 3 * STRIDE;
            }
        }
        return out;
    }

    private static float[] concatVerts(float[] a, float[] b) {
        int la = a == null ? 0 : a.length;
        int lb = b == null ? 0 : b.length;
        float[] out = new float[la + lb];
        if (la > 0) System.arraycopy(a, 0, out, 0, la);
        if (lb > 0) System.arraycopy(b, 0, out, la, lb);
        return out;
    }

    private static float[] restyleLampVerts(float[] src, float r, float g, float b, float a, float gloss) {
        if (src == null || src.length == 0) return new float[0];
        float[] out = new float[src.length];
        System.arraycopy(src, 0, out, 0, src.length);
        for (int k = 0; k + 10 < out.length; k += STRIDE) {
            out[k + 6] = r;
            out[k + 7] = g;
            out[k + 8] = b;
            out[k + 9] = a;
            out[k + 10] = gloss;
        }
        return out;
    }

    /**
     * Converts dark window-tinted outer headlamp/taillamp covers into crystal-clear or ruby
     * polycarbonate lenses so LEDs underneath shine crisply instead of looking like dark broken glass.
     */
    private static float[] cleanLampCoverGlass(int type, float[] rawGlass) {
        float[] out = new float[rawGlass.length];
        System.arraycopy(rawGlass, 0, out, 0, rawGlass.length);
        int triCount = out.length / (3 * STRIDE);
        for (int t = 0; t < triCount; t++) {
            int i = t * 3 * STRIDE;
            float cy = (out[i + 1] + out[i + STRIDE + 1] + out[i + STRIDE * 2 + 1]) / 3f;
            float cz = (out[i + 2] + out[i + STRIDE + 2] + out[i + STRIDE * 2 + 2]) / 3f;
            if ((type == 2 || type == 0 || type == 4) && cz < -1.55f && cy < 0.85f) {
                for (int v = 0; v < 3; v++) {
                    int k = i + v * STRIDE;
                    out[k + 6] = 0.88f;
                    out[k + 7] = 0.94f;
                    out[k + 8] = 1.00f;
                    out[k + 9] = 0.12f;
                    out[k + 10] = 0.95f;
                }
            } else if (type == 2 && cz > 1.70f && cy < 0.96f) {
                for (int v = 0; v < 3; v++) {
                    int k = i + v * STRIDE;
                    out[k + 6] = 0.48f;
                    out[k + 7] = 0.04f;
                    out[k + 8] = 0.05f;
                    out[k + 9] = 0.16f;
                    out[k + 10] = 0.95f;
                }
            }
        }
        return out;
    }

    private static float m4FrontZ(float absX) {
        float t = clamp((absX - 0.46f) / 0.36f, 0f, 1f);
        return -2.232f + t * 0.215f + t * t * 0.015f;
    }

    private static float m4RearZ(float absX) {
        float t = clamp((absX - 0.30f) / 0.50f, 0f, 1f);
        return 2.256f - t * 0.042f - t * t * 0.118f;
    }

    /** Genuine BMW M4 Laserlight: twin angular hexagonal LED DRLs, dual projectors & blue laser accents. */
    private static Builder buildM4FrontLedSignature(float side, boolean drlOnly) {
        Builder b = new Builder();
        int drlWhite = 0xFFEFF8FF;
        int projCore = 0xFFFFFFFF;
        int laserBlue = 0xFF28A4FF;
        float drlGloss = drlOnly ? 3.20f : 3.45f;

        // Inner angular M4 hexagonal "U" DRL tube
        float[] i0 = p(side * 0.485f, 0.676f, m4FrontZ(0.485f));
        float[] i1 = p(side * 0.500f, 0.628f, m4FrontZ(0.500f));
        float[] i2 = p(side * 0.595f, 0.625f, m4FrontZ(0.595f));
        float[] i3 = p(side * 0.618f, 0.676f, m4FrontZ(0.618f));
        b.ledTube(i0, i1, 0.0085f, 0.009f, drlWhite, drlGloss);
        b.ledTube(i1, i2, 0.0095f, 0.010f, drlWhite, drlGloss);
        b.ledTube(i2, i3, 0.0085f, 0.009f, drlWhite, drlGloss);

        // Outer swept angular M4 hexagonal "U" DRL tube
        float[] o0 = p(side * 0.648f, 0.680f, m4FrontZ(0.648f));
        float[] o1 = p(side * 0.665f, 0.630f, m4FrontZ(0.665f));
        float[] o2 = p(side * 0.770f, 0.635f, m4FrontZ(0.770f));
        float[] o3 = p(side * 0.808f, 0.692f, m4FrontZ(0.808f));
        b.ledTube(o0, o1, 0.0085f, 0.009f, drlWhite, drlGloss);
        b.ledTube(o1, o2, 0.0095f, 0.010f, drlWhite, drlGloss);
        b.ledTube(o2, o3, 0.0085f, 0.009f, drlWhite, drlGloss);

        // Signature BMW Laserlight cyan-blue eyebrow accents
        b.ledTube(p(side * 0.510f, 0.695f, m4FrontZ(0.510f) + 0.008f),
                p(side * 0.600f, 0.696f, m4FrontZ(0.600f) + 0.008f),
                0.0055f, 0.006f, laserBlue, 3.25f);
        b.ledTube(p(side * 0.675f, 0.700f, m4FrontZ(0.675f) + 0.008f),
                p(side * 0.775f, 0.705f, m4FrontZ(0.775f) + 0.008f),
                0.0055f, 0.006f, laserBlue, 3.25f);

        if (!drlOnly) {
            // Dual high-output LED/Laser projector cores inside the DRL rings
            b.box(side * 0.552f, 0.660f, m4FrontZ(0.552f) + 0.010f, 0.068f, 0.044f, 0.022f, projCore, 3.75f);
            b.box(side * 0.722f, 0.666f, m4FrontZ(0.722f) + 0.010f, 0.072f, 0.046f, 0.022f, projCore, 3.75f);
        }
        return b;
    }

    /** Genuine BMW M4 3D L-shaped OLED taillight blades wrapping into the rear fenders + 3rd brake light. */
    private static Builder buildM4RearLedSignature(boolean brake) {
        Builder b = new Builder();
        int bladeOuter = brake ? 0xFFFF1A0E : 0xFFFF0E0C;
        int bladeCore = brake ? 0xFFFF6E3A : 0xFFFF3622;
        float mainGloss = brake ? 3.85f : 3.30f;
        float coreGloss = brake ? 4.00f : 3.45f;

        for (float side : new float[]{-1f, 1f}) {
            // Primary lower sweeping BMW M4 L-blade (trunk -> corner -> quarter-panel wraparound)
            float[] l0 = p(side * 0.305f, 0.878f, m4RearZ(0.305f));
            float[] l1 = p(side * 0.445f, 0.874f, m4RearZ(0.445f));
            float[] l2 = p(side * 0.590f, 0.866f, m4RearZ(0.590f));
            float[] l3 = p(side * 0.715f, 0.854f, m4RearZ(0.715f));
            float[] l4 = p(side * 0.778f, 0.868f, 2.095f);
            float[] l5 = p(side * 0.798f, 0.910f, 1.985f);
            b.ledTube(l0, l1, 0.012f, 0.010f, bladeOuter, mainGloss);
            b.ledTube(l1, l2, 0.013f, 0.010f, bladeOuter, mainGloss);
            b.ledTube(l2, l3, 0.014f, 0.011f, bladeOuter, mainGloss);
            b.ledTube(l3, l4, 0.014f, 0.011f, bladeOuter, mainGloss);
            b.ledTube(l4, l5, 0.012f, 0.010f, bladeOuter, mainGloss);

            // Crisp glowing inner OLED filament core right along the primary L-blade
            float[] c0 = p(side * 0.312f, 0.878f, m4RearZ(0.312f) + 0.005f);
            float[] c1 = p(side * 0.450f, 0.874f, m4RearZ(0.450f) + 0.005f);
            float[] c2 = p(side * 0.595f, 0.866f, m4RearZ(0.595f) + 0.005f);
            float[] c3 = p(side * 0.718f, 0.855f, m4RearZ(0.718f) + 0.005f);
            b.ledTube(c0, c1, 0.0055f, 0.005f, bladeCore, coreGloss);
            b.ledTube(c1, c2, 0.0060f, 0.005f, bladeCore, coreGloss);
            b.ledTube(c2, c3, 0.0065f, 0.005f, bladeCore, coreGloss);

            // Upper parallel M4 OLED accent blade
            float[] u0 = p(side * 0.335f, 0.901f, m4RearZ(0.335f) - 0.002f);
            float[] u1 = p(side * 0.550f, 0.896f, m4RearZ(0.550f) - 0.002f);
            float[] u2 = p(side * 0.725f, 0.894f, m4RearZ(0.725f) - 0.002f);
            float[] u3 = p(side * 0.785f, 0.916f, 2.040f);
            b.ledTube(u0, u1, 0.0065f, 0.007f, bladeOuter, mainGloss);
            b.ledTube(u1, u2, 0.0070f, 0.007f, bladeOuter, mainGloss);
            b.ledTube(u2, u3, 0.0065f, 0.007f, bladeOuter, mainGloss);

            if (brake) {
                // Intense brake-light LED cells filling the center channel between the L-blades
                float[] m0 = p(side * 0.390f, 0.888f, m4RearZ(0.390f) + 0.003f);
                float[] m1 = p(side * 0.560f, 0.883f, m4RearZ(0.560f) + 0.003f);
                float[] m2 = p(side * 0.700f, 0.876f, m4RearZ(0.700f) + 0.003f);
                b.ledTube(m0, m1, 0.011f, 0.008f, bladeCore, 3.95f);
                b.ledTube(m1, m2, 0.012f, 0.008f, bladeCore, 3.95f);
            }
        }
        if (brake) {
            // High-mount LED 3rd brake light strip at top of rear glass
            b.box(0f, 1.242f, 1.320f, 0.34f, 0.014f, 0.014f, 0xFFFF2416, 3.80f);
        }
        return b;
    }

    /** Fitted halogen headlights for Koral 45 (car_4), whose .ivmesh has 0 lamp tris. */
    private static Builder buildFittedCar4Headlight(float side, boolean lit) {
        Builder b = new Builder();
        int col = lit ? 0xFFFFF0C8 : 0xFF8C9096;
        float gl = lit ? 3.20f : 0.84f;
        b.box(side * 0.58f, 0.80f, -1.946f, 0.24f, 0.13f, 0.022f, col, gl);
        if (lit) {
            b.box(side * 0.58f, 0.80f, -1.954f, 0.14f, 0.08f, 0.010f, 0xFFFFFAE8, 3.60f);
        }
        return b;
    }

    /** Fitted rear taillights for Koral 45 (car_4), whose .ivmesh has 0 lamp tris. */
    private static Builder buildFittedCar4TailLight(boolean brake, boolean lit) {
        Builder b = new Builder();
        int col = !lit ? 0xFF5A1010 : (brake ? 0xFFFF2414 : 0xFFE61610);
        float gl = !lit ? 0.80f : (brake ? 3.65f : 3.10f);
        for (float side : new float[]{-1f, 1f}) {
            b.box(side * 0.59f, 0.79f, 1.918f, 0.28f, 0.105f, 0.022f, col, gl);
            if (lit && brake) {
                b.box(side * 0.59f, 0.79f, 1.926f, 0.18f, 0.055f, 0.010f, 0xFFFF6A38, 3.85f);
            }
        }
        return b;
    }

    /** Sleek supercar rear LED lightblade for Apex GT (car_5). */
    private static Builder buildApexGtRearLedBar(boolean brake) {
        Builder b = new Builder();
        int col = brake ? 0xFFFF2414 : 0xFFFF100E;
        int core = brake ? 0xFFFF7040 : 0xFFFF3824;
        float g1 = brake ? 3.85f : 3.25f;
        for (float side : new float[]{-1f, 1f}) {
            b.ledTube(p(side * 0.12f, 0.635f, 2.316f), p(side * 0.72f, 0.632f, 2.290f),
                    brake ? 0.014f : 0.010f, 0.010f, col, g1);
            b.ledTube(p(side * 0.14f, 0.635f, 2.321f), p(side * 0.70f, 0.632f, 2.295f),
                    0.005f, 0.005f, core, g1 + 0.15f);
        }
        return b;
    }

    /** Additive radial LED/halogen glow halo + subtle volumetric forward beam cone for each vehicle. */
    private static Builder buildVehicleHeadlightGlow(int type, float side) {
        Builder b = new Builder();
        boolean modernLed = (type == 2 || type == 5);
        int centerCol = modernLed ? 0xFFEAF4FF : 0xFFFFF2D4;
        int midCol = modernLed ? 0xFF7CB8FF : 0xFFFFD898;
        int beamCol = modernLed ? 0xFFC8E2FF : 0xFFFFE6B8;

        float x, y, z, rx, ry;
        switch (type) {
            case 0: x = 0.60f; y = 0.69f; z = -2.275f; rx = 0.34f; ry = 0.24f; break;
            case 1: x = 0.67f; y = 0.61f; z = -2.095f; rx = 0.28f; ry = 0.26f; break;
            case 2: x = 0.64f; y = 0.665f; z = -2.185f; rx = 0.38f; ry = 0.25f; break;
            case 3: x = 0.56f; y = 0.675f; z = -2.245f; rx = 0.32f; ry = 0.24f; break;
            case 4: x = 0.58f; y = 0.80f; z = -1.972f; rx = 0.30f; ry = 0.22f; break;
            case 5: x = 0.69f; y = 0.695f; z = -2.165f; rx = 0.36f; ry = 0.22f; break;
            default: x = 0.60f; y = 0.72f; z = -2.30f; rx = 0.32f; ry = 0.24f; break;
        }
        if (type == 2) {
            // Dual-projector crisp BMW M4 Laserlight blooms (angled gently to follow the swept fascia)
            b.glowDisc(side * 0.555f, 0.662f, -2.220f,
                    1f, 0f, -side * 0.20f, 0f, 1f, 0f,
                    0.30f, 0.22f, centerCol, 0.52f, midCol, 0.22f, 12, 3.0f);
            b.glowDisc(side * 0.725f, 0.668f, -2.125f,
                    1f, 0f, -side * 0.32f, 0f, 1f, 0f,
                    0.32f, 0.23f, centerCol, 0.55f, midCol, 0.24f, 12, 3.0f);
            // Subtle volumetric forward laserlight beam haze
            b.glowBeamCone(side * 0.64f, 0.660f, -2.17f,
                    side * 0.82f, 0.30f, -6.50f,
                    0.11f, 0.065f, 0.68f, 0.36f, beamCol, 0.085f, 8, 3.0f);
        } else {
            b.glowDisc(side * x, y, z,
                    1f, 0f, -side * 0.16f, 0f, 1f, 0f,
                    rx, ry, centerCol, 0.48f, midCol, 0.20f, 12, 3.0f);
            b.glowBeamCone(side * x, y, z,
                    side * (x + 0.18f), Math.max(0.24f, y - 0.36f), z - 4.20f,
                    0.10f, 0.065f, 0.62f, 0.34f, beamCol, 0.075f, 8, 3.0f);
        }
        return b;
    }

    /** Additive crimson LED/incandescent bloom hugging each vehicle's rear taillights. */
    private static Builder buildVehicleTailLightGlow(int type, boolean brake) {
        Builder b = new Builder();
        int centerCol = brake ? 0xFFFF5228 : 0xFFFF1A10;
        int midCol = brake ? 0xFFFF1408 : 0xFFD80806;
        float cAlpha = brake ? 0.58f : 0.34f;
        float mAlpha = brake ? 0.26f : 0.14f;
        float scale = brake ? 1.28f : 1.0f;

        for (float side : new float[]{-1f, 1f}) {
            if (type == 2) {
                // Multi-point BMW M4 L-blade crimson halo following the exact sweeping rear contour
                b.glowDisc(side * 0.42f, 0.878f, m4RearZ(0.42f) + 0.028f,
                        1f, 0f, side * 0.14f, 0f, 1f, 0f,
                        0.26f * scale, 0.15f * scale, centerCol, cAlpha, midCol, mAlpha, 12, 3.0f);
                b.glowDisc(side * 0.62f, 0.870f, m4RearZ(0.62f) + 0.028f,
                        1f, 0f, side * 0.26f, 0f, 1f, 0f,
                        0.28f * scale, 0.16f * scale, centerCol, cAlpha * 1.05f, midCol, mAlpha, 12, 3.0f);
                b.glowDisc(side * 0.77f, 0.878f, 2.125f,
                        0.72f, 0f, side * 0.69f, 0f, 1f, 0f,
                        0.22f * scale, 0.16f * scale, centerCol, cAlpha * 0.88f, midCol, mAlpha * 0.85f, 10, 3.0f);
            } else {
                float x, y, z, rx, ry;
                switch (type) {
                    case 0: x = 0.55f; y = 0.79f; z = 2.345f; rx = 0.30f; ry = 0.18f; break;
                    case 1: x = 0.80f; y = 0.62f; z = 2.065f; rx = 0.24f; ry = 0.22f; break;
                    case 3: x = 0.62f; y = 0.67f; z = 2.305f; rx = 0.28f; ry = 0.17f; break;
                    case 4: x = 0.59f; y = 0.79f; z = 1.945f; rx = 0.26f; ry = 0.16f; break;
                    case 5: x = 0.45f; y = 0.635f; z = 2.338f; rx = 0.42f; ry = 0.14f; break;
                    default: x = 0.60f; y = 0.80f; z = 2.48f; rx = 0.28f; ry = 0.18f; break;
                }
                b.glowDisc(side * x, y, z,
                        1f, 0f, side * 0.14f, 0f, 1f, 0f,
                        rx * scale, ry * scale, centerCol, cAlpha, midCol, mAlpha, 12, 3.0f);
            }
        }
        if (type == 2 && brake) {
            b.glowDisc(0f, 1.242f, 1.345f, 1f, 0f, 0f, 0f, 1f, 0f,
                    0.28f, 0.08f, 0xFFFF361C, 0.42f, 0xFFE00C08, 0.16f, 10, 3.0f);
        }
        return b;
    }

    /** Renders additive headlight & taillight blooms/volumetric cones in the translucent pass. */
    private void drawVehicleAdditiveLampGlows(int type, float[] m, float headPower, float tailPower,
                                              boolean braking, boolean leftBroken, boolean rightBroken,
                                              float opacityScale) {
        if (headPower <= .01f && tailPower <= .01f && !braking) return;
        gl.glDepthMask(false);
        gl.glBlendFunc(GlApi.GL_SRC_ALPHA, GlApi.GL_ONE);
        if (headPower > .01f) {
            float hp = clamp(headPower, 0f, 1f) * opacityScale;
            gl.glUniform1f(uAlpha, hp);
            if (!leftBroken && playerHeadlightGlow[type][0] != null)
                draw(playerHeadlightGlow[type][0], m, 1f, 1f, 1f);
            if (!rightBroken && playerHeadlightGlow[type][1] != null)
                draw(playerHeadlightGlow[type][1], m, 1f, 1f, 1f);
        }
        if (braking && playerBrakeLightGlow[type] != null) {
            gl.glUniform1f(uAlpha, (0.78f + 0.22f * clamp(tailPower, 0f, 1f)) * opacityScale);
            draw(playerBrakeLightGlow[type], m, 1f, 1f, 1f);
        } else if (tailPower > .01f && playerTailLightGlow[type] != null) {
            gl.glUniform1f(uAlpha, clamp(tailPower, 0f, 1f) * opacityScale);
            draw(playerTailLightGlow[type], m, 1f, 1f, 1f);
        }
        gl.glUniform1f(uAlpha, opacityScale);
        gl.glBlendFunc(GlApi.GL_SRC_ALPHA, GlApi.GL_ONE_MINUS_SRC_ALPHA);
    }

    public void onDrawFrame() {
        applyPendingFlexbodyPacks();
        long now = externalFrameTimeNanos != 0L ? externalFrameTimeNanos : System.nanoTime();
        float dt = previousFrameNanos == 0 ? 0.016f
                : Math.min(0.08f, Math.max(0f, (now - previousFrameNanos) * 1e-9f));
        previousFrameNanos = now;
        snapshot();
        float targetCarOpacity = (rewindingActive && !snapshotIsReplay) ? 0.5f : 1f;
        float opacityBlend = 1f - (float) Math.exp(-dt * 28f);
        carRewindOpacity += (targetCarOpacity - carRewindOpacity) * opacityBlend;
        if (Math.abs(targetCarOpacity - carRewindOpacity) < 0.004f) {
            carRewindOpacity = targetCarOpacity;
        }
        int requestedPoseReset = poseResetGeneration;
        boolean poseReset = requestedPoseReset != appliedPoseResetGeneration;
        if (poseReset) {
            poseModel.reset();
            cameraReady = false;
            appliedPoseResetGeneration = requestedPoseReset;
        }
        if (!snapshotIsReplay) {
            poseModel.captureInterval(carPrevX, carPrevY, carPrevZ,
                    carPrevYaw, carPrevPitch, carPrevRoll,
                    carX, carY, carZ, carYaw, carPitch, carRoll,
                    !poseReset && carPrevValid);
            poseModel.sample(snapshotInterpolation, renderPose);
            carX = renderPose.x;
            carY = renderPose.y;
            carZ = renderPose.z;
            carYaw = renderPose.yaw;
            carPitch = renderPose.pitch;
            carRoll = renderPose.roll;
            publishedCarX = carX;
            publishedCarZ = carZ;
            publishedCarYaw = carYaw;
            publishedCarPoseValid = true;
            for (TrafficSnapshot npc : traffic) {
                if (!npc.active) continue;
                CameraPoseModel.interpolateActorPose(
                        npc.prevX, npc.prevY, npc.prevZ, npc.prevYaw, npc.prevWheelSpin,
                        npc.x, npc.y, npc.z, npc.yaw, npc.wheelSpin,
                        !poseReset && npc.prevValid, snapshotInterpolation, actorInterpPose);
                npc.x = actorInterpPose[0];
                npc.y = actorInterpPose[1];
                npc.z = actorInterpPose[2];
                npc.yaw = actorInterpPose[3];
                npc.wheelSpin = actorInterpPose[4];
                if (!poseReset && npc.prevValid) {
                    float t = clamp(snapshotInterpolation, 0f, 1f);
                    npc.pitch = npc.prevPitch + CameraPoseModel.shortestAngle(npc.prevPitch, npc.pitch) * t;
                    npc.roll = npc.prevRoll + CameraPoseModel.shortestAngle(npc.prevRoll, npc.roll) * t;
                }
            }
            for (RemoteSnapshot remote : remotes) {
                if (!remote.active) continue;
                boolean valid = !poseReset && remote.prevValid
                        && !CameraPoseModel.isTeleport(
                        remote.prevX, remote.prevY, remote.prevZ, remote.prevYaw,
                        remote.x, remote.y, remote.z, remote.yaw);
                if (valid) {
                    float t = clamp(snapshotInterpolation, 0f, 1f);
                    remote.x = remote.prevX + (remote.x - remote.prevX) * t;
                    remote.y = remote.prevY + (remote.y - remote.prevY) * t;
                    remote.z = remote.prevZ + (remote.z - remote.prevZ) * t;
                    remote.yaw = remote.prevYaw
                            + CameraPoseModel.shortestAngle(remote.prevYaw, remote.yaw) * t;
                    remote.pitch = remote.prevPitch
                            + CameraPoseModel.shortestAngle(remote.prevPitch, remote.pitch) * t;
                    remote.roll = remote.prevRoll
                            + CameraPoseModel.shortestAngle(remote.prevRoll, remote.roll) * t;
                    remote.steer = remote.prevSteer + (remote.steer - remote.prevSteer) * t;
                    remote.wheelSpin = remote.prevWheelSpin
                            + (remote.wheelSpin - remote.prevWheelSpin) * t;
                }
            }
        }
        float focusX = carX;
        float focusZ = carZ;
        if (freeCamActive) {
            synchronized (freeCamLock) {
                focusX = freeRig.x;
                focusZ = freeRig.z;
            }
        }
        syncLoadedMap();
        streamTerrain(focusX, focusZ);
        buildCarModel();
        if (!snapshotIsReplay) updateEffects(dt);
        weatherVisualTime += dt;
        navAnimTime += dt;
        updateCamera(dt);
        boolean cockpitView = !freeCamActive && !afkCinematicActive && !setupCameraActive && cameraMode == 2;
        prepareEffectMeshes();
        prepareWeatherMesh();
        prepareWindshieldMesh(dt);
        prepareNavMesh();
        float storm = clamp(weatherCloud * .56f + weatherRain * .42f, 0f, 1f);
        float daylight = clamp((weatherLight - .10f) / .58f, 0f, 1f);
        float horizonR = mix(.018f, .69f - .29f * storm, daylight);
        float horizonG = mix(.031f, .81f - .31f * storm, daylight);
        float horizonB = mix(.067f, .91f - .32f * storm, daylight);
        float headlightLevel = ignitionOn ? clamp((.50f - weatherLight) / .17f, 0f, 1f) : 0f;
        headlightVisualLevel = headlightLevel;
        if (!freeCamActive && (cockpitView || virtualMirrorVisible)) {
            boolean needRear = rearViewMirrorEnabled && mirrorFbo != 0;
            boolean needLeftSide = cockpitView && sideMirrorsEnabled && sideMirrorFbos[0] != 0
                    && !detachedPartActive[Simulation.PART_LEFT_DOOR];
            boolean needRightSide = cockpitView && sideMirrorsEnabled && sideMirrorFbos[1] != 0
                    && !detachedPartActive[Simulation.PART_RIGHT_DOOR];
            if (needRear || needLeftSide || needRightSide) {
                System.arraycopy(viewProjection, 0, savedViewProjection, 0, 16);
                if (needRear) {
                    renderRearViewMirror(horizonR, horizonG, horizonB);
                }
                if (needLeftSide) {
                    renderSideMirror(0, horizonR, horizonG, horizonB);
                }
                if (needRightSide) {
                    renderSideMirror(1, horizonR, horizonG, horizonB);
                }
                gl.glBindFramebuffer(GlApi.GL_FRAMEBUFFER, 0);
                gl.glViewport(0, 0, width, height);
                System.arraycopy(savedViewProjection, 0, viewProjection, 0, 16);
            }
        }
        gl.glClearColor(horizonR, horizonG, horizonB, 1f);
        GraphicsSettings gfx = graphics;
        gl.glClear(GlApi.GL_COLOR_BUFFER_BIT | GlApi.GL_DEPTH_BUFFER_BIT);
        if (gfx.skyAndWeather > GraphicsSettings.LOW) drawSky(horizonR, horizonG, horizonB);
        gl.glUseProgram(program);
        gl.glUniform1f(uAlpha, 1f);
        gl.glUniform3f(uCamera, camera[0], camera[1], camera[2]);
        float baseFog = gfx.baseFogDistance();
        if (RoadNetwork.isCircuitMap()) baseFog *= 1.35f;
        float visibility = clamp(weatherVisibility / 4300f, 0f, 1f);
        gl.glUniform1f(uFog, baseFog * (.54f + .46f * visibility)
                * (1f - .23f * weatherRain));
        gl.glUniform3f(uFogColor, horizonR, horizonG, horizonB);
        gl.glUniform1f(uLight, weatherLight);
        gl.glUniform1f(uWetness, asphaltWetness);
        transformCarPoint(0f, .82f, -2.40f, headlightOrigin);
        gl.glUniform3f(uHeadlightOrigin, headlightOrigin[0],
                headlightOrigin[1], headlightOrigin[2]);
        float beamX = -carModel[8], beamY = -carModel[9] - .055f;
        float beamZ = -carModel[10];
        float beamLength = (float) Math.sqrt(beamX * beamX + beamY * beamY
                + beamZ * beamZ) + 1e-5f;
        gl.glUniform3f(uHeadlightDirection, beamX / beamLength,
                beamY / beamLength, beamZ / beamLength);
        int workingHeadlights = (frontLampBroken(0) ? 0 : 1)
                + (frontLampBroken(1) ? 0 : 1);
        gl.glUniform1f(uHeadlightPower,
                headlightLevel * workingHeadlights * .5f);
        VehicleCatalog.Entry curCarEntry = VehicleCatalog.get(vehicleType);
        transformCarPoint(0f, .78f, curCarEntry.bodyRearZ + .05f, taillightOrigin);
        gl.glUniform3f(uTaillightOrigin, taillightOrigin[0],
                taillightOrigin[1], taillightOrigin[2]);
        float tailSpill = (headlightLevel > .01f ? .16f * headlightLevel : 0f)
                + (brakeLight ? .34f : 0f);
        gl.glUniform1f(uTaillightPower, tailSpill);
        Mat4.setIdentityM(model, 0);
        for (int i = 0; i < terrainTiles.length; i++) {
            if (terrainTileVisible(terrainTileXs[i], terrainTileZs[i]))
                draw(terrainTiles[i], model, 1f, 1f, 1f);
        }
        if (!RoadNetwork.isCircuitMap()) {
            for (Mesh detailTile : highwayDetailTiles)
                draw(detailTile, model, 1f, 1f, 1f);
        }
        draw(details, model, 1f, 1f, 1f);
        float nightBuildingGlow = clamp((.52f - weatherLight) / .20f, 0f, 1f);
        if (nightBuildingGlow > .01f && worldNightGlow != null && worldNightGlow.count > 0) {
            gl.glDepthMask(false);
            gl.glBlendFunc(GlApi.GL_SRC_ALPHA, GlApi.GL_ONE);
            gl.glUniform1f(uAlpha, nightBuildingGlow);
            draw(worldNightGlow, model, 1f, 1f, 1f);
            gl.glUniform1f(uAlpha, 1f);
            gl.glBlendFunc(GlApi.GL_SRC_ALPHA, GlApi.GL_ONE_MINUS_SRC_ALPHA);
            gl.glDepthMask(true);
        }
        if (!RoadNetwork.isCircuitMap()) {
            drawCityChunks(model, focusX, focusZ, gfx.cityChunkDistance());
        }
        drawEffects(skidMesh);
        if (navMesh != null && navMesh.count > 0) {
            gl.glDepthMask(false);
            gl.glUniform1f(uLight, Math.max(weatherLight, 1.38f));
            drawEffects(navMesh);
            gl.glUniform1f(uLight, weatherLight);
            gl.glDepthMask(true);
        }
        if (!RoadNetwork.isCircuitMap()) for (int i = 0; i < Simulation.OBSTACLES.length; i++) {
            Simulation.Obstacle obstacle = Simulation.OBSTACLES[i];
            if (!obstacleActive[i]) continue;
            Mesh prop = obstacle.kind == Simulation.Obstacle.CRATE ? crate :
                    obstacle.kind == Simulation.Obstacle.BARREL ? barrel :
                    obstacle.kind == Simulation.Obstacle.CONE ? trafficCone :
                    obstacle.kind == Simulation.Obstacle.BREAKABLE_BARRIER
                            ? breakableBarrier :
                    obstacle.kind == Simulation.Obstacle.ROAD_SIGN ? roadSign :
                    obstacle.kind == Simulation.Obstacle.WOOD_FENCE ? woodFence :
                    obstacle.kind == Simulation.Obstacle.LIGHT_POLE ? lightPole :
                    obstacle.kind == Simulation.Obstacle.GUARDRAIL ? guardrail : null;
            if (prop == null) continue;
            boolean fixture = obstacle.kind >= Simulation.Obstacle.ROAD_SIGN;
            if (fixture) {
                float dx=obstacleX[i]-focusX,dz=obstacleZ[i]-focusZ;
                float range=gfx.fixtureVisibleRange();
                if(dx*dx+dz*dz>range*range) continue;
            }
            Mat4.setIdentityM(model, 0);
            Mat4.translateM(model, 0, obstacleX[i],
                    Simulation.terrainHeight(obstacleX[i], obstacleZ[i]), obstacleZ[i]);
            float damage=fixture?1f-clamp(obstacleIntegrity[i],0f,1f):0f;
            if (fixture) {
                if (obstacleX[i]<0f) Mat4.rotateM(model,0,180f,0f,1f,0f);
                float tilt=obstacle.kind==Simulation.Obstacle.LIGHT_POLE?31f:
                        obstacle.kind==Simulation.Obstacle.ROAD_SIGN?23f:11f;
                Mat4.rotateM(model,0,damage*tilt,0f,0f,1f);
            }
            float tint=1f-.30f*damage;
            draw(prop, model, tint, tint, tint);
        }
        drawTraffic();
        drawRemotePlayers();
        synchronized (publishedViewProjection) {
            System.arraycopy(viewProjection, 0, publishedViewProjection, 0, 16);
            viewProjectionPublished = true;
        }
        drawDetachedBumpers();
        drawDetachedWheels();

        // A soft projected silhouette costs one small draw call on tile-based GPUs.
        boolean ghostCar = carRewindOpacity < 0.995f;
        if (!cockpitView) {
            Mat4.setIdentityM(model, 0);
            float surfaceLift = visualSurfaceLift(carX, carY, carZ);
            Mat4.translateM(model, 0, carX,
                    RoadNetwork.drivingSurfaceHeight(carX, carZ, carY) + Math.max(.022f, surfaceLift + .004f),
                    carZ);
            Mat4.rotateM(model, 0, -carYaw * DEG, 0, 1, 0);
            gl.glDepthMask(false);
            if (ghostCar) gl.glUniform1f(uAlpha, carRewindOpacity);
            draw(shadow, model, 1f, 1f, 1f);
            if (ghostCar) gl.glUniform1f(uAlpha, 1f);
            gl.glDepthMask(true);
        }

        int paint = paintColor != 0 ? paintColor : PALETTE[Math.floorMod(paintIndex, PALETTE.length)];
        float r = ((paint >>> 16) & 255) / 255f;
        float g = ((paint >>> 8) & 255) / 255f;
        float b = (paint & 255) / 255f;
        drawDetachedPanels(r, g, b);
        if (ghostCar) {
            // Depth pre-pass keeps the half-opaque rewind ghost clean without internal self-overdraw.
            gl.glColorMask(false, false, false, false);
            gl.glDepthMask(true);
            drawPlayerVehicleOpaqueParts(cockpitView, r, g, b, headlightLevel, true);
            for (int i = 0; i < 4; i++) drawWheel(i);
            gl.glColorMask(true, true, true, true);
            gl.glDepthMask(false);
            gl.glUniform1f(uAlpha, carRewindOpacity);
        }
        drawPlayerVehicleOpaqueParts(cockpitView, r, g, b, headlightLevel, false);
        drawPlayerInstruments();
        if (!cockpitView) {
            gl.glDepthMask(false);
            if (renderedPanelMask == 0) {
                draw(playerWindows[vehicleType], carModel, 1f, 1f, 1f);
            } else {
                draw(playerWindowFixed[vehicleType], carModel, 1f, 1f, 1f);
                for (int region = BodyPanelRegion.LEFT_DOOR;
                     region <= BodyPanelRegion.RIGHT_DOOR; region++)
                    if ((renderedPanelMask & (1 << region)) == 0)
                        draw(playerDoorGlass[vehicleType][region], carModel, 1f, 1f, 1f);
            }
            if (glassDamage > .18f) draw(playerGlassCracks[vehicleType], carModel, 1f, 1f, 1f);
            drawVehicleAdditiveLampGlows(vehicleType, carModel, headlightLevel, headlightLevel,
                    brakeLight, frontLampBroken(0), frontLampBroken(1), ghostCar ? carRewindOpacity : 1f);
            if (!ghostCar) gl.glDepthMask(true);
        } else {
            gl.glDepthMask(false);
            if (hasFlexbody[vehicleType] && playerFlexCockpitGlass[vehicleType] != null) {
                draw(playerFlexCockpitGlass[vehicleType], carModel, 1f, 1f, 1f);
            } else {
                draw(playerCockpitGlass[vehicleType], carModel, 1f, 1f, 1f);
            }
            if (glassDamage > .18f) draw(playerGlassCracks[vehicleType], carModel, 1f, 1f, 1f);
            if (!ghostCar) gl.glDepthMask(true);
        }
        gl.glDepthMask(false);
        gl.glUniform1f(uLight, Math.max(weatherLight, .68f));
        drawEffects(windshieldMesh);
        gl.glUniform1f(uLight, weatherLight);
        if (!ghostCar) gl.glDepthMask(true);
        for (int i = 0; i < 4; i++) drawWheel(i);
        if (ghostCar) {
            gl.glUniform1f(uAlpha, 1f);
            gl.glDepthMask(true);
        }
        gl.glDepthMask(false);
        drawEffects(particleMesh);
        drawEffects(weatherMesh);
        gl.glDepthMask(true);
        if (!freeCamActive && !afkCinematicActive && !cockpitView && rearViewMirrorEnabled && virtualMirrorVisible && mirrorTex != 0) {
            drawVirtualRearViewMirror();
        }
    }

    private void drawPlayerVehicleOpaqueParts(boolean cockpitView, float r, float g, float b,
                                              float headlightLevel, boolean depthOnly) {
        // The cockpit shell keeps the same deformable hood vertices, but omits
        // the roof and B-pillars that otherwise sit across the driver's eye.
        boolean flex = hasFlexbody[vehicleType];
        // For real 3D flexbody cars, sit INSIDE the actual 3D shell (real hood, A-pillars, roofline, doors & mirrors)
        // instead of the legacy procedural cutout shell.
        draw((cockpitView && !flex) ? cockpitBody : body, carModel, r, g, b);
        if (!depthOnly && !flex) {
            if (!cockpitView && roofDamage > .18f)
                draw(panelScars[vehicleType][0], carModel, 1f, 1f, 1f);
            if (leftDoorDamage > .18f && !detachedPartActive[Simulation.PART_LEFT_DOOR])
                draw(panelScars[vehicleType][1], carModel, 1f, 1f, 1f);
            if (rightDoorDamage > .18f && !detachedPartActive[Simulation.PART_RIGHT_DOOR])
                draw(panelScars[vehicleType][2], carModel, 1f, 1f, 1f);
            if (trunkDamage > .18f && !detachedPartActive[Simulation.PART_TRUNK])
                draw(panelScars[vehicleType][3], carModel, 1f, 1f, 1f);
        }
        if (renderedPanelMask == 0) {
            draw(playerTrim[vehicleType], carModel, 1f, 1f, 1f);
        } else {
            draw(playerTrimFixed[vehicleType], carModel, 1f, 1f, 1f);
            for (int region = 0; region < 4; region++)
                if ((renderedPanelMask & (1 << region)) == 0)
                    draw(playerPanelTrim[vehicleType][region], carModel, 1f, 1f, 1f);
        }
        if (!depthOnly) {
            for (int side = 0; side < 2; side++) {
                boolean broken = frontLampBroken(side);
                if (broken) {
                    if (!flex) {
                        draw(damagedHeadlights[vehicleType][side], carModel, 1f, 1f, 1f);
                    } else if (playerUnlitHeadlights[vehicleType][side] != null) {
                        draw(playerUnlitHeadlights[vehicleType][side], carModel, 0.35f, 0.35f, 0.38f);
                    }
                } else if (headlightLevel > .01f) {
                    draw(playerLitHeadlights[vehicleType][side], carModel, 1f, 1f, 1f);
                } else {
                    if (playerUnlitHeadlights[vehicleType][side] != null)
                        draw(playerUnlitHeadlights[vehicleType][side], carModel, 1f, 1f, 1f);
                    if (ignitionOn && playerHeadlightDrl[vehicleType][side] != null)
                        draw(playerHeadlightDrl[vehicleType][side], carModel, 0.92f, 0.96f, 1f);
                }
            }
            if (brakeLight) {
                draw(playerBrakeLights[vehicleType], carModel, 1f, 1f, 1f);
            } else if (headlightLevel > .01f) {
                draw(playerRunningTailLights[vehicleType], carModel, 1f, 1f, 1f);
            } else if (playerUnlitTailLights[vehicleType] != null) {
                draw(playerUnlitTailLights[vehicleType], carModel, 1f, 1f, 1f);
            }
        }
        if (frontBumperDamage < .88f && !detachedPartActive[0]) {
            System.arraycopy(carModel, 0, model, 0, 16);
            Mat4.translateM(model, 0, 0f, -.15f * frontBumperDamage, -.02f * frontBumperDamage);
            Mat4.rotateM(model, 0, frontBumperDamage * 7f, 1, 0, 0);
            if (playerFrontBumperPaint[vehicleType] != null)
                draw(playerFrontBumperPaint[vehicleType], model, r, g, b);
            draw(playerFrontBumper[vehicleType], model, 1f, 1f, 1f);
            if (!flex && aeroLevel > 0 && aeroDamage < .88f)
                draw(aeroFront[vehicleType][aeroLevel], model,
                        1f - .42f * aeroDamage, 1f - .42f * aeroDamage, 1f - .42f * aeroDamage);
            if (!flex && turboLevel > 0) draw(turboFront[vehicleType][turboLevel], model, 1f, 1f, 1f);
        }
        if (rearBumperDamage < .88f && !detachedPartActive[1]) {
            System.arraycopy(carModel, 0, model, 0, 16);
            Mat4.translateM(model, 0, 0f, -.15f * rearBumperDamage, .02f * rearBumperDamage);
            Mat4.rotateM(model, 0, -rearBumperDamage * 7f, 1, 0, 0);
            if (playerRearBumperPaint[vehicleType] != null)
                draw(playerRearBumperPaint[vehicleType], model, r, g, b);
            draw(playerRearBumper[vehicleType], model, 1f, 1f, 1f);
            if (!flex && aeroLevel > 0 && aeroDamage < .88f)
                draw(aeroRear[vehicleType][aeroLevel], model,
                        1f - .42f * aeroDamage, 1f - .42f * aeroDamage, 1f - .42f * aeroDamage);
            if (!flex && turboLevel > 0) draw(turboRear[vehicleType][turboLevel], model, 1f, 1f, 1f);
        }
        draw((cockpitView && !flex) ? playerCockpitInterior[vehicleType]
                : playerInterior[vehicleType], carModel, 1f, 1f, 1f);
        if (!depthOnly && cockpitView && !flex && ignitionOn) {
            gl.glUniform1f(uLight,
                    mix(Math.max(weatherLight, 0.96f), 1.22f, headlightLevel));
            draw(playerInstrumentBacklight[vehicleType], carModel, 1f, 1f, 1f);
            gl.glUniform1f(uLight, weatherLight);
        }
        if (structureLevel > 0) draw(cabinStructure[vehicleType][structureLevel], carModel, 1f, 1f, 1f);
        if (cockpitView) {
            if (!flex) {
                draw(playerCockpitFrame[vehicleType], carModel, 1f, 1f, 1f);
            }
            for (int side = 0; side < 2; side++) {
                int doorPart = side == 0 ? Simulation.PART_LEFT_DOOR : Simulation.PART_RIGHT_DOOR;
                if (detachedPartActive[doorPart]) continue;
                float[] mMatrix = sideMirrorMatrix(side);
                if (!flex) {
                    draw(playerCockpitSideMirrorHousing[vehicleType][side], mMatrix, 1f, 1f, 1f);
                }
                if (!depthOnly && sideMirrorsEnabled && sideMirrorTexs[side] != 0) {
                    drawCockpitSideMirror(side, mMatrix);
                }
            }
            if (!depthOnly && rearViewMirrorEnabled && mirrorTex != 0) {
                drawCockpitRearViewMirror();
            }
        }
    }

    private void snapshot() {
        boolean dirty = false;
        int panelMask;
        synchronized (simulation) {
            snapshotInterpolation = renderInterpolation;
            Simulation.Car car = simulation.car;
            WeatherSystem weather = simulation.weather;
            weatherRain = weather.rainIntensity();
            weatherCloud = weather.cloudCover();
            weatherLight = weather.lightLevel();
            weatherVisibility = weather.visibilityMeters();
            asphaltWetness = weather.asphaltWetness();
            gravelWetness = weather.gravelWetness();
            grassWetness = weather.grassWetness();
            asphaltWaterFilm = weather.asphaltWaterFilmMm();
            ReplayBuffer tape = replayBuffer;
            boolean replaying = tape != null && replayFrame != null
                    && tape.isPlaying() && tape.sample(replayFrame);
            if (replaying != snapshotIsReplay) {
                snapshotIsReplay = replaying;
                replayDamageRevision = Integer.MIN_VALUE;
                renderedImpacts = -1;
                nodeStateValid = false;
                lastDamageEvent = null;
                clearEffects();
                if (!replaying && !car.damageEvents.isEmpty())
                    lastEffectDamageEvent = car.damageEvents.get(car.damageEvents.size() - 1);
                cameraReady = false;
                poseModel.reset();
            }
            if (replaying) {
                dirty = snapshotRecorded(replayFrame);
            } else {
            int requestedType = VehicleCatalog.clampId(car.vehicleType);
            if (vehicleType != requestedType) {
                vehicleType = requestedType;
                body = playerBodies[vehicleType];
                cockpitBody = playerCockpitBodies[vehicleType];
                cameraReady = false;
                dirty = true;
            }
            carX = (float) car.x; carY = (float) car.y; carZ = (float) car.z;
            carYaw = (float) car.yaw; carPitch = (float) car.pitch; carRoll = (float) car.roll;
            carPrevX = car.renderPrevX; carPrevY = car.renderPrevY; carPrevZ = car.renderPrevZ;
            carPrevYaw = car.renderPrevYaw; carPrevPitch = car.renderPrevPitch;
            carPrevRoll = car.renderPrevRoll; carPrevValid = car.renderPrevValid;
            speed = (float) car.speedKmh;
            rpm = (float) car.rpm;
            gear = car.gear;
            visualSteer = car.visualSteerAngle;
            glassDamage = car.glassDamage;
            brakeLight = car.brakeLight;
            ignitionOn = car.ignitionOn;
            engineRunning = car.engineRunning;
            frontBumperDamage = car.frontBumperDamage;
            rearBumperDamage = car.rearBumperDamage;
            for (int i = 0, j = 0; i < car.detachedParts.length;
                 i++, j += ReplayBuffer.DETACHED_PART_STRIDE) {
                Simulation.DetachedPart part = car.detachedParts[i];
                detachedPartActive[i] = part.active;
                detachedPartPose[j] = part.x;
                detachedPartPose[j + 1] = part.y;
                detachedPartPose[j + 2] = part.z;
                detachedPartPose[j + 3] = part.yaw;
                detachedPartPose[j + 4] = part.pitch;
                detachedPartPose[j + 5] = part.roll;
            }
            roofDamage = car.roofDamage;
            leftDoorDamage = car.leftDoorDamage;
            rightDoorDamage = car.rightDoorDamage;
            trunkDamage = car.trunkDamage;
            aeroDamage = car.aeroDamage;
            aeroLevel = clampUpgrade(car.upgradeAero);
            turboLevel = clampUpgrade(car.upgradeTurbo);
            if (lastRenderedAfterfireCounter < 0) {
                lastRenderedAfterfireCounter = car.afterfireCounter;
            } else if (car.afterfireCounter != lastRenderedAfterfireCounter) {
                lastRenderedAfterfireCounter = car.afterfireCounter;
                pendingAfterfireIntensity = Math.max(pendingAfterfireIntensity,
                        car.afterfireIntensity);
            }
            wheelVisualLevel = Math.max(clampUpgrade(car.upgradeBrakes),
                    clampUpgrade(car.upgradeTires));
            structureLevel = clampUpgrade(car.upgradeStructure);
            frontWheelOffsetMm = car.frontWheelOffsetMm;
            rearWheelOffsetMm = car.rearWheelOffsetMm;
            for (int i = 0; i < 4; i++) {
                suspension[i] = (float) car.suspension[i];
                wheelSpin[i] = (float) car.wheelSpin[i];
                wheelDamage[i] = (float) car.wheelDamage[i];
                tireSlip[i] = car.tireSlip[i];
            }
            for (int i = 0; i < Simulation.OBSTACLES.length; i++) {
                Simulation.Obstacle obstacle = Simulation.OBSTACLES[i];
                obstacleX[i] = obstacle.x; obstacleZ[i] = obstacle.z;
                obstacleActive[i] = obstacle.active;
                obstacleIntegrity[i] = obstacle.integrity;
            }
            RouteNavigator nav = routeNavigator;
            if (nav != null && nav.hasRoute()) {
                navActive = true;
                navArrived = nav.hasArrived();
                navDestX = nav.destinationX();
                navDestY = nav.destinationY();
                navDestZ = nav.destinationZ();
                int wpCount = nav.waypointCount();
                int startIdx = nav.nextWaypointIndex();
                int fromIdx = Math.max(0, startIdx - 1);
                int copied = 0;
                // Keep route vertices strictly static in world space so the 3D ribbon and
                // chevrons never jump at 60 Hz when the car moves between physics steps.
                if (fromIdx == 0 && wpCount > 0) {
                    float w0x = nav.waypointX(0);
                    float w0z = nav.waypointZ(0);
                    if (Math.abs(nav.routeStartX()) <= 2f && Math.abs(w0x) <= 2f
                            && Math.abs(nav.routeStartZ() - w0z) > 6f) {
                        float farZ = nav.routeStartZ() > w0z ? 4500f : -4500f;
                        navPtsX[copied] = 0f;
                        navPtsY[copied] = RoadNetwork.terrainHeight(0f, farZ);
                        navPtsZ[copied] = farZ;
                        copied++;
                    }
                }
                for (int i = fromIdx; i < wpCount && copied < navPtsX.length - 1; i++) {
                    float wx = nav.waypointX(i);
                    float wy = nav.waypointY(i);
                    float wz = nav.waypointZ(i);
                    if (copied > 0 && Math.hypot(wx - navPtsX[copied - 1], wz - navPtsZ[copied - 1]) < 0.4f) {
                        continue;
                    }
                    navPtsX[copied] = wx;
                    navPtsY[copied] = wy;
                    navPtsZ[copied] = wz;
                    copied++;
                }
                if (copied > 0 && copied < navPtsX.length) {
                    float endDist = (float) Math.hypot(
                            navPtsX[copied - 1] - navDestX,
                            navPtsZ[copied - 1] - navDestZ);
                    if (endDist > 3f && endDist <= 28f) {
                        navPtsX[copied] = navDestX;
                        navPtsY[copied] = navDestY;
                        navPtsZ[copied] = navDestZ;
                        copied++;
                    }
                }
                navPointCount = copied;
            } else {
                navActive = false;
                navArrived = false;
                navPointCount = 0;
            }
            if (traffic.length != simulation.trafficCars.length) {
                traffic = new TrafficSnapshot[simulation.trafficCars.length];
                for (int i = 0; i < traffic.length; i++) traffic[i] = new TrafficSnapshot();
            }
            for (int i = 0; i < traffic.length; i++) {
                Simulation.TrafficCar source = simulation.trafficCars[i];
                TrafficSnapshot destination = traffic[i];
                destination.x = source.x; destination.y = source.y; destination.z = source.z;
                destination.yaw = source.yaw; destination.pitch = source.pitch; destination.roll = source.roll;
                destination.speedKmh = source.speedKmh;
                destination.wheelSpin = source.wheelSpin; destination.paintIndex = source.paintIndex;
                destination.vehicleTypeOverride = source.vehicleTypeOverride;
                destination.damage = source.damage; destination.active = source.active;
                destination.brakeLight = source.brakeLight;
                destination.racing = source.racing;
                destination.prevX = source.renderPrevX; destination.prevY = source.renderPrevY;
                destination.prevZ = source.renderPrevZ; destination.prevYaw = source.renderPrevYaw;
                destination.prevPitch = source.renderPrevPitch; destination.prevRoll = source.renderPrevRoll;
                destination.prevWheelSpin = source.renderPrevWheelSpin;
                destination.prevValid = source.renderPrevValid;
            }
            for (int i = 0; i < remotes.length && i < simulation.remotePlayers.length; i++) {
                RemotePlayer src = simulation.remotePlayers[i];
                RemoteSnapshot dst = remotes[i];
                dst.active = src.active;
                if (!src.active) continue;
                dst.x = src.x; dst.y = src.y; dst.z = src.z;
                dst.yaw = src.yaw; dst.pitch = src.pitch; dst.roll = src.roll;
                dst.steer = src.steer; dst.wheelSpin = src.wheelSpin;
                dst.prevX = src.renderPrevX; dst.prevY = src.renderPrevY; dst.prevZ = src.renderPrevZ;
                dst.prevYaw = src.renderPrevYaw; dst.prevPitch = src.renderPrevPitch;
                dst.prevRoll = src.renderPrevRoll; dst.prevSteer = src.renderPrevSteer;
                dst.prevWheelSpin = src.renderPrevWheelSpin; dst.prevValid = src.renderPrevValid;
                dst.vehicleType = src.vehicleType; dst.paintIndex = src.paintIndex;
                dst.detachedMask = src.detachedMask; dst.damage = src.damage;
                dst.frontWheelOffsetMm = src.frontWheelOffsetMm;
                dst.rearWheelOffsetMm = src.rearWheelOffsetMm;
                dst.frontRideHeightMm = src.frontRideHeightMm;
                dst.rearRideHeightMm = src.rearRideHeightMm;
                dst.aeroLevel = clampUpgrade(src.aeroLevel);
                dst.turboLevel = clampUpgrade(src.turboLevel);
                dst.structureLevel = clampUpgrade(src.structureLevel);
                dst.wheelVisualLevel = clampUpgrade(src.wheelVisualLevel);
                dst.aeroDamage = src.aeroDamage;
                dst.brakeLight = src.brakeLight; dst.headlights = src.headlights;
                dst.speedKmh = src.speedKmh; dst.tireSlip = src.tireSlip;
                dst.engineTemp = src.engineTemp;
                dst.packedRegionDamage = src.packedRegionDamage;
                for (int r = 0; r < 6; r++) dst.regionDamage[r] = src.regionDamage[r];
                if (src.pendingSparkBurst > 0f) {
                    dst.pendingSparkBurst = Math.max(dst.pendingSparkBurst, src.pendingSparkBurst);
                    src.pendingSparkBurst = 0f;
                }
            }
            int damageCount = car.damageEvents.size();
            Simulation.DamageEvent latest = damageCount == 0 ? null : car.damageEvents.get(damageCount - 1);
            if (latest != lastEffectDamageEvent) {
                pendingEffectImpact = latest == null ? null : new Impact(latest);
                lastEffectDamageEvent = latest;
            }
            if (impacts.size() != damageCount || latest != lastDamageEvent) {
                impacts.clear();
                for (Simulation.DamageEvent event : car.damageEvents) impacts.add(new Impact(event));
                lastDamageEvent = latest;
                dirty = true;
            }
            if (nodeState.length != car.structuralNodes.length * 3) {
                nodeState = new float[car.structuralNodes.length * 3];
                nodeStateValid = false;
                dirty = true;
            }
            for (int i = 0, j = 0; i < car.structuralNodes.length; i++, j += 3) {
                Simulation.StructuralNode node = car.structuralNodes[i];
                if (!nodeStateValid || Math.abs(nodeState[j] - node.x) > .0001f ||
                        Math.abs(nodeState[j + 1] - node.y) > .0001f ||
                        Math.abs(nodeState[j + 2] - node.z) > .0001f) dirty = true;
                nodeState[j] = node.x; nodeState[j + 1] = node.y; nodeState[j + 2] = node.z;
            }
            nodeStateValid = true;
            }
            panelMask = detachedPanelMask();
            if (panelMask != renderedPanelMask) dirty = true;
            if (body != null && (dirty || renderedImpacts != impacts.size())) {
                int needed = (body.rest.length / STRIDE) * 3;
                if (structuralField.length < needed) structuralField = new float[needed + 4096];
                for (int i = 0, j = 0; i < body.rest.length; i += STRIDE, j += 3) {
                    if (replaying) replayFrame.sampleStructuralDisplacement(car,
                            body.rest[i], body.rest[i + 1] - 1.075f,
                            body.rest[i + 2], structuralField, j);
                    else car.sampleStructuralDisplacement(body.rest[i],
                            body.rest[i + 1] - 1.075f, body.rest[i + 2],
                            structuralField, j);
                }
            }
        }
        if (body != null && (dirty || renderedImpacts != impacts.size())) {
            body.deform(gl, impacts, structuralField, panelMask);
            if (cockpitBody != null && cockpitBody.rest != null) {
                if (cockpitBody.sourceVertices == null && cockpitBody.rest.length > 0) {
                    int cNeeded = (cockpitBody.rest.length / STRIDE) * 3;
                    float[] cField = new float[cNeeded];
                    synchronized (simulation) {
                        for (int i = 0, j = 0; i < cockpitBody.rest.length; i += STRIDE, j += 3) {
                            if (snapshotIsReplay) replayFrame.sampleStructuralDisplacement(simulation.car,
                                    cockpitBody.rest[i], cockpitBody.rest[i + 1] - 1.075f,
                                    cockpitBody.rest[i + 2], cField, j);
                            else simulation.car.sampleStructuralDisplacement(cockpitBody.rest[i],
                                    cockpitBody.rest[i + 1] - 1.075f, cockpitBody.rest[i + 2],
                                    cField, j);
                        }
                    }
                    cockpitBody.deform(gl, impacts, cField, panelMask);
                } else {
                    cockpitBody.deform(gl, impacts, structuralField, panelMask);
                }
            }
            renderedImpacts = impacts.size();
            renderedPanelMask = panelMask;
        }
    }

    private int detachedPanelMask() {
        int mask = 0;
        for (int region = 0; region < 4; region++)
            if (detachedPartActive[Simulation.PART_HOOD + region]) mask |= 1 << region;
        return mask;
    }

    /** Impact history is recorded in replay, so each lamp breaks at the same frame. */
    private boolean frontLampBroken(int side) {
        if (frontBumperDamage < .18f) return false;
        float lampX = side == 0 ? -.60f : .60f;
        for (Impact impact : impacts) {
            if (impact.z < -1.35f && impact.y < .70f && impact.depth > .08f
                    && Math.abs(impact.x - lampX) < impact.radius + .06f)
                return true;
        }
        return false;
    }

    /** Copies recorded visual state only; the live car and props remain untouched. */
    private boolean snapshotRecorded(ReplayBuffer.Frame frame) {
        boolean dirty = false;
        weatherRain = frame.rainIntensity;
        weatherCloud = frame.cloudCover;
        weatherLight = frame.lightLevel;
        weatherVisibility = frame.visibilityMeters;
        asphaltWetness = frame.asphaltWetness;
        gravelWetness = frame.gravelWetness;
        grassWetness = frame.grassWetness;
        asphaltWaterFilm = frame.asphaltWaterFilmMm;
        int requestedType = VehicleCatalog.clampId(frame.vehicleType);
        if (vehicleType != requestedType) {
            vehicleType = requestedType;
            body = playerBodies[vehicleType];
            cockpitBody = playerCockpitBodies[vehicleType];
            cameraReady = false;
            dirty = true;
        }
        carX = frame.x; carY = frame.y; carZ = frame.z;
        carYaw = frame.yaw; carPitch = frame.pitch; carRoll = frame.roll;
        speed = frame.speedKmh;
        rpm = frame.rpm;
        gear = frame.gear;
        visualSteer = frame.visualSteerAngle;
        glassDamage = frame.glassDamage;
        brakeLight = frame.brakeLight;
        ignitionOn = true;
        engineRunning = frame.rpm > 120f;
        frontBumperDamage = frame.frontBumperDamage;
        rearBumperDamage = frame.rearBumperDamage;
        System.arraycopy(frame.detachedPartPose, 0, detachedPartPose, 0,
                detachedPartPose.length);
        System.arraycopy(frame.detachedPartActive, 0, detachedPartActive, 0,
                detachedPartActive.length);
        roofDamage = frame.roofDamage;
        leftDoorDamage = frame.leftDoorDamage;
        rightDoorDamage = frame.rightDoorDamage;
        trunkDamage = frame.trunkDamage;
        aeroDamage = frame.aeroDamage;
        aeroLevel = clampUpgrade(frame.upgradeAero);
        turboLevel = clampUpgrade(frame.upgradeTurbo);
        wheelVisualLevel = Math.max(clampUpgrade(frame.upgradeBrakes),
                clampUpgrade(frame.upgradeTires));
        structureLevel = clampUpgrade(frame.upgradeStructure);
        frontWheelOffsetMm = frame.frontWheelOffsetMm;
        rearWheelOffsetMm = frame.rearWheelOffsetMm;
        System.arraycopy(frame.suspension, 0, suspension, 0, 4);
        System.arraycopy(frame.wheelSpin, 0, wheelSpin, 0, 4);
        System.arraycopy(frame.wheelDamage, 0, wheelDamage, 0, 4);
        System.arraycopy(frame.tireSlip, 0, tireSlip, 0, 4);

        for (int i = 0; i < obstacleX.length; i++) {
            obstacleActive[i] = i < frame.obstacleCount && frame.obstacleActive[i];
            if (i < frame.obstacleCount) {
                obstacleX[i] = frame.obstacleX[i];
                obstacleZ[i] = frame.obstacleZ[i];
                obstacleIntegrity[i] = frame.obstacleIntegrity[i];
            }
        }
        if (traffic.length != frame.trafficCount) {
            traffic = new TrafficSnapshot[frame.trafficCount];
            for (int i = 0; i < traffic.length; i++) traffic[i] = new TrafficSnapshot();
        }
        for (int i = 0, j = 0; i < traffic.length;
             i++, j += ReplayBuffer.TRAFFIC_STRIDE) {
            TrafficSnapshot destination = traffic[i];
            destination.x = frame.traffic[j];
            destination.y = frame.traffic[j + 1];
            destination.z = frame.traffic[j + 2];
            destination.yaw = frame.traffic[j + 3];
            destination.speedKmh = frame.traffic[j + 4];
            destination.wheelSpin = frame.traffic[j + 5];
            destination.damage = frame.traffic[j + 6];
            destination.paintIndex = frame.trafficPaintIndex[i];
            destination.active = frame.trafficActive[i];
            destination.brakeLight = frame.trafficBrakeLight[i];
            destination.racing = destination.speedKmh > 135f;
        }
        if (replayDamageRevision != frame.damageEventRevision
                || impacts.size() != frame.damageEventCount) {
            impacts.clear();
            for (int i = 0, j = 0; i < frame.damageEventCount;
                 i++, j += ReplayBuffer.DAMAGE_EVENT_STRIDE) {
                impacts.add(new Impact(frame.damageEvents, j));
            }
            replayDamageRevision = frame.damageEventRevision;
            dirty = true;
        }
        if (nodeState.length != frame.structuralNodes.length) {
            nodeState = new float[frame.structuralNodes.length];
            nodeStateValid = false;
            dirty = true;
        }
        for (int i = 0; i < nodeState.length; i++) {
            float position = frame.structuralNodes[i];
            if (!nodeStateValid || Math.abs(nodeState[i] - position) > .0001f)
                dirty = true;
            nodeState[i] = position;
        }
        nodeStateValid = true;
        return dirty;
    }

    private void updateCamera(float dt) {
        if (appliedCameraResetGeneration != cameraResetGeneration) {
            cameraReady = false;
            followRig.reset();
            appliedCameraResetGeneration = cameraResetGeneration;
        }
        if (freeCamActive) {
            followRig.reset();
            synchronized (freeCamLock) {
                freeRig.writeCamera(camera, target);
            }
            cameraUp[0] = 0f; cameraUp[1] = 1f; cameraUp[2] = 0f;
            cameraReady = true;
            Mat4.setLookAtM(view, 0, camera[0], camera[1], camera[2], target[0], target[1], target[2],
                    cameraUp[0], cameraUp[1], cameraUp[2]);
            float fov = clamp(baseFovForMode(0) + fovOffset, MIN_FOV, MAX_FOV);
            Mat4.perspectiveM(projection, 0, fov, (float) width / height, .07f,
                graphics.farClipDistance());
            Mat4.multiplyMM(viewProjection, 0, projection, 0, view, 0);
            return;
        }
        if (setupCameraActive) {
            followRig.reset();
            float angle = -carYaw + setupOrbitYaw;
            float p = clamp(setupOrbitPitch, -0.04f, 0.95f);
            float dist = clamp(setupCameraDistance, 3.2f, 6.8f);
            float horiz = dist * (float) Math.cos(p);
            float ox = (float) Math.sin(angle) * horiz;
            float oz = (float) Math.cos(angle) * horiz;
            float oy = 0.72f + dist * (float) Math.sin(p);
            float baseY = carY - 1.075f;
            float targetY = baseY + 0.62f;
            float fwdCamX = -ox, fwdCamZ = -oz;
            float fwdLen = Math.max(0.001f, (float) Math.hypot(fwdCamX, fwdCamZ));
            float camRightX = -fwdCamZ / fwdLen;
            float camRightZ = fwdCamX / fwdLen;
            float fov = clamp(46f + fovOffset * 0.45f, MIN_FOV, 68f);
            float aspect = (float) width / Math.max(1, height);
            float shiftM = 0.37f * dist * (float) Math.tan(Math.toRadians(fov * 0.5f)) * aspect;
            camera[0] = carX + ox - camRightX * shiftM;
            camera[1] = baseY + oy;
            camera[2] = carZ + oz - camRightZ * shiftM;
            target[0] = carX - camRightX * shiftM;
            target[1] = targetY;
            target[2] = carZ - camRightZ * shiftM;
            cameraUp[0] = 0f; cameraUp[1] = 1f; cameraUp[2] = 0f;
            cameraReady = true;
            Mat4.setLookAtM(view, 0, camera[0], camera[1], camera[2], target[0], target[1], target[2],
                    cameraUp[0], cameraUp[1], cameraUp[2]);
            Mat4.perspectiveM(projection, 0, fov, aspect, .07f, graphics.farClipDistance());
            Mat4.multiplyMM(viewProjection, 0, projection, 0, view, 0);
            return;
        }
        CameraSettings camCfg = cameraSettings;
        int mode = afkCinematicActive ? 3 : (cameraMode % 3);
        boolean lookBack = lookBackActive && !afkCinematicActive;
        float sy = (float) Math.sin(carYaw), cy = (float) Math.cos(carYaw);
        float ox = 0, oy = 0, oz = 0;
        float tx = 0, ty = 1.05f, tz = 0;
        if (mode == 0) {
            if (camCfg.autoCenter && !lookBack && Math.abs(speed) > 4f && dt > 0f) {
                float relax = 1f - (float) Math.exp(-dt * 2.2f);
                orbitYaw += CameraPoseModel.shortestAngle(orbitYaw, 0f) * relax;
                orbitPitch += (0.24f - orbitPitch) * relax;
                if (Math.abs(orbitYaw) < 0.002f) orbitYaw = 0f;
                if (Math.abs(orbitPitch - 0.24f) < 0.002f) orbitPitch = 0.24f;
            }
            float effYaw = orbitYaw + (lookBack ? (float) Math.PI : 0f);
            float effPitch = camCfg.orbitPitchRadians() + (lookBack ? 0f : (orbitPitch - .24f));
            CameraPoseModel.orbitOffset(carYaw, effYaw, effPitch,
                    camCfg.orbitDistance, ty, chaseOrbitOffset);
            ox = chaseOrbitOffset[0];
            oy = chaseOrbitOffset[1];
            oz = chaseOrbitOffset[2];
        } else if (mode == 1) {
            if (lookBack) {
                ox = -sy * 0.55f; oz = cy * 0.55f; oy = 1.68f;
                float lookYaw = carYaw + (float) Math.PI;
                tx = ox + (float) Math.sin(lookYaw) * 15f;
                tz = oz - (float) Math.cos(lookYaw) * 15f;
                ty = oy - 0.6f;
            } else {
                ox = sy * 1.15f; oz = -cy * 1.15f; oy = 1.31f;
                float lookYaw = carYaw + clamp(orbitYaw, -1.25f, 1.25f);
                float lookPitch = clamp(orbitPitch - .24f, -.50f, .55f);
                float horizontal = 15f * (float) Math.cos(lookPitch);
                tx = ox + (float) Math.sin(lookYaw) * horizontal;
                tz = oz - (float) Math.cos(lookYaw) * horizontal;
                ty = oy + 15f * (float) Math.sin(lookPitch);
            }
        } else if (mode == 2) {
            // The eye stays at the driver's seat while swipes/stick turn the head 360 degrees.
            // Chassis yaw, pitch, and roll still carry both points and up.
            boolean flex = hasFlexbody[vehicleType];
            float eyeX = CockpitSightline.flexbodyEyeX(vehicleType, flex);
            float eyeY = CockpitSightline.flexbodyEyeY(vehicleType, flex);
            float eyeZ = CockpitSightline.flexbodyEyeZ(vehicleType, flex);
            transformCarPoint(eyeX, eyeY, eyeZ, desiredCamera);
            CameraPoseModel.cockpitLocalTarget(eyeX, eyeY, eyeZ,
                    lookBack ? (float) Math.PI : orbitYaw,
                    lookBack ? .24f : orbitPitch, 12f, cockpitLocalLook);
            transformCarPoint(cockpitLocalLook[0], cockpitLocalLook[1],
                    cockpitLocalLook[2], desiredTarget);
            desiredUp[0] = carModel[4]; desiredUp[1] = carModel[5]; desiredUp[2] = carModel[6];
        } else {
            float a = -carYaw
                    + Math.max(0L, uptimeMillis() - afkOrbitEpochMillis) * .00015f;
            ox = (float) Math.sin(a) * 10f;
            oz = (float) Math.cos(a) * 10f;
            oy = 3.7f;
        }
        if (mode == 1) {
            followRig.reset();
            camera[0] = carX + ox; camera[1] = carY + oy - 1.075f; camera[2] = carZ + oz;
            target[0] = carX + tx; target[1] = carY + ty - 1.075f; target[2] = carZ + tz;
            cameraUp[0] = 0f; cameraUp[1] = 1f; cameraUp[2] = 0f;
        } else if (mode != 2) {
            if (!cameraReady) followRig.reset();
            followRig.update(carX, carY - 1.075f, carZ,
                    ox, oy, oz, tx, ty, tz,
                    camCfg.followDampingRate(), dt, camera, target);
            cameraUp[0] = 0f; cameraUp[1] = 1f; cameraUp[2] = 0f;
        } else {
            followRig.reset();
            float lookT = cameraReady ? 1f - (float) Math.exp(-dt * 90f) : 1f;
            for (int i = 0; i < 3; i++) {
                float desiredDir = desiredTarget[i] - desiredCamera[i];
                if (!cameraReady) cockpitLookDir[i] = desiredDir;
                else cockpitLookDir[i] += (desiredDir - cockpitLookDir[i]) * lookT;
                camera[i] = desiredCamera[i];
                target[i] = camera[i] + cockpitLookDir[i];
                cameraUp[i] += (desiredUp[i] - cameraUp[i]) * lookT;
            }
        }
        cameraReady = true;
        Mat4.setLookAtM(view, 0, camera[0], camera[1], camera[2], target[0], target[1], target[2],
                cameraUp[0], cameraUp[1], cameraUp[2]);
        float fov = clamp(baseFovForMode(mode) + fovOffset, MIN_FOV, MAX_FOV);
        if (mode != 2 && camCfg.speedFovDeg > 0.05f) {
            float speedKick = camCfg.speedFovDeg * clamp((Math.abs(speed) - 85f) / 150f, 0f, 1f);
            fov = clamp(fov + speedKick, MIN_FOV, MAX_FOV + camCfg.speedFovDeg);
        }
        Mat4.perspectiveM(projection, 0, fov, (float) width / height, .07f,
                graphics.farClipDistance());
        Mat4.multiplyMM(viewProjection, 0, projection, 0, view, 0);
    }

    /** Matches visual vehicle contact height to rendered road/circuit quad overlays above physics ground. */
    private float visualSurfaceLift(float x, float y, float z) {
        if (RoadNetwork.isCircuitMap()) {
            NurburgringGpTrack.query(x, z, surfaceLiftQuery);
            if (!surfaceLiftQuery.nearTrack) return 0f;
            switch (surfaceLiftQuery.zone) {
                case NurburgringGpTrack.ZONE_TRACK:
                    return 0.050f;
                case NurburgringGpTrack.ZONE_KERB:
                    return 0.055f;
                case NurburgringGpTrack.ZONE_PIT_LANE:
                    return 0.044f;
                case NurburgringGpTrack.ZONE_RUNOFF_ASPHALT:
                    return 0.034f;
                case NurburgringGpTrack.ZONE_GRAVEL:
                    return 0.020f;
                default:
                    return 0f;
            }
        }
        if (!Float.isNaN(RoadNetwork.bridgeDeckHeight(x, z))) return 0f;
        if (Math.abs(x - RoadNetwork.REST_X) <= RoadNetwork.REST_HALF_X
                && Math.abs(z - RoadNetwork.REST_Z) <= RoadNetwork.REST_HALF_Z) {
            return 0.044f;
        }
        return 0.027f * clamp(RoadNetwork.asphaltBlend(x, z, y), 0f, 1f);
    }

    private void buildCarModel() {
        Mat4.setIdentityM(carModel, 0);
        Mat4.translateM(carModel, 0, carX, carY + visualSurfaceLift(carX, carY, carZ), carZ);
        Mat4.rotateM(carModel, 0, -carYaw * DEG, 0, 1, 0);
        Mat4.rotateM(carModel, 0, carPitch * DEG, 1, 0, 0);
        Mat4.rotateM(carModel, 0, carRoll * DEG, 0, 0, 1);
        Mat4.translateM(carModel, 0, 0f, -1.075f, 0f);
    }

    private void drawDetachedBumpers() {
        int paint = paintColor != 0 ? paintColor : PALETTE[Math.floorMod(paintIndex, PALETTE.length)];
        float r = ((paint >>> 16) & 255) / 255f;
        float g = ((paint >>> 8) & 255) / 255f;
        float b = (paint & 255) / 255f;
        for (int i = 0, j = 0; i < 2;
             i++, j += ReplayBuffer.DETACHED_PART_STRIDE) {
            if (!detachedPartActive[i]) continue;
            float dx = detachedPartPose[j] - carX;
            float dz = detachedPartPose[j + 2] - carZ;
            if (dx * dx + dz * dz > 225f * 225f) continue;
            boolean front = i == 0;
            VehicleCatalog.Entry entry = VehicleCatalog.get(vehicleType);
            float localZ = hasFlexbody[vehicleType]
                    ? (front ? -(entry.bodyFrontZ * 0.92f) : (entry.bodyRearZ * 0.92f))
                    : (VehicleCatalog.styleOf(vehicleType) == VehicleCatalog.STYLE_UTILITY
                    ? (front ? -2.56f : 2.64f) : (front ? -2.50f : 2.50f));
            float localY = VehicleCatalog.styleOf(vehicleType) == VehicleCatalog.STYLE_COUPE ? .34f : .43f;
            Mat4.setIdentityM(model, 0);
            float partLift = visualSurfaceLift(detachedPartPose[j], detachedPartPose[j + 1], detachedPartPose[j + 2]);
            Mat4.translateM(model, 0, detachedPartPose[j],
                    detachedPartPose[j + 1] + partLift, detachedPartPose[j + 2]);
            Mat4.rotateM(model, 0, -detachedPartPose[j + 3] * DEG, 0, 1, 0);
            Mat4.rotateM(model, 0, detachedPartPose[j + 4] * DEG, 1, 0, 0);
            Mat4.rotateM(model, 0, detachedPartPose[j + 5] * DEG, 0, 0, 1);
            Mat4.translateM(model, 0, 0f, -localY, -localZ);
            Mesh bPaint = front ? playerFrontBumperPaint[vehicleType] : playerRearBumperPaint[vehicleType];
            if (bPaint != null) draw(bPaint, model, r, g, b);
            draw(front ? playerFrontBumper[vehicleType] : playerRearBumper[vehicleType],
                    model, 1f, 1f, 1f);
        }
    }

    private void drawDetachedWheels() {
        for (int i = 2, j = 2 * ReplayBuffer.DETACHED_PART_STRIDE;
             i <= Simulation.PART_REAR_RIGHT_WHEEL;
             i++, j += ReplayBuffer.DETACHED_PART_STRIDE) {
            if (!detachedPartActive[i]) continue;
            float dx = detachedPartPose[j] - carX;
            float dz = detachedPartPose[j + 2] - carZ;
            if (dx * dx + dz * dz > 225f * 225f) continue;
            Mat4.setIdentityM(model, 0);
            float partLift = visualSurfaceLift(detachedPartPose[j], detachedPartPose[j + 1], detachedPartPose[j + 2]);
            Mat4.translateM(model, 0, detachedPartPose[j],
                    detachedPartPose[j + 1] + partLift, detachedPartPose[j + 2]);
            Mat4.rotateM(model, 0, -detachedPartPose[j + 3] * DEG, 0, 1, 0);
            Mat4.rotateM(model, 0, detachedPartPose[j + 4] * DEG, 1, 0, 0);
            Mat4.rotateM(model, 0, detachedPartPose[j + 5] * DEG, 0, 0, 1);
            draw(playerWheels[vehicleType], model, 1f, 1f, 1f);
            if (wheelVisualLevel > 0)
                draw(wheelUpgradeTrim[vehicleType][wheelVisualLevel], model, 1f, 1f, 1f);
        }
    }

    private void drawDetachedPanels(float r, float g, float b) {
        for (int region = 0; region < 4; region++) {
            int slot = Simulation.PART_HOOD + region;
            if (!detachedPartActive[slot]) continue;
            int j = slot * ReplayBuffer.DETACHED_PART_STRIDE;
            float dx = detachedPartPose[j] - carX;
            float dz = detachedPartPose[j + 2] - carZ;
            if (dx * dx + dz * dz > 225f * 225f) continue;
            Mat4.setIdentityM(model, 0);
            float partLift = visualSurfaceLift(detachedPartPose[j], detachedPartPose[j + 1], detachedPartPose[j + 2]);
            Mat4.translateM(model, 0, detachedPartPose[j],
                    detachedPartPose[j + 1] + partLift, detachedPartPose[j + 2]);
            Mat4.rotateM(model, 0, -detachedPartPose[j + 3] * DEG, 0, 1, 0);
            Mat4.rotateM(model, 0, detachedPartPose[j + 4] * DEG, 1, 0, 0);
            Mat4.rotateM(model, 0, detachedPartPose[j + 5] * DEG, 0, 0, 1);
            draw(detachedPanels[vehicleType][region], model, r, g, b);
            draw(detachedPanelTrim[vehicleType][region], model, 1f, 1f, 1f);
            Mesh glass = detachedPanelGlass[vehicleType][region];
            if (glass != null && glass.count > 0) {
                gl.glDepthMask(false);
                draw(glass, model, 1f, 1f, 1f);
                gl.glDepthMask(true);
            }
        }
    }

    private void transformCarPoint(float x, float y, float z, float[] output) {
        output[0] = carModel[0] * x + carModel[4] * y + carModel[8] * z + carModel[12];
        output[1] = carModel[1] * x + carModel[5] * y + carModel[9] * z + carModel[13];
        output[2] = carModel[2] * x + carModel[6] * y + carModel[10] * z + carModel[14];
    }

    private void drawTraffic() {
        float visibleRadius = graphics.trafficVisibleRadius();
        float visibleRadiusSquared = visibleRadius * visibleRadius;
        float refX = freeCamActive ? camera[0] : carX;
        float refZ = freeCamActive ? camera[2] : carZ;
        for (TrafficSnapshot npc : traffic) {
            if (!npc.active) continue;
            float dx = npc.x - refX, dz = npc.z - refZ;
            if (dx * dx + dz * dz > visibleRadiusSquared) continue;
            if (!trafficInsideView(npc)) continue;
            Mat4.setIdentityM(model, 0);
            float npcLift = visualSurfaceLift(npc.x, npc.y, npc.z);
            Mat4.translateM(model, 0, npc.x,
                    RoadNetwork.drivingSurfaceHeight(npc.x, npc.z, npc.y) + Math.max(.022f, npcLift + .004f),
                    npc.z);
            Mat4.rotateM(model, 0, -npc.yaw * DEG, 0, 1, 0);
            gl.glDepthMask(false);
            draw(shadow, model, 1f, 1f, 1f);
            gl.glDepthMask(true);

            Mat4.setIdentityM(trafficModel, 0);
            Mat4.translateM(trafficModel, 0, npc.x, npc.y + npcLift, npc.z);
            Mat4.rotateM(trafficModel, 0, -npc.yaw * DEG, 0, 1, 0);
            if (Math.abs(npc.pitch) > 0.001f) Mat4.rotateM(trafficModel, 0, npc.pitch * DEG, 1, 0, 0);
            if (Math.abs(npc.roll) > 0.001f) Mat4.rotateM(trafficModel, 0, -npc.roll * DEG, 0, 0, 1);
            Mat4.translateM(trafficModel, 0, 0f, -1.075f, 0f);
            int npcType = npc.vehicleTypeOverride >= 0
                    ? Math.max(0, Math.min(trafficBodies.length - 1, npc.vehicleTypeOverride))
                    : Math.floorMod(npc.paintIndex, trafficBodies.length);
            int paint = PALETTE[Math.floorMod(npc.paintIndex, PALETTE.length)];
            float weathered = 1f - .12f * clamp(npc.damage, 0f, 1f);
            draw(trafficBodies[npcType], trafficModel,
                    weathered * ((paint >>> 16) & 255) / 255f,
                    weathered * ((paint >>> 8) & 255) / 255f,
                    weathered * (paint & 255) / 255f);
            draw(playerTrim[npcType], trafficModel, 1f, 1f, 1f);
            float trafficBeam = npc.racing ? Math.max(headlightVisualLevel, .85f)
                    : headlightVisualLevel;
            for (int side = 0; side < 2; side++) {
                if (trafficBeam > .01f) {
                    draw(playerLitHeadlights[npcType][side], trafficModel, 1f, 1f, 1f);
                } else {
                    if (playerUnlitHeadlights[npcType][side] != null)
                        draw(playerUnlitHeadlights[npcType][side], trafficModel, 1f, 1f, 1f);
                    if (playerHeadlightDrl[npcType][side] != null)
                        draw(playerHeadlightDrl[npcType][side], trafficModel, 0.92f, 0.96f, 1f);
                }
            }
            if (npc.brakeLight) {
                draw(playerBrakeLights[npcType], trafficModel, 1f, 1f, 1f);
            } else if (headlightVisualLevel > .01f) {
                draw(playerRunningTailLights[npcType], trafficModel, 1f, 1f, 1f);
            } else if (playerUnlitTailLights[npcType] != null) {
                draw(playerUnlitTailLights[npcType], trafficModel, 1f, 1f, 1f);
            }
            if (npc.damage > .23f) draw(trafficScars[npcType], trafficModel, 1f, 1f, 1f);
            if (npc.damage < .83f) {
                draw(playerFrontBumper[npcType], trafficModel, 1f, 1f, 1f);
                draw(playerRearBumper[npcType], trafficModel, 1f, 1f, 1f);
            }
            draw(playerInterior[npcType], trafficModel, 1f, 1f, 1f);
            System.arraycopy(trafficModel, 0, instrumentModel, 0, 16);
            if (hasFlexbody[npcType]) {
                VehicleCatalog.Entry ne = VehicleCatalog.get(npcType);
                Mat4.translateM(instrumentModel, 0, ne.steerX, ne.steerY, ne.steerZ);
                Mat4.rotateM(instrumentModel, 0, -17f, 1, 0, 0);
                Mat4.scaleM(instrumentModel, 0, ne.steerScale, ne.steerScale, ne.steerScale);
                draw(playerSteeringWheels[npcType], instrumentModel, 1f, 1f, 1f);
            } else {
                Mat4.translateM(instrumentModel, 0, -.35f,
                        steeringWheelY(npcType), -.31f);
                Mat4.rotateM(instrumentModel, 0, -17f, 1, 0, 0);
                draw(steeringWheel, instrumentModel, 1f, 1f, 1f);
            }
            gl.glDepthMask(false);
            draw(playerWindows[npcType], trafficModel, 1f, 1f, 1f);
            if (npc.damage > .45f) draw(playerGlassCracks[npcType], trafficModel, 1f, 1f, 1f);
            drawVehicleAdditiveLampGlows(npcType, trafficModel, trafficBeam, headlightVisualLevel,
                    npc.brakeLight, false, false, 1f);
            gl.glDepthMask(true);
            for (int i = 0; i < 4; i++) {
                System.arraycopy(trafficModel, 0, wheelModel, 0, 16);
                float side = (i & 1) == 0 ? -1f : 1f;
                boolean flex = hasFlexbody[npcType];
                float wx = flex ? flexbodyWheelTrackX[npcType] : .88f;
                float wy = flex ? .36f : .39f;
                float wz = flex ? (i < 2 ? flexbodyFrontWheelZ[npcType] : flexbodyRearWheelZ[npcType])
                        : (i < 2 ? -1.47f : 1.43f);
                Mat4.translateM(wheelModel, 0, side * wx, wy, wz);
                if (npc.damage > .55f) Mat4.rotateM(wheelModel, 0,
                        side * (npc.damage - .55f) * 20f, 0, 0, 1);
                if (flex && side > 0f) Mat4.rotateM(wheelModel, 0, 180f, 0, 1, 0);
                // Forward is local -Z, so a rolling tire turns about -X (reversed when rotated 180Y).
                float spinDeg = wheelVisualDegrees(npc.wheelSpin, npcType);
                Mat4.rotateM(wheelModel, 0, (flex && side > 0f) ? -spinDeg : spinDeg, 1, 0, 0);
                draw(playerWheels[npcType], wheelModel, 1f, 1f, 1f);
            }
        }
    }

    /** Lazily creates and updates a per-peer deformed body mesh only when its damage or detached panels change. */
    private Mesh meshForRemotePeer(int slot, RemoteSnapshot peer, int peerType) {
        int panelMask = (peer.detachedMask >>> Simulation.PART_HOOD) & 0x0f;
        if (peer.packedRegionDamage == 0 && panelMask == 0) {
            return trafficBodies[peerType];
        }
        Mesh template = playerBodies[peerType];
        if (template == null || template.rest == null) return trafficBodies[peerType];
        Mesh deformed = remoteDeformedBodies[slot];
        if (deformed == null || remoteDeformedType[slot] != peerType) {
            if (deformed != null) deformed.dispose(gl);
            deformed = Mesh.cloneDynamic(gl, template);
            remoteDeformedBodies[slot] = deformed;
            remoteDeformedType[slot] = peerType;
            remoteDeformedDamage[slot] = -1;
            remoteDeformedPanels[slot] = -1;
        }
        if (remoteDeformedDamage[slot] != peer.packedRegionDamage
                || remoteDeformedPanels[slot] != panelMask) {
            deformed.deformRegions(gl, peer.regionDamage, panelMask);
            remoteDeformedDamage[slot] = peer.packedRegionDamage;
            remoteDeformedPanels[slot] = panelMask;
        }
        return deformed;
    }

    /** Draws active multiplayer peer vehicles with full 3D pose, steer, paint, visible deformation, and detached panels. */
    private void drawRemotePlayers() {
        float visibleRadius = graphics.remotePlayerVisibleRadius();
        float visibleRadiusSquared = visibleRadius * visibleRadius;
        for (int slot = 0; slot < remotes.length; slot++) {
            RemoteSnapshot peer = remotes[slot];
            if (!peer.active) continue;
            float dx = peer.x - carX, dz = peer.z - carZ;
            if (dx * dx + dz * dz > visibleRadiusSquared) continue;

            Mat4.setIdentityM(model, 0);
            float peerLift = visualSurfaceLift(peer.x, peer.y, peer.z);
            Mat4.translateM(model, 0, peer.x,
                    RoadNetwork.drivingSurfaceHeight(peer.x, peer.z, peer.y) + Math.max(.022f, peerLift + .004f),
                    peer.z);
            Mat4.rotateM(model, 0, -peer.yaw * DEG, 0, 1, 0);
            gl.glDepthMask(false);
            draw(shadow, model, 1f, 1f, 1f);
            gl.glDepthMask(true);

            Mat4.setIdentityM(trafficModel, 0);
            Mat4.translateM(trafficModel, 0, peer.x, peer.y + peerLift, peer.z);
            Mat4.rotateM(trafficModel, 0, -peer.yaw * DEG, 0, 1, 0);
            Mat4.rotateM(trafficModel, 0, peer.pitch * DEG, 1, 0, 0);
            Mat4.rotateM(trafficModel, 0, peer.roll * DEG, 0, 0, 1);
            Mat4.translateM(trafficModel, 0, 0f, -1.075f, 0f);

            int peerType = Math.max(0, Math.min(trafficBodies.length - 1, peer.vehicleType));
            int paint = PALETTE[Math.floorMod(peer.paintIndex, PALETTE.length)];
            float weathered = 1f - .14f * clamp(peer.damage, 0f, 1f);
            Mesh peerBody = meshForRemotePeer(slot, peer, peerType);
            draw(peerBody, trafficModel,
                    weathered * ((paint >>> 16) & 255) / 255f,
                    weathered * ((paint >>> 8) & 255) / 255f,
                    weathered * (paint & 255) / 255f);
            int panelMask = (peer.detachedMask >>> Simulation.PART_HOOD) & 0x0f;
            if (panelMask == 0) {
                draw(playerTrim[peerType], trafficModel, 1f, 1f, 1f);
            } else {
                draw(playerTrimFixed[peerType], trafficModel, 1f, 1f, 1f);
                for (int region = 0; region < 4; region++) {
                    if ((panelMask & (1 << region)) == 0)
                        draw(playerPanelTrim[peerType][region], trafficModel, 1f, 1f, 1f);
                }
            }
            float peerLampPower = Math.max(headlightVisualLevel, peer.headlights ? 0.85f : 0f);
            for (int side = 0; side < 2; side++) {
                if (peerLampPower > .01f) {
                    draw(playerLitHeadlights[peerType][side], trafficModel, 1f, 1f, 1f);
                } else {
                    if (playerUnlitHeadlights[peerType][side] != null)
                        draw(playerUnlitHeadlights[peerType][side], trafficModel, 1f, 1f, 1f);
                    if (playerHeadlightDrl[peerType][side] != null)
                        draw(playerHeadlightDrl[peerType][side], trafficModel, 0.92f, 0.96f, 1f);
                }
            }
            if (peer.brakeLight) {
                draw(playerBrakeLights[peerType], trafficModel, 1f, 1f, 1f);
            } else if (peerLampPower > .01f) {
                draw(playerRunningTailLights[peerType], trafficModel, 1f, 1f, 1f);
            } else if (playerUnlitTailLights[peerType] != null) {
                draw(playerUnlitTailLights[peerType], trafficModel, 1f, 1f, 1f);
            }
            boolean peerFlex = hasFlexbody[peerType];
            if (peer.damage > .20f && !peerFlex) draw(trafficScars[peerType], trafficModel, 1f, 1f, 1f);
            if ((peer.detachedMask & (1 << Simulation.PART_FRONT_BUMPER)) == 0 && peer.damage < .88f) {
                if (playerFrontBumperPaint[peerType] != null)
                    draw(playerFrontBumperPaint[peerType], trafficModel,
                            weathered * ((paint >>> 16) & 255) / 255f,
                            weathered * ((paint >>> 8) & 255) / 255f,
                            weathered * (paint & 255) / 255f);
                draw(playerFrontBumper[peerType], trafficModel, 1f, 1f, 1f);
                if (!peerFlex && peer.aeroLevel > 0 && peer.aeroDamage < .88f)
                    draw(aeroFront[peerType][peer.aeroLevel], trafficModel,
                            1f - .42f * peer.aeroDamage, 1f - .42f * peer.aeroDamage,
                            1f - .42f * peer.aeroDamage);
                if (!peerFlex && peer.turboLevel > 0)
                    draw(turboFront[peerType][peer.turboLevel], trafficModel, 1f, 1f, 1f);
            }
            if ((peer.detachedMask & (1 << Simulation.PART_REAR_BUMPER)) == 0 && peer.damage < .88f) {
                if (playerRearBumperPaint[peerType] != null)
                    draw(playerRearBumperPaint[peerType], trafficModel,
                            weathered * ((paint >>> 16) & 255) / 255f,
                            weathered * ((paint >>> 8) & 255) / 255f,
                            weathered * (paint & 255) / 255f);
                draw(playerRearBumper[peerType], trafficModel, 1f, 1f, 1f);
                if (!peerFlex && peer.aeroLevel > 0 && peer.aeroDamage < .88f)
                    draw(aeroRear[peerType][peer.aeroLevel], trafficModel,
                            1f - .42f * peer.aeroDamage, 1f - .42f * peer.aeroDamage,
                            1f - .42f * peer.aeroDamage);
                if (!peerFlex && peer.turboLevel > 0)
                    draw(turboRear[peerType][peer.turboLevel], trafficModel, 1f, 1f, 1f);
            }
            draw(playerInterior[peerType], trafficModel, 1f, 1f, 1f);
            if (peer.structureLevel > 0)
                draw(cabinStructure[peerType][peer.structureLevel], trafficModel, 1f, 1f, 1f);
            System.arraycopy(trafficModel, 0, instrumentModel, 0, 16);
            if (hasFlexbody[peerType]) {
                VehicleCatalog.Entry pe = VehicleCatalog.get(peerType);
                Mat4.translateM(instrumentModel, 0, pe.steerX, pe.steerY, pe.steerZ);
                Mat4.rotateM(instrumentModel, 0, -17f, 1, 0, 0);
                Mat4.rotateM(instrumentModel, 0, -peer.steer * DEG * 2.5f, 0, 0, 1);
                Mat4.scaleM(instrumentModel, 0, pe.steerScale, pe.steerScale, pe.steerScale);
                draw(playerSteeringWheels[peerType], instrumentModel, 1f, 1f, 1f);
            } else {
                Mat4.translateM(instrumentModel, 0, -.35f, steeringWheelY(peerType), -.31f);
                Mat4.rotateM(instrumentModel, 0, -17f, 1, 0, 0);
                draw(steeringWheel, instrumentModel, 1f, 1f, 1f);
            }
            gl.glDepthMask(false);
            if (panelMask == 0) {
                draw(playerWindows[peerType], trafficModel, 1f, 1f, 1f);
            } else {
                draw(playerWindowFixed[peerType], trafficModel, 1f, 1f, 1f);
                for (int region = 0; region < 4; region++) {
                    if ((panelMask & (1 << region)) == 0)
                        draw(playerDoorGlass[peerType][region], trafficModel, 1f, 1f, 1f);
                }
            }
            if (peer.damage > .42f) draw(playerGlassCracks[peerType], trafficModel, 1f, 1f, 1f);
            drawVehicleAdditiveLampGlows(peerType, trafficModel, peerLampPower, peerLampPower,
                    peer.brakeLight, false, false, 1f);
            gl.glDepthMask(true);

            for (int i = 0; i < 4; i++) {
                if ((peer.detachedMask & (1 << (Simulation.PART_FRONT_LEFT_WHEEL + i))) != 0) continue;
                System.arraycopy(trafficModel, 0, wheelModel, 0, 16);
                float side = (i & 1) == 0 ? -1f : 1f;
                boolean flex = hasFlexbody[peerType];
                float baseTrack = flex ? flexbodyWheelTrackX[peerType] : .88f;
                float offsetM = (i < 2 ? peer.frontWheelOffsetMm : peer.rearWheelOffsetMm) * 0.001f;
                float wx = Math.max(0.45f, baseTrack + offsetM);
                float rideM = (i < 2 ? peer.frontRideHeightMm : peer.rearRideHeightMm) * 0.001f;
                float wy = clamp((flex ? .36f : .39f) - rideM, 0.20f, 0.56f);
                float wz = flex ? (i < 2 ? flexbodyFrontWheelZ[peerType] : flexbodyRearWheelZ[peerType])
                        : (i < 2 ? -1.47f : 1.43f);
                Mat4.translateM(wheelModel, 0, side * wx, wy, wz);
                if (i < 2) Mat4.rotateM(wheelModel, 0, -peer.steer * DEG, 0, 1, 0);
                if (peer.damage > .55f) Mat4.rotateM(wheelModel, 0,
                        side * (peer.damage - .55f) * 20f, 0, 0, 1);
                if (flex && side > 0f) Mat4.rotateM(wheelModel, 0, 180f, 0, 1, 0);
                float spinDeg = wheelVisualDegrees(peer.wheelSpin, peerType);
                Mat4.rotateM(wheelModel, 0, (flex && side > 0f) ? -spinDeg : spinDeg, 1, 0, 0);
                draw(playerWheels[peerType], wheelModel, 1f, 1f, 1f);
                if (!flex && peer.wheelVisualLevel > 0)
                    draw(wheelUpgradeTrim[peerType][peer.wheelVisualLevel], wheelModel, 1f, 1f, 1f);
            }
        }
    }

    /** Conservative clip-space test for a complete car, including wheels and shadow. */
    private boolean trafficInsideView(TrafficSnapshot car) {
        float x = car.x, y = car.y + .45f, z = car.z;
        float clipX = viewProjection[0] * x + viewProjection[4] * y
                + viewProjection[8] * z + viewProjection[12];
        float clipY = viewProjection[1] * x + viewProjection[5] * y
                + viewProjection[9] * z + viewProjection[13];
        float clipW = viewProjection[3] * x + viewProjection[7] * y
                + viewProjection[11] * z + viewProjection[15];
        float edge = clipW + 7f;
        return clipW > -5f && edge >= 0f
                && clipX >= -edge && clipX <= edge
                && clipY >= -edge && clipY <= edge;
    }

    private void drawPlayerInstruments() {
        boolean flex = hasFlexbody[vehicleType];
        VehicleCatalog.Entry entry = VehicleCatalog.get(vehicleType);
        System.arraycopy(carModel, 0, instrumentModel, 0, 16);
        if (flex) {
            Mat4.translateM(instrumentModel, 0, entry.steerX, entry.steerY, entry.steerZ);
            Mat4.rotateM(instrumentModel, 0, -17f, 1, 0, 0);
            Mat4.rotateM(instrumentModel, 0, -visualSteer * DEG * 2.5f, 0, 0, 1);
            Mat4.scaleM(instrumentModel, 0, entry.steerScale, entry.steerScale, entry.steerScale);
            draw(playerSteeringWheels[vehicleType], instrumentModel, 1f, 1f, 1f);
        } else {
            Mat4.translateM(instrumentModel, 0, -.35f,
                    steeringWheelY(vehicleType), -.31f);
            Mat4.rotateM(instrumentModel, 0, -17f, 1, 0, 0);
            Mat4.rotateM(instrumentModel, 0, -visualSteer * DEG * 2.5f, 0, 0, 1);
            Mat4.scaleM(instrumentModel, 0, .90f, .90f, .90f);
            draw(steeringWheel, instrumentModel, 1f, 1f, 1f);
        }
        if (freeCamActive || cameraMode != 2) return;
        float gaugeLight = ignitionOn
                ? Math.max(weatherLight,
                mix(0.96f, 1.18f, clamp((.50f - weatherLight) / .17f, 0f, 1f)))
                : weatherLight * 0.62f;
        if (flex) {
            float gs = entry.gaugeScale;
            System.arraycopy(carModel, 0, instrumentModel, 0, 16);
            Mat4.translateM(instrumentModel, 0, entry.gaugeX, entry.gaugeY, entry.gaugeZ);
            Mat4.scaleM(instrumentModel, 0, gs, gs, gs);
            draw(playerFlexGaugeCluster[vehicleType], instrumentModel, 1f, 1f, 1f);
            if (ignitionOn) {
                gl.glUniform1f(uLight, Math.max(weatherLight, 1.15f));
                draw(playerFlexGaugeBacklight[vehicleType], instrumentModel, 1f, 1f, 1f);
            }
            gl.glUniform1f(uLight, gaugeLight);
            // Left Speedometer needle (center -0.095, radius 0.056 -> needle scale 0.58)
            System.arraycopy(carModel, 0, instrumentModel, 0, 16);
            Mat4.translateM(instrumentModel, 0, entry.gaugeX - 0.095f * gs, entry.gaugeY, entry.gaugeZ + 0.005f * gs);
            Mat4.scaleM(instrumentModel, 0, gs * 0.58f, gs * 0.58f, gs);
            Mat4.rotateM(instrumentModel, 0, gaugeNeedleAngle(Math.abs(speed), 320f), 0, 0, 1);
            draw(gaugeNeedle, instrumentModel, 1f, 1f, 1f);
            // Right Tachometer needle (center +0.095, radius 0.056 -> needle scale 0.58)
            System.arraycopy(carModel, 0, instrumentModel, 0, 16);
            Mat4.translateM(instrumentModel, 0, entry.gaugeX + 0.095f * gs, entry.gaugeY, entry.gaugeZ + 0.005f * gs);
            Mat4.scaleM(instrumentModel, 0, gs * 0.58f, gs * 0.58f, gs);
            Mat4.rotateM(instrumentModel, 0, gaugeNeedleAngle(rpm, tachometerLimit(vehicleType)), 0, 0, 1);
            draw(gaugeNeedle, instrumentModel, 1f, 1f, 1f);
            if (ignitionOn) {
                int shownSpeed = Math.min(999, Math.round(Math.abs(speed)));
                int digits = shownSpeed >= 100 ? 3 : shownSpeed >= 10 ? 2 : 1;
                gl.glUniform1f(uLight, Math.max(weatherLight, 1.25f));
                for (int place = 0; place < digits; place++) {
                    int divisor = place == 0 && digits == 3 ? 100
                            : place == digits - 1 ? 1 : 10;
                    int digit = shownSpeed / divisor % 10;
                    System.arraycopy(carModel, 0, instrumentModel, 0, 16);
                    Mat4.translateM(instrumentModel, 0,
                            entry.gaugeX + (place - (digits - 1) * .5f) * 0.0115f * gs,
                            entry.gaugeY - 0.025f * gs, entry.gaugeZ + 0.006f * gs);
                    Mat4.scaleM(instrumentModel, 0, gs * 0.72f, gs * 0.72f, gs);
                    draw(gaugeDigits[digit], instrumentModel, 1f, 1f, 1f);
                }
                // Central GEAR indicator
                System.arraycopy(carModel, 0, instrumentModel, 0, 16);
                Mat4.translateM(instrumentModel, 0, entry.gaugeX, entry.gaugeY + 0.022f * gs, entry.gaugeZ + 0.006f * gs);
                Mat4.scaleM(instrumentModel, 0, gs * 1.05f, gs * 1.05f, gs);
                draw(gear < 0 ? gaugeReverse : gear == 0 ? gaugeNeutral
                        : gaugeDigits[Math.min(gear, 9)], instrumentModel, 1f, 1f, 1f);
                // Ignition / engine status lamp
                System.arraycopy(carModel, 0, instrumentModel, 0, 16);
                Mat4.translateM(instrumentModel, 0, entry.gaugeX, entry.gaugeY - 0.003f * gs, entry.gaugeZ + 0.006f * gs);
                Mat4.scaleM(instrumentModel, 0, gs * 0.75f, gs * 0.75f, gs);
                gl.glUniform1f(uLight, Math.max(weatherLight, 1.38f));
                draw(engineRunning ? ignitionLampOn : ignitionLampWarn, instrumentModel, 1f, 1f, 1f);
            }
            gl.glUniform1f(uLight, weatherLight);
            return;
        }
        gl.glUniform1f(uLight, gaugeLight);
        float gaugeY = 1.265f - dashboardDrop(vehicleType);
        System.arraycopy(carModel, 0, instrumentModel, 0, 16);
        Mat4.translateM(instrumentModel, 0, -.49f, gaugeY, -.451f);
        Mat4.rotateM(instrumentModel, 0,
                gaugeNeedleAngle(Math.abs(speed), 320f), 0, 0, 1);
        draw(gaugeNeedle, instrumentModel, 1f, 1f, 1f);
        System.arraycopy(carModel, 0, instrumentModel, 0, 16);
        Mat4.translateM(instrumentModel, 0, -.255f, gaugeY, -.451f);
        Mat4.rotateM(instrumentModel, 0,
                gaugeNeedleAngle(rpm, tachometerLimit(vehicleType)),
                0, 0, 1);
        draw(gaugeNeedle, instrumentModel, 1f, 1f, 1f);
        if (ignitionOn) {
            int shownSpeed = Math.min(999, Math.round(Math.abs(speed)));
            int digits = shownSpeed >= 100 ? 3 : shownSpeed >= 10 ? 2 : 1;
            for (int place = 0; place < digits; place++) {
                int divisor = place == 0 && digits == 3 ? 100
                        : place == digits - 1 ? 1 : 10;
                int digit = shownSpeed / divisor % 10;
                System.arraycopy(carModel, 0, instrumentModel, 0, 16);
                Mat4.translateM(instrumentModel, 0,
                        -.49f + (place - (digits - 1) * .5f) * .0165f,
                        gaugeY - .035f, -.443f);
                draw(gaugeDigits[digit], instrumentModel, 1f, 1f, 1f);
            }
            System.arraycopy(carModel, 0, instrumentModel, 0, 16);
            Mat4.translateM(instrumentModel, 0, -.3725f, gaugeY + .056f, -.440f);
            Mat4.scaleM(instrumentModel, 0, 1.30f, 1.30f, 1f);
            gl.glUniform1f(uLight, Math.max(weatherLight, 1.05f));
            draw(gear < 0 ? gaugeReverse : gear == 0 ? gaugeNeutral
                    : gaugeDigits[Math.min(gear, 9)], instrumentModel, 1f, 1f, 1f);
            // Illuminated cockpit ignition/engine status lamp right below the GEAR LCD.
            System.arraycopy(carModel, 0, instrumentModel, 0, 16);
            Mat4.translateM(instrumentModel, 0, -.3725f, gaugeY + .026f, -.442f);
            gl.glUniform1f(uLight, Math.max(weatherLight, 1.35f));
            draw(engineRunning ? ignitionLampOn : ignitionLampWarn,
                    instrumentModel, 1f, 1f, 1f);
        }
        gl.glUniform1f(uLight, weatherLight);
    }

    /** Driver-facing +Z dials advance clockwise from lower left to lower right. */
    static float gaugeNeedleAngle(float value, float fullScale) {
        return 120f - clamp(value / fullScale, 0f, 1f) * 240f;
    }

    /** Each engine's redline plus the ECU upgrade range keeps the needle in scale. */
    private static float tachometerLimit(int type) {
        switch (VehicleCatalog.clampId(type)) {
            case 1: return 6700f;
            case 2: return 8100f;
            case 3: return 7100f;
            case 4: return 7900f;
            case 5: return 8900f;
            default: return 7700f;
        }
    }

    private static float tachometerRedline(int type) {
        switch (VehicleCatalog.clampId(type)) {
            case 1: return 6200f;
            case 2: return 7600f;
            case 3: return 6600f;
            case 4: return 7400f;
            case 5: return 8400f;
            default: return 7200f;
        }
    }

    private float playerWheelTrackX(int wheel) {
        boolean flex = hasFlexbody[vehicleType];
        float base = flex ? flexbodyWheelTrackX[vehicleType] : .88f;
        float offsetM = (wheel < 2 ? frontWheelOffsetMm : rearWheelOffsetMm) * 0.001f;
        return Math.max(0.45f, base + offsetM);
    }

    private void drawWheel(int i) {
        if (detachedPartActive[i + 2]) return;
        System.arraycopy(carModel, 0, wheelModel, 0, 16);
        float side = (i & 1) == 0 ? -1f : 1f;
        boolean flex = hasFlexbody[vehicleType];
        float wx = playerWheelTrackX(i);
        float wz = flex ? (i < 2 ? flexbodyFrontWheelZ[vehicleType] : flexbodyRearWheelZ[vehicleType])
                : (i < 2 ? -1.47f : 1.43f);
        float compression = clamp(suspension[i], 0f, 1f);
        float wheelLocalY = flex
                ? Math.min(0.705f, 0.125f + 0.58f * compression)
                : Math.min(0.775f, 0.195f + 0.58f * compression);
        Mat4.translateM(wheelModel, 0, side * wx, wheelLocalY, wz);
        if (i < 2) Mat4.rotateM(wheelModel, 0, -visualSteer * DEG, 0, 1, 0);
        // A bent hub visibly leans and wobbles after suspension or wheel damage.
        Mat4.rotateM(wheelModel, 0, side * wheelDamage[i] * 15f, 0, 0, 1);
        if (flex && side > 0f) Mat4.rotateM(wheelModel, 0, 180f, 0, 1, 0);
        float spinDeg = wheelVisualDegrees(wheelSpin[i], vehicleType);
        Mat4.rotateM(wheelModel, 0, (flex && side > 0f) ? -spinDeg : spinDeg, 1, 0, 0);
        draw(playerWheels[vehicleType], wheelModel, 1f, 1f, 1f);
        if (!flex && wheelVisualLevel > 0)
            draw(wheelUpgradeTrim[vehicleType][wheelVisualLevel], wheelModel, 1f, 1f, 1f);
    }

    /** The rendered tire radii differ by body; the contact model uses 0.36 m. */
    private float wheelVisualDegrees(float physicsRadians, int type) {
        if (type >= 0 && type < hasFlexbody.length && hasFlexbody[type]) {
            return -physicsRadians * DEG;
        }
        int style = VehicleCatalog.styleOf(type);
        float visibleRadius = style == 1 ? .435f : style == 2 ? .405f : .41f;
        // Forward is local -Z, so a rolling tire rotates about local -X.
        return -physicsRadians * DEG * (.36f / visibleRadius);
    }

    private void draw(Mesh mesh, float[] modelMatrix, float tintR, float tintG, float tintB) {
        if (mesh == null || mesh.count == 0) return;
        Mat4.multiplyMM(mvp, 0, viewProjection, 0, modelMatrix, 0);
        gl.glUniformMatrix4fv(uMvp, mvp);
        gl.glUniformMatrix4fv(uModel, modelMatrix);
        gl.glUniform3f(uTint, tintR, tintG, tintB);
        gl.glBindVertexArray(mesh.vao);
        gl.glDrawArrays(GlApi.GL_TRIANGLES, 0, mesh.count);
        gl.glBindVertexArray(0);
    }

    /** Rejects a tile only when its entire padded world-space box is outside a clip plane. */
    private boolean terrainTileVisible(int tileX, int tileZ) {
        float x = tileX * TERRAIN_TILE_SIZE;
        float z = tileZ * TERRAIN_TILE_SIZE;
        float[] p = viewProjection;
        return !outsideTerrainPlane(p[3] + p[0], p[7] + p[4],
                p[11] + p[8], p[15] + p[12], x, z)
                && !outsideTerrainPlane(p[3] - p[0], p[7] - p[4],
                p[11] - p[8], p[15] - p[12], x, z)
                && !outsideTerrainPlane(p[3] + p[1], p[7] + p[5],
                p[11] + p[9], p[15] + p[13], x, z)
                && !outsideTerrainPlane(p[3] - p[1], p[7] - p[5],
                p[11] - p[9], p[15] - p[13], x, z)
                && !outsideTerrainPlane(p[3] + p[2], p[7] + p[6],
                p[11] + p[10], p[15] + p[14], x, z)
                && !outsideTerrainPlane(p[3] - p[2], p[7] - p[6],
                p[11] - p[10], p[15] - p[14], x, z);
    }

    private static boolean outsideTerrainPlane(float a, float b, float c, float d,
                                               float x, float z) {
        // Tiles extend 48 m from centre. Nürburgring GP spans -35..+60 m vertically.
        float yHalf = RoadNetwork.isCircuitMap() ? 58f : 16f;
        float radius = 50f * (Math.abs(a) + Math.abs(c)) + yHalf * Math.abs(b);
        return a * x + b * 12f + c * z + d < -radius;
    }

    private void drawCityChunks(float[] identityModel, float refX, float refZ,
                                float maxDistance) {
        for (int i = 0; i < cityChunks.length; i++) {
            Mesh chunk = cityChunks[i];
            if (chunk == null || chunk.count <= 0) continue;
            float[] box = cityChunkBounds[i];
            float dx = Math.max(0f, Math.abs(refX - box[0]) - box[3]);
            float dz = Math.max(0f, Math.abs(refZ - box[2]) - box[5]);
            if (dx * dx + dz * dz > maxDistance * maxDistance) continue;
            if (!boxVisible(box[0], box[1], box[2], box[3], box[4], box[5])) continue;
            draw(chunk, identityModel, 1f, 1f, 1f);
        }
    }

    private boolean boxVisible(float cx, float cy, float cz,
                               float rx, float ry, float rz) {
        float[] p = viewProjection;
        return !outsideBoxPlane(p[3] + p[0], p[7] + p[4], p[11] + p[8], p[15] + p[12],
                cx, cy, cz, rx, ry, rz)
                && !outsideBoxPlane(p[3] - p[0], p[7] - p[4], p[11] - p[8], p[15] - p[12],
                cx, cy, cz, rx, ry, rz)
                && !outsideBoxPlane(p[3] + p[1], p[7] + p[5], p[11] + p[9], p[15] + p[13],
                cx, cy, cz, rx, ry, rz)
                && !outsideBoxPlane(p[3] - p[1], p[7] - p[5], p[11] - p[9], p[15] - p[13],
                cx, cy, cz, rx, ry, rz)
                && !outsideBoxPlane(p[3] + p[2], p[7] + p[6], p[11] + p[10], p[15] + p[14],
                cx, cy, cz, rx, ry, rz)
                && !outsideBoxPlane(p[3] - p[2], p[7] - p[6], p[11] - p[10], p[15] - p[14],
                cx, cy, cz, rx, ry, rz);
    }

    private static boolean outsideBoxPlane(float a, float b, float c, float d,
                                           float cx, float cy, float cz,
                                           float rx, float ry, float rz) {
        float radius = rx * Math.abs(a) + ry * Math.abs(b) + rz * Math.abs(c);
        return a * cx + b * cy + c * cz + d < -radius;
    }

    private void clearEffects() {
        skidCursor = particleCursor = sprayCursor = 0;
        effectTime = 0f;
        previousEffectCarValid = false;
        smoothCarVelValid = false;
        smoothCarVx = smoothCarVz = 0f;
        trafficSprayAcc = 0f;
        pendingEffectImpact = null;
        lastEffectDamageEvent = null;
        for (int i = 0; i < 4; i++) {
            wheelPreviousValid[i] = false;
            smokeAccumulator[i] = 0f;
            sprayMistAcc[i] = 0f;
            sprayDropAcc[i] = 0f;
        }
        for (SkidSegment skid : skidSegments) skid.born = -1000f;
        for (Particle particle : particles) particle.life = 0f;
        for (SprayParticle spray : sprayParticles) spray.life = 0f;
    }

    private float effectRandom() {
        effectRandom ^= effectRandom << 13;
        effectRandom ^= effectRandom >>> 17;
        effectRandom ^= effectRandom << 5;
        return (effectRandom & 0x00FFFFFF) * (1f / 16777216f);
    }

    private Particle nextParticle() {
        Particle particle = particles[particleCursor];
        particleCursor = (particleCursor + 1) % particles.length;
        return particle;
    }

    private SprayParticle nextSprayParticle() {
        SprayParticle spray = sprayParticles[sprayCursor];
        sprayCursor = (sprayCursor + 1) % sprayParticles.length;
        return spray;
    }

    private void spawnTireParticle(float x, float groundY, float z,
                                   float carVx, float carVz,
                                   float rearX, float rearZ,
                                   boolean onPavement, float slip, float wetness) {
        Particle p = nextParticle();
        float wetFactor = onPavement
                ? clamp((wetness - 0.12f) / 0.65f, 0f, 1f)
                : clamp((wetness - 0.22f) / 0.65f, 0f, 1f);
        p.type = onPavement ? (wetFactor > 0.45f ? 8 : 0) : (wetFactor > 0.35f ? 9 : 1);
        float rearOffset = 0.12f + effectRandom() * 0.18f;
        p.x = x + rearX * rearOffset + (effectRandom() - 0.5f) * 0.22f;
        p.y = groundY + 0.08f + effectRandom() * 0.06f;
        p.z = z + rearZ * rearOffset + (effectRandom() - 0.5f) * 0.22f;
        float speedSq = carVx * carVx + carVz * carVz;
        float spinFling = speedSq < 9f ? (0.85f + 1.45f * slip) : (0.25f + 0.55f * slip);
        float spread = onPavement ? (0.85f + 0.75f * slip) : (1.35f + 0.90f * slip);
        p.vx = carVx * 0.20f + rearX * spinFling + (effectRandom() - 0.5f) * spread;
        p.vy = (onPavement ? 0.26f : 0.38f) + slip * 0.42f + effectRandom() * 0.38f;
        p.vz = carVz * 0.20f + rearZ * spinFling + (effectRandom() - 0.5f) * spread;
        p.maxLife = (onPavement ? (0.95f + 0.40f * slip) : (1.20f + 0.45f * slip))
                * (0.85f + effectRandom() * 0.30f);
        p.life = p.maxLife;
        p.size = (0.19f + slip * 0.20f) * (0.84f + effectRandom() * 0.32f);
        p.intensity = onPavement
                ? clamp((slip - 0.12f) / 0.88f, 0.08f, 1f) * (1f - 0.32f * wetFactor)
                : clamp(slip, 0.15f, 1f);
        p.bounces = 0;
    }

    private void spawnCrashParticles(Impact impact) {
        transformCarPoint(impact.x,impact.y+1.075f,impact.z,effectImpactWorld);
        int sparkCount = Math.min(18,8+(int)(impact.depth*20f));
        for(int i=0;i<sparkCount+5;i++) {
            Particle p=nextParticle();
            p.type=i<sparkCount?2:3;
            p.x=effectImpactWorld[0];
            p.y=effectImpactWorld[1];
            p.z=effectImpactWorld[2];
            float spread=p.type==2?7f:3.8f;
            p.vx=(effectRandom()-.5f)*spread;
            p.vy=1.4f+effectRandom()*(p.type==2?4.8f:2.8f);
            p.vz=(effectRandom()-.5f)*spread;
            p.maxLife=p.type==2?.32f+effectRandom()*.45f:1.1f+effectRandom()*.75f;
            p.life=p.maxLife;
            p.size=p.type==2?.035f+effectRandom()*.025f:.045f+effectRandom()*.055f;
            p.bounces=p.type==3?1:0;
        }
    }

    private void spawnExhaustBackfireParticles(float intensity) {
        // Local +Z is rearward along the car's tailpipe axis
        float backX = carModel[8], backY = carModel[9], backZ = carModel[10];
        float carSpeedMps = speed / 3.6f;
        float carVx = -backX * carSpeedMps, carVy = -backY * carSpeedMps, carVz = -backZ * carSpeedMps;
        boolean flex = hasFlexbody[vehicleType];
        float[][] flexTips = flex ? VehicleCatalog.get(vehicleType).exhaustTips : null;
        int pipeCount;
        float tail = 0f, tipY = 0f, spread = 0f;
        if (flexTips != null && flexTips.length > 0) {
            pipeCount = flexTips.length;
        } else {
            tail = (vehicleType == 1 ? 2.72f : vehicleType == 2 ? 2.57f : 2.55f)
                    + 0.068f + 0.008f * turboLevel;
            tipY = vehicleType == 1 ? 0.35f : vehicleType == 2 ? 0.27f : 0.34f;
            spread = vehicleType == 1 ? 0.56f : vehicleType == 2 ? 0.56f : 0.52f;
            boolean dualPipes = vehicleType == 2 || turboLevel >= 1;
            pipeCount = turboLevel >= 4 ? 4 : (dualPipes ? 2 : 1);
        }
        // Keep tight quad/clustered tips crisp and distinct instead of merging into one wide blob
        float tipSizeFactor = pipeCount >= 4 ? 0.72f : (pipeCount == 2 && vehicleType == 0) ? 0.76f : 1.0f;
        for (int pipe = 0; pipe < pipeCount; pipe++) {
            float localX, localY, localZ;
            if (flexTips != null && flexTips.length > 0) {
                localX = flexTips[pipe][0];
                localY = flexTips[pipe][1];
                localZ = flexTips[pipe][2];
            } else {
                if (pipeCount == 1) localX = spread;
                else if (pipe == 0) localX = -spread;
                else if (pipe == 1) localX = spread;
                else if (pipe == 2) localX = -(spread - 0.17f);
                else localX = spread - 0.17f;
                localY = tipY;
                localZ = tail;
            }

            transformCarPoint(localX, localY, localZ, exhaustTipWorld);
            float scale = (0.72f + 0.75f * intensity) * tipSizeFactor;

            // Blue-white hot inner core right at the tailpipe mouth
            Particle core = nextParticle();
            core.type = 4;
            core.x = exhaustTipWorld[0];
            core.y = exhaustTipWorld[1];
            core.z = exhaustTipWorld[2];
            float coreJet = 5.5f + 4.0f * intensity + effectRandom() * 2.0f;
            core.vx = carVx + backX * coreJet + (effectRandom() - 0.5f) * 0.45f;
            core.vy = carVy + backY * coreJet + (effectRandom() - 0.5f) * 0.35f;
            core.vz = carVz + backZ * coreJet + (effectRandom() - 0.5f) * 0.45f;
            core.maxLife = 0.055f + 0.030f * intensity;
            core.life = core.maxLife;
            core.size = (0.068f + 0.032f * effectRandom()) * scale;

            // Bright orange-gold outer flame plume shooting rearward
            for (int f = 0; f < 2; f++) {
                Particle flame = nextParticle();
                flame.type = 5;
                float offset = 0.05f + 0.08f * f;
                flame.x = exhaustTipWorld[0] + backX * offset;
                flame.y = exhaustTipWorld[1] + backY * offset;
                flame.z = exhaustTipWorld[2] + backZ * offset;
                float jet = 8.5f + 7.5f * intensity + f * 3.0f + effectRandom() * 2.5f;
                flame.vx = carVx + backX * jet + (effectRandom() - 0.5f) * 0.75f;
                flame.vy = carVy + backY * jet + 0.15f + (effectRandom() - 0.5f) * 0.55f;
                flame.vz = carVz + backZ * jet + (effectRandom() - 0.5f) * 0.75f;
                flame.maxLife = 0.075f + 0.048f * intensity + f * 0.018f;
                flame.life = flame.maxLife;
                flame.size = (0.088f + 0.045f * effectRandom()) * scale;
            }

            // Fiery exhaust spark embers on louder bangs
            if (intensity >= 0.65f) {
                int sparks = intensity >= 0.85f ? 3 : 2;
                for (int s = 0; s < sparks; s++) {
                    Particle sp = nextParticle();
                    sp.type = 2;
                    sp.x = exhaustTipWorld[0];
                    sp.y = exhaustTipWorld[1];
                    sp.z = exhaustTipWorld[2];
                    float jet = 11f + 9f * effectRandom();
                    sp.vx = carVx + backX * jet + (effectRandom() - 0.5f) * 2.4f;
                    sp.vy = carVy + backY * jet + 0.5f + effectRandom() * 1.4f;
                    sp.vz = carVz + backZ * jet + (effectRandom() - 0.5f) * 2.4f;
                    sp.maxLife = 0.16f + 0.18f * effectRandom();
                    sp.life = sp.maxLife;
                    sp.size = 0.024f + 0.016f * effectRandom();
                    sp.bounces = 0;
                }
            }
        }
    }

    private void updateEffects(float dt) {
        effectTime += dt;
        if(pendingEffectImpact!=null) {
            spawnCrashParticles(pendingEffectImpact);
            pendingEffectImpact=null;
        }
        if (pendingAfterfireIntensity > 0f) {
            spawnExhaustBackfireParticles(pendingAfterfireIntensity);
            pendingAfterfireIntensity = 0f;
        }
        if (previousEffectCarValid) {
            float dx = carX - previousEffectCarX, dz = carZ - previousEffectCarZ;
            if (dx * dx + dz * dz > 625f) {
                for (int i = 0; i < 4; i++) wheelPreviousValid[i] = false;
                smoothCarVelValid = false;
                for (SprayParticle s : sprayParticles) s.life = 0f;
            } else {
                float invDt = dt > 0.002f ? 1f / dt : 60f;
                float rawVx = clamp(dx * invDt, -130f, 130f);
                float rawVz = clamp(dz * invDt, -130f, 130f);
                float blend = smoothCarVelValid ? clamp(1f - (float) Math.exp(-dt * 20f), 0f, 1f) : 1f;
                smoothCarVx += (rawVx - smoothCarVx) * blend;
                smoothCarVz += (rawVz - smoothCarVz) * blend;
                smoothCarVelValid = true;
            }
        }
        if (!smoothCarVelValid) {
            float speedMps = speed * (1f / 3.6f);
            smoothCarVx = -carModel[8] * speedMps;
            smoothCarVz = -carModel[10] * speedMps;
        }
        previousEffectCarX = carX;
        previousEffectCarZ = carZ;
        previousEffectCarValid = true;
        for (Particle p : particles) {
            if (p.life <= 0f) continue;
            p.life -= dt;
            if (p.life <= 0f) continue;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.z += p.vz * dt;
            if (p.type == 2 || p.type == 3) {
                p.vy -= 9.8f * dt;
                float ground = RoadNetwork.drivingSurfaceHeight(p.x, p.z, p.y) + .045f;
                if (p.y < ground) {
                    if (p.type == 3 && p.bounces > 0) {
                        p.y = ground;
                        p.vy = Math.abs(p.vy) * .28f;
                        p.vx *= .63f;
                        p.vz *= .63f;
                        p.bounces--;
                    } else p.life = 0f;
                }
            } else if (p.type == 6 || p.type == 7) {
                p.vy += 0.85f * dt;
                float drag = Math.max(0f, 1f - 0.65f * dt);
                p.vx *= drag;
                p.vz *= drag;
            } else if (p.type == 4 || p.type == 5) {
                float drag = Math.max(0f, 1f - 3.2f * dt);
                p.vx *= drag;
                p.vz *= drag;
            } else if (p.type == 0 || p.type == 8) {
                p.vy = Math.min(1.65f, p.vy + 0.24f * dt);
                float drag = Math.max(0f, 1f - 1.25f * dt);
                p.vx *= drag;
                p.vz *= drag;
            } else {
                p.vy = Math.max(-0.6f, p.vy - 0.22f * dt);
                float drag = Math.max(0f, 1f - 1.10f * dt);
                p.vx *= drag;
                p.vz *= drag;
            }
        }
        updateRemotePeerEffects(dt);
        float absoluteSpeed = Math.abs(speed);
        float backX = carModel[8], backZ = carModel[10];
        float backLen = (float) Math.sqrt(backX * backX + backZ * backZ) + 1e-5f;
        float rearDirX = backX / backLen, rearDirZ = backZ / backLen;
        for (int i = 0; i < 4; i++) {
            if (detachedPartActive[i + 2]) {
                wheelPreviousValid[i] = false;
                smokeAccumulator[i] = 0f;
                continue;
            }
            float side = (i & 1) == 0 ? -1f : 1f;
            float localX = side * playerWheelTrackX(i);
            float localZ = hasFlexbody[vehicleType]
                    ? (i < 2 ? flexbodyFrontWheelZ[vehicleType] : flexbodyRearWheelZ[vehicleType])
                    : (i < 2 ? -1.47f : 1.43f);
            float comp = clamp(suspension[i], 0f, 1f);
            float localY = hasFlexbody[vehicleType]
                    ? Math.min(0.50f, 0.125f + 0.58f * comp)
                    : Math.min(0.57f, 0.195f + 0.58f * comp);
            float wx = carModel[0] * localX + carModel[4] * localY
                    + carModel[8] * localZ + carModel[12];
            float wz = carModel[2] * localX + carModel[6] * localY
                    + carModel[10] * localZ + carModel[14];
            float severity = clamp(tireSlip[i], 0f, 1f);
            float asphalt = RoadNetwork.asphaltBlend(wx, wz, carY);
            boolean onPavement = asphalt > .52f;
            float groundY = RoadNetwork.drivingSurfaceHeight(wx, wz, carY);
            if (wheelPreviousValid[i]) {
                float dx = wx - wheelPreviousX[i], dz = wz - wheelPreviousZ[i];
                float travel2 = dx * dx + dz * dz;
                if (severity > .30f && absoluteSpeed > 7f && travel2 > .018f && travel2 < 16f) {
                    SkidSegment mark = skidSegments[skidCursor];
                    skidCursor = (skidCursor + 1) % skidSegments.length;
                    mark.x0 = wheelPreviousX[i]; mark.z0 = wheelPreviousZ[i];
                    mark.x1 = wx; mark.z1 = wz;
                    mark.y0 = wheelPreviousGroundY[i] + .054f;
                    mark.y1 = groundY + .054f;
                    mark.born = effectTime;
                    mark.pavement = onPavement;
                    wheelPreviousX[i] = wx; wheelPreviousZ[i] = wz;
                    wheelPreviousGroundY[i] = groundY;
                } else if (severity <= .30f || travel2 >= 16f) {
                    wheelPreviousX[i] = wx; wheelPreviousZ[i] = wz;
                    wheelPreviousGroundY[i] = groundY;
                }
            } else {
                wheelPreviousX[i] = wx; wheelPreviousZ[i] = wz;
                wheelPreviousGroundY[i] = groundY;
                wheelPreviousValid[i] = true;
            }
            float wetness = onPavement ? asphaltWetness : Math.max(gravelWetness, grassWetness);
            float emissionSeverity = onPavement ? severity :
                    Math.max(severity, clamp((absoluteSpeed - 18f) / 80f, 0f, .65f));
            float minSlip = onPavement ? (.15f + .08f * clamp(asphaltWetness, 0f, 1f)) : .15f;
            if (emissionSeverity > minSlip && (absoluteSpeed > 3.5f || severity > .22f)) {
                float slipNorm = clamp((emissionSeverity - minSlip) / (1f - minSlip), 0f, 1f);
                float wetRateScale = onPavement
                        ? 1f - .58f * clamp((asphaltWetness - .15f) / .70f, 0f, 1f) : 1f;
                float rate = onPavement
                        ? (5.5f + 19f * slipNorm) * wetRateScale
                        : (6.5f + 18f * slipNorm);
                smokeAccumulator[i] += dt * rate;
                int emitted = 0;
                while (smokeAccumulator[i] >= 1f && emitted < 3) {
                    spawnTireParticle(wx, groundY, wz, smoothCarVx, smoothCarVz,
                            rearDirX, rearDirZ, onPavement, emissionSeverity, wetness);
                    smokeAccumulator[i] -= 1f;
                    emitted++;
                }
            } else smokeAccumulator[i] = Math.min(.7f, smokeAccumulator[i]);
        }
        updateWheelSpray(dt);
    }

    /** Emits BeamNG-style impact sparks/debris, engine bay smoke/steam, and tire smoke for nearby peers. */
    private void updateRemotePeerEffects(float dt) {
        float maxDistSq = 185f * 185f;
        for (RemoteSnapshot peer : remotes) {
            if (!peer.active) continue;
            float dx = peer.x - carX, dz = peer.z - carZ;
            if (dx * dx + dz * dz > maxDistSq) {
                peer.pendingSparkBurst = 0f;
                continue;
            }
            float sinY = (float) Math.sin(peer.yaw);
            float cosY = (float) Math.cos(peer.yaw);

            // 1. Bright crash sparks & tumbling debris on remote impact events
            if (peer.pendingSparkBurst > 0f) {
                float strength = peer.pendingSparkBurst;
                peer.pendingSparkBurst = 0f;
                // Anchor sparks near the most damaged side of the peer car
                float lx = (peer.regionDamage[3] - peer.regionDamage[2]) * 0.9f;
                float lz = (peer.regionDamage[1] - peer.regionDamage[0]) * 1.85f;
                if (Math.abs(lx) < 0.1f && Math.abs(lz) < 0.1f) lz = -1.6f;
                float wx = peer.x + cosY * lx + sinY * lz;
                float wy = peer.y + 0.15f;
                float wz = peer.z - sinY * lx + cosY * lz;
                int sparks = Math.min(20, 8 + Math.round(strength * 12f));
                for (int i = 0; i < sparks + 4; i++) {
                    Particle p = nextParticle();
                    p.type = i < sparks ? 2 : 3;
                    p.x = wx + (effectRandom() - 0.5f) * 0.45f;
                    p.y = wy + (effectRandom() - 0.3f) * 0.35f;
                    p.z = wz + (effectRandom() - 0.5f) * 0.45f;
                    float spread = p.type == 2 ? (6.5f + 3.5f * strength) : 3.8f;
                    p.vx = (effectRandom() - 0.5f) * spread;
                    p.vy = 1.6f + effectRandom() * (p.type == 2 ? 5.0f : 3.0f);
                    p.vz = (effectRandom() - 0.5f) * spread;
                    p.maxLife = p.type == 2 ? 0.30f + effectRandom() * 0.42f : 1.0f + effectRandom() * 0.7f;
                    p.life = p.maxLife;
                    p.size = p.type == 2 ? 0.036f + effectRandom() * 0.024f : 0.048f + effectRandom() * 0.050f;
                    p.bounces = p.type == 3 ? 1 : 0;
                }
            }

            // 2. Engine bay damage smoke (gray/dark) and overheating radiator steam (white)
            float smokeSeverity = Math.max(
                    clamp((peer.damage - 0.30f) / 0.65f, 0f, 1f),
                    Math.max(clamp((peer.regionDamage[0] - 0.35f) / 0.65f, 0f, 1f),
                            clamp((peer.engineTemp - 110f) / 30f, 0f, 1f)));
            if (smokeSeverity > 0.08f) {
                peer.engineSmokeAcc += dt * (3.5f + 11f * smokeSeverity);
                int emitted = 0;
                while (peer.engineSmokeAcc >= 1f && emitted < 2) {
                    peer.engineSmokeAcc -= 1f;
                    emitted++;
                    float hoodLocalZ = -1.62f + (effectRandom() - 0.5f) * 0.45f;
                    float hoodLocalX = (effectRandom() - 0.5f) * 0.68f;
                    Particle p = nextParticle();
                    boolean steam = peer.engineTemp > 116f && (effectRandom() < 0.55f || peer.damage < 0.45f);
                    p.type = steam ? 7 : 6;
                    p.x = peer.x + cosY * hoodLocalX + sinY * hoodLocalZ;
                    p.y = peer.y + 0.14f + effectRandom() * 0.18f;
                    p.z = peer.z - sinY * hoodLocalX + cosY * hoodLocalZ;
                    p.vx = (effectRandom() - 0.5f) * 0.9f;
                    p.vy = 1.25f + effectRandom() * 1.15f;
                    p.vz = (effectRandom() - 0.5f) * 0.9f;
                    p.maxLife = 1.05f + effectRandom() * 0.85f;
                    p.life = p.maxLife;
                    p.size = (0.18f + 0.18f * smokeSeverity) * (0.85f + effectRandom() * 0.35f);
                    p.bounces = 0;
                }
            } else {
                peer.engineSmokeAcc = Math.min(0.6f, peer.engineSmokeAcc);
            }

            // 3. Remote tire smoke / offroad dust when drifting or burning out
            float absSpeed = Math.abs(peer.speedKmh);
            if (peer.tireSlip > 0.18f && (absSpeed > 3.5f || peer.tireSlip > 0.25f)) {
                peer.tireSmokeAcc += dt * (peer.tireSlip - 0.14f) * 18f;
                int emitted = 0;
                while (peer.tireSmokeAcc >= 1f && emitted < 2) {
                    peer.tireSmokeAcc -= 1f;
                    emitted++;
                    float side = effectRandom() < 0.5f ? -0.86f : 0.86f;
                    float axleZ = effectRandom() < 0.72f ? 1.43f : -1.47f;
                    float wx = peer.x + cosY * side + sinY * axleZ;
                    float wz = peer.z - sinY * side + cosY * axleZ;
                    float groundY = RoadNetwork.drivingSurfaceHeight(wx, wz, peer.y);
                    boolean onPavement = RoadNetwork.asphaltBlend(wx, wz, peer.y) > 0.52f;
                    float peerSpeedMps = peer.speedKmh * (1f / 3.6f);
                    float peerWet = onPavement ? asphaltWetness : Math.max(gravelWetness, grassWetness);
                    spawnTireParticle(wx, groundY, wz,
                            sinY * peerSpeedMps, -cosY * peerSpeedMps,
                            -sinY, cosY, onPavement, peer.tireSlip, peerWet);
                }
            } else {
                peer.tireSmokeAcc = Math.min(0.6f, peer.tireSmokeAcc);
            }
        }
    }

    private void prepareEffectMeshes() {
        skidMesh.begin();
        float maxSkidDistance = graphics.effectVisibleDistance();
        float maxSkidDistanceSquared=maxSkidDistance*maxSkidDistance;
        for(SkidSegment mark:skidSegments) {
            float age=effectTime-mark.born;
            if(age<0f || age>52f) continue;
            float cx=(mark.x0+mark.x1)*.5f-carX;
            float cz=(mark.z0+mark.z1)*.5f-carZ;
            if(cx*cx+cz*cz>maxSkidDistanceSquared) continue;
            float dx=mark.x1-mark.x0,dz=mark.z1-mark.z0;
            float inv=1f/((float)Math.sqrt(dx*dx+dz*dz)+1e-5f);
            float halfWidth=mark.pavement?.105f:.16f;
            float nx=-dz*inv*halfWidth,nz=dx*inv*halfWidth;
            float alpha=(mark.pavement?.69f:.42f)*(1f-age/52f);
            skidMesh.quad(mark.x0-nx,mark.y0,mark.z0-nz,
                    mark.x0+nx,mark.y0,mark.z0+nz,
                    mark.x1+nx,mark.y1,mark.z1+nz,
                    mark.x1-nx,mark.y1,mark.z1-nz,
                    mark.pavement?0xFF16191B:0xFF534B39,alpha,.015f);
        }
        skidMesh.upload();
        particleMesh.begin();
        float dirX = target[0] - camera[0], dirY = target[1] - camera[1], dirZ = target[2] - camera[2];
        float dirLen = (float) Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ) + 1e-5f;
        dirX /= dirLen; dirY /= dirLen; dirZ /= dirLen;
        float horizInv = 1f / ((float) Math.sqrt(dirX * dirX + dirZ * dirZ) + 1e-5f);
        float rightX = -dirZ * horizInv, rightZ = dirX * horizInv;
        float upX = -rightZ * dirY, upY = rightZ * dirX - rightX * dirZ, upZ = rightX * dirY;
        for (Particle p : particles) {
            if (p.life <= 0f) continue;
            float cx = p.x - carX, cz = p.z - carZ;
            if (cx * cx + cz * cz > maxSkidDistanceSquared) continue;
            float age = 1f - p.life / p.maxLife;
            boolean isSoftPuff = p.type < 2 || p.type >= 6;
            float size = p.size * (p.type == 0 || p.type == 8 ? 1f + age * 2.10f
                    : p.type == 1 || p.type == 9 ? 1f + age * 1.95f
                    : p.type >= 6 ? 1f + age * 2.15f
                    : p.type >= 4 ? 1f + age * 0.55f : 1f);
            int color;
            float alpha;
            float fadeIn = clamp(age / 0.11f, 0f, 1f);
            float softOut = (1f - age) * (1f - 0.30f * age);
            if (p.type == 0) { color = 0xFFD4D8DA; alpha = (.20f + .24f * p.intensity) * fadeIn * softOut; }
            else if (p.type == 8) { color = 0xFFD9E6EC; alpha = (.16f + .18f * p.intensity) * fadeIn * softOut; }
            else if (p.type == 1) { color = 0xFFC0A078; alpha = (.22f + .18f * p.intensity) * fadeIn * softOut; }
            else if (p.type == 9) { color = 0xFF8C775E; alpha = (.20f + .17f * p.intensity) * fadeIn * softOut; }
            else if (p.type == 2) { color = 0xFFFFC66E; alpha = .84f * (1f - age); }
            else if (p.type == 4) { color = age < .45f ? 0xFFA6ECFF : 0xFFFFDF8A; alpha = .96f * (1f - age); }
            else if (p.type == 5) { color = age < .50f ? 0xFFFF8A1F : 0xFFE83A0C; alpha = .88f * (1f - age * age); }
            else if (p.type == 6) { color = 0xFF42484C; alpha = .44f * fadeIn * (1f - age); }
            else if (p.type == 7) { color = 0xFFE3EEF2; alpha = .42f * fadeIn * (1f - age); }
            else { color = 0xFF606969; alpha = .88f * (1f - age); }
            if (isSoftPuff) {
                particleMesh.softPuff(p.x, p.y, p.z,
                        rightX * size, 0f, rightZ * size,
                        upX * size * 1.08f, upY * size * 1.08f, upZ * size * 1.08f,
                        color, alpha, .02f);
            } else {
                float rx = rightX * size, rz = rightZ * size;
                float lowY = p.y - size, highY = p.y + size;
                particleMesh.quad(p.x - rx, lowY, p.z - rz, p.x + rx, lowY, p.z + rz,
                        p.x + rx, highY, p.z + rz, p.x - rx, highY, p.z - rz, color, alpha, .02f);
            }
        }
        particleMesh.upload();
    }

    /** Camera-local rain and wheel spray share one bounded dynamic buffer. */
    private void prepareWeatherMesh() {
        weatherMesh.begin();
        if (weatherRain >= .035f) {
            float dirX = target[0] - camera[0], dirZ = target[2] - camera[2];
            float inv = 1f / ((float) Math.sqrt(dirX * dirX + dirZ * dirZ) + 1e-5f);
            dirX *= inv; dirZ *= inv;
            float rightX = -dirZ, rightZ = dirX;
            int skyWeather = graphics.skyAndWeather;
            int budget = skyWeather <= 0 ? 42 : skyWeather >= 2 ? MAX_RAIN_STREAKS : 70;
            int count = Math.min(budget, Math.max(1,
                    (int) (budget * (.20f + .80f * weatherRain))));
            float minDepth = (!freeCamActive && cameraMode == 2) ? 2.6f : 2.8f;
            float fallRate = 8.4f + 4.2f * weatherRain;
            float opacity = .14f + .09f * weatherRain;
            for (int i = 0; i < count; i++) {
                int hash = weatherHash(i * 0x7F4A7C15 + 0x4D2F19A3);
                float lateral = ((hash & 1023) * (1f / 1023f) - .5f) * 24f;
                float depth = minDepth + ((hash >>> 10 & 1023) * (1f / 1023f)) * 30f;
                float phase = (hash >>> 20 & 1023) * (1f / 1023f);
                float x = camera[0] + rightX * lateral + dirX * depth;
                float z = camera[2] + rightZ * lateral + dirZ * depth;
                float fall = (weatherVisualTime * fallRate + phase * 8f) % 8f;
                float topY = camera[1] + 4.3f - fall;
                float groundY = RoadNetwork.drivingSurfaceHeight(x, z, camera[1]);
                if (topY <= groundY + .22f) continue;
                float length = Math.min(.46f + .48f * weatherRain,
                        topY - groundY - .18f);
                if (length < .08f) continue;
                float half = (.009f + depth * .00043f) * (0.8f + weatherRain * .4f);
                float slant = .13f + Math.min(.43f, Math.abs(speed) * .0028f);
                weatherMesh.quad(x - rightX * half, topY, z - rightZ * half,
                        x + rightX * half, topY, z + rightZ * half,
                        x + rightX * half - dirX * slant, topY - length,
                        z + rightZ * half - dirZ * slant,
                        x - rightX * half - dirX * slant, topY - length,
                        z - rightZ * half - dirZ * slant,
                        0xFFD5E0E4, opacity, .015f);
            }
        }
        float dX = target[0] - camera[0], dY = target[1] - camera[1], dZ = target[2] - camera[2];
        float dLen = (float) Math.sqrt(dX * dX + dY * dY + dZ * dZ) + 1e-5f;
        dX /= dLen; dY /= dLen; dZ /= dLen;
        float hInv = 1f / ((float) Math.sqrt(dX * dX + dZ * dZ) + 1e-5f);
        float rX = -dZ * hInv, rZ = dX * hInv;
        float uX = -rZ * dY, uY = rZ * dX - rX * dZ, uZ = rX * dY;
        for (SprayParticle s : sprayParticles) {
            if (s.life <= 0f) continue;
            float dx = s.x - camera[0], dz = s.z - camera[2];
            if (dx * dx + dz * dz > 19600f) continue;
            float age = 1f - s.life / s.maxLife;
            if (s.kind == 0) {
                float fadeIn = clamp(age / 0.14f, 0f, 1f);
                float fadeOut = (1f - age) * (1f - 0.25f * age);
                float size = s.size * (1f + age * 2.15f);
                weatherMesh.softPuff(s.x, s.y, s.z,
                        rX * size, 0f, rZ * size,
                        uX * size * 0.92f, uY * size * 0.92f, uZ * size * 0.92f,
                        s.color, s.alpha * fadeIn * fadeOut, .015f);
            } else {
                float spd = (float) Math.sqrt(s.vx * s.vx + s.vy * s.vy + s.vz * s.vz);
                float vxN = spd > 0.05f ? s.vx / spd : 0f;
                float vyN = spd > 0.05f ? s.vy / spd : 1f;
                float vzN = spd > 0.05f ? s.vz / spd : 0f;
                float streakLen = clamp(spd * 0.024f, 0.06f, 0.24f);
                float cY = s.y - camera[1];
                float px = cY * vzN - dz * vyN;
                float py = dz * vxN - dx * vzN;
                float pz = dx * vyN - cY * vxN;
                float pLen = (float) Math.sqrt(px * px + py * py + pz * pz);
                if (pLen < 1e-4f) {
                    px = rX; py = 0f; pz = rZ;
                } else {
                    px /= pLen; py /= pLen; pz /= pLen;
                }
                float hw = s.size;
                float tx = s.x - vxN * streakLen, ty = s.y - vyN * streakLen, tz = s.z - vzN * streakLen;
                float a = s.alpha * (1f - age * age);
                weatherMesh.quadGrad(
                        tx - px * hw, ty - py * hw, tz - pz * hw,
                        tx + px * hw, ty + py * hw, tz + pz * hw,
                        s.x + px * hw * 0.7f, s.y + py * hw * 0.7f, s.z + pz * hw * 0.7f,
                        s.x - px * hw * 0.7f, s.y - py * hw * 0.7f, s.z - pz * hw * 0.7f,
                        s.color, 0f, s.color, 0f, s.color, a, s.color, a, .04f);
            }
        }
        weatherMesh.upload();
    }

    /**
     * Renders BeamNG-style articulated 3D tandem wipers and speed-driven multi-layer
     * raindrops flush on the outer sloped & gently bowed windshield surface of all 6 vehicles.
     */
    private void prepareWindshieldMesh(float dt) {
        windshieldMesh.begin();
        float targetWiping = autoWipersEnabled && weatherRain > .035f ? 1f : 0f;
        float response = targetWiping > 0f ? 4.4f : 3.2f;
        wiperAmplitude += (targetWiping - wiperAmplitude)
                * clamp(dt * response, 0f, 1f);
        if (wiperAmplitude > .004f) {
            wiperPhase += dt * (0.92f + 0.62f * weatherRain);
        }
        float cycle = wiperPhase - (float) Math.floor(wiperPhase);
        float tri = 1f - Math.abs(2f * cycle - 1f);
        float eased = 0.5f - 0.5f * (float) Math.cos(tri * Math.PI);
        float parkAngle = 0.06f;
        float sweepAngle = parkAngle + eased * 1.38f * wiperAmplitude;

        boolean flex = hasFlexbody[vehicleType];
        VehicleCatalog.Entry wsEntry = VehicleCatalog.get(vehicleType);
        float lowerY = flex ? wsEntry.windshieldSillY
                : (vehicleType == 1 ? 1.12f : vehicleType == 2 ? 1.04f : 1.13f);
        float upperY = flex ? wsEntry.windshieldTopY
                : (vehicleType == 1 ? 1.73f : vehicleType == 2 ? 1.43f : 1.61f);
        float lowerZ = flex ? wsEntry.windshieldSillZ
                : (vehicleType == 1 ? -1.13f : vehicleType == 2 ? -.99f : -.96f);
        float upperZ = flex ? wsEntry.windshieldTopZ
                : (vehicleType == 1 ? -.59f : vehicleType == 2 ? -.25f : -.61f);
        float lowerHalf = flex ? (wsEntry.bodyHalfWidth * 0.72f)
                : (vehicleType == 1 ? .74f : vehicleType == 2 ? .72f : .72f);

        // True orthonormal windshield surface basis:
        // v = arc-length up the sloped glass, n = outward normal (+Y, -Z) off exterior glass.
        float ty = upperY - lowerY;
        float tz = upperZ - lowerZ;
        float glassLen = Math.max(0.35f, (float) Math.hypot(ty, tz));
        float nY = tz / glassLen;
        float nZ = -ty / glassLen;

        // Tandem LHD dual wiper geometry fitted to each car's actual glass arc length & width
        float maxArc = Math.min(glassLen * 0.80f, lowerHalf * 0.82f);
        float driverPivotU = -lowerHalf * 0.58f;
        float driverPivotV = 0.028f;
        float driverArmLen = maxArc;
        float passPivotU = lowerHalf * 0.08f;
        float passPivotV = 0.026f;
        float passArmLen = maxArc * 0.86f;
        float driverSweep = sweepAngle;
        float passSweep = parkAngle + eased * 1.32f * wiperAmplitude;
        float prevDriverSweep = prevWiperSweep;
        float prevPassSweep = parkAngle + ((prevWiperSweep - parkAngle) * (1.32f / 1.38f));

        // Speed-driven airflow phase: drops creep down when stopped, blow up the glass at speed.
        float speedMps = Math.abs(speed) / 3.6f;
        float airflow = clamp((speedMps - 8f) / 26f, 0f, 1.85f);
        float flowVel = -0.055f + airflow * 0.25f;
        rainFlowPhase += dt * flowVel;

        boolean showRaindrops = !freeCamActive && !setupCameraActive && cameraMode == 2
                && weatherRain > .025f;
        if (showRaindrops) {
            int skyWeather = graphics.skyAndWeather;
            int budget = skyWeather <= 0 ? 64 : skyWeather >= 2 ? MAX_WINDSHIELD_DROPS : 112;
            int count = Math.max(18, Math.min(MAX_WINDSHIELD_DROPS,
                    (int) (budget * (0.24f + 0.76f * weatherRain))));
            float sweepLoD = Math.min(prevDriverSweep, driverSweep) - 0.07f;
            float sweepHiD = Math.max(prevDriverSweep, driverSweep) + 0.07f;
            float sweepLoP = Math.min(prevPassSweep, passSweep) - 0.07f;
            float sweepHiP = Math.max(prevPassSweep, passSweep) + 0.07f;
            float skyDay = clamp((weatherLight - 0.12f) / 0.65f, 0f, 1f);
            int dropBodyColor = blendArgb(0xFF3E5866, 0xFFB8DAE6, skyDay);
            int dropRimColor = blendArgb(0xFF14222B, 0xFF3B5A68, skyDay);
            int dropSpecColor = blendArgb(0xFF9AC2D2, 0xFFF7FEFF, skyDay);

            for (int i = 0; i < count; i++) {
                int hash = weatherHash(i * 0x5F356495 + 0x614F1A5D);
                float randU = (hash & 1023) * (1f / 1023f);
                float randV = ((hash >>> 10) & 1023) * (1f / 1023f);
                float jitter = ((hash >>> 20) & 255) * (1f / 255f);
                boolean flowing = (i % 9) < 5;

                float fracV;
                if (flowing) {
                    float speedScale = 0.65f + jitter * 0.85f;
                    fracV = randV + rainFlowPhase * speedScale;
                    fracV -= (float) Math.floor(fracV);
                } else {
                    fracV = randV;
                }
                fracV = 0.06f + 0.88f * fracV;
                float v = fracV * glassLen;
                float halfWAtV = mix(lowerHalf, lowerHalf * 0.80f, fracV);
                float u = (randU * 2f - 1f) * halfWAtV * 0.90f;
                if (flowing && airflow > 0.1f) {
                    u += Math.signum(u) * airflow * 0.025f * jitter;
                    u = clamp(u, -halfWAtV * 0.93f, halfWAtV * 0.93f);
                }

                // Swept-arc clearing for both tandem wiper blades
                if (wiperAmplitude > 0.10f) {
                    boolean hit = isDropSweptByWiper(u, v, driverPivotU, driverPivotV,
                            driverArmLen, sweepLoD, sweepHiD)
                            || isDropSweptByWiper(u, v, passPivotU, passPivotV,
                            passArmLen, sweepLoP, sweepHiP);
                    if (hit) {
                        dropletClearedUntil[i] = weatherVisualTime + 0.50f + jitter * 0.55f;
                    }
                }
                if (weatherVisualTime < dropletClearedUntil[i]) continue;

                float baseR = flowing
                        ? (0.0046f + ((hash >>> 28) & 15) * 0.00048f)
                        : (0.0026f + ((hash >>> 28) & 15) * 0.00024f);
                float alpha = (0.36f + 0.34f * weatherRain) * (0.68f + ((hash >>> 25) & 7) * 0.045f);
                float stretch = flowing ? (1.15f + Math.min(1.6f, Math.abs(flowVel) * 5.0f)) : 1.05f;
                float rx = baseR;
                float rv = baseR * stretch;

                // 1. Subtle lower refraction shadow crescent
                appendWindshieldQuad(u - rx * 1.04f, v - rv * 1.18f,
                        u + rx * 1.04f, v - rv * 1.18f,
                        u + rx * 0.78f, v - rv * 0.10f,
                        u - rx * 0.78f, v - rv * 0.10f,
                        lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf,
                        0.0028f, dropRimColor, alpha * 0.44f, 0.85f);

                // 2. Rounded translucent water bead dome (hex-like tapered quad)
                appendWindshieldQuad(u - rx * 0.95f, v - rv * 0.92f,
                        u + rx * 0.95f, v - rv * 0.92f,
                        u + rx * 0.62f, v + rv * 1.02f,
                        u - rx * 0.62f, v + rv * 1.02f,
                        lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf,
                        0.0038f, dropBodyColor, alpha * 0.68f, 0.96f);

                // 3. Crisp upper-left meniscus specular highlight
                appendWindshieldQuad(u - rx * 0.54f, v + rv * 0.14f,
                        u + rx * 0.16f, v + rv * 0.14f,
                        u + rx * 0.10f, v + rv * 0.78f,
                        u - rx * 0.36f, v + rv * 0.78f,
                        lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf,
                        0.0046f, dropSpecColor, alpha * 0.88f, 1.0f);

                // 4. Wet streak trail behind flowing drops (opposing motion direction)
                if (flowing && Math.abs(flowVel) > 0.025f && (i & 3) == 0) {
                    float dirSign = flowVel >= 0f ? -1f : 1f;
                    float trailLen = (0.018f + baseR * 3.8f)
                            * clamp(Math.abs(flowVel) * 5.2f, 0.45f, 2.2f);
                    float vStart = v + dirSign * rv * 0.7f;
                    float vEnd = clamp(vStart + dirSign * trailLen, 0.02f, glassLen - 0.02f);
                    float vLo = Math.min(vStart, vEnd);
                    float vHi = Math.max(vStart, vEnd);
                    float wNear = rx * 0.36f;
                    float wFar = rx * 0.12f;
                    float wLo = dirSign < 0f ? wFar : wNear;
                    float wHi = dirSign < 0f ? wNear : wFar;
                    appendWindshieldQuad(u - wLo, vLo, u + wLo, vLo,
                            u + wHi, vHi, u - wHi, vHi,
                            lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf,
                            0.0024f, dropBodyColor, alpha * 0.28f, 0.88f);
                }
            }
        }

        // Articulated 3D tandem wipers (driver + passenger) flush on exterior glass
        appendArticulatedWiper(driverPivotU, driverPivotV, driverArmLen, driverSweep,
                lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf);
        appendArticulatedWiper(passPivotU, passPivotV, passArmLen, passSweep,
                lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf);

        prevWiperSweep = driverSweep;
        windshieldMesh.upload();
    }

    private static int blendArgb(int a, int b, float t) {
        float k = clamp(t, 0f, 1f);
        int ar = (a >>> 16) & 255, ag = (a >>> 8) & 255, ab = a & 255;
        int br = (b >>> 16) & 255, bg = (b >>> 8) & 255, bb = b & 255;
        int r = Math.round(ar + (br - ar) * k);
        int g = Math.round(ag + (bg - ag) * k);
        int bl = Math.round(ab + (bb - ab) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static boolean isDropSweptByWiper(float u, float v, float pivotU, float pivotV,
                                              float armLen, float angleLo, float angleHi) {
        float du = u - pivotU;
        float dv = v - pivotV;
        float r2 = du * du + dv * dv;
        float minR = armLen * 0.20f;
        float maxR = armLen * 1.03f;
        if (r2 < minR * minR || r2 > maxR * maxR) return false;
        float ang = (float) Math.atan2(dv, du);
        return ang >= angleLo && ang <= angleHi;
    }

    /** Builds a multi-part 3D frameless aero wiper (pivot cap, tapered arm, clip, segmented rubber & spoiler blade). */
    private void appendArticulatedWiper(float pivotU, float pivotV, float armLen, float angle,
                                        float lowerY, float lowerZ, float ty, float tz,
                                        float glassLen, float nY, float nZ, float lowerHalf) {
        float cosA = (float) Math.cos(angle);
        float sinA = (float) Math.sin(angle);
        // Perpendicular to arm in glass (u, v) plane
        float perpU = -sinA;
        float perpV = cosA;

        // 1. Cowl pivot nut housing (octagonal/square dark cap at base)
        float capR = 0.020f;
        appendWindshieldQuad(pivotU - capR, pivotV - capR * 0.8f,
                pivotU + capR, pivotV - capR * 0.8f,
                pivotU + capR, pivotV + capR * 0.8f,
                pivotU - capR, pivotV + capR * 0.8f,
                lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf,
                0.020f, 0xFF151C22, 1f, 0.24f);
        appendWindshieldQuad(pivotU - capR * 0.55f, pivotV - capR * 0.45f,
                pivotU + capR * 0.55f, pivotV - capR * 0.45f,
                pivotU + capR * 0.55f, pivotV + capR * 0.45f,
                pivotU - capR * 0.55f, pivotV + capR * 0.45f,
                lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf,
                0.023f, 0xFF2B353E, 1f, 0.42f);

        // 2. Tapered matte-black metal arm from pivot to central blade connector (with subtle dogleg)
        float clipDist = armLen * 0.57f;
        float elbowDist = armLen * 0.34f;
        float elbowOffset = -0.012f;
        float eU = pivotU + cosA * elbowDist + perpU * elbowOffset;
        float eV = pivotV + sinA * elbowDist + perpV * elbowOffset;
        float cU = pivotU + cosA * clipDist;
        float cV = pivotV + sinA * clipDist;

        appendWiperSegment(pivotU, pivotV, eU, eV, 0.0085f, 0.0062f, 0.020f,
                lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, 0xFF141A20, 0.28f);
        appendWiperSegment(eU, eV, cU, cV, 0.0062f, 0.0052f, 0.021f,
                lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, 0xFF182028, 0.34f);

        // 3. Central blade hook / connector housing
        float clipHalfL = 0.024f;
        float clipHalfW = 0.0090f;
        appendWiperSegment(cU - cosA * clipHalfL, cV - sinA * clipHalfL,
                cU + cosA * clipHalfL, cV + sinA * clipHalfL,
                clipHalfW, clipHalfW, 0.022f,
                lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, 0xFF202A33, 0.38f);

        // 4. Multi-segment curved frameless aero beam blade (rubber squeegee + sculpted aero spine + highlight bevel)
        float bladeStart = armLen * 0.21f;
        float bladeEnd = armLen;
        int segments = 4;
        for (int s = 0; s < segments; s++) {
            float t0 = (float) s / segments;
            float t1 = (float) (s + 1) / segments;
            float d0 = mix(bladeStart, bladeEnd, t0);
            float d1 = mix(bladeStart, bladeEnd, t1);
            // Slight beam-blade arch toward the tips
            float w0 = mix(0.0068f, 0.0048f, Math.abs(t0 - 0.5f) * 2f);
            float w1 = mix(0.0068f, 0.0048f, Math.abs(t1 - 0.5f) * 2f);
            float u0 = pivotU + cosA * d0;
            float v0 = pivotV + sinA * d0;
            float u1 = pivotU + cosA * d1;
            float v1 = pivotV + sinA * d1;

            // Rubber squeegee lip flush on glass
            appendWiperSegment(u0, v0, u1, v1, w0 * 1.15f, w1 * 1.15f, 0.007f,
                    lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, 0xFF0C1015, 0.14f);
            // Contoured aero spoiler spine above rubber
            appendWiperSegment(u0, v0, u1, v1, w0 * 0.85f, w1 * 0.85f, 0.015f,
                    lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, 0xFF1F2932, 0.42f);
            // Subtle metallic top ridge catchlight
            appendWiperSegment(u0 + perpU * 0.0012f, v0 + perpV * 0.0012f,
                    u1 + perpU * 0.0012f, v1 + perpV * 0.0012f,
                    w0 * 0.30f, w1 * 0.30f, 0.0175f,
                    lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, 0xFF566672, 0.72f);
        }
    }

    private void appendWiperSegment(float u0, float v0, float u1, float v1,
                                    float halfW0, float halfW1, float heightOffGlass,
                                    float lowerY, float lowerZ, float ty, float tz,
                                    float glassLen, float nY, float nZ, float lowerHalf,
                                    int color, float gloss) {
        float du = u1 - u0;
        float dv = v1 - v0;
        float len = Math.max(1e-4f, (float) Math.hypot(du, dv));
        float pu = -dv / len;
        float pv = du / len;
        appendWindshieldQuad(u0 - pu * halfW0, v0 - pv * halfW0,
                u0 + pu * halfW0, v0 + pv * halfW0,
                u1 + pu * halfW1, v1 + pv * halfW1,
                u1 - pu * halfW1, v1 - pv * halfW1,
                lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf,
                heightOffGlass, color, 1f, gloss);
    }

    private void appendWindshieldQuad(float au, float av, float bu, float bv,
                                      float cu, float cv, float du, float dv,
                                      float lowerY, float lowerZ, float ty, float tz,
                                      float glassLen, float nY, float nZ, float lowerHalf,
                                      float heightOffGlass,
                                      int color, float alpha, float gloss) {
        windshieldPoint(au, av, lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, heightOffGlass, 0);
        windshieldPoint(bu, bv, lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, heightOffGlass, 3);
        windshieldPoint(cu, cv, lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, heightOffGlass, 6);
        windshieldPoint(du, dv, lowerY, lowerZ, ty, tz, glassLen, nY, nZ, lowerHalf, heightOffGlass, 9);
        windshieldMesh.quad(windshieldCorners[0], windshieldCorners[1],
                windshieldCorners[2], windshieldCorners[3], windshieldCorners[4],
                windshieldCorners[5], windshieldCorners[6], windshieldCorners[7],
                windshieldCorners[8], windshieldCorners[9], windshieldCorners[10],
                windshieldCorners[11], color, alpha, gloss);
    }

    private void windshieldPoint(float u, float v, float lowerY, float lowerZ,
                                 float ty, float tz, float glassLen,
                                 float nY, float nZ, float lowerHalf,
                                 float heightOffGlass, int at) {
        float tV = clamp(v / glassLen, -0.08f, 1.08f);
        float halfW = mix(lowerHalf, lowerHalf * 0.80f, clamp(tV, 0f, 1f));
        float uNorm = clamp(u / Math.max(0.25f, halfW), -1.15f, 1.15f);
        float bow = 0.026f * (1f - uNorm * uNorm);
        float totalN = heightOffGlass + bow;
        float lx = u;
        float ly = lowerY + ty * tV + nY * totalN;
        float lz = lowerZ + tz * tV + nZ * totalN;
        windshieldCorners[at] = carModel[0] * lx + carModel[4] * ly
                + carModel[8] * lz + carModel[12];
        windshieldCorners[at + 1] = carModel[1] * lx + carModel[5] * ly
                + carModel[9] * lz + carModel[13];
        windshieldCorners[at + 2] = carModel[2] * lx + carModel[6] * ly
                + carModel[10] * lz + carModel[14];
    }

    /** Advances world-space wheel rain spray mist and arcing water splash droplets at vsync rate. */
    private void updateWheelSpray(float dt) {
        if (dt <= 0f) return;
        for (SprayParticle s : sprayParticles) {
            if (s.life <= 0f) continue;
            s.life -= dt;
            if (s.life <= 0f) continue;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.z += s.vz * dt;
            if (s.kind == 0) {
                float drag = Math.max(0f, 1f - 2.3f * dt);
                s.vx *= drag;
                s.vz *= drag;
                s.vy += (0.28f - s.vy * 1.4f) * dt;
            } else {
                s.vy -= 9.8f * dt;
                float drag = Math.max(0f, 1f - 0.85f * dt);
                s.vx *= drag;
                s.vz *= drag;
                if (s.vy < 0f) {
                    float ground = RoadNetwork.drivingSurfaceHeight(s.x, s.z, s.y);
                    if (s.y <= ground + 0.02f) s.life = 0f;
                }
            }
        }
        if (asphaltWetness <= .035f && gravelWetness <= .035f && grassWetness <= .035f) return;

        int skyWeather = graphics.skyAndWeather;
        float qScale = skyWeather <= 0 ? 0.48f : skyWeather == 1 ? 0.76f : 1.0f;
        float carSpeedMps = (float) Math.hypot(smoothCarVx, smoothCarVz);
        float fwdX = -carModel[8], fwdZ = -carModel[10];
        float fwdLen = (float) Math.sqrt(fwdX * fwdX + fwdZ * fwdZ) + 1e-5f;
        fwdX /= fwdLen; fwdZ /= fwdLen;
        float carRightX = carModel[0], carRightZ = carModel[2];
        float carRightLen = (float) Math.sqrt(carRightX * carRightX + carRightZ * carRightZ) + 1e-5f;
        carRightX /= carRightLen; carRightZ /= carRightLen;

        for (int i = 0; i < 4; i++) {
            if (detachedPartActive[i + 2]) {
                sprayMistAcc[i] = sprayDropAcc[i] = 0f;
                continue;
            }
            float side = (i & 1) == 0 ? -1f : 1f;
            float localX = side * playerWheelTrackX(i);
            float localZ = hasFlexbody[vehicleType]
                    ? (i < 2 ? flexbodyFrontWheelZ[vehicleType] : flexbodyRearWheelZ[vehicleType])
                    : (i < 2 ? -1.47f : 1.43f);
            float comp = clamp(suspension[i], 0f, 1f);
            float localY = hasFlexbody[vehicleType]
                    ? Math.min(0.50f, 0.125f + 0.58f * comp)
                    : Math.min(0.57f, 0.195f + 0.58f * comp);
            float wx = carModel[0] * localX + carModel[4] * localY + carModel[8] * localZ + carModel[12];
            float wy = carModel[1] * localX + carModel[5] * localY + carModel[9] * localZ + carModel[13];
            float wz = carModel[2] * localX + carModel[6] * localY + carModel[10] * localZ + carModel[14];
            float groundY = RoadNetwork.drivingSurfaceHeight(wx, wz, carY);
            if (wy - groundY > 0.85f) continue;

            float asphalt = RoadNetwork.asphaltBlend(wx, wz, carY);
            float gravel = Math.min(1f - asphalt, RoadNetwork.gravelBlend(wx, wz));
            float wet = asphalt * clamp(asphaltWetness + asphaltWaterFilm * .14f, 0f, 1f)
                    + gravel * gravelWetness
                    + Math.max(0f, 1f - asphalt - gravel) * grassWetness;
            float slip = clamp(tireSlip[i], 0f, 1f);
            float effectiveSpeed = Math.max(carSpeedMps, slip > 0.14f ? slip * 14f : 0f);
            float moving = clamp((effectiveSpeed - 3.0f) / 21f, 0f, 1f);
            float intensity = clamp(wet * moving * (1f + 0.35f * slip), 0f, 1.25f);
            if (intensity < .035f) {
                sprayMistAcc[i] = Math.min(0.5f, sprayMistAcc[i]);
                sprayDropAcc[i] = Math.min(0.5f, sprayDropAcc[i]);
                continue;
            }

            float moveX, moveZ;
            if (carSpeedMps > 1.2f) {
                moveX = smoothCarVx / carSpeedMps;
                moveZ = smoothCarVz / carSpeedMps;
            } else {
                float dirSign = speed < -0.5f ? -1f : 1f;
                moveX = fwdX * dirSign;
                moveZ = fwdZ * dirSign;
            }
            boolean rear = i >= 2;
            boolean muddy = asphalt < 0.45f;
            float mistRate = (rear ? (16f + 26f * intensity) : (5.5f + 9f * intensity)) * qScale;
            float dropRate = (rear ? (14f + 24f * intensity) : (6.5f + 11f * intensity)) * qScale;

            sprayMistAcc[i] += dt * mistRate;
            int emittedMist = 0;
            while (sprayMistAcc[i] >= 1f && emittedMist < 3) {
                spawnWheelSprayMist(wx, groundY, wz, smoothCarVx, smoothCarVz,
                        moveX, moveZ, carRightX * side, carRightZ * side,
                        intensity, rear, muddy);
                sprayMistAcc[i] -= 1f;
                emittedMist++;
            }

            sprayDropAcc[i] += dt * dropRate;
            int emittedDrops = 0;
            while (sprayDropAcc[i] >= 1f && emittedDrops < 3) {
                spawnWheelSprayDroplet(wx, groundY, wz, smoothCarVx, smoothCarVz,
                        moveX, moveZ, carRightX * side, carRightZ * side,
                        intensity, rear, muddy);
                sprayDropAcc[i] -= 1f;
                emittedDrops++;
            }
        }

        int trafficLimit = skyWeather <= 0 ? 2 : skyWeather == 1 ? 3 : 4;
        int nearbyTraffic = 0;
        trafficSprayAcc += dt * (18f * qScale);
        boolean emitTraffic = trafficSprayAcc >= 1f;
        if (emitTraffic) trafficSprayAcc -= (float) Math.floor(trafficSprayAcc);
        if (emitTraffic) {
            for (TrafficSnapshot npc : traffic) {
                if (!npc.active || Math.abs(npc.speedKmh) < 15f) continue;
                float dx = npc.x - camera[0], dz = npc.z - camera[2];
                if (dx * dx + dz * dz > 3600f) continue;
                int npcType = npc.vehicleTypeOverride >= 0
                        ? Math.max(0, Math.min(trafficBodies.length - 1, npc.vehicleTypeOverride))
                        : Math.floorMod(npc.paintIndex, trafficBodies.length);
                emitActorRearSpray(npc.x, npc.y, npc.z, npc.yaw, npc.speedKmh, npcType);
                if (++nearbyTraffic >= trafficLimit) break;
            }
            for (RemoteSnapshot peer : remotes) {
                if (!peer.active || Math.abs(peer.speedKmh) < 15f) continue;
                float dx = peer.x - camera[0], dz = peer.z - camera[2];
                if (dx * dx + dz * dz > 4900f) continue;
                int peerType = Math.max(0, Math.min(trafficBodies.length - 1, peer.vehicleType));
                emitActorRearSpray(peer.x, peer.y, peer.z, peer.yaw, peer.speedKmh, peerType);
            }
        }
    }

    private void emitActorRearSpray(float x, float y, float z, float yaw,
                                    float speedKmh, int type) {
        float speedMps = Math.abs(speedKmh) * (1f / 3.6f);
        float moving = clamp((speedMps - 4f) / 21f, 0f, 1f);
        if (moving <= 0.04f) return;
        float asphalt = RoadNetwork.asphaltBlend(x, z, y);
        float gravel = Math.min(1f - asphalt, RoadNetwork.gravelBlend(x, z));
        float wet = asphalt * clamp(asphaltWetness + asphaltWaterFilm * .14f, 0f, 1f)
                + gravel * gravelWetness
                + Math.max(0f, 1f - asphalt - gravel) * grassWetness;
        float intensity = wet * moving;
        if (intensity < 0.05f) return;
        boolean flex = type >= 0 && type < hasFlexbody.length && hasFlexbody[type];
        float trackX = flex ? flexbodyWheelTrackX[type] : .88f;
        float rearZ = flex ? flexbodyRearWheelZ[type] : 1.43f;
        float fwdX = (float) Math.sin(yaw), fwdZ = -(float) Math.cos(yaw);
        float rightX = -fwdZ, rightZ = fwdX;
        float dirSign = speedKmh < 0f ? -1f : 1f;
        float actorVx = fwdX * speedKmh * (1f / 3.6f);
        float actorVz = fwdZ * speedKmh * (1f / 3.6f);
        boolean muddy = asphalt < 0.45f;
        for (int side = -1; side <= 1; side += 2) {
            float wx = x + rightX * (side * trackX) - fwdX * rearZ;
            float wz = z + rightZ * (side * trackX) - fwdZ * rearZ;
            float groundY = RoadNetwork.drivingSurfaceHeight(wx, wz, y);
            spawnWheelSprayMist(wx, groundY, wz, actorVx, actorVz,
                    fwdX * dirSign, fwdZ * dirSign, rightX * side, rightZ * side,
                    intensity * 0.82f, true, muddy);
            if (effectRandom() < 0.55f) {
                spawnWheelSprayDroplet(wx, groundY, wz, actorVx, actorVz,
                        fwdX * dirSign, fwdZ * dirSign, rightX * side, rightZ * side,
                        intensity * 0.85f, true, muddy);
            }
        }
    }

    private void spawnWheelSprayMist(float wx, float groundY, float wz,
                                     float carVx, float carVz,
                                     float moveX, float moveZ,
                                     float outX, float outZ,
                                     float intensity, boolean rear, boolean muddy) {
        SprayParticle s = nextSprayParticle();
        s.kind = 0;
        float wakeBack = rear ? (0.24f + effectRandom() * 0.22f) : (0.10f + effectRandom() * 0.14f);
        float outOffset = rear ? (effectRandom() * 0.08f) : (0.04f + effectRandom() * 0.08f);
        s.x = wx - moveX * wakeBack + outX * outOffset + (effectRandom() - 0.5f) * 0.10f;
        s.y = groundY + (rear ? 0.09f + effectRandom() * 0.14f : 0.07f + effectRandom() * 0.08f);
        s.z = wz - moveZ * wakeBack + outZ * outOffset + (effectRandom() - 0.5f) * 0.10f;
        float wakeCarry = rear ? (0.28f + effectRandom() * 0.20f) : (0.20f + effectRandom() * 0.15f);
        float lateralKick = (rear ? 0.22f + effectRandom() * 0.45f : 0.42f + effectRandom() * 0.65f)
                * (0.55f + 0.55f * intensity);
        s.vx = carVx * wakeCarry + outX * lateralKick + (effectRandom() - 0.5f) * 0.45f;
        s.vy = (rear ? 0.42f : 0.28f) + intensity * (rear ? 0.72f + effectRandom() * 0.82f : 0.35f + effectRandom() * 0.45f);
        s.vz = carVz * wakeCarry + outZ * lateralKick + (effectRandom() - 0.5f) * 0.45f;
        s.maxLife = (rear ? (0.25f + 0.16f * intensity) : (0.18f + 0.10f * intensity))
                * (0.82f + effectRandom() * 0.36f);
        s.life = s.maxLife;
        s.size = (rear ? (0.13f + 0.08f * intensity) : (0.10f + 0.05f * intensity))
                * (0.85f + effectRandom() * 0.30f);
        s.alpha = clamp((rear ? 0.13f : 0.09f) + (rear ? 0.14f : 0.08f) * intensity, 0.05f, 0.29f);
        s.color = muddy ? 0xFFB4ADA0 : 0xFFD6E3EA;
    }

    private void spawnWheelSprayDroplet(float wx, float groundY, float wz,
                                        float carVx, float carVz,
                                        float moveX, float moveZ,
                                        float outX, float outZ,
                                        float intensity, boolean rear, boolean muddy) {
        SprayParticle s = nextSprayParticle();
        s.kind = 1;
        float wakeBack = rear ? (0.18f + effectRandom() * 0.16f) : (0.04f + effectRandom() * 0.12f);
        float outOffset = (rear ? 0.02f : 0.05f) + effectRandom() * 0.07f;
        s.x = wx - moveX * wakeBack + outX * outOffset + (effectRandom() - 0.5f) * 0.08f;
        s.y = groundY + 0.04f + effectRandom() * 0.08f;
        s.z = wz - moveZ * wakeBack + outZ * outOffset + (effectRandom() - 0.5f) * 0.08f;
        float wakeCarry = rear ? (0.16f + effectRandom() * 0.22f) : (0.12f + effectRandom() * 0.18f);
        float fanOut = (rear ? (0.55f + effectRandom() * 1.15f) : (0.85f + effectRandom() * 1.35f))
                * (0.55f + 0.50f * intensity);
        s.vx = carVx * wakeCarry + outX * fanOut + (effectRandom() - 0.5f) * 0.65f;
        s.vy = (rear ? 1.05f : 0.70f) + intensity * (rear ? (1.35f + effectRandom() * 1.75f) : (0.85f + effectRandom() * 1.05f));
        s.vz = carVz * wakeCarry + outZ * fanOut + (effectRandom() - 0.5f) * 0.65f;
        s.maxLife = (rear ? 0.24f : 0.18f) + effectRandom() * 0.14f;
        s.life = s.maxLife;
        s.size = 0.011f + 0.009f * effectRandom() + 0.005f * clamp(intensity, 0f, 1f);
        s.alpha = clamp(0.24f + 0.26f * intensity, 0.16f, 0.54f);
        s.color = muddy ? 0xFFC8C2B4 : 0xFFEAF4F8;
    }

    private static int weatherHash(int value) {
        value ^= value >>> 16;
        value *= 0x7FEB352D;
        value ^= value >>> 15;
        value *= 0x846CA68B;
        return value ^ value >>> 16;
    }

    private void drawEffects(EffectMesh mesh) {
        if(mesh==null || mesh.count==0) return;
        Mat4.multiplyMM(mvp,0,viewProjection,0,effectModel,0);
        gl.glUniformMatrix4fv(uMvp, mvp);
        gl.glUniformMatrix4fv(uModel, effectModel);
        gl.glUniform3f(uTint,1f,1f,1f);
        gl.glBindVertexArray(mesh.vao);
        gl.glDrawArrays(GlApi.GL_TRIANGLES,0,mesh.count);
        gl.glBindVertexArray(0);
    }

    /** Builds high-craft, vsync-locked 3D road GPS ribbon, curved chevrons, turn guides, and beacon. */
    private void prepareNavMesh() {
        if (navMesh == null) return;
        navMesh.begin();
        if (!navActive || navPointCount < 1 || snapshotIsReplay) return;

        final float maxTrailDist = 215f;
        final float ribbonStep = 3.5f;
        final float chevronSpacing = 13.0f;
        final float chevronFlowSpeed = 14.0f;

        if (!navArrived && navPointCount >= 2 && buildSmoothNavPath() >= 2) {
            float carDistToDest = projectCarOntoNavPath(carX, carY, carZ);
            float nearCut = Math.min(navDistToDest[0], carDistToDest - 3.4f);
            float farCut = Math.max(0f, carDistToDest - maxTrailDist);

            if (nearCut > farCut + 0.4f) {
                // 1) Feathered lane carpet + crisp glowing side rails locked to fixed 3.5 m
                //    world-space stations so vertices never shimmer or vibrate at 60 Hz.
                sampleNavCurve(nearCut, navRibbonPrev);
                float prevFade = navFadeAt(nearCut, carDistToDest, maxTrailDist);
                float d = (float) Math.floor(nearCut / ribbonStep) * ribbonStep;
                if (nearCut - d < 0.25f) d -= ribbonStep;

                while (true) {
                    float currD = Math.max(farCut, d);
                    sampleNavCurve(currD, navRibbonCurr);
                    float currFade = navFadeAt(currD, carDistToDest, maxTrailDist);
                    addNavRibbonSegment(navRibbonPrev, prevFade, navRibbonCurr, currFade);
                    System.arraycopy(navRibbonCurr, 0, navRibbonPrev, 0, 7);
                    prevFade = currFade;
                    if (currD <= farCut + 0.001f) break;
                    d -= ribbonStep;
                }

                // 2) World-space locked, refresh-rate-synced animated road chevrons.
                float phase = (navAnimTime * chevronFlowSpeed) % chevronSpacing;
                if (phase < 0f) phase += chevronSpacing;
                int firstK = (int) Math.ceil((farCut + 3.5f + phase) / chevronSpacing);
                int lastK = (int) Math.floor((nearCut - 1.2f + phase) / chevronSpacing);
                for (int k = firstK; k <= lastK; k++) {
                    float cd = k * chevronSpacing - phase;
                    if (cd <= farCut + 2.5f || cd >= nearCut - 0.8f) continue;
                    float cFade = navFadeAt(cd, carDistToDest, maxTrailDist);
                    if (cFade <= 0.03f) continue;
                    sampleNavCurve(cd, navSampleB);
                    float turnA = navSampleB[5];
                    addCurvedRoadChevron(cd, cFade, turnA, 1.0f);
                    // Trailing secondary echo chevron for crisp depth and flow readability.
                    float echoD = cd + 1.18f;
                    if (echoD < nearCut - 0.5f) {
                        float echoFade = navFadeAt(echoD, carDistToDest, maxTrailDist) * 0.48f;
                        if (echoFade > 0.04f) {
                            addCurvedRoadChevron(echoD, echoFade, turnA, 0.74f);
                        }
                    }
                    // Extra intermediate turn chevron inside turn approach & apex zones.
                    if (turnA > 0.32f) {
                        float midD = cd - chevronSpacing * 0.5f;
                        if (midD > farCut + 2.5f && midD < nearCut - 0.8f) {
                            float extraWeight = clamp((turnA - 0.32f) / 0.38f, 0f, 1f);
                            float midFade = navFadeAt(midD, carDistToDest, maxTrailDist) * extraWeight;
                            if (midFade > 0.05f) {
                                addCurvedRoadChevron(midD, midFade, turnA, 0.92f);
                            }
                        }
                    }
                }

                // 3) Outer-corner glowing turn-guidance markers at sharp turns (>= ~24 deg).
                for (int t = 0; t < navTurnNodeCount; t++) {
                    float apexD = navDistToDest[navTurnNodeIndex[t]];
                    float turnRad = navTurnNodeRad[t];
                    if (apexD < farCut + 4f || apexD > nearCut + 9f) continue;
                    float outerSign = turnRad >= 0f ? -1f : 1f;
                    for (int m = 0; m < 3; m++) {
                        float md = apexD + (1 - m) * 4.8f;
                        if (md < farCut + 2f || md > nearCut + 5f) continue;
                        float mFade = clamp(1f - (carDistToDest - md) / (maxTrailDist * 0.85f), 0f, 1f);
                        float nearFade = clamp((carDistToDest - md - 2.0f) / 5.0f, 0f, 1f);
                        float fade = mFade * nearFade;
                        if (fade <= 0.05f) continue;
                        float wave = 0.62f + 0.38f * (0.5f + 0.5f * (float) Math.sin(navAnimTime * 7.2f - m * 1.15f));
                        addOuterTurnMarker(md, outerSign, fade * wave);
                    }
                }
            }
        }

        // 4) Destination double ground ring + smoothly fading translucent light beacon.
        float destDist = (float) Math.hypot(navDestX - carX, navDestZ - carZ);
        if (destDist < 260f) {
            float pulse = 0.90f + 0.10f * (float) Math.sin(navAnimTime * 4.2f);
            float ripplePhase = (navAnimTime * 0.65f) % 1f;
            float baseY = RoadNetwork.drivingSurfaceHeight(navDestX, navDestZ, navDestY + 1.075f);
            float innerR = 2.85f * pulse;
            float outerR = 3.95f * pulse;
            float rippleR0 = 3.6f + ripplePhase * 3.6f;
            float rippleR1 = rippleR0 + 0.55f;
            float rippleAlpha = (1f - ripplePhase) * (1f - ripplePhase) * 0.65f;
            int ringColor = navArrived ? 0xFF52F29B : 0xFFFFB240;
            int coreColor = navArrived ? 0xFFC6FFE0 : 0xFFFFEDC2;
            int segments = 24;
            for (int i = 0; i < segments; i++) {
                float a0 = (float) (i * 2.0 * Math.PI / segments);
                float a1 = (float) ((i + 1) * 2.0 * Math.PI / segments);
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                navMesh.quad(
                        navDestX + c0 * innerR, baseY + 0.12f, navDestZ + s0 * innerR,
                        navDestX + c0 * outerR, baseY + 0.12f, navDestZ + s0 * outerR,
                        navDestX + c1 * outerR, baseY + 0.12f, navDestZ + s1 * outerR,
                        navDestX + c1 * innerR, baseY + 0.12f, navDestZ + s1 * innerR,
                        coreColor, 0.88f, 2.0f);
                if (rippleAlpha > 0.03f) {
                    navMesh.quadGrad(
                            navDestX + c0 * rippleR0, baseY + 0.10f, navDestZ + s0 * rippleR0,
                            navDestX + c0 * rippleR1, baseY + 0.10f, navDestZ + s0 * rippleR1,
                            navDestX + c1 * rippleR1, baseY + 0.10f, navDestZ + s1 * rippleR1,
                            navDestX + c1 * rippleR0, baseY + 0.10f, navDestZ + s1 * rippleR0,
                            ringColor, rippleAlpha, ringColor, 0f, ringColor, 0f, ringColor, rippleAlpha, 2.0f);
                }
            }
            // Smoothly vertically fading translucent light column.
            float pillarR = 0.72f;
            float pillarH = 18.5f;
            int sides = 10;
            for (int i = 0; i < sides; i++) {
                float a0 = (float) (i * 2.0 * Math.PI / sides);
                float a1 = (float) ((i + 1) * 2.0 * Math.PI / sides);
                float x0 = navDestX + (float) Math.cos(a0) * pillarR;
                float z0 = navDestZ + (float) Math.sin(a0) * pillarR;
                float x1 = navDestX + (float) Math.cos(a1) * pillarR;
                float z1 = navDestZ + (float) Math.sin(a1) * pillarR;
                navMesh.quadGrad(
                        x0, baseY + 0.14f, z0,
                        x1, baseY + 0.14f, z1,
                        x1, baseY + pillarH, z1,
                        x0, baseY + pillarH, z0,
                        ringColor, 0.30f, ringColor, 0.30f,
                        ringColor, 0.0f, ringColor, 0.0f, 2.0f);
            }
        }

        navMesh.upload();
    }

    private int buildSmoothNavPath() {
        navSmoothCount = 0;
        navTurnNodeCount = 0;
        if (navPointCount < 2) return 0;

        appendNavSmoothPoint(navPtsX[0], navPtsY[0], navPtsZ[0]);
        for (int i = 1; i < navPointCount - 1 && navSmoothCount < NAV_SMOOTH_CAP - 8; i++) {
            float px = navPtsX[i - 1], py = navPtsY[i - 1], pz = navPtsZ[i - 1];
            float vx = navPtsX[i], vy = navPtsY[i], vz = navPtsZ[i];
            float nx = navPtsX[i + 1], ny = navPtsY[i + 1], nz = navPtsZ[i + 1];
            float inDx = vx - px, inDz = vz - pz;
            float outDx = nx - vx, outDz = nz - vz;
            float inLen = (float) Math.hypot(inDx, inDz);
            float outLen = (float) Math.hypot(outDx, outDz);
            if (inLen < 0.4f || outLen < 0.4f) {
                appendNavSmoothPoint(vx, vy, vz);
                continue;
            }
            float inUx = inDx / inLen, inUz = inDz / inLen;
            float outUx = outDx / outLen, outUz = outDz / outLen;
            float dot = clamp(inUx * outUx + inUz * outUz, -1f, 1f);
            float cross = inUx * outUz - inUz * outUx;
            float turnRad = (float) Math.atan2(cross, dot);

            if (Math.abs(turnRad) > 0.14f && inLen > 2.2f && outLen > 2.2f) {
                float r = Math.min(5.2f, Math.min(inLen, outLen) * 0.40f);
                float tIn = r / inLen;
                float tOut = r / outLen;
                float p0x = vx - inUx * r, p0y = vy - (vy - py) * tIn, p0z = vz - inUz * r;
                float p2x = vx + outUx * r, p2y = vy + (ny - vy) * tOut, p2z = vz + outUz * r;
                for (int k = 0; k <= 4; k++) {
                    float t = k * 0.25f;
                    float om = 1f - t;
                    float bx = om * om * p0x + 2f * om * t * vx + t * t * p2x;
                    float by = om * om * p0y + 2f * om * t * vy + t * t * p2y;
                    float bz = om * om * p0z + 2f * om * t * vz + t * t * p2z;
                    appendNavSmoothPoint(bx, by, bz);
                    if (k == 2 && Math.abs(turnRad) >= 0.42f && navTurnNodeCount < navTurnNodeIndex.length) {
                        navTurnNodeIndex[navTurnNodeCount] = navSmoothCount - 1;
                        navTurnNodeRad[navTurnNodeCount] = turnRad;
                        navTurnNodeCount++;
                    }
                }
            } else {
                appendNavSmoothPoint(vx, vy, vz);
                if (Math.abs(turnRad) >= 0.42f && navTurnNodeCount < navTurnNodeIndex.length) {
                    navTurnNodeIndex[navTurnNodeCount] = navSmoothCount - 1;
                    navTurnNodeRad[navTurnNodeCount] = turnRad;
                    navTurnNodeCount++;
                }
            }
        }
        appendNavSmoothPoint(navPtsX[navPointCount - 1],
                navPtsY[navPointCount - 1], navPtsZ[navPointCount - 1]);
        if (navSmoothCount < 2) return navSmoothCount;

        // Backwards cumulative arc length from the fixed destination so distances stay
        // bit-for-bit invariant as the car drives and passes waypoints.
        navDistToDest[navSmoothCount - 1] = 0f;
        for (int i = navSmoothCount - 2; i >= 0; i--) {
            float seg = (float) Math.hypot(
                    navSmoothX[i + 1] - navSmoothX[i],
                    navSmoothZ[i + 1] - navSmoothZ[i]);
            navDistToDest[i] = navDistToDest[i + 1] + seg;
        }

        // Smooth unit tangents at every node.
        for (int i = 0; i < navSmoothCount; i++) {
            float tx = 0f, tz = 0f;
            if (i > 0) {
                float dx = navSmoothX[i] - navSmoothX[i - 1];
                float dz = navSmoothZ[i] - navSmoothZ[i - 1];
                float len = (float) Math.hypot(dx, dz);
                if (len > 1e-4f) { tx += dx / len; tz += dz / len; }
            }
            if (i + 1 < navSmoothCount) {
                float dx = navSmoothX[i + 1] - navSmoothX[i];
                float dz = navSmoothZ[i + 1] - navSmoothZ[i];
                float len = (float) Math.hypot(dx, dz);
                if (len > 1e-4f) { tx += dx / len; tz += dz / len; }
            }
            float tLen = (float) Math.hypot(tx, tz);
            if (tLen > 1e-4f) {
                navTanX[i] = tx / tLen;
                navTanZ[i] = tz / tLen;
            } else {
                navTanX[i] = 0f;
                navTanZ[i] = -1f;
            }
            navTurnAlert[i] = 0f;
            navTurnSign[i] = 0f;
        }

        // Smooth turn-approach highlight envelope (32 m before apex, 11 m after apex).
        for (int t = 0; t < navTurnNodeCount; t++) {
            float apexD = navDistToDest[navTurnNodeIndex[t]];
            float rad = navTurnNodeRad[t];
            float sign = rad >= 0f ? 1f : -1f;
            float strength = clamp((Math.abs(rad) - 0.34f) / 0.85f, 0.40f, 1f);
            for (int i = 0; i < navSmoothCount; i++) {
                float delta = navDistToDest[i] - apexD;
                if (delta < -11f || delta > 32f) continue;
                float u = delta >= 0f ? 1f - delta / 32f : 1f + delta / 11f;
                float w = u * u * (3f - 2f * u) * strength;
                if (w > navTurnAlert[i]) {
                    navTurnAlert[i] = w;
                    navTurnSign[i] = sign;
                }
            }
        }
        return navSmoothCount;
    }

    private void appendNavSmoothPoint(float x, float y, float z) {
        if (navSmoothCount >= NAV_SMOOTH_CAP) return;
        if (navSmoothCount > 0) {
            float dx = x - navSmoothX[navSmoothCount - 1];
            float dz = z - navSmoothZ[navSmoothCount - 1];
            if (dx * dx + dz * dz < 0.04f) return;
        }
        navSmoothX[navSmoothCount] = x;
        navSmoothY[navSmoothCount] = y;
        navSmoothZ[navSmoothCount] = z;
        navSmoothCount++;
    }

    private float projectCarOntoNavPath(float cx, float cy, float cz) {
        float groundY = cy - 1.075f;
        float bestD2 = Float.POSITIVE_INFINITY;
        float bestDist = navDistToDest[0];
        for (int i = 0; i + 1 < navSmoothCount; i++) {
            float ax = navSmoothX[i], ay = navSmoothY[i], az = navSmoothZ[i];
            float bx = navSmoothX[i + 1], by = navSmoothY[i + 1], bz = navSmoothZ[i + 1];
            float dx = bx - ax, dz = bz - az;
            float len2 = dx * dx + dz * dz;
            float t = len2 < 1e-4f ? 0f : clamp(((cx - ax) * dx + (cz - az) * dz) / len2, 0f, 1f);
            float px = ax + dx * t;
            float py = ay + (by - ay) * t;
            float pz = az + dz * t;
            float dy = groundY - py;
            float d2 = (cx - px) * (cx - px) + (cz - pz) * (cz - pz) + 180f * dy * dy;
            if (d2 < bestD2) {
                bestD2 = d2;
                bestDist = navDistToDest[i] + (navDistToDest[i + 1] - navDistToDest[i]) * t;
            }
        }
        return bestDist;
    }

    private void sampleNavCurve(float targetDist, float[] out) {
        int last = navSmoothCount - 1;
        if (targetDist >= navDistToDest[0]) {
            out[0] = navSmoothX[0];
            out[1] = navSmoothY[0] + 1.075f;
            out[2] = navSmoothZ[0];
            out[3] = navTanX[0];
            out[4] = navTanZ[0];
            out[5] = navTurnAlert[0];
            out[6] = navTurnSign[0];
            return;
        }
        if (targetDist <= 0f) {
            out[0] = navSmoothX[last];
            out[1] = navSmoothY[last] + 1.075f;
            out[2] = navSmoothZ[last];
            out[3] = navTanX[last];
            out[4] = navTanZ[last];
            out[5] = navTurnAlert[last];
            out[6] = navTurnSign[last];
            return;
        }
        int lo = 0, hi = last - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (navDistToDest[mid + 1] > targetDist) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        float d0 = navDistToDest[lo];
        float d1 = navDistToDest[lo + 1];
        float span = d0 - d1;
        float t = span > 1e-4f ? clamp((d0 - targetDist) / span, 0f, 1f) : 0f;
        out[0] = navSmoothX[lo] + (navSmoothX[lo + 1] - navSmoothX[lo]) * t;
        out[1] = navSmoothY[lo] + (navSmoothY[lo + 1] - navSmoothY[lo]) * t + 1.075f;
        out[2] = navSmoothZ[lo] + (navSmoothZ[lo + 1] - navSmoothZ[lo]) * t;
        float tx = navTanX[lo] + (navTanX[lo + 1] - navTanX[lo]) * t;
        float tz = navTanZ[lo] + (navTanZ[lo + 1] - navTanZ[lo]) * t;
        float tLen = (float) Math.hypot(tx, tz);
        if (tLen > 1e-4f) {
            out[3] = tx / tLen;
            out[4] = tz / tLen;
        } else {
            out[3] = navTanX[lo];
            out[4] = navTanZ[lo];
        }
        out[5] = navTurnAlert[lo] + (navTurnAlert[lo + 1] - navTurnAlert[lo]) * t;
        out[6] = navTurnSign[lo] + (navTurnSign[lo + 1] - navTurnSign[lo]) * t;
    }

    private static float navFadeAt(float distToDest, float carDistToDest, float maxTrailDist) {
        float ahead = carDistToDest - distToDest;
        float nearFade = clamp((ahead - 3.4f) / 5.2f, 0f, 1f);
        float farFade = clamp((maxTrailDist - ahead) / 48f, 0f, 1f);
        return nearFade * farFade;
    }

    private static int lerpRgb(int c0, int c1, float t) {
        float k = clamp(t, 0f, 1f);
        int r0 = (c0 >>> 16) & 255, g0 = (c0 >>> 8) & 255, b0 = c0 & 255;
        int r1 = (c1 >>> 16) & 255, g1 = (c1 >>> 8) & 255, b1 = c1 & 255;
        int r = Math.round(r0 + (r1 - r0) * k);
        int g = Math.round(g0 + (g1 - g0) * k);
        int b = Math.round(b0 + (b1 - b0) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void addNavRibbonSegment(float[] a, float fadeA, float[] b, float fadeB) {
        if (fadeA <= 0.01f && fadeB <= 0.01f) return;
        float ax = a[0], aHint = a[1], az = a[2], apx = -a[4], apz = a[3], aTurn = a[5];
        float bx = b[0], bHint = b[1], bz = b[2], bpx = -b[4], bpz = b[3], bTurn = b[5];

        final float outerW = 1.44f;
        final float innerW = 0.84f;
        final float railOut = 0.88f;
        final float railIn = 0.72f;

        float ay = RoadNetwork.drivingSurfaceHeight(ax, az, aHint) + 0.095f;
        float by = RoadNetwork.drivingSurfaceHeight(bx, bz, bHint) + 0.095f;
        float ayRail = ay + 0.018f;
        float byRail = by + 0.018f;

        int fillA = lerpRgb(0xFF1CCAD4, 0xFFFF9E2C, aTurn);
        int fillB = lerpRgb(0xFF1CCAD4, 0xFFFF9E2C, bTurn);
        int railA = lerpRgb(0xFFB8FDFF, 0xFFFFE594, aTurn);
        int railB = lerpRgb(0xFFB8FDFF, 0xFFFFE594, bTurn);

        float carpetA = 0.24f * fadeA;
        float carpetB = 0.24f * fadeB;
        float skirtA = 0.30f * fadeA;
        float skirtB = 0.30f * fadeB;
        float railAlphaA = 0.82f * fadeA;
        float railAlphaB = 0.82f * fadeB;

        // Soft feathered left skirt
        navMesh.quadGrad(
                ax - apx * outerW, ay, az - apz * outerW,
                ax - apx * innerW, ay, az - apz * innerW,
                bx - bpx * innerW, by, bz - bpz * innerW,
                bx - bpx * outerW, by, bz - bpz * outerW,
                fillA, 0f, fillA, skirtA, fillB, skirtB, fillB, 0f, 2.0f);
        // Translucent center lane carpet
        navMesh.quadGrad(
                ax - apx * innerW, ay, az - apz * innerW,
                ax + apx * innerW, ay, az + apz * innerW,
                bx + bpx * innerW, by, bz + bpz * innerW,
                bx - bpx * innerW, by, bz - bpz * innerW,
                fillA, carpetA, fillA, carpetA, fillB, carpetB, fillB, carpetB, 2.0f);
        // Soft feathered right skirt
        navMesh.quadGrad(
                ax + apx * innerW, ay, az + apz * innerW,
                ax + apx * outerW, ay, az + apz * outerW,
                bx + bpx * outerW, by, bz + bpz * outerW,
                bx + bpx * innerW, by, bz + bpz * innerW,
                fillA, skirtA, fillA, 0f, fillB, 0f, fillB, skirtB, 2.0f);
        // Crisp luminous left guide rail
        navMesh.quadGrad(
                ax - apx * railOut, ayRail, az - apz * railOut,
                ax - apx * railIn, ayRail, az - apz * railIn,
                bx - bpx * railIn, byRail, bz - bpz * railIn,
                bx - bpx * railOut, byRail, bz - bpz * railOut,
                railA, railAlphaA, railA, railAlphaA, railB, railAlphaB, railB, railAlphaB, 2.0f);
        // Crisp luminous right guide rail
        navMesh.quadGrad(
                ax + apx * railIn, ayRail, az + apz * railIn,
                ax + apx * railOut, ayRail, az + apz * railOut,
                bx + bpx * railOut, byRail, bz + bpz * railOut,
                bx + bpx * railIn, byRail, bz + bpz * railIn,
                railA, railAlphaA, railA, railAlphaA, railB, railAlphaB, railB, railAlphaB, 2.0f);
    }

    /** Draws a curve-following multi-layer glowing chevron (shadow + halo + crisp core). */
    private void addCurvedRoadChevron(float centerDist, float fade, float turnAlert, float scale) {
        float tipOff = 1.38f * scale;
        float innerTipOff = 0.62f * scale;
        float wingOutBack = 0.84f * scale;
        float wingInBack = 1.38f * scale;
        float halfSpan = mix(1.38f, 1.62f, turnAlert) * scale;
        float innerSpan = halfSpan * 0.72f;

        sampleNavCurve(centerDist - tipOff, navSampleA);
        sampleNavCurve(centerDist - innerTipOff, navSampleB);
        sampleNavCurve(centerDist + wingOutBack, navSampleC);

        float tipX = navSampleA[0], tipHint = navSampleA[1], tipZ = navSampleA[2];
        float inTipX = navSampleB[0], inTipHint = navSampleB[1], inTipZ = navSampleB[2];
        float tailX = navSampleC[0], tailHint = navSampleC[1], tailZ = navSampleC[2];
        float tailDirX = navSampleC[3], tailDirZ = navSampleC[4];
        float tailPerpX = -tailDirZ, tailPerpZ = tailDirX;

        int glowColor = lerpRgb(0xFF2DD8DE, 0xFFFFA52A, turnAlert);
        int coreColor = lerpRgb(0xFFE8FFFF, 0xFFFFF4C8, turnAlert);
        float pulse = 0.88f + 0.12f * (float) Math.sin(navAnimTime * 5.2f - centerDist * 0.18f);

        // Grounding dark under-shadow for crisp daytime contrast on light asphalt.
        emitChevronLayer(tipX, tipZ, tipHint, inTipX, inTipZ, inTipHint,
                tailX, tailZ, tailHint, tailDirX, tailDirZ, tailPerpX, tailPerpZ,
                halfSpan + 0.24f * scale, innerSpan + 0.14f * scale,
                wingInBack - wingOutBack + 0.22f * scale,
                0.118f, 0xFF04131B, 0.34f * fade, 0.1f);
        // Emissive outer glow halo.
        emitChevronLayer(tipX, tipZ, tipHint, inTipX, inTipZ, inTipHint,
                tailX, tailZ, tailHint, tailDirX, tailDirZ, tailPerpX, tailPerpZ,
                halfSpan + 0.30f * scale, innerSpan + 0.18f * scale,
                wingInBack - wingOutBack + 0.28f * scale,
                0.132f, glowColor, 0.46f * fade * pulse, 2.0f);
        // Razor-sharp inner glowing chevron core.
        emitChevronLayer(tipX, tipZ, tipHint, inTipX, inTipZ, inTipHint,
                tailX, tailZ, tailHint, tailDirX, tailDirZ, tailPerpX, tailPerpZ,
                halfSpan, innerSpan, wingInBack - wingOutBack,
                0.148f, coreColor, 0.94f * fade * pulse, 2.0f);
    }

    private void emitChevronLayer(float tipX, float tipZ, float tipHint,
                                  float inTipX, float inTipZ, float inTipHint,
                                  float tailX, float tailZ, float tailHint,
                                  float dirX, float dirZ, float perpX, float perpZ,
                                  float outerSpan, float innerSpan, float backThick,
                                  float yLift, int color, float alpha, float gloss) {
        if (alpha <= 0.02f) return;
        float tipY = RoadNetwork.drivingSurfaceHeight(tipX, tipZ, tipHint) + yLift;
        float inTipY = RoadNetwork.drivingSurfaceHeight(inTipX, inTipZ, inTipHint) + yLift;
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? -1f : 1f;
            float wOutX = tailX + perpX * (side * outerSpan);
            float wOutZ = tailZ + perpZ * (side * outerSpan);
            float wInX = tailX - dirX * backThick + perpX * (side * innerSpan);
            float wInZ = tailZ - dirZ * backThick + perpZ * (side * innerSpan);
            float outY = RoadNetwork.drivingSurfaceHeight(wOutX, wOutZ, tailHint) + yLift;
            float inY = RoadNetwork.drivingSurfaceHeight(wInX, wInZ, tailHint) + yLift;
            navMesh.quadGrad(
                    tipX, tipY, tipZ,
                    wOutX, outY, wOutZ,
                    wInX, inY, wInZ,
                    inTipX, inTipY, inTipZ,
                    color, alpha, color, alpha * 0.85f, color, alpha * 0.70f, color, alpha * 0.96f,
                    gloss);
        }
    }

    /** Sleek glowing outer-corner turn board guiding the driver around sharp intersections. */
    private void addOuterTurnMarker(float distToDest, float outerSign, float alpha) {
        sampleNavCurve(distToDest, navSampleA);
        float cx = navSampleA[0], yHint = navSampleA[1], cz = navSampleA[2];
        float dirX = navSampleA[3], dirZ = navSampleA[4];
        float perpX = -dirZ, perpZ = dirX;

        float lateral = outerSign * 2.20f;
        float bx = cx + perpX * lateral;
        float bz = cz + perpZ * lateral;
        float baseY = RoadNetwork.drivingSurfaceHeight(bx, bz, yHint);

        // Board lies tangent to the outer curve edge, facing inward toward the lane.
        float halfLen = 0.95f;
        float yBot = baseY + 0.28f;
        float yTop = baseY + 1.04f;
        float yMid = (yBot + yTop) * 0.5f;
        float xBack = bx - dirX * halfLen, zBack = bz - dirZ * halfLen;
        float xFwd = bx + dirX * halfLen, zFwd = bz + dirZ * halfLen;

        // Translucent dark backing plate so the glowing turn chevron pops cleanly.
        navMesh.quad(
                xBack, yBot, zBack,
                xFwd, yBot, zFwd,
                xFwd, yTop, zFwd,
                xBack, yTop, zBack,
                0xFF06161F, 0.58f * alpha, 0.2f);

        // Glowing amber-gold chevron pointing forward along the turn curve.
        float inShiftX = -perpX * (outerSign * 0.045f);
        float inShiftZ = -perpZ * (outerSign * 0.045f);
        float tipX = bx + dirX * 0.58f + inShiftX, tipZ = bz + dirZ * 0.58f + inShiftZ;
        float inTipX = bx + dirX * 0.12f + inShiftX, inTipZ = bz + dirZ * 0.12f + inShiftZ;
        float tailOutX = bx - dirX * 0.42f + inShiftX, tailOutZ = bz - dirZ * 0.42f + inShiftZ;
        float tailInX = bx - dirX * 0.72f + inShiftX, tailInZ = bz - dirZ * 0.72f + inShiftZ;

        // Upper chevron arm
        navMesh.quad(
                tipX, yMid, tipZ,
                tailOutX, yTop - 0.10f, tailOutZ,
                tailInX, yTop - 0.10f, tailInZ,
                inTipX, yMid, inTipZ,
                0xFFFFD066, 0.95f * alpha, 2.0f);
        // Lower chevron arm
        navMesh.quad(
                tipX, yMid, tipZ,
                inTipX, yMid, inTipZ,
                tailInX, yBot + 0.10f, tailInZ,
                tailOutX, yBot + 0.10f, tailOutZ,
                0xFFFFD066, 0.95f * alpha, 2.0f);
    }

    /** A single depth-free sky triangle keeps clouds behind every world mesh. */
    private void drawSky(float horizonR, float horizonG, float horizonB) {
        drawSkyWithView(horizonR, horizonG, horizonB,
                target[0] - camera[0], target[1] - camera[1], target[2] - camera[2], true);
    }

    private void drawSkyWithView(float horizonR, float horizonG, float horizonB,
                                 float sightX, float sightY, float sightZ,
                                 boolean trackContinuousYaw) {
        gl.glDepthMask(false);
        gl.glDisable(GlApi.GL_DEPTH_TEST);
        gl.glUseProgram(skyProgram);
        gl.glUniform3f(uSkyHorizon, horizonR, horizonG, horizonB);
        gl.glUniform1f(uSkyCloud, weatherCloud);
        gl.glUniform1f(uSkyRain, weatherRain);
        gl.glUniform1f(uSkyLight, weatherLight);
        float wrappedSkyYaw = (float) Math.atan2(sightX, -sightZ);
        float skyYaw = wrappedSkyYaw;
        if (trackContinuousYaw) {
            if (skyYawReady)
                continuousSkyYaw += CameraPoseModel.shortestAngle(
                        continuousSkyYaw, wrappedSkyYaw);
            else {
                continuousSkyYaw = wrappedSkyYaw;
                skyYawReady = true;
            }
            skyYaw = continuousSkyYaw;
        }
        gl.glUniform1f(uSkyYaw, skyYaw);
        gl.glUniform1f(uSkyPitch, (float) Math.atan2(sightY,
                Math.hypot(sightX, sightZ)));
        gl.glUniform1f(uSkyTime, weatherVisualTime);
        gl.glBindVertexArray(skyVao);
        gl.glDrawArrays(GlApi.GL_TRIANGLES, 0, 3);
        gl.glBindVertexArray(0);
        gl.glEnable(GlApi.GL_DEPTH_TEST);
        gl.glDepthMask(true);
    }

    private void initRearViewMirrorResources() {
        mirrorProgram = createProgram(MIRROR_VERTEX_SHADER, MIRROR_FRAGMENT_SHADER);
        uMirrorMvp = gl.glGetUniformLocation(mirrorProgram, "uMvp");
        uMirrorTex = gl.glGetUniformLocation(mirrorProgram, "uMirrorTex");
        uMirrorTint = gl.glGetUniformLocation(mirrorProgram, "uTintStrength");

        int[] rearFbo = createMirrorFramebuffer(MIRROR_WIDTH, MIRROR_HEIGHT);
        mirrorFbo = rearFbo[0];
        mirrorTex = rearFbo[1];
        mirrorDepthRb = rearFbo[2];
        for (int side = 0; side < 2; side++) {
            int[] sideFbo = createMirrorFramebuffer(SIDE_MIRROR_WIDTH, SIDE_MIRROR_HEIGHT);
            sideMirrorFbos[side] = sideFbo[0];
            sideMirrorTexs[side] = sideFbo[1];
            sideMirrorDepthRbs[side] = sideFbo[2];
        }

        // Unit quad in NDC [-1..1] with horizontally flipped U (real mirror reflection).
        float[] virtualQuad = {
                -1f, -1f, 0f, 1f, 0f,
                 1f, -1f, 0f, 0f, 0f,
                 1f,  1f, 0f, 0f, 1f,
                -1f, -1f, 0f, 1f, 0f,
                 1f,  1f, 0f, 0f, 1f,
                -1f,  1f, 0f, 1f, 1f
        };
        int[] vPair = uploadMirrorQuad(virtualQuad);
        virtualMirrorVao = vPair[0];
        virtualMirrorVbo = vPair[1];

        // 3D cockpit mirror glass quads aligned with each vehicle's interior housing.
        float[][] specs = {
                { 0.00f, 1.575f, -0.599f, 0.122f, 0.0335f }, // Sedan
                { 0.00f, 1.662f, -0.555f, 0.122f, 0.0335f }, // Utility
                {-0.02f, 1.350f, -0.302f, 0.105f, 0.0270f }  // Coupe / GT
        };
        for (int type = 0; type < VCOUNT; type++) {
            int style = VehicleCatalog.styleOf(type);
            float cx = specs[style][0];
            float cy = specs[style][1];
            float z = specs[style][2];
            float hw = specs[style][3];
            float hh = specs[style][4];
            float[] quad = {
                    cx - hw, cy - hh, z, 1f, 0f,
                    cx + hw, cy - hh, z, 0f, 0f,
                    cx + hw, cy + hh, z, 0f, 1f,
                    cx - hw, cy - hh, z, 1f, 0f,
                    cx + hw, cy + hh, z, 0f, 1f,
                    cx - hw, cy + hh, z, 1f, 1f
            };
            int[] pair = uploadMirrorQuad(quad);
            cockpitMirrorVaos[type] = pair[0];
            cockpitMirrorVbos[type] = pair[1];

            float[] sideSpec = SIDE_MIRROR_SPECS[type];
            for (int side = 0; side < 2; side++) {
                float sx = (side == 0 ? -1f : 1f) * sideSpec[0];
                float sy = sideSpec[1];
                float sz = sideSpec[2];
                float shw = sideSpec[3];
                float shh = sideSpec[4];
                float[] sideQuad = {
                        sx - shw, sy - shh, sz, 1f, 0f,
                        sx + shw, sy - shh, sz, 0f, 0f,
                        sx + shw, sy + shh, sz, 0f, 1f,
                        sx - shw, sy - shh, sz, 1f, 0f,
                        sx + shw, sy + shh, sz, 0f, 1f,
                        sx - shw, sy + shh, sz, 1f, 1f
                };
                int[] sPair = uploadMirrorQuad(sideQuad);
                cockpitSideMirrorVaos[type][side] = sPair[0];
                cockpitSideMirrorVbos[type][side] = sPair[1];
            }

            // Flexbody live mirror quads mounted directly on each car's REAL 3D rear-view & wing mirrors
            VehicleCatalog.Entry e = VehicleCatalog.get(type);
            float[] flexRearQuad = {
                    e.rearMirrorX - e.rearMirrorHalfW, e.rearMirrorY - e.rearMirrorHalfH, e.rearMirrorZ, 1f, 0f,
                    e.rearMirrorX + e.rearMirrorHalfW, e.rearMirrorY - e.rearMirrorHalfH, e.rearMirrorZ, 0f, 0f,
                    e.rearMirrorX + e.rearMirrorHalfW, e.rearMirrorY + e.rearMirrorHalfH, e.rearMirrorZ, 0f, 1f,
                    e.rearMirrorX - e.rearMirrorHalfW, e.rearMirrorY - e.rearMirrorHalfH, e.rearMirrorZ, 1f, 0f,
                    e.rearMirrorX + e.rearMirrorHalfW, e.rearMirrorY + e.rearMirrorHalfH, e.rearMirrorZ, 0f, 1f,
                    e.rearMirrorX - e.rearMirrorHalfW, e.rearMirrorY + e.rearMirrorHalfH, e.rearMirrorZ, 1f, 1f
            };
            int[] frPair = uploadMirrorQuad(flexRearQuad);
            flexCockpitMirrorVaos[type] = frPair[0];
            flexCockpitMirrorVbos[type] = frPair[1];

            for (int side = 0; side < 2; side++) {
                float sx = (side == 0 ? -1f : 1f) * e.mirrorAbsX;
                float sy = e.mirrorY;
                float sz = e.mirrorZ;
                float shw = e.mirrorHalfW;
                float shh = e.mirrorHalfH;
                float[] fSideQuad = {
                        sx - shw, sy - shh, sz, 1f, 0f,
                        sx + shw, sy - shh, sz, 0f, 0f,
                        sx + shw, sy + shh, sz, 0f, 1f,
                        sx - shw, sy - shh, sz, 1f, 0f,
                        sx + shw, sy + shh, sz, 0f, 1f,
                        sx - shw, sy + shh, sz, 1f, 1f
                };
                int[] fsPair = uploadMirrorQuad(fSideQuad);
                flexCockpitSideMirrorVaos[type][side] = fsPair[0];
                flexCockpitSideMirrorVbos[type][side] = fsPair[1];
            }
        }
    }

    private int[] createMirrorFramebuffer(int fbWidth, int fbHeight) {
        int tex = gl.glGenTexture();
        gl.glBindTexture(GlApi.GL_TEXTURE_2D, tex);
        gl.glTexImage2DEmpty(GlApi.GL_TEXTURE_2D, 0, GlApi.GL_RGBA,
                fbWidth, fbHeight, GlApi.GL_RGBA, GlApi.GL_UNSIGNED_BYTE);
        gl.glTexParameteri(GlApi.GL_TEXTURE_2D, GlApi.GL_TEXTURE_MIN_FILTER, GlApi.GL_LINEAR);
        gl.glTexParameteri(GlApi.GL_TEXTURE_2D, GlApi.GL_TEXTURE_MAG_FILTER, GlApi.GL_LINEAR);
        gl.glTexParameteri(GlApi.GL_TEXTURE_2D, GlApi.GL_TEXTURE_WRAP_S, GlApi.GL_CLAMP_TO_EDGE);
        gl.glTexParameteri(GlApi.GL_TEXTURE_2D, GlApi.GL_TEXTURE_WRAP_T, GlApi.GL_CLAMP_TO_EDGE);
        gl.glBindTexture(GlApi.GL_TEXTURE_2D, 0);

        int depthRb = gl.glGenRenderbuffer();
        gl.glBindRenderbuffer(GlApi.GL_RENDERBUFFER, depthRb);
        gl.glRenderbufferStorage(GlApi.GL_RENDERBUFFER, GlApi.GL_DEPTH_COMPONENT16,
                fbWidth, fbHeight);
        gl.glBindRenderbuffer(GlApi.GL_RENDERBUFFER, 0);

        int fbo = gl.glGenFramebuffer();
        gl.glBindFramebuffer(GlApi.GL_FRAMEBUFFER, fbo);
        gl.glFramebufferTexture2D(GlApi.GL_FRAMEBUFFER, GlApi.GL_COLOR_ATTACHMENT0,
                GlApi.GL_TEXTURE_2D, tex, 0);
        gl.glFramebufferRenderbuffer(GlApi.GL_FRAMEBUFFER, GlApi.GL_DEPTH_ATTACHMENT,
                GlApi.GL_RENDERBUFFER, depthRb);
        if (gl.glCheckFramebufferStatus(GlApi.GL_FRAMEBUFFER) != GlApi.GL_FRAMEBUFFER_COMPLETE) {
            gl.glBindFramebuffer(GlApi.GL_FRAMEBUFFER, 0);
            gl.glDeleteFramebuffer(fbo);
            gl.glDeleteRenderbuffer(depthRb);
            gl.glDeleteTexture(tex);
            return new int[]{0, 0, 0};
        }
        gl.glBindFramebuffer(GlApi.GL_FRAMEBUFFER, 0);
        return new int[]{fbo, tex, depthRb};
    }

    private int[] uploadMirrorQuad(float[] data) {
        int vao = gl.glGenVertexArray();
        int vbo = gl.glGenBuffer();
        gl.glBindVertexArray(vao);
        gl.glBindBuffer(GlApi.GL_ARRAY_BUFFER, vbo);
        gl.glBufferDataFloats(GlApi.GL_ARRAY_BUFFER, data, data.length, GlApi.GL_STATIC_DRAW);
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, 3, GlApi.GL_FLOAT, false, 5 * 4, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, 2, GlApi.GL_FLOAT, false, 5 * 4, 3 * 4);
        gl.glBindVertexArray(0);
        return new int[]{vao, vbo};
    }

    /** Lightweight offscreen rear-facing pass into a 360x100 FBO for center mirror views. */
    private void renderRearViewMirror(float horizonR, float horizonG, float horizonB) {
        boolean flex = hasFlexbody[vehicleType];
        VehicleCatalog.Entry entry = VehicleCatalog.get(vehicleType);
        float camY = flex ? (entry.roofHeight - 0.12f) : (vehicleType == 1 ? 1.72f : vehicleType == 2 ? 1.40f : 1.56f);
        float camZ = flex ? (entry.bodyRearZ * 0.62f) : 1.35f;
        transformCarPoint(0f, camY, camZ, mirrorCam);
        transformCarPoint(0f, camY - 0.14f, 18f, mirrorTarget);
        renderMirrorScene(mirrorFbo, MIRROR_WIDTH, MIRROR_HEIGHT, 32f,
                horizonR, horizonG, horizonB);
    }

    /** Offscreen wing-mirror pass for left (side=0) or right (side=1) side mirror. */
    private void renderSideMirror(int side, float horizonR, float horizonG, float horizonB) {
        float s = side == 0 ? -1f : 1f;
        boolean flex = hasFlexbody[vehicleType];
        VehicleCatalog.Entry entry = VehicleCatalog.get(vehicleType);
        float[] spec = SIDE_MIRROR_SPECS[vehicleType];
        float doorDamage = side == 0 ? leftDoorDamage : rightDoorDamage;
        float camX = s * ((flex ? entry.mirrorAbsX : spec[0]) + 0.09f);
        float camY = (flex ? entry.mirrorY : spec[1]) + 0.02f;
        float camZ = (flex ? entry.mirrorZ : spec[2]) + 0.10f;
        // BeamNG-style outward blind-spot aim; door damage subtly deflects the mirror downward/outward.
        float outward = s * (1.85f + doorDamage * 1.4f);
        float drop = 0.16f + doorDamage * 1.2f;
        transformCarPoint(camX, camY, camZ, mirrorCam);
        transformCarPoint(camX + outward, camY - drop, camZ + 18f, mirrorTarget);
        // Driver side (left) is flatter for accurate distance judgement; passenger side (right) is wider convex.
        float fov = side == 0 ? 38f : 44f;
        renderMirrorScene(sideMirrorFbos[side], SIDE_MIRROR_WIDTH, SIDE_MIRROR_HEIGHT, fov,
                horizonR, horizonG, horizonB);
    }

    private void renderMirrorScene(int fbo, int fbWidth, int fbHeight, float fov,
                                   float horizonR, float horizonG, float horizonB) {
        if (cameraMode == 2) {
            mirrorUp[0] = carModel[4];
            mirrorUp[1] = carModel[5];
            mirrorUp[2] = carModel[6];
        } else {
            mirrorUp[0] = 0f;
            mirrorUp[1] = 1f;
            mirrorUp[2] = 0f;
        }
        Mat4.setLookAtM(mirrorView, 0,
                mirrorCam[0], mirrorCam[1], mirrorCam[2],
                mirrorTarget[0], mirrorTarget[1], mirrorTarget[2],
                mirrorUp[0], mirrorUp[1], mirrorUp[2]);
        Mat4.perspectiveM(mirrorProjection, 0, fov,
                (float) fbWidth / fbHeight, 0.25f, 135f);
        Mat4.multiplyMM(viewProjection, 0, mirrorProjection, 0, mirrorView, 0);

        gl.glBindFramebuffer(GlApi.GL_FRAMEBUFFER, fbo);
        gl.glViewport(0, 0, fbWidth, fbHeight);
        gl.glClearColor(horizonR, horizonG, horizonB, 1f);
        gl.glClear(GlApi.GL_COLOR_BUFFER_BIT | GlApi.GL_DEPTH_BUFFER_BIT);
        if (graphics.skyAndWeather > GraphicsSettings.LOW) {
            drawSkyWithView(horizonR, horizonG, horizonB,
                    mirrorTarget[0] - mirrorCam[0],
                    mirrorTarget[1] - mirrorCam[1],
                    mirrorTarget[2] - mirrorCam[2], false);
        }

        gl.glUseProgram(program);
        gl.glUniform1f(uAlpha, 1f);
        gl.glUniform3f(uCamera, mirrorCam[0], mirrorCam[1], mirrorCam[2]);
        float visibility = clamp(weatherVisibility / 4300f, 0f, 1f);
        gl.glUniform1f(uFog, 125f * (.54f + .46f * visibility) * (1f - .23f * weatherRain));
        gl.glUniform3f(uFogColor, horizonR, horizonG, horizonB);
        gl.glUniform1f(uLight, weatherLight);
        gl.glUniform1f(uWetness, asphaltWetness);
        gl.glUniform1f(uHeadlightPower, 0f);
        gl.glUniform1f(uTaillightPower, 0f);

        Mat4.setIdentityM(model, 0);
        for (int i = 0; i < terrainTiles.length; i++) {
            if (terrainTileVisible(terrainTileXs[i], terrainTileZs[i])) {
                draw(terrainTiles[i], model, 1f, 1f, 1f);
            }
        }
        if (!RoadNetwork.isCircuitMap()) {
            for (Mesh detailTile : highwayDetailTiles) {
                draw(detailTile, model, 1f, 1f, 1f);
            }
        }
        draw(details, model, 1f, 1f, 1f);
        float nightBuildingGlow = clamp((.52f - weatherLight) / .20f, 0f, 1f);
        if (nightBuildingGlow > .01f && worldNightGlow != null && worldNightGlow.count > 0) {
            gl.glDepthMask(false);
            gl.glBlendFunc(GlApi.GL_SRC_ALPHA, GlApi.GL_ONE);
            gl.glUniform1f(uAlpha, nightBuildingGlow);
            draw(worldNightGlow, model, 1f, 1f, 1f);
            gl.glUniform1f(uAlpha, 1f);
            gl.glBlendFunc(GlApi.GL_SRC_ALPHA, GlApi.GL_ONE_MINUS_SRC_ALPHA);
            gl.glDepthMask(true);
        }
        if (!RoadNetwork.isCircuitMap()) {
            drawCityChunks(model, carX, carZ, 520f);
        }

        if (!RoadNetwork.isCircuitMap()) for (int i = 0; i < Simulation.OBSTACLES.length; i++) {
            Simulation.Obstacle obstacle = Simulation.OBSTACLES[i];
            if (!obstacleActive[i]) continue;
            float dx = obstacleX[i] - carX, dz = obstacleZ[i] - carZ;
            if (dx * dx + dz * dz > 110f * 110f) continue;
            Mesh prop = obstacle.kind == Simulation.Obstacle.CRATE ? crate :
                    obstacle.kind == Simulation.Obstacle.BARREL ? barrel :
                    obstacle.kind == Simulation.Obstacle.CONE ? trafficCone :
                    obstacle.kind == Simulation.Obstacle.BREAKABLE_BARRIER
                            ? breakableBarrier :
                    obstacle.kind == Simulation.Obstacle.ROAD_SIGN ? roadSign :
                    obstacle.kind == Simulation.Obstacle.WOOD_FENCE ? woodFence :
                    obstacle.kind == Simulation.Obstacle.LIGHT_POLE ? lightPole :
                    obstacle.kind == Simulation.Obstacle.GUARDRAIL ? guardrail : null;
            if (prop == null) continue;
            boolean fixture = obstacle.kind >= Simulation.Obstacle.ROAD_SIGN;
            Mat4.setIdentityM(model, 0);
            Mat4.translateM(model, 0, obstacleX[i],
                    Simulation.terrainHeight(obstacleX[i], obstacleZ[i]), obstacleZ[i]);
            float damage = fixture ? 1f - clamp(obstacleIntegrity[i], 0f, 1f) : 0f;
            if (fixture) {
                if (obstacleX[i] < 0f) Mat4.rotateM(model, 0, 180f, 0f, 1f, 0f);
                float tilt = obstacle.kind == Simulation.Obstacle.LIGHT_POLE ? 31f :
                        obstacle.kind == Simulation.Obstacle.ROAD_SIGN ? 23f : 11f;
                Mat4.rotateM(model, 0, damage * tilt, 0f, 0f, 1f);
            }
            float tint = 1f - .30f * damage;
            draw(prop, model, tint, tint, tint);
        }

        drawTraffic();
        drawRemotePlayers();
        drawDetachedBumpers();
        drawDetachedWheels();
        int paint = paintColor != 0 ? paintColor : PALETTE[Math.floorMod(paintIndex, PALETTE.length)];
        drawDetachedPanels(((paint >>> 16) & 255) / 255f,
                ((paint >>> 8) & 255) / 255f, (paint & 255) / 255f);
    }

    private float[] sideMirrorMatrix(int side) {
        float doorDamage = side == 0 ? leftDoorDamage : rightDoorDamage;
        if (doorDamage <= 0.04f) return carModel;
        float s = side == 0 ? -1f : 1f;
        boolean flex = hasFlexbody[vehicleType];
        VehicleCatalog.Entry entry = VehicleCatalog.get(vehicleType);
        float[] spec = SIDE_MIRROR_SPECS[vehicleType];
        float px = s * ((flex ? entry.mirrorAbsX : spec[0]) - 0.08f);
        float py = flex ? entry.mirrorY : spec[1];
        float pz = flex ? entry.mirrorZ : spec[2];
        System.arraycopy(carModel, 0, sideMirrorModel, 0, 16);
        Mat4.translateM(sideMirrorModel, 0, px, py, pz);
        Mat4.rotateM(sideMirrorModel, 0, -s * doorDamage * 14f, 0f, 0f, 1f);
        Mat4.rotateM(sideMirrorModel, 0, s * doorDamage * 10f, 0f, 1f, 0f);
        Mat4.translateM(sideMirrorModel, 0, -px, -py, -pz);
        return sideMirrorModel;
    }

    private void drawCockpitSideMirror(int side, float[] modelMatrix) {
        int vao = hasFlexbody[vehicleType] ? flexCockpitSideMirrorVaos[vehicleType][side]
                : cockpitSideMirrorVaos[vehicleType][side];
        if (vao == 0) return;
        Mat4.multiplyMM(mirrorMatrix, 0, viewProjection, 0, modelMatrix, 0);
        gl.glUseProgram(mirrorProgram);
        gl.glUniformMatrix4fv(uMirrorMvp, mirrorMatrix);
        gl.glUniform1f(uMirrorTint, 0.26f);
        gl.glActiveTexture(GlApi.GL_TEXTURE0);
        gl.glBindTexture(GlApi.GL_TEXTURE_2D, sideMirrorTexs[side]);
        gl.glUniform1i(uMirrorTex, 0);
        gl.glBindVertexArray(vao);
        gl.glDrawArrays(GlApi.GL_TRIANGLES, 0, 6);
        gl.glBindVertexArray(0);
        gl.glBindTexture(GlApi.GL_TEXTURE_2D, 0);
        gl.glUseProgram(program);
    }

    private void drawCockpitRearViewMirror() {
        int vao = hasFlexbody[vehicleType] ? flexCockpitMirrorVaos[vehicleType]
                : cockpitMirrorVaos[vehicleType];
        if (vao == 0) return;
        Mat4.multiplyMM(mirrorMatrix, 0, viewProjection, 0, carModel, 0);
        gl.glUseProgram(mirrorProgram);
        gl.glUniformMatrix4fv(uMirrorMvp, mirrorMatrix);
        gl.glUniform1f(uMirrorTint, 0.30f);
        gl.glActiveTexture(GlApi.GL_TEXTURE0);
        gl.glBindTexture(GlApi.GL_TEXTURE_2D, mirrorTex);
        gl.glUniform1i(uMirrorTex, 0);
        gl.glBindVertexArray(vao);
        gl.glDrawArrays(GlApi.GL_TRIANGLES, 0, 6);
        gl.glBindVertexArray(0);
        gl.glBindTexture(GlApi.GL_TEXTURE_2D, 0);
        gl.glUseProgram(program);
    }

    private void drawVirtualRearViewMirror() {
        if (virtualMirrorVao == 0) return;
        if (!HudOverlay.computeVirtualMirrorNdc(width, height,
                safeLeftPixels, safeTopPixels, safeRightPixels, safeBottomPixels,
                virtualMirrorOffsetX, virtualMirrorOffsetY, mirrorNdc)) {
            return;
        }
        float cx = (mirrorNdc[0] + mirrorNdc[2]) * 0.5f;
        float sx = (mirrorNdc[2] - mirrorNdc[0]) * 0.5f;
        float cy = (mirrorNdc[1] + mirrorNdc[3]) * 0.5f;
        float sy = (mirrorNdc[3] - mirrorNdc[1]) * 0.5f;
        Mat4.setIdentityM(mirrorMatrix, 0);
        mirrorMatrix[0] = sx;
        mirrorMatrix[5] = sy;
        mirrorMatrix[12] = cx;
        mirrorMatrix[13] = cy;

        gl.glDisable(GlApi.GL_DEPTH_TEST);
        gl.glDepthMask(false);
        gl.glUseProgram(mirrorProgram);
        gl.glUniformMatrix4fv(uMirrorMvp, mirrorMatrix);
        gl.glUniform1f(uMirrorTint, 0.22f);
        gl.glActiveTexture(GlApi.GL_TEXTURE0);
        gl.glBindTexture(GlApi.GL_TEXTURE_2D, mirrorTex);
        gl.glUniform1i(uMirrorTex, 0);
        gl.glBindVertexArray(virtualMirrorVao);
        gl.glDrawArrays(GlApi.GL_TRIANGLES, 0, 6);
        gl.glBindVertexArray(0);
        gl.glBindTexture(GlApi.GL_TEXTURE_2D, 0);
        gl.glDepthMask(true);
        gl.glEnable(GlApi.GL_DEPTH_TEST);
    }

    private static final String MIRROR_VERTEX_SHADER =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPosition;\n" +
            "layout(location=1) in vec2 aUv;\n" +
            "uniform mat4 uMvp;\n" +
            "out vec2 vUv;\n" +
            "void main(){vUv=aUv;gl_Position=uMvp*vec4(aPosition,1.0);}\n";
    private static final String MIRROR_FRAGMENT_SHADER =
            "#version 300 es\nprecision highp float;\n" +
            "in vec2 vUv;\n" +
            "uniform sampler2D uMirrorTex;\n" +
            "uniform float uTintStrength;\n" +
            "out vec4 fragColor;\n" +
            "void main(){vec3 col=texture(uMirrorTex,vUv).rgb;" +
            "vec2 edge=abs(vUv-0.5)*2.0;" +
            "float vig=1.0-smoothstep(0.72,1.05,max(edge.x,edge.y))*0.18;" +
            "vec3 tinted=mix(col,col*vec3(0.92,0.98,1.02),uTintStrength);" +
            "fragColor=vec4(tinted*vig,1.0);}\n";

    private static final String SKY_VERTEX_SHADER =
            "#version 300 es\n" +
            "out vec2 vUv;\n" +
            "void main(){vec2 p=vec2(gl_VertexID==1?3.0:-1.0,gl_VertexID==2?3.0:-1.0);" +
            "vUv=p*0.5+0.5;gl_Position=vec4(p,1.0,1.0);}\n";
    private static final String SKY_FRAGMENT_SHADER =
            "#version 300 es\nprecision highp float;\n" +
            "in vec2 vUv;uniform vec3 uHorizon;uniform float uCloud,uRain,uYaw,uPitch,uTime,uLight;" +
            "out vec4 fragColor;\n" +
            "void main(){float h=clamp(vUv.y+uPitch*0.52,0.0,1.0);" +
            "float day=clamp((uLight-0.10)/0.58,0.0,1.0);" +
            "vec3 daytime=mix(vec3(0.36,0.58,0.79),vec3(0.34,0.42,0.51),uCloud);" +
            "vec3 highSky=mix(vec3(0.008,0.018,0.050),daytime,day);" +
            "vec3 color=mix(uHorizon,highSky,smoothstep(0.0,0.95,h));" +
            "float x=(vUv.x-0.5)*5.5+uYaw*0.9+uTime*0.012;" +
            "float y=h*7.0;" +
            "float billow=0.48+0.22*sin(x*2.1+sin(y*1.3))" +
            "+0.18*sin(x*3.7-y*1.6)+0.12*sin(x*6.1+y*2.4);" +
            "float cloud=smoothstep(0.42,0.73,billow)*uCloud" +
            "*smoothstep(0.20,0.46,h)*0.76;" +
            "vec3 dayCloud=mix(vec3(0.85,0.88,0.88),vec3(0.48,0.54,0.59),uRain);" +
            "vec3 cloudColor=mix(vec3(0.055,0.070,0.093),dayCloud,day);" +
            "fragColor=vec4(mix(color,cloudColor,cloud),1.0);}\n";

    private static final String VERTEX_SHADER =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPosition;\n" +
            "layout(location=1) in vec3 aNormal;\n" +
            "layout(location=2) in vec4 aColor;\n" +
            "layout(location=3) in float aGloss;\n" +
            "uniform mat4 uMvp; uniform mat4 uModel; uniform vec3 uTint; uniform float uAlpha;\n" +
            "out vec3 vPosition; out vec3 vNormal; out vec4 vColor; out float vGloss;\n" +
            "void main(){vec4 world=uModel*vec4(aPosition,1.0);vPosition=world.xyz;" +
            "vNormal=normalize(mat3(uModel)*aNormal);vColor=vec4(aColor.rgb*uTint,aColor.a*uAlpha);" +
            "vGloss=aGloss;gl_Position=uMvp*vec4(aPosition,1.0);}\n";
    private static final String FRAGMENT_SHADER =
            "#version 300 es\nprecision highp float;\n" +
            "in vec3 vPosition;in vec3 vNormal;in vec4 vColor;in float vGloss;\n" +
            "uniform vec3 uCamera,uFogColor,uHeadlightOrigin,uHeadlightDirection,uTaillightOrigin;" +
            "uniform float uFogEnd,uLight,uWetness,uHeadlightPower,uTaillightPower;" +
            "out vec4 fragColor;\n" +
            "void main(){vec3 n=normalize(vNormal)*(gl_FrontFacing?1.0:-1.0);" +
            "vec3 sun=normalize(vec3(-0.45,0.78,0.36));float diffuse=max(dot(n,sun),0.0);" +
            "vec3 viewDir=normalize(uCamera-vPosition);vec3 halfVec=normalize(viewDir+sun);" +
            "float viewDist=length(vPosition-uCamera);" +
            "float isTerrain=1.0-step(-0.45,vGloss);" +
            "float isRoad=(1.0-step(0.0,vGloss))*(1.0-isTerrain);" +
            "float emissive=step(1.5,vGloss);" +
            "float road=isRoad*uWetness;" +
            "float grainFade=1.0-smoothstep(22.0,98.0,viewDist);" +
            "vec3 albedo=vColor.rgb;" +
            "float puddle=0.0;" +
            "if(isRoad>0.5){" +
            "float fine=fract(sin(dot(floor(vPosition.xz*15.5),vec2(12.9898,78.233)))*43758.5453);" +
            "float med=fract(sin(dot(floor(vPosition.xz*3.4),vec2(39.346,11.135)))*24634.6345);" +
            "float patchN=sin(vPosition.x*0.21+sin(vPosition.z*0.13))*cos(vPosition.z*0.17-vPosition.x*0.09);" +
            "puddle=smoothstep(0.18,0.78,patchN*0.5+0.5)*uWetness;" +
            "albedo*=(0.91+0.11*fine*grainFade+0.065*med*grainFade+0.045*patchN);" +
            "albedo*=(1.0-road*(0.24+0.13*puddle));}" +
            "else if(isTerrain>0.5){" +
            "float fine=fract(sin(dot(floor(vPosition.xz*19.0),vec2(12.9898,78.233)))*43758.5453);" +
            "float clump=fract(sin(dot(floor(vPosition.xz*4.2),vec2(39.346,11.135)))*24634.6345);" +
            "float wave=sin(vPosition.x*0.16+sin(vPosition.z*0.11))*cos(vPosition.z*0.14-vPosition.x*0.08);" +
            "albedo*=(0.89+0.13*fine*grainFade+0.085*clump*grainFade+0.045*wave);" +
            "albedo*=(1.0-0.14*uWetness);}" +
            "float rawGloss=emissive>0.5?0.05:(isTerrain>0.5?0.035:abs(vGloss));" +
            "float gloss=clamp(rawGloss+road*(0.21+0.40*puddle),0.0,1.0);" +
            "float spec=pow(max(dot(n,halfVec),0.0),mix(7.0,52.0,gloss))*gloss*0.50;" +
            "float ndv=max(dot(n,viewDir),0.0);" +
            "float clearcoat=(1.0-isRoad)*smoothstep(0.55,0.95,gloss)*pow(1.0-ndv,3.4)*0.30;" +
            "vec3 skyRefl=mix(vec3(0.32,0.38,0.46),vec3(0.86,0.92,1.0),clamp(n.y*0.5+0.5,0.0,1.0));" +
            "float beam=0.0;" +
            "if(uHeadlightPower>0.0){vec3 fromLamp=vPosition-uHeadlightOrigin;" +
            "float distanceToLamp=length(fromLamp);" +
            "float cone=dot(normalize(fromLamp),uHeadlightDirection);" +
            "beam=smoothstep(0.86,0.985,cone)" +
            "*pow(max(0.0,1.0-distanceToLamp/54.0),1.4)*uHeadlightPower;}" +
            "float tailGlow=0.0;" +
            "if(uTaillightPower>0.0){vec3 fromTail=vPosition-uTaillightOrigin;" +
            "float distTail=length(fromTail);" +
            "float rearCone=smoothstep(0.05,0.58,dot(normalize(fromTail),-uHeadlightDirection));" +
            "tailGlow=rearCone*pow(max(0.0,1.0-distTail/7.2),2.8)*uTaillightPower*(0.55+0.85*road);}" +
            "vec3 hemi=mix(vec3(0.41,0.44,0.49),vec3(0.54,0.57,0.61),n.y*0.5+0.5);" +
            "vec3 lit=albedo*uLight*(hemi+0.64*diffuse)" +
            "+albedo*vec3(0.96,0.97,1.0)*beam*2.05" +
            "+(albedo*0.85+vec3(0.15,0.02,0.01))*vec3(1.0,0.09,0.06)*tailGlow*0.68" +
            "+vec3(spec*(uLight*0.56+beam))+skyRefl*clearcoat*max(uLight,0.35);" +
            "if(emissive>0.5){if(vGloss>2.2){vec3 emitted=albedo*(vGloss-2.0);" +
            "lit=emitted/(vec3(1.0)+emitted*0.18)*1.18;}" +
            "else{float glow=mix(0.48,1.25,1.0-clamp(uLight,0.0,1.0));lit=max(lit,albedo*glow);}}" +
            "float fog=smoothstep(uFogEnd*0.47,uFogEnd,viewDist);" +
            "fragColor=vec4(mix(lit,uFogColor,fog),vColor.a);}\n";

    private int createProgram(String vertex, String fragment) {
        int vs = compile(GlApi.GL_VERTEX_SHADER, vertex);
        int fs = compile(GlApi.GL_FRAGMENT_SHADER, fragment);
        int program = gl.glCreateProgram();
        gl.glAttachShader(program, vs);
        gl.glAttachShader(program, fs);
        gl.glLinkProgram(program);
        if (!gl.glGetProgramLinkStatus(program))
            throw new IllegalStateException("OpenGL link: " + gl.glGetProgramInfoLog(program));
        gl.glDeleteShader(vs); gl.glDeleteShader(fs);
        return program;
    }

    private int compile(int kind, String source) {
        int shader = gl.glCreateShader(kind);
        gl.glShaderSource(shader, source);
        gl.glCompileShader(shader);
        if (!gl.glGetShaderCompileStatus(shader))
            throw new IllegalStateException("OpenGL shader: " + gl.glGetShaderInfoLog(shader));
        return shader;
    }

    private static long uptimeMillis() { return System.nanoTime() / 1_000_000L; }
    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private static int clampUpgrade(int level) { return Math.max(0, Math.min(5, level)); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static final class Impact {
        final float x, y, z, radius, depth, nx, ny, nz;
        Impact(Simulation.DamageEvent e) {
            x = (float) e.localX; y = (float) e.localY; z = (float) e.localZ;
            radius = (float) e.radius; depth = (float) e.depth;
            nx = (float) e.normalX; ny = (float) e.normalY; nz = (float) e.normalZ;
        }
        Impact(float[] packed, int offset) {
            x = packed[offset]; y = packed[offset + 1]; z = packed[offset + 2];
            radius = packed[offset + 3]; depth = packed[offset + 4];
            nx = packed[offset + 5]; ny = packed[offset + 6]; nz = packed[offset + 7];
        }
    }

    /** Immutable for the GL frame after copying mutable physics fields under the sim lock. */
    private static final class TrafficSnapshot {
        float x, y, z, yaw, pitch, roll, speedKmh, wheelSpin, damage;
        float prevX, prevY, prevZ, prevYaw, prevPitch, prevRoll, prevWheelSpin;
        int paintIndex;
        int vehicleTypeOverride = -1;
        boolean active, brakeLight, racing, prevValid;
    }

    private static final class SkidSegment {
        float x0,y0,z0,x1,y1,z1,born;
        boolean pavement;
    }

    private static final class Particle {
        float x,y,z,vx,vy,vz,life,maxLife,size,intensity;
        int type,bounces;
    }

    private static final class SprayParticle {
        float x,y,z,vx,vy,vz,life,maxLife,size,alpha;
        int color;
        byte kind; // 0 = soft mist puff, 1 = arcing water droplet streak
    }

    /** One reused VBO each for ground marks and camera-facing particles. */
    private static final class EffectMesh {
        private static final float[] PUFF_COS = {1f, 0.5f, -0.5f, -1f, -0.5f, 0.5f};
        private static final float[] PUFF_SIN = {0f, 0.8660254f, 0.8660254f, 0f, -0.8660254f, -0.8660254f};
        final GlApi gl;
        final float[] values;
        final int capacity;
        int count,vao,vbo;

        EffectMesh(GlApi gl, int capacity) {
            this.gl=gl;
            this.capacity=capacity;
            values=new float[capacity*STRIDE];
            vao=gl.glGenVertexArray();
            gl.glBindVertexArray(vao);
            vbo=gl.glGenBuffer();
            gl.glBindBuffer(GlApi.GL_ARRAY_BUFFER,vbo);
            gl.glBufferDataEmpty(GlApi.GL_ARRAY_BUFFER,values.length*4,GlApi.GL_DYNAMIC_DRAW);
            gl.glEnableVertexAttribArray(0);
            gl.glVertexAttribPointer(0,3,GlApi.GL_FLOAT,false,BYTES,0);
            gl.glEnableVertexAttribArray(1);
            gl.glVertexAttribPointer(1,3,GlApi.GL_FLOAT,false,BYTES,3*4);
            gl.glEnableVertexAttribArray(2);
            gl.glVertexAttribPointer(2,4,GlApi.GL_FLOAT,false,BYTES,6*4);
            gl.glEnableVertexAttribArray(3);
            gl.glVertexAttribPointer(3,1,GlApi.GL_FLOAT,false,BYTES,10*4);
            gl.glBindVertexArray(0);
        }

        void begin() {count=0;}

        void quad(float ax,float ay,float az,float bx,float by,float bz,
                  float cx,float cy,float cz,float dx,float dy,float dz,
                  int color,float alpha,float gloss) {
            quadGrad(ax,ay,az,bx,by,bz,cx,cy,cz,dx,dy,dz,
                    color,alpha,color,alpha,color,alpha,color,alpha,gloss);
        }

        void softPuff(float cx,float cy,float cz,
                      float rx,float ry,float rz,
                      float ux,float uy,float uz,
                      int color,float alpha,float gloss) {
            if(count+18>capacity || alpha<=0.002f) return;
            for(int k=0;k<6;k++) {
                int k1=(k+1)%6;
                float c0=PUFF_COS[k],s0=PUFF_SIN[k];
                float c1=PUFF_COS[k1],s1=PUFF_SIN[k1];
                vertex(cx,cy,cz,0f,1f,0f,color,alpha,gloss);
                vertex(cx+rx*c0+ux*s0,cy+ry*c0+uy*s0,cz+rz*c0+uz*s0,
                        0f,1f,0f,color,0f,gloss);
                vertex(cx+rx*c1+ux*s1,cy+ry*c1+uy*s1,cz+rz*c1+uz*s1,
                        0f,1f,0f,color,0f,gloss);
            }
        }

        void quadGrad(float ax,float ay,float az,float bx,float by,float bz,
                      float cx,float cy,float cz,float dx,float dy,float dz,
                      int ca,float aa,int cb,float ab,int cc,float ac,int cd,float ad,
                      float gloss) {
            if(count+6>capacity) return;
            float ux=bx-ax,uy=by-ay,uz=bz-az;
            float vx=cx-ax,vy=cy-ay,vz=cz-az;
            float nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
            float inv=1f/((float)Math.sqrt(nx*nx+ny*ny+nz*nz)+1e-6f);
            nx*=inv;ny*=inv;nz*=inv;
            vertex(ax,ay,az,nx,ny,nz,ca,aa,gloss);
            vertex(bx,by,bz,nx,ny,nz,cb,ab,gloss);
            vertex(cx,cy,cz,nx,ny,nz,cc,ac,gloss);
            vertex(ax,ay,az,nx,ny,nz,ca,aa,gloss);
            vertex(cx,cy,cz,nx,ny,nz,cc,ac,gloss);
            vertex(dx,dy,dz,nx,ny,nz,cd,ad,gloss);
        }

        private void vertex(float x,float y,float z,float nx,float ny,float nz,
                            int color,float alpha,float gloss) {
            int i=count*STRIDE;
            values[i]=x;values[i+1]=y;values[i+2]=z;
            values[i+3]=nx;values[i+4]=ny;values[i+5]=nz;
            values[i+6]=((color>>>16)&255)/255f;
            values[i+7]=((color>>>8)&255)/255f;
            values[i+8]=(color&255)/255f;
            values[i+9]=alpha;values[i+10]=gloss;
            count++;
        }

        void upload() {
            if(count==0) return;
            int floats=count*STRIDE;
            gl.glBindBuffer(GlApi.GL_ARRAY_BUFFER,vbo);
            gl.glBufferSubDataFloats(GlApi.GL_ARRAY_BUFFER,0,values,floats);
        }
    }

    private static final class Mesh {
        final float[] rest;
        final float[] data;
        final int count;
        final boolean dynamic;
        byte[] panelRegions;
        int[] sourceVertices;
        boolean smoothFlexbody;
        int vao, vbo;
        Mesh(float[] vertices, boolean dynamic) {
            // Immutable scenery needs only a GPU buffer after upload. Keeping
            // CPU copies for 25 streamed terrain tiles multiplies their memory.
            this.rest = dynamic ? vertices : null;
            this.data = dynamic ? vertices.clone() : null;
            this.count = vertices.length / STRIDE;
            this.dynamic = dynamic;
        }
        void configurePanelRegions(int type) {
            if (!dynamic) return;
            panelRegions = new byte[count / 3];
            for (int tri = 0, i = 0; i < rest.length; tri++, i += STRIDE * 3) {
                float x = (rest[i] + rest[i + STRIDE] + rest[i + STRIDE * 2]) / 3f;
                float y = (rest[i + 1] + rest[i + STRIDE + 1]
                        + rest[i + STRIDE * 2 + 1]) / 3f;
                float z = (rest[i + 2] + rest[i + STRIDE + 2]
                        + rest[i + STRIDE * 2 + 2]) / 3f;
                panelRegions[tri] = (byte) BodyPanelRegion.at(type, x, y, z);
            }
        }
        void deform(GlApi gl, ArrayList<Impact> impacts, float[] structural, int hiddenPanelMask) {
            if (!dynamic) return;
            System.arraycopy(rest, 0, data, 0, rest.length);
            for (Impact impact : impacts) {
                float radius = Math.max(.08f, impact.radius);
                float inv = 1f / (radius * radius);
                float inwardX = -Math.signum(impact.x) * Math.min(1f, Math.abs(impact.x) / .8f);
                float inwardZ = -Math.signum(impact.z) * Math.min(1f, Math.abs(impact.z) / 1.7f);
                float inwardY = impact.y > 1.25f ? -1f : impact.y < .45f ? .2f : 0f;
                float nlen = (float) Math.sqrt(inwardX * inwardX + inwardY * inwardY + inwardZ * inwardZ);
                if (nlen < .1f) {
                    inwardX = -impact.nx; inwardY = -impact.ny; inwardZ = -impact.nz;
                    nlen = (float) Math.sqrt(inwardX * inwardX + inwardY * inwardY + inwardZ * inwardZ) + 1e-4f;
                }
                inwardX /= nlen; inwardY /= nlen; inwardZ /= nlen;
                float d = clamp(impact.depth, .012f, .68f) * .48f;
                for (int i = 0; i < data.length; i += STRIDE) {
                    float dx = rest[i] - impact.x, dy = rest[i + 1] - 1.075f - impact.y, dz = rest[i + 2] - impact.z;
                    float q = (dx * dx + dy * dy + dz * dz) * inv;
                    if (q >= 1f) continue;
                    float falloff = (1f - q) * (1f - q);
                    // A narrow, uneven ridge forms around the compressed
                    // center. Its amplitude is tied to physical dent depth.
                    float ring = clamp(1f - Math.abs(q - .35f) / .20f, 0f, 1f);
                    float asymmetry = .45f + .55f
                            * clamp(Math.abs(dx - dz * .43f) / radius, 0f, 1f);
                    float compression = d * (falloff - .16f * ring * asymmetry);
                    data[i] += inwardX * compression;
                    data[i + 1] += inwardY * compression;
                    data[i + 2] += inwardZ * compression;
                    float crease = 1f - .22f * falloff - .11f * ring * asymmetry;
                    data[i + 6] *= crease; data[i + 7] *= crease; data[i + 8] *= crease;
                }
            }
            for (int i = 0, j = 0; i < data.length; i += STRIDE, j += 3) {
                int source = sourceVertices == null ? j : sourceVertices[i / STRIDE] * 3;
                if (source + 2 < structural.length) {
                    // Anti-spiking clamp keeps imported flexbody meshes crumpled instead of exploding
                    data[i] += clamp(structural[source], -.58f, .58f);
                    data[i + 1] += clamp(structural[source + 1], -.58f, .58f);
                    data[i + 2] += clamp(structural[source + 2], -.58f, .58f);
                }
            }
            for (int i = 0; i < data.length; i += STRIDE * 3) {
                if (smoothFlexbody) {
                    float move = 0f;
                    for (int k = 0; k < 3; k++) {
                        int j = i + k * STRIDE;
                        float dx = data[j] - rest[j], dy = data[j + 1] - rest[j + 1], dz = data[j + 2] - rest[j + 2];
                        move = Math.max(move, Math.abs(dx) + Math.abs(dy) + Math.abs(dz));
                    }
                    if (move < 0.004f) continue; // Keep pristine smooth curved normals on undamaged panels!
                    float creaseBlend = clamp((move - 0.004f) / 0.095f, 0f, 0.88f);
                    float ax = data[i + STRIDE] - data[i], ay = data[i + STRIDE + 1] - data[i + 1], az = data[i + STRIDE + 2] - data[i + 2];
                    float bx = data[i + STRIDE * 2] - data[i], by = data[i + STRIDE * 2 + 1] - data[i + 1], bz = data[i + STRIDE * 2 + 2] - data[i + 2];
                    float fnx = ay * bz - az * by, fny = az * bx - ax * bz, fnz = ax * by - ay * bx;
                    float flen = (float) Math.sqrt(fnx * fnx + fny * fny + fnz * fnz) + 1e-7f;
                    fnx /= flen; fny /= flen; fnz /= flen;
                    for (int k = 0; k < 3; k++) {
                        int j = i + k * STRIDE;
                        float nx = rest[j + 3] + (fnx - rest[j + 3]) * creaseBlend;
                        float ny = rest[j + 4] + (fny - rest[j + 4]) * creaseBlend;
                        float nz = rest[j + 5] + (fnz - rest[j + 5]) * creaseBlend;
                        float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-7f;
                        data[j + 3] = nx / nl; data[j + 4] = ny / nl; data[j + 5] = nz / nl;
                    }
                } else {
                    float ax = data[i + STRIDE] - data[i], ay = data[i + STRIDE + 1] - data[i + 1], az = data[i + STRIDE + 2] - data[i + 2];
                    float bx = data[i + STRIDE * 2] - data[i], by = data[i + STRIDE * 2 + 1] - data[i + 1], bz = data[i + STRIDE * 2 + 2] - data[i + 2];
                    float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
                    float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-7f;
                    nx /= length; ny /= length; nz /= length;
                    for (int k = 0; k < 3; k++) {
                        int j = i + k * STRIDE;
                        data[j + 3] = nx; data[j + 4] = ny; data[j + 5] = nz;
                    }
                }
            }
            if (hiddenPanelMask != 0 && panelRegions != null) {
                for (int tri = 0, i = 0; tri < panelRegions.length;
                     tri++, i += STRIDE * 3) {
                    int region = panelRegions[tri];
                    if (region < 0 || (hiddenPanelMask & (1 << region)) == 0) continue;
                    // A degenerate triangle writes no depth and exposes the
                    // engine bay, bed, or cabin behind the detached panel.
                    for (int vertex = 1; vertex < 3; vertex++) {
                        int j = i + vertex * STRIDE;
                        data[j] = data[i];
                        data[j + 1] = data[i + 1];
                        data[j + 2] = data[i + 2];
                    }
                }
            }
            gl.glBindBuffer(GlApi.GL_ARRAY_BUFFER, vbo);
            gl.glBufferSubDataFloats(GlApi.GL_ARRAY_BUFFER, 0, data, data.length);
        }
        static Mesh cloneDynamic(GlApi gl, Mesh template) {
            Mesh mesh = new Mesh(template.rest, true);
            mesh.panelRegions = template.panelRegions;
        mesh.smoothFlexbody = template.smoothFlexbody;
            if (template.rest.length == 0) return mesh;
            mesh.vao = gl.glGenVertexArray();
            gl.glBindVertexArray(mesh.vao);
            mesh.vbo = gl.glGenBuffer();
            gl.glBindBuffer(GlApi.GL_ARRAY_BUFFER, mesh.vbo);
            gl.glBufferDataFloats(GlApi.GL_ARRAY_BUFFER, mesh.data, mesh.data.length,
                    GlApi.GL_DYNAMIC_DRAW);
            gl.glEnableVertexAttribArray(0); gl.glVertexAttribPointer(0, 3, GlApi.GL_FLOAT, false, BYTES, 0);
            gl.glEnableVertexAttribArray(1); gl.glVertexAttribPointer(1, 3, GlApi.GL_FLOAT, false, BYTES, 3 * 4);
            gl.glEnableVertexAttribArray(2); gl.glVertexAttribPointer(2, 4, GlApi.GL_FLOAT, false, BYTES, 6 * 4);
            gl.glEnableVertexAttribArray(3); gl.glVertexAttribPointer(3, 1, GlApi.GL_FLOAT, false, BYTES, 10 * 4);
            gl.glBindVertexArray(0);
            return mesh;
        }
        /** Deforms a remote peer body shell using its 6 synced BeamNG damage regions and detached panel bitmask. */
        void deformRegions(GlApi gl, float[] regions, int hiddenPanelMask) {
            if (!dynamic || rest == null || regions == null || regions.length < 6) return;
            System.arraycopy(rest, 0, data, 0, rest.length);
            float rFront = clamp(regions[0], 0f, 1f);
            float rRear = clamp(regions[1], 0f, 1f);
            float rLeft = clamp(regions[2], 0f, 1f);
            float rRight = clamp(regions[3], 0f, 1f);
            float rRoof = clamp(regions[4], 0f, 1f);
            float rHood = clamp(regions[5], 0f, 1f);
            for (int i = 0; i < data.length; i += STRIDE) {
                float x = rest[i];
                float y = rest[i + 1];
                float z = rest[i + 2];
                float dx = 0f, dy = 0f, dz = 0f, crease = 0f;
                float ripple = (float) Math.sin(x * 7.3f + z * 5.1f + y * 4.7f);
                if (rFront > 0.02f && z < -0.55f) {
                    float w = clamp((-z - 0.55f) / 1.85f, 0f, 1f);
                    w *= w;
                    dz += rFront * 0.44f * w * (0.85f + 0.15f * ripple);
                    dy += rFront * 0.08f * w * ripple;
                    dx -= Math.signum(x) * rFront * 0.09f * w;
                    crease = Math.max(crease, rFront * w);
                }
                if (rRear > 0.02f && z > 0.55f) {
                    float w = clamp((z - 0.55f) / 1.95f, 0f, 1f);
                    w *= w;
                    dz -= rRear * 0.42f * w * (0.85f + 0.15f * ripple);
                    dy += rRear * 0.07f * w * ripple;
                    dx -= Math.signum(x) * rRear * 0.08f * w;
                    crease = Math.max(crease, rRear * w);
                }
                if (rLeft > 0.02f && x < -0.40f) {
                    float w = clamp((-x - 0.40f) / 0.65f, 0f, 1f);
                    dx += rLeft * 0.34f * w * (0.82f + 0.18f * ripple);
                    dy += rLeft * 0.05f * w * ripple;
                    crease = Math.max(crease, rLeft * w);
                }
                if (rRight > 0.02f && x > 0.40f) {
                    float w = clamp((x - 0.40f) / 0.65f, 0f, 1f);
                    dx -= rRight * 0.34f * w * (0.82f + 0.18f * ripple);
                    dy += rRight * 0.05f * w * ripple;
                    crease = Math.max(crease, rRight * w);
                }
                if (rRoof > 0.02f && y > 1.32f) {
                    float w = clamp((y - 1.32f) / 0.55f, 0f, 1f);
                    dy -= rRoof * 0.32f * w * (0.85f + 0.15f * ripple);
                    dx += rRoof * 0.08f * w * ripple;
                    crease = Math.max(crease, rRoof * w);
                }
                if (rHood > 0.02f && z < -0.55f && z > -2.35f && y > 0.88f && Math.abs(x) < 0.90f) {
                    float mid = 1f - Math.abs(z + 1.45f) / 0.90f;
                    if (mid > 0f) {
                        dy += rHood * 0.17f * mid * mid;
                        crease = Math.max(crease, rHood * mid * 0.8f);
                    }
                }
                if (crease > 0.005f) {
                    data[i] = x + dx;
                    data[i + 1] = y + dy;
                    data[i + 2] = z + dz;
                    float shade = 1f - 0.24f * clamp(crease, 0f, 1f);
                    data[i + 6] *= shade;
                    data[i + 7] *= shade;
                    data[i + 8] *= shade;
                }
            }
            for (int i = 0; i < data.length; i += STRIDE * 3) {
                float ax = data[i + STRIDE] - data[i], ay = data[i + STRIDE + 1] - data[i + 1], az = data[i + STRIDE + 2] - data[i + 2];
                float bx = data[i + STRIDE * 2] - data[i], by = data[i + STRIDE * 2 + 1] - data[i + 1], bz = data[i + STRIDE * 2 + 2] - data[i + 2];
                float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
                float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-7f;
                nx /= length; ny /= length; nz /= length;
                for (int k = 0; k < 3; k++) {
                    int j = i + k * STRIDE;
                    data[j + 3] = nx; data[j + 4] = ny; data[j + 5] = nz;
                }
            }
            if (hiddenPanelMask != 0 && panelRegions != null) {
                for (int tri = 0, i = 0; tri < panelRegions.length; tri++, i += STRIDE * 3) {
                    int region = panelRegions[tri];
                    if (region < 0 || (hiddenPanelMask & (1 << region)) == 0) continue;
                    for (int vertex = 1; vertex < 3; vertex++) {
                        int j = i + vertex * STRIDE;
                        data[j] = data[i];
                        data[j + 1] = data[i + 1];
                        data[j + 2] = data[i + 2];
                    }
                }
            }
            gl.glBindBuffer(GlApi.GL_ARRAY_BUFFER, vbo);
            gl.glBufferSubDataFloats(GlApi.GL_ARRAY_BUFFER, 0, data, data.length);
        }
        void dispose(GlApi gl) {
            if (vbo != 0) gl.glDeleteBuffer(vbo);
            if (vao != 0) gl.glDeleteVertexArray(vao);
            vbo = vao = 0;
        }
    }

    private static final class Builder {
        static final int BODY = 0, GLASS = 1, TRIM = 2;
        private float[] values = new float[4096];
        private int size;
        private int[] sourceVertices;
        Builder selectCockpitFront(int type) {
            Builder selected = new Builder();
            selected.sourceVertices = new int[size / STRIDE];
            float frontEdge = type == 1 ? -1.13f : type == 2 ? -.99f : -.96f;
            for (int i = 0; i < size; i += STRIDE * 3) {
                float z = (values[i + 2] + values[i + STRIDE + 2]
                        + values[i + STRIDE * 2 + 2]) / 3f;
                if (z >= frontEdge) continue;
                for (int vertex = 0; vertex < 3; vertex++) {
                    int source = i + vertex * STRIDE;
                    selected.sourceVertices[selected.size / STRIDE] = source / STRIDE;
                    for (int component = 0; component < STRIDE; component++)
                        selected.put(values[source + component]);
                }
            }
            return selected;
        }
        Builder selectPanel(int type, int requestedRegion, int kind, boolean centered) {
            Builder selected = new Builder();
            float cx = centered ? panelCenterX(type, requestedRegion) : 0f;
            float cy = centered ? panelCenterY(type, requestedRegion) : 0f;
            float cz = centered ? panelCenterZ(type, requestedRegion) : 0f;
            for (int i = 0; i < size; i += STRIDE * 3) {
                float x = (values[i] + values[i + STRIDE]
                        + values[i + STRIDE * 2]) / 3f;
                float y = (values[i + 1] + values[i + STRIDE + 1]
                        + values[i + STRIDE * 2 + 1]) / 3f;
                float z = (values[i + 2] + values[i + STRIDE + 2]
                        + values[i + STRIDE * 2 + 2]) / 3f;
                int region = kind == BODY ? BodyPanelRegion.at(type, x, y, z)
                        : kind == GLASS ? BodyPanelRegion.sideGlassAt(type, x, y, z)
                        : trimPanelRegion(type, x, y, z);
                if (region != requestedRegion) continue;
                for (int vertex = 0; vertex < 3; vertex++) {
                    int source = i + vertex * STRIDE;
                    for (int component = 0; component < STRIDE; component++) {
                        float value = values[source + component];
                        if (centered) {
                            if (component == 0) value -= cx;
                            else if (component == 1) value -= cy;
                            else if (component == 2) value -= cz;
                        }
                        selected.put(value);
                    }
                }
            }
            return selected;
        }
        private void put(float f) {
            if (size == values.length) {
                float[] grown = new float[values.length * 2];
                System.arraycopy(values, 0, grown, 0, size);
                values = grown;
            }
            values[size++] = f;
        }
        void tri(float[] a, float[] b, float[] c, int color, float alpha, float gloss) {
            float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
            float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
            nx /= l; ny /= l; nz /= l;
            vertex(a, nx, ny, nz, color, alpha, gloss);
            vertex(b, nx, ny, nz, color, alpha, gloss);
            vertex(c, nx, ny, nz, color, alpha, gloss);
        }
        void quad(float[] a, float[] b, float[] c, float[] d, int color, float alpha, float gloss) {
            tri(a, b, c, color, alpha, gloss);
            tri(a, c, d, color, alpha, gloss);
        }
        void vertex(float[] p, float nx, float ny, float nz, int color, float alpha, float gloss) {
            put(p[0]); put(p[1]); put(p[2]);
            put(nx); put(ny); put(nz);
            put((color >>> 16 & 255) / 255f);
            put((color >>> 8 & 255) / 255f);
            put((color & 255) / 255f);
            put(alpha); put(gloss);
        }
        void box(float x, float y, float z, float sx, float sy, float sz, int color, float gloss) {
            float xl = x - sx / 2f, xr = x + sx / 2f;
            float yb = y - sy / 2f, yt = y + sy / 2f;
            float zn = z - sz / 2f, zf = z + sz / 2f;
            quad(p(xl,yb,zn),p(xr,yb,zn),p(xr,yt,zn),p(xl,yt,zn),color,1,gloss);
            quad(p(xr,yb,zf),p(xl,yb,zf),p(xl,yt,zf),p(xr,yt,zf),color,1,gloss);
            quad(p(xl,yb,zf),p(xl,yb,zn),p(xl,yt,zn),p(xl,yt,zf),color,1,gloss);
            quad(p(xr,yb,zn),p(xr,yb,zf),p(xr,yt,zf),p(xr,yt,zn),color,1,gloss);
            quad(p(xl,yt,zn),p(xr,yt,zn),p(xr,yt,zf),p(xl,yt,zf),color,1,gloss);
            quad(p(xl,yb,zf),p(xr,yb,zf),p(xr,yb,zn),p(xl,yb,zn),color,1,gloss);
        }
        void orientedBox(float cx, float cy, float cz, float yaw,
                         float sx, float sy, float sz, int color, float gloss) {
            float hx = sx * 0.5f, hy = sy * 0.5f, hz = sz * 0.5f;
            float c = (float) Math.cos(yaw), s = (float) Math.sin(yaw);
            float rx = c, rz = s;
            float fx = -s, fz = c;
            float[] p000 = p(cx - rx * hx - fx * hz, cy - hy, cz - rz * hx - fz * hz);
            float[] p100 = p(cx + rx * hx - fx * hz, cy - hy, cz + rz * hx - fz * hz);
            float[] p110 = p(cx + rx * hx - fx * hz, cy + hy, cz + rz * hx - fz * hz);
            float[] p010 = p(cx - rx * hx - fx * hz, cy + hy, cz - rz * hx - fz * hz);
            float[] p001 = p(cx - rx * hx + fx * hz, cy - hy, cz - rz * hx + fz * hz);
            float[] p101 = p(cx + rx * hx + fx * hz, cy - hy, cz + rz * hx + fz * hz);
            float[] p111 = p(cx + rx * hx + fx * hz, cy + hy, cz + rz * hx + fz * hz);
            float[] p011 = p(cx - rx * hx + fx * hz, cy + hy, cz - rz * hx + fz * hz);
            quad(p000, p100, p110, p010, color, 1f, gloss);
            quad(p101, p001, p011, p111, color, 1f, gloss);
            quad(p001, p000, p010, p011, color, 1f, gloss);
            quad(p100, p101, p111, p110, color, 1f, gloss);
            quad(p010, p110, p111, p011, color, 1f, gloss);
            quad(p001, p101, p100, p000, color, 1f, gloss);
        }
        void cylinder(float x, float y, float z, float radius, float length, int segments, int color, boolean xAxis, float gloss) {
            for (int i = 0; i < segments; i++) {
                double a = 2 * Math.PI * i / segments, b = 2 * Math.PI * (i + 1) / segments;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                float cb = (float) Math.cos(b), sb = (float) Math.sin(b);
                if (xAxis) {
                    float xa = x - length / 2, xb = x + length / 2;
                    quad(p(xa,y+ca*radius,z+sa*radius),p(xb,y+ca*radius,z+sa*radius),p(xb,y+cb*radius,z+sb*radius),p(xa,y+cb*radius,z+sb*radius),color,1,gloss);
                    tri(p(xa,y,z),p(xa,y+cb*radius,z+sb*radius),p(xa,y+ca*radius,z+sa*radius),color,1,gloss);
                    tri(p(xb,y,z),p(xb,y+ca*radius,z+sa*radius),p(xb,y+cb*radius,z+sb*radius),color,1,gloss);
                } else {
                    float ya = y - length / 2, yb = y + length / 2;
                    quad(p(x+ca*radius,ya,z+sa*radius),p(x+cb*radius,ya,z+sb*radius),p(x+cb*radius,yb,z+sb*radius),p(x+ca*radius,yb,z+sa*radius),color,1,gloss);
                    tri(p(x,ya,z),p(x+ca*radius,ya,z+sa*radius),p(x+cb*radius,ya,z+sb*radius),color,1,gloss);
                    tri(p(x,yb,z),p(x+cb*radius,yb,z+sb*radius),p(x+ca*radius,yb,z+sa*radius),color,1,gloss);
                }
            }
        }
        float[] toArray() {
            float[] out = new float[size];
            System.arraycopy(values, 0, out, 0, size);
            return out;
        }
        void ledTube(float[] a, float[] b, float halfH, float halfD, int color, float gloss) {
            float[] a0 = p(a[0], a[1] - halfH, a[2] + halfD);
            float[] a1 = p(a[0], a[1] + halfH, a[2] + halfD);
            float[] a2 = p(a[0], a[1] + halfH, a[2] - halfD);
            float[] a3 = p(a[0], a[1] - halfH, a[2] - halfD);
            float[] b0 = p(b[0], b[1] - halfH, b[2] + halfD);
            float[] b1 = p(b[0], b[1] + halfH, b[2] + halfD);
            float[] b2 = p(b[0], b[1] + halfH, b[2] - halfD);
            float[] b3 = p(b[0], b[1] - halfH, b[2] - halfD);
            quad(a0, b0, b1, a1, color, 1f, gloss);
            quad(b3, a3, a2, b2, color, 1f, gloss);
            quad(a1, b1, b2, a2, color, 1f, gloss);
            quad(a3, b3, b0, a0, color, 1f, gloss);
        }
        void glowDisc(float cx, float cy, float cz,
                      float ux, float uy, float uz,
                      float vx, float vy, float vz,
                      float rx, float ry,
                      int centerColor, float centerAlpha,
                      int midColor, float midAlpha, int segments, float gloss) {
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
            nx /= nl; ny /= nl; nz /= nl;
            float[] c = p(cx, cy, cz);
            for (int i = 0; i < segments; i++) {
                double a0 = 2.0 * Math.PI * i / segments;
                double a1 = 2.0 * Math.PI * (i + 1) / segments;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float[] m0 = p(cx + (ux * c0 * rx + vx * s0 * ry) * 0.42f,
                        cy + (uy * c0 * rx + vy * s0 * ry) * 0.42f,
                        cz + (uz * c0 * rx + vz * s0 * ry) * 0.42f);
                float[] m1 = p(cx + (ux * c1 * rx + vx * s1 * ry) * 0.42f,
                        cy + (uy * c1 * rx + vy * s1 * ry) * 0.42f,
                        cz + (uz * c1 * rx + vz * s1 * ry) * 0.42f);
                float[] o0 = p(cx + ux * c0 * rx + vx * s0 * ry,
                        cy + uy * c0 * rx + vy * s0 * ry,
                        cz + uz * c0 * rx + vz * s0 * ry);
                float[] o1 = p(cx + ux * c1 * rx + vx * s1 * ry,
                        cy + uy * c1 * rx + vy * s1 * ry,
                        cz + uz * c1 * rx + vz * s1 * ry);
                vertex(c, nx, ny, nz, centerColor, centerAlpha, gloss);
                vertex(m0, nx, ny, nz, midColor, midAlpha, gloss);
                vertex(m1, nx, ny, nz, midColor, midAlpha, gloss);
                vertex(m0, nx, ny, nz, midColor, midAlpha, gloss);
                vertex(o0, nx, ny, nz, midColor, 0f, gloss);
                vertex(o1, nx, ny, nz, midColor, 0f, gloss);
                vertex(m0, nx, ny, nz, midColor, midAlpha, gloss);
                vertex(o1, nx, ny, nz, midColor, 0f, gloss);
                vertex(m1, nx, ny, nz, midColor, midAlpha, gloss);
            }
        }
        void glowBeamCone(float sx, float sy, float sz,
                          float ex, float ey, float ez,
                          float startRx, float startRy,
                          float endRx, float endRy,
                          int color, float startAlpha, int segments, float gloss) {
            for (int i = 0; i < segments; i++) {
                double a0 = 2.0 * Math.PI * i / segments;
                double a1 = 2.0 * Math.PI * (i + 1) / segments;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float[] p0 = p(sx + c0 * startRx, sy + s0 * startRy, sz);
                float[] p1 = p(sx + c1 * startRx, sy + s1 * startRy, sz);
                float[] q0 = p(ex + c0 * endRx, ey + s0 * endRy, ez);
                float[] q1 = p(ex + c1 * endRx, ey + s1 * endRy, ez);
                vertex(p0, 0f, 1f, 0f, color, startAlpha, gloss);
                vertex(q0, 0f, 1f, 0f, color, 0f, gloss);
                vertex(q1, 0f, 1f, 0f, color, 0f, gloss);
                vertex(p0, 0f, 1f, 0f, color, startAlpha, gloss);
                vertex(q1, 0f, 1f, 0f, color, 0f, gloss);
                vertex(p1, 0f, 1f, 0f, color, startAlpha, gloss);
            }
        }
        Mesh upload(GlApi gl, boolean dynamic) {
            float[] out = new float[size];
            System.arraycopy(values, 0, out, 0, size);
            Mesh mesh = new Mesh(out, dynamic);
            mesh.sourceVertices = sourceVertices;
            if (size == 0) return mesh;
            mesh.vao = gl.glGenVertexArray();
            gl.glBindVertexArray(mesh.vao);
            mesh.vbo = gl.glGenBuffer();
            gl.glBindBuffer(GlApi.GL_ARRAY_BUFFER, mesh.vbo);
            gl.glBufferDataFloats(GlApi.GL_ARRAY_BUFFER, out, size,
                    dynamic ? GlApi.GL_DYNAMIC_DRAW : GlApi.GL_STATIC_DRAW);
            gl.glEnableVertexAttribArray(0); gl.glVertexAttribPointer(0, 3, GlApi.GL_FLOAT, false, BYTES, 0);
            gl.glEnableVertexAttribArray(1); gl.glVertexAttribPointer(1, 3, GlApi.GL_FLOAT, false, BYTES, 3 * 4);
            gl.glEnableVertexAttribArray(2); gl.glVertexAttribPointer(2, 4, GlApi.GL_FLOAT, false, BYTES, 6 * 4);
            gl.glEnableVertexAttribArray(3); gl.glVertexAttribPointer(3, 1, GlApi.GL_FLOAT, false, BYTES, 10 * 4);
            gl.glBindVertexArray(0);
            return mesh;
        }
    }

    private static float[] p(float x, float y, float z) { return new float[]{x, y, z}; }

    // A five-by-five tile cache follows the player. Only the entering row or
    /** Rebuilds world meshes and invalidates streamed terrain tiles when switching maps. */
    private void syncLoadedMap() {
        int wanted = RoadNetwork.activeMap();
        if (wanted == loadedMapId) return;
        loadedMapId = wanted;
        for (Mesh old : terrainTiles) if (old != null) old.dispose(gl);
        terrainTiles = new Mesh[0];
        terrainTileXs = terrainTileZs = new int[0];
        terrainCenterTileX = terrainCenterTileZ = Integer.MIN_VALUE;
        terrainQuality = -1;
        terrainRadius = -1;
        for (Mesh old : highwayDetailTiles) if (old != null) old.dispose(gl);
        highwayDetailTiles = new Mesh[0];
        highwayDetailTileZs = new int[0];
        highwayDetailsTileZ = Integer.MIN_VALUE;
        highwayDetailsQuality = -1;
        highwayDetailsRadius = -1;
        if (details != null) details.dispose(gl);
        if (worldNightGlow != null) worldNightGlow.dispose(gl);
        details = (RoadNetwork.isCircuitMap()
                ? buildNurburgringGpDetails() : buildDetails()).upload(gl, false);
        worldNightGlow = (RoadNetwork.isCircuitMap()
                ? buildNurburgringGpNightGlow() : new Builder()).upload(gl, false);
        for (SkidSegment skid : skidSegments) skid.born = -1000f;
        for (Particle particle : particles) particle.life = 0f;
        for (SprayParticle spray : sprayParticles) spray.life = 0f;
        smoothCarVelValid = false;
        cameraReady = false;
    }

    // column is rebuilt, so the highway can continue for kilometres with a
    // fixed draw distance and without allocating a giant world mesh.
    private void streamTerrain(float x, float z) {
        int centerX = Math.round(x / TERRAIN_TILE_SIZE);
        int centerZ = Math.round(z / TERRAIN_TILE_SIZE);
        GraphicsSettings gfx = graphics;
        int wantedTerrainQuality = Math.max(0, Math.min(2, gfx.terrainDetail));
        int wantedRadius = gfx.terrainTileRadius();
        int wantedDetailRadius = gfx.highwayDetailRadius();
        int wantedDetailQuality = (wantedTerrainQuality << 4)
                | Math.max(0, Math.min(2, gfx.worldScenery));
        boolean terrainDirty = centerX != terrainCenterTileX
                || centerZ != terrainCenterTileZ
                || wantedTerrainQuality != terrainQuality
                || wantedRadius != terrainRadius;
        if (terrainDirty) {
            Mesh[] previous = terrainTiles;
            int[] previousXs = terrainTileXs, previousZs = terrainTileZs;
            boolean reuse = wantedTerrainQuality == terrainQuality;
            int span = wantedRadius * 2 + 1;
            int count = span * span;
            Mesh[] next = new Mesh[count];
            int[] nextXs = new int[count], nextZs = new int[count];
            int index = 0;
            for (int dz = -wantedRadius; dz <= wantedRadius; dz++) {
                for (int dx = -wantedRadius; dx <= wantedRadius; dx++) {
                    int tx = centerX + dx, tz = centerZ + dz;
                    Mesh existing = null;
                    if (reuse) for (int i = 0; i < previous.length; i++) {
                        if (previous[i] != null && previousXs[i] == tx && previousZs[i] == tz) {
                            existing = previous[i];
                            previous[i] = null;
                            break;
                        }
                    }
                    next[index] = existing == null
                            ? buildTerrainTile(tx, tz, wantedTerrainQuality).upload(gl, false)
                            : existing;
                    nextXs[index] = tx;
                    nextZs[index] = tz;
                    index++;
                }
            }
            for (Mesh old : previous) if (old != null) old.dispose(gl);
            terrainTiles = next;
            terrainTileXs = nextXs;
            terrainTileZs = nextZs;
            terrainCenterTileX = centerX;
            terrainCenterTileZ = centerZ;
            terrainQuality = wantedTerrainQuality;
            terrainRadius = wantedRadius;
        }
        if (!RoadNetwork.isCircuitMap()
                && (centerZ != highwayDetailsTileZ || highwayDetailTiles.length == 0
                || wantedDetailQuality != highwayDetailsQuality
                || wantedDetailRadius != highwayDetailsRadius)) {
            Mesh[] previousDetails = highwayDetailTiles;
            int[] previousDetailZs = highwayDetailTileZs;
            int detailSpan = wantedDetailRadius * 2 + 1;
            Mesh[] nextDetails = new Mesh[detailSpan];
            int[] nextDetailZs = new int[detailSpan];
            boolean reuseDetails = wantedDetailQuality == highwayDetailsQuality;
            int sceneryLevel = Math.max(0, Math.min(2, gfx.worldScenery));
            for (int i = 0; i < nextDetails.length; i++) {
                int tileZ = centerZ + i - wantedDetailRadius;
                Mesh existing = null;
                if (reuseDetails) for (int old = 0; old < previousDetails.length; old++) {
                    if (previousDetails[old] != null && previousDetailZs[old] == tileZ) {
                        existing = previousDetails[old];
                        previousDetails[old] = null;
                        break;
                    }
                }
                nextDetails[i] = existing == null
                        ? buildHighwayDetails(tileZ, wantedTerrainQuality, sceneryLevel).upload(gl, false)
                        : existing;
                nextDetailZs[i] = tileZ;
            }
            for (Mesh old : previousDetails) if (old != null) old.dispose(gl);
            highwayDetailTiles = nextDetails;
            highwayDetailTileZs = nextDetailZs;
            highwayDetailsTileZ = centerZ;
            highwayDetailsQuality = wantedDetailQuality;
            highwayDetailsRadius = wantedDetailRadius;
        }
    }

    // Terrain samples the same analytic height surface used by the wheels.
    private Builder buildTerrainTile(int tileX, int tileZ, int qualityLevel) {
        Builder b = new Builder();
        boolean circuit = RoadNetwork.isCircuitMap();
        NurburgringGpTrack.Query circuitQuery = circuit ? new NurburgringGpTrack.Query() : null;
        float tileGloss = circuit ? -0.75f : 0.04f;
        float step = qualityLevel <= 0 ? 6f : qualityLevel >= 2 ? 3f : 4f;
        int cells = (int) (TERRAIN_TILE_SIZE / step);
        float firstX = tileX * TERRAIN_TILE_SIZE - TERRAIN_TILE_SIZE * .5f;
        float firstZ = tileZ * TERRAIN_TILE_SIZE - TERRAIN_TILE_SIZE * .5f;
        for (int iz = 0; iz < cells; iz++) for (int ix = 0; ix < cells; ix++) {
            float tileStartX = firstX + ix * step, tileStartZ = firstZ + iz * step;
            // The jump ramp has metre-scale edges. Match visible triangles more
            // closely to the analytic surface used by wheel contact there.
            boolean ramp = !circuit
                    && tileStartX < -15f && tileStartX + step > -29f
                    && tileStartZ < -30f && tileStartZ + step > -53f;
            int divisions = ramp ? (int) step : 1;
            float cell = step / divisions;
            for (int cz = 0; cz < divisions; cz++) for (int cx = 0; cx < divisions; cx++) {
                float x = tileStartX + cx * cell, z = tileStartZ + cz * cell;
                float[] a = terrainTilePoint(x, z, circuitQuery);
                float[] c = terrainTilePoint(x + cell, z + cell, circuitQuery);
                float[] q = terrainTilePoint(x + cell, z, circuitQuery);
                float[] d = terrainTilePoint(x, z + cell, circuitQuery);
                int color = terrainColor(x + cell * .5f, z + cell * .5f, qualityLevel);
                b.tri(a, q, c, color, 1, tileGloss);
                b.tri(a, c, d, color, 1, tileGloss);
            }
        }
        return b;
    }

    private static float[] terrainTilePoint(float x, float z, NurburgringGpTrack.Query q) {
        float y = Simulation.terrainHeight(x, z);
        if (q != null) {
            NurburgringGpTrack.query(x, z, q);
            if (q.nearTrack) {
                float limit = q.signedOffset < 0f ? q.barrierLeft : q.barrierRight;
                if (NurburgringGpTrack.isPitOpenZone(x, z) && q.signedOffset > 0f) {
                    limit = Math.max(limit, NurburgringGpTrack.OUTER_PIT_WALL_X + 2.2f);
                }
                // Depress background terrain inside the spline-rendered track corridor so coarse
                // 3-6 m terrain triangles cannot poke through kerbs, aprons, gravel traps, or grass.
                float depStart = limit + 2.8f;
                float depEnd = limit + 7.5f;
                if (q.absOffset < depEnd) {
                    float depress = q.absOffset <= depStart
                            ? 0.45f
                            : 0.45f * (1f - (q.absOffset - depStart) / (depEnd - depStart));
                    y -= depress;
                }
            }
        }
        return p(x, y, z);
    }

    private static float[] ground(float x, float z) { return p(x, Simulation.terrainHeight(x,z), z); }

    private static float roadHalfWidth(float z) {
        return Simulation.highwayHalfWidth(z);
    }

    private static int terrainColor(float x, float z, int qualityLevel) {
        if (RoadNetwork.isCircuitMap()) {
            float field = (float) (Math.sin(x * 0.028f + z * 0.019f) * Math.cos(z * 0.031f - x * 0.017f));
            return blendTerrainColor(0xFF476D43, 0xFF60824E, field * 0.5f + 0.5f);
        }
        if (RoadNetwork.asphaltBlend(x, z) > .52f) return 0xFF353E44;
        if (RoadNetwork.gravelBlend(x, z) > .52f) return 0xFF846D50;
        if (z < -36 && z > -90 && Math.abs(x) < 43) return 0xFF777F80;
        if (qualityLevel >= 2) {
            float field = RoadsideLayout.patchNoise(x * .32f + 37f,
                    z * .32f - 91f, 67) * .72f
                    + RoadsideLayout.patchNoise(x, z, 61) * .28f;
            float dry = clamp((.48f - field) * 3.4f, 0f, 1f);
            float green = clamp((field - .52f) * 3.4f, 0f, 1f);
            return blendTerrainColor(blendTerrainColor(0xFF748A64,
                    0xFFA39871, dry), 0xFF567C56, green);
        }
        float noise = (float)(Math.sin(x*.37+z*.12)*Math.cos(z*.29-x*.09));
        if (noise > .40f) return 0xFF63825C;
        if (noise < -.45f) return 0xFF9A916C;
        return 0xFF718F62;
    }

    private static int blendTerrainColor(int from, int to, float mix) {
        float t = clamp(mix, 0f, 1f);
        int red = (int) (((from >>> 16) & 255) * (1f - t)
                + ((to >>> 16) & 255) * t);
        int green = (int) (((from >>> 8) & 255) * (1f - t)
                + ((to >>> 8) & 255) * t);
        int blue = (int) ((from & 255) * (1f - t) + (to & 255) * t);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private Builder buildHighwayDetails(int tileZ, int terrainDetailLevel, int sceneryLevel) {
        Builder b = new Builder();
        int start = tileZ * TERRAIN_TILE_SIZE;
        int end = start + TERRAIN_TILE_SIZE;
        for (int z = start; z < end; z += 8) {
            float nextZ = z + 8f;
            float half0 = roadHalfWidth(z), half1 = roadHalfWidth(nextZ);
            // The precise pavement overlay smooths the shoulder transition even
            // when the low-quality terrain has six-metre triangles.
            b.quad(
                    p(-half0, Simulation.terrainHeight(-half0,z)+.027f,z),
                    p(-half1, Simulation.terrainHeight(-half1,nextZ)+.027f,nextZ),
                    p(half1, Simulation.terrainHeight(half1,nextZ)+.027f,nextZ),
                    p(half0, Simulation.terrainHeight(half0,z)+.027f,z),
                    0xFF343D43,1f,-.035f);
            float mid = z + 4f;
            float half = roadHalfWidth(mid);
            boolean facility = half < 11.3f;
            for (float side : new float[]{-1f,1f}) {
                float shoulderX = side * (half - .55f);
                float shoulderY = Simulation.terrainHeight(shoulderX,mid) + .047f;
                b.box(shoulderX, shoulderY, mid, 1.05f,.012f,7.97f,0xFF575D5E,.025f);
                float edgeX = side * (half - 1.20f);
                b.box(edgeX, Simulation.terrainHeight(edgeX,mid)+.065f, mid,
                        .12f,.016f,7.94f,0xFFE2E5DD,.025f);
                if (!facility && Math.floorMod(z, 24) == 0) {
                    float laneX = side * 5.85f;
                    b.box(laneX,Simulation.terrainHeight(laneX,mid)+.064f,mid,
                            .12f,.016f,5.3f,0xFFDEE2DE,.02f);
                }
            }
            if (facility) {
                if (Math.floorMod(z, 16) == 0)
                    b.box(0f,Simulation.terrainHeight(0f,mid)+.064f,mid,
                            .13f,.016f,4.8f,0xFFE4C968,.02f);
            } else {
                for (float centerX : new float[]{-.20f,.20f})
                    b.box(centerX,Simulation.terrainHeight(centerX,mid)+.064f,mid,
                            .11f,.016f,7.96f,0xFFE9C64D,.025f);
            }
        }
        if (terrainDetailLevel >= 2) appendHighwaySurfaceWear(b, start, end);
        // Short, breakaway reflectors add speed cues without constructing
        // non-physical walls alongside the indefinitely long road.
        for (int z = Math.floorDiv(start, 40) * 40; z < end; z += 40) {
            if (z < start) continue;
            float half = roadHalfWidth(z);
            for (float side : new float[]{-1f,1f}) {
                float x = side * (half + 1.4f);
                if (RoadNetwork.roadEdgeDistance(x, z) < .8f) continue;
                float y = Simulation.terrainHeight(x,z);
                b.box(x,y+.33f,z,.09f,.66f,.10f,0xFFCDD0C8,.1f);
                b.box(x-side*.055f,y+.46f,z,.015f,.15f,.12f,
                        side < 0 ? 0xFFFFBC46 : 0xFFEDE9D8,.2f);
            }
        }
        appendHighwayGantries(b, start, end, sceneryLevel);
        appendHighwayVegetation(b, start, end, sceneryLevel);
        appendHighwayLandmarks(b, start, end, sceneryLevel);
        appendHighwayScenery(b, start, end, sceneryLevel);
        appendFrontageDetails(b, start, end);
        return b;
    }

    /** Overhead sign bridges and urban highway lights frame high-speed corridors. */
    private static void appendHighwayGantries(Builder b, int start, int end,
                                              int qualityLevel) {
        int spacing = 288;
        int first = Math.floorDiv(start, spacing) - 1;
        int last = Math.floorDiv(end, spacing) + 1;
        for (int cell = first; cell <= last; cell++) {
            float z = cell * spacing + 144f;
            if (z < start || z >= end || Math.abs(z) < 220f) continue;
            float half = roadHalfWidth(z);
            float legX = half + 2.7f;
            if (RoadNetwork.roadEdgeDistance(-legX, z) < 1f
                    || RoadNetwork.roadEdgeDistance(legX, z) < 1f) continue;
            float yL = Simulation.terrainHeight(-legX, z);
            float yR = Simulation.terrainHeight(legX, z);
            float beamY = Math.max(yL, yR) + 7.5f;
            float span = legX * 2f + .5f;
            // Steel gantry pillars and concrete bases.
            b.box(-legX, yL + .45f, z, 1.0f, .9f, 1.0f, 0xFF8C9496, .15f);
            b.box(legX, yR + .45f, z, 1.0f, .9f, 1.0f, 0xFF8C9496, .15f);
            b.box(-legX, (yL + beamY) * .5f, z, .42f, beamY - yL + .6f, .42f, 0xFF9AA3A6, .45f);
            b.box(legX, (yR + beamY) * .5f, z, .42f, beamY - yR + .6f, .42f, 0xFF9AA3A6, .45f);
            // Upper & lower horizontal truss chords.
            b.box(0f, beamY + .55f, z, span, .22f, .36f, 0xFFA2ABAE, .48f);
            b.box(0f, beamY - .35f, z, span, .22f, .36f, 0xFF8E989B, .48f);
            // Overhead green highway guide signs (one per carriageway).
            for (float signX : new float[]{-5.8f, 5.8f}) {
                b.box(signX, beamY + .15f, z, 7.6f, 2.25f, .18f, 0xFF1F6347, .22f);
                b.box(signX, beamY + .15f, z + .11f, 7.2f, 1.92f, .03f, 0xFF237252, .18f);
                b.box(signX, beamY + .15f, z - .11f, 7.2f, 1.92f, .03f, 0xFF237252, .18f);
                // High-contrast white route bars on both sign faces.
                for (float face : new float[]{-.13f, .13f}) {
                    b.box(signX, beamY + .55f, z + face, 4.9f, .24f, .02f, 0xFFEFF3EC, .12f);
                    b.box(signX - .5f, beamY + .05f, z + face, 3.6f, .18f, .02f, 0xFFE0E6DF, .12f);
                    b.box(signX, beamY - .45f, z + face, 1.3f, .22f, .02f, 0xFFF2C94C, .18f);
                }
            }
        }
        // Tall urban streetlights framing the city-adjacent highway corridor.
        if (qualityLevel <= 0) return;
        int lampStep = qualityLevel >= 2 ? 48 : 72;
        for (int z = Math.floorDiv(start, lampStep) * lampStep; z < end; z += lampStep) {
            if (z < start || z < 390 || z > 910) continue;
            float half = roadHalfWidth(z);
            float lx = -(half + 2.2f);
            if (RoadNetwork.roadEdgeDistance(lx, z) < 1.2f) continue;
            appendCityStreetLamp(b, lx, Simulation.terrainHeight(lx, z), z, 1f, 0f, 8.2f);
        }
    }

    /** Small, irregular repairs break up the flat pavement without hiding markings. */
    private static void appendHighwaySurfaceWear(Builder b, int start, int end) {
        int first = Math.floorDiv(start, 92) - 1;
        int last = Math.floorDiv(end, 92) + 1;
        for (int cell = first; cell <= last; cell++) {
            int hash = RoadsideLayout.hash(cell, 0, 79);
            if ((hash & 3) == 0) continue;
            float z = cell * 92f + (RoadsideLayout.unit(hash) - .5f) * 34f;
            if (z < start || z >= end || roadHalfWidth(z) < 11.3f) continue;
            int side = (hash & 4) == 0 ? -1 : 1;
            float laneX = (hash & 8) == 0 ? 3.15f : 8.6f;
            float x = side * laneX;
            float length = 5f + RoadsideLayout.unit(
                    RoadsideLayout.hash(cell, side, 83)) * 10f;
            float width = 1.3f + RoadsideLayout.unit(
                    RoadsideLayout.hash(cell, side, 89)) * 1.8f;
            float y = Simulation.terrainHeight(x, z) + .049f;
            b.box(x, y, z, width, .006f, length,
                    (hash & 16) == 0 ? 0xFF3B4346 : 0xFF30393E, .025f);
            b.box(x - side * width * .27f, y + .004f,
                    z + length * .22f, .025f, .003f, length * .58f,
                    0xFF565A58, .015f);
        }
    }

    private static void appendHighwayVegetation(Builder b, int start, int end,
                                                int qualityLevel) {
        int first = Math.floorDiv(start, RoadsideLayout.TREE_SPACING) - 1;
        int last = Math.floorDiv(end, RoadsideLayout.TREE_SPACING) + 1;
        for (int cell = first; cell <= last; cell++) {
            for (int side = -1; side <= 1; side += 2) {
                if (!RoadsideLayout.treeVisible(cell, side, qualityLevel)) continue;
                float z = RoadsideLayout.treeZ(cell, side);
                if (z < start || z >= end) continue;
                float x = side * RoadsideLayout.treeDistance(cell, side);
                if (CityDistrict.insideDistrict(x, z)
                        || RoadNetwork.roadEdgeDistance(x, z) < 7f) continue;
                float y = Simulation.terrainHeight(x, z);
                float height = RoadsideLayout.treeHeight(cell, side);
                int kind = RoadsideLayout.treeKind(cell, side);
                appendRoadsidePlant(b, x, y, z, height, kind);

                if (qualityLevel < 2) continue;
                int cluster = RoadsideLayout.hash(cell, side, 97);
                if ((cluster & 3) == 0 && kind != 2) {
                    float branchX = x + side * (3f + RoadsideLayout.unit(cluster) * 5f);
                    float branchZ = z + ((cluster & 8) == 0 ? -1f : 1f)
                            * (4f + RoadsideLayout.unit(
                            RoadsideLayout.hash(cell, side, 101)) * 6f);
                    if (branchZ >= start && branchZ < end
                            && RoadNetwork.roadEdgeDistance(branchX, branchZ) > 7f)
                        appendRoadsidePlant(b, branchX,
                                Simulation.terrainHeight(branchX, branchZ), branchZ,
                                height * .70f, kind == 0 ? 1 : 0);
                }
                // Low bushes and gravel along the verge give nearby motion cues.
                float vergeX = side * (roadHalfWidth(z) + 8f
                        + RoadsideLayout.unit(
                        RoadsideLayout.hash(cell, side, 103)) * 7f);
                float vergeZ = z + ((cluster & 16) == 0 ? -7f : 7f);
                if (vergeZ >= start && vergeZ < end
                        && RoadNetwork.roadEdgeDistance(vergeX, vergeZ) > 4f) {
                    float vergeY = Simulation.terrainHeight(vergeX, vergeZ);
                    cone(b, vergeX, vergeY + .45f, vergeZ,
                            .55f, .9f, (cluster & 32) == 0
                                    ? 0xFF5B7250 : 0xFF7A825A, 6);
                    rock(b, vergeX + side * .75f, vergeY, vergeZ + .38f,
                            .45f, .28f, .58f);
                }
            }
        }
    }

    private static void appendRoadsidePlant(Builder b, float x, float y,
                                            float z, float height, int kind) {
        if (kind == 2) {
            cone(b, x, y + height * .18f, z,
                    height * .31f, height * .36f, 0xFF687950, 7);
            cone(b, x + height * .15f, y + height * .17f, z - height * .12f,
                    height * .22f, height * .34f, 0xFF87905D, 6);
            return;
        }
        b.cylinder(x, y + height * .24f, z, height * .034f,
                height * .48f, 6, 0xFF69533B, false, .05f);
        if (kind == 0) {
            cone(b, x, y + height * .43f, z,
                    height * .27f, height * .43f, 0xFF3F694D, 7);
            cone(b, x, y + height * .66f, z,
                    height * .22f, height * .43f, 0xFF4B7654, 7);
            cone(b, x, y + height * .84f, z,
                    height * .15f, height * .31f, 0xFF5B805B, 7);
        } else {
            // Broad, faceted canopy reads differently from the roadside pines.
            b.cylinder(x, y + height * .66f, z,
                    height * .31f, height * .42f, 8,
                    0xFF507A55, false, .10f);
            cone(b, x, y + height * .88f, z,
                    height * .30f, height * .26f, 0xFF638B5E, 8);
            cone(b, x - height * .20f, y + height * .66f, z + height * .10f,
                    height * .17f, height * .30f, 0xFF729265, 7);
        }
    }

    private static void appendHighwayLandmarks(Builder b, int start, int end,
                                               int qualityLevel) {
        int first = Math.floorDiv(start, RoadsideLayout.LANDMARK_SPACING) - 1;
        int last = Math.floorDiv(end, RoadsideLayout.LANDMARK_SPACING) + 1;
        for (int cell = first; cell <= last; cell++) {
            float z = RoadsideLayout.landmarkZ(cell);
            if (z < start || z >= end || (z > -105f && z < 105f)) continue;
            if (qualityLevel <= 0 && (RoadsideLayout.hash(cell, 0, 109) & 1) != 0)
                continue;
            int side = RoadsideLayout.landmarkSide(cell);
            int kind = qualityLevel >= 2 ? RoadsideLayout.landmarkKind(cell) : 0;
            float x = side * (roadHalfWidth(z)
                    + (kind == 0 ? 8.6f : RoadsideLayout.landmarkDistance(cell)));
            if (CityDistrict.insideDistrict(x, z)
                    || RoadNetwork.roadEdgeDistance(x, z) < (kind == 0 ? 3f : 12f))
                continue;
            float y = Simulation.terrainHeight(x, z);
            if (kind == 0) appendHighwaySign(b, x, y, z, cell);
            else if (kind == 1) appendFarmhouse(b, x, y, z, side);
            else if (kind == 2) appendBarnAndSilo(b, x, y, z, side);
            else appendWaterTower(b, x, y, z);
        }
    }

    /** The nearby detail layer sits beyond the shoulder and scales with quality. */
    private static void appendHighwayScenery(Builder b,int start,int end,
                                             int qualityLevel) {
        int first=Math.floorDiv(start,RoadsideLayout.SCENERY_SPACING)-1;
        int last=Math.floorDiv(end,RoadsideLayout.SCENERY_SPACING)+1;
        for(int cell=first;cell<=last;cell++) {
            if(!RoadsideLayout.sceneryVisible(cell,qualityLevel)) continue;
            float z=RoadsideLayout.sceneryZ(cell);
            if(z<start||z>=end||Math.abs(z)<118f) continue;
            int side=RoadsideLayout.scenerySide(cell);
            float x=side*(roadHalfWidth(z)+RoadsideLayout.sceneryDistance(cell));
            if(CityDistrict.insideDistrict(x,z)||RoadNetwork.roadEdgeDistance(x,z)<8f) continue;
            int kind=RoadsideLayout.sceneryKind(cell);
            if(kind==0) appendRoadsidePowerLine(b,x,z,qualityLevel);
            else if(kind==1) appendRoadsideFence(b,x,z,qualityLevel);
            else if(kind==2) appendRoadsidePullout(b,x,z,side,qualityLevel);
            else if(kind==3) appendRoadsideRocks(b,x,z,cell,qualityLevel);
            else if(kind==4) appendRoadsideBillboard(b,x,z,cell);
            else appendRoadsideHay(b,x,z,cell,qualityLevel);
        }
    }

    private static void appendRoadsidePowerLine(Builder b,float x,float z,
                                                 int qualityLevel) {
        int poleCount=qualityLevel<=0?1:3;
        float previousY=0f;
        for(int i=0;i<poleCount;i++) {
            float poleZ=z+(i-(poleCount-1)*.5f)*7.5f;
            float y=Simulation.terrainHeight(x,poleZ);
            b.cylinder(x,y+3.05f,poleZ,.095f,6.10f,6,
                    0xFF796852,false,.08f);
            b.box(x,y+5.64f,poleZ,1.35f,.12f,.12f,
                    0xFF5E6260,.30f);
            for(float side:new float[]{-1f,1f})
                b.cylinder(x+side*.49f,y+5.75f,poleZ,
                        .075f,.18f,7,0xFFB6B6A7,false,.48f);
            if(i>0) {
                float startZ=poleZ-7.5f;
                float middleZ=poleZ-3.75f;
                float middleY=(previousY+y)*.5f+5.60f;
                int wires=qualityLevel>=2?2:1;
                for(int wire=0;wire<wires;wire++) {
                    float lineX=x+(wire==0?-.49f:.49f);
                    bar(b,lineX,previousY+5.90f,startZ,
                            lineX,middleY,middleZ,.014f,0xFF555D5E);
                    bar(b,lineX,middleY,middleZ,
                            lineX,y+5.90f,poleZ,.014f,0xFF555D5E);
                }
            }
            previousY=y;
        }
    }

    private static void appendRoadsideFence(Builder b,float x,float z,
                                            int qualityLevel) {
        int posts=qualityLevel<=0?3:5;
        float spacing=4f;
        float startZ=z-(posts-1)*spacing*.5f;
        float previousY=0f;
        for(int i=0;i<posts;i++) {
            float postZ=startZ+i*spacing;
            float y=Simulation.terrainHeight(x,postZ);
            b.box(x,y+.64f,postZ,.15f,1.28f,.15f,
                    0xFF816B4E,.10f);
            if(i>0) {
                for(int rail=0;rail<(qualityLevel>=2?3:2);rail++) {
                    float railY=.40f+rail*.34f;
                    bar(b,x,previousY+railY,postZ-spacing,
                            x,y+railY,postZ,.035f,0xFF9C8761);
                }
            }
            previousY=y;
        }
        if(qualityLevel>=2) {
            float bushZ=z+2.7f;
            float bushY=Simulation.terrainHeight(x+2.3f,bushZ);
            cone(b,x+2.3f,bushY,bushZ,.52f,.87f,
                    0xFF687B53,6);
        }
    }

    private static void appendRoadsidePullout(Builder b,float x,float z,
                                              int side,int qualityLevel) {
        float y=Simulation.terrainHeight(x,z);
        b.box(x,y+.025f,z,6.2f,.05f,9.5f,0xFF928C7A,.025f);
        b.box(x,y+.76f,z,.94f,.10f,1.55f,0xFF81745B,.12f);
        for(float sx:new float[]{-1.02f,1.02f})
            b.box(x+sx,y+.49f,z,.29f,.08f,1.40f,
                    0xFF71604B,.12f);
        for(float sx:new float[]{-.37f,.37f})
            for(float sz:new float[]{-.52f,.52f})
                b.box(x+sx,y+.39f,z+sz,.09f,.77f,.09f,
                        0xFF5E665F,.12f);
        if(qualityLevel<=0) return;
        float shelterX=x+side*1.1f;
        for(float sx:new float[]{-1.43f,1.43f})
            for(float sz:new float[]{-1.32f,1.32f})
                b.box(shelterX+sx,y+1.32f,z+sz,.12f,2.64f,.12f,
                        0xFF6B6F62,.17f);
        b.box(shelterX,y+2.72f,z,3.45f,.18f,3.05f,
                0xFF696F67,.22f);
        if(qualityLevel>=2) {
            float signX=x-side*3.7f;
            b.box(signX,y+1.30f,z-3.6f,.12f,2.60f,.12f,
                    0xFF8D9288,.29f);
            b.box(signX,y+2.31f,z-3.6f,1.35f,.65f,.11f,
                    0xFF44726C,.25f);
        }
    }

    private static void appendRoadsideRocks(Builder b,float x,float z,
                                             int cell,int qualityLevel) {
        int hash=RoadsideLayout.hash(cell,0,149);
        int count=qualityLevel<=0?2:qualityLevel==1?3:5;
        for(int i=0;i<count;i++) {
            int value=RoadsideLayout.hash(cell,i,151);
            float rx=x+(RoadsideLayout.unit(value)-.5f)*5.8f;
            float rz=z+(RoadsideLayout.unit(value>>>1)-.5f)*7.6f;
            float y=Simulation.terrainHeight(rx,rz);
            float scale=.65f+RoadsideLayout.unit(value>>>2)*.9f;
            rock(b,rx,y,rz,scale*1.3f,scale*.74f,scale);
        }
        float bushX=x+((hash&1)==0?-2.8f:2.8f);
        float bushZ=z+((hash&2)==0?-2f:2f);
        float bushY=Simulation.terrainHeight(bushX,bushZ);
        cone(b,bushX,bushY,bushZ,.83f,1.22f,
                (hash&4)==0?0xFF6A7954:0xFF79825E,7);
    }

    private static void appendRoadsideBillboard(Builder b,float x,float z,
                                                 int cell) {
        float y=Simulation.terrainHeight(x,z);
        int hash=RoadsideLayout.hash(cell,0,157);
        int board=(hash&1)==0?0xFF477068:0xFF796A51;
        for(float side:new float[]{-1f,1f})
            b.box(x+side*1.35f,y+1.32f,z,.13f,2.64f,.13f,
                    0xFF929790,.21f);
        b.box(x,y+2.48f,z,3.55f,1.25f,.13f,board,.20f);
        b.box(x,y+2.26f,z-.075f,2.85f,.10f,.017f,
                0xFFD8DFD5,.08f);
        b.box(x-.73f,y+2.68f,z-.078f,.67f,.10f,.017f,
                0xFFF3DFC0,.10f);
        b.box(x+.42f,y+2.66f,z-.078f,1.03f,.08f,.017f,
                0xFFE7EEE3,.09f);
    }

    private static void appendRoadsideHay(Builder b,float x,float z,
                                          int cell,int qualityLevel) {
        int count=qualityLevel<=0?2:qualityLevel==1?3:5;
        for(int i=0;i<count;i++) {
            int hash=RoadsideLayout.hash(cell,i,163);
            float baleX=x+((i%3)-1)*1.58f;
            float baleZ=z+((i/3)-.5f)*2.6f;
            float y=Simulation.terrainHeight(baleX,baleZ);
            float height=.73f+RoadsideLayout.unit(hash)*.23f;
            b.box(baleX,y+height*.5f,baleZ,1.20f,height,1.38f,
                    (hash&1)==0?0xFFB9A06B:0xFFB7A779,.05f);
            for(float side:new float[]{-.30f,.30f})
                b.box(baleX+side,y+height+.007f,baleZ,
                        .025f,.015f,1.39f,0xFF807157,.08f);
        }
    }

    private static void appendHighwaySign(Builder b, float x, float y,
                                          float z, int cell) {
        int hash = RoadsideLayout.hash(cell, 0, 113);
        int boardColor = (hash & 1) == 0 ? 0xFF3D6A59 : 0xFF416478;
        for (float side : new float[]{-1f, 1f})
            b.box(x + side * 1.45f, y + 1.60f, z,
                    .13f, 3.20f, .13f, 0xFFAAB3AE, .28f);
        b.box(x, y + 2.66f, z, 3.85f, 1.23f, .17f, boardColor, .18f);
        b.box(x, y + 2.40f, z - .10f, 3.05f, .10f, .02f,
                0xFFE8ECE5, .08f);
        if ((hash & 2) != 0)
            b.box(x - .8f, y + 2.82f, z - .105f,
                    .85f, .09f, .02f, 0xFFE8ECE5, .08f);
    }

    private static void appendFarmhouse(Builder b, float x, float y,
                                        float z, int side) {
        b.box(x, y + 2.0f, z, 9.0f, 4.0f, 7.5f, 0xFFB5A98D, .11f);
        b.quad(p(x - 5f, y + 4f, z - 4f), p(x, y + 5.65f, z - 4f),
                p(x, y + 5.65f, z + 4f), p(x - 5f, y + 4f, z + 4f),
                0xFF704D44, 1f, .10f);
        b.quad(p(x, y + 5.65f, z - 4f), p(x + 5f, y + 4f, z - 4f),
                p(x + 5f, y + 4f, z + 4f), p(x, y + 5.65f, z + 4f),
                0xFF855A49, 1f, .10f);
        float frontX = x - side * 4.56f;
        b.box(frontX, y + 1.18f, z, .07f, 2.34f, 1.4f,
                0xFF53615C, .20f);
        for (float windowZ : new float[]{z - 2.25f, z + 2.25f}) {
            b.box(frontX, y + 2.40f, windowZ, .09f, .95f, 1.18f,
                    0xFF688A99, .42f);
            b.box(frontX - side * .07f, y + 2.40f, windowZ,
                    .04f, 1.05f, .08f, 0xFFE4DCC4, .16f);
        }
        b.box(x + side * 7.3f, y + 1.15f, z + 2.8f,
                3.7f, 2.3f, 3.3f, 0xFF777968, .08f);
    }

    private static void appendBarnAndSilo(Builder b, float x, float y,
                                          float z, int side) {
        b.box(x, y + 2.55f, z, 11.5f, 5.1f, 10.5f, 0xFFA05246, .09f);
        b.quad(p(x - 6.2f, y + 5.1f, z - 5.7f),
                p(x, y + 7.3f, z - 5.7f),
                p(x, y + 7.3f, z + 5.7f),
                p(x - 6.2f, y + 5.1f, z + 5.7f),
                0xFF62635C, 1f, .18f);
        b.quad(p(x, y + 7.3f, z - 5.7f),
                p(x + 6.2f, y + 5.1f, z - 5.7f),
                p(x + 6.2f, y + 5.1f, z + 5.7f),
                p(x, y + 7.3f, z + 5.7f),
                0xFF77766A, 1f, .18f);
        b.box(x - side * 5.82f, y + 2f, z,
                .08f, 3.5f, 3.7f, 0xFF654B40, .06f);
        float siloX = x + side * 9.1f;
        float siloZ = z + 3.5f;
        float siloY = Simulation.terrainHeight(siloX, siloZ);
        b.cylinder(siloX, siloY + 4.4f, siloZ,
                1.8f, 8.8f, 10, 0xFFA9ACA3, false, .26f);
        cone(b, siloX, siloY + 9.15f, siloZ,
                2.05f, 1.5f, 0xFF6D7978, 10);
    }

    private static void appendWaterTower(Builder b, float x, float y, float z) {
        for (float sx : new float[]{-2.2f, 2.2f})
            for (float sz : new float[]{-2.2f, 2.2f})
                b.box(x + sx, y + 3.85f, z + sz,
                        .24f, 7.7f, .24f, 0xFF8D9B99, .29f);
        b.cylinder(x, y + 8.1f, z, 3.1f, 2.7f,
                12, 0xFF829F9B, false, .29f);
        cone(b, x, y + 9.8f, z, 3.25f, 1.1f, 0xFF677F7C, 12);
        b.box(x, y + 6.6f, z, 5.3f, .15f, .17f,
                0xFF798B87, .23f);
    }

    /** Roadside scale cues follow only the visible slice of the northern loop. */
    private static void appendFrontageDetails(Builder b, float startZ, float endZ) {
        int route = -1;
        for (int i = 0; i < RoadNetwork.routeCount(); i++) {
            if (RoadNetwork.routeKind(i) == RoadNetwork.NORTH_FRONTAGE) {
                route = i;
                break;
            }
        }
        if (route < 0) return;
        float half = RoadNetwork.routeHalfWidth(route);
        float routeEnd = RoadNetwork.routeLength(route);
        for (int point = 0; point < RoadNetwork.routePointCount(route) - 1; point++) {
            float x0 = RoadNetwork.routePointX(route, point);
            float z0 = RoadNetwork.routePointZ(route, point);
            float x1 = RoadNetwork.routePointX(route, point + 1);
            float z1 = RoadNetwork.routePointZ(route, point + 1);
            if (Math.max(z0, z1) < startZ || Math.min(z0, z1) > endZ) continue;
            float dx = x1 - x0, dz = z1 - z0;
            float length = (float) Math.hypot(dx, dz);
            if (length < .1f) continue;
            float from = RoadNetwork.routeDistanceAtPoint(route, point);
            float next = RoadNetwork.routeDistanceAtPoint(route, point + 1);
            float nx = -dz / length, nz = dx / length;
            int firstMarker = (int) Math.ceil((from + .001f) / 40f);
            int lastMarker = (int) Math.floor(next / 40f);
            for (int marker = firstMarker; marker <= lastMarker; marker++) {
                float distance = marker * 40f;
                float t = (distance - from) / length;
                float x = x0 + dx * t, z = z0 + dz * t;
                if (z < startZ || z >= endZ) continue;
                for (int side = -1; side <= 1; side += 2) {
                    float px = x + nx * side * (half + 1.45f);
                    float pz = z + nz * side * (half + 1.45f);
                    if (RoadNetwork.roadEdgeDistance(px, pz) > .45f) {
                        float y = Simulation.terrainHeight(px, pz);
                        b.box(px, y + .34f, pz, .09f, .68f, .09f,
                                0xFFC5CECA, .11f);
                        b.box(px, y + .47f, pz, .12f, .17f, .12f,
                                side < 0 ? 0xFFFFC46D : 0xFFECEBE1, .22f);
                    }
                    if (marker % 4 != 0 || marker % 6 == 0) continue;
                    float treeX = x + nx * side * (half + 18f);
                    float treeZ = z + nz * side * (half + 18f);
                    if (RoadNetwork.roadEdgeDistance(treeX, treeZ) < 7f) continue;
                    float y = Simulation.terrainHeight(treeX, treeZ);
                    float h = 3.6f + Math.floorMod(marker + side, 5) * .38f;
                    b.cylinder(treeX, y + h * .17f, treeZ, .14f,
                            h * .34f, 5, 0xFF644E38, false, .05f);
                    cone(b, treeX, y + h * .39f, treeZ,
                            h * .30f, h * .46f, 0xFF416C51, 6);
                    cone(b, treeX, y + h * .64f, treeZ,
                            h * .22f, h * .39f, 0xFF557C60, 6);
                }
                if (marker % 6 != 0 || distance < 90f ||
                        distance > routeEnd - 90f) continue;
                float sx = x - nx * (half + 8.0f);
                float sz = z - nz * (half + 8.0f);
                if (RoadNetwork.roadEdgeDistance(sx, sz) < 3f) continue;
                float y = Simulation.terrainHeight(sx, sz);
                b.box(sx, y + 1.52f, sz, .14f, 3.04f, .14f,
                        0xFFAAB4B0, .33f);
                b.quad(p(sx - nx * 1.85f, y + 3.30f, sz - nz * 1.85f),
                        p(sx + nx * 1.85f, y + 3.30f, sz + nz * 1.85f),
                        p(sx + nx * 1.85f, y + 2.30f, sz + nz * 1.85f),
                        p(sx - nx * 1.85f, y + 2.30f, sz - nz * 1.85f),
                        0xFF3E6B5A, 1f, .21f);
                float faceX = sx - nz * .008f, faceZ = sz + nx * .008f;
                b.quad(p(faceX - nx * 1.36f, y + 2.54f,
                                faceZ - nz * 1.36f),
                        p(faceX + nx * 1.36f, y + 2.54f,
                                faceZ + nz * 1.36f),
                        p(faceX + nx * 1.36f, y + 2.44f,
                                faceZ + nz * 1.36f),
                        p(faceX - nx * 1.36f, y + 2.44f,
                                faceZ - nz * 1.36f),
                        0xFFE9EFE7, 1f, .11f);
            }
        }
    }

    /** Paved and gravel branches share the analytic road geometry used by wheel grip. */
    private void appendRoadNetwork(Builder b) {
        for (int route = 0; route < RoadNetwork.routeCount(); route++) {
            int kind = RoadNetwork.routeKind(route);
            if (kind == RoadNetwork.CITY_STREET || kind == RoadNetwork.CITY_BOULEVARD)
                continue;
            int surface = RoadNetwork.routeSurface(route);
            float half = RoadNetwork.routeHalfWidth(route);
            int asphalt = kind == RoadNetwork.COUNTY_BRIDGE ? 0xFF3D464C : 0xFF394249;
            int road = surface == RoadNetwork.SURFACE_GRAVEL ? 0xFF937D59 : asphalt;
            for (int point = 0; point < RoadNetwork.routePointCount(route) - 1; point++) {
                float x0 = RoadNetwork.routePointX(route, point);
                float z0 = RoadNetwork.routePointZ(route, point);
                float y0 = RoadNetwork.routePointHeight(route, point);
                float x1 = RoadNetwork.routePointX(route, point + 1);
                float z1 = RoadNetwork.routePointZ(route, point + 1);
                float y1 = RoadNetwork.routePointHeight(route, point + 1);
                float dx = x1 - x0, dz = z1 - z0;
                float len = (float) Math.hypot(dx, dz);
                if (len < .1f) continue;
                float nx = -dz / len, nz = dx / len;
                b.quad(p(x0 - nx * half, y0 + .034f, z0 - nz * half),
                        p(x1 - nx * half, y1 + .034f, z1 - nz * half),
                        p(x1 + nx * half, y1 + .034f, z1 + nz * half),
                        p(x0 + nx * half, y0 + .034f, z0 + nz * half),
                        road, 1f, surface == RoadNetwork.SURFACE_ASPHALT
                                ? -.045f : .045f);

                if (kind == RoadNetwork.COUNTY_BRIDGE) {
                    appendBridgeSegment(b, x0, y0, z0, x1, y1, z1, nx, nz, half);
                }
                if (surface != RoadNetwork.SURFACE_ASPHALT) continue;
                for (float side : new float[]{-1f, 1f}) {
                    float edge = side * (half - .55f);
                    roadStripe(b, x0 + nx * edge, y0 + .061f, z0 + nz * edge,
                            x1 + nx * edge, y1 + .061f, z1 + nz * edge,
                            nx, nz, .11f, 0xFFE5E8E1);
                }
                float from = RoadNetwork.routeDistanceAtPoint(route, point);
                for (float dash = (float) Math.floor(from / 18f) * 18f;
                     dash < from + len; dash += 18f) {
                    float a = Math.max(from, dash);
                    float end = Math.min(from + len, dash + 7f);
                    if (end - a < .25f) continue;
                    float ta = (a - from) / len, tb = (end - from) / len;
                    roadStripe(b, x0 + dx * ta, y0 + (y1 - y0) * ta + .063f,
                            z0 + dz * ta,
                            x0 + dx * tb, y0 + (y1 - y0) * tb + .063f,
                            z0 + dz * tb, nx, nz, .13f, 0xFFE8C75B);
                }
                if (kind == RoadNetwork.SOUTH_BYPASS ||
                        kind == RoadNetwork.WEST_HILL_CONNECTOR) {
                    // Narrow shoulder rumble bars distinguish the fast rural
                    // branches and make their bends visible from cockpit view.
                    for (float bar = (float) Math.floor(from / 12f) * 12f;
                         bar < from + len; bar += 12f) {
                        float a = Math.max(from, bar);
                        float end = Math.min(from + len, bar + 2.7f);
                        if (end - a < .25f) continue;
                        float ta = (a - from) / len, tb = (end - from) / len;
                        for (float side : new float[]{-1f, 1f}) {
                            float lateral = side * (half - 1.12f);
                            roadStripe(b, x0 + dx * ta + nx * lateral,
                                    y0 + (y1 - y0) * ta + .067f,
                                    z0 + dz * ta + nz * lateral,
                                    x0 + dx * tb + nx * lateral,
                                    y0 + (y1 - y0) * tb + .067f,
                                    z0 + dz * tb + nz * lateral,
                                    nx, nz, .38f, 0xFF75807D);
                        }
                    }
                }
            }
        }
        appendCityRoads(b);
        appendRestArea(b);
        appendHandlingTestArea(b);
        appendRoadFeatures(b);
    }

    /** Crisp urban avenues, clean intersection boxes, zebra crosswalks, and stop bars. */
    private static void appendCityRoads(Builder b) {
        final int cityAsphalt = 0xFF2D343B;
        final int boxAsphalt = 0xFF2A3138;
        final float roadY = .036f;
        final float boxY = .042f;
        final float markY = .064f;

        // 1. North-South Avenues between street intersections.
        for (int a = 0; a < CityDistrict.AVENUE_X.length; a++) {
            float ax = CityDistrict.AVENUE_X[a];
            float hw = CityDistrict.AVENUE_HALF_WIDTH[a];
            boolean fourLane = CityDistrict.AVENUE_LANES[a] >= 4;
            float zMin = CityDistrict.STREET_Z[0] - CityDistrict.STREET_HALF_WIDTH[0];
            float zMax = CityDistrict.STREET_Z[CityDistrict.STREET_Z.length - 1]
                    + CityDistrict.STREET_HALF_WIDTH[CityDistrict.STREET_Z.length - 1];
            b.quad(p(ax - hw, roadY, zMin), p(ax - hw, roadY, zMax),
                    p(ax + hw, roadY, zMax), p(ax + hw, roadY, zMin),
                    cityAsphalt, 1f, -.05f);

            for (int s = 0; s < CityDistrict.STREET_Z.length - 1; s++) {
                float segZ0 = CityDistrict.STREET_Z[s] + CityDistrict.STREET_HALF_WIDTH[s];
                float segZ1 = CityDistrict.STREET_Z[s + 1] - CityDistrict.STREET_HALF_WIDTH[s + 1];
                // Zebra crosswalks and white stop bars at both ends of each block segment.
                appendCrosswalkZ(b, ax, segZ0 + 2.2f, hw - .6f, markY);
                appendCrosswalkZ(b, ax, segZ1 - 2.2f, hw - .6f, markY);
                // Stop bars (right-hand driving: northbound on +X half, southbound on -X half).
                b.box(ax + hw * .5f, markY, segZ0 + 4.9f, hw - .8f, .016f, .46f, 0xFFECEFE8, .02f);
                b.box(ax - hw * .5f, markY, segZ1 - 4.9f, hw - .8f, .016f, .46f, 0xFFECEFE8, .02f);

                float lineZ0 = segZ0 + 5.6f;
                float lineZ1 = segZ1 - 5.6f;
                float lineLen = lineZ1 - lineZ0;
                float lineMid = (lineZ0 + lineZ1) * .5f;
                // Double yellow centerline.
                b.box(ax - .15f, markY, lineMid, .10f, .016f, lineLen, 0xFFEBC54A, .02f);
                b.box(ax + .15f, markY, lineMid, .10f, .016f, lineLen, 0xFFEBC54A, .02f);
                // Solid curb-side white gutter edge stripes.
                for (float side : new float[]{-1f, 1f}) {
                    b.box(ax + side * (hw - .42f), markY, lineMid,
                            .10f, .015f, lineLen, 0xFFDCE2DC, .02f);
                }
                if (fourLane) {
                    for (float z = lineZ0 + 3f; z < lineZ1 - 3f; z += 11f) {
                        for (float side : new float[]{-1f, 1f}) {
                            b.box(ax + side * (hw * .5f), markY, z,
                                    .11f, .016f, 4.4f, 0xFFE6EAE4, .02f);
                        }
                    }
                }
            }
        }

        // 2. East-West Streets & Highway Connectors.
        for (int s = 0; s < CityDistrict.STREET_Z.length; s++) {
            float sz = CityDistrict.STREET_Z[s];
            float hw = CityDistrict.STREET_HALF_WIDTH[s];
            boolean fourLane = CityDistrict.STREET_LANES[s] >= 4;
            boolean toHighway = CityDistrict.STREET_CONNECTS_HIGHWAY[s];
            float xMin = CityDistrict.AVENUE_X[CityDistrict.AVENUE_X.length - 1]
                    - CityDistrict.AVENUE_HALF_WIDTH[CityDistrict.AVENUE_X.length - 1];
            float xMax = toHighway ? 0f
                    : CityDistrict.AVENUE_X[0] + CityDistrict.AVENUE_HALF_WIDTH[0];
            b.quad(p(xMin, roadY + .002f, sz - hw), p(xMax, roadY + .002f, sz - hw),
                    p(xMax, roadY + .002f, sz + hw), p(xMin, roadY + .002f, sz + hw),
                    cityAsphalt, 1f, -.05f);

            // Segments between avenues (AVENUE_X is ordered -78, -162, -246).
            int segCount = toHighway ? CityDistrict.AVENUE_X.length : CityDistrict.AVENUE_X.length - 1;
            for (int seg = 0; seg < segCount; seg++) {
                float xLeft, xRight;
                boolean rightIsHighway = (seg == 0 && toHighway);
                if (rightIsHighway) {
                    xLeft = CityDistrict.AVENUE_X[0] + CityDistrict.AVENUE_HALF_WIDTH[0];
                    xRight = -RoadNetwork.highwayHalfWidth(sz);
                } else {
                    int idx = toHighway ? seg - 1 : seg;
                    xLeft = CityDistrict.AVENUE_X[idx + 1] + CityDistrict.AVENUE_HALF_WIDTH[idx + 1];
                    xRight = CityDistrict.AVENUE_X[idx] - CityDistrict.AVENUE_HALF_WIDTH[idx];
                }
                appendCrosswalkX(b, xLeft + 2.2f, sz, hw - .6f, markY);
                if (!rightIsHighway) {
                    appendCrosswalkX(b, xRight - 2.2f, sz, hw - .6f, markY);
                    b.box(xRight - 4.9f, markY, sz + hw * .5f, .46f, .016f, hw - .8f, 0xFFECEFE8, .02f);
                }
                b.box(xLeft + 4.9f, markY, sz - hw * .5f, .46f, .016f, hw - .8f, 0xFFECEFE8, .02f);

                float lineX0 = xLeft + 5.6f;
                float lineX1 = rightIsHighway ? xRight - 2.2f : xRight - 5.6f;
                float lineLen = lineX1 - lineX0;
                if (lineLen < 2f) continue;
                float lineMid = (lineX0 + lineX1) * .5f;
                b.box(lineMid, markY, sz - .15f, lineLen, .016f, .10f, 0xFFEBC54A, .02f);
                b.box(lineMid, markY, sz + .15f, lineLen, .016f, .10f, 0xFFEBC54A, .02f);
                for (float side : new float[]{-1f, 1f}) {
                    b.box(lineMid, markY, sz + side * (hw - .42f),
                            lineLen, .015f, .10f, 0xFFDCE2DC, .02f);
                }
                if (fourLane) {
                    for (float x = lineX0 + 3f; x < lineX1 - 3f; x += 11f) {
                        for (float side : new float[]{-1f, 1f}) {
                            b.box(x, markY, sz + side * (hw * .5f),
                                    4.4f, .016f, .11f, 0xFFE6EAE4, .02f);
                        }
                    }
                }
            }
        }

        // 3. Clean 4-way / T-intersection pads (no stray lines inside boxes).
        for (int a = 0; a < CityDistrict.AVENUE_X.length; a++) {
            float ax = CityDistrict.AVENUE_X[a];
            float ahw = CityDistrict.AVENUE_HALF_WIDTH[a];
            for (int s = 0; s < CityDistrict.STREET_Z.length; s++) {
                float sz = CityDistrict.STREET_Z[s];
                float shw = CityDistrict.STREET_HALF_WIDTH[s];
                b.quad(p(ax - ahw, boxY, sz - shw), p(ax - ahw, boxY, sz + shw),
                        p(ax + ahw, boxY, sz + shw), p(ax + ahw, boxY, sz - shw),
                        boxAsphalt, 1f, -.055f);
            }
        }
    }

    private static void appendCrosswalkZ(Builder b, float cx, float z, float halfSpan, float y) {
        for (float x = cx - halfSpan + .55f; x <= cx + halfSpan - .55f; x += 1.45f) {
            b.box(x, y, z, .68f, .016f, 2.75f, 0xFFECEFE9, .02f);
        }
    }

    private static void appendCrosswalkX(Builder b, float x, float cz, float halfSpan, float y) {
        for (float z = cz - halfSpan + .55f; z <= cz + halfSpan - .55f; z += 1.45f) {
            b.box(x, y, z, 2.75f, .016f, .68f, 0xFFECEFE9, .02f);
        }
    }

    /**
     * Builds 5 static batched GPU chunks for the crowded downtown district and
     * corridor buildings so 70+ multi-story buildings and hundreds of street
     * props render in at most 5 draw calls with frustum & distance culling.
     */
    private void buildCityChunks() {
        Builder[] builders = new Builder[5];
        float[] minX = new float[5], maxX = new float[5];
        float[] minZ = new float[5], maxZ = new float[5];
        float[] maxY = new float[5];
        for (int i = 0; i < 5; i++) {
            builders[i] = new Builder();
            minX[i] = minZ[i] = Float.POSITIVE_INFINITY;
            maxX[i] = maxZ[i] = Float.NEGATIVE_INFINITY;
            maxY[i] = 12f;
        }

        // 1. Blocks: raised concrete curbs, wide sidewalks, streetlamps, trees, benches, plaza.
        for (CityDistrict.Block block : CityDistrict.BLOCKS) {
            float cx = (block.minX + block.maxX) * .5f;
            float cz = (block.minZ + block.maxZ) * .5f;
            int chunk = cityChunkIndex(cx, cz);
            appendCityBlock(builders[chunk], block);
            expandBounds(minX, maxX, minZ, maxZ, maxY, chunk,
                    block.minX - 6f, block.maxX + 6f, block.minZ - 6f, block.maxZ + 6f, 14f);
        }

        // 2. Intersection traffic lights at every downtown crossing.
        for (int a = 0; a < CityDistrict.AVENUE_X.length; a++) {
            float ax = CityDistrict.AVENUE_X[a];
            float ahw = CityDistrict.AVENUE_HALF_WIDTH[a];
            for (int s = 0; s < CityDistrict.STREET_Z.length; s++) {
                float sz = CityDistrict.STREET_Z[s];
                float shw = CityDistrict.STREET_HALF_WIDTH[s];
                // Place signal poles at major 4-lane boulevard crossings & central grid.
                if (a == 2 && (s == 0 || s == 4)) continue;
                int chunk = cityChunkIndex(ax, sz);
                appendIntersectionTrafficLights(builders[chunk], ax, sz, ahw, shw,
                        (a + s) % 2 == 0);
                expandBounds(minX, maxX, minZ, maxZ, maxY, chunk,
                        ax - ahw - 4f, ax + ahw + 4f, sz - shw - 4f, sz + shw + 4f, 10f);
            }
        }

        // 3. All city and highway-corridor buildings.
        for (CityDistrict.Building building : CityDistrict.BUILDINGS) {
            int chunk = CityDistrict.insideDistrict(building.x, building.z)
                    ? cityChunkIndex(building.x, building.z) : 4;
            appendCityBuilding(builders[chunk], building);
            float baseY = CityDistrict.insideDistrict(building.x, building.z)
                    ? 0f : Simulation.terrainHeight(building.x, building.z);
            expandBounds(minX, maxX, minZ, maxZ, maxY, chunk,
                    building.x - building.width * .6f, building.x + building.width * .6f,
                    building.z - building.depth * .6f, building.z + building.depth * .6f,
                    baseY + building.height + 10f);
        }

        cityChunks = new Mesh[5];
        for (int i = 0; i < 5; i++) {
            if (minX[i] < maxX[i]) {
                cityChunks[i] = builders[i].upload(gl, false);
                cityChunkBounds[i][0] = (minX[i] + maxX[i]) * .5f;
                cityChunkBounds[i][1] = maxY[i] * .5f;
                cityChunkBounds[i][2] = (minZ[i] + maxZ[i]) * .5f;
                cityChunkBounds[i][3] = (maxX[i] - minX[i]) * .5f + 4f;
                cityChunkBounds[i][4] = maxY[i] * .5f + 4f;
                cityChunkBounds[i][5] = (maxZ[i] - minZ[i]) * .5f + 4f;
            }
        }
    }

    private static int cityChunkIndex(float x, float z) {
        int col = x < -145f ? 0 : 1;
        int row = z < 660f ? 0 : 1;
        return row * 2 + col;
    }

    private static void expandBounds(float[] minX, float[] maxX, float[] minZ, float[] maxZ,
                                     float[] maxY, int i, float x0, float x1,
                                     float z0, float z1, float yTop) {
        if (x0 < minX[i]) minX[i] = x0;
        if (x1 > maxX[i]) maxX[i] = x1;
        if (z0 < minZ[i]) minZ[i] = z0;
        if (z1 > maxZ[i]) maxZ[i] = z1;
        if (yTop > maxY[i]) maxY[i] = yTop;
    }

    private static void appendCityBlock(Builder b, CityDistrict.Block block) {
        float cx = (block.minX + block.maxX) * .5f;
        float cz = (block.minZ + block.maxZ) * .5f;
        float w = block.maxX - block.minX;
        float d = block.maxZ - block.minZ;
        // Raised concrete curb lip & wide concrete sidewalk slab (Y = 0..0.15 m).
        b.box(cx, .075f, cz, w, .15f, d, 0xFF838A8D, .08f);
        b.box(cx, .152f, cz, w - .44f, .016f, d - .44f, 0xFFA6ACA8, .06f);
        // Subtle darker concrete courtyard inner apron.
        b.box(cx, .162f, cz, w - 8.4f, .012f, d - 8.4f, 0xFF8F9695, .05f);

        // Streetlamps, curb planter trees, hydrants, and bus shelters along street edges.
        float inset = 1.35f;
        float y = .16f;
        // West and east street edges (along avenues).
        for (int side = -1; side <= 1; side += 2) {
            if (block.highwayFrontage && side > 0) continue;
            float sx = side < 0 ? block.minX + inset : block.maxX - inset;
            float armDirX = side < 0 ? -1f : 1f;
            int steps = 3;
            for (int i = 0; i < steps; i++) {
                float frac = (i + .5f) / steps;
                float sz = block.minZ + 6f + frac * (d - 12f);
                appendCityStreetLamp(b, sx, y, sz, armDirX, 0f, 6.8f);
                if (i < steps - 1) {
                    float treeZ = sz + (d - 12f) / (steps * 2f);
                    appendSidewalkTree(b, sx - armDirX * .6f, y, treeZ, 4.4f + (i % 2) * .7f);
                }
            }
            // Bus-stop shelter mid-block on major boulevard edge.
            if (!block.plaza && side < 0) {
                appendBusShelter(b, sx + 1.35f, y, cz, 1f);
            }
            // Bright red fire hydrant near the south corner of every block.
            appendFireHydrant(b, sx, y, block.minZ + 4.8f);
        }

        // North and south street edges (along cross-streets).
        for (int side = -1; side <= 1; side += 2) {
            float sz = side < 0 ? block.minZ + inset : block.maxZ - inset;
            float armDirZ = side < 0 ? -1f : 1f;
            appendCityStreetLamp(b, cx, y, sz, 0f, armDirZ, 6.5f);
            if (w > 46f) {
                appendSidewalkTree(b, block.minX + w * .28f, y, sz - armDirZ * .65f, 4.3f);
                appendSidewalkTree(b, block.maxX - w * .28f, y, sz - armDirZ * .65f, 4.8f);
            }
            // Corner pedestrian safety bollards.
            for (int k = 0; k < 3; k++) {
                b.cylinder(block.minX + 1.8f + k * 1.4f, y + .42f, sz,
                        .085f, .84f, 6, 0xFF475056, false, .45f);
                b.cylinder(block.maxX - 1.8f - k * 1.4f, y + .42f, sz,
                        .085f, .84f, 6, 0xFF475056, false, .45f);
            }
        }

        if (block.plaza) {
            appendCivicPlaza(b, cx, cz, w, d);
        }
    }

    private static void appendCivicPlaza(Builder b, float cx, float cz, float w, float d) {
        float y = .17f;
        // Lush green park lawns divided by stone pedestrian cross-walkways.
        float lawnW = (w - 18f) * .5f - 3.5f;
        float lawnD = (d - 18f) * .5f - 3.5f;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float lx = cx + sx * (lawnW * .5f + 3.6f);
                float lz = cz + sz * (lawnD * .5f + 3.6f);
                b.box(lx, y + .05f, lz, lawnW, .10f, lawnD, 0xFF4E7A50, .04f);
                appendSidewalkTree(b, lx - sx * 2.5f, y + .10f, lz - sz * 2.5f, 5.8f);
                appendSidewalkTree(b, lx + sx * 3.0f, y + .10f, lz + sz * 3.0f, 4.9f);
            }
        }
        // Central concrete tiered fountain with blue water basin.
        b.cylinder(cx, y + .32f, cz, 5.4f, .64f, 12, 0xFFC0C5C2, false, .18f);
        b.cylinder(cx, y + .56f, cz, 4.7f, .24f, 12, 0xFF3E8CA2, false, .78f);
        b.cylinder(cx, y + 1.15f, cz, 1.8f, 1.2f, 10, 0xFFC7CCC8, false, .22f);
        b.cylinder(cx, y + 2.35f, cz, .42f, 1.5f, 8, 0xFFD2D7D3, false, .28f);
        // Park benches around the fountain square.
        for (float offset : new float[]{-8.5f, 8.5f}) {
            appendParkBench(b, cx + offset, y, cz, true);
            appendParkBench(b, cx, y, cz + offset, false);
        }
    }

    private static void appendCityStreetLamp(Builder b, float x, float y, float z,
                                             float dirX, float dirZ, float height) {
        b.cylinder(x, y + height * .5f, z, .085f, height, 6, 0xFF424B52, false, .52f);
        b.box(x, y + .22f, z, .34f, .44f, .34f, 0xFF565F64, .35f);
        float armLen = 1.9f;
        float ax = x + dirX * armLen * .5f;
        float az = z + dirZ * armLen * .5f;
        b.box(ax, y + height - .12f, az,
                Math.abs(dirX) > .5f ? armLen : .10f, .10f,
                Math.abs(dirZ) > .5f ? armLen : .10f, 0xFF4A535A, .52f);
        float headX = x + dirX * (armLen - .15f);
        float headZ = z + dirZ * (armLen - .15f);
        b.box(headX, y + height - .20f, headZ, .48f, .12f, .32f, 0xFF384046, .45f);
        // Warm glowing lamp lens (gloss > 1.5 triggers shader self-illumination).
        b.box(headX, y + height - .28f, headZ, .40f, .05f, .24f, 0xFFFFE4A8, 2.0f);
    }

    private static void appendIntersectionTrafficLights(Builder b, float ix, float iz,
                                                        float ahw, float shw,
                                                        boolean nsGreen) {
        // Two diagonally opposite cantilever signal poles cover all four approaches cleanly.
        float[][] corners = {
                {ix + ahw + 1.15f, iz - shw - 1.15f, -1f, 0f},
                {ix - ahw - 1.15f, iz + shw + 1.15f, 1f, 0f}
        };
        int nsColor = nsGreen ? 0xFF35E072 : 0xFFFF3E36;
        int ewColor = nsGreen ? 0xFFFF3E36 : 0xFF35E072;
        for (int c = 0; c < corners.length; c++) {
            float px = corners[c][0], pz = corners[c][1], dx = corners[c][2];
            float y = .16f;
            float poleH = 6.3f;
            b.cylinder(px, y + poleH * .5f, pz, .11f, poleH, 6, 0xFF363E44, false, .48f);
            // Cantilever arm extending over the north-south avenue.
            float armLen = 4.6f;
            b.box(px + dx * armLen * .5f, y + poleH - .18f, pz,
                    armLen, .14f, .14f, 0xFF3E474E, .48f);
            // Primary overhead signal housing facing north/south traffic.
            float hx = px + dx * (armLen - .7f);
            b.box(hx, y + poleH - .82f, pz, .38f, 1.05f, .28f, 0xFF23282D, .32f);
            // Red, amber, and green signal lenses on both faces (emissive active lens!).
            for (float faceZ : new float[]{-.16f, .16f}) {
                b.box(hx, y + poleH - .52f, pz + faceZ, .20f, .20f, .04f,
                        nsGreen ? 0xFF4D1E1D : nsColor, nsGreen ? .2f : 2.0f);
                b.box(hx, y + poleH - .82f, pz + faceZ, .20f, .20f, .04f,
                        0xFF5A4519, .2f);
                b.box(hx, y + poleH - 1.12f, pz + faceZ, .20f, .20f, .04f,
                        nsGreen ? nsColor : 0xFF1A462B, nsGreen ? 2.0f : .2f);
            }
            // Side-mounted signal head facing east-west cross-street.
            b.box(px, y + 4.2f, pz, .28f, .92f, .36f, 0xFF23282D, .32f);
            for (float faceX : new float[]{-.16f, .16f}) {
                b.box(px + faceX, y + 4.46f, pz, .04f, .18f, .18f,
                        !nsGreen ? 0xFF4D1E1D : ewColor, !nsGreen ? .2f : 2.0f);
                b.box(px + faceX, y + 3.94f, pz, .04f, .18f, .18f,
                        !nsGreen ? ewColor : 0xFF1A462B, !nsGreen ? 2.0f : .2f);
            }
        }
    }

    private static void appendSidewalkTree(Builder b, float x, float y, float z, float h) {
        b.box(x, y + .14f, z, 1.65f, .28f, 1.65f, 0xFF7B8284, .12f);
        b.box(x, y + .26f, z, 1.35f, .06f, 1.35f, 0xFF4B3D30, .05f);
        b.cylinder(x, y + .26f + h * .24f, z, .14f, h * .48f, 6, 0xFF664E38, false, .06f);
        b.cylinder(x, y + .26f + h * .64f, z, h * .28f, h * .38f, 7, 0xFF46734D, false, .08f);
        cone(b, x, y + .26f + h * .86f, z, h * .27f, h * .28f, 0xFF598758, 7);
    }

    private static void appendFireHydrant(Builder b, float x, float y, float z) {
        b.cylinder(x, y + .34f, z, .14f, .68f, 6, 0xFFC53430, false, .38f);
        b.box(x, y + .48f, z, .36f, .10f, .12f, 0xFFC53430, .38f);
        b.cylinder(x, y + .72f, z, .16f, .10f, 6, 0xFFCFD6D8, false, .55f);
    }

    private static void appendParkBench(Builder b, float x, float y, float z, boolean alongZ) {
        float w = alongZ ? .62f : 2.1f;
        float d = alongZ ? 2.1f : .62f;
        b.box(x, y + .44f, z, w, .08f, d, 0xFF8B6240, .14f);
        b.box(x, y + .22f, z, w * .85f, .44f, d * .85f, 0xFF3A4248, .42f);
    }

    private static void appendBusShelter(Builder b, float x, float y, float z, float facingX) {
        b.box(x, y + 2.52f, z, 1.65f, .12f, 4.6f, 0xFF3E4A52, .45f);
        b.box(x - facingX * .72f, y + 1.26f, z, .08f, 2.45f, 4.3f, 0xFF7CA4B4, .62f);
        for (float dz : new float[]{-2.05f, 2.05f}) {
            b.box(x - facingX * .72f, y + 1.26f, z + dz, .12f, 2.52f, .12f, 0xFF394248, .52f);
            b.box(x + facingX * .68f, y + 1.26f, z + dz, .10f, 2.52f, .10f, 0xFF394248, .52f);
        }
        b.box(x - facingX * .28f, y + .48f, z, .48f, .09f, 2.8f, 0xFF9C7248, .18f);
        b.box(x - facingX * .64f, y + 1.35f, z + 1.4f, .10f, 1.45f, .95f, 0xFFE8C14D, 2.0f);
    }

    /** Builds one multi-story urban structure with lobby, windows, trim, and rooftop details. */
    private static void appendCityBuilding(Builder b, CityDistrict.Building bd) {
        float x = bd.x, z = bd.z, w = bd.width, d = bd.depth, h = bd.height;
        float baseY = CityDistrict.insideDistrict(x, z) ? .16f : Simulation.terrainHeight(x, z);

        if (bd.style == CityDistrict.STYLE_SKYSCRAPER) {
            float lobbyH = 4.6f;
            // Granite ground-floor lobby plinth & entrance canopy.
            b.box(x, baseY + lobbyH * .5f, z, w, lobbyH, d, 0xFF475159, .22f);
            b.box(x, baseY + lobbyH * .44f, z, w + .08f, lobbyH * .55f, d - 2.6f, 0xFF283D4A, .68f);
            b.box(x, baseY + lobbyH * .44f, z, w - 2.6f, lobbyH * .55f, d + .08f, 0xFF283D4A, .68f);
            b.box(x, baseY + lobbyH + .12f, z, w + .8f, .24f, d + .8f, bd.trimColor, .35f);

            // Main tower shaft (slightly inset above lobby plinth).
            float shaftH = h - lobbyH;
            float sw = w * .94f, sd = d * .94f;
            b.box(x, baseY + lobbyH + shaftH * .5f, z, sw, shaftH, sd, bd.wallColor, .20f);

            // Continuous sleek reflective glass curtain bands every 3.6 m.
            int bands = Math.max(3, (int) (shaftH / 3.6f));
            float bandStep = shaftH / bands;
            int glassColor = (bd.seed & 1) == 0 ? 0xFF2C4557 : 0xFF344F60;
            for (int f = 0; f < bands; f++) {
                float fy = baseY + lobbyH + (f + .52f) * bandStep;
                float bandH = bandStep * .58f;
                b.box(x, fy, z, sw + .12f, bandH, sd - 1.2f, glassColor, .68f);
                b.box(x, fy, z, sw - 1.2f, bandH, sd + .12f, glassColor, .68f);
                // Select warm lit office floors glow at dusk/night!
                if (Math.floorMod(bd.seed * 7 + f * 3, 5) == 0) {
                    float litOffX = ((f & 1) == 0 ? -.22f : .22f) * sw;
                    b.box(x + litOffX, fy, z, sw * .26f, bandH * .76f, sd + .18f,
                            0xFFFFE29E, 2.0f);
                    b.box(x, fy, z + ((f & 1) == 0 ? .20f : -.20f) * sd,
                            sw + .18f, bandH * .76f, sd * .26f, 0xFFE8F1FF, 2.0f);
                }
            }
            // Corner architectural concrete pilasters.
            for (float sx : new float[]{-1f, 1f}) {
                for (float sz : new float[]{-1f, 1f}) {
                    b.box(x + sx * (sw * .5f - .25f), baseY + lobbyH + shaftH * .5f,
                            z + sz * (sd * .5f - .25f), .75f, shaftH + .2f, .75f,
                            bd.wallColor, .18f);
                }
            }
            // Rooftop parapet, stepped penthouse crown, and spire.
            b.box(x, baseY + h + .35f, z, sw + .5f, .70f, sd + .5f, bd.trimColor, .32f);
            float crownH = Math.min(7.5f, h * .14f);
            b.box(x, baseY + h + .70f + crownH * .5f, z, sw * .58f, crownH, sd * .58f,
                    bd.trimColor, .28f);
            if (h > 42f) {
                b.cylinder(x, baseY + h + crownH + 5.5f, z, .14f, 10f, 6, 0xFFB8C0C4, false, .55f);
                b.box(x, baseY + h + crownH + 10.6f, z, .34f, .34f, .34f, 0xFFFF3A32, 2.0f);
            }
            return;
        }

        if (bd.style == CityDistrict.STYLE_APARTMENT) {
            float shopH = 4.0f;
            // Ground-floor mixed-use storefront + colored wrap awning.
            b.box(x, baseY + shopH * .5f, z, w, shopH, d, 0xFF51585E, .16f);
            b.box(x, baseY + 1.9f, z, w + .08f, 2.2f, d - 2.4f, 0xFF2B3F4C, .58f);
            b.box(x, baseY + 1.9f, z, w - 2.4f, 2.2f, d + .08f, 0xFF2B3F4C, .58f);
            b.box(x, baseY + 3.45f, z, w + 1.2f, .38f, d + 1.2f, bd.accentColor, .18f);

            // Brick/concrete residential upper mass.
            float upperH = h - shopH;
            b.box(x, baseY + shopH + upperH * .5f, z, w - .2f, upperH, d - .2f, bd.wallColor, .12f);
            int floors = Math.max(2, (int) (upperH / 3.2f));
            float step = upperH / floors;
            for (int f = 0; f < floors; f++) {
                float fy = baseY + shopH + (f + .52f) * step;
                // Recessed window strips on all 4 facades.
                int colsX = Math.max(2, (int) (w / 4.8f));
                for (int c = 0; c < colsX; c++) {
                    float wx = x - w * .38f + (colsX == 1 ? 0f : c * (w * .76f / (colsX - 1)));
                    boolean lit = Math.floorMod(bd.seed + f * 5 + c * 3, 7) == 0;
                    b.box(wx, fy, z, 1.85f, 1.45f, d + .04f,
                            lit ? 0xFFFFDF95 : 0xFF2D3F4B, lit ? 2.0f : .52f);
                }
                int colsZ = Math.max(2, (int) (d / 4.8f));
                for (int c = 0; c < colsZ; c++) {
                    float wz = z - d * .38f + (colsZ == 1 ? 0f : c * (d * .76f / (colsZ - 1)));
                    boolean lit = Math.floorMod(bd.seed + f * 3 + c * 7, 7) == 0;
                    b.box(x, fy, wz, w + .04f, 1.45f, 1.85f,
                            lit ? 0xFFFFDF95 : 0xFF2D3F4B, lit ? 2.0f : .52f);
                }
            }
            // Roof cornice & rooftop HVAC/water tank.
            b.box(x, baseY + h + .25f, z, w + .55f, .50f, d + .55f, bd.trimColor, .18f);
            b.box(x - w * .22f, baseY + h + 1.15f, z + d * .18f,
                    3.2f, 1.4f, 2.6f, 0xFF8C9498, .25f);
            if (bd.rooftopSign) appendRooftopSign(b, x, baseY + h + .5f, z, w, bd.accentColor);
            return;
        }

        if (bd.style == CityDistrict.STYLE_PARKING_DECK) {
            int decks = 4;
            float deckH = h / decks;
            b.box(x, baseY + h * .5f, z, w - 1.2f, h - .4f, d - 1.2f, 0xFF353D42, .08f);
            for (int f = 0; f <= decks; f++) {
                float fy = baseY + f * deckH;
                b.box(x, fy + .55f, z, w, 1.10f, d, 0xFFB2B8B8, .10f);
                if (f < decks) {
                    b.box(x, fy + 1.12f, z, w + .06f, .10f, d + .06f, 0xFFE5B946, .18f);
                }
            }
            // Corner stair/elevator tower.
            b.box(x + w * .38f, baseY + (h + 2.8f) * .5f, z + d * .36f,
                    5.2f, h + 2.8f, 5.2f, 0xFF7D888E, .22f);
            return;
        }

        if (bd.style == CityDistrict.STYLE_WAREHOUSE) {
            b.box(x, baseY + h * .5f, z, w, h, d, bd.wallColor, .18f);
            b.box(x, baseY + h + .28f, z, w + .6f, .56f, d + .6f, 0xFF566068, .32f);
            b.box(x, baseY + h * .76f, z, w + .10f, .95f, d + .10f, bd.accentColor, .24f);
            // Roll-up loading bay doors facing the highway/street.
            for (int bay = -1; bay <= 1; bay++) {
                float bz = z + bay * (d * .26f);
                b.box(x - w * .5f - .04f, baseY + 2.2f, bz, .08f, 4.1f, 3.6f, 0xFF39434B, .35f);
                b.box(x + w * .5f + .04f, baseY + 2.2f, bz, .08f, 4.1f, 3.6f, 0xFF39434B, .35f);
            }
            return;
        }

        // STYLE_RETAIL: vibrant corner shop / diner / showroom with bright storefront & sign.
        b.box(x, baseY + h * .5f, z, w, h, d, bd.wallColor, .14f);
        b.box(x, baseY + 2.1f, z, w + .08f, 2.7f, d - 2.0f, 0xFF2E4958, .62f);
        b.box(x, baseY + 2.1f, z, w - 2.0f, 2.7f, d + .08f, 0xFF2E4958, .62f);
        // Warm interior glow visible through retail glass.
        b.box(x, baseY + 2.1f, z, w + .10f, 1.3f, d * .42f, 0xFFFFE5AE, 2.0f);
        b.box(x, baseY + 3.9f, z, w + 1.5f, .44f, d + 1.5f, bd.accentColor, .20f);
        b.box(x, baseY + h + .26f, z, w + .45f, .52f, d + .45f, bd.trimColor, .20f);
        if (bd.rooftopSign) appendRooftopSign(b, x, baseY + h + .52f, z, w, bd.accentColor);
    }

    private static void appendRooftopSign(Builder b, float x, float y, float z,
                                          float buildingW, int color) {
        float signW = Math.min(11f, buildingW * .66f);
        b.box(x - signW * .32f, y + 1.4f, z, .22f, 2.8f, .22f, 0xFF475056, .45f);
        b.box(x + signW * .32f, y + 1.4f, z, .22f, 2.8f, .22f, 0xFF475056, .45f);
        b.box(x, y + 2.8f, z, signW, 2.3f, .28f, color, .26f);
        b.box(x, y + 2.8f, z, signW * .78f, .45f, .34f, 0xFFF2F5F0, 2.0f);
    }

    private static void roadStripe(Builder b, float x0, float y0, float z0,
                                   float x1, float y1, float z1,
                                   float nx, float nz, float width, int color) {
        float half = width * .5f;
        b.quad(p(x0 - nx * half, y0, z0 - nz * half),
                p(x1 - nx * half, y1, z1 - nz * half),
                p(x1 + nx * half, y1, z1 + nz * half),
                p(x0 + nx * half, y0, z0 + nz * half), color, 1f, .02f);
    }

    /** The wheel-contact pad and the visible test markings use the same coordinates. */
    private static void appendHandlingTestArea(Builder b) {
        float cx=HandlingTestArea.SKIDPAD_X,cz=HandlingTestArea.SKIDPAD_Z;
        float radius=HandlingTestArea.SKIDPAD_RADIUS;
        for(int i=0;i<80;i++) {
            float a=(float)(2*Math.PI*i/80),c=(float)(2*Math.PI*(i+1)/80);
            float ax=cx+radius*(float)Math.cos(a),az=cz+radius*(float)Math.sin(a);
            float bx=cx+radius*(float)Math.cos(c),bz=cz+radius*(float)Math.sin(c);
            b.tri(p(cx,.037f,cz),p(ax,.037f,az),p(bx,.037f,bz),
                    0xFF353F45,1f,-.035f);
            appendSkidpadRingSegment(b,cx,cz,radius-.65f,radius-.48f,a,c,
                    0xFFE6EAE5);
            if(i%2==0)
                appendSkidpadRingSegment(b,cx,cz,
                        HandlingTestArea.SKIDPAD_TARGET_RADIUS-2.0f,
                        HandlingTestArea.SKIDPAD_TARGET_RADIUS-1.78f,
                        a,c,0xFF8EC2CD);
            if(i%2==1)
                appendSkidpadRingSegment(b,cx,cz,
                        HandlingTestArea.SKIDPAD_TARGET_RADIUS+1.78f,
                        HandlingTestArea.SKIDPAD_TARGET_RADIUS+2.0f,
                        a,c,0xFF8EC2CD);
        }
        b.box(cx,.071f,cz-HandlingTestArea.SKIDPAD_TARGET_RADIUS,
                4.3f,.016f,.17f,0xFFF2E8C8,.03f);
        b.box(cx,.07f,cz,.20f,.015f,6f,0xFF9ABDC0,.03f);
        b.box(cx,.07f,cz,6f,.015f,.20f,0xFF9ABDC0,.03f);

        float dragX=HandlingTestArea.DRAG_X;
        for(int z=(int)HandlingTestArea.DRAG_START_Z;
            z<HandlingTestArea.DRAG_END_Z;z+=20) {
            int color=z<HandlingTestArea.DRAG_FINISH_Z
                    ?0xFFDBE3DF:0xFF94A1A1;
            for(float side:new float[]{-5.3f,5.3f})
                b.box(dragX+side,.072f,z+4f,.12f,.016f,8f,color,.03f);
        }
        b.box(dragX,.073f,HandlingTestArea.DRAG_START_Z,
                20.5f,.018f,.40f,0xFFF0EAD3,.035f);
        for(int row=0;row<2;row++) for(int column=0;column<10;column++) {
            float tileX=dragX-9f+column*2f;
            float tileZ=HandlingTestArea.DRAG_FINISH_Z+row*1.7f;
            b.box(tileX,.074f,tileZ,2f,.018f,1.7f,
                    (row+column)%2==0?0xFFECEEE7:0xFF263238,.025f);
        }
        for(int z=(int)HandlingTestArea.DRAG_START_Z+200;
            z<HandlingTestArea.DRAG_FINISH_Z;z+=200) {
            b.box(dragX-14.1f,.85f,z,.10f,1.70f,.10f,
                    0xFF8C9B9F,.27f);
            b.box(dragX-14.1f,1.56f,z,1.20f,.60f,.11f,
                    0xFF284C59,.29f);
            b.box(dragX+14.1f,.85f,z,.10f,1.70f,.10f,
                    0xFF8C9B9F,.27f);
            b.box(dragX+14.1f,1.56f,z,1.20f,.60f,.11f,
                    0xFF284C59,.29f);
        }

        float slalomX=HandlingTestArea.SLALOM_X;
        b.box(slalomX,.075f,HandlingTestArea.SLALOM_START_Z,
                15.6f,.017f,.23f,0xFFE8E6D6,.02f);
        b.box(slalomX,.075f,HandlingTestArea.SLALOM_FINISH_Z,
                15.6f,.017f,.23f,0xFFE8E6D6,.02f);
        for(int gate=0;gate<HandlingTestArea.SLALOM_GATE_COUNT;gate++) {
            float z=HandlingTestArea.slalomGateZ(gate);
            b.box(slalomX,.073f,z,12f,.014f,.09f,
                    gate%2==0?0xFF89BFC9:0xFFDDC58A,.02f);
        }
    }

    private static void appendSkidpadRingSegment(Builder b,float cx,float cz,
                                                  float inner,float outer,
                                                  float a,float c,int color) {
        b.quad(p(cx+inner*(float)Math.cos(a),.071f,
                        cz+inner*(float)Math.sin(a)),
                p(cx+outer*(float)Math.cos(a),.071f,
                        cz+outer*(float)Math.sin(a)),
                p(cx+outer*(float)Math.cos(c),.071f,
                        cz+outer*(float)Math.sin(c)),
                p(cx+inner*(float)Math.cos(c),.071f,
                        cz+inner*(float)Math.sin(c)),color,1f,.03f);
    }

    private static void appendBridgeSegment(Builder b, float x0, float y0, float z0,
                                            float x1, float y1, float z1,
                                            float nx, float nz, float half) {
        if (y0 < .20f && y1 < .20f) return;
        for (float side : new float[]{-1f, 1f}) {
            float sx0 = x0 + side * nx * half, sz0 = z0 + side * nz * half;
            float sx1 = x1 + side * nx * half, sz1 = z1 + side * nz * half;
            b.quad(p(sx0, y0 + .03f, sz0), p(sx1, y1 + .03f, sz1),
                    p(sx1, y1 - .32f, sz1), p(sx0, y0 - .32f, sz0),
                    0xFF9DA4A2, 1f, .25f);
            b.quad(p(sx0, y0 + .12f, sz0), p(sx1, y1 + .12f, sz1),
                    p(sx1, y1 + .88f, sz1), p(sx0, y0 + .88f, sz0),
                    0xFF8E9A9A, 1f, .45f);
            b.quad(p(sx0 + nx * .03f, y0 + .82f, sz0 + nz * .03f),
                    p(sx1 + nx * .03f, y1 + .82f, sz1 + nz * .03f),
                    p(sx1 + nx * .03f, y1 + .92f, sz1 + nz * .03f),
                    p(sx0 + nx * .03f, y0 + .92f, sz0 + nz * .03f),
                    0xFFD8DBD3, 1f, .42f);
        }
    }

    private static void appendRestArea(Builder b) {
        float x = RoadNetwork.REST_X, z = RoadNetwork.REST_Z;
        float hx = RoadNetwork.REST_HALF_X, hz = RoadNetwork.REST_HALF_Z;
        float y = RoadNetwork.terrainHeight(x, z);
        b.quad(p(x - hx, y + .044f, z - hz), p(x + hx, y + .044f, z - hz),
                p(x + hx, y + .044f, z + hz), p(x - hx, y + .044f, z + hz),
                0xFF444D52, 1f, .03f);
        for (int i = 0; i < RoadNetwork.parkingStallCount(); i++) {
            float stallX = RoadNetwork.parkingStallX(i);
            float stallZ = RoadNetwork.parkingStallZ(i);
            b.box(stallX - 5.4f, y + .067f, stallZ, .10f, .014f, 12.9f,
                    0xFFE5E8E1, .025f);
            b.box(stallX + 5.4f, y + .067f, stallZ, .10f, .014f, 12.9f,
                    0xFFE5E8E1, .025f);
            b.box(stallX, y + .067f, stallZ - 6.45f, 10.9f, .014f, .10f,
                    0xFFE5E8E1, .025f);
        }
        for (int zz = -118; zz <= -12; zz += 3) {
            b.box(x, y + .061f, zz, .12f, .014f, 1.5f,
                    0xFFE9C45B, .02f);
        }
    }

    private static void appendRoadFeatures(Builder b) {
        for (int i = 0; i < RoadNetwork.featureCount(); i++) {
            int type = RoadNetwork.featureType(i);
            float x = RoadNetwork.featureX(i), z = RoadNetwork.featureZ(i);
            float y = RoadNetwork.terrainHeight(x, z);
            if (type == RoadNetwork.FEATURE_FUEL_CANOPY) {
                for (float sx : new float[]{-6.8f, 6.8f})
                    for (float sz : new float[]{-4f, 4f})
                        b.box(x + sx, y + 2.3f, z + sz, .33f, 4.6f, .33f,
                                0xFFCDD2CD, .32f);
                b.box(x, y + 4.77f, z, 17.4f, .48f, 11.2f,
                        0xFFE8EBE4, .34f);
                b.box(x, y + 4.93f, z - 5.57f, 17.6f, .25f, .17f,
                        0xFFDF5B4F, .34f);
                for (float sx : new float[]{-3.2f, 3.2f}) {
                    b.box(x + sx, y + .82f, z, 1.35f, 1.65f, 1.2f,
                            0xFF495D67, .35f);
                    b.box(x + sx, y + 1.35f, z - .61f, 1.10f, .46f, .07f,
                            0xFF263941, .35f);
                }
            } else if (type == RoadNetwork.FEATURE_REST_BUILDING) {
                b.box(x, y + 2.75f, z, 20f, 5.5f, 15f,
                        0xFFB4B6AB, .14f);
                b.box(x, y + 5.7f, z, 21f, .40f, 16f,
                        0xFF50616C, .30f);
                for (int q = -1; q <= 1; q++) {
                    b.box(x + q * 5.3f, y + 2.7f, z - 7.55f,
                            3.3f, 2.4f, .05f, 0xFF425E6B, .50f);
                }
            } else if (type == RoadNetwork.FEATURE_LOOKOUT) {
                b.box(x, y + .27f, z, 18f, .38f, 9f,
                        0xFF9C8061, .13f);
                for (float sx : new float[]{-8f, 8f})
                    for (float sz : new float[]{-4f, 4f})
                        b.box(x + sx, y + .91f, z + sz, .16f, 1.2f, .16f,
                                0xFF796551, .10f);
            } else if (type == RoadNetwork.FEATURE_BRIDGE_PIER) {
                float deck = RoadNetwork.bridgeDeckHeight(x, z);
                if (Float.isNaN(deck)) deck = RoadNetwork.BRIDGE_CLEARANCE;
                b.box(x, y + deck * .5f, z, 1.25f, deck, 1.25f,
                        0xFFB8BBB4, .15f);
                b.box(x, y + deck - .18f, z, 2.0f, .36f, 2.0f,
                        0xFF8F9998, .18f);
            } else if (type == RoadNetwork.FEATURE_TRAIL_SIGN) {
                b.box(x, y + 1.45f, z, .14f, 2.9f, .14f,
                        0xFF816247, .10f);
                b.box(x, y + 2.35f, z, 2.45f, .82f, .15f,
                        0xFF557758, .22f);
            }
        }
    }

    private Builder buildDetails() {
        Builder b = new Builder();
        appendRoadNetwork(b);
        // The proving ground remains connected to the streamed highway.
        for (int x = -41; x < 45; x += 9) {
            float y = Simulation.terrainHeight(x,-20)+.05f;
            b.box(x,y,-20,4f,.018f,.13f,0xFFE5D7A5,.02f);
        }
        for (int z = -64; z < -22; z += 7) {
            float y = Simulation.terrainHeight(-22,z)+.06f;
            b.box(-22,y,z,.10f,.018f,3.4f,0xFFD2B96B,.02f);
        }
        // Proving-ground lane stripes outside the high-speed corridor.
        for (int x = -36; x <= 36; x += 6) {
            if (Math.abs(x) < 12) continue;
            float y = Simulation.terrainHeight(x,-42)+.055f;
            b.box(x,y,-42,3f,.02f,.16f,0xFFE8ECE6,.02f);
        }
        // Facility buildings, garage bays, and elevated steel crossbars.
        float buildingY = Simulation.terrainHeight(31,-56);
        b.box(31,buildingY+3.8f,-56,17f,7.6f,23f,0xFFB5B8B0,.15f);
        b.box(31,buildingY+7.75f,-56,18.4f,.35f,24.4f,0xFF58656E,.35f);
        for (int i=0;i<3;i++) {
            float z=-64+i*7.6f;
            b.box(22.39f,buildingY+2.1f,z,.05f,4.05f,5.9f,0xFF303C45,.3f);
            b.box(22.34f,buildingY+3.65f,z,.07f,.13f,5.6f,0xFFE5AA42,.45f);
        }
        b.box(22.25f,buildingY+6.35f,-56,.12f,.7f,16.5f,0xFF244753,.35f);
        // Roadside barriers where the asphalt leaves the test facility.
        for (int z=-31;z<38;z+=6) for (float x:new float[]{-8.8f,8.8f}) {
            if (z >= -31 && z <= -13) continue; // Cross-road entrance is drivable.
            float y=Simulation.terrainHeight(x,z);
            b.box(x,y+.55f,z,.16f,1.1f,.16f,0xFF969FA0,.5f);
            b.box(x,y+.72f,z,.19f,.2f,5.9f,0xFFAFB7B7,.55f);
        }
        // Sparse low-poly pines and boulders frame the drivable ground.
        for (int i=0;i<88;i++) {
            float x=(float)Math.sin(i*81.23)*142f;
            float z=(float)Math.cos(i*36.77)*142f;
            if (Math.abs(x)<14f || (z<-32 && z>-95 && Math.abs(x)<48f)
                    || RoadNetwork.roadEdgeDistance(x,z) < 2f) continue;
            float y=Simulation.terrainHeight(x,z);
            float h=2.5f+(i%5)*.57f;
            b.cylinder(x,y+h*.16f,z,.13f,h*.32f,5,0xFF634B35,false,.05f);
            cone(b,x,y+h*.36f,z, h*.30f,h*.43f, 0xFF385F4B,6);
            cone(b,x,y+h*.56f,z, h*.24f,h*.42f, 0xFF426D52,6);
            cone(b,x,y+h*.76f,z, h*.18f,h*.36f, 0xFF527C59,6);
        }
        for (Simulation.Obstacle o : Simulation.OBSTACLES) {
            float x=(float)o.x, z=(float)o.z, w=(float)o.width, d=(float)o.depth, h=(float)o.height;
            float y=Simulation.terrainHeight(x,z);
            if (o.kind == 0) {
                b.box(x,y+h*.5f,z,w,h,d,0xFFB3B8B5,.05f);
                b.box(x,y+h*.72f,z-d*.505f,w*.9f,.10f,.03f,0xFFEAC84B,.08f);
                b.box(x,y+h*.40f,z-d*.506f,w*.9f,.11f,.03f,0xFF30383C,.08f);
            } else if (o.kind == 1) {
                b.box(x,y+h*.5f,z,w,h,d,0xFF7D898B,.65f);
                b.box(x,y+h*.8f,z,w*1.07f,.10f,d*.9f,0xFFE7AF49,.30f);
            } else if (o.kind == Simulation.Obstacle.ROCK) {
                rock(b,x,y,z,w,h,d);
            }
        }
        return b;
    }

    private static float circuitSurfaceY(float baseY, float hw, float sinBank, float signedOff) {
        return baseY - clamp(signedOff, -(hw + 3.5f), hw + 3.5f) * sinBank;
    }

    private static int circuitGrassColor(float x, float z) {
        float field = (float) (Math.sin(x * 0.028f + z * 0.019f) * Math.cos(z * 0.031f - x * 0.017f));
        return blendTerrainColor(0xFF476D43, 0xFF60824E, field * 0.5f + 0.5f);
    }

    private static void emitCircuitRibbon(Builder b, float side,
                                          float x0, float y0, float z0, float nx0, float nz0, float hw0, float sb0,
                                          float x1, float y1, float z1, float nx1, float nz1, float hw1, float sb1,
                                          float dIn0, float dOut0, float dyIn0, float dyOut0,
                                          float dIn1, float dOut1, float dyIn1, float dyOut1,
                                          int color, float gloss) {
        float sIn0 = side * dIn0, sOut0 = side * dOut0;
        float sIn1 = side * dIn1, sOut1 = side * dOut1;
        float[] pIn0 = p(x0 + nx0 * sIn0, circuitSurfaceY(y0, hw0, sb0, sIn0) + dyIn0, z0 + nz0 * sIn0);
        float[] pIn1 = p(x1 + nx1 * sIn1, circuitSurfaceY(y1, hw1, sb1, sIn1) + dyIn1, z1 + nz1 * sIn1);
        float[] pOut1 = p(x1 + nx1 * sOut1, circuitSurfaceY(y1, hw1, sb1, sOut1) + dyOut1, z1 + nz1 * sOut1);
        float[] pOut0 = p(x0 + nx0 * sOut0, circuitSurfaceY(y0, hw0, sb0, sOut0) + dyOut0, z0 + nz0 * sOut0);
        if (side > 0f) {
            b.quad(pIn0, pIn1, pOut1, pOut0, color, 1f, gloss);
        } else {
            b.quad(pOut0, pOut1, pIn1, pIn0, color, 1f, gloss);
        }
    }

    /** Builds the high-detail procedural Full FIA Nürburgring GP circuit: multi-band rubbered tarmac, 3D kerbs, catch fencing, marshal posts & landmarks. */
    private Builder buildNurburgringGpDetails() {
        Builder b = new Builder();
        int segCount = NurburgringGpTrack.segmentCount();
        final int TARMAC_CLEAN = 0xFF333B43;
        final int TARMAC_DIRTY = 0xFF3D454D;
        final int TARMAC_GROOVE = 0xFF232930;
        final int TARMAC_BRAKE = 0xFF1A1F25;
        final int RUNOFF_TARMAC = 0xFF414951;
        final int PIT_APRON = 0xFF3B434B;
        final int ASTROTURF = 0xFF2B6939;
        final int WHITE_LINE = 0xFFEDF0EA;
        final int KERB_RED = 0xFFC82D29;
        final int KERB_WHITE = 0xFFECEFE9;
        final int KERB_DARK = 0xFF7D201D;
        final int GRAVEL_CURB = 0xFFC5CAC6;
        final int GRAVEL_A = 0xFFC4AD84;
        final int GRAVEL_B = 0xFFBCA47B;
        final int ARMCO_RAIL = 0xFFB7BFC6;
        final int ARMCO_GROOVE = 0xFF6B737B;
        final int ARMCO_POST = 0xFF565E66;
        final int FENCE_POST = 0xFF4C555E;
        final int FENCE_WIRE = 0xFF8C97A0;
        final int[] SPONSOR_A = { 0xFF195CA8, 0xFFE6BC22, 0xFFC82D29, 0xFF1E242B, 0xFF2A7B4F };
        final int[] SPONSOR_B = { 0xFFE6BC22, 0xFF1A2026, 0xFFECEFE9, 0xFFE6BC22, 0xFFECEFE9 };

        // Cross-section fractions across [-1, +1] of track halfWidth (5 smooth bands)
        final float[] bandFrac = { -1.0f, -0.64f, -0.22f, 0.22f, 0.64f, 1.0f };

        for (int i = 0; i < segCount; i++) {
            int j = (i + 1) % segCount;
            float x0 = NurburgringGpTrack.segmentX(i), y0 = NurburgringGpTrack.segmentY(i), z0 = NurburgringGpTrack.segmentZ(i);
            float x1 = NurburgringGpTrack.segmentX(j), y1 = NurburgringGpTrack.segmentY(j), z1 = NurburgringGpTrack.segmentZ(j);
            float nx0 = NurburgringGpTrack.segmentNormalX(i), nz0 = NurburgringGpTrack.segmentNormalZ(i);
            float nx1 = NurburgringGpTrack.segmentNormalX(j), nz1 = NurburgringGpTrack.segmentNormalZ(j);
            float hw0 = NurburgringGpTrack.segmentHalfWidth(i), hw1 = NurburgringGpTrack.segmentHalfWidth(j);
            float sb0 = (float) Math.sin(NurburgringGpTrack.segmentBanking(i));
            float sb1 = (float) Math.sin(NurburgringGpTrack.segmentBanking(j));
            float s0 = NurburgringGpTrack.segmentDistance(i);
            float rl0 = NurburgringGpTrack.segmentRacingOffset(i);
            float brakeRubber = NurburgringGpTrack.segmentBrakingRubber(i);

            // 1. Multi-band banked racing tarmac with integrated rubbered-in groove & braking-zone darkening
            for (int band = 0; band < 5; band++) {
                float uL = bandFrac[band], uR = bandFrac[band + 1];
                float uMid = (uL + uR) * 0.5f;
                float off0L = uL * hw0, off0R = uR * hw0;
                float off1L = uL * hw1, off1R = uR * hw1;
                float midDistToGroove = Math.abs(uMid * hw0 - rl0);
                float grooveMix = clamp(1f - midDistToGroove / 3.4f, 0f, 1f);
                int baseCol = (band == 0 || band == 4) ? TARMAC_DIRTY : TARMAC_CLEAN;
                int bandCol = blendTerrainColor(baseCol, TARMAC_GROOVE, grooveMix * 0.85f);
                if (brakeRubber > 0.05f && grooveMix > 0.15f) {
                    bandCol = blendTerrainColor(bandCol, TARMAC_BRAKE, brakeRubber * grooveMix * 0.80f);
                }
                b.quad(
                        p(x0 + nx0 * off0L, y0 - off0L * sb0 + 0.050f, z0 + nz0 * off0L),
                        p(x1 + nx1 * off1L, y1 - off1L * sb1 + 0.050f, z1 + nz1 * off1L),
                        p(x1 + nx1 * off1R, y1 - off1R * sb1 + 0.050f, z1 + nz1 * off1R),
                        p(x0 + nx0 * off0R, y0 - off0R * sb0 + 0.050f, z0 + nz0 * off0R),
                        bandCol, 1f, -0.052f);
            }

            // 2. Crisp white FIA track-limit edge lines
            for (float side : new float[]{-1f, 1f}) {
                float eIn0 = side * (hw0 - 0.36f), eOut0 = side * (hw0 - 0.10f);
                float eIn1 = side * (hw1 - 0.36f), eOut1 = side * (hw1 - 0.10f);
                b.quad(
                        p(x0 + nx0 * eIn0, y0 - eIn0 * sb0 + 0.066f, z0 + nz0 * eIn0),
                        p(x1 + nx1 * eIn1, y1 - eIn1 * sb1 + 0.066f, z1 + nz1 * eIn1),
                        p(x1 + nx1 * eOut1, y1 - eOut1 * sb1 + 0.066f, z1 + nz1 * eOut1),
                        p(x0 + nx0 * eOut0, y0 - eOut0 * sb0 + 0.066f, z0 + nz0 * eOut0),
                        WHITE_LINE, 1f, 0.03f);
            }

            // 3. True 3D Sculpted FIA Rumble Kerbs + Smoothly Tapered Astroturf + Apex Sausage Kerbs
            for (int sideIdx = 0; sideIdx < 2; sideIdx++) {
                float side = sideIdx == 0 ? -1f : 1f;
                float k0 = sideIdx == 0 ? NurburgringGpTrack.segmentLeftKerb(i) : NurburgringGpTrack.segmentRightKerb(i);
                float k1 = sideIdx == 0 ? NurburgringGpTrack.segmentLeftKerb(j) : NurburgringGpTrack.segmentRightKerb(j);
                if (k0 < 0.35f && k1 < 0.35f) continue;

                // Green FIA astroturf strip immediately behind the kerb, tapering cleanly at ends
                float atInD0 = k0 > 0.35f ? hw0 + NurburgringGpTrack.KERB_WIDTH - 0.06f : hw0 + 0.02f;
                float atOutD0 = k0 > 0.35f ? hw0 + NurburgringGpTrack.KERB_WIDTH + 1.45f : hw0 + 0.35f;
                float atInD1 = k1 > 0.35f ? hw1 + NurburgringGpTrack.KERB_WIDTH - 0.06f : hw1 + 0.02f;
                float atOutD1 = k1 > 0.35f ? hw1 + NurburgringGpTrack.KERB_WIDTH + 1.45f : hw1 + 0.35f;
                emitCircuitRibbon(b, side,
                        x0, y0, z0, nx0, nz0, hw0, sb0,
                        x1, y1, z1, nx1, nz1, hw1, sb1,
                        atInD0, atOutD0, 0.044f, 0.042f,
                        atInD1, atOutD1, 0.044f, 0.042f,
                        ASTROTURF, -0.75f);

                int stripes = 2;
                for (int st = 0; st < stripes; st++) {
                    float t0 = st / (float) stripes, t1 = (st + 1) / (float) stripes;
                    float sx0 = x0 + (x1 - x0) * t0, sy0 = y0 + (y1 - y0) * t0, sz0 = z0 + (z1 - z0) * t0;
                    float sx1 = x0 + (x1 - x0) * t1, sy1 = y0 + (y1 - y0) * t1, sz1 = z0 + (z1 - z0) * t1;
                    float snx0 = nx0 + (nx1 - nx0) * t0, snz0 = nz0 + (nz1 - nz0) * t0;
                    float snx1 = nx0 + (nx1 - nx0) * t1, snz1 = nz0 + (nz1 - nz0) * t1;
                    float shw0 = hw0 + (hw1 - hw0) * t0, shw1 = hw0 + (hw1 - hw0) * t1;
                    float ssb0 = sb0 + (sb1 - sb0) * t0, ssb1 = sb0 + (sb1 - sb0) * t1;
                    float offIn0 = side * (shw0 - 0.04f), offOut0 = side * (shw0 + NurburgringGpTrack.KERB_WIDTH);
                    float offIn1 = side * (shw1 - 0.04f), offOut1 = side * (shw1 + NurburgringGpTrack.KERB_WIDTH);
                    boolean red = (((int) Math.floor((s0 + st * 2.1f) / 1.85f)) & 1) == 0;
                    int kCol = red ? KERB_RED : KERB_WHITE;
                    int lipCol = red ? KERB_DARK : 0xFFC5CAC6;
                    float yBase0 = sy0 - offIn0 * ssb0 + 0.048f;
                    float yIn0 = yBase0 + 0.036f;
                    float yOut0 = sy0 - offOut0 * ssb0 + 0.135f;
                    float yBase1 = sy1 - offIn1 * ssb1 + 0.048f;
                    float yIn1 = yBase1 + 0.036f;
                    float yOut1 = sy1 - offOut1 * ssb1 + 0.135f;

                    float[] pIn0 = p(sx0 + snx0 * offIn0, yIn0, sz0 + snz0 * offIn0);
                    float[] pIn1 = p(sx1 + snx1 * offIn1, yIn1, sz1 + snz1 * offIn1);
                    float[] pOut1 = p(sx1 + snx1 * offOut1, yOut1, sz1 + snz1 * offOut1);
                    float[] pOut0 = p(sx0 + snx0 * offOut0, yOut0, sz0 + snz0 * offOut0);
                    float[] pBaseIn0 = p(sx0 + snx0 * offIn0, yBase0, sz0 + snz0 * offIn0);
                    float[] pBaseIn1 = p(sx1 + snx1 * offIn1, yBase1, sz1 + snz1 * offIn1);
                    float[] pBaseOut0 = p(sx0 + snx0 * offOut0, yOut0 - 0.088f, sz0 + snz0 * offOut0);
                    float[] pBaseOut1 = p(sx1 + snx1 * offOut1, yOut1 - 0.088f, sz1 + snz1 * offOut1);

                    // 3D beveled kerb top + inner lip + outer vertical drop
                    if (side > 0f) {
                        b.quad(pIn0, pIn1, pOut1, pOut0, kCol, 1f, 0.06f);
                        b.quad(pBaseIn0, pBaseIn1, pIn1, pIn0, lipCol, 1f, 0.04f);
                        b.quad(pOut0, pOut1, pBaseOut1, pBaseOut0, lipCol, 1f, 0.04f);
                    } else {
                        b.quad(pOut0, pOut1, pIn1, pIn0, kCol, 1f, 0.06f);
                        b.quad(pIn0, pIn1, pBaseIn1, pBaseIn0, lipCol, 1f, 0.04f);
                        b.quad(pBaseOut0, pBaseOut1, pOut1, pOut0, lipCol, 1f, 0.04f);
                    }
                }

                // Yellow/black FIA sausage kerbs on chicane & hairpin apexes
                boolean sausage = sideIdx == 0
                        ? NurburgringGpTrack.segmentLeftSausage(i)
                        : NurburgringGpTrack.segmentRightSausage(i);
                if (sausage && (i % 2 == 0)) {
                    float sOff = side * (hw0 + NurburgringGpTrack.KERB_WIDTH + 0.55f);
                    float sy = y0 - sOff * sb0 + 0.14f;
                    float segYaw = NurburgringGpTrack.yawFromTangent(
                            NurburgringGpTrack.segmentTangentX(i), NurburgringGpTrack.segmentTangentZ(i));
                    int sCol = ((i / 2) & 1) == 0 ? 0xFFE8B91C : 0xFF1F2328;
                    b.orientedBox(x0 + nx0 * sOff, sy, z0 + nz0 * sOff, segYaw, 0.42f, 0.16f, 2.2f, sCol, 0.14f);
                }
            }

            // 4. Runoff aprons, pebble gravel traps, spline Eifel grass verges, Armco, catch fencing & tire walls
            boolean inPitOpen = NurburgringGpTrack.isPitOpenZone(x0, z0);
            int grassCol = circuitGrassColor((x0 + x1) * 0.5f, (z0 + z1) * 0.5f);
            for (int sideIdx = 0; sideIdx < 2; sideIdx++) {
                float side = sideIdx == 0 ? -1f : 1f;
                if (inPitOpen && side > 0f) {
                    // Pit-lane straight open side: continuous paddock/pit apron + outer grass transition skirt
                    float pitOuter = NurburgringGpTrack.OUTER_PIT_WALL_X + 0.8f;
                    emitCircuitRibbon(b, 1f,
                            x0, y0, z0, nx0, nz0, hw0, sb0,
                            x1, y1, z1, nx1, nz1, hw1, sb1,
                            hw0 - 0.02f, pitOuter, 0.034f, 0.034f,
                            hw1 - 0.02f, pitOuter, 0.034f, 0.034f,
                            PIT_APRON, -0.038f);
                    emitCircuitRibbon(b, 1f,
                            x0, y0, z0, nx0, nz0, hw0, sb0,
                            x1, y1, z1, nx1, nz1, hw1, sb1,
                            pitOuter - 0.04f, pitOuter + 3.6f, 0.026f, 0.018f,
                            pitOuter - 0.04f, pitOuter + 3.6f, 0.026f, 0.018f,
                            grassCol, -0.75f);
                    emitCircuitRibbon(b, 1f,
                            x0, y0, z0, nx0, nz0, hw0, sb0,
                            x1, y1, z1, nx1, nz1, hw1, sb1,
                            pitOuter + 3.56f, pitOuter + 7.6f, 0.018f, -0.62f,
                            pitOuter + 3.56f, pitOuter + 7.6f, 0.018f, -0.62f,
                            grassCol, -0.75f);
                    continue;
                }
                float r0 = sideIdx == 0 ? NurburgringGpTrack.segmentLeftRunoff(i) : NurburgringGpTrack.segmentRightRunoff(i);
                float r1 = sideIdx == 0 ? NurburgringGpTrack.segmentLeftRunoff(j) : NurburgringGpTrack.segmentRightRunoff(j);
                boolean gravel0 = (sideIdx == 0 ? NurburgringGpTrack.segmentLeftGravel(i) : NurburgringGpTrack.segmentRightGravel(i)) && r0 > 6f;
                boolean gravel1 = (sideIdx == 0 ? NurburgringGpTrack.segmentLeftGravel(j) : NurburgringGpTrack.segmentRightGravel(j)) && r1 > 6f;
                boolean gravel = gravel0;
                float k0 = sideIdx == 0 ? NurburgringGpTrack.segmentLeftKerb(i) : NurburgringGpTrack.segmentRightKerb(i);
                float k1 = sideIdx == 0 ? NurburgringGpTrack.segmentLeftKerb(j) : NurburgringGpTrack.segmentRightKerb(j);

                // Paved safety apron right up against track/kerb edge (zero gap) and properly banked at outer edge
                float apInD0 = hw0 + (k0 > 0.35f ? NurburgringGpTrack.KERB_WIDTH - 0.04f : -0.02f);
                float apInD1 = hw1 + (k1 > 0.35f ? NurburgringGpTrack.KERB_WIDTH - 0.04f : -0.02f);
                float apOutD0 = hw0 + Math.max(2.0f, Math.min(gravel0 ? 3.85f : 4.65f, r0 - 0.8f));
                float apOutD1 = hw1 + Math.max(2.0f, Math.min(gravel1 ? 3.85f : 4.65f, r1 - 0.8f));
                emitCircuitRibbon(b, side,
                        x0, y0, z0, nx0, nz0, hw0, sb0,
                        x1, y1, z1, nx1, nz1, hw1, sb1,
                        apInD0, apOutD0, 0.034f, 0.034f,
                        apInD1, apOutD1, 0.034f, 0.034f,
                        RUNOFF_TARMAC, -0.028f);

                if (gravel0 && gravel1) {
                    // Pale concrete containment curb bordering gravel bed
                    float cIn0 = apOutD0 - 0.04f, cOut0 = cIn0 + 0.28f;
                    float cIn1 = apOutD1 - 0.04f, cOut1 = cIn1 + 0.28f;
                    emitCircuitRibbon(b, side,
                            x0, y0, z0, nx0, nz0, hw0, sb0,
                            x1, y1, z1, nx1, nz1, hw1, sb1,
                            cIn0, cOut0, 0.044f, 0.044f,
                            cIn1, cOut1, 0.044f, 0.044f,
                            GRAVEL_CURB, 0.05f);

                    // Continuous warm raked gravel trap (fine pebble detail added per-pixel by shader)
                    float gIn0 = cOut0 - 0.04f, gOut0 = hw0 + r0 - 0.80f;
                    float gIn1 = cOut1 - 0.04f, gOut1 = hw1 + r1 - 0.80f;
                    int gCol = blendTerrainColor(GRAVEL_B, GRAVEL_A, 0.5f + 0.5f * (float) Math.sin(i * 0.42f));
                    emitCircuitRibbon(b, side,
                            x0, y0, z0, nx0, nz0, hw0, sb0,
                            x1, y1, z1, nx1, nz1, hw1, sb1,
                            gIn0, gOut0, 0.024f, 0.020f,
                            gIn1, gOut1, 0.024f, 0.020f,
                            gCol, -0.60f);

                    // Grass footing strip directly under outer tire wall / Armco
                    emitCircuitRibbon(b, side,
                            x0, y0, z0, nx0, nz0, hw0, sb0,
                            x1, y1, z1, nx1, nz1, hw1, sb1,
                            gOut0 - 0.04f, hw0 + r0 + 0.65f, 0.020f, 0.024f,
                            gOut1 - 0.04f, hw1 + r1 + 0.65f, 0.020f, 0.024f,
                            grassCol, -0.75f);
                } else {
                    // Clean spline-aligned grass verge filling non-gravel & gravel-transition corridors
                    emitCircuitRibbon(b, side,
                            x0, y0, z0, nx0, nz0, hw0, sb0,
                            x1, y1, z1, nx1, nz1, hw1, sb1,
                            apOutD0 - 0.04f, hw0 + r0 + 0.65f, 0.026f, 0.024f,
                            apOutD1 - 0.04f, hw1 + r1 + 0.65f, 0.026f, 0.024f,
                            grassCol, -0.75f);
                    if (gravel0 || gravel1) {
                        // Smooth diagonal gravel wedge & curb on transition segment
                        float gIn0 = gravel0 ? apOutD0 - 0.02f : apOutD0 + 0.20f;
                        float gIn1 = gravel1 ? apOutD1 - 0.02f : apOutD1 + 0.20f;
                        float gOut0 = gravel0 ? hw0 + r0 - 0.80f : gIn0 + 0.10f;
                        float gOut1 = gravel1 ? hw1 + r1 - 0.80f : gIn1 + 0.10f;
                        emitCircuitRibbon(b, side,
                                x0, y0, z0, nx0, nz0, hw0, sb0,
                                x1, y1, z1, nx1, nz1, hw1, sb1,
                                gIn0, gOut0, 0.032f, 0.030f,
                                gIn1, gOut1, 0.032f, 0.030f,
                                GRAVEL_A, -0.60f);
                    }
                }

                // Level shoulder outside catch fence -> tucked skirt blending smoothly into outer Eifel hills
                emitCircuitRibbon(b, side,
                        x0, y0, z0, nx0, nz0, hw0, sb0,
                        x1, y1, z1, nx1, nz1, hw1, sb1,
                        hw0 + r0 + 0.60f, hw0 + r0 + 3.60f, 0.024f, 0.014f,
                        hw1 + r1 + 0.60f, hw1 + r1 + 3.60f, 0.024f, 0.014f,
                        grassCol, -0.75f);
                emitCircuitRibbon(b, side,
                        x0, y0, z0, nx0, nz0, hw0, sb0,
                        x1, y1, z1, nx1, nz1, hw1, sb1,
                        hw0 + r0 + 3.55f, hw0 + r0 + 7.60f, 0.014f, -0.62f,
                        hw1 + r1 + 3.55f, hw1 + r1 + 7.60f, 0.014f, -0.62f,
                        grassCol, -0.75f);

                // Triple-beam Armco guardrail at barrier edge
                float bOff0 = side * (hw0 + r0);
                float bOff1 = side * (hw1 + r1);
                float bx0 = x0 + nx0 * bOff0, bz0 = z0 + nz0 * bOff0;
                float bx1 = x1 + nx1 * bOff1, bz1 = z1 + nz1 * bOff1;
                float by0 = y0 - clamp(bOff0, -(hw0 + 3.5f), hw0 + 3.5f) * sb0;
                float by1 = y1 - clamp(bOff1, -(hw1 + 3.5f), hw1 + 3.5f) * sb1;

                // Lower rail + dark center shadow band + upper rail (double-sided)
                b.quad(p(bx0, by0 + 0.24f, bz0), p(bx1, by1 + 0.24f, bz1),
                        p(bx1, by1 + 0.54f, bz1), p(bx0, by0 + 0.54f, bz0), ARMCO_RAIL, 1f, 0.58f);
                b.quad(p(bx1, by1 + 0.24f, bz1), p(bx0, by0 + 0.24f, bz0),
                        p(bx0, by0 + 0.54f, bz0), p(bx1, by1 + 0.54f, bz1), ARMCO_RAIL, 1f, 0.58f);
                b.quad(p(bx0, by0 + 0.54f, bz0), p(bx1, by1 + 0.54f, bz1),
                        p(bx1, by1 + 0.68f, bz1), p(bx0, by0 + 0.68f, bz0), ARMCO_GROOVE, 1f, 0.35f);
                b.quad(p(bx0, by0 + 0.68f, bz0), p(bx1, by1 + 0.68f, bz1),
                        p(bx1, by1 + 1.02f, bz1), p(bx0, by0 + 1.02f, bz0), ARMCO_RAIL, 1f, 0.60f);
                b.quad(p(bx1, by1 + 0.68f, bz1), p(bx0, by0 + 0.68f, bz0),
                        p(bx0, by0 + 1.02f, bz0), p(bx1, by1 + 1.02f, bz1), ARMCO_RAIL, 1f, 0.60f);

                // Guardrail I-beam post
                b.box(bx0, by0 + 0.54f, bz0, 0.18f, 1.08f, 0.18f, ARMCO_POST, 0.38f);

                // Tall FIA catch fencing behind barriers (every 2 segments for clean density)
                float fOff0 = side * (hw0 + r0 + 0.42f);
                float fOff1 = side * (hw1 + r1 + 0.42f);
                float fx0 = x0 + nx0 * fOff0, fz0 = z0 + nz0 * fOff0;
                float fx1 = x1 + nx1 * fOff1, fz1 = z1 + nz1 * fOff1;
                if ((i % 2) == 0) {
                    b.box(fx0, by0 + 1.85f, fz0, 0.10f, 3.7f, 0.10f, FENCE_POST, 0.42f);
                }
                // Horizontal catch-fence tension cables (top + mid rails)
                b.quad(p(fx0, by0 + 3.55f, fz0), p(fx1, by1 + 3.55f, fz1),
                        p(fx1, by1 + 3.66f, fz1), p(fx0, by0 + 3.66f, fz0), FENCE_WIRE, 1f, 0.45f);
                b.quad(p(fx0, by0 + 2.35f, fz0), p(fx1, by1 + 2.35f, fz1),
                        p(fx1, by1 + 2.43f, fz1), p(fx0, by0 + 2.43f, fz0), FENCE_WIRE, 1f, 0.45f);

                // Multi-tier Tire Walls + Tecpro blocks in front of gravel-trap walls
                if (gravel && (i % 2 == 0)) {
                    float tOff = side * (hw0 + r0 - 0.92f);
                    float tx = x0 + nx0 * tOff, tz = z0 + nz0 * tOff;
                    float segYaw = NurburgringGpTrack.yawFromTangent(
                            NurburgringGpTrack.segmentTangentX(i), NurburgringGpTrack.segmentTangentZ(i));
                    int tecproCol = ((i / 2) & 1) == 0 ? 0xFFC5322C : 0xFFEAECE7;
                    // Dark rubber tire base + bright red/white Tecpro upper barrier
                    b.orientedBox(tx, by0 + 0.30f, tz, segYaw, 1.05f, 0.60f, 4.1f, 0xFF212529, 0.08f);
                    b.orientedBox(tx, by0 + 0.78f, tz, segYaw, 0.92f, 0.46f, 3.9f, tecproCol, 0.12f);
                } else if (!gravel && (i % 9 == 0)) {
                    // Trackside motorsport color-blocked sponsor boards along barriers
                    int spIdx = (i / 9 + sideIdx) % SPONSOR_A.length;
                    float sbOff = side * (hw0 + r0 + 0.18f);
                    float segYaw = NurburgringGpTrack.yawFromTangent(
                            NurburgringGpTrack.segmentTangentX(i), NurburgringGpTrack.segmentTangentZ(i));
                    b.orientedBox(x0 + nx0 * sbOff, by0 + 1.48f, z0 + nz0 * sbOff,
                            segYaw, 0.14f, 0.95f, 8.4f, SPONSOR_A[spIdx], 0.16f);
                    b.orientedBox(x0 + nx0 * sbOff, by0 + 1.48f, z0 + nz0 * sbOff,
                            segYaw, 0.18f, 0.32f, 6.2f, SPONSOR_B[spIdx], 0.14f);
                }
            }
        }

        // 5. Start/Finish Checkered Line & 10 Staggered FIA Starting Grid Boxes
        float sfY = NurburgringGpTrack.segmentY(NurburgringGpTrack.START_FINISH_SEG) + 0.078f;
        for (int col = 0; col < 10; col++) {
            for (int row = 0; row < 2; row++) {
                float cx = -7.0f + col * 1.4f + 0.7f;
                float cz = -0.8f + row * 1.4f;
                int sqCol = ((col + row) & 1) == 0 ? WHITE_LINE : 0xFF1A1E22;
                b.box(cx, sfY, cz, 1.38f, 0.02f, 1.38f, sqCol, 0.04f);
            }
        }
        float[] gridPose = new float[3];
        for (int slot = 0; slot < 10; slot++) {
            NurburgringGpTrack.gridSlotPose(slot, gridPose);
            float gx = gridPose[0], gz = gridPose[1];
            float gy = NurburgringGpTrack.terrainHeight(gx, gz) + 0.072f;
            b.box(gx, gy, gz - 2.6f, 2.4f, 0.02f, 0.20f, WHITE_LINE, 0.03f);
            b.box(gx - 1.15f, gy, gz - 1.55f, 0.16f, 0.02f, 2.1f, WHITE_LINE, 0.03f);
            b.box(gx + 1.15f, gy, gz - 1.55f, 0.16f, 0.02f, 2.1f, WHITE_LINE, 0.03f);
        }

        // 6. Pit Lane Asphalt Ribbon, Concrete Pit Wall + Debris Fence & Pit Boxes
        int pitCount = NurburgringGpTrack.pitPointCount();
        float pitHw = NurburgringGpTrack.PIT_HALF_WIDTH;
        for (int i = 0; i < pitCount - 1; i++) {
            float x0 = NurburgringGpTrack.pitPointX(i), y0 = NurburgringGpTrack.pitPointY(i), z0 = NurburgringGpTrack.pitPointZ(i);
            float x1 = NurburgringGpTrack.pitPointX(i + 1), y1 = NurburgringGpTrack.pitPointY(i + 1), z1 = NurburgringGpTrack.pitPointZ(i + 1);
            float nx0 = -NurburgringGpTrack.pitTangentZ(i), nz0 = NurburgringGpTrack.pitTangentX(i);
            float nx1 = -NurburgringGpTrack.pitTangentZ(i + 1), nz1 = NurburgringGpTrack.pitTangentX(i + 1);
            b.quad(
                    p(x0 - nx0 * pitHw, y0 + 0.044f, z0 - nz0 * pitHw),
                    p(x1 - nx1 * pitHw, y1 + 0.044f, z1 - nz1 * pitHw),
                    p(x1 + nx1 * pitHw, y1 + 0.044f, z1 + nz1 * pitHw),
                    p(x0 + nx0 * pitHw, y0 + 0.044f, z0 + nz0 * pitHw),
                    0xFF394149, 1f, -0.045f);
        }
        float pitWallX = NurburgringGpTrack.PIT_WALL_X;
        int pitMinZ = Math.round(-250f * NurburgringGpTrack.SCALE_XZ);
        int pitMaxZ = Math.round(235f * NurburgringGpTrack.SCALE_XZ);
        for (int z = pitMinZ; z <= pitMaxZ; z += 14) {
            float wy = NurburgringGpTrack.terrainHeight(pitWallX, z);
            b.box(pitWallX, wy + 0.62f, z, 0.78f, 1.24f, 13.9f, 0xFFCCD2D6, 0.09f);
            b.box(pitWallX - 0.41f, wy + 0.88f, z, 0.06f, 0.26f, 13.9f, KERB_RED, 0.14f);
            b.box(pitWallX - 0.41f, wy + 0.56f, z, 0.06f, 0.16f, 13.9f, WHITE_LINE, 0.12f);
            // Tall FIA pit-wall debris catch fence posts & cables
            b.box(pitWallX, wy + 2.35f, z, 0.12f, 2.5f, 0.12f, FENCE_POST, 0.42f);
            b.box(pitWallX, wy + 3.55f, z, 0.08f, 0.09f, 14.0f, FENCE_WIRE, 0.45f);
            b.box(pitWallX, wy + 2.40f, z, 0.06f, 0.07f, 14.0f, FENCE_WIRE, 0.45f);
        }
        // Pit box markings + speed limit line
        float pitBoxX = 21f * NurburgringGpTrack.SCALE_XZ + 2.5f;
        for (int z = -170; z <= 170; z += 22) {
            float py = NurburgringGpTrack.terrainHeight(pitBoxX, z) + 0.065f;
            b.box(pitBoxX, py, z, 3.8f, 0.02f, 0.22f, WHITE_LINE, 0.03f);
            b.box(pitBoxX, py, z + 10f, 3.8f, 0.02f, 0.22f, WHITE_LINE, 0.03f);
            b.box(pitBoxX - 1.9f, py, z + 5f, 0.18f, 0.02f, 10f, 0xFFE6B64A, 0.04f);
        }

        // 7. Braking Distance Boards (150m / 100m / 50m) on twin frames
        for (NurburgringGpTrack.BrakeBoard board : NurburgringGpTrack.BRAKE_BOARDS) {
            float by = board.y;
            float c = (float) Math.cos(board.yaw), s = (float) Math.sin(board.yaw);
            b.orientedBox(board.x, by + 1.05f, board.z, board.yaw, 1.80f, 1.02f, 0.14f, 0xFFF4F6F2, 0.10f);
            b.orientedBox(board.x - c * 0.65f, by + 0.50f, board.z - s * 0.65f, board.yaw, 0.10f, 1.0f, 0.10f, 0xFF4C555C, 0.35f);
            b.orientedBox(board.x + c * 0.65f, by + 0.50f, board.z + s * 0.65f, board.yaw, 0.10f, 1.0f, 0.10f, 0xFF4C555C, 0.35f);
            int stripes = board.meters >= 150 ? 3 : (board.meters >= 100 ? 2 : 1);
            int stripeCol = board.meters == 50 ? KERB_RED : 0xFF1A2026;
            for (int st = 0; st < stripes; st++) {
                float off = (st - (stripes - 1) * 0.5f) * 0.44f;
                b.orientedBox(board.x + c * off, by + 1.05f, board.z + s * off,
                        board.yaw, 0.22f, 0.76f, 0.18f, stripeCol, 0.06f);
            }
        }

        // 8. Iconic GP Landmarks (FIA Gantry, Dunlop Arch, Bilstein Bridge, Pit Complex, Grandstands, Marshal Posts)
        for (NurburgringGpTrack.Landmark lm : NurburgringGpTrack.LANDMARKS) {
            if (lm.kind == NurburgringGpTrack.Landmark.GANTRY) {
                float span = lm.length * 0.5f;
                b.orientedBox(lm.x - span, lm.y + lm.height * 0.5f, lm.z, lm.yaw, 0.95f, lm.height, 1.3f, 0xFF4E5860, 0.48f);
                b.orientedBox(lm.x + span, lm.y + lm.height * 0.5f, lm.z, lm.yaw, 0.95f, lm.height, 1.3f, 0xFF4E5860, 0.48f);
                b.orientedBox(lm.x, lm.y + lm.height, lm.z, lm.yaw, lm.length + 1.8f, 2.0f, lm.width, 0xFF1E262E, 0.28f);
                b.orientedBox(lm.x, lm.y + lm.height + 1.08f, lm.z, lm.yaw, lm.length + 2.0f, 0.36f, lm.width + 0.18f, KERB_RED, 0.22f);
                b.orientedBox(lm.x, lm.y + lm.height, lm.z + lm.width * 0.5f + 0.08f, lm.yaw, lm.length * 0.72f, 0.65f, 0.08f, WHITE_LINE, 0.15f);
                // Five F1/GT starting light pods across the bridge + overhead track floodlights
                for (int pod = -2; pod <= 2; pod++) {
                    b.orientedBox(lm.x + pod * 2.3f, lm.y + lm.height - 1.25f, lm.z + 1.65f,
                            lm.yaw, 0.88f, 0.70f, 0.36f, 0xFF12161A, 0.22f);
                    b.orientedBox(lm.x + pod * 2.3f, lm.y + lm.height - 1.25f, lm.z + 1.85f,
                            lm.yaw, 0.58f, 0.30f, 0.06f, 0xFFFF3A30, 1.9f);
                }
                b.orientedBox(lm.x, lm.y + lm.height - 1.04f, lm.z, lm.yaw, lm.length * 0.82f, 0.12f, 0.45f, 0xFFF2F7FF, 2.0f);
            } else if (lm.kind == NurburgringGpTrack.Landmark.DUNLOP_ARCH) {
                float c = (float) Math.cos(lm.yaw), s = (float) Math.sin(lm.yaw);
                float span = lm.length * 0.5f;
                b.orientedBox(lm.x - c * span, lm.y + lm.height * 0.5f, lm.z - s * span, lm.yaw, 1.6f, lm.height, lm.width, 0xFF232A30, 0.32f);
                b.orientedBox(lm.x + c * span, lm.y + lm.height * 0.5f, lm.z + s * span, lm.yaw, 1.6f, lm.height, lm.width, 0xFF232A30, 0.32f);
                b.orientedBox(lm.x, lm.y + lm.height + 0.9f, lm.z, lm.yaw, lm.length + 2.6f, 2.8f, lm.width, 0xFFE8BE2A, 0.24f);
                b.orientedBox(lm.x, lm.y + lm.height + 0.9f, lm.z, lm.yaw, lm.length * 0.68f, 1.25f, lm.width + 0.14f, 0xFF1A2026, 0.18f);
                b.orientedBox(lm.x, lm.y + lm.height + 2.45f, lm.z, lm.yaw, lm.length + 2.8f, 0.30f, lm.width + 0.2f, 0xFF1A2026, 0.25f);
                b.orientedBox(lm.x, lm.y + lm.height - 0.52f, lm.z, lm.yaw, lm.length * 0.72f, 0.12f, 0.50f, 0xFFFFF0C8, 2.0f);
            } else if (lm.kind == NurburgringGpTrack.Landmark.BILSTEIN_BRIDGE) {
                float c = (float) Math.cos(lm.yaw), s = (float) Math.sin(lm.yaw);
                float span = lm.length * 0.5f;
                b.orientedBox(lm.x - c * span, lm.y + lm.height * 0.5f, lm.z - s * span, lm.yaw, 1.4f, lm.height, lm.width, 0xFF3A444D, 0.38f);
                b.orientedBox(lm.x + c * span, lm.y + lm.height * 0.5f, lm.z + s * span, lm.yaw, 1.4f, lm.height, lm.width, 0xFF3A444D, 0.38f);
                b.orientedBox(lm.x, lm.y + lm.height + 0.8f, lm.z, lm.yaw, lm.length + 2.4f, 2.5f, lm.width, 0xFF1856A0, 0.24f);
                b.orientedBox(lm.x, lm.y + lm.height + 0.8f, lm.z, lm.yaw, lm.length * 0.76f, 0.85f, lm.width + 0.14f, 0xFFEAC226, 0.20f);
                b.orientedBox(lm.x, lm.y + lm.height - 0.48f, lm.z, lm.yaw, lm.length * 0.72f, 0.12f, 0.50f, 0xFFF2F7FF, 2.0f);
            } else if (lm.kind == NurburgringGpTrack.Landmark.MARSHAL_POST) {
                float c = (float) Math.cos(lm.yaw), s = (float) Math.sin(lm.yaw);
                b.orientedBox(lm.x, lm.y + lm.height * 0.5f, lm.z, lm.yaw, lm.length, lm.height, lm.width, 0xFFEAECE8, 0.14f);
                b.orientedBox(lm.x, lm.y + lm.height * 0.72f, lm.z, lm.yaw, lm.length + 0.14f, 0.55f, lm.width + 0.14f, 0xFFE86F24, 0.18f);
                b.orientedBox(lm.x, lm.y + lm.height + 0.14f, lm.z, lm.yaw, lm.length + 0.45f, 0.24f, lm.width + 0.45f, 0xFF38424A, 0.30f);
                // Glowing FIA LED flag panel on pole beside marshal post
                float px = lm.x - c * 1.9f, pz = lm.z - s * 1.9f;
                b.box(px, lm.y + 1.5f, pz, 0.14f, 3.0f, 0.14f, 0xFF283038, 0.4f);
                b.orientedBox(px, lm.y + 2.85f, pz, lm.yaw, 0.95f, 0.72f, 0.16f, 0xFF181E24, 0.25f);
                b.orientedBox(px, lm.y + 2.85f, pz, lm.yaw, 0.72f, 0.48f, 0.20f, 0xFF3BF07C, 1.9f);
            } else if (lm.kind == NurburgringGpTrack.Landmark.PIT_BUILDING) {
                b.box(lm.x, lm.y + lm.height * 0.5f, lm.z, lm.length, lm.height, lm.width, 0xFFD4D9DC, 0.16f);
                b.box(lm.x, lm.y + lm.height + 0.45f, lm.z, lm.length + 2.6f, 0.9f, lm.width + 2.4f, 0xFF374149, 0.38f);
                // Pit-lane overhang canopy above garages + glowing underside LED pit floodlights
                b.box(lm.x - lm.length * 0.5f - 2.2f, lm.y + 4.7f, lm.z, 4.6f, 0.42f, lm.width - 2f, 0xFF47525B, 0.35f);
                b.box(lm.x - lm.length * 0.5f - 2.4f, lm.y + 4.46f, lm.z, 0.65f, 0.08f, lm.width - 6f, 0xFFF4F8FF, 2.0f);
                // VIP Paddock glass suites on second story (warm night-lit windows)
                b.box(lm.x - lm.length * 0.5f - 0.12f, lm.y + 7.4f, lm.z, 0.26f, 2.8f, lm.width - 4f, 0xFF23475A, 0.65f);
                b.box(lm.x - lm.length * 0.5f - 0.20f, lm.y + 7.4f, lm.z, 0.12f, 2.15f, lm.width - 6f, 0xFFFFE5AD, 2.0f);
                b.box(lm.x - lm.length * 0.5f - 0.18f, lm.y + 10.6f, lm.z, 0.24f, 0.95f, lm.width - 2f, KERB_RED, 0.20f);
                for (float gz = -lm.width * 0.45f; gz <= lm.width * 0.45f; gz += 12.5f) {
                    b.box(lm.x - lm.length * 0.5f - 0.08f, lm.y + 2.1f, lm.z + gz, 0.18f, 4.1f, 8.6f, 0xFF1C2329, 0.22f);
                    // Warm lit pit garage interior strip + bright overhead bay lamp
                    b.box(lm.x - lm.length * 0.5f - 0.15f, lm.y + 2.25f, lm.z + gz, 0.08f, 3.1f, 6.8f, 0xFFFFE6B8, 2.0f);
                    b.box(lm.x - lm.length * 0.5f - 0.16f, lm.y + 4.25f, lm.z + gz, 0.16f, 0.30f, 8.6f, 0xFFF4F8FF, 2.0f);
                }
            } else if (lm.kind == NurburgringGpTrack.Landmark.RACE_CONTROL) {
                b.box(lm.x, lm.y + lm.height * 0.5f, lm.z, lm.length, lm.height, lm.width, 0xFFC5CCD0, 0.18f);
                b.box(lm.x, lm.y + lm.height * 0.78f, lm.z, lm.length + 0.8f, 4.6f, lm.width + 0.8f, 0xFF1E394B, 0.70f);
                b.box(lm.x, lm.y + lm.height * 0.78f, lm.z, lm.length + 0.94f, 3.3f, lm.width + 0.94f, 0xFFFFE8B8, 2.0f);
                b.box(lm.x, lm.y + lm.height * 0.42f, lm.z, lm.length + 0.4f, 2.4f, lm.width + 0.4f, 0xFF264456, 0.62f);
                b.box(lm.x, lm.y + lm.height * 0.42f, lm.z, lm.length + 0.54f, 1.55f, lm.width + 0.54f, 0xFFFFE2A8, 2.0f);
                b.box(lm.x, lm.y + lm.height + 0.5f, lm.z, lm.length + 1.8f, 1.0f, lm.width + 1.8f, 0xFF2B343B, 0.38f);
                b.box(lm.x, lm.y + lm.height + 1.45f, lm.z, 0.45f, 0.45f, 0.45f, 0xFFFF3A30, 2.0f);
            } else if (lm.kind == NurburgringGpTrack.Landmark.GRANDSTAND) {
                float c = (float) Math.cos(lm.yaw), s = (float) Math.sin(lm.yaw);
                // Concrete base concourse + 6 stepped tiers + spectator color blocks + roof columns + canopy
                b.orientedBox(lm.x, lm.y + 1.1f, lm.z, lm.yaw, lm.length + 1.2f, 2.2f, lm.width + 1.0f, 0xFF6E767C, 0.12f);
                int tiers = 6;
                for (int t = 0; t < tiers; t++) {
                    float stepOff = (t - tiers * 0.5f) * (lm.length / tiers);
                    float tierH = 2.2f + t * 1.85f;
                    int seatCol = (t % 3 == 0) ? 0xFFC8342E : ((t % 3 == 1) ? 0xFF2B5B7E : 0xFFE2B438);
                    b.orientedBox(lm.x - c * stepOff, lm.y + tierH * 0.5f, lm.z - s * stepOff,
                            lm.yaw, lm.length / tiers + 0.4f, tierH, lm.width, 0xFF8B939A, 0.12f);
                    b.orientedBox(lm.x - c * stepOff, lm.y + tierH + 0.24f, lm.z - s * stepOff,
                            lm.yaw, lm.length / tiers * 0.78f, 0.48f, lm.width - 2.4f, seatCol, 0.10f);
                }
                // Rear steel roof support columns
                float backOff = (tiers * 0.5f - 0.3f) * (lm.length / tiers);
                for (float wz = -lm.width * 0.44f; wz <= lm.width * 0.44f; wz += 24f) {
                    b.orientedBox(lm.x - c * backOff - s * wz, lm.y + lm.height * 0.5f, lm.z - s * backOff + c * wz,
                            lm.yaw, 0.55f, lm.height, 0.55f, 0xFF424B53, 0.42f);
                }
                // Cantilevered steel roof canopy + red motorsport fascia + underside stadium LED floodlight strip
                b.orientedBox(lm.x, lm.y + lm.height, lm.z, lm.yaw, lm.length + 3.2f, 0.62f, lm.width + 2.4f, 0xFFDEE4E8, 0.36f);
                b.orientedBox(lm.x + c * (lm.length * 0.5f + 1.5f), lm.y + lm.height - 0.2f,
                        lm.z + s * (lm.length * 0.5f + 1.5f), lm.yaw, 0.28f, 0.85f, lm.width + 2.4f, KERB_RED, 0.22f);
                b.orientedBox(lm.x + c * (lm.length * 0.44f), lm.y + lm.height - 0.38f,
                        lm.z + s * (lm.length * 0.44f), lm.yaw, 0.55f, 0.14f, lm.width - 2.0f, 0xFFF4F8FF, 2.0f);
            }
        }

        // 9. Surrounding Eifel Mountain Pine Forest
        for (int i = 0; i < NurburgringGpTrack.TREE_X.length; i++) {
            float x = NurburgringGpTrack.TREE_X[i];
            float y = NurburgringGpTrack.TREE_Y[i];
            float z = NurburgringGpTrack.TREE_Z[i];
            float h = NurburgringGpTrack.TREE_H[i];
            b.cylinder(x, y + h * 0.16f, z, 0.22f, h * 0.34f, 5, 0xFF56422F, false, 0.05f);
            cone(b, x, y + h * 0.36f, z, h * 0.28f, h * 0.42f, 0xFF284B36, 6);
            cone(b, x, y + h * 0.58f, z, h * 0.22f, h * 0.40f, 0xFF325B40, 6);
            cone(b, x, y + h * 0.78f, z, h * 0.15f, h * 0.34f, 0xFF3F6C4A, 6);
        }

        return b;
    }

    /** Additive nighttime stadium floodlight halos & warm ground light pools around GP circuit buildings. */
    private Builder buildNurburgringGpNightGlow() {
        Builder b = new Builder();
        for (NurburgringGpTrack.Landmark lm : NurburgringGpTrack.LANDMARKS) {
            if (lm.kind == NurburgringGpTrack.Landmark.PIT_BUILDING) {
                float apronX = lm.x - lm.length * 0.5f - 5.5f;
                for (float gz = -lm.width * 0.42f; gz <= lm.width * 0.42f; gz += 25f) {
                    float py = NurburgringGpTrack.terrainHeight(apronX, lm.z + gz) + 0.08f;
                    // Soft warm light pool on pit lane apron
                    b.glowDisc(apronX, py, lm.z + gz, 1f, 0f, 0f, 0f, 0f, 1f,
                            11.5f, 13.5f, 0xFFFFEBC4, 0.22f, 0xFFFFD898, 0.09f, 12, 3.0f);
                    // Overhead pit canopy floodlight halo
                    b.glowDisc(lm.x - lm.length * 0.5f - 2.6f, lm.y + 4.42f, lm.z + gz,
                            0f, 0f, 1f, 0f, 1f, 0f,
                            5.2f, 2.6f, 0xFFF2F8FF, 0.28f, 0xFFBFD8FF, 0.10f, 10, 3.0f);
                }
            } else if (lm.kind == NurburgringGpTrack.Landmark.GANTRY) {
                float gy = NurburgringGpTrack.terrainHeight(lm.x, lm.z) + 0.09f;
                b.glowDisc(lm.x, gy, lm.z, 1f, 0f, 0f, 0f, 0f, 1f,
                        13.0f, 11.0f, 0xFFF2F7FF, 0.20f, 0xFFC8DEFF, 0.08f, 12, 3.0f);
                b.glowDisc(lm.x, lm.y + lm.height - 1.15f, lm.z,
                        1f, 0f, 0f, 0f, 1f, 0f,
                        7.5f, 2.8f, 0xFFF4F8FF, 0.26f, 0xFFBCD8FF, 0.09f, 10, 3.0f);
            } else if (lm.kind == NurburgringGpTrack.Landmark.GRANDSTAND) {
                float c = (float) Math.cos(lm.yaw), s = (float) Math.sin(lm.yaw);
                for (float wz = -lm.width * 0.36f; wz <= lm.width * 0.36f; wz += 28f) {
                    float lx = lm.x + c * (lm.length * 0.44f) - s * wz;
                    float lz = lm.z + s * (lm.length * 0.44f) + c * wz;
                    b.glowDisc(lx, lm.y + lm.height - 0.55f, lz,
                            -s, 0f, c, 0f, 1f, 0f,
                            6.5f, 3.2f, 0xFFF2F7FF, 0.26f, 0xFFB8D4FF, 0.09f, 10, 3.0f);
                }
            } else if (lm.kind == NurburgringGpTrack.Landmark.RACE_CONTROL) {
                b.glowDisc(lm.x - lm.length * 0.5f - 0.6f, lm.y + lm.height * 0.78f, lm.z,
                        0f, 0f, 1f, 0f, 1f, 0f,
                        6.5f, 4.2f, 0xFFFFE8B8, 0.26f, 0xFFFFCA78, 0.09f, 10, 3.0f);
            }
        }
        return b;
    }

    private Builder buildCrate() {
        Builder b = new Builder();
        b.box(0,.425f,0,1.1f,.85f,1.1f,0xFF9E7650,.1f);
        for (float s : new float[]{-1f,1f}) {
            b.box(s*.43f,.425f,-.56f,.09f,.82f,.025f,0xFF69482F,.05f);
            b.box(s*.43f,.425f,.56f,.09f,.82f,.025f,0xFF69482F,.05f);
        }
        return b;
    }

    private Builder buildBarrel() {
        Builder b = new Builder();
        b.cylinder(0,.475f,0,.35f,.95f,12,0xFFD47C38,false,.35f);
        b.cylinder(0,.26f,0,.36f,.06f,12,0xFFCDD1CB,false,.55f);
        b.cylinder(0,.72f,0,.36f,.06f,12,0xFFCDD1CB,false,.55f);
        return b;
    }

    /** An eight-sided, tapered cone with two reflective bands and a rubber foot. */
    private static Builder buildTrafficCone() {
        Builder b = new Builder();
        b.box(0f, .04f, 0f, .42f, .08f, .42f, 0xFF292D2D, .06f);
        taperedConeBand(b, .08f, .165f, .24f, .133f, 0xFFE26B31);
        taperedConeBand(b, .24f, .133f, .32f, .116f, 0xFFE9EDE5);
        taperedConeBand(b, .32f, .116f, .42f, .094f, 0xFFE26B31);
        taperedConeBand(b, .42f, .094f, .50f, .076f, 0xFFE9EDE5);
        taperedConeBand(b, .50f, .076f, .74f, .024f, 0xFFE26B31);
        b.cylinder(0f, .745f, 0f, .024f, .03f, 8,
                0xFFD9622C, false, .16f);
        return b;
    }

    private static void taperedConeBand(Builder b, float lowerY, float lowerRadius,
                                        float upperY, float upperRadius, int color) {
        for (int segment = 0; segment < 8; segment++) {
            float a = (float) (segment * Math.PI / 4);
            float next = (float) ((segment + 1) * Math.PI / 4);
            float ax = (float) Math.cos(a), az = (float) Math.sin(a);
            float bx = (float) Math.cos(next), bz = (float) Math.sin(next);
            b.quad(p(ax * lowerRadius, lowerY, az * lowerRadius),
                    p(ax * upperRadius, upperY, az * upperRadius),
                    p(bx * upperRadius, upperY, bz * upperRadius),
                    p(bx * lowerRadius, lowerY, bz * lowerRadius),
                    color, 1f, .14f);
        }
    }

    /** A short modular impact rail with visible end joints and hazard stripes. */
    private static Builder buildBreakableBarrier() {
        Builder b = new Builder();
        b.box(0f, .10f, 0f, 2.35f, .20f, .45f, 0xFF737C7A, .09f);
        b.box(0f, .55f, 0f, 2.35f, .28f, .26f, 0xFF34464D, .31f);
        for (float side : new float[] {-1f, 1f}) {
            b.box(side * 1.04f, .44f, 0f, .18f, .76f, .23f,
                    0xFF9CA9A8, .27f);
            b.box(side * 1.04f, .08f, 0f, .36f, .16f, .55f,
                    0xFF424C4D, .08f);
            b.box(side * 1.18f, .55f, 0f, .065f, .33f, .29f,
                    0xFFBAC3BD, .36f);
        }
        for (float face : new float[] {-1f, 1f}) {
            float z = face * .146f;
            for (int stripe = 0; stripe < 6; stripe++) {
                float x = -1.10f + stripe * .37f;
                b.quad(p(x, .425f, z), p(x + .14f, .425f, z),
                        p(x + .23f, .685f, z), p(x + .09f, .685f, z),
                        0xFFF0B94D, 1f, .13f);
            }
        }
        return b;
    }

    private static Builder buildRoadSign() {
        Builder b=new Builder();
        b.box(0f,1.13f,0f,.12f,2.26f,.12f,0xFF8D9EA0,.34f);
        b.box(0f,.09f,0f,.35f,.18f,.30f,0xFF6B7778,.22f);
        b.box(0f,2.30f,0f,1.72f,.75f,.10f,0xFF234D65,.24f);
        b.box(0f,2.30f,-.058f,1.57f,.60f,.008f,0xFF32627A,.28f);
        for(float x:new float[]{-.53f,.53f})
            b.box(x,2.41f,-.067f,.12f,.18f,.009f,
                    0xFFE7ECDD,.10f);
        b.box(0f,2.16f,-.067f,1.17f,.075f,.009f,0xFFE7ECDD,.10f);
        b.box(0f,2.59f,-.067f,.57f,.045f,.009f,0xFFD4E1D9,.10f);
        return b;
    }

    private static Builder buildWoodFence() {
        Builder b=new Builder();
        for(float z:new float[]{-4.5f,-2.25f,0f,2.25f,4.5f}) {
            b.box(0f,.67f,z,.18f,1.34f,.20f,0xFF846C4D,.08f);
            b.box(0f,1.39f,z,.22f,.12f,.24f,0xFF9D8059,.11f);
        }
        for(float y:new float[]{.48f,1.04f}) {
            b.box(-.09f,y,0f,.065f,.13f,9.4f,0xFF9C805E,.10f);
            b.box(.09f,y,0f,.065f,.13f,9.4f,0xFF71593F,.08f);
        }
        return b;
    }

    private static Builder buildLightPole() {
        Builder b=new Builder();
        b.box(0f,.24f,0f,.39f,.48f,.39f,0xFF646F72,.22f);
        b.cylinder(0f,2.70f,0f,.105f,4.85f,10,0xFF87979B,false,.46f);
        b.cylinder(0f,4.98f,0f,.13f,.25f,10,0xFF65767B,false,.36f);
        b.box(-.59f,5.10f,0f,1.22f,.12f,.12f,0xFF72868A,.37f);
        b.box(-1.11f,5.04f,0f,.55f,.16f,.37f,0xFF53646A,.44f);
        b.box(-1.11f,4.945f,0f,.47f,.032f,.32f,0xFFFFF0C8,2.0f);
        return b;
    }

    private static Builder buildGuardrail() {
        Builder b=new Builder();
        for(float z:new float[]{-4.2f,-2.1f,0f,2.1f,4.2f}) {
            b.box(.05f,.41f,z,.13f,.82f,.14f,0xFF657276,.36f);
            b.box(.05f,.08f,z,.28f,.16f,.29f,0xFF737C7C,.15f);
        }
        b.box(-.09f,.65f,0f,.12f,.28f,8.74f,0xFFA3AEAC,.58f);
        b.box(-.155f,.78f,0f,.025f,.043f,8.74f,0xFFD2D9D4,.65f);
        b.box(-.155f,.54f,0f,.026f,.037f,8.74f,0xFF536369,.47f);
        for(float z:new float[]{-2.1f,0f,2.1f})
            b.box(-.165f,.65f,z,.030f,.28f,.055f,0xFF77878A,.22f);
        return b;
    }

    private static void cone(Builder b,float x,float y,float z,float radius,float height,int color,int sectors) {
        for(int i=0;i<sectors;i++) {
            float a=(float)(2*Math.PI*i/sectors), c=(float)(2*Math.PI*(i+1)/sectors);
            b.tri(p(x+radius*(float)Math.cos(a),y,z+radius*(float)Math.sin(a)),
                    p(x+radius*(float)Math.cos(c),y,z+radius*(float)Math.sin(c)),
                    p(x,y+height,z),color,1,.05f);
        }
    }

    private static void rock(Builder b,float x,float y,float z,float w,float h,float d) {
        float[] top=p(x,y+h,z), bottom=p(x,y,z);
        for(int i=0;i<8;i++) {
            float a=(float)(i*Math.PI/4), c=(float)((i+1)*Math.PI/4);
            float[] p1=p(x+w*.48f*(float)Math.cos(a),y+h*.37f,z+d*.5f*(float)Math.sin(a));
            float[] p2=p(x+w*.48f*(float)Math.cos(c),y+h*.37f,z+d*.5f*(float)Math.sin(c));
            b.tri(p1,p2,top,i%2==0?0xFF80877F:0xFF646F68,1,.04f);
            b.tri(bottom,p2,p1,0xFF5D655E,1,.02f);
        }
    }

    private Builder buildBody() {
        Builder b = new Builder();
        // Continuous curved hood, fenders, doors, trunk, and four sculpted wheel arches.
        final float minZ=-2.43f, maxZ=2.42f, step=.075f;
        int slices=(int)Math.ceil((maxZ-minZ)/step);
        float[] cross={-1f,-.94f,-.86f,-.76f,-.64f,-.48f,-.25f,0f,
                .25f,.48f,.64f,.76f,.86f,.94f,1f};
        for(int iz=0;iz<slices;iz++) {
            float za=mix(minZ,maxZ,iz/(float)slices), zb=mix(minZ,maxZ,(iz+1f)/slices);
            for(int ix=0;ix<cross.length-1;ix++) {
                // The glazing covers an actual passenger opening. A solid
                // hood-height sheet here used to bury the cockpit and wheel.
                if (cabTopOpening(za, zb, ix, cross.length, -.96f, 1.06f)) continue;
                float xa=cross[ix], xb=cross[ix+1];
                b.quad(bodyTop(xa,za),bodyTop(xb,za),bodyTop(xb,zb),bodyTop(xa,zb),
                        ix==0||ix==cross.length-2?0xFFB7B7B7:0xFFE7E9E6,1,.82f);
            }
            for(float side:new float[]{-1,1}) {
                float[] bands={0f,.24f,.49f,.76f,1f};
                for(int band=0;band<bands.length-1;band++)
                    b.quad(bodySide(side,za,bands[band]),
                            bodySide(side,zb,bands[band]),
                            bodySide(side,zb,bands[band+1]),
                            bodySide(side,za,bands[band+1]),
                            band<2?0xFFBAC3C0:band==2?0xFFD1DAD7:0xFFE0E8E5,
                            1,band<2?.72f:.84f);
            }
        }
        // Rounded nose and tail, layered bumpers and the painted cabin roof.
        b.quad(p(-.72f,.43f,-2.43f),p(.72f,.43f,-2.43f),p(.74f,.81f,-2.43f),p(-.74f,.81f,-2.43f),0xFFD5DBD8,1,.8f);
        b.quad(p(.74f,.43f,2.42f),p(-.74f,.43f,2.42f),p(-.74f,.81f,2.42f),p(.74f,.81f,2.42f),0xFFC7D0CD,1,.8f);
        for(int i=0;i<9;i++) {
            float za=mix(-.62f,.62f,i/9f), zb=mix(-.62f,.62f,(i+1f)/9f);
            b.quad(p(-.67f,1.64f,za),p(.67f,1.64f,za),p(.67f,1.64f,zb),p(-.67f,1.64f,zb),0xFFDDE2DF,1,.82f);
        }
        // A, B, and C pillars are part of the damageable painted shell.
        for(float side:new float[]{-1,1}) {
            b.quad(p(side*.82f,1.12f,-.98f),p(side*.91f,1.12f,-.98f),p(side*.70f,1.64f,-.62f),p(side*.61f,1.64f,-.62f),0xFFDAE0DD,1,.77f);
            b.quad(p(side*.76f,1.13f,.05f),p(side*.83f,1.13f,.05f),p(side*.71f,1.64f,.08f),p(side*.62f,1.64f,.08f),0xFFD1DAD7,1,.73f);
            b.quad(p(side*.90f,1.10f,1.08f),p(side*.81f,1.10f,1.08f),p(side*.60f,1.64f,.62f),p(side*.69f,1.64f,.62f),0xFFCCD5D1,1,.75f);
            // Lower rocker panel, front bumper wing, and rear bumper wing.
            b.quad(p(side*.90f,.33f,-1.03f),p(side*.90f,.33f,1.02f),p(side*.92f,.44f,1.02f),p(side*.92f,.44f,-1.03f),0xFF9CA8A5,1,.58f);
        }
        appendStampedBodyDetails(b,0);
        return b;
    }

    private Builder buildPickupBody() {
        Builder b = new Builder();
        float[] cross={-1f,-.94f,-.86f,-.76f,-.64f,-.48f,-.25f,0f,
                .25f,.48f,.64f,.76f,.86f,.94f,1f};
        int slices=76;
        for (int iz=0; iz<slices; iz++) {
            float za=mix(-2.48f,2.58f,iz/(float)slices);
            float zb=mix(-2.48f,2.58f,(iz+1f)/slices);
            for (int ix=0; ix<cross.length-1; ix++) {
                if (cabTopOpening(za, zb, ix, cross.length, -1.13f, .67f)) continue;
                float nx0=cross[ix], nx1=cross[ix+1];
                int color=za>.67f && Math.abs((nx0+nx1)*.5f)<.68f
                        ? 0xFF495354 : ix==0 || ix==cross.length-2 ? 0xFFD4DAD8 : 0xFFE7ECE8;
                b.quad(pickupTop(nx0,za),pickupTop(nx1,za),
                        pickupTop(nx1,zb),pickupTop(nx0,zb),color,1,.68f);
            }
            for (float side:new float[]{-1f,1f}) {
                float[] bands={0f,.23f,.48f,.78f,1f};
                for(int band=0;band<bands.length-1;band++)
                    b.quad(pickupSide(side,za,bands[band]),
                            pickupSide(side,zb,bands[band]),
                            pickupSide(side,zb,bands[band+1]),
                            pickupSide(side,za,bands[band+1]),
                            band<2?0xFFB9C6C3:band==2?0xFFD1DAD6:0xFFE4EAE6,
                            1,band<2?.60f:.76f);
            }
        }
        // A real open bed has a depressed corrugated floor, inner sidewalls,
        // a raised front bulkhead, and a full-width tailgate.
        for (int iz=0; iz<26; iz++) {
            float za=mix(.67f,2.56f,iz/26f), zb=mix(.67f,2.56f,(iz+1f)/26f);
            for (float side:new float[]{-1f,1f})
                b.quad(p(side*.72f,.69f,za),p(side*.72f,.69f,zb),
                        p(side*.87f,1.18f,zb),p(side*.87f,1.18f,za),0xFFACB8B3,1,.53f);
        }
        b.quad(p(-.73f,.67f,.67f),p(.73f,.67f,.67f),p(.79f,1.20f,.67f),
                p(-.79f,1.20f,.67f),0xFFB8C3BF,1,.63f);
        b.quad(p(.78f,.69f,2.58f),p(-.78f,.69f,2.58f),p(-.84f,1.16f,2.58f),
                p(.84f,1.16f,2.58f),0xFFCBD5D0,1,.71f);
        // High cab: curved roof strips and wide front/rear pillars are part of
        // the same deformable shell as the hood, doors, and bed.
        float[] roofCross={-1f,-.82f,-.48f,0f,.48f,.82f,1f};
        for (int iz=0;iz<18;iz++) {
            float za=mix(-.58f,.46f,iz/18f), zb=mix(-.58f,.46f,(iz+1f)/18f);
            for (int ix=0;ix<roofCross.length-1;ix++) {
                float xa=roofCross[ix], xb=roofCross[ix+1];
                b.quad(pickupRoof(xa,za),pickupRoof(xb,za),
                        pickupRoof(xb,zb),pickupRoof(xa,zb),0xFFE4E9E5,1,.82f);
            }
        }
        for(float side:new float[]{-1f,1f}) {
            b.quad(p(side*.86f,1.11f,-1.14f),p(side*.97f,1.11f,-1.14f),
                    p(side*.73f,1.73f,-.58f),p(side*.64f,1.73f,-.58f),0xFFDEE5E0,1,.78f);
            b.quad(p(side*.92f,1.14f,-.05f),p(side*.98f,1.14f,-.05f),
                    p(side*.73f,1.73f,-.05f),p(side*.67f,1.73f,-.05f),0xFFD9E2DC,1,.73f);
            b.quad(p(side*.94f,1.14f,.67f),p(side*.82f,1.14f,.67f),
                    p(side*.64f,1.73f,.46f),p(side*.73f,1.73f,.46f),0xFFD5DFD9,1,.76f);
            b.quad(p(side*.98f,.35f,-.88f),p(side*.98f,.35f,.58f),
                    p(side*.99f,.47f,.58f),p(side*.99f,.47f,-.88f),0xFF9AA7A4,1,.42f);
        }
        // Faceted but rounded truck nose and tail, below the separate bumpers.
        b.quad(p(-.73f,.48f,-2.48f),p(.73f,.48f,-2.48f),
                p(.76f,.95f,-2.48f),p(-.76f,.95f,-2.48f),0xFFD4DDD8,1,.64f);
        b.quad(p(.81f,.42f,2.58f),p(-.81f,.42f,2.58f),
                p(-.84f,1.13f,2.58f),p(.84f,1.13f,2.58f),0xFFC8D4CD,1,.63f);
        appendStampedBodyDetails(b,1);
        return b;
    }

    private static float pickupHalf(float z) {
        float end=clamp((2.56f-Math.abs(z))/.39f,0f,1f);
        return mix(.77f,.98f,end);
    }

    private static float pickupHeight(float z) {
        if (z < -1.12f) return mix(.91f,1.14f,clamp((z+2.48f)/1.36f,0f,1f));
        if (z < .67f) return 1.14f;
        return mix(1.19f,1.12f,clamp((z-2.15f)/.43f,0f,1f));
    }

    private static float[] pickupTop(float nx,float z) {
        float x=pickupHalf(z)*nx;
        if (z>.67f) {
            float wall=clamp((Math.abs(nx)-.67f)/.24f,0f,1f);
            wall=wall*wall*(3f-2f*wall);
            float rib=.007f*(float)Math.cos(nx*44f);
            return p(x,.68f+rib+.50f*wall,z);
        }
        float hood=clamp((-z-1.06f)/.45f,0f,1f)
                *clamp((z+2.48f)/.31f,0f,1f);
        float shoulder=clamp(1f-Math.abs(Math.abs(nx)-.72f)/.20f,0f,1f);
        return p(x,pickupHeight(z)+.032f*(1f-nx*nx)
                +hood*(.033f*shoulder-.011f*clamp(1f-Math.abs(nx)/.22f,0f,1f)),z);
    }

    private static float[] pickupSide(float side,float z,float t) {
        float bottom=wheelArchBottom(z,.37f,.52f);
        float y=mix(bottom,pickupHeight(z),t);
        float shoulder=clamp(1f-Math.abs(t-.78f)/.22f,0f,1f);
        float flare=0f;
        for(float wheelZ:new float[]{-1.47f,1.43f})
            flare=Math.max(flare,clamp(1f-Math.abs(z-wheelZ)/.72f,0f,1f));
        float x=side*(pickupHalf(z)*(.96f+.04f*clamp(t/.40f,0f,1f))
                +.026f*shoulder+.035f*flare*clamp(1f-t/.45f,0f,1f));
        return p(x,y,z);
    }

    private static float[] pickupRoof(float nx,float z) {
        float taper=.68f+.055f*(1f-(float)Math.pow(z/.58f,2));
        return p(nx*taper,1.73f+.045f*(1f-nx*nx),z);
    }

    private Builder buildCoupeBody() {
        Builder b=new Builder();
        float[] cross={-1f,-.94f,-.86f,-.76f,-.64f,-.48f,-.25f,0f,
                .25f,.48f,.64f,.76f,.86f,.94f,1f};
        int slices=78;
        for(int iz=0;iz<slices;iz++) {
            float za=mix(-2.46f,2.44f,iz/(float)slices);
            float zb=mix(-2.46f,2.44f,(iz+1f)/slices);
            for(int ix=0;ix<cross.length-1;ix++) {
                if (cabTopOpening(za, zb, ix, cross.length, -.99f, 1.49f)) continue;
                float xa=cross[ix], xb=cross[ix+1];
                b.quad(coupeTop(xa,za),coupeTop(xb,za),coupeTop(xb,zb),coupeTop(xa,zb),
                        ix==0||ix==cross.length-2?0xFFCCD1D2:0xFFE6E8E8,1,.9f);
            }
            for(float side:new float[]{-1f,1f}) {
                float[] bands={0f,.22f,.49f,.78f,1f};
                for(int band=0;band<bands.length-1;band++)
                    b.quad(coupeSide(side,za,bands[band]),
                            coupeSide(side,zb,bands[band]),
                            coupeSide(side,zb,bands[band+1]),
                            coupeSide(side,za,bands[band+1]),
                            band<2?0xFFB7C2C5:band==2?0xFFCCD8DA:0xFFDFE6E7,
                            1,band<2?.77f:.89f);
            }
        }
        // Low, tapered roof with a rear glass sweep. The deck and haunches
        // remain one continuous dense shell around the wheel openings.
        float[] roofCross={-1f,-.8f,-.48f,0f,.48f,.8f,1f};
        for(int iz=0;iz<16;iz++) {
            float za=mix(-.24f,.47f,iz/16f),zb=mix(-.24f,.47f,(iz+1f)/16f);
            for(int ix=0;ix<roofCross.length-1;ix++) {
                float xa=roofCross[ix],xb=roofCross[ix+1];
                b.quad(coupeRoof(xa,za),coupeRoof(xb,za),
                        coupeRoof(xb,zb),coupeRoof(xa,zb),0xFFE3E9E9,1,.92f);
            }
        }
        for(float side:new float[]{-1f,1f}) {
            b.quad(p(side*.79f,1.04f,-1.00f),p(side*.90f,1.04f,-1.00f),
                    p(side*.65f,1.43f,-.24f),p(side*.57f,1.43f,-.24f),0xFFDFE6E7,1,.88f);
            b.quad(p(side*.95f,1.04f,1.50f),p(side*.82f,1.04f,1.50f),
                    p(side*.58f,1.43f,.47f),p(side*.67f,1.43f,.47f),0xFFD5DFE0,1,.85f);
            b.quad(p(side*.90f,.28f,-.94f),p(side*.94f,.28f,1.06f),
                    p(side*.96f,.40f,1.06f),p(side*.92f,.40f,-.94f),0xFF778D94,1,.68f);
        }
        b.quad(p(-.68f,.38f,-2.46f),p(.68f,.38f,-2.46f),
                p(.72f,.74f,-2.46f),p(-.72f,.74f,-2.46f),0xFFD7E0DF,1,.83f);
        b.quad(p(.72f,.36f,2.44f),p(-.72f,.36f,2.44f),
                p(-.75f,.79f,2.44f),p(.75f,.79f,2.44f),0xFFCCD6D6,1,.84f);
        appendStampedBodyDetails(b,2);
        return b;
    }

    /** Leave the inner top strips open between the windshield and rear glass. */
    private static boolean cabTopOpening(float za, float zb, int ix, int crossCount,
                                         float frontZ, float rearZ) {
        float centerZ = (za + zb) * .5f;
        return ix >= 3 && ix < crossCount - 4
                && centerZ > frontZ && centerZ < rearZ;
    }

    private static float coupeHalf(float z) {
        float edge=clamp((2.45f-Math.abs(z))/.57f,0f,1f);
        float rearHaunch=.045f*clamp(1f-Math.abs(z-1.3f)/.75f,0f,1f);
        return mix(.70f,.93f,edge)+rearHaunch;
    }

    private static float coupeHeight(float z) {
        if(z<-.85f) return mix(.74f,1.08f,clamp((z+2.46f)/1.61f,0f,1f));
        if(z<.73f) return 1.07f;
        return mix(1.05f,.78f,clamp((z-.73f)/1.71f,0f,1f));
    }

    private static float[] coupeTop(float nx,float z) {
        float crown=.042f*(1f-nx*nx);
        float haunch=.060f*clamp(1f-Math.abs(z-1.35f)/.8f,0f,1f)*Math.abs(nx);
        float hood=clamp((-z-.99f)/.35f,0f,1f)
                *clamp((z+2.46f)/.28f,0f,1f);
        float powerLine=clamp(1f-Math.abs(Math.abs(nx)-.53f)/.19f,0f,1f);
        float centerChannel=clamp(1f-Math.abs(nx)/.22f,0f,1f);
        return p(nx*coupeHalf(z),coupeHeight(z)+crown+haunch
                +hood*(.027f*powerLine-.012f*centerChannel),z);
    }

    private static float[] coupeSide(float side,float z,float t) {
        float bottom=wheelArchBottom(z,.30f,.55f);
        float haunch=.060f*clamp(1f-Math.abs(z-1.35f)/.8f,0f,1f);
        float y=mix(bottom,coupeHeight(z)+haunch,t);
        float shoulder=clamp(1f-Math.abs(t-.76f)/.24f,0f,1f);
        float rearFlare=clamp(1f-Math.abs(z-1.43f)/.75f,0f,1f);
        float waist=.020f*clamp(1f-Math.abs(t-.49f)/.20f,0f,1f);
        return p(side*(coupeHalf(z)*(.965f+.035f*clamp(t/.44f,0f,1f))
                +.029f*shoulder+.036f*rearFlare*clamp(1f-t/.65f,0f,1f)+waist),y,z);
    }

    private static float[] coupeRoof(float nx,float z) {
        float taper=.62f+.030f*(1f-Math.abs(z-.10f)/.38f);
        return p(nx*taper,1.43f+.028f*(1f-nx*nx),z);
    }

    private static float wheelArchBottom(float z,float baseline,float radius) {
        float arch=0f;
        for(float wheelZ:new float[]{-1.47f,1.43f}) {
            float dz=(z-wheelZ)/.65f;
            if(Math.abs(dz)<1f)
                arch=Math.max(arch,(float)Math.sqrt(1f-dz*dz)*radius);
        }
        return baseline+arch;
    }

    private static float bodyHalf(float z) {
        float edge=clamp((2.44f-Math.abs(z))/.45f,0,1);
        return mix(.74f,.92f,edge);
    }
    private static float bodyHeight(float z) {
        float edge=clamp((2.44f-Math.abs(z))/.68f,0,1);
        float center= z < -1f ? 1.08f : z > 1f ? 1.05f : 1.12f;
        return mix(.79f,center,edge);
    }
    private static float[] bodyTop(float nx,float z) {
        float x=nx*bodyHalf(z);
        float crown=(1f-nx*nx)*.035f;
        float hood=clamp((-z-.96f)/.34f,0f,1f)
                *clamp((z+2.43f)/.30f,0f,1f);
        float deck=clamp((z-1.07f)/.28f,0f,1f)
                *clamp((2.42f-z)/.27f,0f,1f);
        float ridge=clamp(1f-Math.abs(Math.abs(nx)-.65f)/.21f,0f,1f);
        return p(x,bodyHeight(z)+crown+.018f*hood*ridge
                +.012f*deck*ridge,z);
    }
    private static float[] bodySide(float side,float z,float t) {
        float arch=0;
        for(float wz:new float[]{-1.47f,1.43f}) {
            float dz=(z-wz)/.64f;
            if(Math.abs(dz)<1) arch=Math.max(arch,(float)Math.sqrt(1-dz*dz)*.49f);
        }
        float bottom=.34f+arch;
        float y=mix(bottom,bodyHeight(z),t);
        float shoulder=clamp(1f-Math.abs(t-.76f)/.22f,0f,1f);
        float x=side*(bodyHalf(z)*(.94f+.06f*clamp(t/.45f,0f,1f))
                +.021f*shoulder);
        return p(x,y,z);
    }

    /** Stamped hood louvers and shoulder beads share the dentable body VBO. */
    private static void appendStampedBodyDetails(Builder b,int type) {
        for(float side:new float[]{-1f,1f}) {
            if(type==0) {
                for(int segment=0;segment<12;segment++) {
                    float za=mix(-2.17f,-1.08f,segment/12f);
                    float zb=mix(-2.17f,-1.08f,(segment+1f)/12f);
                    float[] a=raisedTop(0,side*.66f,za,.006f);
                    float[] c=raisedTop(0,side*.69f,za,.006f);
                    float[] d=raisedTop(0,side*.69f,zb,.006f);
                    float[] e=raisedTop(0,side*.66f,zb,.006f);
                    b.quad(a,c,d,e,0xFFCAD3CF,1f,.69f);
                }
            } else {
                int louvers=type==1?5:7;
                float front=type==1?-1.93f:-1.94f;
                float spacing=type==1?.095f:.075f;
                float inner=type==1?.36f:.33f;
                float outer=type==1?.57f:.59f;
                for(int i=0;i<louvers;i++) {
                    float z=front+i*spacing;
                    b.quad(raisedTop(type,side*inner,z,.009f),
                            raisedTop(type,side*outer,z,.009f),
                            raisedTop(type,side*outer,z+.020f,.009f),
                            raisedTop(type,side*inner,z+.020f,.009f),
                            0xFF263238,1f,.14f);
                    b.quad(raisedTop(type,side*inner,z+.023f,.010f),
                            raisedTop(type,side*outer,z+.023f,.010f),
                            raisedTop(type,side*outer,z+.030f,.010f),
                            raisedTop(type,side*inner,z+.030f,.010f),
                            0xFF97A6A5,1f,.72f);
                }
            }
            float rear=type==1?.57f:type==2?1.43f:.98f;
            for(float za=-.82f;za<rear;za+=.12f) {
                float zb=Math.min(rear,za+.12f);
                float[] a=bodySideForType(type,side,za,.72f);
                float[] c=bodySideForType(type,side,zb,.72f);
                float[] d=bodySideForType(type,side,zb,.737f);
                float[] e=bodySideForType(type,side,za,.737f);
                for(float[] point:new float[][]{a,c,d,e}) point[0]+=side*.007f;
                b.quad(a,c,d,e,0xFFB9C7C6,1f,.69f);
            }
        }
    }

    private static float[] raisedTop(int type,float normalizedX,float z,float lift) {
        float[] point=type==1?pickupTop(normalizedX,z)
                :type==2?coupeTop(normalizedX,z):bodyTop(normalizedX,z);
        point[1]+=lift;
        return point;
    }

    private static float[] bodySideForType(int type,float side,float z,float t) {
        return type==1?pickupSide(side,z,t)
                :type==2?coupeSide(side,z,t):bodySide(side,z,t);
    }

    private Builder buildWindows() {
        Builder b=new Builder();
        int glass=0xFF86ADBC;
        float rearDeckHalf=CabinSeatLayout.rearGlassDeckHalfWidth(0);
        float rearRoofHalf=CabinSeatLayout.rearGlassRoofHalfWidth(0);
        b.quad(p(-.78f,1.13f,-.96f),p(.78f,1.13f,-.96f),p(.60f,1.61f,-.61f),p(-.60f,1.61f,-.61f),glass,.72f,.85f);
        b.quad(p(rearDeckHalf,CabinSeatLayout.rearGlassDeckY(0),CabinSeatLayout.rearGlassDeckZ(0)),
                p(-rearDeckHalf,CabinSeatLayout.rearGlassDeckY(0),CabinSeatLayout.rearGlassDeckZ(0)),
                p(-rearRoofHalf,CabinSeatLayout.rearGlassRoofY(0),CabinSeatLayout.rearGlassRoofZ(0)),
                p(rearRoofHalf,CabinSeatLayout.rearGlassRoofY(0),CabinSeatLayout.rearGlassRoofZ(0)),
                0xFF729BAA,.68f,.85f);
        for(float side:new float[]{-1,1}) {
            b.quad(p(side*.83f,1.16f,-.86f),p(side*.70f,1.61f,-.57f),p(side*.70f,1.61f,.02f),p(side*.83f,1.16f,.02f),glass,.67f,.86f);
            b.quad(p(side*.83f,1.16f,.13f),p(side*.70f,1.61f,.13f),p(side*.70f,1.61f,.56f),p(side*.83f,1.16f,.96f),glass,.67f,.86f);
        }
        return b;
    }

    private Builder buildVariantWindows(int type) {
        Builder b=new Builder();
        int windscreen=0xFF89B4C5, darkGlass=0xFF658C9D;
        if(type==1) {
            float rearDeckHalf=CabinSeatLayout.rearGlassDeckHalfWidth(1);
            float rearRoofHalf=CabinSeatLayout.rearGlassRoofHalfWidth(1);
            b.quad(p(-.80f,1.14f,-1.13f),p(.80f,1.14f,-1.13f),
                    p(.62f,1.72f,-.59f),p(-.62f,1.72f,-.59f),windscreen,.68f,.88f);
            b.quad(p(rearDeckHalf,CabinSeatLayout.rearGlassDeckY(1),CabinSeatLayout.rearGlassDeckZ(1)),
                    p(-rearDeckHalf,CabinSeatLayout.rearGlassDeckY(1),CabinSeatLayout.rearGlassDeckZ(1)),
                    p(-rearRoofHalf,CabinSeatLayout.rearGlassRoofY(1),CabinSeatLayout.rearGlassRoofZ(1)),
                    p(rearRoofHalf,CabinSeatLayout.rearGlassRoofY(1),CabinSeatLayout.rearGlassRoofZ(1)),
                    darkGlass,.62f,.80f);
            for(float side:new float[]{-1f,1f}) {
                b.quad(p(side*.90f,1.16f,-.99f),p(side*.70f,1.71f,-.55f),
                        p(side*.70f,1.71f,-.08f),p(side*.93f,1.16f,-.08f),windscreen,.63f,.85f);
                b.quad(p(side*.93f,1.16f,.02f),p(side*.70f,1.71f,.02f),
                        p(side*.68f,1.71f,.43f),p(side*.88f,1.16f,.56f),darkGlass,.61f,.83f);
            }
        } else {
            float rearDeckHalf=CabinSeatLayout.rearGlassDeckHalfWidth(2);
            float rearRoofHalf=CabinSeatLayout.rearGlassRoofHalfWidth(2);
            b.quad(p(-.77f,1.05f,-.99f),p(.77f,1.05f,-.99f),
                    p(.57f,1.42f,-.25f),p(-.57f,1.42f,-.25f),windscreen,.62f,.91f);
            b.quad(p(rearDeckHalf,CabinSeatLayout.rearGlassDeckY(2),CabinSeatLayout.rearGlassDeckZ(2)),
                    p(-rearDeckHalf,CabinSeatLayout.rearGlassDeckY(2),CabinSeatLayout.rearGlassDeckZ(2)),
                    p(-rearRoofHalf,CabinSeatLayout.rearGlassRoofY(2),CabinSeatLayout.rearGlassRoofZ(2)),
                    p(rearRoofHalf,CabinSeatLayout.rearGlassRoofY(2),CabinSeatLayout.rearGlassRoofZ(2)),
                    darkGlass,.65f,.88f);
            for(float side:new float[]{-1f,1f}) {
                b.quad(p(side*.86f,1.07f,-.85f),p(side*.65f,1.41f,-.22f),
                        p(side*.64f,1.41f,.40f),p(side*.89f,1.07f,.56f),windscreen,.58f,.9f);
                b.quad(p(side*.90f,1.06f,.64f),p(side*.63f,1.41f,.48f),
                        p(side*.79f,.98f,1.33f),p(side*.85f,.98f,1.36f),darkGlass,.54f,.86f);
            }
        }
        return b;
    }

    private static void variantArchTrim(Builder b,float side,float wheelZ,
                                        float x,float baseY,float rise,int color) {
        for(int i=0;i<20;i++) {
            float a=(float)(Math.PI*i/20),c=(float)(Math.PI*(i+1)/20);
            float[] p1=p(side*x,baseY+rise*(float)Math.sin(a),
                    wheelZ-.65f*(float)Math.cos(a));
            float[] p2=p(side*x,baseY+rise*(float)Math.sin(c),
                    wheelZ-.65f*(float)Math.cos(c));
            b.quad(p1,p2,p(p2[0]+side*.016f,p2[1]-.024f,p2[2]),
                    p(p1[0]+side*.016f,p1[1]-.024f,p1[2]),color,1,.25f);
        }
    }

    private Builder buildVariantTrim(int type) {
        Builder b=new Builder();
        int dark=0xFF17262D, silver=0xFFC3D0D0;
        if(type==1) {
            // Truck's deep grille, split lamps, capped bed rails and tailgate.
            b.box(0,.72f,-2.53f,1.43f,.34f,.05f,dark,.28f);
            for(int i=-2;i<=2;i++)
                b.box(0,.64f+i*.067f,-2.568f,1.34f,.019f,.016f,
                        i==0?0xFF81969A:silver,.55f);
            for(float side:new float[]{-1f,1f}) {
                b.quad(p(side*.43f,.81f,-2.518f),p(side*.77f,.81f,-2.50f),
                        p(side*.78f,1.02f,-2.40f),p(side*.40f,1.02f,-2.43f),
                        0xFFE8F3EA,1,.92f);
                b.box(side*.62f,.54f,-2.56f,.25f,.055f,.02f,0xFFF0B867,.67f);
                b.box(side*.78f,.78f,2.595f,.22f,.39f,.04f,0xFFB84240,.71f);
                b.box(side*.83f,1.19f,1.60f,.14f,.055f,1.92f,silver,.58f);
                b.box(side*.92f,1.15f,-.74f,.22f,.10f,.22f,dark,.46f);
                b.box(side*.98f,.84f,-.05f,.018f,.61f,.016f,dark,.12f);
                b.box(side*.99f,1.16f,-.05f,.018f,.016f,1.18f,dark,.12f);
                for(float wz:new float[]{-1.47f,1.43f})
                    variantArchTrim(b,side,wz,.995f,.41f,.57f,dark);
                // Ribbed bed deck and wheel-well bulges are visible from above.
                b.box(side*.68f,.73f,1.49f,.16f,.09f,.62f,0xFF586462,.17f);
            }
            for(int i=-5;i<=5;i++)
                b.box(i*.126f,.703f,1.63f,.025f,.027f,1.73f,0xFF7D8D88,.25f);
            b.box(0,1.17f,2.61f,1.53f,.045f,.055f,silver,.59f);
            b.box(0,1.03f,2.625f,.34f,.055f,.025f,dark,.35f);
            b.box(0,.40f,0f,1.50f,.13f,4.15f,0xFF303A3C,.10f);
        } else {
            // Coupe's thin lamps, ventilated fascia, sculpted side skirts,
            // rear diffuser, and floating lip spoiler read distinctly at speed.
            b.box(0,.50f,-2.50f,1.39f,.18f,.055f,dark,.25f);
            for(float side:new float[]{-1f,1f}) {
                b.quad(p(side*.33f,.79f,-2.47f),p(side*.79f,.76f,-2.41f),
                        p(side*.79f,.86f,-2.35f),p(side*.34f,.86f,-2.43f),
                        0xFFE8F2EE,1,.94f);
                b.box(side*.59f,.66f,-2.49f,.31f,.027f,.015f,0xFFDCEAEA,.80f);
                b.quad(p(side*.34f,.75f,2.45f),p(side*.78f,.76f,2.41f),
                        p(side*.77f,.86f,2.36f),p(side*.34f,.85f,2.44f),
                        0xFFB43138,1,.87f);
                b.box(side*.85f,.38f,2.47f,.22f,.08f,.065f,dark,.15f);
                b.box(side*.94f,.31f,.03f,.075f,.09f,1.87f,dark,.21f);
                b.box(side*.91f,1.07f,-.70f,.18f,.07f,.22f,dark,.68f);
                b.box(side*.96f,.81f,.06f,.018f,.015f,1.58f,0xFF7A9AA5,.60f);
                b.box(side*.97f,.71f,.02f,.014f,.58f,.014f,dark,.09f);
                for(float wz:new float[]{-1.47f,1.43f})
                    variantArchTrim(b,side,wz,.975f,.36f,.52f,dark);
                for(int i=0;i<3;i++)
                    b.box(side*(.45f+i*.11f),1.04f,-1.45f,.058f,.018f,.35f,dark,.14f);
                b.box(side*.56f,.42f,2.51f,.25f,.065f,.06f,0xFFB5BCBA,.65f);
            }
            b.box(0,.40f,2.50f,1.36f,.20f,.05f,dark,.14f);
            for(int i=-3;i<=3;i++)
                b.box(i*.18f,.35f,2.53f,.09f,.17f,.03f,0xFF516168,.31f);
            b.box(0,.87f,2.34f,1.50f,.045f,.15f,0xFF2B3941,.54f);
            b.box(0,.39f,0,1.31f,.085f,3.67f,0xFF30393E,.12f);
        }
        return b;
    }

    private Builder buildVariantBumper(int type,boolean front) {
        Builder b=new Builder();
        float z=type==1?(front?-2.56f:2.64f):(front?-2.50f:2.50f);
        if(type==1) {
            b.box(0,.42f,z,1.66f,.13f,.14f,0xFF28383D,.22f);
            b.box(0,.49f,z+(front?-.05f:.05f),1.47f,.04f,.035f,
                    0xFFBBC9CA,.69f);
            for(float side:new float[]{-1f,1f})
                b.box(side*.78f,.46f,z,.13f,.19f,.17f,0xFF394B4E,.24f);
        } else {
            b.box(0,.31f,z,1.53f,.075f,.11f,0xFF1A292E,.22f);
            for(float side:new float[]{-1f,1f})
                b.box(side*.58f,.40f,z+(front?-.05f:.05f),.29f,.06f,.052f,
                        0xFF50616A,.55f);
        }
        return b;
    }

    /** Individual level meshes make each garage stage visible without GPU uploads per frame. */
    private Builder buildAeroFront(int type,int level) {
        Builder b=new Builder();
        float nose=type==1?-2.60f:type==2?-2.54f:-2.52f;
        float width=type==1?1.72f:level>=4?1.66f:1.54f;
        float y=type==1?.27f:type==2?.19f:.25f;
        float projection=.17f+.035f*level;
        int dark=0xFF19262B, accent=0xFF455C63;
        // The splitter is a plate below the fascia, with a visible leading edge.
        b.box(0,y,nose-projection*.45f,width,.035f,projection,dark,.28f);
        b.box(0,y+.022f,nose-projection*.9f,width*.86f,.016f,.027f,
                level>=4?0xFF819B9E:accent,.58f);
        for(float side:new float[]{-1f,1f}) {
            b.box(side*(width*.43f),y+.033f,nose-.07f,.07f,.12f,.23f,
                    dark,.22f);
            if(level>=2) {
                // Corner canards direct air away from the front tires.
                float x=side*(type==1?.78f:.72f);
                b.quad(p(x,y+.07f,nose+.05f),p(x+side*.20f,y+.09f,nose+.05f),
                        p(x+side*.23f,y+.07f,nose-.25f),p(x,y+.05f,nose-.16f),
                        dark,1,.43f);
            }
            if(level>=4) {
                float x=side*(type==1?.87f:.78f);
                b.box(x,y+.10f,nose-.08f,.018f,.16f,.22f,
                        0xFF71898D,.42f);
            }
        }
        if(level>=3) {
            for(int i=-2;i<=2;i++)
                b.box(i*.22f,y-.035f,nose+.03f,.024f,.08f,.28f,
                        0xFF31434A,.19f);
        }
        return b;
    }

    private Builder buildAeroRear(int type,int level) {
        Builder b=new Builder();
        float tail=type==1?2.62f:type==2?2.45f:2.44f;
        float mountY=type==1?1.18f:type==2?.89f:.85f;
        float span=type==1?1.42f:type==2?1.38f:1.31f;
        int dark=0xFF1B2A30;
        // A small factory-style lip grows into a raised, braced wing.
        if(level==1) {
            b.box(0,mountY+.025f,tail-.22f,span,.045f,.17f,
                    dark,.42f);
        } else {
            float rise=.12f+.045f*level;
            float wingY=mountY+rise;
            float wingZ=tail-.17f;
            for(float side:new float[]{-1f,1f}) {
                float x=side*span*.35f;
                bar(b,x,mountY,wingZ+.10f,x,wingY,wingZ,
                        .025f,0xFF6C8289);
                b.box(side*span*.49f,wingY+.025f,wingZ,
                        .022f,.13f,.21f,dark,.25f);
            }
            b.box(0,wingY,wingZ,span+.08f,.035f,.27f,dark,.48f);
            b.box(0,wingY+.024f,wingZ-.085f,span*.82f,.012f,.035f,
                    0xFF677F87,.68f);
            if(level>=4)
                b.box(0,wingY+.083f,wingZ+.045f,span*.82f,.025f,.16f,
                        0xFF263941,.51f);
        }
        float diffuserY=type==1?.30f:.24f;
        b.box(0,diffuserY,tail+.045f,span*.85f,.035f,.18f,dark,.19f);
        for(int i=-2;i<=2;i++) {
            if(Math.abs(i)>1 && level<3) continue;
            b.box(i*.23f,diffuserY+.04f,tail+.06f,.025f,.11f,
                    .27f+level*.013f,0xFF42565D,.36f);
        }
        return b;
    }

    private Builder buildTurboFront(int type,int level) {
        Builder b=new Builder();
        float nose=type==1?-2.61f:type==2?-2.54f:-2.53f;
        float y=type==1?.70f:type==2?.55f:.64f;
        float width=.60f+.087f*level;
        float height=.16f+.015f*level;
        int core=0xFF84969A;
        b.box(0,y,nose,width,height,.042f,core,.56f);
        b.box(-width*.49f,y,nose-.025f,.041f,height+.05f,.065f,
                0xFF576D73,.62f);
        b.box(width*.49f,y,nose-.025f,.041f,height+.05f,.065f,
                0xFF576D73,.62f);
        // Horizontal intercooler fins and progressively larger pressure pipes.
        for(int i=0;i<3+level;i++) {
            float finY=y-height*.43f+i*height*.86f/(2+level);
            b.box(0,finY,nose-.027f,width*.87f,.009f,.025f,
                    i%2==0?0xFFC7D0CC:0xFF455C64,.57f);
        }
        for(float side:new float[]{-1f,1f}) {
            float x=side*(width*.5f+.07f);
            bar(b,side*width*.5f,y,nose+.005f,
                    x,y+.095f,nose+.18f,.018f+.004f*level,
                    0xFF9DAEAA);
            if(level>=3)
                b.box(x,y+.11f,nose+.18f,.09f,.035f,.12f,
                        0xFF526B74,.45f);
        }
        return b;
    }

    private Builder buildTurboRear(int type,int level) {
        Builder b=new Builder();
        float tail=type==1?2.72f:type==2?2.57f:2.55f;
        float y=type==1?.35f:type==2?.27f:.34f;
        float spread=type==1?.56f:type==2?.56f:.52f;
        float radius=.047f+.004f*level;
        for(float side:new float[]{-1f,1f}) {
            appendExhaustTip(b,side*spread,y,tail,radius,level);
            if(level>=4)
                appendExhaustTip(b,side*(spread-.17f),y,tail,radius*.87f,level);
        }
        if(level>=3)
            b.box(0,y+.08f,tail-.17f,spread*1.8f,.026f,.08f,
                    0xFF364A4E,.40f);
        return b;
    }

    private static void appendExhaustTip(Builder b,float x,float y,float tail,
                                         float radius,int level) {
        float end=tail+.055f+.008f*level;
        for(int i=0;i<12;i++) {
            float a=(float)(Math.PI*i/6),c=(float)(Math.PI*(i+1)/6);
            float ay=(float)Math.cos(a),az=(float)Math.sin(a);
            float cy=(float)Math.cos(c),cz=(float)Math.sin(c);
            b.quad(p(x+radius*ay,y+radius*az,tail-.09f),
                    p(x+radius*cy,y+radius*cz,tail-.09f),
                    p(x+radius*cy,y+radius*cz,end),
                    p(x+radius*ay,y+radius*az,end),
                    0xFFA9BAB9,1,.76f);
            b.quad(p(x+radius*ay,y+radius*az,end),
                    p(x+radius*cy,y+radius*cz,end),
                    p(x+radius*.71f*cy,y+radius*.71f*cz,end+.002f),
                    p(x+radius*.71f*ay,y+radius*.71f*az,end+.002f),
                    0xFF33454B,1,.31f);
        }
    }

    private Builder buildWheelUpgradeTrim(int type,int level) {
        Builder b=new Builder();
        float x=type==1?.174f:type==2?.160f:.166f;
        float radius=type==1?.251f:type==2?.298f:.265f;
        int ringColor=level>=4?0xFFBFCED0:0xFF7D999E;
        for(float side:new float[]{-1f,1f}) {
            float face=side*x;
            for(int i=0;i<24;i++) {
                float a=(float)(2*Math.PI*i/24);
                float c=(float)(2*Math.PI*(i+1)/24);
                float ca=(float)Math.cos(a),sa=(float)Math.sin(a);
                float cb=(float)Math.cos(c),sb=(float)Math.sin(c);
                b.quad(p(face,radius*.91f*ca,radius*.91f*sa),
                        p(face,radius*ca,radius*sa),
                        p(face,radius*cb,radius*sb),
                        p(face,radius*.91f*cb,radius*.91f*sb),
                        ringColor,1,.75f);
            }
            // Staged lug and rotor detailing tracks the brake/tire hardware.
            for(int i=0;i<5+level;i++) {
                float a=(float)(2*Math.PI*i/(5+level));
                b.box(face+side*.006f,.135f*(float)Math.cos(a),
                        .135f*(float)Math.sin(a),.009f,.022f,.022f,
                        level>=4?0xFFD69B65:0xFF9AADB0,.61f);
            }
            if(level>=3)
                b.cylinder(face+side*.012f,0,0,.056f,.016f,14,
                        level>=5?0xFFE1BA71:0xFFAFBCC0,true,.81f);
        }
        return b;
    }

    private Builder buildCabinStructure(int type,int level) {
        Builder b=new Builder();
        float roof=type==1?1.68f:type==2?1.38f:1.59f;
        float rearZ=type==1?.39f:type==2?.43f:.63f;
        float frontZ=type==1?-.57f:type==2?-.23f:-.57f;
        float half=type==1?.65f:type==2?.58f:.62f;
        int steel=level>=4?0xFF84979A:0xFF586C73;
        for(float side:new float[]{-1f,1f}) {
            float x=side*half;
            bar(b,x,.79f,rearZ+.12f,x,roof,rearZ,.029f,steel);
            if(level>=2)
                bar(b,x,roof,rearZ,x*.9f,roof,frontZ,.023f,steel);
            if(level>=3)
                bar(b,x,.83f,frontZ+.06f,x,roof,frontZ,.023f,steel);
            if(level>=4)
                bar(b,x,.86f,rearZ+.14f,x,1.12f,frontZ,.019f,steel);
        }
        bar(b,-half,roof,rearZ,half,roof,rearZ,.025f,steel);
        if(level>=3)
            bar(b,-half,roof,frontZ,half,roof,frontZ,.021f,steel);
        if(level>=5) {
            bar(b,-half,.83f,rearZ+.15f,half,roof,rearZ,.022f,steel);
            bar(b,half,.83f,rearZ+.15f,-half,roof,rearZ,.022f,steel);
        }
        return b;
    }

    private Builder buildTrafficScars(int type) {
        Builder b=new Builder();
        float side=type==1?1.004f:type==2?.971f:.948f;
        float hoodZ=type==1?-1.64f:type==2?-1.70f:-1.70f;
        float hoodY=type==1?pickupTop(0,hoodZ)[1]
                :type==2?coupeTop(0,hoodZ)[1]:bodyTop(0,hoodZ)[1];
        for(float sign:new float[]{-1f,1f}) {
            // Narrow, uneven scrape ribbons are shared safely by damaged NPCs.
            b.quad(p(sign*side,.72f,-.27f),p(sign*(side+.005f),.735f,-.27f),
                    p(sign*(side+.006f),.84f,.43f),p(sign*side,.825f,.43f),
                    0xFF495354,.85f,.08f);
            b.quad(p(sign*side,.69f,.04f),p(sign*(side+.006f),.703f,.04f),
                    p(sign*(side+.006f),.77f,.62f),p(sign*side,.755f,.62f),
                    0xFF8A9290,.78f,.26f);
            b.quad(p(sign*.19f,hoodY+.038f,hoodZ-.31f),
                    p(sign*.205f,hoodY+.039f,hoodZ-.31f),
                    p(sign*.43f,hoodY+.044f,hoodZ+.19f),
                    p(sign*.41f,hoodY+.044f,hoodZ+.19f),
                    0xFF4A5557,.80f,.13f);
        }
        return b;
    }

    private Builder buildPanelScars(int type,int panel) {
        Builder b=new Builder();
        int crease=0xFF495659, highlight=0xFF9AA5A1;
        if(panel==0) {
            float y=type==1?1.800f:type==2?1.480f:1.664f;
            float z0=type==1?-.43f:type==2?-.13f:-.39f;
            float z1=type==1?.34f:type==2?.34f:.36f;
            b.quad(p(-.32f,y,z0),p(-.301f,y+.001f,z0),
                    p(.16f,y+.002f,z1),p(.14f,y+.001f,z1),crease,.82f,.12f);
            b.quad(p(.08f,y,z0+.13f),p(.095f,y+.001f,z0+.13f),
                    p(.39f,y+.003f,z1-.10f),p(.372f,y+.002f,z1-.10f),
                    highlight,.66f,.28f);
            b.quad(p(.14f,y,z1),p(.16f,y,z1),
                    p(.36f,y+.002f,z1+.055f),p(.35f,y+.001f,z1+.055f),
                    crease,.75f,.12f);
        } else if(panel==1 || panel==2) {
            float sign=panel==1?-1f:1f;
            float x=type==1?1.003f:type==2?.971f:.951f;
            b.quad(p(sign*x,.74f,-.40f),p(sign*(x+.006f),.754f,-.40f),
                    p(sign*(x+.009f),1.01f,.35f),p(sign*x,.994f,.35f),
                    crease,.88f,.11f);
            b.quad(p(sign*x,.89f,-.51f),p(sign*(x+.008f),.904f,-.51f),
                    p(sign*(x+.010f),.80f,.52f),p(sign*x,.786f,.52f),
                    highlight,.70f,.22f);
            b.quad(p(sign*x,.77f,.04f),p(sign*(x+.008f),.78f,.04f),
                    p(sign*(x+.010f),.86f,.58f),p(sign*x,.85f,.58f),
                    crease,.69f,.13f);
        } else if(type==1) {
            float z=2.641f;
            for(float side:new float[]{-1f,1f}) {
                b.quad(p(side*.20f,.82f,z),p(side*.22f,.82f,z),
                        p(side*.54f,.92f,z),p(side*.52f,.92f,z),
                        crease,.87f,.11f);
            }
        } else {
            float z=type==2?1.91f:1.83f;
            float y=type==2?coupeTop(0,z)[1]+.024f:bodyTop(0,z)[1]+.023f;
            b.quad(p(-.48f,y,z-.22f),p(-.463f,y,z-.22f),
                    p(.21f,y+.003f,z+.22f),p(.19f,y+.003f,z+.22f),
                    crease,.84f,.11f);
            b.quad(p(.03f,y,z-.20f),p(.043f,y,z-.20f),
                    p(.47f,y+.003f,z+.12f),p(.456f,y+.003f,z+.12f),
                    highlight,.69f,.28f);
        }
        return b;
    }

    /** A short square-section tube used for installed bracing and pressure plumbing. */
    private static void bar(Builder b,float ax,float ay,float az,
                            float bx,float by,float bz,float radius,int color) {
        float dx=bx-ax,dy=by-ay,dz=bz-az;
        float length=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(length<1e-5f) return;
        dx/=length;dy/=length;dz/=length;
        float ux,uy,uz;
        if(Math.abs(dy)>.88f) { ux=0f;uy=dz;uz=-dy; }
        else { ux=-dz;uy=0f;uz=dx; }
        float ul=(float)Math.sqrt(ux*ux+uy*uy+uz*uz);
        ux=ux/ul*radius;uy=uy/ul*radius;uz=uz/ul*radius;
        float vx=(dy*uz-dz*uy),vy=(dz*ux-dx*uz),vz=(dx*uy-dy*ux);
        float[][] front={p(ax+ux+vx,ay+uy+vy,az+uz+vz),
                p(ax-ux+vx,ay-uy+vy,az-uz+vz),
                p(ax-ux-vx,ay-uy-vy,az-uz-vz),
                p(ax+ux-vx,ay+uy-vy,az+uz-vz)};
        float[][] back={p(bx+ux+vx,by+uy+vy,bz+uz+vz),
                p(bx-ux+vx,by-uy+vy,bz-uz+vz),
                p(bx-ux-vx,by-uy-vy,bz-uz-vz),
                p(bx+ux-vx,by+uy-vy,bz+uz-vz)};
        for(int i=0;i<4;i++) b.quad(front[i],front[(i+1)&3],
                back[(i+1)&3],back[i],color,1,.63f);
        b.quad(front[3],front[2],front[1],front[0],color,1,.45f);
        b.quad(back[0],back[1],back[2],back[3],color,1,.45f);
    }

    private Builder buildBrakeLights(int type) {
        Builder b=new Builder();
        for(float side:new float[]{-1f,1f}) {
            if(type==1) {
                b.box(side*.78f,.78f,2.626f,.22f,.38f,.026f,
                        0xFFFF5750,.72f);
                b.box(side*.78f,.88f,2.644f,.13f,.13f,.013f,
                        0xFFFFA66D,.86f);
            } else if(type==2) {
                b.box(side*.58f,.805f,2.463f,.42f,.08f,.026f,
                        0xFFFF4946,.77f);
                b.box(side*.58f,.805f,2.480f,.30f,.025f,.014f,
                        0xFFFF9A79,.89f);
            } else {
                b.box(side*.63f,.82f,2.449f,.32f,.16f,.026f,
                        0xFFFF4D4A,.73f);
                b.box(side*.63f,.82f,2.466f,.23f,.035f,.014f,
                        0xFFFFA377,.87f);
            }
        }
        return b;
    }

    private Builder buildRunningTailLights(int type) {
        Builder b = new Builder();
        for (float side : new float[]{-1f, 1f}) {
            float x = type == 2 ? .58f : type == 1 ? .78f : .63f;
            float y = type == 2 ? .805f : type == 1 ? .79f : .82f;
            float z = type == 2 ? 2.487f : type == 1 ? 2.653f : 2.475f;
            float width = type == 2 ? .28f : .18f;
            b.box(side * x, y, z, width, .035f, .009f,
                    0xFFFF5A52, .76f);
            b.box(side * x, y + .017f, z + .007f,
                    width * .78f, .010f, .005f,
                    0xFFFFA47F, .84f);
        }
        return b;
    }

    private Builder buildLitHeadlight(int type, float side) {
        Builder b = new Builder();
        if (type == 1) {
            b.quad(p(side * .43f, .81f, -2.542f),
                    p(side * .77f, .81f, -2.524f),
                    p(side * .78f, 1.02f, -2.424f),
                    p(side * .40f, 1.02f, -2.454f),
                    0xFFFFF8DC, 1f, .98f);
        } else if (type == 2) {
            b.quad(p(side * .33f, .79f, -2.492f),
                    p(side * .79f, .76f, -2.434f),
                    p(side * .79f, .86f, -2.374f),
                    p(side * .34f, .86f, -2.454f),
                    0xFFFFF8DC, 1f, .98f);
        } else {
            b.quad(p(side * .49f, .78f, -2.469f),
                    p(side * .81f, .76f, -2.432f),
                    p(side * .78f, .96f, -2.332f),
                    p(side * .43f, .94f, -2.392f),
                    0xFFFFF8DC, 1f, .98f);
        }
        return b;
    }

    private Builder buildInstrumentBacklight(int type) {
        Builder b = new Builder();
        float drop = dashboardDrop(type);
        float gaugeY = 1.265f - drop;
        gaugeDial(b, -.49f, gaugeY, -.455f,
                320f, 10f, 80f, Float.POSITIVE_INFINITY);
        gaugeDial(b, -.255f, gaugeY, -.455f,
                tachometerLimit(type) / 1000f, .25f, 2f,
                tachometerRedline(type) / 1000f);
        int accent = cockpitAccentColor(type);
        b.box(.285f, 1.17f - drop, -.450f,
                .114f, .048f, .004f, 0xFF347686, .42f);
        for (int i = 0; i < 4; i++)
            b.box(.25f, 1.185f - drop - i * .010f, -.443f,
                    .040f, .0017f, .001f,
                    i == 0 ? accent : 0xFFB6E4E1, .64f);
        b.box(.51f, 1.127f - drop, -.448f,
                .28f, .006f, .003f, accent, .50f);
        return b;
    }

    private static int cockpitAccentColor(int type) {
        switch (VehicleCatalog.clampId(type)) {
            case 1: return 0xFFE2BD81; // Ridgeline 4x4: rugged warm amber-tan
            case 2: return 0xFFE63946; // Vortex M4: motorsport crimson
            case 3: return 0xFFE8A94E; // Stern 300: classic warm gold
            case 4: return 0xFFEA633F; // Koral 45: retro hot-hatch orange
            case 5: return 0xFF3E9BFF; // Apex GT: electric sapphire blue
            default: return 0xFF6CD6DF; // Valley 100: crisp Euro cyan
        }
    }

    private Builder buildVariantGlassCracks(int type) {
        Builder b=new Builder();
        float lowY=type==1?1.14f:1.05f, highY=type==1?1.72f:1.42f;
        float lowZ=type==1?-1.13f:-.99f, highZ=type==1?-.59f:-.25f;
        float cx=.12f,cy=mix(lowY,highY,.52f);
        float[][] endpoints={{-.52f,.88f},{-.66f,.45f},{-.25f,.13f},
                {.36f,.12f},{.65f,.45f},{.53f,.90f},{-.12f,.91f}};
        for(float[] end:endpoints) {
            float y=mix(lowY,highY,end[1]);
            float mx=mix(cx,end[0],.55f)+.022f;
            float my=mix(cy,y,.55f)+.015f;
            variantGlassLine(b,cx,cy,mx,my,lowY,highY,lowZ,highZ);
            variantGlassLine(b,mx,my,end[0],y,lowY,highY,lowZ,highZ);
        }
        return b;
    }

    private static void variantGlassLine(Builder b,float x0,float y0,float x1,float y1,
                                         float lowY,float highY,float lowZ,float highZ) {
        float dx=x1-x0,dy=y1-y0;
        float length=(float)Math.sqrt(dx*dx+dy*dy)+1e-5f;
        float ox=-dy/length*.0038f,oy=dx/length*.0038f;
        float z0=mix(lowZ,highZ,clamp((y0-lowY)/(highY-lowY),0f,1f))-.011f;
        float z1=mix(lowZ,highZ,clamp((y1-lowY)/(highY-lowY),0f,1f))-.011f;
        b.quad(p(x0-ox,y0-oy,z0),p(x0+ox,y0+oy,z0),
                p(x1+ox,y1+oy,z1),p(x1-ox,y1-oy,z1),0xFFDDEDEF,.78f,.31f);
    }

    private Builder buildTrim() {
        Builder b=new Builder();
        int dark=0xFF182832, rubber=0xFF202426, silver=0xFFBBC6C5;
        // LED running lamps, faceted headlight housings, grille, fog lights.
        for(float s:new float[]{-1,1}) {
            b.quad(p(s*.49f,.78f,-2.447f),p(s*.81f,.76f,-2.41f),p(s*.78f,.96f,-2.31f),p(s*.43f,.94f,-2.37f),0xFFE9F2E3,1,.95f);
            b.box(s*.65f,.55f,-2.445f,.22f,.10f,.04f,0xFFE5C875,.8f);
            b.quad(p(s*.48f,.77f,2.43f),p(s*.82f,.75f,2.40f),p(s*.78f,.95f,2.31f),p(s*.44f,.94f,2.38f),0xFFBE3F42,1,.85f);
            b.box(s*.89f,1.11f,-.72f,.18f,.08f,.22f,dark,.6f);
            b.box(s*.40f,.89f,2.441f,.26f,.045f,.028f,0xFFE1E1D1,.5f);
            for(float z:new float[]{-.55f,.66f}) b.box(s*.928f,.94f,z,.035f,.034f,.24f,silver,.7f);
            // Door grooves, belt trim and wheel-arch dark liners.
            b.box(s*.931f,1.125f,.02f,.020f,.012f,1.99f,dark,.1f);
            b.box(s*.935f,.72f,.05f,.020f,.012f,1.55f,0xFF75898C,.3f);
            b.box(s*.937f,.76f,.08f,.017f,.71f,.014f,dark,.08f);
            for(float wz:new float[]{-1.47f,1.43f}) {
                for(int i=0;i<12;i++) {
                    float a=(float)(Math.PI*i/11), c=(float)(Math.PI*(i+1)/11);
                    float[] p1=p(s*.942f,.43f+.55f*(float)Math.sin(a),wz-.61f*(float)Math.cos(a));
                    float[] p2=p(s*.942f,.43f+.55f*(float)Math.sin(c),wz-.61f*(float)Math.cos(c));
                    b.quad(p1,p2,p(p2[0]+s*.012f,p2[1]-.035f,p2[2]),p(p1[0]+s*.012f,p1[1]-.035f,p1[2]),dark,1,.15f);
                }
            }
        }
        b.box(0,.64f,-2.467f,.96f,.23f,.045f,dark,.25f);
        for(int i=-4;i<=4;i++) b.box(i*.095f,.64f,-2.495f,.012f,.21f,.012f,0xFF789194,.45f);
        b.box(0,.65f,2.465f,.52f,.16f,.02f,0xFFDCDFD5,.1f);
        b.box(0,.97f,-1.70f,.015f,.015f,.92f,0xFF8DA4AA,.6f);
        b.box(0,.98f,1.70f,.018f,.018f,.90f,0xFF8DA4AA,.6f);
        // Brake discs and the underbody are visible through wheel gaps.
        b.box(0,.45f,0,1.34f,.10f,3.78f,0xFF303735,.08f);
        return b;
    }

    /** Opaque fractured lens overlays the existing lamp after a nearby hit. */
    private static Builder buildDamagedHeadlight(int type, float side) {
        float[][] outline;
        if (type == 1) {
            outline = new float[][] {
                    {side * .43f, .81f, -2.518f},
                    {side * .77f, .81f, -2.50f},
                    {side * .78f, 1.02f, -2.40f},
                    {side * .40f, 1.02f, -2.43f}
            };
        } else if (type == 2) {
            outline = new float[][] {
                    {side * .33f, .79f, -2.47f},
                    {side * .79f, .76f, -2.41f},
                    {side * .79f, .86f, -2.35f},
                    {side * .34f, .86f, -2.43f}
            };
        } else {
            outline = new float[][] {
                    {side * .49f, .78f, -2.447f},
                    {side * .81f, .76f, -2.41f},
                    {side * .78f, .96f, -2.31f},
                    {side * .43f, .94f, -2.37f}
            };
        }
        for (float[] corner : outline) corner[2] -= .016f;
        float[] a = outline[0], b = outline[1], c = outline[2], d = outline[3];
        Builder broken = new Builder();
        broken.quad(p(a[0], a[1], a[2]), p(b[0], b[1], b[2]),
                p(c[0], c[1], c[2]), p(d[0], d[1], d[2]),
                0xFF263238, 1f, .13f);
        broken.tri(p(a[0], a[1], a[2] - .006f),
                p(mix(a[0], b[0], .29f), mix(a[1], b[1], .29f),
                        mix(a[2], b[2], .29f) - .006f),
                p(mix(a[0], d[0], .35f), mix(a[1], d[1], .35f),
                        mix(a[2], d[2], .35f) - .006f),
                0xFF87999A, 1f, .24f);
        broken.tri(p(c[0], c[1], c[2] - .006f),
                p(mix(c[0], b[0], .24f), mix(c[1], b[1], .24f),
                        mix(c[2], b[2], .24f) - .006f),
                p(mix(c[0], d[0], .28f), mix(c[1], d[1], .28f),
                        mix(c[2], d[2], .28f) - .006f),
                0xFF667B7E, 1f, .15f);
        return broken;
    }

    private Builder buildBumper(boolean front) {
        Builder b = new Builder();
        float z = front ? -2.49f : 2.49f;
        b.box(0,.41f,z,1.48f,.09f,.16f,0xFF303B40,.25f);
        b.box(0,.51f,z + (front ? -.032f : .032f),1.23f,.045f,.045f,0xFF879A9D,.55f);
        for (float side : new float[]{-1f,1f})
            b.box(side*.66f,.43f,z + (front ? -.07f : .07f),.13f,.17f,.055f,0xFF1C282E,.15f);
        return b;
    }

    private Builder buildGlassCracks() {
        Builder b = new Builder();
        // Small opaque hairline facets lie just ahead of the windshield surface.
        float cx=.16f, cy=1.38f;
        float[][] ends={{-.52f,1.58f},{-.70f,1.29f},{-.26f,1.14f},{.38f,1.15f},{.66f,1.28f},{.55f,1.56f},{-.15f,1.59f}};
        for (float[] end : ends) {
            float mx=mix(cx,end[0],.53f)+.035f;
            float my=mix(cy,end[1],.53f)+.02f;
            glassLine(b,cx,cy,mx,my);
            glassLine(b,mx,my,end[0],end[1]);
        }
        glassLine(b,-.22f,1.33f,.29f,1.44f);
        glassLine(b,.29f,1.44f,.50f,1.37f);
        return b;
    }

    private static void glassLine(Builder b,float x0,float y0,float x1,float y1) {
        float dx=x1-x0,dy=y1-y0;
        float len=(float)Math.sqrt(dx*dx+dy*dy)+1e-5f;
        float ox=-dy/len*.0037f, oy=dx/len*.0037f;
        float z0=-.96f+(y0-1.13f)*(.35f/.48f)-.009f;
        float z1=-.96f+(y1-1.13f)*(.35f/.48f)-.009f;
        b.quad(p(x0-ox,y0-oy,z0),p(x0+ox,y0+oy,z0),
                p(x1+ox,y1+oy,z1),p(x1-ox,y1-oy,z1),0xFFDDEDEF,.74f,.34f);
    }

    private Builder buildInterior(int type, boolean cockpitView) {
        Builder b=new Builder();
        int style = VehicleCatalog.styleOf(type);
        int theme = VehicleCatalog.get(type).cockpitTheme;
        // Bespoke per-car interior material palettes (dash fascia, seats, console trim, accent)
        int charcoal = theme == 3 ? 0xFF3A2C22 : theme == 5 ? 0xFF151920 : theme == 2 ? 0xFF1B2026 : 0xFF263237;
        int leather = theme == 3 ? 0xFF7B6348 : theme == 5 ? 0xFF6B232B : theme == 4 ? 0xFF4F575E : theme == 2 ? 0xFF262A32 : 0xFF354449;
        int trimInlay = theme == 3 ? 0xFF5D381E : theme == 5 ? 0xFF262D38 : theme == 2 ? 0xFF22272F : 0xFF4D5758;
        int accent = cockpitAccentColor(type);
        float drop=dashboardDrop(type);
        float floorFront=style==1?-1.13f:style==2?-.99f:-.96f;
        float floorRear=style==1?.67f:style==2?1.49f:1.06f;
        // The passenger aperture needs a real floor and footwell. These sit
        // below the sill and leave the hood and road visible through the glass.
        b.box(0,.56f,(floorFront+floorRear)*.5f,1.47f,.07f,
                floorRear-floorFront,0xFF171E22,.06f);
        b.box(0,.605f,floorFront+.32f,1.32f,.026f,.55f,
                0xFF242D31,.035f);
        for(float x:new float[]{-.51f,-.26f}) {
            b.box(x,.64f,floorFront+.18f,.12f,.09f,.025f,
                    0xFF6C797B,.52f);
            b.box(x,.645f,floorFront+.162f,.095f,.013f,.006f,
                    0xFF20292D,.07f);
        }
        b.box(0,1.07f-drop,-.66f,1.43f,.16f,.36f,charcoal,.13f);
        b.box(0,1.19f-drop,-.70f,1.41f,.10f,.29f,0xFF1A252B,.10f);
        b.quad(p(-.70f,1.16f-drop,-.48f),p(.70f,1.16f-drop,-.48f),
                p(.70f,1.23f-drop,-.86f),p(-.70f,1.23f-drop,-.86f),
                0xFF333F43,1,.19f);
        b.quad(p(-.67f,1.178f-drop,-.48f),p(.67f,1.178f-drop,-.48f),
                p(.67f,1.182f-drop,-.485f),p(-.67f,1.182f-drop,-.485f),
                accent,1,.34f);
        b.box(-.38f,1.235f-drop,-.52f,.51f,.285f,.11f,0xFF142127,.25f);
        b.box(.28f,1.17f-drop,-.52f,.31f,.19f,.09f,0xFF1B2529,.2f);
        b.box(0,1.26f-drop,-.72f,1.40f,.035f,.30f,0xFF2F3A3D,.12f);
        // Gauges face the driver at the rear of the dash. Their old plane was
        // on the windshield side of the opaque fascia and could not be seen.
        b.box(-.38f,1.35f-drop,-.51f,.51f,.026f,.10f,0xFF151F24,.12f);
        b.box(-.35f,1.18f-drop,-.70f,.09f,.10f,.25f,0xFF172329,.12f);
        b.box(0,1.00f-drop,-.457f,1.38f,.11f,.030f,trimInlay,theme==3?.44f:.07f);
        float gaugeY=1.265f-drop;
        gaugeDial(b,-.49f,gaugeY,-.457f,320f,10f,80f,Float.POSITIVE_INFINITY);
        gaugeDial(b,-.255f,gaugeY,-.457f,
                tachometerLimit(type)/1000f,.25f,2f,
                tachometerRedline(type)/1000f);
        // The readout sits within the speed dial and remains readable when
        // the separate HUD speedometer is hidden in cockpit view.
        b.box(-.49f,gaugeY-.035f,-.449f,.056f,.030f,.003f,0xFF07161B,.14f);
        b.box(-.49f,gaugeY-.018f,-.450f,.051f,.0013f,.002f,accent,.58f);
        gaugeText(b,"KM/H",-.49f,gaugeY-.012f,-.451f,.00125f,0xFFA9D2D0);
        // Central upper gear LCD sits between the dials, clearly above the steering wheel rim.
        b.box(-.3725f,gaugeY+.062f,-.449f,.044f,.046f,.005f,0xFF07161B,.14f);
        b.box(-.3725f,gaugeY+.084f,-.446f,.040f,.0025f,.002f,accent,.65f);
        gaugeText(b,"GEAR",-.3725f,gaugeY+.077f,-.446f,.0012f,0xFFA9D2D0);
        // Dark bezel housing for the cockpit ignition status lamp right below GEAR.
        b.box(-.3725f,gaugeY+.026f,-.447f,.030f,.014f,.004f,0xFF07161B,.14f);
        gaugeText(b,"RPM",-.255f,gaugeY-.008f,-.452f,.00155f,0xFFA9D2D0);
        gaugeText(b,"X1000",-.255f,gaugeY-.021f,-.452f,.00112f,0xFF91AFB4);
        // The column reaches the wheel hub without swallowing its lower rim.
        bar(b,-.35f,1.08f-drop,-.49f,-.35f,steeringWheelY(type),-.31f,
                .027f,0xFF3B494F);
        for(float side:new float[]{-1f,1f})
            bar(b,-.35f,steeringWheelY(type)+.015f,-.36f,
                    -.35f+side*.15f,steeringWheelY(type)+.015f,-.35f,
                    .009f,0xFF77898C);
        // Center vents, audio/climate stack and tactile console controls.
        for(float x:new float[]{-.03f,.08f}) for(int i=0;i<4;i++)
            b.box(x,1.225f-drop-i*.018f,-.468f,.085f,.008f,.012f,0xFF728388,.28f);
        for(int i=0;i<3;i++) b.box(.27f,1.04f-drop-i*.045f,-.464f,.11f,.013f,.012f,0xFF59696B,.32f);
        b.box(.285f,1.17f-drop,-.472f,.14f,.075f,.008f,
                0xFF1C343A,.27f);
        b.box(.285f,1.17f-drop,-.461f,.116f,.050f,.006f,
                0xFF366572,.54f);
        for(int i=0;i<4;i++)
            b.box(.25f,1.187f-drop-i*.010f,-.457f,.041f,.002f,.001f,
                    i==0?accent:0xFFB0D0CE,.66f);
        b.box(.28f,.985f-drop,-.460f,.29f,.016f,.015f,0xFF566467,.26f);
        for(float x:new float[]{.20f,.28f,.36f})
            b.cylinder(x,.962f-drop,-.453f,.014f,.009f,12,
                    0xFF77878A,false,.54f);
        // The passenger fascia is a separate padded volume, not a flat
        // continuation of the instrument panel.
        b.box(.51f,1.08f-drop,-.481f,.33f,.11f,.036f,0xFF202D33,.18f);
        b.box(.51f,1.127f-drop,-.458f,.29f,.008f,.006f,accent,.28f);
        b.box(.51f,1.02f-drop,-.459f,.12f,.018f,.007f,0xFF788688,.49f);
        for(float x:new float[]{-.62f,.58f}) {
            b.box(x,1.185f-drop,-.463f,.10f,.065f,.010f,0xFF111D22,.10f);
            for(int slit=0;slit<3;slit++)
                b.box(x,1.205f-drop-slit*.018f,-.456f,.08f,.003f,.004f,
                        0xFF7B9297,.34f);
        }
        b.box(.05f,.85f,-.35f,.27f,.13f,.64f,0xFF222D31,.09f);
        b.box(.05f,.928f,-.35f,.215f,.014f,.55f,0xFF59686B,.34f);
        b.cylinder(.05f,.98f,-.39f,.029f,.16f,10,0xFF707B7D,false,.55f);
        b.cylinder(.05f,1.08f,-.39f,.052f,.055f,10,0xFF2B353A,false,.26f);
        for(float z:new float[]{-.17f,-.06f})
            b.cylinder(.05f,.939f,z,.028f,.007f,10,0xFF131C20,false,.10f);
        b.box(0,.82f,.31f,.23f,.29f,style==1?.78f:style==2?1.12f:1.37f,
                0xFF1B272C,.08f);
        appendCabinModelDetails(b,style,drop,accent);
        for(float x:new float[]{-.40f,.40f}) {
            appendCabinSeat(b,type,x,false,cockpitView && x < 0f,leather,charcoal);
            if(style!=1) appendCabinSeat(b,type,x,true,false,leather,charcoal);
        }
        // Low side trim and armrests frame the driver without filling the windshield.
        for(float side:new float[]{-1f,1f}) {
            b.box(side*.79f,1.03f,.05f,.085f,.26f,style==1?1.30f:1.56f,
                    charcoal,.08f);
            b.box(side*.73f,1.08f,-.06f,.12f,.055f,.51f,trimInlay,.17f);
            b.box(side*.80f,1.17f,.44f,.045f,.065f,.18f,0xFF9CAEB0,.52f);
            b.box(side*.762f,1.28f,-.31f,.07f,.075f,.76f,
                    0xFF34454A,.12f);
            b.box(side*.735f,1.15f,-.12f,.018f,.028f,.23f,
                    0xFF9AA9AA,.43f);
            b.box(side*.725f,1.12f,.14f,.018f,.024f,.08f,
                    0xFF1B252A,.14f);
            b.box(side*.745f,.965f,-.24f,.028f,.18f,.46f,
                    0xFF334249,.10f);
            b.box(side*.730f,1.10f,-.26f,.022f,.018f,.23f,
                    accent,.30f);
            b.cylinder(side*.725f,.86f,.25f,.083f,.012f,18,
                    0xFF1A252A,true,.15f);
            b.cylinder(side*.713f,.86f,.25f,.055f,.014f,18,
                    0xFF56686D,true,.37f);
            for(int notch=0;notch<8;notch++) {
                float angle=(float)(notch*Math.PI/4);
                b.box(side*.704f,.86f+(float)Math.sin(angle)*.04f,
                        .25f+(float)Math.cos(angle)*.04f,
                        .003f,.005f,.005f,0xFF24363D,.04f);
            }
        }
        bar(b,.64f,type==2?1.31f:1.44f,.32f,
                .29f,type==2?.83f:.91f,.045f,.015f,0xFF9EADB0);
        b.box(.29f,type==2?.83f:.91f,.045f,.07f,.045f,.035f,
                0xFF263138,.17f);
        float roofY=type==1?1.696f:type==2?1.400f:1.608f;
        float roofFront=type==1?-.54f:type==2?-.20f:-.57f;
        float roofRear=type==1?.41f:type==2?.42f:.57f;
        float roofHalf=type==2?.53f:.59f;
        // Thin header and perimeter rails keep the roof structure legible
        // without a ceiling sheet projecting across most of the windshield.
        b.box(0,roofY-.010f,roofFront+.026f,roofHalf*2f,.040f,.072f,
                0xFF202A2F,.10f);
        b.box(0,roofY-.010f,roofRear-.030f,roofHalf*2f,.043f,.078f,
                0xFF202A2F,.08f);
        for(float side:new float[]{-1f,1f})
            b.box(side*(roofHalf-.018f),roofY-.012f,
                    (roofFront+roofRear)*.5f,.047f,.043f,
                    roofRear-roofFront,0xFF27343A,.12f);
        b.box(0,roofY-.008f,.13f,.17f,.012f,.10f,0xFF545F61,.17f);
        return b;
    }

    private static void appendCabinModelDetails(Builder b,int type,
                                                 float drop,int accent) {
        float dash=1.12f-drop;
        if(type==0) {
            // Sedan: a recessed landscape screen and tactile climate dials.
            b.box(.27f,dash+.005f,-.458f,.30f,.125f,.008f,
                    0xFF0E1A20,.18f);
            b.box(.27f,dash+.008f,-.452f,.258f,.087f,.004f,
                    0xFF34515B,.34f);
            b.box(.27f,dash+.042f,-.447f,.205f,.003f,.003f,
                    accent,.64f);
            for(float x:new float[]{.20f,.34f}) {
                b.cylinder(x,dash-.118f,-.442f,.032f,.012f,16,
                        0xFF899799,false,.66f);
                b.cylinder(x,dash-.118f,-.435f,.018f,.012f,14,
                        0xFF25343B,false,.18f);
            }
            b.box(.50f,dash-.012f,-.443f,.28f,.012f,.006f,
                    0xFFB2AB8C,.38f);
        } else if(type==1) {
            // Pickup: blocky vent bezels, a broad center display and grab rail.
            b.box(.23f,dash+.022f,-.458f,.32f,.16f,.012f,
                    0xFF111F24,.19f);
            b.box(.23f,dash+.022f,-.450f,.27f,.12f,.006f,
                    0xFF345F69,.43f);
            for(int row=0;row<3;row++)
                b.box(.23f,dash+.046f-row*.028f,-.443f,.18f,.004f,.002f,
                        row==0?accent:0xFF8FABAA,.51f);
            bar(b,.42f,dash-.09f,-.40f,.66f,dash-.09f,-.40f,
                    .018f,0xFF9A9B8D);
            for(float x:new float[]{-.02f,.51f})
                for(int slit=0;slit<5;slit++)
                    b.box(x,dash+.060f-slit*.018f,-.446f,.078f,.006f,.006f,
                            0xFF829295,.30f);
        } else {
            // Coupe: narrow driver display, three drive-mode keys and stitched
            // dash edging stay low enough to preserve the windshield view.
            b.box(.25f,dash+.012f,-.456f,.29f,.10f,.008f,
                    0xFF0D1C22,.20f);
            b.box(.25f,dash+.012f,-.449f,.245f,.066f,.004f,
                    0xFF284C5A,.51f);
            for(int i=0;i<3;i++)
                b.box(.18f+i*.072f,dash-.102f,-.441f,
                        .043f,.024f,.010f,i==1?accent:0xFF80969B,.48f);
            b.cylinder(.06f,dash-.105f,-.437f,.029f,.018f,18,
                    0xFFB6463B,false,.55f);
            for(float x:new float[]{-.57f,-.48f,-.39f,-.30f,-.21f})
                b.box(x,dash+.103f,-.475f,.025f,.003f,.004f,
                        0xFF779399,.21f);
        }
    }

    /** The rear cushions and headrests stay below each body's sloped rear glass. */
    private static void appendCabinSeat(Builder b,int type,float x,
                                        boolean rear,boolean omitHeadrest,
                                        int leather,int charcoal) {
        CabinSeatLayout.Seat seat=CabinSeatLayout.seat(type,rear);
        float z=seat.z,cushionY=seat.cushionY,backY=seat.backY;
        float backHeight=seat.backHeight,headY=seat.headY;
        float headHeight=seat.headHeight,backZ=seat.backZ,headZ=seat.headZ;
        float cushionWidth=rear?.47f:.52f;
        float cushionDepth=rear?.47f:.54f;
        // A beveled cushion, tapered shoulder shell and raised side bolsters
        // read as a real seat through tinted glass instead of stacked slabs.
        b.box(x,cushionY,z,cushionWidth,.15f,cushionDepth,leather,.09f);
        b.quad(p(x-cushionWidth*.41f,cushionY+.079f,z-cushionDepth*.44f),
                p(x+cushionWidth*.41f,cushionY+.079f,z-cushionDepth*.44f),
                p(x+cushionWidth*.48f,cushionY+.076f,z+cushionDepth*.40f),
                p(x-cushionWidth*.48f,cushionY+.076f,z+cushionDepth*.40f),
                0xFF59676A,1f,.15f);
        for(float side:new float[]{-1f,1f}) {
            b.box(x+side*cushionWidth*.44f,cushionY+.065f,z,
                    .06f,.065f,cushionDepth*.88f,0xFF34454A,.12f);
            b.box(x+side*.15f,.73f,z,.025f,.10f,cushionDepth*.8f,
                    0xFF4A5658,.18f);
        }
        float lowerY=backY-backHeight*.5f;
        float upperY=backY+backHeight*.5f;
        float lowerHalf=rear?.205f:.225f;
        float upperHalf=rear?.145f:.165f;
        float frontLower=backZ-.068f,frontUpper=backZ+.015f;
        float rearLower=backZ+.068f,rearUpper=backZ+.080f;
        b.quad(p(x-lowerHalf,lowerY,frontLower),p(x+lowerHalf,lowerY,frontLower),
                p(x+upperHalf,upperY,frontUpper),p(x-upperHalf,upperY,frontUpper),
                leather,1f,.10f);
        float insertLower=lowerHalf*.69f,insertUpper=upperHalf*.73f;
        b.quad(p(x-insertLower,lowerY+.07f,frontLower-.003f),
                p(x+insertLower,lowerY+.07f,frontLower-.003f),
                p(x+insertUpper,upperY-.055f,frontUpper-.004f),
                p(x-insertUpper,upperY-.055f,frontUpper-.004f),
                rear?0xFF45575B:0xFF43575A,1f,.13f);
        if(type==2 && !rear)
            for(float side:new float[]{-1f,1f})
                b.box(x+side*.086f,upperY-.065f,frontUpper-.010f,
                        .034f,.043f,.008f,0xFF17262B,.08f);
        b.quad(p(x+lowerHalf,lowerY,rearLower),p(x-lowerHalf,lowerY,rearLower),
                p(x-upperHalf,upperY,rearUpper),p(x+upperHalf,upperY,rearUpper),
                charcoal,1f,.09f);
        for(float side:new float[]{-1f,1f}) {
            b.quad(p(x+side*lowerHalf,lowerY,frontLower),
                    p(x+side*lowerHalf,lowerY,rearLower),
                    p(x+side*upperHalf,upperY,rearUpper),
                    p(x+side*upperHalf,upperY,frontUpper),
                    0xFF34454A,1f,.13f);
            b.box(x+side*(rear?.15f:.18f),backY-.035f,frontLower-.008f,
                    .035f,backHeight*.58f,.025f,0xFF3E5054,.11f);
            if (!omitHeadrest) {
                bar(b,x+side*.075f,upperY-.01f,headZ,
                        x+side*.075f,headY-headHeight*.44f,headZ,
                        .011f,0xFF9AABAC);
            }
        }
        b.quad(p(x-upperHalf,upperY,frontUpper),p(x+upperHalf,upperY,frontUpper),
                p(x+upperHalf,upperY,rearUpper),p(x-upperHalf,upperY,rearUpper),
                charcoal,1f,.09f);
        if (omitHeadrest) return;
        // The shallow faceted pad leaves clearance under the rear window and
        // avoids hiding the driver's eye inside the front headrest.
        float headHalf=rear?.115f:.125f;
        float headFront=headZ-.060f,headRear=headZ+.060f;
        float headBottom=headY-headHeight*.5f,headTop=headY+headHeight*.5f;
        b.quad(p(x-headHalf*.83f,headBottom,headFront),
                p(x+headHalf*.83f,headBottom,headFront),
                p(x+headHalf,headTop-.020f,headFront+.013f),
                p(x-headHalf,headTop-.020f,headFront+.013f),leather,1f,.10f);
        b.quad(p(x-headHalf,headTop-.020f,headFront+.013f),
                p(x+headHalf,headTop-.020f,headFront+.013f),
                p(x+headHalf*.75f,headTop,headRear-.012f),
                p(x-headHalf*.75f,headTop,headRear-.012f),
                charcoal,1f,.13f);
        b.quad(p(x+headHalf*.83f,headBottom,headRear),
                p(x-headHalf*.83f,headBottom,headRear),
                p(x-headHalf*.75f,headTop,headRear-.012f),
                p(x+headHalf*.75f,headTop,headRear-.012f),
                charcoal,1f,.08f);
        for(float side:new float[]{-1f,1f})
            b.quad(p(x+side*headHalf*.83f,headBottom,headFront),
                    p(x+side*headHalf*.83f,headBottom,headRear),
                    p(x+side*headHalf*.75f,headTop,headRear-.012f),
                    p(x+side*headHalf,headTop-.020f,headFront+.013f),
                    charcoal,1f,.08f);
    }

    /** The coupe's lower roof needs a lower dash to keep its forward sightline clear. */
    private static float dashboardDrop(int type) {
        return CockpitSightline.dashboardDrop(type);
    }

    /** Cabin-specific hub height keeps the rim below the driver's road view. */
    private static float steeringWheelY(int type) {
        return CockpitSightline.steeringWheelY(type);
    }

    private static void gaugeDial(Builder b,float x,float y,float z,
                                  float fullScale,float tickStep,float labelStep,
                                  float warningAt) {
        final float faceRadius=.101f;
        for(int i=0;i<40;i++) {
            float a=(float)(i*Math.PI/20), c=(float)((i+1)*Math.PI/20);
            float ca=(float)Math.cos(a),sa=(float)Math.sin(a);
            float cb=(float)Math.cos(c),sb=(float)Math.sin(c);
            b.tri(p(x,y,z),p(x+faceRadius*ca,y+faceRadius*sa,z),
                    p(x+faceRadius*cb,y+faceRadius*sb,z),0xFF08171D,1,.12f);
            b.quad(p(x+.100f*ca,y+.100f*sa,z+.001f),
                    p(x+.107f*ca,y+.107f*sa,z+.001f),
                    p(x+.107f*cb,y+.107f*sb,z+.001f),
                    p(x+.100f*cb,y+.100f*sb,z+.001f),
                    0xFF8A9EA3,1,.69f);
            b.quad(p(x+.094f*ca,y+.094f*sa,z+.0015f),
                    p(x+.097f*ca,y+.097f*sa,z+.0015f),
                    p(x+.097f*cb,y+.097f*sb,z+.0015f),
                    p(x+.094f*cb,y+.094f*sb,z+.0015f),
                    0xFF29414A,1,.33f);
        }
        int tickCount=(int)Math.ceil(fullScale/tickStep);
        int labelEvery=Math.max(1,Math.round(labelStep/tickStep));
        for(int i=0;i<=tickCount;i++) {
            float value=Math.min(fullScale,i*tickStep);
            float radians=gaugeNeedleAngle(value,fullScale)/DEG;
            float dx=-(float)Math.sin(radians),dy=(float)Math.cos(radians);
            boolean numbered=i%labelEvery==0;
            boolean major=i%(labelEvery/2)==0;
            float inner=numbered?.080f:major?.085f:.091f;
            int color=value>=warningAt?0xFFEC7157
                    :numbered?0xFFE4EEEB:0xFF9EB5B9;
            gaugeStroke(b,x+inner*dx,y+inner*dy,
                    x+.097f*dx,y+.097f*dy,z+.003f,
                    numbered?.0024f:major?.0018f:.0011f,color);
            if(numbered) {
                float labelRadius=.064f;
                int printed=Math.round(value);
                gaugeNumber(b,printed,x+labelRadius*dx,y+labelRadius*dy,
                        z+.0038f,.014f,color);
            }
        }
        b.box(x,y,z+.004f,.008f,.008f,.002f,0xFFB6C3C1,.47f);
    }

    private static final int[] GAUGE_DIGIT_MASKS = {
            0x3F,0x06,0x5B,0x4F,0x66,0x6D,0x7D,0x07,0x7F,0x6F
    };

    private static void gaugeNumber(Builder b,int number,float x,float y,
                                    float z,float height,int color) {
        String value=Integer.toString(number);
        float advance=height*.68f;
        float start=x-(value.length()-1)*advance*.5f;
        for(int i=0;i<value.length();i++)
            gaugeDigit(b,value.charAt(i)-'0',start+i*advance,y,z,height,color);
    }

    private static void gaugeDigit(Builder b,int digit,float x,float y,
                                   float z,float height,int color) {
        int mask=GAUGE_DIGIT_MASKS[digit];
        float halfWidth=height*.27f,halfHeight=height*.46f;
        float thickness=height*.090f;
        if((mask&0x01)!=0) gaugeStroke(b,x-halfWidth,y+halfHeight,
                x+halfWidth,y+halfHeight,z,thickness,color);
        if((mask&0x02)!=0) gaugeStroke(b,x+halfWidth,y+halfHeight,
                x+halfWidth,y,z,thickness,color);
        if((mask&0x04)!=0) gaugeStroke(b,x+halfWidth,y,
                x+halfWidth,y-halfHeight,z,thickness,color);
        if((mask&0x08)!=0) gaugeStroke(b,x-halfWidth,y-halfHeight,
                x+halfWidth,y-halfHeight,z,thickness,color);
        if((mask&0x10)!=0) gaugeStroke(b,x-halfWidth,y,
                x-halfWidth,y-halfHeight,z,thickness,color);
        if((mask&0x20)!=0) gaugeStroke(b,x-halfWidth,y+halfHeight,
                x-halfWidth,y,z,thickness,color);
        if((mask&0x40)!=0) gaugeStroke(b,x-halfWidth,y,
                x+halfWidth,y,z,thickness,color);
    }

    private static void gaugeStroke(Builder b,float x0,float y0,float x1,
                                    float y1,float z,float width,int color) {
        float dx=x1-x0,dy=y1-y0;
        float length=(float)Math.sqrt(dx*dx+dy*dy);
        if(length<1e-6f) return;
        float ox=-dy/length*width*.5f,oy=dx/length*width*.5f;
        b.quad(p(x0-ox,y0-oy,z),p(x1-ox,y1-oy,z),
                p(x1+ox,y1+oy,z),p(x0+ox,y0+oy,z),color,1,.22f);
    }

    private static void gaugeText(Builder b,String caption,float x,float y,
                                  float z,float pixel,int color) {
        float advance=pixel*6f;
        float start=x-(caption.length()-1)*advance*.5f;
        for(int i=0;i<caption.length();i++) {
            String[] glyph;
            switch(caption.charAt(i)) {
                case 'G': glyph=new String[]{"01110","10001","10000","10111","10001","10001","01110"}; break;
                case 'E': glyph=new String[]{"11111","10000","10000","11110","10000","10000","11111"}; break;
                case 'A': glyph=new String[]{"01110","10001","10001","11111","10001","10001","10001"}; break;
                case 'K': glyph=new String[]{"10001","10010","10100","11000","10100","10010","10001"}; break;
                case 'M': glyph=new String[]{"10001","11011","10101","10101","10001","10001","10001"}; break;
                case 'N': glyph=new String[]{"10001","11001","10101","10011","10001","10001","10001"}; break;
                case 'H': glyph=new String[]{"10001","10001","10001","11111","10001","10001","10001"}; break;
                case 'R': glyph=new String[]{"11110","10001","10001","11110","10100","10010","10001"}; break;
                case 'P': glyph=new String[]{"11110","10001","10001","11110","10000","10000","10000"}; break;
                case 'X': glyph=new String[]{"10001","01010","00100","00100","00100","01010","10001"}; break;
                case '1': glyph=new String[]{"00100","01100","00100","00100","00100","00100","01110"}; break;
                case '0': glyph=new String[]{"01110","10001","10011","10101","11001","10001","01110"}; break;
                case '/': glyph=new String[]{"00001","00010","00100","00100","01000","10000","10000"}; break;
                default: glyph=new String[]{"00000","00000","00000","00000","00000","00000","00000"};
            }
            for(int row=0;row<7;row++) for(int column=0;column<5;column++)
                if(glyph[row].charAt(column)=='1')
                    b.quad(p(start+i*advance+(column-2)*pixel-pixel*.42f,
                                    y+(3-row)*pixel-pixel*.42f,z),
                            p(start+i*advance+(column-2)*pixel+pixel*.42f,
                                    y+(3-row)*pixel-pixel*.42f,z),
                            p(start+i*advance+(column-2)*pixel+pixel*.42f,
                                    y+(3-row)*pixel+pixel*.42f,z),
                            p(start+i*advance+(column-2)*pixel-pixel*.42f,
                                    y+(3-row)*pixel+pixel*.42f,z),
                            color,1,.28f);
        }
    }

    private Builder buildCockpitFrame() {
        Builder b=new Builder();
        int trimColor=0xFF253137;
        // A-pillars, header and lower weather seal are interior-facing geometry.
        for(float side:new float[]{-1f,1f}) {
            b.quad(p(side*.83f,1.10f,-1.00f),p(side*.77f,1.10f,-1.00f),
                    p(side*.62f,1.64f,-.60f),p(side*.68f,1.64f,-.60f),trimColor,1,.12f);
            b.box(side*.43f,1.63f,-.50f,.34f,.04f,.16f,0xFF475358,.06f);
        }
        b.box(0,1.65f,-.60f,1.23f,.038f,.067f,trimColor,.08f);
        b.box(0,1.11f,-.98f,1.54f,.036f,.050f,0xFF202B30,.12f);
        // Interior rear-view mirror hangs from the header above the road sightline.
        b.box(0f,1.575f,-.620f,.268f,.082f,.028f,0xFF172127,.14f);
        b.box(0f,1.575f,-.604f,.245f,.068f,.004f,0xFF5D7A86,.58f);
        b.box(0f,1.625f,-.628f,.022f,.055f,.025f,0xFF2B3439,.15f);
        addSunVisors(b,1.64f,-.60f);
        return b;
    }

    private Builder buildCockpitGlass() {
        Builder b=new Builder();
        // The inner windshield is almost clear; its slight tint reads as glass
        // while road hazards and the moving traffic remain visible.
        b.quad(p(-.78f,1.13f,-.951f),p(.78f,1.13f,-.951f),
                p(.60f,1.61f,-.601f),p(-.60f,1.61f,-.601f),0xFFB9DFE8,.085f,.85f);
        b.quad(p(.35f,1.58f,-.624f),p(.53f,1.58f,-.624f),
                p(.68f,1.22f,-.895f),p(.57f,1.22f,-.895f),0xFFF6FBF7,.045f,.75f);
        return b;
    }

    private Builder buildVariantCockpitFrame(int type) {
        Builder b=new Builder();
        float lowerY=type==1?1.12f:1.04f;
        float upperY=type==1?1.73f:1.43f;
        float lowerZ=type==1?-1.13f:-.99f;
        float upperZ=type==1?-.59f:-.25f;
        float lowerHalf=type==1?.80f:.77f;
        float upperHalf=type==1?.63f:.58f;
        int dark=0xFF243035;
        for(float side:new float[]{-1f,1f}) {
            b.quad(p(side*lowerHalf,lowerY,lowerZ),
                    p(side*(lowerHalf-.06f),lowerY,lowerZ),
                    p(side*(upperHalf-.06f),upperY,upperZ),
                    p(side*upperHalf,upperY,upperZ),dark,1,.16f);
            b.box(side*(lowerHalf-.04f),lowerY+.06f,lowerZ+.11f,
                    .15f,.10f,.24f,0xFF1B282C,.14f);
        }
        b.box(0,upperY+.01f,upperZ,upperHalf*2f,.038f,.065f,dark,.10f);
        b.box(0,lowerY-.015f,lowerZ,lowerHalf*2f,.038f,.055f,dark,.10f);
        if (type == 1) {
            b.box(0f,1.662f,-.576f,.268f,.082f,.028f,0xFF172127,.14f);
            b.box(0f,1.662f,-.560f,.245f,.068f,.004f,0xFF5D7A86,.58f);
            b.box(0f,1.712f,-.584f,.022f,.055f,.024f,0xFF2B3439,.13f);
        } else {
            b.box(-.02f,1.350f,-.322f,.232f,.066f,.026f,0xFF172127,.14f);
            b.box(-.02f,1.350f,-.307f,.212f,.055f,.004f,0xFF5D7A86,.58f);
            b.box(-.02f,1.396f,-.290f,.020f,.058f,.072f,0xFF2B3439,.13f);
        }
        addSunVisors(b,upperY,upperZ);
        return b;
    }

    private Builder buildCockpitSideMirrorHousing(int type, float side) {
        Builder b = new Builder();
        float[] spec = SIDE_MIRROR_SPECS[type];
        float mx = side * spec[0];
        float my = spec[1];
        float glassZ = spec[2];
        float hw = spec[3];
        float hh = spec[4];
        // Door-mounted stalk connecting the lower A-pillar corner out to the wing mirror housing.
        b.box(side * (spec[0] - 0.14f), my - hh * 0.55f, glassZ - 0.07f,
                0.15f, 0.032f, 0.065f, 0xFF1A252B, 0.20f);
        // Sculpted outer mirror shell & dark bezel framing the live glass.
        b.box(mx, my, glassZ - 0.052f, hw * 2f + 0.036f, hh * 2f + 0.032f, 0.095f,
                0xFF1E2D34, 0.45f);
        b.box(mx, my + 0.004f, glassZ - 0.062f, hw * 2f + 0.022f, hh * 2f + 0.018f, 0.070f,
                type == 0 ? 0xFF8DA5AB : 0xFF2B3D45, 0.62f);
        // Backing surface immediately behind the live mirror quad (also visible if side mirrors are OFF).
        b.box(mx, my, glassZ - 0.004f, hw * 2f + 0.004f, hh * 2f + 0.004f, 0.004f,
                0xFF5F8793, 0.80f);
        return b;
    }

    private static void addSunVisors(Builder b,float roofY,float frontZ) {
        for(float side:new float[]{-1f,1f}) {
            b.box(side*.38f,roofY-.045f,frontZ+.025f,.22f,.034f,.018f,
                    0xFF313C41,.08f);
            b.box(side*.38f,roofY-.048f,frontZ+.038f,.14f,.014f,.004f,
                    0xFF647275,.32f);
        }
    }

    private Builder buildVariantCockpitGlass(int type) {
        Builder b=new Builder();
        float lowerY=type==1?1.14f:1.05f;
        float upperY=type==1?1.72f:1.42f;
        float lowerZ=type==1?-1.119f:-.979f;
        float upperZ=type==1?-.579f:-.239f;
        float lowerHalf=type==1?.80f:.77f;
        float upperHalf=type==1?.62f:.57f;
        b.quad(p(-lowerHalf,lowerY,lowerZ),p(lowerHalf,lowerY,lowerZ),
                p(upperHalf,upperY,upperZ),p(-upperHalf,upperY,upperZ),
                0xFFC3E5EE,.075f,.86f);
        b.quad(p(.25f,upperY-.03f,upperZ-.01f),
                p(.42f,upperY-.03f,upperZ-.01f),
                p(.66f,lowerY+.09f,lowerZ-.03f),
                p(.56f,lowerY+.09f,lowerZ-.03f),0xFFF2FCF7,.04f,.81f);
        return b;
    }

    private Builder buildSteeringWheel() {
        Builder b=new Builder();
        final int sectors=20;
        for(int i=0;i<sectors;i++) {
            float a=(float)(i*2*Math.PI/sectors), c=(float)((i+1)*2*Math.PI/sectors);
            float ca=(float)Math.cos(a),sa=(float)Math.sin(a);
            float cb=(float)Math.cos(c),sb=(float)Math.sin(c);
            for(float z:new float[]{-.017f,.017f})
                b.quad(p(.157f*ca,.157f*sa,z),p(.194f*ca,.194f*sa,z),
                        p(.194f*cb,.194f*sb,z),p(.157f*cb,.157f*sb,z),0xFF20292D,1,.18f);
            b.quad(p(.194f*ca,.194f*sa,-.017f),p(.194f*cb,.194f*sb,-.017f),
                    p(.194f*cb,.194f*sb,.017f),p(.194f*ca,.194f*sa,.017f),0xFF333C3E,1,.21f);
        }
        for(int i=0;i<3;i++) {
            float a=(float)(-Math.PI/2+i*2*Math.PI/3);
            float dx=(float)Math.cos(a),dy=(float)Math.sin(a);
            float nx=-dy*.018f,ny=dx*.018f;
            b.quad(p(dx*.055f-nx,dy*.055f-ny,.022f),p(dx*.158f-nx,dy*.158f-ny,.022f),
                    p(dx*.158f+nx,dy*.158f+ny,.022f),p(dx*.055f+nx,dy*.055f+ny,.022f),
                    0xFF69777A,1,.52f);
        }
        for(int i=0;i<16;i++) {
            float a=(float)(i*Math.PI/8), c=(float)((i+1)*Math.PI/8);
            b.tri(p(0,0,.025f),p(.055f*(float)Math.cos(a),.055f*(float)Math.sin(a),.025f),
                    p(.055f*(float)Math.cos(c),.055f*(float)Math.sin(c),.025f),0xFF26343B,1,.31f);
        }
        // Stitched leather grips, shift paddles and a top center marker give
        // the wheel a stable orientation while the driver turns it.
        for(int i=0;i<36;i++) {
            float angle=(float)(i*Math.PI/18);
            if(Math.abs((float)Math.cos(angle))<.44f) continue;
            float cx=.176f*(float)Math.cos(angle);
            float cy=.176f*(float)Math.sin(angle);
            b.box(cx,cy,.020f,.003f,.004f,.002f,
                    0xFF84989B,.24f);
        }
        b.box(0,.181f,.021f,.025f,.013f,.003f,0xFFCA4D45,.39f);
        for(float side:new float[]{-1f,1f}) {
            b.box(side*.213f,.018f,-.029f,.025f,.077f,.010f,
                    0xFF8F9DA0,.61f);
            b.box(side*.214f,.016f,-.022f,.011f,.047f,.006f,
                    0xFF2D3D43,.16f);
        }
        b.box(0,0,.030f,.047f,.016f,.006f,0xFF6FBDC1,.62f);
        return b;
    }

    /** High-detail 3D tubular-torus steering wheel bespoke to each vehicle's cockpit era & style. */
    private Builder buildVehicleSteeringWheel(int type) {
        Builder b = new Builder();
        boolean sportFlatBottom = (type == 2 || type == 5);
        boolean woodClassic = (type == 3);
        boolean rugged4x4 = (type == 1);
        boolean retroTwoSpoke = (type == 4);

        int rimColor = woodClassic ? 0xFF6A3B1A : (type == 5 ? 0xFF1A1E24 : type == 2 ? 0xFF1C2026 : 0xFF23282E);
        float rimGloss = woodClassic ? 0.76f : (sportFlatBottom ? 0.28f : 0.24f);
        int spokeColor = woodClassic ? 0xFFBAC0C6 : (type == 2 ? 0xFF8A929A : type == 5 ? 0xFF2A3038 : type == 0 ? 0xFF646C74 : 0xFF343A40);
        float spokeGloss = woodClassic ? 0.85f : (type == 2 ? 0.68f : 0.45f);
        int hubColor = woodClassic ? 0xFF28201B : 0xFF1A1F24;
        int accent = cockpitAccentColor(type);

        float majorR = woodClassic ? 0.184f : (sportFlatBottom ? 0.168f : 0.174f);
        float baseMinorR = woodClassic ? 0.0135f : (sportFlatBottom ? 0.0185f : 0.0160f);
        int sectors = 28;
        int tubeSegs = 8;
        float[][] ringX = new float[sectors][tubeSegs];
        float[][] ringY = new float[sectors][tubeSegs];
        float[][] ringZ = new float[sectors][tubeSegs];
        for (int i = 0; i < sectors; i++) {
            float a = (float) (i * 2.0 * Math.PI / sectors);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            float cx = majorR * ca, cy = majorR * sa;
            if (sportFlatBottom && cy < -majorR * 0.84f) cy = -majorR * 0.84f;
            float thumbBump = sportFlatBottom && Math.abs(ca) > 0.78f && sa > -0.15f && sa < 0.42f ? 1.18f : 1.0f;
            float mr = baseMinorR * thumbBump;
            float rLen = (float) Math.sqrt(cx * cx + cy * cy) + 1e-6f;
            float rx = cx / rLen, ry = cy / rLen;
            for (int j = 0; j < tubeSegs; j++) {
                float phi = (float) (j * 2.0 * Math.PI / tubeSegs);
                float cp = (float) Math.cos(phi), sp = (float) Math.sin(phi);
                ringX[i][j] = cx + rx * cp * mr;
                ringY[i][j] = cy + ry * cp * mr;
                ringZ[i][j] = sp * mr;
            }
        }
        for (int i = 0; i < sectors; i++) {
            int ni = (i + 1) % sectors;
            float aMid = (float) ((i + 0.5) * 2.0 * Math.PI / sectors);
            boolean topStripe = sportFlatBottom && Math.abs(aMid - Math.PI * 0.5) < 0.13;
            int segCol = topStripe ? accent : rimColor;
            for (int j = 0; j < tubeSegs; j++) {
                int nj = (j + 1) % tubeSegs;
                b.quad(p(ringX[i][j], ringY[i][j], ringZ[i][j]),
                        p(ringX[ni][j], ringY[ni][j], ringZ[ni][j]),
                        p(ringX[ni][nj], ringY[ni][nj], ringZ[ni][nj]),
                        p(ringX[i][nj], ringY[i][nj], ringZ[i][nj]),
                        segCol, 1f, topStripe ? 0.45f : rimGloss);
            }
        }
        // Classic chrome horn ring on Stern 300
        if (woodClassic) {
            for (int i = 0; i < 20; i++) {
                float a0 = (float) (i * 2.0 * Math.PI / 20), a1 = (float) ((i + 1) * 2.0 * Math.PI / 20);
                bar(b, 0.105f * (float) Math.cos(a0), 0.105f * (float) Math.sin(a0), 0.015f,
                        0.105f * (float) Math.cos(a1), 0.105f * (float) Math.sin(a1), 0.015f, 0.0045f, 0xFFD0D5DC);
            }
        }
        // Sculpted spokes per archetype
        float[] spokeAngles = retroTwoSpoke
                ? new float[]{-0.22f, (float) Math.PI + 0.22f}
                : woodClassic
                ? new float[]{-0.32f, (float) Math.PI + 0.32f, -1.15f, -1.99f}
                : rugged4x4
                ? new float[]{-0.18f, (float) Math.PI + 0.18f, (float) (-Math.PI * 0.5)}
                : new float[]{-0.10f, (float) Math.PI + 0.10f, (float) (-Math.PI * 0.5)};
        float spokeW = sportFlatBottom ? 0.018f : (rugged4x4 ? 0.022f : 0.015f);
        for (float ang : spokeAngles) {
            float dx = (float) Math.cos(ang), dy = (float) Math.sin(ang);
            float nx = -dy * spokeW, ny = dx * spokeW;
            float rOut = majorR - baseMinorR * 0.4f;
            float endY = dy * rOut;
            if (sportFlatBottom && endY < -majorR * 0.84f) endY = -majorR * 0.84f;
            b.quad(p(dx * 0.045f - nx, dy * 0.045f - ny, 0.014f),
                    p(dx * rOut - nx * 0.75f, endY - ny * 0.75f, 0.004f),
                    p(dx * rOut + nx * 0.75f, endY + ny * 0.75f, 0.004f),
                    p(dx * 0.045f + nx, dy * 0.045f + ny, 0.014f),
                    spokeColor, 1f, spokeGloss);
            b.quad(p(dx * 0.045f + nx, dy * 0.045f + ny, -0.010f),
                    p(dx * rOut + nx * 0.75f, endY + ny * 0.75f, -0.006f),
                    p(dx * rOut - nx * 0.75f, endY - ny * 0.75f, -0.006f),
                    p(dx * 0.045f - nx, dy * 0.045f - ny, -0.010f),
                    hubColor, 1f, 0.22f);
        }
        // Sculpted 3D center airbag/horn boss (beveled disc + subtle metallic ring)
        float hubR = retroTwoSpoke ? 0.052f : 0.062f;
        for (int i = 0; i < 18; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / 18), a1 = (float) ((i + 1) * 2.0 * Math.PI / 18);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            b.tri(p(0, 0, 0.028f), p(hubR * 0.82f * c0, hubR * 0.82f * s0, 0.024f),
                    p(hubR * 0.82f * c1, hubR * 0.82f * s1, 0.024f), hubColor, 1f, 0.30f);
            b.quad(p(hubR * 0.82f * c0, hubR * 0.82f * s0, 0.024f),
                    p(hubR * c0, hubR * s0, 0.012f),
                    p(hubR * c1, hubR * s1, 0.012f),
                    p(hubR * 0.82f * c1, hubR * 0.82f * s1, 0.024f), spokeColor, 1f, 0.55f);
            b.quad(p(hubR * c0, hubR * s0, 0.012f), p(hubR * c0, hubR * s0, -0.022f),
                    p(hubR * c1, hubR * s1, -0.022f), p(hubR * c1, hubR * s1, 0.012f), hubColor, 1f, 0.22f);
        }
        // Clean de-badged geometric accent bar in center boss
        b.box(0f, 0f, 0.029f, 0.034f, 0.008f, 0.004f, accent, 0.65f);
        // Sculpted metallic shift paddles on modern sport/supercar wheels
        if (sportFlatBottom || type == 0) {
            for (float side : new float[]{-1f, 1f}) {
                b.box(side * 0.145f, 0.026f, -0.028f, 0.024f, 0.068f, 0.007f,
                        type == 5 ? accent : 0xFFA4AEB6, 0.72f);
            }
        }
        return b;
    }

    /** Crisp fitted dual-dial + digital telemetry instrument cluster in local space around (0,0,0). */
    private Builder buildFlexGaugeCluster(int type, boolean backlightOnly) {
        Builder b = new Builder();
        int accent = cockpitAccentColor(type);
        if (!backlightOnly) {
            // Sleek dark anti-glare cluster backing plate
            b.box(0f, 0f, -0.005f, 0.315f, 0.114f, 0.006f, 0xFF0A1015, 0.22f);
            // Center digital LCD screen housing
            b.box(0f, 0.002f, -0.001f, 0.064f, 0.088f, 0.003f, 0xFF071319, 0.16f);
            b.box(0f, 0.044f, 0.001f, 0.058f, 0.0028f, 0.002f, accent, 0.75f);
            gaugeText(b, "GEAR", 0f, 0.036f, 0.002f, 0.00095f, 0xFFB8DCD8);
            gaugeText(b, "KM/H", 0f, -0.014f, 0.002f, 0.00092f, 0xFFA6CED0);
        }
        // Crisp twin dials: left Speedometer (0..320), right Tachometer (0..redline)
        float z = backlightOnly ? 0.0018f : 0.0005f;
        flexGaugeDial(b, -0.095f, 0f, z, 0.054f, 320f, 20f, Float.POSITIVE_INFINITY, accent, backlightOnly);
        flexGaugeDial(b, 0.095f, 0f, z, 0.054f, tachometerLimit(type) / 1000f, 0.5f,
                tachometerRedline(type) / 1000f, accent, backlightOnly);
        if (backlightOnly) {
            b.box(0f, 0.044f, 0.0025f, 0.058f, 0.0030f, 0.002f, accent, 2.0f);
            b.box(0f, -0.042f, 0.0025f, 0.052f, 0.0022f, 0.002f, accent, 2.0f);
        }
        return b;
    }

    private static void flexGaugeDial(Builder b, float x, float y, float z, float radius,
                                      float fullScale, float tickStep, float warningAt,
                                      int accent, boolean backlightOnly) {
        int segs = 32;
        if (!backlightOnly) {
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * 2.0 * Math.PI / segs), a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                b.tri(p(x, y, z), p(x + radius * c0, y + radius * s0, z),
                        p(x + radius * c1, y + radius * s1, z), 0xFF0A141A, 1f, 0.16f);
                // Metallic outer bezel ring
                b.quad(p(x + radius * c0, y + radius * s0, z + 0.0006f),
                        p(x + (radius + 0.0045f) * c0, y + (radius + 0.0045f) * s0, z + 0.0018f),
                        p(x + (radius + 0.0045f) * c1, y + (radius + 0.0045f) * s1, z + 0.0018f),
                        p(x + radius * c1, y + radius * s1, z + 0.0006f), 0xFF8C9AA2, 1f, 0.72f);
            }
        }
        int ticks = Math.max(4, Math.round(fullScale / tickStep));
        for (int i = 0; i <= ticks; i++) {
            float val = i * tickStep;
            float frac = clamp(val / fullScale, 0f, 1f);
            float deg = 210f - frac * 240f;
            float rad = (float) Math.toRadians(deg);
            float ca = (float) Math.cos(rad), sa = (float) Math.sin(rad);
            boolean major = (i % 2 == 0);
            boolean warn = val >= warningAt;
            float rIn = radius * (major ? 0.72f : 0.82f);
            float rOut = radius * 0.94f;
            float hw = major ? 0.0019f : 0.0011f;
            float nx = -sa * hw, ny = ca * hw;
            int col = warn ? 0xFFFF4B3A : (major ? (backlightOnly ? 0xFFEAF6FA : 0xFFCBD9DE) : accent);
            b.quad(p(x + ca * rIn - nx, y + sa * rIn - ny, z + 0.0012f),
                    p(x + ca * rOut - nx, y + sa * rOut - ny, z + 0.0012f),
                    p(x + ca * rOut + nx, y + sa * rOut + ny, z + 0.0012f),
                    p(x + ca * rIn + nx, y + sa * rIn + ny, z + 0.0012f),
                    col, 1f, backlightOnly ? 2.0f : 0.55f);
        }
    }

    private Builder buildGaugeNeedle() {
        Builder b=new Builder();
        b.quad(p(-.0034f,-.015f,0),p(.0034f,-.015f,0),
                p(.0018f,.077f,0),p(-.0018f,.077f,0),
                0xFFF57961,1,.54f);
        b.box(0,0,.003f,.015f,.015f,.006f,0xFFB9CACB,.63f);
        return b;
    }

    private Builder buildGaugeDigit(int digit) {
        Builder b=new Builder();
        gaugeDigit(b,digit,0f,0f,0f,.022f,0xFF8AE1D9);
        return b;
    }

    private Builder buildGaugeLetter(char letter,int color) {
        Builder b=new Builder();
        gaugeText(b,String.valueOf(letter),0f,0f,0f,.0031f,color);
        return b;
    }

    private Builder buildIndicatorLamp(int color) {
        Builder b=new Builder();
        b.box(0f,0f,0f,.022f,.0085f,.003f,color,.92f);
        return b;
    }

    private Builder buildWheel() {
        Builder b=new Builder();
        int tire=0xFF171C1F, sidewall=0xFF24292C, rim=0xFFC1C8C5;
        b.cylinder(0,0,0,.41f,.24f,24,tire,true,.08f);
        b.cylinder(-.127f,0,0,.315f,.012f,24,sidewall,true,.12f);
        b.cylinder(.127f,0,0,.315f,.012f,24,sidewall,true,.12f);
        for(float s:new float[]{-1,1}) {
            float x=s*.137f;
            b.cylinder(x,0,0,.258f,.012f,24,rim,true,.78f);
            b.cylinder(x+s*.012f,0,0,.092f,.026f,12,0xFF6D8187,true,.69f);
            for(int i=0;i<10;i++) {
                float a=(float)(i*Math.PI/5);
                float y0=.09f*(float)Math.cos(a),z0=.09f*(float)Math.sin(a);
                float y1=.245f*(float)Math.cos(a),z1=.245f*(float)Math.sin(a);
                b.quad(p(x+s*.016f,y0,z0),p(x+s*.016f,y1,z1),
                        p(x+s*.016f,y1-.015f,z1+.01f),p(x+s*.016f,y0-.015f,z0+.01f),
                        i==0?0xFF9AAEB0:0xFF4D626C,1,.82f);
            }
            float valveY=.238f*(float)Math.cos(.43f);
            float valveZ=.238f*(float)Math.sin(.43f);
            b.cylinder(x+s*.031f,valveY,valveZ,.018f,.016f,8,
                    0xFF293238,true,.34f);
            b.cylinder(x+s*.043f,valveY,valveZ,.011f,.007f,8,
                    0xFFD9D9C9,true,.70f);
        }
        // Alternating tread blocks make wheel rotation visible at moderate speed.
        for(int i=0;i<24;i++) {
            float a=(float)(i*Math.PI/12), c=(float)((i+.45f)*Math.PI/12);
            b.quad(p(-.10f,.417f*(float)Math.cos(a),.417f*(float)Math.sin(a)),
                    p(.10f,.417f*(float)Math.cos(a),.417f*(float)Math.sin(a)),
                    p(.10f,.417f*(float)Math.cos(c),.417f*(float)Math.sin(c)),
                    p(-.10f,.417f*(float)Math.cos(c),.417f*(float)Math.sin(c)),0xFF32383A,1,.06f);
        }
        return b;
    }

    private Builder buildVariantWheel(int type) {
        Builder b=new Builder();
        boolean pickup=type==1;
        float radius=pickup?.435f:.405f;
        float width=pickup?.29f:.255f;
        float rimRadius=pickup?.245f:.292f;
        int spokes=pickup?6:12;
        b.cylinder(0,0,0,radius,width,28,0xFF171D20,true,.075f);
        for(float side:new float[]{-1f,1f}) {
            float faceX=side*(width*.5f+.005f);
            b.cylinder(faceX,0,0,radius*.81f,.013f,28,
                    0xFF293033,true,.12f);
            b.cylinder(faceX+side*.010f,0,0,rimRadius,.012f,28,
                    pickup?0xFF9AA8AA:0xFF596F78,true,.80f);
            float spokeX=faceX+side*.021f;
            for(int i=0;i<spokes;i++) {
                float a=(float)(2*Math.PI*i/spokes);
                float c=(float)(2*Math.PI*(i+.32f)/spokes);
                float inner=pickup?.09f:.085f;
                b.quad(p(spokeX,inner*(float)Math.cos(a),inner*(float)Math.sin(a)),
                        p(spokeX,rimRadius*.92f*(float)Math.cos(a),rimRadius*.92f*(float)Math.sin(a)),
                        p(spokeX,rimRadius*.92f*(float)Math.cos(c),rimRadius*.92f*(float)Math.sin(c)),
                        p(spokeX,inner*(float)Math.cos(c),inner*(float)Math.sin(c)),
                        i==0 ? (pickup?0xFF8DA39F:0xFF829BA3)
                                : (pickup?0xFFCAD3D1:0xFFC0CED0),1,.85f);
            }
            b.cylinder(spokeX+side*.005f,0,0,.082f,.018f,16,
                    0xFF51646B,true,.64f);
            // A single valve stem and keyed spoke break the repeating rim pattern.
            // At road speed identical spokes can strobe backwards between frames.
            float valveAngle=.43f;
            float valveY=rimRadius*.88f*(float)Math.cos(valveAngle);
            float valveZ=rimRadius*.88f*(float)Math.sin(valveAngle);
            b.cylinder(spokeX+side*.023f,valveY,valveZ,.019f,.018f,8,
                    0xFF293238,true,.34f);
            b.cylinder(spokeX+side*.038f,valveY,valveZ,.012f,.008f,8,
                    0xFFD9D9C9,true,.70f);
        }
        for(int i=0;i<28;i++) {
            float a=(float)(2*Math.PI*i/28),c=(float)(2*Math.PI*(i+.48f)/28);
            for(float x:new float[]{-width*.27f,width*.27f})
                b.quad(p(x-.045f,radius*1.008f*(float)Math.cos(a),
                                radius*1.008f*(float)Math.sin(a)),
                        p(x+.045f,radius*1.008f*(float)Math.cos(a),
                                radius*1.008f*(float)Math.sin(a)),
                        p(x+.045f,radius*1.008f*(float)Math.cos(c),
                                radius*1.008f*(float)Math.sin(c)),
                        p(x-.045f,radius*1.008f*(float)Math.cos(c),
                                radius*1.008f*(float)Math.sin(c)),
                        0xFF30383B,1,.05f);
        }
        return b;
    }

    private Builder buildShadow() {
        Builder b=new Builder();
        for(int i=0;i<24;i++) {
            float a=(float)(i*Math.PI/12), c=(float)((i+1)*Math.PI/12);
            b.tri(p(0,0,0),p(1.45f*(float)Math.cos(a),0,2.85f*(float)Math.sin(a)),
                    p(1.45f*(float)Math.cos(c),0,2.85f*(float)Math.sin(c)),0xFF111D20,.23f,.0f);
        }
        return b;
    }
}
