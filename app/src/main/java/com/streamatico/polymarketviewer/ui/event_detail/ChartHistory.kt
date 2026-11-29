package com.streamatico.polymarketviewer.ui.event_detail

import com.streamatico.polymarketviewer.data.model.clob_api.TimeseriesPointDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

enum class ChartHistoryState { Loading, Empty, Ready, Partial, Error }

/** One event and time range. Successful responses, including empty ones, survive a retry. */
internal class ChartHistory(private val tokens: List<ChartToken>) {
    private val loaded = mutableMapOf<ChartToken, List<TimeseriesPointDto>>()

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
            result.onSuccess { loaded[token] = it }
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
}
