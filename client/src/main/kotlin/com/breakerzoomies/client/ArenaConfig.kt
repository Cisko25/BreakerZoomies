package com.breakerzoomies.client

import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.sim.SimEventType

data class ArenaConfig(
    val initialFaction: Faction = Faction.CATS,
    val initialHeroId: String? = null,
    val onFeedback: (SimEventType) -> Unit = {},
    val onExitRequested: () -> Unit = {}
)
