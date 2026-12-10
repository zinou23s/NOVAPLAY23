package com.novaplay.iptv.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import com.novaplay.iptv.ui.ChannelLogo
import com.novaplay.iptv.ui.Clock
import com.novaplay.iptv.ui.EpgProgress
import com.novaplay.iptv.ui.FocusBox
import com.novaplay.iptv.ui.Ico
import com.novaplay.iptv.ui.LiveBadge
import com.novaplay.iptv.ui.Pal
import com.novaplay.iptv.ui.Pivot
import com.novaplay.iptv.ui.hhmm
import kotlinx.coroutines.delay

private fun fmtTime(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

@Composable
fun PlayerOverlay(ui: PlayerUi, act: PlayerActivity) {
    val item = act.items().getOrNull(ui.index) ?: return
    val playFocus = remember { FocusRequester() }
    val seekFocus = remember { FocusRequester() }
    LaunchedEffect(ui.focusTick) {
        if (!ui.controls) return@LaunchedEffect
        delay(40)
        runCatching {
            if (ui.focusTarget == FocusTarget.SEEK && !item.live) seekFocus.requestFocus() else playFocus.requestFocus()
        }
    }

    Box(Modifier.fillMaxSize()) {
        val show = (ui.info || ui.controls) && ui.panel == Panel.NONE

        // ---------- Haut ----------
        AnimatedVisibility(
            show, enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut() + slideOutVertically { -it / 3 },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent)))
                    .padding(horizontal = 44.dp, vertical = 28.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.live) {
                        ChannelLogo(item.logo, item.title, 58.dp, Color.White.copy(alpha = 0.1f))
                        Spacer(Modifier.width(16.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (item.live) "${item.num}  ·  ${item.subtitle}" else item.subtitle,
                            color = Pal.soft, fontSize = 14.sp, maxLines = 1
                        )
                        Text(
                            item.title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (ui.isFav1 || ui.isFav2) Icon(Ico.heart, null, tint = Pal.accent, modifier = Modifier.size(20.dp).padding(end = 4.dp))
                    if (ui.hdr.isNotBlank()) { Chip(ui.hdr, Pal.gold); Spacer(Modifier.width(8.dp)) }
                    if (ui.videoInfo.isNotBlank()) Chip(ui.videoInfo, Color.White)
                    Spacer(Modifier.width(18.dp))
                    Clock(26.sp)
                }
            }
        }

        // ---------- Bas ----------
        AnimatedVisibility(
            show, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f), Color.Black.copy(alpha = 0.95f))))
                    .padding(start = 44.dp, end = 44.dp, top = 60.dp, bottom = 30.dp)
            ) {
                if (item.live) LiveInfo(ui) else SeekBar(ui, act, seekFocus, interactive = ui.controls)
                if (ui.controls) {
                    Spacer(Modifier.height(18.dp))
                    if (item.live) LiveButtons(ui, act, playFocus) else VodButtons(ui, act, playFocus)
                } else {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (item.live) "▲▼ zapper    OK liste des chaînes    ◀ chaîne précédente    ▶ commandes"
                        else "OK pause    ◀▶ reculer / avancer    ▲▼ commandes",
                        color = Pal.muted, fontSize = 13.sp
                    )
                }
            }
        }

        // ---------- Chargement ----------
        if (ui.buffering && ui.message == null) {
            CircularProgressIndicator(
                color = Pal.accent, strokeWidth = 4.dp,
                modifier = Modifier.size(56.dp).align(Alignment.Center)
            )
        }

        // ---------- Message ----------
        ui.message?.let {
            Box(
                Modifier.align(Alignment.Center).padding(horizontal = 120.dp).clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.85f)).border(1.dp, Pal.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 28.dp, vertical = 18.dp)
            ) { Text(it, color = Color.White, fontSize = 17.sp, lineHeight = 24.sp) }
        }

        // ---------- Numéro tapé ----------
        if (ui.digits.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(40.dp).clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.85f)).padding(horizontal = 28.dp, vertical = 12.dp)
            ) { Text(ui.digits, color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold) }
        }

        // ---------- Liste des chaînes / épisodes (gauche) ----------
        AnimatedVisibility(
            ui.panel == Panel.CHANNELS || ui.panel == Panel.EPISODES,
            enter = slideInHorizontally { -it } + fadeIn(), exit = slideOutHorizontally { -it } + fadeOut()
        ) {
            QueuePanel(ui, act)
        }

        // ---------- Reprendre ou recommencer ----------
        AnimatedVisibility(
            ui.panel == Panel.RESUME, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            ResumeDialog(ui, act)
        }

        // ---------- Options (droite) ----------
        AnimatedVisibility(
            ui.panel == Panel.AUDIO || ui.panel == Panel.SUBS || ui.panel == Panel.SPEED || ui.panel == Panel.ASPECT,
            enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            OptionsPanel(ui, act)
        }
    }
}

@Composable
private fun Chip(t: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) { Text(t, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun LiveInfo(ui: PlayerUi) {
    val now = ui.epg.firstOrNull { it.start <= System.currentTimeMillis() }
    val next = ui.epg.firstOrNull { it !== now && it.start >= (now?.end ?: 0L) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        LiveBadge()
        Spacer(Modifier.width(12.dp))
        Text(
            now?.title ?: "Programme non disponible", color = Color.White, fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (now != null) Text("${hhmm(now.start)} – ${hhmm(now.end)}", color = Pal.soft, fontSize = 14.sp)
    }
    if (now != null) {
        Spacer(Modifier.height(10.dp))
        EpgProgress(now)
    }
    if (next != null) {
        Spacer(Modifier.height(8.dp))
        Text("Ensuite · ${hhmm(next.start)}  ${next.title}", color = Pal.soft, fontSize = 14.sp, maxLines = 1)
    }
}

/** Barre de progression : quand elle est sélectionnée, ◀ ▶ reculent / avancent. */
@Composable
private fun SeekBar(ui: PlayerUi, act: PlayerActivity, fr: FocusRequester, interactive: Boolean) {
    val d = ui.duration
    val p = if (d > 0) (ui.position.toFloat() / d).coerceIn(0f, 1f) else 0f
    val b = if (d > 0) (ui.buffered.toFloat() / d).coerceIn(0f, 1f) else 0f
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(fmtTime(ui.position), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(16.dp))
        Box(
            Modifier.weight(1f).height(26.dp)
                .then(
                    if (interactive) Modifier.focusRequester(fr)
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val rep = e.nativeKeyEvent.repeatCount
                            when (e.key) {
                                Key.DirectionLeft -> { act.seekBy(-act.seekStep(rep)); true }
                                Key.DirectionRight -> { act.seekBy(act.seekStep(rep)); true }
                                Key.DirectionCenter, Key.Enter -> { act.togglePlay(); true }
                                else -> false
                            }
                        }
                        .focusable(interactionSource = src)
                    else Modifier
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            val h = if (focused) 8.dp else 5.dp
            Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.18f)))
            Box(Modifier.fillMaxWidth(b).height(h).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.30f)))
            Box(Modifier.fillMaxWidth(p).height(h).clip(RoundedCornerShape(4.dp)).background(Pal.accentBrush))
            if (focused) {
                Box(Modifier.fillMaxWidth(p).height(22.dp), contentAlignment = Alignment.CenterEnd) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(50)).background(Color.White).border(3.dp, Pal.accent, RoundedCornerShape(50)))
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        Text(if (d > 0) "-" + fmtTime(d - ui.position) else "--:--", color = Pal.soft, fontSize = 15.sp)
    }
}

@Composable
private fun CtrlButton(
    icon: ImageVector,
    label: String? = null,
    big: Boolean = false,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    FocusBox(
        onClick = { if (enabled) onClick() },
        modifier = modifier.height(if (big) 64.dp else 52.dp)
            .then(if (label == null) Modifier.width(if (big) 64.dp else 52.dp) else Modifier),
        shape = RoundedCornerShape(50),
        bg = Color.White.copy(alpha = if (big) 0.16f else 0.10f),
        focusedBg = Pal.accent, focusedBorder = Pal.accent, scale = 1.1f
    ) { f ->
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = if (label != null) 18.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon, label, tint = if (enabled || f) Color.White else Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(if (big) 28.dp else 22.dp)
            )
            if (label != null) {
                Spacer(Modifier.width(8.dp))
                Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun VodButtons(ui: PlayerUi, act: PlayerActivity, playFocus: FocusRequester) {
    val episodes = act.hasEpisodes()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (episodes) CtrlButton(Ico.prev, enabled = ui.index > 0) { act.prevItem() }
        CtrlButton(Ico.back10) { act.seekBy(-10_000) }
        CtrlButton(if (ui.playing) Ico.pause else Ico.play, big = true, modifier = Modifier.focusRequester(playFocus)) { act.togglePlay() }
        CtrlButton(Ico.fwd10) { act.seekBy(10_000) }
        if (episodes) CtrlButton(Ico.next, enabled = ui.index < act.items().lastIndex) { act.nextItem() }
        Spacer(Modifier.weight(1f))
        if (episodes) CtrlButton(Ico.list, "Épisodes") { act.openPanel(Panel.EPISODES) }
        if (act.current().favKey != null) {
            CtrlButton(Ico.heart, if (ui.isFav1) "1 ✓" else "Fav 1") { act.toggleFavorite(1) }
            CtrlButton(Ico.heart, if (ui.isFav2) "2 ✓" else "Fav 2") { act.toggleFavorite(2) }
        }
        CtrlButton(Ico.audio, "Audio") { act.openPanel(Panel.AUDIO) }
        CtrlButton(Ico.subs, "Sous-titres") { act.openPanel(Panel.SUBS) }
        CtrlButton(Ico.speed, if (ui.speed == 1f) "Vitesse" else speedLabel(ui.speed)) { act.openPanel(Panel.SPEED) }
        CtrlButton(Ico.aspect, aspects[ui.aspect].label) { act.openPanel(Panel.ASPECT) }
    }
}

@Composable
private fun LiveButtons(ui: PlayerUi, act: PlayerActivity, playFocus: FocusRequester) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CtrlButton(Ico.list, "Chaînes", modifier = Modifier.focusRequester(playFocus)) { act.openPanel(Panel.CHANNELS) }
        CtrlButton(Ico.prev) { act.prevItem() }
        CtrlButton(Ico.next) { act.nextItem() }
        if (act.current().favKey != null) {
            CtrlButton(Ico.heart, if (ui.isFav1) "Fav 1 ✓" else "Fav 1") { act.toggleFavorite(1) }
            CtrlButton(Ico.heart, if (ui.isFav2) "Fav 2 ✓" else "Fav 2") { act.toggleFavorite(2) }
        }
        Spacer(Modifier.weight(1f))
        CtrlButton(Ico.audio, "Audio") { act.openPanel(Panel.AUDIO) }
        CtrlButton(Ico.subs, "Sous-titres") { act.openPanel(Panel.SUBS) }
        CtrlButton(Ico.aspect, aspects[ui.aspect].label) { act.openPanel(Panel.ASPECT) }
    }
}

private fun speedLabel(s: Float) = (if (s == s.toInt().toFloat()) "${s.toInt()}" else "$s".replace('.', ',')) + "×"

/** Liste des chaînes (direct) ou des épisodes (série), à gauche. */
@Composable
private fun QueuePanel(ui: PlayerUi, act: PlayerActivity) {
    val items = act.items()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (ui.index - 3).coerceAtLeast(0))
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(90); runCatching { fr.requestFocus() } }
    val live = items.getOrNull(ui.index)?.live == true
    Column(Modifier.width(460.dp).fillMaxHeight().background(Color(0xF2090B10))) {
        Text(
            if (live) items.getOrNull(ui.index)?.subtitle ?: "Chaînes" else "Épisodes",
            color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 24.dp, top = 26.dp, bottom = 12.dp, end = 24.dp),
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Pivot(0.35f) {
            LazyColumn(state = state, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(items, key = { i, _ -> i }) { i, ch ->
                    val cur = i == ui.index
                    FocusBox(
                        onClick = { act.openFromPanel(i) },
                        modifier = Modifier.fillMaxWidth().height(60.dp).then(if (cur) Modifier.focusRequester(fr) else Modifier),
                        shape = RoundedCornerShape(12.dp),
                        bg = if (cur) Pal.now else Color.Transparent,
                        borderColor = if (cur) Pal.accent else Color.Transparent,
                        focusedBg = Pal.cardHi, focusedBorder = Pal.accent, scale = 1.02f, glow = false
                    ) { f ->
                        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (live) {
                                Text("${ch.num}", color = if (f) Pal.accent else Pal.muted, fontSize = 14.sp, modifier = Modifier.width(46.dp))
                                ChannelLogo(ch.logo, ch.title, 38.dp, Pal.card)
                                Spacer(Modifier.width(12.dp))
                            } else {
                                Text("${i + 1}", color = if (f || cur) Pal.accent else Pal.muted, fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
                            }
                            Text(
                                ch.title, color = Color.White, fontSize = 15.sp,
                                fontWeight = if (f) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Menus Audio / Sous-titres / Vitesse / Format, à droite. */
@Composable
private fun OptionsPanel(ui: PlayerUi, act: PlayerActivity) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(ui.panel) { delay(90); runCatching { fr.requestFocus() } }
    @Suppress("UNUSED_VARIABLE") val v = ui.tracksVersion
    Column(
        Modifier.width(480.dp).fillMaxHeight().background(Color(0xF2090B10)).padding(horizontal = 26.dp, vertical = 28.dp)
    ) {
        val title = when (ui.panel) {
            Panel.AUDIO -> "Langue audio"
            Panel.SUBS -> "Sous-titres"
            Panel.SPEED -> "Vitesse de lecture"
            else -> "Format d'image"
        }
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Pivot(0.3f) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (ui.panel) {
                    Panel.AUDIO -> {
                        val audio = act.tracks(C.TRACK_TYPE_AUDIO)
                        if (audio.isEmpty()) item { Text("Une seule piste audio pour cette vidéo.", color = Pal.muted, fontSize = 15.sp) }
                        itemsIndexed(audio) { i, t -> Option(t.label, t.selected, if (i == 0) fr else null) { act.selectTrack(t) } }
                    }
                    Panel.SUBS -> {
                        val subs = act.tracks(C.TRACK_TYPE_TEXT)
                        val off = act.subtitlesOff() || subs.none { it.selected }
                        item { Option("Désactivés", off, fr) { act.disableSubtitles() } }
                        if (subs.isEmpty()) item { Text("Pas de sous-titres dans cette vidéo.", color = Pal.muted, fontSize = 15.sp) }
                        itemsIndexed(subs) { _, t -> Option(t.label, t.selected && !off, null) { act.selectTrack(t) } }
                    }
                    Panel.SPEED -> {
                        itemsIndexed(speeds) { i, s -> Option(if (s == 1f) "Normale (1×)" else speedLabel(s), ui.speed == s, if (i == 0) fr else null) { act.setSpeed(s) } }
                    }
                    else -> {
                        itemsIndexed(aspects) { i, a -> Option(a.label, ui.aspect == i, if (i == 0) fr else null) { act.setAspect(i) } }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Retour : fermer", color = Pal.muted, fontSize = 13.sp)
    }
}

@Composable
private fun Option(label: String, selected: Boolean, fr: FocusRequester?, onClick: () -> Unit) {
    FocusBox(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(54.dp).then(if (fr != null) Modifier.focusRequester(fr) else Modifier),
        shape = RoundedCornerShape(12.dp),
        bg = if (selected) Pal.now else Pal.card,
        borderColor = if (selected) Pal.accent else Color.Transparent,
        focusedBg = Pal.accent, focusedBorder = Pal.accent, scale = 1.02f, glow = false
    ) { f ->
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(12.dp).clip(RoundedCornerShape(50))
                    .background(if (selected) (if (f) Color.White else Pal.accent) else Color.Transparent)
                    .border(2.dp, if (f) Color.White else if (selected) Pal.accent else Pal.muted, RoundedCornerShape(50))
            )
            Spacer(Modifier.width(14.dp))
            Text(
                label, color = Color.White, fontSize = 16.sp, fontWeight = if (selected || f) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ResumeDialog(ui: PlayerUi, act: PlayerActivity) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { fr.requestFocus() } }
    Column(
        Modifier.width(560.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xF20D1017))
            .border(1.dp, Pal.border, RoundedCornerShape(22.dp)).padding(30.dp)
    ) {
        Text(act.current().title, color = Pal.soft, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text("Reprendre la lecture ?", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(22.dp))
        ResumeButton(Ico.play, "Reprendre à ${fmtTime(ui.resumeAt)}", Modifier.focusRequester(fr)) { act.chooseResume(true) }
        Spacer(Modifier.height(10.dp))
        ResumeButton(Ico.back10, "Recommencer depuis le début") { act.chooseResume(false) }
    }
}

@Composable
private fun ResumeButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusBox(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(16.dp),
        bg = Pal.card, focusedBg = Pal.accent, focusedBorder = Pal.accent, scale = 1.03f
    ) { _ ->
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
