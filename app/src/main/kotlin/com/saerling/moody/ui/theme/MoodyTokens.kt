// MoodyTokens.kt
// los colores y medidas de moody, los mismos de las demás apps de juan: blanco y negro, un solo acento (el rosa de la
// luz de su ícono) y la luz solo en la portada, el ícono y lo que está encendido. el tema se cambia aquí y toda la app
// lo sigue, porque cada color se lee al dibujar.

package com.saerling.moody.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** los tonos de un tema: fondo, tarjeta, lo que va sobre la tarjeta, línea y las tres tintas */
class MoodyPalette(
    val night: Color,
    val surface: Color,
    val raised: Color,
    val line: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
) {
    companion object {
        val Black = MoodyPalette(
            night = Color.Black, surface = Color(0xFF17171A), raised = Color(0xFF232327), line = Color(0xFF2E2E34),
            ink = Color(0xFFFAFAFA), ink2 = Color(0xFFB9B9C0), ink3 = Color(0xFF94949C),
        )

        // con «negro puro» apagado, el negro suave de los dibujos
        val Soft = MoodyPalette(
            night = Color(0xFF0B0B0C), surface = Color(0xFF1B1B1F), raised = Color(0xFF27272C), line = Color(0xFF33333A),
            ink = Color(0xFFFAFAFA), ink2 = Color(0xFFB9B9C0), ink3 = Color(0xFF94949C),
        )
        val Nord = MoodyPalette(
            night = Color(0xFF2E3440), surface = Color(0xFF3B4252), raised = Color(0xFF434C5E), line = Color(0xFF4C566A),
            ink = Color(0xFFECEFF4), ink2 = Color(0xFFD8DEE9), ink3 = Color(0xFFB4BECF),
        )
    }
}

object Moody {
    var palette: MoodyPalette by mutableStateOf(MoodyPalette.Black)

    // fondos
    val Night get() = palette.night
    val Surface get() = palette.surface
    val Raised get() = palette.raised
    val Line get() = palette.line

    // tinta
    val Ink get() = palette.ink
    val Ink2 get() = palette.ink2
    val Ink3 get() = palette.ink3

    // el acento: lo encendido, el avance y el anillo
    val Accent = Color(0xFFF0739A)
    val OnAccent = Color(0xFF2A0A20)

    // estados: rojo avisa, verde está listo
    val Red = Color(0xFFFF6B6B)
    val Green = Color(0xFF4CD38A)

    // los tonos de la luz, para la portada y los fondos teñidos
    val Plum = Color(0xFF3C0F38)
    val DeepRed = Color(0xFF8A1F2C)
    val DeepGreen = Color(0xFF0F2E20)

    // esquinas: miniatura, casilla, tarjeta y panel que crece
    val RadiusS = 8.dp
    val RadiusM = 14.dp
    val RadiusL = 20.dp
    val RadiusPanel = 28.dp

    // el borde de la pantalla
    val Edge = 20.dp

    // vidrio mate, solo en lo que flota
    const val GlassTintAlpha = 0.72f
    val GlassBlur = 22.dp
    const val GlassEdgeAlpha = 0.14f
    const val GlassHighlightAlpha = 0.10f
}
