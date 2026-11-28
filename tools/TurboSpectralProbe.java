package com.impactvalley.mobile;

/** Measures whether the compressor blade keeps its own inharmonic pitch. */
public final class TurboSpectralProbe {
    private TurboSpectralProbe() { }

    public static void main(String[] args) {
        VehicleSoundSynth synth = new VehicleSoundSynth();
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        frame.rpm = 0f;
        frame.throttle = 0f;
        frame.speedKmh = 0f;
        frame.gear = 0;
        frame.turboLevel = 5;
        frame.turboSpool = 1f;
        frame.volume = 1f;
        short[] block = new short[512];
        for (int i = 0; i < 260; i++) synth.render(block, frame);
        short[] oneSecond = new short[VehicleSoundSynth.SAMPLE_RATE];
        int cursor = 0;
        while (cursor < oneSecond.length) {
            synth.render(block, frame);
            int count = Math.min(block.length, oneSecond.length - cursor);
            System.arraycopy(block, 0, oneSecond, cursor, count);
            cursor += count;
        }
        double base = toneAmplitude(oneSecond, 660.0);
        double blade = toneAmplitude(oneSecond, 660.0 * 1.93);
        double falseHarmonic = toneAmplitude(oneSecond, 1320.0);
        System.out.printf("base %.2f, blade %.2f, base octave %.2f%n",
                base, blade, falseHarmonic);
    }

    static double toneAmplitude(short[] samples, double frequency) {
        double cosine = 0, sine = 0, weight = 0;
        for (int i = 0; i < samples.length; i++) {
            double window = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * i
                    / (samples.length - 1));
            double angle = 2.0 * Math.PI * frequency * i
                    / VehicleSoundSynth.SAMPLE_RATE;
            cosine += window * samples[i] * Math.cos(angle);
            sine += window * samples[i] * Math.sin(angle);
            weight += window;
        }
        return 2.0 * Math.hypot(cosine, sine) / weight;
    }
}
