package com.streamatico.polymarketviewer.ui.event_list

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.streamatico.polymarketviewer.data.model.gamma_api.demoEventDto
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EventListPaginationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun tabletLoadsSuccessivePagesWithoutScrolling() {
        val pageSize = 10
        val events = (1..23).map { demoEventDto(id = it.toString(), title = "Event $it") }
        val requestedOffsets = mutableListOf<Int>()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(1280.dp, 1200.dp))) {
                var count by remember { mutableIntStateOf(pageSize) }
                val page = EventListUiState.Success(events.take(count), requestId = count.toLong())
                PageContent(page, canLoadMore = count < events.size) {
                    requestedOffsets += count
                    count = (count + pageSize).coerceAtMost(events.size)
                }
            }
        }

        compose.onNodeWithText("Event 21").assertExists()
        compose.runOnIdle { assertEquals(listOf(10, 20), requestedOffsets) }
    }

    @Test
    fun sameFirstPageFromANewRequestTriggersPaginationAgain() {
        val events = (1..10).map { demoEventDto(id = it.toString(), title = "Event $it") }
        var page by mutableStateOf(EventListUiState.Success(events, requestId = 1))
        val requestedOffsets = mutableListOf<Int>()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(1280.dp, 1200.dp))) {
                PageContent(page, canLoadMore = true) { requestedOffsets += page.nextOffset }
            }
        }

        compose.runOnIdle {
            assertEquals(listOf(10), requestedOffsets)
            // A fast return can deliver the identical first page between two UI frames.
            page = page.copy(requestId = 2)
        }
        compose.runOnIdle { assertEquals(listOf(10, 10), requestedOffsets) }
    }

    @Composable
    private fun PageContent(page: EventListUiState.Success, canLoadMore: Boolean, onLoadMore: () -> Unit) {
        EventListContent(
            uiState = page,
            tags = emptyList(),
            isRefreshing = false,
            isLoadingMore = false,
            areTagsLoading = false,
            canLoadMore = canLoadMore,
            selectedTagSlug = page.tagSlug,
            selectedSortOrder = page.sortOrder,
            watchlistIds = emptySet(),
            onRefresh = {},
            onLoadMore = onLoadMore,
            onTagSelected = {},
            onRetry = {},
            onToggleWatchlist = {},
            onEventClick = {},
            onShowSortOptionsClick = {},
            onSearchClick = null,
            onNavigateBack = null,
            onNavigateToSettings = null,
            onNavigateToAbout = null,
        )
    }
}
