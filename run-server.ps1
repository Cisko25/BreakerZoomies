# Breaker Zoomies - Run local authoritative game server (M3+)
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
. .\build-env.ps1

Write-Host "Starting Breaker Zoomies local server..." -ForegroundColor Cyan
& .\gradlew.bat :server:run
exit $LASTEXITCODE
