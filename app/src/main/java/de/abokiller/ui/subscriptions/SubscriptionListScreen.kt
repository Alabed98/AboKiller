package de.abokiller.ui.subscriptions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.abokiller.R
import de.abokiller.ui.components.EmptyStateView
import de.abokiller.ui.components.SubscriptionListItem
import de.abokiller.ui.navigation.SubscriptionTab
import de.abokiller.ui.theme.AboKillerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionListScreen(
    initialTab: SubscriptionTab,
    onOpenSubscription: (Long) -> Unit,
    onAddSubscription: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubscriptionListViewModel = hiltViewModel(),
) {
    LaunchedEffect(initialTab) {
        viewModel.selectTab(initialTab)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = AboKillerTheme.spacing
    val horizontalPadding = if (LocalConfiguration.current.screenWidthDp >= 600) {
        spacing.screenHorizontalExpanded
    } else {
        spacing.screenHorizontalCompact
    }

    var showSortMenu by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.nav_subscriptions)) },
                actions = {
                    Box {
                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.sizeIn(
                                minWidth = spacing.minTouchTarget,
                                minHeight = spacing.minTouchTarget,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = stringResource(R.string.action_sort),
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            SortMenuOption(
                                label = stringResource(R.string.list_sort_deadline),
                                selected = uiState.sortOrder == SubscriptionSortOrder.DEADLINE,
                                onClick = {
                                    viewModel.selectSortOrder(SubscriptionSortOrder.DEADLINE)
                                    showSortMenu = false
                                },
                            )
                            SortMenuOption(
                                label = stringResource(R.string.list_sort_cost),
                                selected = uiState.sortOrder == SubscriptionSortOrder.COST_DESC,
                                onClick = {
                                    viewModel.selectSortOrder(SubscriptionSortOrder.COST_DESC)
                                    showSortMenu = false
                                },
                            )
                            SortMenuOption(
                                label = stringResource(R.string.list_sort_name),
                                selected = uiState.sortOrder == SubscriptionSortOrder.NAME_ASC,
                                onClick = {
                                    viewModel.selectSortOrder(SubscriptionSortOrder.NAME_ASC)
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // 3 Status-Filter-Chips: Aktiv, Pausiert, Archiv
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = horizontalPadding, vertical = spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                FilterChip(
                    selected = uiState.selectedTab == SubscriptionTab.ACTIVE,
                    onClick = { viewModel.selectTab(SubscriptionTab.ACTIVE) },
                    label = {
                        Text(text = stringResource(R.string.list_filter_active, uiState.activeCount))
                    },
                )
                FilterChip(
                    selected = uiState.selectedTab == SubscriptionTab.PAUSED,
                    onClick = { viewModel.selectTab(SubscriptionTab.PAUSED) },
                    label = {
                        Text(text = stringResource(R.string.list_filter_paused, uiState.pausedCount))
                    },
                )
                FilterChip(
                    selected = uiState.selectedTab == SubscriptionTab.ARCHIVE,
                    onClick = { viewModel.selectTab(SubscriptionTab.ARCHIVE) },
                    label = {
                        Text(text = stringResource(R.string.list_filter_archive, uiState.archiveCount))
                    },
                )
            }

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.items.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (uiState.selectedTab) {
                            SubscriptionTab.ACTIVE -> EmptyStateView(
                                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                                title = stringResource(R.string.list_empty_active_title),
                                description = stringResource(R.string.list_empty_active_body),
                                primaryActionLabel = stringResource(R.string.action_add_subscription),
                                onPrimaryAction = onAddSubscription,
                            )

                            SubscriptionTab.PAUSED -> EmptyStateView(
                                icon = Icons.Outlined.PauseCircleOutline,
                                title = stringResource(R.string.list_empty_paused_title),
                                description = stringResource(R.string.list_empty_paused_body),
                            )

                            SubscriptionTab.ARCHIVE -> EmptyStateView(
                                icon = Icons.Outlined.Archive,
                                title = stringResource(R.string.list_empty_archive_title),
                                description = stringResource(R.string.list_empty_archive_body),
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = spacing.xs,
                            bottom = spacing.fabListClearance,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacing.listItemGap),
                    ) {
                        items(
                            items = uiState.items,
                            key = { it.subscription.id },
                        ) { row ->
                            SubscriptionListItem(
                                subscription = row.subscription,
                                deadlineState = row.deadlineState,
                                normalizedCost = row.normalizedCost,
                                onClick = { onOpenSubscription(row.subscription.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortMenuOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = label) },
        modifier = Modifier.semantics { this.selected = selected },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                )
            }
        } else {
            null
        },
        onClick = onClick,
    )
}
