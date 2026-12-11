package io.github.ak800i.bodybuildinglog.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ak800i.bodybuildinglog.data.ThemeMode

private val Dark = darkColorScheme(
    primary = Color(0xFFFF8F59),
    onPrimary = Color(0xFF3D1300),
    primaryContainer = Color(0xFF5C2711),
    onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = Color(0xFF5AD8CB),
    onSecondary = Color(0xFF003733),
    secondaryContainer = Color(0xFF12504A),
    onSecondaryContainer = Color(0xFFA9F3EA),
    tertiary = Color(0xFFBFA9FF),
    onTertiary = Color(0xFF2A1366),
    tertiaryContainer = Color(0xFF3F2C7E),
    onTertiaryContainer = Color(0xFFE6DEFF),
    background = Color(0xFF111215),
    onBackground = Color(0xFFE5E2E1),
    surface = Color(0xFF111215),
    onSurface = Color(0xFFE5E2E1),
    surfaceVariant = Color(0xFF2B2C31),
    onSurfaceVariant = Color(0xFFC3C5CE),
    surfaceContainerLowest = Color(0xFF0C0D10),
    surfaceContainerLow = Color(0xFF18191D),
    surfaceContainer = Color(0xFF1D1E22),
    surfaceContainerHigh = Color(0xFF26272C),
    surfaceContainerHighest = Color(0xFF313237),
    outline = Color(0xFF8D9099),
    outlineVariant = Color(0xFF43464E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val Light = lightColorScheme(
    primary = Color(0xFFB34A1A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBCC),
    onPrimaryContainer = Color(0xFF3A1300),
    secondary = Color(0xFF006A62),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFA6F2E8),
    onSecondaryContainer = Color(0xFF00201D),
    tertiary = Color(0xFF6A53B0),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE8DDFF),
    onTertiaryContainer = Color(0xFF22005D),
    background = Color(0xFFFBF8F6),
    onBackground = Color(0xFF1D1B1A),
    surface = Color(0xFFFBF8F6),
    onSurface = Color(0xFF1D1B1A),
    surfaceVariant = Color(0xFFF2E3DC),
    onSurfaceVariant = Color(0xFF53443E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F2F0),
    surfaceContainer = Color(0xFFF0ECEA),
    surfaceContainerHigh = Color(0xFFEAE6E4),
    surfaceContainerHighest = Color(0xFFE4E1DF),
    outline = Color(0xFF85736C),
    outlineVariant = Color(0xFFD8C2BA),
)

private val AppTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontWeight = FontWeight.Bold),
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Big numeric style used for weights, reps and timers. */
val NumberStyle = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)

@Composable
fun BodybuildingLogTheme(mode: ThemeMode, dynamicColor: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
}

/** Difficulty colours of the original app (1 = easiest … 5 = hardest); 0 = warm-up / not rated. */
val DifficultyColors = listOf(
    Color(0xFF9E9E9E), Color(0xFF00EA98), Color(0xFF1EEA00), Color(0xFFE7EA00), Color(0xFFEA8000), Color(0xFFEA1200),
)
val DifficultyNames = listOf("Warm-up", "Very easy", "Easy", "Moderate", "Hard", "Max effort")

/** Palette for series and body parts without colour. */
val ChartPalette = listOf(
    Color(0xFFFF8F59), Color(0xFF5AD8CB), Color(0xFFBFA9FF), Color(0xFFFFC857), Color(0xFF7BB2FF),
    Color(0xFFFF6B8B), Color(0xFF9BE15D), Color(0xFFB0BEC5),
)
