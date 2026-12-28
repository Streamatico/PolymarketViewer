package com.streamatico.polymarketviewer.data.repository

import com.streamatico.polymarketviewer.data.model.data_api.TimeseriesPointDto
import com.streamatico.polymarketviewer.data.network.PolymarketDataApiClient
import com.streamatico.polymarketviewer.data.network.PolymarketGammaApiClient
import com.streamatico.polymarketviewer.data.network.polymarketJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PriceHistoryTest {
    private val requests = mutableListOf<HttpUrl>()
    private val responses = ArrayDeque<Pair<Int, String>>()
    private val client = HttpClient(OkHttp) {
        defaultRequest { url("https://data-api.example/") }
        install(ContentNegotiation) { json(polymarketJson) }
        engine {
            addInterceptor { chain ->
                requests += chain.request().url
                val (status, body) = responses.removeFirst()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(status)
                    .message("Test response")
                    .header("Content-Type", "application/json")
                    .body(body.toResponseBody())
                    .build()
            }
        }
    }
    private val repository = PolymarketRepositoryImpl(PolymarketGammaApiClient(client), PolymarketDataApiClient(client))

    @AfterEach
    fun closeClient() = client.close()

    @Test
    fun `history requests use v2 parameters and follow the cursor through settlement`() = runTest {
        responses += 200 to """
            {"data":[{"timestamp":1798448397,"price":0.9995,"resolution_seconds":0}],
             "pagination":{"next_cursor":"page/2==","has_more":true}}
        """
        responses += 200 to """
            {"data":[{"timestamp":1798448398,"price":1,"resolution_seconds":0}],
             "pagination":{"next_cursor":null,"has_more":false}}
        """

        val points = repository.getMarketTimeseries("123456789012345678901", "1m", 14400).getOrThrow()

        assertEquals(listOf(TimeseriesPointDto(1798448397, 0.9995), TimeseriesPointDto(1798448398, 1.0)), points)
        assertEquals(listOf(null, "page/2=="), requests.map { it.queryParameter("cursor") })
        for (url in requests) {
            assertEquals("/v2/prices-history", url.encodedPath)
            assertEquals(setOf("token_id", "interval", "bucket_seconds"), url.queryParameterNames - "cursor")
            assertEquals("123456789012345678901", url.queryParameter("token_id"))
            assertEquals("1m", url.queryParameter("interval"))
            assertEquals("14400", url.queryParameter("bucket_seconds"))
        }
    }

    @Test
    fun `empty history is valid but a missing price or a legacy response is not`() = runTest {
        responses += 200 to """{"data":[],"pagination":{"next_cursor":null}}"""
        responses += 200 to """{"data":[{"timestamp":123}],"pagination":{}}"""
        responses += 200 to """{"history":[{"t":123,"p":0.42}]}"""

        assertTrue(repository.getMarketTimeseries("123", "1h", 300).getOrThrow().isEmpty())
        assertTrue(repository.getMarketTimeseries("123", "1h", 300).isFailure)
        assertTrue(repository.getMarketTimeseries("123", "1h", 300).isFailure)
    }

    @Test
    fun `a later HTTP error fails the whole series so it can be retried`() = runTest {
        responses += 200 to """{"data":[{"timestamp":123,"price":0.0}],"pagination":{"next_cursor":"more"}}"""
        responses += 503 to """{"error":"unavailable"}"""

        val failure = repository.getMarketTimeseries("123", "max", 43200).exceptionOrNull()
        assertInstanceOf(ServerResponseException::class.java, failure?.cause)
        assertEquals(2, requests.size)
    }

    @Test
    fun `a repeated cursor stops pagination even on empty pages`() = runTest {
        repeat(2) { responses += 200 to """{"data":[],"pagination":{"next_cursor":"same"}}""" }

        assertTrue(repository.getMarketTimeseries("123", "1d", 900).isFailure)
        assertEquals(2, requests.size)
    }
}
