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

    static final class Spawn {
        final float x, z, yaw;
        final int waypoint;

        Spawn(float x, float z, float yaw, int waypoint) {
            this.x = x;
            this.z = z;
            this.yaw = yaw;
            this.waypoint = waypoint;
        }
    }

    private TrafficSpawnPlanner() { }

    static Spawn[] plan(float playerX, float playerZ, long seed,
                        float[] facilityRoute, float[] serviceRoute,
                        float[] restRoute, float[] frontageRoute) {
        Random random = new Random(seed);
        Spawn[] result = new Spawn[26];
        // A random phase and individual offset change which traffic appears
        // ahead of the player while maintaining a useful gap in every direction.
        for (int directionGroup = 0; directionGroup < 2; directionGroup++) {
            float phase = between(random, -17f, 17f);
            for (int local = 0; local < 10; local++) {
                int index = directionGroup * 10 + local;
                float centerZ = playerZ - 360f + HIGHWAY_SLOTS[local] * 80f + phase;
                float yaw = directionGroup == 0 ? 0f : (float) Math.PI;
                Spawn best = null;
                float bestClearance = -1f;
                for (int attempt = 0; attempt < 96; attempt++) {
                    float z = centerZ + between(random, -31f, 31f);
                    if (Math.abs(z - playerZ) >= 415f) continue;
                    float lane = local < 6 || RoadNetwork.highwayHalfWidth(z) < 10.7f
                            ? TrafficPlanner.INNER_LANE : TrafficPlanner.OUTER_LANE;
                    float x = directionGroup == 0 ? lane : -lane;
                    float playerGap = distance(x, z, playerX, playerZ);
                    float aiGap = nearestTrafficDistance(result, index, x, z);
                    float clearance = Math.min(playerGap, aiGap);
                    if (clearance > bestClearance) {
                        bestClearance = clearance;
                        best = new Spawn(x, z, yaw, 0);
                    }
                    if (playerGap >= 25f && aiGap >= 12f) {
                        best = new Spawn(x, z, yaw, 0);
                        break;
                    }
                }
                result[index] = best;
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

    private static Spawn routeSpawn(Random random, Spawn[] placed, int index,
                                    float playerX, float playerZ, float[] route,
                                    int[] segments, float playerClearance) {
        Spawn best = null;
        float bestClearance = -1f;
        int points = route.length / 2;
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
                best = new Spawn(x, z, (float) Math.atan2(dx, -dz), next);
            }
            if (playerGap >= playerClearance && aiGap >= 11f) {
                best = new Spawn(x, z, (float) Math.atan2(dx, -dz), next);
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
