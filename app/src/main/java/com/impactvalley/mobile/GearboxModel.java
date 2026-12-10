package com.impactvalley.mobile;

/** Sequential selection rules shared by touch, keyboard, and the vehicle simulation. */
final class GearboxModel {
    static final int MODE_AUTO_DRIVE = 0;
    static final int MODE_AUTO_SPORT = 1;
    static final int MODE_MANUAL = 2;

    private static final float REVERSE_ENGAGE_SPEED = 0.9f;
    private static final float REDLINE_MARGIN = 0.92f;
    private static final float RADIANS_TO_RPM = (float) (60.0 / (2.0 * Math.PI));

    private GearboxModel() { }

    static int normalizeMode(int mode) {
        return Math.max(MODE_AUTO_DRIVE, Math.min(MODE_MANUAL, mode));
    }

    /**
     * The selector runs R, N, 1, ... 6. A rejected request leaves the engaged
     * gear alone. The speed guard prevents a direction change or engine over-rev.
     */
    static int requestedGear(int gear, int direction, float signedSpeed,
                             float[] forwardRatios, float finalDrive,
                             float redlineRpm, float wheelRadius) {
        if (direction != -1 && direction != 1) return gear;
        if (gear < -1 || gear >= forwardRatios.length) return gear;
        if (!Float.isFinite(signedSpeed)) return gear;
        int target = gear + direction;
        if (target < -1 || target >= forwardRatios.length) return gear;
        if (target == -1) {
            return Math.abs(signedSpeed) <= REVERSE_ENGAGE_SPEED ? target : gear;
        }
        if (target == 0) return target;
        if (signedSpeed < -REVERSE_ENGAGE_SPEED) return gear;
        float predictedRpm = Math.max(0f, signedSpeed)
                / wheelRadius * forwardRatios[target] * finalDrive * RADIANS_TO_RPM;
        return predictedRpm <= redlineRpm * REDLINE_MARGIN ? target : gear;
    }

    /** Transmission stages shorten the power interruption without eliminating it. */
    static float shiftSeconds(int previous, int next, int upgradeLevel) {
        return shiftSeconds(previous, next, upgradeLevel, 1f);
    }

    /** Transmission shift duration scaled by vehicle character (relaxed cruiser vs crisp DCT). */
    static float shiftSeconds(int previous, int next, int upgradeLevel, float shiftTimeScale) {
        float base = (previous == 0 || next == 0) ? .25f
                : next > previous ? .36f : .32f;
        float scale = Math.max(.45f, Math.min(2.0f, shiftTimeScale));
        return base * scale * (1f - .08f * Math.max(0, Math.min(5, upgradeLevel)));
    }

    /** Automatic shift duration; Sport mode snaps through gears faster than Drive. */
    static float autoShiftSeconds(int previous, int next, int upgradeLevel, boolean sportMode) {
        return autoShiftSeconds(previous, next, upgradeLevel, sportMode, 1f);
    }

    /** Automatic shift duration scaled by vehicle character and Drive/Sport mode. */
    static float autoShiftSeconds(int previous, int next, int upgradeLevel,
                                  boolean sportMode, float shiftTimeScale) {
        float base = (previous <= 0 || next <= 0) ? .25f
                : next > previous ? .38f : .26f;
        float scale = Math.max(.45f, Math.min(2.0f, shiftTimeScale));
        if (previous > 0 && next > 0) {
            base *= scale;
            if (sportMode) {
                base *= .76f;
            }
        }
        return base * (1f - .08f * Math.max(0, Math.min(5, upgradeLevel)));
    }
}
