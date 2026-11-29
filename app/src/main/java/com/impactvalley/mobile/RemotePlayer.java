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
    public float targetSteer;

    // Visual & vehicle state
    public int vehicleType;
    public int paintIndex;
    public int detachedMask;
    public float damage;
    public boolean brakeLight;
    public boolean headlights;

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
        targetSteer = 0f;
        vehicleType = 0;
        paintIndex = 0;
        detachedMask = 0;
        damage = 0f;
        brakeLight = false;
        headlights = false;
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
        boolean firstPacket = !active || !peerId.equals(this.id);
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
        this.targetSteer = nsteer;
        this.speedKmh = nspeedKmh;
        this.vehicleType = Math.max(0, Math.min(2, nvehicleType));
        this.paintIndex = Math.max(0, Math.min(4, npaintIndex));
        this.detachedMask = ndetachedMask;
        this.damage = Math.max(0f, Math.min(1f, ndamage));
        this.brakeLight = nbrakeLight;
        this.headlights = nheadlights;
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

    /** Advances smooth dead-reckoning interpolation during fixed physics ticks. */
    public void interpolate(float dt) {
        if (!active) return;
        timeSincePacket += dt;
        bumpCooldown = Math.max(0f, bumpCooldown - dt);
        if (timeSincePacket > 8.0f) {
            reset();
            return;
        }
        // Bounded velocity extrapolation (up to 120 ms) keeps fast cars crisp between 25 Hz packets
        float extrap = Math.min(timeSincePacket, 0.12f);
        float goalX = targetX + targetVx * extrap;
        float goalY = targetY + targetVy * extrap;
        float goalZ = targetZ + targetVz * extrap;

        float posBlend = 1f - (float) Math.exp(-18f * dt);
        float rotBlend = 1f - (float) Math.exp(-16f * dt);
        x += (goalX - x) * posBlend;
        y += (goalY - y) * posBlend;
        z += (goalZ - z) * posBlend;
        vx += (targetVx - vx) * posBlend;
        vy += (targetVy - vy) * posBlend;
        vz += (targetVz - vz) * posBlend;

        yaw = wrapAngle(yaw + shortestAngle(yaw, targetYaw) * rotBlend);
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
