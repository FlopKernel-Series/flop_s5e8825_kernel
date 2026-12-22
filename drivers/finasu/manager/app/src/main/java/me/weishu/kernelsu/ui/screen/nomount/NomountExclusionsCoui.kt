package me.weishu.kernelsu.ui.screen.nomount

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itos.coui.checkbox.Checkbox as CouiCheckbox
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.theme.CouiTheme
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerMoreIcon
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarMenu
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.SegmentedItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.viewmodel.AppSortConfig
import me.weishu.kernelsu.ui.viewmodel.AppSortType
import me.weishu.kernelsu.ui.viewmodel.ExclusionApp
import me.weishu.kernelsu.ui.viewmodel.NomountUiState
import me.weishu.kernelsu.ui.viewmodel.NomountViewModel

private enum class ExclusionMenuEntry {
    SHOW_SYSTEM_APPS,
    SELECTED_ONLY,
    SELECT_ALL,
    INVERT,
    CLEAR_SELECTION,
    REFRESH,
    IMPORT_PROFILES,
}

@Composable
internal fun NomountExclusionsCoui(
    state: NomountUiState,
    viewModel: NomountViewModel,
) {
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val profilesTitle = stringResource(R.string.nomount_follow_profiles)
    val profilesSummary = stringResource(R.string.nomount_follow_profiles_summary)

    var query by rememberSaveable { mutableStateOf("") }
    var sortValue by rememberSaveable { mutableStateOf(0) }
    var selectedOnly by rememberSaveable { mutableStateOf(false) }
    var importingProfiles by remember { mutableStateOf(false) }
    var showProfilesConfirm by remember { mutableStateOf(false) }
    val savedSelection = remember(state.status?.uids) { state.status?.uids.orEmpty().toSet() }
    var draft by rememberSaveable { mutableStateOf<IntArray?>(null) }
    val selected = remember(draft, savedSelection) { draft?.toSet() ?: savedSelection }
    val canEdit = !state.isLoading && !state.readError && state.status != null &&
        !state.isWriting && !importingProfiles
    val sort = AppSortConfig.fromInt(sortValue)

    LaunchedEffect(Unit) { viewModel.loadApps() }
    LaunchedEffect(state.exclusionsSaved) {
        if (state.exclusionsSaved) {
            if (!state.readError) draft = null
            viewModel.consumeExclusionsSaved()
        }
    }
    BackHandler(enabled = state.isWriting || state.exclusionsSaved) {}

    val sortedApps = remember(state.apps, sort, savedSelection) {
        sortExclusionApps(state.apps, sort, savedSelection)
    }
    val visibleApps = remember(sortedApps, state.showSystemApps, selectedOnly, selected, query) {
        filterExclusionApps(sortedApps, query, state.showSystemApps, selectedOnly, selected)
    }
    val visibleUids = remember(visibleApps) { visibleApps.mapTo(mutableSetOf()) { it.uid } }
    val toggleApp: (Int, Boolean) -> Unit = { uid, checked ->
        val current = draft?.toSet() ?: savedSelection
        draft = (if (checked) current + uid else current - uid).toIntArray()
    }
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)
    LaunchedEffect(query, sortValue, selectedOnly, state.showSystemApps) {
        if (listState.firstVisibleItemIndex != 0) listState.scrollToItem(0)
    }
    val showSave = canEdit && selected != savedSelection

    if (showProfilesConfirm) {
        CouiDialog(
            visible = true,
            onDismissRequest = { showProfilesConfirm = false },
            title = profilesTitle,
            message = profilesSummary,
            confirmAction = CouiDialogAction(
                text = stringResource(R.string.confirm),
                onClick = {
                    showProfilesConfirm = false
                    scope.launch {
                        importingProfiles = true
                        try {
                            val uids = viewModel.profileExcludedUids(state.showSystemApps)
                            draft = ((draft?.toSet() ?: savedSelection) + uids).toIntArray()
                        } finally {
                            importingProfiles = false
                        }
                    }
                },
            ),
            dismissAction = CouiDialogAction(
                text = stringResource(android.R.string.cancel),
                onClick = { showProfilesConfirm = false },
            ),
            dark = CouiTheme.isDark,
        ) {}
    }

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.nomount_exclusions_title),
                searchText = query,
                onSearchTextChange = { query = it },
                onClearClick = { query = "" },
                searchPlaceholder = stringResource(R.string.nomount_search_apps),
                navigationIcon = {
                    TopBarBackButton(
                        onClick = {
                            if (!state.isWriting && !state.exclusionsSaved) navigator.pop()
                        },
                    )
                },
                actions = {
                    if (showSave) {
                        ManagerTopBarButton(onClick = { viewModel.saveExclusions(selected.toList()) }) {
                            Icon(Icons.Rounded.Done, stringResource(R.string.nomount_save))
                        }
                    }
                    ExclusionSortMenu(
                        sort = sort,
                        onSelect = { sortValue = it.toInt() },
                    )
                    ExclusionOverflowMenu(
                        state = state,
                        selectedOnly = selectedOnly,
                        onToggleSelectedOnly = { selectedOnly = it },
                        onToggleSystemApps = viewModel::setShowSystemApps,
                        canEdit = canEdit,
                        canSelectAll = visibleUids.any { it !in selected },
                        canInvert = visibleUids.isNotEmpty(),
                        canClearVisible = visibleUids.any { it in selected },
                        onSelectAll = { draft = (selected + visibleUids).toIntArray() },
                        onInvert = {
                            draft = invertVisibleExclusions(selected, visibleUids).toIntArray()
                        },
                        onClearVisible = { draft = (selected - visibleUids).toIntArray() },
                        onRefresh = viewModel::refreshAll,
                        onImportProfiles = { showProfilesConfirm = true },
                    )
                },
                scrollBehavior = scrollBehavior,
                isContentScrolled = { listState.canScrollBackward },
                defaultContent = { topPadding, bottomPadding, _ ->
                    ExclusionContentCoui(
                        state = state,
                        visibleApps = visibleApps,
                        selected = selected,
                        selectedOnly = selectedOnly,
                        query = query,
                        canEdit = canEdit,
                        listState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + bottomPadding,
                        ),
                        onToggle = toggleApp,
                    )
                },
                searchContent = { topPadding, bottomPadding, _ ->
                    LaunchedEffect(query) { searchListState.scrollToItem(0) }
                    ExclusionContentCoui(
                        state = state,
                        visibleApps = visibleApps,
                        selected = selected,
                        selectedOnly = selectedOnly,
                        query = query,
                        canEdit = canEdit,
                        listState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + bottomPadding,
                        ),
                        onToggle = toggleApp,
                    )
                },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val listTopPadding = innerPadding.calculateTopPadding()
        PullToRefreshBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.withoutTopPadding()),
            isRefreshing = state.appsLoading && state.apps.isNotEmpty(),
            onRefresh = viewModel::refreshAll,
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = listTopPadding),
                    isRefreshing = state.appsLoading && state.apps.isNotEmpty(),
                    state = pullToRefreshState,
                )
            },
        ) {
            ExclusionContentCoui(
                state = state,
                visibleApps = visibleApps,
                selected = selected,
                selectedOnly = selectedOnly,
                query = query,
                canEdit = canEdit,
                listState = listState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = listTopPadding,
                    bottom = 16.dp + bottomInset,
                ),
                onToggle = toggleApp,
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            )
        }
    }
}

@Composable
private fun ExclusionSortMenu(
    sort: AppSortConfig,
    onSelect: (AppSortConfig) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val entries = listOf(
        AppSortType.NAME to R.string.sort_by_name,
        AppSortType.PACKAGE_NAME to R.string.sort_by_package_name,
        AppSortType.INSTALL_TIME to R.string.sort_by_install_time,
        AppSortType.UPDATE_TIME to R.string.sort_by_update_time,
    )

    ManagerTopBarMenu(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        items = entries.map { (type, label) ->
            CouiMenuItem(
                value = sort.withType(type),
                text = stringResource(label),
                selected = sort.sortType == type,
            )
        },
        trailingGroup = listOf(
            CouiMenuItem(
                value = sort.copy(reversed = false),
                text = stringResource(R.string.sort_asc),
                selected = !sort.reversed,
            ),
            CouiMenuItem(
                value = sort.copy(reversed = true),
                text = stringResource(R.string.sort_desc),
                selected = sort.reversed,
            ),
        ),
        onItemClick = { config ->
            onSelect(config)
            expanded = false
        },
    ) {
        Icon(
            painterResource(R.drawable.manager_coui_sort),
            stringResource(R.string.menu_sort),
        )
    }
}

@Composable
private fun ExclusionOverflowMenu(
    state: NomountUiState,
    selectedOnly: Boolean,
    onToggleSelectedOnly: (Boolean) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    canEdit: Boolean,
    canSelectAll: Boolean,
    canInvert: Boolean,
    canClearVisible: Boolean,
    onSelectAll: () -> Unit,
    onInvert: () -> Unit,
    onClearVisible: () -> Unit,
    onRefresh: () -> Unit,
    onImportProfiles: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val items = listOf(
        CouiMenuItem(
            value = ExclusionMenuEntry.SHOW_SYSTEM_APPS,
            text = stringResource(R.string.nomount_show_system_apps),
            checked = state.showSystemApps,
        ),
        CouiMenuItem(
            value = ExclusionMenuEntry.SELECTED_ONLY,
            text = stringResource(R.string.nomount_selected_only),
            checked = selectedOnly,
        ),
        CouiMenuItem(
            value = ExclusionMenuEntry.SELECT_ALL,
            text = stringResource(R.string.nomount_select_all),
            enabled = canEdit && canSelectAll,
            dividerBefore = true,
        ),
        CouiMenuItem(
            value = ExclusionMenuEntry.INVERT,
            text = stringResource(R.string.nomount_invert_selection),
            enabled = canEdit && canInvert,
        ),
        CouiMenuItem(
            value = ExclusionMenuEntry.CLEAR_SELECTION,
            text = stringResource(R.string.nomount_clear_selection),
            enabled = canEdit && canClearVisible,
        ),
        CouiMenuItem(
            value = ExclusionMenuEntry.REFRESH,
            text = stringResource(R.string.nomount_refresh),
            enabled = !state.appsLoading && !state.isLoading,
            dividerBefore = true,
        ),
        CouiMenuItem(
            value = ExclusionMenuEntry.IMPORT_PROFILES,
            text = stringResource(R.string.nomount_follow_profiles),
            enabled = canEdit && !state.appsLoading,
        ),
    )

    ManagerTopBarMenu(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        items = items,
        onItemClick = { entry ->
            expanded = false
            when (entry) {
                ExclusionMenuEntry.SHOW_SYSTEM_APPS -> onToggleSystemApps(!state.showSystemApps)
                ExclusionMenuEntry.SELECTED_ONLY -> onToggleSelectedOnly(!selectedOnly)
                ExclusionMenuEntry.SELECT_ALL -> onSelectAll()
                ExclusionMenuEntry.INVERT -> onInvert()
                ExclusionMenuEntry.CLEAR_SELECTION -> onClearVisible()
                ExclusionMenuEntry.REFRESH -> onRefresh()
                ExclusionMenuEntry.IMPORT_PROFILES -> onImportProfiles()
            }
        },
    ) {
        ManagerMoreIcon(contentDescription = stringResource(R.string.settings))
    }
}

@Composable
private fun ExclusionContentCoui(
    state: NomountUiState,
    visibleApps: List<ExclusionApp>,
    selected: Set<Int>,
    selectedOnly: Boolean,
    query: String,
    canEdit: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onToggle: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summaryColor = CouiTheme.colorScheme.onSurfaceVariant
    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.readError -> Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.nomount_read_error),
                    color = summaryColor,
                    textAlign = TextAlign.Center,
                )
            }

            state.isLoading || (state.appsLoading && state.apps.isEmpty()) -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            visibleApps.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        when {
                            selectedOnly && selected.isEmpty() -> R.string.nomount_no_selected_apps
                            query.isNotBlank() || selectedOnly -> R.string.nomount_no_matching_apps
                            else -> R.string.nomount_no_apps
                        },
                    ),
                    color = summaryColor,
                    textAlign = TextAlign.Center,
                )
            }

            else -> LazyColumn(
                state = listState,
                overscrollEffect = rememberManagerOverscrollEffect(),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = contentPadding,
            ) {
                itemsIndexed(visibleApps, key = { _, app -> app.uid }) { index, app ->
                    SegmentedItem(index = index, count = visibleApps.size) {
                        SegmentedListItem(
                            checked = app.uid in selected,
                            onCheckedChange = { onToggle(app.uid, it) },
                            enabled = canEdit,
                            headlineContent = {
                                Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                Text(
                                    if (app.appCount > 1) {
                                        stringResource(
                                            R.string.nomount_app_uid_grouped,
                                            app.packageName,
                                            app.uid,
                                            app.appCount,
                                        )
                                    } else {
                                        stringResource(R.string.nomount_app_uid, app.packageName, app.uid)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingContent = {
                                app.packageInfo?.let {
                                    AppIconImage(
                                        packageInfo = it,
                                        label = app.label,
                                        modifier = Modifier.size(40.dp),
                                    )
                                }
                            },
                            trailingContent = {
                                CouiCheckbox(
                                    checked = app.uid in selected,
                                    enabled = canEdit,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
