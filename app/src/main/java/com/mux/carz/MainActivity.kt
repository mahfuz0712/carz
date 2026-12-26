package com.mux.carz

import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mux.carz.audio.AudioEngine
import com.mux.carz.data.GameStore
import com.mux.carz.ui.AppState
import com.mux.carz.ui.CarzApp

class MainActivity : ComponentActivity() {
    private val audio = AudioEngine()
    private lateinit var state: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        state = AppState(GameStore(applicationContext), audio)
        audio.musicEnabled = state.settings.music
        audio.effectsEnabled = state.settings.effects
        setContent { CarzApp(state) }
    }

    override fun onResume() {
        super.onResume()
        audio.start()
    }

    override fun onPause() {
        // Leaving the app pauses the race; it stays paused until the player resumes.
        state.pause()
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
