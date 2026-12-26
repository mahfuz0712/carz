package com.mux.carz.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Rectangle with the top-left and bottom-right corners cut. */
class HudShape(private val cut: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { cut.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val path = Path().apply {
            moveTo(c, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height)
            lineTo(0f, size.height)
            lineTo(0f, c)
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
fun HudText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Palette.text,
    size: TextUnit = 13.sp,
    bold: Boolean = false
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    )
}

@Composable
fun HudPanel(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = HudShape(12.dp)
    Column(
        modifier
            .background(Palette.panel.copy(alpha = 0.82f), shape)
            .border(1.dp, Palette.cyan.copy(alpha = 0.5f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (title != null) HudText(title, Modifier.padding(bottom = 6.dp), Palette.cyan, 11.sp, true)
        content()
    }
}

@Composable
fun HudButton(
    label: String,
    modifier: Modifier = Modifier,
    color: Color = Palette.cyan,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val shape = HudShape(8.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .background(color.copy(alpha = if (pressed || selected) 0.28f else 0.07f), shape)
            .border(1.dp, color.copy(alpha = if (selected) 1f else 0.6f), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        HudText(label, color = color, size = 14.sp, bold = true)
    }
}

/** Black grid with a moving scan line. */
@Composable
fun HudBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "scan")
    val scan by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5000, easing = LinearEasing)),
        label = "scan"
    )
    Box(
        modifier
            .background(Palette.bg)
            .drawBehind {
                val step = 28.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(Palette.blue.copy(alpha = 0.09f), Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(Palette.blue.copy(alpha = 0.09f), Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
                val line = scan * size.height
                drawLine(Palette.cyan.copy(alpha = 0.25f), Offset(0f, line), Offset(size.width, line), 2f)
            }
    ) {
        content()
    }
}
