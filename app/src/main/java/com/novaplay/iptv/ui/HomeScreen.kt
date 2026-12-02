package com.novaplay.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaplay.iptv.Nav
import com.novaplay.iptv.Screen
import com.novaplay.iptv.data.Account
import com.novaplay.iptv.data.Repo

/** Accueil façon IBO Player Pro : 3 grandes tuiles + raccourcis. */
@Composable
fun HomeScreen(nav: Nav) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    val isM3u = Repo.account?.type == Account.M3U

    Column(Modifier.fillMaxSize().background(Pal.bg).padding(horizontal = 48.dp, vertical = 32.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandLogo()
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Pal.card)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Pal.green))
                    Spacer(Modifier.width(8.dp))
                    Text(Repo.expiry, color = Pal.soft, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.width(20.dp))
            Clock(28.sp)
        }
        Spacer(Modifier.height(28.dp))

        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            BigTile(
                "TV en direct", "Guide des programmes, favoris, zapping rapide", Ico.tv,
                listOf(Color(0xFF1E3A8A), Color(0xFF4F8CFF)),
                Modifier.weight(1.35f).fillMaxHeight().focusRequester(first)
            ) { nav.go(Screen.Live()) }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                BigTile(
                    "Films", "Reprise de lecture", Ico.film,
                    listOf(Color(0xFF7C2D12), Color(0xFFF5A524)),
                    Modifier.weight(1f).fillMaxWidth()
                ) { nav.go(Screen.Vod(series = false)) }
                BigTile(
                    "Séries", if (isM3u) "Non disponible en M3U" else "Saisons et épisodes", Ico.series,
                    listOf(Color(0xFF4C1D95), Color(0xFFA78BFA)),
                    Modifier.weight(1f).fillMaxWidth()
                ) { if (!isM3u) nav.go(Screen.Vod(series = true)) }
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SmallTile("Favoris", Ico.heart) { nav.go(Screen.Live(favoritesFirst = true)) }
            SmallTile("Recharger", Ico.refresh) { nav.replaceAll(Screen.Splash) }
            SmallTile("Paramètres", Ico.sliders) { nav.go(Screen.Settings) }
            SmallTile("Changer de compte", Ico.user) { nav.replaceAll(Screen.Login) }
        }
    }
}

@Composable
private fun BigTile(
    title: String,
    sub: String,
    icon: ImageVector,
    colors: List<Color>,
    modifier: Modifier,
    onClick: () -> Unit
) {
    FocusBox(onClick, modifier, RoundedCornerShape(22.dp), bg = Pal.card, focusedBg = Pal.card, scale = 1.04f) { f ->
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(if (f) colors else listOf(Pal.card, Pal.cardHi))
            )
        )
        Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, tint = if (f) Color.White else colors.last(), modifier = Modifier.size(44.dp))
            Column {
                Text(title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(sub, color = if (f) Color.White.copy(alpha = 0.85f) else Pal.muted, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun SmallTile(label: String, icon: ImageVector, onClick: () -> Unit) {
    FocusBox(onClick, Modifier.height(64.dp), RoundedCornerShape(16.dp)) { f ->
        Row(
            Modifier.fillMaxHeight().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = if (f) Pal.bg else Pal.soft, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = if (f) Pal.bg else Pal.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
