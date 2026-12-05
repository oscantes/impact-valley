package com.impactvalley.mobile;

/** Rest-space zones of the painted shell that can leave the player vehicle. */
final class BodyPanelRegion {
    static final int NONE = -1;
    static final int HOOD = 0;
    static final int TRUNK = 1;
    static final int LEFT_DOOR = 2;
    static final int RIGHT_DOOR = 3;

    private BodyPanelRegion() { }

    /**
     * Classifies a body triangle by its undamaged centroid. These coordinates
     * use the renderer's local shell frame: Y is measured above the road, while
     * Z points from the nose toward the tail. The boundaries leave both fenders,
     * the roof rails, rocker panels, and the cabin pillars on the main cage.
     */
    static int at(int vehicleType, float x, float y, float z) {
        int style = VehicleCatalog.styleOf(vehicleType);
        float ax = Math.abs(x);
        if (z > -2.37f && z < -1.16f && ax < .68f && y > .69f)
            return HOOD;

        if (style == VehicleCatalog.STYLE_UTILITY) {
            if (z > 2.51f && ax < .83f && y > .60f && y < 1.25f)
                return TRUNK;
        } else if (z > 1.13f && z < 2.34f && ax < .68f && y > .66f) {
            return TRUNK;
        }

        float doorRear = style == VehicleCatalog.STYLE_UTILITY ? .57f : 1.04f;
        float doorTop = style == VehicleCatalog.STYLE_COUPE ? 1.08f : 1.13f;
        if (z > -1.04f && z < doorRear && ax > .72f
                && y > .44f && y < doorTop)
            return x < 0f ? LEFT_DOOR : RIGHT_DOOR;
        return NONE;
    }

    /** Side glass follows the detached door; windscreen and rear glass stay. */
    static int sideGlassAt(int vehicleType, float x, float y, float z) {
        int style = VehicleCatalog.styleOf(vehicleType);
        if (Math.abs(x) < .56f || y < 1.03f || y > 1.77f)
            return NONE;
        float front = style == VehicleCatalog.STYLE_UTILITY ? -1.02f : -.88f;
        float rear = style == VehicleCatalog.STYLE_UTILITY ? .58f
                : style == VehicleCatalog.STYLE_COUPE ? .61f : .98f;
        if (z < front || z > rear)
            return NONE;
        return x < 0f ? LEFT_DOOR : RIGHT_DOOR;
    }
}
