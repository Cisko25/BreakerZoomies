package com.breakerzoomies.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.breakerzoomies.client.ArenaConfig
import com.breakerzoomies.client.BreakerZoomiesGame
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.sim.PlayerInput
import com.breakerzoomies.shared.sim.Simulation

fun main(args: Array<String>) {
    var side = Faction.CATS
    var heroId: String? = null
    var screenPreset = "default"
    var headlessTicks = 0

    for (arg in args) {
        when {
            arg.startsWith("--side=") -> side = Faction.fromString(arg.substringAfter("="))
            arg.startsWith("--hero=") -> heroId = arg.substringAfter("=").ifBlank { null }
            arg.startsWith("--screen=") -> screenPreset = arg.substringAfter("=").lowercase()
            arg.startsWith("--headless-ticks=") -> headlessTicks = arg.substringAfter("=").toIntOrNull() ?: 0
        }
    }

    // Headless soak test (no OpenGL window required)
    if (headlessTicks > 0) {
        val sim = Simulation()
        val player = sim.setupSandbox(side, heroId)
        repeat(headlessTicks) { tick ->
            sim.step(
                mapOf(
                    player.id to PlayerInput(
                        seq = tick,
                        moveX = if ((tick / 60) % 2 == 0) 1f else -1f,
                        moveY = if ((tick / 90) % 2 == 0) 0.5f else -0.5f,
                        attackPressed = (tick % 20 == 0),
                        jumpLayerPressed = (tick % 45 == 0)
                    )
                )
            )
        }
        println("Headless soak OK: ticks=${sim.world.tick}, elapsed=${sim.world.elapsedSec}s, player=(${player.x}, ${player.y}) layer=${player.layer}")
        return
    }

    val (winW, winH, titleSuffix) = when (screenPreset) {
        "cover" -> Triple(1158, 452, "Fold 5 Cover 23:9")
        "inner" -> Triple(1088, 906, "Fold 5 Inner 6:5")
        else -> Triple(1152, 648, "16:9 Dev")
    }

    val lwjglConfig = Lwjgl3ApplicationConfiguration().apply {
        setTitle("Breaker Zoomies — $titleSuffix  [WASD move | E jump furniture | Space attack | Tab Cat/Dog]")
        setWindowedMode(winW, winH)
        setForegroundFPS(60)
        useVsync(true)
        setResizable(true)
    }

    val arenaConfig = ArenaConfig(
        initialFaction = side,
        initialHeroId = heroId,
        onExitRequested = { Gdx.app.exit() }
    )

    Lwjgl3Application(BreakerZoomiesGame(arenaConfig), lwjglConfig)
}
