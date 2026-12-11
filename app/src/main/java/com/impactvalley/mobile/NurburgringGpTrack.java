package com.impactvalley.mobile;

/**
 * Procedural 3D model of the Nürburgring GP-Strecke (~5.15 km, 15 turns, clockwise).
 *
 * <p>Provides a single deterministic source of truth for track geometry, authored elevation
 * (~55 m vertical range from the Start/Finish plateau down to Dunlop-Kehre and back up
 * through the Michael-Schumacher-S), corner banking/camber, 3D rumble kerbs, gravel traps,
 * Armco/tire barriers, pit lane, racing line, and AI corner speed targets. A 32 m spatial
 * grid keeps 120 Hz wheel, terrain, and collision queries O(1) with zero heap allocations
 * during driving.</p>
 */
public final class NurburgringGpTrack {
    public static final int SPAWN_COUNT = 6;
    public static final int SECTOR_COUNT = 3;

    /** Surface classification returned by {@link Query}. */
    public static final int ZONE_TRACK = 0;
    public static final int ZONE_KERB = 1;
    public static final int ZONE_RUNOFF_ASPHALT = 2;
    public static final int ZONE_GRAVEL = 3;
    public static final int ZONE_GRASS = 4;
    public static final int ZONE_PIT_LANE = 5;

    public static final float RACING_ASPHALT_GRIP = 1.12f;
    public static final float KERB_GRIP = 0.96f;
    public static final float RUNOFF_GRIP = 1.04f;
    public static final float GRAVEL_TRAP_GRIP = 0.72f;
    public static final float GRASS_GRIP = 0.70f;

    public static final float KERB_WIDTH = 1.35f;
    private static final float KERB_RIPPLE_PERIOD = 1.55f;
    private static final float CELL_SIZE = 32f;
    private static final float MAX_QUERY_MARGIN = 62f;

    /** Reusable allocation-free query result for physics, audio, and rendering. */
    public static final class Query {
        public boolean nearTrack;
        public boolean onPitLane;
        public int segmentIndex;
        public int zone;
        public int sector;
        public float s;
        public float signedOffset;
        public float absOffset;
        public float halfWidth;
        public float surfaceY;
        public float baseTrackY;
        public float banking;
        public float kerbFactor;
        public float kerbRipple;
        public float centerX, centerZ;
        public float tangentX, tangentZ;
        public float normalX, normalZ;
        public float barrierLeft;
        public float barrierRight;
        public float leftRunoff;
        public float rightRunoff;
        public boolean leftGravel;
        public boolean rightGravel;
        public float leftKerb;
        public float rightKerb;
        public float racingOffset;
        public float targetSpeed;
    }

    /** Named spawn presets for the Map menu and controller. */
    public static final class SpawnPoint {
        public final String name;
        public final String description;
        public final float x, z, yaw;
        public final float distanceAlong;

        SpawnPoint(String name, String description, float x, float z, float yaw, float distanceAlong) {
            this.name = name;
            this.description = description;
            this.x = x;
            this.z = z;
            this.yaw = yaw;
            this.distanceAlong = distanceAlong;
        }
    }

    /** Braking distance board placement along the circuit. */
    public static final class BrakeBoard {
        public final float x, y, z, yaw;
        public final int meters; // 150, 100, or 50

        BrakeBoard(float x, float y, float z, float yaw, int meters) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.meters = meters;
        }
    }

    /** Grandstand / landmark building placement around the GP circuit. */
    public static final class Landmark {
        public static final int GRANDSTAND = 0;
        public static final int PIT_BUILDING = 1;
        public static final int RACE_CONTROL = 2;
        public static final int GANTRY = 3;
        public static final int DUNLOP_ARCH = 4;
        public static final int BILSTEIN_BRIDGE = 5;
        public static final int MARSHAL_POST = 6;

        public final int kind;
        public final float x, y, z, yaw, length, width, height;

        Landmark(int kind, float x, float y, float z, float yaw,
                 float length, float width, float height) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.length = length;
            this.width = width;
            this.height = height;
        }
    }

    // Control points: {x, z, y, halfWidth, bankingDeg, leftKerb, rightKerb, leftRunoff, rightRunoff, flags}
    // flags: bit 0 = left gravel trap, bit 1 = right gravel trap,
    //        bit 2 = left yellow/black sausage kerb, bit 3 = right yellow/black sausage kerb
    // Coordinates are scaled uniformly so the closed loop measures ~5,148 m (real FIA Full GP length).
    public static final float SCALE_XZ = 1.357f;
    public static final float PIT_HALF_WIDTH = 4.6f;
    public static final float PIT_WALL_X = 12.6f * SCALE_XZ;
    public static final float OUTER_PIT_WALL_X = 21f * SCALE_XZ + PIT_HALF_WIDTH + 0.6f;

    /** Shared pit-lane opening bounds used identically by barrier rendering and physics. */
    public static boolean isPitOpenZone(float x, float z) {
        return x > -15f && x < 44f && z > -295f * SCALE_XZ && z < 285f * SCALE_XZ;
    }

    // Authentic Full FIA Nürburgring GP-Strecke (5.148 km, 15 turns, clockwise):
    // S/F -> T1 Yokohama-S (R) -> T2-T4 Mercedes-Arena (L-L-R) -> T5 Valvoline (L) -> T6 Ford-Kurve (R)
    // -> Downhill Dunlop Arch -> T7 Dunlop-Kehre (180° banked R) -> T8-T9 Schumacher-S (uphill L-R)
    // -> T10 Kumho (R) -> T11 Bit-Kurve (R) -> Back Straight / T12 Advan-Bogen -> T13-T14 NGK Chicane (L-R)
    // -> T15 Coca-Cola-Kurve (R) -> S/F Straight.
    private static final float[][] CONTROLS = {
            // Start/Finish straight heading North (-Z) along X = 0
            {   0f,  295f,  33.0f, 7.3f,  0.0f, 0f, 0f, 10f,  8f, 0 }, // 0: Straight entry after Coca-Cola
            {   0f,  135f,  33.4f, 7.5f,  0.0f, 0f, 0f, 10f,  8f, 0 }, // 1: Main straight south
            {   0f,    0f,  33.8f, 7.5f,  0.0f, 0f, 0f, 10f,  8f, 0 }, // 2: START / FINISH LINE
            {   0f, -155f,  34.6f, 7.5f,  0.0f, 0f, 0f, 10f,  8f, 0 }, // 3: Grid / mid straight
            {   0f, -315f,  35.6f, 7.9f,  0.0f, 0f, 0f, 14f, 10f, 0 }, // 4: Heavy braking zone T1

            // T1 Yokohama-S / Castrol-S (sharp ~115° Right hairpin)
            {  12f, -395f,  35.0f, 8.8f,  1.6f, 1f, 1f, 26f, 12f, 1 | 8 }, // 5: T1 entry (left gravel, right sausage)
            {  60f, -412f,  33.2f, 8.8f,  2.4f, 1f, 1f, 26f, 12f, 1 | 8 }, // 6: T1 apex
            { 108f, -380f,  30.6f, 7.8f,  0.8f, 1f, 0f, 16f, 12f, 0 },     // 7: T1 exit heading SE

            // T2 - T3 - T4 Mercedes-Arena (tight stadium Left-Left-Right complex)
            { 156f, -372f,  27.8f, 7.6f, -1.6f, 1f, 1f, 12f, 18f, 2 },     // 8: T2 sweeping LEFT
            { 194f, -422f,  25.2f, 7.8f, -2.2f, 1f, 1f, 10f, 18f, 2 | 4 }, // 9: T3 Arena LEFT hairpin entry
            { 158f, -482f,  23.4f, 8.0f, -2.0f, 1f, 1f, 10f, 12f, 4 },     // 10: T3 Arena LEFT apex
            { 106f, -520f,  22.2f, 7.8f,  0.8f, 1f, 1f, 16f,  8f, 0 },     // 11: Transition to T4
            { 138f, -586f,  20.8f, 7.8f,  2.2f, 1f, 1f, 20f,  9f, 1 },     // 12: T4 Arena exit RIGHT
            { 242f, -568f,  18.8f, 7.4f,  0.5f, 1f, 0f, 14f, 12f, 0 },     // 13: Launch East out of Arena

            // T5 Valvoline-Kurve (sweeping downhill LEFT) & T6 Ford-Kurve (tighter downhill RIGHT)
            { 345f, -536f,  14.5f, 7.4f, -2.2f, 1f, 1f, 14f, 18f, 0 },     // 14: T5 Valvoline-Kurve LEFT
            { 442f, -560f,   8.0f, 7.4f, -1.8f, 1f, 1f, 14f, 18f, 0 },     // 15: T5 exit downhill
            { 538f, -545f,   0.5f, 7.8f,  2.6f, 1f, 1f, 24f, 14f, 1 },     // 16: T6 Ford-Kurve RIGHT apex
            { 604f, -478f,  -6.5f, 7.5f,  1.4f, 1f, 0f, 18f, 14f, 0 },     // 17: T6 exit plunging SE
            { 668f, -365f, -12.8f, 7.3f,  0.2f, 0f, 1f, 14f, 16f, 0 },     // 18: Steep downhill chute (Dunlop Arch)
            { 734f, -238f, -17.8f, 7.8f,  0.6f, 1f, 0f, 22f, 14f, 1 },     // 19: Heavy downhill braking Dunlop

            // T7 Dunlop-Kehre (wide, long ~190 m banked 180° RIGHT hairpin at valley floor)
            { 798f, -122f, -20.5f, 8.8f,  4.5f, 1f, 1f, 28f, 14f, 1 },     // 20: Dunlop entry (deep gravel trap)
            { 816f,  -20f, -21.2f, 9.2f,  5.8f, 1f, 1f, 28f, 14f, 1 },     // 21: Dunlop mid apex (5.8° banking!)
            { 746f,   62f, -20.2f, 8.6f,  4.4f, 1f, 1f, 24f, 14f, 1 },     // 22: Dunlop exit climbing SW
            { 645f,   54f, -16.8f, 7.6f,  1.2f, 1f, 0f, 16f, 14f, 0 },     // 23: Acceleration climb out of valley

            // T8 - T9 Michael-Schumacher-S (iconic high-speed uphill Left-Right flick!)
            { 564f,  104f, -10.5f, 7.5f, -3.4f, 1f, 1f, 14f, 22f, 2 },     // 24: T8 Schumacher-S fast LEFT
            { 568f,  204f,  -1.5f, 7.5f, -1.8f, 1f, 1f, 14f, 18f, 0 },     // 25: Uphill transition T8 -> T9
            { 636f,  298f,   8.0f, 7.6f,  3.0f, 1f, 1f, 22f, 14f, 1 },     // 26: T9 Schumacher-S fast RIGHT
            { 676f,  396f,  16.5f, 7.5f,  1.4f, 1f, 0f, 16f, 14f, 0 },     // 27: Climb toward Kumho-Kurve

            // T10 Kumho / RTL-Kurve & T11 Bit-Kurve / Warsteiner-Kurve
            { 680f,  492f,  23.5f, 7.8f,  2.6f, 1f, 1f, 24f, 14f, 1 },     // 28: T10 Kumho-Kurve RIGHT
            { 628f,  566f,  27.8f, 7.6f,  2.0f, 1f, 1f, 22f, 14f, 1 },     // 29: Exit Kumho to Bit-Kurve
            { 542f,  604f,  30.5f, 7.8f,  2.8f, 1f, 1f, 24f, 14f, 1 },     // 30: T11 Bit-Kurve RIGHT onto Back Straight

            // Long Back Straight + T12 Advan-Bogen (flat-out slight left kink under Bilstein Bridge)
            { 430f,  596f,  32.4f, 7.4f,  0.3f, 1f, 0f, 14f, 12f, 0 },     // 31: Back straight launch
            { 305f,  568f,  34.2f, 7.3f, -0.4f, 0f, 0f, 12f, 12f, 0 },     // 32: T12 Advan-Bogen crest (Bilstein Bridge)
            { 195f,  532f,  34.8f, 7.8f,  0.0f, 0f, 1f, 14f, 16f, 0 },     // 33: Heavy braking zone NGK-Schikane

            // T13 - T14 NGK-Schikane / Veedol Chicane (tight Left-Right with high yellow/black sausage kerbs)
            { 138f,  544f,  34.4f, 8.0f, -1.2f, 1f, 1f, 20f, 24f, 2 | 4 }, // 34: T13 NGK LEFT apex (sausage kerb)
            { 102f,  502f,  33.8f, 8.0f,  1.6f, 1f, 1f, 24f, 18f, 1 | 8 }, // 35: T14 NGK RIGHT apex (sausage kerb)
            {  76f,  456f,  33.4f, 7.6f,  0.6f, 1f, 1f, 16f, 14f, 0 },     // 36: Short chute to Coca-Cola

            // T15 Coca-Cola-Kurve (final sweeping RIGHT onto Start/Finish straight)
            {  28f,  428f,  33.0f, 8.2f,  2.8f, 1f, 1f, 24f, 12f, 1 },     // 37: Coca-Cola apex
            {   3f,  368f,  33.0f, 7.6f,  1.4f, 1f, 0f, 16f, 10f, 0 },     // 38: Exit onto Start/Finish straight
    };

    private static final int SUBDIVISIONS = 28;

    // Dense sampled track ring
    private static final int SEG_COUNT;
    private static final float[] PX, PY, PZ;
    private static final float[] TX, TZ, NX, NZ; // unit tangent & right-hand normal (outward to +right)
    private static final float[] SEG_LEN;
    private static final float[] CUM_S;
    private static final float[] HALF_W;
    private static final float[] BANKING;        // radians (positive = right/inside lower, left/outside higher)
    private static final float[] LEFT_KERB;
    private static final float[] RIGHT_KERB;
    private static final float[] LEFT_RUNOFF;
    private static final float[] RIGHT_RUNOFF;
    private static final boolean[] LEFT_GRAVEL;
    private static final boolean[] RIGHT_GRAVEL;
    private static final boolean[] LEFT_SAUSAGE;
    private static final boolean[] RIGHT_SAUSAGE;
    private static final float[] BRAKING_RUBBER; // 0..1 heavy-braking rubber darkening on asphalt
    private static final float[] CURVATURE;      // signed 1/R (positive = right turn)
    private static final float[] RACING_OFFSET;  // ideal lateral offset from centerline
    private static final float[] TARGET_SPEED;   // AI cornering target speed (m/s)
    private static final int[] SECTOR_OF;

    public static final float LAP_LENGTH;
    public static final float SECTOR_1_END;
    public static final float SECTOR_2_END;
    public static final int START_FINISH_SEG;

    // World bounds of the circuit (for minimap & spatial grid)
    public static final float MIN_X, MAX_X, MIN_Z, MAX_Z;
    private static final int GRID_W, GRID_H;
    private static final float GRID_ORIGIN_X, GRID_ORIGIN_Z;
    private static final int[][] GRID_CELLS;

    // Pit lane centerline (open spline along inside of Start/Finish straight)
    private static final float[] PIT_X, PIT_Y, PIT_Z;
    private static final float[] PIT_TX, PIT_TZ;

    // Spawns, brake boards, landmarks
    private static final SpawnPoint[] SPAWNS;
    public static final BrakeBoard[] BRAKE_BOARDS;
    public static final Landmark[] LANDMARKS;

    // Deterministic Eifel forest trees around the track
    public static final float[] TREE_X, TREE_Y, TREE_Z, TREE_H;

    static {
        int ctrlCount = CONTROLS.length;
        SEG_COUNT = ctrlCount * SUBDIVISIONS;
        PX = new float[SEG_COUNT];
        PY = new float[SEG_COUNT];
        PZ = new float[SEG_COUNT];
        TX = new float[SEG_COUNT];
        TZ = new float[SEG_COUNT];
        NX = new float[SEG_COUNT];
        NZ = new float[SEG_COUNT];
        SEG_LEN = new float[SEG_COUNT];
        CUM_S = new float[SEG_COUNT];
        HALF_W = new float[SEG_COUNT];
        BANKING = new float[SEG_COUNT];
        LEFT_KERB = new float[SEG_COUNT];
        RIGHT_KERB = new float[SEG_COUNT];
        LEFT_RUNOFF = new float[SEG_COUNT];
        RIGHT_RUNOFF = new float[SEG_COUNT];
        LEFT_GRAVEL = new boolean[SEG_COUNT];
        RIGHT_GRAVEL = new boolean[SEG_COUNT];
        LEFT_SAUSAGE = new boolean[SEG_COUNT];
        RIGHT_SAUSAGE = new boolean[SEG_COUNT];
        BRAKING_RUBBER = new float[SEG_COUNT];
        CURVATURE = new float[SEG_COUNT];
        RACING_OFFSET = new float[SEG_COUNT];
        TARGET_SPEED = new float[SEG_COUNT];
        SECTOR_OF = new int[SEG_COUNT];

        float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;

        for (int c = 0; c < ctrlCount; c++) {
            float[] p0 = CONTROLS[(c - 1 + ctrlCount) % ctrlCount];
            float[] p1 = CONTROLS[c];
            float[] p2 = CONTROLS[(c + 1) % ctrlCount];
            float[] p3 = CONTROLS[(c + 2) % ctrlCount];
            for (int sub = 0; sub < SUBDIVISIONS; sub++) {
                int idx = c * SUBDIVISIONS + sub;
                float t = sub / (float) SUBDIVISIONS;
                float x = catmull(p0[0], p1[0], p2[0], p3[0], t) * SCALE_XZ;
                float z = catmull(p0[1], p1[1], p2[1], p3[1], t) * SCALE_XZ;
                float y = catmull(p0[2], p1[2], p2[2], p3[2], t);
                PX[idx] = x;
                PY[idx] = y;
                PZ[idx] = z;
                HALF_W[idx] = lerp(p1[3], p2[3], t);
                BANKING[idx] = (float) Math.toRadians(lerp(p1[4], p2[4], t));
                LEFT_KERB[idx] = smoothstep(0.15f, 0.85f, lerp(p1[5], p2[5], t));
                RIGHT_KERB[idx] = smoothstep(0.15f, 0.85f, lerp(p1[6], p2[6], t));
                LEFT_RUNOFF[idx] = lerp(p1[7], p2[7], t);
                RIGHT_RUNOFF[idx] = lerp(p1[8], p2[8], t);
                int g1 = Math.round(p1[9]), g2 = Math.round(p2[9]);
                LEFT_GRAVEL[idx] = ((g1 & 1) != 0 && t < 0.75f) || ((g2 & 1) != 0 && t > 0.25f);
                RIGHT_GRAVEL[idx] = ((g1 & 2) != 0 && t < 0.75f) || ((g2 & 2) != 0 && t > 0.25f);
                LEFT_SAUSAGE[idx] = ((g1 & 4) != 0 && t < 0.65f) || ((g2 & 4) != 0 && t > 0.35f);
                RIGHT_SAUSAGE[idx] = ((g1 & 8) != 0 && t < 0.65f) || ((g2 & 8) != 0 && t > 0.35f);
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);
            }
        }

        // Tangents, normals, segment lengths, and Start/Finish alignment (nearest to X=0, Z=0)
        int sfIdx = 0;
        float bestSfDist2 = Float.POSITIVE_INFINITY;
        for (int i = 0; i < SEG_COUNT; i++) {
            int next = (i + 1) % SEG_COUNT;
            float dx = PX[next] - PX[i];
            float dz = PZ[next] - PZ[i];
            float len = (float) Math.hypot(dx, dz);
            SEG_LEN[i] = Math.max(0.01f, len);
            TX[i] = dx / SEG_LEN[i];
            TZ[i] = dz / SEG_LEN[i];
            // Right-hand normal when looking along (tx, tz) in Y-up right-handed coords:
            // Forward (0, -1) -> Right (+1, 0), so nx = -tz, nz = tx.
            NX[i] = -TZ[i];
            NZ[i] = TX[i];
            float d2 = PX[i] * PX[i] + PZ[i] * PZ[i];
            if (d2 < bestSfDist2) {
                bestSfDist2 = d2;
                sfIdx = i;
            }
        }
        START_FINISH_SEG = sfIdx;

        // Re-index cumulative distance so s = 0 exactly at START_FINISH_SEG
        float total = 0f;
        for (int k = 0; k < SEG_COUNT; k++) {
            int idx = (START_FINISH_SEG + k) % SEG_COUNT;
            CUM_S[idx] = total;
            total += SEG_LEN[idx];
        }
        LAP_LENGTH = total;
        SECTOR_1_END = LAP_LENGTH * 0.34f; // End of Mercedes-Arena / Ford entry
        SECTOR_2_END = LAP_LENGTH * 0.69f; // After Schumacher-S / RTL

        for (int i = 0; i < SEG_COUNT; i++) {
            float s = CUM_S[i];
            SECTOR_OF[i] = s < SECTOR_1_END ? 0 : (s < SECTOR_2_END ? 1 : 2);
        }

        // Signed curvature, racing line offset, and AI cornering target speed
        float[] rawCurv = new float[SEG_COUNT];
        for (int i = 0; i < SEG_COUNT; i++) {
            int prev = (i - 3 + SEG_COUNT) % SEG_COUNT;
            int next = (i + 3) % SEG_COUNT;
            // Cross product in XZ: positive when turning right (clockwise)
            float cross = TX[prev] * TZ[next] - TZ[prev] * TX[next];
            float dot = clamp(TX[prev] * TX[next] + TZ[prev] * TZ[next], -1f, 1f);
            float dAngle = (float) Math.atan2(cross, dot);
            float arcLen = 0f;
            for (int k = -3; k < 3; k++) arcLen += SEG_LEN[(i + k + SEG_COUNT) % SEG_COUNT];
            rawCurv[i] = dAngle / Math.max(1f, arcLen);
        }
        // Smooth curvature and derive racing line (inside at apexes, outside on entry/exit)
        for (int i = 0; i < SEG_COUNT; i++) {
            float sum = 0f;
            for (int k = -4; k <= 4; k++) sum += rawCurv[(i + k + SEG_COUNT) % SEG_COUNT];
            CURVATURE[i] = sum / 9f;
        }
        for (int i = 0; i < SEG_COUNT; i++) {
            float cNow = CURVATURE[i];
            float cAhead = CURVATURE[(i + 10) % SEG_COUNT];
            float cBehind = CURVATURE[(i - 10 + SEG_COUNT) % SEG_COUNT];
            // Right turn (c > 0) -> apex on +right (+offset), entry/exit on -left (-offset)
            float apexPull = clamp(cNow * 145f, -1f, 1f) * (HALF_W[i] - 2.3f);
            float setupPull = clamp(-(cAhead * 0.55f + cBehind * 0.45f) * 90f, -1f, 1f)
                    * (HALF_W[i] - 2.8f);
            RACING_OFFSET[i] = clamp(apexPull * 0.72f + setupPull * 0.28f,
                    -(HALF_W[i] - 2.1f), HALF_W[i] - 2.1f);
            float absCurv = Math.abs(cNow);
            float bankBoost = 1f + Math.max(0f, Math.signum(cNow) * BANKING[i]) * 2.2f;
            float maxLatAccel = 11.4f * bankBoost;
            float cornerV = absCurv > 0.0012f
                    ? (float) Math.sqrt(maxLatAccel / absCurv)
                    : 72f;
            TARGET_SPEED[i] = clamp(cornerV, 16.5f, 70f);
        }
        // Backward braking pass so AI slows smoothly before heavy braking zones
        for (int pass = 0; pass < 2; pass++) {
            for (int k = SEG_COUNT - 1; k >= 0; k--) {
                int i = (START_FINISH_SEG + k) % SEG_COUNT;
                int next = (i + 1) % SEG_COUNT;
                float vNext = TARGET_SPEED[next];
                float maxBrakeDecel = 9.2f;
                float allowed = (float) Math.sqrt(vNext * vNext + 2f * maxBrakeDecel * SEG_LEN[i]);
                if (allowed < TARGET_SPEED[i]) TARGET_SPEED[i] = allowed;
            }
        }
        // Compute heavy braking rubber-darkening intensity from target speed deceleration
        for (int i = 0; i < SEG_COUNT; i++) {
            int ahead = (i + 3) % SEG_COUNT;
            float dv = TARGET_SPEED[i] - TARGET_SPEED[ahead];
            BRAKING_RUBBER[i] = clamp((dv - 1.2f) / 6.5f, 0f, 1f);
        }

        MIN_X = minX - 70f;
        MAX_X = maxX + 70f;
        MIN_Z = minZ - 70f;
        MAX_Z = maxZ + 70f;

        // Build 32 m spatial grid index
        GRID_ORIGIN_X = MIN_X - CELL_SIZE;
        GRID_ORIGIN_Z = MIN_Z - CELL_SIZE;
        GRID_W = (int) Math.ceil((MAX_X - MIN_X + CELL_SIZE * 2f) / CELL_SIZE) + 1;
        GRID_H = (int) Math.ceil((MAX_Z - MIN_Z + CELL_SIZE * 2f) / CELL_SIZE) + 1;
        int cellTotal = GRID_W * GRID_H;
        int[] counts = new int[cellTotal];
        for (int i = 0; i < SEG_COUNT; i++) {
            int next = (i + 1) % SEG_COUNT;
            float reach = Math.max(LEFT_RUNOFF[i], RIGHT_RUNOFF[i]) + HALF_W[i] + 34f;
            int x0 = clampCell((int) Math.floor((Math.min(PX[i], PX[next]) - reach - GRID_ORIGIN_X) / CELL_SIZE), GRID_W);
            int x1 = clampCell((int) Math.floor((Math.max(PX[i], PX[next]) + reach - GRID_ORIGIN_X) / CELL_SIZE), GRID_W);
            int z0 = clampCell((int) Math.floor((Math.min(PZ[i], PZ[next]) - reach - GRID_ORIGIN_Z) / CELL_SIZE), GRID_H);
            int z1 = clampCell((int) Math.floor((Math.max(PZ[i], PZ[next]) + reach - GRID_ORIGIN_Z) / CELL_SIZE), GRID_H);
            for (int gz = z0; gz <= z1; gz++) {
                int row = gz * GRID_W;
                for (int gx = x0; gx <= x1; gx++) counts[row + gx]++;
            }
        }
        GRID_CELLS = new int[cellTotal][];
        int[] fill = new int[cellTotal];
        for (int c = 0; c < cellTotal; c++) {
            GRID_CELLS[c] = counts[c] == 0 ? null : new int[counts[c]];
        }
        for (int i = 0; i < SEG_COUNT; i++) {
            int next = (i + 1) % SEG_COUNT;
            float reach = Math.max(LEFT_RUNOFF[i], RIGHT_RUNOFF[i]) + HALF_W[i] + 34f;
            int x0 = clampCell((int) Math.floor((Math.min(PX[i], PX[next]) - reach - GRID_ORIGIN_X) / CELL_SIZE), GRID_W);
            int x1 = clampCell((int) Math.floor((Math.max(PX[i], PX[next]) + reach - GRID_ORIGIN_X) / CELL_SIZE), GRID_W);
            int z0 = clampCell((int) Math.floor((Math.min(PZ[i], PZ[next]) - reach - GRID_ORIGIN_Z) / CELL_SIZE), GRID_H);
            int z1 = clampCell((int) Math.floor((Math.max(PZ[i], PZ[next]) + reach - GRID_ORIGIN_Z) / CELL_SIZE), GRID_H);
            for (int gz = z0; gz <= z1; gz++) {
                int row = gz * GRID_W;
                for (int gx = x0; gx <= x1; gx++) {
                    int cell = row + gx;
                    GRID_CELLS[cell][fill[cell]++] = i;
                }
            }
        }

        // Build Pit Lane parallel to the Start/Finish straight on the inside (+X)
        float[][] pitCtrl = {
                {  9f * SCALE_XZ,  285f * SCALE_XZ, 33.0f },
                { 18f * SCALE_XZ,  230f * SCALE_XZ, 33.2f },
                { 21f * SCALE_XZ,  135f * SCALE_XZ, 33.4f },
                { 21f * SCALE_XZ,    0f * SCALE_XZ, 33.8f },
                { 21f * SCALE_XZ, -145f * SCALE_XZ, 34.6f },
                { 18f * SCALE_XZ, -240f * SCALE_XZ, 35.1f },
                {  9f * SCALE_XZ, -295f * SCALE_XZ, 35.4f },
        };
        int pitSub = 10;
        int pitCount = (pitCtrl.length - 1) * pitSub + 1;
        PIT_X = new float[pitCount];
        PIT_Y = new float[pitCount];
        PIT_Z = new float[pitCount];
        PIT_TX = new float[pitCount];
        PIT_TZ = new float[pitCount];
        for (int i = 0; i < pitCount; i++) {
            int seg = Math.min(i / pitSub, pitCtrl.length - 2);
            float t = i == pitCount - 1 ? 1f : (i % pitSub) / (float) pitSub;
            int pr = Math.max(0, seg - 1);
            int nx = Math.min(pitCtrl.length - 1, seg + 2);
            PIT_X[i] = catmull(pitCtrl[pr][0], pitCtrl[seg][0], pitCtrl[seg + 1][0], pitCtrl[nx][0], t);
            PIT_Z[i] = catmull(pitCtrl[pr][1], pitCtrl[seg][1], pitCtrl[seg + 1][1], pitCtrl[nx][1], t);
            PIT_Y[i] = catmull(pitCtrl[pr][2], pitCtrl[seg][2], pitCtrl[seg + 1][2], pitCtrl[nx][2], t);
        }
        for (int i = 0; i < pitCount; i++) {
            int i0 = Math.max(0, i - 1);
            int i1 = Math.min(pitCount - 1, i + 1);
            float dx = PIT_X[i1] - PIT_X[i0];
            float dz = PIT_Z[i1] - PIT_Z[i0];
            float len = Math.max(0.01f, (float) Math.hypot(dx, dz));
            PIT_TX[i] = dx / len;
            PIT_TZ[i] = dz / len;
        }

        // Build named spawns from actual track coordinates
        int arenaSeg = segmentAtDistance(LAP_LENGTH * 0.145f);
        int dunlopSeg = segmentAtDistance(LAP_LENGTH * 0.402f);
        int schumacherSeg = segmentAtDistance(LAP_LENGTH * 0.545f);
        int ngkSeg = segmentAtDistance(LAP_LENGTH * 0.855f);
        SPAWNS = new SpawnPoint[] {
                new SpawnPoint("START GRID", "Pole position on the Nürburgring GP main straight",
                        0f, 18f, 0f, LAP_LENGTH - 18f),
                new SpawnPoint("PIT EXIT", "Pit lane exit merging toward Turn 1 Yokohama-S",
                        PIT_X[pitCount - 16], PIT_Z[pitCount - 16],
                        yawFromTangent(PIT_TX[pitCount - 16], PIT_TZ[pitCount - 16]),
                        LAP_LENGTH * 0.04f),
                new SpawnPoint("MERCEDES ARENA", "Technical stadium corners T2–T4",
                        PX[arenaSeg], PZ[arenaSeg],
                        yawFromTangent(TX[arenaSeg], TZ[arenaSeg]), CUM_S[arenaSeg]),
                new SpawnPoint("DUNLOP HAIRPIN", "Steep downhill braking into the banked 180° hairpin",
                        PX[dunlopSeg], PZ[dunlopSeg],
                        yawFromTangent(TX[dunlopSeg], TZ[dunlopSeg]), CUM_S[dunlopSeg]),
                new SpawnPoint("SCHUMACHER-S", "High-speed uphill left-right sweepers",
                        PX[schumacherSeg], PZ[schumacherSeg],
                        yawFromTangent(TX[schumacherSeg], TZ[schumacherSeg]), CUM_S[schumacherSeg]),
                new SpawnPoint("NGK CHICANE", "Back straight flat-out into heavy braking chicane",
                        PX[ngkSeg], PZ[ngkSeg],
                        yawFromTangent(TX[ngkSeg], TZ[ngkSeg]), CUM_S[ngkSeg])
        };

        // Braking distance boards (150m, 100m, 50m) before major braking zones
        float[] brakingTargets = {
                segmentDistanceForControl(5),  // T1 Yokohama-S
                segmentDistanceForControl(10), // T3 Arena
                segmentDistanceForControl(20), // T7 Dunlop-Kehre
                segmentDistanceForControl(28), // T10 RTL-Kurve
                segmentDistanceForControl(34), // T12 NGK-Schikane
                segmentDistanceForControl(37), // T14 Coca-Cola
        };
        float[] boardSides = { -1f, -1f, -1f, -1f, 1f, -1f }; // outside of corner
        BRAKE_BOARDS = new BrakeBoard[brakingTargets.length * 3];
        int bIdx = 0;
        int[] dists = { 150, 100, 50 };
        for (int z = 0; z < brakingTargets.length; z++) {
            for (int d = 0; d < 3; d++) {
                float s = wrapDistance(brakingTargets[z] - dists[d]);
                int seg = segmentAtDistance(s);
                float side = boardSides[z];
                float off = HALF_W[seg] + 3.8f;
                float bx = PX[seg] + NX[seg] * side * off;
                float bz = PZ[seg] + NZ[seg] * side * off;
                float by = PY[seg] - side * off * (float) Math.sin(BANKING[seg]) * 0.4f;
                BRAKE_BOARDS[bIdx++] = new BrakeBoard(bx, by, bz,
                        yawFromTangent(TX[seg], TZ[seg]), dists[d]);
            }
        }

        // Key architectural landmarks around the GP track (bridges, grandstands, pit complex, marshal posts)
        int archSeg = segmentAtDistance(segmentDistanceForControl(18) + 55f);
        int bilsteinSeg = segmentAtDistance(segmentDistanceForControl(32));
        int arenaStandSeg = segmentAtDistance(segmentDistanceForControl(10));
        int fordStandSeg = segmentAtDistance(segmentDistanceForControl(16));
        int dunlopStandSeg = segmentAtDistance(segmentDistanceForControl(21));
        int ngkStandSeg = segmentAtDistance(segmentDistanceForControl(35));
        int[] marshalSegs = {
                segmentAtDistance(segmentDistanceForControl(5)),
                segmentAtDistance(segmentDistanceForControl(9)),
                segmentAtDistance(segmentDistanceForControl(14)),
                segmentAtDistance(segmentDistanceForControl(17)),
                segmentAtDistance(segmentDistanceForControl(21)),
                segmentAtDistance(segmentDistanceForControl(25)),
                segmentAtDistance(segmentDistanceForControl(28)),
                segmentAtDistance(segmentDistanceForControl(31)),
                segmentAtDistance(segmentDistanceForControl(34)),
                segmentAtDistance(segmentDistanceForControl(37))
        };
        Landmark[] baseLandmarks = new Landmark[] {
                // Start/Finish overhead FIA timing gantry spanning main straight
                new Landmark(Landmark.GANTRY, 0f, PY[START_FINISH_SEG], 0f, 0f,
                        20.5f, 3.8f, 7.2f),
                // Main Pit Building (east side of pit lane)
                new Landmark(Landmark.PIT_BUILDING, 38f * SCALE_XZ, 33.8f, 0f, 0f,
                        20f, 250f, 12.5f),
                // Race Control Tower beside pit building
                new Landmark(Landmark.RACE_CONTROL, 36f * SCALE_XZ, 34.4f, -142f * SCALE_XZ, 0f,
                        16f, 16f, 23f),
                // Main Grandstand (west side of Start/Finish straight)
                new Landmark(Landmark.GRANDSTAND, -26f * SCALE_XZ, 33.8f, -18f * SCALE_XZ, 0f,
                        24f, 260f, 16f),
                // Mercedes-Arena Stadium Grandstand
                new Landmark(Landmark.GRANDSTAND,
                        PX[arenaStandSeg] + NX[arenaStandSeg] * 38f,
                        PY[arenaStandSeg] + 1.5f,
                        PZ[arenaStandSeg] + NZ[arenaStandSeg] * 38f,
                        yawFromTangent(TX[arenaStandSeg], TZ[arenaStandSeg]) + (float) Math.PI,
                        20f, 120f, 14f),
                // Ford-Kurve Grandstand
                new Landmark(Landmark.GRANDSTAND,
                        PX[fordStandSeg] - NX[fordStandSeg] * 38f,
                        PY[fordStandSeg] + 2.0f,
                        PZ[fordStandSeg] - NZ[fordStandSeg] * 38f,
                        yawFromTangent(TX[fordStandSeg], TZ[fordStandSeg]),
                        18f, 95f, 12.5f),
                // Dunlop Footbridge / Arch over steep downhill approach
                new Landmark(Landmark.DUNLOP_ARCH,
                        PX[archSeg], PY[archSeg], PZ[archSeg],
                        yawFromTangent(TX[archSeg], TZ[archSeg]),
                        22f, 4.6f, 7.8f),
                // Dunlop Hairpin Grandstand (outside valley bank)
                new Landmark(Landmark.GRANDSTAND,
                        PX[dunlopStandSeg] - NX[dunlopStandSeg] * 44f,
                        PY[dunlopStandSeg] + 2.5f,
                        PZ[dunlopStandSeg] - NZ[dunlopStandSeg] * 44f,
                        yawFromTangent(TX[dunlopStandSeg], TZ[dunlopStandSeg]),
                        20f, 110f, 13f),
                // Bilstein Bridge spanning the Back Straight
                new Landmark(Landmark.BILSTEIN_BRIDGE,
                        PX[bilsteinSeg], PY[bilsteinSeg], PZ[bilsteinSeg],
                        yawFromTangent(TX[bilsteinSeg], TZ[bilsteinSeg]),
                        22f, 4.2f, 7.6f),
                // NGK Chicane Grandstand
                new Landmark(Landmark.GRANDSTAND,
                        PX[ngkStandSeg] - NX[ngkStandSeg] * 38f,
                        PY[ngkStandSeg] + 1.2f,
                        PZ[ngkStandSeg] - NZ[ngkStandSeg] * 38f,
                        yawFromTangent(TX[ngkStandSeg], TZ[ngkStandSeg]),
                        18f, 95f, 12.5f)
        };
        LANDMARKS = new Landmark[baseLandmarks.length + marshalSegs.length];
        System.arraycopy(baseLandmarks, 0, LANDMARKS, 0, baseLandmarks.length);
        for (int m = 0; m < marshalSegs.length; m++) {
            int seg = marshalSegs[m];
            float side = (m % 2 == 0) ? -1f : 1f;
            float off = (side < 0f ? segmentBarrierLeft(seg) : segmentBarrierRight(seg)) + 3.2f;
            float mx = PX[seg] + NX[seg] * side * off;
            float mz = PZ[seg] + NZ[seg] * side * off;
            float my = PY[seg] - clamp(side * off, -(HALF_W[seg] + 3.5f), HALF_W[seg] + 3.5f)
                    * (float) Math.sin(BANKING[seg]);
            LANDMARKS[baseLandmarks.length + m] = new Landmark(
                    Landmark.MARSHAL_POST, mx, my, mz,
                    yawFromTangent(TX[seg], TZ[seg]), 2.6f, 2.6f, 3.2f);
        }

        // Procedural Eifel forest pine trees outside barriers & landmarks
        Query treeQuery = new Query();
        int maxTrees = 560;
        float[] txArr = new float[maxTrees];
        float[] tyArr = new float[maxTrees];
        float[] tzArr = new float[maxTrees];
        float[] thArr = new float[maxTrees];
        int treeCount = 0;
        for (int i = 0; i < 1600 && treeCount < maxTrees; i++) {
            float rx = fract((float) Math.sin(i * 127.1f + 1.3f) * 43758.5453f);
            float rz = fract((float) Math.sin(i * 269.5f + 7.7f) * 28461.1234f);
            float x = MIN_X - 80f + rx * (MAX_X - MIN_X + 160f);
            float z = MIN_Z - 80f + rz * (MAX_Z - MIN_Z + 160f);
            query(x, z, treeQuery);
            if (treeQuery.nearTrack) {
                float barrier = treeQuery.signedOffset < 0f
                        ? treeQuery.barrierLeft : treeQuery.barrierRight;
                if (treeQuery.absOffset < barrier + 9f) continue;
            }
            if (pitDistance(x, z) < PIT_HALF_WIDTH + 14f) continue;
            boolean hitsLandmark = false;
            for (Landmark lm : LANDMARKS) {
                float dx = x - lm.x, dz = z - lm.z;
                float r = Math.max(lm.length, lm.width) * 0.62f + 10f;
                if (dx * dx + dz * dz < r * r) {
                    hitsLandmark = true;
                    break;
                }
            }
            if (hitsLandmark) continue;
            txArr[treeCount] = x;
            tzArr[treeCount] = z;
            tyArr[treeCount] = terrainHeight(x, z);
            thArr[treeCount] = 6.2f + fract((float) Math.sin(i * 41.7f) * 9123.3f) * 5.8f;
            treeCount++;
        }
        TREE_X = new float[treeCount];
        TREE_Y = new float[treeCount];
        TREE_Z = new float[treeCount];
        TREE_H = new float[treeCount];
        System.arraycopy(txArr, 0, TREE_X, 0, treeCount);
        System.arraycopy(tyArr, 0, TREE_Y, 0, treeCount);
        System.arraycopy(tzArr, 0, TREE_Z, 0, treeCount);
        System.arraycopy(thArr, 0, TREE_H, 0, treeCount);
    }

    private NurburgringGpTrack() { }

    public static int segmentCount() { return SEG_COUNT; }
    public static float segmentX(int i) { return PX[wrapSeg(i)]; }
    public static float segmentY(int i) { return PY[wrapSeg(i)]; }
    public static float segmentZ(int i) { return PZ[wrapSeg(i)]; }
    public static float segmentTangentX(int i) { return TX[wrapSeg(i)]; }
    public static float segmentTangentZ(int i) { return TZ[wrapSeg(i)]; }
    public static float segmentNormalX(int i) { return NX[wrapSeg(i)]; }
    public static float segmentNormalZ(int i) { return NZ[wrapSeg(i)]; }
    public static float segmentHalfWidth(int i) { return HALF_W[wrapSeg(i)]; }
    public static float segmentBanking(int i) { return BANKING[wrapSeg(i)]; }
    public static float segmentLeftKerb(int i) { return LEFT_KERB[wrapSeg(i)]; }
    public static float segmentRightKerb(int i) { return RIGHT_KERB[wrapSeg(i)]; }
    public static float segmentLeftRunoff(int i) { return LEFT_RUNOFF[wrapSeg(i)]; }
    public static float segmentRightRunoff(int i) { return RIGHT_RUNOFF[wrapSeg(i)]; }
    public static boolean segmentLeftGravel(int i) { return LEFT_GRAVEL[wrapSeg(i)]; }
    public static boolean segmentRightGravel(int i) { return RIGHT_GRAVEL[wrapSeg(i)]; }
    public static boolean segmentLeftSausage(int i) { return LEFT_SAUSAGE[wrapSeg(i)]; }
    public static boolean segmentRightSausage(int i) { return RIGHT_SAUSAGE[wrapSeg(i)]; }
    public static float segmentBrakingRubber(int i) { return BRAKING_RUBBER[wrapSeg(i)]; }
    public static float segmentDistance(int i) { return CUM_S[wrapSeg(i)]; }
    public static float segmentRacingOffset(int i) { return RACING_OFFSET[wrapSeg(i)]; }
    public static float segmentTargetSpeed(int i) { return TARGET_SPEED[wrapSeg(i)]; }
    public static float segmentBarrierLeft(int i) { int w = wrapSeg(i); return HALF_W[w] + LEFT_RUNOFF[w]; }
    public static float segmentBarrierRight(int i) { int w = wrapSeg(i); return HALF_W[w] + RIGHT_RUNOFF[w]; }

    public static int pitPointCount() { return PIT_X.length; }
    public static float pitPointX(int i) { return PIT_X[i]; }
    public static float pitPointY(int i) { return PIT_Y[i]; }
    public static float pitPointZ(int i) { return PIT_Z[i]; }
    public static float pitTangentX(int i) { return PIT_TX[i]; }
    public static float pitTangentZ(int i) { return PIT_TZ[i]; }

    public static SpawnPoint spawn(int index) {
        return SPAWNS[Math.max(0, Math.min(SPAWNS.length - 1, index))];
    }

    /** Returns F1/GT staggered 2-wide starting grid position for multiplayer/race starts. */
    public static void gridSlotPose(int slotIndex, float[] outXZTYaw) {
        int slot = Math.max(0, slotIndex);
        float lane = (slot % 2 == 0) ? -3.0f : 3.0f;
        float z = 18f + slot * 7.2f;
        outXZTYaw[0] = lane;
        outXZTYaw[1] = z;
        outXZTYaw[2] = 0f; // facing North (-Z) toward Turn 1
    }

    /** Samples an arbitrary distance along the closed loop into world position, heading & speed. */
    public static void sampleAlong(float distance, float lateralOffset, float[] outXZYYawSpeed) {
        float s = wrapDistance(distance);
        int seg = segmentAtDistance(s);
        int next = (seg + 1) % SEG_COUNT;
        float localS = s - CUM_S[seg];
        if (localS < 0f) localS += LAP_LENGTH;
        float t = clamp(localS / SEG_LEN[seg], 0f, 1f);
        float cx = lerp(PX[seg], PX[next], t);
        float cy = lerp(PY[seg], PY[next], t);
        float cz = lerp(PZ[seg], PZ[next], t);
        float tx = lerp(TX[seg], TX[next], t);
        float tz = lerp(TZ[seg], TZ[next], t);
        float tLen = Math.max(0.001f, (float) Math.hypot(tx, tz));
        tx /= tLen;
        tz /= tLen;
        float nx = -tz, nz = tx;
        float bank = lerp(BANKING[seg], BANKING[next], t);
        outXZYYawSpeed[0] = cx + nx * lateralOffset;
        outXZYYawSpeed[1] = cz + nz * lateralOffset;
        outXZYYawSpeed[2] = cy - lateralOffset * (float) Math.sin(bank);
        outXZYYawSpeed[3] = yawFromTangent(tx, tz);
        outXZYYawSpeed[4] = lerp(TARGET_SPEED[seg], TARGET_SPEED[next], t);
    }

    public static float racingOffsetAtDistance(float distance) {
        int seg = segmentAtDistance(wrapDistance(distance));
        return RACING_OFFSET[seg];
    }

    public static float halfWidthAtDistance(float distance) {
        int seg = segmentAtDistance(wrapDistance(distance));
        return HALF_W[seg];
    }

    /** Fast O(1) spatial query for the nearest point on the GP circuit (or pit lane). */
    public static void query(float x, float z, Query out) {
        out.nearTrack = false;
        out.onPitLane = false;
        out.zone = ZONE_GRASS;
        out.kerbFactor = 0f;
        out.kerbRipple = 0f;

        int gx = (int) Math.floor((x - GRID_ORIGIN_X) / CELL_SIZE);
        int gz = (int) Math.floor((z - GRID_ORIGIN_Z) / CELL_SIZE);
        int[] candidates = (gx >= 0 && gx < GRID_W && gz >= 0 && gz < GRID_H)
                ? GRID_CELLS[gz * GRID_W + gx] : null;

        float bestDist2 = MAX_QUERY_MARGIN * MAX_QUERY_MARGIN;
        int bestSeg = -1;
        float bestT = 0f;

        if (candidates != null) {
            for (int k = 0; k < candidates.length; k++) {
                int i = candidates[k];
                int next = (i + 1) % SEG_COUNT;
                float dx = PX[next] - PX[i];
                float dz = PZ[next] - PZ[i];
                float len2 = dx * dx + dz * dz;
                if (len2 < 0.0001f) continue;
                float t = clamp(((x - PX[i]) * dx + (z - PZ[i]) * dz) / len2, 0f, 1f);
                float ox = x - (PX[i] + dx * t);
                float oz = z - (PZ[i] + dz * t);
                float d2 = ox * ox + oz * oz;
                if (d2 < bestDist2) {
                    bestDist2 = d2;
                    bestSeg = i;
                    bestT = t;
                }
            }
        }

        if (bestSeg < 0) {
            out.surfaceY = backgroundHills(x, z);
            out.baseTrackY = out.surfaceY;
            return;
        }

        int next = (bestSeg + 1) % SEG_COUNT;
        float cx = lerp(PX[bestSeg], PX[next], bestT);
        float cy = lerp(PY[bestSeg], PY[next], bestT);
        float cz = lerp(PZ[bestSeg], PZ[next], bestT);
        float tx = lerp(TX[bestSeg], TX[next], bestT);
        float tz = lerp(TZ[bestSeg], TZ[next], bestT);
        float tLen = Math.max(0.001f, (float) Math.hypot(tx, tz));
        tx /= tLen;
        tz /= tLen;
        float nx = -tz, nz = tx;

        float signedOffset = (x - cx) * nx + (z - cz) * nz;
        float absOffset = Math.abs(signedOffset);
        float halfW = lerp(HALF_W[bestSeg], HALF_W[next], bestT);
        float bank = lerp(BANKING[bestSeg], BANKING[next], bestT);
        float leftKerb = lerp(LEFT_KERB[bestSeg], LEFT_KERB[next], bestT);
        float rightKerb = lerp(RIGHT_KERB[bestSeg], RIGHT_KERB[next], bestT);
        float leftRun = lerp(LEFT_RUNOFF[bestSeg], LEFT_RUNOFF[next], bestT);
        float rightRun = lerp(RIGHT_RUNOFF[bestSeg], RIGHT_RUNOFF[next], bestT);
        float s = wrapDistance(CUM_S[bestSeg] + SEG_LEN[bestSeg] * bestT);

        // Positive banking tilts right/inside down and left/outside up
        float bankClamp = clamp(signedOffset, -(halfW + 3.5f), halfW + 3.5f);
        float trackY = cy - bankClamp * (float) Math.sin(bank);

        // Determine kerb height & zone
        float activeKerb = signedOffset < 0f ? leftKerb : rightKerb;
        float runoffDist = signedOffset < 0f ? leftRun : rightRun;
        boolean hasGravel = signedOffset < 0f ? LEFT_GRAVEL[bestSeg] : RIGHT_GRAVEL[bestSeg];

        int zone = ZONE_GRASS;
        float kerbRipple = 0f;
        float kerbHeight = 0f;

        if (absOffset <= halfW) {
            zone = ZONE_TRACK;
        } else if (activeKerb > 0.35f && absOffset <= halfW + KERB_WIDTH) {
            zone = ZONE_KERB;
            float u = (absOffset - halfW) / KERB_WIDTH;
            float wave = 0.5f + 0.5f * (float) Math.sin(s * (float) Math.PI * 2f / KERB_RIPPLE_PERIOD);
            float profile = smoothstep(0f, 0.18f, u) * (1f - smoothstep(0.78f, 1.0f, u));
            kerbRipple = profile * (0.45f + 0.55f * wave);
            kerbHeight = profile * (0.028f + 0.036f * wave);
        } else if (absOffset <= halfW + runoffDist) {
            float pastEdge = absOffset - halfW;
            if (hasGravel && pastEdge >= 3.2f && pastEdge <= runoffDist - 1.5f) {
                zone = ZONE_GRAVEL;
            } else if (pastEdge <= 4.2f) {
                zone = ZONE_RUNOFF_ASPHALT;
            } else {
                zone = ZONE_GRASS;
            }
        }

        // Smooth blend from track plateau into surrounding Eifel hills outside the barrier
        float barrier = halfW + runoffDist;
        float terrainY;
        if (absOffset <= barrier + 2f) {
            terrainY = trackY + kerbHeight;
            // Subtle gravel trap depression
            if (zone == ZONE_GRAVEL) {
                float gWave = (float) Math.sin(s * 0.9f) * 0.015f;
                terrainY -= 0.06f + gWave;
            }
        } else {
            float blend = smoothstep(barrier + 2f, barrier + 34f, absOffset);
            terrainY = lerp(trackY, backgroundHills(x, z), blend);
        }

        // Check pit lane override (parallel on +X side of Start/Finish straight)
        float pitDist = pitSample(x, z, out);
        if (pitDist <= PIT_HALF_WIDTH + 4.5f && absOffset > halfW + 1.0f) {
            float pitY = out.baseTrackY;
            if (pitDist <= PIT_HALF_WIDTH) {
                out.onPitLane = true;
                zone = ZONE_PIT_LANE;
                terrainY = pitY;
            } else {
                float pb = smoothstep(PIT_HALF_WIDTH, PIT_HALF_WIDTH + 4.5f, pitDist);
                terrainY = lerp(pitY, terrainY, pb);
            }
        }

        out.nearTrack = true;
        out.segmentIndex = bestSeg;
        out.zone = zone;
        out.sector = SECTOR_OF[bestSeg];
        out.s = s;
        out.signedOffset = signedOffset;
        out.absOffset = absOffset;
        out.halfWidth = halfW;
        out.surfaceY = terrainY;
        out.baseTrackY = trackY;
        out.banking = bank;
        out.kerbFactor = zone == ZONE_KERB ? activeKerb : 0f;
        out.kerbRipple = kerbRipple;
        out.centerX = cx;
        out.centerZ = cz;
        out.tangentX = tx;
        out.tangentZ = tz;
        out.normalX = nx;
        out.normalZ = nz;
        out.barrierLeft = halfW + leftRun;
        out.barrierRight = halfW + rightRun;
        out.leftRunoff = leftRun;
        out.rightRunoff = rightRun;
        out.leftGravel = LEFT_GRAVEL[bestSeg];
        out.rightGravel = RIGHT_GRAVEL[bestSeg];
        out.leftKerb = leftKerb;
        out.rightKerb = rightKerb;
        out.racingOffset = lerp(RACING_OFFSET[bestSeg], RACING_OFFSET[next], bestT);
        out.targetSpeed = lerp(TARGET_SPEED[bestSeg], TARGET_SPEED[next], bestT);
    }

    private static float pitSample(float x, float z, Query out) {
        if (x < 0f || x > 55f * SCALE_XZ || z < -340f * SCALE_XZ || z > 340f * SCALE_XZ) return Float.POSITIVE_INFINITY;
        float best2 = Float.POSITIVE_INFINITY;
        float bestY = 33f;
        for (int i = 1; i < PIT_X.length; i++) {
            float dx = PIT_X[i] - PIT_X[i - 1];
            float dz = PIT_Z[i] - PIT_Z[i - 1];
            float len2 = dx * dx + dz * dz;
            if (len2 < 0.0001f) continue;
            float t = clamp(((x - PIT_X[i - 1]) * dx + (z - PIT_Z[i - 1]) * dz) / len2, 0f, 1f);
            float ox = x - (PIT_X[i - 1] + dx * t);
            float oz = z - (PIT_Z[i - 1] + dz * t);
            float d2 = ox * ox + oz * oz;
            if (d2 < best2) {
                best2 = d2;
                bestY = lerp(PIT_Y[i - 1], PIT_Y[i], t);
            }
        }
        out.baseTrackY = bestY;
        return (float) Math.sqrt(best2);
    }

    private static float pitDistance(float x, float z) {
        if (x < -10f || x > 65f * SCALE_XZ || z < -360f * SCALE_XZ || z > 360f * SCALE_XZ) return Float.POSITIVE_INFINITY;
        float best2 = Float.POSITIVE_INFINITY;
        for (int i = 1; i < PIT_X.length; i++) {
            float dx = PIT_X[i] - PIT_X[i - 1];
            float dz = PIT_Z[i] - PIT_Z[i - 1];
            float len2 = dx * dx + dz * dz;
            if (len2 < 0.0001f) continue;
            float t = clamp(((x - PIT_X[i - 1]) * dx + (z - PIT_Z[i - 1]) * dz) / len2, 0f, 1f);
            float ox = x - (PIT_X[i - 1] + dx * t);
            float oz = z - (PIT_Z[i - 1] + dz * t);
            best2 = Math.min(best2, ox * ox + oz * oz);
        }
        return (float) Math.sqrt(best2);
    }

    /** Terrain height anywhere in the Eifel hills / Nürburgring GP world. */
    public static float terrainHeight(float x, float z) {
        Query q = new Query();
        query(x, z, q);
        return q.surfaceY;
    }

    /** Allocation-free terrain height using caller's reusable Query. */
    public static float terrainHeight(float x, float z, Query scratch) {
        query(x, z, scratch);
        return scratch.surfaceY;
    }

    /** Surface weights & dry grip for 120 Hz tire physics. */
    public static void sampleSurface(float x, float z, RoadNetwork.SurfaceMix out, Query scratch) {
        query(x, z, scratch);
        if (!scratch.nearTrack) {
            out.asphaltBlend = 0f;
            out.gravelBlend = 0f;
            out.grassBlend = 1f;
            out.dryGrip = GRASS_GRIP;
            out.onKerb = false;
            out.kerbRipple = 0f;
            out.inGravelTrap = false;
            return;
        }
        out.onKerb = scratch.zone == ZONE_KERB;
        out.kerbRipple = scratch.kerbRipple;
        out.inGravelTrap = scratch.zone == ZONE_GRAVEL;

        if (scratch.zone == ZONE_TRACK || scratch.zone == ZONE_PIT_LANE) {
            out.asphaltBlend = 1f;
            out.gravelBlend = 0f;
            out.grassBlend = 0f;
            out.dryGrip = RACING_ASPHALT_GRIP;
        } else if (scratch.zone == ZONE_KERB) {
            out.asphaltBlend = 0.85f;
            out.gravelBlend = 0.15f;
            out.grassBlend = 0f;
            out.dryGrip = KERB_GRIP;
        } else if (scratch.zone == ZONE_RUNOFF_ASPHALT) {
            out.asphaltBlend = 0.92f;
            out.gravelBlend = 0.08f;
            out.grassBlend = 0f;
            out.dryGrip = RUNOFF_GRIP;
        } else if (scratch.zone == ZONE_GRAVEL) {
            out.asphaltBlend = 0f;
            out.gravelBlend = 1f;
            out.grassBlend = 0f;
            out.dryGrip = GRAVEL_TRAP_GRIP;
        } else {
            out.asphaltBlend = 0f;
            out.gravelBlend = 0f;
            out.grassBlend = 1f;
            out.dryGrip = GRASS_GRIP;
        }
    }

    /**
     * Checks whether a point/vehicle at (x, z) with given radius penetrates the outer
     * Armco/tire barrier or pit wall. Writes inward push normal (nx, nz) and penetration depth
     * into {@code outNxNzPen} and returns true on contact.
     */
    public static boolean sampleBarrierCollision(float x, float z, float radius,
                                                 Query scratch, float[] outNxNzPen) {
        return sampleBarrierCollision(x, z, x, radius, scratch, outNxNzPen);
    }

    /**
     * Checks whether a point/vehicle at (x, z) with given radius penetrates the outer
     * Armco/tire barrier or pit wall. {@code refX} is the vehicle center X used to keep
     * pit-wall push direction consistent even at high speeds. Writes inward push normal
     * (nx, nz) and penetration depth into {@code outNxNzPen} and returns true on contact.
     */
    public static boolean sampleBarrierCollision(float x, float z, float refX, float radius,
                                                 Query scratch, float[] outNxNzPen) {
        query(x, z, scratch);
        if (!scratch.nearTrack) return false;

        // 1. Concrete pit wall separating Start/Finish straight and pit lane
        if (x > 6f && x < PIT_WALL_X + 10f && z > -250f * SCALE_XZ && z < 235f * SCALE_XZ) {
            float wallHalf = 0.42f;
            float sideSign = refX >= PIT_WALL_X ? 1f : -1f;
            float signedDist = (x - PIT_WALL_X) * sideSign;
            float pen = (wallHalf + radius) - signedDist;
            if (pen > 0f && signedDist > -4.5f) {
                outNxNzPen[0] = sideSign;
                outNxNzPen[1] = 0f;
                outNxNzPen[2] = pen;
                return true;
            }
        }

        // 2. Outer pit lane wall (along pit boxes / pit building side)
        boolean inPitOpen = isPitOpenZone(scratch.centerX, scratch.centerZ);
        if (inPitOpen && x > PIT_WALL_X + 1.5f && x < OUTER_PIT_WALL_X + 14f) {
            float pen = (x + radius) - OUTER_PIT_WALL_X;
            if (pen > 0f) {
                outNxNzPen[0] = -1f;
                outNxNzPen[1] = 0f;
                outNxNzPen[2] = pen;
                return true;
            }
            return false; // inside pit lane: do not trigger main-straight right barrier
        }

        // 3. Main track left & right Armco guardrails + red/white tire barriers
        if (inPitOpen && scratch.signedOffset > 0f) return false;

        boolean onLeft = scratch.signedOffset < 0f;
        boolean hasTireWall = onLeft ? scratch.leftGravel : scratch.rightGravel;
        float limit = (onLeft ? scratch.barrierLeft : scratch.barrierRight)
                - (hasTireWall ? 1.35f : 0f);

        float pen = (scratch.absOffset + radius) - limit;
        if (pen > 0f && scratch.absOffset < limit + 16f) {
            float inward = onLeft ? 1f : -1f;
            outNxNzPen[0] = scratch.normalX * inward;
            outNxNzPen[1] = scratch.normalZ * inward;
            outNxNzPen[2] = pen;
            return true;
        }
        return false;
    }

    /** Rolling Eifel mountain hills surrounding the GP circuit. */
    private static float backgroundHills(float x, float z) {
        // Gentle macro slope matching the track's plateau (west ~33 m) down toward Dunlop (east ~-20 m)
        float macro = 30f - clamp((x - 60f) / 760f, -0.35f, 1.15f) * 44f
                + 8f * (float) Math.sin(z * 0.0032f);
        float ridges = 9.5f * (float) Math.sin(x * 0.0065f + z * 0.0042f)
                + 6.2f * (float) Math.cos(z * 0.0085f - x * 0.0038f)
                + 2.4f * (float) Math.sin(x * 0.022f) * (float) Math.cos(z * 0.019f);
        return macro + ridges;
    }

    public static float wrapDistance(float s) {
        float r = s % LAP_LENGTH;
        return r < 0f ? r + LAP_LENGTH : r;
    }

    public static int segmentAtDistance(float s) {
        float wrapped = wrapDistance(s);
        // Binary search on rotated CUM_S starting at START_FINISH_SEG
        int lo = 0, hi = SEG_COUNT - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            int idx = (START_FINISH_SEG + mid) % SEG_COUNT;
            if (CUM_S[idx] <= wrapped) lo = mid;
            else hi = mid - 1;
        }
        return (START_FINISH_SEG + lo) % SEG_COUNT;
    }

    private static float segmentDistanceForControl(int controlIdx) {
        return CUM_S[(controlIdx * SUBDIVISIONS) % SEG_COUNT];
    }

    public static float yawFromTangent(float tx, float tz) {
        // Vehicle nose points toward (+sin(yaw), -cos(yaw)) at angle yaw.
        return (float) Math.atan2(tx, -tz);
    }

    private static int wrapSeg(int i) {
        int m = i % SEG_COUNT;
        return m < 0 ? m + SEG_COUNT : m;
    }

    private static int clampCell(int v, int max) {
        return Math.max(0, Math.min(max - 1, v));
    }

    private static float catmull(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5f * ((2f * p1) + (-p0 + p2) * t
                + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2
                + (-p0 + 3f * p1 - 3f * p2 + p3) * t3);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float smoothstep(float a, float b, float value) {
        float t = clamp((value - a) / (b - a), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    private static float fract(float v) {
        return v - (float) Math.floor(v);
    }
}
