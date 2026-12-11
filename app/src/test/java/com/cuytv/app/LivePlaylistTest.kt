package com.cuytv.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

class LivePlaylistTest {
    private val origin = URI("https://media.example/lista/canales.m3u")

    @Test
    fun readsGroupsRadioAndRelativeLinks() {
        val channels = LivePlaylist.read("\uFEFF" + """
            #EXTM3U
            #EXTINF:-1 tvg-id="canal" group-title="Cultura, educación",Canal, 1
            #EXTVLCOPT:http-referrer=https://extra.example/
            ../directo/canal.m3u8
            #EXTINF:-1 radio="true",Emisora
            #EXTGRP:Independientes
            https://audio.example/live
        """.trimIndent(), origin)
        assertEquals(2, channels.size)
        assertEquals("Canal, 1", channels[0].title)
        assertEquals("Cultura, educación", channels[0].group)
        assertEquals("https://media.example/directo/canal.m3u8", channels[0].address)
        assertFalse(channels[0].radio)
        assertEquals("Independientes", channels[1].group)
        assertTrue(channels[1].radio)
    }

    @Test
    fun discardsInsecureEntriesAndDuplicates() {
        val channels = LivePlaylist.read("""
            #EXTM3U
            #EXTINF:-1,Una
            https://media.example/one.m3u8
            #EXTINF:-1,Repetida
            https://media.example/one.m3u8
            #EXTINF:-1,Sin HTTPS
            http://media.example/two.m3u8
            #EXTINF:-1,Con credenciales
            https://user@media.example/private.m3u8
        """.trimIndent(), origin)
        assertEquals(listOf("Una"), channels.map(PlaylistChannel::title))
    }

    @Test
    fun keepsChannelIdWhenItsPlaybackLinkChanges() {
        val playlist = "#EXTM3U\n#EXTINF:-1 tvg-id=\"canal\",Canal\nhttps://media.example/one.m3u8"
        val old = LivePlaylist.read(playlist + "?key=one", origin).single()
        val next = LivePlaylist.read(playlist + "?key=two", origin).single()
        assertEquals(old.id, next.id)
    }

    @Test
    fun rejectsHlsManifestAsChannelList() {
        assertThrows(IllegalArgumentException::class.java) {
            LivePlaylist.read("#EXTM3U\n#EXT-X-TARGETDURATION:3\n#EXTINF:3,\nsegment.ts", origin)
        }
    }
}
