package com.cuytv.app

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.ImageLoader
import coil.compose.AsyncImage

private object PosterCache {
    private var loader: ImageLoader? = null
    private var selection: DnsMode? = null

    @Synchronized fun get(context: Context, mode: DnsMode): ImageLoader {
        loader?.takeIf { selection == mode }?.let { return it }
        val app = context.applicationContext
        return ImageLoader.Builder(app).okHttpClient(CuyNetwork.client(app)).build().also {
            loader = it
            selection = mode
        }
    }
}

@Composable
internal fun FilmPoster(film: Film, modifier: Modifier) {
    val context = LocalContext.current
    val mode = CuyNetwork.mode(context)
    val loader = remember(context, mode) { PosterCache.get(context, mode) }
    AsyncImage(model = film.poster, imageLoader = loader, contentDescription = null,
        modifier = modifier, contentScale = ContentScale.Crop)
}
