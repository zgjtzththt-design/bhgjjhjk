package com.example.data.repository

import com.example.data.model.ArabCountry
import com.example.data.model.TunisiaChannelsCatalog
import com.example.data.model.TvChannel
import com.example.data.parser.M3uParser
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request

class ChannelRepository(
    private val client: OkHttpClient = defaultOkHttpClient(),
    private val arabicPlaylistUrl: String = ARABIC_PLAYLIST_URL,
    private val menaPlaylistUrl: String = MENA_PLAYLIST_URL,
) {

    /**
     * Fetches the Arabic-speaking channels catalog from:
     *   https://iptv-org.github.io/iptv/languages/ara.m3u
     * Optionally merges extra regional MENA streams (regions/mena.m3u) when enabled in settings.
     */
    suspend fun fetchArabicChannels(includeMenaExtra: Boolean = false): Result<List<TvChannel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                coroutineScope {
                    val araDeferred = async { fetchPlaylistChannels(arabicPlaylistUrl, country = null) }
                    val menaDeferred = if (includeMenaExtra) {
                        async {
                            runCatching { fetchPlaylistChannels(menaPlaylistUrl, country = null) }
                                .getOrDefault(emptyList())
                        }
                    } else {
                        null
                    }

                    val primary = araDeferred.await()
                    val extra = menaDeferred?.await().orEmpty()

                    val merged = LinkedHashMap<String, TvChannel>(primary.size + extra.size)
                    for (channel in primary) {
                        val key = normalizeStreamKey(channel.streamUrl)
                        merged.putIfAbsent(key, channel)
                    }
                    for (channel in extra) {
                        val key = normalizeStreamKey(channel.streamUrl)
                        val existing = merged[key]
                        if (existing == null) {
                            merged[key] = channel
                        } else {
                            merged[key] = mergeChannelMetadata(existing, channel)
                        }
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
                val channels = fetchCountryPlaylistRaw(country)
                if (channels.isEmpty()) {
                    throw IOException("لا توجد قنوات بث مباشر متاحة حالياً لدولة ${country.nameAr}")
                }
                channels
            }
        }

    private suspend fun fetchCountryPlaylistRaw(country: ArabCountry): List<TvChannel> = coroutineScope {
        if (country.code.equals("tn", ignoreCase = true)) {
            val primaryDeferred = async {
                runCatching { fetchPlaylistChannels(country.playlistUrl, country = country) }
                    .getOrDefault(emptyList())
            }
            val upstreamDeferred = async {
                runCatching { fetchPlaylistChannels(TUNISIA_UPSTREAM_STREAMS_URL, country = country) }
                    .getOrDefault(emptyList())
            }
            val combined = primaryDeferred.await() + upstreamDeferred.await()
            TunisiaChannelsCatalog.enrichLiveChannels(combined, country)
        } else {
            fetchPlaylistChannels(country.playlistUrl, country = country)
        }
    }

    private fun fetchPlaylistChannels(url: String, country: ArabCountry?): List<TvChannel> {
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
            return M3uParser.parse(body, country = country)
        }
    }

    private fun normalizeStreamKey(url: String): String {
        return url.trim().trimEnd('/')
    }

    private fun mergeChannelMetadata(existing: TvChannel, incoming: TvChannel): TvChannel {
        val preferredGroup = when {
            M3uParser.isGenericCategory(existing.groupTitle) &&
                !M3uParser.isGenericCategory(incoming.groupTitle) -> incoming.groupTitle
            else -> existing.groupTitle
        }
        return existing.copy(
            logoUrl = existing.logoUrl ?: incoming.logoUrl,
            groupTitle = preferredGroup,
            tvgId = existing.tvgId ?: incoming.tvgId,
            userAgent = existing.userAgent ?: incoming.userAgent,
            referrer = existing.referrer ?: incoming.referrer,
            countryCode = existing.countryCode ?: incoming.countryCode,
            countryNameAr = existing.countryNameAr ?: incoming.countryNameAr,
            countryFlag = existing.countryFlag ?: incoming.countryFlag,
            descriptionAr = existing.descriptionAr ?: incoming.descriptionAr,
        )
    }

    companion object {
        const val ARABIC_PLAYLIST_URL = "https://iptv-org.github.io/iptv/languages/ara.m3u"
        const val MENA_PLAYLIST_URL = "https://iptv-org.github.io/iptv/regions/mena.m3u"
        const val TUNISIA_UPSTREAM_STREAMS_URL =
            "https://raw.githubusercontent.com/iptv-org/iptv/master/streams/tn.m3u"

        private fun defaultOkHttpClient(): OkHttpClient {
            val dispatcher = Dispatcher().apply {
                maxRequests = 16
                maxRequestsPerHost = 8
            }
            return OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }
    }
}
