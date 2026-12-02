# Breaker Zoomies - Fast desktop debug window (LWJGL3)
# Examples:
#   .\run-desktop.ps1
#   .\run-desktop.ps1 -Side cats -Hero mochi -Screen cover
#   .\run-desktop.ps1 -Side dogs -Hero tank -Screen inner
#   .\run-desktop.ps1 -HeadlessTicks 600

[CmdletBinding()]
param(
    [ValidateSet("cats", "dogs")]
    [string]$Side = "cats",
    [string]$Hero = "mochi",
    [ValidateSet("default", "cover", "inner")]
    [string]$Screen = "default",
    [string]$Server = "",
    [switch]$Bots,
    [int]$HeadlessTicks = 0
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
. .\build-env.ps1

$appArgs = @(
    "--side=$Side",
    "--hero=$Hero",
    "--screen=$Screen"
)
if ($Bots) { $appArgs += "--bots" }
if ($Server) { $appArgs += "--server=$Server" }
if ($HeadlessTicks -gt 0) { $appArgs += "--headless-ticks=$HeadlessTicks" }

$joined = $appArgs -join " "
Write-Host "Launching Breaker Zoomies Desktop ($joined)..." -ForegroundColor Cyan
& .\gradlew.bat :desktop:run --args="$joined"
exit $LASTEXITCODE
