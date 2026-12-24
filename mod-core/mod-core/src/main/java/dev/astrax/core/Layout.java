package dev.astrax.core;

public final class Layout {
    private float x = 0.05f, y = 0.05f, scale = 1f;
    public float x() { return x; }
    public float y() { return y; }
    public float scale() { return scale; }
    public void set(float x, float y, float scale) {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(scale)) return;
        this.x = Math.max(0, Math.min(1, x));
        this.y = Math.max(0, Math.min(1, y));
        this.scale = Math.max(0.5f, Math.min(3f, scale));
    }
    public void reset() { x = 0.05f; y = 0.05f; scale = 1f; }
    public static float snap(float position, float target, float tolerance) {
        return Math.abs(position - target) <= tolerance ? target : position;
    }
}
