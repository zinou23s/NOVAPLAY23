package com.novaplay.iptv.data

data class Account(
    val type: String,
    val server: String = "",
    val user: String = "",
    val pass: String = "",
    val m3u: String = "",
    /** Identifiant interne de la playlist ("" = la toute première, créée avant la v1.3). */
    val id: String = "",
    /** Nom affiché (ex. « Serveur 1 »). */
    val name: String = ""
) {
    /** Petit texte pour reconnaître le serveur. */
    val host: String
        get() = (if (type == XTREAM) server else m3u)
            .substringAfter("://").substringBefore("/").substringBefore("?")

    companion object {
        const val XTREAM = "xtream"
        const val M3U = "m3u"
    }
}

data class Category(val id: String, val name: String)

data class Channel(
    val id: String,
    val num: Int,
    val name: String,
    val logo: String?,
    val categoryId: String,
    val url: String,
    val streamId: String?
) {
    val key get() = "live:$id"
}

data class Movie(
    val id: String,
    val name: String,
    val poster: String?,
    val categoryId: String,
    val url: String,
    val rating: String,
    val added: Long = 0L
) {
    val key get() = "vod:$id"
}

data class Series(
    val id: String,
    val name: String,
    val cover: String?,
    val categoryId: String,
    val plot: String,
    val rating: String,
    val added: Long = 0L
)

data class Episode(
    val id: String,
    val title: String,
    val season: Int,
    val num: Int,
    val url: String,
    val image: String?
)

data class EpgItem(val title: String, val start: Long, val end: Long, val desc: String)

/** Element passé au lecteur. */
data class PlayItem(
    val title: String,
    val subtitle: String,
    val url: String,
    val logo: String?,
    val live: Boolean,
    val num: Int = 0,
    val streamId: String? = null,
    val favKey: String? = null,
    val resumeKey: String? = null
)

/** File de lecture partagée entre l'écran de liste et le lecteur. */
object PlayQueue {
    var items: List<PlayItem> = emptyList()
    var index: Int = 0
}
