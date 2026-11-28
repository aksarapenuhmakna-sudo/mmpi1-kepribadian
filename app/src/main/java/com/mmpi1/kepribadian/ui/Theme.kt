package com.mmpi1.kepribadian.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Warna diambil dari logo MMPI (lampiran).
val BrandBlue = Color(0xFF065381)
val BrandCyan = Color(0xFF00CEE8)
val BrandYellow = Color(0xFFFFD000)
val BrandRed = Color(0xFFFE2635)
val BrandSky = Color(0xFFE4F6FF)

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    secondary = Color(0xFF007D8F),
    tertiary = BrandRed,
    background = Color(0xFFF7FBFE),
    surface = Color.White,
    surfaceVariant = BrandSky
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CC4F0),
    onPrimary = Color(0xFF00304D),
    secondary = BrandCyan,
    tertiary = Color(0xFFFF8A93),
    background = Color(0xFF0F1A21),
    surface = Color(0xFF162630)
)

@Composable
fun MmpiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
