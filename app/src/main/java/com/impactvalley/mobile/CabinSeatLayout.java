package com.impactvalley.mobile;

/** Seat dimensions and rear glazing plane shared by all rendered body styles. */
final class CabinSeatLayout {
    static final class Seat {
        final float z, cushionY, backY, backHeight, headY, headHeight;
        final float backZ, headZ;

        Seat(float z, float cushionY, float backY, float backHeight,
             float headY, float headHeight, float backZ, float headZ) {
            this.z = z;
            this.cushionY = cushionY;
            this.backY = backY;
            this.backHeight = backHeight;
            this.headY = headY;
            this.headHeight = headHeight;
            this.backZ = backZ;
            this.headZ = headZ;
        }

        float headrestRearZ() { return headZ + .06f; }
        float headrestTopY() { return headY + headHeight * .5f; }
        float backRearZ() { return backZ + .08f; }
        float backTopY() { return backY + backHeight * .5f; }
    }

    private CabinSeatLayout() {}

    static Seat seat(int type, boolean rear) {
        if (rear && type == 1) throw new IllegalArgumentException("pickup has one row");
        float z = rear ? type == 2 ? .74f : .67f : -.05f;
        float cushionY = rear ? type == 2 ? .73f : .81f
                : type == 2 ? .83f : .91f;
        float backY = rear ? type == 2 ? .96f : 1.05f
                : type == 2 ? 1.10f : 1.22f;
        float backHeight = rear ? type == 2 ? .30f : .35f : .45f;
        float headY = rear ? type == 2 ? 1.14f : 1.27f
                : type == 2 ? 1.29f : type == 1 ? 1.54f : 1.51f;
        float headHeight = rear ? .11f : .15f;
        return new Seat(z, cushionY, backY, backHeight, headY, headHeight,
                z + (rear ? .11f : .20f), z + (rear ? .04f : .27f));
    }

    static float rearGlassRoofZ(int type) {
        return type == 1 ? .47f : type == 2 ? .48f : .62f;
    }

    static float rearGlassRoofY(int type) {
        return type == 1 ? 1.72f : type == 2 ? 1.42f : 1.61f;
    }

    static float rearGlassDeckZ(int type) {
        return type == 1 ? .64f : type == 2 ? 1.49f : 1.06f;
    }

    static float rearGlassDeckY(int type) {
        return type == 1 ? 1.14f : type == 2 ? .95f : 1.13f;
    }

    static float rearGlassRoofHalfWidth(int type) {
        return type == 1 ? .62f : type == 2 ? .58f : .60f;
    }

    static float rearGlassDeckHalfWidth(int type) {
        return type == 2 ? .77f : .78f;
    }

    static float rearGlassHeight(int type, float z) {
        float roofZ = rearGlassRoofZ(type);
        float fraction = (z - roofZ) / (rearGlassDeckZ(type) - roofZ);
        return rearGlassRoofY(type)
                + (rearGlassDeckY(type) - rearGlassRoofY(type)) * fraction;
    }

    static float rearGlassHalfWidth(int type, float z) {
        float fraction = (z - rearGlassRoofZ(type))
                / (rearGlassDeckZ(type) - rearGlassRoofZ(type));
        return rearGlassRoofHalfWidth(type)
                + (rearGlassDeckHalfWidth(type) - rearGlassRoofHalfWidth(type))
                * fraction;
    }
}
