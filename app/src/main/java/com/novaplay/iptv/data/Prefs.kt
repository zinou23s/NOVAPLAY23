package com.novaplay.iptv.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        if (!::sp.isInitialized) sp = ctx.applicationContext.getSharedPreferences("novaplay", Context.MODE_PRIVATE)
    }

    var account: Account?
        get() {
            val t = sp.getString("acc_type", null) ?: return null
            return Account(
                type = t,
                server = sp.getString("acc_server", "") ?: "",
                user = sp.getString("acc_user", "") ?: "",
                pass = sp.getString("acc_pass", "") ?: "",
                m3u = sp.getString("acc_m3u", "") ?: ""
            )
        }
        set(v) {
            val e = sp.edit()
            if (v == null) {
                e.remove("acc_type").remove("acc_server").remove("acc_user").remove("acc_pass").remove("acc_m3u")
            } else {
                e.putString("acc_type", v.type).putString("acc_server", v.server).putString("acc_user", v.user)
                    .putString("acc_pass", v.pass).putString("acc_m3u", v.m3u)
            }
            e.apply()
        }

    // ---- Favoris ----
    fun favorites(): Set<String> = sp.getStringSet("favs", emptySet())?.toSet() ?: emptySet()
    fun isFavorite(key: String) = favorites().contains(key)
    fun toggleFavorite(key: String): Boolean {
        val s = favorites().toMutableSet()
        val now = if (s.contains(key)) { s.remove(key); false } else { s.add(key); true }
        sp.edit().putStringSet("favs", s).apply()
        return now
    }

    // ---- Chaînes récentes ----
    fun recents(): List<String> {
        val arr = runCatching { JSONArray(sp.getString("recents", "[]")) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).map { arr.optString(it) }
    }
    fun addRecent(key: String) {
        val l = recents().toMutableList()
        l.remove(key); l.add(0, key)
        val arr = JSONArray(); l.take(30).forEach { arr.put(it) }
        sp.edit().putString("recents", arr.toString()).apply()
    }

    // ---- Reprise films / épisodes ----
    fun position(key: String): Long = sp.getLong("pos_$key", 0L)
    fun savePosition(key: String, pos: Long) { sp.edit().putLong("pos_$key", pos).apply() }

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
