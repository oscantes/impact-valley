package com.impactvalley.mobile;

/**
 * Rebindable keyboard and gamepad control bindings persisted in PreferenceStore.
 * Keyboard bindings store browser KeyboardEvent.code identifiers (e.g. "KeyT", "Space").
 * Gamepad bindings store GameController.GP_* button IDs (-1 means unbound).
 */
public final class ControlBindings {
    public static final int ACT_THROTTLE = 0;
    public static final int ACT_BRAKE = 1;
    public static final int ACT_STEER_LEFT = 2;
    public static final int ACT_STEER_RIGHT = 3;
    public static final int ACT_HANDBRAKE = 4;
    public static final int ACT_SHIFT_UP = 5;
    public static final int ACT_SHIFT_DOWN = 6;
    public static final int ACT_CAMERA = 7;
    public static final int ACT_RESET_VIEW = 8;
    public static final int ACT_IGNITION = 9;
    public static final int ACT_REPAIR = 10;
    public static final int ACT_RESET_CAR = 11;
    public static final int ACT_FOV_DOWN = 12;
    public static final int ACT_FOV_UP = 13;
    public static final int ACT_HORN = 14;
    public static final int ACT_LOOK_BACK = 15;
    public static final int ACT_MAP = 16;
    public static final int ACTION_COUNT = 17;

    public static final int GP_UNBOUND = -1;
    public static final int GP_A = 0;
    public static final int GP_B = 1;
    public static final int GP_X = 2;
    public static final int GP_Y = 3;
    public static final int GP_LB = 4;
    public static final int GP_RB = 5;
    public static final int GP_BACK = 6;
    public static final int GP_START = 7;
    public static final int GP_R3 = 8;
    public static final int GP_DPAD_LEFT = 9;
    public static final int GP_DPAD_RIGHT = 10;
    public static final int GP_DPAD_DOWN = 11;
    public static final int GP_L3 = 12;
    public static final int GP_DPAD_UP = 13;

    private static final String[] ACTION_NAMES = {
            "ACCELERATE",
            "BRAKE / REVERSE",
            "STEER LEFT",
            "STEER RIGHT",
            "HANDBRAKE",
            "SHIFT UP",
            "SHIFT DOWN",
            "CAMERA",
            "RESET VIEW",
            "IGNITION / START",
            "REPAIR CAR",
            "RESET / REWIND",
            "FOV DECREASE",
            "FOV INCREASE",
            "HORN",
            "LOOK BACK",
            "MAP"
    };

    private static final String[] DEFAULT_KEYS = {
            "KeyW",
            "KeyS",
            "KeyA",
            "KeyD",
            "Space",
            "KeyE",
            "KeyQ",
            "KeyC",
            "KeyV",
            "KeyI",
            "KeyT",
            "KeyR",
            "BracketLeft",
            "BracketRight",
            "KeyH",
            "KeyB",
            "KeyM"
    };

    private static final int[] DEFAULT_GAMEPAD = {
            GP_UNBOUND,                  // RT (analog)
            GP_UNBOUND,                  // LT (analog)
            GP_UNBOUND,                  // LS (analog)
            GP_UNBOUND,                  // LS (analog)
            GP_B,
            GP_A,
            GP_X,
            GP_Y,
            GP_R3,
            GP_L3,
            GP_DPAD_DOWN,                // D-Pad Down repairs the car in place
            GP_DPAD_LEFT,                // D-Pad Left resets the car (hold to rewind)
            GP_LB,
            GP_RB,
            GP_DPAD_RIGHT,               // D-Pad Right sounds the horn
            GP_DPAD_UP,                  // D-Pad Up looks back while held
            GP_BACK                      // Back / View button toggles the Map
    };

    private final String[] keyCodes = new String[ACTION_COUNT];
    private final int[] gamepadButtons = new int[ACTION_COUNT];

    public ControlBindings() {
        resetToDefaults();
    }

    public void resetToDefaults() {
        System.arraycopy(DEFAULT_KEYS, 0, keyCodes, 0, ACTION_COUNT);
        System.arraycopy(DEFAULT_GAMEPAD, 0, gamepadButtons, 0, ACTION_COUNT);
    }

    public static String actionName(int action) {
        if (action < 0 || action >= ACTION_COUNT) return "";
        return ACTION_NAMES[action];
    }

    /** True for actions driven by analog sticks/triggers on gamepad rather than a digital button. */
    public static boolean isGamepadAnalogAction(int action) {
        return action >= ACT_THROTTLE && action <= ACT_STEER_RIGHT;
    }

    public static String gamepadAnalogLabel(int action) {
        switch (action) {
            case ACT_THROTTLE: return "RT (ANALOG)";
            case ACT_BRAKE: return "LT (ANALOG)";
            case ACT_STEER_LEFT:
            case ACT_STEER_RIGHT: return "LS (ANALOG)";
            default: return "---";
        }
    }

    public String keyCode(int action) {
        if (action < 0 || action >= ACTION_COUNT) return "";
        return keyCodes[action] == null ? "" : keyCodes[action];
    }

    public int gamepadButton(int action) {
        if (action < 0 || action >= ACTION_COUNT) return GP_UNBOUND;
        return gamepadButtons[action];
    }

    public String keyLabel(int action) {
        return formatKeyCode(keyCode(action));
    }

    public String gamepadLabel(int action) {
        if (isGamepadAnalogAction(action)) return gamepadAnalogLabel(action);
        return formatGamepadButton(gamepadButton(action));
    }

    public void setKeyBinding(int action, String code) {
        if (action < 0 || action >= ACTION_COUNT) return;
        String clean = code == null ? "" : code.trim();
        if (!clean.isEmpty()) {
            for (int i = 0; i < ACTION_COUNT; i++) {
                if (i != action && clean.equals(keyCodes[i])) {
                    keyCodes[i] = "";
                }
            }
        }
        keyCodes[action] = clean;
    }

    public void setGamepadBinding(int action, int button) {
        if (action < 0 || action >= ACTION_COUNT || isGamepadAnalogAction(action)) return;
        if (button != GP_UNBOUND) {
            for (int i = 0; i < ACTION_COUNT; i++) {
                if (i != action && gamepadButtons[i] == button) {
                    gamepadButtons[i] = GP_UNBOUND;
                }
            }
        }
        gamepadButtons[action] = button;
    }

    /** Returns the bound action for a KeyboardEvent.code, or -1 if unbound. */
    public int actionForKey(String code) {
        if (code == null || code.isEmpty()) return -1;
        for (int i = 0; i < ACTION_COUNT; i++) {
            if (code.equals(keyCodes[i])) return i;
        }
        // Keep Arrow keys working as fallback driving keys when not bound elsewhere.
        if ("ArrowUp".equals(code)) return ACT_THROTTLE;
        if ("ArrowDown".equals(code)) return ACT_BRAKE;
        if ("ArrowLeft".equals(code)) return ACT_STEER_LEFT;
        if ("ArrowRight".equals(code)) return ACT_STEER_RIGHT;
        return -1;
    }

    /** Returns the bound action for a gamepad button ID, or -1 if unbound. */
    public int actionForGamepad(int button) {
        if (button < 0) return -1;
        for (int i = 0; i < ACTION_COUNT; i++) {
            if (!isGamepadAnalogAction(i) && gamepadButtons[i] == button) return i;
        }
        return -1;
    }

    public void load(PreferenceStore prefs) {
        if (prefs == null) return;
        resetToDefaults();
        for (int i = 0; i < ACTION_COUNT; i++) {
            String savedKey = prefs.getString("bind_kb_" + i, DEFAULT_KEYS[i]);
            keyCodes[i] = savedKey == null ? "" : savedKey.trim();
            if (!isGamepadAnalogAction(i)) {
                gamepadButtons[i] = prefs.getInt("bind_gp_" + i, DEFAULT_GAMEPAD[i]);
            }
        }
        if (prefs.getInt("bind_defaults_v", 1) < 2) {
            int savedRepair = prefs.getInt("bind_gp_" + ACT_REPAIR, GP_UNBOUND);
            int savedReset = prefs.getInt("bind_gp_" + ACT_RESET_CAR, GP_UNBOUND);
            if (savedRepair == GP_DPAD_LEFT && savedReset == GP_DPAD_DOWN) {
                gamepadButtons[ACT_REPAIR] = GP_DPAD_DOWN;
                gamepadButtons[ACT_RESET_CAR] = GP_DPAD_LEFT;
                prefs.putInt("bind_gp_" + ACT_REPAIR, GP_DPAD_DOWN);
                prefs.putInt("bind_gp_" + ACT_RESET_CAR, GP_DPAD_LEFT);
                prefs.putInt("bind_defaults_v", 2);
                prefs.flush();
            }
        }
    }

    public void save(PreferenceStore prefs) {
        if (prefs == null) return;
        for (int i = 0; i < ACTION_COUNT; i++) {
            prefs.putString("bind_kb_" + i, keyCodes[i] == null ? "" : keyCodes[i]);
            if (!isGamepadAnalogAction(i)) {
                prefs.putInt("bind_gp_" + i, gamepadButtons[i]);
            }
        }
        prefs.putInt("bind_defaults_v", 2);
        prefs.flush();
    }

    public static String formatKeyCode(String code) {
        if (code == null || code.isEmpty()) return "---";
        if (code.startsWith("Key") && code.length() == 4) {
            return code.substring(3).toUpperCase();
        }
        if (code.startsWith("Digit") && code.length() == 6) {
            return code.substring(5);
        }
        if (code.startsWith("Numpad")) {
            return "NUM " + code.substring(6).toUpperCase();
        }
        switch (code) {
            case "Space": return "SPACE";
            case "ArrowUp": return "UP";
            case "ArrowDown": return "DOWN";
            case "ArrowLeft": return "LEFT";
            case "ArrowRight": return "RIGHT";
            case "BracketLeft": return "[";
            case "BracketRight": return "]";
            case "ShiftLeft": return "L-SHIFT";
            case "ShiftRight": return "R-SHIFT";
            case "ControlLeft": return "L-CTRL";
            case "ControlRight": return "R-CTRL";
            case "AltLeft": return "L-ALT";
            case "AltRight": return "R-ALT";
            case "Enter": return "ENTER";
            case "Tab": return "TAB";
            case "Backspace": return "BKSP";
            case "Minus": return "-";
            case "Equal": return "=";
            case "Comma": return ",";
            case "Period": return ".";
            case "Slash": return "/";
            case "Backslash": return "\\";
            case "Semicolon": return ";";
            case "Quote": return "'";
            case "Backquote": return "`";
            default:
                String up = code.toUpperCase();
                return up.length() > 9 ? up.substring(0, 9) : up;
        }
    }

    public static String formatGamepadButton(int button) {
        switch (button) {
            case GP_A: return "A";
            case GP_B: return "B";
            case GP_X: return "X";
            case GP_Y: return "Y";
            case GP_LB: return "LB";
            case GP_RB: return "RB";
            case GP_BACK: return "BACK";
            case GP_START: return "START";
            case GP_R3: return "R3";
            case GP_DPAD_LEFT: return "D-LEFT";
            case GP_DPAD_RIGHT: return "D-RIGHT";
            case GP_DPAD_DOWN: return "D-DOWN";
            case GP_L3: return "L3";
            case GP_DPAD_UP: return "D-UP";
            default: return "---";
        }
    }
}
