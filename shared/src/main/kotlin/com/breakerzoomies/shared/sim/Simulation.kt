package com.breakerzoomies.shared.sim

import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.model.HeroDef
import com.breakerzoomies.shared.model.HeroRegistry
import kotlin.math.atan2
import kotlin.math.hypot

data class PlayerInput(
    val seq: Int = 0,
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val attackPressed: Boolean = false,
    val jumpLayerPressed: Boolean = false
)

enum class SimEventType {
    HIT,
    LAYER_JUMP_UP,
    LAYER_JUMP_DOWN,
    LAYER_BLOCKED,
    OUT_OF_RANGE_LAYER
}

data class SimEvent(
    val tick: Int,
    val type: SimEventType,
    val x: Float,
    val y: Float,
    val value: Int = 0,
    val label: String = ""
)

data class PetEntity(
    val id: Int,
    val hero: HeroDef,
    var x: Float,
    var y: Float,
    var facingRad: Float = 0f,
    var layer: ElevationLayer = ElevationLayer.FLOOR,
    var hp: Float = hero.maxHp,
    var attackCooldown: Float = 0f,
    var jumpCooldown: Float = 0f,
    var attackFlashTimer: Float = 0f,
    var hurtFlashTimer: Float = 0f,
    val isPlayer: Boolean = false,
    val isDummy: Boolean = false,
    val displayName: String = hero.name
) {
    val faction: Faction get() = hero.faction
    val maxHp: Float get() = hero.maxHp
    val isAlive: Boolean get() = hp > 0f
}

class WorldState(val seed: Long) {
    var tick: Int = 0
    var elapsedSec: Float = 0f
    val entities: LinkedHashMap<Int, PetEntity> = linkedMapOf()
    val recentEvents: ArrayDeque<SimEvent> = ArrayDeque()

    fun emit(type: SimEventType, x: Float, y: Float, value: Int = 0, label: String = "") {
        recentEvents.addLast(SimEvent(tick, type, x, y, value, label))
        while (recentEvents.size > 48) recentEvents.removeFirst()
    }
}

class Simulation(
    val map: HouseMap = HouseMap.defaultHouse(),
    seed: Long = 1L
) {
    val world = WorldState(seed)
    private var nextEntityId = 1

    fun spawnPet(
        hero: HeroDef,
        x: Float,
        y: Float,
        layer: ElevationLayer = ElevationLayer.FLOOR,
        isPlayer: Boolean = false,
        isDummy: Boolean = false,
        displayName: String = hero.name
    ): PetEntity {
        val id = nextEntityId++
        val entity = PetEntity(
            id = id,
            hero = hero,
            x = x,
            y = y,
            layer = layer,
            isPlayer = isPlayer,
            isDummy = isDummy,
            displayName = displayName
        )
        world.entities[id] = entity
        return entity
    }

    /** Convenience sandbox setup for M1: player pet + floor dummy + counter dummy. */
    fun setupSandbox(playerFaction: Faction, playerHeroId: String?): PetEntity {
        world.entities.clear()
        nextEntityId = 1

        val chosenHero = playerHeroId
            ?.let { HeroRegistry.get(it) }
            ?.takeIf { it.faction == playerFaction }
            ?: HeroRegistry.defaultFor(playerFaction)

        val startX = if (playerFaction == Faction.CATS) map.catSpawnX else map.dogSpawnX
        val startY = if (playerFaction == Faction.CATS) map.catSpawnY else map.dogSpawnY

        val player = spawnPet(
            hero = chosenHero,
            x = startX,
            y = startY,
            layer = ElevationLayer.FLOOR,
            isPlayer = true,
            displayName = "${chosenHero.name} (You)"
        )

        val enemyFaction = if (playerFaction == Faction.CATS) Faction.DOGS else Faction.CATS
        val dummyHero = HeroRegistry.defaultFor(enemyFaction)

        // Floor training dummy near the middle
        spawnPet(
            hero = dummyHero,
            x = if (playerFaction == Faction.CATS) 21.0f else 34.5f,
            y = 17.6f,
            layer = ElevationLayer.FLOOR,
            isDummy = true,
            displayName = "Floor Dummy"
        )

        // Elevated training dummy on the Kitchen Counter (tests cross-layer combat!)
        spawnPet(
            hero = HeroRegistry.get("mochi"),
            x = 20.5f,
            y = 20.6f,
            layer = ElevationLayer.FURNITURE,
            isDummy = true,
            displayName = "Counter Dummy"
        )

        return player
    }

    fun step(inputs: Map<Int, PlayerInput>) {
        world.tick++
        world.elapsedSec += DT

        for (entity in world.entities.values) {
            if (entity.attackCooldown > 0f) entity.attackCooldown = (entity.attackCooldown - DT).coerceAtLeast(0f)
            if (entity.jumpCooldown > 0f) entity.jumpCooldown = (entity.jumpCooldown - DT).coerceAtLeast(0f)
            if (entity.attackFlashTimer > 0f) entity.attackFlashTimer = (entity.attackFlashTimer - DT).coerceAtLeast(0f)
            if (entity.hurtFlashTimer > 0f) entity.hurtFlashTimer = (entity.hurtFlashTimer - DT).coerceAtLeast(0f)

            // Training dummies auto-refill HP after dropping to 0
            if (entity.isDummy && entity.hp <= 0f) {
                entity.hp = entity.maxHp
            }

            val input = inputs[entity.id] ?: continue
            processMovement(entity, input)
            if (input.jumpLayerPressed) {
                processLayerJump(entity)
            }
            if (input.attackPressed) {
                processBasicAttack(entity)
            }
        }
    }

    private fun processMovement(entity: PetEntity, input: PlayerInput) {
        val len = hypot(input.moveX, input.moveY)
        if (len > 0.05f) {
            val scale = if (len > 1f) 1f / len else 1f
            val vx = input.moveX * scale * entity.hero.moveSpeed
            val vy = input.moveY * scale * entity.hero.moveSpeed
            entity.x += vx * DT
            entity.y += vy * DT
            entity.facingRad = atan2(vy, vx)
        }

        // Map boundary clamp
        val r = entity.hero.radius
        entity.x = entity.x.coerceIn(r, map.width - r)
        entity.y = entity.y.coerceIn(r, map.height - r)

        // Walls block both layers
        for (wall in map.walls) {
            val (nx, ny) = wall.rect.resolveCircle(entity.x, entity.y, r)
            entity.x = nx
            entity.y = ny
        }

        if (entity.layer == ElevationLayer.FLOOR) {
            // Furniture blocks movement on FLOOR
            for (furn in map.furniture) {
                val (nx, ny) = furn.rect.resolveCircle(entity.x, entity.y, r)
                entity.x = nx
                entity.y = ny
            }
        } else {
            // On FURNITURE: if the cat walks completely off all furniture pieces, drop to FLOOR
            val onAnyFurniture = map.findFurnitureAt(entity.x, entity.y, pad = r * 0.25f) != null
            if (!onAnyFurniture) {
                entity.layer = ElevationLayer.FLOOR
                world.emit(SimEventType.LAYER_JUMP_DOWN, entity.x, entity.y, label = "DROP")
            }
        }
    }

    private fun processLayerJump(entity: PetEntity) {
        if (entity.jumpCooldown > 0f) return

        if (!entity.hero.canClimbFurniture) {
            entity.jumpCooldown = 0.45f
            world.emit(SimEventType.LAYER_BLOCKED, entity.x, entity.y, label = "DOGS CAN'T CLIMB!")
            return
        }

        if (entity.layer == ElevationLayer.FLOOR) {
            val targetFurn = map.findNearestFurniture(entity.x, entity.y, maxDist = JUMP_REACH_METERS)
            if (targetFurn != null) {
                val (nx, ny) = targetFurn.rect.clampPointInside(entity.x, entity.y, margin = entity.hero.radius * 0.6f)
                entity.x = nx
                entity.y = ny
                entity.layer = ElevationLayer.FURNITURE
                entity.jumpCooldown = 0.40f
                world.emit(SimEventType.LAYER_JUMP_UP, entity.x, entity.y, label = "ON ${targetFurn.label.uppercase()}!")
            }
        } else {
            // Hop down to FLOOR and nudge cleanly outside the furniture rect
            val currentFurn = map.findFurnitureAt(entity.x, entity.y, pad = 0.5f)
            entity.layer = ElevationLayer.FLOOR
            if (currentFurn != null) {
                val (nx, ny) = currentFurn.rect.resolveCircle(entity.x, entity.y, entity.hero.radius + 0.15f)
                entity.x = nx.coerceIn(entity.hero.radius, map.width - entity.hero.radius)
                entity.y = ny.coerceIn(entity.hero.radius, map.height - entity.hero.radius)
            }
            entity.jumpCooldown = 0.35f
            world.emit(SimEventType.LAYER_JUMP_DOWN, entity.x, entity.y, label = "HOP DOWN")
        }
    }

    private fun processBasicAttack(attacker: PetEntity) {
        if (attacker.attackCooldown > 0f) return

        val candidates = world.entities.values.filter { target ->
            target.id != attacker.id &&
                (target.faction != attacker.faction || target.isDummy) &&
                target.isAlive
        }

        val nearest = candidates.minByOrNull { hypot(it.x - attacker.x, it.y - attacker.y) }
        attacker.attackCooldown = attacker.hero.attackCooldownSec
        attacker.attackFlashTimer = 0.18f

        if (nearest == null) return
        val dist = hypot(nearest.x - attacker.x, nearest.y - attacker.y)
        if (dist > attacker.hero.attackRange + nearest.hero.radius) return

        // Cross-layer combat rule: hitting between FLOOR and FURNITURE requires ranged attack (>= 4m)
        if (attacker.layer != nearest.layer && attacker.hero.attackRange < CROSS_LAYER_MIN_RANGE) {
            world.emit(
                SimEventType.OUT_OF_RANGE_LAYER,
                nearest.x,
                nearest.y,
                label = "TOO HIGH!"
            )
            return
        }

        attacker.facingRad = atan2(nearest.y - attacker.y, nearest.x - attacker.x)
        val dmg = attacker.hero.attackDamage
        nearest.hp = (nearest.hp - dmg).coerceAtLeast(0f)
        nearest.hurtFlashTimer = 0.16f
        world.emit(SimEventType.HIT, nearest.x, nearest.y, value = dmg.toInt(), label = "-${dmg.toInt()}")
    }

    companion object {
        const val TICK_RATE_HZ = 30
        const val DT = 1f / TICK_RATE_HZ
        const val JUMP_REACH_METERS = 1.6f
        const val CROSS_LAYER_MIN_RANGE = 4.0f
    }
}
