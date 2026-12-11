package com.impactvalley.web;

import com.impactvalley.mobile.FlexbodyMeshLoader;
import com.impactvalley.mobile.GameController;
import com.impactvalley.mobile.HudOverlay;
import com.impactvalley.mobile.VehicleCatalog;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/** Browser entry point hosting the shared GameController on WebGL 2 + HTML5 2D Canvas. */
public final class WebApp implements GameController.Host {
    private static WebApp instance;

    private final JSObject glCanvas;
    private final JSObject hudCanvas;
    private final WebGlApi glApi;
    private final WebUiCanvas uiCanvas;
    private final WebAudioEngine audio;
    private final GameController controller;
    private final WebMultiplayerBridge multiplayer;

    private int pixelWidth = 1;
    private int pixelHeight = 1;
    private int safeLeftPx = -1;
    private int safeTopPx = -1;
    private int safeRightPx = -1;
    private int safeBottomPx = -1;
    private boolean hudDirty = true;
    private boolean glDirty = true;
    private boolean continuousRender;
    private boolean drivingUiHintActive;
    private boolean glContextLost;
    private double lastShiftVibrateMs;
    private double lastImpactVibrateMs;
    private final FlexbodyMeshLoader.Pack[] cachedFlexbodies = new FlexbodyMeshLoader.Pack[VehicleCatalog.COUNT];
    private final boolean[] flexbodyRequested = new boolean[VehicleCatalog.COUNT];

    public static void main(String[] args) {
        JSObject glCanvas = jsGetElement("gl-canvas");
        JSObject hudCanvas = jsGetElement("hud-canvas");
        if (glCanvas == null || hudCanvas == null) {
            jsShowError("Canvas elements missing from index.html.");
            return;
        }
        JSObject glCtx = jsGetWebGL2Context(glCanvas);
        if (glCtx == null) {
            jsShowError("WebGL 2 is not available in this browser or device.");
            return;
        }
        JSObject hudCtx = jsGet2DContext(hudCanvas);
        if (hudCtx == null) {
            jsShowError("HTML5 2D Canvas context is unavailable.");
            return;
        }
        try {
            instance = new WebApp(glCanvas, hudCanvas, glCtx, hudCtx);
            instance.start();
        } catch (Throwable t) {
            jsShowError("Failed to initialize Impact Valley: " + t.getMessage());
            throw t;
        }
    }

    private WebApp(JSObject glCanvas, JSObject hudCanvas, JSObject glCtx, JSObject hudCtx) {
        this.glCanvas = glCanvas;
        this.hudCanvas = hudCanvas;
        this.glApi = new WebGlApi(glCtx);
        this.uiCanvas = new WebUiCanvas(hudCtx);
        this.audio = new WebAudioEngine();
        WebPreferences prefs = new WebPreferences();
        if (prefs.getString("control_mode", null) == null) {
            if (jsIsIosOrAndroid()) {
                prefs.putInt("control_mode", HudOverlay.CONTROLS_TILT);
            } else if (!jsHasTouchScreen()) {
                prefs.putInt("control_mode", HudOverlay.CONTROLS_KEYBOARD);
            }
        }
        this.controller = new GameController(
                glApi, audio, prefs, this,
                "WEBGL 2  \u2022  MULTIPLAYER",
                "FULLSCREEN", "TOGGLE FULLSCREEN");
        String buildRev = jsBuildRevision();
        if (buildRev != null && !buildRev.isEmpty()) {
            this.controller.overlay.setRevisionBadge(buildRev);
        }
        this.multiplayer = new WebMultiplayerBridge(this.controller);
    }

    private void start() {
        updateViewportSize();
        controller.renderer.onSurfaceCreated();
        for (int i = 0; i < cachedFlexbodies.length; i++) {
            if (cachedFlexbodies[i] != null) {
                controller.renderer.queueFlexbodyPack(i, cachedFlexbodies[i]);
            }
        }
        controller.renderer.onSurfaceChanged(pixelWidth, pixelHeight);
        controller.onResume();
        hudDirty = true;
        glDirty = true;

        jsRegisterHandlers(
                glCanvas,
                hudCanvas,
                this::onResize,
                this::onPointerDown,
                this::onPointerMove,
                this::onPointerUp,
                this::onPointerCancel,
                this::onKeyDown,
                this::onKeyUp,
                this::onVisibilityHidden,
                this::onVisibilityVisible,
                this::onDeviceTilt,
                this::onGamepadStatus,
                this::onGamepadAnalog,
                this::onGamepadButton,
                this::onGamepadButtonUp,
                this::onContextLost,
                this::onContextRestored,
                this::onAnimationFrame);
        jsRegisterHudRedraw(() -> { hudDirty = true; });
        jsSyncTiltMode(controller.overlay.getControlMode() == HudOverlay.CONTROLS_TILT);
        jsHideLoading();
        startFlexbodyDownloads();
    }

    private void startFlexbodyDownloads() {
        int active = VehicleCatalog.clampId(controller.simulation.car.vehicleType);
        requestFlexbody(active);
        for (int i = 0; i < VehicleCatalog.COUNT; i++) {
            if (i != active) requestFlexbody(i);
        }
    }

    private void requestFlexbody(int type) {
        if (type < 0 || type >= VehicleCatalog.COUNT || flexbodyRequested[type]) return;
        flexbodyRequested[type] = true;
        String url = VehicleCatalog.get(type).meshPath;
        jsFetchBinary(url, data -> {
            if (data == null) return;
            int len = data.getLength();
            if (len < 48) return;
            byte[] bytes = new byte[len];
            for (int i = 0; i < len; i++) bytes[i] = data.get(i);
            FlexbodyMeshLoader.Pack pack = FlexbodyMeshLoader.parse(bytes);
            if (pack != null) {
                cachedFlexbodies[type] = pack;
                controller.renderer.queueFlexbodyPack(type, pack);
                glDirty = true;
            }
        });
    }

    private void updateViewportSize() {
        float dpr = Math.max(1f, Math.min(2f, jsDevicePixelRatio()));
        int cssW = Math.max(1, jsViewportWidth());
        int cssH = Math.max(1, jsViewportHeight());
        int nextW = Math.max(1, Math.round(cssW * dpr));
        int nextH = Math.max(1, Math.round(cssH * dpr));
        int nextSafeL = Math.round(jsSafeInset("--sal") * dpr);
        int nextSafeT = Math.round(jsSafeInset("--sat") * dpr);
        int nextSafeR = Math.round(jsSafeInset("--sar") * dpr);
        int nextSafeB = Math.round(jsSafeInset("--sab") * dpr);
        boolean sizeChanged = nextW != pixelWidth || nextH != pixelHeight;
        boolean insetsChanged = nextSafeL != safeLeftPx || nextSafeT != safeTopPx
                || nextSafeR != safeRightPx || nextSafeB != safeBottomPx;
        if (!sizeChanged && !insetsChanged) return;
        safeLeftPx = nextSafeL;
        safeTopPx = nextSafeT;
        safeRightPx = nextSafeR;
        safeBottomPx = nextSafeB;
        controller.overlay.setSafeInsets(safeLeftPx, safeTopPx, safeRightPx, safeBottomPx);
        if (sizeChanged) {
            pixelWidth = nextW;
            pixelHeight = nextH;
            jsSetCanvasSize(glCanvas, pixelWidth, pixelHeight);
            jsSetCanvasSize(hudCanvas, pixelWidth, pixelHeight);
            controller.renderer.onSurfaceChanged(pixelWidth, pixelHeight);
            glDirty = true;
        }
        hudDirty = true;
    }

    private void onResize() {
        updateViewportSize();
    }

    private void onPointerDown(int pointerId, float cssX, float cssY) {
        audio.unlockFromUserGesture();
        controller.notifyUserInput();
        float scaleX = pixelWidth / (float) Math.max(1, jsViewportWidth());
        float scaleY = pixelHeight / (float) Math.max(1, jsViewportHeight());
        controller.overlay.onPointerDown(pointerId, cssX * scaleX, cssY * scaleY,
                pixelWidth, pixelHeight);
        hudDirty = true;
    }

    private void onPointerMove(int pointerId, float cssX, float cssY) {
        controller.notifyUserInput();
        float scaleX = pixelWidth / (float) Math.max(1, jsViewportWidth());
        float scaleY = pixelHeight / (float) Math.max(1, jsViewportHeight());
        controller.overlay.onPointerMove(pointerId, cssX * scaleX, cssY * scaleY,
                pixelWidth, pixelHeight);
        hudDirty = true;
    }

    private void onPointerUp(int pointerId) {
        controller.overlay.onPointerUp(pointerId);
        hudDirty = true;
    }

    private void onPointerCancel() {
        controller.overlay.onPointerCancel();
        hudDirty = true;
    }

    private boolean onKeyDown(String code, boolean repeat, boolean ctrlKey) {
        audio.unlockFromUserGesture();
        if (controller.onRawKeyDown(code, repeat, ctrlKey)) {
            hudDirty = true;
            return true;
        }
        if ("KeyF".equals(code) && !repeat && !ctrlKey) {
            jsToggleFullscreen();
            return true;
        }
        return false;
    }

    private boolean onKeyUp(String code) {
        return controller.onRawKeyUp(code);
    }

    private void onVisibilityHidden() {
        jsSetWakeLock(false);
        controller.pauseForInterruption();
        hudDirty = true;
    }

    private void onVisibilityVisible() {
        if (continuousRender) jsSetWakeLock(true);
    }

    private void onContextLost() {
        glContextLost = true;
    }

    private void onContextRestored() {
        glContextLost = false;
        glApi.resetHandles();
        controller.renderer.onSurfaceCreated();
        for (int i = 0; i < cachedFlexbodies.length; i++) {
            if (cachedFlexbodies[i] != null) {
                controller.renderer.queueFlexbodyPack(i, cachedFlexbodies[i]);
            }
        }
        controller.renderer.onSurfaceChanged(pixelWidth, pixelHeight);
        glDirty = true;
        hudDirty = true;
    }

    private void onDeviceTilt(float steer) {
        if (controller.overlay.getControlMode() != HudOverlay.CONTROLS_TILT) return;
        controller.overlay.setTiltSteer(Math.max(-1f, Math.min(1f, steer)));
    }

    private void onGamepadStatus(boolean connected, String name) {
        controller.setGamepadConnected(connected, name);
        jsUpdateGamepadHint(connected);
        hudDirty = true;
    }

    private void onGamepadAnalog(float steer, float leftY, float throttle, float brake,
                                 float handbrake, float orbitX, float orbitY) {
        controller.setGamepadAnalog(steer, throttle, brake, handbrake, orbitX, orbitY);
        controller.setGamepadLeftY(leftY);
        if (controller.overlay.isOnSettings()) {
            hudDirty = true;
        }
    }

    private void onGamepadButton(int button) {
        audio.unlockFromUserGesture();
        if (controller.onGamepadButtonDown(button)) {
            hudDirty = true;
        }
    }

    private void onGamepadButtonUp(int button) {
        if (controller.onGamepadButtonUp(button)) {
            hudDirty = true;
        }
    }

    private void onAnimationFrame(double timestampMs) {
        jsPollGamepad();
        long frameNanos = (long) (timestampMs * 1_000_000.0);
        controller.tick(frameNanos);
        syncDrivingUiHint();
        multiplayer.tick(timestampMs);
        if (!glContextLost && (continuousRender || glDirty)) {
            if (controller.isSceneRendering()) {
                controller.renderer.onDrawFrame();
            }
            glDirty = false;
        }
        audio.pump();
        if (hudDirty || continuousRender) {
            uiCanvas.clear(pixelWidth, pixelHeight);
            controller.overlay.draw(uiCanvas, pixelWidth, pixelHeight);
            hudDirty = false;
        }
    }

    private static int mapKeyCode(String code) {
        if (code == null) return GameController.KEY_NONE;
        switch (code) {
            case "KeyA":
            case "ArrowLeft": return GameController.KEY_LEFT;
            case "KeyD":
            case "ArrowRight": return GameController.KEY_RIGHT;
            case "KeyW":
            case "ArrowUp": return GameController.KEY_UP;
            case "KeyS":
            case "ArrowDown": return GameController.KEY_DOWN;
            case "Space": return GameController.KEY_SPACE;
            case "KeyE": return GameController.KEY_E;
            case "KeyQ": return GameController.KEY_Q;
            case "KeyC": return GameController.KEY_C;
            case "KeyV": return GameController.KEY_V;
            case "KeyR": return GameController.KEY_R;
            case "KeyT": return GameController.KEY_T;
            case "KeyI": return GameController.KEY_I;
            case "BracketLeft": return GameController.KEY_BRACKET_LEFT;
            case "BracketRight": return GameController.KEY_BRACKET_RIGHT;
            case "KeyP": return GameController.KEY_P;
            case "Escape": return GameController.KEY_ESCAPE;
            default: return GameController.KEY_NONE;
        }
    }

    private void syncDrivingUiHint() {
        boolean driving = controller.overlay.isDriving();
        if (driving != drivingUiHintActive) {
            drivingUiHintActive = driving;
            jsUpdateDrivingUiHint(driving);
        }
    }

    @Override
    public void onSceneRenderingChanged(boolean continuous) {
        this.continuousRender = continuous;
        this.glDirty = true;
        this.hudDirty = true;
        syncDrivingUiHint();
        jsSetWakeLock(continuous);
    }

    @Override
    public void onHapticGearShift(int newGear) {
        double now = jsNowMs();
        if (now - lastShiftVibrateMs < 95.0) return;
        lastShiftVibrateMs = now;
        jsVibratePulse(14);
        jsRumbleGamepad(35, 0.25f, 0.08f);
    }

    @Override
    public void onHapticImpact(float strength) {
        double now = jsNowMs();
        if (now - lastImpactVibrateMs < 115.0) return;
        lastImpactVibrateMs = now;
        if (strength < 0.36f) {
            jsVibratePulse(22);
        } else if (strength < 0.70f) {
            jsVibratePattern(36, 18, 24);
        } else {
            jsVibratePattern(65, 22, 48);
        }
        int rumbleMs = Math.round(90f + strength * 210f);
        float weak = Math.min(1f, 0.25f + strength * 0.75f);
        float strong = Math.min(1f, strength * strength * 0.95f + 0.12f);
        jsRumbleGamepad(rumbleMs, weak, strong);
    }

    @Override
    public void onTiltModeSelected() {
        jsSyncTiltMode(true);
        jsRequestTiltPermission();
    }

    @Override
    public void onControlModeChanged(int mode) {
        jsSyncTiltMode(mode == HudOverlay.CONTROLS_TILT);
    }

    @Override
    public boolean onGamepadQuickChat(int button) {
        return multiplayer != null && multiplayer.onGamepadQuickChat(button);
    }

    @Override
    public void requestRender() {
        this.glDirty = true;
    }

    @Override
    public void requestOverlayRedraw() {
        this.hudDirty = true;
    }

    @Override
    public void onExitRequested() {
        jsToggleFullscreen();
    }

    @Override
    public void onMultiplayerRequested() {
        if (multiplayer != null) multiplayer.openModal();
    }

    @Override
    public void onHostMapChanged(int mapId) {
        if (multiplayer != null) multiplayer.notifyLocalMapChanged(mapId);
    }

    @Override
    public void onHostTrafficEnabledChanged(boolean enabled) {
        if (multiplayer != null) multiplayer.notifyLocalTrafficEnabled(enabled);
    }

    @JSFunctor interface VoidCallback extends JSObject { void run(); }
    @JSFunctor interface PointerCallback extends JSObject { void run(int id, float x, float y); }
    @JSFunctor interface IntCallback extends JSObject { void run(int id); }
    @JSFunctor interface KeyDownCallback extends JSObject { boolean run(String code, boolean repeat, boolean ctrlKey); }
    @JSFunctor interface KeyUpCallback extends JSObject { boolean run(String code); }
    @JSFunctor interface FloatCallback extends JSObject { void run(float value); }
    @JSFunctor interface GamepadStatusCallback extends JSObject { void run(boolean connected, String name); }
    @JSFunctor interface GamepadAnalogCallback extends JSObject {
        void run(float steer, float leftY, float throttle, float brake, float handbrake, float orbitX, float orbitY);
    }
    @JSFunctor interface FrameCallback extends JSObject { void run(double timestampMs); }

    @JSBody(params = {"id"}, script = "return document.getElementById(id);")
    private static native JSObject jsGetElement(String id);

    @JSBody(params = {"canvas"},
            script = "return canvas.getContext('webgl2', { alpha: false, antialias: true, depth: true, powerPreference: 'high-performance' });")
    private static native JSObject jsGetWebGL2Context(JSObject canvas);

    @JSBody(params = {"canvas"}, script = "return canvas.getContext('2d');")
    private static native JSObject jsGet2DContext(JSObject canvas);

    @JSBody(script = "return typeof window.__ivmBuildRev === 'string' ? window.__ivmBuildRev : '';")
    private static native String jsBuildRevision();

    @JSBody(script = "return window.devicePixelRatio || 1;")
    private static native float jsDevicePixelRatio();

    @JSBody(script = "var vv = window.visualViewport;"
            + "var w = (vv && vv.width > 0) ? Math.round(vv.width) : (window.innerWidth || document.documentElement.clientWidth || 1280);"
            + "return Math.max(1, w);")
    private static native int jsViewportWidth();

    @JSBody(script = "var vv = window.visualViewport;"
            + "var h = (vv && vv.height > 0) ? Math.round(vv.height) : (window.innerHeight || document.documentElement.clientHeight || 720);"
            + "return Math.max(1, h);")
    private static native int jsViewportHeight();

    @JSBody(params = {"canvas", "w", "h"}, script = "canvas.width = w; canvas.height = h;")
    private static native void jsSetCanvasSize(JSObject canvas, int w, int h);

    @JSBody(script = "var el = document.getElementById('loading'); if (el) el.style.display = 'none';")
    private static native void jsHideLoading();

    @JSBody(params = {"msg"},
            script = "var el = document.getElementById('loading');"
                    + "if (el) { el.style.display = 'flex'; el.innerHTML = '<div class=\"err\">' + msg + '</div>'; }")
    private static native void jsShowError(String msg);

    @JSBody(params = {"driving"},
            script = "document.body.classList.toggle('driving', Boolean(driving));"
                    + "var el = document.getElementById('kb-hint');"
                    + "if (!el) return;"
                    + "if (window.__ivmHintTimer) { clearTimeout(window.__ivmHintTimer); window.__ivmHintTimer = 0; }"
                    + "if (driving) {"
                    + "  el.style.opacity = '0.9';"
                    + "  window.__ivmHintTimer = setTimeout(function() { el.style.opacity = '0'; }, 5500);"
                    + "} else {"
                    + "  el.style.opacity = '0';"
                    + "}")
    private static native void jsUpdateDrivingUiHint(boolean driving);

    @JSBody(params = {"prop"},
            script = "var val = parseFloat(getComputedStyle(document.documentElement).getPropertyValue(prop));"
                    + "return isFinite(val) && val > 0 ? val : 0;")
    private static native float jsSafeInset(String prop);

    @JSBody(script = "if (window.__ivmToggleFullscreen) window.__ivmToggleFullscreen();")
    private static native void jsToggleFullscreen();

    @JSBody(script = "return performance.now ? performance.now() : Date.now();")
    private static native double jsNowMs();

    @JSBody(params = {"ms"},
            script = "try { if (navigator.vibrate) navigator.vibrate(ms); } catch (err) {}")
    private static native void jsVibratePulse(int ms);

    @JSBody(params = {"a", "b", "c"},
            script = "try { if (navigator.vibrate) navigator.vibrate([a, b, c]); } catch (err) {}")
    private static native void jsVibratePattern(int a, int b, int c);

    @JSBody(params = {"durationMs", "weakMag", "strongMag"},
            script = "try {"
                    + "var idx = typeof window.__ivmGpIdx === 'number' ? window.__ivmGpIdx : -1;"
                    + "if (idx < 0 || !navigator.getGamepads) return;"
                    + "var pads = navigator.getGamepads();"
                    + "var pad = pads ? pads[idx] : null;"
                    + "if (pad && pad.vibrationActuator && typeof pad.vibrationActuator.playEffect === 'function') {"
                    + "  pad.vibrationActuator.playEffect('dual-rumble', {"
                    + "    startDelay: 0, duration: durationMs, weakMagnitude: weakMag, strongMagnitude: strongMag"
                    + "  }).catch(function() {});"
                    + "}"
                    + "} catch (err) {}")
    private static native void jsRumbleGamepad(int durationMs, float weakMag, float strongMag);

    @JSBody(params = {"connected"},
            script = "var el = document.getElementById('kb-hint');"
                    + "if (!el) return;"
                    + "el.textContent = connected"
                    + "  ? 'Gamepad: LS Steer \u2022 L3 Ign/Hold Start \u2022 RT/LT Gas/Brake \u2022 B Handbrake \u2022 A/X Shift \u2022 Y Camera \u2022 LB/RB FOV \u2022 D-Left Reset/Hold Rewind \u2022 D-Right Horn \u2022 D-Down Repair \u2022 RS Orbit \u2022 Start Menu'"
                    + "  : 'WASD / Arrows: Drive \u2022 Space: Handbrake \u2022 H: Horn \u2022 I: Ign/Hold Start \u2022 C: Camera \u2022 Ctrl+C: Free Cam \u2022 [/]: FOV \u2022 R: Reset/Hold Rewind \u2022 T: Repair \u2022 Q/E: Shift \u2022 F: Fullscreen \u2022 P/Esc: Menu';")
    private static native void jsUpdateGamepadHint(boolean connected);

    @JSBody(script = "if (window.__ivmPollGamepad) window.__ivmPollGamepad();")
    private static native void jsPollGamepad();

    @JSBody(params = {"enabled"},
            script = "if (window.__ivmSyncTiltMode) window.__ivmSyncTiltMode(Boolean(enabled));")
    private static native void jsSyncTiltMode(boolean enabled);

    @JSBody(script = "if (window.__ivmRequestTiltPermission) window.__ivmRequestTiltPermission();")
    private static native void jsRequestTiltPermission();

    @JSBody(params = {"active"},
            script = "try {"
            + "if (!navigator.wakeLock) return;"
            + "if (active) {"
            + "  if (!window.__ivmWakeLock) {"
            + "    navigator.wakeLock.request('screen').then(function(lock) {"
            + "      window.__ivmWakeLock = lock;"
            + "      lock.addEventListener('release', function() { window.__ivmWakeLock = null; });"
            + "    }).catch(function() {});"
            + "  }"
            + "} else if (window.__ivmWakeLock) {"
            + "  window.__ivmWakeLock.release().catch(function() {});"
            + "  window.__ivmWakeLock = null;"
            + "}"
            + "} catch (err) {}")
    private static native void jsSetWakeLock(boolean active);

    @JSBody(params = {"glCanvas", "hud", "onResize", "onDown", "onMove", "onUp", "onCancel",
                      "onKeyDown", "onKeyUp", "onHidden", "onVisible", "onTilt",
                      "onGpStatus", "onGpAnalog", "onGpButton", "onGpButtonUp",
                      "onCtxLost", "onCtxRestored", "onFrame"},
            script = "var scheduleResize = function() {"
                    + "  onResize();"
                    + "  setTimeout(function() { onResize(); }, 180);"
                    + "};"
                    + "glCanvas.addEventListener('webglcontextlost', function(ev) { ev.preventDefault(); onCtxLost(); });"
                    + "glCanvas.addEventListener('webglcontextrestored', function() { onCtxRestored(); });"
                    + "window.addEventListener('resize', scheduleResize);"
                    + "window.addEventListener('orientationchange', scheduleResize);"
                    + "document.addEventListener('fullscreenchange', scheduleResize);"
                    + "document.addEventListener('webkitfullscreenchange', scheduleResize);"
                    + "if (window.visualViewport) {"
                    + "  window.visualViewport.addEventListener('resize', scheduleResize);"
                    + "  window.visualViewport.addEventListener('scroll', scheduleResize);"
                    + "}"
                    + "hud.addEventListener('contextmenu', function(ev) { ev.preventDefault(); });"
                    + "hud.addEventListener('touchstart', function(ev) { ev.preventDefault(); }, { passive: false });"
                    + "hud.addEventListener('touchmove', function(ev) { ev.preventDefault(); }, { passive: false });"
                    + "hud.addEventListener('pointerdown', function(ev) {"
                    + "  ev.preventDefault();"
                    + "  try { hud.setPointerCapture(ev.pointerId); } catch (err) {}"
                    + "  var rect = hud.getBoundingClientRect();"
                    + "  onDown(ev.pointerId, ev.clientX - rect.left, ev.clientY - rect.top);"
                    + "});"
                    + "hud.addEventListener('pointermove', function(ev) {"
                    + "  if (ev.buttons === 0 && ev.pointerType === 'mouse') return;"
                    + "  ev.preventDefault();"
                    + "  var rect = hud.getBoundingClientRect();"
                    + "  onMove(ev.pointerId, ev.clientX - rect.left, ev.clientY - rect.top);"
                    + "});"
                    + "var endPtr = function(ev) { ev.preventDefault(); onUp(ev.pointerId); };"
                    + "hud.addEventListener('pointerup', endPtr);"
                    + "hud.addEventListener('pointercancel', function() { onCancel(); });"
                    + "window.addEventListener('keydown', function(ev) {"
                    + "  var activeTag = document.activeElement ? document.activeElement.tagName : '';"
                    + "  if (activeTag === 'INPUT' || activeTag === 'TEXTAREA') return;"
                    + "  if (onKeyDown(ev.code, ev.repeat, Boolean(ev.ctrlKey && !ev.altKey))) ev.preventDefault();"
                    + "});"
                    + "window.addEventListener('keyup', function(ev) {"
                    + "  var activeTag = document.activeElement ? document.activeElement.tagName : '';"
                    + "  if (activeTag === 'INPUT' || activeTag === 'TEXTAREA') return;"
                    + "  if (onKeyUp(ev.code)) ev.preventDefault();"
                    + "});"
                    + "document.addEventListener('visibilitychange', function() {"
                    + "  if (document.hidden) onHidden(); else onVisible();"
                    + "});"
                    + "window.addEventListener('blur', function() { onHidden(); });"
                    + "var getOrientAngle = function() {"
                    + "  var a = (window.screen && window.screen.orientation && typeof window.screen.orientation.angle === 'number')"
                    + "    ? window.screen.orientation.angle"
                    + "    : (typeof window.orientation === 'number' ? window.orientation : 0);"
                    + "  return ((a % 360) + 360) % 360;"
                    + "};"
                    + "var lastOrientationSampleMs = 0;"
                    + "window.addEventListener('deviceorientation', function(ev) {"
                    + "  if (ev.beta == null && ev.gamma == null) return;"
                    + "  lastOrientationSampleMs = Date.now();"
                    + "  if (window.__ivmOnTiltSample) window.__ivmOnTiltSample();"
                    + "  var angle = getOrientAngle();"
                    + "  var raw = 0;"
                    + "  if (angle === 90 && ev.beta != null) raw = ev.beta / 35.0;"
                    + "  else if (angle === 270 && ev.beta != null) raw = -ev.beta / 35.0;"
                    + "  else if (angle === 180 && ev.gamma != null) raw = -ev.gamma / 35.0;"
                    + "  else if (ev.gamma != null) raw = ev.gamma / 35.0;"
                    + "  else if (ev.beta != null) raw = ev.beta / 35.0;"
                    + "  if (Math.abs(raw) < 0.03) raw = 0;"
                    + "  onTilt(Math.max(-1, Math.min(1, raw)));"
                    + "});"
                    + "window.addEventListener('devicemotion', function(ev) {"
                    + "  if (Date.now() - lastOrientationSampleMs < 800) return;"
                    + "  var g = ev.accelerationIncludingGravity;"
                    + "  if (!g || g.x == null || g.y == null) return;"
                    + "  if (window.__ivmOnTiltSample) window.__ivmOnTiltSample();"
                    + "  var angle = getOrientAngle();"
                    + "  var isIos = /iPhone|iPad|iPod/i.test(navigator.userAgent || '') || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);"
                    + "  var sign = isIos ? 1 : -1;"
                    + "  var raw = 0;"
                    + "  if (angle === 90) raw = sign * (g.y / 5.8);"
                    + "  else if (angle === 270) raw = -sign * (g.y / 5.8);"
                    + "  else if (angle === 180) raw = -sign * (g.x / 5.8);"
                    + "  else raw = sign * (g.x / 5.8);"
                    + "  if (Math.abs(raw) < 0.04) raw = 0;"
                    + "  onTilt(Math.max(-1, Math.min(1, raw)));"
                    + "});"
                    + "var gpConnected = false, gpIdx = -1, gpId = '', gpPrevMask = 0;"
                    + "window.__ivmGpIdx = -1;"
                    + "var dz = function(v, d) {"
                    + "  if (!isFinite(v)) return 0;"
                    + "  var a = Math.abs(v);"
                    + "  if (a <= d) return 0;"
                    + "  return (v < 0 ? -1 : 1) * Math.min(1, (a - d) / (1 - d));"
                    + "};"
                    + "var btnVal = function(btns, i) {"
                    + "  var b = btns && i < btns.length ? btns[i] : null;"
                    + "  if (!b) return 0;"
                    + "  return typeof b === 'number' ? b : (typeof b.value === 'number' ? b.value : (b.pressed ? 1 : 0));"
                    + "};"
                    + "var btnDown = function(btns, i) {"
                    + "  var b = btns && i < btns.length ? btns[i] : null;"
                    + "  return Boolean(b && (b.pressed || (typeof b.value === 'number' && b.value > 0.5)));"
                    + "};"
                    + "var hasActivity = function(p) {"
                    + "  if (!p || !p.connected) return false;"
                    + "  var b = p.buttons || [];"
                    + "  for (var j = 0; j < b.length; j++) if (btnDown(b, j)) return true;"
                    + "  return false;"
                    + "};"
                    + "window.__ivmPollGamepad = function() {"
                    + "  if (!navigator.getGamepads) return;"
                    + "  var pads = navigator.getGamepads();"
                    + "  var pad = (pads && gpIdx >= 0 && pads[gpIdx] && pads[gpIdx].connected) ? pads[gpIdx] : null;"
                    + "  if (pads) {"
                    + "    for (var i = 0; i < pads.length; i++) {"
                    + "      var cand = pads[i];"
                    + "      if (!cand || !cand.connected) continue;"
                    + "      if (hasActivity(cand)) { pad = cand; break; }"
                    + "      if (!pad || (pad.mapping !== 'standard' && cand.mapping === 'standard')) pad = cand;"
                    + "    }"
                    + "  }"
                    + "  if (!pad) {"
                    + "    if (gpConnected) {"
                    + "      gpConnected = false; gpIdx = -1; gpId = ''; gpPrevMask = 0;"
                    + "      window.__ivmGpIdx = -1;"
                    + "      onGpStatus(false, '');"
                    + "    }"
                    + "    return;"
                    + "  }"
                    + "  var nextId = pad.id || '';"
                    + "  if (!gpConnected || gpIdx !== pad.index || gpId !== nextId) {"
                    + "    gpConnected = true; gpIdx = pad.index; gpId = nextId; gpPrevMask = 0;"
                    + "    window.__ivmGpIdx = gpIdx;"
                    + "    onGpStatus(true, gpId);"
                    + "  }"
                    + "  var axes = pad.axes || [];"
                    + "  var btns = pad.buttons || [];"
                    + "  var steer = axes.length > 0 && isFinite(axes[0]) ? axes[0] : 0;"
                    + "  var leftY = axes.length > 1 && isFinite(axes[1]) ? axes[1] : 0;"
                    + "  var throttle = dz(btnVal(btns, 7), 0.04);"
                    + "  var brake = dz(btnVal(btns, 6), 0.04);"
                    + "  var handbrake = 0;"
                    + "  var rsXIdx = 2, rsYIdx = 3;"
                    + "  if (pad.mapping !== 'standard' && axes.length >= 5) { rsXIdx = 3; rsYIdx = 4; }"
                    + "  var orbitX = axes.length > rsXIdx && isFinite(axes[rsXIdx]) ? axes[rsXIdx] : 0;"
                    + "  var orbitY = axes.length > rsYIdx && isFinite(axes[rsYIdx]) ? axes[rsYIdx] : 0;"
                    + "  onGpAnalog(steer, leftY, throttle, brake, handbrake, orbitX, orbitY);"
                    + "  var mask = 0;"
                    + "  if (btnDown(btns, 0)) mask |= 1 << 0;"
                    + "  if (btnDown(btns, 1)) mask |= 1 << 1;"
                    + "  if (btnDown(btns, 2)) mask |= 1 << 2;"
                    + "  if (btnDown(btns, 3)) mask |= 1 << 3;"
                    + "  if (btnDown(btns, 4)) mask |= 1 << 4;"
                    + "  if (btnDown(btns, 5)) mask |= 1 << 5;"
                    + "  if (btnDown(btns, 8)) mask |= 1 << 6;"
                    + "  if (btnDown(btns, 9)) mask |= 1 << 7;"
                    + "  if (btnDown(btns, 11)) mask |= 1 << 8;"
                    + "  if (btnDown(btns, 14)) mask |= 1 << 9;"
                    + "  if (btnDown(btns, 15)) mask |= 1 << 10;"
                    + "  if (btnDown(btns, 13)) mask |= 1 << 11;"
                    + "  if (btnDown(btns, 10)) mask |= 1 << 12;"
                    + "  if (btnDown(btns, 12)) mask |= 1 << 13;"
                    + "  var rising = mask & ~gpPrevMask;"
                    + "  var falling = gpPrevMask & ~mask;"
                    + "  gpPrevMask = mask;"
                    + "  if (rising) {"
                    + "    for (var bit = 0; bit < 14; bit++) {"
                    + "      if (rising & (1 << bit)) onGpButton(bit);"
                    + "    }"
                    + "  }"
                    + "  if (falling) {"
                    + "    for (var bit = 0; bit < 14; bit++) {"
                    + "      if (falling & (1 << bit)) onGpButtonUp(bit);"
                    + "    }"
                    + "  }"
                    + "};"
                    + "window.addEventListener('gamepadconnected', function() { window.__ivmPollGamepad(); });"
                    + "window.addEventListener('gamepaddisconnected', function() { window.__ivmPollGamepad(); });"
                    + "function loop(ts) { onFrame(ts); requestAnimationFrame(loop); }"
                    + "requestAnimationFrame(loop);")
    private static native void jsRegisterHandlers(JSObject glCanvas,
                                                  JSObject hud,
                                                  VoidCallback onResize,
                                                  PointerCallback onDown,
                                                  PointerCallback onMove,
                                                  IntCallback onUp,
                                                  VoidCallback onCancel,
                                                  KeyDownCallback onKeyDown,
                                                  KeyUpCallback onKeyUp,
                                                  VoidCallback onHidden,
                                                  VoidCallback onVisible,
                                                  FloatCallback onTilt,
                                                  GamepadStatusCallback onGpStatus,
                                                  GamepadAnalogCallback onGpAnalog,
                                                  IntCallback onGpButton,
                                                  IntCallback onGpButtonUp,
                                                  VoidCallback onCtxLost,
                                                  VoidCallback onCtxRestored,
                                                  FrameCallback onFrame);

    @JSFunctor
    interface BinaryCallback extends JSObject {
        void onLoaded(Int8Array data);
    }

    @JSBody(params = {"cb"}, script = "window.__ivmRequestHudRedraw = function(){ cb(); };")
    private static native void jsRegisterHudRedraw(VoidCallback cb);

    @JSBody(params = {"url", "cb"},
            script = "fetch(url).then(function(r){ return r.ok ? r.arrayBuffer() : null; })"
                    + ".then(function(buf){ cb(buf ? new Int8Array(buf) : null); })"
                    + ".catch(function(){ cb(null); });")
    private static native void jsFetchBinary(String url, BinaryCallback cb);

    @JSBody(script = "var ua = navigator.userAgent || '';"
            + "return /Android|iPhone|iPad|iPod/i.test(ua)"
            + " || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);")
    private static native boolean jsIsIosOrAndroid();

    @JSBody(script = "return (navigator.maxTouchPoints || 0) > 0"
            + " || (window.matchMedia && window.matchMedia('(pointer: coarse)').matches)"
            + " || ('ontouchstart' in window);")
    private static native boolean jsHasTouchScreen();
}
