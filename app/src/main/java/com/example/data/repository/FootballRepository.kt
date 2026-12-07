package com.example.data.repository

import com.example.BuildConfig
import com.example.data.model.FootballMatch
import com.example.data.parser.FootballMatchesParser
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class MissingApiSportKeyException : IOException(
    "مفتاح APISPORT_API_KEY غير مُضاف في لوحة الأسرار (Secrets)"
)

class FootballRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build(),
    private val endpointUrl: String = LIVESCORE_LITE_URL,
) {

    suspend fun fetchLiveMatches(): Result<List<FootballMatch>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = BuildConfig.APISPORT_API_KEY
                .trim()
                .trim('"', '\'')
            if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
                throw MissingApiSportKeyException()
            }

            val request = Request.Builder()
                .url(endpointUrl)
                .get()
                .header("x-api-key", apiKey)
                .header("Accept", "application/json")
                .header("User-Agent", "ArabicTV-AndroidTV/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = when (response.code) {
                        401, 403 -> "مفتاح الخدمة غير صالح أو مرفوض (HTTP ${response.code})"
                        429 -> "تم تجاوز الحد المسموح من الطلبات حالياً (HTTP 429)"
                        else -> "HTTP ${response.code}: ${response.message}"
                    }
                    throw IOException(detail)
                }
                FootballMatchesParser.parse(body)
            }
        }
    }

    companion object {
        const val LIVESCORE_LITE_URL = "https://api.apisport.online/api/v1/livescore/lite"
        private const val PLACEHOLDER_KEY = "MY_APISPORT_API_KEY"
    }
}
