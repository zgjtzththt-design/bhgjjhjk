package com.example

import com.example.data.parser.FootballMatchesParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FootballMatchesParserTest {

    @Test
    fun `parses nested apisport livescore lite payload and groups by league`() {
        val sampleJson = """
            {
              "success": true,
              "data": [
                {
                  "fixture_id": 1001,
                  "league": {
                    "name": "Saudi Pro League",
                    "country": "Saudi Arabia",
                    "flag": "https://cdn.example.com/sa.png"
                  },
                  "teams": {
                    "home": { "name": "Al Hilal", "logo": "https://cdn.example.com/hilal.png" },
                    "away": { "name": "Al Nassr", "logo": "https://cdn.example.com/nassr.png" }
                  },
                  "goals": { "home": 2, "away": 1 },
                  "status": { "short": "2H", "long": "Second Half", "elapsed": 72 },
                  "start_time": "2026-12-06T17:00:00Z"
                },
                {
                  "fixture_id": 1002,
                  "league": {
                    "name": "Premier League",
                    "country": "England"
                  },
                  "teams": {
                    "home": { "name": "Arsenal" },
                    "away": { "name": "Chelsea" }
                  },
                  "goals": { "home": 0, "away": 0 },
                  "status": { "short": "FT", "long": "Match Finished" }
                }
              ]
            }
        """.trimIndent()

        val matches = FootballMatchesParser.parse(sampleJson)
        assertEquals(2, matches.size)

        val hilalMatch = matches[0]
        assertEquals("Al Hilal", hilalMatch.homeTeamName)
        assertEquals("Al Nassr", hilalMatch.awayTeamName)
        assertEquals(2, hilalMatch.homeScore)
        assertEquals(1, hilalMatch.awayScore)
        assertEquals(72, hilalMatch.elapsedMinutes)
        assertTrue(hilalMatch.isLive)

        val arsenalMatch = matches[1]
        assertFalse(arsenalMatch.isLive)
        assertTrue(arsenalMatch.isFinished)

        val leagues = FootballMatchesParser.groupByLeague(matches)
        assertEquals(2, leagues.size)
        assertEquals("Saudi Pro League", leagues[0].leagueName)
    }
}
