package com.novaplay.iptv.ui

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.novaplay.iptv.data.Channel
import com.novaplay.iptv.data.EpgItem
import com.novaplay.iptv.data.PlayItem
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo
import com.novaplay.iptv.play
import com.novaplay.iptv.player.PlayerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Group(val id: String, val name: String)

private const val G_FAV = "__fav"
private const val G_FAV2 = "__fav2"
private const val G_RECENT = "__recent"
private const val G_ALL = "__all"

fun Channel.toPlayItem(groupName: String) = PlayItem(
    title = name, subtitle = groupName, url = url, logo = logo, live = true,
    num = num, streamId = streamId, favKey = key
)

private val hm = SimpleDateFormat("HH:mm", Locale.FRANCE)
fun hhmm(t: Long): String = hm.format(Date(t))

/** TV en direct : groupes | chaînes | aperçu vidéo + programme. */
@Composable
fun LiveScreen(favoritesFirst: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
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

    var refresh by remember { mutableIntStateOf(0) }
    val groups = remember {
        listOf(Group(G_FAV, "Favoris 1"), Group(G_FAV2, "Favoris 2"), Group(G_RECENT, "Récents"), Group(G_ALL, "Toutes les chaînes")) +
            Repo.liveCats.map { Group(it.id, it.name) }
    }
    val counts = remember(refresh) {
        val byCat = Repo.channels.groupingBy { it.categoryId }.eachCount()
        groups.associate { g ->
            g.id to when (g.id) {
                G_FAV -> Prefs.favorites(1).count { it.startsWith("live:") }
                G_FAV2 -> Prefs.favorites(2).count { it.startsWith("live:") }
                G_RECENT -> Prefs.recents().size
                G_ALL -> Repo.channels.size
                else -> byCat[g.id] ?: 0
            }
        }
    }
    val startGroup = if (favoritesFirst) G_FAV else (groups.getOrNull(4)?.id ?: G_ALL)
    var group by remember { mutableStateOf(startGroup) }
    val groupName = groups.firstOrNull { it.id == group }?.name ?: ""
    val channels = remember(group, refresh) {
        when (group) {
            G_FAV -> { val f = Prefs.favorites(1); Repo.channels.filter { f.contains(it.key) } }
            G_FAV2 -> { val f = Prefs.favorites(2); Repo.channels.filter { f.contains(it.key) } }
            G_RECENT -> { val byKey = Repo.channels.associateBy { it.key }; Prefs.recents().mapNotNull { byKey[it] } }
            G_ALL -> Repo.channels
            else -> Repo.channels.filter { it.categoryId == group }
        }
    }
    val favs = remember(refresh) { Prefs.favorites(1) + Prefs.favorites(2) }
    var focused by remember { mutableStateOf<Channel?>(null) }
    var epg by remember { mutableStateOf<List<EpgItem>>(emptyList()) }
    var epgLoading by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        epg = emptyList()
        val c = focused ?: return@LaunchedEffect
        epgLoading = true
        delay(250)
        epg = Repo.shortEpg(c.streamId)
        epgLoading = false
    }
    val groupFocus = remember { FocusRequester() }
    val channelFocus = remember { FocusRequester() }
    val channelList = remember(group) { LazyListState() }
    LaunchedEffect(Unit) { delay(80); runCatching { groupFocus.requestFocus() } }

    Row(Modifier.fillMaxSize().background(Pal.bg)) {
        // ---------------- Groupes (bouquets) ----------------
        Column(Modifier.width(310.dp).fillMaxHeight().background(Pal.side)) {
            Box(Modifier.padding(start = 20.dp, top = 22.dp, bottom = 10.dp)) { BrandLogo(36.dp) }
            Pivot(0.3f) {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(groups, key = { i, g -> "$i-${g.id}" }) { _, g ->
                        val sel = g.id == group
                        FocusBox(
                            onClick = {
                                // OK sur un bouquet : on passe directement à ses chaînes.
                                scope.launch {
                                    runCatching { channelList.scrollToItem(0) }
                                    delay(60)
                                    runCatching { channelFocus.requestFocus() }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                                .then(if (g.id == startGroup) Modifier.focusRequester(groupFocus) else Modifier),
                            shape = RoundedCornerShape(12.dp),
                            bg = if (sel) Pal.cardHi else Color.Transparent,
                            focusedBg = Pal.accent, focusedBorder = Pal.accent,
                            scale = 1.02f, glow = false,
                            onFocus = { if (group != g.id) { group = g.id; refresh++ } }
                        ) { f ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (sel && !f) {
                                    Box(Modifier.width(4.dp).height(22.dp).clip(RoundedCornerShape(2.dp)).background(Pal.accent))
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(
                                    g.name, Modifier.weight(1f),
                                    color = if (f || sel) Color.White else Pal.soft,
                                    fontSize = 16.sp, fontWeight = if (sel || f) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("${counts[g.id] ?: 0}", color = if (f) Color.White else Pal.muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // ---------------- Chaînes ----------------
        Column(Modifier.width(430.dp).fillMaxHeight().background(Pal.bg2)) {
            Text(
                groupName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 22.dp, top = 26.dp, bottom = 12.dp, end = 16.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (channels.isEmpty()) {
                Text(
                    if (group == G_FAV || group == G_FAV2) "Aucun favori ici. Dans le lecteur, ouvre les commandes et choisis « Favoris 1 » ou « Favoris 2 »."
                    else "Aucune chaîne dans ce bouquet.",
                    color = Pal.muted, fontSize = 15.sp, modifier = Modifier.padding(22.dp)
                )
            }
            Pivot(0.35f) {
                LazyColumn(
                    state = channelList,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(channels, key = { i, c -> "$i-${c.key}" }) { i, c ->
                        FocusBox(
                            onClick = { ctx.play(channels.map { it.toPlayItem(groupName) }, i) },
                            modifier = Modifier.fillMaxWidth().height(62.dp)
                                .then(if (i == 0) Modifier.focusRequester(channelFocus) else Modifier),
                            shape = RoundedCornerShape(12.dp),
                            bg = Color.Transparent, focusedBg = Pal.cardHi, focusedBorder = Pal.accent,
                            scale = 1.02f, glow = false,
                            onFocus = { focused = c }
                        ) { f ->
                            Row(
                                Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${c.num}", color = if (f) Pal.accent else Pal.muted, fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold, modifier = Modifier.width(48.dp))
                                ChannelLogo(c.logo, c.name, 42.dp, Pal.card)
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    c.name, color = Color.White, fontSize = 16.sp,
                                    fontWeight = if (f) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                                )
                                if (favs.contains(c.key)) Icon(Ico.heart, null, tint = Pal.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // ---------------- Aperçu + programme ----------------
        Column(Modifier.weight(1f).fillMaxHeight().padding(28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Clock(24.sp)
            }
            Spacer(Modifier.height(14.dp))
            val c = focused
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)).background(Color.Black)
            ) {
                if (Prefs.livePreview) LivePreview(c)
                else if (c != null) Box(Modifier.align(Alignment.Center)) { ChannelLogo(c.logo, c.name, 90.dp) }
            }
            Spacer(Modifier.height(18.dp))
            if (c == null) {
                Text("Choisis une chaîne", color = Pal.muted, fontSize = 16.sp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChannelLogo(c.logo, c.name, 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${c.num} · $groupName", color = Pal.muted, fontSize = 13.sp, maxLines = 1)
                        Text(c.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(16.dp))
                val now = epg.firstOrNull { it.start <= System.currentTimeMillis() } ?: epg.firstOrNull()
                if (now == null) {
                    Text(
                        if (epgLoading) "Chargement du programme…" else "Pas de guide des programmes pour cette chaîne.",
                        color = Pal.muted, fontSize = 14.sp
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiveBadge()
                        Spacer(Modifier.width(10.dp))
                        Text("${hhmm(now.start)} – ${hhmm(now.end)}", color = Pal.soft, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(now.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    EpgProgress(now)
                    if (now.desc.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(now.desc, color = Pal.soft, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("À SUIVRE", color = Pal.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    epg.filter { it !== now }.take(4).forEach {
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(hhmm(it.start), color = Pal.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(58.dp))
                            Text(it.title, color = Pal.soft, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/** Petite fenêtre vidéo : lance la chaîne sélectionnée après une courte pause. */
@OptIn(UnstableApi::class)
@Composable
private fun LivePreview(c: Channel?) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val exo = remember { PlayerFactory.build(ctx, preview = true) }
    DisposableEffect(exo) {
        com.novaplay.iptv.player.PreviewHolder.player = exo
        onDispose { if (com.novaplay.iptv.player.PreviewHolder.player === exo) com.novaplay.iptv.player.PreviewHolder.player = null }
    }
    var showVideo by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) showVideo = true
            }
        }
        exo.addListener(l)
        val obs = LifecycleEventObserver { _, e ->
            // On coupe l'aperçu quand on ouvre le lecteur plein écran, on le relance au retour.
            if (e == Lifecycle.Event.ON_PAUSE) { exo.stop(); showVideo = false }
            if (e == Lifecycle.Event.ON_RESUME && exo.currentMediaItem != null) { exo.prepare(); exo.play() }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            exo.removeListener(l)
            exo.release()
        }
    }
    LaunchedEffect(c) {
        showVideo = false
        exo.stop()
        if (c == null) return@LaunchedEffect
        delay(700) // on attend que la sélection se pose avant de lancer la vidéo
        exo.setMediaItem(PlayerFactory.item(c.url))
        exo.prepare()
        exo.play()
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    useController = false
                    isFocusable = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    player = exo
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        AnimatedVisibility(!showVideo, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Pal.card), contentAlignment = Alignment.Center) {
                if (c != null) ChannelLogo(c.logo, c.name, 90.dp, Color.Transparent)
            }
        }
        if (buffering) {
            CircularProgressIndicator(
                color = Color.White, strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp).align(Alignment.Center)
            )
        }
        if (showVideo) {
            Box(Modifier.align(Alignment.TopStart).padding(12.dp)) { LiveBadge() }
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
    Box(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF2A303D))) {
        Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(Pal.accentBrush))
    }
}
