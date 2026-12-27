package com.mux.carz.city

import kotlin.math.hypot

/** Someone walking the footpath beside a road, or now and then crossing it. */
class Person {
    var x = 0f
    var z = 0f
    var heading = 0f
    var look = 0
    /** Where the legs are in the walking cycle, 0 until 4. */
    var frame = 0
}

/**
 * Pedestrians are placed from a fixed list, so there is nothing to spawn: each walks back and
 * forth, and only those near the player are updated.
 */
class People(private val map: CityMap) {
    private class Walk(val edge: Edge, val start: Float, val off: Float, val speed: Float, val phase: Float, val crosses: Boolean)

    private val walks = Grid<Walk>()
    val nearby = List(48) { Person() }
    var count = 0
        private set

    init {
        for (e in map.edges) {
            if (e.deck) continue
            var t = 6f
            var i = 0
            while (t < e.length - 10f) {
                val seed = e.id * 13 + i * 7
                val side = if (seed % 2 == 0) 1f else -1f
                val walk = Walk(e, t, side * (e.kind.width / 2f + 1f), 0.8f + seed % 5 * 0.15f, seed % 17 / 17f, seed % 11 == 0)
                val x = e.a.x + e.dx * t
                val z = e.a.z + e.dz * t
                walks.add(walk, x, z, x, z)
                t += if (e.kind == RoadKind.MAIN) 13f else 19f
                i++
            }
        }
    }

    fun update(px: Float, pz: Float, time: Float) {
        count = 0
        for (w in walks.around(px, pz, 90f)) {
            if (count == nearby.size) break
            val e = w.edge
            val mx = e.a.x + e.dx * w.start
            val mz = e.a.z + e.dz * w.start
            if (hypot(mx - px, mz - pz) > 90f) continue
            val cycle = (time * w.speed / 16f + w.phase).mod(1f)
            val there = cycle < 0.5f
            val step = if (there) cycle * 2f else 2f - cycle * 2f
            var along = w.start + step * 8f
            var off = w.off
            var heading = CityMap.heading(e.dx, e.dz) + if (there) 0f else 3.14159f
            if (w.crosses) {
                along = w.start
                off = w.off * (1f - step * 2f)
                heading = CityMap.heading(-e.dz, e.dx) + if (there == off > 0f) 0f else 3.14159f
            }
            var x = e.a.x + e.dx * along - e.dz * off
            var z = e.a.z + e.dz * along + e.dx * off
            // Step out of the player's way.
            val d = hypot(x - px, z - pz)
            if (d < 3.5f && d > 0.01f) {
                x = px + (x - px) / d * 3.5f
                z = pz + (z - pz) / d * 3.5f
            }
            val p = nearby[count++]
            p.x = x
            p.z = z
            p.heading = heading
            p.look = e.id + w.start.toInt()
            p.frame = ((time * w.speed * 3.4f + w.phase * 4f).toInt()).mod(4)
        }
    }
}
