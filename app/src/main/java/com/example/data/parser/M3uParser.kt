package com.example.data.parser

import com.example.data.model.ArabCountriesCatalog
import com.example.data.model.ArabCountry
import com.example.data.model.ChannelCategory
import com.example.data.model.TvChannel
import com.example.data.settings.ChannelSortOrder
import java.text.Collator
import java.util.Locale

/**
 * Parses IPTV M3U playlists (#EXTM3U / #EXTINF) into structured [TvChannel] items,
 * normalizes categories, infers missing Arabic categories & countries, and orders rows/channels cleanly.
 */
object M3uParser {

    private val tvgLogoRegex = Regex("""tvg-logo\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val tvgIdRegex = Regex("""tvg-id\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val groupTitleRegex = Regex("""group-title\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val extinfUserAgentRegex = Regex("""http-user-agent\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val extinfReferrerRegex = Regex("""http-referrer\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val naturalChunkRegex = Regex("""(\d+|\D+)""")

    private val arabicCollator: Collator = Collator.getInstance(Locale.forLanguageTag("ar")).apply {
        strength = Collator.SECONDARY
    }

    private val canonicalCategories = mapOf(
        "news" to "News",
        "sports" to "Sports",
        "sport" to "Sports",
        "general" to "General",
        "movies" to "Movies",
        "movie" to "Movies",
        "cinema" to "Movies",
        "series" to "Series",
        "drama" to "Series",
        "documentary" to "Documentary",
        "documentaries" to "Documentary",
        "religious" to "Religious",
        "religion" to "Religious",
        "islamic" to "Religious",
        "kids" to "Kids",
        "children" to "Kids",
        "animation" to "Animation",
        "entertainment" to "Entertainment",
        "family" to "Family",
        "culture" to "Culture",
        "music" to "Music",
        "education" to "Education",
        "educational" to "Education",
        "business" to "Business",
        "economy" to "Business",
        "lifestyle" to "Lifestyle",
        "comedy" to "Comedy",
        "cooking" to "Cooking",
        "food" to "Cooking",
        "science" to "Science",
        "travel" to "Travel",
        "classic" to "Classic",
        "legislative" to "Legislative",
        "shop" to "Shop",
        "shopping" to "Shop",
        "weather" to "Weather",
        "auto" to "Auto",
        "history" to "Culture",
        "public" to "General",
        "regional" to "General",
        "local" to "General",
    )

    private val flagshipChannelPatterns: List<Pair<Regex, Int>> = listOf(
        // Top News
        Regex("""\b(al\s*jazeera|الجزيرة)\b""", RegexOption.IGNORE_CASE) to 1,
        Regex("""\b(al\s*arabiya|العربية)\b""", RegexOption.IGNORE_CASE) to 2,
        Regex("""\b(al\s*hadath|الحدث)\b""", RegexOption.IGNORE_CASE) to 3,
        Regex("""\b(sky\s*news\s*arabia|سكاي\s*نيوز)\b""", RegexOption.IGNORE_CASE) to 4,
        Regex("""\b(asharq|الشرق\s*(للأخبار|بلومبرغ)?)\b""", RegexOption.IGNORE_CASE) to 5,
        Regex("""\b(al\s*ekhbariya|الإخبارية)\b""", RegexOption.IGNORE_CASE) to 6,
        Regex("""\b(al\s*qahera|القاهرة\s*الإخبارية)\b""", RegexOption.IGNORE_CASE) to 7,
        Regex("""\b(france\s*24|فرانس\s*24|bbc\s*arabic|dw\s*arabic|trt\s*(arab|عربي))\b""", RegexOption.IGNORE_CASE) to 8,
        // Top Sports
        Regex("""\b(bein\s*sports?|بي\s*إن)\b""", RegexOption.IGNORE_CASE) to 10,
        Regex("""\b(ssc\s*sport|ssc\b|السعودية\s*الرياضية|ksa\s*sport)\b""", RegexOption.IGNORE_CASE) to 11,
        Regex("""\b(abu\s*dhabi\s*sport|ad\s*sport|أبو\s*ظبي\s*الرياضية)\b""", RegexOption.IGNORE_CASE) to 12,
        Regex("""\b(dubai\s*sport|دبي\s*الرياضية)\b""", RegexOption.IGNORE_CASE) to 13,
        Regex("""\b(alkass|al\s*kass|الكأس|الكاس)\b""", RegexOption.IGNORE_CASE) to 14,
        Regex("""\b(on\s*time\s*sport|ontime|أون\s*تايم)\b""", RegexOption.IGNORE_CASE) to 15,
        Regex("""\b(arryadia|الرياضية\s*المغربية)\b""", RegexOption.IGNORE_CASE) to 16,
        // Top General / Entertainment / Movies / Drama
        Regex("""\bmbc\s*1\b""", RegexOption.IGNORE_CASE) to 20,
        Regex("""\bmbc\s*(2|3|4|5|action|drama|max|masr|iraq)\b""", RegexOption.IGNORE_CASE) to 21,
        Regex("""\b(saudi\s*tv|al\s*oula|السعودية|الأولى)\b""", RegexOption.IGNORE_CASE) to 22,
        Regex("""\b(rotana|روتانا)\b""", RegexOption.IGNORE_CASE) to 23,
        Regex("""\b(dmc|on\s*e\b|on\s*drama|cbc|al\s*nahar|النهار|al\s*hayat|الحياة)\b""", RegexOption.IGNORE_CASE) to 24,
        Regex("""\b(dubai\s*tv|sama\s*dubai|تلفزيون\s*دبي|abu\s*dhabi\s*tv|أبو\s*ظبي|emarate)\b""", RegexOption.IGNORE_CASE) to 25,
        Regex("""\b(kuwait|الكويت|qatar|قطر|oman|عمان|bahrain|البحرين)\b""", RegexOption.IGNORE_CASE) to 26,
        Regex("""\b(roya|رؤيا|jordan|الأردن|lbci|mtv\s*lebanon|al\s*jadeed|الجديد)\b""", RegexOption.IGNORE_CASE) to 27,
        Regex("""\b(2m\b|medi\s*1|el\s*bilad|ennahar|nessma|el\s*hiwar|al\s*sumaria|al\s*sharqiya)\b""", RegexOption.IGNORE_CASE) to 28,
        // Top Religious / Documentary / Kids
        Regex("""\b(quran|القرآن|makkah|مكة|sunnah|السنة|iqraa|اقرأ|al\s*majd|المجد|resalah|الرسالة)\b""", RegexOption.IGNORE_CASE) to 30,
        Regex("""\b(national\s*geographic|nat\s*geo|الوثائقية)\b""", RegexOption.IGNORE_CASE) to 31,
        Regex("""\b(spacetoon|سبيستون|majid|ماجد|toyor|طيور\s*الجنة|karameesh|كراميش|cartoon\s*network)\b""", RegexOption.IGNORE_CASE) to 32,
    )

    fun parse(
        content: String,
        defaultCategory: String = "عام",
        country: ArabCountry? = null,
    ): List<TvChannel> {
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

                    val commaIndex = findExtinfTitleCommaIndex(line)
                    val extractedName = if (commaIndex != -1 && commaIndex + 1 < line.length) {
                        line.substring(commaIndex + 1).trim()
                    } else {
                        ""
                    }
                    pendingName = extractedName.ifEmpty { "قناة بث مباشر" }
                    pendingUserAgent = extinfUserAgentRegex.find(line)?.groupValues?.getOrNull(1)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    pendingReferrer = extinfReferrerRegex.find(line)?.groupValues?.getOrNull(1)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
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
                        val cleanName = cleanChannelName(name)
                        val groupCountry = ArabCountriesCatalog.findByCountryName(pendingGroup)
                        val resolvedCountry = country ?: ArabCountriesCatalog.findByTvgId(pendingTvgId) ?: groupCountry
                        val effectiveRawGroup = if (groupCountry != null) defaultCategory else pendingGroup
                        val resolvedGroup = resolveChannelCategory(
                            rawCategory = effectiveRawGroup,
                            channelName = cleanName,
                            defaultCategory = defaultCategory,
                        )
                        val idPrefix = resolvedCountry?.code ?: pendingTvgId ?: cleanName
                        val id = "${idPrefix}_${channels.size}"
                        channels.add(
                            TvChannel(
                                id = id,
                                name = cleanName,
                                logoUrl = pendingLogo,
                                groupTitle = resolvedGroup,
                                streamUrl = line,
                                tvgId = pendingTvgId,
                                userAgent = pendingUserAgent,
                                referrer = pendingReferrer,
                                countryCode = resolvedCountry?.code,
                                countryNameAr = resolvedCountry?.nameAr,
                                countryFlag = resolvedCountry?.flagEmoji,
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
        val grouped = channels.groupBy {
            normalizeGroupTitle(it.groupTitle, defaultCategory)
        }

        val sortedEntries = when (sortOrder) {
            ChannelSortOrder.SMART -> grouped.entries.sortedWith(
                compareBy<Map.Entry<String, List<TvChannel>>> { categoryPriority(it.key) }
                    .thenByDescending { it.value.size }
                    .thenComparator { a, b ->
                        compareArabicNatural(
                            translateCategoryToArabic(a.key),
                            translateCategoryToArabic(b.key),
                        )
                    }
            )
            ChannelSortOrder.ALPHABETICAL -> grouped.entries.sortedWith { a, b ->
                compareArabicNatural(
                    translateCategoryToArabic(a.key),
                    translateCategoryToArabic(b.key),
                )
            }
            ChannelSortOrder.MOST_CHANNELS -> grouped.entries.sortedWith(
                compareByDescending<Map.Entry<String, List<TvChannel>>> { it.value.size }
                    .thenComparator { a, b ->
                        compareArabicNatural(
                            translateCategoryToArabic(a.key),
                            translateCategoryToArabic(b.key),
                        )
                    }
            )
        }

        return sortedEntries.map { (key, list) ->
            val sortedChannels = sortChannels(list, sortOrder)
            ChannelCategory(
                title = key,
                displayTitle = translateCategoryToArabic(key),
                channels = sortedChannels,
            )
        }
    }

    fun sortChannels(
        channels: List<TvChannel>,
        sortOrder: ChannelSortOrder = ChannelSortOrder.SMART,
    ): List<TvChannel> {
        return when (sortOrder) {
            ChannelSortOrder.SMART -> channels.sortedWith(
                compareBy<TvChannel> { com.example.data.model.TunisiaChannelsCatalog.rankFor(it) ?: flagshipRank(it.name) }
                    .thenByDescending { !it.logoUrl.isNullOrBlank() }
                    .thenByDescending { qualityHintScore(it.name) }
                    .thenByDescending { it.streamUrl.startsWith("https://", ignoreCase = true) }
                    .thenComparator { a, b -> compareArabicNatural(a.name, b.name) }
            )
            ChannelSortOrder.ALPHABETICAL -> channels.sortedWith { a, b ->
                compareArabicNatural(a.name, b.name)
            }
            ChannelSortOrder.MOST_CHANNELS -> channels.sortedWith(
                compareBy<TvChannel> { com.example.data.model.TunisiaChannelsCatalog.rankFor(it) ?: flagshipRank(it.name) }
                    .thenByDescending { !it.logoUrl.isNullOrBlank() }
                    .thenComparator { a, b -> compareArabicNatural(a.name, b.name) }
            )
        }
    }

    fun isGenericCategory(category: String?): Boolean {
        val normalized = category?.trim()?.lowercase().orEmpty()
        return normalized.isEmpty() ||
            normalized == "general" ||
            normalized == "undefined" ||
            normalized == "other" ||
            normalized == "عام" ||
            normalized == "قنوات عامة"
    }

    fun isArabicChannel(channel: TvChannel): Boolean {
        if (!channel.countryCode.isNullOrBlank()) return true
        val lowerGroup = channel.groupTitle.lowercase()
        if (lowerGroup.contains("arab") || lowerGroup.contains("mena") || lowerGroup.contains("عرب")) {
            return true
        }
        if (channel.name.any { it in '\u0600'..'\u06FF' }) return true
        val lowerName = channel.name.lowercase()
        return arabicChannelKeywords.any { lowerName.contains(it) }
    }

    private val arabicChannelKeywords = listOf(
        "arabic", "arabiya", "jazeera", "hadath", "asharq", "sky news arabia",
        "al hiwar", "alhiwar", "mbc", "rotana", "bein", "bbc arabic",
        "france 24 arabic", "dw arabic", "rt arabic", "trt arabi", "al araby",
    )

    private fun findExtinfTitleCommaIndex(line: String): Int {
        var inSingleQuote = false
        var inDoubleQuote = false
        for (i in line.indices) {
            when (val ch = line[i]) {
                '"' -> if (!inSingleQuote) inDoubleQuote = !inDoubleQuote
                '\'' -> if (!inDoubleQuote) inSingleQuote = !inSingleQuote
                ',' -> if (!inSingleQuote && !inDoubleQuote) return i
            }
        }
        return line.lastIndexOf(',')
    }

    private fun normalizeGroupTitle(raw: String?, defaultCategory: String): String {
        if (raw.isNullOrBlank()) return defaultCategory
        val tokens = raw.split(';', ',')
            .map { it.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.equals("Undefined", ignoreCase = true) &&
                    !it.equals("Other", ignoreCase = true)
            }
        if (tokens.isEmpty()) return defaultCategory

        // Prefer the highest-priority specific category over generic "General"
        val canonicalTokens = tokens.map { token ->
            canonicalCategories[token.lowercase()] ?: token
        }
        val specific = canonicalTokens
            .filter { !it.equals("General", ignoreCase = true) }
            .minByOrNull { categoryPriority(it) }
        return specific ?: canonicalTokens.first()
    }

    private fun resolveChannelCategory(
        rawCategory: String,
        channelName: String,
        defaultCategory: String,
    ): String {
        if (!isGenericCategory(rawCategory) && rawCategory != defaultCategory) {
            return rawCategory
        }
        val lowerName = channelName.lowercase()
        val inferred = when {
            lowerName.contains("sport") || lowerName.contains("bein") || lowerName.contains("ssc") ||
                lowerName.contains("alkass") || lowerName.contains("arryadia") ||
                channelName.contains("الرياض") || channelName.contains("رياض") || channelName.contains("الكأس") -> "Sports"
            lowerName.contains("news") || lowerName.contains("jazeera") || lowerName.contains("arabiya") ||
                lowerName.contains("hadath") || lowerName.contains("ekhbariya") ||
                channelName.contains("الإخبار") || channelName.contains("الأخبار") ||
                channelName.contains("الجزيرة") || channelName.contains("العربية") || channelName.contains("الحدث") -> "News"
            lowerName.contains("quran") || lowerName.contains("sunnah") || lowerName.contains("iqraa") ||
                lowerName.contains("majd") || lowerName.contains("resalah") ||
                channelName.contains("القرآن") || channelName.contains("السنة") ||
                channelName.contains("اقرأ") || channelName.contains("المجد") || channelName.contains("إسلام") -> "Religious"
            lowerName.contains("kids") || lowerName.contains("spacetoon") || lowerName.contains("mbc3") ||
                lowerName.contains("mbc 3") || lowerName.contains("majid") || lowerName.contains("toyor") ||
                lowerName.contains("cartoon") || channelName.contains("أطفال") ||
                channelName.contains("سبيستون") || channelName.contains("طيور") -> "Kids"
            lowerName.contains("documentary") || lowerName.contains("nat geo") || lowerName.contains("national geographic") ||
                channelName.contains("الوثائق") -> "Documentary"
            lowerName.contains("cinema") || lowerName.contains("aflam") || lowerName.contains("movies") ||
                lowerName.contains("mbc2") || lowerName.contains("mbc 2") ||
                channelName.contains("أفلام") || channelName.contains("سينما") -> "Movies"
            lowerName.contains("drama") || lowerName.contains("series") || lowerName.contains("hikayat") ||
                channelName.contains("دراما") || channelName.contains("مسلسلات") -> "Series"
            lowerName.contains("music") || lowerName.contains("aghani") ||
                channelName.contains("موسيقى") || channelName.contains("أغاني") -> "Music"
            else -> null
        }
        return inferred ?: rawCategory
    }

    private fun flagshipRank(name: String): Int {
        for ((regex, rank) in flagshipChannelPatterns) {
            if (regex.containsMatchIn(name)) {
                return rank
            }
        }
        return 1000
    }

    private fun qualityHintScore(name: String): Int {
        val lower = name.lowercase()
        return when {
            lower.contains("4k") || lower.contains("2160p") || lower.contains("uhd") -> 4
            lower.contains("1080p") || lower.contains("fhd") -> 3
            lower.contains("720p") || lower.contains(" hd") || lower.endsWith("hd") -> 2
            lower.contains("576p") || lower.contains("480p") -> 1
            else -> 0
        }
    }

    private fun compareArabicNatural(a: String, b: String): Int {
        val aIsArabic = a.any { it in '\u0600'..'\u06FF' }
        val bIsArabic = b.any { it in '\u0600'..'\u06FF' }
        if (aIsArabic != bIsArabic) {
            // Display Arabic-script titles before Latin-script titles for clean Arabic TV scanning
            return if (aIsArabic) -1 else 1
        }

        val aChunks = naturalChunkRegex.findAll(a.trim()).map { it.value }.toList()
        val bChunks = naturalChunkRegex.findAll(b.trim()).map { it.value }.toList()
        val limit = minOf(aChunks.size, bChunks.size)

        for (i in 0 until limit) {
            val left = aChunks[i]
            val right = bChunks[i]
            val leftNum = left.toLongOrNull()
            val rightNum = right.toLongOrNull()
            val cmp = if (leftNum != null && rightNum != null) {
                leftNum.compareTo(rightNum)
            } else {
                arabicCollator.compare(left, right)
            }
            if (cmp != 0) return cmp
        }
        return aChunks.size.compareTo(bChunks.size)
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
            "entertainment" -> 5
            "kids" -> 6
            "documentary" -> 7
            "religious" -> 8
            "family" -> 9
            "culture" -> 10
            "education" -> 11
            "music" -> 12
            "cooking" -> 13
            "business" -> 14
            "lifestyle" -> 15
            "comedy" -> 16
            "animation" -> 17
            "science" -> 18
            "travel" -> 19
            "classic" -> 20
            "legislative" -> 21
            "weather" -> 22
            "auto" -> 23
            "shop" -> 24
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
            "interactive" -> "تفاعلية"
            "outdoor" -> "خارجية"
            "relax" -> "استرخاء"
            else -> category
        }
    }
}
