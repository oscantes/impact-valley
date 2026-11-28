package com.impactvalley.mobile;

/**
 * Repeatable proving-ground runs. The challenges use the same car, road and
 * damage state as free drive; no separate arcade collision rules are applied.
 * Progress is sampled at the physics rate and never inferred from wheel spin.
 */
public final class CrashChallenges {
    public static final int WALL_TEST = 0;
    public static final int OFFSET_TEST = 1;
    public static final int HIGHWAY_SPRINT = 2;
    public static final int BRAKING_TEST = 3;
    public static final int BRIDGE_RUN = 4;
    public static final int TRAIL_RUN = 5;
    public static final int REST_PARKING = 6;

    public static final int IDLE = 0;
    public static final int RUNNING = 1;
    public static final int COMPLETED = 2;
    public static final int FAILED = 3;

    public static final class Challenge {
        public final String name;
        public final String objective;
        public final float spawnX, spawnZ, spawnYaw;
        public final float timeLimit;

        private Challenge(String name, String objective, float spawnX,
                          float spawnZ, float spawnYaw, float timeLimit) {
            this.name = name;
            this.objective = objective;
            this.spawnX = spawnX;
            this.spawnZ = spawnZ;
            this.spawnYaw = spawnYaw;
            this.timeLimit = timeLimit;
        }
    }

    private static final Challenge[] CHALLENGES = {
            new Challenge("FRONTAL CRASH", "Strike the west test wall above 55 km/h",
                    -34f, -16f, 0f, 35f),
            new Challenge("OFFSET IMPACT", "Hit the offset barrier above 40 km/h",
                    25f, -8f, 0f, 35f),
            new Challenge("HIGHWAY 1 KM", "Cover one kilometre northbound without a crash",
                    -3f, 650f, 0f, 100f),
            new Challenge("100 TO ZERO", "Reach 100 km/h, then stop under braking",
                    -3f, 650f, 0f, 100f),
            new Challenge("COUNTY CROSSING", "Drive across the raised bridge without falling",
                    -210f, RoadNetwork.BRIDGE_Z, (float) Math.PI * .5f, 90f),
            new Challenge("GRAVEL DESCENT", "Follow the western trail to the scenic road",
                    -22f, -68f, 0f, 120f),
            new Challenge("REST STOP", "Park in the marked rest area without contact",
                    150f, RoadNetwork.REST_Z, (float) Math.PI * .5f, 90f)
    };

    public int selected = -1;
    public int status = IDLE;
    public float elapsedSeconds;
    public float travelMetres;
    public float peakSpeedKmh;
    public float resultScore;
    public float impactSpeedKmh;
    public float brakingDistanceMetres;
    public float trailMetres;
    public String result = "";

    private final float[] bestScores = new float[CHALLENGES.length];
    private final float[] bestTimes = new float[CHALLENGES.length];
    private Simulation.DamageEvent lastDamage;
    private boolean positionKnown;
    private float lastX, lastZ, priorSpeed, priorHealth;
    private boolean reachedSpeed;
    private boolean braking;
    private float brakeStartDistance;
    private float parkedSeconds;

    public CrashChallenges() {
        for (int i = 0; i < bestTimes.length; i++) bestTimes[i] = Float.POSITIVE_INFINITY;
    }

    public static int count() { return CHALLENGES.length; }

    public static Challenge challenge(int index) {
        if (index < 0 || index >= CHALLENGES.length)
            throw new IndexOutOfBoundsException("challenge " + index);
        return CHALLENGES[index];
    }

    public float bestScore(int index) { return bestScores[checked(index)]; }

    public float bestTime(int index) { return bestTimes[checked(index)]; }

    /** Loads a completed run saved by the Android host. Invalid old data is ignored. */
    public void restoreBest(int index, float score, float seconds) {
        checked(index);
        if (Float.isFinite(score) && score > 0f && score <= 100f)
            bestScores[index] = Math.max(bestScores[index], score);
        if (Float.isFinite(seconds) && seconds > 0f
                && seconds <= CHALLENGES[index].timeLimit)
            bestTimes[index] = Math.min(bestTimes[index], seconds);
    }

    public void start(int index, Simulation.Car car) {
        checked(index);
        selected = index;
        status = RUNNING;
        elapsedSeconds = travelMetres = peakSpeedKmh = 0f;
        resultScore = impactSpeedKmh = brakingDistanceMetres = trailMetres = 0f;
        result = "";
        positionKnown = false;
        priorSpeed = 0f;
        priorHealth = car == null ? 1f : car.structuralHealth;
        lastDamage = newestDamage(car);
        reachedSpeed = braking = false;
        brakeStartDistance = parkedSeconds = 0f;
    }

    public void abandon() {
        selected = -1;
        status = IDLE;
        result = "";
    }

    /** A repair or vehicle swap ends an active scored run. */
    public void interrupt(String reason) {
        if (status == RUNNING) fail(reason);
    }

    /** Call after the fixed physics step, while holding the simulation lock. */
    public void sample(Simulation.Car car, Simulation.Controls controls, float dt) {
        if (status != RUNNING || car == null || !(dt > 0f) || !Float.isFinite(dt)) return;
        if (!Float.isFinite(car.x) || !Float.isFinite(car.z)
                || !Float.isFinite(car.speedKmh)) {
            fail("Vehicle state is unavailable");
            return;
        }
        dt = Math.min(dt, .1f);
        elapsedSeconds += dt;
        float speed = Math.abs(car.speedKmh);
        peakSpeedKmh = Math.max(peakSpeedKmh, speed);
        float stepMetres = 0f;
        if (positionKnown) {
            stepMetres = (float) Math.hypot(car.x - lastX, car.z - lastZ);
            // A reset or map jump must not complete a timed route.
            if (stepMetres > Math.max(12f, speed / 3.6f * dt + 9f)) {
                fail("Run interrupted by vehicle reset");
                return;
            }
        }
        travelMetres += stepMetres;

        Simulation.DamageEvent damage = newestDamage(car);
        boolean newImpact = damage != null && damage != lastDamage;
        if (newImpact) {
            impactSpeedKmh = Math.max(speed, priorSpeed);
            lastDamage = damage;
        }
        switch (selected) {
            case WALL_TEST:
                checkWall(car, damage, newImpact, -34f, -72f, 55f);
                break;
            case OFFSET_TEST:
                checkWall(car, damage, newImpact, 25f, -47f, 40f);
                break;
            case HIGHWAY_SPRINT:
                if (newImpact) fail("Vehicle contact invalidated the clean run");
                else if (car.z <= -350f && Math.abs(car.x) < 18f
                        && travelMetres >= 900f) {
                    complete(clamp(100f - elapsedSeconds * .75f, 15f, 100f),
                            "One kilometre completed cleanly");
                }
                break;
            case BRAKING_TEST:
                checkBraking(car, controls, speed, newImpact);
                break;
            case BRIDGE_RUN:
                checkBridge(car, newImpact);
                break;
            case TRAIL_RUN:
                checkTrail(car, stepMetres, newImpact);
                break;
            case REST_PARKING:
                checkParking(car, speed, dt, newImpact);
                break;
            default:
                fail("Unknown challenge");
        }
        if (status == RUNNING && elapsedSeconds > challenge(selected).timeLimit)
            fail("Time limit reached");
        lastX = car.x;
        lastZ = car.z;
        priorSpeed = speed;
        priorHealth = car.structuralHealth;
        positionKnown = true;
    }

    private void checkWall(Simulation.Car car, Simulation.DamageEvent damage,
                           boolean newImpact, float wallX, float wallZ,
                           float minimumSpeed) {
        if (!newImpact) return;
        if (Math.abs(car.x - wallX) > 13f || Math.abs(car.z - wallZ) > 8f) {
            fail("Collision was outside the marked wall");
            return;
        }
        if (damage.localZ > -0.65f) {
            fail("Strike the wall with the front of the car");
            return;
        }
        if (impactSpeedKmh < minimumSpeed) {
            fail("Impact speed below target");
            return;
        }
        float healthLoss = Math.max(0f, priorHealth - car.structuralHealth);
        float dent = Math.max(0f, damage.depth);
        if (dent < .02f && healthLoss < .01f) {
            fail("Impact too light to measure");
            return;
        }
        float speedScore = clamp((impactSpeedKmh - minimumSpeed) * 1.35f, 0f, 45f);
        float deformationScore = clamp(dent * 75f + healthLoss * 65f, 0f, 35f);
        float aimScore = 20f * (1f - Math.abs(car.x - wallX) / 13f);
        complete(clamp(speedScore + deformationScore + aimScore, 1f, 100f),
                "Frontal impact recorded at " + Math.round(impactSpeedKmh) + " km/h");
    }

    private void checkBraking(Simulation.Car car, Simulation.Controls controls,
                              float speed, boolean newImpact) {
        if (newImpact) {
            fail("Brake run ended in a collision");
            return;
        }
        if (speed >= 100f) reachedSpeed = true;
        float brake = controls == null ? 0f : controls.brake;
        if (reachedSpeed && !braking && brake > .25f && speed >= 95f) {
            braking = true;
            brakeStartDistance = travelMetres;
        }
        if (!braking) return;
        if (brake < .05f && speed > 12f) {
            braking = false;
            return;
        }
        if (speed <= 5f) {
            brakingDistanceMetres = travelMetres - brakeStartDistance;
            if (brakingDistanceMetres < 2f || brakingDistanceMetres > 300f) {
                fail("Braking distance could not be measured");
                return;
            }
            complete(clamp(130f - brakingDistanceMetres, 10f, 100f),
                    "Stopped in " + Math.round(brakingDistanceMetres) + " m");
        }
    }

    private void checkBridge(Simulation.Car car, boolean newImpact) {
        if (newImpact) {
            fail("Bridge guard or traffic contact");
            return;
        }
        if (car.x > -140f && car.x < 145f) {
            float deck = RoadNetwork.bridgeDeckHeight(car.x, car.z);
            if (Math.abs(car.z - RoadNetwork.BRIDGE_Z) > 7.3f
                    || car.y < deck + .45f) {
                fail("Vehicle left the bridge deck");
                return;
            }
        }
        if (car.x >= 200f && Math.abs(car.z - RoadNetwork.BRIDGE_Z) < 8f
                && travelMetres >= 390f)
            complete(clamp(100f - elapsedSeconds * .8f, 20f, 100f),
                    "County bridge crossed cleanly");
    }

    private void checkTrail(Simulation.Car car, float stepMetres, boolean newImpact) {
        if (newImpact) {
            fail("Trail run ended in a collision");
            return;
        }
        if (RoadNetwork.gravelBlend(car.x, car.z) > .5f)
            trailMetres += stepMetres;
        if (car.x <= -165f && car.z <= -450f
                && trailMetres >= 250f && travelMetres >= 350f)
            complete(clamp(100f - elapsedSeconds * .5f, 20f, 100f),
                    "Gravel trail reached the scenic road");
    }

    private void checkParking(Simulation.Car car, float speed, float dt,
                              boolean newImpact) {
        if (newImpact) {
            fail("Parking run ended in a collision");
            return;
        }
        boolean inBay = car.x > 175f && car.x < 200f
                && car.z > -60f && car.z < -25f;
        if (inBay && speed < 3f) parkedSeconds += dt;
        else parkedSeconds = 0f;
        if (parkedSeconds > 1.8f)
            complete(clamp(100f - elapsedSeconds * .55f, 20f, 100f),
                    "Vehicle parked in the rest area");
    }

    public String progressText() {
        if (status == IDLE || selected < 0) return "FREE DRIVE";
        if (status == COMPLETED || status == FAILED) return result;
        switch (selected) {
            case WALL_TEST:
            case OFFSET_TEST:
                return "Approach the wall  •  " + Math.round(peakSpeedKmh) + " km/h peak";
            case HIGHWAY_SPRINT:
                return Math.min(1000, Math.round(travelMetres)) + " / 1000 m clean";
            case BRAKING_TEST:
                return braking ? "BRAKE  •  " + Math.round(travelMetres - brakeStartDistance)
                        + " m" : reachedSpeed ? "Apply the brakes now" :
                        Math.round(peakSpeedKmh) + " / 100 km/h";
            case BRIDGE_RUN:
                return Math.round(Math.max(0f, Math.min(410f, travelMetres)))
                        + " / 410 m on the bridge";
            case TRAIL_RUN:
                return Math.round(trailMetres) + " m of gravel";
            case REST_PARKING:
                return "Park inside the bay and hold for two seconds";
            default:
                return "Drive to the target";
        }
    }

    private void complete(float score, String message) {
        status = COMPLETED;
        resultScore = score;
        result = message;
        bestScores[selected] = Math.max(bestScores[selected], score);
        bestTimes[selected] = Math.min(bestTimes[selected], elapsedSeconds);
    }

    private void fail(String message) {
        status = FAILED;
        resultScore = 0f;
        result = message;
    }

    private static Simulation.DamageEvent newestDamage(Simulation.Car car) {
        return car == null || car.damageEvents.isEmpty() ? null
                : car.damageEvents.get(car.damageEvents.size() - 1);
    }

    private static int checked(int index) {
        if (index < 0 || index >= CHALLENGES.length)
            throw new IndexOutOfBoundsException("challenge " + index);
        return index;
    }

    private static float clamp(float v, float low, float high) {
        return Math.max(low, Math.min(high, v));
    }
}
