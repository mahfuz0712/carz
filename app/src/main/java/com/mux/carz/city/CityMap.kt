package com.mux.carz.city

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Map coordinates are metres: x to the east, z to the south. A heading of 0 faces south (+z),
 * PI faces north.
 */
enum class RoadKind(val width: Float, val speed: Float) { MAIN(16f, 13f), STREET(10f, 9f), LANE(6.4f, 6f) }

class Node(val id: Int, val x: Float, val z: Float) {
    val edges = ArrayList<Edge>(4)
    var signal = false
}

/** A straight piece of road. */
class Edge(val id: Int, val a: Node, val b: Node, val kind: RoadKind) {
    val length = hypot(b.x - a.x, b.z - a.z)
    val dx = (b.x - a.x) / length
    val dz = (b.z - a.z) / length
    fun other(n: Node) = if (n === a) b else a

    fun distanceTo(x: Float, z: Float): Float {
        val t = ((x - a.x) * dx + (z - a.z) * dz).coerceIn(0f, length)
        return hypot(x - (a.x + dx * t), z - (a.z + dz * t))
    }
}

enum class BuildingKind { HOUSE, APARTMENT, SHOP, OFFICE, MOSQUE, SCHOOL, HOSPITAL, MARKET, FUEL, TERMINAL, TEA_STALL }

/** A box footprint turned by [angle]; [halfWidth] runs along the road, [halfDepth] away from it. */
class Building(
    val kind: BuildingKind, val x: Float, val z: Float, val halfWidth: Float, val halfDepth: Float,
    val height: Float, val angle: Float, val seed: Int
) {
    val cos = cos(angle)
    val sin = sin(angle)
    val radius = hypot(halfWidth, halfDepth)

    /** Local axes: u along the road, v towards the back of the plot. */
    fun worldX(u: Float, v: Float) = x + u * cos - v * sin
    fun worldZ(u: Float, v: Float) = z + u * sin + v * cos
}

class Zone(val name: String, val x: Float, val z: Float)

class Area(val x: Float, val z: Float, val halfWidth: Float, val halfDepth: Float, val color: Int, val solid: Boolean)

class CityMap(
    val nodes: List<Node>, val edges: List<Edge>, val buildings: List<Building>,
    val areas: List<Area>, val zones: List<Zone>, val busStops: List<Pair<Edge, Float>>
) {
    fun zoneAt(x: Float, z: Float): Zone = zones.minByOrNull { hypot(it.x - x, it.z - z) }!!

    /** Distance from the edge of the nearest road surface; negative when on a road. */
    fun offRoad(x: Float, z: Float): Float {
        var best = Float.MAX_VALUE
        for (e in edges) {
            if (abs((e.a.x + e.b.x) / 2f - x) > e.length + 20f) continue
            best = minOf(best, e.distanceTo(x, z) - e.kind.width / 2f)
        }
        return best
    }

    companion object {
        fun heading(dx: Float, dz: Float) = atan2(dx, dz)
    }
}
