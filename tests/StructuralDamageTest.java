package com.impactvalley.mobile;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Focused deterministic checks for local yielding, progressive beam failure, and repair. */
public final class StructuralDamageTest {
    private static final float STEP = 1f / 120f;
    private static final Method ADD_DAMAGE;
    private static final Field BEAMS;

    static {
        try {
            ADD_DAMAGE = Simulation.class.getDeclaredMethod("addDamage",
                    float.class, float.class, float.class, float.class,
                    float.class, float.class, float.class, float.class);
            ADD_DAMAGE.setAccessible(true);
            BEAMS = Simulation.class.getDeclaredField("beams");
            BEAMS.setAccessible(true);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    public static void main(String[] args) throws Exception {
        oneSideYieldsLocally();
        repeatedImpactsFractureBeamsAndReinforcementHelps();
        bodyLocationsHaveDifferentMechanicalConsequences();
        repairRestoresEveryMember();
        stressRemainsFiniteAtPhysicsRate();
        System.out.println("Structural damage tests passed");
    }

    private static void oneSideYieldsLocally() throws Exception {
        Simulation simulation = new Simulation();
        impact(simulation, -.97f, .16f, 0f, 1f, 0f, 0f, .42f, 17f);
        settle(simulation, 48);

        float leftHealth = averageBeamHealth(simulation, -1);
        float rightHealth = averageBeamHealth(simulation, 1);
        check(leftHealth < rightHealth - .12f,
                "left side impact should weaken nearby members more than right side members");
        check(simulation.car.leftDoorDamage > .4f
                        && simulation.car.rightDoorDamage == 0f,
                "left door damage should stay on the struck side");
        check(simulation.car.wheelDamage[0] == 0f && simulation.car.wheelDamage[2] == 0f,
                "a hit at the middle of a door should not break a distant wheel mount");

        float[] left = new float[3], right = new float[3];
        simulation.car.sampleStructuralDisplacement(-.82f, .18f, 0f, left, 0);
        simulation.car.sampleStructuralDisplacement(.82f, .18f, 0f, right, 0);
        check(Math.abs(left[0]) > Math.abs(right[0]) + .015f,
                "softened left panel should bend inward more than the untouched right panel");
    }

    private static void repeatedImpactsFractureBeamsAndReinforcementHelps() throws Exception {
        Simulation stock = new Simulation();
        Simulation reinforced = new Simulation();
        reinforced.car.upgradeStructure = 5;
        float previousHealth = 1f;
        for (int hit = 0; hit < 4; hit++) {
            impact(stock, -.97f, .16f, 0f, 1f, 0f, 0f, .40f, 18f);
            impact(reinforced, -.97f, .16f, 0f, 1f, 0f, 0f, .40f, 18f);
            settle(stock, 18);
            settle(reinforced, 18);
            float currentHealth = averageBeamHealth(stock, -1);
            check(currentHealth <= previousHealth + .0001f,
                    "repeated contacts should not heal weakened members");
            previousHealth = currentHealth;
        }
        check(stock.car.fracturedBeamCount > 0,
                "repeated high-energy impacts should fracture local beams");
        check(reinforced.car.fracturedBeamCount < stock.car.fracturedBeamCount,
                "structure upgrade should preserve more members after the same impacts");
        check(averageBeamHealth(reinforced, -1) > averageBeamHealth(stock, -1) + .04f,
                "reinforcement should preserve average beam integrity on the struck side");
    }

    private static void bodyLocationsHaveDifferentMechanicalConsequences() throws Exception {
        Simulation frontLeft = new Simulation();
        impact(frontLeft, -.88f, .05f, -1.48f, 0f, 0f, 1f, .32f, 14f);
        check(frontLeft.car.wheelDamage[0] > .1f && frontLeft.car.wheelAlignment[0] < -.01f,
                "front-left hit should damage and misalign the front-left suspension");
        check(frontLeft.car.wheelDamage[1] == 0f && frontLeft.car.wheelDamage[2] == 0f,
                "front-left wheel impact should not damage unrelated wheel mounts");
        check(frontLeft.car.engineHealth < 1f && frontLeft.car.aeroDamage > 0f,
                "frontal hit should harm the engine and opened bodywork should add drag");

        Simulation roof = new Simulation();
        impact(roof, 0f, .76f, 0f, 0f, -1f, 0f, .36f, 14f);
        check(roof.car.roofDamage > .4f && roof.car.glassDamage > .4f,
                "roof impact should damage roof and glazing");
        check(roof.car.leftDoorDamage == 0f && roof.car.rightDoorDamage == 0f,
                "central roof hit should not mark either door");

        Simulation rear = new Simulation();
        impact(rear, 0f, .10f, 1.70f, 0f, 0f, -1f, .34f, 13f);
        check(rear.car.trunkDamage > .2f && rear.car.rearBumperDamage > .2f,
                "rear collision should damage the trunk and rear bumper");
        check(rear.car.engineHealth == 1f,
                "rear collision should not directly destroy the front-mounted engine");
    }

    private static void repairRestoresEveryMember() throws Exception {
        Simulation simulation = new Simulation();
        for (int i = 0; i < 4; i++) {
            impact(simulation, -.97f, .16f, 0f, 1f, 0f, 0f, .40f, 18f);
            settle(simulation, 18);
        }
        check(simulation.car.fracturedBeamCount > 0,
                "repair setup should contain failed beams");
        simulation.repair();
        check(simulation.car.fracturedBeamCount == 0
                        && simulation.car.structuralHealth == 1f,
                "repair should restore the structural status");
        check(simulation.car.leftDoorDamage == 0f && simulation.car.aeroDamage == 0f,
                "repair should close bent panels and remove drag penalty");
        check(simulation.car.damageEvents.isEmpty(),
                "repair should clear visible impact records");
        for (Object beam : beamArray(simulation)) {
            check(readFloat(beam, "health") == 1f,
                    "repair should restore every member's health");
            check(Math.abs(readFloat(beam, "restLength")
                            - readFloat(beam, "originalLength")) < .00001f,
                    "repair should restore every member's original length");
        }
        for (Simulation.StructuralNode node : simulation.car.structuralNodes) {
            check(node.damage == 0f && node.plasticX == 0f
                            && node.plasticY == 0f && node.plasticZ == 0f,
                    "repair should remove panel weakening and permanent offsets");
            check(node.x == node.restX && node.y == node.restY && node.z == node.restZ,
                    "repair should restore every visible cage point");
        }
    }

    private static void stressRemainsFiniteAtPhysicsRate() throws Exception {
        Simulation simulation = new Simulation();
        for (int hit = 0; hit < 32; hit++) {
            float side = hit % 2 == 0 ? -1f : 1f;
            float station = (hit % 3 - 1) * .70f;
            impact(simulation, side * .97f, .16f, station,
                    -side, 0f, 0f, .55f, 30f);
            settle(simulation, 24);
        }
        check(simulation.car.fracturedBeamCount > 0,
                "severe repeated strikes should produce actual member failure");
        check(simulation.car.fracturedBeamCount < beamArray(simulation).length,
                "localized strikes should not destroy every member of the vehicle");
        for (Object beam : beamArray(simulation)) {
            float health = readFloat(beam, "health");
            float rest = readFloat(beam, "restLength");
            check(Float.isFinite(health) && health >= 0f && health <= 1f,
                    "beam health should stay finite and bounded");
            check(Float.isFinite(rest) && rest > 0f && rest < 2f,
                    "beam rest lengths should remain physically bounded");
        }
        for (Simulation.StructuralNode node : simulation.car.structuralNodes) {
            check(Float.isFinite(node.x) && Float.isFinite(node.y) && Float.isFinite(node.z),
                    "cage nodes should stay finite after repeated severe impacts");
            check(Math.abs(node.x - node.restX) < 3f
                            && Math.abs(node.y - node.restY) < 3f
                            && Math.abs(node.z - node.restZ) < 3f,
                    "cage nodes should not leave the vehicle after repeated impacts");
        }
    }

    private static void impact(Simulation simulation, float x, float y, float z,
                               float nx, float ny, float nz, float depth, float speed)
            throws Exception {
        ADD_DAMAGE.invoke(simulation, x, y, z, nx, ny, nz, depth, speed);
    }

    private static void settle(Simulation simulation, int steps) {
        for (int i = 0; i < steps; i++) simulation.step(STEP, null);
    }

    private static float averageBeamHealth(Simulation simulation, int side) throws Exception {
        float total = 0f;
        int count = 0;
        for (Object beam : beamArray(simulation)) {
            float x = readFloat(beam, "midX");
            float z = readFloat(beam, "midZ");
            if (x * side <= .55f || Math.abs(z) >= 1.25f) continue;
            total += readFloat(beam, "health");
            count++;
        }
        check(count > 0, "test region must contain structural members");
        return total / count;
    }

    private static Object[] beamArray(Simulation simulation) throws Exception {
        return (Object[]) BEAMS.get(simulation);
    }

    private static float readFloat(Object instance, String fieldName) throws Exception {
        Field field = instance.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.getFloat(instance);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
