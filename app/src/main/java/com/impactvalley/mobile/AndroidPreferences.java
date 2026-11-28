package com.impactvalley.mobile;

import android.content.SharedPreferences;

/** Android SharedPreferences implementation of PreferenceStore. */
public final class AndroidPreferences implements PreferenceStore {
    private final SharedPreferences prefs;
    private SharedPreferences.Editor editor;

    public AndroidPreferences(SharedPreferences preferences) {
        this.prefs = preferences;
    }

    private SharedPreferences.Editor edit() {
        if (editor == null) editor = prefs.edit();
        return editor;
    }

    @Override public int getInt(String key, int defaultValue) { return prefs.getInt(key, defaultValue); }
    @Override public float getFloat(String key, float defaultValue) { return prefs.getFloat(key, defaultValue); }
    @Override public boolean getBoolean(String key, boolean defaultValue) { return prefs.getBoolean(key, defaultValue); }
    @Override public String getString(String key, String defaultValue) { return prefs.getString(key, defaultValue); }

    @Override public void putInt(String key, int value) { edit().putInt(key, value); }
    @Override public void putFloat(String key, float value) { edit().putFloat(key, value); }
    @Override public void putBoolean(String key, boolean value) { edit().putBoolean(key, value); }
    @Override public void putString(String key, String value) { edit().putString(key, value); }

    @Override public void flush() {
        if (editor != null) {
            editor.apply();
            editor = null;
        }
    }
}
