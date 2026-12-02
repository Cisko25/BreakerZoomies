package com.breakerzoomies.server

import com.breakerzoomies.shared.sim.Simulation

fun main() {
    val sim = Simulation()
    println("Breaker Zoomies server stub ready (M3 will add Ktor WebSockets, matchmaker & FirebaseAdminRest).")
    println("Loaded map: ${sim.map.width}m x ${sim.map.height}m, ${sim.map.rooms.size} rooms, ${sim.map.furniture.size} climbable furniture pieces.")
}
