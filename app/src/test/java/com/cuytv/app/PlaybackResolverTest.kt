package com.cuytv.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.URI

class PlaybackResolverTest {
    @Test fun readsStandardMediaWithoutEvaluatingScripts() {
        val html = """<video><source src="../live.m3u8?a=1&amp;b=2"><source src="http://example.net/no.mp4"></video>
            <audio src="/r.mp3"></audio><iframe src="/other.mp4"></iframe><script src="/unused.mp4"></script>"""
        assertEquals(listOf("https://media.example/live.m3u8?a=1&b=2", "https://media.example/r.mp3"),
            PlaybackResolver.htmlSources(html, URI("https://media.example/player/watch")))
    }
}
