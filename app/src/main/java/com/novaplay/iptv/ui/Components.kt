package com.novaplay.iptv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Bloc sélectionnable à la télécommande : fond blanc + léger zoom quand il a le focus.
 */
@Composable
fun FocusBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    bg: Color = Pal.card,
    focusedBg: Color = Color.White,
    borderColor: Color = Pal.border,
    scale: Float = 1.03f,
    onFocus: (() -> Unit)? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    LaunchedEffect(focused) { if (focused) onFocus?.invoke() }
    val s by animateFloatAsState(if (focused) scale else 1f, label = "focusScale")
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .clip(shape)
            .background(if (focused) focusedBg else bg)
            .border(1.dp, if (focused) Color.White else borderColor, shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
    ) {
        content(focused)
    }
}

@Composable
fun Clock(size: TextUnit = 24.sp) {
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.FRANCE) }
    var now by remember { mutableStateOf(fmt.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) { now = fmt.format(Date()); delay(5_000) }
    }
    Text(now, color = Pal.text, fontSize = size, fontWeight = FontWeight.SemiBold)
}

@Composable
fun BrandLogo() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Pal.accent),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Icon(Ico.play, null, tint = Pal.bg, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text("LECTEUR Z23 ", color = Pal.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("IPTV", color = Pal.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ChannelLogo(url: String?, name: String, size: Dp, bg: Color = Pal.cardHi) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(8.dp)).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials(name), color = Pal.soft, fontWeight = FontWeight.Bold,
            fontSize = (size.value / 3.2f).sp, maxLines = 1
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url, contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(size / 10),
                contentScale = ContentScale.Fit
            )
        }
    }
}

fun initials(name: String): String =
    name.split(' ', '-', '|', ':').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase()

@Composable
fun Loading(text: String = "Chargement…") {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Pal.accent)
            Spacer(Modifier.height(16.dp))
            Text(text, color = Pal.soft, fontSize = 16.sp)
        }
    }
}

@Composable
fun ErrorBox(msg: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(msg, color = Pal.text, fontSize = 18.sp)
            Spacer(Modifier.height(16.dp))
            PillButton("Réessayer", onRetry, autoFocus = true)
        }
    }
}

@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    autoFocus: Boolean = false
) {
    val fr = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    FocusBox(
        onClick = onClick,
        modifier = modifier.focusRequester(fr),
        shape = RoundedCornerShape(10.dp),
        bg = if (selected) Pal.now else Pal.card,
        borderColor = if (selected) Pal.accent else Pal.border
    ) { f ->
        Text(
            label,
            color = if (f) Pal.bg else if (selected) Color.White else Pal.soft,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 18.dp, vertical = 11.dp)
        )
    }
}
