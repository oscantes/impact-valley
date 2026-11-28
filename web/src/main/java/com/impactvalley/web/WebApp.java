package com.impactvalley.web;

import com.impactvalley.mobile.GameController;
import com.impactvalley.mobile.HudOverlay;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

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
    private boolean hudDirty = true;
    private boolean glDirty = true;
    private boolean continuousRender;
    private boolean glContextLost;
    private double lastShiftVibrateMs;
    private double lastImpactVibrateMs;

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
        this.controller = new GameController(
                glApi, audio, prefs, this,
                "WEBGL 2  \u2022  MULTIPLAYER",
                "FULLSCREEN", "TOGGLE FULLSCREEN");
        this.multiplayer = new WebMultiplayerBridge(this.controller);
    }

    private void start() {
        updateViewportSize();
        controller.renderer.onSurfaceCreated();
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
                this::onContextLost,
                this::onContextRestored,
                this::onAnimationFrame);
        jsHideLoading();
    }

    private void updateViewportSize() {
        float dpr = Math.max(1f, Math.min(2f, jsDevicePixelRatio()));
        int cssW = Math.max(1, jsViewportWidth());
        int cssH = Math.max(1, jsViewportHeight());
        int nextW = Math.max(1, Math.round(cssW * dpr));
        int nextH = Math.max(1, Math.round(cssH * dpr));
        if (nextW == pixelWidth && nextH == pixelHeight) return;
        pixelWidth = nextW;
        pixelHeight = nextH;
        jsSetCanvasSize(glCanvas, pixelWidth, pixelHeight);
        jsSetCanvasSize(hudCanvas, pixelWidth, pixelHeight);
        controller.overlay.setSafeInsets(
                Math.round(jsSafeInset("--sal") * dpr),
                Math.round(jsSafeInset("--sat") * dpr),
                Math.round(jsSafeInset("--sar") * dpr),
                Math.round(jsSafeInset("--sab") * dpr));
        controller.renderer.onSurfaceChanged(pixelWidth, pixelHeight);
        hudDirty = true;
        glDirty = true;
    }

    private void onResize() {
        updateViewportSize();
    }

    private void onPointerDown(int pointerId, float cssX, float cssY) {
        audio.unlockFromUserGesture();
        float scaleX = pixelWidth / (float) Math.max(1, jsViewportWidth());
        float scaleY = pixelHeight / (float) Math.max(1, jsViewportHeight());
        controller.overlay.onPointerDown(pointerId, cssX * scaleX, cssY * scaleY,
                pixelWidth, pixelHeight);
        hudDirty = true;
    }

    private void onPointerMove(int pointerId, float cssX, float cssY) {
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

    private boolean onKeyDown(String code, boolean repeat) {
        audio.unlockFromUserGesture();
        if ("KeyF".equals(code) && !repeat) {
            jsToggleFullscreen();
            return true;
        }
        int mapped = mapKeyCode(code);
        if (mapped == GameController.KEY_NONE) return false;
        boolean handled = controller.onKeyDown(mapped, repeat);
        hudDirty = true;
        return handled;
    }

    private boolean onKeyUp(String code) {
        int mapped = mapKeyCode(code);
        if (mapped == GameController.KEY_NONE) return false;
        return controller.onKeyUp(mapped);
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
        controller.renderer.onSurfaceChanged(pixelWidth, pixelHeight);
        glDirty = true;
        hudDirty = true;
    }

    private void onDeviceTilt(float steer) {
        if (controller.overlay.getControlMode() != HudOverlay.CONTROLS_TILT) return;
        controller.overlay.setTiltSteer(Math.max(-1f, Math.min(1f, steer)));
    }

    private void onAnimationFrame(double timestampMs) {
        long frameNanos = (long) (timestampMs * 1_000_000.0);
        controller.tick(frameNanos);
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
            case "KeyP": return GameController.KEY_P;
            case "Escape": return GameController.KEY_ESCAPE;
            default: return GameController.KEY_NONE;
        }
    }

    @Override
    public void onSceneRenderingChanged(boolean continuous) {
        this.continuousRender = continuous;
        this.glDirty = true;
        this.hudDirty = true;
        jsUpdateDrivingUiHint(continuous);
        jsSetWakeLock(continuous);
    }

    @Override
    public void onHapticGearShift(int newGear) {
        double now = jsNowMs();
        if (now - lastShiftVibrateMs < 95.0) return;
        lastShiftVibrateMs = now;
        jsVibratePulse(14);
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
    }

    @Override
    public void onTiltModeSelected() {
        jsRequestTiltPermission();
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

    @JSFunctor interface VoidCallback extends JSObject { void run(); }
    @JSFunctor interface PointerCallback extends JSObject { void run(int id, float x, float y); }
    @JSFunctor interface IntCallback extends JSObject { void run(int id); }
    @JSFunctor interface KeyDownCallback extends JSObject { boolean run(String code, boolean repeat); }
    @JSFunctor interface KeyUpCallback extends JSObject { boolean run(String code); }
    @JSFunctor interface FloatCallback extends JSObject { void run(float value); }
    @JSFunctor interface FrameCallback extends JSObject { void run(double timestampMs); }

    @JSBody(params = {"id"}, script = "return document.getElementById(id);")
    private static native JSObject jsGetElement(String id);

    @JSBody(params = {"canvas"},
            script = "return canvas.getContext('webgl2', { alpha: false, antialias: true, depth: true, powerPreference: 'high-performance' });")
    private static native JSObject jsGetWebGL2Context(JSObject canvas);

    @JSBody(params = {"canvas"}, script = "return canvas.getContext('2d');")
    private static native JSObject jsGet2DContext(JSObject canvas);

    @JSBody(script = "return window.devicePixelRatio || 1;")
    private static native float jsDevicePixelRatio();

    @JSBody(script = "return Math.max(1, window.innerWidth || document.documentElement.clientWidth || 1280);")
    private static native int jsViewportWidth();

    @JSBody(script = "return Math.max(1, window.innerHeight || document.documentElement.clientHeight || 720);")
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

    @JSBody(script = "try {"
            + "if (typeof DeviceOrientationEvent !== 'undefined'"
            + "    && typeof DeviceOrientationEvent.requestPermission === 'function') {"
            + "  DeviceOrientationEvent.requestPermission().catch(function() {});"
            + "}"
            + "} catch (err) {}")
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
                    + "if (window.visualViewport) window.visualViewport.addEventListener('resize', scheduleResize);"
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
                    + "  if (onKeyDown(ev.code, ev.repeat)) ev.preventDefault();"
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
                    + "window.addEventListener('deviceorientation', function(ev) {"
                    + "  if (ev.beta == null) return;"
                    + "  var orient = (window.screen && window.screen.orientation) ? window.screen.orientation.angle : 0;"
                    + "  var dir = orient === 270 || orient === -90 ? -1 : 1;"
                    + "  onTilt(Math.max(-1, Math.min(1, dir * (ev.beta / 35.0))));"
                    + "});"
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
                                                  VoidCallback onCtxLost,
                                                  VoidCallback onCtxRestored,
                                                  FrameCallback onFrame);
}
