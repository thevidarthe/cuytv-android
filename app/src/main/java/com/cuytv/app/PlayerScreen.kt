package com.cuytv.app

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
@Composable
internal fun PlayerScreen(film: Film, position: Long, onBack: () -> Unit, savePosition: (Long) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val save by rememberUpdatedState(savePosition)
    var failed by remember(film.id) { mutableStateOf(false) }
    val player = remember(film.id) {
        val http = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(CuyNetwork.client(context))
        val data = androidx.media3.datasource.DefaultDataSource.Factory(context, http)
        val media = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context).setDataSourceFactory(data)
        ExoPlayer.Builder(context).setMediaSourceFactory(media).setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000).build().apply {
                if (film.live) setMediaItem(MediaItem.fromUri(film.url)) else setMediaItem(MediaItem.fromUri(film.url), position)
                prepare()
                playWhenReady = true
            }
    }

    DisposableEffect(player, owner) {
        fun persist() {
            if (player.duration > 0) {
                save(if (player.playbackState == Player.STATE_ENDED) 0 else player.currentPosition)
            }
        }
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) persist()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                player.pause()
                persist()
            }
        }
        player.addListener(listener)
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            persist()
            player.release()
        }
    }

    var controls by remember(film.id) { mutableStateOf(true) }
    var zoom by rememberSaveable(film.id) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                (android.view.LayoutInflater.from(ctx).inflate(R.layout.cuy_player, null) as PlayerView).apply {
                    this.player = player
                    keepScreenOn = true
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    setShowFastForwardButton(!film.live)
                    setShowRewindButton(!film.live)
                    setControllerVisibilityListener(PlayerView.ControllerVisibilityListener {
                        controls = it == android.view.View.VISIBLE
                    })
                    requestFocus()
                }
            },
            update = {
                it.resizeMode = if (zoom) androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    else androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            onRelease = { it.player = null }
        )
        if (controls || failed) Column(Modifier.fillMaxWidth().align(Alignment.TopCenter)
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .90f), Color.Transparent)))
            .padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onBack) { Text("‹  Volver", color = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(film.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text(if (film.live) "En vivo · ${film.genre}" else film.genre, color = Color(0xFFFFD38F),
                        style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                if (!film.radio && !film.audio) TextButton(onClick = { zoom = !zoom }) {
                    Text(if (zoom) "Ajustar" else "Ampliar", color = Color.White)
                }
            }
        }
        if (failed) Column(Modifier.align(Alignment.Center).padding(24.dp)
            .background(Canvas, RoundedCornerShape(16.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("No se pudo reproducir ${film.title}.", color = Paper)
            CuyButton("Reintentar", { failed = false; player.prepare(); player.play() })
        }
    }
}