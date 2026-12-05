package com.impactvalley.mobile;

/** Minimal 2D vector canvas abstraction shared by Android Canvas and HTML5 2D Canvas. */
public interface UiCanvas {
    int FONT_REGULAR = 0;
    int FONT_BOLD = 1;
    int FONT_NARROW = 2;

    int ALIGN_LEFT = 0;
    int ALIGN_CENTER = 1;
    int ALIGN_RIGHT = 2;

    static int rgb(int r, int g, int b) {
        return (0xFF << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    static int argb(int a, int r, int g, int b) {
        return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    void save();
    void restore();
    void translate(float dx, float dy);
    void rotate(float degrees);
    void scale(float sx, float sy);
    void clipRect(float left, float top, float right, float bottom);

    void fillLinearGradient(float x0, float y0, float x1, float y1,
                            int startColor, int endColor,
                            float left, float top, float right, float bottom);
    void fillRect(float left, float top, float right, float bottom, int color);
    void fillRoundRect(float left, float top, float right, float bottom, float radius, int color);
    void strokeRoundRect(float left, float top, float right, float bottom,
                         float radius, int color, float strokeWidth);
    void fillCircle(float cx, float cy, float radius, int color);
    void strokeCircle(float cx, float cy, float radius, int color, float strokeWidth);
    void drawLine(float x1, float y1, float x2, float y2, int color, float strokeWidth);
    void strokeArc(float left, float top, float right, float bottom,
                   float startAngleDeg, float sweepAngleDeg, int color, float strokeWidth);
    void drawText(String text, float x, float y, float size, int color, int font, int align);

    /** Draws a cached image clipped to a rounded rectangle; returns true if already loaded. */
    default boolean drawImage(String src, float left, float top, float right, float bottom, float cornerRadius) {
        return false;
    }
}
