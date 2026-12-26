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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mux.carz.game.Levels
import com.mux.carz.game.Race
import com.mux.carz.ui.HudButton
import com.mux.carz.ui.HudPanel
import com.mux.carz.ui.HudText
import com.mux.carz.ui.Palette
import com.mux.carz.utils.formatTime

@Composable
private fun Dimmed(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Palette.bg.copy(alpha = 0.72f)).safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun PauseOverlay(onResume: () -> Unit, onRestart: () -> Unit, onQuit: () -> Unit) {
    Dimmed {
        HudPanel(Modifier.width(280.dp).verticalScroll(rememberScrollState()), title = "PAUSED") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HudButton("RESUME", Modifier.fillMaxWidth(), Palette.amber, onClick = onResume)
                HudButton("RESTART", Modifier.fillMaxWidth(), onClick = onRestart)
                HudButton("MAIN MENU", Modifier.fillMaxWidth(), onClick = onQuit)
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
        HudPanel(Modifier.width(360.dp).verticalScroll(rememberScrollState()), title = "RACE RESULTS") {
            HudText("P${race.position} / ${race.cars.size}", color = Palette.cyan, size = 32.sp, bold = true)
            HudText("TIME      ${formatTime(race.time)}")
            HudText("BEST LAP  ${race.bestLap?.let(::formatTime) ?: "--"}")
            HudText("POSITION  +${score.position}")
            HudText("TIME      +${score.time}")
            HudText("CLEAN     +${score.clean}")
            HudText("SCORE     ${score.total}", color = Palette.amber, size = 18.sp, bold = true)
            if (newBest) HudText("NEW BEST SCORE", color = Palette.amber, bold = true)
            HudText("GOLD EARNED  ◆ $coinsEarned", color = Palette.amber)
            val passed = race.position <= Levels.PASS_POSITION
            HudText(
                if (passed) "LEVEL ${race.level.number} CLEARED" else "FINISH TOP ${Levels.PASS_POSITION} TO ADVANCE",
                color = if (passed) Palette.cyan else Palette.danger, bold = true
            )
            if (passed && race.level.number < Levels.all.size) {
                HudButton("NEXT LEVEL ▶", Modifier.fillMaxWidth(), Palette.amber, onClick = onNext)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HudButton("RETRY", onClick = onRestart)
                HudButton("MAIN MENU", onClick = onQuit)
            }
        }
    }
}
