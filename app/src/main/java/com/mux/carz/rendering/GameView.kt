package com.mux.carz.rendering

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import com.mux.carz.audio.AudioEngine
import com.mux.carz.core.Control
import com.mux.carz.core.ControlMode
import com.mux.carz.core.ControlState
import com.mux.carz.core.FixedStepClock
import com.mux.carz.core.TouchLayout
import com.mux.carz.game.Race
import com.mux.carz.game.RaceEvent
import com.mux.carz.game.Scene
import com.mux.carz.game.RacePhase
import com.mux.carz.game.VehiclePhysics

/**
 * Vsync-driven game loop: each frame advances the race in fixed steps, then draws.
 * The loop stops while paused, so a paused race costs no battery.
 */
class GameView(
    context: Context,
    private val race: Race,
    private val audio: AudioEngine,
    private val controlState: ControlState,
    private val tiltSensitivity: Float,
    scene: Scene,
    private val coins: () -> Int,
    private val onDrive: (Float) -> Unit,
    private val onPause: () -> Unit,
    private val onFinish: () -> Unit
) : View(context) {
    private val clock = FixedStepClock()
    private val road = RoadRenderer(scene)
    private val hud = HudRenderer()
    private var layout: TouchLayout? = null
    private val tilt = TiltSensor(context) { x, y ->
        controlState.tiltSteer =
            ControlState.tiltSteer(x, y, display?.rotation ?: 1, tiltSensitivity)
    }
    private var lastFrame = 0L
    private var finishReported = false
    private var finishDelay = 1.5f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        layout = TouchLayout(w.toFloat(), h.toFloat(), controlState.autoThrottle, controlState.mode)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Gamepad and mouse events go to the focused view.
        isFocusableInTouchMode = true
        requestFocus()
        updateSensor(windowVisibility)
    }

    override fun onDetachedFromWindow() {
        tilt.stop()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateSensor(visibility)
    }

    private fun updateSensor(visibility: Int) {
        if (visibility == VISIBLE && controlState.mode == ControlMode.GYRO) tilt.start() else tilt.stop()
    }

    override fun onDraw(canvas: Canvas) {
        val controls = layout ?: return
        val now = System.nanoTime()
        val frame = if (lastFrame == 0L) 0f else (now - lastFrame) / 1_000_000_000f
        lastFrame = now

        val input = controlState.input()
        repeat(clock.advance(frame)) { race.update(input, clock.step) }
        val driven = race.collectDriving()
        if (driven > 0f) onDrive(driven)
        playEvents()

        road.draw(canvas, race, input.brake, width.toFloat(), height.toFloat())
        hud.draw(canvas, race, controls, controlState.touch, coins())

        if (race.phase == RacePhase.FINISHED) {
            finishDelay -= frame
            if (finishDelay <= 0f && !finishReported) {
                finishReported = true
                audio.silenceEngine()
                post(onFinish)
            }
        }
        if (!race.paused) postInvalidateOnAnimation()
    }

    private fun playEvents() {
        for (event in race.drainEvents()) {
            audio.play(event)
            if (event == RaceEvent.GO) audio.play(RaceEvent.COUNT, pitch = 2f)
        }
        val player = race.player
        if (race.phase == RacePhase.RACING && !race.paused) {
            val revs = VehiclePhysics.revs(player.speed, player.spec.topSpeed)
            val gear = VehiclePhysics.gear(player.speed, player.spec.topSpeed)
            audio.engine(0.25f + revs * 0.5f + gear * 0.04f, player.boosting)
        }
    }

    /** Restart the frame timer and loop after a pause. */
    fun resume() {
        lastFrame = 0L
        clock.reset()
        controlState.release()
        requestFocus()
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val controls = layout ?: return false
        val action = event.actionMasked
        val released = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
        if (controlState.mode == ControlMode.MOUSE && event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            if (action == MotionEvent.ACTION_DOWN && controls.hit(event.x, event.y) == Control.PAUSE) {
                requestPause()
            } else {
                mouse(event, released)
            }
            return true
        }
        val next = HashSet<Control>()
        if (!released) {
            for (i in 0 until event.pointerCount) {
                if (action == MotionEvent.ACTION_POINTER_UP && i == event.actionIndex) continue
                controls.hit(event.getX(i), event.getY(i))?.let { next += it }
            }
        }
        val pausePressed = Control.PAUSE in next && Control.PAUSE !in controlState.touch
        controlState.touch = next
        if (pausePressed) requestPause()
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

    /** Pointer position steers; left button is gas, right is brake, middle is nitro. */
    private fun mouse(event: MotionEvent, released: Boolean) {
        if (width == 0) return
        controlState.mouseSteer = ((event.x - width / 2f) / (width / 4f)).coerceIn(-1f, 1f)
        val buttons = if (released) 0 else event.buttonState
        controlState.mouseGas = buttons and MotionEvent.BUTTON_PRIMARY != 0
        controlState.mouseBrake = buttons and MotionEvent.BUTTON_SECONDARY != 0
        controlState.mouseNitro = buttons and MotionEvent.BUTTON_TERTIARY != 0
    }

    private fun requestPause() {
        if (race.phase != RacePhase.FINISHED) onPause()
    }
}
