package com.impactvalley.mobile;

/** Cross-platform real-time vehicle audio interface backed by VehicleSoundSynth. */
public interface AudioOutput {
    int IMPACT_METAL = VehicleSoundSynth.IMPACT_METAL;
    int IMPACT_GLASS = VehicleSoundSynth.IMPACT_GLASS;

    void start();
    void pause();
    void release();
    void setVolume(float value);
    void setSfxVolume(float value);
    default void setMenuMusicVolume(float value) { }
    default void setMenuMusicAllowed(boolean allowed) { }
    void setUiClicksEnabled(boolean enabled);
    void playUiClick();
    void setSurface(float offroadBlend);
    default void setKerbRumble(float rumble) { }
    void setWeather(float precipitation, float pavementWetness);
    void setVehicleType(int type);
    void setCockpit(boolean inside);
    void setDynamics(float footBrake, float peakTireSlip);
    void setVehicle(float engineRpm, float vehicleSpeedKmh,
                    float accelerator, float parkingBrake, int currentGear,
                    float currentTurboSpool);
    void setTurboLevel(int level);
    void setTrafficSnapshot(float listenerX, float listenerZ,
                            float listenerYaw, float listenerSpeedKmh,
                            Simulation.TrafficCar[] cars);
    void impact(float strength, int material, float localX);
    void exhaustBackfire(float intensity);
    default void setHorn(boolean active) { }
    default void setRemotePeersSnapshot(RemotePlayer[] peers) { }
}
