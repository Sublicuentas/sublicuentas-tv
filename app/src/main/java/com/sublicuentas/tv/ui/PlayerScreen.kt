package com.sublicuentas.tv.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.data.PlayItem
import com.sublicuentas.tv.data.Xtream
import kotlinx.coroutines.delay

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@OptIn(UnstableApi::class)
fun buildPlayer(context: Context): ExoPlayer {
    val http = DefaultHttpDataSource.Factory()
        .setUserAgent(Xtream.UA)
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(12_000)
        .setReadTimeoutMs(20_000)
    val load = DefaultLoadControl.Builder()
        .setBufferDurationsMs(15_000, 60_000, 1_500, 3_000)
        .build()
    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(context).setDataSourceFactory(http))
        .setLoadControl(load)
        .build()
}

fun mediaItemFor(url: String, live: Boolean): MediaItem {
    val b = MediaItem.Builder().setUri(Uri.parse(url))
    if (live && url.endsWith(".m3u8")) b.setMimeType(MimeTypes.APPLICATION_M3U8)
    return b.build()
}

/** Reproductor a pantalla completa. Gira con el teléfono (vertical u horizontal) sin esconder el video. */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(state: AppState, start: PlayItem, onClose: () -> Unit) {
    val context = LocalContext.current
    var item by remember { mutableStateOf(start) }
    var usingAlt by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var buffering by remember { mutableStateOf(true) }
    val player = remember { buildPlayer(context) }

    // pantalla completa, sin barras, sigue el sensor (vertical u horizontal)
    DisposableEffect(Unit) {
        val act = context.findActivity()
        val window = act?.window
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        onDispose {
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (window != null) {
                WindowInsetsControllerCompat(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // cargar el item actual
    LaunchedEffect(item, usingAlt) {
        error = ""
        buffering = true
        val url = if (usingAlt && item.altUrl.isNotBlank()) item.altUrl else item.url
        player.setMediaItem(mediaItemFor(url, item.isLive), if (!item.isLive && item.startMs > 0) item.startMs else C.TIME_UNSET)
        player.prepare()
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(s: Int) {
                buffering = s == Player.STATE_BUFFERING
                if (s == Player.STATE_ENDED && !item.isLive) {
                    state.saveProgress(item.key, player.duration, player.duration, item.title, item.image)
                    val next = item.nextEpisode
                    if (next != null) { item = next; usingAlt = false } else onClose()
                }
            }
            override fun onPlayerError(e: PlaybackException) {
                if (!usingAlt && item.altUrl.isNotBlank()) usingAlt = true
                else error = "No se pudo reproducir. Revisá tu conexión o probá otro canal."
            }
        }
        player.addListener(l)
        onDispose {
            if (!item.isLive && player.duration > 0) {
                state.saveProgress(item.key, player.currentPosition, player.duration, item.title, item.image)
            }
            player.removeListener(l)
            player.release()
        }
    }

    // guarda el progreso cada 15 s (películas y series)
    LaunchedEffect(item) {
        if (item.isLive) return@LaunchedEffect
        while (true) {
            delay(15_000)
            if (player.duration > 0) state.saveProgress(item.key, player.currentPosition, player.duration, item.title, item.image)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    this.player = player
                    useController = true
                    keepScreenOn = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowSubtitleButton(true)
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    controllerShowTimeoutMs = 3500
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Column(Modifier.statusBarsPadding().padding(16.dp)) {
            Text(item.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (item.subtitle.isNotBlank()) Text(item.subtitle, color = Color(0xFFCCCCCC), fontSize = 13.sp)
        }
        Text(
            "✕", color = Color.White, fontSize = 22.sp,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(10.dp)
                .subliClick(RoundedCornerShape(50)) { onClose() }
                .background(Color(0x88000000), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp)
        )
        if (buffering && error.isEmpty()) CircularProgressIndicator(color = Subli.Red, modifier = Modifier.align(Alignment.Center))
        if (error.isNotEmpty()) {
            Text(error, color = Color.White, fontSize = 15.sp,
                modifier = Modifier.align(Alignment.Center).background(Color(0xCC000000), RoundedCornerShape(12.dp)).padding(18.dp))
        }
    }
}

/** Reproductor pequeño (TV en vivo): sin controles; tocarlo abre pantalla completa. */
@OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(item: PlayItem, modifier: Modifier = Modifier, onFullscreen: () -> Unit) {
    val context = LocalContext.current
    val player = remember { buildPlayer(context) }
    var usingAlt by remember(item.key) { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }

    LaunchedEffect(item.key, usingAlt) {
        val url = if (usingAlt && item.altUrl.isNotBlank()) item.altUrl else item.url
        player.setMediaItem(mediaItemFor(url, item.isLive))
        player.prepare()
        player.playWhenReady = true
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(s: Int) { buffering = s == Player.STATE_BUFFERING }
            override fun onPlayerError(e: PlaybackException) { if (!usingAlt) usingAlt = true }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    Box(modifier.background(Color.Black).subliClick(RoundedCornerShape(16.dp)) { onFullscreen() }) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    keepScreenOn = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (buffering) CircularProgressIndicator(color = Subli.Red, modifier = Modifier.align(Alignment.Center))
    }
}
