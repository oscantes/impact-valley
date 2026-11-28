package com.impactvalley.mobile;

/** A loose wheel crossing the parked player's shell must meet the body. */
public final class DetachedDebrisPlayerTest {
    private static final float STEP = 1f / 120f;

    public static void main(String[] args) {
        lowWheelMustNotCrossPlayer();
        elevatedWheelCanClearPlayer();
        fastWheelMeetsEachShellEnd();
        rotatedShellFacesWheel();
        newDebrisClearsItsOwnShell();
        System.out.println("Detached debris player contact tests passed");
    }

    private static void lowWheelMustNotCrossPlayer() {
        Simulation simulation = prepared();
        Simulation.DetachedPart wheel = simulation.car.detachedParts[
                Simulation.PART_FRONT_LEFT_WHEEL];
        wheel.active = true;
        wheel.x = simulation.car.x;
        wheel.z = simulation.car.z - 5f;
        wheel.y = simulation.car.y - .665f;
        wheel.vz = 30f;
        float furthest = wheel.z;
        for (int frame = 0; frame < 60; frame++) {
            simulation.step(STEP, null);
            furthest = Math.max(furthest, wheel.z);
        }
        System.out.printf("low wheel across parked car: furthestZ=%.3f front=%.3f%n",
                furthest, simulation.car.z - 2.43f);
        if (furthest > simulation.car.z - 1.1f)
            throw new AssertionError("Loose wheel passed through the parked player car");
    }

    private static void elevatedWheelCanClearPlayer() {
        Simulation simulation = prepared();
        Simulation.DetachedPart wheel = simulation.car.detachedParts[
                Simulation.PART_FRONT_LEFT_WHEEL];
        wheel.active = true;
        wheel.x = simulation.car.x;
        wheel.z = simulation.car.z - 5f;
        wheel.y = simulation.car.y + 3f;
        wheel.vz = 30f;
        // At 30 m/s, crossing from five metres ahead to beyond the rear takes
        // more than 20 slices; 36 slices leave comfortable clearance.
        for (int frame = 0; frame < 36; frame++) simulation.step(STEP, null);
        if (wheel.z <= simulation.car.z + 1.5f || wheel.vz <= 0f)
            throw new AssertionError("Elevated wheel falsely struck the player car");
    }

    private static void fastWheelMeetsEachShellEnd() {
        float[] front = {2.43f, 2.48f, 2.46f};
        float[] rear = {2.42f, 2.58f, 2.44f};
        for (int vehicle = 0; vehicle < 3; vehicle++) {
            for (int direction = 0; direction < 2; direction++) {
                Simulation simulation = prepared(vehicle);
                Simulation.DetachedPart wheel = simulation.car.detachedParts[
                        Simulation.PART_FRONT_LEFT_WHEEL];
                wheel.active = true;
                wheel.x = simulation.car.x;
                wheel.z = simulation.car.z + (direction == 0 ? -4.2f : 4.2f);
                wheel.y = simulation.car.y - .665f;
                wheel.vz = direction == 0 ? 500f : -500f;
                simulation.step(STEP, null);
                float gap = direction == 0
                        ? simulation.car.z - front[vehicle] - .39f - wheel.z
                        : wheel.z - simulation.car.z - rear[vehicle] - .39f;
                System.out.printf("fast player contact: type=%d side=%s gap=%.3f "
                                + "carSpeed=%.2f km/h%n", vehicle,
                        direction == 0 ? "front" : "rear", gap,
                        simulation.car.speedKmh);
                if (gap < -.05f || Math.abs(simulation.car.speedKmh) > 5f
                        || simulation.car.structuralHealth < .96f
                        || !simulation.car.damageEvents.isEmpty())
                    throw new AssertionError("Fast debris crossed a shell or overreacted");
            }
        }
    }

    private static void rotatedShellFacesWheel() {
        Simulation simulation = prepared();
        simulation.car.yaw = (float) (Math.PI * .5);
        Simulation.DetachedPart wheel = simulation.car.detachedParts[
                Simulation.PART_FRONT_LEFT_WHEEL];
        wheel.active = true;
        wheel.x = simulation.car.x + 4.2f;
        wheel.z = simulation.car.z;
        wheel.y = simulation.car.y - .665f;
        wheel.vx = -500f;
        simulation.step(STEP, null);
        if (wheel.x < simulation.car.x + 2.43f + .39f - .05f)
            throw new AssertionError("Wheel crossed the rotated front shell");
    }

    private static void newDebrisClearsItsOwnShell() {
        Simulation simulation = prepared();
        Simulation.DetachedPart wheel = simulation.car.detachedParts[
                Simulation.PART_FRONT_LEFT_WHEEL];
        wheel.active = true;
        wheel.x = simulation.car.x - .88f;
        wheel.z = simulation.car.z - 1.48f;
        wheel.y = simulation.car.y - .65f;
        wheel.vx = -5f;
        simulation.step(STEP, null);
        if (wheel.x < simulation.car.x - 1.1f)
            throw new AssertionError("Freshly detached wheel hit its own shell");
    }

    private static Simulation prepared() {
        return prepared(0);
    }

    private static Simulation prepared(int vehicleType) {
        Simulation simulation = new Simulation();
        simulation.selectVehicle(vehicleType);
        simulation.car.x = 0f;
        simulation.car.z = 1000f;
        simulation.car.y = Simulation.terrainHeight(0f, 1000f) + 1.075f;
        for (Simulation.TrafficCar traffic : simulation.trafficCars) traffic.active = false;
        return simulation;
    }
}
