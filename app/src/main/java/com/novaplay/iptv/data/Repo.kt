package com.novaplay.iptv.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val USER_AGENT = "NovaPlay/1.0 (Linux; Android)"

private fun JSONObject.str(k: String): String {
    val v = opt(k)
    return if (v == null || v == JSONObject.NULL) "" else v.toString()
}

object Repo {
    var account: Account? = null
        private set
    var expiry: String = ""
        private set

    var liveCats: List<Category> = emptyList(); private set
    var channels: List<Channel> = emptyList(); private set
    var movieCats: List<Category> = emptyList(); private set
    var movies: List<Movie> = emptyList(); private set
    var seriesCats: List<Category> = emptyList(); private set
    var series: List<Series> = emptyList(); private set

    private var liveLoaded = false
    private var moviesLoaded = false
    private var seriesLoaded = false
    private val epgCache = HashMap<String, Pair<Long, List<EpgItem>>>()

    fun reset() {
        liveCats = emptyList(); channels = emptyList()
        movieCats = emptyList(); movies = emptyList()
        seriesCats = emptyList(); series = emptyList()
        liveLoaded = false; moviesLoaded = false; seriesLoaded = false
        epgCache.clear()
    }

    // ---------------- Réseau ----------------
    private fun base(): String {
        val s = account!!.server.trim().trimEnd('/')
        return if (s.startsWith("http://") || s.startsWith("https://")) s else "http://$s"
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun api(action: String? = null, extra: String = ""): String {
        val a = account!!
        val sb = StringBuilder("${base()}/player_api.php?username=${enc(a.user)}&password=${enc(a.pass)}")
        if (action != null) sb.append("&action=").append(action)
        sb.append(extra)
        return sb.toString()
    }

    fun http(url: String): String {
        var u = url
        var redirects = 0
        while (true) {
            val c = URL(u).openConnection() as HttpURLConnection
            c.connectTimeout = 15000
            c.readTimeout = 60000
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", USER_AGENT)
            val code = c.responseCode
            if (code in 300..399 && redirects < 5) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc == null) throw IllegalStateException("Redirection invalide")
                u = URL(URL(u), loc).toString()
                redirects++
                continue
            }
            if (code !in 200..299) {
                c.disconnect()
                throw IllegalStateException("Erreur serveur ($code)")
            }
            val body = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            c.disconnect()
            return body
        }
    }

    // ---------------- Connexion ----------------
    suspend fun login(a: Account) = withContext(Dispatchers.IO) {
        reset()
        account = a
        if (a.type == Account.XTREAM) {
            val j = JSONObject(http(api()))
            val ui = j.optJSONObject("user_info") ?: throw IllegalStateException("Réponse invalide du serveur")
            if (ui.optInt("auth", 0) != 1) throw IllegalStateException("Identifiants refusés")
            val exp = ui.str("exp_date").toLongOrNull()
            expiry = if (exp == null || exp == 0L) "Abonnement illimité"
            else "Expire le " + SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(exp * 1000))
        } else {
            loadM3u()
            expiry = "Playlist M3U"
        }
        Unit
    }

    private fun cats(url: String): List<Category> {
        val arr = JSONArray(http(url))
        val out = ArrayList<Category>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Category(o.str("category_id"), o.str("category_name")))
        }
        return out
    }

    // ---------------- Direct ----------------
    suspend fun loadLive() = withContext(Dispatchers.IO) {
        if (liveLoaded) return@withContext
        val a = account ?: throw IllegalStateException("Aucun compte")
        if (a.type == Account.XTREAM) {
            liveCats = cats(api("get_live_categories"))
            val arr = JSONArray(http(api("get_live_streams")))
            val ext = if (Prefs.liveHls) "m3u8" else "ts"
            val list = ArrayList<Channel>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.str("stream_id")
                list.add(
                    Channel(
                        id = id,
                        num = o.str("num").toIntOrNull() ?: (i + 1),
                        name = o.str("name"),
                        logo = o.str("stream_icon").ifBlank { null },
                        categoryId = o.str("category_id"),
                        url = "${base()}/live/${a.user}/${a.pass}/$id.$ext",
                        streamId = id
                    )
                )
            }
            channels = list
        }
        liveLoaded = true
        Unit
    }

    // ---------------- Films ----------------
    suspend fun loadMovies() = withContext(Dispatchers.IO) {
        if (moviesLoaded) return@withContext
        val a = account ?: throw IllegalStateException("Aucun compte")
        if (a.type == Account.XTREAM) {
            movieCats = cats(api("get_vod_categories"))
            val arr = JSONArray(http(api("get_vod_streams")))
            val list = ArrayList<Movie>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.str("stream_id")
                val ext = o.str("container_extension").ifBlank { "mp4" }
                list.add(
                    Movie(
                        id = id,
                        name = o.str("name"),
                        poster = o.str("stream_icon").ifBlank { null },
                        categoryId = o.str("category_id"),
                        url = "${base()}/movie/${a.user}/${a.pass}/$id.$ext",
                        rating = o.str("rating")
                    )
                )
            }
            movies = list
        }
        moviesLoaded = true
        Unit
    }

    // ---------------- Séries ----------------
    suspend fun loadSeries() = withContext(Dispatchers.IO) {
        if (seriesLoaded) return@withContext
        val a = account ?: throw IllegalStateException("Aucun compte")
        if (a.type == Account.XTREAM) {
            seriesCats = cats(api("get_series_categories"))
            val arr = JSONArray(http(api("get_series")))
            val list = ArrayList<Series>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    Series(
                        id = o.str("series_id"),
                        name = o.str("name"),
                        cover = o.str("cover").ifBlank { null },
                        categoryId = o.str("category_id"),
                        plot = o.str("plot"),
                        rating = o.str("rating")
                    )
                )
            }
            series = list
        }
        seriesLoaded = true
        Unit
    }

    suspend fun seriesInfo(s: Series): Map<Int, List<Episode>> = withContext(Dispatchers.IO) {
        val a = account ?: return@withContext emptyMap()
        val j = JSONObject(http(api("get_series_info", "&series_id=${s.id}")))
        val eps = j.optJSONObject("episodes") ?: return@withContext emptyMap()
        val out = sortedMapOf<Int, List<Episode>>()
        for (k in eps.keys()) {
            val season = k.toIntOrNull() ?: continue
            val arr = eps.optJSONArray(k) ?: continue
            val list = ArrayList<Episode>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.str("id")
                val ext = o.str("container_extension").ifBlank { "mp4" }
                list.add(
                    Episode(
                        id = id,
                        title = o.str("title"),
                        season = season,
                        num = o.str("episode_num").toIntOrNull() ?: (i + 1),
                        url = "${base()}/series/${a.user}/${a.pass}/$id.$ext",
                        image = o.optJSONObject("info")?.str("movie_image")?.ifBlank { null }
                    )
                )
            }
            out[season] = list.sortedBy { it.num }
        }
        out
    }

    // ---------------- Guide (EPG court) ----------------
    suspend fun shortEpg(streamId: String?): List<EpgItem> = withContext(Dispatchers.IO) {
        val a = account
        if (a == null || a.type != Account.XTREAM || streamId == null) return@withContext emptyList()
        val now = System.currentTimeMillis()
        epgCache[streamId]?.let { (t, l) -> if (now - t < 5 * 60_000) return@withContext l.filter { it.end > now } }
        val list = runCatching {
            val arr = JSONObject(http(api("get_short_epg", "&stream_id=$streamId&limit=6"))).optJSONArray("epg_listings")
            val out = ArrayList<EpgItem>()
            if (arr != null) for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    EpgItem(
                        title = b64(o.str("title")),
                        start = (o.str("start_timestamp").toLongOrNull() ?: 0L) * 1000,
                        end = (o.str("stop_timestamp").toLongOrNull() ?: 0L) * 1000,
                        desc = b64(o.str("description"))
                    )
                )
            }
            out.filter { it.end > now }
        }.getOrDefault(emptyList())
        epgCache[streamId] = now to list
        list
    }

    private fun b64(s: String): String =
        runCatching { String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8) }.getOrDefault(s)

    // ---------------- Playlist M3U ----------------
    private val attrRegex = HashMap<String, Regex>()
    private fun attr(line: String, key: String): String? {
        val r = attrRegex.getOrPut(key) { Regex("$key=\"([^\"]*)\"") }
        return r.find(line)?.groupValues?.get(1)?.ifBlank { null }
    }

    private fun loadM3u() {
        val text = http(account!!.m3u.trim())
        if (!text.trimStart().startsWith("#EXTM3U")) throw IllegalStateException("Ce lien n'est pas une playlist M3U")
        val liveGroups = LinkedHashMap<String, Category>()
        val movieGroups = LinkedHashMap<String, Category>()
        val ch = ArrayList<Channel>()
        val mv = ArrayList<Movie>()
        var extinf: String? = null
        var n = 0
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF")) { extinf = line; continue }
            if (line.isEmpty() || line.startsWith("#")) continue
            val inf = extinf ?: continue
            val comma = inf.indexOf(',', inf.lastIndexOf('"').coerceAtLeast(0))
            val name = (if (comma >= 0) inf.substring(comma + 1).trim() else "").ifEmpty { attr(inf, "tvg-name") ?: "Sans nom" }
            val group = attr(inf, "group-title") ?: "Sans groupe"
            val logo = attr(inf, "tvg-logo")
            if (line.contains("/movie/")) {
                val cat = movieGroups.getOrPut(group) { Category("m${movieGroups.size}", group) }
                mv.add(Movie("m3u${mv.size}", name, logo, cat.id, line, ""))
            } else {
                val cat = liveGroups.getOrPut(group) { Category("g${liveGroups.size}", group) }
                n++
                ch.add(Channel("m3u$n", n, name, logo, cat.id, line, null))
            }
            extinf = null
        }
        liveCats = liveGroups.values.toList(); channels = ch
        movieCats = movieGroups.values.toList(); movies = mv
        liveLoaded = true; moviesLoaded = true; seriesLoaded = true
    }
}
