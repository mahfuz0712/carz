package com.mux.carz.rendering

import kotlin.math.abs
import kotlin.math.sin

/** Countryside: hills, fields, cottages, stalls, trees and electric wires. */
class VillageScenery : RoadsideScenery {
    private val walls = intArrayOf(c(0xFFFFF0D5), c(0xFFF7C59F), c(0xFFB8E0D2), c(0xFFFFE08A), c(0xFFD9886A))
    private val roofs = intArrayOf(c(0xFFD84B3C), c(0xFFB5532F), c(0xFF3D7AB8), c(0xFF7A8F3C), c(0xFF8E5B46))
    private val stalls = arrayOf("TEA STALL", "FRUITS", "GROCERY", "SWEETS")
    private val shops = arrayOf("TEA STALL", "PHARMACY", "TAILOR", "GROCERY", "BARBER", "SWEETS", "HARDWARE")

    override fun backdrop(brush: Brush, style: EnvironmentStyle, view: RoadView, scroll: Float) {
        hills(brush, style, view, scroll * 0.25f, view.width / 3.2f, 0.21f, c(0xFF5FA8A0), 0.45f, 1)
        hills(brush, style, view, scroll * 0.55f, view.width / 4.5f, 0.13f, c(0xFF5BAF52), 0.3f, 2)
        hills(brush, style, view, scroll, view.width / 6f, 0.065f, c(0xFF4C9F3A), 0.18f, 3)
        // A tree line where the hills meet the fields
        val step = view.width / 40f
        val shift = scroll.mod(step * 32f)
        val dark = style.light.apply(c(0xFF2F7D38), 0.25f)
        var i = -1
        while (i * step - shift <= view.width + step) {
            val k = i.mod(32)
            val r = view.height * (0.008f + 0.008f * abs(sin(k * 1.9f)))
            if (hash(k) % 4 != 0) brush.circle(i * step - shift, view.horizon - r * 0.7f, r, dark)
            i++
        }
    }

    private fun hills(
        b: Brush, s: EnvironmentStyle, view: RoadView, scroll: Float, step: Float,
        tallest: Float, color: Int, haze: Float, salt: Int
    ) {
        val floor = view.horizon
        val shift = scroll.mod(step * 12f)
        val path = b.path
        path.reset()
        path.moveTo(-step * 2f, floor)
        var i = -2
        var x = i * step - shift
        path.lineTo(x, floor)
        while (x <= view.width + step) {
            val k = i.mod(12)
            val tall = view.height * tallest * (0.45f + 0.55f * abs(sin(k * 1.7f + salt)))
            path.quadTo(x + step * 0.5f, floor - tall * 2f, x + step, floor - tall * 0.12f)
            x += step
            i++
        }
        path.lineTo(x, floor)
        path.close()
        b.paint.style = android.graphics.Paint.Style.FILL
        b.paint.color = s.light.apply(color, haze)
        b.canvas.drawPath(path, b.paint)
    }

    private fun lotKind(lot: Int, side: Int): Int = hash(lot * 2 + if (side < 0) 11 else 9001)

    override fun structures(brush: Brush, style: EnvironmentStyle, view: RoadView, n: Int) {
        val index = view.index(n)
        val into = index % LOT
        if (into != 0 && n != 0) return
        val length = LENGTH - into
        if (length <= 0) return
        val far = minOf(n + length, RoadView.DRAW_SEGMENTS)
        if (far <= n) return
        val lot = index / LOT
        for (side in -1..1 step 2) {
            val seed = lotKind(lot, side)
            when (seed % 7) {
                0, 1 -> house(brush, style, view, n, far, side, seed, into == 0)
                2 -> if (into == 0) stall(brush, style, view, n, side, seed)
                3, 4 -> shop(brush, style, view, n, far, side, seed, into == 0)
                else -> Unit
            }
        }
    }

    private fun house(
        b: Brush, s: EnvironmentStyle, view: RoadView, near: Int, far: Int, side: Int, seed: Int, front: Boolean
    ) {
        val face = 16f + seed / 9 % 4
        val x1 = view.x(near, side * face)
        val x2 = view.x(far, side * face)
        val o1 = view.x(near, side * (face + 6f))
        val o2 = view.x(far, side * (face + 6f))
        if ((side > 0 && minOf(x1, x2) > view.width) || (side < 0 && maxOf(x1, x2) < 0f)) return
        val m1 = view.metre(near)
        val m2 = view.metre(far)
        val y1 = view.ys[near]
        val y2 = view.ys[far]
        val haze = view.haze(near)
        val wall = walls[seed / 3 % walls.size]
        val roof = roofs[seed / 7 % roofs.size]
        val glow = if (s.night) c(0xFFFFD36B) else s.light.apply(c(0xFF6FB9E0), haze)

        b.quad(x1, y1, x1, y1 - m1 * 3.4f, x2, y2 - m2 * 3.4f, x2, y2, s.light.apply(shade(wall, 0.84f), haze))
        // Door and windows on the road side
        if (m1 > 3f) {
            sidePanel(b, x1, x2, y1, y2, m1, m2, 0.1f, 0.3f, 1.1f, 2.5f, glow)
            sidePanel(b, x1, x2, y1, y2, m1, m2, 0.43f, 0.57f, 0f, 2.3f, s.light.apply(c(0xFF8D5A34), haze))
            sidePanel(b, x1, x2, y1, y2, m1, m2, 0.7f, 0.9f, 1.1f, 2.5f, glow)
            val frame = s.light.apply(c(0xFF8D5A34), haze)
            sidePanel(b, x1, x2, y1, y2, m1, m2, 0.195f, 0.205f, 1.1f, 2.5f, frame)
            sidePanel(b, x1, x2, y1, y2, m1, m2, 0.795f, 0.805f, 1.1f, 2.5f, frame)
        }
        // Roof slope rising away from the road
        val mid1 = (x1 + o1) / 2f
        val mid2 = (x2 + o2) / 2f
        val eave1 = view.x(near, side * (face - 0.8f))
        val eave2 = view.x(far, side * (face - 0.8f))
        b.quad(
            eave1, y1 - m1 * 3.1f, mid1, y1 - m1 * 5.8f, mid2, y2 - m2 * 5.8f, eave2, y2 - m2 * 3.1f,
            s.light.apply(roof, haze)
        )
        if (!front) return
        val l = minOf(x1, o1)
        val r = maxOf(x1, o1)
        b.rect(l, y1 - m1 * 3.4f, r, y1, s.light.apply(wall, haze))
        b.triangle(l - m1 * 0.7f, y1 - m1 * 3.2f, mid1, y1 - m1 * 5.9f, r + m1 * 0.7f, y1 - m1 * 3.2f, s.light.apply(shade(roof, 0.82f), haze))
        b.triangle(l + m1 * 0.3f, y1 - m1 * 3.4f, mid1, y1 - m1 * 5.2f, r - m1 * 0.3f, y1 - m1 * 3.4f, s.light.apply(wall, haze))
        if (m1 > 2.5f) {
            val w = r - l
            b.rect(l + w * 0.14f, y1 - m1 * 2.5f, l + w * 0.36f, y1 - m1 * 1.1f, glow)
            b.rect(l + w * 0.64f, y1 - m1 * 2.5f, l + w * 0.86f, y1 - m1 * 1.1f, glow)
            b.round(l + w * 0.43f, y1 - m1 * 2.3f, l + w * 0.57f, y1, m1 * 0.2f, s.light.apply(c(0xFF8D5A34), haze))
        }
    }

    /** A single-storey village shop: open counter, tin roof and a painted signboard. */
    private fun shop(
        b: Brush, s: EnvironmentStyle, view: RoadView, near: Int, far: Int, side: Int, seed: Int, front: Boolean
    ) {
        val face = 15f
        val x1 = view.x(near, side * face)
        val x2 = view.x(far, side * face)
        val outer = view.x(near, side * (face + 5.5f))
        if ((side > 0 && minOf(x1, x2) > view.width) || (side < 0 && maxOf(x1, x2) < 0f)) return
        val m1 = view.metre(near)
        val m2 = view.metre(far)
        val y1 = view.ys[near]
        val y2 = view.ys[far]
        val haze = view.haze(near)
        val wall = walls[seed / 3 % walls.size]
        val accent = roofs[seed / 7 % roofs.size]
        val inside = if (s.night) c(0xFFFFD36B) else s.light.apply(c(0xFF6D4C41), haze)

        b.quad(x1, y1, x1, y1 - m1 * 3.6f, x2, y2 - m2 * 3.6f, x2, y2, s.light.apply(shade(wall, 0.84f), haze))
        if (m1 > 2.5f) {
            sidePanel(b, x1, x2, y1, y2, m1, m2, 0.08f, 0.92f, 1f, 2.6f, inside)
            val goods = s.light.apply(c(0xFFFFB300), haze)
            for (i in 0 until 4) sidePanel(b, x1, x2, y1, y2, m1, m2, 0.16f + i * 0.19f, 0.26f + i * 0.19f, 1f, 1.55f, goods)
        }
        // Tin awning over the road side and a flat roof edge
        val o1 = view.x(near, side * (face - 1.5f))
        val o2 = view.x(far, side * (face - 1.5f))
        b.quad(x1, y1 - m1 * 3.4f, o1, y1 - m1 * 2.8f, o2, y2 - m2 * 2.8f, x2, y2 - m2 * 3.4f, s.light.apply(accent, haze))
        b.quad(x1, y1 - m1 * 3.6f, x1, y1 - m1 * 4f, x2, y2 - m2 * 4f, x2, y2 - m2 * 3.6f, s.light.apply(shade(accent, 0.75f), haze))
        if (!front) return
        val l = minOf(x1, outer)
        val r = maxOf(x1, outer)
        val width = r - l
        b.rect(l, y1 - m1 * 3.8f, r, y1, s.light.apply(wall, haze))
        if (m1 < 2f) return
        b.rect(l + width * 0.1f, y1 - m1 * 2.4f, r - width * 0.1f, y1 - m1 * 0.1f, inside)
        b.rect(l + width * 0.1f, y1 - m1 * 1.1f, r - width * 0.1f, y1, s.light.apply(c(0xFFC8915A), haze))
        for (i in 0 until 5) {
            val item = if (hash(seed + i) % 2 == 0) c(0xFFE53935) else c(0xFF43A047)
            b.circle(l + width * (0.2f + i * 0.15f), y1 - m1 * 1.3f, m1 * 0.2f, s.light.apply(item, haze))
        }
        b.round(l - m1 * 0.3f, y1 - m1 * 4.4f, r + m1 * 0.3f, y1 - m1 * 2.8f, m1 * 0.25f, s.light.apply(shade(accent, 0.9f), haze))
        val name = shops[seed / 11 % shops.size]
        val size = minOf(m1 * 1.1f, width * 0.95f / (name.length * 0.62f))
        b.text(name, (l + r) / 2f, y1 - m1 * 3.6f + size * 0.34f, size, if (s.night) c(0xFFFFF6D5) else -1)
    }

    private fun sidePanel(
        b: Brush, x1: Float, x2: Float, y1: Float, y2: Float, m1: Float, m2: Float,
        from: Float, to: Float, low: Float, high: Float, color: Int
    ) {
        val xa = x1 + (x2 - x1) * from
        val xz = x1 + (x2 - x1) * to
        val ya = y1 + (y2 - y1) * from
        val yz = y1 + (y2 - y1) * to
        val ma = m1 + (m2 - m1) * from
        val mz = m1 + (m2 - m1) * to
        b.quad(xa, ya - low * ma, xa, ya - high * ma, xz, yz - high * mz, xz, yz - low * mz, color)
    }

    private fun stall(b: Brush, s: EnvironmentStyle, view: RoadView, n: Int, side: Int, seed: Int) {
        val m = view.metre(n)
        val x = view.x(n, side * 15.5f)
        if (x < -m * 4f || x > view.width + m * 4f) return
        val y = view.ys[n]
        val haze = view.haze(n)
        SceneryKit.shadow(b, x, y, m * 3f)
        for (post in -1..1 step 2) b.rect(x + post * m * 2.3f, y - m * 3f, x + post * m * 2.1f, y, s.light.apply(c(0xFF8D5A34), haze))
        if (s.night) b.rect(x - m * 2.2f, y - m * 2.8f, x + m * 2.2f, y - m * 1.2f, c(0xCCFFD36B))
        else b.rect(x - m * 2.2f, y - m * 2.8f, x + m * 2.2f, y - m * 1.2f, s.light.apply(c(0xFF6D4C41), haze))
        b.rect(x - m * 2.4f, y - m * 1.3f, x + m * 2.4f, y, s.light.apply(c(0xFFC8915A), haze))
        if (m > 4f) {
            for (i in -3..3) {
                val fruit = if (hash(seed + i) % 2 == 0) c(0xFFFF8F00) else c(0xFF7CB342)
                b.circle(x + i * m * 0.6f, y - m * 1.5f, m * 0.25f, s.light.apply(fruit, haze))
            }
        }
        val accent = if (seed % 2 == 0) c(0xFFE53935) else c(0xFF00897B)
        for (i in 0 until 6) {
            val a = x - m * 2.9f + i * m * 0.967f
            val color = s.light.apply(if (i % 2 == 0) accent else -1, haze)
            b.quad(a, y - m * 2.8f, a + m * 0.2f, y - m * 3.7f, a + m * 1.16f, y - m * 3.7f, a + m * 0.967f, y - m * 2.8f, color)
        }
        b.round(x - m * 2.2f, y - m * 4.7f, x + m * 2.2f, y - m * 3.7f, m * 0.3f, s.light.apply(c(0xFFFFF3D0), haze))
        b.text(stalls[seed / 11 % stalls.size], x, y - m * 3.93f, m * 0.8f, s.light.apply(c(0xFF6D2E1F)))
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
        if (index % POLES == 0) pole(brush, style, view, n, haze)
        if (index % SIGNALS == SIGNALS / 2 + 1) {
            val phase = view.time + index / SIGNALS * 3.1f
            SceneryKit.trafficLight(brush, style, view.x(n, -13.5f), view.x(n, -4f), y, m, phase, haze)
            SceneryKit.trafficLight(brush, style, view.x(n, 13.5f), view.x(n, 4f), y, m, phase, haze)
        }
        for (side in -1..1 step 2) {
            val seed = hash(index * 2 + side + 5)
            // Trees at mixed distances, keeping house fronts clear
            if (index % 3 == 0) {
                // Not in front of a shop or stall.
                val trading = lotKind(index / LOT, side) % 7 in 2..4
                val lateral = if (seed % 3 == 0 && !trading) 14.2f else 22f + seed % 17
                val x = view.x(n, side * lateral)
                if (x > -m * 6f && x < w + m * 6f) {
                    when (seed / 5 % 7) {
                        0, 1, 2 -> SceneryKit.tree(brush, style, x, y, m, seed, haze)
                        3 -> SceneryKit.pine(brush, style, x, y, m, seed, haze)
                        4 -> SceneryKit.bush(brush, style, x, y, m, seed, haze)
                        5 -> if (lateral > 15f) haystack(brush, style, x, y, m, haze)
                    }
                }
            }
            if (index % 3 == 1 && seed % 2 == 0) {
                val x = view.x(n, side * (13.8f + seed % 2))
                if (x > -m * 2f && x < w + m * 2f) SceneryKit.bush(brush, style, x, y, m * 0.6f, seed / 3, haze)
            }
            // Wooden fence along some stretches
            if (n < RoadView.DRAW_SEGMENTS && (index / 24 + side) % 3 == 0) fence(brush, style, view, n, side, haze)
        }
        if (index % 24 == 12) SceneryKit.lamp(brush, style, view.x(n, 13.6f), y, m * 0.9f, -1, haze)
        if (index % 38 == 17) signpost(brush, style, view.x(n, -13.6f), y, m, index / 38, haze)
    }

    private fun fence(b: Brush, s: EnvironmentStyle, view: RoadView, n: Int, side: Int, haze: Float) {
        val m1 = view.metre(n)
        val m2 = view.metre(n + 1)
        val x1 = view.x(n, side * 14.2f)
        val x2 = view.x(n + 1, side * 14.2f)
        val y1 = view.ys[n]
        val y2 = view.ys[n + 1]
        val wood = s.light.apply(c(0xFFF2E3C6), haze)
        b.rect(x1 - m1 * 0.1f, y1 - m1 * 1.1f, x1 + m1 * 0.1f, y1, wood)
        b.quad(x1, y1 - m1 * 0.95f, x1, y1 - m1 * 0.78f, x2, y2 - m2 * 0.78f, x2, y2 - m2 * 0.95f, wood)
        b.quad(x1, y1 - m1 * 0.55f, x1, y1 - m1 * 0.4f, x2, y2 - m2 * 0.4f, x2, y2 - m2 * 0.55f, wood)
    }

    private fun pole(b: Brush, s: EnvironmentStyle, view: RoadView, n: Int, haze: Float) {
        val m = view.metre(n)
        val x = view.x(n, -14.6f)
        val y = view.ys[n]
        val wood = s.light.apply(c(0xFF6D4C41), haze)
        b.rect(x - m * 0.14f, y - m * 8f, x + m * 0.14f, y, wood)
        b.rect(x - m * 1.1f, y - m * 7.6f, x + m * 1.1f, y - m * 7.35f, wood)
        val next = n + POLES
        if (next > RoadView.DRAW_SEGMENTS) return
        val fx = view.x(next, -14.6f)
        val fy = view.ys[next]
        val fm = view.metre(next)
        val wire = withAlpha(s.light.apply(c(0xFF37383C), haze), 170)
        for (end in -1..1 step 2) {
            val ax = x + end * m
            val ay = y - m * 7.6f
            val bx = fx + end * fm
            val by = fy - fm * 7.6f
            // A slight sag in the middle
            val cx = (ax + bx) / 2f
            val cy = (ay + by) / 2f + (m + fm) * 0.3f
            b.line(ax, ay, cx, cy, m * 0.03f, wire)
            b.line(cx, cy, bx, by, m * 0.03f, wire)
        }
    }

    private fun haystack(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, haze: Float) {
        SceneryKit.shadow(b, x, y, m * 2f)
        b.oval(x - m * 1.7f, y - m * 2.4f, x + m * 1.7f, y + m * 0.1f, s.light.apply(c(0xFFE8B93C), haze))
        b.triangle(x - m * 1.2f, y - m * 1.9f, x, y - m * 3.2f, x + m * 1.2f, y - m * 1.9f, s.light.apply(c(0xFFF3CC55), haze))
    }

    private fun signpost(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, which: Int, haze: Float) {
        val wood = s.light.apply(c(0xFF8D5A34), haze)
        b.rect(x - m * 0.12f, y - m * 2.6f, x + m * 0.12f, y, wood)
        b.round(x - m * 1.5f, y - m * 3.6f, x + m * 1.5f, y - m * 2.4f, m * 0.2f, s.light.apply(c(0xFFD9A566), haze))
        val label = if (which % 3 == 0) "VILLAGE 2 km" else if (which % 3 == 1) "SLOW DOWN" else "← FARM"
        b.text(label, x, y - m * 2.75f, m * 0.55f, s.light.apply(c(0xFF4A2511)))
    }

    companion object {
        /** Segments between traffic lights. */
        const val SIGNALS = 70
        private const val LOT = 8
        private const val LENGTH = 4
        private const val POLES = 9

        private fun c(v: Long) = v.toInt()
    }
}
