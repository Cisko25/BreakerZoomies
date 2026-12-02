package com.breakerzoomies.game.arena

import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.breakerzoomies.client.ArenaConfig
import com.breakerzoomies.client.BreakerZoomiesGame
import com.breakerzoomies.game.feedback.FeedbackManager
import com.breakerzoomies.shared.model.Faction

class ArenaActivity : AndroidApplication() {

    private lateinit var feedback: FeedbackManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        feedback = FeedbackManager(this)

        val faction = Faction.fromString(intent.getStringExtra(EXTRA_FACTION))
        val heroId = intent.getStringExtra(EXTRA_HERO_ID)

        val gdxConfig = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useGyroscope = false
            useImmersiveMode = true
        }

        val arenaConfig = ArenaConfig(
            initialFaction = faction,
            initialHeroId = heroId,
            onFeedback = { ev -> feedback.trigger(ev) },
            onExitRequested = { runOnUiThread { finish() } }
        )

        initialize(BreakerZoomiesGame(arenaConfig), gdxConfig)
    }

    override fun onDestroy() {
        feedback.release()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_FACTION = "faction"
        private const val EXTRA_HERO_ID = "hero_id"

        fun createIntent(context: Context, faction: Faction, heroId: String): Intent =
            Intent(context, ArenaActivity::class.java).apply {
                putExtra(EXTRA_FACTION, faction.name)
                putExtra(EXTRA_HERO_ID, heroId)
            }
    }
}
