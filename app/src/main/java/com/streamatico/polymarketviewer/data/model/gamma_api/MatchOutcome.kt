package com.streamatico.polymarketviewer.data.model.gamma_api

import kotlinx.serialization.Serializable

@Serializable
data class MatchTeamDto(
    val name: String? = null,
    val alias: String? = null,
    val abbreviation: String? = null,
    val logo: String? = null,
    val color: String? = null,
) {
    fun matches(label: String?): Boolean = !label.isNullOrBlank() &&
        (label.equals(name, ignoreCase = true) || label.equals(alias, ignoreCase = true) ||
            label.equals(abbreviation, ignoreCase = true))
}

data class MatchOutcome<out M : BaseMarketDto>(
    val label: String,
    val market: M,
    val outcomeIndex: Int,
    val team: MatchTeamDto? = null,
) {
    val price: Double? get() = market.outcomePrices.getOrNull(outcomeIndex)
}

internal fun <M : BaseMarketDto> matchWinnerOutcomes(
    eventSlug: String,
    teams: List<MatchTeamDto>,
    markets: List<M>,
): List<MatchOutcome<M>> {
    val moneylines = markets.filter { it.active && it.sportsMarketType == "moneyline" }
    val teamPair = teams.takeIf { it.size == 2 }
    // Optimized search omits the market type. Spreads also have team outcomes,
    // so only the event's own market slug can identify a two-sided winner here.
    val direct = if (moneylines.isNotEmpty()) moneylines.singleOrNull() else {
        if (teamPair == null) return emptyList()
        markets.singleOrNull { it.active && it.sportsMarketType == null && it.slug == eventSlug }
    }
    if (direct != null && direct.outcomes.size == 2 && direct.outcomes.distinct().size == 2 &&
        direct.outcomes.none { it.isBlank() || isYesOutcome(it) || it.equals("No", true) }
    ) {
        val indices = teamPair?.map { team -> direct.outcomes.indexOfFirst(team::matches) }
        val order = when {
            indices != null && indices.toSet() == setOf(0, 1) -> indices
            direct.sportsMarketType == "moneyline" -> direct.outcomes.indices.toList()
            else -> return emptyList()
        }
        return order.map { index ->
            val label = direct.outcomes[index]
            val team = teams.singleOrNull { it.matches(label) }
            MatchOutcome(label, direct, index, team)
        }
    }

    // Three-way results use the Yes token of three separate contracts.
    if (teamPair == null) return emptyList()
    val candidates = moneylines.ifEmpty { markets.filter { it.active && it.sportsMarketType == null } }
    fun side(suffix: String?, team: MatchTeamDto?): MatchOutcome<M>? {
        val sideSlug = suffix?.takeIf(String::isNotBlank)?.let { "$eventSlug-$it" }
        // Team and market names can use different spellings for the same side.
        val market = candidates.singleOrNull { it.slug == sideSlug } ?: moneylines.singleOrNull {
            team?.matches(it.groupItemTitle) ?: it.groupItemTitle?.substringBefore(" (").equals("Draw", true)
        } ?: return null
        val yes = market.outcomes.indexOfFirst(::isYesOutcome)
        if (market.outcomes.size != 2 || yes < 0 || !market.outcomes[1 - yes].equals("No", true)) return null
        val label = market.getTitleOrDefault(team?.name?.takeIf(String::isNotBlank) ?: team?.abbreviation ?: "Draw")
        return MatchOutcome(label.substringBefore(" ("), market, yes, team)
    }
    val first = side(teamPair[0].abbreviation, teamPair[0]) ?: return emptyList()
    val draw = side("draw", null) ?: return emptyList()
    val second = side(teamPair[1].abbreviation, teamPair[1]) ?: return emptyList()
    val sides = listOf(first, draw, second)
    return sides.takeIf { it.distinctBy { side -> side.market.slug }.size == sides.size }.orEmpty()
}
