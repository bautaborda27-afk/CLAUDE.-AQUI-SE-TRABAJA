package com.aijourney.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Ink {
    val Background = Color(0xFF0A0A0B)
    val Surface = Color(0xFF131315)
    val Raised = Color(0xFF1C1C1F)
    val Line = Color(0xFF26262A)
    val Track = Color(0xFF222226)
    val Text = Color(0xFFF4F4F5)
    val Soft = Color(0xFFA1A1AA)
    val Faint = Color(0xFF85858E)
    val Bar = Color(0xFF5B5B64)
    val Danger = Color(0xFFF08A80)
}

private const val Tabular = "tnum"

private val JourneyType = Typography(
    displayMedium = TextStyle(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp, fontFeatureSettings = Tabular),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp, fontFeatureSettings = Tabular),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, fontFeatureSettings = Tabular),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = Tabular),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = Tabular),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = Tabular),
)

@Composable
fun JourneyTheme(accent: Color, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            onPrimary = Ink.Background,
            primaryContainer = Ink.Raised,
            onPrimaryContainer = Ink.Text,
            secondary = Ink.Soft,
            onSecondary = Ink.Background,
            secondaryContainer = Ink.Raised,
            onSecondaryContainer = Ink.Text,
            tertiary = accent,
            background = Ink.Background,
            onBackground = Ink.Text,
            surface = Ink.Background,
            onSurface = Ink.Text,
            surfaceVariant = Ink.Raised,
            onSurfaceVariant = Ink.Soft,
            surfaceTint = Color.Transparent,
            surfaceContainerLowest = Ink.Background,
            surfaceContainerLow = Ink.Surface,
            surfaceContainer = Ink.Surface,
            surfaceContainerHigh = Ink.Raised,
            surfaceContainerHighest = Ink.Raised,
            outline = Ink.Bar,
            outlineVariant = Ink.Line,
            error = Ink.Danger,
            onError = Ink.Background,
        ),
        typography = JourneyType,
        content = content,
    )
}
