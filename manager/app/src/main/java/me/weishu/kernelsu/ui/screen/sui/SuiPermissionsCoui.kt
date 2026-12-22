package me.weishu.kernelsu.ui.screen.sui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.dialog.CouiSingleChoiceItem
import com.itos.coui.dialog.SingleChoiceDialog
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.SuiApp
import me.weishu.kernelsu.data.model.SuiMode
import me.weishu.kernelsu.data.sui.SuiAdbRootMode
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerMoreIcon
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarMenu
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton as CouiTopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.viewmodel.SuiPermissionsUiState

private enum class SuiMenuEntry { ONLY_SHIZUKU, LEGACY_COMPAT, KSU_NO_ESCAPE, DEFAULT_PERMISSION, ADB_ROOT }

@Composable
fun SuiPermissionsCoui(
    uiState: SuiPermissionsUiState,
    actions: SuiPermissionsActions,
    notificationsEnabled: Boolean,
) {
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)
    var showDefaultDialog by remember { mutableStateOf(false) }
    var showAdbRootDialog by remember { mutableStateOf(false) }

    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusMessage = when {
        uiState.error != null -> suiErrorText(uiState.error)
        uiState.loading -> stringResource(R.string.sui_permissions_loading)
        uiState.visible.isEmpty() && uiState.search.isBlank() ->
            stringResource(R.string.sui_permissions_empty)

        else -> null
    }

    DefaultModeDialogCoui(
        visible = showDefaultDialog,
        current = uiState.defaultMode,
        onConfirm = {
            actions.onSetDefaultMode(it)
            showDefaultDialog = false
        },
        onDismiss = { showDefaultDialog = false },
    )
    AdbRootDialogCoui(
        visible = showAdbRootDialog,
        current = uiState.adbRootMode,
        onConfirm = {
            actions.onSetAdbRootMode(it)
            showAdbRootDialog = false
        },
        onDismiss = { showAdbRootDialog = false },
    )

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.sui_api_title),
                searchText = uiState.search,
                onSearchTextChange = actions.onSearchTextChange,
                onClearClick = actions.onClearSearch,
                searchPlaceholder = stringResource(R.string.sui_permissions_search),
                navigationIcon = { CouiTopBarBackButton(onClick = actions.onBack) },
                actions = {
                    SuiOverflowMenu(
                        uiState = uiState,
                        onToggleOnlyShizuku = actions.onToggleShowOnlyShizukuApps,
                        onToggleLegacyCompat = actions.onToggleLegacyBinderCompat,
                        onToggleKsuNoEscape = actions.onToggleKsuNoEscape,
                        onOpenDefault = { showDefaultDialog = true },
                        onOpenAdbRoot = { showAdbRootDialog = true },
                    )
                },
                scrollBehavior = scrollBehavior,
                isContentScrolled = { listState.canScrollBackward },
                defaultContent = { topPadding, bottomPadding, closeSearch ->
                    SuiAppList(
                        apps = uiState.visible,
                        busy = uiState.busy,
                        listState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + bottomPadding,
                        ),
                        onOpenApp = { app ->
                            closeSearch()
                            actions.onOpenApp(app)
                        },
                    )
                },
                searchContent = { topPadding, bottomPadding, closeSearch ->
                    LaunchedEffect(uiState.search) {
                        searchListState.scrollToItem(0)
                    }
                    SuiAppList(
                        apps = uiState.searchResults,
                        busy = uiState.busy,
                        listState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + bottomPadding,
                        ),
                        onOpenApp = { app ->
                            closeSearch()
                            actions.onOpenApp(app)
                        },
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
            isRefreshing = uiState.refreshing,
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                actions.onRefresh()
            },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = listTopPadding),
                    isRefreshing = uiState.refreshing,
                    state = pullToRefreshState,
                )
            },
        ) {
            LazyColumn(
                state = listState,
                overscrollEffect = rememberManagerOverscrollEffect(),
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = listTopPadding,
                    bottom = 16.dp + bottomPadding,
                ),
            ) {
                item(key = "summary") {
                    SegmentedColumn(modifier = Modifier.padding(bottom = 13.dp)) {
                        item {
                            SegmentedListItem(
                                onClick = { showDefaultDialog = true },
                                leadingContent = { Icon(Icons.Filled.AdminPanelSettings, null) },
                                headlineContent = { Text(stringResource(R.string.sui_default_mode)) },
                                supportingContent = {
                                    Text(stringResource(R.string.sui_default_mode_summary))
                                },
                                trailingContent = {
                                    SuiModeTagCoui(
                                        mode = uiState.defaultMode,
                                        labelRes = uiState.defaultMode.defaultLabelRes,
                                    )
                                },
                            )
                        }
                        item {
                            SegmentedListItem(
                                leadingContent = { Icon(Icons.Filled.VisibilityOff, null) },
                                headlineContent = { Text(stringResource(R.string.sui_hidden_count)) },
                                supportingContent = {
                                    Text(
                                        uiState.hiddenCount?.toString()
                                            ?: stringResource(R.string.sui_management_unavailable),
                                    )
                                },
                            )
                        }
                        item(visible = !notificationsEnabled) {
                            SegmentedListItem(
                                onClick = actions.onEnableNotifications,
                                leadingContent = { Icon(Icons.Filled.NotificationsOff, null) },
                                headlineContent = { Text(stringResource(R.string.sui_notifications_off)) },
                                supportingContent = {
                                    Text(stringResource(R.string.sui_notifications_off_summary))
                                },
                            )
                        }
                    }
                }

                if (statusMessage != null) {
                    item(key = "message") {
                        SegmentedColumn(modifier = Modifier.padding(bottom = 13.dp)) {
                            item {
                                SegmentedListItem(
                                    leadingContent = { Icon(Icons.Filled.Warning, null) },
                                    headlineContent = {
                                        Text(statusMessage, overflow = TextOverflow.Ellipsis)
                                    },
                                )
                            }
                        }
                    }
                }

                itemsIndexed(uiState.visible, key = { _, app -> app.uid }) { index, app ->
                    SegmentedItem(index = index, count = uiState.visible.size) {
                        Column {
                            if (index > 0) {
                                CouiDivider(startIndent = CouiPageDefaults.rowPadding)
                            }
                            SuiAppItemCoui(
                                app = app,
                                enabled = !uiState.busy,
                                onClick = { actions.onOpenApp(app) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuiAppList(
    apps: List<SuiApp>,
    busy: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onOpenApp: (SuiApp) -> Unit,
) {
    LazyColumn(
        state = listState,
        overscrollEffect = rememberManagerOverscrollEffect(),
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        contentPadding = contentPadding,
    ) {
        itemsIndexed(apps, key = { _, app -> app.uid }) { index, app ->
            SegmentedItem(index = index, count = apps.size) {
                Column {
                    if (index > 0) {
                        CouiDivider(startIndent = CouiPageDefaults.rowPadding)
                    }
                    SuiAppItemCoui(
                        app = app,
                        enabled = !busy,
                        onClick = { onOpenApp(app) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SuiOverflowMenu(
    uiState: SuiPermissionsUiState,
    onToggleOnlyShizuku: () -> Unit,
    onToggleLegacyCompat: () -> Unit,
    onToggleKsuNoEscape: () -> Unit,
    onOpenDefault: () -> Unit,
    onOpenAdbRoot: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }

    ManagerTopBarMenu(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        items = listOf(
            CouiMenuItem(
                value = SuiMenuEntry.ONLY_SHIZUKU,
                text = stringResource(R.string.sui_filter_shizuku_apps),
                checked = uiState.showOnlyShizukuApps,
            ),
            CouiMenuItem(
                value = SuiMenuEntry.LEGACY_COMPAT,
                text = stringResource(R.string.sui_legacy_compat),
                checked = uiState.legacyBinderCompat,
            ),
            CouiMenuItem(
                value = SuiMenuEntry.KSU_NO_ESCAPE,
                text = stringResource(R.string.sui_ksu_no_escape),
                checked = uiState.ksuNoEscape,
            ),
        ),
        trailingGroup = listOf(
            CouiMenuItem(
                value = SuiMenuEntry.DEFAULT_PERMISSION,
                text = stringResource(R.string.sui_batch_unconfigured),
            ),
            CouiMenuItem(
                value = SuiMenuEntry.ADB_ROOT,
                text = stringResource(R.string.sui_adb_root),
            ),
        ),
        onItemClick = { entry ->
            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
            expanded = false
            when (entry) {
                SuiMenuEntry.ONLY_SHIZUKU -> onToggleOnlyShizuku()
                SuiMenuEntry.LEGACY_COMPAT -> onToggleLegacyCompat()
                SuiMenuEntry.KSU_NO_ESCAPE -> onToggleKsuNoEscape()
                SuiMenuEntry.DEFAULT_PERMISSION -> onOpenDefault()
                SuiMenuEntry.ADB_ROOT -> onOpenAdbRoot()
            }
        },
    ) {
        ManagerMoreIcon(contentDescription = stringResource(R.string.sui_permissions_filter))
    }
}

@Composable
private fun DefaultModeDialogCoui(
    visible: Boolean,
    current: SuiMode,
    onConfirm: (SuiMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val labels = SuiMode.entries.associateWith { stringResource(it.defaultLabelRes) }

    SingleChoiceDialog(
        visible = visible,
        title = stringResource(R.string.sui_batch_unconfigured),
        items = SuiMode.entries.map { CouiSingleChoiceItem(it, labels.getValue(it)) },
        selectedValue = current,
        onItemSelected = onConfirm,
        onDismissRequest = onDismiss,
        dark = CouiTheme.isDark,
    )
}

@Composable
private fun AdbRootDialogCoui(
    visible: Boolean,
    current: SuiAdbRootMode,
    onConfirm: (SuiAdbRootMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val labels = mapOf(
        SuiAdbRootMode.OFF to stringResource(R.string.sui_adb_root_off),
        SuiAdbRootMode.ONCE to stringResource(R.string.sui_adb_root_once),
        SuiAdbRootMode.ALWAYS to stringResource(R.string.sui_adb_root_always),
    )

    SingleChoiceDialog(
        visible = visible,
        title = stringResource(R.string.sui_adb_root),
        items = SuiAdbRootMode.entries.map { CouiSingleChoiceItem(it, labels.getValue(it)) },
        selectedValue = current,
        onItemSelected = onConfirm,
        onDismissRequest = onDismiss,
        dark = CouiTheme.isDark,
    )
}

@Composable
private fun SuiAppItemCoui(
    app: SuiApp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val applicationInfo = app.applicationInfo
    SegmentedListItem(
        enabled = enabled,
        onClick = onClick,
        leadingContent = applicationInfo?.let {
            {
                AppIconImage(
                    modifier = Modifier.size(40.dp),
                    applicationInfo = it,
                    label = app.label,
                )
            }
        },
        headlineContent = {
            Text(app.label, overflow = TextOverflow.Ellipsis, maxLines = 1)
        },
        supportingContent = {
            Text(app.packageName, overflow = TextOverflow.Ellipsis, maxLines = 1)
        },
        trailingContent = { SuiModeTagCoui(app.suiMode, app.suiMode.labelRes) },
    )
}

@Composable
private fun SuiModeTagCoui(mode: SuiMode, @StringRes labelRes: Int) {
    val scheme = CouiTheme.colorScheme
    val material = MaterialTheme.colorScheme
    val (background, content) = when (mode) {
        SuiMode.ROOT -> scheme.accent to scheme.onAccent
        SuiMode.SHELL -> scheme.accent.copy(alpha = 0.16f) to scheme.accent
        SuiMode.DENY -> material.errorContainer to material.onErrorContainer
        SuiMode.HIDDEN -> material.secondaryContainer to material.onSecondaryContainer
        SuiMode.DEFAULT -> scheme.onSurfaceVariant.copy(alpha = 0.14f) to scheme.onSurfaceVariant
    }

    Text(
        text = stringResource(labelRes),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        color = content,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        maxLines = 1,
    )
}
