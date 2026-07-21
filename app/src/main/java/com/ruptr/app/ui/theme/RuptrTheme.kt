package com.ruptr.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.ruptr.app.R

private data class RuptrPalette(
    val background: Color,
    val surface: Color,
    val raised: Color,
    val primaryText: Color,
    val mutedText: Color,
    val divider: Color,
    val accent: Color,
    val primaryButton: Color,
    val onPrimaryButton: Color,
    val focus: Color,
    val warning: Color,
    val success: Color,
    val error: Color,
    val meditation: Color,
    val streak: Color,
)

private val LightPalette = RuptrPalette(
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    raised = Color(0xFFF1F5F9),
    primaryText = Color(0xFF0F172A),
    mutedText = Color(0xFF64748B),
    divider = Color(0xFFE2E8F0),
    accent = Color(0xFF10B981),
    primaryButton = Color(0xFF0F172A),
    onPrimaryButton = Color.White,
    focus = Color(0xFF3B82F6),
    warning = Color(0xFFF59E0B),
    success = Color(0xFF22C55E),
    error = Color(0xFFEF4444),
    meditation = Color(0xFF06B6D4),
    streak = Color(0xFFFBBF24),
)

private val DarkPalette = RuptrPalette(
    background = Color(0xFF0B1120),
    surface = Color(0xFF111827),
    raised = Color(0xFF1E293B),
    primaryText = Color(0xFFF8FAFC),
    mutedText = Color(0xFFCBD5E1),
    divider = Color(0xFF334155),
    accent = Color(0xFF10B981),
    primaryButton = Color(0xFF10B981),
    onPrimaryButton = Color.White,
    focus = Color(0xFF3B82F6),
    warning = Color(0xFFF59E0B),
    success = Color(0xFF22C55E),
    error = Color(0xFFEF4444),
    meditation = Color(0xFF06B6D4),
    streak = Color(0xFFFBBF24),
)

private val LocalRuptrPalette = staticCompositionLocalOf { DarkPalette }

/** Semantic, psychology-led colors. They automatically follow the selected app theme. */
object RuptrColor {
    val Void: Color @Composable get() = LocalRuptrPalette.current.background
    val Surface: Color @Composable get() = LocalRuptrPalette.current.surface
    val Raised: Color @Composable get() = LocalRuptrPalette.current.raised
    val Fire: Color @Composable get() = LocalRuptrPalette.current.accent
    val Ember: Color @Composable get() = LocalRuptrPalette.current.success
    val PrimaryText: Color @Composable get() = LocalRuptrPalette.current.primaryText
    val MutedText: Color @Composable get() = LocalRuptrPalette.current.mutedText
    val Dim: Color @Composable get() = LocalRuptrPalette.current.divider
    val PrimaryButton: Color @Composable get() = LocalRuptrPalette.current.primaryButton
    val OnPrimaryButton: Color @Composable get() = LocalRuptrPalette.current.onPrimaryButton
    val Focus: Color @Composable get() = LocalRuptrPalette.current.focus
    val Warning: Color @Composable get() = LocalRuptrPalette.current.warning
    val Win: Color @Composable get() = LocalRuptrPalette.current.success
    val Fail: Color @Composable get() = LocalRuptrPalette.current.error
    val Meditation: Color @Composable get() = LocalRuptrPalette.current.meditation
    val Streak: Color @Composable get() = LocalRuptrPalette.current.streak
}

// Inter is bundled with the app so the wellness hierarchy is consistent offline and across devices.
private val RuptrInter = FontFamily(
    Font(R.font.inter_variable, FontWeight.Normal),
    Font(R.font.inter_variable, FontWeight.SemiBold),
    Font(R.font.inter_variable, FontWeight.Bold),
)
val RuptrDisplay = RuptrInter
val RuptrBody = RuptrInter
val RuptrMono = FontFamily.Monospace

private val RuptrTypography = Typography(
    displayLarge = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 58.sp, lineHeight = 62.sp, letterSpacing = (-1.2).sp),
    displayMedium = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    bodyLarge = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.5.sp),
    labelMedium = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.8.sp),
)

@Composable
fun RuptrTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val preference by RuptrThemePreferences.observe(context).collectAsState(
        initial = RuptrThemeMode.SYSTEM,
    )
    val useDark = when (preference) {
        RuptrThemeMode.SYSTEM -> isSystemInDarkTheme()
        RuptrThemeMode.LIGHT -> false
        RuptrThemeMode.DARK -> true
    }
    val palette = if (useDark) DarkPalette else LightPalette
    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onPrimaryButton,
            background = palette.background,
            onBackground = palette.primaryText,
            surface = palette.surface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.raised,
            onSurfaceVariant = palette.mutedText,
            outline = palette.divider,
            error = palette.error,
        )
    } else {
        lightColorScheme(
            primary = palette.primaryButton,
            onPrimary = palette.onPrimaryButton,
            background = palette.background,
            onBackground = palette.primaryText,
            surface = palette.surface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.raised,
            onSurfaceVariant = palette.mutedText,
            outline = palette.divider,
            error = palette.error,
        )
    }
    val view = LocalView.current

    SideEffect {
        (view.context as? android.app.Activity)?.window?.let { window ->
            window.statusBarColor = palette.background.toArgb()
            window.navigationBarColor = palette.background.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalRuptrPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme, typography = RuptrTypography, content = content)
    }
}
