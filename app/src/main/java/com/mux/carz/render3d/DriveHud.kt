package com.mux.carz.render3d

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import com.mux.carz.audio.AudioEngine
import com.mux.carz.city.RoadKind
import com.mux.carz.core.Control
import com.mux.carz.core.ControlMode
import com.mux.carz.core.ControlState
import com.mux.carz.core.TouchLayout
import com.mux.carz.core.Zone
import com.mux.carz.rendering.Brush
import com.mux.carz.rendering.TiltSensor
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Speed, area name, mini map and the driving buttons, drawn over the 3D picture. */
class DriveHud(
    context: Context,
    private val session: DriveSession,
    private val controlState: ControlState,
    private val tiltSensitivity: Float,
    private val audio: AudioEngine,
    private val onPause: () -> Unit,
    private val onCamera: () -> Unit
) : View(context) {
    private val brush = Brush()
    private var layout: TouchLayout? = null
    private var horn = Zone(0f, 0f, 0f, 0f)
    private var view = Zone(0f, 0f, 0f, 0f)
    private var hornDown = false
    private var viewDown = false
    private val tilt = TiltSensor(context) { x, y ->
        controlState.tiltSteer = ControlState.tiltSteer(x, y, display?.rotation ?: 1, tiltSensitivity)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        layout = TouchLayout(w.toFloat(), h.toFloat(), controlState.autoThrottle, controlState.mode)
        val u = h / 100f
        horn = Zone(w - 29f * u, 5f * u, w - 17f * u, 17f * u)
        view = Zone(w - 43f * u, 5f * u, w - 31f * u, 17f * u)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isFocusableInTouchMode = true
        requestFocus()
        if (controlState.mode == ControlMode.GYRO) tilt.start()
    }

    override fun onDetachedFromWindow() {
        tilt.stop()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && controlState.mode == ControlMode.GYRO) tilt.start() else tilt.stop()
    }

    override fun onDraw(canvas: Canvas) {
        val controls = layout ?: return
        brush.canvas = canvas
        val u = height / 100f
        val drive = session.drive

        brush.round(4f * u, 4f * u, 46f * u, 20f * u, 4f * u, PANEL)
        brush.text("${(abs(drive.speed) * 3.6f).toInt()}", 15f * u, 15f * u, 10f * u, INK)
        brush.text(if (drive.speed < -0.5f) "km/h  R" else "km/h", 25f * u, 14.5f * u, 4f * u, INK, Paint.Align.LEFT)
        brush.text(session.map.zoneAt(drive.x, drive.z).name, 25f * u, 9.5f * u, 3.6f * u, ORANGE, Paint.Align.LEFT)
        brush.rect(8f * u, 17f * u, 8f * u + 34f * u * drive.nitro, 18.5f * u, BLUE)

        miniMap(u)

        for ((control, zone) in controls.zones) button(zone, control, control in controlState.touch)
        brush.circle(horn.cx, horn.cy, (horn.right - horn.left) / 2f, if (hornDown) ORANGE else PANEL)
        brush.text("HORN", horn.cx, horn.cy + 1.3f * u, 3.6f * u, INK)
        brush.circle(view.cx, view.cy, (view.right - view.left) / 2f, if (viewDown) ORANGE else PANEL)
        brush.text("CAM", view.cx, view.cy + 1.3f * u, 3.6f * u, INK)

        if (!session.paused) postInvalidateOnAnimation()
    }

    private fun button(zone: Zone, control: Control, down: Boolean) {
        val r = (zone.right - zone.left) / 2f
        val color = when (control) {
            Control.GAS -> GREEN
            Control.BRAKE -> RED
            Control.NITRO -> BLUE
            else -> PANEL
        }
        brush.circle(zone.cx, zone.cy, r, if (down) color or (0xFF shl 24) else (color and 0x00FFFFFF) or (0xA0 shl 24))
        when (control) {
            Control.LEFT -> brush.triangle(zone.cx - r * 0.4f, zone.cy, zone.cx + r * 0.3f, zone.cy - r * 0.4f, zone.cx + r * 0.3f, zone.cy + r * 0.4f, INK)
            Control.RIGHT -> brush.triangle(zone.cx + r * 0.4f, zone.cy, zone.cx - r * 0.3f, zone.cy - r * 0.4f, zone.cx - r * 0.3f, zone.cy + r * 0.4f, INK)
            Control.PAUSE -> for (s in -1..1 step 2) brush.rect(zone.cx + s * r * 0.3f - r * 0.12f, zone.cy - r * 0.45f, zone.cx + s * r * 0.3f + r * 0.12f, zone.cy + r * 0.45f, INK)
            else -> brush.text(control.name, zone.cx, zone.cy + r * 0.14f, r * 0.42f, -1)
        }
    }

    /** North-up map of the streets around the car. */
    private fun miniMap(u: Float) {
        val drive = session.drive
        val size = 30f * u
        val left = width / 2f - size / 2f
        val top = 3f * u
        val cx = left + size / 2f
        val cy = top + size / 2f
        val scale = size / 260f
        brush.round(left, top, left + size, top + size, 3f * u, PANEL)
        brush.canvas.save()
        brush.canvas.clipRect(left, top, left + size, top + size)
        for ((ax, bx) in session.map.metro.zipWithNext()) {
            brush.line(
                cx + (ax.first - drive.x) * scale, cy + (ax.second - drive.z) * scale,
                cx + (bx.first - drive.x) * scale, cy + (bx.second - drive.z) * scale, u * 2.6f, METRO
            )
        }
        for (e in session.map.edgeGrid.around(drive.x, drive.z, 140f)) {
            val big = e.kind == RoadKind.MAIN || e.kind == RoadKind.EXPRESS || e.kind == RoadKind.FLYOVER
            brush.line(
                cx + (e.a.x - drive.x) * scale, cy + (e.a.z - drive.z) * scale,
                cx + (e.b.x - drive.x) * scale, cy + (e.b.z - drive.z) * scale,
                if (big) u * 1.4f else if (e.kind == RoadKind.STREET) u * 0.9f else u * 0.45f,
                when (e.kind) {
                    RoadKind.MAIN -> ORANGE
                    RoadKind.EXPRESS -> GREEN
                    RoadKind.FLYOVER -> BLUE
                    else -> MUTED
                }
            )
        }
        brush.canvas.restore()
        val fx = sin(drive.heading)
        val fz = cos(drive.heading)
        brush.triangle(
            cx + fx * 2.6f * u, cy + fz * 2.6f * u,
            cx - fx * 1.6f * u + fz * 1.5f * u, cy - fz * 1.6f * u - fx * 1.5f * u,
            cx - fx * 1.6f * u - fz * 1.5f * u, cy - fz * 1.6f * u + fx * 1.5f * u, RED or (0xFF shl 24)
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val controls = layout ?: return false
        val action = event.actionMasked
        val released = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
        if (controlState.mode == ControlMode.MOUSE && event.isFromSource(InputDevice.SOURCE_MOUSE) &&
            !(action == MotionEvent.ACTION_DOWN && (controls.hit(event.x, event.y) == Control.PAUSE || view.contains(event.x, event.y)))
        ) {
            mouse(event, released)
            return true
        }
        val next = HashSet<Control>()
        var pressing = false
        var viewing = false
        if (!released) {
            for (i in 0 until event.pointerCount) {
                if (action == MotionEvent.ACTION_POINTER_UP && i == event.actionIndex) continue
                controls.hit(event.getX(i), event.getY(i))?.let { next += it }
                if (horn.contains(event.getX(i), event.getY(i))) pressing = true
                if (view.contains(event.getX(i), event.getY(i))) viewing = true
            }
        }
        if (pressing && !hornDown) audio.horn(1f)
        hornDown = pressing
        if (viewing && !viewDown) onCamera()
        viewDown = viewing
        val pausePressed = Control.PAUSE in next && Control.PAUSE !in controlState.touch
        controlState.touch = next
        if (pausePressed) onPause()
        return true
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if (controlState.mode != ControlMode.MOUSE) return super.onHoverEvent(event)
        mouse(event, released = false)
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (controlState.mode != ControlMode.MOUSE || !event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            return super.onGenericMotionEvent(event)
        }
        mouse(event, released = false)
        return true
    }

    private fun mouse(event: MotionEvent, released: Boolean) {
        if (width == 0) return
        controlState.mouseSteer = ((event.x - width / 2f) / (width / 4f)).coerceIn(-1f, 1f)
        val buttons = if (released) 0 else event.buttonState
        controlState.mouseGas = buttons and MotionEvent.BUTTON_PRIMARY != 0
        controlState.mouseBrake = buttons and MotionEvent.BUTTON_SECONDARY != 0
        controlState.mouseNitro = buttons and MotionEvent.BUTTON_TERTIARY != 0
    }

    private companion object {
        val PANEL = 0xD9FFFFFF.toInt()
        val INK = 0xFF1F2A44.toInt()
        val MUTED = 0xFF8A93A8.toInt()
        val METRO = 0x8014A3A3.toInt()
        val ORANGE = 0xFFFF7A1A.toInt()
        val BLUE = 0xFF1E88E5.toInt()
        val GREEN = 0xFF2EB85C.toInt()
        val RED = 0xFFE53935.toInt()
    }
}
