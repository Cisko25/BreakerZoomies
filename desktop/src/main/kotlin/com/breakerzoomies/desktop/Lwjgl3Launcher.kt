package com.breakerzoomies.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.breakerzoomies.client.ArenaConfig
import com.breakerzoomies.client.BreakerZoomiesGame
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.sim.BotAi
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

    // Headless 3v3 bot soak test (no OpenGL window required)
    if (headlessTicks > 0) {
        val sim = Simulation()
        val player = sim.setupMatch3v3(side, heroId)
        repeat(headlessTicks) {
            if (sim.world.winner != null) return@repeat
            val playerBotInput = BotAi.computeInput(player, sim.world, sim.map)
            sim.step(mapOf(player.id to playerBotInput))
        }
        val totalBusted = sim.world.entities.values.sumOf { it.bustedCount }
        println(
            "Headless 3v3 soak OK: ticks=${sim.world.tick}, elapsed=${"%.1f".format(sim.world.elapsedSec)}s, " +
                "winner=${sim.world.winner ?: "IN_PROGRESS"}, kills=Cats ${sim.world.catsKills} vs Dogs ${sim.world.dogsKills}, " +
                "totalBusted=$totalBusted"
        )
        return
    }

    val (winW, winH, titleSuffix) = when (screenPreset) {
        "cover" -> Triple(1158, 452, "Fold 5 Cover 23:9")
        "inner" -> Triple(1088, 906, "Fold 5 Inner 6:5")
        else -> Triple(1152, 648, "16:9 Dev")
    }

    val lwjglConfig = Lwjgl3ApplicationConfiguration().apply {
        setTitle("Breaker Zoomies — $titleSuffix  [WASD move | Space atk | Q/F/R skills | E jump | C sit]")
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
