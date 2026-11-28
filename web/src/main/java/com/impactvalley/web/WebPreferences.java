package com.impactvalley.web;

import com.impactvalley.mobile.PreferenceStore;
import java.util.HashMap;
import org.teavm.jso.JSBody;

/** Browser localStorage PreferenceStore with safe in-memory fallback for restricted iframes. */
public final class WebPreferences implements PreferenceStore {
    private static final String PREFIX = "ivm_";
    private final HashMap<String, String> memory = new HashMap<>();

    private String readRaw(String key) {
        String raw = jsGet(PREFIX + key);
        if (raw != null) return raw;
        return memory.get(key);
    }

    private void writeRaw(String key, String value) {
        memory.put(key, value);
        jsSet(PREFIX + key, value);
    }

    @Override
    public int getInt(String key, int defaultValue) {
        String raw = readRaw(key);
        if (raw == null) return defaultValue;
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    @Override
    public float getFloat(String key, float defaultValue) {
        String raw = readRaw(key);
        if (raw == null) return defaultValue;
        try {
            float v = Float.parseFloat(raw);
            return Float.isNaN(v) ? defaultValue : v;
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    @Override
    public boolean getBoolean(String key, boolean defaultValue) {
        String raw = readRaw(key);
        if (raw == null) return defaultValue;
        if ("true".equals(raw) || "1".equals(raw)) return true;
        if ("false".equals(raw) || "0".equals(raw)) return false;
        return defaultValue;
    }

    @Override
    public String getString(String key, String defaultValue) {
        String raw = readRaw(key);
        return raw != null ? raw : defaultValue;
    }

    @Override public void putInt(String key, int value) { writeRaw(key, Integer.toString(value)); }
    @Override public void putFloat(String key, float value) { writeRaw(key, Float.toString(value)); }
    @Override public void putBoolean(String key, boolean value) { writeRaw(key, value ? "1" : "0"); }
    @Override public void putString(String key, String value) { writeRaw(key, value == null ? "" : value); }
    @Override public void flush() { /* localStorage writes are synchronous */ }

    @JSBody(params = {"key"},
            script = "try { return window.localStorage ? window.localStorage.getItem(key) : null; }"
                    + " catch (err) { return null; }")
    private static native String jsGet(String key);

    @JSBody(params = {"key", "val"},
            script = "try { if (window.localStorage) window.localStorage.setItem(key, val); }"
                    + " catch (err) {}")
    private static native void jsSet(String key, String val);
}
