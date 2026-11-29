package com.streamatico.polymarketviewer.ui.user_profile.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.streamatico.polymarketviewer.R
import com.streamatico.polymarketviewer.data.model.data_api.UserClosedPositionDto
import com.streamatico.polymarketviewer.ui.shared.UiFormatter
import com.streamatico.polymarketviewer.ui.shared.localDateText
import com.streamatico.polymarketviewer.ui.shared.components.TrendText
import com.streamatico.polymarketviewer.ui.tooling.ProfilePreviewMocks

@Composable
internal fun ClosedPositionItem(
    position: UserClosedPositionDto,
    onClick: () -> Unit,
) {
    val profit = position.realizedPnl
    val isWin = profit >= 0

    PositionItemScaffold(
        icon = position.icon,
        title = position.title,
        positionContent = {
            // Outcome Badge
            TrendText(
                isPositive = isWin,
                text = stringResource(if (isWin) R.string.position_won else R.string.position_lost),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )

            Spacer(Modifier.width(8.dp))

            // Price (e.g. "57c")
            val priceCentsText = UiFormatter.formatPriceCents(position.avgPrice)
            Text(
                text = stringResource(
                    R.string.closed_position_summary_format,
                    UiFormatter.formatPositionSize(position.totalBought) ?: "0",
                    position.outcome,
                    priceCentsText,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },

        dateFooterText = stringResource(
            R.string.position_closed_on_format,
            localDateText(position.timestamp),
        ),
        valueHeading = stringResource(R.string.position_realized_pnl),
        pnl = profit,
        percentPnl = position.percentRealizedPnl,

        onClick = onClick,
    )
}

// === Previews ===

@Preview
@Composable
private fun ClosedPositionItemPreview() {
    ClosedPositionItem(
        position = ProfilePreviewMocks.closedPositionsSample.first(),
    ) {}
}
