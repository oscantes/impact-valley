/**
 * Streaming menu & garage soundtrack player routed through Web Audio.
 * Track: "Neon Laser Horizon" by Kevin MacLeod (incompetech.com), CC BY 4.0.
 * Fades in smoothly across main/garage/settings menus and cuts out during driving,
 * pause menu, replay, or when the tab is hidden.
 */
(function () {
  var TRACK_URL = 'sounds/music/menu_theme.mp3';
  var MAX_GAIN = 0.42;

  var ctx = null;
  var audioEl = null;
  var sourceNode = null;
  var masterGain = null;
  var wantPlaying = false;
  var targetVolume = 0.6;
  var pauseTimer = null;
  var playPending = false;

  function ensureNodes(audioCtx) {
    if (!audioCtx || masterGain) return;
    ctx = audioCtx;

    audioEl = new Audio();
    audioEl.src = TRACK_URL;
    audioEl.loop = true;
    audioEl.preload = 'auto';
    audioEl.crossOrigin = 'anonymous';

    masterGain = audioCtx.createGain();
    masterGain.gain.value = 0.0;
    masterGain.connect(audioCtx.destination);

    try {
      sourceNode = audioCtx.createMediaElementSource(audioEl);
      sourceNode.connect(masterGain);
    } catch (_) {
      // Fallback to direct element volume if MediaElementSource fails
      sourceNode = null;
    }
  }

  function clearPauseTimer() {
    if (pauseTimer) {
      clearTimeout(pauseTimer);
      pauseTimer = null;
    }
  }

  function startPlayback() {
    if (!audioEl || !audioEl.paused || playPending) return;
    playPending = true;
    try {
      var p = audioEl.play();
      if (p && typeof p.then === 'function') {
        p.then(function () {
          playPending = false;
        }, function () {
          playPending = false;
        });
      } else {
        playPending = false;
      }
    } catch (_) {
      playPending = false;
    }
  }

  function schedulePause() {
    if (pauseTimer || !audioEl || audioEl.paused) return;
    pauseTimer = setTimeout(function () {
      pauseTimer = null;
      if ((!wantPlaying || document.hidden) && audioEl && !audioEl.paused) {
        try { audioEl.pause(); } catch (_) {}
      }
    }, 360);
  }

  document.addEventListener('visibilitychange', function () {
    if (!ctx || !masterGain) return;
    if (document.hidden) {
      masterGain.gain.setTargetAtTime(0.0, ctx.currentTime, 0.06);
      schedulePause();
    } else if (wantPlaying && ctx.state === 'running') {
      clearPauseTimer();
      startPlayback();
      masterGain.gain.setTargetAtTime(targetVolume * MAX_GAIN, ctx.currentTime, 0.14);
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
      clearPauseTimer();
      startPlayback();
      if (sourceNode) {
        masterGain.gain.setTargetAtTime(targetVolume * MAX_GAIN, now, 0.10);
      } else if (audioEl) {
        audioEl.volume = targetVolume * MAX_GAIN;
      }
    } else {
      if (sourceNode) {
        masterGain.gain.setTargetAtTime(0.0, now, 0.08);
      } else if (audioEl) {
        audioEl.volume = 0;
      }
      schedulePause();
    }
  };

  window.__ivmMenuMusicClose = function () {
    wantPlaying = false;
    clearPauseTimer();
    if (audioEl) {
      try { audioEl.pause(); } catch (_) {}
      audioEl.src = '';
      audioEl = null;
    }
    sourceNode = null;
    masterGain = null;
    ctx = null;
  };
})();
