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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo

@Composable
fun SettingsScreen(onLogout: () -> Unit) {
    var buffer by remember { mutableStateOf(Prefs.buffer) }
    var hls by remember { mutableStateOf(Prefs.liveHls) }
    var reconnect by remember { mutableStateOf(Prefs.autoReconnect) }
    var reverse by remember { mutableStateOf(Prefs.reverseZap) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        Modifier.fillMaxSize().background(Pal.bg).padding(horizontal = 64.dp, vertical = 40.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Paramètres", color = Pal.text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))

        Option(
            "Mémoire tampon du lecteur",
            listOf("Faible", "Moyenne", "Élevée")[buffer],
            "Faible = zapping plus rapide. Élevée = moins de coupures sur une connexion instable.",
            Modifier.focusRequester(first)
        ) { buffer = (buffer + 1) % 3; Prefs.buffer = buffer }

        Option(
            "Format des chaînes en direct",
            if (hls) "HLS (m3u8)" else "MPEG-TS (ts)",
            "Si une chaîne coupe souvent, essaie l'autre format. Recharge la playlist après le changement."
        ) { hls = !hls; Prefs.liveHls = hls; Repo.reset() }

        Option(
            "Reconnexion automatique",
            if (reconnect) "Activée" else "Désactivée",
            "Relance la chaîne toute seule si le flux se coupe."
        ) { reconnect = !reconnect; Prefs.autoReconnect = reconnect }

        Option(
            "Sens du zapping",
            if (reverse) "Haut = chaîne suivante" else "Haut = chaîne précédente",
            "Touches haut / bas de la télécommande dans le lecteur."
        ) { reverse = !reverse; Prefs.reverseZap = reverse }

        Option("Compte", "Se déconnecter", Repo.expiry) {
            Prefs.account = null
            Repo.reset()
            onLogout()
        }
    }
}

@Composable
private fun Option(title: String, value: String, help: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusBox(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(0.7f).padding(bottom = 12.dp),
        shape = RoundedCornerShape(14.dp), scale = 1.01f
    ) { f ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = if (f) Pal.bg else Pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(help, color = if (f) Pal.bg.copy(alpha = 0.7f) else Pal.muted, fontSize = 13.sp)
            }
            Text(value, color = if (f) Pal.bg else Pal.accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
