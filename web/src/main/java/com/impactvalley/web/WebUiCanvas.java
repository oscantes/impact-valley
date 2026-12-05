package com.impactvalley.web;

import com.impactvalley.mobile.UiCanvas;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** HTML5 2D Canvas implementation of UiCanvas matching Android Canvas rendering. */
public final class WebUiCanvas implements UiCanvas {
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private final JSObject ctx;

    public WebUiCanvas(JSObject ctx) {
        this.ctx = ctx;
    }

    public void clear(int width, int height) {
        jsClear(ctx, width, height);
    }

    private static String cssColor(int argb) {
        int a = (argb >>> 24) & 255;
        int r = (argb >>> 16) & 255;
        int g = (argb >>> 8) & 255;
        int b = argb & 255;
        if (a == 255) {
            return "rgb(" + r + "," + g + "," + b + ")";
        }
        float alpha = Math.round((a / 255f) * 1000f) / 1000f;
        return "rgba(" + r + "," + g + "," + b + "," + alpha + ")";
    }

    private static String cssFont(int font, float size) {
        if (font == FONT_NARROW) {
            return "700 " + size + "px 'Arial Narrow', 'Roboto Condensed', 'Helvetica Neue', Arial, sans-serif";
        }
        if (font == FONT_BOLD) {
            return "600 " + size + "px system-ui, -apple-system, 'Segoe UI', Roboto, Arial, sans-serif";
        }
        return "400 " + size + "px system-ui, -apple-system, 'Segoe UI', Roboto, Arial, sans-serif";
    }

    private static String cssAlign(int align) {
        if (align == ALIGN_CENTER) return "center";
        if (align == ALIGN_RIGHT) return "right";
        return "left";
    }

    @Override public void save() { jsSave(ctx); }
    @Override public void restore() { jsRestore(ctx); }
    @Override public void translate(float dx, float dy) { jsTranslate(ctx, dx, dy); }
    @Override public void rotate(float degrees) { jsRotate(ctx, degrees * DEG_TO_RAD); }
    @Override public void scale(float sx, float sy) { jsScale(ctx, sx, sy); }
    @Override public void clipRect(float left, float top, float right, float bottom) {
        jsClipRect(ctx, left, top, right - left, bottom - top);
    }

    @Override
    public void fillLinearGradient(float x0, float y0, float x1, float y1,
                                   int startColor, int endColor,
                                   float left, float top, float right, float bottom) {
        jsFillLinearGradient(ctx, x0, y0, x1, y1, cssColor(startColor), cssColor(endColor),
                left, top, right - left, bottom - top);
    }

    @Override
    public void fillRect(float left, float top, float right, float bottom, int color) {
        jsFillRect(ctx, left, top, right - left, bottom - top, cssColor(color));
    }

    @Override
    public void fillRoundRect(float left, float top, float right, float bottom,
                              float radius, int color) {
        float w = right - left;
        float h = bottom - top;
        if (w <= 0f || h <= 0f) return;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        jsFillRoundRect(ctx, left, top, w, h, r, cssColor(color));
    }

    @Override
    public void strokeRoundRect(float left, float top, float right, float bottom,
                                float radius, int color, float strokeWidth) {
        float w = right - left;
        float h = bottom - top;
        if (w <= 0f || h <= 0f) return;
        float r = Math.max(0f, Math.min(radius, Math.min(w, h) * 0.5f));
        jsStrokeRoundRect(ctx, left, top, w, h, r, cssColor(color), strokeWidth);
    }

    @Override
    public void fillCircle(float cx, float cy, float radius, int color) {
        if (radius <= 0f) return;
        jsFillCircle(ctx, cx, cy, radius, cssColor(color));
    }

    @Override
    public void strokeCircle(float cx, float cy, float radius, int color, float strokeWidth) {
        if (radius <= 0f) return;
        jsStrokeCircle(ctx, cx, cy, radius, cssColor(color), strokeWidth);
    }

    @Override
    public void drawLine(float x1, float y1, float x2, float y2, int color, float strokeWidth) {
        jsDrawLine(ctx, x1, y1, x2, y2, cssColor(color), strokeWidth);
    }

    @Override
    public void strokeArc(float left, float top, float right, float bottom,
                          float startAngleDeg, float sweepAngleDeg,
                          int color, float strokeWidth) {
        if (Math.abs(sweepAngleDeg) < 0.01f) return;
        float cx = (left + right) * 0.5f;
        float cy = (top + bottom) * 0.5f;
        float rx = Math.abs(right - left) * 0.5f;
        float ry = Math.abs(bottom - top) * 0.5f;
        float startRad = startAngleDeg * DEG_TO_RAD;
        float endRad = (startAngleDeg + sweepAngleDeg) * DEG_TO_RAD;
        jsStrokeArc(ctx, cx, cy, rx, ry, startRad, endRad, sweepAngleDeg < 0f,
                cssColor(color), strokeWidth);
    }

    @Override
    public void drawText(String text, float x, float y, float size,
                         int color, int font, int align) {
        if (text == null || text.isEmpty()) return;
        jsDrawText(ctx, text, x, y, cssColor(color), cssFont(font, size), cssAlign(align));
    }

    @Override
    public boolean drawImage(String src, float left, float top, float right, float bottom, float cornerRadius) {
        if (src == null || src.isEmpty()) return false;
        float w = right - left;
        float h = bottom - top;
        if (w <= 0f || h <= 0f) return false;
        float r = Math.max(0f, Math.min(cornerRadius, Math.min(w, h) * 0.5f));
        return jsDrawCachedImage(ctx, src, left, top, w, h, r);
    }

    @JSBody(params = {"ctx", "w", "h"}, script = "ctx.clearRect(0, 0, w, h);")
    private static native void jsClear(JSObject ctx, int w, int h);

    @JSBody(params = {"ctx"}, script = "ctx.save();")
    private static native void jsSave(JSObject ctx);

    @JSBody(params = {"ctx"}, script = "ctx.restore();")
    private static native void jsRestore(JSObject ctx);

    @JSBody(params = {"ctx", "dx", "dy"}, script = "ctx.translate(dx, dy);")
    private static native void jsTranslate(JSObject ctx, float dx, float dy);

    @JSBody(params = {"ctx", "rad"}, script = "ctx.rotate(rad);")
    private static native void jsRotate(JSObject ctx, float rad);

    @JSBody(params = {"ctx", "sx", "sy"}, script = "ctx.scale(sx, sy);")
    private static native void jsScale(JSObject ctx, float sx, float sy);

    @JSBody(params = {"ctx", "x", "y", "w", "h"},
            script = "ctx.beginPath(); ctx.rect(x, y, w, h); ctx.clip();")
    private static native void jsClipRect(JSObject ctx, float x, float y, float w, float h);

    @JSBody(params = {"ctx", "x0", "y0", "x1", "y1", "c0", "c1", "x", "y", "w", "h"},
            script = "var grad = ctx.createLinearGradient(x0, y0, x1, y1);"
                    + "grad.addColorStop(0, c0); grad.addColorStop(1, c1);"
                    + "ctx.fillStyle = grad; ctx.fillRect(x, y, w, h);")
    private static native void jsFillLinearGradient(JSObject ctx, float x0, float y0, float x1, float y1,
                                                    String c0, String c1, float x, float y, float w, float h);

    @JSBody(params = {"ctx", "x", "y", "w", "h", "color"},
            script = "ctx.fillStyle = color; ctx.fillRect(x, y, w, h);")
    private static native void jsFillRect(JSObject ctx, float x, float y, float w, float h, String color);

    @JSBody(params = {"ctx", "x", "y", "w", "h", "r", "color"},
            script = "ctx.beginPath();"
                    + "ctx.moveTo(x + r, y);"
                    + "ctx.arcTo(x + w, y, x + w, y + h, r);"
                    + "ctx.arcTo(x + w, y + h, x, y + h, r);"
                    + "ctx.arcTo(x, y + h, x, y, r);"
                    + "ctx.arcTo(x, y, x + w, y, r);"
                    + "ctx.closePath();"
                    + "ctx.fillStyle = color; ctx.fill();")
    private static native void jsFillRoundRect(JSObject ctx, float x, float y, float w, float h,
                                               float r, String color);

    @JSBody(params = {"ctx", "x", "y", "w", "h", "r", "color", "lw"},
            script = "ctx.beginPath();"
                    + "ctx.moveTo(x + r, y);"
                    + "ctx.arcTo(x + w, y, x + w, y + h, r);"
                    + "ctx.arcTo(x + w, y + h, x, y + h, r);"
                    + "ctx.arcTo(x, y + h, x, y, r);"
                    + "ctx.arcTo(x, y, x + w, y, r);"
                    + "ctx.closePath();"
                    + "ctx.strokeStyle = color; ctx.lineWidth = lw; ctx.stroke();")
    private static native void jsStrokeRoundRect(JSObject ctx, float x, float y, float w, float h,
                                                 float r, String color, float lw);

    @JSBody(params = {"ctx", "cx", "cy", "r", "color"},
            script = "ctx.beginPath(); ctx.arc(cx, cy, r, 0, Math.PI * 2); ctx.fillStyle = color; ctx.fill();")
    private static native void jsFillCircle(JSObject ctx, float cx, float cy, float r, String color);

    @JSBody(params = {"ctx", "cx", "cy", "r", "color", "lw"},
            script = "ctx.beginPath(); ctx.arc(cx, cy, r, 0, Math.PI * 2);"
                    + "ctx.strokeStyle = color; ctx.lineWidth = lw; ctx.stroke();")
    private static native void jsStrokeCircle(JSObject ctx, float cx, float cy, float r, String color, float lw);

    @JSBody(params = {"ctx", "x1", "y1", "x2", "y2", "color", "lw"},
            script = "ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2);"
                    + "ctx.strokeStyle = color; ctx.lineWidth = lw; ctx.lineCap = 'butt'; ctx.stroke();")
    private static native void jsDrawLine(JSObject ctx, float x1, float y1, float x2, float y2,
                                          String color, float lw);

    @JSBody(params = {"ctx", "cx", "cy", "rx", "ry", "start", "end", "ccw", "color", "lw"},
            script = "ctx.beginPath();"
                    + "if (Math.abs(rx - ry) < 0.01) ctx.arc(cx, cy, rx, start, end, ccw);"
                    + "else ctx.ellipse(cx, cy, rx, ry, 0, start, end, ccw);"
                    + "ctx.strokeStyle = color; ctx.lineWidth = lw; ctx.lineCap = 'butt'; ctx.stroke();")
    private static native void jsStrokeArc(JSObject ctx, float cx, float cy, float rx, float ry,
                                           float start, float end, boolean ccw, String color, float lw);

    @JSBody(params = {"ctx", "text", "x", "y", "color", "font", "align"},
            script = "ctx.font = font; ctx.fillStyle = color; ctx.textAlign = align;"
                    + "ctx.textBaseline = 'alphabetic'; ctx.fillText(text, x, y);")
    private static native void jsDrawText(JSObject ctx, String text, float x, float y,
                                          String color, String font, String align);

    @JSBody(params = {"ctx", "src", "x", "y", "w", "h", "r"},
            script = "var cache = window.__ivmImgCache || (window.__ivmImgCache = {});"
                    + "var entry = cache[src];"
                    + "if (!entry) {"
                    + "  var img = new Image();"
                    + "  entry = { img: img, ready: false, failed: false };"
                    + "  cache[src] = entry;"
                    + "  img.onload = function() { entry.ready = true; if (window.__ivmRequestHudRedraw) window.__ivmRequestHudRedraw(); };"
                    + "  img.onerror = function() { entry.failed = true; };"
                    + "  img.src = src;"
                    + "  return false;"
                    + "}"
                    + "if (!entry.ready || entry.failed || !entry.img.naturalWidth) return false;"
                    + "ctx.save();"
                    + "ctx.beginPath();"
                    + "ctx.moveTo(x + r, y);"
                    + "ctx.arcTo(x + w, y, x + w, y + h, r);"
                    + "ctx.arcTo(x + w, y + h, x, y + h, r);"
                    + "ctx.arcTo(x, y + h, x, y, r);"
                    + "ctx.arcTo(x, y, x + w, y, r);"
                    + "ctx.closePath();"
                    + "ctx.clip();"
                    + "var iw = entry.img.naturalWidth, ih = entry.img.naturalHeight;"
                    + "var scale = Math.max(w / iw, h / ih);"
                    + "var dw = iw * scale, dh = ih * scale;"
                    + "ctx.drawImage(entry.img, x + (w - dw) * 0.5, y + (h - dh) * 0.5, dw, dh);"
                    + "ctx.restore();"
                    + "return true;")
    private static native boolean jsDrawCachedImage(JSObject ctx, String src, float x, float y,
                                                    float w, float h, float r);
}
