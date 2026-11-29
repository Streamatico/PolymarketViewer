package com.streamatico.polymarketviewer.data.model.gamma_api

import com.streamatico.polymarketviewer.domain.model.EventMarketsSortBy
import com.streamatico.polymarketviewer.domain.model.EventType
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

@Serializable
data class SportDto(val name: String? = null)

interface BaseEventDto {
    val id: String
    val title: String
    val slug: String

    val imageUrl: String?

    val active: Boolean
    val closed: Boolean
    val archived: Boolean
    val ended: Boolean
    val negRisk: Boolean

    val closedTime: OffsetDateTime?

    val startDate: OffsetDateTime?
    val endDate: OffsetDateTime?

    val sport: SportDto?
    val leagueName: String? get() = sport?.name?.trim()?.takeIf { it.isNotEmpty() }

    val volume: Double?

    val tags: List<TagDto>?

    val eventType: EventType
    val matchOutcomes: List<MatchOutcome<BaseMarketDto>>

    val baseMarkets: List<BaseMarketDto>

    val sortBy: String?
    val gameId: Long?

    val sortByEnum: EventMarketsSortBy
        get() =
            when (sortBy) {
                "price" -> EventMarketsSortBy.Price
                else -> EventMarketsSortBy.None
            }
}
