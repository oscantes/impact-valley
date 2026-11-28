# Impact Valley Mobile

A native Android driving and crash sandbox built in Java with OpenGL ES 3. The signed debug APK is at `dist/ImpactValleyMobile-debug.apk` and can be installed directly on a Galaxy S24 Ultra.

## Drive

- **PLAY** starts free drive at the crash facility on the highway. **MAP** offers seven starts, including both highway directions, the rest area, scenic road, bridge, and north frontage road. **HANDLING TEST AREA** opens a drag strip, skidpad, and nine-gate slalom.
- The touch HUD has steering, throttle, brake, handbrake, camera, view reset, repair, car reset, route, replay, separate Pause and Menu controls. Pause freezes the road view with small Resume/Menu buttons. Settings includes buttons, wheel, tilt, and slider steering modes, automatic wipers (on by default), menu click sounds, automatic or six-speed sequential shifting, Low/Medium/High graphics, and sound options.
- Three distinct cars have denser shaped deformable bodies with localized impact ridges. Their bumpers, individual wheels, hood, trunk lid or pickup tailgate, and side doors can separate after heavy crashes. The damage screen shows structural and mechanical condition; repair restores the car.
- Twenty-six AI cars use highway and local routes, including the long north frontage road. Free-drive starts and resets distribute them over paved positions instead of repeating one layout. There are seven challenges, ten route destinations, a twenty-second replay, and twelve upgrade categories with levels zero through five, including turbo. Each car saves its own installed stages.
- The crash facility has movable cones, barrels, crates, and breakable short barriers. Road signs, fences, light poles, and guardrails along the highway bend and break under vehicle impacts. The slalom cones have collision bodies. Detached vehicle parts can collide with each other, traffic, props, scenery, and the player's car.
- Garage **TUNE PRESETS** saves three complete setups per vehicle, including parts, tire pressure, assists, and paint. The handling area measures acceleration, 100–0 km/h braking, skidpad control, and slalom time for comparison in the garage.
- The engine, road, impact, turbo, rain, traffic, and menu click sounds are original real-time synthesis with layered, stereo-positioned crashes. Rain washes over the outside and taps against the roof and windshield from the cockpit. The sports coupe uses a performance six-cylinder sound profile.
- The cockpit has a lower instrument hood and wheel for a clearer seated road view, a deformable visible hood, driver head-look camera, working speed, RPM, and gear instruments, windshield rain, and automatic wipers. An eighteen-minute day–night cycle starts at noon; headlights and cockpit lighting come on when the sky darkens. High graphics adds varied roadside vegetation, pavement wear, and distant landmarks along the streamed straight.

## Build and verify

On Windows with the installed Android SDK 36 and Eclipse Temurin JDK 21:

```powershell
.\run_simulation_tests.ps1
.\build_android.ps1
.\build_web.ps1 -PublishDocs
.\serve_web.ps1
.\measure_code.ps1
```

`build_android.ps1` compiles, packages, aligns, signs, and verifies the APK without Gradle or network dependencies. The debug signing key stays in `local-signing/` so subsequent builds can install as updates. `build_web.ps1` compiles the same shared pure-Java simulation, renderer, HUD, and audio synth to a WebGL 2 browser bundle in `dist/web/` (and syncs `docs/` for GitHub Pages when `-PublishDocs` is passed). See [Android build instructions](BUILD_ANDROID.md), [web hosting guide](WEB_HOSTING.md), and [phone play test](PLAYTEST.md).

## Validation status

Version 0.14.0 has 59 registered pure Java simulation test classes. Its Android package and four shaders pass the build checks; the app contains 16,885 nonblank, non-comment code lines. The programmatic image in `preview/` is a code-derived visual preview, not a capture from a running APK. The user confirmed an earlier build launched and ran on a Galaxy S24 Ultra and supplied cockpit footage; version 0.14.0 still needs a phone play test. See [progress](PROGRESS.md) for the verification record and [architecture](ARCHITECTURE.md) for the physics and rendering design.
