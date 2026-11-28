/**
 * Multi-RPM stereo sample-based player engine for Impact Valley Web.
 *
 * Uses 4 exterior + 4 cockpit (interior) CC0 real car recordings (BMW 120d by GiocoSound)
 * trimmed and equal-power crossfaded into seamless loops on decode, with pitch-locked
 * multi-band crossfading, real interior/exterior camera blending, throttle load filtering,
 * vehicle-type timbre shaping, and smooth fallback to the procedural synth while loading.
 */
(function () {
  var BAND_NAMES = ['idle', 'low', 'med', 'high'];
  var DEFAULT_ANCHOR_RPMS = [860, 1720, 2680, 3950];
  var BAND_BASE_GAINS = [0.76, 0.88, 0.98, 1.08];

  // Per-vehicle pitch & EQ character (0=Sedan, 1=Pickup, 2=Sport Coupe)
  var VEHICLE_PROFILES = [
    { pitch: 1.00, lowGain: 1.5, midFreq: 680, midGain: 0.5, gain: 0.96 }, // Sedan
    { pitch: 0.87, lowGain: 4.0, midFreq: 420, midGain: 1.5, gain: 1.04 }, // Pickup
    { pitch: 1.12, lowGain: 1.0, midFreq: 920, midGain: 3.2, gain: 1.02 }  // Sport Coupe
  ];

  var ctx = null;
  var loading = false;
  var active = false;
  var failed = false;

  var outSources = [];
  var inSources = [];
  var outBandGains = [];
  var inBandGains = [];
  var outMixGain = null;
  var inMixGain = null;
  var lowShelf = null;
  var midPeak = null;
  var loadFilter = null;
  var masterGain = null;

  var anchorRpms = DEFAULT_ANCHOR_RPMS.slice();
  var lastGear = 1;
  var shiftDipUntil = 0;
  var smoothRpm = 900;
  var smoothThrottle = 0;
  var smoothCabin = 0;
  var muted = true;

  /**
   * Trims MP3 encoder padding/edge fades, builds a click-free equal-power seamless loop,
   * and RMS-normalizes so all bands and interior/exterior tracks match cleanly.
   */
  function buildSeamlessLoop(audioCtx, srcBuf, targetRms) {
    var sr = srcBuf.sampleRate;
    var channels = srcBuf.numberOfChannels;
    var trim = Math.min(Math.floor(0.11 * sr), Math.floor(srcBuf.length * 0.12));
    var bodyStart = trim;
    var bodyLen = srcBuf.length - trim * 2;
    if (bodyLen < Math.floor(0.45 * sr)) {
      bodyStart = 0;
      bodyLen = srcBuf.length;
    }
    var fade = Math.min(Math.floor(0.14 * sr), Math.floor(bodyLen * 0.22));
    var outLen = Math.max(1024, bodyLen - fade);
    var outBuf = audioCtx.createBuffer(channels, outLen, sr);

    // Measure RMS of steady region for consistent band loudness
    var sumSq = 0;
    var count = 0;
    for (var c = 0; c < channels; c++) {
      var src = srcBuf.getChannelData(c);
      for (var i = 0; i < outLen; i++) {
        var s = src[bodyStart + i];
        sumSq += s * s;
        count++;
      }
    }
    var rms = Math.sqrt(sumSq / Math.max(1, count));
    var scale = rms > 0.001 ? Math.min(3.5, targetRms / rms) : 1.0;

    for (var ch = 0; ch < channels; ch++) {
      var inData = srcBuf.getChannelData(ch);
      var outData = outBuf.getChannelData(ch);
      for (var j = 0; j < fade; j++) {
        var t = j / fade;
        var wIn = Math.sin(t * Math.PI * 0.5);
        var wOut = Math.cos(t * Math.PI * 0.5);
        var head = inData[bodyStart + j];
        var tail = inData[bodyStart + outLen + j];
        outData[j] = (head * wIn + tail * wOut) * scale;
      }
      for (var k = fade; k < outLen; k++) {
        outData[k] = inData[bodyStart + k] * scale;
      }
    }
    return outBuf;
  }

  /**
   * Constrained low-pass autocorrelation pitch estimator (in Hz) over [minHz, maxHz].
   * Keeps adjacent RPM bands pitch-locked without octave jumps.
   */
  function estimatePitchHz(buf, minHz, maxHz) {
    var sr = buf.sampleRate;
    var data = buf.getChannelData(0);
    var len = Math.min(data.length, Math.floor(sr * 1.1));
    // Gentle 1-pole low-pass (~220 Hz) to emphasize cylinder firing fundamental
    var lp = new Float32Array(len);
    var alpha = Math.min(0.4, (2 * Math.PI * 220) / sr);
    var prev = 0;
    for (var i = 0; i < len; i++) {
      prev += (data[i] - prev) * alpha;
      lp[i] = prev;
    }
    var minLag = Math.max(20, Math.floor(sr / maxHz));
    var maxLag = Math.min(Math.floor(len * 0.48), Math.ceil(sr / minHz));
    if (maxLag <= minLag) return (minHz + maxHz) * 0.5;

    var win = Math.min(len - maxLag, Math.floor(sr * 0.45));
    var e0 = 0;
    for (var n = 0; n < win; n += 2) e0 += lp[n] * lp[n];
    if (e0 < 1e-9) return (minHz + maxHz) * 0.5;

    var bestCorr = -1;
    var bestLag = Math.round((minLag + maxLag) * 0.5);
    for (var lag = minLag; lag <= maxLag; lag++) {
      var dot = 0;
      var e1 = 0;
      for (var m = 0; m < win; m += 2) {
        var a = lp[m];
        var b = lp[m + lag];
        dot += a * b;
        e1 += b * b;
      }
      var corr = dot / Math.sqrt(Math.max(1e-12, e0 * e1));
      if (corr > bestCorr) {
        bestCorr = corr;
        bestLag = lag;
      }
    }
    return bestCorr > 0.25 ? sr / bestLag : (minHz + maxHz) * 0.5;
  }

  function calibrateAnchorRpms(outBuffers) {
    try {
      var f0 = estimatePitchHz(outBuffers[0], 24, 36);
      var f1 = estimatePitchHz(outBuffers[1], f0 * 1.55, f0 * 2.35);
      var f2 = estimatePitchHz(outBuffers[2], f1 * 1.25, f1 * 1.85);
      var f3 = estimatePitchHz(outBuffers[3], f2 * 1.22, f2 * 1.85);
      var baseRpm = 860;
      var r1 = baseRpm * (f1 / f0);
      var r2 = baseRpm * (f2 / f0);
      var r3 = baseRpm * (f3 / f0);
      if (isFinite(r1) && isFinite(r2) && isFinite(r3)
          && r1 > 1250 && r2 > r1 * 1.2 && r3 > r2 * 1.2) {
        anchorRpms = [baseRpm, r1, r2, r3];
      }
    } catch (_) {
      anchorRpms = DEFAULT_ANCHOR_RPMS.slice();
    }
  }

  function fetchBuffer(audioCtx, url) {
    return fetch(url).then(function (resp) {
      if (!resp.ok) throw new Error('HTTP ' + resp.status + ' for ' + url);
      return resp.arrayBuffer();
    }).then(function (ab) {
      return audioCtx.decodeAudioData(ab);
    });
  }

  function startGraph(audioCtx, outRaw, inRaw) {
    var outLoops = [];
    var inLoops = [];
    for (var i = 0; i < 4; i++) {
      outLoops.push(buildSeamlessLoop(audioCtx, outRaw[i], 0.22));
      inLoops.push(buildSeamlessLoop(audioCtx, inRaw[i], 0.20));
    }
    calibrateAnchorRpms(inLoops);
    window.__ivmEngineSampleAnchors = anchorRpms.slice();

    outMixGain = audioCtx.createGain();
    inMixGain = audioCtx.createGain();
    outMixGain.gain.value = 1.0;
    inMixGain.gain.value = 0.0;

    lowShelf = audioCtx.createBiquadFilter();
    lowShelf.type = 'lowshelf';
    lowShelf.frequency.value = 175;
    lowShelf.gain.value = 1.5;

    midPeak = audioCtx.createBiquadFilter();
    midPeak.type = 'peaking';
    midPeak.frequency.value = 680;
    midPeak.Q.value = 1.0;
    midPeak.gain.value = 0.5;

    loadFilter = audioCtx.createBiquadFilter();
    loadFilter.type = 'lowpass';
    loadFilter.frequency.value = 3200;
    loadFilter.Q.value = 0.65;

    masterGain = audioCtx.createGain();
    masterGain.gain.value = 0.0;

    outMixGain.connect(lowShelf);
    inMixGain.connect(lowShelf);
    lowShelf.connect(midPeak);
    midPeak.connect(loadFilter);
    loadFilter.connect(masterGain);
    masterGain.connect(audioCtx.destination);

    outSources = [];
    inSources = [];
    outBandGains = [];
    inBandGains = [];

    for (var b = 0; b < 4; b++) {
      var os = audioCtx.createBufferSource();
      os.buffer = outLoops[b];
      os.loop = true;
      var og = audioCtx.createGain();
      og.gain.value = b === 0 ? 1.0 : 0.0;
      os.connect(og);
      og.connect(outMixGain);
      os.start(0, (b * 0.23) % outLoops[b].duration);
      outSources.push(os);
      outBandGains.push(og);

      var isrc = audioCtx.createBufferSource();
      isrc.buffer = inLoops[b];
      isrc.loop = true;
      var ig = audioCtx.createGain();
      ig.gain.value = b === 0 ? 1.0 : 0.0;
      isrc.connect(ig);
      ig.connect(inMixGain);
      isrc.start(0, (b * 0.23) % inLoops[b].duration);
      inSources.push(isrc);
      inBandGains.push(ig);
    }
    active = true;
  }

  window.__ivmEngineSampleEnsure = function (audioCtx) {
    if (!audioCtx || active || loading || failed) return;
    ctx = audioCtx;
    loading = true;
    var base = 'sounds/engine/';
    var outPromises = [];
    var inPromises = [];
    for (var i = 0; i < BAND_NAMES.length; i++) {
      outPromises.push(fetchBuffer(audioCtx, base + 'out_' + BAND_NAMES[i] + '.mp3'));
      inPromises.push(fetchBuffer(audioCtx, base + 'in_' + BAND_NAMES[i] + '.mp3'));
    }
    Promise.all([Promise.all(outPromises), Promise.all(inPromises)])
      .then(function (pair) {
        loading = false;
        if (!ctx || ctx.state === 'closed') return;
        startGraph(ctx, pair[0], pair[1]);
      })
      .catch(function () {
        loading = false;
        failed = true;
      });
  };

  window.__ivmEngineSampleActive = function () {
    return active && ctx && ctx.state === 'running';
  };

  window.__ivmEngineSampleMute = function () {
    muted = true;
    if (!active || !ctx || !masterGain) return;
    masterGain.gain.setTargetAtTime(0.0, ctx.currentTime, 0.025);
  };

  window.__ivmEngineSampleClose = function () {
    active = false;
    loading = false;
    for (var i = 0; i < outSources.length; i++) {
      try { outSources[i].stop(); } catch (_) {}
      try { inSources[i].stop(); } catch (_) {}
    }
    outSources = [];
    inSources = [];
    outBandGains = [];
    inBandGains = [];
    ctx = null;
  };

  window.__ivmEngineSampleUpdate = function (rpm, throttle, volume, vehicleType, cockpit, gear, uiOnly) {
    if (!active || !ctx || ctx.state !== 'running') return;
    var now = ctx.currentTime;
    if (uiOnly || rpm < 80 || volume <= 0.001) {
      muted = true;
      masterGain.gain.setTargetAtTime(0.0, now, 0.03);
      return;
    }
    muted = false;

    // Brief natural torque cut on upshift/downshift
    if (gear !== lastGear && gear > 0 && lastGear > 0 && rpm > 1400) {
      shiftDipUntil = now + 0.11;
    }
    lastGear = gear;

    smoothRpm += (rpm - smoothRpm) * 0.25;
    smoothThrottle += (throttle - smoothThrottle) * 0.22;
    smoothCabin += ((cockpit ? 1.0 : 0.0) - smoothCabin) * 0.18;

    var profile = VEHICLE_PROFILES[vehicleType] || VEHICLE_PROFILES[0];

    // Linear pitch up to 3800 RPM, then gentle natural compression toward 7600 RPM
    // so redline screams cleanly without sounding shrill or chipmunk-like.
    var effectiveRpm = smoothRpm <= 3800
      ? smoothRpm
      : 3800 + (smoothRpm - 3800) * 0.66;
    effectiveRpm = Math.max(550, effectiveRpm);

    // Compute equal-power crossfade weights across the 4 pitch-locked RPM bands
    var weights = [0, 0, 0, 0];
    if (effectiveRpm <= anchorRpms[0]) {
      weights[0] = 1.0;
    } else if (effectiveRpm >= anchorRpms[3]) {
      weights[3] = 1.0;
    } else {
      for (var b = 0; b < 3; b++) {
        if (effectiveRpm >= anchorRpms[b] && effectiveRpm <= anchorRpms[b + 1]) {
          var t = (effectiveRpm - anchorRpms[b]) / Math.max(1, anchorRpms[b + 1] - anchorRpms[b]);
          weights[b] = Math.cos(t * Math.PI * 0.5);
          weights[b + 1] = Math.sin(t * Math.PI * 0.5);
          break;
        }
      }
    }

    for (var i = 0; i < 4; i++) {
      var rate = (effectiveRpm / anchorRpms[i]) * profile.pitch;
      rate = Math.max(0.45, Math.min(2.15, rate));
      outSources[i].playbackRate.setTargetAtTime(rate, now, 0.025);
      inSources[i].playbackRate.setTargetAtTime(rate, now, 0.025);
      var bandG = weights[i] * BAND_BASE_GAINS[i];
      outBandGains[i].gain.setTargetAtTime(bandG, now, 0.025);
      inBandGains[i].gain.setTargetAtTime(bandG, now, 0.025);
    }

    // Real cockpit mic vs exterior mic crossfade
    var cab = smoothCabin;
    inMixGain.gain.setTargetAtTime(Math.sin(cab * Math.PI * 0.5) * 1.10, now, 0.04);
    outMixGain.gain.setTargetAtTime(Math.cos(cab * Math.PI * 0.5) * 0.96, now, 0.04);

    // Vehicle EQ character
    lowShelf.gain.setTargetAtTime(profile.lowGain, now, 0.06);
    midPeak.frequency.setTargetAtTime(profile.midFreq, now, 0.06);
    midPeak.gain.setTargetAtTime(profile.midGain + smoothThrottle * 1.8, now, 0.04);

    // Throttle-load low-pass filter: coasting is warm/relaxed, full throttle opens up
    var rpmNorm = Math.max(0, Math.min(1, (smoothRpm - 850) / 6000));
    var baseCut = cab > 0.5 ? 1150 : 2100;
    var openCut = cab > 0.5 ? 5800 : 11500;
    var targetCut = baseCut + (openCut - baseCut) * (0.28 * rpmNorm + 0.72 * smoothThrottle);
    loadFilter.frequency.setTargetAtTime(targetCut, now, 0.035);

    // Master engine level balanced cleanly against turbo, tires, rain, traffic, and crashes
    var shiftScale = now < shiftDipUntil ? 0.45 : 1.0;
    var loadGain = 0.56 + 0.36 * smoothThrottle + 0.24 * rpmNorm;
    var targetGain = volume * profile.gain * loadGain * shiftScale * 0.62;
    masterGain.gain.setTargetAtTime(targetGain, now, 0.03);
  };
})();
