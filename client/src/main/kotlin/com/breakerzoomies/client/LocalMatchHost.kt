package com.breakerzoomies.client

import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.sim.PetEntity
import com.breakerzoomies.shared.sim.PlayerInput
import com.breakerzoomies.shared.sim.SimEvent
import com.breakerzoomies.shared.sim.Simulation

/**
 * Runs the shared 30 Hz Simulation locally (offline sandbox, tutorial, desktop testing).
 */
class LocalMatchHost(
    initialFaction: Faction,
    initialHeroId: String?
) {
    val simulation = Simulation(HouseMap.defaultHouse())
    var player: PetEntity = simulation.setupSandbox(initialFaction, initialHeroId)
        private set

    private var accumulator = 0f
    private var seq = 0
    private var lastReadEventTick = -1

    fun switchSandboxHero(faction: Faction, heroId: String? = null) {
        player = simulation.setupSandbox(faction, heroId)
        accumulator = 0f
        lastReadEventTick = simulation.world.tick
    }

    fun update(deltaSec: Float, moveX: Float, moveY: Float, attackPressed: Boolean, jumpPressed: Boolean): List<SimEvent> {
        val clampedDelta = deltaSec.coerceIn(0f, 0.1f)
        accumulator += clampedDelta

        var pendingAttack = attackPressed
        var pendingJump = jumpPressed
        val newEvents = mutableListOf<SimEvent>()

        while (accumulator >= Simulation.DT) {
            accumulator -= Simulation.DT
            seq++
            val input = PlayerInput(
                seq = seq,
                moveX = moveX,
                moveY = moveY,
                attackPressed = pendingAttack,
                jumpLayerPressed = pendingJump
            )
            pendingAttack = false
            pendingJump = false

            val prevTick = simulation.world.tick
            simulation.step(mapOf(player.id to input))

            for (ev in simulation.world.recentEvents) {
                if (ev.tick > prevTick && ev.tick > lastReadEventTick) {
                    newEvents.add(ev)
                }
            }
            lastReadEventTick = simulation.world.tick
        }
        return newEvents
    }
}
