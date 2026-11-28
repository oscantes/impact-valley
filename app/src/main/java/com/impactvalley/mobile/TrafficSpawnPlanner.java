package com.impactvalley.mobile;

import java.util.Random;

/** Chooses separated road positions for traffic after a player-requested reset. */
final class TrafficSpawnPlanner {
    private static final int[] HIGHWAY_SLOTS = {0, 2, 3, 5, 7, 9, 1, 4, 6, 8};
    private static final int[] FACILITY_SEGMENTS = {0, 5};
    private static final int[] SERVICE_SEGMENTS = {
            0, 1, 2, 3, 4, 5, 11, 12, 13, 14, 15, 16
    };
    private static final int[] FRONTAGE_SEGMENTS = {
            0, 1, 2, 3, 4, 5, 11, 12, 13, 14, 15, 16
    };
    private static final int[] REST_SEGMENTS = {
            0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11
    };

    private static final int ARCHETYPE_CAUTIOUS = 0;
    private static final int ARCHETYPE_COMMUTER = 1;
    private static final int ARCHETYPE_FAST = 2;
    private static final int ARCHETYPE_RACER = 3;

    static final class Spawn {
        final float x, z, yaw;
        final int waypoint;
        final int preferredLane, driverStyle, paintIndex;
        final float speedFactor, initialSpeed;
        final boolean racer;

        Spawn(float x, float z, float yaw, int waypoint,
              int preferredLane, int driverStyle, float speedFactor,
              boolean racer, int paintIndex, float initialSpeed) {
            this.x = x;
            this.z = z;
            this.yaw = yaw;
            this.waypoint = waypoint;
            this.preferredLane = preferredLane;
            this.driverStyle = driverStyle;
            this.speedFactor = speedFactor;
            this.racer = racer;
            this.paintIndex = paintIndex;
            this.initialSpeed = initialSpeed;
        }
    }

    private TrafficSpawnPlanner() { }

    static Spawn[] plan(float playerX, float playerZ, long seed,
                        float[] facilityRoute, float[] serviceRoute,
                        float[] restRoute, float[] frontageRoute) {
        Random random = new Random(seed);
        Spawn[] result = new Spawn[26];
        // A random phase, individual offsets, and shuffled driver archetypes
        // vary traffic layout, models, colors, and speeds on every reset while
        // maintaining safe clearances in every direction.
        for (int directionGroup = 0; directionGroup < 2; directionGroup++) {
            float phase = between(random, -17f, 17f);
            int direction = directionGroup == 0 ? -1 : 1;
            int[] archetypes = buildHighwayArchetypes(random);
            int[] slotOrder = HIGHWAY_SLOTS.clone();
            shuffle(random, slotOrder);

            for (int local = 0; local < 10; local++) {
                int index = directionGroup * 10 + local;
                int archetype = archetypes[local];
                int driverStyle;
                float speedFactor;
                boolean racer;
                int preferredLane;
                int body;
                int color = random.nextInt(5);
                int bodyRoll = random.nextInt(100);
                if (archetype == ARCHETYPE_CAUTIOUS) {
                    driverStyle = 0;
                    speedFactor = between(random, .88f, 1.02f);
                    racer = false;
                    preferredLane = random.nextInt(100) < 25 ? 1 : 0;
                    body = bodyRoll < 50 ? 0 : bodyRoll < 90 ? 1 : 2;
                } else if (archetype == ARCHETYPE_COMMUTER) {
                    driverStyle = 1 + random.nextInt(2);
                    speedFactor = between(random, .94f, 1.10f);
                    racer = false;
                    preferredLane = random.nextInt(100) < 42 ? 1 : 0;
                    body = bodyRoll < 46 ? 0 : bodyRoll < 78 ? 1 : 2;
                } else if (archetype == ARCHETYPE_FAST) {
                    driverStyle = 3;
                    speedFactor = between(random, 1.10f, 1.34f);
                    racer = false;
                    preferredLane = random.nextInt(100) < 60 ? 1 : 0;
                    body = bodyRoll < 40 ? 0 : bodyRoll < 55 ? 1 : 2;
                } else {
                    driverStyle = 3;
                    speedFactor = between(random, 1.22f, 1.42f);
                    racer = true;
                    preferredLane = random.nextInt(100) < 62 ? 1 : 0;
                    body = bodyRoll < 72 ? 2 : bodyRoll < 94 ? 0 : 1;
                }
                int paintIndex = TrafficPlanner.paintIndexFor(body, color);

                float centerZ = playerZ - 360f + slotOrder[local] * 80f + phase;
                float yaw = directionGroup == 0 ? 0f : (float) Math.PI;
                Spawn best = null;
                float bestClearance = -1f;
                for (int attempt = 0; attempt < 96; attempt++) {
                    float z = centerZ + between(random, -31f, 31f);
                    if (Math.abs(z - playerZ) >= 415f) continue;
                    boolean wide = RoadNetwork.highwayHalfWidth(z) >= 10.7f;
                    int useOuter = wide ? (attempt < 48 ? preferredLane : 1 - preferredLane) : 0;
                    float lane = useOuter == 0
                            ? TrafficPlanner.INNER_LANE : TrafficPlanner.OUTER_LANE;
                    float x = directionGroup == 0 ? lane : -lane;
                    float playerGap = distance(x, z, playerX, playerZ);
                    float aiGap = nearestTrafficDistance(result, index, x, z);
                    float clearance = Math.min(playerGap, aiGap);
                    if (clearance > bestClearance) {
                        bestClearance = clearance;
                        best = new Spawn(x, z, yaw, 0, preferredLane, driverStyle,
                                speedFactor, racer, paintIndex,
                                initialHighwaySpeed(z, driverStyle, speedFactor));
                    }
                    if (playerGap >= 25f && aiGap >= 12f) {
                        best = new Spawn(x, z, yaw, 0, preferredLane, driverStyle,
                                speedFactor, racer, paintIndex,
                                initialHighwaySpeed(z, driverStyle, speedFactor));
                        break;
                    }
                }
                result[index] = best;
            }

            // Cap rolling start speeds against any slower vehicle or player
            // directly ahead in the same lane so randomized starts never collide.
            int base = directionGroup * 10;
            for (int pass = 0; pass < 2; pass++) {
                for (int a = 0; a < 10; a++) {
                    Spawn follower = result[base + a];
                    float capped = follower.initialSpeed;
                    float playerAlong = (playerZ - follower.z) * direction;
                    if (playerAlong > 0f && playerAlong < 75f
                            && Math.abs(playerX - follower.x) < 2.8f) {
                        capped = Math.min(capped, Math.max(0f, (playerAlong - 12f) * .35f));
                    }
                    for (int b = 0; b < 10; b++) {
                        if (a == b) continue;
                        Spawn lead = result[base + b];
                        if (Math.abs(lead.x - follower.x) > 2.7f) continue;
                        float along = (lead.z - follower.z) * direction;
                        if (along > 0f && along < 85f) {
                            float safe = lead.initialSpeed
                                    + Math.max(0f, (along - 11f) * .32f);
                            capped = Math.min(capped, safe);
                        }
                    }
                    if (capped < follower.initialSpeed) {
                        result[base + a] = new Spawn(follower.x, follower.z, follower.yaw,
                                follower.waypoint, follower.preferredLane,
                                follower.driverStyle, follower.speedFactor,
                                follower.racer, follower.paintIndex, capped);
                    }
                }
            }
        }

        result[20] = routeSpawn(random, result, 20, playerX, playerZ,
                facilityRoute, FACILITY_SEGMENTS, 23f);
        result[21] = routeSpawn(random, result, 21, playerX, playerZ,
                facilityRoute, FACILITY_SEGMENTS, 23f);
        result[22] = routeSpawn(random, result, 22, playerX, playerZ,
                serviceRoute, SERVICE_SEGMENTS, 23f);
        result[23] = routeSpawn(random, result, 23, playerX, playerZ,
                restRoute, REST_SEGMENTS, 10f);
        result[24] = routeSpawn(random, result, 24, playerX, playerZ,
                frontageRoute, FRONTAGE_SEGMENTS, 23f);
        result[25] = routeSpawn(random, result, 25, playerX, playerZ,
                frontageRoute, FRONTAGE_SEGMENTS, 23f);
        return result;
    }

    private static int[] buildHighwayArchetypes(Random random) {
        boolean twoRacers = random.nextInt(100) < 65;
        boolean threeFast = random.nextInt(100) < 50;
        int[] list = new int[10];
        int cursor = 0;
        list[cursor++] = ARCHETYPE_RACER;
        if (twoRacers) list[cursor++] = ARCHETYPE_RACER;
        list[cursor++] = ARCHETYPE_FAST;
        list[cursor++] = ARCHETYPE_FAST;
        if (threeFast) list[cursor++] = ARCHETYPE_FAST;
        list[cursor++] = ARCHETYPE_CAUTIOUS;
        list[cursor++] = ARCHETYPE_CAUTIOUS;
        while (cursor < 10) list[cursor++] = ARCHETYPE_COMMUTER;
        shuffle(random, list);
        return list;
    }

    private static float initialHighwaySpeed(float z, int driverStyle, float speedFactor) {
        float target = TrafficPlanner.cruiseSpeed(driverStyle) * speedFactor * .86f;
        float cap = Math.abs(z) < TrafficPlanner.MERGE_START + 40f ? 18f : 31f;
        return Math.max(12f, Math.min(cap, target));
    }

    private static void shuffle(Random random, int[] values) {
        for (int i = values.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = values[i];
            values[i] = values[j];
            values[j] = tmp;
        }
    }

    private static Spawn routeSpawn(Random random, Spawn[] placed, int index,
                                    float playerX, float playerZ, float[] route,
                                    int[] segments, float playerClearance) {
        Spawn best = null;
        float bestClearance = -1f;
        int points = route.length / 2;
        int paintIndex = TrafficPlanner.paintIndexFor(random.nextInt(3), random.nextInt(5));
        float speedFactor = between(random, .86f, 1.18f);
        for (int attempt = 0; attempt < 128; attempt++) {
            int segment = segments[random.nextInt(segments.length)];
            int next = (segment + 1) % points;
            float fromX = route[segment * 2], fromZ = route[segment * 2 + 1];
            float dx = route[next * 2] - fromX;
            float dz = route[next * 2 + 1] - fromZ;
            float fraction = between(random, .18f, .82f);
            float x = fromX + dx * fraction;
            float z = fromZ + dz * fraction;
            if (RoadNetwork.asphaltBlend(x, z) < .78f) continue;
            float playerGap = distance(x, z, playerX, playerZ);
            float aiGap = nearestTrafficDistance(placed, index, x, z);
            float clearance = Math.min(playerGap, aiGap);
            if (clearance > bestClearance) {
                bestClearance = clearance;
                best = new Spawn(x, z, (float) Math.atan2(dx, -dz), next,
                        0, 1, speedFactor, false, paintIndex, 0f);
            }
            if (playerGap >= playerClearance && aiGap >= 11f) {
                best = new Spawn(x, z, (float) Math.atan2(dx, -dz), next,
                        0, 1, speedFactor, false, paintIndex, 0f);
                break;
            }
        }
        if (best == null) throw new IllegalStateException("No paved traffic route segment");
        return best;
    }

    private static float nearestTrafficDistance(Spawn[] placed, int count,
                                                float x, float z) {
        float nearest = Float.POSITIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            Spawn other = placed[i];
            if (other != null) nearest = Math.min(nearest,
                    distance(x, z, other.x, other.z));
        }
        return nearest;
    }

    private static float distance(float x1, float z1, float x2, float z2) {
        return (float) Math.hypot(x1 - x2, z1 - z2);
    }

    private static float between(Random random, float low, float high) {
        return low + random.nextFloat() * (high - low);
    }
}
