package com.novaplay.iptv.data

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/** Essaie d'abord les adresses IPv4 : règle la plupart des soucis avec un VPN. */
private object Ipv4FirstDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> =
        Dns.SYSTEM.lookup(hostname).sortedBy { if (it is Inet4Address) 0 else 1 }
}

/** Connexion réseau unique de l'appli (liste des chaînes, vidéo, images). */
object Net {
    val userAgents = listOf(
        "VLC" to "VLC/3.0.20 LibVLC/3.0.20",
        "IPTV Smarters" to "IPTVSmartersPlayer",
        "Navigateur" to "Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36",
        "Z23" to "LecteurZ23/1.1 (Android TV)"
    )

    fun userAgent(): String = userAgents.getOrNull(Prefs.userAgent)?.second ?: userAgents[0].second

    @Volatile
    private var client: OkHttpClient? = null

    val http: OkHttpClient
        get() = client ?: synchronized(this) {
            client ?: OkHttpClient.Builder()
                .dns(Ipv4FirstDns)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)
                .addInterceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent()).build())
                }
                .build()
                .also { client = it }
        }

    /** Oublie les anciennes connexions (utile quand le VPN s'allume ou s'éteint). */
    fun resetConnections() {
        runCatching { client?.connectionPool?.evictAll() }
    }

    fun get(url: String): String {
        var last: Exception? = null
        repeat(2) { attempt ->
            try {
                Net.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) throw IllegalStateException("Erreur serveur (${r.code})")
                    return r.body?.string() ?: ""
                }
            } catch (e: IOException) {
                last = e
                resetConnections()
                if (attempt == 0) Thread.sleep(600)
            }
        }
        throw IllegalStateException("Serveur injoignable : ${last?.message ?: "vérifie ta connexion ou ton VPN"}")
    }
}
