package com.impactvalley.mobile;

/**
 * Presents fixed-step vehicle poses at the display refresh rate. Physics remains
 * authoritative; this model only supplies an in-between pose for the renderer.
 */
final class CameraPoseModel {
    static final class Pose {
        float x, y, z, yaw, pitch, roll;

        void set(float x, float y, float z, float yaw, float pitch, float roll) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.roll = roll;
        }

        void set(Pose source) {
            set(source.x, source.y, source.z,
                    source.yaw, source.pitch, source.roll);
        }
    }

    private final Pose previous = new Pose();
    private final Pose current = new Pose();
    private boolean ready;
    private long lastChangeNanos;

    void reset() {
        ready = false;
    }

    void capture(float x, float y, float z, float yaw, float pitch, float roll,
                 long frameNanos) {
        float dx = x - current.x;
        float dy = y - current.y;
        float dz = z - current.z;
        boolean teleported = dx * dx + dy * dy + dz * dz > 36f
                || Math.abs(shortestAngle(current.yaw, yaw)) > 1.65f;
        if (!ready || teleported) {
            current.set(x, y, z, yaw, pitch, roll);
            previous.set(current);
            lastChangeNanos = frameNanos;
            ready = true;
            return;
        }

        if (x != current.x || y != current.y || z != current.z
                || yaw != current.yaw || pitch != current.pitch
                || roll != current.roll) {
            // A new 60 Hz state arrived. Keep the last complete state as the
            // start of the interval, even if GL draws two or more times in it.
            previous.set(current);
            current.set(x, y, z, yaw, pitch, roll);
            lastChangeNanos = frameNanos;
        } else if (frameNanos - lastChangeNanos > 100_000_000L) {
            // Paused physics must not expose a stale previous pose when play
            // resumes and the interpolation fraction returns to zero.
            previous.set(current);
        }
    }

    void sample(float fraction, Pose output) {
        float t = clamp(fraction, 0f, 1f);
        output.set(
                lerp(previous.x, current.x, t),
                lerp(previous.y, current.y, t),
                lerp(previous.z, current.z, t),
                previous.yaw + shortestAngle(previous.yaw, current.yaw) * t,
                previous.pitch + shortestAngle(previous.pitch, current.pitch) * t,
                previous.roll + shortestAngle(previous.roll, current.roll) * t);
    }

    /**
     * Rotates the driver's sightline around an unchanged local seat position.
     * The shared orbit pitch rests at 0.24 radians for the chase view, so that
     * value maps to a straight-ahead cockpit view.
     */
    static void cockpitLocalTarget(float eyeX, float eyeY, float eyeZ,
                                   float orbitYaw, float orbitPitch,
                                   float distance, float[] output) {
        float yaw = clamp(orbitYaw, -1.25f, 1.25f);
        float pitch = clamp(orbitPitch - .24f - .035f, -.50f, .55f);
        float horizontal = distance * (float) Math.cos(pitch);
        output[0] = eyeX + horizontal * (float) Math.sin(yaw);
        output[1] = eyeY + distance * (float) Math.sin(pitch);
        output[2] = eyeZ - horizontal * (float) Math.cos(yaw);
    }

    /** Eye displacement from the car's middle for the regular chase camera. */
    static void chaseOrbitOffset(float carYaw, float orbitYaw,
                                 float orbitPitch, float[] output) {
        float angle = -carYaw + clamp(orbitYaw, -.85f, .85f);
        output[0] = (float) Math.sin(angle) * 6.2f;
        output[1] = 2.65f + clamp(orbitPitch, -.4f, .9f) * 2.2f;
        output[2] = (float) Math.cos(angle) * 6.2f;
    }

    static float shortestAngle(float from, float to) {
        float delta = to - from;
        return (float) Math.atan2(Math.sin(delta), Math.cos(delta));
    }

    private static float lerp(float from, float to, float fraction) {
        return from + (to - from) * fraction;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
