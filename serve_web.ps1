param(
    [int]$Port = 8765
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$webDir = Join-Path $projectRoot 'dist\web'
if (-not (Test-Path -LiteralPath (Join-Path $webDir 'index.html'))) {
    throw "Web bundle not found at $webDir. Run .\build_web.ps1 first."
}
$jwebserver = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.5.11-hotspot\bin\jwebserver.exe'
if (-not (Test-Path -LiteralPath $jwebserver)) {
    throw "JDK 21 jwebserver.exe not found at $jwebserver."
}
Write-Host "Serving Impact Valley Web at http://127.0.0.1:$Port/"
& $jwebserver -b 127.0.0.1 -p $Port -d $webDir
