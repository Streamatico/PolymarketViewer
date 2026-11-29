package com.streamatico.polymarketviewer.data.model.data_api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserTotalPositionValueDto(
    // User Profile Address (0x-prefixed, 40 hex chars)
    @SerialName("proxy_wallet") val user: String,

    @SerialName("value") val value: Double? = null,
)
