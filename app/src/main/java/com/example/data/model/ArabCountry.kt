package com.example.data.model

data class ArabCountry(
    val code: String,
    val nameAr: String,
    val flagEmoji: String,
    val accentHex: Long,
    val englishNames: List<String> = emptyList(),
) {
    val playlistUrl: String
        get() = "https://iptv-org.github.io/iptv/countries/${code.lowercase()}.m3u"
}

object ArabCountriesCatalog {
    val countries: List<ArabCountry> = listOf(
        ArabCountry("sa", "السعودية", "\uD83C\uDDF8\uD83C\uDDE6", 0xFF10B981, listOf("saudi arabia", "ksa", "saudi")),
        ArabCountry("eg", "مصر", "\uD83C\uDDEA\uD83C\uDDEC", 0xFFF59E0B, listOf("egypt")),
        ArabCountry("ae", "الإمارات", "\uD83C\uDDE6\uD83C\uDDEA", 0xFF22D3EE, listOf("united arab emirates", "uae", "emirates")),
        ArabCountry("ma", "المغرب", "\uD83C\uDDF2\uD83C\uDDE6", 0xFFEF4444, listOf("morocco")),
        ArabCountry("dz", "الجزائر", "\uD83C\uDDE9\uD83C\uDDFF", 0xFF10B981, listOf("algeria")),
        ArabCountry("tn", "تونس", "\uD83C\uDDF9\uD83C\uDDF3", 0xFFEF4444, listOf("tunisia")),
        ArabCountry("iq", "العراق", "\uD83C\uDDEE\uD83C\uDDF6", 0xFF38BDF8, listOf("iraq")),
        ArabCountry("jo", "الأردن", "\uD83C\uDDEF\uD83C\uDDF4", 0xFFEF4444, listOf("jordan")),
        ArabCountry("lb", "لبنان", "\uD83C\uDDF1\uD83C\uDDE7", 0xFF10B981, listOf("lebanon")),
        ArabCountry("kw", "الكويت", "\uD83C\uDDF0\uD83C\uDDFC", 0xFF22D3EE, listOf("kuwait")),
        ArabCountry("qa", "قطر", "\uD83C\uDDF6\uD83C\uDDE6", 0xFFA855F7, listOf("qatar")),
        ArabCountry("bh", "البحرين", "\uD83C\uDDE7\uD83C\uDDED", 0xFFEF4444, listOf("bahrain")),
        ArabCountry("om", "عُمان", "\uD83C\uDDF4\uD83C\uDDF2", 0xFF10B981, listOf("oman")),
        ArabCountry("ps", "فلسطين", "\uD83C\uDDF5\uD83C\uDDF8", 0xFF10B981, listOf("palestine", "state of palestine")),
        ArabCountry("sy", "سوريا", "\uD83C\uDDF8\uD83C\uDDFE", 0xFFEF4444, listOf("syria", "syrian arab republic")),
        ArabCountry("ye", "اليمن", "\uD83C\uDDFE\uD83C\uDDEA", 0xFFF59E0B, listOf("yemen")),
        ArabCountry("ly", "ليبيا", "\uD83C\uDDF1\uD83C\uDDFE", 0xFF22D3EE, listOf("libya")),
        ArabCountry("sd", "السودان", "\uD83C\uDDF8\uD83C\uDDE9", 0xFF10B981, listOf("sudan")),
        ArabCountry("mr", "موريتانيا", "\uD83C\uDDF2\uD83C\uDDF7", 0xFFF59E0B, listOf("mauritania")),
        ArabCountry("so", "الصومال", "\uD83C\uDDF8\uD83C\uDDF4", 0xFF38BDF8, listOf("somalia")),
        ArabCountry("dj", "جيبوتي", "\uD83C\uDDE9\uD83C\uDDEF", 0xFF22D3EE, listOf("djibouti")),
        ArabCountry("km", "جزر القمر", "\uD83C\uDDF0\uD83C\uDDF2", 0xFF10B981, listOf("comoros")),
    )

    private val byCode: Map<String, ArabCountry> = countries.associateBy { it.code.lowercase() }

    private val byName: Map<String, ArabCountry> = buildMap {
        for (c in countries) {
            put(c.nameAr.lowercase(), c)
            for (en in c.englishNames) {
                put(en.lowercase(), c)
            }
        }
    }

    fun findByCode(code: String?): ArabCountry? {
        if (code.isNullOrBlank()) return null
        return byCode[code.trim().lowercase()]
    }

    fun findByTvgId(tvgId: String?): ArabCountry? {
        if (tvgId.isNullOrBlank()) return null
        val beforeAt = tvgId.substringBefore('@').trim()
        val suffix = beforeAt.substringAfterLast('.', "").lowercase()
        return findByCode(suffix)
    }

    fun findByCountryName(name: String?): ArabCountry? {
        if (name.isNullOrBlank()) return null
        val normalized = name.trim().lowercase()
        return byName[normalized]
    }
}
