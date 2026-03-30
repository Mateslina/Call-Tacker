package cz.cvut.fit.calltracker.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import cz.cvut.fit.calltracker.features.settings.domain.AppThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = DarkWhite,
    onPrimary = DarkBlack,
    primaryContainer = DarkSurfaceAlt,
    onPrimaryContainer = DarkOnBackground,

    secondary = DarkOnSurface,
    onSecondary = DarkBlack,
    secondaryContainer = DarkSurfaceAlt,
    onSecondaryContainer = DarkOnBackground,

    tertiary = DarkOnSurfaceVariant,
    onTertiary = DarkBlack,
    tertiaryContainer = DarkSurfaceAlt2,
    onTertiaryContainer = DarkOnBackground,

    background = DarkBackground,
    onBackground = DarkOnBackground,

    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceAlt,
    onSurfaceVariant = DarkOnSurfaceVariant,

    surfaceContainer = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerHigh = DarkSurfaceAlt,
    surfaceContainerHighest = DarkSurfaceAlt2,

    outline = DarkOutline,
    outlineVariant = DarkOutlineSoft,
    inverseSurface = DarkOnBackground,
    inverseOnSurface = DarkBackground,
    inversePrimary = DarkBlack,

    error = Color(0xFFE34F4F),
    onError = Color(0xFF0E0F11),

    errorContainer = Color(0xFF1A0F10),
    onErrorContainer = Color(0xFFE6E7E9),

    scrim = Color(0x99000000)
)

private val LightColorScheme = lightColorScheme(
    primary = LightBlack,
    onPrimary = LightWhite,
    primaryContainer = LightSurfaceAlt,
    onPrimaryContainer = LightOnBackground,

    secondary = LightOnSurface,
    onSecondary = LightWhite,
    secondaryContainer = LightSurfaceAlt,
    onSecondaryContainer = LightOnBackground,

    tertiary = LightOnSurfaceVariant,
    onTertiary = LightWhite,
    tertiaryContainer = LightSurfaceAlt2,
    onTertiaryContainer = LightOnBackground,

    background = LightBackground,
    onBackground = LightOnBackground,

    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceAlt,
    onSurfaceVariant = LightOnSurfaceVariant,

    surfaceContainer = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainerLowest = LightBackground,
    surfaceContainerHigh = LightSurfaceAlt,
    surfaceContainerHighest = LightSurfaceAlt2,

    outline = LightOutline,
    outlineVariant = LightOutlineSoft,
    inverseSurface = LightOnBackground,
    inverseOnSurface = LightSurface,
    inversePrimary = LightWhite,

    error = Color(0xFFE34F4F),
    onError = Color(0xFF0E0F11),

    errorContainer = Color(0xFF1A0F10),
    onErrorContainer = Color(0xFFE6E7E9),

    scrim = Color(0x66000000)
)

@Composable
fun CallTrackerTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}