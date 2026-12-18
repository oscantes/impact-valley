package com.impactvalley.mobile;

/**
 * Pure-Java binary parser for Impact Valley Flexbody (.ivmesh / IVM1) car packs.
 * Decodes quantized 3D car sections (paint, trim, glass, headlights, brake lights,
 * wheels, interior) and per-triangle detachable panel region tags into GameRenderer's
 * 11-float vertex layout.
 */
public final class FlexbodyMeshLoader {
    public static final int MAGIC = 0x314D5649; // "IVM1"
    public static final int STRIDE = 11;

    public static final int SEC_BODY_PAINT = 0;
    public static final int SEC_TRIM = 1;
    public static final int SEC_GLASS = 2;
    public static final int SEC_HEADLIGHTS = 3;
    public static final int SEC_BRAKELIGHTS = 4;
    public static final int SEC_WHEEL = 5;
    public static final int SEC_INTERIOR = 6;
    public static final int SEC_STEERING_WHEEL = 7;
    public static final int SECTION_COUNT = 8;

    public static final byte REG_FIXED = -1;
    public static final byte REG_HOOD = 0;
    public static final byte REG_TRUNK = 1;
    public static final byte REG_LEFT_DOOR = 2;
    public static final byte REG_RIGHT_DOOR = 3;
    public static final byte REG_FRONT_BUMPER = 4;
    public static final byte REG_REAR_BUMPER = 5;

    public static final class Pack {
        public final float minX, maxX, minY, maxY, minZ, maxZ;
        public final float wheelTrackX, frontWheelZ, rearWheelZ, wheelRadius;
        public final float[][] sectionVertices = new float[SECTION_COUNT][];
        public final byte[][] sectionRegions = new byte[SECTION_COUNT][];

        Pack(float minX, float maxX, float minY, float maxY, float minZ, float maxZ,
             float wheelTrackX, float frontWheelZ, float rearWheelZ, float wheelRadius) {
            this.minX = minX; this.maxX = maxX;
            this.minY = minY; this.maxY = maxY;
            this.minZ = minZ; this.maxZ = maxZ;
            this.wheelTrackX = wheelTrackX;
            this.frontWheelZ = frontWheelZ;
            this.rearWheelZ = rearWheelZ;
            this.wheelRadius = wheelRadius;
        }
    }

    private FlexbodyMeshLoader() {}

    public static Pack parse(byte[] data) {
        if (data == null || data.length < 48) return null;
        int pos = 0;
        int magic = readIntLE(data, pos); pos += 4;
        if (magic != MAGIC) return null;

        float minX = readFloatLE(data, pos); pos += 4;
        float maxX = readFloatLE(data, pos); pos += 4;
        float minY = readFloatLE(data, pos); pos += 4;
        float maxY = readFloatLE(data, pos); pos += 4;
        float minZ = readFloatLE(data, pos); pos += 4;
        float maxZ = readFloatLE(data, pos); pos += 4;
        float wheelTrackX = readFloatLE(data, pos); pos += 4;
        float frontWheelZ = readFloatLE(data, pos); pos += 4;
        float rearWheelZ = readFloatLE(data, pos); pos += 4;
        float wheelRadius = readFloatLE(data, pos); pos += 4;
        int sectionCount = readIntLE(data, pos); pos += 4;
        if (sectionCount <= 0 || sectionCount > 16) return null;

        Pack pack = new Pack(minX, maxX, minY, maxY, minZ, maxZ,
                wheelTrackX, frontWheelZ, rearWheelZ, wheelRadius);

        for (int s = 0; s < sectionCount; s++) {
            if (pos + 4 > data.length) return null;
            int triCount = readIntLE(data, pos); pos += 4;
            if (triCount < 0 || triCount > 200000) return null;
            int needed = triCount + triCount * 3 * 14;
            if (pos + needed > data.length) return null;

            byte[] regions = new byte[triCount];
            if (triCount > 0) {
                System.arraycopy(data, pos, regions, 0, triCount);
                pos += triCount;
            }
            float[] verts = new float[triCount * 3 * STRIDE];
            int out = 0;
            for (int v = 0; v < triCount * 3; v++) {
                float px = readShortLE(data, pos) / 2000f; pos += 2;
                float py = readShortLE(data, pos) / 2000f; pos += 2;
                float pz = readShortLE(data, pos) / 2000f; pos += 2;
                float nx = data[pos++] / 127f;
                float ny = data[pos++] / 127f;
                float nz = data[pos++] / 127f;
                float r = (data[pos++] & 0xFF) / 255f;
                float g = (data[pos++] & 0xFF) / 255f;
                float b = (data[pos++] & 0xFF) / 255f;
                float a = (data[pos++] & 0xFF) / 255f;
                int gb = data[pos++] & 0xFF;
                float gloss = gb >= 250 ? 2.0f : (gb / 200f);

                verts[out++] = px; verts[out++] = py; verts[out++] = pz;
                verts[out++] = nx; verts[out++] = ny; verts[out++] = nz;
                verts[out++] = r; verts[out++] = g; verts[out++] = b; verts[out++] = a;
                verts[out++] = gloss;
            }
            if (s < SECTION_COUNT) {
                pack.sectionRegions[s] = regions;
                pack.sectionVertices[s] = verts;
            }
        }
        return pack;
    }

    /** Extracts triangles matching a target region (or excluding bumpers/panels), optionally centered. */
    public static float[] filterByRegion(float[] verts, byte[] regions, int targetRegion,
                                         boolean recenter, float cx, float cy, float cz) {
        if (verts == null || regions == null || regions.length == 0) return new float[0];
        int match = 0;
        for (int t = 0; t < regions.length; t++) {
            if (regions[t] == targetRegion) match++;
        }
        if (match == 0) return new float[0];
        float[] out = new float[match * 3 * STRIDE];
        int o = 0;
        for (int t = 0; t < regions.length; t++) {
            if (regions[t] != targetRegion) continue;
            int src = t * 3 * STRIDE;
            System.arraycopy(verts, src, out, o, 3 * STRIDE);
            if (recenter) {
                for (int k = 0; k < 3; k++) {
                    out[o + k * STRIDE] -= cx;
                    out[o + k * STRIDE + 1] -= cy;
                    out[o + k * STRIDE + 2] -= cz;
                }
            }
            o += 3 * STRIDE;
        }
        return out;
    }

    /** Filters out front/rear bumper regions (4 & 5) from the main deformable shell. */
    public static float[] filterShellWithoutBumpers(float[] verts, byte[] regions, byte[][] outRegions) {
        if (verts == null || regions == null || regions.length == 0) {
            outRegions[0] = new byte[0];
            return new float[0];
        }
        int keep = 0;
        for (int t = 0; t < regions.length; t++) {
            if (regions[t] != REG_FRONT_BUMPER && regions[t] != REG_REAR_BUMPER) keep++;
        }
        float[] out = new float[keep * 3 * STRIDE];
        byte[] outReg = new byte[keep];
        int o = 0, rIdx = 0;
        for (int t = 0; t < regions.length; t++) {
            byte reg = regions[t];
            if (reg == REG_FRONT_BUMPER || reg == REG_REAR_BUMPER) continue;
            System.arraycopy(verts, t * 3 * STRIDE, out, o, 3 * STRIDE);
            outReg[rIdx++] = reg;
            o += 3 * STRIDE;
        }
        outRegions[0] = outReg;
        return out;
    }

    /** Selects triangles in front of the windshield sill so cockpit view sees the real deformable hood. */
    public static float[] filterCockpitFront(float[] verts, byte[] regions, float maxZ, float maxY,
                                             byte[][] outRegions) {
        if (verts == null || regions == null || regions.length == 0) {
            outRegions[0] = new byte[0];
            return new float[0];
        }
        int keep = 0;
        for (int t = 0; t < regions.length; t++) {
            if (regions[t] == REG_FRONT_BUMPER || regions[t] == REG_REAR_BUMPER) continue;
            int i = t * 3 * STRIDE;
            float cz = (verts[i + 2] + verts[i + STRIDE + 2] + verts[i + STRIDE * 2 + 2]) / 3f;
            float cy = (verts[i + 1] + verts[i + STRIDE + 1] + verts[i + STRIDE * 2 + 1]) / 3f;
            if (cz < maxZ && cy < maxY) keep++;
        }
        float[] out = new float[keep * 3 * STRIDE];
        byte[] outReg = new byte[keep];
        int o = 0, rIdx = 0;
        for (int t = 0; t < regions.length; t++) {
            byte reg = regions[t];
            if (reg == REG_FRONT_BUMPER || reg == REG_REAR_BUMPER) continue;
            int i = t * 3 * STRIDE;
            float cz = (verts[i + 2] + verts[i + STRIDE + 2] + verts[i + STRIDE * 2 + 2]) / 3f;
            float cy = (verts[i + 1] + verts[i + STRIDE + 1] + verts[i + STRIDE * 2 + 1]) / 3f;
            if (cz < maxZ && cy < maxY) {
                System.arraycopy(verts, i, out, o, 3 * STRIDE);
                outReg[rIdx++] = reg;
                o += 3 * STRIDE;
            }
        }
        outRegions[0] = outReg;
        return out;
    }

    /** Concatenates two vertex arrays (e.g., painted bumper shell + trim bumper lip). */
    public static float[] concat(float[] a, float[] b) {
        if (a == null || a.length == 0) return b == null ? new float[0] : b;
        if (b == null || b.length == 0) return a;
        float[] out = new float[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    private static int readIntLE(byte[] b, int o) {
        return (b[o] & 0xFF)
                | ((b[o + 1] & 0xFF) << 8)
                | ((b[o + 2] & 0xFF) << 16)
                | ((b[o + 3] & 0xFF) << 24);
    }

    private static short readShortLE(byte[] b, int o) {
        return (short) ((b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8));
    }

    private static float readFloatLE(byte[] b, int o) {
        return Float.intBitsToFloat(readIntLE(b, o));
    }
}
