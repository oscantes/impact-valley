package com.impactvalley.mobile;

/** Air-load checks use fixed inputs so handling changes remain reproducible. */
public final class VehicleAerodynamicsTest {
    private static final VehicleAerodynamics.Result AIR = new VehicleAerodynamics.Result();

    public static void main(String[] args) {
        stoppedVehicleHasNoAirLoadInStillAir();
        dragOpposesForwardAndReverseTravel();
        vehicleShapesHaveDifferentHighwayDrag();
        upgradesAddAxleLoadWithFiniteDragCost();
        damageSpoilsAeroAndOpenDoorsIncreaseDrag();
        oneSidedDoorDamageProducesMirroredYawMoment();
        groundEffectFadesWhenTheCarLeavesTheRoad();
        crosswindPushesAndYawsTheCar();
        verticalAirDragOpposesAirborneMotion();
        gustsAreDeterministicAndBounded();
        forceIsRotationInvariantAndBounded();
        System.out.println("Vehicle aerodynamics tests passed");
    }

    private static void stoppedVehicleHasNoAirLoadInStillAir() {
        evaluate(0, 0f, 0f, 0f, 0f, 0f, 0f, 1.075f, 5, 0f, 0f, 0f);
        near(AIR.forceX, 0f, .0001f, "stopped X force");
        near(AIR.forceY, 0f, .0001f, "stopped vertical force");
        near(AIR.forceZ, 0f, .0001f, "stopped Z force");
        near(AIR.yawTorque, 0f, .0001f, "stopped yaw torque");
    }

    private static void dragOpposesForwardAndReverseTravel() {
        evaluate(0, 0f, 0f, 0f, -40f, 0f, 0f, 1.075f, 0, 0f, 0f, 0f);
        check(AIR.forceZ > 500f, "drag should oppose a forward run");
        check(AIR.forceZ * -40f < 0f, "drag must remove kinetic energy");
        evaluate(0, 0f, 0f, 0f, 40f, 0f, 0f, 1.075f, 0, 0f, 0f, 0f);
        check(AIR.forceZ < -500f, "drag should oppose reversing at speed");
    }

    private static void vehicleShapesHaveDifferentHighwayDrag() {
        float[] drag = new float[3];
        for (int vehicle = 0; vehicle < 3; vehicle++) {
            evaluate(vehicle, 0f, 0f, 0f, -45f,
                    0f, 0f, 1.075f, 0, 0f, 0f, 0f);
            drag[vehicle] = AIR.dragForce;
        }
        check(drag[1] > drag[0] && drag[0] > drag[2],
                "pickup, sedan, and coupe drag should follow their different shapes");
        check(drag[1] < 1300f && drag[2] > 500f,
                "shape drag should remain in a believable road-speed range");
    }

    private static void upgradesAddAxleLoadWithFiniteDragCost() {
        evaluate(2, 0f, 0f, 0f, -50f, 0f, 0f, .965f, 0, 0f, 0f, 0f);
        float stockVertical = AIR.forceY;
        float stockDrag = AIR.dragForce;
        evaluate(2, 0f, 0f, 0f, -50f, 0f, 0f, .965f, 5, 0f, 0f, 0f);
        check(AIR.forceY < stockVertical - 1500f,
                "full aero package should add useful high-speed tire load");
        check(AIR.frontVerticalForce < 0f && AIR.rearVerticalForce < 0f,
                "upgraded aero should load both axles");
        check(AIR.dragForce > stockDrag && AIR.dragForce < stockDrag * 1.3f,
                "wing drag should cost some speed without dominating the drivetrain");
    }

    private static void damageSpoilsAeroAndOpenDoorsIncreaseDrag() {
        evaluate(0, 0f, 0f, 0f, -50f, 0f, 0f, 1.075f, 5, 0f, 0f, 0f);
        float cleanVertical = AIR.forceY;
        float cleanDrag = AIR.dragForce;
        evaluate(0, 0f, 0f, 0f, -50f, 0f, 0f, 1.075f, 5, 1f, 1f, 1f);
        check(AIR.forceY > cleanVertical + 1000f,
                "crushed aero should remove substantial downforce");
        check(AIR.dragForce > cleanDrag * 1.4f,
                "damaged panels should increase air resistance");
        float badlyDamagedDrag = AIR.dragForce;
        evaluate(0, 0f, 0f, 0f, -50f, 0f, 0f, 1.075f, 5, 1f, 0f, 0f);
        check(AIR.dragForce < badlyDamagedDrag,
                "door panel deformation should contribute separate drag");
    }

    private static void oneSidedDoorDamageProducesMirroredYawMoment() {
        // An open door adds drag away from the centerline. Its moment must point
        // toward the damaged side even if overall drag is equal left and right.
        evaluate(0, 0f, 0f, 0f, -50f, 0f, 0f, 1.075f, 0, 0f, 1f, 0f);
        float leftYawAt180 = AIR.yawTorque;
        float leftDrag = AIR.dragForce;
        evaluate(0, 0f, 0f, 0f, -50f, 0f, 0f, 1.075f, 0, 0f, 0f, 1f);
        float rightYawAt180 = AIR.yawTorque;
        near(AIR.dragForce, leftDrag, .001f, "mirrored damage drag");
        check(leftYawAt180 < -60f && rightYawAt180 > 60f,
                "one-sided door damage should create opposite yaw moments at 180 km/h");
        near(leftYawAt180, -rightYawAt180, .01f, "mirrored door yaw");

        evaluate(0, 0f, 0f, 0f, -69.4f, 0f, 0f, 1.075f, 0, 0f, 1f, 0f);
        check(AIR.yawTorque < leftYawAt180 * 1.7f,
                "door yaw moment should rise with airspeed squared at 250 km/h");

        evaluate(0, 0f, 0f, 0f, -69.4f, 9f, 0f, 1.075f, 0, 0f, 1f, 0f);
        float leftWithCrosswind = AIR.yawTorque;
        evaluate(0, 0f, 0f, 0f, -69.4f, 9f, 0f, 1.075f, 0, 0f, 0f, 1f);
        check(AIR.yawTorque - leftWithCrosswind > 300f,
                "door drag must keep its side-specific yaw moment during a 9 m/s crosswind");
        check(Math.abs(AIR.yawTorque) <= 4200f,
                "crosswind and damaged-door moments must remain bounded");
    }

    private static void groundEffectFadesWhenTheCarLeavesTheRoad() {
        evaluate(2, 0f, 0f, 0f, -48f, 0f, 0f, .72f, 5, 0f, 0f, 0f);
        float lowCarVertical = AIR.forceY;
        evaluate(2, 0f, 0f, 0f, -48f, 0f, 0f, 4f, 5, 0f, 0f, 0f);
        check(AIR.forceY > lowCarVertical + 900f,
                "ground effect should fade when all wheels leave the road");
    }

    private static void crosswindPushesAndYawsTheCar() {
        evaluate(0, 0f, 0f, 0f, -38f, 0f, 0f, 1.075f, 0, 0f, 0f, 0f);
        near(AIR.forceX, 0f, .0001f, "straight still-air side force");
        evaluate(0, 0f, 0f, 0f, -38f, 9f, 0f, 1.075f, 0, 0f, 0f, 0f);
        check(AIR.forceX > 200f, "wind from the left should push the car right");
        check(AIR.yawTorque < -100f,
                "side wind should turn the nose toward the incoming air");
        check(AIR.rollTorque < 0f, "side pressure should load the suspension laterally");
    }

    private static void verticalAirDragOpposesAirborneMotion() {
        evaluate(0, 0f, 0f, 12f, 0f, 0f, 0f, 4f, 0, 0f, 0f, 0f);
        check(AIR.forceY < -30f, "vertical air drag should oppose an upward jump");
        evaluate(0, 0f, 0f, -12f, 0f, 0f, 0f, 4f, 0, 0f, 0f, 0f);
        check(AIR.forceY > 30f, "vertical air drag should oppose a fall");
    }

    private static void gustsAreDeterministicAndBounded() {
        VehicleAerodynamics.Wind wind = new VehicleAerodynamics.Wind();
        VehicleAerodynamics.sampleWind(280f, -830f, 34f, wind);
        float firstX = wind.x, firstZ = wind.z;
        VehicleAerodynamics.sampleWind(280f, -830f, 34f, wind);
        near(wind.x, firstX, .00001f, "wind X repeatability");
        near(wind.z, firstZ, .00001f, "wind Z repeatability");
        VehicleAerodynamics.sampleWind(280f, -830f, 42f, wind);
        check(Math.abs(wind.x - firstX) > .01f || Math.abs(wind.z - firstZ) > .01f,
                "gust field should vary smoothly with simulation time");
        for (int time = 0; time < 2000; time += 31) {
            VehicleAerodynamics.sampleWind(-780f, 1410f, time, wind);
            check(Float.isFinite(wind.x) && Float.isFinite(wind.z)
                            && Math.abs(wind.x) < 6f && Math.abs(wind.z) < 2f,
                    "wind field must stay finite and road-driveable");
        }
    }

    private static void forceIsRotationInvariantAndBounded() {
        evaluate(0, 0f, 0f, 0f, -40f, 0f, 0f, 1.075f, 2, 0f, 0f, 0f);
        float straightDrag = AIR.dragForce;
        float straightLift = AIR.forceY;
        evaluate(0, (float) (Math.PI / 2), 40f, 0f, 0f,
                0f, 0f, 1.075f, 2, 0f, 0f, 0f);
        near(AIR.dragForce, straightDrag, .001f, "orientation independent drag");
        near(AIR.forceY, straightLift, .001f, "orientation independent lift");
        evaluate(1, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY,
                5000f, 10000f, -10000f, Float.NaN, 100, Float.NaN,
                Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY);
        check(Float.isFinite(AIR.forceX) && Float.isFinite(AIR.forceY)
                        && Float.isFinite(AIR.forceZ) && Float.isFinite(AIR.yawTorque)
                        && Float.isFinite(AIR.pitchTorque) && Float.isFinite(AIR.rollTorque),
                "bad input must not destabilize the fixed-step integrator");
        check(Math.hypot(AIR.forceX, AIR.forceZ) <= 18001f
                        && Math.abs(AIR.forceY) <= 7501f
                        && Math.abs(AIR.yawTorque) <= 4201f,
                "aerodynamic loads must remain physically bounded");
    }

    private static void evaluate(int vehicle, float yaw, float vx, float vy, float vz,
                                 float windX, float windZ, float rideHeight, int upgrade,
                                 float aeroDamage, float leftDoorDamage, float rightDoorDamage) {
        VehicleAerodynamics.evaluate(vehicle, yaw, vx, vy, vz, windX, windZ,
                rideHeight, upgrade, aeroDamage, leftDoorDamage, rightDoorDamage, AIR);
    }

    private static void near(float actual, float expected, float tolerance, String reason) {
        check(Math.abs(actual - expected) <= tolerance,
                reason + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
