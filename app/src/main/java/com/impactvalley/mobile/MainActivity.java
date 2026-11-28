package com.impactvalley.mobile;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.view.Choreographer;
import android.view.DisplayCutout;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.window.OnBackInvokedDispatcher;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Android entry point wrapping the shared cross-platform GameController. */
public final class MainActivity extends Activity
        implements Choreographer.FrameCallback, SensorEventListener, GameController.Host {
    private static final String PREFS = "impact_valley_preferences";

    private GameController controller;
    private GameSurfaceView surface;
    private InputOverlay overlay;
    private SensorManager sensorManager;
    private Sensor tiltSensor;
    private boolean active;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams attributes = getWindow().getAttributes();
            attributes.layoutInDisplayCutoutMode =
                    Build.VERSION.SDK_INT >= 30
                            ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                            : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(attributes);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> controller.handleBackNavigation());
        }

        AndroidGlApi gl = new AndroidGlApi();
        AudioEngine audio = new AudioEngine();
        AndroidPreferences prefs = new AndroidPreferences(getSharedPreferences(PREFS, MODE_PRIVATE));
        controller = new GameController(gl, audio, prefs, this,
                "ANDROID  \u2022  FREE DRIVE", "EXIT", "CLOSE GAME");
        surface = new GameSurfaceView(this, controller.renderer);
        overlay = new InputOverlay(this, controller.overlay);

        FrameLayout frame = new FrameLayout(this);
        frame.addView(surface, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        frame.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        frame.setOnApplyWindowInsetsListener((view, insets) -> {
            int left = 0, top = 0, right = 0, bottom = 0;
            if (Build.VERSION.SDK_INT >= 28) {
                DisplayCutout cutout = insets.getDisplayCutout();
                if (cutout != null) {
                    left = cutout.getSafeInsetLeft();
                    top = cutout.getSafeInsetTop();
                    right = cutout.getSafeInsetRight();
                    bottom = cutout.getSafeInsetBottom();
                }
            }
            if (Build.VERSION.SDK_INT >= 29) {
                Insets gestures = Build.VERSION.SDK_INT >= 30
                        ? insets.getInsets(WindowInsets.Type.systemGestures())
                        : insets.getSystemGestureInsets();
                left = Math.max(left, gestures.left);
                top = Math.max(top, gestures.top);
                right = Math.max(right, gestures.right);
                bottom = Math.max(bottom, gestures.bottom);
            }
            controller.overlay.setSafeInsets(left, top, right, bottom);
            return insets;
        });
        setContentView(frame);
        hideSystemUi();
        frame.requestApplyInsets();

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            tiltSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (tiltSensor == null) {
                tiltSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        surface.onResume();
        active = true;
        controller.onResume();
        if (sensorManager != null && tiltSensor != null) {
            sensorManager.registerListener(this, tiltSensor, SensorManager.SENSOR_DELAY_GAME);
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
        else controller.pauseForInterruption();
    }

    @Override
    public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        controller.pauseForInterruption();
        hideSystemUi();
        getWindow().getDecorView().requestApplyInsets();
    }

    @Override
    protected void onPause() {
        controller.onPause();
        active = false;
        Choreographer.getInstance().removeFrameCallback(this);
        if (sensorManager != null) sensorManager.unregisterListener(this);
        surface.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        controller.onDestroy();
        super.onDestroy();
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!active) return;
        controller.tick(frameTimeNanos);
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (controller.overlay.getControlMode() != HudOverlay.CONTROLS_TILT) return;
        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        float direction = rotation == Surface.ROTATION_270 ? 1f : -1f;
        float steer = Math.max(-1f, Math.min(1f, direction * event.values[1] / 6.5f));
        controller.overlay.setTiltSteer(steer);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        int mapped = mapKey(keyCode);
        if (mapped != GameController.KEY_NONE
                && controller.onKeyDown(mapped, event.getRepeatCount() != 0)) {
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        int mapped = mapKey(keyCode);
        if (mapped != GameController.KEY_NONE && controller.onKeyUp(mapped)) {
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    private static int mapKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_A:
            case KeyEvent.KEYCODE_DPAD_LEFT: return GameController.KEY_LEFT;
            case KeyEvent.KEYCODE_D:
            case KeyEvent.KEYCODE_DPAD_RIGHT: return GameController.KEY_RIGHT;
            case KeyEvent.KEYCODE_W:
            case KeyEvent.KEYCODE_DPAD_UP: return GameController.KEY_UP;
            case KeyEvent.KEYCODE_S:
            case KeyEvent.KEYCODE_DPAD_DOWN: return GameController.KEY_DOWN;
            case KeyEvent.KEYCODE_SPACE: return GameController.KEY_SPACE;
            case KeyEvent.KEYCODE_E: return GameController.KEY_E;
            case KeyEvent.KEYCODE_Q: return GameController.KEY_Q;
            case KeyEvent.KEYCODE_C: return GameController.KEY_C;
            case KeyEvent.KEYCODE_V: return GameController.KEY_V;
            case KeyEvent.KEYCODE_R: return GameController.KEY_R;
            case KeyEvent.KEYCODE_T: return GameController.KEY_T;
            case KeyEvent.KEYCODE_P: return GameController.KEY_P;
            case KeyEvent.KEYCODE_ESCAPE: return GameController.KEY_ESCAPE;
            default: return GameController.KEY_NONE;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        controller.handleBackNavigation();
    }

    @Override
    public void onSceneRenderingChanged(boolean continuous) {
        if (surface != null) {
            surface.setRenderMode(continuous
                    ? GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    : GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        }
    }

    @Override
    public void requestRender() {
        if (surface != null) surface.requestRender();
    }

    @Override
    public void requestOverlayRedraw() {
        if (overlay != null) overlay.postInvalidateOnAnimation();
    }

    @Override
    public void onExitRequested() {
        finish();
    }

    private void hideSystemUi() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private static final class GameSurfaceView extends GLSurfaceView {
        GameSurfaceView(Context context, GameRenderer renderer) {
            super(context);
            setEGLContextClientVersion(3);
            setEGLConfigChooser(8, 8, 8, 8, 24, 0);
            setPreserveEGLContextOnPause(true);
            setRenderer(new GLSurfaceView.Renderer() {
                @Override public void onSurfaceCreated(GL10 ignored, EGLConfig config) {
                    renderer.onSurfaceCreated();
                }
                @Override public void onSurfaceChanged(GL10 ignored, int width, int height) {
                    renderer.onSurfaceChanged(width, height);
                }
                @Override public void onDrawFrame(GL10 ignored) {
                    renderer.onDrawFrame();
                }
            });
            setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        }
    }
}
