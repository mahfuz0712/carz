package com.mux.carz.city

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A painted signboard standing on a wall: its centre, the direction it runs, size and which text. */
class Sign(val x: Float, val y: Float, val z: Float, val ux: Float, val uz: Float, val halfWidth: Float, val halfHeight: Float, val text: Int)

/** The fixed scenery cut into square chunks, so only those near the camera are drawn. */
class CityMeshes(map: CityMap) {
    class Chunk(val x: Float, val z: Float, val mesh: Mesh = Mesh(), val signs: MutableList<Sign> = ArrayList())

    val chunks: List<Chunk>

    private val grid = HashMap<Long, Chunk>()

    init {
        for (e in map.edges) road(e)
        for (n in map.nodes) junction(n)
        for (b in map.buildings) building(b)
        for (a in map.areas) area(a)
        for ((edge, along) in map.busStops) busStop(edge, along)
        streetFurniture(map)
        chunks = grid.values.toList()
    }

    private fun chunk(x: Float, z: Float): Chunk {
        val i = kotlin.math.floor(x / SIZE).toInt()
        val j = kotlin.math.floor(z / SIZE).toInt()
        return grid.getOrPut(i * 10_000L + j) { Chunk((i + 0.5f) * SIZE, (j + 0.5f) * SIZE) }
    }

    private fun road(e: Edge) {
        // Cut into short pieces so each lands in the chunk that draws it.
        val pieces = (e.length / 12f).toInt() + 1
        val step = e.length / pieces
        val w = e.kind.width
        for (i in 0 until pieces) {
            val x0 = e.a.x + e.dx * step * i
            val z0 = e.a.z + e.dz * step * i
            val x1 = x0 + e.dx * step
            val z1 = z0 + e.dz * step
            val m = chunk((x0 + x1) / 2f, (z0 + z1) / 2f).mesh
            val patch = (e.id * 7 + i) % 11
            // Footpath, then the road on top; lanes have only dusty edges.
            m.strip(x0, z0, x1, z1, w + if (e.kind == RoadKind.LANE) 1.6f else 3.6f, 0.02f, if (e.kind == RoadKind.LANE) c(0xFF9A8468) else c(0xFFB3A596))
            m.strip(x0, z0, x1, z1, w, 0.05f + e.kind.ordinal * -0.004f, if (e.kind == RoadKind.LANE) c(0xFF6D665E) else c(0xFF55565C))
            // Patched and broken surface, monsoon puddles
            if (patch == 3) m.disc((x0 + x1) / 2f - e.dz * w * 0.2f, (z0 + z1) / 2f + e.dx * w * 0.2f, 1.3f, 0.07f, c(0xFF6B5A45))
            if (patch == 8) m.disc((x0 + x1) / 2f + e.dz * w * 0.28f, (z0 + z1) / 2f - e.dx * w * 0.28f, 1.6f, 0.07f, c(0xFF7F9CB0))
            if (e.kind == RoadKind.MAIN) {
                // Road divider
                m.box((x0 + x1) / 2f, (z0 + z1) / 2f, 0.06f, 0.3f, step / 2f, 0.18f, if (i % 2 == 0) c(0xFFF2C318) else c(0xFF26262A), e.dx, e.dz)
            } else if (e.kind == RoadKind.STREET) {
                m.strip(x0, z0, x0 + e.dx * step * 0.45f, z0 + e.dz * step * 0.45f, 0.22f, 0.07f, c(0xFFE8E4DA))
            }
            // Open drain beside streets
            if (e.kind == RoadKind.STREET) {
                val o = w / 2f + 2.1f
                m.strip(x0 + e.dz * o, z0 - e.dx * o, x1 + e.dz * o, z1 - e.dx * o, 0.6f, 0.04f, c(0xFF3C3A33))
            }
        }
    }

    private fun junction(n: Node) {
        if (n.edges.isEmpty()) return
        val widest = n.edges.maxOf { it.kind.width }
        val m = chunk(n.x, n.z).mesh
        m.disc(n.x, n.z, widest / 2f, 0.08f, c(0xFF55565C))
        if (!n.signal) return
        for (e in n.edges) {
            val s = if (e.a === n) 1f else -1f
            val dx = e.dx * s
            val dz = e.dz * s
            // Zebra crossing across each approach
            var o = -e.kind.width / 2f + 0.8f
            while (o < e.kind.width / 2f - 0.5f) {
                val bx = n.x + dx * (widest / 2f + 1f) - dz * o
                val bz = n.z + dz * (widest / 2f + 1f) + dx * o
                m.strip(bx, bz, bx + dx * 2.6f, bz + dz * 2.6f, 0.6f, 0.09f, c(0xFFEDEDED))
                o += 1.3f
            }
        }
    }

    private fun building(b: Building) {
        val part = chunk(b.x, b.z)
        val m = part.mesh
        fun box(u: Float, v: Float, y0: Float, y1: Float, hu: Float, hv: Float, color: Int) =
            m.box(b.worldX(u, v), b.worldZ(u, v), y0, y1, hu, hv, color, b.cos, b.sin)
        fun sign(text: Int, y: Float, hw: Float, hh: Float, out: Float = 0.12f) {
            val v = -b.halfDepth - out
            part.signs.add(Sign(b.worldX(0f, v), y, b.worldZ(0f, v), b.cos, b.sin, hw, hh, text))
        }
        /** Rows of windows on the road face. */
        fun windows(floor0: Int, lit: Int) {
            val floors = ((b.height - 0.5f) / 3f).toInt()
            val across = (b.halfWidth * 2f / 2.6f).toInt().coerceIn(1, 5)
            for (f in floor0 until floors) for (i in 0 until across) {
                val u = -b.halfWidth + b.halfWidth * 2f * (i + 0.5f) / across
                val y = 1f + f * 3f
                val v = -b.halfDepth - 0.04f
                val x0 = b.worldX(u - 0.65f, v)
                val z0 = b.worldZ(u - 0.65f, v)
                val x1 = b.worldX(u + 0.65f, v)
                val z1 = b.worldZ(u + 0.65f, v)
                // About a third of the windows have someone at home.
                if ((b.seed % 997 + f * 5 + i * 3) % 7 < 2) m.lamp(x0, z0, x1, z1, y, y + 1.4f, lit)
                else m.wall(x0, z0, x1, z1, y, y + 1.4f, lit)
            }
        }
        val w = b.halfWidth
        val d = b.halfDepth
        when (b.kind) {
            BuildingKind.TEA_STALL -> {
                box(0f, 0.4f, 0f, 1.1f, w, d * 0.5f, c(0xFF8D5A34))
                for (s in -1..1 step 2) box(s * w, -d * 0.6f, 0f, 2.6f, 0.07f, 0.07f, c(0xFF5D4037))
                box(0f, d * 0.6f, 0f, 2.4f, w, 0.15f, c(0xFF2F7D6D))
                box(0f, -0.2f, 2.6f, 2.75f, w + 0.4f, d + 0.4f, c(0xFF9AA5AD))
                sign(SIGN_TEA, 3.2f, w, 0.45f, 0.3f)
            }
            BuildingKind.MOSQUE -> {
                box(0f, 0f, 0f, b.height, w, d, c(0xFFF3EFE0))
                box(0f, 0f, b.height, b.height + 2.4f, w * 0.42f, d * 0.42f, c(0xFF2E9E6B))
                box(0f, 0f, b.height + 2.4f, b.height + 3.8f, w * 0.26f, d * 0.26f, c(0xFF2E9E6B))
                for (su in -1..1 step 2) for (sv in -1..1 step 2) {
                    box(su * (w - 0.8f), sv * (d - 0.8f), 0f, b.height + 9f, 0.7f, 0.7f, c(0xFFEDE7D3))
                    box(su * (w - 0.8f), sv * (d - 0.8f), b.height + 9f, b.height + 10.6f, 0.5f, 0.5f, c(0xFF2E9E6B))
                }
                windows(0, c(0xFF2F6F57))
                sign(SIGN_MOSQUE, b.height - 1.2f, w * 0.7f, 0.9f)
            }
            BuildingKind.FUEL -> {
                box(0f, d * 0.6f, 0f, 3.5f, w * 0.5f, d * 0.35f, c(0xFFEDEDED))
                box(0f, -d * 0.3f, 4.6f, 5.3f, w, d * 0.6f, c(0xFFD32F2F))
                for (s in -1..1 step 2) box(s * w * 0.6f, -d * 0.3f, 0f, 4.6f, 0.2f, 0.2f, c(0xFFCFD8DC))
                for (s in -1..1) box(s * 4f, -d * 0.3f, 0f, 1.5f, 0.4f, 0.3f, c(0xFF1E88E5))
                sign(SIGN_FUEL, 6.2f, w * 0.7f, 0.9f, 0f)
            }
            BuildingKind.TERMINAL -> {
                box(0f, 0f, 0f, b.height, w, d, c(0xFFCFE3EE))
                box(0f, 0f, b.height, b.height + 1f, w + 2f, d + 2f, c(0xFF5C7C99))
                box(w - 8f, d + 6f, 0f, 34f, 2.5f, 2.5f, c(0xFFEDEDED))
                box(w - 8f, d + 6f, 34f, 38f, 5f, 5f, c(0xFF37474F))
                windows(0, c(0xFF3E6E91))
                sign(SIGN_AIRPORT, b.height - 2f, 22f, 2f)
            }
            else -> {
                val walls = WALLS[b.seed % WALLS.size]
                box(0f, 0f, 0f, b.height, w, d, walls)
                // Roof rail and water tank, as on most Dhaka buildings
                box(0f, -d + 0.15f, b.height, b.height + 0.9f, w, 0.1f, walls)
                box(w * 0.4f, d * 0.3f, b.height, b.height + 1.6f, 0.9f, 0.9f, if (b.seed % 2 == 0) c(0xFF222222) else c(0xFF2F6FC2))
                val glass = if (b.seed % 5 == 0) c(0xFF7FA8C4) else c(0xFF44586B)
                when (b.kind) {
                    BuildingKind.SHOP, BuildingKind.MARKET -> {
                        windows(1, glass)
                        // Open shopfront, goods and awning
                        val v = -d - 0.05f
                        m.wall(b.worldX(-w * 0.85f, v), b.worldZ(-w * 0.85f, v), b.worldX(w * 0.85f, v), b.worldZ(w * 0.85f, v), 0f, 2.5f, c(0xFF3A2E28))
                        for (i in -2..2) box(i * w * 0.3f, -d - 0.5f, 0f, 0.8f, w * 0.1f, 0.3f, AWNINGS[(b.seed % 100 + i + 9) % AWNINGS.size])
                        box(0f, -d - 0.8f, 2.6f, 2.75f, w, 0.8f, AWNINGS[b.seed / 7 % AWNINGS.size])
                        val market = b.kind == BuildingKind.MARKET
                        sign(if (market) SIGN_MARKET else b.seed / 3 % SHOP_SIGNS, 3.45f, w * 0.92f, if (market) 1.2f else 0.65f, 0.15f)
                    }
                    BuildingKind.SCHOOL -> {
                        windows(0, glass)
                        sign(SIGN_SCHOOL, b.height - 0.9f, w * 0.7f, 0.8f)
                    }
                    BuildingKind.HOSPITAL -> {
                        windows(0, glass)
                        sign(SIGN_HOSPITAL, b.height - 1.4f, w * 0.7f, 1.2f)
                    }
                    else -> {
                        windows(0, glass)
                        if (b.kind == BuildingKind.APARTMENT) {
                            var y = 3f
                            while (y < b.height - 1f) {
                                box(0f, -d - 0.35f, y, y + 0.18f, w * 0.9f, 0.35f, c(0xFFE7E0D4))
                                y += 3f
                            }
                        }
                    }
                }
            }
        }
    }

    private fun area(a: Area) {
        // Large areas are tiled so that culling by chunk works for them too.
        var x = a.x - a.halfWidth
        while (x < a.x + a.halfWidth - 0.1f) {
            var z = a.z - a.halfDepth
            val x1 = minOf(x + 24f, a.x + a.halfWidth)
            while (z < a.z + a.halfDepth - 0.1f) {
                val z1 = minOf(z + 24f, a.z + a.halfDepth)
                chunk((x + x1) / 2f, (z + z1) / 2f).mesh.flat(x, z, x1, z1, 0.03f, a.color)
                z = z1
            }
            x = x1
        }
    }

    private fun busStop(e: Edge, along: Float) {
        val off = e.kind.width / 2f + 1.2f
        val x = e.a.x + e.dx * along + e.dz * off
        val z = e.a.z + e.dz * along - e.dx * off
        val part = chunk(x, z)
        val m = part.mesh
        m.box(x, z, 2.6f, 2.75f, 3f, 0.9f, c(0xFF1E6FB8), e.dx, e.dz)
        for (s in -1..1 step 2) m.box(x + e.dx * s * 2.8f, z + e.dz * s * 2.8f, 0f, 2.6f, 0.08f, 0.08f, c(0xFF455A64), e.dx, e.dz)
        // The board faces the road.
        part.signs.add(Sign(x, 3.25f, z, -e.dx, -e.dz, 2.2f, 0.45f, SIGN_BUS))
        part.signs.add(Sign(x + e.dz * 0.02f, 3.25f, z - e.dx * 0.02f, e.dx, e.dz, 2.2f, 0.45f, SIGN_BUS))
    }

    /** Electric poles with sagging wires, trees and street vendors. */
    private fun streetFurniture(map: CityMap) {
        for (e in map.edges) {
            var t = 9f
            var i = 0
            var lastX = Float.NaN
            var lastZ = Float.NaN
            while (t < e.length - 4f) {
                val off = e.kind.width / 2f + 1.4f
                val x = e.a.x + e.dx * t - e.dz * off
                val z = e.a.z + e.dz * t + e.dx * off
                val clear = map.offRoad(x, z) > 0.6f
                val m = chunk(x, z).mesh
                if (clear) {
                    m.box(x, z, 0f, 8f, 0.14f, 0.14f, c(0xFF77716A))
                    m.box(x, z, 7.4f, 7.55f, 0.7f, 0.08f, c(0xFF55504A), -e.dz, e.dx)
                    // A tangle of wires to the previous pole
                    if (!lastX.isNaN()) {
                        for (k in 0 until 3) {
                            val y = 7.5f - k * 0.45f
                            val midX = (x + lastX) / 2f
                            val midZ = (z + lastZ) / 2f
                            wire(m, lastX, y, lastZ, midX, y - 0.5f - k * 0.2f, midZ)
                            wire(m, midX, y - 0.5f - k * 0.2f, midZ, x, y, z)
                        }
                    }
                    lastX = x
                    lastZ = z
                } else {
                    lastX = Float.NaN
                }
                // Trees and carts on the opposite side
                val tx = e.a.x + e.dx * (t + 8f) + e.dz * off
                val tz = e.a.z + e.dz * (t + 8f) - e.dx * off
                if (t + 8f < e.length && map.offRoad(tx, tz) > 0.8f) {
                    val n = chunk(tx, tz).mesh
                    if ((e.id + i) % 4 == 2) cart(n, tx, tz, e, (e.id + i)) else tree(n, tx, tz, e.id + i)
                }
                t += 22f
                i++
            }
        }
    }

    private fun wire(m: Mesh, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        m.quad(x0, y0, z0, x1, y1, z1, x1, y1 - 0.06f, z1, x0, y0 - 0.06f, z0, c(0xFF222226))
    }

    private fun tree(m: Mesh, x: Float, z: Float, seed: Int) {
        val h = 2.6f + seed % 4 * 0.5f
        m.box(x, z, 0f, h, 0.18f, 0.18f, c(0xFF6D4A2F))
        val green = if (seed % 3 == 0) c(0xFF2F7D3A) else c(0xFF3F9142)
        m.box(x, z, h, h + 1.6f, 1.5f, 1.5f, green)
        m.box(x, z, h + 1.6f, h + 2.6f, 0.9f, 0.9f, green, 0.7f, 0.7f)
    }

    private fun cart(m: Mesh, x: Float, z: Float, e: Edge, seed: Int) {
        m.box(x, z, 0.5f, 0.95f, 1f, 0.55f, c(0xFF8D5A34), e.dx, e.dz)
        for (i in -2..2) {
            val fruit = if ((seed + i) % 2 == 0) c(0xFFFF8F00) else c(0xFF7CB342)
            m.box(x + e.dx * i * 0.38f, z + e.dz * i * 0.38f, 0.95f, 1.15f, 0.17f, 0.4f, fruit, e.dx, e.dz)
        }
        m.box(x, z, 2.1f, 2.22f, 1.1f, 0.7f, AWNINGS[seed % AWNINGS.size], e.dx, e.dz)
        m.box(x, z, 0.95f, 2.1f, 0.04f, 0.04f, c(0xFF37474F))
    }

    companion object {
        const val SIZE = 80f
        const val SHOP_SIGNS = 9

        /** Text for each signboard, in the order the indexes below refer to. */
        val SIGN_TEXTS = listOf(
            "মুদি দোকান", "ফার্মেসি", "মিষ্টান্ন ভাণ্ডার", "মোবাইল সার্ভিস", "ভাত ঘর রেস্তোরাঁ", "দর্জি ঘর",
            "হার্ডওয়্যার", "সেলুন", "বিকাশ • রিচার্জ", "চা-নাস্তা", "জামে মসজিদ", "সিএনজি ও ফিলিং স্টেশন",
            "আন্তর্জাতিক বিমানবন্দর", "উচ্চ বিদ্যালয় ও কলেজ", "জেনারেল হাসপাতাল", "শপিং কমপ্লেক্স", "বাস স্টপ"
        )
        const val SIGN_TEA = 9
        const val SIGN_MOSQUE = 10
        const val SIGN_FUEL = 11
        const val SIGN_AIRPORT = 12
        const val SIGN_SCHOOL = 13
        const val SIGN_HOSPITAL = 14
        const val SIGN_MARKET = 15
        const val SIGN_BUS = 16

        private val WALLS = intArrayOf(
            c(0xFFE8D9C0), c(0xFFD9A78B), c(0xFFC9D6C4), c(0xFFE6E2DA), c(0xFFC98F6B), c(0xFFB9C7D6), c(0xFFE5C76B), c(0xFFB5655A)
        )
        private val AWNINGS = intArrayOf(c(0xFFC62828), c(0xFF1565C0), c(0xFF2E7D32), c(0xFFEF6C00), c(0xFF6A1B9A))

        private fun c(v: Long) = v.toInt()
    }
}
