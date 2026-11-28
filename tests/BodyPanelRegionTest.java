package com.impactvalley.mobile;

/** Checks that removable skin zones leave the load-bearing shell visible. */
public final class BodyPanelRegionTest {
    public static void main(String[] args) {
        for (int type = 0; type < 3; type++) {
            same(BodyPanelRegion.at(type, 0f, 1.0f, -1.75f),
                    BodyPanelRegion.HOOD, "hood center");
            same(BodyPanelRegion.at(type, -.9f, .75f, 0f),
                    BodyPanelRegion.LEFT_DOOR, "left side skin");
            same(BodyPanelRegion.at(type, .9f, .75f, 0f),
                    BodyPanelRegion.RIGHT_DOOR, "right side skin");
            same(BodyPanelRegion.at(type, 0f, 1.65f, 0f),
                    BodyPanelRegion.NONE, "roof remains on cage");
            same(BodyPanelRegion.at(type, -.9f, .37f, 0f),
                    BodyPanelRegion.NONE, "rocker remains on cage");
            same(BodyPanelRegion.at(type, .88f, .90f, -1.65f),
                    BodyPanelRegion.NONE, "front fender remains on cage");
            same(BodyPanelRegion.at(type, -.88f, .90f, 1.65f),
                    BodyPanelRegion.NONE, "rear quarter remains on cage");
            same(BodyPanelRegion.sideGlassAt(type, -.74f, 1.38f, 0f),
                    BodyPanelRegion.LEFT_DOOR, "left door glass follows its panel");
            same(BodyPanelRegion.sideGlassAt(type, .74f, 1.38f, 0f),
                    BodyPanelRegion.RIGHT_DOOR, "right door glass follows its panel");
            same(BodyPanelRegion.sideGlassAt(type, 0f, 1.42f, -.7f),
                    BodyPanelRegion.NONE, "windscreen stays in its frame");
            same(BodyPanelRegion.sideGlassAt(type, 0f, 1.42f, .7f),
                    BodyPanelRegion.NONE, "rear glass stays in its frame");
        }
        same(BodyPanelRegion.at(0, 0f, .9f, 1.7f),
                BodyPanelRegion.TRUNK, "sedan trunk lid");
        same(BodyPanelRegion.at(2, 0f, .9f, 1.7f),
                BodyPanelRegion.TRUNK, "coupe rear deck lid");
        same(BodyPanelRegion.at(1, 0f, .7f, 1.7f),
                BodyPanelRegion.NONE, "pickup bed floor remains");
        same(BodyPanelRegion.at(1, 0f, .9f, 2.58f),
                BodyPanelRegion.TRUNK, "pickup tailgate");
        same(BodyPanelRegion.sideGlassAt(2, .76f, 1.20f, 1.0f),
                BodyPanelRegion.NONE, "coupe fixed rear quarter glass remains");
        System.out.println("Body panel region checks passed");
    }

    private static void same(int actual, int expected, String description) {
        if (actual != expected)
            throw new AssertionError(description + ": expected " + expected
                    + ", got " + actual);
    }
}
