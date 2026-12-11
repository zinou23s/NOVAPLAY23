package com.novaplay.iptv.player

import android.os.Build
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.novaplay.iptv.data.EpgItem
import com.novaplay.iptv.data.Net
import com.novaplay.iptv.data.PlayItem
import com.novaplay.iptv.data.PlayQueue
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Repo
import com.novaplay.iptv.ui.NovaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Panel { NONE, CHANNELS, EPISODES, AUDIO, SUBS, SPEED, ASPECT, RESUME }
enum class FocusTarget { PLAY, SEEK, NONE }

data class TrackOpt(val label: String, val selected: Boolean, val group: Tracks.Group?, val index: Int, val type: Int)

/** Formats d'image proposés dans le lecteur. */
data class AspectOpt(val label: String, val mode: Int, val ratio: Float?)

val aspects = listOf(
    AspectOpt("Auto", AspectRatioFrameLayout.RESIZE_MODE_FIT, null),
    AspectOpt("Plein écran", AspectRatioFrameLayout.RESIZE_MODE_FILL, null),
    AspectOpt("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, null),
    AspectOpt("16:9", AspectRatioFrameLayout.RESIZE_MODE_FILL, 16f / 9f),
    AspectOpt("4:3", AspectRatioFrameLayout.RESIZE_MODE_FILL, 4f / 3f),
    AspectOpt("21:9", AspectRatioFrameLayout.RESIZE_MODE_FILL, 21f / 9f)
)

val speeds = listOf(0.5f, 0.75f, 1f, 1.1f, 1.15f, 1.2f, 1.25f, 1.5f, 2f)

/** État affiché par l'interface du lecteur. */
class PlayerUi {
    var index by mutableIntStateOf(0)
    var controls by mutableStateOf(false)
    var info by mutableStateOf(true)
    var focusTarget by mutableStateOf(FocusTarget.NONE)
    var focusTick by mutableIntStateOf(0)
    var panel by mutableStateOf(Panel.NONE)
    var message by mutableStateOf<String?>(null)
    var digits by mutableStateOf("")
    var tracksVersion by mutableIntStateOf(0)
    var aspect by mutableIntStateOf(0)
    var speed by mutableFloatStateOf(1f)
    var epg by mutableStateOf<List<EpgItem>>(emptyList())
    var position by mutableLongStateOf(0L)
    var buffered by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var playing by mutableStateOf(true)
    var buffering by mutableStateOf(true)
    var isFav1 by mutableStateOf(false)
    var isFav2 by mutableStateOf(false)
    var videoInfo by mutableStateOf("")
    var hdr by mutableStateOf("")
    var resumeAt by mutableLongStateOf(0L)
}

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private lateinit var exo: ExoPlayer
    private lateinit var playerView: PlayerView
    val ui = PlayerUi()
    private val handler = Handler(Looper.getMainLooper())
    private var retries = 0
    private var lastIndex = -1
    /** Élément réellement chargé dans le lecteur (-1 = rien encore). */
    private var loadedIndex = -1
    private var startedOnce = false
    private val consumedDown = HashSet<Int>()

    private val hideControls = Runnable {
        if (ui.panel == Panel.NONE && (ui.playing || current().live)) { ui.controls = false; ui.info = false }
    }
    private val retry = Runnable {
        if (!::exo.isInitialized || items().isEmpty()) return@Runnable
        Net.resetConnections()
        if (current().live) exo.seekToDefaultPosition()
        exo.prepare()
        exo.playWhenReady = true
    }
    private val applyDigits = Runnable {
        val n = ui.digits.toIntOrNull()
        ui.digits = ""
        if (n != null) {
            val i = items().indexOfFirst { it.num == n }
            if (i >= 0) play(i) else flash("Chaîne $n introuvable")
        }
    }
    private val clearMessage = Runnable { ui.message = null }

    fun items(): List<PlayItem> = PlayQueue.items
    fun current(): PlayItem = items()[ui.index]
    fun hasEpisodes(): Boolean = items().size > 1 && !current().live

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (items().isEmpty()) { finish(); return }
        ui.aspect = Prefs.aspect.coerceIn(0, aspects.lastIndex)

        exo = PlayerFactory.build(this)
        exo.addListener(listener)
        playerView = PlayerView(this).apply {
            useController = false
            isFocusable = false
            setShutterBackgroundColor(android.graphics.Color.BLACK)
            setKeepContentOnPlayerReset(true)
            player = exo
        }

        setContent {
            NovaTheme {
                Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                    val opt = aspects[ui.aspect]
                    AndroidView(
                        factory = { playerView },
                        modifier = if (opt.ratio != null) Modifier.aspectRatio(opt.ratio) else Modifier.fillMaxSize(),
                        update = { it.resizeMode = opt.mode }
                    )
                    PlayerOverlay(ui, this@PlayerActivity)
                }
            }
        }

        lifecycleScope.launch {
            while (true) {
                ui.position = exo.currentPosition
                ui.buffered = exo.bufferedPosition
                ui.duration = exo.duration.coerceAtLeast(0L)
                delay(400)
            }
        }

        play(PlayQueue.index.coerceIn(0, items().lastIndex))
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            ui.buffering = state == Player.STATE_BUFFERING
            if (state == Player.STATE_READY) { retries = 0; ui.message = null }
            if (state == Player.STATE_ENDED && !current().live) {
                savePosition(finished = true)
                if (ui.index < items().lastIndex) {
                    flash("Épisode suivant…")
                    play(ui.index + 1)
                } else finish()
            }
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            ui.playing = isPlaying
            if (isPlaying) scheduleHide() else if (ui.controls) handler.removeCallbacks(hideControls)
        }
        override fun onTracksChanged(tracks: Tracks) { ui.tracksVersion++; updateVideoInfo(); matchDisplay() }
        override fun onVideoSizeChanged(videoSize: VideoSize) { updateVideoInfo(); matchDisplay() }
        override fun onPlayerError(error: PlaybackException) { onError(error) }
    }

    // ---------------- Infos vidéo, 4K / HDR ----------------
    private fun updateVideoInfo() {
        val f = exo.videoFormat
        val a = exo.audioFormat
        val parts = ArrayList<String>()
        var hdr = ""
        if (f != null && f.height > 0) {
            parts.add(when {
                f.height >= 2000 -> "4K"
                f.height >= 1000 -> "1080p"
                f.height >= 700 -> "720p"
                else -> "${f.height}p"
            })
            if (f.frameRate > 0) parts.add("${(f.frameRate * 100).roundToInt() / 100f} ips".replace(".0 ", " "))
            f.sampleMimeType?.let { parts.add(codecName(it)) }
            hdr = when {
                f.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION -> "Dolby Vision"
                f.colorInfo?.colorTransfer == C.COLOR_TRANSFER_ST2084 -> "HDR10"
                f.colorInfo?.colorTransfer == C.COLOR_TRANSFER_HLG -> "HLG"
                else -> ""
            }
        }
        if (a != null) {
            a.sampleMimeType?.let { parts.add(codecName(it)) }
            if (a.channelCount > 2) parts.add("${a.channelCount - 1}.1")
        }
        ui.videoInfo = parts.joinToString(" · ")
        ui.hdr = hdr
    }

    private fun codecName(m: String) = when (m) {
        MimeTypes.VIDEO_H264 -> "H.264"
        MimeTypes.VIDEO_H265 -> "HEVC"
        MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
        MimeTypes.VIDEO_AV1 -> "AV1"
        MimeTypes.VIDEO_VP9 -> "VP9"
        MimeTypes.VIDEO_DOLBY_VISION -> "Dolby Vision"
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_AC3 -> "Dolby Digital"
        MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Digital+"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD -> "DTS"
        MimeTypes.AUDIO_TRUEHD -> "Dolby TrueHD"
        MimeTypes.AUDIO_MPEG, MimeTypes.AUDIO_MPEG_L2 -> "MPEG"
        MimeTypes.AUDIO_OPUS -> "Opus"
        else -> m.substringAfter('/').uppercase(Locale.ROOT)
    }

    /**
     * Adapte l'écran de la télé à la vidéo : passe en 4K pour une vidéo 4K et
     * choisit la fréquence (24, 25, 50, 60 Hz…) qui évite les saccades.
     */
    private fun matchDisplay() {
        if (!Prefs.matchDisplay || Build.VERSION.SDK_INT < 23) return
        val f = exo.videoFormat ?: return
        if (f.width <= 0 || f.height <= 0) return
        @Suppress("DEPRECATION")
        val display = (if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay) ?: return
        val modes = display.supportedModes
        if (modes.isNullOrEmpty()) return
        val cur = display.mode
        val wantW = if (f.height >= 2000) maxOf(cur.physicalWidth, 3840) else cur.physicalWidth
        val sameRes = modes.filter { it.physicalWidth == wantW }.ifEmpty { modes.filter { it.physicalWidth == cur.physicalWidth } }
        if (sameRes.isEmpty()) return
        val fps = f.frameRate
        fun score(rate: Float): Float {
            if (fps <= 0f) return abs(rate - cur.refreshRate)
            val ratio = rate / fps
            val frac = abs(ratio - ratio.roundToInt())
            return if (frac < 0.012f) ratio.roundToInt().toFloat() else 1000f + abs(rate - cur.refreshRate)
        }
        val best = sameRes.minByOrNull { score(it.refreshRate) } ?: return
        if (best.modeId != cur.modeId && window.attributes.preferredDisplayModeId != best.modeId) {
            val lp = window.attributes
            lp.preferredDisplayModeId = best.modeId
            window.attributes = lp
        }
    }

    // ---------------- Erreurs et reconnexion ----------------
    private fun onError(e: PlaybackException) {
        handler.removeCallbacks(retry)
        val max = 6
        if (!Prefs.autoReconnect || retries >= max) {
            ui.message = PlayerFactory.explain(e.errorCode, e.errorCodeName) + "\nOK pour réessayer."
            retries = 0
            return
        }
        retries++
        ui.message = "Reconnexion… ($retries/$max)\n" + PlayerFactory.explain(e.errorCode, e.errorCodeName)
        val wait = if (e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            e.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) 2_000L * retries else 900L * retries
        handler.postDelayed(retry, wait.coerceAtMost(8_000L))
    }

    private fun flash(msg: String) {
        ui.message = msg
        handler.removeCallbacks(clearMessage)
        handler.postDelayed(clearMessage, 2_500)
    }

    // ---------------- Lecture ----------------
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
        ui.hdr = ""
        val item = list[idx]
        val resume = if (item.live) 0L else (item.resumeKey?.let { Prefs.position(it) } ?: 0L)
        exo.setMediaItem(PlayerFactory.item(item.url), if (resume > 5_000) resume else 0L)
        loadedIndex = idx
        exo.playbackParameters = PlaybackParameters(if (item.live) 1f else ui.speed)
        exo.prepare()
        if (resume > 5_000) {
            // On demande : reprendre où on s'était arrêté, ou recommencer ?
            exo.playWhenReady = false
            ui.resumeAt = resume
            openPanel(Panel.RESUME)
        } else {
            exo.playWhenReady = true
        }
        ui.isFav1 = item.favKey?.let { Prefs.isFavorite(it, 1) } ?: false
        ui.isFav2 = item.favKey?.let { Prefs.isFavorite(it, 2) } ?: false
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
        if (!::exo.isInitialized || items().isEmpty() || loadedIndex < 0) return
        if (ui.panel == Panel.RESUME) return
        val item = items().getOrNull(loadedIndex) ?: return
        val key = item.resumeKey ?: return
        if (item.live) return
        val pos = exo.currentPosition
        val dur = exo.duration
        val done = finished || (dur > 0 && pos > dur - 90_000)
        Prefs.savePosition(key, if (done) 0L else pos)
    }

    /** Bandeau d'infos seul (sans boutons) : ne bloque pas le zapping. */
    fun showInfo() {
        ui.info = true
        scheduleHide()
    }

    /** Barre de commandes avec boutons, navigable à la télécommande. */
    fun showControls(target: FocusTarget = FocusTarget.PLAY) {
        ui.info = true
        ui.controls = true
        ui.focusTarget = if (target == FocusTarget.NONE) FocusTarget.PLAY else target
        ui.focusTick++
        scheduleHide()
    }

    fun scheduleHide() {
        handler.removeCallbacks(hideControls)
        handler.postDelayed(hideControls, 5_000)
    }

    fun togglePlay() {
        if (exo.playbackState == Player.STATE_IDLE || (ui.message != null && retries == 0 && !ui.buffering && !exo.isPlaying)) {
            retries = 0; ui.message = null; retry.run(); return
        }
        exo.playWhenReady = !exo.playWhenReady
    }

    fun seekBy(ms: Long) {
        if (current().live) return
        val d = exo.duration
        var t = exo.currentPosition + ms
        if (d > 0) t = t.coerceIn(0, d - 1000)
        exo.seekTo(t.coerceAtLeast(0))
        ui.position = exo.currentPosition
        scheduleHide()
    }

    fun seekStep(repeat: Int): Long = when {
        repeat > 20 -> 120_000L
        repeat > 8 -> 60_000L
        repeat > 2 -> 30_000L
        else -> 10_000L
    }

    fun nextItem() { if (current().live) play(ui.index + 1) else if (ui.index < items().lastIndex) play(ui.index + 1) }
    fun prevItem() { if (current().live) play(ui.index - 1) else if (ui.index > 0) play(ui.index - 1) }
    fun lastChannel() { if (lastIndex >= 0) play(lastIndex) }

    // ---------------- Pistes, format, vitesse ----------------
    fun tracks(type: Int): List<TrackOpt> {
        val out = ArrayList<TrackOpt>()
        var n = 1
        for (g in exo.currentTracks.groups) {
            if (g.type != type) continue
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                val f = g.getTrackFormat(i)
                val lang = f.language?.takeIf { it != "und" }?.let {
                    Locale(it).getDisplayLanguage(Locale.FRANCE).replaceFirstChar { c -> c.uppercase() }
                }
                val name = f.label ?: lang ?: "Piste $n"
                val codec = f.sampleMimeType?.let { codecName(it) }.orEmpty()
                val ch = if (type == C.TRACK_TYPE_AUDIO && f.channelCount > 0) (if (f.channelCount > 2) " ${f.channelCount - 1}.1" else " stéréo") else ""
                out.add(TrackOpt(listOf(name, codec + ch).filter { it.isNotBlank() }.joinToString("  ·  "), g.isTrackSelected(i), g, i, type))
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

    fun toggleFavorite(list: Int) {
        val k = current().favKey ?: return
        val on = Prefs.toggleFavorite(k, list)
        if (list == 2) ui.isFav2 = on else ui.isFav1 = on
        flash(if (on) "Ajouté aux Favoris $list" else "Retiré des Favoris $list")
    }

    fun openPanel(p: Panel) { ui.panel = p; handler.removeCallbacks(hideControls) }

    fun closePanel() {
        if (ui.panel == Panel.RESUME) { chooseResume(true); return }
        ui.panel = Panel.NONE; showControls(FocusTarget.PLAY)
    }

    /** Reprendre là où on s'était arrêté (true) ou recommencer depuis le début (false). */
    fun chooseResume(resume: Boolean) {
        ui.panel = Panel.NONE
        if (!resume) exo.seekTo(0)
        exo.playWhenReady = true
        showInfo()
    }

    fun openFromPanel(i: Int) {
        ui.panel = Panel.NONE
        if (i != ui.index) play(i) else showInfo()
    }

    // ---------------- Télécommande ----------------
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (event.action == KeyEvent.ACTION_UP && consumedDown.remove(code)) return true

        // Un menu est ouvert : la télécommande navigue dedans.
        if (ui.panel != Panel.NONE) {
            if (code == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) closePanel()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
        if (event.action != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event)

        // Touches qui marchent toujours.
        val always = handleMediaKey(code)
        if (always) { consumedDown.add(code); return true }

        // La barre de commandes est visible : on navigue entre les boutons.
        if (ui.controls) {
            if (code == KeyEvent.KEYCODE_BACK) {
                ui.controls = false
                ui.info = false
                consumedDown.add(code)
                return true
            }
            scheduleHide()
            return super.dispatchKeyEvent(event)
        }

        val handled = handleHiddenKey(code, event.repeatCount)
        if (handled) consumedDown.add(code)
        return handled || super.dispatchKeyEvent(event)
    }

    private fun handleMediaKey(code: Int): Boolean {
        when (code) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                togglePlay(); showInfo()
            }
            KeyEvent.KEYCODE_CHANNEL_UP -> nextItem()
            KeyEvent.KEYCODE_CHANNEL_DOWN -> prevItem()
            KeyEvent.KEYCODE_MEDIA_NEXT -> nextItem()
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> prevItem()
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { seekBy(30_000); showInfo() }
            KeyEvent.KEYCODE_MEDIA_REWIND -> { seekBy(-30_000); showInfo() }
            KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_GUIDE -> showControls(FocusTarget.PLAY)
            KeyEvent.KEYCODE_CAPTIONS -> openPanel(Panel.SUBS)
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                if (!current().live) return false
                if (ui.digits.length < 5) ui.digits += (code - KeyEvent.KEYCODE_0).toString()
                handler.removeCallbacks(applyDigits)
                handler.postDelayed(applyDigits, 1_500)
            }
            else -> return false
        }
        return true
    }

    /** Barre cachée : raccourcis directs façon TiviMate / IBO. */
    private fun handleHiddenKey(code: Int, repeat: Int): Boolean {
        val live = current().live
        val zap = if (Prefs.reverseZap) 1 else -1
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> if (live) { if (repeat == 0) play(ui.index + zap) } else showControls(FocusTarget.PLAY)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (live) { if (repeat == 0) play(ui.index - zap) } else showControls(FocusTarget.PLAY)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (repeat > 0) return true
                when {
                    ui.message != null && !ui.buffering && !exo.isPlaying -> { retries = 0; ui.message = null; retry.run() }
                    live -> openPanel(Panel.CHANNELS)
                    else -> { togglePlay(); showControls(FocusTarget.PLAY) }
                }
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> if (live) { if (repeat == 0) lastChannel() } else { seekBy(-seekStep(repeat)); showControls(FocusTarget.SEEK) }
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (live) { if (repeat == 0) showControls(FocusTarget.PLAY) } else { seekBy(seekStep(repeat)); showControls(FocusTarget.SEEK) }
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SETTINGS -> showControls(FocusTarget.PLAY)
            KeyEvent.KEYCODE_BACK -> finish()
            else -> return false
        }
        return true
    }

    // ---------------- Cycle de vie ----------------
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
