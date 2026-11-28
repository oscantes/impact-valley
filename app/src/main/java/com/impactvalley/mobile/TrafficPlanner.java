package com.impactvalley.mobile;

/**
 * Deterministic, allocation-free highway traffic planning for a bounded group of cars.
 *
 * <p>Positive-X lanes travel toward negative Z. Negative-X lanes travel toward
 * positive Z. Outside the proving ground each carriageway has an inner lane
 * at X = +/-3 m and an outer lane at X = +/-8.5 m. The outer lanes merge before
 * the narrow road through the proving ground. This class owns neither vehicle
 * collision shapes nor rendering; the simulation may apply physical impacts
 * after {@link #step(float, float, float, float, float)} and synchronize the
 * resulting positions and velocities before the next step.</p>
 */
public final class TrafficPlanner {
    public static final float INNER_LANE = 3f;
    public static final float OUTER_LANE = 8.5f;
    public static final float MERGE_START = 230f;
    public static final float NARROW_END = 165f;
    public static final float STREAM_RADIUS = 440f;

    private static final float CAR_LENGTH = 4.55f;
    private static final float HALF_WIDTH = 1.05f;
    private static final float PLAYER_LENGTH = 4.6f;
    private static final float MIN_GAP = (CAR_LENGTH + PLAYER_LENGTH) * .5f + 1.1f;
    private static final float MAX_ACCELERATION = 3.4f;
    private static final float COMFORT_BRAKE = 6.8f;
    private static final float EMERGENCY_BRAKE = 12f;
    private static final float FOLLOW_LOOKAHEAD = 220f;
    private static final float MAX_LATERAL_SPEED = 2.7f;
    private static final float LATERAL_ACCELERATION = 5.2f;
    private static final float CHANGE_COOLDOWN = 5.4f;

    /** One mutable planner state, synchronized with the vehicle physics proxy. */
    public static final class Vehicle {
        public float x, z, vx, vz, yaw, speedKmh, damage;
        public boolean active;
        /** -1 for travel toward negative Z; +1 for travel toward positive Z. */
        public int direction;
        /** 0 inner lane; 1 outer lane whenever the road is wide enough. */
        public int preferredLane;
        /** Stable driver profile, modulo four. */
        public int driverStyle;
        public float targetLaneX;

        private float spawnX, spawnZ;
        private float changeCooldown, stuckSeconds;
        private int recycleSerial;

        private Vehicle() { }

        /** Current forward speed in metres per second. */
        public float forwardSpeed() {
            return Math.max(0f, vz * direction);
        }

        /** Number of times the car was streamed back into driving range. */
        public int recycleCount() {
            return recycleSerial;
        }
    }

    public final Vehicle[] vehicles;
    private final float[] nextX, nextZ, nextVx, nextVz, nextYaw, nextSpeedKmh;
    private final float[] nextTarget, nextCooldown, nextStuck;
    private float wetAsphalt;

    public TrafficPlanner(int capacity) {
        if (capacity < 1 || capacity > 128) throw new IllegalArgumentException("capacity");
        vehicles = new Vehicle[capacity];
        nextX = new float[capacity];
        nextZ = new float[capacity];
        nextVx = new float[capacity];
        nextVz = new float[capacity];
        nextYaw = new float[capacity];
        nextSpeedKmh = new float[capacity];
        nextTarget = new float[capacity];
        nextCooldown = new float[capacity];
        nextStuck = new float[capacity];
        for (int i = 0; i < capacity; i++) vehicles[i] = new Vehicle();
    }

    /**
     * Seeds one highway car. Direction zero leaves a slot inactive, for example
     * when the simulation uses that slot for separate facility-route traffic.
     */
    public void configure(int index, float x, float z, int direction,
                          int preferredLane, int driverStyle) {
        Vehicle v = vehicles[index];
        if (direction != -1 && direction != 0 && direction != 1)
            throw new IllegalArgumentException("direction");
        v.direction = direction;
        v.preferredLane = preferredLane == 0 ? 0 : 1;
        v.driverStyle = Math.floorMod(driverStyle, 4);
        v.spawnX = x;
        v.spawnZ = z;
        reset(index);
    }

    /** Returns one vehicle to its authored starting position and clean condition. */
    public void reset(int index) {
        Vehicle v = vehicles[index];
        v.active = v.direction != 0;
        v.x = v.spawnX;
        v.z = v.spawnZ;
        v.vx = v.vz = v.speedKmh = v.damage = 0f;
        v.yaw = v.direction < 0 ? 0f : (float) Math.PI;
        v.targetLaneX = targetLaneAt(v, v.z);
        v.changeCooldown = v.stuckSeconds = 0f;
        v.recycleSerial = 0;
    }

    public void resetAll() {
        for (int i = 0; i < vehicles.length; i++) reset(i);
    }

    /** Normalized pavement moisture; zero preserves the dry driving plan. */
    public void setWetAsphalt(float wetness) {
        wetAsphalt = safeWetness(wetness);
    }

    /** Paved facility and service roads use the same moisture scale as the highway. */
    public static float localRoadCruise(float dryLimit, float wetness) {
        float dry = Float.isFinite(dryLimit) ? Math.max(0f, dryLimit) : 0f;
        return dry * (1f - .24f * safeWetness(wetness));
    }

    /** Available deceleration for a route car, in metres per second squared. */
    public static float localRoadBrake(float wetness) {
        return 7.5f * (1f - .30f * safeWetness(wetness));
    }

    /** Available drive acceleration for a route car, in metres per second squared. */
    public static float localRoadAcceleration(float wetness) {
        return 3.1f * (1f - .16f * safeWetness(wetness));
    }

    /**
     * Speed cap for a local car following a vehicle on its current heading.
     * Distance is measured between body centres. The time gap grows in rain,
     * while a stopping-distance cap prevents a fast car from closing on a
     * stopped lead vehicle faster than the available road grip allows.
     */
    public static float localRoadFollowingSpeed(float speedLimit, float distance,
                                                float followerSpeed, float leadSpeed,
                                                float wetness) {
        float limit = Float.isFinite(speedLimit) ? Math.max(0f, speedLimit) : 0f;
        if (!Float.isFinite(distance)) return limit;
        if (distance <= 0f) return 0f;
        float wet = safeWetness(wetness);
        float follower = Float.isFinite(followerSpeed) ? Math.max(0f, followerSpeed) : 0f;
        float leader = Float.isFinite(leadSpeed) ? Math.max(0f, leadSpeed) : 0f;
        float standingGap = 5f + .8f * wet;
        float headway = .72f + .68f * wet;
        float following = leader + (distance - standingGap - follower * headway) * .62f;
        float clearance = Math.max(0f, distance - standingGap);
        float stopping = (float) Math.sqrt(leader * leader
                + 2f * localRoadBrake(wet) * clearance);
        return clamp(Math.min(following, stopping), 0f, limit);
    }

    private static float safeWetness(float wetness) {
        return Float.isFinite(wetness) ? clamp(wetness, 0f, 1f) : 0f;
    }

    /**
     * Imports movement and damage after physical collision resolution. Call for
     * each highway car before stepping again; no objects are created.
     */
    public void synchronize(int index, float x, float z, float vx, float vz,
                            float damage, boolean active) {
        Vehicle v = vehicles[index];
        if (v.direction == 0) return;
        v.x = finite(x, v.x);
        v.z = finite(z, v.z);
        v.vx = clamp(finite(vx, 0f), -35f, 35f);
        v.vz = clamp(finite(vz, 0f), -60f, 60f);
        v.damage = clamp(finite(damage, 0f), 0f, 1f);
        v.active = active;
    }

    /**
     * Plans and moves all cars at once, using the same pre-step snapshot for
     * following and lane-change decisions. dt is bounded to one display frame.
     */
    public void step(float dt, float playerX, float playerZ,
                     float playerVx, float playerVz) {
        if (!(dt > 0f) || !Float.isFinite(dt)) return;
        dt = Math.min(.05f, dt);
        playerX = finite(playerX, 0f);
        playerZ = finite(playerZ, 0f);
        playerVx = finite(playerVx, 0f);
        playerVz = finite(playerVz, 0f);

        // Recycle before planning. The search avoids spawning into another car
        // or directly on the player, including after long high-speed runs.
        for (int i = 0; i < vehicles.length; i++) {
            Vehicle v = vehicles[i];
            if (v.active && v.direction != 0
                    && (Math.abs(v.z - playerZ) > STREAM_RADIUS
                    || v.stuckSeconds > 7f && Math.abs(v.z - playerZ) > 220f)) {
                recycle(i, playerX, playerZ);
            }
        }

        for (int i = 0; i < vehicles.length; i++) {
            Vehicle v = vehicles[i];
            if (!v.active || v.direction == 0) continue;
            plan(i, dt, playerX, playerZ, playerVx, playerVz);
        }
        for (int i = 0; i < vehicles.length; i++) {
            Vehicle v = vehicles[i];
            if (!v.active || v.direction == 0) continue;
            v.x = nextX[i];
            v.z = nextZ[i];
            v.vx = nextVx[i];
            v.vz = nextVz[i];
            v.yaw = nextYaw[i];
            v.speedKmh = nextSpeedKmh[i];
            v.targetLaneX = nextTarget[i];
            v.changeCooldown = nextCooldown[i];
            v.stuckSeconds = nextStuck[i];
        }
        resolveCloseFollowing();
    }

    private void plan(int index, float dt, float playerX, float playerZ,
                      float playerVx, float playerVz) {
        Vehicle v = vehicles[index];
        int direction = v.direction;
        float innerX = -direction * INNER_LANE;
        float outerX = -direction * OUTER_LANE;
        boolean merging = isMergeApproach(v.z, direction);
        boolean narrow = Math.abs(v.z) < NARROW_END + 20f;
        float targetX = v.targetLaneX;
        float cooldown = Math.max(0f, v.changeCooldown - dt);

        // A 65 m approach gives an outer-lane car time to cross 5.5 m without
        // snapping sideways at the narrowing road. If blocked, it brakes and
        // waits for an actual gap before making the merge.
        if (merging || narrow) {
            if (laneOpen(v, innerX, playerX, playerZ, playerVx, playerVz,
                    15f, 28f)) {
                targetX = innerX;
            } else if (Math.abs(v.x - innerX) < 2.8f) {
                targetX = innerX;
            }
        } else if (Math.abs(v.z) > MERGE_START + 22f && cooldown <= 0f) {
            boolean outerWanted = v.preferredLane == 1;
            float currentLeader = forwardGap(v, v.x, playerX, playerZ);
            if (!outerWanted && Math.abs(targetX - innerX) < .5f
                    && currentLeader < 42f
                    && laneOpen(v, outerX, playerX, playerZ, playerVx, playerVz,
                    17f, 28f)) {
                targetX = outerX;
                cooldown = CHANGE_COOLDOWN;
            } else if (outerWanted && Math.abs(targetX - outerX) > .5f
                    && laneOpen(v, outerX, playerX, playerZ, playerVx, playerVz,
                    16f, 25f)) {
                targetX = outerX;
                cooldown = CHANGE_COOLDOWN;
            } else if (!outerWanted && Math.abs(targetX - outerX) < .5f
                    && currentLeader > 65f
                    && laneOpen(v, innerX, playerX, playerZ, playerVx, playerVz,
                    16f, 26f)) {
                targetX = innerX;
                cooldown = CHANGE_COOLDOWN;
            }
        }

        float cruise = cruiseSpeed(v.driverStyle) * (1f - .57f * v.damage);
        if (Math.abs(v.z) < MERGE_START + 40f) cruise = Math.min(cruise, 19f);
        cruise *= 1f - .22f * wetAsphalt;
        float speed = v.forwardSpeed();
        float gap = Float.POSITIVE_INFINITY;
        float leadSpeed = cruise;
        float activeLaneX = v.x;
        // A lane change must clear both the starting lane and destination lane.
        for (int i = 0; i < vehicles.length; i++) {
            Vehicle other = vehicles[i];
            if (other == v || !other.active || other.direction != direction) continue;
            float along = (other.z - v.z) * direction;
            if (along <= 0f || along > FOLLOW_LOOKAHEAD) continue;
            float sideCurrent = Math.abs(other.x - activeLaneX);
            float sideTarget = Math.abs(other.x - targetX);
            if (sideCurrent > 2.55f && sideTarget > 2.55f) continue;
            if (along < gap) {
                gap = along;
                leadSpeed = other.forwardSpeed();
            }
        }
        float playerAlong = (playerZ - v.z) * direction;
        if (playerAlong > 0f && playerAlong < FOLLOW_LOOKAHEAD
                && (Math.abs(playerX - activeLaneX) < HALF_WIDTH + 1.3f
                || Math.abs(playerX - targetX) < HALF_WIDTH + 1.3f)
                && playerAlong < gap) {
            gap = playerAlong;
            leadSpeed = Math.max(0f, playerVz * direction);
        }

        float headway = 1.25f + .18f * v.driverStyle + .90f * wetAsphalt;
        float desiredGap = MIN_GAP + speed * headway;
        if (gap < FOLLOW_LOOKAHEAD) {
            // Feed-forward leader speed with proportional gap recovery. A
            // faster follower begins slowing before a hard emergency stop.
            float followingSpeed = Math.max(0f,
                    leadSpeed + (gap - desiredGap) * .46f);
            cruise = Math.min(cruise, followingSpeed);
        }
        if (merging && Math.abs(v.x - innerX) > 2.8f) {
            float distanceToNarrow = Math.max(0f, Math.abs(v.z) - NARROW_END);
            cruise = Math.min(cruise, Math.max(0f,
                    (distanceToNarrow - 8f) * .55f));
        }
        // A cut-in can leave too little room for a comfort stop even while
        // the lead car is still many metres away. Compare the closing-speed
        // stopping distance with the usable gap, keeping a small reserve so
        // a stopped player is not touched by the traffic body.
        float comfortBrake = COMFORT_BRAKE * (1f - .20f * wetAsphalt);
        float emergencyBrake = EMERGENCY_BRAKE * (1f - .35f * wetAsphalt);
        float braking = comfortBrake;
        if (gap < FOLLOW_LOOKAHEAD && speed > leadSpeed) {
            float closingSpeed = speed - leadSpeed;
            float usableGap = Math.max(.5f, gap - MIN_GAP - 1f);
            float neededBrake = closingSpeed * closingSpeed / (2f * usableGap);
            braking = Math.min(emergencyBrake,
                    Math.max(comfortBrake, neededBrake * 1.16f));
        }
        if (gap < MIN_GAP + 3f) braking = emergencyBrake;
        float newSpeed = clamp(speed + clamp(cruise - speed,
                -braking * dt, MAX_ACCELERATION * dt), 0f, 42f);
        float desiredVx = clamp((targetX - v.x) * 1.25f,
                -MAX_LATERAL_SPEED, MAX_LATERAL_SPEED);
        float newVx = v.vx + clamp(desiredVx - v.vx,
                -LATERAL_ACCELERATION * dt, LATERAL_ACCELERATION * dt);
        float newX = clamp(v.x + newVx * dt,
                direction < 0 ? 1.9f : -9.0f,
                direction < 0 ? 9.0f : -1.9f);
        if (newX != v.x + newVx * dt) newVx = 0f;
        float newVz = direction * newSpeed;
        float newZ = v.z + newVz * dt;

        nextX[index] = newX;
        nextZ[index] = newZ;
        nextVx[index] = newVx;
        nextVz[index] = newVz;
        nextYaw[index] = (float) Math.atan2(newVx, -newVz);
        nextSpeedKmh[index] = newSpeed * 3.6f;
        nextTarget[index] = targetX;
        nextCooldown[index] = cooldown;
        nextStuck[index] = newSpeed < .8f && gap > 25f
                ? v.stuckSeconds + dt : 0f;
    }

    private boolean laneOpen(Vehicle vehicle, float targetX, float playerX,
                             float playerZ, float playerVx, float playerVz,
                             float behind, float ahead) {
        // Full-width lane changes take longer than a following response. Keep
        // the gap clear for the entire crossing, including the time spent
        // accelerating sideways from rest. A fixed short lookahead lets fast
        // traffic close from behind while this car is still between lanes.
        float horizon = clamp(Math.abs(targetX - vehicle.x) / MAX_LATERAL_SPEED
                + .75f, 1.4f, 3.2f);
        float playerAlong = (playerZ - vehicle.z) * vehicle.direction;
        float playerFutureAlong = (playerZ + playerVz * horizon - vehicle.z
                - vehicle.vz * horizon) * vehicle.direction;
        float playerFutureX = playerX + playerVx * horizon;
        boolean playerNearLane = Math.abs(playerX - targetX) < 2.6f
                || Math.abs(playerFutureX - targetX) < 2.6f
                || (playerX - targetX) * (playerFutureX - targetX) <= 0f;
        if (playerNearLane && crossesGap(playerAlong, playerFutureAlong,
                behind, ahead)) return false;
        for (Vehicle other : vehicles) {
            if (other == vehicle || !other.active
                    || other.direction != vehicle.direction) continue;
            float along = (other.z - vehicle.z) * vehicle.direction;
            float relative = other.forwardSpeed() - vehicle.forwardSpeed();
            float expectedAlong = along + relative * horizon;
            float otherFutureX = other.x + other.vx * horizon;
            boolean otherNearLane = Math.abs(other.x - targetX) < 2.7f
                    || Math.abs(otherFutureX - targetX) < 2.7f
                    || Math.abs(other.targetLaneX - targetX) < 2.7f;
            if (otherNearLane && crossesGap(along, expectedAlong,
                    behind, ahead)) return false;
        }
        return true;
    }

    private static boolean crossesGap(float now, float future,
                                      float behind, float ahead) {
        return Math.max(now, future) > -behind
                && Math.min(now, future) < ahead;
    }

    private float forwardGap(Vehicle vehicle, float laneX,
                             float playerX, float playerZ) {
        float gap = Float.POSITIVE_INFINITY;
        float playerAlong = (playerZ - vehicle.z) * vehicle.direction;
        if (playerAlong > 0f && Math.abs(playerX - laneX) < 2.6f)
            gap = playerAlong;
        for (Vehicle other : vehicles) {
            if (other == vehicle || !other.active
                    || other.direction != vehicle.direction
                    || Math.abs(other.x - laneX) >= 2.7f) continue;
            float along = (other.z - vehicle.z) * vehicle.direction;
            if (along > 0f) gap = Math.min(gap, along);
        }
        return gap;
    }

    private void resolveCloseFollowing() {
        // A final short-range guard handles abrupt imported collision velocity
        // changes and the rare case where two independent merges converge.
        for (int i = 0; i < vehicles.length; i++) {
            Vehicle follower = vehicles[i];
            if (!follower.active || follower.direction == 0) continue;
            for (int j = 0; j < vehicles.length; j++) {
                Vehicle lead = vehicles[j];
                if (i == j || !lead.active || lead.direction != follower.direction
                        || Math.abs(lead.x - follower.x) > 2.05f) continue;
                float gap = (lead.z - follower.z) * follower.direction;
                if (gap <= 0f || gap >= MIN_GAP) continue;
                follower.z = lead.z - follower.direction * MIN_GAP;
                float leadSpeed = lead.forwardSpeed();
                if (follower.forwardSpeed() > leadSpeed) {
                    follower.vz = follower.direction * leadSpeed;
                    follower.speedKmh = leadSpeed * 3.6f;
                }
            }
        }
    }

    private void recycle(int index, float playerX, float playerZ) {
        Vehicle v = vehicles[index];
        v.recycleSerial++;
        int direction = v.direction;
        int seed = (index * 137 + v.recycleSerial * 71) & 0x7fffffff;
        float bestZ = playerZ + direction * (240f + seed % 170);
        float bestLane = -direction * (v.preferredLane == 0 ? INNER_LANE : OUTER_LANE);
        float bestClearance = -1f;
        for (int attempt = 0; attempt < 28; attempt++) {
            int offset = (seed + attempt * 53) % 170;
            float sign = (attempt & 1) == 0 ? 1f : -1f;
            float candidateZ = playerZ + direction * sign * (240f + offset);
            float lane = -direction * (attempt % 4 < 2
                    ? v.preferredLane == 0 ? INNER_LANE : OUTER_LANE
                    : v.preferredLane == 0 ? OUTER_LANE : INNER_LANE);
            if (Math.abs(candidateZ) < MERGE_START) lane = -direction * INNER_LANE;
            float clearance = Math.abs(candidateZ - playerZ);
            if (Math.abs(playerX - lane) < 2.8f) clearance -= 50f;
            for (int j = 0; j < vehicles.length; j++) {
                Vehicle other = vehicles[j];
                if (j == index || !other.active || other.direction != direction
                        || Math.abs(other.x - lane) > 2.8f) continue;
                clearance = Math.min(clearance, Math.abs(candidateZ - other.z));
            }
            if (clearance > bestClearance) {
                bestClearance = clearance;
                bestZ = candidateZ;
                bestLane = lane;
            }
            if (clearance > 42f) break;
        }
        v.x = bestLane;
        v.z = bestZ;
        v.vx = 0f;
        v.vz = direction * (15f + v.driverStyle * 2.4f);
        v.yaw = direction < 0 ? 0f : (float) Math.PI;
        v.speedKmh = Math.abs(v.vz) * 3.6f;
        v.targetLaneX = bestLane;
        v.changeCooldown = 2.8f;
        v.stuckSeconds = 0f;
        v.damage = 0f;
    }

    private static float targetLaneAt(Vehicle v, float z) {
        float lane = Math.abs(z) < MERGE_START
                ? INNER_LANE : v.preferredLane == 0 ? INNER_LANE : OUTER_LANE;
        return -v.direction * lane;
    }

    private static boolean isMergeApproach(float z, int direction) {
        return z * direction < 0f && Math.abs(z) < MERGE_START;
    }

    private static float cruiseSpeed(int style) {
        switch (style) {
            case 0: return 18.5f;
            case 1: return 21.0f;
            case 2: return 24.0f;
            default: return 27.0f;
        }
    }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    private static float finite(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }
}
