package com.breakerzoomies.client.hud

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.model.OwnerState
import com.breakerzoomies.shared.sim.PetEntity
import com.breakerzoomies.shared.sim.Simulation
import com.breakerzoomies.shared.sim.WorldState
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Physical dp-scaled HUD for Fold 5 Cover (23:9) & Inner (6:5).
 * Floating joystick + MLBB skill arc (ATK, S1, S2, ULT) + JUMP + hold-to-SIT + Scoreboard & Victory overlay.
 */
class ArenaHud(
    private val onSwitchFaction: () -> Unit,
    private val onPlayAgain: () -> Unit,
    private val onExit: () -> Unit
) : InputAdapter() {

    private val viewport = ScreenViewport()
    private val shapes = ShapeRenderer()
    private val batch = SpriteBatch()
    private val font = BitmapFont()

    private var screenW = 1280f
    private var screenH = 720f
    private var dp = 1f

    // Floating joystick
    private var joyPointer = -1
    private val joyOrigin = Vector2()
    private val joyKnob = Vector2()
    private var joyMaxRadius = 56f
    private var touchMoveX = 0f
    private var touchMoveY = 0f

    // Holdable SIT pointer
    private var sitPointer = -1

    // Right-hand combat cluster
    private val atkCenter = Vector2()
    private var atkRadius = 42f
    private val skillCenters = Array(3) { Vector2() }
    private var skillRadius = 29f
    private val jumpCenter = Vector2()
    private var jumpRadius = 27f
    private val sitCenter = Vector2()
    private var sitRadius = 27f

    // Top-right & end-screen rects
    private val switchRect = floatArrayOf(0f, 0f, 0f, 0f)
    private val exitRect = floatArrayOf(0f, 0f, 0f, 0f)
    private val playAgainRect = floatArrayOf(0f, 0f, 0f, 0f)
    private var isMatchOver = false

    // Latched one-shot actions
    private var pendingAttack = false
    private var pendingJump = false
    private var pendingSkill = -1

    fun resize(width: Int, height: Int) {
        screenW = width.toFloat().coerceAtLeast(1f)
        screenH = height.toFloat().coerceAtLeast(1f)
        dp = Gdx.graphics.density.coerceIn(1.0f, 3.2f)
        viewport.update(width, height, true)

        val safePad = 24f * dp
        joyMaxRadius = 54f * dp
        joyOrigin.set(safePad + joyMaxRadius + 16f * dp, safePad + joyMaxRadius + 8f * dp)
        if (joyPointer == -1) joyKnob.set(joyOrigin)

        // Attack button bottom-right
        atkRadius = 40f * dp
        atkCenter.set(screenW - safePad - atkRadius - 10f * dp, safePad + atkRadius + 8f * dp)

        // MLBB-style skill arc around Attack: S1 (left), S2 (diag-up-left), ULT (above)
        skillRadius = 28f * dp
        val arcDist = atkRadius + skillRadius + 14f * dp
        skillCenters[0].set(atkCenter.x - arcDist * 0.98f, atkCenter.y + arcDist * 0.08f)
        skillCenters[1].set(atkCenter.x - arcDist * 0.72f, atkCenter.y + arcDist * 0.72f)
        skillCenters[2].set(atkCenter.x - arcDist * 0.06f, atkCenter.y + arcDist * 0.98f)

        // Utility buttons (JUMP & SIT) tucked cleanly to the left of the arc
        jumpRadius = 25f * dp
        jumpCenter.set(skillCenters[0].x - skillRadius - jumpRadius - 12f * dp, safePad + jumpRadius + 12f * dp)

        sitRadius = 25f * dp
        sitCenter.set(jumpCenter.x, jumpCenter.y + jumpRadius * 2f + 12f * dp)

        // Top-right controls
        val btnH = 30f * dp
        exitRect[0] = screenW - safePad - 68f * dp
        exitRect[1] = screenH - safePad - btnH
        exitRect[2] = 68f * dp
        exitRect[3] = btnH

        switchRect[0] = exitRect[0] - 96f * dp - 8f * dp
        switchRect[1] = exitRect[1]
        switchRect[2] = 96f * dp
        switchRect[3] = btnH

        // Match-over Play Again button
        val pw = 180f * dp
        val ph = 46f * dp
        playAgainRect[0] = (screenW - pw) * 0.5f
        playAgainRect[1] = screenH * 0.32f
        playAgainRect[2] = pw
        playAgainRect[3] = ph

        font.data.setScale(0.95f * dp)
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

    fun pollSitHeld(): Boolean =
        sitPointer != -1 || Gdx.input.isKeyPressed(Input.Keys.C)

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

    fun consumeSkill(): Int {
        val kb = when {
            Gdx.input.isKeyJustPressed(Input.Keys.Q) || Gdx.input.isKeyJustPressed(Input.Keys.NUM_1) -> 0
            Gdx.input.isKeyJustPressed(Input.Keys.F) || Gdx.input.isKeyJustPressed(Input.Keys.NUM_2) -> 1
            Gdx.input.isKeyJustPressed(Input.Keys.R) || Gdx.input.isKeyJustPressed(Input.Keys.NUM_3) -> 2
            else -> -1
        }
        val out = if (pendingSkill >= 0) pendingSkill else kb
        pendingSkill = -1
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

        if (isMatchOver && inRect(x, y, playAgainRect)) {
            onPlayAgain()
            return true
        }
        if (inRect(x, y, exitRect)) {
            onExit()
            return true
        }
        if (inRect(x, y, switchRect)) {
            onSwitchFaction()
            return true
        }

        // Action cluster
        if (hypot(x - atkCenter.x, y - atkCenter.y) <= atkRadius * 1.2f) {
            pendingAttack = true
            return true
        }
        for (i in 0..2) {
            if (hypot(x - skillCenters[i].x, y - skillCenters[i].y) <= skillRadius * 1.2f) {
                pendingSkill = i
                return true
            }
        }
        if (hypot(x - jumpCenter.x, y - jumpCenter.y) <= jumpRadius * 1.25f) {
            pendingJump = true
            return true
        }
        if (hypot(x - sitCenter.x, y - sitCenter.y) <= sitRadius * 1.25f) {
            sitPointer = pointer
            return true
        }

        // Left half floating joystick
        if (x < screenW * 0.48f && joyPointer == -1) {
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
        if (pointer == sitPointer) {
            sitPointer = -1
            return true
        }
        return false
    }

    fun render(world: WorldState, player: PetEntity, nearFurniture: Boolean) {
        isMatchOver = world.winner != null

        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

        viewport.apply()
        shapes.projectionMatrix = viewport.camera.combined
        batch.projectionMatrix = viewport.camera.combined

        val owner = world.owner
        val treatActive = owner?.state == OwnerState.TREAT_TIME
        val canSitNow = treatActive && owner != null &&
            hypot(player.x - owner.x, player.y - owner.y) <= Simulation.TREAT_SIT_RADIUS_M

        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Joystick
        shapes.color = Color(1f, 1f, 1f, if (joyPointer != -1) 0.22f else 0.14f)
        shapes.circle(joyOrigin.x, joyOrigin.y, joyMaxRadius, 32)
        shapes.color = Color(1f, 1f, 1f, if (joyPointer != -1) 0.65f else 0.35f)
        shapes.circle(joyKnob.x, joyKnob.y, joyMaxRadius * 0.42f, 24)

        // Attack button
        shapes.color = Color(0.95f, 0.32f, 0.26f, 0.88f)
        shapes.circle(atkCenter.x, atkCenter.y, atkRadius, 32)

        // 3 Skill buttons
        for (i in 0..2) {
            val cd = player.skillCooldowns[i]
            val ready = cd <= 0f
            shapes.color = when {
                !ready -> Color(0.22f, 0.24f, 0.30f, 0.78f)
                i == 2 -> Color(0.95f, 0.65f, 0.12f, 0.92f) // Ultimate gold
                player.faction == Faction.CATS -> Color(0.62f, 0.32f, 0.92f, 0.90f)
                else -> Color(0.20f, 0.62f, 0.95f, 0.90f)
            }
            shapes.circle(skillCenters[i].x, skillCenters[i].y, skillRadius, 28)
        }

        // JUMP button
        shapes.color = when {
            !player.hero.canClimbFurniture -> Color(0.30f, 0.30f, 0.36f, 0.50f)
            player.layer == ElevationLayer.FURNITURE -> Color(0.25f, 0.72f, 1f, 0.90f)
            nearFurniture -> Color(0.18f, 0.88f, 0.48f, 0.95f)
            else -> Color(0.24f, 0.50f, 0.36f, 0.65f)
        }
        shapes.circle(jumpCenter.x, jumpCenter.y, jumpRadius, 24)

        // SIT button (glows bright gold during Treat Time!)
        shapes.color = when {
            canSitNow -> Color(1f, 0.84f, 0.12f, 0.96f)
            treatActive -> Color(0.92f, 0.68f, 0.16f, 0.82f)
            else -> Color(0.28f, 0.32f, 0.38f, 0.55f)
        }
        shapes.circle(sitCenter.x, sitCenter.y, sitRadius, 24)

        // Top-left stat pill
        val pad = 14f * dp
        shapes.color = Color(0.06f, 0.07f, 0.10f, 0.80f)
        shapes.rect(pad, screenH - pad - 52f * dp, 240f * dp, 52f * dp)

        // Top-center Scoreboard pill
        val sbW = 210f * dp
        val sbH = 34f * dp
        shapes.color = Color(0.06f, 0.07f, 0.10f, 0.84f)
        shapes.rect((screenW - sbW) * 0.5f, screenH - pad - sbH, sbW, sbH)

        // Alert banner below scoreboard
        if (world.bannerTimer > 0f && world.bannerText.isNotEmpty() && !isMatchOver) {
            val bw = 360f * dp
            val bh = 28f * dp
            shapes.color = Color(0.10f, 0.10f, 0.16f, 0.86f)
            shapes.rect((screenW - bw) * 0.5f, screenH - pad - sbH - bh - 6f * dp, bw, bh)
        }

        // Top-right Switch & Exit
        shapes.color = if (player.faction == Faction.CATS) Color(0.55f, 0.28f, 0.85f, 0.85f) else Color(0.85f, 0.48f, 0.12f, 0.85f)
        shapes.rect(switchRect[0], switchRect[1], switchRect[2], switchRect[3])
        shapes.color = Color(0.20f, 0.22f, 0.28f, 0.88f)
        shapes.rect(exitRect[0], exitRect[1], exitRect[2], exitRect[3])

        // Victory / Defeat modal overlay
        if (isMatchOver) {
            shapes.color = Color(0.03f, 0.04f, 0.07f, 0.82f)
            shapes.rect(0f, 0f, screenW, screenH)
            shapes.color = Color(0.18f, 0.78f, 0.42f, 0.95f)
            shapes.rect(playAgainRect[0], playAgainRect[1], playAgainRect[2], playAgainRect[3])
        }
        shapes.end()

        batch.begin()
        // Top-left stats
        val fps = Gdx.graphics.framesPerSecond
        font.color = Color.WHITE
        font.draw(
            batch,
            "Lv${player.level} ${player.hero.name} | Kibble:${player.kibble} | ${fps}fps",
            pad + 8f * dp,
            screenH - pad - 10f * dp
        )
        font.color = if (player.noise >= 70f) Color(1f, 0.35f, 0.3f, 1f) else Color(0.75f, 0.9f, 1f, 1f)
        val packNote = if (player.faction == Faction.DOGS && player.packStacks > 0) " Pack+${player.packStacks}" else ""
        font.draw(
            batch,
            "Noise:${player.noise.toInt()}% | K/D:${player.kills}/${player.deaths}$packNote",
            pad + 8f * dp,
            screenH - pad - 31f * dp
        )

        // Top-center Scoreboard
        val mins = (world.elapsedSec / 60f).toInt()
        val secs = (world.elapsedSec % 60f).toInt()
        val clock = "%02d:%02d".format(mins, secs)
        font.color = Color(0.85f, 0.7f, 1f, 1f)
        font.draw(batch, "CATS ${world.catsKills}", (screenW - sbW) * 0.5f + 12f * dp, screenH - pad - 11f * dp)
        font.color = Color.WHITE
        font.draw(batch, clock, screenW * 0.5f - 18f * dp, screenH - pad - 11f * dp)
        font.color = Color(1f, 0.78f, 0.35f, 1f)
        font.draw(batch, "${world.dogsKills} DOGS", (screenW + sbW) * 0.5f - 64f * dp, screenH - pad - 11f * dp)

        // Banner text
        if (world.bannerTimer > 0f && world.bannerText.isNotEmpty() && !isMatchOver) {
            font.color = Color(1f, 0.9f, 0.3f, 1f)
            font.draw(batch, world.bannerText, (screenW - 330f * dp) * 0.5f, screenH - pad - sbH - 13f * dp)
        }

        // Button labels
        font.color = Color.WHITE
        font.draw(batch, "ATK", atkCenter.x - 14f * dp, atkCenter.y + 5f * dp)
        for (i in 0..2) {
            val cd = player.skillCooldowns[i]
            val label = if (cd > 0f) "${ceil(cd).toInt()}s" else (player.hero.skills.getOrNull(i)?.shortLabel ?: "S${i + 1}")
            font.draw(batch, label, skillCenters[i].x - 11f * dp, skillCenters[i].y + 5f * dp)
        }
        val jumpLabel = when {
            !player.hero.canClimbFurniture -> "LOCK"
            player.layer == ElevationLayer.FURNITURE -> "DOWN"
            else -> "JUMP"
        }
        font.draw(batch, jumpLabel, jumpCenter.x - 16f * dp, jumpCenter.y + 5f * dp)
        font.draw(batch, "SIT", sitCenter.x - 11f * dp, sitCenter.y + 5f * dp)

        val switchLabel = if (player.faction == Faction.CATS) "Play Dog" else "Play Cat"
        font.draw(batch, switchLabel, switchRect[0] + 12f * dp, switchRect[1] + 20f * dp)
        font.draw(batch, "EXIT", exitRect[0] + 16f * dp, exitRect[1] + 20f * dp)

        // Respawn countdown banner
        if (player.respawnTimer > 0f && !isMatchOver) {
            font.color = Color(1f, 0.45f, 0.4f, 1f)
            font.draw(batch, "RESPAWNING IN ${ceil(player.respawnTimer).toInt()}s...", screenW * 0.5f - 78f * dp, screenH * 0.55f)
        }

        // Victory / Defeat modal text
        if (isMatchOver) {
            val won = world.winner == player.faction
            font.color = if (won) Color(0.35f, 1f, 0.55f, 1f) else Color(1f, 0.35f, 0.35f, 1f)
            font.draw(batch, if (won) "VICTORY!" else "DEFEAT!", screenW * 0.5f - 45f * dp, screenH * 0.65f)
            font.color = Color.WHITE
            font.draw(
                batch,
                "K/D: ${player.kills}/${player.deaths}  |  BUSTED: ${player.bustedCount}x  |  Kibble: ${player.kibble}",
                screenW * 0.5f - 140f * dp,
                screenH * 0.54f
            )
            font.draw(batch, "PLAY AGAIN", playAgainRect[0] + 45f * dp, playAgainRect[1] + 29f * dp)
        }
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
