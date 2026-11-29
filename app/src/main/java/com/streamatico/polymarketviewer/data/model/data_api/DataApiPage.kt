package com.streamatico.polymarketviewer.data.model.data_api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DataApiPage<T>(
    val data: List<T>,
    val pagination: DataApiPagination,
)

@Serializable
data class DataApiPagination(
    @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
internal data class DataApiResponse<T>(val data: T)

@Serializable
internal data class DataApiError(val code: String, val error: String, val parameter: String? = null) {
    val isInvalidCursor: Boolean
        get() = (code == "invalid_request") && when (parameter) {
            "cursor" -> true
            null -> error.contains("cursor", ignoreCase = true)
            else -> false
        }
}

internal class InvalidPageCursorException(cause: Throwable) : Exception("Invalid pagination cursor", cause)
