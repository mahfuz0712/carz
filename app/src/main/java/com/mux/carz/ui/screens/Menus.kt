package com.mux.carz.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.mux.carz.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mux.carz.audio.MusicTracks
import com.mux.carz.update.UpdateController
import com.mux.carz.update.UpdateStage
import com.mux.carz.AppInfo
import com.mux.carz.BuildConfig
import com.mux.carz.core.ControlMode
import com.mux.carz.data.Record
import com.mux.carz.data.Settings
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.CarSpec
import com.mux.carz.game.Cup
import com.mux.carz.game.EnvironmentType
import com.mux.carz.game.Level
import com.mux.carz.game.Levels
import com.mux.carz.game.Progress
import com.mux.carz.game.Scene
import com.mux.carz.game.TimeOfDay
import com.mux.carz.ui.ArcadeButton
import com.mux.carz.ui.ArcadeCard
import com.mux.carz.ui.ArcadeText
import com.mux.carz.ui.ArcadeTitle
import com.mux.carz.ui.CarPreview
import com.mux.carz.ui.Palette
import com.mux.carz.ui.ScenePreview
import com.mux.carz.utils.formatTime

@Composable
private fun CoinBadge(coins: Int) {
    ArcadeCard { ArcadeText("● $coins GOLD", color = Palette.gold, size = 16.sp, bold = true) }
}

@Composable
private fun Page(title: String, coins: Int?, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .background(Color(0x55102040))
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArcadeButton("◀ BACK", color = Palette.orange, onClick = onBack)
            Spacer(Modifier.width(16.dp))
            ArcadeTitle(title, 26.sp)
            Spacer(Modifier.weight(1f))
            if (coins != null) CoinBadge(coins)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
fun MainMenuScreen(
    car: CarSpec,
    level: Level,
    progress: Progress,
    scene: Scene,
    onRace: () -> Unit,
    onDrive: () -> Unit,
    onLevels: () -> Unit,
    onGarage: () -> Unit,
    onSettings: () -> Unit
) {
    Row(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
            Image(
                painterResource(R.drawable.carz_logo), AppInfo.NAME, Modifier.height(150.dp).width(280.dp)
            )
            Spacer(Modifier.height(6.dp))
            ArcadeCard(Modifier.width(280.dp)) {
                CarPreview(car, Modifier.fillMaxWidth().height(76.dp))
                ArcadeText(car.name, size = 18.sp, bold = true)
                ArcadeText("Level ${level.number} · ${level.name}", color = Palette.muted, size = 12.sp)
                ArcadeText(
                    "${scene.environment.title} · ${scene.time.title}",
                    color = Palette.muted, size = 12.sp
                )
                ArcadeText("● ${progress.coins} GOLD", color = Palette.gold, bold = true)
            }
        }
        Column(
            Modifier.width(220.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
        ) {
            val width = Modifier.fillMaxWidth()
            ArcadeButton("RACE ▶", width, Palette.green, size = 22.sp, onClick = onRace)
            ArcadeButton("DHAKA 3D (BETA)", width, Palette.red, onClick = onDrive)
            ArcadeButton("LEVELS", width, onClick = onLevels)
            ArcadeButton("GARAGE", width, Palette.orange, onClick = onGarage)
            ArcadeButton("SETTINGS", width, Palette.muted, onClick = onSettings)
        }
    }
}

/** Where and when to race. New places and times appear here on their own. */
@Composable
fun RaceSetupScreen(
    level: Level,
    car: CarSpec,
    scene: Scene,
    onScene: (Scene) -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit
) {
    Page("CHOOSE YOUR TRACK", null, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (environment in EnvironmentType.entries) {
                val chosen = environment == scene.environment
                ArcadeCard(Modifier.weight(1f)) {
                    ScenePreview(
                        scene.copy(environment = environment),
                        Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    ArcadeButton(
                        if (chosen) "✓ ${environment.title}" else environment.title,
                        Modifier.fillMaxWidth(),
                        if (chosen) Palette.green else Palette.muted,
                        selected = chosen
                    ) { onScene(scene.copy(environment = environment)) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            for (time in TimeOfDay.entries) {
                ArcadeButton(
                    if (time == TimeOfDay.DAY) "☀ ${time.title}" else "☾ ${time.title}",
                    color = if (time == scene.time) Palette.blue else Palette.muted,
                    selected = time == scene.time
                ) { onScene(scene.copy(time = time)) }
            }
            Spacer(Modifier.weight(1f))
            ArcadeTitle("Level ${level.number} · ${car.name}", 14.sp)
            ArcadeButton("START ▶", color = Palette.green, size = 20.sp, onClick = onStart)
        }
    }
}

@Composable
fun LevelScreen(
    progress: Progress,
    selected: Int,
    record: (Int) -> Record,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit
) {
    Page("LEVELS", progress.coins, onBack) {
        ArcadeCard(Modifier.fillMaxWidth()) {
            ArcadeText("Finish in the top ${Levels.PASS_POSITION} to open the next level.", color = Palette.muted, size = 12.sp)
            val best = record(selected)
            ArcadeText(
                "Level $selected · Best ${best.bestScore} · Time ${best.bestTime?.let(::formatTime) ?: "--"}",
                bold = true
            )
            for (cup in Cup.entries) {
                ArcadeText(cup.title, Modifier.padding(top = 10.dp, bottom = 4.dp), Palette.blue, 13.sp, true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (level in Levels.all.filter { it.cup == cup }) {
                        val open = level.number <= progress.unlockedLevel
                        val stars = progress.stars[level.number] ?: 0
                        ArcadeButton(
                            if (open) "${level.number} " + "★".repeat(stars) else "${level.number} 🔒",
                            Modifier.weight(1f),
                            if (level.number == selected) Palette.orange else Palette.blue,
                            selected = level.number == selected,
                            enabled = open
                        ) { onSelect(level.number) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, value: Float) {
    val cells = (value * 10).toInt().coerceIn(1, 10)
    Row {
        ArcadeText(label, Modifier.width(52.dp), Palette.muted, 11.sp, true)
        ArcadeText("■".repeat(cells), color = Palette.green, size = 11.sp)
        ArcadeText("■".repeat(10 - cells), color = Color(0xFFDCE3EE), size = 11.sp)
    }
}

@Composable
fun GarageScreen(
    progress: Progress,
    selectedId: String,
    onSelect: (CarSpec) -> Unit,
    onBuy: (CarSpec) -> Unit,
    onBack: () -> Unit
) {
    val list = rememberLazyListState(CarCatalog.cars.indexOfFirst { it.id == selectedId }.coerceAtLeast(0))
    Page("GARAGE", progress.coins, onBack) {
        ArcadeTitle("1 gold coin for every minute you race", 13.sp)
        Spacer(Modifier.height(8.dp))
        LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(CarCatalog.cars, key = { it.id }) { car ->
                ArcadeCard(Modifier.width(230.dp)) {
                    CarPreview(car, Modifier.fillMaxWidth().height(84.dp))
                    ArcadeText(car.name, size = 17.sp, bold = true)
                    ArcadeText("${(car.topSpeed * 3.6f).toInt()} km/h", color = Palette.muted, size = 11.sp)
                    StatBar("SPEED", (car.topSpeed - 62f) / 34f)
                    StatBar("ACCEL", car.acceleration / 26f)
                    StatBar("GRIP", (car.handling - 8f) / 5.5f)
                    StatBar("BRAKE", car.braking / 44f)
                    Spacer(Modifier.height(6.dp))
                    val width = Modifier.fillMaxWidth()
                    when {
                        car.id == selectedId -> ArcadeButton("✓ SELECTED", width, Palette.green, selected = true) {}
                        car.id in progress.owned -> ArcadeButton("SELECT", width) { onSelect(car) }
                        !progress.isUnlocked(car) ->
                            ArcadeButton("🔒 LEVEL ${car.unlockLevel}", width, enabled = false) {}
                        else -> ArcadeButton(
                            "BUY ● ${car.price}", width, Palette.orange, enabled = progress.canBuy(car)
                        ) { onBuy(car) }
                    }
                }
            }
        }
    }
}

private fun hint(mode: ControlMode): String = when (mode) {
    ControlMode.BUTTONS -> "Arrows steer. GAS, BRAKE and NITRO are on the right."
    ControlMode.GYRO -> "Tilt the phone like a wheel. Pedals stay on screen."
    ControlMode.MOUSE -> "Pointer steers. Left: gas. Right: brake. Middle: nitro."
    ControlMode.GAMEPAD -> "Stick or D-pad steers. A/RT gas, B/LT brake, X/RB nitro, START pause."
}

@Composable
fun SettingsScreen(
    settings: Settings,
    gyroSupported: Boolean,
    onChange: (Settings) -> Unit,
    onClearRecords: () -> Unit,
    updates: UpdateController,
    onBack: () -> Unit
) {
    var cleared by remember { mutableStateOf(false) }
    Page("SETTINGS", null, onBack) {
        ArcadeCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ArcadeText("CONTROLS", color = Palette.blue, bold = true)
                for (mode in ControlMode.entries) {
                    val supported = mode != ControlMode.GYRO || gyroSupported
                    val chosen = settings.controls == mode
                    ArcadeButton(
                        if (supported) mode.title else "${mode.title} - NOT ON THIS DEVICE",
                        color = if (chosen) Palette.green else Palette.muted,
                        selected = chosen,
                        enabled = supported
                    ) { onChange(settings.copy(controls = mode)) }
                }
                ArcadeText(hint(settings.controls), color = Palette.muted, size = 12.sp)
                if (settings.controls == ControlMode.GYRO) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((label, value) in listOf("LOW" to 0.7f, "NORMAL" to 1f, "HIGH" to 1.4f)) {
                            val chosen = settings.tiltSensitivity == value
                            ArcadeButton(label, color = if (chosen) Palette.green else Palette.muted, selected = chosen) {
                                onChange(settings.copy(tiltSensitivity = value))
                            }
                        }
                    }
                }
                Toggle("AUTO ACCELERATE", settings.autoThrottle) { onChange(settings.copy(autoThrottle = it)) }
                ArcadeText("AUDIO", color = Palette.blue, bold = true)
                Toggle("MUSIC", settings.music) { onChange(settings.copy(music = it)) }
                Toggle("SOUND EFFECTS", settings.effects) { onChange(settings.copy(effects = it)) }
                MusicTracks.names.forEachIndexed { i, name ->
                    val chosen = settings.track == i
                    ArcadeButton("♪ $name", color = if (chosen) Palette.green else Palette.muted, selected = chosen) {
                        onChange(settings.copy(track = i, music = true))
                    }
                }
                ArcadeText("GRAPHICS (DHAKA 3D)", color = Palette.blue, bold = true)
                Toggle("BATTERY SAVER", settings.batterySaver) { onChange(settings.copy(batterySaver = it)) }
                ArcadeButton(if (cleared) "RECORDS CLEARED" else "CLEAR RECORDS", color = Palette.red) {
                    onClearRecords()
                    cleared = true
                }
                ArcadeText("Version ${BuildConfig.VERSION_NAME}", color = Palette.muted, size = 12.sp)
                val found = updates.update
                ArcadeButton(
                    when {
                        updates.stage == UpdateStage.CHECKING -> "CHECKING…"
                        found != null -> "UPDATE TO ${found.version}"
                        updates.stage == UpdateStage.CURRENT -> "YOU HAVE THE LATEST VERSION"
                        updates.stage == UpdateStage.FAILED -> "CHECK FAILED - TRY AGAIN"
                        else -> "CHECK FOR UPDATE"
                    },
                    color = if (found != null) Palette.green else Palette.blue
                ) { if (found != null) updates.install() else updates.check() }
                if (updates.stage == UpdateStage.DOWNLOADING) {
                    ArcadeText("Downloading… ${(updates.progress * 100).toInt()}%", color = Palette.blue)
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    ArcadeButton("$label: ${if (on) "ON" else "OFF"}", color = if (on) Palette.green else Palette.muted) { onChange(!on) }
}
