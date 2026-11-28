package com.impactvalley.mobile;

/** Loose bodywork and wheels must not pass through the proving-ground crash wall. */
public final class DetachedDebrisObstacleTest {
    private static final float STEP = 1f / 60f;
    private static final int STEPS = 60;

    public static void main(String[] args) {
        StringBuilder failures = new StringBuilder();
        checkWallContact(Simulation.PART_FRONT_BUMPER, "front bumper", failures);
        checkWallContact(Simulation.PART_HOOD, "hood panel", failures);
        checkWallContact(Simulation.PART_FRONT_LEFT_WHEEL, "front wheel", failures);
        checkThinRail(false, failures);
        checkThinRail(true, failures);
        if (failures.length() != 0) throw new AssertionError(failures.toString());
        System.out.println("Detached debris obstacle tests passed");
    }

    private static void checkThinRail(boolean elevated, StringBuilder failures) {
        Simulation simulation = new Simulation();
        Simulation.Obstacle rail = null;
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES) {
            if (obstacle.kind == Simulation.Obstacle.RAIL
                    && Math.abs(obstacle.x + 8.8f) < .01f
                    && Math.abs(obstacle.z - 11f) < .01f) {
                rail = obstacle;
                break;
            }
        }
        check(rail != null && rail.active, "thin test rail must be active");
        simulation.car.z = 2000f;
        simulation.car.y = Simulation.terrainHeight(0f, 2000f) + 1.075f;
        Simulation.DetachedPart wheel =
                simulation.car.detachedParts[Simulation.PART_FRONT_LEFT_WHEEL];
        wheel.active = true;
        wheel.x = rail.x - 3.2f;
        wheel.z = rail.z;
        float ground = Simulation.terrainHeight(wheel.x, wheel.z);
        wheel.y = ground + (elevated ? 3f : .75f);
        wheel.vx = 62f;
        wheel.vy = wheel.vz = 0f;
        float farFace = rail.x + rail.width * .5f;
        float railTop = Simulation.terrainHeight(rail.x, rail.z) + rail.height;
        boolean crossed = false;
        for (int frame = 0; frame < 9; frame++) {
            simulation.step(STEP, null);
            if (wheel.x > farFace + .5f) crossed = true;
            if (!elevated && crossed && wheel.y - .39f < railTop)
                failures.append("wheel tunneled through 0.19 m rail at 62 m/s\n");
        }
        if (elevated && (!crossed || wheel.vx < 30f))
            failures.append("wheel bounced off rail despite clearing its top\n");
        System.out.printf("%s rail: endX=%.3f vx=%.2f y=%.2f top=%.2f%n",
                elevated ? "elevated" : "ground", wheel.x, wheel.vx,
                wheel.y, railTop);
    }

    private static void checkWallContact(int slot, String name, StringBuilder failures) {
        Simulation simulation = new Simulation();
        Simulation.Obstacle wall = crashWall();
        check(wall.active && wall.kind == Simulation.Obstacle.CONCRETE,
                "the concrete crash wall must be active");

        // Park the player far away so only the seeded loose part approaches the wall.
        simulation.car.x = 0f;
        simulation.car.z = 500f;
        simulation.car.y = RoadNetwork.drivingSurfaceHeight(0f, 500f,
                Simulation.terrainHeight(0f, 500f) + 1.075f) + 1.075f;
        Simulation.DetachedPart part = simulation.car.detachedParts[slot];
        part.active = true;
        part.x = wall.x;
        part.z = wall.z + wall.depth * .5f + 2f;
        part.y = Simulation.terrainHeight(part.x, part.z) + .75f;
        part.vx = part.vy = 0f;
        part.vz = -17f;

        float farFace = wall.z - wall.depth * .5f;
        float nearFace = wall.z + wall.depth * .5f;
        float wallTop = Simulation.terrainHeight(wall.x, wall.z) + wall.height;
        float smallestZ = part.z;
        boolean tunneled = false;
        boolean rebounded = false;
        for (int frame = 0; frame < STEPS; frame++) {
            simulation.step(STEP, null);
            check(Float.isFinite(part.x) && Float.isFinite(part.y)
                            && Float.isFinite(part.z), name + " must remain finite");
            smallestZ = Math.min(smallestZ, part.z);
            if (part.vz > .5f) rebounded = true;
            if (part.z < farFace - .15f
                    && Math.abs(part.x - wall.x) < wall.width * .5f
                    && part.y < wallTop) tunneled = true;
        }
        if (tunneled) failures.append(name).append(" crossed the concrete wall: minZ=")
                .append(smallestZ).append(", farFace=").append(farFace).append('\n');
        if (smallestZ < nearFace - .08f || !rebounded)
            failures.append(name).append(" failed firm wall contact: minZ=")
                    .append(smallestZ).append(", nearFace=").append(nearFace)
                    .append(", rebound=").append(rebounded).append('\n');
        System.out.printf("%s wall: minZ=%.3f nearFace=%.3f rebound=%s%n",
                name, smallestZ, nearFace, rebounded);
    }

    private static Simulation.Obstacle crashWall() {
        for (Simulation.Obstacle obstacle : Simulation.OBSTACLES)
            if (obstacle.kind == Simulation.Obstacle.CONCRETE
                    && Math.abs(obstacle.x + 34f) < .01f
                    && Math.abs(obstacle.z + 72f) < .01f)
                return obstacle;
        throw new AssertionError("proving-ground concrete crash wall missing");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
