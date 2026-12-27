package com.mux.carz.render3d

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import com.mux.carz.audio.AudioEngine
import com.mux.carz.city.Camera
import com.mux.carz.city.CityMeshes
import com.mux.carz.city.Mesh
import com.mux.carz.city.Sign
import com.mux.carz.city.VehicleMeshes
import com.mux.carz.city.VehicleType
import com.mux.carz.core.ControlState
import com.mux.carz.core.FixedStepClock
import com.mux.carz.game.RaceEvent
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** The OpenGL picture of the city. The simulation also steps here, once per frame. */
class CityView(
    context: Context,
    private val session: DriveSession,
    private val controls: ControlState,
    private val audio: AudioEngine
) : GLSurfaceView(context), GLSurfaceView.Renderer {
    private val clock = FixedStepClock()
    private val camera = Camera()
    private var lastFrame = 0L
    private var aspect = 2f
    private var bumpsHeard = 0

    private var colorProgram = 0
    private var signProgram = 0
    private var signTexture = 0
    private lateinit var chunks: List<Pair<CityMeshes.Chunk, Pair<GlMesh, GlMesh>>>
    private lateinit var vehicles: Array<Array<GlMesh>>
    private lateinit var people: Array<GlMesh>
    private lateinit var player: GlMesh
    private lateinit var ground: GlMesh
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)

    private val sky = if (session.night) floatArrayOf(0.05f, 0.07f, 0.17f) else floatArrayOf(0.70f, 0.80f, 0.88f)
    private val tint = if (session.night) floatArrayOf(0.36f, 0.39f, 0.56f) else floatArrayOf(1f, 0.98f, 0.95f)

    init {
        setEGLContextClientVersion(2)
        // Road markings sit centimetres above the ground, which needs a fine depth buffer.
        setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        setRenderer(this)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        colorProgram = program(COLOR_VERTEX, COLOR_FRAGMENT)
        signProgram = program(SIGN_VERTEX, SIGN_FRAGMENT)
        signTexture = SignAtlas.upload()
        fun upload(mesh: Mesh) = GlMesh(mesh.data, mesh.size, Mesh.STRIDE)
        chunks = session.meshes.chunks.map { it to (upload(it.mesh) to signs(it.signs)) }
        vehicles = Array(VehicleType.entries.size) { t ->
            Array(4) { upload(VehicleMeshes.build(VehicleType.entries[t], it)) }
        }
        people = Array(4) { upload(VehicleMeshes.person(it)) }
        player = upload(VehicleMeshes.player(session.spec.color, session.spec.accent))
        ground = upload(Mesh().apply { flat(-CityMeshes.SIZE * 6, -CityMeshes.SIZE * 6, CityMeshes.SIZE * 6, CityMeshes.SIZE * 6, 0f, 0xFF8F8A68.toInt()) })
        GLES20.glClearColor(sky[0], sky[1], sky[2], 1f)
        lastFrame = 0L
        clock.reset()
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
            val top = s.text * SignAtlas.ROW
            val bottom = top + SignAtlas.ROW
            val corners = floatArrayOf(
                lx, s.y - s.halfHeight, lz, 0f, bottom, rx, s.y - s.halfHeight, rz, 1f, bottom, rx, s.y + s.halfHeight, rz, 1f, top,
                lx, s.y - s.halfHeight, lz, 0f, bottom, rx, s.y + s.halfHeight, rz, 1f, top, lx, s.y + s.halfHeight, lz, 0f, top
            )
            corners.copyInto(data, i)
            i += corners.size
        }
        return GlMesh(data, data.size, 5)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1)
    }

    override fun onDrawFrame(gl: GL10?) {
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
        camera.follow(drive.x, drive.z, drive.heading, drive.speed, aspect, frame.coerceAtMost(0.1f))

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(colorProgram)
        val position = GLES20.glGetAttribLocation(colorProgram, "aPosition")
        val color = GLES20.glGetAttribLocation(colorProgram, "aColor")
        val matrix = GLES20.glGetUniformLocation(colorProgram, "uMatrix")
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(colorProgram, "uTint"), 1, tint, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(colorProgram, "uFog"), 1, sky, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(colorProgram, "uNight"), if (session.night) 1f else 0f)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glEnableVertexAttribArray(color)

        fun draw(mesh: GlMesh, x: Float, z: Float, heading: Float) {
            Camera.model(model, x, z, heading)
            Camera.multiply(mvp, camera.viewProjection, model)
            GLES20.glUniformMatrix4fv(matrix, 1, false, mvp, 0)
            mesh.draw(position, color, 3)
        }

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        draw(ground, camera.x, camera.z, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        GLES20.glUniformMatrix4fv(matrix, 1, false, camera.viewProjection, 0)
        for ((chunk, meshes) in chunks) {
            if (camera.sees(chunk.x, chunk.z, CityMeshes.SIZE)) meshes.first.draw(position, color, 3)
        }
        for (v in drive.traffic.vehicles) {
            if (v.active && camera.sees(v.x, v.z, 6f)) draw(vehicles[v.type.ordinal][v.color], v.x, v.z, v.heading)
        }
        val walkers = session.people
        for (i in 0 until walkers.count) {
            val p = walkers.nearby[i]
            if (camera.sees(p.x, p.z, 1f)) draw(people[i % people.size], p.x, p.z, p.heading)
        }
        draw(player, drive.x, drive.z, drive.heading)
        GLES20.glDisableVertexAttribArray(color)

        drawSigns()
    }

    private fun drawSigns() {
        GLES20.glUseProgram(signProgram)
        val position = GLES20.glGetAttribLocation(signProgram, "aPosition")
        val uv = GLES20.glGetAttribLocation(signProgram, "aUv")
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(signProgram, "uMatrix"), 1, false, camera.viewProjection, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(signProgram, "uFog"), 1, sky, 0)
        // Signs are lit, so they stay readable at night.
        GLES20.glUniform1f(GLES20.glGetUniformLocation(signProgram, "uLight"), if (session.night) 0.85f else 1f)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, signTexture)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glEnableVertexAttribArray(uv)
        for ((chunk, meshes) in chunks) {
            if (camera.sees(chunk.x, chunk.z, CityMeshes.SIZE)) meshes.second.draw(position, uv, 2)
        }
        GLES20.glDisableVertexAttribArray(uv)
    }

    private fun sounds() {
        val drive = session.drive
        val part = (kotlin.math.abs(drive.speed) / 38f).coerceIn(0f, 1f)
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

    private fun program(vertex: String, fragment: String): Int {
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
        GLES20.glLinkProgram(id)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { GLES20.glGetProgramInfoLog(id) }
        return id
    }

    private companion object {
        const val COLOR_VERTEX = """
            uniform mat4 uMatrix;
            uniform vec3 uTint;
            uniform float uNight;
            attribute vec3 aPosition;
            attribute vec3 aColor;
            varying vec3 vColor;
            varying float vFog;
            void main() {
                gl_Position = uMatrix * vec4(aPosition, 1.0);
                float window = step(1.5, aColor.r);
                vec3 base = vec3(aColor.r - 2.0 * window, aColor.g, aColor.b);
                vColor = mix(base * uTint, vec3(1.0, 0.82, 0.45), window * uNight);
                vFog = clamp((gl_Position.w - 90.0) / 210.0, 0.0, 1.0);
            }
        """
        const val COLOR_FRAGMENT = """
            precision mediump float;
            uniform vec3 uFog;
            varying vec3 vColor;
            varying float vFog;
            void main() { gl_FragColor = vec4(mix(vColor, uFog, vFog), 1.0); }
        """
        const val SIGN_VERTEX = """
            uniform mat4 uMatrix;
            attribute vec3 aPosition;
            attribute vec2 aUv;
            varying vec2 vUv;
            varying float vFog;
            void main() {
                gl_Position = uMatrix * vec4(aPosition, 1.0);
                vUv = aUv;
                vFog = clamp((gl_Position.w - 90.0) / 210.0, 0.0, 1.0);
            }
        """
        const val SIGN_FRAGMENT = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec3 uFog;
            uniform float uLight;
            varying vec2 vUv;
            varying float vFog;
            void main() { gl_FragColor = vec4(mix(texture2D(uTexture, vUv).rgb * uLight, uFog, vFog), 1.0); }
        """
    }
}
