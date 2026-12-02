package com.breakerzoomies.shared.map

import kotlin.math.abs

data class RectF(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
) {
    val right: Float get() = x + w
    val top: Float get() = y + h
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= right && py >= y && py <= top

    fun distanceToPoint(px: Float, py: Float): Float {
        val dx = when {
            px < x -> x - px
            px > right -> px - right
            else -> 0f
        }
        val dy = when {
            py < y -> y - py
            py > top -> py - top
            else -> 0f
        }
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    fun clampPointInside(px: Float, py: Float, margin: Float): Pair<Float, Float> {
        val minX = (x + margin).coerceAtMost(centerX)
        val maxX = (right - margin).coerceAtLeast(centerX)
        val minY = (y + margin).coerceAtMost(centerY)
        val maxY = (top - margin).coerceAtLeast(centerY)
        return px.coerceIn(minX, maxX) to py.coerceIn(minY, maxY)
    }

    /** Push a circle (cx, cy, r) out of this rect along minimum penetration axis. */
    fun resolveCircle(cx: Float, cy: Float, r: Float): Pair<Float, Float> {
        val closestX = cx.coerceIn(x, right)
        val closestY = cy.coerceIn(y, top)
        val dx = cx - closestX
        val dy = cy - closestY
        val distSq = dx * dx + dy * dy
        if (distSq >= r * r) return cx to cy

        if (distSq > 1e-6f) {
            val dist = kotlin.math.sqrt(distSq)
            val push = r - dist
            return (cx + (dx / dist) * push) to (cy + (dy / dist) * push)
        }

        // Circle center is inside the rectangle — push out to nearest edge
        val leftPen = abs(cx - x)
        val rightPen = abs(right - cx)
        val bottomPen = abs(cy - y)
        val topPen = abs(top - cy)
        val minPen = minOf(leftPen, rightPen, bottomPen, topPen)
        return when (minPen) {
            leftPen -> (x - r) to cy
            rightPen -> (right + r) to cy
            bottomPen -> cx to (y - r)
            else -> cx to (top + r)
        }
    }
}

enum class ObstacleKind {
    WALL,       // Blocks both FLOOR and FURNITURE
    FURNITURE   // Blocks FLOOR; Cats can jump onto FURNITURE layer and walk on top
}

data class ObstacleDef(
    val id: String,
    val label: String,
    val kind: ObstacleKind,
    val rect: RectF,
    val colorHex: Int,
    val topColorHex: Int = colorHex,
    val isKitchenCounter: Boolean = false
)

data class RoomDef(
    val id: String,
    val name: String,
    val rect: RectF,
    val floorColorHex: Int,
    val tileAccentHex: Int
)

data class HouseMap(
    val width: Float,
    val height: Float,
    val rooms: List<RoomDef>,
    val obstacles: List<ObstacleDef>,
    val catSpawnX: Float,
    val catSpawnY: Float,
    val dogSpawnX: Float,
    val dogSpawnY: Float,
    val catCoreX: Float,
    val catCoreY: Float,
    val dogCoreX: Float,
    val dogCoreY: Float
) {
    val walls: List<ObstacleDef> = obstacles.filter { it.kind == ObstacleKind.WALL }
    val furniture: List<ObstacleDef> = obstacles.filter { it.kind == ObstacleKind.FURNITURE }

    fun findFurnitureAt(x: Float, y: Float, pad: Float = 0f): ObstacleDef? =
        furniture.firstOrNull { f ->
            x >= f.rect.x - pad && x <= f.rect.right + pad &&
                y >= f.rect.y - pad && y <= f.rect.top + pad
        }

    fun findNearestFurniture(x: Float, y: Float, maxDist: Float): ObstacleDef? =
        furniture
            .map { it to it.rect.distanceToPoint(x, y) }
            .filter { it.second <= maxDist }
            .minByOrNull { it.second }
            ?.first

    companion object {
        /**
         * "The House" — 56m x 34m top-down 2-lane arena.
         * Left base: Upstairs Bedroom (Cat Tree). Right base: Backyard (Dog House).
         * Top lane: Balcony Lane. Bottom lane: Hallway Lane.
         * Middle jungle: Kitchen (with counters!) + Living Room (couch & coffee table).
         */
        fun defaultHouse(): HouseMap {
            val w = 56f
            val h = 34f
            val rooms = listOf(
                RoomDef("bedroom", "Bedroom (Cat Base)", RectF(0f, 0f, 12f, h), 0x2B2438, 0x352C45),
                RoomDef("balcony", "Balcony Lane", RectF(12f, 24f, 32f, 10f), 0x3A3548, 0x453F54),
                RoomDef("kitchen", "Kitchen", RectF(12f, 12f, 16f, 12f), 0x313842, 0x3D4652),
                RoomDef("living", "Living Room", RectF(28f, 12f, 16f, 12f), 0x3D3228, 0x4A3D31),
                RoomDef("hallway", "Hallway Lane", RectF(12f, 0f, 32f, 12f), 0x3B2F2A, 0x473933),
                RoomDef("backyard", "Backyard (Dog Base)", RectF(44f, 0f, 12f, h), 0x243B2A, 0x2C4A34)
            )

            val obstacles = listOf(
                // Interior room dividers (walls with wide doorways)
                ObstacleDef("wall_top_l", "Bedroom Wall", ObstacleKind.WALL, RectF(11.6f, 19f, 0.8f, 5.2f), 0x52525B),
                ObstacleDef("wall_bot_l", "Hall Wall", ObstacleKind.WALL, RectF(11.6f, 8.5f, 0.8f, 4.5f), 0x52525B),
                ObstacleDef("wall_top_r", "Patio Wall", ObstacleKind.WALL, RectF(43.6f, 19f, 0.8f, 5.2f), 0x52525B),
                ObstacleDef("wall_bot_r", "Porch Wall", ObstacleKind.WALL, RectF(43.6f, 8.5f, 0.8f, 4.5f), 0x52525B),
                ObstacleDef("wall_mid_pillar", "Support Pillar", ObstacleKind.WALL, RectF(27.4f, 16.5f, 1.2f, 3.0f), 0x64748B),

                // FURNITURE — Cats can jump on top (FURNITURE layer); Dogs are blocked on FLOOR!
                ObstacleDef(
                    id = "bed_cat",
                    label = "Queen Bed",
                    kind = ObstacleKind.FURNITURE,
                    rect = RectF(3.5f, 13.5f, 4.8f, 6.5f),
                    colorHex = 0x5B4B8A,
                    topColorHex = 0x7C69B3
                ),
                ObstacleDef(
                    id = "kitchen_counter",
                    label = "Kitchen Counter",
                    kind = ObstacleKind.FURNITURE,
                    rect = RectF(14.5f, 19.2f, 10.5f, 2.8f),
                    colorHex = 0x94A3B8,
                    topColorHex = 0xCBD5E1,
                    isKitchenCounter = true
                ),
                ObstacleDef(
                    id = "kitchen_island",
                    label = "Kitchen Island",
                    kind = ObstacleKind.FURNITURE,
                    rect = RectF(17.5f, 13.5f, 6.5f, 3.2f),
                    colorHex = 0x78716C,
                    topColorHex = 0xD6D3D1,
                    isKitchenCounter = true
                ),
                ObstacleDef(
                    id = "living_couch",
                    label = "Big Couch",
                    kind = ObstacleKind.FURNITURE,
                    rect = RectF(31.0f, 18.8f, 9.0f, 3.2f),
                    colorHex = 0x9A3412,
                    topColorHex = 0xC2410C
                ),
                ObstacleDef(
                    id = "coffee_table",
                    label = "Coffee Table",
                    kind = ObstacleKind.FURNITURE,
                    rect = RectF(32.5f, 13.5f, 5.5f, 2.8f),
                    colorHex = 0x713F12,
                    topColorHex = 0xA16207
                ),
                ObstacleDef(
                    id = "balcony_shelf",
                    label = "Window Ledge",
                    kind = ObstacleKind.FURNITURE,
                    rect = RectF(22.0f, 29.0f, 12.0f, 2.4f),
                    colorHex = 0x475569,
                    topColorHex = 0x94A3B8
                ),
                ObstacleDef(
                    id = "hall_bench",
                    label = "Shoe Bench",
                    kind = ObstacleKind.FURNITURE,
                    rect = RectF(22.0f, 3.5f, 9.0f, 2.4f),
                    colorHex = 0x78350F,
                    topColorHex = 0xB45309
                ),
                ObstacleDef(
                    id = "patio_table",
                    label = "Patio Table",
                    kind = ObstacleKind.FURNITURE,
                    rect = RectF(46.5f, 14.0f, 4.2f, 5.5f),
                    colorHex = 0x3F6212,
                    topColorHex = 0x65A30D
                )
            )

            return HouseMap(
                width = w,
                height = h,
                rooms = rooms,
                obstacles = obstacles,
                catSpawnX = 15.5f,
                catSpawnY = 16.5f,
                dogSpawnX = 39.5f,
                dogSpawnY = 16.5f,
                catCoreX = 5.5f,
                catCoreY = 25.5f,
                dogCoreX = 50.5f,
                dogCoreY = 8.5f
            )
        }
    }
}
