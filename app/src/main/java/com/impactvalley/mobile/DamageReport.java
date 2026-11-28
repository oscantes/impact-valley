package com.impactvalley.mobile;

/**
 * Player-facing inspection of the actual structural cage and mechanical state.
 * Capture is deliberately read-only; it neither heals the car nor invents damage
 * that the physics model did not produce. One instance can be reused by the HUD.
 */
public final class DamageReport {
    public static final int FRONT = 0;
    public static final int REAR = 1;
    public static final int LEFT_SIDE = 2;
    public static final int RIGHT_SIDE = 3;
    public static final int ROOF = 4;
    public static final int UNDERBODY = 5;

    public static final int DRIVEABLE = 0;
    public static final int LIMITED = 1;
    public static final int CRITICAL = 2;

    public final float[] regionSeverity = new float[6];
    public final float[] wheelDamage = new float[4];
    public final float[] wheelAlignmentDegrees = new float[4];
    public final float[] tirePressureKpa = new float[4];
    public final float[] tireWear = new float[4];
    public final float[] tireTemperatureC = new float[4];
    public final float[] sidewallDamage = new float[4];
    public final boolean[] wheelDetached = new boolean[4];

    public int vehicleType;
    public boolean frontBumperDetached, rearBumperDetached;
    public boolean hoodDetached, trunkDetached, leftDoorDetached, rightDoorDetached;
    public int impactCount;
    public int fracturedBeams;
    public int serviceClass;
    public int mostDamagedRegion;
    public int latestImpactRegion;
    public float structureHealth;
    public float engineHealth;
    public float engineTemperatureC;
    public float glassDamage;
    public float aeroDamage;
    public float steeringBiasDegrees;
    public float maximumNodeDeflectionMetres;
    public float averageNodeDeflectionMetres;
    public float latestImpactDepthMetres;
    public float tractionEstimate;

    private final float[] nodeMaximum = new float[6];
    private final float[] nodeWeightedSum = new float[6];
    private final float[] nodeWeight = new float[6];

    public void capture(Simulation.Car car) {
        if (car == null) throw new NullPointerException("car");
        vehicleType = car.vehicleType;
        frontBumperDetached = car.detachedParts[0].active;
        rearBumperDetached = car.detachedParts[1].active;
        hoodDetached = car.detachedParts[Simulation.PART_HOOD].active;
        trunkDetached = car.detachedParts[Simulation.PART_TRUNK].active;
        leftDoorDetached = car.detachedParts[Simulation.PART_LEFT_DOOR].active;
        rightDoorDetached = car.detachedParts[Simulation.PART_RIGHT_DOOR].active;
        impactCount = car.damageEvents.size();
        fracturedBeams = car.fracturedBeamCount;
        structureHealth = clamp01(car.structuralHealth);
        engineHealth = clamp01(car.engineHealth);
        engineTemperatureC = finite(car.engineTemperature, 22f);
        glassDamage = clamp01(car.glassDamage);
        aeroDamage = clamp01(car.aeroDamage);
        steeringBiasDegrees = (float) Math.toDegrees(finite(car.steeringBias, 0f));
        maximumNodeDeflectionMetres = 0f;
        averageNodeDeflectionMetres = 0f;
        for (int i = 0; i < regionSeverity.length; i++) {
            nodeMaximum[i] = nodeWeightedSum[i] = nodeWeight[i] = 0f;
            regionSeverity[i] = 0f;
        }

        float wholeBodyDisplacement = 0f;
        for (Simulation.StructuralNode node : car.structuralNodes) {
            float dx = finite(node.x - node.restX, 0f);
            float dy = finite(node.y - node.restY, 0f);
            float dz = finite(node.z - node.restZ, 0f);
            float deflection = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            deflection = Math.min(2f, deflection);
            wholeBodyDisplacement += deflection;
            maximumNodeDeflectionMetres = Math.max(maximumNodeDeflectionMetres,
                    deflection);
            float localDamage = clamp01(node.damage);
            float severity = clamp01(deflection / .55f * .78f + localDamage * .35f);
            accumulate(FRONT, node.restZ < -1f ? 1f : 0f, severity, deflection);
            accumulate(REAR, node.restZ > 1f ? 1f : 0f, severity, deflection);
            float sideZone = Math.abs(node.restZ) < 1.35f ? 1f : .35f;
            accumulate(LEFT_SIDE, node.restX < -.6f ? sideZone : 0f,
                    severity, deflection);
            accumulate(RIGHT_SIDE, node.restX > .6f ? sideZone : 0f,
                    severity, deflection);
            accumulate(ROOF, node.restY > .55f ? 1f : 0f, severity,
                    deflection);
            accumulate(UNDERBODY, node.restY < -.10f ? 1f : 0f,
                    severity, deflection);
        }
        if (car.structuralNodes.length > 0)
            averageNodeDeflectionMetres = wholeBodyDisplacement
                    / car.structuralNodes.length;

        regionSeverity[FRONT] = max(regionFromNodes(FRONT),
                car.frontBumperDamage * .78f, car.hoodDamage * .84f,
                (1f - engineHealth) * .9f);
        if (frontBumperDetached) regionSeverity[FRONT] = Math.max(.9f,
                regionSeverity[FRONT]);
        if (hoodDetached) regionSeverity[FRONT] = Math.max(.9f,
                regionSeverity[FRONT]);
        regionSeverity[REAR] = max(regionFromNodes(REAR),
                car.rearBumperDamage * .75f, car.trunkDamage * .83f);
        if (rearBumperDetached) regionSeverity[REAR] = Math.max(.9f,
                regionSeverity[REAR]);
        if (trunkDetached) regionSeverity[REAR] = Math.max(.9f,
                regionSeverity[REAR]);
        regionSeverity[LEFT_SIDE] = max(regionFromNodes(LEFT_SIDE),
                car.leftDoorDamage * .88f,
                Math.max(car.wheelDamage[0], car.wheelDamage[2]) * .76f);
        regionSeverity[RIGHT_SIDE] = max(regionFromNodes(RIGHT_SIDE),
                car.rightDoorDamage * .88f,
                Math.max(car.wheelDamage[1], car.wheelDamage[3]) * .76f);
        if (leftDoorDetached) regionSeverity[LEFT_SIDE] = Math.max(.9f,
                regionSeverity[LEFT_SIDE]);
        if (rightDoorDetached) regionSeverity[RIGHT_SIDE] = Math.max(.9f,
                regionSeverity[RIGHT_SIDE]);
        regionSeverity[ROOF] = max(regionFromNodes(ROOF),
                car.roofDamage * .9f, glassDamage * .65f);
        regionSeverity[UNDERBODY] = max(regionFromNodes(UNDERBODY),
                (1f - structureHealth) * .58f);

        mostDamagedRegion = FRONT;
        for (int i = 1; i < regionSeverity.length; i++)
            if (regionSeverity[i] > regionSeverity[mostDamagedRegion])
                mostDamagedRegion = i;
        tractionEstimate = 1f;
        float worstWheel = 0f;
        for (int i = 0; i < 4; i++) {
            wheelDetached[i] = car.detachedParts[2 + i].active;
            wheelDamage[i] = clamp01(car.wheelDamage[i]);
            wheelAlignmentDegrees[i] = (float) Math.toDegrees(
                    finite(car.wheelAlignment[i], 0f));
            tirePressureKpa[i] = Math.max(0f,
                    finite(car.tires.pressureKpa[i], 0f));
            tireWear[i] = clamp01(car.tires.wear[i]);
            tireTemperatureC[i] = finite(car.tires.treadC[i], 22f);
            sidewallDamage[i] = clamp01(car.tires.sidewallDamage[i]);
            float pressureFactor = clamp01(tirePressureKpa[i] / 220f);
            float wheelTraction = (1f - wheelDamage[i] * .72f)
                    * (1f - tireWear[i] * .43f)
                    * (1f - sidewallDamage[i] * .24f)
                    * (.55f + .45f * pressureFactor);
            if (wheelDetached[i]) wheelTraction = 0f;
            tractionEstimate = Math.min(tractionEstimate, wheelTraction);
            worstWheel = Math.max(worstWheel,
                    wheelDetached[i] ? 1f : wheelDamage[i]);
        }
        latestImpactDepthMetres = 0f;
        latestImpactRegion = mostDamagedRegion;
        if (impactCount > 0) {
            Simulation.DamageEvent hit = car.damageEvents.get(impactCount - 1);
            latestImpactDepthMetres = Math.max(0f, finite(hit.depth, 0f));
            latestImpactRegion = classify(hit.localX, hit.localY, hit.localZ);
        }

        if (engineHealth < .12f || engineTemperatureC > 138f || worstWheel > .83f
                || structureHealth < .19f || tractionEstimate < .28f) {
            serviceClass = CRITICAL;
        } else if (engineHealth < .55f || engineTemperatureC > 115f || worstWheel > .40f
                || structureHealth < .58f || tractionEstimate < .55f
                || hoodDetached || trunkDetached || leftDoorDetached || rightDoorDetached
                || Math.abs(steeringBiasDegrees) > 3.5f) {
            serviceClass = LIMITED;
        } else {
            serviceClass = DRIVEABLE;
        }
    }

    private void accumulate(int region, float weight, float severity,
                            float deflection) {
        if (weight <= 0f) return;
        nodeMaximum[region] = Math.max(nodeMaximum[region], deflection);
        nodeWeightedSum[region] += weight * severity;
        nodeWeight[region] += weight;
    }

    private float regionFromNodes(int region) {
        if (nodeWeight[region] <= 0f) return 0f;
        float average = nodeWeightedSum[region] / nodeWeight[region];
        return clamp01(average * .73f
                + Math.min(1f, nodeMaximum[region] / .60f) * .27f);
    }

    public static int classify(float x, float y, float z) {
        if (y > .51f && Math.abs(x) < .72f) return ROOF;
        if (Math.abs(x) > .62f && Math.abs(z) < 1.45f)
            return x < 0f ? LEFT_SIDE : RIGHT_SIDE;
        if (z < -1.05f) return FRONT;
        if (z > 1.05f) return REAR;
        if (y < -.12f) return UNDERBODY;
        return Math.abs(x) > .2f
                ? x < 0f ? LEFT_SIDE : RIGHT_SIDE
                : z <= 0f ? FRONT : REAR;
    }

    public static String regionName(int region) {
        switch (region) {
            case FRONT: return "FRONT STRUCTURE";
            case REAR: return "REAR STRUCTURE";
            case LEFT_SIDE: return "LEFT BODY SIDE";
            case RIGHT_SIDE: return "RIGHT BODY SIDE";
            case ROOF: return "ROOF AND GLASS";
            case UNDERBODY: return "FLOOR AND FRAME";
            default: return "UNKNOWN AREA";
        }
    }

    public String serviceName() {
        return serviceClass == CRITICAL ? "CRITICAL" :
                serviceClass == LIMITED ? "LIMITED" : "DRIVEABLE";
    }

    private static float max(float a, float b) { return Math.max(a, b); }

    private static float max(float a, float b, float c) {
        return Math.max(a, Math.max(b, c));
    }

    private static float max(float a, float b, float c, float d) {
        return Math.max(Math.max(a, b), Math.max(c, d));
    }

    private static float finite(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, finite(value, 0f)));
    }
}
