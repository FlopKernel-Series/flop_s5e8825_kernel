package me.weishu.kernelsu.ui.screen.module

import android.annotation.SuppressLint
import android.app.Activity.RESULT_OK
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.outlined.Wysiwyg
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.Module
import me.weishu.kernelsu.data.model.ModuleNameOrder
import me.weishu.kernelsu.data.model.ModuleSortGroup
import me.weishu.kernelsu.data.model.ModuleSortPriorityGroups
import me.weishu.kernelsu.data.model.ModuleUpdateInfo
import me.weishu.kernelsu.data.repository.isSoftRebootPreferred
import me.weishu.kernelsu.modulebanner.ModuleCardConfig
import me.weishu.kernelsu.ui.component.ObserveAsEvents
import me.weishu.kernelsu.ui.component.ScrollToTopOnChange
import me.weishu.kernelsu.ui.component.SearchStatus
import me.weishu.kernelsu.ui.component.card.CardBannerDialog
import me.weishu.kernelsu.ui.component.card.CardSubject
import me.weishu.kernelsu.ui.component.coui.CouiCardFrame
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerActionButton
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.ManagerEmptyState
import me.weishu.kernelsu.ui.component.coui.ManagerFloatingActionButton
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.rememberCouiMenuHeightModifier
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.dialog.rememberLoadingDialog
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.component.module.AdaptiveModuleButtonRow
import me.weishu.kernelsu.ui.component.module.ModuleButtonConfig
import me.weishu.kernelsu.ui.component.module.ModuleButtonRole
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.ui.theme.LocalModuleDescriptionMaxLines
import me.weishu.kernelsu.ui.util.reboot
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyStaggeredGridState

@SuppressLint("StringFormatInvalid")
@Composable
fun ModulePagerCoui(
    uiState: ModuleUiState,
    confirmDialogState: ModuleConfirmDialogState?,
    moduleEvent: Flow<ModuleEffect>,
    actions: ModuleActions,
    bottomInnerPadding: Dp,
) {
    val snackBarHost = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val resource = LocalResources.current

    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)
    val pullToRefreshState = rememberPullToRefreshState()
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val refreshTick = remember { mutableIntStateOf(0) }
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

    val emptyTitle = if (uiState.hasLoaded) {
        stringResource(
            if (uiState.modules.isEmpty()) R.string.module_empty
            else R.string.module_repo_no_matches
        )
    } else {
        null
    }

    val shortcutState = rememberModuleShortcutState(context)
    val showShortcutDialog = remember { mutableStateOf(false) }
    var bannerDialogModule by remember { mutableStateOf<Module?>(null) }
    val confirmDialog = rememberConfirmDialog(
        onConfirm = {
            when (val request = confirmDialogState?.request) {
                is ModuleConfirmRequest.Uninstall -> actions.onUninstallModule(request.module)
                is ModuleConfirmRequest.Update -> actions.onConfirmUpdate(request)
                null -> Unit
            }
        },
        onDismiss = actions.onDismissConfirmRequest,
    )

    fun openShortcutDialogForType(type: ShortcutType) {
        shortcutState.selectType(type)
        showShortcutDialog.value = true
    }

    val pickShortcutIconLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        shortcutState.updateIconUri(uri?.toString())
    }

    fun onModuleAddShortcut(module: Module, type: ShortcutType) {
        shortcutState.bindModule(module)
        openShortcutDialogForType(type)
    }

    LaunchedEffect(confirmDialogState) {
        confirmDialogState?.let {
            confirmDialog.showConfirm(
                title = it.title,
                content = it.content,
                markdown = it.markdown,
                html = it.html,
                confirm = it.confirm,
                dismiss = it.dismiss,
            )
        }
    }

    val scope = rememberCoroutineScope()
    val snackbarJob = remember { mutableStateOf<Job?>(null) }
    ObserveAsEvents(moduleEvent) { event ->
        when (event) {
            is ModuleEffect.Toast -> {
                Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            }

            is ModuleEffect.SnackBar -> {
                snackbarJob.value?.cancel()
                snackBarHost.currentSnackbarData?.dismiss()
                val softReboot = isSoftRebootPreferred()
                snackbarJob.value = scope.launch {
                    val result = snackBarHost.showSnackbar(
                        message = event.message,
                        actionLabel = resource.getString(if (softReboot) R.string.reboot_soft else R.string.reboot),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        reboot(if (softReboot) "soft_reboot" else "")
                    }
                }
            }
        }
    }

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.module),
                searchText = uiState.searchStatus.searchText,
                onSearchTextChange = actions.onSearchTextChange,
                onClearClick = actions.onClearSearch,
                searchPlaceholder = stringResource(R.string.module_search_hint),
                scrollBehavior = scrollBehavior,
                isContentScrolled = { listState.canScrollBackward },
                navigationIcon = {
                    ManagerTopBarButton(onClick = actions.onOpenRepo) {
                        Icon(
                            imageVector = Icons.Outlined.Cloud,
                            contentDescription = stringResource(id = R.string.module_repos)
                        )
                    }
                },
                actions = {
                    val haptic = LocalHapticFeedback.current
                    ManagerTopBarButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onOpenKernelModules()
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                snackBarHost.showSnackbar(
                                    resource.getString(R.string.kernel_modules_entry_long_press)
                                )
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Memory,
                            contentDescription = stringResource(R.string.kernel_modules_entry),
                        )
                    }

                    var showSortMenu by remember { mutableStateOf(false) }
                    Box {
                        ManagerTopBarButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = stringResource(id = R.string.module_sort)
                            )
                        }
                        ModuleSortMenuCoui(
                            expanded = showSortMenu,
                            groups = uiState.sortGroups,
                            enabledFirst = uiState.sortEnabledFirst,
                            nameOrder = uiState.sortNameOrder,
                            customOrder = uiState.customOrder,
                            customOrderEnabled = uiState.customOrderEnabled,
                            onDismiss = { showSortMenu = false },
                            onGroupChange = actions.onSetSortGroup,
                            onEnabledFirstChange = actions.onSetSortEnabledFirst,
                            onNameOrderChange = actions.onSetSortNameOrder,
                            onCustomOrderEnabledChange = actions.onSetCustomOrderEnabled,
                            onResetCustomOrder = actions.onResetCustomOrder,
                        )
                    }
                },
                searchContent = { topPadding, bottomPadding, closeSearch ->
                    val latestSearchResults = rememberUpdatedState(uiState.searchResults)
                    ScrollToTopOnChange(
                        searchListState,
                        uiState.searchStatus.searchText,
                    ) { latestSearchResults.value }
                    ModuleListCoui(
                        bottomInnerPadding = bottomPadding,
                        topPadding = topPadding,
                        modifier = Modifier.fillMaxSize(),
                        listState = searchListState,
                        displayModules = uiState.searchResults,
                        emptyTitle = emptyTitle.takeUnless {
                            uiState.searchStatus.resultStatus == SearchStatus.ResultStatus.LOAD
                        },
                        updateInfoMap = uiState.updateInfo,
                        zygiskAvailable = uiState.zygiskAvailable,
                        actions = actions,
                        onModuleAddShortcut = { module, type -> onModuleAddShortcut(module, type) },
                        onModuleLongPress = { bannerDialogModule = it },
                        closeSearch = closeSearch,
                    )
                },
            )
        },
        floatingActionButton = {
            if (uiState.installButtonVisible) {
                val moduleInstall = stringResource(id = R.string.module_install)
                val selectZipLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { activityResult ->
                    if (activityResult.resultCode != RESULT_OK) {
                        return@rememberLauncherForActivityResult
                    }
                    val data = activityResult.data ?: return@rememberLauncherForActivityResult
                    val clipData = data.clipData
                    val uris = mutableListOf<Uri>()
                    if (clipData != null) {
                        for (i in 0 until clipData.itemCount) {
                            clipData.getItemAt(i)?.uri?.let { uris.add(it) }
                        }
                    } else {
                        data.data?.let { uris.add(it) }
                    }
                    actions.onOpenFlash(uris)
                }

                ManagerFloatingActionButton(
                    modifier = Modifier.padding(bottom = bottomInnerPadding),
                    expanded = fabExpanded,
                    onClick = {
                        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                            type = "application/zip"
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                        selectZipLauncher.launch(intent)
                    },
                    icon = { Icon(Icons.Filled.Add, moduleInstall) },
                    label = moduleInstall,
                )
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = {
            SnackBarHost(hostState = snackBarHost, modifier = Modifier.let {
                if (!uiState.installButtonVisible) it.padding(bottom = bottomInnerPadding) else it
            })
        },
    ) { innerPadding ->
        val listTopPadding = innerPadding.calculateTopPadding()
        PullToRefreshBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.withoutTopPadding()),
            isRefreshing = uiState.isRefreshing,
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                actions.onRefresh()
                refreshTick.intValue++
            },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = listTopPadding),
                    isRefreshing = uiState.isRefreshing,
                    state = pullToRefreshState,
                )
            },
        ) {
            if (uiState.magiskInstalled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = listTopPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.module_magisk_conflict),
                        textAlign = TextAlign.Center,
                    )
                }
                return@PullToRefreshBox
            }
            val latestModuleList = rememberUpdatedState(uiState.moduleList)
            val latestRefreshing = rememberUpdatedState(uiState.isRefreshing)
            ScrollToTopOnChange(
                listState,
                refreshTick.intValue,
                isBusy = { latestRefreshing.value },
            ) { latestModuleList.value }

            val sortKey = listOf(
                uiState.sortGroups,
                uiState.sortEnabledFirst,
                uiState.sortNameOrder,
            )
            var previousSortKey by remember { mutableStateOf(sortKey) }
            LaunchedEffect(sortKey) {
                if (previousSortKey != sortKey) {
                    previousSortKey = sortKey
                    listState.animateScrollToItem(0)
                }
            }

            ModuleListCoui(
                bottomInnerPadding = bottomInnerPadding,
                topPadding = listTopPadding,
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                listState = listState,
                displayModules = uiState.moduleList,
                emptyTitle = emptyTitle,
                updateInfoMap = uiState.updateInfo,
                zygiskAvailable = uiState.zygiskAvailable,
                actions = actions,
                onModuleAddShortcut = { module, type -> onModuleAddShortcut(module, type) },
                onModuleLongPress = { bannerDialogModule = it },
                reorderEnabled = uiState.customOrderEnabled,
            )
        }
    }

    ModuleShortcutSheetCoui(
        show = showShortcutDialog,
        shortcutState = shortcutState,
        onDismiss = { showShortcutDialog.value = false },
        onPickShortcutIcon = { pickShortcutIconLauncher.launch("image/*") },
        onDeleteShortcut = {
            shortcutState.deleteShortcut(context)
            showShortcutDialog.value = false
        },
        onConfirmShortcut = {
            shortcutState.createShortcut(context)
            showShortcutDialog.value = false
        },
    )

    bannerDialogModule?.let { module ->
        CardBannerDialog(
            subject = CardSubject(
                id = module.id,
                name = module.name,
                version = module.version,
                author = module.author,
                description = module.description,
            ),
            onDismiss = { bannerDialogModule = null },
        )
    }
}

@Composable
private fun ModuleSortMenuCoui(
    expanded: Boolean,
    groups: Set<ModuleSortGroup>,
    enabledFirst: Boolean,
    nameOrder: ModuleNameOrder,
    customOrder: List<String>,
    customOrderEnabled: Boolean,
    onDismiss: () -> Unit,
    onGroupChange: (ModuleSortGroup, Boolean) -> Unit,
    onEnabledFirstChange: (Boolean) -> Unit,
    onNameOrderChange: (ModuleNameOrder) -> Unit,
    onCustomOrderEnabledChange: (Boolean) -> Unit,
    onResetCustomOrder: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val showReset = customOrderEnabled || customOrder.isNotEmpty()

    val items = buildList<CouiMenuItem<() -> Unit>> {
        add(
            CouiMenuItem(
                value = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey); onEnabledFirstChange(!enabledFirst) },
                text = stringResource(R.string.module_sort_enabled_first),
                checked = enabledFirst,
            )
        )
        ModuleSortPriorityGroups.forEach { group ->
            val checked = group in groups
            add(
                CouiMenuItem(
                    value = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey); onGroupChange(group, !checked) },
                    text = stringResource(group.titleRes()),
                    checked = checked,
                )
            )
        }
        add(
            CouiMenuItem(
                value = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey); onNameOrderChange(ModuleNameOrder.Ascending) },
                text = stringResource(R.string.sort_asc),
                checked = nameOrder == ModuleNameOrder.Ascending,
                dividerBefore = true,
            )
        )
        add(
            CouiMenuItem(
                value = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey); onNameOrderChange(ModuleNameOrder.Descending) },
                text = stringResource(R.string.sort_desc),
                checked = nameOrder == ModuleNameOrder.Descending,
            )
        )
        add(
            CouiMenuItem(
                value = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onCustomOrderEnabledChange(!customOrderEnabled)
                    onDismiss()
                },
                text = stringResource(R.string.module_sort_custom_order),
                checked = customOrderEnabled,
            )
        )
        if (showReset) {
            add(
                CouiMenuItem(
                    value = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onResetCustomOrder()
                        onDismiss()
                    },
                    text = stringResource(R.string.module_sort_reset_custom_order),
                    dividerBefore = true,
                )
            )
        }
    }

    Menu(
        modifier = rememberCouiMenuHeightModifier(),
        expanded = expanded,
        onDismissRequest = onDismiss,
        items = items,
        onItemClick = { item -> item.value() },
        showSelectionCheckmark = true,
        offset = DpOffset(0.dp, 4.dp),
    )
}

@Composable
private fun ModuleListCoui(
    bottomInnerPadding: Dp,
    topPadding: Dp,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    displayModules: List<Module>,
    emptyTitle: String?,
    updateInfoMap: Map<String, ModuleUpdateInfo>,
    zygiskAvailable: Boolean,
    actions: ModuleActions,
    onModuleAddShortcut: (Module, ShortcutType) -> Unit,
    onModuleLongPress: (Module) -> Unit,
    reorderEnabled: Boolean = false,
    closeSearch: () -> Unit = {},
) {
    if (displayModules.isEmpty() && emptyTitle != null) {
        ManagerEmptyState(
            icon = Icons.Outlined.Extension,
            title = emptyTitle,
            modifier = modifier.fillMaxSize().padding(top = topPadding),
        )
        return
    }

    val loadingDialog = rememberLoadingDialog()
    var expandedModuleId by rememberSaveable { mutableStateOf<String?>(null) }

    val itemCard: @Composable (Module, Modifier?) -> Unit = { module, dragHandleModifier ->
        val scope = rememberCoroutineScope()
        val moduleUpdateInfo = updateInfoMap[module.id] ?: ModuleUpdateInfo.Empty

        ModuleCardCoui(
            module = module,
            visual = rememberModuleCardVisual(module.id),
            updateUrl = moduleUpdateInfo.downloadUrl,
            buttonStyle = ModuleButtonStyle.fromKey(ModuleCardConfig.buttonStyle),
            showMoreInfo = ModuleCardConfig.showMoreInfo,
            foldSystemModule = ModuleCardConfig.foldSystemModule,
            zygiskAvailable = zygiskAvailable,
            expanded = expandedModuleId == module.id,
            onExpandToggle = {
                expandedModuleId = if (expandedModuleId == module.id) null else module.id
            },
            onUninstallClicked = {
                if (module.remove) {
                    actions.onUndoUninstallModule(module)
                } else {
                    actions.onRequestUninstallConfirmation(module)
                }
            },
            onCheckChanged = {
                actions.onToggleModule(module)
            },
            onUpdate = {
                scope.launch {
                    loadingDialog.withLoading {
                        actions.onRequestUpdateConfirmation(module, moduleUpdateInfo)
                    }
                }
            },
            onAddShortcut = { type -> onModuleAddShortcut(module, type) },
            onOpenWebUi = {
                if (module.hasWebUi) {
                    actions.onOpenWebUi(module)
                }
            },
            onExecuteAction = { actions.onExecuteModuleAction(module) },
            onLongPress = { onModuleLongPress(module) },
            closeSearch = { closeSearch() },
            dragHandleModifier = dragHandleModifier,
        )
    }

    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    val gridState = rememberLazyStaggeredGridState()
    val haptic = LocalHapticFeedback.current

    val listReorderState = rememberReorderableLazyListState(listState) { from, to ->
        actions.onMoveModule(from.index, to.index)
    }
    val gridReorderState = rememberReorderableLazyStaggeredGridState(gridState) { from, to ->
        actions.onMoveModule(from.index, to.index)
    }

    var wasWide by remember { mutableStateOf(isWideScreen) }
    LaunchedEffect(isWideScreen) {
        if (wasWide != isWideScreen) {
            wasWide = isWideScreen
            if (reorderEnabled) actions.onCommitCustomOrder()
            if (isWideScreen) {
                gridState.scrollToItem(listState.firstVisibleItemIndex)
            } else {
                listState.scrollToItem(gridState.firstVisibleItemIndex)
            }
        }
    }

    if (isWideScreen) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            state = gridState,
            modifier = modifier,
            overscrollEffect = rememberManagerOverscrollEffect(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = topPadding,
                end = 16.dp,
                bottom = 16.dp + bottomInnerPadding + 56.dp + 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
        ) {
            items(
                items = displayModules,
                key = { module -> module.id },
                contentType = { "module" },
            ) { module ->
                ReorderableItem(gridReorderState, key = module.id, enabled = reorderEnabled) {
                    itemCard(module, moduleDragHandle(reorderEnabled, haptic, actions))
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        overscrollEffect = rememberManagerOverscrollEffect(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = 16.dp + bottomInnerPadding + 56.dp + 16.dp,
        ),
    ) {
        itemsIndexed(
            items = displayModules,
            key = { _, module -> module.id },
            contentType = { _, _ -> "module" },
        ) { _, module ->
            ReorderableItem(listReorderState, key = module.id, enabled = reorderEnabled) {
                itemCard(module, moduleDragHandle(reorderEnabled, haptic, actions))
            }
        }
    }
}

@Composable
private fun ModuleCardCoui(
    module: Module,
    visual: ModuleCardVisual,
    updateUrl: String,
    buttonStyle: ModuleButtonStyle,
    showMoreInfo: Boolean,
    foldSystemModule: Boolean,
    zygiskAvailable: Boolean,
    expanded: Boolean,
    onExpandToggle: () -> Unit,
    onUninstallClicked: () -> Unit,
    onCheckChanged: (Boolean) -> Unit,
    onUpdate: () -> Unit,
    onAddShortcut: (ShortcutType) -> Unit,
    onOpenWebUi: () -> Unit,
    onExecuteAction: () -> Unit,
    onLongPress: () -> Unit,
    closeSearch: () -> Unit,
    dragHandleModifier: Modifier? = null,
) {
    val iconOnly = buttonStyle == ModuleButtonStyle.IconOnly
    val zygiskBlocked = module.zygiskRequired && !zygiskAvailable && !module.remove
    val canOpenWebUi = module.hasWebUi && !module.remove && module.enabled && !zygiskBlocked

    CouiCardFrame(
        banner = visual.banner,
        bannerCacheKey = "module:${module.id}",
        onLongPress = onLongPress,
        onClick = {
            if (foldSystemModule) {
                onExpandToggle()
            } else if (canOpenWebUi) {
                onOpenWebUi()
                closeSearch()
            }
        },
    ) {
        ModuleCardContentCoui(
            module = module,
            customInfo = visual.customInfo,
            updateUrl = updateUrl,
            showMoreInfo = showMoreInfo,
            foldSystemModule = foldSystemModule,
            zygiskBlocked = zygiskBlocked,
            expanded = expanded,
            iconOnly = iconOnly,
            onCheckChanged = onCheckChanged,
            onUninstallClicked = onUninstallClicked,
            onUpdate = onUpdate,
            onAddShortcut = onAddShortcut,
            onOpenWebUi = onOpenWebUi,
            onExecuteAction = onExecuteAction,
            closeSearch = closeSearch,
            dragHandleModifier = dragHandleModifier,
        )
    }
}

@Composable
private fun ModuleCardContentCoui(
    module: Module,
    customInfo: me.weishu.kernelsu.modulebanner.CustomModuleInfo?,
    updateUrl: String,
    showMoreInfo: Boolean,
    foldSystemModule: Boolean,
    zygiskBlocked: Boolean,
    expanded: Boolean,
    iconOnly: Boolean,
    onCheckChanged: (Boolean) -> Unit,
    onUninstallClicked: () -> Unit,
    onUpdate: () -> Unit,
    onAddShortcut: (ShortcutType) -> Unit,
    onOpenWebUi: () -> Unit,
    onExecuteAction: () -> Unit,
    closeSearch: () -> Unit,
    dragHandleModifier: Modifier? = null,
) {
    val haptics = LocalHapticFeedback.current
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val coui = CouiTheme.colorScheme
    val tagOutline = if (CouiTheme.isDark) null else coui.outlineVariant
    val errorContainer = MaterialTheme.colorScheme.errorContainer
    val onErrorContainer = MaterialTheme.colorScheme.onErrorContainer
    val textDecoration = if (module.remove) TextDecoration.LineThrough else null
    val maxLinesLimit = LocalModuleDescriptionMaxLines.current
    val hasUpdate = updateUrl.isNotEmpty()

    val displayName = customInfo?.name?.takeIf { it.isNotBlank() } ?: module.name
    val displayVersion = customInfo?.version?.takeIf { it.isNotBlank() } ?: module.version
    val displayAuthor = customInfo?.author?.takeIf { it.isNotBlank() } ?: module.author
    val displayDescription = customInfo?.description?.takeIf { it.isNotBlank() } ?: module.description

    val preinitWarning = when (module.preinit) {
        "no_space" -> R.string.module_preinit_no_space
        "error" -> R.string.module_preinit_error
        "bootloop" -> R.string.module_preinit_bootloop
        "unsupported" -> R.string.module_preinit_unsupported
        else -> null
    }

    val hasAnyLabel =
        showMoreInfo || module.remove || zygiskBlocked || (hasUpdate && !module.update) || module.update

    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                if (hasAnyLabel) {
                    FlowRow(
                        modifier = Modifier.padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (showMoreInfo) {
                            ModuleTagCoui(module.id, coui.container, coui.onSurface, tagOutline)
                        }
                        if (module.remove) {
                            ModuleTagCoui(stringResource(R.string.uninstall), errorContainer, onErrorContainer)
                        } else if (hasUpdate && !module.update) {
                            ModuleTagCoui(stringResource(R.string.module_update), coui.controlAccent, coui.onAccent)
                        } else if (module.update) {
                            ModuleTagCoui("Updated", coui.controlAccent, coui.onAccent)
                        }
                        if (zygiskBlocked) {
                            ModuleTagCoui(
                                stringResource(R.string.sui_reason_zygisk_disabled),
                                errorContainer,
                                onErrorContainer,
                            )
                        }
                        if (showMoreInfo && module.hasWebUi && module.enabled && !module.remove && !zygiskBlocked) {
                            ModuleTagCoui("WebUI", coui.container, coui.onSurface, tagOutline)
                        }
                        if (showMoreInfo && module.hasActionScript && module.enabled && !module.remove && !zygiskBlocked) {
                            ModuleTagCoui(stringResource(R.string.action), coui.container, coui.onSurface, tagOutline)
                        }
                        if (module.metamodule && !module.remove) {
                            ModuleTagCoui("META", coui.controlAccent, coui.onAccent)
                        }
                    }
                }
                Text(
                    text = displayName,
                    style = FolkType.Title,
                    color = colors.title,
                    textDecoration = textDecoration,
                )
                if (showMoreInfo) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${stringResource(R.string.module_version)}: $displayVersion",
                        style = FolkType.Caption,
                        color = colors.summary,
                        textDecoration = textDecoration,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${stringResource(R.string.module_author)}: $displayAuthor",
                        style = FolkType.Caption,
                        color = colors.summary,
                        textDecoration = textDecoration,
                    )
                }
            }
            CouiSwitch(
                enabled = !module.update,
                checked = module.enabled,
                onCheckedChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckChanged(it)
                },
            )
            if (dragHandleModifier != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(40.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .then(dragHandleModifier),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = stringResource(R.string.module_sort_drag_to_reorder),
                        tint = colors.summary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        if (preinitWarning != null && module.enabled && !module.remove) {
            Spacer(Modifier.height(8.dp))
            ModuleTagCoui(stringResource(preinitWarning), errorContainer, onErrorContainer)
        }

        if (showMoreInfo && displayDescription.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = displayDescription,
                style = FolkType.Summary,
                color = colors.summary,
                textDecoration = textDecoration,
                maxLines = maxLinesLimit,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(16.dp))
        } else {
            Spacer(Modifier.height(12.dp))
        }

        AnimatedVisibility(
            visible = !foldSystemModule || expanded,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                androidx.compose.animation.expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
            exit = androidx.compose.animation.shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            ModuleActionRowCoui(
                module = module,
                hasUpdate = hasUpdate,
                iconOnly = iconOnly,
                zygiskBlocked = zygiskBlocked,
                onUninstallClicked = onUninstallClicked,
                onUpdate = onUpdate,
                onAddShortcut = onAddShortcut,
                onOpenWebUi = onOpenWebUi,
                onExecuteAction = onExecuteAction,
                closeSearch = closeSearch,
            )
        }
    }
}

@Composable
private fun ModuleActionRowCoui(
    module: Module,
    hasUpdate: Boolean,
    iconOnly: Boolean,
    zygiskBlocked: Boolean,
    onUninstallClicked: () -> Unit,
    onUpdate: () -> Unit,
    onAddShortcut: (ShortcutType) -> Unit,
    onOpenWebUi: () -> Unit,
    onExecuteAction: () -> Unit,
    closeSearch: () -> Unit,
) {
    val hasUpdateButton = hasUpdate && !module.remove && !module.update
    val buttons = buildList {
        if (module.hasWebUi && module.enabled && !module.remove) {
            add(
                ModuleButtonConfig(
                    icon = Icons.AutoMirrored.Outlined.Wysiwyg,
                    text = stringResource(R.string.open),
                    contentDescription = stringResource(R.string.open),
                    onClick = {
                        onOpenWebUi()
                        closeSearch()
                    },
                    onLongClick = { onAddShortcut(ShortcutType.WebUI) },
                    enabled = !zygiskBlocked,
                ),
            )
        }
        if (module.hasActionScript && module.enabled && !module.remove) {
            add(
                ModuleButtonConfig(
                    icon = Icons.Outlined.Terminal,
                    text = stringResource(R.string.action),
                    contentDescription = stringResource(R.string.action),
                    onClick = {
                        onExecuteAction()
                        closeSearch()
                    },
                    onLongClick = { onAddShortcut(ShortcutType.Action) },
                    enabled = !zygiskBlocked,
                ),
            )
        }
        if (hasUpdateButton) {
            add(
                ModuleButtonConfig(
                    icon = Icons.Outlined.Download,
                    text = stringResource(R.string.module_update),
                    contentDescription = stringResource(R.string.module_update),
                    onClick = onUpdate,
                    role = ModuleButtonRole.Primary,
                ),
            )
        }
    }
    val trailing = ModuleButtonConfig(
        icon = if (module.remove) Icons.Outlined.Restore else Icons.Outlined.Delete,
        text = if (module.remove) stringResource(R.string.undo) else stringResource(R.string.uninstall),
        contentDescription = if (module.remove) stringResource(R.string.undo) else stringResource(R.string.uninstall),
        onClick = onUninstallClicked,
        role = if (module.remove) ModuleButtonRole.Normal else ModuleButtonRole.Destructive,
    )
    AdaptiveModuleButtonRow(
        buttons = buttons,
        trailingButton = trailing,
        iconOnly = iconOnly,
        spacing = if (iconOnly) 12 else 8,
        button = { config, onlyIcon -> CouiModuleActionButton(config, onlyIcon) },
    )
}

@Composable
internal fun CouiModuleActionButton(config: ModuleButtonConfig, iconOnly: Boolean) {
    val colors = when (config.role) {
        ModuleButtonRole.Primary -> CouiButtonDefaults.primaryColors()
        ModuleButtonRole.Destructive -> CouiButtonDefaults.secondaryColors()
            .copy(content = MaterialTheme.colorScheme.error)
        ModuleButtonRole.Normal -> CouiButtonDefaults.secondaryColors()
    }
    ManagerActionButton(
        onClick = config.onClick,
        enabled = config.enabled,
        onLongClick = config.onLongClick,
        style = if (config.role == ModuleButtonRole.Primary) CouiButtonStyle.Primary else CouiButtonStyle.Secondary,
        colors = colors,
        contentPadding = if (iconOnly) {
            PaddingValues(0.dp)
        } else {
            PaddingValues(horizontal = CouiButtonDefaults.horizontalPadding, vertical = 4.dp)
        },
        modifier = if (iconOnly) {
            Modifier.size(40.dp)
        } else {
            Modifier.defaultMinSize(minWidth = 52.dp, minHeight = 40.dp)
        },
    ) {
        Icon(config.icon, config.contentDescription, modifier = Modifier.size(18.dp))
        if (!iconOnly) {
            Spacer(Modifier.width(7.dp))
            Text(config.text, style = FolkType.Caption)
        }
    }
}

@Composable
internal fun ModuleTagCoui(
    text: String,
    containerColor: Color,
    contentColor: Color,
    outlineColor: Color? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(containerColor)
            .then(if (outlineColor == null) Modifier else Modifier.border(1.dp, outlineColor, shape))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = FolkType.Caption.copy(fontSize = 12.sp, lineHeight = 15.sp),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ModuleShortcutSheetCoui(
    show: MutableState<Boolean>,
    shortcutState: ModuleShortcutState,
    onDismiss: () -> Unit,
    onPickShortcutIcon: () -> Unit,
    onDeleteShortcut: () -> Unit,
    onConfirmShortcut: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current

    fun copyShortcutUrl() {
        val url = shortcutState.buildShortcutUrl() ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("KernelSU deep link", url))
        Toast.makeText(context, resources.getString(R.string.module_shortcut_scheme_copied), Toast.LENGTH_SHORT).show()
    }

    BottomSheet(
        visible = show,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(
                text = stringResource(R.string.module_shortcut_title),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(vertical = 13.dp)
                    .size(100.dp)
                    .clip(RoundedCornerShape(25.dp))
            ) {
                val preview = shortcutState.previewIcon
                if (preview != null) {
                    Image(
                        bitmap = preview,
                        modifier = Modifier.size(100.dp),
                        contentDescription = null,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CouiButton(
                    text = stringResource(R.string.module_shortcut_icon_pick),
                    onClick = onPickShortcutIcon,
                )
                AnimatedVisibility(
                    visible = shortcutState.iconUri != shortcutState.defaultShortcutIconUri,
                    enter = expandHorizontally() + slideInHorizontally(initialOffsetX = { it }),
                    exit = shrinkHorizontally() + slideOutHorizontally(targetOffsetX = { it }),
                ) {
                    ManagerActionButton(
                        onClick = shortcutState::resetIconToDefault,
                        modifier = Modifier.padding(start = 12.dp).size(40.dp),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            UnderlinedTextField(
                value = shortcutState.name,
                onValueChange = shortcutState::updateName,
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.module_shortcut_name_label),
                clearable = false,
                contentPadding = PaddingValues(top = 10.dp, bottom = 11.dp),
            )
            if (shortcutState.hasExistingShortcut) {
                CouiButton(
                    text = stringResource(R.string.module_shortcut_delete),
                    onClick = onDeleteShortcut,
                    modifier = Modifier.fillMaxWidth(),
                    colors = CouiButtonDefaults.secondaryColors()
                        .copy(content = MaterialTheme.colorScheme.error),
                )
            }
            CouiButton(
                text = stringResource(R.string.module_shortcut_copy_scheme),
                onClick = ::copyShortcutUrl,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(13.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CouiButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                CouiButton(
                    text = stringResource(
                        if (shortcutState.hasExistingShortcut) R.string.module_update else android.R.string.ok
                    ),
                    onClick = onConfirmShortcut,
                    modifier = Modifier.weight(1f),
                    style = CouiButtonStyle.Primary,
                )
            }
        }
    }
}
