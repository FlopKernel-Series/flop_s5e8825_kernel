package me.weishu.kernelsu.ui.screen.kernelmodule

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.KernelModule
import me.weishu.kernelsu.data.model.KernelModuleLastResult
import me.weishu.kernelsu.data.model.LoadState
import me.weishu.kernelsu.modulebanner.LkmBannerSlot
import me.weishu.kernelsu.modulebanner.ModuleCardConfig
import me.weishu.kernelsu.ui.component.coui.CouiCardFrame
import me.weishu.kernelsu.ui.component.coui.CouiLinearProgressIndicator
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerEmptyState
import me.weishu.kernelsu.ui.component.coui.ManagerFloatingActionButton
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.component.module.ModuleButtonConfig
import me.weishu.kernelsu.ui.screen.module.CouiModuleActionButton
import me.weishu.kernelsu.ui.screen.module.ModuleButtonStyle
import me.weishu.kernelsu.ui.screen.module.ModuleTagCoui
import me.weishu.kernelsu.ui.screen.module.rememberModuleCardVisual
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.ui.theme.LocalModuleDescriptionMaxLines

@Composable
fun KernelModuleScreenCoui(
    state: KernelModuleUiState,
    actions: KernelModuleActions,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onLongPress: (KernelModule) -> Unit,
) {
    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)
    val pullState = rememberPullToRefreshState()
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val threshold = with(LocalDensity.current) { 100.dp.toPx() }
    val fabExpanded by remember {
        var lastIndex = 0
        var lastOffset = 0
        var scrollDelta = 0f
        var expanded = true
        derivedStateOf {
            val currentIndex = listState.firstVisibleItemIndex
            val currentOffset = listState.firstVisibleItemScrollOffset
            val delta = if (currentIndex == lastIndex) {
                (currentOffset - lastOffset).toFloat()
            } else if (currentIndex > lastIndex) {
                100f
            } else {
                -100f
            }
            scrollDelta = (scrollDelta + delta).coerceIn(-threshold, threshold)
            lastIndex = currentIndex
            lastOffset = currentOffset
            if (currentIndex == 0) {
                expanded = true
                scrollDelta = 0f
            } else if (expanded && scrollDelta >= threshold) {
                expanded = false
                scrollDelta = 0f
            } else if (!expanded && scrollDelta <= -threshold) {
                expanded = true
                scrollDelta = 0f
            }
            expanded
        }
    }
    val importLabel = stringResource(
        if (state.isInstalling) R.string.kernel_modules_installing else R.string.kernel_modules_import
    )

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.kernel_modules),
                searchText = state.searchText,
                onSearchTextChange = actions.onSearchTextChange,
                onClearClick = { actions.onSearchTextChange("") },
                searchPlaceholder = stringResource(R.string.kernel_modules_search_hint),
                scrollBehavior = scrollBehavior,
                isContentScrolled = { listState.canScrollBackward },
                navigationIcon = { TopBarBackButton(onClick = onBack) },
                searchContent = { topPadding, bottomPadding, _ ->
                    KernelModuleListCoui(
                        state = state,
                        actions = actions,
                        listState = searchListState,
                        topPadding = topPadding,
                        bottomPadding = bottomPadding,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        onLongPress = onLongPress,
                    )
                },
            )
        },
        floatingActionButton = {
            if (state.rootAvailable) {
                ManagerFloatingActionButton(
                    onClick = onImport,
                    expanded = fabExpanded,
                    icon = { Icon(Icons.Filled.Add, null) },
                    label = importLabel,
                )
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = { SnackBarHost(hostState = snackbar) },
    ) { innerPadding ->
        val listTopPadding = innerPadding.calculateTopPadding()
        PullToRefreshBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.withoutTopPadding()),
            isRefreshing = state.isRefreshing,
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                actions.onRefresh()
            },
            state = pullState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = listTopPadding),
                    isRefreshing = state.isRefreshing,
                    state = pullState,
                )
            },
        ) {
            KernelModuleListCoui(
                state = state,
                actions = actions,
                listState = listState,
                topPadding = listTopPadding + 8.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                onLongPress = onLongPress,
            )
        }
    }

    state.detailModule?.let { module ->
        KernelModuleDetailsSheetCoui(module = module, onDismiss = actions.onDismissDetails)
    }
    state.paramsModule?.let { module ->
        KernelModuleParamsSheetCoui(
            module = module,
            draft = state.paramsDraft,
            pending = module.id in state.pending,
            onDraftChange = actions.onParamsDraftChange,
            onSave = actions.onSaveParams,
            onDismiss = actions.onDismissParams,
        )
    }
    state.logModule?.let { module ->
        KernelModuleLogSheetCoui(
            module = module,
            loading = state.isLoadingLog,
            result = state.logResult,
            onDismiss = actions.onDismissLog,
        )
    }
    state.confirmRemove?.let { module ->
        KernelModuleRemoveDialogCoui(
            module = module,
            onConfirm = actions.onConfirmRemove,
            onDismiss = actions.onDismissRemove,
        )
    }
}

@Composable
private fun KernelModuleListCoui(
    state: KernelModuleUiState,
    actions: KernelModuleActions,
    listState: LazyListState,
    topPadding: Dp,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
    onLongPress: (KernelModule) -> Unit,
) {
    when {
        !state.rootAvailable -> ManagerEmptyState(
            icon = Icons.Outlined.Memory,
            title = stringResource(R.string.kernel_modules_root_required),
            summary = stringResource(R.string.kernel_modules_root_required_summary),
            modifier = modifier.padding(top = topPadding),
        )
        state.loadError != null -> ManagerEmptyState(
            icon = Icons.Outlined.Memory,
            title = stringResource(R.string.kernel_modules_read_error),
            summary = state.loadError,
            modifier = modifier.padding(top = topPadding),
        )
        !state.hasLoaded -> ManagerEmptyState(
            icon = Icons.Outlined.Memory,
            title = stringResource(R.string.kernel_modules_loading),
            summary = null,
            modifier = modifier.padding(top = topPadding),
        )
        state.modules.isEmpty() -> ManagerEmptyState(
            icon = Icons.Outlined.Memory,
            title = stringResource(R.string.kernel_modules_empty),
            summary = stringResource(R.string.kernel_modules_empty_summary),
            modifier = modifier.padding(top = topPadding),
        )
        state.visibleModules.isEmpty() -> ManagerEmptyState(
            icon = Icons.Outlined.Memory,
            title = stringResource(R.string.kernel_modules_no_results),
            summary = null,
            modifier = modifier.padding(top = topPadding),
        )
        else -> {
            val modules = state.visibleModules
            val wide = LocalConfiguration.current.screenWidthDp >= 600
            var expandedModuleId by rememberSaveable { mutableStateOf<String?>(null) }
            val itemCard: @Composable (KernelModule) -> Unit = { module ->
                KernelModuleCardCoui(
                    module = module,
                    state = state,
                    actions = actions,
                    expanded = expandedModuleId == module.id,
                    onExpandToggle = {
                        expandedModuleId = if (expandedModuleId == module.id) null else module.id
                    },
                    onLongPress = onLongPress,
                )
            }

            Column(modifier) {
                if (state.safeMode) {
                    KernelModuleSafeModeCoui(modifier = Modifier.padding(top = topPadding))
                }
                if (wide) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        overscrollEffect = rememberManagerOverscrollEffect(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = if (state.safeMode) 12.dp else topPadding,
                            end = 16.dp,
                            bottom = 16.dp + bottomPadding + 56.dp + 16.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalItemSpacing = 12.dp,
                    ) {
                        items(modules, key = { it.id }, contentType = { "kernel_module" }) { module ->
                            itemCard(module)
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        overscrollEffect = rememberManagerOverscrollEffect(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = if (state.safeMode) 12.dp else topPadding,
                            end = 16.dp,
                            bottom = 16.dp + bottomPadding + 56.dp + 16.dp,
                        ),
                    ) {
                        items(modules, key = { it.id }, contentType = { "kernel_module" }) { module ->
                            itemCard(module)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KernelModuleSafeModeCoui(modifier: Modifier = Modifier) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    Column(modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(
            text = stringResource(R.string.kernel_modules_safe_mode),
            style = FolkType.Summary,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(R.string.kernel_modules_safe_mode_summary),
            style = FolkType.Caption,
            color = colors.summary,
        )
    }
}

@Composable
private fun KernelModuleCardCoui(
    module: KernelModule,
    state: KernelModuleUiState,
    actions: KernelModuleActions,
    expanded: Boolean,
    onExpandToggle: () -> Unit,
    onLongPress: (KernelModule) -> Unit,
) {
    val visual = rememberModuleCardVisual(module.id, LkmBannerSlot)
    val showMoreInfo = ModuleCardConfig.showMoreInfo
    val foldEnabled = ModuleCardConfig.foldSystemModule
    val iconOnly = ModuleButtonStyle.fromKey(ModuleCardConfig.buttonStyle) == ModuleButtonStyle.IconOnly
    val maxLinesLimit = LocalModuleDescriptionMaxLines.current
    val haptics = LocalHapticFeedback.current
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val coui = CouiTheme.colorScheme
    val errorContainer = MaterialTheme.colorScheme.errorContainer
    val onErrorContainer = MaterialTheme.colorScheme.onErrorContainer
    val pending = module.id in state.pending
    val autoloadPending = module.id in state.autoloadPending
    val displayName = visual.customInfo?.name?.takeIf { it.isNotBlank() } ?: module.name
    val displayVersion = visual.customInfo?.version?.takeIf { it.isNotBlank() } ?: module.version
    val displayAuthor = visual.customInfo?.author?.takeIf { it.isNotBlank() } ?: module.author
    val displayDescription = visual.customInfo?.description?.takeIf { it.isNotBlank() } ?: module.description
    val fileSize = if (module.fileSize > 0) {
        Formatter.formatShortFileSize(LocalContext.current, module.fileSize)
    } else {
        ""
    }
    val technicalMetadata = listOf(
        module.architecture.takeIf { it.isNotBlank() }
            ?.let { "${stringResource(R.string.kernel_modules_architecture)}: $it" },
        fileSize.takeIf { it.isNotBlank() }
            ?.let { "${stringResource(R.string.kernel_modules_file_size)}: $it" },
    ).filterNotNull().joinToString(" · ")
    val dependencySummary = module.depends.joinToString(", ")
        .ifBlank { stringResource(R.string.kernel_modules_no_dependencies) }
    val autoloadLabel = stringResource(R.string.kernel_modules_autoload)
    val statusText = if (module.disabled) {
        stringResource(R.string.kernel_modules_disabled)
    } else {
        stateLabel(module)
    }
    val (statusContainer, statusContent) = when {
        module.disabled || module.loaded == LoadState.UNKNOWN -> errorContainer to onErrorContainer
        module.loaded == LoadState.LOADED -> coui.controlAccent to coui.onAccent
        else -> coui.container to coui.onSurface
    }
    var showMoreActions by rememberSaveable(module.id) { mutableStateOf(false) }
    val moreLabel = stringResource(R.string.kernel_modules_more)

    val loadButton = if (module.loaded != LoadState.LOADED) {
        ModuleButtonConfig(
            icon = Icons.Outlined.PlayArrow,
            text = stringResource(R.string.kernel_modules_load),
            contentDescription = stringResource(R.string.kernel_modules_load),
            enabled = module.loadable && !state.safeMode && !pending && !module.disabled,
            onClick = { actions.onLoad(module) },
        )
    } else {
        null
    }
    val moreButton = ModuleButtonConfig(
        icon = Icons.Outlined.MoreHoriz,
        text = moreLabel,
        contentDescription = moreLabel,
        onClick = { showMoreActions = true },
    )

    CouiCardFrame(
        banner = visual.banner,
        bannerCacheKey = "lkm:${module.id}",
        onClick = { if (foldEnabled) onExpandToggle() },
        onLongPress = { onLongPress(module) },
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    FlowRow(
                        modifier = Modifier.padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ModuleTagCoui(module.id, coui.container, coui.onSurface)
                        ModuleTagCoui(statusText, statusContainer, statusContent)
                        if (module.protected) {
                            ModuleTagCoui(stringResource(R.string.kernel_modules_protected), coui.container, coui.onSurface)
                        }
                    }
                    Text(text = displayName, style = FolkType.Title, color = colors.title)
                    if (showMoreInfo) {
                        if (displayVersion.isNotBlank()) {
                            KernelModuleMetaCoui("${stringResource(R.string.module_version)}: $displayVersion")
                        }
                        if (displayAuthor.isNotBlank()) {
                            KernelModuleMetaCoui("${stringResource(R.string.module_author)}: $displayAuthor")
                        }
                        val internalName = module.internalName
                        if (!internalName.isNullOrBlank() && internalName != module.id && internalName != displayName) {
                            KernelModuleMetaCoui("${stringResource(R.string.kernel_modules_internal_name)}: $internalName")
                        }
                        if (technicalMetadata.isNotBlank()) {
                            KernelModuleMetaCoui(technicalMetadata)
                        }
                        if (module.vermagic.isNotBlank()) {
                            KernelModuleMetaCoui(
                                "${stringResource(R.string.kernel_modules_vermagic)}: ${module.vermagic}",
                                maxLines = 1,
                            )
                        }
                        KernelModuleMetaCoui(
                            "${stringResource(R.string.kernel_modules_depends)}: $dependencySummary",
                            maxLines = 2,
                        )
                    }
                }
                CouiSwitch(
                    enabled = !pending && !autoloadPending && !state.safeMode && module.internalName != null &&
                        !module.protected,
                    checked = module.effectiveAutoload,
                    onCheckedChange = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onToggleAutoload(module, it)
                    },
                    modifier = Modifier.semantics { contentDescription = autoloadLabel },
                )
            }

            if (showMoreInfo && displayDescription.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = displayDescription,
                    style = FolkType.Summary,
                    color = colors.summary,
                    maxLines = maxLinesLimit,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (module.error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = module.error,
                    style = FolkType.Caption,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (pending) {
                Spacer(Modifier.height(12.dp))
                CouiLinearProgressIndicator()
            }

            AnimatedVisibility(
                visible = !foldEnabled || expanded,
                enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = if (pending) 12.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    loadButton?.let { CouiModuleActionButton(it, iconOnly) }
                    Spacer(Modifier.weight(1f))
                    Box {
                        CouiModuleActionButton(moreButton, iconOnly)
                        KernelModuleMoreMenuCoui(
                            module = module,
                            state = state,
                            pending = pending,
                            expanded = showMoreActions,
                            onDismiss = { showMoreActions = false },
                            actions = actions,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KernelModuleMetaCoui(text: String, maxLines: Int = Int.MAX_VALUE) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    Spacer(Modifier.height(2.dp))
    Text(
        text = text,
        style = FolkType.Caption,
        color = colors.summary,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

private enum class KernelModuleMenuEntry(val icon: ImageVector) {
    Params(Icons.Outlined.Tune),
    Log(Icons.Outlined.Description),
    Details(Icons.Outlined.Info),
    ToggleBlock(Icons.Outlined.PauseCircle),
    Remove(Icons.Outlined.Delete),
    ;

    fun enabledFor(module: KernelModule, state: KernelModuleUiState, pending: Boolean): Boolean = when (this) {
        Params -> !pending && module.parameters.isNotEmpty() && module.error == null
        Log -> !pending && module.error == null
        Details -> true
        ToggleBlock -> !pending && !state.safeMode && module.error == null && !module.protected
        Remove -> !pending && !module.protected
    }
}

@Composable
private fun KernelModuleMoreMenuCoui(
    module: KernelModule,
    state: KernelModuleUiState,
    pending: Boolean,
    expanded: Boolean,
    onDismiss: () -> Unit,
    actions: KernelModuleActions,
) {
    val entries = KernelModuleMenuEntry.entries
    val items = entries.map { entry ->
        val label = when (entry) {
            KernelModuleMenuEntry.Params -> stringResource(R.string.kernel_modules_params)
            KernelModuleMenuEntry.Log -> stringResource(R.string.kernel_modules_last_result)
            KernelModuleMenuEntry.Details -> stringResource(R.string.kernel_modules_details)
            KernelModuleMenuEntry.ToggleBlock -> stringResource(
                if (module.disabled) R.string.kernel_modules_enable else R.string.kernel_modules_disable
            )
            KernelModuleMenuEntry.Remove -> stringResource(R.string.kernel_modules_remove)
        }
        CouiMenuItem(
            value = entry,
            text = label,
            icon = when (entry) {
                KernelModuleMenuEntry.ToggleBlock ->
                    if (module.disabled) Icons.Outlined.Restore else Icons.Outlined.PauseCircle
                else -> entry.icon
            },
            enabled = entry.enabledFor(module, state, pending),
            dividerBefore = entry == KernelModuleMenuEntry.Remove,
        )
    }

    Menu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        items = items,
        onItemClick = { item ->
            onDismiss()
            when (item.value) {
                KernelModuleMenuEntry.Params -> actions.onOpenParams(module)
                KernelModuleMenuEntry.Log -> actions.onOpenLog(module)
                KernelModuleMenuEntry.Details -> actions.onOpenDetails(module)
                KernelModuleMenuEntry.ToggleBlock -> {
                    if (module.disabled) actions.onEnable(module) else actions.onDisable(module)
                }
                KernelModuleMenuEntry.Remove -> actions.onRequestRemove(module)
            }
        },
        showSelectionCheckmark = false,
        offset = DpOffset(0.dp, 4.dp),
    )
}

@Composable
private fun KernelModuleDetailsSheetCoui(module: KernelModule, onDismiss: () -> Unit) {
    val visible = remember { mutableStateOf(true) }
    val context = LocalContext.current
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val unknown = stringResource(R.string.kernel_modules_unknown)
    val stateColor = when (module.loaded) {
        LoadState.LOADED -> CouiTheme.colorScheme.controlAccent
        LoadState.UNKNOWN -> MaterialTheme.colorScheme.error
        LoadState.NOT_LOADED -> colors.summary
    }

    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = true,
        titleContent = {
            Text(text = module.name, style = rememberCouiTextStyle(CouiTextKind.SheetTitle))
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(R.string.close),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = stateLabel(module), style = FolkType.Summary, color = stateColor)
            if (module.description.isNotBlank()) {
                Text(text = module.description, style = FolkType.Summary, color = colors.title)
            }

            SegmentedColumn(title = stringResource(R.string.kernel_modules_basic_info)) {
                item {
                    DetailItemCoui(
                        stringResource(R.string.kernel_modules_version),
                        module.version.ifBlank { unknown },
                    )
                }
                item {
                    DetailItemCoui(
                        stringResource(R.string.kernel_modules_author),
                        module.author.ifBlank { unknown },
                    )
                }
                item {
                    DetailItemCoui(
                        stringResource(R.string.kernel_modules_file_size),
                        Formatter.formatShortFileSize(context, module.fileSize),
                    )
                }
                item(visible = module.depends.isNotEmpty()) {
                    DetailItemCoui(
                        stringResource(R.string.kernel_modules_depends),
                        module.depends.joinToString(", "),
                    )
                }
                item(visible = module.parameters.isNotEmpty()) {
                    DetailItemCoui(
                        stringResource(R.string.kernel_modules_parameters),
                        module.parameters.joinToString("\n") {
                            it.name + (it.valueType?.let { type -> " ($type)" } ?: "")
                        },
                    )
                }
            }

            SelectionContainer {
                SegmentedColumn(title = stringResource(R.string.kernel_modules_technical_info)) {
                    item {
                        DetailItemCoui(stringResource(R.string.kernel_modules_id), module.id)
                    }
                    item(visible = module.internalName != null) {
                        DetailItemCoui(
                            stringResource(R.string.kernel_modules_internal_name),
                            module.internalName.orEmpty(),
                        )
                    }
                    item(visible = module.architecture.isNotBlank()) {
                        DetailItemCoui(stringResource(R.string.kernel_modules_architecture), module.architecture)
                    }
                    item(visible = module.vermagic.isNotBlank()) {
                        DetailItemCoui(stringResource(R.string.kernel_modules_vermagic), module.vermagic)
                    }
                    item {
                        DetailItemCoui(stringResource(R.string.kernel_modules_sha256), module.sha256)
                    }
                    item(visible = module.error != null) {
                        DetailItemCoui(stringResource(R.string.kernel_modules_error), module.error.orEmpty())
                    }
                    item(visible = module.diagnostics.isNotEmpty()) {
                        DetailItemCoui(
                            stringResource(R.string.kernel_modules_diagnostics),
                            module.diagnostics.joinToString("\n"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailItemCoui(label: String, value: String) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    SegmentedListItem(
        headlineContent = {
            Text(text = label, style = FolkType.Caption, color = colors.summary)
        },
        supportingContent = {
            Text(text = value, style = FolkType.Summary, color = colors.title)
        },
    )
}

@Composable
private fun KernelModuleParamsSheetCoui(
    module: KernelModule,
    draft: String,
    pending: Boolean,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val visible = remember { mutableStateOf(true) }
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)

    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = true,
        titleContent = {
            Text(
                text = stringResource(R.string.kernel_modules_params_title),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(android.R.string.cancel),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.kernel_modules_params_help),
                style = FolkType.Summary,
                color = colors.summary,
            )
            UnderlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.kernel_modules_params_field),
                clearable = false,
                minLines = 3,
                enabled = !pending,
                contentPadding = PaddingValues(top = 10.dp, bottom = 11.dp),
            )
            if (module.parameters.isNotEmpty()) {
                Text(
                    text = module.parameters.joinToString("\n") {
                        it.name + (it.valueType?.let { type -> ": $type" } ?: "")
                    },
                    style = FolkType.Machine,
                    color = colors.summary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                CouiButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                CouiButton(
                    text = stringResource(R.string.kernel_modules_save_params),
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                    enabled = !pending,
                    style = CouiButtonStyle.Primary,
                )
            }
        }
    }
}

@Composable
private fun KernelModuleLogSheetCoui(
    module: KernelModule,
    loading: Boolean,
    result: KernelModuleLastResult?,
    onDismiss: () -> Unit,
) {
    val visible = remember { mutableStateOf(true) }
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)

    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = true,
        titleContent = {
            Text(
                text = stringResource(R.string.kernel_modules_log_title),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(R.string.close),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                loading -> CouiLinearProgressIndicator()
                result == null -> Text(
                    text = stringResource(R.string.kernel_modules_no_log),
                    style = FolkType.Summary,
                    color = colors.summary,
                )
                else -> {
                    if (result.message.isNotBlank()) {
                        Text(
                            text = result.message,
                            style = FolkType.Summary,
                            color = colors.title,
                            modifier = Modifier
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                    SegmentedColumn {
                        item {
                            DetailItemCoui(
                                stringResource(R.string.kernel_modules_log_operation),
                                result.operation,
                            )
                        }
                        item {
                            DetailItemCoui(
                                stringResource(R.string.kernel_modules_log_outcome),
                                result.outcome,
                            )
                        }
                        item {
                            DetailItemCoui(
                                stringResource(R.string.kernel_modules_log_boot),
                                result.bootId,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KernelModuleRemoveDialogCoui(
    module: KernelModule,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val backdrop = rememberCouiWindowBackdrop()

    CouiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.kernel_modules_remove_title, module.name),
        message = stringResource(R.string.kernel_modules_remove_body),
        confirmAction = CouiDialogAction(
            text = stringResource(R.string.kernel_modules_remove),
            onClick = onConfirm,
            style = CouiButtonStyle.Primary,
            colors = CouiButtonDefaults.primaryColors().copy(
                surface = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
            ),
        ),
        dismissAction = CouiDialogAction(
            text = stringResource(android.R.string.cancel),
            onClick = onDismiss,
        ),
        backdrop = backdrop,
        material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
            CouiDialogDefaults.material(CouiTheme.isDark)
        } else {
            null
        },
    )
}
