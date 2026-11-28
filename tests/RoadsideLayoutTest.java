package com.impactvalley.mobile;

/** World-coordinate scenery stays continuous as streamed windows move. */
public final class RoadsideLayoutTest {
    public static void main(String[] args) {
        qualityControlsSceneryDensity();
        landmarksDoNotRepeatOnAShortPeriod();
        roadsidePropsHaveVarietyAndQualityBudget();
        colourNoiseIsContinuousAcrossCellBoundaries();
        System.out.println("Roadside layout tests passed");
    }

    private static void qualityControlsSceneryDensity() {
        int[] counts = new int[3];
        boolean[] treeKinds = new boolean[3];
        for (int cell = -120; cell <= 120; cell++) {
            for (int side = -1; side <= 1; side += 2) {
                for (int quality = 0; quality < 3; quality++)
                    if (RoadsideLayout.treeVisible(cell, side, quality))
                        counts[quality]++;
                treeKinds[RoadsideLayout.treeKind(cell, side)] = true;
                float x = RoadsideLayout.treeDistance(cell, side);
                check(x >= 24f && x < 68f,
                        "trees must remain outside the highway shoulder");
            }
        }
        check(counts[0] < counts[1] && counts[1] < counts[2],
                "Low, Medium, and High should increase vegetation density");
        for (boolean seen : treeKinds)
            check(seen, "long roads should include pine, broadleaf, and scrub forms");
    }

    private static void landmarksDoNotRepeatOnAShortPeriod() {
        boolean[] types = new boolean[4];
        float minimumGap = Float.POSITIVE_INFINITY;
        float maximumGap = 0f;
        for (int cell = -60; cell <= 60; cell++) {
            types[RoadsideLayout.landmarkKind(cell)] = true;
            float here = RoadsideLayout.landmarkZ(cell);
            float next = RoadsideLayout.landmarkZ(cell + 1);
            float gap = next - here;
            minimumGap = Math.min(minimumGap, gap);
            maximumGap = Math.max(maximumGap, gap);
            check(gap > 130f, "landmark positions must not crowd one another");
            check(RoadsideLayout.landmarkDistance(cell) >= 58f,
                    "buildings must be set back from traffic");
        }
        for (boolean seen : types)
            check(seen, "the highway must contain every landmark form");
        check(maximumGap - minimumGap > 60f,
                "landmarks should not recur at a visibly fixed spacing");
        for (int cell = -15; cell <= 15; cell++) {
            check(RoadsideLayout.landmarkKind(cell)
                            != RoadsideLayout.landmarkKind(cell + 8)
                    || RoadsideLayout.landmarkSide(cell)
                            != RoadsideLayout.landmarkSide(cell + 8)
                    || Math.abs(RoadsideLayout.landmarkZ(cell)
                            - RoadsideLayout.landmarkZ(cell + 8)
                            + 8f * RoadsideLayout.LANDMARK_SPACING) > 1f,
                    "landmark composition should not repeat as an eight-cell tile");
        }
    }

    private static void roadsidePropsHaveVarietyAndQualityBudget() {
        int[] counts = new int[3];
        boolean[] kinds = new boolean[6];
        float shortestGap = Float.POSITIVE_INFINITY;
        for (int cell = -150; cell <= 150; cell++) {
            for (int quality = 0; quality < 3; quality++)
                if (RoadsideLayout.sceneryVisible(cell, quality)) counts[quality]++;
            int kind = RoadsideLayout.sceneryKind(cell);
            kinds[kind] = true;
            float z = RoadsideLayout.sceneryZ(cell);
            shortestGap = Math.min(shortestGap,
                    RoadsideLayout.sceneryZ(cell + 1) - z);
            check(RoadsideLayout.sceneryDistance(cell) >= 14f,
                    "scenery must clear the highway shoulder");
            check(RoadsideLayout.scenerySide(cell) != 0,
                    "scenery must be set on one side of the road");
        }
        check(counts[0] < counts[1] && counts[1] < counts[2],
                "more detailed graphics modes should draw more roadside props");
        check(shortestGap > 27f,
                "jittered roadside objects should not overlap consecutive cells");
        for (boolean seen : kinds)
            check(seen, "long roads should contain every roadside object kind");
    }

    private static void colourNoiseIsContinuousAcrossCellBoundaries() {
        for (int xCell = -4; xCell <= 4; xCell++) {
            for (int zCell = -4; zCell <= 4; zCell++) {
                float x = xCell * 23f, z = zCell * 31f;
                float before = RoadsideLayout.patchNoise(x - .01f, z);
                float after = RoadsideLayout.patchNoise(x + .01f, z);
                check(Math.abs(before - after) < .01f,
                        "high-quality colour noise should not draw tile seams");
                check(RoadsideLayout.patchNoise(x, z) >= 0f
                                && RoadsideLayout.patchNoise(x, z) <= 1f,
                        "colour noise must stay inside its palette range");
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
