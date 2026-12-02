param(
    [switch]$Clean,
    [switch]$PublishDocs
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$jdkRoot = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot'
$javac = Join-Path $jdkRoot 'bin\javac.exe'
$java = Join-Path $jdkRoot 'bin\java.exe'
$teavmDir = Join-Path $projectRoot 'tools\teavm'
$teavmVersion = '0.14.1'

$cliJar = Join-Path $teavmDir "teavm-cli-$teavmVersion-all.jar"
$apisJar = Join-Path $teavmDir "teavm-jso-apis-$teavmVersion.jar"
$jsoJar = Join-Path $teavmDir "teavm-jso-$teavmVersion.jar"
$interopJar = Join-Path $teavmDir "teavm-interop-$teavmVersion.jar"

New-Item -ItemType Directory -Force -Path $teavmDir | Out-Null
$downloads = @(
    @{ Path = $cliJar; Url = "https://repo1.maven.org/maven2/org/teavm/teavm-cli/$teavmVersion/teavm-cli-$teavmVersion-all.jar" },
    @{ Path = $apisJar; Url = "https://repo1.maven.org/maven2/org/teavm/teavm-jso-apis/$teavmVersion/teavm-jso-apis-$teavmVersion.jar" },
    @{ Path = $jsoJar; Url = "https://repo1.maven.org/maven2/org/teavm/teavm-jso/$teavmVersion/teavm-jso-$teavmVersion.jar" },
    @{ Path = $interopJar; Url = "https://repo1.maven.org/maven2/org/teavm/teavm-interop/$teavmVersion/teavm-interop-$teavmVersion.jar" }
)
foreach ($item in $downloads) {
    if (-not (Test-Path -LiteralPath $item.Path)) {
        Write-Host "Downloading $(Split-Path -Leaf $item.Path)..."
        curl.exe -fSL $item.Url -o $item.Path
        if ($LASTEXITCODE -ne 0) { throw "Failed to download $($item.Url)" }
    }
}

$buildWebDir = Join-Path $projectRoot 'build\web-classes'
$distWebDir = Join-Path $projectRoot 'dist\web'
if ($Clean -and (Test-Path -LiteralPath $buildWebDir)) { Remove-Item -Recurse -Force $buildWebDir }
if (Test-Path -LiteralPath $buildWebDir) { Remove-Item -Recurse -Force $buildWebDir }
New-Item -ItemType Directory -Force -Path $buildWebDir, $distWebDir | Out-Null

$sharedRoot = Join-Path $projectRoot 'app\src\main\java\com\impactvalley\mobile'
$androidOnly = @(
    'MainActivity.java',
    'InputOverlay.java',
    'AudioEngine.java',
    'AndroidGlApi.java',
    'AndroidUiCanvas.java',
    'AndroidPreferences.java'
)
$sharedSources = @(Get-ChildItem -LiteralPath $sharedRoot -Filter '*.java' -File |
    Where-Object { $androidOnly -notcontains $_.Name } |
    ForEach-Object FullName)
$webSources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'web\src\main\java') -Filter '*.java' -Recurse -File |
    ForEach-Object FullName)
$allSources = $sharedSources + $webSources

Write-Host "Compiling $($allSources.Count) Java sources ($($sharedSources.Count) shared + $($webSources.Count) web)..."
$compileCp = "$jsoJar;$apisJar;$interopJar"
& $javac -encoding UTF-8 -cp $compileCp -d $buildWebDir @allSources
if ($LASTEXITCODE -ne 0) { throw 'Web Java compilation failed.' }

Write-Host 'Compiling Java bytecode to browser JS via TeaVM...'
$servicesDir = Join-Path $buildWebDir 'META-INF\services'
New-Item -ItemType Directory -Force -Path $servicesDir | Out-Null
[System.IO.File]::WriteAllText(
    (Join-Path $servicesDir 'org.teavm.vm.spi.TeaVMPlugin'),
    "org.teavm.platform.plugin.PlatformPlugin`norg.teavm.jso.impl.JSOPlugin`norg.teavm.metaprogramming.impl.MetaprogrammingPlugin`n",
    [System.Text.UTF8Encoding]::new($false)
)
$webCompiler = Join-Path $projectRoot 'tools\WebCompile.java'
& $java -cp $cliJar $webCompiler com.impactvalley.web.WebApp $distWebDir app.js $buildWebDir $jsoJar $apisJar $interopJar
if ($LASTEXITCODE -ne 0) { throw 'TeaVM compilation failed.' }

Copy-Item -Path (Join-Path $projectRoot 'web\public\*') -Destination $distWebDir -Recurse -Force

$gitHash = 'dev'
try {
    $rev = (& git -C $projectRoot rev-parse --short HEAD 2>$null)
    if ($LASTEXITCODE -eq 0 -and $rev) { $gitHash = $rev.Trim() }
    $dirty = (& git -C $projectRoot status --porcelain -- app web build_web.ps1 2>$null)
    if ($dirty) { $gitHash = "$gitHash*" }
} catch { }
$buildStamp = (Get-Date).ToString('yyyy-MM-dd HH:mm')
$cacheBust = (Get-Date).ToString('yyyyMMddHHmmss')
$bullet = [char]0x2022
$buildRevLabel = "v0.14.0  $bullet  REV $gitHash  $bullet  $buildStamp"

$distIndex = Join-Path $distWebDir 'index.html'
$indexHtml = [System.IO.File]::ReadAllText($distIndex, [System.Text.UTF8Encoding]::new($false))
$revScript = "<script>window.__ivmBuildRev = '$buildRevLabel';</script>"
$indexHtml = $indexHtml.Replace('<script src="multiplayer.js"></script>', "$revScript`n  <script src=`"multiplayer.js?v=$cacheBust`"></script>")
$indexHtml = $indexHtml.Replace('<script src="engine-sampler.js"></script>', "<script src=`"engine-sampler.js?v=$cacheBust`"></script>")
$indexHtml = $indexHtml.Replace('<script src="menu-music.js"></script>', "<script src=`"menu-music.js?v=$cacheBust`"></script>")
$indexHtml = $indexHtml.Replace('<script src="app.js" onload="main()"></script>', "<script src=`"app.js?v=$cacheBust`" onload=`"main()`"></script>")
[System.IO.File]::WriteAllText($distIndex, $indexHtml, [System.Text.UTF8Encoding]::new($false))
Write-Host "Build revision: $buildRevLabel"

$bundle = Get-Item (Join-Path $distWebDir 'app.js')
Write-Host ("Web bundle: {0} ({1:N1} KB)" -f $bundle.FullName, ($bundle.Length / 1024.0))

if ($PublishDocs) {
    $docsDir = Join-Path $projectRoot 'docs'
    if (Test-Path -LiteralPath $docsDir) { Remove-Item -Recurse -Force $docsDir }
    New-Item -ItemType Directory -Force -Path $docsDir | Out-Null
    Copy-Item -Path (Join-Path $distWebDir '*') -Destination $docsDir -Recurse -Force
    New-Item -ItemType File -Force -Path (Join-Path $docsDir '.nojekyll') | Out-Null
    Write-Host "Synced static site to $docsDir for GitHub Pages."
}
