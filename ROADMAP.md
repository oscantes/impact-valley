# Development roadmap

## Implemented in source

- Native Android landscape game, offline build, installable debug APK, and verified v2/v3 signature.
- Three distinct shaped cars, a 3.4 km highway corridor and connected side roads including a 1.4 km north frontage loop, seven map starts, ten route destinations, movable props and breakable short barriers, bridge and underpass, and twenty-six AI cars with emergency following response and brake lamps.
- Six forward gears, reverse, optional manual shifting, engine and turbo upgrades, tire heat/pressure/wear, independent struts, brake fade, aero balance, rain, wet roads, and hydroplaning.
- 105 structural nodes, persistent beam and panel damage, front and rear bumper, individual wheel, hood, trunk lid or tailgate, and side-door debris with swept wall, rail, moving AI, player-shell, movable-prop, and loose-part contact, damaged handling, inspection and repair, seven challenges, and a 20-second replay with recorded weather. Movable props also contact fixed scenery, each other, and AI cars.
- Cockpit and external cameras, stereo synthesized audio, twelve upgrade categories saved independently for each car, cutout-aware touch HUD, settings, and garage setup. Wet highway and local traffic adjust speed, gap, and braking to lower grip; brake heat uses ABS-applied torque.

## Device validation: open

Install and play on the Galaxy S24 Ultra. Drive a long straight, shift through all gears, encounter AI cars, crash each body region, repair, replay, and test cockpit audio. Check pause/resume, landscape rotation, display cutouts, touch layout, graphics levels, weather, and tire tuning. Collect frame time, memory, temperature, and audio latency. Fix issues shown by those measurements.

Exit criterion: repeated driving and crashes on the target phone without fatal errors or unusable frame rate. No hardware run has been recorded yet.

## Deeper simulation: open

Calibrate crash force and structural stiffness against controlled speed/angle scenarios. Improve collision contact distribution, structural feedback into the chassis, and AI suspension/damage fidelity. Current damage is a hybrid cage plus rigid chassis.

Exit criterion: impact location and energy predict deformation and mechanical consequences consistently, with no high-speed tunnelling or numerical instability.

## Release quality: open

Add accessibility and control calibration from device feedback, profile GPU draw calls, fix screen-size issues, and test on a midrange Android device. Prepare release signing and versioning only after device validation. The present debug APK is intended for direct installation and user testing.
