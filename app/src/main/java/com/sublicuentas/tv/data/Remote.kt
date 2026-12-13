package com.sublicuentas.tv.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** Lo que la app le pide a Sublichat HQ: lista de DNS y tendencias del día. */
object Remote {
    const val BASE = "https://sublichat.capuchino.lat"
    const val APP_KEY = "SUBLITV-HN-2026-DNS"

    /** Respaldo si Sublichat no responde (mismas URLs que Bodega → URLs TV Digital). */
    val FALLBACK_DNS = listOf(
        "http://latgt.com:8080",
        "http://enlatv.com",
        "http://liontv.es:80",
        "http://smarterstv99.dyndns.tv:25461",
        "http://latinostream.xyz:80"
    )

    fun dnsList(deviceId: String): List<String> {
        val txt = Xtream.getText("$BASE/api/iptv-dns?id=$deviceId", 6000, 6000, mapOf("X-App-Key" to APP_KEY)) ?: return emptyList()
        return try {
            val arr = JSONArray(txt.trim())
            (0 until arr.length()).map { arr.optString(it) }.filter { it.startsWith("http") }
        } catch (_: Exception) { emptyList() }
    }

    data class TrendRaw(
        val tmdb: Int, val title: String, val original: String, val year: String,
        val genres: List<String>, val rating: Double, val overview: String, val poster: String, val backdrop: String
    )

    data class Trending(val movies: List<TrendRaw>, val series: List<TrendRaw>)

    fun trending(): Trending? {
        val txt = Xtream.getText("$BASE/api/tv-inicio", 8000, 15000, mapOf("X-App-Key" to APP_KEY)) ?: return null
        return try {
            val o = JSONObject(txt)
            fun list(key: String): List<TrendRaw> {
                val arr = o.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    val x = arr.optJSONObject(i) ?: return@mapNotNull null
                    val g = x.optJSONArray("generos")
                    TrendRaw(
                        x.optInt("tmdb"), x.optString("titulo"), x.optString("original"), x.optString("anio"),
                        if (g == null) emptyList() else (0 until g.length()).map { g.optString(it) },
                        x.optDouble("puntuacion", 0.0), x.optString("sinopsis"), x.optString("poster"), x.optString("fondo")
                    )
                }
            }
            Trending(list("peliculas"), list("series"))
        } catch (_: Exception) { null }
    }

    // ------------------------------------------------------------------ cruce de títulos
    private val ruido = Regex("""\[[^\]]*\]|\([^)]*\)|\b(4k|uhd|fhd|hd|sd|lat|latino|cast|castellano|sub|subtitulado|esp|es|en|multi|dual)\b""")

    /** "ES | Spider-Man: Un nuevo día (2026) [4K]" → "spider man un nuevo dia" */
    fun norm(s: String): String {
        var t = s.lowercase()
        val bar = t.indexOf('|')
        if (bar in 0..6) t = t.substring(bar + 1)
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        t = t.replace(ruido, " ").replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")
        return t
    }
}
