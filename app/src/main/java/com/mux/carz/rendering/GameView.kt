package com.mux.carz.rendering

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import com.mux.carz.audio.AudioEngine
import com.mux.carz.core.Control
import com.mux.carz.core.FixedStepClock
import com.mux.carz.core.TouchLayout
import com.mux.carz.game.Race
import com.mux.carz.game.RaceEvent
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
    private val autoThrottle: Boolean,
    private val onPause: () -> Unit,
    private val onFinish: () -> Unit
) : View(context) {
    private val clock = FixedStepClock()
    private val road = RoadRenderer()
    private val hud = HudRenderer()
    private var layout: TouchLayout? = null
    private var held = emptySet<Control>()
    private var lastFrame = 0L
    private var finishReported = false
    private var finishDelay = 1.5f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        layout = TouchLayout(w.toFloat(), h.toFloat(), autoThrottle)
    }

    override fun onDraw(canvas: Canvas) {
        val controls = layout ?: return
        val now = System.nanoTime()
        val frame = if (lastFrame == 0L) 0f else (now - lastFrame) / 1_000_000_000f
        lastFrame = now

        val input = controls.input(held)
        repeat(clock.advance(frame)) { race.update(input, clock.step) }
        playEvents()

        road.draw(canvas, race, input.brake)
        hud.draw(canvas, race, controls, held)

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
        held = emptySet()
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val controls = layout ?: return false
        val action = event.actionMasked
        val next = HashSet<Control>()
        if (action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
            for (i in 0 until event.pointerCount) {
                if (action == MotionEvent.ACTION_POINTER_UP && i == event.actionIndex) continue
                controls.hit(event.getX(i), event.getY(i))?.let { next += it }
            }
        }
        val pausePressed = Control.PAUSE in next && Control.PAUSE !in held
        held = next
        if (pausePressed && race.phase != RacePhase.FINISHED) onPause()
        return true
    }
}
