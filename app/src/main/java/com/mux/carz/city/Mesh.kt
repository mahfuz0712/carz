package com.mux.carz.city

import kotlin.math.abs
import kotlin.math.hypot

/** Triangles with a colour per vertex: x, y, z, r, g, b. Lighting is baked in when added. */
class Mesh {
    var data = FloatArray(1024)
        private set
    var size = 0
        private set
    val vertices: Int get() = size / STRIDE

    private fun vertex(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float) {
        if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
        data[size++] = x
        data[size++] = y
        data[size++] = z
        data[size++] = r
        data[size++] = g
        data[size++] = b
    }

    /** A flat four-sided face; [light] darkens or brightens the colour. */
    fun quad(
        ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, color: Int, light: Float = 1f
    ) {
        val r = (((color shr 16) and 255) / 255f * light).coerceAtMost(1f)
        val g = (((color shr 8) and 255) / 255f * light).coerceAtMost(1f)
        val b = ((color and 255) / 255f * light).coerceAtMost(1f)
        vertex(ax, ay, az, r, g, b); vertex(bx, by, bz, r, g, b); vertex(cx, cy, cz, r, g, b)
        vertex(ax, ay, az, r, g, b); vertex(cx, cy, cz, r, g, b); vertex(dx, dy, dz, r, g, b)
    }

    /**
     * A box standing from [y0] to [y1] whose footprint is centred at (x, z), [halfU] along the
     * direction (ux, uz) and [halfV] across it.
     */
    fun box(
        x: Float, z: Float, y0: Float, y1: Float, halfU: Float, halfV: Float, color: Int,
        ux: Float = 1f, uz: Float = 0f
    ) {
        val vx = -uz
        val vz = ux
        val ax = x - ux * halfU - vx * halfV
        val az = z - uz * halfU - vz * halfV
        val bx = x + ux * halfU - vx * halfV
        val bz = z + uz * halfU - vz * halfV
        val cx = x + ux * halfU + vx * halfV
        val cz = z + uz * halfU + vz * halfV
        val dx = x - ux * halfU + vx * halfV
        val dz = z - uz * halfU + vz * halfV
        wall(ax, az, bx, bz, y0, y1, color)
        wall(bx, bz, cx, cz, y0, y1, color)
        wall(cx, cz, dx, dz, y0, y1, color)
        wall(dx, dz, ax, az, y0, y1, color)
        quad(ax, y1, az, bx, y1, bz, cx, y1, cz, dx, y1, dz, color, 1.12f)
    }

    /** An upright face, shaded by the way it runs so the corners of boxes read clearly. */
    fun wall(x0: Float, z0: Float, x1: Float, z1: Float, y0: Float, y1: Float, color: Int) {
        val length = hypot(x1 - x0, z1 - z0).coerceAtLeast(0.001f)
        val light = 0.66f + 0.3f * abs((x1 - x0) / length)
        quad(x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, color, light)
    }

    /** A window that shines at night. Red is stored 2 higher so the shader can tell. */
    fun lamp(x0: Float, z0: Float, x1: Float, z1: Float, y0: Float, y1: Float, color: Int) {
        val from = size
        wall(x0, z0, x1, z1, y0, y1, color)
        for (i in from + 3 until size step STRIDE) data[i] += 2f
    }

    fun flat(x0: Float, z0: Float, x1: Float, z1: Float, y: Float, color: Int) =
        quad(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, color)

    /** A level strip of [width] from one point to another. */
    fun strip(x0: Float, z0: Float, x1: Float, z1: Float, width: Float, y: Float, color: Int) {
        val length = hypot(x1 - x0, z1 - z0).coerceAtLeast(0.001f)
        val nx = -(z1 - z0) / length * width / 2f
        val nz = (x1 - x0) / length * width / 2f
        quad(x0 + nx, y, z0 + nz, x1 + nx, y, z1 + nz, x1 - nx, y, z1 - nz, x0 - nx, y, z0 - nz, color)
    }

    fun disc(x: Float, z: Float, radius: Float, y: Float, color: Int) {
        val k = radius * 0.414f
        quad(x - radius, y, z - k, x - k, y, z - radius, x + k, y, z - radius, x + radius, y, z - k, color)
        quad(x - radius, y, z - k, x + radius, y, z - k, x + radius, y, z + k, x - radius, y, z + k, color)
        quad(x - radius, y, z + k, x + radius, y, z + k, x + k, y, z + radius, x - k, y, z + radius, color)
    }

    companion object {
        const val STRIDE = 6
    }
}
