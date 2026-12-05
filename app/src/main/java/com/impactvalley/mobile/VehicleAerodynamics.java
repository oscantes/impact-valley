package com.impactvalley.mobile;

/** Air loads for the three playable chassis. All distances use metres and forces use newtons. */
public final class VehicleAerodynamics {
    private static final float HALF_AIR_DENSITY = 0.6125f;
    private static final float MAX_AIR_SPEED = 120f;
    private static final float MAX_HORIZONTAL_FORCE = 18000f;
    private static final float MAX_VERTICAL_FORCE = 7500f;
    private static final float MAX_YAW_TORQUE = 4200f;
    private static final float MAX_PITCH_TORQUE = 3000f;
    private static final float MAX_ROLL_TORQUE = 3000f;
    private static final float DOOR_DRAG_FRACTION = .105f;
    private static final float DOOR_OFFSET_METRES = .86f;

    /** Drag area, side area, lift area, and center of pressure vary by body shape. */
    private static final Shape[] SHAPES = {
            new Shape(.69f, 2.10f, .13f, .51f, 1.15f, .29f, 1.075f), // 0: Valley 100 Sedan
            new Shape(.95f, 3.05f, .25f, .49f, 1.62f, .40f, 1.195f), // 1: Ridgeline 4x4 SUV
            new Shape(.53f, 1.78f, -.14f, .56f, 1.02f, .25f, .965f), // 2: Vortex M4 Coupe
            new Shape(.76f, 2.25f, .16f, .50f, 1.24f, .31f, 1.065f), // 3: Stern 300 Classic
            new Shape(.64f, 1.92f, .14f, .48f, .96f, .30f, 1.045f),  // 4: Koral 45 Hot Hatch
            new Shape(.46f, 1.56f, -.32f, .58f, .94f, .22f, .905f)   // 5: Apex GT Supercar
    };

    private static final class Shape {
        final float dragArea, sideArea, liftArea, rearLoadShare;
        final float yawMomentArea, pressureHeight, referenceRideHeight;

        Shape(float dragArea, float sideArea, float liftArea, float rearLoadShare,
              float yawMomentArea, float pressureHeight, float referenceRideHeight) {
            this.dragArea = dragArea;
            this.sideArea = sideArea;
            this.liftArea = liftArea;
            this.rearLoadShare = rearLoadShare;
            this.yawMomentArea = yawMomentArea;
            this.pressureHeight = pressureHeight;
            this.referenceRideHeight = referenceRideHeight;
        }
    }

    /** Caller-owned output: reuse one instance on every physics step. */
    public static final class Result {
        public float forceX, forceY, forceZ;
        public float yawTorque, pitchTorque, rollTorque;
        /** Signed upward force at each axle; a negative value adds tire load. */
        public float frontVerticalForce, rearVerticalForce;
        public float airSpeed, sideSlipRadians, dragForce, sideForce;

        public void clear() {
            forceX = forceY = forceZ = 0f;
            yawTorque = pitchTorque = rollTorque = 0f;
            frontVerticalForce = rearVerticalForce = 0f;
            airSpeed = sideSlipRadians = dragForce = sideForce = 0f;
        }
    }

    /** Deterministic ambient wind at a position and elapsed simulation time. */
    public static final class Wind {
        public float x, z;
    }

    private VehicleAerodynamics() {
    }

    /**
     * Evaluates air loads in world axes. At yaw zero the car points toward negative Z.
     * Ride height is chassis-center height above the driving surface, normally about 1 m.
     * Positive pitch means nose up; positive roll means right side up.
     */
    public static void evaluate(int vehicleType, float yaw,
                                float velocityX, float velocityY, float velocityZ,
                                float windX, float windZ, float rideHeight,
                                int aeroUpgrade, float aeroDamage,
                                float leftDoorDamage, float rightDoorDamage,
                                Result out) {
        if (out == null) throw new IllegalArgumentException("Aerodynamic result is required");
        out.clear();
        Shape shape = SHAPES[clamp(vehicleType, 0, SHAPES.length - 1)];
        float heading = finite(yaw, 0f);
        float bodyVx = clamp(finite(velocityX, 0f), -150f, 150f);
        float bodyVy = clamp(finite(velocityY, 0f), -100f, 100f);
        float bodyVz = clamp(finite(velocityZ, 0f), -150f, 150f);
        float airX = bodyVx - clamp(finite(windX, 0f), -35f, 35f);
        float airZ = bodyVz - clamp(finite(windZ, 0f), -35f, 35f);
        float airSpeed = (float) Math.hypot(airX, airZ);
        if (airSpeed > MAX_AIR_SPEED) {
            float scale = MAX_AIR_SPEED / airSpeed;
            airX *= scale;
            airZ *= scale;
            airSpeed = MAX_AIR_SPEED;
        }
        out.airSpeed = airSpeed;
        if (airSpeed < .01f && Math.abs(bodyVy) < .01f) return;

        float sine = (float) Math.sin(heading);
        float cosine = (float) Math.cos(heading);
        float airForward = airX * sine - airZ * cosine;
        float airRight = airX * cosine + airZ * sine;
        float sideSlip = (float) Math.atan2(airRight, Math.abs(airForward) + 2f);
        out.sideSlipRadians = sideSlip;
        float yawFraction = Math.abs(airRight) / Math.max(airSpeed, .01f);
        int stage = clamp(aeroUpgrade, 0, 5);
        float damage = clamp(finite(aeroDamage, 0f), 0f, 1f);
        float leftDoor = clamp(finite(leftDoorDamage, 0f), 0f, 1f);
        float rightDoor = clamp(finite(rightDoorDamage, 0f), 0f, 1f);
        float doorDamage = leftDoor + rightDoor;

        // A broadside body presents more area, while open panels spoil attached airflow.
        float dragArea = shape.dragArea * (1f + .22f * yawFraction * yawFraction
                + .44f * damage + DOOR_DRAG_FRACTION * doorDamage)
                + .018f * stage;
        float dragScale = -HALF_AIR_DENSITY * dragArea * airSpeed;
        float dragX = dragScale * airX;
        float dragZ = dragScale * airZ;
        float lateralArea = shape.sideArea * (1f + .14f * damage + .08f * doorDamage);
        float sideForce = -HALF_AIR_DENSITY * lateralArea * airSpeed * airRight * .72f;
        out.dragForce = -dragScale * airSpeed;
        out.sideForce = sideForce;
        out.forceX = dragX + sideForce * cosine;
        out.forceZ = dragZ + sideForce * sine;
        float horizontalMagnitude = (float) Math.hypot(out.forceX, out.forceZ);
        if (horizontalMagnitude > MAX_HORIZONTAL_FORCE) {
            float scale = MAX_HORIZONTAL_FORCE / horizontalMagnitude;
            out.forceX *= scale;
            out.forceZ *= scale;
        }

        // The wing and floor lose ground effect as the chassis rises from the road.
        float height = clamp(finite(rideHeight, shape.referenceRideHeight), .45f, 6f);
        float groundEffect = clamp(shape.referenceRideHeight / height, .24f, 1.36f);
        float retainedAero = 1f - .72f * damage;
        float upgradeDownArea = (stage / 5f) * (.20f + 1.10f * groundEffect)
                * retainedAero;
        float bodyLiftArea = shape.liftArea * (1f - .45f * damage) + .12f * damage;
        float yawEfficiency = clamp(1f - .48f * yawFraction, .52f, 1f);
        float q = HALF_AIR_DENSITY * airSpeed * airSpeed;
        float verticalBodyForce = q * (bodyLiftArea - upgradeDownArea * yawEfficiency);
        verticalBodyForce = clamp(verticalBodyForce,
                -MAX_VERTICAL_FORCE, MAX_VERTICAL_FORCE);
        float rearShare = clamp(shape.rearLoadShare + .025f * stage / 5f,
                .42f, .62f);
        out.frontVerticalForce = verticalBodyForce * (1f - rearShare);
        out.rearVerticalForce = verticalBodyForce * rearShare;
        float verticalAirDrag = -HALF_AIR_DENSITY * .40f * Math.abs(bodyVy) * bodyVy;
        out.forceY = clamp(verticalBodyForce + verticalAirDrag,
                -MAX_VERTICAL_FORCE, MAX_VERTICAL_FORCE);

        // Pressure behind the center of mass tends to align the body with its flight path.
        // Each damaged door contributes its share of drag at the side of the car.
        // The longitudinal part of that force acts about the center of mass.
        float doorYawMoment = HALF_AIR_DENSITY * shape.dragArea * DOOR_DRAG_FRACTION
                * airSpeed * airForward * DOOR_OFFSET_METRES * (rightDoor - leftDoor);
        out.yawTorque = clamp(q * shape.yawMomentArea * (float) Math.sin(sideSlip)
                + doorYawMoment, -MAX_YAW_TORQUE, MAX_YAW_TORQUE);
        out.pitchTorque = clamp((out.frontVerticalForce - out.rearVerticalForce) * 1.18f,
                -MAX_PITCH_TORQUE, MAX_PITCH_TORQUE);
        out.rollTorque = clamp(-sideForce * shape.pressureHeight,
                -MAX_ROLL_TORQUE, MAX_ROLL_TORQUE);
    }

    /** Smooth, reproducible gusts; no random draws or frame-rate dependence. */
    public static void sampleWind(float worldX, float worldZ,
                                  float elapsedSeconds, Wind out) {
        if (out == null) throw new IllegalArgumentException("Wind output is required");
        float x = clamp(finite(worldX, 0f), -100000f, 100000f);
        float z = clamp(finite(worldZ, 0f), -100000f, 100000f);
        float t = clamp(finite(elapsedSeconds, 0f), 0f, 100000f);
        out.x = 2.4f + 1.8f * (float) Math.sin(.11f * t + .002f * x + .0007f * z)
                + 1.3f * (float) Math.sin(.29f * t - .0012f * z);
        out.z = -.4f + 1.2f * (float) Math.sin(.08f * t + .0013f * x - .002f * z);
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    private static float finite(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }
}
