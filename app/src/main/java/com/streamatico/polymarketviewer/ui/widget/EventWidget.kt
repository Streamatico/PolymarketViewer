package com.streamatico.polymarketviewer.ui.widget

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.color.ColorProviders
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.preview.ExperimentalGlancePreviewApi
import androidx.glance.preview.Preview
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.streamatico.polymarketviewer.R
import com.streamatico.polymarketviewer.data.model.gamma_api.MarketResolutionStatus
import com.streamatico.polymarketviewer.domain.model.EventType
import com.streamatico.polymarketviewer.ui.shared.MarketBadgeState
import com.streamatico.polymarketviewer.ui.shared.UiFormatter
import com.streamatico.polymarketviewer.ui.widget.components.WidgetHorizontalDivider
import com.streamatico.polymarketviewer.ui.widget.components.WidgetTitleBar
import com.streamatico.polymarketviewer.ui.widget.theme.PolymarketGlanceTheme
import com.streamatico.polymarketviewer.ui.widget.tooling.WidgetPreviewMocks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Date
import kotlin.math.max

internal class EventWidget : GlanceAppWidget {
    override val sizeMode: SizeMode = SizeMode.Exact

    private val pinPreview: EventWidgetRenderState?

    constructor() : this(null)

    private constructor(preview: EventWidgetRenderState?) : super() {
        pinPreview = preview
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        coroutineScope {
            val initialSnapshot = if (pinPreview == null) getAppWidgetState<Preferences>(context, id).readSnapshot() else pinPreview.snapshot
            // All size variants in this Glance session share the same decoded images.
            val snapshots = MutableStateFlow(initialSnapshot)
            val images = snapshots.map { snapshot ->
                val paths = listOfNotNull(snapshot?.imageCachePath) + snapshot?.rows.orEmpty().mapNotNull { it.teamLogoCachePath }
                paths.distinct().associateWith { path -> BitmapFactory.decodeFile(path)?.let(::ImageProvider) }
            }.flowOn(Dispatchers.IO).stateIn(this)

            provideContent {
                val state = pinPreview ?: currentState<Preferences>().let { prefs ->
                    remember(prefs) { EventWidgetRenderState(prefs.readSelection(), prefs.readSnapshot(), false) }
                }
                SideEffect { snapshots.value = state.snapshot }
                val providers by images.collectAsState()
                PolymarketGlanceTheme { EventWidgetContent(state, providers) }
            }
        }
    }

    companion object {
        fun createWithPreview(state: EventWidgetRenderState) = EventWidget(state)
    }
}

@Composable
private fun EventWidgetContent(state: EventWidgetRenderState, images: Map<String, ImageProvider?> = emptyMap()) {
    val context = LocalContext.current
    val size = LocalSize.current

    val selection = state.selection
    val snapshot = state.snapshot

    val rows = snapshot?.rows.orEmpty()
    val totalRowsCount = (snapshot?.totalRowsCount ?: 0).takeIf { it > 0 } ?: rows.size

    val isBinaryEvent = snapshot?.eventType == EventType.BinaryEvent

    val fontScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
    val rowHeight = maxOf(TEAM_LOGO_SIZE, ROW_TEXT_HEIGHT * fontScale) + ROW_BOTTOM_PADDING
    val desiredBodyHeight = if (isBinaryEvent) HERO_HEIGHT * fontScale + PROGRESS_SECTION_HEIGHT else {
        rowHeight * rows.size.coerceIn(1, PRIORITY_ROWS)
    }
    val normalHeight = HEADER_HEIGHT + desiredBodyHeight + FOOTER_BOTTOM_PADDING
    val compact = size.height < normalHeight
    val showFooter = size.height >= normalHeight + FOOTER_HEIGHT * fontScale
    val headerHeight = if (compact) COMPACT_TITLE_HEIGHT * fontScale else HEADER_HEIGHT + FOOTER_BOTTOM_PADDING
    val available = size.height - headerHeight - (if (showFooter) FOOTER_HEIGHT * fontScale else 0.dp)
    val slots = (available / rowHeight).toInt().coerceIn(1, MAX_VISIBLE_ROWS)
    val showMore = totalRowsCount > slots && slots > 1
    val visibleRows = rows.take(if (showMore) slots - 1 else slots)
    val remaining = if (showMore) totalRowsCount - visibleRows.size else 0

    val title = snapshot?.eventTitle
        ?: selection?.eventTitle
        ?: context.getString(R.string.widget_select_event)
    val metadata = UiFormatter.eventCardMetadata(snapshot?.volume, snapshot?.leagueName, glanceStringResource(R.string.volume_suffix))
    val badgeState = snapshot?.run { MarketBadgeState.from(active = active, closed = closed, endDate = endDate) }
    val badgeText = badgeState?.let { UiFormatter.getMarketBadgeText(context, it) }
    val updatedText = formatUpdatedLabel(context, snapshot?.updatedAt)

    val clickAction = if (state.disableInteractions) {
        null
    } else {
        selection?.eventSlug?.let { EventWidgetActions.openEventAction(context, eventSlug = it) }
    }

    val themeColors = GlanceTheme.colors
    val secondaryStyle = TextStyle(color = themeColors.onSurfaceVariant)
    val badgeStyle = TextStyle(
        color = if (badgeState == MarketBadgeState.Locked) themeColors.error else themeColors.onSurfaceVariant
    )

    val widgetBackgroundColor = themeColors.surface

    @Composable
    fun RefreshButton() {
        if (!state.disableInteractions) {
            CircleIconButton(
                onClick = EventWidgetActions.refreshWidgetAction(),
                imageProvider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = context.getString(R.string.widget_refresh),
                backgroundColor = widgetBackgroundColor
            )
        }
    }

    @Composable
    fun Outcomes() {
        when {
            visibleRows.isEmpty() -> Text(
                text = context.getString(if (selection == null) R.string.widget_select_event else R.string.widget_loading),
                style = secondaryStyle
            )
            isBinaryEvent -> BinaryEventContent(themeColors, visibleRows.first())
            else -> MultiRowEventContent(themeColors, visibleRows, remaining, images, showStatus = !compact)
        }
    }

    Scaffold(
        modifier = GlanceModifier.fillMaxSize().cornerRadius(16.dp).let { modifier ->
            if (clickAction != null) modifier.clickable(clickAction) else modifier
        },
        backgroundColor = widgetBackgroundColor,
        titleBar = {
            if (!compact) {
                WidgetTitleBar(
                    startIcon = images[snapshot?.imageCachePath] ?: ImageProvider(R.drawable.ic_event_default),
                    startIconSize = IMAGE_WIDTH,
                    title = title,
                    actions = { RefreshButton() }
                )
            }
        }
    ) {
        if (compact) {
            // Keep the full refresh touch target beside the content to leave room for the outcomes.
            Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(title, maxLines = 1, style = TextStyle(color = themeColors.onSurface, fontWeight = FontWeight.Bold))
                    Outcomes()
                }
                RefreshButton()
            }
            return@Scaffold
        }
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) { Outcomes() }

            if (showFooter) {
                WidgetHorizontalDivider()

                // Footer: Two rows for better information grouping
                Column {
                    if (metadata.isNotEmpty()) {
                        Text(text = metadata, maxLines = 1, style = secondaryStyle)
                    }

                    // Row 2: Status badge (left), Updated time (right)
                    if (badgeText != null || updatedText != null) {
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Row(modifier = GlanceModifier.fillMaxWidth()) {
                            badgeText?.let {
                                Text(text = it, maxLines = 1, style = badgeStyle)
                            }
                            Spacer(modifier = GlanceModifier.defaultWeight())
                            updatedText?.let {
                                Text(text = it, maxLines = 1, style = secondaryStyle)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = GlanceModifier.height(FOOTER_BOTTOM_PADDING))
        }
    }
}

@Composable
private fun MultiRowEventContent(
    themeColors: ColorProviders,
    rows: List<EventWidgetRow>,
    remaining: Int,
    images: Map<String, ImageProvider?>,
    showStatus: Boolean
) {
    // Wrap header elements in a single Column
    // so the outer defaultWeight Column's child count stays within the
    // RemoteViews 10-child-per-container limit.

    // Chunk rows into groups to respect RemoteViews' 10-child-per-container limit.
    var overallIndex = 0
    rows.chunked(MAX_ROWS_PER_GROUP).fastForEach { chunk ->
        Column {
            chunk.fastForEach { row ->
                val isFirst = overallIndex == 0
                OutcomeRowContent(
                    themeColors = themeColors,
                    row = row,
                    isFirst = isFirst,
                    logo = images[row.teamLogoCachePath],
                    showStatus = showStatus
                )
                overallIndex++
            }
        }
    }

    if (remaining > 0) {
        Text(
            modifier = GlanceModifier
                .fillMaxWidth(),
            text = glancePluralResource(R.plurals.widget_more_count, remaining, remaining),
            style = TextStyle(
                color = themeColors.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        )
    }
}

@Composable
private fun BinaryEventContent(
    themeColors: ColorProviders,
    row: EventWidgetRow,
) {
    val progress = row.price?.toFloat() ?: 0f
    val textStyle = TextStyle(
        color = themeColors.primary,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold
    )

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Text(
                    text = row.title,
                    style = textStyle
                )

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = row.displayValue,//formatHeroPercent(progress),
                    style = textStyle
                )
            }
            Spacer(modifier = GlanceModifier.height(4.dp))

            LinearProgressIndicator(
                progress = progress.coerceIn(0f, 1f),
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(PROGRESS_BAR_HEIGHT),
                color = themeColors.primary,
                backgroundColor = themeColors.surfaceVariant
            )
            Spacer(modifier = GlanceModifier.height(10.dp))
        }
    }
}

@Composable
private fun OutcomeRowContent(
    themeColors: ColorProviders,
    row: EventWidgetRow,
    isFirst: Boolean,
    logo: ImageProvider?,
    showStatus: Boolean
) {
    val rowTitleStyle = TextStyle(
        color = themeColors.onSurface,
        fontWeight = FontWeight.Medium
    )
    val primaryValueStyle = TextStyle(
        color = themeColors.primary,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp
    )
    val secondaryValueStyle = TextStyle(
        color = themeColors.onSurfaceVariant,
        fontWeight = FontWeight.Medium
    )

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(bottom = ROW_BOTTOM_PADDING),
        verticalAlignment = Alignment.CenterVertically
    ) {
        logo?.let {
            Image(
                provider = it,
                contentDescription = null,
                modifier = GlanceModifier.size(TEAM_LOGO_SIZE)
            )
            Spacer(GlanceModifier.width(6.dp))
        }
        Text(
            text = row.title,
            modifier = GlanceModifier.defaultWeight(),
            maxLines = 1,
            style = rowTitleStyle
        )
        if (showStatus && row.resolutionStatus != null) {
            Spacer(modifier = GlanceModifier.width(8.dp))

            val resolutionText = when (row.resolutionStatus) {
                MarketResolutionStatus.RESOLVED -> glanceStringResource(R.string.status_resolved)
                MarketResolutionStatus.DISPUTED -> glanceStringResource(R.string.status_disputed)
            }

            Text(
                text = resolutionText,
                maxLines = 1,
                style = TextStyle(
                    color = themeColors.primary,
                    fontWeight = FontWeight.Medium
                )
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))
        Text(
            text = row.displayValue,
            maxLines = 1,
            style = if (isFirst) primaryValueStyle else secondaryValueStyle
        )
    }
}

@Composable
@ReadOnlyComposable
private fun glanceStringResource(@StringRes id: Int): String =
    LocalContext.current.getString(id)

@Composable
@ReadOnlyComposable
private fun glancePluralResource(@PluralsRes id: Int, quantity: Int, vararg formatArgs: Any): String =
    LocalContext.current.resources.getQuantityString(id, quantity, *formatArgs)

private fun formatUpdatedLabel(context: Context, updatedAt: OffsetDateTime?): String? {
    if (updatedAt == null) return null
    val duration = Duration.between(updatedAt.toInstant(), Instant.now())
    val minutes = max(1, duration.toMinutes())

    val minutesPerDay = Duration.ofDays(1).toMinutes()
    val value = if (minutes < minutesPerDay) {
        UiFormatter.localDateFormatter(context, UiFormatter.timeSkeleton(context)).format(Date.from(updatedAt.toInstant()))
    } else {
        "${minutes / minutesPerDay}d"
    }

    return context.getString(R.string.widget_updated_format, value)
}

internal data class EventWidgetRenderState(
    val selection: EventWidgetSelection?,
    val snapshot: EventWidgetSnapshot?,
    val disableInteractions: Boolean
)


// ===== Previews ===================

@Suppress("unused")
@OptIn(ExperimentalGlancePreviewApi::class)
@Preview(widthDp = 320, heightDp = 180)
@Composable
private fun EventWidgetContentBinaryPreview() {
    PolymarketGlanceTheme {
        EventWidgetContent(state = WidgetPreviewMocks.previewWidgetState(eventType = EventType.BinaryEvent))
    }
}

@Suppress("unused")
@OptIn(ExperimentalGlancePreviewApi::class)
@Preview(widthDp = 320, heightDp = 180)
@Composable
private fun EventWidgetContentCategoricalPreview() {
    PolymarketGlanceTheme {
        EventWidgetContent(state = WidgetPreviewMocks.previewWidgetState(eventType = EventType.CategoricalMarket))
    }
}

@Suppress("unused")
@OptIn(ExperimentalGlancePreviewApi::class)
@Preview(widthDp = 320, heightDp = 220)
@Composable
private fun EventWidgetContentMultiMarketPreview() {
    PolymarketGlanceTheme {
        EventWidgetContent(state = WidgetPreviewMocks.previewWidgetState(eventType = EventType.MultiMarket))
    }
}

@Suppress("unused")
@OptIn(ExperimentalGlancePreviewApi::class)
@Preview(widthDp = 320, heightDp = 180)
@Composable
private fun EventWidgetLoadingPreview() {
    PolymarketGlanceTheme {
        EventWidgetContent(state = WidgetPreviewMocks.previewWidgetState(eventType = EventType.MultiMarket, isEmpty = true))
    }
}

private val IMAGE_WIDTH = 40.dp
private val HEADER_HEIGHT = IMAGE_WIDTH + 24.dp // Title bar icon padding and row padding.
private val COMPACT_TITLE_HEIGHT = 20.dp
private val FOOTER_BOTTOM_PADDING = 8.dp
private val FOOTER_HEIGHT = 52.dp // Divider, metadata and update time.
private val ROW_TEXT_HEIGHT = 21.dp
private val TEAM_LOGO_SIZE = 20.dp
private val ROW_BOTTOM_PADDING = 5.dp
private val PROGRESS_BAR_HEIGHT = 8.dp
private val PROGRESS_SECTION_HEIGHT = PROGRESS_BAR_HEIGHT + 10.dp
private val HERO_HEIGHT = 40.dp
private const val PRIORITY_ROWS = 3 // Both teams and the optional draw.
private const val MAX_VISIBLE_ROWS = 23
private const val MAX_ROWS_PER_GROUP = 8 // Glance allows ten direct children per container.
