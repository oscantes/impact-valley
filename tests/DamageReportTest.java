package com.impactvalley.mobile;

/** Confirms inspection reflects persistent physics state without changing it. */
public final class DamageReportTest {
    private static int assertions;

    public static void main(String[] args) {
        cleanVehicleHasCleanReport();
        localRegionsReflectImpacts();
        tireAndWheelFailuresLimitDriving();
        detachedPartsAppearAsCriticalFailures();
        overheatingAppearsInServiceClass();
        roofDamageAndRepairAreVisible();
        System.out.println("Damage report tests passed (" + assertions + " assertions)");
    }

    private static void cleanVehicleHasCleanReport() {
        Simulation sim = new Simulation();
        DamageReport report = new DamageReport();
        report.capture(sim.car);
        check(report.serviceClass == DamageReport.DRIVEABLE,
                "Pristine car is driveable");
        check(report.impactCount == 0 && report.fracturedBeams == 0,
                "Pristine car has no structural hits");
        check(report.maximumNodeDeflectionMetres < .001f,
                "Pristine cage has no permanent displacement");
        for (int i = 0; i < 6; i++)
            check(report.regionSeverity[i] < .001f,
                    "No region is pre-damaged");
        for (int i = 0; i < 4; i++)
            check(Math.abs(report.tirePressureKpa[i] - 230f) < .01f,
                    "All tires start at the prescribed cold pressure");
    }

    private static void localRegionsReflectImpacts() {
        Simulation sim = new Simulation();
        Simulation.Car car = sim.car;
        DamageReport report = new DamageReport();
        car.frontBumperDamage = .62f;
        car.hoodDamage = .48f;
        car.engineHealth = .74f;
        car.structuralHealth = .81f;
        Simulation.StructuralNode front = null;
        for (Simulation.StructuralNode node : car.structuralNodes)
            if (node.restZ < -1.7f && node.restY < .2f) {
                front = node;
                break;
            }
        check(front != null, "The deformable cage has front structure nodes");
        front.z += .34f;
        front.damage = .45f;
        car.damageEvents.add(new Simulation.DamageEvent(0f, .03f, -2f,
                .72f, .23f, 0f, 0f, -1f));
        int eventCount = car.damageEvents.size();
        report.capture(car);
        check(report.mostDamagedRegion == DamageReport.FRONT,
                "Localized front collision is classified at the front");
        check(report.latestImpactRegion == DamageReport.FRONT,
                "Last event uses its local hit position");
        check(report.regionSeverity[DamageReport.FRONT]
                        > report.regionSeverity[DamageReport.REAR] + .2f,
                "Front damage does not contaminate the rear report");
        check(report.maximumNodeDeflectionMetres > .33f,
                "The report measures actual deformed node movement");
        check(car.damageEvents.size() == eventCount && front.z > front.restZ,
                "Inspection never mutates live damage state");
    }

    private static void tireAndWheelFailuresLimitDriving() {
        Simulation sim = new Simulation();
        Simulation.Car car = sim.car;
        DamageReport report = new DamageReport();
        car.rightDoorDamage = .54f;
        car.wheelDamage[1] = .64f;
        car.wheelAlignment[1] = .13f;
        car.tires.wear[1] = .40f;
        car.tires.sidewallDamage[1] = .35f;
        car.tires.pressureKpa[1] = 160f;
        car.damageEvents.add(new Simulation.DamageEvent(.92f, .0f, -.1f,
                .65f, .17f, 1f, 0f, 0f));
        report.capture(car);
        check(report.latestImpactRegion == DamageReport.RIGHT_SIDE,
                "Right door impact stays on the right side");
        check(report.serviceClass == DamageReport.LIMITED,
                "Bent wheel limits driving before complete failure");
        check(report.wheelAlignmentDegrees[1] > 7f,
                "Wheel toe is exposed in useful degrees");
        check(report.tractionEstimate < .55f,
                "Flat worn tire reduces estimated available traction");
        car.wheelDamage[1] = .92f;
        report.capture(car);
        check(report.serviceClass == DamageReport.CRITICAL,
                "Nearly detached wheel is critical");
    }

    private static void roofDamageAndRepairAreVisible() {
        Simulation sim = new Simulation();
        Simulation.Car car = sim.car;
        DamageReport report = new DamageReport();
        car.roofDamage = .72f;
        car.glassDamage = .8f;
        car.fracturedBeamCount = 9;
        car.damageEvents.add(new Simulation.DamageEvent(.1f, .72f, 0f,
                .9f, .27f, 0f, 1f, 0f));
        report.capture(car);
        check(report.latestImpactRegion == DamageReport.ROOF,
                "High central impact is a roof strike");
        check(report.fracturedBeams == 9,
                "Broken beam count is reported");
        check(report.regionSeverity[DamageReport.ROOF] > .6f,
                "Glass and roof damage contribute to roof severity");
        sim.repair();
        report.capture(car);
        check(report.impactCount == 0 && report.fracturedBeams == 0,
                "Repair clears recorded impacts and broken beams");
        check(report.regionSeverity[DamageReport.ROOF] < .001f,
                "Repair restores roof condition");
        check(report.serviceClass == DamageReport.DRIVEABLE,
                "Repaired car is driveable");
    }

    private static void detachedPartsAppearAsCriticalFailures() {
        Simulation sim = new Simulation();
        DamageReport report = new DamageReport();
        sim.car.detachedParts[0].active = true;
        sim.car.detachedParts[3].active = true;
        report.capture(sim.car);
        check(report.frontBumperDetached && !report.rearBumperDetached,
                "Inspection distinguishes a missing front bumper from the rear one");
        check(report.wheelDetached[1] && !report.wheelDetached[0],
                "Inspection identifies the specific missing wheel");
        check(report.tractionEstimate == 0f
                        && report.serviceClass == DamageReport.CRITICAL,
                "A missing wheel has no tire contact and needs critical service");
        check(report.regionSeverity[DamageReport.FRONT] >= .9f,
                "A lost front bumper raises the reported front damage");
        sim.repair();
        report.capture(sim.car);
        check(!report.frontBumperDetached && !report.wheelDetached[1]
                        && report.serviceClass == DamageReport.DRIVEABLE,
                "Repair clears detached-part warnings");
    }

    private static void overheatingAppearsInServiceClass() {
        Simulation sim = new Simulation();
        DamageReport report = new DamageReport();
        sim.car.engineTemperature = 123f;
        report.capture(sim.car);
        check(report.serviceClass == DamageReport.LIMITED,
                "An engine already losing power to heat needs attention");
        sim.car.engineTemperature = 145f;
        report.capture(sim.car);
        check(report.serviceClass == DamageReport.CRITICAL,
                "An engine taking heat damage needs critical service");
        sim.repair();
        report.capture(sim.car);
        check(report.serviceClass == DamageReport.DRIVEABLE,
                "Cooling and repair restore the service condition");
    }

    private static void check(boolean condition, String reason) {
        assertions++;
        if (!condition) throw new AssertionError(reason);
    }
}
