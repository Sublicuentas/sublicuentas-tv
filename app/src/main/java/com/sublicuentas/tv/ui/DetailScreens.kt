package com.sublicuentas.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.data.Episode
import com.sublicuentas.tv.data.Movie
import com.sublicuentas.tv.data.MovieInfo
import com.sublicuentas.tv.data.PlayItem
import com.sublicuentas.tv.data.Series
import com.sublicuentas.tv.data.SeriesInfo

@Composable
private fun DetailHeader(image: String, poster: String, title: String, meta: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(330.dp)) {
        RemoteImage(image.ifBlank { poster }, Modifier.fillMaxSize(), targetWidth = 1000)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66000000), 0.45f to Color.Transparent, 1f to Subli.Bg)))
        Text("←", color = Color.White, fontSize = 24.sp,
            modifier = Modifier.statusBarsPadding().padding(12.dp).subliClick(RoundedCornerShape(50)) { onBack() }
                .background(Color(0x88000000), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 6.dp))
        Row(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp), verticalAlignment = Alignment.Bottom) {
            RemoteImage(poster, Modifier.width(96.dp).height(144.dp).border(1.dp, Subli.Line, RoundedCornerShape(10.dp)), targetWidth = 240)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.padding(bottom = 4.dp)) {
                Text(title, color = Subli.Text, fontSize = 24.sp, fontWeight = FontWeight.Black, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 27.sp)
                if (meta.isNotBlank()) Text(meta, color = Color(0xFFCFCFCF), fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun BigButton(text: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(52.dp).subliClick(RoundedCornerShape(14.dp), onClick)
            .background(if (primary) Subli.Red else Subli.Card, RoundedCornerShape(14.dp))
            .border(1.dp, if (primary) Subli.Red else Subli.Line, RoundedCornerShape(14.dp))
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

private fun dur(secs: Int): String = if (secs <= 0) "" else if (secs >= 3600) "${secs / 3600} h ${(secs % 3600) / 60} min" else "${secs / 60} min"

@Composable
fun MovieDetailScreen(state: AppState, movie: Movie, onPlay: (PlayItem) -> Unit, onMovie: (Movie) -> Unit, onBack: () -> Unit) {
    var info by remember(movie.id) { mutableStateOf<MovieInfo?>(null) }
    LaunchedEffect(movie.id) { info = state.movieInfo(movie) }
    val key = "vod:${movie.id}"
    val prog = state.progress[key]
    val fav = key in state.favorites
    val similares = remember(movie.id, state.catalog) {
        state.visibleMovies().filter { it.categoryId == movie.categoryId && it.id != movie.id }.take(15)
    }
    val i = info
    val meta = listOfNotNull(i?.year?.ifBlank { null }, i?.genre?.ifBlank { null },
        if (movie.rating > 0) "★ ${"%.1f".format(movie.rating)}" else null, i?.let { dur(it.durationSecs).ifBlank { null } }).joinToString(" · ")

    LazyColumn(Modifier.fillMaxSize().background(Subli.Bg), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DetailHeader(i?.backdrop ?: "", movie.icon, movie.name, meta, onBack) }
        item {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(if (prog != null) "▶  Continuar" else "▶  Reproducir", true, Modifier.weight(1f)) {
                        state.playMovie(movie)?.let(onPlay)
                    }
                    BigButton(if (fav) "♥" else "♡", false) { state.toggleFavorite(key) }
                }
                if (prog != null) {
                    BigButton("↺  Desde el inicio", false, Modifier.fillMaxWidth()) { state.playMovie(movie)?.copy(startMs = 0L)?.let(onPlay) }
                }
                if (i == null) CircularProgressIndicator(color = Subli.Red, modifier = Modifier.padding(8.dp))
                if (!i?.plot.isNullOrBlank()) Text(i?.plot ?: "", color = Color(0xFFE0E0E0), fontSize = 15.sp, lineHeight = 21.sp)
                if (!i?.cast.isNullOrBlank()) Text("Reparto: ${i?.cast}", color = Subli.Muted, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (!i?.director.isNullOrBlank()) Text("Dirección: ${i?.director}", color = Subli.Muted, fontSize = 13.sp)
            }
        }
        if (similares.isNotEmpty()) {
            item { SectionTitle("Más como esta") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(similares, key = { it.id }) { m -> PosterCard(m.name, m.icon, m.rating, 120.dp) { onMovie(m) } }
                }
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(state: AppState, series: Series, onPlay: (PlayItem) -> Unit, onBack: () -> Unit) {
    var info by remember(series.id) { mutableStateOf<SeriesInfo?>(null) }
    var loading by remember(series.id) { mutableStateOf(true) }
    var season by remember(series.id) { mutableStateOf(0) }
    LaunchedEffect(series.id) {
        info = state.seriesInfo(series)
        loading = false
        val i = info
        if (i != null && i.seasons.isNotEmpty()) {
            // abre en la temporada del último episodio visto
            val visto = i.episodes.filter { state.progress.containsKey("ep:${it.id}") }
                .maxByOrNull { state.progress["ep:${it.id}"]?.at ?: 0L }
            season = visto?.season ?: i.seasons.first()
        }
    }
    val key = "series:${series.id}"
    val fav = key in state.favorites
    val i = info
    val eps: List<Episode> = i?.episodes?.filter { it.season == season } ?: emptyList()
    val allEps: List<Episode> = i?.episodes ?: emptyList()
    val meta = listOfNotNull((i?.year ?: series.year).ifBlank { null }, (i?.genre ?: series.genre).ifBlank { null },
        if (series.rating > 0) "★ ${"%.1f".format(series.rating)}" else null,
        i?.let { "${it.seasons.size} temporada" + if (it.seasons.size == 1) "" else "s" }).joinToString(" · ")

    LazyColumn(Modifier.fillMaxSize().background(Subli.Bg), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DetailHeader(i?.backdrop ?: "", series.cover, series.name, meta, onBack) }
        item {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val ultimo = allEps.filter { state.progress.containsKey("ep:${it.id}") }.maxByOrNull { state.progress["ep:${it.id}"]?.at ?: 0L }
                    BigButton(if (ultimo != null) "▶  Continuar T${ultimo.season}E${ultimo.num}" else "▶  Reproducir", true, Modifier.weight(1f)) {
                        val target = ultimo ?: allEps.firstOrNull()
                        if (target != null) {
                            val lista = allEps
                            state.playEpisode(series, lista, lista.indexOf(target))?.let(onPlay)
                        }
                    }
                    BigButton(if (fav) "♥" else "♡", false) { state.toggleFavorite(key) }
                }
                val plot = i?.plot?.ifBlank { null } ?: series.plot
                if (plot.isNotBlank()) Text(plot, color = Color(0xFFE0E0E0), fontSize = 15.sp, lineHeight = 21.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                if (!i?.cast.isNullOrBlank()) Text("Reparto: ${i?.cast}", color = Subli.Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Subli.Red) } }
        else if (i == null) item { EmptyState("No se pudieron cargar los episodios. Probá de nuevo.") }
        else {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(i.seasons) { s -> Pill("Temporada $s", s == season) { season = s } }
                }
            }
            items(eps) { e ->
                val p = state.progress["ep:${e.id}"]
                Row(
                    Modifier.padding(horizontal = 18.dp, vertical = 6.dp).fillMaxWidth()
                        .subliClick(RoundedCornerShape(14.dp)) {
                            state.playEpisode(series, allEps, allEps.indexOf(e))?.let(onPlay)
                        }
                        .background(Subli.Card, RoundedCornerShape(14.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.width(128.dp).height(72.dp)) {
                        RemoteImage(e.image.ifBlank { series.cover }, Modifier.fillMaxSize(), targetWidth = 320)
                        if (p != null && p.durMs > 0) {
                            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x88FFFFFF)))
                            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth((p.posMs.toFloat() / p.durMs).coerceIn(0f, 1f)).height(4.dp).background(Subli.Red))
                        }
                        Text("▶", color = Color.White, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${e.num}. ${e.title.ifBlank { "Episodio ${e.num}" }}", color = Subli.Text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val d = dur(e.durationSecs)
                        if (d.isNotEmpty()) Text(d, color = Subli.Muted, fontSize = 12.sp)
                        if (e.plot.isNotBlank()) Text(e.plot, color = Subli.Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
