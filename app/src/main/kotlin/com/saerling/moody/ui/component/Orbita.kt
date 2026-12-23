// Orbita.kt
// el indicador de carga de todas las apps de juan: tres puntos en órbita. lleva el nombre y los parámetros del de
// material para que cada pantalla solo cambie su import; con avance conocido sigue siendo el anillo de material.

package com.saerling.moody.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saerling.moody.ui.theme.Moody
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val VueltaMs = 1100

@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = Moody.Ink,
    strokeWidth: Dp = 4.dp,
    trackColor: Color = Color.Transparent,
) {
    val giro = rememberInfiniteTransition(label = "orbita")
    val vuelta by giro.animateFloat(0f, 1f, infiniteRepeatable(tween(VueltaMs, easing = LinearEasing)), label = "vuelta")
    Spacer(
        modifier
            .progressSemantics()
            .size(28.dp)
            .drawBehind {
                val punto = size.minDimension * 0.105f
                val radio = size.minDimension / 2f - punto * 1.4f
                for (i in 0..2) {
                    // cada punto va un tercio atrás y un poco más tenue que el anterior
                    val a = ((vuelta - i * 0.13f) * 2f * PI).toFloat()
                    drawCircle(
                        color = color,
                        radius = punto * (1.25f - i * 0.22f),
                        center = center + Offset(cos(a) * radio, sin(a) * radio),
                        alpha = 1f - i * 0.28f,
                    )
                }
            }
    )
}

@Composable
fun CircularProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = Moody.Accent,
    strokeWidth: Dp = ProgressIndicatorDefaults.CircularStrokeWidth,
    trackColor: Color = Moody.Raised,
    strokeCap: StrokeCap = StrokeCap.Round,
) = androidx.compose.material3.CircularProgressIndicator(
    progress = progress, modifier = modifier, color = color, strokeWidth = strokeWidth, trackColor = trackColor, strokeCap = strokeCap,
)
