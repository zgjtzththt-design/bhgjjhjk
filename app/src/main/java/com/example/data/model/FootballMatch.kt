package com.example.data.model

data class FootballMatch(
    val id: String,
    val leagueName: String,
    val leagueCountry: String,
    val leagueLogoUrl: String?,
    val homeTeamName: String,
    val homeTeamLogoUrl: String?,
    val awayTeamName: String,
    val awayTeamLogoUrl: String?,
    val homeScore: Int?,
    val awayScore: Int?,
    val statusShort: String,
    val statusLong: String,
    val elapsedMinutes: Int?,
    val startTimeIso: String?,
) {
    val isLive: Boolean
        get() = statusShort.uppercase() in setOf("1H", "2H", "HT", "ET", "BT", "P", "LIVE", "IN_PLAY", "INT")

    val isFinished: Boolean
        get() = statusShort.uppercase() in setOf("FT", "AET", "PEN", "FINISHED", "ENDED")

    val isHalfTime: Boolean
        get() = statusShort.uppercase() in setOf("HT", "BT")
}

data class FootballLeagueGroup(
    val leagueName: String,
    val leagueCountry: String,
    val leagueLogoUrl: String?,
    val matches: List<FootballMatch>,
)
