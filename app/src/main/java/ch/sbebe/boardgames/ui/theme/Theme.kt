package ch.sbebe.boardgames.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import ch.sbebe.boardgames.data.settings.ThemeMode

// Custom Light Color Scheme - Playful Purple & Orange
private val LightColorScheme = lightColorScheme(
    primary = Purple500,
    onPrimary = Color.White,
    primaryContainer = Purple100,
    onPrimaryContainer = Purple800,
    secondary = Orange400,
    onSecondary = Color.White,
    secondaryContainer = Orange100,
    onSecondaryContainer = Orange700,
    tertiary = Mint400,
    onTertiary = Color.White,
    tertiaryContainer = Mint100,
    onTertiaryContainer = Mint600,
    error = Red500,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Red600,
    background = LightBackground,
    onBackground = Purple900,
    surface = LightSurface,
    onSurface = Purple900,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Purple700,
    outline = Purple300
)

// Custom Dark Color Scheme - Refined purple with improved readability
private val DarkColorScheme = darkColorScheme(
    primary = Purple300,
    onPrimary = Purple900,
    primaryContainer = Purple700,
    onPrimaryContainer = Purple100,
    secondary = Orange300,
    onSecondary = Orange700,
    secondaryContainer = Color(0xFF4A3D2E),   // Muted brown-orange for less visual noise
    onSecondaryContainer = Orange100,
    tertiary = Mint300,
    onTertiary = Mint600,
    tertiaryContainer = Color(0xFF1E3D35),    // Muted dark teal
    onTertiaryContainer = Mint100,
    error = Red400,
    onError = Color.White,
    errorContainer = Color(0xFF4A2525),       // Muted dark red
    onErrorContainer = Color(0xFFFFDAD6),
    background = DarkBackground,
    onBackground = DarkOnBackground,          // Clean off-white instead of purple-tinted
    surface = DarkSurface,
    onSurface = DarkOnSurface,                // Clean off-white instead of purple-tinted
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,  // Better contrast gray
    outline = Color(0xFF5C5868)               // Neutral purple-gray for better visibility
)

// Rounded shapes for playful feel
private val GameVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GameVaultTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false, // Disabled to use our custom playful palette
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.surface.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = GameVaultShapes,
        content = content
    )
}
