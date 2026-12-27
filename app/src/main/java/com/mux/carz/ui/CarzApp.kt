package com.mux.carz.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.mux.carz.audio.AudioEngine
import com.mux.carz.core.ControlState
import com.mux.carz.data.GameStore
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.Levels
import com.mux.carz.game.Race
import com.mux.carz.game.Scene
import com.mux.carz.game.TimeOfDay
import com.mux.carz.city.CameraMode
import com.mux.carz.render3d.CityView
import com.mux.carz.render3d.DriveHud
import com.mux.carz.render3d.DriveSession
import com.mux.carz.rendering.GameView
import com.mux.carz.rendering.TiltSensor
import com.mux.carz.ui.screens.GarageScreen
import com.mux.carz.ui.screens.LevelScreen
import com.mux.carz.ui.screens.MainMenuScreen
import com.mux.carz.ui.screens.PauseOverlay
import com.mux.carz.ui.screens.RaceSetupScreen
import com.mux.carz.ui.screens.ResultsOverlay
import com.mux.carz.ui.screens.SettingsScreen
import com.mux.carz.ui.screens.UpdateOverlay
import com.mux.carz.update.UpdateController
import com.mux.carz.update.UpdateStage

enum class Screen { MENU, SETUP, LEVELS, GARAGE, SETTINGS, RACE, DRIVE }

/** Holds what must outlive a single composition: navigation, progress and the running race. */
class AppState(val store: GameStore, val audio: AudioEngine, val updates: UpdateController) {
    var screen by mutableStateOf(Screen.MENU)
    var progress by mutableStateOf(store.progress)
        private set
    var carId by mutableStateOf(store.carId)
        private set
    var scene by mutableStateOf(store.scene)
        private set
    var level by mutableIntStateOf(store.progress.unlockedLevel)
    var settings by mutableStateOf(store.settings)
    var race by mutableStateOf<Race?>(null)
    var paused by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var newBest by mutableStateOf(false)
    var coinsAtStart by mutableIntStateOf(0)
    var view: GameView? = null
    var session by mutableStateOf<DriveSession?>(null)
        private set
    var controls = ControlState()
        private set

    val driving: Boolean get() = (screen == Screen.RACE || screen == Screen.DRIVE) && !paused && !finished

    fun save() {
        store.progress = progress
    }

    fun selectScene(next: Scene) {
        scene = next
        store.scene = next
    }

    fun selectCar(id: String) {
        carId = id
        store.carId = id
    }

    fun buyCar(id: String) {
        val car = CarCatalog.byId(id)
        if (!progress.canBuy(car)) return
        progress = progress.buy(car)
        save()
        selectCar(id)
    }

    fun drive(seconds: Float) {
        val before = progress.coins
        progress = progress.drive(seconds)
        if (progress.coins != before) save()
    }

    fun startRace() {
        controls = ControlState(settings.controls, settings.autoThrottle)
        coinsAtStart = progress.coins
        race = Race(Levels.get(level), CarCatalog.byId(carId))
        paused = false
        finished = false
        screen = Screen.RACE
    }

    /** Free driving in the 3D city, by day or night as chosen for races. */
    fun startDrive() {
        controls = ControlState(settings.controls, settings.autoThrottle)
        val camera = CameraMode.entries.getOrElse(settings.camera) { CameraMode.CHASE }
        session = DriveSession(CarCatalog.byId(carId), scene.time == TimeOfDay.NIGHT, settings.batterySaver, camera)
        paused = false
        finished = false
        screen = Screen.DRIVE
    }

    fun nextCamera() {
        val current = session ?: return
        current.camera = CameraMode.entries[(current.camera.ordinal + 1) % CameraMode.entries.size]
        settings = settings.copy(camera = current.camera.ordinal)
        store.settings = settings
    }

    fun nextLevel() {
        level = (level + 1).coerceAtMost(progress.unlockedLevel)
        startRace()
    }

    fun pause() {
        if (screen == Screen.DRIVE) {
            session?.paused = true
            paused = true
            controls.release()
            audio.silenceEngine()
            return
        }
        val current = race ?: return
        if (screen != Screen.RACE || finished) return
        current.pause()
        paused = current.paused
        controls.release()
        audio.silenceEngine()
        save()
    }

    fun resume() {
        race?.resume()
        session?.paused = false
        controls.release()
        paused = false
        view?.resume()
    }

    fun finish() {
        val current = race ?: return
        val result = current.result ?: return
        newBest = store.submit(current.level.number, result.total, current.time)
        progress = progress.complete(current.level.number, current.position)
        save()
        finished = true
    }

    fun quit() {
        audio.silenceEngine()
        save()
        race = null
        view = null
        session = null
        screen = Screen.MENU
    }
}

@Composable
fun CarzApp(state: AppState) {
    BackHandler(enabled = state.screen != Screen.MENU) {
        when {
            state.screen != Screen.RACE && state.screen != Screen.DRIVE -> state.screen = Screen.MENU
            state.finished -> state.quit()
            state.paused -> state.resume()
            else -> state.pause()
        }
    }

    val covered = state.screen == Screen.RACE || state.screen == Screen.DRIVE
    ArcadeBackground(Modifier.fillMaxSize(), state.scene, live = !covered) {
        val back = { state.screen = Screen.MENU }
        when (state.screen) {
            Screen.MENU -> MainMenuScreen(
                car = CarCatalog.byId(state.carId),
                level = Levels.get(state.level),
                progress = state.progress,
                scene = state.scene,
                onRace = { state.screen = Screen.SETUP },
                onDrive = state::startDrive,
                onLevels = { state.screen = Screen.LEVELS },
                onGarage = { state.screen = Screen.GARAGE },
                onSettings = { state.screen = Screen.SETTINGS }
            )
            Screen.SETUP -> RaceSetupScreen(
                Levels.get(state.level), CarCatalog.byId(state.carId), state.scene,
                state::selectScene, state::startRace, back
            )
            Screen.LEVELS -> LevelScreen(
                state.progress, state.level, state.store::record, { state.level = it }, back
            )
            Screen.GARAGE -> GarageScreen(
                state.progress, state.carId, { state.selectCar(it.id) }, { state.buyCar(it.id) }, back
            )
            Screen.SETTINGS -> {
                val context = LocalContext.current
                val gyro = remember { TiltSensor.isSupported(context) }
                SettingsScreen(state.settings, gyro, {
                    state.settings = it
                    state.store.settings = it
                    state.audio.musicEnabled = it.music
                    state.audio.effectsEnabled = it.effects
                    state.audio.musicTrack = it.track
                }, state.store::clearRecords, state.updates, back)
            }
            Screen.RACE -> RaceScreen(state)
            Screen.DRIVE -> DriveScreen(state)
        }
        // Only over the main menu, never in the middle of a race.
        val updates = state.updates
        val pending = updates.update != null && updates.stage != UpdateStage.CHECKING
        if (state.screen == Screen.MENU && pending && !updates.dismissed) UpdateOverlay(updates)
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
                        context, race, state.audio, state.controls, state.settings.tiltSensitivity, state.scene,
                        coins = { state.progress.coins },
                        onDrive = state::drive,
                        onPause = state::pause,
                        onFinish = state::finish
                    ).also { state.view = it }
                }
            )
        }
        if (state.paused) PauseOverlay(state::resume, state::startRace, state::quit)
        if (state.finished) {
            ResultsOverlay(
                race, state.newBest, state.progress.coins - state.coinsAtStart,
                state::nextLevel, state::startRace, state::quit
            )
        }
    }
}

@Composable
private fun DriveScreen(state: AppState) {
    val session = state.session ?: return
    Box(Modifier.fillMaxSize()) {
        key(session) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context -> CityView(context, session, state.controls, state.audio) }
            )
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    DriveHud(context, session, state.controls, state.settings.tiltSensitivity, state.audio, state::pause, state::nextCamera)
                },
                // The HUD stops redrawing while paused; this restarts it.
                update = { if (!state.paused) it.invalidate() }
            )
        }
        if (state.paused) PauseOverlay(state::resume, state::startDrive, state::quit)
    }
}
