package com.novaplay.iptv.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novaplay.iptv.Nav
import com.novaplay.iptv.Screen
import com.novaplay.iptv.data.Account
import com.novaplay.iptv.data.Channel
import com.novaplay.iptv.data.Movie
import com.novaplay.iptv.data.PlayItem
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo
import com.novaplay.iptv.data.Series
import com.novaplay.iptv.play
import kotlinx.coroutines.delay

fun Movie.toPlayItem() = PlayItem(name, "Film", url, poster, live = false, favKey = key, resumeKey = key)

/** Accueil dynamique : menu latéral, mise en avant qui défile, rangées de contenus. */
@Composable
fun HomeScreen(nav: Nav) {
    val ctx = LocalContext.current
    val isM3u = Repo.account?.type == Account.M3U
    var version by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        runCatching { Repo.loadLive() }; version++
        runCatching { Repo.loadMovies() }; version++
        if (!isM3u) { runCatching { Repo.loadSeries() }; version++ }
    }
    val recentChannels: List<Channel> = remember(version) {
        val byKey = Repo.channels.associateBy { it.key }
        Prefs.recents().mapNotNull { byKey[it] }.take(15)
    }
    val resume: List<Movie> = remember(version) { Repo.movies.filter { Prefs.position(it.key) > 0 }.take(15) }
    val newMovies: List<Movie> = remember(version) { Repo.recentMovies(20) }
    val newSeries: List<Series> = remember(version) { Repo.recentSeries(20) }
    val featured: List<Movie> = remember(version) { newMovies.filter { !it.poster.isNullOrBlank() }.take(6) }

    var heroIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(featured.size) {
        while (featured.size > 1) { delay(7_000); heroIndex = (heroIndex + 1) % featured.size }
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(100); runCatching { first.requestFocus() } }

    Row(Modifier.fillMaxSize().background(Pal.bg)) {
        // ---------- Menu latéral ----------
        Column(
            Modifier.width(230.dp).fillMaxHeight().background(Pal.side).padding(horizontal = 14.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.padding(start = 6.dp, bottom = 22.dp)) { BrandLogo(42.dp) }
            NavItem("Accueil", Ico.home, selected = true, modifier = Modifier.focusRequester(first)) { }
            NavItem("Rechercher", Ico.search, color = Pal.green, scale = 1.08f) { nav.go(Screen.Search) }
            // Couleur propre à chaque grande rubrique, pour s'y retrouver d'un coup d'œil.
            NavItem("TV en direct", Ico.tv, color = Pal.blue, scale = 1.12f) { nav.go(Screen.Live()) }
            NavItem("Films", Ico.film, color = Color(0xFFFF9F1C), scale = 1.12f) { nav.go(Screen.Vod(series = false)) }
            if (!isM3u) NavItem("Séries", Ico.series, color = Pal.violet, scale = 1.12f) { nav.go(Screen.Vod(series = true)) }
            Spacer(Modifier.weight(1f))
            NavItem("Playlists", Ico.user) { nav.go(Screen.Playlists) }
            NavItem("Recharger", Ico.refresh) { nav.replaceAll(Screen.Splash) }
            NavItem("Paramètres", Ico.sliders) { nav.go(Screen.Settings) }
        }

        // ---------- Contenu ----------
        Pivot(0.32f) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                item {
                    Hero(featured.getOrNull(heroIndex), onPlay = { m -> ctx.play(listOf(m.toPlayItem()), 0) })
                }
                if (recentChannels.isNotEmpty()) item {
                    ContentRow("Chaînes récentes") {
                        itemsIndexed(recentChannels, key = { i, c -> "$i-${c.key}" }) { i, c ->
                            ChannelCard(c) { ctx.play(recentChannels.map { it.toPlayItem("Récents") }, i) }
                        }
                    }
                }
                if (resume.isNotEmpty()) item {
                    ContentRow("Continuer à regarder") {
                        itemsIndexed(resume, key = { i, m -> "$i-${m.key}" }) { _, m ->
                            PosterCard(m.name, m.poster, progress = true) { ctx.play(listOf(m.toPlayItem()), 0) }
                        }
                    }
                }
                if (newMovies.isNotEmpty()) item {
                    ContentRow("Films ajoutés récemment") {
                        itemsIndexed(newMovies, key = { i, m -> "$i-${m.key}" }) { _, m ->
                            PosterCard(m.name, m.poster) { ctx.play(listOf(m.toPlayItem()), 0) }
                        }
                    }
                }
                if (newSeries.isNotEmpty()) item {
                    ContentRow("Séries ajoutées récemment") {
                        itemsIndexed(newSeries, key = { i, s -> "$i-${s.id}" }) { _, s ->
                            PosterCard(s.name, s.cover) { nav.go(Screen.SeriesDetail(s)) }
                        }
                    }
                }
                item {
                    Text(
                        (Prefs.account?.name?.let { "$it · " } ?: "") + Repo.expiry, color = Pal.muted, fontSize = 13.sp,
                        modifier = Modifier.padding(start = 40.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    color: Color = Pal.accent,
    scale: Float = 1.04f,
    onClick: () -> Unit
) {
    FocusBox(
        onClick, modifier.fillMaxWidth().height(50.dp), RoundedCornerShape(14.dp),
        bg = if (selected) Pal.cardHi else Color.Transparent,
        focusedBg = color, focusedBorder = color, scale = scale
    ) { f ->
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (f) Color.White else if (selected) Pal.accent else if (color != Pal.accent) color else Pal.soft, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(
                label, color = if (f || selected) Color.White else Pal.soft, fontSize = 16.sp,
                fontWeight = if (f || selected) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun Hero(m: Movie?, onPlay: (Movie) -> Unit) {
    Box(Modifier.fillMaxWidth().height(330.dp)) {
        AnimatedContent(
            targetState = m,
            transitionSpec = { fadeIn(tween(700)) togetherWith fadeOut(tween(700)) },
            label = "hero"
        ) { cur ->
            Box(Modifier.fillMaxSize()) {
                if (cur?.poster != null) {
                    AsyncImage(
                        cur.poster, null, Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop, alpha = 0.55f
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF3A0D16), Pal.bg))))
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(listOf(Pal.bg, Pal.bg.copy(alpha = 0.85f), Color.Transparent))
                    )
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Pal.bg))
                    )
                )
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 40.dp, bottom = 10.dp).fillMaxWidth(0.55f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Pal.accentBrush).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("NOUVEAU", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                Spacer(Modifier.width(12.dp))
                Clock(18.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                m?.name ?: "Bienvenue sur Lecteur Z23",
                color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 42.sp
            )
            if (m != null) {
                val r = m.rating
                if (r.isNotBlank() && r != "0") {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Ico.star, null, tint = Pal.gold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(r, color = Pal.gold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(16.dp))
                PillButton("Regarder", { onPlay(m) }, icon = Ico.play)
            }
        }
    }
}

@Composable
fun ContentRow(title: String, items: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column {
        Text(
            title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 40.dp, bottom = 12.dp)
        )
        Pivot(0.06f) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 40.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                content = items
            )
        }
    }
}

@Composable
fun ChannelCard(c: Channel, onClick: () -> Unit) {
    FocusBox(onClick, Modifier.width(170.dp).height(110.dp), RoundedCornerShape(16.dp), bg = Pal.card, focusedBg = Pal.cardHi, scale = 1.08f) { f ->
        Column(
            Modifier.fillMaxSize().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            ChannelLogo(c.logo, c.name, 52.dp, Color.Transparent)
            Spacer(Modifier.height(8.dp))
            Text(
                c.name, color = if (f) Color.White else Pal.soft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PosterCard(title: String, image: String?, progress: Boolean = false, onFocus: (() -> Unit)? = null, onClick: () -> Unit) {
    Column(Modifier.width(150.dp)) {
        FocusBox(
            onClick, Modifier.fillMaxWidth().aspectRatio(2f / 3f), RoundedCornerShape(14.dp),
            bg = Pal.card, focusedBg = Pal.card, scale = 1.08f, onFocus = onFocus
        ) { _ ->
            Text(
                title, color = Pal.soft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Center).padding(10.dp), maxLines = 4
            )
            if (!image.isNullOrBlank()) {
                AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            if (progress) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.5f))) {
                    Box(Modifier.fillMaxWidth(0.5f).fillMaxHeight().background(Pal.accent))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = Pal.soft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
