package com.impactvalley.mobile;

/** Verifies downtown city streets, building clearances, collisions, and routing. */
public final class CityDistrictTest {
    public static void main(String[] args) {
        cityStreetsArePavedLevelAndConnected();
        allBuildingsClearRoadsAndEachOther();
        downtownSpawnIsCleanAndRoutable();
        System.out.println("City district tests passed (" + CityDistrict.BUILDINGS.length
                + " buildings, " + CityDistrict.BLOCKS.length + " blocks)");
    }

    private static void cityStreetsArePavedLevelAndConnected() {
        RoadNetwork.Sample sample = new RoadNetwork.Sample();
        for (int a = 0; a < CityDistrict.AVENUE_X.length; a++) {
            float ax = CityDistrict.AVENUE_X[a];
            for (float z = 450f; z <= 870f; z += 15f) {
                RoadNetwork.sample(ax, z, 1.075f, sample);
                check(sample.asphaltBlend > .98f,
                        "city avenue not paved at x=" + ax + " z=" + z);
                check(Math.abs(sample.height) < .02f,
                        "city avenue not level at x=" + ax + " z=" + z + " y=" + sample.height);
            }
        }
        for (int s = 0; s < CityDistrict.STREET_Z.length; s++) {
            float sz = CityDistrict.STREET_Z[s];
            float xMax = CityDistrict.STREET_CONNECTS_HIGHWAY[s] ? 0f : CityDistrict.AVENUE_X[0];
            for (float x = CityDistrict.AVENUE_X[CityDistrict.AVENUE_X.length - 1];
                 x <= xMax; x += 14f) {
                RoadNetwork.sample(x, sz, 1.075f, sample);
                check(sample.asphaltBlend > .98f,
                        "city street not paved at x=" + x + " z=" + sz);
                check(Math.abs(sample.height) < .02f,
                        "city street not level at x=" + x + " z=" + sz + " y=" + sample.height);
            }
        }
    }

    private static void allBuildingsClearRoadsAndEachOther() {
        check(CityDistrict.BLOCKS.length >= 12,
                "expected at least 12 downtown city blocks");
        check(CityDistrict.BUILDINGS.length >= 50,
                "expected a dense city with at least 50 buildings: "
                        + CityDistrict.BUILDINGS.length);
        int matchedObstacles = 0;
        for (int i = 0; i < CityDistrict.BUILDINGS.length; i++) {
            CityDistrict.Building b = CityDistrict.BUILDINGS[i];
            float hw = b.width * .5f;
            float hd = b.depth * .5f;
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    float cx = b.x + sx * hw;
                    float cz = b.z + sz * hd;
                    float clear = RoadNetwork.roadEdgeDistance(cx, cz);
                    check(clear > 2.5f,
                            "building " + i + " corner clips road at (" + cx + "," + cz
                                    + ") clear=" + clear);
                }
            }
            for (int j = i + 1; j < CityDistrict.BUILDINGS.length; j++) {
                CityDistrict.Building other = CityDistrict.BUILDINGS[j];
                float dx = Math.abs(b.x - other.x) - (b.width + other.width) * .5f;
                float dz = Math.abs(b.z - other.z) - (b.depth + other.depth) * .5f;
                check(dx > .5f || dz > .5f,
                        "city buildings overlap: " + i + " and " + j);
            }
            for (Simulation.Obstacle o : Simulation.OBSTACLES) {
                if (o.kind == Simulation.Obstacle.BUILDING
                        && Math.abs(o.x - b.x) < .01f
                        && Math.abs(o.z - b.z) < .01f) {
                    matchedObstacles++;
                    break;
                }
            }
        }
        check(matchedObstacles == CityDistrict.BUILDINGS.length,
                "every city building must have a matching physical obstacle: "
                        + matchedObstacles + "/" + CityDistrict.BUILDINGS.length);
    }

    private static void downtownSpawnIsCleanAndRoutable() {
        check(RoadNetwork.asphaltBlend(CityDistrict.SPAWN_X, CityDistrict.SPAWN_Z) > .99f,
                "downtown spawn must be on paved boulevard");
        check(Math.abs(RoadNetwork.terrainHeight(CityDistrict.SPAWN_X, CityDistrict.SPAWN_Z)) < .02f,
                "downtown spawn must sit on level street");
        RouteNavigator nav = new RouteNavigator();
        check(nav.plan(CityDistrict.SPAWN_X, CityDistrict.SPAWN_Z, 1.075f, 0),
                "downtown city must route to Crash Facility");
        check(nav.plan(CityDistrict.SPAWN_X, CityDistrict.SPAWN_Z, 1.075f, 1),
                "downtown city must route to Rest Area");
        Simulation sim = new Simulation();
        sim.car.x = CityDistrict.SPAWN_X;
        sim.car.z = CityDistrict.SPAWN_Z;
        sim.car.yaw = CityDistrict.SPAWN_YAW;
        sim.car.y = Simulation.terrainHeight(sim.car.x, sim.car.z) + 1.075f;
        sim.randomizeTraffic(551122L);
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = .75f;
        for (int tick = 0; tick < 180; tick++) sim.step(1f / 60f, controls);
        check(sim.car.z > CityDistrict.SPAWN_Z + 12f
                        && Float.isFinite(sim.car.x) && Float.isFinite(sim.car.z),
                "driving north from downtown spawn should proceed smoothly down Central Avenue");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
