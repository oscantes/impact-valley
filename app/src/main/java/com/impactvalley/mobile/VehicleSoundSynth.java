package com.impactvalley.mobile;

/**
 * Pure Java, allocation-free PCM model shared by Android playback and the offline preview.
 * The note is original synthesis: a six-cylinder firing cadence, exhaust harmonics,
 * intake/compressor noise, rolling surfaces, wind, and short collision resonances.
 */
public final class VehicleSoundSynth {
    public static final int SAMPLE_RATE = 44100;
    public static final int IMPACT_METAL = 0;
    public static final int IMPACT_GLASS = 1;
    public static final int SEDAN = 0;
    public static final int PICKUP = 1;
    public static final int SPORT_COUPE = 2;
    /** Fixed voice pool: no allocations are made by the audio rendering loop. */
    public static final int MAX_TRAFFIC = 32;
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final int TRAFFIC_SINE_BITS = 11;
    private static final int TRAFFIC_SINE_SIZE = 1 << TRAFFIC_SINE_BITS;
    private static final float TRAFFIC_SINE_SCALE = TRAFFIC_SINE_SIZE / TWO_PI;
    private static final float[] TRAFFIC_SINE = makeTrafficSineTable();
    private static final int EXHAUST_PIPE_SIZE = 512;

    /** Snapshot of the physics state for one small audio buffer. */
    public static final class Frame {
        public float rpm = 900f;
        public float speedKmh;
        public float throttle;
        public float handbrake;
        public float brake;
        public float tireSlip;
        public float turboSpool;
        public float offroad;
        public float rainIntensity;
        public float roadWetness;
        public float volume = 0.8f;
        public int turboLevel;
        public int vehicleType;
        public boolean cockpit;
        public int gear = 1;
        public int impactType = IMPACT_METAL;
        public float impactStrength;
        /** Contact position in vehicle coordinates, from left -1 to right +1. */
        public float impactPan;
        /** One menu selection event for this render buffer. */
        public boolean uiClick;
        /** Mutes the world while a menu click is played after gameplay audio pauses. */
        public boolean uiOnly;
        public float listenerX, listenerZ, listenerYaw, listenerSpeedKmh;
        public int trafficCount;
        public final float[] trafficX = new float[MAX_TRAFFIC];
        public final float[] trafficZ = new float[MAX_TRAFFIC];
        public final float[] trafficYaw = new float[MAX_TRAFFIC];
        public final float[] trafficSpeedKmh = new float[MAX_TRAFFIC];
        public final int[] trafficType = new int[MAX_TRAFFIC];
    }

    private float enginePhase, crankPhase, turboPhase, turboBladePhase;
    private float secondTurboPhase, blowOffPhase, blowOffChordPhase;
    private float gearWhinePhase, shiftClunkPhase;
    private float squealPhase, grainPhase, impactPhase, metalPhaseA, metalPhaseB;
    private float glassPhaseA, glassPhaseB;
    private float impactPitch = 1f, crushEnvelope, crushBurst;
    private int crushCountdown;
    private float uiClickPhase, uiClickEnvelope;
    private float bankPhase, resonancePhase, intakeThroatPhase;
    private float smoothRpm = 900f, smoothSpeed, smoothThrottle, smoothHandbrake;
    private float smoothBrake, smoothTireSlip, smoothCabin;
    private float smoothSpool, smoothOffroad, smoothVolume = 0.8f;
    private float smoothRain, smoothWetRoad;
    private float exhaustLowPass, intakeFastLowPass, intakeSlowLowPass;
    private float exhaustMidPass, exhaustImpulseLowPass, intakeThroatLowPass;
    private float exhaustPipeDamping;
    private final float[] exhaustPipe = new float[EXHAUST_PIPE_SIZE];
    private int exhaustPipeCursor;
    private float tireLowPass, gravelLowPass, windFastLowPass, windSlowLowPass;
    private float rainFastLeft, rainSlowLeft, rainFastRight, rainSlowRight;
    private float rainTapLeft, rainTapRight;
    private float rainRoofLeft, rainRoofRight;
    private float rainRoofVelocityLeft, rainRoofVelocityRight;
    private float cabinLowPass;
    private float trafficCabinLeft, trafficCabinRight;
    private float trafficBusEnvelopeLeft, trafficBusEnvelopeRight;
    private float impactLowPass, impactMidPass;
    private float blowOffEnvelope, shiftEnvelope, shiftClunkEnvelope, shiftCooldown;
    private float overrunEnvelope, backfireEnvelope;
    private float thudEnvelope, crackEnvelope, metalEnvelope, glassEnvelope;
    private float contactEnvelope, rattleEnvelope, rattleBurst;
    private float panelDisplacement, panelVelocity, impactPan;
    private int rattleCountdown;
    private float intakeSurgeEnvelope;
    private float lastRequestedThrottle;
    private int lastGear = 1;
    private int noiseState = 0x59a74c3d;
    private int rainNoiseLeft = 0x2d8c51a7, rainNoiseRight = 0x6e39b42f;
    private final float[] trafficPhase = new float[MAX_TRAFFIC];
    private final float[] trafficHz = new float[MAX_TRAFFIC];
    private final float[] trafficTargetHz = new float[MAX_TRAFFIC];
    private final float[] trafficGainLeft = new float[MAX_TRAFFIC];
    private final float[] trafficGainRight = new float[MAX_TRAFFIC];
    private final float[] trafficTargetLeft = new float[MAX_TRAFFIC];
    private final float[] trafficTargetRight = new float[MAX_TRAFFIC];
    private final float[] trafficFundamentalWeight = new float[MAX_TRAFFIC];
    private final float[] trafficHarmonicWeight = new float[MAX_TRAFFIC];
    private final float[] trafficAirWeight = new float[MAX_TRAFFIC];
    private final int[] trafficNoiseState = new int[MAX_TRAFFIC];
    private int trafficActiveCount;

    public VehicleSoundSynth() {
        int seed = 0x4f1bbcdc;
        for (int i = 0; i < MAX_TRAFFIC; i++) {
            seed += 0x9e3779b9;
            int mixed = seed ^ (seed >>> 16);
            mixed *= 0x7feb352d;
            mixed ^= mixed >>> 15;
            mixed *= 0x846ca68b;
            mixed ^= mixed >>> 16;
            trafficNoiseState[i] = mixed == 0 ? 0x59a74c3d : mixed;
        }
    }

    /** Clears one-shot sounds after an app pause without resetting engine pitch. */
    public void clearTransients() {
        blowOffEnvelope = shiftEnvelope = shiftClunkEnvelope = 0f;
        overrunEnvelope = backfireEnvelope = 0f;
        thudEnvelope = crackEnvelope = 0f;
        metalEnvelope = glassEnvelope = 0f;
        crushEnvelope = crushBurst = uiClickEnvelope = 0f;
        contactEnvelope = rattleEnvelope = rattleBurst = 0f;
        panelDisplacement = panelVelocity = intakeSurgeEnvelope = 0f;
        crushCountdown = rattleCountdown = 0;
        rainTapLeft = rainTapRight = 0f;
        rainRoofLeft = rainRoofRight = 0f;
        rainRoofVelocityLeft = rainRoofVelocityRight = 0f;
        trafficCabinLeft = trafficCabinRight = 0f;
        trafficBusEnvelopeLeft = trafficBusEnvelopeRight = 0f;
        for (int i = 0; i < trafficActiveCount; i++) {
            trafficGainLeft[i] = trafficGainRight[i] = 0f;
            trafficTargetLeft[i] = trafficTargetRight[i] = 0f;
        }
        trafficActiveCount = 0;
    }

    /** Renders mono, signed 16-bit audio into a reusable buffer. */
    public void render(short[] destination, Frame state) {
        renderInternal(destination, state, false);
    }

    /** Renders interleaved stereo PCM. The destination length must be even. */
    public void renderStereo(short[] destination, Frame state) {
        if ((destination.length & 1) != 0) {
            throw new IllegalArgumentException("Stereo destination requires an even sample count");
        }
        renderInternal(destination, state, true);
    }

    private void renderInternal(short[] destination, Frame state, boolean stereo) {
        int frames = stereo ? destination.length / 2 : destination.length;
        float requestedRpm = finite(state.rpm, 0f, 8500f);
        float requestedSpeed = finite(Math.abs(state.speedKmh), 0f, 320f);
        float requestedThrottle = unit(state.throttle);
        float requestedBrake = unit(state.handbrake);
        float requestedFootBrake = unit(state.brake);
        float requestedTireSlip = unit(state.tireSlip);
        float requestedVolume = unit(state.volume);
        int requestedTurboLevel = Math.max(0, Math.min(5, state.turboLevel));
        float requestedSpool = requestedTurboLevel > 0 ? unit(state.turboSpool) : 0f;
        float requestedOffroad = unit(state.offroad);
        float requestedRain = unit(state.rainIntensity);
        float requestedWetRoad = unit(state.roadWetness);
        int requestedGear = state.gear;
        int requestedVehicle = Math.max(SEDAN, Math.min(SPORT_COUPE, state.vehicleType));
        if (requestedTurboLevel == 0) blowOffEnvelope = 0f;
        float requestedCabin = state.cockpit ? 1f : 0f;
        float cylinderDivisor = requestedVehicle == PICKUP ? 15f : 20f;
        float firstWeight = requestedVehicle == PICKUP ? 0.50f
                : requestedVehicle == SPORT_COUPE ? 0.39f : 0.56f;
        float secondWeight = requestedVehicle == PICKUP ? 0.19f
                : requestedVehicle == SPORT_COUPE ? 0.36f : 0.27f;
        float thirdWeight = requestedVehicle == PICKUP ? 0.17f
                : requestedVehicle == SPORT_COUPE ? 0.24f : 0.12f;
        float crankWeight = requestedVehicle == PICKUP ? 0.29f
                : requestedVehicle == SPORT_COUPE ? 0.11f : 0.14f;
        float exhaustLevel = requestedVehicle == PICKUP ? 1.11f
                : requestedVehicle == SPORT_COUPE ? 1.02f : 0.86f;
        float gearWhineLevel = requestedVehicle == SPORT_COUPE ? 0.029f
                : requestedVehicle == PICKUP ? 0.011f : 0.016f;
        int pipeShortDelay = requestedVehicle == SPORT_COUPE ? 127
                : requestedVehicle == PICKUP ? 191 : 151;
        int pipeLongDelay = requestedVehicle == SPORT_COUPE ? 173
                : requestedVehicle == PICKUP ? 259 : 217;
        float pipeBodyLevel = requestedVehicle == SPORT_COUPE ? 0.52f
                : requestedVehicle == PICKUP ? 0.48f : 0.28f;
        float incomingImpact = unit(state.impactStrength);
        if (incomingImpact > 0f) {
            boolean glass = state.impactType == IMPACT_GLASS;
            float heavy = Math.max(0f, (incomingImpact - 0.34f) / 0.66f);
            impactPan = finite(Float.isFinite(state.impactPan)
                    ? state.impactPan : 0f, -1f, 1f);
            contactEnvelope = Math.max(contactEnvelope, incomingImpact
                    * (glass ? 0.96f : 1f));
            rattleEnvelope = Math.max(rattleEnvelope, incomingImpact
                    * (glass ? 0.62f : 0.38f + 0.47f * heavy));
            panelVelocity += incomingImpact * (glass ? 0.08f : 0.20f);
            thudEnvelope = Math.max(thudEnvelope, incomingImpact *
                    (glass ? 0.58f : 1f));
            crackEnvelope = Math.max(crackEnvelope, incomingImpact *
                    (glass ? 0.85f : 0.60f));
            metalEnvelope = Math.max(metalEnvelope, incomingImpact *
                    (glass ? 0.16f : 0.70f));
            glassEnvelope = Math.max(glassEnvelope, incomingImpact *
                    (glass ? 0.82f : 0.05f * heavy));
            crushEnvelope = Math.max(crushEnvelope, heavy * incomingImpact *
                    (glass ? 0.37f : 0.88f));
            impactPitch = 0.92f + (noiseState & 255) * (0.16f / 255f);
            impactPhase = 0f;
            metalPhaseA = metalPhaseB = glassPhaseA = glassPhaseB = 0f;
            crushCountdown = rattleCountdown = 0;
        }
        if (state.uiClick) {
            uiClickEnvelope = 1f;
            uiClickPhase = 0f;
        }

        // A loaded compressor vents on throttle lift. The gear edge gives a brief
        // ignition cut so the engine follows the physics transmission.
        if (requestedTurboLevel > 0 && smoothSpool > 0.18f
                && smoothThrottle - requestedThrottle > 0.28f
                && blowOffEnvelope < 0.24f) {
            blowOffEnvelope = smoothSpool * (0.62f + requestedTurboLevel * 0.075f);
        }
        if (smoothRpm > 3000f && smoothThrottle - requestedThrottle > 0.35f
                && overrunEnvelope < 0.18f) {
            overrunEnvelope = 0.52f;
        }
        if (shiftCooldown <= 0f && requestedGear != lastGear
                && requestedGear > 0 && lastGear > 0 && requestedSpeed > 12f) {
            shiftEnvelope = 0.6f;
            shiftClunkEnvelope = 0.75f;
            if (requestedTurboLevel > 0) {
                blowOffEnvelope = Math.max(blowOffEnvelope, 0.35f * smoothSpool);
            }
            shiftCooldown = 0.28f;
        }
        if (shiftCooldown <= 0f && requestedThrottle > 0.55f
                && lastRequestedThrottle > 0.55f && requestedSpeed > 12f
                && requestedRpm + 450f < smoothRpm) {
            shiftEnvelope = 0.45f;
            shiftClunkEnvelope = 0.5f;
            shiftCooldown = 0.28f;
        }
        if (requestedThrottle - lastRequestedThrottle > 0.19f
                && requestedRpm > 1200f) {
            intakeSurgeEnvelope = Math.max(intakeSurgeEnvelope,
                    Math.min(1f, requestedThrottle - lastRequestedThrottle));
        }
        shiftCooldown = Math.max(0f, shiftCooldown - frames / (float) SAMPLE_RATE);
        lastGear = requestedGear;
        lastRequestedThrottle = requestedThrottle;
        updateTrafficTargets(state);

        for (int i = 0; i < frames; i++) {
            smoothRpm += (requestedRpm - smoothRpm) * 0.00085f;
            smoothSpeed += (requestedSpeed - smoothSpeed) * 0.0007f;
            smoothThrottle += (requestedThrottle - smoothThrottle) * 0.0015f;
            smoothHandbrake += (requestedBrake - smoothHandbrake) * 0.0007f;
            smoothBrake += (requestedFootBrake - smoothBrake) * 0.0009f;
            smoothTireSlip += (requestedTireSlip - smoothTireSlip) * 0.0011f;
            smoothSpool += (requestedSpool - smoothSpool) * 0.00015f;
            smoothOffroad += (requestedOffroad - smoothOffroad) * 0.00012f;
            smoothRain += (requestedRain - smoothRain) * 0.0003f;
            smoothWetRoad += (requestedWetRoad - smoothWetRoad) * 0.00016f;
            smoothVolume += (requestedVolume - smoothVolume) * 0.001f;
            smoothCabin += (requestedCabin - smoothCabin) * 0.00055f;

            noiseState ^= noiseState << 13;
            noiseState ^= noiseState >>> 17;
            noiseState ^= noiseState << 5;
            float noise = (noiseState & 0xffff) * (1f / 32767.5f) - 1f;

            // Cylinder cadence and harmonic balance follow the selected powertrain.
            // The pickup fires four times per revolution; both sixes fire three.
            float firingHz = Math.max(18f, smoothRpm / cylinderDivisor);
            enginePhase = wrapPhase(enginePhase + TWO_PI * firingHz / SAMPLE_RATE);
            crankPhase = wrapPhase(crankPhase + TWO_PI * (smoothRpm / 60f) / SAMPLE_RATE);
            bankPhase = wrapPhase(bankPhase + TWO_PI * firingHz * 0.502f / SAMPLE_RATE);
            resonancePhase = wrapPhase(resonancePhase + TWO_PI
                    * (firingHz * (requestedVehicle == SPORT_COUPE ? 1.47f : 0.74f))
                    / SAMPLE_RATE);
            float motor = 0f;
            float pipeInput = 0f;
            if (smoothRpm > 80f) {
                float first = (float) Math.sin(enginePhase);
                float second = (float) Math.sin(enginePhase * 2f - 0.43f);
                float third = (float) Math.sin(enginePhase * 3f + 0.37f);
                float crankOrder = (float) Math.sin(crankPhase + 0.8f);
                float load = smoothThrottle * (0.65f
                        + 0.35f * (requestedTurboLevel > 0 ? smoothSpool : 0f));
                float pulse = requestedVehicle == PICKUP
                        ? 0.84f + 0.16f * (float) Math.sin(crankPhase - 0.65f)
                        : requestedVehicle == SPORT_COUPE
                        ? 0.94f + 0.06f * (float) Math.sin(bankPhase) : 1f;
                float bankBeat = requestedVehicle == SPORT_COUPE
                        ? 0.09f * (float) Math.sin(bankPhase + 0.77f) : 0f;
                float firingWave = firstWeight * first + secondWeight * second
                        + (thirdWeight + 0.055f * load) * third
                        + crankWeight * crankOrder + bankBeat;
                float firingImpulse = Math.max(0f, (float) Math.sin(enginePhase + 0.34f));
                firingImpulse *= firingImpulse;
                firingImpulse *= firingImpulse;
                firingImpulse = (firingImpulse - 0.1875f)
                        * (0.012f + 0.043f * load)
                        * (requestedVehicle == SPORT_COUPE ? 1f
                        : requestedVehicle == PICKUP ? 0.7f : 0.45f);
                exhaustImpulseLowPass += (firingImpulse - exhaustImpulseLowPass) * 0.13f;
                float exhaust = exhaustLevel * pulse * (0.115f + 0.16f * load)
                        * firingWave / (1f + 0.37f * Math.abs(firingWave));
                float resonantBody = (requestedVehicle == SPORT_COUPE ? 0.028f
                        : requestedVehicle == PICKUP ? 0.024f : 0.012f)
                        * (0.22f + 0.78f * load)
                        * (float) Math.sin(resonancePhase);
                float filter = requestedVehicle == SPORT_COUPE ? 0.18f
                        : requestedVehicle == PICKUP ? 0.075f : 0.105f;
                exhaustLowPass += (exhaust - exhaustLowPass) * (filter + 0.055f * load);
                exhaustMidPass += (exhaust - exhaustMidPass) * 0.035f;
                motor = requestedVehicle == SPORT_COUPE
                        ? 0.43f * exhaustLowPass + 0.42f * exhaust
                        + 0.15f * (exhaust - exhaustMidPass) + resonantBody
                        : 0.78f * exhaustLowPass + 0.22f * exhaust + resonantBody;
                motor += 0.38f * firingImpulse + 0.62f * exhaustImpulseLowPass;
                pipeInput = 0.82f * exhaust + 0.18f * firingImpulse;
            }
            // Two damped reflections give the exhaust a short, hollow pipe
            // resonance. The separate bank lengths shape the V6 growl without
            // introducing a sampled engine recording or aliased high harmonics.
            float shortReflection = exhaustPipe[(exhaustPipeCursor - pipeShortDelay)
                    & (EXHAUST_PIPE_SIZE - 1)];
            float longReflection = exhaustPipe[(exhaustPipeCursor - pipeLongDelay)
                    & (EXHAUST_PIPE_SIZE - 1)];
            float pipeEcho = 0.25f * shortReflection + 0.18f * longReflection;
            exhaustPipeDamping += (pipeInput + 0.18f * pipeEcho
                    - exhaustPipeDamping) * 0.29f;
            exhaustPipe[exhaustPipeCursor] = exhaustPipeDamping;
            exhaustPipeCursor = (exhaustPipeCursor + 1) & (EXHAUST_PIPE_SIZE - 1);
            motor += pipeBodyLevel * pipeEcho;

            intakeFastLowPass += (noise - intakeFastLowPass) * 0.31f;
            intakeSlowLowPass += (noise - intakeSlowLowPass) * 0.045f;
            float intakeBand = intakeFastLowPass - intakeSlowLowPass;
            motor += intakeSurgeEnvelope * (0.055f * intakeBand
                    + 0.008f * exhaustImpulseLowPass);
            intakeSurgeEnvelope *= 0.99955f;
            intakeThroatPhase = wrapPhase(intakeThroatPhase + TWO_PI
                    * (firingHz * 1.96f) / SAMPLE_RATE);
            float intakeThroat = (float) Math.sin(intakeThroatPhase)
                    * (0.018f + 0.027f * smoothThrottle)
                    * (requestedVehicle == SPORT_COUPE ? 1f : 0.43f);
            intakeThroatLowPass += (intakeThroat - intakeThroatLowPass) * 0.19f;
            motor += intakeThroatLowPass * (0.14f + 0.86f * smoothThrottle);
            float compressor = requestedTurboLevel > 0
                    ? smoothSpool * (0.68f + 0.085f * requestedTurboLevel) : 0f;
            float turbo = 0f;
            if (compressor > 0.001f) {
                float compressorPitch = 390f + 0.17f * smoothRpm
                        + 270f * smoothSpool;
                turboPhase = wrapPhase(turboPhase + TWO_PI
                        * compressorPitch / SAMPLE_RATE);
                turboBladePhase = wrapPhase(turboBladePhase + TWO_PI
                        * (compressorPitch * 1.93f) / SAMPLE_RATE);
                float whistle = (float) Math.sin(turboPhase);
                float blade = (float) Math.sin(turboBladePhase + 0.41f);
                float pairedCompressor = 0f;
                if (requestedVehicle == SPORT_COUPE) {
                    secondTurboPhase = wrapPhase(secondTurboPhase + TWO_PI
                            * (compressorPitch * 1.018f + 8f) / SAMPLE_RATE);
                    pairedCompressor = 0.013f * (float) Math.sin(secondTurboPhase);
                }
                turbo = compressor * (0.020f * whistle + pairedCompressor
                        + 0.008f * blade + 0.051f * intakeBand);
            }
            float blowOff = 0f;
            if (blowOffEnvelope > 0.001f) {
                float blowOffPitch = 940f + 880f * blowOffEnvelope;
                blowOffPhase = wrapPhase(blowOffPhase + TWO_PI
                        * blowOffPitch / SAMPLE_RATE);
                blowOffChordPhase = wrapPhase(blowOffChordPhase + TWO_PI
                        * (blowOffPitch * 1.62f) / SAMPLE_RATE);
                blowOff = blowOffEnvelope * (0.125f * intakeBand
                        + 0.034f * (float) Math.sin(blowOffPhase)
                        + 0.014f * (float) Math.sin(blowOffChordPhase));
                blowOffEnvelope *= 0.99986f;
            }
            float shiftPop = 0f;
            if (shiftEnvelope > 0.001f) {
                motor *= 1f - 0.68f * shiftEnvelope;
                shiftPop = shiftEnvelope * (0.025f * noise
                        + 0.035f * (float) Math.sin(enginePhase * 2f));
                shiftEnvelope *= 0.99928f;
            }
            if (shiftClunkEnvelope > 0.001f) {
                shiftClunkPhase = wrapPhase(shiftClunkPhase + TWO_PI * 137f / SAMPLE_RATE);
                shiftPop += 0.063f * shiftClunkEnvelope
                        * (float) Math.sin(shiftClunkPhase)
                        + 0.038f * shiftClunkEnvelope
                        * (noise - intakeSlowLowPass);
                shiftClunkEnvelope *= 0.9991f;
            }
            gearWhinePhase = wrapPhase(gearWhinePhase + TWO_PI
                    * (110f + smoothRpm * 0.18f) / SAMPLE_RATE);
            float gearWhine = requestedGear > 0 && smoothSpeed > 6f
                    ? gearWhineLevel * smoothThrottle
                    * finite(smoothSpeed / 65f, 0f, 1f)
                    * (float) Math.sin(gearWhinePhase) : 0f;
            // Sparse overrun pops appear only after high-RPM throttle lift. The
            // seeded noise controls their spacing, avoiding a repetitive loop.
            if (overrunEnvelope > 0.001f) {
                if ((noiseState & 4095) == 0) {
                    backfireEnvelope = Math.max(backfireEnvelope, overrunEnvelope);
                }
                overrunEnvelope *= 0.99991f;
            }
            float backfire = 0f;
            if (backfireEnvelope > 0.001f) {
                backfire = backfireEnvelope * (0.045f * noise
                        + 0.033f * (float) Math.sin(crankPhase));
                backfireEnvelope *= 0.995f;
            }

            // Pavement hiss, handbrake squeal, and uneven gravel crunch.
            float rolling = finite(smoothSpeed / 110f, 0f, 1.35f);
            float skid = finite((smoothSpeed - 5f) / 45f, 0f, 1f)
                    * Math.max(smoothTireSlip, 0.6f * smoothHandbrake)
                    * (1f - 0.72f * smoothOffroad);
            tireLowPass += (noise - tireLowPass) * 0.08f;
            float tires = (0.018f * rolling + 0.103f * skid)
                    * (noise - tireLowPass * 0.6f);
            if (skid > 0.001f) {
                squealPhase = wrapPhase(squealPhase
                        + TWO_PI * (580f + 4f * smoothSpeed) / SAMPLE_RATE);
                tires += 0.058f * skid * (float) Math.sin(squealPhase);
            }
            // Brakes contribute a quieter disc hiss before the tires break loose.
            tires += 0.012f * smoothBrake * rolling * (noise - tireLowPass);
            if (smoothOffroad > 0.001f && rolling > 0.001f) {
                gravelLowPass += (noise - gravelLowPass) * 0.022f;
                grainPhase = wrapPhase(grainPhase + TWO_PI
                        * (16f + 0.82f * smoothSpeed) / SAMPLE_RATE);
                float grain = Math.max(0f, (float) Math.sin(grainPhase));
                tires += smoothOffroad * rolling *
                        (0.052f * gravelLowPass + 0.035f * noise * grain);
            }
            // A damp road continues to throw water after the shower has passed.
            // The texture follows road speed and fades when driving onto dirt.
            float tireSpray = smoothWetRoad * (1f - 0.85f * smoothOffroad)
                    * rolling * rolling;
            tires += tireSpray * (0.033f * (noise - tireLowPass)
                    + 0.013f * tireLowPass);

            // Two noise bands provide wind rush and slow body buffeting. Its level
            // rises quadratically, so it stays quiet in the garage and emerges on
            // the long straight highway.
            windFastLowPass += (noise - windFastLowPass) * 0.22f;
            windSlowLowPass += (noise - windSlowLowPass) * 0.018f;
            float windSpeed = finite((smoothSpeed - 35f) / 200f, 0f, 1.25f);
            float windLevel = windSpeed * windSpeed;
            float wind = windLevel * (0.043f * (windFastLowPass - windSlowLowPass)
                    + 0.023f * windSlowLowPass);

            // Two independent rain streams make the roadside wash wide in stereo.
            // Random roof strikes excite short, damped panel modes. The cabin
            // hears those close impacts through the shell while its glass and
            // headliner soften most of the open-air wash.
            float rainfallLeft = 0f;
            float rainfallRight = 0f;
            if (smoothRain > 0.0001f) {
                rainNoiseLeft ^= rainNoiseLeft << 13;
                rainNoiseLeft ^= rainNoiseLeft >>> 17;
                rainNoiseLeft ^= rainNoiseLeft << 5;
                rainNoiseRight ^= rainNoiseRight << 13;
                rainNoiseRight ^= rainNoiseRight >>> 17;
                rainNoiseRight ^= rainNoiseRight << 5;
                float dropLeft = (rainNoiseLeft & 0xffff) * (1f / 32767.5f) - 1f;
                float dropRight = (rainNoiseRight & 0xffff) * (1f / 32767.5f) - 1f;
                rainFastLeft += (dropLeft - rainFastLeft) * 0.19f;
                rainSlowLeft += (dropLeft - rainSlowLeft) * 0.017f;
                rainFastRight += (dropRight - rainFastRight) * 0.19f;
                rainSlowRight += (dropRight - rainSlowRight) * 0.017f;
                int tapThreshold = 1 + (int) (8f * smoothRain);
                if ((rainNoiseLeft >>> 20) < tapThreshold) {
                    float strength = 0.56f + 0.44f * Math.abs(dropLeft);
                    rainTapLeft = Math.max(rainTapLeft, strength);
                    rainRoofVelocityLeft += 0.085f * strength;
                }
                if ((rainNoiseRight >>> 20) < tapThreshold) {
                    float strength = 0.56f + 0.44f * Math.abs(dropRight);
                    rainTapRight = Math.max(rainTapRight, strength);
                    rainRoofVelocityRight += 0.078f * strength;
                }
                float roofLeft = rainTapLeft * (dropLeft - rainFastLeft);
                float roofRight = rainTapRight * (dropRight - rainFastRight);
                rainTapLeft *= 0.996f;
                rainTapRight *= 0.996f;
                rainRoofVelocityLeft = 0.988f * rainRoofVelocityLeft
                        - 0.008f * rainRoofLeft;
                rainRoofVelocityRight = 0.987f * rainRoofVelocityRight
                        - 0.011f * rainRoofRight;
                rainRoofLeft += rainRoofVelocityLeft;
                rainRoofRight += rainRoofVelocityRight;
                float outsideLeft = 0.285f * (rainFastLeft - rainSlowLeft)
                        + 0.078f * rainSlowLeft + 0.094f * roofLeft
                        + 0.042f * rainRoofLeft;
                float outsideRight = 0.285f * (rainFastRight - rainSlowRight)
                        + 0.078f * rainSlowRight + 0.094f * roofRight
                        + 0.042f * rainRoofRight;
                float insideLeft = 0.084f * (rainFastLeft - rainSlowLeft)
                        + 0.110f * rainSlowLeft + 0.142f * roofLeft
                        + 0.120f * rainRoofLeft;
                float insideRight = 0.084f * (rainFastRight - rainSlowRight)
                        + 0.110f * rainSlowRight + 0.142f * roofRight
                        + 0.120f * rainRoofRight;
                float rainGain = smoothRain * (1.45f - 0.45f * smoothRain);
                rainfallLeft = rainGain * ((1f - smoothCabin) * outsideLeft
                        + smoothCabin * insideLeft);
                rainfallRight = rainGain * ((1f - smoothCabin) * outsideRight
                        + smoothCabin * insideRight);
            }

            // A collision begins with a short contact snap. The low panel modes
            // and irregular follow-up buckles carry its weight; small bumps do
            // not acquire the long crumple tail of a severe crash.
            float crash = 0f;
            if (thudEnvelope > 0.001f || crackEnvelope > 0.001f) {
                impactLowPass += (noise - impactLowPass) * 0.012f;
                impactMidPass += (noise - impactMidPass) * 0.11f;
                impactPhase = wrapPhase(impactPhase + TWO_PI
                        * (103f + 29f * thudEnvelope) * impactPitch / SAMPLE_RATE);
                panelVelocity = panelVelocity * 0.982f
                        - panelDisplacement * 0.012f;
                panelDisplacement += panelVelocity;
                crash = thudEnvelope * (0.14f * (float) Math.sin(impactPhase)
                        + 0.24f * (impactMidPass - impactLowPass)
                        + 0.09f * panelDisplacement)
                        + 0.15f * crackEnvelope * (noise - impactMidPass);
                thudEnvelope *= 0.99967f;
                crackEnvelope *= 0.9964f;
            }
            if (contactEnvelope > 0.001f) {
                // The first few milliseconds carry the hard contact and panel bend.
                // Broadband attack avoids a single pitched "boing" at every crash.
                crash += contactEnvelope * (0.27f * (noise - impactMidPass)
                        + 0.17f * (impactMidPass - impactLowPass));
                contactEnvelope *= 0.989f;
            }
            if (metalEnvelope > 0.001f) {
                metalPhaseA = wrapPhase(metalPhaseA + TWO_PI * 246f
                        * impactPitch / SAMPLE_RATE);
                metalPhaseB = wrapPhase(metalPhaseB + TWO_PI * 413f
                        * impactPitch / SAMPLE_RATE);
                crash += metalEnvelope * (0.055f * (float) Math.sin(metalPhaseA)
                        + 0.025f * (float) Math.sin(metalPhaseB)
                        + 0.085f * (impactMidPass - impactLowPass));
                metalEnvelope *= 0.99964f;
            }
            if (glassEnvelope > 0.001f) {
                glassPhaseA = wrapPhase(glassPhaseA + TWO_PI * 1723f
                        * impactPitch / SAMPLE_RATE);
                glassPhaseB = wrapPhase(glassPhaseB + TWO_PI * 3187f
                        * impactPitch / SAMPLE_RATE);
                crash += glassEnvelope * (0.038f * (float) Math.sin(glassPhaseA)
                        + 0.021f * (float) Math.sin(glassPhaseB)
                        + 0.16f * (noise - impactMidPass));
                glassEnvelope *= 0.99952f;
            }
            if (rattleEnvelope > 0.001f) {
                if (--rattleCountdown <= 0) {
                    rattleCountdown = 56 + ((noiseState >>> 22) & 191);
                    rattleBurst = Math.max(rattleBurst, rattleEnvelope
                            * (0.50f + ((noiseState >>> 16) & 255) * (0.50f / 255f)));
                }
                crash += rattleBurst * (0.16f * (noise - impactMidPass)
                        + 0.07f * (impactMidPass - impactLowPass));
                rattleBurst *= 0.975f;
                rattleEnvelope *= 0.99934f;
            }
            if (crushEnvelope > 0.001f) {
                if (--crushCountdown <= 0) {
                    crushCountdown = 70 + ((noiseState >>> 24) & 127);
                    crushBurst = Math.max(crushBurst, crushEnvelope
                            * (0.52f + ((noiseState >>> 16) & 255) * (0.48f / 255f)));
                }
                crash += crushBurst * (0.12f * (noise - impactLowPass)
                        + 0.055f * impactMidPass);
                crushBurst *= 0.994f;
                crushEnvelope *= 0.99948f;
            }

            // A quiet, tactile switch tick is mixed on the same audio stream.
            // This also sounds when the world audio is paused for a menu.
            float interfaceClick = 0f;
            if (uiClickEnvelope > 0.001f) {
                uiClickPhase = wrapPhase(uiClickPhase + TWO_PI
                        * (760f + 180f * uiClickEnvelope) / SAMPLE_RATE);
                interfaceClick = uiClickEnvelope * (0.092f
                        * (float) Math.sin(uiClickPhase) + 0.024f * noise);
                uiClickEnvelope *= 0.9973f;
            }

            float trafficLeft = 0f;
            float trafficRight = 0f;
            for (int voice = 0; voice < trafficActiveCount; voice++) {
                trafficGainLeft[voice] += (trafficTargetLeft[voice]
                        - trafficGainLeft[voice]) * 0.0016f;
                trafficGainRight[voice] += (trafficTargetRight[voice]
                        - trafficGainRight[voice]) * 0.0016f;
                float gain = trafficGainLeft[voice] + trafficGainRight[voice];
                if (gain < 0.00008f) continue;
                trafficHz[voice] += (trafficTargetHz[voice]
                        - trafficHz[voice]) * 0.0012f;
                trafficPhase[voice] = wrapPhase(trafficPhase[voice]
                        + TWO_PI * trafficHz[voice] / SAMPLE_RATE);
                float baseTone = trafficSine(trafficPhase[voice]);
                float upperTone = trafficSine(trafficPhase[voice] * 2f + 0.48f);
                float character = trafficFundamentalWeight[voice] * baseTone
                        + trafficHarmonicWeight[voice] * upperTone;
                // Independent turbulence prevents a crowd from becoming one loud hiss.
                int airNoiseState = trafficNoiseState[voice];
                airNoiseState ^= airNoiseState << 13;
                airNoiseState ^= airNoiseState >>> 17;
                airNoiseState ^= airNoiseState << 5;
                trafficNoiseState[voice] = airNoiseState;
                float airNoise = (airNoiseState & 0xffff) * (1f / 32767.5f) - 1f;
                float passingAir = airNoise * trafficAirWeight[voice];
                float trafficSound = character + passingAir;
                trafficLeft += trafficGainLeft[voice] * trafficSound;
                trafficRight += trafficGainRight[voice] * trafficSound;
            }
            // Dense traffic cannot bury the player's engine. The bus envelope
            // reacts quickly to simultaneous pass-bys and releases gradually.
            float trafficLevelLeft = Math.abs(trafficLeft);
            float trafficLevelRight = Math.abs(trafficRight);
            trafficBusEnvelopeLeft += (trafficLevelLeft - trafficBusEnvelopeLeft)
                    * (trafficLevelLeft > trafficBusEnvelopeLeft ? 0.012f : 0.0007f);
            trafficBusEnvelopeRight += (trafficLevelRight - trafficBusEnvelopeRight)
                    * (trafficLevelRight > trafficBusEnvelopeRight ? 0.012f : 0.0007f);
            trafficLeft /= 1f + 1.7f * trafficBusEnvelopeLeft;
            trafficRight /= 1f + 1.7f * trafficBusEnvelopeRight;

            float exterior = motor + gearWhine + turbo + blowOff
                    + shiftPop + backfire + tires + wind;
            cabinLowPass += (exterior - cabinLowPass) * 0.062f;
            float interior = 0.82f * cabinLowPass + 0.14f * motor;
            float centered = (1f - smoothCabin) * exterior
                    + smoothCabin * interior + interfaceClick;
            if (state.uiOnly) {
                short clickSample = pcm(interfaceClick * smoothVolume);
                if (stereo) {
                    destination[i * 2] = clickSample;
                    destination[i * 2 + 1] = clickSample;
                } else {
                    destination[i] = clickSample;
                }
                continue;
            }
            trafficCabinLeft += (trafficLeft - trafficCabinLeft) * 0.052f;
            trafficCabinRight += (trafficRight - trafficCabinRight) * 0.052f;
            float heardLeft = (1f - smoothCabin) * trafficLeft
                    + smoothCabin * (0.43f * trafficCabinLeft);
            float heardRight = (1f - smoothCabin) * trafficRight
                    + smoothCabin * (0.43f * trafficCabinRight);
            if (stereo) {
                float width = (0.011f * intakeBand
                        * finite(smoothRpm / 1400f, 0f, 1f)
                        + 0.005f * windFastLowPass * windLevel)
                        * (1f - 0.58f * smoothCabin);
                float crashLevel = crash * (1f - 0.16f * smoothCabin);
                destination[i * 2] = pcm((centered + crashLevel
                        * (1f - 0.62f * impactPan) + heardLeft + width
                        + rainfallLeft) * smoothVolume);
                destination[i * 2 + 1] = pcm((centered + crashLevel
                        * (1f + 0.62f * impactPan) + heardRight - width
                        + rainfallRight) * smoothVolume);
            } else {
                destination[i] = pcm((centered + crash * (1f - 0.16f * smoothCabin)
                        + (heardLeft + heardRight) * 0.5f)
                        * smoothVolume + (rainfallLeft + rainfallRight)
                        * 0.5f * smoothVolume);
            }
        }
    }

    /** Calculates 3-D attenuation, camera-relative panning, and approach pitch. */
    private void updateTrafficTargets(Frame state) {
        int count = Math.max(0, Math.min(MAX_TRAFFIC, state.trafficCount));
        trafficActiveCount = Math.max(trafficActiveCount, count);
        float listenerYaw = Float.isFinite(state.listenerYaw) ? state.listenerYaw : 0f;
        float rightX = (float) Math.cos(listenerYaw);
        float rightZ = (float) Math.sin(listenerYaw);
        float forwardX = (float) Math.sin(listenerYaw);
        float forwardZ = -(float) Math.cos(listenerYaw);
        float listenerSpeed = finite(state.listenerSpeedKmh / 3.6f, 0f, 90f);
        float listenerX = Float.isFinite(state.listenerX) ? state.listenerX : 0f;
        float listenerZ = Float.isFinite(state.listenerZ) ? state.listenerZ : 0f;
        for (int i = 0; i < trafficActiveCount; i++) {
            trafficTargetLeft[i] = trafficTargetRight[i] = 0f;
            if (i >= count) continue;
            float dx = state.trafficX[i] - listenerX;
            float dz = state.trafficZ[i] - listenerZ;
            if (!Float.isFinite(dx) || !Float.isFinite(dz)) continue;
            float distanceSquared = dx * dx + dz * dz;
            if (distanceSquared > 140f * 140f) continue;
            float distance = (float) Math.sqrt(Math.max(0.25f, distanceSquared));
            float bearingX = dx / distance;
            float bearingZ = dz / distance;
            float speedKmh = finite(Math.abs(state.trafficSpeedKmh[i]), 0f, 300f);
            float sourceYaw = Float.isFinite(state.trafficYaw[i])
                    ? state.trafficYaw[i] : 0f;
            float sourceSpeed = speedKmh / 3.6f;
            float sourceRadial = sourceSpeed * ((float) Math.sin(sourceYaw) * bearingX
                    - (float) Math.cos(sourceYaw) * bearingZ);
            float listenerRadial = listenerSpeed
                    * (forwardX * bearingX + forwardZ * bearingZ);
            float approachSpeed = listenerRadial - sourceRadial;
            float doppler = finite(343f / (343f - approachSpeed), 0.78f, 1.22f);
            int type = Math.max(SEDAN, Math.min(SPORT_COUPE, state.trafficType[i]));
            float estimatedRpm = 820f + speedKmh * (type == PICKUP ? 23f : 28f)
                    + (i % 5) * 65f;
            trafficTargetHz[i] = finite(estimatedRpm
                    / (type == PICKUP ? 15f : 20f) * doppler, 25f, 340f);
            if (trafficGainLeft[i] + trafficGainRight[i] < 0.00008f) {
                trafficHz[i] = trafficTargetHz[i];
            }
            trafficFundamentalWeight[i] = type == PICKUP ? 0.75f
                    : type == SPORT_COUPE ? 0.48f : 0.66f;
            trafficHarmonicWeight[i] = type == PICKUP ? 0.17f
                    : type == SPORT_COUPE ? 0.36f : 0.24f;
            trafficAirWeight[i] = 0.09f + 0.08f
                    * finite(trafficTargetHz[i] / 250f, 0f, 1f);
            float spread = distance / 9f;
            float attenuation = 1f / (1f + spread * spread);
            float speedLevel = 0.55f + 0.45f * finite(speedKmh / 130f, 0f, 1f);
            float gain = 0.22f * attenuation * speedLevel;
            float pan = finite((dx * rightX + dz * rightZ) / distance, -1f, 1f);
            trafficTargetLeft[i] = gain * (float) Math.sqrt(0.5f * (1f - pan));
            trafficTargetRight[i] = gain * (float) Math.sqrt(0.5f * (1f + pan));
        }
        while (trafficActiveCount > count) {
            int last = trafficActiveCount - 1;
            if (trafficGainLeft[last] + trafficGainRight[last] >= 0.00008f) break;
            trafficActiveCount--;
        }
    }

    private static short pcm(float sample) {
        // Soft saturation preserves crash transients without hitting the PCM rails.
        float limited = sample / (1f + 0.22f * Math.abs(sample));
        return (short) (finite(limited, -0.995f, 0.995f) * 32767f);
    }

    private static float wrapPhase(float phase) {
        return phase >= TWO_PI ? phase - TWO_PI : phase;
    }

    /** Interpolated sine for the two traffic harmonics, with no per-sample native trig calls. */
    private static float trafficSine(float positivePhase) {
        float position = positivePhase * TRAFFIC_SINE_SCALE;
        int whole = (int) position;
        int index = whole & (TRAFFIC_SINE_SIZE - 1);
        return TRAFFIC_SINE[index]
                + (TRAFFIC_SINE[index + 1] - TRAFFIC_SINE[index]) * (position - whole);
    }

    private static float[] makeTrafficSineTable() {
        float[] table = new float[TRAFFIC_SINE_SIZE + 1];
        for (int i = 0; i <= TRAFFIC_SINE_SIZE; i++) {
            table[i] = (float) Math.sin(i * TWO_PI / TRAFFIC_SINE_SIZE);
        }
        return table;
    }

    private static float unit(float value) {
        return finite(value, 0f, 1f);
    }

    private static float finite(float value, float minimum, float maximum) {
        if (Float.isNaN(value)) return minimum;
        return Math.max(minimum, Math.min(maximum, value));
    }
}
