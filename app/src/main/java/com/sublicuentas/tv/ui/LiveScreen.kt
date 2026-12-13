package com.sublicuentas.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.data.LiveChannel
import com.sublicuentas.tv.data.PlayItem

private val SPORT_WORDS = listOf("deport", "sport", "espn", "fox", "tudn", "tyc", "win ", "dazn", "nfl", "nba", "mlb", "nhl",
    "futbol", "fútbol", "liga", "champions", "f1", "ufc", "box", "bein", "gol", "tigo", "claro sport", "vix")

private val SPORT_CHIPS = listOf("Todos" to "", "Fútbol" to "fut|liga|gol|champions", "ESPN" to "espn", "Fox" to "fox",
    "NFL" to "nfl", "NBA" to "nba", "Béisbol" to "mlb|beisbol|béisbol", "Boxeo / UFC" to "box|ufc", "F1" to "f1|formula")

@Composable
fun LiveScreen(state: AppState, sportsOnly: Boolean, bottomPadding: Dp, onFullscreen: (PlayItem) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable(sportsOnly) { mutableStateOf(if (sportsOnly) "" else "ALL") }
    var selected by remember { mutableStateOf<LiveChannel?>(null) }
    val conf = LocalConfiguration.current
    val wide = conf.screenWidthDp > conf.screenHeightDp && conf.screenWidthDp >= 600

    val allLive = remember(state.catalog, state.profile, state.adultUnlocked) { state.visibleLive() }
    val cats = remember(state.catalog, state.profile, state.adultUnlocked) { state.visibleLiveCats() }
    val catName = remember(cats) { cats.associate { it.id to it.name } }
    val base = remember(allLive, sportsOnly, catName) {
        if (!sportsOnly) allLive
        else allLive.filter { c ->
            val t = (c.name + " " + (catName[c.categoryId] ?: "")).lowercase()
            SPORT_WORDS.any { t.contains(it) }
        }
    }
    val favs = state.favorites
    val lista = remember(base, cat, query, favs) {
        val q = query.trim().lowercase()
        val porCat = when {
            sportsOnly && cat.isNotEmpty() -> {
                val words = cat.split("|")
                base.filter { c -> val t = (c.name + " " + (catName[c.categoryId] ?: "")).lowercase(); words.any { t.contains(it) } }
            }
            sportsOnly -> base
            cat == "ALL" -> base
            cat == "FAV" -> base.filter { "live:${it.id}" in favs }
            cat == "RECENT" -> { val ids = state.recentChannels(); ids.mapNotNull { id -> base.firstOrNull { it.id == id } } }
            else -> base.filter { it.categoryId == cat }
        }
        if (q.isEmpty()) porCat else porCat.filter { it.name.lowercase().contains(q) }
    }

    fun tap(c: LiveChannel) {
        if (selected?.id == c.id) state.playLive(c)?.let(onFullscreen)
        else { selected = c; state.pushRecentChannel(c.id) }
    }

    val playItem = selected?.let { state.playLive(it) }

    val panelCanales: @Composable (Modifier) -> Unit = { mod ->
        Column(mod) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("🔍  Buscar canal…", color = Subli.Muted) },
                colors = subliFieldColors(), shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sportsOnly) {
                    items(SPORT_CHIPS) { (label, v) -> Pill(label, cat == v) { cat = v } }
                } else {
                    item { Pill("Todas", cat == "ALL") { cat = "ALL" } }
                    item { Pill("★ Favoritos", cat == "FAV") { cat = "FAV" } }
                    item { Pill("🕘 Recientes", cat == "RECENT") { cat = "RECENT" } }
                    items(cats) { c -> Pill(c.name, cat == c.id) { cat = c.id } }
                }
            }
            Text(
                if (state.loadingLive && allLive.isEmpty()) "Cargando canales…" else "${lista.size} canales",
                color = Subli.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
            )
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding + 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(lista, key = { it.id }) { c ->
                    ChannelRow(c, catName[c.categoryId] ?: "", selected?.id == c.id, "live:${c.id}" in favs,
                        onFav = { state.toggleFavorite("live:${c.id}") }) { tap(c) }
                }
                if (lista.isEmpty() && !state.loadingLive) item { EmptyState(if (query.isNotBlank()) "Sin resultados para \"$query\"" else "No hay canales aquí") }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Subli.Bg).statusBarsPadding()) {
        Text(if (sportsOnly) "Deportes" else "TV en vivo", color = Subli.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 18.dp, top = 10.dp, bottom = 4.dp))
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                panelCanales(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.weight(1f).padding(end = 16.dp, top = 6.dp)) {
                    if (playItem != null) {
                        MiniPlayer(playItem, Modifier.fillMaxWidth().aspectRatio(16f / 9f)) { onFullscreen(playItem) }
                        Spacer(Modifier.height(10.dp))
                        Text(playItem.title, color = Subli.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Tocá el video para verlo en pantalla completa", color = Subli.Muted, fontSize = 13.sp)
                    } else PlaceholderVideo(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                }
            }
        } else {
            if (playItem != null) {
                MiniPlayer(playItem, Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().aspectRatio(16f / 9f)) { onFullscreen(playItem) }
            } else if (!sportsOnly) {
                PlaceholderVideo(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().aspectRatio(16f / 9f))
            }
            panelCanales(Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun PlaceholderVideo(modifier: Modifier) {
    Box(modifier.background(Subli.Card, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Elegí un canal para verlo aquí", color = Subli.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Tocalo de nuevo para pantalla completa", color = Subli.Muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ChannelRow(c: LiveChannel, category: String, playing: Boolean, fav: Boolean, onFav: () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .subliClick(RoundedCornerShape(16.dp), onClick)
            .background(if (playing) Subli.CardHi else Subli.Card, RoundedCornerShape(16.dp))
            .border(if (playing) 2.dp else 1.dp, if (playing) Subli.Red else Subli.Line, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(76.dp).height(52.dp).background(Color.White, RoundedCornerShape(10.dp)).padding(4.dp)) {
            RemoteImage(c.icon, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, targetWidth = 160)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(c.name, color = Subli.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text((if (c.num > 0) "#${c.num} · " else "") + category, color = Subli.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(if (fav) "♥" else "♡", color = if (fav) Subli.Red else Subli.Muted, fontSize = 24.sp,
            modifier = Modifier.subliClick(CircleShape, onFav).padding(8.dp))
        Box(Modifier.size(10.dp).background(if (playing) Subli.Green else Subli.Red, CircleShape))
    }
}
