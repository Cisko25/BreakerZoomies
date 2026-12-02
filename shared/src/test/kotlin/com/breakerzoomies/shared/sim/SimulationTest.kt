package com.breakerzoomies.shared.sim

import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.HeroRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulationTest {

    @Test
    fun catCanJumpOntoKitchenCounterAndAutoDropsOffEdge() {
        val map = HouseMap.defaultHouse()
        val counter = map.furniture.first { it.id == "kitchen_counter" }
        val sim = Simulation(map)

        // Place Siamese cat right next to the bottom edge of the kitchen counter
        val cat = sim.spawnPet(
            hero = HeroRegistry.get("mochi"),
            x = counter.rect.centerX,
            y = counter.rect.y - 0.7f,
            layer = ElevationLayer.FLOOR
        )

        sim.step(mapOf(cat.id to PlayerInput(jumpLayerPressed = true)))
        assertEquals(ElevationLayer.FURNITURE, cat.layer)
        assertTrue(counter.rect.contains(cat.x, cat.y))

        // Walk south off the counter -> should auto-drop back to FLOOR
        repeat(40) {
            sim.step(mapOf(cat.id to PlayerInput(moveY = -1f)))
        }
        assertEquals(ElevationLayer.FLOOR, cat.layer)
    }

    @Test
    fun dogCannotJumpOntoOrWalkThroughFurniture() {
        val map = HouseMap.defaultHouse()
        val counter = map.furniture.first { it.id == "kitchen_counter" }
        val sim = Simulation(map)

        val dog = sim.spawnPet(
            hero = HeroRegistry.get("tank"),
            x = counter.rect.centerX,
            y = counter.rect.y - 1.0f,
            layer = ElevationLayer.FLOOR
        )

        // Attempting jump should keep dog on FLOOR and emit LAYER_BLOCKED
        sim.step(mapOf(dog.id to PlayerInput(jumpLayerPressed = true)))
        assertEquals(ElevationLayer.FLOOR, dog.layer)
        assertTrue(sim.world.recentEvents.any { it.type == SimEventType.LAYER_BLOCKED })

        // Walking straight north into the counter must be blocked by its south edge
        repeat(45) {
            sim.step(mapOf(dog.id to PlayerInput(moveY = 1f)))
        }
        assertTrue("Dog y=${dog.y} should remain below counter y=${counter.rect.y}", dog.y <= counter.rect.y - dog.hero.radius + 0.05f)
    }

    @Test
    fun meleeDogCannotHitCatOnCounterButRangedCorgiCan() {
        val map = HouseMap.defaultHouse()
        val counter = map.furniture.first { it.id == "kitchen_counter" }
        val sim = Simulation(map)

        val catOnCounter = sim.spawnPet(
            hero = HeroRegistry.get("mochi"),
            x = counter.rect.centerX,
            y = counter.rect.y + 0.6f,
            layer = ElevationLayer.FURNITURE
        )
        val meleeDog = sim.spawnPet(
            hero = HeroRegistry.get("tank"),
            x = counter.rect.centerX,
            y = counter.rect.y - 0.8f,
            layer = ElevationLayer.FLOOR
        )

        val initialHp = catOnCounter.hp
        sim.step(mapOf(meleeDog.id to PlayerInput(attackPressed = true)))
        assertEquals("Melee dog should not damage elevated cat", initialHp, catOnCounter.hp, 0.01f)
        assertTrue(sim.world.recentEvents.any { it.type == SimEventType.OUT_OF_RANGE_LAYER })

        // Now spawn ranged Corgi (attackRange = 5.5m >= 4.0m) on FLOOR
        val rangedCorgi = sim.spawnPet(
            hero = HeroRegistry.get("biscuit"),
            x = counter.rect.centerX + 1.5f,
            y = counter.rect.y - 1.5f,
            layer = ElevationLayer.FLOOR
        )
        sim.step(mapOf(rangedCorgi.id to PlayerInput(attackPressed = true)))
        assertTrue("Ranged dog should hit elevated cat", catOnCounter.hp < initialHp)
    }
}
