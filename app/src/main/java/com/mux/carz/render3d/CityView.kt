package com.mux.carz.render3d

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import com.mux.carz.audio.AudioEngine
import com.mux.carz.city.Camera
import com.mux.carz.city.CameraMode
import com.mux.carz.city.CityMeshes
import com.mux.carz.city.Mesh
import com.mux.carz.city.Shaders
import com.mux.carz.city.Sign
import com.mux.carz.city.VehicleMeshes
import com.mux.carz.city.VehicleType
import com.mux.carz.core.ControlState
import com.mux.carz.core.FixedStepClock
import com.mux.carz.game.RaceEvent
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.tan

/** The OpenGL picture of the city. The simulation also steps here, once per frame. */
class CityView(
    context: Context,
    private val session: DriveSession,
    private val controls: ControlState,
    private val audio: AudioEngine
) : GLSurfaceView(context), GLSurfaceView.Renderer {
    private class Loaded(val x: Float, val z: Float, val mesh: GlMesh, val signs: GlMesh) {
        fun release() {
            mesh.release()
            signs.release()
        }
    }

    private val clock = FixedStepClock()
    private val camera = Camera()
    private var lastFrame = 0L
    private var aspect = 2f
    private var bumpsHeard = 0

    private var cityProgram = 0
    private var signProgram = 0
    private var skyProgram = 0
    private var signTexture = 0
    private val loaded = HashMap<Long, Loaded>()
    private val building = HashSet<Long>()
    private val built = ConcurrentLinkedQueue<CityMeshes.Chunk>()
    private var builder = Executors.newSingleThreadExecutor()
    private lateinit var vehicles: Array<Array<GlMesh>>
    private lateinit var people: Array<Array<GlMesh>>
    private lateinit var player: GlMesh
    private lateinit var openPlayer: GlMesh
    private lateinit var cockpit: GlMesh
    private lateinit var wheel: GlMesh
    private lateinit var trainFront: GlMesh
    private lateinit var trainCar: GlMesh
    private lateinit var shadow: GlMesh
    private lateinit var ground: GlMesh
    private var skyCorners: java.nio.FloatBuffer? = null
    private val model = FloatArray(16)

    private val sky = if (session.night) floatArrayOf(0.09f, 0.11f, 0.22f) else floatArrayOf(0.78f, 0.84f, 0.89f)
    private val zenith = if (session.night) floatArrayOf(0.02f, 0.03f, 0.09f) else floatArrayOf(0.30f, 0.54f, 0.85f)

    private val position = 0
    private val normal = 1
    private val color = 2

    init {
        setEGLContextClientVersion(2)
        // Smooth edges where the phone offers them; a deep buffer for the road markings.
        setEGLConfigChooser(Chooser(if (session.batterySaver) 0 else 4))
        preserveEGLContextOnPause = true
        setRenderer(this)
    }

    private class Chooser(private val samples: Int) : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            fun find(samples: Int, depth: Int): EGLConfig? {
                val wanted = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, depth, EGL10.EGL_RENDERABLE_TYPE, 4,
                    EGL10.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL10.EGL_SAMPLES, samples,
                    EGL10.EGL_NONE
                )
                val out = arrayOfNulls<EGLConfig>(1)
                val count = IntArray(1)
                return if (egl.eglChooseConfig(display, wanted, out, 1, count) && count[0] > 0) out[0] else null
            }
            return find(samples, 24) ?: find(0, 24) ?: find(0, 16) ?: error("No OpenGL ES 2 config")
        }
    }

    /** Draws at no more than full HD (less when saving battery); the screen scales it up. */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val cap = if (session.batterySaver) 640 else 1080
        val scale = minOf(1f, cap.toFloat() / minOf(w, h))
        holder.setFixedSize((w * scale).toInt(), (h * scale).toInt())
    }

    override fun onDetachedFromWindow() {
        builder.shutdownNow()
        super.onDetachedFromWindow()
    }

    private fun upload(mesh: Mesh) = GlMesh.pack(mesh.data, mesh.size, Mesh.STRIDE)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // A new context has none of the old buffers.
        loaded.clear()
        building.clear()
        built.clear()
        if (builder.isShutdown) builder = Executors.newSingleThreadExecutor()
        cityProgram = try {
            program(Shaders.CITY_VERTEX, Shaders.CITY_FRAGMENT, "aPosition", "aNormal", "aColor")
        } catch (e: IllegalStateException) {
            Log.w("Carz", "Detailed shader failed, using the simple one: ${e.message}")
            program(Shaders.CITY_VERTEX, Shaders.CITY_FRAGMENT_SIMPLE, "aPosition", "aNormal", "aColor")
        }
        signProgram = program(Shaders.SIGN_VERTEX, Shaders.SIGN_FRAGMENT, "aPosition", "aUv")
        skyProgram = program(Shaders.SKY_VERTEX, Shaders.SKY_FRAGMENT, "aPosition")
        signTexture = SignAtlas.upload()
        vehicles = Array(VehicleType.entries.size) { t ->
            Array(4) { upload(VehicleMeshes.build(VehicleType.entries[t], it)) }
        }
        people = Array(6) { who -> Array(4) { upload(VehicleMeshes.person(who, it)) } }
        player = upload(VehicleMeshes.player(session.spec.color, session.spec.accent))
        openPlayer = upload(VehicleMeshes.player(session.spec.color, session.spec.accent, cabin = false))
        cockpit = upload(VehicleMeshes.interior(session.spec.color))
        wheel = upload(VehicleMeshes.steeringWheel())
        trainFront = upload(session.meshes.trainCar(true))
        trainCar = upload(session.meshes.trainCar(false))
        shadow = upload(VehicleMeshes.shadow())
        ground = upload(Mesh().apply {
            material = com.mux.carz.city.Material.GROUND
            flat(-600f, -600f, 600f, 600f, 0f, 0xFF918B68.toInt())
        })
        skyCorners = java.nio.ByteBuffer.allocateDirect(32).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            position(0)
        }
        camera.far = if (session.batterySaver) 210f else Camera.FAR
        lastFrame = 0L
        clock.reset()
        // The streets right around the car are there from the first frame.
        for (cell in session.meshes.cells) {
            if (hypot(cell.x - session.drive.x, cell.z - session.drive.z) < 160f) keep(session.meshes.build(cell))
        }
    }

    /** Two triangles per signboard: position and texture coordinate. */
    private fun signs(list: List<Sign>): GlMesh {
        val data = FloatArray(list.size * 30)
        var i = 0
        for (s in list) {
            // Seen from the front, the left edge lies towards +u.
            val lx = s.x + s.ux * s.halfWidth
            val lz = s.z + s.uz * s.halfWidth
            val rx = s.x - s.ux * s.halfWidth
            val rz = s.z - s.uz * s.halfWidth
            val u0 = (s.text / SignAtlas.ROWS).toFloat() / SignAtlas.COLUMNS
            val u1 = u0 + 1f / SignAtlas.COLUMNS
            val top = (s.text % SignAtlas.ROWS).toFloat() / SignAtlas.ROWS
            val bottom = top + 1f / SignAtlas.ROWS
            val corners = floatArrayOf(
                lx, s.y - s.halfHeight, lz, u0, bottom, rx, s.y - s.halfHeight, rz, u1, bottom, rx, s.y + s.halfHeight, rz, u1, top,
                lx, s.y - s.halfHeight, lz, u0, bottom, rx, s.y + s.halfHeight, rz, u1, top, lx, s.y + s.halfHeight, lz, u0, top
            )
            corners.copyInto(data, i)
            i += corners.size
        }
        return GlMesh.textured(data)
    }

    private fun keep(chunk: CityMeshes.Chunk) {
        loaded.put(chunk.key, Loaded(chunk.x, chunk.z, upload(chunk.mesh), signs(chunk.signs)))?.release()
    }

    /** Builds the scenery ahead on a background thread and drops what is far behind. */
    private fun stream() {
        val x = session.drive.x
        val z = session.drive.z
        val reach = camera.far + CityMeshes.SIZE * 0.7f
        repeat(2) {
            val chunk = built.poll() ?: return@repeat
            building.remove(chunk.key)
            keep(chunk)
        }
        if (building.size < 3 && !builder.isShutdown) {
            val next = session.meshes.cells
                .filter { it.key !in loaded && it.key !in building && hypot(it.x - x, it.z - z) < reach }
                .minByOrNull { hypot(it.x - x, it.z - z) }
            if (next != null) {
                building.add(next.key)
                builder.execute { built.add(session.meshes.build(next)) }
            }
        }
        val gone = loaded.entries.iterator()
        while (gone.hasNext()) {
            val chunk = gone.next().value
            if (hypot(chunk.x - x, chunk.z - z) > reach + CityMeshes.SIZE * 1.5f) {
                chunk.release()
                gone.remove()
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1)
    }

    override fun onDrawFrame(gl: GL10?) {
        // Paused, or saving battery: give the processor a rest between frames.
        val spent = (System.nanoTime() - lastFrame) / 1_000_000L
        val wanted = if (session.paused) 100L else if (session.batterySaver) 33L else 0L
        if (spent < wanted) Thread.sleep(wanted - spent)

        val now = System.nanoTime()
        val frame = if (lastFrame == 0L) 0f else (now - lastFrame) / 1_000_000_000f
        lastFrame = now
        val drive = session.drive
        if (!session.paused) {
            val input = controls.input()
            repeat(clock.advance(frame)) { drive.update(input, clock.step) }
            sounds()
        }
        session.people.update(drive.x, drive.z, drive.traffic.time)
        session.trains.update(drive.traffic.time)
        camera.mode = session.camera
        camera.follow(drive.x, drive.y, drive.z, drive.heading, drive.speed, aspect, frame.coerceAtMost(0.1f))
        stream()

        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_COLOR_BUFFER_BIT)
        drawSky()
        drawWorld()
        drawSigns()
        if (camera.mode == CameraMode.INSIDE) drawCockpit()
    }

    private fun drawSky() {
        val corners = skyCorners ?: return
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(skyProgram)
        val v = camera.view
        val up = tan(camera.fovY * 3.14159265f / 360f)
        fun set(name: String, x: Float, y: Float, z: Float) =
            GLES20.glUniform3f(GLES20.glGetUniformLocation(skyProgram, name), x, y, z)
        set("uRight", v[0] * up * aspect, v[4] * up * aspect, v[8] * up * aspect)
        set("uUp", v[1] * up, v[5] * up, v[9] * up)
        set("uForward", -v[2], -v[6], -v[10])
        set("uHorizon", sky[0], sky[1], sky[2])
        set("uZenith", zenith[0], zenith[1], zenith[2])
        GLES20.glUniform1f(GLES20.glGetUniformLocation(skyProgram, "uNight"), if (session.night) 1f else 0f)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(normal)
        GLES20.glDisableVertexAttribArray(color)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, corners)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun uniform(name: String) = GLES20.glGetUniformLocation(cityProgram, name)

    private fun draw(mesh: GlMesh, x: Float, y: Float, z: Float, heading: Float, pitch: Float = 0f, roll: Float = 0f) {
        Camera.model(model, x, y, z, heading, pitch, roll)
        GLES20.glUniformMatrix4fv(uniform("uModel"), 1, false, model, 0)
        mesh.draw(position, normal, color)
    }

    private fun useCity() {
        val drive = session.drive
        GLES20.glUseProgram(cityProgram)
        GLES20.glUniformMatrix4fv(uniform("uViewProjection"), 1, false, camera.viewProjection, 0)
        GLES20.glUniform3f(uniform("uEye"), camera.x, camera.y, camera.z)
        GLES20.glUniform3f(uniform("uFog"), sky[0], sky[1], sky[2])
        GLES20.glUniform1f(uniform("uFar"), camera.far)
        GLES20.glUniform1f(uniform("uNight"), if (session.night) 1f else 0f)
        GLES20.glUniform1f(uniform("uShadow"), 0f)
        GLES20.glUniform3f(uniform("uCar"), drive.x, drive.y + 0.8f, drive.z)
        GLES20.glUniform2f(uniform("uCarDirection"), kotlin.math.sin(drive.heading), kotlin.math.cos(drive.heading))
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glEnableVertexAttribArray(normal)
        GLES20.glEnableVertexAttribArray(color)
    }

    private fun drawWorld() {
        val drive = session.drive
        useCity()
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        // Snapped to a grid so that the speckle of the soil does not swim.
        draw(ground, Math.round(camera.x / 64f) * 64f, 0f, Math.round(camera.z / 64f) * 64f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        Camera.model(model, 0f, 0f, 0f, 0f)
        GLES20.glUniformMatrix4fv(uniform("uModel"), 1, false, model, 0)
        for (chunk in loaded.values) {
            if (camera.sees(chunk.x, chunk.z, CityMeshes.SIZE)) chunk.mesh.draw(position, normal, color)
        }

        drawShadows()

        for (v in drive.traffic.vehicles) {
            if (v.active && camera.sees(v.x, v.z, 6f) && !VehicleMeshes.swallows(v.type, hypot(v.x - camera.x, v.z - camera.z), camera.y - v.y)) draw(vehicles[v.type.ordinal][v.color], v.x, v.y, v.z, v.heading)
        }
        val walkers = session.people
        for (i in 0 until walkers.count) {
            val p = walkers.nearby[i]
            if (camera.sees(p.x, p.z, 1f)) draw(people[p.look.mod(people.size)][p.frame], p.x, 0f, p.z, p.heading)
        }
        for (c in session.trains.carriages) {
            if (camera.sees(c.x, c.z, 8f)) {
                draw(if (c.front) trainFront else trainCar, c.x, com.mux.carz.city.CityMap.METRO_HEIGHT + 0.05f, c.z, c.heading)
            }
        }
        when (camera.mode) {
            CameraMode.CHASE -> draw(player, drive.x, drive.y, drive.z, drive.heading, drive.pitch)
            CameraMode.INSIDE -> draw(openPlayer, drive.x, drive.y, drive.z, drive.heading)
            CameraMode.HOOD -> draw(openPlayer, drive.x, drive.y, drive.z, drive.heading)
        }
    }

    private fun drawShadows() {
        val drive = session.drive
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(uniform("uShadow"), if (session.night) 0.35f else 0.55f)
        fun shade(x: Float, y: Float, z: Float, heading: Float, width: Float, length: Float) {
            Camera.model(model, x, y + 0.11f, z, heading)
            for (i in 0..2) {
                model[i] *= width
                model[8 + i] *= length
            }
            GLES20.glUniformMatrix4fv(uniform("uModel"), 1, false, model, 0)
            shadow.draw(position, normal, color)
        }
        for (v in drive.traffic.vehicles) {
            if (v.active && abs(v.x - camera.x) < 90f && abs(v.z - camera.z) < 90f) {
                shade(v.x, v.y, v.z, v.heading, v.type.width * 0.75f, v.type.length * 0.62f)
            }
        }
        val walkers = session.people
        for (i in 0 until walkers.count) shade(walkers.nearby[i].x, 0f, walkers.nearby[i].z, 0f, 0.5f, 0.5f)
        shade(drive.x, drive.y, drive.z, drive.heading, 1.5f, 2.6f)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUniform1f(uniform("uShadow"), 0f)
    }

    /** The inside of the car goes on top of everything, with its own depth. */
    private fun drawCockpit() {
        val drive = session.drive
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        useCity()
        draw(cockpit, drive.x, drive.y, drive.z, drive.heading)
        // The wheel sits in front of the driver and turns with the steering.
        val s = kotlin.math.sin(drive.heading)
        val c = kotlin.math.cos(drive.heading)
        val side = -0.4f
        val along = 0.34f
        draw(wheel, drive.x + c * side + s * along, drive.y + 0.98f, drive.z - s * side + c * along, drive.heading, 0f, drive.steer * 1.7f)
    }

    private fun drawSigns() {
        GLES20.glUseProgram(signProgram)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(signProgram, "uMatrix"), 1, false, camera.viewProjection, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(signProgram, "uFog"), 1, sky, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(signProgram, "uFar"), camera.far)
        // Signs are lit, so they stay readable at night.
        GLES20.glUniform1f(GLES20.glGetUniformLocation(signProgram, "uLight"), if (session.night) 0.85f else 1f)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, signTexture)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glEnableVertexAttribArray(normal)
        GLES20.glDisableVertexAttribArray(color)
        for (chunk in loaded.values) {
            if (camera.sees(chunk.x, chunk.z, CityMeshes.SIZE)) chunk.signs.drawTextured(position, normal)
        }
    }

    private fun sounds() {
        val drive = session.drive
        val part = (abs(drive.speed) / 44f).coerceIn(0f, 1f)
        audio.engine(0.25f + part * 0.6f, drive.boosting)
        if (drive.traffic.horn > 0f) {
            audio.horn(drive.traffic.horn)
            drive.traffic.horn = 0f
        }
        if (drive.bumps != bumpsHeard) {
            if (drive.bumps > bumpsHeard) audio.play(RaceEvent.CRASH)
            bumpsHeard = drive.bumps
        }
    }

    private fun program(vertex: String, fragment: String, vararg attributes: String): Int {
        fun shader(type: Int, source: String): Int {
            val id = GLES20.glCreateShader(type)
            GLES20.glShaderSource(id, source)
            GLES20.glCompileShader(id)
            val ok = IntArray(1)
            GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { GLES20.glGetShaderInfoLog(id) }
            return id
        }
        val id = GLES20.glCreateProgram()
        GLES20.glAttachShader(id, shader(GLES20.GL_VERTEX_SHADER, vertex))
        GLES20.glAttachShader(id, shader(GLES20.GL_FRAGMENT_SHADER, fragment))
        attributes.forEachIndexed { i, name -> GLES20.glBindAttribLocation(id, i, name) }
        GLES20.glLinkProgram(id)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { GLES20.glGetProgramInfoLog(id) }
        return id
    }
}
