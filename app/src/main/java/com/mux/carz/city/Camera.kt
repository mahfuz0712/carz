package com.mux.carz.city

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Column-major 4x4 matrices, as OpenGL reads them, and a camera that trails the car. */
class Camera {
    var x = 0f
        private set
    var y = 6f
        private set
    var z = 0f
        private set
    private var lookX = 0f
    private var lookZ = 1f
    private var heading = Float.NaN

    val viewProjection = FloatArray(16)
    private val view = FloatArray(16)
    private val projection = FloatArray(16)

    fun follow(px: Float, pz: Float, carHeading: Float, speed: Float, aspect: Float, dt: Float) {
        if (heading.isNaN()) heading = carHeading
        var turn = carHeading - heading
        while (turn > PI) turn -= 2f * PI
        while (turn < -PI) turn += 2f * PI
        // Lag a little behind the car so turns can be seen.
        heading += turn * (dt * 4f).coerceAtMost(1f)
        val back = 8.5f + (speed.coerceAtLeast(0f)) * 0.04f
        x = px - sin(heading) * back
        z = pz - cos(heading) * back
        y = 4.2f
        lookX = px + sin(heading) * 6f
        lookZ = pz + cos(heading) * 6f
        perspective(projection, 62f, aspect, 0.8f, FAR)
        lookAt(view, x, y, z, lookX, 1.1f, lookZ)
        multiply(viewProjection, projection, view)
    }

    /** True when something of [radius] at (ox, oz) may be visible. */
    fun sees(ox: Float, oz: Float, radius: Float): Boolean {
        val dx = ox - x
        val dz = oz - z
        val ahead = dx * sin(heading) + dz * cos(heading)
        return ahead > -radius && ahead < FAR * 0.9f + radius &&
            kotlin.math.abs(dx * cos(heading) - dz * sin(heading)) < ahead * 1.4f + radius * 1.5f
    }

    companion object {
        const val FAR = 320f
        private const val PI = 3.14159265f

        fun multiply(out: FloatArray, a: FloatArray, b: FloatArray) {
            for (c in 0 until 4) for (r in 0 until 4) {
                out[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]
            }
        }

        fun perspective(out: FloatArray, fovY: Float, aspect: Float, near: Float, far: Float) {
            val f = 1f / tan(fovY * PI / 360f)
            out.fill(0f)
            out[0] = f / aspect
            out[5] = f
            out[10] = (far + near) / (near - far)
            out[11] = -1f
            out[14] = 2f * far * near / (near - far)
        }

        fun lookAt(out: FloatArray, ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float) {
            var fx = cx - ex
            var fy = cy - ey
            var fz = cz - ez
            val fl = sqrt(fx * fx + fy * fy + fz * fz)
            fx /= fl; fy /= fl; fz /= fl
            // side = forward x up
            var sx = -fz
            var sz = fx
            val sl = sqrt(sx * sx + sz * sz)
            sx /= sl; sz /= sl
            val ux = -sz * fy
            val uy = sz * fx - sx * fz
            val uz = sx * fy
            out.fill(0f)
            out[0] = sx; out[4] = 0f; out[8] = sz
            out[1] = ux; out[5] = uy; out[9] = uz
            out[2] = -fx; out[6] = -fy; out[10] = -fz
            out[12] = -(sx * ex + sz * ez)
            out[13] = -(ux * ex + uy * ey + uz * ez)
            out[14] = fx * ex + fy * ey + fz * ez
            out[15] = 1f
        }

        /** Places a model at (x, z) turned to [heading]. */
        fun model(out: FloatArray, x: Float, z: Float, heading: Float) {
            val c = cos(heading)
            val s = sin(heading)
            out.fill(0f)
            out[0] = c; out[2] = -s
            out[5] = 1f
            out[8] = s; out[10] = c
            out[12] = x; out[14] = z
            out[15] = 1f
        }
    }
}
