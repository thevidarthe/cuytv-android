package com.cuytv.app

import java.net.URI
import java.security.MessageDigest

internal data class PlaylistChannel(
    val id: String,
    val title: String,
    val group: String,
    val radio: Boolean,
    val address: String
)

internal object LivePlaylist {
    private val attribute = Regex("""([a-zA-Z][a-zA-Z0-9-]*)\s*=\s*(?:"([^"]*)"|([^\s,]+))""")

    fun read(text: String, origin: URI? = null): List<PlaylistChannel> {
        val lines = text.removePrefix("\uFEFF").lineSequence().map(String::trim).filter(String::isNotEmpty)
        require(lines.firstOrNull()?.substringBefore(' ') == "#EXTM3U") { "La lista debe empezar por #EXTM3U." }
        require(lines.none { it.startsWith("#EXT-X-", ignoreCase = true) }) {
            "Este enlace es un medio HLS. Ábrelo con Enlaces directos."
        }
        val channels = linkedMapOf<String, PlaylistChannel>()
        var pending: ChannelInfo? = null
        for (line in lines.drop(1)) {
            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> pending = readInfo(line)
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val group = line.substringAfter(':').trim().take(80)
                    if (group.isNotBlank() && pending?.group.isNullOrBlank()) {
                        pending = pending?.copy(group = group)
                    }
                }
                line.startsWith("#") -> continue
                else -> {
                    val info = pending
                    pending = null
                    if (info == null) continue
                    val address = runCatching { validHttpsUri(origin?.resolve(line)?.toASCIIString() ?: line) }
                        .getOrNull() ?: continue
                    val group = info.group.ifBlank { if (info.radio) "Radio" else "TV en vivo" }
                    val stableKey = if (info.stationId.isBlank()) address.toASCIIString()
                        else "${origin?.host}:${origin?.port}:${origin?.path}:${info.stationId}"
                    val id = MessageDigest.getInstance("SHA-256").digest(stableKey.toByteArray())
                        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                    channels.putIfAbsent(id, PlaylistChannel(id, info.title, group, info.radio, address.toASCIIString()))
                    require(channels.size <= 500) { "La lista admite hasta 500 canales." }
                }
            }
        }
        return channels.values.toList()
    }

    private fun readInfo(line: String): ChannelInfo? {
        var quoted = false
        val separator = line.indexOfFirst { character ->
            if (character == '"') quoted = !quoted
            character == ',' && !quoted
        }
        if (separator < 0) return null
        val tags = attribute.findAll(line.substring(0, separator)).associate { match ->
            match.groupValues[1].lowercase() to (match.groups[2]?.value ?: match.groupValues[3])
        }
        val title = line.substring(separator + 1).trim().ifBlank { tags["tvg-name"].orEmpty().trim() }
        if (title.isBlank()) return null
        return ChannelInfo(title.take(120), tags["group-title"].orEmpty().trim().take(80),
            tags["radio"].equals("true", ignoreCase = true) || tags["tvg-type"].equals("radio", ignoreCase = true),
            tags["tvg-id"].orEmpty().trim().take(120))
    }

    private data class ChannelInfo(val title: String, val group: String, val radio: Boolean, val stationId: String)
}

internal fun validHttpsUri(address: String): URI {
    val uri = runCatching { URI(address) }.getOrNull()
    require(uri?.scheme.equals("https", ignoreCase = true) && uri?.host != null &&
        uri.userInfo == null && uri.fragment == null) { "Escribe una URL HTTPS válida, sin credenciales." }
    return uri
}

internal val playableFormats = setOf("mp4", "m3u8", "mpd", "webm", "mp3", "m4a", "ogg", "aac", "wav", "flac")
