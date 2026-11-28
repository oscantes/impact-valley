package com.impactvalley.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

/** Thin Android View delegating HUD drawing and touch handling to shared HudOverlay. */
public final class InputOverlay extends View {
    private final HudOverlay hud;
    private final AndroidUiCanvas uiCanvas = new AndroidUiCanvas();

    public InputOverlay(Context context, HudOverlay hud) {
        super(context);
        this.hud = hud;
        setFocusable(true);
        setContentDescription("Impact Valley Mobile game controls");
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        uiCanvas.attach(canvas);
        hud.draw(uiCanvas, getWidth(), getHeight());
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int width = getWidth();
        int height = getHeight();
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            hud.onPointerDown(event.getPointerId(index), event.getX(index), event.getY(index),
                    width, height);
        } else if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < event.getPointerCount(); i++) {
                hud.onPointerMove(event.getPointerId(i), event.getX(i), event.getY(i),
                        width, height);
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            hud.onPointerUp(event.getPointerId(index));
            performClick();
        } else if (action == MotionEvent.ACTION_CANCEL) {
            hud.onPointerCancel();
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
