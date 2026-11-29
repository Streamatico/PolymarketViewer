package com.streamatico.polymarketviewer.ui.event_list.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.streamatico.polymarketviewer.data.model.gamma_api.MatchTeamDto

internal val MatchTeamDto.hasBadge: Boolean
    get() = !logo.isNullOrBlank() || !abbreviation.isNullOrBlank()

@Composable
internal fun TeamBadge(team: MatchTeamDto) {
    var failed by remember(team.logo) { mutableStateOf(false) }
    val modifier = Modifier.padding(end = 8.dp).size(28.dp).clip(MaterialTheme.shapes.extraSmall)
    if (!team.logo.isNullOrBlank() && !failed) {
        AsyncImage(model = team.logo, contentDescription = null, modifier = modifier, onError = { failed = true })
    } else if (!team.abbreviation.isNullOrBlank()) {
        val rgb = remember(team.color) {
            team.color?.takeIf { it.length == 7 && it.startsWith('#') }?.drop(1)?.toIntOrNull(16)
        }
        val background = rgb?.let { Color(it or 0xFF000000.toInt()) } ?: MaterialTheme.colorScheme.secondaryContainer
        Box(modifier.background(background).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Text(
                text = team.abbreviation.uppercase(),
                modifier = Modifier.padding(horizontal = 1.dp),
                style = MaterialTheme.typography.labelSmall,
                color = if (background.luminance() > 0.179f) Color.Black else Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = 11.sp)
            )
        }
    }
}
