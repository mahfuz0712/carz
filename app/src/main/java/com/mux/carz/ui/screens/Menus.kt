package com.mux.carz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mux.carz.AppInfo
import com.mux.carz.BuildConfig
import com.mux.carz.core.ControlMode
import com.mux.carz.data.Record
import com.mux.carz.data.Settings
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.CarSpec
import com.mux.carz.game.District
import com.mux.carz.game.Level
import com.mux.carz.game.Levels
import com.mux.carz.game.Progress
import com.mux.carz.ui.CarPreview
import com.mux.carz.ui.HudButton
import com.mux.carz.ui.HudPanel
import com.mux.carz.ui.HudText
import com.mux.carz.ui.Palette
import com.mux.carz.utils.formatTime

@Composable
private fun Page(title: String, coins: Int?, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudButton("◀ BACK", onClick = onBack)
            Spacer(Modifier.width(16.dp))
            HudText(title, color = Palette.cyan, size = 20.sp, bold = true)
            Spacer(Modifier.weight(1f))
            if (coins != null) HudText("◆ $coins GOLD", color = Palette.amber, size = 16.sp, bold = true)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
fun MainMenuScreen(
    car: CarSpec,
    level: Level,
    progress: Progress,
    onRace: () -> Unit,
    onLevels: () -> Unit,
    onGarage: () -> Unit,
    onSettings: () -> Unit
) {
    Row(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 20.dp).verticalScroll(rememberScrollState())) {
            HudText(AppInfo.NAME.uppercase(), color = Palette.cyan, size = 52.sp, bold = true)
            HudText("NIGHT CITY CIRCUIT RACING", color = Palette.blue, size = 13.sp)
            Spacer(Modifier.height(12.dp))
            HudPanel(Modifier.fillMaxWidth(), title = "LOADOUT") {
                CarPreview(car, Modifier.fillMaxWidth().height(80.dp))
                HudText(car.name, color = Color(car.accent), bold = true)
                HudText("LEVEL ${level.number}  ${level.name}")
                HudText("◆ ${progress.coins} GOLD", color = Palette.amber)
            }
        }
        Column(
            Modifier.width(230.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudButton("START RACE", Modifier.fillMaxWidth(), Palette.amber, onClick = onRace)
            HudButton("LEVELS", Modifier.fillMaxWidth(), onClick = onLevels)
            HudButton("GARAGE", Modifier.fillMaxWidth(), onClick = onGarage)
            HudButton("SETTINGS", Modifier.fillMaxWidth(), onClick = onSettings)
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
        HudText("Finish in the top ${Levels.PASS_POSITION} to open the next level.", color = Palette.dim, size = 11.sp)
        val best = record(selected)
        HudText(
            "LEVEL $selected  BEST ${best.bestScore}  TIME ${best.bestTime?.let(::formatTime) ?: "--"}",
            color = Palette.amber, size = 12.sp
        )
        for (district in District.entries) {
            HudText(district.title, Modifier.padding(top = 10.dp, bottom = 4.dp), Palette.cyan, 13.sp, true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (level in Levels.all.filter { it.district == district }) {
                    val open = level.number <= progress.unlockedLevel
                    val stars = progress.stars[level.number] ?: 0
                    HudButton(
                        if (open) "${level.number} " + "★".repeat(stars) else "${level.number} 🔒",
                        Modifier.weight(1f),
                        if (level.number == selected) Palette.amber else Palette.cyan,
                        selected = level.number == selected,
                        enabled = open
                    ) { onSelect(level.number) }
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, value: Float) {
    val cells = (value * 10).toInt().coerceIn(1, 10)
    HudText(label.padEnd(6) + "▮".repeat(cells) + "▯".repeat(10 - cells), size = 11.sp)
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
        HudText("1 gold coin for every minute you race.", color = Palette.dim, size = 11.sp)
        Spacer(Modifier.height(8.dp))
        LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(CarCatalog.cars, key = { it.id }) { car ->
                HudPanel(Modifier.width(230.dp)) {
                    CarPreview(car, Modifier.fillMaxWidth().height(84.dp))
                    HudText(car.name, color = Color(car.accent), size = 16.sp, bold = true)
                    HudText("${(car.topSpeed * 3.6f).toInt()} KM/H", color = Palette.dim, size = 11.sp)
                    StatBar("SPEED", (car.topSpeed - 62f) / 34f)
                    StatBar("ACCEL", car.acceleration / 26f)
                    StatBar("GRIP", (car.handling - 8f) / 5.5f)
                    StatBar("BRAKE", car.braking / 44f)
                    Spacer(Modifier.height(6.dp))
                    val width = Modifier.fillMaxWidth()
                    when {
                        car.id == selectedId -> HudButton("SELECTED", width, Palette.amber, selected = true) {}
                        car.id in progress.owned -> HudButton("SELECT", width) { onSelect(car) }
                        !progress.isUnlocked(car) ->
                            HudButton("🔒 LEVEL ${car.unlockLevel}", width, enabled = false) {}
                        else -> HudButton(
                            "BUY ◆ ${car.price}", width, Palette.amber, enabled = progress.canBuy(car)
                        ) { onBuy(car) }
                    }
                }
            }
        }
    }
}

private fun hint(mode: ControlMode): String = when (mode) {
    ControlMode.BUTTONS -> "Arrows steer. GAS, BRAKE and N2O on the right."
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
    onBack: () -> Unit
) {
    var cleared by remember { mutableStateOf(false) }
    Page("SETTINGS", null, onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HudText("CONTROLS", color = Palette.cyan, size = 14.sp, bold = true)
            for (mode in ControlMode.entries) {
                val supported = mode != ControlMode.GYRO || gyroSupported
                HudButton(
                    if (supported) mode.title else "${mode.title} - NOT ON THIS DEVICE",
                    selected = settings.controls == mode,
                    enabled = supported
                ) { onChange(settings.copy(controls = mode)) }
            }
            HudText(hint(settings.controls), color = Palette.dim, size = 11.sp)
            if (settings.controls == ControlMode.GYRO) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((label, value) in listOf("LOW" to 0.7f, "NORMAL" to 1f, "HIGH" to 1.4f)) {
                        HudButton(label, selected = settings.tiltSensitivity == value) {
                            onChange(settings.copy(tiltSensitivity = value))
                        }
                    }
                }
            }
            Toggle("AUTO ACCELERATE", settings.autoThrottle) { onChange(settings.copy(autoThrottle = it)) }
            HudText("AUDIO", color = Palette.cyan, size = 14.sp, bold = true)
            Toggle("MUSIC", settings.music) { onChange(settings.copy(music = it)) }
            Toggle("SOUND EFFECTS", settings.effects) { onChange(settings.copy(effects = it)) }
            HudButton(if (cleared) "RECORDS CLEARED" else "CLEAR RECORDS", color = Palette.danger) {
                onClearRecords()
                cleared = true
            }
            HudText("VERSION ${BuildConfig.VERSION_NAME}", color = Palette.dim)
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    HudButton("$label  [${if (on) "ON" else "OFF"}]", selected = on) { onChange(!on) }
}
