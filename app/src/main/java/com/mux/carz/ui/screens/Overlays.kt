package com.mux.carz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mux.carz.game.Levels
import com.mux.carz.game.Race
import com.mux.carz.ui.ArcadeButton
import com.mux.carz.ui.ArcadeCard
import com.mux.carz.ui.ArcadeText
import com.mux.carz.ui.ArcadeTitle
import com.mux.carz.ui.Palette
import com.mux.carz.update.UpdateController
import com.mux.carz.update.UpdateStage
import com.mux.carz.utils.formatTime

@Composable
private fun Dimmed(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99102040)).safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun PauseOverlay(onResume: () -> Unit, onRestart: () -> Unit, onQuit: () -> Unit) {
    Dimmed {
        ArcadeCard(Modifier.width(280.dp).verticalScroll(rememberScrollState())) {
            ArcadeTitle("PAUSED", 28.sp, color = Palette.blue)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ArcadeButton("RESUME", Modifier.fillMaxWidth(), Palette.green, onClick = onResume)
                ArcadeButton("RESTART", Modifier.fillMaxWidth(), Palette.orange, onClick = onRestart)
                ArcadeButton("MAIN MENU", Modifier.fillMaxWidth(), Palette.muted, onClick = onQuit)
            }
        }
    }
}

@Composable
fun ResultsOverlay(
    race: Race,
    newBest: Boolean,
    coinsEarned: Int,
    onNext: () -> Unit,
    onRestart: () -> Unit,
    onQuit: () -> Unit
) {
    val score = race.result ?: return
    Dimmed {
        ArcadeCard(Modifier.width(360.dp).verticalScroll(rememberScrollState())) {
            ArcadeText("RACE RESULTS", color = Palette.muted, size = 12.sp, bold = true)
            ArcadeTitle("P${race.position} / ${race.cars.size}", 34.sp, color = Palette.orange)
            ArcadeText("TIME      ${formatTime(race.time)}")
            ArcadeText("BEST LAP  ${race.bestLap?.let(::formatTime) ?: "--"}")
            ArcadeText("POSITION  +${score.position}")
            ArcadeText("TIME      +${score.time}")
            ArcadeText("CLEAN     +${score.clean}")
            ArcadeText("SCORE     ${score.total}", color = Palette.gold, size = 18.sp, bold = true)
            if (newBest) ArcadeText("NEW BEST SCORE", color = Palette.gold, bold = true)
            ArcadeText("GOLD EARNED  ● $coinsEarned", color = Palette.gold)
            val passed = race.position <= Levels.PASS_POSITION
            ArcadeText(
                if (passed) "LEVEL ${race.level.number} CLEARED" else "FINISH TOP ${Levels.PASS_POSITION} TO ADVANCE",
                color = if (passed) Palette.green else Palette.red, bold = true
            )
            if (passed && race.level.number < Levels.all.size) {
                ArcadeButton("NEXT LEVEL ▶", Modifier.fillMaxWidth(), Palette.green, onClick = onNext)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ArcadeButton("RETRY", onClick = onRestart)
                ArcadeButton("MAIN MENU", onClick = onQuit)
            }
        }
    }
}

@Composable
fun UpdateOverlay(updates: UpdateController) {
    val update = updates.update ?: return
    Dimmed {
        ArcadeCard(Modifier.width(340.dp).verticalScroll(rememberScrollState())) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ArcadeTitle("NEW UPDATE", 28.sp, color = Palette.orange)
                ArcadeText("Carz ${update.version}  •  ${"%.1f".format(update.size / 1_048_576f)} MB", bold = true)
                when (updates.stage) {
                    UpdateStage.DOWNLOADING ->
                        ArcadeText("Downloading… ${(updates.progress * 100).toInt()}%", color = Palette.blue, bold = true)
                    UpdateStage.READY -> ArcadeText("Confirm the install on the Android screen.", color = Palette.green)
                    UpdateStage.FAILED -> ArcadeText("Update failed. Check the internet and try again.", color = Palette.red)
                    else -> ArcadeText("Your cars, coins and records are kept.", color = Palette.muted, size = 12.sp)
                }
                if (updates.stage != UpdateStage.DOWNLOADING) {
                    ArcadeButton("UPDATE NOW", Modifier.fillMaxWidth(), Palette.green, onClick = updates::install)
                    ArcadeButton("LATER", Modifier.fillMaxWidth(), Palette.muted) { updates.dismissed = true }
                }
            }
        }
    }
}
