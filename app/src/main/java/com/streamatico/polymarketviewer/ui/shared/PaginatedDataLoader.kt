package com.streamatico.polymarketviewer.ui.shared

import android.util.Log
import com.streamatico.polymarketviewer.data.model.data_api.DataApiPage
import com.streamatico.polymarketviewer.data.model.data_api.InvalidPageCursorException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PaginatedUiState<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = false,
    val canLoadMore: Boolean = true,
    val hasError: Boolean = false,
)

class PaginatedDataLoader<T>(
    private val scope: CoroutineScope,
    private val fetchData: suspend (cursor: String?) -> Result<DataApiPage<T>>,
    private val dataTitle: String? = null,
) {
    private val _state = MutableStateFlow(PaginatedUiState<T>())
    val state: StateFlow<PaginatedUiState<T>> = _state.asStateFlow()

    private var nextCursor: String? = null

    fun loadMore(reset: Boolean = false) {
        val currentState = _state.value
        if ((!currentState.canLoadMore && !reset) || currentState.isLoading) return

        if (reset) {
            nextCursor = null
            _state.value = PaginatedUiState(isLoading = true)
        } else {
            _state.value = currentState.copy(isLoading = true, hasError = false)
        }

        scope.launch {
            // Even an empty page can lead to more results. Only a null cursor ends the list.
            do {
                val (items, pagination) = fetchData(nextCursor).getOrElse { throwable ->
                    Log.e("PaginatedDataLoader", "Failed to load ${dataTitle.orEmpty()}", throwable)
                    if (throwable is InvalidPageCursorException) nextCursor = null
                    _state.update { it.copy(isLoading = false, hasError = true) }
                    return@launch
                }
                val isFirstPage = nextCursor == null
                nextCursor = pagination.nextCursor
                val hasNextPage = nextCursor != null
                val skipEmptyPage = items.isEmpty() && hasNextPage
                _state.update {
                    it.copy(
                        items = if (isFirstPage) items else it.items + items,
                        isLoading = skipEmptyPage,
                        canLoadMore = hasNextPage,
                    )
                }
            } while (skipEmptyPage)
        }
    }

    fun loadIfNeeded() {
        if (_state.value.items.isEmpty() && _state.value.canLoadMore && !_state.value.isLoading && !_state.value.hasError) {
            loadMore()
        }
    }
}

/**
 * A State Holder for a paginated list that exposes both state and actions.
 * This class is intended to be exposed by ViewModels to the UI layer.
 */
class PaginatedList<T>(
    private val loader: PaginatedDataLoader<T>,
) {
    val state: StateFlow<PaginatedUiState<T>> = loader.state

    fun loadMore() = loader.loadMore()
    fun refresh() = loader.loadMore(reset = true)
    fun loadIfNeeded() = loader.loadIfNeeded()
}
