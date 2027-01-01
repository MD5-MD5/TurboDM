package com.turbodm.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.turbodm.app.data.model.ThemeMode

// Core Obsidian + Volt Design Tokens
val Volt = Color(0xFFE2FF4D)
val VoltDim = Color(0xFFB7CF39)
val VoltSurfaceDark = Color(0xFF1E2212)
val VoltBorderDark = Color(0xFF47521B)

val ObsidianBg = Color(0xFF090A0D)
val ObsidianSurface = Color(0xFF111318)
val ObsidianSurfaceElevated = Color(0xFF171A22)
val ObsidianBorder = Color(0xFF232834)
val ObsidianBorderSubtle = Color(0xFF1B1F29)

val SemanticSuccess = Color(0xFF34D399)
val SemanticWarning = Color(0xFFFBBF24)
val SemanticError = Color(0xFFFB7185)
val SemanticPrivate = Color(0xFFA78BFA)

data class TurboColors(
    val isDark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val accentBorder: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val privateAccent: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val pillNavSurface: Color,
    val textMuted: Color
)

val LocalTurboColors = staticCompositionLocalOf {
    TurboColors(
        isDark = true,
        accent = Volt,
        onAccent = ObsidianBg,
        accentContainer = VoltSurfaceDark,
        accentBorder = VoltBorderDark,
        success = SemanticSuccess,
        warning = SemanticWarning,
        danger = SemanticError,
        privateAccent = SemanticPrivate,
        cardSurface = ObsidianSurface,
        cardBorder = ObsidianBorderSubtle,
        pillNavSurface = Color(0xEB14171F),
        textMuted = Color(0xFF8B93A5)
    )
}

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF111318),
    onPrimary = Color(0xFFE2FF4D),
    primaryContainer = Color(0xFFEFF9B5),
    onPrimaryContainer = Color(0xFF181D07),
    secondary = Color(0xFF3F4A14),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFF5D1),
    onSecondaryContainer = Color(0xFF1B2107),
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF0D0F14),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0D0F14),
    surfaceVariant = Color(0xFFECEFF4),
    onSurfaceVariant = Color(0xFF565E70),
    outline = Color(0xFFD2D7E0),
    outlineVariant = Color(0xFFE3E6EC),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF)
)

private val DarkColorScheme = darkColorScheme(
    primary = Volt,
    onPrimary = ObsidianBg,
    primaryContainer = VoltSurfaceDark,
    onPrimaryContainer = Volt,
    secondary = VoltDim,
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF1C2017),
    onSecondaryContainer = Color(0xFFE6F49B),
    background = ObsidianBg,
    onBackground = Color(0xFFF5F7FA),
    surface = ObsidianSurface,
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = Color(0xFF8B93A5),
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle,
    error = SemanticError,
    onError = Color(0xFF360612)
)

private val AmoledColorScheme = darkColorScheme(
    primary = Volt,
    onPrimary = ObsidianBg,
    primaryContainer = Color(0xFF171A0A),
    onPrimaryContainer = Volt,
    secondary = VoltDim,
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF13160D),
    onSecondaryContainer = Color(0xFFE6F49B),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF08090C),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF12141A),
    onSurfaceVariant = Color(0xFF8890A2),
    outline = Color(0xFF1F242E),
    outlineVariant = Color(0xFF171B22),
    error = SemanticError,
    onError = Color(0xFF360612)
)

private val TurboTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 52.sp,
        lineHeight = 56.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp
    )
)

val TabularStyle = TextStyle(
    fontFeatureSettings = "tnum",
    fontFamily = FontFamily.SansSerif
)

@Composable
fun TurboDMTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val colorScheme = when (themeMode) {
        ThemeMode.SYSTEM -> if (isDark) DarkColorScheme else LightColorScheme
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.DARK -> DarkColorScheme
        ThemeMode.AMOLED -> AmoledColorScheme
    }

    val turboColors = if (isDark) {
        val isAmoled = themeMode == ThemeMode.AMOLED
        TurboColors(
            isDark = true,
            accent = Volt,
            onAccent = ObsidianBg,
            accentContainer = if (isAmoled) Color(0xFF171A0A) else VoltSurfaceDark,
            accentBorder = VoltBorderDark,
            success = SemanticSuccess,
            warning = SemanticWarning,
            danger = SemanticError,
            privateAccent = SemanticPrivate,
            cardSurface = if (isAmoled) Color(0xFF0A0C10) else ObsidianSurface,
            cardBorder = if (isAmoled) Color(0xFF1B2029) else ObsidianBorderSubtle,
            pillNavSurface = if (isAmoled) Color(0xF00B0D11) else Color(0xEB13161E),
            textMuted = Color(0xFF8B93A5)
        )
    } else {
        TurboColors(
            isDark = false,
            accent = Color(0xFF111318),
            onAccent = Volt,
            accentContainer = Color(0xFFEFF9B5),
            accentBorder = Color(0xFFC2D938),
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            privateAccent = Color(0xFF7C3AED),
            cardSurface = Color(0xFFFFFFFF),
            cardBorder = Color(0xFFE3E6EC),
            pillNavSurface = Color(0xF0FFFFFF),
            textMuted = Color(0xFF5A6273)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalTurboColors provides turboColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TurboTypography,
            content = content
        )
    }
}
