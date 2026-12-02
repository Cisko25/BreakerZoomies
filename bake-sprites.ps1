# Breaker Zoomies - Bake Meshy GLB models into 2D sprite atlases (M6)
[CmdletBinding()]
param(
    [string]$Model = ""
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
. .\build-env.ps1

$argStr = if ($Model) { "--model=$Model" } else { "--all" }
Write-Host "Running sprite-baker ($argStr)..." -ForegroundColor Cyan
& .\gradlew.bat :tools:sprite-baker:run --args="$argStr"
exit $LASTEXITCODE
