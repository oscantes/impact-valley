package com.impactvalley.mobile;

/**
 * Independent graphics quality settings with LOW / MEDIUM / HIGH presets
 * and an ULTRA tier for View Distance.
 */
public final class GraphicsSettings {
    public static final int LOW = 0;
    public static final int MEDIUM = 1;
    public static final int HIGH = 2;
    public static final int ULTRA = 3;
    public static final int CUSTOM = -1;

    public static final String[] THREE_LEVEL_LABELS = { "LOW", "MEDIUM", "HIGH" };
    public static final String[] VIEW_DISTANCE_LABELS = { "LOW", "MEDIUM", "HIGH", "ULTRA" };

    /** 0 = LOW, 1 = MEDIUM, 2 = HIGH, 3 = ULTRA. */
    public int viewDistance = HIGH;
    /** 0 = LOW, 1 = MEDIUM, 2 = HIGH (terrain mesh tessellation & surface wear). */
    public int terrainDetail = HIGH;
    /** 0 = LOW, 1 = MEDIUM, 2 = HIGH (trees, lamps, gantries, roadside props). */
    public int worldScenery = HIGH;
    /** 0 = LOW, 1 = MEDIUM, 2 = HIGH (sky dome/clouds, rain streaks, spray, windshield drops). */
    public int skyAndWeather = HIGH;

    public GraphicsSettings() {
        applyPreset(HIGH);
    }

    public GraphicsSettings(int preset) {
        applyPreset(preset);
    }

    public GraphicsSettings(GraphicsSettings other) {
        copyFrom(other);
    }

    public void copyFrom(GraphicsSettings other) {
        if (other == null) return;
        this.viewDistance = clamp(other.viewDistance, LOW, ULTRA);
        this.terrainDetail = clamp(other.terrainDetail, LOW, HIGH);
        this.worldScenery = clamp(other.worldScenery, LOW, HIGH);
        this.skyAndWeather = clamp(other.skyAndWeather, LOW, HIGH);
    }

    public void applyPreset(int preset) {
        int clamped = clamp(preset, LOW, HIGH);
        this.viewDistance = clamped;
        this.terrainDetail = clamped;
        this.worldScenery = clamped;
        this.skyAndWeather = clamped;
    }

    public void setViewDistance(int level) {
        this.viewDistance = clamp(level, LOW, ULTRA);
    }

    public void setTerrainDetail(int level) {
        this.terrainDetail = clamp(level, LOW, HIGH);
    }

    public void setWorldScenery(int level) {
        this.worldScenery = clamp(level, LOW, HIGH);
    }

    public void setSkyAndWeather(int level) {
        this.skyAndWeather = clamp(level, LOW, HIGH);
    }

    /**
     * Returns LOW, MEDIUM, or HIGH if all independent settings match that preset,
     * or CUSTOM (-1) when any setting has been customized independently.
     */
    public int matchingPreset() {
        if (viewDistance <= HIGH
                && viewDistance == terrainDetail
                && viewDistance == worldScenery
                && viewDistance == skyAndWeather) {
            return viewDistance;
        }
        return CUSTOM;
    }

    public boolean isCustom() {
        return matchingPreset() == CUSTOM;
    }

    // --- View Distance derived render parameters ---

    /** Camera projection far clip plane in meters. */
    public float farClipDistance() {
        switch (viewDistance) {
            case LOW: return 270f;
            case MEDIUM: return 380f;
            case ULTRA: return 740f;
            case HIGH:
            default: return 510f;
        }
    }

    /** Base atmospheric fog end distance in meters (clear weather, open map). */
    public float baseFogDistance() {
        switch (viewDistance) {
            case LOW: return 175f;
            case MEDIUM: return 265f;
            case ULTRA: return 560f;
            case HIGH:
            default: return 375f;
        }
    }

    /** Terrain tile streaming half-extent in tiles (grid is (2*r+1) x (2*r+1)). */
    public int terrainTileRadius() {
        switch (viewDistance) {
            case LOW: return 2;     // 5x5 = 240m radius
            case MEDIUM: return 3;  // 7x7 = 336m radius
            case ULTRA: return 6;   // 13x13 = 624m radius
            case HIGH:
            default: return 4;      // 9x9 = 432m radius
        }
    }

    /** Highway detail tile streaming half-extent along Z. */
    public int highwayDetailRadius() {
        switch (viewDistance) {
            case LOW: return 2;
            case MEDIUM: return 3;
            case ULTRA: return 6;
            case HIGH:
            default: return 4;
        }
    }

    /** City chunk draw distance in meters. */
    public float cityChunkDistance() {
        switch (viewDistance) {
            case LOW: return 520f;
            case MEDIUM: return 760f;
            case ULTRA: return 1400f;
            case HIGH:
            default: return 1020f;
        }
    }

    /** Traffic vehicle draw radius in meters. */
    public float trafficVisibleRadius() {
        switch (viewDistance) {
            case LOW: return 175f;
            case MEDIUM: return 260f;
            case ULTRA: return 560f;
            case HIGH:
            default: return 370f;
        }
    }

    /** Multiplayer remote player draw radius in meters. */
    public float remotePlayerVisibleRadius() {
        switch (viewDistance) {
            case LOW: return 340f;
            case MEDIUM: return 500f;
            case ULTRA: return 950f;
            case HIGH:
            default: return 680f;
        }
    }

    /** Roadside breakable fixture draw range in meters. */
    public float fixtureVisibleRange() {
        switch (viewDistance) {
            case LOW: return 185f;
            case MEDIUM: return 280f;
            case ULTRA: return 580f;
            case HIGH:
            default: return 395f;
        }
    }

    /** Skidmark and particle draw radius in meters. */
    public float effectVisibleDistance() {
        switch (viewDistance) {
            case LOW: return 135f;
            case MEDIUM: return 190f;
            case ULTRA: return 340f;
            case HIGH:
            default: return 255f;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
