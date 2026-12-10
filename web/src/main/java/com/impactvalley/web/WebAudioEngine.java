package com.impactvalley.web;

import com.impactvalley.mobile.AudioOutput;
import com.impactvalley.mobile.RemotePlayer;
import com.impactvalley.mobile.Simulation;
import com.impactvalley.mobile.VehicleSoundSynth;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Float32Array;

/** Feeds the shared pure-Java VehicleSoundSynth into a Web Audio AudioWorklet ring buffer. */
public final class WebAudioEngine implements AudioOutput {
    private static final int SAMPLE_RATE = VehicleSoundSynth.SAMPLE_RATE;
    private static final int CHUNK_FRAMES = 512;
    private static final int TARGET_BUFFERED_FRAMES = 2560;
    private static final float PCM_SCALE = 1f / 32768f;

    private final VehicleSoundSynth synthesizer = new VehicleSoundSynth();
    private final VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
    private final short[] pcmShort = new short[CHUNK_FRAMES * 2];
    private final float[] pcmFloat = new float[CHUNK_FRAMES * 2];

    private boolean playing;
    private boolean released;
    private boolean menuMusicAllowed = true;
    private boolean uiClicksEnabled = true;
    private boolean pendingUiClick;
    private int clickTailBuffers;

    private float volume = 0.8f;
    private float sfxVolume = 0.6f;
    private float menuMusicVolume = 0.75f;
    private float rpm = 900f;
    private float speedKmh;
    private float throttle;
    private float handbrake;
    private float brake;
    private float tireSlip;
    private float turboSpool;
    private float offroad;
    private float kerbRumble;
    private float rainIntensity;
    private float roadWetness;
    private int turboLevel;
    private int vehicleType;
    private boolean cockpit;
    private int gear = 1;
    private boolean horn;

    private float pendingImpactStrength;
    private int pendingImpactType = IMPACT_METAL;
    private float pendingImpactPan;

    public void unlockFromUserGesture() {
        if (released) return;
        jsEnsureUnlocked(SAMPLE_RATE);
    }

    @Override
    public void start() {
        if (released) return;
        playing = true;
        jsEnsureUnlocked(SAMPLE_RATE);
    }

    @Override
    public void pause() {
        playing = false;
        pendingImpactStrength = 0f;
        synthesizer.clearTransients();
        jsClearBuffer();
    }

    @Override
    public void release() {
        released = true;
        playing = false;
        jsClose();
    }

    @Override public void setVolume(float value) { volume = unit(value); }
    @Override public void setSfxVolume(float value) { sfxVolume = unit(value); }
    @Override public void setMenuMusicVolume(float value) { menuMusicVolume = unit(value); }
    @Override public void setMenuMusicAllowed(boolean allowed) { menuMusicAllowed = allowed; }
    @Override public void setUiClicksEnabled(boolean enabled) {
        uiClicksEnabled = enabled;
        if (!enabled) pendingUiClick = false;
    }

    @Override
    public void playUiClick() {
        if (released || !uiClicksEnabled) return;
        pendingUiClick = true;
        jsEnsureUnlocked(SAMPLE_RATE);
    }

    @Override public void setSurface(float offroadBlend) { offroad = unit(offroadBlend); }
    @Override public void setKerbRumble(float rumble) { kerbRumble = unit(rumble); }
    @Override public void setWeather(float precipitation, float pavementWetness) {
        rainIntensity = unit(precipitation);
        roadWetness = unit(pavementWetness);
    }
    @Override public void setVehicleType(int type) {
        vehicleType = com.impactvalley.mobile.VehicleCatalog.soundArchetypeOf(type);
    }
    @Override public void setCockpit(boolean inside) { cockpit = inside; }
    @Override public void setDynamics(float footBrake, float peakTireSlip) {
        brake = unit(footBrake);
        tireSlip = unit(peakTireSlip);
    }

    @Override
    public void setVehicle(float engineRpm, float vehicleSpeedKmh,
                           float accelerator, float parkingBrake, int currentGear,
                           float currentTurboSpool) {
        rpm = clampFinite(engineRpm, 0f, 8500f);
        speedKmh = clampFinite(Math.abs(vehicleSpeedKmh), 0f, 320f);
        throttle = unit(accelerator);
        handbrake = unit(parkingBrake);
        gear = currentGear;
        turboSpool = unit(currentTurboSpool);
    }

    @Override public void setTurboLevel(int level) { turboLevel = Math.max(0, Math.min(5, level)); }

    @Override
    public void setTrafficSnapshot(float listenerX, float listenerZ,
                                   float listenerYaw, float listenerSpeedKmh,
                                   Simulation.TrafficCar[] cars) {
        frame.listenerX = finiteOrZero(listenerX);
        frame.listenerZ = finiteOrZero(listenerZ);
        frame.listenerYaw = finiteOrZero(listenerYaw);
        frame.listenerSpeedKmh = clampFinite(Math.abs(listenerSpeedKmh), 0f, 320f);
        int activeCount = 0;
        if (cars != null) {
            for (int i = 0; i < cars.length && activeCount < VehicleSoundSynth.MAX_TRAFFIC; i++) {
                Simulation.TrafficCar car = cars[i];
                if (car == null || !car.active) continue;
                frame.trafficX[activeCount] = finiteOrZero(car.x);
                frame.trafficZ[activeCount] = finiteOrZero(car.z);
                frame.trafficYaw[activeCount] = finiteOrZero(car.yaw);
                frame.trafficSpeedKmh[activeCount] = clampFinite(Math.abs(car.speedKmh), 0f, 320f);
                frame.trafficType[activeCount] = Math.floorMod(car.paintIndex, 3);
                activeCount++;
            }
        }
        frame.trafficCount = activeCount;
    }

    @Override
    public void impact(float strength, int material, float localX) {
        if (!playing || released) return;
        float s = unit(strength);
        if (s <= pendingImpactStrength) return;
        pendingImpactStrength = s;
        pendingImpactType = material == IMPACT_GLASS ? IMPACT_GLASS : IMPACT_METAL;
        pendingImpactPan = clampFinite(finiteOrZero(localX), -1f, 1f);
    }

    @Override
    public void exhaustBackfire(float intensity) {
        if (!playing || released) return;
        jsExhaustBackfire(unit(intensity));
    }

    @Override
    public void setHorn(boolean active) {
        horn = active;
    }

    @Override
    public void setRemotePeersSnapshot(RemotePlayer[] peers) {
        if (peers == null) {
            frame.peerCount = 0;
            return;
        }
        int count = 0;
        for (int i = 0; i < peers.length && count < VehicleSoundSynth.MAX_PEERS; i++) {
            RemotePlayer p = peers[i];
            if (p == null || !p.active) continue;
            frame.peerX[count] = finiteOrZero(p.x);
            frame.peerZ[count] = finiteOrZero(p.z);
            frame.peerYaw[count] = finiteOrZero(p.yaw);
            frame.peerSpeedKmh[count] = clampFinite(Math.abs(p.speedKmh), 0f, 340f);
            frame.peerRpm[count] = clampFinite(p.rpm, 0f, 8500f);
            frame.peerThrottle[count] = unit(p.throttle);
            frame.peerTurboSpool[count] = unit(p.turboSpool);
            frame.peerTireSlip[count] = unit(p.tireSlip);
            frame.peerType[count] = com.impactvalley.mobile.VehicleCatalog.soundArchetypeOf(p.vehicleType);
            frame.peerTurboLevel[count] = Math.max(0, Math.min(5, p.turboLevel));
            frame.peerHorn[count] = p.hornActive;
            frame.peerEngineRunning[count] = p.engineRunning;
            count++;
        }
        frame.peerCount = count;
    }

    /** Called every animation frame to keep the Web Audio ring buffer fed smoothly. */
    public void pump() {
        if (released || !jsIsReady()) return;
        jsUpdateSampleEngine(rpm, throttle, volume, vehicleType, cockpit, gear, !playing,
                turboLevel, turboSpool, speedKmh, tireSlip, handbrake, brake, offroad, roadWetness);
        jsUpdateMenuMusic(!playing && menuMusicAllowed, volume * menuMusicVolume);
        if (!playing && (!uiClicksEnabled || (!pendingUiClick && clickTailBuffers == 0))) {
            return;
        }
        int buffered = jsBufferedFrames();
        int maxChunks = 6;
        while (buffered < TARGET_BUFFERED_FRAMES && maxChunks-- > 0) {
            boolean clickEvent = uiClicksEnabled && pendingUiClick;
            pendingUiClick = false;
            if (clickEvent) clickTailBuffers = 8;
            else if (clickTailBuffers > 0) clickTailBuffers--;
            renderChunk(clickEvent, !playing);
            jsPushChunk(Float32Array.fromJavaArray(pcmFloat), CHUNK_FRAMES);
            buffered += CHUNK_FRAMES;
            if (!playing && clickTailBuffers == 0) break;
        }
    }

    private void renderChunk(boolean clickEvent, boolean uiOnly) {
        frame.rpm = rpm;
        frame.speedKmh = speedKmh;
        frame.throttle = throttle;
        frame.handbrake = handbrake;
        frame.brake = brake;
        frame.tireSlip = tireSlip;
        frame.turboSpool = turboSpool;
        frame.offroad = offroad;
        frame.kerbRumble = kerbRumble;
        frame.rainIntensity = rainIntensity;
        frame.roadWetness = roadWetness;
        frame.volume = volume;
        frame.sfxVolume = sfxVolume;
        frame.turboLevel = turboLevel;
        frame.vehicleType = vehicleType;
        frame.cockpit = cockpit;
        frame.gear = gear;
        frame.horn = horn;
        frame.uiClick = clickEvent;
        frame.uiOnly = uiOnly;
        frame.externalEngine = jsIsSampleEngineActive();
        frame.externalTurbo = jsIsTurboSampleActive();
        frame.externalTires = jsIsTireSampleActive();
        frame.impactStrength = pendingImpactStrength;
        frame.impactType = pendingImpactType;
        frame.impactPan = pendingImpactPan;
        pendingImpactStrength = 0f;

        synthesizer.renderStereo(pcmShort, frame);
        for (int i = 0; i < pcmShort.length; i++) {
            pcmFloat[i] = pcmShort[i] * PCM_SCALE;
        }
    }

    private static float unit(float v) { return clampFinite(v, 0f, 1f); }
    private static float clampFinite(float v, float lo, float hi) {
        if (Float.isNaN(v)) return lo;
        return Math.max(lo, Math.min(hi, v));
    }
    private static float finiteOrZero(float v) { return Float.isFinite(v) ? v : 0f; }

    @JSBody(params = {"sampleRate"},
            script = "if (window.__ivmAudioEnsure) window.__ivmAudioEnsure(sampleRate);")
    private static native void jsEnsureUnlocked(int sampleRate);

    @JSBody(script = "return Boolean(window.__ivmAudioReady && window.__ivmAudioReady());")
    private static native boolean jsIsReady();

    @JSBody(script = "return window.__ivmAudioBuffered ? window.__ivmAudioBuffered() : 99999;")
    private static native int jsBufferedFrames();

    @JSBody(params = {"interleaved", "frames"},
            script = "if (window.__ivmAudioPush) window.__ivmAudioPush(interleaved, frames);")
    private static native void jsPushChunk(Float32Array interleaved, int frames);

    @JSBody(script = "if (window.__ivmAudioClear) window.__ivmAudioClear();")
    private static native void jsClearBuffer();

    @JSBody(script = "if (window.__ivmAudioClose) window.__ivmAudioClose();")
    private static native void jsClose();

    @JSBody(script = "return Boolean(window.__ivmEngineSampleActive && window.__ivmEngineSampleActive());")
    private static native boolean jsIsSampleEngineActive();

    @JSBody(script = "return Boolean(window.__ivmTurboSampleActive && window.__ivmTurboSampleActive());")
    private static native boolean jsIsTurboSampleActive();

    @JSBody(script = "return Boolean(window.__ivmTireSampleActive && window.__ivmTireSampleActive());")
    private static native boolean jsIsTireSampleActive();

    @JSBody(params = {"intensity"},
            script = "if (window.__ivmExhaustBackfire) window.__ivmExhaustBackfire(intensity);")
    private static native void jsExhaustBackfire(float intensity);

    @JSBody(params = {"inMenu", "volume"},
            script = "if (window.__ivmMenuMusicUpdate) window.__ivmMenuMusicUpdate(inMenu, volume);")
    private static native void jsUpdateMenuMusic(boolean inMenu, float volume);

    @JSBody(params = {"rpm", "throttle", "volume", "vehicleType", "cockpit", "gear", "uiOnly",
            "turboLevel", "turboSpool", "speedKmh", "tireSlip", "handbrake", "brake",
            "offroad", "roadWetness"},
            script = "if (window.__ivmEngineSampleUpdate) "
                    + "window.__ivmEngineSampleUpdate(rpm, throttle, volume, vehicleType, cockpit, gear, uiOnly,"
                    + " turboLevel, turboSpool, speedKmh, tireSlip, handbrake, brake, offroad, roadWetness);")
    private static native void jsUpdateSampleEngine(float rpm, float throttle, float volume,
                                                    int vehicleType, boolean cockpit, int gear,
                                                    boolean uiOnly, int turboLevel, float turboSpool,
                                                    float speedKmh, float tireSlip, float handbrake,
                                                    float brake, float offroad, float roadWetness);
}
