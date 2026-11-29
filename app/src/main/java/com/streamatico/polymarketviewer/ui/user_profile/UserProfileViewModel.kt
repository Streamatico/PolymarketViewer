package com.streamatico.polymarketviewer.ui.user_profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.streamatico.polymarketviewer.data.model.gamma_api.UserProfileDto
import com.streamatico.polymarketviewer.domain.repository.PolymarketRepository
import com.streamatico.polymarketviewer.ui.navigation.NavKeys
import com.streamatico.polymarketviewer.ui.shared.PaginatedDataLoader
import com.streamatico.polymarketviewer.ui.shared.PaginatedList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 20
private const val TAG = "UserProfileViewModel"

sealed interface UserProfileState {
    data object Loading : UserProfileState
    data class Success(val userProfile: UserProfileDto) : UserProfileState
    data object Error : UserProfileState
}


class UserProfileViewModel(
    private val repository: PolymarketRepository,
    navKey: NavKeys.UserProfile,
) : ViewModel() {

    private val userAddress: String = navKey.userAddress

    // Separate state for profile header
    private val _profileState = MutableStateFlow<UserProfileState>(UserProfileState.Loading)
    val profileState: StateFlow<UserProfileState> = _profileState.asStateFlow()

    private val _totalPositionsValue = MutableStateFlow<Double?>(null)
    val totalPositionsValue = _totalPositionsValue.asStateFlow()

    private val _userTraded = MutableStateFlow<Int?>(null)
    val userTraded = _userTraded.asStateFlow()

    // Paginated Lists exposed directly to UI
    val activePositions = PaginatedList(
        PaginatedDataLoader(
            scope = viewModelScope,
            fetchData = { cursor -> repository.getPositions(userAddress, limit = PAGE_SIZE, cursor = cursor) },
            dataTitle = "Active Positions",
        )
    )

    val closedPositions = PaginatedList(
        PaginatedDataLoader(
            scope = viewModelScope,
            fetchData = { cursor -> repository.getClosedPositions(userAddress, limit = PAGE_SIZE, cursor = cursor) },
            dataTitle = "Closed Positions",
        )
    )

    val activities = PaginatedList(
        PaginatedDataLoader(
            scope = viewModelScope,
            fetchData = { cursor -> repository.getActivity(userAddress, limit = PAGE_SIZE, cursor = cursor) },
            dataTitle = "Activities",
        )
    )

    init {
        loadUserProfile()
    }

    fun loadUserProfile() {
        viewModelScope.launch {
            _profileState.value = UserProfileState.Loading
            repository.getUserProfile(userAddress)
                .onSuccess { profile ->
                    _profileState.value = UserProfileState.Success(profile)
                }
                .onFailure { throwable ->
                    Log.e(TAG, "Failed to load profile", throwable)
                    _profileState.value = UserProfileState.Error
                }
        }
        viewModelScope.launch {
            repository.getTotalPositionsValue(userAddress)
                .onSuccess { (_, value) ->
                    _totalPositionsValue.value = value
                }
                .onFailure { throwable ->
                    Log.e(TAG, "Failed to load positions value", throwable)
                    _totalPositionsValue.value = null
                }
        }
        viewModelScope.launch {
            repository.getUserTraded(userAddress)
                .onSuccess { result ->
                    _userTraded.value = result?.traded
                }
                .onFailure { throwable ->
                    Log.e(TAG, "Failed to load profile statistics", throwable)
                    _userTraded.value = null
                }
        }
    }

    fun retryLoadProfile() {
        loadUserProfile()
    }
}
