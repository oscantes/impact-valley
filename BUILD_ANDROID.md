# Android build and installation

## Requirements

- Windows PowerShell.
- Android SDK at `%LOCALAPPDATA%\Android\Sdk`, with platform 36 and build tools 36.0.0.
- Eclipse Temurin JDK 21 at `C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot`.

No Gradle, external packages, or native toolchain is required.

## Build

From the project directory:

```powershell
./build_android.ps1
```

For local checks, run `./run_simulation_tests.ps1` and
`./tools/validate_shaders.ps1`. The shader check uses the validator installed
with the Android SDK emulator package.

The script writes `dist/ImpactValleyMobile-debug.apk`, signed with a local debug key under `local-signing/`. Keep that key if you want future debug builds to install as updates over the previous build. `./build_android.ps1 -Clean` removes temporary build files but keeps the signing key.

The build uses `tools/AndroidJavaCompile.java` to invoke the JDK compiler. This avoids a command-line JDK 21 ZIP filesystem cleanup diagnostic seen in this workspace. Compiled classes go into one temporary JAR before D8, keeping the Windows command line within its length limit. The script verifies the APK signature and checks its package/version, launch activity, SDK levels, and OpenGL ES requirement before printing the SHA-256 hash. Treat a nonzero script exit or missing APK as a failed build.

## Install on a Galaxy S24 Ultra

Copy the APK to the phone and open it. Android may ask you to allow installs from the file manager used to open it. Alternatively, with USB debugging enabled:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r .\dist\ImpactValleyMobile-debug.apk
```

The app is landscape, requires OpenGL ES 3, and has minimum Android API level 26. It is a debug build for direct installation, not a Play Store release. Its Java-only package has no CPU ABI restriction.

## Verify package locally

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot'
$env:PATH = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:PATH
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --verbose .\dist\ImpactValleyMobile-debug.apk
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\aapt.exe" dump badging .\dist\ImpactValleyMobile-debug.apk
```

Package checks do not prove the app runs correctly on a phone; device tests belong in `PROGRESS.md`. The image in `preview/` is a code-derived visual preview, not a capture from a running APK.
