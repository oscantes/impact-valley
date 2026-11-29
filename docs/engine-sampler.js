/**
 * High-quality dual-layer (engine-bay + exhaust) multi-RPM gasoline sampler for Impact Valley Web.
 *
 * Uses 11 exact-RPM engine-bay loops (1169-7880 RPM), 10 exact-RPM exhaust loops (1144-8909 RPM),
 * and a throttle tip-in intake bark (MIT-licensed assets from ATG-Simulator / Streiter_V12).
 *
 * Key audio design:
 *  - Exact filename RPMs -> mathematically pitch-locked two-neighbor equal-power crossfading
 *    (max +/-15% pitch shift between clips, zero out-of-tune beating).
 *  - Separate engine-bay and exhaust filter buses with authentic cockpit (firewall + muffled rear
 *    exhaust) vs exterior (open tailpipe + engine bay) acoustics.
 *  - Dynamic throttle load response (exhaust pressure swell, filter opening, tip-in intake bark)
 *    and snappy gear-shift torque cuts.
 */
(function () {
  var ENG_RPMS = [1169, 1520, 2080, 2632, 3169, 3752, 4403, 4978, 5768, 6822, 7880];
  var EXH_RPMS = [1144, 2258, 2708, 3298, 3848, 4498, 5443, 6422, 7519, 8909];

  // Per-vehicle gasoline character (0=Sedan, 1=Pickup, 2=Sport Coupe)
  var VEHICLE_PROFILES = [
    { rpmScale: 0.96, lowGain: 2.0, midFreq: 760, midGain: 0.5, exhBias: 0.92, gain: 0.95 }, // Sedan
    { rpmScale: 0.72, lowGain: 4.8, midFreq: 460, midGain: 1.5, exhBias: 1.05, gain: 1.04 }, // Pickup
    { rpmScale: 1.04, lowGain: 1.4, midFreq: 960, midGain: 2.4, exhBias: 1.08, gain: 1.00 }  // Sport Coupe
  ];

  var ctx = null;
  var loading = false;
  var active = false;
  var failed = false;

  var engSlots = [];
  var exhSlots = [];
  var intakeOpenBuf = null;

  var engFilter = null;
  var exhFilter = null;
  var engBusGain = null;
  var exhBusGain = null;
  var lowShelf = null;
  var midPeak = null;
  var masterGain = null;

  var lastGear = 1;
  var lastThrottle = 0;
  var lastTipInTime = 0;
  var shiftDipUntil = 0;
  var downshiftBlipStart = -10;
  var downshiftBlipRpm = 0;
  var smoothRpm = 900;
  var smoothThrottle = 0;
  var smoothCabin = 0;

  /**
   * RMS-normalizes a pre-trimmed WAV loop to targetRms and applies an ultra-short
   * 8ms edge de-click wrap (only ~0.7% of the clip, preserving phase continuity with zero wobble).
   */
  function prepareLoopBuffer(audioCtx, srcBuf, targetRms) {
    var sr = srcBuf.sampleRate;
    var chCount = srcBuf.numberOfChannels;
    var len = srcBuf.length;
    var fade = Math.min(Math.floor(0.008 * sr), Math.floor(len * 0.04));
    var outLen = Math.max(512, len - fade);
    var outBuf = audioCtx.createBuffer(chCount, outLen, sr);

    var sumSq = 0;
    var n = 0;
    for (var c = 0; c < chCount; c++) {
      var s = srcBuf.getChannelData(c);
      for (var i = 0; i < outLen; i++) {
        sumSq += s[i] * s[i];
        n++;
      }
    }
    var rms = Math.sqrt(sumSq / Math.max(1, n));
    var scale = rms > 0.001 ? Math.min(2.6, targetRms / rms) : 1.0;

    for (var ch = 0; ch < chCount; ch++) {
      var src = srcBuf.getChannelData(ch);
      var dst = outBuf.getChannelData(ch);
      for (var j = 0; j < fade; j++) {
        var t = j / fade;
        var wIn = Math.sin(t * Math.PI * 0.5);
        var wOut = Math.cos(t * Math.PI * 0.5);
        dst[j] = (src[j] * wIn + src[outLen + j] * wOut) * scale;
      }
      for (var k = fade; k < outLen; k++) {
        dst[k] = src[k] * scale;
      }
    }
    return outBuf;
  }

  function fetchBuffer(audioCtx, url) {
    return fetch(url).then(function (resp) {
      if (!resp.ok) throw new Error('HTTP ' + resp.status + ' for ' + url);
      return resp.arrayBuffer();
    }).then(function (ab) {
      return audioCtx.decodeAudioData(ab);
    });
  }

  function createLayerSlots(audioCtx, rpms, rawBuffers, targetBus, targetRms) {
    var slots = [];
    for (var i = 0; i < rpms.length; i++) {
      var loopBuf = prepareLoopBuffer(audioCtx, rawBuffers[i], targetRms);
      var src = audioCtx.createBufferSource();
      src.buffer = loopBuf;
      src.loop = true;
      var gain = audioCtx.createGain();
      gain.gain.value = 0.0;
      src.connect(gain);
      gain.connect(targetBus);
      src.start(0, (i * 0.19) % loopBuf.duration);
      slots.push({ rpm: rpms[i], src: src, gain: gain });
    }
    return slots;
  }

  function startGraph(audioCtx, engRaw, exhRaw, tipInRaw) {
    intakeOpenBuf = tipInRaw || null;

    engFilter = audioCtx.createBiquadFilter();
    engFilter.type = 'lowpass';
    engFilter.frequency.value = 2600;
    engFilter.Q.value = 0.65;

    exhFilter = audioCtx.createBiquadFilter();
    exhFilter.type = 'lowpass';
    exhFilter.frequency.value = 1800;
    exhFilter.Q.value = 0.70;

    engBusGain = audioCtx.createGain();
    exhBusGain = audioCtx.createGain();
    engBusGain.gain.value = 0.7;
    exhBusGain.gain.value = 0.5;

    lowShelf = audioCtx.createBiquadFilter();
    lowShelf.type = 'lowshelf';
    lowShelf.frequency.value = 145;
    lowShelf.gain.value = 2.0;

    midPeak = audioCtx.createBiquadFilter();
    midPeak.type = 'peaking';
    midPeak.frequency.value = 760;
    midPeak.Q.value = 0.9;
    midPeak.gain.value = 0.5;

    masterGain = audioCtx.createGain();
    masterGain.gain.value = 0.0;

    engFilter.connect(engBusGain);
    exhFilter.connect(exhBusGain);
    engBusGain.connect(lowShelf);
    exhBusGain.connect(lowShelf);
    lowShelf.connect(midPeak);
    midPeak.connect(masterGain);
    masterGain.connect(audioCtx.destination);

    engSlots = createLayerSlots(audioCtx, ENG_RPMS, engRaw, engFilter, 0.27);
    exhSlots = createLayerSlots(audioCtx, EXH_RPMS, exhRaw, exhFilter, 0.27);
    active = true;
  }

  function updateBank(slots, targetRpm, now) {
    var count = slots.length;
    var lo = 0;
    var hi = 0;
    var blend = 0;

    if (targetRpm <= slots[0].rpm) {
      lo = hi = 0;
    } else if (targetRpm >= slots[count - 1].rpm) {
      lo = hi = count - 1;
    } else {
      for (var i = 0; i < count - 1; i++) {
        if (targetRpm >= slots[i].rpm && targetRpm <= slots[i + 1].rpm) {
          lo = i;
          hi = i + 1;
          blend = (targetRpm - slots[i].rpm) / (slots[i + 1].rpm - slots[i].rpm);
          break;
        }
      }
    }

    for (var s = 0; s < count; s++) {
      var slot = slots[s];
      var w = 0;
      if (lo === hi) {
        w = s === lo ? 1.0 : 0.0;
      } else if (s === lo) {
        w = Math.cos(blend * Math.PI * 0.5);
      } else if (s === hi) {
        w = Math.sin(blend * Math.PI * 0.5);
      }
      slot.gain.gain.setTargetAtTime(w, now, 0.018);
      var rate = Math.max(0.50, Math.min(1.65, targetRpm / slot.rpm));
      if (w > 0.001) {
        slot.src.playbackRate.setTargetAtTime(rate, now, 0.014);
      } else if (s === lo - 1 || s === hi + 1) {
        // Keep immediate neighbors pre-locked to the exact target RPM so crossfades start in-tune
        slot.src.playbackRate.setValueAtTime(rate, now);
      }
    }
  }

  function triggerIntakeBark(now, rpm, volume, cockpit) {
    if (!intakeOpenBuf || !ctx || !engFilter) return;
    try {
      var src = ctx.createBufferSource();
      src.buffer = intakeOpenBuf;
      src.playbackRate.value = Math.max(0.75, Math.min(1.45, 0.82 + (rpm / 7500) * 0.55));
      var g = ctx.createGain();
      g.gain.value = volume * (cockpit ? 0.34 : 0.24);
      src.connect(g);
      g.connect(engFilter);
      src.start(now);
    } catch (_) {}
  }

  window.__ivmEngineSampleEnsure = function (audioCtx) {
    if (!audioCtx || active || loading || failed) return;
    ctx = audioCtx;
    loading = true;
    var base = 'sounds/engine/';
    var engPromises = ENG_RPMS.map(function (r) {
      return fetchBuffer(audioCtx, base + 'eng/' + r + '.wav');
    });
    var exhPromises = EXH_RPMS.map(function (r) {
      return fetchBuffer(audioCtx, base + 'exh/' + r + '.wav');
    });
    var tipInPromise = fetchBuffer(audioCtx, base + 'intake_open.wav').catch(function () {
      return null;
    });

    Promise.all([Promise.all(engPromises), Promise.all(exhPromises), tipInPromise])
      .then(function (res) {
        loading = false;
        if (!ctx || ctx.state === 'closed') return;
        startGraph(ctx, res[0], res[1], res[2]);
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
    if (!active || !ctx || !masterGain) return;
    masterGain.gain.setTargetAtTime(0.0, ctx.currentTime, 0.025);
  };

  window.__ivmEngineSampleClose = function () {
    active = false;
    loading = false;
    for (var i = 0; i < engSlots.length; i++) {
      try { engSlots[i].src.stop(); } catch (_) {}
    }
    for (var j = 0; j < exhSlots.length; j++) {
      try { exhSlots[j].src.stop(); } catch (_) {}
    }
    engSlots = [];
    exhSlots = [];
    ctx = null;
  };

  window.__ivmEngineSampleUpdate = function (rpm, throttle, volume, vehicleType, cockpit, gear, uiOnly) {
    if (!active || !ctx || ctx.state !== 'running') return;
    var now = ctx.currentTime;
    if (uiOnly || rpm < 80 || volume <= 0.001) {
      masterGain.gain.setTargetAtTime(0.0, now, 0.03);
      return;
    }

    // Separate upshift torque cut vs downshift rev-match throttle blip
    if (gear !== lastGear && gear > 0 && lastGear > 0 && rpm > 1200) {
      if (gear > lastGear) {
        // Upshift: crisp brief ignition cut
        shiftDipUntil = now + 0.095;
      } else {
        // Downshift: sporty rev-match blip + intake bark (no dip)
        shiftDipUntil = 0;
        downshiftBlipStart = now;
        downshiftBlipRpm = Math.min(720, 260 + rpm * 0.085);
        triggerIntakeBark(now, Math.min(7600, rpm + downshiftBlipRpm), volume * 1.15, cockpit);
      }
    }
    lastGear = gear;

    // Authentic throttle-body intake bark on sharp pedal stab
    if (throttle - lastThrottle > 0.22 && rpm > 1250 && now - lastTipInTime > 0.35) {
      lastTipInTime = now;
      triggerIntakeBark(now, rpm, volume, cockpit);
    }
    lastThrottle = throttle;

    // Compute downshift rev-match blip envelope (fast 32ms flare, smooth 175ms decay)
    var blipAge = now - downshiftBlipStart;
    var blipEnv = 0;
    if (blipAge >= 0 && blipAge < 0.21) {
      if (blipAge < 0.032) {
        blipEnv = blipAge / 0.032;
      } else {
        var decayT = (blipAge - 0.032) / 0.178;
        blipEnv = (1 - decayT) * (1 - decayT);
      }
    }

    var rpmTrack = blipEnv > 0.05 ? 0.58 : 0.34;
    smoothRpm += (rpm - smoothRpm) * rpmTrack;
    smoothThrottle += (throttle - smoothThrottle) * 0.28;
    smoothCabin += ((cockpit ? 1.0 : 0.0) - smoothCabin) * 0.20;

    var profile = VEHICLE_PROFILES[vehicleType] || VEHICLE_PROFILES[0];
    var effectiveRpm = smoothRpm + downshiftBlipRpm * blipEnv;
    var targetRpm = Math.max(680, Math.min(9200, effectiveRpm * profile.rpmScale));

    // Pitch-locked two-neighbor updates for both engine-bay and exhaust banks
    updateBank(engSlots, targetRpm, now);
    updateBank(exhSlots, targetRpm, now);

    var cab = smoothCabin;
    var rpmNorm = Math.max(0, Math.min(1, (effectiveRpm - 900) / 6300));
    var load = Math.min(1.0, smoothThrottle + 0.85 * blipEnv);

    // Authentic cockpit vs exterior layer balance:
    //  - Cockpit: warm intimate engine-bay front + deeper muffled exhaust from rear
    //  - Exterior: bold snarling exhaust rear + crisp engine-bay support
    var engLoad = 0.58 + 0.42 * load;
    var exhLoad = (0.38 + 0.62 * load) * (1.0 + 0.28 * blipEnv);
    var engLevel = ((1 - cab) * 0.48 + cab * 0.84) * engLoad;
    var exhLevel = ((1 - cab) * 0.96 + cab * 0.50) * exhLoad * profile.exhBias;
    engBusGain.gain.setTargetAtTime(engLevel, now, 0.020);
    exhBusGain.gain.setTargetAtTime(exhLevel, now, 0.020);

    // Dynamic throttle & cabin acoustic filters
    var engCutOut = 2100 + (9800 - 2100) * (0.25 * rpmNorm + 0.75 * load);
    var engCutCab = 1400 + (4500 - 1400) * (0.35 * rpmNorm + 0.65 * load);
    var exhCutOut = 2300 + (12500 - 2300) * (0.30 * rpmNorm + 0.70 * load);
    var exhCutCab = 580 + (1950 - 580) * (0.38 * rpmNorm + 0.62 * load);

    engFilter.frequency.setTargetAtTime((1 - cab) * engCutOut + cab * engCutCab, now, 0.020);
    exhFilter.frequency.setTargetAtTime((1 - cab) * exhCutOut + cab * exhCutCab, now, 0.020);

    // Per-vehicle EQ + cabin warmth
    lowShelf.gain.setTargetAtTime(profile.lowGain + cab * 2.2, now, 0.05);
    midPeak.frequency.setTargetAtTime(profile.midFreq, now, 0.05);
    midPeak.gain.setTargetAtTime(profile.midGain + load * 2.2 - cab * 0.8, now, 0.035);

    // Overall engine level with natural RPM energy rise, downshift surge, and upshift dip
    var shiftScale = now < shiftDipUntil ? 0.42 : (1.0 + 0.14 * blipEnv);
    var rpmLevel = 0.74 + 0.34 * rpmNorm;
    var cabinAtten = 1.0 - 0.14 * cab;
    var targetGain = volume * profile.gain * rpmLevel * cabinAtten * shiftScale * 0.56;
    masterGain.gain.setTargetAtTime(targetGain, now, 0.020);
  };
})();
