package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "arabic_tv_settings")

enum class StreamQuality(
    val labelAr: String,
    val shortLabel: String,
    val descriptionAr: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxBitrate: Int,
) {
    AUTO(
        labelAr = "تلقائي (مستحسن)",
        shortLabel = "تلقائي",
        descriptionAr = "يتكيّف تلقائياً حسب سرعة الاتصال",
        maxWidth = Int.MAX_VALUE,
        maxHeight = Int.MAX_VALUE,
        maxBitrate = Int.MAX_VALUE,
    ),
    HIGH(
        labelAr = "عالية (1080p)",
        shortLabel = "1080p",
        descriptionAr = "أعلى دقة متوفرة للبث المباشر",
        maxWidth = 1920,
        maxHeight = 1080,
        maxBitrate = Int.MAX_VALUE,
    ),
    MEDIUM(
        labelAr = "متوسطة (720p)",
        shortLabel = "720p",
        descriptionAr = "توازن ممتاز بين الوضوح والاستقرار",
        maxWidth = 1280,
        maxHeight = 720,
        maxBitrate = 2_500_000,
    ),
    LOW(
        labelAr = "توفير البيانات (480p)",
        shortLabel = "480p",
        descriptionAr = "مناسبة للشبكات البطيئة وتقليل التقطيع",
        maxWidth = 854,
        maxHeight = 480,
        maxBitrate = 1_000_000,
    );

    fun next(): StreamQuality {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class ChannelSortOrder(
    val labelAr: String,
    val descriptionAr: String,
) {
    SMART(
        labelAr = "الترتيب الذكي",
        descriptionAr = "الأخبار والرياضة أولاً، والقنوات ذات الشعارات في المقدمة",
    ),
    ALPHABETICAL(
        labelAr = "أبجدياً (أ - ي)",
        descriptionAr = "ترتيب القنوات والتصنيفات حسب الحروف الأبجدية",
    ),
    MOST_CHANNELS(
        labelAr = "الأكثر قنوات أولاً",
        descriptionAr = "عرض التصنيفات التي تحتوي على أكبر عدد من القنوات أولاً",
    ),
}

enum class OverlayDuration(
    val seconds: Int,
    val labelAr: String,
) {
    SHORT(3, "3 ثوانٍ"),
    NORMAL(5, "5 ثوانٍ"),
    LONG(8, "8 ثوانٍ"),
}

data class AppSettings(
    val streamQuality: StreamQuality = StreamQuality.AUTO,
    val sortOrder: ChannelSortOrder = ChannelSortOrder.SMART,
    val overlayDuration: OverlayDuration = OverlayDuration.NORMAL,
    val includeMenaExtra: Boolean = false,
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val STREAM_QUALITY = stringPreferencesKey("stream_quality")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val OVERLAY_DURATION = stringPreferencesKey("overlay_duration")
        val INCLUDE_MENA_EXTRA = booleanPreferencesKey("include_mena_extra")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            streamQuality = prefs[Keys.STREAM_QUALITY]
                ?.let { runCatching { StreamQuality.valueOf(it) }.getOrNull() }
                ?: StreamQuality.AUTO,
            sortOrder = prefs[Keys.SORT_ORDER]
                ?.let { runCatching { ChannelSortOrder.valueOf(it) }.getOrNull() }
                ?: ChannelSortOrder.SMART,
            overlayDuration = prefs[Keys.OVERLAY_DURATION]
                ?.let { runCatching { OverlayDuration.valueOf(it) }.getOrNull() }
                ?: OverlayDuration.NORMAL,
            includeMenaExtra = prefs[Keys.INCLUDE_MENA_EXTRA] ?: false,
        )
    }

    suspend fun setStreamQuality(quality: StreamQuality) {
        context.settingsDataStore.edit { it[Keys.STREAM_QUALITY] = quality.name }
    }

    suspend fun setSortOrder(order: ChannelSortOrder) {
        context.settingsDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setOverlayDuration(duration: OverlayDuration) {
        context.settingsDataStore.edit { it[Keys.OVERLAY_DURATION] = duration.name }
    }

    suspend fun setIncludeMenaExtra(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.INCLUDE_MENA_EXTRA] = enabled }
    }
}
