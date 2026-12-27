package com.mux.carz.city

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A painted signboard standing on a wall: its centre, the direction it runs, size and which text. */
class Sign(val x: Float, val y: Float, val z: Float, val ux: Float, val uz: Float, val halfWidth: Float, val halfHeight: Float, val text: Int)

/**
 * The fixed scenery cut into square chunks. Nothing is built until asked for, so that only the
 * neighbourhood around the player takes memory.
 */
class CityMeshes(private val map: CityMap) {
    class Chunk(val key: Long, val x: Float, val z: Float) {
        val mesh = Mesh()
        val signs = ArrayList<Sign>()
    }

    class Cell(val key: Long, val x: Float, val z: Float) {
        internal val parts = ArrayList<(Chunk) -> Unit>()
    }

    private val grid = HashMap<Long, Cell>()

    init {
        for (e in map.edges) road(e)
        for (n in map.nodes) junction(n)
        for (b in map.buildings) at(b.x, b.z) { building(it, b) }
        for (a in map.areas) area(a)
        for ((edge, along) in map.busStops) busStop(edge, along)
        for (p in map.pillars) pillar(p)
        metro()
        streetFurniture()
        greenery()
    }

    val cells: Collection<Cell> get() = grid.values

    fun build(cell: Cell): Chunk {
        val chunk = Chunk(cell.key, cell.x, cell.z)
        for (part in cell.parts) part(chunk)
        return chunk
    }

    private fun at(x: Float, z: Float, part: (Chunk) -> Unit) {
        val i = kotlin.math.floor(x / SIZE).toInt()
        val j = kotlin.math.floor(z / SIZE).toInt()
        val key = i * 100_000L + j
        grid.getOrPut(key) { Cell(key, (i + 0.5f) * SIZE, (j + 0.5f) * SIZE) }.parts.add(part)
    }

    private fun road(e: Edge) {
        // Cut into short pieces so each lands in the chunk that draws it.
        val pieces = (e.length / 12f).toInt() + 1
        val step = e.length / pieces
        for (i in 0 until pieces) {
            val x0 = e.a.x + e.dx * step * i
            val z0 = e.a.z + e.dz * step * i
            val x1 = x0 + e.dx * step
            val z1 = z0 + e.dz * step
            at((x0 + x1) / 2f, (z0 + z1) / 2f) {
                if (e.deck) deck(it.mesh, e, i, step, x0, z0, x1, z1)
                else ground(it.mesh, e, i, step, x0, z0, x1, z1)
            }
        }
    }

    private fun ground(m: Mesh, e: Edge, i: Int, step: Float, x0: Float, z0: Float, x1: Float, z1: Float) {
        val w = e.kind.width
        val lane = e.kind == RoadKind.LANE
        val patch = (e.id * 7 + i) % 11
        // Footpath, then the road on top; lanes have only dusty edges.
        m.material = Material.GROUND
        m.strip(x0, z0, x1, z1, w + if (lane) 1.6f else 3.6f, 0.02f, if (lane) c(0xFF9A8468) else c(0xFFB3A596))
        m.material = Material.ASPHALT
        m.strip(x0, z0, x1, z1, w, 0.05f + e.kind.ordinal * -0.004f, if (lane) c(0xFF6D665E) else c(0xFF4A4C53))
        // Patched and broken surface, monsoon puddles
        if (patch == 3) m.tube((x0 + x1) / 2f - e.dz * w * 0.2f, 0.04f, (z0 + z1) / 2f + e.dx * w * 0.2f, (x0 + x1) / 2f - e.dz * w * 0.2f, 0.065f, (z0 + z1) / 2f + e.dx * w * 0.2f, 1.3f, 1.3f, c(0xFF5F503E), 10)
        m.material = Material.GLASS
        if (patch == 8) m.tube((x0 + x1) / 2f + e.dz * w * 0.28f, 0.04f, (z0 + z1) / 2f - e.dx * w * 0.28f, (x0 + x1) / 2f + e.dz * w * 0.28f, 0.066f, (z0 + z1) / 2f - e.dx * w * 0.28f, 1.6f, 1.6f, c(0xFF5F7C92), 12)
        m.material = Material.MATTE
        if (e.kind == RoadKind.MAIN) {
            // Road divider
            m.box((x0 + x1) / 2f, (z0 + z1) / 2f, 0.06f, 0.3f, step / 2f, 0.18f, if (i % 2 == 0) c(0xFFF2C318) else c(0xFF26262A), e.dx, e.dz)
            for (side in -1..1 step 2) {
                val o = side * w / 4f
                m.strip(x0 - e.dz * o, z0 + e.dx * o, x0 + e.dx * step * 0.45f - e.dz * o, z0 + e.dz * step * 0.45f + e.dx * o, 0.18f, 0.07f, c(0xFFD9D6CC))
                val k = side * (w / 2f - 0.25f)
                m.strip(x0 - e.dz * k, z0 + e.dx * k, x1 - e.dz * k, z1 + e.dx * k, 0.16f, 0.07f, c(0xFFD9D6CC))
            }
        } else if (e.kind == RoadKind.STREET) {
            m.strip(x0, z0, x0 + e.dx * step * 0.45f, z0 + e.dz * step * 0.45f, 0.22f, 0.07f, c(0xFFE8E4DA))
            // Open drain beside streets
            val o = w / 2f + 2.1f
            m.strip(x0 + e.dz * o, z0 - e.dx * o, x1 + e.dz * o, z1 - e.dx * o, 0.6f, 0.04f, c(0xFF3C3A33))
        }
    }

    /** A slab of elevated road with its railings and lamp posts. */
    private fun deck(m: Mesh, e: Edge, i: Int, step: Float, x0: Float, z0: Float, x1: Float, z1: Float) {
        val w = e.kind.width
        val y0 = e.yAt(step * i)
        val y1 = e.yAt(step * (i + 1))
        val concrete = c(0xFFB9B6AE)
        m.material = Material.ASPHALT
        m.strip(x0, z0, x1, z1, w, y0 + 0.06f, c(0xFF43454C), y1 + 0.06f)
        m.material = Material.PLASTER
        m.strip(x0, z0, x1, z1, w + 0.9f, y0 - 0.7f, c(0xFF8E8B85), y1 - 0.7f)
        for (side in -1..1 step 2) {
            val ox = -e.dz * side * (w / 2f + 0.3f)
            val oz = e.dx * side * (w / 2f + 0.3f)
            // Outer beam, then the parapet on it
            m.quad(x0 + ox, y0 - 0.7f, z0 + oz, x1 + ox, y1 - 0.7f, z1 + oz, x1 + ox, y1 + 0.75f, z1 + oz, x0 + ox, y0 + 0.75f, z0 + oz, concrete)
            m.tube(x0 + ox, y0 + 0.82f, z0 + oz, x1 + ox, y1 + 0.82f, z1 + oz, 0.13f, 0.13f, if (e.kind == RoadKind.EXPRESS) c(0xFF2F8F5B) else c(0xFF2F6FC2), 6, false)
        }
        m.material = Material.MATTE
        if (e.kind == RoadKind.EXPRESS) {
            m.strip(x0, z0, x1, z1, 0.22f, y0 + 0.09f, c(0xFFF2C318), y1 + 0.09f)
        } else {
            m.strip(x0, z0, x0 + e.dx * step * 0.45f, z0 + e.dz * step * 0.45f, 0.2f, y0 + 0.09f, c(0xFFE8E4DA), y0 + (y1 - y0) * 0.45f + 0.09f)
        }
        if (i % 3 == 1) {
            val px = x0 - e.dz * (w / 2f + 0.2f)
            val pz = z0 + e.dx * (w / 2f + 0.2f)
            m.tube(px, y0, pz, px, y0 + 5.5f, pz, 0.1f, 0.07f, c(0xFF6B7077), 6)
            m.tube(px, y0 + 5.5f, pz, px + e.dz * 1.4f, y0 + 5.8f, pz - e.dx * 1.4f, 0.06f, 0.06f, c(0xFF6B7077), 5)
            m.material = Material.LAMP
            m.ball(px + e.dz * 1.5f, y0 + 5.75f, pz - e.dx * 1.5f, 0.28f, 0.14f, 0.28f, c(0xFFFFE9B0), 8, 4)
            m.material = Material.MATTE
        }
    }

    private fun junction(n: Node) {
        if (n.edges.isEmpty()) return
        at(n.x, n.z) { part ->
            val m = part.mesh
            val widest = n.edges.maxOf { it.kind.width }
            m.material = Material.ASPHALT
            if (n.y > 0.1f) {
                // Fills the wedge where two slabs of an elevated road meet at a bend.
                m.tube(n.x, n.y - 0.68f, n.z, n.x, n.y + 0.055f, n.z, widest / 2f, widest / 2f, c(0xFF43454C), 14)
                return@at
            }
            m.tube(n.x, 0.03f, n.z, n.x, 0.08f, n.z, widest / 2f, widest / 2f, c(0xFF4A4C53), 18)
            m.material = Material.MATTE
            if (!n.signal) return@at
            for (e in n.edges) {
                if (e.deck) continue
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
                // Signal post on the kerb
                val px = n.x + dx * (widest / 2f + 1f) + dz * (e.kind.width / 2f + 0.8f)
                val pz = n.z + dz * (widest / 2f + 1f) - dx * (e.kind.width / 2f + 0.8f)
                if (map.offRoad(px, pz) < 0.3f) continue
                m.tube(px, 0f, pz, px, 4f, pz, 0.11f, 0.09f, c(0xFF33373D), 7)
                m.box(px, pz, 4f, 5.2f, 0.22f, 0.22f, c(0xFF22252A), dx, dz)
                m.material = Material.LAMP
                intArrayOf(c(0xFF4CD964), c(0xFFFFCC00), c(0xFFFF3B30)).forEachIndexed { k, color ->
                    m.ball(px + dx * 0.24f, 4.25f + k * 0.35f, pz + dz * 0.24f, 0.11f, 0.11f, 0.11f, color, 8, 4)
                }
                m.material = Material.MATTE
            }
        }
    }

    private fun pillar(p: Pillar) = at(p.x, p.z) {
        val m = it.mesh
        m.material = Material.PLASTER
        m.tube(p.x, 0f, p.z, p.x, p.height - 0.6f, p.z, 0.62f, 0.55f, c(0xFFB4B0A8), 12)
        m.tube(p.x, p.height - 0.6f, p.z, p.x, p.height, p.z, 0.55f, 1.2f, c(0xFFB4B0A8), 12)
    }

    /** The viaduct over Begum Rokeya Avenue, its two tracks and the stations. */
    private fun metro() {
        val y = CityMap.METRO_HEIGHT
        for (i in 0 until map.metro.size - 1) {
            val (ax, az) = map.metro[i]
            val (bx, bz) = map.metro[i + 1]
            val length = hypot(bx - ax, bz - az)
            val dx = (bx - ax) / length
            val dz = (bz - az) / length
            val pieces = (length / 14f).toInt() + 1
            val step = length / pieces
            for (k in 0 until pieces) {
                val x0 = ax + dx * step * k
                val z0 = az + dz * step * k
                val x1 = x0 + dx * step
                val z1 = z0 + dz * step
                at((x0 + x1) / 2f, (z0 + z1) / 2f) { part ->
                    val m = part.mesh
                    m.material = Material.PLASTER
                    val concrete = c(0xFFC7C3BA)
                    m.strip(x0, z0, x1, z1, 7f, y - 1f, c(0xFF9C988F))
                    m.strip(x0, z0, x1, z1, 7.4f, y, c(0xFF8D8A83))
                    for (side in -1..1 step 2) {
                        val ox = -dz * side * 3.6f
                        val oz = dx * side * 3.6f
                        m.quad(x0 + ox, y - 1f, z0 + oz, x1 + ox, y - 1f, z1 + oz, x1 + ox, y + 0.6f, z1 + oz, x0 + ox, y + 0.6f, z0 + oz, concrete)
                        m.material = Material.MATTE
                        for (rail in floatArrayOf(1.1f, 2.4f)) {
                            val rx = -dz * side * rail
                            val rz = dx * side * rail
                            m.strip(x0 + rx, z0 + rz, x1 + rx, z1 + rz, 0.14f, y + 0.05f, c(0xFF4A4038))
                        }
                        m.material = Material.PLASTER
                    }
                    m.material = Material.MATTE
                }
            }
        }
        for (s in map.stations) at(s.x, s.z) { part ->
            val m = part.mesh
            val nx = -s.uz
            val nz = s.ux
            m.material = Material.PLASTER
            for (side in -1..1 step 2) {
                m.box(s.x + nx * side * 5.4f, s.z + nz * side * 5.4f, y - 1f, y + 0.9f, 22f, 1.8f, c(0xFFD6D2C8), s.ux, s.uz)
                for (k in -3..3) {
                    val px = s.x + s.ux * k * 7f + nx * side * 7f
                    val pz = s.z + s.uz * k * 7f + nz * side * 7f
                    m.tube(px, y + 0.9f, pz, px, y + 5f, pz, 0.14f, 0.14f, c(0xFF5D6B78), 6)
                }
            }
            m.material = Material.PAINT
            // Curved roof in the line's green and cream
            var last = -7.6f
            var lastY = y + 4.8f
            for (k in 1..8) {
                val o = -7.6f + k * 1.9f
                val h = y + 4.8f + 2f * sin(k * 3.14159f / 8f)
                m.quad(
                    s.x - s.ux * 23f + nx * last, lastY, s.z - s.uz * 23f + nz * last,
                    s.x + s.ux * 23f + nx * last, lastY, s.z + s.uz * 23f + nz * last,
                    s.x + s.ux * 23f + nx * o, h, s.z + s.uz * 23f + nz * o,
                    s.x - s.ux * 23f + nx * o, h, s.z - s.uz * 23f + nz * o,
                    if (k % 3 == 0) c(0xFF1F7A55) else c(0xFFE8E4D4)
                )
                last = o
                lastY = h
            }
            m.material = Material.MATTE
            val text = SIGN_STATION + map.stations.indexOf(s)
            for (side in -1..1 step 2) {
                val x = s.x + nx * side * 7.35f
                val z = s.z + nz * side * 7.35f
                // Signs run so that they read correctly from outside.
                part.signs.add(Sign(x, y - 0.05f, z, -s.ux * side, -s.uz * side, 6f, 0.8f, text))
            }
        }
    }

    private fun building(part: Chunk, b: Building) {
        val m = part.mesh
        m.material = Material.PLASTER
        fun box(u: Float, v: Float, y0: Float, y1: Float, hu: Float, hv: Float, color: Int) =
            m.box(b.worldX(u, v), b.worldZ(u, v), y0, y1, hu, hv, color, b.cos, b.sin)
        fun sign(text: Int, y: Float, hw: Float, hh: Float, out: Float = 0.12f) {
            val v = -b.halfDepth - out
            part.signs.add(Sign(b.worldX(0f, v), y, b.worldZ(0f, v), b.cos, b.sin, hw, hh, text))
        }
        /** Rows of framed windows on the road face, with sunshades. */
        fun windows(floor0: Int, lit: Int) {
            val floors = ((b.height - 0.5f) / 3f).toInt()
            val across = (b.halfWidth * 2f / 2.6f).toInt().coerceIn(1, 5)
            for (f in floor0 until floors) for (i in 0 until across) {
                val u = -b.halfWidth + b.halfWidth * 2f * (i + 0.5f) / across
                val y = 1f + f * 3f
                fun pane(half: Float, out: Float, y0: Float, y1: Float, color: Int) {
                    val v = -b.halfDepth - out
                    m.wall(b.worldX(u - half, v), b.worldZ(u - half, v), b.worldX(u + half, v), b.worldZ(u + half, v), y0, y1, color)
                }
                m.material = Material.MATTE
                pane(0.76f, 0.04f, y - 0.1f, y + 1.5f, c(0xFFEDE9E0))
                // About a third of the windows have someone at home.
                m.material = if ((b.seed % 997 + f * 5 + i * 3) % 7 < 2) Material.WINDOW else Material.GLASS
                pane(0.65f, 0.07f, y, y + 1.4f, lit)
                m.material = Material.MATTE
                pane(0.035f, 0.09f, y, y + 1.4f, c(0xFF3A3F47))
                m.quad(
                    b.worldX(u - 0.86f, -b.halfDepth), y + 1.66f, b.worldZ(u - 0.86f, -b.halfDepth),
                    b.worldX(u + 0.86f, -b.halfDepth), y + 1.66f, b.worldZ(u + 0.86f, -b.halfDepth),
                    b.worldX(u + 0.86f, -b.halfDepth - 0.45f), y + 1.52f, b.worldZ(u + 0.86f, -b.halfDepth - 0.45f),
                    b.worldX(u - 0.86f, -b.halfDepth - 0.45f), y + 1.52f, b.worldZ(u - 0.86f, -b.halfDepth - 0.45f), c(0xFFD8D2C6)
                )
                m.material = Material.PLASTER
            }
            // Plainer windows round the sides and back, so no wall is left blank.
            for (f in floor0 until floors) {
                val y = 1f + f * 3f
                m.material = Material.GLASS
                for (face in 0..2) {
                    val half = if (face == 2) b.halfWidth else b.halfDepth
                    val count = (half * 2f / 3.2f).toInt().coerceIn(1, 4)
                    for (i in 0 until count) {
                        val c0 = -half + half * 2f * (i + 0.5f) / count
                        fun px(t: Float) = when (face) {
                            0 -> b.worldX(-b.halfWidth - 0.04f, t)
                            1 -> b.worldX(b.halfWidth + 0.04f, t)
                            else -> b.worldX(t, b.halfDepth + 0.04f)
                        }
                        fun pz(t: Float) = when (face) {
                            0 -> b.worldZ(-b.halfWidth - 0.04f, t)
                            1 -> b.worldZ(b.halfWidth + 0.04f, t)
                            else -> b.worldZ(t, b.halfDepth + 0.04f)
                        }
                        m.material = if ((b.seed % 991 + f * 3 + i + face) % 6 == 0) Material.WINDOW else Material.GLASS
                        m.wall(px(c0 - 0.55f), pz(c0 - 0.55f), px(c0 + 0.55f), pz(c0 + 0.55f), y, y + 1.3f, lit)
                    }
                }
                m.material = Material.PLASTER
            }
        }
        val w = b.halfWidth
        val d = b.halfDepth
        when (b.kind) {
            BuildingKind.TEA_STALL -> {
                box(0f, 0.4f, 0f, 1.1f, w, d * 0.5f, c(0xFF8D5A34))
                for (s in -1..1 step 2) m.tube(b.worldX(s * w, -d * 0.6f), 0f, b.worldZ(s * w, -d * 0.6f), b.worldX(s * w, -d * 0.6f), 2.6f, b.worldZ(s * w, -d * 0.6f), 0.07f, 0.07f, c(0xFF5D4037), 7)
                // Kettle and jars on the counter
                for (i in -1..1) m.ball(b.worldX(i * 0.8f, -0.1f), 1.3f, b.worldZ(i * 0.8f, -0.1f), 0.22f, 0.24f, 0.22f, if (i == 0) c(0xFFB0B8C0) else c(0xFFD9A441))
                box(0f, d * 0.6f, 0f, 2.4f, w, 0.15f, c(0xFF2F7D6D))
                box(0f, -0.2f, 2.6f, 2.75f, w + 0.4f, d + 0.4f, c(0xFF9AA5AD))
                sign(SIGN_TEA, 3.2f, w, 0.45f, 0.3f)
            }
            BuildingKind.MOSQUE -> {
                val green = c(0xFF2E9E6B)
                box(0f, 0f, 0f, b.height, w, d, c(0xFFF3EFE0))
                box(0f, 0f, b.height, b.height + 0.5f, w + 0.3f, d + 0.3f, green)
                m.material = Material.PAINT
                val r = minOf(w, d) * 0.55f
                m.tube(b.x, b.height + 0.5f, b.z, b.x, b.height + 1.6f, b.z, r, r, c(0xFFE7E2D0), 18)
                m.ball(b.x, b.height + 1.6f, b.z, r, r * 1.1f, r, green, 18, 7, true)
                m.tube(b.x, b.height + 1.6f + r, b.z, b.x, b.height + 3.6f + r, b.z, 0.08f, 0.04f, c(0xFFD4AF37), 6)
                m.ball(b.x, b.height + 3.7f + r, b.z, 0.22f, 0.22f, 0.22f, c(0xFFD4AF37), 8, 4)
                for (su in -1..1 step 2) for (sv in -1..1 step 2) {
                    val x = b.worldX(su * (w - 0.8f), sv * (d - 0.8f))
                    val z = b.worldZ(su * (w - 0.8f), sv * (d - 0.8f))
                    m.tube(x, 0f, z, x, b.height + 9f, z, 0.75f, 0.55f, c(0xFFEDE7D3), 10)
                    m.tube(x, b.height + 5.6f, z, x, b.height + 6f, z, 1f, 1f, green, 12)
                    m.ball(x, b.height + 9f, z, 0.68f, 1.1f, 0.68f, green, 10, 5, true)
                }
                m.material = Material.PLASTER
                windows(0, c(0xFF2F6F57))
                sign(SIGN_MOSQUE, b.height - 1.2f, w * 0.7f, 0.9f)
            }
            BuildingKind.FUEL -> {
                box(0f, d * 0.6f, 0f, 3.5f, w * 0.5f, d * 0.35f, c(0xFFEDEDED))
                box(0f, -d * 0.3f, 4.6f, 5.3f, w, d * 0.6f, c(0xFFD32F2F))
                for (s in -1..1 step 2) box(s * w * 0.6f, -d * 0.3f, 0f, 4.6f, 0.2f, 0.2f, c(0xFFCFD8DC))
                m.material = Material.PAINT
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
                // A plinth, a cornice and the round plastic tank
                box(0f, 0f, 0f, 0.5f, w + 0.12f, d + 0.12f, c(0xFF8C8479))
                box(0f, -d - 0.08f, b.height - 0.25f, b.height, w + 0.1f, 0.14f, c(0xFFF0EBDF))
                val tankX = b.worldX(w * 0.4f, d * 0.3f)
                val tankZ = b.worldZ(w * 0.4f, d * 0.3f)
                val tank = if (b.seed % 2 == 0) c(0xFF222428) else c(0xFF2F6FC2)
                m.tube(tankX, b.height, tankZ, tankX, b.height + 1.5f, tankZ, 0.9f, 0.9f, tank, 12)
                m.ball(tankX, b.height + 1.5f, tankZ, 0.9f, 0.35f, 0.9f, tank, 12, 3, true)
                val glass = if (b.seed % 5 == 0) c(0xFF7FA8C4) else c(0xFF44586B)
                when (b.kind) {
                    BuildingKind.SHOP, BuildingKind.MARKET -> {
                        windows(1, glass)
                        // Open shopfront, goods and awning
                        val v = -d - 0.05f
                        m.wall(b.worldX(-w * 0.85f, v), b.worldZ(-w * 0.85f, v), b.worldX(w * 0.85f, v), b.worldZ(w * 0.85f, v), 0f, 2.5f, c(0xFF3A2E28))
                        for (i in -3..3) for (shelf in 0..1) {
                            m.ball(b.worldX(i * w * 0.22f, v - 0.12f), 1.25f + shelf * 0.6f, b.worldZ(i * w * 0.22f, v - 0.12f), 0.11f, 0.14f, 0.11f, CRATES[(b.seed % 89 + i + shelf * 2 + 10) % CRATES.size], 6, 4)
                        }
                        for (i in -2..2) box(i * w * 0.3f, -d - 0.45f, 0f, 0.5f + (b.seed % 7 + i + 2) % 3 * 0.12f, w * 0.09f, 0.25f, CRATES[(b.seed % 100 + i + 9) % CRATES.size])
                        box(0f, -d - 0.8f, 2.6f, 2.75f, w, 0.8f, AWNINGS[b.seed / 7 % AWNINGS.size])
                        val market = b.kind == BuildingKind.MARKET
                        sign(if (market) SIGN_MARKET else b.seed / 3 % SHOP_SIGNS, 3.45f, w * 0.92f, if (market) 1.2f else 0.65f, 0.15f)
                    }
                    BuildingKind.TOWER -> {
                        // Glass curtain wall with floor bands
                        m.material = Material.GLASS
                        val v = -d - 0.05f
                        m.wall(b.worldX(-w * 0.92f, v), b.worldZ(-w * 0.92f, v), b.worldX(w * 0.92f, v), b.worldZ(w * 0.92f, v), 0.6f, b.height - 0.6f, if (b.seed % 2 == 0) c(0xFF4F7E9E) else c(0xFF3F6E6A))
                        m.material = Material.PLASTER
                        var y = 3.5f
                        while (y < b.height - 1f) {
                            box(0f, -d - 0.1f, y, y + 0.14f, w * 0.94f, 0.08f, c(0xFFCDD6DD))
                            y += 3.5f
                        }
                        for (i in -2..2) box(i * w * 0.46f, -d - 0.12f, 0f, b.height, 0.09f, 0.09f, walls)
                        m.tube(b.x, b.height, b.z, b.x, b.height + 6f, b.z, 0.12f, 0.04f, c(0xFFB0B6BD), 6)
                    }
                    BuildingKind.FACTORY -> {
                        // Saw-tooth sheds, shutters and a chimney
                        var u = -w + 1.6f
                        while (u < w - 0.5f) {
                            box(u, 0f, b.height, b.height + 1f, 1.1f, d * 0.95f, c(0xFF8796A5))
                            u += 3.4f
                        }
                        val v = -d - 0.05f
                        m.wall(b.worldX(-w * 0.4f, v), b.worldZ(-w * 0.4f, v), b.worldX(w * 0.4f, v), b.worldZ(w * 0.4f, v), 0f, 3.2f, c(0xFF55606B))
                        windows(1, glass)
                        val cx = b.worldX(-w * 0.6f, d * 0.5f)
                        val cz = b.worldZ(-w * 0.6f, d * 0.5f)
                        m.tube(cx, b.height, cz, cx, b.height + 9f, cz, 0.8f, 0.6f, c(0xFFA4553F), 10)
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
                val x0 = x
                val z0 = z
                at((x + x1) / 2f, (z + z1) / 2f) {
                    it.mesh.material = if (a.solid) Material.GLASS else Material.GROUND
                    it.mesh.flat(x0, z0, x1, z1, 0.03f, a.color)
                    it.mesh.material = Material.MATTE
                }
                z = z1
            }
            x = x1
        }
    }

    private fun busStop(e: Edge, along: Float) {
        val off = e.kind.width / 2f + 1.2f
        val x = e.a.x + e.dx * along + e.dz * off
        val z = e.a.z + e.dz * along - e.dx * off
        at(x, z) { part ->
            val m = part.mesh
            m.material = Material.PAINT
            m.box(x, z, 2.6f, 2.75f, 3f, 0.9f, c(0xFF1E6FB8), e.dx, e.dz)
            for (s in -1..1 step 2) {
                val px = x + e.dx * s * 2.8f
                val pz = z + e.dz * s * 2.8f
                m.tube(px, 0f, pz, px, 2.6f, pz, 0.08f, 0.08f, c(0xFF455A64), 7)
            }
            m.box(x, z, 0.45f, 0.55f, 2.4f, 0.25f, c(0xFF8D5A34), e.dx, e.dz)
            m.material = Material.MATTE
            // The board faces the road.
            part.signs.add(Sign(x, 3.25f, z, -e.dx, -e.dz, 2.2f, 0.45f, SIGN_BUS))
            part.signs.add(Sign(x + e.dz * 0.02f, 3.25f, z - e.dx * 0.02f, e.dx, e.dz, 2.2f, 0.45f, SIGN_BUS))
        }
    }

    /** Electric poles with sagging wires, trees and street vendors. */
    private fun streetFurniture() {
        for (e in map.edges) {
            if (e.deck) continue
            var t = 9f
            var i = 0
            var lastX = Float.NaN
            var lastZ = Float.NaN
            while (t < e.length - 4f) {
                val off = e.kind.width / 2f + 1.4f
                val x = e.a.x + e.dx * t - e.dz * off
                val z = e.a.z + e.dz * t + e.dx * off
                if (map.offRoad(x, z) > 0.6f) {
                    val fromX = lastX
                    val fromZ = lastZ
                    val lamp = e.kind == RoadKind.MAIN && i % 2 == 0
                    at(x, z) { pole(it.mesh, e, x, z, fromX, fromZ, lamp) }
                    lastX = x
                    lastZ = z
                } else {
                    lastX = Float.NaN
                }
                // Trees and carts on the opposite side
                val tx = e.a.x + e.dx * (t + 8f) + e.dz * off
                val tz = e.a.z + e.dz * (t + 8f) - e.dx * off
                if (t + 8f < e.length && map.offRoad(tx, tz) > 0.8f) {
                    val seed = e.id + i
                    at(tx, tz) { if (seed % 4 == 2) cart(it.mesh, tx, tz, e, seed) else tree(it.mesh, tx, tz, seed) }
                }
                t += 22f
                i++
            }
        }
    }

    /** Trees and bushes over the open land between the roads. */
    private fun greenery() {
        val minX = map.nodes.minOf { it.x } - 40f
        val maxX = map.nodes.maxOf { it.x } + 40f
        val minZ = map.nodes.minOf { it.z } - 40f
        val maxZ = map.nodes.maxOf { it.z } + 40f
        var gx = minX
        var i = 0
        while (gx < maxX) {
            var gz = minZ
            while (gz < maxZ) {
                i++
                val x = gx + (i * 37 % 19) - 9f
                val z = gz + (i * 53 % 23) - 11f
                gz += 24f
                if (map.edgeGrid.around(x, z, 70f).isEmpty() || map.offRoad(x, z) < 6f) continue
                if (map.buildingGrid.at(x, z).any { hypot(it.x - x, it.z - z) < it.radius + 2.5f }) continue
                if (map.areas.any { kotlin.math.abs(x - it.x) < it.halfWidth + 2f && kotlin.math.abs(z - it.z) < it.halfDepth + 2f }) continue
                val seed = i
                at(x, z) { grove(it.mesh, x, z, seed) }
            }
            gx += 24f
        }
    }

    private fun grove(m: Mesh, x: Float, z: Float, seed: Int) {
        val h = 1.6f + seed % 5 * 0.5f
        val green = intArrayOf(c(0xFF2F7D3A), c(0xFF3F9142), c(0xFF54994A))[seed % 3]
        m.tube(x, 0f, z, x, h, z, 0.2f, 0.12f, c(0xFF6D4A2F), 5, false)
        m.material = Material.LEAVES
        m.ball(x, h + 1f, z, 1.7f, 1.4f, 1.7f, green, 7, 4)
        m.ball(x + 2.2f, 0.5f, z + 1.4f, 1.1f, 0.8f, 1.1f, green, 6, 3, true)
        m.material = Material.MATTE
    }

    private fun pole(m: Mesh, e: Edge, x: Float, z: Float, lastX: Float, lastZ: Float, lamp: Boolean) {
        m.tube(x, 0f, z, x, 8f, z, 0.17f, 0.11f, c(0xFF77716A), 8)
        m.box(x, z, 7.4f, 7.55f, 0.7f, 0.08f, c(0xFF55504A), -e.dz, e.dx)
        if (lamp) {
            // Arm reaching over the road
            val hx = x + e.dz * 1.8f
            val hz = z - e.dx * 1.8f
            m.tube(x, 6.2f, z, hx, 6.6f, hz, 0.06f, 0.05f, c(0xFF55504A), 6)
            m.material = Material.LAMP
            m.ball(hx, 6.52f, hz, 0.28f, 0.13f, 0.28f, c(0xFFFFE9B0), 8, 4)
            m.material = Material.MATTE
        }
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
    }

    private fun wire(m: Mesh, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        m.quad(x0, y0, z0, x1, y1, z1, x1, y1 - 0.05f, z1, x0, y0 - 0.05f, z0, c(0xFF222226))
    }

    private fun tree(m: Mesh, x: Float, z: Float, seed: Int) {
        val h = 2.6f + seed % 4 * 0.5f
        val bark = c(0xFF6D4A2F)
        val green = if (seed % 3 == 0) c(0xFF2F7D3A) else c(0xFF3F9142)
        m.tube(x, 0f, z, x, h, z, 0.24f, 0.14f, bark, 8)
        if (seed % 7 == 4) {
            // Coconut palm
            m.tube(x, h, z, x + 0.3f, h + 3f, z, 0.14f, 0.11f, bark, 8)
            m.material = Material.LEAVES
            for (k in 0 until 6) {
                val a = k * 1.047f + seed
                val ex = x + 0.3f + cos(a) * 2.4f
                val ez = z + sin(a) * 2.4f
                m.quad(x + 0.3f, h + 3f, z, (x + 0.3f + ex) / 2f - sin(a) * 0.5f, h + 3.5f, (z + ez) / 2f + cos(a) * 0.5f, ex, h + 2.3f, ez, (x + 0.3f + ex) / 2f + sin(a) * 0.5f, h + 3.5f, (z + ez) / 2f - cos(a) * 0.5f, green)
            }
            m.material = Material.MATTE
            return
        }
        for (k in 0 until 3) m.tube(x, h - 0.5f, z, x + cos(k * 2.1f) * 0.8f, h + 0.7f, z + sin(k * 2.1f) * 0.8f, 0.09f, 0.05f, bark, 5, false)
        m.material = Material.LEAVES
        m.ball(x, h + 1.3f, z, 1.5f, 1.25f, 1.5f, green, 9, 5)
        m.ball(x + 0.9f, h + 0.8f, z + 0.3f, 1f, 0.85f, 1f, green, 8, 4)
        m.ball(x - 0.8f, h + 0.9f, z - 0.5f, 1.05f, 0.9f, 1.05f, green, 8, 4)
        m.ball(x + 0.1f, h + 2.2f, z - 0.2f, 0.9f, 0.8f, 0.9f, green, 8, 4)
        // Krishnachura in flower here and there
        if (seed % 11 == 5) for (k in 0 until 5) m.ball(x + cos(k * 1.3f) * 1.1f, h + 1.8f + k % 2 * 0.4f, z + sin(k * 1.3f) * 1.1f, 0.45f, 0.3f, 0.45f, c(0xFFE0452B), 6, 4)
        m.material = Material.MATTE
    }

    private fun cart(m: Mesh, x: Float, z: Float, e: Edge, seed: Int) {
        m.box(x, z, 0.5f, 0.95f, 1f, 0.55f, c(0xFF8D5A34), e.dx, e.dz)
        for (i in -2..2) for (j in -1..1 step 2) {
            val fruit = if ((seed + i) % 2 == 0) c(0xFFFF8F00) else c(0xFF7CB342)
            m.ball(x + e.dx * i * 0.38f - e.dz * j * 0.18f, 1.04f, z + e.dz * i * 0.38f + e.dx * j * 0.18f, 0.17f, 0.15f, 0.17f, fruit, 7, 4)
        }
        for (side in -1..1 step 2) {
            val wx = x - e.dz * side * 0.62f
            val wz = z + e.dx * side * 0.62f
            m.tube(wx - e.dz * 0.04f, 0.34f, wz + e.dx * 0.04f, wx + e.dz * 0.04f, 0.34f, wz - e.dx * 0.04f, 0.34f, 0.34f, c(0xFF22252A), 12)
        }
        m.tube(x, 0.95f, z, x, 2.15f, z, 0.04f, 0.04f, c(0xFF37474F), 6)
        m.material = Material.PAINT
        m.tube(x, 2.05f, z, x, 2.55f, z, 1.2f, 0.05f, AWNINGS[seed % AWNINGS.size], 12, false)
        m.material = Material.MATTE
    }

    /** One metro carriage, centred on its own origin and running along +z. */
    fun trainCar(front: Boolean): Mesh = Mesh().apply {
        material = Material.PAINT
        loft(listOf(Section(-6.6f, 0.5f, 3.3f, 1.3f, 1.15f), Section(-6.2f, 0.35f, 3.6f, 1.45f, 1.3f), Section(6.2f, 0.35f, 3.6f, 1.45f, 1.3f), Section(6.6f, 0.5f, 3.3f, 1.3f, 1.15f)), c(0xFFE9EDF0), 5f)
        for (side in -1..1 step 2) box(side * 1.47f, 0f, 0.95f, 1.25f, 0.02f, 6.1f, c(0xFF1F8A5B))
        box(0f, 0f, 3.6f, 3.75f, 0.7f, 5f, c(0xFF8A939C))
        material = Material.WINDOW
        for (side in -1..1 step 2) for (k in -2..2) box(side * 1.475f, k * 2.4f, 1.6f, 2.7f, 0.015f, 0.85f, c(0xFF2C4A60))
        if (front) box(0f, 6.62f, 1.6f, 2.8f, 0.95f, 0.02f, c(0xFF22384A))
        material = Material.MATTE
        for (z in floatArrayOf(-4.2f, 4.2f)) box(0f, z, 0f, 0.45f, 1.1f, 1f, c(0xFF2B2F35))
    }

    companion object {
        const val SIZE = 90f
        const val SHOP_SIGNS = 9

        /** Text for each signboard, in the order the indexes below refer to. */
        val SIGN_TEXTS = listOf(
            "মুদি দোকান", "ফার্মেসি", "মিষ্টান্ন ভাণ্ডার", "মোবাইল সার্ভিস", "ভাত ঘর রেস্তোরাঁ", "দর্জি ঘর",
            "হার্ডওয়্যার", "সেলুন", "বিকাশ • রিচার্জ", "চা-নাস্তা", "জামে মসজিদ", "সিএনজি ও ফিলিং স্টেশন",
            "আন্তর্জাতিক বিমানবন্দর", "উচ্চ বিদ্যালয় ও কলেজ", "জেনারেল হাসপাতাল", "শপিং কমপ্লেক্স", "বাস স্টপ",
            // Metro stations, in the order of DhakaLayout's list
            "উত্তরা উত্তর", "উত্তরা সেন্টার", "উত্তরা দক্ষিণ", "পল্লবী", "মিরপুর ১১", "মিরপুর ১০", "কাজীপাড়া",
            "শেওড়াপাড়া", "আগারগাঁও", "বিজয় সরণি", "ফার্মগেট", "কারওয়ান বাজার"
        )
        const val SIGN_TEA = 9
        const val SIGN_MOSQUE = 10
        const val SIGN_FUEL = 11
        const val SIGN_AIRPORT = 12
        const val SIGN_SCHOOL = 13
        const val SIGN_HOSPITAL = 14
        const val SIGN_MARKET = 15
        const val SIGN_BUS = 16
        const val SIGN_STATION = 17

        private val WALLS = intArrayOf(
            c(0xFFE8D9C0), c(0xFFD9A78B), c(0xFFC9D6C4), c(0xFFE6E2DA), c(0xFFC98F6B), c(0xFFB9C7D6), c(0xFFE5C76B), c(0xFFB5655A)
        )
        private val CRATES = intArrayOf(c(0xFFB08A5A), c(0xFF9C6B42), c(0xFFC9B38A), c(0xFF7E8C6A), c(0xFFA8564A))
        private val AWNINGS = intArrayOf(c(0xFFC62828), c(0xFF1565C0), c(0xFF2E7D32), c(0xFFEF6C00), c(0xFF6A1B9A))

        private fun c(v: Long) = v.toInt()
    }
}
