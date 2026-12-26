package com.mux.carz.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.mux.carz.audio.AudioEngine
import com.mux.carz.data.GameStore
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.Race
import com.mux.carz.game.TrackCatalog
import com.mux.carz.rendering.GameView
import com.mux.carz.ui.screens.GarageScreen
import com.mux.carz.ui.screens.MainMenuScreen
import com.mux.carz.ui.screens.PauseOverlay
import com.mux.carz.ui.screens.ResultsOverlay
import com.mux.carz.ui.screens.SettingsScreen
import com.mux.carz.ui.screens.TrackScreen

enum class Screen { MENU, GARAGE, TRACKS, SETTINGS, RACE }

/** Holds what must outlive a single composition: navigation and the running race. */
class AppState(val store: GameStore, val audio: AudioEngine) {
    var screen by mutableStateOf(Screen.MENU)
    var carId by mutableStateOf(store.carId)
    var trackId by mutableStateOf(store.trackId)
    var settings by mutableStateOf(store.settings)
    var race by mutableStateOf<Race?>(null)
    var paused by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var newBest by mutableStateOf(false)
    var view: GameView? = null

    fun startRace() {
        race = Race(TrackCatalog.byId(trackId), CarCatalog.byId(carId))
        paused = false
        finished = false
        screen = Screen.RACE
    }

    fun pause() {
        val current = race ?: return
        if (screen != Screen.RACE || finished) return
        current.pause()
        paused = current.paused
        audio.silenceEngine()
    }

    fun resume() {
        race?.resume()
        paused = false
        view?.resume()
    }

    fun finish() {
        val current = race ?: return
        val result = current.result ?: return
        newBest = store.submit(current.track.id, result.total, current.time)
        finished = true
    }

    fun quit() {
        audio.silenceEngine()
        race = null
        view = null
        screen = Screen.MENU
    }
}

@Composable
fun CarzApp(state: AppState) {
    BackHandler(enabled = state.screen != Screen.MENU) {
        when {
            state.screen != Screen.RACE -> state.screen = Screen.MENU
            state.finished -> state.quit()
            state.paused -> state.resume()
            else -> state.pause()
        }
    }

    HudBackground(Modifier.fillMaxSize()) {
        val back = { state.screen = Screen.MENU }
        when (state.screen) {
            Screen.MENU -> MainMenuScreen(
                car = CarCatalog.byId(state.carId),
                track = TrackCatalog.byId(state.trackId),
                record = state.store.record(state.trackId),
                onRace = state::startRace,
                onGarage = { state.screen = Screen.GARAGE },
                onTracks = { state.screen = Screen.TRACKS },
                onSettings = { state.screen = Screen.SETTINGS }
            )
            Screen.GARAGE -> GarageScreen(state.carId, {
                state.carId = it
                state.store.carId = it
            }, back)
            Screen.TRACKS -> TrackScreen(state.trackId, state.store::record, {
                state.trackId = it
                state.store.trackId = it
            }, back)
            Screen.SETTINGS -> SettingsScreen(state.settings, {
                state.settings = it
                state.store.settings = it
                state.audio.musicEnabled = it.music
                state.audio.effectsEnabled = it.effects
            }, state.store::clearRecords, back)
            Screen.RACE -> RaceScreen(state)
        }
    }
}

@Composable
private fun RaceScreen(state: AppState) {
    val race = state.race ?: return
    Box(Modifier.fillMaxSize()) {
        // A new race gets a new view.
        key(race) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    GameView(
                        context, race, state.audio, state.settings.autoThrottle,
                        onPause = state::pause, onFinish = state::finish
                    ).also { state.view = it }
                }
            )
        }
        if (state.paused) PauseOverlay(state::resume, state::startRace, state::quit)
        if (state.finished) ResultsOverlay(race, state.newBest, state::startRace, state::quit)
    }
}
