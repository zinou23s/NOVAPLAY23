package com.novaplay.iptv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object Pal {
    val bg = Color(0xFF07090D)
    val side = Color(0xFF0C1017)
    val card = Color(0xFF101521)
    val cardHi = Color(0xFF1A2232)
    val now = Color(0xFF152038)
    val border = Color(0xFF1F2738)
    val text = Color(0xFFE8ECF3)
    val soft = Color(0xFFA3ADBF)
    val muted = Color(0xFF8A94A8)
    val accent = Color(0xFF4F8CFF)
    val live = Color(0xFFE5484D)
    val gold = Color(0xFFF5A524)
    val violet = Color(0xFFA78BFA)
    val green = Color(0xFF34D399)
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
        content = content
    )
}

/** Icônes au trait (24x24), même style que les maquettes. */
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

object Ico {
    val tv = strokeIcon("M5 6h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z", "M8 2l4 4 4-4")
    val film = strokeIcon("M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4")
    val series = strokeIcon("M4 7h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z", "M6 3h12")
    val heart = strokeIcon("M12 21l-8.5-8.3a5 5 0 0 1 7.1-7.1L12 7l1.4-1.4a5 5 0 0 1 7.1 7.1z")
    val sliders = strokeIcon("M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6")
    val refresh = strokeIcon("M3 12a9 9 0 1 0 3-6.7L3 8", "M3 3v5h5")
    val user = strokeIcon("M20 21a8 8 0 0 0-16 0", "M12 3a4 4 0 1 1 0 8a4 4 0 0 1 0-8z")
    val play = strokeIcon("M7 4l13 8-13 8z")
}
