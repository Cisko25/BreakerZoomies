package com.breakerzoomies.client.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.map.ObstacleDef
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.model.MinionEntity
import com.breakerzoomies.shared.model.OwnerEntity
import com.breakerzoomies.shared.model.OwnerState
import com.breakerzoomies.shared.model.StructureEntity
import com.breakerzoomies.shared.model.StructureKind
import com.breakerzoomies.shared.sim.PetEntity
import com.breakerzoomies.shared.sim.SimEvent
import com.breakerzoomies.shared.sim.SimEventType
import com.breakerzoomies.shared.sim.Simulation
import com.breakerzoomies.shared.sim.WorldState
import kotlin.math.cos
import kotlin.math.sin

data class FloatingPopup(
    val text: String,
    var x: Float,
    var y: Float,
    val color: Color,
    var life: Float = 1.0f
)

/**
 * 2D top-down 3/4 renderer for The House: rooms, FLOOR/FURNITURE layers,
 * The Owner + live vision cone, noise rings, Guard Toys, minions & projectiles.
 */
class LayeredHouseRenderer {
    private val shapes = ShapeRenderer()
    private val batch = SpriteBatch()
    private val font = BitmapFont().apply {
        data.setScale(0.032f)
        setUseIntegerPositions(false)
    }

    private val popups = mutableListOf<FloatingPopup>()
    private val tmpColor = Color()

    fun addEvents(events: List<SimEvent>) {
        for (ev in events) {
            val color = when (ev.type) {
                SimEventType.HIT, SimEventType.HERO_KILL -> Color(1f, 0.35f, 0.3f, 1f)
                SimEventType.SKILL_CAST -> Color(0.75f, 0.85f, 1f, 1f)
                SimEventType.LAYER_JUMP_UP, SimEventType.NINE_LIVES -> Color(0.35f, 0.95f, 0.55f, 1f)
                SimEventType.LAYER_JUMP_DOWN -> Color(0.65f, 0.85f, 1f, 1f)
                SimEventType.BUSTED -> Color(1f, 0.2f, 0.2f, 1f)
                SimEventType.TREAT_TIME_START, SimEventType.TREAT_TIME_WON -> Color(1f, 0.88f, 0.2f, 1f)
                SimEventType.TOWER_DOWN, SimEventType.MATCH_WON -> Color(1f, 0.65f, 0.2f, 1f)
                else -> Color(1f, 0.82f, 0.25f, 1f)
            }
            if (ev.label.isNotEmpty()) {
                popups.add(FloatingPopup(ev.label, ev.x, ev.y + 0.9f, color))
            }
        }
    }

    fun render(camera: OrthographicCamera, map: HouseMap, world: WorldState, player: PetEntity, deltaSec: Float) {
        updatePopups(deltaSec)

        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

        shapes.projectionMatrix = camera.combined
        batch.projectionMatrix = camera.combined

        // 1. Rooms & floor tiles
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (room in map.rooms) {
            shapes.color = fromRgb(room.floorColorHex)
            shapes.rect(room.rect.x, room.rect.y, room.rect.w, room.rect.h)

            shapes.color = fromRgb(room.tileAccentHex)
            val step = 2f
            var tx = room.rect.x
            var col = 0
            while (tx < room.rect.right - 0.01f) {
                var ty = room.rect.y
                var row = 0
                while (ty < room.rect.top - 0.01f) {
                    if ((row + col) % 2 == 0) {
                        val tw = (room.rect.right - tx).coerceAtMost(step)
                        val th = (room.rect.top - ty).coerceAtMost(step)
                        shapes.rect(tx, ty, tw, th)
                    }
                    ty += step
                    row++
                }
                tx += step
                col++
            }
        }

        // 2. Owner vision cone (drawn on floor so pets & furniture read cleanly above it)
        world.owner?.let { drawOwnerCone(it, world.elapsedSec) }

        // 3. Structures (Guard Toys & Base Cores)
        for (s in world.structures) {
            if (s.isAlive) drawStructure(s)
        }

        // 4. Walls
        for (wall in map.walls) {
            shapes.color = Color(0f, 0f, 0f, 0.35f)
            shapes.rect(wall.rect.x + 0.12f, wall.rect.y - 0.18f, wall.rect.w, wall.rect.h)
            shapes.color = fromRgb(wall.colorHex)
            shapes.rect(wall.rect.x, wall.rect.y, wall.rect.w, wall.rect.h)
            shapes.color = Color(0.8f, 0.84f, 0.9f, 0.25f)
            shapes.rect(wall.rect.x, wall.rect.top - 0.16f, wall.rect.w, 0.16f)
        }

        // 5. Minions (FLOOR layer)
        for (m in world.minions) {
            if (m.isAlive) drawMinion(m)
        }

        // 6. FLOOR-layer pets
        for (entity in world.entities.values) {
            if ((entity.isAlive || entity.isBusted || entity.isReviving) && entity.layer == ElevationLayer.FLOOR) {
                drawPet(entity, yLift = 0f, elapsed = world.elapsedSec)
            }
        }

        // 7. FURNITURE layer
        val highlightFurn = if (player.hero.canClimbFurniture && player.layer == ElevationLayer.FLOOR) {
            map.findNearestFurniture(player.x, player.y, Simulation.JUMP_REACH_METERS)
        } else null

        for (furn in map.furniture) {
            drawFurniture(furn, highlighted = (furn.id == highlightFurn?.id), pulseTime = world.elapsedSec)
        }

        // 8. FURNITURE-layer pets
        for (entity in world.entities.values) {
            if ((entity.isAlive || entity.isBusted || entity.isReviving) && entity.layer == ElevationLayer.FURNITURE) {
                drawPet(entity, yLift = FURNITURE_LIFT_M, elapsed = world.elapsedSec)
            }
        }

        // 9. The Owner NPC body (tall human!)
        world.owner?.let { drawOwnerBody(it) }

        // 10. Projectiles
        for (p in world.projectiles) {
            shapes.color = fromRgb(p.colorHex)
            shapes.circle(p.x, p.y + 0.35f, p.radius, 14)
        }
        shapes.end()

        // 11. Expanding Noise Rings (line mode)
        if (world.noiseRings.isNotEmpty()) {
            shapes.begin(ShapeRenderer.ShapeType.Line)
            for (nr in world.noiseRings) {
                val a = (nr.lifeSec / nr.maxLifeSec).coerceIn(0f, 1f) * 0.75f
                shapes.color = if (nr.faction == Faction.DOGS) Color(1f, 0.65f, 0.15f, a) else Color(0.75f, 0.45f, 1f, a)
                shapes.circle(nr.x, nr.y, nr.radius, 28)
            }
            shapes.end()
        }

        // 12. Labels & floating popups
        batch.begin()
        font.color = Color(1f, 1f, 1f, 0.32f)
        for (room in map.rooms) {
            font.draw(batch, room.name.uppercase(), room.rect.x + 0.6f, room.rect.top - 0.5f)
        }
        font.color = Color(1f, 1f, 1f, 0.58f)
        for (furn in map.furniture) {
            font.draw(batch, furn.label, furn.rect.x + 0.25f, furn.rect.y + furn.rect.h + FURNITURE_LIFT_M - 0.2f)
        }

        world.owner?.let { owner ->
            val tag = when (owner.state) {
                OwnerState.TREAT_TIME -> "THE OWNER (TREAT TIME!)"
                OwnerState.INVESTIGATING -> "THE OWNER (?)"
                OwnerState.PATROL -> "THE OWNER"
            }
            font.color = if (owner.state == OwnerState.TREAT_TIME) Color(1f, 0.9f, 0.2f, 1f) else Color(1f, 0.85f, 0.65f, 0.95f)
            font.draw(batch, tag, owner.x - 1.5f, owner.y + 2.15f)
        }

        for (entity in world.entities.values) {
            if (!entity.isAlive && !entity.isBusted && !entity.isReviving) continue
            val lift = if (entity.layer == ElevationLayer.FURNITURE) FURNITURE_LIFT_M else 0f
            font.color = when {
                entity.isBusted -> Color(1f, 0.3f, 0.3f, 1f)
                entity.isPlayer -> Color(0.45f, 1f, 0.65f, 1f)
                else -> Color.WHITE
            }
            val label = if (entity.isBusted) "BUSTED (${entity.bustedTimer.toInt() + 1}s)" else "Lv${entity.level} ${entity.displayName}"
            font.draw(batch, label, entity.x - 1.25f, entity.y + lift + entity.hero.radius + 0.92f)
        }

        for (p in popups) {
            font.setColor(p.color.r, p.color.g, p.color.b, p.life.coerceIn(0f, 1f))
            font.draw(batch, p.text, p.x - 0.9f, p.y)
        }
        batch.end()
    }

    private fun drawOwnerCone(owner: OwnerEntity, elapsed: Float) {
        val startDeg = (owner.facingRad - owner.coneHalfAngleRad) * MathUtils.radiansToDegrees
        val sweepDeg = (owner.coneHalfAngleRad * 2f) * MathUtils.radiansToDegrees

        shapes.color = when {
            owner.alertFlashTimer > 0f -> Color(1f, 0.2f, 0.2f, 0.36f)
            owner.state == OwnerState.INVESTIGATING -> Color(1f, 0.55f, 0.12f, 0.26f)
            else -> Color(1f, 0.92f, 0.35f, 0.18f)
        }
        shapes.arc(owner.x, owner.y, owner.coneRange, startDeg, sweepDeg, 24)

        // Treat Time pulsing golden capture ring!
        if (owner.state == OwnerState.TREAT_TIME) {
            val pulse = 0.24f + 0.14f * MathUtils.sin(elapsed * 8f)
            shapes.color = Color(1f, 0.85f, 0.15f, pulse)
            shapes.circle(owner.x, owner.y, Simulation.TREAT_SIT_RADIUS_M, 32)
        }
    }

    private fun drawOwnerBody(owner: OwnerEntity) {
        // Big shadow + human torso + head
        shapes.color = Color(0f, 0f, 0f, 0.42f)
        shapes.ellipse(owner.x - 0.95f, owner.y - 0.65f, 1.9f, 0.9f, 20)
        // Torso (blue shirt)
        shapes.color = if (owner.state == OwnerState.TREAT_TIME) Color(0.95f, 0.72f, 0.15f, 1f) else Color(0.22f, 0.45f, 0.82f, 1f)
        shapes.circle(owner.x, owner.y + 0.35f, 0.88f, 24)
        // Head
        shapes.color = Color(0.94f, 0.76f, 0.62f, 1f)
        shapes.circle(owner.x, owner.y + 1.15f, 0.54f, 20)
        // Facing eyes
        val ex = cos(owner.facingRad) * 0.3f
        val ey = sin(owner.facingRad) * 0.3f
        shapes.color = Color(0.1f, 0.1f, 0.14f, 1f)
        shapes.circle(owner.x + ex, owner.y + 1.15f + ey, 0.12f, 10)
    }

    private fun drawStructure(s: StructureEntity) {
        val colorHex = if (s.faction == Faction.CATS) 0xA855F7 else 0xF59E0B
        // Range subtle circle for Guard Toys
        if (s.kind == StructureKind.GUARD_TOY) {
            shapes.color = fromRgb(colorHex, alpha = 0.08f)
            shapes.circle(s.x, s.y, s.attackRange, 32)
        }
        shapes.color = Color(0f, 0f, 0f, 0.38f)
        shapes.circle(s.x, s.y - 0.18f, s.radius, 24)
        shapes.color = fromRgb(colorHex, alpha = 0.88f)
        shapes.circle(s.x, s.y, s.radius, 24)
        shapes.color = Color(1f, 1f, 1f, 0.35f)
        shapes.circle(s.x, s.y + 0.18f, s.radius * 0.52f, 18)

        // HP bar
        val barW = if (s.kind == StructureKind.BASE_CORE) 3.2f else 2.0f
        val barH = 0.22f
        val bx = s.x - barW * 0.5f
        val by = s.y + s.radius + 0.35f
        shapes.color = Color(0.06f, 0.06f, 0.08f, 0.85f)
        shapes.rect(bx - 0.05f, by - 0.05f, barW + 0.10f, barH + 0.10f)
        shapes.color = fromRgb(colorHex)
        shapes.rect(bx, by, barW * (s.hp / s.maxHp).coerceIn(0f, 1f), barH)
    }

    private fun drawMinion(m: MinionEntity) {
        val colorHex = if (m.faction == Faction.CATS) 0xC084FC else 0xFBBF24
        shapes.color = Color(0f, 0f, 0f, 0.32f)
        shapes.circle(m.x, m.y - 0.1f, m.radius, 14)
        shapes.color = fromRgb(colorHex)
        shapes.circle(m.x, m.y, m.radius, 14)
        // Mini HP bar
        val bw = 0.7f
        shapes.color = Color(0f, 0f, 0f, 0.7f)
        shapes.rect(m.x - bw * 0.5f, m.y + m.radius + 0.12f, bw, 0.10f)
        shapes.color = fromRgb(colorHex)
        shapes.rect(m.x - bw * 0.5f, m.y + m.radius + 0.12f, bw * (m.hp / m.maxHp).coerceIn(0f, 1f), 0.10f)
    }

    private fun drawFurniture(furn: ObstacleDef, highlighted: Boolean, pulseTime: Float) {
        val r = furn.rect
        val lift = FURNITURE_LIFT_M
        shapes.color = Color(0f, 0f, 0f, 0.40f)
        shapes.rect(r.x + 0.18f, r.y - 0.22f, r.w, r.h)
        shapes.color = fromRgb(furn.colorHex)
        shapes.rect(r.x, r.y, r.w, r.h)
        shapes.color = fromRgb(furn.topColorHex)
        shapes.rect(r.x, r.y + lift, r.w, r.h)

        if (furn.isKitchenCounter) {
            shapes.color = Color(1f, 0.8f, 0.2f, 0.28f)
            shapes.rect(r.x + 0.12f, r.y + lift + 0.12f, r.w - 0.24f, 0.14f)
        }
        if (highlighted) {
            val alpha = 0.45f + 0.35f * MathUtils.sin(pulseTime * 7f)
            shapes.color = Color(0.25f, 1f, 0.55f, alpha)
            val t = 0.14f
            shapes.rect(r.x, r.y + lift, r.w, t)
            shapes.rect(r.x, r.y + lift + r.h - t, r.w, t)
            shapes.rect(r.x, r.y + lift, t, r.h)
            shapes.rect(r.x + r.w - t, r.y + lift, t, r.h)
        }
    }

    private fun drawPet(entity: PetEntity, yLift: Float, elapsed: Float) {
        val cx = entity.x
        val cy = entity.y + yLift
        val r = entity.hero.radius

        shapes.color = Color(0f, 0f, 0f, 0.38f)
        shapes.ellipse(cx - r * 0.9f, cy - r * 0.85f, r * 1.8f, r * 0.7f, 20)

        // Owner's Favor golden aura
        if (entity.ownerFavorTimer > 0f) {
            shapes.color = Color(1f, 0.88f, 0.2f, 0.35f + 0.15f * MathUtils.sin(elapsed * 8f))
            shapes.circle(cx, cy, r + 0.35f, 24)
        }

        if (entity.attackFlashTimer > 0f) {
            val a = (entity.attackFlashTimer / 0.24f) * 0.30f
            shapes.color = Color(1f, 0.95f, 0.45f, a)
            shapes.circle(cx, cy, entity.hero.attackRange, 28)
        }

        if (entity.isPlayer) {
            shapes.color = if (entity.layer == ElevationLayer.FURNITURE) Color(0.25f, 1f, 0.6f, 0.8f) else Color(0.35f, 0.8f, 1f, 0.8f)
            shapes.circle(cx, cy, r + 0.14f, 24)
        }

        val bodyColor = when {
            entity.isReviving -> Color(0.6f, 1f, 0.75f, 0.55f)
            entity.hurtFlashTimer > 0f -> Color.WHITE
            else -> fromRgb(entity.hero.primaryColorHex)
        }
        val accentColor = fromRgb(entity.hero.accentColorHex)

        // Tail
        val backX = -cos(entity.facingRad)
        val backY = -sin(entity.facingRad)
        shapes.color = accentColor
        shapes.rectLine(cx + backX * (r * 0.55f), cy + backY * (r * 0.55f), cx + backX * (r * 1.35f), cy + backY * (r * 1.35f), r * 0.24f)

        // Body
        shapes.color = bodyColor
        shapes.circle(cx, cy, r, 24)

        // Ears
        shapes.color = accentColor
        if (entity.faction == Faction.CATS) {
            shapes.triangle(cx - r * 0.75f, cy + r * 0.35f, cx - r * 0.20f, cy + r * 0.75f, cx - r * 0.65f, cy + r * 1.18f)
            shapes.triangle(cx + r * 0.75f, cy + r * 0.35f, cx + r * 0.20f, cy + r * 0.75f, cx + r * 0.65f, cy + r * 1.18f)
        } else {
            shapes.ellipse(cx - r * 1.05f, cy - r * 0.15f, r * 0.45f, r * 0.75f, 14)
            shapes.ellipse(cx + r * 0.60f, cy - r * 0.15f, r * 0.45f, r * 0.75f, 14)
        }

        // Nose
        val fx = cos(entity.facingRad) * (r * 0.55f)
        val fy = sin(entity.facingRad) * (r * 0.55f)
        shapes.color = Color(0.1f, 0.1f, 0.12f, 1f)
        shapes.circle(cx + fx, cy + fy, r * 0.22f, 12)

        // BUSTED Time-Out Crate overlay!
        if (entity.isBusted) {
            shapes.color = Color(0.95f, 0.25f, 0.2f, 0.45f)
            shapes.rect(cx - r * 1.2f, cy - r * 1.1f, r * 2.4f, r * 2.2f)
            shapes.color = Color(0.85f, 0.85f, 0.9f, 0.85f)
            for (i in -1..1) {
                shapes.rect(cx + i * r * 0.65f - 0.06f, cy - r * 1.1f, 0.12f, r * 2.2f)
            }
        }

        // Treat Time SIT channel progress bar
        if (entity.sitProgress > 0f) {
            val sw = 1.6f
            shapes.color = Color(0f, 0f, 0f, 0.8f)
            shapes.rect(cx - sw * 0.5f, cy - r - 0.48f, sw, 0.18f)
            shapes.color = Color(1f, 0.88f, 0.2f, 1f)
            shapes.rect(cx - sw * 0.5f, cy - r - 0.48f, sw * entity.sitProgress, 0.18f)
        }

        // HP + Shield + Noise bars above pet
        val barW = 1.45f
        val barH = 0.16f
        val bx = cx - barW * 0.5f
        val by = cy + r + 0.32f
        shapes.color = Color(0.08f, 0.08f, 0.10f, 0.85f)
        shapes.rect(bx - 0.04f, by - 0.04f, barW + 0.08f, barH + 0.08f)
        val hpRatio = (entity.hp / entity.maxHp).coerceIn(0f, 1f)
        shapes.color = when {
            entity.isPlayer -> Color(0.2f, 0.92f, 0.48f, 1f)
            entity.faction == Faction.CATS -> Color(0.75f, 0.45f, 1f, 1f)
            else -> Color(0.98f, 0.55f, 0.2f, 1f)
        }
        shapes.rect(bx, by, barW * hpRatio, barH)

        if (entity.shieldHp > 0f) {
            val shRatio = (entity.shieldHp / entity.maxHp).coerceIn(0f, 1f)
            shapes.color = Color(0.35f, 0.9f, 1f, 0.85f)
            shapes.rect(bx, by + barH * 0.65f, barW * shRatio, barH * 0.35f)
        }

        // Noise meter mini-bar (shows when noise > 5%)
        if (entity.noise > 5f) {
            val ny = by - 0.14f
            shapes.color = Color(0f, 0f, 0f, 0.7f)
            shapes.rect(bx, ny, barW, 0.09f)
            shapes.color = if (entity.noise > 75f) Color(1f, 0.25f, 0.2f, 1f) else Color(1f, 0.82f, 0.2f, 1f)
            shapes.rect(bx, ny, barW * (entity.noise / 100f).coerceIn(0f, 1f), 0.09f)
        }
    }

    private fun updatePopups(deltaSec: Float) {
        val iter = popups.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.y += 1.4f * deltaSec
            p.life -= 0.85f * deltaSec
            if (p.life <= 0f) iter.remove()
        }
    }

    private fun fromRgb(hex: Int, alpha: Float = 1f): Color {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        return tmpColor.set(r, g, b, alpha)
    }

    fun dispose() {
        shapes.dispose()
        batch.dispose()
        font.dispose()
    }

    companion object {
        const val FURNITURE_LIFT_M = 0.55f
    }
}
