package com.streamatico.polymarketviewer.data.model.data_api

import kotlinx.serialization.Serializable

@Serializable
data class TimeseriesPointDto(
    val timestamp: Long, // Unix seconds
    val price: Double,
)
