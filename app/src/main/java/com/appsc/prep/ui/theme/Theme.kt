package com.appsc.prep.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The app's colours, light or dark ([dark], set from the reader's choice in ProgressStore.darkMode). Every colour is
 * read when drawn, so the whole app follows a switch at once.
 */
object C {
    var dark by mutableStateOf(false)

    private fun c(light: Long, night: Long) = if (dark) Color(night) else Color(light)

    val Navy get() = c(0xFF0F2557, 0xFFD6DEFA)
    /** navy as a filled background (white text on it) */
    val NavyFill get() = c(0xFF0F2557, 0xFF2B3B78)
    val Ink get() = c(0xFF12203A, 0xFFF3F5FA)
    val Body get() = c(0xFF1F2937, 0xFFE6EAF1)
    val Muted get() = c(0xFF5A6B88, 0xFFB8C2D4)
    val Faint get() = c(0xFF8A96AD, 0xFF95A1B8)
    val Accent get() = c(0xFF3949AB, 0xFF93A3FF)
    /** accent as a filled background (white text on it) */
    val AccentFill get() = c(0xFF3949AB, 0xFF4F5FD0)
    val AccentSoft get() = c(0xFFE8EAF6, 0xFF252B48)
    val Blue get() = c(0xFF1D4ED8, 0xFF9DBBFF)
    val Line get() = c(0xFFE5E8EF, 0xFF2E3446)
    val Chip get() = c(0xFFF1F3F6, 0xFF232836)
    val Surface get() = c(0xFFF7F8FA, 0xFF171B24)
    val ExamBg get() = c(0xFFFFF4E8, 0xFF3A2A1C)
    val ExamInk get() = c(0xFF9A3412, 0xFFFFB27A)
    val SeeBg get() = c(0xFFF3EEFF, 0xFF2B2440)
    val SeeInk get() = c(0xFF6D28D9, 0xFFC4A8FF)
    val Green get() = c(0xFF15803D, 0xFF4FCB7E)
    val GreenSoft get() = c(0xFFE7F6EC, 0xFF183025)
    val High get() = c(0xFFC62828, 0xFFFF6B63)
    val HighSoft get() = c(0xFFFDECEC, 0xFF3A1F23)
    val Med get() = c(0xFFB45309, 0xFFF2A54A)
    val MedSoft get() = c(0xFFFFF4E0, 0xFF372A16)
    val Light get() = c(0xFF4B5563, 0xFFC5CCD8)
    val LightSoft get() = c(0xFFF1F3F6, 0xFF232836)
    val FabSoft get() = c(0xFFA9C1F0, 0xFF34477A)
    /** cards, sheets and option boxes (white in light mode) */
    val Card get() = c(0xFFFFFFFF, 0xFF1C212C)
    /** the page behind everything */
    val Page get() = c(0xFFFFFFFF, 0xFF11151D)
    /** the strongest text: question stems, titles (black in light mode) */
    val Strong get() = c(0xFF000000, 0xFFF2F4F8)

    /** a pastel box or highlight colour made for light mode, toned down in dark mode so light text stays readable */
    fun soft(bg: Color): Color = if (dark) lerp(bg, Color(0xFF1C212C), 0.8f) else bg

    /** a dark ink made for a pastel box, lightened in dark mode */
    fun ink(fg: Color): Color = if (dark) lerp(fg, Color.White, 0.55f) else fg
}

@Composable
fun PrepTheme(content: @Composable () -> Unit) {
    val dark = C.dark
    val colors = if (dark) darkColorScheme(
        primary = C.AccentFill,
        onPrimary = Color.White,
        primaryContainer = C.AccentSoft,
        onPrimaryContainer = C.Navy,
        secondary = C.Navy,
        background = C.Page,
        onBackground = C.Ink,
        surface = C.Page,
        onSurface = C.Ink,
        surfaceVariant = C.Surface,
        onSurfaceVariant = C.Muted,
        outline = C.Line,
        outlineVariant = C.Line,
        surfaceContainer = C.Card,
        surfaceContainerLow = C.Card,
        surfaceContainerHigh = C.Card,
    ) else lightColorScheme(
        primary = C.Accent,
        onPrimary = Color.White,
        primaryContainer = C.AccentSoft,
        onPrimaryContainer = C.Navy,
        secondary = C.Navy,
        background = Color.White,
        onBackground = C.Ink,
        surface = Color.White,
        onSurface = C.Ink,
        surfaceVariant = C.Surface,
        onSurfaceVariant = C.Muted,
        outline = C.Line,
        outlineVariant = C.Line,
        surfaceContainer = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainerHigh = Color.White,
    )
    val type = Typography(
        headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold, color = C.Strong),
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    )
    MaterialTheme(colorScheme = colors, typography = type, content = content)
}
