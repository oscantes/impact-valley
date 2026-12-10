package com.impactvalley.mobile;

/** Interpolated state of a remote multiplayer peer vehicle (pure Java, zero allocations). */
public final class RemotePlayer {
    public static final int MAX_REMOTE_PLAYERS = 8;

    public boolean active;
    public String id = "";
    public String name = "Driver";

    // Rendered & collision pose (smoothly interpolated every physics step)
    public float x, y, z;
    public float vx, vy, vz;
    public float yaw, pitch, roll;
    public float steer;
    public float wheelSpin;
    public float speedKmh;
    /** Pre-step pose from the latest fixed physics tick for smooth display interpolation. */
    public float renderPrevX, renderPrevY, renderPrevZ;
    public float renderPrevYaw, renderPrevPitch, renderPrevRoll;
    public float renderPrevSteer, renderPrevWheelSpin;
    public boolean renderPrevValid;

    // Latest network snapshot target
    public float targetX, targetY, targetZ;
    public float targetVx, targetVy, targetVz;
    public float targetYaw, targetPitch, targetRoll;
    public float targetYawRate;
    public float targetSteer;

    // Visual & vehicle state
    public int vehicleType;
    public int paintIndex;
    public int detachedMask;
    public int frontWheelOffsetMm, rearWheelOffsetMm;
    public int frontRideHeightMm, rearRideHeightMm;
    public int aeroLevel, structureLevel, wheelVisualLevel;
    public float aeroDamage;
    public float damage;
    public boolean brakeLight;
    public boolean headlights;
    public boolean hornActive;
    public boolean engineRunning = true;

    // Extended BeamNG-style physical & sensory presence state
    public float rpm = 900f;
    public float throttle;
    public float turboSpool;
    public float tireSlip;
    public float engineTemp = 90f;
    public int turboLevel;
    public int packedRegionDamage;
    public final float[] regionDamage = new float[6];
    public int impactSeq;
    public float pendingSparkBurst;

    // Floating multiplayer chat / quick-chat bubble above 3D nameplate
    public String chatBubbleText = "";
    public float chatBubbleSeconds;

    // Interpolation & staleness tracking
    public float timeSincePacket;
    public float bumpCooldown;

    public void reset() {
        active = false;
        id = "";
        name = "Driver";
        x = y = z = 0f;
        vx = vy = vz = 0f;
        yaw = pitch = roll = 0f;
        steer = wheelSpin = speedKmh = 0f;
        targetX = targetY = targetZ = 0f;
        targetVx = targetVy = targetVz = 0f;
        targetYaw = targetPitch = targetRoll = 0f;
        targetYawRate = 0f;
        targetSteer = 0f;
        vehicleType = 0;
        paintIndex = 0;
        detachedMask = 0;
        frontWheelOffsetMm = 0;
        rearWheelOffsetMm = 0;
        frontRideHeightMm = 0;
        rearRideHeightMm = 0;
        aeroLevel = 0;
        structureLevel = 0;
        wheelVisualLevel = 0;
        aeroDamage = 0f;
        damage = 0f;
        brakeLight = false;
        headlights = false;
        hornActive = false;
        engineRunning = true;
        rpm = 900f;
        throttle = 0f;
        turboSpool = 0f;
        tireSlip = 0f;
        engineTemp = 90f;
        turboLevel = 0;
        packedRegionDamage = 0;
        for (int i = 0; i < 6; i++) regionDamage[i] = 0f;
        impactSeq = 0;
        pendingSparkBurst = 0f;
        chatBubbleText = "";
        chatBubbleSeconds = 0f;
        timeSincePacket = 0f;
        bumpCooldown = 0f;
        invalidateRenderPrev();
    }

    public void captureRenderPrev() {
        renderPrevX = x;
        renderPrevY = y;
        renderPrevZ = z;
        renderPrevYaw = yaw;
        renderPrevPitch = pitch;
        renderPrevRoll = roll;
        renderPrevSteer = steer;
        renderPrevWheelSpin = wheelSpin;
        renderPrevValid = true;
    }

    public void invalidateRenderPrev() {
        renderPrevX = x;
        renderPrevY = y;
        renderPrevZ = z;
        renderPrevYaw = yaw;
        renderPrevPitch = pitch;
        renderPrevRoll = roll;
        renderPrevSteer = steer;
        renderPrevWheelSpin = wheelSpin;
        renderPrevValid = false;
    }

    public void applyNetworkState(String peerId, String playerName,
                                  float nx, float ny, float nz,
                                  float nvx, float nvy, float nvz,
                                  float nyaw, float npitch, float nroll,
                                  float nsteer, float nspeedKmh,
                                  int nvehicleType, int npaintIndex,
                                  int ndetachedMask, float ndamage,
                                  boolean nbrakeLight, boolean nheadlights) {
        float estRpm = 900f + Math.min(5800f, Math.abs(nspeedKmh) * 32f);
        applyNetworkState(peerId, playerName,
                nx, ny, nz, nvx, nvy, nvz,
                nyaw, npitch, nroll, nsteer, nspeedKmh,
                nvehicleType, npaintIndex, ndetachedMask, ndamage,
                nbrakeLight, nheadlights,
                false, true,
                estRpm, Math.abs(nspeedKmh) > 6f ? 0.35f : 0f,
                0f, 0f, 90f, 0, 0, impactSeq);
    }

    public void applyNetworkState(String peerId, String playerName,
                                  float nx, float ny, float nz,
                                  float nvx, float nvy, float nvz,
                                  float nyaw, float npitch, float nroll,
                                  float nsteer, float nspeedKmh,
                                  int nvehicleType, int npaintIndex,
                                  int ndetachedMask, float ndamage,
                                  boolean nbrakeLight, boolean nheadlights,
                                  boolean nhornActive, boolean nengineRunning,
                                  float nrpm, float nthrottle,
                                  float nturboSpool, float ntireSlip,
                                  float nengineTemp, int npackedRegionDamage,
                                  int nturboLevel, int nimpactSeq) {
        applyNetworkState(peerId, playerName,
                nx, ny, nz, nvx, nvy, nvz,
                nyaw, npitch, nroll, nsteer, nspeedKmh,
                nvehicleType, npaintIndex, ndetachedMask, ndamage,
                nbrakeLight, nheadlights, nhornActive, nengineRunning,
                nrpm, nthrottle, nturboSpool, ntireSlip,
                nengineTemp, npackedRegionDamage, nturboLevel, nimpactSeq, 0, 0);
    }

    public void applyNetworkState(String peerId, String playerName,
                                  float nx, float ny, float nz,
                                  float nvx, float nvy, float nvz,
                                  float nyaw, float npitch, float nroll,
                                  float nsteer, float nspeedKmh,
                                  int nvehicleType, int npaintIndex,
                                  int ndetachedMask, float ndamage,
                                  boolean nbrakeLight, boolean nheadlights,
                                  boolean nhornActive, boolean nengineRunning,
                                  float nrpm, float nthrottle,
                                  float nturboSpool, float ntireSlip,
                                  float nengineTemp, int npackedRegionDamage,
                                  int nturboLevel, int nimpactSeq,
                                  int nfrontWheelOffsetMm, int nrearWheelOffsetMm) {
        applyNetworkState(peerId, playerName,
                nx, ny, nz, nvx, nvy, nvz,
                nyaw, npitch, nroll, nsteer, nspeedKmh,
                nvehicleType, npaintIndex, ndetachedMask, ndamage,
                nbrakeLight, nheadlights, nhornActive, nengineRunning,
                nrpm, nthrottle, nturboSpool, ntireSlip,
                nengineTemp, npackedRegionDamage, nturboLevel, nimpactSeq,
                nfrontWheelOffsetMm, nrearWheelOffsetMm, 0, 0);
    }

    /**
     * Packs visual upgrade stages and aero damage into 20 bits (exact in IEEE-754 float,
     * backward-compatible with legacy turboLevel-only values in bits 0..3).
     */
    public static int packVisualUpgrades(int turbo, int aero, int structure,
                                         int wheelVisual, float aeroDmg) {
        int t = Math.max(0, Math.min(5, turbo)) & 0xf;
        int a = Math.max(0, Math.min(5, aero)) & 0xf;
        int s = Math.max(0, Math.min(5, structure)) & 0xf;
        int w = Math.max(0, Math.min(5, wheelVisual)) & 0xf;
        int d = Math.round(Math.max(0f, Math.min(1f, Float.isFinite(aeroDmg) ? aeroDmg : 0f)) * 15f) & 0xf;
        return t | (a << 4) | (s << 8) | (w << 12) | (d << 16);
    }

    public void applyNetworkState(String peerId, String playerName,
                                  float nx, float ny, float nz,
                                  float nvx, float nvy, float nvz,
                                  float nyaw, float npitch, float nroll,
                                  float nsteer, float nspeedKmh,
                                  int nvehicleType, int npaintIndex,
                                  int ndetachedMask, float ndamage,
                                  boolean nbrakeLight, boolean nheadlights,
                                  boolean nhornActive, boolean nengineRunning,
                                  float nrpm, float nthrottle,
                                  float nturboSpool, float ntireSlip,
                                  float nengineTemp, int npackedRegionDamage,
                                  int npackedVisualUpgrades, int nimpactSeq,
                                  int nfrontWheelOffsetMm, int nrearWheelOffsetMm,
                                  int nfrontRideHeightMm, int nrearRideHeightMm) {
        applyNetworkState(peerId, playerName,
                nx, ny, nz, nvx, nvy, nvz,
                nyaw, npitch, nroll, nsteer, nspeedKmh,
                nvehicleType, npaintIndex, ndetachedMask, ndamage,
                nbrakeLight, nheadlights, nhornActive, nengineRunning,
                nrpm, nthrottle, nturboSpool, ntireSlip,
                nengineTemp, npackedRegionDamage, npackedVisualUpgrades, nimpactSeq,
                nfrontWheelOffsetMm, nrearWheelOffsetMm,
                nfrontRideHeightMm, nrearRideHeightMm, 0f);
    }

    public void applyNetworkState(String peerId, String playerName,
                                  float nx, float ny, float nz,
                                  float nvx, float nvy, float nvz,
                                  float nyaw, float npitch, float nroll,
                                  float nsteer, float nspeedKmh,
                                  int nvehicleType, int npaintIndex,
                                  int ndetachedMask, float ndamage,
                                  boolean nbrakeLight, boolean nheadlights,
                                  boolean nhornActive, boolean nengineRunning,
                                  float nrpm, float nthrottle,
                                  float nturboSpool, float ntireSlip,
                                  float nengineTemp, int npackedRegionDamage,
                                  int npackedVisualUpgrades, int nimpactSeq,
                                  int nfrontWheelOffsetMm, int nrearWheelOffsetMm,
                                  int nfrontRideHeightMm, int nrearRideHeightMm,
                                  float nyawRate) {
        boolean firstPacket = !active || !peerId.equals(this.id);
        float prevDamage = this.damage;
        int prevImpactSeq = this.impactSeq;
        this.active = true;
        this.id = peerId;
        this.name = (playerName == null || playerName.isEmpty()) ? "Driver" : playerName;
        this.targetX = nx;
        this.targetY = ny;
        this.targetZ = nz;
        this.targetVx = nvx;
        this.targetVy = nvy;
        this.targetVz = nvz;
        this.targetYaw = nyaw;
        this.targetPitch = npitch;
        this.targetRoll = nroll;
        this.targetYawRate = Float.isFinite(nyawRate)
                ? Math.max(-8f, Math.min(8f, nyawRate)) : 0f;
        this.targetSteer = nsteer;
        this.speedKmh = nspeedKmh;
        this.vehicleType = VehicleCatalog.clampId(nvehicleType);
        this.paintIndex = Math.max(0, Math.min(4, npaintIndex));
        this.detachedMask = ndetachedMask;
        this.frontWheelOffsetMm = VehicleSetup.normalizeWheelOffsetMm(nfrontWheelOffsetMm);
        this.rearWheelOffsetMm = VehicleSetup.normalizeWheelOffsetMm(nrearWheelOffsetMm);
        this.frontRideHeightMm = VehicleSetup.normalizeRideHeightMm(nfrontRideHeightMm);
        this.rearRideHeightMm = VehicleSetup.normalizeRideHeightMm(nrearRideHeightMm);
        this.damage = Math.max(0f, Math.min(1f, ndamage));
        this.brakeLight = nbrakeLight;
        this.headlights = nheadlights;
        this.hornActive = nhornActive;
        this.engineRunning = nengineRunning;
        this.rpm = Math.max(0f, Math.min(8500f, Float.isFinite(nrpm) ? nrpm : 900f));
        this.throttle = Math.max(0f, Math.min(1f, Float.isFinite(nthrottle) ? nthrottle : 0f));
        this.turboSpool = Math.max(0f, Math.min(1f, Float.isFinite(nturboSpool) ? nturboSpool : 0f));
        this.tireSlip = Math.max(0f, Math.min(1f, Float.isFinite(ntireSlip) ? ntireSlip : 0f));
        this.engineTemp = Math.max(20f, Math.min(160f, Float.isFinite(nengineTemp) ? nengineTemp : 90f));
        this.turboLevel = Math.max(0, Math.min(5, npackedVisualUpgrades & 0xf));
        this.aeroLevel = Math.max(0, Math.min(5, (npackedVisualUpgrades >>> 4) & 0xf));
        this.structureLevel = Math.max(0, Math.min(5, (npackedVisualUpgrades >>> 8) & 0xf));
        this.wheelVisualLevel = Math.max(0, Math.min(5, (npackedVisualUpgrades >>> 12) & 0xf));
        this.aeroDamage = Math.max(0f, Math.min(1f, ((npackedVisualUpgrades >>> 16) & 0xf) / 15f));
        this.packedRegionDamage = npackedRegionDamage & 0x00ffffff;
        for (int r = 0; r < 6; r++) {
            regionDamage[r] = ((this.packedRegionDamage >>> (r * 4)) & 0xf) / 15f;
        }
        this.impactSeq = nimpactSeq;
        if (!firstPacket) {
            float damageJump = this.damage - prevDamage;
            if (nimpactSeq > prevImpactSeq || damageJump > 0.025f) {
                float strength = Math.max(0.45f, Math.min(1f, 0.45f + damageJump * 5.5f));
                this.pendingSparkBurst = Math.max(this.pendingSparkBurst, strength);
            }
        }
        this.timeSincePacket = 0f;

        // Snap immediately on first sight or large teleport (> 18 m)
        float dx = nx - x, dy = ny - y, dz = nz - z;
        if (firstPacket || dx * dx + dy * dy + dz * dz > 324f) {
            this.x = nx;
            this.y = ny;
            this.z = nz;
            this.vx = nvx;
            this.vy = nvy;
            this.vz = nvz;
            this.yaw = nyaw;
            this.pitch = npitch;
            this.roll = nroll;
            this.steer = nsteer;
            invalidateRenderPrev();
        }
    }

    public void setChatBubble(String text) {
        if (text == null || text.isEmpty()) return;
        this.chatBubbleText = text.length() > 64 ? text.substring(0, 64) : text;
        this.chatBubbleSeconds = 4.6f;
    }

    /** Advances smooth dead-reckoning interpolation during fixed physics ticks. */
    public void interpolate(float dt) {
        if (!active) return;
        timeSincePacket += dt;
        bumpCooldown = Math.max(0f, bumpCooldown - dt);
        if (chatBubbleSeconds > 0f) {
            chatBubbleSeconds = Math.max(0f, chatBubbleSeconds - dt);
            if (chatBubbleSeconds == 0f) chatBubbleText = "";
        }
        if (timeSincePacket > 8.0f) {
            reset();
            return;
        }
        // Bounded linear + angular velocity extrapolation (up to 100 ms) keeps fast cars crisp between packets
        float extrap = Math.min(timeSincePacket, 0.10f);
        float goalX = targetX + targetVx * extrap;
        float goalY = targetY + targetVy * extrap;
        float goalZ = targetZ + targetVz * extrap;
        float goalYaw = wrapAngle(targetYaw + targetYawRate * extrap);

        float posBlend = 1f - (float) Math.exp(-24f * dt);
        float rotBlend = 1f - (float) Math.exp(-22f * dt);
        x += (goalX - x) * posBlend;
        y += (goalY - y) * posBlend;
        z += (goalZ - z) * posBlend;
        vx += (targetVx - vx) * posBlend;
        vy += (targetVy - vy) * posBlend;
        vz += (targetVz - vz) * posBlend;

        yaw = wrapAngle(yaw + shortestAngle(yaw, goalYaw) * rotBlend);
        pitch += (targetPitch - pitch) * rotBlend;
        roll += (targetRoll - roll) * rotBlend;
        steer += (targetSteer - steer) * rotBlend;

        float forwardMetersPerSec = speedKmh / 3.6f;
        wheelSpin += (forwardMetersPerSec / 0.36f) * dt;
    }

    private static float shortestAngle(float from, float to) {
        float diff = wrapAngle(to - from);
        return diff;
    }

    private static float wrapAngle(float angle) {
        float pi = (float) Math.PI;
        while (angle > pi) angle -= 2f * pi;
        while (angle < -pi) angle += 2f * pi;
        return angle;
    }
}
