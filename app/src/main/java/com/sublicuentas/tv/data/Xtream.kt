package com.sublicuentas.tv.data

import android.util.JsonReader
import android.util.JsonToken
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

/** Cliente Xtream Codes: autenticación, DNS en paralelo, catálogos con caché en disco. */
object Xtream {
    const val UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36"

    // ------------------------------------------------------------------ HTTP
    fun open(url: String, connectMs: Int = 8000, readMs: Int = 30000, headers: Map<String, String> = emptyMap()): HttpURLConnection {
        var current = url
        repeat(5) {
            val c = URL(current).openConnection() as HttpURLConnection
            c.connectTimeout = connectMs
            c.readTimeout = readMs
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept-Encoding", "gzip")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirección sin destino")
                current = URL(URL(current), loc).toString()
            } else {
                return c
            }
        }
        throw IllegalStateException("Demasiadas redirecciones")
    }

    fun body(c: HttpURLConnection): InputStream {
        val raw = if (c.responseCode >= 400) (c.errorStream ?: c.inputStream) else c.inputStream
        return if ("gzip".equals(c.contentEncoding, ignoreCase = true)) GZIPInputStream(raw) else raw
    }

    fun getText(url: String, connectMs: Int = 8000, readMs: Int = 20000, headers: Map<String, String> = emptyMap()): String? = try {
        val c = open(url, connectMs, readMs, headers)
        if (c.responseCode !in 200..299) { c.disconnect(); null }
        else body(c).use { it.readBytes().toString(Charsets.UTF_8) }.also { c.disconnect() }
    } catch (_: Exception) { null }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun clean(dns: String): String {
        var s = dns.trim().replace(" ", "")
        val i = s.indexOf("/player_api")
        if (i > 0) s = s.substring(0, i)
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
        return s.trimEnd('/')
    }

    fun api(dns: String, acc: Account, action: String = "", extra: String = ""): String =
        "${clean(dns)}/player_api.php?username=${enc(acc.username)}&password=${enc(acc.password)}" +
            (if (action.isNotEmpty()) "&action=$action" else "") + extra

    // ------------------------------------------------------------------ autenticación
    data class AuthInfo(val ok: Boolean, val expires: Long, val maxConnections: Int, val status: String)

    fun auth(dns: String, acc: Account, timeoutMs: Int = 7000): AuthInfo? {
        val txt = getText(api(dns, acc), timeoutMs, timeoutMs) ?: return null
        return try {
            val o = JSONObject(txt)
            val ui = o.optJSONObject("user_info") ?: return null
            val ok = ui.optString("auth") == "1" || ui.optInt("auth", 0) == 1
            AuthInfo(ok, ui.optString("exp_date").toLongOrNull() ?: 0L,
                ui.optString("max_connections").toIntOrNull() ?: 1, ui.optString("status"))
        } catch (_: Exception) { null }
    }

    /**
     * Busca el servidor que acepta la cuenta. Primero el que ya funcionó; si no responde,
     * prueba TODOS a la vez y se queda con el primero que conteste bien (no uno por uno).
     */
    suspend fun resolveDns(acc: Account, candidates: List<String>, remembered: String): Pair<String, AuthInfo>? =
        withContext(Dispatchers.IO) {
            if (acc.server.isNotBlank()) {
                val a = auth(acc.server, acc, 10000)
                return@withContext if (a != null && a.ok) clean(acc.server) to a else null
            }
            if (remembered.isNotBlank()) {
                val a = auth(remembered, acc, 6000)
                if (a != null && a.ok) return@withContext clean(remembered) to a
            }
            val list = candidates.map { clean(it) }.distinct().filter { it != clean(remembered) || remembered.isBlank() }
            if (list.isEmpty()) return@withContext null
            coroutineScope {
                val result = CompletableDeferred<Pair<String, AuthInfo>?>()
                val jobs = list.map { dns ->
                    launch(Dispatchers.IO) {
                        val a = auth(dns, acc, 9000)
                        if (a != null && a.ok) result.complete(dns to a)
                    }
                }
                launch { jobs.joinAll(); result.complete(null) }
                val r = withTimeoutOrNull(15000) { result.await() }
                coroutineContext.cancelChildren()
                r
            }
        }

    // ------------------------------------------------------------------ descarga con caché
    fun download(url: String, dest: File): Boolean = try {
        val c = open(url, 10000, 90000)
        if (c.responseCode !in 200..299) { c.disconnect(); false }
        else {
            val tmp = File(dest.parentFile, dest.name + ".tmp")
            body(c).use { input -> tmp.outputStream().use { input.copyTo(it, 64 * 1024) } }
            c.disconnect()
            tmp.length() > 2 && tmp.renameTo(dest)
        }
    } catch (_: Exception) { false }

    // ------------------------------------------------------------------ lectura rápida de JSON (streaming)
    private fun JsonReader.anyString(): String? = when (peek()) {
        JsonToken.NULL -> { nextNull(); null }
        JsonToken.STRING, JsonToken.NUMBER -> nextString()
        JsonToken.BOOLEAN -> nextBoolean().toString()
        else -> { skipValue(); null }
    }

    private inline fun readArrayOfObjects(file: File, crossinline onObj: (Map<String, String>) -> Unit) {
        if (!file.exists()) return
        try {
            JsonReader(InputStreamReader(file.inputStream().buffered(64 * 1024), Charsets.UTF_8)).use { r ->
                r.isLenient = true
                if (r.peek() != JsonToken.BEGIN_ARRAY) return
                r.beginArray()
                val m = HashMap<String, String>(24)
                while (r.hasNext()) {
                    if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue }
                    m.clear()
                    r.beginObject()
                    while (r.hasNext()) {
                        val k = r.nextName()
                        val v = r.anyString()
                        if (v != null) m[k] = v
                    }
                    r.endObject()
                    onObj(m)
                }
                r.endArray()
            }
        } catch (_: Exception) { }
    }

    private fun String?.int(): Int = this?.toDoubleOrNull()?.toInt() ?: 0
    private fun String?.long(): Long = this?.toDoubleOrNull()?.toLong() ?: 0L
    private fun String?.dbl(): Double = this?.toDoubleOrNull() ?: 0.0

    fun parseCategories(file: File): List<Category> {
        val out = ArrayList<Category>()
        readArrayOfObjects(file) { m ->
            val id = m["category_id"] ?: return@readArrayOfObjects
            out.add(Category(id, (m["category_name"] ?: "").trim()))
        }
        return out.distinctBy { it.id }
    }

    fun parseLive(file: File): List<LiveChannel> {
        val out = ArrayList<LiveChannel>(4096)
        readArrayOfObjects(file) { m ->
            val id = m["stream_id"].int()
            if (id > 0) out.add(LiveChannel(id, m["num"].int(), (m["name"] ?: "").trim(), m["stream_icon"] ?: "", m["category_id"] ?: ""))
        }
        return out.distinctBy { it.id }
    }

    fun parseMovies(file: File): List<Movie> {
        val out = ArrayList<Movie>(32768)
        readArrayOfObjects(file) { m ->
            val id = m["stream_id"].int()
            if (id > 0) out.add(
                Movie(id, (m["name"] ?: "").trim(), m["stream_icon"] ?: "", (m["rating"] ?: m["rating_5based"]).dbl(),
                    m["added"].long(), m["category_id"] ?: "", m["container_extension"] ?: "mp4",
                    (m["tmdb"] ?: m["tmdb_id"]).int())
            )
        }
        return out.distinctBy { it.id }
    }

    fun parseSeries(file: File): List<Series> {
        val out = ArrayList<Series>(8192)
        readArrayOfObjects(file) { m ->
            val id = m["series_id"].int()
            if (id > 0) out.add(
                Series(id, (m["name"] ?: "").trim(), m["cover"] ?: "", m["rating"].dbl(),
                    (m["last_modified"] ?: m["added"]).long(), m["category_id"] ?: "", m["plot"] ?: "",
                    m["genre"] ?: "", (m["releaseDate"] ?: m["release_date"] ?: m["year"] ?: "").take(4),
                    (m["tmdb"] ?: m["tmdb_id"]).int())
            )
        }
        return out.distinctBy { it.id }
    }

    // ------------------------------------------------------------------ detalle
    fun seriesInfo(dns: String, acc: Account, seriesId: Int): SeriesInfo? {
        val txt = getText(api(dns, acc, "get_series_info", "&series_id=$seriesId"), 10000, 45000) ?: return null
        return try {
            val o = JSONObject(txt)
            val info = o.optJSONObject("info") ?: JSONObject()
            val eps = ArrayList<Episode>()
            val epObj = o.opt("episodes")
            fun addEp(e: JSONObject, seasonKey: Int) {
                val ei = e.optJSONObject("info") ?: JSONObject()
                eps.add(
                    Episode(
                        e.optString("id"), e.optString("season").toIntOrNull() ?: seasonKey,
                        e.optString("episode_num").toIntOrNull() ?: 0, e.optString("title"),
                        e.optString("container_extension", "mp4"), ei.optString("movie_image"),
                        ei.optString("plot"), ei.optString("duration_secs").toIntOrNull() ?: 0
                    )
                )
            }
            when (epObj) {
                is JSONObject -> epObj.keys().forEach { k ->
                    val arr = epObj.optJSONArray(k) ?: return@forEach
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { addEp(it, k.toIntOrNull() ?: 0) }
                }
                is JSONArray -> for (i in 0 until epObj.length()) {
                    val arr = epObj.optJSONArray(i) ?: continue
                    for (j in 0 until arr.length()) arr.optJSONObject(j)?.let { addEp(it, i + 1) }
                }
            }
            val backdrop = info.optJSONArray("backdrop_path")?.optString(0) ?: ""
            SeriesInfo(
                info.optString("plot"), info.optString("genre"),
                (info.optString("releaseDate").ifBlank { info.optString("release_date") }).take(4),
                backdrop, info.optString("cast"),
                eps.map { it.season }.distinct().sorted(),
                eps.sortedWith(compareBy({ it.season }, { it.num }))
            )
        } catch (_: Exception) { null }
    }

    fun movieInfo(dns: String, acc: Account, vodId: Int): MovieInfo? {
        val txt = getText(api(dns, acc, "get_vod_info", "&vod_id=$vodId"), 8000, 20000) ?: return null
        return try {
            val info = JSONObject(txt).optJSONObject("info") ?: return null
            val backdrop = info.optJSONArray("backdrop_path")?.optString(0) ?: ""
            MovieInfo(
                info.optString("plot").ifBlank { info.optString("description") },
                info.optString("genre"),
                info.optString("releasedate").ifBlank { info.optString("release_date") }.take(4),
                backdrop, info.optString("cast").ifBlank { info.optString("actors") },
                info.optString("director"), info.optString("duration_secs").toIntOrNull() ?: 0,
                info.optString("youtube_trailer")
            )
        } catch (_: Exception) { null }
    }

    // ------------------------------------------------------------------ URLs de reproducción
    fun liveUrl(dns: String, acc: Account, id: Int, hls: Boolean = true) =
        "${clean(dns)}/live/${acc.username}/${acc.password}/$id.${if (hls) "m3u8" else "ts"}"

    fun movieUrl(dns: String, acc: Account, m: Movie) = "${clean(dns)}/movie/${acc.username}/${acc.password}/${m.id}.${m.ext.ifBlank { "mp4" }}"

    fun episodeUrl(dns: String, acc: Account, e: Episode) = "${clean(dns)}/series/${acc.username}/${acc.password}/${e.id}.${e.ext.ifBlank { "mp4" }}"
}
