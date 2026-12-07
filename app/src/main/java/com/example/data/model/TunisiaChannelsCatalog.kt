package com.example.data.model

data class TunisiaChannelSpec(
    val rank: Int,
    val tvgIdPrefix: String,
    val arabicName: String,
    val englishName: String,
    val descriptionAr: String,
    val category: String,
    val officialLogoUrl: String,
    val aliases: List<String>,
) {
    val displayTitle: String
        get() = "$arabicName ($englishName)"
}

object TunisiaChannelsCatalog {

    val curatedChannels: List<TunisiaChannelSpec> = listOf(
        TunisiaChannelSpec(
            rank = 1,
            tvgIdPrefix = "ElWatania1.tn",
            arabicName = "الوطنية 1",
            englishName = "Wataniya 1",
            descriptionAr = "القناة العامة الأولى في تونس، انطلقت عام 1966.",
            category = "General",
            officialLogoUrl = "https://i.imgur.com/gNr2V14.png",
            aliases = listOf("watania 1", "wataniya 1", "الوطنية 1", "elwatania1"),
        ),
        TunisiaChannelSpec(
            rank = 2,
            tvgIdPrefix = "ElWatania2.tn",
            arabicName = "الوطنية 2",
            englishName = "Wataniya 2",
            descriptionAr = "القناة العامة الثانية، انطلقت عام 1994.",
            category = "General",
            officialLogoUrl = "https://i.imgur.com/kgkrD3V.png",
            aliases = listOf("watania 2", "wataniya 2", "الوطنية 2", "elwatania2"),
        ),
        TunisiaChannelSpec(
            rank = 3,
            tvgIdPrefix = "HannibalTV.tn",
            arabicName = "قناة حنبعل",
            englishName = "Hannibal TV",
            descriptionAr = "من أوائل القنوات الخاصة، انطلقت عام 2005.",
            category = "General",
            officialLogoUrl = "https://i.imgur.com/sIMmkBo.png",
            aliases = listOf("hannibal", "حنبعل"),
        ),
        TunisiaChannelSpec(
            rank = 4,
            tvgIdPrefix = "NessmaElJadida.tn",
            arabicName = "قناة نسمة",
            englishName = "Nessma",
            descriptionAr = "قناة خاصة شاملة، انطلقت عام 2007.",
            category = "General",
            officialLogoUrl = "https://i.imgur.com/66CJtdz.png",
            aliases = listOf("nessma", "نسمة"),
        ),
        TunisiaChannelSpec(
            rank = 5,
            tvgIdPrefix = "ElhiwarEttounsiTV.tn",
            arabicName = "الحوار التونسي",
            englishName = "El Hiwar Ettounsi",
            descriptionAr = "قناة خاصة ذات تأثير كبير، تأسست عام 2003.",
            category = "General",
            officialLogoUrl = "https://i.imgur.com/qYG1qLO.png",
            aliases = listOf("elhiwar", "el hiwar ettounsi", "الحوار التونسي"),
        ),
        TunisiaChannelSpec(
            rank = 6,
            tvgIdPrefix = "AttessiaTV.tn",
            arabicName = "قناة التاسعة",
            englishName = "Attessia TV",
            descriptionAr = "قناة خاصة انطلقت عام 2015.",
            category = "General",
            officialLogoUrl = "https://i.imgur.com/kmfRNVy.png",
            aliases = listOf("attessia", "التاسعة"),
        ),
        TunisiaChannelSpec(
            rank = 7,
            tvgIdPrefix = "TunisnaTV.tn",
            arabicName = "تونسنا",
            englishName = "Tunisna TV",
            descriptionAr = "قناة خاصة انطلقت عام 2012.",
            category = "General",
            officialLogoUrl = "https://i.imgur.com/EePmh2R.png",
            aliases = listOf("tunisna", "تونسنا"),
        ),
        TunisiaChannelSpec(
            rank = 8,
            tvgIdPrefix = "AlJanoubiyaTV.tn",
            arabicName = "قناة الجنوبية",
            englishName = "Al Janoubia",
            descriptionAr = "قناة خاصة تركز على أخبار ومجتمعات الجنوب، انطلقت عام 2012.",
            category = "General",
            officialLogoUrl = "https://i.imgur.com/w1bZdap.png",
            aliases = listOf("janoubia", "janoubiya", "الجنوبية"),
        ),
        TunisiaChannelSpec(
            rank = 9,
            tvgIdPrefix = "ZitounaTV.tn",
            arabicName = "قناة الزيتونة",
            englishName = "Zitouna TV",
            descriptionAr = "قناة ذات طابع ديني وثقافي.",
            category = "Religious",
            officialLogoUrl = "https://i.imgur.com/cZX28lw.png",
            aliases = listOf("zitouna", "الزيتونة"),
        ),
        TunisiaChannelSpec(
            rank = 10,
            tvgIdPrefix = "CarthagePlus.tn",
            arabicName = "قرطاج+",
            englishName = "Carthage+",
            descriptionAr = "قناة خاصة انطلقت عام 2017.",
            category = "Entertainment",
            officialLogoUrl = "https://i.imgur.com/5BsDW4B.png",
            aliases = listOf("carthage", "قرطاج"),
        ),
    )

    fun matchSpec(channel: TvChannel): TunisiaChannelSpec? {
        val cleanTvgId = channel.tvgId?.substringBefore('@')?.trim().orEmpty()
        val lowerName = channel.name.lowercase()
        return curatedChannels.firstOrNull { spec ->
            (cleanTvgId.isNotEmpty() && cleanTvgId.equals(spec.tvgIdPrefix, ignoreCase = true)) ||
                spec.aliases.any { alias -> lowerName.contains(alias) }
        }
    }

    fun rankFor(channel: TvChannel): Int? = matchSpec(channel)?.rank

    fun enrichLiveChannels(
        channels: List<TvChannel>,
        tunisia: ArabCountry,
    ): List<TvChannel> {
        val deduped = LinkedHashMap<String, TvChannel>()
        for (channel in channels) {
            val spec = matchSpec(channel)
            val enriched = if (spec != null) {
                channel.copy(
                    name = spec.displayTitle,
                    logoUrl = channel.logoUrl ?: spec.officialLogoUrl,
                    groupTitle = spec.category,
                    countryCode = tunisia.code,
                    countryNameAr = tunisia.nameAr,
                    countryFlag = tunisia.flagEmoji,
                    descriptionAr = spec.descriptionAr,
                )
            } else {
                channel.copy(
                    countryCode = tunisia.code,
                    countryNameAr = tunisia.nameAr,
                    countryFlag = tunisia.flagEmoji,
                )
            }

            // Deduplicate multiple quality streams of the same curated channel (prefer playlist.m3u8 / 1080p)
            val dedupKey = spec?.tvgIdPrefix ?: enriched.streamUrl
            val existing = deduped[dedupKey]
            if (existing == null || enriched.streamUrl.contains("playlist.m3u8", ignoreCase = true)) {
                deduped[dedupKey] = enriched
            }
        }

        return deduped.values.sortedWith(
            compareBy<TvChannel> { rankFor(it) ?: Int.MAX_VALUE }
                .thenBy { it.name.lowercase() }
        )
    }

    fun unavailableChannels(liveChannels: List<TvChannel>): List<TunisiaChannelSpec> {
        val matchedRanks = liveChannels.mapNotNull { rankFor(it) }.toSet()
        return curatedChannels.filter { it.rank !in matchedRanks }
    }
}
