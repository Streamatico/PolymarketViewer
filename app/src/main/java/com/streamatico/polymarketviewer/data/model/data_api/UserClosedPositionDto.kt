package com.streamatico.polymarketviewer.data.model.data_api

import com.streamatico.polymarketviewer.data.serializers.UnixTimestampSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

@Serializable
data class UserClosedPositionDto(
    // User information
    @SerialName("proxy_wallet") val proxyWallet: String? = null, // User's proxy wallet address

    // Market identifiers
    @SerialName("token_id") val asset: String? = null,
    @SerialName("condition_id") val conditionId: String? = null, // Condition ID for the market

    // Market information
    @SerialName("title") val title: String? = null, // Market title/question
    @SerialName("slug") val slug: String? = null, // Market slug
    @SerialName("icon") val icon: String? = null, // Market icon URL

    @SerialName("outcome") val outcome: String, // Outcome name (e.g., "Yes", "No")
    @SerialName("outcome_index") val outcomeIndex: Int? = null, // Index of the outcome
    @SerialName("opposite_outcome") val oppositeOutcome: String? = null,
    @SerialName("opposite_token_id") val oppositeAsset: String? = null,

    // Event information
    @SerialName("event_slug") val eventSlug: String,
    @SerialName("end_date") val endDate: String? = null, // End date as string

    // Position size and value
    @SerialName("avg_price") val avgPrice: Double, // Average entry price per share
    @SerialName("current_price") val curPrice: Double? = null, // Current market price per share

    // Profit/Loss metrics
    @SerialName("realized_pnl") val realizedPnl: Double,
    @SerialName("percent_realized_pnl") val percentRealizedPnl: Double? = null,

    // Trading metrics
    @SerialName("total_size") val totalBought: Double, // Total amount bought

    // Timestamp (for closed positions)
    @Serializable(with = UnixTimestampSerializer::class)
    @SerialName("last_event_at") val timestamp: OffsetDateTime,
)
