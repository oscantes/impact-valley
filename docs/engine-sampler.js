/**
 * High-quality multi-layer Web Audio sampler for Impact Valley Web:
 *  - Engine: 11 exact-RPM engine-bay loops (1169-7880 RPM) + 10 exact-RPM exhaust loops
 *    (1144-8909 RPM) + throttle tip-in intake bark (MIT-licensed ATG-Simulator / Streiter_V12).
 *  - Turbo Spool & Blow-Off Valve / Race Flutter: CC0 recording sliced into seamless spool loop
 *    + crisp BOV vent one-shot.
 *  - Exhaust Pops & Bangs: CC0 real car antilag & supercar flame exhaust recordings,
 *    sliced into 8 overrun pops + 4 heavy bangs and shaped through an exhaust-pipe bus,
 *    triggered 1:1 with the simulation's physical afterfire events and 3D tailpipe flames.
 *  - Tires: Seamless 32kHz real asphalt tire squeal loop (CC-BY 3.0 qubodup) + CC0 gravel skid
 *    loop, replacing harsh synthetic white-noise skid hiss.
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
  var turboActive = false;
  var tireActive = false;
  var failed = false;

  // Engine graph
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

  // Turbo & BOV graph
  var turboSpoolSrc = null;
  var turboSpoolFilter = null;
  var turboSpoolHp = null;
  var turboSpoolPresence = null;
  var turboSpoolGain = null;
  var turboBovBuf = null;
  var lastBovTime = 0;
  var peakSpoolRecent = 0;

  // Backfire samples (8 real antilag pops + 4 deep flame bangs) & exhaust-pipe bus
  var backfirePopBufs = [];
  var backfireBangBufs = [];
  var lastPopIndex = -1;
  var lastBangIndex = -1;
  var backfireBusIn = null;
  var backfireBody = null;
  var backfireSlapGain = null;
  var backfireMasterGain = null;

  // Tire squeal & gravel scrub graph
  var tireSquealSrc = null;
  var tireSquealHp = null;
  var tireSquealLp = null;
  var tireSquealGain = null;
  var tireGravelSrc = null;
  var tireGravelLp = null;
  var tireGravelGain = null;

  // Runtime state
  var lastGear = 1;
  var lastThrottle = 0;
  var lastTipInTime = 0;
  var shiftDipUntil = 0;
  var downshiftBlipStart = -10;
  var downshiftBlipRpm = 0;
  var smoothRpm = 900;
  var smoothThrottle = 0;
  var smoothCabin = 0;
  var smoothSpool = 0;
  var currentVolume = 0.8;
  var currentVehicleType = 0;
  var currentCockpit = false;
  var currentUiOnly = true;

  function clamp(v, lo, hi) { return v < lo ? lo : v > hi ? hi : v; }
  function smoothstep(lo, hi, x) {
    var t = clamp((x - lo) / Math.max(1e-5, hi - lo), 0, 1);
    return t * t * (3 - 2 * t);
  }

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

  /** Extracts [startSec, endSec] and crossfades tail->head into a seamless loop buffer. */
  function sliceSeamlessLoop(audioCtx, srcBuf, startSec, endSec, xfadeSec, targetRms) {
    var sr = srcBuf.sampleRate;
    var chCount = srcBuf.numberOfChannels;
    var i0 = Math.max(0, Math.min(srcBuf.length - 512, Math.floor(startSec * sr)));
    var i1 = Math.max(i0 + 512, Math.min(srcBuf.length, Math.floor(endSec * sr)));
    var bodyLen = i1 - i0;
    var fade = Math.min(Math.floor(xfadeSec * sr), Math.floor(bodyLen * 0.25));
    var outLen = Math.max(256, bodyLen - fade);
    var outBuf = audioCtx.createBuffer(chCount, outLen, sr);

    var sumSq = 0;
    var n = 0;
    for (var c = 0; c < chCount; c++) {
      var s = srcBuf.getChannelData(c);
      for (var i = 0; i < outLen; i++) {
        var v = s[i0 + i];
        sumSq += v * v;
        n++;
      }
    }
    var rms = Math.sqrt(sumSq / Math.max(1, n));
    var scale = rms > 0.0005 ? Math.min(4.0, targetRms / rms) : 1.0;

    for (var ch = 0; ch < chCount; ch++) {
      var src = srcBuf.getChannelData(ch);
      var dst = outBuf.getChannelData(ch);
      for (var j = 0; j < fade; j++) {
        var t = j / fade;
        var wIn = Math.sin(t * Math.PI * 0.5);
        var wOut = Math.cos(t * Math.PI * 0.5);
        dst[j] = (src[i0 + j] * wIn + src[i0 + outLen + j] * wOut) * scale;
      }
      for (var k = fade; k < outLen; k++) {
        dst[k] = src[i0 + k] * scale;
      }
    }
    return outBuf;
  }

  /** Extracts a tight one-shot starting just before the peak inside [winStart, winEnd]. */
  function sliceTightTransient(audioCtx, srcBuf, winStartSec, winEndSec, durSec, peakNorm) {
    var sr = srcBuf.sampleRate;
    var chCount = srcBuf.numberOfChannels;
    var s0 = Math.max(0, Math.min(srcBuf.length - 256, Math.floor(winStartSec * sr)));
    var s1 = Math.max(s0 + 256, Math.min(srcBuf.length, Math.floor(winEndSec * sr)));
    var mono0 = srcBuf.getChannelData(0);

    // Find peak inside window, then back up ~8ms to capture exact sharp attack onset
    var peakIdx = s0;
    var peakVal = 0;
    for (var i = s0; i < s1; i++) {
      var a = Math.abs(mono0[i]);
      if (a > peakVal) { peakVal = a; peakIdx = i; }
    }
    var onset = Math.max(0, peakIdx - Math.floor(0.008 * sr));
    var outLen = Math.max(256, Math.min(Math.floor(durSec * sr), srcBuf.length - onset));
    var outBuf = audioCtx.createBuffer(chCount, outLen, sr);
    var scale = peakVal > 0.002 ? Math.min(3.0, peakNorm / peakVal) : 1.0;
    var attack = Math.min(Math.floor(0.003 * sr), outLen >> 2);
    var tailStart = Math.floor(outLen * 0.30);

    for (var ch = 0; ch < chCount; ch++) {
      var src = srcBuf.getChannelData(ch);
      var dst = outBuf.getChannelData(ch);
      for (var k = 0; k < outLen; k++) {
        var env = 1.0;
        if (k < attack) {
          env = k / Math.max(1, attack);
        } else if (k > tailStart) {
          var u = (k - tailStart) / Math.max(1, outLen - tailStart);
          env = (1 - u) * (1 - u);
        }
        dst[k] = src[onset + k] * scale * env;
      }
    }
    return outBuf;
  }

  /** Extracts a clean one-shot [startSec, endSec] with smooth fade-in and fade-out. */
  function sliceOneShot(audioCtx, srcBuf, startSec, endSec, fadeInSec, fadeOutSec, peakNorm) {
    var sr = srcBuf.sampleRate;
    var chCount = srcBuf.numberOfChannels;
    var s0 = Math.max(0, Math.min(srcBuf.length - 256, Math.floor(startSec * sr)));
    var s1 = Math.max(s0 + 256, Math.min(srcBuf.length, Math.floor(endSec * sr)));
    var outLen = s1 - s0;
    var outBuf = audioCtx.createBuffer(chCount, outLen, sr);

    var peakVal = 0;
    for (var c = 0; c < chCount; c++) {
      var d = srcBuf.getChannelData(c);
      for (var i = 0; i < outLen; i++) {
        var a = Math.abs(d[s0 + i]);
        if (a > peakVal) peakVal = a;
      }
    }
    var scale = peakVal > 0.002 ? Math.min(3.0, peakNorm / peakVal) : 1.0;
    var fIn = Math.min(Math.floor(fadeInSec * sr), outLen >> 2);
    var fOut = Math.min(Math.floor(fadeOutSec * sr), outLen >> 1);

    for (var ch = 0; ch < chCount; ch++) {
      var src = srcBuf.getChannelData(ch);
      var dst = outBuf.getChannelData(ch);
      for (var k = 0; k < outLen; k++) {
        var env = 1.0;
        if (k < fIn) env = k / Math.max(1, fIn);
        else if (k > outLen - fOut) env = (outLen - k) / Math.max(1, fOut);
        dst[k] = src[s0 + k] * scale * env;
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

  function startEngineGraph(audioCtx, engRaw, exhRaw, tipInRaw) {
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

  function startTurboGraph(audioCtx, turboRaw) {
    if (!turboRaw) return;
    // In turbo_bov.mp3 (5.27s): 1.55s-2.40s is the active turbo spool whine,
    // and ~2.45s-3.35s is the real crisp blow-off valve vent!
    var spoolLoop = sliceSeamlessLoop(audioCtx, turboRaw, 1.62, 2.38, 0.14, 0.34);
    turboBovBuf = sliceTightTransient(audioCtx, turboRaw, 2.32, 3.18, 0.80, 0.96);

    turboSpoolHp = audioCtx.createBiquadFilter();
    turboSpoolHp.type = 'highpass';
    turboSpoolHp.frequency.value = 380;
    turboSpoolHp.Q.value = 0.7;

    turboSpoolPresence = audioCtx.createBiquadFilter();
    turboSpoolPresence.type = 'peaking';
    turboSpoolPresence.frequency.value = 2400;
    turboSpoolPresence.Q.value = 1.0;
    turboSpoolPresence.gain.value = 6.5;

    turboSpoolFilter = audioCtx.createBiquadFilter();
    turboSpoolFilter.type = 'lowpass';
    turboSpoolFilter.frequency.value = 7200;
    turboSpoolFilter.Q.value = 0.75;

    turboSpoolGain = audioCtx.createGain();
    turboSpoolGain.gain.value = 0.0;

    turboSpoolSrc = audioCtx.createBufferSource();
    turboSpoolSrc.buffer = spoolLoop;
    turboSpoolSrc.loop = true;
    turboSpoolSrc.connect(turboSpoolHp);
    turboSpoolHp.connect(turboSpoolPresence);
    turboSpoolPresence.connect(turboSpoolFilter);
    turboSpoolFilter.connect(turboSpoolGain);
    turboSpoolGain.connect(audioCtx.destination);
    turboSpoolSrc.start(0);
    turboActive = true;
  }

  /** Extracts a pre-aligned fixed-stride slot [slotIndex * slotSec, +activeSec] with edge de-click. */
  function sliceFixedSlot(audioCtx, srcBuf, slotIndex, slotSec, activeSec) {
    var sr = srcBuf.sampleRate;
    var chCount = srcBuf.numberOfChannels;
    var s0 = Math.max(0, Math.min(srcBuf.length - 64, Math.floor(slotIndex * slotSec * sr)));
    var outLen = Math.max(64, Math.min(Math.floor(activeSec * sr), srcBuf.length - s0));
    var outBuf = audioCtx.createBuffer(chCount, outLen, sr);
    var fOut = Math.min(Math.floor(0.020 * sr), outLen >> 2);
    for (var ch = 0; ch < chCount; ch++) {
      var src = srcBuf.getChannelData(ch);
      var dst = outBuf.getChannelData(ch);
      for (var k = 0; k < outLen; k++) {
        var env = k > outLen - fOut ? (outLen - k) / Math.max(1, fOut) : 1.0;
        dst[k] = src[s0 + k] * env;
      }
    }
    return outBuf;
  }

  function makeExhaustSatCurve() {
    var curve = new Float32Array(1024);
    var drive = 1.35;
    var norm = Math.tanh(drive);
    for (var i = 0; i < 1024; i++) {
      var x = (i / 511.5) - 1;
      curve[i] = Math.tanh(x * drive) / norm;
    }
    return curve;
  }

  function startBackfireSamples(audioCtx, popsRaw, bangsRaw) {
    backfirePopBufs = [];
    backfireBangBufs = [];
    if (popsRaw) {
      var popSlots = Math.floor((popsRaw.duration + 0.02) / 0.50);
      for (var i = 0; i < popSlots; i++) {
        backfirePopBufs.push(sliceFixedSlot(audioCtx, popsRaw, i, 0.50, 0.46));
      }
    }
    if (bangsRaw) {
      var bangSlots = Math.floor((bangsRaw.duration + 0.02) / 0.65);
      for (var j = 0; j < bangSlots; j++) {
        backfireBangBufs.push(sliceFixedSlot(audioCtx, bangsRaw, j, 0.65, 0.60));
      }
    }

    backfireBusIn = audioCtx.createGain();
    backfireBusIn.gain.value = 1.0;

    backfireBody = audioCtx.createBiquadFilter();
    backfireBody.type = 'peaking';
    backfireBody.frequency.value = 140;
    backfireBody.Q.value = 0.85;
    backfireBody.gain.value = 3.5;

    var shaper = audioCtx.createWaveShaper();
    shaper.curve = makeExhaustSatCurve();

    backfireMasterGain = audioCtx.createGain();
    backfireMasterGain.gain.value = 1.0;

    // Subtle outdoor asphalt/pipe slapback reflection (~42ms) for exterior depth without hall reverb
    var slapDelay = audioCtx.createDelay(0.15);
    slapDelay.delayTime.value = 0.042;
    var slapLp = audioCtx.createBiquadFilter();
    slapLp.type = 'lowpass';
    slapLp.frequency.value = 1350;
    backfireSlapGain = audioCtx.createGain();
    backfireSlapGain.gain.value = 0.16;

    backfireBusIn.connect(backfireBody);
    backfireBody.connect(shaper);
    shaper.connect(backfireMasterGain);
    shaper.connect(slapDelay);
    slapDelay.connect(slapLp);
    slapLp.connect(backfireSlapGain);
    backfireSlapGain.connect(backfireMasterGain);
    backfireMasterGain.connect(audioCtx.destination);
  }

  function startTireGraph(audioCtx, squealRaw, gravelRaw) {
    if (!squealRaw) return;
    var squealLoop = prepareLoopBuffer(audioCtx, squealRaw, 0.25);

    tireSquealHp = audioCtx.createBiquadFilter();
    tireSquealHp.type = 'highpass';
    tireSquealHp.frequency.value = 340;
    tireSquealHp.Q.value = 0.65;

    tireSquealLp = audioCtx.createBiquadFilter();
    tireSquealLp.type = 'lowpass';
    tireSquealLp.frequency.value = 5500;
    tireSquealLp.Q.value = 0.70;

    tireSquealGain = audioCtx.createGain();
    tireSquealGain.gain.value = 0.0;

    tireSquealSrc = audioCtx.createBufferSource();
    tireSquealSrc.buffer = squealLoop;
    tireSquealSrc.loop = true;
    tireSquealSrc.connect(tireSquealHp);
    tireSquealHp.connect(tireSquealLp);
    tireSquealLp.connect(tireSquealGain);
    tireSquealGain.connect(audioCtx.destination);
    tireSquealSrc.start(0);

    if (gravelRaw) {
      var gravelLoop = sliceSeamlessLoop(audioCtx, gravelRaw, 0.08, Math.min(1.02, gravelRaw.duration - 0.05), 0.14, 0.24);
      tireGravelLp = audioCtx.createBiquadFilter();
      tireGravelLp.type = 'lowpass';
      tireGravelLp.frequency.value = 2600;
      tireGravelGain = audioCtx.createGain();
      tireGravelGain.gain.value = 0.0;

      tireGravelSrc = audioCtx.createBufferSource();
      tireGravelSrc.buffer = gravelLoop;
      tireGravelSrc.loop = true;
      tireGravelSrc.connect(tireGravelLp);
      tireGravelLp.connect(tireGravelGain);
      tireGravelGain.connect(audioCtx.destination);
      tireGravelSrc.start(0);
    }
    tireActive = true;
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
        slot.src.playbackRate.setValueAtTime(rate, now);
      }
    }
  }

  function triggerIntakeBark(now, rpm, volume, cockpit) {
    if (!intakeOpenBuf || !ctx || !engFilter) return;
    try {
      var src = ctx.createBufferSource();
      src.buffer = intakeOpenBuf;
      src.playbackRate.value = clamp(0.82 + (rpm / 7500) * 0.55, 0.75, 1.45);
      var g = ctx.createGain();
      g.gain.value = volume * (cockpit ? 0.34 : 0.24);
      src.connect(g);
      g.connect(engFilter);
      src.start(now);
    } catch (_) {}
  }

  function triggerTurboBov(now, spool, turboLevel, volume, cockpit) {
    if (!turboBovBuf || !ctx || volume <= 0.001) return;
    if (now - lastBovTime < 0.24) return;
    lastBovTime = now;

    function spawnVent(delay, gainScale, rateOffset) {
      try {
        var src = ctx.createBufferSource();
        src.buffer = turboBovBuf;
        var baseRate = 0.88 + 0.055 * turboLevel + 0.18 * spool + rateOffset;
        src.playbackRate.value = clamp(baseRate, 0.72, 1.58);

        var lp = ctx.createBiquadFilter();
        lp.type = 'lowpass';
        lp.frequency.value = cockpit ? 5800 : 12000;
        lp.Q.value = 0.7;

        var g = ctx.createGain();
        var level = volume * (0.48 + 0.085 * turboLevel) * clamp(spool, 0.35, 1.0)
          * (cockpit ? 0.86 : 1.0) * gainScale;
        g.gain.value = level;

        src.connect(lp);
        lp.connect(g);
        g.connect(ctx.destination);
        src.start(now + delay);
      } catch (_) {}
    }

    // Primary crisp BOV vent
    spawnVent(0, 1.0, 0);
    // Stage 4-5 high-boost race turbos add iconic subtle compressor flutter repeats
    if (turboLevel >= 4 && spool > 0.42) {
      spawnVent(0.078, 0.52, 0.06);
      spawnVent(0.152, 0.26, 0.11);
    }
  }

  function pickNonRepeating(bufs, lastIdx) {
    var idx = Math.floor(Math.random() * bufs.length);
    if (idx === lastIdx && bufs.length > 1) {
      idx = (idx + 1 + Math.floor(Math.random() * (bufs.length - 1))) % bufs.length;
    }
    return idx;
  }

  window.__ivmExhaustBackfire = function (intensity) {
    if (!ctx || ctx.state !== 'running' || currentUiOnly || currentVolume <= 0.001 || !backfireBusIn) return;
    var heavy = intensity >= 0.68 && backfireBangBufs.length > 0;
    var primaryBuf = null;
    if (heavy) {
      lastBangIndex = pickNonRepeating(backfireBangBufs, lastBangIndex);
      primaryBuf = backfireBangBufs[lastBangIndex];
    } else if (backfirePopBufs.length > 0) {
      lastPopIndex = pickNonRepeating(backfirePopBufs, lastPopIndex);
      primaryBuf = backfirePopBufs[lastPopIndex];
    } else if (backfireBangBufs.length > 0) {
      lastBangIndex = pickNonRepeating(backfireBangBufs, lastBangIndex);
      primaryBuf = backfireBangBufs[lastBangIndex];
    }
    if (!primaryBuf) return;

    try {
      var now = ctx.currentTime;
      var mag = clamp(intensity, 0.20, 1.0);
      var archPitch = currentVehicleType === 1 ? 0.85 : (currentVehicleType === 2 ? 1.04 : 0.95);
      var bodyFreq = currentVehicleType === 1 ? 110 : (currentVehicleType === 2 ? 168 : 138);
      if (backfireBody) {
        backfireBody.frequency.setTargetAtTime(bodyFreq, now, 0.02);
        backfireBody.gain.setTargetAtTime(currentCockpit ? 4.5 : 3.2, now, 0.02);
      }
      if (backfireSlapGain) {
        backfireSlapGain.gain.setTargetAtTime(currentCockpit ? 0.02 : 0.16, now, 0.02);
      }
      if (backfireMasterGain) {
        backfireMasterGain.gain.setTargetAtTime(1.0, now, 0.01);
      }

      function spawnShot(buf, delay, gainScale, pitchScale, cutHz) {
        var src = ctx.createBufferSource();
        src.buffer = buf;
        var jitter = 0.92 + Math.random() * 0.18;
        src.playbackRate.value = clamp(archPitch * pitchScale * jitter, 0.72, 1.26);

        var lp = ctx.createBiquadFilter();
        lp.type = 'lowpass';
        lp.frequency.value = cutHz;
        lp.Q.value = 0.72;

        var g = ctx.createGain();
        g.gain.value = gainScale;

        src.connect(lp);
        lp.connect(g);
        g.connect(backfireBusIn);
        src.start(now + delay);
      }

      var baseGain = currentVolume * (heavy ? 0.56 : 0.36) * (0.48 + 0.58 * mag)
        * (currentCockpit ? 0.72 : 1.0);
      var cutHz = currentCockpit
        ? (heavy ? 1350 : 1050)
        : ((heavy ? 4200 : 2500) + mag * 700);
      spawnShot(primaryBuf, 0, baseGain, 1.0, cutHz);

      // High-intensity ignition-cut bangs occasionally crackle with a tight secondary tail pop
      if (heavy && mag >= 0.85 && backfirePopBufs.length > 0) {
        lastPopIndex = pickNonRepeating(backfirePopBufs, lastPopIndex);
        var echoDelay = 0.055 + Math.random() * 0.032;
        spawnShot(backfirePopBufs[lastPopIndex], echoDelay, baseGain * 0.36, 1.06, cutHz * 0.88);
      }
    } catch (_) {}
  };

  window.__ivmEngineSampleEnsure = function (audioCtx) {
    if (!audioCtx || active || loading || failed) return;
    ctx = audioCtx;
    loading = true;
    var engBase = 'sounds/engine/';
    var sfxBase = 'sounds/sfx/';

    var engPromises = ENG_RPMS.map(function (r) {
      return fetchBuffer(audioCtx, engBase + 'eng/' + r + '.wav');
    });
    var exhPromises = EXH_RPMS.map(function (r) {
      return fetchBuffer(audioCtx, engBase + 'exh/' + r + '.wav');
    });
    var tipInPromise = fetchBuffer(audioCtx, engBase + 'intake_open.wav').catch(function () { return null; });

    // Load engine core bank
    Promise.all([Promise.all(engPromises), Promise.all(exhPromises), tipInPromise])
      .then(function (res) {
        loading = false;
        if (!ctx || ctx.state === 'closed') return;
        startEngineGraph(ctx, res[0], res[1], res[2]);
      })
      .catch(function () {
        loading = false;
        failed = true;
      });

    // Load turbo/BOV, exhaust backfire, and tire samples independently so each activates as soon as ready
    fetchBuffer(audioCtx, sfxBase + 'turbo_bov.mp3')
      .then(function (buf) { if (ctx && ctx.state !== 'closed') startTurboGraph(ctx, buf); })
      .catch(function () {});

    Promise.all([
      fetchBuffer(audioCtx, sfxBase + 'backfire_pops.wav').catch(function () { return null; }),
      fetchBuffer(audioCtx, sfxBase + 'backfire_bangs.wav').catch(function () { return null; })
    ]).then(function (pair) {
      if (ctx && ctx.state !== 'closed') startBackfireSamples(ctx, pair[0], pair[1]);
    });

    Promise.all([
      fetchBuffer(audioCtx, sfxBase + 'tire_squeal.wav').catch(function () { return null; }),
      fetchBuffer(audioCtx, sfxBase + 'tire_gravel.mp3').catch(function () { return null; })
    ]).then(function (pair) {
      if (ctx && ctx.state !== 'closed') startTireGraph(ctx, pair[0], pair[1]);
    });
  };

  window.__ivmEngineSampleActive = function () {
    return active && ctx && ctx.state === 'running';
  };

  window.__ivmTurboSampleActive = function () {
    return turboActive && ctx && ctx.state === 'running';
  };

  window.__ivmTireSampleActive = function () {
    return tireActive && ctx && ctx.state === 'running';
  };

  window.__ivmEngineSampleMute = function () {
    currentUiOnly = true;
    if (!ctx) return;
    var now = ctx.currentTime;
    if (masterGain) masterGain.gain.setTargetAtTime(0.0, now, 0.025);
    if (turboSpoolGain) turboSpoolGain.gain.setTargetAtTime(0.0, now, 0.025);
    if (tireSquealGain) tireSquealGain.gain.setTargetAtTime(0.0, now, 0.025);
    if (tireGravelGain) tireGravelGain.gain.setTargetAtTime(0.0, now, 0.025);
    if (backfireMasterGain) backfireMasterGain.gain.setTargetAtTime(0.0, now, 0.02);
  };

  window.__ivmEngineSampleClose = function () {
    active = false;
    turboActive = false;
    tireActive = false;
    loading = false;
    for (var i = 0; i < engSlots.length; i++) { try { engSlots[i].src.stop(); } catch (_) {} }
    for (var j = 0; j < exhSlots.length; j++) { try { exhSlots[j].src.stop(); } catch (_) {} }
    try { if (turboSpoolSrc) turboSpoolSrc.stop(); } catch (_) {}
    try { if (tireSquealSrc) tireSquealSrc.stop(); } catch (_) {}
    try { if (tireGravelSrc) tireGravelSrc.stop(); } catch (_) {}
    engSlots = [];
    exhSlots = [];
    backfirePopBufs = [];
    backfireBangBufs = [];
    backfireBusIn = null;
    backfireBody = null;
    backfireSlapGain = null;
    backfireMasterGain = null;
    turboSpoolSrc = null;
    tireSquealSrc = null;
    tireGravelSrc = null;
    ctx = null;
  };

  window.__ivmEngineSampleUpdate = function (
      rpm, throttle, volume, vehicleType, cockpit, gear, uiOnly,
      turboLevel, turboSpool, speedKmh, tireSlip, handbrake, brake, offroad, roadWetness) {
    currentVolume = volume;
    currentVehicleType = vehicleType || 0;
    currentCockpit = Boolean(cockpit);
    currentUiOnly = Boolean(uiOnly);
    if (!ctx || ctx.state !== 'running') return;
    var now = ctx.currentTime;

    var silent = uiOnly || volume <= 0.001;
    if (silent) {
      if (masterGain) masterGain.gain.setTargetAtTime(0.0, now, 0.03);
      if (turboSpoolGain) turboSpoolGain.gain.setTargetAtTime(0.0, now, 0.03);
      if (tireSquealGain) tireSquealGain.gain.setTargetAtTime(0.0, now, 0.03);
      if (tireGravelGain) tireGravelGain.gain.setTargetAtTime(0.0, now, 0.03);
      return;
    }

    turboLevel = turboLevel || 0;
    turboSpool = turboLevel > 0 ? clamp(turboSpool || 0, 0, 1) : 0;
    speedKmh = Math.abs(speedKmh || 0);
    tireSlip = clamp(tireSlip || 0, 0, 1);
    handbrake = clamp(handbrake || 0, 0, 1);
    brake = clamp(brake || 0, 0, 1);
    offroad = clamp(offroad || 0, 0, 1);
    roadWetness = clamp(roadWetness || 0, 0, 1);

    smoothCabin += ((cockpit ? 1.0 : 0.0) - smoothCabin) * 0.20;
    smoothSpool += (turboSpool - smoothSpool) * 0.24;
    if (smoothSpool > peakSpoolRecent) {
      peakSpoolRecent = smoothSpool;
    } else {
      peakSpoolRecent *= 0.965;
    }

    // 1. Sampled Engine (Dual Engine-Bay + Exhaust + Downshift Blip)
    if (active && masterGain) {
      if (rpm < 80) {
        masterGain.gain.setTargetAtTime(0.0, now, 0.03);
      } else {
        if (gear !== lastGear && gear > 0 && lastGear > 0 && rpm > 1200) {
          if (gear > lastGear) {
            shiftDipUntil = now + 0.095;
            if (turboActive && turboLevel > 0 && peakSpoolRecent > 0.18) {
              triggerTurboBov(now, peakSpoolRecent, turboLevel, volume, cockpit);
              peakSpoolRecent = 0;
            }
          } else {
            shiftDipUntil = 0;
            downshiftBlipStart = now;
            downshiftBlipRpm = Math.min(720, 260 + rpm * 0.085);
            triggerIntakeBark(now, Math.min(7600, rpm + downshiftBlipRpm), volume * 1.15, cockpit);
          }
        }
        lastGear = gear;

        // Trigger real BOV on throttle lift-off under boost (works for both keyboard AND smooth gamepad triggers)
        if (turboActive && turboLevel > 0 && peakSpoolRecent > 0.18
            && (smoothThrottle - throttle > 0.18 || (throttle < 0.08 && smoothThrottle > 0.24))) {
          triggerTurboBov(now, peakSpoolRecent, turboLevel, volume, cockpit);
          peakSpoolRecent = 0;
        }

        // Authentic throttle-body intake bark on sharp pedal stab
        if (throttle - lastThrottle > 0.22 && rpm > 1250 && now - lastTipInTime > 0.35) {
          lastTipInTime = now;
          triggerIntakeBark(now, rpm, volume, cockpit);
        }
        lastThrottle = throttle;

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

        var profile = VEHICLE_PROFILES[vehicleType] || VEHICLE_PROFILES[0];
        var effectiveRpm = smoothRpm + downshiftBlipRpm * blipEnv;
        var targetRpm = clamp(effectiveRpm * profile.rpmScale, 680, 9200);

        updateBank(engSlots, targetRpm, now);
        updateBank(exhSlots, targetRpm, now);

        var cab = smoothCabin;
        var rpmNorm = clamp((effectiveRpm - 900) / 6300, 0, 1);
        var load = Math.min(1.0, smoothThrottle + 0.85 * blipEnv);

        var engLoad = 0.58 + 0.42 * load;
        var exhLoad = (0.38 + 0.62 * load) * (1.0 + 0.28 * blipEnv);
        var engLevel = ((1 - cab) * 0.48 + cab * 0.84) * engLoad;
        var exhLevel = ((1 - cab) * 0.96 + cab * 0.50) * exhLoad * profile.exhBias;
        engBusGain.gain.setTargetAtTime(engLevel, now, 0.020);
        exhBusGain.gain.setTargetAtTime(exhLevel, now, 0.020);

        var engCutOut = 2100 + (9800 - 2100) * (0.25 * rpmNorm + 0.75 * load);
        var engCutCab = 1400 + (4500 - 1400) * (0.35 * rpmNorm + 0.65 * load);
        var exhCutOut = 2300 + (12500 - 2300) * (0.30 * rpmNorm + 0.70 * load);
        var exhCutCab = 580 + (1950 - 580) * (0.38 * rpmNorm + 0.62 * load);

        engFilter.frequency.setTargetAtTime((1 - cab) * engCutOut + cab * engCutCab, now, 0.020);
        exhFilter.frequency.setTargetAtTime((1 - cab) * exhCutOut + cab * exhCutCab, now, 0.020);

        lowShelf.gain.setTargetAtTime(profile.lowGain + cab * 2.2, now, 0.05);
        midPeak.frequency.setTargetAtTime(profile.midFreq, now, 0.05);
        midPeak.gain.setTargetAtTime(profile.midGain + load * 2.2 - cab * 0.8, now, 0.035);

        var shiftScale = now < shiftDipUntil ? 0.42 : (1.0 + 0.14 * blipEnv);
        var rpmLevel = 0.74 + 0.34 * rpmNorm;
        var cabinAtten = 1.0 - 0.14 * cab;
        var targetGain = volume * profile.gain * rpmLevel * cabinAtten * shiftScale * 0.56;
        masterGain.gain.setTargetAtTime(targetGain, now, 0.020);
      }
    }

    // 2. Sampled Turbo Spool Whine (clearly audible in both cockpit & exterior)
    if (turboActive && turboSpoolSrc && turboSpoolGain) {
      if (turboLevel > 0 && smoothSpool > 0.015 && rpm > 80) {
        var rpmF = clamp((smoothRpm - 1200) / 6200, 0, 1);
        var spoolRate = clamp(0.68 + 0.58 * smoothSpool + 0.26 * rpmF + 0.035 * turboLevel, 0.62, 1.65);
        turboSpoolSrc.playbackRate.setTargetAtTime(spoolRate, now, 0.03);
        var spoolCut = (1 - smoothCabin) * (6200 + 4200 * smoothSpool)
          + smoothCabin * (3600 + 2600 * smoothSpool);
        turboSpoolFilter.frequency.setTargetAtTime(spoolCut, now, 0.035);
        var spoolGain = volume * Math.pow(smoothSpool, 0.85)
          * (0.42 + 0.085 * turboLevel) * (1 - 0.14 * smoothCabin);
        turboSpoolGain.gain.setTargetAtTime(spoolGain, now, 0.03);
      } else {
        turboSpoolGain.gain.setTargetAtTime(0.0, now, 0.04);
      }
    }

    // 3. Sampled Asphalt Tire Squeal & Gravel Scrub (Zero Hiss)
    if (tireActive && tireSquealSrc && tireSquealGain) {
      var speedGate = smoothstep(5, 34, speedKmh);
      var rawSlip = Math.max(tireSlip, 0.58 * handbrake * smoothstep(8, 28, speedKmh));
      var skid = smoothstep(0.15, 0.88, rawSlip) * speedGate * (1 - 0.82 * offroad);
      if (skid > 0.005) {
        var wetSoften = 1 - 0.48 * roadWetness;
        var sqRate = clamp(0.82 + 0.26 * clamp(speedKmh / 140, 0, 1)
          + 0.09 * skid - 0.06 * roadWetness, 0.72, 1.24);
        tireSquealSrc.playbackRate.setTargetAtTime(sqRate, now, 0.035);
        var sqCut = ((1 - smoothCabin) * (6200 + 2800 * skid)
          + smoothCabin * (2100 + 1100 * skid)) * (1 - 0.25 * roadWetness);
        tireSquealLp.frequency.setTargetAtTime(sqCut, now, 0.035);
        var sqGain = volume * Math.pow(skid, 1.1) * wetSoften
          * (1 - 0.34 * smoothCabin) * 0.42;
        tireSquealGain.gain.setTargetAtTime(sqGain, now, 0.025);
      } else {
        tireSquealGain.gain.setTargetAtTime(0.0, now, 0.045);
      }

      if (tireGravelSrc && tireGravelGain) {
        var gravelMotion = offroad * smoothstep(6, 55, speedKmh) * (0.45 + 0.55 * Math.max(tireSlip, handbrake));
        if (gravelMotion > 0.01) {
          var grRate = clamp(0.76 + 0.38 * clamp(speedKmh / 110, 0, 1), 0.70, 1.28);
          tireGravelSrc.playbackRate.setTargetAtTime(grRate, now, 0.04);
          var grCut = (1 - smoothCabin) * 3800 + smoothCabin * 1450;
          tireGravelLp.frequency.setTargetAtTime(grCut, now, 0.04);
          var grGain = volume * gravelMotion * (1 - 0.38 * smoothCabin) * 0.34;
          tireGravelGain.gain.setTargetAtTime(grGain, now, 0.035);
        } else {
          tireGravelGain.gain.setTargetAtTime(0.0, now, 0.05);
        }
      }
    }
  };
})();
