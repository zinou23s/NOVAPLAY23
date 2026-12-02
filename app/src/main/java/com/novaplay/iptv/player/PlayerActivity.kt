package com.novaplay.iptv.player

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.novaplay.iptv.data.EpgItem
import com.novaplay.iptv.data.PlayItem
import com.novaplay.iptv.data.PlayQueue
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo
import com.novaplay.iptv.data.USER_AGENT
import com.novaplay.iptv.ui.NovaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

enum class Panel { NONE, CHANNELS, SETTINGS }

data class TrackOpt(val label: String, val selected: Boolean, val group: Tracks.Group?, val index: Int, val type: Int)

/** État affiché par l'interface du lecteur. */
class PlayerUi {
    var index by mutableIntStateOf(0)
    var infoVisible by mutableStateOf(true)
    var panel by mutableStateOf(Panel.NONE)
    var message by mutableStateOf<String?>(null)
    var digits by mutableStateOf("")
    var tracksVersion by mutableIntStateOf(0)
    var aspect by mutableIntStateOf(0)
    var speed by mutableFloatStateOf(1f)
    var epg by mutableStateOf<List<EpgItem>>(emptyList())
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var playing by mutableStateOf(true)
    var buffering by mutableStateOf(true)
    var isFav by mutableStateOf(false)
    var videoInfo by mutableStateOf("")
}

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private lateinit var exo: ExoPlayer
    private lateinit var playerView: PlayerView
    val ui = PlayerUi()
    private val handler = Handler(Looper.getMainLooper())
    private var retries = 0
    private var lastIndex = -1
    private var startedOnce = false
    private val consumedDown = HashSet<Int>()

    private val hideInfo = Runnable { ui.infoVisible = false }
    private val retry = Runnable {
        if (!::exo.isInitialized || items().isEmpty()) return@Runnable
        if (current().live) exo.seekToDefaultPosition()
        exo.prepare()
        exo.playWhenReady = true
    }
    private val applyDigits = Runnable {
        val n = ui.digits.toIntOrNull()
        ui.digits = ""
        if (n != null) {
            val i = items().indexOfFirst { it.num == n }
            if (i >= 0) play(i) else ui.message = "Chaîne $n introuvable"
        }
    }

    fun items(): List<PlayItem> = PlayQueue.items
    fun current(): PlayItem = items()[ui.index]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (items().isEmpty()) { finish(); return }
        ui.aspect = Prefs.aspect

        exo = buildPlayer()
        playerView = PlayerView(this).apply {
            useController = false
            isFocusable = false
            setShutterBackgroundColor(android.graphics.Color.BLACK)
            setKeepContentOnPlayerReset(true)
            player = exo
            resizeMode = resizeModeFor(ui.aspect)
        }

        setContent {
            NovaTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(
                        factory = { playerView },
                        modifier = Modifier.fillMaxSize(),
                        update = { it.resizeMode = resizeModeFor(ui.aspect) }
                    )
                    PlayerOverlay(ui, this@PlayerActivity)
                }
            }
        }

        // Mise à jour de la barre de progression.
        lifecycleScope.launch {
            while (true) {
                ui.position = exo.currentPosition
                ui.duration = exo.duration.coerceAtLeast(0L)
                delay(500)
            }
        }

        play(PlayQueue.index.coerceIn(0, items().lastIndex))
    }

    private fun resizeModeFor(a: Int) = when (a) {
        1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    private fun buildPlayer(): ExoPlayer {
        val (minB, maxB, playB) = when (Prefs.buffer) {
            0 -> Triple(4_000, 20_000, 1_000)
            2 -> Triple(30_000, 90_000, 3_000)
            else -> Triple(15_000, 50_000, 2_000)
        }
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minB, maxB, playB, playB * 2)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        // Démarrage plus rapide des flux TS (ne pas attendre une image clé IDR).
        val extractors = DefaultExtractorsFactory()
            .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)
            .setConstantBitrateSeekingEnabled(true)
        val renderers = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
        val p = ExoPlayer.Builder(this, renderers)
            .setLoadControl(load)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http, extractors))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                ui.buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) { retries = 0; ui.message = null }
                if (state == Player.STATE_ENDED && !current().live) {
                    savePosition(finished = true)
                    if (ui.index < items().lastIndex) play(ui.index + 1) else finish()
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { ui.playing = isPlaying }
            override fun onTracksChanged(tracks: Tracks) { ui.tracksVersion++; updateVideoInfo() }
            override fun onVideoSizeChanged(videoSize: VideoSize) { updateVideoInfo() }
            override fun onPlayerError(error: PlaybackException) { onError(error) }
        })
        return p
    }

    private fun updateVideoInfo() {
        val f = exo.videoFormat
        val a = exo.audioFormat
        val parts = ArrayList<String>()
        if (f != null && f.height > 0) {
            parts.add(when {
                f.height >= 2000 -> "4K"
                f.height >= 1000 -> "1080p"
                f.height >= 700 -> "720p"
                else -> "${f.height}p"
            })
            if (f.frameRate > 0) parts.add("${f.frameRate.toInt()} ips")
            f.sampleMimeType?.let { parts.add(codecName(it)) }
        }
        if (a != null) {
            a.sampleMimeType?.let { parts.add(codecName(it)) }
            if (a.channelCount > 2) parts.add("${a.channelCount - 1}.1")
        }
        ui.videoInfo = parts.joinToString(" · ")
    }

    private fun codecName(m: String) = when (m) {
        MimeTypes.VIDEO_H264 -> "H.264"
        MimeTypes.VIDEO_H265 -> "H.265"
        MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
        MimeTypes.VIDEO_AV1 -> "AV1"
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_AC3 -> "Dolby AC3"
        MimeTypes.AUDIO_E_AC3 -> "Dolby E-AC3"
        MimeTypes.AUDIO_MPEG, MimeTypes.AUDIO_MPEG_L2 -> "MP2/MP3"
        else -> m.substringAfter('/').uppercase(Locale.ROOT)
    }

    private fun onError(e: PlaybackException) {
        handler.removeCallbacks(retry)
        if (!Prefs.autoReconnect || retries >= 10) {
            ui.message = "Lecture impossible (${e.errorCodeName}). OK pour réessayer."
            retries = 0
            return
        }
        retries++
        ui.message = "Reconnexion… ($retries)"
        handler.postDelayed(retry, (800L * retries).coerceAtMost(5_000L))
    }

    fun play(i: Int) {
        val list = items()
        if (list.isEmpty()) return
        savePosition()
        val idx = ((i % list.size) + list.size) % list.size
        if (idx != ui.index) lastIndex = ui.index
        ui.index = idx
        retries = 0
        handler.removeCallbacks(retry)
        ui.message = null
        ui.epg = emptyList()
        ui.videoInfo = ""
        val item = list[idx]
        val builder = MediaItem.Builder().setUri(item.url)
        if (item.url.contains(".m3u8")) builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        exo.setMediaItem(builder.build())
        if (!item.live) {
            val pos = item.resumeKey?.let { Prefs.position(it) } ?: 0L
            if (pos > 5_000) exo.seekTo(pos)
        }
        exo.playbackParameters = PlaybackParameters(if (item.live) 1f else ui.speed)
        exo.prepare()
        exo.playWhenReady = true
        ui.isFav = item.favKey?.let { Prefs.isFavorite(it) } ?: false
        if (item.live) {
            item.favKey?.let { Prefs.addRecent(it) }
            lifecycleScope.launch {
                val epg = Repo.shortEpg(item.streamId)
                if (ui.index == idx) ui.epg = epg
            }
        }
        showInfo()
    }

    private fun savePosition(finished: Boolean = false) {
        if (!::exo.isInitialized || items().isEmpty()) return
        val item = items().getOrNull(ui.index) ?: return
        val key = item.resumeKey ?: return
        if (item.live) return
        val pos = exo.currentPosition
        val dur = exo.duration
        val done = finished || (dur > 0 && pos > dur - 90_000)
        Prefs.savePosition(key, if (done) 0L else pos)
    }

    fun showInfo() {
        ui.infoVisible = true
        handler.removeCallbacks(hideInfo)
        handler.postDelayed(hideInfo, 5_000)
    }

    private fun togglePlay() {
        if (exo.playbackState == Player.STATE_IDLE || ui.message != null) { retries = 0; retry.run(); return }
        exo.playWhenReady = !exo.playWhenReady
        showInfo()
    }

    private fun seekBy(ms: Long) {
        val d = exo.duration
        var t = exo.currentPosition + ms
        if (d > 0) t = t.coerceIn(0, d - 1000)
        exo.seekTo(t.coerceAtLeast(0))
        showInfo()
    }

    // ---------- Actions appelées par le menu ----------
    fun tracks(type: Int): List<TrackOpt> {
        val out = ArrayList<TrackOpt>()
        var n = 1
        for (g in exo.currentTracks.groups) {
            if (g.type != type) continue
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                val f = g.getTrackFormat(i)
                val lang = f.language?.let { Locale(it).displayLanguage.replaceFirstChar { c -> c.uppercase() } }
                val name = f.label ?: lang ?: "Piste $n"
                val extra = f.sampleMimeType?.let { codecName(it) } ?: ""
                val ch = if (type == C.TRACK_TYPE_AUDIO && f.channelCount > 0) (if (f.channelCount > 2) " ${f.channelCount - 1}.1" else " stéréo") else ""
                out.add(TrackOpt("$name  ·  $extra$ch".trimEnd(' ', '·'), g.isTrackSelected(i), g, i, type))
                n++
            }
        }
        return out
    }

    fun subtitlesOff(): Boolean = exo.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

    fun selectTrack(t: TrackOpt) {
        val g = t.group ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(t.type, false)
            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, t.index))
            .build()
    }

    fun disableSubtitles() {
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        ui.tracksVersion++
    }

    fun setAspect(a: Int) { ui.aspect = a; Prefs.aspect = a }

    fun setSpeed(s: Float) { ui.speed = s; exo.playbackParameters = PlaybackParameters(s) }

    fun toggleFavorite() {
        val k = current().favKey ?: return
        ui.isFav = Prefs.toggleFavorite(k)
    }

    fun openChannel(i: Int) {
        ui.panel = Panel.NONE
        if (i != ui.index) play(i) else showInfo()
    }

    // ---------- Télécommande ----------
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        // Le relâchement d'une touche déjà traitée ne doit pas atteindre les menus.
        if (event.action == KeyEvent.ACTION_UP && consumedDown.remove(code)) return true
        if (ui.panel != Panel.NONE) {
            if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU) {
                if (event.action == KeyEvent.ACTION_UP) { ui.panel = Panel.NONE; showInfo() }
                return true
            }
            return super.dispatchKeyEvent(event)
        }
        if (event.action != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event)
        val handled = handleKey(code, event.repeatCount)
        if (handled) consumedDown.add(code)
        return handled || super.dispatchKeyEvent(event)
    }

    private fun handleKey(code: Int, repeat: Int): Boolean {
        val live = current().live
        val zapStep = if (Prefs.reverseZap) 1 else -1
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                if (live) { if (repeat == 0) play(ui.index + zapStep) } else showInfo()
            }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                if (live) { if (repeat == 0) play(ui.index - zapStep) } else ui.panel = Panel.SETTINGS
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (repeat > 0) return true
                if (ui.message != null && !ui.buffering) { retries = 0; retry.run(); ui.message = null }
                else if (live) ui.panel = Panel.CHANNELS else togglePlay()
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (live) { if (repeat == 0 && lastIndex >= 0) play(lastIndex) }
                else seekBy(-seekStep(repeat))
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (live) { if (repeat == 0) ui.panel = Panel.SETTINGS } else seekBy(seekStep(repeat))
            }
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SETTINGS -> ui.panel = Panel.SETTINGS
            KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_GUIDE -> showInfo()
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> togglePlay()
            KeyEvent.KEYCODE_BACK -> {
                if (ui.infoVisible && !live) { ui.infoVisible = false } else finish()
            }
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                if (!live) return true
                if (ui.digits.length < 5) ui.digits += (code - KeyEvent.KEYCODE_0).toString()
                handler.removeCallbacks(applyDigits)
                handler.postDelayed(applyDigits, 1_500)
            }
            else -> return false
        }
        return true
    }

    private fun seekStep(repeat: Int): Long = when {
        repeat > 20 -> 120_000L
        repeat > 8 -> 60_000L
        repeat > 2 -> 30_000L
        else -> 10_000L
    }

    // ---------- Cycle de vie ----------
    override fun onStart() {
        super.onStart()
        if (!::exo.isInitialized) return
        if (startedOnce) {
            if (current().live) { exo.seekToDefaultPosition(); exo.prepare() }
            exo.playWhenReady = true
        }
        startedOnce = true
    }

    override fun onStop() {
        super.onStop()
        if (!::exo.isInitialized) return
        savePosition()
        exo.playWhenReady = false
        if (items().isNotEmpty() && current().live) exo.stop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::exo.isInitialized) { savePosition(); exo.release() }
        super.onDestroy()
    }
}
