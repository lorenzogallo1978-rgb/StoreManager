package com.mystore.manager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val LightColors = lightColorScheme(
    primary = Teal700, onPrimary = Color.White, primaryContainer = Teal50, onPrimaryContainer = Teal900,
    secondary = Slate600, onSecondary = Color.White, secondaryContainer = Slate100, onSecondaryContainer = Color(0xFF263238),
    tertiary = Amber700, onTertiary = Color.Black, tertiaryContainer = Amber100, onTertiaryContainer = Color(0xFF3E2723),
    background = LightBackground, onBackground = Color(0xFF1A1C1C),
    surface = LightSurface, onSurface = Color(0xFF1A1C1C),
    error = LossRed, onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Teal200, onPrimary = Color(0xFF00332C), primaryContainer = Teal900, onPrimaryContainer = Teal50,
    secondary = Color(0xFFB0BEC5), onSecondary = Color(0xFF1C2529), secondaryContainer = Color(0xFF37474F), onSecondaryContainer = Slate100,
    tertiary = Color(0xFFFFCA28), onTertiary = Color.Black, tertiaryContainer = Color(0xFF5D4037), onTertiaryContainer = Amber100,
    background = DarkBackground, onBackground = Color(0xFFE1E3E3),
    surface = DarkSurface, onSurface = Color(0xFFE1E3E3),
    error = Color(0xFFEF9A9A), onError = Color(0xFF601410)
)

@Composable
fun StoreManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    forceRtl: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val typography = remember(context) { appTypography(AppFonts.family(context)) }
    val colors = if (darkTheme) DarkColors else LightColors
    val direction = if (forceRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(colorScheme = colors, typography = typography, content = content)
    }
}
