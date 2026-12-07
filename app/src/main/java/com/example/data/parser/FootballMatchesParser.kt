package com.example.data.parser

import com.example.data.model.FootballLeagueGroup
import com.example.data.model.FootballMatch
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object FootballMatchesParser {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val anyAdapter = moshi.adapter(Any::class.java)

    @Suppress("UNCHECKED_CAST")
    fun parse(jsonBody: String): List<FootballMatch> {
        val trimmed = jsonBody.trim()
        if (trimmed.isEmpty()) return emptyList()

        val parsed = anyAdapter.fromJson(trimmed) ?: return emptyList()

        val matchList: List<Map<String, Any?>> = when (parsed) {
            is List<*> -> parsed.filterIsInstance<Map<String, Any?>>()
            is Map<*, *> -> {
                val root = parsed as Map<String, Any?>
                val successVal = root["success"] as? Boolean
                if (successVal == false) {
                    val errMsg = (root["message"] as? String).orEmpty()
                        .ifBlank { (root["error"] as? String).orEmpty() }
                        .ifBlank { "تعذر جلب نتائج المباريات من الخادم" }
                    throw IllegalStateException(errMsg)
                }
                extractMatchesList(root)
            }
            else -> emptyList()
        }

        return matchList.mapIndexed { index, item ->
            parseMatchItem(item, index)
        }
    }

    fun groupByLeague(matches: List<FootballMatch>): List<FootballLeagueGroup> {
        return matches
            .groupBy { "${it.leagueName}__${it.leagueCountry}" }
            .values
            .map { leagueMatches ->
                val first = leagueMatches.first()
                val sorted = leagueMatches.sortedWith(
                    compareByDescending<FootballMatch> { it.isLive }
                        .thenBy { it.isFinished }
                        .thenBy { it.startTimeIso ?: "" }
                )
                FootballLeagueGroup(
                    leagueName = first.leagueName,
                    leagueCountry = first.leagueCountry,
                    leagueLogoUrl = first.leagueLogoUrl,
                    matches = sorted,
                )
            }
            .sortedWith(
                compareByDescending<FootballLeagueGroup> { group -> group.matches.any { it.isLive } }
                    .thenByDescending { it.matches.size }
                    .thenBy { it.leagueName }
            )
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractMatchesList(root: Map<String, Any?>): List<Map<String, Any?>> {
        val candidateKeys = listOf("data", "response", "matches", "fixtures", "livescore", "results", "items")
        for (key in candidateKeys) {
            val directList = root[key] as? List<*>
            if (directList != null) {
                return directList.filterIsInstance<Map<String, Any?>>()
            }
            val nestedMap = root[key] as? Map<String, Any?>
            if (nestedMap != null) {
                for (innerKey in candidateKeys) {
                    val innerList = nestedMap[innerKey] as? List<*>
                    if (innerList != null) {
                        return innerList.filterIsInstance<Map<String, Any?>>()
                    }
                }
            }
        }
        return emptyList()
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseMatchItem(item: Map<String, Any?>, index: Int): FootballMatch {
        val fixtureMap = item["fixture"] as? Map<String, Any?>
        val leagueMap = (item["league"] as? Map<String, Any?>) ?: (item["competition"] as? Map<String, Any?>)
        val teamsMap = item["teams"] as? Map<String, Any?>
        val goalsMap = item["goals"] as? Map<String, Any?>
        val scoreMap = item["score"] as? Map<String, Any?>
        val statusMap = (item["status"] as? Map<String, Any?>) ?: (fixtureMap?.get("status") as? Map<String, Any?>)

        val id = firstNonBlankString(
            item["fixture_id"],
            item["id"],
            fixtureMap?.get("id"),
        ) ?: "match_$index"

        val leagueName = firstNonBlankString(
            leagueMap?.get("name"),
            item["league_name"],
            item["leagueName"],
            item["competition_name"],
            item["league"] as? String,
        ) ?: "بطولات متنوعة"

        val leagueCountry = firstNonBlankString(
            leagueMap?.get("country"),
            item["country"],
        ) ?: ""

        val leagueLogoUrl = firstNonBlankString(
            leagueMap?.get("logo"),
            leagueMap?.get("flag"),
            item["league_logo"],
        )

        val homeMap = (teamsMap?.get("home") as? Map<String, Any?>)
            ?: (item["homeTeam"] as? Map<String, Any?>)
            ?: (item["home_team"] as? Map<String, Any?>)
            ?: (item["home"] as? Map<String, Any?>)
        val awayMap = (teamsMap?.get("away") as? Map<String, Any?>)
            ?: (item["awayTeam"] as? Map<String, Any?>)
            ?: (item["away_team"] as? Map<String, Any?>)
            ?: (item["away"] as? Map<String, Any?>)

        val homeTeamName = firstNonBlankString(
            homeMap?.get("name"),
            item["home_team_name"],
            item["home_name"],
            item["homeTeam"] as? String,
            item["home_team"] as? String,
        ) ?: "الفريق المضيف"

        val awayTeamName = firstNonBlankString(
            awayMap?.get("name"),
            item["away_team_name"],
            item["away_name"],
            item["awayTeam"] as? String,
            item["away_team"] as? String,
        ) ?: "الفريق الضيف"

        val homeLogoUrl = firstNonBlankString(
            homeMap?.get("logo"),
            homeMap?.get("image"),
            item["home_logo"],
        )

        val awayLogoUrl = firstNonBlankString(
            awayMap?.get("logo"),
            awayMap?.get("image"),
            item["away_logo"],
        )

        val currentScoreMap = scoreMap?.get("current") as? Map<String, Any?>
        val fulltimeScoreMap = scoreMap?.get("fulltime") as? Map<String, Any?>

        val homeScore = firstInt(
            goalsMap?.get("home"),
            currentScoreMap?.get("home"),
            fulltimeScoreMap?.get("home"),
            scoreMap?.get("home"),
            item["home_score"],
            item["homeScore"],
        )

        val awayScore = firstInt(
            goalsMap?.get("away"),
            currentScoreMap?.get("away"),
            fulltimeScoreMap?.get("away"),
            scoreMap?.get("away"),
            item["away_score"],
            item["awayScore"],
        )

        val statusShort = firstNonBlankString(
            statusMap?.get("short"),
            item["status_short"],
            item["status"] as? String,
        ) ?: "NS"

        val statusLong = firstNonBlankString(
            statusMap?.get("long"),
            item["status_long"],
            statusShort,
        ) ?: statusShort

        val elapsedMinutes = firstInt(
            statusMap?.get("elapsed"),
            item["elapsed"],
            item["minute"],
        )

        val startTimeIso = firstNonBlankString(
            item["start_time"],
            item["startTime"],
            fixtureMap?.get("date"),
            item["date"],
        )

        return FootballMatch(
            id = id,
            leagueName = leagueName,
            leagueCountry = leagueCountry,
            leagueLogoUrl = leagueLogoUrl,
            homeTeamName = homeTeamName,
            homeTeamLogoUrl = homeLogoUrl,
            awayTeamName = awayTeamName,
            awayTeamLogoUrl = awayLogoUrl,
            homeScore = homeScore,
            awayScore = awayScore,
            statusShort = statusShort,
            statusLong = statusLong,
            elapsedMinutes = elapsedMinutes,
            startTimeIso = startTimeIso,
        )
    }

    private fun firstNonBlankString(vararg values: Any?): String? {
        for (value in values) {
            when (value) {
                is String -> {
                    val trimmed = value.trim()
                    if (trimmed.isNotEmpty() && !trimmed.equals("null", ignoreCase = true)) {
                        return trimmed
                    }
                }
                is Number -> return value.toLong().toString()
            }
        }
        return null
    }

    private fun firstInt(vararg values: Any?): Int? {
        for (value in values) {
            when (value) {
                is Number -> return value.toInt()
                is String -> value.trim().toIntOrNull()?.let { return it }
            }
        }
        return null
    }
}
