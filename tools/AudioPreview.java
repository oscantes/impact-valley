package com.impactvalley.mobile;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Produces a WAV directly from the same pure Java synthesizer used by Android. */
public final class AudioPreview {
    private static final int SECONDS = 8;
    private static final int SAMPLE_RATE = VehicleSoundSynth.SAMPLE_RATE;

    private AudioPreview() { }

    public static void main(String[] args) throws IOException {
        Path output = Paths.get(args.length > 0 ? args[0]
                : "preview/impact-valley-turbo-v6.wav");
        int vehicle = args.length > 1 ? parseVehicle(args[1])
                : VehicleSoundSynth.SPORT_COUPE;
        Path parent = output.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        int sampleCount = SAMPLE_RATE * SECONDS;
        VehicleSoundSynth synth = new VehicleSoundSynth();
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.vehicleType = vehicle;
        short[] samples = new short[512];
        byte[] bytes = new byte[samples.length * 2];
        long squareSum = 0L;
        int peak = 0, clippingSamples = 0;
        boolean bodyImpactFired = false, glassImpactFired = false;

        try (OutputStream out = Files.newOutputStream(output)) {
            writeHeader(out, sampleCount);
            for (int position = 0; position < sampleCount; position += samples.length) {
                float t = position / (float) SAMPLE_RATE;
                frame.volume = 0.9f;
                frame.turboLevel = vehicle == VehicleSoundSynth.SPORT_COUPE ? 3 : 0;
                frame.handbrake = 0f;
                frame.brake = 0f;
                frame.tireSlip = 0f;
                frame.offroad = 0f;
                frame.cockpit = t >= 5.25f;
                frame.impactStrength = 0f;
                if (t < 0.6f) {
                    frame.gear = 1;
                    frame.rpm = 900f;
                    frame.speedKmh = 0f;
                    frame.throttle = 0.05f;
                    frame.turboSpool = 0f;
                } else if (t < 1.8f) {
                    float p = (t - 0.6f) / 1.2f;
                    frame.gear = 1;
                    frame.rpm = 950f + 5250f * p;
                    frame.speedKmh = 4f + 51f * p;
                    frame.throttle = 0.94f;
                    frame.turboSpool = frame.turboLevel > 0
                            ? Math.min(1f, 0.15f + p) : 0f;
                } else if (t < 3.2f) {
                    float p = (t - 1.8f) / 1.4f;
                    frame.gear = 2;
                    frame.rpm = 4150f + 2250f * p;
                    frame.speedKmh = 55f + 65f * p;
                    frame.throttle = 0.95f;
                    frame.turboSpool = frame.turboLevel > 0 ? 0.95f : 0f;
                } else if (t < 4.5f) {
                    float p = (t - 3.2f) / 1.3f;
                    frame.gear = 3;
                    frame.rpm = 4550f + 2050f * p;
                    frame.speedKmh = 120f + 70f * p;
                    frame.throttle = 0.95f;
                    frame.turboSpool = frame.turboLevel > 0 ? 1f : 0f;
                } else if (t < 5.25f) {
                    float p = (t - 4.5f) / 0.75f;
                    frame.gear = 3;
                    frame.rpm = 6500f - 2700f * p;
                    frame.speedKmh = 190f - 35f * p;
                    frame.throttle = 0f;
                    frame.turboSpool = frame.turboLevel > 0
                            ? Math.max(0f, 1f - 1.4f * p) : 0f;
                    frame.brake = 0.55f;
                } else {
                    float p = (t - 5.25f) / 2.75f;
                    frame.gear = 3;
                    frame.rpm = 3400f - 1200f * p;
                    frame.speedKmh = 125f - 65f * p;
                    frame.throttle = 0.28f;
                    frame.turboSpool = frame.turboLevel > 0 ? 0.25f : 0f;
                    frame.offroad = Math.min(1f, (t - 5.25f) * 2.2f);
                    frame.tireSlip = Math.min(0.65f, p);
                }
                if (vehicle == VehicleSoundSynth.PICKUP) frame.rpm *= 0.82f;
                if (!bodyImpactFired && t >= 6.4f) {
                    frame.impactType = VehicleSoundSynth.IMPACT_METAL;
                    frame.impactStrength = 0.8f;
                    bodyImpactFired = true;
                } else if (!glassImpactFired && t >= 6.95f) {
                    frame.impactType = VehicleSoundSynth.IMPACT_GLASS;
                    frame.impactStrength = 0.6f;
                    glassImpactFired = true;
                }

                synth.render(samples, frame);
                int count = Math.min(samples.length, sampleCount - position);
                for (int i = 0; i < count; i++) {
                    int value = samples[i];
                    int magnitude = Math.abs(value);
                    peak = Math.max(peak, magnitude);
                    squareSum += (long) value * value;
                    if (magnitude >= 32766) clippingSamples++;
                    bytes[i * 2] = (byte) value;
                    bytes[i * 2 + 1] = (byte) (value >>> 8);
                }
                out.write(bytes, 0, count * 2);
            }
        }
        double rms = Math.sqrt(squareSum / (double) sampleCount) / 32768.0;
        if (peak < 1000 || rms < 0.005 || clippingSamples > sampleCount / 1000) {
            throw new IllegalStateException("Unexpected PCM level: peak=" + peak
                    + ", rms=" + rms + ", clipped=" + clippingSamples);
        }
        System.out.printf("WAV: %s (vehicle %d, %d Hz, %.3f RMS, peak %d, clipped %d)%n",
                output.toAbsolutePath(), vehicle, SAMPLE_RATE, rms, peak, clippingSamples);
    }

    private static int parseVehicle(String value) {
        switch (value.toLowerCase(java.util.Locale.ROOT)) {
            case "sedan": return VehicleSoundSynth.SEDAN;
            case "pickup": return VehicleSoundSynth.PICKUP;
            case "coupe": return VehicleSoundSynth.SPORT_COUPE;
            default: throw new IllegalArgumentException("Vehicle must be sedan, pickup, or coupe");
        }
    }

    private static void writeHeader(OutputStream out, int sampleCount) throws IOException {
        int dataBytes = sampleCount * 2;
        ascii(out, "RIFF");
        little32(out, 36 + dataBytes);
        ascii(out, "WAVE");
        ascii(out, "fmt ");
        little32(out, 16);
        little16(out, 1); // PCM
        little16(out, 1); // mono
        little32(out, SAMPLE_RATE);
        little32(out, SAMPLE_RATE * 2);
        little16(out, 2); // block alignment
        little16(out, 16);
        ascii(out, "data");
        little32(out, dataBytes);
    }

    private static void ascii(OutputStream out, String value) throws IOException {
        for (int i = 0; i < value.length(); i++) out.write(value.charAt(i));
    }

    private static void little16(OutputStream out, int value) throws IOException {
        out.write(value & 0xff);
        out.write((value >>> 8) & 0xff);
    }

    private static void little32(OutputStream out, int value) throws IOException {
        little16(out, value);
        little16(out, value >>> 16);
    }
}
