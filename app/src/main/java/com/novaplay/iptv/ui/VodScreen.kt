package com.novaplay.iptv.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novaplay.iptv.Nav
import com.novaplay.iptv.Screen
import com.novaplay.iptv.data.Category
import com.novaplay.iptv.data.Episode
import com.novaplay.iptv.data.PlayItem
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo
import com.novaplay.iptv.data.Series
import com.novaplay.iptv.play
import kotlinx.coroutines.launch

private data class Poster(val key: String, val title: String, val image: String?, val rating: String, val cat: String, val onClick: () -> Unit)

/** Films ou séries : catégories à gauche, grille d'affiches à droite. */
@Composable
fun VodScreen(series: Boolean, nav: Nav) {
    val ctx = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        loading = true; error = null
        runCatching { if (series) Repo.loadSeries() else Repo.loadMovies() }
            .onFailure { error = it.message ?: "Erreur de chargement" }
        loading = false
    }
    if (loading) { Loading(if (series) "Chargement des séries…" else "Chargement des films…"); return }
    error?.let { ErrorBox(it) { attempt++ }; return }

    val special: List<Category> = remember {
        listOf(Category("__all", "Tout"), Category("__fav1", "Favoris 1"), Category("__fav2", "Favoris 2")) +
            (if (series) emptyList() else listOf(Category("__resume", "Continuer à regarder")))
    }
    val cats: List<Category> = remember { special + (if (series) Repo.seriesCats else Repo.movieCats) }
    val startIndex = if (cats.size > special.size) special.size else 0
    var cat by remember { mutableStateOf(cats.getOrNull(startIndex)?.id ?: "__all") }
    var favTick by remember { mutableIntStateOf(0) }
    val posters: List<Poster> = remember(cat, favTick) {
        if (series) {
            val list = when (cat) {
                "__all" -> Repo.series
                "__fav1" -> { val f = Prefs.favorites(1); Repo.series.filter { f.contains("series:${it.id}") } }
                "__fav2" -> { val f = Prefs.favorites(2); Repo.series.filter { f.contains("series:${it.id}") } }
                else -> Repo.series.filter { it.categoryId == cat }
            }
            list.map { s -> Poster("s:${s.id}", s.name, s.cover, s.rating, s.categoryId) { nav.go(Screen.SeriesDetail(s)) } }
        } else {
            val list = when (cat) {
                "__all" -> Repo.movies
                "__fav1" -> { val f = Prefs.favorites(1); Repo.movies.filter { f.contains(it.key) } }
                "__fav2" -> { val f = Prefs.favorites(2); Repo.movies.filter { f.contains(it.key) } }
                "__resume" -> Repo.movies.filter { Prefs.position(it.key) > 0 }
                else -> Repo.movies.filter { it.categoryId == cat }
            }
            list.map { m ->
                Poster(m.key, m.name, m.poster, m.rating, m.categoryId) {
                    ctx.play(listOf(m.toPlayItem()), 0)
                }
            }
        }
    }
    var focused by remember { mutableStateOf<Poster?>(null) }
    val firstCat = remember { FocusRequester() }
    val firstPoster = remember { FocusRequester() }
    val grid = remember(cat) { androidx.compose.foundation.lazy.grid.LazyGridState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(Unit) { runCatching { firstCat.requestFocus() } }

    Row(Modifier.fillMaxSize().background(Pal.bg)) {
        Column(Modifier.width(260.dp).fillMaxHeight().background(Pal.side)) {
            Text(
                if (series) "Séries" else "Films", color = Pal.text, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 12.dp)
            )
            Pivot(0.3f) {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(cats, key = { i, c -> "$i-${c.id}" }) { i, c ->
                    val sel = c.id == cat
                    FocusBox(
                        onClick = {
                            scope.launch {
                                runCatching { grid.scrollToItem(0) }
                                kotlinx.coroutines.delay(60)
                                runCatching { firstPoster.requestFocus() }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                            .then(if (i == startIndex) Modifier.focusRequester(firstCat) else Modifier),
                        shape = RoundedCornerShape(10.dp),
                        bg = if (sel) Pal.cardHi else Color.Transparent,
                        focusedBg = Pal.accent, focusedBorder = Pal.accent, scale = 1.02f, glow = false,
                        onFocus = { if (cat != c.id) { cat = c.id; favTick++ } }
                    ) { f ->
                        Text(
                            c.name, color = if (f || sel) Color.White else Pal.soft,
                            fontSize = 16.sp, fontWeight = if (f || sel) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 12.dp)
                        )
                    }
                }
            }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.padding(start = 28.dp, end = 32.dp, top = 26.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        focused?.title ?: "", color = Pal.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    val r = focused?.rating.orEmpty()
                    Text(
                        if (r.isNotBlank() && r != "0") "★ $r" else "${posters.size} titres",
                        color = Pal.gold, fontSize = 14.sp
                    )
                }
                Clock(24.sp)
            }
            if (posters.isEmpty()) {
                Text(if (cat == "__fav1" || cat == "__fav2") "Aucun favori ici. Ajoute-les depuis le lecteur (films) ou la fiche de la série (boutons Fav 1 / Fav 2)." else "Rien à afficher ici.", color = Pal.muted, fontSize = 15.sp, modifier = Modifier.padding(28.dp))
            }
            Pivot(0.3f) {
            LazyVerticalGrid(
                state = grid,
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 12.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                itemsIndexed(posters, key = { i, p -> "$i-${p.key}" }) { i, p ->
                    Box(if (i == 0) Modifier.focusRequester(firstPoster) else Modifier) {
                        PosterCard(p.title, p.image, onFocus = { focused = p }, onClick = p.onClick)
                    }
                }
            }
            }
        }
    }
}

/** Fiche série : saisons + épisodes. */
@Composable
fun SeriesScreen(s: Series) {
    val ctx = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var seasons by remember { mutableStateOf<Map<Int, List<Episode>>>(emptyMap()) }
    LaunchedEffect(attempt) {
        loading = true; error = null
        runCatching { seasons = Repo.seriesInfo(s) }.onFailure { error = it.message ?: "Erreur de chargement" }
        loading = false
    }
    if (loading) { Loading("Chargement des épisodes…"); return }
    error?.let { ErrorBox(it) { attempt++ }; return }

    val keys = seasons.keys.toList()
    var season by remember { mutableStateOf(keys.firstOrNull() ?: 1) }
    val eps = seasons[season].orEmpty()
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Pal.bg)) {
        if (!s.cover.isNullOrBlank()) {
            AsyncImage(s.cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.18f)
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Pal.bg, Pal.bg.copy(alpha = 0.7f)))))
        Column(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 36.dp)) {
            Text(s.name, color = Pal.text, fontSize = 34.sp, fontWeight = FontWeight.Bold, maxLines = 2)
            if (s.plot.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(s.plot, color = Pal.soft, fontSize = 15.sp, lineHeight = 22.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(0.65f))
            }
            Spacer(Modifier.height(16.dp))
            var fav1 by remember { mutableStateOf(Prefs.isFavorite("series:${s.id}", 1)) }
            var fav2 by remember { mutableStateOf(Prefs.isFavorite("series:${s.id}", 2)) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(if (fav1) "Favoris 1 ✓" else "Favoris 1", { fav1 = Prefs.toggleFavorite("series:${s.id}", 1) }, selected = fav1, icon = Ico.heart)
                PillButton(if (fav2) "Favoris 2 ✓" else "Favoris 2", { fav2 = Prefs.toggleFavorite("series:${s.id}", 2) }, selected = fav2, icon = Ico.heart)
            }
            Spacer(Modifier.height(18.dp))
            if (keys.isEmpty()) Text("Aucun épisode disponible.", color = Pal.muted, fontSize = 15.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(keys) { i, k ->
                    PillButton(
                        "Saison $k", { season = k },
                        modifier = if (i == 0) Modifier.focusRequester(firstFocus) else Modifier,
                        selected = k == season
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                itemsIndexed(eps, key = { i, e -> "$i-${e.id}" }) { i, e ->
                    FocusBox(
                        onClick = {
                            ctx.play(eps.map {
                                PlayItem(it.title.ifBlank { "Épisode ${it.num}" }, "${s.name} · S${it.season} É${it.num}", it.url, it.image ?: s.cover, live = false, resumeKey = "ep:${it.id}")
                            }, i)
                        },
                        modifier = Modifier.fillMaxWidth(0.75f).height(64.dp),
                        shape = RoundedCornerShape(12.dp), scale = 1.01f
                    ) { f ->
                        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("É${e.num}", color = if (f) Pal.bg else Pal.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
                            Text(
                                e.title.ifBlank { "Épisode ${e.num}" }, color = if (f) Pal.bg else Pal.text, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                            )
                            if (Prefs.position("ep:${e.id}") > 0) Text("Reprendre", color = if (f) Pal.bg else Pal.gold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
