package com.sublicuentas.tv.data

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Estado central de la app: cuenta, perfil, catálogo, tendencias, favoritos y progreso. */
class AppState(context: Context) {
    private val app = context.applicationContext
    val store = Store(app)
    val scope: CoroutineScope = MainScope()
    @Suppress("HardwareIds")
    val deviceId: String = (Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID) ?: "equipo").take(16)

    val accounts = mutableStateListOf<Account>().apply { addAll(store.accounts()) }
    var account by mutableStateOf(accounts.firstOrNull { it.id == store.activeAccountId } ?: accounts.firstOrNull())
        private set

    val profiles = mutableStateListOf<Profile>().apply { addAll(store.profiles()) }
    var profile by mutableStateOf<Profile?>(null)
        private set

    var dns by mutableStateOf("")
        private set
    var auth by mutableStateOf<Xtream.AuthInfo?>(null)
        private set

    var catalog by mutableStateOf(Catalog())
        private set
    var status by mutableStateOf("")
        private set
    var error by mutableStateOf("")
        private set
    var loadingLive by mutableStateOf(false)
        private set
    var loadingVod by mutableStateOf(false)
        private set
    var loadingSeries by mutableStateOf(false)
        private set

    var trendMovies by mutableStateOf<List<TrendItem>>(emptyList())
        private set
    var trendSeries by mutableStateOf<List<TrendItem>>(emptyList())
        private set
    private var trendingRaw: Remote.Trending? = null

    var favorites by mutableStateOf<Set<String>>(emptySet())
        private set
    var progress by mutableStateOf<Map<String, Progress>>(emptyMap())
        private set
    var adultUnlocked by mutableStateOf(false)

    private var loadJob: Job? = null
    private val cacheDir = File(app.filesDir, "catalogo").apply { mkdirs() }

    init {
        if (profiles.isEmpty()) {
            val p = Profile(UUID.randomUUID().toString(), "Principal", "😎", 0xFFD90A14, false, "")
            profiles.add(p)
            store.saveProfiles(profiles)
        }
    }

    // ------------------------------------------------------------------ perfiles
    fun selectProfile(p: Profile) {
        profile = p
        store.lastProfileId = p.id
        favorites = store.favorites(p.id)
        progress = store.progress(p.id)
        adultUnlocked = false
    }

    fun leaveProfile() { profile = null }

    fun saveProfile(p: Profile) {
        val i = profiles.indexOfFirst { it.id == p.id }
        if (i >= 0) profiles[i] = p else profiles.add(p)
        store.saveProfiles(profiles)
        if (profile?.id == p.id) profile = p
    }

    fun deleteProfile(p: Profile) {
        if (profiles.size <= 1) return
        profiles.removeAll { it.id == p.id }
        store.saveProfiles(profiles)
        if (profile?.id == p.id) profile = null
    }

    val canAddProfile: Boolean get() = profiles.size < store.maxProfiles

    // ------------------------------------------------------------------ cuentas
    fun addAccount(name: String, user: String, pass: String, server: String): Account {
        val a = Account(UUID.randomUUID().toString(), name.ifBlank { "Mi cuenta" }, user.trim(), pass.trim(),
            if (server.isBlank()) "" else Xtream.clean(server))
        accounts.add(a)
        store.saveAccounts(accounts)
        selectAccount(a)
        return a
    }

    fun deleteAccount(a: Account) {
        accounts.removeAll { it.id == a.id }
        store.saveAccounts(accounts)
        cacheDir.listFiles()?.filter { it.name.startsWith(a.id) }?.forEach { it.delete() }
        if (account?.id == a.id) {
            account = accounts.firstOrNull()
            catalog = Catalog(); dns = ""; auth = null
            account?.let { selectAccount(it) }
        }
    }

    fun selectAccount(a: Account) {
        account = a
        store.activeAccountId = a.id
        catalog = Catalog(); dns = ""; auth = null; error = ""
        trendMovies = emptyList(); trendSeries = emptyList()
        load(force = false)
    }

    // ------------------------------------------------------------------ carga
    private fun f(type: String) = File(cacheDir, "${account?.id}_$type.json")

    private fun fresh(file: File, maxAgeMs: Long) = file.exists() && System.currentTimeMillis() - file.lastModified() < maxAgeMs

    fun load(force: Boolean) {
        val acc = account ?: return
        loadJob?.cancel()
        loadJob = scope.launch {
            error = ""
            // 1) lo que ya está guardado se muestra al instante
            status = "Cargando…"
            val cached = withContext(Dispatchers.IO) { readCache() }
            if (cached.live.isNotEmpty() || cached.movies.isNotEmpty()) { catalog = cached; matchTrending() }

            // 2) servidor: primero el que ya funcionó, si no, todos a la vez
            status = "Conectando con el servidor…"
            val candidatos = withContext(Dispatchers.IO) {
                val remotos = Remote.dnsList(deviceId)
                if (remotos.isNotEmpty()) store.saveDnsList(remotos)
                (remotos.ifEmpty { store.cachedDnsList() } + Remote.FALLBACK_DNS).distinct()
            }
            val r = Xtream.resolveDns(acc, candidatos, store.workingDns(acc.id))
            if (r == null) {
                status = ""
                error = if (acc.server.isNotBlank()) "El servidor ${acc.server} no aceptó el usuario y la contraseña."
                else "Ningún servidor aceptó el usuario y la contraseña. Revisá los datos o escribí el servidor."
                return@launch
            }
            dns = r.first; auth = r.second
            store.setWorkingDns(acc.id, r.first)

            // tendencias en paralelo (no frena el catálogo)
            launch(Dispatchers.IO) {
                trendingRaw = Remote.trending()
                withContext(Dispatchers.Main) { matchTrending() }
            }

            val maxAge = if (force) 0L else 6L * 3600 * 1000
            // 3) TV en vivo primero, luego películas y series a la vez
            val liveJob = async(Dispatchers.IO) { loadSection("live", "get_live_categories", "get_live_streams", maxAge, r.first, acc) }
            val vodJob = async(Dispatchers.IO) { loadSection("vod", "get_vod_categories", "get_vod_streams", maxAge, r.first, acc) }
            val serJob = async(Dispatchers.IO) { loadSection("series", "get_series_categories", "get_series", maxAge, r.first, acc) }
            loadingLive = true; loadingVod = true; loadingSeries = true
            status = "Actualizando catálogo…"
            liveJob.await()
            loadingLive = false
            catalog = catalog.copy(
                liveCats = withContext(Dispatchers.IO) { Xtream.parseCategories(f("live_cats")) },
                live = withContext(Dispatchers.IO) { Xtream.parseLive(f("live")) }
            )
            listOf(vodJob, serJob).awaitAll()
            val nuevo = withContext(Dispatchers.IO) {
                catalog.copy(
                    vodCats = Xtream.parseCategories(f("vod_cats")),
                    movies = Xtream.parseMovies(f("vod")).sortedByDescending { it.added },
                    seriesCats = Xtream.parseCategories(f("series_cats")),
                    series = Xtream.parseSeries(f("series")).sortedByDescending { it.modified }
                )
            }
            catalog = nuevo.copy(liveCats = catalog.liveCats, live = catalog.live)
            loadingVod = false; loadingSeries = false
            status = ""
            matchTrending()
            if (catalog.live.isEmpty() && catalog.movies.isEmpty() && catalog.series.isEmpty())
                error = "El servidor no devolvió contenido. Probá de nuevo en un momento."
        }
    }

    private fun loadSection(name: String, catAction: String, action: String, maxAge: Long, dns: String, acc: Account) {
        val cats = f("${name}_cats")
        val items = f(name)
        if (!fresh(cats, maxAge)) Xtream.download(Xtream.api(dns, acc, catAction), cats)
        if (!fresh(items, maxAge)) Xtream.download(Xtream.api(dns, acc, action), items)
    }

    private fun readCache(): Catalog = Catalog(
        Xtream.parseCategories(f("live_cats")), Xtream.parseLive(f("live")),
        Xtream.parseCategories(f("vod_cats")), Xtream.parseMovies(f("vod")).sortedByDescending { it.added },
        Xtream.parseCategories(f("series_cats")), Xtream.parseSeries(f("series")).sortedByDescending { it.modified }
    )

    // ------------------------------------------------------------------ tendencias ↔ catálogo
    private fun matchTrending() {
        val t = trendingRaw ?: return
        val cat = catalog
        if (cat.movies.isEmpty() && cat.series.isEmpty()) return
        scope.launch {
            val (m, s) = withContext(Dispatchers.Default) {
                val movByTmdb = HashMap<Int, Movie>()
                val movByName = HashMap<String, Movie>()
                visibleMovies(cat).forEach { mv ->
                    if (mv.tmdb > 0) movByTmdb.putIfAbsent(mv.tmdb, mv)
                    movByName.putIfAbsent(Remote.norm(mv.name), mv)
                }
                val serByTmdb = HashMap<Int, Series>()
                val serByName = HashMap<String, Series>()
                visibleSeries(cat).forEach { sr ->
                    if (sr.tmdb > 0) serByTmdb.putIfAbsent(sr.tmdb, sr)
                    serByName.putIfAbsent(Remote.norm(sr.name), sr)
                }
                val mm = t.movies.mapNotNull { x ->
                    val hit = movByTmdb[x.tmdb] ?: movByName[Remote.norm(x.title)] ?: movByName[Remote.norm(x.original)]
                    hit?.let { TrendItem(0, x.tmdb, x.title, x.year, x.genres, x.rating, x.overview, x.poster, x.backdrop, movie = it) }
                }.take(10).mapIndexed { i, it -> it.copy(rank = i + 1) }
                val ss = t.series.mapNotNull { x ->
                    val hit = serByTmdb[x.tmdb] ?: serByName[Remote.norm(x.title)] ?: serByName[Remote.norm(x.original)]
                    hit?.let { TrendItem(0, x.tmdb, x.title, x.year, x.genres, x.rating, x.overview, x.poster, x.backdrop, series = it) }
                }.take(10).mapIndexed { i, it -> it.copy(rank = i + 1) }
                mm to ss
            }
            trendMovies = m; trendSeries = s
        }
    }

    // ------------------------------------------------------------------ filtros por perfil (Niños / +18)
    private val adultWords = listOf("xxx", "adult", "+18", "18+", "porn", "erotic", "hot ")
    private val kidsWords = listOf("infantil", "kids", "niño", "nino", "niños", "ninos", "animad", "anime", "cartoon", "familia", "family", "disney", "dibujos", "junior")

    fun isAdult(name: String) = name.lowercase().let { n -> adultWords.any { n.contains(it) } }
    fun isKids(name: String) = name.lowercase().let { n -> kidsWords.any { n.contains(it) } }

    private fun allowedCats(cats: List<Category>): Set<String> {
        val kids = profile?.kids == true
        return cats.filter { c ->
            when {
                kids -> isKids(c.name) && !isAdult(c.name)
                isAdult(c.name) -> adultUnlocked
                else -> true
            }
        }.map { it.id }.toSet()
    }

    fun visibleLiveCats(cat: Catalog = catalog) = allowedCats(cat.liveCats).let { ok -> cat.liveCats.filter { it.id in ok } }
    fun visibleVodCats(cat: Catalog = catalog) = allowedCats(cat.vodCats).let { ok -> cat.vodCats.filter { it.id in ok } }
    fun visibleSeriesCats(cat: Catalog = catalog) = allowedCats(cat.seriesCats).let { ok -> cat.seriesCats.filter { it.id in ok } }

    fun visibleLive(cat: Catalog = catalog): List<LiveChannel> {
        val ok = allowedCats(cat.liveCats)
        return if (cat.liveCats.isEmpty()) cat.live else cat.live.filter { it.categoryId in ok }
    }
    fun visibleMovies(cat: Catalog = catalog): List<Movie> {
        val ok = allowedCats(cat.vodCats)
        return if (cat.vodCats.isEmpty()) cat.movies else cat.movies.filter { it.categoryId in ok }
    }
    fun visibleSeries(cat: Catalog = catalog): List<Series> {
        val ok = allowedCats(cat.seriesCats)
        return if (cat.seriesCats.isEmpty()) cat.series else cat.series.filter { it.categoryId in ok }
    }

    // ------------------------------------------------------------------ favoritos y progreso
    fun toggleFavorite(key: String) {
        val p = profile ?: return
        store.toggleFavorite(p.id, key)
        favorites = store.favorites(p.id)
    }

    fun saveProgress(key: String, pos: Long, dur: Long, title: String, image: String) {
        val p = profile ?: return
        store.saveProgress(p.id, key, pos, dur, title, image)
        progress = store.progress(p.id)
    }

    fun pushRecentChannel(id: Int) { profile?.let { store.pushRecentChannel(it.id, id) } }
    fun recentChannels(): List<Int> = profile?.let { store.recentChannels(it.id) } ?: emptyList()

    // ------------------------------------------------------------------ reproducción
    fun playMovie(m: Movie): PlayItem? {
        val acc = account ?: return null
        if (dns.isBlank()) return null
        val key = "vod:${m.id}"
        return PlayItem(key, m.name, "", Xtream.movieUrl(dns, acc, m), isLive = false, image = m.icon,
            startMs = progress[key]?.posMs ?: 0L)
    }

    fun playLive(c: LiveChannel): PlayItem? {
        val acc = account ?: return null
        if (dns.isBlank()) return null
        return PlayItem("live:${c.id}", c.name, "", Xtream.liveUrl(dns, acc, c.id, true),
            altUrl = Xtream.liveUrl(dns, acc, c.id, false), isLive = true, image = c.icon)
    }

    fun playEpisode(s: Series, eps: List<Episode>, index: Int): PlayItem? {
        val acc = account ?: return null
        if (dns.isBlank() || index !in eps.indices) return null
        val e = eps[index]
        val key = "ep:${e.id}"
        val next = if (index + 1 < eps.size) playEpisode(s, eps, index + 1)?.copy(startMs = 0L) else null
        return PlayItem(key, s.name, "T${e.season} · E${e.num} ${e.title}".trim(), Xtream.episodeUrl(dns, acc, e),
            isLive = false, image = e.image.ifBlank { s.cover }, startMs = progress[key]?.posMs ?: 0L, nextEpisode = next)
    }

    suspend fun seriesInfo(s: Series): SeriesInfo? {
        val acc = account ?: return null
        if (dns.isBlank()) return null
        return withContext(Dispatchers.IO) { Xtream.seriesInfo(dns, acc, s.id) }
    }

    suspend fun movieInfo(m: Movie): MovieInfo? {
        val acc = account ?: return null
        if (dns.isBlank()) return null
        return withContext(Dispatchers.IO) { Xtream.movieInfo(dns, acc, m.id) }
    }

    fun dispose() { scope.cancel() }
}
