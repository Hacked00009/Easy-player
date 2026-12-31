package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Monochrome frosted-glass container honoring the current black/white theme.
 * Used for floating speed indicators, aspect ratio selector, tracks/sync sheet, EQ, and enhancer popups.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    strong: Boolean = false,
    forceDark: Boolean = false,
    borderWidth: Dp = 1.dp,
    tonalOverlay: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val fill = when {
        forceDark -> if (strong) Color(0xD90E0E0E) else PlayerGlassFill
        strong -> palette.fillStrong
        else -> palette.fill
    }
    val borderColor = if (forceDark) PlayerGlassBorder else palette.border
    val sheenTop = if (forceDark || palette.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
    val sheenBottom = Color.Transparent

    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (strong) 18.dp else 10.dp
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(fill)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(sheenTop, sheenBottom)
                    )
                )
                .then(
                    if (tonalOverlay != null) Modifier.background(tonalOverlay) else Modifier
                ),
            content = content
        )
    }
}

fun Modifier.glassPill(
    forceDark: Boolean = true,
    fillColor: Color = if (forceDark) PlayerGlassFill else Color(0xCCF5F5F5),
    borderColor: Color = if (forceDark) PlayerGlassBorder else HairlineLight,
    shape: Shape = RoundedCornerShape(50)
): Modifier = this
    .clip(shape)
    .background(fillColor)
    .background(
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (forceDark) 0.10f else 0.45f),
                Color.Transparent
            )
        )
    )
    .border(1.dp, borderColor, shape)
