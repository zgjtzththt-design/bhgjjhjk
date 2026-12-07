package com.example.data.repository

import com.example.data.model.ArabCountriesCatalog
import com.example.data.model.ArabCountry
import com.example.data.model.TvChannel
import com.example.data.parser.M3uParser
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
     * Fetches the complete Arabic channels catalog by combining:
     * 1. All 22 Arab country playlists (preserving country flag & name metadata)
     * 2. The global Arabic language playlist (languages/ara.m3u)
     * 3. Optional MENA regional channels (regions/mena.m3u) when enabled
     *
     * Merges and enriches duplicate stream URLs so each channel retains the best logo,
     * most specific category, and Arab country badge.
     */
    suspend fun fetchArabicChannels(includeMenaExtra: Boolean = true): Result<List<TvChannel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                coroutineScope {
                    val countryDeferreds = ArabCountriesCatalog.countries.map { country ->
                        async {
                            runCatching { fetchPlaylistChannels(country.playlistUrl, country) }
                                .getOrDefault(emptyList())
                        }
                    }
                    val araDeferred = async {
                        runCatching { fetchPlaylistChannels(arabicPlaylistUrl, country = null) }
                            .getOrDefault(emptyList())
                    }
                    val menaDeferred = if (includeMenaExtra) {
                        async {
                            runCatching { fetchPlaylistChannels(menaPlaylistUrl, country = null) }
                                .getOrDefault(emptyList())
                        }
                    } else {
                        null
                    }

                    val countryChannels = countryDeferreds.awaitAll().flatten()
                    val araChannels = araDeferred.await()
                    val menaChannels = menaDeferred?.await().orEmpty()

                    val merged = LinkedHashMap<String, TvChannel>(
                        countryChannels.size + araChannels.size + menaChannels.size
                    )

                    fun mergeIntoCatalog(sourceList: List<TvChannel>) {
                        for (incoming in sourceList) {
                            val key = normalizeStreamKey(incoming.streamUrl)
                            val existing = merged[key]
                            if (existing == null) {
                                merged[key] = incoming
                            } else {
                                merged[key] = mergeChannelMetadata(existing, incoming)
                            }
                        }
                    }

                    // Country playlists first so channels get their country flag & name,
                    // followed by global Arabic language list and optional MENA list.
                    mergeIntoCatalog(countryChannels)
                    mergeIntoCatalog(araChannels)
                    mergeIntoCatalog(menaChannels)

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
                val channels = fetchPlaylistChannels(country.playlistUrl, country = country)
                if (channels.isEmpty()) {
                    throw IOException("لا توجد قنوات بث مباشر متاحة حالياً لدولة ${country.nameAr}")
                }
                channels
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
        )
    }

    companion object {
        const val ARABIC_PLAYLIST_URL = "https://iptv-org.github.io/iptv/languages/ara.m3u"
        const val MENA_PLAYLIST_URL = "https://iptv-org.github.io/iptv/regions/mena.m3u"

        private fun defaultOkHttpClient(): OkHttpClient {
            val dispatcher = Dispatcher().apply {
                maxRequests = 32
                maxRequestsPerHost = 16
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
