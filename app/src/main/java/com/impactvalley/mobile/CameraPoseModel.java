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

    /**
     * Authoritative 1-step interval supplied directly by the fixed-step simulation
     * so the player car, camera, and every AI/remote car interpolate over the exact
     * same physics interval even if a frame executes two physics steps.
     */
    void captureInterval(float prevX, float prevY, float prevZ,
                         float prevYaw, float prevPitch, float prevRoll,
                         float x, float y, float z,
                         float yaw, float pitch, float roll,
                         boolean prevValid) {
        current.set(x, y, z, yaw, pitch, roll);
        if (!prevValid || isTeleport(prevX, prevY, prevZ, prevYaw, x, y, z, yaw)) {
            previous.set(current);
        } else {
            previous.set(prevX, prevY, prevZ, prevYaw, prevPitch, prevRoll);
        }
        ready = true;
    }

    static boolean isTeleport(float prevX, float prevY, float prevZ, float prevYaw,
                              float x, float y, float z, float yaw) {
        float dx = x - prevX;
        float dy = y - prevY;
        float dz = z - prevZ;
        return dx * dx + dy * dy + dz * dz > 36f
                || Math.abs(shortestAngle(prevYaw, yaw)) > 1.65f;
    }

    /**
     * Interpolates a moving traffic or remote vehicle across the latest physics
     * interval using the same sub-frame fraction as the player car and camera.
     * Snaps cleanly on spawn, recycle, or teleport.
     */
    static void interpolateActorPose(float prevX, float prevY, float prevZ,
                                     float prevYaw, float prevWheelSpin,
                                     float x, float y, float z,
                                     float yaw, float wheelSpin,
                                     boolean prevValid, float fraction,
                                     float[] outPose) {
        if (!prevValid || isTeleport(prevX, prevY, prevZ, prevYaw, x, y, z, yaw)) {
            outPose[0] = x;
            outPose[1] = y;
            outPose[2] = z;
            outPose[3] = yaw;
            outPose[4] = wheelSpin;
            return;
        }
        float t = clamp(fraction, 0f, 1f);
        outPose[0] = lerp(prevX, x, t);
        outPose[1] = lerp(prevY, y, t);
        outPose[2] = lerp(prevZ, z, t);
        outPose[3] = prevYaw + shortestAngle(prevYaw, yaw) * t;
        outPose[4] = lerp(prevWheelSpin, wheelSpin, t);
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

    /** Eye displacement from the car's middle for the 360-degree orbit camera. */
    static void orbitOffset(float carYaw, float orbitYaw, float orbitPitchRad,
                            float distance, float targetHeight, float[] output) {
        float angle = -carYaw + orbitYaw;
        float pitch = clamp(orbitPitchRad, -.18f, 1.18f);
        float horiz = distance * (float) Math.cos(pitch);
        output[0] = (float) Math.sin(angle) * horiz;
        output[1] = targetHeight + distance * (float) Math.sin(pitch);
        output[2] = (float) Math.cos(angle) * horiz;
    }

    /** Eye displacement from the car's middle for the regular chase camera. */
    static void chaseOrbitOffset(float carYaw, float orbitYaw,
                                 float orbitPitch, float[] output) {
        orbitOffset(carYaw, orbitYaw,
                CameraSettings.DEFAULT_ORBIT_PITCH_DEG * (float) (Math.PI / 180.0)
                        + (orbitPitch - .24f),
                CameraSettings.DEFAULT_ORBIT_DISTANCE, 1.05f, output);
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
            update(carX, carBaseY, carZ, offsetX, offsetY, offsetZ,
                    targetOffsetX, targetOffsetY, targetOffsetZ,
                    9f, dt, outCamera, outTarget);
        }

        void update(float carX, float carBaseY, float carZ,
                    float offsetX, float offsetY, float offsetZ,
                    float targetOffsetX, float targetOffsetY, float targetOffsetZ,
                    float dampingRate, float dt, float[] outCamera, float[] outTarget) {
            float desiredRadius = (float) Math.hypot(offsetX, offsetZ);
            float desiredAngle = desiredRadius > 1e-4f
                    ? (float) Math.atan2(offsetX, offsetZ) : angle;
            if (!ready) {
                angle = desiredAngle;
                radius = desiredRadius;
                height = offsetY;
                ready = true;
            } else {
                float rate = Math.max(1f, dampingRate);
                float t = 1f - (float) Math.exp(-Math.max(0f, dt) * rate);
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

    /**
     * Detached fly-anywhere camera (BeamNG-style free cam). Spawns from the
     * active camera's world position and look direction, flies freely along its
     * 3D view basis, and keeps pitch clear of the +/-90 degree gimbal poles.
     */
    static final class FreeRig {
        static final float MAX_PITCH = 1.48f;

        float x, y, z;
        float yaw, pitch;
        float vx, vy, vz;

        void attachFrom(float camX, float camY, float camZ,
                        float targetX, float targetY, float targetZ) {
            x = camX;
            y = camY;
            z = camZ;
            vx = vy = vz = 0f;
            lookAt(targetX, targetY, targetZ);
        }

        void lookAt(float targetX, float targetY, float targetZ) {
            float dx = targetX - x;
            float dy = targetY - y;
            float dz = targetZ - z;
            float horiz = (float) Math.hypot(dx, dz);
            if (horiz > 1e-4f) {
                yaw = (float) Math.atan2(dx, -dz);
            }
            pitch = clamp((float) Math.atan2(dy, Math.max(1e-4f, horiz)),
                    -MAX_PITCH, MAX_PITCH);
        }

        void rotate(float deltaYaw, float deltaPitch) {
            yaw += deltaYaw;
            float pi = (float) Math.PI;
            while (yaw > pi) yaw -= 2f * pi;
            while (yaw < -pi) yaw += 2f * pi;
            pitch = clamp(pitch + deltaPitch, -MAX_PITCH, MAX_PITCH);
        }

        void step(float forwardInput, float rightInput, float upInput,
                  float speedMetersPerSec, float dt, float minY) {
            if (dt <= 0f) return;
            float cp = (float) Math.cos(pitch);
            float sp = (float) Math.sin(pitch);
            float sy = (float) Math.sin(yaw);
            float cy = (float) Math.cos(yaw);
            float fwdX = sy * cp;
            float fwdY = sp;
            float fwdZ = -cy * cp;
            float rightX = cy;
            float rightZ = sy;

            float dirX = fwdX * forwardInput + rightX * rightInput;
            float dirY = fwdY * forwardInput + upInput;
            float dirZ = fwdZ * forwardInput + rightZ * rightInput;
            float mag = (float) Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
            if (mag > 1f) {
                float inv = 1f / mag;
                dirX *= inv;
                dirY *= inv;
                dirZ *= inv;
            }
            float targetVx = dirX * speedMetersPerSec;
            float targetVy = dirY * speedMetersPerSec;
            float targetVz = dirZ * speedMetersPerSec;
            float blend = 1f - (float) Math.exp(-dt * 12f);
            vx += (targetVx - vx) * blend;
            vy += (targetVy - vy) * blend;
            vz += (targetVz - vz) * blend;
            if (Math.abs(vx) < 0.005f && targetVx == 0f) vx = 0f;
            if (Math.abs(vy) < 0.005f && targetVy == 0f) vy = 0f;
            if (Math.abs(vz) < 0.005f && targetVz == 0f) vz = 0f;

            x += vx * dt;
            y += vy * dt;
            z += vz * dt;
            if (y < minY) {
                y = minY;
                if (vy < 0f) vy = 0f;
            }
        }

        boolean isMoving() {
            return Math.abs(vx) > 0.01f || Math.abs(vy) > 0.01f || Math.abs(vz) > 0.01f;
        }

        void writeCamera(float[] outCamera, float[] outTarget) {
            float cp = (float) Math.cos(pitch);
            float sp = (float) Math.sin(pitch);
            float sy = (float) Math.sin(yaw);
            float cy = (float) Math.cos(yaw);
            outCamera[0] = x;
            outCamera[1] = y;
            outCamera[2] = z;
            outTarget[0] = x + sy * cp * 12f;
            outTarget[1] = y + sp * 12f;
            outTarget[2] = z - cy * cp * 12f;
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
