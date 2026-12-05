package com.impactvalley.mobile;

/** Seated eye, instrument and windshield geometry shared by the three cabins. */
final class CockpitSightline {
    private CockpitSightline() {}

    static float eyeY(int type) {
        int s = VehicleCatalog.styleOf(type);
        return s == 1 ? 1.57f : s == 2 ? 1.30f : 1.45f;
    }

    static float eyeZ() { return .06f; }

    static float dashboardDrop(int type) {
        int s = VehicleCatalog.styleOf(type);
        return s == 1 ? .04f : s == 2 ? .26f : .14f;
    }

    static float steeringWheelY(int type) {
        int s = VehicleCatalog.styleOf(type);
        return s == 1 ? 1.14f : s == 2 ? .91f : 1.03f;
    }

    static float binnacleTopY(int type) {
        return 1.235f - dashboardDrop(type) + .285f * .5f;
    }

    static float windshieldSillY(int type) {
        int s = VehicleCatalog.styleOf(type);
        return s == 1 ? 1.12f : s == 2 ? 1.04f : 1.10f;
    }

    static float windshieldSillZ(int type) {
        int s = VehicleCatalog.styleOf(type);
        return s == 1 ? -1.13f : s == 2 ? -.99f : -.98f;
    }

    /** Eye position adjusted for imported flexbody shells whose real roof & column differ from procedural shells. */
    static float flexbodyEyeX(int type, boolean hasFlexbody) {
        return hasFlexbody ? VehicleCatalog.get(type).eyeX : -0.35f;
    }

    static float flexbodyEyeY(int type, boolean hasFlexbody) {
        return hasFlexbody ? VehicleCatalog.get(type).eyeY : eyeY(type);
    }

    static float flexbodyEyeZ(int type, boolean hasFlexbody) {
        return hasFlexbody ? VehicleCatalog.get(type).eyeZ : eyeZ();
    }
}
