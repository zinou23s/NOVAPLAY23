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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaplay.iptv.data.Account
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo
import kotlinx.coroutines.launch

/** Serveurs proposés dans la liste (nom affiché, adresse). */
private val KNOWN_SERVERS = listOf(
    "King 365" to "http://r656.dad",
    "KDMAX" to "http://kdfgh.com:8080"
)

@Composable
fun SplashScreen(onOk: () -> Unit, onFail: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(attempt) {
        error = null
        val acc = Prefs.account
        if (acc == null) { onFail(); return@LaunchedEffect }
        runCatching { Repo.login(acc) }
            .onSuccess { onOk() }
            .onFailure { error = "Connexion impossible : ${it.message ?: "erreur réseau"}" }
    }
    val e = error
    if (e == null) Loading("Connexion au serveur…")
    else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(e, color = Pal.text, fontSize = 18.sp)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Réessayer", { attempt++ }, autoFocus = true)
            PillButton("Mes playlists", onFail)
        }
    }
}

@Composable
fun LoginScreen(onOk: () -> Unit, onCancel: (() -> Unit)? = null) {
    val count = remember { Prefs.accounts.size }
    var type by remember { mutableStateOf(Account.XTREAM) }
    var name by remember { mutableStateOf(if (count == 0) "Ma playlist" else "Playlist ${count + 1}") }
    var server by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var m3u by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        val label = name.trim().ifEmpty { "Playlist ${count + 1}" }
        val acc = if (type == Account.XTREAM) Account(Account.XTREAM, server.trim(), user.trim(), pass.trim(), id = Prefs.newId(), name = label)
        else Account(Account.M3U, m3u = m3u.trim(), id = Prefs.newId(), name = label)
        if (type == Account.XTREAM && (acc.server.isEmpty() || acc.user.isEmpty())) { error = "Remplis le serveur et le nom d'utilisateur"; return }
        if (type == Account.M3U && acc.m3u.isEmpty()) { error = "Colle le lien de la playlist M3U"; return }
        busy = true; error = null
        scope.launch {
            runCatching { Repo.login(acc) }
                .onSuccess { Prefs.saveAccount(acc); busy = false; onOk() }
                .onFailure { busy = false; error = it.message ?: "Connexion impossible" }
        }
    }

    Row(Modifier.fillMaxSize().background(Pal.bg)) {
        Column(
            Modifier.width(420.dp).fillMaxSize().background(Pal.side).padding(48.dp),
            verticalArrangement = Arrangement.Center
        ) {
            BrandLogo()
            Spacer(Modifier.height(24.dp))
            Text(if (count == 0) "Ajoute ta playlist" else "Nouvelle playlist", color = Pal.text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Text(
                "Connexion avec les codes Xtream (serveur, utilisateur, mot de passe) ou avec un lien M3U.",
                color = Pal.soft, fontSize = 15.sp, lineHeight = 22.sp
            )
        }
        Box(Modifier.fillMaxSize().padding(horizontal = 64.dp), contentAlignment = Alignment.Center) {
            if (busy) Loading("Connexion au serveur…")
            else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton("Codes Xtream", { type = Account.XTREAM }, selected = type == Account.XTREAM, autoFocus = true)
                    PillButton("Lien M3U", { type = Account.M3U }, selected = type == Account.M3U)
                }
                Spacer(Modifier.height(24.dp))
                Field("Nom de la playlist (ex. Serveur 2)", name) { name = it }
                if (type == Account.XTREAM) {
                    // Serveurs déjà connus : un clic remplit l'adresse, qui reste modifiable à la main.
                    Text("Choisir un serveur", color = Pal.muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 14.dp)) {
                        KNOWN_SERVERS.forEach { (label, url) ->
                            PillButton(label, {
                                server = url
                                if (name.isBlank() || name.startsWith("Playlist") || name == "Ma playlist" ||
                                    KNOWN_SERVERS.any { it.first == name }) name = label
                            }, selected = server.trim().trimEnd('/') == url)
                        }
                        PillButton("Autre (à écrire)", {
                            if (KNOWN_SERVERS.any { it.second == server.trim().trimEnd('/') }) server = ""
                        }, selected = server.isNotBlank() && KNOWN_SERVERS.none { it.second == server.trim().trimEnd('/') })
                    }
                    Field("Serveur (ex. http://exemple.com:8080)", server, KeyboardType.Uri) { server = it }
                    Field("Nom d'utilisateur", user) { user = it }
                    Field("Mot de passe", pass, password = true) { pass = it }
                } else {
                    Field("Lien de la playlist M3U", m3u, KeyboardType.Uri) { m3u = it }
                }
                error?.let {
                    Text(it, color = Pal.live, fontSize = 15.sp, modifier = Modifier.padding(bottom = 12.dp))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton("Se connecter", { submit() })
                    if (onCancel != null) PillButton("Annuler", onCancel)
                }
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    kb: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else kb),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Pal.accent,
            unfocusedBorderColor = Pal.border,
            focusedTextColor = Pal.text,
            unfocusedTextColor = Pal.text,
            focusedLabelColor = Pal.accent,
            unfocusedLabelColor = Pal.muted,
            cursorColor = Pal.accent
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(12.dp))
    )
}
