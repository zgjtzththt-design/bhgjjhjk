package com.example.data.model

data class TvChannel(
    val id: String,
    val name: String,
    val logoUrl: String?,
    val groupTitle: String,
    val streamUrl: String,
    val tvgId: String? = null,
    val userAgent: String? = null,
    val referrer: String? = null,
    val countryCode: String? = null,
    val countryNameAr: String? = null,
    val countryFlag: String? = null,
    val descriptionAr: String? = null,
)

data class ChannelCategory(
    val title: String,
    val displayTitle: String,
    val channels: List<TvChannel>,
)
