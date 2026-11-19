package com.ruptr.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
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
    val onAccent: Color,
    val primaryButton: Color,
    val onPrimaryButton: Color,
    val focus: Color,
    val warning: Color,
    val success: Color,
    val error: Color,
    val reset: Color,
    val meditation: Color,
    val sun: Color,
    val onSun: Color,
    val skyTop: Color,
    val skyMid: Color,
    val skyLow: Color,
    val ground: Color,
    val onSky: Color,
    val onSkyMuted: Color,
)

/**
 * "Morning": the clear-headed day after. Green-tinted mist instead of white keeps the screen
 * restful, pine ink replaces black, and the only warm color is the sun.
 */
private val LightPalette = RuptrPalette(
    background = Color(0xFFEDF2EE),
    surface = Color(0xFFFBFCFA),
    raised = Color(0xFFE1E9E3),
    primaryText = Color(0xFF12332D),
    mutedText = Color(0xFF55706A),
    divider = Color(0xFFCFDAD2),
    accent = Color(0xFF2B8A66),
    onAccent = Color.White,
    primaryButton = Color(0xFF12332D),
    onPrimaryButton = Color(0xFFF3F8F3),
    focus = Color(0xFF2F6FA3),
    warning = Color(0xFFB7791F),
    success = Color(0xFF2B8A66),
    error = Color(0xFFC2513A),
    reset = Color(0xFF7F5A93),
    meditation = Color(0xFF2E8C96),
    sun = Color(0xFFF0A23B),
    onSun = Color(0xFF3A2504),
    skyTop = Color(0xFFCFE3E6),
    skyMid = Color(0xFFF6E3C3),
    skyLow = Color(0xFFFBD9A6),
    ground = Color(0xFF237557),
    onSky = Color(0xFF12332D),
    onSkyMuted = Color(0xFF3F5F58),
)

/**
 * "Before dawn": most urges arrive at night, so the dark theme is a deep teal night rather than
 * black. Low arousal, no neon, and the same sun waiting on the horizon.
 */
private val DarkPalette = RuptrPalette(
    background = Color(0xFF0E1F22),
    surface = Color(0xFF152A2D),
    raised = Color(0xFF1D373A),
    primaryText = Color(0xFFE9F1EC),
    mutedText = Color(0xFFA3B8B1),
    divider = Color(0xFF2C494C),
    accent = Color(0xFF62C79A),
    onAccent = Color(0xFF0E1F22),
    primaryButton = Color(0xFF62C79A),
    onPrimaryButton = Color(0xFF0E1F22),
    focus = Color(0xFF7FB4DC),
    warning = Color(0xFFE9B45C),
    success = Color(0xFF62C79A),
    error = Color(0xFFE5826C),
    reset = Color(0xFFB79BC6),
    meditation = Color(0xFF6FC3CB),
    sun = Color(0xFFF5B95F),
    onSun = Color(0xFF2E1D03),
    skyTop = Color(0xFF12303A),
    skyMid = Color(0xFF3B4E63),
    skyLow = Color(0xFFC98A5A),
    ground = Color(0xFF1F5A47),
    onSky = Color(0xFFF3F6F1),
    onSkyMuted = Color(0xFFC9D8D6),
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
    val Streak: Color @Composable get() = LocalRuptrPalette.current.sun

    /** Text and icons placed on the green accent. */
    val OnAccent: Color @Composable get() = LocalRuptrPalette.current.onAccent

    /** A relapse is a reset, not a failure: dusk violet instead of an error red. */
    val Reset: Color @Composable get() = LocalRuptrPalette.current.reset

    /** The single warm color: earned progress and the urge button. */
    val Sun: Color @Composable get() = LocalRuptrPalette.current.sun
    val OnSun: Color @Composable get() = LocalRuptrPalette.current.onSun
    val SkyTop: Color @Composable get() = LocalRuptrPalette.current.skyTop
    val SkyMid: Color @Composable get() = LocalRuptrPalette.current.skyMid
    val SkyLow: Color @Composable get() = LocalRuptrPalette.current.skyLow
    val Ground: Color @Composable get() = LocalRuptrPalette.current.ground
    val OnSky: Color @Composable get() = LocalRuptrPalette.current.onSky
    val OnSkyMuted: Color @Composable get() = LocalRuptrPalette.current.onSkyMuted
}

// Two voices. A serif speaks the things that are about the person (their day count, a question,
// a milestone) so they read like a journal, not a dashboard. Bundled Inter carries everything
// functional, so the hierarchy is identical offline and across devices.
private val RuptrInter = FontFamily(
    Font(R.font.inter_variable, FontWeight.Normal),
    Font(R.font.inter_variable, FontWeight.Medium),
    Font(R.font.inter_variable, FontWeight.SemiBold),
    Font(R.font.inter_variable, FontWeight.Bold),
)
val RuptrDisplay: FontFamily = FontFamily.Serif
val RuptrBody: FontFamily = RuptrInter
val RuptrMono = FontFamily.Monospace

private val RuptrTypography = Typography(
    displayLarge = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 84.sp, lineHeight = 84.sp, letterSpacing = (-2.5).sp),
    displayMedium = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 37.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = RuptrDisplay, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    // Labels are sentence case, so they need no extra tracking to stay legible.
    labelLarge = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = RuptrBody, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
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
            // The XML theme starts every window dark. Follow the chosen theme so no screen shows
            // the dark window behind light-theme text.
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(palette.background.toArgb()))
            window.statusBarColor = palette.background.toArgb()
            window.navigationBarColor = palette.background.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalRuptrPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme, typography = RuptrTypography) {
            // Every screen sits on the theme's own background, so a screen that does not paint
            // one itself still gets the right backdrop and readable default text colour.
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = palette.background,
                contentColor = palette.primaryText,
            ) {
                // The background runs edge to edge behind the status and navigation bars, but
                // content starts below them (and above the keyboard). Padding here consumes the
                // insets, so a screen that pads for them itself, or a Scaffold, adds no second gap.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    content()
                }
            }
        }
    }
}
