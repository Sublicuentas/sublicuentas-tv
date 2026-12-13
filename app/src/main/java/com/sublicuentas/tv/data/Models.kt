package com.sublicuentas.tv.data

/** Cuenta IPTV (línea Xtream). server vacío = probar la lista de Sublichat. */
data class Account(
    val id: String,
    val name: String,
    val username: String,
    val password: String,
    val server: String = ""
)

/** Perfil dentro de la app (cada uno con sus favoritos, historial y PIN opcional). */
data class Profile(
    val id: String,
    val name: String,
    val avatar: String,
    val color: Long,
    val kids: Boolean = false,
    val pin: String = ""
)

data class Category(val id: String, val name: String)

data class LiveChannel(
    val id: Int,
    val num: Int,
    val name: String,
    val icon: String,
    val categoryId: String
)

data class Movie(
    val id: Int,
    val name: String,
    val icon: String,
    val rating: Double,
    val added: Long,
    val categoryId: String,
    val ext: String,
    val tmdb: Int
)

data class Series(
    val id: Int,
    val name: String,
    val cover: String,
    val rating: Double,
    val modified: Long,
    val categoryId: String,
    val plot: String,
    val genre: String,
    val year: String,
    val tmdb: Int
)

data class Episode(
    val id: String,
    val season: Int,
    val num: Int,
    val title: String,
    val ext: String,
    val image: String,
    val plot: String,
    val durationSecs: Int
)

data class SeriesInfo(
    val plot: String,
    val genre: String,
    val year: String,
    val backdrop: String,
    val cast: String,
    val seasons: List<Int>,
    val episodes: List<Episode>
)

data class MovieInfo(
    val plot: String,
    val genre: String,
    val year: String,
    val backdrop: String,
    val cast: String,
    val director: String,
    val durationSecs: Int,
    val trailer: String
)

/** Título en tendencia (TMDB vía Sublichat) ya cruzado con el catálogo. */
data class TrendItem(
    val rank: Int,
    val tmdb: Int,
    val title: String,
    val year: String,
    val genres: List<String>,
    val rating: Double,
    val overview: String,
    val poster: String,
    val backdrop: String,
    val movie: Movie? = null,
    val series: Series? = null
)

/** Qué se va a reproducir. */
data class PlayItem(
    val key: String,          // "live:12", "vod:345", "ep:678"
    val title: String,
    val subtitle: String,
    val url: String,
    val altUrl: String = "",
    val isLive: Boolean,
    val image: String = "",
    val startMs: Long = 0L,
    val nextEpisode: PlayItem? = null
)

data class Catalog(
    val liveCats: List<Category> = emptyList(),
    val live: List<LiveChannel> = emptyList(),
    val vodCats: List<Category> = emptyList(),
    val movies: List<Movie> = emptyList(),
    val seriesCats: List<Category> = emptyList(),
    val series: List<Series> = emptyList()
)

data class Progress(val posMs: Long, val durMs: Long, val at: Long, val title: String, val image: String)
