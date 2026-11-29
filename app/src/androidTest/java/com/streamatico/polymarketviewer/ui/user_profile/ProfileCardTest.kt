package com.streamatico.polymarketviewer.ui.user_profile

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.streamatico.polymarketviewer.R
import com.streamatico.polymarketviewer.ui.shared.UiFormatter
import com.streamatico.polymarketviewer.ui.tooling.ProfilePreviewMocks
import com.streamatico.polymarketviewer.ui.user_profile.components.ClosedPositionItem
import com.streamatico.polymarketviewer.ui.user_profile.components.PositionItem
import com.streamatico.polymarketviewer.ui.user_profile.components.UserActivityItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileCardTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun closedLossShowsRealizedPnlWithoutAnEstimatedPayout() {
        val position = ProfilePreviewMocks.closedPositionsSample.first().copy(
            title = "Miami Marlins vs. Chicago Cubs",
            avgPrice = 0.587,
            totalBought = 2783.2292,
            realizedPnl = -1633.9949,
            percentRealizedPnl = -100.0,
        )
        compose.setContent { ClosedPositionItem(position) {} }
        compose.onNodeWithText(compose.activity.getString(R.string.position_realized_pnl)).assertIsDisplayed()
        compose.onNodeWithText(UiFormatter.formatCurrency(-1633.99), substring = true).assertIsDisplayed()
        compose.onNodeWithText(UiFormatter.formatCurrency(-0.24)).assertDoesNotExist()
    }

    @Test
    fun rebateShowsCashWithoutShares() {
        val rebate = ProfilePreviewMocks.sampleUserActivityTrade.copy(
            type = "MAKER_REBATE", title = "", size = 1.3513, usdcSize = 1.3513,
        )
        compose.setContent { UserActivityItem(rebate, onClick = null) }
        compose.onNodeWithText(compose.activity.getString(R.string.activity_title_maker_rebate)).assertIsDisplayed()
        compose.onNodeWithText(UiFormatter.formatCurrency(1.3513)).assertIsDisplayed()
        val shares = compose.activity.getString(R.string.activity_shares_format, UiFormatter.formatPositionSize(rebate.size))
        compose.onNodeWithText(shares).assertDoesNotExist()
    }

    @Test
    fun activePositionOmitsUnknownEndDate() {
        val position = ProfilePreviewMocks.positionsSample.first().copy(endDate = "1970-01-01")
        compose.setContent { PositionItem(position) {} }
        compose.onNodeWithText(position.title.orEmpty()).assertIsDisplayed()
        compose.onNodeWithText("1970-01-01", substring = true).assertDoesNotExist()
    }
}
