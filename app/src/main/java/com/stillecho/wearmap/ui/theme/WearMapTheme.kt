package com.stillecho.wearmap.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.MaterialTheme

object WearMapColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF233237)
    val SurfaceRaised = Color(0xFF34464C)
    val Brand = Color(0xFFA3EFFF)
    val Navigation = Color(0xFF8AB4F8)
    val BrandDim = Color(0xFF00515C)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB8BDBA)
    val TextMuted = Color(0xFF777D79)
    val Warning = Color(0xFFFFC857)
    val Paused = Color(0xFFFF9F43)
    val Danger = Color(0xFFFF4D5A)
    val Road = Color(0xFF3A3E3B)
    val RoadEdge = Color(0xFF171918)
}

@Composable
fun WearMapTheme(content: @Composable () -> Unit) {
    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WearMapColors.Background),
        ) {
            content()
        }
    }
}
