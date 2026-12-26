package com.mux.carz.rendering

import kotlin.math.abs
import kotlin.math.sin

/** Towers, flats and shops behind wide pavements, with street furniture. */
class CityScenery : RoadsideScenery {
    private val walls = intArrayOf(
        c(0xFFFF8A65), c(0xFF4FC3F7), c(0xFFFFD54F), c(0xFF81C784),
        c(0xFFBA68C8), c(0xFFF06292), c(0xFFFFF1DA), c(0xFF4DB6AC)
    )
    private val towers = intArrayOf(c(0xFF5C8FD6), c(0xFF3FA7B8), c(0xFF8C7BD1), c(0xFF6F8CA8))
    private val shopNames = arrayOf("CAFE", "BAKERY", "MARKET", "BOOKS", "PIZZA", "TOYS", "FLOWERS", "JUICE BAR")
    private val accents = intArrayOf(c(0xFFE53935), c(0xFF1E88E5), c(0xFF43A047), c(0xFFFB8C00))

    override fun backdrop(brush: Brush, style: EnvironmentStyle, view: RoadView, scroll: Float) {
        skyline(brush, style, view, scroll * 0.4f, view.width / 22f, 0.27f, 0.62f, 11)
        skyline(brush, style, view, scroll, view.width / 15f, 0.17f, 0.38f, 5)
    }

    private fun skyline(
        b: Brush, s: EnvironmentStyle, view: RoadView, scroll: Float, step: Float,
        tallest: Float, haze: Float, salt: Int
    ) {
        val h = view.height
        val floor = view.horizon
        val shift = scroll.mod(step * 24f)
        var i = -1
        while (i * step - shift <= view.width) {
            val left = i * step - shift
            val n = i.mod(24)
            val tall = h * tallest * (0.35f + 0.65f * abs(sin(n * 2.3f + salt)))
            val right = left + step * 0.86f
            val wall = s.light.apply(towers[(n + salt) % towers.size], haze)
            b.rect(left, floor - tall, right, floor, wall)
            if (n % 4 == 1) b.rect(left + step * 0.4f, floor - tall - h * 0.035f, left + step * 0.46f, floor - tall, wall)
            if (n % 4 == 3) b.triangle(left, floor - tall, (left + right) / 2f, floor - tall - h * 0.03f, right, floor - tall, wall)
            val glass = if (s.night) 0x99FFD97A.toInt() else 0x66FFFFFF
            var row = floor - tall + h * 0.015f
            var k = 0
            while (row < floor - h * 0.012f) {
                for (col in 0 until 3) {
                    if (hash(n * 97 + k * 5 + col + salt) % (if (s.night) 3 else 2) != 0) continue
                    val wx = left + step * (0.1f + col * 0.25f)
                    b.rect(wx, row, wx + step * 0.14f, row + h * 0.009f, glass)
                }
                row += h * 0.022f
                k++
            }
            i++
        }
    }

    override fun structures(brush: Brush, style: EnvironmentStyle, view: RoadView, n: Int) {
        val index = view.index(n)
        val into = index % LOT
        // A lot is drawn once, at its nearest visible slice.
        if (into != 0 && n != 0) return
        val length = LENGTH - into
        if (length <= 0) return
        val far = minOf(n + length, RoadView.DRAW_SEGMENTS)
        if (far <= n) return
        val lot = index / LOT
        lot(brush, style, view, n, far, -1, hash(lot * 2 + 1), into == 0)
        lot(brush, style, view, n, far, 1, hash(lot * 2 + 7001), into == 0)
    }

    private fun lot(
        b: Brush, s: EnvironmentStyle, view: RoadView, near: Int, far: Int, side: Int, seed: Int, front: Boolean
    ) {
        val kind = seed % 4
        val height = when (kind) {
            TOWER -> 15f + seed / 7 % 10
            FLATS -> 9f + seed / 7 % 4
            SHOP -> 5.5f + seed / 7 % 2
            else -> 7f + seed / 7 % 4
        }
        val x1 = view.x(near, side * FACE)
        val x2 = view.x(far, side * FACE)
        val outer = view.x(near, side * (FACE + 7f + seed / 13 % 5))
        if ((side > 0 && minOf(x1, x2) > view.width) || (side < 0 && maxOf(x1, x2) < 0f)) return
        val m1 = view.metre(near)
        val m2 = view.metre(far)
        val y1 = view.ys[near]
        val y2 = view.ys[far]
        val top1 = y1 - height * m1
        val top2 = y2 - height * m2
        val haze = view.haze(near)
        val base = if (kind == TOWER) towers[seed / 3 % towers.size] else walls[seed / 3 % walls.size]

        // Road-facing side
        b.quad(x1, y1, x1, top1, x2, top2, x2, y2, s.light.apply(shade(base, 0.8f), haze))
        sideWindows(b, s, x1, x2, y1, y2, m1, m2, height, kind, seed, haze)
        if (kind == SHOP) awning(b, s, view, near, far, side, seed, haze)
        // Roof edge
        b.quad(
            x1, top1, x1, top1 - m1 * 0.5f, x2, top2 - m2 * 0.5f, x2, top2,
            s.light.apply(shade(base, 1.3f), haze)
        )
        // End wall facing the driver
        if (front) front(b, s, x1, outer, y1, top1, m1, height, kind, seed, base, haze)
    }

    private fun window(s: EnvironmentStyle, seed: Int, haze: Float): Int = when {
        !s.night -> mix(if (seed % 5 == 0) c(0xFFE3F6FF) else c(0xFF9AD3F5), s.light.haze, haze)
        seed % 5 < 3 -> mix(if (seed % 7 == 0) c(0xFFB3E5FC) else c(0xFFFFD970), s.light.haze, haze * 0.6f)
        else -> s.light.apply(c(0xFF4A5A74), haze)
    }

    private fun sideWindows(
        b: Brush, s: EnvironmentStyle, x1: Float, x2: Float, y1: Float, y2: Float,
        m1: Float, m2: Float, height: Float, kind: Int, seed: Int, haze: Float
    ) {
        if (m1 < 3.5f || abs(x2 - x1) < 6f) return
        val columns = if (m1 > 9f) 6 else 3
        val floorHeight = if (kind == TOWER) 2.6f else 3f
        val floors = ((height - 1f) / floorHeight).toInt()
        val start = if (kind == SHOP) 1 else 0
        for (floor in start until floors) {
            val low = 1f + floor * floorHeight
            val high = low + if (kind == TOWER) 1.9f else 1.5f
            for (col in 0 until columns) {
                val a = (col + 0.18f) / columns
                val z = (col + 0.82f) / columns
                val xa = x1 + (x2 - x1) * a
                val xz = x1 + (x2 - x1) * z
                val ya = y1 + (y2 - y1) * a
                val yz = y1 + (y2 - y1) * z
                val ma = m1 + (m2 - m1) * a
                val mz = m1 + (m2 - m1) * z
                b.quad(
                    xa, ya - low * ma, xa, ya - high * ma, xz, yz - high * mz, xz, yz - low * mz,
                    window(s, hash(seed + floor * 31 + col), haze)
                )
                // Balcony rails on flats
                if (kind == FLATS && floor > 0 && m1 > 6f) {
                    b.quad(
                        xa, ya - low * ma, xa, ya - (low + 0.45f) * ma,
                        xz, yz - (low + 0.45f) * mz, xz, yz - low * mz,
                        s.light.apply(c(0xFFF5F5F5), haze)
                    )
                }
            }
        }
    }

    /** Striped canopy over a shop's pavement. */
    private fun awning(
        b: Brush, s: EnvironmentStyle, view: RoadView, near: Int, far: Int, side: Int, seed: Int, haze: Float
    ) {
        val accent = accents[seed / 5 % accents.size]
        val stripes = 8
        val x1 = view.x(near, side * FACE)
        val x2 = view.x(far, side * FACE)
        val o1 = view.x(near, side * (FACE - 1.4f))
        val o2 = view.x(far, side * (FACE - 1.4f))
        val y1 = view.ys[near]
        val y2 = view.ys[far]
        val m1 = view.metre(near)
        val m2 = view.metre(far)
        // Shop window below the canopy
        if (s.night) {
            b.quad(x1, y1 - m1 * 0.3f, x1, y1 - m1 * 2.6f, x2, y2 - m2 * 2.6f, x2, y2 - m2 * 0.3f, c(0xFFFFE6A3))
        } else {
            b.quad(x1, y1 - m1 * 0.3f, x1, y1 - m1 * 2.6f, x2, y2 - m2 * 2.6f, x2, y2 - m2 * 0.3f, s.light.apply(c(0xFF7FC4E8), haze))
        }
        // Window frames
        for (i in 1 until 5) {
            val t = i / 5f
            val x = x1 + (x2 - x1) * t
            val y = y1 + (y2 - y1) * t
            val m = m1 + (m2 - m1) * t
            b.line(x, y - m * 0.3f, x, y - m * 2.6f, m * 0.12f, s.light.apply(c(0xFF5D4037), haze))
        }
        for (i in 0 until stripes) {
            val a = i / stripes.toFloat()
            val z = (i + 1) / stripes.toFloat()
            val color = s.light.apply(if (i % 2 == 0) accent else -1, haze)
            val wa = x1 + (x2 - x1) * a
            val wz = x1 + (x2 - x1) * z
            val ea = o1 + (o2 - o1) * a
            val ez = o1 + (o2 - o1) * z
            val ya = y1 + (y2 - y1) * a
            val yz = y1 + (y2 - y1) * z
            val ma = m1 + (m2 - m1) * a
            val mz = m1 + (m2 - m1) * z
            b.quad(wa, ya - ma * 3.6f, ea, ya - ma * 2.7f, ez, yz - mz * 2.7f, wz, yz - mz * 3.6f, color)
        }
    }

    private fun front(
        b: Brush, s: EnvironmentStyle, inner: Float, outer: Float, y: Float, top: Float, m: Float,
        height: Float, kind: Int, seed: Int, base: Int, haze: Float
    ) {
        val left = minOf(inner, outer)
        val right = maxOf(inner, outer)
        val width = right - left
        b.rect(left, top, right, y, s.light.apply(base, haze))
        b.rect(left - m * 0.2f, top - m * 0.6f, right + m * 0.2f, top, s.light.apply(shade(base, 1.3f), haze))
        if (kind == TOWER && m > 2f) {
            b.rect(left + width * 0.2f, top - m * 2f, left + width * 0.5f, top - m * 0.6f, s.light.apply(c(0xFF90A4AE), haze))
            b.line(left + width * 0.75f, top - m * 0.6f, left + width * 0.75f, top - m * 3.5f, m * 0.12f, s.light.apply(c(0xFFCFD8DC), haze))
            if (s.night) b.circle(left + width * 0.75f, top - m * 3.5f, m * 0.3f, c(0xFFFF5252))
        }
        // Brick courses
        if (kind == BRICK && m > 6f) {
            var row = y - m
            while (row > top + m * 0.5f) {
                b.rect(left, row, right, row + m * 0.07f, s.light.apply(shade(base, 0.86f), haze))
                row -= m * 0.8f
            }
        }
        if (m < 2.5f) return
        val columns = 3
        val floorHeight = if (kind == TOWER) 2.6f else 3f
        val floors = ((height - 1f) / floorHeight).toInt()
        val cell = width / columns
        for (floor in (if (kind == SHOP) 1 else 0) until floors) {
            val low = y - (1f + floor * floorHeight) * m
            val high = low - (if (kind == TOWER) 1.9f else 1.5f) * m
            for (col in 0 until columns) {
                val wx = left + col * cell + cell * 0.18f
                if (m > 7f) b.rect(wx - m * 0.12f, high - m * 0.12f, wx + cell * 0.64f + m * 0.12f, low + m * 0.12f, s.light.apply(-1, haze))
                b.rect(wx, high, wx + cell * 0.64f, low, window(s, hash(seed + floor * 17 + col + 3), haze))
                if (m > 9f) b.rect(wx + cell * 0.31f, high, wx + cell * 0.33f, low, s.light.apply(-1, haze))
            }
        }
        if (kind == SHOP) {
            val accent = accents[seed / 5 % accents.size]
            b.rect(left + width * 0.08f, y - m * 2.7f, right - width * 0.08f, y, window(s, seed / 3 * 5, haze))
            b.rect(left + width * 0.42f, y - m * 2.3f, left + width * 0.58f, y, s.light.apply(shade(accent, 0.6f), haze))
            val name = shopNames[seed / 11 % shopNames.size]
            val size = minOf(m * 1.25f, width * 0.9f / (name.length * 0.62f))
            b.round(left + width * 0.04f, y - m * 4.5f, right - width * 0.04f, y - m * 2.9f, m * 0.4f, s.light.apply(accent, haze))
            b.text(name, (left + right) / 2f, y - m * 3.7f + size * 0.34f, size, if (s.night) c(0xFFFFF6D5) else -1)
        } else {
            b.round(left + width * 0.4f, y - m * 2.4f, left + width * 0.6f, y, m * 0.2f, s.light.apply(c(0xFF6D4C41), haze))
        }
    }

    override fun props(brush: Brush, style: EnvironmentStyle, view: RoadView, n: Int) {
        val index = view.index(n)
        if (index == 0) {
            SceneryKit.startGate(brush, style, view, n)
            return
        }
        val m = view.metre(n)
        if (m < 0.9f) return
        val y = view.ys[n]
        val haze = view.haze(n)
        val w = view.width
        // Overpass crossing the road
        if (index % BRIDGE == BRIDGE / 2) bridge(brush, style, view, n, haze)
        for (side in -1..1 step 2) {
            val x = view.x(n, side * KERBSIDE)
            if (x < -m * 8f || x > w + m * 8f) continue
            val seed = hash(index * 3 + side)
            when {
                index % 8 == 2 -> SceneryKit.lamp(brush, style, x, y, m, -side, haze)
                index % 8 == 6 -> {
                    val tx = view.x(n, side * 9.3f)
                    if (seed % 3 == 0) palm(brush, style, tx, y, m, seed, haze)
                    else SceneryKit.tree(brush, style, tx, y, m * 0.85f, seed, haze)
                }
                index % 8 == 0 && seed % 2 == 0 -> planter(brush, style, view.x(n, side * 8.4f), y, m, seed, haze)
                index % 8 == 4 && seed % 3 == 0 -> bench(brush, style, view.x(n, side * 10.5f), y, m, haze)
            }
            // Greenery filling the gap between two buildings
            if (index % LOT == LENGTH + 1) {
                SceneryKit.tree(brush, style, view.x(n, side * 15f), y, m, seed / 7, haze)
                SceneryKit.bush(brush, style, view.x(n, side * 13f), y, m, seed / 11, haze)
            }
        }
        if (index % 46 == 23) trafficLight(brush, style, view.x(n, -KERBSIDE), view.x(n, -2.5f), y, m, (index / 46) % 3, haze)
        if (index % 34 == 9) sign(brush, style, view.x(n, KERBSIDE), y, m, index / 34, haze)
    }

    private fun palm(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, seed: Int, haze: Float) {
        val top = y - m * (5f + seed % 3 * 0.6f)
        SceneryKit.shadow(b, x, y, m * 1.2f)
        b.quad(x - m * 0.24f, y, x - m * 0.12f, top, x + m * 0.12f, top, x + m * 0.24f, y, s.light.apply(c(0xFFA9774B), haze))
        val dark = s.light.apply(c(0xFF1E8E4A), haze)
        val light = s.light.apply(c(0xFF37B34F), haze)
        for (side in -1..1 step 2) {
            b.triangle(x, top, x + side * m * 2.3f, top + m * 1.1f, x + side * m * 1.1f, top - m * 0.3f, dark)
            b.triangle(x, top, x + side * m * 2f, top - m * 0.7f, x + side * m * 0.6f, top - m * 0.9f, light)
        }
        b.triangle(x - m * 0.3f, top, x, top - m * 1.7f, x + m * 0.4f, top, light)
    }

    private fun bench(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, haze: Float) {
        val wood = s.light.apply(c(0xFFB0713F), haze)
        b.rect(x - m, y - m * 1.1f, x + m, y - m * 0.85f, wood)
        b.rect(x - m, y - m * 0.65f, x + m, y - m * 0.45f, wood)
        for (side in -1..1 step 2) b.rect(x + side * m * 0.8f, y - m * 1.1f, x + side * m * 0.65f, y, s.light.apply(c(0xFF37474F), haze))
    }

    private fun planter(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, seed: Int, haze: Float) {
        b.round(x - m * 0.7f, y - m * 0.55f, x + m * 0.7f, y, m * 0.15f, s.light.apply(c(0xFFB0563C), haze))
        SceneryKit.bush(b, s, x, y - m * 0.4f, m * 0.6f, seed, haze)
    }

    private fun trafficLight(
        b: Brush, s: EnvironmentStyle, post: Float, head: Float, y: Float, m: Float, state: Int, haze: Float
    ) {
        val top = y - m * 6.6f
        val metal = s.light.apply(c(0xFF37474F), haze)
        b.rect(post - m * 0.14f, top, post + m * 0.14f, y, metal)
        b.rect(post, top, head, top + m * 0.2f, metal)
        b.round(head - m * 0.55f, top, head + m * 0.55f, top + m * 2.7f, m * 0.25f, s.light.apply(c(0xFF263238), haze))
        for (i in 0 until 3) {
            val on = i == state
            val color = if (i == 0) c(0xFFFF3D3D) else if (i == 1) c(0xFFFFC21A) else c(0xFF34E06A)
            val cy = top + m * (0.55f + i * 0.8f)
            if (on && s.night) b.circle(head, cy, m * 0.8f, withAlpha(color, 70))
            b.circle(head, cy, m * 0.32f, if (on) color else shade(color, 0.28f))
        }
    }

    private fun sign(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, which: Int, haze: Float) {
        b.rect(x - m * 0.08f, y - m * 2.8f, x + m * 0.08f, y, s.light.apply(c(0xFFB0BEC5), haze))
        val cy = y - m * 3.6f
        when (which % 3) {
            0 -> {
                b.circle(x, cy, m * 0.95f, s.light.apply(c(0xFFE53935), haze * 0.5f))
                b.circle(x, cy, m * 0.72f, s.light.apply(-1, haze * 0.5f))
                b.text("60", x, cy + m * 0.28f, m * 0.8f, s.light.apply(c(0xFF212121)))
            }
            1 -> {
                b.round(x - m * 1.3f, cy - m * 0.8f, x + m * 1.3f, cy + m * 0.8f, m * 0.2f, s.light.apply(c(0xFF1565C0), haze))
                b.text("CENTRE →", x, cy + m * 0.22f, m * 0.6f, -1)
            }
            else -> {
                b.quad(x - m, cy, x, cy - m, x + m, cy, x, cy + m, s.light.apply(c(0xFFFFC107), haze * 0.5f))
                b.text("!", x, cy + m * 0.4f, m * 1.1f, c(0xFF212121))
            }
        }
    }

    private fun bridge(b: Brush, s: EnvironmentStyle, view: RoadView, n: Int, haze: Float) {
        val m = view.metre(n)
        val y = view.ys[n]
        val l = view.x(n, -12f)
        val r = view.x(n, 12f)
        val under = y - m * 7.2f
        val concrete = s.light.apply(c(0xFFD7CCC0), haze)
        for (side in -1..1 step 2) {
            val px = view.x(n, side * 9f)
            b.rect(px - m * 0.7f, under, px + m * 0.7f, y, s.light.apply(c(0xFFBCAFA2), haze))
        }
        b.rect(l, under - m * 1.4f, r, under, concrete)
        b.rect(l, under - m * 0.3f, r, under, s.light.apply(c(0xFF9E9084), haze))
        b.rect(l, under - m * 2.3f, r, under - m * 2.05f, s.light.apply(c(0xFF1E88E5), haze))
        var post = l
        val gap = (r - l) / 16f
        for (i in 0..16) {
            b.rect(post - m * 0.07f, under - m * 2.3f, post + m * 0.07f, under - m * 1.4f, s.light.apply(c(0xFF1E88E5), haze))
            post += gap
        }
        if (s.night) for (side in -1..1 step 2) b.circle(view.x(n, side * 3f), under + m * 0.1f, m * 0.4f, c(0xFFFFE9A8))
    }

    private companion object {
        const val TOWER = 0
        const val FLATS = 1
        const val SHOP = 2
        const val BRICK = 3
        const val LOT = 8
        const val LENGTH = 5
        const val BRIDGE = 150
        const val FACE = 14f
        const val KERBSIDE = 7.4f

        fun c(v: Long) = v.toInt()
    }
}
