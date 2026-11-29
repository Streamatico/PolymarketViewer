package com.streamatico.polymarketviewer.data.model.gamma_api

import com.streamatico.polymarketviewer.data.model.clob_api.SeriesDto
import com.streamatico.polymarketviewer.data.serializers.OffsetDateTimeSerializer
import com.streamatico.polymarketviewer.domain.model.EventType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

@Serializable
data class PaginationDataDto<T>(
    @SerialName("data") val data: List<T>,
    @SerialName("pagination") val pagination: PaginationDto
)

@Serializable
data class PaginationDto(
    @SerialName("hasMore") val hasMore: Boolean,
    @SerialName("totalResults") val totalResults: Int,
)

/**
 * DTO for representing event data from Gamma API.
 */
@Serializable
data class EventDto(
    @SerialName("id") override val id: String,
    @SerialName("title") override val title: String, // Make internal if possible
    @SerialName("slug") override val slug: String,
    @SerialName("description") internal val description: String? = null, // Make internal
    @SerialName("category") val category: String? = null,

    @SerialName("icon") val iconUrl: String? = null,   // Icon URL
    @SerialName("image") override val imageUrl: String? = null, // Image URL
    @SerialName("showMarketImages") val showMarketImages: Boolean = true,

    // NBA market showAllOutcomes = false
    @SerialName("showAllOutcomes") val showAllOutcomes: Boolean = true,

    @SerialName("active") override val active: Boolean,
    @SerialName("closed") override val closed: Boolean,
    @SerialName("archived") override val archived: Boolean = false,
    @SerialName("new") val new: Boolean = false,
    @SerialName("restricted") val restricted: Boolean = false,
    @SerialName("ended") override val ended: Boolean = false,
    @SerialName("negRisk") override val negRisk: Boolean = false,

    @SerialName("volume") override val volume: Double? = null,
    @SerialName("liquidity") val liquidity: Double? = null,

    @Serializable(with = OffsetDateTimeSerializer::class)
    @SerialName("createdAt") val createdAt: OffsetDateTime? = null,
    @Serializable(with = OffsetDateTimeSerializer::class)
    @SerialName("updatedAt") val updatedAt: OffsetDateTime? = null,

    @Serializable(with = OffsetDateTimeSerializer::class)
    @SerialName("creationDate") val creationDate: OffsetDateTime? = null,
    @Serializable(with = OffsetDateTimeSerializer::class)
    @SerialName("startDate") override val startDate: OffsetDateTime? = null,
    @Serializable(with = OffsetDateTimeSerializer::class)
    @SerialName("endDate") override val endDate: OffsetDateTime? = null,

    @Serializable(with = OffsetDateTimeSerializer::class)
    @SerialName("closedTime") override val closedTime: OffsetDateTime? = null,

    @SerialName("resolutionSource") val resolutionSource: String? = null,
    @SerialName("markets") internal val rawMarkets: List<MarketDto>, // Make internal
    @SerialName("featured") val featured: Boolean? = null,
    @SerialName("featuredOrder") val featuredOrder: Int? = null,
    @SerialName("tags") override val tags: List<TagDto>? = null, // List of event tags (categories)

    @SerialName("competitive") val competitive: Double? = null,
    @SerialName("commentCount") val commentCount: Long = 0,

    @SerialName("sortBy") override val sortBy: String? = null,

    @SerialName("series") val series: List<SeriesDto>? = null,
    @SerialName("gameId") override val gameId: Long? = null,
    val teams: List<MatchTeamDto>? = null,
    override val sport: SportDto? = null,

    // Add other fields as needed (volume24hr, etc.)
): BaseEventDto {
    override val matchOutcomes by lazy { matchWinnerOutcomes(slug, teams.orEmpty(), rawMarkets) }

    val gameStartTime: OffsetDateTime? by lazy {
        val scheduledMarkets = rawMarkets.mapNotNull(MarketDto::gameStartTime)
        // Without a game ID an undated market may refer to a different game.
        if (gameId == null && scheduledMarkets.size != rawMarkets.size) {
            null
        } else {
            scheduledMarkets.asSequence().distinctBy(OffsetDateTime::toInstant).singleOrNull()
        }
    }

    val markets: List<MarketDto> by lazy {
        val activeMarkets = rawMarkets.filter(MarketDto::active) // Filter only active markets

        // TODO: Detect if the event is a sport market more accurately
        val isSportMarket = !showAllOutcomes && !series.isNullOrEmpty()

        if(isSportMarket) {
            // TODO: Handle sport markets (example: NBA id=23714)
            activeMarkets.take(1)
        } else {
            activeMarkets
        }
    }

    override val baseMarkets: List<BaseMarketDto> by lazy {
        markets
    }

    // TODO: Remove duplicated code (EventDto and OptimizedEventDto)
    override val eventType: EventType by lazy {
        when {
            rawMarkets.size == 1 && rawMarkets[0].isBinaryMarket -> EventType.BinaryEvent
            rawMarkets.size == 1 || gameId != null || matchOutcomes.isNotEmpty() -> EventType.CategoricalMarket
            else -> EventType.MultiMarket
        }
    }
}

fun demoEventDto(
    id: String,
    title: String = "Demo Event",
    slug: String = "demo-event",
    description: String = "This is a demo event.",
    category: String = "Demo Category",
    imageUrl: String? = null,
    iconUrl: String? = null,
    active: Boolean = true,
    closed: Boolean = false,
    volume: Double = 1000.0,
    liquidity: Double = 500.0,
    startDate: OffsetDateTime? = OffsetDateTime.now().minusDays(2),
    endDate: OffsetDateTime? = OffsetDateTime.now().minusDays(1),
    resolutionSource: String? = null,
    rawMarkets: List<MarketDto> = emptyList(),
    featured: Boolean? = true,
    featuredOrder: Int? = 1
): EventDto {
    return EventDto(
        id = id,
        title = title,
        slug = slug,
        description = description,
        category = category,
        imageUrl = imageUrl,
        iconUrl = iconUrl,
        active = active,
        closed = closed,
        volume = volume,
        liquidity = liquidity,
        startDate = startDate,
        endDate = endDate,
        resolutionSource = resolutionSource,
        rawMarkets = rawMarkets,
        featured = featured,
        featuredOrder = featuredOrder
    )
}
