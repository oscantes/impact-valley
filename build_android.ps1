param(
    [switch]$Clean,
    [int]$VersionCode = 14,
    [string]$VersionName = '0.14.0'
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$sdkRoot = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$buildTools = Join-Path $sdkRoot 'build-tools\36.0.0'
$androidJar = Join-Path $sdkRoot 'platforms\android-36\android.jar'
$jdkRoot = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot'
$compilerSource = Join-Path $PSScriptRoot 'tools\AndroidJavaCompile.java'

foreach ($required in @($androidJar, (Join-Path $buildTools 'aapt2.exe'), (Join-Path $buildTools 'd8.bat'), (Join-Path $jdkRoot 'bin\java.exe'), $compilerSource)) {
    if (-not (Test-Path -LiteralPath $required)) { throw "Required Android build tool is missing: $required" }
}

$env:JAVA_HOME = $jdkRoot
$env:PATH = (Join-Path $jdkRoot 'bin') + ';' + $env:PATH
$buildDir = Join-Path $projectRoot 'build'
$classDir = Join-Path $buildDir 'classes'
$dexDir = Join-Path $buildDir 'dex'
$resourceDir = Join-Path $buildDir 'resources'
$localAndroidJar = Join-Path $buildDir 'android-36.jar'
$distDir = Join-Path $projectRoot 'dist'
$signingDir = Join-Path $projectRoot 'local-signing'
$baseApk = Join-Path $buildDir 'base.apk'
$alignedApk = Join-Path $buildDir 'aligned.apk'
$outputApk = Join-Path $distDir 'ImpactValleyMobile-debug.apk'
$signingKey = Join-Path $signingDir 'androiddebug.ks'
$safeRoot = [System.IO.Path]::GetFullPath($projectRoot) + [System.IO.Path]::DirectorySeparatorChar
if ($VersionCode -lt 1 -or $VersionName -notmatch '^[0-9]+\.[0-9]+\.[0-9]+$') {
    throw 'VersionCode must be positive and VersionName must use major.minor.patch.'
}

if ($Clean -and (Test-Path -LiteralPath $buildDir)) {
    $resolved = [System.IO.Path]::GetFullPath($buildDir)
    if (-not $resolved.StartsWith($safeRoot, [System.StringComparison]::OrdinalIgnoreCase)) { throw "Unsafe build directory: $resolved" }
    Remove-Item -LiteralPath $buildDir -Recurse -Force
}

# Remove stale generated outputs before each build. Keep the local signing key.
foreach ($transient in @($classDir, $dexDir, $resourceDir)) {
    $resolved = [System.IO.Path]::GetFullPath($transient)
    if (-not $resolved.StartsWith($safeRoot, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Unsafe build output directory: $resolved"
    }
    if (Test-Path -LiteralPath $resolved) { Remove-Item -LiteralPath $resolved -Recurse -Force }
}

foreach ($directory in @($buildDir, $classDir, $dexDir, $resourceDir, $distDir, $signingDir)) {
    New-Item -ItemType Directory -Force -Path $directory | Out-Null
}

# Keep javac and D8 on the same platform API during this build.
Copy-Item -LiteralPath $androidJar -Destination $localAndroidJar -Force

$sources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'app\src\main\java') -Filter '*.java' -Recurse -File | ForEach-Object FullName)
if ($sources.Count -eq 0) { throw 'No Java source files found.' }
& (Join-Path $jdkRoot 'bin\java.exe') $compilerSource $localAndroidJar $classDir @sources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }

$classFile = Get-ChildItem -LiteralPath $classDir -Filter '*.class' -Recurse -File |
    Select-Object -First 1
if ($null -eq $classFile) { throw 'Java compilation produced no class files.' }
# D8 on Windows cannot accept an ever-growing list of class paths on one
# command line. A single temporary JAR keeps the input length bounded.
$classArchive = Join-Path $dexDir 'input-classes.jar'
& (Join-Path $jdkRoot 'bin\jar.exe') --create --file $classArchive -C $classDir .
if ($LASTEXITCODE -ne 0) { throw 'Packing compiled classes failed.' }
& (Join-Path $buildTools 'd8.bat') --min-api 26 --lib $localAndroidJar --output $dexDir $classArchive
if ($LASTEXITCODE -ne 0) { throw 'D8 dex compilation failed.' }

& (Join-Path $buildTools 'aapt2.exe') compile --dir (Join-Path $projectRoot 'app\src\main\res') -o $resourceDir
if ($LASTEXITCODE -ne 0) { throw 'AAPT2 resource compilation failed.' }
$compiledResources = @(Get-ChildItem -LiteralPath $resourceDir -Filter '*.flat' -File | ForEach-Object FullName)
& (Join-Path $buildTools 'aapt2.exe') link --auto-add-overlay --manifest (Join-Path $projectRoot 'app\src\main\AndroidManifest.xml') -I $androidJar --min-sdk-version 26 --target-sdk-version 35 --version-code $VersionCode --version-name $VersionName -o $baseApk @($compiledResources | ForEach-Object { '-R'; $_ })
if ($LASTEXITCODE -ne 0) { throw 'AAPT2 packaging failed.' }

Push-Location $dexDir
try {
    & (Join-Path $buildTools 'aapt.exe') add $baseApk 'classes.dex'
    if ($LASTEXITCODE -ne 0) { throw 'Adding classes.dex to APK failed.' }
} finally { Pop-Location }

& (Join-Path $buildTools 'zipalign.exe') -f 4 $baseApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw 'APK alignment failed.' }

if (-not (Test-Path -LiteralPath $signingKey)) {
    & (Join-Path $jdkRoot 'bin\keytool.exe') -genkeypair -keystore $signingKey -storetype JKS -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname 'CN=Android Debug,O=Impact Valley,C=TR' -noprompt
    if ($LASTEXITCODE -ne 0) { throw 'Debug signing key generation failed.' }
}

& (Join-Path $buildTools 'apksigner.bat') sign --ks $signingKey --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out $outputApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }

& (Join-Path $buildTools 'apksigner.bat') verify --verbose $outputApk
if ($LASTEXITCODE -ne 0) { throw 'Signed APK verification failed.' }

$badging = @(& (Join-Path $buildTools 'aapt.exe') dump badging $outputApk)
if ($LASTEXITCODE -ne 0) { throw 'APK manifest inspection failed.' }
$expectedPackage = "package: name='com.impactvalley.mobile' versionCode='$VersionCode' versionName='$VersionName'"
if (-not ($badging | Where-Object { $_.StartsWith($expectedPackage) })) {
    throw "APK package or version differs from the build request: $expectedPackage"
}
foreach ($requiredLine in @("sdkVersion:'26'", "targetSdkVersion:'35'",
        "launchable-activity: name='com.impactvalley.mobile.MainActivity'")) {
    if (-not ($badging | Where-Object { $_.StartsWith($requiredLine) })) {
        throw "APK manifest is missing: $requiredLine"
    }
}
if (-not ($badging | Where-Object { $_.Trim() -eq "uses-gl-es: '0x30000'" })) {
    throw 'APK does not declare OpenGL ES 3.0.'
}
$apkHash = (Get-FileHash -LiteralPath $outputApk -Algorithm SHA256).Hash
Write-Host "APK: $outputApk"
Write-Host "SHA-256: $apkHash"
