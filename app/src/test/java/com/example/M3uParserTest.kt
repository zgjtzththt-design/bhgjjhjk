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
            #EXTINF:-1 tvg-logo="" group-title="General;Sports",beIN Sports News
            #EXTVLCOPT:http-user-agent=CustomAgent/1.0
            http://stream.example.com/sports/live.m3u8
            #EXTINF:-1 group-title="Undefined",قناة عامة غير مصنفة
            https://stream.example.com/general.m3u8
            #EXTINF:-1 group-title="Undefined",القرآن الكريم
            https://stream.example.com/quran.m3u8
            #EXTINF:-1 group-title="News",Duplicate Stream
            https://live-hls-web-aja.getaj.net/AJA/index.m3u8
        """.trimIndent()

        val saudi = ArabCountriesCatalog.countries.first { it.code == "sa" }
        val channels = M3uParser.parse(sampleM3u, country = saudi)

        assertEquals(4, channels.size)

        assertEquals("Al Jazeera Arabic (1080p)", channels[0].name)
        assertEquals("https://example.com/aj.png", channels[0].logoUrl)
        assertEquals("News", channels[0].groupTitle)
        assertEquals("https://live-hls-web-aja.getaj.net/AJA/index.m3u8", channels[0].streamUrl)
        assertEquals("sa", channels[0].countryCode)
        assertEquals("السعودية", channels[0].countryNameAr)

        assertEquals("beIN Sports News", channels[1].name)
        assertNull(channels[1].logoUrl)
        assertEquals("Sports", channels[1].groupTitle)
        assertEquals("CustomAgent/1.0", channels[1].userAgent)

        assertEquals("قناة عامة غير مصنفة", channels[2].name)
        assertEquals("عام", channels[2].groupTitle)

        // Inferred from Arabic channel name when group-title is Undefined
        assertEquals("القرآن الكريم", channels[3].name)
        assertEquals("Religious", channels[3].groupTitle)

        val smartCategories = M3uParser.groupByCategory(channels, ChannelSortOrder.SMART)
        assertEquals(4, smartCategories.size)
        assertEquals("الأخبار", smartCategories[0].displayTitle)
        assertEquals("الرياضة", smartCategories[1].displayTitle)
        assertEquals("دينية", smartCategories[2].displayTitle)
        assertEquals("عام", smartCategories[3].displayTitle)
    }

    @Test
    fun `smart and alphabetical sorting orders flagship and numbered channels naturally`() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-logo="https://example.com/10.png" group-title="General",Channel 10
            https://stream.example.com/ch10.m3u8
            #EXTINF:-1 tvg-logo="https://example.com/2.png" group-title="General",Channel 2
            https://stream.example.com/ch2.m3u8
            #EXTINF:-1 tvg-logo="https://example.com/mbc2.png" group-title="General",MBC 2
            https://stream.example.com/mbc2.m3u8
            #EXTINF:-1 tvg-logo="https://example.com/mbc4.png" group-title="General",MBC 4
            https://stream.example.com/mbc4.m3u8
            #EXTINF:-1 tvg-logo="https://example.com/mbc1.png" group-title="General",MBC 1
            https://stream.example.com/mbc1.m3u8
            #EXTINF:-1 tvg-logo="https://example.com/arabic.png" group-title="General",السعودية الأولى
            https://stream.example.com/sa1.m3u8
        """.trimIndent()

        val channels = M3uParser.parse(sampleM3u)
        val smartCategories = M3uParser.groupByCategory(channels, ChannelSortOrder.SMART)
        val generalSmart = smartCategories.first { it.title == "General" }.channels
        val moviesSmart = smartCategories.first { it.title == "Movies" }.channels

        assertEquals("MBC 2", moviesSmart.single().name)
        assertEquals("MBC 1", generalSmart[0].name)
        assertEquals("MBC 4", generalSmart[1].name)
        assertEquals("السعودية الأولى", generalSmart[2].name)
        assertEquals("Channel 2", generalSmart[3].name)
        assertEquals("Channel 10", generalSmart[4].name)

        val alpha = M3uParser.groupByCategory(channels, ChannelSortOrder.ALPHABETICAL)
            .first { it.title == "General" }.channels
        assertEquals("السعودية الأولى", alpha[0].name)
        assertEquals("Channel 2", alpha[1].name)
        assertEquals("Channel 10", alpha[2].name)
    }

    @Test
    fun `arab countries catalog contains 22 countries with valid iptv-org urls`() {
        val countries = ArabCountriesCatalog.countries
        assertEquals(22, countries.size)
        assertTrue(countries.any { it.code == "sa" && it.playlistUrl == "https://iptv-org.github.io/iptv/countries/sa.m3u" })
        assertTrue(countries.any { it.code == "eg" && it.playlistUrl == "https://iptv-org.github.io/iptv/countries/eg.m3u" })
        assertTrue(countries.all { it.flagEmoji.isNotBlank() && it.nameAr.isNotBlank() })
    }

    @Test
    fun `tunisia catalog enriches live streams in 1-to-10 rank order and tracks unavailable entries`() {
        val tn = ArabCountriesCatalog.countries.first { it.code == "tn" }
        val sampleTnM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="ElWatania2.tn@SD",El Watania 2 (1080p)
            https://sw1.tanitweb.net/TunisiaTV/_definst_/watania2/playlist.m3u8?DVR
            #EXTINF:-1 tvg-id="ElWatania1.tn@SD",El Watania 1 (1080i)
            https://sw1.tanitweb.net/TunisiaTV/_definst_/watania1/chunklist.m3u8
            #EXTINF:-1 tvg-id="ElWatania1.tn@SD",El Watania 1 (1080p)
            https://sw1.tanitweb.net/TunisiaTV/_definst_/watania1/playlist.m3u8?DVR
        """.trimIndent()

        val parsed = M3uParser.parse(sampleTnM3u, country = tn)
        val enriched = com.example.data.model.TunisiaChannelsCatalog.enrichLiveChannels(parsed, tn)

        assertEquals(2, enriched.size)
        assertEquals("الوطنية 1 (Wataniya 1)", enriched[0].name)
        assertEquals("الوطنية 2 (Wataniya 2)", enriched[1].name)
        assertTrue(enriched[0].streamUrl.contains("playlist.m3u8"))

        val unavailable = com.example.data.model.TunisiaChannelsCatalog.unavailableChannels(enriched)
        assertEquals(8, unavailable.size)
        assertEquals(3, unavailable.first().rank)
        assertEquals("قناة حنبعل", unavailable.first().arabicName)
        assertEquals(10, unavailable.last().rank)
        assertEquals("قرطاج+", unavailable.last().arabicName)
    }

    @Test
    fun `parses inline extinf referrer user-agent and infers country from tvg-id`() {
        val sample = """
            #EXTM3U
            #EXTINF:-1 tvg-id="2MMonde.ma@SD" tvg-logo="https://i.imgur.com/MvpntzA.png" http-referrer="http://www.radio2m.ma/" http-user-agent="Mozilla/5.0" group-title="Business;News",2M Monde, Live
            https://example.com/2m.m3u8
        """.trimIndent()

        val channels = M3uParser.parse(sample)
        assertEquals(1, channels.size)
        val ch = channels.single()
        assertEquals("2M Monde, Live", ch.name)
        assertEquals("News", ch.groupTitle)
        assertEquals("http://www.radio2m.ma/", ch.referrer)
        assertEquals("Mozilla/5.0", ch.userAgent)
        assertEquals("ma", ch.countryCode)
        assertEquals("المغرب", ch.countryNameAr)
    }

    @Test
    fun `filters arabic channels from xtream m3u using country group names and arabic keywords`() {
        val sampleXtream = """
            #EXTM3U
            #EXTINF:-1 tvg-id="" tvg-name="Al Hadath" group-title="United Arab Emirates",Al Hadath
            https://nexonic-iptv.shahrukhalid.workers.dev/live/nexonic/free/1113741681.m3u8
            #EXTINF:-1 tvg-id="" tvg-name="BBC One" group-title="United Kingdom",BBC One
            https://nexonic-iptv.shahrukhalid.workers.dev/live/nexonic/free/999.m3u8
            #EXTINF:-1 tvg-id="" tvg-name="Elyssa TV" group-title="Tunisia",Elyssa TV
            https://nexonic-iptv.shahrukhalid.workers.dev/live/nexonic/free/1625216738.m3u8
        """.trimIndent()

        val parsed = M3uParser.parse(sampleXtream)
        val arabic = parsed.filter { M3uParser.isArabicChannel(it) }

        assertEquals(2, arabic.size)
        assertEquals("ae", arabic[0].countryCode)
        assertEquals("News", arabic[0].groupTitle)
        assertEquals("tn", arabic[1].countryCode)
    }
}
