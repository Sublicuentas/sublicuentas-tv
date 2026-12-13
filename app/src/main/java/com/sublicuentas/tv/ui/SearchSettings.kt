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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublicuentas.tv.BuildConfig
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.data.LiveChannel
import com.sublicuentas.tv.data.Movie
import com.sublicuentas.tv.data.PlayItem
import com.sublicuentas.tv.data.Series

/** Buscar en todo: películas, series y canales. */
@Composable
fun SearchScreen(state: AppState, onMovie: (Movie) -> Unit, onSeries: (Series) -> Unit, onLive: (PlayItem) -> Unit, onBack: () -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val t = q.trim().lowercase()
    val movies = remember(t, state.catalog) { if (t.length < 2) emptyList() else state.visibleMovies().filter { it.name.lowercase().contains(t) }.take(40) }
    val series = remember(t, state.catalog) { if (t.length < 2) emptyList() else state.visibleSeries().filter { it.name.lowercase().contains(t) }.take(40) }
    val live = remember(t, state.catalog) { if (t.length < 2) emptyList<LiveChannel>() else state.visibleLive().filter { it.name.lowercase().contains(t) }.take(40) }

    LazyColumn(Modifier.fillMaxSize().background(Subli.Bg).statusBarsPadding(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("←", color = Subli.Text, fontSize = 24.sp, modifier = Modifier.subliClick { onBack() }.padding(10.dp))
                OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Buscar películas, series o canales", color = Subli.Muted) },
                    colors = subliFieldColors(), shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).focusRequester(focus))
            }
        }
        if (t.length >= 2 && movies.isEmpty() && series.isEmpty() && live.isEmpty()) item { EmptyState("Sin resultados para \"$q\"") }
        if (movies.isNotEmpty()) {
            item { SectionTitle("Películas", movies.size) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(movies, key = { it.id }) { m -> PosterCard(m.name, m.icon, m.rating, 120.dp) { onMovie(m) } }
                }
            }
        }
        if (series.isNotEmpty()) {
            item { SectionTitle("Series", series.size) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(series, key = { it.id }) { s -> PosterCard(s.name, s.cover, s.rating, 120.dp) { onSeries(s) } }
                }
            }
        }
        if (live.isNotEmpty()) {
            item { SectionTitle("Canales", live.size) }
            items(live, key = { "l" + it.id }) { c ->
                Text(c.name, color = Subli.Text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp).fillMaxWidth()
                        .subliClick(RoundedCornerShape(12.dp)) { state.playLive(c)?.let(onLive) }
                        .background(Subli.Card, RoundedCornerShape(12.dp)).padding(14.dp))
            }
        }
    }
}

/** Ajustes: cuenta, perfiles, contenido +18 con PIN, actualizar catálogo. */
@Composable
fun SettingsScreen(state: AppState, onAccounts: () -> Unit, onProfiles: () -> Unit, onBack: () -> Unit) {
    var askAdult by remember { mutableStateOf(false) }
    var adultErr by remember { mutableStateOf("") }
    val creando = state.store.adultPin.isEmpty()
    var maxP by remember { mutableStateOf(state.store.maxProfiles) }

    Column(Modifier.fillMaxSize().background(Subli.Bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", color = Subli.Text, fontSize = 24.sp, modifier = Modifier.subliClick { onBack() }.padding(10.dp))
            Text("Ajustes", color = Subli.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        SettingRow("Cuenta", state.account?.let { "${it.name} · usuario ${it.username}" } ?: "Sin cuenta", "Cambiar") { onAccounts() }
        val exp = state.auth?.expires ?: 0L
        val vence = if (exp > 0) java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("es")).format(java.util.Date(exp * 1000)) else "—"
        SettingRow("Estado de la cuenta", "Vence: $vence · Pantallas: ${state.auth?.maxConnections ?: "—"}", null) {}
        SettingRow("Servidor conectado", state.dns.ifBlank { "Conectando…" }, null) {}
        SettingRow("Perfiles", "${state.profiles.size} de $maxP · cambiar o editar", "Abrir") { onProfiles() }
        SettingRow("Máximo de perfiles", "Según las pantallas de la cuenta: $maxP (tocá para cambiar)", "Cambiar") {
            maxP = if (maxP >= 8) 1 else maxP + 1
            state.store.maxProfiles = maxP
        }
        if (state.profile?.kids != true) {
            SettingRow("Contenido +18", if (state.adultUnlocked) "Visible en este perfil (hasta salir)" else "Oculto · se desbloquea con PIN",
                if (state.adultUnlocked) "Ocultar" else "Desbloquear") {
                if (state.adultUnlocked) state.adultUnlocked = false else { adultErr = ""; askAdult = true }
            }
        }
        SettingRow("Actualizar catálogo", "Vuelve a descargar canales, películas y series", "Actualizar") { state.load(force = true) }
        Spacer(Modifier.height(10.dp))
        Text("Sublicuentas TV ${BuildConfig.VERSION_NAME} · Conectamos tu entretenimiento", color = Subli.Muted, fontSize = 13.sp)
    }

    if (askAdult) {
        PinDialog(
            title = if (creando) "Crear PIN +18" else "PIN +18",
            subtitle = if (creando) "Elegí un PIN para el contenido adulto" else "Escribí el PIN para mostrar el contenido +18",
            error = adultErr,
            onDismiss = { askAdult = false }
        ) { pin ->
            if (creando) { state.store.adultPin = pin; state.adultUnlocked = true; askAdult = false }
            else if (pin == state.store.adultPin) { state.adultUnlocked = true; askAdult = false }
            else adultErr = "PIN incorrecto"
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, action: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().then(if (action != null) Modifier.subliClick(RoundedCornerShape(14.dp), onClick) else Modifier)
            .background(Subli.Card, RoundedCornerShape(14.dp)).border(1.dp, Subli.Line, RoundedCornerShape(14.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Subli.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = Subli.Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (action != null) Text(action, color = Subli.Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

