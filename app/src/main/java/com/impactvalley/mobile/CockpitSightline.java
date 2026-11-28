package com.impactvalley.mobile;

/** Seated eye, instrument and windshield geometry shared by the three cabins. */
final class CockpitSightline {
    private CockpitSightline() {}

    static float eyeY(int type) {
        return type == 1 ? 1.57f : type == 2 ? 1.30f : 1.45f;
    }

    static float eyeZ() { return .06f; }

    static float dashboardDrop(int type) {
        // The raised instrument hood previously reached into the road view.
        return type == 1 ? .04f : type == 2 ? .26f : .14f;
    }

    static float steeringWheelY(int type) {
        return type == 1 ? 1.14f : type == 2 ? .91f : 1.03f;
    }

    static float binnacleTopY(int type) {
        return 1.235f - dashboardDrop(type) + .285f * .5f;
    }

    static float windshieldSillY(int type) {
        return type == 1 ? 1.12f : type == 2 ? 1.04f : 1.10f;
    }

    static float windshieldSillZ(int type) {
        return type == 1 ? -1.13f : type == 2 ? -.99f : -.98f;
    }
}
