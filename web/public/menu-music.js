/**
 * Original 8-bit chiptune street-racing menu music synthesizer (Web Audio API).
 *
 * Inspired by classic early-2000s underground street-racing menu vibes (~101 BPM,
 * F# Phrygian dark groove, booming 8-bit 808 sub-bass, 25% pulse lead riff,
 * fast 12.5% pulse chord arpeggiator, and crispy LFSR-style hi-hat/clap beats).
 *
 * Zero external files, zero copyright issues, smooth fade-in on menus and
 * smooth fade-out the instant gameplay driving starts.
 */
(function () {
  var BPM = 101;
  var STEP_SEC = 60 / BPM / 4; // 16th-note (~148.5ms)
  var TOTAL_STEPS = 256;       // 16 bars x 16 sixteenth-notes (~38s loop)

  var ctx = null;
  var masterGain = null;
  var masterFilter = null;
  var pulse25Wave = null;
  var pulse12Wave = null;
  var noiseBuf = null;

  var schedulerId = null;
  var nextStepTime = 0;
  var currentStep = 0;
  var wantPlaying = false;
  var targetVolume = 0.8;

  // MIDI note to Hz
  function midiHz(note) {
    return 440 * Math.pow(2, (note - 69) / 12);
  }

  // Build authentic NES-style 25% and 12.5% duty-cycle pulse PeriodicWaves
  function makePulseWave(audioCtx, duty) {
    var harmonics = 28;
    var real = new Float32Array(harmonics + 1);
    var imag = new Float32Array(harmonics + 1);
    for (var n = 1; n <= harmonics; n++) {
      imag[n] = (2 / (n * Math.PI)) * Math.sin(n * Math.PI * duty);
    }
    return audioCtx.createPeriodicWave(real, imag, { disableNormalization: false });
  }

  // 8-bit stepped LFSR-style noise buffer for crispy chiptune drums
  function make8BitNoise(audioCtx) {
    var sr = audioCtx.sampleRate;
    var len = Math.floor(sr * 0.5);
    var buf = audioCtx.createBuffer(1, len, sr);
    var out = buf.getChannelData(0);
    var lfsr = 0x7FFF;
    var hold = 0;
    var step = Math.max(1, Math.floor(sr / 14000)); // retro metallic sample-and-hold crunch
    for (var i = 0; i < len; i++) {
      if (i % step === 0) {
        var bit = ((lfsr >> 0) ^ (lfsr >> 1)) & 1;
        lfsr = (lfsr >> 1) | (bit << 14);
        hold = (lfsr & 1) ? 0.85 : -0.85;
      }
      out[i] = hold;
    }
    return buf;
  }

  // --- Original 16-Bar Underground Street-Racer 8-Bit Composition (F# Phrygian) ---
  // Notes: F#1=30, G1=31, A1=33, B1=35, C#2=37, D2=38, E2=40
  //        F#3=54, G3=55, A3=57, B3=59, C#4=61, D4=62, E4=64
  //        F#4=66, G4=67, A4=69, B4=71, C#5=73, D5=74, E5=76, F#5=78

  // 2-bar lead hook motif A (32 steps): iconic dark syncopated bounce
  var LEAD_A = [
    66, 0,  66, 67,  66, 0,  61, 0,   66, 0,  67, 66,  64, 0,  61, 0,
    66, 0,  66, 67,  69, 0,  67, 66,  61, 0,  0,  64,  66, 0,  0,  0
  ];
  // 2-bar lead hook motif B (32 steps): climbing street-racer answer + high tag
  var LEAD_B = [
    66, 0,  67, 69,  73, 0,  71, 69,  67, 0,  66, 67,  66, 0,  61, 0,
    73, 0,  74, 73,  71, 0,  69, 67,  66, 0,  61, 64,  66, 0,  0,  0
  ];
  // 2-bar gritty garage breakdown stabs (bars 9-12)
  var LEAD_BREAK = [
    54, 0,  0,  55,  54, 0,  0,  0,   54, 0,  57, 0,   55, 0,  54, 0,
    54, 0,  0,  61,  62, 0,  61, 0,   59, 0,  57, 55,  54, 0,  0,  0
  ];
  // 2-bar high-energy climax lead (bars 13-16)
  var LEAD_CLIMAX = [
    78, 0,  78, 79,  78, 0,  73, 0,   78, 0,  79, 78,  76, 0,  73, 0,
    78, 0,  76, 74,  73, 0,  71, 69,  67, 66, 64, 61,  66, 0,  0,  0
  ];

  // 2-bar 808 sub-bass pattern (syncopated crunk bounce!)
  var BASS_PATTERN = [
    30, 0,  0,  30,  0,  0,  30, 0,   31, 0,  0,  30,  0,  0,  28, 0,
    30, 0,  0,  30,  0,  0,  37, 0,   38, 0,  37, 0,   35, 0,  31, 0
  ];

  // 2-bar 8-bit drum grid: K=kick, S=clap/snare, H=closed hat, O=open hat, R=rapid hat roll
  var DRUM_KICK = [
    1, 0, 0, 1,  0, 0, 1, 0,  0, 0, 1, 0,  0, 0, 0, 0,
    1, 0, 0, 1,  0, 0, 1, 0,  0, 0, 1, 0,  0, 1, 0, 0
  ];
  var DRUM_SNARE = [
    0, 0, 0, 0,  1, 0, 0, 0,  0, 0, 0, 0,  1, 0, 0, 0,
    0, 0, 0, 0,  1, 0, 0, 0,  0, 0, 0, 0,  1, 0, 0, 1
  ];
  var DRUM_HAT = [
    1, 0, 1, 0,  1, 0, 1, 1,  1, 0, 1, 0,  1, 1, 2, 1,
    1, 0, 1, 0,  1, 0, 1, 1,  1, 0, 1, 1,  2, 1, 2, 1
  ];

  // Chord roots per bar for the 12.5% pulse arpeggiator (F#m -> G -> F#m -> C#m/Em feel)
  var ARP_CHORDS = [
    [54, 57, 61, 66], // F#m
    [55, 59, 62, 67], // G (Phrygian bII!)
    [54, 57, 61, 66], // F#m
    [52, 55, 59, 64]  // Em
  ];

  function playLead(time, midi, durSteps, accent, isHigh) {
    var osc = ctx.createOscillator();
    osc.setPeriodicWave(pulse25Wave);
    var freq = midiHz(midi);
    osc.frequency.setValueAtTime(freq, time);

    // Classic subtle NES vibrato on longer notes
    var dur = durSteps * STEP_SEC;
    if (durSteps >= 2) {
      var lfo = ctx.createOscillator();
      var lfoG = ctx.createGain();
      lfo.frequency.value = 6.2;
      lfoG.gain.value = freq * 0.011;
      lfo.connect(lfoG);
      lfoG.connect(osc.frequency);
      lfo.start(time + 0.06);
      lfo.stop(time + dur + 0.02);
    }

    var g = ctx.createGain();
    var peak = (isHigh ? 0.14 : 0.18) * (accent ? 1.15 : 0.92);
    g.gain.setValueAtTime(0.0001, time);
    g.gain.linearRampToValueAtTime(peak, time + 0.006);
    g.gain.exponentialRampToValueAtTime(peak * 0.55, time + Math.min(0.08, dur * 0.5));
    g.gain.exponentialRampToValueAtTime(0.0001, time + dur);

    osc.connect(g);
    g.connect(masterFilter);
    osc.start(time);
    osc.stop(time + dur + 0.02);
  }

  function playArp(time, midi, gainScale) {
    var osc = ctx.createOscillator();
    osc.setPeriodicWave(pulse12Wave);
    osc.frequency.setValueAtTime(midiHz(midi), time);

    var g = ctx.createGain();
    var peak = 0.075 * gainScale;
    g.gain.setValueAtTime(0.0001, time);
    g.gain.linearRampToValueAtTime(peak, time + 0.004);
    g.gain.exponentialRampToValueAtTime(0.0001, time + STEP_SEC * 0.85);

    osc.connect(g);
    g.connect(masterFilter);
    osc.start(time);
    osc.stop(time + STEP_SEC);
  }

  function playBass808(time, midi, durSteps) {
    var freq = midiHz(midi);
    var dur = durSteps * STEP_SEC;

    // 8-bit triangle body + warm sub sine punch
    var osc = ctx.createOscillator();
    osc.type = 'triangle';
    osc.frequency.setValueAtTime(freq * 1.45, time);
    osc.frequency.exponentialRampToValueAtTime(freq, time + 0.038);

    var sub = ctx.createOscillator();
    sub.type = 'sine';
    sub.frequency.setValueAtTime(freq * 2.1, time);
    sub.frequency.exponentialRampToValueAtTime(freq, time + 0.048);

    var g = ctx.createGain();
    g.gain.setValueAtTime(0.0001, time);
    g.gain.linearRampToValueAtTime(0.36, time + 0.005);
    g.gain.exponentialRampToValueAtTime(0.18, time + Math.min(0.14, dur * 0.45));
    g.gain.exponentialRampToValueAtTime(0.0001, time + dur);

    var subG = ctx.createGain();
    subG.gain.value = 0.55;

    osc.connect(g);
    sub.connect(subG);
    subG.connect(g);
    g.connect(masterFilter);

    osc.start(time);
    sub.start(time);
    osc.stop(time + dur + 0.02);
    sub.stop(time + dur + 0.02);
  }

  function playKick(time) {
    var osc = ctx.createOscillator();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(148, time);
    osc.frequency.exponentialRampToValueAtTime(42, time + 0.068);

    var g = ctx.createGain();
    g.gain.setValueAtTime(0.42, time);
    g.gain.exponentialRampToValueAtTime(0.0001, time + 0.14);

    osc.connect(g);
    g.connect(masterFilter);
    osc.start(time);
    osc.stop(time + 0.16);
  }

  function playClapSnare(time) {
    // Layered retro crunk clap + 8-bit snare snap
    var offsets = [0, 0.014, 0.028];
    for (var i = 0; i < offsets.length; i++) {
      var src = ctx.createBufferSource();
      src.buffer = noiseBuf;

      var bp = ctx.createBiquadFilter();
      bp.type = 'bandpass';
      bp.frequency.value = i === 2 ? 1850 : 2400;
      bp.Q.value = 1.1;

      var g = ctx.createGain();
      var peak = i === 2 ? 0.24 : 0.14;
      var len = i === 2 ? 0.13 : 0.032;
      var t0 = time + offsets[i];
      g.gain.setValueAtTime(peak, t0);
      g.gain.exponentialRampToValueAtTime(0.0001, t0 + len);

      src.connect(bp);
      bp.connect(g);
      g.connect(masterFilter);
      src.start(t0);
      src.stop(t0 + len + 0.01);
    }
    var body = ctx.createOscillator();
    body.type = 'triangle';
    body.frequency.setValueAtTime(215, time);
    body.frequency.exponentialRampToValueAtTime(115, time + 0.055);
    var bg = ctx.createGain();
    bg.gain.setValueAtTime(0.20, time);
    bg.gain.exponentialRampToValueAtTime(0.0001, time + 0.065);
    body.connect(bg);
    bg.connect(masterFilter);
    body.start(time);
    body.stop(time + 0.08);
  }

  function playHat(time, accent) {
    var src = ctx.createBufferSource();
    src.buffer = noiseBuf;

    var hp = ctx.createBiquadFilter();
    hp.type = 'highpass';
    hp.frequency.value = 6200;

    var g = ctx.createGain();
    var dur = accent === 2 ? 0.075 : 0.032;
    g.gain.setValueAtTime(accent === 2 ? 0.11 : 0.075, time);
    g.gain.exponentialRampToValueAtTime(0.0001, time + dur);

    src.connect(hp);
    hp.connect(g);
    g.connect(masterFilter);
    src.start(time);
    src.stop(time + dur + 0.01);
  }

  function scheduleStep(step, time) {
    var bar = Math.floor(step / 16);        // 0..15
    var inTwoBars = step % 32;              // 0..31
    var inBar = step % 16;                  // 0..15

    // Pick section lead pattern
    var leadArr;
    var isHigh = false;
    if (bar < 4) leadArr = (bar < 2) ? LEAD_A : LEAD_B;
    else if (bar < 8) leadArr = (bar < 6) ? LEAD_A : LEAD_B;
    else if (bar < 12) leadArr = LEAD_BREAK;
    else { leadArr = (bar < 14) ? LEAD_CLIMAX : LEAD_B; isHigh = (bar < 14); }

    var note = leadArr[inTwoBars];
    if (note > 0) {
      // Sustain across following 0 steps up to 3 steps max
      var dur = 1;
      while (dur < 3 && (inTwoBars + dur) < 32 && leadArr[inTwoBars + dur] === 0) dur++;
      playLead(time, note, dur, (inBar % 4 === 0), isHigh);
    }

    // 8-bit rapid chord arpeggio (bars 4-7 and 12-15 for dynamic arrangement)
    if ((bar >= 4 && bar < 8) || bar >= 12) {
      var chord = ARP_CHORDS[bar % 4];
      var arpNote = chord[step % 4] + (bar >= 12 ? 12 : 0);
      playArp(time, arpNote, bar >= 12 ? 1.0 : 0.85);
    }

    // Booming 808 bass
    var bass = BASS_PATTERN[inTwoBars];
    if (bass > 0) {
      var bDur = 1;
      while (bDur < 4 && (inTwoBars + bDur) < 32 && BASS_PATTERN[inTwoBars + bDur] === 0) bDur++;
      playBass808(time, bass, bDur);
    }

    // Drums
    if (DRUM_KICK[inTwoBars]) playKick(time);
    if (DRUM_SNARE[inTwoBars]) playClapSnare(time);
    // Bar 15 turnaround snare roll into bar 0
    if (bar === 15 && inBar >= 12) {
      playClapSnare(time);
      if (inBar === 14 || inBar === 15) playClapSnare(time + STEP_SEC * 0.5);
    }
    var hat = DRUM_HAT[inTwoBars];
    if (hat > 0) {
      playHat(time, hat);
      // Signature crunk 32nd-note hi-hat stutter on bar turnaround
      if (hat === 2 && (bar % 2 === 1)) {
        playHat(time + STEP_SEC * 0.5, 1);
      }
    }
  }

  function tickScheduler() {
    if (!ctx || ctx.state !== 'running' || !wantPlaying || document.hidden) return;
    var horizon = ctx.currentTime + 0.14;
    if (nextStepTime < ctx.currentTime - 0.05) {
      nextStepTime = ctx.currentTime + 0.02;
    }
    while (nextStepTime < horizon) {
      scheduleStep(currentStep, nextStepTime);
      nextStepTime += STEP_SEC;
      currentStep = (currentStep + 1) % TOTAL_STEPS;
    }
  }

  function ensureNodes(audioCtx) {
    if (!audioCtx || masterGain) return;
    ctx = audioCtx;
    pulse25Wave = makePulseWave(audioCtx, 0.25);
    pulse12Wave = makePulseWave(audioCtx, 0.125);
    noiseBuf = make8BitNoise(audioCtx);

    masterFilter = audioCtx.createBiquadFilter();
    masterFilter.type = 'lowpass';
    masterFilter.frequency.value = 7800;
    masterFilter.Q.value = 0.65;

    masterGain = audioCtx.createGain();
    masterGain.gain.value = 0.0;

    masterFilter.connect(masterGain);
    masterGain.connect(audioCtx.destination);

    if (!schedulerId) {
      schedulerId = setInterval(tickScheduler, 40);
    }
  }

  document.addEventListener('visibilitychange', function () {
    if (!ctx || !masterGain) return;
    if (document.hidden) {
      masterGain.gain.setTargetAtTime(0.0, ctx.currentTime, 0.05);
    } else if (wantPlaying && ctx.state === 'running') {
      nextStepTime = ctx.currentTime + 0.04;
      masterGain.gain.setTargetAtTime(targetVolume * 0.28, ctx.currentTime, 0.18);
    }
  });

  window.__ivmMenuMusicEnsure = function (audioCtx) {
    if (!audioCtx) return;
    ensureNodes(audioCtx);
  };

  window.__ivmMenuMusicUpdate = function (inMenu, volume) {
    targetVolume = Math.max(0, Math.min(1, typeof volume === 'number' ? volume : targetVolume));
    wantPlaying = Boolean(inMenu) && targetVolume > 0.001;
    if (!ctx || !masterGain || ctx.state !== 'running') return;
    var now = ctx.currentTime;
    if (wantPlaying && !document.hidden) {
      if (nextStepTime < now - 0.1) nextStepTime = now + 0.03;
      masterGain.gain.setTargetAtTime(targetVolume * 0.28, now, 0.16);
    } else {
      masterGain.gain.setTargetAtTime(0.0, now, 0.09);
    }
  };

  window.__ivmMenuMusicClose = function () {
    wantPlaying = false;
    if (schedulerId) {
      clearInterval(schedulerId);
      schedulerId = null;
    }
    masterGain = null;
    masterFilter = null;
    ctx = null;
  };
})();
