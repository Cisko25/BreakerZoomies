package com.breakerzoomies.shared.model

enum class Faction(val displayName: String) {
    CATS("Team Cats"),
    DOGS("Team Dogs");

    fun opposite(): Faction = if (this == CATS) DOGS else CATS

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

enum class SkillKind {
    DASH_STRIKE,    // Dash forward + damage + short slow/stun
    AOE_BURST,      // Area damage around self or target
    PROJECTILE,     // Long-range skillshot (hits across layers)
    TEAM_BUFF,      // Speed + shield + heal to nearby allies
    LURE_CRASH      // Loud noise burst that lures the Owner + AoE damage
}

data class SkillDef(
    val name: String,
    val shortLabel: String,
    val kind: SkillKind,
    val cooldownSec: Float,
    val range: Float,
    val radius: Float,
    val power: Float,
    val noise: Float,
    val isUltimate: Boolean = false
)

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
    val tagline: String,
    val skills: List<SkillDef>
) {
    val canClimbFurniture: Boolean get() = faction == Faction.CATS
}

object HeroRegistry {
    val all: List<HeroDef> = listOf(
        // ================= CATS (vertical furniture climbers, Nine Lives) =================
        HeroDef(
            id = "mochi",
            name = "Mochi",
            breed = "Siamese",
            faction = Faction.CATS,
            role = HeroRole.ASSASSIN,
            maxHp = 540f,
            moveSpeed = 5.6f,
            attackDamage = 58f,
            attackRange = 2.1f,
            attackCooldownSec = 0.65f,
            radius = 0.55f,
            primaryColorHex = 0xE6D5B8,
            accentColorHex = 0x4A3728,
            ultimateName = "Midnight Prowl",
            tagline = "Silent counter-hopper & ambush assassin.",
            skills = listOf(
                SkillDef("Pounce", "S1", SkillKind.DASH_STRIKE, 5.0f, 4.2f, 1.8f, 85f, noise = 18f),
                SkillDef("Claw Flurry", "S2", SkillKind.AOE_BURST, 6.5f, 2.5f, 2.5f, 95f, noise = 22f),
                SkillDef("Midnight Prowl", "ULT", SkillKind.DASH_STRIKE, 18.0f, 5.5f, 2.4f, 175f, noise = 28f, isUltimate = true)
            )
        ),
        HeroDef(
            id = "mufasa",
            name = "Mufasa",
            breed = "Maine Coon",
            faction = Faction.CATS,
            role = HeroRole.TANK,
            maxHp = 800f,
            moveSpeed = 4.7f,
            attackDamage = 44f,
            attackRange = 2.0f,
            attackCooldownSec = 0.85f,
            radius = 0.68f,
            primaryColorHex = 0xC97A3D,
            accentColorHex = 0x6B3A19,
            ultimateName = "King of the Couch",
            tagline = "Claims furniture zones and slows intruders.",
            skills = listOf(
                SkillDef("Heavy Paw", "S1", SkillKind.AOE_BURST, 5.5f, 2.8f, 2.8f, 75f, noise = 25f),
                SkillDef("Fluff Shield", "S2", SkillKind.TEAM_BUFF, 8.0f, 4.5f, 4.5f, 130f, noise = 16f),
                SkillDef("King of the Couch", "ULT", SkillKind.AOE_BURST, 20.0f, 4.2f, 4.2f, 155f, noise = 40f, isUltimate = true)
            )
        ),
        HeroDef(
            id = "hex",
            name = "Hex",
            breed = "Black Cat",
            faction = Faction.CATS,
            role = HeroRole.MAGE,
            maxHp = 500f,
            moveSpeed = 5.1f,
            attackDamage = 52f,
            attackRange = 5.2f,
            attackCooldownSec = 0.78f,
            radius = 0.54f,
            primaryColorHex = 0x262630,
            accentColorHex = 0xA855F7,
            ultimateName = "Curse Circle",
            tagline = "Ranged hexes from high shelves.",
            skills = listOf(
                SkillDef("Hairball Orb", "S1", SkillKind.PROJECTILE, 4.5f, 7.5f, 1.4f, 95f, noise = 20f),
                SkillDef("Hiss Wave", "S2", SkillKind.AOE_BURST, 6.5f, 3.2f, 3.2f, 80f, noise = 30f),
                SkillDef("Curse Circle", "ULT", SkillKind.AOE_BURST, 18.0f, 6.0f, 3.8f, 165f, noise = 35f, isUltimate = true)
            )
        ),
        HeroDef(
            id = "tiger",
            name = "Tiger",
            breed = "Bengal",
            faction = Faction.CATS,
            role = HeroRole.FIGHTER,
            maxHp = 650f,
            moveSpeed = 5.2f,
            attackDamage = 54f,
            attackRange = 2.2f,
            attackCooldownSec = 0.72f,
            radius = 0.60f,
            primaryColorHex = 0xD9822B,
            accentColorHex = 0x2D1B0E,
            ultimateName = "Counter Swipe",
            tagline = "Knocks plates to lure the Owner onto rivals.",
            skills = listOf(
                SkillDef("Leap Slash", "S1", SkillKind.DASH_STRIKE, 5.0f, 3.8f, 2.0f, 85f, noise = 24f),
                SkillDef("Plate Knock", "S2", SkillKind.LURE_CRASH, 8.0f, 4.5f, 3.0f, 70f, noise = 55f),
                SkillDef("Counter Swipe", "ULT", SkillKind.LURE_CRASH, 18.0f, 5.5f, 3.8f, 150f, noise = 70f, isUltimate = true)
            )
        ),
        HeroDef(
            id = "duchess",
            name = "Duchess",
            breed = "Persian",
            faction = Faction.CATS,
            role = HeroRole.SUPPORT,
            maxHp = 560f,
            moveSpeed = 5.0f,
            attackDamage = 38f,
            attackRange = 4.8f,
            attackCooldownSec = 0.80f,
            radius = 0.56f,
            primaryColorHex = 0xF3EFEA,
            accentColorHex = 0xF472B6,
            ultimateName = "Royal Purr",
            tagline = "Heals allies and silences team noise.",
            skills = listOf(
                SkillDef("Ribbon Bolt", "S1", SkillKind.PROJECTILE, 5.0f, 6.8f, 1.3f, 75f, noise = 15f),
                SkillDef("Soft Purr", "S2", SkillKind.TEAM_BUFF, 7.5f, 5.5f, 5.5f, 120f, noise = 10f),
                SkillDef("Royal Purr", "ULT", SkillKind.TEAM_BUFF, 19.0f, 7.0f, 7.0f, 210f, noise = 12f, isUltimate = true)
            )
        ),

        // ================= DOGS (Pack aura, Loyal respawn, louder skills) =================
        HeroDef(
            id = "tank",
            name = "Tank",
            breed = "Bulldog",
            faction = Faction.DOGS,
            role = HeroRole.TANK,
            maxHp = 860f,
            moveSpeed = 4.6f,
            attackDamage = 48f,
            attackRange = 2.0f,
            attackCooldownSec = 0.85f,
            radius = 0.70f,
            primaryColorHex = 0xB87C4C,
            accentColorHex = 0xFFFFFF,
            ultimateName = "Belly Flop",
            tagline = "Heavy frontline brawler that shakes furniture.",
            skills = listOf(
                SkillDef("Shoulder Charge", "S1", SkillKind.DASH_STRIKE, 5.5f, 4.0f, 2.1f, 80f, noise = 32f),
                SkillDef("Loud Growl", "S2", SkillKind.LURE_CRASH, 7.5f, 3.6f, 3.6f, 65f, noise = 52f),
                SkillDef("Belly Flop", "ULT", SkillKind.AOE_BURST, 19.0f, 4.5f, 4.0f, 165f, noise = 62f, isUltimate = true)
            )
        ),
        HeroDef(
            id = "goldie",
            name = "Goldie",
            breed = "Golden Retriever",
            faction = Faction.DOGS,
            role = HeroRole.SUPPORT,
            maxHp = 640f,
            moveSpeed = 5.1f,
            attackDamage = 42f,
            attackRange = 4.5f,
            attackCooldownSec = 0.78f,
            radius = 0.62f,
            primaryColorHex = 0xEAB308,
            accentColorHex = 0xFEF08A,
            ultimateName = "Zoomies",
            tagline = "Speeds up the whole pack with loyal shields.",
            skills = listOf(
                SkillDef("Fetch Ball", "S1", SkillKind.PROJECTILE, 5.0f, 6.8f, 1.4f, 80f, noise = 24f),
                SkillDef("Wag Shield", "S2", SkillKind.TEAM_BUFF, 7.5f, 5.5f, 5.5f, 125f, noise = 20f),
                SkillDef("Zoomies", "ULT", SkillKind.TEAM_BUFF, 18.0f, 7.5f, 7.5f, 220f, noise = 45f, isUltimate = true)
            )
        ),
        HeroDef(
            id = "blizzard",
            name = "Blizzard",
            breed = "Husky",
            faction = Faction.DOGS,
            role = HeroRole.FIGHTER,
            maxHp = 690f,
            moveSpeed = 5.3f,
            attackDamage = 55f,
            attackRange = 2.2f,
            attackCooldownSec = 0.72f,
            radius = 0.62f,
            primaryColorHex = 0x94A3B8,
            accentColorHex = 0x38BDF8,
            ultimateName = "Howl",
            tagline = "Doubles Pack speed & attack (very loud!).",
            skills = listOf(
                SkillDef("Sled Dash", "S1", SkillKind.DASH_STRIKE, 5.0f, 4.4f, 2.0f, 90f, noise = 30f),
                SkillDef("Frost Bite", "S2", SkillKind.AOE_BURST, 6.5f, 2.8f, 2.8f, 95f, noise = 34f),
                SkillDef("Pack Howl", "ULT", SkillKind.LURE_CRASH, 18.0f, 5.5f, 5.5f, 145f, noise = 75f, isUltimate = true)
            )
        ),
        HeroDef(
            id = "biscuit",
            name = "Biscuit",
            breed = "Corgi",
            faction = Faction.DOGS,
            role = HeroRole.MARKSMAN,
            maxHp = 520f,
            moveSpeed = 5.2f,
            attackDamage = 56f,
            attackRange = 5.5f,
            attackCooldownSec = 0.68f,
            radius = 0.54f,
            primaryColorHex = 0xEA8C2D,
            accentColorHex = 0xFFF7ED,
            ultimateName = "Royal Barrage",
            tagline = "Tennis-ball marksman who can hit high counters.",
            skills = listOf(
                SkillDef("Tennis Volley", "S1", SkillKind.PROJECTILE, 4.5f, 7.8f, 1.4f, 100f, noise = 26f),
                SkillDef("Corgi Roll", "S2", SkillKind.DASH_STRIKE, 6.0f, 3.8f, 1.8f, 70f, noise = 22f),
                SkillDef("Royal Barrage", "ULT", SkillKind.PROJECTILE, 17.0f, 8.5f, 2.4f, 175f, noise = 48f, isUltimate = true)
            )
        ),
        HeroDef(
            id = "shepherd",
            name = "Shepherd",
            breed = "Border Collie",
            faction = Faction.DOGS,
            role = HeroRole.CONTROLLER,
            maxHp = 610f,
            moveSpeed = 5.4f,
            attackDamage = 46f,
            attackRange = 4.2f,
            attackCooldownSec = 0.75f,
            radius = 0.58f,
            primaryColorHex = 0x1E293B,
            accentColorHex = 0xF8FAFC,
            ultimateName = "Herd",
            tagline = "Pushes enemies straight into the Owner's cone.",
            skills = listOf(
                SkillDef("Bark Ping", "S1", SkillKind.LURE_CRASH, 6.0f, 5.0f, 2.6f, 75f, noise = 50f),
                SkillDef("Quick Step", "S2", SkillKind.DASH_STRIKE, 5.5f, 4.2f, 1.8f, 75f, noise = 24f),
                SkillDef("Herd", "ULT", SkillKind.AOE_BURST, 18.0f, 5.0f, 4.2f, 155f, noise = 55f, isUltimate = true)
            )
        )
    )

    private val byId: Map<String, HeroDef> = all.associateBy { it.id }

    fun get(id: String?): HeroDef = byId[id?.lowercase()] ?: all.first()

    fun byFaction(faction: Faction): List<HeroDef> = all.filter { it.faction == faction }

    fun defaultFor(faction: Faction): HeroDef = byFaction(faction).first()
}
