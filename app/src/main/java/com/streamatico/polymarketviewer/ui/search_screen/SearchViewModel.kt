package com.streamatico.polymarketviewer.ui.search_screen

import android.util.Log
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import com.streamatico.polymarketviewer.data.model.gamma_api.OptimizedEventDto
import com.streamatico.polymarketviewer.data.preferences.WatchlistInteractor
import com.streamatico.polymarketviewer.domain.repository.PolymarketRepository
import com.streamatico.polymarketviewer.ui.shared.UiError
import com.streamatico.polymarketviewer.ui.shared.toUiError

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds


class SearchViewModel(
    private val polymarketRepository: PolymarketRepository,
    private val watchlistInteractor: WatchlistInteractor,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val watchlistIds: StateFlow<Set<String>> = watchlistInteractor.watchlistIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.Empty)
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    @OptIn(SavedStateHandleSaveableApi::class)
    val searchFieldState = savedStateHandle.saveable(key = "searchField", saver = TextFieldState.Saver) {
        TextFieldState()
    }

    init {
        observeSearchQuery()
    }

    @OptIn(FlowPreview::class)
    private fun observeSearchQuery() {
        viewModelScope.launch {
            snapshotFlow { searchFieldState.text.toString() }
                .debounce(SEARCH_DEBOUNCE_MS.milliseconds)
                .map { it.trim() }
                .distinctUntilChanged()
                .collectLatest { query ->

                    if (query.isEmpty()) {
                        _uiState.value = SearchUiState.Empty
                        return@collectLatest
                    }

                    if (query.length < MIN_QUERY_LENGTH) {
                        return@collectLatest
                    }

                    _uiState.value = SearchUiState.Loading

                    performSearch(query)
                }
        }
    }

    fun clearSearch() {
        searchFieldState.clearText()
        _uiState.value = SearchUiState.Empty
    }

    private suspend fun performSearch(query: String) {
        _uiState.value = SearchUiState.Loading

        try {
            Log.d("SearchViewModel", "Searching for: $query")

            val result = polymarketRepository.searchPublicOptimized(
                query = query,
                limitPerType = 20,
                eventsStatus = "active"
            )

            result.onSuccess { (events) ->
                val foundEvents = events.orEmpty()
                _uiState.value = SearchUiState.Success(foundEvents)
                Log.d("SearchViewModel", "Found ${foundEvents.size} events")
            }

            result.onFailure { throwable ->
                Log.e("SearchViewModel", "Search failed", throwable)
                _uiState.value = SearchUiState.Error(
                    throwable.toUiError(title = "Failed to search events")
                )
            }
        } catch (e: Exception) {
            Log.e("SearchViewModel", "Search error", e)
            _uiState.value = SearchUiState.Error(
                e.toUiError(title = "Failed to search events")
            )
        }
    }

    fun toggleWatchlist(eventId: String) {
        viewModelScope.launch {
            watchlistInteractor.toggleWatchlist(eventId)
        }
    }

    fun retrySearch() {
        val currentQuery = searchFieldState.text.toString().trim()
        if (currentQuery.length >= MIN_QUERY_LENGTH) {
            _uiState.value = SearchUiState.Loading
            viewModelScope.launch {
                performSearch(currentQuery)
            }
        }
    }
}

private const val SEARCH_DEBOUNCE_MS = 1000L
private const val MIN_QUERY_LENGTH = 2

sealed interface SearchUiState {
    data object Empty : SearchUiState
    data object Loading : SearchUiState
    data class Success(val events: List<OptimizedEventDto>) : SearchUiState
    data class Error(val error: UiError) : SearchUiState
}
