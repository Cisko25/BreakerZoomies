package com.breakerzoomies.server

import com.breakerzoomies.shared.map.HouseMap
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerSmokeTest {
    @Test
    fun serverCanLoadSharedHouseMap() {
        val map = HouseMap.defaultHouse()
        assertTrue(map.furniture.isNotEmpty())
        assertTrue(map.rooms.size >= 6)
    }
}
