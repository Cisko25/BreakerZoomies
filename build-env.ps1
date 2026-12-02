# Breaker Zoomies - Build environment
# Dot-source this before building:  . .\build-env.ps1

$ErrorActionPreference = "Stop"

if (-not $env:ANDROID_HOME -or -not (Test-Path $env:ANDROID_HOME)) {
    $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA "Android\Sdk"
}
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

if (-not $env:JAVA_HOME -or -not (Test-Path $env:JAVA_HOME)) {
    $jdk = Get-ChildItem "C:\Program Files\Microsoft" -Directory -Filter "jdk-21*" -EA SilentlyContinue |
           Sort-Object Name -Descending | Select-Object -First 1
    if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
}

$prepend = @(
    (Join-Path $env:JAVA_HOME "bin")
    (Join-Path $env:ANDROID_HOME "platform-tools")
    (Join-Path $env:ANDROID_HOME "cmdline-tools\latest\bin")
) -join ";"
$env:PATH = "$prepend;$env:PATH"

# Ensure Gradle wrapper jar exists (reuse sibling one-percent jar if available)
$wrapperJar = Join-Path $PSScriptRoot "gradle\wrapper\gradle-wrapper.jar"
if (-not (Test-Path $wrapperJar)) {
    New-Item -ItemType Directory -Force -Path (Split-Path $wrapperJar) | Out-Null
    $siblingJar = Join-Path (Split-Path $PSScriptRoot -Parent) "one-percent\gradle\wrapper\gradle-wrapper.jar"
    if (Test-Path $siblingJar) {
        Copy-Item $siblingJar $wrapperJar -Force
    } else {
        Write-Host "Downloading Gradle 8.11.1 wrapper jar..." -ForegroundColor Cyan
        Invoke-WebRequest -Uri "https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradle/wrapper/gradle-wrapper.jar" -OutFile $wrapperJar
    }
}

Write-Host "Breaker Zoomies build env ready:" -ForegroundColor Cyan
Write-Host ("  JAVA_HOME     = " + $env:JAVA_HOME)
Write-Host ("  ANDROID_HOME  = " + $env:ANDROID_HOME)
