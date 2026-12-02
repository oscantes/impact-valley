package com.impactvalley.mobile;

import java.util.Arrays;

/** Objective PCM checks for the pure Java engine used by the APK and WAV preview. */
public final class VehicleSoundSynthTest {
    private static final int BLOCK = 512;
    private static final int WARM_BLOCKS = 28;

    public static void main(String[] args) {
        distinctPowertrains();
        loadChangesExhaustCharacter();
        cockpitReducesHighFrequencyEnergy();
        turboRequiresInstalledUpgrade();
        turboBladeKeepsItsOwnPitch();
        tireSlipAndBrakingRespond();
        rainShelterAndWetPavementRespond();
        collisionMaterialsScaleAndDecay();
        collisionPositionMovesAcrossStereo();
        menuClickWorksWithWorldPaused();
        gearChangeIsAudible();
        trafficPassByPansAndFades();
        highestTrafficSlotsAreAudible();
        denseTrafficPreservesPlayerEngine();
        stereoStressDoesNotClip();
        deterministicAndUnclipped();
        externalEngineMutesProceduralMotorOnly();
        localHornSoundsAndSpatialPeersPan();
        System.out.println("Vehicle sound synth tests passed.");
    }

    private static void distinctPowertrains() {
        short[] sedan = sustainedEngine(VehicleSoundSynth.SEDAN, false);
        short[] pickup = sustainedEngine(VehicleSoundSynth.PICKUP, false);
        short[] coupe = sustainedEngine(VehicleSoundSynth.SPORT_COUPE, false);
        double sedanPickup = normalizedDifference(sedan, pickup);
        double pickupCoupe = normalizedDifference(pickup, coupe);
        double sedanCoupe = normalizedDifference(sedan, coupe);
        check(sedanPickup > 0.22, "pickup needs a distinct powertrain: " + sedanPickup);
        check(pickupCoupe > 0.22, "coupe needs a distinct powertrain: " + pickupCoupe);
        check(sedanCoupe > 0.12, "six cylinder bodies need distinct timbres: " + sedanCoupe);
        for (short[] samples : new short[][] {sedan, pickup, coupe}) {
            check(rms(samples) > 700, "engine sound should be audible");
        }
    }

    private static void cockpitReducesHighFrequencyEnergy() {
        short[] exterior = sustainedEngine(VehicleSoundSynth.SPORT_COUPE, false);
        short[] cockpit = sustainedEngine(VehicleSoundSynth.SPORT_COUPE, true);
        double outside = highFrequencyEnergy(exterior);
        double inside = highFrequencyEnergy(cockpit);
        check(inside < outside * 0.67,
                "cockpit should attenuate upper harmonics: " + inside + "/" + outside);
        check(rms(cockpit) > 400, "cockpit engine should stay audible");
    }

    private static void loadChangesExhaustCharacter() {
        VehicleSoundSynth.Frame cruising = drivingFrame();
        cruising.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        cruising.rpm = 4300f;
        cruising.speedKmh = 0f;
        cruising.throttle = 0.12f;
        VehicleSoundSynth.Frame loaded = drivingFrame();
        loaded.vehicleType = cruising.vehicleType;
        loaded.rpm = cruising.rpm;
        loaded.speedKmh = cruising.speedKmh;
        loaded.throttle = 0.95f;
        short[] cruiseSound = renderTail(cruising);
        short[] loadedSound = renderTail(loaded);
        check(rms(loadedSound) > rms(cruiseSound) * 1.42,
                "full load should produce a stronger exhaust pulse");
        check(normalizedDifference(cruiseSound, loadedSound) > 0.35,
                "pedal load should audibly change timbre at fixed RPM");
    }

    private static void turboRequiresInstalledUpgrade() {
        VehicleSoundSynth.Frame withSpool = drivingFrame();
        withSpool.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        withSpool.turboSpool = 1f;
        withSpool.turboLevel = 0;
        VehicleSoundSynth.Frame noSpool = drivingFrame();
        noSpool.vehicleType = withSpool.vehicleType;
        noSpool.turboSpool = 0f;
        noSpool.turboLevel = 0;
        short[] missingTurbo = renderTail(withSpool);
        short[] naturallyAspirated = renderTail(noSpool);
        check(Arrays.equals(missingTurbo, naturallyAspirated),
                "uninstalled turbo should have no audio path");

        withSpool.turboLevel = 3;
        short[] installedTurbo = renderTail(withSpool);
        check(normalizedDifference(installedTurbo, naturallyAspirated) > 0.07,
                "installed turbo should change the sound");

        VehicleSoundSynth first = new VehicleSoundSynth();
        VehicleSoundSynth second = new VehicleSoundSynth();
        short[] left = new short[BLOCK], right = new short[BLOCK];
        for (int i = 0; i < WARM_BLOCKS; i++) {
            first.render(left, withSpool);
            second.render(right, withSpool);
        }
        withSpool.turboLevel = 0;
        withSpool.throttle = 0f;
        noSpool.turboLevel = 0;
        noSpool.throttle = 0f;
        first.render(left, withSpool);
        second.render(right, noSpool);
        check(Arrays.equals(left, right),
                "removing turbo should silence compressor and blowoff immediately");
    }

    private static void turboBladeKeepsItsOwnPitch() {
        // A blade oscillator must accumulate its own phase. Multiplying the
        // wrapped whistle phase makes a discontinuous octave-like buzz instead.
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        frame.rpm = 0f;
        frame.speedKmh = 0f;
        frame.throttle = 0f;
        frame.gear = 0;
        frame.turboLevel = 5;
        frame.turboSpool = 1f;
        frame.volume = 1f;
        VehicleSoundSynth synth = new VehicleSoundSynth();
        short[] block = new short[BLOCK];
        for (int i = 0; i < 260; i++) synth.render(block, frame);
        short[] oneSecond = new short[VehicleSoundSynth.SAMPLE_RATE];
        for (int cursor = 0; cursor < oneSecond.length; cursor += BLOCK) {
            synth.render(block, frame);
            System.arraycopy(block, 0, oneSecond, cursor,
                    Math.min(BLOCK, oneSecond.length - cursor));
        }
        double blade = toneAmplitude(oneSecond, 660.0 * 1.93);
        double falseOctave = toneAmplitude(oneSecond, 1320.0);
        check(blade > 100 && falseOctave < blade * 0.12,
                "turbo blade should keep its own inharmonic pitch: "
                        + blade + "/" + falseOctave);
    }

    private static void tireSlipAndBrakingRespond() {
        VehicleSoundSynth.Frame clean = drivingFrame();
        clean.rpm = 2300f;
        clean.speedKmh = 105f;
        clean.throttle = 0f;
        short[] rolling = renderTail(clean);

        VehicleSoundSynth.Frame sliding = drivingFrame();
        sliding.rpm = clean.rpm;
        sliding.speedKmh = clean.speedKmh;
        sliding.throttle = 0f;
        sliding.tireSlip = 0.85f;
        short[] skid = renderTail(sliding);
        check(normalizedDifference(rolling, skid) > 0.22,
                "measured slip should produce a pronounced tire sound");
        check(rms(skid) > rms(rolling) * 1.2, "skid should be louder than free rolling");

        VehicleSoundSynth.Frame braking = drivingFrame();
        braking.rpm = clean.rpm;
        braking.speedKmh = clean.speedKmh;
        braking.throttle = 0f;
        braking.brake = 1f;
        short[] discs = renderTail(braking);
        check(normalizedDifference(rolling, discs) > 0.02,
                "foot brake should add road and disc texture");
    }

    private static void rainShelterAndWetPavementRespond() {
        VehicleSoundSynth.Frame frame = drivingFrame();
        frame.rpm = 0f;
        frame.speedKmh = 0f;
        frame.throttle = 0f;
        frame.volume = 1f;
        short[] quiet = renderTail(frame);
        frame.rainIntensity = 1f;
        short[] outsideRain = renderTail(frame);
        double exteriorRain = rmsDifference(outsideRain, quiet);
        frame.rainIntensity = 0.5f;
        double mediumExteriorRain = rmsDifference(renderTail(frame), quiet);
        check(exteriorRain > 1050 && mediumExteriorRain > 600,
                "rain wash should be audible across weather strengths at rest: "
                        + mediumExteriorRain + "/"
                        + exteriorRain);
        check(exteriorRain > mediumExteriorRain * 1.45,
                "heavy rain should sound stronger than ordinary rain");

        frame.cockpit = true;
        short[] quietCabin;
        frame.rainIntensity = 0f;
        quietCabin = renderTail(frame);
        frame.rainIntensity = 1f;
        short[] insideRain = renderTail(frame);
        double interiorRain = rmsDifference(insideRain, quietCabin);
        frame.rainIntensity = 0.5f;
        double mediumInteriorRain = rmsDifference(renderTail(frame), quietCabin);
        System.out.printf("Rain PCM difference: exterior %.1f (medium %.1f), cabin %.1f (medium %.1f)%n",
                exteriorRain, mediumExteriorRain, interiorRain, mediumInteriorRain);
        check(interiorRain > 780 && mediumInteriorRain > 370,
                "roof drops should remain audible from the cockpit: "
                        + mediumInteriorRain + "/"
                        + interiorRain);
        check(interiorRain < exteriorRain * 0.8,
                "the cabin should shelter the driver from exterior rain wash: "
                        + interiorRain + "/" + exteriorRain);
        double outsideHighRatio = highFrequencyEnergy(outsideRain)
                / Math.max(1.0, exteriorRain * exteriorRain);
        double insideHighRatio = highFrequencyEnergy(insideRain)
                / Math.max(1.0, interiorRain * interiorRain);
        check(outsideHighRatio < 0.28,
                "exterior rain should have full low-mid body rather than thin high-frequency hiss: "
                        + outsideHighRatio);
        check(insideHighRatio < outsideHighRatio * 0.35,
                "cockpit glass and roof should heavily muffle high-frequency rain hiss: "
                        + insideHighRatio + "/" + outsideHighRatio);

        frame.cockpit = false;
        frame.rainIntensity = 1f;
        short[] stereoRain = renderStereoTail(frame);
        double lrDiff = 0;
        for (int i = 0; i < stereoRain.length; i += 2) {
            double d = stereoRain[i] - stereoRain[i + 1];
            lrDiff += d * d;
        }
        double stereoSpread = Math.sqrt(lrDiff / (stereoRain.length / 2));
        check(stereoSpread > 1200,
                "exterior rain should have wide stereo decorrelation: " + stereoSpread);

        // Sound Effect Volume scales rain independently of master volume
        frame.cockpit = true;
        frame.rainIntensity = 1f;
        frame.sfxVolume = 0.5f;
        double halfSfxCabin = rmsDifference(renderTail(frame), quietCabin);
        check(halfSfxCabin > interiorRain * 0.42 && halfSfxCabin < interiorRain * 0.58,
                "sfxVolume 0.5 should scale cockpit rain proportionally: "
                        + halfSfxCabin + "/" + interiorRain);
        frame.sfxVolume = 0f;
        double mutedSfxCabin = rmsDifference(renderTail(frame), quietCabin);
        check(mutedSfxCabin < 2.0,
                "sfxVolume 0 should silence rain completely: " + mutedSfxCabin);
        frame.sfxVolume = 1f;

        frame.cockpit = false;
        frame.rainIntensity = 0f;
        frame.speedKmh = 105f;
        short[] dryRoad = renderTail(frame);
        frame.roadWetness = 1f;
        short[] dampRoad = renderTail(frame);
        double wetHiss = rmsDifference(dampRoad, dryRoad);
        check(wetHiss > 350,
                "wet tires should spray water after the rain stops: " + wetHiss);
        frame.speedKmh = 0f;
        short[] wetAtRest = renderTail(frame);
        frame.roadWetness = 0f;
        short[] dryAtRest = renderTail(frame);
        check(rmsDifference(wetAtRest, dryAtRest) < 1,
                "stationary tires should not hiss on wet pavement");
    }

    private static void collisionMaterialsScaleAndDecay() {
        short[] light = isolatedImpact(0.22f, VehicleSoundSynth.IMPACT_METAL);
        short[] heavy = isolatedImpact(0.95f, VehicleSoundSynth.IMPACT_METAL);
        short[] glass = isolatedImpact(0.95f, VehicleSoundSynth.IMPACT_GLASS);
        double lightEnergy = rms(light);
        double heavyEnergy = rms(heavy);
        check(heavyEnergy > lightEnergy * 1.7,
                "structural crash should be stronger than a parking bump: "
                        + heavyEnergy + "/" + lightEnergy);
        check(highFrequencyEnergy(glass) > highFrequencyEnergy(heavy) * 1.25,
                "glass should have a sharper spectrum than body contact");
        check(rmsWindow(heavy, heavy.length - BLOCK * 3, heavy.length)
                        < rmsWindow(heavy, 0, BLOCK * 3) * 0.25,
                "crash layers should decay rather than drone after contact");
    }

    private static void collisionPositionMovesAcrossStereo() {
        short[] left = isolatedStereoImpact(-0.95f);
        short[] right = isolatedStereoImpact(0.95f);
        double leftAtLeft = channelEnergy(left, 0);
        double leftAtRight = channelEnergy(left, 1);
        double rightAtLeft = channelEnergy(right, 0);
        double rightAtRight = channelEnergy(right, 1);
        check(leftAtLeft > leftAtRight * 2.5,
                "left-side collision should sound louder in the left channel");
        check(rightAtRight > rightAtLeft * 2.5,
                "right-side collision should sound louder in the right channel");
        check(Math.abs(leftAtLeft - rightAtRight)
                        / Math.max(leftAtLeft, rightAtRight) < 0.20,
                "left and right contact positions should preserve overall crash level");
    }

    private static short[] isolatedStereoImpact(float pan) {
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.rpm = 0f;
        frame.gear = 0;
        frame.volume = 1f;
        VehicleSoundSynth synth = new VehicleSoundSynth();
        short[] block = new short[BLOCK * 2];
        for (int i = 0; i < 50; i++) synth.renderStereo(block, frame);
        short[] output = new short[BLOCK * 2 * 14];
        frame.impactStrength = 0.9f;
        frame.impactPan = pan;
        for (int i = 0; i < 14; i++) {
            synth.renderStereo(block, frame);
            System.arraycopy(block, 0, output, i * block.length, block.length);
            frame.impactStrength = 0f;
        }
        return output;
    }

    private static void menuClickWorksWithWorldPaused() {
        VehicleSoundSynth synth = new VehicleSoundSynth();
        VehicleSoundSynth.Frame frame = drivingFrame();
        frame.volume = 1f;
        frame.uiOnly = true;
        short[] block = new short[BLOCK];
        for (int i = 0; i < 50; i++) synth.render(block, frame);
        for (short sample : block) check(sample == 0,
                "paused menu should not leak engine audio");
        frame.uiClick = true;
        short[] click = new short[BLOCK * 8];
        for (int i = 0; i < 8; i++) {
            synth.render(block, frame);
            System.arraycopy(block, 0, click, i * BLOCK, BLOCK);
            frame.uiClick = false;
        }
        double onset = rmsWindow(click, 0, BLOCK * 2);
        check(onset > 350, "menu click should be audible while gameplay is paused");
        check(rmsWindow(click, BLOCK * 6, click.length) < onset * 0.2,
                "menu click should end quickly");
    }

    private static short[] isolatedImpact(float strength, int material) {
        VehicleSoundSynth impacted = new VehicleSoundSynth();
        VehicleSoundSynth baseline = new VehicleSoundSynth();
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.rpm = 0f;
        frame.volume = 1f;
        frame.gear = 0;
        short[] dry = new short[BLOCK];
        short[] wet = new short[BLOCK];
        for (int i = 0; i < 60; i++) {
            impacted.render(wet, frame);
            baseline.render(dry, frame);
        }
        short[] isolated = new short[BLOCK * 20];
        frame.impactStrength = strength;
        frame.impactType = material;
        for (int block = 0; block < 20; block++) {
            impacted.render(wet, frame);
            frame.impactStrength = 0f;
            baseline.render(dry, frame);
            for (int i = 0; i < BLOCK; i++) {
                isolated[block * BLOCK + i] = (short) (wet[i] - dry[i]);
            }
        }
        return isolated;
    }

    private static double rmsWindow(short[] samples, int from, int until) {
        double energy = 0;
        for (int i = from; i < until; i++) energy += (double) samples[i] * samples[i];
        return Math.sqrt(energy / (until - from));
    }

    private static void gearChangeIsAudible() {
        VehicleSoundSynth.Frame frame = drivingFrame();
        frame.rpm = 4700f;
        frame.speedKmh = 100f;
        frame.gear = 2;
        VehicleSoundSynth steady = new VehicleSoundSynth();
        VehicleSoundSynth shifting = new VehicleSoundSynth();
        short[] working = new short[BLOCK];
        for (int i = 0; i < WARM_BLOCKS; i++) {
            steady.render(working, frame);
            shifting.render(working, frame);
        }
        short[] noShift = new short[BLOCK * 8];
        short[] shift = new short[BLOCK * 8];
        for (int block = 0; block < 8; block++) {
            steady.render(working, frame);
            System.arraycopy(working, 0, noShift, block * BLOCK, BLOCK);
        }
        frame.gear = 3;
        for (int block = 0; block < 8; block++) {
            shifting.render(working, frame);
            System.arraycopy(working, 0, shift, block * BLOCK, BLOCK);
        }
        check(normalizedDifference(noShift, shift) > 0.07,
                "upshift should cut torque and produce a mechanical transient");
    }

    private static void trafficPassByPansAndFades() {
        VehicleSoundSynth.Frame nearby = drivingFrame();
        nearby.rpm = 900f;
        nearby.throttle = 0f;
        nearby.speedKmh = 0f;
        nearby.trafficCount = 1;
        nearby.trafficX[0] = 5f;
        nearby.trafficZ[0] = -2f;
        nearby.trafficYaw[0] = 0f;
        nearby.trafficSpeedKmh[0] = 85f;
        nearby.trafficType[0] = VehicleSoundSynth.SPORT_COUPE;
        short[] rightTraffic = renderStereoDifference(nearby);
        double rightEnergy = channelEnergy(rightTraffic, 1);
        double leftEnergy = channelEnergy(rightTraffic, 0);
        check(rightEnergy > leftEnergy * 5.0,
                "a car to the right should be stronger in the right speaker: "
                        + rightEnergy + "/" + leftEnergy);

        nearby.trafficX[0] = -5f;
        short[] leftTraffic = renderStereoDifference(nearby);
        check(channelEnergy(leftTraffic, 0) > channelEnergy(leftTraffic, 1) * 5.0,
                "a car to the left should move to the left speaker");

        nearby.trafficX[0] = 55f;
        short[] farTraffic = renderStereoDifference(nearby);
        check(channelEnergy(rightTraffic, 0) + rightEnergy
                        > (channelEnergy(farTraffic, 0) + channelEnergy(farTraffic, 1)) * 10.0,
                "traffic should fade substantially with distance");
    }

    private static void highestTrafficSlotsAreAudible() {
        check(VehicleSoundSynth.MAX_TRAFFIC >= 26,
                "the audio frame must hold all 26 AI cars");
        VehicleSoundSynth.Frame frame = drivingFrame();
        frame.rpm = 900f;
        frame.speedKmh = 0f;
        frame.throttle = 0f;
        frame.trafficCount = 26;
        for (int i = 0; i < 24; i++) {
            frame.trafficX[i] = 200f;
            frame.trafficZ[i] = 0f;
        }
        for (int i = 24; i < 26; i++) {
            frame.trafficX[i] = i == 24 ? -4f : 4f;
            frame.trafficZ[i] = -3f;
            frame.trafficSpeedKmh[i] = 90f;
            frame.trafficType[i] = i % 3;
        }
        double withLastTwo = rms(renderStereoDifference(frame));
        frame.trafficCount = 24;
        double withoutLastTwo = rms(renderStereoDifference(frame));
        check(withLastTwo > withoutLastTwo + 100,
                "traffic slots 24 and 25 must be mixed into the output: "
                        + withLastTwo + "/" + withoutLastTwo);
    }

    private static void stereoStressDoesNotClip() {
        VehicleSoundSynth.Frame frame = drivingFrame();
        frame.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        frame.rpm = 7100f;
        frame.speedKmh = 205f;
        frame.throttle = 1f;
        frame.turboLevel = 5;
        frame.turboSpool = 1f;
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
        int clipped = 0;
        for (int block = 0; block < 80; block++) {
            frame.impactStrength = block == 45 ? 1f : 0f;
            synth.renderStereo(samples, frame);
            for (short sample : samples) if (Math.abs((int) sample) >= 32766) clipped++;
        }
        check(clipped == 0, "stereo traffic and a crash must not clip: " + clipped);
    }

    private static void denseTrafficPreservesPlayerEngine() {
        VehicleSoundSynth.Frame busy = drivingFrame();
        busy.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        busy.rpm = 5200f;
        busy.throttle = 0.9f;
        busy.trafficCount = 26;
        for (int i = 0; i < busy.trafficCount; i++) {
            busy.trafficX[i] = (i % 2 == 0 ? -1f : 1f) * (5f + i % 5);
            busy.trafficZ[i] = -10f + i % 7;
            busy.trafficSpeedKmh[i] = 90f + (i * 11) % 60;
            busy.trafficType[i] = i % 3;
        }
        VehicleSoundSynth.Frame empty = drivingFrame();
        empty.vehicleType = busy.vehicleType;
        empty.rpm = busy.rpm;
        empty.throttle = busy.throttle;
        short[] solo = renderStereoTail(empty);
        short[] crowd = renderStereoTail(busy);
        check(rms(crowd) > rms(solo) * 1.04,
                "nearby traffic should still be audible");
        check(rms(crowd) < rms(solo) * 2.4,
                "a dense traffic queue should not drown out the player's engine");
    }

    private static short[] renderStereoDifference(VehicleSoundSynth.Frame traffic) {
        VehicleSoundSynth.Frame empty = drivingFrame();
        empty.rpm = traffic.rpm;
        empty.speedKmh = traffic.speedKmh;
        empty.throttle = traffic.throttle;
        empty.volume = traffic.volume;
        VehicleSoundSynth base = new VehicleSoundSynth();
        VehicleSoundSynth mixed = new VehicleSoundSynth();
        short[] dry = new short[BLOCK * 2];
        short[] wet = new short[BLOCK * 2];
        for (int block = 0; block < 34; block++) {
            base.renderStereo(dry, empty);
            mixed.renderStereo(wet, traffic);
        }
        short[] difference = new short[BLOCK * 2 * 8];
        for (int block = 0; block < 8; block++) {
            base.renderStereo(dry, empty);
            mixed.renderStereo(wet, traffic);
            for (int i = 0; i < wet.length; i++) {
                difference[block * wet.length + i] = (short) (wet[i] - dry[i]);
            }
        }
        return difference;
    }

    private static double channelEnergy(short[] interleaved, int channel) {
        double result = 0;
        for (int i = channel; i < interleaved.length; i += 2) {
            result += (double) interleaved[i] * interleaved[i];
        }
        return result / (interleaved.length / 2);
    }

    private static void deterministicAndUnclipped() {
        VehicleSoundSynth a = new VehicleSoundSynth();
        VehicleSoundSynth b = new VehicleSoundSynth();
        VehicleSoundSynth.Frame frame = drivingFrame();
        frame.vehicleType = VehicleSoundSynth.SPORT_COUPE;
        frame.turboLevel = 5;
        frame.turboSpool = 1f;
        frame.tireSlip = 0.65f;
        frame.offroad = 0.3f;
        frame.volume = 1f;
        short[] left = new short[BLOCK];
        short[] right = new short[BLOCK];
        int clipped = 0;
        for (int block = 0; block < 120; block++) {
            frame.gear = 1 + block / 30;
            frame.rpm = 2000f + (block % 30) * 125f;
            frame.speedKmh = Math.min(260f, block * 2.5f);
            if (block == 60) {
                frame.impactStrength = 0.8f;
                frame.impactType = VehicleSoundSynth.IMPACT_METAL;
            } else if (block == 82) {
                frame.impactStrength = 0.7f;
                frame.impactType = VehicleSoundSynth.IMPACT_GLASS;
            } else {
                frame.impactStrength = 0f;
            }
            a.render(left, frame);
            b.render(right, frame);
            check(Arrays.equals(left, right), "identical inputs should produce identical PCM");
            for (short sample : left) if (Math.abs((int) sample) >= 32766) clipped++;
        }
        check(clipped == 0, "normal driving and crashes must not saturate PCM: " + clipped);
    }

    private static void externalEngineMutesProceduralMotorOnly() {
        VehicleSoundSynth.Frame frame = drivingFrame();
        frame.speedKmh = 0f;
        frame.rainIntensity = 0f;
        frame.volume = 1f;
        frame.externalEngine = false;
        double synthEngineRms = rms(renderTail(frame));
        frame.externalEngine = true;
        double mutedEngineRms = rms(renderTail(frame));
        check(mutedEngineRms < synthEngineRms * 0.02,
                "externalEngine should mute procedural engine tone: "
                        + mutedEngineRms + "/" + synthEngineRms);
        frame.rainIntensity = 1f;
        double rainWithExternalEngine = rms(renderTail(frame));
        check(rainWithExternalEngine > 1050,
                "rain and world effects must remain active when externalEngine is enabled: "
                        + rainWithExternalEngine);

        // External turbo & tire flags must isolate procedural turbo & tire skid cleanly
        frame.rainIntensity = 0f;
        frame.speedKmh = 110f;
        frame.tireSlip = 0.85f;
        frame.turboLevel = 4;
        frame.turboSpool = 1f;
        frame.externalTurbo = false;
        frame.externalTires = false;
        double procTurboAndTire = rms(renderTail(frame));
        frame.externalTurbo = true;
        frame.externalTires = true;
        double mutedTurboAndTire = rms(renderTail(frame));
        check(mutedTurboAndTire < procTurboAndTire * 0.25,
                "externalTurbo and externalTires should suppress procedural turbo and tire skid hiss: "
                        + mutedTurboAndTire + "/" + procTurboAndTire);
    }

    private static VehicleSoundSynth.Frame drivingFrame() {
        VehicleSoundSynth.Frame frame = new VehicleSoundSynth.Frame();
        frame.rpm = 3600f;
        frame.speedKmh = 70f;
        frame.throttle = 0.72f;
        frame.volume = 0.8f;
        frame.gear = 3;
        return frame;
    }

    private static short[] sustainedEngine(int type, boolean cockpit) {
        VehicleSoundSynth.Frame frame = drivingFrame();
        frame.vehicleType = type;
        frame.cockpit = cockpit;
        frame.speedKmh = 0f;
        return renderTail(frame);
    }

    private static void localHornSoundsAndSpatialPeersPan() {
        VehicleSoundSynth.Frame silent = new VehicleSoundSynth.Frame();
        silent.rpm = 0f;
        silent.speedKmh = 0f;
        silent.throttle = 0f;
        silent.externalEngine = true;
        silent.volume = 1f;
        short[] base = renderTail(silent);

        VehicleSoundSynth.Frame honking = new VehicleSoundSynth.Frame();
        honking.rpm = 0f;
        honking.speedKmh = 0f;
        honking.throttle = 0f;
        honking.externalEngine = true;
        honking.horn = true;
        honking.volume = 1f;
        short[] hornOut = renderTail(honking);
        check(rms(hornOut) > rms(base) + 1200,
                "local dual-tone horn should be clearly audible: " + rms(hornOut));

        VehicleSoundSynth.Frame peerRight = new VehicleSoundSynth.Frame();
        peerRight.rpm = 0f;
        peerRight.speedKmh = 0f;
        peerRight.externalEngine = true;
        peerRight.volume = 1f;
        peerRight.listenerX = 0f;
        peerRight.listenerZ = 0f;
        peerRight.listenerYaw = 0f;
        peerRight.peerCount = 1;
        peerRight.peerX[0] = 6f;
        peerRight.peerZ[0] = 0f;
        peerRight.peerYaw[0] = 0f;
        peerRight.peerSpeedKmh[0] = 65f;
        peerRight.peerRpm[0] = 5200f;
        peerRight.peerThrottle[0] = 0.9f;
        peerRight.peerTurboSpool[0] = 0.85f;
        peerRight.peerTurboLevel[0] = 4;
        peerRight.peerTireSlip[0] = 0.8f;
        peerRight.peerType[0] = VehicleSoundSynth.SPORT_COUPE;
        peerRight.peerHorn[0] = true;
        peerRight.peerEngineRunning[0] = true;
        short[] stereo = renderStereoTail(peerRight);
        double leftSq = 0, rightSq = 0;
        for (int i = 0; i < stereo.length; i += 2) {
            leftSq += (double) stereo[i] * stereo[i];
            rightSq += (double) stereo[i + 1] * stereo[i + 1];
        }
        double leftRms = Math.sqrt(leftSq / (stereo.length / 2.0));
        double rightRms = Math.sqrt(rightSq / (stereo.length / 2.0));
        check(rightRms > 900 && rightRms > leftRms * 2.2,
                "peer to the right should pan strongly right: L=" + leftRms + " R=" + rightRms);
    }

    private static short[] renderTail(VehicleSoundSynth.Frame frame) {
        VehicleSoundSynth synth = new VehicleSoundSynth();
        short[] samples = new short[BLOCK];
        for (int i = 0; i < WARM_BLOCKS; i++) synth.render(samples, frame);
        short[] tail = new short[BLOCK * 12];
        for (int i = 0; i < 12; i++) {
            synth.render(samples, frame);
            System.arraycopy(samples, 0, tail, i * BLOCK, BLOCK);
        }
        return tail;
    }

    private static short[] renderStereoTail(VehicleSoundSynth.Frame frame) {
        VehicleSoundSynth synth = new VehicleSoundSynth();
        short[] samples = new short[BLOCK * 2];
        for (int i = 0; i < WARM_BLOCKS; i++) synth.renderStereo(samples, frame);
        short[] tail = new short[BLOCK * 2 * 12];
        for (int i = 0; i < 12; i++) {
            synth.renderStereo(samples, frame);
            System.arraycopy(samples, 0, tail, i * samples.length, samples.length);
        }
        return tail;
    }

    private static double rms(short[] samples) {
        double energy = 0;
        for (short sample : samples) energy += (double) sample * sample;
        return Math.sqrt(energy / samples.length);
    }

    private static double rmsDifference(short[] left, short[] right) {
        double energy = 0;
        for (int i = 0; i < left.length; i++) {
            double difference = left[i] - right[i];
            energy += difference * difference;
        }
        return Math.sqrt(energy / left.length);
    }

    private static double highFrequencyEnergy(short[] samples) {
        double energy = 0;
        for (int i = 1; i < samples.length; i++) {
            double delta = samples[i] - samples[i - 1];
            energy += delta * delta;
        }
        return energy / (samples.length - 1);
    }

    private static double toneAmplitude(short[] samples, double frequency) {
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

    private static double normalizedDifference(short[] left, short[] right) {
        double difference = 0;
        double reference = 0;
        for (int i = 0; i < left.length; i++) {
            double delta = left[i] - right[i];
            difference += delta * delta;
            reference += (double) left[i] * left[i] + (double) right[i] * right[i];
        }
        return Math.sqrt(2 * difference / Math.max(1, reference));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
