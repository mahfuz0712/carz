package com.mux.carz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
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
import com.mux.carz.data.Record
import com.mux.carz.data.Settings
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.CarSpec
import com.mux.carz.game.Track
import com.mux.carz.game.TrackCatalog
import com.mux.carz.ui.HudButton
import com.mux.carz.ui.HudPanel
import com.mux.carz.ui.HudText
import com.mux.carz.ui.Palette
import com.mux.carz.utils.formatTime

@Composable
private fun Page(title: String, onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                HudButton("◀ BACK", onClick = onBack)
                Spacer(Modifier.width(16.dp))
            }
            HudText(title, color = Palette.cyan, size = 20.sp, bold = true)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
fun MainMenuScreen(
    car: CarSpec,
    track: Track,
    record: Record,
    onRace: () -> Unit,
    onGarage: () -> Unit,
    onTracks: () -> Unit,
    onSettings: () -> Unit
) {
    Row(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            HudText(AppInfo.NAME.uppercase(), color = Palette.cyan, size = 56.sp, bold = true)
            HudText("ARCADE CIRCUIT RACING", color = Palette.blue, size = 13.sp)
            Spacer(Modifier.height(18.dp))
            HudPanel(title = "LOADOUT") {
                HudText("CAR    ${car.name}")
                HudText("TRACK  ${track.name}")
                HudText("BEST   ${record.bestScore}", color = Palette.amber)
            }
        }
        Column(
            Modifier.width(240.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudButton("START RACE", Modifier.fillMaxWidth(), Palette.amber, onClick = onRace)
            HudButton("GARAGE", Modifier.fillMaxWidth(), onClick = onGarage)
            HudButton("TRACKS", Modifier.fillMaxWidth(), onClick = onTracks)
            HudButton("SETTINGS", Modifier.fillMaxWidth(), onClick = onSettings)
        }
    }
}

@Composable
private fun StatBar(label: String, value: Float) {
    val cells = (value * 10).toInt().coerceIn(1, 10)
    HudText(label.padEnd(7) + "▮".repeat(cells) + "▯".repeat(10 - cells), size = 11.sp)
}

@Composable
private fun RowScope.Choice(selected: Boolean, onSelect: () -> Unit, content: @Composable () -> Unit) {
    HudPanel(Modifier.weight(1f).padding(end = 8.dp)) {
        content()
        Spacer(Modifier.height(8.dp))
        HudButton(
            if (selected) "SELECTED" else "SELECT",
            Modifier.fillMaxWidth(),
            if (selected) Palette.amber else Palette.cyan,
            selected,
            onSelect
        )
    }
}

@Composable
fun GarageScreen(selectedId: String, onSelect: (String) -> Unit, onBack: () -> Unit) {
    Page("GARAGE", onBack) {
        Row(Modifier.fillMaxWidth()) {
            for (car in CarCatalog.cars) {
                Choice(car.id == selectedId, { onSelect(car.id) }) {
                    HudText(car.name, color = Color(car.color), size = 16.sp, bold = true)
                    HudText("${(car.topSpeed * 3.6f).toInt()} KM/H", color = Palette.dim, size = 11.sp)
                    StatBar("SPEED", (car.topSpeed - 60f) / 25f)
                    StatBar("ACCEL", car.acceleration / 22f)
                    StatBar("GRIP", car.handling / 13f)
                    StatBar("BRAKE", car.braking / 40f)
                }
            }
        }
    }
}

@Composable
fun TrackScreen(
    selectedId: String,
    record: (String) -> Record,
    onSelect: (String) -> Unit,
    onBack: () -> Unit
) {
    Page("TRACKS", onBack) {
        Row(Modifier.fillMaxWidth()) {
            for (track in TrackCatalog.tracks) {
                val best = record(track.id)
                Choice(track.id == selectedId, { onSelect(track.id) }) {
                    HudText(track.name, color = Palette.cyan, size = 16.sp, bold = true)
                    HudText(track.difficulty, color = Palette.blue)
                    HudText("${track.laps} LAPS × ${track.length.toInt()} M", size = 11.sp)
                    HudText("BEST SCORE ${best.bestScore}", color = Palette.amber, size = 11.sp)
                    HudText("BEST TIME ${best.bestTime?.let(::formatTime) ?: "--"}", size = 11.sp)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: Settings,
    onChange: (Settings) -> Unit,
    onClearRecords: () -> Unit,
    onBack: () -> Unit
) {
    var cleared by remember { mutableStateOf(false) }
    Page("SETTINGS", onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Toggle("MUSIC", settings.music) { onChange(settings.copy(music = it)) }
            Toggle("SOUND EFFECTS", settings.effects) { onChange(settings.copy(effects = it)) }
            Toggle("AUTO ACCELERATE", settings.autoThrottle) { onChange(settings.copy(autoThrottle = it)) }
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
