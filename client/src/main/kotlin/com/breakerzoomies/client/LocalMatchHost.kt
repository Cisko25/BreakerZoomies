package com.breakerzoomies.client

import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.sim.PetEntity
import com.breakerzoomies.shared.sim.PlayerInput
import com.breakerzoomies.shared.sim.SimEvent
import com.breakerzoomies.shared.sim.Simulation

/**
 * Runs the shared 30 Hz Simulation locally (3v3 offline match vs bots, or sandbox).
 */
class LocalMatchHost(
    initialFaction: Faction,
    initialHeroId: String?,
    val is3v3Match: Boolean = true
) {
    val simulation = Simulation(HouseMap.defaultHouse())
    var player: PetEntity = startMatch(initialFaction, initialHeroId)
        private set

    private var accumulator = 0f
    private var seq = 0
    private var lastReadEventTick = -1

    private fun startMatch(faction: Faction, heroId: String?): PetEntity =
        if (is3v3Match) simulation.setupMatch3v3(faction, heroId)
        else simulation.setupSandbox(faction, heroId)

    fun restartMatch(faction: Faction, heroId: String? = null) {
        player = startMatch(faction, heroId)
        accumulator = 0f
        lastReadEventTick = -1
    }

    fun update(
        deltaSec: Float,
        moveX: Float,
        moveY: Float,
        attackPressed: Boolean,
        jumpPressed: Boolean,
        skillSlot: Int,
        sitHeld: Boolean
    ): List<SimEvent> {
        val clampedDelta = deltaSec.coerceIn(0f, 0.1f)
        accumulator += clampedDelta

        var pendingAttack = attackPressed
        var pendingJump = jumpPressed
        var pendingSkill = skillSlot
        val newEvents = mutableListOf<SimEvent>()

        while (accumulator >= Simulation.DT) {
            accumulator -= Simulation.DT
            seq++
            val input = PlayerInput(
                seq = seq,
                moveX = moveX,
                moveY = moveY,
                attackPressed = pendingAttack,
                jumpLayerPressed = pendingJump,
                skillSlot = pendingSkill,
                sitHeld = sitHeld
            )
            pendingAttack = false
            pendingJump = false
            pendingSkill = -1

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
