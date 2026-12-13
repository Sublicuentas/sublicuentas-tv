package com.sublicuentas.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.data.Category
import com.sublicuentas.tv.data.Movie
import com.sublicuentas.tv.data.Series

/** Biblioteca: Películas, Series y Mi Lista, con buscador y "Buscar por categoría". */
@Composable
fun LibraryScreen(state: AppState, bottomPadding: Dp, onMovie: (Movie) -> Unit, onSeries: (Series) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var vodCat by rememberSaveable { mutableStateOf("") }
    var serCat by rememberSaveable { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }

    val movies = remember(state.catalog, state.profile, state.adultUnlocked) { state.visibleMovies() }
    val series = remember(state.catalog, state.profile, state.adultUnlocked) { state.visibleSeries() }
    val vodCats = remember(state.catalog, state.profile, state.adultUnlocked) { state.visibleVodCats() }
    val serCats = remember(state.catalog, state.profile, state.adultUnlocked) { state.visibleSeriesCats() }
    val favs = state.favorites

    val q = query.trim().lowercase()
    val pelis = remember(movies, vodCat, q) {
        movies.filter { (vodCat.isEmpty() || it.categoryId == vodCat) && (q.isEmpty() || it.name.lowercase().contains(q)) }
    }
    val sers = remember(series, serCat, q) {
        series.filter { (serCat.isEmpty() || it.categoryId == serCat) && (q.isEmpty() || it.name.lowercase().contains(q)) }
    }
    val miLista = remember(favs, movies, series) {
        movies.filter { "vod:${it.id}" in favs } to series.filter { "series:${it.id}" in favs }
    }

    Column(Modifier.fillMaxSize().background(Subli.Bg).statusBarsPadding()) {
        Text("Biblioteca", color = Subli.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 18.dp, top = 10.dp, bottom = 6.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Películas", tab == 0) { tab = 0 }
            Pill("Series", tab == 1) { tab = 1 }
            Pill("♥ Mi Lista", tab == 2) { tab = 2 }
        }
        if (tab != 2) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text(if (tab == 0) "🔍  Buscar película…" else "🔍  Buscar serie…", color = Subli.Muted) },
                colors = subliFieldColors(), shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            val cats = if (tab == 0) vodCats else serCats
            val sel = if (tab == 0) vodCat else serCat
            val selName = cats.firstOrNull { it.id == sel }?.name
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("📂 " + (selName ?: "Buscar por categoría"), selName != null) { picking = true }
                if (selName != null) Pill("✕ Quitar", false) { if (tab == 0) vodCat = "" else serCat = "" }
            }
        }

        val loading = (tab == 0 && state.loadingVod && movies.isEmpty()) || (tab == 1 && state.loadingSeries && series.isEmpty())
        Box(Modifier.fillMaxWidth().weight(1f)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(112.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (tab) {
                0 -> items(pelis, key = { "m" + it.id }) { m -> PosterCard(m.name, m.icon, m.rating, Dp.Unspecified) { onMovie(m) } }
                1 -> items(sers, key = { "s" + it.id }) { s -> PosterCard(s.name, s.cover, s.rating, Dp.Unspecified) { onSeries(s) } }
                else -> {
                    items(miLista.first, key = { "fm" + it.id }) { m -> PosterCard(m.name, m.icon, m.rating, Dp.Unspecified) { onMovie(m) } }
                    items(miLista.second, key = { "fs" + it.id }) { s -> PosterCard(s.name, s.cover, s.rating, Dp.Unspecified) { onSeries(s) } }
                }
            }
        }
        if (loading) EmptyState("Descargando catálogo… la primera vez puede tardar un poco")
        else if (tab == 2 && miLista.first.isEmpty() && miLista.second.isEmpty()) EmptyState("Tocá ♡ en una película o serie para guardarla aquí")
        else if (tab == 0 && pelis.isEmpty() && movies.isNotEmpty()) EmptyState("Sin resultados")
        else if (tab == 1 && sers.isEmpty() && series.isNotEmpty()) EmptyState("Sin resultados")
        }
    }

    if (picking) {
        val cats = if (tab == 0) vodCats else serCats
        CategoryPicker(
            title = if (tab == 0) "Categorías de películas" else "Categorías de series",
            cats = cats,
            selected = if (tab == 0) vodCat else serCat,
            onDismiss = { picking = false }
        ) { id -> if (tab == 0) vodCat = id else serCat = id; picking = false }
    }
}

@Composable
fun CategoryPicker(title: String, cats: List<Category>, selected: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Subli.Surface,
        title = { Text(title, color = Subli.Text, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                item { CatRow("Todas", selected.isEmpty()) { onPick("") } }
                items(cats) { c -> CatRow(c.name, c.id == selected) { onPick(c.id) } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar", color = Subli.Muted) } }
    )
}

@Composable
private fun CatRow(name: String, sel: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().subliClick(RoundedCornerShape(10.dp), onClick)
            .background(if (sel) Subli.RedDark else Subli.Surface, RoundedCornerShape(10.dp))
            .border(if (sel) 1.dp else 0.dp, if (sel) Subli.Red else Subli.Surface, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) { Text((if (sel) "✓  " else "") + name, color = Subli.Text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

