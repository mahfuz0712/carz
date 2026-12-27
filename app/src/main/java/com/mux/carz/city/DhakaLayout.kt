package com.mux.carz.city

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * A hand-made layout inspired by Bhashantek, Dewanpara and the Mirpur side of Dhaka, with an
 * invented airport to the north-east. It follows the character of the area, not a survey.
 */
object DhakaLayout {
    private class Line(val kind: RoadKind, vararg val points: Int)

    /** Road centre lines as x,z pairs. Roads join where they share a point. */
    private val roads = listOf(
        // Mirpur side: the wide avenue and the market road
        Line(RoadKind.MAIN, -420, 320, -420, 180, -420, 40, -420, -100, -420, -250, -420, -360),
        Line(RoadKind.MAIN, -420, 40, -300, 40, -170, 55, -40, 50, 90, 40, 210, 45, 340, 40, 430, 40),
        Line(RoadKind.MAIN, -420, -250, -290, -255, -170, -245, -40, -260, 90, -255, 210, -250, 340, -250),
        Line(RoadKind.MAIN, 340, 40, 340, -110, 340, -250, 360, -350, 420, -420),
        // Bhashantek streets
        Line(RoadKind.STREET, -170, 55, -175, -40, -160, -140, -170, -245),
        Line(RoadKind.STREET, -40, 50, -30, -50, -45, -150, -40, -260),
        Line(RoadKind.STREET, 90, 40, 100, -60, 85, -150, 90, -255),
        Line(RoadKind.STREET, -300, 40, -295, -110, -290, -255),
        Line(RoadKind.STREET, -420, 180, -300, 175, -175, 185, -50, 175, 80, 190, 210, 180, 210, 45),
        Line(RoadKind.STREET, -420, -100, -295, -110, -160, -140, -45, -150, 85, -150, 210, -140, 340, -110),
        // Dewanpara's narrow, crooked lanes
        Line(RoadKind.LANE, -300, 175, -290, 110, -235, 90, -170, 55),
        Line(RoadKind.LANE, -175, 185, -185, 250, -130, 275, -60, 255, -50, 175),
        Line(RoadKind.LANE, -185, 250, -240, 290, -310, 280, -420, 320),
        Line(RoadKind.LANE, -60, 255, 10, 295, 80, 265, 80, 190),
        Line(RoadKind.LANE, 80, 265, 160, 290, 225, 250, 210, 180),
        Line(RoadKind.LANE, -175, -40, -105, -55, -30, -50),
        Line(RoadKind.LANE, -105, -55, -110, -110, -45, -150),
        Line(RoadKind.LANE, 100, -60, 160, -75, 215, -55, 210, 45),
        Line(RoadKind.LANE, -290, -255, -260, -320, -180, -335, -170, -245),
        // North towards the airport
        Line(RoadKind.STREET, -40, -260, -25, -345, 60, -390, 210, -395, 360, -350),
        Line(RoadKind.MAIN, 420, -420, 520, -430, 620, -430),
        Line(RoadKind.STREET, 620, -430, 625, -340, 520, -300, 420, -310, 360, -350),
    )

    fun build(): CityMap {
        val nodes = ArrayList<Node>()
        val edges = ArrayList<Edge>()
        val index = HashMap<Long, Node>()
        fun node(x: Int, z: Int) = index.getOrPut(x.toLong() * 100_000 + z) {
            Node(nodes.size, x.toFloat(), z.toFloat()).also { nodes.add(it) }
        }
        for (line in roads) {
            val p = line.points
            for (i in 0 until p.size / 2 - 1) {
                val a = node(p[i * 2], p[i * 2 + 1])
                val b = node(p[i * 2 + 2], p[i * 2 + 3])
                val e = Edge(edges.size, a, b, line.kind)
                edges.add(e)
                a.edges.add(e)
                b.edges.add(e)
            }
        }
        for (n in nodes) n.signal = n.edges.size >= 3 && n.edges.count { it.kind == RoadKind.MAIN } >= 2

        val areas = listOf(
            Area(-245f, -48f, 38f, 34f, 0xFF3E7C91.toInt(), true),  // pond
            Area(30f, 115f, 42f, 40f, 0xFF5E9E46.toInt(), false),   // playground
            Area(150f, -200f, 36f, 30f, 0xFF4F9A4A.toInt(), false), // park
            Area(520f, -520f, 180f, 34f, 0xFF4A4D55.toInt(), false),// runway
            Area(470f, 180f, 60f, 100f, 0xFF3E7C91.toInt(), true),  // lake
        )
        val zones = listOf(
            Zone("BHASHANTEK", -60f, -80f), Zone("DEWANPARA", -100f, 230f), Zone("MIRPUR", -380f, -20f),
            Zone("MIRPUR BAZAR", -330f, -250f), Zone("EAST SIDE", 260f, -60f), Zone("AIRPORT", 520f, -400f)
        )
        val busStops = edges.filter { it.kind == RoadKind.MAIN && it.length > 100f }
            .filterIndexed { i, _ -> i % 2 == 0 }.map { it to it.length / 2f }
        return CityMap(nodes, edges, buildings(edges, areas), areas, zones, busStops)
    }

    private fun landmark(kind: BuildingKind, x: Float, z: Float, hw: Float, hd: Float, h: Float) =
        Building(kind, x, z, hw, hd, h, 0f, kotlin.math.abs(x.toInt() * 31 + z.toInt()))

    private fun buildings(edges: List<Edge>, areas: List<Area>): List<Building> {
        val placed = ArrayList<Building>()
        fun fits(b: Building): Boolean {
            for (e in edges) {
                // Keep every corner and wall middle clear of the footpath.
                for (u in -1..1) for (v in -1..1) {
                    val x = b.worldX(u * b.halfWidth, v * b.halfDepth)
                    val z = b.worldZ(u * b.halfWidth, v * b.halfDepth)
                    if (e.distanceTo(x, z) < e.kind.width / 2f + 1.8f) return false
                }
            }
            if (areas.any { abs(b.x - it.x) < it.halfWidth + b.radius * 0.8f && abs(b.z - it.z) < it.halfDepth + b.radius * 0.8f }) return false
            return placed.none { hypot(it.x - b.x, it.z - b.z) < (it.radius + b.radius) * 0.78f }
        }

        val fixed = listOf(
            landmark(BuildingKind.MOSQUE, -100f, 10f, 14f, 14f, 9f),
            landmark(BuildingKind.MOSQUE, -240f, 232f, 9f, 9f, 7f),
            landmark(BuildingKind.SCHOOL, 30f, 140f - 130f, 22f, 8f, 10f),
            landmark(BuildingKind.HOSPITAL, 275f, -185f, 22f, 16f, 18f),
            landmark(BuildingKind.MARKET, -360f, -200f, 26f, 22f, 12f),
            landmark(BuildingKind.MARKET, -360f, 90f, 24f, 24f, 16f),
            landmark(BuildingKind.FUEL, 270f, 82f, 14f, 9f, 5f),
            landmark(BuildingKind.TERMINAL, 520f, -468f, 60f, 14f, 14f),
        )
        placed.addAll(fixed)

        for (e in edges) {
            val angle = atan2(e.dz, e.dx)
            for (side in -1..1 step 2) {
                var t = 7f
                var i = 0
                while (t < e.length - 5f) {
                    val seed = mixSeed(e.id * 977 + i * 31 + side + 7)
                    val kind = when {
                        e.kind == RoadKind.MAIN -> arrayOf(BuildingKind.SHOP, BuildingKind.SHOP, BuildingKind.OFFICE, BuildingKind.APARTMENT)[seed % 4]
                        seed % 9 == 0 -> BuildingKind.TEA_STALL
                        e.kind == RoadKind.STREET -> arrayOf(BuildingKind.SHOP, BuildingKind.APARTMENT, BuildingKind.APARTMENT, BuildingKind.HOUSE)[seed / 7 % 4]
                        else -> arrayOf(BuildingKind.HOUSE, BuildingKind.HOUSE, BuildingKind.APARTMENT, BuildingKind.SHOP)[seed / 7 % 4]
                    }
                    val hw = if (kind == BuildingKind.TEA_STALL) 2.2f else 4f + seed / 11 % 4
                    val hd = if (kind == BuildingKind.TEA_STALL) 1.6f else 4f + seed / 13 % 4
                    val height = when (kind) {
                        BuildingKind.TEA_STALL -> 2.8f
                        BuildingKind.HOUSE -> 3.4f + seed / 17 % 2 * 3f
                        BuildingKind.OFFICE -> 18f + seed / 17 % 5 * 3f
                        BuildingKind.SHOP -> 6.5f + seed / 17 % 4 * 3f
                        else -> 12f + seed / 17 % 4 * 3f
                    }
                    val away = e.kind.width / 2f + 2.4f + hd
                    // v must point away from the road on both sides.
                    val facing = if (side > 0) angle else angle + Math.PI.toFloat()
                    val x = e.a.x + e.dx * t - e.dz * away * side
                    val z = e.a.z + e.dz * t + e.dx * away * side
                    val b = Building(kind, x, z, hw, hd, height, facing, seed)
                    if (fits(b)) {
                        placed.add(b)
                        t += hw * 2f + 0.8f
                    } else {
                        t += 4f
                    }
                    i++
                }
            }
        }
        return placed
    }

    private fun mixSeed(v: Int): Int {
        var x = v * -0x61c88647
        x = x xor (x ushr 15)
        x *= 0x2c1b3c6d
        return (x xor (x ushr 13)) and 0x7fffffff
    }
}
