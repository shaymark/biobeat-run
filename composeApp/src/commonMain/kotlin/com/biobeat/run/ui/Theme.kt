package com.biobeat.run.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.biobeat.run.domain.ThemeMode
import com.biobeat.run.domain.resolveDarkTheme
import com.biobeat.run.domain.toggledLightDarkMode
import com.biobeat.run.generated.resources.Res
import com.biobeat.run.generated.resources.heebo_regular
import com.biobeat.run.platform.ApplySystemBars
import org.jetbrains.compose.resources.Font

data class BiobeatColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val primary: Color,
    val onPrimary: Color,
    val onBackground: Color,
    val muted: Color,
    val run: Color,
    val walk: Color,
    val danger: Color,
    val header: Color,
    val onHeader: Color,
    val onHeaderMuted: Color,
    val headerChip: Color,
    val headerBorder: Color,
    val softPrimary: Color,
    val mapPlaceholder: Color,
    val shareCard: Color,
    val onShareCard: Color,
    val logoMark: Color,
    val avatarRing: Color,
    val slate: Color,
    val onSlate: Color,
)

val LightBiobeatColors = BiobeatColors(
    isDark = false,
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    elevated = Color(0xFFF1F5F9),
    border = Color(0xFFE2E8F0),
    primary = Color(0xFF0099BC),
    onPrimary = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0F172A),
    muted = Color(0xFF334155),
    run = Color(0xFF16A34A),
    walk = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    header = Color(0xFFFFFFFF),
    onHeader = Color(0xFF0F172A),
    onHeaderMuted = Color(0xFF334155),
    headerChip = Color(0xFFF1F5F9),
    headerBorder = Color(0xFFE2E8F0),
    softPrimary = Color(0xFFE0F7FC),
    mapPlaceholder = Color(0xFFE2E8F0),
    shareCard = Color(0xFF0F172A),
    onShareCard = Color(0xFFFFFFFF),
    logoMark = Color(0xFFFFFFFF),
    avatarRing = Color(0xFFFFFFFF),
    slate = Color(0xFF1E293B),
    onSlate = Color(0xFFFFFFFF),
)

val DarkBiobeatColors = BiobeatColors(
    isDark = true,
    background = Color(0xFF0B1220),
    surface = Color(0xFF131C2E),
    elevated = Color(0xFF1E293B),
    border = Color(0xFF263348),
    primary = Color(0xFF00B4D8),
    onPrimary = Color(0xFF06131C),
    onBackground = Color(0xFFF8FAFC),
    muted = Color(0xFF94A3B8),
    run = Color(0xFF22C55E),
    walk = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
    header = Color(0xFF131C2E),
    onHeader = Color(0xFFF8FAFC),
    onHeaderMuted = Color(0xFFF8FAFC),
    headerChip = Color(0xFF1E293B),
    headerBorder = Color(0xFF131C2E),
    softPrimary = Color(0xFF123044),
    mapPlaceholder = Color(0xFF1E293B),
    shareCard = Color(0xFF131C2E),
    onShareCard = Color(0xFFF8FAFC),
    logoMark = Color(0xFFFFFFFF),
    avatarRing = Color(0xFF263348),
    slate = Color(0xFF1E293B),
    onSlate = Color(0xFFF8FAFC),
)

val LocalBiobeatColors = staticCompositionLocalOf { LightBiobeatColors }

data class ThemeController(
    val mode: ThemeMode,
    val isDark: Boolean,
    val setMode: (ThemeMode) -> Unit,
    val toggleLightDark: () -> Unit,
)

val LocalThemeController = staticCompositionLocalOf {
    ThemeController(
        mode = ThemeMode.SYSTEM,
        isDark = false,
        setMode = {},
        toggleLightDark = {},
    )
}

val Ice: Color
    @Composable get() = LocalBiobeatColors.current.background

val CardIce: Color
    @Composable get() = LocalBiobeatColors.current.surface

val TextMuted: Color
    @Composable get() = LocalBiobeatColors.current.muted

val BorderSubtle: Color
    @Composable get() = LocalBiobeatColors.current.border

val RunCyanSoft: Color
    @Composable get() = LocalBiobeatColors.current.softPrimary

val Cyan: Color
    @Composable get() = LocalBiobeatColors.current.primary

val Green: Color
    @Composable get() = LocalBiobeatColors.current.run

val Amber: Color
    @Composable get() = LocalBiobeatColors.current.walk

val StopRed: Color
    @Composable get() = LocalBiobeatColors.current.danger

val Navy = Color(0xFF1E293B)
val NavyDeep = Color(0xFF0F172A)
val SoftBlue = Color(0xFF7DD3FC)
val IndigoCalm = Color(0xFF6366F1)
val WalkGreenSoft = Color(0xFFE8F8E4)

@Composable
fun biobeatColors(): BiobeatColors = LocalBiobeatColors.current

@Composable
fun heeboFamily(): FontFamily {
    val regular = Font(Res.font.heebo_regular, FontWeight.Normal)
    val medium = Font(Res.font.heebo_regular, FontWeight.Medium)
    val bold = Font(Res.font.heebo_regular, FontWeight.Bold)
    return remember(regular, medium, bold) { FontFamily(regular, medium, bold) }
}

@Composable
fun BiobeatTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = resolveDarkTheme(themeMode, systemDark)
    val colors = if (isDark) DarkBiobeatColors else LightBiobeatColors
    val controller = ThemeController(
        mode = themeMode,
        isDark = isDark,
        setMode = onThemeModeChange,
        toggleLightDark = { onThemeModeChange(toggledLightDarkMode(isDark)) },
    )
    val family = heeboFamily()
    val typography = Typography(
        displayLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 40.sp),
        headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 28.sp),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 22.sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 16.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    )
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.walk,
            tertiary = colors.run,
            background = colors.background,
            surface = colors.surface,
            onBackground = colors.onBackground,
            onSurface = colors.onBackground,
            primaryContainer = colors.softPrimary,
            onPrimaryContainer = colors.onBackground,
            secondaryContainer = colors.elevated,
            onSecondaryContainer = colors.onBackground,
            surfaceVariant = colors.elevated,
            onSurfaceVariant = colors.muted,
            outline = colors.border,
            error = colors.danger,
            onError = colors.onPrimary,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.walk,
            tertiary = colors.run,
            background = colors.background,
            surface = colors.surface,
            onBackground = colors.onBackground,
            onSurface = colors.onBackground,
            primaryContainer = colors.softPrimary,
            onPrimaryContainer = colors.onBackground,
            secondaryContainer = Color(0xFFFFF4D6),
            onSecondaryContainer = colors.onBackground,
            surfaceVariant = colors.elevated,
            onSurfaceVariant = colors.muted,
            outline = colors.border,
            error = colors.danger,
            onError = colors.onPrimary,
        )
    }
    ApplySystemBars(
        isDarkTheme = isDark,
        headerIsDark = isDark,
        followSystem = themeMode == ThemeMode.SYSTEM,
    )
    CompositionLocalProvider(
        LocalBiobeatColors provides colors,
        LocalThemeController provides controller,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
