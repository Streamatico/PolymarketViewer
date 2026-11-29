package com.streamatico.polymarketviewer.ui.widget

import android.content.res.Configuration
import android.graphics.Rect
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.view.descendants
import androidx.glance.appwidget.compose
import androidx.test.platform.app.InstrumentationRegistry
import com.streamatico.polymarketviewer.data.model.gamma_api.MarketResolutionStatus
import com.streamatico.polymarketviewer.domain.model.EventType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class EventWidgetLayoutTest {
    @Test
    fun compactWidgetsShowAllMatchOutcomesAtDefaultFontScale() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext.createConfigurationContext(Configuration().apply { fontScale = 1f })
        val labels = listOf("Lakers", "Draw", "Grizzlies")
        val snapshot = EventWidgetSnapshot(
            eventId = "game", eventSlug = "game", eventTitle = "Lakers vs. Grizzlies",
            eventType = EventType.CategoricalMarket, closed = false, volume = 1000.0,
            rows = labels.map { EventWidgetRow(it, 0.3, "30%", MarketResolutionStatus.RESOLVED) }
        )
        val widget = EventWidget.createWithPreview(EventWidgetRenderState(null, snapshot, false))
        for (size in listOf(DpSize(180.dp, 100.dp), DpSize(220.dp, 120.dp), DpSize(320.dp, 180.dp))) {
            val views = runBlocking { widget.compose(context, size = size) }
            instrumentation.runOnMainSync {
                val host = FrameLayout(context)
                host.addView(views.apply(context, host))
                val density = context.resources.displayMetrics.density
                val width = (size.width.value * density).roundToInt()
                val height = (size.height.value * density).roundToInt()
                host.measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
                )
                host.layout(0, 0, width, height)
                val textViews = host.descendants.filterIsInstance<TextView>().toList()
                val values = textViews.filter { it.text.toString() == "30%" }
                assertEquals("Outcome values at $size", labels.size, values.size)
                for (view in labels.map { label -> textViews.single { it.text.toString() == label } } + values) {
                    val visible = Rect()
                    assertTrue("${view.text} is clipped at $size", view.getLocalVisibleRect(visible) && visible.height() >= view.lineHeight)
                }
            }
        }
    }
}
