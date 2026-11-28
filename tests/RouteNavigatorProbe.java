package com.impactvalley.mobile;

/** Full driveable-line audit for every map start and destination. */
public final class RouteNavigatorProbe {
    private static final String[] START_NAMES = {
            "facility", "north highway", "south highway", "rest area",
            "scenic road", "bridge deck", "bridge underpass",
            "far north highway", "far south highway", "launch ramp",
            "north frontage"
    };

    private RouteNavigatorProbe() {
    }

    public static void main(String[] args) {
        float[] startsX = {0f, -3.3f, 3.3f, RoadNetwork.parkingStallX(3),
                RoadNetwork.routePointX(7, 10), RoadNetwork.routePointX(5, 5),
                0f, 0f, 0f, -23f, 145f};
        float[] startsZ = {15f, 320f, -355f, RoadNetwork.parkingStallZ(3),
                RoadNetwork.routePointZ(7, 10), RoadNetwork.routePointZ(5, 5),
                RoadNetwork.BRIDGE_Z, 2500f, -2500f, -45.5f, 1100f};
        RouteNavigator navigator = new RouteNavigator();
        int disconnected = 0, offroad = 0, rampProfiles = 0;
        int unexpectedHeight = 0, stalled = 0;
        float maximumTailGap = 0f, maximumDistanceJump = 0f;
        for (int start = 0; start < startsX.length; start++) {
            float x = startsX[start], z = startsZ[start];
            float deck = RoadNetwork.bridgeDeckHeight(x, z);
            float startY = (start == 6 || Float.isNaN(deck)
                    ? RoadNetwork.terrainHeight(x, z) : deck) + 1.075f;
            for (int destination = 0; destination < RouteNavigator.destinationCount(); destination++) {
                RouteNavigator.Destination goal = RouteNavigator.destination(destination);
                if (!navigator.plan(x, z, startY, destination)) {
                    disconnected++;
                    System.out.printf("DISCONNECTED %s -> %s%n", START_NAMES[start], goal.name);
                    continue;
                }
                float worstEdge = Float.NEGATIVE_INFINITY, worstHeight = 0f;
                float worstEdgeX = 0f, worstEdgeZ = 0f;
                float worstHeightX = 0f, worstHeightZ = 0f;
                float previousX = x, previousZ = z, previousY = startY - 1.075f;
                float initialDistance = navigator.distanceRemainingMetres();
                float finalDistance = initialDistance;
                float lastX = navigator.waypointX(navigator.waypointCount() - 1);
                float lastZ = navigator.waypointZ(navigator.waypointCount() - 1);
                float tailGap = (float) Math.hypot(goal.x - lastX, goal.z - lastZ);
                maximumTailGap = Math.max(maximumTailGap, tailGap);
                float worstDistanceIncrease = 0f;
                int samples = 0;
                for (int point = 0; point <= navigator.waypointCount(); point++) {
                    float nextX = point == navigator.waypointCount()
                            ? goal.x : navigator.waypointX(point);
                    float nextZ = point == navigator.waypointCount()
                            ? goal.z : navigator.waypointZ(point);
                    float nextY = point == navigator.waypointCount()
                            ? goal.y : navigator.waypointY(point);
                    float segment = (float) Math.hypot(nextX - previousX,
                            nextZ - previousZ);
                    int slices = Math.max(1, (int) Math.ceil(segment / 2f));
                    for (int slice = 1; slice <= slices; slice++) {
                        float t = slice / (float) slices;
                        float sx = previousX + (nextX - previousX) * t;
                        float sz = previousZ + (nextZ - previousZ) * t;
                        float sy = previousY + (nextY - previousY) * t;
                        float edge = RoadNetwork.roadEdgeDistance(sx, sz);
                        float actualY = RoadNetwork.drivingSurfaceHeight(sx, sz,
                                sy + 1.075f);
                        float heightError = Math.abs(actualY - sy);
                        if (edge > worstEdge) {
                            worstEdge = edge;
                            worstEdgeX = sx;
                            worstEdgeZ = sz;
                        }
                        if (heightError > worstHeight) {
                            worstHeight = heightError;
                            worstHeightX = sx;
                            worstHeightZ = sz;
                        }
                        navigator.update(sx, sz, sy + 1.075f, 0f);
                        worstDistanceIncrease = Math.max(worstDistanceIncrease,
                                navigator.distanceRemainingMetres() - finalDistance);
                        finalDistance = navigator.distanceRemainingMetres();
                        samples++;
                    }
                    previousX = nextX;
                    previousZ = nextZ;
                    previousY = nextY;
                }
                if (!navigator.hasArrived() || finalDistance != 0f) stalled++;
                maximumDistanceJump = Math.max(maximumDistanceJump, worstDistanceIncrease);
                if (worstEdge > 1.5f) offroad++;
                if (worstHeight > 1.4f) {
                    if (worstHeightX > -27f && worstHeightX < -18f
                            && worstHeightZ > -55f && worstHeightZ < -34f)
                        rampProfiles++;
                    else unexpectedHeight++;
                }
                System.out.printf("%s -> %s: %d waypoints %d samples, %.0f m, "
                                + "edge %.2f at (%.1f,%.1f), height %.2f at (%.1f,%.1f), "
                                + "distance jump %.1f, tail %.1f, arrived %b%n",
                        START_NAMES[start], goal.name, navigator.waypointCount(),
                        samples, initialDistance, worstEdge, worstEdgeX,
                        worstEdgeZ, worstHeight, worstHeightX, worstHeightZ,
                        worstDistanceIncrease, tailGap, navigator.hasArrived());
            }
        }
        System.out.printf("SUMMARY disconnected=%d offroad=%d rampProfile=%d "
                        + "unexpectedHeight=%d stalled=%d maxTailGap=%.1f "
                        + "maxDistanceJump=%.1f%n",
                disconnected, offroad, rampProfiles, unexpectedHeight, stalled,
                maximumTailGap, maximumDistanceJump);
        navigator.plan(0f, 15f, 1.075f, 1);
        navigator.update(145f, -320f, 1.075f, (float) Math.PI);
        System.out.printf("ALTERNATE facility-to-rest via south sweeper at service road: "
                        + "%s target (%.0f,%.0f) remaining %.0f m%n",
                navigator.instruction(), navigator.nextWaypointX(),
                navigator.nextWaypointZ(), navigator.distanceRemainingMetres());
        if (disconnected != 0 || offroad != 0 || unexpectedHeight != 0 || stalled != 0)
            throw new AssertionError("A mapped start has a disconnected, offroad, "
                    + "or stalled destination route");
    }
}
