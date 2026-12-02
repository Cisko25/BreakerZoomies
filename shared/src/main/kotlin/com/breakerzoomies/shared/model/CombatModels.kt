package com.breakerzoomies.shared.model

enum class StructureKind {
    GUARD_TOY,
    BASE_CORE
}

enum class Lane {
    BALCONY,
    HALLWAY
}

data class StructureEntity(
    val id: Int,
    val name: String,
    val faction: Faction,
    val kind: StructureKind,
    val lane: Lane?,
    val x: Float,
    val y: Float,
    val radius: Float,
    val maxHp: Float,
    var hp: Float = maxHp,
    val attackRange: Float = 6.2f,
    val attackDamage: Float = 52f,
    var attackCooldown: Float = 0f
) {
    val isAlive: Boolean get() = hp > 0f
}

data class MinionEntity(
    val id: Int,
    val faction: Faction,
    val lane: Lane,
    var x: Float,
    var y: Float,
    var waypointIndex: Int = 0,
    val maxHp: Float = 180f,
    var hp: Float = maxHp,
    val radius: Float = 0.36f,
    val moveSpeed: Float = 3.1f,
    val attackDamage: Float = 16f,
    val attackRange: Float = 1.6f,
    var attackCooldown: Float = 0f
) {
    val isAlive: Boolean get() = hp > 0f
}

data class ProjectileEntity(
    val id: Int,
    val ownerId: Int,
    val faction: Faction,
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val damage: Float,
    val radius: Float,
    var lifeSec: Float,
    val colorHex: Int,
    val hitsAllLayers: Boolean = true
)

data class NoiseRing(
    val x: Float,
    val y: Float,
    var radius: Float,
    val maxRadius: Float,
    var lifeSec: Float,
    val maxLifeSec: Float,
    val faction: Faction
)

enum class OwnerState {
    PATROL,
    INVESTIGATING,
    TREAT_TIME
}

data class OwnerEntity(
    var x: Float,
    var y: Float,
    var facingRad: Float = 0f,
    var state: OwnerState = OwnerState.PATROL,
    var waypointIndex: Int = 0,
    var lureX: Float? = null,
    var lureY: Float? = null,
    var lureTimer: Float = 0f,
    var treatCooldownSec: Float = 45f, // First Treat Time arrives quickly so players experience it early!
    var treatActiveTimer: Float = 0f,
    var alertFlashTimer: Float = 0f,
    val coneRange: Float = 9.0f,
    val coneHalfAngleRad: Float = 0.60f // ~34 deg each side (~68 deg total cone)
)
