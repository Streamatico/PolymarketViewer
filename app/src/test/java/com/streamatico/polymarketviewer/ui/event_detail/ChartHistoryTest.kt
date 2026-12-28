package com.streamatico.polymarketviewer.ui.event_detail

import com.streamatico.polymarketviewer.data.model.data_api.TimeseriesPointDto
import com.streamatico.polymarketviewer.data.model.gamma_api.demoEventDto
import com.streamatico.polymarketviewer.data.model.gamma_api.demoMarketDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.time.OffsetDateTime

class ChartHistoryTest {
    private val home = ChartToken("home", "Lakers", 0)
    private val away = ChartToken("away", "Grizzlies", 1)
    private val points = listOf(TimeseriesPointDto(300, 0.5))
    private val percentages = mapOf(300L to 50.0)
    private val history = ChartHistory(listOf(home, away), TimeRange.H1.bucketSeconds)
    private val shortEvent = demoEventDto(
        id = "1629791",
        slug = "bitcoin-above-on-december-28-2026-4am-et",
        closed = true,
        startDate = OffsetDateTime.parse("2026-12-28T07:10:12Z"),
        endDate = OffsetDateTime.parse("2026-12-28T09:00:00Z"),
    ).copy(
        createdAt = OffsetDateTime.parse("2026-12-28T07:10:00.823492Z"),
        closedTime = OffsetDateTime.parse("2026-12-28T09:16:24.441168Z"),
    )
    private val now = OffsetDateTime.parse("2026-12-28T09:46:00Z")

    @Test
    fun `all chart periods preserve their original resolution in seconds`() {
        assertEquals(
            listOf("1h" to 300L, "6h" to 600L, "1d" to 900L, "1w" to 3600L, "1m" to 14400L, "max" to 43200L),
            TimeRange.entries.map { it.apiInterval to it.bucketSeconds },
        )
    }

    @Test
    fun `short Bitcoin event keeps intraday history on month and all even days after closing`() = runTest {
        // A sample of the 48,000 Yes token. Four-hour and twelve-hour buckets returned only the last two rows.
        val prices = listOf(
            TimeseriesPointDto(1798441200, 0.51),
            TimeseriesPointDto(1798442100, 0.5),
            TimeseriesPointDto(1798449300, 0.9995),
            TimeseriesPointDto(1798449329, 0.9995),
            TimeseriesPointDto(1798449330, 1.0),
        )
        val token = ChartToken("yes-48000", "48,000", 0)
        for (range in listOf(TimeRange.M1, TimeRange.ALL)) {
            val chart = ChartHistory(listOf(token), range.bucketSecondsFor(shortEvent, now.plusDays(5).toInstant()))
            assertEquals(900L, chart.bucketSeconds)
            assertEquals(ChartHistoryState.Ready, chart.load { Result.success(prices) })
            assertEquals(
                listOf(1798441200L to 51.0, 1798442100L to 50.0, 1798449300L to 100.0),
                chart.series.single().second.toList(),
            )
        }
    }

    @Test
    fun `adaptive buckets respect the requested detail and full history retention`() {
        val active = shortEvent.copy(closed = false, closedTime = null, endDate = now.plusMonths(2))
        assertEquals(300L, TimeRange.H1.bucketSecondsFor(active, now.toInstant()))
        assertEquals(900L, TimeRange.D1.bucketSecondsFor(active, now.toInstant()))
        assertEquals(900L, TimeRange.W1.bucketSecondsFor(active, now.toInstant()))
        assertEquals(900L, TimeRange.ALL.bucketSecondsFor(active, now.toInstant()))
        assertEquals(3600L, TimeRange.M1.bucketSecondsFor(active, now.plusDays(3).toInstant()))
        assertEquals(43200L, TimeRange.ALL.bucketSecondsFor(active, now.plusMonths(2).toInstant()))
        assertEquals(10800L, TimeRange.ALL.bucketSecondsFor(shortEvent, now.plusDays(31).toInstant()))
        val undated = active.copy(createdAt = null, startDate = null)
        assertEquals(14400L, TimeRange.M1.bucketSecondsFor(undated, now.toInstant()))
    }

    @Test
    fun `a single quote keeps its actual time even when the closest bucket is in the future`() = runTest {
        val quote = TimeseriesPointDto(1798451121, 0.5)
        val recent = demoEventDto("sol", startDate = now.minusMinutes(1), endDate = now.plusDays(1))
        val chart = ChartHistory(listOf(home), TimeRange.M1.bucketSecondsFor(recent, now.toInstant()))
        assertEquals(600L, chart.bucketSeconds)
        assertEquals(ChartHistoryState.Ready, chart.load { Result.success(listOf(quote)) })
        assertEquals(mapOf(quote.timestamp to 50.0), chart.series.single().second)
    }

    @Test
    fun `a lone settlement remains on the shared time grid for multiple tokens`() = runTest {
        val prices = listOf(TimeseriesPointDto(1798449329, 0.0005), TimeseriesPointDto(1798449330, 0.0))
        assertEquals(ChartHistoryState.Ready, history.load { Result.success(prices) })
        assertEquals(mapOf(1798449300L to 0.0), history.series.first().second)
    }

    @Test
    fun `settlement replaces the last quote at the same rounded time and keeps earlier gaps`() = runTest {
        val prices = listOf(
            TimeseriesPointDto(1798447500, 0.75),
            TimeseriesPointDto(1798448397, 0.9995),
            TimeseriesPointDto(1798448398, 1.0),
        )
        history.load { Result.success(prices) }
        assertEquals(
            listOf(1798447500L to 75.0, 1798448400L to 100.0),
            history.series.first().second.toList(),
        )
    }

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
        assertEquals(listOf(away to percentages), history.series)

        assertEquals(ChartHistoryState.Ready, history.load {
            assertEquals(home, it)
            Result.success(points)
        })
        assertEquals(listOf(home to percentages, away to percentages), history.series)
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
