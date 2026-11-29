package com.streamatico.polymarketviewer.ui.shared

import com.streamatico.polymarketviewer.data.model.data_api.DataApiError
import com.streamatico.polymarketviewer.data.model.data_api.DataApiPage
import com.streamatico.polymarketviewer.data.model.data_api.DataApiPagination
import com.streamatico.polymarketviewer.data.model.data_api.InvalidPageCursorException
import com.streamatico.polymarketviewer.data.network.polymarketJson
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ProfilePaginationTest {
    @Test
    fun `only cursor validation errors restart pagination`() {
        val error = polymarketJson.decodeFromString<DataApiError>(
            """{"code":"invalid_request","error":"invalid cursor","retryable":false}""",
        )
        assertTrue(error.isInvalidCursor)
        assertTrue(error.copy(error = "invalid value", parameter = "cursor").isInvalidCursor)
        assertFalse(error.copy(error = "invalid user", parameter = "user").isInvalidCursor)
        assertFalse(error.copy(code = "dependency_unavailable").isInvalidCursor)
    }

    @Test
    fun `short and empty pages advance by cursor and a failed page retries without duplicating rows`() = runTest {
        val requests = mutableListOf<String?>()
        val loader = PaginatedDataLoader(
            scope = this,
            fetchData = { cursor ->
                requests.add(cursor)
                when (cursor) {
                    null -> Result.success(DataApiPage(listOf(1), DataApiPagination("second")))
                    "second" -> Result.success(DataApiPage(emptyList(), DataApiPagination("third")))
                    "third" -> if (requests.count { it == cursor } == 1) {
                        Result.failure(IOException("temporary failure"))
                    } else {
                        Result.success(DataApiPage(listOf(2), DataApiPagination()))
                    }
                    else -> error("Unexpected cursor")
                }
            },
        )

        loader.loadMore()
        loader.loadMore()
        runCurrent()
        assertEquals(listOf(1), loader.state.value.items)
        assertTrue(loader.state.value.canLoadMore)

        loader.loadMore()
        runCurrent()
        assertTrue(loader.state.value.hasError)
        assertEquals(listOf(1), loader.state.value.items)

        loader.loadMore()
        runCurrent()
        loader.loadMore()
        runCurrent()
        assertEquals(listOf(null, "second", "third", "third"), requests)
        assertEquals(listOf(1, 2), loader.state.value.items)
        assertFalse(loader.state.value.canLoadMore)
        assertFalse(loader.state.value.hasError)
    }

    @Test
    fun `retry after a rejected cursor replaces stale rows from the first page`() = runTest {
        val requests = mutableListOf<String?>()
        val loader = PaginatedDataLoader(
            scope = this,
            fetchData = { cursor ->
                requests.add(cursor)
                when (requests.size) {
                    1 -> Result.success(DataApiPage(listOf("old"), DataApiPagination("expired")))
                    2 -> Result.failure(InvalidPageCursorException(IOException("invalid cursor")))
                    3 -> Result.failure(IOException("offline"))
                    4 -> Result.success(DataApiPage(listOf("new"), DataApiPagination("next")))
                    else -> Result.success(DataApiPage(listOf("last"), DataApiPagination()))
                }
            },
        )

        repeat(3) {
            loader.loadMore()
            runCurrent()
        }
        assertTrue(loader.state.value.hasError)
        assertEquals(listOf("old"), loader.state.value.items)
        repeat(2) {
            loader.loadMore()
            runCurrent()
        }
        assertEquals(listOf(null, "expired", null, null, "next"), requests)
        assertEquals(listOf("new", "last"), loader.state.value.items)
        assertFalse(loader.state.value.hasError)
        assertFalse(loader.state.value.canLoadMore)
    }
}
