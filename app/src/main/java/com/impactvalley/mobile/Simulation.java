package com.impactvalley.mobile;

import java.util.ArrayList;
import java.util.List;

/** Fixed-step friendly vehicle, terrain, obstacle, and structural damage simulation. */
public final class Simulation {
    private static final float PI = (float) Math.PI;
    private static final float GRAVITY = 9.81f;
    private static final float WHEEL_RADIUS = 0.36f;
    private static final float[] WHEEL_X = {-0.88f, 0.88f, -0.88f, 0.88f};
    private static final float[] WHEEL_Z = {-1.48f, -1.48f, 1.45f, 1.45f};
    private static final int NODE_COLUMNS = 5, NODE_ROWS = 3, NODE_STATIONS = 7;
    private static final float NODE_STEP_X = .435f, NODE_STEP_Y = .425f;
    private static final float NODE_STEP_Z = 2.08f / 3f;
    private static final float TRAFFIC_MASS = 1420f;
    /** Fair-weather ambient gusts are subtle; the air-load model supports stronger wind. */
    private static final float DEFAULT_WIND_EXPOSURE = .12f;
    private static final float BUMPER_DETACH_DAMAGE = .88f;
    private static final float WHEEL_DETACH_DAMAGE = .92f;
    private static final float HOOD_DETACH_DAMAGE = .72f;
    private static final float TRUNK_DETACH_DAMAGE = .74f;
    private static final float DOOR_DETACH_DAMAGE = .775f;
    /** Stable debris slots shared by physics, replay, and rendering. */
    public static final int PART_FRONT_BUMPER = 0, PART_REAR_BUMPER = 1;
    public static final int PART_FRONT_LEFT_WHEEL = 2, PART_FRONT_RIGHT_WHEEL = 3;
    public static final int PART_REAR_LEFT_WHEEL = 4, PART_REAR_RIGHT_WHEEL = 5;
    public static final int PART_HOOD = 6, PART_TRUNK = 7;
    public static final int PART_LEFT_DOOR = 8, PART_RIGHT_DOOR = 9;
    public static final int DETACHED_PART_COUNT = 10;
    private static final VehicleSpec[] VEHICLES = {
            // 0: Valley 100 Sedan (Euro Sport Sedan)
            new VehicleSpec("VALLEY 100 SEDAN", 1540f, 2680f, 2480f, 760f,
                    315f, 3600f, 3100f, 7200f, 6180f, 2250f, 3.65f,
                    new float[]{0f, 3.50f, 2.12f, 1.44f, 1.05f, 0.82f, 0.67f},
                    1f, 1f, 1f, 1f, 1f, 1f, 2.43f, 2.42f, 1.18f, 0f),
            // 1: Ridgeline 4x4 SUV (Heavy Off-Road Utility)
            new VehicleSpec("RIDGELINE 4X4 SUV", 2450f, 4500f, 4900f, 1900f,
                    420f, 3000f, 3000f, 6200f, 5400f, 2000f, 3.90f,
                    new float[]{0f, 3.97f, 2.42f, 1.55f, 1.11f, .84f, .68f},
                    1.45f, 1.30f, .86f, .95f, 1.20f, .78f, 2.48f, 2.58f, 1.42f, 0f),
            // 2: Vortex M4 Coupe (Twin-Turbo RWD Sport Coupe)
            new VehicleSpec("VORTEX M4 COUPE", 1380f, 2300f, 2200f, 610f,
                    430f, 4300f, 3100f, 7600f, 6950f, 2750f, 3.55f,
                    new float[]{0f, 3.40f, 2.18f, 1.52f, 1.17f, .92f, .74f},
                    1.10f, 1.10f, 1.06f, 1.12f, 1.12f, 1.12f, 2.46f, 2.44f, 0.95f, 3800f),
            // 3: Stern 300 Classic (Plush 80s Euro RWD Cruiser)
            new VehicleSpec("STERN 300 CLASSIC", 1620f, 2940f, 2760f, 890f,
                    335f, 3150f, 2900f, 6600f, 5750f, 2100f, 3.46f,
                    new float[]{0f, 3.62f, 2.16f, 1.41f, 1.02f, 0.80f, 0.65f},
                    0.86f, 0.88f, 0.94f, 0.96f, 0.96f, 0.92f, 2.38f, 2.36f, 1.56f, 0f),
            // 4: Koral 45 Hot Hatch (Featherweight Nimble Hatch)
            new VehicleSpec("KORAL 45 HOT HATCH", 1080f, 1740f, 1620f, 520f,
                    245f, 4100f, 3000f, 7400f, 6500f, 2450f, 4.05f,
                    new float[]{0f, 3.58f, 2.18f, 1.48f, 1.10f, 0.87f, 0.72f},
                    0.96f, 0.98f, 1.14f, 1.04f, 1.06f, 1.24f, 2.02f, 2.00f, 1.08f, 3600f),
            // 5: Apex GT Supercar (Exotic Mid-Engine GT)
            new VehicleSpec("APEX GT SUPERCAR", 1290f, 2080f, 1980f, 520f,
                    565f, 5200f, 3400f, 8400f, 7850f, 3100f, 3.42f,
                    new float[]{0f, 3.22f, 2.14f, 1.54f, 1.19f, 0.95f, 0.78f},
                    1.26f, 1.24f, 1.12f, 1.22f, 1.24f, 1.18f, 2.34f, 2.34f, 0.64f, 4400f)
    };

    /** A compact tuning sheet shared by drivetrain, suspension, and collision response. */
    private static final class VehicleSpec {
        final String name;
        final float mass, yawInertia, pitchInertia, rollInertia;
        final float torque, torquePeakRpm, torqueRangeRpm, redlineRpm;
        final float upshiftRpm, downshiftRpm, finalDrive;
        final float[] gearRatios;
        final float spring, damper, steer, tireGrip, brake, crush;
        /** Painted shell ends, with negative local Z pointing toward the nose. */
        final float bodyFrontZ, bodyRearZ, bodyCenterZ, bodyHalfLength, bodyBoundRadius;
        /** Shift-time character multiplier (<1 = tight DCT/sport, >1 = relaxed/classic auto). */
        final float shiftTimeScale;
        /** 2-step launch-control hold RPM (>0 enables launch control on this vehicle). */
        final float launchControlRpm;

        VehicleSpec(String name, float mass, float yawInertia, float pitchInertia,
                    float rollInertia, float torque, float torquePeakRpm,
                    float torqueRangeRpm, float redlineRpm, float upshiftRpm,
                    float downshiftRpm, float finalDrive, float[] gearRatios,
                    float spring, float damper, float steer, float tireGrip,
                    float brake, float crush, float bodyFrontZ, float bodyRearZ,
                    float shiftTimeScale, float launchControlRpm) {
            this.name = name;
            this.mass = mass;
            this.yawInertia = yawInertia;
            this.pitchInertia = pitchInertia;
            this.rollInertia = rollInertia;
            this.torque = torque;
            this.torquePeakRpm = torquePeakRpm;
            this.torqueRangeRpm = torqueRangeRpm;
            this.redlineRpm = redlineRpm;
            this.upshiftRpm = upshiftRpm;
            this.downshiftRpm = downshiftRpm;
            this.finalDrive = finalDrive;
            this.gearRatios = gearRatios;
            this.spring = spring;
            this.damper = damper;
            this.steer = steer;
            this.tireGrip = tireGrip;
            this.brake = brake;
            this.crush = crush;
            this.bodyFrontZ = bodyFrontZ;
            this.bodyRearZ = bodyRearZ;
            this.bodyCenterZ = (bodyRearZ - bodyFrontZ) * .5f;
            this.bodyHalfLength = (bodyFrontZ + bodyRearZ) * .5f;
            this.bodyBoundRadius = (float) Math.hypot(.96f,
                    Math.max(bodyFrontZ, bodyRearZ));
            this.shiftTimeScale = shiftTimeScale;
            this.launchControlRpm = launchControlRpm;
        }
    }

    private VehicleSpec vehicleSpec() {
        return VEHICLES[Math.max(0, Math.min(VEHICLES.length - 1, car.vehicleType))];
    }
    private static final float[] FACILITY_ROUTE = {
            -35f, -23f, 34f, -23f, 38f, -22f, 40f, -20f,
            38f, -18f, 34f, -17f, -34f, -17f, -38f, -18f,
            -40f, -20f, -38f, -22f
    };
    // The two directions occupy separate lanes of the eastern service road.
    // Rounded ends allow a local car to turn around without crossing the
    // highway or teleporting at the limit of the authored road.
    private static final float[] SERVICE_ROUTE = {
            148f, -370f, 148f, -280f, 148f, -180f, 148f, -75f,
            148f, 60f, 148f, 180f, 148f, 270f,
            147.4f, 278f, 146f, 282f, 144f, 282f, 142.6f, 278f,
            142f, 270f, 142f, 180f, 142f, 60f, 142f, -75f,
            142f, -180f, 142f, -280f, 142f, -370f,
            142.6f, -378f, 144f, -382f, 146f, -382f, 147.4f, -378f
    };
    // The north frontage road has two opposing lanes about three metres from
    // its centerline. Both turnarounds remain inside its 5.8 m paved half-width.
    private static final float[] NORTH_FRONTAGE_ROUTE = {
            148f, 350f, 148f, 430f, 148f, 600f, 148f, 780f,
            148f, 960f, 148f, 1140f, 148f, 1250f,
            147.4f, 1258f, 146f, 1262f, 144f, 1262f, 142.6f, 1258f,
            142f, 1250f, 142f, 1140f, 142f, 960f, 142f, 780f,
            142f, 600f, 142f, 430f, 142f, 350f,
            142.6f, 342f, 144f, 338f, 146f, 338f, 147.4f, 342f
    };
    // A modest circuit through the paved rest stop avoids both the fuel
    // canopy and the building; it joins the service-road access at the west.
    private static final float[] REST_ROUTE = {
            174f, -64f, 181f, -65f, 190f, -67f, 201f, -66f,
            210f, -62f, 215f, -54f, 212f, -46f, 204f, -40f,
            194f, -39f, 184f, -43f, 178f, -51f, 174f, -59f
    };

    public static final class Controls {
        public float steer;
        public float throttle;
        public float brake;
        public float handbrake;
    }

    public static final class DamageEvent {
        public float localX, localY, localZ;
        public float radius, depth;
        public float normalX, normalY, normalZ;

        public DamageEvent(float localX, float localY, float localZ, float radius, float depth,
                           float normalX, float normalY, float normalZ) {
            this.localX = localX;
            this.localY = localY;
            this.localZ = localZ;
            this.radius = radius;
            this.depth = depth;
            this.normalX = normalX;
            this.normalY = normalY;
            this.normalZ = normalZ;
        }
    }

    /** A separated body panel, bumper, or wheel. Every piece has one permanent slot. */
    public static final class DetachedPart {
        public boolean active;
        /** World-space center of the separated part, in metres. */
        public float x, y, z;
        public float vx, vy, vz;
        public float yaw, pitch, roll;
        public float yawRate, pitchRate, rollRate;
        private boolean playerContactArmed;
        private float previousX, previousY, previousZ;

        private void reset() {
            active = false;
            x = y = z = vx = vy = vz = 0f;
            yaw = pitch = roll = yawRate = pitchRate = rollRate = 0f;
            playerContactArmed = false;
            previousX = previousY = previousZ = 0f;
        }
    }

    public static final class Obstacle {
        public static final int CONCRETE = 0;
        public static final int BARRIER = 1;
        public static final int CRATE = 2;
        public static final int BARREL = 3;
        public static final int ROCK = 4;
        /** Collision proxies for scenery already drawn by the world renderer. */
        public static final int BUILDING = 5;
        public static final int RAIL = 6;
        public static final int TREE = 7;
        public static final int CONE = 8;
        public static final int BREAKABLE_BARRIER = 9;
        public static final int ROAD_SIGN = 10;
        public static final int WOOD_FENCE = 11;
        public static final int LIGHT_POLE = 12;
        public static final int GUARDRAIL = 13;

        public float x, z, width, depth, height;
        public int kind;
        public float vx, vz, integrity;
        public boolean active = true;
        private final float startX, startZ;
        private float previousX, previousZ, debrisImpactCooldown;

        public Obstacle(float x, float z, float width, float depth, float height, int kind) {
            this.x = this.startX = x;
            this.z = this.startZ = z;
            this.width = width;
            this.depth = depth;
            this.height = height;
            this.kind = kind;
            this.integrity = 1f;
            this.previousX = x;
            this.previousZ = z;
        }

        private void reset() {
            x = startX;
            z = startZ;
            vx = vz = 0f;
            integrity = 1f;
            active = true;
            previousX = x;
            previousZ = z;
            debrisImpactCooldown = 0f;
        }

        private float mass() {
            return kind == CONE ? 5f : kind == BARREL ? 75f
                    : kind == CRATE ? 125f : Float.POSITIVE_INFINITY;
        }

        private boolean movable() {
            return kind == CONE || kind == BARREL || kind == CRATE;
        }
    }

    /** Local body node. The rest coordinates are the undamaged vehicle shell. */
    public static final class StructuralNode {
        public final float restX, restY, restZ;
        public float x, y, z;
        public float plasticX, plasticY, plasticZ;
        /** Permanent local weakening of the panel or rail around this node. */
        public float damage;
        private final float anchorStiffness;
        private float vx, vy, vz;
        private float fx, fy, fz;

        private StructuralNode(float x, float y, float z) {
            restX = this.x = x;
            restY = this.y = y;
            restZ = this.z = z;
            boolean endPanel = Math.abs(z) > 1.8f;
            boolean doorSkin = Math.abs(x) > .65f && y > -.10f && y < .48f;
            boolean roofPanel = y > .55f && Math.abs(x) < .65f;
            boolean frameRail = y < -.10f && Math.abs(x) > .65f;
            anchorStiffness = endPanel ? 6200f : doorSkin ? 5700f
                    : roofPanel ? 6600f : frameRail ? 11200f : 9200f;
        }

        private void reset() {
            x = restX;
            y = restY;
            z = restZ;
            plasticX = plasticY = plasticZ = 0f;
            damage = 0f;
            vx = vy = vz = 0f;
        }
    }

    private static final class Beam {
        final int a, b;
        final float originalLength, midX, midY, midZ;
        final float stiffness, damping, yieldDistance, fractureDistance, vulnerability;
        float restLength, health = 1f;

        Beam(int a, int b, StructuralNode[] nodes) {
            this.a = a;
            this.b = b;
            StructuralNode from = nodes[a], to = nodes[b];
            float dx = to.restX - from.restX;
            float dy = to.restY - from.restY;
            float dz = to.restZ - from.restZ;
            originalLength = restLength = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            midX = (from.restX + to.restX) * .5f;
            midY = (from.restY + to.restY) * .5f;
            midZ = (from.restZ + to.restZ) * .5f;
            boolean crumpleZone = Math.abs(midZ) > 1.55f;
            boolean doorSkin = Math.abs(midX) > .6f && midY > -.1f
                    && midY < .55f && Math.abs(midZ) < 1.2f;
            boolean frameRail = midY < .05f && Math.abs(midX) > .55f;
            boolean roofRail = midY > .45f && Math.abs(midX) > .55f;
            float material = crumpleZone ? .67f : doorSkin ? .72f
                    : frameRail ? 1.22f : roofRail ? 1.08f : 1f;
            stiffness = 8500f * material;
            damping = 380f * (float) Math.sqrt(material);
            yieldDistance = originalLength * (crumpleZone ? .065f : doorSkin ? .075f
                    : frameRail ? .11f : .09f);
            fractureDistance = originalLength * (crumpleZone ? .46f : doorSkin ? .36f
                    : frameRail ? .60f : .45f);
            vulnerability = crumpleZone ? 1.42f : doorSkin ? 1.28f
                    : frameRail ? .76f : roofRail ? .87f : 1f;
        }
    }

    public static final class Car {
        private final PowertrainModel.State powertrain = new PowertrainModel.State();
        final TireModel.State tires = new TireModel.State();
        final BrakeModel.State brakes = new BrakeModel.State();
        final SuspensionModel.State struts = new SuspensionModel.State();
        final StabilityControlModel.State stabilityState =
                new StabilityControlModel.State();
        /** 0 sedan, 1 pickup, 2 sports coupe. */
        public int vehicleType;
        /** Chassis center in metres. The roof is about 0.78 m above this point. */
        public float x, y, z;
        /** Positive yaw steers the front toward +X at yaw zero. */
        public float yaw, pitch, roll;
        public float speedKmh, rpm;
        /** Current crankshaft torque after damage, upgrades, heat and ESC control. */
        public float engineTorqueNm;
        /** -1 reverse, 0 neutral, 1 through 6 forward. */
        public int gear;
        /** Transmission mode: MODE_AUTO_DRIVE (0), MODE_AUTO_SPORT (1), or MODE_MANUAL (2). */
        public int transmissionMode = GearboxModel.MODE_AUTO_DRIVE;
        /** Automatic by default; sequential selection is saved in game settings. */
        public boolean manualGearbox;
        /** True on gamepad/keyboard (realistic PRND selector); false on touch (arcade brake-to-reverse). */
        public boolean realisticAutoGearbox;
        /** True while Launch Control 2-step hold is armed (standing still, brake + throttle held). */
        public boolean launchControlActive;
        private float launchControlAssistSeconds;
        /** Stateful automatic shift controller (aggression, kickdown, lift-off hold). */
        final PowertrainModel.AutoShiftState autoShift = new PowertrainModel.AutoShiftState();
        /** Short on-screen response when a sequential request is unsafe. */
        public String shiftWarning = "";
        public float shiftWarningSeconds;
        /** Front left, front right, rear left, rear right; normalized compression. */
        public final float[] suspension = new float[4];
        public final float[] wheelSpin = new float[4];
        /** Signed wheel angular speed in radians per second. */
        public final float[] wheelAngularSpeed = powertrain.wheelRadians;
        /** Per-wheel visible slip from 0 (rolling cleanly) to 1 (fully sliding). */
        public final float[] tireSlip = new float[4];
        /** Previous contact loads, also used by the limited-slip differential. */
        public final float[] wheelLoad = new float[4];
        public boolean brakeLight;
        /** Ignition switch and live combustion state. */
        public boolean ignitionOn = true, engineRunning = true;
        /** Remaining starter crank duration in seconds when switching ignition on. */
        public float starterSeconds;
        public boolean tractionControlEnabled = true, absEnabled = true;
        public boolean stabilityControlEnabled = true;
        /** Tunable handling setup values applied from VehicleSetup (persisted across resets). */
        public float brakeBiasFront = 0.75f;
        public float brakeForce = 1.00f;
        public float lsdLock = 0.40f;
        public float arbBalance = 0.10f;
        public float maxSteerAngleDeg = VehicleSetup.STOCK_STEER_ANGLE_DEG;
        public int frontWheelOffsetMm = VehicleSetup.STOCK_WHEEL_OFFSET_MM;
        public int rearWheelOffsetMm = VehicleSetup.STOCK_WHEEL_OFFSET_MM;
        public int frontRideHeightMm = VehicleSetup.STOCK_RIDE_HEIGHT_MM;
        public int rearRideHeightMm = VehicleSetup.STOCK_RIDE_HEIGHT_MM;
        /** 0 = direct full-lock steering at all speeds; 1 = maximum grip-limited speed damping. */
        public float speedSensitiveSteering = 1f;
        /** True when the handbrake was pulled while standing still to hold the car parked. */
        public boolean parkingBrakeLatched;
        /** Live intervention flags for HUD and dashboard assist indicators. */
        public boolean absActive, tractionControlActive, stabilityControlActive;
        /** 0..1 intensity of tire rumble over circuit kerbs for synchronized audio. */
        public float kerbRumble;
        /** 0 intact to 1 failed. */
        public final float[] wheelDamage = new float[4];
        /** 1 intact to 0 destroyed. */
        public float engineHealth, structuralHealth;
        /** Persistent angular wheel alignment error in radians. */
        public float steeringBias;
        /** Smoothed front wheel steering angle in radians for rendering. */
        public float visualSteerAngle;
        public float glassDamage, hoodDamage, frontBumperDamage, rearBumperDamage;
        /** Bumpers, FL/FR/RL/RR wheels, hood, trunk/tailgate, left/right doors. */
        public final DetachedPart[] detachedParts = {new DetachedPart(), new DetachedPart(),
                new DetachedPart(), new DetachedPart(), new DetachedPart(), new DetachedPart(),
                new DetachedPart(), new DetachedPart(), new DetachedPart(), new DetachedPart()};
        /** Local panel failure; these values persist until repair. */
        public float roofDamage, leftDoorDamage, rightDoorDamage, trunkDamage, aeroDamage;
        /** Failed members of the 3D structural cage. */
        public int fracturedBeamCount;
        /** Toe and steering misalignment in radians after a hit near a wheel. */
        public final float[] wheelAlignment = new float[4];
        /** Garage upgrades, each from 0 (stock) to 5. Kept when the car is reset. */
        public int upgradeEngine, upgradeTires, upgradeSuspension, upgradeBrakes, upgradeStructure, upgradeTurbo;
        public int upgradeEcu, upgradeTransmission, upgradeDifferential;
        public int upgradeAero, upgradeCooling, upgradeSteering;
        /** Turbo boost charge, from 0 to 1; exposed for synchronized audio. */
        public float turboSpool;
        /** Exhaust manifold heat (0..1) and synchronized afterfire pop/bang events. */
        public float exhaustHeat;
        public int afterfireCounter;
        public float afterfireIntensity;
        private int afterfirePrevGear = 1;
        private float afterfirePrevThrottle;
        private float afterfireFuelCharge;
        private float afterfireRecentLoad;
        private float afterfireLimiterSeconds;
        private boolean afterfirePrevBigBang;
        private float afterfireCooldown;
        private float afterfireMinGap;
        private int afterfireRng = 0x6D2B79F5;
        /** Engine coolant temperature in degrees Celsius. */
        public float engineTemperature;
        public final List<DamageEvent> damageEvents = new ArrayList<>();
        /** Monotonic counter incremented on every body impact (for remote multiplayer spark sync). */
        public int damageEventSeq;
        public final StructuralNode[] structuralNodes = makeNodes();

        private float vx, vy, vz;
        private float yawRate, pitchRate, rollRate, steerAngle, smoothedSteerLimit;
        private float bodyImpactCooldown, debrisImpactCooldown, shiftCooldown;
        /** Pre-step pose from the latest fixed physics tick for smooth display interpolation. */
        public float renderPrevX, renderPrevY, renderPrevZ, renderPrevYaw, renderPrevPitch, renderPrevRoll;
        public boolean renderPrevValid;

        void captureRenderPrev() {
            renderPrevX = x;
            renderPrevY = y;
            renderPrevZ = z;
            renderPrevYaw = yaw;
            renderPrevPitch = pitch;
            renderPrevRoll = roll;
            renderPrevValid = true;
        }

        void invalidateRenderPrev() {
            renderPrevX = x;
            renderPrevY = y;
            renderPrevZ = z;
            renderPrevYaw = yaw;
            renderPrevPitch = pitch;
            renderPrevRoll = roll;
            renderPrevValid = false;
        }

        /** Smoothly samples the 3D structural cage at a body mesh vertex. */
        public void sampleStructuralDisplacement(float lx, float ly, float lz, float[] out, int offset) {
            float ux = clamp(lx / NODE_STEP_X + 2f, 0f, NODE_COLUMNS - 1f);
            float uy = clamp((ly + .25f) / NODE_STEP_Y, 0f, NODE_ROWS - 1f);
            float uz = clamp(lz / NODE_STEP_Z + 3f, 0f, NODE_STATIONS - 1f);
            int cx = Math.round(ux), cy = Math.round(uy), cz = Math.round(uz);
            float tx = ux - cx, ty = uy - cy, tz = uz - cz;
            float dx = 0f, dy = 0f, dz = 0f;
            for (int iz = -1; iz <= 1; iz++) {
                int gz = Math.max(0, Math.min(NODE_STATIONS - 1, cz + iz));
                float wz = quadraticWeight(iz, tz);
                for (int iy = -1; iy <= 1; iy++) {
                    int gy = Math.max(0, Math.min(NODE_ROWS - 1, cy + iy));
                    float wyz = wz * quadraticWeight(iy, ty);
                    for (int ix = -1; ix <= 1; ix++) {
                        int gx = Math.max(0, Math.min(NODE_COLUMNS - 1, cx + ix));
                        StructuralNode node = structuralNodes[index(gx, gy, gz)];
                        float weight = wyz * quadraticWeight(ix, tx);
                        dx += (node.x - node.restX) * weight;
                        dy += (node.y - node.restY) * weight;
                        dz += (node.z - node.restZ) * weight;
                    }
                }
            }
            out[offset] = dx;
            out[offset + 1] = dy;
            out[offset + 2] = dz;
        }
    }

    private static float quadraticWeight(int neighbor, float local) {
        if (neighbor < 0) {
            float v = .5f - local;
            return .5f * v * v;
        }
        if (neighbor > 0) {
            float v = .5f + local;
            return .5f * v * v;
        }
        return .75f - local * local;
    }

    /** A route-following sedan with velocity and persistent collision damage. */
    public static final class TrafficCar {
        public float x, y, z, yaw, speedKmh, damage, wheelSpin;
        /** Pre-step pose from the latest fixed physics tick for smooth display interpolation. */
        public float renderPrevX, renderPrevY, renderPrevZ, renderPrevYaw, renderPrevWheelSpin;
        public float pitch, roll, renderPrevPitch, renderPrevRoll;
        public boolean renderPrevValid;
        public int paintIndex;
        /** Optional body type override (0=sedan, 1=pickup, 2=coupe; -1 = derive from paintIndex). */
        public int vehicleTypeOverride = -1;
        public boolean active = true;
        /** Updated at the physics rate, so brake lamps do not depend on display refresh. */
        public boolean brakeLight;
        /** True when this car uses the high-speed highway racer personality. */
        public boolean racer;
        /** True while actively racing the player or another fast highway car. */
        public boolean racing;
        private float brakeLightSeconds;
        private float vx, vz;
        private float previousX, previousY, previousZ;
        private float debrisImpactCooldown;
        private float localSpeedFactor = 1f;
        private float circuitS, circuitLaneOffset, circuitTargetLane, circuitPace, circuitPassTimer;
        private float netTargetX, netTargetY, netTargetZ, netTargetYaw, netTargetPitch, netTargetSpeedKmh;
        private float netTimeSincePacket;
        private boolean netSynced;
        private final int route;
        private final float startX, startZ, startYaw;
        private final int startWaypoint;
        private final int startPaintIndex;
        private int waypoint;

        private TrafficCar(float x, float z, float yaw, int route, int waypoint, int paintIndex) {
            this.startX = x;
            this.startZ = z;
            this.startYaw = yaw;
            this.route = route;
            this.startWaypoint = waypoint;
            this.startPaintIndex = paintIndex;
            this.paintIndex = paintIndex;
            reset();
        }

        private void reset() {
            x = startX;
            z = startZ;
            y = terrainHeight(x, z) + 1.075f;
            previousX = x;
            previousY = y;
            previousZ = z;
            debrisImpactCooldown = 0f;
            localSpeedFactor = 1f;
            paintIndex = startPaintIndex;
            vehicleTypeOverride = -1;
            yaw = startYaw;
            pitch = roll = 0f;
            vx = vz = speedKmh = damage = wheelSpin = 0f;
            circuitS = circuitLaneOffset = circuitTargetLane = circuitPassTimer = 0f;
            circuitPace = 0.85f;
            brakeLight = false;
            racer = false;
            racing = false;
            brakeLightSeconds = 0f;
            waypoint = startWaypoint;
            active = true;
            invalidateRenderPrev();
        }

        void captureRenderPrev() {
            renderPrevX = x;
            renderPrevY = y;
            renderPrevZ = z;
            renderPrevYaw = yaw;
            renderPrevPitch = pitch;
            renderPrevRoll = roll;
            renderPrevWheelSpin = wheelSpin;
            renderPrevValid = true;
        }

        void invalidateRenderPrev() {
            renderPrevX = x;
            renderPrevY = y;
            renderPrevZ = z;
            renderPrevYaw = yaw;
            renderPrevPitch = pitch;
            renderPrevRoll = roll;
            renderPrevWheelSpin = wheelSpin;
            renderPrevValid = false;
        }

        private void updateBrakeLight(float previousSpeedKmh, float previousX,
                                      float previousZ, float dt) {
            float dx = x - previousX, dz = z - previousZ;
            if (dx * dx + dz * dz > 100f) {
                brakeLightSeconds = 0f; // A recycled highway car did not brake here.
            } else if (previousSpeedKmh > 3f
                    && (previousSpeedKmh - speedKmh) > 5f * dt) {
                brakeLightSeconds = .32f;
            } else {
                brakeLightSeconds = Math.max(0f, brakeLightSeconds - dt);
            }
            brakeLight = brakeLightSeconds > 0f;
        }
    }

    public static final Obstacle[] OBSTACLES = makeObstacles();

    private static Obstacle[] makeObstacles() {
        ArrayList<Obstacle> result = new ArrayList<>();
        // The crash wall stays in the test area, leaving the highway clear.
        result.add(new Obstacle(-34f, -72f, 15f, 1.3f, 2.65f, Obstacle.CONCRETE));
        result.add(new Obstacle(-15f, -62f, 1.0f, 15f, 1.05f, Obstacle.BARRIER));
        result.add(new Obstacle(15f, -62f, 1.0f, 15f, 1.05f, Obstacle.BARRIER));
        result.add(new Obstacle(25f, -47f, 9f, 1.3f, 2.2f, Obstacle.CONCRETE));
        result.add(new Obstacle(20f, -31f, 1.0f, 12f, 1.0f, Obstacle.BARRIER));
        result.add(new Obstacle(-22f, -64f, 1.1f, 1.1f, 0.85f, Obstacle.CRATE));
        result.add(new Obstacle(-25f, -66f, 1.1f, 1.1f, 0.85f, Obstacle.CRATE));
        result.add(new Obstacle(13f, -31f, 0.7f, 0.7f, 0.95f, Obstacle.BARREL));
        result.add(new Obstacle(16f, -31f, 0.7f, 0.7f, 0.95f, Obstacle.BARREL));
        // Loose markers and short sacrificial barriers live inside the crash
        // facility, clear of the AI's east-west crossing and highway lanes.
        result.add(new Obstacle(-25.2f, -52f, .42f, .42f, .76f, Obstacle.CONE));
        result.add(new Obstacle(-18.8f, -52f, .42f, .42f, .76f, Obstacle.CONE));
        result.add(new Obstacle(11.5f, -42f, .42f, .42f, .76f, Obstacle.CONE));
        result.add(new Obstacle(16.5f, -42f, .42f, .42f, .76f, Obstacle.CONE));
        result.add(new Obstacle(-22f, -57f, 2.4f, .55f, .82f,
                Obstacle.BREAKABLE_BARRIER));
        result.add(new Obstacle(14f, -49f, 2.4f, .55f, .82f,
                Obstacle.BREAKABLE_BARRIER));
        result.add(new Obstacle(-18f, 21f, 2.4f, 2.0f, 1.0f, Obstacle.ROCK));
        result.add(new Obstacle(28f, 13f, 3.1f, 2.5f, 1.25f, Obstacle.ROCK));
        result.add(new Obstacle(31f, -56f, 17f, 23f, 7.6f, Obstacle.BUILDING));
        result.add(new Obstacle(235f, -38f, 20f, 15f, 5.5f, Obstacle.BUILDING));
        for (float x : new float[]{200.2f, 213.8f})
            for (float z : new float[]{-95f, -87f})
                result.add(new Obstacle(x, z, .34f, .34f, 4.6f, Obstacle.BUILDING));
        result.add(new Obstacle(-47f, RoadNetwork.BRIDGE_Z,
                1.25f, 1.25f, RoadNetwork.BRIDGE_CLEARANCE, Obstacle.BUILDING));
        result.add(new Obstacle(47f, RoadNetwork.BRIDGE_Z,
                1.25f, 1.25f, RoadNetwork.BRIDGE_CLEARANCE, Obstacle.BUILDING));
        result.add(new Obstacle(-120f, 82f, 18f, 9f, .38f, Obstacle.BUILDING));
        result.add(new Obstacle(-31f, -83f, .7f, .7f, 2.9f, Obstacle.TREE));
        // The guardrails start north of the east-west junction, leaving the crossing open.
        for (int z = -7; z < 38; z += 6) {
            result.add(new Obstacle(-8.8f, z, 0.19f, 5.9f, 1.1f, Obstacle.RAIL));
            result.add(new Obstacle(8.8f, z, 0.19f, 5.9f, 1.1f, Obstacle.RAIL));
        }
        // Keep tree collision positions identical to the deterministic world mesh.
        for (int i = 0; i < 88; i++) {
            float x = (float) Math.sin(i * 81.23) * 142f;
            float z = (float) Math.cos(i * 36.77) * 142f;
            if (Math.abs(x) < 14f || (z < -32f && z > -95f && Math.abs(x) < 48f)
                    || RoadNetwork.roadEdgeDistance(x, z) < 2f) continue;
            float height = (2.5f + (i % 5) * 0.57f) * 0.72f;
            result.add(new Obstacle(x, z, 0.36f, 0.36f, height, Obstacle.TREE));
        }
        // Repeated fixtures are deliberately spaced and varied. Their collision
        // proxies are the same objects the renderer draws, so a broken fixture
        // disappears after impact and returns when the world is reset.
        for (int i = 0; i < 23; i++) {
            float z = 275f + i * 107f;
            float side = (i & 1) == 0 ? -1f : 1f;
            float edge = highwayHalfWidth(z);
            if (i % 3 == 0) {
                result.add(new Obstacle(side * (edge + 3.4f), z,
                        .23f, 8.8f, .85f, Obstacle.GUARDRAIL));
                result.add(new Obstacle(-side * (edge + 10.8f), z + 28f,
                        .28f, .28f, 5.2f, Obstacle.LIGHT_POLE));
            } else if (i % 3 == 1) {
                result.add(new Obstacle(side * (edge + 6.6f), z,
                        .42f, .42f, 2.7f, Obstacle.ROAD_SIGN));
                result.add(new Obstacle(-side * (edge + 13.5f), z + 29f,
                        .20f, 9.5f, 1.35f, Obstacle.WOOD_FENCE));
            } else {
                result.add(new Obstacle(side * (edge + 11.7f), z,
                        .20f, 9.5f, 1.35f, Obstacle.WOOD_FENCE));
                result.add(new Obstacle(-side * (edge + 6.8f), z + 29f,
                        .42f, .42f, 2.7f, Obstacle.ROAD_SIGN));
            }
        }
        for (int i = 0; i < 11; i++) {
            float z = -330f - i * 109f;
            float side = (i & 1) == 0 ? -1f : 1f;
            float edge = highwayHalfWidth(z);
            result.add(new Obstacle(side * (edge + 7.2f), z,
                    .42f, .42f, 2.7f, Obstacle.ROAD_SIGN));
            if (i % 2 == 0)
                result.add(new Obstacle(-side * (edge + 3.6f), z + 24f,
                        .23f, 8.8f, .85f, Obstacle.GUARDRAIL));
            else
                result.add(new Obstacle(-side * (edge + 11.1f), z + 24f,
                        .28f, .28f, 5.2f, Obstacle.LIGHT_POLE));
        }
        for (int gate = 0; gate < HandlingTestArea.SLALOM_GATE_COUNT; gate++)
            result.add(new Obstacle(HandlingTestArea.slalomConeX(gate),
                    HandlingTestArea.slalomGateZ(gate),
                    .42f, .42f, .76f, Obstacle.CONE));
        for (CityDistrict.Building building : CityDistrict.BUILDINGS) {
            result.add(new Obstacle(building.x, building.z,
                    building.width, building.depth, building.height,
                    Obstacle.BUILDING));
        }
        return result.toArray(new Obstacle[0]);
    }

    public static final int TRAFFIC_DENSITY_OFF = 0;
    public static final int TRAFFIC_DENSITY_LIGHT = 1;
    public static final int TRAFFIC_DENSITY_NORMAL = 2;
    public static final int TRAFFIC_DENSITY_HEAVY = 3;

    public static final int TRAFFIC_MODE_STANDARD = 0; // Impact Valley: Normal | NGP: Track Day
    public static final int TRAFFIC_MODE_FAST = 1;     // Impact Valley: Fast   | NGP: Race Pace

    public static final int TRAFFIC_NET_STRIDE = 7;

    public final Car car = new Car();
    public final WeatherSystem weather = new WeatherSystem(0x51A7E2026L);
    public final LapTimer lapTimer = new LapTimer();
    public final TrafficCar[] trafficCars = makeTrafficCars();
    public final RemotePlayer[] remotePlayers = makeRemotePlayers();
    public boolean multiplayerTrafficSuppressed;
    public boolean multiplayerTrafficGuest;
    private final boolean[] trafficSeenScratch = new boolean[32];
    public int trafficDensity = TRAFFIC_DENSITY_NORMAL;
    public int trafficMode = TRAFFIC_MODE_STANDARD;
    private long lastTrafficSeed;
    private final NurburgringGpTrack.Query simTrackQuery = new NurburgringGpTrack.Query();
    private final float[] circuitSample = new float[5];
    private final float[] barrierHit = new float[3];

    /** Latest player-to-remote impact pulse for low-latency P2P crash feedback. */
    public static final class RemoteBump {
        public String targetPeerId = "";
        public float dvx, dvz, impactStrength;
        public int sequence;
    }

    public final RemoteBump lastRemoteBump = new RemoteBump();
    private TrafficCar[] audioVehicles;

    /** Returns AI traffic array for stereo pass-by audio (inactive cars are filtered by AudioOutput). */
    public TrafficCar[] audioSnapshotCars() {
        return trafficCars;
    }

    private static RemotePlayer[] makeRemotePlayers() {
        RemotePlayer[] list = new RemotePlayer[RemotePlayer.MAX_REMOTE_PLAYERS];
        for (int i = 0; i < list.length; i++) list[i] = new RemotePlayer();
        return list;
    }

    public void setMultiplayerTrafficSuppressed(boolean suppressed) {
        this.multiplayerTrafficSuppressed = suppressed;
        if (suppressed) {
            for (TrafficCar traffic : trafficCars) {
                traffic.active = false;
                traffic.speedKmh = 0f;
                traffic.netSynced = false;
            }
        } else if (!multiplayerTrafficGuest) {
            applyTrafficConfiguration(lastTrafficSeed);
        }
    }

    /** Marks whether this client receives host-authoritative AI traffic in multiplayer. */
    public void setMultiplayerTrafficGuest(boolean guest) {
        this.multiplayerTrafficGuest = guest;
        if (guest) {
            for (TrafficCar traffic : trafficCars) {
                traffic.active = false;
                traffic.speedKmh = 0f;
                traffic.netSynced = false;
            }
        }
    }

    /** Packs active AI traffic vehicles into a compact 7-float-per-car buffer for host broadcast. */
    public int packActiveTrafficState(float[] out) {
        if (multiplayerTrafficSuppressed || out == null) return 0;
        int maxCars = out.length / TRAFFIC_NET_STRIDE;
        int count = 0;
        for (int i = 0; i < trafficCars.length && count < maxCars; i++) {
            TrafficCar t = trafficCars[i];
            if (!t.active) continue;
            int typeEnc = Math.max(0, Math.min(15, t.vehicleTypeOverride + 1));
            int dmgQ = Math.round(clamp(t.damage, 0f, 1f) * 15f) & 0xf;
            int meta = (i & 0x1f)
                    | ((Math.floorMod(t.paintIndex, 32) & 0x1f) << 5)
                    | ((typeEnc & 0xf) << 10)
                    | (t.brakeLight ? (1 << 14) : 0)
                    | (t.racing ? (1 << 15) : 0)
                    | (dmgQ << 16);
            int base = count * TRAFFIC_NET_STRIDE;
            out[base] = meta;
            out[base + 1] = t.x;
            out[base + 2] = t.y;
            out[base + 3] = t.z;
            out[base + 4] = t.yaw;
            out[base + 5] = t.pitch;
            out[base + 6] = t.speedKmh;
            count++;
        }
        return count;
    }

    /** Applies a host-authoritative AI traffic snapshot on a multiplayer guest. */
    public void applyRemoteTrafficSnapshot(int count, float[] data) {
        if (!multiplayerTrafficGuest) return;
        for (int i = 0; i < trafficCars.length && i < trafficSeenScratch.length; i++) {
            trafficSeenScratch[i] = false;
        }
        if (!multiplayerTrafficSuppressed && data != null && count > 0) {
            int limit = Math.min(count, data.length / TRAFFIC_NET_STRIDE);
            for (int c = 0; c < limit; c++) {
                int base = c * TRAFFIC_NET_STRIDE;
                int meta = Math.round(data[base]);
                int idx = meta & 0x1f;
                if (idx < 0 || idx >= trafficCars.length) continue;
                TrafficCar t = trafficCars[idx];
                if (idx < trafficSeenScratch.length) trafficSeenScratch[idx] = true;
                float nx = data[base + 1];
                float ny = data[base + 2];
                float nz = data[base + 3];
                float nyaw = data[base + 4];
                float npitch = data[base + 5];
                float nspeed = data[base + 6];
                if (!Float.isFinite(nx) || !Float.isFinite(ny) || !Float.isFinite(nz)) continue;
                boolean first = !t.active || !t.netSynced;
                t.active = true;
                t.netSynced = true;
                t.paintIndex = (meta >>> 5) & 0x1f;
                t.vehicleTypeOverride = ((meta >>> 10) & 0xf) - 1;
                t.brakeLight = (meta & (1 << 14)) != 0;
                t.racing = (meta & (1 << 15)) != 0;
                t.damage = ((meta >>> 16) & 0xf) / 15f;
                t.netTargetX = nx;
                t.netTargetY = ny;
                t.netTargetZ = nz;
                t.netTargetYaw = Float.isFinite(nyaw) ? nyaw : 0f;
                t.netTargetPitch = Float.isFinite(npitch) ? npitch : 0f;
                t.netTargetSpeedKmh = Float.isFinite(nspeed) ? nspeed : 0f;
                t.netTimeSincePacket = 0f;
                float dx = nx - t.x, dy = ny - t.y, dz = nz - t.z;
                if (first || dx * dx + dy * dy + dz * dz > 225f) {
                    t.x = nx;
                    t.y = ny;
                    t.z = nz;
                    t.yaw = t.netTargetYaw;
                    t.pitch = t.netTargetPitch;
                    t.roll = 0f;
                    t.speedKmh = t.netTargetSpeedKmh;
                    float ms = t.speedKmh / 3.6f;
                    t.vx = (float) Math.sin(t.yaw) * ms;
                    t.vz = -(float) Math.cos(t.yaw) * ms;
                    t.renderPrevValid = false;
                }
            }
        }
        for (int i = 0; i < trafficCars.length; i++) {
            if (i < trafficSeenScratch.length && trafficSeenScratch[i]) continue;
            TrafficCar t = trafficCars[i];
            t.active = false;
            t.speedKmh = 0f;
            t.netSynced = false;
            t.renderPrevValid = false;
        }
    }

    private void interpolateRemoteTraffic(float dt) {
        float posBlend = 1f - (float) Math.exp(-18f * dt);
        float rotBlend = 1f - (float) Math.exp(-16f * dt);
        for (TrafficCar t : trafficCars) {
            if (!t.active) continue;
            t.netTimeSincePacket += dt;
            if (t.netTimeSincePacket > 3.5f) {
                t.active = false;
                t.speedKmh = 0f;
                t.netSynced = false;
                continue;
            }
            t.previousX = t.x;
            t.previousY = t.y;
            t.previousZ = t.z;
            t.debrisImpactCooldown = Math.max(0f, t.debrisImpactCooldown - dt);
            float extrap = Math.min(t.netTimeSincePacket, 0.14f);
            float targetMs = t.netTargetSpeedKmh / 3.6f;
            float fwdX = (float) Math.sin(t.netTargetYaw);
            float fwdZ = -(float) Math.cos(t.netTargetYaw);
            float goalX = t.netTargetX + fwdX * targetMs * extrap;
            float goalY = t.netTargetY;
            float goalZ = t.netTargetZ + fwdZ * targetMs * extrap;
            t.x += (goalX - t.x) * posBlend;
            t.y += (goalY - t.y) * posBlend;
            t.z += (goalZ - t.z) * posBlend;
            float yawDiff = t.netTargetYaw - t.yaw;
            while (yawDiff > Math.PI) yawDiff -= (float) (2.0 * Math.PI);
            while (yawDiff < -Math.PI) yawDiff += (float) (2.0 * Math.PI);
            t.yaw += yawDiff * rotBlend;
            t.pitch += (t.netTargetPitch - t.pitch) * rotBlend;
            t.roll *= (1f - Math.min(1f, dt * 8f));
            t.speedKmh += (t.netTargetSpeedKmh - t.speedKmh) * posBlend;
            float curMs = t.speedKmh / 3.6f;
            t.vx = (float) Math.sin(t.yaw) * curMs;
            t.vz = -(float) Math.cos(t.yaw) * curMs;
            t.wheelSpin += (curMs / 0.36f) * dt;
            collideTraffic(t);
        }
    }

    /** Returns how many AI vehicles are active for the current map and density preset. */
    public int activeTrafficTargetCount() {
        if (multiplayerTrafficSuppressed || trafficDensity <= TRAFFIC_DENSITY_OFF) return 0;
        if (RoadNetwork.isCircuitMap()) {
            if (trafficDensity == TRAFFIC_DENSITY_LIGHT) return 4;
            if (trafficDensity == TRAFFIC_DENSITY_NORMAL) return 8;
            return 14;
        }
        if (trafficDensity == TRAFFIC_DENSITY_LIGHT) return 8;
        return trafficCars.length;
    }

    /** Counts currently active AI traffic vehicles. */
    public int activeTrafficCount() {
        int count = 0;
        for (TrafficCar traffic : trafficCars) {
            if (traffic.active) count++;
        }
        return count;
    }

    /** Configures BeamNG-style traffic density & AI mode and respawns traffic cleanly. */
    public void configureTraffic(int density, int mode, long seed) {
        this.trafficDensity = Math.max(TRAFFIC_DENSITY_OFF, Math.min(TRAFFIC_DENSITY_HEAVY, density));
        this.trafficMode = mode == TRAFFIC_MODE_FAST ? TRAFFIC_MODE_FAST : TRAFFIC_MODE_STANDARD;
        if (seed != 0L) this.lastTrafficSeed = seed;
        applyTrafficConfiguration(this.lastTrafficSeed);
    }

    /** Applies the current traffic density/mode on the active map. */
    public void applyTrafficConfiguration(long seed) {
        if (seed != 0L) lastTrafficSeed = seed;
        if (multiplayerTrafficGuest) return;
        if (multiplayerTrafficSuppressed || trafficDensity <= TRAFFIC_DENSITY_OFF) {
            for (TrafficCar traffic : trafficCars) {
                traffic.active = false;
                traffic.speedKmh = 0f;
            }
            return;
        }
        if (RoadNetwork.isCircuitMap()) {
            spawnCircuitTraffic(lastTrafficSeed == 0L ? 0x51A7E2026L : lastTrafficSeed);
        } else {
            randomizeImpactValleyTraffic(lastTrafficSeed);
        }
    }

    public void clearRemotePlayers() {
        for (RemotePlayer remote : remotePlayers) remote.reset();
    }

    public float carVx() { return car.vx; }
    public float carVy() { return car.vy; }
    public float carVz() { return car.vz; }
    public float carYawRate() { return car.yawRate; }

    public void stopCarMotion() {
        car.vx = car.vy = car.vz = 0f;
        car.yawRate = car.pitchRate = car.rollRate = 0f;
        car.pitch = car.roll = 0f;
    }

    public int detachedPartsBitmask() {
        int mask = 0;
        for (int i = 0; i < car.detachedParts.length && i < 16; i++) {
            if (car.detachedParts[i].active) mask |= (1 << i);
        }
        return mask;
    }

    /**
     * Packs 6 coarse BeamNG body-region damage severities (FRONT, REAR, LEFT, RIGHT, ROOF, HOOD)
     * into 6 x 4-bit nibbles (0..15) = 24 bits (exact in IEEE-754 float for WebRTC state sync).
     */
    public int packRegionDamage() {
        float front = 0f, rear = 0f, left = 0f, right = 0f, roof = 0f;
        for (int i = 0; i < car.structuralNodes.length; i++) {
            StructuralNode n = car.structuralNodes[i];
            float dx = n.x - n.restX, dy = n.y - n.restY, dz = n.z - n.restZ;
            float defl = Math.min(1.5f, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
            float sev = clamp(defl / 0.52f * 0.80f + clamp(n.damage, 0f, 1f) * 0.35f, 0f, 1f);
            if (n.restZ < -0.95f) front = Math.max(front, sev);
            if (n.restZ > 0.95f) rear = Math.max(rear, sev);
            if (n.restX < -0.55f) left = Math.max(left, sev);
            if (n.restX > 0.55f) right = Math.max(right, sev);
            if (n.restY > 0.50f) roof = Math.max(roof, sev);
        }
        front = Math.max(front, car.frontBumperDamage * 0.85f);
        rear = Math.max(rear, car.rearBumperDamage * 0.85f);
        float hood = Math.max(car.hoodDamage, front * 0.65f);
        int q0 = Math.round(clamp(front, 0f, 1f) * 15f) & 0xf;
        int q1 = Math.round(clamp(rear, 0f, 1f) * 15f) & 0xf;
        int q2 = Math.round(clamp(left, 0f, 1f) * 15f) & 0xf;
        int q3 = Math.round(clamp(right, 0f, 1f) * 15f) & 0xf;
        int q4 = Math.round(clamp(roof, 0f, 1f) * 15f) & 0xf;
        int q5 = Math.round(clamp(hood, 0f, 1f) * 15f) & 0xf;
        return q0 | (q1 << 4) | (q2 << 8) | (q3 << 12) | (q4 << 16) | (q5 << 20);
    }

    /** Applies a bounded velocity nudge and localized dent from a remote player collision. */
    public void applyRemoteBump(float dvx, float dvz, float impactStrength) {
        if (!Float.isFinite(dvx) || !Float.isFinite(dvz)) return;
        float speed = (float) Math.hypot(dvx, dvz);
        if (speed < 0.2f) return;
        float capped = Math.min(speed, 16f);
        float scale = capped / speed;
        dvx *= scale;
        dvz *= scale;
        car.vx += dvx;
        car.vz += dvz;
        float nx = dvx / capped;
        float nz = dvz / capped;
        float c = (float) Math.cos(car.yaw), s = (float) Math.sin(car.yaw);
        float localNX = c * nx + s * nz;
        float localNZ = -s * nx + c * nz;
        VehicleSpec spec = vehicleSpec();
        float hitX = clamp(-localNX * 0.95f, -0.95f, 0.95f);
        float hitZ = clamp(localNZ >= 0f ? -localNZ * spec.bodyFrontZ : -localNZ * spec.bodyRearZ,
                -spec.bodyFrontZ, spec.bodyRearZ);
        float impact = Math.max(capped, clamp(impactStrength, 0f, 35f));
        if (impact > 2.2f && car.bodyImpactCooldown <= 0f) {
            float depth = clamp((impact - 1.7f) * 0.026f, 0.025f, 0.48f);
            addDamage(hitX, 0.12f, hitZ, localNX, 0f, localNZ, depth, impact);
            car.bodyImpactCooldown = 0.14f;
        }
    }

    private static TrafficCar[] makeTrafficCars() {
        TrafficCar[] result = new TrafficCar[26];
        int count = 0;
        // Ten cars each way: six on the inner lane and four on the outer
        // lane. The outer cars begin beyond the one-lane proving ground.
        for (float z : new float[]{-390f, -220f, -60f, 100f, 260f, 420f})
            result[count] = new TrafficCar(3f, z, 0f, 0, 0, count++);
        for (float z : new float[]{-380f, -265f, 265f, 380f})
            result[count] = new TrafficCar(8.5f, z, 0f, 2, 0, count++);
        for (float z : new float[]{-420f, -260f, -100f, 60f, 220f, 390f})
            result[count] = new TrafficCar(-3f, z, PI, 0, 0, count++);
        for (float z : new float[]{-390f, -270f, 270f, 390f})
            result[count] = new TrafficCar(-8.5f, z, PI, 2, 0, count++);
        result[count] = new TrafficCar(-30f, -23f, PI * .5f, 1, 1, count++);
        result[count] = new TrafficCar(26f, -17f, -PI * .5f, 1, 6, count++);
        result[count] = new TrafficCar(148f, -280f, PI, 3, 2, count++);
        result[count] = new TrafficCar(181f, -65f, PI * .5f, 4, 2, count++);
        result[count] = new TrafficCar(148f, 500f, PI, 5, 2, count++);
        result[count] = new TrafficCar(142f, 1000f, 0f, 5, 13, count);
        return result;
    }
    private final TrafficPlanner trafficPlanner = new TrafficPlanner(trafficCars.length);
    private final VehicleAerodynamics.Result aeroLoads = new VehicleAerodynamics.Result();
    private final VehicleAerodynamics.Wind wind = new VehicleAerodynamics.Wind();
    private final RoadNetwork.SurfaceMix wheelSurface = new RoadNetwork.SurfaceMix();
    private final float[] wheelContactX = new float[4];
    private final float[] combinedWheelForces = new float[2];
    private final float[] wheelContactZ = new float[4];
    private final float[] wheelHubClearance = new float[4];
    private final float[] detachedCos = new float[DETACHED_PART_COUNT];
    private final float[] detachedSin = new float[DETACHED_PART_COUNT];
    private final float[] detachedShapeX = new float[DETACHED_PART_COUNT];
    private final float[] detachedShapeZ = new float[DETACHED_PART_COUNT];
    private final float[] detachedShapeY = new float[DETACHED_PART_COUNT];
    private float simulationSeconds;
    private final Beam[] beams;
    private int pendingShift;
    private boolean handbrakeWasPressed;
    private boolean handbrakeSuppressUntilRelease;

    public Simulation() {
        beams = makeBeams(car.structuralNodes);
        for (int i = 0; i < trafficCars.length; i++) {
            TrafficCar traffic = trafficCars[i];
            int direction = traffic.route == 1 || traffic.route >= 3 ? 0
                    : traffic.startYaw < 1f ? -1 : 1;
            trafficPlanner.configure(i, traffic.startX, traffic.startZ,
                    direction, traffic.route == 2 ? 1 : 0, traffic.paintIndex);
        }
        reset();
    }

    /** Selects a chassis and restores its spawn state, preserving purchased upgrades. */
    public void selectVehicle(int vehicleType) {
        car.vehicleType = Math.max(0, Math.min(VEHICLES.length - 1, vehicleType));
        reset();
    }

    public void setManualGearbox(boolean manual) {
        setTransmissionMode(manual ? GearboxModel.MODE_MANUAL : GearboxModel.MODE_AUTO_DRIVE);
    }

    public void setTransmissionMode(int mode) {
        int normalized = GearboxModel.normalizeMode(mode);
        car.transmissionMode = normalized;
        car.manualGearbox = normalized == GearboxModel.MODE_MANUAL;
        pendingShift = 0;
        car.shiftWarningSeconds = 0f;
        car.shiftWarning = "";
        if (!car.manualGearbox && car.gear == 0) car.gear = 1;
        if (normalized == GearboxModel.MODE_AUTO_SPORT) {
            car.autoShift.aggression = Math.max(car.autoShift.aggression, 0.56f);
        }
    }

    public int getTransmissionMode() {
        return car.transmissionMode;
    }

    /** Enables realistic PRND auto selector (gamepad/keyboard) vs arcade brake-to-reverse (touch). */
    public void setRealisticAutoGearbox(boolean realistic) {
        car.realisticAutoGearbox = realistic;
    }

    /** Called once per touch, keyboard, or gamepad shift tap; works in sequential and realistic auto. */
    public void requestShift(int direction) {
        if ((car.manualGearbox || car.realisticAutoGearbox)
                && (direction == -1 || direction == 1)) {
            pendingShift = direction;
        }
    }

    /** Releases or latches the parking brake directly (e.g. from a HUD indicator tap). */
    public boolean toggleParkingBrake() {
        car.parkingBrakeLatched = !car.parkingBrakeLatched;
        return car.parkingBrakeLatched;
    }

    /** Toggles vehicle ignition power on or off without cranking the starter. */
    public boolean toggleIgnition() {
        setIgnition(!car.ignitionOn);
        return car.ignitionOn;
    }

    /** Turns vehicle ignition power on (without starting the engine) or off (cutting combustion). */
    public void setIgnition(boolean on) {
        if (on) {
            car.ignitionOn = true;
        } else {
            car.ignitionOn = false;
            car.engineRunning = false;
            car.starterSeconds = 0f;
        }
    }

    /** Turns ignition on if needed and engages the starter motor to start the engine. */
    public boolean startEngine() {
        car.ignitionOn = true;
        if (car.engineRunning) return false;
        if (car.starterSeconds <= 0f) {
            car.starterSeconds = 0.42f;
        }
        return true;
    }

    /** Starts a fresh drive with clear roads, the initial clock, and repaired parts. */
    public void reset() {
        simulationSeconds = 0f;
        weather.reset();
        resetCarState();
        lapTimer.setActive(RoadNetwork.isCircuitMap(), car.vehicleType);
        for (Obstacle obstacle : OBSTACLES) obstacle.reset();
        if (RoadNetwork.isCircuitMap()) {
            applyTrafficConfiguration(lastTrafficSeed);
        } else {
            int limit = activeTrafficTargetCount();
            for (int i = 0; i < trafficCars.length; i++) {
                TrafficCar traffic = trafficCars[i];
                traffic.reset();
                if (i >= limit) traffic.active = false;
            }
            trafficPlanner.setRandomSeed(0L);
            trafficPlanner.resetAll();
        }
    }

    /** Resets only the player's car, keeping traffic, obstacles, weather, and clock intact. */
    public void resetCar() {
        resetCarState();
    }

    /**
     * Repairs and resets the player's car upright and stationary at its latest position
     * and heading, keeping traffic, obstacles, weather, and clock intact.
     */
    public void resetCarInPlace() {
        float keepX = car.x;
        float keepY = car.y;
        float keepZ = car.z;
        float keepYaw = car.yaw;
        resetCarState();
        car.x = keepX;
        car.z = keepZ;
        car.y = RoadNetwork.drivingSurfaceHeight(keepX, keepZ, keepY) + 1.075f;
        car.yaw = keepYaw;
        car.invalidateRenderPrev();
    }

    private void resetCarState() {
        car.x = 0f;
        car.z = 15f;
        car.y = terrainHeight(car.x, car.z) + 1.075f;
        car.invalidateRenderPrev();
        car.yaw = car.pitch = car.roll = 0f;
        car.vx = car.vy = car.vz = 0f;
        car.yawRate = car.pitchRate = car.rollRate = car.steerAngle = 0f;
        car.smoothedSteerLimit = 0f;
        car.visualSteerAngle = 0f;
        car.speedKmh = 0f;
        car.rpm = 900f;
        car.engineTorqueNm = 0f;
        car.gear = 1;
        pendingShift = 0;
        car.shiftWarning = "";
        car.shiftWarningSeconds = 0f;
        car.turboSpool = 0f;
        car.exhaustHeat = 0f;
        car.kerbRumble = 0f;
        car.afterfireIntensity = 0f;
        car.afterfirePrevGear = 1;
        car.afterfirePrevThrottle = 0f;
        car.afterfireFuelCharge = 0f;
        car.afterfireRecentLoad = 0f;
        car.afterfireLimiterSeconds = 0f;
        car.afterfirePrevBigBang = false;
        car.afterfireCooldown = 0f;
        car.afterfireMinGap = 0f;
        car.engineTemperature = 82f;
        car.brakeLight = false;
        car.parkingBrakeLatched = false;
        handbrakeWasPressed = false;
        handbrakeSuppressUntilRelease = false;
        car.ignitionOn = true;
        car.engineRunning = true;
        car.starterSeconds = 0f;
        car.absActive = false;
        car.tractionControlActive = false;
        car.stabilityControlActive = false;
        car.launchControlActive = false;
        car.launchControlAssistSeconds = 0f;
        car.powertrain.reset();
        car.autoShift.reset();
        car.brakes.reset();
        car.struts.reset();
        car.stabilityState.reset();
        for (int i = 0; i < 4; i++) {
            car.wheelSpin[i] = 0f;
            car.tireSlip[i] = 0f;
            car.wheelLoad[i] = vehicleSpec().mass * GRAVITY * .25f;
        }
        car.bodyImpactCooldown = 0f;
        car.shiftCooldown = 0f;
        repair();
    }

    /** Places the player's car upright and stationary at a rewound trail pose without touching the world. */
    public void applyRewindPose(float x, float y, float z, float yaw, float steerAngle) {
        float groundY = RoadNetwork.drivingSurfaceHeight(x, z, y) + 1.075f;
        car.x = x;
        car.z = z;
        car.y = Math.max(y, groundY);
        car.yaw = yaw;
        car.pitch = 0f;
        car.roll = 0f;
        car.vx = car.vy = car.vz = 0f;
        car.yawRate = car.pitchRate = car.rollRate = 0f;
        car.steerAngle = steerAngle;
        car.smoothedSteerLimit = 0f;
        car.visualSteerAngle = steerAngle;
        car.speedKmh = 0f;
        car.engineTorqueNm = 0f;
        car.turboSpool = 0f;
        car.brakeLight = false;
        car.parkingBrakeLatched = false;
        handbrakeWasPressed = false;
        handbrakeSuppressUntilRelease = false;
        car.absActive = false;
        car.tractionControlActive = false;
        car.stabilityControlActive = false;
        car.bodyImpactCooldown = 0f;
        car.debrisImpactCooldown = 0f;
        car.shiftCooldown = 0f;
        pendingShift = 0;
        if (car.gear < 0) car.gear = 1;
        car.brakes.reset();
        car.struts.reset();
        car.stabilityState.reset();
        car.powertrain.reset();
        if (car.ignitionOn && car.engineRunning) {
            car.rpm = 900f;
        } else {
            car.powertrain.engineRadians = 0f;
            car.rpm = 0f;
        }
        for (int i = 0; i < 4; i++) {
            car.wheelSpin[i] = 0f;
            car.tireSlip[i] = 0f;
            car.wheelLoad[i] = vehicleSpec().mass * GRAVITY * .25f;
        }
    }

    /** Places fresh AI traffic around the selected free-drive start after a reset. */
    public void randomizeTraffic(long seed) {
        lastTrafficSeed = seed;
        applyTrafficConfiguration(seed);
    }

    private void randomizeImpactValleyTraffic(long seed) {
        int limit = activeTrafficTargetCount();
        if (limit <= 0) {
            for (TrafficCar traffic : trafficCars) traffic.active = false;
            return;
        }
        TrafficSpawnPlanner.Spawn[] spawns = TrafficSpawnPlanner.plan(
                car.x, car.z, seed, FACILITY_ROUTE, SERVICE_ROUTE,
                REST_ROUTE, NORTH_FRONTAGE_ROUTE);
        trafficPlanner.setRandomSeed(seed == 0L ? 0x9E3779B97F4A7C15L : seed);
        trafficPlanner.resetAll();
        float modeSpeedBoost = trafficMode == TRAFFIC_MODE_FAST ? 1.18f : 1f;
        for (int i = 0; i < trafficCars.length; i++) {
            TrafficCar traffic = trafficCars[i];
            TrafficSpawnPlanner.Spawn spawn = spawns[i];
            traffic.reset();
            if (i >= limit) {
                traffic.active = false;
                continue;
            }
            traffic.x = traffic.previousX = spawn.x;
            traffic.z = traffic.previousZ = spawn.z;
            traffic.y = traffic.previousY = terrainHeight(spawn.x, spawn.z) + 1.075f;
            traffic.yaw = spawn.yaw;
            traffic.waypoint = spawn.waypoint;
            traffic.paintIndex = spawn.paintIndex;
            boolean isRacer = spawn.racer || (trafficMode == TRAFFIC_MODE_FAST && (i % 2 == 0));
            traffic.racer = isRacer;
            traffic.racing = false;
            if (i < 20) {
                TrafficPlanner.Vehicle planned = trafficPlanner.vehicles[i];
                trafficPlanner.configurePersonality(i, spawn.preferredLane,
                        spawn.driverStyle, spawn.speedFactor * modeSpeedBoost,
                        isRacer, spawn.paintIndex);
                planned.x = spawn.x;
                planned.z = spawn.z;
                planned.yaw = spawn.yaw;
                planned.targetLaneX = spawn.x;
                trafficPlanner.setInitialSpeed(i, spawn.initialSpeed * modeSpeedBoost);
                traffic.vx = planned.vx;
                traffic.vz = planned.vz;
                traffic.speedKmh = planned.speedKmh;
            } else {
                traffic.localSpeedFactor = spawn.speedFactor * modeSpeedBoost;
            }
        }
    }

    /** Spawns Track Day or Race Pace AI vehicles distributed cleanly around Nürburgring GP. */
    private void spawnCircuitTraffic(long seed) {
        int targetCount = activeTrafficTargetCount();
        for (TrafficCar traffic : trafficCars) traffic.active = false;
        if (targetCount <= 0) return;

        NurburgringGpTrack.query(car.x, car.z, simTrackQuery);
        float playerS = simTrackQuery.nearTrack ? simTrackQuery.s : 0f;
        float lapLen = NurburgringGpTrack.LAP_LENGTH;
        long rng = seed ^ 0x4A3C19F2E7B105D3L;
        boolean racePace = trafficMode == TRAFFIC_MODE_FAST;

        float spacing = (lapLen - 180f) / Math.max(1, targetCount);
        for (int i = 0; i < targetCount && i < trafficCars.length; i++) {
            rng = rng * 6364136223846793005L + 1442695040888963407L;
            float r0 = ((int) (rng >>> 40) & 0xFFFF) / 65535f;
            float r1 = ((int) (rng >>> 24) & 0xFFFF) / 65535f;
            float r2 = ((int) (rng >>> 8) & 0xFFFF) / 65535f;

            TrafficCar traffic = trafficCars[i];
            traffic.reset();
            float s = NurburgringGpTrack.wrapDistance(
                    playerS + 95f + i * spacing + (r0 - 0.5f) * Math.min(48f, spacing * 0.4f));
            float deltaToPlayer = Math.abs(s - playerS);
            if (deltaToPlayer > lapLen * 0.5f) deltaToPlayer = lapLen - deltaToPlayer;
            if (deltaToPlayer < 45f) s = NurburgringGpTrack.wrapDistance(playerS + 65f + i * 24f);

            float laneOff = (r1 - 0.5f) * 5.2f;
            float racingOff = NurburgringGpTrack.racingOffsetAtDistance(s);
            float halfW = NurburgringGpTrack.halfWidthAtDistance(s);
            float startOff = clamp(racingOff * 0.55f + laneOff * 0.45f, -(halfW - 2.1f), halfW - 2.1f);
            NurburgringGpTrack.sampleAlong(s, startOff, circuitSample);

            traffic.circuitS = s;
            traffic.circuitLaneOffset = startOff;
            traffic.circuitTargetLane = (r1 - 0.5f) * 3.8f;
            int typeRoll = Math.floorMod((int) (r2 * 100f) + i * 3, 10);
            int bodyType = racePace
                    ? (typeRoll < 7 ? 2 : 0)
                    : (typeRoll < 5 ? 2 : (typeRoll < 8 ? 0 : 1));
            traffic.vehicleTypeOverride = bodyType;
            traffic.paintIndex = Math.floorMod((int) (r0 * 15f) + i * 2, 15);
            float basePace = racePace
                    ? (0.94f + 0.16f * r2)
                    : (bodyType == 2 ? 0.84f + 0.14f * r2
                    : (bodyType == 0 ? 0.74f + 0.12f * r2 : 0.66f + 0.10f * r2));
            traffic.circuitPace = basePace;
            traffic.racer = racePace || bodyType == 2;
            traffic.racing = racePace;

            traffic.x = traffic.previousX = circuitSample[0];
            traffic.z = traffic.previousZ = circuitSample[1];
            traffic.y = traffic.previousY = circuitSample[2] + 1.075f;
            traffic.yaw = circuitSample[3];
            float initSpeed = circuitSample[4] * basePace * 0.85f;
            float fwdX = (float) Math.sin(traffic.yaw);
            float fwdZ = -(float) Math.cos(traffic.yaw);
            traffic.vx = fwdX * initSpeed;
            traffic.vz = fwdZ * initSpeed;
            traffic.speedKmh = initSpeed * 3.6f;
            traffic.active = true;
            traffic.invalidateRenderPrev();
        }
    }

    TrafficPlanner trafficPlanner() {
        return trafficPlanner;
    }

    /** Repairs damage in place without moving or stopping the vehicle. */
    public void repair() {
        car.bodyImpactCooldown = 0f;
        car.debrisImpactCooldown = 0f;
        car.tires.reset();
        car.brakes.reset();
        car.struts.repair();
        car.stabilityState.reset();
        car.stabilityControlActive = false;
        boolean engineWasDead = car.engineHealth < 0.07f;
        car.engineHealth = 1f;
        if (!car.ignitionOn) {
            car.engineRunning = false;
        } else if (engineWasDead) {
            car.engineRunning = true;
        }
        car.starterSeconds = 0f;
        car.engineTemperature = Math.min(car.engineTemperature, 90f);
        car.structuralHealth = 1f;
        car.steeringBias = 0f;
        car.glassDamage = car.hoodDamage = 0f;
        car.frontBumperDamage = car.rearBumperDamage = 0f;
        for (DetachedPart part : car.detachedParts) part.reset();
        car.roofDamage = car.leftDoorDamage = car.rightDoorDamage = 0f;
        car.trunkDamage = car.aeroDamage = 0f;
        car.fracturedBeamCount = 0;
        car.damageEvents.clear();
        for (int i = 0; i < 4; i++) {
            car.wheelDamage[i] = 0f;
            car.wheelAlignment[i] = 0f;
        }
        for (StructuralNode node : car.structuralNodes) node.reset();
        for (Beam beam : beams) {
            beam.restLength = beam.originalLength;
            beam.health = 1f;
        }
    }

    /** Input dt is subdivided into at most 120 Hz physics slices for stable suspension. */
    public void step(float dt, Controls controls) {
        if (!(dt > 0f) || Float.isNaN(dt)) return;
        dt = Math.min(dt, 0.05f);
        car.captureRenderPrev();
        for (TrafficCar traffic : trafficCars) {
            if (traffic.active) traffic.captureRenderPrev();
            else traffic.renderPrevValid = false;
        }
        for (RemotePlayer remote : remotePlayers) {
            if (remote.active) remote.captureRenderPrev();
            else remote.renderPrevValid = false;
        }
        weather.step(dt);
        int slices = Math.max(1, (int) Math.ceil(dt * 120f));
        float h = dt / slices;
        float steer = controls == null ? 0f : clamp(finite(controls.steer), -1f, 1f);
        float throttle = controls == null ? 0f : clamp(finite(controls.throttle), 0f, 1f);
        float brake = controls == null ? 0f : clamp(finite(controls.brake), 0f, 1f);
        float rawHandbrake = controls == null ? 0f : clamp(finite(controls.handbrake), 0f, 1f);
        float chassisSpeed = (float) Math.hypot(car.vx, car.vz);
        boolean handbrakePressed = rawHandbrake >= 0.5f;
        boolean handbrakeRising = handbrakePressed && !handbrakeWasPressed;
        if (!handbrakePressed) {
            handbrakeSuppressUntilRelease = false;
        } else if (handbrakeRising) {
            if (car.parkingBrakeLatched) {
                car.parkingBrakeLatched = false;
                handbrakeSuppressUntilRelease = true;
            } else if (chassisSpeed < 1.2f) {
                car.parkingBrakeLatched = true;
            }
        }
        handbrakeWasPressed = handbrakePressed;
        float handbrake = car.parkingBrakeLatched ? 1f
                : handbrakeSuppressUntilRelease ? 0f : rawHandbrake;
        for (int i = 0; i < slices; i++) integrate(h, steer, throttle, brake, handbrake);
        float fwdX = (float) Math.sin(car.yaw), fwdZ = -(float) Math.cos(car.yaw);
        car.speedKmh = (car.vx * fwdX + car.vz * fwdZ) * 3.6f;
    }

    private void integrate(float dt, float steerInput, float throttle, float brake, float handbrake) {
        simulationSeconds += dt;
        float previousCarX = car.x, previousCarY = car.y, previousCarZ = car.z;
        VehicleSpec spec = vehicleSpec();
        final float c = (float) Math.cos(car.yaw), s = (float) Math.sin(car.yaw);
        final float rightX = c, rightZ = s, fwdX = s, fwdZ = -c;
        float bodyRightSpeed = car.vx * rightX + car.vz * rightZ;
        float bodyFwdSpeed = car.vx * fwdX + car.vz * fwdZ;
        float speed = (float) Math.hypot(car.vx, car.vz);
        int ecuLevel = upgradeLevel(car.upgradeEcu);
        int gearboxLevel = upgradeLevel(car.upgradeTransmission);
        int brakeUpgrade = upgradeLevel(car.upgradeBrakes);
        car.shiftCooldown = Math.max(0f, car.shiftCooldown - dt);
        car.shiftWarningSeconds = Math.max(0f, car.shiftWarningSeconds - dt);

        if (car.manualGearbox) {
            if (pendingShift != 0 && car.shiftCooldown <= 0f) {
                int nextGear = GearboxModel.requestedGear(car.gear, pendingShift,
                        bodyFwdSpeed, spec.gearRatios, spec.finalDrive,
                        spec.redlineRpm + ecuLevel * 100f, WHEEL_RADIUS);
                pendingShift = 0;
                if (nextGear != car.gear) {
                    car.autoShift.lastShiftDown = nextGear < car.gear && nextGear > 0 && car.gear > 0;
                    car.shiftCooldown = GearboxModel.shiftSeconds(car.gear,
                            nextGear, gearboxLevel, spec.shiftTimeScale);
                    car.gear = nextGear;
                    car.shiftWarning = "";
                    car.shiftWarningSeconds = 0f;
                } else {
                    car.shiftWarning = "GEAR CHANGE BLOCKED";
                    car.shiftWarningSeconds = 1.4f;
                }
            }
        } else {
            boolean sportAuto = car.transmissionMode == GearboxModel.MODE_AUTO_SPORT;
            if (car.realisticAutoGearbox) {
                // Realistic PRND selector (gamepad/keyboard): brake NEVER auto-shifts into R;
                // use Shift Down (X/Q) for D->N->R and Shift Up (A/E) for R->N->D.
                if (pendingShift != 0 && car.shiftCooldown <= 0f) {
                    int dir = pendingShift;
                    pendingShift = 0;
                    if (dir == -1) {
                        if (car.gear > 0) {
                            car.gear = 0;
                            car.autoShift.lastShiftDown = false;
                            car.shiftCooldown = GearboxModel.autoShiftSeconds(1, 0, gearboxLevel,
                                    sportAuto, spec.shiftTimeScale);
                            car.shiftWarning = "";
                            car.shiftWarningSeconds = 0f;
                        } else if (car.gear == 0) {
                            if (Math.abs(bodyFwdSpeed) <= 0.9f) {
                                car.gear = -1;
                                car.autoShift.lastShiftDown = false;
                                car.shiftCooldown = GearboxModel.autoShiftSeconds(0, -1, gearboxLevel,
                                        sportAuto, spec.shiftTimeScale);
                                car.shiftWarning = "";
                                car.shiftWarningSeconds = 0f;
                            } else {
                                car.shiftWarning = "STOP TO ENGAGE REVERSE";
                                car.shiftWarningSeconds = 1.4f;
                            }
                        }
                    } else if (dir == 1) {
                        if (car.gear == -1) {
                            car.gear = 0;
                            car.autoShift.lastShiftDown = false;
                            car.shiftCooldown = GearboxModel.autoShiftSeconds(-1, 0, gearboxLevel,
                                    sportAuto, spec.shiftTimeScale);
                            car.shiftWarning = "";
                            car.shiftWarningSeconds = 0f;
                        } else if (car.gear == 0) {
                            if (bodyFwdSpeed >= -0.9f) {
                                car.gear = 1;
                                car.autoShift.lastShiftDown = false;
                                car.shiftCooldown = GearboxModel.autoShiftSeconds(0, 1, gearboxLevel,
                                        sportAuto, spec.shiftTimeScale);
                                car.shiftWarning = "";
                                car.shiftWarningSeconds = 0f;
                            } else {
                                car.shiftWarning = "STOP TO ENGAGE DRIVE";
                                car.shiftWarningSeconds = 1.4f;
                            }
                        }
                    }
                }
            } else {
                // Arcade automatic (touchscreen): brake acts as brake until a true full stop,
                // then engages Reverse; throttle at a full stop in Reverse returns to 1st.
                if (car.gear != -1 && brake > 0.18f && throttle < 0.08f
                        && Math.abs(bodyFwdSpeed) < 0.18f) {
                    car.gear = -1;
                    car.autoShift.lastShiftDown = false;
                    car.shiftCooldown = GearboxModel.autoShiftSeconds(1, -1, gearboxLevel,
                            sportAuto, spec.shiftTimeScale);
                } else if (car.gear == -1 && throttle > 0.12f && brake < 0.08f
                        && bodyFwdSpeed > -0.18f) {
                    car.gear = 1;
                    car.autoShift.lastShiftDown = false;
                    car.shiftCooldown = GearboxModel.autoShiftSeconds(-1, 1, gearboxLevel,
                            sportAuto, spec.shiftTimeScale);
                }
            }
            if (car.gear > 0) {
                float maxDrivenSlip = Math.max(Math.abs(car.powertrain.slipRatio[2]),
                        Math.abs(car.powertrain.slipRatio[3]));
                float lateralAccel = bodyFwdSpeed * car.yawRate;
                int nextGear = PowertrainModel.stepAutoShift(car.autoShift, dt,
                        car.gear, car.rpm, bodyFwdSpeed, throttle, brake,
                        lateralAccel, maxDrivenSlip,
                        spec.gearRatios, spec.finalDrive,
                        spec.upshiftRpm + ecuLevel * 85f, spec.downshiftRpm,
                        spec.redlineRpm + ecuLevel * 100f, WHEEL_RADIUS,
                        sportAuto, car.shiftCooldown <= 0f);
                if (nextGear != car.gear) {
                    car.shiftCooldown = GearboxModel.autoShiftSeconds(car.gear,
                            nextGear, gearboxLevel, sportAuto, spec.shiftTimeScale);
                    car.gear = nextGear;
                }
            }
        }
        float ratio = car.gear == -1 ? -spec.gearRatios[1]
                : spec.gearRatios[car.gear];

        boolean cranking = false;
        if (car.ignitionOn) {
            if (car.starterSeconds > 0f) {
                cranking = true;
                car.starterSeconds = Math.max(0f, car.starterSeconds - dt);
                if (car.starterSeconds <= 0f && car.engineHealth >= 0.07f) {
                    car.engineRunning = true;
                }
            } else if (car.engineHealth < 0.07f) {
                car.engineRunning = false;
            }
        } else {
            car.starterSeconds = 0f;
            car.engineRunning = false;
        }

        boolean lcAvailable = spec.launchControlRpm > 0f && car.engineRunning && car.gear == 1;
        boolean holdingLaunch = lcAvailable && brake > 0.35f && throttle > 0.55f
                && Math.abs(bodyFwdSpeed) < 0.55f && !car.parkingBrakeLatched;
        if (holdingLaunch) {
            car.launchControlActive = true;
            car.launchControlAssistSeconds = 1.25f;
        } else {
            car.launchControlActive = false;
            if (throttle > 0.55f && car.gear == 1 && car.launchControlAssistSeconds > 0f) {
                car.launchControlAssistSeconds = Math.max(0f, car.launchControlAssistSeconds - dt);
            } else {
                car.launchControlAssistSeconds = 0f;
            }
        }

        int turboLevel = upgradeLevel(car.upgradeTurbo);
        int effectiveTurbo = effectiveTurboLevel(car.vehicleType, car.upgradeTurbo);
        float spoolTarget = (effectiveTurbo > 0 && car.engineRunning ? throttle : 0f)
                * smoothstep(1700f, 4200f, car.rpm)
                * car.engineHealth;
        if (car.launchControlActive && effectiveTurbo > 0) {
            spoolTarget = Math.max(spoolTarget, 0.85f * throttle * car.engineHealth);
        }
        float spoolRate = spoolTarget > car.turboSpool ? 2.0f + effectiveTurbo * 0.20f : 5.0f;
        car.turboSpool = clamp(car.turboSpool + (spoolTarget - car.turboSpool)
                * Math.min(1f, dt * spoolRate), 0f, 1f);
        stepExhaustAfterfire(dt, car.engineRunning ? throttle : 0f,
                spec.redlineRpm + ecuLevel * 100f);

        int coolingLevel = upgradeLevel(car.upgradeCooling);
        car.engineTemperature = EngineThermalModel.step(car.engineTemperature,
                car.rpm, car.engineRunning ? throttle : 0f, car.turboSpool, speed,
                weather.temperatureC(), coolingLevel, car.frontBumperDamage, car.hoodDamage, dt);
        if (car.engineTemperature > 138f) {
            car.engineHealth = clamp(car.engineHealth
                    - (car.engineTemperature - 138f) * 0.0002f * dt, 0f, 1f);
        }

        RoadNetwork.sampleSurface(car.x, car.z, car.y, wheelSurface);
        float weatherControlGrip = weather.gripMultiplier(wheelSurface.asphaltBlend,
                wheelSurface.gravelBlend, speed, car.upgradeTires);
        float compoundSurfaceScale = TireModel.surfaceGripScale(car.upgradeTires,
                wheelSurface.asphaltBlend, wheelSurface.gravelBlend);
        float roadControlGrip = wheelSurface.dryGrip * spec.tireGrip
                * weatherControlGrip * compoundSurfaceScale;
        float tireControlGrip = 0f;
        boolean missingWheel = false;
        for (int i = 0; i < 4; i++) {
            if (!car.detachedParts[i + 2].active)
                tireControlGrip += TireModel.gripMultiplier(car.tires, i,
                        car.upgradeTires) * (1f - .67f * car.wheelDamage[i]);
            else missingWheel = true;
        }
        roadControlGrip *= tireControlGrip * .25f;
        int steeringLevel = upgradeLevel(car.upgradeSteering);
        float maxSteerRad = (float) Math.toRadians(clamp(finite(car.maxSteerAngleDeg),
                VehicleSetup.MIN_STEER_ANGLE_DEG, VehicleSetup.MAX_STEER_ANGLE_DEG));
        float parkingSteerLimit = maxSteerRad * spec.steer
                * (1f + 0.03f * steeringLevel);
        // Bound road-wheel lock cleanly with speed using a stable reference grip
        // (avoiding sudden curb/puddle steering yanks) plus realistic tire slip-angle
        // allowance so braking into a turn does not violently balloon the wheel angle.
        float lateralGripFraction = missingWheel ? .72f : .84f;
        float refSteerGrip = 1.07f * spec.tireGrip * (0.65f + 0.35f * weatherControlGrip);
        float kinematicSteerLimit = (float) Math.atan(2.93f * 9.81f
                * Math.max(.25f, refSteerGrip) * lateralGripFraction
                / Math.max(1f, speed * speed));
        float slipAllowance = 0.021f * smoothstep(8f, 24f, speed)
                / (1f + speed * 0.018f);
        float gripSteerLimit = Math.min(parkingSteerLimit,
                kinematicSteerLimit + slipAllowance);
        float speedSensitivity = clamp(finite(car.speedSensitiveSteering), 0f, 1f);
        float speedAdjustedLimit;
        if (speedSensitivity <= 0.001f || gripSteerLimit >= parkingSteerLimit) {
            speedAdjustedLimit = parkingSteerLimit;
        } else if (speedSensitivity >= 0.999f) {
            speedAdjustedLimit = gripSteerLimit;
        } else {
            float limitRatio = clamp(gripSteerLimit / Math.max(0.001f, parkingSteerLimit), 0f, 1f);
            speedAdjustedLimit = parkingSteerLimit
                    * (float) Math.pow(limitRatio, speedSensitivity);
        }
        float bodySideslip = speed > 2.5f
                ? (float) Math.atan2(bodyRightSpeed, Math.max(2f, Math.abs(bodyFwdSpeed)))
                : 0f;
        float absSideslip = Math.abs(bodySideslip);
        float counterBlend = steerInput * bodySideslip > 0.01f
                ? smoothstep(.09f, .26f, absSideslip) : 0f;
        float driftAllowance = smoothstep(.12f, .65f, handbrake);
        float rawSteerLimit = Math.min(parkingSteerLimit,
                speedAdjustedLimit + driftAllowance * parkingSteerLimit * .65f);
        if (counterBlend > 0f) {
            // Smoothly unlock extra front-wheel lock when counter-steering into a real slide
            // so the front tires can point past the drift angle without any snap during normal turns.
            float counterSteerCap = 0.72f * spec.steer * (1f + 0.03f * steeringLevel);
            float counterTargetLimit = Math.min(counterSteerCap,
                    Math.max(rawSteerLimit, absSideslip + 0.13f));
            rawSteerLimit += (counterTargetLimit - rawSteerLimit) * counterBlend;
        }
        if (car.smoothedSteerLimit <= 0.001f || counterBlend > 0.15f) {
            car.smoothedSteerLimit = rawSteerLimit;
        } else {
            // When braking or decelerating off-throttle while already steering,
            // open up speed-sensitive lock gradually instead of over-cranking the
            // front wheels past peak slip angle as speed falls.
            boolean openingInTurn = Math.abs(steerInput) > 0.02f
                    && rawSteerLimit > car.smoothedSteerLimit;
            boolean brakingInTurn = brake > 0.10f && openingInTurn;
            boolean coastingInTurn = throttle < 0.08f && speed > 5.5f && openingInTurn;
            float limitRate = brakingInTurn ? 1.35f : coastingInTurn ? 2.40f : 9.0f;
            car.smoothedSteerLimit += (rawSteerLimit - car.smoothedSteerLimit)
                    * Math.min(1f, dt * limitRate);
        }
        float steerLimit = car.smoothedSteerLimit;
        float steerTarget = clamp(steerInput * steerLimit + car.steeringBias,
                -steerLimit, steerLimit);
        // Natural caster / pneumatic-trail self-alignment: when the driver eases off
        // the stick during a slide at speed, the front wheels naturally align partially
        // with the velocity vector instead of lingering into a tank-slapper.
        if (speed > 8f && absSideslip > 0.025f && handbrake < 0.2f) {
            float releaseWeight = clamp(1f - Math.abs(steerInput) * 1.4f, 0f, 1f);
            float casterAssist = clamp(bodySideslip * 0.42f, -steerLimit, steerLimit)
                    * smoothstep(8f, 20f, speed) * releaseWeight;
            steerTarget = clamp(steerTarget + casterAssist, -steerLimit, steerLimit);
        }
        // Asymmetric steering rate: turning further into a corner at high speed is
        // calm and progressive, while unwinding toward center or reversing through
        // zero is fast so the wheel never lags behind into an opposite-way snap.
        boolean unwinding = Math.abs(steerTarget) < Math.abs(car.steerAngle) - 0.002f
                || (steerTarget * car.steerAngle < -0.0001f);
        float baseTurnRate = 5.2f / (1f + speed * 0.016f);
        float steerResponse = ((unwinding ? 12.5f : baseTurnRate) + 5.5f * counterBlend)
                * (1f + 0.10f * steeringLevel);
        car.steerAngle += (steerTarget - car.steerAngle)
                * Math.min(1f, dt * steerResponse);
        car.visualSteerAngle = car.steerAngle;
        StabilityControlModel.step(car.stabilityState, dt,
                car.stabilityControlEnabled, bodyFwdSpeed, bodyRightSpeed,
                car.steerAngle, car.yawRate, roadControlGrip, handbrake,
                throttle, car.wheelLoad);

        float engineTorque = torqueCurve(car.rpm, spec, ecuLevel)
                * (0.13f + 0.87f * car.engineHealth)
                * (1f + 0.10f * upgradeLevel(car.upgradeEngine))
                * (1f + 0.08f * turboLevel * car.turboSpool)
                * car.stabilityState.engineTorqueScale;
        engineTorque *= clamp(1f - Math.max(0f, car.engineTemperature - 115f) * .010f,
                .55f, 1f);
        if (car.engineHealth < 0.07f || !car.engineRunning) engineTorque = 0f;
        boolean automaticReverse = car.gear == -1 && !car.manualGearbox && !car.realisticAutoGearbox;
        float driveInput = car.engineRunning ? (automaticReverse ? brake : throttle) : 0f;
        car.engineTorqueNm = engineTorque * driveInput;
        float efficiency = .87f * (1f + .02f * gearboxLevel);
        float launchHoldRpm = car.launchControlActive
                ? (spec.launchControlRpm + 65f * (float) Math.sin(simulationSeconds * 55f))
                : 0f;
        float axleTorque = PowertrainModel.stepEngine(car.powertrain, dt, driveInput,
                engineTorque, car.engineHealth, spec.redlineRpm + ecuLevel * 100f,
                ratio, spec.finalDrive, efficiency, bodyFwdSpeed,
                .36f + (spec.mass - 1540f) * .00018f, car.shiftCooldown > 0f,
                car.shiftCooldown > 0f && car.autoShift.lastShiftDown,
                launchHoldRpm,
                car.ignitionOn && (car.engineRunning || cranking), cranking);
        car.rpm = PowertrainModel.engineRpm(car.powertrain);
        car.brakeLight = (brake > .08f && !automaticReverse)
                || (handbrake > .2f && !car.parkingBrakeLatched)
                || car.stabilityState.intervening;

        // Differential capacity uses the same yaw-rotated wheel footprints as
        // the tire solver below; fixed world offsets invent a split surface
        // whenever the car is sideways near a shoulder.
        float rlLx = wheelLocalX(car, 2), rrLx = wheelLocalX(car, 3);
        float rearLeftX = car.x + c * rlLx - s * WHEEL_Z[2];
        float rearLeftZ = car.z + s * rlLx + c * WHEEL_Z[2];
        float rearRightX = car.x + c * rrLx - s * WHEEL_Z[3];
        float rearRightZ = car.z + s * rrLx + c * WHEEL_Z[3];
        float leftCapacity = car.detachedParts[4].active ? 0f : Math.max(100f, car.wheelLoad[2]
                * (1f - car.wheelDamage[2]) * surfaceGrip(rearLeftX, rearLeftZ, car.y));
        float rightCapacity = car.detachedParts[5].active ? 0f : Math.max(100f, car.wheelLoad[3]
                * (1f - car.wheelDamage[3]) * surfaceGrip(rearRightX, rearRightZ, car.y));
        int diffLevel = upgradeLevel(car.upgradeDifferential);
        float lsdLock = clamp(finite(car.lsdLock), 0f, 1f);
        float differentialBias = clamp((rightCapacity - leftCapacity)
                / Math.max(1f, leftCapacity + rightCapacity) * .35f
                * (diffLevel / 5f) * (0.25f + 0.75f * lsdLock), -.30f, .30f);
        // Speed-sensing limited-slip differential transfers torque from a spinning
        // inside rear wheel to the loaded outside rear wheel (conserving axle torque).
        float lsdTorque = 0f;
        if (lsdLock > 0.005f && !car.detachedParts[4].active && !car.detachedParts[5].active) {
            float wheelSpeedDiff = car.powertrain.wheelRadians[2]
                    - car.powertrain.wheelRadians[3];
            float lockScale = lsdLock / 0.40f;
            float baseLock = VehicleCatalog.styleOf(car.vehicleType) == VehicleCatalog.STYLE_COUPE ? 22f : 10f;
            float lockCoeff = (baseLock + 14f * diffLevel) * lockScale
                    * (0.45f + 0.85f * driveInput);
            float maxFrac = clamp((0.28f + 0.08f * diffLevel) * (0.35f + 0.65f * lockScale),
                    0.10f, 0.90f);
            float maxLsdTorque = Math.max(180f * lockScale,
                    Math.abs(axleTorque) * maxFrac);
            lsdTorque = clamp(wheelSpeedDiff * lockCoeff,
                    -maxLsdTorque, maxLsdTorque);
        }

        VehicleAerodynamics.sampleWind(car.x, car.z, simulationSeconds, wind);
        VehicleAerodynamics.evaluate(car.vehicleType, car.yaw,
                car.vx, car.vy, car.vz,
                wind.x * DEFAULT_WIND_EXPOSURE * weather.windStrengthMultiplier(),
                wind.z * DEFAULT_WIND_EXPOSURE * weather.windStrengthMultiplier(),
                car.y - RoadNetwork.drivingSurfaceHeight(car.x, car.z, car.y),
                car.upgradeAero, car.aeroDamage,
                car.leftDoorDamage, car.rightDoorDamage, aeroLoads);
        float forceX = aeroLoads.forceX - 6f * car.vx;
        float forceZ = aeroLoads.forceZ - 6f * car.vz;
        float forceY = -spec.mass * GRAVITY + aeroLoads.forceY;
        float yawTorque = aeroLoads.yawTorque
                - car.yawRate * (240f + speed * 8f + Math.abs(car.yawRate) * speed * 42f);
        float pitchTorque = aeroLoads.pitchTorque - car.pitchRate * 250f;
        float rollTorque = aeroLoads.rollTorque - car.rollRate * 260f;
        syncStrutRideHeight(car);
        int rollStyle = VehicleCatalog.styleOf(car.vehicleType);
        float avgRideM = (car.struts.rideHeightOffsetM[0] + car.struts.rideHeightOffsetM[2]) * 0.5f;
        float rollArm = clamp((rollStyle == VehicleCatalog.STYLE_COUPE ? 0.33f
                : rollStyle == VehicleCatalog.STYLE_UTILITY ? 0.48f : 0.39f) + avgRideM * 0.50f,
                0.22f, 0.60f);
        // Vehicle-specific pitch CG / anti-dive moment arm (low-slung supercars and coupes
        // transfer far less longitudinal weight off the rear axle than tall SUVs).
        float basePitchArm = car.vehicleType == 5 ? 0.40f
                : car.vehicleType == 2 ? 0.44f
                : car.vehicleType == 4 ? 0.46f
                : rollStyle == VehicleCatalog.STYLE_UTILITY ? 0.58f : 0.49f;
        float pitchArm = clamp(basePitchArm + avgRideM * 0.55f, 0.31f, 0.66f);

        float cosRoll = (float) Math.cos(car.roll), sinRoll = (float) Math.sin(car.roll);
        float cosPitch = (float) Math.cos(car.pitch), sinPitch = (float) Math.sin(car.pitch);

        // Solve all four contact samples together so the anti-roll bars can
        // transfer load across each axle before tire forces are calculated.
        for (int i = 0; i < 4; i++) {
            float damage = car.wheelDamage[i];
            float baseLx = wheelLocalX(car, i);
            float lx = baseLx - Math.signum(baseLx) * damage * .08f;
            float lz = WHEEL_Z[i] + (i < 2 ? 1f : -1f) * damage * .10f;
            float ly = -.25f;
            float rolledX = lx * cosRoll - ly * sinRoll;
            float rolledY = lx * sinRoll + ly * cosRoll;
            float pitchedY = rolledY * cosPitch - lz * sinPitch;
            float pitchedZ = rolledY * sinPitch + lz * cosPitch;
            float wx = car.x + c * rolledX - s * pitchedZ;
            float wz = car.z + s * rolledX + c * pitchedZ;
            float ground = RoadNetwork.drivingSurfaceHeight(wx, wz, car.y, simTrackQuery);
            wheelContactX[i] = wx;
            wheelContactZ[i] = wz;
            wheelHubClearance[i] = car.y + pitchedY - ground - .395f;
            car.struts.strutLengthM[i] = car.y + pitchedY - ground - WHEEL_RADIUS;
            car.struts.mountVerticalSpeedMps[i] = car.vy
                    + (lx * cosRoll - ly * sinRoll) * cosPitch * car.rollRate
                    - (rolledY * sinPitch + lz * cosPitch) * car.pitchRate;
            car.struts.roadHeightM[i] = ground;
            car.struts.wheelDamage[i] = damage;
            if (car.detachedParts[i + 2].active)
                car.struts.strutLengthM[i] = SuspensionModel.MAX_LENGTH_M;
        }
        float arbBalance = clamp(finite(car.arbBalance), -0.30f, 0.30f);
        float brakeBias = clamp(finite(car.brakeBiasFront), 0.55f, 0.85f);
        float brakeForceScale = clamp(finite(car.brakeForce), 0.50f, 1.30f);
        float brakeMassScale = clamp(0.25f + 0.75f * (spec.mass / 1540f), 0.74f, 1.40f);
        float axleBrakeRefNm = 3000f * brakeMassScale * brakeForceScale;
        int escWheel = car.stabilityState.intervening ? car.stabilityState.selectedWheel : -1;
        float escOversteerPull = (escWheel == 0 || escWheel == 1)
                ? clamp(car.stabilityState.brakeCommandNm[escWheel] / 880f, 0f, 1f) : 0f;
        SuspensionModel.step(car.struts, dt, spec.mass, spec.spring,
                spec.damper, car.upgradeSuspension, arbBalance);

        // Apply true surface-normal slope & corner banking gravity force from the 4 wheel heights.
        // Zero on flat roads; produces realistic hill climb load, downhill braking pull, and banked corner hold.
        float groundedNormalSum = 0f;
        for (int i = 0; i < 4; i++) {
            if (!car.detachedParts[i + 2].active && car.struts.normalForceN[i] > 0f) {
                groundedNormalSum += car.struts.normalForceN[i];
            }
        }
        if (groundedNormalSum > 100f) {
            float frontH = 0.5f * (car.struts.roadHeightM[0] + car.struts.roadHeightM[1]);
            float rearH = 0.5f * (car.struts.roadHeightM[2] + car.struts.roadHeightM[3]);
            float rightH = 0.5f * (car.struts.roadHeightM[1] + car.struts.roadHeightM[3]);
            float leftH = 0.5f * (car.struts.roadHeightM[0] + car.struts.roadHeightM[2]);
            float trackSpan = Math.max(0.8f, ((wheelLocalX(car, 1) - wheelLocalX(car, 0))
                    + (wheelLocalX(car, 3) - wheelLocalX(car, 2))) * 0.5f);
            float slopeFwd = clamp((frontH - rearH) / 2.93f, -0.35f, 0.35f);
            float slopeRight = clamp((rightH - leftH) / trackSpan, -0.35f, 0.35f);
            if (Math.abs(slopeFwd) > 0.002f || Math.abs(slopeRight) > 0.002f) {
                float slopeFwdForce = -groundedNormalSum * slopeFwd;
                float slopeRightForce = -groundedNormalSum * slopeRight;
                forceX += slopeFwdForce * fwdX + slopeRightForce * rightX;
                forceZ += slopeFwdForce * fwdZ + slopeRightForce * rightZ;
            }
        }

        float kerbPeak = 0f;
        int wheelsOnTrackOrKerb = 0;
        for (int i = 0; i < 4; i++) {
            float damage = car.wheelDamage[i];
            float baseLx = wheelLocalX(car, i);
            float lx = baseLx - Math.signum(baseLx) * damage * .08f;
            float lz = WHEEL_Z[i] + (i < 2 ? 1f : -1f) * damage * .10f;
            float wx = wheelContactX[i];
            float wz = wheelContactZ[i];
            car.suspension[i] = car.struts.compression[i];
            float normal = car.struts.normalForceN[i];
            car.wheelLoad[i] = normal;

            if (car.detachedParts[i + 2].active) {
                car.suspension[i] = 0f;
                car.wheelLoad[i] = car.tireSlip[i] = 0f;
                car.struts.normalForceN[i] = 0f;
                // The exposed hub and collapsed corner scrape as they approach
                // the road. Their asymmetric drag yaws the car toward the loss.
                float proximity = clamp((.58f - wheelHubClearance[i]) / .40f, 0f, 1f);
                float bodyClearance = car.y - RoadNetwork.drivingSurfaceHeight(
                        car.x, car.z, car.y);
                float nearGround = clamp((1.7f - bodyClearance) / .7f, 0f, 1f);
                // With the tire gone the steel hub reaches the road before
                // the belly pan. Its vertical reaction settles this corner
                // lower and produces the missing-wheel body roll and pitch.
                float hubNormal = clamp((.02f - wheelHubClearance[i]) * 65000f
                        - car.struts.mountVerticalSpeedMps[i] * 6500f,
                        0f, 20000f);
                forceY += hubNormal;
                pitchTorque += -lz * hubNormal;
                rollTorque += lx * hubNormal;
                float scrapeLoad = (4700f + 4500f * proximity) * nearGround;
                float scrapeForward = clamp(-bodyFwdSpeed * 620f,
                        -scrapeLoad * .75f, scrapeLoad * .75f);
                float scrapeRight = clamp(-bodyRightSpeed * 950f,
                        -scrapeLoad * .9f, scrapeLoad * .9f);
                forceX += scrapeRight * rightX + scrapeForward * fwdX;
                forceZ += scrapeRight * rightZ + scrapeForward * fwdZ;
                yawTorque += -lz * scrapeRight - lx * scrapeForward;
                PowertrainModel.stepWheel(car.powertrain, i, dt, bodyFwdSpeed,
                        0f, 0f, 0f, 0f, false);
                continue;
            }

            if (normal > 0f) {
                forceY += normal;
                pitchTorque += -lz * normal;
                rollTorque += lx * normal;

                float vr = bodyRightSpeed - car.yawRate * lz;
                float vf = bodyFwdSpeed - car.yawRate * lx;
                float wheelSteer = i < 2 ? car.steerAngle + car.wheelAlignment[i]
                        : car.wheelAlignment[i] * .65f;
                float steerS = (float) Math.sin(wheelSteer), steerC = (float) Math.cos(wheelSteer);
                float longitudinalSpeed = vf * steerC + vr * steerS;
                float lateralSpeed = vr * steerC - vf * steerS;
                RoadNetwork.sampleSurface(wx, wz, car.y, wheelSurface);
                if (wheelSurface.onKerb) kerbPeak = Math.max(kerbPeak, wheelSurface.kerbRipple);
                if (wheelSurface.asphaltBlend >= 0.7f || wheelSurface.onKerb) wheelsOnTrackOrKerb++;
                float roadGrip = wheelSurface.dryGrip;
                float grip = roadGrip * spec.tireGrip
                        * TireModel.gripMultiplier(car.tires, i, car.upgradeTires)
                        * TireModel.surfaceGripScale(car.upgradeTires,
                                wheelSurface.asphaltBlend, wheelSurface.gravelBlend)
                        * weather.gripMultiplier(wheelSurface.asphaltBlend,
                                wheelSurface.gravelBlend,
                                Math.abs(longitudinalSpeed), car.upgradeTires)
                        * (1f - 0.67f * damage);
                if (i >= 2) grip *= 1f - 0.18f * handbrake * smoothstep(1.5f, 5.0f, speed);
                float maxTireForce = normal * grip;
                float wheelDriveTorque = i == 2 ? axleTorque * (.5f - differentialBias) - lsdTorque
                        : i == 3 ? axleTorque * (.5f + differentialBias) + lsdTorque : 0f;
                float brakingInput = automaticReverse ? throttle : brake;
                // Progressive pedal curve gives fine trail-braking modulation in the
                // first two-thirds of trigger travel while reaching 100% at full press.
                float progressiveBrake = brakingInput > 0f
                        ? brakingInput * (0.38f + 0.62f * (float) Math.pow(brakingInput, 0.70))
                        : 0f;
                // Tunable front/rear hydraulic brake proportioning (stock 75% front / 25% rear)
                // and brake force multiplier, scaled by vehicle mass so lightweight cars don't
                // apply 3G instant lockup torque. When ESC arrests oversteer while the driver is
                // already braking hard, relieve pressure on the opposite inside front & rear wheels
                // so the outside front wheel retains genuine yaw-restoring authority.
                float brakeBaseNm = i < 2 ? axleBrakeRefNm * brakeBias : axleBrakeRefNm * (1f - brakeBias);
                float escDriverRelief = 1f;
                if (escOversteerPull > 0.02f && progressiveBrake > 0.12f) {
                    if (i == (1 - escWheel)) {
                        escDriverRelief = 1f - 0.68f * escOversteerPull;
                    } else if (i >= 2) {
                        escDriverRelief = 1f - 0.45f * escOversteerPull;
                    }
                }
                float hydraulicCommand = progressiveBrake * brakeBaseNm
                        * spec.brake * (1f + 0.12f * brakeUpgrade) * escDriverRelief
                        + car.stabilityState.brakeCommandNm[i];
                float parkingCommand = i >= 2
                        ? handbrake * (car.parkingBrakeLatched && speed < 2f
                        ? 3400f * spec.brake
                        : 3200f * spec.brake * (1f + 0.08f * brakeUpgrade)) : 0f;
                float wheelRadiansBefore = car.powertrain.wheelRadians[i];
                float brakingTorque = BrakeModel.stepWheel(car.brakes, i, dt,
                        hydraulicCommand, parkingCommand,
                        longitudinalSpeed, weather.rainIntensity(), brakeUpgrade);

                // BeamNG-style radial Pacejka lateral curve: compound sidewall stiffness
                // scales turn-in sharpness, peaking around 6-8 deg slip angle with
                // progressive post-peak falloff so understeer and drifts are readable.
                float slipDenom = Math.max(2.0f, Math.abs(longitudinalSpeed));
                float slipAngle = (float) Math.atan2(lateralSpeed, slipDenom);
                float absSlipAngle = Math.abs(slipAngle);
                float compoundStiff = TireModel.corneringStiffnessScale(car.upgradeTires);
                float lowSpeedFrontBite = 1f - smoothstep(16f, 26f, speed);
                float pacejkaB = (i < 2 ? (15.2f + 1.0f * lowSpeedFrontBite) : 17.2f) * compoundStiff;
                float pacejkaC = i < 2 ? 1.38f : 1.42f;
                float pacejkaE = TireModel.pacejkaCurvatureE(car.upgradeTires) + (i < 2 ? -0.14f : 0.02f);
                float bx = pacejkaB * absSlipAngle;
                float latNorm = (float) Math.sin(pacejkaC
                        * Math.atan(bx - pacejkaE * (bx - Math.atan(bx))));
                // Tire load sensitivity: heavily loaded tires lose a small fraction of
                // peak lateral mu while lighter tires retain higher mu.
                float refWheelLoad = spec.mass * GRAVITY * 0.25f;
                float loadRatio = normal / Math.max(500f, refWheelLoad);
                float lateralLoadSensitivity = clamp(1f - 0.14f * (loadRatio - 1f), 0.77f, 1.11f);
                float arbDelta = arbBalance - 0.10f;
                float lowSpeedCapBonus = (rollStyle == VehicleCatalog.STYLE_COUPE || car.vehicleType == 4
                        ? 0.055f
                        : rollStyle == VehicleCatalog.STYLE_UTILITY ? 0.035f : 0.045f) * lowSpeedFrontBite;
                float baseAxleCap = i < 2
                        ? (0.905f + lowSpeedCapBonus) - arbDelta * 0.12f
                        : 0.99f + arbDelta * 0.10f;
                float axleLatCap = clamp(baseAxleCap, 0.82f, 1.02f) * lateralLoadSensitivity;
                float lowSpeedLatFade = Math.min(1f, Math.abs(lateralSpeed) / 0.14f);
                float desiredLateralForce = -Math.signum(lateralSpeed)
                        * maxTireForce * axleLatCap * latNorm * lowSpeedLatFade;
                float handbrakeLatScale = (i >= 2 && handbrake > 0.05f)
                        ? 1f - 0.58f * handbrake * smoothstep(1.5f, 5.0f, speed) : 1f;
                float maxLateralCap = maxTireForce * Math.min(0.98f, axleLatCap) * handbrakeLatScale;

                PowertrainModel.stepWheelCombined(car.powertrain,
                        i, dt, longitudinalSpeed, lateralSpeed, maxTireForce,
                        desiredLateralForce, maxLateralCap,
                        wheelDriveTorque, brakingTorque,
                        car.absEnabled && handbrake < .2f, combinedWheelForces);
                float longitudinalForce = combinedWheelForces[0];
                float lateralForce = combinedWheelForces[1];
                BrakeModel.finishWheel(car.brakes, i, dt,
                        brakingTorque * car.powertrain.absPressure[i],
                        wheelRadiansBefore, car.powertrain.wheelRadians[i], brakeUpgrade);
                float wheelWetness = wheelSurface.asphaltBlend * weather.asphaltWetness()
                        + wheelSurface.gravelBlend * weather.wetness(RoadNetwork.SURFACE_GRAVEL)
                        + wheelSurface.grassBlend * weather.wetness(RoadNetwork.SURFACE_GRASS);
                TireModel.step(car.tires, i, dt, normal, longitudinalSpeed,
                        lateralSpeed, car.powertrain.wheelRadians[i] * WHEEL_RADIUS,
                        roadGrip, car.upgradeTires, wheelWetness);
                float rollingResistance = TireModel.rollingResistanceN(car.tires,
                        i, normal, longitudinalSpeed, roadGrip)
                        * TireModel.rollingResistanceScale(car.upgradeTires)
                        * (wheelSurface.asphaltBlend * weather.rollingResistanceMultiplier(
                                RoadNetwork.SURFACE_ASPHALT)
                        + wheelSurface.gravelBlend * weather.rollingResistanceMultiplier(
                                RoadNetwork.SURFACE_GRAVEL)
                        + wheelSurface.grassBlend * weather.rollingResistanceMultiplier(
                                RoadNetwork.SURFACE_GRASS));
                if (wheelSurface.inGravelTrap && Math.abs(longitudinalSpeed) > 0.4f) {
                    float absLong = Math.abs(longitudinalSpeed);
                    float trapDrag = 0.06f + 0.18f * smoothstep(2.5f, 14f, absLong)
                            + 0.012f * absLong;
                    rollingResistance -= Math.signum(longitudinalSpeed) * normal * trapDrag;
                }
                float remainingLongitudinalGrip = (float) Math.sqrt(Math.max(0f,
                        maxTireForce * maxTireForce - lateralForce * lateralForce));
                if (car.parkingBrakeLatched && i >= 2 && Math.abs(longitudinalSpeed) < 1.5f) {
                    float parkHold = clamp(-longitudinalSpeed * 18000f,
                            -remainingLongitudinalGrip, remainingLongitudinalGrip);
                    longitudinalForce = clamp(longitudinalForce + parkHold,
                            -remainingLongitudinalGrip, remainingLongitudinalGrip);
                }
                longitudinalForce = clamp(longitudinalForce + rollingResistance,
                        -remainingLongitudinalGrip, remainingLongitudinalGrip);
                float loadVisibility = smoothstep(180f, 1200f, normal);
                float lateralSlipVisual = smoothstep(0.10f, 0.36f, absSlipAngle) * 0.72f
                        * smoothstep(1.2f, 4.5f, speed);
                float longSlipVisual = Math.abs(car.powertrain.slipRatio[i]) * 0.55f;
                float handbrakeSlipVisual = i >= 2
                        ? handbrake * 0.25f * smoothstep(1.5f, 5.0f, speed) : 0f;
                car.tireSlip[i] = clamp((lateralSlipVisual + longSlipVisual + handbrakeSlipVisual)
                        * loadVisibility, 0f, 1f);
                float rightForce = longitudinalForce * steerS + lateralForce * steerC;
                float fwdForce = longitudinalForce * steerC - lateralForce * steerS;
                forceX += rightForce * rightX + fwdForce * fwdX;
                forceZ += rightForce * rightZ + fwdForce * fwdZ;
                yawTorque += -lz * rightForce - lx * fwdForce;
                // The tire force acts below the center of mass. Positive
                // rightward force in a right turn lifts the right side and
                // lowers the outside (left) side of the body.
                rollTorque += rightForce * rollArm;
                pitchTorque += fwdForce * pitchArm;
            } else {
                float wheelDriveTorque = i == 2 ? axleTorque * (.5f - differentialBias) - lsdTorque
                        : i == 3 ? axleTorque * (.5f + differentialBias) + lsdTorque : 0f;
                float brakingInput = automaticReverse ? throttle : brake;
                float progressiveBrake = brakingInput > 0f
                        ? brakingInput * (0.38f + 0.62f * (float) Math.pow(brakingInput, 0.70))
                        : 0f;
                float brakeBaseNm = i < 2 ? axleBrakeRefNm * brakeBias : axleBrakeRefNm * (1f - brakeBias);
                float hydraulicCommand = progressiveBrake * brakeBaseNm
                        * spec.brake * (1f + .12f * brakeUpgrade)
                        + car.stabilityState.brakeCommandNm[i];
                float parkingCommand = i >= 2 ? handbrake * 2150f : 0f;
                float wheelRadiansBefore = car.powertrain.wheelRadians[i];
                float brakingTorque = BrakeModel.stepWheel(car.brakes, i, dt,
                        hydraulicCommand, parkingCommand,
                        bodyFwdSpeed, weather.rainIntensity(), brakeUpgrade);
                PowertrainModel.stepWheel(car.powertrain, i, dt, bodyFwdSpeed,
                        0f, 0f, wheelDriveTorque, brakingTorque, false);
                BrakeModel.finishWheel(car.brakes, i, dt,
                        brakingTorque * car.powertrain.absPressure[i],
                        wheelRadiansBefore, car.powertrain.wheelRadians[i], brakeUpgrade);
                TireModel.step(car.tires, i, dt, 0f, bodyFwdSpeed, bodyRightSpeed,
                        car.powertrain.wheelRadians[i] * WHEEL_RADIUS,
                        surfaceGrip(wx, wz, car.y), car.upgradeTires);
                car.tireSlip[i] = 0f;
            }
            car.wheelSpin[i] += car.powertrain.wheelRadians[i] * dt;
        }
        float targetKerbRumble = kerbPeak * smoothstep(2.0f, 12.0f, speed);
        car.kerbRumble += (targetKerbRumble - car.kerbRumble) * Math.min(1f, dt * 18f);
        BrakeModel.finishStep(car.brakes, dt, bodyFwdSpeed,
                weather.rainIntensity(), brakeUpgrade);
        PowertrainModel.finishWheelStep(car.powertrain, dt, driveInput,
                car.tractionControlEnabled);
        boolean absModulating = false;
        if (car.absEnabled) {
            for (int i = 0; i < 4; i++) {
                if (car.powertrain.absPressure[i] < 0.94f) {
                    absModulating = true;
                    break;
                }
            }
        }
        car.absActive = absModulating;
        car.tractionControlActive = car.tractionControlEnabled
                && car.powertrain.tractionCut > 0.04f;
        car.stabilityControlActive = car.stabilityControlEnabled
                && car.stabilityState.intervening;

        car.vx += forceX / spec.mass * dt;
        car.vy += forceY / spec.mass * dt;
        car.vz += forceZ / spec.mass * dt;
        car.yawRate += yawTorque / spec.yawInertia * dt;
        car.pitchRate += pitchTorque / spec.pitchInertia * dt;
        car.rollRate += rollTorque / spec.rollInertia * dt;
        car.yawRate = clamp(car.yawRate, -3.4f, 3.4f);
        car.pitchRate = clamp(car.pitchRate, -5f, 5f);
        car.rollRate = clamp(car.rollRate, -6f, 6f);
        car.x += car.vx * dt;
        car.y += car.vy * dt;
        car.z += car.vz * dt;
        car.yaw = wrapAngle(car.yaw + car.yawRate * dt);
        car.pitch = wrapAngle(car.pitch + car.pitchRate * dt);
        car.roll = wrapAngle(car.roll + car.rollRate * dt);
        car.bodyImpactCooldown = Math.max(0f, car.bodyImpactCooldown - dt);
        car.debrisImpactCooldown = Math.max(0f, car.debrisImpactCooldown - dt);

        collideBodyWithGround(dt);
        if (RoadNetwork.isCircuitMap()) {
            collideCircuitBarriers();
            NurburgringGpTrack.query(car.x, car.z, simTrackQuery);
            if (simTrackQuery.nearTrack) {
                boolean onValidSurface = wheelsOnTrackOrKerb > 0
                        || simTrackQuery.zone == NurburgringGpTrack.ZONE_TRACK
                        || simTrackQuery.zone == NurburgringGpTrack.ZONE_KERB;
                lapTimer.setVehicleType(car.vehicleType);
                lapTimer.step(dt, simTrackQuery.s, onValidSurface, simTrackQuery.onPitLane, speed);
            }
        } else {
            collideBridgeUnderside();
            for (Obstacle obstacle : OBSTACLES) {
                moveObstacle(obstacle, dt);
                collideObstacle(obstacle);
            }
            collideMovableObstaclePairs();
        }
        if (multiplayerTrafficGuest) {
            if (!multiplayerTrafficSuppressed) {
                interpolateRemoteTraffic(dt);
            }
        } else if (!multiplayerTrafficSuppressed && trafficDensity > TRAFFIC_DENSITY_OFF) {
            for (TrafficCar traffic : trafficCars) {
                traffic.previousX = traffic.x;
                traffic.previousY = traffic.y;
                traffic.previousZ = traffic.z;
                traffic.debrisImpactCooldown = Math.max(0f, traffic.debrisImpactCooldown - dt);
            }
            if (RoadNetwork.isCircuitMap()) {
                updateCircuitTraffic(dt);
            } else {
                updateHighwayTraffic(dt);
                for (TrafficCar traffic : trafficCars) {
                    if (traffic.route == 1 || traffic.route >= 3) updateLocalTraffic(traffic, dt);
                }
            }
            for (TrafficCar traffic : trafficCars) {
                collideTraffic(traffic);
                for (RemotePlayer remote : remotePlayers) {
                    if (remote.active) collideTrafficRemote(traffic, remote);
                }
            }
            for (int i = 0; i < trafficCars.length; i++) {
                for (int j = i + 1; j < trafficCars.length; j++) {
                    collideTrafficPair(trafficCars[i], trafficCars[j]);
                }
            }
        }
        for (RemotePlayer remote : remotePlayers) {
            if (!remote.active) continue;
            remote.interpolate(dt);
            collideRemotePlayer(remote);
        }
        simulateStructure(dt);
        simulateDetachedParts(dt, previousCarX, previousCarY, previousCarZ);
    }

    /** Vehicles that come factory-equipped with forced induction even at stock stage 0. */
    public static boolean hasFactoryTurbo(int vehicleType) {
        return VehicleCatalog.clampId(vehicleType) == 2;
    }

    /** Effective turbo level for boost spool, audio, and HUD (factory twin-turbo starts at 1). */
    public static int effectiveTurboLevel(int vehicleType, int upgradeTurbo) {
        int stage = upgradeLevel(upgradeTurbo);
        return hasFactoryTurbo(vehicleType) ? Math.max(1, stage) : stage;
    }

    /**
     * Returns 0..1 afterfire aggressiveness for the current car and installed tune.
     * Stock commuter sedans/pickups stay clean; the Sports Coupe and ECU/turbo-tuned
     * builds ignite unburned fuel in their hot, low-restriction exhaust.
     */
    public static float exhaustAfterfireTune(Car car) {
        if (car == null) return 0f;
        int ecu = upgradeLevel(car.upgradeEcu);
        int turbo = upgradeLevel(car.upgradeTurbo);
        int eng = upgradeLevel(car.upgradeEngine);
        if (VehicleCatalog.styleOf(car.vehicleType) == VehicleCatalog.STYLE_COUPE) {
            // Sport Coupes & Supercars: subtle factory sport crackle stock, full pops/bangs once tuned.
            int perf = Math.max(ecu, turbo);
            if (perf == 0) return 0.22f;
            if (perf == 1) return 0.44f;
            return clamp(0.56f + 0.11f * (perf - 1) + 0.03f * Math.min(ecu, turbo), 0f, 1f);
        }
        // Sedan & Pickup: quiet stock; unlock pops & bangs with a performance ECU remap
        // paired with a turbo or high-flow engine build.
        if (ecu >= 2 && (turbo >= 1 || eng >= 2)) {
            int perf = Math.max(ecu, turbo);
            return clamp(0.42f + 0.12f * (perf - 1) + 0.04f * Math.min(turbo, 3), 0f, 0.90f);
        }
        return 0f;
    }

    private void stepExhaustAfterfire(float dt, float activeThrottle, float redlineRpm) {
        float tune = exhaustAfterfireTune(car);
        if (!car.engineRunning || tune <= 0.01f) {
            car.exhaustHeat = Math.max(0f, car.exhaustHeat - dt * 0.25f);
            car.afterfireFuelCharge = 0f;
            car.afterfireRecentLoad = 0f;
            car.afterfireLimiterSeconds = 0f;
            car.afterfirePrevBigBang = false;
            car.afterfireCooldown = Math.max(0f, car.afterfireCooldown - dt);
            car.afterfireMinGap = Math.max(0f, car.afterfireMinGap - dt);
            car.afterfirePrevGear = car.gear;
            car.afterfirePrevThrottle = activeThrottle;
            return;
        }
        // Exhaust pipe/manifold heats up under sustained high-RPM load and cools while coasting.
        float loadHeat = smoothstep(2600f, 6400f, car.rpm)
                * (0.30f + 0.70f * activeThrottle)
                * (1f + 0.25f * car.turboSpool);
        float heatRate = loadHeat > car.exhaustHeat ? 0.55f : 0.18f;
        car.exhaustHeat = clamp(car.exhaustHeat + (loadHeat - car.exhaustHeat)
                * Math.min(1f, dt * heatRate), 0f, 1f);

        // Trailing load memory (~0.55s fall) so smooth analog trigger lift-off triggers overrun
        // pops just like an instant keyboard release.
        float instantLoad = activeThrottle * smoothstep(2300f, 5600f, car.rpm);
        float loadRate = instantLoad > car.afterfireRecentLoad ? 5.0f : 1.35f;
        car.afterfireRecentLoad += (instantLoad - car.afterfireRecentLoad)
                * Math.min(1f, dt * loadRate);

        car.afterfireCooldown = Math.max(0f, car.afterfireCooldown - dt);
        car.afterfireMinGap = Math.max(0f, car.afterfireMinGap - dt);
        float chargeDecay = activeThrottle > 0.22f ? 3.5f : (0.52f - 0.18f * tune);
        car.afterfireFuelCharge = Math.max(0f, car.afterfireFuelCharge - dt * chargeDecay);

        int prevGear = car.afterfirePrevGear;
        float prevThrottle = car.afterfirePrevThrottle;
        car.afterfirePrevGear = car.gear;
        car.afterfirePrevThrottle = activeThrottle;

        // 1. Hard high-RPM upshift ignition-cut bang + tailpipe flame
        if (car.gear > prevGear && prevGear > 0 && car.gear > 0) {
            car.afterfireLimiterSeconds = 0f;
            float driveLoad = Math.max(prevThrottle, car.afterfireRecentLoad);
            if (car.rpm > Math.max(4200f, redlineRpm * 0.64f) && driveLoad > 0.56f
                    && car.exhaustHeat > 0.25f && tune >= 0.38f
                    && car.afterfireMinGap <= 0f) {
                float rpmPush = clamp((car.rpm / Math.max(4000f, redlineRpm) - 0.58f) / 0.36f, 0f, 1f);
                float loadPush = clamp((driveLoad - 0.45f) / 0.55f, 0f, 1f);
                float push = rpmPush * (0.45f + 0.55f * loadPush);
                float r = nextAfterfireRandom();
                if (push > 0.65f || r < 0.35f + 0.60f * push * tune) {
                    float strength = clamp((0.46f + 0.42f * tune + 0.12f * car.turboSpool)
                            * (0.62f + 0.38f * push), 0.38f, 1f);
                    car.afterfireFuelCharge = Math.max(0f, car.afterfireFuelCharge - 0.30f);
                    car.afterfirePrevBigBang = strength >= 0.70f;
                    emitAfterfire(strength, strength >= 0.70f ? 0.22f : 0.15f);
                    return;
                }
            }
        }

        // 2. Throttle lift-off overrun: unburned fuel charge enters hot exhaust after brief transit delay
        boolean liftedOff = activeThrottle < 0.16f && (car.afterfireRecentLoad > 0.26f
                || prevThrottle - activeThrottle > 0.22f);
        if (liftedOff && car.rpm > 2900f && car.exhaustHeat > 0.20f) {
            float rpmNorm = smoothstep(2850f, 5800f, car.rpm);
            float loadNorm = clamp(Math.max(car.afterfireRecentLoad, prevThrottle) * 1.35f, 0.50f, 1f);
            float charge = clamp((0.36f + 0.64f * tune)
                    * (0.48f + 0.52f * rpmNorm)
                    * (0.60f + 0.40f * car.exhaustHeat)
                    * (0.65f + 0.35f * loadNorm), 0f, 1f);
            if (charge > car.afterfireFuelCharge) {
                boolean wasIdle = car.afterfireFuelCharge < 0.08f;
                car.afterfireFuelCharge = charge;
                if (wasIdle) {
                    // Exhaust manifold transit delay (~65-115ms) before first overrun pop
                    car.afterfireCooldown = Math.max(car.afterfireCooldown,
                            0.065f + 0.050f * (1f - rpmNorm));
                }
            }
            car.afterfireRecentLoad *= 0.20f;
        }

        // 3. Aggressive downshift rev-match overrun: schedule post-blip burble cluster
        if (car.gear < prevGear && prevGear > 0 && car.gear > 0
                && car.rpm > 2400f && car.exhaustHeat > 0.20f && tune >= 0.32f
                && activeThrottle < 0.35f) {
            float r = nextAfterfireRandom();
            float charge = clamp((0.40f + 0.52f * tune) * (0.50f + 0.50f * car.exhaustHeat),
                    0.32f, 0.92f);
            car.afterfireFuelCharge = Math.max(car.afterfireFuelCharge, charge);
            car.afterfireCooldown = Math.max(car.afterfireCooldown, 0.10f + 0.04f * r);
            car.afterfireLimiterSeconds = 0f;
            return;
        }

        // 4. Redline rev-limiter cut: crisp initial bounce burst on hitting limiter, then tapers off
        // so holding redline for 10 seconds does not machine-gun nonstop bangs.
        boolean onLimiter = car.rpm >= redlineRpm - 170f && activeThrottle > 0.72f;
        if (onLimiter) {
            car.afterfireLimiterSeconds += dt;
            float burstWindow = tune >= 0.65f ? (0.34f + 0.34f * tune) : (0.22f + 0.20f * tune);
            if (car.exhaustHeat > 0.34f && tune >= 0.40f && car.afterfireCooldown <= 0f) {
                float r = nextAfterfireRandom();
                float r2 = nextAfterfireRandom();
                if (car.afterfireLimiterSeconds <= burstWindow) {
                    // Initial limiter-entry bang followed by 1-3 tapering bounce pops
                    boolean firstHit = car.afterfireLimiterSeconds <= 0.14f;
                    float fade = 1f - 0.32f * (car.afterfireLimiterSeconds / Math.max(0.1f, burstWindow));
                    float strength = firstHit
                            ? clamp((0.68f + 0.28f * tune) * (0.90f + 0.10f * r), 0.58f, 1f)
                            : clamp((0.46f + 0.38f * tune) * fade * (0.78f + 0.28f * r), 0.35f, 0.92f);
                    float spacing = (0.15f + 0.11f * r2) * (1.15f - 0.25f * tune);
                    car.afterfirePrevBigBang = strength >= 0.70f;
                    emitAfterfire(strength, spacing);
                    return;
                } else if (tune >= 0.70f) {
                    // Sustained hold on extreme race/anti-lag tune: only sporadic irregular sputters
                    float strength = clamp(0.40f + 0.26f * r + (r2 > 0.84f ? 0.18f : 0f),
                            0.38f, 0.82f);
                    float spacing = 1.05f + 1.35f * r2;
                    car.afterfirePrevBigBang = strength >= 0.70f;
                    emitAfterfire(strength, spacing);
                    return;
                }
            }
        } else if (car.rpm < redlineRpm - 380f || activeThrottle < 0.55f) {
            // Re-arm limiter burst cleanly once RPM drops or driver lifts off
            car.afterfireLimiterSeconds = Math.max(0f, car.afterfireLimiterSeconds - dt * 2.8f);
        }

        // 5. Overrun coasting pops & crackles driven by remaining unburned exhaust fuel charge
        if (car.afterfireFuelCharge > 0.08f && activeThrottle < 0.16f
                && car.rpm > 2300f && car.exhaustHeat > 0.16f
                && car.afterfireCooldown <= 0f) {
            float rA = nextAfterfireRandom();
            float rB = nextAfterfireRandom();
            float rC = nextAfterfireRandom();
            float rpmScale = smoothstep(2300f, 5800f, car.rpm);
            boolean canBang = !car.afterfirePrevBigBang && car.afterfireFuelCharge > 0.38f
                    && car.exhaustHeat > 0.40f && tune >= 0.48f && car.rpm > 3400f;
            boolean bigBang = canBang && rA > (0.82f - 0.22f * tune);
            car.afterfirePrevBigBang = bigBang;

            float strength = bigBang
                    ? clamp(0.72f + 0.26f * rB, 0.70f, 1f)
                    : clamp((0.28f + 0.38f * rB) * (0.52f + 0.48f * tune)
                            * (0.58f + 0.42f * rpmScale)
                            * (0.66f + 0.34f * car.afterfireFuelCharge), 0.24f, 0.68f);

            float spacing;
            if (bigBang) {
                // Big combustion clears pipe pressure briefly before next pop
                spacing = 0.24f + 0.14f * rA;
            } else if (rC < 0.32f * tune && car.afterfireFuelCharge > 0.32f) {
                // Tight organic double-crackle cluster while rich fuel charge is high
                spacing = 0.085f + 0.045f * rA;
            } else {
                spacing = (0.14f + 0.24f * rA) * (1.24f - 0.34f * tune)
                        * (1.18f - 0.32f * car.afterfireFuelCharge);
            }
            car.afterfireFuelCharge = Math.max(0f,
                    car.afterfireFuelCharge - (bigBang ? 0.22f : 0.095f));
            emitAfterfire(strength, Math.max(0.085f, spacing));
        }
    }

    private void emitAfterfire(float intensity, float cooldownSeconds) {
        car.afterfireIntensity = clamp(intensity, 0.2f, 1f);
        car.afterfireCounter++;
        car.afterfireCooldown = cooldownSeconds;
        car.afterfireMinGap = 0.075f;
    }

    private float nextAfterfireRandom() {
        int s = car.afterfireRng;
        s ^= s << 13;
        s ^= s >>> 17;
        s ^= s << 5;
        car.afterfireRng = s;
        return (s & 0xffff) * (1f / 65535f);
    }

    /** Integrates all possible pieces without creating per-step objects. */
    private void simulateDetachedParts(float dt,
                                       float previousCarX, float previousCarY, float previousCarZ) {
        for (int i = 0; i < car.detachedParts.length; i++) {
            DetachedPart part = car.detachedParts[i];
            if (!part.active) continue;
            boolean wheel = i >= PART_FRONT_LEFT_WHEEL && i <= PART_REAR_RIGHT_WHEEL;
            boolean panel = i >= PART_HOOD;
            float airDamping = 1f / (1f + .19f * dt);
            part.vx *= airDamping;
            part.vz *= airDamping;
            part.vy -= GRAVITY * dt;
            float oldX = part.x, oldY = part.y, oldZ = part.z;
            part.previousX = oldX;
            part.previousY = oldY;
            part.previousZ = oldZ;
            part.x += part.vx * dt;
            part.y += part.vy * dt;
            part.z += part.vz * dt;
            part.yaw = wrapAngle(part.yaw + part.yawRate * dt);
            part.pitch = wrapAngle(part.pitch + part.pitchRate * dt);
            part.roll = wrapAngle(part.roll + part.rollRate * dt);
            collideDetachedWithStatic(part, i, oldX, oldY, oldZ, dt);
            collideDetachedWithMovable(part, i, oldX, oldY, oldZ);
            collideDetachedWithTraffic(part, i, oldX, oldY, oldZ);
            collideDetachedWithPlayer(part, i, oldX, oldY, oldZ,
                    previousCarX, previousCarY, previousCarZ);

            float clearance = wheel ? .41f : .10f;
            if (panel) {
                if (i == PART_LEFT_DOOR || i == PART_RIGHT_DOOR) {
                    // A detached door lands upright first, then its center drops as it lies flat.
                    clearance = .055f + .35f * Math.abs((float) Math.cos(part.roll))
                            + .24f * Math.abs((float) Math.sin(part.pitch));
                } else if (i == PART_TRUNK && car.vehicleType == 1) {
                    // The pickup has a vertical tailgate in place of a horizontal trunk lid.
                    clearance = .055f + .36f * Math.abs((float) Math.cos(part.pitch))
                            + .15f * Math.abs((float) Math.sin(part.roll));
                } else {
                    clearance = .055f + .35f * clamp(
                            Math.abs((float) Math.sin(part.pitch))
                                    + Math.abs((float) Math.sin(part.roll)), 0f, 1f);
                }
            }
            float floor = RoadNetwork.drivingSurfaceHeight(part.x, part.z, part.y)
                    + clearance;
            if (part.y < floor) {
                part.y = floor;
                part.vy = part.vy < -.7f ? -part.vy * (wheel ? .38f : .24f) : 0f;
                float friction = Math.max(0f, 1f - (wheel ? 1.25f : panel ? 3.4f : 2.8f) * dt);
                part.vx *= friction;
                part.vz *= friction;
                part.yawRate *= friction;
                part.pitchRate *= wheel ? .97f : .74f;
                part.rollRate *= wheel ? .90f : .74f;
                if (panel) {
                    float settle = Math.min(1f, 1.7f * dt);
                    float restPitch = i == PART_TRUNK && car.vehicleType == 1 ? PI * .5f : 0f;
                    float restRoll = i == PART_LEFT_DOOR ? -PI * .5f
                            : i == PART_RIGHT_DOOR ? PI * .5f : 0f;
                    part.pitch += (restPitch - part.pitch) * settle;
                    part.roll += (restRoll - part.roll) * settle;
                } else if (!wheel) {
                    part.pitch *= Math.max(0f, 1f - 1.7f * dt);
                    part.roll *= Math.max(0f, 1f - 1.7f * dt);
                }
                if (Math.abs(part.vx) + Math.abs(part.vz) < .025f) {
                    part.vx = part.vz = 0f;
                }
            }
        }
        collideDetachedPartPairs();
    }

    /** At most 45 loose-part pairs; all shape data is reused across physics slices. */
    private void collideDetachedPartPairs() {
        int activeCount = 0;
        for (int i = 0; i < car.detachedParts.length; i++) {
            DetachedPart part = car.detachedParts[i];
            if (!part.active) continue;
            activeCount++;
            detachedCos[i] = (float) Math.cos(part.yaw);
            detachedSin[i] = (float) Math.sin(part.yaw);
            detachedShapeX[i] = detachedHalfX(i, car.vehicleType);
            detachedShapeZ[i] = detachedHalfZ(i, car.vehicleType);
            float halfY = detachedHalfY(i, car.vehicleType);
            detachedShapeY[i] = i >= PART_FRONT_LEFT_WHEEL && i <= PART_REAR_RIGHT_WHEEL
                    ? halfY : Math.max(.07f,
                    halfY * Math.abs((float) Math.cos(part.pitch)
                            * (float) Math.cos(part.roll))
                            + detachedShapeZ[i] * Math.abs((float) Math.sin(part.pitch))
                            + detachedShapeX[i] * Math.abs((float) Math.sin(part.roll)));
        }
        if (activeCount < 2) return;
        // Sweep once from each piece's start of slice, then remove any small
        // overlaps created by a third piece's response in the first pass.
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < car.detachedParts.length; i++) {
                if (!car.detachedParts[i].active) continue;
                for (int j = i + 1; j < car.detachedParts.length; j++) {
                    if (car.detachedParts[j].active)
                        collideDetachedPartPair(i, j, pass == 0);
                }
            }
        }
    }

    /** Continuous separating-axis contact for two yawed part boxes. */
    private void collideDetachedPartPair(int first, int second, boolean swept) {
        DetachedPart a = car.detachedParts[first], b = car.detachedParts[second];
        float fromX = swept ? a.previousX - b.previousX : a.x - b.x;
        float fromY = swept ? a.previousY - b.previousY : a.y - b.y;
        float fromZ = swept ? a.previousZ - b.previousZ : a.z - b.z;
        float toX = a.x - b.x, toY = a.y - b.y, toZ = a.z - b.z;
        float radiusX = Math.abs(detachedCos[first]) * detachedShapeX[first]
                + Math.abs(detachedSin[first]) * detachedShapeZ[first]
                + Math.abs(detachedCos[second]) * detachedShapeX[second]
                + Math.abs(detachedSin[second]) * detachedShapeZ[second];
        float radiusZ = Math.abs(detachedSin[first]) * detachedShapeX[first]
                + Math.abs(detachedCos[first]) * detachedShapeZ[first]
                + Math.abs(detachedSin[second]) * detachedShapeX[second]
                + Math.abs(detachedCos[second]) * detachedShapeZ[second];
        float radiusY = detachedShapeY[first] + detachedShapeY[second];
        if (Math.max(fromX, toX) < -radiusX || Math.min(fromX, toX) > radiusX
                || Math.max(fromZ, toZ) < -radiusZ || Math.min(fromZ, toZ) > radiusZ
                || Math.max(fromY, toY) < -radiusY || Math.min(fromY, toY) > radiusY)
            return;
        float entry = Float.NEGATIVE_INFINITY, exit = Float.POSITIVE_INFINITY;
        float sweptNX = 0f, sweptNY = 0f, sweptNZ = 0f;
        float overlap = Float.POSITIVE_INFINITY;
        float overlapNX = 0f, overlapNY = 0f, overlapNZ = 0f;
        boolean startInside = true, endInside = true;
        for (int axis = 0; axis < 5; axis++) {
            float ax = axis == 0 ? detachedCos[first]
                    : axis == 1 ? -detachedSin[first]
                    : axis == 2 ? detachedCos[second]
                    : axis == 3 ? -detachedSin[second] : 0f;
            float az = axis == 0 ? detachedSin[first]
                    : axis == 1 ? detachedCos[first]
                    : axis == 2 ? detachedSin[second]
                    : axis == 3 ? detachedCos[second] : 0f;
            float ay = axis == 4 ? 1f : 0f;
            float radius = axis == 4 ? radiusY
                    : detachedShapeX[first]
                    * Math.abs(ax * detachedCos[first] + az * detachedSin[first])
                    + detachedShapeZ[first]
                    * Math.abs(-ax * detachedSin[first] + az * detachedCos[first])
                    + detachedShapeX[second]
                    * Math.abs(ax * detachedCos[second] + az * detachedSin[second])
                    + detachedShapeZ[second]
                    * Math.abs(-ax * detachedSin[second] + az * detachedCos[second]);
            float start = fromX * ax + fromY * ay + fromZ * az;
            float end = toX * ax + toY * ay + toZ * az;
            if (Math.abs(start) >= radius) startInside = false;
            float penetration = radius - Math.abs(end);
            if (penetration <= 0f) endInside = false;
            else if (penetration < overlap) {
                overlap = penetration;
                float sign = end < 0f ? -1f : 1f;
                overlapNX = ax * sign;
                overlapNY = ay * sign;
                overlapNZ = az * sign;
            }
            float travel = end - start;
            float near, far, nx, ny, nz;
            if (travel > 1e-6f) {
                near = (-radius - start) / travel;
                far = (radius - start) / travel;
                nx = -ax; ny = -ay; nz = -az;
            } else if (travel < -1e-6f) {
                near = (radius - start) / travel;
                far = (-radius - start) / travel;
                nx = ax; ny = ay; nz = az;
            } else {
                if (Math.abs(start) > radius) return;
                continue;
            }
            if (near > entry) {
                entry = near;
                sweptNX = nx; sweptNY = ny; sweptNZ = nz;
            }
            exit = Math.min(exit, far);
        }
        float nx, ny, nz, correction;
        if (swept && !startInside) {
            if (entry < 0f || entry > 1f || entry > exit || exit < 0f) return;
            a.x = a.previousX + (a.x - a.previousX) * entry;
            a.y = a.previousY + (a.y - a.previousY) * entry;
            a.z = a.previousZ + (a.z - a.previousZ) * entry;
            b.x = b.previousX + (b.x - b.previousX) * entry;
            b.y = b.previousY + (b.y - b.previousY) * entry;
            b.z = b.previousZ + (b.z - b.previousZ) * entry;
            nx = sweptNX; ny = sweptNY; nz = sweptNZ;
            correction = .006f;
        } else {
            if (!endInside) return;
            nx = overlapNX; ny = overlapNY; nz = overlapNZ;
            correction = Math.min(.45f, overlap + .006f);
        }
        float massA = detachedMass(first), massB = detachedMass(second);
        float invA = 1f / massA, invB = 1f / massB;
        float inverseSum = invA + invB;
        float shareA = invA / inverseSum, shareB = invB / inverseSum;
        a.x += nx * correction * shareA;
        a.y += ny * correction * shareA;
        a.z += nz * correction * shareA;
        b.x -= nx * correction * shareB;
        b.y -= ny * correction * shareB;
        b.z -= nz * correction * shareB;
        float speedA = a.vx * nx + a.vy * ny + a.vz * nz;
        float speedB = b.vx * nx + b.vy * ny + b.vz * nz;
        float inward = speedA - speedB;
        if (inward >= -.05f) return;
        if (inward < -45f) {
            // A numerical or extreme highway-speed crossing sheds energy in
            // the impact instead of launching a light part at hundreds of m/s.
            float limitedA = clamp(speedA, -45f, 45f);
            float limitedB = clamp(speedB, -45f, 45f);
            float changeA = limitedA - speedA, changeB = limitedB - speedB;
            a.vx += changeA * nx; a.vy += changeA * ny; a.vz += changeA * nz;
            b.vx += changeB * nx; b.vy += changeB * ny; b.vz += changeB * nz;
            inward = limitedA - limitedB;
            if (inward >= -.05f) return;
        }
        float restitution = first >= PART_FRONT_LEFT_WHEEL && first <= PART_REAR_RIGHT_WHEEL
                || second >= PART_FRONT_LEFT_WHEEL && second <= PART_REAR_RIGHT_WHEEL
                ? .28f : .18f;
        float impulse = -(1f + restitution) * inward / inverseSum;
        a.vx += impulse * invA * nx;
        a.vy += impulse * invA * ny;
        a.vz += impulse * invA * nz;
        b.vx -= impulse * invB * nx;
        b.vy -= impulse * invB * ny;
        b.vz -= impulse * invB * nz;
        a.pitchRate *= .94f;
        a.rollRate *= .94f;
        b.pitchRate *= .94f;
        b.rollRate *= .94f;
    }

    private static float detachedMass(int slot) {
        return slot >= PART_FRONT_LEFT_WHEEL && slot <= PART_REAR_RIGHT_WHEEL
                ? 26f : slot <= PART_REAR_BUMPER ? 14f : 20f;
    }

    /** Sweeps loose parts against fixed scenery so thin rails cannot be crossed in one step. */
    private void collideDetachedWithStatic(DetachedPart part, int slot,
                                           float oldX, float oldY, float oldZ, float dt) {
        if (RoadNetwork.isCircuitMap()) {
            if (NurburgringGpTrack.sampleBarrierCollision(part.x, part.z, 0.45f, simTrackQuery, barrierHit)) {
                float nx = barrierHit[0], nz = barrierHit[1], pen = barrierHit[2];
                part.x += nx * (pen + 0.01f);
                part.z += nz * (pen + 0.01f);
                float vn = part.vx * nx + part.vz * nz;
                if (vn < 0f) {
                    part.vx -= nx * vn * 1.45f;
                    part.vz -= nz * vn * 1.45f;
                    part.vx *= 0.84f;
                    part.vz *= 0.84f;
                }
            }
            return;
        }
        boolean wheel = slot >= PART_FRONT_LEFT_WHEEL && slot <= PART_REAR_RIGHT_WHEEL;
        float localHalfX = detachedHalfX(slot, car.vehicleType);
        float localHalfZ = detachedHalfZ(slot, car.vehicleType);
        float localHalfY = detachedHalfY(slot, car.vehicleType);
        float c = (float) Math.cos(part.yaw), s = (float) Math.sin(part.yaw);
        float radiusX = Math.abs(c) * localHalfX + Math.abs(s) * localHalfZ;
        float radiusZ = Math.abs(s) * localHalfX + Math.abs(c) * localHalfZ;
        float verticalReach = wheel ? localHalfY : Math.max(.07f,
                localHalfY * Math.abs((float) Math.cos(part.pitch)
                        * (float) Math.cos(part.roll))
                        + localHalfZ * Math.abs((float) Math.sin(part.pitch))
                        + localHalfX * Math.abs((float) Math.sin(part.roll)));
        float fromX = oldX, fromY = oldY, fromZ = oldZ;
        float toX = part.x, toY = part.y, toZ = part.z;
        float remaining = dt;
        // A bounded second/third contact catches a rebound into a nearby rail or post.
        for (int contact = 0; contact < 3; contact++) {
            float travelX = toX - fromX, travelZ = toZ - fromZ;
            float bestTime = Float.POSITIVE_INFINITY;
            float bestX = 0f, bestY = 0f, bestZ = 0f;
            float bestNX = 0f, bestNZ = 0f;
            for (Obstacle obstacle : OBSTACLES) {
                if (!obstacle.active || obstacle.movable()) continue;
                float minX = obstacle.x - obstacle.width * .5f - radiusX;
                float maxX = obstacle.x + obstacle.width * .5f + radiusX;
                float minZ = obstacle.z - obstacle.depth * .5f - radiusZ;
                float maxZ = obstacle.z + obstacle.depth * .5f + radiusZ;
                if (Math.max(fromX, toX) < minX || Math.min(fromX, toX) > maxX
                        || Math.max(fromZ, toZ) < minZ || Math.min(fromZ, toZ) > maxZ)
                    continue;
                float bottom = terrainHeight(obstacle.x, obstacle.z);
                float top = bottom + obstacle.height;
                if (Math.max(fromY, toY) + verticalReach < bottom
                        || Math.min(fromY, toY) - verticalReach > top) continue;

                float hitTime, hitX, hitZ, nx, nz;
                if (fromX > minX && fromX < maxX && fromZ > minZ && fromZ < maxZ) {
                    // A part may detach while already brushing a wall. Move it to
                    // the closest open face before applying the rebound.
                    float push = fromX - minX;
                    nx = -1f; nz = 0f;
                    hitX = minX - .004f; hitZ = fromZ;
                    if (maxX - fromX < push) {
                        push = maxX - fromX;
                        nx = 1f; nz = 0f;
                        hitX = maxX + .004f;
                    }
                    if (fromZ - minZ < push) {
                        push = fromZ - minZ;
                        nx = 0f; nz = -1f;
                        hitX = fromX; hitZ = minZ - .004f;
                    }
                    if (maxZ - fromZ < push) {
                        nx = 0f; nz = 1f;
                        hitX = fromX; hitZ = maxZ + .004f;
                    }
                    hitTime = 0f;
                } else {
                    float nearX = Float.NEGATIVE_INFINITY, farX = Float.POSITIVE_INFINITY;
                    float nearZ = Float.NEGATIVE_INFINITY, farZ = Float.POSITIVE_INFINITY;
                    float normalX = 0f, normalZ = 0f;
                    if (travelX > 1e-6f) {
                        nearX = (minX - fromX) / travelX;
                        farX = (maxX - fromX) / travelX;
                        normalX = -1f;
                    } else if (travelX < -1e-6f) {
                        nearX = (maxX - fromX) / travelX;
                        farX = (minX - fromX) / travelX;
                        normalX = 1f;
                    } else if (fromX < minX || fromX > maxX) continue;
                    if (travelZ > 1e-6f) {
                        nearZ = (minZ - fromZ) / travelZ;
                        farZ = (maxZ - fromZ) / travelZ;
                        normalZ = -1f;
                    } else if (travelZ < -1e-6f) {
                        nearZ = (maxZ - fromZ) / travelZ;
                        farZ = (minZ - fromZ) / travelZ;
                        normalZ = 1f;
                    } else if (fromZ < minZ || fromZ > maxZ) continue;
                    hitTime = Math.max(nearX, nearZ);
                    if (hitTime < 0f || hitTime > 1f
                            || hitTime > Math.min(farX, farZ)) continue;
                    if (nearX > nearZ) {
                        nx = normalX; nz = 0f;
                    } else {
                        nx = 0f; nz = normalZ;
                    }
                    hitX = fromX + travelX * hitTime + nx * .004f;
                    hitZ = fromZ + travelZ * hitTime + nz * .004f;
                }
                float hitY = fromY + (toY - fromY) * hitTime;
                if (hitY + verticalReach < bottom || hitY - verticalReach > top)
                    continue;
                if (hitTime < bestTime) {
                    bestTime = hitTime;
                    bestX = hitX; bestY = hitY; bestZ = hitZ;
                    bestNX = nx; bestNZ = nz;
                }
            }
            if (bestTime == Float.POSITIVE_INFINITY) {
                part.x = toX;
                part.z = toZ;
                return;
            }
            part.x = bestX;
            part.z = bestZ;
            float inward = part.vx * bestNX + part.vz * bestNZ;
            if (inward < 0f) {
                float restitution = wheel ? .34f : slot <= PART_REAR_BUMPER ? .23f : .17f;
                float tangentDamping = wheel ? .85f : .72f;
                part.vx = (part.vx - inward * bestNX) * tangentDamping
                        - inward * restitution * bestNX;
                part.vz = (part.vz - inward * bestNZ) * tangentDamping
                        - inward * restitution * bestNZ;
                part.yawRate *= .84f;
                part.pitchRate *= .79f;
                part.rollRate *= .79f;
            }
            remaining *= 1f - bestTime;
            if (remaining < 1e-5f) return;
            fromX = part.x; fromY = bestY; fromZ = part.z;
            toX = fromX + part.vx * remaining;
            toZ = fromZ + part.vz * remaining;
        }
    }

    /** Loose parts sweep relative to each moving facility prop before floor contact. */
    private void collideDetachedWithMovable(DetachedPart part, int slot,
                                            float oldX, float oldY, float oldZ) {
        if (RoadNetwork.isCircuitMap()) return;
        boolean wheel = slot >= PART_FRONT_LEFT_WHEEL && slot <= PART_REAR_RIGHT_WHEEL;
        float halfX = detachedHalfX(slot, car.vehicleType);
        float halfZ = detachedHalfZ(slot, car.vehicleType);
        float halfY = detachedHalfY(slot, car.vehicleType);
        float c = (float) Math.cos(part.yaw), s = (float) Math.sin(part.yaw);
        float radiusX = Math.abs(c) * halfX + Math.abs(s) * halfZ;
        float radiusZ = Math.abs(s) * halfX + Math.abs(c) * halfZ;
        float verticalReach = wheel ? halfY : Math.max(.07f,
                halfY * Math.abs((float) Math.cos(part.pitch)
                        * (float) Math.cos(part.roll))
                        + halfZ * Math.abs((float) Math.sin(part.pitch))
                        + halfX * Math.abs((float) Math.sin(part.roll)));
        float bestTime = Float.POSITIVE_INFINITY;
        float bestX = 0f, bestZ = 0f, bestNX = 0f, bestNZ = 0f;
        Obstacle bestProp = null;
        for (Obstacle prop : OBSTACLES) {
            if (!prop.active || !prop.movable()) continue;
            float bottom = terrainHeight(prop.x, prop.z);
            if (Math.max(oldY, part.y) + verticalReach < bottom
                    || Math.min(oldY, part.y) - verticalReach > bottom + prop.height) continue;
            float fromX = oldX - prop.previousX, fromZ = oldZ - prop.previousZ;
            float toX = part.x - prop.x, toZ = part.z - prop.z;
            float minX = -prop.width * .5f - radiusX;
            float maxX = prop.width * .5f + radiusX;
            float minZ = -prop.depth * .5f - radiusZ;
            float maxZ = prop.depth * .5f + radiusZ;
            if (Math.max(fromX, toX) < minX || Math.min(fromX, toX) > maxX
                    || Math.max(fromZ, toZ) < minZ || Math.min(fromZ, toZ) > maxZ)
                continue;
            float hitTime, hitX, hitZ, nx, nz;
            if (fromX > minX && fromX < maxX && fromZ > minZ && fromZ < maxZ) {
                float push = fromX - minX;
                nx = -1f; nz = 0f;
                hitX = minX - .004f; hitZ = fromZ;
                if (maxX - fromX < push) {
                    push = maxX - fromX;
                    nx = 1f; nz = 0f;
                    hitX = maxX + .004f;
                }
                if (fromZ - minZ < push) {
                    push = fromZ - minZ;
                    nx = 0f; nz = -1f;
                    hitX = fromX; hitZ = minZ - .004f;
                }
                if (maxZ - fromZ < push) {
                    nx = 0f; nz = 1f;
                    hitX = fromX; hitZ = maxZ + .004f;
                }
                hitTime = 0f;
            } else {
                float travelX = toX - fromX, travelZ = toZ - fromZ;
                float nearX = Float.NEGATIVE_INFINITY, farX = Float.POSITIVE_INFINITY;
                float nearZ = Float.NEGATIVE_INFINITY, farZ = Float.POSITIVE_INFINITY;
                float normalX = 0f, normalZ = 0f;
                if (travelX > 1e-6f) {
                    nearX = (minX - fromX) / travelX;
                    farX = (maxX - fromX) / travelX;
                    normalX = -1f;
                } else if (travelX < -1e-6f) {
                    nearX = (maxX - fromX) / travelX;
                    farX = (minX - fromX) / travelX;
                    normalX = 1f;
                } else if (fromX < minX || fromX > maxX) continue;
                if (travelZ > 1e-6f) {
                    nearZ = (minZ - fromZ) / travelZ;
                    farZ = (maxZ - fromZ) / travelZ;
                    normalZ = -1f;
                } else if (travelZ < -1e-6f) {
                    nearZ = (maxZ - fromZ) / travelZ;
                    farZ = (minZ - fromZ) / travelZ;
                    normalZ = 1f;
                } else if (fromZ < minZ || fromZ > maxZ) continue;
                hitTime = Math.max(nearX, nearZ);
                if (hitTime < 0f || hitTime > 1f || hitTime > Math.min(farX, farZ)) continue;
                nx = nearX > nearZ ? normalX : 0f;
                nz = nearZ >= nearX ? normalZ : 0f;
                hitX = fromX + travelX * hitTime + nx * .004f;
                hitZ = fromZ + travelZ * hitTime + nz * .004f;
            }
            float hitY = oldY + (part.y - oldY) * hitTime;
            if (hitY + verticalReach < bottom || hitY - verticalReach > bottom + prop.height)
                continue;
            if (hitTime < bestTime) {
                bestTime = hitTime;
                bestX = hitX; bestZ = hitZ;
                bestNX = nx; bestNZ = nz;
                bestProp = prop;
            }
        }
        if (bestProp == null) return;
        part.x = bestProp.x + bestX;
        part.z = bestProp.z + bestZ;
        float relativeX = part.vx - bestProp.vx;
        float relativeZ = part.vz - bestProp.vz;
        float inward = relativeX * bestNX + relativeZ * bestNZ;
        if (inward >= 0f) return;
        float restitution = wheel ? .31f : slot <= PART_REAR_BUMPER ? .20f : .15f;
        float tangentDamping = wheel ? .86f : .74f;
        float rebound = Math.min(18f, -inward * restitution);
        part.vx = bestProp.vx + (relativeX - inward * bestNX) * tangentDamping
                + rebound * bestNX;
        part.vz = bestProp.vz + (relativeZ - inward * bestNZ) * tangentDamping
                + rebound * bestNZ;
        part.yawRate *= .84f;
        part.pitchRate *= .80f;
        part.rollRate *= .80f;
        if (bestProp.debrisImpactCooldown <= 0f && inward < -2f) {
            float mass = wheel ? 26f : slot <= PART_REAR_BUMPER ? 14f : 20f;
            float recoil = Math.min(3.5f,
                    -inward * (1f + restitution) * mass / bestProp.mass());
            bestProp.vx -= recoil * bestNX;
            bestProp.vz -= recoil * bestNZ;
            bestProp.debrisImpactCooldown = .12f;
        }
    }

    /** Sweeps a loose part against the selected vehicle's oriented shell. */
    private void collideDetachedWithPlayer(DetachedPart part, int slot,
                                           float oldX, float oldY, float oldZ,
                                           float previousCarX, float previousCarY,
                                           float previousCarZ) {
        VehicleSpec spec = vehicleSpec();
        boolean wheel = slot >= PART_FRONT_LEFT_WHEEL && slot <= PART_REAR_RIGHT_WHEEL;
        float halfX = detachedHalfX(slot, car.vehicleType);
        float halfZ = detachedHalfZ(slot, car.vehicleType);
        float halfY = detachedHalfY(slot, car.vehicleType);
        float pc = (float) Math.cos(part.yaw), ps = (float) Math.sin(part.yaw);
        float c = (float) Math.cos(car.yaw), s = (float) Math.sin(car.yaw);
        float cosYaw = c * pc + s * ps;
        float sinYaw = s * pc - c * ps;
        float radiusX = Math.abs(cosYaw) * halfX + Math.abs(sinYaw) * halfZ;
        float radiusZ = Math.abs(sinYaw) * halfX + Math.abs(cosYaw) * halfZ;
        float verticalReach = wheel ? halfY : Math.max(.07f,
                halfY * Math.abs((float) Math.cos(part.pitch)
                        * (float) Math.cos(part.roll))
                        + halfZ * Math.abs((float) Math.sin(part.pitch))
                        + halfX * Math.abs((float) Math.sin(part.roll)));
        float minX = -.96f - radiusX, maxX = .96f + radiusX;
        float minZ = -spec.bodyFrontZ - radiusZ;
        float maxZ = spec.bodyRearZ + radiusZ;
        float dx = oldX - previousCarX, dz = oldZ - previousCarZ;
        float fromX = c * dx + s * dz, fromZ = -s * dx + c * dz;
        float fromY = oldY - previousCarY;
        // Freshly torn pieces begin within this broad shell proxy. Arm contact
        // only after they leave it, so detachment does not strike its own car.
        if (!part.playerContactArmed) {
            if (fromX <= minX || fromX >= maxX || fromZ <= minZ || fromZ >= maxZ
                    || fromY + verticalReach < -.98f || fromY - verticalReach > .84f)
                part.playerContactArmed = true;
            else return;
        }
        dx = part.x - car.x;
        dz = part.z - car.z;
        float toX = c * dx + s * dz, toZ = -s * dx + c * dz;
        float toY = part.y - car.y;
        if (Math.max(fromX, toX) < minX || Math.min(fromX, toX) > maxX
                || Math.max(fromZ, toZ) < minZ || Math.min(fromZ, toZ) > maxZ
                || Math.max(fromY, toY) + verticalReach < -.98f
                || Math.min(fromY, toY) - verticalReach > .84f) return;
        float hitTime, hitX, hitZ, nx, nz;
        if (fromX > minX && fromX < maxX && fromZ > minZ && fromZ < maxZ) {
            float push = fromX - minX;
            nx = -1f; nz = 0f;
            hitX = minX - .004f; hitZ = fromZ;
            if (maxX - fromX < push) {
                push = maxX - fromX;
                nx = 1f; nz = 0f;
                hitX = maxX + .004f;
            }
            if (fromZ - minZ < push) {
                push = fromZ - minZ;
                nx = 0f; nz = -1f;
                hitX = fromX; hitZ = minZ - .004f;
            }
            if (maxZ - fromZ < push) {
                nx = 0f; nz = 1f;
                hitX = fromX; hitZ = maxZ + .004f;
            }
            hitTime = 0f;
        } else {
            float travelX = toX - fromX, travelZ = toZ - fromZ;
            float nearX = Float.NEGATIVE_INFINITY, farX = Float.POSITIVE_INFINITY;
            float nearZ = Float.NEGATIVE_INFINITY, farZ = Float.POSITIVE_INFINITY;
            float normalX = 0f, normalZ = 0f;
            if (travelX > 1e-6f) {
                nearX = (minX - fromX) / travelX;
                farX = (maxX - fromX) / travelX;
                normalX = -1f;
            } else if (travelX < -1e-6f) {
                nearX = (maxX - fromX) / travelX;
                farX = (minX - fromX) / travelX;
                normalX = 1f;
            } else if (fromX < minX || fromX > maxX) return;
            if (travelZ > 1e-6f) {
                nearZ = (minZ - fromZ) / travelZ;
                farZ = (maxZ - fromZ) / travelZ;
                normalZ = -1f;
            } else if (travelZ < -1e-6f) {
                nearZ = (maxZ - fromZ) / travelZ;
                farZ = (minZ - fromZ) / travelZ;
                normalZ = 1f;
            } else if (fromZ < minZ || fromZ > maxZ) return;
            hitTime = Math.max(nearX, nearZ);
            if (hitTime < 0f || hitTime > 1f || hitTime > Math.min(farX, farZ)) return;
            nx = nearX > nearZ ? normalX : 0f;
            nz = nearZ >= nearX ? normalZ : 0f;
            hitX = fromX + travelX * hitTime + nx * .004f;
            hitZ = fromZ + travelZ * hitTime + nz * .004f;
        }
        float hitY = fromY + (toY - fromY) * hitTime;
        if (hitY + verticalReach < -.98f || hitY - verticalReach > .84f) return;
        part.x = car.x + c * hitX - s * hitZ;
        part.z = car.z + s * hitX + c * hitZ;
        float worldNX = c * nx - s * nz;
        float worldNZ = s * nx + c * nz;
        float relativeX = part.vx - car.vx;
        float relativeZ = part.vz - car.vz;
        float inward = relativeX * worldNX + relativeZ * worldNZ;
        if (inward >= 0f) return;
        float restitution = wheel ? .31f : slot <= PART_REAR_BUMPER ? .20f : .15f;
        float tangentDamping = wheel ? .86f : .74f;
        float rebound = Math.min(18f, -inward * restitution);
        part.vx = car.vx + (relativeX - inward * worldNX) * tangentDamping
                + rebound * worldNX;
        part.vz = car.vz + (relativeZ - inward * worldNZ) * tangentDamping
                + rebound * worldNZ;
        part.yawRate *= .84f;
        part.pitchRate *= .80f;
        part.rollRate *= .80f;
        if (car.debrisImpactCooldown <= 0f && inward < -2f) {
            float mass = wheel ? 26f : slot <= PART_REAR_BUMPER ? 14f : 20f;
            float recoil = Math.min(.22f,
                    -inward * (1f + restitution) * mass / spec.mass);
            car.vx -= recoil * worldNX;
            car.vz -= recoil * worldNZ;
            if (inward < -8f) {
                float depth = Math.min(.025f, (-inward - 8f) * .0008f);
                car.structuralHealth = clamp(car.structuralHealth
                        - depth / (1f + .22f * upgradeLevel(car.upgradeStructure)), 0f, 1f);
            }
            car.debrisImpactCooldown = .14f;
        }
    }

    /** One relative sweep per AI car; the debris takes the separation, not the vehicle. */
    private void collideDetachedWithTraffic(DetachedPart part, int slot,
                                            float oldX, float oldY, float oldZ) {
        boolean wheel = slot >= PART_FRONT_LEFT_WHEEL && slot <= PART_REAR_RIGHT_WHEEL;
        float halfX = detachedHalfX(slot, car.vehicleType);
        float halfZ = detachedHalfZ(slot, car.vehicleType);
        float halfY = detachedHalfY(slot, car.vehicleType);
        float pc = (float) Math.cos(part.yaw), ps = (float) Math.sin(part.yaw);
        float verticalReach = wheel ? halfY : Math.max(.07f,
                halfY * Math.abs((float) Math.cos(part.pitch)
                        * (float) Math.cos(part.roll))
                        + halfZ * Math.abs((float) Math.sin(part.pitch))
                        + halfX * Math.abs((float) Math.sin(part.roll)));
        float bestTime = Float.POSITIVE_INFINITY;
        float bestLocalX = 0f, bestLocalZ = 0f, bestNX = 0f, bestNZ = 0f;
        float bestC = 0f, bestS = 0f;
        TrafficCar bestTraffic = null;
        for (TrafficCar traffic : trafficCars) {
            if (!traffic.active) continue;
            float priorX = traffic.previousX, priorY = traffic.previousY;
            float priorZ = traffic.previousZ;
            float trafficMoveX = traffic.x - priorX, trafficMoveZ = traffic.z - priorZ;
            // Highway recycling is a teleport, not a sweeping physical car.
            if (trafficMoveX * trafficMoveX + trafficMoveZ * trafficMoveZ > 64f) {
                priorX = traffic.x;
                priorY = traffic.y;
                priorZ = traffic.z;
            }
            // Every part fits within 0.9 m of its center; an AI body fits
            // within 2.34 m. Cull distant paths before the rotation work.
            if (Math.max(oldX, part.x) < Math.min(priorX, traffic.x) - 3.4f
                    || Math.min(oldX, part.x) > Math.max(priorX, traffic.x) + 3.4f
                    || Math.max(oldZ, part.z) < Math.min(priorZ, traffic.z) - 3.4f
                    || Math.min(oldZ, part.z) > Math.max(priorZ, traffic.z) + 3.4f
                    || Math.max(oldY, part.y) + verticalReach
                    < Math.min(priorY, traffic.y) - .98f
                    || Math.min(oldY, part.y) - verticalReach
                    > Math.max(priorY, traffic.y) + .84f) continue;
            float c = (float) Math.cos(traffic.yaw), s = (float) Math.sin(traffic.yaw);
            float cosYaw = c * pc + s * ps;
            float sinYaw = s * pc - c * ps;
            float radiusX = Math.abs(cosYaw) * halfX + Math.abs(sinYaw) * halfZ;
            float radiusZ = Math.abs(sinYaw) * halfX + Math.abs(cosYaw) * halfZ;
            float minX = -.96f - radiusX, maxX = .96f + radiusX;
            float minZ = -2.12f - radiusZ, maxZ = 2.12f + radiusZ;
            float dx = oldX - priorX, dz = oldZ - priorZ;
            float fromX = c * dx + s * dz, fromZ = -s * dx + c * dz;
            dx = part.x - traffic.x;
            dz = part.z - traffic.z;
            float toX = c * dx + s * dz, toZ = -s * dx + c * dz;
            if (Math.max(fromX, toX) < minX || Math.min(fromX, toX) > maxX
                    || Math.max(fromZ, toZ) < minZ || Math.min(fromZ, toZ) > maxZ)
                continue;
            float fromY = oldY - priorY, toY = part.y - traffic.y;
            if (Math.max(fromY, toY) + verticalReach < -.98f
                    || Math.min(fromY, toY) - verticalReach > .84f) continue;
            float travelX = toX - fromX, travelZ = toZ - fromZ;
            float hitTime, hitX, hitZ, nx, nz;
            if (fromX > minX && fromX < maxX && fromZ > minZ && fromZ < maxZ) {
                float push = fromX - minX;
                nx = -1f; nz = 0f;
                hitX = minX - .004f; hitZ = fromZ;
                if (maxX - fromX < push) {
                    push = maxX - fromX;
                    nx = 1f; nz = 0f;
                    hitX = maxX + .004f;
                }
                if (fromZ - minZ < push) {
                    push = fromZ - minZ;
                    nx = 0f; nz = -1f;
                    hitX = fromX; hitZ = minZ - .004f;
                }
                if (maxZ - fromZ < push) {
                    nx = 0f; nz = 1f;
                    hitX = fromX; hitZ = maxZ + .004f;
                }
                hitTime = 0f;
            } else {
                float nearX = Float.NEGATIVE_INFINITY, farX = Float.POSITIVE_INFINITY;
                float nearZ = Float.NEGATIVE_INFINITY, farZ = Float.POSITIVE_INFINITY;
                float normalX = 0f, normalZ = 0f;
                if (travelX > 1e-6f) {
                    nearX = (minX - fromX) / travelX;
                    farX = (maxX - fromX) / travelX;
                    normalX = -1f;
                } else if (travelX < -1e-6f) {
                    nearX = (maxX - fromX) / travelX;
                    farX = (minX - fromX) / travelX;
                    normalX = 1f;
                } else if (fromX < minX || fromX > maxX) continue;
                if (travelZ > 1e-6f) {
                    nearZ = (minZ - fromZ) / travelZ;
                    farZ = (maxZ - fromZ) / travelZ;
                    normalZ = -1f;
                } else if (travelZ < -1e-6f) {
                    nearZ = (maxZ - fromZ) / travelZ;
                    farZ = (minZ - fromZ) / travelZ;
                    normalZ = 1f;
                } else if (fromZ < minZ || fromZ > maxZ) continue;
                hitTime = Math.max(nearX, nearZ);
                if (hitTime < 0f || hitTime > 1f
                        || hitTime > Math.min(farX, farZ)) continue;
                if (nearX > nearZ) {
                    nx = normalX; nz = 0f;
                } else {
                    nx = 0f; nz = normalZ;
                }
                hitX = fromX + travelX * hitTime + nx * .004f;
                hitZ = fromZ + travelZ * hitTime + nz * .004f;
            }
            float hitY = fromY + (toY - fromY) * hitTime;
            if (hitY + verticalReach < -.98f || hitY - verticalReach > .84f)
                continue;
            if (hitTime < bestTime) {
                bestTime = hitTime;
                bestLocalX = hitX; bestLocalZ = hitZ;
                bestNX = nx; bestNZ = nz;
                bestC = c; bestS = s;
                bestTraffic = traffic;
            }
        }
        if (bestTraffic == null) return;
        part.x = bestTraffic.x + bestC * bestLocalX - bestS * bestLocalZ;
        part.z = bestTraffic.z + bestS * bestLocalX + bestC * bestLocalZ;
        float normalX = bestC * bestNX - bestS * bestNZ;
        float normalZ = bestS * bestNX + bestC * bestNZ;
        float relativeX = part.vx - bestTraffic.vx;
        float relativeZ = part.vz - bestTraffic.vz;
        float inward = relativeX * normalX + relativeZ * normalZ;
        if (inward >= 0f) return;
        float restitution = wheel ? .31f : slot <= PART_REAR_BUMPER ? .20f : .15f;
        float tangentDamping = wheel ? .86f : .74f;
        part.vx = bestTraffic.vx + (relativeX - inward * normalX) * tangentDamping
                - inward * restitution * normalX;
        part.vz = bestTraffic.vz + (relativeZ - inward * normalZ) * tangentDamping
                - inward * restitution * normalZ;
        part.yawRate *= .84f;
        part.pitchRate *= .80f;
        part.rollRate *= .80f;
        if (bestTraffic.debrisImpactCooldown <= 0f && inward < -2f) {
            float mass = wheel ? 26f : slot <= PART_REAR_BUMPER ? 14f : 20f;
            float recoil = Math.min(.20f,
                    -inward * (1f + restitution) * mass / TRAFFIC_MASS);
            bestTraffic.vx -= recoil * normalX;
            bestTraffic.vz -= recoil * normalZ;
            bestTraffic.debrisImpactCooldown = .14f;
        }
    }

    private static float detachedHalfX(int slot, int vehicleType) {
        int style = VehicleCatalog.styleOf(vehicleType);
        if (slot >= PART_FRONT_LEFT_WHEEL && slot <= PART_REAR_RIGHT_WHEEL) return .39f;
        if (slot <= PART_REAR_BUMPER) return style == VehicleCatalog.STYLE_UTILITY ? .87f : .80f;
        if (slot == PART_LEFT_DOOR || slot == PART_RIGHT_DOOR) return .14f;
        if (slot == PART_TRUNK && style == VehicleCatalog.STYLE_UTILITY) return .86f;
        return .80f;
    }

    private static float detachedHalfZ(int slot, int vehicleType) {
        int style = VehicleCatalog.styleOf(vehicleType);
        if (slot >= PART_FRONT_LEFT_WHEEL && slot <= PART_REAR_RIGHT_WHEEL) return .39f;
        if (slot <= PART_REAR_BUMPER) return .16f;
        if (slot == PART_LEFT_DOOR || slot == PART_RIGHT_DOOR) return .90f;
        if (slot == PART_TRUNK && style == VehicleCatalog.STYLE_UTILITY) return .13f;
        return .77f;
    }

    private static float detachedHalfY(int slot, int vehicleType) {
        int style = VehicleCatalog.styleOf(vehicleType);
        if (slot >= PART_FRONT_LEFT_WHEEL && slot <= PART_REAR_RIGHT_WHEEL) return .39f;
        if (slot == PART_LEFT_DOOR || slot == PART_RIGHT_DOOR) return .46f;
        if (slot == PART_TRUNK && style == VehicleCatalog.STYLE_UTILITY) return .45f;
        return .16f;
    }

    private void detachBumper(int index, float contactX, float impactSpeed) {
        DetachedPart part = car.detachedParts[index];
        if (part.active) return;
        boolean front = index == 0;
        VehicleSpec spec = vehicleSpec();
        float localZ = front ? -(spec.bodyFrontZ + .08f) : (spec.bodyRearZ + .06f);
        float localY = VehicleCatalog.styleOf(car.vehicleType) == VehicleCatalog.STYLE_COUPE ? .34f : .43f;
        float sine = (float) Math.sin(car.yaw), cosine = (float) Math.cos(car.yaw);
        float forwardImpulse = clamp(1.5f + impactSpeed * .18f, 1.5f, 11f)
                * (front ? 1f : -1f);
        float sideImpulse = clamp(contactX * impactSpeed * .08f, -2.5f, 2.5f);
        part.active = true;
        part.x = car.x - localZ * sine;
        part.y = car.y - 1.075f + localY;
        part.z = car.z + localZ * cosine;
        part.vx = car.vx + forwardImpulse * sine + sideImpulse * cosine;
        part.vy = Math.max(0f, car.vy) + 1.7f + Math.min(1.6f, impactSpeed * .04f);
        part.vz = car.vz - forwardImpulse * cosine + sideImpulse * sine;
        part.yaw = car.yaw;
        part.pitch = car.pitch;
        part.roll = car.roll;
        part.yawRate = clamp(contactX * 2.4f + (front ? .7f : -.7f), -5f, 5f);
        part.pitchRate = (front ? 1f : -1f) * clamp(1.5f + impactSpeed * .045f, 1.5f, 4f);
        part.rollRate = clamp(contactX * 3.2f, -4f, 4f);
    }

    static void syncStrutRideHeight(Car car) {
        if (car == null) return;
        float frontM = clamp(car.frontRideHeightMm * 0.001f,
                VehicleSetup.MIN_RIDE_HEIGHT_MM * 0.001f,
                VehicleSetup.MAX_RIDE_HEIGHT_MM * 0.001f);
        float rearM = clamp(car.rearRideHeightMm * 0.001f,
                VehicleSetup.MIN_RIDE_HEIGHT_MM * 0.001f,
                VehicleSetup.MAX_RIDE_HEIGHT_MM * 0.001f);
        car.struts.rideHeightOffsetM[0] = frontM;
        car.struts.rideHeightOffsetM[1] = frontM;
        car.struts.rideHeightOffsetM[2] = rearM;
        car.struts.rideHeightOffsetM[3] = rearM;
    }

    /** Computes static resting chassis height, rake, and strut compression on the current surface. */
    public void settleStaticSuspension() {
        syncStrutRideHeight(car);
        VehicleSpec spec = vehicleSpec();
        int upgrade = upgradeLevel(car.upgradeSuspension);
        float springBase = 33000f * clamp(spec.spring, 0.5f, 2f) * (1f + 0.06f * upgrade);
        float staticDeflection = (spec.mass * GRAVITY * 0.25f) / springBase;
        float span = SuspensionModel.MAX_LENGTH_M - SuspensionModel.MIN_LENGTH_M;
        float frontStrut = clamp(SuspensionModel.REST_LENGTH_M + car.struts.rideHeightOffsetM[0]
                - staticDeflection, SuspensionModel.MIN_LENGTH_M, SuspensionModel.MAX_LENGTH_M);
        float rearStrut = clamp(SuspensionModel.REST_LENGTH_M + car.struts.rideHeightOffsetM[2]
                - staticDeflection, SuspensionModel.MIN_LENGTH_M, SuspensionModel.MAX_LENGTH_M);
        float ground = RoadNetwork.drivingSurfaceHeight(car.x, car.z, car.y, simTrackQuery);
        car.y = ground + 0.5f * (frontStrut + rearStrut) + 0.25f + WHEEL_RADIUS;
        car.pitch = wrapAngle((frontStrut - rearStrut) / 2.93f);
        car.roll = 0f;
        for (int i = 0; i < 4; i++) {
            float strut = i < 2 ? frontStrut : rearStrut;
            car.struts.strutLengthM[i] = strut;
            float comp = clamp((SuspensionModel.MAX_LENGTH_M - strut) / span, 0f, 1f);
            car.struts.compression[i] = comp;
            car.suspension[i] = comp;
        }
        car.invalidateRenderPrev();
    }

    /** Updates paused vehicle height, rake, and strut compression immediately after a ride-height edit. */
    public void previewRideHeightDelta(int prevFrontMm, int prevRearMm) {
        syncStrutRideHeight(car);
        float dFront = (car.frontRideHeightMm - prevFrontMm) * 0.001f;
        float dRear = (car.rearRideHeightMm - prevRearMm) * 0.001f;
        if (Math.abs(dFront) < 1e-6f && Math.abs(dRear) < 1e-6f) return;
        float span = SuspensionModel.MAX_LENGTH_M - SuspensionModel.MIN_LENGTH_M;
        car.y += 0.5f * (dFront + dRear);
        car.pitch = wrapAngle(car.pitch + (dFront - dRear) / 2.93f);
        for (int i = 0; i < 4; i++) {
            float delta = i < 2 ? dFront : dRear;
            float nextStrut = clamp(car.struts.strutLengthM[i] + delta,
                    SuspensionModel.MIN_LENGTH_M, SuspensionModel.MAX_LENGTH_M);
            car.struts.strutLengthM[i] = nextStrut;
            float comp = clamp((SuspensionModel.MAX_LENGTH_M - nextStrut) / span, 0f, 1f);
            car.struts.compression[i] = comp;
            car.suspension[i] = comp;
        }
        car.invalidateRenderPrev();
    }

    static float wheelLocalX(Car car, int wheel) {
        float base = WHEEL_X[wheel];
        if (car == null) return base;
        int offsetMm = wheel < 2 ? car.frontWheelOffsetMm : car.rearWheelOffsetMm;
        float offsetM = clamp(offsetMm * 0.001f,
                VehicleSetup.MIN_WHEEL_OFFSET_MM * 0.001f,
                VehicleSetup.MAX_WHEEL_OFFSET_MM * 0.001f);
        return base + Math.signum(base) * offsetM;
    }

    private void detachWheel(int wheel, float impactSpeed) {
        DetachedPart part = car.detachedParts[wheel + 2];
        if (part.active) return;
        float lx = wheelLocalX(car, wheel), lz = WHEEL_Z[wheel];
        float ly = -.645f - .19f * clamp(car.suspension[wheel], 0f, 1f);
        float cr = (float) Math.cos(car.roll), sr = (float) Math.sin(car.roll);
        float cp = (float) Math.cos(car.pitch), sp = (float) Math.sin(car.pitch);
        float cy = (float) Math.cos(car.yaw), sy = (float) Math.sin(car.yaw);
        float rolledX = lx * cr - ly * sr;
        float rolledY = lx * sr + ly * cr;
        float pitchedY = rolledY * cp - lz * sp;
        float pitchedZ = rolledY * sp + lz * cp;
        float side = Math.signum(lx);
        float outward = clamp(1.7f + impactSpeed * .14f, 1.7f, 8f) * side;
        part.active = true;
        part.x = car.x + cy * rolledX - sy * pitchedZ;
        part.y = car.y + pitchedY;
        part.z = car.z + sy * rolledX + cy * pitchedZ;
        part.vx = car.vx + outward * cy;
        part.vy = Math.max(0f, car.vy) + 1.1f + Math.min(2f, impactSpeed * .06f);
        part.vz = car.vz + outward * sy;
        part.yaw = car.yaw + (wheel < 2 ? car.steerAngle : 0f);
        part.pitch = wrapAngle(car.wheelSpin[wheel]);
        part.roll = car.roll + side * car.wheelDamage[wheel] * .22f;
        part.yawRate = side * 1.7f;
        part.pitchRate = clamp(car.powertrain.wheelRadians[wheel], -40f, 40f);
        part.rollRate = side * 3f;
        if (wheel < 2)
            car.steeringBias = clamp(car.steeringBias + side * .05f, -.15f, .15f);
    }

    /** Releases a shaped shell panel from its actual position on the selected body. */
    private void detachPanel(int index, float contactX, float impactSpeed) {
        DetachedPart part = car.detachedParts[index];
        if (part.active) return;
        boolean pickup = VehicleCatalog.styleOf(car.vehicleType) == VehicleCatalog.STYLE_UTILITY;
        boolean coupe = VehicleCatalog.styleOf(car.vehicleType) == VehicleCatalog.STYLE_COUPE;
        float localX, localY, localZ;
        float directionX = 0f, directionZ = 0f;
        if (index == PART_HOOD) {
            localX = 0f;
            localY = pickup ? 1.05f : coupe ? .93f : 1.02f;
            localZ = pickup ? -1.82f : -1.72f;
            directionZ = -1f;
        } else if (index == PART_TRUNK) {
            localX = 0f;
            localY = pickup ? .91f : coupe ? .91f : 1.02f;
            localZ = pickup ? 2.56f : 1.72f;
            directionZ = 1f;
        } else {
            float side = index == PART_LEFT_DOOR ? -1f : 1f;
            localX = side * (pickup ? .97f : coupe ? .93f : .91f);
            localY = pickup ? .78f : coupe ? .70f : .76f;
            localZ = pickup ? -.16f : 0f;
            directionX = side;
        }
        // The body mesh is translated 1.075 m below the chassis pivot.
        float pivotY = localY - 1.075f;
        float cr = (float) Math.cos(car.roll), sr = (float) Math.sin(car.roll);
        float cp = (float) Math.cos(car.pitch), sp = (float) Math.sin(car.pitch);
        float cy = (float) Math.cos(car.yaw), sy = (float) Math.sin(car.yaw);
        float rolledX = localX * cr - pivotY * sr;
        float rolledY = localX * sr + pivotY * cr;
        float pitchedY = rolledY * cp - localZ * sp;
        float pitchedZ = rolledY * sp + localZ * cp;
        float outward = clamp(1.5f + impactSpeed * .13f, 1.5f, 8.5f);
        // A glancing hit also pushes an end panel toward the struck corner.
        float lateral = directionZ == 0f ? 0f
                : clamp(contactX * impactSpeed * .045f, -2.4f, 2.4f);
        float impulseX = directionX * outward + lateral;
        float impulseZ = directionZ * outward;
        part.active = true;
        part.x = car.x + cy * rolledX - sy * pitchedZ;
        part.y = car.y + pitchedY;
        part.z = car.z + sy * rolledX + cy * pitchedZ;
        part.vx = car.vx - car.yawRate * (part.z - car.z)
                + cy * impulseX - sy * impulseZ;
        part.vy = Math.max(0f, car.vy - car.pitchRate * localZ
                + car.rollRate * localX) + 1.25f + Math.min(2.4f, impactSpeed * .055f);
        part.vz = car.vz + car.yawRate * (part.x - car.x)
                + sy * impulseX + cy * impulseZ;
        part.yaw = car.yaw;
        part.pitch = car.pitch;
        part.roll = car.roll;
        part.yawRate = clamp(car.yawRate + directionX * 1.8f
                + contactX * .8f, -6f, 6f);
        part.pitchRate = clamp(car.pitchRate - directionZ
                * (1.4f + impactSpeed * .055f), -7f, 7f);
        part.rollRate = clamp(car.rollRate + directionX
                * (2.3f + impactSpeed * .045f), -7f, 7f);
    }

    private void collideBodyWithGround(float dt) {
        VehicleSpec spec = vehicleSpec();
        float cr = (float) Math.cos(car.roll), sr = (float) Math.sin(car.roll);
        float cp = (float) Math.cos(car.pitch), sp = (float) Math.sin(car.pitch);
        float cy = (float) Math.cos(car.yaw), sy = (float) Math.sin(car.yaw);
        float maxPenetration = 0f, hitLX = 0f, hitLY = 0f, hitLZ = 0f;
        for (int yi = 0; yi < 2; yi++) {
            float ly = yi == 0 ? -0.38f : 0.76f;
            for (int xi = 0; xi < 2; xi++) {
                float lx = xi == 0 ? -0.92f : 0.92f;
                for (int zi = 0; zi < 2; zi++) {
                    float lz = zi == 0 ? -2.13f : 2.13f;
                    float rx = lx * cr - ly * sr;
                    float ry = lx * sr + ly * cr;
                    float py = ry * cp - lz * sp;
                    float pz = ry * sp + lz * cp;
                    float wx = car.x + cy * rx - sy * pz;
                    float wz = car.z + sy * rx + cy * pz;
                    float penetration = RoadNetwork.drivingSurfaceHeight(wx, wz, car.y)
                            + 0.035f - (car.y + py);
                    if (penetration > maxPenetration) {
                        maxPenetration = penetration;
                        hitLX = lx;
                        hitLY = ly;
                        hitLZ = lz;
                    }
                }
            }
        }
        if (maxPenetration <= 0f) return;
        float pointVy = car.vy - hitLZ * car.pitchRate + hitLX * car.rollRate;
        float incoming = Math.max(0f, -pointVy);
        float normal = clamp(maxPenetration * 78000f + incoming * 11000f, 0f, 90000f);
        car.vy += normal / spec.mass * dt;
        car.pitchRate += -hitLZ * normal / spec.pitchInertia * dt;
        car.rollRate += hitLX * normal / spec.rollInertia * dt;
        car.y += Math.min(maxPenetration * 0.35f, 0.08f);
        if (incoming > 3.1f && car.bodyImpactCooldown <= 0f) {
            float depth = clamp((incoming - 2.5f) * 0.029f, 0.035f, 0.38f);
            addDamage(hitLX, hitLY, hitLZ, 0f, 1f, 0f, depth, incoming);
            if (hitLY > 0.3f) car.glassDamage = clamp(car.glassDamage + incoming * 0.085f, 0f, 1f);
            car.bodyImpactCooldown = 0.22f;
        }
    }

    /** Smooth analytical collision against Nürburgring GP Armco barriers and pit walls. */
    private void collideCircuitBarriers() {
        VehicleSpec spec = vehicleSpec();
        float c = (float) Math.cos(car.yaw), s = (float) Math.sin(car.yaw);
        float maxPen = 0f;
        float hitNX = 0f, hitNZ = 0f, hitLX = 0f, hitLZ = 0f;

        // Check all 4 body corners + front/rear centers + car center so no edge clips through
        float[] testLX = { -0.94f, 0.94f, -0.94f, 0.94f, 0f, 0f, 0f };
        float[] testLZ = {
                -spec.bodyFrontZ * 0.94f, -spec.bodyFrontZ * 0.94f,
                spec.bodyRearZ * 0.94f, spec.bodyRearZ * 0.94f,
                -spec.bodyFrontZ * 0.98f, spec.bodyRearZ * 0.98f,
                0f
        };
        float[] testRad = { 0.28f, 0.28f, 0.28f, 0.28f, 0.36f, 0.36f, 0.90f };
        for (int ci = 0; ci < testLX.length; ci++) {
            float lx = testLX[ci], lz = testLZ[ci];
            float wx = car.x + c * lx - s * lz;
            float wz = car.z + s * lx + c * lz;
            if (NurburgringGpTrack.sampleBarrierCollision(wx, wz, car.x, testRad[ci], simTrackQuery, barrierHit)) {
                if (barrierHit[2] > maxPen) {
                    maxPen = barrierHit[2];
                    hitNX = barrierHit[0];
                    hitNZ = barrierHit[1];
                    hitLX = lx;
                    hitLZ = lz;
                }
            }
        }
        if (maxPen <= 0f) return;

        car.x += hitNX * (maxPen + 0.012f);
        car.z += hitNZ * (maxPen + 0.012f);

        float rx = c * hitLX - s * hitLZ;
        float rz = s * hitLX + c * hitLZ;
        float ptVx = car.vx - car.yawRate * rz;
        float ptVz = car.vz + car.yawRate * rx;
        float vn = ptVx * hitNX + ptVz * hitNZ;
        if (vn < 0f) {
            float impact = -vn;
            float bounce = impact > 10f ? 0.22f : 0.30f;
            float cross = rx * hitNZ - rz * hitNX;
            float invEffMass = 1f / spec.mass + (cross * cross) / spec.yawInertia;
            float impulse = (1f + bounce) * impact / invEffMass;
            car.vx += hitNX * impulse / spec.mass;
            car.vz += hitNZ * impulse / spec.mass;
            car.yawRate += cross * impulse / spec.yawInertia;

            // Tangential rail scrape friction
            float tx = -hitNZ, tz = hitNX;
            float vt = car.vx * tx + car.vz * tz;
            float scrape = Math.min(Math.abs(vt), impact * 0.24f);
            car.vx -= Math.signum(vt) * tx * scrape;
            car.vz -= Math.signum(vt) * tz * scrape;

            if (impact > 2.4f && car.bodyImpactCooldown <= 0f) {
                float localNX = c * hitNX + s * hitNZ;
                float localNZ = -s * hitNX + c * hitNZ;
                float depth = clamp((impact - 2.0f) * 0.032f, 0.03f, 0.44f);
                addDamage(hitLX, -0.05f, hitLZ, localNX, 0f, localNZ, depth, impact);
                car.bodyImpactCooldown = 0.16f;
            }
        }
    }

    /** Steps Track Day / Race Pace AI cars lapping the Nürburgring GP circuit. */
    private void updateCircuitTraffic(float dt) {
        float wetness = weather.asphaltWetness();
        float wetFactor = 1f - 0.18f * wetness;
        float lapLen = NurburgringGpTrack.LAP_LENGTH;
        boolean racePace = trafficMode == TRAFFIC_MODE_FAST;
        float accelCap = racePace ? 9.6f : 7.2f;
        float brakeCap = (racePace ? 15.5f : 12.2f) * wetFactor;

        for (int i = 0; i < trafficCars.length; i++) {
            TrafficCar traffic = trafficCars[i];
            if (!traffic.active) continue;
            float prevSpeedKmh = traffic.speedKmh;
            float prevX = traffic.x, prevZ = traffic.z;

            // Keep circuitS synced to actual car position (recovers smoothly after bumps!)
            NurburgringGpTrack.query(traffic.x, traffic.z, simTrackQuery);
            if (simTrackQuery.nearTrack) {
                traffic.circuitS = simTrackQuery.s;
                traffic.circuitLaneOffset = simTrackQuery.signedOffset;
            }

            float curSpeed = Math.max(0f, (float) Math.hypot(traffic.vx, traffic.vz));
            float lookahead = clamp(18f + curSpeed * 0.65f, 16f, 52f);
            float sampleS = NurburgringGpTrack.wrapDistance(traffic.circuitS + lookahead);
            float halfW = NurburgringGpTrack.halfWidthAtDistance(sampleS);
            float racingOff = NurburgringGpTrack.racingOffsetAtDistance(sampleS);

            // Base desired lateral offset blends racing line with individual driver lane
            float lineWeight = racePace ? 0.85f : 0.62f;
            float desiredOff = racingOff * lineWeight + traffic.circuitTargetLane * (1f - lineWeight);

            // Multi-horizon braking envelope: look ahead along real stopping distance so AI
            // brakes smoothly at true braking markers for hairpins and chicanes.
            float usableBrake = brakeCap * 0.78f;
            float brakeDist1 = clamp(lookahead + 16f, 28f, 90f);
            float brakeDist2 = clamp(curSpeed * curSpeed / Math.max(4f, 2f * usableBrake) + 12f,
                    brakeDist1 + 14f, 165f);
            NurburgringGpTrack.sampleAlong(NurburgringGpTrack.wrapDistance(traffic.circuitS + brakeDist1),
                    0f, circuitSample);
            float futureSpeed1 = circuitSample[4] * traffic.circuitPace * wetFactor;
            float brakeEnv1 = (float) Math.sqrt(futureSpeed1 * futureSpeed1
                    + 2f * usableBrake * Math.max(4f, brakeDist1 - 8f));
            NurburgringGpTrack.sampleAlong(NurburgringGpTrack.wrapDistance(traffic.circuitS + brakeDist2),
                    0f, circuitSample);
            float futureSpeed2 = circuitSample[4] * traffic.circuitPace * wetFactor;
            float brakeEnv2 = (float) Math.sqrt(futureSpeed2 * futureSpeed2
                    + 2f * usableBrake * Math.max(8f, brakeDist2 - 12f));
            float approachingCorner = Math.max(0f, curSpeed - Math.min(futureSpeed1, futureSpeed2));

            // 360-degree racecraft surround awareness: player, remote MP peers, and AI cars.
            float speedLimit = 999f;
            float aheadLimit = clamp(28f + curSpeed * 1.55f, 28f, 84f);
            float passBias = 0f;
            boolean leftSideBusy = false;
            boolean rightSideBusy = false;
            float minSafeOff = -(halfW - 2.0f);
            float maxSafeOff = halfW - 2.0f;
            boolean drafting = false;
            boolean defendingInside = false;
            float fX = (float) Math.sin(traffic.yaw), fZ = -(float) Math.cos(traffic.yaw);
            float rX = -fZ, rZ = fX;

            int totalActors = 1 + remotePlayers.length + trafficCars.length;
            for (int j = 0; j < totalActors; j++) {
                float ox, oz, ovx, ovz;
                if (j == 0) {
                    ox = car.x; oz = car.z; ovx = car.vx; ovz = car.vz;
                } else if (j <= remotePlayers.length) {
                    RemotePlayer rp = remotePlayers[j - 1];
                    if (!rp.active) continue;
                    ox = rp.x; oz = rp.z; ovx = rp.vx; ovz = rp.vz;
                } else {
                    int aiIdx = j - 1 - remotePlayers.length;
                    if (aiIdx == i || !trafficCars[aiIdx].active) continue;
                    ox = trafficCars[aiIdx].x; oz = trafficCars[aiIdx].z;
                    ovx = trafficCars[aiIdx].vx; ovz = trafficCars[aiIdx].vz;
                }
                float dx = ox - traffic.x, dz = oz - traffic.z;
                if (dx * dx + dz * dz > aheadLimit * aheadLimit) continue;
                float ahead = dx * fX + dz * fZ;
                float side = dx * rX + dz * rZ;
                float otherFwd = Math.max(0f, ovx * fX + ovz * fZ);

                // Side-by-side wheel-to-wheel awareness: always leave a car's width!
                if (ahead > -5.8f && ahead < 5.4f && Math.abs(side) < 4.2f) {
                    if (side < 0f) {
                        leftSideBusy = true;
                        float otherOff = traffic.circuitLaneOffset + side;
                        minSafeOff = Math.max(minSafeOff, otherOff + 2.85f);
                    } else {
                        rightSideBusy = true;
                        float otherOff = traffic.circuitLaneOffset + side;
                        maxSafeOff = Math.min(maxSafeOff, otherOff - 2.85f);
                    }
                }

                // Rear-mirror awareness: defend inside approaching a corner in race mode.
                if (racePace && ahead < -5.2f && ahead > -22f && Math.abs(side) < 3.2f
                        && otherFwd > curSpeed + 1.8f && approachingCorner > 4.5f) {
                    defendingInside = true;
                }

                // Forward traffic: drafting, smart side selection, and collision-safe braking.
                if (ahead > 2.5f && ahead < aheadLimit && Math.abs(side) < 3.8f) {
                    if (ahead > 6f && ahead < 28f && Math.abs(side) < 2.0f && otherFwd > 22f) {
                        drafting = true;
                    }
                    if (Math.abs(side) < 2.45f) {
                        float leftRoom = (halfW - 2.0f) + traffic.circuitLaneOffset;
                        float rightRoom = (halfW - 2.0f) - traffic.circuitLaneOffset;
                        boolean canLeft = !leftSideBusy && leftRoom > 2.8f;
                        boolean canRight = !rightSideBusy && rightRoom > 2.8f;
                        if (side >= 0f && canLeft) passBias = -3.1f;
                        else if (side < 0f && canRight) passBias = 3.1f;
                        else if (canLeft && !canRight) passBias = -3.1f;
                        else if (canRight && !canLeft) passBias = 3.1f;
                        else if (canLeft || canRight) passBias = leftRoom > rightRoom ? -3.1f : 3.1f;

                        // Stopping-distance speed cap when closing on a slower or stopped car.
                        float closing = curSpeed - otherFwd;
                        if (ahead < 22f || (closing > 4f && ahead < 42f)) {
                            float clearance = Math.max(0.5f, ahead - 7.5f);
                            float stopCap = (float) Math.sqrt(otherFwd * otherFwd
                                    + 2f * usableBrake * clearance);
                            float follow = Math.max(0f, otherFwd + (ahead - 8.5f) * 1.25f);
                            speedLimit = Math.min(speedLimit, Math.min(follow, stopCap));
                        }
                    }
                }
            }

            if (passBias != 0f) {
                desiredOff = traffic.circuitLaneOffset + passBias;
                traffic.circuitPassTimer = 1.45f;
            } else if (defendingInside && !leftSideBusy && !rightSideBusy) {
                float insideOff = racingOff >= 0f
                        ? Math.min(halfW - 2.4f, racingOff + 1.8f)
                        : Math.max(-(halfW - 2.4f), racingOff - 1.8f);
                desiredOff = desiredOff * 0.45f + insideOff * 0.55f;
            } else if (traffic.circuitPassTimer > 0f) {
                traffic.circuitPassTimer = Math.max(0f, traffic.circuitPassTimer - dt);
                desiredOff = traffic.circuitLaneOffset;
            }
            if (minSafeOff <= maxSafeOff) {
                desiredOff = clamp(desiredOff, minSafeOff, maxSafeOff);
            } else {
                desiredOff = clamp((minSafeOff + maxSafeOff) * 0.5f, -(halfW - 2.0f), halfW - 2.0f);
            }

            NurburgringGpTrack.sampleAlong(sampleS, desiredOff, circuitSample);
            float tx = circuitSample[0] - traffic.x;
            float tz = circuitSample[1] - traffic.z;
            float wantedYaw = (float) Math.atan2(tx, -tz);
            float yawErr = wrapAngle(wantedYaw - traffic.yaw);
            traffic.yaw = wrapAngle(traffic.yaw + clamp(yawErr * 4.4f, -2.8f, 2.8f) * dt);

            float fwdX = (float) Math.sin(traffic.yaw);
            float fwdZ = -(float) Math.cos(traffic.yaw);

            // Corner target speed combining current segment, lookahead, and braking envelope.
            float cornerTarget = Math.min(
                    simTrackQuery.nearTrack ? simTrackQuery.targetSpeed : 32f,
                    circuitSample[4]);
            float draftMul = drafting ? 1.055f : 1f;
            float offLinePenalty = (leftSideBusy || rightSideBusy) && approachingCorner > 3f ? 0.93f : 1f;
            float desiredSpeed = cornerTarget * traffic.circuitPace * wetFactor * draftMul * offLinePenalty
                    * (1f - 0.52f * traffic.damage);
            desiredSpeed = Math.min(desiredSpeed, Math.min(brakeEnv1, brakeEnv2));
            if (Math.abs(yawErr) > 0.35f) desiredSpeed *= 0.72f;
            desiredSpeed = Math.min(desiredSpeed, speedLimit);
            desiredSpeed = clamp(desiredSpeed, 4f, racePace ? 69f : 56f);

            float fwdSpeed = traffic.vx * fwdX + traffic.vz * fwdZ;
            float stepV = clamp(desiredSpeed - fwdSpeed, -brakeCap * dt, accelCap * dt);
            float nextSpeed = Math.max(0f, fwdSpeed + stepV);
            traffic.vx += clamp(nextSpeed * fwdX - traffic.vx, -16f * dt, 16f * dt);
            traffic.vz += clamp(nextSpeed * fwdZ - traffic.vz, -16f * dt, 16f * dt);
            traffic.x += traffic.vx * dt;
            traffic.z += traffic.vz * dt;

            // Keep AI inside barriers if bumped wide
            if (NurburgringGpTrack.sampleBarrierCollision(traffic.x, traffic.z, 1.05f, simTrackQuery, barrierHit)) {
                traffic.x += barrierHit[0] * (barrierHit[2] + 0.02f);
                traffic.z += barrierHit[1] * (barrierHit[2] + 0.02f);
                float vn = traffic.vx * barrierHit[0] + traffic.vz * barrierHit[1];
                if (vn < 0f) {
                    traffic.vx -= barrierHit[0] * vn * 1.25f;
                    traffic.vz -= barrierHit[1] * vn * 1.25f;
                }
            }

            // 3D elevation, pitch & banking roll on the circuit
            NurburgringGpTrack.query(traffic.x, traffic.z, simTrackQuery);
            traffic.y = simTrackQuery.surfaceY + 1.075f;
            float hAhead = NurburgringGpTrack.terrainHeight(
                    traffic.x + fwdX * 1.8f, traffic.z + fwdZ * 1.8f, simTrackQuery);
            float hBehind = NurburgringGpTrack.terrainHeight(
                    traffic.x - fwdX * 1.8f, traffic.z - fwdZ * 1.8f, simTrackQuery);
            float targetPitch = clamp((float) Math.atan2(hAhead - hBehind, 3.6f), -0.25f, 0.25f);
            float bankRX = -fwdZ, bankRZ = fwdX;
            float hRight = NurburgringGpTrack.terrainHeight(
                    traffic.x + bankRX * 0.9f, traffic.z + bankRZ * 0.9f, simTrackQuery);
            float hLeft = NurburgringGpTrack.terrainHeight(
                    traffic.x - bankRX * 0.9f, traffic.z - bankRZ * 0.9f, simTrackQuery);
            float targetRoll = clamp((float) Math.atan2(hLeft - hRight, 1.8f), -0.22f, 0.22f);
            traffic.pitch += (targetPitch - traffic.pitch) * Math.min(1f, dt * 12f);
            traffic.roll += (targetRoll - traffic.roll) * Math.min(1f, dt * 12f);

            float signedFwd = traffic.vx * fwdX + traffic.vz * fwdZ;
            traffic.wheelSpin += signedFwd / WHEEL_RADIUS * dt;
            traffic.speedKmh = signedFwd * 3.6f;
            traffic.circuitS = NurburgringGpTrack.wrapDistance(
                    simTrackQuery.nearTrack ? simTrackQuery.s : traffic.circuitS + signedFwd * dt);
            traffic.updateBrakeLight(prevSpeedKmh, prevX, prevZ, dt);
        }
    }

    /** A hard landing below the overpass hits its underside instead of tunnelling onto the deck. */
    private void collideBridgeUnderside() {
        float deck = RoadNetwork.bridgeDeckHeight(car.x, car.z);
        if (Float.isNaN(deck) || deck < 4f || car.y > deck - .6f) return;
        float underside = deck - .42f;
        float roof = car.y + .83f;
        if (roof < underside || car.vy <= 0f) return;
        float incoming = car.vy;
        car.y = underside - .83f;
        car.vy = -Math.min(1.5f, incoming * .16f);
        if (incoming > 3f && car.bodyImpactCooldown <= 0f) {
            addDamage(0f, .75f, 0f, 0f, -1f, 0f,
                    clamp((incoming - 2.5f) * .032f, .03f, .35f), incoming);
            car.glassDamage = clamp(car.glassDamage + incoming * .048f, 0f, 1f);
            car.bodyImpactCooldown = .22f;
        }
    }

    /** The small facility props use swept pairs plus one overlap cleanup pass. */
    private void collideMovableObstaclePairs() {
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < OBSTACLES.length; i++) {
                Obstacle a = OBSTACLES[i];
                if (!a.active || !a.movable()) continue;
                for (int j = i + 1; j < OBSTACLES.length; j++) {
                    Obstacle b = OBSTACLES[j];
                    if (!b.active || !b.movable()) continue;
                    collideMovableObstaclePair(a, b, pass == 0);
                }
            }
        }
    }

    private void collideMovableObstaclePair(Obstacle a, Obstacle b, boolean swept) {
        float aBottom = terrainHeight(a.x, a.z);
        float bBottom = terrainHeight(b.x, b.z);
        if (aBottom > bBottom + b.height || bBottom > aBottom + a.height) return;
        float halfX = (a.width + b.width) * .5f;
        float halfZ = (a.depth + b.depth) * .5f;
        float toX = a.x - b.x, toZ = a.z - b.z;
        float fromX = swept ? a.previousX - b.previousX : toX;
        float fromZ = swept ? a.previousZ - b.previousZ : toZ;
        if (Math.max(fromX, toX) < -halfX || Math.min(fromX, toX) > halfX
                || Math.max(fromZ, toZ) < -halfZ || Math.min(fromZ, toZ) > halfZ)
            return;
        float nx, nz, separation;
        if (!swept || Math.abs(fromX) < halfX && Math.abs(fromZ) < halfZ) {
            if (Math.abs(toX) >= halfX || Math.abs(toZ) >= halfZ) return;
            // The player may have nudged a prop inside another after its static sweep.
            float overlapX = halfX - Math.abs(toX);
            float overlapZ = halfZ - Math.abs(toZ);
            if (overlapX < overlapZ) {
                nx = toX < 0f ? -1f : 1f;
                nz = 0f;
                separation = overlapX + .006f;
            } else {
                nx = 0f;
                nz = toZ < 0f ? -1f : 1f;
                separation = overlapZ + .006f;
            }
        } else {
            float travelX = toX - fromX, travelZ = toZ - fromZ;
            float nearX = Float.NEGATIVE_INFINITY, farX = Float.POSITIVE_INFINITY;
            float nearZ = Float.NEGATIVE_INFINITY, farZ = Float.POSITIVE_INFINITY;
            float normalX = 0f, normalZ = 0f;
            if (travelX > 1e-6f) {
                nearX = (-halfX - fromX) / travelX;
                farX = (halfX - fromX) / travelX;
                normalX = -1f;
            } else if (travelX < -1e-6f) {
                nearX = (halfX - fromX) / travelX;
                farX = (-halfX - fromX) / travelX;
                normalX = 1f;
            } else if (fromX < -halfX || fromX > halfX) return;
            if (travelZ > 1e-6f) {
                nearZ = (-halfZ - fromZ) / travelZ;
                farZ = (halfZ - fromZ) / travelZ;
                normalZ = -1f;
            } else if (travelZ < -1e-6f) {
                nearZ = (halfZ - fromZ) / travelZ;
                farZ = (-halfZ - fromZ) / travelZ;
                normalZ = 1f;
            } else if (fromZ < -halfZ || fromZ > halfZ) return;
            float hitTime = Math.max(nearX, nearZ);
            if (hitTime < 0f || hitTime > 1f || hitTime > Math.min(farX, farZ)) return;
            nx = nearX > nearZ ? normalX : 0f;
            nz = nearZ >= nearX ? normalZ : 0f;
            a.x = a.previousX + (a.x - a.previousX) * hitTime;
            a.z = a.previousZ + (a.z - a.previousZ) * hitTime;
            b.x = b.previousX + (b.x - b.previousX) * hitTime;
            b.z = b.previousZ + (b.z - b.previousZ) * hitTime;
            separation = .006f;
        }
        float invA = 1f / a.mass(), invB = 1f / b.mass();
        float inverseSum = invA + invB;
        a.x += nx * separation * invA / inverseSum;
        a.z += nz * separation * invA / inverseSum;
        b.x -= nx * separation * invB / inverseSum;
        b.z -= nz * separation * invB / inverseSum;
        float inward = (a.vx - b.vx) * nx + (a.vz - b.vz) * nz;
        if (inward >= 0f) return;
        // Extreme one-slice impacts shed excess energy instead of launching a prop.
        if (inward < -36f) {
            float excess = -36f - inward;
            a.vx += excess * nx;
            a.vz += excess * nz;
            inward = -36f;
        }
        float impulse = -(1.16f) * inward / inverseSum;
        a.vx += impulse * invA * nx;
        a.vz += impulse * invA * nz;
        b.vx -= impulse * invB * nx;
        b.vz -= impulse * invB * nz;
        boundConeVelocity(a);
        boundConeVelocity(b);
    }

    private static void boundConeVelocity(Obstacle obstacle) {
        if (obstacle.kind != Obstacle.CONE) return;
        float speedSquared = obstacle.vx * obstacle.vx + obstacle.vz * obstacle.vz;
        if (speedSquared > 35f * 35f) {
            float scale = 35f / (float) Math.sqrt(speedSquared);
            obstacle.vx *= scale;
            obstacle.vz *= scale;
        }
    }

    private void moveObstacle(Obstacle obstacle, float dt) {
        if (!obstacle.active || !obstacle.movable()) return;
        obstacle.previousX = obstacle.x;
        obstacle.previousZ = obstacle.z;
        obstacle.debrisImpactCooldown = Math.max(0f, obstacle.debrisImpactCooldown - dt);
        float fromX = obstacle.x, fromZ = obstacle.z;
        float remaining = dt;
        float propBottom = terrainHeight(fromX, fromZ);
        // The movable facility props use axis-aligned footprints. Sweep
        // their centers through expanded fixed footprints so a fast prop cannot
        // skip a thin rail or wall between physics slices.
        for (int contact = 0; contact < 3; contact++) {
            float toX = fromX + obstacle.vx * remaining;
            float toZ = fromZ + obstacle.vz * remaining;
            float travelX = toX - fromX, travelZ = toZ - fromZ;
            float bestTime = Float.POSITIVE_INFINITY;
            float bestX = toX, bestZ = toZ, bestNX = 0f, bestNZ = 0f;
            for (Obstacle fixed : OBSTACLES) {
                if (fixed == obstacle || !fixed.active || fixed.movable()) continue;
                float minX = fixed.x - (fixed.width + obstacle.width) * .5f;
                float maxX = fixed.x + (fixed.width + obstacle.width) * .5f;
                float minZ = fixed.z - (fixed.depth + obstacle.depth) * .5f;
                float maxZ = fixed.z + (fixed.depth + obstacle.depth) * .5f;
                if (Math.max(fromX, toX) < minX || Math.min(fromX, toX) > maxX
                        || Math.max(fromZ, toZ) < minZ || Math.min(fromZ, toZ) > maxZ)
                    continue;
                float fixedBottom = terrainHeight(fixed.x, fixed.z);
                if (propBottom + obstacle.height < fixedBottom
                        || propBottom > fixedBottom + fixed.height) continue;

                float hitTime, hitX, hitZ, nx, nz;
                if (fromX > minX && fromX < maxX && fromZ > minZ && fromZ < maxZ) {
                    // Car contact can put a light prop slightly into a wall.
                    // Recover to its closest open face before the next sweep.
                    float push = fromX - minX;
                    nx = -1f; nz = 0f;
                    hitX = minX - .004f; hitZ = fromZ;
                    if (maxX - fromX < push) {
                        push = maxX - fromX;
                        nx = 1f; nz = 0f;
                        hitX = maxX + .004f;
                    }
                    if (fromZ - minZ < push) {
                        push = fromZ - minZ;
                        nx = 0f; nz = -1f;
                        hitX = fromX; hitZ = minZ - .004f;
                    }
                    if (maxZ - fromZ < push) {
                        nx = 0f; nz = 1f;
                        hitX = fromX; hitZ = maxZ + .004f;
                    }
                    hitTime = 0f;
                } else {
                    float nearX = Float.NEGATIVE_INFINITY, farX = Float.POSITIVE_INFINITY;
                    float nearZ = Float.NEGATIVE_INFINITY, farZ = Float.POSITIVE_INFINITY;
                    float normalX = 0f, normalZ = 0f;
                    if (travelX > 1e-6f) {
                        nearX = (minX - fromX) / travelX;
                        farX = (maxX - fromX) / travelX;
                        normalX = -1f;
                    } else if (travelX < -1e-6f) {
                        nearX = (maxX - fromX) / travelX;
                        farX = (minX - fromX) / travelX;
                        normalX = 1f;
                    } else if (fromX < minX || fromX > maxX) continue;
                    if (travelZ > 1e-6f) {
                        nearZ = (minZ - fromZ) / travelZ;
                        farZ = (maxZ - fromZ) / travelZ;
                        normalZ = -1f;
                    } else if (travelZ < -1e-6f) {
                        nearZ = (maxZ - fromZ) / travelZ;
                        farZ = (minZ - fromZ) / travelZ;
                        normalZ = 1f;
                    } else if (fromZ < minZ || fromZ > maxZ) continue;
                    hitTime = Math.max(nearX, nearZ);
                    if (hitTime < 0f || hitTime > 1f
                            || hitTime > Math.min(farX, farZ)) continue;
                    if (nearX > nearZ) {
                        nx = normalX; nz = 0f;
                    } else {
                        nx = 0f; nz = normalZ;
                    }
                    hitX = fromX + travelX * hitTime + nx * .004f;
                    hitZ = fromZ + travelZ * hitTime + nz * .004f;
                }
                if (hitTime < bestTime) {
                    bestTime = hitTime;
                    bestX = hitX; bestZ = hitZ;
                    bestNX = nx; bestNZ = nz;
                }
            }
            obstacle.x = bestX;
            obstacle.z = bestZ;
            if (bestTime == Float.POSITIVE_INFINITY) break;
            float inward = obstacle.vx * bestNX + obstacle.vz * bestNZ;
            if (inward < 0f) {
                float bounce = obstacle.kind == Obstacle.BARREL ? .25f
                        : obstacle.kind == Obstacle.CONE ? .10f : .16f;
                obstacle.vx = (obstacle.vx - inward * bestNX) * .82f
                        - inward * bounce * bestNX;
                obstacle.vz = (obstacle.vz - inward * bestNZ) * .82f
                        - inward * bounce * bestNZ;
            }
            remaining *= 1f - bestTime;
            if (remaining < 1e-5f) break;
            fromX = obstacle.x;
            fromZ = obstacle.z;
        }
        float damping = Math.max(0f, 1f - dt
                * (obstacle.kind == Obstacle.CONE ? 6.5f : 2.8f));
        obstacle.vx *= damping;
        obstacle.vz *= damping;
        if (Math.abs(obstacle.vx) < 0.02f) obstacle.vx = 0f;
        if (Math.abs(obstacle.vz) < 0.02f) obstacle.vz = 0f;
    }

    private void collideObstacle(Obstacle obstacle) {
        if (!obstacle.active) return;
        VehicleSpec spec = vehicleSpec();
        float dx = car.x - obstacle.x, dz = car.z - obstacle.z;
        if (Math.abs(dx) > obstacle.width * 0.5f + spec.bodyBoundRadius
                || Math.abs(dz) > obstacle.depth * 0.5f + spec.bodyBoundRadius) return;
        float ground = terrainHeight(obstacle.x, obstacle.z);
        if (car.y - 0.45f > ground + obstacle.height + 0.12f) return;
        float c = (float) Math.cos(car.yaw), s = (float) Math.sin(car.yaw);
        float halfX = obstacle.width * 0.5f, halfZ = obstacle.depth * 0.5f;
        float bestOverlap = Float.MAX_VALUE, normalX = 0f, normalZ = 0f;
        for (int axis = 0; axis < 4; axis++) {
            float ax = axis == 0 ? 1f : axis == 1 ? 0f : axis == 2 ? c : s;
            float az = axis == 0 ? 0f : axis == 1 ? 1f : axis == 2 ? s : -c;
            float center = (dx - s * spec.bodyCenterZ) * ax
                    + (dz + c * spec.bodyCenterZ) * az;
            float carRadius = 0.96f * Math.abs(c * ax + s * az)
                    + spec.bodyHalfLength * Math.abs(s * ax - c * az);
            float obstacleRadius = halfX * Math.abs(ax) + halfZ * Math.abs(az);
            float overlap = carRadius + obstacleRadius - Math.abs(center);
            if (overlap <= 0f) return;
            if (overlap < bestOverlap) {
                bestOverlap = overlap;
                float sign = center >= 0f ? 1f : -1f;
                normalX = ax * sign;
                normalZ = az * sign;
            }
        }

        if (isBreakableRoadside(obstacle.kind)) {
            float closingSpeed = -((car.vx - obstacle.vx) * normalX
                    + (car.vz - obstacle.vz) * normalZ);
            float yieldSpeed = roadsideYieldSpeed(obstacle.kind);
            if (closingSpeed > yieldSpeed) {
                obstacle.integrity -= (closingSpeed - yieldSpeed)
                        * roadsideWeakness(obstacle.kind);
                if (obstacle.integrity <= 0f) {
                    obstacle.integrity = 0f;
                    obstacle.active = false;
                    float resistance = roadsideBreakResistance(obstacle.kind);
                    car.vx *= resistance;
                    car.vz *= resistance;
                    float localNX = c * normalX + s * normalZ;
                    float localNZ = -s * normalX + c * normalZ;
                    float centerX = c * (obstacle.x - car.x)
                            + s * (obstacle.z - car.z);
                    float centerZ = -s * (obstacle.x - car.x)
                            + c * (obstacle.z - car.z);
                    addDamage(clamp(centerX, -.96f, .96f), -.12f,
                            clamp(centerZ, -spec.bodyFrontZ, spec.bodyRearZ),
                            localNX, 0f, localNZ,
                            clamp((closingSpeed - yieldSpeed) * .006f, .015f, .20f),
                            closingSpeed * (obstacle.kind == Obstacle.GUARDRAIL ? .8f : .46f));
                    return;
                }
            }
        }

        float obstacleMass = obstacle.mass();
        float carMoveShare = obstacle.movable() ? obstacleMass / (spec.mass + obstacleMass) : 1f;
        car.x += normalX * (bestOverlap + 0.004f) * carMoveShare;
        car.z += normalZ * (bestOverlap + 0.004f) * carMoveShare;
        if (obstacle.movable()) {
            obstacle.x -= normalX * (bestOverlap + 0.004f) * (1f - carMoveShare);
            obstacle.z -= normalZ * (bestOverlap + 0.004f) * (1f - carMoveShare);
        }
        float localNX = c * normalX + s * normalZ;
        float localNZ = -s * normalX + c * normalZ;
        // A long rail can first meet a rotating corner even when the body
        // center is still. Restrict the contact point to the obstacle's span
        // in car coordinates, then choose the edge entering it fastest.
        float localObstacleX = -dx * c - dz * s;
        float localObstacleZ = dx * s - dz * c;
        float projectedHalfX = Math.abs(c) * halfX + Math.abs(s) * halfZ;
        float projectedHalfZ = Math.abs(s) * halfX + Math.abs(c) * halfZ;
        float minX = Math.max(-.96f, localObstacleX - projectedHalfX);
        float maxX = Math.min(.96f, localObstacleX + projectedHalfX);
        float minZ = Math.max(-spec.bodyFrontZ, localObstacleZ - projectedHalfZ);
        float maxZ = Math.min(spec.bodyRearZ, localObstacleZ + projectedHalfZ);
        float centerSpeed = (car.vx - obstacle.vx) * normalX
                + (car.vz - obstacle.vz) * normalZ;
        float hitX, hitZ;
        if (Math.abs(localNX) >= Math.abs(localNZ)) {
            hitX = clamp(-Math.signum(localNX) * .96f, minX, maxX);
            float angularSpan = Math.abs(car.yawRate * localNX * (maxZ - minZ));
            hitZ = angularSpan < Math.max(2f, Math.abs(centerSpeed) * .35f)
                    ? clamp(localObstacleZ, minZ, maxZ)
                    : -car.yawRate * localNX > 0f ? minZ : maxZ;
        } else {
            hitZ = clamp(localNZ >= 0f ? -spec.bodyFrontZ : spec.bodyRearZ,
                    minZ, maxZ);
            float angularSpan = Math.abs(car.yawRate * localNZ * (maxX - minX));
            hitX = angularSpan < Math.max(2f, Math.abs(centerSpeed) * .35f)
                    ? clamp(localObstacleX, minX, maxX)
                    : car.yawRate * localNZ > 0f ? minX : maxX;
        }
        float contactX = c * hitX - s * hitZ;
        float contactZ = s * hitX + c * hitZ;
        float momentArm = contactX * normalZ - contactZ * normalX;
        float relativeSpeed = (car.vx - obstacle.vx - car.yawRate * contactZ) * normalX
                + (car.vz - obstacle.vz + car.yawRate * contactX) * normalZ;
        if (relativeSpeed >= -0.25f) return;

        float inverseMass = 1f / spec.mass + momentArm * momentArm / spec.yawInertia;
        if (obstacle.movable()) inverseMass += 1f / obstacleMass;
        float impulse = -(1f + (obstacle.movable() ? 0.24f : 0.08f))
                * relativeSpeed / inverseMass;
        car.vx += impulse * normalX / spec.mass;
        car.vz += impulse * normalZ / spec.mass;
        car.yawRate = clamp(car.yawRate + impulse * momentArm / spec.yawInertia,
                -3.4f, 3.4f);
        if (obstacle.movable()) {
            obstacle.vx -= impulse * normalX / obstacleMass;
            obstacle.vz -= impulse * normalZ / obstacleMass;
            boundConeVelocity(obstacle);
            obstacle.integrity -= -relativeSpeed * (obstacle.kind == Obstacle.BARREL
                    ? .048f : obstacle.kind == Obstacle.CONE ? .004f : .032f);
            if (obstacle.integrity <= 0f) obstacle.active = false;
        }

        float impactSpeed = -relativeSpeed;
        float severity = impactSpeed * (obstacle.movable() ? 0.42f : 1f);
        if (severity > 2.1f) {
            float depth = clamp((severity - 1.7f) * 0.032f, 0.025f, 0.55f);
            // A vertical wall may strike the windscreen, but its horizontal
            // collision proxy does not establish a roof-first contact.
            addDamage(hitX, clamp(obstacle.height * 0.36f - 0.30f, -0.22f, 0.50f),
                    hitZ, localNX, 0f, localNZ, depth, severity);
        }
        car.vx *= 0.98f;
        car.vz *= 0.98f;
    }

    private static boolean isBreakableRoadside(int kind) {
        return kind == Obstacle.BREAKABLE_BARRIER
                || kind == Obstacle.ROAD_SIGN || kind == Obstacle.WOOD_FENCE
                || kind == Obstacle.LIGHT_POLE || kind == Obstacle.GUARDRAIL;
    }

    private static float roadsideYieldSpeed(int kind) {
        return kind == Obstacle.GUARDRAIL ? 8f
                : kind == Obstacle.LIGHT_POLE ? 4f : 3f;
    }

    private static float roadsideWeakness(int kind) {
        return kind == Obstacle.GUARDRAIL ? .055f
                : kind == Obstacle.LIGHT_POLE ? .075f
                : kind == Obstacle.ROAD_SIGN ? .17f
                : kind == Obstacle.WOOD_FENCE ? .15f : .19f;
    }

    private static float roadsideBreakResistance(int kind) {
        return kind == Obstacle.GUARDRAIL ? .80f
                : kind == Obstacle.LIGHT_POLE ? .84f : .92f;
    }

    private void updateLocalTraffic(TrafficCar traffic, float dt) {
        if (!traffic.active) return;
        float previousSpeedKmh = traffic.speedKmh;
        float previousX = traffic.x, previousZ = traffic.z;
        float[] route = traffic.route == 1 ? FACILITY_ROUTE
                : traffic.route == 3 ? SERVICE_ROUTE
                : traffic.route == 5 ? NORTH_FRONTAGE_ROUTE : REST_ROUTE;
        int target = traffic.waypoint * 2;
        float dx = route[target] - traffic.x;
        float dz = route[target + 1] - traffic.z;
        if (dx * dx + dz * dz < 5.76f) {
            traffic.waypoint = (traffic.waypoint + 1) % (route.length / 2);
            target = traffic.waypoint * 2;
            dx = route[target] - traffic.x;
            dz = route[target + 1] - traffic.z;
        }

        float wantedYaw = (float) Math.atan2(dx, -dz);
        float yawError = wrapAngle(wantedYaw - traffic.yaw);
        traffic.yaw = wrapAngle(traffic.yaw + clamp(yawError * 3.0f, -1.8f, 1.8f) * dt);
        float forwardX = (float) Math.sin(traffic.yaw);
        float forwardZ = -(float) Math.cos(traffic.yaw);
        float rightX = -forwardZ, rightZ = forwardX;
        float wetness = weather.asphaltWetness();
        float speedLimit = (traffic.route == 3 ? 14f
                : traffic.route == 5 ? 16f
                : traffic.route == 4 ? 6.2f
                : Math.abs(traffic.x) > 27f ? 4.6f : 8.5f) * traffic.localSpeedFactor;
        if (traffic.route == 3 && (traffic.z > 268f || traffic.z < -368f))
            speedLimit = Math.min(speedLimit, 3.4f);
        if (traffic.route == 5 && (traffic.z > 1200f || traffic.z < 400f))
            speedLimit = Math.min(speedLimit, 3.2f);
        if (traffic.route == 5 && Math.abs(yawError) > .30f)
            speedLimit = Math.min(speedLimit, 4.0f);
        if (traffic.route == 4 && Math.abs(yawError) > .32f)
            speedLimit = Math.min(speedLimit, 4.4f);
        speedLimit = TrafficPlanner.localRoadCruise(speedLimit, wetness);
        if (traffic.route == 1 && facilityJunctionBusy(traffic, forwardX)) {
            // Keep the nose outside the highway while a through car will
            // occupy the crossing. Once the sedan has entered, it continues
            // through instead of stopping across an active travel lane.
            float distanceToStop = Math.abs(traffic.x) - 14.5f;
            speedLimit = Math.min(speedLimit,
                    Math.max(0f, distanceToStop * 1.10f));
        }
        speedLimit *= 1f - 0.64f * traffic.damage;
        float forwardSpeed = traffic.vx * forwardX + traffic.vz * forwardZ;

        // Leave a gap behind traffic in the same lane while retaining physical contact when struck.
        float ahead = (car.x - traffic.x) * forwardX + (car.z - traffic.z) * forwardZ;
        float side = (car.x - traffic.x) * rightX + (car.z - traffic.z) * rightZ;
        if (ahead > 0f && ahead < 50f && Math.abs(side) < 2.3f) {
            speedLimit = TrafficPlanner.localRoadFollowingSpeed(speedLimit,
                    ahead, forwardSpeed,
                    car.vx * forwardX + car.vz * forwardZ, wetness);
        }
        for (RemotePlayer remote : remotePlayers) {
            if (!remote.active) continue;
            ahead = (remote.x - traffic.x) * forwardX + (remote.z - traffic.z) * forwardZ;
            side = (remote.x - traffic.x) * rightX + (remote.z - traffic.z) * rightZ;
            if (ahead > 0f && ahead < 50f && Math.abs(side) < 2.3f) {
                speedLimit = TrafficPlanner.localRoadFollowingSpeed(speedLimit,
                        ahead, forwardSpeed,
                        remote.vx * forwardX + remote.vz * forwardZ, wetness);
            }
        }
        for (TrafficCar other : trafficCars) {
            if (other == traffic || !other.active) continue;
            ahead = (other.x - traffic.x) * forwardX + (other.z - traffic.z) * forwardZ;
            side = (other.x - traffic.x) * rightX + (other.z - traffic.z) * rightZ;
            if (ahead > 0f && ahead < 50f && Math.abs(side) < 2.2f) {
                speedLimit = TrafficPlanner.localRoadFollowingSpeed(speedLimit,
                        ahead, forwardSpeed,
                        other.vx * forwardX + other.vz * forwardZ, wetness);
            }
        }
        float speedStep = clamp(speedLimit - forwardSpeed,
                -TrafficPlanner.localRoadBrake(wetness) * dt,
                TrafficPlanner.localRoadAcceleration(wetness) * dt);
        float wantedSpeed = Math.max(0f, forwardSpeed + speedStep);
        traffic.vx += clamp(wantedSpeed * forwardX - traffic.vx, -8f * dt, 8f * dt);
        traffic.vz += clamp(wantedSpeed * forwardZ - traffic.vz, -8f * dt, 8f * dt);
        traffic.x += traffic.vx * dt;
        traffic.z += traffic.vz * dt;
        traffic.wheelSpin += (traffic.vx * forwardX + traffic.vz * forwardZ) / WHEEL_RADIUS * dt;
        traffic.y = terrainHeight(traffic.x, traffic.z) + 1.075f;
        for (Obstacle obstacle : OBSTACLES) collideTrafficObstacle(traffic, obstacle);
        traffic.speedKmh = (traffic.vx * forwardX + traffic.vz * forwardZ) * 3.6f;
        traffic.updateBrakeLight(previousSpeedKmh, previousX, previousZ, dt);
    }

    /** Whether a facility sedan should wait for a through car at the highway. */
    private boolean facilityJunctionBusy(TrafficCar traffic, float forwardX) {
        if (Math.abs(traffic.x) <= 13.5f || Math.abs(traffic.x) >= 24f
                || Math.abs(traffic.z + 20f) > 9f
                || traffic.x * forwardX >= 0f) return false;
        float travelSign = traffic.x < 0f ? 1f : -1f;
        float forwardSpeed = Math.max(0f, traffic.vx * travelSign);
        float wetness = weather.asphaltWetness();
        float crossingSpeed = Math.max(2f, TrafficPlanner.localRoadCruise(
                8.5f * (1f - .64f * traffic.damage), wetness));
        for (TrafficCar other : trafficCars) {
            if (!other.active || (other.route != 0 && other.route != 2)) continue;
            float distance = (other.x - traffic.x) * travelSign;
            if (distance <= 0f || distance > 36f) continue;
            float arrival = localCrossingTime(distance, forwardSpeed,
                    crossingSpeed, TrafficPlanner.localRoadAcceleration(wetness));
            float predictedZ = other.z + other.vz * arrival;
            if (Math.abs(predictedZ - traffic.z) < 10f) return true;
        }
        // Also yield to the local player or multiplayer peers speeding through the highway crossing.
        if (Math.abs(car.x) < 12f && Math.abs(car.vz) > 4f) {
            float distance = (car.x - traffic.x) * travelSign;
            if (distance > 0f && distance <= 36f) {
                float arrival = localCrossingTime(distance, forwardSpeed,
                        crossingSpeed, TrafficPlanner.localRoadAcceleration(wetness));
                float predictedZ = car.z + car.vz * arrival;
                if (Math.abs(predictedZ - traffic.z) < 12f) return true;
            }
        }
        for (RemotePlayer remote : remotePlayers) {
            if (!remote.active || Math.abs(remote.x) >= 12f || Math.abs(remote.vz) <= 4f) continue;
            float distance = (remote.x - traffic.x) * travelSign;
            if (distance > 0f && distance <= 36f) {
                float arrival = localCrossingTime(distance, forwardSpeed,
                        crossingSpeed, TrafficPlanner.localRoadAcceleration(wetness));
                float predictedZ = remote.z + remote.vz * arrival;
                if (Math.abs(predictedZ - traffic.z) < 12f) return true;
            }
        }
        return false;
    }

    /** Time to reach one highway lane under the local car's acceleration cap. */
    private static float localCrossingTime(float distance, float speed,
                                           float limit, float acceleration) {
        speed = Math.min(speed, limit);
        float accelerationTime = (limit - speed) / acceleration;
        float accelerationDistance = (speed + limit) * .5f * accelerationTime;
        if (distance <= accelerationDistance)
            return ((float) Math.sqrt(speed * speed
                    + 2f * acceleration * distance) - speed) / acceleration;
        return accelerationTime + (distance - accelerationDistance) / limit;
    }

    /** Plans every highway car from one snapshot, then applies physical contacts. */
    private void updateHighwayTraffic(float dt) {
        for (int i = 0; i < trafficCars.length; i++) {
            TrafficCar traffic = trafficCars[i];
            if (traffic.route == 1 || traffic.route >= 3) continue;
            trafficPlanner.synchronize(i, traffic.x, traffic.z,
                    traffic.vx, traffic.vz, traffic.damage, traffic.active);
        }
        trafficPlanner.clearExternalActors();
        for (RemotePlayer remote : remotePlayers) {
            if (remote.active) {
                trafficPlanner.addExternalActor(remote.x, remote.z, remote.vx, remote.vz);
            }
        }
        trafficPlanner.setWetAsphalt(weather.asphaltWetness());
        trafficPlanner.step(dt, car.x, car.z, car.vx, car.vz);
        for (int i = 0; i < trafficCars.length; i++) {
            TrafficCar traffic = trafficCars[i];
            if (traffic.route == 1 || traffic.route >= 3 || !traffic.active) continue;
            float previousSpeedKmh = traffic.speedKmh;
            float previousX = traffic.x, previousZ = traffic.z;
            TrafficPlanner.Vehicle planned = trafficPlanner.vehicles[i];
            traffic.x = planned.x;
            traffic.z = planned.z;
            traffic.vx = planned.vx;
            traffic.vz = planned.vz;
            traffic.yaw = planned.yaw;
            traffic.speedKmh = planned.speedKmh;
            traffic.damage = planned.damage;
            traffic.paintIndex = planned.paintIndex;
            traffic.racer = planned.racer;
            traffic.racing = planned.racing;
            traffic.wheelSpin += planned.forwardSpeed() / WHEEL_RADIUS * dt;
            traffic.y = terrainHeight(traffic.x, traffic.z) + 1.075f;
            for (Obstacle obstacle : OBSTACLES) collideTrafficObstacle(traffic, obstacle);
            traffic.updateBrakeLight(previousSpeedKmh, previousX, previousZ, dt);
        }
    }

    private void collideTrafficObstacle(TrafficCar traffic, Obstacle obstacle) {
        if (!obstacle.active) return;
        if (obstacle.movable()) {
            collideTrafficMovableObstacle(traffic, obstacle);
            return;
        }
        float dx = traffic.x - obstacle.x, dz = traffic.z - obstacle.z;
        if (Math.abs(dx) > obstacle.width * 0.5f + 2.3f
                || Math.abs(dz) > obstacle.depth * 0.5f + 2.3f) return;
        float obstacleBottom = terrainHeight(obstacle.x, obstacle.z);
        if (traffic.y + .84f < obstacleBottom
                || traffic.y - .98f > obstacleBottom + obstacle.height) return;
        float c = (float) Math.cos(traffic.yaw), s = (float) Math.sin(traffic.yaw);
        float radiusX = 0.96f * Math.abs(c) + 2.12f * Math.abs(s);
        float radiusZ = 0.96f * Math.abs(s) + 2.12f * Math.abs(c);
        float overlapX = radiusX + obstacle.width * 0.5f - Math.abs(dx);
        float overlapZ = radiusZ + obstacle.depth * 0.5f - Math.abs(dz);
        if (overlapX <= 0f || overlapZ <= 0f) return;
        float nx, nz, overlap;
        if (overlapX < overlapZ) {
            nx = dx >= 0f ? 1f : -1f;
            nz = 0f;
            overlap = overlapX;
        } else {
            nx = 0f;
            nz = dz >= 0f ? 1f : -1f;
            overlap = overlapZ;
        }
        float impact = -(traffic.vx * nx + traffic.vz * nz);
        float yieldSpeed = roadsideYieldSpeed(obstacle.kind);
        if (isBreakableRoadside(obstacle.kind) && impact > yieldSpeed) {
            obstacle.integrity -= (impact - yieldSpeed)
                    * roadsideWeakness(obstacle.kind);
            if (obstacle.integrity <= 0f) {
                obstacle.integrity = 0f;
                obstacle.active = false;
                float resistance = roadsideBreakResistance(obstacle.kind);
                traffic.vx *= resistance;
                traffic.vz *= resistance;
                traffic.damage = clamp(traffic.damage + (impact - yieldSpeed) * .004f,
                        0f, 1f);
                return;
            }
        }
        traffic.x += nx * (overlap + 0.002f);
        traffic.z += nz * (overlap + 0.002f);
        if (impact > 0f) {
            traffic.vx += nx * impact * 1.08f;
            traffic.vz += nz * impact * 1.08f;
            if (impact > 2f) traffic.damage = clamp(traffic.damage + impact * 0.022f, 0f, 1f);
        }
    }

    /** Relative box sweep lets a fast AI car push a light prop without crossing it. */
    private void collideTrafficMovableObstacle(TrafficCar traffic, Obstacle obstacle) {
        float fromTrafficX = traffic.previousX, fromTrafficZ = traffic.previousZ;
        // Highway recycling is a relocation, not a 5 km physical sweep.
        float travelX = traffic.x - fromTrafficX, travelZ = traffic.z - fromTrafficZ;
        if (travelX * travelX + travelZ * travelZ > 64f) {
            fromTrafficX = traffic.x;
            fromTrafficZ = traffic.z;
        }
        float fromX = fromTrafficX - obstacle.previousX;
        float fromZ = fromTrafficZ - obstacle.previousZ;
        float toX = traffic.x - obstacle.x;
        float toZ = traffic.z - obstacle.z;
        float broadX = obstacle.width * .5f + 2.3f;
        float broadZ = obstacle.depth * .5f + 2.3f;
        if (Math.max(fromX, toX) < -broadX || Math.min(fromX, toX) > broadX
                || Math.max(fromZ, toZ) < -broadZ || Math.min(fromZ, toZ) > broadZ)
            return;
        float c = (float) Math.cos(traffic.yaw), s = (float) Math.sin(traffic.yaw);
        float halfX = .96f * Math.abs(c) + 2.12f * Math.abs(s)
                + obstacle.width * .5f;
        float halfZ = .96f * Math.abs(s) + 2.12f * Math.abs(c)
                + obstacle.depth * .5f;
        if (Math.max(fromX, toX) < -halfX || Math.min(fromX, toX) > halfX
                || Math.max(fromZ, toZ) < -halfZ || Math.min(fromZ, toZ) > halfZ)
            return;

        float nx, nz, separation;
        boolean startsInside = Math.abs(fromX) < halfX && Math.abs(fromZ) < halfZ;
        if (startsInside) {
            if (Math.abs(toX) >= halfX || Math.abs(toZ) >= halfZ) return;
            float obstacleBottom = terrainHeight(obstacle.x, obstacle.z);
            if (traffic.y + .84f < obstacleBottom
                    || traffic.y - .98f > obstacleBottom + obstacle.height) return;
            float overlapX = halfX - Math.abs(toX);
            float overlapZ = halfZ - Math.abs(toZ);
            if (overlapX < overlapZ) {
                nx = toX >= 0f ? 1f : -1f;
                nz = 0f;
                separation = overlapX + .006f;
            } else {
                nx = 0f;
                nz = toZ >= 0f ? 1f : -1f;
                separation = overlapZ + .006f;
            }
        } else {
            float relativeX = toX - fromX, relativeZ = toZ - fromZ;
            float nearX = Float.NEGATIVE_INFINITY, farX = Float.POSITIVE_INFINITY;
            float nearZ = Float.NEGATIVE_INFINITY, farZ = Float.POSITIVE_INFINITY;
            float normalX = 0f, normalZ = 0f;
            if (relativeX > 1e-6f) {
                nearX = (-halfX - fromX) / relativeX;
                farX = (halfX - fromX) / relativeX;
                normalX = -1f;
            } else if (relativeX < -1e-6f) {
                nearX = (halfX - fromX) / relativeX;
                farX = (-halfX - fromX) / relativeX;
                normalX = 1f;
            } else if (fromX < -halfX || fromX > halfX) return;
            if (relativeZ > 1e-6f) {
                nearZ = (-halfZ - fromZ) / relativeZ;
                farZ = (halfZ - fromZ) / relativeZ;
                normalZ = -1f;
            } else if (relativeZ < -1e-6f) {
                nearZ = (halfZ - fromZ) / relativeZ;
                farZ = (-halfZ - fromZ) / relativeZ;
                normalZ = 1f;
            } else if (fromZ < -halfZ || fromZ > halfZ) return;
            float hitTime = Math.max(nearX, nearZ);
            if (hitTime < 0f || hitTime > 1f || hitTime > Math.min(farX, farZ)) return;
            float hitTrafficY = traffic.previousY + (traffic.y - traffic.previousY) * hitTime;
            float hitPropX = obstacle.previousX + (obstacle.x - obstacle.previousX) * hitTime;
            float hitPropZ = obstacle.previousZ + (obstacle.z - obstacle.previousZ) * hitTime;
            float obstacleBottom = terrainHeight(hitPropX, hitPropZ);
            if (hitTrafficY + .84f < obstacleBottom
                    || hitTrafficY - .98f > obstacleBottom + obstacle.height) return;
            nx = nearX > nearZ ? normalX : 0f;
            nz = nearZ >= nearX ? normalZ : 0f;
            traffic.x = fromTrafficX + (traffic.x - fromTrafficX) * hitTime;
            traffic.z = fromTrafficZ + (traffic.z - fromTrafficZ) * hitTime;
            obstacle.x = hitPropX;
            obstacle.z = hitPropZ;
            separation = .006f;
        }

        float inverseTrafficMass = 1f / 1400f;
        float inversePropMass = 1f / obstacle.mass();
        float inverseSum = inverseTrafficMass + inversePropMass;
        traffic.x += nx * separation * inverseTrafficMass / inverseSum;
        traffic.z += nz * separation * inverseTrafficMass / inverseSum;
        obstacle.x -= nx * separation * inversePropMass / inverseSum;
        obstacle.z -= nz * separation * inversePropMass / inverseSum;
        float inward = (traffic.vx - obstacle.vx) * nx
                + (traffic.vz - obstacle.vz) * nz;
        if (inward >= 0f) return;
        // Shed exceptional one-slice energy before impulse exchange. A
        // legitimate road-speed contact retains its full relative speed.
        if (inward < -20f) {
            float excess = -20f - inward;
            traffic.vx += nx * excess;
            traffic.vz += nz * excess;
            inward = -20f;
        }
        float impulse = -1.16f * inward / inverseSum;
        traffic.vx += nx * impulse * inverseTrafficMass;
        traffic.vz += nz * impulse * inverseTrafficMass;
        obstacle.vx -= nx * impulse * inversePropMass;
        obstacle.vz -= nz * impulse * inversePropMass;
        boundConeVelocity(obstacle);
        float severity = -inward;
        obstacle.integrity -= severity * (obstacle.kind == Obstacle.BARREL ? .035f
                : obstacle.kind == Obstacle.CONE ? .004f : .024f);
        if (obstacle.integrity <= 0f) obstacle.active = false;
        if (severity > 3f) {
            traffic.damage = clamp(traffic.damage + (severity - 3f) * .005f, 0f, 1f);
        }
    }

    private void collideTraffic(TrafficCar traffic) {
        if (!traffic.active || Math.abs(car.y - traffic.y) > 1.65f) return;
        VehicleSpec spec = vehicleSpec();
        float dx = car.x - traffic.x, dz = car.z - traffic.z;
        if (dx * dx + dz * dz > 30f) return;
        float c = (float) Math.cos(car.yaw), s = (float) Math.sin(car.yaw);
        float tc = (float) Math.cos(traffic.yaw), ts = (float) Math.sin(traffic.yaw);
        float bestOverlap = Float.MAX_VALUE, nx = 0f, nz = 0f;
        for (int axis = 0; axis < 4; axis++) {
            float ax = axis == 0 ? c : axis == 1 ? s : axis == 2 ? tc : ts;
            float az = axis == 0 ? s : axis == 1 ? -c : axis == 2 ? ts : -tc;
            float center = (dx - s * spec.bodyCenterZ) * ax
                    + (dz + c * spec.bodyCenterZ) * az;
            float playerRadius = 0.96f * Math.abs(c * ax + s * az)
                    + spec.bodyHalfLength * Math.abs(s * ax - c * az);
            float npcRadius = 0.96f * Math.abs(tc * ax + ts * az)
                    + 2.12f * Math.abs(ts * ax - tc * az);
            float overlap = playerRadius + npcRadius - Math.abs(center);
            if (overlap <= 0f) return;
            if (overlap < bestOverlap) {
                bestOverlap = overlap;
                float sign = center >= 0f ? 1f : -1f;
                nx = ax * sign;
                nz = az * sign;
            }
        }
        float playerShare = TRAFFIC_MASS / (spec.mass + TRAFFIC_MASS);
        car.x += nx * (bestOverlap + 0.003f) * playerShare;
        car.z += nz * (bestOverlap + 0.003f) * playerShare;
        traffic.x -= nx * (bestOverlap + 0.003f) * (1f - playerShare);
        traffic.z -= nz * (bestOverlap + 0.003f) * (1f - playerShare);

        float relativeSpeed = (car.vx - traffic.vx) * nx + (car.vz - traffic.vz) * nz;
        if (relativeSpeed >= -0.15f) return;
        float impulse = -1.17f * relativeSpeed * spec.mass * TRAFFIC_MASS
                / (spec.mass + TRAFFIC_MASS);
        car.vx += nx * impulse / spec.mass;
        car.vz += nz * impulse / spec.mass;
        traffic.vx -= nx * impulse / TRAFFIC_MASS;
        traffic.vz -= nz * impulse / TRAFFIC_MASS;

        float impact = -relativeSpeed;
        float localNX = c * nx + s * nz;
        float localNZ = -s * nx + c * nz;
        float hitX = clamp(-localNX * 0.97f, -0.97f, 0.97f);
        float hitZ = clamp(localNZ >= 0f ? -localNZ * spec.bodyFrontZ
                        : -localNZ * spec.bodyRearZ,
                -spec.bodyFrontZ, spec.bodyRearZ);
        if (impact > 2.1f && car.bodyImpactCooldown <= 0f) {
            float depth = clamp((impact - 1.7f) * 0.029f, 0.025f, 0.55f);
            addDamage(hitX, 0.12f, hitZ, localNX, 0f, localNZ, depth, impact);
            car.bodyImpactCooldown = 0.11f;
        }
        if (impact > 2.1f) traffic.damage = clamp(traffic.damage + (impact - 2.1f) * 0.038f, 0f, 1f);
        float lateralContact = hitX * localNZ - hitZ * localNX;
        car.yawRate += clamp(lateralContact * impulse / spec.yawInertia * 0.42f, -1.4f, 1.4f);
        traffic.speedKmh = (traffic.vx * ts - traffic.vz * tc) * 3.6f;
    }

    /**
     * Resolves host-side physical impact & damage when a remote multiplayer peer
     * hits an AI traffic car, so AI damage and deflection sync back to all guests.
     */
    private void collideTrafficRemote(TrafficCar traffic, RemotePlayer remote) {
        if (!traffic.active || !remote.active || Math.abs(remote.y - traffic.y) > 1.65f) return;
        VehicleSpec remoteSpec = VEHICLES[Math.max(0, Math.min(VEHICLES.length - 1, remote.vehicleType))];
        float dx = remote.x - traffic.x, dz = remote.z - traffic.z;
        if (dx * dx + dz * dz > 30f) return;
        float rc = (float) Math.cos(remote.yaw), rs = (float) Math.sin(remote.yaw);
        float tc = (float) Math.cos(traffic.yaw), ts = (float) Math.sin(traffic.yaw);
        float bestOverlap = Float.MAX_VALUE, nx = 0f, nz = 0f;
        for (int axis = 0; axis < 4; axis++) {
            float ax = axis == 0 ? rc : axis == 1 ? rs : axis == 2 ? tc : ts;
            float az = axis == 0 ? rs : axis == 1 ? -rc : axis == 2 ? ts : -tc;
            float center = (dx - rs * remoteSpec.bodyCenterZ) * ax
                    + (dz + rc * remoteSpec.bodyCenterZ) * az;
            float remoteRadius = 0.96f * Math.abs(rc * ax + rs * az)
                    + remoteSpec.bodyHalfLength * Math.abs(rs * ax - rc * az);
            float npcRadius = 0.96f * Math.abs(tc * ax + ts * az)
                    + 2.12f * Math.abs(ts * ax - tc * az);
            float overlap = remoteRadius + npcRadius - Math.abs(center);
            if (overlap <= 0f) return;
            if (overlap < bestOverlap) {
                bestOverlap = overlap;
                float sign = center >= 0f ? 1f : -1f;
                nx = ax * sign;
                nz = az * sign;
            }
        }
        float remoteMass = remoteSpec.mass;
        float npcShare = remoteMass / (remoteMass + TRAFFIC_MASS);
        traffic.x -= nx * (bestOverlap + 0.003f) * Math.max(0.55f, npcShare);
        traffic.z -= nz * (bestOverlap + 0.003f) * Math.max(0.55f, npcShare);

        float relativeSpeed = (remote.vx - traffic.vx) * nx + (remote.vz - traffic.vz) * nz;
        if (relativeSpeed >= -0.15f) return;
        float impulse = -1.17f * relativeSpeed * remoteMass * TRAFFIC_MASS
                / (remoteMass + TRAFFIC_MASS);
        traffic.vx -= nx * impulse / TRAFFIC_MASS;
        traffic.vz -= nz * impulse / TRAFFIC_MASS;

        float impact = -relativeSpeed;
        if (impact > 2.1f) {
            traffic.damage = clamp(traffic.damage + (impact - 2.1f) * 0.038f, 0f, 1f);
        }
        traffic.speedKmh = (traffic.vx * ts - traffic.vz * tc) * 3.6f;
    }

    /** Oriented-box collision between the local player and an active multiplayer peer. */
    private void collideRemotePlayer(RemotePlayer remote) {
        if (!remote.active || Math.abs(car.y - remote.y) > 1.75f) return;
        VehicleSpec spec = vehicleSpec();
        VehicleSpec remoteSpec = VEHICLES[Math.max(0, Math.min(VEHICLES.length - 1, remote.vehicleType))];
        float dx = car.x - remote.x, dz = car.z - remote.z;
        if (dx * dx + dz * dz > 32f) return;
        float c = (float) Math.cos(car.yaw), s = (float) Math.sin(car.yaw);
        float rc = (float) Math.cos(remote.yaw), rs = (float) Math.sin(remote.yaw);
        float bestOverlap = Float.MAX_VALUE, nx = 0f, nz = 0f;
        for (int axis = 0; axis < 4; axis++) {
            float ax = axis == 0 ? c : axis == 1 ? s : axis == 2 ? rc : rs;
            float az = axis == 0 ? s : axis == 1 ? -c : axis == 2 ? rs : -rc;
            float center = (dx - s * spec.bodyCenterZ + rs * remoteSpec.bodyCenterZ) * ax
                    + (dz + c * spec.bodyCenterZ - rc * remoteSpec.bodyCenterZ) * az;
            float playerRadius = 0.96f * Math.abs(c * ax + s * az)
                    + spec.bodyHalfLength * Math.abs(s * ax - c * az);
            float remoteRadius = 0.96f * Math.abs(rc * ax + rs * az)
                    + remoteSpec.bodyHalfLength * Math.abs(rs * ax - rc * az);
            float overlap = playerRadius + remoteRadius - Math.abs(center);
            if (overlap <= 0f) return;
            if (overlap < bestOverlap) {
                bestOverlap = overlap;
                float sign = center >= 0f ? 1f : -1f;
                nx = ax * sign;
                nz = az * sign;
            }
        }
        float remoteMass = remoteSpec.mass;
        float playerShare = remoteMass / (spec.mass + remoteMass);
        car.x += nx * (bestOverlap + 0.005f) * Math.max(0.55f, playerShare);
        car.z += nz * (bestOverlap + 0.005f) * Math.max(0.55f, playerShare);

        float relativeSpeed = (car.vx - remote.vx) * nx + (car.vz - remote.vz) * nz;
        if (relativeSpeed >= -0.15f) return;
        float impulse = -1.18f * relativeSpeed * spec.mass * remoteMass
                / (spec.mass + remoteMass);
        car.vx += nx * impulse / spec.mass;
        car.vz += nz * impulse / spec.mass;

        float impact = -relativeSpeed;
        float localNX = c * nx + s * nz;
        float localNZ = -s * nx + c * nz;
        float hitX = clamp(-localNX * 0.97f, -0.97f, 0.97f);
        float hitZ = clamp(localNZ >= 0f ? -localNZ * spec.bodyFrontZ
                        : -localNZ * spec.bodyRearZ,
                -spec.bodyFrontZ, spec.bodyRearZ);
        if (impact > 2.1f && car.bodyImpactCooldown <= 0f) {
            float depth = clamp((impact - 1.7f) * 0.029f, 0.025f, 0.55f);
            addDamage(hitX, 0.12f, hitZ, localNX, 0f, localNZ, depth, impact);
            car.bodyImpactCooldown = 0.12f;
        }
        float lateralContact = hitX * localNZ - hitZ * localNX;
        car.yawRate += clamp(lateralContact * impulse / spec.yawInertia * 0.42f, -1.4f, 1.4f);

        if (impact > 1.8f && remote.bumpCooldown <= 0f && remote.id != null && !remote.id.isEmpty()) {
            remote.bumpCooldown = 0.18f;
            lastRemoteBump.targetPeerId = remote.id;
            lastRemoteBump.dvx = -nx * impulse / remoteMass;
            lastRemoteBump.dvz = -nz * impulse / remoteMass;
            lastRemoteBump.impactStrength = impact;
            lastRemoteBump.sequence++;
        }
    }

    private void collideTrafficPair(TrafficCar a, TrafficCar b) {
        if (!a.active || !b.active || Math.abs(a.y - b.y) > 1.6f) return;
        float dx = a.x - b.x, dz = a.z - b.z;
        if (dx * dx + dz * dz >= 23.04f) return;
        float ca = (float) Math.cos(a.yaw), sa = (float) Math.sin(a.yaw);
        float cb = (float) Math.cos(b.yaw), sb = (float) Math.sin(b.yaw);
        float bestOverlap = Float.MAX_VALUE, nx = 0f, nz = 0f;
        // Test the four face normals of both oriented car bodies. A round
        // proxy misses front/rear overlap when the centres are four metres
        // apart, exactly where highway traffic often queues nose-to-tail.
        for (int axis = 0; axis < 4; axis++) {
            float ax = axis == 0 ? ca : axis == 1 ? sa : axis == 2 ? cb : sb;
            float az = axis == 0 ? sa : axis == 1 ? -ca : axis == 2 ? sb : -cb;
            float center = dx * ax + dz * az;
            float aRadius = .96f * Math.abs(ca * ax + sa * az)
                    + 2.12f * Math.abs(sa * ax - ca * az);
            float bRadius = .96f * Math.abs(cb * ax + sb * az)
                    + 2.12f * Math.abs(sb * ax - cb * az);
            float overlap = aRadius + bRadius - Math.abs(center);
            if (overlap <= 0f) return;
            if (overlap < bestOverlap) {
                bestOverlap = overlap;
                float sign = center >= 0f ? 1f : -1f;
                nx = ax * sign;
                nz = az * sign;
            }
        }
        a.x += nx * (bestOverlap + .003f) * .5f;
        a.z += nz * (bestOverlap + .003f) * .5f;
        b.x -= nx * (bestOverlap + .003f) * .5f;
        b.z -= nz * (bestOverlap + .003f) * .5f;
        float relativeSpeed = (a.vx - b.vx) * nx + (a.vz - b.vz) * nz;
        if (relativeSpeed >= -0.1f) return;
        float impulseSpeed = -relativeSpeed * 0.57f;
        a.vx += nx * impulseSpeed;
        a.vz += nz * impulseSpeed;
        b.vx -= nx * impulseSpeed;
        b.vz -= nz * impulseSpeed;
        if (relativeSpeed < -2f) {
            float damage = (-relativeSpeed - 2f) * 0.024f;
            a.damage = clamp(a.damage + damage, 0f, 1f);
            b.damage = clamp(b.damage + damage, 0f, 1f);
        }
    }

    private void addDamage(float lx, float ly, float lz, float nx, float ny, float nz,
                           float depth, float impactSpeed) {
        depth *= vehicleSpec().crush;
        depth /= 1f + 0.22f * upgradeLevel(car.upgradeStructure);
        if (car.damageEvents.size() == 72) car.damageEvents.remove(0);
        car.damageEvents.add(new DamageEvent(lx, ly, lz,
                clamp(0.43f + depth * 1.35f, 0.43f, 1.20f), depth, nx, ny, nz));
        car.damageEventSeq++;
        float energyFactor = depth * (0.30f + impactSpeed * 0.014f);
        car.structuralHealth = clamp(car.structuralHealth - energyFactor, 0f, 1f);
        // An inverted landing contacts the upper cage at a body corner. Its
        // X/Z position must not turn a roof hit into bumper or wheel damage.
        boolean roofFirst = ly > .70f;
        if (!roofFirst && lz < -1.15f) {
            car.frontBumperDamage = clamp(car.frontBumperDamage + depth * 1.7f, 0f, 1f);
            if (car.frontBumperDamage >= BUMPER_DETACH_DAMAGE)
                detachBumper(0, lx, impactSpeed);
            // The crush depth saturates in the contact solver. Retain impact
            // speed here so a single highway-speed crash can tear the panel.
            car.hoodDamage = clamp(car.hoodDamage + depth
                    * (0.85f + .025f * Math.max(0f, impactSpeed - 10f)), 0f, 1f);
            if (car.hoodDamage >= HOOD_DETACH_DAMAGE
                    && impactSpeed >= 10f && depth >= .16f)
                detachPanel(PART_HOOD, lx, impactSpeed);
            car.engineHealth = clamp(car.engineHealth - depth * (0.45f + impactSpeed * 0.020f), 0f, 1f);
            car.aeroDamage = clamp(car.aeroDamage + depth * .52f, 0f, 1f);
        } else if (!roofFirst && lz > 1.15f) {
            car.rearBumperDamage = clamp(car.rearBumperDamage + depth * 1.5f, 0f, 1f);
            if (car.rearBumperDamage >= BUMPER_DETACH_DAMAGE)
                detachBumper(1, lx, impactSpeed);
            car.trunkDamage = clamp(car.trunkDamage + depth
                    * (.86f + .025f * Math.max(0f, impactSpeed - 10f)), 0f, 1f);
            if (car.trunkDamage >= TRUNK_DETACH_DAMAGE
                    && impactSpeed >= 10f && depth >= .16f)
                detachPanel(PART_TRUNK, lx, impactSpeed);
            car.aeroDamage = clamp(car.aeroDamage + depth * .36f, 0f, 1f);
        }
        if (ly > 0.28f) {
            car.glassDamage = clamp(car.glassDamage + depth * 1.6f, 0f, 1f);
            if (ly > .52f) {
                car.roofDamage = clamp(car.roofDamage + depth * 1.45f, 0f, 1f);
                car.aeroDamage = clamp(car.aeroDamage + depth * .31f, 0f, 1f);
            }
        }
        if (!roofFirst && Math.abs(lx) > .63f && Math.abs(lz) < 1.3f) {
            if (lx < 0f) {
                car.leftDoorDamage = clamp(car.leftDoorDamage + depth
                        * (1.22f + .012f * Math.max(0f, impactSpeed - 10f)), 0f, 1f);
                if (car.leftDoorDamage >= DOOR_DETACH_DAMAGE
                        && impactSpeed >= 10f && depth >= .16f)
                    detachPanel(PART_LEFT_DOOR, lx, impactSpeed);
            } else {
                car.rightDoorDamage = clamp(car.rightDoorDamage + depth
                        * (1.22f + .012f * Math.max(0f, impactSpeed - 10f)), 0f, 1f);
                if (car.rightDoorDamage >= DOOR_DETACH_DAMAGE
                        && impactSpeed >= 10f && depth >= .16f)
                    detachPanel(PART_RIGHT_DOOR, lx, impactSpeed);
            }
            car.aeroDamage = clamp(car.aeroDamage + depth * .17f, 0f, 1f);
        }
        if (!roofFirst && Math.abs(lx) > .56f && impactSpeed > 4f) {
            int axle = lz < 0f ? 0 : 2;
            int wheel = axle + (lx > 0f ? 1 : 0);
            float dx = Math.abs(lx) - Math.abs(wheelLocalX(car, wheel));
            float dz = lz - WHEEL_Z[wheel];
            float mountDistance2 = dx * dx + dz * dz;
            if (mountDistance2 < 1.44f) {
                float reach = 1f - mountDistance2 / 1.44f;
                car.wheelDamage[wheel] = clamp(car.wheelDamage[wheel]
                        + depth * (.72f + impactSpeed * .012f) * reach, 0f, 1f);
                if (car.wheelDamage[wheel] >= WHEEL_DETACH_DAMAGE
                        && impactSpeed >= 11f && depth * reach >= .20f)
                    detachWheel(wheel, impactSpeed);
                TireModel.applyImpact(car.tires, wheel, clamp(depth
                        * (1.15f + impactSpeed * .030f) * reach, 0f, 1f));
                SuspensionModel.applyImpact(car.struts, wheel, clamp(depth
                        * (1.15f + impactSpeed * .030f) * reach, 0f, 1f));
                car.wheelAlignment[wheel] = clamp(car.wheelAlignment[wheel]
                        + Math.signum(lx) * depth * .23f * reach, -.18f, .18f);
                if (axle == 0) car.steeringBias = clamp(car.steeringBias
                        + Math.signum(lx) * depth * .09f * reach, -.15f, .15f);
            }
        }
        deformStructure(lx, ly, lz, nx, ny, nz, depth, impactSpeed);
        damageBeams(lx, ly, lz, depth, impactSpeed);
    }

    private void deformStructure(float lx, float ly, float lz, float nx, float ny, float nz,
                                 float depth, float impactSpeed) {
        float radius = .80f + depth * 1.6f;
        float radius2 = radius * radius;
        for (StructuralNode node : car.structuralNodes) {
            float dx = node.restX - lx, dy = node.restY - ly, dz = node.restZ - lz;
            float d2 = dx * dx + 1.2f * dy * dy + 0.65f * dz * dz;
            if (d2 > radius2) continue;
            float influence = (1f - d2 / radius2);
            influence *= influence;
            float localYield = clamp(9200f / node.anchorStiffness, .72f, 1.62f);
            float amount = depth * influence * localYield * (1f + .22f * node.damage);
            node.plasticX = clamp(node.plasticX + nx * amount * .78f, -.72f, .72f);
            node.plasticY = clamp(node.plasticY + ny * amount * .78f, -.68f, .68f);
            node.plasticZ = clamp(node.plasticZ + nz * amount * .78f, -.82f, .82f);
            node.damage = clamp(node.damage + depth * influence
                    * (.31f + impactSpeed * .012f), 0f, 1f);
            node.vx += nx * amount * 5.5f;
            node.vy += ny * amount * 5.5f;
            node.vz += nz * amount * 5.5f;
        }
    }

    /** The struck members yield and then fail independently; distant members retain their stiffness. */
    private void damageBeams(float lx, float ly, float lz, float depth, float impactSpeed) {
        float radius = .92f + depth * 1.34f;
        float radius2 = radius * radius;
        float reinforcement = 1f + .15f * upgradeLevel(car.upgradeStructure);
        StructuralNode[] nodes = car.structuralNodes;
        for (Beam beam : beams) {
            if (beam.health <= 0f) continue;
            float dx = beam.midX - lx, dy = beam.midY - ly, dz = beam.midZ - lz;
            float distance2 = dx * dx + 1.16f * dy * dy + .70f * dz * dz;
            if (distance2 >= radius2) continue;
            float influence = 1f - distance2 / radius2;
            influence *= influence;
            float shock = depth * (.52f + .026f * impactSpeed)
                    * beam.vulnerability * influence / reinforcement;
            float remainingHealth = Math.max(0f, beam.health - shock);
            StructuralNode a = nodes[beam.a], b = nodes[beam.b];
            float desiredX = b.restX + b.plasticX - a.restX - a.plasticX;
            float desiredY = b.restY + b.plasticY - a.restY - a.plasticY;
            float desiredZ = b.restZ + b.plasticZ - a.restZ - a.plasticZ;
            float desiredLength = (float) Math.sqrt(desiredX * desiredX
                    + desiredY * desiredY + desiredZ * desiredZ);
            float yieldFraction = clamp(depth * influence * (1f - remainingHealth) * 1.35f,
                    0f, .72f);
            beam.restLength = clamp(beam.restLength
                    + (desiredLength - beam.restLength) * yieldFraction,
                    beam.originalLength * .60f, beam.originalLength * 1.40f);
            if (remainingHealth <= .045f) fractureBeam(beam);
            else beam.health = remainingHealth;
        }
    }

    private void fractureBeam(Beam beam) {
        if (beam.health <= 0f) return;
        beam.health = 0f;
        car.fracturedBeamCount++;
        car.structuralHealth = Math.max(0f, car.structuralHealth - .0025f);
    }

    private void simulateStructure(float dt) {
        StructuralNode[] nodes = car.structuralNodes;
        float nodeMass = vehicleSpec().mass / nodes.length;
        float reinforcement = 1f + .10f * upgradeLevel(car.upgradeStructure);
        for (StructuralNode node : nodes) {
            float anchor = node.anchorStiffness * reinforcement * (1f - .52f * node.damage);
            float damping = 780f * (1f - .26f * node.damage);
            node.fx = -anchor * (node.x - node.restX - node.plasticX) - damping * node.vx;
            node.fy = -anchor * (node.y - node.restY - node.plasticY) - damping * node.vy;
            node.fz = -anchor * (node.z - node.restZ - node.plasticZ) - damping * node.vz;
        }
        for (Beam beam : beams) {
            if (beam.health <= 0f) continue;
            StructuralNode a = nodes[beam.a], b = nodes[beam.b];
            float dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
            float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance < 0.0001f) continue;
            float extension = distance - beam.restLength;
            float absoluteExtension = Math.abs(extension);
            float yield = beam.yieldDistance * reinforcement * (.68f + .32f * beam.health);
            if (absoluteExtension > yield) {
                float excess = absoluteExtension - yield;
                beam.restLength += Math.signum(extension) * Math.min(excess * dt * 2.3f, .018f);
                beam.restLength = clamp(beam.restLength, beam.originalLength * .60f,
                        beam.originalLength * 1.40f);
                float fatigue = excess / beam.originalLength * dt * .18f;
                float rupture = absoluteExtension / (beam.fractureDistance * reinforcement) - 1f;
                if (rupture > 0f) fatigue += rupture * dt * 3.5f;
                if (beam.health - fatigue <= .045f) {
                    fractureBeam(beam);
                    continue;
                }
                beam.health -= fatigue;
            }
            float invDistance = 1f / distance;
            float ux = dx * invDistance, uy = dy * invDistance, uz = dz * invDistance;
            float speedAlong = (b.vx - a.vx) * ux + (b.vy - a.vy) * uy + (b.vz - a.vz) * uz;
            float integrity = .14f + .86f * beam.health;
            float limit = 16000f * integrity * reinforcement;
            float force = clamp(beam.stiffness * integrity * extension
                    + beam.damping * (float) Math.sqrt(beam.health) * speedAlong,
                    -limit, limit);
            a.fx += ux * force;
            a.fy += uy * force;
            a.fz += uz * force;
            b.fx -= ux * force;
            b.fy -= uy * force;
            b.fz -= uz * force;
        }
        for (StructuralNode node : nodes) {
            node.vx = clamp(node.vx + node.fx / nodeMass * dt, -8f, 8f);
            node.vy = clamp(node.vy + node.fy / nodeMass * dt, -8f, 8f);
            node.vz = clamp(node.vz + node.fz / nodeMass * dt, -8f, 8f);
            node.x += node.vx * dt;
            node.y += node.vy * dt;
            node.z += node.vz * dt;
        }
    }

    private static StructuralNode[] makeNodes() {
        StructuralNode[] nodes = new StructuralNode[NODE_COLUMNS * NODE_ROWS * NODE_STATIONS];
        int next = 0;
        for (int z = 0; z < NODE_STATIONS; z++) {
            for (int y = 0; y < NODE_ROWS; y++) {
                for (int x = 0; x < NODE_COLUMNS; x++) {
                    nodes[next++] = new StructuralNode((x - 2) * NODE_STEP_X,
                            -.25f + y * NODE_STEP_Y, (z - 3) * NODE_STEP_Z);
                }
            }
        }
        return nodes;
    }

    private static Beam[] makeBeams(StructuralNode[] nodes) {
        ArrayList<Beam> result = new ArrayList<>();
        for (int z = 0; z < NODE_STATIONS; z++) {
            for (int y = 0; y < NODE_ROWS; y++) {
                for (int x = 0; x < NODE_COLUMNS; x++) {
                    int from = index(x, y, z);
                    if (x + 1 < NODE_COLUMNS) result.add(new Beam(from, index(x + 1, y, z), nodes));
                    if (y + 1 < NODE_ROWS) result.add(new Beam(from, index(x, y + 1, z), nodes));
                    if (z + 1 < NODE_STATIONS) result.add(new Beam(from, index(x, y, z + 1), nodes));
                    if (x + 1 < NODE_COLUMNS && y + 1 < NODE_ROWS) {
                        result.add(new Beam(from, index(x + 1, y + 1, z), nodes));
                        result.add(new Beam(index(x + 1, y, z), index(x, y + 1, z), nodes));
                    }
                    if (z + 1 < NODE_STATIONS && y + 1 < NODE_ROWS) {
                        result.add(new Beam(from, index(x, y + 1, z + 1), nodes));
                        result.add(new Beam(index(x, y + 1, z), index(x, y, z + 1), nodes));
                    }
                    if (x + 1 < NODE_COLUMNS && z + 1 < NODE_STATIONS) {
                        result.add(new Beam(from, index(x + 1, y, z + 1), nodes));
                        result.add(new Beam(index(x + 1, y, z), index(x, y, z + 1), nodes));
                    }
                }
            }
        }
        return result.toArray(new Beam[0]);
    }

    private static int index(int x, int y, int z) {
        return (z * NODE_ROWS + y) * NODE_COLUMNS + x;
    }

    /** Ground shared by tire collision, scenery, and deterministic road tests. */
    public static float terrainHeight(float x, float z) {
        return RoadNetwork.terrainHeight(x, z);
    }

    private static float surfaceGrip(float x, float z, float vehicleY) {
        return RoadNetwork.surfaceGrip(x, z, vehicleY);
    }

    /** Surface mix for tire/road audio: 0 paved, about 0.45 dirt trail, 1 off road. */
    public static float offroadBlend(float x, float z) {
        return RoadNetwork.offroadBlend(x, z, 0f);
    }

    public static float highwayHalfWidth(float z) {
        return RoadNetwork.highwayHalfWidth(z);
    }

    private static float torqueCurve(float rpm, VehicleSpec spec, int ecuLevel) {
        float broadenedRange = spec.torqueRangeRpm * (1f + 0.04f * ecuLevel);
        float delta = (rpm - spec.torquePeakRpm) / broadenedRange;
        return spec.torque * (1f + 0.025f * ecuLevel)
                * clamp(1f - 0.46f * delta * delta, 0.52f, 1f);
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float finite(float value) {
        return Float.isFinite(value) ? value : 0f;
    }

    private static int upgradeLevel(int value) {
        return Math.max(0, Math.min(5, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float wrapAngle(float angle) {
        if (angle > PI) return angle - 2f * PI;
        if (angle < -PI) return angle + 2f * PI;
        return angle;
    }
}
