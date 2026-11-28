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
    private static final float FAST_ACCELERATION = 4.6f;
    private static final float RACER_ACCELERATION = 5.8f;
    private static final float RACING_ACCELERATION = 7.4f;
    private static final float COMFORT_BRAKE = 6.8f;
    private static final float RACER_COMFORT_BRAKE = 8.4f;
    private static final float EMERGENCY_BRAKE = 12f;
    private static final float RACER_EMERGENCY_BRAKE = 15.2f;
    private static final float FOLLOW_LOOKAHEAD = 220f;
    private static final float MAX_LATERAL_SPEED = 2.7f;
    private static final float RACER_LATERAL_SPEED = 4.1f;
    private static final float LATERAL_ACCELERATION = 5.2f;
    private static final float RACER_LATERAL_ACCELERATION = 8.4f;
    private static final float CHANGE_COOLDOWN = 5.4f;
    private static final float FAST_CHANGE_COOLDOWN = 2.8f;
    private static final float RACING_CHANGE_COOLDOWN = 1.7f;
    private static final float MAX_STANDARD_SPEED = 42f;
    private static final float MAX_RACER_SPEED = 50f;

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
        /** Continuous cruise multiplier around the style baseline (1.0 = stock). */
        public float speedFactor = 1f;
        /** True for assertive high-speed drivers that challenge rivals on open highway. */
        public boolean racer;
        /** Live state: true while actively dueling the player or another fast car. */
        public boolean racing;
        /** Visual paint/body index synced back to the simulation after dynamic recycles. */
        public int paintIndex;
        public float targetLaneX;

        private float spawnX, spawnZ;
        private int defaultPreferredLane, defaultDriverStyle, defaultPaintIndex;
        private float changeCooldown, stuckSeconds;
        private float raceSeconds, raceTargetSpeed;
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
    private final boolean[] nextRacing;
    private final float[] nextRaceSeconds, nextRaceTarget;
    private float wetAsphalt;
    private long randomSeed;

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
        nextRacing = new boolean[capacity];
        nextRaceSeconds = new float[capacity];
        nextRaceTarget = new float[capacity];
        for (int i = 0; i < capacity; i++) vehicles[i] = new Vehicle();
    }

    /**
     * Enables seeded variation when cars recycle out of streaming range. Passing
     * zero restores the fixed deterministic recycle pattern used by baseline tests.
     */
    public void setRandomSeed(long seed) {
        randomSeed = seed;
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
        v.defaultPreferredLane = preferredLane == 0 ? 0 : 1;
        v.defaultDriverStyle = Math.floorMod(driverStyle, 4);
        v.defaultPaintIndex = index;
        v.spawnX = x;
        v.spawnZ = z;
        reset(index);
    }

    /** Applies randomized driver traits and appearance without altering authored defaults. */
    public void configurePersonality(int index, int preferredLane, int driverStyle,
                                     float speedFactor, boolean racer, int paintIndex) {
        Vehicle v = vehicles[index];
        if (v.direction == 0) return;
        v.preferredLane = preferredLane == 0 ? 0 : 1;
        v.driverStyle = Math.floorMod(driverStyle, 4);
        v.speedFactor = Float.isFinite(speedFactor) ? clamp(speedFactor, .75f, 1.55f) : 1f;
        v.racer = racer;
        v.racing = false;
        v.raceSeconds = 0f;
        v.raceTargetSpeed = 0f;
        v.paintIndex = Math.floorMod(paintIndex, 15);
    }

    /** Seeds a rolling start speed along the vehicle's travel direction. */
    public void setInitialSpeed(int index, float forwardSpeed) {
        Vehicle v = vehicles[index];
        if (v.direction == 0) return;
        float speed = Float.isFinite(forwardSpeed) ? clamp(forwardSpeed, 0f, MAX_RACER_SPEED) : 0f;
        v.vx = 0f;
        v.vz = v.direction * speed;
        v.speedKmh = speed * 3.6f;
    }

    /** Returns one vehicle to its authored starting position and clean condition. */
    public void reset(int index) {
        Vehicle v = vehicles[index];
        v.active = v.direction != 0;
        v.preferredLane = v.defaultPreferredLane;
        v.driverStyle = v.defaultDriverStyle;
        v.speedFactor = 1f;
        v.racer = false;
        v.racing = false;
        v.paintIndex = v.defaultPaintIndex;
        v.x = v.spawnX;
        v.z = v.spawnZ;
        v.vx = v.vz = v.speedKmh = v.damage = 0f;
        v.yaw = v.direction < 0 ? 0f : (float) Math.PI;
        v.targetLaneX = targetLaneAt(v, v.z);
        v.changeCooldown = v.stuckSeconds = 0f;
        v.raceSeconds = v.raceTargetSpeed = 0f;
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
            v.racing = nextRacing[i];
            v.raceSeconds = nextRaceSeconds[i];
            v.raceTargetSpeed = nextRaceTarget[i];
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
        boolean fastDriver = v.racer || v.speedFactor > 1.12f;

        float baseCruise = cruiseSpeed(v.driverStyle) * v.speedFactor;
        float wetCruiseScale = 1f - .22f * wetAsphalt;
        float maxSpeed = v.racer
                ? MAX_RACER_SPEED * (1f - .24f * wetAsphalt)
                : MAX_STANDARD_SPEED;

        // Evaluate racing engagement on open highway for street-racer personalities.
        float raceSeconds = Math.max(0f, v.raceSeconds - dt);
        float raceTarget = v.raceTargetSpeed;
        if (v.racer && !merging && !narrow && Math.abs(v.z) > MERGE_START + 35f
                && v.damage < .35f) {
            float dryMaxRace = MAX_RACER_SPEED;
            float candidateRace = 0f;

            // 1. Race the player when driving fast in the same direction on the highway.
            float playerForward = playerVz * direction;
            float playerAlong = (playerZ - v.z) * direction;
            if (playerForward > 20f && Math.abs(playerX) < 12.5f
                    && playerAlong > -95f && playerAlong < 115f) {
                if (playerAlong > 10f) {
                    // Chase down a fast player ahead.
                    candidateRace = clamp(playerForward + 7.5f,
                            baseCruise + 5f, dryMaxRace);
                } else if (playerAlong >= -25f) {
                    // Door-to-door highway pull.
                    candidateRace = clamp(playerForward + 4.5f,
                            baseCruise + 6f, dryMaxRace);
                } else {
                    // Stay brisk while ahead so the player can reel us back in.
                    candidateRace = clamp(playerForward + 1.5f,
                            baseCruise + 3f, dryMaxRace * .94f);
                }
            }

            // 2. Pack-race nearby fast AI rivals traveling in the same direction.
            for (int i = 0; i < vehicles.length; i++) {
                Vehicle other = vehicles[i];
                if (other == v || !other.active || other.direction != direction
                        || other.damage >= .35f) continue;
                if (!other.racer && other.forwardSpeed() < 28.5f) continue;
                float along = (other.z - v.z) * direction;
                if (along <= -85f || along >= 85f) continue;
                float rivalPush = along > 0f ? 4.8f : 2.2f;
                float aiRace = clamp(
                        Math.max(baseCruise + 4.5f, other.forwardSpeed() + rivalPush),
                        baseCruise + 4f, dryMaxRace * .95f);
                if (aiRace > candidateRace) candidateRace = aiRace;
            }

            if (candidateRace > 0f) {
                raceSeconds = 3.5f;
                raceTarget = raceTarget > 0f
                        ? raceTarget + (candidateRace - raceTarget) * Math.min(1f, dt * 3f)
                        : candidateRace;
            }
        } else {
            raceSeconds = 0f;
        }
        boolean racing = v.racer && raceSeconds > 0f;
        if (!racing) raceTarget = 0f;

        float cruise = racing ? Math.max(baseCruise, raceTarget) : baseCruise;
        cruise *= (1f - .57f * v.damage);
        if (Math.abs(v.z) < MERGE_START + 40f) {
            float narrowCap = fastDriver && !merging && Math.abs(v.x - innerX) < 1.5f
                    ? 24f : 19f;
            cruise = Math.min(cruise, narrowCap);
        }
        cruise *= wetCruiseScale;

        float lateralSpeedLimit = v.racer ? RACER_LATERAL_SPEED : MAX_LATERAL_SPEED;
        float lateralAccel = v.racer ? RACER_LATERAL_ACCELERATION : LATERAL_ACCELERATION;

        // A 65 m approach gives an outer-lane car time to cross 5.5 m without
        // snapping sideways at the narrowing road. If blocked, it brakes and
        // waits for an actual gap before making the merge.
        if (merging || narrow) {
            if (laneOpen(v, innerX, playerX, playerZ, playerVx, playerVz,
                    15f, 28f, lateralSpeedLimit)) {
                targetX = innerX;
            } else if (Math.abs(v.x - innerX) < 2.8f) {
                targetX = innerX;
            }
        } else if (Math.abs(v.z) > MERGE_START + 22f && cooldown <= 0f) {
            if (fastDriver) {
                float currentLaneX = Math.abs(targetX - innerX) <= Math.abs(targetX - outerX)
                        ? innerX : outerX;
                float otherLaneX = currentLaneX == innerX ? outerX : innerX;
                float currentLeader = forwardGap(v, currentLaneX, playerX, playerZ);
                float currentLeadSpeed = forwardLeadSpeed(v, currentLaneX,
                        playerX, playerZ, playerVz, cruise);
                float otherLeader = forwardGap(v, otherLaneX, playerX, playerZ);
                float otherLeadSpeed = forwardLeadSpeed(v, otherLaneX,
                        playerX, playerZ, playerVz, cruise);
                float triggerGap = racing ? 85f : 65f;
                float behindMargin = racing ? 14f : 16f;
                float aheadMargin = racing ? 22f : 26f;
                boolean blocked = currentLeader < triggerGap
                        && (currentLeadSpeed < cruise - 1.8f || (racing && currentLeader < 52f));
                boolean otherBetter = otherLeader > currentLeader + 14f
                        || (otherLeader > 34f && otherLeadSpeed > currentLeadSpeed + 3.0f);
                if (blocked && otherBetter
                        && laneOpen(v, otherLaneX, playerX, playerZ, playerVx, playerVz,
                        behindMargin, aheadMargin, lateralSpeedLimit)) {
                    targetX = otherLaneX;
                    cooldown = racing ? RACING_CHANGE_COOLDOWN : FAST_CHANGE_COOLDOWN;
                } else if (!racing && v.preferredLane == 1 && currentLaneX == innerX
                        && otherLeader > 55f
                        && laneOpen(v, outerX, playerX, playerZ, playerVx, playerVz,
                        16f, 25f, lateralSpeedLimit)) {
                    targetX = outerX;
                    cooldown = FAST_CHANGE_COOLDOWN;
                }
            } else {
                boolean outerWanted = v.preferredLane == 1;
                float currentLeader = forwardGap(v, v.x, playerX, playerZ);
                if (!outerWanted && Math.abs(targetX - innerX) < .5f
                        && currentLeader < 42f
                        && laneOpen(v, outerX, playerX, playerZ, playerVx, playerVz,
                        17f, 28f, lateralSpeedLimit)) {
                    targetX = outerX;
                    cooldown = CHANGE_COOLDOWN;
                } else if (outerWanted && Math.abs(targetX - outerX) > .5f
                        && laneOpen(v, outerX, playerX, playerZ, playerVx, playerVz,
                        16f, 25f, lateralSpeedLimit)) {
                    targetX = outerX;
                    cooldown = CHANGE_COOLDOWN;
                } else if (!outerWanted && Math.abs(targetX - outerX) < .5f
                        && currentLeader > 65f
                        && laneOpen(v, innerX, playerX, playerZ, playerVx, playerVz,
                        16f, 26f, lateralSpeedLimit)) {
                    targetX = innerX;
                    cooldown = CHANGE_COOLDOWN;
                }
            }
        }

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

        float headway = v.racer
                ? (racing ? .86f : 1.05f) + .95f * wetAsphalt
                : fastDriver ? 1.12f + .90f * wetAsphalt
                : 1.25f + .18f * v.driverStyle + .90f * wetAsphalt;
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
        float comfortBrake = (v.racer ? RACER_COMFORT_BRAKE : COMFORT_BRAKE)
                * (1f - .20f * wetAsphalt);
        float emergencyBrake = (v.racer ? RACER_EMERGENCY_BRAKE : EMERGENCY_BRAKE)
                * (1f - .35f * wetAsphalt);
        float braking = comfortBrake;
        if (gap < FOLLOW_LOOKAHEAD && speed > leadSpeed) {
            float closingSpeed = speed - leadSpeed;
            float usableGap = Math.max(.5f, gap - MIN_GAP - 1f);
            float neededBrake = closingSpeed * closingSpeed / (2f * usableGap);
            braking = Math.min(emergencyBrake,
                    Math.max(comfortBrake, neededBrake * 1.16f));
        }
        if (gap < MIN_GAP + 3f) braking = emergencyBrake;
        float acceleration = v.racer
                ? (racing ? RACING_ACCELERATION : RACER_ACCELERATION) * (1f - .16f * wetAsphalt)
                : fastDriver ? FAST_ACCELERATION * (1f - .14f * wetAsphalt)
                : MAX_ACCELERATION;
        float newSpeed = clamp(speed + clamp(cruise - speed,
                -braking * dt, acceleration * dt), 0f, maxSpeed);
        float lateralGain = v.racer ? 1.65f : 1.25f;
        float desiredVx = clamp((targetX - v.x) * lateralGain,
                -lateralSpeedLimit, lateralSpeedLimit);
        float newVx = v.vx + clamp(desiredVx - v.vx,
                -lateralAccel * dt, lateralAccel * dt);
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
        nextRacing[index] = racing;
        nextRaceSeconds[index] = raceSeconds;
        nextRaceTarget[index] = raceTarget;
    }

    private boolean laneOpen(Vehicle vehicle, float targetX, float playerX,
                             float playerZ, float playerVx, float playerVz,
                             float behind, float ahead, float lateralSpeedLimit) {
        // Full-width lane changes take longer than a following response. Keep
        // the gap clear for the entire crossing, including the time spent
        // accelerating sideways from rest. A fixed short lookahead lets fast
        // traffic close from behind while this car is still between lanes.
        float horizon = clamp(Math.abs(targetX - vehicle.x) / lateralSpeedLimit
                + .75f, 1.2f, 3.2f);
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

    private float forwardLeadSpeed(Vehicle vehicle, float laneX,
                                   float playerX, float playerZ, float playerVz,
                                   float fallbackSpeed) {
        float gap = Float.POSITIVE_INFINITY;
        float speed = fallbackSpeed;
        float playerAlong = (playerZ - vehicle.z) * vehicle.direction;
        if (playerAlong > 0f && Math.abs(playerX - laneX) < 2.6f) {
            gap = playerAlong;
            speed = Math.max(0f, playerVz * vehicle.direction);
        }
        for (Vehicle other : vehicles) {
            if (other == vehicle || !other.active
                    || other.direction != vehicle.direction
                    || Math.abs(other.x - laneX) >= 2.7f) continue;
            float along = (other.z - vehicle.z) * vehicle.direction;
            if (along > 0f && along < gap) {
                gap = along;
                speed = other.forwardSpeed();
            }
        }
        return speed;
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
        int seed;
        if (randomSeed != 0L) {
            long rng = mix64(randomSeed ^ (index * 0x9E3779B97F4A7C15L)
                    ^ (v.recycleSerial * 0xBF58476D1CE4E5B9L));
            assignRandomPersonality(v, rng);
            rng = mix64(rng ^ 0x94D049BB133111EBL);
            seed = (int) (rng & 0x7fffffffL);
        } else {
            seed = (index * 137 + v.recycleSerial * 71) & 0x7fffffff;
        }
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
        float spawnSpeed = randomSeed != 0L
                ? clamp(cruiseSpeed(v.driverStyle) * v.speedFactor * (1f - .22f * wetAsphalt),
                        14f, Math.abs(bestZ) < MERGE_START + 40f ? 20f : 38f)
                : 15f + v.driverStyle * 2.4f;
        if (randomSeed != 0L) {
            // Avoid spawning a fast recycled car closing impossibly fast on a slower leader.
            for (int j = 0; j < vehicles.length; j++) {
                Vehicle other = vehicles[j];
                if (j == index || !other.active || other.direction != direction
                        || Math.abs(other.x - bestLane) > 2.7f) continue;
                float ahead = (other.z - bestZ) * direction;
                if (ahead > 0f && ahead < 80f) {
                    float otherSpeed = other.forwardSpeed();
                    float safeCap = otherSpeed + Math.max(0f, (ahead - MIN_GAP - 6f) * .35f);
                    spawnSpeed = Math.min(spawnSpeed, safeCap);
                }
            }
        }
        v.vz = direction * spawnSpeed;
        v.yaw = direction < 0 ? 0f : (float) Math.PI;
        v.speedKmh = Math.abs(v.vz) * 3.6f;
        v.targetLaneX = bestLane;
        v.changeCooldown = v.racer ? 1.5f : 2.8f;
        v.stuckSeconds = 0f;
        v.damage = 0f;
        v.racing = false;
        v.raceSeconds = 0f;
        v.raceTargetSpeed = 0f;
    }

    private static void assignRandomPersonality(Vehicle v, long rng) {
        int roll = (int) Long.remainderUnsigned(rng, 100L);
        rng = mix64(rng);
        float jitter = unitFloat(rng);
        rng = mix64(rng);
        int laneRoll = (int) Long.remainderUnsigned(rng, 100L);
        rng = mix64(rng);
        int bodyRoll = (int) Long.remainderUnsigned(rng, 100L);
        rng = mix64(rng);
        int color = (int) Long.remainderUnsigned(rng, 5L);

        int body;
        if (roll < 20) {
            // Cautious / slow cruiser (~60-72 km/h)
            v.driverStyle = 0;
            v.speedFactor = .88f + jitter * .14f;
            v.racer = false;
            v.preferredLane = laneRoll < 25 ? 1 : 0;
            body = bodyRoll < 50 ? 0 : bodyRoll < 90 ? 1 : 2;
        } else if (roll < 60) {
            // Normal highway commuter (~74-96 km/h)
            v.driverStyle = 1 + (int) (rng & 1L);
            v.speedFactor = .94f + jitter * .16f;
            v.racer = false;
            v.preferredLane = laneRoll < 42 ? 1 : 0;
            body = bodyRoll < 46 ? 0 : bodyRoll < 78 ? 1 : 2;
        } else if (roll < 85) {
            // Fast highway driver (~106-130 km/h)
            v.driverStyle = 3;
            v.speedFactor = 1.10f + jitter * .24f;
            v.racer = false;
            v.preferredLane = laneRoll < 60 ? 1 : 0;
            body = bodyRoll < 40 ? 0 : bodyRoll < 55 ? 1 : 2;
        } else {
            // Street racer (~118-140 km/h base, up to ~180 km/h when racing)
            v.driverStyle = 3;
            v.speedFactor = 1.22f + jitter * .20f;
            v.racer = true;
            v.preferredLane = laneRoll < 62 ? 1 : 0;
            body = bodyRoll < 72 ? 2 : bodyRoll < 94 ? 0 : 1;
        }
        v.paintIndex = paintIndexFor(body, color);
    }

    /** Encodes body type (0..2) and paint color (0..4) into a unique index in 0..14. */
    static int paintIndexFor(int bodyType, int colorIndex) {
        return Math.floorMod(10 * Math.floorMod(bodyType, 3)
                + 6 * Math.floorMod(colorIndex, 5), 15);
    }

    private static long mix64(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static float unitFloat(long bits) {
        return ((bits >>> 40) & 0xFFFFFFL) / (float) (1 << 24);
    }

    private static float targetLaneAt(Vehicle v, float z) {
        float lane = Math.abs(z) < MERGE_START
                ? INNER_LANE : v.preferredLane == 0 ? INNER_LANE : OUTER_LANE;
        return -v.direction * lane;
    }

    private static boolean isMergeApproach(float z, int direction) {
        return z * direction < 0f && Math.abs(z) < MERGE_START;
    }

    static float cruiseSpeed(int style) {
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
