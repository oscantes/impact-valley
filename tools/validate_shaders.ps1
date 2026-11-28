$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$source = Get-Content -LiteralPath (Join-Path $root 'app\src\main\java\com\impactvalley\mobile\GameRenderer.java') -Raw
$validator = Join-Path $env:LOCALAPPDATA 'Android\Sdk\emulator\lib64\vulkan\glslangValidator.exe'
if (-not (Test-Path -LiteralPath $validator)) {
    throw "GLSL validator is unavailable: $validator"
}
$output = Join-Path $root 'build\shader-check'
New-Item -ItemType Directory -Path $output -Force | Out-Null
$utf8 = New-Object System.Text.UTF8Encoding($false)

foreach ($spec in @(
    @('SKY_VERTEX_SHADER', 'vert'),
    @('SKY_FRAGMENT_SHADER', 'frag'),
    @('VERTEX_SHADER', 'vert'),
    @('FRAGMENT_SHADER', 'frag')
)) {
    $name = $spec[0]
    $stage = $spec[1]
    $pattern = '(?s)private static final String\s+' + [regex]::Escape($name) +
        '\s*=\s*(.*?);(?=\s*private static (?:final String|int createProgram))'
    $match = [regex]::Match($source, $pattern)
    if (-not $match.Success) { throw "Shader source not found: $name" }
    $shader = [System.Text.StringBuilder]::new()
    foreach ($fragment in [regex]::Matches($match.Groups[1].Value, '"(?:\\.|[^"\\])*"')) {
        $value = $fragment.Value.Substring(1, $fragment.Value.Length - 2).Replace('\n', "`n")
        [void]$shader.Append($value)
    }
    $path = Join-Path $output "$name.$stage"
    [System.IO.File]::WriteAllText($path, $shader.ToString(), $utf8)
    & $validator -S $stage $path
    if ($LASTEXITCODE -ne 0) { throw "GLSL validation failed: $name" }
    Write-Host "$name validated"
}
