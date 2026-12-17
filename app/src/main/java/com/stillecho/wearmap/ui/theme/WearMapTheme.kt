package com.stillecho.wearmap.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

/**
 * "Aurora Compass" — a cohesive OLED-first Wear OS palette with clear task semantics:
 * - Explore / Map: Aurora Cyan
 * - Navigation: Sky Pulse Blue
 * - Recording / Tracks: Emerald Mint
 * - Paused / Caution: Warm Amber
 * - Danger / Off-route: Coral Red
 */
object WearMapColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF142026)
    val SurfaceRaised = Color(0xFF1F3038)
    val SurfaceGlass = Color(0xE80D171C)
    val SurfaceBorder = Color(0x22FFFFFF)

    val Brand = Color(0xFF7CF0FF)
    val BrandBright = Color(0xFFA8F7FF)
    val BrandDim = Color(0xFF0E4B57)
    val OnBrand = Color(0xFF00242B)

    val Navigation = Color(0xFF7AB8FF)
    val NavigationDim = Color(0xFF13345C)

    val Record = Color(0xFF56F0A3)
    val RecordDim = Color(0xFF0D442B)
    val OnRecord = Color(0xFF002917)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB5C7CC)
    val TextMuted = Color(0xFF758990)

    val Warning = Color(0xFFFFC55C)
    val Paused = Color(0xFFFFA94D)
    val Danger = Color(0xFFFF5C6C)
    val DangerSurface = Color(0xFF2E1217)

    val CategoryFood = Color(0xFFFF8F6B)
    val CategoryShop = Color(0xFF7AB8FF)
    val CategoryCoffee = Color(0xFFE6B673)
    val CategorySubway = Color(0xFF56F0A3)

    val Road = Color(0xFF3A4245)
    val RoadEdge = Color(0xFF161A1C)
}

private val WearMapColorScheme = ColorScheme(
    primary = WearMapColors.Brand,
    onPrimary = WearMapColors.OnBrand,
    primaryContainer = WearMapColors.BrandDim,
    onPrimaryContainer = WearMapColors.BrandBright,
    secondary = WearMapColors.Record,
    onSecondary = WearMapColors.OnRecord,
    secondaryContainer = WearMapColors.RecordDim,
    onSecondaryContainer = WearMapColors.Record,
    tertiary = WearMapColors.Navigation,
    onTertiary = Color(0xFF002145),
    background = WearMapColors.Background,
    onBackground = WearMapColors.TextPrimary,
    surfaceContainerLow = WearMapColors.Surface,
    surfaceContainer = WearMapColors.Surface,
    surfaceContainerHigh = WearMapColors.SurfaceRaised,
    onSurface = WearMapColors.TextPrimary,
    onSurfaceVariant = WearMapColors.TextSecondary,
    error = WearMapColors.Danger,
    onError = Color.White,
)

/** Tabular numerals prevent horizontal jitter on live timers, clocks, and distance counters. */
val TabularNumeralStyle = TextStyle(fontFeatureSettings = "tnum")

/** Subtle top radial aurora glow over pure OLED black for depth without glare. */
fun Modifier.wearAuraBackground(
    accent: Color = WearMapColors.Brand,
    intensity: Float = 0.20f,
): Modifier = this
    .background(WearMapColors.Background)
    .drawBehind {
        val radius = size.minDimension * 0.78f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = intensity),
                    accent.copy(alpha = intensity * 0.35f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.08f),
                radius = radius,
            ),
        )
    }

@Composable
fun WearMapTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WearMapColorScheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WearMapColors.Background),
        ) {
            content()
        }
    }
}
