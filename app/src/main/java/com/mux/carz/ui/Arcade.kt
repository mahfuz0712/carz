package com.mux.carz.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mux.carz.game.Scene

@Composable
fun ArcadeText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Palette.ink,
    size: TextUnit = 14.sp,
    bold: Boolean = false
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    )
}

/** Big slanted heading with a drop shadow, readable over any scene. */
@Composable
fun ArcadeTitle(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Color.White) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            shadow = Shadow(Color(0x99101830), Offset(3f, 5f), 4f)
        )
    )
}

@Composable
fun ArcadeCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .background(Palette.card, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        content = content
    )
}

/** Chunky button with a darker lower edge. It grows when a gamepad or keyboard focuses it. */
@Composable
fun ArcadeButton(
    label: String,
    modifier: Modifier = Modifier,
    color: Color = Palette.blue,
    selected: Boolean = false,
    enabled: Boolean = true,
    size: TextUnit = 15.sp,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val face = if (enabled) color else Palette.locked
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .scale(if (focused) 1.05f else if (pressed) 0.97f else 1f)
            .background(lerp(face, Color.Black, 0.28f), shape)
            .padding(bottom = if (pressed) 1.dp else 4.dp)
            .offset(y = if (pressed) 1.dp else 0.dp)
            .background(face, shape)
            .border(
                if (focused || selected) 3.dp else 0.dp,
                if (focused || selected) Color.White else Color.Transparent,
                shape
            )
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        ArcadeText(label, color = Color.White, size = size, bold = true)
    }
}

/** The chosen place, driving by behind the menus. */
@Composable
fun ArcadeBackground(
    modifier: Modifier = Modifier, scene: Scene, live: Boolean = true, content: @Composable () -> Unit
) {
    Box(modifier.background(Palette.sky)) {
        // Races and free drives cover the whole screen, so nothing is painted behind them.
        if (live) ScenePreview(scene, Modifier.matchParentSize(), moving = true)
        content()
    }
}
