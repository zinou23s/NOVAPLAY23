package com.novaplay.iptv.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novaplay.iptv.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Bloc sélectionnable à la télécommande.
 * Au focus : léger zoom avec ressort, halo rouge, fond qui s'éclaire — tout est animé en douceur.
 */
@Composable
fun FocusBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    bg: Color = Pal.card,
    focusedBg: Color = Color.White,
    borderColor: Color = Color.Transparent,
    focusedBorder: Color = Color.White,
    scale: Float = 1.04f,
    glow: Boolean = true,
    onFocus: (() -> Unit)? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    LaunchedEffect(focused) { if (focused) onFocus?.invoke() }
    val s by animateFloatAsState(
        if (focused) scale else 1f,
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "scale"
    )
    val back by animateColorAsState(if (focused) focusedBg else bg, tween(160), label = "bg")
    val edge by animateColorAsState(if (focused) focusedBorder else borderColor, tween(160), label = "edge")
    val elev by animateDpAsState(if (focused && glow) 18.dp else 0.dp, tween(200), label = "elev")
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .shadow(elev, shape, clip = false, ambientColor = Pal.accent, spotColor = Pal.accent)
            .clip(shape)
            .background(back)
            .border(2.dp, edge, shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
    ) {
        content(focused)
    }
}

/** Fournit le défilement « pivot » aux listes à l'intérieur. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Pivot(fraction: Float = 0.3f, content: @Composable () -> Unit) {
    val spec = remember(fraction) { pivotSpec(fraction) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) { content() }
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
fun BrandLogo(size: Dp = 40.dp, showText: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.logo_z23), contentDescription = "Lecteur Z23 IPTV",
            modifier = Modifier.size(size).clip(RoundedCornerShape(size / 4))
        )
        if (showText) {
            Spacer(Modifier.width(12.dp))
            Column {
                Text("LECTEUR", color = Pal.soft, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                Row {
                    Text("Z23 ", color = Pal.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text("IPTV", color = Pal.accent, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun ChannelLogo(url: String?, name: String, size: Dp, bg: Color = Pal.cardHi) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(bg),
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
    Box(Modifier.fillMaxSize().background(Pal.bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandLogo(72.dp, showText = false)
            Spacer(Modifier.height(24.dp))
            CircularProgressIndicator(color = Pal.accent, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(16.dp))
            Text(text, color = Pal.soft, fontSize = 16.sp)
        }
    }
}

@Composable
fun ErrorBox(msg: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(48.dp)) {
            Text(msg, color = Pal.text, fontSize = 18.sp)
            Spacer(Modifier.height(18.dp))
            PillButton("Réessayer", onRetry, autoFocus = true)
        }
    }
}

/** Bouton moderne en pilule : dégradé rouge quand il est sélectionné. */
@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    autoFocus: Boolean = false,
    icon: ImageVector? = null
) {
    val fr = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    FocusBox(
        onClick = onClick,
        modifier = modifier.focusRequester(fr),
        shape = RoundedCornerShape(50),
        bg = if (selected) Pal.now else Pal.card,
        borderColor = if (selected) Pal.accent else Pal.border,
        focusedBg = Pal.accent,
        focusedBorder = Pal.accent,
        scale = 1.06f
    ) { f ->
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = 20.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                label,
                color = if (f || selected) Color.White else Pal.soft,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
