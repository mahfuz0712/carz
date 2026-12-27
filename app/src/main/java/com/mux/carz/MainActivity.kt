package com.mux.carz

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mux.carz.audio.AudioEngine
import com.mux.carz.core.ControlMode
import com.mux.carz.data.GameStore
import com.mux.carz.ui.AppState
import com.mux.carz.ui.CarzApp
import com.mux.carz.ui.Screen
import com.mux.carz.update.UpdateController
import com.mux.carz.update.UpdateJob

class MainActivity : ComponentActivity() {
    private val audio = AudioEngine()
    private lateinit var state: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        state = AppState(GameStore(applicationContext), audio, UpdateController(applicationContext))
        audio.musicEnabled = state.settings.music
        audio.effectsEnabled = state.settings.effects
        audio.musicTrack = state.settings.track
        setContent { CarzApp(state) }
        state.updates.check()
        UpdateJob.schedule(applicationContext)
        askForNotifications()
    }

    /** Asked once; without it the game still shows updates when it is opened. */
    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("updates", MODE_PRIVATE)
        if (prefs.getBoolean("asked", false)) return
        prefs.edit().putBoolean("asked", true).apply()
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_START && (state.screen == Screen.RACE || state.screen == Screen.DRIVE)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                if (state.paused) state.resume() else state.pause()
            }
            return true
        }
        // While paused or in menus the pad moves focus instead of driving.
        if (state.driving && state.controls.mode == ControlMode.GAMEPAD &&
            GamepadInput.key(event, state.controls)
        ) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (state.driving && state.controls.mode == ControlMode.GAMEPAD &&
            GamepadInput.motion(event, state.controls)
        ) return true
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onResume() {
        super.onResume()
        audio.start()
    }

    override fun onPause() {
        // Leaving the app pauses the race; it stays paused until the player resumes.
        state.pause()
        state.save()
        audio.stop()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
    }
}
