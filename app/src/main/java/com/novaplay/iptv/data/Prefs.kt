package com.novaplay.iptv.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        if (!::sp.isInitialized) sp = ctx.applicationContext.getSharedPreferences("novaplay", Context.MODE_PRIVATE)
    }

    // ---- Playlists (plusieurs serveurs) ----
    private fun Account.toJson() = org.json.JSONObject()
        .put("id", id).put("name", name).put("type", type).put("server", server)
        .put("user", user).put("pass", pass).put("m3u", m3u)

    private fun accFromJson(o: org.json.JSONObject) = Account(
        type = o.optString("type", Account.XTREAM), server = o.optString("server"), user = o.optString("user"),
        pass = o.optString("pass"), m3u = o.optString("m3u"), id = o.optString("id"), name = o.optString("name")
    )

    /** Toutes les playlists enregistrées. */
    var accounts: List<Account>
        get() {
            val raw = sp.getString("accounts", null)
            if (raw == null) {
                // Ancienne version : un seul compte enregistré à part, on le reprend.
                val t = sp.getString("acc_type", null) ?: return emptyList()
                return listOf(
                    Account(
                        type = t,
                        server = sp.getString("acc_server", "") ?: "",
                        user = sp.getString("acc_user", "") ?: "",
                        pass = sp.getString("acc_pass", "") ?: "",
                        m3u = sp.getString("acc_m3u", "") ?: "",
                        id = "", name = "Ma playlist"
                    )
                )
            }
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::accFromJson) }
        }
        set(v) {
            val arr = JSONArray(); v.forEach { arr.put(it.toJson()) }
            sp.edit().putString("accounts", arr.toString()).apply()
        }

    var activeId: String
        get() = sp.getString("active_id", "") ?: ""
        set(v) { sp.edit().putString("active_id", v).apply() }

    /** Playlist en cours d'utilisation. */
    val account: Account?
        get() = accounts.let { l -> l.firstOrNull { it.id == activeId } ?: l.firstOrNull() }

    /** Ajoute (ou met à jour) une playlist et la rend active. */
    fun saveAccount(a: Account): Account {
        val list = accounts.toMutableList()
        val withId = a
        val i = list.indexOfFirst { it.id == withId.id }
        if (i >= 0) list[i] = withId else list.add(withId)
        accounts = list
        activeId = withId.id
        return withId
    }

    fun newId(): String = java.lang.Long.toString(System.currentTimeMillis(), 36)

    fun deleteAccount(id: String) {
        val list = accounts.filter { it.id != id }
        accounts = list
        if (activeId == id) activeId = list.firstOrNull()?.id ?: ""
    }

    /** Suffixe propre à la playlist active : chaque serveur garde ses favoris, récents et reprises. */
    private val sfx: String
        get() = account?.id?.takeIf { it.isNotEmpty() }?.let { "_$it" } ?: ""

    // ---- Favoris ----
    /** Deux listes de favoris par playlist : 1 et 2. */
    private fun favName(list: Int) = (if (list == 2) "favs2" else "favs") + sfx
    fun favorites(list: Int = 1): Set<String> = sp.getStringSet(favName(list), emptySet())?.toSet() ?: emptySet()
    fun isFavorite(key: String, list: Int = 1) = favorites(list).contains(key)
    fun toggleFavorite(key: String, list: Int = 1): Boolean {
        val s = favorites(list).toMutableSet()
        val now = if (s.contains(key)) { s.remove(key); false } else { s.add(key); true }
        sp.edit().putStringSet(favName(list), s).apply()
        return now
    }

    // ---- Chaînes récentes ----
    fun recents(): List<String> {
        val arr = runCatching { JSONArray(sp.getString("recents$sfx", "[]")) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).map { arr.optString(it) }
    }
    fun addRecent(key: String) {
        val l = recents().toMutableList()
        l.remove(key); l.add(0, key)
        val arr = JSONArray(); l.take(30).forEach { arr.put(it) }
        sp.edit().putString("recents$sfx", arr.toString()).apply()
    }

    // ---- Reprise films / épisodes ----
    fun position(key: String): Long = sp.getLong("pos$sfx" + "_$key", 0L)
    fun savePosition(key: String, pos: Long) { sp.edit().putLong("pos$sfx" + "_$key", pos).apply() }

    // ---- Réglages ----
    /** 0 = faible (zapping rapide), 1 = moyenne, 2 = élevée (connexion instable) */
    var buffer: Int
        get() = sp.getInt("buffer", 1)
        set(v) { sp.edit().putInt("buffer", v).apply() }
    var liveHls: Boolean
        get() = sp.getBoolean("live_hls", false)
        set(v) { sp.edit().putBoolean("live_hls", v).apply() }
    var autoReconnect: Boolean
        get() = sp.getBoolean("auto_reconnect", true)
        set(v) { sp.edit().putBoolean("auto_reconnect", v).apply() }
    var reverseZap: Boolean
        get() = sp.getBoolean("reverse_zap", false)
        set(v) { sp.edit().putBoolean("reverse_zap", v).apply() }
    /** Identité envoyée au serveur (voir Net.userAgents). */
    var userAgent: Int
        get() = sp.getInt("user_agent", 0)
        set(v) { sp.edit().putInt("user_agent", v).apply() }
    /** Aperçu vidéo dans la liste des chaînes. */
    var livePreview: Boolean
        get() = sp.getBoolean("live_preview", true)
        set(v) { sp.edit().putBoolean("live_preview", v).apply() }
    /** Adapter l'écran à la vidéo (4K, fréquence d'images). */
    var matchDisplay: Boolean
        get() = sp.getBoolean("match_display", true)
        set(v) { sp.edit().putBoolean("match_display", v).apply() }
    /** Format d'image (voir PlayerActivity.aspects). */
    var aspect: Int
        get() = sp.getInt("aspect", 0)
        set(v) { sp.edit().putInt("aspect", v).apply() }
}
