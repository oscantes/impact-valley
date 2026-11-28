package com.impactvalley.mobile;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Android Canvas implementation of UiCanvas. */
public final class AndroidUiCanvas implements UiCanvas {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Typeface face = Typeface.create("sans-serif", Typeface.NORMAL);
    private final Typeface faceBold = Typeface.create("sans-serif-medium", Typeface.BOLD);
    private final Typeface faceNarrow = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    private Canvas canvas;

    public void attach(Canvas target) {
        canvas = target;
    }

    @Override public void save() { canvas.save(); }
    @Override public void restore() { canvas.restore(); }
    @Override public void translate(float dx, float dy) { canvas.translate(dx, dy); }
    @Override public void rotate(float degrees) { canvas.rotate(degrees); }
    @Override public void scale(float sx, float sy) { canvas.scale(sx, sy); }
    @Override public void clipRect(float left, float top, float right, float bottom) {
        canvas.clipRect(left, top, right, bottom);
    }

    @Override public void fillLinearGradient(float x0, float y0, float x1, float y1,
                                             int startColor, int endColor,
                                             float left, float top, float right, float bottom) {
        paint.setShader(new LinearGradient(x0, y0, x1, y1, startColor, endColor,
                Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(left, top, right, bottom, paint);
        paint.setShader(null);
    }

    @Override public void fillRect(float left, float top, float right, float bottom, int color) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawRect(left, top, right, bottom, paint);
    }

    @Override public void fillRoundRect(float left, float top, float right, float bottom,
                                        float radius, int color) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        rect.set(left, top, right, bottom);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    @Override public void strokeRoundRect(float left, float top, float right, float bottom,
                                          float radius, int color, float strokeWidth) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(strokeWidth);
        paint.setColor(color);
        rect.set(left, top, right, bottom);
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override public void fillCircle(float cx, float cy, float radius, int color) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawCircle(cx, cy, radius, paint);
    }

    @Override public void strokeCircle(float cx, float cy, float radius, int color, float strokeWidth) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(strokeWidth);
        paint.setColor(color);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override public void drawLine(float x1, float y1, float x2, float y2, int color, float strokeWidth) {
        paint.setShader(null);
        paint.setColor(color);
        paint.setStrokeWidth(strokeWidth);
        canvas.drawLine(x1, y1, x2, y2, paint);
    }

    @Override public void strokeArc(float left, float top, float right, float bottom,
                                    float startAngleDeg, float sweepAngleDeg,
                                    int color, float strokeWidth) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(strokeWidth);
        paint.setColor(color);
        rect.set(left, top, right, bottom);
        canvas.drawArc(rect, startAngleDeg, sweepAngleDeg, false, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override public void drawText(String text, float x, float y, float size,
                                   int color, int font, int align) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTypeface(font == FONT_NARROW ? faceNarrow : font == FONT_BOLD ? faceBold : face);
        paint.setTextAlign(align == ALIGN_CENTER ? Paint.Align.CENTER
                : align == ALIGN_RIGHT ? Paint.Align.RIGHT : Paint.Align.LEFT);
        paint.setTextSize(size);
        canvas.drawText(text, x, y, paint);
    }
}
