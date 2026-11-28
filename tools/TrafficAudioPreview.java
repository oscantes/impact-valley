package com.impactvalley.mobile;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Writes a short stereo road scene using the exact synthesizer used by Android. */
public final class TrafficAudioPreview {
    private static final int SECONDS = 8;
    private static final int FRAMES = 512;
    private static final int SAMPLE_RATE = VehicleSoundSynth.SAMPLE_RATE;

    private TrafficAudioPreview() { }

    public static void main(String[] args) throws IOException {
        Path output = Paths.get(args.length > 0 ? args[0]
                : "preview/impact-valley-stereo-road.wav");
        Path directory = output.toAbsolutePath().getParent();
        if (directory != null) Files.createDirectories(directory);
        VehicleSoundSynth synth = new VehicleSoundSynth();
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        short[] pcm = new short[FRAMES * 2];
        byte[] bytes = new byte[FRAMES * 4];
        int totalFrames = SECONDS * SAMPLE_RATE;
        long energy = 0;
        int peak = 0;
        int clipped = 0;
        try (OutputStream stream = Files.newOutputStream(output)) {
            writeHeader(stream, totalFrames);
            for (int start = 0; start < totalFrames; start += FRAMES) {
                float seconds = start / (float) SAMPLE_RATE;
                updateScene(frame, seconds);
                synth.renderStereo(pcm, frame);
                int frames = Math.min(FRAMES, totalFrames - start);
                for (int i = 0; i < frames * 2; i++) {
                    int sample = pcm[i];
                    peak = Math.max(peak, Math.abs(sample));
                    energy += (long) sample * sample;
                    if (Math.abs(sample) >= 32766) clipped++;
                    bytes[i * 2] = (byte) sample;
                    bytes[i * 2 + 1] = (byte) (sample >>> 8);
                }
                stream.write(bytes, 0, frames * 4);
            }
        }
        double rms = Math.sqrt(energy / (double) (totalFrames * 2)) / 32768.0;
        if (peak < 1000 || rms < 0.005 || clipped != 0) {
            throw new IllegalStateException("Stereo preview level unexpected: peak " + peak
                    + ", RMS " + rms + ", clipped " + clipped);
        }
        System.out.printf("Stereo road preview: %s, RMS %.3f, peak %d, clipped %d%n",
                output.toAbsolutePath(), rms, peak, clipped);
    }

    private static void updateScene(VehicleSoundSynth.Frame frame, float t) {
        frame.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        frame.turboLevel = 3;
        frame.volume = 0.88f;
        frame.listenerX = 0f;
        frame.listenerZ = 0f;
        frame.listenerYaw = 0f;
        frame.trafficCount = 2;
        frame.trafficX[0] = 4.5f;
        frame.trafficZ[0] = -115f + (t - 0.8f) * 47f;
        frame.trafficYaw[0] = (float) Math.PI;
        frame.trafficSpeedKmh[0] = 122f;
        frame.trafficType[0] = VehicleSoundSynth.PICKUP;
        frame.trafficX[1] = -5.5f;
        frame.trafficZ[1] = 135f - (t - 1.8f) * 43f;
        frame.trafficYaw[1] = 0f;
        frame.trafficSpeedKmh[1] = 116f;
        frame.trafficType[1] = VehicleSoundSynth.SPORT_COUPE;
        frame.impactStrength = 0f;
        frame.brake = 0f;
        frame.offroad = 0f;
        frame.tireSlip = 0f;
        frame.cockpit = t > 5.5f;
        // A passing shower starts on the fast road. The pavement stays damp
        // after the rain ends, making the last cockpit segment audibly wetter.
        frame.rainIntensity = t < 4.1f ? 0f
                : t < 4.9f ? (t - 4.1f) * .9f
                : t < 6.4f ? .72f
                : Math.max(0f, .72f - (t - 6.4f) * .8f);
        frame.roadWetness = t < 4.1f ? 0f
                : Math.min(.82f, (t - 4.1f) * .43f);
        if (t < 0.65f) {
            frame.gear = 1;
            frame.rpm = 950f;
            frame.speedKmh = 0f;
            frame.throttle = 0.05f;
            frame.turboSpool = 0f;
        } else if (t < 2.2f) {
            float p = (t - 0.65f) / 1.55f;
            frame.gear = 1;
            frame.rpm = 1100f + p * 5200f;
            frame.speedKmh = 3f + p * 55f;
            frame.throttle = 0.95f;
            frame.turboSpool = Math.min(1f, p * 1.15f);
        } else if (t < 4.3f) {
            float p = (t - 2.2f) / 2.1f;
            frame.gear = 2;
            frame.rpm = 4300f + p * 2500f;
            frame.speedKmh = 58f + p * 85f;
            frame.throttle = 0.96f;
            frame.turboSpool = 1f;
        } else if (t < 5.5f) {
            float p = (t - 4.3f) / 1.2f;
            frame.gear = 3;
            frame.rpm = 4700f + p * 1200f;
            frame.speedKmh = 143f + p * 36f;
            frame.throttle = 0.9f;
            frame.turboSpool = 1f;
        } else {
            float p = (t - 5.5f) / (SECONDS - 5.5f);
            frame.gear = 3;
            frame.rpm = 5600f - p * 3100f;
            frame.speedKmh = 175f - p * 95f;
            frame.throttle = p < 0.15f ? 0f : 0.16f;
            frame.turboSpool = Math.max(0f, 1f - p * 1.5f);
            frame.brake = 0.55f;
            frame.offroad = Math.max(0f, (p - 0.35f) * 1.5f);
        }
        frame.listenerSpeedKmh = frame.speedKmh;
    }

    private static void writeHeader(OutputStream stream, int frames) throws IOException {
        int dataBytes = frames * 4;
        ascii(stream, "RIFF");
        little32(stream, 36 + dataBytes);
        ascii(stream, "WAVE");
        ascii(stream, "fmt ");
        little32(stream, 16);
        little16(stream, 1);
        little16(stream, 2);
        little32(stream, SAMPLE_RATE);
        little32(stream, SAMPLE_RATE * 4);
        little16(stream, 4);
        little16(stream, 16);
        ascii(stream, "data");
        little32(stream, dataBytes);
    }

    private static void ascii(OutputStream stream, String text) throws IOException {
        for (int i = 0; i < text.length(); i++) stream.write(text.charAt(i));
    }

    private static void little16(OutputStream stream, int value) throws IOException {
        stream.write(value & 255);
        stream.write(value >>> 8 & 255);
    }

    private static void little32(OutputStream stream, int value) throws IOException {
        little16(stream, value);
        little16(stream, value >>> 16);
    }
}
