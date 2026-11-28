package com.impactvalley.mobile;

/** Cross-platform key-value persistence backed by SharedPreferences or localStorage. */
public interface PreferenceStore {
    int getInt(String key, int defaultValue);
    float getFloat(String key, float defaultValue);
    boolean getBoolean(String key, boolean defaultValue);
    default String getString(String key, String defaultValue) { return defaultValue; }
    void putInt(String key, int value);
    void putFloat(String key, float value);
    void putBoolean(String key, boolean value);
    default void putString(String key, String value) { }
    void flush();
}
