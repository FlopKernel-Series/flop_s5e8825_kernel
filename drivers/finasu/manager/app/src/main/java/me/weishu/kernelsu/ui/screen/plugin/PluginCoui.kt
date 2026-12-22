package me.weishu.kernelsu.ui.screen.plugin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu as CouiMenu
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.Plugin
import me.weishu.kernelsu.data.model.PluginConfigField
import me.weishu.kernelsu.data.model.pluginLocalizedOrNull
import me.weishu.kernelsu.modulebanner.ModuleCardConfig
import me.weishu.kernelsu.modulebanner.PluginBannerSlot
import me.weishu.kernelsu.ui.component.ScrollToTopOnChange
import me.weishu.kernelsu.ui.component.card.CardBannerDialog
import me.weishu.kernelsu.ui.component.card.CardSubject
import me.weishu.kernelsu.ui.component.coui.CouiCardFrame
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerActionButton
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.ManagerEmptyState
import me.weishu.kernelsu.ui.component.coui.ManagerFloatingActionButton
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.component.module.AdaptiveModuleButtonRow
import me.weishu.kernelsu.ui.component.module.ModuleButtonConfig
import me.weishu.kernelsu.ui.component.module.ModuleButtonRole
import me.weishu.kernelsu.ui.screen.module.ModuleButtonStyle
import me.weishu.kernelsu.ui.screen.module.ModuleCardVisual
import me.weishu.kernelsu.ui.screen.module.rememberModuleCardVisual
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.ui.theme.LocalModuleDescriptionMaxLines

@Composable
fun PluginPagerCoui(
    uiState: PluginUiState,
    actions: PluginActions,
    bottomInnerPadding: Dp,
) {
    val snackBarHost = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)
    val pullToRefreshState = rememberPullToRefreshState()
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val refreshTick = remember { mutableIntStateOf(0) }
    var searchText by rememberSaveable { mutableStateOf("") }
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
            if (uiState.plugins.isEmpty()) R.string.plugin_empty
            else R.string.plugin_store_no_matches
        )
    } else {
        null
    }

    val confirmDialog = rememberConfirmDialog(
        onConfirm = actions.onConfirmUninstall,
        onDismiss = actions.onDismissUninstall,
    )
    val uninstallTitle = stringResource(R.string.uninstall)
    val uninstallConfirmFormat = stringResource(R.string.plugin_uninstall_confirm)
    LaunchedEffect(uiState.confirmUninstall) {
        val plugin = uiState.confirmUninstall ?: return@LaunchedEffect
        confirmDialog.showConfirm(
            title = uninstallTitle,
            content = uninstallConfirmFormat.format(plugin.name.ifBlank { plugin.id }),
        )
    }

    LaunchedEffect(uiState.error) {
        val message = uiState.error ?: return@LaunchedEffect
        snackBarHost.showSnackbar(message)
        actions.onErrorShown()
    }

    val notice = uiState.notice?.let { stringResource(it) }
    LaunchedEffect(uiState.notice) {
        val message = notice ?: return@LaunchedEffect
        snackBarHost.showSnackbar(message)
        actions.onNoticeShown()
    }

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.plugin),
                searchText = searchText,
                onSearchTextChange = { searchText = it },
                onClearClick = { searchText = "" },
                searchPlaceholder = stringResource(R.string.plugin_search_hint),
                scrollBehavior = scrollBehavior,
                isContentScrolled = { listState.canScrollBackward },
                navigationIcon = {
                    ManagerTopBarButton(onClick = actions.onOpenStore) {
                        Icon(
                            imageVector = Icons.Outlined.Cloud,
                            contentDescription = stringResource(R.string.plugin_store),
                        )
                    }
                },
                searchContent = { topPadding, bottomPadding, closeSearch ->
                    val results = remember(searchText, uiState.plugins) {
                        uiState.plugins.matching(searchText)
                    }
                    PluginListCoui(
                        bottomInnerPadding = bottomPadding,
                        topPadding = topPadding,
                        modifier = Modifier.fillMaxSize(),
                        listState = searchListState,
                        displayPlugins = results,
                        emptyTitle = emptyTitle,
                        pending = uiState.pending,
                        actions = actions,
                        closeSearch = closeSearch,
                    )
                },
            )
        },
        floatingActionButton = {
            val installLabel = stringResource(R.string.install)
            val packagePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri ->
                if (uri != null) actions.onInstallZip(uri)
            }
            ManagerFloatingActionButton(
                modifier = Modifier.padding(bottom = bottomInnerPadding),
                expanded = fabExpanded,
                onClick = { packagePicker.launch("application/zip") },
                icon = { Icon(Icons.Filled.Add, installLabel) },
                label = installLabel,
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = {
            SnackBarHost(
                hostState = snackBarHost,
                modifier = Modifier.padding(bottom = bottomInnerPadding),
            )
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
            val latestPlugins = rememberUpdatedState(uiState.plugins)
            val latestRefreshing = rememberUpdatedState(uiState.isRefreshing)
            ScrollToTopOnChange(
                listState,
                refreshTick.intValue,
                isBusy = { latestRefreshing.value },
            ) { latestPlugins.value }

            PluginListCoui(
                bottomInnerPadding = bottomInnerPadding,
                topPadding = listTopPadding,
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                listState = listState,
                displayPlugins = if (searchText.isNotBlank()) {
                    uiState.plugins.matching(searchText)
                } else {
                    uiState.plugins
                },
                emptyTitle = emptyTitle,
                pending = uiState.pending,
                actions = actions,
            )
        }
    }

    uiState.logPlugin?.let { pluginId ->
        val plugin = uiState.plugins.firstOrNull { it.id == pluginId }
        PluginLogSheetCoui(
            name = plugin?.name?.ifBlank { pluginId } ?: pluginId,
            text = uiState.logText,
            onDismiss = actions.onDismissLog,
        )
    }

    uiState.configPlugin?.let { plugin ->
        if (plugin.config.isNotEmpty()) {
            PluginConfigSheetCoui(uiState = uiState, plugin = plugin, actions = actions)
        }
    }
}

@Composable
private fun PluginListCoui(
    bottomInnerPadding: Dp,
    topPadding: Dp,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    displayPlugins: List<Plugin>,
    emptyTitle: String?,
    pending: Set<String>,
    actions: PluginActions,
    closeSearch: () -> Unit = {},
) {
    if (displayPlugins.isEmpty() && emptyTitle != null) {
        ManagerEmptyState(
            icon = Icons.Outlined.Widgets,
            title = emptyTitle,
            modifier = modifier.fillMaxSize().padding(top = topPadding),
        )
        return
    }

    var expandedPluginId by rememberSaveable { mutableStateOf<String?>(null) }
    var bannerDialogPlugin by remember { mutableStateOf<Plugin?>(null) }

    val itemCard: @Composable (Plugin) -> Unit = { plugin ->
        PluginCardCoui(
            plugin = plugin,
            visual = rememberModuleCardVisual(plugin.id, PluginBannerSlot),
            pending = plugin.id in pending,
            expanded = expandedPluginId == plugin.id,
            onExpandToggle = {
                expandedPluginId = if (expandedPluginId == plugin.id) null else plugin.id
            },
            actions = actions,
            onLongPress = { bannerDialogPlugin = plugin },
            closeSearch = closeSearch,
        )
    }

    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    val gridState = rememberLazyStaggeredGridState()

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
                items = displayPlugins,
                key = { plugin -> plugin.id },
                contentType = { "plugin" },
            ) { plugin ->
                itemCard(plugin)
            }
        }
    } else {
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
                items = displayPlugins,
                key = { _, plugin -> plugin.id },
                contentType = { _, _ -> "plugin" },
            ) { _, plugin ->
                itemCard(plugin)
            }
        }
    }

    bannerDialogPlugin?.let { plugin ->
        CardBannerDialog(
            subject = CardSubject(
                id = plugin.id,
                name = plugin.name,
                version = plugin.version,
                author = plugin.author,
                description = plugin.descriptions.pluginLocalizedOrNull() ?: plugin.description,
            ),
            slot = PluginBannerSlot,
            onDismiss = { bannerDialogPlugin = null },
        )
    }
}

@Composable
private fun PluginCardCoui(
    plugin: Plugin,
    visual: ModuleCardVisual,
    pending: Boolean,
    expanded: Boolean,
    onExpandToggle: () -> Unit,
    actions: PluginActions,
    onLongPress: () -> Unit,
    closeSearch: () -> Unit,
) {
    val foldActions = ModuleCardConfig.foldSystemModule

    CouiCardFrame(
        banner = visual.banner,
        bannerCacheKey = "plugin:${plugin.id}",
        onLongPress = onLongPress,
        onClick = { if (foldActions) onExpandToggle() },
    ) {
        PluginCardContentCoui(
            plugin = plugin,
            customInfo = visual.customInfo,
            pending = pending,
            expanded = expanded,
            foldActions = foldActions,
            actions = actions,
            closeSearch = closeSearch,
        )
    }
}

@Composable
private fun PluginCardContentCoui(
    plugin: Plugin,
    customInfo: me.weishu.kernelsu.modulebanner.CustomModuleInfo?,
    pending: Boolean,
    expanded: Boolean,
    foldActions: Boolean,
    actions: PluginActions,
    closeSearch: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val coui = CouiTheme.colorScheme
    val tagOutline = if (CouiTheme.isDark) null else coui.outlineVariant
    val showMoreInfo = ModuleCardConfig.showMoreInfo
    val iconOnly = ModuleButtonStyle.fromKey(ModuleCardConfig.buttonStyle) == ModuleButtonStyle.IconOnly
    val actionable = plugin.error == null && !pending
    val maxLinesLimit = LocalModuleDescriptionMaxLines.current
    val errorContainer = MaterialTheme.colorScheme.errorContainer
    val onErrorContainer = MaterialTheme.colorScheme.onErrorContainer

    val displayName = customInfo?.name?.takeIf { it.isNotBlank() } ?: plugin.name.ifBlank { plugin.id }
    val displayVersion = customInfo?.version?.takeIf { it.isNotBlank() } ?: plugin.version
    val displayAuthor = customInfo?.author?.takeIf { it.isNotBlank() } ?: plugin.author
    val displayDescription = customInfo?.description?.takeIf { it.isNotBlank() }
        ?: plugin.descriptions.pluginLocalizedOrNull()
        ?: plugin.description

    val quickLabel = plugin.quickAction?.labels?.pluginLocalizedOrNull()
        ?: plugin.quickAction?.label?.takeIf { it.isNotBlank() }
    val showRun = actionable && (plugin.quickAction != null || plugin.callbacks.contains("action"))
    val showConfig = actionable && plugin.config.isNotEmpty()

    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                if (showMoreInfo) {
                    FlowRow(
                        modifier = Modifier.padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PluginTagCoui(plugin.id, coui.container, coui.onSurface, tagOutline)
                    }
                }
                Text(
                    text = displayName,
                    style = FolkType.Title,
                    color = colors.title,
                )
                if (showMoreInfo) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${stringResource(R.string.module_version)}: $displayVersion",
                        style = FolkType.Caption,
                        color = colors.summary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${stringResource(R.string.module_author)}: $displayAuthor",
                        style = FolkType.Caption,
                        color = colors.summary,
                    )
                }
            }
            CouiSwitch(
                enabled = actionable,
                checked = plugin.enabled,
                onCheckedChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onToggleEnabled(plugin, it)
                },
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

        if (showMoreInfo && plugin.depends.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${stringResource(R.string.plugin_dependencies)}: ${plugin.depends.joinToString(", ")}",
                style = FolkType.Caption,
                color = colors.summary,
            )
        }

        plugin.error?.let { error ->
            Spacer(Modifier.height(8.dp))
            PluginTagCoui(error, errorContainer, onErrorContainer)
        }

        Spacer(Modifier.height(12.dp))

        AnimatedVisibility(
            visible = !foldActions || expanded,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            PluginActionRowCoui(
                plugin = plugin,
                iconOnly = iconOnly,
                actionable = actionable,
                quickLabel = quickLabel,
                showRun = showRun,
                showConfig = showConfig,
                actions = actions,
                closeSearch = closeSearch,
            )
        }
    }
}

@Composable
private fun PluginActionRowCoui(
    plugin: Plugin,
    iconOnly: Boolean,
    actionable: Boolean,
    quickLabel: String?,
    showRun: Boolean,
    showConfig: Boolean,
    actions: PluginActions,
    closeSearch: () -> Unit,
) {
    val buttons = buildList {
        if (showConfig) {
            add(
                ModuleButtonConfig(
                    icon = Icons.Outlined.Tune,
                    text = stringResource(R.string.plugin_config),
                    contentDescription = stringResource(R.string.plugin_config),
                    onClick = {
                        actions.onOpenConfig(plugin)
                        closeSearch()
                    },
                ),
            )
        }
        if (showRun) {
            add(
                ModuleButtonConfig(
                    icon = Icons.Outlined.PlayArrow,
                    text = quickLabel ?: stringResource(R.string.plugin_run),
                    contentDescription = quickLabel ?: stringResource(R.string.plugin_run),
                    onClick = {
                        actions.onRun(plugin)
                        closeSearch()
                    },
                ),
            )
        }
        add(
            ModuleButtonConfig(
                icon = Icons.Outlined.Description,
                text = stringResource(R.string.plugin_log),
                contentDescription = stringResource(R.string.plugin_log),
                onClick = {
                    actions.onOpenLog(plugin)
                    closeSearch()
                },
            ),
        )
    }
    val trailing = ModuleButtonConfig(
        icon = Icons.Outlined.Delete,
        text = stringResource(R.string.uninstall),
        contentDescription = stringResource(R.string.uninstall),
        enabled = actionable,
        onClick = {
            actions.onRequestUninstall(plugin)
            closeSearch()
        },
        role = ModuleButtonRole.Destructive,
    )
    AdaptiveModuleButtonRow(
        buttons = buttons,
        trailingButton = trailing,
        iconOnly = iconOnly,
        spacing = if (iconOnly) 12 else 8,
        button = { config, onlyIcon -> PluginActionButton(config, onlyIcon) },
    )
}

@Composable
private fun PluginActionButton(config: ModuleButtonConfig, iconOnly: Boolean) {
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
private fun PluginTagCoui(
    text: String,
    containerColor: Color,
    contentColor: Color,
    outlineColor: Color? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .background(containerColor, shape)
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
private fun PluginLogSheetCoui(
    name: String,
    text: String,
    onDismiss: () -> Unit,
) {
    val visible = remember { mutableStateOf(true) }
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val emptyLog = stringResource(R.string.plugin_log_empty)

    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(text = name, style = rememberCouiTextStyle(CouiTextKind.SheetTitle))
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
                .padding(top = 12.dp, bottom = 16.dp),
        ) {
            Text(
                text = text.ifBlank { emptyLog },
                fontFamily = FontFamily.Monospace,
                style = FolkType.Machine,
                color = colors.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            )
        }
    }
}

@Composable
private fun PluginConfigSheetCoui(
    uiState: PluginUiState,
    plugin: Plugin,
    actions: PluginActions,
) {
    val visible = remember { mutableStateOf(true) }
    val changed = uiState.configValues != uiState.savedConfigValues || uiState.configDeleted.isNotEmpty()

    BottomSheet(
        visible = visible,
        onDismissRequest = actions.onDismissConfig,
        scrollableContent = true,
        titleContent = {
            Text(
                text = plugin.name.ifBlank { plugin.id },
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = actions.onDismissConfig,
            label = stringResource(android.R.string.cancel),
        ),
        trailingButton = CouiSheetButton(
            onClick = actions.onSaveConfig,
            label = stringResource(R.string.plugin_save),
            enabled = changed,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        ) {
            plugin.config.forEach { field ->
                PluginConfigRowCoui(
                    field = field,
                    value = uiState.configValues[field.key] ?: field.default.orEmpty(),
                    enabled = plugin.id !in uiState.pending,
                    onValueChange = { value -> actions.onChangeConfigValue(field.key, value) },
                    onReset = { actions.onResetConfigValue(field.key) },
                )
            }
        }
    }
}

@Composable
private fun PluginConfigRowCoui(
    field: PluginConfigField,
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onReset: () -> Unit,
) {
    val title = field.labels.pluginLocalizedOrNull() ?: field.label.ifBlank { field.key }
    val summary = field.key.takeIf { title != field.key }
    val default = field.default.orEmpty()
    val resettable = field.default != null && value != default
    val numeric = field.type.equals("number", ignoreCase = true)
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)

    when {
        field.type.equals("bool", ignoreCase = true) -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                ConfigLabel(title = title, summary = summary)
            }
            CouiSwitch(
                enabled = enabled,
                checked = value.equals("true", ignoreCase = true),
                onCheckedChange = { onValueChange(it.toString()) },
            )
        }

        field.options.isNotEmpty() -> {
            var expanded by remember { mutableStateOf(false) }
            val anchor = rememberCouiMenuAnchor()
            val source = remember { MutableInteractionSource() }
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .couiMenuAnchor(anchor)
                        .couiButtonFeedback(interactionSource = source, enabled = enabled)
                        .clickable(
                            interactionSource = source,
                            indication = null,
                            enabled = enabled,
                            onClick = { expanded = true },
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        ConfigLabel(title = title, summary = summary)
                    }
                    Text(
                        text = value.ifEmpty { stringResource(R.string.plugin_config_unset) },
                        style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                        color = colors.summary,
                    )
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = colors.summary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                CouiMenu(
                    anchor = anchor,
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    items = field.options.mapIndexed { index, option ->
                        CouiMenuItem(
                            value = index,
                            text = option,
                            selected = option == value,
                            icon = if (option == value) Icons.Filled.Check else null,
                        )
                    },
                    onItemClick = { item ->
                        if (item.value in field.options.indices) {
                            onValueChange(field.options[item.value])
                        }
                        expanded = false
                    },
                )
            }
        }

        else -> UnderlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            title = title,
            enabled = enabled,
            clearable = false,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
            ),
            placeholder = stringResource(R.string.plugin_config_unset),
            trailing = if (resettable) {
                {
                    ManagerActionButton(
                        onClick = onReset,
                        modifier = Modifier.size(40.dp),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = stringResource(R.string.plugin_config_reset),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun ConfigLabel(title: String, summary: String?) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    Text(
        text = title,
        style = rememberCouiTextStyle(CouiTextKind.ItemTitle),
        color = colors.title,
    )
    if (summary != null) {
        Text(
            text = summary,
            style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            color = colors.summary,
        )
    }
}
