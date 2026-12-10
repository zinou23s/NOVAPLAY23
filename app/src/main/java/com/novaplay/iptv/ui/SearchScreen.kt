package com.novaplay.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaplay.iptv.Nav
import com.novaplay.iptv.Screen
import com.novaplay.iptv.data.Account
import com.novaplay.iptv.data.Channel
import com.novaplay.iptv.data.Movie
import com.novaplay.iptv.data.Repo
import com.novaplay.iptv.data.Series
import com.novaplay.iptv.play
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.Normalizer

/** Minuscules sans accents : « Télé » et « tele » donnent le même résultat. */
private fun norm(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

private data class Results(
    val channels: List<Channel> = emptyList(),
    val movies: List<Movie> = emptyList(),
    val series: List<Series> = emptyList()
) {
    val empty get() = channels.isEmpty() && movies.isEmpty() && series.isEmpty()
}

/** Recherche globale : chaînes, films et séries en même temps. */
@Composable
fun SearchScreen(nav: Nav) {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val isM3u = Repo.account?.type == Account.M3U
    var loaded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(Results()) }
    var searching by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { Repo.loadLive() }
        runCatching { Repo.loadMovies() }
        if (!isM3u) runCatching { Repo.loadSeries() }
        loaded = true
    }
    LaunchedEffect(Unit) { delay(150); runCatching { field.requestFocus() } }

    LaunchedEffect(query, loaded) {
        val q = norm(query.trim())
        if (q.length < 2 || !loaded) { results = Results(); return@LaunchedEffect }
        delay(300) // on attend que tu finisses de taper
        searching = true
        results = withContext(Dispatchers.Default) {
            Results(
                channels = Repo.channels.filter { norm(it.name).contains(q) }.take(80),
                movies = Repo.movies.filter { norm(it.name).contains(q) }.take(80),
                series = Repo.series.filter { norm(it.name).contains(q) }.take(80)
            )
        }
        searching = false
    }

    Column(Modifier.fillMaxSize().background(Pal.bg).padding(top = 36.dp)) {
        Row(Modifier.padding(horizontal = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Ico.search, null, tint = Pal.accent, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(14.dp))
            Text("Rechercher", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Nom d'une chaîne, d'un film ou d'une série…", color = Pal.muted) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.moveFocus(FocusDirection.Down) }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Pal.accent, unfocusedBorderColor = Pal.border,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                cursorColor = Pal.accent, focusedContainerColor = Pal.card, unfocusedContainerColor = Pal.card
            ),
            shape = RoundedCornerShape(16.dp),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 20.sp, fontFamily = Outfit),
            modifier = Modifier.padding(horizontal = 40.dp).fillMaxWidth(0.75f).focusRequester(field)
        )
        Spacer(Modifier.height(10.dp))
        Box(Modifier.padding(horizontal = 40.dp).height(24.dp)) {
            when {
                !loaded -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = Pal.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Chargement des listes…", color = Pal.muted, fontSize = 14.sp)
                }
                searching -> Text("Recherche…", color = Pal.muted, fontSize = 14.sp)
                query.trim().length >= 2 && results.empty -> Text("Aucun résultat pour « ${query.trim()} ».", color = Pal.muted, fontSize = 14.sp)
                query.trim().length >= 2 -> Text(
                    "${results.channels.size} chaîne(s) · ${results.movies.size} film(s) · ${results.series.size} série(s)   —   ▼ pour parcourir",
                    color = Pal.muted, fontSize = 14.sp
                )
                else -> Text("Tape au moins 2 lettres.", color = Pal.muted, fontSize = 14.sp)
            }
        }

        Pivot(0.3f) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (results.channels.isNotEmpty()) item {
                    ContentRow("Chaînes") {
                        itemsIndexed(results.channels, key = { i, c -> "$i-${c.key}" }) { i, c ->
                            ChannelCard(c) { ctx.play(results.channels.map { it.toPlayItem("Recherche") }, i) }
                        }
                    }
                }
                if (results.movies.isNotEmpty()) item {
                    ContentRow("Films") {
                        itemsIndexed(results.movies, key = { i, m -> "$i-${m.key}" }) { _, m ->
                            PosterCard(m.name, m.poster) { ctx.play(listOf(m.toPlayItem()), 0) }
                        }
                    }
                }
                if (results.series.isNotEmpty()) item {
                    ContentRow("Séries") {
                        itemsIndexed(results.series, key = { i, s -> "$i-${s.id}" }) { _, s ->
                            PosterCard(s.name, s.cover) { nav.go(Screen.SeriesDetail(s)) }
                        }
                    }
                }
            }
        }
    }
}
