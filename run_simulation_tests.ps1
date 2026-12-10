$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$jdk = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot\bin'
$out = Join-Path $projectRoot 'build\test-classes'
New-Item -ItemType Directory -Force -Path $out | Out-Null
$sourceRoot = Join-Path $projectRoot 'app\src\main\java\com\impactvalley\mobile'
$sourceNames = @('VehicleCatalog', 'FlexbodyMeshLoader', 'Simulation', 'RemotePlayer', 'PowertrainModel', 'GearboxModel', 'RoadNetwork', 'NurburgringGpTrack', 'LapTimer', 'TrafficPlanner', 'TrafficSpawnPlanner', 'VehicleSoundSynth', 'DriveSession', 'CrashChallenges', 'TireModel', 'VehicleAerodynamics', 'EngineThermalModel', 'DamageReport', 'ReplayBuffer', 'VehicleRewindBuffer', 'RouteNavigator', 'BrakeModel', 'WeatherSystem', 'SuspensionModel', 'StabilityControlModel', 'VehicleSetup', 'BodyPanelRegion', 'VehicleUpgradeCatalog', 'CameraSettings', 'CameraPoseModel', 'RoadsideLayout', 'CityDistrict', 'CabinSeatLayout', 'HandlingTestArea', 'CockpitSightline', 'GaragePresetCatalog', 'PreferenceStore', 'ControlBindings')
$testNames = @('SimulationSmokeTest', 'PowertrainTest', 'UpgradedPowertrainTest', 'ManualGearboxTest', 'ExhaustAfterfireTest', 'RoadNetworkTest', 'NurburgringGpCircuitTest', 'BridgeDriveTest', 'TrafficPlannerTest', 'TrafficPlannerWeatherTest', 'TrafficBrakingTest', 'FacilityJunctionYieldTest', 'TrafficLongRunProbe', 'TrafficLocalLongRunProbe', 'TrafficLocalWeatherDriveTest', 'TrafficNorthFrontageLongRunTest', 'TrafficResetVariationTest', 'TrafficRacingAndRandomnessTest', 'TrafficMovablePropContactTest', 'MovablePropObstacleTest', 'HighSpeedCollisionTest', 'RotationalImpactTest', 'StructuralDamageTest', 'CrashScenarioTest', 'BodyCollisionExtentTest', 'MovablePropPairTest', 'CrashFacilityPropsTest', 'DetachedBumperTest', 'DetachedWheelTest', 'DetachedPanelTest', 'DetachedDebrisObstacleTest', 'DetachedDebrisTrafficTest', 'DetachedDebrisPropTest', 'DetachedDebrisPlayerTest', 'DetachedDebrisPairTest', 'BodyPanelRegionTest', 'VehicleSoundSynthTest', 'VehicleSoundSynthTrafficNoiseTest', 'DriveSessionTest', 'CrashChallengesTest', 'TireModelTest', 'VehicleAerodynamicsTest', 'EngineThermalModelTest', 'DamageReportTest', 'ReplayBufferTest', 'RouteNavigatorTest', 'BrakeModelTest', 'WeatherSystemTest', 'DayNightCycleTest', 'WeatherDriveTest', 'SuspensionModelTest', 'StabilityControlModelTest', 'HighwayHandlingTest', 'VehicleSetupTest', 'VehicleUpgradeCatalogTest', 'CameraPoseModelTest', 'RoadsideLayoutTest', 'CityDistrictTest', 'CabinSeatLayoutTest', 'HandlingTestAreaTest', 'CockpitSightlineTest', 'GaragePresetCatalogTest', 'RoadsideImpactTest')
$benchmarkNames = @('SimulationFrameBenchmark', 'VehicleSoundSynthBenchmark', 'RoadNetworkQueryBenchmark')
$sources = @($sourceNames | ForEach-Object { Join-Path $sourceRoot "$_.java" } | Where-Object { Test-Path -LiteralPath $_ })
$tests = @($testNames | ForEach-Object { Join-Path (Join-Path $projectRoot 'tests') "$_.java" } | Where-Object { Test-Path -LiteralPath $_ })
$benchmarks = @($benchmarkNames | ForEach-Object { Join-Path (Join-Path $projectRoot 'tests') "$_.java" } | Where-Object { Test-Path -LiteralPath $_ })
& (Join-Path $jdk 'javac.exe') -encoding UTF-8 -d $out @sources @tests @benchmarks
if ($LASTEXITCODE -ne 0) { throw 'Pure Java test compilation failed.' }
foreach ($test in $testNames) {
    $testPath = Join-Path (Join-Path $projectRoot 'tests') "$test.java"
    if (-not (Test-Path -LiteralPath $testPath)) { continue }
    & (Join-Path $jdk 'java.exe') -cp $out "com.impactvalley.mobile.$test"
    if ($LASTEXITCODE -ne 0) { throw "$test failed." }
}
