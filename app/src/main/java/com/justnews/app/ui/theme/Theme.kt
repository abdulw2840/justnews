package com.justnews.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.justnews.app.R
import com.justnews.app.data.Settings
import com.justnews.app.data.ThemeMode
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme

/** Accent colours offered when "Dynamic colour" is off. */
val SeedPalette: List<Pair<String, Color>> = listOf(
    "Indigo" to Color(0xFF5B5FEF),
    "Rose" to Color(0xFFE5446D),
    "Tangerine" to Color(0xFFF2762E),
    "Teal" to Color(0xFF0E9AA7),
    "Forest" to Color(0xFF3B8C4A),
    "Violet" to Color(0xFF8E5BD9),
    "Sky" to Color(0xFF2F8FE0),
    "Clay" to Color(0xFFB4654A),
)

/** One static cut of the Google Sans Flex variable font: weight, width and roundness are baked into the family. */
private fun flex(weight: Int, round: Float, width: Float = 100f): FontFamily = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.width(width),
            FontVariation.Setting("ROND", round),
        ),
    ),
)

private fun TextStyle.cut(weight: Int, round: Float, width: Float = 100f): TextStyle =
    copy(fontFamily = flex(weight, round, width), fontWeight = FontWeight(weight))

/** The reading typeface: the same font family with a calm, un-rounded cut. */
val ReaderSans: FontFamily = flex(420, 0f)
val ReaderSansBold: FontFamily = flex(700, 0f)

private fun buildTypography(): Typography {
    val b = Typography()
    return Typography(
        displayLarge = b.displayLarge.cut(760, 100f),
        displayMedium = b.displayMedium.cut(760, 100f),
        displaySmall = b.displaySmall.cut(760, 100f),
        headlineLarge = b.headlineLarge.cut(720, 100f),
        headlineMedium = b.headlineMedium.cut(720, 100f),
        headlineSmall = b.headlineSmall.cut(720, 90f),
        titleLarge = b.titleLarge.cut(640, 70f),
        titleMedium = b.titleMedium.cut(620, 50f),
        titleSmall = b.titleSmall.cut(620, 50f),
        bodyLarge = b.bodyLarge.cut(400, 0f),
        bodyMedium = b.bodyMedium.cut(400, 0f),
        bodySmall = b.bodySmall.cut(400, 0f),
        labelLarge = b.labelLarge.cut(600, 40f),
        labelMedium = b.labelMedium.cut(600, 40f),
        labelSmall = b.labelSmall.cut(600, 40f),
        displayLargeEmphasized = b.displayLargeEmphasized.cut(900, 100f),
        displayMediumEmphasized = b.displayMediumEmphasized.cut(900, 100f),
        displaySmallEmphasized = b.displaySmallEmphasized.cut(900, 100f),
        headlineLargeEmphasized = b.headlineLargeEmphasized.cut(860, 100f),
        headlineMediumEmphasized = b.headlineMediumEmphasized.cut(860, 100f),
        headlineSmallEmphasized = b.headlineSmallEmphasized.cut(860, 100f),
        titleLargeEmphasized = b.titleLargeEmphasized.cut(780, 80f),
        titleMediumEmphasized = b.titleMediumEmphasized.cut(760, 60f),
        titleSmallEmphasized = b.titleSmallEmphasized.cut(760, 60f),
        bodyLargeEmphasized = b.bodyLargeEmphasized.cut(620, 0f),
        bodyMediumEmphasized = b.bodyMediumEmphasized.cut(620, 0f),
        bodySmallEmphasized = b.bodySmallEmphasized.cut(620, 0f),
        labelLargeEmphasized = b.labelLargeEmphasized.cut(760, 50f),
        labelMediumEmphasized = b.labelMediumEmphasized.cut(760, 50f),
        labelSmallEmphasized = b.labelSmallEmphasized.cut(760, 50f),
    )
}

@Composable
fun JustNewsTheme(settings: Settings, darkOverride: Boolean? = null, content: @Composable () -> Unit) {
    val dark = darkOverride ?: when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme: ColorScheme = remember(dark, settings.dynamicColor, settings.seed, settings.amoled) {
        val base = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            val seed = SeedPalette[settings.seed.coerceIn(0, SeedPalette.lastIndex)].second
            dynamicColorScheme(seedColor = seed, isDark = dark, style = PaletteStyle.Expressive)
        }
        if (dark && settings.amoled) base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF111111),
            surfaceContainerHigh = Color(0xFF181818),
            surfaceContainerHighest = Color(0xFF202020),
        ) else base
    }
    val typography = remember { buildTypography() }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        shapes = Shapes(),
        typography = typography,
        content = content,
    )
}

/** Whether the theme resolves to dark (needed by the activity to colour the system bars). */
@Composable
fun isDark(settings: Settings): Boolean = when (settings.theme) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
