// Signo.kt
// el signo de moody: un domo que sube y baja, nueve veces. en reposo va cortado en sus piezas; cuando pasa algo se
// cierra en una sola figura, abre los ojos y lo dice. también la luz de la portada, que es una imagen de 1,5 KB con
// grano encima: no hay sombreador ni desenfoque, así que no gasta gpu.

package com.saerling.moody.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.saerling.moody.R
import com.saerling.moody.ui.theme.Moody
import com.saerling.moody.ui.utils.AppMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** cuánto mide el signo a lo ancho y a lo alto, en sus unidades */
const val SignoAncho = 1.94f
const val SignoAlto = 1.88f

private const val Paso = 0.68f
private const val Radio = 0.29f
private const val Alto = 0.52f

/**
 * las nueve piezas alrededor de [centro], con [u] píxeles por unidad. [ola] (0 a 1) las sube y las baja como el
 * parlante que son.
 */
fun Path.piezasDelSigno(centro: Offset, u: Float, ola: Float = 0f) {
    for (r in 0..2) for (c in 0..2) {
        val sube = (r + c) % 2 == 0
        val alto = Alto * u * (1f + 0.42f * ola * sin(c * 2.1f + r * 1.3f + ola * 6f))
        val x = centro.x + (c - 1) * Paso * u
        val base = centro.y + (r - 1) * Paso * u + (if (sube) 1 else -1) * Alto / 2f * u
        moveTo(x - Radio * u, base)
        arcTo(Rect(x - Radio * u, base - alto, x + Radio * u, base + alto), 180f, if (sube) 180f else -180f, false)
        close()
    }
}

/** el signo como un ícono: quieto y cortado */
@Composable
fun SignoIcono(modifier: Modifier, color: Color = Color.White) {
    Spacer(
        modifier.drawWithCache {
            val path = Path().apply { piezasDelSigno(size.centro(), size.minDimension / SignoAncho) }
            onDrawBehind { drawPath(path, color) }
        }
    )
}

private fun Size.centro() = Offset(width / 2f, height / 2f)

/**
 * el signo de la portada. cada [suceso] nuevo (que no sea nulo) lo cierra, le abre los ojos unos segundos y lo vuelve
 * a cortar. sin nada que contar queda quieto y no pide cuadros.
 */
@Composable
fun SignoVivo(suceso: Any?, modifier: Modifier = Modifier, color: Color = Color.White) {
    val junto = remember { Animatable(0f) }
    val ojos = remember { Animatable(0f) }
    val ola = remember { Animatable(0f) }
    LaunchedEffect(suceso) {
        if (suceso == null) return@LaunchedEffect
        if (AppMotion.enabled) {
            launch { ola.animateTo(1f, tween(260)); ola.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }
        }
        junto.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 210f))
        ojos.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 320f))
        delay(1100)
        // un parpadeo
        ojos.animateTo(0.1f, tween(70)); ojos.animateTo(1f, tween(110))
        delay(1500)
        ojos.animateTo(0f, tween(120))
        junto.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 210f))
    }
    val piezas = remember { Path() }
    val borde = remember { Path() }
    val vista = remember { Path() }
    Spacer(
        modifier.drawBehind {
            val u = size.width / SignoAncho
            val centro = size.centro()
            val j = junto.value.coerceIn(0f, 1f)
            piezas.rewind()
            piezas.piezasDelSigno(centro, u, ola.value)
            if (j <= 0.001f) {
                drawPath(piezas, color)
                return@drawBehind
            }
            // al cerrarse, cada pieza engorda hasta tocar a las otras, dentro de un cuadro redondeado
            val lado = 1.02f * u
            borde.rewind()
            borde.addRoundRect(RoundRect(Rect(centro - Offset(lado, lado), centro + Offset(lado, lado)), CornerRadius(0.5f * u * j)))
            vista.rewind()
            ojosDelSigno(vista, centro, u, ojos.value)
            clipPath(borde) {
                drawPath(piezas, color)
                drawPath(piezas, color, style = Stroke(width = 0.8f * u * j, join = StrokeJoin.Round))
            }
            if (ojos.value > 0.03f) drawPath(vista, Moody.Plum)
        }
    )
}

private fun ojosDelSigno(path: Path, centro: Offset, u: Float, abiertos: Float) {
    val alto = max(0.4f * u * abiertos, 2f)
    val ancho = 0.15f * u
    for (lado in intArrayOf(-1, 1)) {
        val x = centro.x + lado * 0.3f * u
        val y = centro.y - 0.06f * u
        path.addRoundRect(RoundRect(x - ancho / 2, y - alto / 2, x + ancho / 2, y + alto / 2, CornerRadius(ancho / 2)))
    }
}

/** la luz con grano: la imagen llena el espacio y [corre] (0 a 1) la mueve despacio dentro de él */
@Composable
fun Modifier.luz(corre: () -> Float = { 0f }): Modifier {
    val imagen = ImageBitmap.imageResource(R.drawable.luz)
    // la imagen es más grande que el espacio: sin recorte se derrama sobre lo de abajo
    return drawBehind { clipRect { pintaLuz(imagen, corre()) } }
}

private fun DrawScope.pintaLuz(imagen: ImageBitmap, corre: Float) {
    // un quinto más grande que el espacio, para que tenga hacia dónde moverse
    val escala = max(size.width / imagen.width, size.height / imagen.height) * 1.2f
    val ancho = imagen.width * escala
    val alto = imagen.height * escala
    val x = (size.width - ancho) * (0.35f + 0.65f * corre)
    val y = (size.height - alto) * (0.8f - 0.8f * corre)
    drawImage(
        image = imagen,
        dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
        dstSize = IntSize(ancho.roundToInt(), alto.roundToInt()),
        filterQuality = FilterQuality.Medium,
    )
    drawRect(brush = FrostGrainBrush, alpha = 0.075f)
}
