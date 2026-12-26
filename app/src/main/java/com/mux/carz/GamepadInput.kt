package com.mux.carz

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.mux.carz.core.ControlState
import com.mux.carz.core.PadButton
import kotlin.math.abs
import kotlin.math.max

/** Maps controller (and keyboard) events onto the control state while driving. */
object GamepadInput {
    private fun button(keyCode: Int): PadButton? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> PadButton.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> PadButton.RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> PadButton.GAS
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L2,
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> PadButton.BRAKE
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_SPACE -> PadButton.NITRO
        else -> null
    }

    fun key(event: KeyEvent, state: ControlState): Boolean {
        val button = button(event.keyCode) ?: return false
        if (event.action == KeyEvent.ACTION_DOWN) state.pad += button else state.pad -= button
        return true
    }

    fun motion(event: MotionEvent, state: ControlState): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.actionMasked != MotionEvent.ACTION_MOVE) {
            return false
        }
        val hat = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val stick = event.getAxisValue(MotionEvent.AXIS_X)
        state.stick = ControlState.applyDeadZone(if (abs(hat) > 0.5f) hat else stick)
        state.triggerGas = max(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS)
        ) > 0.3f
        state.triggerBrake = max(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE)
        ) > 0.3f
        return true
    }
}
