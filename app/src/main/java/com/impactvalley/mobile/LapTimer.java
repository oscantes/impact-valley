package com.impactvalley.mobile;

/**
 * Live circuit lap timer with 3 sector splits, distance-indexed live delta vs. best lap,
 * off-track lap invalidation, and per-vehicle best-lap persistence hooks.
 */
public final class LapTimer {
    public static final int DELTA_BINS = 200;

    private final float[] currentBins = new float[DELTA_BINS];
    private final float[] bestBins = new float[DELTA_BINS];
    private final float[] bestLapPerVehicle = makeInfinityArray(VehicleCatalog.COUNT);

    private static float[] makeInfinityArray(int count) {
        float[] a = new float[count];
        for (int i = 0; i < count; i++) a[i] = Float.POSITIVE_INFINITY;
        return a;
    }
    private final float[] sectorTimes = { -1f, -1f, -1f };
    private final float[] bestSectorTimes = {
            Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY
    };
    private final float[] lastSectorTimes = { -1f, -1f, -1f };

    private boolean active;
    private boolean timingStarted;
    private boolean outLap;
    private boolean lapInvalid;
    private int vehicleType;
    private int lapCount;
    private int furthestSectorReached;
    private int lastBin = -1;
    private float prevS = -1f;
    private float currentLapSeconds;
    private float currentSectorStartSeconds;
    private float lastLapSeconds = -1f;
    private boolean lastLapValid;
    private float liveDeltaSeconds;
    private boolean hasLiveDelta;
    private float offTrackSeconds;
    private float bannerSeconds;
    private String bannerText = "";
    private int bannerColor;
    private boolean bestLapDirty;

    public void setActive(boolean active, int vehicleType) {
        this.active = active;
        this.vehicleType = VehicleCatalog.clampId(vehicleType);
        resetSession();
    }

    public void setVehicleType(int vehicleType) {
        int clamped = VehicleCatalog.clampId(vehicleType);
        if (this.vehicleType != clamped) {
            this.vehicleType = clamped;
            clearBestBins();
        }
    }

    public void restoreBestLap(int vehicleType, float seconds) {
        if (vehicleType < 0 || vehicleType >= bestLapPerVehicle.length) return;
        if (Float.isFinite(seconds) && seconds > 20f && seconds < 3600f) {
            bestLapPerVehicle[vehicleType] = seconds;
        }
    }

    public void resetSession() {
        timingStarted = false;
        outLap = false;
        lapInvalid = false;
        lapCount = 0;
        furthestSectorReached = 0;
        lastBin = -1;
        prevS = -1f;
        currentLapSeconds = 0f;
        currentSectorStartSeconds = 0f;
        lastLapSeconds = -1f;
        lastLapValid = false;
        liveDeltaSeconds = 0f;
        hasLiveDelta = false;
        offTrackSeconds = 0f;
        bannerSeconds = 0f;
        bannerText = "";
        for (int i = 0; i < 3; i++) {
            sectorTimes[i] = -1f;
            lastSectorTimes[i] = -1f;
        }
        clearCurrentBins();
    }

    public void step(float dt, float s, boolean onTrackOrKerb, boolean onPitLane, float speedMps) {
        if (!active || dt <= 0f) return;
        if (bannerSeconds > 0f) bannerSeconds = Math.max(0f, bannerSeconds - dt);

        float lapLen = NurburgringGpTrack.LAP_LENGTH;
        if (prevS < 0f) {
            prevS = s;
            // Starting right behind the start/finish line on the grid arms timing on first crossing.
            if (s > lapLen - 140f) {
                timingStarted = false;
                outLap = false;
            } else {
                // Spawned mid-lap (e.g., Dunlop Hairpin or Schumacher-S): start out-lap timer.
                timingStarted = true;
                outLap = true;
                lapInvalid = true; // Out-lap doesn't overwrite full flying best lap
                furthestSectorReached = sectorFor(s);
            }
            return;
        }

        if (timingStarted) {
            currentLapSeconds += dt;
            if (!onTrackOrKerb && !onPitLane && speedMps > 2.5f) {
                offTrackSeconds += dt;
                if (offTrackSeconds > 0.45f) {
                    outLap = false;
                    if (!lapInvalid) {
                        lapInvalid = true;
                        showBanner("OFF TRACK — LAP INVALID", 0xFFF8675B, 2.8f);
                    }
                }
            } else {
                offTrackSeconds = Math.max(0f, offTrackSeconds - dt * 2f);
            }
        }

        // Detect forward crossing of Start/Finish (s wraps from > 0.80*L to < 0.20*L)
        boolean crossedStartForward = prevS > lapLen * 0.80f && s < lapLen * 0.20f;
        boolean crossedStartBackward = prevS < lapLen * 0.20f && s > lapLen * 0.80f;

        if (crossedStartBackward && timingStarted) {
            lapInvalid = true;
        }

        if (crossedStartForward) {
            if (!timingStarted) {
                startNewLap();
                showBanner("LAP 1 STARTED", 0xFF2DD8DE, 2.0f);
            } else if (furthestSectorReached >= 2 && currentLapSeconds > 45f) {
                // Record Sector 3
                float s3 = currentLapSeconds - currentSectorStartSeconds;
                sectorTimes[2] = s3;
                if (!lapInvalid && s3 < bestSectorTimes[2]) bestSectorTimes[2] = s3;
                System.arraycopy(sectorTimes, 0, lastSectorTimes, 0, 3);
                lastLapSeconds = currentLapSeconds;
                lastLapValid = !lapInvalid;
                lapCount++;

                if (lastLapValid && lastLapSeconds < bestLapPerVehicle[vehicleType]) {
                    bestLapPerVehicle[vehicleType] = lastLapSeconds;
                    System.arraycopy(currentBins, 0, bestBins, 0, DELTA_BINS);
                    bestLapDirty = true;
                    showBanner("NEW BEST LAP  " + formatTime(lastLapSeconds), 0xFF52F29B, 4.2f);
                } else if (lastLapValid) {
                    float diff = lastLapSeconds - bestLapPerVehicle[vehicleType];
                    showBanner("LAP " + formatTime(lastLapSeconds)
                            + (Float.isFinite(diff) ? "  (" + formatDelta(diff) + ")" : ""),
                            0xFF2DD8DE, 3.4f);
                } else {
                    showBanner("LAP " + formatTime(lastLapSeconds) + " (INVALID)", 0xFFFFAC44, 3.2f);
                }
                startNewLap();
            } else {
                // Completed partial out-lap, begin clean flying lap!
                startNewLap();
                showBanner("FLYING LAP STARTED", 0xFF2DD8DE, 2.2f);
            }
        } else if (timingStarted) {
            // Check Sector 1 -> Sector 2 and Sector 2 -> Sector 3 crossings
            if (furthestSectorReached == 0 && prevS < NurburgringGpTrack.SECTOR_1_END
                    && s >= NurburgringGpTrack.SECTOR_1_END && s < NurburgringGpTrack.SECTOR_2_END) {
                float s1 = currentLapSeconds - currentSectorStartSeconds;
                sectorTimes[0] = s1;
                currentSectorStartSeconds = currentLapSeconds;
                furthestSectorReached = 1;
                if (!lapInvalid && s1 < bestSectorTimes[0]) {
                    bestSectorTimes[0] = s1;
                    showBanner("SECTOR 1 BEST  " + formatTime(s1), 0xFF52F29B, 2.2f);
                } else {
                    showBanner("SECTOR 1  " + formatTime(s1), 0xFFDCEBF0, 1.8f);
                }
            } else if (furthestSectorReached == 1 && prevS < NurburgringGpTrack.SECTOR_2_END
                    && s >= NurburgringGpTrack.SECTOR_2_END) {
                float s2 = currentLapSeconds - currentSectorStartSeconds;
                sectorTimes[1] = s2;
                currentSectorStartSeconds = currentLapSeconds;
                furthestSectorReached = 2;
                if (!lapInvalid && s2 < bestSectorTimes[1]) {
                    bestSectorTimes[1] = s2;
                    showBanner("SECTOR 2 BEST  " + formatTime(s2), 0xFF52F29B, 2.2f);
                } else {
                    showBanner("SECTOR 2  " + formatTime(s2), 0xFFDCEBF0, 1.8f);
                }
            }

            // Record distance-indexed bin for live delta comparison
            int bin = Math.max(0, Math.min(DELTA_BINS - 1, (int) (s / lapLen * DELTA_BINS)));
            if (bin > lastBin && bin - lastBin <= 6) {
                for (int b = Math.max(0, lastBin + 1); b <= bin; b++) {
                    currentBins[b] = currentLapSeconds;
                }
                lastBin = bin;
                if (bestBins[bin] > 0f) {
                    liveDeltaSeconds = currentLapSeconds - bestBins[bin];
                    hasLiveDelta = true;
                }
            }
        }

        prevS = s;
    }

    private void startNewLap() {
        timingStarted = true;
        outLap = false;
        lapInvalid = false;
        furthestSectorReached = 0;
        lastBin = -1;
        currentLapSeconds = 0f;
        currentSectorStartSeconds = 0f;
        offTrackSeconds = 0f;
        hasLiveDelta = false;
        liveDeltaSeconds = 0f;
        for (int i = 0; i < 3; i++) sectorTimes[i] = -1f;
        clearCurrentBins();
    }

    private void clearCurrentBins() {
        for (int i = 0; i < DELTA_BINS; i++) currentBins[i] = 0f;
    }

    private void clearBestBins() {
        for (int i = 0; i < DELTA_BINS; i++) bestBins[i] = 0f;
        hasLiveDelta = false;
        liveDeltaSeconds = 0f;
    }

    private void showBanner(String text, int color, float duration) {
        bannerText = text;
        bannerColor = color;
        bannerSeconds = duration;
    }

    private static int sectorFor(float s) {
        if (s < NurburgringGpTrack.SECTOR_1_END) return 0;
        if (s < NurburgringGpTrack.SECTOR_2_END) return 1;
        return 2;
    }

    public boolean isActive() { return active; }
    public boolean isTimingStarted() { return timingStarted; }
    public boolean isOutLap() { return outLap; }
    public boolean isLapInvalid() { return lapInvalid; }
    public int lapCount() { return lapCount; }
    public int currentSector() { return Math.min(2, furthestSectorReached); }
    public float currentLapSeconds() { return currentLapSeconds; }
    public float lastLapSeconds() { return lastLapSeconds; }
    public boolean isLastLapValid() { return lastLapValid; }
    public float bestLapSeconds() { return bestLapPerVehicle[vehicleType]; }
    public float bestLapForVehicle(int type) {
        return type >= 0 && type < 3 ? bestLapPerVehicle[type] : Float.POSITIVE_INFINITY;
    }
    public boolean hasBestLap() { return Float.isFinite(bestLapPerVehicle[vehicleType]); }
    public boolean hasLiveDelta() { return hasLiveDelta; }
    public float liveDeltaSeconds() { return liveDeltaSeconds; }
    public float sectorTime(int sector) { return sector >= 0 && sector < 3 ? sectorTimes[sector] : -1f; }
    public float lastSectorTime(int sector) { return sector >= 0 && sector < 3 ? lastSectorTimes[sector] : -1f; }
    public boolean hasBanner() { return bannerSeconds > 0f && bannerText.length() > 0; }
    public String bannerText() { return bannerText; }
    public int bannerColor() { return bannerColor; }
    public boolean consumeBestLapDirty() {
        boolean dirty = bestLapDirty;
        bestLapDirty = false;
        return dirty;
    }

    public static String formatTime(float seconds) {
        if (!Float.isFinite(seconds) || seconds < 0f) return "--:--.--";
        int totalHundredths = Math.round(seconds * 100f);
        int hundredths = totalHundredths % 100;
        int totalSec = totalHundredths / 100;
        int sec = totalSec % 60;
        int min = totalSec / 60;
        StringBuilder sb = new StringBuilder(10);
        sb.append(min).append(':');
        if (sec < 10) sb.append('0');
        sb.append(sec).append('.');
        if (hundredths < 10) sb.append('0');
        sb.append(hundredths);
        return sb.toString();
    }

    public static String formatDelta(float deltaSeconds) {
        if (!Float.isFinite(deltaSeconds)) return "";
        char sign = deltaSeconds >= 0f ? '+' : '-';
        float abs = Math.abs(deltaSeconds);
        int hundredths = Math.round(abs * 100f);
        int whole = hundredths / 100;
        int frac = hundredths % 100;
        return sign + String.valueOf(whole) + '.' + (frac < 10 ? "0" : "") + frac + "s";
    }
}
