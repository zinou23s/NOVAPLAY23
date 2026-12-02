package com.novaplay.iptv.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import com.novaplay.iptv.ui.ChannelLogo
import com.novaplay.iptv.ui.Clock
import com.novaplay.iptv.ui.EpgProgress
import com.novaplay.iptv.ui.FocusBox
import com.novaplay.iptv.ui.LiveBadge
import com.novaplay.iptv.ui.Pal
import com.novaplay.iptv.ui.hhmm
import kotlinx.coroutines.delay

private fun fmtTime(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

@Composable
fun PlayerOverlay(ui: PlayerUi, act: PlayerActivity) {
    val items = act.items()
    val item = items.getOrNull(ui.index) ?: return

    Box(Modifier.fillMaxSize()) {
        // ---- Bandeau d'infos (haut + bas) ----
        AnimatedVisibility(ui.infoVisible && ui.panel == Panel.NONE, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxWidth().height(170.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)))
                )
                Box(
                    Modifier.fillMaxWidth().height(280.dp).align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))))
                )
                // Haut
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 44.dp, vertical = 30.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (item.live) ChannelLogo(item.logo, item.title, 56.dp, Color.White.copy(alpha = 0.12f))
                    if (item.live) Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (item.live) "${item.num} · ${item.subtitle}" else item.subtitle,
                            color = Color(0xFFC5CCDA), fontSize = 14.sp, maxLines = 1
                        )
                        Text(
                            item.title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (ui.isFav) Text("♥  ", color = Pal.live, fontSize = 18.sp)
                    if (ui.videoInfo.isNotBlank()) Chip(ui.videoInfo)
                    Spacer(Modifier.width(16.dp))
                    Clock(26.sp)
                }
                // Bas
                Column(
                    Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(horizontal = 44.dp, vertical = 34.dp)
                ) {
                    if (item.live) LiveBottom(ui) else VodBottom(ui)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (item.live) "▲▼ zapper   ◀ chaîne précédente   OK liste des chaînes   ▶ menu   0-9 numéro"
                        else "OK pause   ◀▶ reculer / avancer   ▼ menu",
                        color = Color(0xFF8A94A8), fontSize = 13.sp
                    )
                }
            }
        }

        // ---- Chargement ----
        if (ui.buffering && ui.message == null) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(52.dp).align(Alignment.Center))
        }

        // ---- Message (reconnexion, erreur) ----
        ui.message?.let {
            Box(
                Modifier.align(Alignment.Center).clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.8f)).padding(horizontal = 26.dp, vertical = 16.dp)
            ) { Text(it, color = Color.White, fontSize = 17.sp) }
        }

        // ---- Saisie du numéro de chaîne ----
        if (ui.digits.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(40.dp).clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.8f)).padding(horizontal = 26.dp, vertical = 12.dp)
            ) { Text(ui.digits, color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold) }
        }

        // ---- Liste des chaînes (OK) ----
        AnimatedVisibility(
            ui.panel == Panel.CHANNELS,
            enter = slideInHorizontally { -it } + fadeIn(), exit = slideOutHorizontally { -it } + fadeOut()
        ) {
            ChannelPanel(ui, act)
        }

        // ---- Menu du lecteur ----
        AnimatedVisibility(
            ui.panel == Panel.SETTINGS,
            enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            SettingsPanel(ui, act)
        }
    }
}

@Composable
private fun Chip(t: String) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) { Text(t, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun LiveBottom(ui: PlayerUi) {
    val now = ui.epg.firstOrNull { it.start <= System.currentTimeMillis() }
    val next = ui.epg.firstOrNull { it !== now && it.start >= (now?.end ?: 0L) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        LiveBadge()
        Spacer(Modifier.width(12.dp))
        Text(
            now?.title ?: "Programme inconnu", color = Color.White, fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (now != null) Text("${hhmm(now.start)} – ${hhmm(now.end)}", color = Color(0xFFC5CCDA), fontSize = 14.sp)
    }
    if (now != null) {
        Spacer(Modifier.height(10.dp))
        EpgProgress(now)
    }
    if (next != null) {
        Spacer(Modifier.height(10.dp))
        Text("Ensuite · ${hhmm(next.start)}  ${next.title}", color = Color(0xFFC5CCDA), fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun VodBottom(ui: PlayerUi) {
    val d = ui.duration
    val p = if (d > 0) (ui.position.toFloat() / d).coerceIn(0f, 1f) else 0f
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (ui.playing) "❚❚" else "▶", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(14.dp))
        Text(fmtTime(ui.position), color = Color.White, fontSize = 14.sp)
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.22f))) {
            Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(Pal.accent))
        }
        Spacer(Modifier.width(14.dp))
        Text(if (d > 0) "-" + fmtTime(d - ui.position) else "--:--", color = Color(0xFFC5CCDA), fontSize = 14.sp)
    }
}

@Composable
private fun ChannelPanel(ui: PlayerUi, act: PlayerActivity) {
    val items = act.items()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (ui.index - 3).coerceAtLeast(0))
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { fr.requestFocus() } }
    Column(
        Modifier.width(440.dp).fillMaxHeight().background(Color(0xF20C1017))
    ) {
        Text(
            items.getOrNull(ui.index)?.subtitle ?: "Chaînes", color = Pal.text, fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 24.dp, top = 26.dp, bottom = 10.dp),
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        LazyColumn(state = state, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(items, key = { i, _ -> i }) { i, ch ->
                val cur = i == ui.index
                FocusBox(
                    onClick = { act.openChannel(i) },
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                        .then(if (cur) Modifier.focusRequester(fr) else Modifier),
                    shape = RoundedCornerShape(10.dp),
                    bg = if (cur) Pal.now else Color.Transparent,
                    borderColor = if (cur) Pal.accent else Color.Transparent, scale = 1f
                ) { f ->
                    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${ch.num}", color = if (f) Pal.bg else Pal.muted, fontSize = 13.sp, modifier = Modifier.width(44.dp))
                        ChannelLogo(ch.logo, ch.title, 36.dp, if (f) Color(0xFFE8ECF3) else Pal.cardHi)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            ch.title, color = if (f) Pal.bg else Pal.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(ui: PlayerUi, act: PlayerActivity) {
    val item = act.items().getOrNull(ui.index) ?: return
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { fr.requestFocus() } }
    // Relire les pistes à chaque changement.
    @Suppress("UNUSED_VARIABLE") val v = ui.tracksVersion
    val audio = act.tracks(C.TRACK_TYPE_AUDIO)
    val subs = act.tracks(C.TRACK_TYPE_TEXT)
    val subsOff = act.subtitlesOff() || subs.none { it.selected }
    var firstUsed = false
    fun firstMod(): Modifier = if (!firstUsed) { firstUsed = true; Modifier.focusRequester(fr) } else Modifier

    Column(
        Modifier.width(560.dp).fillMaxHeight().background(Color(0xF70C1017))
            .padding(horizontal = 28.dp, vertical = 26.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Réglages du lecteur", color = Pal.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        if (ui.videoInfo.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(ui.videoInfo, color = Pal.muted, fontSize = 13.sp)
        }

        if (item.live && item.favKey != null) {
            Section("FAVORIS")
            Option(if (ui.isFav) "♥  Retirer des favoris" else "♡  Ajouter aux favoris", ui.isFav, firstMod()) { act.toggleFavorite() }
        }

        Section("PISTE AUDIO")
        if (audio.isEmpty()) Text("Une seule piste", color = Pal.muted, fontSize = 14.sp)
        audio.forEach { t -> Option(t.label, t.selected, firstMod()) { act.selectTrack(t) } }

        Section("SOUS-TITRES")
        Option("Désactivés", subsOff, firstMod()) { act.disableSubtitles() }
        subs.forEach { t -> Option(t.label, t.selected && !subsOff, firstMod()) { act.selectTrack(t) } }

        Section("FORMAT D'IMAGE")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Ajuster", "Remplir", "Zoom").forEachIndexed { i, n ->
                Option(n, ui.aspect == i, Modifier.weight(1f)) { act.setAspect(i) }
            }
        }

        if (!item.live) {
            Section("VITESSE")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                    Option(if (s == 1f) "1×" else "$s×".replace('.', ','), ui.speed == s, Modifier.weight(1f)) { act.setSpeed(s) }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Retour : fermer le menu", color = Pal.muted, fontSize = 13.sp)
    }
}

@Composable
private fun Section(t: String) {
    Spacer(Modifier.height(20.dp))
    Text(t, color = Pal.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Option(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusBox(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(bottom = 6.dp).height(46.dp),
        shape = RoundedCornerShape(10.dp),
        bg = if (selected) Pal.now else Pal.card,
        borderColor = if (selected) Pal.accent else Pal.border,
        scale = 1f
    ) { f ->
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(10.dp).clip(RoundedCornerShape(50))
                    .background(if (selected) (if (f) Pal.bg else Pal.accent) else Color.Transparent)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                label, color = if (f) Pal.bg else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}
