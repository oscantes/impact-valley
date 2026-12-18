package com.impactvalley.mobile;

/**
 * Central data-driven catalog for all playable vehicles.
 * Drives physics specs, flexbody mesh loading, garage gallery metadata,
 * studio thumbnails, sound archetypes, and per-car fitted cockpit geometry.
 */
public final class VehicleCatalog {
    public static final int COUNT = 6;

    public static final int STYLE_SEDAN = 0;
    public static final int STYLE_UTILITY = 1;
    public static final int STYLE_COUPE = 2;

    public static final class Entry {
        public final int id;
        public final String shortName;
        public final String fullName;
        public final String category;
        public final String drivetrain;
        public final String tagline;
        public final int powerHp;
        public final int weightKg;
        public final int defaultPaintIndex;
        public final int previewAccentArgb;
        public final String meshPath;
        public final String thumbPath;

        /** Base procedural/fallback & cockpit archetype (0=sedan, 1=utility/4x4, 2=coupe/gt). */
        public final int bodyStyle;
        /** Sound synth base archetype (VehicleSoundSynth.SEDAN / PICKUP / SPORT_COUPE). */
        public final int soundArchetype;

        /** Exterior shell & wheel arch anchors matching the normalized .ivmesh coordinates. */
        public final float bodyHalfWidth, bodyFrontZ, bodyRearZ, roofHeight;
        public final float wheelTrackX, frontWheelZ, rearWheelZ;

        /** Per-car fitted cockpit, steering wheel, instrument cluster & mirror geometry aligned to each 3D shell. */
        public final float eyeX, eyeY, eyeZ, dashDrop, steeringWheelY;
        public final float steerX, steerY, steerZ, steerScale;
        public final float gaugeX, gaugeY, gaugeZ, gaugeScale;
        public final float windshieldSillY, windshieldSillZ, windshieldTopY, windshieldTopZ;
        public final float rearMirrorX, rearMirrorY, rearMirrorZ, rearMirrorHalfW, rearMirrorHalfH;
        public final float mirrorAbsX, mirrorY, mirrorZ, mirrorHalfW, mirrorHalfH;
        /** Exact local {x, y, z} coordinates of every visible rear exhaust tailpipe on this vehicle. */
        public final float[][] exhaustTips;
        public final boolean hasRearSeats;
        public final int cockpitTheme; // 0=dark euro, 1=rugged utilitarian, 2=sport carbon/red, 3=classic tan/wood, 4=retro grey, 5=exotic alcantara

        Entry(int id, String shortName, String fullName, String category, String drivetrain,
              String tagline, int powerHp, int weightKg, int defaultPaintIndex, int previewAccentArgb,
              String meshPath, String thumbPath, int bodyStyle, int soundArchetype,
              float bodyHalfWidth, float bodyFrontZ, float bodyRearZ, float roofHeight,
              float wheelTrackX, float frontWheelZ, float rearWheelZ,
              float eyeX, float eyeY, float eyeZ, float dashDrop, float steeringWheelY,
              float steerX, float steerY, float steerZ, float steerScale,
              float gaugeX, float gaugeY, float gaugeZ, float gaugeScale,
              float windshieldSillY, float windshieldSillZ, float windshieldTopY, float windshieldTopZ,
              float rearMirrorX, float rearMirrorY, float rearMirrorZ, float rearMirrorHalfW, float rearMirrorHalfH,
              float mirrorAbsX, float mirrorY, float mirrorZ, float mirrorHalfW, float mirrorHalfH,
              float[][] exhaustTips,
              boolean hasRearSeats, int cockpitTheme) {
            this.id = id;
            this.shortName = shortName;
            this.fullName = fullName;
            this.category = category;
            this.drivetrain = drivetrain;
            this.tagline = tagline;
            this.powerHp = powerHp;
            this.weightKg = weightKg;
            this.defaultPaintIndex = defaultPaintIndex;
            this.previewAccentArgb = previewAccentArgb;
            this.meshPath = meshPath;
            this.thumbPath = thumbPath;
            this.bodyStyle = bodyStyle;
            this.soundArchetype = soundArchetype;
            this.bodyHalfWidth = bodyHalfWidth;
            this.bodyFrontZ = bodyFrontZ;
            this.bodyRearZ = bodyRearZ;
            this.roofHeight = roofHeight;
            this.wheelTrackX = wheelTrackX;
            this.frontWheelZ = frontWheelZ;
            this.rearWheelZ = rearWheelZ;
            this.eyeX = eyeX;
            this.eyeY = eyeY;
            this.eyeZ = eyeZ;
            this.dashDrop = dashDrop;
            this.steeringWheelY = steeringWheelY;
            this.steerX = steerX;
            this.steerY = steerY;
            this.steerZ = steerZ;
            this.steerScale = steerScale;
            this.gaugeX = gaugeX;
            this.gaugeY = gaugeY;
            this.gaugeZ = gaugeZ;
            this.gaugeScale = gaugeScale;
            this.windshieldSillY = windshieldSillY;
            this.windshieldSillZ = windshieldSillZ;
            this.windshieldTopY = windshieldTopY;
            this.windshieldTopZ = windshieldTopZ;
            this.rearMirrorX = rearMirrorX;
            this.rearMirrorY = rearMirrorY;
            this.rearMirrorZ = rearMirrorZ;
            this.rearMirrorHalfW = rearMirrorHalfW;
            this.rearMirrorHalfH = rearMirrorHalfH;
            this.mirrorAbsX = mirrorAbsX;
            this.mirrorY = mirrorY;
            this.mirrorZ = mirrorZ;
            this.mirrorHalfW = mirrorHalfW;
            this.mirrorHalfH = mirrorHalfH;
            this.exhaustTips = exhaustTips;
            this.hasRearSeats = hasRearSeats;
            this.cockpitTheme = cockpitTheme;
        }
    }

    public static final Entry[] ENTRIES = {
            // 0: Valley 100 Sedan (Audi 100 C4 silhouette, de-badged) — twin left-side tailpipes
            new Entry(0, "VALLEY 100", "VALLEY 100 SEDAN", "EURO SPORT SEDAN", "AWD",
                    "Balanced Euro executive sedan with crisp turn-in",
                    235, 1540, 0, 0xFF26A4AD,
                    "models/car_0.ivmesh", "thumbs/car_0.png",
                    STYLE_SEDAN, 0,
                    0.935f, 2.39f, 2.39f, 1.43f,
                    0.710f, -1.36f, 1.32f,
                    -0.39f, 1.19f, 0.08f, 0.25f, 0.89f,
                    -0.39f, 0.89f, -0.45f, 0.86f,
                    -0.39f, 0.90f, -0.648f, 0.96f,
                    0.94f, -1.08f, 1.35f, -0.37f,
                    0.002f, 1.272f, -0.232f, 0.112f, 0.024f,
                    0.875f, 1.015f, -0.495f, 0.072f, 0.038f,
                    new float[][]{{-0.49f, 0.35f, 2.38f}, {-0.42f, 0.35f, 2.38f}},
                    true, 0),

            // 1: Ridgeline 4x4 (Off-road Utility 4x4 SUV silhouette, de-badged) — single left-side tailpipe
            new Entry(1, "RIDGELINE 4X4", "RIDGELINE 4X4 SUV", "OFF-ROAD UTILITY", "4WD",
                    "Heavy torque-rich 4x4 built for impacts and trails",
                    255, 2450, 4, 0xFF3A6E4E,
                    "models/car_1.ivmesh", "thumbs/car_1.png",
                    STYLE_UTILITY, 1,
                    1.05f, 2.09f, 2.09f, 1.56f,
                    0.885f, -1.32f, 1.18f,
                    -0.36f, 1.37f, 0.14f, 0.14f, 0.92f,
                    -0.36f, 0.92f, -0.37f, 0.88f,
                    -0.36f, 0.96f, -0.492f, 1.00f,
                    1.04f, -0.77f, 1.55f, -0.35f,
                    0.00f, 1.445f, -0.354f, 0.105f, 0.027f,
                    1.035f, 1.155f, -0.535f, 0.072f, 0.042f,
                    new float[][]{{-0.48f, 0.25f, 2.09f}},
                    false, 1),

            // 2: Vortex M4 Coupe (Modern Twin-Turbo Coupe silhouette, de-badged) — quad staggered center M diffuser exhausts
            new Entry(2, "VORTEX M4", "VORTEX M4 COUPE", "TWIN-TURBO COUPE", "RWD",
                    "Wide-track twin-turbo coupe built for speed & drift",
                    440, 1380, 1, 0xFFB82934,
                    "models/car_2.ivmesh", "thumbs/car_2.png",
                    STYLE_COUPE, 2,
                    1.035f, 2.38f, 2.38f, 1.34f,
                    0.785f, -1.52f, 1.31f,
                    -0.36f, 1.12f, 0.12f, 0.34f, 0.87f,
                    -0.36f, 0.87f, -0.37f, 0.86f,
                    -0.36f, 0.885f, -0.598f, 0.92f,
                    1.00f, -0.88f, 1.32f, -0.33f,
                    -0.002f, 1.200f, -0.350f, 0.098f, 0.020f,
                    0.938f, 1.022f, -0.432f, 0.088f, 0.042f,
                    new float[][]{{-0.075f, 0.365f, 2.38f}, {0.075f, 0.365f, 2.38f},
                            {-0.155f, 0.300f, 2.38f}, {0.155f, 0.300f, 2.38f}},
                    true, 2),

            // 3: Stern 300 Classic (Classic 80s Euro Sedan silhouette, de-badged) — single left-side chrome tailpipe
            new Entry(3, "STERN 300", "STERN 300 CLASSIC", "CLASSIC CRUISER", "RWD",
                    "Plush 80s Euro cruiser with soft travel & long hood",
                    215, 1620, 2, 0xFFC6963E,
                    "models/car_3.ivmesh", "thumbs/car_3.png",
                    STYLE_SEDAN, 0,
                    0.925f, 2.37f, 2.35f, 1.35f,
                    0.738f, -1.40f, 1.34f,
                    -0.36f, 1.19f, 0.02f, 0.30f, 0.86f,
                    -0.36f, 0.86f, -0.50f, 0.88f,
                    -0.36f, 0.90f, -0.642f, 0.98f,
                    0.99f, -1.06f, 1.35f, -0.57f,
                    0.00f, 1.260f, -0.574f, 0.102f, 0.025f,
                    0.905f, 1.012f, -0.625f, 0.068f, 0.036f,
                    new float[][]{{-0.46f, 0.27f, 2.36f}},
                    true, 3),

            // 4: Koral 45 Hot Hatch (Compact Hatchback silhouette, de-badged) — single right-side tailpipe
            new Entry(4, "KORAL 45", "KORAL 45 HOT HATCH", "COMPACT HATCH", "FWD",
                    "Featherweight short-wheelbase hatch with snappy turn-in",
                    175, 1080, 1, 0xFFC9472B,
                    "models/car_4.ivmesh", "thumbs/car_4.png",
                    STYLE_SEDAN, 0,
                    0.94f, 1.96f, 1.96f, 1.38f,
                    0.772f, -1.16f, 1.14f,
                    -0.36f, 1.29f, 0.08f, 0.28f, 1.01f,
                    -0.36f, 1.01f, -0.46f, 0.84f,
                    -0.36f, 1.03f, -0.648f, 0.90f,
                    1.04f, -1.20f, 1.56f, -0.27f,
                    0.038f, 1.425f, -0.290f, 0.088f, 0.024f,
                    0.915f, 1.125f, -0.525f, 0.072f, 0.038f,
                    new float[][]{{0.50f, 0.32f, 1.96f}},
                    true, 4),

            // 5: Apex GT Supercar (Exotic Mid-Engine GT Concept silhouette, de-badged) — twin center titanium diffuser exhausts
            new Entry(5, "APEX GT", "APEX GT SUPERCAR", "EXOTIC SUPERCAR", "RWD",
                    "Ultra-low aerodynamic GT with 8400 RPM redline",
                    610, 1290, 0, 0xFF2462B8,
                    "models/car_5.ivmesh", "thumbs/car_5.png",
                    STYLE_COUPE, 2,
                    1.08f, 2.31f, 2.31f, 1.14f,
                    1.018f, -1.34f, 1.36f,
                    -0.36f, 1.03f, 0.14f, 0.48f, 0.77f,
                    -0.36f, 0.77f, -0.43f, 0.82f,
                    -0.36f, 0.835f, -0.572f, 0.90f,
                    0.90f, -1.39f, 1.18f, -0.10f,
                    0.00f, 1.070f, -0.196f, 0.096f, 0.023f,
                    1.130f, 0.945f, -0.320f, 0.068f, 0.032f,
                    new float[][]{{-0.17f, 0.28f, 2.35f}, {0.17f, 0.28f, 2.35f}},
                    false, 5)
    };

    private VehicleCatalog() {}

    public static int clampId(int type) {
        return Math.max(0, Math.min(COUNT - 1, type));
    }

    public static Entry get(int type) {
        return ENTRIES[clampId(type)];
    }

    public static int styleOf(int type) {
        return get(type).bodyStyle;
    }

    public static int soundArchetypeOf(int type) {
        return get(type).soundArchetype;
    }
}
