param([switch]$Detailed)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$groups = [ordered]@{
    App = @(Get-ChildItem -LiteralPath (Join-Path $root 'app\src\main\java') -Recurse -File -Filter '*.java' -ErrorAction SilentlyContinue)
    Tests = @(Get-ChildItem -LiteralPath (Join-Path $root 'tests') -File -Filter '*.java' -ErrorAction SilentlyContinue)
    Tools = @(Get-ChildItem -LiteralPath (Join-Path $root 'tools') -File -Filter '*.java' -ErrorAction SilentlyContinue)
    Scripts = @(Get-ChildItem -LiteralPath $root -File -Filter '*.ps1' -ErrorAction SilentlyContinue)
}
$allPhysical = 0
$allNonblank = 0
$allCode = 0
foreach ($group in $groups.Keys) {
    $groupPhysical = 0
    $groupNonblank = 0
    $groupCode = 0
    foreach ($file in $groups[$group]) {
        $physical = 0
        $nonblank = 0
        $code = 0
        foreach ($line in [System.IO.File]::ReadLines($file.FullName)) {
            $physical++
            $trimmed = $line.Trim()
            if ($trimmed.Length -eq 0) { continue }
            $nonblank++
            if ($trimmed.StartsWith('//') -or $trimmed.StartsWith('/*') -or
                    $trimmed.StartsWith('*') -or $trimmed.StartsWith('#')) { continue }
            $code++
        }
        $groupPhysical += $physical
        $groupNonblank += $nonblank
        $groupCode += $code
        if ($Detailed) {
            Write-Output ("{0,5} code  {1,5} nonblank  {2,5} physical  {3}" -f
                    $code, $nonblank, $physical, $file.FullName)
        }
    }
    $allPhysical += $groupPhysical
    $allNonblank += $groupNonblank
    $allCode += $groupCode
    Write-Output ("{0,-8} {1,5} code  {2,5} nonblank  {3,5} physical" -f
            $group, $groupCode, $groupNonblank, $groupPhysical)
}
Write-Output ("TOTAL    {0,5} code  {1,5} nonblank  {2,5} physical" -f
        $allCode, $allNonblank, $allPhysical)
