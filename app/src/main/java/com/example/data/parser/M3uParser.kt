package com.example.data.parser

import com.example.data.model.ChannelCategory
import com.example.data.model.TvChannel
import com.example.data.settings.ChannelSortOrder

/**
 * Parses IPTV M3U playlists (#EXTM3U / #EXTINF) into structured [TvChannel] items
 * and groups/sorts them by category (`group-title`).
 */
object M3uParser {

    private val tvgLogoRegex = Regex("""tvg-logo\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val tvgIdRegex = Regex("""tvg-id\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val groupTitleRegex = Regex("""group-title\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)

    fun parse(content: String, defaultCategory: String = "عام"): List<TvChannel> {
        val lines = content.lineSequence()
        val channels = mutableListOf<TvChannel>()
        val seenUrls = HashSet<String>()

        var pendingName: String? = null
        var pendingLogo: String? = null
        var pendingTvgId: String? = null
        var pendingGroup: String = defaultCategory
        var pendingUserAgent: String? = null
        var pendingReferrer: String? = null

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> Unit

                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingLogo = tvgLogoRegex.find(line)?.groupValues?.getOrNull(1)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    pendingTvgId = tvgIdRegex.find(line)?.groupValues?.getOrNull(1)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }

                    val rawGroup = groupTitleRegex.find(line)?.groupValues?.getOrNull(1)?.trim()
                    pendingGroup = normalizeGroupTitle(rawGroup, defaultCategory)

                    val commaIndex = line.lastIndexOf(',')
                    val extractedName = if (commaIndex != -1 && commaIndex + 1 < line.length) {
                        line.substring(commaIndex + 1).trim()
                    } else {
                        ""
                    }
                    pendingName = extractedName.ifEmpty { "قناة بث مباشر" }
                    pendingUserAgent = null
                    pendingReferrer = null
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(":", "").trim()
                    when {
                        opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                            pendingUserAgent = opt.substringAfter("=", "").trim().takeIf { it.isNotEmpty() }
                        }
                        opt.startsWith("http-referrer=", ignoreCase = true) -> {
                            pendingReferrer = opt.substringAfter("=", "").trim().takeIf { it.isNotEmpty() }
                        }
                    }
                }

                line.startsWith("#") -> Unit

                isValidStreamUrl(line) -> {
                    val name = pendingName
                    if (name != null && seenUrls.add(line)) {
                        val id = "${pendingTvgId ?: name}_${channels.size}"
                        channels.add(
                            TvChannel(
                                id = id,
                                name = cleanChannelName(name),
                                logoUrl = pendingLogo,
                                groupTitle = pendingGroup,
                                streamUrl = line,
                                tvgId = pendingTvgId,
                                userAgent = pendingUserAgent,
                                referrer = pendingReferrer,
                            )
                        )
                    }
                    pendingName = null
                    pendingLogo = null
                    pendingTvgId = null
                    pendingGroup = defaultCategory
                    pendingUserAgent = null
                    pendingReferrer = null
                }
            }
        }

        return channels
    }

    fun groupByCategory(
        channels: List<TvChannel>,
        sortOrder: ChannelSortOrder = ChannelSortOrder.SMART,
        defaultCategory: String = "عام",
    ): List<ChannelCategory> {
        val grouped = channels.groupBy { it.groupTitle.ifBlank { defaultCategory } }

        val sortedEntries = when (sortOrder) {
            ChannelSortOrder.SMART -> grouped.entries.sortedWith(
                compareBy<Map.Entry<String, List<TvChannel>>> { categoryPriority(it.key) }
                    .thenByDescending { it.value.size }
                    .thenBy { translateCategoryToArabic(it.key) }
            )
            ChannelSortOrder.ALPHABETICAL -> grouped.entries.sortedBy {
                translateCategoryToArabic(it.key)
            }
            ChannelSortOrder.MOST_CHANNELS -> grouped.entries.sortedWith(
                compareByDescending<Map.Entry<String, List<TvChannel>>> { it.value.size }
                    .thenBy { translateCategoryToArabic(it.key) }
            )
        }

        return sortedEntries.map { (key, list) ->
            val sortedChannels = when (sortOrder) {
                ChannelSortOrder.SMART -> list.sortedWith(
                    compareByDescending<TvChannel> { !it.logoUrl.isNullOrBlank() }
                        .thenByDescending { it.streamUrl.startsWith("https://", ignoreCase = true) }
                        .thenBy { it.name.lowercase() }
                )
                ChannelSortOrder.ALPHABETICAL -> list.sortedBy { it.name.lowercase() }
                ChannelSortOrder.MOST_CHANNELS -> list.sortedWith(
                    compareByDescending<TvChannel> { !it.logoUrl.isNullOrBlank() }
                        .thenBy { it.name.lowercase() }
                )
            }

            ChannelCategory(
                title = key,
                displayTitle = translateCategoryToArabic(key),
                channels = sortedChannels,
            )
        }
    }

    private fun normalizeGroupTitle(raw: String?, defaultCategory: String): String {
        if (raw.isNullOrBlank()) return defaultCategory
        val primary = raw.split(';').firstOrNull()?.trim().orEmpty()
        return when {
            primary.isEmpty() -> defaultCategory
            primary.equals("Undefined", ignoreCase = true) -> defaultCategory
            primary.equals("Other", ignoreCase = true) -> defaultCategory
            else -> primary
        }
    }

    private fun cleanChannelName(raw: String): String {
        return raw.replace(Regex("""\s+"""), " ").trim()
    }

    private fun isValidStreamUrl(url: String): Boolean {
        return url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
    }

    private fun categoryPriority(category: String): Int {
        return when (category.lowercase()) {
            "news" -> 0
            "sports" -> 1
            "general" -> 2
            "movies" -> 3
            "series" -> 4
            "documentary" -> 5
            "religious" -> 6
            "kids" -> 7
            "entertainment" -> 8
            "family" -> 9
            "culture" -> 10
            "music" -> 11
            "education" -> 12
            "business" -> 13
            "lifestyle" -> 14
            "comedy" -> 15
            "cooking" -> 16
            "عام" -> 99
            else -> 50
        }
    }

    fun translateCategoryToArabic(category: String): String {
        return when (category.trim().lowercase()) {
            "news" -> "الأخبار"
            "sports" -> "الرياضة"
            "general" -> "قنوات عامة"
            "entertainment" -> "ترفيه"
            "movies" -> "أفلام"
            "series" -> "مسلسلات"
            "kids" -> "أطفال"
            "documentary" -> "وثائقية"
            "religious" -> "دينية"
            "culture" -> "ثقافة"
            "music" -> "موسيقى"
            "education" -> "تعليمية"
            "business" -> "اقتصاد وأعمال"
            "lifestyle" -> "منوعات"
            "comedy" -> "كوميديا"
            "cooking" -> "طبخ"
            "family" -> "عائلية"
            "science" -> "علوم"
            "travel" -> "سفر وسياحة"
            "animation" -> "رسوم متحركة"
            "classic" -> "كلاسيك"
            "legislative" -> "برلمانية"
            "shop" -> "تسوق"
            "weather" -> "الطقس"
            "auto" -> "سيارات"
            else -> category
        }
    }
}
