package com.example.data.repository

import com.example.data.model.ArabCountry
import com.example.data.model.TvChannel
import com.example.data.parser.M3uParser
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class ChannelRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build(),
    private val arabicPlaylistUrl: String = ARABIC_PLAYLIST_URL,
    private val menaPlaylistUrl: String = MENA_PLAYLIST_URL,
) {

    suspend fun fetchArabicChannels(includeMenaExtra: Boolean = true): Result<List<TvChannel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                coroutineScope {
                    val araDeferred = async { fetchPlaylistChannels(arabicPlaylistUrl) }
                    val menaDeferred = if (includeMenaExtra) {
                        async { runCatching { fetchPlaylistChannels(menaPlaylistUrl) }.getOrDefault(emptyList()) }
                    } else {
                        null
                    }

                    val primary = araDeferred.await()
                    val extra = menaDeferred?.await().orEmpty()

                    val merged = LinkedHashMap<String, TvChannel>(primary.size + extra.size)
                    for (channel in primary) {
                        merged.putIfAbsent(channel.streamUrl, channel)
                    }
                    for (channel in extra) {
                        merged.putIfAbsent(channel.streamUrl, channel)
                    }

                    val result = merged.values.toList()
                    if (result.isEmpty()) {
                        throw IOException("لم يتم العثور على قنوات متاحة في القائمة")
                    }
                    result
                }
            }
        }

    suspend fun fetchCountryChannels(country: ArabCountry): Result<List<TvChannel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val channels = fetchPlaylistChannels(country.playlistUrl)
                if (channels.isEmpty()) {
                    throw IOException("لا توجد قنوات بث مباشر متاحة حالياً لدولة ${country.nameAr}")
                }
                channels
            }
        }

    private fun fetchPlaylistChannels(url: String): List<TvChannel> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "ArabicTV-AndroidTV/1.0")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            val body = response.body?.string()
                ?: throw IOException("استجابة فارغة من الخادم")
            return M3uParser.parse(body)
        }
    }

    companion object {
        const val ARABIC_PLAYLIST_URL = "https://iptv-org.github.io/iptv/languages/ara.m3u"
        const val MENA_PLAYLIST_URL = "https://iptv-org.github.io/iptv/regions/mena.m3u"
    }
}
