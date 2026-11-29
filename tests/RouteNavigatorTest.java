package com.impactvalley.mobile;

/** Connectivity and altitude checks for the actual drivable road graph. */
public final class RouteNavigatorTest {
    private static int assertions;

    public static void main(String[] args) {
        catalogAndAllDestinationsConnect();
        bridgeCannotBeReachedThroughTheUnderpass();
        restRouteAdvancesAndArrives();
        highwayHeadingProducesDirections();
        alternatePavedRoadTriggersFreshGuidance();
        fallingFromBridgeRequiresARealRampRoute();
        highwayBeyondGraphEndsKeepsStableGuidance();
        frontageLoopNavigatesFromBothHighwayEnds();
        gravelRouteReportsPhysicalDistance();
        allMapLocationsFollowDrivableRoads();
        System.out.println("Route navigator tests passed (" + assertions
                + " assertions)");
    }

    private static void catalogAndAllDestinationsConnect() {
        check(RouteNavigator.destinationCount() == 10,
                "Ten named destinations cover the road map");
        RouteNavigator route = new RouteNavigator();
        for (int i = 0; i < RouteNavigator.destinationCount(); i++) {
            RouteNavigator.Destination destination =
                    RouteNavigator.destination(i);
            check(destination.name.length() >= 8,
                    "Every destination has a readable name");
            check(route.plan(0f, 15f, 1.075f, i),
                    "Destination " + i + " connects to the crash facility");
            check(route.hasRoute() && route.waypointCount() >= 1,
                    "A connected route contains drivable waypoints");
            check(Float.isFinite(route.distanceRemainingMetres())
                            && route.distanceRemainingMetres() >= 0f,
                    "Distance estimate stays finite");
            for (int p = 0; p < route.waypointCount(); p++) {
                check(Float.isFinite(route.waypointX(p))
                                && Float.isFinite(route.waypointY(p))
                                && Float.isFinite(route.waypointZ(p)),
                        "Graph waypoints have finite world coordinates");
            }
            route.update(destination.x, destination.z,
                    destination.y + 1.075f, 0f);
            check(route.hasArrived(),
                    "Arriving at the drivable surface completes destination " + i);
        }
    }

    private static void bridgeCannotBeReachedThroughTheUnderpass() {
        check(RouteNavigator.bridgeSeparatedFromHighway(),
                "Raised bridge and highway underpass have no direct graph edge");
        RouteNavigator route = new RouteNavigator();
        check(route.plan(0f, RoadNetwork.BRIDGE_Z, 1.075f, 2),
                "A driver under the bridge can still find a road route to the deck");
        check(route.distanceRemainingMetres() > 250f,
                "Underpass navigation must use a ramp instead of a vertical jump");
        boolean visitsRamp = false;
        for (int i = 0; i < route.waypointCount(); i++) {
            float x = route.waypointX(i);
            float z = route.waypointZ(i);
            if (Math.abs(z - RoadNetwork.BRIDGE_Z) < 10f
                    && Math.abs(x) > 80f && Math.abs(x) < 145f)
                visitsRamp = true;
        }
        check(visitsRamp, "The underpass-to-deck route includes a bridge ramp");
    }

    private static void restRouteAdvancesAndArrives() {
        RouteNavigator route = new RouteNavigator();
        check(route.plan(0f, 15f, 1.075f, 1),
                "Rest area is connected through east service access");
        float firstDistance = route.distanceRemainingMetres();
        check(firstDistance > 150f && firstDistance < 1200f,
                "Rest area distance is plausible from the facility: " + firstDistance);
        route.update(145f, RoadNetwork.REST_Z, 1.075f,
                (float) Math.PI * .5f);
        check(route.distanceRemainingMetres() < firstDistance,
                "Approaching the access road reduces remaining distance");
        route.update(RoadNetwork.REST_X, RoadNetwork.REST_Z, 1.075f, 0f);
        check(route.hasArrived(), "Stopping at the rest area completes navigation");
        check(route.distanceRemainingMetres() == 0f,
                "Arrival clears remaining distance");
        check("DESTINATION REACHED".equals(route.instruction()),
                "Arrival has clear HUD wording");
        route.clear();
        check(!route.hasRoute(), "Route can be cleared for free drive");
    }

    private static void highwayHeadingProducesDirections() {
        RouteNavigator route = new RouteNavigator();
        check(route.plan(0f, 1020f, 1.075f, 0),
                "Facility is reachable from a distant highway start");
        route.update(0f, 1020f, 1.075f, 0f);
        check(route.instruction().equals("CONTINUE AHEAD"),
                "Northbound car sees an ahead instruction toward the facility");
        route.update(0f, 1020f, 1.075f, (float) Math.PI);
        check(route.instruction().startsWith("TURN AROUND"),
                "Opposite-heading car receives a turn-around instruction");
    }

    private static void alternatePavedRoadTriggersFreshGuidance() {
        RouteNavigator route = new RouteNavigator();
        check(route.plan(0f, 15f, 1.075f, 1),
                "The facility initially has a rest-stop route");
        // The driver takes the southern sweeper instead of the suggested
        // northern connector and joins the east service road heading north.
        route.update(145f, -320f, 1.075f, (float) Math.PI);
        check(route.hasRoute() && route.destinationIndex() == 1,
                "Rerouting keeps the selected rest-stop destination");
        check(route.distanceRemainingMetres() > 250f
                        && route.distanceRemainingMetres() < 380f,
                "Service-road remaining distance is about 300 m, not the stale 1200 m");
        check(Math.abs(route.nextWaypointX() - 145f) < 3f
                        && route.nextWaypointZ() > -320f,
                "The next arrow remains on the northbound service road");
        check("CONTINUE AHEAD".equals(route.instruction()),
                "Northbound service-road driver is not sent across the field");
        float afterReroute = route.distanceRemainingMetres();
        route.update(145f, -300f, 1.075f, (float) Math.PI);
        check(route.distanceRemainingMetres() < afterReroute
                        && "CONTINUE AHEAD".equals(route.instruction()),
                "Continuing along the alternate road keeps guidance stable");
    }

    private static void fallingFromBridgeRequiresARealRampRoute() {
        RouteNavigator route = new RouteNavigator();
        float startX = RoadNetwork.routePointX(5, 5);
        float startZ = RoadNetwork.routePointZ(5, 5);
        check(route.plan(startX, startZ,
                        RoadNetwork.bridgeDeckHeight(startX, startZ) + 1.075f, 3),
                "A bridge-deck driver can route to the west scenic destination");
        check(route.distanceRemainingMetres() < 600f,
                "The deck has a nearby western road exit");
        route.update(0f, RoadNetwork.BRIDGE_Z, 1.075f, 0f);
        check(route.distanceRemainingMetres() > 1000f,
                "A driver below the bridge is rerouted via a physical ramp");
        check(Math.abs(route.waypointY(0)) < .01f,
                "The new path starts on the highway underpass level");
        float underpassDistance = route.distanceRemainingMetres();
        for (int i = 0; i < 8; i++)
            route.update(0f, RoadNetwork.BRIDGE_Z - i,
                    1.075f, 0f);
        check(route.distanceRemainingMetres() <= underpassDistance + 8f
                        && Math.abs(route.waypointY(0)) < .01f,
                "Small underpass movements do not oscillate back to the deck route");
    }

    private static void highwayBeyondGraphEndsKeepsStableGuidance() {
        RouteNavigator route = new RouteNavigator();
        check(route.plan(0f, 2500f, 1.075f, 0),
                "The endless highway beyond the graph still finds the facility");
        float original = route.distanceRemainingMetres();
        route.update(0f, 2400f, 1.075f, 0f);
        check(original - route.distanceRemainingMetres() > 90f
                        && original - route.distanceRemainingMetres() < 110f,
                "A 100 m straight drive decreases the estimate by 100 m");
        check("CONTINUE AHEAD".equals(route.instruction()),
                "The outer highway does not trigger a spurious turn");
        check(route.plan(0f, -2500f, 1.075f, 8),
                "The south streamed highway also reaches the northern destination");
        original = route.distanceRemainingMetres();
        route.update(0f, -2400f, 1.075f, (float) Math.PI);
        check(original - route.distanceRemainingMetres() > 90f
                        && original - route.distanceRemainingMetres() < 110f,
                "The far southern straight also preserves its distance estimate");
    }

    private static void frontageLoopNavigatesFromBothHighwayEnds() {
        RouteNavigator route = new RouteNavigator();
        int frontageDestination = 9;
        check("NORTH FRONTAGE".equals(
                        RouteNavigator.destination(frontageDestination).name),
                "new destination has a readable map label");
        check(route.plan(0f, 1950f, 1.075f, frontageDestination),
                "north highway can enter the frontage at its northern merge");
        boolean usedNorthernMerge = false;
        for (int i = 0; i < route.waypointCount(); i++) {
            float x = route.waypointX(i), z = route.waypointZ(i);
            if (x > 50f && z > 1500f) usedNorthernMerge = true;
        }
        check(usedNorthernMerge,
                "northern route reaches frontage through its actual north merge");
        check(route.distanceRemainingMetres() > 750f
                        && route.distanceRemainingMetres() < 1250f,
                "highway-to-frontage distance follows the short north connection");

        check(route.plan(145f, 1100f, 1.075f, 0),
                "frontage connects south through service and north connector");
        boolean usedSouthJunction = false;
        for (int i = 0; i < route.waypointCount(); i++) {
            float x = route.waypointX(i), z = route.waypointZ(i);
            if (Math.hypot(x - 145f, z - 310f) < 5f)
                usedSouthJunction = true;
        }
        check(usedSouthJunction,
                "southbound frontage route passes through the existing junction");
        check(route.distanceRemainingMetres() > 1100f
                        && route.distanceRemainingMetres() < 1700f,
                "frontage-to-facility route has a plausible driven distance");
        float before = route.distanceRemainingMetres();
        route.update(145f, 1050f, 1.075f, 0f);
        check(route.distanceRemainingMetres() < before,
                "moving south along the frontage advances navigation");
    }

    private static void gravelRouteReportsPhysicalDistance() {
        RouteNavigator route = new RouteNavigator();
        int trailDestination = 4;
        check(route.plan(0f, 15f, 1.075f, trailDestination),
                "the facility reaches the gravel trail");
        float physicalMetres = (float) Math.hypot(route.waypointX(0),
                route.waypointZ(0) - 15f);
        for (int i = 1; i < route.waypointCount(); i++)
            physicalMetres += (float) Math.hypot(
                    route.waypointX(i) - route.waypointX(i - 1),
                    route.waypointZ(i) - route.waypointZ(i - 1));
        RouteNavigator.Destination goal = RouteNavigator.destination(trailDestination);
        int last = route.waypointCount() - 1;
        physicalMetres += (float) Math.hypot(
                route.waypointX(last) - goal.x, route.waypointZ(last) - goal.z);
        check(Math.abs(route.distanceRemainingMetres() - physicalMetres) < 10f,
                "HUD metres should measure driven length, not gravel route penalty: "
                        + route.distanceRemainingMetres() + "/" + physicalMetres);
    }

    private static void allMapLocationsFollowDrivableRoads() {
        RouteNavigator route = new RouteNavigator();
        float[][] locations = {
                {0f, 15f},
                {-3.3f, 320f},
                {3.3f, -355f},
                {RoadNetwork.parkingStallX(3), RoadNetwork.parkingStallZ(3)},
                {RoadNetwork.routePointX(7, 10), RoadNetwork.routePointZ(7, 10)},
                {RoadNetwork.routePointX(5, 5), RoadNetwork.routePointZ(5, 5)},
                {145f, 1100f},
                {CityDistrict.SPAWN_X, CityDistrict.SPAWN_Z}
        };
        for (int s = 0; s < locations.length; s++) {
            float sx = locations[s][0], sz = locations[s][1];
            float sDeck = RoadNetwork.bridgeDeckHeight(sx, sz);
            float sy = (Float.isNaN(sDeck) ? RoadNetwork.terrainHeight(sx, sz) : sDeck) + 1.075f;
            for (int g = 0; g < locations.length; g++) {
                if (s == g) continue;
                float gx = locations[g][0], gz = locations[g][1];
                float gDeck = RoadNetwork.bridgeDeckHeight(gx, gz);
                float gy = Float.isNaN(gDeck) ? RoadNetwork.terrainHeight(gx, gz) : gDeck;
                check(route.planToPoint(sx, sz, sy, "GOAL_" + g, gx, gz, gy),
                        "Map spawn " + s + " routes to " + g);
                int startWp = route.nextWaypointIndex();
                assertSegmentOnRoad(route.routeStartX(), route.routeStartY(), route.routeStartZ(),
                        route.waypointX(startWp), route.waypointY(startWp), route.waypointZ(startWp),
                        "Entry segment " + s + "->" + g + " stays on drivable road");
                for (int i = startWp; i + 1 < route.waypointCount(); i++) {
                    assertSegmentOnRoad(
                            route.waypointX(i), route.waypointY(i), route.waypointZ(i),
                            route.waypointX(i + 1), route.waypointY(i + 1), route.waypointZ(i + 1),
                            "Route segment " + i + " (" + s + "->" + g + ") stays on drivable road");
                }
            }
        }
    }

    private static void assertSegmentOnRoad(float x0, float y0, float z0,
                                            float x1, float y1, float z1,
                                            String reason) {
        float length = (float) Math.hypot(x1 - x0, z1 - z0);
        if (length < 4f) return;
        int samples = Math.max(2, (int) Math.ceil(length / 8f));
        for (int k = 1; k < samples; k++) {
            float t = k / (float) samples;
            float mx = x0 + (x1 - x0) * t;
            float my = y0 + (y1 - y0) * t;
            float mz = z0 + (z1 - z0) * t;
            check(RoadNetwork.roadKind(mx, mz, my + 1.075f) != RoadNetwork.OFFROAD,
                    reason + " at (" + mx + ", " + mz + ")");
        }
    }

    private static void check(boolean condition, String reason) {
        assertions++;
        if (!condition) throw new AssertionError(reason);
    }
}
