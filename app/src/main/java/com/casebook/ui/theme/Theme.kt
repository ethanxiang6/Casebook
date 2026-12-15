package com.casebook.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.casebook.R

/** Royal navy and cobalt with gilt: the palette Silver Palace's menus are built from. */
object Palace {
    val Ink = Color(0xFF070B1A)
    val Night = Color(0xFF0C1330)
    val Cobalt = Color(0xFF17244C)
    val CobaltHi = Color(0xFF223468)
    val Line = Color(0xFF2A3866)
    val Gold = Color(0xFFC9A24A)
    val GoldHi = Color(0xFFE8CD84)
    val GoldDim = Color(0xFF6E5A2C)
    val Ivory = Color(0xFFEEE7D5)
    val Silver = Color(0xFFA9B3C5)
    val Mist = Color(0xFF7D88A1)
    val Fog = Color(0xFF59647D)
    val Good = Color(0xFF86BF95)
    val Warn = Color(0xFFDDA05A)
    val Bad = Color(0xFFD9705F)
    val Five = Gold
    val Four = Color(0xFFB394E8)
    val Three = Color(0xFF7896C9)

    fun rarity(r: Int) = when { r >= 5 -> Five; r == 4 -> Four; else -> Three }

    /** Damage types seen so far; anything new falls back to silver. */
    fun damage(type: String?) = when (type?.lowercase()) {
        "ignis" -> Color(0xFFE27B4C)
        "gravitas" -> Color(0xFF9C86E2)
        "glacies", "frost", "ice" -> Color(0xFF7CC4E4)
        "fulmen", "electro", "lightning" -> Color(0xFFD9C05A)
        "ventus", "wind" -> Color(0xFF7FCFAE)
        else -> Silver
    }
}

val Display = FontFamily(
    Font(R.font.cormorant_regular, FontWeight.Normal),
    Font(R.font.cormorant_medium, FontWeight.Medium),
    Font(R.font.cormorant_semibold, FontWeight.SemiBold),
    Font(R.font.cormorant_bold, FontWeight.Bold),
)

val Body = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
)

/** Engraved caption: tiny, bold, widely tracked capitals. */
val Caption = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.22.em)

val PalaceType = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 58.sp, lineHeight = 60.sp, fontFeatureSettings = "lnum"),
    displayMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 48.sp, fontFeatureSettings = "lnum"),
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp, fontFeatureSettings = "lnum"),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp, fontFeatureSettings = "lnum"),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 27.sp, lineHeight = 32.sp, fontFeatureSettings = "lnum"),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 28.sp, fontFeatureSettings = "lnum"),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 27.sp, fontFeatureSettings = "lnum"),
    titleMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Body, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.03.em),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.04.em),
    labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.05.em),
)

@Composable
fun CasebookTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palace.Gold, onPrimary = Palace.Ink,
            primaryContainer = Palace.GoldDim, onPrimaryContainer = Palace.Ivory,
            secondary = Palace.Silver, onSecondary = Palace.Ink,
            background = Palace.Ink, onBackground = Palace.Ivory,
            surface = Palace.Night, onSurface = Palace.Ivory,
            surfaceVariant = Palace.Cobalt, onSurfaceVariant = Palace.Silver,
            surfaceContainerLowest = Palace.Ink, surfaceContainerLow = Palace.Night,
            surfaceContainer = Palace.Night, surfaceContainerHigh = Palace.Cobalt, surfaceContainerHighest = Palace.CobaltHi,
            outline = Palace.Line, outlineVariant = Palace.GoldDim,
            error = Palace.Bad, onError = Palace.Ink,
        ),
        typography = PalaceType,
        content = content,
    )
}
