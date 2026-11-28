package com.impactvalley.mobile;

/** Reproducible highway traffic audit; run as a plain Java main class. */
public final class TrafficLongRunProbe {
    private static final float DT = 1f / 60f;

    public static void main(String[] args) {
        int seconds = args.length == 0 ? 160 : Integer.parseInt(args[0]);
        if (seconds < 160 || seconds > 3600)
            throw new IllegalArgumentException("duration must be 160..3600 seconds");
        runDrive("south", 1200f, -37f, seconds);
        runDrive("north", -1200f, 37f, seconds);
    }

    private static void runDrive(String name, float startZ, float playerVz, int seconds) {
        TrafficPlanner planner = new TrafficPlanner(20);
        float[] southInner = {-390f, -220f, -60f, 100f, 260f, 420f};
        float[] southOuter = {-380f, -265f, 265f, 380f};
        float[] northInner = {-420f, -260f, -100f, 60f, 220f, 390f};
        float[] northOuter = {-390f, -270f, 270f, 390f};
        int index = 0;
        for (float z : southInner) planner.configure(index, 3f, z, -1, 0, index++);
        for (float z : southOuter) planner.configure(index, 8.5f, z, -1, 1, index++);
        for (float z : northInner) planner.configure(index, -3f, z, 1, 0, index++);
        for (float z : northOuter) planner.configure(index, -8.5f, z, 1, 1, index++);

        int recycles = 0, laneChanges = 0, mergeEntries = 0, offPavement = 0;
        int minNearby = Integer.MAX_VALUE;
        int minWithinFrameAllowance = Integer.MAX_VALUE;
        int lowNearbyTicks = 0, lowNearbyEpisodes = 0, longestLowNearbyTicks = 0;
        int currentLowNearbyTicks = 0;
        float largestBoundaryOvershoot = 0f;
        float minGap = Float.POSITIVE_INFINITY, minPavement = Float.POSITIVE_INFINITY;
        float playerZ = startZ;
        float playerX = playerVz < 0f ? 3f : -3f;
        int[] previousRecycle = new int[20];
        float[] previousTarget = new float[20];
        for (int i = 0; i < 20; i++) previousTarget[i] = planner.vehicles[i].targetLaneX;
        for (int tick = 0; tick < 60 * seconds; tick++) {
            playerZ += playerVz * DT;
            planner.step(DT, playerX, playerZ, 0f, playerVz);
            int nearby = 0, withinFrameAllowance = 0;
            // Streaming runs before movement. One 60 Hz step can carry a car
            // slightly past the radius before it is recycled next step.
            float frameAllowance = (Math.abs(playerVz) + 42f) * DT + .05f;
            for (int i = 0; i < 20; i++) {
                TrafficPlanner.Vehicle car = planner.vehicles[i];
                if (!car.active || !Float.isFinite(car.x) || !Float.isFinite(car.z))
                    throw new AssertionError("inactive/nonfinite car " + i + " tick " + tick);
                float streamDistance = Math.abs(car.z - playerZ);
                if (streamDistance < TrafficPlanner.STREAM_RADIUS) nearby++;
                else largestBoundaryOvershoot = Math.max(largestBoundaryOvershoot,
                        streamDistance - TrafficPlanner.STREAM_RADIUS);
                if (streamDistance < TrafficPlanner.STREAM_RADIUS + frameAllowance)
                    withinFrameAllowance++;
                float pavement = RoadNetwork.highwayHalfWidth(car.z) - Math.abs(car.x) - 1.05f;
                minPavement = Math.min(minPavement, pavement);
                if (pavement < -.1f) offPavement++;
                int newRecycles = car.recycleCount();
                recycles += newRecycles - previousRecycle[i];
                previousRecycle[i] = newRecycles;
                if (Math.abs(previousTarget[i] - car.targetLaneX) > 1f) {
                    laneChanges++;
                    if (Math.abs(car.z) < TrafficPlanner.MERGE_START
                            && Math.abs(car.targetLaneX) < 4f) mergeEntries++;
                }
                previousTarget[i] = car.targetLaneX;
                for (int j = i + 1; j < 20; j++) {
                    TrafficPlanner.Vehicle other = planner.vehicles[j];
                    if (other.direction != car.direction || Math.abs(other.x - car.x) > 2.05f)
                        continue;
                    minGap = Math.min(minGap, Math.abs(other.z - car.z));
                }
            }
            minNearby = Math.min(minNearby, nearby);
            minWithinFrameAllowance = Math.min(minWithinFrameAllowance,
                    withinFrameAllowance);
            if (nearby < 19) {
                lowNearbyTicks++;
                if (currentLowNearbyTicks++ == 0) lowNearbyEpisodes++;
                longestLowNearbyTicks = Math.max(longestLowNearbyTicks,
                        currentLowNearbyTicks);
                if (lowNearbyEpisodes <= 5 && currentLowNearbyTicks == 1) {
                    System.out.printf("%s stream dip tick=%d t=%.3f playerZ=%.2f nearby=%d outside:",
                            name, tick, tick * DT, playerZ, nearby);
                    for (int i = 0; i < 20; i++) {
                        TrafficPlanner.Vehicle car = planner.vehicles[i];
                        float distance = Math.abs(car.z - playerZ);
                        if (distance >= TrafficPlanner.STREAM_RADIUS)
                            System.out.printf(" %d(%.3f m,speed=%.2f)",
                                    i, distance, car.forwardSpeed());
                    }
                    System.out.println();
                }
            } else currentLowNearbyTicks = 0;
        }
        System.out.printf("%s: player=%.0f..%.0f m cars=20 minNearby=%d "
                        + "minFrameBuffered=%d lowTicks=%d "
                        + "lowEpisodes=%d longestLowTicks=%d maxOvershoot=%.3f m recycles=%d "
                        + "laneChanges=%d mergeEntries=%d minGap=%.2f m "
                        + "minPavement=%.2f m offPavementSamples=%d%n",
                name, startZ, playerZ, minNearby, minWithinFrameAllowance,
                lowNearbyTicks,
                lowNearbyEpisodes, longestLowNearbyTicks, largestBoundaryOvershoot,
                recycles, laneChanges, mergeEntries,
                minGap, minPavement, offPavement);
        check(minNearby >= 18 && minWithinFrameAllowance == 20
                        && longestLowNearbyTicks <= 1,
                "traffic should remain streamed within one movement frame");
        check(recycles > 100, "the long drive should exercise repeated recycling");
        check(laneChanges > 40 && mergeEntries > 0,
                "highway traffic should use both lanes and merge through the junction");
        check(minGap > 5f, "same-lane traffic should preserve body clearance");
        check(offPavement == 0, "highway cars should stay wholly on the pavement");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
