package com.andararejo.salesos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Espresso = Color(0xFF2C1E16)
val Terracotta = Color(0xFFC2593F)
val Sandstone = Color(0xFFF6F1EB)
val WarmBorder = Color(0xFFE2D7CB)
val WarmMuted = Color(0xFF7A6A5E)
val Olive = Color(0xFF3F6212)
val SoftCream = Color(0xFFFAF7F4)

private val LightColors = lightColorScheme(
    primary = Terracotta,
    onPrimary = Color.White,
    secondary = Espresso,
    onSecondary = Color.White,
    background = Sandstone,
    onBackground = Espresso,
    surface = Color.White,
    onSurface = Espresso,
    surfaceVariant = SoftCream,
    onSurfaceVariant = WarmMuted,
    outline = WarmBorder,
    tertiary = Olive,
)

@Composable
fun DeveloperSalesOSTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content
    )
}
