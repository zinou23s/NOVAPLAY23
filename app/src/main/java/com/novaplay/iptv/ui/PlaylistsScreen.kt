package com.novaplay.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaplay.iptv.data.Account
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo

/**
 * Mes playlists, façon TiviMate : on voit tous ses serveurs, on passe de l'un à l'autre
 * avec OK, on en ajoute ou on en supprime.
 */
@Composable
fun PlaylistsScreen(onSwitch: () -> Unit, onAdd: () -> Unit) {
    var list by remember { mutableStateOf(Prefs.accounts) }
    var active by remember { mutableStateOf(Prefs.account?.id) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Pivot(0.35f) {
        Column(
            Modifier.fillMaxSize().background(Pal.bg).padding(horizontal = 72.dp, vertical = 40.dp)
                .verticalScroll(rememberScrollState())
        ) {
            BrandLogo(44.dp)
            Spacer(Modifier.height(18.dp))
            Text("Mes playlists", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "OK sur une playlist pour l'utiliser. Chaque playlist garde ses favoris, ses chaînes récentes et ses reprises.",
                color = Pal.muted, fontSize = 14.sp
            )
            Spacer(Modifier.height(24.dp))

            list.forEachIndexed { i, a ->
                val isActive = a.id == active
                Row(
                    Modifier.fillMaxWidth(0.8f).padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FocusBox(
                        onClick = {
                            Prefs.activeId = a.id
                            Repo.reset()
                            onSwitch()
                        },
                        modifier = Modifier.weight(1f).height(84.dp).then(if (i == 0) Modifier.focusRequester(first) else Modifier),
                        shape = RoundedCornerShape(18.dp),
                        bg = if (isActive) Pal.now else Pal.card,
                        borderColor = if (isActive) Pal.accent else Color.Transparent,
                        focusedBg = Pal.cardHi, focusedBorder = Pal.accent, scale = 1.02f
                    ) { _ ->
                        Row(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
                                    .background(if (isActive) Pal.accent else Pal.cardHi),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${i + 1}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Spacer(Modifier.width(18.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    a.name.ifBlank { "Playlist ${i + 1}" }, color = Color.White, fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    (if (a.type == Account.XTREAM) "Xtream · " else "M3U · ") + a.host,
                                    color = Pal.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isActive) {
                                Box(
                                    Modifier.clip(RoundedCornerShape(8.dp)).background(Pal.accentBrush)
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) { Text("ACTIVE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    val asking = confirmDelete == a.id
                    FocusBox(
                        onClick = {
                            if (asking) {
                                Prefs.deleteAccount(a.id)
                                list = Prefs.accounts
                                active = Prefs.account?.id
                                confirmDelete = null
                                if (list.isEmpty()) onAdd() else if (a.id == Repo.account?.id || isActive) { Repo.reset(); onSwitch() }
                            } else confirmDelete = a.id
                        },
                        modifier = Modifier.height(84.dp).width(if (asking) 200.dp else 84.dp),
                        shape = RoundedCornerShape(18.dp),
                        bg = if (asking) Pal.accent else Pal.card,
                        focusedBg = Pal.accent, focusedBorder = Pal.accent, scale = 1.05f, glow = false
                    ) { _ ->
                        Text(
                            if (asking) "Confirmer ?" else "✕",
                            color = Color.White, fontSize = if (asking) 16.sp else 22.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            FocusBox(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth(0.8f).height(72.dp),
                shape = RoundedCornerShape(18.dp),
                bg = Color.Transparent, borderColor = Pal.border,
                focusedBg = Pal.accent, focusedBorder = Pal.accent, scale = 1.02f
            ) { _ ->
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                    Text("+", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(12.dp))
                    Text("Ajouter une playlist", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ico.info, null, tint = Pal.muted, modifier = Modifier.size(16.dp))
                Text("✕ puis « Confirmer ? » pour supprimer une playlist.", color = Pal.muted, fontSize = 13.sp)
            }
        }
    }
}
