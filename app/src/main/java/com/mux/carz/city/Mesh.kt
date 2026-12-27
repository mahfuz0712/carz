package com.mux.carz.city

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** How a surface takes light; the shader reads these. */
object Material {
    const val MATTE = 0f
    const val ASPHALT = 1f
    const val PLASTER = 2f
    const val BRICK = 3f
    const val GROUND = 4f
    const val GLASS = 5f
    const val PAINT = 6f
    /** A window with someone at home: glass by day, warm light at night. */
    const val WINDOW = 7f
    const val LAMP = 8f
    const val LEAVES = 9f
}

/** One slice of a rounded body at [z]: from [y0] to [y1], half-width [w0] low down and [w1] on top. */
class Section(val z: Float, val y0: Float, val y1: Float, val w0: Float, val w1: Float)

/** Triangles with position, normal, colour and material per vertex. */
class Mesh {
    var data = FloatArray(2048)
        private set
    var size = 0
        private set
    val vertices: Int get() = size / STRIDE
    /** Surface used by the shapes added next. */
    var material = Material.MATTE

    private fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, color: Int, shade: Float) {
        if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
        data[size++] = x
        data[size++] = y
        data[size++] = z
        data[size++] = nx
        data[size++] = ny
        data[size++] = nz
        data[size++] = ((color shr 16) and 255) / 255f * shade
        data[size++] = ((color shr 8) and 255) / 255f * shade
        data[size++] = (color and 255) / 255f * shade
        data[size++] = material
    }

    /** A flat four-sided face. The shader turns the normal towards the viewer. */
    fun quad(
        ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, color: Int,
        shadeA: Float = 1f, shadeB: Float = 1f, shadeC: Float = 1f, shadeD: Float = 1f
    ) {
        // Normal from the diagonals, which also works when one side has no length.
        val ux = cx - ax
        val uy = cy - ay
        val uz = cz - az
        val vx = dx - bx
        val vy = dy - by
        val vz = dz - bz
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
        nx /= l; ny /= l; nz /= l
        // Faces are seen from either side; level and sloping ones are lit from above.
        if (ny < -0.01f) {
            nx = -nx; ny = -ny; nz = -nz
        }
        vertex(ax, ay, az, nx, ny, nz, color, shadeA); vertex(bx, by, bz, nx, ny, nz, color, shadeB)
        vertex(cx, cy, cz, nx, ny, nz, color, shadeC)
        vertex(ax, ay, az, nx, ny, nz, color, shadeA); vertex(cx, cy, cz, nx, ny, nz, color, shadeC)
        vertex(dx, dy, dz, nx, ny, nz, color, shadeD)
    }

    /**
     * A box standing from [y0] to [y1] whose footprint is centred at (x, z), [halfU] along the
     * direction (ux, uz) and [halfV] across it. Walls that reach the ground darken towards it.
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
        quad(ax, y1, az, bx, y1, bz, cx, y1, cz, dx, y1, dz, color)
    }

    fun wall(x0: Float, z0: Float, x1: Float, z1: Float, y0: Float, y1: Float, color: Int) {
        val low = if (y0 < 0.1f && y1 > 2.5f) 0.72f else 1f
        quad(x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, color, low, low, 1f, 1f)
    }

    fun flat(x0: Float, z0: Float, x1: Float, z1: Float, y: Float, color: Int) =
        quad(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, color)

    /** A strip of [width] from one point to another, level or sloping. */
    fun strip(x0: Float, z0: Float, x1: Float, z1: Float, width: Float, y: Float, color: Int, y1: Float = y) {
        val length = hypot(x1 - x0, z1 - z0).coerceAtLeast(0.001f)
        val nx = -(z1 - z0) / length * width / 2f
        val nz = (x1 - x0) / length * width / 2f
        quad(x0 + nx, y, z0 + nz, x1 + nx, y1, z1 + nz, x1 - nx, y1, z1 - nz, x0 - nx, y, z0 - nz, color)
    }

    /**
     * A smooth round bar from one point to another with radius [r0] at the start and [r1] at the
     * end, closed with flat ends when [caps].
     */
    fun tube(
        x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r0: Float, r1: Float,
        color: Int, sides: Int = 8, caps: Boolean = true
    ) {
        var ax = x1 - x0
        var ay = y1 - y0
        var az = z1 - z0
        val l = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(1e-6f)
        ax /= l; ay /= l; az /= l
        // Two directions at right angles to the bar.
        var ux = if (abs(ay) < 0.9f) -az else 0f
        var uy = if (abs(ay) < 0.9f) 0f else az
        var uz = if (abs(ay) < 0.9f) ax else -ay
        val ul = sqrt(ux * ux + uy * uy + uz * uz)
        ux /= ul; uy /= ul; uz /= ul
        val vx = ay * uz - az * uy
        val vy = az * ux - ax * uz
        val vz = ax * uy - ay * ux
        var pc = 1f
        var ps = 0f
        for (i in 1..sides) {
            val a = i * TAU / sides
            val c = cos(a)
            val s = sin(a)
            val n0x = ux * pc + vx * ps
            val n0y = uy * pc + vy * ps
            val n0z = uz * pc + vz * ps
            val n1x = ux * c + vx * s
            val n1y = uy * c + vy * s
            val n1z = uz * c + vz * s
            vertex(x0 + n0x * r0, y0 + n0y * r0, z0 + n0z * r0, n0x, n0y, n0z, color, 1f)
            vertex(x0 + n1x * r0, y0 + n1y * r0, z0 + n1z * r0, n1x, n1y, n1z, color, 1f)
            vertex(x1 + n1x * r1, y1 + n1y * r1, z1 + n1z * r1, n1x, n1y, n1z, color, 1f)
            vertex(x0 + n0x * r0, y0 + n0y * r0, z0 + n0z * r0, n0x, n0y, n0z, color, 1f)
            vertex(x1 + n1x * r1, y1 + n1y * r1, z1 + n1z * r1, n1x, n1y, n1z, color, 1f)
            vertex(x1 + n0x * r1, y1 + n0y * r1, z1 + n0z * r1, n0x, n0y, n0z, color, 1f)
            if (caps) {
                vertex(x0, y0, z0, -ax, -ay, -az, color, 1f)
                vertex(x0 + n0x * r0, y0 + n0y * r0, z0 + n0z * r0, -ax, -ay, -az, color, 1f)
                vertex(x0 + n1x * r0, y0 + n1y * r0, z0 + n1z * r0, -ax, -ay, -az, color, 1f)
                vertex(x1, y1, z1, ax, ay, az, color, 1f)
                vertex(x1 + n0x * r1, y1 + n0y * r1, z1 + n0z * r1, ax, ay, az, color, 1f)
                vertex(x1 + n1x * r1, y1 + n1y * r1, z1 + n1z * r1, ax, ay, az, color, 1f)
            }
            pc = c
            ps = s
        }
    }

    /** A smooth ball or squashed ball; with [dome] only the top half. */
    fun ball(
        x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, color: Int,
        slices: Int = 10, stacks: Int = 6, dome: Boolean = false
    ) {
        val bottom = if (dome) 0f else -PI / 2f
        fun point(i: Int, j: Int) {
            val lat = bottom + (PI / 2f - bottom) * j / stacks
            val lon = TAU * i / slices
            val nx = cos(lat) * cos(lon)
            val ny = sin(lat)
            val nz = cos(lat) * sin(lon)
            vertex(x + nx * rx, y + ny * ry, z + nz * rz, nx, ny, nz, color, 1f)
        }
        for (j in 0 until stacks) for (i in 0 until slices) {
            point(i, j); point(i + 1, j); point(i + 1, j + 1)
            point(i, j); point(i + 1, j + 1); point(i, j + 1)
        }
    }

    /**
     * A smooth body through the [sections] from tail to nose, with rounded corners; [square]
     * near 2 is a tube and larger values are boxier.
     */
    fun loft(sections: List<Section>, color: Int, square: Float = 4f, x: Float = 0f, sides: Int = 16) {
        val count = sections.size
        val px = Array(count) { FloatArray(sides) }
        val py = Array(count) { FloatArray(sides) }
        for (s in 0 until count) {
            val sec = sections[s]
            val cy = (sec.y0 + sec.y1) / 2f
            val h = (sec.y1 - sec.y0) / 2f
            for (i in 0 until sides) {
                val a = TAU * (i + 0.5f) / sides
                val c = cos(a)
                val sn = sin(a)
                val ex = Math.pow(abs(c).toDouble(), 2.0 / square).toFloat() * if (c < 0f) -1f else 1f
                val ey = Math.pow(abs(sn).toDouble(), 2.0 / square).toFloat() * if (sn < 0f) -1f else 1f
                px[s][i] = x + ex * (sec.w0 + (sec.w1 - sec.w0) * (ey + 1f) / 2f)
                py[s][i] = cy + ey * h
            }
        }
        fun normal(s: Int, i: Int, out: FloatArray) {
            val next = (i + 1) % sides
            val prev = (i + sides - 1) % sides
            val tx = px[s][next] - px[s][prev]
            val ty = py[s][next] - py[s][prev]
            val a = maxOf(0, s - 1)
            val b = minOf(count - 1, s + 1)
            val lx = px[b][i] - px[a][i]
            val ly = py[b][i] - py[a][i]
            val lz = sections[b].z - sections[a].z
            var nx = ty * lz
            var ny = -tx * lz
            var nz = tx * ly - ty * lx
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
            nx /= l; ny /= l; nz /= l
            out[0] = nx; out[1] = ny; out[2] = nz
        }
        val n = FloatArray(3)
        fun point(s: Int, i: Int) {
            normal(s, i, n)
            vertex(px[s][i], py[s][i], sections[s].z, n[0], n[1], n[2], color, 1f)
        }
        for (s in 0 until count - 1) for (i in 0 until sides) {
            val j = (i + 1) % sides
            point(s, i); point(s, j); point(s + 1, j)
            point(s, i); point(s + 1, j); point(s + 1, i)
        }
        for ((s, facing) in listOf(0 to -1f, count - 1 to 1f)) {
            val sec = sections[s]
            for (i in 0 until sides) {
                val j = (i + 1) % sides
                vertex(x, (sec.y0 + sec.y1) / 2f, sec.z, 0f, 0f, facing, color, 1f)
                vertex(px[s][i], py[s][i], sec.z, 0f, 0f, facing, color, 1f)
                vertex(px[s][j], py[s][j], sec.z, 0f, 0f, facing, color, 1f)
            }
        }
    }

    companion object {
        const val STRIDE = 10
        private const val PI = 3.14159265f
        private const val TAU = PI * 2f
    }
}
