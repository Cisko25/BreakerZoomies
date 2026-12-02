package com.breakerzoomies.client.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.map.ObstacleDef
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.Faction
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
 * 2D top-down 3/4 renderer for The House with distinct FLOOR and FURNITURE elevation layers.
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
                SimEventType.HIT -> Color(1f, 0.35f, 0.3f, 1f)
                SimEventType.LAYER_JUMP_UP -> Color(0.35f, 0.95f, 0.55f, 1f)
                SimEventType.LAYER_JUMP_DOWN -> Color(0.65f, 0.85f, 1f, 1f)
                SimEventType.LAYER_BLOCKED, SimEventType.OUT_OF_RANGE_LAYER -> Color(1f, 0.82f, 0.25f, 1f)
            }
            if (ev.label.isNotEmpty()) {
                popups.add(FloatingPopup(ev.label, ev.x, ev.y + 0.8f, color))
            }
        }
    }

    fun render(camera: OrthographicCamera, map: HouseMap, world: WorldState, player: PetEntity, deltaSec: Float) {
        updatePopups(deltaSec)

        shapes.projectionMatrix = camera.combined
        batch.projectionMatrix = camera.combined

        // 1. Rooms & floor tiles
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (room in map.rooms) {
            shapes.color = fromRgb(room.floorColorHex)
            shapes.rect(room.rect.x, room.rect.y, room.rect.w, room.rect.h)

            // Subtle 2m grid tile accents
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

        // Base cores: Cat Tree (left) & Dog House (right)
        drawBaseMarker(map.catCoreX, map.catCoreY, 0xA855F7)
        drawBaseMarker(map.dogCoreX, map.dogCoreY, 0xF59E0B)

        // 2. Walls (beveled)
        for (wall in map.walls) {
            shapes.color = Color(0f, 0f, 0f, 0.35f)
            shapes.rect(wall.rect.x + 0.12f, wall.rect.y - 0.18f, wall.rect.w, wall.rect.h)
            shapes.color = fromRgb(wall.colorHex)
            shapes.rect(wall.rect.x, wall.rect.y, wall.rect.w, wall.rect.h)
            shapes.color = Color(0.8f, 0.84f, 0.9f, 0.25f)
            shapes.rect(wall.rect.x, wall.rect.top - 0.16f, wall.rect.w, 0.16f)
        }

        // 3. FLOOR-layer pets
        for (entity in world.entities.values) {
            if (entity.layer == ElevationLayer.FLOOR) {
                drawPet(entity, yLift = 0f)
            }
        }

        // 4. FURNITURE layer (elevated with drop shadow & vertical front face)
        val highlightFurn = if (player.hero.canClimbFurniture && player.layer == ElevationLayer.FLOOR) {
            map.findNearestFurniture(player.x, player.y, Simulation.JUMP_REACH_METERS)
        } else null

        for (furn in map.furniture) {
            drawFurniture(furn, highlighted = (furn.id == highlightFurn?.id), pulseTime = world.elapsedSec)
        }

        // 5. FURNITURE-layer pets (drawn ABOVE furniture with visual height lift!)
        for (entity in world.entities.values) {
            if (entity.layer == ElevationLayer.FURNITURE) {
                drawPet(entity, yLift = FURNITURE_LIFT_M)
            }
        }
        shapes.end()

        // 6. Labels & floating popups
        batch.begin()
        font.color = Color(1f, 1f, 1f, 0.38f)
        for (room in map.rooms) {
            font.draw(batch, room.name.uppercase(), room.rect.x + 0.6f, room.rect.top - 0.5f)
        }
        font.color = Color(1f, 1f, 1f, 0.65f)
        for (furn in map.furniture) {
            font.draw(batch, furn.label, furn.rect.x + 0.25f, furn.rect.y + furn.rect.h + FURNITURE_LIFT_M - 0.2f)
        }

        // Entity names
        for (entity in world.entities.values) {
            val lift = if (entity.layer == ElevationLayer.FURNITURE) FURNITURE_LIFT_M else 0f
            font.color = if (entity.isPlayer) Color(0.45f, 1f, 0.65f, 1f) else Color.WHITE
            font.draw(batch, entity.displayName, entity.x - 1.1f, entity.y + lift + entity.hero.radius + 0.85f)
        }

        // Floating popups
        for (p in popups) {
            font.setColor(p.color.r, p.color.g, p.color.b, p.life.coerceIn(0f, 1f))
            font.draw(batch, p.text, p.x - 0.8f, p.y)
        }
        batch.end()
    }

    private fun drawBaseMarker(cx: Float, cy: Float, colorHex: Int) {
        shapes.color = Color(0f, 0f, 0f, 0.35f)
        shapes.circle(cx, cy - 0.15f, 1.8f, 28)
        shapes.color = fromRgb(colorHex, alpha = 0.32f)
        shapes.circle(cx, cy, 1.75f, 28)
        shapes.color = fromRgb(colorHex, alpha = 0.85f)
        shapes.circle(cx, cy, 0.85f, 24)
    }

    private fun drawFurniture(furn: ObstacleDef, highlighted: Boolean, pulseTime: Float) {
        val r = furn.rect
        val lift = FURNITURE_LIFT_M

        // Drop shadow on floor
        shapes.color = Color(0f, 0f, 0f, 0.40f)
        shapes.rect(r.x + 0.18f, r.y - 0.22f, r.w, r.h)

        // Front vertical face (shows furniture thickness/height)
        shapes.color = fromRgb(furn.colorHex)
        shapes.rect(r.x, r.y, r.w, r.h)

        // Elevated top surface
        shapes.color = fromRgb(furn.topColorHex)
        shapes.rect(r.x, r.y + lift, r.w, r.h)

        // Subtle kitchen-counter warning stripe (Owner busts cats faster on counters in M2)
        if (furn.isKitchenCounter) {
            shapes.color = Color(1f, 0.8f, 0.2f, 0.28f)
            shapes.rect(r.x + 0.12f, r.y + lift + 0.12f, r.w - 0.24f, 0.14f)
        }

        // Jumpable highlight rim when a Cat is within reach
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

    private fun drawPet(entity: PetEntity, yLift: Float) {
        val cx = entity.x
        val cy = entity.y + yLift
        val r = entity.hero.radius

        // Soft blob shadow
        shapes.color = Color(0f, 0f, 0f, 0.38f)
        shapes.ellipse(cx - r * 0.9f, cy - r * 0.85f, r * 1.8f, r * 0.7f, 20)

        // Attack range flash ring
        if (entity.attackFlashTimer > 0f) {
            val a = (entity.attackFlashTimer / 0.18f) * 0.35f
            shapes.color = Color(1f, 0.95f, 0.45f, a)
            shapes.circle(cx, cy, entity.hero.attackRange, 32)
        }

        // Player selection ring
        if (entity.isPlayer) {
            shapes.color = if (entity.layer == ElevationLayer.FURNITURE) {
                Color(0.25f, 1f, 0.6f, 0.75f)
            } else {
                Color(0.35f, 0.8f, 1f, 0.75f)
            }
            shapes.circle(cx, cy, r + 0.14f, 24)
        }

        // Body color (flash white when hurt)
        val bodyColor = if (entity.hurtFlashTimer > 0f) Color.WHITE else fromRgb(entity.hero.primaryColorHex)
        val accentColor = fromRgb(entity.hero.accentColorHex)

        // Tail behind facing direction
        val backX = -cos(entity.facingRad)
        val backY = -sin(entity.facingRad)
        shapes.color = accentColor
        shapes.rectLine(
            cx + backX * (r * 0.55f),
            cy + backY * (r * 0.55f),
            cx + backX * (r * 1.35f),
            cy + backY * (r * 1.35f),
            r * 0.24f
        )

        // Main circular body
        shapes.color = bodyColor
        shapes.circle(cx, cy, r, 24)

        // Distinct ears: pointy triangles for Cats, floppy rounded ears for Dogs
        if (entity.faction == Faction.CATS) {
            shapes.color = accentColor
            // Left pointy ear
            shapes.triangle(
                cx - r * 0.75f, cy + r * 0.35f,
                cx - r * 0.20f, cy + r * 0.75f,
                cx - r * 0.65f, cy + r * 1.18f
            )
            // Right pointy ear
            shapes.triangle(
                cx + r * 0.75f, cy + r * 0.35f,
                cx + r * 0.20f, cy + r * 0.75f,
                cx + r * 0.65f, cy + r * 1.18f
            )
        } else {
            shapes.color = accentColor
            // Floppy dog ears
            shapes.ellipse(cx - r * 1.05f, cy - r * 0.15f, r * 0.45f, r * 0.75f, 14)
            shapes.ellipse(cx + r * 0.60f, cy - r * 0.15f, r * 0.45f, r * 0.75f, 14)
        }

        // Facing dot (nose/eyes)
        val fx = cos(entity.facingRad) * (r * 0.55f)
        val fy = sin(entity.facingRad) * (r * 0.55f)
        shapes.color = Color(0.1f, 0.1f, 0.12f, 1f)
        shapes.circle(cx + fx, cy + fy, r * 0.22f, 12)

        // HP bar above pet
        val barW = 1.4f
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
    }

    private fun updatePopups(deltaSec: Float) {
        val iter = popups.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.y += 1.4f * deltaSec
            p.life -= 0.9f * deltaSec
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
