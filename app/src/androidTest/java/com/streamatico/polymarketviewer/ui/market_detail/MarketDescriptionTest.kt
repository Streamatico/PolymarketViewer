package com.streamatico.polymarketviewer.ui.market_detail

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.streamatico.polymarketviewer.R
import com.streamatico.polymarketviewer.data.model.gamma_api.demoMarketDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MarketDescriptionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun wrappedParagraphCanBeReadInFullAndCollapsedAgain() {
        val description = "The final score determines the outcome. ".repeat(6) + "Overtime counts."
        showMarket(description)
        val showMore = compose.onNodeWithText(compose.activity.getString(R.string.action_show_more))
        val showLess = compose.onNodeWithText(compose.activity.getString(R.string.action_show_less))

        val collapsed = layoutOf(description)
        assertEquals(5, collapsed.lineCount)
        assertTrue(collapsed.isLineEllipsized(4))
        showMore.performScrollTo().performClick()

        val expanded = layoutOf(description)
        assertTrue(expanded.lineCount > 5)
        assertFalse(expanded.hasVisualOverflow)
        assertEquals(description.length, expanded.getLineEnd(expanded.lineCount - 1))
        showLess.performScrollTo().performClick()

        assertTrue(layoutOf(description).isLineEllipsized(4))
        showMore.assertExists()
    }

    @Test
    fun expandedRulesStayExpandedAfterStateRestoration() {
        val description = "One\nTwo\nThree\nFour\nFive\nOvertime counts."
        val market = demoMarketDto(description = description)
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MarketDetailsContent(market) }

        compose.onNodeWithText(compose.activity.getString(R.string.action_show_more)).performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()

        assertFalse(layoutOf(description).hasVisualOverflow)
        compose.onNodeWithText(compose.activity.getString(R.string.action_show_less)).assertExists()
    }

    @Test
    fun exactlyFiveVisibleLinesDoNotOfferExpansion() {
        val description = "One\nTwo\nThree\nFour\nFive"
        showMarket(description)

        val layout = layoutOf(description)
        assertEquals(5, layout.lineCount)
        assertFalse(layout.hasVisualOverflow)
        compose.onNodeWithText(compose.activity.getString(R.string.action_show_more)).assertDoesNotExist()
    }

    private fun showMarket(description: String) {
        val market = demoMarketDto(description = description)
        compose.setContent { MarketDetailsContent(market, modifier = Modifier.width(240.dp)) }
    }

    private fun layoutOf(description: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(description).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
            assertTrue(getLayout(results))
        }
        return results.single()
    }
}
