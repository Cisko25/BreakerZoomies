# Breaker Zoomies - Build and sign Android App Bundle (.aab) for Google Play Store
[CmdletBinding()]
param(
    [string]$KeystorePath = "breakerzoomies-release.keystore",
    [string]$Alias = "breakerzoomies",
    [string]$KeyPassword,
    [string]$StorePassword
)

$ErrorActionPreference = "Stop"
$scriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Definition
Set-Location $scriptRoot
. (Join-Path $scriptRoot "build-env.ps1")

$resolvedKeystore = if ([System.IO.Path]::IsPathRooted($KeystorePath)) { $KeystorePath } else { Join-Path $scriptRoot $KeystorePath }

if (-not $StorePassword) {
    if ($env:KEYSTORE_PASSWORD) {
        $StorePassword = $env:KEYSTORE_PASSWORD
    } else {
        $promptMsg = if (Test-Path $resolvedKeystore) { "Enter keystore password" } else { "Create a NEW keystore password (min 6 chars, save safely!)" }
        $secureStore = Read-Host $promptMsg -AsSecureString
        $BSTR = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureStore)
        $StorePassword = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($BSTR)
    }
}
if (-not $KeyPassword) { $KeyPassword = $StorePassword }

if (-not (Test-Path $resolvedKeystore)) {
    Write-Host "Generating new release keystore at $resolvedKeystore..." -ForegroundColor Yellow
    $keytool = Join-Path $env:JAVA_HOME "bin\keytool.exe"
    & $keytool -genkeypair -v `
        -keystore $resolvedKeystore `
        -alias $Alias `
        -keyalg RSA -keysize 2048 -validity 10000 `
        -storepass $StorePassword -keypass $KeyPassword `
        -dname "CN=Breaker Zoomies, OU=Games, O=BreakerZoomies, L=Manila, S=NCR, C=PH"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed ($LASTEXITCODE)" }
}

$outputDir = Join-Path $scriptRoot "publish\playstore"
if (Test-Path $outputDir) { Remove-Item $outputDir -Recurse -Force -EA SilentlyContinue }
New-Item -ItemType Directory -Force -Path $outputDir | Out-Null

Write-Host "Building signed Android App Bundle (.aab)..." -ForegroundColor Cyan
& .\gradlew.bat :android:bundleRelease
if ($LASTEXITCODE -ne 0) { throw "Gradle bundleRelease failed ($LASTEXITCODE)" }

$sourceAab = Join-Path $scriptRoot "android\build\outputs\bundle\release\android-release.aab"
if (-not (Test-Path $sourceAab)) { throw "Release bundle not found at $sourceAab" }

$finalAabPath = Join-Path $outputDir "com.breakerzoomies.game-Signed.aab"
Copy-Item $sourceAab $finalAabPath -Force

$jarsigner = Join-Path $env:JAVA_HOME "bin\jarsigner.exe"
& $jarsigner -sigalg SHA384withRSA -digestalg SHA-256 `
    -keystore $resolvedKeystore -storepass $StorePassword -keypass $KeyPassword `
    $finalAabPath $Alias
if ($LASTEXITCODE -ne 0) { throw "jarsigner failed ($LASTEXITCODE)" }

& $jarsigner -verify $finalAabPath | Out-Null
if ($LASTEXITCODE -ne 0) { throw "jarsigner verification failed!" }

$sizeMb = [Math]::Round((Get-Item $finalAabPath).Length / 1MB, 2)
Write-Host "SUCCESS! Bundle ready: $finalAabPath ($sizeMb MB)" -ForegroundColor Green
