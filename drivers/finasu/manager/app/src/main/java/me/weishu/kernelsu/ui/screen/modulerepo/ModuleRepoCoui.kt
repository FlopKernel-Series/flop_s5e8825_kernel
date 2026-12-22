package me.weishu.kernelsu.ui.screen.modulerepo

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.CouiSingleChoiceItem
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.dialog.InputDialog as CouiInputDialog
import com.itos.coui.dialog.LoadingDialog as CouiLoadingDialog
import com.itos.coui.dialog.SingleChoiceDialog
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.theme.CouiTheme
import com.itos.coui.segmentbutton.SegmentedControl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.modulestore.StoreModule
import me.weishu.kernelsu.data.modulestore.StoreRepository
import me.weishu.kernelsu.data.modulestore.StoreSourceKind
import me.weishu.kernelsu.ui.component.coui.CompactSearchListSpacing
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.LocalManagerCouiBodyBackdrop
import me.weishu.kernelsu.ui.component.coui.ManagerActionButton
import me.weishu.kernelsu.ui.component.coui.ManagerDownloadButton
import me.weishu.kernelsu.ui.component.coui.ManagerCouiCompactHeader
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.component.dialog.ConfirmDialogHandle
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.markdown.LazyDocumentColumn
import me.weishu.kernelsu.ui.component.statustag.StatusTag
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.ui.util.PagerNavigationSpringSpec
import me.weishu.kernelsu.ui.util.download
import me.weishu.kernelsu.ui.util.isDownloadAvailable

@Composable
fun ModuleRepoScreenCoui(
    state: ModuleRepoUiState,
    actions: ModuleRepoActions,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)

    var pendingDownload by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showSourceDialog by remember { mutableStateOf(false) }
    val confirmDialog = rememberConfirmDialog(onConfirm = { pendingDownload?.invoke() })

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.module_repos),
                searchText = state.searchStatus.searchText,
                onSearchTextChange = actions.onSearchTextChange,
                onClearClick = actions.onClearSearch,
                searchPlaceholder = stringResource(R.string.module_search_hint),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarBackButton(onClick = actions.onBack) },
                actions = {
                    ManagerTopBarButton(onClick = { showSourceDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = stringResource(R.string.module_repo_source),
                        )
                    }
                },
                defaultContent = { topPadding, bottomPadding, closeSearch ->
                    StoreModuleList(
                        modules = state.modules,
                        listState = searchListState,
                        topPadding = topPadding,
                        bottomPadding = bottomPadding,
                        modifier = Modifier.fillMaxSize(),
                        onOpenModule = {
                            closeSearch()
                            actions.onOpenRepoDetail(it)
                        },
                        confirmDialog = confirmDialog,
                        scope = scope,
                        context = context,
                        onInstallModule = { uri -> actions.onInstallModule(uri) },
                        setPendingDownload = { pendingDownload = it },
                    )
                },
                searchContent = { topPadding, bottomPadding, closeSearch ->
                    if (state.searchResults.isEmpty()) {
                        RepoMessageState(
                            icon = Icons.Outlined.SearchOff,
                            title = stringResource(R.string.module_repo_no_matches),
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        StoreModuleList(
                            modules = state.searchResults,
                            listState = searchListState,
                            topPadding = topPadding,
                            bottomPadding = bottomPadding,
                            modifier = Modifier.fillMaxSize(),
                            onOpenModule = {
                                closeSearch()
                                actions.onOpenRepoDetail(it)
                            },
                            confirmDialog = confirmDialog,
                            scope = scope,
                            context = context,
                            onInstallModule = { uri -> actions.onInstallModule(uri) },
                            setPendingDownload = { pendingDownload = it },
                        )
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val listTopPadding = innerPadding.calculateTopPadding()
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                LoadingIndicator()
            }

            state.error != null -> RepoMessageState(
                icon = Icons.Outlined.CloudOff,
                title = stringResource(
                    if (state.offline) R.string.network_offline else R.string.module_repo_error
                ),
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                action = {
                    CouiButton(
                        text = stringResource(R.string.network_retry),
                        onClick = actions.onRefresh,
                        style = CouiButtonStyle.Primary,
                    )
                },
            )

            state.modules.isEmpty() -> RepoMessageState(
                icon = Icons.Outlined.Extension,
                title = stringResource(R.string.module_repo_empty),
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            )

            else -> PullToRefreshBox(
                modifier = Modifier.fillMaxSize().padding(innerPadding.withoutTopPadding()),
                isRefreshing = state.isRefreshing,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    actions.onRefresh()
                },
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = listTopPadding),
                        isRefreshing = state.isRefreshing,
                        state = pullToRefreshState,
                    )
                },
            ) {
                StoreModuleList(
                    modules = state.modules,
                    listState = listState,
                    topPadding = listTopPadding,
                    bottomPadding = bottomInset,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    onOpenModule = actions.onOpenRepoDetail,
                    confirmDialog = confirmDialog,
                    scope = scope,
                    context = context,
                    onInstallModule = { uri -> actions.onInstallModule(uri) },
                    setPendingDownload = { pendingDownload = it },
                )
            }
        }
    }

    SourcePickerDialog(
        visible = showSourceDialog,
        selected = state.sourceKind,
        onSelect = { kind ->
            showSourceDialog = false
            actions.onSelectSourceKind(kind)
        },
        onDismiss = { showSourceDialog = false },
    )

    RepositoryPickerDialog(
        visible = state.showRepositoryPicker,
        selectedUrl = state.selectedRepositoryUrl,
        repositories = state.repositories,
        loading = state.repositoryPickerLoading,
        onSelect = actions.onSelectRepository,
        onManualInput = actions.onOpenCustomUrlDialog,
        onDismiss = actions.onDismissRepositoryPicker,
    )

    CustomUrlDialog(
        visible = state.showCustomUrlDialog,
        initialUrl = state.customUrl,
        onConfirm = actions.onConfirmCustomUrl,
        onDismiss = actions.onDismissCustomUrlDialog,
    )
}

@Composable
private fun StoreModuleList(
    modules: List<StoreModule>,
    listState: LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    onOpenModule: (StoreModule) -> Unit,
    confirmDialog: ConfirmDialogHandle,
    scope: CoroutineScope,
    context: Context,
    onInstallModule: (Uri) -> Unit,
    setPendingDownload: ((() -> Unit)) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        state = listState,
        overscrollEffect = rememberManagerOverscrollEffect(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = 16.dp + bottomPadding,
        ),
    ) {
        items(
            items = modules,
            key = { module -> module.id },
            contentType = { "module" },
        ) { module ->
            SegmentedItem(index = 0, count = 1) {
                StoreModuleRow(
                    module = module,
                    onOpen = onOpenModule,
                    confirmDialog = confirmDialog,
                    scope = scope,
                    context = context,
                    onInstallModule = onInstallModule,
                    setPendingDownload = setPendingDownload,
                )
            }
        }
    }
}

@Composable
private fun StoreModuleRow(
    module: StoreModule,
    onOpen: (StoreModule) -> Unit,
    confirmDialog: ConfirmDialogHandle,
    scope: CoroutineScope,
    context: Context,
    onInstallModule: (Uri) -> Unit,
    setPendingDownload: ((() -> Unit)) -> Unit,
) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val release = module.latestRelease
    val date = formatReleaseDate(release?.timestamp ?: 0.0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .couiButtonFeedback(interactionSource = interactionSource, enabled = true, list = true)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpen(module)
            }
            .padding(
                start = CouiPageDefaults.rowPadding,
                end = CouiPageDefaults.rowPadding,
                top = CouiPageDefaults.contentPadding,
                bottom = CouiPageDefaults.contentPadding,
            ),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = module.name,
                    style = FolkType.Title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (module.author.isNotBlank()) {
                    Text(
                        text = module.author,
                        style = FolkType.Caption,
                        color = colors.summary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (module.description.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = module.description,
                        style = FolkType.Summary,
                        color = colors.summary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (module.version.isNotBlank() || date.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (module.version.isNotBlank()) {
                            StatusTag(
                                label = module.version,
                                backgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = colors.summary,
                            )
                        }
                        if (date.isNotBlank()) {
                            Text(
                                text = date,
                                style = FolkType.Caption,
                                color = colors.summary,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
            if (release != null) {
                Spacer(Modifier.width(8.dp))
                ModuleDownloadButton(
                    downloadUrl = release.downloadUrl,
                    expectedSize = release.expectedSize,
                    expectedSha256 = release.expectedSha256,
                    fileName = "${module.name}-${release.version}.zip",
                    confirmDialog = confirmDialog,
                    scope = scope,
                    context = context,
                    onInstallModule = onInstallModule,
                    setPendingDownload = setPendingDownload,
                )
            }
        }
    }
}

@Composable
private fun ModuleDownloadButton(
    downloadUrl: String,
    expectedSize: Long?,
    expectedSha256: String?,
    fileName: String,
    confirmDialog: ConfirmDialogHandle,
    scope: CoroutineScope,
    context: Context,
    onInstallModule: (Uri) -> Unit,
    setPendingDownload: ((() -> Unit)) -> Unit,
) {
    var isDownloading by remember(downloadUrl) { mutableStateOf(false) }
    var progress by remember(downloadUrl) { mutableIntStateOf(0) }
    var downloadedUri by remember(downloadUrl) { mutableStateOf<Uri?>(null) }

    val onDownloadClick: () -> Unit = {
        val startText = context.getString(R.string.module_start_downloading, fileName)
        setPendingDownload {
            isDownloading = true
            scope.launch(Dispatchers.IO) {
                download(
                    url = downloadUrl,
                    fileName = fileName,
                    expected = if (expectedSize != null && expectedSha256 != null)
                        me.weishu.kernelsu.data.modulestore.ExpectedFile(expectedSize, expectedSha256) else null,
                    onDownloaded = { uri ->
                        isDownloading = false
                        downloadedUri = uri
                    },
                    onDownloading = { isDownloading = true },
                    onProgress = { value -> scope.launch(Dispatchers.Main) { progress = value } },
                )
                isDownloading = false
            }
        }
        confirmDialog.showConfirm(
            title = context.getString(R.string.module_install),
            content = startText,
        )
    }

    val onInstallClick: () -> Unit = {
        val uri = downloadedUri
        if (uri != null) {
            scope.launch {
                if (isDownloadAvailable(uri)) {
                    onInstallModule(uri)
                } else {
                    downloadedUri = null
                }
            }
        }
    }

    val isDownloaded = downloadedUri != null
    val onClick = if (isDownloaded) onInstallClick else onDownloadClick

    ManagerDownloadButton(onClick = onClick, enabled = !isDownloading) {
        when {
            isDownloading -> CircularWavyProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.size(20.dp),
            )

            isDownloaded -> Icon(
                imageVector = Icons.Outlined.InstallMobile,
                contentDescription = stringResource(R.string.install),
                modifier = Modifier.size(22.dp),
            )

            else -> Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = stringResource(R.string.download),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun RepoMessageState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.summary,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = FolkType.Summary,
            color = colors.summary,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
private fun SourcePickerDialog(
    visible: Boolean,
    selected: StoreSourceKind,
    onSelect: (StoreSourceKind) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        StoreSourceKind.OFFICIAL to R.string.module_repo_source_official,
        StoreSourceKind.CLUSTER to R.string.module_repo_source_cluster,
        StoreSourceKind.CUSTOM to R.string.module_repo_source_custom,
        StoreSourceKind.KERNELSU to R.string.module_repo_source_kernelsu,
    )
    SingleChoiceDialog(
        visible = visible,
        title = stringResource(R.string.module_repo_source),
        items = options.map { (kind, labelRes) ->
            CouiSingleChoiceItem(value = kind, text = stringResource(labelRes))
        },
        selectedValue = selected,
        onItemSelected = onSelect,
        onDismissRequest = onDismiss,
        actionRows = listOf(
            listOf(
                CouiDialogAction(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                ),
            ),
        ),
        dark = CouiTheme.isDark,
    )
}

@Composable
private fun RepositoryPickerDialog(
    visible: Boolean,
    selectedUrl: String,
    repositories: List<StoreRepository>,
    loading: Boolean,
    onSelect: (StoreRepository) -> Unit,
    onManualInput: () -> Unit,
    onDismiss: () -> Unit,
) {
    val loadingVisible = visible && loading && repositories.isEmpty()
    val backdrop = rememberCouiWindowBackdrop()
    val material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
        CouiDialogDefaults.material(CouiTheme.isDark)
    } else {
        null
    }

    CouiLoadingDialog(
        visible = loadingVisible,
        message = stringResource(R.string.processing),
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        material = material,
    )

    SingleChoiceDialog(
        visible = visible && !loadingVisible,
        title = stringResource(R.string.module_repo_pick_repository),
        items = repositories.map { repository ->
            CouiSingleChoiceItem(value = repository, text = repository.name)
        },
        selectedValue = repositories.firstOrNull { it.url == selectedUrl },
        onItemSelected = onSelect,
        onDismissRequest = onDismiss,
        actionRows = listOf(
            listOf(
                CouiDialogAction(
                    text = stringResource(R.string.module_repo_manual_url),
                    onClick = onManualInput,
                ),
                CouiDialogAction(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                ),
            ),
        ),
        message = if (!loading && repositories.isEmpty()) {
            stringResource(R.string.network_offline)
        } else {
            null
        },
        dark = CouiTheme.isDark,
    )
}

@Composable
private fun CustomUrlDialog(
    visible: Boolean,
    initialUrl: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTextFieldState(initialUrl)
    LaunchedEffect(visible) {
        if (visible) state.setTextAndPlaceCursorAtEnd(initialUrl)
    }
    val text = state.text
    val normalized = text.trim().toString()
    val isValid = normalized.startsWith("http://", ignoreCase = true) ||
        normalized.startsWith("https://", ignoreCase = true)
    val backdrop = rememberCouiWindowBackdrop()
    val material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
        CouiDialogDefaults.material(CouiTheme.isDark)
    } else {
        null
    }

    CouiInputDialog(
        state = state,
        onDismissRequest = onDismiss,
        confirmAction = CouiDialogAction(
            text = stringResource(R.string.confirm),
            onClick = { if (isValid) onConfirm(normalized) },
            enabled = isValid,
        ),
        title = stringResource(R.string.module_repo_custom_url),
        placeholder = stringResource(R.string.module_repo_custom_url_hint),
        dismissAction = CouiDialogAction(
            text = stringResource(android.R.string.cancel),
            onClick = onDismiss,
        ),
        backdrop = backdrop,
        material = material,
        visible = visible,
        dark = CouiTheme.isDark,
    )
}

@Composable
fun ModuleRepoDetailScreenCoui(
    module: StoreModuleArg,
    actions: ModuleRepoDetailActions,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingDownload by remember { mutableStateOf<(() -> Unit)?>(null) }
    val confirmDialog = rememberConfirmDialog(onConfirm = { pendingDownload?.invoke() })
    val layoutDirection = LocalLayoutDirection.current

    val tabs = listOf(
        stringResource(R.string.tab_readme),
        stringResource(R.string.tab_releases),
        stringResource(R.string.tab_info),
    )
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val selectTab: (Int) -> Unit = {
        scope.launch {
            pagerState.animateScrollToPage(page = it, animationSpec = PagerNavigationSpringSpec)
        }
    }

    ExpressiveScaffold(
        topBar = {
            val backdrop = requireNotNull(LocalManagerCouiBodyBackdrop.current)
            ManagerCouiCompactHeader(
                backdrop = backdrop,
                title = { Text(module.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TopBarBackButton(onClick = actions.onBack) },
                actions = {},
            ) {
                val tabInsets = Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                )
                SegmentedControl(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(tabInsets)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    labels = tabs,
                    selectedIndex = pagerState.currentPage,
                    onSelected = selectTab,
                    dark = CouiTheme.isDark,
                )
            }
        },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                overscrollEffect = null,
            ) { page ->
                val paddedInnerPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + CompactSearchListSpacing,
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding() +
                        WindowInsets.systemBars.asPaddingValues().calculateBottomPadding() + 16.dp,
                )
                when (page) {
                    0 -> ReadmeTabCoui(
                        description = module.description,
                        innerPadding = paddedInnerPadding,
                    )

                    1 -> ReleasesTabCoui(
                        module = module,
                        innerPadding = paddedInnerPadding,
                        confirmDialog = confirmDialog,
                        scope = scope,
                        context = context,
                        onInstallModule = actions.onInstallModule,
                        setPendingDownload = { pendingDownload = it },
                    )

                    2 -> InfoTabCoui(
                        module = module,
                        innerPadding = paddedInnerPadding,
                        onOpenUrl = actions.onOpenUrl,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadmeTabCoui(
    description: String,
    innerPadding: PaddingValues,
) {
    val layoutDirection = LocalLayoutDirection.current
    LazyDocumentColumn(
        content = description.takeUnless(String::isBlank),
        baseUrl = null,
        state = rememberLazyListState(),
        isMarkdown = true,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            start = innerPadding.calculateStartPadding(layoutDirection),
            end = innerPadding.calculateEndPadding(layoutDirection),
            bottom = innerPadding.calculateBottomPadding(),
        ),
    ) {
        Box(
            modifier = Modifier.fillParentMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (description.isBlank()) {
                Text(
                    text = stringResource(R.string.module_repo_empty),
                    color = CouiPageDefaults.themeColors(CouiTheme.isDark).summary,
                )
            } else {
                LoadingIndicator()
            }
        }
    }
}

@Composable
private fun ReleasesTabCoui(
    module: StoreModuleArg,
    innerPadding: PaddingValues,
    confirmDialog: ConfirmDialogHandle,
    scope: CoroutineScope,
    context: Context,
    onInstallModule: (Uri) -> Unit,
    setPendingDownload: ((() -> Unit)) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val releases = remember(module.releases) { module.releases.sortedByDescending { it.versionCode } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        overscrollEffect = rememberManagerOverscrollEffect(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
            end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
            bottom = innerPadding.calculateBottomPadding(),
        ),
    ) {
        if (releases.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.module_repo_empty),
                        color = colors.summary,
                    )
                }
            }
        } else {
            items(
                items = releases,
                key = { release -> release.versionCode },
                contentType = { "release" },
            ) { release ->
                SegmentedItem(index = 0, count = 1) {
                    SegmentedListItem(
                        headlineContent = {
                            Text(
                                text = release.version.ifBlank { module.version },
                                style = FolkType.Title,
                            )
                        },
                        supportingContent = formatReleaseDate(release.timestamp)
                            .takeIf { it.isNotBlank() }
                            ?.let { date ->
                                {
                                    Text(
                                        text = date,
                                        style = FolkType.Caption,
                                        color = colors.summary,
                                    )
                                }
                            },
                        trailingContent = {
                            ModuleDownloadButton(
                                downloadUrl = release.downloadUrl,
                                expectedSize = release.expectedSize,
                                expectedSha256 = release.expectedSha256,
                                fileName = "${module.name}-${release.version}.zip",
                                confirmDialog = confirmDialog,
                                scope = scope,
                                context = context,
                                onInstallModule = onInstallModule,
                                setPendingDownload = setPendingDownload,
                            )
                        },
                    )
                }
            }
        }
    }
}

private data class InfoRowCoui(
    val label: String,
    val value: String,
    val linkable: Boolean,
)

@Composable
private fun InfoTabCoui(
    module: StoreModuleArg,
    innerPadding: PaddingValues,
    onOpenUrl: (String) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val authorLabel = stringResource(R.string.module_author)
    val licenseLabel = stringResource(R.string.module_repo_license)
    val homepageLabel = stringResource(R.string.module_repo_homepage)
    val sourceLabel = stringResource(R.string.module_repos_source_code)
    val supportLabel = stringResource(R.string.module_repo_support)

    val license = module.license.orEmpty().takeIf { it.isNotBlank() }
    val homepage = module.homepage.orEmpty().takeIf { it.isNotBlank() }
    val source = module.source.orEmpty().takeIf { it.isNotBlank() }
    val support = module.support.orEmpty().takeIf { it.isNotBlank() }

    val rows = buildList {
        if (module.author.isNotBlank()) {
            add(InfoRowCoui(authorLabel, module.author, linkable = false))
        }
        license?.let { add(InfoRowCoui(licenseLabel, it, linkable = false)) }
        homepage?.let { add(InfoRowCoui(homepageLabel, it, linkable = true)) }
        source?.let { add(InfoRowCoui(sourceLabel, it, linkable = true)) }
        support?.let { add(InfoRowCoui(supportLabel, it, linkable = true)) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        overscrollEffect = rememberManagerOverscrollEffect(),
        contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
            end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
            bottom = innerPadding.calculateBottomPadding(),
        ),
    ) {
        if (rows.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.module_repo_empty),
                        color = colors.summary,
                    )
                }
            }
        } else {
            item {
                SegmentedColumn(
                    modifier = Modifier.fillMaxWidth(),
                    content = rows.map { row ->
                        {
                            SegmentedListItem(
                                headlineContent = {
                                    Text(
                                        text = row.label,
                                        style = FolkType.Caption,
                                        color = colors.summary,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = row.value,
                                        style = FolkType.Summary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingContent = if (row.linkable) {
                                    {
                                        ManagerActionButton(
                                            onClick = { onOpenUrl(row.value) },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Link,
                                                contentDescription = stringResource(R.string.module_repo_open),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    },
                )
            }
        }
    }
}
