package com.breakerzoomies.client

import com.badlogic.gdx.Game

class BreakerZoomiesGame(
    private val config: ArenaConfig = ArenaConfig()
) : Game() {

    override fun create() {
        setScreen(ArenaScreen(config))
    }

    override fun dispose() {
        screen?.dispose()
        super.dispose()
    }
}
