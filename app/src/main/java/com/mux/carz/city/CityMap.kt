package com.mux.carz.city

import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Map coordinates are metres: x to the east, z to the south, y up. A heading of 0 faces south
 * (+z), PI faces north.
 */
enum class RoadKind(val width: Float, val speed: Float) {
    MAIN(16f, 13f), STREET(10f, 9f), LANE(6.4f, 6f), FLYOVER(9.5f, 13f), EXPRESS(12f, 19f)
}

class Node(val id: Int, val x: Float, val z: Float, val y: Float = 0f) {
    val edges = ArrayList<Edge>(4)
    var signal = false
}

/** A straight piece of road, level or sloping. */
class Edge(val id: Int, val a: Node, val b: Node, val kind: RoadKind) {
    val length = hypot(b.x - a.x, b.z - a.z)
    val dx = (b.x - a.x) / length
    val dz = (b.z - a.z) / length
    /** True when any of it is above the ground. */
    val deck = a.y > 0.1f || b.y > 0.1f
    fun other(n: Node) = if (n === a) b else a

    /** Metres along the edge of the point nearest to (x, z). */
    fun project(x: Float, z: Float) = ((x - a.x) * dx + (z - a.z) * dz).coerceIn(0f, length)
    fun yAt(along: Float) = a.y + (b.y - a.y) * (along / length)

    fun distanceTo(x: Float, z: Float): Float {
        val t = project(x, z)
        return hypot(x - (a.x + dx * t), z - (a.z + dz * t))
    }
}

enum class BuildingKind { HOUSE, APARTMENT, SHOP, OFFICE, TOWER, FACTORY, MOSQUE, SCHOOL, HOSPITAL, MARKET, FUEL, TERMINAL, TEA_STALL }

/** A box footprint turned by [angle]; [halfWidth] runs along the road, [halfDepth] away from it. */
class Building(
    val kind: BuildingKind, val x: Float, val z: Float, val halfWidth: Float, val halfDepth: Float,
    val height: Float, val angle: Float, val seed: Int
) {
    val cos = kotlin.math.cos(angle)
    val sin = kotlin.math.sin(angle)
    val radius = hypot(halfWidth, halfDepth)

    /** Local axes: u along the road, v towards the back of the plot. */
    fun worldX(u: Float, v: Float) = x + u * cos - v * sin
    fun worldZ(u: Float, v: Float) = z + u * sin + v * cos
}

class Zone(val name: String, val x: Float, val z: Float)

class Area(val x: Float, val z: Float, val halfWidth: Float, val halfDepth: Float, val color: Int, val solid: Boolean)

/** A metro station on the viaduct; [ux], [uz] run along the track. */
class Station(val name: String, val x: Float, val z: Float, val ux: Float, val uz: Float)

/** A round column under the metro or an elevated road. */
class Pillar(val x: Float, val z: Float, val height: Float)

/** Square buckets, so that looking things up does not get slower as the city grows. */
class Grid<T> {
    private val cells = HashMap<Long, ArrayList<T>>()

    private fun key(i: Int, j: Int) = i * 100_000L + j
    private fun index(v: Float) = floor(v / CELL).toInt()

    fun add(item: T, minX: Float, minZ: Float, maxX: Float, maxZ: Float) {
        for (i in index(minX)..index(maxX)) for (j in index(minZ)..index(maxZ)) {
            cells.getOrPut(key(i, j)) { ArrayList() }.add(item)
        }
    }

    /** Everything whose box touches the cell containing (x, z). */
    fun at(x: Float, z: Float): List<T> = cells[key(index(x), index(z))] ?: emptyList()

    fun around(x: Float, z: Float, radius: Float): Set<T> {
        val found = LinkedHashSet<T>()
        for (i in index(x - radius)..index(x + radius)) for (j in index(z - radius)..index(z + radius)) {
            cells[key(i, j)]?.let { found.addAll(it) }
        }
        return found
    }

    companion object {
        const val CELL = 60f
        /** How far beyond an item its box reaches, so one cell lookup is enough for close checks. */
        const val MARGIN = 20f
    }
}

class CityMap(
    val nodes: List<Node>, val edges: List<Edge>, val buildings: List<Building>,
    val areas: List<Area>, val zones: List<Zone>, val busStops: List<Pair<Edge, Float>>,
    val metro: List<Pair<Float, Float>>, val stations: List<Station>, val pillars: List<Pillar>
) {
    val edgeGrid = Grid<Edge>().also { grid ->
        val m = Grid.MARGIN
        for (e in edges) grid.add(e, minOf(e.a.x, e.b.x) - m, minOf(e.a.z, e.b.z) - m, maxOf(e.a.x, e.b.x) + m, maxOf(e.a.z, e.b.z) + m)
    }
    val buildingGrid = Grid<Building>().also { grid ->
        for (b in buildings) {
            val r = b.radius + Grid.MARGIN
            grid.add(b, b.x - r, b.z - r, b.x + r, b.z + r)
        }
    }
    val pillarGrid = Grid<Pillar>().also { grid ->
        for (p in pillars) grid.add(p, p.x - Grid.MARGIN, p.z - Grid.MARGIN, p.x + Grid.MARGIN, p.z + Grid.MARGIN)
    }

    fun zoneAt(x: Float, z: Float): Zone = zones.minByOrNull { hypot(it.x - x, it.z - z) }!!

    /** Distance from the edge of the nearest ground road; negative when on it. Capped at 20. */
    fun offRoad(x: Float, z: Float): Float {
        var best = Grid.MARGIN
        for (e in edgeGrid.at(x, z)) if (!e.deck) best = minOf(best, e.distanceTo(x, z) - e.kind.width / 2f)
        return best
    }

    /**
     * The elevated road that something at height [y] over (x, z) is riding on, or null. Only
     * decks within a step of [y] count, so roads above and below are ignored.
     */
    fun deckNear(x: Float, z: Float, y: Float): Edge? {
        var best: Edge? = null
        var distance = Float.MAX_VALUE
        for (e in edgeGrid.at(x, z)) {
            if (!e.deck) continue
            val along = e.project(x, z)
            if (kotlin.math.abs(e.yAt(along) - y) > STEP) continue
            val d = e.distanceTo(x, z) - e.kind.width / 2f
            if (d < distance) {
                distance = d
                best = e
            }
        }
        return best
    }

    companion object {
        const val STEP = 1.4f
        const val METRO_HEIGHT = 12f
        fun heading(dx: Float, dz: Float) = atan2(dx, dz)
    }
}
