package com.quickbite.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val QuickBiteColors = lightColorScheme(
    primary = QBOrange,
    onPrimary = Color.White,
    secondary = QBGreen,
    onSecondary = Color.White,
    background = QBBackground,
    onBackground = QBInk,
    surface = QBCard,
    onSurface = QBInk,
    surfaceVariant = QBCream,
    onSurfaceVariant = QBMuted,
    outline = QBLine
)

@Composable
fun QuickBiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = QuickBiteColors, content = content)
}
