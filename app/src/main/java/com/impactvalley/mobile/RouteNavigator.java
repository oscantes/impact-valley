package com.impactvalley.mobile;

import java.util.ArrayList;

/**
 * Road-graph directions for the proving ground. The graph is built once from
 * the same centerline coordinates used by physics and rendering. Road crossing
 * alone does not imply a junction: the county deck remains separate from the
 * highway passing beneath it because connections require matching elevation.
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

    private static final class Graph {
        static final int HIGHWAY_MIN_Z = -2100;
        static final int HIGHWAY_MAX_Z = 2100;
        final Point[] points;
        final float[] costs;
        final int highwayCount;
        final int[] routeStarts;
        final int lotNode;

        Graph() {
            ArrayList<Point> nodes = new ArrayList<>();
            ArrayList<int[]> segments = new ArrayList<>();
            for (int z = HIGHWAY_MIN_Z; z <= HIGHWAY_MAX_Z; z += 20)
                nodes.add(new Point(0f, RoadNetwork.terrainHeight(0f, z),
                        z, RoadNetwork.HIGHWAY));
            highwayCount = nodes.size();
            routeStarts = new int[RoadNetwork.routeCount()];
            for (int route = 0; route < RoadNetwork.routeCount(); route++) {
                routeStarts[route] = nodes.size();
                int kind = RoadNetwork.routeKind(route);
                for (int i = 0; i < RoadNetwork.routePointCount(route); i++) {
                    nodes.add(new Point(RoadNetwork.routePointX(route, i),
                            RoadNetwork.routePointHeight(route, i),
                            RoadNetwork.routePointZ(route, i), kind));
                }
            }
            lotNode = nodes.size();
            nodes.add(new Point(RoadNetwork.REST_X,
                    RoadNetwork.terrainHeight(RoadNetwork.REST_X,
                            RoadNetwork.REST_Z), RoadNetwork.REST_Z,
                    RoadNetwork.REST_AREA));
            points = nodes.toArray(new Point[0]);
            int count = points.length;
            costs = new float[count * count];
            for (int i = 0; i < costs.length; i++) costs[i] = Float.POSITIVE_INFINITY;
            for (int i = 0; i < count; i++) costs[i * count + i] = 0f;
            for (int i = 0; i + 1 < highwayCount; i++) {
                join(i, i + 1, 20f);
                segments.add(new int[]{i, i + 1});
            }
            for (int route = 0; route < routeStarts.length; route++) {
                int start = routeStarts[route];
                int end = start + RoadNetwork.routePointCount(route);
                float penalty = RoadNetwork.routeSurface(route)
                        == RoadNetwork.SURFACE_GRAVEL ? 1.23f : 1f;
                for (int i = start; i + 1 < end; i++) {
                    join(i, i + 1, distance(points[i], points[i + 1]) * penalty);
                    segments.add(new int[]{i, i + 1});
                }
            }
            // Join a route point to the *segment* it meets, not merely to the
            // other route's sampled vertices. Long service-road segments may
            // contain a junction halfway between their authored control points.
            // Elevation matching keeps the bridge deck above the underpass.
            for (int i = 0; i < count; i++) {
                Point point = points[i];
                for (int[] segment : segments) {
                    int aIndex = segment[0], bIndex = segment[1];
                    Point a = points[aIndex], b = points[bIndex];
                    if (point.road == a.road) continue;
                    float dx = b.x - a.x, dz = b.z - a.z;
                    float length2 = dx * dx + dz * dz;
                    if (length2 < .001f) continue;
                    float t = clamp(((point.x - a.x) * dx
                            + (point.z - a.z) * dz) / length2, 0f, 1f);
                    float offX = point.x - a.x - dx * t;
                    float offZ = point.z - a.z - dz * t;
                    float offset = (float) Math.hypot(offX, offZ);
                    float segmentY = a.y + (b.y - a.y) * t;
                    if (offset > 6f || Math.abs(point.y - segmentY) > 1.25f)
                        continue;
                    float segmentLength = distance(a, b);
                    join(i, aIndex, offset + t * segmentLength + 1f);
                    join(i, bIndex, offset + (1f - t) * segmentLength + 1f);
                }
            }
            int restAccess = routeIndex(RoadNetwork.REST_ACCESS);
            if (restAccess >= 0) {
                int end = routeStarts[restAccess]
                        + RoadNetwork.routePointCount(restAccess) - 1;
                join(lotNode, end, distance(points[lotNode], points[end]));
            }
        }

        void join(int a, int b, float metres) {
            if (a == b) return;
            int count = points.length;
            float cost = Math.max(.1f, metres);
            costs[a * count + b] = Math.min(costs[a * count + b], cost);
            costs[b * count + a] = Math.min(costs[b * count + a], cost);
        }

        float cost(int a, int b) { return costs[a * points.length + b]; }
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
    private int next;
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

    public int nextWaypointIndex() { return hasRoute() ? Math.min(next, pathLength - 1) : 0; }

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
        pathLength = next = 0;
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
        next = pathLength > 1 ? 1 : 0;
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
        next = pathLength > 1 ? 1 : 0;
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
        int startNode = nearest(startX, startZ, startY);
        int goalNode = nearest(goalX, goalZ, goalY);
        int count = GRAPH.points.length;
        for (int i = 0; i < count; i++) {
            shortest[i] = Float.POSITIVE_INFINITY;
            previous[i] = -1;
            visited[i] = false;
        }
        shortest[startNode] = 0f;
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
            for (int neighbor = 0; neighbor < count; neighbor++) {
                float edge = GRAPH.cost(current, neighbor);
                if (visited[neighbor] || !Float.isFinite(edge)) continue;
                float candidate = best + edge;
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
            if (cursor == startNode) break;
            cursor = previous[cursor];
        }
        if (cursor != startNode) {
            clear();
            return false;
        }
        for (int i = 0, half = pathLength / 2; i < half; i++) {
            int opposite = pathLength - i - 1;
            int temporary = path[i];
            path[i] = path[opposite];
            path[opposite] = temporary;
        }
        return true;
    }

    /** Moves the direction arrow along a planned route without reallocating. */
    public void update(float x, float z, float y, float yaw) {
        if (!hasRoute()) return;
        playerX = x;
        playerZ = z;
        playerYaw = yaw;
        float goalX = destinationX();
        float goalY = destinationY();
        float goalZ = destinationZ();
        float directDistance = (float) Math.hypot(x - goalX, z - goalZ);
        arrived = directDistance < 18f && Math.abs(y - goalY) < 2.3f;
        if (arrived) {
            distanceRemaining = 0f;
            return;
        }
        if (shouldReroute(x, z, y)) {
            // Re-anchor to the road actually chosen by the driver. plan() sets
            // the route-check point before its own initial update, so the new
            // path cannot immediately trigger another reroute.
            if (hasCustomGoal) {
                if (planToPoint(x, z, y, customGoalName, customGoalX, customGoalZ, customGoalY))
                    playerYaw = yaw;
            } else {
                int goal = destinationIndex;
                if (plan(x, z, y, goal)) playerYaw = yaw;
            }
            return;
        }
        // Rejoin a later waypoint when the driver takes a shortcut, resumes at
        // a map spawn, or reaches a long segment's midpoint off the old arrow.
        int laterWaypoint = -1;
        float laterDistance2 = 225f;
        for (int i = next; i < pathLength; i++) {
            Point point = GRAPH.points[path[i]];
            if (Math.abs(y - point.y) > 2f) continue;
            float dx = x - point.x, dz = z - point.z;
            float d2 = dx * dx + dz * dz;
            if (d2 < laterDistance2) {
                laterDistance2 = d2;
                laterWaypoint = i;
            }
        }
        if (laterWaypoint > next)
            next = Math.min(pathLength - 1, laterWaypoint + 1);
        while (next < pathLength - 1) {
            Point candidate = GRAPH.points[path[next]];
            if (Math.hypot(x - candidate.x, z - candidate.z) >= 24f) break;
            next++;
        }
        Point target = GRAPH.points[path[next]];
        distanceRemaining = (float) Math.hypot(x - target.x, z - target.z);
        // Dijkstra penalizes gravel to prefer pavement, but the HUD promises
        // physical metres rather than that weighted search cost.
        for (int i = next; i + 1 < pathLength; i++)
            distanceRemaining += distance(GRAPH.points[path[i]],
                    GRAPH.points[path[i + 1]]);
        distanceRemaining += (float) Math.hypot(
                GRAPH.points[path[pathLength - 1]].x - goalX,
                GRAPH.points[path[pathLength - 1]].z - goalZ);
    }

    /** Replan only after a genuine divergence onto another driveable road. */
    private boolean shouldReroute(float x, float z, float y) {
        float progressX = x - lastRouteCheckX, progressZ = z - lastRouteCheckZ;
        if (progressX * progressX + progressZ * progressZ < 64f) return false;
        lastRouteCheckX = x;
        lastRouteCheckZ = z;
        int road = RoadNetwork.roadKind(x, z, y);
        if (road == RoadNetwork.OFFROAD) return false;
        // The streamed highway extends far past the finite navigation graph.
        // A car beyond either graph end is still following that same straight.
        if (road == RoadNetwork.HIGHWAY &&
                (z < Graph.HIGHWAY_MIN_Z || z > Graph.HIGHWAY_MAX_Z))
            return false;
        float groundY = y - 1.075f;
        for (int i = 0; i + 1 < pathLength; i++) {
            Point a = GRAPH.points[path[i]], b = GRAPH.points[path[i + 1]];
            float dx = b.x - a.x, dz = b.z - a.z;
            float length2 = dx * dx + dz * dz;
            float t = length2 < .001f ? 0f
                    : clamp(((x - a.x) * dx + (z - a.z) * dz) / length2, 0f, 1f);
            float segmentY = a.y + (b.y - a.y) * t;
            if (Math.abs(groundY - segmentY) > 2.5f) continue;
            float offX = x - a.x - dx * t, offZ = z - a.z - dz * t;
            if (offX * offX + offZ * offZ <= 32f * 32f) return false;
        }
        if (pathLength == 1) {
            Point point = GRAPH.points[path[0]];
            float dx = x - point.x, dz = z - point.z;
            if (dx * dx + dz * dz <= 32f * 32f
                    && Math.abs(groundY - point.y) <= 2.5f) return false;
        }
        return true;
    }

    /** Signed angle in radians from car forward to the next waypoint (+ = right, - = left). */
    public float turnAngleRadians() {
        if (!hasRoute() || arrived) return 0f;
        Point target = GRAPH.points[path[next]];
        float dx = target.x - playerX, dz = target.z - playerZ;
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
        return deck >= 0 && !Float.isFinite(GRAPH.cost(under, deck));
    }

    private int nearest(float x, float z, float y) {
        int best = 0;
        float bestCost = Float.POSITIVE_INFINITY;
        for (int i = 0; i < GRAPH.points.length; i++) {
            Point p = GRAPH.points[i];
            float dx = p.x - x, dz = p.z - z;
            float height = p.y - y;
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

    private static int routeIndex(int kind) {
        for (int i = 0; i < RoadNetwork.routeCount(); i++)
            if (RoadNetwork.routeKind(i) == kind) return i;
        return -1;
    }
}
