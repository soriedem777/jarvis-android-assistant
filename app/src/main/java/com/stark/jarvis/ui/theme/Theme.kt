package com.stark.jarvis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = JarvisCyan,
    secondary = JarvisCyanLight,
    tertiary = JarvisGold,
    background = JarvisDarkBg,
    surface = JarvisSurface,
    onPrimary = JarvisDarkBg,
    onBackground = JarvisTextPrimary,
    onSurface = JarvisTextPrimary
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
