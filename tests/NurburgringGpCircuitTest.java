package com.impactvalley.mobile;

public final class NurburgringGpCircuitTest {
    public static void main(String[] args) {
        try {
            verifyTrackGeometryAndClearance();
            verifyElevationBankingAndSurfaces();
            verifyBarrierCollisionAndSlopePhysics();
            verifyLapTimerAndTrackLimits();
            verifyTrackDayTrafficControls();
            System.out.println("NurburgringGpCircuitTest OK (lapLength="
                    + Math.round(NurburgringGpTrack.LAP_LENGTH) + " m)");
        } finally {
            RoadNetwork.setActiveMap(RoadNetwork.MAP_IMPACT_VALLEY);
        }
    }

    private static void verifyTrackGeometryAndClearance() {
        float lapLen = NurburgringGpTrack.LAP_LENGTH;
        if (lapLen < 4500f || lapLen > 5800f) {
            throw new AssertionError("Unexpected Nürburgring GP lap length: " + lapLen);
        }
        int segs = NurburgringGpTrack.segmentCount();
        // Verify non-adjacent segments never self-intersect or crowd each other
        float minNonAdjacent = Float.POSITIVE_INFINITY;
        for (int i = 0; i < segs; i += 2) {
            float xi = NurburgringGpTrack.segmentX(i);
            float zi = NurburgringGpTrack.segmentZ(i);
            for (int j = i + 2; j < segs; j += 2) {
                int ringDist = Math.min(j - i, segs - (j - i));
                if (ringDist < 36) continue;
                float dx = xi - NurburgringGpTrack.segmentX(j);
                float dz = zi - NurburgringGpTrack.segmentZ(j);
                float d = (float) Math.hypot(dx, dz);
                if (d < minNonAdjacent) minNonAdjacent = d;
            }
        }
        if (minNonAdjacent < 35f) {
            throw new AssertionError("Track sections too close / self-intersecting: " + minNonAdjacent);
        }
    }

    private static void verifyElevationBankingAndSurfaces() {
        RoadNetwork.setActiveMap(RoadNetwork.MAP_NURBURGRING_GP);
        float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        float maxBankDeg = 0f;
        int segs = NurburgringGpTrack.segmentCount();
        for (int i = 0; i < segs; i++) {
            minY = Math.min(minY, NurburgringGpTrack.segmentY(i));
            maxY = Math.max(maxY, NurburgringGpTrack.segmentY(i));
            maxBankDeg = Math.max(maxBankDeg,
                    Math.abs((float) Math.toDegrees(NurburgringGpTrack.segmentBanking(i))));
        }
        if (maxY - minY < 45f) {
            throw new AssertionError("Expected >=45 m elevation range, got " + (maxY - minY));
        }
        if (maxBankDeg < 4.5f) {
            throw new AssertionError("Expected banked hairpin (>=4.5 deg), got " + maxBankDeg);
        }

        // Check kerb detection and gravel trap detection
        RoadNetwork.SurfaceMix mix = new RoadNetwork.SurfaceMix();
        boolean foundKerb = false;
        boolean foundGravel = false;
        for (int i = 0; i < segs; i++) {
            float x = NurburgringGpTrack.segmentX(i);
            float z = NurburgringGpTrack.segmentZ(i);
            float nx = NurburgringGpTrack.segmentNormalX(i);
            float nz = NurburgringGpTrack.segmentNormalZ(i);
            float hw = NurburgringGpTrack.segmentHalfWidth(i);
            if (!foundKerb && NurburgringGpTrack.segmentRightKerb(i) > 0.8f) {
                float off = hw + 0.55f;
                RoadNetwork.sampleSurface(x + nx * off, z + nz * off, 0f, mix);
                if (mix.onKerb && mix.kerbRipple > 0.1f) foundKerb = true;
            }
            if (!foundGravel && NurburgringGpTrack.segmentLeftGravel(i)) {
                float off = -(hw + 8f);
                RoadNetwork.sampleSurface(x + nx * off, z + nz * off, 0f, mix);
                if (mix.inGravelTrap && mix.gravelBlend > 0.8f) foundGravel = true;
            }
        }
        if (!foundKerb) throw new AssertionError("Failed to detect physical 3D kerb surface");
        if (!foundGravel) throw new AssertionError("Failed to detect gravel trap surface");
    }

    private static void verifyBarrierCollisionAndSlopePhysics() {
        RoadNetwork.setActiveMap(RoadNetwork.MAP_NURBURGRING_GP);
        Simulation sim = new Simulation();
        sim.configureTraffic(Simulation.TRAFFIC_DENSITY_OFF, Simulation.TRAFFIC_MODE_STANDARD, 1L);
        sim.reset();
        // Place car heading directly toward the left barrier on the main straight
        sim.car.x = -10f;
        sim.car.z = -120f;
        sim.car.y = RoadNetwork.terrainHeight(sim.car.x, sim.car.z) + 1.075f;
        sim.car.yaw = -(float) Math.PI * 0.5f; // facing -X toward left barrier
        Simulation.Controls controls = new Simulation.Controls();
        controls.throttle = 1f;
        for (int i = 0; i < 180; i++) {
            sim.step(1f / 60f, controls);
        }
        if (sim.car.x < -28f) {
            throw new AssertionError("Car penetrated past Armco barrier: x=" + sim.car.x);
        }

        // Exhaustive check: EVERY rendered left and right barrier around the entire 5,149 m loop
        // MUST report a valid inward collision normal when a vehicle reaches it!
        NurburgringGpTrack.Query q = new NurburgringGpTrack.Query();
        float[] hit = new float[3];
        int segs = NurburgringGpTrack.segmentCount();
        int checkedBarriers = 0;
        for (int i = 0; i < segs; i += 4) {
            float cx = NurburgringGpTrack.segmentX(i);
            float cz = NurburgringGpTrack.segmentZ(i);
            float nx = NurburgringGpTrack.segmentNormalX(i);
            float nz = NurburgringGpTrack.segmentNormalZ(i);
            boolean pitOpen = NurburgringGpTrack.isPitOpenZone(cx, cz);
            for (int sideIdx = 0; sideIdx < 2; sideIdx++) {
                float side = sideIdx == 0 ? -1f : 1f;
                if (pitOpen && side > 0f) continue;
                float bDist = side < 0f
                        ? NurburgringGpTrack.segmentBarrierLeft(i)
                        : NurburgringGpTrack.segmentBarrierRight(i);
                // Probe 0.6 m past the barrier line — must ALWAYS trigger collision!
                float probeX = cx + nx * side * (bDist + 0.6f);
                float probeZ = cz + nz * side * (bDist + 0.6f);
                boolean collided = NurburgringGpTrack.sampleBarrierCollision(
                        probeX, probeZ, cx, 0.35f, q, hit);
                if (!collided || hit[2] <= 0f) {
                    throw new AssertionError("Uncollidable barrier at seg=" + i
                            + " side=" + (side < 0 ? "LEFT" : "RIGHT")
                            + " pos=(" + probeX + "," + probeZ + ")");
                }
                checkedBarriers++;
            }
        }
        if (checkedBarriers < 350) {
            throw new AssertionError("Expected >=350 barrier probes, got " + checkedBarriers);
        }

        // Verify pit wall stops cars from BOTH main straight side and pit lane side
        if (!NurburgringGpTrack.sampleBarrierCollision(
                NurburgringGpTrack.PIT_WALL_X - 0.5f, 0f, 0f, 0.35f, q, hit) || hit[0] >= 0f) {
            throw new AssertionError("Pit wall failed to push back main-straight car");
        }
        if (!NurburgringGpTrack.sampleBarrierCollision(
                NurburgringGpTrack.PIT_WALL_X + 0.5f, 0f, NurburgringGpTrack.PIT_WALL_X + 6f, 0.35f, q, hit)
                || hit[0] <= 0f) {
            throw new AssertionError("Pit wall failed to push back pit-lane car");
        }
        // Verify outer pit wall stops cars on pit-building side
        if (!NurburgringGpTrack.sampleBarrierCollision(
                NurburgringGpTrack.OUTER_PIT_WALL_X + 0.2f, 0f, NurburgringGpTrack.PIT_WALL_X + 6f, 0.35f, q, hit)
                || hit[0] >= 0f) {
            throw new AssertionError("Outer pit wall failed to push back pit-lane car");
        }

        // Verify downhill slope rolls car forward naturally in neutral/coasting
        sim.reset();
        NurburgringGpTrack.SpawnPoint dunlopApproach = NurburgringGpTrack.spawn(3);
        sim.car.x = dunlopApproach.x;
        sim.car.z = dunlopApproach.z;
        sim.car.y = RoadNetwork.terrainHeight(sim.car.x, sim.car.z) + 1.075f;
        sim.car.yaw = dunlopApproach.yaw;
        Simulation.Controls coast = new Simulation.Controls();
        for (int i = 0; i < 120; i++) {
            sim.step(1f / 60f, coast);
        }
        if (sim.car.speedKmh < 3.0f) {
            throw new AssertionError("Expected car to pick up speed rolling downhill toward Dunlop, got "
                    + sim.car.speedKmh + " km/h");
        }
    }

    private static void verifyLapTimerAndTrackLimits() {
        LapTimer timer = new LapTimer();
        timer.setActive(true, 2);
        float lapLen = NurburgringGpTrack.LAP_LENGTH;
        // Start just behind S/F line and cross forward
        timer.step(0.1f, lapLen - 20f, true, false, 30f);
        timer.step(0.5f, 15f, true, false, 35f);
        if (!timer.isTimingStarted()) throw new AssertionError("Lap timer did not start on S/F crossing");

        // Advance cleanly through S1 -> S2 -> S3 -> S/F over ~95 seconds
        float s = 20f;
        for (int step = 0; step < 190; step++) {
            s += lapLen / 185f;
            if (s >= lapLen) s -= lapLen;
            timer.step(0.5f, s, true, false, 52f);
        }
        if (timer.lapCount() != 1 || !timer.hasBestLap() || !timer.isLastLapValid()) {
            throw new AssertionError("Expected 1 valid best lap, laps=" + timer.lapCount()
                    + " hasBest=" + timer.hasBestLap() + " valid=" + timer.isLastLapValid());
        }

        // Verify off-track invalidation
        for (int i = 0; i < 6; i++) {
            timer.step(0.2f, 200f + i * 10f, false, false, 25f);
        }
        if (!timer.isLapInvalid()) {
            throw new AssertionError("Expected off-track excursion to invalidate current lap");
        }

        // Verify mid-lap spawn enters clean out-lap mode rather than showing OFF-TRACK immediately
        LapTimer outLapTimer = new LapTimer();
        outLapTimer.setActive(true, 2);
        outLapTimer.step(0.1f, lapLen * 0.402f, true, false, 0f);
        if (!outLapTimer.isTimingStarted() || !outLapTimer.isOutLap() || !outLapTimer.isLapInvalid()) {
            throw new AssertionError("Expected mid-lap spawn to flag out-lap safely");
        }
        // Driving off-track on an out-lap flips it from out-lap to invalid off-track
        for (int i = 0; i < 6; i++) {
            outLapTimer.step(0.2f, lapLen * 0.41f + i * 4f, false, false, 22f);
        }
        if (outLapTimer.isOutLap() || !outLapTimer.isLapInvalid()) {
            throw new AssertionError("Expected off-track driving to clear outLap flag and mark invalid");
        }
    }

    private static void verifyTrackDayTrafficControls() {
        RoadNetwork.setActiveMap(RoadNetwork.MAP_NURBURGRING_GP);
        Simulation sim = new Simulation();
        sim.configureTraffic(Simulation.TRAFFIC_DENSITY_OFF, Simulation.TRAFFIC_MODE_STANDARD, 42L);
        if (sim.activeTrafficCount() != 0) {
            throw new AssertionError("Expected 0 cars when traffic OFF, got " + sim.activeTrafficCount());
        }
        sim.configureTraffic(Simulation.TRAFFIC_DENSITY_NORMAL, Simulation.TRAFFIC_MODE_STANDARD, 42L);
        if (sim.activeTrafficCount() != 8) {
            throw new AssertionError("Expected 8 Track Day cars for NORMAL density, got " + sim.activeTrafficCount());
        }
        float startX = sim.trafficCars[0].x;
        float startZ = sim.trafficCars[0].z;
        Simulation.Controls idle = new Simulation.Controls();
        for (int i = 0; i < 90; i++) {
            sim.step(1f / 60f, idle);
        }
        float moved = (float) Math.hypot(sim.trafficCars[0].x - startX, sim.trafficCars[0].z - startZ);
        if (moved < 12f) {
            throw new AssertionError("Track Day AI car did not drive along circuit, moved=" + moved);
        }
        sim.configureTraffic(Simulation.TRAFFIC_DENSITY_HEAVY, Simulation.TRAFFIC_MODE_FAST, 99L);
        if (sim.activeTrafficCount() != 14) {
            throw new AssertionError("Expected 14 Race Pace cars for HEAVY density, got " + sim.activeTrafficCount());
        }
        sim.configureTraffic(Simulation.TRAFFIC_DENSITY_OFF, Simulation.TRAFFIC_MODE_STANDARD, 99L);
        if (sim.activeTrafficCount() != 0) {
            throw new AssertionError("Expected 0 cars after clearing traffic");
        }
    }
}
