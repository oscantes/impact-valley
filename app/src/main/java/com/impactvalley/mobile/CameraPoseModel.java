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
     * Rotates the driver's sightline a full 360 degrees around an unchanged
     * local seat position. The shared orbit pitch rests at 0.24 radians for
     * the chase view, so that value maps to a straight-ahead cockpit view.
     */
    static void cockpitLocalTarget(float eyeX, float eyeY, float eyeZ,
                                   float orbitYaw, float orbitPitch,
                                   float distance, float[] output) {
        float pitch = clamp(orbitPitch - .24f - .035f, -.50f, .55f);
        float horizontal = distance * (float) Math.cos(pitch);
        output[0] = eyeX + horizontal * (float) Math.sin(orbitYaw);
        output[1] = eyeY + distance * (float) Math.sin(pitch);
        output[2] = eyeZ - horizontal * (float) Math.cos(orbitYaw);
    }

    /** Eye displacement from the car's middle for the regular chase camera. */
    static void chaseOrbitOffset(float carYaw, float orbitYaw,
                                 float orbitPitch, float[] output) {
        float angle = -carYaw + clamp(orbitYaw, -.85f, .85f);
        output[0] = (float) Math.sin(angle) * 6.2f;
        output[1] = 2.65f + clamp(orbitPitch, -.4f, .9f) * 2.2f;
        output[2] = (float) Math.cos(angle) * 6.2f;
    }

    /**
     * Anchors third-person cameras to the car's live position while smoothing
     * only the relative orbit angle, radius, and height. Smoothing world-space
     * coordinates instead caused both the camera and look-at target to lag
     * meters behind the vehicle at speed.
     */
    static final class FollowRig {
        private float angle;
        private float radius;
        private float height;
        private boolean ready;

        void reset() {
            ready = false;
        }

        void update(float carX, float carBaseY, float carZ,
                    float offsetX, float offsetY, float offsetZ,
                    float targetOffsetX, float targetOffsetY, float targetOffsetZ,
                    float dt, float[] outCamera, float[] outTarget) {
            float desiredRadius = (float) Math.hypot(offsetX, offsetZ);
            float desiredAngle = desiredRadius > 1e-4f
                    ? (float) Math.atan2(offsetX, offsetZ) : angle;
            if (!ready) {
                angle = desiredAngle;
                radius = desiredRadius;
                height = offsetY;
                ready = true;
            } else {
                float t = 1f - (float) Math.exp(-Math.max(0f, dt) * 9f);
                angle += shortestAngle(angle, desiredAngle) * t;
                radius += (desiredRadius - radius) * t;
                height += (offsetY - height) * t;
            }
            outCamera[0] = carX + (float) Math.sin(angle) * radius;
            outCamera[1] = carBaseY + height;
            outCamera[2] = carZ + (float) Math.cos(angle) * radius;
            outTarget[0] = carX + targetOffsetX;
            outTarget[1] = carBaseY + targetOffsetY;
            outTarget[2] = carZ + targetOffsetZ;
        }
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
