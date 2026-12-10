package com.novaplay.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaplay.iptv.data.Net
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo

@Composable
fun SettingsScreen(onPlaylists: () -> Unit) {
    var buffer by remember { mutableStateOf(Prefs.buffer) }
    var hls by remember { mutableStateOf(Prefs.liveHls) }
    var reconnect by remember { mutableStateOf(Prefs.autoReconnect) }
    var reverse by remember { mutableStateOf(Prefs.reverseZap) }
    var ua by remember { mutableStateOf(Prefs.userAgent) }
    var preview by remember { mutableStateOf(Prefs.livePreview) }
    var match by remember { mutableStateOf(Prefs.matchDisplay) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Pivot(0.35f) {
        Column(
            Modifier.fillMaxSize().background(Pal.bg).padding(horizontal = 72.dp, vertical = 40.dp)
                .verticalScroll(rememberScrollState())
        ) {
            BrandLogo(44.dp)
            Spacer(Modifier.height(18.dp))
            Text("Paramètres", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(24.dp))

            Section("Lecture")
            Option(
                "Mémoire tampon",
                listOf("Faible", "Moyenne", "Élevée")[buffer],
                "Faible = zapping plus rapide. Élevée = moins de coupures (4K, VPN, connexion instable).",
                Modifier.focusRequester(first)
            ) { buffer = (buffer + 1) % 3; Prefs.buffer = buffer }
            Option(
                "Adapter l'écran à la vidéo",
                if (match) "Activé" else "Désactivé",
                "Passe la télé en 4K et à la bonne fréquence (24/25/50/60 Hz) pour une image sans saccades."
            ) { match = !match; Prefs.matchDisplay = match }
            Option(
                "Reconnexion automatique",
                if (reconnect) "Activée" else "Désactivée",
                "Relance la vidéo toute seule si le flux se coupe."
            ) { reconnect = !reconnect; Prefs.autoReconnect = reconnect }

            Section("TV en direct")
            Option(
                "Aperçu vidéo dans la liste",
                if (preview) "Activé" else "Désactivé",
                "Petite fenêtre qui lance la chaîne sélectionnée."
            ) { preview = !preview; Prefs.livePreview = preview }
            Option(
                "Format des chaînes",
                if (hls) "HLS (m3u8)" else "MPEG-TS (ts)",
                "Si une chaîne coupe souvent, essaie l'autre format. Appuie ensuite sur « Recharger » à l'accueil."
            ) { hls = !hls; Prefs.liveHls = hls; Repo.reset() }
            Option(
                "Sens du zapping",
                if (reverse) "Haut = chaîne suivante" else "Haut = chaîne précédente",
                "Touches haut / bas de la télécommande dans le lecteur."
            ) { reverse = !reverse; Prefs.reverseZap = reverse }

            Section("Connexion / VPN")
            Option(
                "Identité du lecteur",
                Net.userAgents[ua].first,
                "Si les vidéos ne se lancent pas (surtout avec un VPN), essaie une autre identité."
            ) { ua = (ua + 1) % Net.userAgents.size; Prefs.userAgent = ua; Net.resetConnections() }

            Section("Playlists")
            Option(
                "Mes playlists",
                "${Prefs.accounts.size} serveur(s)",
                "Active : " + (Prefs.account?.name ?: "") + " · " + Repo.expiry
            ) { onPlaylists() }
            Spacer(Modifier.height(20.dp))
            Text("Lecteur Z23 IPTV · version 1.5", color = Pal.muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Section(t: String) {
    Text(
        t.uppercase(), color = Pal.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp,
        modifier = Modifier.padding(top = 18.dp, bottom = 10.dp)
    )
}

@Composable
private fun Option(title: String, value: String, help: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusBox(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(0.72f).padding(bottom = 10.dp),
        shape = RoundedCornerShape(16.dp),
        bg = Pal.card, focusedBg = Pal.cardHi, focusedBorder = Pal.accent, scale = 1.015f
    ) { f ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(help, color = Pal.muted, fontSize = 13.sp)
            }
            Spacer(Modifier.padding(8.dp))
            Text(value, color = if (f) Color.White else Pal.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}
