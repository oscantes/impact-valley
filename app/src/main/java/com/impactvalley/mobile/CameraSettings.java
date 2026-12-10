package com.impactvalley.mobile;

/**
 * BeamNG-inspired camera configuration shared by the renderer, settings UI,
 * and preference persistence.
 */
public final class CameraSettings {
    public static final float MIN_ORBIT_DISTANCE = 3.5f;
    public static final float MAX_ORBIT_DISTANCE = 10.0f;
    public static final float DEFAULT_ORBIT_DISTANCE = 6.0f;

    public static final float MIN_ORBIT_PITCH_DEG = 0f;
    public static final float MAX_ORBIT_PITCH_DEG = 24f;
    public static final float DEFAULT_ORBIT_PITCH_DEG = 6f;

    public static final float MIN_FOV_OFFSET_DEG = -20f;
    public static final float MAX_FOV_OFFSET_DEG = 22f;
    public static final float DEFAULT_FOV_OFFSET_DEG = 0f;

    public static final float MIN_FOLLOW_STIFFNESS = 0f;
    public static final float MAX_FOLLOW_STIFFNESS = 1f;
    public static final float DEFAULT_FOLLOW_STIFFNESS = 0.50f;

    public static final float MIN_SPEED_FOV_DEG = 0f;
    public static final float MAX_SPEED_FOV_DEG = 12f;
    public static final float DEFAULT_SPEED_FOV_DEG = 6f;

    public static final boolean DEFAULT_AUTO_CENTER = false;

    public float orbitDistance = DEFAULT_ORBIT_DISTANCE;
    public float orbitPitchDeg = DEFAULT_ORBIT_PITCH_DEG;
    public float fovOffsetDeg = DEFAULT_FOV_OFFSET_DEG;
    public float followStiffness = DEFAULT_FOLLOW_STIFFNESS;
    public float speedFovDeg = DEFAULT_SPEED_FOV_DEG;
    public boolean autoCenter = DEFAULT_AUTO_CENTER;

    public CameraSettings() {
    }

    public CameraSettings(CameraSettings other) {
        copyFrom(other);
    }

    public void copyFrom(CameraSettings other) {
        if (other == null) {
            resetDefaults();
            return;
        }
        orbitDistance = clamp(other.orbitDistance, MIN_ORBIT_DISTANCE, MAX_ORBIT_DISTANCE);
        orbitPitchDeg = clamp(other.orbitPitchDeg, MIN_ORBIT_PITCH_DEG, MAX_ORBIT_PITCH_DEG);
        fovOffsetDeg = clamp(other.fovOffsetDeg, MIN_FOV_OFFSET_DEG, MAX_FOV_OFFSET_DEG);
        followStiffness = clamp(other.followStiffness, MIN_FOLLOW_STIFFNESS, MAX_FOLLOW_STIFFNESS);
        speedFovDeg = clamp(other.speedFovDeg, MIN_SPEED_FOV_DEG, MAX_SPEED_FOV_DEG);
        autoCenter = other.autoCenter;
    }

    public void resetDefaults() {
        orbitDistance = DEFAULT_ORBIT_DISTANCE;
        orbitPitchDeg = DEFAULT_ORBIT_PITCH_DEG;
        fovOffsetDeg = DEFAULT_FOV_OFFSET_DEG;
        followStiffness = DEFAULT_FOLLOW_STIFFNESS;
        speedFovDeg = DEFAULT_SPEED_FOV_DEG;
        autoCenter = DEFAULT_AUTO_CENTER;
    }

    public void setOrbitDistance(float meters) {
        orbitDistance = clamp(meters, MIN_ORBIT_DISTANCE, MAX_ORBIT_DISTANCE);
    }

    public void setOrbitPitchDeg(float degrees) {
        orbitPitchDeg = clamp(degrees, MIN_ORBIT_PITCH_DEG, MAX_ORBIT_PITCH_DEG);
    }

    public void setFovOffsetDeg(float degrees) {
        fovOffsetDeg = clamp(degrees, MIN_FOV_OFFSET_DEG, MAX_FOV_OFFSET_DEG);
    }

    public void setFollowStiffness(float stiffness) {
        followStiffness = clamp(stiffness, MIN_FOLLOW_STIFFNESS, MAX_FOLLOW_STIFFNESS);
    }

    public void setSpeedFovDeg(float degrees) {
        speedFovDeg = clamp(degrees, MIN_SPEED_FOV_DEG, MAX_SPEED_FOV_DEG);
    }

    public float orbitPitchRadians() {
        return orbitPitchDeg * (float) (Math.PI / 180.0);
    }

    /** Maps 0..1 stiffness to FollowRig exponential damping rate (4..18 /s). */
    public float followDampingRate() {
        return 4f + followStiffness * 14f;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
