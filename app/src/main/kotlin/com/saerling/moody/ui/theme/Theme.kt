// Theme.kt

package com.saerling.moody.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score

val DefaultThemeColor = Moody.Accent

/**
 * moody renders dark-only.
 *
 * The light palette was never finished - large parts of the UI hardcode white text and dark
 * glass - so on a light-mode phone the app looked broken rather than light. Pinned here as one
 * switch instead of being decided independently at every call site.
 */
const val ForceDarkTheme = true

@Composable
fun MoodyTheme(
    darkTheme: Boolean = ForceDarkTheme,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current

    // Dynamic (Material You) colour is deliberately not used - the app ships its own palette.
    // The branch is gone rather than dead-but-present: dynamic*ColorScheme is API 31.
    val baseColorScheme = run {

        if (darkTheme) {
            darkColorScheme(
                primary = Moody.Accent,
                onPrimary = Moody.OnAccent,
                primaryContainer = Moody.Plum,
                onPrimaryContainer = Moody.Ink,
                secondary = Moody.Green,
                onSecondary = Moody.DeepGreen,
                secondaryContainer = Moody.Raised,
                onSecondaryContainer = Moody.Ink,
                tertiary = Moody.Red,
                onTertiary = Color.Black,
                tertiaryContainer = Moody.DeepRed,
                onTertiaryContainer = Moody.Ink,
                error = Moody.Red,
                onError = Color.Black,
                background = Moody.Night,
                onBackground = Moody.Ink,
                surface = Moody.Night,
                onSurface = Moody.Ink,
                surfaceVariant = Moody.Surface,
                onSurfaceVariant = Moody.Ink2,
                surfaceContainerLowest = Moody.Night,
                surfaceContainerLow = Moody.Surface,
                surfaceContainer = Moody.Surface,
                surfaceContainerHigh = Moody.Raised,
                surfaceContainerHighest = Moody.Line,
                outline = Moody.Ink3,
                outlineVariant = Moody.Line,
                surfaceTint = Moody.Night,
            )
        } else {
            lightColorScheme(
                primary = Color.Black,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE0E0E0),
                onPrimaryContainer = Color.Black,
                secondary = Color(0xFF333333),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFCCCCCC),
                onSecondaryContainer = Color.Black,
                background = Color.White,
                onBackground = Color.Black,
                surface = Color.White,
                onSurface = Color.Black,
                surfaceVariant = Color(0xFFF0F0F0),
                onSurfaceVariant = Color.Black,
                surfaceTint = Color.White
            )
        }
    }

    // el negro puro y Nord ya vienen en la paleta (Moody.palette); fuera de ella solo queda la TV, siempre negra
    val colorScheme = remember(baseColorScheme, pureBlack, darkTheme) {
        baseColorScheme.pureBlack(darkTheme && pureBlack && Moody.palette === MoodyPalette.Black)
    }

    val font = InterFontFamily
    val display = DisplayFontFamily
    val typography = remember(font, display) { appTypography(font, display) }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
    ) {
        ProvideTextStyle(
            value = typography.bodyLarge,
            content = content
        )
    }
}

fun Bitmap.extractThemeColor(): Color {
    val colorsToPopulation = Palette.from(this)
        .maximumColorCount(8)
        .generate()
        .swatches
        .associate { it.rgb to it.population }
    val rankedColors = Score.score(colorsToPopulation)
    return Color(rankedColors.first())
}

fun Bitmap.extractGradientColors(): List<Color> {
    val extractedColors = Palette.from(this)
        .maximumColorCount(64)
        .generate()
        .swatches
        .associate { it.rgb to it.population }

    val orderedColors = Score.score(extractedColors, 2, 0xff4285f4.toInt(), true)
        .sortedByDescending { Color(it).luminance() }

    return if (orderedColors.size >= 2)
        listOf(Color(orderedColors[0]), Color(orderedColors[1]))
    else
        listOf(Color(0xFF595959), Color(0xFF0D0D0D))
}

fun ColorScheme.pureBlack(apply: Boolean) =
    if (apply) copy(
        surface = Color.Black,
        background = Color.Black
    ) else this

val ColorSaver = object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)
    override fun SaverScope.save(value: Color): Int = value.toArgb()
}
