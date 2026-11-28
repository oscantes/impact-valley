package com.impactvalley.mobile;

import java.util.Arrays;

/** Reproducible host-side 44.1 kHz stereo render cost for dense traffic. */
public final class VehicleSoundSynthBenchmark {
    private static final int BLOCK_FRAMES = 512;
    private static final int MEASURE_BLOCKS = 1024;
    private static volatile long checksum;

    public static void main(String[] args) {
        VehicleSoundSynth.Frame empty = frame(0);
        VehicleSoundSynth.Frame dense = frame(26);
        for (int i = 0; i < 4; i++) {
            run(empty, 256);
            run(dense, 256);
        }
        long[] emptyTimes = new long[5];
        long[] denseTimes = new long[5];
        for (int i = 0; i < 5; i++) {
            emptyTimes[i] = run(empty, MEASURE_BLOCKS);
            denseTimes[i] = run(dense, MEASURE_BLOCKS);
        }
        Arrays.sort(emptyTimes);
        Arrays.sort(denseTimes);
        double secondsOfAudio = MEASURE_BLOCKS * BLOCK_FRAMES
                / (double) VehicleSoundSynth.SAMPLE_RATE;
        double emptyMs = emptyTimes[2] / 1e6 / secondsOfAudio;
        double denseMs = denseTimes[2] / 1e6 / secondsOfAudio;
        System.out.printf("0 traffic: %.2f ms CPU wall time / audio second%n", emptyMs);
        System.out.printf("26 traffic: %.2f ms CPU wall time / audio second%n", denseMs);
        System.out.printf("traffic cost: %.2f ms / audio second (%.1fx total)%n",
                denseMs - emptyMs, denseMs / emptyMs);
        System.out.println("checksum=" + checksum);
    }

    private static long run(VehicleSoundSynth.Frame frame, int blocks) {
        VehicleSoundSynth synth = new VehicleSoundSynth();
        short[] pcm = new short[BLOCK_FRAMES * 2];
        long sum = 0;
        long start = System.nanoTime();
        for (int i = 0; i < blocks; i++) {
            synth.renderStereo(pcm, frame);
            sum += pcm[(i * 61) & (pcm.length - 1)];
        }
        checksum += sum;
        return System.nanoTime() - start;
    }

    private static VehicleSoundSynth.Frame frame(int trafficCount) {
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.rpm = 5300f;
        frame.speedKmh = 118f;
        frame.throttle = 0.85f;
        frame.gear = 4;
        frame.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        frame.turboLevel = 5;
        frame.turboSpool = 0.85f;
        frame.rainIntensity = 0.8f;
        frame.roadWetness = 0.8f;
        frame.volume = 0.8f;
        frame.trafficCount = trafficCount;
        for (int i = 0; i < trafficCount; i++) {
            double angle = i * (2.0 * Math.PI / trafficCount);
            double radius = 8 + (i % 4) * 4;
            frame.trafficX[i] = (float) (radius * Math.cos(angle));
            frame.trafficZ[i] = (float) (radius * Math.sin(angle));
            frame.trafficYaw[i] = (float) (angle + Math.PI / 2.0);
            frame.trafficSpeedKmh[i] = 45f + (i % 6) * 20f;
            frame.trafficType[i] = i % 3;
        }
        return frame;
    }
}
