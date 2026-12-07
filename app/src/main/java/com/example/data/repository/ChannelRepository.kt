package com.example.data.repository

import com.example.data.model.ArabCountriesCatalog
import com.example.data.model.ArabCountry
import com.example.data.model.TunisiaChannelsCatalog
import com.example.data.model.TvChannel
import com.example.data.parser.M3uParser
import com.example.data.settings.AppSettings
import com.example.data.settings.ChannelSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.IOException
import java.net.URLEncoder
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

    private var cachedXtreamKey: String? = null
    private var cachedXtreamArabicChannels: List<TvChannel> = emptyList()

    /**
     * Fetches Arabic channels according to the active player/source configured in Settings:
     * - [ChannelSource.IPTV_ORG]: Fetches `https://iptv-org.github.io/iptv/languages/ara.m3u`
     *   (plus optional MENA regional channels when toggled).
     * - [ChannelSource.XTREAM]: Fetches Xtream server M3U (`get.php?type=m3u_plus&output=m3u8`)
     *   with `player_api.php` fallback, filtering & categorizing all Arabic channels cleanly.
     */
    suspend fun fetchArabicChannels(settings: AppSettings = AppSettings()): Result<List<TvChannel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (settings.channelSource) {
                    ChannelSource.IPTV_ORG -> fetchFromIptvOrg(includeMenaExtra = settings.includeMenaExtra)
                    ChannelSource.XTREAM -> fetchArabicFromXtream(
                        serverUrl = settings.xtreamServerUrl,
                        username = settings.xtreamUsername,
                        password = settings.xtreamPassword,
                    )
                }
            }
        }

    suspend fun fetchCountryChannels(
        country: ArabCountry,
        settings: AppSettings = AppSettings(),
    ): Result<List<TvChannel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (settings.channelSource) {
                    ChannelSource.XTREAM -> {
                        val allXtream = fetchArabicFromXtream(
                            serverUrl = settings.xtreamServerUrl,
                            username = settings.xtreamUsername,
                            password = settings.xtreamPassword,
                        )
                        val countryMatches = allXtream.filter {
                            it.countryCode.equals(country.code, ignoreCase = true)
                        }
                        if (countryMatches.isEmpty()) {
                            throw IOException("لا توجد قنوات متاحة لدولة ${country.nameAr} في مشغل xtream")
                        }
                        if (country.code.equals("tn", ignoreCase = true)) {
                            TunisiaChannelsCatalog.enrichLiveChannels(countryMatches, country)
                        } else {
                            countryMatches
                        }
                    }

                    ChannelSource.IPTV_ORG -> {
                        val channels = fetchCountryPlaylistRaw(country)
                        if (channels.isEmpty()) {
                            throw IOException("لا توجد قنوات بث مباشر متاحة حالياً لدولة ${country.nameAr}")
                        }
                        channels
                    }
                }
            }
        }

    private suspend fun fetchFromIptvOrg(includeMenaExtra: Boolean): List<TvChannel> = coroutineScope {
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

    private fun fetchArabicFromXtream(
        serverUrl: String,
        username: String,
        password: String,
    ): List<TvChannel> {
        val cleanBase = serverUrl.trim().trimEnd('/')
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        if (cleanBase.isEmpty() || cleanUser.isEmpty() || cleanPass.isEmpty()) {
            throw IOException("يرجى إدخال بيانات مشغل xtream بشكل صحيح في الإعدادات")
        }

        val cacheKey = "$cleanBase|$cleanUser|$cleanPass"
        if (cacheKey == cachedXtreamKey && cachedXtreamArabicChannels.isNotEmpty()) {
            return cachedXtreamArabicChannels
        }

        val encUser = URLEncoder.encode(cleanUser, "UTF-8")
        val encPass = URLEncoder.encode(cleanPass, "UTF-8")
        val m3uUrl = "$cleanBase/get.php?username=$encUser&password=$encPass&type=m3u_plus&output=m3u8"

        val parsed = runCatching {
            val body = executeGet(m3uUrl)
            M3uParser.parse(body, country = null)
        }.getOrElse {
            fetchXtreamViaPlayerApi(cleanBase, encUser, encPass)
        }

        val arabicOnly = parsed
            .filter { M3uParser.isArabicChannel(it) }
            .map { ch ->
                ch.copy(userAgent = ch.userAgent ?: BROWSER_USER_AGENT)
            }

        if (arabicOnly.isEmpty()) {
            throw IOException("لم يتم العثور على قنوات عربية في خادم xtream المحدد")
        }

        cachedXtreamKey = cacheKey
        cachedXtreamArabicChannels = arabicOnly
        return arabicOnly
    }

    @Suppress("UNCHECKED_CAST")
    private fun fetchXtreamViaPlayerApi(
        cleanBase: String,
        encUser: String,
        encPass: String,
    ): List<TvChannel> {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val listAdapter = moshi.adapter(List::class.java)

        val catsBody = executeGet("$cleanBase/player_api.php?username=$encUser&password=$encPass&action=get_live_categories")
        val catsRaw = (listAdapter.fromJson(catsBody) as? List<Map<String, Any?>>).orEmpty()
        val catNamesById = catsRaw.associate { cat ->
            (cat["category_id"]?.toString().orEmpty()) to (cat["category_name"]?.toString().orEmpty())
        }

        val streamsBody = executeGet("$cleanBase/player_api.php?username=$encUser&password=$encPass&action=get_live_streams")
        val streamsRaw = (listAdapter.fromJson(streamsBody) as? List<Map<String, Any?>>).orEmpty()

        return streamsRaw.mapIndexedNotNull { idx, item ->
            val streamId = item["stream_id"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
            val name = item["name"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
            val catId = item["category_id"]?.toString().orEmpty()
            val catName = catNamesById[catId].orEmpty()
            val country = ArabCountriesCatalog.findByCountryName(catName)
                ?: ArabCountriesCatalog.findByTvgId(item["epg_channel_id"]?.toString())
            val logo = item["stream_icon"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            val epgId = item["epg_channel_id"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }

            TvChannel(
                id = "xtream_$streamId",
                name = name,
                logoUrl = logo,
                groupTitle = if (country != null) "General" else catName.ifBlank { "عام" },
                streamUrl = "$cleanBase/live/$encUser/$encPass/$streamId.m3u8",
                tvgId = epgId,
                userAgent = BROWSER_USER_AGENT,
                countryCode = country?.code,
                countryNameAr = country?.nameAr,
                countryFlag = country?.flagEmoji,
            )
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
        val body = executeGet(url)
        return M3uParser.parse(body, country = country)
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            return response.body?.string()
                ?: throw IOException("استجابة فارغة من الخادم")
        }
    }

    fun invalidateXtreamCache() {
        cachedXtreamKey = null
        cachedXtreamArabicChannels = emptyList()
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
        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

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
