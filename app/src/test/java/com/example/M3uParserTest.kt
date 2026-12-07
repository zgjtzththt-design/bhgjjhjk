package com.example

import com.example.data.model.ArabCountriesCatalog
import com.example.data.parser.M3uParser
import com.example.data.settings.ChannelSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test
    fun `parses arabic m3u playlist extracting name logo group and stream url`() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="AlJazeera.qa" tvg-logo="https://example.com/aj.png" group-title="News",Al Jazeera Arabic (1080p)
            https://live-hls-web-aja.getaj.net/AJA/index.m3u8
            #EXTINF:-1 tvg-logo="" group-title="Sports;General",beIN Sports News
            #EXTVLCOPT:http-user-agent=CustomAgent/1.0
            http://stream.example.com/sports/live.m3u8
            #EXTINF:-1 group-title="Undefined",Al Arabiya
            https://stream.example.com/arabiya.m3u8
            #EXTINF:-1 group-title="News",Duplicate Stream
            https://live-hls-web-aja.getaj.net/AJA/index.m3u8
        """.trimIndent()

        val channels = M3uParser.parse(sampleM3u)

        assertEquals(3, channels.size)

        assertEquals("Al Jazeera Arabic (1080p)", channels[0].name)
        assertEquals("https://example.com/aj.png", channels[0].logoUrl)
        assertEquals("News", channels[0].groupTitle)
        assertEquals("https://live-hls-web-aja.getaj.net/AJA/index.m3u8", channels[0].streamUrl)

        assertEquals("beIN Sports News", channels[1].name)
        assertNull(channels[1].logoUrl)
        assertEquals("Sports", channels[1].groupTitle)
        assertEquals("CustomAgent/1.0", channels[1].userAgent)

        assertEquals("Al Arabiya", channels[2].name)
        assertEquals("عام", channels[2].groupTitle)

        val smartCategories = M3uParser.groupByCategory(channels, ChannelSortOrder.SMART)
        assertEquals(3, smartCategories.size)
        assertEquals("الأخبار", smartCategories[0].displayTitle)
        assertEquals("الرياضة", smartCategories[1].displayTitle)
        assertEquals("عام", smartCategories[2].displayTitle)

        val alphaCategories = M3uParser.groupByCategory(channels, ChannelSortOrder.ALPHABETICAL)
        assertEquals(3, alphaCategories.size)
    }

    @Test
    fun `arab countries catalog contains 22 countries with valid iptv-org urls`() {
        val countries = ArabCountriesCatalog.countries
        assertEquals(22, countries.size)
        assertTrue(countries.any { it.code == "sa" && it.playlistUrl == "https://iptv-org.github.io/iptv/countries/sa.m3u" })
        assertTrue(countries.any { it.code == "eg" && it.playlistUrl == "https://iptv-org.github.io/iptv/countries/eg.m3u" })
        assertTrue(countries.all { it.flagEmoji.isNotBlank() && it.nameAr.isNotBlank() })
    }
}
