// Type.kt

package com.saerling.moody.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.saerling.moody.R

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

// la letra de moody: instrument serif en la portada, los títulos y las frases; geist en filas, botones y datos, con las
// cifras alineadas (ambas SIL OFL, recortadas a latín, griego y cirílico)
val MoodyText = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
    Font(R.font.geist_bold, FontWeight.Bold),
)
// el mismo archivo para todos los pesos: así un título que pida negrita no sale con una negrita inventada
val MoodyDisplay = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black)
        .map { Font(R.font.instrument_serif, it) },
)

/** cifras del mismo ancho, para tiempos y cuentas que cambian o van en columna */
const val TabularNumbers = "tnum"

/** a look module's font, standing in for inter across the app while that look is on; null is inter */
object LookFont {
    var family: FontFamily? by mutableStateOf(null)
}

/** the font picked in settings (inter, system, serif or mono); a look module's font still wins over it */
object UserFont {
    val choices = listOf("moody", "inter", "system", "serif", "mono")
    var name: String by mutableStateOf("moody")
    val family: FontFamily?
        get() = when (name) {
            "system" -> FontFamily.SansSerif
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            "inter" -> Inter
            else -> null
        }
}

// read through a state, so text set in it follows a look's font turning on or off
val InterFontFamily: FontFamily get() = LookFont.family ?: UserFont.family ?: MoodyText

/** titles: instrument serif unless a look or the font setting picked something else */
val DisplayFontFamily: FontFamily get() = LookFont.family ?: UserFont.family ?: MoodyDisplay

/** the app's text styles in [font], rebuilt when a look's font comes or goes; [display] is the book face of the titles */
fun appTypography(font: FontFamily, display: FontFamily = font): Typography {
    // la serif ya viene dibujada para títulos: va en su peso, sin negrita inventada; otra letra sí la pide
    val titleWeight = if (display == MoodyDisplay) FontWeight.Normal else FontWeight.SemiBold
    fun title(size: Int, line: Int) = TextStyle(
        fontFamily = display, fontWeight = titleWeight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-0.015).em,
    )
    fun text(size: Int, line: Int, weight: FontWeight, spacing: Float = -0.01f) = TextStyle(
        fontFamily = font, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.em,
    )
    return Typography(
        displayLarge = title(57, 62),
        displayMedium = title(45, 50),
        displaySmall = title(36, 42),
        headlineLarge = title(36, 42),
        headlineMedium = title(30, 36),
        headlineSmall = title(24, 30),
        titleLarge = title(24, 30),
        titleMedium = text(16, 24, FontWeight.SemiBold),
        titleSmall = text(14, 20, FontWeight.SemiBold),
        bodyLarge = text(16, 24, FontWeight.Medium),
        bodyMedium = text(14, 20, FontWeight.Medium),
        bodySmall = text(13, 18, FontWeight.Normal, 0f),
        labelLarge = text(14, 20, FontWeight.Medium),
        labelMedium = text(12, 16, FontWeight.Medium, 0f),
        labelSmall = text(12, 16, FontWeight.Medium, 0f),
    )
}
