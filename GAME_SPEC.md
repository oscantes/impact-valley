# Impact Valley Mobile: game specification

Impact Valley Mobile is an original landscape Android driving and crash sandbox. The goal is an enjoyable 3D simulation with distinct vehicles, explorable roads and off-road terrain, touch controls, and damage that changes both the car's shape and behavior. BeamNG.drive is a physics reference only; no BeamNG code, branding, maps, or art is used.

## Required playable behavior

1. Drive a sedan, pickup, or sports coupe on roads with acceleration, braking, reverse, steering, loss of grip, and roll/airborne motion.
2. Simulate four independent wheel suspensions at a fixed physics time step; show wheel travel on uneven ground.
3. Make frontal, side, rear, and rollover impacts deform the impacted body area persistently. Impact strength changes damage depth and beam failure. All three vehicles use shaped body meshes rather than rectangular shells.
4. Make damage reduce engine power or alter steering, suspension, or traction. Reset and repair must restore a playable car.
5. Provide landscape touch controls and a speed, RPM, gear, and damage HUD, plus keyboard controls for development.
6. Package a signed debug APK installable on a Samsung Galaxy S24 Ultra.
7. Place autonomous cars on the road network. They must move, avoid traffic where practical, and physically collide with the player.
8. Provide a usable driver cockpit camera, original synthesized engine/tire/crash sounds, twelve upgrade categories through level five, and tire/driver-assist setup.
9. Include autonomous traffic on the long road network, selectable starts and destinations, replay, and repeatable challenges.

## Current limits and further scope

The player car uses a hybrid deformable body around a rigid chassis, and AI vehicles use simpler physics. Front and rear bumpers, individual wheels, the hood, trunk lid or pickup tailgate, and side doors can detach. Hardware-verified tuning is still a goal. Graphics quality settings, garage, challenges, replay, and map navigation are implemented in source. Device performance and controls remain to be checked on the target phone.

## Acceptance checks

The primary manual checks are road driving; individual wheel travel on bumps; localized frontal and side deformation; visibly greater damage from severe impacts; damaged handling; reset and repair; AI traffic and collisions; all six forward gears and reverse; upgrades; tire pressure setup; cockpit visibility; stereo audio; wet-road control; replay; navigation; repeated crashes and camera changes; and recognizable, original 3D visuals. Android frame rate and device stability require measurement on hardware.
