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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.data.Movie
import com.sublicuentas.tv.data.PlayItem
import com.sublicuentas.tv.data.Series
import com.sublicuentas.tv.data.TrendItem
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: AppState,
    onMovie: (Movie) -> Unit,
    onSeries: (Series) -> Unit,
    onPlay: (PlayItem) -> Unit,
    onSearch: () -> Unit,
    onProfiles: () -> Unit,
    onSettings: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    val movies = remember(state.catalog, state.profile, state.adultUnlocked) { state.visibleMovies() }
    val series = remember(state.catalog, state.profile, state.adultUnlocked) { state.visibleSeries() }
    val hero: List<TrendItem> = remember(state.trendMovies, movies) {
        state.trendMovies.ifEmpty {
            movies.take(8).mapIndexed { i, m ->
                TrendItem(i + 1, m.tmdb, m.name, "", emptyList(), m.rating, "", m.icon, m.icon, movie = m)
            }
        }
    }
    val seguir = remember(state.progress) { state.progress.entries.sortedByDescending { it.value.at }.take(15) }

    LazyColumn(Modifier.fillMaxSize().background(Subli.Bg), contentPadding = PaddingValues(bottom = bottomPadding + 20.dp)) {
        item {
            Hero(state, hero, onMovie, onSeries, onPlay, onSearch, onProfiles, onSettings)
        }
        if (state.error.isNotEmpty()) item { EmptyState(state.error) }
        else if (movies.isEmpty() && series.isEmpty() && state.status.isNotEmpty()) item { EmptyState(state.status) }

        if (seguir.isNotEmpty()) {
            item { SectionTitle("Seguir viendo") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(seguir, key = { it.key }) { (key, p) ->
                        PosterCard(p.title, p.image, 0.0, 120.dp, if (p.durMs > 0) p.posMs.toFloat() / p.durMs else 0f) {
                            val id = key.substringAfter(":")
                            when {
                                key.startsWith("vod:") -> movies.firstOrNull { it.id.toString() == id }?.let(onMovie)
                                key.startsWith("ep:") -> {
                                    // abre la serie si la encontramos por la imagen/título; si no, reproduce directo
                                    series.firstOrNull { it.name == p.title }?.let(onSeries)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.trendMovies.isNotEmpty()) {
            item { SectionTitle("Top 10 películas hoy") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(state.trendMovies, key = { "tm" + it.rank }) { t ->
                        RankCard(t.rank, t.title, t.poster.ifBlank { t.movie?.icon ?: "" }) { t.movie?.let(onMovie) }
                    }
                }
            }
        }
        if (state.trendSeries.isNotEmpty()) {
            item { SectionTitle("Top 10 series hoy") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(state.trendSeries, key = { "ts" + it.rank }) { t ->
                        RankCard(t.rank, t.title, t.poster.ifBlank { t.series?.cover ?: "" }) { t.series?.let(onSeries) }
                    }
                }
            }
        }
        if (movies.isNotEmpty()) {
            item { SectionTitle("Películas recién agregadas", 20) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(movies.take(20), key = { "m" + it.id }) { m -> PosterCard(m.name, m.icon, m.rating, 130.dp) { onMovie(m) } }
                }
            }
        }
        if (series.isNotEmpty()) {
            item { SectionTitle("Series recién agregadas", 20) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(series.take(20), key = { "s" + it.id }) { s -> PosterCard(s.name, s.cover, s.rating, 130.dp) { onSeries(s) } }
                }
            }
        }
        if (state.status.isNotEmpty() && (movies.isNotEmpty() || series.isNotEmpty())) {
            item { Text(state.status, color = Subli.Muted, fontSize = 13.sp, modifier = Modifier.padding(18.dp)) }
        }
    }
}

@Composable
private fun Hero(
    state: AppState,
    items: List<TrendItem>,
    onMovie: (Movie) -> Unit,
    onSeries: (Series) -> Unit,
    onPlay: (PlayItem) -> Unit,
    onSearch: () -> Unit,
    onProfiles: () -> Unit,
    onSettings: () -> Unit
) {
    val conf = LocalConfiguration.current
    val horizontal = conf.screenWidthDp > conf.screenHeightDp
    val alto = if (horizontal) (conf.screenHeightDp * 0.92f).coerceAtLeast(360f).dp else 640.dp
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(alto)) {
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize().background(Subli.Surface))
            } else {
                val pager = rememberPagerState(pageCount = { items.size })
                LaunchedEffect(items.size) {
                    while (items.size > 1) {
                        delay(7000)
                        pager.animateScrollToPage((pager.currentPage + 1) % items.size)
                    }
                }
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    val t = items[page]
                    Box(Modifier.fillMaxSize()) {
                        RemoteImage(t.backdrop.ifBlank { t.poster }, Modifier.fillMaxSize(), targetWidth = 1100)
                        // oscurece la parte de abajo para que se lea el texto
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(0f to Color(0x55000000), 0.35f to Color.Transparent, 0.62f to Color(0xCC0B0B0C), 1f to Subli.Bg)
                            )
                        )
                        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 46.dp)) {
                            if (state.trendMovies.isNotEmpty()) {
                                Text("↗ N.º ${t.rank} en Tendencias · Películas", color = Subli.Red, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                            }
                            Text(t.title.uppercase(), color = Subli.Text, fontSize = 30.sp, fontWeight = FontWeight.Black,
                                maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 32.sp)
                            Spacer(Modifier.height(10.dp))
                            val meta = listOfNotNull(
                                t.year.ifBlank { null },
                                t.genres.joinToString(", ").ifBlank { null },
                                if (t.rating > 0) "★ ${"%.1f".format(t.rating)}" else null
                            ).joinToString(" · ")
                            if (meta.isNotEmpty()) Text(meta, color = Color(0xFFD0D0D0), fontSize = 15.sp)
                            if (t.overview.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(t.overview, color = Color(0xFFE0E0E0), fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp)
                            }
                            Spacer(Modifier.height(16.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    Modifier.height(52.dp).subliClick(RoundedCornerShape(14.dp)) {
                                        t.movie?.let { m -> state.playMovie(m)?.let(onPlay) } ?: t.series?.let(onSeries)
                                    }.background(Subli.Red, RoundedCornerShape(14.dp)).padding(horizontal = 26.dp),
                                    contentAlignment = Alignment.Center
                                ) { Text("▶  Reproducir", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                                HeroIcon("ⓘ") { t.movie?.let(onMovie) ?: t.series?.let(onSeries) }
                                val key = t.movie?.let { "vod:${it.id}" } ?: t.series?.let { "series:${it.id}" }
                                if (key != null) HeroIcon(if (key in state.favorites) "♥" else "♡") { state.toggleFavorite(key) }
                            }
                        }
                    }
                }
                // puntitos del carrusel
                Row(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.indices.forEach { i ->
                        Box(
                            Modifier.height(5.dp).width(if (i == pager.currentPage) 26.dp else 14.dp)
                                .background(if (i == pager.currentPage) Subli.Red else Color(0x66FFFFFF), RoundedCornerShape(50))
                        )
                    }
                }
            }

            // barra superior: perfil, buscar, ajustes
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val p = state.profile
                Row(
                    Modifier.subliClick(RoundedCornerShape(50)) { onProfiles() }
                        .background(Color(0xAA000000), RoundedCornerShape(50)).padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (p != null) AvatarCircle(p.avatar, p.color, 36.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(p?.name ?: "Perfil", color = Subli.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("  ▾", color = Subli.Muted, fontSize = 13.sp)
                }
                Spacer(Modifier.weight(1f))
                HeroIcon("🔍", 44) { onSearch() }
                Spacer(Modifier.width(10.dp))
                HeroIcon("⚙", 44) { onSettings() }
            }
        }
    }
}

@Composable
private fun HeroIcon(text: String, size: Int = 52, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).subliClick(RoundedCornerShape(14.dp), onClick)
            .background(Color(0xAA1E1E21), RoundedCornerShape(14.dp)).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Subli.Text, fontSize = (size * 0.42f).sp) }
}

