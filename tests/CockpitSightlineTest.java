package com.impactvalley.mobile;

/** The instrument hood must remain below the driver's view through the glass. */
public final class CockpitSightlineTest {
    public static void main(String[] args) {
        for (int type = 0; type < 3; type++) {
            float eyeY = CockpitSightline.eyeY(type);
            float eyeZ = CockpitSightline.eyeZ();
            float topY = CockpitSightline.binnacleTopY(type);
            float topZ = -.52f;
            float sillZ = CockpitSightline.windshieldSillZ(type);
            float sightlineAtGlass = eyeY + (topY - eyeY)
                    * (sillZ - eyeZ) / (topZ - eyeZ);
            check(sightlineAtGlass < CockpitSightline.windshieldSillY(type) - .01f,
                    "instrument hood obscures the road in cabin " + type);
            check(eyeY > topY + .17f,
                    "the seated eye is too close to the instrument hood in cabin " + type);
            check(CockpitSightline.steeringWheelY(type) + .194f * .90f
                            < eyeY - .16f,
                    "the wheel rim obscures the view in cabin " + type);
            float readoutY = 1.265f - CockpitSightline.dashboardDrop(type)
                    - .035f;
            float readoutBelowEye = (float) Math.atan2(eyeY - readoutY,
                    eyeZ - (-.443f));
            check(readoutBelowEye - .035f < Math.toRadians(37f - 1f),
                    "speed readout falls below the cockpit camera in cabin " + type);
        }
        System.out.println("Cockpit sightline tests passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
