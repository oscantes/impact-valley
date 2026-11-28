package com.impactvalley.mobile;

/**
 * Records useful driving measurements from fixed-step physics snapshots.
 * A session survives vehicle repairs and teleports; an active speed run does not.
 * All distances use chassis movement in metres, never wheel rotation, so a
 * burnout cannot count as a quarter-mile run.
 */
public final class DriveSession {
    private static final float QUARTER_MILE_METRES = 402.336f;
    private static final float GRAVITY = 9.81f;

    public float elapsedSeconds;
    public float distanceMetres;
    public float offroadMetres;
    public float longestCleanRunMetres;
    public float currentCleanRunMetres;
    public float peakSpeedKmh;
    public float peakAccelerationG;
    public float peakBrakingG;
    public float peakCorneringG;
    public float airborneSeconds;
    public float averageSlip;
    public float biggestDentMetres;
    public float bestZeroToHundredSeconds = Float.POSITIVE_INFINITY;
    public float bestZeroToTwoHundredSeconds = Float.POSITIVE_INFINITY;
    public float bestQuarterMileSeconds = Float.POSITIVE_INFINITY;
    public float bestHundredToZeroMetres = Float.POSITIVE_INFINITY;
    public int crashes;
    public int launches;

    private boolean positionKnown;
    private float lastX, lastZ, lastYaw, lastSpeed;
    private float stationarySeconds;
    private boolean launchArmed, launchActive;
    private boolean passedHundred, passedTwoHundred, passedQuarter;
    private float launchStartTime, launchStartDistance;
    private boolean brakingActive;
    private float brakeStartDistance;
    private Simulation.DamageEvent lastDamageEvent;

    public void reset() {
        elapsedSeconds = distanceMetres = offroadMetres = 0f;
        longestCleanRunMetres = currentCleanRunMetres = 0f;
        peakSpeedKmh = peakAccelerationG = peakBrakingG = peakCorneringG = 0f;
        airborneSeconds = averageSlip = biggestDentMetres = 0f;
        bestZeroToHundredSeconds = bestZeroToTwoHundredSeconds = Float.POSITIVE_INFINITY;
        bestQuarterMileSeconds = bestHundredToZeroMetres = Float.POSITIVE_INFINITY;
        crashes = launches = 0;
        positionKnown = false;
        stationarySeconds = 0f;
        launchArmed = launchActive = brakingActive = false;
        lastDamageEvent = null;
    }

    /** Call once per simulation slice with the same dt used by the physics step. */
    public void sample(Simulation.Car car, Simulation.Controls controls, float dt) {
        if (car == null || !(dt > 0f) || !Float.isFinite(dt)) return;
        dt = Math.min(dt, .1f);
        elapsedSeconds += dt;
        float x = car.x, y = car.y, z = car.z;
        float speed = Math.abs(car.speedKmh);
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)
                || !Float.isFinite(speed)) return;

        float travelled = 0f;
        if (positionKnown) {
            float dx = x - lastX, dz = z - lastZ;
            travelled = (float) Math.hypot(dx, dz);
            // Repair does not teleport. Reset and car selection do, so they
            // cancel the current timed run instead of awarding free distance.
            if (travelled > Math.max(12f, speed * dt / 3.6f + 9f)) {
                travelled = 0f;
                cancelActiveRuns();
                currentCleanRunMetres = 0f;
                stationarySeconds = 0f;
            }
            float longitudinalG = (speed - lastSpeed) / (3.6f * dt * GRAVITY);
            if (longitudinalG > 0f) peakAccelerationG = Math.max(peakAccelerationG,
                    Math.min(8f, longitudinalG));
            else peakBrakingG = Math.max(peakBrakingG, Math.min(8f, -longitudinalG));
            float deltaYaw = wrap(car.yaw - lastYaw);
            float angularRate = Math.abs(deltaYaw / dt);
            float corneringG = speed / 3.6f * angularRate / GRAVITY;
            peakCorneringG = Math.max(peakCorneringG, Math.min(8f, corneringG));
        }
        distanceMetres += travelled;
        currentCleanRunMetres += travelled;
        longestCleanRunMetres = Math.max(longestCleanRunMetres, currentCleanRunMetres);
        offroadMetres += travelled * Simulation.offroadBlend(x, z);
        peakSpeedKmh = Math.max(peakSpeedKmh, speed);

        float slip = 0f;
        float wheelLoad = 0f;
        for (int i = 0; i < 4; i++) {
            slip += Math.max(0f, Math.min(1f, car.tireSlip[i]));
            wheelLoad += Math.max(0f, car.wheelLoad[i]);
        }
        float sampleSlip = slip * .25f;
        averageSlip += (sampleSlip - averageSlip) * Math.min(1f, dt * 2f);
        if (wheelLoad < 200f && y > RoadNetwork.drivingSurfaceHeight(x, z, y) + 1.16f)
            airborneSeconds += dt;

        Simulation.DamageEvent damage = car.damageEvents.isEmpty() ? null
                : car.damageEvents.get(car.damageEvents.size() - 1);
        if (damage != null && damage != lastDamageEvent) {
            crashes++;
            biggestDentMetres = Math.max(biggestDentMetres, damage.depth);
            currentCleanRunMetres = 0f;
            cancelActiveRuns();
        }
        lastDamageEvent = damage;

        updateLaunch(speed, dt);
        updateBraking(speed, controls);
        lastX = x;
        lastZ = z;
        lastYaw = car.yaw;
        lastSpeed = speed;
        positionKnown = true;
    }

    private void updateLaunch(float speed, float dt) {
        if (speed < 3f) {
            stationarySeconds += dt;
            if (stationarySeconds >= .45f) {
                launchArmed = true;
                if (launchActive) cancelActiveRuns();
            }
        } else if (speed > 5f) {
            stationarySeconds = 0f;
        }
        if (launchArmed && !launchActive && speed >= 5f) {
            launchActive = true;
            launchArmed = false;
            launchStartTime = elapsedSeconds;
            launchStartDistance = distanceMetres;
            passedHundred = passedTwoHundred = passedQuarter = false;
            launches++;
        }
        if (!launchActive) return;
        float runTime = elapsedSeconds - launchStartTime;
        if (!passedHundred && speed >= 100f) {
            passedHundred = true;
            bestZeroToHundredSeconds = Math.min(bestZeroToHundredSeconds, runTime);
        }
        if (!passedTwoHundred && speed >= 200f) {
            passedTwoHundred = true;
            bestZeroToTwoHundredSeconds = Math.min(bestZeroToTwoHundredSeconds, runTime);
        }
        if (!passedQuarter && distanceMetres - launchStartDistance >= QUARTER_MILE_METRES) {
            passedQuarter = true;
            bestQuarterMileSeconds = Math.min(bestQuarterMileSeconds, runTime);
        }
        if (runTime > 120f || (passedTwoHundred && passedQuarter)) launchActive = false;
    }

    private void updateBraking(float speed, Simulation.Controls controls) {
        float brake = controls == null ? 0f : controls.brake;
        if (!brakingActive && brake > .25f && speed >= 95f) {
            brakingActive = true;
            brakeStartDistance = distanceMetres;
        }
        if (!brakingActive) return;
        if (speed <= 5f) {
            float metres = distanceMetres - brakeStartDistance;
            if (metres > 1f && metres < 400f)
                bestHundredToZeroMetres = Math.min(bestHundredToZeroMetres, metres);
            brakingActive = false;
        } else if (brake <= .08f || distanceMetres - brakeStartDistance > 400f) {
            brakingActive = false;
        }
    }

    private void cancelActiveRuns() {
        launchActive = false;
        brakingActive = false;
    }

    public float currentLaunchSeconds() {
        return launchActive ? elapsedSeconds - launchStartTime : 0f;
    }

    public float currentLaunchDistanceMetres() {
        return launchActive ? distanceMetres - launchStartDistance : 0f;
    }

    public boolean isLaunchActive() { return launchActive; }

    private static float wrap(float angle) {
        while (angle > Math.PI) angle -= (float) (Math.PI * 2.0);
        while (angle < -Math.PI) angle += (float) (Math.PI * 2.0);
        return angle;
    }
}
