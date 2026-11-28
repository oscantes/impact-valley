package com.impactvalley.mobile;

/** Checks model-specific headrest clearance against the rendered rear glass. */
public final class CabinSeatLayoutTest {
    public static void main(String[] args) {
        frontHeadrestsStayAheadOfRearGlassAndBehindDriver();
        rearHeadrestsAndBacksStayBelowSlopingGlass();
        System.out.println("Cabin seat layout tests passed");
    }

    private static void frontHeadrestsStayAheadOfRearGlassAndBehindDriver() {
        float[] roofRailHeights = {1.608f, 1.696f, 1.400f};
        for (int type = 0; type < 3; type++) {
            CabinSeatLayout.Seat front = CabinSeatLayout.seat(type, false);
            check(front.headrestRearZ() < CabinSeatLayout.rearGlassRoofZ(type) - .08f,
                    "front headrest extends into rear glazing on type " + type);
            check(front.headrestTopY() < roofRailHeights[type] - .015f,
                    "front headrest clips the cabin roof on type " + type);
            check(front.headZ - .06f > CockpitSightline.eyeZ() + .06f,
                    "driver eye must remain forward of headrest on type " + type);
        }
    }

    private static void rearHeadrestsAndBacksStayBelowSlopingGlass() {
        for (int type : new int[]{0, 2}) {
            CabinSeatLayout.Seat rear = CabinSeatLayout.seat(type, true);
            float headGlassY = CabinSeatLayout.rearGlassHeight(type,
                    rear.headrestRearZ());
            check(rear.headrestTopY() < headGlassY - .04f,
                    "rear headrest intersects glass on type " + type);
            float backGlassY = CabinSeatLayout.rearGlassHeight(type,
                    rear.backRearZ());
            check(rear.backTopY() < backGlassY - .04f,
                    "rear seatback intersects glass on type " + type);
            check(rear.headrestRearZ() < CabinSeatLayout.rearGlassDeckZ(type),
                    "rear headrest reaches the rear deck on type " + type);
            check(.40f + .125f < CabinSeatLayout.rearGlassHalfWidth(type,
                            rear.headrestRearZ()) - .03f,
                    "rear headrest enters a rear window pillar on type " + type);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
