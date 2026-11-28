package com.impactvalley.mobile;

/** Measures crowd hiss and PCM headroom with the game's 26-car traffic count. */
public final class VehicleSoundSynthTrafficNoiseTest {
    private static final int BLOCK = 512;

    public static void main(String[] args) {
        double one = highFrequencyRms(1);
        double crowd = highFrequencyRms(26);
        double ratio = crowd / one;
        System.out.printf("Passing-air high-frequency RMS: one=%.2f crowd=%.2f ratio=%.2f%n",
                one, crowd, ratio);
        if (ratio >= 10.0) {
            throw new AssertionError("Traffic hiss sums coherently and masks other sounds: " + ratio);
        }
        twentySixCarStressDoesNotClip();
        System.out.println("26-car traffic noise tests passed.");
    }

    private static double highFrequencyRms(int count) {
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.rpm = 0f;
        frame.volume = 1f;
        frame.trafficCount = count;
        for (int i = 0; i < count; i++) {
            frame.trafficX[i] = 35f;
            frame.trafficZ[i] = 0f;
            frame.trafficSpeedKmh[i] = 90f;
            frame.trafficType[i] = VehicleSoundSynth.SEDAN;
        }
        VehicleSoundSynth synth = new VehicleSoundSynth();
        VehicleSoundSynth quietSynth = new VehicleSoundSynth();
        VehicleSoundSynth.Frame quietFrame = new VehicleSoundSynth.Frame();
        quietFrame.rpm = 0f;
        quietFrame.volume = 1f;
        short[] samples = new short[BLOCK * 2];
        short[] quietSamples = new short[BLOCK * 2];
        for (int block = 0; block < 100; block++) {
            synth.renderStereo(samples, frame);
            quietSynth.renderStereo(quietSamples, quietFrame);
        }
        double energy = 0;
        int last = 0, beforeLast = 0;
        int frames = 0;
        for (int block = 0; block < 120; block++) {
            synth.renderStereo(samples, frame);
            quietSynth.renderStereo(quietSamples, quietFrame);
            for (int i = 1; i < samples.length; i += 2) {
                int current = samples[i] - quietSamples[i];
                double highPass = current - 2.0 * last + beforeLast;
                energy += highPass * highPass;
                beforeLast = last;
                last = current;
                frames++;
            }
        }
        return Math.sqrt(energy / frames);
    }

    private static void twentySixCarStressDoesNotClip() {
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.rpm = 7100f;
        frame.speedKmh = 205f;
        frame.throttle = 1f;
        frame.turboLevel = 5;
        frame.turboSpool = 1f;
        frame.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        frame.tireSlip = 0.8f;
        frame.rainIntensity = 1f;
        frame.roadWetness = 1f;
        frame.volume = 1f;
        frame.trafficCount = 26;
        for (int i = 0; i < frame.trafficCount; i++) {
            frame.trafficX[i] = (i % 2 == 0 ? -1f : 1f) * (5f + i % 4);
            frame.trafficZ[i] = -8f + i % 7;
            frame.trafficSpeedKmh[i] = 105f + i % 3 * 15f;
            frame.trafficType[i] = i % 3;
        }
        VehicleSoundSynth synth = new VehicleSoundSynth();
        short[] samples = new short[BLOCK * 2];
        int rails = 0;
        for (int block = 0; block < 80; block++) {
            frame.impactStrength = block == 45 ? 1f : 0f;
            synth.renderStereo(samples, frame);
            for (short sample : samples) {
                if (Math.abs((int) sample) >= 32766) rails++;
            }
        }
        if (rails != 0) throw new AssertionError("26-car mix clips PCM rails: " + rails);
    }
}
