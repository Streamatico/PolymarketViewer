package com.streamatico.polymarketviewer.data.network

import com.streamatico.polymarketviewer.data.model.data_api.DataApiError
import com.streamatico.polymarketviewer.data.model.data_api.DataApiPage
import com.streamatico.polymarketviewer.data.model.data_api.DataApiResponse
import com.streamatico.polymarketviewer.data.model.data_api.InvalidPageCursorException
import com.streamatico.polymarketviewer.data.model.data_api.LeaderBoardDto
import com.streamatico.polymarketviewer.data.model.data_api.TimeseriesPointDto
import com.streamatico.polymarketviewer.data.model.data_api.UserActivityDto
import com.streamatico.polymarketviewer.data.model.data_api.UserClosedPositionDto
import com.streamatico.polymarketviewer.data.model.data_api.UserPositionDto
import com.streamatico.polymarketviewer.data.model.data_api.UserTotalPositionValueDto
import com.streamatico.polymarketviewer.data.model.data_api.UserTradedDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.SerializationException

class PolymarketDataApiClient(
    private val client: HttpClient,
) {
    suspend fun getPricesHistory(
        tokenId: String,
        interval: String,
        bucketSeconds: Long,
        cursor: String?,
    ): DataApiPage<TimeseriesPointDto> =
        client.get("v2/prices-history") {
            expectSuccess = true
            parameter("token_id", tokenId)
            parameter("interval", interval)
            parameter("bucket_seconds", bucketSeconds)
            parameter("cursor", cursor)
        }.body()

    suspend fun getPositions(address: String, limit: Int, cursor: String?): DataApiPage<UserPositionDto> =
        page("v2/positions", address, limit, cursor, status = "OPEN")

    suspend fun getClosedPositions(address: String, limit: Int, cursor: String?): DataApiPage<UserClosedPositionDto> =
        page("v2/positions", address, limit, cursor, status = "CLOSED")

    suspend fun getActivity(address: String, limit: Int, cursor: String?): DataApiPage<UserActivityDto> =
        page("v2/activity", address, limit, cursor)

    private suspend inline fun <reified T> page(
        path: String,
        address: String,
        limit: Int,
        cursor: String?,
        status: String? = null,
    ): DataApiPage<T> = try {
        client.get(path) {
            expectSuccess = true
            parameter("user", address)
            parameter("status", status)
            parameter("limit", limit)
            parameter("cursor", cursor)
        }.body()
    } catch (e: ClientRequestException) {
        if ((cursor != null) && (e.response.status == HttpStatusCode.BadRequest)) {
            val apiError = try {
                polymarketJson.decodeFromString<DataApiError>(e.response.bodyAsText())
            } catch (_: SerializationException) {
                null
            }
            if (apiError?.isInvalidCursor == true) throw InvalidPageCursorException(e)
        }
        throw e
    }

    suspend fun getTotalPositionsValue(user: String, markets: List<String>?): UserTotalPositionValueDto =
        client.get("v2/value") {
            expectSuccess = true
            parameter("user", user)
            parameter("condition", markets?.takeIf { it.isNotEmpty() }?.joinToString(","))
        }.body<DataApiResponse<UserTotalPositionValueDto>>().data

    // Get aggregated builder leaderboard
    // Returns aggregated builder rankings with one entry per builder showing total for the specified time period. Supports pagination.
    // Ref: https://docs.polymarket.com/api-reference/builders/get-aggregated-builder-leaderboard
    suspend fun getLeaderBoard(
        limit: Int = 50,
        offset: Int = 0,
        user: String? = null, // User Profile Address (0x-prefixed, 40 hex chars)
        timePeriod: String? = null,
        orderBy: String? = null,
        category: String? = null,
    ): List<LeaderBoardDto> {
        return client.get("v1/leaderboard") {
            parameter("limit", limit)
            parameter("offset", offset)
            parameter("user", user)
            parameter("timePeriod", timePeriod)
            parameter("orderBy", orderBy)
            parameter("category", category)
        }.body()
    }

    suspend fun getUserTraded(user: String): UserTradedDto? =
        client.get("v2/user-stats") {
            expectSuccess = true
            parameter("user", user)
        }.body<DataApiResponse<UserTradedDto?>>().data
}
