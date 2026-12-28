package com.streamatico.polymarketviewer.ui.event_detail

import com.streamatico.polymarketviewer.data.model.data_api.TimeseriesPointDto
import com.streamatico.polymarketviewer.data.model.gamma_api.EventDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

enum class ChartHistoryState { Loading, Empty, Ready, Partial, Error }

private val fineHistoryWindow = 30.days
private val finestUnboundedBucket = 3.hours

internal fun TimeRange.bucketSecondsFor(event: EventDto, now: Instant = Instant.now()): Long {
    val start = (event.createdAt ?: event.startDate)?.toInstant() ?: return bucketSeconds
    val end = event.closedTime?.toInstant() ?: now
    if (start > end || start > now) return bucketSeconds

    val lifetime = (end.epochSecond - start.epochSecond).seconds
    val step = when {
        lifetime <= 1.hours -> TimeRange.H6.bucketSeconds
        lifetime <= 1.days -> TimeRange.D1.bucketSeconds
        lifetime <= 7.days -> TimeRange.W1.bucketSeconds
        else -> return bucketSeconds
    }
    // Data API limits max to the last 30 days at widths finer than three hours.
    if (this == TimeRange.ALL && (now.epochSecond - start.epochSecond).seconds >= fineHistoryWindow) {
        return finestUnboundedBucket.inWholeSeconds
    }
    return minOf(bucketSeconds, step)
}

/** One event and time range. Successful responses, including empty ones, survive a retry. */
internal class ChartHistory(private val tokens: List<ChartToken>, val bucketSeconds: Long) {
    private val loaded = mutableMapOf<ChartToken, Map<Long, Double>>()

    val series get() = tokens.mapNotNull { token ->
        loaded[token]?.takeIf { it.isNotEmpty() }?.let { token to it }
    }

    suspend fun load(fetch: suspend (ChartToken) -> Result<List<TimeseriesPointDto>>): ChartHistoryState {
        val responses = coroutineScope {
            tokens.filterNot(loaded::containsKey).map { token ->
                async { token to fetch(token) }
            }.awaitAll()
        }
        for ((token, result) in responses) {
            val error = result.exceptionOrNull()
            if (error is CancellationException) throw error
            result.onSuccess { loaded[token] = chartPercentages(it) }
        }

        val hasSeries = loaded.values.any { it.isNotEmpty() }
        val failed = responses.any { it.second.isFailure }
        return when {
            failed && hasSeries -> ChartHistoryState.Partial
            failed -> ChartHistoryState.Error
            hasSeries -> ChartHistoryState.Ready
            else -> ChartHistoryState.Empty
        }
    }

    private fun chartPercentages(points: List<TimeseriesPointDto>): Map<Long, Double> {
        // The API is oldest-first. Keep the final quote or settlement at each chart time.
        val percentages = points.associate { point ->
            val roundedTime = ((point.timestamp + bucketSeconds / 2) / bucketSeconds) * bucketSeconds
            roundedTime to point.price * 100
        }
        // A lone dot needs no shared time grid. Rounding could put it in the future.
        if (tokens.size == 1 && percentages.size == 1) {
            return mapOf(points.last().timestamp to percentages.values.single())
        }
        return percentages
    }
}
