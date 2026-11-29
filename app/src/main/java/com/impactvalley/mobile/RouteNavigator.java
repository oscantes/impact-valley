package com.impactvalley.mobile;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Road-graph directions for the proving ground. The graph is built once from
 * the same centerline coordinates used by physics and rendering, subdivided to
 * ~20 m spacing and split at exact road junctions so routes and 3D trails stay
 * locked to drivable road centerlines. Elevation matching keeps the county
 * bridge deck separate from the highway passing beneath it.
 */
public final class RouteNavigator {
    public static final class Destination {
        public final String name;
        public final float x, z, y;

        private Destination(String name, float x, float z, float y) {
            this.name = name;
            this.x = x;
            this.z = z;
            this.y = y;
        }
    }

    private static final Destination[] DESTINATIONS = {
            new Destination("CRASH FACILITY", 0f, 15f,
                    RoadNetwork.terrainHeight(0f, 15f)),
            new Destination("REST AREA", RoadNetwork.REST_X,
                    RoadNetwork.REST_Z, RoadNetwork.terrainHeight(
                            RoadNetwork.REST_X, RoadNetwork.REST_Z)),
            new Destination("COUNTY BRIDGE", 0f, RoadNetwork.BRIDGE_Z,
                    RoadNetwork.BRIDGE_CLEARANCE),
            new Destination("WEST SCENIC", -165f, -350f,
                    RoadNetwork.terrainHeight(-165f, -350f)),
            new Destination("GRAVEL TRAIL", -70f, -245f,
                    RoadNetwork.terrainHeight(-70f, -245f)),
            new Destination("EAST SERVICE", 145f, -320f,
                    RoadNetwork.terrainHeight(145f, -320f)),
            new Destination("SOUTH BYPASS", 193f, -1170f,
                    RoadNetwork.terrainHeight(193f, -1170f)),
            new Destination("WEST HILLS", -150f, -970f,
                    RoadNetwork.terrainHeight(-150f, -970f)),
            new Destination("NORTH HIGHWAY", 0f, 780f,
                    RoadNetwork.terrainHeight(0f, 780f)),
            new Destination("NORTH FRONTAGE", 145f, 1100f,
                    RoadNetwork.terrainHeight(145f, 1100f))
    };

    private static final class Point {
        final float x, y, z;
        final int road;

        Point(float x, float y, float z, int road) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.road = road;
        }
    }

    private static final class RawSegment {
        final int a, b;
        final int road;
        final float penalty;
        ArrayList<Float> splits;

        RawSegment(int a, int b, int road, float penalty) {
            this.a = a;
            this.b = b;
            this.road = road;
            this.penalty = penalty;
        }

        void addSplit(float t) {
            if (splits == null) splits = new ArrayList<>(2);
            for (int i = 0; i < splits.size(); i++) {
                if (Math.abs(splits.get(i) - t) < 0.04f) return;
            }
            splits.add(t);
        }
    }

    private static final class Graph {
        static final int HIGHWAY_MIN_Z = -2100;
        static final int HIGHWAY_MAX_Z = 2100;
        final Point[] points;
        final int[][] adjNode;
        final float[][] adjCost;
        final int[] segA;
        final int[] segB;
        final int highwayCount;
        final int lotNode;

        Graph() {
            ArrayList<Point> nodes = new ArrayList<>();
            ArrayList<RawSegment> rawSegments = new ArrayList<>();

            // 1. Streamed highway centerline nodes every 20 m
            for (int z = HIGHWAY_MIN_Z; z <= HIGHWAY_MAX_Z; z += 20) {
                nodes.add(new Point(0f, RoadNetwork.terrainHeight(0f, z),
                        z, RoadNetwork.HIGHWAY));
            }
            highwayCount = nodes.size();
            for (int i = 0; i + 1 < highwayCount; i++) {
                rawSegments.add(new RawSegment(i, i + 1, RoadNetwork.HIGHWAY, 1f));
            }

            // 2. Indexed road routes, subdivided to ~20 m spacing so long straight
            // streets and boulevards never force diagonal cuts across blocks.
            int restAccessEnd = -1;
            for (int route = 0; route < RoadNetwork.routeCount(); route++) {
                int kind = RoadNetwork.routeKind(route);
                float penalty = RoadNetwork.routeSurface(route)
                        == RoadNetwork.SURFACE_GRAVEL ? 1.23f : 1f;
                int ptCount = RoadNetwork.routePointCount(route);
                int prevIdx = -1;
                for (int i = 0; i < ptCount; i++) {
                    float px = RoadNetwork.routePointX(route, i);
                    float py = RoadNetwork.routePointHeight(route, i);
                    float pz = RoadNetwork.routePointZ(route, i);
                    if (prevIdx >= 0) {
                        Point prev = nodes.get(prevIdx);
                        float dist = (float) Math.hypot(px - prev.x, pz - prev.z);
                        int steps = Math.max(1, (int) Math.ceil(dist / 20f));
                        for (int s = 1; s < steps; s++) {
                            float t = s / (float) steps;
                            float ix = prev.x + (px - prev.x) * t;
                            float iz = prev.z + (pz - prev.z) * t;
                            float iy = sampleRouteHeight(kind, ix, iz);
                            int midIdx = nodes.size();
                            nodes.add(new Point(ix, iy, iz, kind));
                            rawSegments.add(new RawSegment(prevIdx, midIdx, kind, penalty));
                            prevIdx = midIdx;
                        }
                    }
                    int curIdx = nodes.size();
                    nodes.add(new Point(px, py, pz, kind));
                    if (prevIdx >= 0) {
                        rawSegments.add(new RawSegment(prevIdx, curIdx, kind, penalty));
                    }
                    prevIdx = curIdx;
                }
                if (kind == RoadNetwork.REST_ACCESS) restAccessEnd = prevIdx;
            }

            lotNode = nodes.size();
            nodes.add(new Point(RoadNetwork.REST_X,
                    RoadNetwork.terrainHeight(RoadNetwork.REST_X, RoadNetwork.REST_Z),
                    RoadNetwork.REST_Z, RoadNetwork.REST_AREA));

            // 3. Detect where any road vertex meets the interior of another road's
            // segment (e.g. T-junctions like WEST_SPUR x FACILITY_CROSS or
            // REST_ACCESS x EAST_SERVICE) and record exact split parameters.
            int baseCount = nodes.size();
            for (int i = 0; i < baseCount; i++) {
                Point p = nodes.get(i);
                for (int s = 0; s < rawSegments.size(); s++) {
                    RawSegment seg = rawSegments.get(s);
                    if (p.road == seg.road) continue;
                    Point a = nodes.get(seg.a);
                    Point b = nodes.get(seg.b);
                    float dx = b.x - a.x, dz = b.z - a.z;
                    float len2 = dx * dx + dz * dz;
                    if (len2 < 0.001f) continue;
                    float t = clamp(((p.x - a.x) * dx + (p.z - a.z) * dz) / len2, 0f, 1f);
                    float offX = p.x - (a.x + dx * t);
                    float offZ = p.z - (a.z + dz * t);
                    if (offX * offX + offZ * offZ > 36f) continue;
                    float segY = a.y + (b.y - a.y) * t;
                    if (Math.abs(p.y - segY) > 1.25f) continue;
                    if (t > 0.08f && t < 0.92f) {
                        seg.addSplit(t);
                    }
                }
            }

            // 4. Materialize split road segments into final segment list
            ArrayList<int[]> finalSegs = new ArrayList<>(rawSegments.size() + 32);
            ArrayList<Float> finalPenalties = new ArrayList<>(rawSegments.size() + 32);
            for (int s = 0; s < rawSegments.size(); s++) {
                RawSegment seg = rawSegments.get(s);
                if (seg.splits == null || seg.splits.isEmpty()) {
                    finalSegs.add(new int[]{seg.a, seg.b});
                    finalPenalties.add(seg.penalty);
                } else {
                    float[] ts = new float[seg.splits.size()];
                    for (int k = 0; k < ts.length; k++) ts[k] = seg.splits.get(k);
                    Arrays.sort(ts);
                    Point a = nodes.get(seg.a);
                    Point b = nodes.get(seg.b);
                    int prev = seg.a;
                    for (int k = 0; k < ts.length; k++) {
                        float t = ts[k];
                        float ix = a.x + (b.x - a.x) * t;
                        float iz = a.z + (b.z - a.z) * t;
                        float iy = sampleRouteHeight(seg.road, ix, iz);
                        int splitIdx = nodes.size();
                        nodes.add(new Point(ix, iy, iz, seg.road));
                        finalSegs.add(new int[]{prev, splitIdx});
                        finalPenalties.add(seg.penalty);
                        prev = splitIdx;
                    }
                    finalSegs.add(new int[]{prev, seg.b});
                    finalPenalties.add(seg.penalty);
                }
            }

            points = nodes.toArray(new Point[0]);
            int count = points.length;
            segA = new int[finalSegs.size()];
            segB = new int[finalSegs.size()];

            @SuppressWarnings("unchecked")
            ArrayList<Integer>[] nb = new ArrayList[count];
            @SuppressWarnings("unchecked")
            ArrayList<Float>[] nc = new ArrayList[count];
            for (int i = 0; i < count; i++) {
                nb[i] = new ArrayList<>(4);
                nc[i] = new ArrayList<>(4);
            }

            // Wire road-centerline segments
            for (int s = 0; s < finalSegs.size(); s++) {
                int a = finalSegs.get(s)[0];
                int b = finalSegs.get(s)[1];
                segA[s] = a;
                segB[s] = b;
                addEdge(nb, nc, a, b, distance(points[a], points[b]) * finalPenalties.get(s));
            }

            // 5. Wire cross-road junctions between vertices of different road kinds
            // matching both horizontal proximity and elevation (keeping the raised
            // bridge deck disconnected from the highway underpass).
            for (int i = 0; i < count; i++) {
                Point a = points[i];
                for (int j = i + 1; j < count; j++) {
                    Point b = points[j];
                    if (a.road == b.road) continue;
                    float dx = a.x - b.x;
                    if (Math.abs(dx) > 6.5f) continue;
                    float dz = a.z - b.z;
                    if (Math.abs(dz) > 6.5f) continue;
                    float d2 = dx * dx + dz * dz;
                    if (d2 > 42.25f) continue;
                    if (Math.abs(a.y - b.y) > 1.25f) continue;
                    addEdge(nb, nc, i, j, (float) Math.sqrt(d2) + 0.5f);
                }
            }

            if (restAccessEnd >= 0) {
                addEdge(nb, nc, lotNode, restAccessEnd,
                        distance(points[lotNode], points[restAccessEnd]));
            }

            adjNode = new int[count][];
            adjCost = new float[count][];
            for (int i = 0; i < count; i++) {
                int deg = nb[i].size();
                adjNode[i] = new int[deg];
                adjCost[i] = new float[deg];
                for (int k = 0; k < deg; k++) {
                    adjNode[i][k] = nb[i].get(k);
                    adjCost[i][k] = nc[i].get(k);
                }
            }
        }

        private static float sampleRouteHeight(int roadKind, float x, float z) {
            if (roadKind == RoadNetwork.COUNTY_BRIDGE) {
                float deck = RoadNetwork.bridgeDeckHeight(x, z);
                if (!Float.isNaN(deck)) return deck;
            }
            return RoadNetwork.terrainHeight(x, z);
        }

        private static void addEdge(ArrayList<Integer>[] nb, ArrayList<Float>[] nc,
                                    int a, int b, float metres) {
            if (a == b) return;
            float cost = Math.max(0.1f, metres);
            addDirected(nb[a], nc[a], b, cost);
            addDirected(nb[b], nc[b], a, cost);
        }

        private static void addDirected(ArrayList<Integer> nodes, ArrayList<Float> costs,
                                        int target, float cost) {
            for (int i = 0; i < nodes.size(); i++) {
                if (nodes.get(i) == target) {
                    if (cost < costs.get(i)) costs.set(i, cost);
                    return;
                }
            }
            nodes.add(target);
            costs.add(cost);
        }

        boolean hasDirectEdge(int a, int b) {
            int[] neighbors = adjNode[a];
            for (int i = 0; i < neighbors.length; i++) {
                if (neighbors[i] == b) return true;
            }
            return false;
        }
    }

    private static final Graph GRAPH = new Graph();

    private final float[] shortest = new float[GRAPH.points.length];
    private final int[] previous = new int[GRAPH.points.length];
    private final boolean[] visited = new boolean[GRAPH.points.length];
    private final int[] path = new int[GRAPH.points.length];
    private int destinationIndex = -1;
    private boolean hasCustomGoal;
    private String customGoalName;
    private float customGoalX, customGoalY, customGoalZ;
    private int pathLength;
    private int activeIndex;
    private int next;
    private float anchorX, anchorY, anchorZ;
    private float distanceRemaining;
    private float playerX, playerZ, playerYaw;
    private float lastRouteCheckX, lastRouteCheckZ;
    private boolean arrived;

    public static int destinationCount() { return DESTINATIONS.length; }

    public static Destination destination(int index) {
        if (index < 0 || index >= DESTINATIONS.length)
            throw new IndexOutOfBoundsException("destination " + index);
        return DESTINATIONS[index];
    }

    public boolean hasRoute() { return (destinationIndex >= 0 || hasCustomGoal) && pathLength > 0; }

    public int destinationIndex() { return destinationIndex; }

    public String destinationName() {
        if (hasCustomGoal && customGoalName != null) return customGoalName;
        return destinationIndex < 0 ? "FREE DRIVE"
                : DESTINATIONS[destinationIndex].name;
    }

    public float destinationX() {
        return hasCustomGoal ? customGoalX
                : destinationIndex >= 0 ? DESTINATIONS[destinationIndex].x : Float.NaN;
    }

    public float destinationY() {
        return hasCustomGoal ? customGoalY
                : destinationIndex >= 0 ? DESTINATIONS[destinationIndex].y : Float.NaN;
    }

    public float destinationZ() {
        return hasCustomGoal ? customGoalZ
                : destinationIndex >= 0 ? DESTINATIONS[destinationIndex].z : Float.NaN;
    }

    public int waypointCount() { return pathLength; }

    /** Index of the first waypoint strictly ahead of the road-locked route start. */
    public int nextWaypointIndex() { return hasRoute() ? Math.min(activeIndex, pathLength - 1) : 0; }

    /** Road-locked starting coordinate for drawing the 3D trail and map polyline. */
    public float routeStartX() { return anchorX; }
    public float routeStartY() { return anchorY; }
    public float routeStartZ() { return anchorZ; }

    public float waypointX(int index) { return GRAPH.points[path[checkedPath(index)]].x; }

    public float waypointZ(int index) { return GRAPH.points[path[checkedPath(index)]].z; }

    public float waypointY(int index) { return GRAPH.points[path[checkedPath(index)]].y; }

    public float distanceRemainingMetres() { return distanceRemaining; }

    public boolean hasArrived() { return arrived; }

    public float nextWaypointX() {
        return hasRoute() ? GRAPH.points[path[Math.min(next, pathLength - 1)]].x
                : Float.NaN;
    }

    public float nextWaypointZ() {
        return hasRoute() ? GRAPH.points[path[Math.min(next, pathLength - 1)]].z
                : Float.NaN;
    }

    public void clear() {
        destinationIndex = -1;
        hasCustomGoal = false;
        customGoalName = null;
        pathLength = activeIndex = next = 0;
        distanceRemaining = 0f;
        arrived = false;
    }

    /** Finds a shortest drivable centerline route. Call on a new destination. */
    public boolean plan(float startX, float startZ, float startY, int destination) {
        Destination goal = destination(destination);
        if (!computePath(startX, startZ, startY, goal.x, goal.z, goal.y)) return false;
        destinationIndex = destination;
        hasCustomGoal = false;
        customGoalName = null;
        activeIndex = 0;
        next = 0;
        arrived = false;
        lastRouteCheckX = startX;
        lastRouteCheckZ = startZ;
        update(startX, startZ, startY, 0f);
        return true;
    }

    /** Finds a shortest drivable centerline route to any named map location. */
    public boolean planToPoint(float startX, float startZ, float startY,
                               String label, float goalX, float goalZ, float goalY) {
        if (!computePath(startX, startZ, startY, goalX, goalZ, goalY)) return false;
        destinationIndex = -1;
        hasCustomGoal = true;
        customGoalName = label == null ? "DESTINATION" : label;
        customGoalX = goalX;
        customGoalY = goalY;
        customGoalZ = goalZ;
        activeIndex = 0;
        next = 0;
        arrived = false;
        lastRouteCheckX = startX;
        lastRouteCheckZ = startZ;
        update(startX, startZ, startY, 0f);
        return true;
    }

    /** Replans the current active route from a new vehicle pose. */
    public void replan(float startX, float startZ, float startY, float yaw) {
        if (!hasRoute()) return;
        if (hasCustomGoal) {
            if (planToPoint(startX, startZ, startY, customGoalName,
                    customGoalX, customGoalZ, customGoalY)) {
                update(startX, startZ, startY, yaw);
            }
        } else if (destinationIndex >= 0) {
            if (plan(startX, startZ, startY, destinationIndex)) {
                update(startX, startZ, startY, yaw);
            }
        }
    }

    private boolean computePath(float startX, float startZ, float startY,
                                float goalX, float goalZ, float goalY) {
        float startGroundY = startY - 1.075f;
        int count = GRAPH.points.length;
        for (int i = 0; i < count; i++) {
            shortest[i] = Float.POSITIVE_INFINITY;
            previous[i] = -1;
            visited[i] = false;
        }

        // Seed Dijkstra from BOTH endpoints of the closest road segment to the car
        // (weighted by exact distance along that segment from the car's projection)
        // so the path immediately follows the road forward without backtracking.
        int bestSeg = nearestSegment(startX, startZ, startGroundY);
        int startA, startB;
        float costA, costB;
        if (bestSeg >= 0) {
            startA = GRAPH.segA[bestSeg];
            startB = GRAPH.segB[bestSeg];
            Point pa = GRAPH.points[startA];
            Point pb = GRAPH.points[startB];
            float dx = pb.x - pa.x, dz = pb.z - pa.z;
            float len2 = dx * dx + dz * dz;
            float t = len2 < 0.001f ? 0f
                    : clamp(((startX - pa.x) * dx + (startZ - pa.z) * dz) / len2, 0f, 1f);
            float segLen = distance(pa, pb);
            costA = t * segLen;
            costB = (1f - t) * segLen;
            shortest[startA] = costA;
            shortest[startB] = costB;
        } else {
            startA = startB = nearestNode(startX, startZ, startGroundY);
            shortest[startA] = 0f;
        }

        int goalNode = nearestNode(goalX, goalZ, goalY);

        for (int iteration = 0; iteration < count; iteration++) {
            int current = -1;
            float best = Float.POSITIVE_INFINITY;
            for (int i = 0; i < count; i++) {
                if (!visited[i] && shortest[i] < best) {
                    best = shortest[i];
                    current = i;
                }
            }
            if (current < 0 || current == goalNode) break;
            visited[current] = true;
            int[] neighbors = GRAPH.adjNode[current];
            float[] costs = GRAPH.adjCost[current];
            for (int k = 0; k < neighbors.length; k++) {
                int neighbor = neighbors[k];
                if (visited[neighbor]) continue;
                float candidate = best + costs[k];
                if (candidate < shortest[neighbor]) {
                    shortest[neighbor] = candidate;
                    previous[neighbor] = current;
                }
            }
        }
        if (!Float.isFinite(shortest[goalNode])) {
            clear();
            return false;
        }
        int cursor = goalNode;
        pathLength = 0;
        while (cursor >= 0 && pathLength < path.length) {
            path[pathLength++] = cursor;
            if (previous[cursor] < 0) break;
            cursor = previous[cursor];
        }
        if (cursor != startA && cursor != startB) {
            clear();
            return false;
        }
        for (int i = 0, half = pathLength / 2; i < half; i++) {
            int opposite = pathLength - i - 1;
            int temporary = path[i];
            path[i] = path[opposite];
            path[opposite] = temporary;
        }
        // Prepend the opposite endpoint of the starting road segment if the car sits
        // strictly between startA and startB, so the polyline always covers the road
        // directly underneath the vehicle for smooth road-locked projection.
        int first = path[0];
        if (startA != startB && pathLength < path.length) {
            int other = (first == startA) ? startB : startA;
            if (pathLength == 1 || path[1] != other) {
                Point pFirst = GRAPH.points[first];
                Point pOther = GRAPH.points[other];
                float dx = pFirst.x - pOther.x, dz = pFirst.z - pOther.z;
                float len2 = dx * dx + dz * dz;
                if (len2 > 0.5f) {
                    float t = ((startX - pOther.x) * dx + (startZ - pOther.z) * dz) / len2;
                    if (t > 0.05f && t < 0.95f) {
                        for (int i = pathLength; i > 0; i--) path[i] = path[i - 1];
                        path[0] = other;
                        pathLength++;
                    }
                }
            }
        }
        return true;
    }

    /** Updates road-locked trail anchor, remaining distance, and steering cue. */
    public void update(float x, float z, float y, float yaw) {
        if (!hasRoute()) return;
        playerX = x;
        playerZ = z;
        playerYaw = yaw;
        float groundY = y - 1.075f;
        float goalX = destinationX();
        float goalY = destinationY();
        float goalZ = destinationZ();
        float directDistance = (float) Math.hypot(x - goalX, z - goalZ);
        arrived = directDistance < 18f && Math.abs(groundY - goalY) < 2.3f;
        if (arrived) {
            distanceRemaining = 0f;
            anchorX = goalX;
            anchorY = goalY;
            anchorZ = goalZ;
            activeIndex = Math.max(0, pathLength - 1);
            next = activeIndex;
            return;
        }
        if (shouldReroute(x, z, y)) {
            if (hasCustomGoal) {
                if (planToPoint(x, z, y, customGoalName, customGoalX, customGoalZ, customGoalY))
                    playerYaw = yaw;
            } else {
                int goal = destinationIndex;
                if (plan(x, z, y, goal)) playerYaw = yaw;
            }
            return;
        }

        // Project the car onto the closest segment of the active route polyline so
        // the 3D trail and map lines ALWAYS remain locked to the road centerline.
        int bestSeg = 0;
        float bestT = 0f;
        float bestD2 = Float.POSITIVE_INFINITY;
        float projX = GRAPH.points[path[0]].x;
        float projY = GRAPH.points[path[0]].y;
        float projZ = GRAPH.points[path[0]].z;

        if (pathLength == 1) {
            Point p = GRAPH.points[path[0]];
            bestD2 = (x - p.x) * (x - p.x) + (z - p.z) * (z - p.z);
        } else {
            for (int i = 0; i + 1 < pathLength; i++) {
                Point a = GRAPH.points[path[i]];
                Point b = GRAPH.points[path[i + 1]];
                float dx = b.x - a.x, dz = b.z - a.z;
                float len2 = dx * dx + dz * dz;
                float t = len2 < 0.001f ? 0f
                        : clamp(((x - a.x) * dx + (z - a.z) * dz) / len2, 0f, 1f);
                float segY = a.y + (b.y - a.y) * t;
                float dy = groundY - segY;
                float px = a.x + dx * t;
                float pz = a.z + dz * t;
                float d2 = (x - px) * (x - px) + (z - pz) * (z - pz) + 180f * dy * dy;
                if (d2 < bestD2) {
                    bestD2 = d2;
                    bestSeg = i;
                    bestT = t;
                    projX = px;
                    projY = segY;
                    projZ = pz;
                }
            }
        }

        // If the driver is on the streamed highway past either graph end (z < -2100
        // or z > 2100), anchor cleanly on the highway centerline beside the car.
        float horizOff = (float) Math.hypot(x - projX, z - projZ);
        if (bestSeg == 0 && bestT <= 0.001f && horizOff > 12f
                && GRAPH.points[path[0]].road == RoadNetwork.HIGHWAY
                && Math.abs(x) <= RoadNetwork.highwayHalfWidth(z) + 4f) {
            anchorX = 0f;
            anchorY = RoadNetwork.terrainHeight(0f, z);
            anchorZ = z;
            activeIndex = 0;
        } else if (pathLength == 1) {
            anchorX = projX;
            anchorY = projY;
            anchorZ = projZ;
            activeIndex = 0;
        } else {
            anchorX = projX;
            anchorY = projY;
            anchorZ = projZ;
            activeIndex = (bestT >= 0.98f && bestSeg + 2 < pathLength)
                    ? bestSeg + 2 : bestSeg + 1;
        }

        // Choose a lookahead waypoint ~24 m ahead along the road polyline for smooth
        // turn-by-turn HUD arrow guidance without premature corner-cutting.
        float lookahead = 0f;
        int lookIdx = activeIndex;
        float lx = anchorX, lz = anchorZ;
        while (lookIdx < pathLength - 1) {
            Point p = GRAPH.points[path[lookIdx]];
            lookahead += (float) Math.hypot(p.x - lx, p.z - lz);
            lx = p.x;
            lz = p.z;
            if (lookahead >= 22f) break;
            lookIdx++;
        }
        next = Math.min(lookIdx, pathLength - 1);

        // Compute physical metres along the road polyline from the car to the goal.
        float entryDist = (float) Math.hypot(x - anchorX, z - anchorZ);
        distanceRemaining = (entryDist > 4f ? entryDist : 0f)
                + (float) Math.hypot(GRAPH.points[path[activeIndex]].x - anchorX,
                        GRAPH.points[path[activeIndex]].z - anchorZ);
        for (int i = activeIndex; i + 1 < pathLength; i++) {
            distanceRemaining += distance(GRAPH.points[path[i]],
                    GRAPH.points[path[i + 1]]);
        }
        distanceRemaining += (float) Math.hypot(
                GRAPH.points[path[pathLength - 1]].x - goalX,
                GRAPH.points[path[pathLength - 1]].z - goalZ);
    }

    /** Replan whenever the driver diverges onto another road or far off-route. */
    private boolean shouldReroute(float x, float z, float y) {
        float progressX = x - lastRouteCheckX, progressZ = z - lastRouteCheckZ;
        if (progressX * progressX + progressZ * progressZ < 36f) return false;
        lastRouteCheckX = x;
        lastRouteCheckZ = z;
        int road = RoadNetwork.roadKind(x, z, y);
        // The streamed highway extends far past the finite navigation graph.
        if (road == RoadNetwork.HIGHWAY &&
                (z < Graph.HIGHWAY_MIN_Z || z > Graph.HIGHWAY_MAX_Z))
            return false;
        float groundY = y - 1.075f;
        float threshold = road == RoadNetwork.OFFROAD ? 40f : 22f;
        float threshold2 = threshold * threshold;
        for (int i = 0; i + 1 < pathLength; i++) {
            Point a = GRAPH.points[path[i]], b = GRAPH.points[path[i + 1]];
            float dx = b.x - a.x, dz = b.z - a.z;
            float length2 = dx * dx + dz * dz;
            float t = length2 < .001f ? 0f
                    : clamp(((x - a.x) * dx + (z - a.z) * dz) / length2, 0f, 1f);
            float segmentY = a.y + (b.y - a.y) * t;
            if (Math.abs(groundY - segmentY) > 2.5f) continue;
            float offX = x - a.x - dx * t, offZ = z - a.z - dz * t;
            if (offX * offX + offZ * offZ <= threshold2) return false;
        }
        if (pathLength == 1) {
            Point point = GRAPH.points[path[0]];
            float dx = x - point.x, dz = z - point.z;
            if (dx * dx + dz * dz <= threshold2
                    && Math.abs(groundY - point.y) <= 2.5f) return false;
        }
        return true;
    }

    /** Signed angle in radians from car forward to the upcoming road direction (+ = right, - = left). */
    public float turnAngleRadians() {
        if (!hasRoute() || arrived) return 0f;
        Point target = GRAPH.points[path[Math.min(next, pathLength - 1)]];
        float dx = target.x - playerX, dz = target.z - playerZ;
        if (dx * dx + dz * dz < 9f) {
            dx = target.x - anchorX;
            dz = target.z - anchorZ;
        }
        float forward = dx * (float) Math.sin(playerYaw)
                - dz * (float) Math.cos(playerYaw);
        float right = dx * (float) Math.cos(playerYaw)
                + dz * (float) Math.sin(playerYaw);
        return (float) Math.atan2(right, forward);
    }

    /** Wording for a compact in-game navigation panel. */
    public String instruction() {
        if (!hasRoute()) return "CHOOSE A DESTINATION";
        if (arrived) return "DESTINATION REACHED";
        float angle = turnAngleRadians();
        if (angle > 1.45f) return "TURN AROUND RIGHT";
        if (angle < -1.45f) return "TURN AROUND LEFT";
        if (angle > .35f) return "TURN RIGHT";
        if (angle < -.35f) return "TURN LEFT";
        return "CONTINUE AHEAD";
    }

    /** Underpass and deck graph nodes share X/Z but have no direct edge. */
    public static boolean bridgeSeparatedFromHighway() {
        int under = GRAPH.highwayCount - 1;
        float bestUnder = Float.POSITIVE_INFINITY;
        for (int i = 0; i < GRAPH.highwayCount; i++) {
            Point p = GRAPH.points[i];
            float distance = Math.abs(p.z - RoadNetwork.BRIDGE_Z);
            if (distance < bestUnder) {
                bestUnder = distance;
                under = i;
            }
        }
        int deck = -1;
        float bestDeck = Float.POSITIVE_INFINITY;
        for (int i = GRAPH.highwayCount; i < GRAPH.points.length; i++) {
            Point p = GRAPH.points[i];
            if (p.road != RoadNetwork.COUNTY_BRIDGE) continue;
            float distance = (float) Math.hypot(p.x, p.z - RoadNetwork.BRIDGE_Z);
            if (distance < bestDeck) {
                bestDeck = distance;
                deck = i;
            }
        }
        return deck >= 0 && !GRAPH.hasDirectEdge(under, deck);
    }

    private int nearestSegment(float x, float z, float groundY) {
        int best = -1;
        float bestCost = Float.POSITIVE_INFINITY;
        for (int s = 0; s < GRAPH.segA.length; s++) {
            Point a = GRAPH.points[GRAPH.segA[s]];
            Point b = GRAPH.points[GRAPH.segB[s]];
            float dx = b.x - a.x, dz = b.z - a.z;
            float len2 = dx * dx + dz * dz;
            float t = len2 < 0.001f ? 0f
                    : clamp(((x - a.x) * dx + (z - a.z) * dz) / len2, 0f, 1f);
            float px = a.x + dx * t;
            float pz = a.z + dz * t;
            float py = a.y + (b.y - a.y) * t;
            float dh = py - groundY;
            float cost = (px - x) * (px - x) + (pz - z) * (pz - z) + 225f * dh * dh;
            if (cost < bestCost) {
                bestCost = cost;
                best = s;
            }
        }
        return best;
    }

    private int nearestNode(float x, float z, float groundY) {
        int best = 0;
        float bestCost = Float.POSITIVE_INFINITY;
        for (int i = 0; i < GRAPH.points.length; i++) {
            Point p = GRAPH.points[i];
            float dx = p.x - x, dz = p.z - z;
            float height = p.y - groundY;
            float cost = dx * dx + dz * dz + 225f * height * height;
            if (cost < bestCost) {
                best = i;
                bestCost = cost;
            }
        }
        return best;
    }

    private int checkedPath(int index) {
        if (index < 0 || index >= pathLength)
            throw new IndexOutOfBoundsException("waypoint " + index);
        return index;
    }

    private static float distance(Point a, Point b) {
        float dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
