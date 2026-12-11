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
    public static final int MAX_PEERS = RemotePlayer.MAX_REMOTE_PLAYERS;
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final int TRAFFIC_SINE_BITS = 11;
    private static final int TRAFFIC_SINE_SIZE = 1 << TRAFFIC_SINE_BITS;
    private static final float TRAFFIC_SINE_SCALE = TRAFFIC_SINE_SIZE / TWO_PI;
    private static final float[] TRAFFIC_SINE = makeTrafficSineTable();
    private static final int EXHAUST_PIPE_SIZE = 512;
    private static final int RAIN_DROP_VOICES = 8;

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
        public float kerbRumble;
        public float rainIntensity;
        public float roadWetness;
        public float volume = 0.8f;
        /** Independent multiplier for ambient/weather sound effects such as rain. */
        public float sfxVolume = 1f;
        public int turboLevel;
        public int vehicleType;
        public boolean cockpit;
        public boolean horn;
        public int gear = 1;
        public int impactType = IMPACT_METAL;
        public float impactStrength;
        /** Contact position in vehicle coordinates, from left -1 to right +1. */
        public float impactPan;
        /** One menu selection event for this render buffer. */
        public boolean uiClick;
        /** Mutes the world while a menu click is played after gameplay audio pauses. */
        public boolean uiOnly;
        /** True when host Web Audio renders the player's base engine from audio samples. */
        public boolean externalEngine;
        /** True when host Web Audio renders turbo spool & blow-off valve from samples. */
        public boolean externalTurbo;
        /** True when host Web Audio renders tire squeal & gravel skid from samples. */
        public boolean externalTires;
        public float listenerX, listenerZ, listenerYaw, listenerSpeedKmh;
        public int trafficCount;
        public final float[] trafficX = new float[MAX_TRAFFIC];
        public final float[] trafficZ = new float[MAX_TRAFFIC];
        public final float[] trafficYaw = new float[MAX_TRAFFIC];
        public final float[] trafficSpeedKmh = new float[MAX_TRAFFIC];
        public final int[] trafficType = new int[MAX_TRAFFIC];
        public int peerCount;
        public final float[] peerX = new float[MAX_PEERS];
        public final float[] peerZ = new float[MAX_PEERS];
        public final float[] peerYaw = new float[MAX_PEERS];
        public final float[] peerSpeedKmh = new float[MAX_PEERS];
        public final float[] peerRpm = new float[MAX_PEERS];
        public final float[] peerThrottle = new float[MAX_PEERS];
        public final float[] peerTurboSpool = new float[MAX_PEERS];
        public final float[] peerTireSlip = new float[MAX_PEERS];
        public final int[] peerType = new int[MAX_PEERS];
        public final int[] peerTurboLevel = new int[MAX_PEERS];
        public final boolean[] peerHorn = new boolean[MAX_PEERS];
        public final boolean[] peerEngineRunning = new boolean[MAX_PEERS];
    }

    private float enginePhase, crankPhase, turboPhase, turboBladePhase;
    private float secondTurboPhase, blowOffPhase, blowOffChordPhase;
    private float gearWhinePhase, shiftClunkPhase;
    private float squealPhase, grainPhase, impactPhase, metalPhaseA, metalPhaseB;
    private float glassPhaseA, glassPhaseB;
    private float impactPitch = 1f, crushEnvelope, crushBurst;
    private int crushCountdown;
    private float uiClickPhase, uiClickHighPhase, uiClickEnvelope, uiClickHighEnvelope, uiClickAttack;
    private float bankPhase, resonancePhase, intakeThroatPhase;
    private float smoothRpm = 900f, smoothSpeed, smoothThrottle, smoothHandbrake;
    private float smoothBrake, smoothTireSlip, smoothCabin;
    private float smoothSpool, smoothOffroad, smoothKerb, smoothVolume = 0.8f, smoothSfxVolume = 1f;
    private float kerbPhase;
    private float smoothExternalEngine, smoothExternalTurbo, smoothExternalTires;
    private float smoothRain, smoothWetRoad;
    private float exhaustLowPass, intakeFastLowPass, intakeSlowLowPass;
    private float exhaustMidPass, exhaustImpulseLowPass, intakeThroatLowPass;
    private float engineRoarLowPass;
    private float exhaustPipeDamping;
    private final float[] exhaustPipe = new float[EXHAUST_PIPE_SIZE];
    private int exhaustPipeCursor;
    private float tireLowPass, gravelLowPass, windFastLowPass, windSlowLowPass;
    private float rainPink0L, rainPink1L, rainPink2L;
    private float rainPink0R, rainPink1R, rainPink2R;
    private float rainWashLp1L, rainWashLp2L, rainWashLp1R, rainWashLp2R;
    private float rainBodyLp1, rainBodyLp2, rainBodyDc;
    private float rainMidLpL, rainMidLpR;
    private float rainCabinLp1L, rainCabinLp2L, rainCabinLp1R, rainCabinLp2R;
    private float rainSwellPhaseA, rainSwellPhaseB;
    private float rainSwellPhaseC, rainSwellPhaseD;
    private final float[] rainDropX = new float[RAIN_DROP_VOICES];
    private final float[] rainDropY = new float[RAIN_DROP_VOICES];
    private final float[] rainDropOmega = new float[RAIN_DROP_VOICES];
    private final float[] rainDropChirp = new float[RAIN_DROP_VOICES];
    private final float[] rainDropDamp = new float[RAIN_DROP_VOICES];
    private final float[] rainDropSplash = new float[RAIN_DROP_VOICES];
    private final float[] rainDropSplashDecay = new float[RAIN_DROP_VOICES];
    private final float[] rainDropPanL = new float[RAIN_DROP_VOICES];
    private final float[] rainDropPanR = new float[RAIN_DROP_VOICES];
    private final float[] rainDropCabinWeight = new float[RAIN_DROP_VOICES];
    private final float[] rainDropOutsideWeight = new float[RAIN_DROP_VOICES];
    private int rainDropNextVoice;
    private int rainDropCountdown;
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
    private int rainDropRng = 0x3a91c6e5;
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
    private float hornPhaseA, hornPhaseB, smoothHorn;
    private final float[] peerPhase = new float[MAX_PEERS];
    private final float[] peerTurboPhase = new float[MAX_PEERS];
    private final float[] peerHornPhaseA = new float[MAX_PEERS];
    private final float[] peerHornPhaseB = new float[MAX_PEERS];
    private final float[] peerSquealPhase = new float[MAX_PEERS];
    private final float[] peerHz = new float[MAX_PEERS];
    private final float[] peerTargetHz = new float[MAX_PEERS];
    private final float[] peerDoppler = new float[MAX_PEERS];
    private final float[] peerGainLeft = new float[MAX_PEERS];
    private final float[] peerGainRight = new float[MAX_PEERS];
    private final float[] peerTargetLeft = new float[MAX_PEERS];
    private final float[] peerTargetRight = new float[MAX_PEERS];
    private final float[] peerHornGainLeft = new float[MAX_PEERS];
    private final float[] peerHornGainRight = new float[MAX_PEERS];
    private final float[] peerHornTargetLeft = new float[MAX_PEERS];
    private final float[] peerHornTargetRight = new float[MAX_PEERS];
    private final float[] peerHornFreqA = new float[MAX_PEERS];
    private final float[] peerHornFreqB = new float[MAX_PEERS];
    private final float[] peerFundW = new float[MAX_PEERS];
    private final float[] peerHarmW = new float[MAX_PEERS];
    private final float[] peerLoadW = new float[MAX_PEERS];
    private final float[] peerTurboTarget = new float[MAX_PEERS];
    private final float[] peerTurboSmooth = new float[MAX_PEERS];
    private final float[] peerBlowOffEnv = new float[MAX_PEERS];
    private final float[] peerPrevThrottle = new float[MAX_PEERS];
    private final float[] peerTireTarget = new float[MAX_PEERS];
    private final float[] peerTireSmooth = new float[MAX_PEERS];
    private final int[] peerNoiseState = new int[MAX_PEERS];
    private float peerCabinLeft, peerCabinRight;
    private float peerBusEnvLeft, peerBusEnvRight;
    private int peerActiveCount;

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
        for (int i = 0; i < MAX_PEERS; i++) {
            seed += 0x9e3779b9;
            int mixed = seed ^ (seed >>> 16);
            mixed *= 0x7feb352d;
            mixed ^= mixed >>> 15;
            mixed *= 0x846ca68b;
            mixed ^= mixed >>> 16;
            peerNoiseState[i] = mixed == 0 ? 0x3b71a95d : mixed;
            peerDoppler[i] = 1f;
            peerHornFreqA[i] = 392f;
            peerHornFreqB[i] = 494f;
        }
    }

    /** Clears one-shot sounds after an app pause without resetting engine pitch. */
    public void clearTransients() {
        blowOffEnvelope = shiftEnvelope = shiftClunkEnvelope = 0f;
        overrunEnvelope = backfireEnvelope = 0f;
        thudEnvelope = crackEnvelope = 0f;
        metalEnvelope = glassEnvelope = 0f;
        crushEnvelope = crushBurst = uiClickEnvelope = uiClickHighEnvelope = uiClickAttack = 0f;
        contactEnvelope = rattleEnvelope = rattleBurst = 0f;
        panelDisplacement = panelVelocity = intakeSurgeEnvelope = 0f;
        crushCountdown = rattleCountdown = 0;
        rainPink0L = rainPink1L = rainPink2L = 0f;
        rainPink0R = rainPink1R = rainPink2R = 0f;
        rainWashLp1L = rainWashLp2L = rainWashLp1R = rainWashLp2R = 0f;
        rainBodyLp1 = rainBodyLp2 = rainBodyDc = 0f;
        rainMidLpL = rainMidLpR = 0f;
        rainCabinLp1L = rainCabinLp2L = rainCabinLp1R = rainCabinLp2R = 0f;
        rainDropCountdown = 0;
        for (int i = 0; i < RAIN_DROP_VOICES; i++) {
            rainDropX[i] = rainDropY[i] = rainDropSplash[i] = 0f;
        }
        trafficCabinLeft = trafficCabinRight = 0f;
        trafficBusEnvelopeLeft = trafficBusEnvelopeRight = 0f;
        for (int i = 0; i < trafficActiveCount; i++) {
            trafficGainLeft[i] = trafficGainRight[i] = 0f;
            trafficTargetLeft[i] = trafficTargetRight[i] = 0f;
        }
        trafficActiveCount = 0;
        smoothHorn = 0f;
        peerCabinLeft = peerCabinRight = 0f;
        peerBusEnvLeft = peerBusEnvRight = 0f;
        for (int i = 0; i < MAX_PEERS; i++) {
            peerGainLeft[i] = peerGainRight[i] = 0f;
            peerTargetLeft[i] = peerTargetRight[i] = 0f;
            peerHornGainLeft[i] = peerHornGainRight[i] = 0f;
            peerHornTargetLeft[i] = peerHornTargetRight[i] = 0f;
            peerTurboTarget[i] = peerTurboSmooth[i] = peerBlowOffEnv[i] = 0f;
            peerTireTarget[i] = peerTireSmooth[i] = 0f;
        }
        peerActiveCount = 0;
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
        float requestedSfxVolume = unit(state.sfxVolume);
        int requestedTurboLevel = Math.max(0, Math.min(5, state.turboLevel));
        float requestedSpool = requestedTurboLevel > 0 ? unit(state.turboSpool) : 0f;
        float requestedOffroad = unit(state.offroad);
        float requestedKerb = unit(state.kerbRumble);
        float requestedRain = unit(state.rainIntensity);
        float requestedWetRoad = unit(state.roadWetness);
        int requestedGear = state.gear;
        int requestedVehicle = Math.max(SEDAN, Math.min(SPORT_COUPE, state.vehicleType));
        if (requestedTurboLevel == 0) blowOffEnvelope = 0f;
        float requestedCabin = state.cockpit ? 1f : 0f;
        float requestedExternalEngine = state.externalEngine ? 1f : 0f;
        float requestedExternalTurbo = state.externalTurbo ? 1f : 0f;
        float requestedExternalTires = state.externalTires ? 1f : 0f;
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
            uiClickHighEnvelope = 1f;
            uiClickAttack = 0f;
            uiClickPhase = 0f;
            uiClickHighPhase = 0f;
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
            boolean downshift = requestedGear < lastGear;
            shiftEnvelope = downshift ? 0.25f : 0.6f;
            shiftClunkEnvelope = downshift ? 0.85f : 0.75f;
            if (!downshift && requestedTurboLevel > 0) {
                blowOffEnvelope = Math.max(blowOffEnvelope, 0.42f * smoothSpool);
            }
            if (downshift && Math.max(smoothRpm, requestedRpm) > 2200f) {
                overrunEnvelope = Math.max(overrunEnvelope, 0.68f);
            }
            shiftCooldown = 0.26f;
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
        updatePeerTargets(state);
        float requestedHorn = state.horn ? 1f : 0f;
        float hornFreqA = requestedVehicle == PICKUP ? 311f
                : requestedVehicle == SPORT_COUPE ? 440f : 392f;
        float hornFreqB = requestedVehicle == PICKUP ? 392f
                : requestedVehicle == SPORT_COUPE ? 554.37f : 493.88f;

        for (int i = 0; i < frames; i++) {
            smoothRpm += (requestedRpm - smoothRpm) * 0.00085f;
            smoothSpeed += (requestedSpeed - smoothSpeed) * 0.0007f;
            smoothThrottle += (requestedThrottle - smoothThrottle) * 0.0015f;
            smoothHandbrake += (requestedBrake - smoothHandbrake) * 0.0007f;
            smoothBrake += (requestedFootBrake - smoothBrake) * 0.0009f;
            smoothTireSlip += (requestedTireSlip - smoothTireSlip) * 0.0011f;
            smoothSpool += (requestedSpool - smoothSpool) * 0.00015f;
            smoothOffroad += (requestedOffroad - smoothOffroad) * 0.00012f;
            smoothKerb += (requestedKerb - smoothKerb) * 0.0022f;
            smoothRain += (requestedRain - smoothRain) * 0.0003f;
            smoothWetRoad += (requestedWetRoad - smoothWetRoad) * 0.00016f;
            smoothVolume += (requestedVolume - smoothVolume) * 0.001f;
            smoothSfxVolume += (requestedSfxVolume - smoothSfxVolume) * 0.001f;
            smoothCabin += (requestedCabin - smoothCabin) * 0.00055f;
            smoothExternalEngine += (requestedExternalEngine - smoothExternalEngine) * 0.0015f;
            smoothExternalTurbo += (requestedExternalTurbo - smoothExternalTurbo) * 0.0015f;
            smoothExternalTires += (requestedExternalTires - smoothExternalTires) * 0.0015f;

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
            float rpmEnvelope = finite((smoothRpm - 60f) / 200f, 0f, 1f);
            float highRev = finite((smoothRpm - 3000f) / 3800f, 0f, 1f);
            float highRevCurve = highRev * highRev;
            intakeFastLowPass += (noise - intakeFastLowPass) * 0.31f;
            intakeSlowLowPass += (noise - intakeSlowLowPass) * 0.045f;
            float intakeBand = intakeFastLowPass - intakeSlowLowPass;
            engineRoarLowPass += (intakeBand - engineRoarLowPass) * 0.14f;
            if (rpmEnvelope > 0f) {
                float first = (float) Math.sin(enginePhase);
                float second = (float) Math.sin(enginePhase * 2f - 0.43f);
                float third = (float) Math.sin(enginePhase * 3f + 0.37f);
                float fourth = (float) Math.sin(enginePhase * 4f - 0.61f);
                float crankOrder = (float) Math.sin(crankPhase + 0.8f);
                float load = smoothThrottle * (0.65f
                        + 0.35f * (requestedTurboLevel > 0 ? smoothSpool : 0f));
                float pulse = requestedVehicle == PICKUP
                        ? 0.84f + 0.16f * (float) Math.sin(crankPhase - 0.65f)
                        : requestedVehicle == SPORT_COUPE
                        ? 0.94f + 0.06f * (float) Math.sin(bankPhase) : 1f;
                float bankBeat = requestedVehicle == SPORT_COUPE
                        ? 0.09f * (float) Math.sin(bankPhase + 0.77f) : 0f;
                // Above 3000 RPM, gently ease back the pure fundamental sine and add
                // natural 4th-order richness + slight asymmetric exhaust grit so high
                // revs sound mechanical and throaty rather than like a pure organ tone.
                float firingWave = (firstWeight * (1f - 0.18f * highRev)) * first
                        + secondWeight * second
                        + (thirdWeight + 0.055f * load) * third
                        + highRev * (0.045f + 0.075f * load) * fourth
                        + crankWeight * (1f - 0.25f * highRevCurve) * crankOrder
                        + bankBeat;
                firingWave += 0.075f * highRev * load
                        * (firingWave * firingWave - 0.16f);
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
                        * (1f - 0.55f * highRevCurve)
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
                // Firing-modulated combustion & induction roar emerges at high revs.
                float inductionRoar = engineRoarLowPass * highRev
                        * (0.048f + 0.105f * load)
                        * (0.76f + 0.24f * first)
                        * (requestedVehicle == SPORT_COUPE ? 1.12f
                        : requestedVehicle == PICKUP ? 0.90f : 1.0f);
                motor += inductionRoar;
                motor *= rpmEnvelope;
                pipeInput = (0.82f * exhaust + 0.18f * firingImpulse
                        + 0.35f * inductionRoar) * rpmEnvelope;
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

            motor += intakeSurgeEnvelope * (0.055f * intakeBand
                    + 0.008f * exhaustImpulseLowPass) * rpmEnvelope;
            intakeSurgeEnvelope *= 0.99955f;
            intakeThroatPhase = wrapPhase(intakeThroatPhase + TWO_PI
                    * (firingHz * 1.96f) / SAMPLE_RATE);
            float intakeThroat = (float) Math.sin(intakeThroatPhase)
                    * (0.018f + 0.027f * smoothThrottle)
                    * (1f - 0.55f * highRevCurve)
                    * (requestedVehicle == SPORT_COUPE ? 1f : 0.43f)
                    * rpmEnvelope;
            intakeThroatLowPass += (intakeThroat - intakeThroatLowPass) * 0.19f;
            motor += intakeThroatLowPass * (0.14f + 0.86f * smoothThrottle);
            float turboMatch = 1f + 0.25f * smoothExternalEngine;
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
                    pairedCompressor = 0.019f * (float) Math.sin(secondTurboPhase);
                }
                turbo = compressor * turboMatch * (0.030f * whistle + pairedCompressor
                        + 0.012f * blade + 0.072f * intakeBand);
            }
            float blowOff = 0f;
            if (blowOffEnvelope > 0.001f) {
                float blowOffPitch = 940f + 880f * blowOffEnvelope;
                blowOffPhase = wrapPhase(blowOffPhase + TWO_PI
                        * blowOffPitch / SAMPLE_RATE);
                blowOffChordPhase = wrapPhase(blowOffChordPhase + TWO_PI
                        * (blowOffPitch * 1.62f) / SAMPLE_RATE);
                blowOff = blowOffEnvelope * turboMatch * (0.165f * intakeBand
                        + 0.044f * (float) Math.sin(blowOffPhase)
                        + 0.018f * (float) Math.sin(blowOffChordPhase));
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
                    * (1f - 0.38f * highRevCurve)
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

            float tireScale = 1f - smoothExternalTires;
            float rolling = finite(smoothSpeed / 110f, 0f, 1.35f);
            float skid = finite((smoothSpeed - 5f) / 45f, 0f, 1f)
                    * Math.max(smoothTireSlip, 0.6f * smoothHandbrake)
                    * (1f - 0.72f * smoothOffroad);
            tireLowPass += (noise - tireLowPass) * 0.08f;
            float rollingNoise = 0.014f * rolling * tireLowPass
                    + (0.010f * rolling * tireScale) * (noise - tireLowPass * 0.6f);
            float skidSound = 0.103f * skid * (noise - tireLowPass * 0.6f);
            if (skid > 0.001f) {
                squealPhase = wrapPhase(squealPhase
                        + TWO_PI * (580f + 4f * smoothSpeed) / SAMPLE_RATE);
                skidSound += 0.058f * skid * (float) Math.sin(squealPhase);
            }
            float tires = rollingNoise + skidSound * tireScale;
            // Brakes contribute a quieter disc hiss before the tires break loose.
            tires += 0.012f * smoothBrake * rolling * (noise - tireLowPass) * (0.35f + 0.65f * tireScale);
            if (smoothOffroad > 0.001f && rolling > 0.001f) {
                gravelLowPass += (noise - gravelLowPass) * 0.022f;
                grainPhase = wrapPhase(grainPhase + TWO_PI
                        * (16f + 0.82f * smoothSpeed) / SAMPLE_RATE);
                float grain = Math.max(0f, (float) Math.sin(grainPhase));
                tires += smoothOffroad * rolling * tireScale
                        * (0.052f * gravelLowPass + 0.035f * noise * grain);
            }
            if (smoothKerb > 0.002f && rolling > 0.001f) {
                float speedMps = Math.max(2f, smoothSpeed / 3.6f);
                float kerbHz = Math.max(4f, Math.min(65f, speedMps / 1.55f));
                kerbPhase = wrapPhase(kerbPhase + TWO_PI * kerbHz / SAMPLE_RATE);
                float thump = (float) Math.sin(kerbPhase)
                        + 0.45f * (float) Math.sin(kerbPhase * 2f)
                        + 0.22f * (float) Math.sin(kerbPhase * 3f);
                tires += smoothKerb * rolling * (0.095f * thump + 0.025f * tireLowPass);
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

            // Multi-layer realistic rainfall:
            // 1. Stereo pink noise (Paul Kellet 3-pole filter) avoids the thin,
            //    tinny white-noise hiss of simple single-pole bandpass filters.
            // 2. Correlated warm low-mid bed (45-340 Hz) provides deep ambient
            //    downpour weight and space.
            // 3. 2-pole silky low-passed stereo wash with slow, organic gust
            //    swells creates natural drifting curtains of rain.
            // 4. Polyphonic droplet pool synthesizes varied car-roof thumps,
            //    windshield taps, and upward-chirping wet-pavement/puddle plops.
            float rainfallLeft = 0f;
            float rainfallRight = 0f;
            if (smoothRain > 0.0001f) {
                rainNoiseLeft ^= rainNoiseLeft << 13;
                rainNoiseLeft ^= rainNoiseLeft >>> 17;
                rainNoiseLeft ^= rainNoiseLeft << 5;
                rainNoiseRight ^= rainNoiseRight << 13;
                rainNoiseRight ^= rainNoiseRight >>> 17;
                rainNoiseRight ^= rainNoiseRight << 5;
                float wL = (rainNoiseLeft & 0xffff) * (1f / 32767.5f) - 1f;
                float wR = (rainNoiseRight & 0xffff) * (1f / 32767.5f) - 1f;

                // Paul Kellet economy 3-pole pinking filters (-3 dB/oct natural slope)
                rainPink0L = 0.99765f * rainPink0L + wL * 0.0990460f;
                rainPink1L = 0.96300f * rainPink1L + wL * 0.2965164f;
                rainPink2L = 0.57000f * rainPink2L + wL * 1.0526913f;
                float pinkL = (rainPink0L + rainPink1L + rainPink2L + wL * 0.1848f) * 0.22f;

                rainPink0R = 0.99765f * rainPink0R + wR * 0.0990460f;
                rainPink1R = 0.96300f * rainPink1R + wR * 0.2965164f;
                rainPink2R = 0.57000f * rainPink2R + wR * 1.0526913f;
                float pinkR = (rainPink0R + rainPink1R + rainPink2R + wR * 0.1848f) * 0.22f;

                // Slow incommensurate rain-curtain gusts (non-repeating stereo swells)
                rainSwellPhaseA = wrapPhase(rainSwellPhaseA + TWO_PI * 0.13f / SAMPLE_RATE);
                rainSwellPhaseB = wrapPhase(rainSwellPhaseB + TWO_PI * 0.29f / SAMPLE_RATE);
                rainSwellPhaseC = wrapPhase(rainSwellPhaseC + TWO_PI * 0.17f / SAMPLE_RATE);
                rainSwellPhaseD = wrapPhase(rainSwellPhaseD + TWO_PI * 0.34f / SAMPLE_RATE);
                float swellL = 1.0f + 0.12f * trafficSine(rainSwellPhaseA)
                        + 0.06f * trafficSine(rainSwellPhaseB);
                float swellR = 1.0f + 0.12f * trafficSine(rainSwellPhaseC + 1.4f)
                        + 0.06f * trafficSine(rainSwellPhaseD + 2.3f);

                // Layer 1: Warm, grounded low-mid downpour bed (110-480 Hz, partially correlated)
                float monoPink = 0.5f * (pinkL + pinkR);
                rainBodyLp1 += (monoPink - rainBodyLp1) * 0.068f;
                rainBodyLp2 += (rainBodyLp1 - rainBodyLp2) * 0.068f;
                rainBodyDc += (rainBodyLp2 - rainBodyDc) * 0.018f;
                float deepBed = (rainBodyLp2 - rainBodyDc) * (0.5f * (swellL + swellR));

                // Layer 2: Wide silky stereo shower wash (2-pole LP on pink noise: lush 300 Hz-5 kHz,
                // rolling off cleanly above 5 kHz with no harsh white-noise fizz)
                float washAlphaL = 0.34f + 0.18f * smoothRain + 0.04f * (swellL - 1f);
                float washAlphaR = 0.34f + 0.18f * smoothRain + 0.04f * (swellR - 1f);
                rainWashLp1L += (pinkL - rainWashLp1L) * washAlphaL;
                rainWashLp2L += (rainWashLp1L - rainWashLp2L) * washAlphaL;
                rainWashLp1R += (pinkR - rainWashLp1R) * washAlphaR;
                rainWashLp2R += (rainWashLp1R - rainWashLp2R) * washAlphaR;
                // Gentle low-cut (~170 Hz) keeps stereo wash wide and crisp without muddying lows
                rainMidLpL += (rainWashLp2L - rainMidLpL) * 0.025f;
                rainMidLpR += (rainWashLp2R - rainMidLpR) * 0.025f;
                float washBandL = rainWashLp2L - 0.82f * rainMidLpL;
                float washBandR = rainWashLp2R - 0.82f * rainMidLpR;
                float stereoWashL = washBandL * swellL;
                float stereoWashR = washBandR * swellR;

                // Cockpit muffled exterior storm (~560 Hz 2-pole low-pass through glass & shell)
                rainCabinLp1L += (stereoWashL - rainCabinLp1L) * 0.078f;
                rainCabinLp2L += (rainCabinLp1L - rainCabinLp2L) * 0.078f;
                rainCabinLp1R += (stereoWashR - rainCabinLp1R) * 0.078f;
                rainCabinLp2R += (rainCabinLp1R - rainCabinLp2R) * 0.078f;

                // Layer 3: Polyphonic natural droplets (roof thumps, windshield taps, puddle plops)
                if (--rainDropCountdown <= 0) {
                    rainDropRng ^= rainDropRng << 13;
                    rainDropRng ^= rainDropRng >>> 17;
                    rainDropRng ^= rainDropRng << 5;
                    int rA = rainDropRng;
                    rainDropRng ^= rainDropRng << 13;
                    rainDropRng ^= rainDropRng >>> 17;
                    rainDropRng ^= rainDropRng << 5;
                    int rB = rainDropRng;

                    int v = rainDropNextVoice;
                    rainDropNextVoice = (v + 1) & (RAIN_DROP_VOICES - 1);

                    float uSize = (rA & 0xffff) * (1f / 65535f);
                    float uPitch = ((rA >>> 16) & 0xffff) * (1f / 65535f);
                    float uPan = ((rB & 0xff) * (2f / 255f) - 1f) * 0.82f;
                    int kind = ((rB >>> 8) & 0xff) % 10;

                    // Power-law drop size: many gentle droplets, occasional heavier impacts
                    float size = 0.30f + 0.70f * uSize * uSize;
                    rainDropX[v] = 0f;
                    rainDropPanL[v] = 0.72f - 0.54f * uPan;
                    rainDropPanR[v] = 0.72f + 0.54f * uPan;

                    if (kind < 4) {
                        // Warm damped roof / hood panel thump (210-490 Hz)
                        float hz = 210f + 280f * uPitch;
                        rainDropOmega[v] = TWO_PI * hz / SAMPLE_RATE;
                        rainDropChirp[v] = 0.99985f;
                        rainDropDamp[v] = 0.9905f + 0.0040f * uSize;
                        rainDropY[v] = 0.165f * size;
                        rainDropSplash[v] = 0.30f * size;
                        rainDropSplashDecay[v] = 0.972f;
                        rainDropCabinWeight[v] = 1.0f;
                        rainDropOutsideWeight[v] = 0.28f;
                    } else if (kind < 7) {
                        // Crisp yet soft windshield / glass patter (560-1450 Hz)
                        float hz = 560f + 890f * uPitch;
                        rainDropOmega[v] = TWO_PI * hz / SAMPLE_RATE;
                        rainDropChirp[v] = 0.9995f;
                        rainDropDamp[v] = 0.984f + 0.0060f * uSize;
                        rainDropY[v] = 0.125f * size;
                        rainDropSplash[v] = 0.36f * size;
                        rainDropSplashDecay[v] = 0.966f;
                        rainDropCabinWeight[v] = 0.85f;
                        rainDropOutsideWeight[v] = 0.42f;
                    } else {
                        // Wet pavement / puddle droplet with subtle upward bubble chirp (720-2100 Hz)
                        float hz = 720f + 1380f * uPitch;
                        rainDropOmega[v] = TWO_PI * hz / SAMPLE_RATE;
                        rainDropChirp[v] = 1.00055f + 0.00060f * uPitch;
                        rainDropDamp[v] = 0.986f + 0.0055f * uSize;
                        rainDropY[v] = 0.095f * size;
                        rainDropSplash[v] = 0.48f * size;
                        rainDropSplashDecay[v] = 0.978f;
                        rainDropCabinWeight[v] = 0.12f;
                        rainDropOutsideWeight[v] = 0.82f;
                    }

                    // Irregular Poisson-like arrival rate scaled by rain intensity & vehicle speed
                    float speedFactor = 1f + 0.25f * finite(smoothSpeed / 120f, 0f, 1f);
                    float dropRate = (26f + 220f * smoothRain * (0.45f + 0.55f * smoothRain))
                            * speedFactor;
                    float uWaitA = ((rB >>> 16) & 0xff) * (1f / 255f);
                    float uWaitB = ((rB >>> 24) & 0xff) * (1f / 255f);
                    float jitter = 0.16f + 1.68f * (0.35f * uWaitA + 0.65f * uWaitA * uWaitB * 2f);
                    rainDropCountdown = Math.max(18, (int) ((SAMPLE_RATE / dropRate) * jitter));
                }

                float dropsOutL = 0f;
                float dropsOutR = 0f;
                float dropsCabinL = 0f;
                float dropsCabinR = 0f;
                // Band-limited wet splash texture (no harsh raw white noise)
                float splashNoiseL = washBandL;
                float splashNoiseR = washBandR;
                for (int v = 0; v < RAIN_DROP_VOICES; v++) {
                    float y = rainDropY[v];
                    float x = rainDropX[v];
                    float sp = rainDropSplash[v];
                    if (Math.abs(x) + Math.abs(y) + sp < 0.0004f) continue;

                    // Fast Gordon-Smith (Magic Circle) damped resonator with optional bubble chirp
                    float omega = rainDropOmega[v];
                    x += omega * y;
                    y -= omega * x;
                    float damp = rainDropDamp[v];
                    x *= damp;
                    y *= damp;
                    omega *= rainDropChirp[v];
                    if (omega > 0.52f) omega = 0.52f;
                    rainDropX[v] = x;
                    rainDropY[v] = y;
                    rainDropOmega[v] = omega;

                    float bodySig = x;
                    float spL = sp * splashNoiseL;
                    float spR = sp * splashNoiseR;
                    rainDropSplash[v] = sp * rainDropSplashDecay[v];

                    float sigL = (bodySig + spL) * rainDropPanL[v];
                    float sigR = (bodySig + spR) * rainDropPanR[v];
                    float outW = rainDropOutsideWeight[v];
                    float cabW = rainDropCabinWeight[v];
                    dropsOutL += sigL * outW;
                    dropsOutR += sigR * outW;
                    dropsCabinL += sigL * cabW;
                    dropsCabinR += sigR * cabW;
                }

                // Intensity curves: heavy rain develops deep roar; light drizzle stays delicate with clear drops
                float bodyCurve = smoothRain * (0.35f + 0.65f * smoothRain);
                float bedCurve = smoothRain * (0.45f + 0.55f * smoothRain);
                float dropCurve = smoothRain * (1.30f - 0.30f * smoothRain);

                float outsideLeft = bodyCurve * 0.21f * deepBed
                        + bedCurve * 0.275f * stereoWashL
                        + dropCurve * dropsOutL;
                float outsideRight = bodyCurve * 0.21f * deepBed
                        + bedCurve * 0.275f * stereoWashR
                        + dropCurve * dropsOutR;
                float insideLeft = (bodyCurve * 0.135f * deepBed
                        + bedCurve * 0.165f * rainCabinLp2L
                        + dropCurve * 0.86f * dropsCabinL);
                float insideRight = (bodyCurve * 0.135f * deepBed
                        + bedCurve * 0.165f * rainCabinLp2R
                        + dropCurve * 0.86f * dropsCabinR);

                rainfallLeft = smoothSfxVolume * ((1f - smoothCabin) * outsideLeft
                        + smoothCabin * insideLeft);
                rainfallRight = smoothSfxVolume * ((1f - smoothCabin) * outsideRight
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

            // Sleek, damped tactile UI micro-tick (warm wood/glass body + crisp crystalline ping,
            // zero harsh white-noise buzz). Plays even while world audio is paused for a menu.
            float interfaceClick = 0f;
            if (uiClickEnvelope > 0.0008f) {
                uiClickAttack = Math.min(1f, uiClickAttack + 0.038f);
                uiClickPhase = wrapPhase(uiClickPhase + TWO_PI
                        * (380f + 95f * uiClickEnvelope) / SAMPLE_RATE);
                uiClickHighPhase = wrapPhase(uiClickHighPhase + TWO_PI
                        * (1640f + 220f * uiClickHighEnvelope) / SAMPLE_RATE);
                float bodyTick = 0.135f * uiClickEnvelope * (float) Math.sin(uiClickPhase);
                float glassTick = 0.068f * uiClickHighEnvelope * (float) Math.sin(uiClickHighPhase);
                interfaceClick = uiClickAttack * (bodyTick + glassTick);
                uiClickEnvelope *= 0.9942f;
                uiClickHighEnvelope *= 0.9865f;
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

            // Local dual-tone vehicle horn (brassy diaphragm harmonics with crisp attack/release)
            smoothHorn += (requestedHorn - smoothHorn)
                    * (requestedHorn > smoothHorn ? 0.0045f : 0.0018f);
            float localHorn = 0f;
            if (smoothHorn > 0.001f) {
                hornPhaseA = wrapPhase(hornPhaseA + TWO_PI * hornFreqA / SAMPLE_RATE);
                hornPhaseB = wrapPhase(hornPhaseB + TWO_PI * hornFreqB / SAMPLE_RATE);
                float rawHorn = 0.56f * trafficSine(hornPhaseA)
                        + 0.44f * trafficSine(hornPhaseB)
                        + 0.24f * trafficSine(hornPhaseA * 2f)
                        + 0.18f * trafficSine(hornPhaseB * 2f)
                        + 0.14f * trafficSine(hornPhaseA * 3f + 0.2f)
                        + 0.10f * trafficSine(hornPhaseB * 3f + 0.5f);
                float saturated = rawHorn / (1f + 0.55f * Math.abs(rawHorn));
                localHorn = 0.30f * smoothHorn * saturated;
            }

            // Spatial 3D multiplayer peer voices: engine + turbo + blow-off + tire screech + horn
            float peerLeft = 0f;
            float peerRight = 0f;
            float peerHornLeft = 0f;
            float peerHornRight = 0f;
            for (int p = 0; p < peerActiveCount; p++) {
                peerGainLeft[p] += (peerTargetLeft[p] - peerGainLeft[p]) * 0.0018f;
                peerGainRight[p] += (peerTargetRight[p] - peerGainRight[p]) * 0.0018f;
                peerHornGainLeft[p] += (peerHornTargetLeft[p] - peerHornGainLeft[p]) * 0.0042f;
                peerHornGainRight[p] += (peerHornTargetRight[p] - peerHornGainRight[p]) * 0.0042f;
                float gEngine = peerGainLeft[p] + peerGainRight[p];
                float gHorn = peerHornGainLeft[p] + peerHornGainRight[p];
                if (gEngine < 0.00006f && gHorn < 0.00006f) continue;

                float sig = 0f;
                if (gEngine >= 0.00006f) {
                    peerHz[p] += (peerTargetHz[p] - peerHz[p]) * 0.0015f;
                    peerPhase[p] = wrapPhase(peerPhase[p] + TWO_PI * peerHz[p] / SAMPLE_RATE);
                    float p1 = trafficSine(peerPhase[p]);
                    float p2 = trafficSine(peerPhase[p] * 2f + 0.35f);
                    float p3 = trafficSine(peerPhase[p] * 3f + 0.72f);
                    float load = peerLoadW[p];
                    float pEngine = (peerFundW[p] * p1 + peerHarmW[p] * p2
                            + (0.14f + 0.18f * load) * p3) * (0.62f + 0.58f * load);
                    sig += pEngine;

                    // Peer turbo whine & throttle-lift blow-off flutter
                    peerTurboSmooth[p] += (peerTurboTarget[p] - peerTurboSmooth[p]) * 0.0012f;
                    if (peerTurboSmooth[p] > 0.01f || peerBlowOffEnv[p] > 0.005f) {
                        float turboHz = (1450f + 2450f * peerTurboSmooth[p]) * peerDoppler[p];
                        peerTurboPhase[p] = wrapPhase(peerTurboPhase[p] + TWO_PI * turboHz / SAMPLE_RATE);
                        sig += 0.24f * peerTurboSmooth[p] * trafficSine(peerTurboPhase[p]);
                        if (peerBlowOffEnv[p] > 0.005f) {
                            int ns = peerNoiseState[p];
                            ns ^= ns << 13; ns ^= ns >>> 17; ns ^= ns << 5;
                            peerNoiseState[p] = ns;
                            float pn = (ns & 0xffff) * (1f / 32767.5f) - 1f;
                            float flutter = 0.55f + 0.45f * trafficSine(peerTurboPhase[p] * 0.014f);
                            sig += 0.34f * peerBlowOffEnv[p] * flutter * pn;
                            peerBlowOffEnv[p] *= 0.99945f;
                        }
                    }

                    // Peer tire screech (drifting / lockup / burnouts)
                    peerTireSmooth[p] += (peerTireTarget[p] - peerTireSmooth[p]) * 0.0015f;
                    if (peerTireSmooth[p] > 0.01f) {
                        int ns = peerNoiseState[p];
                        ns ^= ns << 13; ns ^= ns >>> 17; ns ^= ns << 5;
                        peerNoiseState[p] = ns;
                        float pn = (ns & 0xffff) * (1f / 32767.5f) - 1f;
                        float screechHz = (760f + 340f * peerTireSmooth[p]) * peerDoppler[p];
                        peerSquealPhase[p] = wrapPhase(peerSquealPhase[p] + TWO_PI * screechHz / SAMPLE_RATE);
                        float sq = 0.56f * trafficSine(peerSquealPhase[p])
                                + 0.32f * trafficSine(peerSquealPhase[p] * 1.49f)
                                + 0.28f * pn;
                        sig += 0.62f * peerTireSmooth[p] * sq;
                    }
                    peerLeft += peerGainLeft[p] * sig;
                    peerRight += peerGainRight[p] * sig;
                }

                // Spatial 3D dual-tone peer horn
                if (gHorn >= 0.00006f) {
                    peerHornPhaseA[p] = wrapPhase(peerHornPhaseA[p]
                            + TWO_PI * peerHornFreqA[p] * peerDoppler[p] / SAMPLE_RATE);
                    peerHornPhaseB[p] = wrapPhase(peerHornPhaseB[p]
                            + TWO_PI * peerHornFreqB[p] * peerDoppler[p] / SAMPLE_RATE);
                    float hRaw = 0.56f * trafficSine(peerHornPhaseA[p])
                            + 0.44f * trafficSine(peerHornPhaseB[p])
                            + 0.22f * trafficSine(peerHornPhaseA[p] * 2f)
                            + 0.16f * trafficSine(peerHornPhaseB[p] * 2f)
                            + 0.12f * trafficSine(peerHornPhaseA[p] * 3f);
                    float hSat = hRaw / (1f + 0.52f * Math.abs(hRaw));
                    peerHornLeft += peerHornGainLeft[p] * hSat;
                    peerHornRight += peerHornGainRight[p] * hSat;
                }
            }
            float peerLvlL = Math.abs(peerLeft);
            float peerLvlR = Math.abs(peerRight);
            peerBusEnvLeft += (peerLvlL - peerBusEnvLeft) * (peerLvlL > peerBusEnvLeft ? 0.012f : 0.0007f);
            peerBusEnvRight += (peerLvlR - peerBusEnvRight) * (peerLvlR > peerBusEnvRight ? 0.012f : 0.0007f);
            peerLeft /= 1f + 1.35f * peerBusEnvLeft;
            peerRight /= 1f + 1.35f * peerBusEnvRight;

            float engineMixScale = 1f - smoothExternalEngine;
            float turboMixScale = 1f - smoothExternalTurbo;
            trafficLeft *= engineMixScale;
            trafficRight *= engineMixScale;
            peerLeft = peerLeft * engineMixScale + peerHornLeft;
            peerRight = peerRight * engineMixScale + peerHornRight;
            float playerMotor = motor * engineMixScale;
            float activeTurbo = turbo * turboMixScale;
            float activeBlowOff = blowOff * turboMixScale;
            float activeBackfire = backfire * engineMixScale;
            float exterior = playerMotor + gearWhine * engineMixScale + activeTurbo + activeBlowOff
                    + shiftPop + activeBackfire + tires + wind + localHorn;
            cabinLowPass += (exterior - cabinLowPass) * (0.062f + 0.022f * highRevCurve);
            float interior = 0.82f * cabinLowPass + 0.14f * playerMotor
                    + 0.44f * activeTurbo + 0.50f * activeBlowOff + 0.28f * activeBackfire
                    + 0.34f * localHorn;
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
            peerCabinLeft += (peerLeft - peerCabinLeft) * 0.065f;
            peerCabinRight += (peerRight - peerCabinRight) * 0.065f;
            float heardLeft = (1f - smoothCabin) * (trafficLeft + peerLeft)
                    + smoothCabin * (0.43f * trafficCabinLeft + 0.56f * peerCabinLeft);
            float heardRight = (1f - smoothCabin) * (trafficRight + peerRight)
                    + smoothCabin * (0.43f * trafficCabinRight + 0.56f * peerCabinRight);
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

    /** Calculates 3D attenuation, stereo panning, Doppler, turbo, tire screech, and horn for multiplayer peers. */
    private void updatePeerTargets(Frame state) {
        int count = Math.max(0, Math.min(MAX_PEERS, state.peerCount));
        peerActiveCount = Math.max(peerActiveCount, count);
        float listenerYaw = Float.isFinite(state.listenerYaw) ? state.listenerYaw : 0f;
        float rightX = (float) Math.cos(listenerYaw);
        float rightZ = (float) Math.sin(listenerYaw);
        float forwardX = (float) Math.sin(listenerYaw);
        float forwardZ = -(float) Math.cos(listenerYaw);
        float listenerSpeed = finite(state.listenerSpeedKmh / 3.6f, 0f, 95f);
        float listenerX = Float.isFinite(state.listenerX) ? state.listenerX : 0f;
        float listenerZ = Float.isFinite(state.listenerZ) ? state.listenerZ : 0f;
        for (int i = 0; i < peerActiveCount; i++) {
            peerTargetLeft[i] = peerTargetRight[i] = 0f;
            peerHornTargetLeft[i] = peerHornTargetRight[i] = 0f;
            peerTurboTarget[i] = 0f;
            peerTireTarget[i] = 0f;
            if (i >= count) continue;
            float dx = state.peerX[i] - listenerX;
            float dz = state.peerZ[i] - listenerZ;
            if (!Float.isFinite(dx) || !Float.isFinite(dz)) continue;
            float distSq = dx * dx + dz * dz;
            if (distSq > 175f * 175f) continue;
            float dist = (float) Math.sqrt(Math.max(0.35f, distSq));
            float bearingX = dx / dist;
            float bearingZ = dz / dist;
            float speedKmh = finite(Math.abs(state.peerSpeedKmh[i]), 0f, 340f);
            float sourceYaw = Float.isFinite(state.peerYaw[i]) ? state.peerYaw[i] : 0f;
            float sourceSpeed = speedKmh / 3.6f;
            float sourceRadial = sourceSpeed * ((float) Math.sin(sourceYaw) * bearingX
                    - (float) Math.cos(sourceYaw) * bearingZ);
            float listenerRadial = listenerSpeed * (forwardX * bearingX + forwardZ * bearingZ);
            float approach = listenerRadial - sourceRadial;
            float doppler = finite(343f / (343f - approach), 0.76f, 1.24f);
            peerDoppler[i] = doppler;

            int type = Math.max(SEDAN, Math.min(SPORT_COUPE, state.peerType[i]));
            float rpm = finite(state.peerRpm[i], 0f, 8500f);
            float thr = unit(state.peerThrottle[i]);
            boolean running = state.peerEngineRunning[i] && rpm > 220f;
            float div = type == PICKUP ? 15f : 20f;
            peerTargetHz[i] = finite(Math.max(20f, rpm / div) * doppler, 20f, 440f);
            if (peerGainLeft[i] + peerGainRight[i] < 0.00008f) {
                peerHz[i] = peerTargetHz[i];
            }
            peerFundW[i] = type == PICKUP ? 0.74f : type == SPORT_COUPE ? 0.44f : 0.62f;
            peerHarmW[i] = type == PICKUP ? 0.22f : type == SPORT_COUPE ? 0.40f : 0.28f;
            peerLoadW[i] = thr;

            int turboLvl = Math.max(0, Math.min(5, state.peerTurboLevel[i]));
            float spool = turboLvl > 0 ? unit(state.peerTurboSpool[i]) : 0f;
            peerTurboTarget[i] = running && turboLvl > 0
                    ? spool * (0.45f + 0.11f * turboLvl) : 0f;
            if (running && turboLvl > 0 && spool > 0.25f
                    && peerPrevThrottle[i] - thr > 0.28f
                    && peerBlowOffEnv[i] < 0.18f) {
                peerBlowOffEnv[i] = spool * (0.55f + 0.09f * turboLvl);
            }
            peerPrevThrottle[i] = thr;

            float slip = unit(state.peerTireSlip[i]);
            peerTireTarget[i] = slip > 0.22f && speedKmh > 6f
                    ? finite((slip - 0.22f) / 0.78f, 0f, 1f) : 0f;

            float pan = finite((dx * rightX + dz * rightZ) / dist, -1f, 1f);
            float panL = (float) Math.sqrt(0.5f * (1f - pan));
            float panR = (float) Math.sqrt(0.5f * (1f + pan));

            float spread = dist / 11f;
            float atten = 1f / (1f + spread * spread);
            float rpmBoost = 0.55f + 0.45f * finite(rpm / 6200f, 0f, 1f);
            float activeGain = (running ? 0.34f * rpmBoost : (peerTireTarget[i] > 0.01f ? 0.26f : 0f)) * atten;
            peerTargetLeft[i] = activeGain * panL;
            peerTargetRight[i] = activeGain * panR;

            peerHornFreqA[i] = type == PICKUP ? 311f : type == SPORT_COUPE ? 440f : 392f;
            peerHornFreqB[i] = type == PICKUP ? 392f : type == SPORT_COUPE ? 554.37f : 493.88f;
            if (state.peerHorn[i]) {
                float hSpread = dist / 18f;
                float hGain = 0.42f / (1f + hSpread * hSpread);
                peerHornTargetLeft[i] = hGain * panL;
                peerHornTargetRight[i] = hGain * panR;
            }
        }
        while (peerActiveCount > count) {
            int last = peerActiveCount - 1;
            if (peerGainLeft[last] + peerGainRight[last] >= 0.00006f
                    || peerHornGainLeft[last] + peerHornGainRight[last] >= 0.00006f) {
                break;
            }
            peerActiveCount--;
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
