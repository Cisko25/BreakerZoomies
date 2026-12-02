# Breaker Zoomies - Build debug APK, install over USB/Wi-Fi ADB, and launch
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
. .\build-env.ps1

$adb = Get-Command adb -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
if (-not $adb) {
    $fallbackAdb = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
    if (Test-Path $fallbackAdb) {
        $adb = $fallbackAdb
    } else {
        Write-Error "adb not found in PATH or ANDROID_HOME\platform-tools."
        exit 1
    }
}

$devices = & $adb devices | Select-String -Pattern "\tdevice$"
if (-not $devices) {
    Write-Host "No connected Android device found. Connect Fold 5 via USB or run: adb connect <IP>:<PORT>" -ForegroundColor Yellow
    exit 1
}

Write-Host "Building Breaker Zoomies Debug APK..." -ForegroundColor Cyan
& .\gradlew.bat :android:assembleDebug
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Installing APK via adb (--no-streaming for Wi-Fi ADB reliability)..." -ForegroundColor Cyan
& $adb install -r --no-streaming "android\build\outputs\apk\debug\android-debug.apk"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Launching Breaker Zoomies..." -ForegroundColor Green
& $adb shell am start -n com.breakerzoomies.game/.MainActivity
