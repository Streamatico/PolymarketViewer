package com.streamatico.polymarketviewer.ui.user_profile

import android.content.Intent
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.streamatico.polymarketviewer.R
import com.streamatico.polymarketviewer.data.model.data_api.DataApiPage
import com.streamatico.polymarketviewer.data.model.data_api.DataApiPagination
import com.streamatico.polymarketviewer.data.model.data_api.UserActivityDto
import com.streamatico.polymarketviewer.data.model.data_api.UserClosedPositionDto
import com.streamatico.polymarketviewer.data.model.data_api.UserPositionDto
import com.streamatico.polymarketviewer.data.model.gamma_api.UserProfileDto
import com.streamatico.polymarketviewer.data.model.gamma_api.getDisplayName
import com.streamatico.polymarketviewer.ui.shared.PaginatedDataLoader
import com.streamatico.polymarketviewer.ui.shared.PaginatedList
import com.streamatico.polymarketviewer.ui.shared.UiError
import com.streamatico.polymarketviewer.ui.shared.UiFormatter
import com.streamatico.polymarketviewer.ui.shared.components.ErrorBox
import com.streamatico.polymarketviewer.ui.shared.components.MyScaffold
import com.streamatico.polymarketviewer.ui.shared.components.ProfileIcon
import com.streamatico.polymarketviewer.ui.tooling.ProfilePreviewMocks
import com.streamatico.polymarketviewer.ui.user_profile.components.ClosedPositionItem
import com.streamatico.polymarketviewer.ui.user_profile.components.PaginatedListContent
import com.streamatico.polymarketviewer.ui.user_profile.components.PositionItem
import com.streamatico.polymarketviewer.ui.user_profile.components.UserActivityItem

@Composable
fun UserProfileScreen(
    viewModel: UserProfileViewModel,
    onEventClick: (eventSlug: String) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val totalPositionsValue by viewModel.totalPositionsValue.collectAsStateWithLifecycle()
    val userTraded by viewModel.userTraded.collectAsStateWithLifecycle()

    UserProfileScaffold(
        profileState = profileState,
        totalPositionsValue = totalPositionsValue,
        userTraded = userTraded,
        onNavigateBack = onNavigateBack,
        onRetryLoadProfile = viewModel::retryLoadProfile,
        onEventClick = onEventClick,

        activePositions = viewModel.activePositions,
        closedPositions = viewModel.closedPositions,
        activities = viewModel.activities
    )
}


@Composable
private fun UserProfileScaffold(
    profileState: UserProfileState,
    totalPositionsValue: Double?,
    userTraded: Int?,
    onNavigateBack: () -> Unit,
    onRetryLoadProfile: () -> Unit,
    onEventClick: (eventSlug: String) -> Unit,

    activePositions: PaginatedList<UserPositionDto>,
    closedPositions: PaginatedList<UserClosedPositionDto>,
    activities: PaginatedList<UserActivityDto>,
) {
    val successState = profileState as? UserProfileState.Success
    val userProfile = successState?.userProfile

    MyScaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.user_profile_title),
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    if (userProfile != null) {
                        UserProfileMoreActions(profileWallet = userProfile.proxyWallet)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            when (profileState) {
                is UserProfileState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UserProfileState.Success -> {
                    UserProfileContent(
                        userProfile = profileState.userProfile,
                        portfolioValue = totalPositionsValue,
                        userTraded = userTraded,
                        activePositions = activePositions,
                        closedPositions = closedPositions,
                        activities = activities,
                        onEventClick = onEventClick,
                    )
                }
                UserProfileState.Error -> {
                    ErrorBox(
                        error = UiError(title = stringResource(R.string.profile_load_error)),
                        onRetry = onRetryLoadProfile,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }
}

@Composable
private fun UserProfileContent(
    userProfile: UserProfileDto,
    portfolioValue: Double?,
    userTraded: Int?,
    activePositions: PaginatedList<UserPositionDto>,
    closedPositions: PaginatedList<UserClosedPositionDto>,
    activities: PaginatedList<UserActivityDto>,
    onEventClick: (eventSlug: String) -> Unit,
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.user_profile_tab_positions),
        stringResource(R.string.user_profile_tab_activity)
    )

    // Lazy loading effect based on selected tab
    LaunchedEffect(selectedTabIndex) {
        when (selectedTabIndex) {
            0 -> activePositions.loadIfNeeded() // Load active positions by default when entering tab
            1 -> activities.loadIfNeeded()        // Load activity when entering tab
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        UserProfileHeader(
            userProfile = userProfile,
            portfolioValue = portfolioValue,
            userTraded = userTraded,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            // Tabs
            SecondaryTabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = { Text(title) }
                    )
                }
            }

            // Content
            when (selectedTabIndex) {
                0 -> PositionsTab(
                    activePositions = activePositions,
                    closedPositions = closedPositions,
                    onEventClick = onEventClick
                )

                1 -> ActivityTab(
                    activityList = activities,
                    onEventClick = { eventSlug -> onEventClick(eventSlug) }
                )
            }
        }
    }
}

@Composable
private fun UserProfileHeader(
    userProfile: UserProfileDto,
    portfolioValue: Double?,
    userTraded: Int?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Avatar and Name Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProfileIcon(
                userAddress = userProfile.proxyWallet,
                iconUrl = userProfile.profileImage,
                contentDescription = stringResource(
                    R.string.user_profile_avatar_content_description,
                    userProfile.getDisplayName()
                ),
                avatarSize = 80.dp,
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val displayName = userProfile.getDisplayName()
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!userProfile.pseudonym.isNullOrEmpty() && userProfile.pseudonym != displayName) {
                    Text(
                        text = "@${userProfile.pseudonym}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if(userProfile.createdAt != null) {
                    Text(
                        text = stringResource(
                            R.string.user_profile_joined_format,
                            UiFormatter.formatDateOnly(userProfile.createdAt)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Stats Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatItem(
                label = stringResource(R.string.user_profile_positions_value),
                value = portfolioValue.let {
                    if(it != null) UiFormatter.formatCurrency(it)
                    else "—"
                }
            )
            StatItem(label = stringResource(R.string.user_profile_markets_traded), value = userTraded?.toString() ?: "—")
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun PositionsTab(
    activePositions: PaginatedList<UserPositionDto>,
    closedPositions: PaginatedList<UserClosedPositionDto>,
    onEventClick: (eventSlug: String) -> Unit,
) {
    var showActive by rememberSaveable { mutableStateOf(true) }

    // Load closed positions when switched to closed tab
    LaunchedEffect(showActive) {
        if (!showActive) {
            closedPositions.loadIfNeeded()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            FilterChip(selected = showActive, onClick = { showActive = true }, label = stringResource(R.string.user_profile_filter_active))
            Spacer(modifier = Modifier.width(8.dp))
            FilterChip(selected = !showActive, onClick = { showActive = false }, label = stringResource(R.string.user_profile_filter_closed))
        }

        if (showActive) {
            PaginatedListContent(
                paginatedList = activePositions,
                errorMessage = stringResource(R.string.profile_active_positions_error),
            ) { position ->
                PositionItem(
                    position = position,
                    onClick = { onEventClick(position.eventSlug) }
                )
            }
        } else {
            PaginatedListContent(
                paginatedList = closedPositions,
                errorMessage = stringResource(R.string.profile_closed_positions_error),
            ) { position ->
                ClosedPositionItem(
                    position = position,
                    onClick = { onEventClick(position.eventSlug) }
                )
            }
        }
    }
}

@Composable
private fun FilterChip(selected: Boolean, onClick: () -> Unit, label: String) {
    androidx.compose.material3.FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon =
            if (selected) {
                {
                    Icon(
                        imageVector = Icons.Filled.Done,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                }
            } else {
                null
            }
    )
}

@Composable
private fun ActivityTab(
    activityList: PaginatedList<UserActivityDto>,
    onEventClick: (eventSlug: String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        PaginatedListContent(
            paginatedList = activityList,
            errorMessage = stringResource(R.string.profile_activity_error),
        ) { item ->
            UserActivityItem(
                userActivity = item,
                onClick = if(item.eventSlug.isNotBlank()) {
                    { onEventClick(item.eventSlug) }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun UserProfileMoreActions(profileWallet: String) {
    var showMenu by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    IconButton(onClick = { showMenu = true }) {
        Icon(
            imageVector = Icons.Default.MoreVert,
            contentDescription = stringResource(id = R.string.more_options_tooltip)
        )
    }

    DropdownMenu(
        expanded = showMenu,
        onDismissRequest = { showMenu = false }
    ) {
        DropdownMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null
                )
            },
            text = { Text(stringResource(id = R.string.open_in_browser)) },
            onClick = {
                showMenu = false
                val profileUrl = "https://polymarket.com/profile/$profileWallet"
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, profileUrl.toUri()))
                }.onFailure { throwable ->
                    Log.e("UserProfileMoreActions", "Failed to open URL: $profileUrl", throwable)
                }
            }
        )
    }
}


// === Previews ===

@Preview
@Composable
fun UserProfileScreenPreview() {
    val coroutineScope = rememberCoroutineScope()
    fun <T> previewList(items: List<T>): PaginatedList<T> = PaginatedList(
        PaginatedDataLoader(coroutineScope, { Result.success(DataApiPage(items, DataApiPagination())) }),
    )

    UserProfileScaffold(
        profileState = UserProfileState.Success(ProfilePreviewMocks.profileSample),
        totalPositionsValue = 10000.0,
        userTraded = 5,
        onNavigateBack = {},
        onRetryLoadProfile = {},
        onEventClick = {},
        activePositions = previewList(ProfilePreviewMocks.positionsSample),
        closedPositions = previewList(emptyList()),
        activities = previewList(emptyList()),
    )
}
