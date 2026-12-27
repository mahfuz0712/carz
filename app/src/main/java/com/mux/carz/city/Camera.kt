package com.mux.carz.city

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class CameraMode { CHASE, INSIDE, HOOD }

/** Column-major 4x4 matrices, as OpenGL reads them, and the camera that goes with the car. */
class Camera {
    var x = 0f
        private set
    var y = 6f
        private set
    var z = 0f
        private set
    var mode = CameraMode.CHASE
    var far = FAR
    var fovY = 62f
        private set
    private var heading = Float.NaN
    private var forwardX = 0f
    private var forwardZ = 1f
    private var height = Float.NaN

    val viewProjection = FloatArray(16)
    val view = FloatArray(16)
    private val projection = FloatArray(16)

    fun follow(px: Float, py: Float, pz: Float, carHeading: Float, speed: Float, aspect: Float, dt: Float) {
        if (heading.isNaN()) heading = carHeading
        if (height.isNaN()) height = py
        var turn = carHeading - heading
        while (turn > PI) turn -= 2f * PI
        while (turn < -PI) turn += 2f * PI
        // Lag a little behind the car so turns can be seen.
        heading += turn * (dt * 4f).coerceAtMost(1f)
        height += (py - height) * (dt * 6f).coerceAtMost(1f)
        val pace = speed.coerceAtLeast(0f)
        val near: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        when (mode) {
            CameraMode.CHASE -> {
                val back = 7.6f + pace * 0.04f
                x = px - sin(heading) * back
                z = pz - cos(heading) * back
                y = height + 3.5f
                lookX = px + sin(heading) * 6f
                lookY = height + 1f
                lookZ = pz + cos(heading) * 6f
                fovY = 58f + pace * 0.2f
                near = 0.8f
            }
            CameraMode.INSIDE, CameraMode.HOOD -> {
                val inside = mode == CameraMode.INSIDE
                // Fixed to the car: the driver's seat, or just above the bonnet.
                val side = if (inside) -0.4f else 0f
                val along = if (inside) -0.22f else 0.75f
                val up = if (inside) 1.38f else 1.2f
                val s = sin(carHeading)
                val c = cos(carHeading)
                x = px + c * side + s * along
                z = pz - s * side + c * along
                y = py + up
                lookX = x + s * 10f
                lookY = y - if (inside) 0.55f else 0.5f
                lookZ = z + c * 10f
                fovY = 66f + pace * 0.12f
                near = if (inside) 0.06f else 0.3f
                heading = carHeading
            }
        }
        val dx = lookX - x
        val dz = lookZ - z
        val l = sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
        forwardX = dx / l
        forwardZ = dz / l
        perspective(projection, fovY, aspect, near, far + 60f)
        lookAt(view, x, y, z, lookX, lookY, lookZ)
        multiply(viewProjection, projection, view)
    }

    /** True when something of [radius] at (ox, oz) may be visible. */
    fun sees(ox: Float, oz: Float, radius: Float): Boolean {
        val dx = ox - x
        val dz = oz - z
        val ahead = dx * forwardX + dz * forwardZ
        return ahead > -radius && ahead < far + radius &&
            kotlin.math.abs(dx * forwardZ - dz * forwardX) < ahead * 1.5f + radius * 1.5f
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

        /**
         * Places a model at (x, y, z) turned to [heading], nose raised by [pitch] and rolled by
         * [roll] about its own length (used to spin the steering wheel).
         */
        fun model(out: FloatArray, x: Float, y: Float, z: Float, heading: Float, pitch: Float = 0f, roll: Float = 0f) {
            val c = cos(heading)
            val s = sin(heading)
            val cp = cos(pitch)
            val sp = sin(pitch)
            val cr = cos(roll)
            val sr = sin(roll)
            // Columns: where the model's x, y and z axes end up.
            val ay = -sp
            out[0] = c * cr + s * ay * sr; out[1] = cp * sr; out[2] = -s * cr + c * ay * sr; out[3] = 0f
            out[4] = -c * sr + s * ay * cr; out[5] = cp * cr; out[6] = s * sr + c * ay * cr; out[7] = 0f
            out[8] = s * cp; out[9] = sp; out[10] = c * cp; out[11] = 0f
            out[12] = x; out[13] = y; out[14] = z; out[15] = 1f
        }
    }
}
