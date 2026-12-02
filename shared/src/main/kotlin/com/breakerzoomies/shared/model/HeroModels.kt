package com.breakerzoomies.shared.model

enum class Faction(val displayName: String) {
    CATS("Team Cats"),
    DOGS("Team Dogs");

    companion object {
        fun fromString(raw: String?): Faction = when (raw?.lowercase()) {
            "dogs", "dog" -> DOGS
            else -> CATS
        }
    }
}

enum class ElevationLayer {
    FLOOR,
    FURNITURE
}

enum class HeroRole(val label: String) {
    TANK("Tank"),
    ASSASSIN("Assassin"),
    MAGE("Mage"),
    FIGHTER("Fighter"),
    SUPPORT("Support"),
    MARKSMAN("Marksman"),
    CONTROLLER("Controller")
}

data class HeroDef(
    val id: String,
    val name: String,
    val breed: String,
    val faction: Faction,
    val role: HeroRole,
    val maxHp: Float,
    val moveSpeed: Float,
    val attackDamage: Float,
    val attackRange: Float,
    val attackCooldownSec: Float,
    val radius: Float,
    val primaryColorHex: Int,
    val accentColorHex: Int,
    val ultimateName: String,
    val tagline: String
) {
    val canClimbFurniture: Boolean get() = faction == Faction.CATS
}

object HeroRegistry {
    val all: List<HeroDef> = listOf(
        // CATS (vertical furniture climbers)
        HeroDef(
            id = "mochi",
            name = "Mochi",
            breed = "Siamese",
            faction = Faction.CATS,
            role = HeroRole.ASSASSIN,
            maxHp = 520f,
            moveSpeed = 5.6f,
            attackDamage = 58f,
            attackRange = 2.1f,
            attackCooldownSec = 0.65f,
            radius = 0.55f,
            primaryColorHex = 0xE6D5B8,
            accentColorHex = 0x4A3728,
            ultimateName = "Midnight Prowl",
            tagline = "Silent counter-hopper & ambush assassin."
        ),
        HeroDef(
            id = "mufasa",
            name = "Mufasa",
            breed = "Maine Coon",
            faction = Faction.CATS,
            role = HeroRole.TANK,
            maxHp = 780f,
            moveSpeed = 4.6f,
            attackDamage = 44f,
            attackRange = 2.0f,
            attackCooldownSec = 0.85f,
            radius = 0.68f,
            primaryColorHex = 0xC97A3D,
            accentColorHex = 0x6B3A19,
            ultimateName = "King of the Couch",
            tagline = "Claims furniture zones and slows intruders."
        ),
        HeroDef(
            id = "hex",
            name = "Hex",
            breed = "Black Cat",
            faction = Faction.CATS,
            role = HeroRole.MAGE,
            maxHp = 490f,
            moveSpeed = 5.1f,
            attackDamage = 52f,
            attackRange = 5.2f,
            attackCooldownSec = 0.78f,
            radius = 0.54f,
            primaryColorHex = 0x262630,
            accentColorHex = 0xA855F7,
            ultimateName = "Curse Circle",
            tagline = "Ranged hexes from high shelves."
        ),
        HeroDef(
            id = "tiger",
            name = "Tiger",
            breed = "Bengal",
            faction = Faction.CATS,
            role = HeroRole.FIGHTER,
            maxHp = 640f,
            moveSpeed = 5.2f,
            attackDamage = 54f,
            attackRange = 2.2f,
            attackCooldownSec = 0.72f,
            radius = 0.60f,
            primaryColorHex = 0xD9822B,
            accentColorHex = 0x2D1B0E,
            ultimateName = "Counter Swipe",
            tagline = "Knocks plates to lure the Owner onto rivals."
        ),
        HeroDef(
            id = "duchess",
            name = "Duchess",
            breed = "Persian",
            faction = Faction.CATS,
            role = HeroRole.SUPPORT,
            maxHp = 540f,
            moveSpeed = 5.0f,
            attackDamage = 38f,
            attackRange = 4.8f,
            attackCooldownSec = 0.80f,
            radius = 0.56f,
            primaryColorHex = 0xF3EFEA,
            accentColorHex = 0xF472B6,
            ultimateName = "Royal Purr",
            tagline = "Heals allies and silences team noise."
        ),

        // DOGS (pack hunters, noisy, loyal)
        HeroDef(
            id = "tank",
            name = "Tank",
            breed = "Bulldog",
            faction = Faction.DOGS,
            role = HeroRole.TANK,
            maxHp = 840f,
            moveSpeed = 4.5f,
            attackDamage = 48f,
            attackRange = 2.0f,
            attackCooldownSec = 0.85f,
            radius = 0.70f,
            primaryColorHex = 0xB87C4C,
            accentColorHex = 0xFFFFFF,
            ultimateName = "Belly Flop",
            tagline = "Heavy frontline brawler that shakes furniture."
        ),
        HeroDef(
            id = "goldie",
            name = "Goldie",
            breed = "Golden Retriever",
            faction = Faction.DOGS,
            role = HeroRole.SUPPORT,
            maxHp = 620f,
            moveSpeed = 5.1f,
            attackDamage = 42f,
            attackRange = 4.5f,
            attackCooldownSec = 0.78f,
            radius = 0.62f,
            primaryColorHex = 0xEAB308,
            accentColorHex = 0xFEF08A,
            ultimateName = "Zoomies",
            tagline = "Speeds up the whole pack with loyal shields."
        ),
        HeroDef(
            id = "blizzard",
            name = "Blizzard",
            breed = "Husky",
            faction = Faction.DOGS,
            role = HeroRole.FIGHTER,
            maxHp = 670f,
            moveSpeed = 5.3f,
            attackDamage = 55f,
            attackRange = 2.2f,
            attackCooldownSec = 0.72f,
            radius = 0.62f,
            primaryColorHex = 0x94A3B8,
            accentColorHex = 0x38BDF8,
            ultimateName = "Howl",
            tagline = "Doubles Pack speed & attack (very loud!)."
        ),
        HeroDef(
            id = "biscuit",
            name = "Biscuit",
            breed = "Corgi",
            faction = Faction.DOGS,
            role = HeroRole.MARKSMAN,
            maxHp = 510f,
            moveSpeed = 5.2f,
            attackDamage = 56f,
            attackRange = 5.5f,
            attackCooldownSec = 0.68f,
            radius = 0.54f,
            primaryColorHex = 0xEA8C2D,
            accentColorHex = 0xFFF7ED,
            ultimateName = "Royal Barrage",
            tagline = "Tennis-ball marksman who can hit high counters."
        ),
        HeroDef(
            id = "shepherd",
            name = "Shepherd",
            breed = "Border Collie",
            faction = Faction.DOGS,
            role = HeroRole.CONTROLLER,
            maxHp = 590f,
            moveSpeed = 5.4f,
            attackDamage = 46f,
            attackRange = 4.2f,
            attackCooldownSec = 0.75f,
            radius = 0.58f,
            primaryColorHex = 0x1E293B,
            accentColorHex = 0xF8FAFC,
            ultimateName = "Herd",
            tagline = "Pushes enemies straight into the Owner's cone."
        )
    )

    private val byId: Map<String, HeroDef> = all.associateBy { it.id }

    fun get(id: String?): HeroDef = byId[id?.lowercase()] ?: all.first()

    fun byFaction(faction: Faction): List<HeroDef> = all.filter { it.faction == faction }

    fun defaultFor(faction: Faction): HeroDef = byFaction(faction).first()
}
