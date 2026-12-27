package com.mux.carz.rendering

/** Props used in more than one place. [x], [y] is the foot of the object, [m] pixels per metre. */
object SceneryKit {
    private val TRUNK = 0xFF8D5A34.toInt()
    private val LEAVES = intArrayOf(0xFF2E9E46.toInt(), 0xFF43A836.toInt(), 0xFF23875A.toInt(), 0xFF6DB33F.toInt())
    private val POLE = 0xFF546070.toInt()
    private val GLOW = 0xFFFFD98A.toInt()

    fun shadow(b: Brush, x: Float, y: Float, rx: Float) =
        b.oval(x - rx, y - rx * 0.16f, x + rx, y + rx * 0.16f, 0x38000000)

    /** A round leafy tree. */
    fun tree(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, seed: Int, haze: Float) {
        val size = m * (0.8f + seed % 7 * 0.09f)
        val leaf = LEAVES[seed % LEAVES.size]
        shadow(b, x, y, size * 1.8f)
        b.rect(x - size * 0.22f, y - size * 2.4f, x + size * 0.22f, y, s.light.apply(TRUNK, haze))
        val dark = s.light.apply(shade(leaf, 0.78f), haze)
        val mid = s.light.apply(leaf, haze)
        b.circle(x - size * 0.95f, y - size * 2.7f, size * 1.15f, dark)
        b.circle(x + size * 0.95f, y - size * 2.8f, size * 1.1f, dark)
        b.circle(x, y - size * 3.7f, size * 1.45f, mid)
        b.circle(x - size * 0.45f, y - size * 4.1f, size * 0.65f, s.light.apply(shade(leaf, 1.28f), haze))
    }

    fun pine(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, seed: Int, haze: Float) {
        val size = m * (0.85f + seed % 5 * 0.11f)
        shadow(b, x, y, size * 1.4f)
        b.rect(x - size * 0.2f, y - size, x + size * 0.2f, y, s.light.apply(TRUNK, haze))
        val green = 0xFF1F7A4C.toInt()
        for (tier in 0 until 3) {
            val bottom = y - size * (0.8f + tier * 1.25f)
            val half = size * (1.7f - tier * 0.4f)
            b.triangle(x - half, bottom, x, bottom - size * 2.1f, x, bottom, s.light.apply(shade(green, 1.1f), haze))
            b.triangle(x, bottom, x, bottom - size * 2.1f, x + half, bottom, s.light.apply(shade(green, 0.85f), haze))
        }
    }

    fun bush(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, seed: Int, haze: Float) {
        val leaf = LEAVES[seed % LEAVES.size]
        val dark = s.light.apply(shade(leaf, 0.85f), haze)
        b.circle(x - m * 0.6f, y - m * 0.45f, m * 0.6f, dark)
        b.circle(x + m * 0.6f, y - m * 0.4f, m * 0.55f, dark)
        b.circle(x, y - m * 0.75f, m * 0.8f, s.light.apply(leaf, haze))
        if (seed % 3 == 0 && m > 5f) {
            val flower = if (seed % 2 == 0) 0xFFFF5C8A.toInt() else 0xFFFFE14D.toInt()
            for (i in -1..1) b.circle(x + i * m * 0.45f, y - m * (0.8f + i * i * -0.3f), m * 0.14f, s.light.apply(flower, haze))
        }
    }

    /** A street light leaning towards the road, [inward] being +1 or -1. */
    fun lamp(b: Brush, s: EnvironmentStyle, x: Float, y: Float, m: Float, inward: Int, haze: Float) {
        val top = y - m * 6f
        val head = x + inward * m * 1.4f
        val pole = s.light.apply(POLE, haze)
        if (s.night) b.oval(head - m * 2.6f, y - m * 0.45f, head + m * 2.6f, y + m * 0.45f, withAlpha(GLOW, 60))
        b.rect(x - m * 0.1f, top, x + m * 0.1f, y, pole)
        b.rect(x, top, head, top + m * 0.16f, pole)
        if (s.night) {
            b.triangle(head, top + m * 0.3f, head - m * 1.9f, y, head + m * 1.9f, y, withAlpha(GLOW, 22))
            b.circle(head, top + m * 0.35f, m * 1.25f, withAlpha(GLOW, 40))
            b.circle(head, top + m * 0.35f, m * 0.7f, withAlpha(GLOW, 90))
        }
        b.oval(
            head - m * 0.45f, top + m * 0.12f, head + m * 0.45f, top + m * 0.55f,
            if (s.night) 0xFFFFF4CC.toInt() else s.light.apply(0xFFE8EEF2.toInt(), haze)
        )
    }

    /** Signal on a post with an arm over the road; it cycles green, amber, red. */
    fun trafficLight(b: Brush, s: EnvironmentStyle, post: Float, head: Float, y: Float, m: Float, phase: Float, haze: Float) {
        val top = y - m * 6.6f
        val metal = s.light.apply(0xFF37474F.toInt(), haze)
        b.rect(post - m * 0.16f, top, post + m * 0.16f, y, metal)
        b.rect(post, top, head, top + m * 0.22f, metal)
        b.round(head - m * 0.6f, top, head + m * 0.6f, top + m * 2.9f, m * 0.25f, s.light.apply(0xFF263238.toInt(), haze))
        val step = phase.mod(8f)
        val state = if (step < 3.5f) 2 else if (step < 4.5f) 1 else 0
        for (i in 0 until 3) {
            val on = i == state
            val color = if (i == 0) 0xFFFF3D3D.toInt() else if (i == 1) 0xFFFFC21A.toInt() else 0xFF34E06A.toInt()
            val cy = top + m * (0.58f + i * 0.86f)
            if (on) b.circle(head, cy, m * 0.75f, withAlpha(color, if (s.night) 80 else 45))
            b.circle(head, cy, m * 0.35f, if (on) color else shade(color, 0.28f))
        }
    }

    /** Chequered arch over the start line. */
    fun startGate(b: Brush, s: EnvironmentStyle, view: RoadView, n: Int) {
        val m = view.metre(n)
        val y = view.ys[n]
        val l = view.x(n, -7f)
        val r = view.x(n, 7f)
        val top = y - m * 7.5f
        val post = s.light.apply(0xFFECEFF1.toInt())
        b.rect(l - m * 0.25f, top, l + m * 0.25f, y, post)
        b.rect(r - m * 0.25f, top, r + m * 0.25f, y, post)
        b.rect(l, top, r, top + m * 1.8f, 0xFFE53935.toInt())
        val cell = (r - l) / 24f
        for (i in 0 until 24) {
            val c = if (i % 2 == 0) -1 else 0xFF202020.toInt()
            b.rect(l + i * cell, top + m * 1.8f, l + (i + 1) * cell, top + m * 2.3f, c)
        }
        b.text("START  •  FINISH", (l + r) / 2f, top + m * 1.38f, m * 1.25f, -1)
    }
}
