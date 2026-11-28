package com.angel.launcher.core.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.angel.launcher.core.model.AppIconSource
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.model.ThemeMode

val AccentPalette = listOf(
    Color(0xFF4C8DFF), // azul
    Color(0xFFFF7A59), // coral
    Color(0xFF2FBF9B), // menta
    Color(0xFFFFB400), // ámbar
    Color(0xFFFF5C93), // rosa
    Color(0xFF8E9BAE), // grafito
)

val SolidPalette = listOf(
    Color(0xFF0E1013),
    Color(0xFF1B2A3A),
    Color(0xFF14342B),
    Color(0xFF3A1F26),
    Color(0xFFF2EEE6),
    Color(0xFFDDE6F0),
)

val GradientPalette: List<Pair<Color, Color>> = listOf(
    Color(0xFF0F2027) to Color(0xFF2C5364),
    Color(0xFFFF512F) to Color(0xFFDD2476),
    Color(0xFF134E5E) to Color(0xFF71B280),
    Color(0xFF232526) to Color(0xFF414345),
    Color(0xFFFDC830) to Color(0xFFF37335),
    Color(0xFF1A2980) to Color(0xFF26D0CE),
)

val FolderPalette = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF4C8DFF),
    Color(0xFFFF7A59),
    Color(0xFF2FBF9B),
    Color(0xFFFFB400),
    Color(0xFFFF5C93),
)

/** Color de textos/iconos que se dibujan directamente sobre el fondo (blanco u oscuro según el fondo). */
val LocalContentOnWallpaper = compositionLocalOf { Color.White }
val LocalMotion = staticCompositionLocalOf { Motion.Default }
val LocalIconSource = staticCompositionLocalOf<AppIconSource> { error("AppIconSource no proporcionado") }

fun onColorFor(background: Color): Color =
    if (background.luminance() > 0.5f) Color(0xFF111418) else Color.White

private val DarkSurface = Color(0xFF16191E)
private val LightSurface = Color(0xFFF7F8FA)

private fun darkScheme(accent: Color): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = onColorFor(accent),
    primaryContainer = accent.copy(alpha = 0.28f).compositeOver(DarkSurface),
    onPrimaryContainer = Color.White,
    secondary = accent,
    onSecondary = onColorFor(accent),
    background = Color(0xFF0E1013),
    onBackground = Color(0xFFE8EAEE),
    surface = DarkSurface,
    onSurface = Color(0xFFE8EAEE),
    surfaceVariant = Color(0xFF22262D),
    onSurfaceVariant = Color(0xFFB4BAC4),
    outline = Color(0xFF3A404A),
    error = Color(0xFFFF6B6B),
)

private fun lightScheme(accent: Color): ColorScheme = lightColorScheme(
    primary = accent,
    onPrimary = onColorFor(accent),
    primaryContainer = accent.copy(alpha = 0.2f).compositeOver(LightSurface),
    onPrimaryContainer = Color(0xFF111418),
    secondary = accent,
    onSecondary = onColorFor(accent),
    background = Color(0xFFEFF1F4),
    onBackground = Color(0xFF14171B),
    surface = LightSurface,
    onSurface = Color(0xFF14171B),
    surfaceVariant = Color(0xFFE3E6EB),
    onSurfaceVariant = Color(0xFF4A515C),
    outline = Color(0xFFC3C8D0),
    error = Color(0xFFD93636),
)

private val LauncherTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
)

@Composable
fun LauncherTheme(settings: LauncherSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val accent = AccentPalette[settings.accentIndex.coerceIn(0, AccentPalette.lastIndex)]
    val scheme = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) darkScheme(accent) else lightScheme(accent)
    }
    MaterialTheme(colorScheme = scheme, typography = LauncherTypography) {
        CompositionLocalProvider(LocalMotion provides Motion.from(settings.animationSpeed)) {
            content()
        }
    }
}
