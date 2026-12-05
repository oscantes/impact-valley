package com.impactvalley.mobile;

/**
 * Shared analytic road map. Coordinates are metres in the simulation's X/Z plane.
 * All driving queries are deterministic and allocate no objects; callers can reuse
 * one {@link Sample} when they need the nearest road's lane and surface data.
 *
 * <p>The main highway continues for arbitrary Z. Its shoulder narrows through the
 * crash facility. East and west branches form a driveable loop around it, while
 * a raised county-road deck crosses above the highway at Z = -620. The deck is
 * separate from terrain so cars on the highway can pass underneath.</p>
 */
public final class RoadNetwork {
    public static final int MAP_IMPACT_VALLEY = 0;
    public static final int MAP_NURBURGRING_GP = 1;
    public static final int MAP_COUNT = 2;

    private static volatile int activeMap = MAP_IMPACT_VALLEY;

    public static int activeMap() { return activeMap; }

    public static boolean isCircuitMap() { return activeMap == MAP_NURBURGRING_GP; }

    public static void setActiveMap(int mapId) {
        activeMap = (mapId == MAP_NURBURGRING_GP) ? MAP_NURBURGRING_GP : MAP_IMPACT_VALLEY;
    }

    public static String mapName(int mapId) {
        return mapId == MAP_NURBURGRING_GP ? "NÜRBURGRING GP" : "IMPACT VALLEY";
    }

    public static String mapSubtitle(int mapId) {
        return mapId == MAP_NURBURGRING_GP
                ? "5.15 km FIA GP Circuit • 15 Turns • 55 m Elevation"
                : "Open Valley • Highway • Downtown City • Proving Ground";
    }

    public static final int HIGHWAY = 0;
    public static final int FACILITY_CROSS = 1;
    public static final int WEST_SPUR = 2;
    public static final int EAST_SWEEPER = 3;
    public static final int EAST_SERVICE = 4;
    public static final int NORTH_CONNECTOR = 5;
    public static final int COUNTY_BRIDGE = 6;
    public static final int WEST_SCENIC = 7;
    public static final int DIRT_TRAIL = 8;
    public static final int REST_ACCESS = 9;
    public static final int REST_AREA = 10;
    public static final int OFFROAD = 11;
    public static final int SOUTH_BYPASS = 12;
    public static final int WEST_HILL_CONNECTOR = 13;
    public static final int NORTH_FRONTAGE = 14;
    public static final int TEST_ACCESS = 15;
    public static final int TEST_DRAG_STRIP = 16;
    public static final int TEST_SLALOM = 17;
    public static final int TEST_SKIDPAD_ACCESS = 18;
    public static final int TEST_SKIDPAD = 19;
    public static final int CITY_STREET = 20;
    public static final int CITY_BOULEVARD = 21;
    public static final int RACE_CIRCUIT = 22;

    public static final int SURFACE_ASPHALT = 0;
    public static final int SURFACE_GRAVEL = 1;
    public static final int SURFACE_GRASS = 2;

    public static final int MARK_NONE = 0;
    public static final int MARK_CENTER_YELLOW = 1;
    public static final int MARK_LANE_WHITE = 2;
    public static final int MARK_EDGE_WHITE = 3;
    public static final int MARK_PARKING_WHITE = 4;

    public static final int FEATURE_PARKING_LOT = 0;
    public static final int FEATURE_FUEL_CANOPY = 1;
    public static final int FEATURE_REST_BUILDING = 2;
    public static final int FEATURE_LOOKOUT = 3;
    public static final int FEATURE_BRIDGE_PIER = 4;
    public static final int FEATURE_TRAIL_SIGN = 5;

    public static final float BRIDGE_Z = -620f;
    public static final float BRIDGE_CLEARANCE = 6.8f;
    public static final float REST_X = 191f;
    public static final float REST_Z = -65f;
    public static final float REST_HALF_X = 30f;
    public static final float REST_HALF_Z = 61f;

    private static final float ASPHALT_GRIP = 1.07f;
    private static final float GRAVEL_GRIP = .86f;
    private static final float GRASS_GRIP = .65f;
    private static final float SHOULDER_BLEND = 2.5f;
    private static final float TERRAIN_BLEND = 7f;
    private static final float BRIDGE_HALF_WIDTH = 5.2f;
    private static final float BRIDGE_RAMP_OUTER_X = 140f;
    private static final float BRIDGE_RAMP_INNER_X = 32f;

    // Routes have indexed centerline geometry; highway and rest area are analytic.
    private static final Route[] ROUTES = {
            new Route(FACILITY_CROSS, 6.5f, SURFACE_ASPHALT, 2, 1,
                    -45f, -20f, 45f, -20f),
            new Route(WEST_SPUR, 4.3f, SURFACE_GRAVEL, 2, 1,
                    -22f, -20f, -22f, -68f),
            new Route(EAST_SWEEPER, 5.7f, SURFACE_ASPHALT, 2, 6,
                    0f, -275f, 16f, -278f, 36f, -300f, 58f, -340f,
                    81f, -392f, 109f, -462f, 132f, -528f, 145f, -570f),
            new Route(EAST_SERVICE, 5.4f, SURFACE_ASPHALT, 2, 1,
                    145f, -770f, 145f, -620f, 145f, -570f,
                    145f, -460f, 145f, -320f, 145f, -160f,
                    145f, 0f, 145f, 160f, 145f, 310f),
            new Route(NORTH_CONNECTOR, 5.6f, SURFACE_ASPHALT, 2, 5,
                    145f, 310f, 125f, 314f, 99f, 314f, 72f, 303f,
                    49f, 287f, 26f, 278f, 0f, 275f),
            new Route(COUNTY_BRIDGE, BRIDGE_HALF_WIDTH, SURFACE_ASPHALT, 2, 1,
                    -220f, BRIDGE_Z, -175f, BRIDGE_Z,
                    -140f, BRIDGE_Z, -120f, BRIDGE_Z,
                    -100f, BRIDGE_Z, -80f, BRIDGE_Z,
                    -60f, BRIDGE_Z, -40f, BRIDGE_Z,
                    -32f, BRIDGE_Z, 0f, BRIDGE_Z,
                    32f, BRIDGE_Z, 40f, BRIDGE_Z,
                    60f, BRIDGE_Z, 80f, BRIDGE_Z,
                    100f, BRIDGE_Z, 120f, BRIDGE_Z,
                    140f, BRIDGE_Z, 175f, BRIDGE_Z,
                    225f, BRIDGE_Z),
            new Route(WEST_SCENIC, 4.8f, SURFACE_ASPHALT, 2, 5,
                    -175f, -620f, -178f, -552f, -181f, -475f,
                    -172f, -393f, -158f, -312f, -141f, -228f,
                    -116f, -146f, -88f, -57f, -68f, 46f,
                    -55f, 140f, -34f, 211f, -16f, 257f, 0f, 270f),
            new Route(DIRT_TRAIL, 3.2f, SURFACE_GRAVEL, 1, 4,
                    -22f, -68f, -33f, -86f, -44f, -116f,
                    -56f, -168f, -63f, -226f, -85f, -315f,
                    -113f, -391f, -181f, -475f),
            new Route(REST_ACCESS, 5.0f, SURFACE_ASPHALT, 2, 1,
                    145f, REST_Z, 180f, REST_Z),
            // The opening eases away from the highway before the long eastern
            // straight. The northern end merges into the existing service road.
            new Route(SOUTH_BYPASS, 6.1f, SURFACE_ASPHALT, 2, 6,
                    0f, -1510f, 4f, -1475f, 20f, -1440f,
                    50f, -1400f, 100f, -1360f, 150f, -1290f,
                    185f, -1215f, 197f, -1120f, 198f, -1000f,
                    187f, -900f, 166f, -820f, 145f, -770f),
            // A second southern exit climbs through the western hills and
            // reaches the county-road junction beside the scenic road.
            new Route(WEST_HILL_CONNECTOR, 5.5f, SURFACE_ASPHALT, 2, 6,
                    0f, -1180f, -5f, -1150f, -22f, -1110f,
                    -55f, -1070f, -105f, -1030f, -152f, -965f,
                    -180f, -880f, -185f, -790f, -180f, -700f,
                    -175f, BRIDGE_Z),
            // A long, mostly straight eastern frontage road starts at the
            // existing north junction. Its broad final bend merges into the
            // streamed four-lane highway while heading north, completing a
            // second large asphalt loop without an isolated dead end.
            new Route(NORTH_FRONTAGE, 5.8f, SURFACE_ASPHALT, 2, 4,
                    145f, 310f, 145f, 430f, 145f, 600f,
                    145f, 780f, 145f, 960f, 145f, 1140f,
                    145f, 1320f, 139f, 1410f, 111f, 1520f,
                    60f, 1620f, 22f, 1680f, 3f, 1715f,
                    0f, 1740f),
            // A connected proving ground east of the frontage road. The drag
            // strip has 350 m of paved runoff after its timed finish line.
            new Route(TEST_ACCESS, 5.4f, SURFACE_ASPHALT, 2, 1,
                    145f, 680f, HandlingTestArea.SLALOM_X, 680f,
                    HandlingTestArea.DRAG_X, 680f),
            new Route(TEST_DRAG_STRIP, 11f, SURFACE_ASPHALT, 2, 1,
                    HandlingTestArea.DRAG_X, 680f,
                    HandlingTestArea.DRAG_X, HandlingTestArea.DRAG_END_Z),
            new Route(TEST_SLALOM, 8.5f, SURFACE_ASPHALT, 2, 1,
                    HandlingTestArea.SLALOM_X, 680f,
                    HandlingTestArea.SLALOM_X, 1550f),
            new Route(TEST_SKIDPAD_ACCESS, 7.5f, SURFACE_ASPHALT, 2, 1,
                    HandlingTestArea.SKIDPAD_X, 680f,
                    HandlingTestArea.SKIDPAD_X,
                    HandlingTestArea.SKIDPAD_Z + HandlingTestArea.SKIDPAD_RADIUS),
            // Downtown city grid west of the northbound highway. North-south
            // avenues use CITY_BOULEVARD and east-west streets use CITY_STREET
            // so every crossing joins automatically in the navigation graph.
            new Route(CITY_BOULEVARD, CityDistrict.AVENUE_HALF_WIDTH[0], SURFACE_ASPHALT,
                    CityDistrict.AVENUE_LANES[0], 1,
                    -78f, 450f, -78f, 555f, -78f, 660f, -78f, 765f, -78f, 870f),
            new Route(CITY_BOULEVARD, CityDistrict.AVENUE_HALF_WIDTH[1], SURFACE_ASPHALT,
                    CityDistrict.AVENUE_LANES[1], 1,
                    -162f, 450f, -162f, 555f, -162f, 660f, -162f, 765f, -162f, 870f),
            new Route(CITY_BOULEVARD, CityDistrict.AVENUE_HALF_WIDTH[2], SURFACE_ASPHALT,
                    CityDistrict.AVENUE_LANES[2], 1,
                    -246f, 450f, -246f, 555f, -246f, 660f, -246f, 765f, -246f, 870f),
            new Route(CITY_STREET, CityDistrict.STREET_HALF_WIDTH[0], SURFACE_ASPHALT,
                    CityDistrict.STREET_LANES[0], 1,
                    -246f, 450f, -162f, 450f, -78f, 450f, 0f, 450f),
            new Route(CITY_STREET, CityDistrict.STREET_HALF_WIDTH[1], SURFACE_ASPHALT,
                    CityDistrict.STREET_LANES[1], 1,
                    -246f, 555f, -162f, 555f, -78f, 555f),
            new Route(CITY_STREET, CityDistrict.STREET_HALF_WIDTH[2], SURFACE_ASPHALT,
                    CityDistrict.STREET_LANES[2], 1,
                    -246f, 660f, -162f, 660f, -78f, 660f, 0f, 660f),
            new Route(CITY_STREET, CityDistrict.STREET_HALF_WIDTH[3], SURFACE_ASPHALT,
                    CityDistrict.STREET_LANES[3], 1,
                    -246f, 765f, -162f, 765f, -78f, 765f),
            new Route(CITY_STREET, CityDistrict.STREET_HALF_WIDTH[4], SURFACE_ASPHALT,
                    CityDistrict.STREET_LANES[4], 1,
                    -246f, 870f, -162f, 870f, -78f, 870f, 0f, 870f)
    };

    // Rectangular feature footprints can be drawn or given collision proxies.
    private static final int[] FEATURE_TYPES = {
            FEATURE_PARKING_LOT, FEATURE_FUEL_CANOPY, FEATURE_REST_BUILDING,
            FEATURE_LOOKOUT, FEATURE_BRIDGE_PIER, FEATURE_BRIDGE_PIER,
            FEATURE_TRAIL_SIGN
    };
    private static final float[] FEATURE_GEOMETRY = {
            REST_X, REST_Z, REST_HALF_X, REST_HALF_Z, 0f,
            207f, -91f, 8.5f, 5.5f, 0f,
            235f, -38f, 10f, 7.5f, 0f,
            -120f, 82f, 13f, 7f, .36f,
            -47f, BRIDGE_Z, 1.2f, 1.2f, 0f,
            47f, BRIDGE_Z, 1.2f, 1.2f, 0f,
            -31f, -83f, .7f, .7f, 0f
    };

    private RoadNetwork() { }

    /** Reusable result for {@link #sample(float, float, float, Sample)}. */
    public static final class Sample {
        public int kind;
        public int surface;
        public int lanes;
        public float height;
        public float grip;
        public float asphaltBlend;
        public float offroadBlend;
        public float edgeDistance;
        public float centerX, centerZ;
        public float tangentX, tangentZ;
        public float signedOffset;
        public float distanceAlong;
        final NurburgringGpTrack.Query circuitQuery = new NurburgringGpTrack.Query();
    }

    /** Reusable road-material weights for continuous shoulder traction. */
    public static final class SurfaceMix {
        public float asphaltBlend;
        public float gravelBlend;
        public float grassBlend;
        public float dryGrip;
        public boolean onKerb;
        public float kerbRipple;
        public boolean inGravelTrap;
        final NurburgringGpTrack.Query circuitQuery = new NurburgringGpTrack.Query();
    }

    private static final class Route {
        final int kind, surface, lanes;
        final float halfWidth;
        final float[] points;
        final float[] cumulative;
        final float minX, maxX, minZ, maxZ;

        Route(int kind, float halfWidth, int surface, int lanes,
              int subdivisions, float... controls) {
            if (controls.length < 4 || (controls.length & 1) != 0)
                throw new IllegalArgumentException("A route needs at least two X/Z points");
            this.kind = kind;
            this.halfWidth = halfWidth;
            this.surface = surface;
            this.lanes = lanes;
            int controlCount = controls.length / 2;
            int count = (controlCount - 1) * subdivisions + 1;
            points = new float[count * 2];
            cumulative = new float[count];
            float lowX = Float.POSITIVE_INFINITY, highX = Float.NEGATIVE_INFINITY;
            float lowZ = Float.POSITIVE_INFINITY, highZ = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < count; i++) {
                int segment = Math.min(i / subdivisions, controlCount - 2);
                float t = i == count - 1 ? 1f : (i % subdivisions) / (float) subdivisions;
                int prior = Math.max(0, segment - 1);
                int next = Math.min(controlCount - 1, segment + 2);
                float x = catmull(controls[prior * 2], controls[segment * 2],
                        controls[(segment + 1) * 2], controls[next * 2], t);
                float z = catmull(controls[prior * 2 + 1], controls[segment * 2 + 1],
                        controls[(segment + 1) * 2 + 1], controls[next * 2 + 1], t);
                points[i * 2] = x;
                points[i * 2 + 1] = z;
                lowX = Math.min(lowX, x);
                highX = Math.max(highX, x);
                lowZ = Math.min(lowZ, z);
                highZ = Math.max(highZ, z);
                if (i > 0) {
                    float dx = x - points[i * 2 - 2];
                    float dz = z - points[i * 2 - 1];
                    cumulative[i] = cumulative[i - 1] + (float) Math.sqrt(dx * dx + dz * dz);
                }
            }
            minX = lowX;
            maxX = highX;
            minZ = lowZ;
            maxZ = highZ;
        }
    }

    public static int routeCount() { return ROUTES.length; }

    public static int routeKind(int route) { return checkedRoute(route).kind; }

    public static int routeSurface(int route) { return checkedRoute(route).surface; }

    public static int routeLanes(int route) { return checkedRoute(route).lanes; }

    public static float routeHalfWidth(int route) { return checkedRoute(route).halfWidth; }

    public static int routePointCount(int route) { return checkedRoute(route).points.length / 2; }

    public static float routePointX(int route, int point) {
        Route r = checkedRoute(route);
        return r.points[checkedPoint(r, point) * 2];
    }

    public static float routePointZ(int route, int point) {
        Route r = checkedRoute(route);
        return r.points[checkedPoint(r, point) * 2 + 1];
    }

    public static float routePointHeight(int route, int point) {
        float x = routePointX(route, point), z = routePointZ(route, point);
        return routeKind(route) == COUNTY_BRIDGE && Math.abs(x) < BRIDGE_RAMP_OUTER_X
                ? bridgeDeckHeight(x, z) : terrainHeight(x, z);
    }

    public static float routeLength(int route) {
        Route r = checkedRoute(route);
        return r.cumulative[r.cumulative.length - 1];
    }

    public static float routeDistanceAtPoint(int route, int point) {
        Route r = checkedRoute(route);
        return r.cumulative[checkedPoint(r, point)];
    }

    private static Route checkedRoute(int route) {
        if (route < 0 || route >= ROUTES.length)
            throw new IndexOutOfBoundsException("route " + route);
        return ROUTES[route];
    }

    private static int checkedPoint(Route route, int point) {
        if (point < 0 || point >= route.points.length / 2)
            throw new IndexOutOfBoundsException("point " + point);
        return point;
    }

    public static int featureCount() { return FEATURE_TYPES.length; }

    public static int featureType(int index) { return FEATURE_TYPES[checkedFeature(index)]; }

    public static float featureX(int index) { return FEATURE_GEOMETRY[checkedFeature(index) * 5]; }

    public static float featureZ(int index) { return FEATURE_GEOMETRY[checkedFeature(index) * 5 + 1]; }

    public static float featureHalfX(int index) { return FEATURE_GEOMETRY[checkedFeature(index) * 5 + 2]; }

    public static float featureHalfZ(int index) { return FEATURE_GEOMETRY[checkedFeature(index) * 5 + 3]; }

    public static float featureYaw(int index) { return FEATURE_GEOMETRY[checkedFeature(index) * 5 + 4]; }

    private static int checkedFeature(int index) {
        if (index < 0 || index >= FEATURE_TYPES.length)
            throw new IndexOutOfBoundsException("feature " + index);
        return index;
    }

    /** Two rows of eight marked, driveable spaces in the rest-area lot. */
    public static int parkingStallCount() { return 16; }

    public static float parkingStallX(int index) {
        checkStall(index);
        return index < 8 ? 174.5f : 207.5f;
    }

    public static float parkingStallZ(int index) {
        checkStall(index);
        return -108f + (index % 8) * 13.2f;
    }

    public static float parkingStallYaw(int index) {
        checkStall(index);
        return index < 8 ? (float) Math.PI * .5f : -(float) Math.PI * .5f;
    }

    private static void checkStall(int index) {
        if (index < 0 || index >= 16)
            throw new IndexOutOfBoundsException("parking stall " + index);
    }

    /** Two-lane road at the facility; four-lane highway beyond the merge zone. */
    public static float highwayHalfWidth(float z) {
        return 8f + 4f * smoothstep(85f, 135f, Math.abs(z));
    }

    public static int highwayLaneCount(float z) {
        return highwayHalfWidth(z) >= 11.3f ? 4 : 2;
    }

    /** Signed lateral position of a highway lane's centre, looking north. */
    public static float highwayLaneCenter(int lane, float z) {
        int count = highwayLaneCount(z);
        if (lane < 0 || lane >= count)
            throw new IndexOutOfBoundsException("highway lane " + lane);
        return count == 2 ? (lane == 0 ? -3.3f : 3.3f)
                : -8.5f + lane * 5.67f;
    }

    /**
     * Raised deck height, or NaN where the county road has no elevated deck.
     * The last part of either ramp joins terrain at road level.
     */
    public static float bridgeDeckHeight(float x, float z) {
        if (activeMap == MAP_NURBURGRING_GP) return Float.NaN;
        if (Math.abs(z - BRIDGE_Z) > BRIDGE_HALF_WIDTH ||
                Math.abs(x) >= BRIDGE_RAMP_OUTER_X) return Float.NaN;
        float across = Math.abs(x);
        if (across <= BRIDGE_RAMP_INNER_X) return BRIDGE_CLEARANCE;
        return BRIDGE_CLEARANCE * smoothstep(BRIDGE_RAMP_OUTER_X,
                BRIDGE_RAMP_INNER_X, across);
    }

    /** Ground beneath roads and the bridge; used by the streamed terrain mesh. */
    public static float terrainHeight(float x, float z) {
        if (activeMap == MAP_NURBURGRING_GP) {
            return NurburgringGpTrack.terrainHeight(x, z);
        }
        float pavedEdge = Math.abs(x) - highwayHalfWidth(z);
        if (pavedEdge <= 0f) return 0f;
        pavedEdge = Math.min(pavedEdge,
                rectangleDistance(x, z, REST_X, REST_Z, REST_HALF_X, REST_HALF_Z));
        pavedEdge = Math.min(pavedEdge, skidpadEdgeDistance(x, z));
        float dirtEdge = Float.POSITIVE_INFINITY;
        for (int i = 0; i < ROUTES.length; i++) {
            Route route = ROUTES[i];
            float edge = routeEdgeDistance(route, x, z, TERRAIN_BLEND);
            if (route.surface == SURFACE_ASPHALT) pavedEdge = Math.min(pavedEdge, edge);
            else dirtEdge = Math.min(dirtEdge, edge);
        }
        float terrain = rawTerrain(x, z) * smoothstep(0f, TERRAIN_BLEND, pavedEdge);
        terrain *= 1f - CityDistrict.plateauFactor(x, z);
        // Trails settle into the hillside but retain small climbs and cambers.
        terrain *= 1f - .32f * (1f - smoothstep(0f, 4f, dirtEdge));
        // A short surviving crash-facility dirt launch ramp.
        if (x > -25.7f && x < -18.3f && z < -34f && z > -49f) {
            float edge = smoothstep(-25.7f, -24.5f, x)
                    * (1f - smoothstep(-19.5f, -18.3f, x));
            float run = clamp((-z - 34f) / 12.5f, 0f, 1f);
            terrain += edge * run * smoothstep(-49f, -47f, z) * 2.25f;
        }
        return terrain;
    }

    /** Selects elevated bridge or ground using the vehicle's current world Y. */
    public static float drivingSurfaceHeight(float x, float z, float vehicleY) {
        if (activeMap == MAP_NURBURGRING_GP) {
            return NurburgringGpTrack.terrainHeight(x, z);
        }
        float deck = bridgeDeckHeight(x, z);
        return !Float.isNaN(deck) && vehicleY > deck - .6f
                ? deck : terrainHeight(x, z);
    }

    /** Allocation-free driving height for hot 120 Hz physics loops. */
    public static float drivingSurfaceHeight(float x, float z, float vehicleY,
                                             NurburgringGpTrack.Query scratch) {
        if (activeMap == MAP_NURBURGRING_GP) {
            return NurburgringGpTrack.terrainHeight(x, z, scratch);
        }
        float deck = bridgeDeckHeight(x, z);
        return !Float.isNaN(deck) && vehicleY > deck - .6f
                ? deck : terrainHeight(x, z);
    }

    /** Signed distance to the nearest road edge, negative inside its surface. */
    public static float roadEdgeDistance(float x, float z) {
        if (activeMap == MAP_NURBURGRING_GP) {
            NurburgringGpTrack.Query q = new NurburgringGpTrack.Query();
            NurburgringGpTrack.query(x, z, q);
            if (!q.nearTrack) return 60f;
            if (q.onPitLane) return -2f;
            return q.absOffset - q.halfWidth;
        }
        float best = Math.min(Math.abs(x) - highwayHalfWidth(z),
                rectangleDistance(x, z, REST_X, REST_Z, REST_HALF_X, REST_HALF_Z));
        best = Math.min(best, skidpadEdgeDistance(x, z));
        for (int i = 0; i < ROUTES.length; i++)
            best = Math.min(best, routeEdgeDistance(ROUTES[i], x, z, Math.max(0f, best)));
        return best;
    }

    /** Ground pavement coverage including a narrow edge fade, suitable for terrain colour. */
    public static float asphaltBlend(float x, float z) {
        if (activeMap == MAP_NURBURGRING_GP) {
            NurburgringGpTrack.Query q = new NurburgringGpTrack.Query();
            NurburgringGpTrack.query(x, z, q);
            if (!q.nearTrack) return 0f;
            if (q.zone == NurburgringGpTrack.ZONE_TRACK
                    || q.zone == NurburgringGpTrack.ZONE_PIT_LANE
                    || q.zone == NurburgringGpTrack.ZONE_RUNOFF_ASPHALT) return 1f;
            if (q.zone == NurburgringGpTrack.ZONE_KERB) return 0.85f;
            return 0f;
        }
        float edge = Math.abs(x) - highwayHalfWidth(z);
        // A tire already inside the highway cannot become more than fully paved.
        if (edge <= 0f) return 1f;
        edge = Math.min(edge,
                rectangleDistance(x, z, REST_X, REST_Z, REST_HALF_X, REST_HALF_Z));
        edge = Math.min(edge, skidpadEdgeDistance(x, z));
        if (edge <= 0f) return 1f;
        for (int i = 0; i < ROUTES.length; i++) {
            Route r = ROUTES[i];
            if (r.surface == SURFACE_ASPHALT) {
                // The raised county road is drawn as its own deck. Its shadow
                // on the ground is not an asphalt road or a ground texture.
                if (r.kind == COUNTY_BRIDGE && Math.abs(x) < BRIDGE_RAMP_OUTER_X)
                    continue;
                edge = Math.min(edge, routeEdgeDistance(r, x, z, SHOULDER_BLEND));
                if (edge <= 0f) return 1f;
            }
        }
        return 1f - smoothstep(0f, SHOULDER_BLEND, edge);
    }

    /** Tire pavement coverage at the vehicle's level, including the raised deck. */
    public static float asphaltBlend(float x, float z, float vehicleY) {
        float deck = bridgeDeckHeight(x, z);
        if (!Float.isNaN(deck) && vehicleY > deck - .6f) return 1f;
        return asphaltBlend(x, z);
    }

    /** Gravel coverage, independent of asphalt for material blending. */
    public static float gravelBlend(float x, float z) {
        if (activeMap == MAP_NURBURGRING_GP) {
            NurburgringGpTrack.Query q = new NurburgringGpTrack.Query();
            NurburgringGpTrack.query(x, z, q);
            return q.nearTrack && q.zone == NurburgringGpTrack.ZONE_GRAVEL ? 1f : 0f;
        }
        float asphalt = asphaltBlend(x, z);
        return asphalt == 1f ? 0f
                : gravelBlendWithoutAsphalt(x, z) * (1f - asphalt);
    }

    private static float gravelBlendWithoutAsphalt(float x, float z) {
        float edge = Float.POSITIVE_INFINITY;
        for (int i = 0; i < ROUTES.length; i++) {
            Route r = ROUTES[i];
            if (r.surface == SURFACE_GRAVEL)
                edge = Math.min(edge, routeEdgeDistance(r, x, z, SHOULDER_BLEND));
        }
        return 1f - smoothstep(0f, SHOULDER_BLEND, edge);
    }

    public static float surfaceGrip(float x, float z, float vehicleY) {
        if (activeMap == MAP_NURBURGRING_GP) {
            SurfaceMix mix = new SurfaceMix();
            NurburgringGpTrack.sampleSurface(x, z, mix, mix.circuitQuery);
            return mix.dryGrip;
        }
        float asphalt = asphaltBlend(x, z, vehicleY);
        float gravel = asphalt == 1f ? 0f
                : gravelBlendWithoutAsphalt(x, z) * (1f - asphalt);
        return GRASS_GRIP + (ASPHALT_GRIP - GRASS_GRIP) * asphalt
                + (GRAVEL_GRIP - GRASS_GRIP) * gravel;
    }

    /** Samples material fractions on the ground. */
    public static void sampleSurface(float x, float z, SurfaceMix out) {
        sampleSurface(x, z, 0f, out);
    }

    /** Samples all material fractions once at the vehicle's driving level. */
    public static void sampleSurface(float x, float z, float vehicleY, SurfaceMix out) {
        if (out == null) throw new NullPointerException("out");
        if (activeMap == MAP_NURBURGRING_GP) {
            NurburgringGpTrack.sampleSurface(x, z, out, out.circuitQuery);
            return;
        }
        out.onKerb = false;
        out.kerbRipple = 0f;
        out.inGravelTrap = false;
        out.asphaltBlend = asphaltBlend(x, z, vehicleY);
        out.gravelBlend = out.asphaltBlend == 1f ? 0f
                : gravelBlendWithoutAsphalt(x, z) * (1f - out.asphaltBlend);
        out.grassBlend = Math.max(0f,
                1f - out.asphaltBlend - out.gravelBlend);
        out.dryGrip = GRASS_GRIP
                + (ASPHALT_GRIP - GRASS_GRIP) * out.asphaltBlend
                + (GRAVEL_GRIP - GRASS_GRIP) * out.gravelBlend;
    }

    public static float offroadBlend(float x, float z, float vehicleY) {
        return clamp((ASPHALT_GRIP - surfaceGrip(x, z, vehicleY))
                / (ASPHALT_GRIP - GRASS_GRIP), 0f, 1f);
    }

    /**
     * Finds the nearest road centreline and surface. The caller owns {@code out};
     * this method changes it in place and does not allocate. Signed offset is
     * positive on the right side of its tangent. The deck wins only if the
     * vehicle is high enough to be on its ramp, leaving the highway open below.
     */
    public static void sample(float x, float z, float vehicleY, Sample out) {
        if (out == null) throw new NullPointerException("out");
        if (activeMap == MAP_NURBURGRING_GP) {
            NurburgringGpTrack.Query q = out.circuitQuery;
            NurburgringGpTrack.query(x, z, q);
            out.height = q.surfaceY;
            if (!q.nearTrack) {
                out.kind = OFFROAD;
                out.surface = SURFACE_GRASS;
                out.lanes = 0;
                out.edgeDistance = 50f;
                out.centerX = x;
                out.centerZ = z;
                out.tangentX = 0f;
                out.tangentZ = -1f;
                out.signedOffset = 0f;
                out.distanceAlong = 0f;
                out.asphaltBlend = 0f;
                out.grip = NurburgringGpTrack.GRASS_GRIP;
                out.offroadBlend = 1f;
                return;
            }
            out.kind = (q.zone == NurburgringGpTrack.ZONE_TRACK
                    || q.zone == NurburgringGpTrack.ZONE_KERB
                    || q.zone == NurburgringGpTrack.ZONE_PIT_LANE
                    || q.zone == NurburgringGpTrack.ZONE_RUNOFF_ASPHALT)
                    ? RACE_CIRCUIT : OFFROAD;
            out.surface = q.zone == NurburgringGpTrack.ZONE_GRAVEL ? SURFACE_GRAVEL
                    : (out.kind == RACE_CIRCUIT ? SURFACE_ASPHALT : SURFACE_GRASS);
            out.lanes = 2;
            out.edgeDistance = q.onPitLane ? -2f : q.absOffset - q.halfWidth;
            out.centerX = q.centerX;
            out.centerZ = q.centerZ;
            out.tangentX = q.tangentX;
            out.tangentZ = q.tangentZ;
            out.signedOffset = q.signedOffset;
            out.distanceAlong = q.s;
            out.asphaltBlend = (q.zone == NurburgringGpTrack.ZONE_TRACK
                    || q.zone == NurburgringGpTrack.ZONE_PIT_LANE
                    || q.zone == NurburgringGpTrack.ZONE_RUNOFF_ASPHALT) ? 1f
                    : (q.zone == NurburgringGpTrack.ZONE_KERB ? 0.85f : 0f);
            out.grip = q.zone == NurburgringGpTrack.ZONE_TRACK || q.zone == NurburgringGpTrack.ZONE_PIT_LANE
                    ? NurburgringGpTrack.RACING_ASPHALT_GRIP
                    : (q.zone == NurburgringGpTrack.ZONE_KERB ? NurburgringGpTrack.KERB_GRIP
                    : (q.zone == NurburgringGpTrack.ZONE_RUNOFF_ASPHALT ? NurburgringGpTrack.RUNOFF_GRIP
                    : (q.zone == NurburgringGpTrack.ZONE_GRAVEL ? NurburgringGpTrack.GRAVEL_TRAP_GRIP
                    : NurburgringGpTrack.GRASS_GRIP)));
            out.offroadBlend = clamp((NurburgringGpTrack.RACING_ASPHALT_GRIP - out.grip)
                    / (NurburgringGpTrack.RACING_ASPHALT_GRIP - NurburgringGpTrack.GRASS_GRIP), 0f, 1f);
            return;
        }
        out.kind = HIGHWAY;
        out.surface = SURFACE_ASPHALT;
        out.lanes = highwayLaneCount(z);
        out.edgeDistance = Math.abs(x) - highwayHalfWidth(z);
        out.centerX = 0f;
        out.centerZ = z;
        out.tangentX = 0f;
        out.tangentZ = 1f;
        out.signedOffset = x;
        out.distanceAlong = z;

        float lotEdge = rectangleDistance(x, z, REST_X, REST_Z, REST_HALF_X, REST_HALF_Z);
        if (lotEdge < out.edgeDistance) {
            out.kind = REST_AREA;
            out.surface = SURFACE_ASPHALT;
            out.lanes = 0;
            out.edgeDistance = lotEdge;
            out.centerX = REST_X;
            out.centerZ = REST_Z;
            out.tangentX = 0f;
            out.tangentZ = 1f;
            out.signedOffset = x - REST_X;
            out.distanceAlong = z - REST_Z;
        }

        float padEdge = skidpadEdgeDistance(x, z);
        if (padEdge < out.edgeDistance) {
            float dx = x - HandlingTestArea.SKIDPAD_X;
            float dz = z - HandlingTestArea.SKIDPAD_Z;
            float radius = (float) Math.hypot(dx, dz);
            float invRadius = radius > .001f ? 1f / radius : 0f;
            float radialX = radius > .001f ? dx * invRadius : 1f;
            float radialZ = radius > .001f ? dz * invRadius : 0f;
            out.kind = TEST_SKIDPAD;
            out.surface = SURFACE_ASPHALT;
            out.lanes = 0;
            out.edgeDistance = padEdge;
            out.centerX = HandlingTestArea.SKIDPAD_X + radialX
                    * HandlingTestArea.SKIDPAD_TARGET_RADIUS;
            out.centerZ = HandlingTestArea.SKIDPAD_Z + radialZ
                    * HandlingTestArea.SKIDPAD_TARGET_RADIUS;
            out.tangentX = -radialZ;
            out.tangentZ = radialX;
            out.signedOffset = radius - HandlingTestArea.SKIDPAD_TARGET_RADIUS;
            float angle = (float) Math.atan2(dz, dx);
            if (angle < 0f) angle += (float) (Math.PI * 2.0);
            out.distanceAlong = angle * HandlingTestArea.SKIDPAD_TARGET_RADIUS;
        }

        for (int routeIndex = 0; routeIndex < ROUTES.length; routeIndex++) {
            Route route = ROUTES[routeIndex];
            if (route.kind == COUNTY_BRIDGE &&
                    belowBridgeDeck(x, z, vehicleY)) continue;
            if (!insideBounds(route, x, z, Math.max(0f, out.edgeDistance))) continue;
            float[] points = route.points;
            for (int i = 2; i < points.length; i += 2) {
                float x0 = points[i - 2], z0 = points[i - 1];
                float dx = points[i] - x0, dz = points[i + 1] - z0;
                float length2 = dx * dx + dz * dz;
                if (length2 < .0001f) continue;
                float t = clamp(((x - x0) * dx + (z - z0) * dz) / length2, 0f, 1f);
                float nearX = x0 + dx * t, nearZ = z0 + dz * t;
                float offsetX = x - nearX, offsetZ = z - nearZ;
                float distance = (float) Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
                float edge = distance - route.halfWidth;
                if (edge >= out.edgeDistance) continue;
                float length = (float) Math.sqrt(length2);
                out.kind = route.kind;
                out.surface = route.surface;
                out.lanes = route.lanes;
                out.edgeDistance = edge;
                out.centerX = nearX;
                out.centerZ = nearZ;
                out.tangentX = dx / length;
                out.tangentZ = dz / length;
                out.signedOffset = (offsetX * dz - offsetZ * dx) / length;
                out.distanceAlong = route.cumulative[i / 2 - 1] + length * t;
            }
        }

        float deck = bridgeDeckHeight(x, z);
        if (!Float.isNaN(deck) && vehicleY > deck - .6f) {
            out.kind = COUNTY_BRIDGE;
            out.surface = SURFACE_ASPHALT;
            out.lanes = 2;
            out.edgeDistance = Math.abs(z - BRIDGE_Z) - BRIDGE_HALF_WIDTH;
            out.centerX = x;
            out.centerZ = BRIDGE_Z;
            out.tangentX = 1f;
            out.tangentZ = 0f;
            out.signedOffset = BRIDGE_Z - z;
            out.distanceAlong = x + 220f;
        } else if (out.edgeDistance > SHOULDER_BLEND) {
            out.kind = OFFROAD;
            out.surface = SURFACE_GRASS;
            out.lanes = 0;
        }
        out.height = drivingSurfaceHeight(x, z, vehicleY);
        out.asphaltBlend = asphaltBlend(x, z, vehicleY);
        float gravel = out.asphaltBlend == 1f ? 0f
                : gravelBlendWithoutAsphalt(x, z) * (1f - out.asphaltBlend);
        out.grip = GRASS_GRIP + (ASPHALT_GRIP - GRASS_GRIP) * out.asphaltBlend
                + (GRAVEL_GRIP - GRASS_GRIP) * gravel;
        out.offroadBlend = clamp((ASPHALT_GRIP - out.grip)
                / (ASPHALT_GRIP - GRASS_GRIP), 0f, 1f);
    }

    public static int roadKind(float x, float z, float vehicleY) {
        if (activeMap == MAP_NURBURGRING_GP) {
            NurburgringGpTrack.Query q = new NurburgringGpTrack.Query();
            NurburgringGpTrack.query(x, z, q);
            if (!q.nearTrack) return OFFROAD;
            return (q.zone == NurburgringGpTrack.ZONE_TRACK
                    || q.zone == NurburgringGpTrack.ZONE_KERB
                    || q.zone == NurburgringGpTrack.ZONE_PIT_LANE
                    || q.zone == NurburgringGpTrack.ZONE_RUNOFF_ASPHALT)
                    ? RACE_CIRCUIT : OFFROAD;
        }
        float deck = bridgeDeckHeight(x, z);
        if (!Float.isNaN(deck) && vehicleY > deck - .6f) return COUNTY_BRIDGE;
        if (Math.abs(x) <= highwayHalfWidth(z)) return HIGHWAY;
        if (rectangleDistance(x, z, REST_X, REST_Z, REST_HALF_X, REST_HALF_Z) <= 0f)
            return REST_AREA;
        if (skidpadEdgeDistance(x, z) <= 0f) return TEST_SKIDPAD;
        int kind = OFFROAD;
        float nearest = 0f;
        for (int i = 0; i < ROUTES.length; i++) {
            Route r = ROUTES[i];
            if (r.kind == COUNTY_BRIDGE && belowBridgeDeck(x, z, vehicleY))
                continue;
            float edge = routeEdgeDistance(r, x, z, 0f);
            if (edge <= nearest) {
                nearest = edge;
                kind = r.kind;
            }
        }
        return kind;
    }

    /** Marking classification can drive road overlays without texture assets. */
    public static int markingAt(float x, float z, float vehicleY) {
        if (activeMap == MAP_NURBURGRING_GP) return MARK_NONE;
        float deck = bridgeDeckHeight(x, z);
        if (!Float.isNaN(deck) && vehicleY > deck - .6f)
            return centerAndEdgeMarking(BRIDGE_Z - z, BRIDGE_HALF_WIDTH, x + 220f, false);
        if (Math.abs(x) <= highwayHalfWidth(z)) {
            float halfWidth = highwayHalfWidth(z);
            if (Math.abs(Math.abs(x) - (halfWidth - 1.2f)) < .10f)
                return MARK_EDGE_WHITE;
            if (Math.abs(x) < .22f)
                return halfWidth < 11.3f && positiveModulo(z, 16f) > 5f
                        ? MARK_NONE : MARK_CENTER_YELLOW;
            if (halfWidth >= 11.3f && Math.abs(Math.abs(x) - 5.85f) < .10f
                    && positiveModulo(z, 24f) < 6f) return MARK_LANE_WHITE;
            return MARK_NONE;
        }
        int stall = parkingMarking(x, z);
        if (stall != MARK_NONE) return stall;
        float padEdge = skidpadEdgeDistance(x, z);
        if (Math.abs(padEdge + .55f) < .11f) return MARK_EDGE_WHITE;
        for (int r = 0; r < ROUTES.length; r++) {
            Route route = ROUTES[r];
            if (route.surface != SURFACE_ASPHALT ||
                    (route.kind == COUNTY_BRIDGE && belowBridgeDeck(x, z, vehicleY)) ||
                    !insideBounds(route, x, z, 1f)) continue;
            float[] p = route.points;
            for (int i = 2; i < p.length; i += 2) {
                float dx = p[i] - p[i - 2], dz = p[i + 1] - p[i - 1];
                float length2 = dx * dx + dz * dz;
                if (length2 < .0001f) continue;
                float t = clamp(((x - p[i - 2]) * dx + (z - p[i - 1]) * dz)
                        / length2, 0f, 1f);
                float len = (float) Math.sqrt(length2);
                float offX = x - p[i - 2] - dx * t;
                float offZ = z - p[i - 1] - dz * t;
                float reach = route.halfWidth + .12f;
                if (offX * offX + offZ * offZ > reach * reach) continue;
                float signed = ((x - p[i - 2]) * dz - (z - p[i - 1]) * dx) / len;
                float along = route.cumulative[i / 2 - 1] + len * t;
                int marking = centerAndEdgeMarking(signed, route.halfWidth, along, true);
                if (marking != MARK_NONE) return marking;
            }
        }
        return MARK_NONE;
    }

    private static boolean belowBridgeDeck(float x, float z, float vehicleY) {
        float deck = bridgeDeckHeight(x, z);
        return !Float.isNaN(deck) && vehicleY <= deck - .6f;
    }

    private static int centerAndEdgeMarking(float signed, float halfWidth,
                                            float along, boolean dashedCenter) {
        if (Math.abs(Math.abs(signed) - (halfWidth - .5f)) < .095f)
            return MARK_EDGE_WHITE;
        if (Math.abs(signed) < .10f && (!dashedCenter || positiveModulo(along, 18f) < 7f))
            return MARK_CENTER_YELLOW;
        return MARK_NONE;
    }

    private static int parkingMarking(float x, float z) {
        if (Math.abs(x - REST_X) > REST_HALF_X || Math.abs(z - REST_Z) > REST_HALF_Z)
            return MARK_NONE;
        if ((Math.abs(x - 169f) < .09f || Math.abs(x - 180f) < .09f ||
                Math.abs(x - 202f) < .09f || Math.abs(x - 213f) < .09f)
                && z > -113f && z < -11f) return MARK_PARKING_WHITE;
        for (int i = 0; i < 9; i++) {
            float stallZ = -114.6f + i * 13.2f;
            if (Math.abs(z - stallZ) < .09f &&
                    ((x > 169f && x < 180f) || (x > 202f && x < 213f)))
                return MARK_PARKING_WHITE;
        }
        return MARK_NONE;
    }

    private static float routeEdgeDistance(Route route, float x, float z, float margin) {
        if (!insideBounds(route, x, z, margin)) return Float.POSITIVE_INFINITY;
        float nearest2 = Float.POSITIVE_INFINITY;
        float[] p = route.points;
        for (int i = 2; i < p.length; i += 2) {
            float dx = p[i] - p[i - 2], dz = p[i + 1] - p[i - 1];
            float length2 = dx * dx + dz * dz;
            if (length2 < .0001f) continue;
            float t = clamp(((x - p[i - 2]) * dx + (z - p[i - 1]) * dz)
                    / length2, 0f, 1f);
            float offX = x - p[i - 2] - dx * t;
            float offZ = z - p[i - 1] - dz * t;
            nearest2 = Math.min(nearest2, offX * offX + offZ * offZ);
        }
        return (float) Math.sqrt(nearest2) - route.halfWidth;
    }

    /** Signed distance to the solid asphalt skidpad, without distant square roots. */
    private static float skidpadEdgeDistance(float x, float z) {
        float dx = x - HandlingTestArea.SKIDPAD_X;
        float dz = z - HandlingTestArea.SKIDPAD_Z;
        float reach = HandlingTestArea.SKIDPAD_RADIUS + TERRAIN_BLEND;
        if (Math.abs(dx) > reach || Math.abs(dz) > reach)
            return Float.POSITIVE_INFINITY;
        return (float) Math.hypot(dx, dz) - HandlingTestArea.SKIDPAD_RADIUS;
    }

    private static boolean insideBounds(Route route, float x, float z, float margin) {
        float reach = route.halfWidth + margin;
        return x >= route.minX - reach && x <= route.maxX + reach
                && z >= route.minZ - reach && z <= route.maxZ + reach;
    }

    private static float rawTerrain(float x, float z) {
        float rolling = .40f * (float) Math.sin(x * .115f) * (float) Math.cos(z * .105f)
                + .14f * (float) Math.sin(x * .38f + z * .11f);
        float longHills = .52f * (float) Math.sin(x * .010f + z * .006f)
                + .34f * (float) Math.cos(z * .017f - x * .007f);
        float facilityWest = 2.35f * gaussian((x + 37f) / 12f, (z - 5f) / 19f);
        float facilityEast = 1.95f * gaussian((x - 38f) / 15f, (z + 48f) / 22f);
        float scenicRise = 4.4f * gaussian((x + 102f) / 65f, (z + 265f) / 115f);
        float easternRise = 2.8f * gaussian((x - 223f) / 78f, (z + 360f) / 143f);
        float southernBluffs = 5.8f * gaussian((x + 270f) / 75f, (z + 960f) / 165f)
                + 2.8f * gaussian((x + 103f) / 81f, (z + 1080f) / 145f);
        return rolling + longHills + facilityWest + facilityEast + scenicRise
                + easternRise + southernBluffs;
    }

    private static float rectangleDistance(float x, float z, float centerX,
                                           float centerZ, float halfX, float halfZ) {
        float dx = Math.abs(x - centerX) - halfX;
        float dz = Math.abs(z - centerZ) - halfZ;
        if (dx <= 0f && dz <= 0f) return Math.max(dx, dz);
        return (float) Math.sqrt(Math.max(0f, dx) * Math.max(0f, dx)
                + Math.max(0f, dz) * Math.max(0f, dz));
    }

    private static float gaussian(float x, float z) {
        return (float) Math.exp(-.5f * (x * x + z * z));
    }

    private static float catmull(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return .5f * ((2f * p1) + (-p0 + p2) * t
                + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2
                + (-p0 + 3f * p1 - 3f * p2 + p3) * t3);
    }

    private static float positiveModulo(float value, float modulus) {
        float remainder = value % modulus;
        return remainder < 0f ? remainder + modulus : remainder;
    }

    private static float smoothstep(float a, float b, float value) {
        float t = clamp((value - a) / (b - a), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }
}
