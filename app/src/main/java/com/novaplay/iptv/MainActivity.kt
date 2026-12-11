package com.novaplay.iptv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.novaplay.iptv.data.PlayItem
import com.novaplay.iptv.data.PlayQueue
import com.novaplay.iptv.data.Prefs
import com.novaplay.iptv.data.Series
import com.novaplay.iptv.player.PlayerActivity
import com.novaplay.iptv.ui.HomeScreen
import com.novaplay.iptv.ui.LiveScreen
import com.novaplay.iptv.ui.LoginScreen
import com.novaplay.iptv.ui.NovaTheme
import com.novaplay.iptv.ui.Pal
import com.novaplay.iptv.ui.PlaylistsScreen
import com.novaplay.iptv.ui.SearchScreen
import com.novaplay.iptv.ui.SeriesScreen
import com.novaplay.iptv.ui.SettingsScreen
import com.novaplay.iptv.ui.SplashScreen
import com.novaplay.iptv.ui.VodScreen

sealed class Screen {
    data object Splash : Screen()
    data object Login : Screen()
    data object Home : Screen()
    data class Live(val favoritesFirst: Boolean = false) : Screen()
    data class Vod(val series: Boolean) : Screen()
    data class SeriesDetail(val series: Series) : Screen()
    data object Settings : Screen()
    data object Playlists : Screen()
    data object Search : Screen()
    data object AddPlaylist : Screen()
}

class Nav(start: Screen) {
    val stack = mutableStateListOf(start)
    fun go(s: Screen) { stack.add(s) }
    fun replaceAll(s: Screen) { stack.clear(); stack.add(s) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
}

fun Context.play(items: List<PlayItem>, index: Int) {
    if (items.isEmpty()) return
    // Une seule connexion à la fois : on coupe l'aperçu avant d'ouvrir le lecteur.
    com.novaplay.iptv.player.PreviewHolder.stop()
    PlayQueue.items = items
    PlayQueue.index = index.coerceIn(0, items.lastIndex)
    startActivity(Intent(this, PlayerActivity::class.java))
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        val logged = Prefs.account != null
        setContent {
            NovaTheme { App(if (logged) Screen.Splash else Screen.Login) }
        }
    }
}

@Composable
fun App(start: Screen) {
    val nav = remember { Nav(start) }
    BackHandler(enabled = nav.stack.size > 1) { nav.back() }
    Box(Modifier.fillMaxSize().background(Pal.bg)) {
        when (val s = nav.stack.last()) {
            Screen.Splash -> SplashScreen(
                onOk = { nav.replaceAll(Screen.Home) },
                onFail = { nav.replaceAll(if (Prefs.accounts.isEmpty()) Screen.Login else Screen.Playlists) }
            )
            Screen.Login -> LoginScreen(onOk = { nav.replaceAll(Screen.Home) })
            Screen.Home -> HomeScreen(nav)
            is Screen.Live -> LiveScreen(s.favoritesFirst)
            is Screen.Vod -> VodScreen(s.series, nav)
            is Screen.SeriesDetail -> SeriesScreen(s.series)
            Screen.Settings -> SettingsScreen(onPlaylists = { nav.go(Screen.Playlists) })
            Screen.Search -> SearchScreen(nav)
            Screen.Playlists -> PlaylistsScreen(
                onSwitch = { nav.replaceAll(Screen.Splash) },
                onAdd = { nav.go(Screen.AddPlaylist) }
            )
            Screen.AddPlaylist -> LoginScreen(onOk = { nav.replaceAll(Screen.Home) }, onCancel = { nav.back() })
        }
    }
}
