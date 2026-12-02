# Breaker Zoomies - Deploy server jar to VPS (M7)
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$HostIp,
    [string]$User = "ubuntu",
    [string]$RemoteDir = "/opt/breaker-zoomies"
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
. .\build-env.ps1

Write-Host "Building server distribution..." -ForegroundColor Cyan
& .\gradlew.bat :server:installDist
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Ready for M7 VPS upload to ${User}@${HostIp}:${RemoteDir}" -ForegroundColor Yellow
Write-Host "Once VPS systemd unit is configured, copy server\build\install\server\ and restart breaker-zoomies.service."
