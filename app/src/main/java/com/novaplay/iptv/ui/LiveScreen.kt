package com.novaplay.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaplay.iptv.data.Channel
import com.novaplay.iptv.data.EpgItem
import com.novaplay.iptv.data.PlayItem
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo
import com.novaplay.iptv.play
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Group(val id: String, val name: String)

private const val G_FAV = "__fav"
private const val G_RECENT = "__recent"
private const val G_ALL = "__all"

fun Channel.toPlayItem(groupName: String) = PlayItem(
    title = name, subtitle = groupName, url = url, logo = logo, live = true,
    num = num, streamId = streamId, favKey = key
)

private val hm = SimpleDateFormat("HH:mm", Locale.FRANCE)
fun hhmm(t: Long): String = hm.format(Date(t))

/** TV en direct façon TiviMate : groupes | chaînes | infos programme. */
@Composable
fun LiveScreen(favoritesFirst: Boolean) {
    val ctx = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        loading = true; error = null
        runCatching { Repo.loadLive() }.onFailure { error = it.message ?: "Erreur de chargement" }
        loading = false
    }
    if (loading) { Loading("Chargement des chaînes…"); return }
    error?.let { ErrorBox(it) { attempt++ }; return }

    // Le compteur force la relecture des favoris/récents quand on revient du lecteur.
    var refresh by remember { mutableIntStateOf(0) }
    val groups = remember {
        listOf(Group(G_FAV, "Favoris"), Group(G_RECENT, "Récents"), Group(G_ALL, "Toutes les chaînes")) +
            Repo.liveCats.map { Group(it.id, it.name) }
    }
    val counts = remember(refresh) {
        val byCat = Repo.channels.groupingBy { it.categoryId }.eachCount()
        groups.associate { g ->
            g.id to when (g.id) {
                G_FAV -> Prefs.favorites().count { it.startsWith("live:") }
                G_RECENT -> Prefs.recents().size
                G_ALL -> Repo.channels.size
                else -> byCat[g.id] ?: 0
            }
        }
    }
    val startGroup = if (favoritesFirst) G_FAV else (groups.getOrNull(3)?.id ?: G_ALL)
    var group by remember { mutableStateOf(startGroup) }
    val groupName = groups.firstOrNull { it.id == group }?.name ?: ""
    val channels = remember(group, refresh) {
        when (group) {
            G_FAV -> { val f = Prefs.favorites(); Repo.channels.filter { f.contains(it.key) } }
            G_RECENT -> { val byKey = Repo.channels.associateBy { it.key }; Prefs.recents().mapNotNull { byKey[it] } }
            G_ALL -> Repo.channels
            else -> Repo.channels.filter { it.categoryId == group }
        }
    }
    var focused by remember { mutableStateOf<Channel?>(null) }
    var epg by remember { mutableStateOf<List<EpgItem>>(emptyList()) }
    LaunchedEffect(focused) {
        epg = emptyList()
        val c = focused ?: return@LaunchedEffect
        delay(350) // évite de charger le guide à chaque chaîne survolée
        epg = Repo.shortEpg(c.streamId)
    }
    val groupFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { groupFocus.requestFocus() } }

    Row(Modifier.fillMaxSize().background(Pal.bg)) {
        // ---- Groupes ----
        Column(Modifier.width(250.dp).fillMaxHeight().background(Pal.side)) {
            Box(Modifier.padding(start = 20.dp, top = 24.dp, bottom = 12.dp)) { BrandLogo() }
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(groups, key = { i, g -> "$i-${g.id}" }) { _, g ->
                    val sel = g.id == group
                    FocusBox(
                        onClick = { },
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                            .then(if (g.id == startGroup) Modifier.focusRequester(groupFocus) else Modifier),
                        shape = RoundedCornerShape(10.dp),
                        bg = if (sel) Pal.cardHi else Color.Transparent,
                        borderColor = Color.Transparent,
                        scale = 1f,
                        onFocus = { group = g.id; refresh++ }
                    ) { f ->
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                g.name, Modifier.weight(1f),
                                color = if (f) Pal.bg else if (sel) Color.White else Pal.soft,
                                fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text("${counts[g.id] ?: 0}", color = if (f) Pal.bg else Pal.muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // ---- Chaînes ----
        Column(Modifier.width(400.dp).fillMaxHeight()) {
            Text(
                groupName, color = Pal.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 20.dp, top = 28.dp, bottom = 12.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (channels.isEmpty()) {
                Text(
                    if (group == G_FAV) "Aucun favori. Dans le lecteur, ouvre le menu et choisis « Ajouter aux favoris »."
                    else "Aucune chaîne dans ce groupe.",
                    color = Pal.muted, fontSize = 15.sp, modifier = Modifier.padding(20.dp)
                )
            }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(channels, key = { i, c -> "$i-${c.key}" }) { i, c ->
                    FocusBox(
                        onClick = { ctx.play(channels.map { it.toPlayItem(groupName) }, i) },
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        shape = RoundedCornerShape(10.dp),
                        bg = Color.Transparent, borderColor = Color.Transparent, scale = 1f,
                        onFocus = { focused = c }
                    ) { f ->
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${c.num}", color = if (f) Pal.bg else Pal.muted, fontSize = 13.sp, modifier = Modifier.width(44.dp))
                            ChannelLogo(c.logo, c.name, 38.dp, if (f) Color(0xFFE8ECF3) else Pal.cardHi)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                c.name, color = if (f) Pal.bg else Pal.text, fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (Prefs.isFavorite(c.key)) Text("♥", color = if (f) Pal.live else Pal.live, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        // ---- Infos programme ----
        Column(
            Modifier.weight(1f).fillMaxHeight().background(Pal.side).padding(32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Clock(26.sp)
            }
            Spacer(Modifier.height(24.dp))
            val c = focused
            if (c == null) {
                Text("Choisis une chaîne", color = Pal.muted, fontSize = 16.sp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChannelLogo(c.logo, c.name, 72.dp)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("${c.num} · $groupName", color = Pal.muted, fontSize = 13.sp, maxLines = 1)
                        Text(c.name, color = Pal.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                    }
                }
                Spacer(Modifier.height(28.dp))
                val now = epg.firstOrNull { it.start <= System.currentTimeMillis() } ?: epg.firstOrNull()
                if (now == null) {
                    Text("Pas de guide des programmes pour cette chaîne.", color = Pal.muted, fontSize = 15.sp)
                } else {
                    LiveBadge()
                    Spacer(Modifier.height(10.dp))
                    Text(now.title, color = Pal.text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                    Spacer(Modifier.height(6.dp))
                    Text("${hhmm(now.start)} – ${hhmm(now.end)}", color = Pal.soft, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    EpgProgress(now)
                    if (now.desc.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Text(now.desc, color = Pal.soft, fontSize = 14.sp, lineHeight = 21.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(22.dp))
                    epg.filter { it !== now }.take(3).forEach {
                        Row(Modifier.padding(vertical = 5.dp)) {
                            Text(hhmm(it.start), color = Pal.muted, fontSize = 14.sp, modifier = Modifier.width(60.dp))
                            Text(it.title, color = Pal.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("OK : regarder", color = Pal.muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun LiveBadge() {
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(Pal.live).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(6.dp).height(6.dp).clip(RoundedCornerShape(50)).background(Color.White))
        Spacer(Modifier.width(6.dp))
        Text("EN DIRECT", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EpgProgress(e: EpgItem, modifier: Modifier = Modifier.fillMaxWidth()) {
    val total = (e.end - e.start).coerceAtLeast(1)
    val p = ((System.currentTimeMillis() - e.start).toFloat() / total).coerceIn(0f, 1f)
    Box(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF2A3346))) {
        Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(Pal.accent))
    }
}
