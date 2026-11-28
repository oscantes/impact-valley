package com.impactvalley.mobile;

/** Playback must reproduce visible damage without modifying the live simulation. */
public final class ReplayBufferTest {
    private static final float STEP = 1f / 60f;

    public static void main(String[] args) {
        emptyAndFrozenPlayback();
        interpolatedPoseAndDiscreteImpact();
        trafficAndEventCopies();
        fullTrafficCapacityIsRecorded();
        weatherHistoryMatchesPlayback();
        boundedWrapAndTeleport();
        invalidDimensionsAndClock();
        System.out.println("Replay buffer tests passed");
    }

    private static void emptyAndFrozenPlayback() {
        Simulation sim = new Simulation();
        ReplayBuffer replay = new ReplayBuffer(sim, 2, 60);
        ReplayBuffer.Frame sample = replay.newFrame();
        check(!replay.beginPlayback(), "empty buffer cannot enter playback");
        check(!replay.sample(sample), "empty buffer cannot sample");
        check(replay.record(sim, 0f), "first frame must be captured immediately");
        check(replay.beginPlayback(), "one frame is enough for a still replay");
        float liveX = sim.car.x;
        int recordedCount = replay.frameCount();
        sim.car.x = liveX + 2f;
        check(!replay.record(sim, STEP), "recording is frozen during playback");
        check(replay.frameCount() == recordedCount, "playback should not evict footage");
        check(replay.sample(sample), "single frame should sample");
        near(sample.x, liveX, "sample reflects recorded position");
        replay.endPlayback();
        near(sim.car.x, liveX + 2f, "ending playback preserves live car state");
        check(replay.record(sim, STEP), "recording resumes after playback");
    }

    private static void interpolatedPoseAndDiscreteImpact() {
        Simulation sim = new Simulation();
        ReplayBuffer replay = new ReplayBuffer(sim, 2, 2);
        ReplayBuffer.Frame sample = replay.newFrame();
        sim.car.x = 4f;
        sim.car.yaw = (float) Math.toRadians(179);
        sim.car.speedKmh = 30f;
        sim.car.rpm = 2400f;
        sim.car.gear = 2;
        sim.car.wheelSpin[0] = 5f;
        sim.car.structuralNodes[0].x = -0.8f;
        replay.record(sim, 0f);
        sim.car.x = 14f;
        sim.car.yaw = (float) Math.toRadians(-179);
        sim.car.speedKmh = 50f;
        sim.car.rpm = 3600f;
        sim.car.gear = 3;
        sim.car.wheelSpin[0] = 9f;
        sim.car.structuralNodes[0].x = -0.4f;
        sim.car.roofDamage = .7f;
        sim.car.damageEvents.add(new Simulation.DamageEvent(.4f, .5f, -1.1f,
                .9f, .28f, 1f, 0f, 0f));
        replay.record(sim, .5f);
        replay.beginPlayback();
        replay.seek(.25f);
        check(replay.sample(sample), "interior frame should interpolate");
        near(sample.x, 9f, "position interpolation");
        near(sample.speedKmh, 40f, "speed interpolation");
        near(sample.rpm, 3000f, "RPM interpolation");
        near(sample.wheelSpin[0], 7f, "wheel spin interpolation");
        near(sample.structuralNodes[0], -.6f, "mesh node interpolation");
        check(Math.abs(Math.abs(sample.yaw) - Math.PI) < .01f,
                "yaw should take the shortest path through 180 degrees");
        check(sample.gear == 2 && sample.damageEventCount == 0,
                "gear and impacts must wait until the next captured frame");
        replay.seek(.5f);
        replay.sample(sample);
        check(sample.gear == 3 && sample.damageEventCount == 1,
                "impact appears at its captured frame");
        near(sample.roofDamage, .7f, "panel damage at crash frame");
        near(sample.damageEvents[0], .4f, "impact local X");
        near(sample.damageEvents[4], .28f, "impact depth");
        float[] expectedDeformation = new float[3];
        float[] replayDeformation = new float[3];
        for (float[] point : new float[][]{{-.7f, -.15f, -1.8f},
                {0f, .4f, 0f}, {.8f, .6f, 1.7f}}) {
            sim.car.sampleStructuralDisplacement(point[0], point[1], point[2],
                    expectedDeformation, 0);
            sample.sampleStructuralDisplacement(sim.car, point[0], point[1], point[2],
                    replayDeformation, 0);
            for (int axis = 0; axis < 3; axis++)
                near(replayDeformation[axis], expectedDeformation[axis],
                        "recorded cage sampler matches live cage");
        }
        replay.seek(100f);
        near(replay.playbackSeconds(), .5f, "seek clamps to end");
        check(!replay.advance(1f), "advance reports the end");
        replay.seek(-100f);
        near(replay.playbackSeconds(), 0f, "seek clamps to start");
        replay.endPlayback();
    }

    private static void trafficAndEventCopies() {
        Simulation sim = new Simulation();
        ReplayBuffer replay = new ReplayBuffer(sim, 2, 60);
        ReplayBuffer.Frame sample = replay.newFrame();
        Simulation.Obstacle crate = Simulation.OBSTACLES[5];
        Simulation.Obstacle sign = null;
        int signIndex = -1;
        for (int i = 0; i < Simulation.OBSTACLES.length; i++) {
            if (Simulation.OBSTACLES[i].kind == Simulation.Obstacle.ROAD_SIGN) {
                sign = Simulation.OBSTACLES[i];
                signIndex = i;
                break;
            }
        }
        check(sign != null, "road sign fixture exists for replay");
        float originalCrateX = crate.x;
        float originalIntegrity = sign.integrity;
        sim.trafficCars[0].x = 12f;
        sim.trafficCars[0].paintIndex = 4;
        sim.trafficCars[0].brakeLight = true;
        crate.x = originalCrateX;
        sign.integrity = .8f;
        sim.car.damageEvents.add(new Simulation.DamageEvent(-.3f, .2f, 1f,
                .6f, .18f, 0f, 1f, 0f));
        replay.record(sim, 0f);
        sim.trafficCars[0].x = 18f;
        sim.trafficCars[0].brakeLight = false;
        crate.x = originalCrateX + 6f;
        sign.integrity = .4f;
        sim.car.damageEvents.get(0).localX = 99f;
        replay.record(sim, STEP);
        replay.beginPlayback();
        replay.sample(sample);
        near(sample.traffic[0], 12f, "traffic first capture");
        check(sample.trafficPaintIndex[0] == 4 && sample.trafficActive[0],
                "traffic styling and visibility were captured");
        check(sample.trafficBrakeLight[0],
                "traffic brake lamp state was captured with the first frame");
        near(sample.damageEvents[0], -.3f, "event values copied rather than aliased");
        near(sample.obstacleX[5], originalCrateX, "obstacle first capture");
        near(sample.obstacleIntegrity[signIndex], .8f,
                "fixture integrity first capture");
        sample.traffic[0] = -999f;
        sample.damageEvents[0] = -999f;
        replay.sample(sample);
        near(sample.traffic[0], 12f, "caller cannot alter ring traffic");
        near(sample.damageEvents[0], -.3f, "caller cannot alter ring impacts");
        replay.seek(STEP * .5f);
        replay.sample(sample);
        near(sample.traffic[0], 15f, "AI position interpolates");
        check(sample.trafficBrakeLight[0],
                "brake lamp stays with the first frame until the next capture");
        near(sample.obstacleX[5], originalCrateX + 3f, "crate position interpolates");
        near(sample.obstacleIntegrity[signIndex], .6f,
                "fixture bend interpolates for replay");
        replay.seek(STEP);
        replay.sample(sample);
        check(!sample.trafficBrakeLight[0],
                "the next frame releases the brake lamp during replay");
        replay.endPlayback();
        crate.x = originalCrateX;
        sign.integrity = originalIntegrity;
    }

    private static void fullTrafficCapacityIsRecorded() {
        Simulation sim = new Simulation();
        check(sim.trafficCars.length == 26,
                "the replay must cover all 26 AI cars in the current map");
        ReplayBuffer replay = new ReplayBuffer(sim, 1, 20);
        ReplayBuffer.Frame sample = replay.newFrame();
        int last = sim.trafficCars.length - 1;
        int at = last * ReplayBuffer.TRAFFIC_STRIDE;
        Simulation.TrafficCar car = sim.trafficCars[last];
        car.x = 24f;
        car.z = -160f;
        car.paintIndex = 3;
        car.active = true;
        car.brakeLight = true;
        check(replay.record(sim, 0f), "capture the first 26-car frame");
        car.x = 32f;
        car.brakeLight = false;
        check(replay.record(sim, .1f), "capture the second 26-car frame");
        check(replay.beginPlayback(), "26-car footage is playable");
        check(replay.sample(sample), "sample the first frame");
        check(sample.trafficCount == 26 && sample.traffic.length == 26 *
                        ReplayBuffer.TRAFFIC_STRIDE,
                "the playback frame has room for every AI car");
        near(sample.traffic[at], 24f, "last AI car first position");
        check(sample.trafficActive[last] && sample.trafficBrakeLight[last]
                        && sample.trafficPaintIndex[last] == 3,
                "last AI car visibility, lamps, and paint are captured");
        replay.seek(.05f);
        check(replay.sample(sample), "sample between 26-car frames");
        near(sample.traffic[at], 28f, "last AI car interpolates");
        check(sample.trafficBrakeLight[last],
                "the last AI brake lamp changes at the capture boundary");
        replay.seek(.1f);
        check(replay.sample(sample), "sample the latest 26-car frame");
        near(sample.traffic[at], 32f, "last AI car latest position");
        check(!sample.trafficBrakeLight[last],
                "last AI brake lamp releases on the next frame");
        replay.endPlayback();
    }

    private static void weatherHistoryMatchesPlayback() {
        Simulation sim = new Simulation();
        ReplayBuffer replay = new ReplayBuffer(sim, 2, 2);
        ReplayBuffer.Frame sample = replay.newFrame();
        float dryRain = sim.weather.rainIntensity();
        float dryWetness = sim.weather.asphaltWetness();
        replay.record(sim, 0f);
        sim.weather.step(235f);
        float rainyRain = sim.weather.rainIntensity();
        float rainyWetness = sim.weather.asphaltWetness();
        check(rainyRain > dryRain + .1f && rainyWetness > dryWetness + .05f,
                "the replay weather test must span a real rain transition");
        replay.record(sim, .5f);
        sim.weather.step(200f); // The live world has moved beyond the captured sky.
        replay.beginPlayback();
        replay.sample(sample);
        near(sample.rainIntensity, dryRain, "oldest replay sky is dry");
        near(sample.asphaltWetness, dryWetness, "oldest replay road is dry");
        replay.seek(.25f);
        replay.sample(sample);
        near(sample.rainIntensity, (dryRain + rainyRain) * .5f,
                "rain transition interpolates during playback");
        near(sample.asphaltWetness, (dryWetness + rainyWetness) * .5f,
                "road wetness interpolates during playback");
        replay.seek(.5f);
        replay.sample(sample);
        near(sample.rainIntensity, rainyRain,
                "latest replay sky reflects recorded rain, not current weather");
        near(sample.asphaltWetness, rainyWetness,
                "latest replay road reflects recorded wetness");
        replay.endPlayback();
    }

    private static void boundedWrapAndTeleport() {
        Simulation sim = new Simulation();
        ReplayBuffer replay = new ReplayBuffer(sim, 1, 10);
        ReplayBuffer.Frame sample = replay.newFrame();
        replay.record(sim, 0f);
        for (int i = 1; i <= 25; i++) {
            sim.car.x = i;
            replay.record(sim, .1f);
        }
        check(replay.frameCount() <= 12, "ring must remain bounded");
        check(replay.durationSeconds() <= 1.001f,
                "old frames must be evicted after the time window");
        replay.beginPlayback();
        replay.sample(sample);
        check(sample.x >= 14f && sample.x <= 16f,
                "oldest sample should move as ring wraps");
        replay.seek(replay.durationSeconds());
        replay.sample(sample);
        near(sample.x, 25f, "latest sample survives ring wrap");
        replay.endPlayback();
        sim.car.x = 1000f;
        replay.record(sim, STEP);
        check(replay.frameCount() == 1, "teleport must start a new replay history");
        sim.selectVehicle(1);
        replay.record(sim, STEP);
        check(replay.frameCount() == 1, "vehicle swap must start a new history");
        replay.clear();
        check(replay.frameCount() == 0 && !replay.isPlaying(),
                "explicit clear must erase footage and playback state");
    }

    private static void invalidDimensionsAndClock() {
        Simulation sim = new Simulation();
        ReplayBuffer replay = new ReplayBuffer(sim, 2, 60);
        boolean threw = false;
        try { replay.record(sim, Float.NaN); }
        catch (IllegalArgumentException expected) { threw = true; }
        check(threw, "NaN clock input rejected");
        threw = false;
        try { new ReplayBuffer(-1, 0, 0, 20, 60); }
        catch (IllegalArgumentException expected) { threw = true; }
        check(threw, "invalid node capacity rejected");
        replay.record(sim, 0f);
        replay.beginPlayback();
        ReplayBuffer.Frame incompatible = new ReplayBuffer(1, 0, 0, 1, 1).newFrame();
        threw = false;
        try { replay.sample(incompatible); }
        catch (IllegalArgumentException expected) { threw = true; }
        check(threw, "incompatible output frame rejected");
        replay.endPlayback();
    }

    private static void near(float actual, float expected, String description) {
        check(Math.abs(actual - expected) < .0005f,
                description + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
