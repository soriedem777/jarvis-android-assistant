package com.druk.lmplayground.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.druk.lmplayground.trynnity.TrynnityConfig
import androidx.compose.ui.graphics.Color

private val PlaygroundDarkColorScheme = darkColorScheme(
    primary = Blue80,
    onPrimary = Blue20,
    primaryContainer = Blue30,
    onPrimaryContainer = Blue90,
    inversePrimary = Blue40,
    secondary = DarkBlue80,
    onSecondary = DarkBlue20,
    secondaryContainer = DarkBlue30,
    onSecondaryContainer = DarkBlue90,
    tertiary = Yellow80,
    onTertiary = Yellow20,
    tertiaryContainer = Yellow30,
    onTertiaryContainer = Yellow90,
    error = Red80,
    onError = Red20,
    errorContainer = Red30,
    onErrorContainer = Red90,
    background = Grey10,
    onBackground = Grey90,
    surface = Grey10,
    onSurface = Grey80,
    inverseSurface = Grey90,
    inverseOnSurface = Grey20,
    surfaceVariant = BlueGrey30,
    onSurfaceVariant = BlueGrey80,
    outline = BlueGrey60
)

private val PlaygroundLightColorScheme = lightColorScheme(
    primary = Blue40,
    onPrimary = Color.White,
    primaryContainer = Blue90,
    onPrimaryContainer = Blue10,
    inversePrimary = Blue80,
    secondary = DarkBlue40,
    onSecondary = Color.White,
    secondaryContainer = DarkBlue90,
    onSecondaryContainer = DarkBlue10,
    tertiary = Yellow40,
    onTertiary = Color.White,
    tertiaryContainer = Yellow90,
    onTertiaryContainer = Yellow10,
    error = Red40,
    onError = Color.White,
    errorContainer = Red90,
    onErrorContainer = Red10,
    background = Grey99,
    onBackground = Grey10,
    surface = Grey99,
    onSurface = Grey10,
    inverseSurface = Grey20,
    inverseOnSurface = Grey95,
    surfaceVariant = BlueGrey90,
    onSurfaceVariant = BlueGrey30,
    outline = BlueGrey50
)

// Trynnity: tema escuro neon fixo (sem cores dinâmicas do sistema).
private val TrynnityColorScheme = darkColorScheme(
    primary = Color(0xFF00CFFF),
    onPrimary = Color(0xFF00121A),
    primaryContainer = Color(0xFF06223A),
    onPrimaryContainer = Color(0xFFBFEFFF),
    inversePrimary = Color(0xFF087BFF),
    secondary = Color(0xFF00A8FF),
    onSecondary = Color(0xFF00121A),
    secondaryContainer = Color(0xFF0B2A45),
    onSecondaryContainer = Color(0xFFCDE9FF),
    tertiary = Color(0xFF00E5A0),
    onTertiary = Color(0xFF002116),
    tertiaryContainer = Color(0xFF003D2B),
    onTertiaryContainer = Color(0xFFB4F5DD),
    error = Color(0xFFFF6B85),
    onError = Color(0xFF3B0010),
    errorContainer = Color(0xFF5C0A1E),
    onErrorContainer = Color(0xFFFFD9DF),
    background = Color(0xFF020609),
    onBackground = Color(0xFFF4F8FF),
    surface = Color(0xFF020609),
    onSurface = Color(0xFFF4F8FF),
    surfaceVariant = Color(0xFF06121B),
    onSurfaceVariant = Color(0xFFAEBBCB),
    surfaceContainerLowest = Color(0xFF010305),
    surfaceContainerLow = Color(0xFF040C13),
    surfaceContainer = Color(0xFF06121B),
    surfaceContainerHigh = Color(0xFF0A1A26),
    surfaceContainerHighest = Color(0xFF0E2231),
    inverseSurface = Color(0xFFF4F8FF),
    inverseOnSurface = Color(0xFF06121B),
    outline = Color(0xFF3A5A73),
    outlineVariant = Color(0xFF1C3445),
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun PlaygroundTheme(
    isDarkTheme: Boolean = true,
    isDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    // Acessibilidade: tamanho do texto escolhido nas Configurações do Trynnity.
    TrynnityConfig.garantirCarregado(LocalContext.current)
    val densidade = LocalDensity.current
    val escala = TrynnityConfig.escalaTexto.floatValue
    CompositionLocalProvider(
        LocalDensity provides Density(densidade.density, densidade.fontScale * escala)
    ) {
        MaterialTheme(
            colorScheme = TrynnityColorScheme,
            typography = PlaygroundTypography,
            content = content
        )
    }
}

// Esquemas antigos (app base) mantidos só como referência.
@Suppress("unused")
private val legacySchemes = listOf(PlaygroundDarkColorScheme, PlaygroundLightColorScheme)
