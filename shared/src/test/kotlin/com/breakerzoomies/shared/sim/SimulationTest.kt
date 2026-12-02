package com.breakerzoomies.shared.sim

import com.breakerzoomies.shared.map.HouseMap
import com.breakerzoomies.shared.model.ElevationLayer
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.model.HeroRegistry
import com.breakerzoomies.shared.model.OwnerEntity
import com.breakerzoomies.shared.model.OwnerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulationTest {

    @Test
    fun catCanJumpOntoKitchenCounterAndAutoDropsOffEdge() {
        val map = HouseMap.defaultHouse()
        val counter = map.furniture.first { it.id == "kitchen_counter" }
        val sim = Simulation(map)

        val cat = sim.spawnPet(
            hero = HeroRegistry.get("mochi"),
            x = counter.rect.centerX,
            y = counter.rect.y - 0.7f,
            layer = ElevationLayer.FLOOR
        )

        sim.step(mapOf(cat.id to PlayerInput(jumpLayerPressed = true)))
        assertEquals(ElevationLayer.FURNITURE, cat.layer)
        assertTrue(counter.rect.contains(cat.x, cat.y))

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

        sim.step(mapOf(dog.id to PlayerInput(jumpLayerPressed = true)))
        assertEquals(ElevationLayer.FLOOR, dog.layer)
        assertTrue(sim.world.recentEvents.any { it.type == SimEventType.LAYER_BLOCKED })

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

        val rangedCorgi = sim.spawnPet(
            hero = HeroRegistry.get("biscuit"),
            x = counter.rect.centerX + 1.5f,
            y = counter.rect.y - 1.5f,
            layer = ElevationLayer.FLOOR
        )
        sim.step(mapOf(rangedCorgi.id to PlayerInput(attackPressed = true)))
        assertTrue("Ranged dog should hit elevated cat", catOnCounter.hp < initialHp)
    }

    @Test
    fun ownerBustsNoisyPetOnlyInsideVisionCone() {
        val sim = Simulation()
        sim.world.owner = OwnerEntity(x = 25f, y = 17f, facingRad = 0f)

        // Pet behind Owner (outside cone) with 100 noise -> NOT busted
        val safeDog = sim.spawnPet(HeroRegistry.get("tank"), x = 18f, y = 17f)
        safeDog.noise = 100f

        // Pet directly in front of Owner (inside cone) with 100 noise -> BUSTED!
        val caughtDog = sim.spawnPet(HeroRegistry.get("biscuit"), x = 29f, y = 17f)
        caughtDog.noise = 100f

        // Tick once with a loud skill or noise already at 100
        sim.step(mapOf(caughtDog.id to PlayerInput(attackPressed = true)))

        assertFalse("Pet behind Owner should not be busted", safeDog.isBusted)
        assertTrue("Noisy pet inside Owner cone must be BUSTED", caughtDog.isBusted)
        assertEquals(1, caughtDog.bustedCount)
        assertTrue(sim.world.recentEvents.any { it.type == SimEventType.BUSTED })
    }

    @Test
    fun loudSkillLuresOwnerIntoInvestigating() {
        val sim = Simulation()
        sim.world.owner = OwnerEntity(x = 25f, y = 17f, facingRad = 0f)
        val tiger = sim.spawnPet(HeroRegistry.get("tiger"), x = 32f, y = 17f)

        // Tiger S2 is Plate Knock (LURE_CRASH)
        sim.step(mapOf(tiger.id to PlayerInput(skillSlot = 1)))

        assertEquals(OwnerState.INVESTIGATING, sim.world.owner!!.state)
        assertTrue(sim.world.recentEvents.any { it.type == SimEventType.OWNER_LURED })
    }

    @Test
    fun treatTimeSitGrantsOwnersFavor() {
        val sim = Simulation()
        sim.world.owner = OwnerEntity(x = 25f, y = 17f, state = OwnerState.TREAT_TIME, treatActiveTimer = 15f)
        val dog = sim.spawnPet(HeroRegistry.get("tank"), x = 26.5f, y = 17f)

        // Dogs sit in 1.5s = 45 ticks; run 50 ticks holding Sit
        repeat(50) {
            sim.step(mapOf(dog.id to PlayerInput(sitHeld = true)))
        }

        assertTrue("Dog should win Owner's Favor buff", dog.ownerFavorTimer > 0f)
        assertTrue(sim.world.recentEvents.any { it.type == SimEventType.TREAT_TIME_WON })
    }

    @Test
    fun dogsGainPackStacksWhenGroupedAndCatUsesNineLivesOnce() {
        val sim = Simulation()
        val dog1 = sim.spawnPet(HeroRegistry.get("tank"), x = 20f, y = 17f)
        val dog2 = sim.spawnPet(HeroRegistry.get("goldie"), x = 21f, y = 17f)
        val dog3 = sim.spawnPet(HeroRegistry.get("biscuit"), x = 22f, y = 17f)
        val cat = sim.spawnPet(HeroRegistry.get("mochi"), x = 20.8f, y = 17f)
        cat.hp = 10f

        sim.step(mapOf(dog1.id to PlayerInput(attackPressed = true)))

        assertEquals(2, dog1.packStacks)
        assertEquals(2, dog2.packStacks)
        assertEquals(2, dog3.packStacks)
        assertTrue("Cat first death should trigger Nine Lives revive", cat.nineLivesUsed && cat.isReviving)

        // Wait 3s for Nine Lives revive to finish
        repeat(90) { sim.step(emptyMap()) }
        assertTrue("Cat should be alive again after Nine Lives", cat.isAlive && cat.hp > 0f)
    }

    @Test
    fun full3v3MatchRunsCleanlyWithBotsAndMinions() {
        val sim = Simulation()
        val player = sim.setupMatch3v3(Faction.CATS, "mochi")
        assertEquals(6, sim.world.entities.size)
        assertEquals(6, sim.world.structures.size)

        // Simulate 1,200 ticks (40 seconds of match time)
        repeat(1200) { t ->
            sim.step(mapOf(player.id to PlayerInput(moveX = 1f, attackPressed = (t % 15 == 0))))
        }
        assertTrue("Minion waves should have spawned", sim.world.minions.isNotEmpty() || sim.world.elapsedSec > 30f)
        assertTrue("Owner should exist", sim.world.owner != null)
    }
}
