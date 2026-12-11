package com.cuytv.app

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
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
                setMediaItem(MediaItem.fromUri(film.url), position)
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

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().background(Canvas).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CuyButton("‹  Volver", onBack, primary = false)
            Column {
                Text(film.title, fontWeight = FontWeight.Bold)
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    PlayerView(it).apply {
                        this.player = player
                        keepScreenOn = true
                        setShowNextButton(false)
                        setShowPreviousButton(false)
                        requestFocus()
                    }
                },
                onRelease = { it.player = null }
            )
            if (failed) {
                Column(Modifier.background(Canvas).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No se pudo reproducir esta señal o archivo.")
                    CuyButton("Reintentar", {
                        failed = false
                        player.prepare()
                        player.play()
                    })
                }
            }
        }
    }
}
