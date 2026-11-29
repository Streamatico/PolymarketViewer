package com.streamatico.polymarketviewer.data.model.gamma_api

import com.streamatico.polymarketviewer.data.network.polymarketJson
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class EventDtoSerializationTest {
    private val json = polymarketJson

    @Test
    fun `UFC 323 uses the shared market schedule and ignores the event startTime`() {
        val event = json.decodeFromString<EventDto>(
            """{"id":"1","title":"Dvalishvili vs. Yan","slug":"ufc-mer-pet-2025-12-06","active":true,"closed":true,
                "gameId":10153,"startTime":"2025-12-06T18:00:00Z",
                "markets":[{"id":"740740","question":"Winner","slug":"winner","active":true,"closed":true,
                "archived":false,"gameStartTime":"2025-12-07 03:00:00+00"}]}""",
        )
        val market = event.rawMarkets.single()
        assertEquals(OffsetDateTime.parse("2025-12-07T03:00Z"), event.gameStartTime)
        assertEquals(market.gameStartTime, event.gameStartTime)
        val undatedMarket = market.copy(gameStartTime = null)
        assertNull(event.copy(rawMarkets = listOf(undatedMarket)).gameStartTime)
        assertEquals(market.gameStartTime, event.copy(rawMarkets = listOf(market, undatedMarket)).gameStartTime)
        assertNull(event.copy(gameId = null, rawMarkets = listOf(undatedMarket)).gameStartTime)
        assertNull(event.copy(gameId = null, rawMarkets = listOf(market, undatedMarket)).gameStartTime)
        val otherGame = market.copy(gameStartTime = market.gameStartTime?.plusDays(1))
        assertNull(event.copy(rawMarkets = listOf(market, otherGame)).gameStartTime)
    }

    @Test
    fun `only a shared market schedule supplies a missing game time`() {
        val start = OffsetDateTime.parse("2026-11-29T21:00Z")
        val market = demoMarketDto().copy(gameStartTime = start)
        val other = market.copy(gameStartTime = OffsetDateTime.parse("2026-11-29T16:00-05:00"))
        val event = demoEventDto(id = "1", rawMarkets = listOf(market, other))

        assertEquals(start, event.gameStartTime)
        assertNull(event.copy(rawMarkets = listOf(market, other.copy(gameStartTime = start.plusDays(1)))).gameStartTime)
        assertNull(event.copy(rawMarkets = emptyList()).gameStartTime)
    }

    @Test
    fun `event reads the documented resolutionSource field`() {
        json.decodeFromString<EventDto>(
            """{"id":"1","title":"AI bill?","slug":"ai-bill","active":true,
                "closed":false,"markets":[],"resolutionSource":"Official announcement"}"""
        ).run {
            assertEquals("Official announcement", resolutionSource)
            assertEquals("ai-bill", slug)
        }
    }

    @Test
    fun `event pagination decodes series without series type`() {
        val payload = """
            {
              "data": [
                {
                  "id": "191888",
                  "title": "SpaceX closing market cap by end of July?",
                  "slug": "spacex-closing-market-cap-by-end-of-july",
                  "active": true,
                  "closed": false,
                  "markets": [],
                  "series": [
                    {
                      "id": "12051",
                      "ticker": "spacex-closing-market-cap-end-of-month",
                      "slug": "spacex-closing-market-cap-end-of-month",
                      "title": "SpaceX Closing Market Cap End of Month",
                      "recurrence": "monthly",
                      "active": true,
                      "closed": false,
                      "archived": false,
                      "createdAt": "2026-06-30T21:38:27.445562Z",
                      "updatedAt": "2026-07-03T20:29:37.884584Z",
                      "commentCount": 0,
                      "requiresTranslation": false
                    }
                  ]
                }
              ],
              "pagination": {
                "hasMore": false,
                "totalResults": 1
              }
            }
        """.trimIndent()

        val series = json.decodeFromString<PaginationDataDto<EventDto>>(payload).data.single().series?.single()

        assertEquals("12051", series?.id)
        assertNull(series?.seriesType)
    }

    @Test
    fun `AI Safety page decodes the live series without recurrence`() {
        val payload = requireNotNull(javaClass.getResource("/polymarket/ai-safety-missing-recurrence.json"))
            .readText()

        val (events, pagination) = json.decodeFromString<PaginationDataDto<EventDto>>(payload)
        val event = events.single()
        val series = requireNotNull(event.series).single()

        assertEquals("79075", event.id)
        assertEquals("10624", series.id)
        assertEquals("single", series.seriesType)
        assertNull(series.recurrence)
        assertEquals(7L, series.commentCount)
        assertEquals(1, pagination.totalResults)
    }

}
