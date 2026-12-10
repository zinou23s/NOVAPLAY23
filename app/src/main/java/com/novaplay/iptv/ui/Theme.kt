package com.novaplay.iptv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novaplay.iptv.R

/** Palette sombre, contrastée, accent rouge du logo 23. */
object Pal {
    val bg = Color(0xFF06070B)
    val bg2 = Color(0xFF0B0D13)
    val side = Color(0xFF0D1017)
    val card = Color(0xFF141821)
    val cardHi = Color(0xFF1D2330)
    val now = Color(0xFF2A1218)
    val border = Color(0xFF252B38)
    val text = Color(0xFFFFFFFF)
    val soft = Color(0xFFC9D0DD)
    val muted = Color(0xFF8E97AA)
    val accent = Color(0xFFFF2D46)
    val accent2 = Color(0xFFFF7A3D)
    val live = Color(0xFFFF2D46)
    val gold = Color(0xFFFFC233)
    val blue = Color(0xFF4C8DFF)
    val violet = Color(0xFF9B7BFF)
    val green = Color(0xFF2EE59D)

    val accentBrush = Brush.horizontalGradient(listOf(accent, accent2))
}

val Outfit = FontFamily(
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
    Font(R.font.outfit_extrabold, FontWeight.ExtraBold)
)

private fun TextStyle.o() = copy(fontFamily = Outfit)

private val AppTypography = Typography().let {
    it.copy(
        displayLarge = it.displayLarge.o(), displayMedium = it.displayMedium.o(), displaySmall = it.displaySmall.o(),
        headlineLarge = it.headlineLarge.o(), headlineMedium = it.headlineMedium.o(), headlineSmall = it.headlineSmall.o(),
        titleLarge = it.titleLarge.o(), titleMedium = it.titleMedium.o(), titleSmall = it.titleSmall.o(),
        bodyLarge = it.bodyLarge.o(), bodyMedium = it.bodyMedium.o(), bodySmall = it.bodySmall.o(),
        labelLarge = it.labelLarge.o(), labelMedium = it.labelMedium.o(), labelSmall = it.labelSmall.o()
    )
}

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pal.accent,
            background = Pal.bg,
            surface = Pal.side,
            onSurface = Pal.text,
            onBackground = Pal.text
        ),
        typography = AppTypography,
        content = content
    )
}

/**
 * Défilement « pivot » façon TiviMate : l'élément sélectionné reste à la même hauteur
 * et c'est la liste qui glisse en douceur autour de lui.
 */
@OptIn(ExperimentalFoundationApi::class)
fun pivotSpec(parentFraction: Float): BringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val initialTarget = parentFraction * containerSize
        val spaceAvailable = containerSize - initialTarget
        val target = if (size <= containerSize && spaceAvailable < size) containerSize - size else initialTarget
        return offset - target
    }
}

/** Icônes au trait (24x24). */
private fun strokeIcon(vararg paths: String): ImageVector =
    ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).apply {
        paths.forEach {
            addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }.build()

/** Icônes pleines (24x24). */
private fun fillIcon(vararg paths: String): ImageVector =
    ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).apply {
        paths.forEach { addPath(pathData = addPathNodes(it), fill = SolidColor(Color.White)) }
    }.build()

object Ico {
    val tv = strokeIcon("M5 6h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z", "M8 2l4 4 4-4")
    val film = strokeIcon("M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4")
    val series = strokeIcon("M4 7h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z", "M6 3h12")
    val heart = strokeIcon("M12 21l-8.5-8.3a5 5 0 0 1 7.1-7.1L12 7l1.4-1.4a5 5 0 0 1 7.1 7.1z")
    val sliders = strokeIcon("M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6")
    val refresh = strokeIcon("M3 12a9 9 0 1 0 3-6.7L3 8", "M3 3v5h5")
    val user = strokeIcon("M20 21a8 8 0 0 0-16 0", "M12 3a4 4 0 1 1 0 8a4 4 0 0 1 0-8z")
    val home = strokeIcon("M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z")
    val play = fillIcon("M7 4.5v15a1 1 0 0 0 1.5.86l12.5-7.5a1 1 0 0 0 0-1.72L8.5 3.64A1 1 0 0 0 7 4.5z")
    val pause = fillIcon("M6 4h4v16H6z", "M14 4h4v16h-4z")
    val next = fillIcon("M5 4.5v15a1 1 0 0 0 1.5.86L17 14v5h2V5h-2v5L6.5 3.64A1 1 0 0 0 5 4.5z")
    val prev = fillIcon("M19 4.5v15a1 1 0 0 1-1.5.86L7 14v5H5V5h2v5l10.5-6.36A1 1 0 0 1 19 4.5z")
    val back10 = strokeIcon("M3 12a9 9 0 1 0 3-6.7L3 8", "M3 3v5h5", "M10 10v6M14 10h-1.5v6H14a1 1 0 0 0 1-1v-4a1 1 0 0 0-1-1z")
    val fwd10 = strokeIcon("M21 12a9 9 0 1 1-3-6.7L21 8", "M21 3v5h-5", "M9 10v6M13 10h-1.5v6H13a1 1 0 0 0 1-1v-4a1 1 0 0 0-1-1z")
    val list = strokeIcon("M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01")
    val audio = strokeIcon("M11 5L6 9H2v6h4l5 4z", "M15.5 8.5a5 5 0 0 1 0 7", "M19 5a10 10 0 0 1 0 14")
    val subs = strokeIcon("M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M6 12h4M14 12h4M6 15h8")
    val speed = strokeIcon("M12 13l4-4", "M3.5 18a10 10 0 1 1 17 0")
    val aspect = strokeIcon("M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M7 9v-1h3M17 15v1h-3")
    val search = strokeIcon("M11 4a7 7 0 1 1 0 14a7 7 0 0 1 0-14z", "M21 21l-5-5")
    val star = fillIcon("M12 2l3 7 7 .6-5.3 4.7 1.6 7L12 17.6 5.7 21.3l1.6-7L2 9.6 9 9z")
    val info = strokeIcon("M12 3a9 9 0 1 1 0 18a9 9 0 0 1 0-18z", "M12 11v5M12 8h.01")
}
