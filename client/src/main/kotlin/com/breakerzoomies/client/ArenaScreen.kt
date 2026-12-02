package com.breakerzoomies.client

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.breakerzoomies.client.hud.ArenaHud
import com.breakerzoomies.client.render.LayeredHouseRenderer
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.sim.Simulation

class ArenaScreen(
    private val config: ArenaConfig
) : ScreenAdapter() {

    private val camera = OrthographicCamera()
    // Fold-5-friendly viewport: extends cleanly between 23:9 cover and 6:5 inner screen without distortion
    private val viewport = ExtendViewport(18f, 10.125f, 24f, 14f, camera)

    private val host = LocalMatchHost(config.initialFaction, config.initialHeroId)
    private val renderer = LayeredHouseRenderer()
    private val hud = ArenaHud(
        onSwitchFaction = {
            val next = if (host.player.faction == Faction.CATS) Faction.DOGS else Faction.CATS
            host.switchSandboxHero(next, null)
        },
        onExit = config.onExitRequested
    )

    override fun show() {
        Gdx.input.inputProcessor = hud
        camera.position.set(host.player.x, host.player.y, 0f)
        camera.update()
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, false)
        hud.resize(width, height)
    }

    override fun render(delta: Float) {
        val events = host.update(
            deltaSec = delta,
            moveX = hud.pollMoveX(),
            moveY = hud.pollMoveY(),
            attackPressed = hud.consumeAttack(),
            jumpPressed = hud.consumeJump()
        )
        if (events.isNotEmpty()) {
            renderer.addEvents(events)
            events.forEach { config.onFeedback(it.type) }
        }

        // Smooth camera follow clamped inside House bounds
        val map = host.simulation.map
        val halfW = viewport.worldWidth * 0.5f
        val halfH = viewport.worldHeight * 0.5f
        val targetX = if (map.width > viewport.worldWidth) {
            host.player.x.coerceIn(halfW, map.width - halfW)
        } else map.width * 0.5f
        val targetY = if (map.height > viewport.worldHeight) {
            host.player.y.coerceIn(halfH, map.height - halfH)
        } else map.height * 0.5f

        val lerp = (delta * 8f).coerceAtMost(1f)
        camera.position.x = MathUtils.lerp(camera.position.x, targetX, lerp)
        camera.position.y = MathUtils.lerp(camera.position.y, targetY, lerp)
        camera.update()

        Gdx.gl.glClearColor(0.08f, 0.08f, 0.11f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        viewport.apply()
        renderer.render(camera, map, host.simulation.world, host.player, delta)

        val nearFurn = host.player.hero.canClimbFurniture &&
            map.findNearestFurniture(host.player.x, host.player.y, Simulation.JUMP_REACH_METERS) != null
        hud.render(host.player, nearFurn)
    }

    override fun dispose() {
        renderer.dispose()
        hud.dispose()
    }
}
