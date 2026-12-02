package com.breakerzoomies.client.hud

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.sim.PetEntity
import kotlin.math.hypot

/**
 * Physical dp-scaled HUD so controls have the same thumb size on Fold 5 Cover (23:9) & Inner (6:5).
 * Supports multi-touch (floating left joystick + right Attack & Jump buttons) and desktop keyboard.
 */
class ArenaHud(
    private val onSwitchFaction: () -> Unit,
    private val onExit: () -> Unit
) : InputAdapter() {

    private val viewport = ScreenViewport()
    private val shapes = ShapeRenderer()
    private val batch = SpriteBatch()
    private val font = BitmapFont()

    private var screenW = 1280f
    private var screenH = 720f
    private var dp = 1f

    // Floating joystick state
    private var joyPointer = -1
    private val joyOrigin = Vector2()
    private val joyKnob = Vector2()
    private var joyMaxRadius = 64f
    private var touchMoveX = 0f
    private var touchMoveY = 0f

    // Button centers & radii (recomputed on resize in physical dp)
    private val atkCenter = Vector2()
    private var atkRadius = 46f
    private val jumpCenter = Vector2()
    private var jumpRadius = 36f
    private val switchRect = floatArrayOf(0f, 0f, 0f, 0f)
    private val exitRect = floatArrayOf(0f, 0f, 0f, 0f)

    // Latched one-shot actions
    private var pendingAttack = false
    private var pendingJump = false

    fun resize(width: Int, height: Int) {
        screenW = width.toFloat().coerceAtLeast(1f)
        screenH = height.toFloat().coerceAtLeast(1f)
        // Use physical density on Android; clamp to sensible range on desktop
        dp = Gdx.graphics.density.coerceIn(1.0f, 3.2f)
        viewport.update(width, height, true)

        val safePad = 26f * dp
        joyMaxRadius = 56f * dp
        joyOrigin.set(safePad + joyMaxRadius + 16f * dp, safePad + joyMaxRadius + 8f * dp)
        if (joyPointer == -1) joyKnob.set(joyOrigin)

        atkRadius = 44f * dp
        atkCenter.set(screenW - safePad - atkRadius - 10f * dp, safePad + atkRadius + 8f * dp)

        jumpRadius = 34f * dp
        jumpCenter.set(atkCenter.x - atkRadius - jumpRadius - 14f * dp, safePad + jumpRadius + 18f * dp)

        val btnW = 112f * dp
        val btnH = 34f * dp
        exitRect[0] = screenW - safePad - 76f * dp
        exitRect[1] = screenH - safePad - btnH
        exitRect[2] = 76f * dp
        exitRect[3] = btnH

        switchRect[0] = exitRect[0] - btnW - 10f * dp
        switchRect[1] = exitRect[1]
        switchRect[2] = btnW
        switchRect[3] = btnH

        font.data.setScale(1.05f * dp)
    }

    fun pollMoveX(): Float {
        var kx = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) kx -= 1f
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) kx += 1f
        return if (kx != 0f) kx else touchMoveX
    }

    fun pollMoveY(): Float {
        var ky = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) ky -= 1f
        if (Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP)) ky += 1f
        return if (ky != 0f) ky else touchMoveY
    }

    fun consumeAttack(): Boolean {
        val kb = Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || Gdx.input.isKeyJustPressed(Input.Keys.J)
        val out = pendingAttack || kb
        pendingAttack = false
        return out
    }

    fun consumeJump(): Boolean {
        val kb = Gdx.input.isKeyJustPressed(Input.Keys.E) || Gdx.input.isKeyJustPressed(Input.Keys.SHIFT_LEFT)
        val out = pendingJump || kb
        pendingJump = false
        return out
    }

    override fun keyDown(keycode: Int): Boolean {
        if (keycode == Input.Keys.TAB) {
            onSwitchFaction()
            return true
        }
        if (keycode == Input.Keys.ESCAPE) {
            onExit()
            return true
        }
        return false
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        val x = screenX.toFloat()
        val y = screenH - screenY.toFloat()

        // Top-right HUD buttons
        if (inRect(x, y, exitRect)) {
            onExit()
            return true
        }
        if (inRect(x, y, switchRect)) {
            onSwitchFaction()
            return true
        }

        // Right-side action buttons
        if (hypot(x - atkCenter.x, y - atkCenter.y) <= atkRadius * 1.25f) {
            pendingAttack = true
            return true
        }
        if (hypot(x - jumpCenter.x, y - jumpCenter.y) <= jumpRadius * 1.25f) {
            pendingJump = true
            return true
        }

        // Left half of screen = floating joystick
        if (x < screenW * 0.5f && joyPointer == -1) {
            joyPointer = pointer
            joyOrigin.set(x, y)
            joyKnob.set(x, y)
            touchMoveX = 0f
            touchMoveY = 0f
            return true
        }
        return false
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (pointer != joyPointer) return false
        val x = screenX.toFloat()
        val y = screenH - screenY.toFloat()
        val dx = x - joyOrigin.x
        val dy = y - joyOrigin.y
        val dist = hypot(dx, dy)
        if (dist > joyMaxRadius) {
            val scale = joyMaxRadius / dist
            joyKnob.set(joyOrigin.x + dx * scale, joyOrigin.y + dy * scale)
            touchMoveX = dx / dist
            touchMoveY = dy / dist
        } else {
            joyKnob.set(x, y)
            touchMoveX = dx / joyMaxRadius
            touchMoveY = dy / joyMaxRadius
        }
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == joyPointer) {
            joyPointer = -1
            touchMoveX = 0f
            touchMoveY = 0f
            joyKnob.set(joyOrigin)
            return true
        }
        return false
    }

    fun render(player: PetEntity, nearFurniture: Boolean) {
        viewport.apply()
        shapes.projectionMatrix = viewport.camera.combined
        batch.projectionMatrix = viewport.camera.combined

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Floating joystick base + knob
        shapes.color = Color(1f, 1f, 1f, if (joyPointer != -1) 0.22f else 0.14f)
        shapes.circle(joyOrigin.x, joyOrigin.y, joyMaxRadius, 32)
        shapes.color = Color(1f, 1f, 1f, if (joyPointer != -1) 0.65f else 0.35f)
        shapes.circle(joyKnob.x, joyKnob.y, joyMaxRadius * 0.42f, 24)

        // Attack button
        shapes.color = Color(0.95f, 0.32f, 0.26f, 0.85f)
        shapes.circle(atkCenter.x, atkCenter.y, atkRadius, 32)

        // Jump / Climb button (green if cat can jump, greyed if dog)
        shapes.color = when {
            !player.hero.canClimbFurniture -> Color(0.35f, 0.35f, 0.40f, 0.55f)
            player.layer == ElevationLayer.FURNITURE -> Color(0.25f, 0.72f, 1f, 0.90f)
            nearFurniture -> Color(0.18f, 0.88f, 0.48f, 0.95f)
            else -> Color(0.25f, 0.55f, 0.38f, 0.65f)
        }
        shapes.circle(jumpCenter.x, jumpCenter.y, jumpRadius, 28)

        // Top-left debug pill
        val pad = 16f * dp
        shapes.color = Color(0.06f, 0.07f, 0.10f, 0.78f)
        shapes.rect(pad, screenH - pad - 56f * dp, 300f * dp, 56f * dp)

        // Top-right Switch Faction & Exit buttons
        shapes.color = if (player.faction == Faction.CATS) Color(0.55f, 0.28f, 0.85f, 0.85f) else Color(0.85f, 0.48f, 0.12f, 0.85f)
        shapes.rect(switchRect[0], switchRect[1], switchRect[2], switchRect[3])
        shapes.color = Color(0.20f, 0.22f, 0.28f, 0.88f)
        shapes.rect(exitRect[0], exitRect[1], exitRect[2], exitRect[3])
        shapes.end()

        batch.begin()
        font.color = Color.WHITE
        val fps = Gdx.graphics.framesPerSecond
        val layerText = if (player.layer == ElevationLayer.FURNITURE) "FURNITURE (HIGH)" else "FLOOR"
        font.draw(
            batch,
            "${player.hero.name} (${player.faction.displayName})  |  $fps FPS",
            pad + 10f * dp,
            screenH - pad - 12f * dp
        )
        font.color = if (player.layer == ElevationLayer.FURNITURE) Color(0.35f, 1f, 0.65f, 1f) else Color(0.8f, 0.85f, 0.95f, 1f)
        font.draw(
            batch,
            "Layer: $layerText  |  ${screenW.toInt()}x${screenH.toInt()}",
            pad + 10f * dp,
            screenH - pad - 34f * dp
        )

        font.color = Color.WHITE
        font.draw(batch, "ATK", atkCenter.x - 16f * dp, atkCenter.y + 6f * dp)
        val jumpLabel = when {
            !player.hero.canClimbFurniture -> "LOCK"
            player.layer == ElevationLayer.FURNITURE -> "DOWN"
            else -> "JUMP"
        }
        font.draw(batch, jumpLabel, jumpCenter.x - 18f * dp, jumpCenter.y + 6f * dp)

        val switchLabel = if (player.faction == Faction.CATS) "Try Dog" else "Try Cat"
        font.draw(batch, switchLabel, switchRect[0] + 18f * dp, switchRect[1] + 22f * dp)
        font.draw(batch, "EXIT", exitRect[0] + 18f * dp, exitRect[1] + 22f * dp)
        batch.end()
    }

    private fun inRect(x: Float, y: Float, r: FloatArray): Boolean =
        x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3]

    fun dispose() {
        shapes.dispose()
        batch.dispose()
        font.dispose()
    }
}
