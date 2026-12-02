# Breaker Zoomies

A 2D online 3v3 **Cats vs Dogs** MOBA set inside a human house, built with **Kotlin + Jetpack Compose + libGDX**.

## Unique Gameplay Pillars
1. **The Owner** — A roaming human NPC with a live vision cone. Fighting noisily in view gets you **BUSTED** into Time-Out; lure him onto enemies or win **Treat Time**.
2. **Asymmetric Cats vs Dogs** — Cats jump onto an elevated **FURNITURE** layer; Dogs gain **Pack** bonuses and sniff scent trails.
3. **Scent instead of wards** — Mark furniture to reveal enemy paw-print trails.
4. **The Great Pet War** — Weekly global Cats-vs-Dogs scoreboard.

## Quick Commands (PowerShell)
```powershell
cd C:\Users\franc\Desktop\BreakerZoomies
. .\build-env.ps1

# Run unit tests
.\gradlew.bat :shared:test :server:test

# Debug on laptop (cover / inner presets match Galaxy Z Fold 5)
.\run-desktop.ps1 -Side cats -Hero mochi -Screen cover
.\run-desktop.ps1 -Side dogs -Hero tank -Screen inner

# Build & install on Samsung Galaxy Z Fold 5 (USB or Wi-Fi ADB)
.\run-android.ps1
```
