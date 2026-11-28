package com.impactvalley.mobile;

/**
 * Stateless world-coordinate layout for streamed roadside scenery. Adjacent
 * terrain windows produce the same positions without storing an endless map.
 */
final class RoadsideLayout {
    static final int TREE_SPACING = 42;
    static final int LANDMARK_SPACING = 230;
    static final int SCENERY_SPACING = 68;

    private RoadsideLayout() {}

    static int hash(int a, int b, int salt) {
        int value = a * 0x1F123BB5 ^ b * 0x5F356495 ^ salt * 0x6C8E9CF5;
        value ^= value >>> 16;
        value *= 0x7FEB352D;
        value ^= value >>> 15;
        value *= 0x846CA68B;
        return value ^ value >>> 16;
    }

    static float unit(int hash) {
        return (hash >>> 8) * (1f / 16_777_216f);
    }

    /** Smooth, nonperiodic low-frequency colour noise in world coordinates. */
    static float patchNoise(float x, float z) {
        return patchNoise(x, z, 61);
    }

    static float patchNoise(float x, float z, int salt) {
        float gx = x / 23f, gz = z / 31f;
        int ix = (int) Math.floor(gx), iz = (int) Math.floor(gz);
        float tx = gx - ix, tz = gz - iz;
        tx = tx * tx * (3f - 2f * tx);
        tz = tz * tz * (3f - 2f * tz);
        float row0 = lerp(unit(hash(ix, iz, salt)),
                unit(hash(ix + 1, iz, salt)), tx);
        float row1 = lerp(unit(hash(ix, iz + 1, salt)),
                unit(hash(ix + 1, iz + 1, salt)), tx);
        return lerp(row0, row1, tz);
    }

    static int biome(int treeCell, int side) {
        return Math.floorMod(hash(Math.floorDiv(treeCell, 5), side, 71), 4);
    }

    static boolean treeVisible(int treeCell, int side, int quality) {
        float chance = unit(hash(treeCell, side, 17));
        float highDensity = biome(treeCell, side) == 2 ? .54f : .92f;
        float scale = quality <= 0 ? .36f : quality == 1 ? .70f : 1f;
        return chance < highDensity * scale;
    }

    static float treeZ(int treeCell, int side) {
        return treeCell * TREE_SPACING
                + (unit(hash(treeCell, side, 23)) - .5f) * 24f;
    }

    static float treeDistance(int treeCell, int side) {
        return 24f + unit(hash(treeCell, side, 29)) * 44f;
    }

    static float treeHeight(int treeCell, int side) {
        return 3.1f + unit(hash(treeCell, side, 31)) * 3.8f;
    }

    static int treeKind(int treeCell, int side) {
        int biome = biome(treeCell, side);
        int variant = Math.floorMod(hash(treeCell, side, 37), 4);
        if (biome == 0) return variant == 0 ? 1 : 0; // pine stands
        if (biome == 1) return variant == 0 ? 0 : 1; // broadleaf woods
        if (biome == 2) return variant == 0 ? 1 : 2; // open scrub
        return variant < 2 ? 0 : 1;                 // mixed roadside
    }

    static float landmarkZ(int landmarkCell) {
        return landmarkCell * LANDMARK_SPACING
                + (unit(hash(landmarkCell, 0, 41)) - .5f) * 94f;
    }

    static int landmarkSide(int landmarkCell) {
        return (hash(landmarkCell, 0, 43) & 1) == 0 ? -1 : 1;
    }

    static int landmarkKind(int landmarkCell) {
        return Math.floorMod(hash(landmarkCell, 0, 47), 4);
    }

    static float landmarkDistance(int landmarkCell) {
        return 58f + unit(hash(landmarkCell, 0, 53)) * 36f;
    }

    /** Mid-distance human-made details have independent, non-tiled positions. */
    static boolean sceneryVisible(int cell, int quality) {
        float chance = unit(hash(cell, 0, 127));
        return chance < (quality <= 0 ? .22f : quality == 1 ? .59f : .94f);
    }

    static float sceneryZ(int cell) {
        return cell * SCENERY_SPACING
                + (unit(hash(cell, 0, 131)) - .5f) * 40f;
    }

    static int scenerySide(int cell) {
        return (hash(cell, 0, 133) & 1) == 0 ? -1 : 1;
    }

    static int sceneryKind(int cell) {
        return Math.floorMod(hash(cell, 0, 137), 6);
    }

    static float sceneryDistance(int cell) {
        return 14f + unit(hash(cell, 0, 139)) * 22f;
    }

    private static float lerp(float a, float b, float fraction) {
        return a + (b - a) * fraction;
    }
}
