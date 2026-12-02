package com.breakerzoomies.shared.sim

import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.model.Lane
import com.breakerzoomies.shared.model.OwnerState
import kotlin.math.hypot

/**
 * Lightweight deterministic Bot AI for 3v3 offline matches (and M3 server backfill).
 */
object BotAi {

    fun computeInput(bot: PetEntity, world: WorldState, map: HouseMap): PlayerInput {
        if (!bot.isAlive || bot.isBusted || bot.isReviving) return PlayerInput()

        val owner = world.owner
        val inCone = owner != null && Simulation.isInsideOwnerCone(owner, bot.x, bot.y)

        // 1. Contest Treat Time if reasonably close
        if (owner != null && owner.state == OwnerState.TREAT_TIME) {
            val dOwner = hypot(owner.x - bot.x, owner.y - bot.y)
            if (dOwner < 17f) {
                if (dOwner <= 3.1f) {
                    return PlayerInput(sitHeld = true)
                }
                val (mx, my) = dirTo(bot.x, bot.y, owner.x, owner.y)
                return PlayerInput(moveX = mx, moveY = my)
            }
        }

        // 2. Retreat to base if low HP
        val ownCoreX = if (bot.faction == Faction.CATS) map.catCoreX else map.dogCoreX
        val ownCoreY = if (bot.faction == Faction.CATS) map.catCoreY else map.dogCoreY
        if (bot.hp / bot.maxHp < 0.26f) {
            val (mx, my) = dirTo(bot.x, bot.y, ownCoreX, ownCoreY)
            return PlayerInput(moveX = mx, moveY = my)
        }

        // 3. Avoid getting BUSTED if noisy inside Owner's cone
        if (inCone && bot.noise > 58f) {
            val (mx, my) = dirTo(owner!!.x, owner.y, bot.x, bot.y)
            return PlayerInput(moveX = mx, moveY = my)
        }

        // 4. Look for nearest hostile target (hero > minion > structure)
        val enemyHero = world.entities.values
            .filter { it.faction != bot.faction && it.isAlive && !it.isBusted && !it.isReviving }
            .minByOrNull { hypot(it.x - bot.x, it.y - bot.y) }

        val enemyMinion = world.minions
            .filter { it.faction != bot.faction && it.isAlive }
            .minByOrNull { hypot(it.x - bot.x, it.y - bot.y) }

        val enemyStructure = world.structures
            .filter { it.faction != bot.faction && it.isAlive }
            .minByOrNull { hypot(it.x - bot.x, it.y - bot.y) }

        val dHero = enemyHero?.let { hypot(it.x - bot.x, it.y - bot.y) } ?: Float.MAX_VALUE
        val dMinion = enemyMinion?.let { hypot(it.x - bot.x, it.y - bot.y) } ?: Float.MAX_VALUE
        val dStruct = enemyStructure?.let { hypot(it.x - bot.x, it.y - bot.y) } ?: Float.MAX_VALUE

        // Engage nearby enemy hero
        if (enemyHero != null && dHero < 8.5f) {
            val wantJump = bot.hero.canClimbFurniture &&
                bot.layer == ElevationLayer.FLOOR &&
                bot.jumpCooldown <= 0f &&
                map.findNearestFurniture(bot.x, bot.y, Simulation.JUMP_REACH_METERS) != null &&
                (world.tick % 90 == 0)

            val skillSlot = pickReadySkill(bot, dHero, inCone)
            val shouldAttack = dHero <= bot.hero.attackRange + enemyHero.hero.radius
            val (mx, my) = if (dHero > bot.hero.attackRange * 0.8f) {
                dirTo(bot.x, bot.y, enemyHero.x, enemyHero.y)
            } else {
                0f to 0f
            }
            return PlayerInput(
                moveX = mx,
                moveY = my,
                attackPressed = shouldAttack,
                skillSlot = skillSlot,
                jumpLayerPressed = wantJump
            )
        }

        // Engage nearby enemy minion
        if (enemyMinion != null && dMinion < 6.5f) {
            val shouldAttack = dMinion <= bot.hero.attackRange + enemyMinion.radius
            val (mx, my) = if (!shouldAttack) dirTo(bot.x, bot.y, enemyMinion.x, enemyMinion.y) else 0f to 0f
            return PlayerInput(
                moveX = mx,
                moveY = my,
                attackPressed = shouldAttack,
                skillSlot = if (!inCone && dMinion < 4.5f && bot.skillCooldowns[0] <= 0f) 0 else -1
            )
        }

        // Siege enemy structure
        if (enemyStructure != null && dStruct < 7.5f) {
            val shouldAttack = dStruct <= bot.hero.attackRange + enemyStructure.radius
            val (mx, my) = if (!shouldAttack) dirTo(bot.x, bot.y, enemyStructure.x, enemyStructure.y) else 0f to 0f
            return PlayerInput(
                moveX = mx,
                moveY = my,
                attackPressed = shouldAttack
            )
        }

        // 5. March down assigned lane toward enemy core
        val laneY = if (bot.assignedLane == Lane.BALCONY) 27.5f else 6.5f
        val enemyCoreX = if (bot.faction == Faction.CATS) map.dogCoreX else map.catCoreX
        val enemyCoreY = if (bot.faction == Faction.CATS) map.dogCoreY else map.catCoreY

        val targetX: Float
        val targetY: Float
        if (kotlin.math.abs(bot.x - enemyCoreX) > 10f) {
            targetX = enemyCoreX
            targetY = laneY
        } else {
            targetX = enemyCoreX
            targetY = enemyCoreY
        }
        val (mx, my) = dirTo(bot.x, bot.y, targetX, targetY)
        return PlayerInput(moveX = mx, moveY = my)
    }

    private fun pickReadySkill(bot: PetEntity, dist: Float, inCone: Boolean): Int {
        // Don't spam loud skills right inside Owner's cone if noise is already high
        if (inCone && bot.noise > 45f) return -1
        for (slot in listOf(2, 0, 1)) {
            val skill = bot.hero.skills.getOrNull(slot) ?: continue
            if (bot.skillCooldowns[slot] <= 0f && dist <= skill.range + 0.8f) {
                return slot
            }
        }
        return -1
    }

    private fun dirTo(x1: Float, y1: Float, x2: Float, y2: Float): Pair<Float, Float> {
        val dx = x2 - x1
        val dy = y2 - y1
        val d = hypot(dx, dy)
        return if (d > 0.05f) (dx / d) to (dy / d) else 0f to 0f
    }
}
