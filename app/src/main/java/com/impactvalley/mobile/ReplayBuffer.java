package com.impactvalley.mobile;

import java.util.List;

/** A fixed-memory recording of the visible simulation for instant replays. */
public final class ReplayBuffer {
    public static final int DAMAGE_EVENT_STRIDE = 8;
    public static final int TRAFFIC_STRIDE = 7;
    /** Bumpers, wheels, hood, trunk/tailgate, and left/right doors. */
    public static final int DETACHED_PART_COUNT = Simulation.DETACHED_PART_COUNT;
    /** World x/y/z and yaw/pitch/roll per detached piece. */
    public static final int DETACHED_PART_STRIDE = 6;
    public static final int DEFAULT_SECONDS = 20;
    public static final int DEFAULT_SAMPLES_PER_SECOND = 60;
    public static final int DEFAULT_MAX_DAMAGE_EVENTS = 72;

    /**
     * Mutable playback copy. Allocate it once with {@link #newFrame()} and pass it
     * to {@link #sample(Frame)}. The recorder never exposes its ring entries.
     * Event entries are local x/y/z, radius, depth, and local normal x/y/z.
     * Traffic entries are world x/y/z, yaw, speed, wheel spin, and damage.
     */
    public static final class Frame {
        public float timeSeconds;
        public int vehicleType, gear;
        public float x, y, z, yaw, pitch, roll;
        public float speedKmh, rpm, visualSteerAngle, turboSpool, engineTemperature;
        public float rainIntensity, cloudCover, lightLevel = 1f;
        public float visibilityMeters = 4300f, asphaltWetness, gravelWetness;
        public float grassWetness, asphaltWaterFilmMm;
        public float engineHealth, structuralHealth, steeringBias;
        public float glassDamage, hoodDamage, frontBumperDamage, rearBumperDamage;
        public final float[] detachedPartPose =
                new float[DETACHED_PART_COUNT * DETACHED_PART_STRIDE];
        public final boolean[] detachedPartActive = new boolean[DETACHED_PART_COUNT];
        public float roofDamage, leftDoorDamage, rightDoorDamage, trunkDamage, aeroDamage;
        public int fracturedBeamCount;
        public boolean brakeLight, manualGearbox;
        public int upgradeAero, upgradeTurbo, upgradeBrakes, upgradeTires, upgradeStructure;
        public int frontWheelOffsetMm, rearWheelOffsetMm;
        public int frontRideHeightMm, rearRideHeightMm;
        public final float[] suspension = new float[4];
        public final float[] wheelSpin = new float[4];
        public final float[] wheelAngularSpeed = new float[4];
        public final float[] tireSlip = new float[4];
        public final float[] wheelDamage = new float[4];
        public final float[] wheelAlignment = new float[4];
        /** Packed local x/y/z positions, in the same order as Car.structuralNodes. */
        public final float[] structuralNodes;
        public final float[] structuralNodeDamage;
        public final float[] damageEvents;
        public int damageEventCount, damageEventRevision;
        public final float[] traffic;
        public final int[] trafficPaintIndex;
        public final boolean[] trafficActive;
        public final boolean[] trafficBrakeLight;
        public int trafficCount;
        public final float[] obstacleX, obstacleZ, obstacleIntegrity;
        public final boolean[] obstacleActive;
        public int obstacleCount;
        private double timestamp;

        private Frame(int nodeCount, int maxDamageEvents, int maxTrafficCars) {
            structuralNodes = new float[nodeCount * 3];
            structuralNodeDamage = new float[nodeCount];
            damageEvents = new float[maxDamageEvents * DAMAGE_EVENT_STRIDE];
            traffic = new float[maxTrafficCars * TRAFFIC_STRIDE];
            trafficPaintIndex = new int[maxTrafficCars];
            trafficActive = new boolean[maxTrafficCars];
            trafficBrakeLight = new boolean[maxTrafficCars];
            obstacleX = new float[Simulation.OBSTACLES.length];
            obstacleZ = new float[Simulation.OBSTACLES.length];
            obstacleIntegrity = new float[Simulation.OBSTACLES.length];
            obstacleActive = new boolean[Simulation.OBSTACLES.length];
        }

        /**
         * Mirrors Car.sampleStructuralDisplacement using recorded node positions.
         * The live car supplies only its immutable rest coordinates; it is not changed.
         */
        public void sampleStructuralDisplacement(Simulation.Car topology,
                                                 float lx, float ly, float lz,
                                                 float[] out, int offset) {
            if (topology == null || topology.structuralNodes.length != 105 ||
                    structuralNodes.length != 315 || out == null ||
                    offset < 0 || offset > out.length - 3)
                throw new IllegalArgumentException("Invalid structural sampling input");
            Simulation.StructuralNode[] rest = topology.structuralNodes;
            float stepX = rest[1].restX - rest[0].restX;
            float stepY = rest[5].restY - rest[0].restY;
            float stepZ = rest[15].restZ - rest[0].restZ;
            float ux = clamp((lx - rest[0].restX) / stepX, 0f, 4f);
            float uy = clamp((ly - rest[0].restY) / stepY, 0f, 2f);
            float uz = clamp((lz - rest[0].restZ) / stepZ, 0f, 6f);
            int cx = Math.round(ux), cy = Math.round(uy), cz = Math.round(uz);
            float tx = ux - cx, ty = uy - cy, tz = uz - cz;
            float dx = 0f, dy = 0f, dz = 0f;
            for (int iz = -1; iz <= 1; iz++) {
                int gz = Math.max(0, Math.min(6, cz + iz));
                float wz = quadraticWeight(iz, tz);
                for (int iy = -1; iy <= 1; iy++) {
                    int gy = Math.max(0, Math.min(2, cy + iy));
                    float wyz = wz * quadraticWeight(iy, ty);
                    for (int ix = -1; ix <= 1; ix++) {
                        int gx = Math.max(0, Math.min(4, cx + ix));
                        int node = gz * 15 + gy * 5 + gx;
                        int at = node * 3;
                        float weight = wyz * quadraticWeight(ix, tx);
                        dx += (structuralNodes[at] - rest[node].restX) * weight;
                        dy += (structuralNodes[at + 1] - rest[node].restY) * weight;
                        dz += (structuralNodes[at + 2] - rest[node].restZ) * weight;
                    }
                }
            }
            out[offset] = dx;
            out[offset + 1] = dy;
            out[offset + 2] = dz;
        }
    }

    private final Frame[] ring;
    private final int nodeCount, maxDamageEvents, maxTrafficCars;
    private final double sampleInterval, maxDuration;
    private int head, count;
    private double clockSeconds, lastCaptureSeconds, playbackStart, playbackEnd;
    private float playbackSeconds;
    private boolean playing;
    private Simulation.DamageEvent lastEvent;
    private int lastEventCount, eventRevision;

    public ReplayBuffer(Simulation simulation) {
        this(simulation, DEFAULT_SECONDS, DEFAULT_SAMPLES_PER_SECOND);
    }

    public ReplayBuffer(Simulation simulation, int seconds, int samplesPerSecond) {
        this(simulation.car.structuralNodes.length, simulation.trafficCars.length,
                DEFAULT_MAX_DAMAGE_EVENTS, seconds, samplesPerSecond);
    }

    /** Allows a car-only recorder when traffic is unavailable to the caller. */
    public ReplayBuffer(int nodeCount, int maxTrafficCars, int maxDamageEvents,
                        int seconds, int samplesPerSecond) {
        if (nodeCount <= 0 || maxTrafficCars < 0 || maxDamageEvents < 0
                || seconds <= 0 || samplesPerSecond <= 0 || seconds > 120
                || samplesPerSecond > 240 || (long) seconds * samplesPerSecond > 12_000L) {
            throw new IllegalArgumentException("Invalid replay dimensions");
        }
        this.nodeCount = nodeCount;
        this.maxTrafficCars = maxTrafficCars;
        this.maxDamageEvents = maxDamageEvents;
        this.maxDuration = seconds;
        this.sampleInterval = 1.0 / samplesPerSecond;
        ring = new Frame[seconds * samplesPerSecond + 2];
        for (int i = 0; i < ring.length; i++)
            ring[i] = new Frame(nodeCount, maxDamageEvents, maxTrafficCars);
        clear();
    }

    public Frame newFrame() {
        return new Frame(nodeCount, maxDamageEvents, maxTrafficCars);
    }

    /** Discards previous footage. Call after a vehicle reset or map transition. */
    public synchronized void clear() {
        head = count = 0;
        clockSeconds = 0.0;
        lastCaptureSeconds = Double.NEGATIVE_INFINITY;
        playbackStart = playbackEnd = 0.0;
        playbackSeconds = 0f;
        playing = false;
        lastEvent = null;
        lastEventCount = eventRevision = 0;
    }

    /**
     * Samples the player and AI cars. Call under the same simulation lock used
     * for physics, once after each completed physics update. No objects are made.
     */
    public synchronized boolean record(Simulation simulation, float deltaSeconds) {
        if (simulation == null) throw new IllegalArgumentException("simulation is null");
        return recordInternal(simulation.car, simulation.trafficCars,
                Simulation.OBSTACLES, simulation.weather, deltaSeconds);
    }

    /** Records only the player, leaving trafficCount zero in the captured frame. */
    public synchronized boolean record(Simulation.Car car, float deltaSeconds) {
        return recordInternal(car, null, null, null, deltaSeconds);
    }

    private boolean recordInternal(Simulation.Car car, Simulation.TrafficCar[] traffic,
                                   Simulation.Obstacle[] obstacles, WeatherSystem weather,
                                   float deltaSeconds) {
        if (car == null) throw new IllegalArgumentException("car is null");
        if (car.structuralNodes.length != nodeCount ||
                (traffic != null && traffic.length > maxTrafficCars)) {
            throw new IllegalArgumentException("Replay capacity does not match simulation");
        }
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0f)
            throw new IllegalArgumentException("deltaSeconds must be finite and nonnegative");
        if (playing) return false;

        // A reset or garage vehicle swap must not appear as a 100 m jump in a replay.
        if (count > 0) {
            Frame last = chronological(count - 1);
            float dx = car.x - last.x, dy = car.y - last.y, dz = car.z - last.z;
            float allowed = Math.max(100f,
                    Math.max(car.speedKmh, last.speedKmh) / 3.6f * deltaSeconds * 2f + 20f);
            if (car.vehicleType != last.vehicleType || dx * dx + dy * dy + dz * dz > allowed * allowed)
                clear();
        }

        clockSeconds += deltaSeconds;
        if (count > 0 && clockSeconds - lastCaptureSeconds + 1e-9 < sampleInterval)
            return false;
        if (count == ring.length) {
            head = (head + 1) % ring.length;
            count--;
        }
        Frame frame = chronological(count);
        capture(frame, car, traffic, obstacles, weather);
        frame.timestamp = clockSeconds;
        count++;
        lastCaptureSeconds = clockSeconds;
        while (count > 1 && frame.timestamp - chronological(0).timestamp > maxDuration) {
            head = (head + 1) % ring.length;
            count--;
        }
        return true;
    }

    private void capture(Frame out, Simulation.Car car, Simulation.TrafficCar[] cars,
                         Simulation.Obstacle[] obstacles, WeatherSystem weather) {
        out.vehicleType = car.vehicleType;
        out.gear = car.gear;
        out.x = car.x; out.y = car.y; out.z = car.z;
        out.yaw = car.yaw; out.pitch = car.pitch; out.roll = car.roll;
        out.speedKmh = car.speedKmh; out.rpm = car.rpm;
        out.visualSteerAngle = car.visualSteerAngle;
        out.turboSpool = car.turboSpool;
        out.engineTemperature = car.engineTemperature;
        out.rainIntensity = weather == null ? 0f : weather.rainIntensity();
        out.cloudCover = weather == null ? 0f : weather.cloudCover();
        out.lightLevel = weather == null ? 1f : weather.lightLevel();
        out.visibilityMeters = weather == null ? 4300f : weather.visibilityMeters();
        out.asphaltWetness = weather == null ? 0f : weather.asphaltWetness();
        out.gravelWetness = weather == null ? 0f : weather.gravelWetness();
        out.grassWetness = weather == null ? 0f : weather.grassWetness();
        out.asphaltWaterFilmMm = weather == null ? 0f : weather.asphaltWaterFilmMm();
        out.engineHealth = car.engineHealth;
        out.structuralHealth = car.structuralHealth;
        out.steeringBias = car.steeringBias;
        out.glassDamage = car.glassDamage;
        out.hoodDamage = car.hoodDamage;
        out.frontBumperDamage = car.frontBumperDamage;
        out.rearBumperDamage = car.rearBumperDamage;
        for (int i = 0, j = 0; i < car.detachedParts.length;
             i++, j += DETACHED_PART_STRIDE) {
            Simulation.DetachedPart part = car.detachedParts[i];
            out.detachedPartActive[i] = part.active;
            out.detachedPartPose[j] = part.x;
            out.detachedPartPose[j + 1] = part.y;
            out.detachedPartPose[j + 2] = part.z;
            out.detachedPartPose[j + 3] = part.yaw;
            out.detachedPartPose[j + 4] = part.pitch;
            out.detachedPartPose[j + 5] = part.roll;
        }
        out.roofDamage = car.roofDamage;
        out.leftDoorDamage = car.leftDoorDamage;
        out.rightDoorDamage = car.rightDoorDamage;
        out.trunkDamage = car.trunkDamage;
        out.aeroDamage = car.aeroDamage;
        out.fracturedBeamCount = car.fracturedBeamCount;
        out.brakeLight = car.brakeLight;
        out.manualGearbox = car.manualGearbox;
        out.upgradeAero = car.upgradeAero;
        out.upgradeTurbo = car.upgradeTurbo;
        out.upgradeBrakes = car.upgradeBrakes;
        out.upgradeTires = car.upgradeTires;
        out.upgradeStructure = car.upgradeStructure;
        out.frontWheelOffsetMm = car.frontWheelOffsetMm;
        out.rearWheelOffsetMm = car.rearWheelOffsetMm;
        out.frontRideHeightMm = car.frontRideHeightMm;
        out.rearRideHeightMm = car.rearRideHeightMm;
        System.arraycopy(car.suspension, 0, out.suspension, 0, 4);
        System.arraycopy(car.wheelSpin, 0, out.wheelSpin, 0, 4);
        System.arraycopy(car.wheelAngularSpeed, 0, out.wheelAngularSpeed, 0, 4);
        System.arraycopy(car.tireSlip, 0, out.tireSlip, 0, 4);
        System.arraycopy(car.wheelDamage, 0, out.wheelDamage, 0, 4);
        System.arraycopy(car.wheelAlignment, 0, out.wheelAlignment, 0, 4);
        for (int i = 0, j = 0; i < nodeCount; i++, j += 3) {
            Simulation.StructuralNode node = car.structuralNodes[i];
            out.structuralNodes[j] = node.x;
            out.structuralNodes[j + 1] = node.y;
            out.structuralNodes[j + 2] = node.z;
            out.structuralNodeDamage[i] = node.damage;
        }

        List<Simulation.DamageEvent> events = car.damageEvents;
        int countNow = events.size();
        Simulation.DamageEvent newest = countNow == 0 ? null : events.get(countNow - 1);
        if (newest != lastEvent || countNow != lastEventCount) eventRevision++;
        lastEvent = newest;
        lastEventCount = countNow;
        out.damageEventRevision = eventRevision;
        out.damageEventCount = Math.min(countNow, maxDamageEvents);
        int first = countNow - out.damageEventCount;
        for (int i = 0, j = 0; i < out.damageEventCount; i++, j += DAMAGE_EVENT_STRIDE) {
            Simulation.DamageEvent event = events.get(first + i);
            out.damageEvents[j] = event.localX;
            out.damageEvents[j + 1] = event.localY;
            out.damageEvents[j + 2] = event.localZ;
            out.damageEvents[j + 3] = event.radius;
            out.damageEvents[j + 4] = event.depth;
            out.damageEvents[j + 5] = event.normalX;
            out.damageEvents[j + 6] = event.normalY;
            out.damageEvents[j + 7] = event.normalZ;
        }

        out.trafficCount = cars == null ? 0 : cars.length;
        for (int i = 0, j = 0; i < out.trafficCount; i++, j += TRAFFIC_STRIDE) {
            Simulation.TrafficCar npc = cars[i];
            out.traffic[j] = npc.x;
            out.traffic[j + 1] = npc.y;
            out.traffic[j + 2] = npc.z;
            out.traffic[j + 3] = npc.yaw;
            out.traffic[j + 4] = npc.speedKmh;
            out.traffic[j + 5] = npc.wheelSpin;
            out.traffic[j + 6] = npc.damage;
            out.trafficPaintIndex[i] = npc.paintIndex;
            out.trafficActive[i] = npc.active;
            out.trafficBrakeLight[i] = npc.brakeLight;
        }
        out.obstacleCount = obstacles == null ? 0 : obstacles.length;
        for (int i = 0; i < out.obstacleCount; i++) {
            Simulation.Obstacle obstacle = obstacles[i];
            out.obstacleX[i] = obstacle.x;
            out.obstacleZ[i] = obstacle.z;
            out.obstacleIntegrity[i] = obstacle.integrity;
            out.obstacleActive[i] = obstacle.active;
        }
    }

    /** Freezes the current footage for playback. Recording resumes after endPlayback. */
    public synchronized boolean beginPlayback() {
        if (count == 0) return false;
        playbackStart = chronological(0).timestamp;
        playbackEnd = chronological(count - 1).timestamp;
        playbackSeconds = 0f;
        playing = true;
        return true;
    }

    public synchronized void seek(float secondsFromOldest) {
        if (!playing) return;
        if (!Float.isFinite(secondsFromOldest)) return;
        playbackSeconds = clamp(secondsFromOldest, 0f, durationSeconds());
    }

    /** Advances playback and reports whether it has time remaining. */
    public synchronized boolean advance(float deltaSeconds) {
        if (!playing) return false;
        if (!Float.isFinite(deltaSeconds)) return playbackSeconds < durationSeconds();
        seek(playbackSeconds + deltaSeconds);
        return playbackSeconds < durationSeconds();
    }

    /** Interpolates pose and mesh nodes into out; damage events change at capture boundaries. */
    public synchronized boolean sample(Frame out) {
        if (!playing || out == null || count == 0) return false;
        if (out.structuralNodeDamage.length != nodeCount ||
                out.damageEvents.length != maxDamageEvents * DAMAGE_EVENT_STRIDE ||
                out.trafficPaintIndex.length != maxTrafficCars ||
                out.trafficBrakeLight.length != maxTrafficCars ||
                out.obstacleX.length != Simulation.OBSTACLES.length ||
                out.obstacleIntegrity.length != Simulation.OBSTACLES.length ||
                out.detachedPartPose.length != DETACHED_PART_COUNT * DETACHED_PART_STRIDE ||
                out.detachedPartActive.length != DETACHED_PART_COUNT)
            throw new IllegalArgumentException("Frame was made for a different ReplayBuffer");
        double target = playbackStart + playbackSeconds;
        if (target <= chronological(0).timestamp) {
            copy(chronological(0), out);
        } else if (target >= playbackEnd) {
            copy(chronological(count - 1), out);
        } else {
            int low = 0, high = count - 1;
            while (low + 1 < high) {
                int mid = (low + high) >>> 1;
                if (chronological(mid).timestamp <= target) low = mid;
                else high = mid;
            }
            Frame before = chronological(low), after = chronological(high);
            float t = (float) ((target - before.timestamp) /
                    Math.max(1e-9, after.timestamp - before.timestamp));
            interpolate(before, after, t, out);
        }
        out.timeSeconds = playbackSeconds;
        return true;
    }

    /** Leaving playback never writes recorded data back into the live vehicle. */
    public synchronized void endPlayback() {
        playing = false;
        lastCaptureSeconds = Double.NEGATIVE_INFINITY;
    }

    public synchronized boolean isPlaying() { return playing; }
    public synchronized int frameCount() { return count; }
    public synchronized float playbackSeconds() { return playbackSeconds; }
    public synchronized float durationSeconds() {
        if (count < 2) return 0f;
        return (float) (playing ? playbackEnd - playbackStart
                : chronological(count - 1).timestamp - chronological(0).timestamp);
    }

    private Frame chronological(int index) { return ring[(head + index) % ring.length]; }

    private static void copy(Frame from, Frame to) {
        scalarCopy(from, to);
        System.arraycopy(from.suspension, 0, to.suspension, 0, 4);
        System.arraycopy(from.wheelSpin, 0, to.wheelSpin, 0, 4);
        System.arraycopy(from.wheelAngularSpeed, 0, to.wheelAngularSpeed, 0, 4);
        System.arraycopy(from.tireSlip, 0, to.tireSlip, 0, 4);
        System.arraycopy(from.wheelDamage, 0, to.wheelDamage, 0, 4);
        System.arraycopy(from.wheelAlignment, 0, to.wheelAlignment, 0, 4);
        System.arraycopy(from.detachedPartPose, 0, to.detachedPartPose, 0,
                from.detachedPartPose.length);
        System.arraycopy(from.detachedPartActive, 0, to.detachedPartActive, 0,
                from.detachedPartActive.length);
        System.arraycopy(from.structuralNodes, 0, to.structuralNodes, 0, from.structuralNodes.length);
        System.arraycopy(from.structuralNodeDamage, 0, to.structuralNodeDamage, 0,
                from.structuralNodeDamage.length);
        System.arraycopy(from.damageEvents, 0, to.damageEvents, 0,
                from.damageEventCount * DAMAGE_EVENT_STRIDE);
        System.arraycopy(from.traffic, 0, to.traffic, 0, from.trafficCount * TRAFFIC_STRIDE);
        System.arraycopy(from.trafficPaintIndex, 0, to.trafficPaintIndex, 0, from.trafficCount);
        System.arraycopy(from.trafficActive, 0, to.trafficActive, 0, from.trafficCount);
        System.arraycopy(from.trafficBrakeLight, 0, to.trafficBrakeLight, 0,
                from.trafficCount);
        System.arraycopy(from.obstacleX, 0, to.obstacleX, 0, from.obstacleCount);
        System.arraycopy(from.obstacleZ, 0, to.obstacleZ, 0, from.obstacleCount);
        System.arraycopy(from.obstacleIntegrity, 0, to.obstacleIntegrity, 0,
                from.obstacleCount);
        System.arraycopy(from.obstacleActive, 0, to.obstacleActive, 0, from.obstacleCount);
    }

    private static void scalarCopy(Frame from, Frame to) {
        to.timestamp = from.timestamp;
        to.vehicleType = from.vehicleType; to.gear = from.gear;
        to.x = from.x; to.y = from.y; to.z = from.z;
        to.yaw = from.yaw; to.pitch = from.pitch; to.roll = from.roll;
        to.speedKmh = from.speedKmh; to.rpm = from.rpm;
        to.visualSteerAngle = from.visualSteerAngle;
        to.turboSpool = from.turboSpool; to.engineTemperature = from.engineTemperature;
        to.rainIntensity = from.rainIntensity; to.cloudCover = from.cloudCover;
        to.lightLevel = from.lightLevel; to.visibilityMeters = from.visibilityMeters;
        to.asphaltWetness = from.asphaltWetness; to.gravelWetness = from.gravelWetness;
        to.grassWetness = from.grassWetness;
        to.asphaltWaterFilmMm = from.asphaltWaterFilmMm;
        to.engineHealth = from.engineHealth; to.structuralHealth = from.structuralHealth;
        to.steeringBias = from.steeringBias;
        to.glassDamage = from.glassDamage; to.hoodDamage = from.hoodDamage;
        to.frontBumperDamage = from.frontBumperDamage; to.rearBumperDamage = from.rearBumperDamage;
        to.roofDamage = from.roofDamage; to.leftDoorDamage = from.leftDoorDamage;
        to.rightDoorDamage = from.rightDoorDamage; to.trunkDamage = from.trunkDamage;
        to.aeroDamage = from.aeroDamage; to.fracturedBeamCount = from.fracturedBeamCount;
        to.brakeLight = from.brakeLight; to.manualGearbox = from.manualGearbox;
        to.upgradeAero = from.upgradeAero; to.upgradeTurbo = from.upgradeTurbo;
        to.upgradeBrakes = from.upgradeBrakes; to.upgradeTires = from.upgradeTires;
        to.upgradeStructure = from.upgradeStructure;
        to.frontWheelOffsetMm = from.frontWheelOffsetMm;
        to.rearWheelOffsetMm = from.rearWheelOffsetMm;
        to.frontRideHeightMm = from.frontRideHeightMm;
        to.rearRideHeightMm = from.rearRideHeightMm;
        to.damageEventCount = from.damageEventCount;
        to.damageEventRevision = from.damageEventRevision;
        to.trafficCount = from.trafficCount;
        to.obstacleCount = from.obstacleCount;
    }

    private static void interpolate(Frame before, Frame after, float t, Frame out) {
        scalarCopy(before, out);
        out.x = mix(before.x, after.x, t);
        out.y = mix(before.y, after.y, t);
        out.z = mix(before.z, after.z, t);
        out.yaw = angleMix(before.yaw, after.yaw, t);
        out.pitch = angleMix(before.pitch, after.pitch, t);
        out.roll = angleMix(before.roll, after.roll, t);
        out.speedKmh = mix(before.speedKmh, after.speedKmh, t);
        out.rpm = mix(before.rpm, after.rpm, t);
        out.visualSteerAngle = angleMix(before.visualSteerAngle, after.visualSteerAngle, t);
        out.turboSpool = mix(before.turboSpool, after.turboSpool, t);
        out.engineTemperature = mix(before.engineTemperature, after.engineTemperature, t);
        out.rainIntensity = mix(before.rainIntensity, after.rainIntensity, t);
        out.cloudCover = mix(before.cloudCover, after.cloudCover, t);
        out.lightLevel = mix(before.lightLevel, after.lightLevel, t);
        out.visibilityMeters = mix(before.visibilityMeters, after.visibilityMeters, t);
        out.asphaltWetness = mix(before.asphaltWetness, after.asphaltWetness, t);
        out.gravelWetness = mix(before.gravelWetness, after.gravelWetness, t);
        out.grassWetness = mix(before.grassWetness, after.grassWetness, t);
        out.asphaltWaterFilmMm = mix(before.asphaltWaterFilmMm,
                after.asphaltWaterFilmMm, t);
        out.engineHealth = mix(before.engineHealth, after.engineHealth, t);
        out.structuralHealth = mix(before.structuralHealth, after.structuralHealth, t);
        out.steeringBias = mix(before.steeringBias, after.steeringBias, t);
        mixArray(before.suspension, after.suspension, t, out.suspension);
        mixArray(before.wheelSpin, after.wheelSpin, t, out.wheelSpin);
        mixArray(before.wheelAngularSpeed, after.wheelAngularSpeed, t, out.wheelAngularSpeed);
        mixArray(before.tireSlip, after.tireSlip, t, out.tireSlip);
        mixArray(before.wheelDamage, after.wheelDamage, t, out.wheelDamage);
        mixArray(before.wheelAlignment, after.wheelAlignment, t, out.wheelAlignment);
        System.arraycopy(before.detachedPartActive, 0, out.detachedPartActive, 0,
                DETACHED_PART_COUNT);
        System.arraycopy(before.detachedPartPose, 0, out.detachedPartPose, 0,
                before.detachedPartPose.length);
        for (int i = 0, j = 0; i < DETACHED_PART_COUNT;
             i++, j += DETACHED_PART_STRIDE) {
            if (!before.detachedPartActive[i] || !after.detachedPartActive[i]) continue;
            out.detachedPartPose[j] = mix(before.detachedPartPose[j], after.detachedPartPose[j], t);
            out.detachedPartPose[j + 1] = mix(before.detachedPartPose[j + 1],
                    after.detachedPartPose[j + 1], t);
            out.detachedPartPose[j + 2] = mix(before.detachedPartPose[j + 2],
                    after.detachedPartPose[j + 2], t);
            for (int angle = 3; angle < DETACHED_PART_STRIDE; angle++)
                out.detachedPartPose[j + angle] = angleMix(before.detachedPartPose[j + angle],
                        after.detachedPartPose[j + angle], t);
        }
        mixArray(before.structuralNodes, after.structuralNodes, t, out.structuralNodes);
        mixArray(before.structuralNodeDamage, after.structuralNodeDamage,
                t, out.structuralNodeDamage);
        System.arraycopy(before.damageEvents, 0, out.damageEvents, 0,
                before.damageEventCount * DAMAGE_EVENT_STRIDE);
        System.arraycopy(before.trafficPaintIndex, 0, out.trafficPaintIndex, 0,
                before.trafficCount);
        System.arraycopy(before.trafficActive, 0, out.trafficActive, 0,
                before.trafficCount);
        System.arraycopy(before.trafficBrakeLight, 0, out.trafficBrakeLight, 0,
                before.trafficCount);
        System.arraycopy(before.traffic, 0, out.traffic, 0,
                before.trafficCount * TRAFFIC_STRIDE);
        if (before.trafficCount == after.trafficCount) {
            for (int i = 0, j = 0; i < before.trafficCount; i++, j += TRAFFIC_STRIDE) {
                if (!before.trafficActive[i] || !after.trafficActive[i] ||
                        before.trafficPaintIndex[i] != after.trafficPaintIndex[i]) continue;
                float dx = after.traffic[j] - before.traffic[j];
                float dz = after.traffic[j + 2] - before.traffic[j + 2];
                if (dx * dx + dz * dz > 80f * 80f) continue; // NPC was recycled.
                out.traffic[j] = mix(before.traffic[j], after.traffic[j], t);
                out.traffic[j + 1] = mix(before.traffic[j + 1], after.traffic[j + 1], t);
                out.traffic[j + 2] = mix(before.traffic[j + 2], after.traffic[j + 2], t);
                out.traffic[j + 3] = angleMix(before.traffic[j + 3], after.traffic[j + 3], t);
                out.traffic[j + 4] = mix(before.traffic[j + 4], after.traffic[j + 4], t);
                out.traffic[j + 5] = mix(before.traffic[j + 5], after.traffic[j + 5], t);
                out.traffic[j + 6] = mix(before.traffic[j + 6], after.traffic[j + 6], t);
            }
        }
        System.arraycopy(before.obstacleX, 0, out.obstacleX, 0, before.obstacleCount);
        System.arraycopy(before.obstacleZ, 0, out.obstacleZ, 0, before.obstacleCount);
        System.arraycopy(before.obstacleIntegrity, 0, out.obstacleIntegrity, 0,
                before.obstacleCount);
        System.arraycopy(before.obstacleActive, 0, out.obstacleActive, 0,
                before.obstacleCount);
        if (before.obstacleCount != after.obstacleCount) return;
        for (int i = 0; i < before.obstacleCount; i++) {
            if (!before.obstacleActive[i] || !after.obstacleActive[i]) continue;
            float dx = after.obstacleX[i] - before.obstacleX[i];
            float dz = after.obstacleZ[i] - before.obstacleZ[i];
            if (dx * dx + dz * dz > 80f * 80f) continue;
            out.obstacleX[i] = mix(before.obstacleX[i], after.obstacleX[i], t);
            out.obstacleZ[i] = mix(before.obstacleZ[i], after.obstacleZ[i], t);
            out.obstacleIntegrity[i] = mix(before.obstacleIntegrity[i],
                    after.obstacleIntegrity[i], t);
        }
    }

    private static void mixArray(float[] a, float[] b, float t, float[] out) {
        for (int i = 0; i < out.length; i++) out[i] = mix(a[i], b[i], t);
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static float angleMix(float a, float b, float t) {
        float difference = (float) Math.atan2(Math.sin(b - a), Math.cos(b - a));
        return a + difference * t;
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

    private static float clamp(float value, float lo, float hi) {
        return Math.max(lo, Math.min(hi, value));
    }
}
