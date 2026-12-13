package com.sublicuentas.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.data.Movie
import com.sublicuentas.tv.data.PlayItem
import com.sublicuentas.tv.data.Profile
import com.sublicuentas.tv.data.Series

sealed interface Screen {
    data object Profiles : Screen
    data class ProfileEdit(val profile: Profile?) : Screen
    data object Accounts : Screen
    data object Main : Screen
    data class MovieDetail(val movie: Movie) : Screen
    data class SeriesDetail(val series: Series) : Screen
    data class Player(val item: PlayItem) : Screen
    data object Search : Screen
    data object Settings : Screen
}

private data class Tab(val icon: String, val label: String)
private val TABS = listOf(Tab("⌂", "Inicio"), Tab("📺", "TV en vivo"), Tab("🏆", "Deportes"), Tab("🎞", "Biblioteca"))

@Composable
fun SubliApp(state: AppState) {
    val stack = remember {
        mutableStateListOf<Screen>(if (state.accounts.isEmpty()) Screen.Accounts else Screen.Profiles)
    }
    var tab by remember { mutableStateOf(0) }

    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun resetTo(s: Screen) { stack.clear(); stack.add(s) }

    LaunchedEffect(Unit) {
        if (state.account != null && state.catalog.live.isEmpty()) state.load(force = false)
    }

    BackHandler(enabled = stack.size > 1 || (stack.last() == Screen.Main && tab != 0)) {
        if (stack.last() == Screen.Main && tab != 0) tab = 0 else pop()
    }

    val play: (PlayItem) -> Unit = { push(Screen.Player(it)) }
    val openMovie: (Movie) -> Unit = { push(Screen.MovieDetail(it)) }
    val openSeries: (Series) -> Unit = { push(Screen.SeriesDetail(it)) }

    Box(Modifier.fillMaxSize().background(Subli.Bg)) {
        when (val s = stack.last()) {
            Screen.Profiles -> ProfilesScreen(
                state,
                onPicked = { tab = 0; resetTo(Screen.Main) },
                onEdit = { p -> push(Screen.ProfileEdit(p)) },
                onAccounts = { push(Screen.Accounts) }
            )
            is Screen.ProfileEdit -> ProfileEditScreen(state, s.profile) { pop() }
            Screen.Accounts -> AccountScreen(state, canGoBack = stack.size > 1, onBack = { pop() }) {
                resetTo(Screen.Profiles)
            }
            Screen.Main -> MainTabs(state, tab, { tab = it }, openMovie, openSeries, play,
                onSearch = { push(Screen.Search) },
                onProfiles = { state.leaveProfile(); resetTo(Screen.Profiles) },
                onSettings = { push(Screen.Settings) })
            is Screen.MovieDetail -> MovieDetailScreen(state, s.movie, play, openMovie) { pop() }
            is Screen.SeriesDetail -> SeriesDetailScreen(state, s.series, play) { pop() }
            is Screen.Player -> PlayerScreen(state, s.item) { pop() }
            Screen.Search -> SearchScreen(state, openMovie, openSeries, play) { pop() }
            Screen.Settings -> SettingsScreen(state,
                onAccounts = { push(Screen.Accounts) },
                onProfiles = { state.leaveProfile(); resetTo(Screen.Profiles) }) { pop() }
        }
    }
}

@Composable
private fun MainTabs(
    state: AppState,
    tab: Int,
    onTab: (Int) -> Unit,
    onMovie: (Movie) -> Unit,
    onSeries: (Series) -> Unit,
    onPlay: (PlayItem) -> Unit,
    onSearch: () -> Unit,
    onProfiles: () -> Unit,
    onSettings: () -> Unit
) {
    val barH = 96.dp
    Box(Modifier.fillMaxSize()) {
        when (tab) {
            0 -> HomeScreen(state, onMovie, onSeries, onPlay, onSearch, onProfiles, onSettings, barH)
            1 -> LiveScreen(state, sportsOnly = false, bottomPadding = barH, onFullscreen = onPlay)
            2 -> LiveScreen(state, sportsOnly = true, bottomPadding = barH, onFullscreen = onPlay)
            else -> LibraryScreen(state, barH, onMovie, onSeries)
        }
        // barra inferior flotante
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)
                .fillMaxWidth().height(70.dp)
                .background(Color(0xF0151517), RoundedCornerShape(26.dp))
                .border(1.dp, Subli.Line, RoundedCornerShape(26.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TABS.forEachIndexed { i, t ->
                val sel = i == tab
                Column(
                    Modifier.weight(1f).fillMaxSize()
                        .subliClick(RoundedCornerShape(20.dp)) { onTab(i) }
                        .background(if (sel) Color(0x33D90A14) else Color.Transparent, RoundedCornerShape(20.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(t.icon, fontSize = 20.sp, color = if (sel) Subli.Red else Subli.Text)
                    Text(t.label, fontSize = 12.sp, color = if (sel) Subli.Red else Subli.Text,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}
