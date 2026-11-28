package com.impactvalley.mobile;

/**
 * Rolling vehicle trail recorder for BeamNG-style continuous rewind recovery.
 * Stores only the player's car pose while moving so stationary crash pauses do not
 * create dead rewind time.
 */
public final class VehicleRewindBuffer {
    public static final int DEFAULT_CAPACITY = 1800;
    public static final float REWIND_RATE = 2.0f;
    private static final float MIN_SAMPLE_INTERVAL = 1f / 30f;
    private static final float MIN_STEP_TIME = 0.02f;
    private static final float MAX_STEP_TIME = 0.15f;
    private static final float MIN_MOVE_DIST_SQ = 0.30f * 0.30f;
    private static final float MIN_YAW_DELTA = 0.06f;
    private static final float TELEPORT_RESET_DIST_SQ = 100f * 100f;

    /** Reusable output container populated by {@link #stepRewind(float, Sample)}. */
    public static final class Sample {
        public float x, y, z, yaw, steer;
        public float remainingSeconds;
        public boolean atStart;
    }

    private final int capacity;
    private final float[] xs;
    private final float[] ys;
    private final float[] zs;
    private final float[] yaws;
    private final float[] steers;
    private final float[] times;
    private int head;
    private int count;
    private float pendingDt;
    private float cursorTime;
    private boolean rewinding;

    public VehicleRewindBuffer() {
        this(DEFAULT_CAPACITY);
    }

    public VehicleRewindBuffer(int capacity) {
        if (capacity < 2) throw new IllegalArgumentException("capacity must be >= 2");
        this.capacity = capacity;
        this.xs = new float[capacity];
        this.ys = new float[capacity];
        this.zs = new float[capacity];
        this.yaws = new float[capacity];
        this.steers = new float[capacity];
        this.times = new float[capacity];
    }

    public void clear() {
        head = 0;
        count = 0;
        pendingDt = 0f;
        cursorTime = 0f;
        rewinding = false;
    }

    public int count() {
        return count;
    }

    public boolean isRewinding() {
        return rewinding;
    }

    public float durationSeconds() {
        if (count < 2) return 0f;
        return Math.max(0f, times[slot(count - 1)] - times[slot(0)]);
    }

    /** Remaining rewind fraction from 0 (at oldest sample) to 1 (at newest sample). */
    public float progressFraction() {
        float dur = durationSeconds();
        if (dur <= 1e-4f) return 0f;
        float earliest = times[slot(0)];
        return clamp((cursorTime - earliest) / dur, 0f, 1f);
    }

    /** Records a new trail sample whenever the car moves or turns far enough. */
    public boolean record(Simulation.Car car, float dt) {
        if (car == null || rewinding) return false;
        if (Float.isFinite(dt) && dt > 0f) pendingDt += dt;
        if (count == 0) {
            push(car.x, car.y, car.z, car.yaw, car.visualSteerAngle, 0f);
            pendingDt = 0f;
            return true;
        }
        int last = slot(count - 1);
        float dx = car.x - xs[last];
        float dy = car.y - ys[last];
        float dz = car.z - zs[last];
        float distSq = dx * dx + dy * dy + dz * dz;
        if (distSq > TELEPORT_RESET_DIST_SQ) {
            clear();
            push(car.x, car.y, car.z, car.yaw, car.visualSteerAngle, 0f);
            return true;
        }
        if (pendingDt + 1e-5f < MIN_SAMPLE_INTERVAL) return false;
        float yawDiff = Math.abs(shortestAngleDelta(yaws[last], car.yaw));
        if (distSq < MIN_MOVE_DIST_SQ && yawDiff < MIN_YAW_DELTA) return false;
        float stepTime = clamp(pendingDt, MIN_STEP_TIME, MAX_STEP_TIME);
        push(car.x, car.y, car.z, car.yaw, car.visualSteerAngle, times[last] + stepTime);
        pendingDt = 0f;
        return true;
    }

    /** Starts rewinding from the most recent recorded placement. */
    public boolean beginRewind() {
        if (count <= 0) {
            rewinding = false;
            return false;
        }
        rewinding = true;
        cursorTime = times[slot(count - 1)];
        return true;
    }

    /**
     * Advances the rewind cursor backward by {@code dt * REWIND_RATE} and writes
     * the interpolated placement into {@code out}.
     */
    public boolean stepRewind(float dt, Sample out) {
        if (out == null || count <= 0) return false;
        if (!rewinding) beginRewind();
        float earliest = times[slot(0)];
        if (Float.isFinite(dt) && dt > 0f) {
            cursorTime = Math.max(earliest, cursorTime - dt * REWIND_RATE);
        }
        sampleAt(cursorTime, out);
        out.remainingSeconds = Math.max(0f, cursorTime - earliest);
        out.atStart = count <= 1 || cursorTime <= earliest + 1e-4f;
        return true;
    }

    /**
     * Ends rewinding and trims trail samples newer than the rewound cursor so
     * subsequent driving or another rewind continues cleanly from this spot.
     */
    public void endRewind() {
        if (!rewinding) return;
        rewinding = false;
        pendingDt = 0f;
        if (count <= 1) return;
        Sample current = new Sample();
        sampleAt(cursorTime, current);
        while (count > 1 && times[slot(count - 1)] > cursorTime + 1e-5f) {
            count--;
        }
        int last = slot(count - 1);
        if (Math.abs(times[last] - cursorTime) > 1e-4f && count < capacity) {
            push(current.x, current.y, current.z, current.yaw, current.steer, cursorTime);
        } else {
            xs[last] = current.x;
            ys[last] = current.y;
            zs[last] = current.z;
            yaws[last] = current.yaw;
            steers[last] = current.steer;
            times[last] = cursorTime;
        }
    }

    private void sampleAt(float targetTime, Sample out) {
        if (count == 1 || targetTime <= times[slot(0)]) {
            int first = slot(0);
            out.x = xs[first];
            out.y = ys[first];
            out.z = zs[first];
            out.yaw = yaws[first];
            out.steer = steers[first];
            return;
        }
        int lastIdx = count - 1;
        int lastSlot = slot(lastIdx);
        if (targetTime >= times[lastSlot]) {
            out.x = xs[lastSlot];
            out.y = ys[lastSlot];
            out.z = zs[lastSlot];
            out.yaw = yaws[lastSlot];
            out.steer = steers[lastSlot];
            return;
        }
        int lo = 0;
        int hi = lastIdx;
        while (lo + 1 < hi) {
            int mid = (lo + hi) >>> 1;
            if (times[slot(mid)] <= targetTime) lo = mid;
            else hi = mid;
        }
        int s0 = slot(lo);
        int s1 = slot(hi);
        float span = times[s1] - times[s0];
        float alpha = span > 1e-5f ? clamp((targetTime - times[s0]) / span, 0f, 1f) : 0f;
        out.x = xs[s0] + (xs[s1] - xs[s0]) * alpha;
        out.y = ys[s0] + (ys[s1] - ys[s0]) * alpha;
        out.z = zs[s0] + (zs[s1] - zs[s0]) * alpha;
        out.yaw = wrapAngle(yaws[s0] + shortestAngleDelta(yaws[s0], yaws[s1]) * alpha);
        out.steer = steers[s0] + (steers[s1] - steers[s0]) * alpha;
    }

    private void push(float x, float y, float z, float yaw, float steer, float time) {
        int dst;
        if (count == capacity) {
            dst = head;
            head = (head + 1) % capacity;
        } else {
            dst = (head + count) % capacity;
            count++;
        }
        xs[dst] = x;
        ys[dst] = y;
        zs[dst] = z;
        yaws[dst] = yaw;
        steers[dst] = steer;
        times[dst] = time;
    }

    private int slot(int chronologicalIndex) {
        return (head + chronologicalIndex) % capacity;
    }

    private static float shortestAngleDelta(float from, float to) {
        float pi = (float) Math.PI;
        float delta = (to - from) % (2f * pi);
        if (delta > pi) delta -= 2f * pi;
        if (delta < -pi) delta += 2f * pi;
        return delta;
    }

    private static float wrapAngle(float angle) {
        float pi = (float) Math.PI;
        angle %= 2f * pi;
        if (angle > pi) angle -= 2f * pi;
        if (angle < -pi) angle += 2f * pi;
        return angle;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
