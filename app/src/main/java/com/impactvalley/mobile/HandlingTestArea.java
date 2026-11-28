package com.impactvalley.mobile;

/**
 * Geometry and fixed-step measurements for the three proving-ground exercises.
 * X/Z are metres, speed is metres per second, and no objects are allocated by
 * {@link Session#update(float, float, float, float, float, float, float)}.
 */
public final class HandlingTestArea {
    public static final int DRAG = 0;
    public static final int SKIDPAD = 1;
    public static final int SLALOM = 2;

    public static final float DRAG_X = 450f;
    public static final float DRAG_START_Z = 700f;
    public static final float DRAG_FINISH_Z = 2300f;
    public static final float DRAG_END_Z = 2650f;
    public static final float SLALOM_X = 325f;
    public static final float SLALOM_START_Z = 850f;
    public static final float SLALOM_FINISH_Z = 1450f;
    public static final int SLALOM_GATE_COUNT = 9;
    public static final float SKIDPAD_X = 450f;
    public static final float SKIDPAD_Z = 400f;
    public static final float SKIDPAD_RADIUS = 55f;
    public static final float SKIDPAD_TARGET_RADIUS = 35f;

    private static final float SLALOM_FIRST_GATE_Z = 900f;
    private static final float SLALOM_GATE_SPACING_Z = 60f;
    private static final float SLALOM_CONE_OFFSET_X = 1.8f;
    private static final float SLALOM_PASS_CLEARANCE_X = 3.2f;
    private static final float SPEED_100_MPS = 100f / 3.6f;
    private static final float SPEED_200_MPS = 200f / 3.6f;
    private static final float STOP_SPEED_MPS = 1f / 3.6f;
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    private HandlingTestArea() { }

    public static float slalomGateZ(int gate) {
        checkGate(gate);
        return SLALOM_FIRST_GATE_Z + gate * SLALOM_GATE_SPACING_Z;
    }

    /** Each cone sits opposite the required passing side. */
    public static float slalomConeX(int gate) {
        checkGate(gate);
        return SLALOM_X + ((gate & 1) == 0
                ? -SLALOM_CONE_OFFSET_X : SLALOM_CONE_OFFSET_X);
    }

    private static void checkGate(int gate) {
        if (gate < 0 || gate >= SLALOM_GATE_COUNT)
            throw new IndexOutOfBoundsException("slalom gate " + gate);
    }

    public static float startX(int mode) {
        checkMode(mode);
        return mode == SLALOM ? SLALOM_X : SKIDPAD_X;
    }

    public static float startZ(int mode) {
        checkMode(mode);
        return mode == DRAG ? DRAG_START_Z
                : mode == SLALOM ? SLALOM_START_Z - 15f
                : SKIDPAD_Z - SKIDPAD_TARGET_RADIUS;
    }

    /** The car points toward +Z for straight tests and east around the skidpad. */
    public static float startYaw(int mode) {
        checkMode(mode);
        return mode == SKIDPAD ? (float) (Math.PI * .5) : (float) Math.PI;
    }

    private static void checkMode(int mode) {
        if (mode < DRAG || mode > SLALOM)
            throw new IllegalArgumentException("handling mode " + mode);
    }

    /** Mutable, allocation-free values for the HUD and saved setup comparisons. */
    public static final class Telemetry {
        public int mode;
        public boolean running;
        public boolean complete;
        public boolean valid;
        public float elapsedSeconds;
        public float distanceM;
        public float speedKmh;
        public float peakSpeedKmh;
        public float averageSlip;
        public float escActiveSeconds;
        /** Actual engine torque from the current physics step, if supplied. */
        public float engineTorqueNm;
        public float peakEngineTorqueNm;
        public float averageEngineTorqueNm;
        public int gear;
        public int gearChanges;
        /** From a staged, near-stationary drag launch. -1 until observed. */
        public float zeroTo100Seconds;
        /** Interval between first reaching 100 and 200 km/h. */
        public float hundredTo200Seconds;
        /** Time from launch to 200 km/h. */
        public float zeroTo200Seconds;
        /** Best continuous pedal-on stop across 100 to 1 km/h. */
        public float brake100to0Meters;
        public float brake100to0Seconds;
        public int gatesCleared;
        public int missedGates;
        public int lapCount;
        public float firstLapSeconds;
        /** 0–100 comparison score; a missed gate or off-course run scores zero. */
        public float score;
    }

    /** One deterministic run; call reset when the driver stages a new car/setup. */
    public static final class Session {
        private final Telemetry telemetry = new Telemetry();
        private boolean sampled;
        private float lastX, lastZ, lastSpeedMps;
        private float slipSeconds, torqueSeconds, currentTorqueNm;
        private float signedSkidRadians, lastSkidAngle;
        private int nextGate;
        private int lastGear;
        private boolean braking;
        private float brakeStartX, brakeStartZ, brakeDistanceM, brakeSeconds;

        public Session(int mode) { reset(mode); }

        public void reset(int mode) {
            checkMode(mode);
            telemetry.mode = mode;
            telemetry.running = telemetry.complete = false;
            telemetry.valid = true;
            telemetry.elapsedSeconds = telemetry.distanceM = 0f;
            telemetry.speedKmh = telemetry.peakSpeedKmh = 0f;
            telemetry.averageSlip = telemetry.escActiveSeconds = 0f;
            telemetry.engineTorqueNm = telemetry.peakEngineTorqueNm =
                    telemetry.averageEngineTorqueNm = -1f;
            telemetry.gear = telemetry.gearChanges = 0;
            telemetry.zeroTo100Seconds = telemetry.hundredTo200Seconds =
                    telemetry.zeroTo200Seconds = -1f;
            telemetry.brake100to0Meters = telemetry.brake100to0Seconds = -1f;
            telemetry.gatesCleared = telemetry.missedGates = telemetry.lapCount = 0;
            telemetry.firstLapSeconds = -1f;
            telemetry.score = 0f;
            sampled = braking = false;
            slipSeconds = torqueSeconds = signedSkidRadians = 0f;
            currentTorqueNm = Float.NaN;
            lastSkidAngle = 0f;
            nextGate = 0;
            lastGear = -1;
            brakeStartX = brakeStartZ = brakeDistanceM = brakeSeconds = 0f;
        }

        public void reset() { reset(telemetry.mode); }

        public Telemetry telemetry() { return telemetry; }

        /**
         * Samples a fixed physics step. tireSlip and escLevel are 0–1. A brake
         * trace is watched on every exercise, including after its finish line.
         */
        public void update(float dt, float x, float z, float speedMps,
                           float tireSlip, float escLevel, float brakePedal) {
            update(dt, x, z, speedMps, tireSlip, escLevel, brakePedal,
                    -99, Float.NaN);
        }

        /** Adds actual gear and engine torque to the same fixed-step telemetry. */
        public void update(float dt, float x, float z, float speedMps,
                           float tireSlip, float escLevel, float brakePedal,
                           int gear, float engineTorqueNm) {
            if (!Float.isFinite(dt) || dt <= 0f || dt > 1f
                    || !Float.isFinite(x) || !Float.isFinite(z)
                    || !Float.isFinite(speedMps)) return;
            speedMps = Math.max(0f, speedMps);
            tireSlip = clamp(finite(tireSlip), 0f, 1f);
            escLevel = clamp(finite(escLevel), 0f, 1f);
            brakePedal = clamp(finite(brakePedal), 0f, 1f);
            telemetry.speedKmh = speedMps * 3.6f;
            if (gear >= -1 && gear <= 6) {
                if (lastGear > 0 && gear > 0 && gear != lastGear
                        && telemetry.running)
                    telemetry.gearChanges++;
                telemetry.gear = gear;
                lastGear = gear;
            }
            currentTorqueNm = Float.isFinite(engineTorqueNm)
                    ? Math.max(0f, engineTorqueNm) : Float.NaN;
            if (Float.isFinite(currentTorqueNm))
                telemetry.engineTorqueNm = currentTorqueNm;
            if (!sampled) {
                sampled = true;
                lastX = x;
                lastZ = z;
                lastSpeedMps = speedMps;
                return;
            }

            updateBraking(dt, x, z, speedMps, brakePedal);
            if (!telemetry.complete) {
                if (telemetry.mode == DRAG)
                    updateDrag(dt, x, z, speedMps, tireSlip, escLevel);
                else if (telemetry.mode == SLALOM)
                    updateSlalom(dt, x, z, speedMps, tireSlip, escLevel);
                else updateSkidpad(dt, x, z, speedMps, tireSlip, escLevel);
            }
            lastX = x;
            lastZ = z;
            lastSpeedMps = speedMps;
        }

        private void updateDrag(float dt, float x, float z, float speed,
                                float slip, float esc) {
            float fromX = lastX, fromZ = lastZ, fromSpeed = lastSpeedMps;
            if (!telemetry.running) {
                if (Math.abs(x - DRAG_X) > 5.5f
                        || Math.abs(z - DRAG_START_Z) > 12f
                        || lastSpeedMps > .5f || speed <= .5f) return;
                float fraction = crossingFraction(lastSpeedMps, speed, .5f);
                fromX = lerp(lastX, x, fraction);
                fromZ = lerp(lastZ, z, fraction);
                fromSpeed = .5f;
                dt *= 1f - fraction;
                telemetry.running = true;
            }
            if (Math.abs(x - DRAG_X) > 10.5f
                    && z >= DRAG_START_Z && z <= DRAG_FINISH_Z)
                telemetry.valid = false;
            float toX = x, toZ = z, toSpeed = speed;
            boolean finish = fromZ < DRAG_FINISH_Z && z >= DRAG_FINISH_Z;
            if (finish) {
                float fraction = crossingFraction(fromZ, z, DRAG_FINISH_Z);
                toX = lerp(fromX, x, fraction);
                toZ = DRAG_FINISH_Z;
                toSpeed = lerp(fromSpeed, speed, fraction);
                dt *= fraction;
            }
            measureStep(dt, fromX, fromZ, fromSpeed,
                    toX, toZ, toSpeed, slip, esc);
            if (finish) finishRun();
        }

        private void updateSlalom(float dt, float x, float z, float speed,
                                  float slip, float esc) {
            float fromX = lastX, fromZ = lastZ, fromSpeed = lastSpeedMps;
            if (!telemetry.running) {
                if (lastZ >= SLALOM_START_Z || z < SLALOM_START_Z
                        || Math.abs(x - SLALOM_X) > 7f) return;
                float fraction = crossingFraction(lastZ, z, SLALOM_START_Z);
                fromX = lerp(lastX, x, fraction);
                fromZ = SLALOM_START_Z;
                fromSpeed = lerp(lastSpeedMps, speed, fraction);
                dt *= 1f - fraction;
                telemetry.running = true;
            }
            if (Math.abs(x - SLALOM_X) > 8f) telemetry.valid = false;
            float toX = x, toZ = z, toSpeed = speed;
            boolean finish = fromZ < SLALOM_FINISH_Z && z >= SLALOM_FINISH_Z;
            if (finish) {
                float fraction = crossingFraction(fromZ, z, SLALOM_FINISH_Z);
                toX = lerp(fromX, x, fraction);
                toZ = SLALOM_FINISH_Z;
                toSpeed = lerp(fromSpeed, speed, fraction);
                dt *= fraction;
            }
            while (nextGate < SLALOM_GATE_COUNT
                    && fromZ < slalomGateZ(nextGate)
                    && toZ >= slalomGateZ(nextGate)) {
                float fraction = crossingFraction(fromZ, toZ, slalomGateZ(nextGate));
                float crossingX = lerp(fromX, toX, fraction);
                float coneX = slalomConeX(nextGate);
                boolean passed = (nextGate & 1) == 0
                        ? crossingX >= coneX + SLALOM_PASS_CLEARANCE_X
                        : crossingX <= coneX - SLALOM_PASS_CLEARANCE_X;
                if (passed) telemetry.gatesCleared++;
                else {
                    telemetry.missedGates++;
                    telemetry.valid = false;
                }
                nextGate++;
            }
            measureStep(dt, fromX, fromZ, fromSpeed,
                    toX, toZ, toSpeed, slip, esc);
            if (finish) {
                if (telemetry.gatesCleared != SLALOM_GATE_COUNT)
                    telemetry.valid = false;
                finishRun();
            }
        }

        private void updateSkidpad(float dt, float x, float z, float speed,
                                   float slip, float esc) {
            float dx = x - SKIDPAD_X, dz = z - SKIDPAD_Z;
            float radius = (float) Math.hypot(dx, dz);
            float angle = (float) Math.atan2(dz, dx);
            if (!telemetry.running) {
                if (Math.abs(radius - SKIDPAD_TARGET_RADIUS) > 4f
                        || speed < 1f) return;
                telemetry.running = true;
                lastSkidAngle = angle;
                return;
            }
            if (Math.abs(radius - SKIDPAD_TARGET_RADIUS) > 8f)
                telemetry.valid = false;
            float delta = wrapAngle(angle - lastSkidAngle);
            lastSkidAngle = angle;
            signedSkidRadians += delta;
            measureStep(dt, lastX, lastZ, lastSpeedMps,
                    x, z, speed, slip, esc);
            telemetry.lapCount = (int) (Math.abs(signedSkidRadians) / TWO_PI);
            if (telemetry.lapCount >= 1) {
                telemetry.firstLapSeconds = telemetry.elapsedSeconds;
                finishRun();
            }
        }

        private void measureStep(float dt, float x0, float z0, float speed0,
                                 float x1, float z1, float speed1,
                                 float slip, float esc) {
            if (dt <= 0f) return;
            float before = telemetry.elapsedSeconds;
            telemetry.elapsedSeconds += dt;
            telemetry.distanceM += (float) Math.hypot(x1 - x0, z1 - z0);
            telemetry.peakSpeedKmh = Math.max(telemetry.peakSpeedKmh,
                    Math.max(speed0, speed1) * 3.6f);
            slipSeconds += slip * dt;
            telemetry.averageSlip = slipSeconds / telemetry.elapsedSeconds;
            telemetry.escActiveSeconds += esc * dt;
            if (Float.isFinite(currentTorqueNm)) {
                torqueSeconds += currentTorqueNm * dt;
                telemetry.peakEngineTorqueNm = Math.max(
                        telemetry.peakEngineTorqueNm, currentTorqueNm);
                telemetry.averageEngineTorqueNm = torqueSeconds
                        / telemetry.elapsedSeconds;
            }
            if (telemetry.mode != DRAG) return;
            if (telemetry.zeroTo100Seconds < 0f && speed0 < SPEED_100_MPS
                    && speed1 >= SPEED_100_MPS)
                telemetry.zeroTo100Seconds = before + dt
                        * crossingFraction(speed0, speed1, SPEED_100_MPS);
            if (telemetry.zeroTo200Seconds < 0f && speed0 < SPEED_200_MPS
                    && speed1 >= SPEED_200_MPS) {
                telemetry.zeroTo200Seconds = before + dt
                        * crossingFraction(speed0, speed1, SPEED_200_MPS);
                if (telemetry.zeroTo100Seconds >= 0f)
                    telemetry.hundredTo200Seconds = telemetry.zeroTo200Seconds
                            - telemetry.zeroTo100Seconds;
            }
        }

        private void updateBraking(float dt, float x, float z, float speed,
                                   float pedal) {
            if (!braking) {
                if (pedal < .5f || lastSpeedMps <= SPEED_100_MPS
                        || speed > SPEED_100_MPS) return;
                float fraction = crossingFraction(lastSpeedMps, speed, SPEED_100_MPS);
                brakeStartX = lerp(lastX, x, fraction);
                brakeStartZ = lerp(lastZ, z, fraction);
                brakeDistanceM = (float) Math.hypot(x - brakeStartX,
                        z - brakeStartZ);
                brakeSeconds = dt * (1f - fraction);
                braking = true;
            } else if (pedal < .25f || speed > lastSpeedMps + 1f) {
                braking = false;
                return;
            } else {
                brakeDistanceM += (float) Math.hypot(x - lastX, z - lastZ);
                brakeSeconds += dt;
            }
            if (speed > STOP_SPEED_MPS) return;
            if (telemetry.brake100to0Meters < 0f
                    || brakeDistanceM < telemetry.brake100to0Meters) {
                telemetry.brake100to0Meters = brakeDistanceM;
                telemetry.brake100to0Seconds = brakeSeconds;
            }
            braking = false;
        }

        private void finishRun() {
            telemetry.running = false;
            telemetry.complete = true;
            if (!telemetry.valid || telemetry.elapsedSeconds <= 0f) {
                telemetry.score = 0f;
                return;
            }
            float timeReference = telemetry.mode == DRAG ? 30f
                    : telemetry.mode == SLALOM ? 21f : 19f;
            float timeScore = 100f * timeReference
                    / (timeReference + telemetry.elapsedSeconds);
            telemetry.score = clamp(timeScore - telemetry.averageSlip * 16f
                    - telemetry.escActiveSeconds * .35f, 0f, 100f);
        }
    }

    private static float crossingFraction(float before, float after, float threshold) {
        float distance = after - before;
        return Math.abs(distance) < .000001f ? 0f
                : clamp((threshold - before) / distance, 0f, 1f);
    }

    private static float wrapAngle(float angle) {
        while (angle > Math.PI) angle -= TWO_PI;
        while (angle < -Math.PI) angle += TWO_PI;
        return angle;
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float finite(float value) { return Float.isFinite(value) ? value : 0f; }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }
}
