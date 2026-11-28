package com.impactvalley.mobile;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;

/** Reproducible desktop throughput and allocation probe for the Android PCM loop. */
public final class AudioBenchmark {
    private static final int BUFFER_FRAMES = 512;
    private static final int MEASURE_BLOCKS = 2500;

    public static void main(String[] args) {
        measure(0);
        measure(26);
    }

    private static void measure(int trafficCount) {
        VehicleSoundSynth synth = new VehicleSoundSynth();
        VehicleSoundSynth.Frame state = new VehicleSoundSynth.Frame();
        short[] samples = new short[BUFFER_FRAMES * 2];
        state.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        state.rpm = 4900f;
        state.speedKmh = 115f;
        state.throttle = 0.9f;
        state.turboLevel = 4;
        state.turboSpool = 0.85f;
        state.rainIntensity = 0.5f;
        state.roadWetness = 0.65f;
        state.volume = 0.9f;
        state.trafficCount = trafficCount;
        for (int i = 0; i < trafficCount; i++) {
            state.trafficX[i] = (i % 2 == 0 ? -1f : 1f) * (4f + i % 5);
            state.trafficZ[i] = -12f + i * 1.4f;
            state.trafficSpeedKmh[i] = 65f + (i * 17) % 85;
            state.trafficType[i] = i % 3;
        }

        for (int i = 0; i < 1000; i++) synth.renderStereo(samples, state);
        ThreadMXBean allocationBean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        boolean countAllocations = allocationBean.isThreadAllocatedMemorySupported();
        if (countAllocations && !allocationBean.isThreadAllocatedMemoryEnabled()) {
            allocationBean.setThreadAllocatedMemoryEnabled(true);
        }
        long thread = Thread.currentThread().threadId();
        long bytesBefore = countAllocations
                ? allocationBean.getThreadAllocatedBytes(thread) : 0L;
        long started = System.nanoTime();
        for (int i = 0; i < MEASURE_BLOCKS; i++) {
            synth.renderStereo(samples, state);
        }
        long elapsed = System.nanoTime() - started;
        long bytesAfter = countAllocations
                ? allocationBean.getThreadAllocatedBytes(thread) : 0L;
        int peak = 0;
        for (short sample : samples) peak = Math.max(peak, Math.abs((int) sample));
        double audioSeconds = MEASURE_BLOCKS * BUFFER_FRAMES
                / (double) VehicleSoundSynth.SAMPLE_RATE;
        double cpuMillisPerAudioSecond = elapsed * 1e-6 / audioSeconds;
        System.out.printf("%d traffic: %.1f ms CPU / audio second, %.1f x realtime, "
                        + "render allocation %d bytes, observed peak %d%n",
                trafficCount, cpuMillisPerAudioSecond,
                1000.0 / cpuMillisPerAudioSecond,
                countAllocations ? bytesAfter - bytesBefore : -1L, peak);
    }
}
