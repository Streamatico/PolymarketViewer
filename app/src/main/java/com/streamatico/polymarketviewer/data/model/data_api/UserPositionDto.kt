package com.streamatico.polymarketviewer.data.model.data_api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserPositionDto(
    // User information
    @SerialName("proxy_wallet") val proxyWallet: String? = null, // User's proxy wallet address

    // Market identifiers
    @SerialName("token_id") val asset: String? = null,
    @SerialName("condition_id") val conditionId: String? = null, // Condition ID for the market

    // Market information
    @SerialName("title") val title: String? = null, // Market title/question
    @SerialName("slug") val slug: String? = null, // Market slug
    @SerialName("icon") val icon: String? = null, // Market icon URL

    @SerialName("outcome") val outcome: String? = null, // Outcome name (e.g., "Yes", "No")
    @SerialName("outcome_index") val outcomeIndex: Int? = null, // Index of the outcome
    @SerialName("opposite_outcome") val oppositeOutcome: String? = null,
    @SerialName("opposite_token_id") val oppositeAsset: String? = null,

    // Event information
    @SerialName("event_id") val eventId: String? = null,
    @SerialName("event_slug") val eventSlug: String,
    @SerialName("end_date") val endDate: String? = null, // End date as string

    // Position size and value
    @SerialName("current_size") val size: Double? = null, // Number of shares/tokens held (active only)
    @SerialName("avg_price") val avgPrice: Double? = null, // Average entry price per share
    @SerialName("entry_cost_usdc") val initialValue: Double? = null, // Initial cost basis in USD (active only)
    @SerialName("current_value") val currentValue: Double? = null, // Current value in USD (active only)
    @SerialName("current_price") val curPrice: Double? = null, // Current market price per share

    // Profit/Loss metrics
    @SerialName("unrealized_pnl") val cashPnl: Double? = null, // Cash profit/loss in USD (active positions)
    @SerialName("percent_pnl") val percentPnl: Double? = null,
    @SerialName("realized_pnl") val realizedPnl: Double? = null, // Realized PnL (mainly for closed positions)
    @SerialName("percent_realized_pnl") val percentRealizedPnl: Double? = null,

    // Trading metrics
    @SerialName("total_size") val totalBought: Double? = null, // Total amount bought

    // Position state flags
    @SerialName("redeemable") val redeemable: Boolean? = null,
    @SerialName("mergeable") val mergeable: Boolean? = null,
    @SerialName("negative_risk") val negativeRisk: Boolean? = null,
)
