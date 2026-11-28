package com.impactvalley.mobile;

/** Repeatable JVM timing harness for the road queries used in a physics frame. */
public final class RoadNetworkQueryBenchmark {
    private static final int POINTS = 4096;
    private static final int LOOPS = 30;
    private static final float[] highwayX = new float[POINTS];
    private static final float[] highwayZ = new float[POINTS];
    private static final float[] junctionX = new float[POINTS];
    private static final float[] junctionZ = new float[POINTS];
    private static final float[] junctionCenters = {
            0f, -1510f, -184f, -800f, -175f, -620f, 0f, -620f,
            145f, -620f, 145f, -380f, 145f, 0f, 80f, 0f,
            0f, 270f, 191f, -65f, -181f, -475f, 200f, -1080f
    };
    private static volatile double blackhole;

    static {
        int seed = 0x5A17C9E3;
        for (int i = 0; i < POINTS; i++) {
            seed = seed * 1664525 + 1013904223;
            float fractionX = ((seed >>> 8) & 0xffff) / 65535f;
            seed = seed * 1664525 + 1013904223;
            float fractionZ = ((seed >>> 8) & 0xffff) / 65535f;
            highwayX[i] = -7f + 14f * fractionX;
            highwayZ[i] = -2500f + 5000f * fractionZ;
            int center = (i % (junctionCenters.length / 2)) * 2;
            junctionX[i] = junctionCenters[center] - 16f + 32f * fractionX;
            junctionZ[i] = junctionCenters[center + 1] - 16f + 32f * fractionZ;
        }
    }

    private RoadNetworkQueryBenchmark() {
    }

    public static void main(String[] args) {
        if (args.length > 0 && "fingerprint".equals(args[0])) {
            printFingerprint();
            return;
        }
        for (int scenario = 0; scenario < 2; scenario++) {
            float[] xs = scenario == 0 ? highwayX : junctionX;
            float[] zs = scenario == 0 ? highwayZ : junctionZ;
            String label = scenario == 0 ? "highway" : "junctions";
            for (int query = 0; query < 4; query++) {
                for (int warm = 0; warm < 3; warm++) blackhole = run(query, xs, zs);
                long[] nanos = new long[5];
                double result = 0;
                for (int trial = 0; trial < nanos.length; trial++) {
                    long start = System.nanoTime();
                    result = run(query, xs, zs);
                    nanos[trial] = System.nanoTime() - start;
                    blackhole = result;
                }
                java.util.Arrays.sort(nanos);
                double nanosPerQuery = nanos[nanos.length / 2]
                        / (double) (POINTS * LOOPS);
                System.out.printf("%s %s %.1f ns/query checksum %.8f%n",
                        label, queryName(query), nanosPerQuery, result);
            }
        }
    }

    private static void printFingerprint() {
        long hash = 0xcbf29ce484222325L;
        RoadNetwork.SurfaceMix mix = new RoadNetwork.SurfaceMix();
        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        int checked = 0;
        for (int scenario = 0; scenario < 3; scenario++) {
            float[] xs = scenario == 0 ? highwayX : junctionX;
            float[] zs = scenario == 0 ? highwayZ : junctionZ;
            for (int i = 0; i < POINTS; i++) {
                float x = xs[i], z = zs[i];
                if (scenario == 2) {
                    // Cover both sides of the streamed highway's narrow shoulder fade.
                    float side = (i & 1) == 0 ? -1f : 1f;
                    x = side * (RoadNetwork.highwayHalfWidth(z)
                            + (i % 53 - 26) * .14f);
                }
                float y = z > -650f && z < -590f && Math.abs(x) < 140f
                        && (i & 1) == 0 ? 8f : 1.075f;
                hash = add(hash, RoadNetwork.asphaltBlend(x, z));
                hash = add(hash, RoadNetwork.gravelBlend(x, z));
                hash = add(hash, RoadNetwork.surfaceGrip(x, z, y));
                hash = add(hash, RoadNetwork.drivingSurfaceHeight(x, z, y));
                hash = add(hash, RoadNetwork.roadKind(x, z, y));
                RoadNetwork.sampleSurface(x, z, mix);
                hash = add(hash, mix.asphaltBlend);
                hash = add(hash, mix.gravelBlend);
                hash = add(hash, mix.grassBlend);
                hash = add(hash, mix.dryGrip);
                RoadNetwork.sample(x, z, y, sample);
                hash = add(hash, sample.kind);
                hash = add(hash, sample.height);
                hash = add(hash, sample.edgeDistance);
                hash = add(hash, sample.asphaltBlend);
                hash = add(hash, sample.grip);
                hash = add(hash, sample.offroadBlend);
                checked++;
            }
        }
        System.out.printf("geometry fingerprint %016x over %d positions%n",
                hash, checked);
    }

    private static long add(long hash, float value) {
        return (hash ^ Float.floatToIntBits(value)) * 0x100000001b3L;
    }

    private static long add(long hash, int value) {
        return (hash ^ value) * 0x100000001b3L;
    }

    private static double run(int query, float[] xs, float[] zs) {
        RoadNetwork.SurfaceMix mix = new RoadNetwork.SurfaceMix();
        double sum = 0;
        for (int loop = 0; loop < LOOPS; loop++) {
            for (int i = 0; i < POINTS; i++) {
                float x = xs[i], z = zs[i];
                if (query == 0) {
                    RoadNetwork.sampleSurface(x, z, mix);
                    sum += mix.asphaltBlend + 2.0 * mix.gravelBlend
                            + 3.0 * mix.grassBlend + 4.0 * mix.dryGrip;
                } else if (query == 1) {
                    sum += RoadNetwork.drivingSurfaceHeight(x, z, 1.075f);
                } else if (query == 2) {
                    sum += RoadNetwork.asphaltBlend(x, z);
                } else {
                    sum += RoadNetwork.roadKind(x, z, 1.075f);
                }
            }
        }
        return sum;
    }

    private static String queryName(int query) {
        switch (query) {
            case 0: return "sampleSurface";
            case 1: return "drivingSurfaceHeight";
            case 2: return "asphaltBlend";
            default: return "roadKind";
        }
    }
}
