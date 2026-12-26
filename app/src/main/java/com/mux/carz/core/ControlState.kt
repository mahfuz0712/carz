package com.mux.carz.core

import com.mux.carz.game.DriveInput
import kotlin.math.abs
import kotlin.math.sign

enum class ControlMode(val title: String) {
    BUTTONS("LEFT / RIGHT BUTTONS"),
    GYRO("GYROSCOPE (TILT)"),
    MOUSE("MOUSE"),
    GAMEPAD("GAMEPAD")
}

enum class PadButton { LEFT, RIGHT, GAS, BRAKE, NITRO }

/** Collects every input source and reads only the ones that belong to the chosen mode. */
class ControlState(var mode: ControlMode = ControlMode.BUTTONS, var autoThrottle: Boolean = false) {
    var touch: Set<Control> = emptySet()
    var tiltSteer = 0f
    var mouseSteer = 0f
    var mouseGas = false
    var mouseBrake = false
    var mouseNitro = false
    var stick = 0f
    var triggerGas = false
    var triggerBrake = false
    val pad = HashSet<PadButton>()

    fun release() {
        touch = emptySet()
        tiltSteer = 0f
        mouseSteer = 0f
        mouseGas = false
        mouseBrake = false
        mouseNitro = false
        stick = 0f
        triggerGas = false
        triggerBrake = false
        pad.clear()
    }

    fun input(): DriveInput {
        val buttons = (if (Control.RIGHT in touch) 1f else 0f) - (if (Control.LEFT in touch) 1f else 0f)
        val dpad = (if (PadButton.RIGHT in pad) 1f else 0f) - (if (PadButton.LEFT in pad) 1f else 0f)
        val steer = when (mode) {
            ControlMode.BUTTONS -> buttons
            ControlMode.GYRO -> tiltSteer
            ControlMode.MOUSE -> mouseSteer
            ControlMode.GAMEPAD -> if (dpad != 0f) dpad else stick
        }
        val mouse = mode == ControlMode.MOUSE
        val gamepad = mode == ControlMode.GAMEPAD
        return DriveInput(
            steer = steer.coerceIn(-1f, 1f),
            throttle = autoThrottle || Control.GAS in touch || (mouse && mouseGas) ||
                (gamepad && (triggerGas || PadButton.GAS in pad)),
            brake = Control.BRAKE in touch || (mouse && mouseBrake) ||
                (gamepad && (triggerBrake || PadButton.BRAKE in pad)),
            nitro = Control.NITRO in touch || (mouse && mouseNitro) || (gamepad && PadButton.NITRO in pad)
        )
    }

    companion object {
        private const val DEAD_ZONE = 0.12f

        fun applyDeadZone(value: Float): Float =
            if (abs(value) < DEAD_ZONE) 0f else sign(value) * (abs(value) - DEAD_ZONE) / (1f - DEAD_ZONE)

        /**
         * Steering from gravity along the phone's long edge. [rotation] is the display rotation in
         * quarter turns (1 or 3 in landscape).
         */
        fun tiltSteer(gravityX: Float, gravityY: Float, rotation: Int, sensitivity: Float): Float {
            val across = when (rotation) {
                1 -> gravityY
                3 -> -gravityY
                2 -> gravityX
                else -> -gravityX
            }
            return applyDeadZone((across / 4.5f * sensitivity).coerceIn(-1f, 1f))
        }
    }
}
