package com.impactvalley.mobile;

/** Deterministic geometry and surface checks for the procedural road network. */
public final class RoadNetworkTest {
    private static int assertions;

    public static void main(String[] args) {
        endlessHighwayKeepsAUsableSpeedRun();
        connectedBranchesFormADriveableLoop();
        southernAlternativesConnectAndHoldSpeed();
        northernFrontageAddsConnectedHighSpeedAsphalt();
        provingGroundConnectsAndStaysDriveable();
        terrainAndSurfaceMaterialsMatchRoutes();
        bridgeHasTwoIndependentDrivingLevels();
        restAreaHasRealParkingGeometry();
        laneAndMarkingQueriesStayConsistent();
        sampledGeometryAndTerrainStayFinite();
        System.out.println("Road network tests passed (" + assertions + " assertions)");
    }

    private static void endlessHighwayKeepsAUsableSpeedRun() {
        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        float[] distances = {-100000f, -2000f, -620f, -200f, -90f,
                0f, 90f, 200f, 2000f, 100000f};
        for (float z : distances) {
            RoadNetwork.sample(0f, z, 1.1f, sample);
            check(sample.kind == RoadNetwork.HIGHWAY, "highway remains open at " + z);
            near(sample.height, 0f, .0001f, "highway is level");
            near(sample.grip, 1.07f, .001f, "highway has asphalt grip");
            check(sample.edgeDistance < -7.9f, "main carriageway has useful width");
            check(RoadNetwork.highwayLaneCount(z) >= 2, "at least two lanes");
        }
        near(RoadNetwork.highwayHalfWidth(0f), 8f, .0001f,
                "facility narrowing preserves two lane road");
        near(RoadNetwork.highwayHalfWidth(200f), 12f, .0001f,
                "open highway has four lane width");
        check(RoadNetwork.highwayLaneCount(0f) == 2, "facility lane count");
        check(RoadNetwork.highwayLaneCount(200f) == 4, "open highway lane count");
        for (int lane = 0; lane < 4; lane++) {
            float center = RoadNetwork.highwayLaneCenter(lane, 200f);
            check(Math.abs(center) < 11f, "lane is on the carriageway");
            if (lane > 0) check(center > RoadNetwork.highwayLaneCenter(lane - 1, 200f),
                    "lanes ordered from west to east");
        }
    }

    private static void connectedBranchesFormADriveableLoop() {
        int sweeper = route(RoadNetwork.EAST_SWEEPER);
        int service = route(RoadNetwork.EAST_SERVICE);
        int north = route(RoadNetwork.NORTH_CONNECTOR);
        int county = route(RoadNetwork.COUNTY_BRIDGE);
        int west = route(RoadNetwork.WEST_SCENIC);
        int trail = route(RoadNetwork.DIRT_TRAIL);
        int spur = route(RoadNetwork.WEST_SPUR);
        check(RoadNetwork.routeLength(sweeper) > 315f, "long east sweeper");
        check(RoadNetwork.routeLength(service) > 1000f, "kilometre service road");
        check(RoadNetwork.routeLength(west) > 890f, "long west scenic route");
        check(RoadNetwork.routeLength(county) > 440f, "cross valley county road");
        connected(lastX(sweeper), lastZ(sweeper),
                RoadNetwork.routePointX(service, 2), RoadNetwork.routePointZ(service, 2),
                .1f, "sweeper meets east service road");
        connected(lastX(service), lastZ(service),
                RoadNetwork.routePointX(north, 0), RoadNetwork.routePointZ(north, 0),
                .1f, "service road meets northern connector");
        connected(lastX(north), lastZ(north), 0f, 275f,
                .1f, "northern connector returns to highway");
        connected(RoadNetwork.routePointX(west, 0), RoadNetwork.routePointZ(west, 0),
                -175f, -620f, .1f, "west scenic road starts at county road");
        connected(lastX(west), lastZ(west), 0f, 270f,
                .1f, "west scenic road returns to highway");
        connected(lastX(trail), lastZ(trail), -181f, -475f,
                .1f, "trail reaches western scenic road");
        connected(RoadNetwork.routePointX(trail, 0), RoadNetwork.routePointZ(trail, 0),
                lastX(spur), lastZ(spur), .1f, "trail starts at facility spur");
        check(RoadNetwork.roadEdgeDistance(145f, -620f) < 0f,
                "east service and county road physically intersect");
        check(RoadNetwork.roadEdgeDistance(-181f, -475f) < 0f,
                "west scenic road and dirt trail physically intersect");
    }

    private static void terrainAndSurfaceMaterialsMatchRoutes() {
        float[] pavedX = {0f, 81f, 145f, 72f, 0f};
        float[] pavedZ = {-1000f, -392f, 0f, 303f, 1000f};
        for (int i = 0; i < pavedX.length; i++) {
            check(RoadNetwork.asphaltBlend(pavedX[i], pavedZ[i]) > .9f,
                    "branch surface is paved at sample " + i);
            check(RoadNetwork.terrainHeight(pavedX[i], pavedZ[i]) < .12f,
                    "paved road grading is close to zero");
        }
        check(RoadNetwork.gravelBlend(-72f, -260f) > .7f,
                "trail has gravel coverage");
        float dirtGrip = RoadNetwork.surfaceGrip(-72f, -260f, 1.1f);
        check(dirtGrip > .76f && dirtGrip < 1.0f,
                "gravel grip lies between grass and pavement");
        check(RoadNetwork.asphaltBlend(300f, -300f) < .02f,
                "remote meadow stays unpaved");
        check(RoadNetwork.offroadBlend(300f, -300f, 1.1f) > .95f,
                "remote meadow has offroad tire sound mix");
        check(RoadNetwork.offroadBlend(145f, 0f, 1.1f) < .02f,
                "service road has asphalt tire sound mix");
        check(RoadNetwork.terrainHeight(-22f, -40f) > .25f,
                "facility launch ramp remains driveable");
        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        RoadNetwork.sample(-72f, -260f, 1.1f, sample);
        check(sample.kind == RoadNetwork.DIRT_TRAIL,
                "trail lane and surface can be identified");
        check(sample.surface == RoadNetwork.SURFACE_GRAVEL,
                "trail material is gravel");
        check(sample.lanes == 1, "trail is a single track");
    }

    private static void southernAlternativesConnectAndHoldSpeed() {
        int bypass = route(RoadNetwork.SOUTH_BYPASS);
        int hill = route(RoadNetwork.WEST_HILL_CONNECTOR);
        int service = route(RoadNetwork.EAST_SERVICE);
        int scenic = route(RoadNetwork.WEST_SCENIC);
        int county = route(RoadNetwork.COUNTY_BRIDGE);
        check(RoadNetwork.routeLength(bypass) > 780f,
                "south bypass adds a substantial high-speed road");
        check(RoadNetwork.routeLength(hill) > 600f,
                "west hill connector is a substantial route");
        connected(RoadNetwork.routePointX(bypass, 0), RoadNetwork.routePointZ(bypass, 0),
                0f, -1510f, .01f, "south bypass opens from the highway");
        connected(lastX(bypass), lastZ(bypass),
                RoadNetwork.routePointX(service, 0), RoadNetwork.routePointZ(service, 0),
                .01f, "south bypass merges into east service road");
        connected(RoadNetwork.routePointX(hill, 0), RoadNetwork.routePointZ(hill, 0),
                0f, -1180f, .01f, "west hill road opens from the highway");
        connected(lastX(hill), lastZ(hill),
                RoadNetwork.routePointX(scenic, 0), RoadNetwork.routePointZ(scenic, 0),
                .01f, "west hill road joins scenic road");
        connected(lastX(hill), lastZ(hill),
                RoadNetwork.routePointX(county, 1), RoadNetwork.routePointZ(county, 1),
                .01f, "west hill road joins county road");
        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        RoadNetwork.sample(197f, -1080f, 1.1f, sample);
        check(sample.kind == RoadNetwork.SOUTH_BYPASS,
                "southern straight is identified as the bypass");
        RoadNetwork.sample(-184f, -800f, 1.1f, sample);
        check(sample.kind == RoadNetwork.WEST_HILL_CONNECTOR,
                "western straight is identified as the hill connector");
        for (int route : new int[]{bypass, hill}) {
            check(RoadNetwork.routeSurface(route) == RoadNetwork.SURFACE_ASPHALT,
                    "southern route has asphalt");
            check(RoadNetwork.routeLanes(route) == 2,
                    "southern route has two driveable lanes");
            check(RoadNetwork.routeHalfWidth(route) >= 5.4f,
                    "southern route has two-lane width");
            int points = RoadNetwork.routePointCount(route);
            float priorZ = RoadNetwork.routePointZ(route, 0);
            for (int point = 1; point < points; point++) {
                float x0 = RoadNetwork.routePointX(route, point - 1);
                float z0 = RoadNetwork.routePointZ(route, point - 1);
                float x1 = RoadNetwork.routePointX(route, point);
                float z1 = RoadNetwork.routePointZ(route, point);
                check(z1 > priorZ, "southern road never doubles back on itself");
                priorZ = z1;
                float x = (x0 + x1) * .5f, z = (z0 + z1) * .5f;
                RoadNetwork.sample(x, z, 1.1f, sample);
                check(sample.edgeDistance < -2.5f,
                        "route midpoint remains well within pavement");
                check(sample.asphaltBlend > .98f,
                        "route midpoint is driveable asphalt");
                near(sample.height, RoadNetwork.routePointHeight(route, point), .12f,
                        "physics height matches rendered route grade");
            }
        }
        check(RoadNetwork.terrainHeight(-270f, -960f) > 2.5f,
                "western connector has visible bluffs nearby");
    }

    private static void northernFrontageAddsConnectedHighSpeedAsphalt() {
        int frontage = route(RoadNetwork.NORTH_FRONTAGE);
        int service = route(RoadNetwork.EAST_SERVICE);
        int north = route(RoadNetwork.NORTH_CONNECTOR);
        check(RoadNetwork.routeLength(frontage) > 1400f,
                "northern frontage contributes more than 1.4 km of asphalt");
        check(RoadNetwork.routeSurface(frontage) == RoadNetwork.SURFACE_ASPHALT
                        && RoadNetwork.routeLanes(frontage) == 2,
                "frontage is a paved two-lane road");
        connected(RoadNetwork.routePointX(frontage, 0),
                RoadNetwork.routePointZ(frontage, 0),
                lastX(service), lastZ(service), .01f,
                "frontage starts at existing east service junction");
        connected(RoadNetwork.routePointX(frontage, 0),
                RoadNetwork.routePointZ(frontage, 0),
                RoadNetwork.routePointX(north, 0),
                RoadNetwork.routePointZ(north, 0), .01f,
                "north connector remains attached at the same junction");
        connected(lastX(frontage), lastZ(frontage), 0f, 1740f,
                .01f, "frontage rejoins the northbound highway");

        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        for (int z = 360; z <= 1300; z += 20) {
            RoadNetwork.sample(145f, z, 1.075f, sample);
            check(sample.kind == RoadNetwork.NORTH_FRONTAGE,
                    "frontage straight remains a distinct road at " + z);
            check(sample.asphaltBlend > .98f && sample.edgeDistance < -5f,
                    "frontage straight has full-width paved centerline");
            check(Math.abs(sample.height) < .12f,
                    "frontage straight is smoothly graded for speed");
            check(sample.tangentZ > .99f,
                    "straight route does not unexpectedly bend");
        }
        float previousZ = RoadNetwork.routePointZ(frontage, 0);
        float precedingTangentX = Float.NaN;
        float precedingTangentZ = Float.NaN;
        for (int point = 1; point < RoadNetwork.routePointCount(frontage); point++) {
            float x0 = RoadNetwork.routePointX(frontage, point - 1);
            float z0 = RoadNetwork.routePointZ(frontage, point - 1);
            float x1 = RoadNetwork.routePointX(frontage, point);
            float z1 = RoadNetwork.routePointZ(frontage, point);
            check(z1 > previousZ, "frontage continuously heads toward north merge");
            previousZ = z1;
            float segmentLength = (float) Math.hypot(x1 - x0, z1 - z0);
            check(segmentLength < 55f,
                    "drawn road segments are short enough for a smooth merge");
            float tangentX = (x1 - x0) / segmentLength;
            float tangentZ = (z1 - z0) / segmentLength;
            if (Float.isFinite(precedingTangentX))
                check(precedingTangentX * tangentX
                                + precedingTangentZ * tangentZ > .975f,
                        "adjacent frontage segments avoid a harsh steering kink");
            precedingTangentX = tangentX;
            precedingTangentZ = tangentZ;
            RoadNetwork.sample((x0 + x1) * .5f, (z0 + z1) * .5f,
                    1.075f, sample);
            check(sample.asphaltBlend > .98f && sample.edgeDistance < -3f,
                    "entire frontage centerline remains on asphalt");
        }
        check(RoadNetwork.roadKind(145f, 1100f, 1.075f)
                        == RoadNetwork.NORTH_FRONTAGE,
                "remote frontage asphalt is classified for navigation");
        check(RoadNetwork.markingAt(145f, 1106f, 1.075f)
                        == RoadNetwork.MARK_CENTER_YELLOW,
                "frontage paints a yellow center dash");
        check(RoadNetwork.markingAt(150.3f, 1100f, 1.075f)
                        == RoadNetwork.MARK_EDGE_WHITE,
                "frontage paints a continuous shoulder line");
    }

    private static void provingGroundConnectsAndStaysDriveable() {
        int frontage = route(RoadNetwork.NORTH_FRONTAGE);
        int access = route(RoadNetwork.TEST_ACCESS);
        int drag = route(RoadNetwork.TEST_DRAG_STRIP);
        int slalom = route(RoadNetwork.TEST_SLALOM);
        int padAccess = route(RoadNetwork.TEST_SKIDPAD_ACCESS);
        check(RoadNetwork.routeLength(drag) >= 1900f,
                "drag strip includes a full acceleration run and runoff");
        near(HandlingTestArea.DRAG_END_Z - HandlingTestArea.DRAG_FINISH_Z,
                350f, .001f, "paved braking runoff follows the finish");
        connected(RoadNetwork.routePointX(access, 0),
                RoadNetwork.routePointZ(access, 0),
                145f, 680f, .001f,
                "proving-ground entrance joins the frontage road");
        connected(lastX(access), lastZ(access),
                RoadNetwork.routePointX(drag, 0), RoadNetwork.routePointZ(drag, 0),
                .001f, "access reaches drag strip");
        connected(RoadNetwork.routePointX(access, 1),
                RoadNetwork.routePointZ(access, 1),
                RoadNetwork.routePointX(slalom, 0),
                RoadNetwork.routePointZ(slalom, 0),
                .001f, "access reaches slalom lane");
        connected(RoadNetwork.routePointX(padAccess, 0),
                RoadNetwork.routePointZ(padAccess, 0),
                RoadNetwork.routePointX(drag, 0),
                RoadNetwork.routePointZ(drag, 0),
                .001f, "skidpad access joins drag staging area");
        connected(lastX(padAccess), lastZ(padAccess),
                HandlingTestArea.SKIDPAD_X,
                HandlingTestArea.SKIDPAD_Z + HandlingTestArea.SKIDPAD_RADIUS,
                .001f, "skidpad approach meets its asphalt disc");
        check(RoadNetwork.routeLength(frontage) > 1400f,
                "frontage remains connected to the original map");

        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        for (int x = 145; x <= 445; x += 25) {
            RoadNetwork.sample(x, 680f, 1.075f, sample);
            check(sample.asphaltBlend > .98f
                            && Math.abs(sample.height) < .12f,
                    "every part of the frontage entrance is paved and graded at " + x);
        }
        for (int z = 460; z < 680; z += 25) {
            RoadNetwork.sample(HandlingTestArea.SKIDPAD_X, z, 1.075f, sample);
            check(sample.asphaltBlend > .98f
                            && Math.abs(sample.height) < .12f,
                    "skidpad approach has continuous driveable asphalt at " + z);
        }
        for (int z = 720; z <= HandlingTestArea.DRAG_END_Z; z += 50) {
            RoadNetwork.sample(HandlingTestArea.DRAG_X, z, 1.075f, sample);
            check(sample.kind == RoadNetwork.TEST_DRAG_STRIP,
                    "drag lane is classified at " + z);
            check(sample.asphaltBlend > .98f && sample.edgeDistance < -9f,
                    "drag lane has wide grippy asphalt at " + z);
            check(Math.abs(sample.height) < .12f,
                    "strip is level enough for repeatable acceleration at " + z);
        }
        for (int z = 750; z <= 1500; z += 50) {
            RoadNetwork.sample(HandlingTestArea.SLALOM_X, z, 1.075f, sample);
            check(sample.kind == RoadNetwork.TEST_SLALOM
                            && sample.asphaltBlend > .98f,
                    "slalom lane stays on pavement at " + z);
        }
        RoadNetwork.sample(HandlingTestArea.SKIDPAD_X,
                HandlingTestArea.SKIDPAD_Z, 1.075f, sample);
        check(sample.kind == RoadNetwork.TEST_SKIDPAD
                        && sample.edgeDistance < -54f,
                "solid skidpad center is driveable, not a road ring");
        check(RoadNetwork.asphaltBlend(HandlingTestArea.SKIDPAD_X + 48f,
                HandlingTestArea.SKIDPAD_Z) > .98f,
                "outer circular pad remains asphalt");
        check(RoadNetwork.asphaltBlend(HandlingTestArea.SKIDPAD_X + 66f,
                HandlingTestArea.SKIDPAD_Z) < .02f,
                "pad does not pave the whole field");
        check(RoadNetwork.terrainHeight(HandlingTestArea.SKIDPAD_X,
                HandlingTestArea.SKIDPAD_Z) < .12f,
                "pad and physics share a level paved surface");
    }

    private static void bridgeHasTwoIndependentDrivingLevels() {
        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        RoadNetwork.sample(0f, RoadNetwork.BRIDGE_Z, 1.1f, sample);
        check(sample.kind == RoadNetwork.HIGHWAY,
                "low car passes under bridge on the highway");
        near(sample.height, 0f, .0001f, "underpass ground height");
        RoadNetwork.sample(0f, RoadNetwork.BRIDGE_Z, 8f, sample);
        check(sample.kind == RoadNetwork.COUNTY_BRIDGE,
                "high car uses county bridge deck");
        near(sample.height, RoadNetwork.BRIDGE_CLEARANCE, .0001f,
                "bridge deck clears highway");
        near(RoadNetwork.drivingSurfaceHeight(0f, RoadNetwork.BRIDGE_Z, 1.1f),
                0f, .0001f, "underpass height query");
        near(RoadNetwork.drivingSurfaceHeight(0f, RoadNetwork.BRIDGE_Z, 8f),
                RoadNetwork.BRIDGE_CLEARANCE, .0001f,
                "deck height query");
        // The county road is suspended above the grass east of the underpass.
        // Its centerline must not classify the ground below as the bridge.
        RoadNetwork.sample(20f, RoadNetwork.BRIDGE_Z, 1.1f, sample);
        check(sample.kind == RoadNetwork.OFFROAD,
                "the ground below the raised county road is offroad");
        check(RoadNetwork.roadKind(20f, RoadNetwork.BRIDGE_Z, 1.1f)
                        == RoadNetwork.OFFROAD,
                "navigation must not mistake the ground for the bridge");
        check(RoadNetwork.markingAt(20f, RoadNetwork.BRIDGE_Z, 1.1f)
                        == RoadNetwork.MARK_NONE,
                "bridge centerline paint must not appear below the deck");
        check(RoadNetwork.asphaltBlend(20f, RoadNetwork.BRIDGE_Z) < .02f,
                "ground texture below the raised road stays unpaved");
        RoadNetwork.SurfaceMix mix = new RoadNetwork.SurfaceMix();
        RoadNetwork.sampleSurface(20f, RoadNetwork.BRIDGE_Z, 1.1f, mix);
        check(mix.grassBlend > .98f && mix.asphaltBlend < .02f,
                "ground-level tires contact grass below the deck");
        RoadNetwork.sampleSurface(20f, RoadNetwork.BRIDGE_Z, 8f, mix);
        check(mix.asphaltBlend > .98f && mix.grassBlend < .02f,
                "deck-level tires contact asphalt at the same X/Z");
        RoadNetwork.sample(20f, RoadNetwork.BRIDGE_Z, 8f, sample);
        check(sample.kind == RoadNetwork.COUNTY_BRIDGE,
                "the same coordinates belong to the elevated deck at deck height");
        check(sample.asphaltBlend > .98f && sample.grip > 1f,
                "bridge classification and grip agree at deck height");
        float previous = RoadNetwork.bridgeDeckHeight(139f, RoadNetwork.BRIDGE_Z);
        for (int x = 138; x >= 32; x -= 2) {
            float height = RoadNetwork.bridgeDeckHeight(x, RoadNetwork.BRIDGE_Z);
            check(height >= previous - .001f, "east ramp climbs monotonically");
            check(height - previous < .21f, "east ramp is not a wall");
            previous = height;
        }
        near(previous, RoadNetwork.BRIDGE_CLEARANCE, .001f,
                "ramp reaches deck at centre span");
        check(Float.isNaN(RoadNetwork.bridgeDeckHeight(0f, -605f)),
                "deck is limited to its road footprint");
        check(Float.isNaN(RoadNetwork.bridgeDeckHeight(150f, RoadNetwork.BRIDGE_Z)),
                "deck ends at the ground approach");
        int bridge = route(RoadNetwork.COUNTY_BRIDGE);
        int highVertices = 0;
        for (int point = 0; point < RoadNetwork.routePointCount(bridge); point++)
            if (RoadNetwork.routePointHeight(bridge, point) > 6f) highVertices++;
        check(highVertices >= 3, "renderer has raised bridge vertices");
    }

    private static void restAreaHasRealParkingGeometry() {
        check(RoadNetwork.parkingStallCount() == 16, "sixteen actual marked spaces");
        check(RoadNetwork.featureCount() >= 7, "rest stop and bridge features exposed");
        check(RoadNetwork.featureType(0) == RoadNetwork.FEATURE_PARKING_LOT,
                "first footprint is the rest lot");
        for (int stall = 0; stall < RoadNetwork.parkingStallCount(); stall++) {
            float x = RoadNetwork.parkingStallX(stall);
            float z = RoadNetwork.parkingStallZ(stall);
            check(x >= RoadNetwork.REST_X - RoadNetwork.REST_HALF_X &&
                    x <= RoadNetwork.REST_X + RoadNetwork.REST_HALF_X,
                    "parking space fits inside lot laterally");
            check(z >= RoadNetwork.REST_Z - RoadNetwork.REST_HALF_Z &&
                    z <= RoadNetwork.REST_Z + RoadNetwork.REST_HALF_Z,
                    "parking space fits inside lot longitudinally");
            check(RoadNetwork.asphaltBlend(x, z) > .98f,
                    "parking space is on paved surface");
        }
        check(RoadNetwork.roadKind(RoadNetwork.REST_X, RoadNetwork.REST_Z, 1.1f)
                == RoadNetwork.REST_AREA, "rest lot has its own road type");
        check(RoadNetwork.markingAt(169f, -80f, 1.1f)
                == RoadNetwork.MARK_PARKING_WHITE, "parking stripe query");
    }

    private static void laneAndMarkingQueriesStayConsistent() {
        check(RoadNetwork.markingAt(0f, 192f, 1.1f)
                == RoadNetwork.MARK_CENTER_YELLOW, "highway centre yellow");
        check(RoadNetwork.markingAt(5.85f, 192f, 1.1f)
                == RoadNetwork.MARK_LANE_WHITE, "four lane dashed separator");
        check(RoadNetwork.markingAt(10.8f, 192f, 1.1f)
                == RoadNetwork.MARK_EDGE_WHITE, "highway edge line");
        check(RoadNetwork.markingAt(0f, 50f, 1.1f)
                == RoadNetwork.MARK_CENTER_YELLOW, "facility centre stripe");
        check(RoadNetwork.markingAt(0f, RoadNetwork.BRIDGE_Z, 8f)
                == RoadNetwork.MARK_CENTER_YELLOW, "bridge centre stripe");
        check(RoadNetwork.markingAt(300f, 300f, 1.1f)
                == RoadNetwork.MARK_NONE, "no phantom stripe off road");
        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        RoadNetwork.sample(145f, 60f, 1.1f, sample);
        check(sample.kind == RoadNetwork.EAST_SERVICE, "service road kind");
        check(sample.lanes == 2, "service road has two lanes");
        near(sample.signedOffset, 0f, .001f,
                "service road centreline is zero offset");
        near(sample.tangentZ, 1f, .001f,
                "service road tangent points north");
    }

    private static void sampledGeometryAndTerrainStayFinite() {
        for (int route = 0; route < RoadNetwork.routeCount(); route++) {
            check(RoadNetwork.routeLength(route) > 30f, "route has useful length");
            int points = RoadNetwork.routePointCount(route);
            check(points >= 2, "route exposes geometry");
            float prior = -1f;
            for (int point = 0; point < points; point++) {
                float x = RoadNetwork.routePointX(route, point);
                float z = RoadNetwork.routePointZ(route, point);
                float y = RoadNetwork.routePointHeight(route, point);
                float distance = RoadNetwork.routeDistanceAtPoint(route, point);
                finite(x, "route X");
                finite(y, "route Y");
                finite(z, "route Z");
                check(distance >= prior, "route arc length is monotonic");
                prior = distance;
            }
        }
        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        int seed = 14327;
        for (int i = 0; i < 500; i++) {
            seed = seed * 1664525 + 1013904223;
            float x = ((seed >>> 8) % 1100) - 550f;
            seed = seed * 1664525 + 1013904223;
            float z = ((seed >>> 8) % 2400) - 1200f;
            RoadNetwork.sample(x, z, 1.1f, sample);
            finite(sample.height, "terrain height");
            finite(sample.grip, "surface grip");
            finite(sample.edgeDistance, "road distance");
            check(sample.grip >= .64f && sample.grip <= 1.08f,
                    "surface grip remains bounded");
            check(sample.asphaltBlend >= 0f && sample.asphaltBlend <= 1f,
                    "asphalt blend remains bounded");
            check(sample.offroadBlend >= 0f && sample.offroadBlend <= 1f,
                    "offroad blend remains bounded");
        }
    }

    private static int route(int kind) {
        for (int route = 0; route < RoadNetwork.routeCount(); route++)
            if (RoadNetwork.routeKind(route) == kind) return route;
        throw new AssertionError("Missing route " + kind);
    }

    private static float lastX(int route) {
        return RoadNetwork.routePointX(route, RoadNetwork.routePointCount(route) - 1);
    }

    private static float lastZ(int route) {
        return RoadNetwork.routePointZ(route, RoadNetwork.routePointCount(route) - 1);
    }

    private static void connected(float ax, float az, float bx, float bz,
                                  float tolerance, String description) {
        float dx = ax - bx, dz = az - bz;
        check(dx * dx + dz * dz <= tolerance * tolerance, description);
    }

    private static void near(float actual, float expected, float tolerance,
                             String description) {
        check(Math.abs(actual - expected) <= tolerance,
                description + ": expected " + expected + ", got " + actual);
    }

    private static void finite(float actual, String description) {
        check(Float.isFinite(actual), description + " must be finite");
    }

    private static void check(boolean condition, String description) {
        assertions++;
        if (!condition) throw new AssertionError(description);
    }
}
