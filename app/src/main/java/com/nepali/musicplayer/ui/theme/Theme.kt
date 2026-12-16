package com.nepali.musicplayer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.nepali.musicplayer.data.Accent
import com.nepali.musicplayer.data.ThemeMode

private val NightBackground = Color(0xFF07060F)
private val NightSurface = Color(0xFF14122B)
private val NightSurfaceHigh = Color(0xFF211E3E)
private val NightText = Color(0xFFF2F0FF)
private val NightMuted = Color(0xFFA7A3C9)

private val DayBackground = Color(0xFFF3F1FF)
private val DaySurface = Color(0xFFFFFFFF)
private val DaySurfaceHigh = Color(0xFFE6E2F8)
private val DayText = Color(0xFF15122E)
private val DayMuted = Color(0xFF5E5A7E)

@Composable
fun NepaliMusicTheme(
    themeMode: ThemeMode,
    accent: Accent,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val primary = Color(accent.argb)

    val scheme = if (dark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF0B0A1F),
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = NightText,
            secondary = Color(0xFF38D9FF),
            onSecondary = Color(0xFF0B0A1F),
            tertiary = Color(0xFFFF4D8D),
            background = NightBackground,
            onBackground = NightText,
            surface = NightSurface,
            onSurface = NightText,
            surfaceVariant = NightSurfaceHigh,
            onSurfaceVariant = NightMuted,
            outline = NightMuted.copy(alpha = 0.45f),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.16f),
            onPrimaryContainer = DayText,
            secondary = Color(0xFF0BA5C7),
            onSecondary = Color.White,
            tertiary = Color(0xFFE0356E),
            background = DayBackground,
            onBackground = DayText,
            surface = DaySurface,
            onSurface = DayText,
            surfaceVariant = DaySurfaceHigh,
            onSurfaceVariant = DayMuted,
            outline = DayMuted.copy(alpha = 0.45f),
        )
    }

    MaterialTheme(colorScheme = scheme, content = content)
}

/** True when the current theme is dark. Glass panels and gradients adapt to it. */
@Composable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * Glass panel: a translucent gradient fill with a thin light rim. It is drawn with plain
 * alpha blending, so it looks the same on every Android version (no blur API required).
 */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp)): Modifier {
    val dark = isDarkTheme()
    val top = if (dark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.80f)
    val bottom = if (dark) Color.White.copy(alpha = 0.03f) else Color.White.copy(alpha = 0.48f)
    val rim = if (dark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.07f)
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)))
        .border(1.dp, Brush.linearGradient(listOf(rim, Color.Transparent)), shape)
}

/** Screen background: a soft wash of the accent colour over the base colour. */
@Composable
fun appBackground(): Brush {
    val cs = MaterialTheme.colorScheme
    val tint = if (isDarkTheme()) 0.20f else 0.12f
    return Brush.verticalGradient(
        listOf(lerp(cs.background, cs.primary, tint), cs.background, cs.background)
    )
}
