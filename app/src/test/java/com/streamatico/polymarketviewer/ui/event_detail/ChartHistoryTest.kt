package com.streamatico.polymarketviewer.ui.event_detail

import com.streamatico.polymarketviewer.data.model.clob_api.TimeseriesPointDto
import com.streamatico.polymarketviewer.data.model.gamma_api.demoEventDto
import com.streamatico.polymarketviewer.data.model.gamma_api.demoMarketDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException

class ChartHistoryTest {
    private val home = ChartToken("home", "Lakers", 0)
    private val away = ChartToken("away", "Grizzlies", 1)
    private val points = listOf(TimeseriesPointDto(100, 0.55))
    private val history = ChartHistory(listOf(home, away))

    @Test
    fun `zero price markets supply up to five valid tokens only when no priced market is available`() {
        val closed = demoMarketDto(outcomesJson = """["No","Yes"]""", outcomePricesJson = """["1","0"]""", closed = true)
        val markets = (1..6).map { closed.copy(clobTokenIdsJson = """["no-$it","yes-$it"]""") }
        val missingToken = closed.copy(outcomePricesJson = """["0","1"]""", clobTokenIdsJson = """["no",""]""")
        val event = demoEventDto("event", rawMarkets = listOf(missingToken) + markets)
        assertEquals((1..5).map { "yes-$it" }, event.chartTokens().map { it.id })

        val priced = markets.last().copy(outcomePricesJson = """["0.3","0.7"]""")
        assertEquals(listOf("yes-6"), event.copy(rawMarkets = markets.dropLast(1) + priced).chartTokens().map { it.id })
    }

    @Test
    fun `partial failure keeps the other line and retries only the missing one`() = runTest {
        assertEquals(ChartHistoryState.Partial, history.load {
            if (it == home) Result.failure(IOException()) else Result.success(points)
        })
        assertEquals(listOf(away to points), history.series)

        assertEquals(ChartHistoryState.Ready, history.load {
            assertEquals(home, it)
            Result.success(points)
        })
        assertEquals(listOf(home to points, away to points), history.series)
    }

    @Test
    fun `failure with no points is an error until the retry confirms an empty history`() = runTest {
        assertEquals(ChartHistoryState.Error, history.load {
            if (it == home) Result.failure(IOException()) else Result.success(emptyList())
        })
        assertEquals(ChartHistoryState.Empty, history.load {
            assertEquals(home, it)
            Result.success(emptyList())
        })
    }

    @Test
    fun `cancelled range does not produce an error state`() {
        assertThrows<CancellationException> {
            runTest { history.load { Result.failure(CancellationException()) } }
        }
    }
}
