package com.impactvalley.mobile;

import java.util.ArrayList;

/**
 * Deterministic downtown city grid connected to the main highway.
 *
 * <p>Supplies shared street centerlines, flat urban grading, sidewalk block
 * bounds, building footprints/styles, and intersection locations for physics,
 * road queries, and batched 3D rendering with zero external asset files.</p>
 */
public final class CityDistrict {
    public static final float[] AVENUE_X = {-78f, -162f, -246f};
    public static final float[] AVENUE_HALF_WIDTH = {8.0f, 8.0f, 6.2f};
    public static final int[] AVENUE_LANES = {4, 4, 2};

    public static final float[] STREET_Z = {450f, 555f, 660f, 765f, 870f};
    public static final float[] STREET_HALF_WIDTH = {6.2f, 6.0f, 7.8f, 6.0f, 6.2f};
    public static final int[] STREET_LANES = {2, 2, 4, 2, 2};
    public static final boolean[] STREET_CONNECTS_HIGHWAY = {
            true, false, true, false, true
    };

    public static final float MIN_X = -268f;
    public static final float MAX_X = -14f;
    public static final float MIN_Z = 432f;
    public static final float MAX_Z = 888f;

    /** Downtown free-drive start on 4-lane Central Avenue facing Midtown. */
    public static final float SPAWN_X = -158.2f;
    public static final float SPAWN_Z = 502f;
    public static final float SPAWN_YAW = (float) Math.PI;

    public static final int STYLE_SKYSCRAPER = 0;
    public static final int STYLE_APARTMENT = 1;
    public static final int STYLE_RETAIL = 2;
    public static final int STYLE_PARKING_DECK = 3;
    public static final int STYLE_WAREHOUSE = 4;

    /** One raised-curb concrete block bounded by city streets or highway verge. */
    public static final class Block {
        public final float minX, maxX, minZ, maxZ;
        public final boolean plaza;
        public final boolean highwayFrontage;

        Block(float minX, float maxX, float minZ, float maxZ,
              boolean plaza, boolean highwayFrontage) {
            this.minX = minX;
            this.maxX = maxX;
            this.minZ = minZ;
            this.maxZ = maxZ;
            this.plaza = plaza;
            this.highwayFrontage = highwayFrontage;
        }
    }

    /** One physical and rendered urban building footprint. */
    public static final class Building {
        public final float x, z, width, depth, height;
        public final int style;
        public final int wallColor, accentColor, trimColor;
        public final int floors;
        public final boolean rooftopSign;
        public final int seed;

        Building(float x, float z, float width, float depth, float height,
                 int style, int wallColor, int accentColor, int trimColor,
                 int floors, boolean rooftopSign, int seed) {
            this.x = x;
            this.z = z;
            this.width = width;
            this.depth = depth;
            this.height = height;
            this.style = style;
            this.wallColor = wallColor;
            this.accentColor = accentColor;
            this.trimColor = trimColor;
            this.floors = floors;
            this.rooftopSign = rooftopSign;
            this.seed = seed;
        }
    }

    private static final int[] TOWER_WALLS = {
            0xFF8C9AA6, 0xFF7B8C99, 0xFFA2ABB2, 0xFF6B7B8A, 0xFFB4B9BC
    };
    private static final int[] APARTMENT_WALLS = {
            0xFFB8886F, 0xFFA9755E, 0xFFC5B49A, 0xFFAD9D88, 0xFF9C8474, 0xFFB8B0A4
    };
    private static final int[] RETAIL_WALLS = {
            0xFFC8C2B4, 0xFFB9A894, 0xFFD2C8B6, 0xFFA9B2B4, 0xFFC4A289
    };
    private static final int[] ACCENTS = {
            0xFF2B6F7B, 0xFFB2433E, 0xFFD0943C, 0xFF395878, 0xFF3F7658, 0xFF6B4C74
    };

    public static final Block[] BLOCKS = buildBlocks();
    public static final Building[] BUILDINGS = buildBuildings();

    private CityDistrict() { }

    /**
     * Returns 1 inside the downtown plateau and fades smoothly to 0 outside so
     * streets, sidewalks, intersections, and building bases sit cleanly level.
     */
    public static float plateauFactor(float x, float z) {
        float dx = Math.max(0f, Math.max(MIN_X - x, x - MAX_X));
        float dz = Math.max(0f, Math.max(MIN_Z - z, z - MAX_Z));
        if (dx == 0f && dz == 0f) return 1f;
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        if (dist >= 24f) return 0f;
        float t = dist / 24f;
        return 1f - t * t * (3f - 2f * t);
    }

    /** True when the world coordinate lies inside the downtown urban footprint. */
    public static boolean insideDistrict(float x, float z) {
        return x >= MIN_X && x <= MAX_X && z >= MIN_Z && z <= MAX_Z;
    }

    private static Block[] buildBlocks() {
        ArrayList<Block> list = new ArrayList<>();
        // 8 core downtown blocks between the 3 north-south avenues and 5 cross-streets.
        for (int row = 0; row < STREET_Z.length - 1; row++) {
            float minZ = STREET_Z[row] + STREET_HALF_WIDTH[row] + .2f;
            float maxZ = STREET_Z[row + 1] - STREET_HALF_WIDTH[row + 1] - .2f;
            for (int col = 0; col < AVENUE_X.length - 1; col++) {
                // AVENUE_X is ordered east-to-west (-78, -162, -246).
                float minX = AVENUE_X[col + 1] + AVENUE_HALF_WIDTH[col + 1] + .2f;
                float maxX = AVENUE_X[col] - AVENUE_HALF_WIDTH[col] - .2f;
                boolean isPlaza = (col == 0 && row == 1);
                list.add(new Block(minX, maxX, minZ, maxZ, isPlaza, false));
            }
            // 4 highway-frontage blocks facing Grand Boulevard (-78) and the 4-lane highway (0).
            // Eastern edge stays at -29 m so all existing highway roadside fixtures stay clear.
            float frontMinX = AVENUE_X[0] + AVENUE_HALF_WIDTH[0] + .2f;
            float frontMaxX = -29.0f;
            list.add(new Block(frontMinX, frontMaxX, minZ, maxZ, false, true));
        }
        return list.toArray(new Block[0]);
    }

    private static Building[] buildBuildings() {
        ArrayList<Building> list = new ArrayList<>();
        int id = 1;
        for (int bIdx = 0; bIdx < BLOCKS.length; bIdx++) {
            Block block = BLOCKS[bIdx];
            float pad = 4.6f; // Wide concrete sidewalk around every block perimeter.
            float x0 = block.minX + pad;
            float x1 = block.maxX - pad;
            float z0 = block.minZ + pad;
            float z1 = block.maxZ - pad;
            float spanX = x1 - x0;
            float spanZ = z1 - z0;

            if (block.plaza) {
                // Civic Park Plaza: two compact corner cafes framing an open park square.
                addBuilding(list, x0 + 9f, z0 + 9f, 16f, 15f, 9.5f,
                        STYLE_RETAIL, id++);
                addBuilding(list, x1 - 9f, z1 - 9f, 16f, 15f, 10.5f,
                        STYLE_RETAIL, id++);
                continue;
            }

            if (block.highwayFrontage) {
                // Highway-frontage commercial & tall downtown skyline strip.
                int countZ = 3;
                float alley = 5.2f;
                float cellZ = (spanZ - alley * (countZ - 1)) / countZ;
                for (int r = 0; r < countZ; r++) {
                    int h = hash(bIdx, r, 11);
                    float bz = z0 + cellZ * .5f + r * (cellZ + alley);
                    float w = spanX * (.78f + unit(hash(bIdx, r, 13)) * .18f);
                    float d = cellZ * (.86f + unit(hash(bIdx, r, 17)) * .10f);
                    float bx = (x0 + x1) * .5f
                            + (unit(hash(bIdx, r, 19)) - .5f) * (spanX - w) * .6f;
                    int style = (r == 1 || (h & 3) == 0) ? STYLE_SKYSCRAPER
                            : (h & 1) == 0 ? STYLE_APARTMENT : STYLE_RETAIL;
                    float height = heightForStyle(style, h, true);
                    addBuilding(list, bx, bz, w, d, height, style, id++);
                }
                continue;
            }

            // Full core downtown block: 2x3 parcel grid with pedestrian alleys.
            int cols = 2;
            int rows = 3;
            float alleyX = 5.4f;
            float alleyZ = 5.0f;
            float cellX = (spanX - alleyX * (cols - 1)) / cols;
            float cellZ = (spanZ - alleyZ * (rows - 1)) / rows;
            boolean isCoreTowerBlock = block.maxX > -170f && block.minZ >= 550f && block.maxZ <= 780f;

            // Dedicated multi-level parking garage on one outer-midtown block.
            boolean parkingBlock = (bIdx == 7);
            if (parkingBlock) {
                addBuilding(list, (x0 + x1) * .5f, (z0 + z1) * .5f - 18f,
                        spanX * .90f, spanZ * .46f, 14.5f, STYLE_PARKING_DECK, id++);
                addBuilding(list, x0 + cellX * .5f, z1 - cellZ * .55f,
                        cellX * .92f, cellZ * .95f, 22f, STYLE_APARTMENT, id++);
                addBuilding(list, x1 - cellX * .5f, z1 - cellZ * .55f,
                        cellX * .92f, cellZ * .95f, 11f, STYLE_RETAIL, id++);
                continue;
            }

            for (int c = 0; c < cols; c++) {
                for (int r = 0; r < rows; r++) {
                    int h = hash(bIdx * 7 + c, r, 29);
                    float cx = x0 + cellX * .5f + c * (cellX + alleyX);
                    float cz = z0 + cellZ * .5f + r * (cellZ + alleyZ);
                    float w = cellX * (.84f + unit(hash(bIdx, c * 11 + r, 31)) * .14f);
                    float d = cellZ * (.84f + unit(hash(bIdx, c * 11 + r, 37)) * .14f);
                    int style;
                    int roll = Math.floorMod(h, 10);
                    if (isCoreTowerBlock && roll < 6) style = STYLE_SKYSCRAPER;
                    else if (roll < 3) style = STYLE_SKYSCRAPER;
                    else if (roll < 7) style = STYLE_APARTMENT;
                    else style = STYLE_RETAIL;
                    float height = heightForStyle(style, h, isCoreTowerBlock);
                    addBuilding(list, cx, cz, w, d, height, style, id++);
                }
            }
        }

        // Additional commercial & industrial buildings framing the highway and
        // crash-facility corridor (verified clear of all roads, trails, and fixtures).
        addBuilding(list, 68f, -150f, 26f, 18f, 11.5f, STYLE_WAREHOUSE, id++);
        addBuilding(list, 72f, -205f, 22f, 24f, 13.5f, STYLE_WAREHOUSE, id++);
        addBuilding(list, 92f, -105f, 22f, 18f, 10.5f, STYLE_RETAIL, id++);
        addBuilding(list, 64f, 145f, 24f, 18f, 11.0f, STYLE_WAREHOUSE, id++);
        addBuilding(list, 68f, 202f, 22f, 16f, 10.0f, STYLE_RETAIL, id++);
        addBuilding(list, -112f, 145f, 20f, 22f, 15.5f, STYLE_APARTMENT, id++);
        addBuilding(list, 196f, -215f, 24f, 20f, 12.5f, STYLE_WAREHOUSE, id++);

        return list.toArray(new Building[0]);
    }

    private static float heightForStyle(int style, int h, boolean tallCore) {
        float u = unit(hash(h, style, 43));
        if (style == STYLE_SKYSCRAPER) {
            return tallCore ? 34f + u * 28f : 26f + u * 22f;
        }
        if (style == STYLE_APARTMENT) return 14f + u * 13f;
        if (style == STYLE_PARKING_DECK) return 13.5f + u * 3f;
        if (style == STYLE_WAREHOUSE) return 9.5f + u * 4f;
        return 8.5f + u * 4.5f;
    }

    private static void addBuilding(ArrayList<Building> list, float x, float z,
                                    float width, float depth, float height,
                                    int style, int seed) {
        int h1 = hash(seed, style, 53);
        int h2 = hash(seed, style, 59);
        int wall;
        if (style == STYLE_SKYSCRAPER) {
            wall = TOWER_WALLS[Math.floorMod(h1, TOWER_WALLS.length)];
        } else if (style == STYLE_APARTMENT) {
            wall = APARTMENT_WALLS[Math.floorMod(h1, APARTMENT_WALLS.length)];
        } else if (style == STYLE_PARKING_DECK) {
            wall = 0xFFB0B6B8;
        } else if (style == STYLE_WAREHOUSE) {
            wall = (h1 & 1) == 0 ? 0xFFA4ACB0 : 0xFFB2AEA4;
        } else {
            wall = RETAIL_WALLS[Math.floorMod(h1, RETAIL_WALLS.length)];
        }
        int accent = ACCENTS[Math.floorMod(h2, ACCENTS.length)];
        int trim = style == STYLE_SKYSCRAPER ? 0xFF3E4E5A : 0xFF565E64;
        int floors = Math.max(2, Math.round(height / 3.4f));
        boolean rooftopSign = style == STYLE_RETAIL
                || (style == STYLE_APARTMENT && Math.floorMod(h2, 3) == 0);
        list.add(new Building(x, z, width, depth, height, style,
                wall, accent, trim, floors, rooftopSign, seed));
    }

    static int hash(int a, int b, int salt) {
        return RoadsideLayout.hash(a, b, salt);
    }

    static float unit(int hash) {
        return RoadsideLayout.unit(hash);
    }
}
