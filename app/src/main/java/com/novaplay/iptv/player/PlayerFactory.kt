package com.novaplay.iptv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.novaplay.iptv.data.Net
import com.novaplay.iptv.data.Prefs

/**
 * Lecteur d'aperçu en cours (petite fenêtre). On le coupe AVANT d'ouvrir le plein écran :
 * beaucoup d'abonnements n'acceptent qu'une seule connexion à la fois.
 */
object PreviewHolder {
    var player: ExoPlayer? = null
    fun stop() { runCatching { player?.stop() } }
}

/** Fabrique du moteur vidéo, partagé par le lecteur plein écran et l'aperçu. */
@OptIn(UnstableApi::class)
object PlayerFactory {

    fun build(ctx: Context, preview: Boolean = false): ExoPlayer {
        val (minB, maxB, playB) = when {
            preview -> Triple(2_500, 10_000, 800)
            Prefs.buffer == 0 -> Triple(4_000, 25_000, 1_000)
            Prefs.buffer == 2 -> Triple(30_000, 90_000, 3_000)
            else -> Triple(15_000, 50_000, 2_000)
        }
        // Limite en taille : une vidéo 4K très lourde ne doit jamais remplir la mémoire de la télé.
        val maxBytes = when {
            preview -> 16 * 1024 * 1024
            Prefs.buffer == 2 -> 96 * 1024 * 1024
            else -> 64 * 1024 * 1024
        }
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minB, maxB, playB, playB * 2)
            .setTargetBufferBytes(maxBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()

        // Même connexion que le reste de l'appli : passe mieux à travers un VPN.
        val http = OkHttpDataSource.Factory(Net.http).setUserAgent(Net.userAgent())

        // Flux TS : démarre sans attendre une image clé complète (zapping plus rapide).
        val extractors = DefaultExtractorsFactory()
            .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)
            .setConstantBitrateSeekingEnabled(true)

        // Décodage matériel (H.264, H.265/HEVC, VP9, AV1, HDR) avec repli automatique si un décodeur échoue.
        val renderers = DefaultRenderersFactory(ctx)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        return ExoPlayer.Builder(ctx, renderers)
            .setLoadControl(load)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http, extractors))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                !preview
            )
            .setHandleAudioBecomingNoisy(!preview)
            .build()
    }

    fun item(url: String): MediaItem {
        val b = MediaItem.Builder().setUri(url)
        if (url.contains(".m3u8")) b.setMimeType(MimeTypes.APPLICATION_M3U8)
        return b.build()
    }

    /** Message clair à partir d'une erreur de lecture. */
    fun explain(code: Int, name: String): String = when (code) {
        androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            "Le serveur refuse la vidéo. Essaie une autre « Identité du lecteur » dans les Paramètres."
        androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "Connexion impossible au serveur vidéo (réseau ou VPN)."
        androidx.media3.common.PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FAILED ->
            "Format vidéo non pris en charge par cet appareil."
        androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
            "Flux vidéo illisible. Essaie l'autre format (TS / HLS) dans les Paramètres."
        else -> "Lecture impossible"
    } + "  [$name]"
}
