package com.streamatico.polymarketviewer.ui.event_detail.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.Legend
import com.patrykandpatrick.vico.compose.common.LegendItem
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.rememberHorizontalLegend
import com.streamatico.polymarketviewer.data.model.gamma_api.EventDto
import com.streamatico.polymarketviewer.R
import com.streamatico.polymarketviewer.ui.event_detail.ChartHistoryState
import com.streamatico.polymarketviewer.ui.event_detail.ChartSeriesKey
import com.streamatico.polymarketviewer.ui.event_detail.TimeRange
import com.streamatico.polymarketviewer.ui.shared.UiFormatter
import com.streamatico.polymarketviewer.ui.shared.uses24HourClock
import com.streamatico.polymarketviewer.ui.tooling.PreviewMocks
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import kotlin.time.Duration.Companion.days

private val intradaySpanSeconds = 1.days.inWholeSeconds
private val shortHistorySpanSeconds = 31.days.inWholeSeconds

private val chartLineColors = listOf(
    Color(0xFF8966C5), // Purple
    Color(0xFF008984), // Teal
    Color(0xFFC47B29), // Amber
    Color(0xFF1773B7), // Blue
    Color(0xFFC64561), // Raspberry
)

@Composable
fun EventChartSection(
    chartModelProducer: CartesianChartModelProducer,
    event: EventDto,
    selectedRange: TimeRange,
    onRangeSelected: (TimeRange) -> Unit,
    modifier: Modifier = Modifier,
    chartState: ChartHistoryState = ChartHistoryState.Ready,
    onRetryChart: () -> Unit = {},
) {
    val timeRanges = TimeRange.entries
        .filter { it != TimeRange.H6 }
        .toTypedArray()

    val outcomes = event.matchOutcomes

    val context = LocalContext.current
    val timeSkeleton = UiFormatter.timeSkeleton(uses24HourClock())
    val xAxisValueFormatter = remember(timeSkeleton, LocalConfiguration.current.locales, ZoneId.systemDefault()) {
        val time = UiFormatter.localDateFormatter(context, timeSkeleton)
        val day = UiFormatter.localDateFormatter(context, "MMMd")
        val month = UiFormatter.localDateFormatter(context, "yMMM")
        CartesianValueFormatter { chart, value, _ ->
            val span = chart.ranges.maxX - chart.ranges.minX
            val formatter = when {
                span <= intradaySpanSeconds -> time
                span <= shortHistorySpanSeconds -> day
                else -> month
            }
            formatter.format(Date.from(Instant.ofEpochSecond(value.toLong())))
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (outcomes.isNotEmpty()) {
            Text(stringResource(R.string.event_match_result), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                outcomes.forEachIndexed { index, outcome ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(chartLineColors[index], CircleShape))
                        Text("${outcome.label}  ${UiFormatter.formatPriceAsPercentage(outcome.price)}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.Center
        ) {
            SingleChoiceSegmentedButtonRow {
                timeRanges
                    .forEachIndexed { index, range ->

                        val rangeName = when (range) {
                            TimeRange.H1 -> "1H"
                            TimeRange.H6 -> "6H"
                            TimeRange.D1 -> "1D"
                            TimeRange.W1 -> "1W"
                            TimeRange.M1 -> "1M"
                            TimeRange.ALL -> "ALL"
                        }

                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = timeRanges.size),
                            onClick = { onRangeSelected(range) },
                            selected = range == selectedRange
                        ) {
                            Text(rangeName)
                        }
                    }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        when (chartState) {
            ChartHistoryState.Loading -> {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                return@Column
            }
            ChartHistoryState.Empty -> {
                Text(stringResource(R.string.chart_no_price_history), style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            ChartHistoryState.Partial, ChartHistoryState.Error -> {
                val message = if (chartState == ChartHistoryState.Partial) R.string.chart_partial_history else R.string.chart_history_error
                Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRetryChart) { Text(stringResource(R.string.action_retry)) }
                if (chartState == ChartHistoryState.Error) return@Column
            }
            ChartHistoryState.Ready -> Unit
        }

        val lineLayer = rememberLineCartesianLayer(
            remember {
                val lines = chartLineColors.map { LineCartesianLayer.Line(LineCartesianLayer.LineFill.single(Fill(it))) }
                val dots = chartLineColors.map { color ->
                    val point = LineCartesianLayer.Point(ShapeComponent(Fill(color), CircleShape), size = 8.dp)
                    LineCartesianLayer.Line(
                        fill = LineCartesianLayer.LineFill.single(Fill(color)),
                        pointProvider = LineCartesianLayer.PointProvider.single(point),
                    )
                }
                LineCartesianLayer.LineProvider { key, index, extras ->
                    val styles = if (extras[ChartSeriesKey][index].isSinglePoint) dots else lines
                    styles[(key as? Int ?: index) % styles.size]
                }
            },
            rangeProvider = EventChartRangeProvider
        )

        val legend = if (outcomes.isEmpty() && event.markets.size > 1) {
            rememberEventChartLegend()
        } else null

        CartesianChartHost(
            modifier = Modifier.height(280.dp),
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            chart = rememberCartesianChart(
                lineLayer,
                marker = rememberChartMarker(),
                startAxis = VerticalAxis.rememberStart(
                    valueFormatter = CartesianValueFormatter { _: CartesianMeasuringContext, value: Double, _ ->
                        "${value.toInt()}%"
                    }
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    valueFormatter = xAxisValueFormatter,
                    itemPlacer = remember {
                        HorizontalAxis.ItemPlacer.aligned()
                    }
                ),

                legend = legend,
            ),
            modelProducer = chartModelProducer,
            placeholder = {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center),
                )
            }
        )
    }
}

@Composable
private fun rememberEventChartLegend(): Legend<CartesianMeasuringContext, CartesianDrawingContext> {
    val legendItemLabelComponent = rememberTextComponent(style = TextStyle(color = MaterialTheme.colorScheme.onSurfaceVariant))

    return rememberHorizontalLegend(
        items = { extraStore ->
            extraStore[ChartSeriesKey]
                .forEach { orderedLabel ->
                    add(
                        LegendItem(
                            ShapeComponent(Fill(chartLineColors[orderedLabel.order % chartLineColors.size]), CircleShape),
                            legendItemLabelComponent,
                            orderedLabel.label,
                        )
                    )
                }
        },
        padding = Insets(top = 16.dp),
    )
}

@Preview(showBackground = true)
@Composable
private fun EventChartSectionPreview() {
    EventChartSection(
        chartModelProducer = PreviewMocks.previewChartModelProducer,
        event = PreviewMocks.sampleEvent1,
        selectedRange = TimeRange.D1,
        onRangeSelected = {}
    )
}

