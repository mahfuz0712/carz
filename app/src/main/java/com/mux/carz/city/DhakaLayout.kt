package com.mux.carz.city

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A shrunken Dhaka. The places and main corridors sit roughly where they do in the real city,
 * from Gazipur down through Uttara, the airport and Mirpur to Tejgaon and Moghbazar, at about a
 * sixth of the distance. Side streets are invented; none of this is surveyed map data.
 */
object DhakaLayout {
    private class Line(val kind: RoadKind, val points: List<FloatArray>)

    private fun road(kind: RoadKind, vararg p: Int) = Line(kind, (0 until p.size / 2).map { floatArrayOf(p[it * 2].toFloat(), p[it * 2 + 1].toFloat(), 0f) })

    /** Elevated: x, z, height triples. Ends at height 0 must sit on a ground road point. */
    private fun raised(kind: RoadKind, vararg p: Int) = Line(kind, (0 until p.size / 3).map { floatArrayOf(p[it * 3].toFloat(), p[it * 3 + 1].toFloat(), p[it * 3 + 2].toFloat()) })

    private fun mainRoads() = listOf(
        // Begum Rokeya Avenue: Pallabi - Mirpur 10 - Agargaon - Farmgate - Karwan Bazar
        road(RoadKind.MAIN, -70, -560, -70, -350, -55, -220, 0, 0, 70, 180, 100, 320, 190, 550, 300, 760, 340, 925, 410, 1060, 430, 1200),
        // Pallabi to Uttara
        road(RoadKind.MAIN, -70, -560, -60, -800, -20, -980, 80, -1150, 360, -1260),
        // Airport Road: Gazipur - Tongi - Uttara - Airport - Kuril - Banani - Mohakhali - Farmgate
        road(RoadKind.MAIN, 560, -2500, 520, -2150, 450, -1700, 400, -1480, 360, -1260, 420, -1050, 530, -700, 640, -450, 700, -250, 620, 0, 560, 220, 540, 540, 470, 700, 340, 925),
        // Tejgaon and Moghbazar
        road(RoadKind.MAIN, 540, 540, 500, 815, 555, 943, 610, 1070, 640, 1220),
        road(RoadKind.MAIN, 410, 1060, 610, 1070, 760, 1080, 900, 1085),
        // Mirpur 1 - Mirpur 10 - Mirpur 14
        road(RoadKind.MAIN, -420, 30, -250, 42, 0, 0, 120, 40, 310, 130),
        // Bhashantek, Cantonment and Banani links
        road(RoadKind.STREET, 310, 130, 360, 0, 390, -130, 430, -330, 640, -450),
        road(RoadKind.STREET, 310, 130, 430, 190, 560, 220),
        road(RoadKind.STREET, 190, 550, 400, 538, 540, 540, 680, 545, 800, 560),
        // Spine streets that tie each neighbourhood to the main road beside it
        road(RoadKind.STREET, -380, -180, -30, -180),   // Mirpur
        road(RoadKind.STREET, -342, 188, 100, 188),     // Kazipara
        road(RoadKind.STREET, 118, -150, 410, -150),    // Bhashantek
        road(RoadKind.STREET, 78, -1420, 420, -1420),   // Uttara west sectors
        road(RoadKind.STREET, 340, -1230, 664, -1230),  // Uttara east sectors
        road(RoadKind.STREET, 238, -2330, 794, -2330),  // Gazipur
        road(RoadKind.STREET, 358, 372, 580, 372),      // Banani
        road(RoadKind.STREET, 348, 700, 540, 700),      // Tejgaon
        road(RoadKind.STREET, 600, 1196, 872, 1196),    // Moghbazar
        // Airport approach
        road(RoadKind.STREET, 530, -700, 700, -720, 830, -720, 850, -620),
    )

    private fun elevated() = listOf(
        // Dhaka Elevated Expressway: Airport - Kuril - Banani - Mohakhali - Tejgaon
        raised(RoadKind.EXPRESS, 530, -700, 0, 580, -640, 5, 640, -570, 10, 800, -420, 10, 820, -250, 10, 720, 0, 10, 660, 220, 10, 665, 540, 10, 625, 720, 10, 590, 850, 6, 555, 943, 0),
        // Mohakhali flyover
        raised(RoadKind.FLYOVER, 400, 538, 0, 440, 505, 4, 490, 492, 8, 590, 492, 8, 640, 505, 4, 680, 545, 0),
        // Moghbazar flyover
        raised(RoadKind.FLYOVER, 410, 1060, 0, 450, 1032, 4, 505, 1022, 8, 610, 1022, 8, 715, 1030, 4, 760, 1080, 0),
        // Cantonment - Airport Road flyover
        raised(RoadKind.FLYOVER, 390, -130, 0, 450, -160, 4, 520, -200, 8, 620, -225, 8, 700, -250, 0),
        // Kuril flyover loop
        raised(RoadKind.FLYOVER, 700, -250, 0, 750, -290, 4, 765, -350, 8, 735, -405, 8, 690, -440, 4, 640, -450, 0),
    )

    /** A patch of neighbourhood streets that wander a little instead of making a perfect grid. */
    private fun quarter(x0: Int, z0: Int, x1: Int, z1: Int, spacing: Int, kind: RoadKind): List<Line> {
        val lines = ArrayList<Line>()
        fun wobble(a: Int, b: Int) = (sin((a * 0.37f + b * 0.61f)) * spacing * 0.16f).toInt()
        var x = x0
        while (x <= x1) {
            val points = ArrayList<FloatArray>()
            var z = z0 - 12
            while (z < z1 + 12) {
                points.add(floatArrayOf((x + wobble(x, z)).toFloat(), z.toFloat(), 0f))
                z += spacing
            }
            points.add(floatArrayOf((x + wobble(x, z1)).toFloat(), z1 + 12f, 0f))
            lines.add(Line(if ((x - x0) / spacing % 3 == 1) RoadKind.STREET else kind, points))
            x += spacing
        }
        var z = z0
        while (z <= z1) {
            val points = ArrayList<FloatArray>()
            var at = x0 - 12
            while (at < x1 + 12) {
                points.add(floatArrayOf(at.toFloat(), (z + wobble(z, at)).toFloat(), 0f))
                at += spacing
            }
            points.add(floatArrayOf(x1 + 12f, (z + wobble(z, x1)).toFloat(), 0f))
            lines.add(Line(kind, points))
            z += spacing
        }
        return lines
    }

    private fun quarters() =
        quarter(-360, -300, -130, -60, 76, RoadKind.LANE) +      // Mirpur
            quarter(-330, 100, -40, 330, 88, RoadKind.LANE) +    // Kazipara west
            quarter(130, -260, 330, -40, 66, RoadKind.LANE) +    // Bhashantek and Dewanpara
            quarter(90, -1500, 300, -1340, 72, RoadKind.STREET) + // Uttara sectors
            quarter(440, -1400, 650, -1150, 84, RoadKind.STREET) +
            quarter(250, -2420, 480, -2250, 80, RoadKind.LANE) +  // Gazipur
            quarter(600, -2320, 780, -2150, 80, RoadKind.LANE) +
            quarter(370, 300, 490, 450, 66, RoadKind.STREET) +    // Banani
            quarter(360, 640, 450, 760, 62, RoadKind.LANE) +      // Tejgaon
            quarter(660, 1130, 860, 1260, 66, RoadKind.LANE)      // Moghbazar

    /** Places where two ground roads cross become junctions. */
    private fun split(lines: List<Line>): List<Line> {
        val segments = lines.flatMap { line -> (0 until line.points.size - 1).map { line.points[it] to line.points[it + 1] } }
        return lines.map { line ->
            val out = ArrayList<FloatArray>()
            for (i in 0 until line.points.size - 1) {
                val p = line.points[i]
                val q = line.points[i + 1]
                out.add(p)
                if (p[2] > 0f || q[2] > 0f) continue
                val cuts = ArrayList<Pair<Float, FloatArray>>()
                for ((r, s) in segments) {
                    if (r[2] > 0f || s[2] > 0f) continue
                    val d = (q[0] - p[0]) * (s[1] - r[1]) - (q[1] - p[1]) * (s[0] - r[0])
                    if (abs(d) < 1e-3f) continue
                    val t = ((r[0] - p[0]) * (s[1] - r[1]) - (r[1] - p[1]) * (s[0] - r[0])) / d
                    val u = ((r[0] - p[0]) * (q[1] - p[1]) - (r[1] - p[1]) * (q[0] - p[0])) / d
                    if (t <= 0.001f || t >= 0.999f || u < -0.001f || u > 1.001f) continue
                    // Where the other road only touches with its end, use that very point. A true
                    // crossing is rounded, so that both roads arrive at the same one.
                    val at = when {
                        u < 0.001f -> r
                        u > 0.999f -> s
                        else -> floatArrayOf(Math.round((p[0] + (q[0] - p[0]) * t) / 2f) * 2f, Math.round((p[1] + (q[1] - p[1]) * t) / 2f) * 2f, 0f)
                    }
                    cuts.add(t to at)
                }
                cuts.sortBy { it.first }
                for (cut in cuts) out.add(cut.second)
            }
            out.add(line.points.last())
            Line(line.kind, out)
        }
    }

    private val stationNames = listOf(
        Triple("উত্তরা উত্তর", 80, -1150), Triple("উত্তরা সেন্টার", -20, -980), Triple("উত্তরা দক্ষিণ", -60, -800),
        Triple("পল্লবী", -70, -350), Triple("মিরপুর ১১", -55, -220), Triple("মিরপুর ১০", 0, 0), Triple("কাজীপাড়া", 70, 180),
        Triple("শেওড়াপাড়া", 100, 320), Triple("আগারগাঁও", 190, 550), Triple("বিজয় সরণি", 300, 760),
        Triple("ফার্মগেট", 340, 925), Triple("কারওয়ান বাজার", 410, 1060)
    )

    private val metroLine = listOf(
        80 to -1150, -20 to -980, -60 to -800, -70 to -560, -70 to -350, -55 to -220, 0 to 0, 70 to 180,
        100 to 320, 190 to 550, 300 to 760, 340 to 925, 410 to 1060, 430 to 1200
    ).map { it.first.toFloat() to it.second.toFloat() }

    fun build(): CityMap {
        val nodes = ArrayList<Node>()
        val edges = ArrayList<Edge>()
        val index = HashMap<String, Node>()
        val joined = HashSet<Long>()
        fun node(p: FloatArray) = index.getOrPut("${p[0].toInt()},${p[1].toInt()},${p[2].toInt()}") {
            Node(nodes.size, p[0], p[1], p[2]).also { nodes.add(it) }
        }
        // Main roads come first, so they win where two lines share a stretch.
        for (line in split(mainRoads() + quarters()) + elevated()) {
            for (i in 0 until line.points.size - 1) {
                val a = node(line.points[i])
                val b = node(line.points[i + 1])
                if (a === b) continue
                if (!joined.add(minOf(a.id, b.id) * 1_000_000L + maxOf(a.id, b.id))) continue
                val e = Edge(edges.size, a, b, line.kind)
                edges.add(e)
                a.edges.add(e)
                b.edges.add(e)
            }
        }
        for (n in nodes) n.signal = n.y == 0f && n.edges.size >= 3 && n.edges.count { it.kind == RoadKind.MAIN } >= 2

        val areas = listOf(
            Area(215f, -175f, 16f, 14f, 0xFF3E7C91.toInt(), true),      // Bhashantek pond
            Area(230f, 330f, 60f, 70f, 0xFF5E9E46.toInt(), false),      // Agargaon grounds
            Area(1010f, -760f, 46f, 420f, 0xFF4A4D55.toInt(), false),   // runway
            Area(930f, -760f, 22f, 420f, 0xFF5A5E66.toInt(), false),    // taxiway
            Area(780f, 870f, 90f, 90f, 0xFF3E7C91.toInt(), true),       // Hatirjheel
            Area(-220f, -900f, 90f, 130f, 0xFF4F9A4A.toInt(), false),   // Diabari fields
            Area(-330f, -1000f, 50f, 200f, 0xFF3E7C91.toInt(), true),   // Turag river
        )
        val zones = listOf(
            Zone("GAZIPUR CHOWRASTA", 560f, -2450f), Zone("GAZIPUR", 420f, -2250f), Zone("TONGI", 450f, -1680f),
            Zone("ABDULLAHPUR", 400f, -1470f), Zone("UTTARA", 350f, -1270f), Zone("DIABARI", -20f, -1000f),
            Zone("AIRPORT", 700f, -740f), Zone("KHILKHET", 640f, -470f), Zone("KURIL", 700f, -260f),
            Zone("PALLABI", -70f, -420f), Zone("MIRPUR 11", -55f, -220f), Zone("MIRPUR 10", 0f, 0f), Zone("MIRPUR 1", -350f, 40f),
            Zone("MIRPUR 14", 300f, 120f), Zone("BHASHANTEK", 390f, -150f), Zone("DEWANPARA", 220f, -90f),
            Zone("KAZIPARA", 80f, 190f), Zone("SHEWRAPARA", 100f, 330f), Zone("AGARGAON", 200f, 540f),
            Zone("BANANI", 530f, 260f), Zone("MOHAKHALI", 550f, 540f), Zone("TEJGAON", 500f, 820f),
            Zone("BIJOY SARANI", 300f, 760f), Zone("FARMGATE", 340f, 930f), Zone("KARWAN BAZAR", 420f, 1070f),
            Zone("MOGHBAZAR", 640f, 1080f)
        )
        val busStops = edges.filter { it.kind == RoadKind.MAIN && !it.deck && it.length > 90f }
            .filterIndexed { i, _ -> i % 2 == 0 }.map { it to it.length * 0.35f }
        val stations = stationNames.map { (name, x, z) ->
            val i = metroLine.indices.minByOrNull { hypot(metroLine[it].first - x, metroLine[it].second - z) }!!
            val a = metroLine[maxOf(0, i - 1)]
            val b = metroLine[minOf(metroLine.size - 1, i + 1)]
            val length = hypot(b.first - a.first, b.second - a.second)
            Station(name, x.toFloat(), z.toFloat(), (b.first - a.first) / length, (b.second - a.second) / length)
        }
        val pillars = pillars(edges)
        return CityMap(nodes, edges, buildings(edges, areas, pillars), areas, zones, busStops, metroLine, stations, pillars)
    }

    private fun pillars(edges: List<Edge>): List<Pillar> {
        val out = ArrayList<Pillar>()
        fun clearOfRoads(x: Float, z: Float) = edges.none { !it.deck && it.distanceTo(x, z) < it.kind.width / 2f + 0.8f }
        // Metro columns stand on the road divider, away from junctions.
        for (i in 0 until metroLine.size - 1) {
            val (ax, az) = metroLine[i]
            val (bx, bz) = metroLine[i + 1]
            val length = hypot(bx - ax, bz - az)
            var t = 14f
            while (t < length - 10f) {
                val x = ax + (bx - ax) * t / length
                val z = az + (bz - az) * t / length
                val crossing = edges.any { e ->
                    !e.deck && e.distanceTo(x, z) < e.kind.width / 2f + 2f &&
                        abs(e.dx * (bz - az) - e.dz * (bx - ax)) / length > 0.4f
                }
                if (!crossing) out.add(Pillar(x, z, CityMap.METRO_HEIGHT - 1f))
                t += 30f
            }
        }
        for (e in edges) {
            if (!e.deck) continue
            var t = 6f
            while (t < e.length) {
                val x = e.a.x + e.dx * t
                val z = e.a.z + e.dz * t
                val y = e.yAt(t)
                if (y > 3f && clearOfRoads(x, z)) out.add(Pillar(x, z, y - 0.8f))
                t += 26f
            }
        }
        return out
    }

    private fun mixSeed(v: Int): Int {
        var x = v * -0x61c88647
        x = x xor (x ushr 15)
        x *= 0x2c1b3c6d
        return (x xor (x ushr 13)) and 0x7fffffff
    }

    private fun landmark(kind: BuildingKind, x: Int, z: Int, hw: Int, hd: Int, h: Int) =
        Building(kind, x.toFloat(), z.toFloat(), hw.toFloat(), hd.toFloat(), h.toFloat(), 0f, abs(x * 31 + z))

    private val landmarks = listOf(
        landmark(BuildingKind.TERMINAL, 830, -790, 55, 16, 15),
        landmark(BuildingKind.MOSQUE, -110, -30, 14, 14, 9),
        landmark(BuildingKind.MOSQUE, 270, -90, 9, 9, 7),
        landmark(BuildingKind.MOSQUE, 250, -1290, 12, 12, 9),
        landmark(BuildingKind.MARKET, -40, 50, 18, 16, 16),
        landmark(BuildingKind.MARKET, 320, -1310, 22, 18, 20),
        landmark(BuildingKind.MARKET, 640, -2360, 24, 18, 12),
        landmark(BuildingKind.MARKET, 440, 1105, 20, 18, 24),
        landmark(BuildingKind.HOSPITAL, 240, 590, 26, 16, 20),
        landmark(BuildingKind.SCHOOL, 160, 250, 22, 9, 11),
        landmark(BuildingKind.SCHOOL, 470, -2420, 22, 9, 11),
        landmark(BuildingKind.FUEL, 620, -120, 14, 9, 5),
    )

    private fun buildings(edges: List<Edge>, areas: List<Area>, pillars: List<Pillar>): List<Building> {
        val roads = Grid<Edge>()
        for (e in edges) roads.add(e, minOf(e.a.x, e.b.x) - 30f, minOf(e.a.z, e.b.z) - 30f, maxOf(e.a.x, e.b.x) + 30f, maxOf(e.a.z, e.b.z) + 30f)
        val placed = ArrayList<Building>()
        val taken = Grid<Building>()
        fun keep(b: Building) {
            placed.add(b)
            val r = b.radius + 25f
            taken.add(b, b.x - r, b.z - r, b.x + r, b.z + r)
        }
        fun fits(b: Building): Boolean {
            val step = maxOf(1, (b.halfWidth / 4f).toInt())
            for (e in roads.at(b.x, b.z)) {
                // Keep the whole footprint clear of footpaths and from under elevated roads.
                val clear = e.kind.width / 2f + if (e.deck) 3f else 1.8f
                for (u in -step..step) for (v in -1..1) {
                    if (e.distanceTo(b.worldX(u * b.halfWidth / step, v * b.halfDepth), b.worldZ(u * b.halfWidth / step, v * b.halfDepth)) < clear) return false
                }
            }
            if (areas.any { abs(b.x - it.x) < it.halfWidth + b.radius * 0.8f && abs(b.z - it.z) < it.halfDepth + b.radius * 0.8f }) return false
            return taken.at(b.x, b.z).none { hypot(it.x - b.x, it.z - b.z) < (it.radius + b.radius) * 0.78f }
        }
        // Each landmark takes the free spot nearest to where it was wanted.
        for (b in landmarks) {
            var spot = b
            var step = 0
            while (!fits(spot) && step < 200) {
                step++
                val ring = 4f * (1 + step / 8)
                val turn = step % 8 * 0.785398f
                spot = Building(b.kind, b.x + ring * cos(turn), b.z + ring * sin(turn), b.halfWidth, b.halfDepth, b.height, b.angle, b.seed)
            }
            keep(spot)
        }

        for (e in edges) {
            if (e.deck) continue
            val angle = atan2(e.dz, e.dx)
            val mx = (e.a.x + e.b.x) / 2f
            val mz = (e.a.z + e.b.z) / 2f
            val uttara = mz < -1100f && mz > -1650f
            val industry = mz < -1650f && mz > -2150f || hypot(mx - 490f, mz - 800f) < 160f
            val downtown = mz > 850f || hypot(mx - 540f, mz - 300f) < 170f
            for (side in -1..1 step 2) {
                var t = 7f
                var i = 0
                while (t < e.length - 5f) {
                    val seed = mixSeed(e.id * 977 + i * 31 + side + 7)
                    val kind = when {
                        seed % 13 == 0 && e.kind != RoadKind.MAIN -> BuildingKind.TEA_STALL
                        industry && seed % 3 != 0 -> BuildingKind.FACTORY
                        downtown && e.kind == RoadKind.MAIN && seed % 3 == 0 -> BuildingKind.TOWER
                        e.kind == RoadKind.MAIN -> arrayOf(BuildingKind.SHOP, BuildingKind.SHOP, BuildingKind.OFFICE, BuildingKind.APARTMENT)[seed % 4]
                        uttara -> arrayOf(BuildingKind.APARTMENT, BuildingKind.APARTMENT, BuildingKind.SHOP, BuildingKind.HOUSE)[seed % 4]
                        e.kind == RoadKind.STREET -> arrayOf(BuildingKind.SHOP, BuildingKind.APARTMENT, BuildingKind.APARTMENT, BuildingKind.HOUSE)[seed / 7 % 4]
                        else -> arrayOf(BuildingKind.HOUSE, BuildingKind.HOUSE, BuildingKind.APARTMENT, BuildingKind.SHOP)[seed / 7 % 4]
                    }
                    val big = kind == BuildingKind.FACTORY || kind == BuildingKind.TOWER
                    val hw = if (kind == BuildingKind.TEA_STALL) 2.2f else (if (big) 7f else 4f) + seed / 11 % 4
                    val hd = if (kind == BuildingKind.TEA_STALL) 1.6f else (if (big) 6f else 4f) + seed / 13 % 4
                    val height = when (kind) {
                        BuildingKind.TEA_STALL -> 2.8f
                        BuildingKind.HOUSE -> 3.4f + seed / 17 % 2 * 3f
                        BuildingKind.FACTORY -> 7f + seed / 17 % 3 * 2f
                        BuildingKind.TOWER -> 30f + seed / 17 % 6 * 4f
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
                    if (fits(b) && pillars.none { hypot(it.x - x, it.z - z) < b.radius + 1f }) {
                        keep(b)
                        t += hw * 2f + 0.8f
                    } else {
                        t += 5f
                    }
                    i++
                }
            }
        }
        return placed
    }
}
