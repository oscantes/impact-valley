package com.impactvalley.mobile;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.util.Log;

import java.util.concurrent.atomic.AtomicInteger;

/** Feeds the original, pure Java vehicle synthesizer to an Android AudioTrack. */
public final class AudioEngine implements AudioOutput {
    public static final int IMPACT_METAL = VehicleSoundSynth.IMPACT_METAL;
    public static final int IMPACT_GLASS = VehicleSoundSynth.IMPACT_GLASS;
    private static final String TAG = "ImpactValleyAudio";
    private static final int SAMPLE_RATE = VehicleSoundSynth.SAMPLE_RATE;
    private static final int CHUNK_FRAMES = 512;

    private final Object lifecycleLock = new Object();
    private final Object trafficLock = new Object();
    /** Strength, material and signed contact position share one atomic event slot. */
    private final AtomicInteger pendingImpact = new AtomicInteger();
    private final AtomicInteger pendingUiClick = new AtomicInteger();
    private final VehicleSoundSynth synthesizer = new VehicleSoundSynth();
    private final VehicleSoundSynth.Frame audioFrame = new VehicleSoundSynth.Frame();
    private final VehicleSoundSynth.Frame trafficSnapshot = new VehicleSoundSynth.Frame();
    private volatile boolean playing;
    private volatile boolean released;
    private volatile boolean uiClicksEnabled = true;
    private volatile float volume = 0.8f;
    private volatile float sfxVolume = 0.6f;
    private volatile float rpm = 900f;
    private volatile float speedKmh;
    private volatile float throttle;
    private volatile float handbrake;
    private volatile float brake;
    private volatile float tireSlip;
    private volatile float turboSpool;
    private volatile float offroad;
    private volatile float rainIntensity;
    private volatile float roadWetness;
    private volatile int turboLevel;
    private volatile int vehicleType;
    private volatile boolean cockpit;
    private volatile int gear = 1;
    private volatile Thread audioThread;

    /** Starts or resumes output. Audio device failures leave the game running silently. */
    public void start() {
        synchronized (lifecycleLock) {
            if (released) return;
            playing = true;
            wakeAudioThreadLocked();
        }
    }

    private void wakeAudioThreadLocked() {
        if (audioThread == null) {
            audioThread = new Thread(this::runAudio, "ImpactValleyAudio");
            audioThread.setDaemon(true);
            try {
                audioThread.start();
            } catch (RuntimeException | LinkageError error) {
                audioThread = null;
                playing = false;
                Log.w(TAG, "Audio thread unavailable", error);
            }
        } else {
            audioThread.interrupt();
        }
    }

    /** Silences output promptly and discards queued samples without destroying the device. */
    public void pause() {
        playing = false;
        Thread thread = audioThread;
        if (thread != null) thread.interrupt();
    }

    /** Permanently closes this engine and its AudioTrack. Create a new instance to play again. */
    public void release() {
        Thread thread;
        synchronized (lifecycleLock) {
            released = true;
            playing = false;
            thread = audioThread;
        }
        if (thread != null) {
            thread.interrupt();
            if (thread != Thread.currentThread()) {
                try {
                    thread.join(300L);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    public void setVolume(float value) {
        volume = unit(value);
    }

    public void setSfxVolume(float value) {
        sfxVolume = unit(value);
    }

    /** Menu sounds are enabled initially and can be toggled independently of game volume. */
    public void setUiClicksEnabled(boolean enabled) {
        uiClicksEnabled = enabled;
        if (!enabled) pendingUiClick.set(0);
    }

    /** Queues a short switch click, including while gameplay audio is paused in a menu. */
    public void playUiClick() {
        if (released || !uiClicksEnabled) return;
        pendingUiClick.set(1);
        synchronized (lifecycleLock) {
            if (!released) wakeAudioThreadLocked();
        }
    }

    /** Zero means pavement; one means dirt or gravel. Safe to call every simulation frame. */
    public void setSurface(float offroadBlend) {
        offroad = unit(offroadBlend);
    }

    /** Weather and stored pavement moisture arrive with the same physics step. */
    public void setWeather(float precipitation, float pavementWetness) {
        rainIntensity = unit(precipitation);
        roadWetness = unit(pavementWetness);
    }

    /** The selected body has its own cylinder count, exhaust balance, and intake tone. */
    public void setVehicleType(int type) {
        vehicleType = VehicleCatalog.soundArchetypeOf(type);
    }

    /** Muffles exterior noise when the driver sits behind the windshield. */
    public void setCockpit(boolean inside) {
        cockpit = inside;
    }

    /** Uses measured tire slip, including locked braking and lateral scrubbing. */
    public void setDynamics(float footBrake, float peakTireSlip) {
        brake = unit(footBrake);
        tireSlip = unit(peakTireSlip);
    }

    /** A compatibility input when transmission and physical boost are unavailable. */
    public void setVehicle(float engineRpm, float vehicleSpeedKmh,
                           float accelerator, float parkingBrake) {
        setVehicle(engineRpm, vehicleSpeedKmh, accelerator, parkingBrake, gear,
                Math.max(0f, (engineRpm - 1100f) / 5700f) * unit(accelerator));
    }

    /** Supplies transmission and physical turbo spool for synchronized engine audio. */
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

    /** Level zero is naturally aspirated; levels one through five add turbo boost. */
    public void setTurboLevel(int level) {
        turboLevel = Math.max(0, Math.min(5, level));
    }

    /**
     * Copies the nearby traffic state while the simulation holds its physics lock.
     * Position, heading, and speed are sampled together for stable stereo pass-bys.
     */
    public void setTrafficSnapshot(float listenerX, float listenerZ,
                                   float listenerYaw, float listenerSpeedKmh,
                                   Simulation.TrafficCar[] cars) {
        synchronized (trafficLock) {
            trafficSnapshot.listenerX = finiteOrZero(listenerX);
            trafficSnapshot.listenerZ = finiteOrZero(listenerZ);
            trafficSnapshot.listenerYaw = finiteOrZero(listenerYaw);
            trafficSnapshot.listenerSpeedKmh = clampFinite(
                    Math.abs(listenerSpeedKmh), 0f, 320f);
            int activeCount = 0;
            if (cars != null) {
                for (int i = 0; i < cars.length && activeCount < VehicleSoundSynth.MAX_TRAFFIC; i++) {
                    Simulation.TrafficCar car = cars[i];
                    if (car == null || !car.active) continue;
                    trafficSnapshot.trafficX[activeCount] = finiteOrZero(car.x);
                    trafficSnapshot.trafficZ[activeCount] = finiteOrZero(car.z);
                    trafficSnapshot.trafficYaw[activeCount] = finiteOrZero(car.yaw);
                    trafficSnapshot.trafficSpeedKmh[activeCount] = clampFinite(
                            Math.abs(car.speedKmh), 0f, 320f);
                    trafficSnapshot.trafficType[activeCount] = Math.floorMod(car.paintIndex, 3);
                    activeCount++;
                }
            }
            trafficSnapshot.trafficCount = activeCount;
        }
    }

    /** Triggers a body collision; strongest concurrent impact wins. */
    public void impact(float strength) {
        impact(strength, IMPACT_METAL);
    }

    /** Triggers body or glass collision layers; strongest concurrent impact wins. */
    public void impact(float strength, int material) {
        impact(strength, material, 0f);
    }

    /** Local X places a contact at the left or right side of the car in stereo. */
    public void impact(float strength, int material, float localX) {
        if (!playing || released) return;
        int pan = Math.round(clampFinite(finiteOrZero(localX), -1f, 1f)
                * 511f) & 1023;
        int next = (Math.round(unit(strength) * 1000f) << 12)
                | ((material == IMPACT_GLASS ? IMPACT_GLASS : IMPACT_METAL) << 10)
                | pan;
        if (next >>> 12 == 0) return;
        int old;
        do {
            old = pendingImpact.get();
            if ((old >>> 12) >= (next >>> 12)) return;
        } while (!pendingImpact.compareAndSet(old, next));
    }

    @Override
    public void exhaustBackfire(float intensity) {
        // Android synth handles exhaust overrun internally via VehicleSoundSynth.
    }

    private void runAudio() {
        AudioTrack track = null;
        boolean devicePlaying = false;
        boolean reportedFailure = false;
        short[] samples = new short[CHUNK_FRAMES * 2];
        int offset = 0;
        int length = 0;
        int clickTailBuffers = 0;
        try {
            while (!released) {
                try {
                    if (!playing && (!uiClicksEnabled
                            || (pendingUiClick.get() == 0 && clickTailBuffers == 0))) {
                        if (devicePlaying && track != null) {
                            track.pause();
                            track.flush();
                            devicePlaying = false;
                        }
                        offset = 0;
                        length = 0;
                        pendingImpact.set(0);
                        synthesizer.clearTransients();
                        sleep(40L);
                        continue;
                    }
                    if (track == null) {
                        track = createTrack();
                        if (track == null) {
                            if (!reportedFailure) Log.w(TAG, "Audio output unavailable");
                            reportedFailure = true;
                            sleep(1000L);
                            continue;
                        }
                    }
                    if (!devicePlaying) {
                        track.play();
                        devicePlaying = true;
                        reportedFailure = false;
                    }
                    if (length == 0) {
                        boolean clickEvent = uiClicksEnabled
                                && pendingUiClick.getAndSet(0) != 0;
                        if (clickEvent) clickTailBuffers = 8;
                        else if (clickTailBuffers > 0) clickTailBuffers--;
                        render(samples, clickEvent, !playing);
                        offset = 0;
                        length = samples.length;
                    }
                    int written = track.write(samples, offset, length, AudioTrack.WRITE_NON_BLOCKING);
                    if (written < 0) throw new IllegalStateException("AudioTrack write: " + written);
                    if (written == 0) {
                        sleep(4L);
                    } else {
                        offset += written;
                        length -= written;
                    }
                } catch (RuntimeException | LinkageError error) {
                    if (!reportedFailure) Log.w(TAG, "Audio output failed", error);
                    reportedFailure = true;
                    safeRelease(track);
                    track = null;
                    devicePlaying = false;
                    offset = 0;
                    length = 0;
                    sleep(1000L);
                }
            }
        } finally {
            safeRelease(track);
        }
    }

    private void render(short[] samples, boolean clickEvent, boolean uiOnly) {
        audioFrame.rpm = rpm;
        audioFrame.speedKmh = speedKmh;
        audioFrame.throttle = throttle;
        audioFrame.handbrake = handbrake;
        audioFrame.brake = brake;
        audioFrame.tireSlip = tireSlip;
        audioFrame.turboSpool = turboSpool;
        audioFrame.offroad = offroad;
        audioFrame.rainIntensity = rainIntensity;
        audioFrame.roadWetness = roadWetness;
        audioFrame.volume = volume;
        audioFrame.sfxVolume = sfxVolume;
        audioFrame.turboLevel = turboLevel;
        audioFrame.vehicleType = vehicleType;
        audioFrame.cockpit = cockpit;
        audioFrame.gear = gear;
        audioFrame.uiClick = clickEvent;
        audioFrame.uiOnly = uiOnly;
        int impact = pendingImpact.getAndSet(0);
        audioFrame.impactStrength = (impact >>> 12) * 0.001f;
        audioFrame.impactType = (impact >>> 10) & 3;
        int pan = impact & 1023;
        if (pan > 511) pan -= 1024;
        audioFrame.impactPan = pan / 511f;
        synchronized (trafficLock) {
            int count = trafficSnapshot.trafficCount;
            audioFrame.listenerX = trafficSnapshot.listenerX;
            audioFrame.listenerZ = trafficSnapshot.listenerZ;
            audioFrame.listenerYaw = trafficSnapshot.listenerYaw;
            audioFrame.listenerSpeedKmh = trafficSnapshot.listenerSpeedKmh;
            audioFrame.trafficCount = count;
            System.arraycopy(trafficSnapshot.trafficX, 0, audioFrame.trafficX, 0, count);
            System.arraycopy(trafficSnapshot.trafficZ, 0, audioFrame.trafficZ, 0, count);
            System.arraycopy(trafficSnapshot.trafficYaw, 0, audioFrame.trafficYaw, 0, count);
            System.arraycopy(trafficSnapshot.trafficSpeedKmh, 0,
                    audioFrame.trafficSpeedKmh, 0, count);
            System.arraycopy(trafficSnapshot.trafficType, 0,
                    audioFrame.trafficType, 0, count);
        }
        synthesizer.renderStereo(samples, audioFrame);
    }

    private static AudioTrack createTrack() {
        int minimum = AudioTrack.getMinBufferSize(SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        if (minimum <= 0) return null;
        AudioTrack result = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(Math.max(minimum, 4096))
                .build();
        if (result.getState() != AudioTrack.STATE_INITIALIZED) {
            safeRelease(result);
            return null;
        }
        return result;
    }

    private static float unit(float value) {
        return clampFinite(value, 0f, 1f);
    }

    private static float clampFinite(float value, float minimum, float maximum) {
        if (Float.isNaN(value)) return minimum;
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static float finiteOrZero(float value) {
        return Float.isFinite(value) ? value : 0f;
    }

    private static void safeRelease(AudioTrack track) {
        if (track == null) return;
        try {
            track.release();
        } catch (RuntimeException | LinkageError ignored) {
            // Audio service loss must not affect the game.
        }
    }

    private static void sleep(long milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException ignored) {
            // The next loop iteration observes play/pause/release immediately.
        }
    }
}
