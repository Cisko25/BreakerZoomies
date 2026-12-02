package com.breakerzoomies.shared.sim

import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.model.HeroDef
import com.breakerzoomies.shared.model.HeroRegistry
import com.breakerzoomies.shared.model.Lane
import com.breakerzoomies.shared.model.MinionEntity
import com.breakerzoomies.shared.model.NoiseRing
import com.breakerzoomies.shared.model.OwnerEntity
import com.breakerzoomies.shared.model.OwnerState
import com.breakerzoomies.shared.model.ProjectileEntity
import com.breakerzoomies.shared.model.SkillKind
import com.breakerzoomies.shared.model.StructureEntity
import com.breakerzoomies.shared.model.StructureKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class PlayerInput(
    val seq: Int = 0,
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val attackPressed: Boolean = false,
    val jumpLayerPressed: Boolean = false,
    val skillSlot: Int = -1, // 0 = S1, 1 = S2, 2 = ULT
    val sitHeld: Boolean = false
)

enum class SimEventType {
    HIT,
    SKILL_CAST,
    LAYER_JUMP_UP,
    LAYER_JUMP_DOWN,
    LAYER_BLOCKED,
    OUT_OF_RANGE_LAYER,
    BUSTED,
    OWNER_LURED,
    TREAT_TIME_START,
    TREAT_TIME_WON,
    NINE_LIVES,
    HERO_KILL,
    TOWER_DOWN,
    MATCH_WON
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
    var level: Int = 1,
    var xp: Int = 0,
    var kibble: Int = 0,
    var hp: Float = hero.maxHp,
    var shieldHp: Float = 0f,
    var noise: Float = 0f,
    var attackCooldown: Float = 0f,
    var jumpCooldown: Float = 0f,
    val skillCooldowns: FloatArray = FloatArray(3),
    var attackFlashTimer: Float = 0f,
    var hurtFlashTimer: Float = 0f,
    var bustedTimer: Float = 0f,
    var respawnTimer: Float = 0f,
    var reviveTimer: Float = 0f,
    var nineLivesUsed: Boolean = false,
    var speedBuffTimer: Float = 0f,
    var ownerFavorTimer: Float = 0f,
    var packStacks: Int = 0,
    var sitProgress: Float = 0f,
    var kills: Int = 0,
    var deaths: Int = 0,
    var bustedCount: Int = 0,
    val assignedLane: Lane = Lane.HALLWAY,
    val isPlayer: Boolean = false,
    val isDummy: Boolean = false,
    val displayName: String = hero.name
) {
    val faction: Faction get() = hero.faction
    val maxHp: Float get() = hero.maxHp * (1f + (level - 1) * 0.07f)
    val effectiveDamage: Float
        get() = hero.attackDamage *
            (1f + (level - 1) * 0.06f) *
            (if (ownerFavorTimer > 0f) 1.25f else 1f)
    val effectiveMoveSpeed: Float
        get() = hero.moveSpeed *
            (1f + packStacks * 0.04f) *
            (if (speedBuffTimer > 0f) 1.25f else 1f) *
            (if (ownerFavorTimer > 0f) 1.20f else 1f)
    val effectiveAttackCooldown: Float
        get() = hero.attackCooldownSec / (1f + packStacks * 0.06f)
    val isAlive: Boolean get() = hp > 0f && respawnTimer <= 0f && reviveTimer <= 0f
    val isBusted: Boolean get() = bustedTimer > 0f
    val isReviving: Boolean get() = reviveTimer > 0f
}

class WorldState(val seed: Long) {
    var tick: Int = 0
    var elapsedSec: Float = 0f
    val entities: LinkedHashMap<Int, PetEntity> = linkedMapOf()
    val structures: MutableList<StructureEntity> = mutableListOf()
    val minions: MutableList<MinionEntity> = mutableListOf()
    val projectiles: MutableList<ProjectileEntity> = mutableListOf()
    val noiseRings: MutableList<NoiseRing> = mutableListOf()
    var owner: OwnerEntity? = null
    var waveCooldownSec: Float = 4f
    var catsKills: Int = 0
    var dogsKills: Int = 0
    var winner: Faction? = null
    var bannerText: String = ""
    var bannerTimer: Float = 0f
    val recentEvents: ArrayDeque<SimEvent> = ArrayDeque()

    fun emit(type: SimEventType, x: Float, y: Float, value: Int = 0, label: String = "") {
        recentEvents.addLast(SimEvent(tick, type, x, y, value, label))
        while (recentEvents.size > 64) recentEvents.removeFirst()
    }

    fun showBanner(text: String, durationSec: Float = 3.2f) {
        bannerText = text
        bannerTimer = durationSec
    }
}

class Simulation(
    val map: HouseMap = HouseMap.defaultHouse(),
    seed: Long = 1L
) {
    val world = WorldState(seed)
    private var nextEntityId = 1
    private var matchMode = false

    private val ownerPatrolWaypoints = listOf(
        20.0f to 17.5f, // Kitchen
        34.0f to 17.5f, // Living Room
        36.0f to 7.0f,  // Hallway East
        20.0f to 7.0f,  // Hallway West
        20.0f to 27.0f, // Balcony West
        35.0f to 27.0f  // Balcony East
    )

    fun spawnPet(
        hero: HeroDef,
        x: Float,
        y: Float,
        layer: ElevationLayer = ElevationLayer.FLOOR,
        assignedLane: Lane = Lane.HALLWAY,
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
            assignedLane = assignedLane,
            isPlayer = isPlayer,
            isDummy = isDummy,
            displayName = displayName
        )
        world.entities[id] = entity
        return entity
    }

    /** M1 quick sandbox setup (kept for backward compatibility & unit tests). */
    fun setupSandbox(playerFaction: Faction, playerHeroId: String?): PetEntity {
        resetWorld()
        matchMode = false

        val chosenHero = resolveHero(playerFaction, playerHeroId)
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

        val dummyHero = HeroRegistry.defaultFor(playerFaction.opposite())
        spawnPet(
            hero = dummyHero,
            x = if (playerFaction == Faction.CATS) 21.0f else 34.5f,
            y = 17.6f,
            layer = ElevationLayer.FLOOR,
            isDummy = true,
            displayName = "Floor Dummy"
        )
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

    /** M2 full 3v3 offline match vs bots with The Owner, Guard Toys, Minions & Base Cores. */
    fun setupMatch3v3(playerFaction: Faction, playerHeroId: String?): PetEntity {
        resetWorld()
        matchMode = true

        val playerHero = resolveHero(playerFaction, playerHeroId)
        val catHeroes = buildTeamRoster(Faction.CATS, if (playerFaction == Faction.CATS) playerHero else null)
        val dogHeroes = buildTeamRoster(Faction.DOGS, if (playerFaction == Faction.DOGS) playerHero else null)

        var playerEntity: PetEntity? = null

        val catSpawns = listOf(
            Triple(8.5f, 26.5f, Lane.BALCONY),
            Triple(9.5f, 17.0f, Lane.BALCONY),
            Triple(8.5f, 7.5f, Lane.HALLWAY)
        )
        catHeroes.forEachIndexed { idx, h ->
            val (sx, sy, lane) = catSpawns[idx]
            val isP = (playerFaction == Faction.CATS && idx == 0)
            val pet = spawnPet(
                hero = h,
                x = sx,
                y = sy,
                assignedLane = lane,
                isPlayer = isP,
                displayName = if (isP) "${h.name} (You)" else h.name
            )
            if (isP) playerEntity = pet
        }

        val dogSpawns = listOf(
            Triple(47.5f, 26.5f, Lane.BALCONY),
            Triple(46.5f, 17.0f, Lane.HALLWAY),
            Triple(47.5f, 7.5f, Lane.HALLWAY)
        )
        dogHeroes.forEachIndexed { idx, h ->
            val (sx, sy, lane) = dogSpawns[idx]
            val isP = (playerFaction == Faction.DOGS && idx == 0)
            val pet = spawnPet(
                hero = h,
                x = sx,
                y = sy,
                assignedLane = lane,
                isPlayer = isP,
                displayName = if (isP) "${h.name} (You)" else h.name
            )
            if (isP) playerEntity = pet
        }

        // Structures: Cat Tree & Dog House base cores + 2 Guard Toys per lane per faction
        world.structures.addAll(
            listOf(
                StructureEntity(nextEntityId++, "Cat Tree Core", Faction.CATS, StructureKind.BASE_CORE, null, map.catCoreX, map.catCoreY, 1.8f, 2400f, attackDamage = 70f),
                StructureEntity(nextEntityId++, "Dog House Core", Faction.DOGS, StructureKind.BASE_CORE, null, map.dogCoreX, map.dogCoreY, 1.8f, 2400f, attackDamage = 70f),

                // Cat Guard Toys (Laser Turrets)
                StructureEntity(nextEntityId++, "Laser Toy Top-1", Faction.CATS, StructureKind.GUARD_TOY, Lane.BALCONY, 17.0f, 27.5f, 1.0f, 1100f),
                StructureEntity(nextEntityId++, "Laser Toy Bot-1", Faction.CATS, StructureKind.GUARD_TOY, Lane.HALLWAY, 17.0f, 6.5f, 1.0f, 1100f),

                // Dog Guard Toys (Tennis Launchers)
                StructureEntity(nextEntityId++, "Tennis Toy Top-1", Faction.DOGS, StructureKind.GUARD_TOY, Lane.BALCONY, 39.0f, 27.5f, 1.0f, 1100f),
                StructureEntity(nextEntityId++, "Tennis Toy Bot-1", Faction.DOGS, StructureKind.GUARD_TOY, Lane.HALLWAY, 39.0f, 6.5f, 1.0f, 1100f)
            )
        )

        // The Owner starts in the middle Kitchen/Living corridor
        world.owner = OwnerEntity(x = 27.5f, y = 17.5f)
        world.showBanner("3v3 HOUSE MATCH! WATCH OUT FOR THE OWNER!", 3.5f)

        return playerEntity!!
    }

    private fun resetWorld() {
        world.tick = 0
        world.elapsedSec = 0f
        world.entities.clear()
        world.structures.clear()
        world.minions.clear()
        world.projectiles.clear()
        world.noiseRings.clear()
        world.owner = null
        world.waveCooldownSec = 4f
        world.catsKills = 0
        world.dogsKills = 0
        world.winner = null
        world.bannerText = ""
        world.bannerTimer = 0f
        world.recentEvents.clear()
        nextEntityId = 1
    }

    private fun resolveHero(faction: Faction, heroId: String?): HeroDef =
        heroId?.let { HeroRegistry.get(it) }?.takeIf { it.faction == faction }
            ?: HeroRegistry.defaultFor(faction)

    private fun buildTeamRoster(faction: Faction, forcedFirst: HeroDef?): List<HeroDef> {
        val pool = HeroRegistry.byFaction(faction)
        val result = mutableListOf<HeroDef>()
        if (forcedFirst != null) result.add(forcedFirst)
        for (h in pool) {
            if (result.size >= 3) break
            if (result.none { it.id == h.id }) result.add(h)
        }
        return result
    }

    fun step(inputs: Map<Int, PlayerInput>) {
        if (world.winner != null) return

        world.tick++
        world.elapsedSec += DT
        if (world.bannerTimer > 0f) world.bannerTimer = (world.bannerTimer - DT).coerceAtLeast(0f)

        // Combine player inputs with Bot AI for non-player, non-dummy heroes in matchMode
        val combinedInputs = HashMap<Int, PlayerInput>(inputs)
        if (matchMode) {
            for (entity in world.entities.values) {
                if (!entity.isPlayer && !entity.isDummy && entity.id !in combinedInputs) {
                    combinedInputs[entity.id] = BotAi.computeInput(entity, world, map)
                }
            }
        }

        updatePassives()
        updatePets(combinedInputs)
        updateOwner()
        updateProjectiles()
        if (matchMode) {
            updateMinions()
            updateStructures()
        }
        updateNoiseRings()
    }

    private fun updatePassives() {
        val dogs = world.entities.values.filter { it.faction == Faction.DOGS && it.isAlive }
        for (dog in dogs) {
            val nearbyAllies = dogs.count { other ->
                other.id != dog.id && hypot(other.x - dog.x, other.y - dog.y) <= PACK_RADIUS_M
            }
            dog.packStacks = nearbyAllies.coerceAtMost(3)
        }
    }

    private fun updatePets(inputs: Map<Int, PlayerInput>) {
        val owner = world.owner
        for (entity in world.entities.values) {
            if (entity.attackCooldown > 0f) entity.attackCooldown = (entity.attackCooldown - DT).coerceAtLeast(0f)
            if (entity.jumpCooldown > 0f) entity.jumpCooldown = (entity.jumpCooldown - DT).coerceAtLeast(0f)
            for (i in 0..2) {
                if (entity.skillCooldowns[i] > 0f) entity.skillCooldowns[i] = (entity.skillCooldowns[i] - DT).coerceAtLeast(0f)
            }
            if (entity.attackFlashTimer > 0f) entity.attackFlashTimer = (entity.attackFlashTimer - DT).coerceAtLeast(0f)
            if (entity.hurtFlashTimer > 0f) entity.hurtFlashTimer = (entity.hurtFlashTimer - DT).coerceAtLeast(0f)
            if (entity.speedBuffTimer > 0f) entity.speedBuffTimer = (entity.speedBuffTimer - DT).coerceAtLeast(0f)
            if (entity.ownerFavorTimer > 0f) entity.ownerFavorTimer = (entity.ownerFavorTimer - DT).coerceAtLeast(0f)

            // Dummy auto-refill
            if (entity.isDummy && entity.hp <= 0f) {
                entity.hp = entity.maxHp
                continue
            }

            // Nine Lives self-revive countdown (Cats)
            if (entity.reviveTimer > 0f) {
                entity.reviveTimer = (entity.reviveTimer - DT).coerceAtLeast(0f)
                if (entity.reviveTimer <= 0f) {
                    entity.hp = entity.maxHp * 0.35f
                    world.emit(SimEventType.NINE_LIVES, entity.x, entity.y, label = "NINE LIVES!")
                }
                continue
            }

            // Death respawn timer
            if (entity.respawnTimer > 0f) {
                entity.respawnTimer = (entity.respawnTimer - DT).coerceAtLeast(0f)
                if (entity.respawnTimer <= 0f) {
                    entity.hp = entity.maxHp
                    entity.noise = 0f
                    entity.layer = ElevationLayer.FLOOR
                    entity.x = if (entity.faction == Faction.CATS) map.catCoreX + 2.5f else map.dogCoreX - 2.5f
                    entity.y = if (entity.faction == Faction.CATS) map.catCoreY - 2f else map.dogCoreY + 2f
                }
                continue
            }

            // BUSTED Time-Out crate
            if (entity.bustedTimer > 0f) {
                entity.bustedTimer = (entity.bustedTimer - DT).coerceAtLeast(0f)
                entity.sitProgress = 0f
                continue
            }

            // Passive base fountain heal
            val coreX = if (entity.faction == Faction.CATS) map.catCoreX else map.dogCoreX
            val coreY = if (entity.faction == Faction.CATS) map.catCoreY else map.dogCoreY
            if (hypot(entity.x - coreX, entity.y - coreY) < 4.5f) {
                entity.hp = (entity.hp + 55f * DT).coerceAtMost(entity.maxHp)
            }

            // Noise decay (slower inside Owner's cone; Kitchen Counter increases Cat noise inside cone!)
            val inCone = owner != null && isInsideOwnerCone(owner, entity.x, entity.y)
            val onCounter = entity.layer == ElevationLayer.FURNITURE &&
                (map.findFurnitureAt(entity.x, entity.y, pad = 0.2f)?.isKitchenCounter == true)
            if (inCone && onCounter) {
                entity.noise = (entity.noise + 28f * DT).coerceAtMost(100f)
            } else {
                val decay = if (inCone) 5f else 15f
                entity.noise = (entity.noise - decay * DT).coerceAtLeast(0f)
            }

            val input = inputs[entity.id] ?: continue

            // Treat Time SIT channel
            if (input.sitHeld && owner != null && owner.state == OwnerState.TREAT_TIME &&
                hypot(entity.x - owner.x, entity.y - owner.y) <= TREAT_SIT_RADIUS_M
            ) {
                val sitRate = if (entity.faction == Faction.DOGS) 1f / 1.5f else 1f / 2.0f
                entity.sitProgress = (entity.sitProgress + sitRate * DT).coerceAtMost(1f)
                if (entity.sitProgress >= 1f) {
                    grantTreatTimeWin(entity.faction, owner)
                }
                continue // Sitting locks movement while channeling
            } else {
                entity.sitProgress = 0f
            }

            processMovement(entity, input)
            if (input.jumpLayerPressed) processLayerJump(entity)
            if (input.skillSlot in 0..2) processSkill(entity, input.skillSlot)
            if (input.attackPressed) processBasicAttack(entity)
        }
    }

    private fun processMovement(entity: PetEntity, input: PlayerInput) {
        val len = hypot(input.moveX, input.moveY)
        if (len > 0.05f) {
            val scale = if (len > 1f) 1f / len else 1f
            val vx = input.moveX * scale * entity.effectiveMoveSpeed
            val vy = input.moveY * scale * entity.effectiveMoveSpeed
            entity.x += vx * DT
            entity.y += vy * DT
            entity.facingRad = atan2(vy, vx)
        }
        clampAndResolveMap(entity)
    }

    private fun clampAndResolveMap(entity: PetEntity) {
        val r = entity.hero.radius
        entity.x = entity.x.coerceIn(r, map.width - r)
        entity.y = entity.y.coerceIn(r, map.height - r)

        for (wall in map.walls) {
            val (nx, ny) = wall.rect.resolveCircle(entity.x, entity.y, r)
            entity.x = nx
            entity.y = ny
        }

        if (entity.layer == ElevationLayer.FLOOR) {
            for (furn in map.furniture) {
                val (nx, ny) = furn.rect.resolveCircle(entity.x, entity.y, r)
                entity.x = nx
                entity.y = ny
            }
        } else {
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
        attacker.attackCooldown = attacker.effectiveAttackCooldown
        attacker.attackFlashTimer = 0.18f

        addNoise(attacker, baseNoise = 10f, ringRadius = 3.2f)

        // Priority: enemy hero in range -> enemy minion -> enemy structure
        val enemyHero = world.entities.values
            .filter { it.id != attacker.id && (it.faction != attacker.faction || it.isDummy) && it.isAlive && !it.isBusted }
            .minByOrNull { hypot(it.x - attacker.x, it.y - attacker.y) }

        if (enemyHero != null) {
            val dist = hypot(enemyHero.x - attacker.x, enemyHero.y - attacker.y)
            if (dist <= attacker.hero.attackRange + enemyHero.hero.radius) {
                if (attacker.layer != enemyHero.layer && attacker.hero.attackRange < CROSS_LAYER_MIN_RANGE) {
                    world.emit(SimEventType.OUT_OF_RANGE_LAYER, enemyHero.x, enemyHero.y, label = "TOO HIGH!")
                    return
                }
                attacker.facingRad = atan2(enemyHero.y - attacker.y, enemyHero.x - attacker.x)
                applyDamageToPet(attacker, enemyHero, attacker.effectiveDamage)
                return
            }
        }

        val enemyMinion = world.minions
            .filter { it.faction != attacker.faction && it.isAlive }
            .minByOrNull { hypot(it.x - attacker.x, it.y - attacker.y) }
        if (enemyMinion != null && hypot(enemyMinion.x - attacker.x, enemyMinion.y - attacker.y) <= attacker.hero.attackRange + enemyMinion.radius) {
            attacker.facingRad = atan2(enemyMinion.y - attacker.y, enemyMinion.x - attacker.x)
            damageMinion(attacker, enemyMinion, attacker.effectiveDamage)
            return
        }

        val enemyStruct = world.structures
            .filter { it.faction != attacker.faction && it.isAlive }
            .minByOrNull { hypot(it.x - attacker.x, it.y - attacker.y) }
        if (enemyStruct != null && hypot(enemyStruct.x - attacker.x, enemyStruct.y - attacker.y) <= attacker.hero.attackRange + enemyStruct.radius) {
            attacker.facingRad = atan2(enemyStruct.y - attacker.y, enemyStruct.x - attacker.x)
            damageStructure(attacker, enemyStruct, attacker.effectiveDamage)
        }
    }

    private fun processSkill(caster: PetEntity, slot: Int) {
        val skill = caster.hero.skills.getOrNull(slot) ?: return
        if (caster.skillCooldowns[slot] > 0f) return

        caster.skillCooldowns[slot] = skill.cooldownSec
        caster.attackFlashTimer = 0.24f

        val scaledPower = skill.power * (1f + (caster.level - 1) * 0.06f) * (if (caster.ownerFavorTimer > 0f) 1.25f else 1f)
        addNoise(caster, baseNoise = skill.noise, ringRadius = (skill.radius + 2.5f).coerceAtLeast(4.5f))
        world.emit(SimEventType.SKILL_CAST, caster.x, caster.y, label = skill.name.uppercase())

        // Aim toward nearest enemy hero if within range + 3m, else use facing direction
        val nearestEnemy = world.entities.values
            .filter { it.faction != caster.faction && it.isAlive && !it.isBusted }
            .minByOrNull { hypot(it.x - caster.x, it.y - caster.y) }
        if (nearestEnemy != null && hypot(nearestEnemy.x - caster.x, nearestEnemy.y - caster.y) <= skill.range + 3f) {
            caster.facingRad = atan2(nearestEnemy.y - caster.y, nearestEnemy.x - caster.x)
        }

        when (skill.kind) {
            SkillKind.DASH_STRIKE -> {
                val dashDist = (skill.range * 0.65f).coerceAtMost(3.5f)
                caster.x += cos(caster.facingRad) * dashDist
                caster.y += sin(caster.facingRad) * dashDist
                clampAndResolveMap(caster)
                hitEnemiesInRadius(caster, caster.x, caster.y, skill.radius, scaledPower, hitsAllLayers = true)
            }
            SkillKind.AOE_BURST -> {
                hitEnemiesInRadius(caster, caster.x, caster.y, skill.radius, scaledPower, hitsAllLayers = true)
            }
            SkillKind.PROJECTILE -> {
                val speed = 13.5f
                world.projectiles.add(
                    ProjectileEntity(
                        id = nextEntityId++,
                        ownerId = caster.id,
                        faction = caster.faction,
                        x = caster.x,
                        y = caster.y,
                        vx = cos(caster.facingRad) * speed,
                        vy = sin(caster.facingRad) * speed,
                        damage = scaledPower,
                        radius = 0.45f,
                        lifeSec = skill.range / speed,
                        colorHex = caster.hero.accentColorHex,
                        hitsAllLayers = true
                    )
                )
            }
            SkillKind.TEAM_BUFF -> {
                for (ally in world.entities.values) {
                    if (ally.faction == caster.faction && ally.isAlive &&
                        hypot(ally.x - caster.x, ally.y - caster.y) <= skill.radius
                    ) {
                        ally.hp = (ally.hp + scaledPower * 0.65f).coerceAtMost(ally.maxHp)
                        ally.shieldHp = (ally.shieldHp + scaledPower * 0.5f).coerceAtMost(260f)
                        ally.speedBuffTimer = 3.5f
                        // Support purr also lowers noise!
                        if (caster.hero.id == "duchess") {
                            ally.noise = (ally.noise - 35f).coerceAtLeast(0f)
                        }
                    }
                }
            }
            SkillKind.LURE_CRASH -> {
                hitEnemiesInRadius(caster, caster.x, caster.y, skill.radius, scaledPower, hitsAllLayers = true)
                lureOwnerTo(caster.x, caster.y)
            }
        }
    }

    private fun hitEnemiesInRadius(
        caster: PetEntity,
        cx: Float,
        cy: Float,
        radius: Float,
        damage: Float,
        hitsAllLayers: Boolean
    ) {
        for (target in world.entities.values) {
            if (target.id == caster.id || (!target.isDummy && target.faction == caster.faction)) continue
            if (!target.isAlive || target.isBusted) continue
            if (!hitsAllLayers && target.layer != caster.layer) continue
            if (hypot(target.x - cx, target.y - cy) <= radius + target.hero.radius) {
                applyDamageToPet(caster, target, damage)
            }
        }
        for (minion in world.minions) {
            if (minion.faction == caster.faction || !minion.isAlive) continue
            if (hypot(minion.x - cx, minion.y - cy) <= radius + minion.radius) {
                damageMinion(caster, minion, damage)
            }
        }
    }

    private fun addNoise(pet: PetEntity, baseNoise: Float, ringRadius: Float) {
        val factionMult = if (pet.faction == Faction.DOGS) 1.30f else 1.0f
        val added = baseNoise * factionMult
        pet.noise = (pet.noise + added).coerceAtMost(100f)

        if (added >= 16f) {
            world.noiseRings.add(
                NoiseRing(
                    x = pet.x,
                    y = pet.y,
                    radius = 0.5f,
                    maxRadius = ringRadius,
                    lifeSec = 0.55f,
                    maxLifeSec = 0.55f,
                    faction = pet.faction
                )
            )
        }
        // Very loud noises automatically lure the Owner!
        if (added >= 48f) {
            lureOwnerTo(pet.x, pet.y)
        }
    }

    private fun lureOwnerTo(x: Float, y: Float) {
        val owner = world.owner ?: return
        if (owner.state == OwnerState.TREAT_TIME) return
        owner.state = OwnerState.INVESTIGATING
        owner.lureX = x
        owner.lureY = y
        owner.lureTimer = 6.0f
        world.emit(SimEventType.OWNER_LURED, x, y, label = "OWNER LURED!")
    }

    private fun updateOwner() {
        val owner = world.owner ?: return
        if (owner.alertFlashTimer > 0f) owner.alertFlashTimer = (owner.alertFlashTimer - DT).coerceAtLeast(0f)

        // Treat Time schedule
        if (owner.state == OwnerState.TREAT_TIME) {
            owner.treatActiveTimer -= DT
            if (owner.treatActiveTimer <= 0f) {
                owner.state = OwnerState.PATROL
                owner.treatCooldownSec = TREAT_INTERVAL_SEC
            }
        } else {
            owner.treatCooldownSec -= DT
            if (owner.treatCooldownSec <= 0f) {
                owner.state = OwnerState.TREAT_TIME
                owner.treatActiveTimer = TREAT_DURATION_SEC
                owner.lureX = null
                owner.lureY = null
                world.emit(SimEventType.TREAT_TIME_START, owner.x, owner.y, label = "TREAT TIME!")
                world.showBanner("TREAT TIME! HOLD [SIT] NEAR THE OWNER!", 4.0f)
            }
        }

        // Movement: Patrol or Investigating lure (stays still during Treat Time)
        if (owner.state == OwnerState.INVESTIGATING) {
            owner.lureTimer -= DT
            val lx = owner.lureX
            val ly = owner.lureY
            if (lx == null || ly == null || owner.lureTimer <= 0f) {
                owner.state = OwnerState.PATROL
            } else {
                moveOwnerToward(owner, lx, ly, speed = 3.0f)
                if (hypot(lx - owner.x, ly - owner.y) < 1.2f) {
                    owner.lureTimer = owner.lureTimer.coerceAtMost(1.5f)
                }
            }
        } else if (owner.state == OwnerState.PATROL) {
            val (wx, wy) = ownerPatrolWaypoints[owner.waypointIndex % ownerPatrolWaypoints.size]
            moveOwnerToward(owner, wx, wy, speed = 2.3f)
            if (hypot(wx - owner.x, wy - owner.y) < 0.8f) {
                owner.waypointIndex = (owner.waypointIndex + 1) % ownerPatrolWaypoints.size
            }
        }

        // Check BUSTED for any alive pet inside the Owner's vision cone with full noise
        for (pet in world.entities.values) {
            if (!pet.isAlive || pet.isBusted || pet.isDummy) continue
            if (pet.noise >= 100f && isInsideOwnerCone(owner, pet.x, pet.y)) {
                pet.bustedTimer = BUSTED_DURATION_SEC
                pet.noise = 0f
                pet.sitProgress = 0f
                pet.bustedCount++
                owner.alertFlashTimer = 1.2f
                world.emit(SimEventType.BUSTED, pet.x, pet.y, label = "BUSTED! TIME-OUT!")
                if (pet.isPlayer) {
                    world.showBanner("BUSTED BY THE OWNER! 4s TIME-OUT!", 3.0f)
                }
            }
        }
    }

    private fun moveOwnerToward(owner: OwnerEntity, tx: Float, ty: Float, speed: Float) {
        val dx = tx - owner.x
        val dy = ty - owner.y
        val d = hypot(dx, dy)
        if (d > 0.05f) {
            owner.x += (dx / d) * speed * DT
            owner.y += (dy / d) * speed * DT
            owner.facingRad = atan2(dy, dx)
        }
    }

    private fun grantTreatTimeWin(winnerFaction: Faction, owner: OwnerEntity) {
        owner.state = OwnerState.PATROL
        owner.treatActiveTimer = 0f
        owner.treatCooldownSec = TREAT_INTERVAL_SEC

        for (pet in world.entities.values) {
            pet.sitProgress = 0f
            if (pet.faction == winnerFaction && pet.isAlive) {
                pet.ownerFavorTimer = 20f
                pet.shieldHp = (pet.shieldHp + 150f).coerceAtMost(300f)
                pet.kibble += 60
                grantXp(pet, 45)
            }
        }
        world.emit(SimEventType.TREAT_TIME_WON, owner.x, owner.y, label = "${winnerFaction.displayName.uppercase()} FAVOR!")
        world.showBanner("${winnerFaction.displayName.uppercase()} WON OWNER'S FAVOR!", 3.5f)
    }

    private fun updateProjectiles() {
        val iter = world.projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.x += p.vx * DT
            p.y += p.vy * DT
            p.lifeSec -= DT
            if (p.lifeSec <= 0f || p.x < 0f || p.x > map.width || p.y < 0f || p.y > map.height) {
                iter.remove()
                continue
            }

            val caster = world.entities[p.ownerId]
            var hit = false

            // Hit enemy pet
            for (target in world.entities.values) {
                if (target.faction == p.faction || !target.isAlive || target.isBusted) continue
                if (hypot(target.x - p.x, target.y - p.y) <= p.radius + target.hero.radius) {
                    applyDamageToPet(caster, target, p.damage)
                    hit = true
                    break
                }
            }
            if (!hit) {
                for (minion in world.minions) {
                    if (minion.faction == p.faction || !minion.isAlive) continue
                    if (hypot(minion.x - p.x, minion.y - p.y) <= p.radius + minion.radius) {
                        damageMinion(caster, minion, p.damage)
                        hit = true
                        break
                    }
                }
            }
            if (hit) iter.remove()
        }
    }

    private fun updateMinions() {
        world.waveCooldownSec -= DT
        if (world.waveCooldownSec <= 0f) {
            world.waveCooldownSec = WAVE_INTERVAL_SEC
            spawnMinionWave()
        }

        val iter = world.minions.iterator()
        while (iter.hasNext()) {
            val m = iter.next()
            if (!m.isAlive) {
                iter.remove()
                continue
            }
            if (m.attackCooldown > 0f) m.attackCooldown = (m.attackCooldown - DT).coerceAtLeast(0f)

            // Fight nearest enemy minion, hero, or structure within 3.2m
            val enemyMinion = world.minions
                .filter { it.faction != m.faction && it.isAlive }
                .minByOrNull { hypot(it.x - m.x, it.y - m.y) }
            val enemyStruct = world.structures
                .filter { it.faction != m.faction && it.isAlive }
                .minByOrNull { hypot(it.x - m.x, it.y - m.y) }
            val enemyHero = world.entities.values
                .filter { it.faction != m.faction && it.isAlive && !it.isBusted && it.layer == ElevationLayer.FLOOR }
                .minByOrNull { hypot(it.x - m.x, it.y - m.y) }

            val dMin = enemyMinion?.let { hypot(it.x - m.x, it.y - m.y) } ?: Float.MAX_VALUE
            val dStr = enemyStruct?.let { hypot(it.x - m.x, it.y - m.y) } ?: Float.MAX_VALUE
            val dHer = enemyHero?.let { hypot(it.x - m.x, it.y - m.y) } ?: Float.MAX_VALUE

            when {
                enemyMinion != null && dMin <= m.attackRange + enemyMinion.radius -> {
                    if (m.attackCooldown <= 0f) {
                        m.attackCooldown = 1.0f
                        enemyMinion.hp -= m.attackDamage
                    }
                }
                enemyStruct != null && dStr <= m.attackRange + enemyStruct.radius -> {
                    if (m.attackCooldown <= 0f) {
                        m.attackCooldown = 1.0f
                        damageStructure(null, enemyStruct, m.attackDamage)
                    }
                }
                enemyHero != null && dHer <= m.attackRange + enemyHero.hero.radius -> {
                    if (m.attackCooldown <= 0f) {
                        m.attackCooldown = 1.0f
                        applyDamageToPet(null, enemyHero, m.attackDamage)
                    }
                }
                else -> {
                    val tx = if (m.faction == Faction.CATS) map.dogCoreX else map.catCoreX
                    val ty = if (abs(m.x - tx) > 9f) {
                        if (m.lane == Lane.BALCONY) 27.5f else 6.5f
                    } else {
                        if (m.faction == Faction.CATS) map.dogCoreY else map.catCoreY
                    }
                    val dx = tx - m.x
                    val dy = ty - m.y
                    val d = hypot(dx, dy)
                    if (d > 0.1f) {
                        m.x += (dx / d) * m.moveSpeed * DT
                        m.y += (dy / d) * m.moveSpeed * DT
                    }
                }
            }
        }
    }

    private fun spawnMinionWave() {
        for (lane in Lane.entries) {
            val ly = if (lane == Lane.BALCONY) 27.5f else 6.5f
            repeat(2) { i ->
                val offset = i * 1.1f
                world.minions.add(MinionEntity(nextEntityId++, Faction.CATS, lane, 10.5f - offset, ly))
                world.minions.add(MinionEntity(nextEntityId++, Faction.DOGS, lane, 45.5f + offset, ly))
            }
        }
    }

    private fun updateStructures() {
        for (s in world.structures) {
            if (!s.isAlive) continue
            if (s.attackCooldown > 0f) {
                s.attackCooldown = (s.attackCooldown - DT).coerceAtLeast(0f)
                continue
            }

            // Guard Toys prioritize enemy minions in range, then enemy heroes
            val targetMinion = world.minions
                .filter { it.faction != s.faction && it.isAlive && hypot(it.x - s.x, it.y - s.y) <= s.attackRange }
                .minByOrNull { hypot(it.x - s.x, it.y - s.y) }
            if (targetMinion != null) {
                s.attackCooldown = 1.05f
                fireTowerShot(s, targetMinion.x, targetMinion.y)
                targetMinion.hp -= s.attackDamage
                continue
            }

            val targetHero = world.entities.values
                .filter { it.faction != s.faction && it.isAlive && !it.isBusted && hypot(it.x - s.x, it.y - s.y) <= s.attackRange }
                .minByOrNull { hypot(it.x - s.x, it.y - s.y) }
            if (targetHero != null) {
                s.attackCooldown = 1.05f
                fireTowerShot(s, targetHero.x, targetHero.y)
                applyDamageToPet(null, targetHero, s.attackDamage)
            }
        }
    }

    private fun fireTowerShot(s: StructureEntity, tx: Float, ty: Float) {
        val dx = tx - s.x
        val dy = ty - s.y
        val d = hypot(dx, dy).coerceAtLeast(0.1f)
        val speed = 18f
        world.projectiles.add(
            ProjectileEntity(
                id = nextEntityId++,
                ownerId = -s.id,
                faction = s.faction,
                x = s.x,
                y = s.y,
                vx = (dx / d) * speed,
                vy = (dy / d) * speed,
                damage = 0f, // visual tracer; damage applied immediately for crisp turret feel
                radius = 0.25f,
                lifeSec = (d / speed).coerceAtMost(0.35f),
                colorHex = if (s.faction == Faction.CATS) 0xEC4899 else 0xFACC15
            )
        )
    }

    private fun applyDamageToPet(attacker: PetEntity?, target: PetEntity, rawDamage: Float) {
        if (!target.isAlive || target.isBusted) return
        // Taking damage interrupts Treat Time Sit!
        target.sitProgress = 0f

        var rem = rawDamage
        if (target.shieldHp > 0f) {
            val absorbed = minOf(target.shieldHp, rem)
            target.shieldHp -= absorbed
            rem -= absorbed
        }
        target.hp = (target.hp - rem).coerceAtLeast(0f)
        target.hurtFlashTimer = 0.16f
        world.emit(SimEventType.HIT, target.x, target.y, value = rawDamage.toInt(), label = "-${rawDamage.toInt()}")

        if (target.hp <= 0f && !target.isDummy) {
            // Cats passive: Nine Lives revives once per match in place!
            if (target.faction == Faction.CATS && !target.nineLivesUsed) {
                target.nineLivesUsed = true
                target.reviveTimer = 2.5f
                world.emit(SimEventType.NINE_LIVES, target.x, target.y, label = "REVIVING...")
                return
            }

            target.deaths++
            val baseRespawn = 7.0f + target.level * 0.6f
            val ownerOnDogSide = (world.owner?.x ?: 0f) >= map.width * 0.5f
            val loyalMult = if (target.faction == Faction.DOGS && ownerOnDogSide) 0.80f else 1.0f
            target.respawnTimer = baseRespawn * loyalMult

            if (attacker != null) {
                attacker.kills++
                attacker.kibble += 120
                grantXp(attacker, 85)
                if (attacker.faction == Faction.CATS) world.catsKills++ else world.dogsKills++
                world.emit(SimEventType.HERO_KILL, target.x, target.y, label = "${attacker.hero.name.uppercase()} KO!")
            }
        }
    }

    private fun damageMinion(attacker: PetEntity?, minion: MinionEntity, damage: Float) {
        minion.hp -= damage
        if (minion.hp <= 0f && attacker != null) {
            attacker.kibble += 25
            grantXp(attacker, 22)
        }
    }

    private fun damageStructure(attacker: PetEntity?, structure: StructureEntity, damage: Float) {
        if (!structure.isAlive) return
        structure.hp = (structure.hp - damage).coerceAtLeast(0f)
        if (structure.hp <= 0f) {
            if (attacker != null) {
                attacker.kibble += 150
                grantXp(attacker, 100)
            }
            world.emit(SimEventType.TOWER_DOWN, structure.x, structure.y, label = "${structure.name.uppercase()} DOWN!")
            if (structure.kind == StructureKind.BASE_CORE) {
                val winningSide = structure.faction.opposite()
                world.winner = winningSide
                world.emit(SimEventType.MATCH_WON, structure.x, structure.y, label = "${winningSide.displayName.uppercase()} WIN!")
                world.showBanner("${winningSide.displayName.uppercase()} VICTORY!", 99f)
            } else {
                world.showBanner("${structure.name.uppercase()} DESTROYED!", 3.0f)
            }
        }
    }

    private fun grantXp(pet: PetEntity, amount: Int) {
        if (pet.level >= 12) return
        pet.xp += amount
        while (pet.level < 12 && pet.xp >= 100) {
            pet.xp -= 100
            pet.level++
            pet.hp = (pet.hp + 45f).coerceAtMost(pet.maxHp)
        }
    }

    private fun updateNoiseRings() {
        val iter = world.noiseRings.iterator()
        while (iter.hasNext()) {
            val r = iter.next()
            r.lifeSec -= DT
            val progress = 1f - (r.lifeSec / r.maxLifeSec).coerceIn(0f, 1f)
            r.radius = 0.5f + (r.maxRadius - 0.5f) * progress
            if (r.lifeSec <= 0f) iter.remove()
        }
    }

    companion object {
        const val TICK_RATE_HZ = 30
        const val DT = 1f / TICK_RATE_HZ
        const val JUMP_REACH_METERS = 1.6f
        const val CROSS_LAYER_MIN_RANGE = 4.0f
        const val PACK_RADIUS_M = 7.5f
        const val BUSTED_DURATION_SEC = 4.0f
        const val TREAT_INTERVAL_SEC = 75.0f
        const val TREAT_DURATION_SEC = 15.0f
        const val TREAT_SIT_RADIUS_M = 3.8f
        const val WAVE_INTERVAL_SEC = 25.0f

        fun isInsideOwnerCone(owner: OwnerEntity, px: Float, py: Float): Boolean {
            val dx = px - owner.x
            val dy = py - owner.y
            val dist = hypot(dx, dy)
            if (dist > owner.coneRange) return false
            if (dist < 1.0f) return true
            var diff = atan2(dy, dx) - owner.facingRad
            while (diff > PI) diff -= (2.0 * PI).toFloat()
            while (diff < -PI) diff += (2.0 * PI).toFloat()
            return abs(diff) <= owner.coneHalfAngleRad
        }
    }
}
