package com.streamatico.polymarketviewer.data.model.gamma_api

import com.streamatico.polymarketviewer.data.network.polymarketJson
import com.streamatico.polymarketviewer.ui.event_detail.ChartToken
import com.streamatico.polymarketviewer.ui.event_detail.chartTokens
import com.streamatico.polymarketviewer.ui.shared.UiFormatter
import com.streamatico.polymarketviewer.ui.shared.toCompactDisplayRows
import com.streamatico.polymarketviewer.ui.shared.toDisplayRows
import com.streamatico.polymarketviewer.ui.widget.EventWidgetSnapshotBuilder
import com.streamatico.polymarketviewer.ui.widget.EventWidgetSnapshotSerializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MatchOutcomeTest {
    private val teams = listOf(
        MatchTeamDto("Lakers", abbreviation = "lal", logo = "lal.png"),
        MatchTeamDto("Grizzlies", abbreviation = "mem", logo = "mem.png")
    )
    private val winner = demoMarketDto(
        slug = "game", outcomesJson = """["Grizzlies","Lakers"]""", outcomePricesJson = """["0.70","0.31"]""",
    ).copy(sportsMarketType = "moneyline", clobTokenIdsJson = """["mem","lal"]""")
    private val spread = winner.copy(slug = "game-spread", sportsMarketType = "spreads")

    @Test
    fun `watchlist chart and widget follow the teams and their actual tokens even when the favorite changes`() {
        val event = demoEventDto("1", slug = "game", rawMarkets = listOf(spread, winner)).copy(teams = teams)
        val expected = listOf("Lakers" to 0.31, "Grizzlies" to 0.70)
        assertEquals(expected, event.toDisplayRows().map { it.title to it.price })
        assertEquals(listOf("lal.png", "mem.png"), event.toDisplayRows().map { it.team?.logo })
        assertEquals(listOf(ChartToken("lal", "Lakers", 0), ChartToken("mem", "Grizzlies", 1)), event.chartTokens())
        val snapshot = EventWidgetSnapshotBuilder.buildMock(event)
        assertEquals(expected, snapshot.rows.map { it.title to it.price })
        assertEquals(2, snapshot.totalRowsCount)
        val partial = event.copy(rawMarkets = listOf(spread, winner.copy(clobTokenIdsJson = """["mem"]""")))
        assertEquals(listOf(ChartToken("mem", "Grizzlies", 1)), partial.chartTokens())
    }

    @Test
    fun `optimized search identifies the event market even with higher priced spreads and totals`() {
        val event = polymarketJson.decodeFromString<OptimizedEventDto>(
            """{"id":"1","slug":"game","title":"Lakers vs. Grizzlies","active":true,"closed":false,
                "teams":[{"name":"Lakers"},{"name":"Grizzlies"}],"markets":[
                {"slug":"game-spread","question":"Spread","outcomes":["Lakers","Grizzlies"],"outcomePrices":[0.99,0.01],
                 "active":true,"closed":false,"archived":false},
                {"slug":"game-total","question":"Total","outcomes":["Over","Under"],"outcomePrices":[0.96,0.04],
                 "active":true,"closed":false,"archived":false},
                {"slug":"game","question":"Moneyline","outcomes":["Lakers","Grizzlies"],"outcomePrices":[0.31,0.70],
                 "active":true,"closed":false,"archived":false}]}"""
        )
        assertEquals(listOf("Lakers" to 0.31, "Grizzlies" to 0.70), event.toCompactDisplayRows(3).map { it.title to it.price })
        assertTrue(event.copy(rawMarkets = event.rawMarkets.dropLast(1)).matchOutcomes.isEmpty())
        assertTrue(event.copy(teams = null).matchOutcomes.isEmpty())
    }

    @Test
    fun `optimized search has team badges and league even when the event volume is absent`() {
        val event = polymarketJson.decodeFromString<OptimizedEventDto>(
            """{"id":"1","slug":"game","title":"Match","active":true,"closed":false,"sport":{"name":"NBA"},
                "teams":[{"name":"Lakers","logo":"lal.png","abbreviation":"lal","color":"#8040A0"},{"name":"Rockets"}],
                "markets":[{"slug":"game","question":"Winner","outcomes":["Rockets","Lakers"],"outcomePrices":[0.65,0.35],
                "active":true,"closed":false,"archived":false}]}"""
        )
        val home = event.toDisplayRows().first().team
        assertEquals(MatchTeamDto("Lakers", abbreviation = "lal", logo = "lal.png", color = "#8040A0"), home)
        assertEquals("NBA", UiFormatter.eventCardMetadata(event.volume, event.leagueName, " Vol."))
        assertEquals("NBA", EventWidgetSnapshotBuilder.buildMock(event).leagueName)
        assertEquals("$4K Vol. · NBA", UiFormatter.eventCardMetadata(3628.0, event.leagueName, " Vol."))
        assertEquals("$0.00 Vol.", UiFormatter.eventCardMetadata(0.0, event.copy(sport = null).leagueName, " Vol."))
    }

    @Test
    fun `saved widgets from before team badges remain readable`() {
        val old = """{"eventId":"1","eventSlug":"game","eventTitle":"Match","eventType":"CategoricalMarket",
            "closed":false,"volume":null,"rows":[{"title":"Lakers","price":0.65,"displayValue":"65%"}]}"""
        val snapshot = requireNotNull(EventWidgetSnapshotSerializer.decode(old))
        assertEquals(null, snapshot.leagueName)
        assertEquals(null, snapshot.rows.single().teamLogoCachePath)
    }

    @Test
    fun `three way match pairs the two teams and draw with the Yes token of each contract`() {
        val home = MatchTeamDto("Union\u00a0Bordeaux Bègles", abbreviation = "bor")
        val away = MatchTeamDto("Stormers", abbreviation = "sto")
        fun side(suffix: String, title: String) = winner.copy(
            slug = "game-$suffix", groupItemTitle = title, outcomesJson = """["No","Yes"]""",
            clobTokenIdsJson = """["no-$suffix","yes-$suffix"]""",
        )
        val markets = listOf(side("sto", "Stormers"), side("draw", "Draw (Union Bordeaux Begles vs. Stormers)"), side("bor", "Union Bordeaux Begles"))
        val event = demoEventDto("2", slug = "game", rawMarkets = markets).copy(teams = listOf(home, away))
        val labels = listOf("Union Bordeaux Begles", "Draw", "Stormers")
        assertEquals(listOf("yes-bor", "yes-draw", "yes-sto"), event.chartTokens().map { it.id })
        val untyped = event.copy(rawMarkets = markets.map { it.copy(sportsMarketType = null) })
        assertEquals(labels, untyped.toCompactDisplayRows(3).map { it.title })
        assertEquals(listOf(home, null, away), event.toDisplayRows().map { it.team })
        assertEquals(labels, EventWidgetSnapshotBuilder.buildMock(event).rows.map { it.title })
        assertTrue(event.copy(rawMarkets = markets.filterNot { it.slug.endsWith("-draw") }).matchOutcomes.isEmpty())
    }
}
