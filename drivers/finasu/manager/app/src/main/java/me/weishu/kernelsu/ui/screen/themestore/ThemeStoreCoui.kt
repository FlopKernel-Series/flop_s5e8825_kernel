package me.weishu.kernelsu.ui.screen.themestore

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Tablet
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import java.io.File
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.themestore.DownloadProgress
import me.weishu.kernelsu.data.themestore.DownloadStatus
import me.weishu.kernelsu.data.themestore.LocalTheme
import me.weishu.kernelsu.data.themestore.RemoteTheme
import me.weishu.kernelsu.data.themestore.ThemeStoreMode
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiSingleChoiceItem
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.dialog.SingleChoiceDialog
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import com.itos.coui.segmentbutton.SegmentedControl
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedRadioItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.SegmentedTextField
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton as CouiTopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.viewmodel.ThemeStoreViewModel

@Composable
internal fun ThemeStoreCoui(
    viewModel: ThemeStoreViewModel,
    snackbarHostState: SnackbarHostState,
    onApplyTheme: (LocalTheme) -> Unit,
) {
    val navigator = LocalNavigator.current
    val haptics = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyStaggeredGridState()
    val searchListState = rememberLazyStaggeredGridState()
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)
    val progressMap by viewModel.downloadProgress.collectAsStateWithLifecycle()

    var selectedTheme by remember { mutableStateOf<RemoteTheme?>(null) }
    val detailVisible = remember { mutableStateOf(false) }
    var downloadingTheme by remember { mutableStateOf<RemoteTheme?>(null) }
    val progressVisible = remember { mutableStateOf(false) }
    var completedTheme by remember { mutableStateOf<RemoteTheme?>(null) }
    val filterVisible = remember { mutableStateOf(false) }
    var onboardingDismissed by remember { mutableStateOf(false) }

    val applyFailedMessage = stringResource(R.string.theme_store_apply_failed)
    val downloadFailedMessage = stringResource(R.string.theme_store_download_failed)
    val showOnboarding = !onboardingDismissed && viewModel.themeStoreMode == ThemeStoreMode.UNSET

    val applyLocalTheme: (String) -> Unit = { id ->
        val local = viewModel.localThemes.firstOrNull { it.id == id }
        if (local != null) {
            onApplyTheme(local)
        } else {
            scope.launch { snackbarHostState.showSnackbar(applyFailedMessage) }
        }
    }

    LaunchedEffect(progressMap, downloadingTheme) {
        val downloading = downloadingTheme ?: return@LaunchedEffect
        when (progressMap[downloading.id]?.status) {
            DownloadStatus.COMPLETED -> {
                downloadingTheme = null
                progressVisible.value = false
                completedTheme = downloading
            }

            DownloadStatus.FAILED -> {
                downloadingTheme = null
                progressVisible.value = false
                snackbarHostState.showSnackbar(
                    progressMap[downloading.id]?.errorMessage ?: downloadFailedMessage,
                )
            }

            else -> Unit
        }
    }

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        snackbarHost = { SnackBarHost(hostState = snackbarHostState) },
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.theme_store_title),
                searchText = viewModel.searchQuery,
                onSearchTextChange = viewModel::onSearchQueryChange,
                onClearClick = { viewModel.onSearchQueryChange("") },
                searchPlaceholder = stringResource(R.string.theme_store_search_hint),
                navigationIcon = { CouiTopBarBackButton(onClick = { navigator.pop() }) },
                actions = {
                    if (!viewModel.isCompatMode) {
                        ManagerTopBarButton(onClick = { navigator.push(Route.MyThemes) }) {
                            Icon(
                                Icons.Filled.ColorLens,
                                contentDescription = stringResource(R.string.my_themes_title),
                            )
                        }
                    }
                    ManagerTopBarButton(onClick = { filterVisible.value = true }) {
                        Icon(
                            Icons.Filled.FilterList,
                            contentDescription = stringResource(R.string.theme_store_filter_title),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                isContentScrolled = { listState.canScrollBackward },
                defaultContent = { topPadding, overlayBottomPadding, _ ->
                    ThemeGridCoui(
                        themes = viewModel.themes,
                        localThemes = viewModel.localThemes,
                        gridState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + overlayBottomPadding,
                        ),
                        onSelect = {
                            selectedTheme = it
                            detailVisible.value = true
                        },
                    )
                },
                searchContent = { topPadding, overlayBottomPadding, _ ->
                    ThemeGridCoui(
                        themes = viewModel.themes,
                        localThemes = viewModel.localThemes,
                        gridState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + overlayBottomPadding,
                        ),
                        onSelect = {
                            selectedTheme = it
                            detailVisible.value = true
                        },
                    )
                },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val listTopPadding = innerPadding.calculateTopPadding()
        val showRefreshIndicator = viewModel.isRefreshing && viewModel.themes.isNotEmpty()
        PullToRefreshBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.withoutTopPadding()),
            isRefreshing = showRefreshIndicator,
            onRefresh = {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                viewModel.refresh()
            },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = listTopPadding),
                    isRefreshing = showRefreshIndicator,
                    state = pullToRefreshState,
                )
            },
        ) {
            when {
                viewModel.isRefreshing && viewModel.themes.isEmpty() ->
                    LoadingIndicator(modifier = Modifier.align(Alignment.Center))

                viewModel.errorMessage != null && viewModel.themes.isEmpty() ->
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = viewModel.errorMessage.orEmpty(),
                            color = CouiTheme.colorScheme.onSurfaceVariant,
                            style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                        )
                        Spacer(Modifier.height(12.dp))
                        CouiButton(
                            text = stringResource(R.string.theme_store_retry),
                            onClick = viewModel::refresh,
                        )
                    }

                viewModel.themes.isEmpty() ->
                    EmptyThemesCoui(
                        message = stringResource(R.string.theme_store_empty),
                        modifier = Modifier.fillMaxSize(),
                    )

                else -> ThemeGridCoui(
                    themes = viewModel.themes,
                    localThemes = viewModel.localThemes,
                    gridState = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = listTopPadding,
                        bottom = 16.dp + bottomPadding,
                    ),
                    onSelect = {
                        selectedTheme = it
                        detailVisible.value = true
                    },
                )
            }
        }
    }

    ThemeDetailSheetCoui(
        visible = detailVisible,
        theme = selectedTheme,
        previewModel = selectedTheme?.let { theme ->
            viewModel.localThemes.firstOrNull { it.id == theme.id }?.previewImagePath
                ?.let { File(it) }
                ?.takeIf { it.exists() }
                ?: theme.previewUrl.takeIf { it.isNotBlank() }
        },
        isDownloaded = selectedTheme?.let { viewModel.isThemeDownloaded(it.id) } == true,
        isDownloading = selectedTheme?.let { viewModel.isThemeDownloading(it.id) } == true,
        compatMode = viewModel.isCompatMode,
        onApply = {
            selectedTheme?.id?.let(applyLocalTheme)
            detailVisible.value = false
        },
        onDownload = {
            val detail = selectedTheme
            if (detail != null) {
                if (viewModel.isCompatMode) {
                    runCatching { uriHandler.openUri(detail.downloadUrl) }.onFailure {
                        scope.launch { snackbarHostState.showSnackbar(downloadFailedMessage) }
                    }
                } else {
                    viewModel.startDownload(detail)
                    if (viewModel.isThemeDownloading(detail.id)) {
                        downloadingTheme = detail
                        progressVisible.value = true
                    }
                }
            }
            detailVisible.value = false
        },
        onDismiss = { detailVisible.value = false },
    )

    DownloadProgressSheetCoui(
        visible = progressVisible,
        theme = downloadingTheme,
        progress = downloadingTheme?.let { progressMap[it.id] },
        onCancel = {
            downloadingTheme?.let { viewModel.cancelDownload(it.id) }
            downloadingTheme = null
            progressVisible.value = false
        },
        onPause = {
            val theme = downloadingTheme
            if (theme != null) {
                if (progressMap[theme.id]?.status == DownloadStatus.PAUSED) {
                    viewModel.startDownload(theme)
                } else {
                    viewModel.pauseDownload(theme.id)
                }
            }
        },
    )

    val completed = completedTheme
    CouiDialog(
        visible = completed != null,
        onDismissRequest = { completedTheme = null },
        title = stringResource(R.string.theme_store_download_complete),
        message = stringResource(
            R.string.theme_store_download_complete_message,
            completed?.name.orEmpty(),
        ),
        confirmAction = CouiDialogAction(
            text = stringResource(R.string.theme_store_apply),
            onClick = {
                completed?.id?.let(applyLocalTheme)
                completedTheme = null
            },
        ),
        dismissAction = CouiDialogAction(
            text = stringResource(R.string.theme_store_go_my_themes),
            onClick = {
                completedTheme = null
                navigator.push(Route.MyThemes)
            },
        ),
        dark = CouiTheme.isDark,
    ) {}

    ThemeFilterSheetCoui(
        visible = filterVisible,
        currentAuthor = viewModel.filterAuthor,
        currentSource = viewModel.filterSource,
        currentTypePhone = viewModel.filterTypePhone,
        currentTypeTablet = viewModel.filterTypeTablet,
        onApply = { author, source, phone, tablet ->
            viewModel.updateFilters(author, source, phone, tablet)
            filterVisible.value = false
        },
        onReset = {
            viewModel.updateFilters("", ThemeStoreViewModel.SOURCE_ALL, true, true)
            filterVisible.value = false
        },
        onDismiss = { filterVisible.value = false },
    )

    SingleChoiceDialog(
        visible = showOnboarding,
        title = stringResource(R.string.theme_store_mode_onboarding_title),
        message = stringResource(R.string.theme_store_mode_onboarding_msg),
        items = listOf(
            CouiSingleChoiceItem(
                value = ThemeStoreMode.BUILTIN,
                text = stringResource(R.string.theme_store_mode_builtin),
            ),
            CouiSingleChoiceItem(
                value = ThemeStoreMode.COMPAT,
                text = stringResource(R.string.theme_store_mode_compat),
            ),
        ),
        selectedValue = null,
        onItemSelected = { viewModel.updateThemeStoreMode(it) },
        onDismissRequest = { onboardingDismissed = true },
        actionRows = listOf(
            listOf(
                CouiDialogAction(
                    text = stringResource(R.string.theme_store_cancel),
                    onClick = { onboardingDismissed = true },
                ),
            ),
        ),
        dark = CouiTheme.isDark,
    )
}

@Composable
private fun ThemeGridCoui(
    themes: List<RemoteTheme>,
    localThemes: List<LocalTheme>,
    contentPadding: PaddingValues,
    gridState: LazyStaggeredGridState,
    onSelect: (RemoteTheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (themes.isEmpty()) {
        EmptyThemesCoui(
            message = stringResource(R.string.theme_store_empty),
            modifier = Modifier.fillMaxSize(),
        )
        return
    }
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(128.dp),
        modifier = modifier.fillMaxSize(),
        state = gridState,
        contentPadding = contentPadding,
        verticalItemSpacing = 12.dp,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(themes, key = { it.id }) { theme ->
            val local = localThemes.firstOrNull { it.id == theme.id }
            ThemePreviewCardCoui(
                name = theme.name,
                model = local?.previewImagePath
                    ?.let { File(it) }
                    ?.takeIf { it.exists() }
                    ?: theme.previewUrl.takeIf { it.isNotBlank() },
                onClick = { onSelect(theme) },
            )
        }
    }
}

@Composable
private fun ThemeDetailSheetCoui(
    visible: MutableState<Boolean>,
    theme: RemoteTheme?,
    previewModel: Any?,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    compatMode: Boolean,
    onApply: () -> Unit,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(
                text = theme?.name.orEmpty(),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(R.string.theme_store_cancel),
        ),
        trailingButton = when {
            isDownloaded -> CouiSheetButton(
                onClick = onApply,
                label = stringResource(R.string.theme_store_apply),
            )

            isDownloading -> CouiSheetButton(
                onClick = {},
                label = stringResource(R.string.theme_store_download),
                enabled = false,
            )

            else -> CouiSheetButton(
                onClick = onDownload,
                label = stringResource(R.string.theme_store_download),
            )
        },
    ) {
        val item = theme ?: return@BottomSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 16.dp),
        ) {
            if (previewModel != null) {
                ThemePreviewImageCoui(
                    model = previewModel,
                    contentDescription = item.name,
                )
                Spacer(Modifier.height(12.dp))
            }
            Text(
                text = stringResource(R.string.theme_store_author, item.author),
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            )
            if (item.version.isNotBlank()) {
                Text(
                    text = stringResource(R.string.theme_store_version, item.version),
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
            Text(
                text = stringResource(R.string.theme_store_source_value, item.source),
                color = CouiTheme.colorScheme.onSurfaceVariant,
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            )
            if (item.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = item.description,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
            if (compatMode && !isDownloaded) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.theme_store_mode_compat_hint),
                    color = CouiTheme.colorScheme.accent,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
        }
    }
}

@Composable
private fun DownloadProgressSheetCoui(
    visible: MutableState<Boolean>,
    theme: RemoteTheme?,
    progress: DownloadProgress?,
    onCancel: () -> Unit,
    onPause: () -> Unit,
) {
    val context = LocalContext.current
    val fraction = progress?.overallProgress ?: 0f
    val fileFraction = progress?.fileProgress ?: 0f
    val imageFraction = progress?.imageProgress ?: 0f
    val paused = progress?.status == DownloadStatus.PAUSED
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        label = "DownloadProgress",
    )
    BottomSheet(
        visible = visible,
        onDismissRequest = {},
        scrollableContent = false,
        titleContent = {
            Text(
                text = stringResource(R.string.theme_download_title),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onCancel,
            label = stringResource(R.string.theme_store_cancel),
        ),
        trailingButton = CouiSheetButton(
            onClick = onPause,
            label = stringResource(
                if (paused) R.string.theme_download_resume else R.string.theme_download_pause,
            ),
            enabled = paused || progress?.status == DownloadStatus.DOWNLOADING,
        ),
    ) {
        val item = theme ?: return@BottomSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(item.previewUrl)
                        .crossfade(true)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .build(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CouiPageDefaults.shape),
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = item.name,
                        style = rememberCouiTextStyle(CouiTextKind.ItemTitle),
                    )
                    Text(
                        text = item.author,
                        color = CouiTheme.colorScheme.onSurfaceVariant,
                        style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.theme_download_progress, (fraction * 100).toInt()),
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CouiTheme.colorScheme.container),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFraction)
                        .clip(RoundedCornerShape(50))
                        .background(CouiTheme.colorScheme.accent),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.theme_download_file, (fileFraction * 100).toInt()),
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
                Text(
                    text = stringResource(R.string.theme_download_image, (imageFraction * 100).toInt()),
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
            if (paused) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.theme_download_paused),
                    color = CouiTheme.colorScheme.accent,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
            if (progress?.errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = progress.errorMessage,
                    color = CouiTheme.colorScheme.accent,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
        }
    }
}

@Composable
private fun ThemeFilterSheetCoui(
    visible: MutableState<Boolean>,
    currentAuthor: String,
    currentSource: String,
    currentTypePhone: Boolean,
    currentTypeTablet: Boolean,
    onApply: (String, String, Boolean, Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var author by remember { mutableStateOf(currentAuthor) }
    var source by remember { mutableStateOf(currentSource) }
    var phone by remember { mutableStateOf(currentTypePhone) }
    var tablet by remember { mutableStateOf(currentTypeTablet) }
    LaunchedEffect(visible.value) {
        if (visible.value) {
            author = currentAuthor
            source = currentSource
            phone = currentTypePhone
            tablet = currentTypeTablet
        }
    }
    val sources = listOf(
        ThemeStoreViewModel.SOURCE_ALL to stringResource(R.string.theme_store_filter_all),
        ThemeStoreViewModel.SOURCE_OFFICIAL to stringResource(R.string.theme_source_official),
        ThemeStoreViewModel.SOURCE_THIRD_PARTY to stringResource(R.string.theme_source_third_party),
    )
    val sourceTitle = stringResource(R.string.theme_store_filter_source)
    val typeTitle = stringResource(R.string.theme_store_filter_type)
    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(
                text = stringResource(R.string.theme_store_filter_title),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onReset,
            label = stringResource(R.string.theme_store_filter_reset),
        ),
        trailingButton = CouiSheetButton(
            onClick = { onApply(author, source, phone, tablet) },
            label = stringResource(R.string.theme_store_filter_apply),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SegmentedColumn {
                item {
                    SegmentedTextField(
                        value = author,
                        onValueChange = { author = it },
                        singleLine = true,
                        textStyle = rememberCouiTextStyle(CouiTextKind.ItemTitle),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.theme_store_filter_author),
                                style = rememberCouiTextStyle(CouiTextKind.ItemTitle),
                                color = CouiTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        leadingContent = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    )
                }
            }
            Column {
                Text(
                    text = sourceTitle,
                    modifier = Modifier.padding(start = 4.dp),
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                    style = rememberCouiTextStyle(CouiTextKind.GroupTitle),
                )
                Spacer(Modifier.height(8.dp))
                SegmentedControl(
                    modifier = Modifier.fillMaxWidth(),
                    labels = sources.map { it.second },
                    selectedIndex = sources.indexOfFirst { it.first == source }.coerceAtLeast(0),
                    onSelected = { source = sources[it].first },
                    dark = CouiTheme.isDark,
                )
            }
            SegmentedColumn(title = typeTitle) {
                item {
                    SegmentedSwitchItem(
                        icon = Icons.Filled.Smartphone,
                        title = stringResource(R.string.theme_type_phone),
                        checked = phone,
                        onCheckedChange = { phone = it },
                    )
                }
                item {
                    SegmentedSwitchItem(
                        icon = Icons.Filled.Tablet,
                        title = stringResource(R.string.theme_type_tablet),
                        checked = tablet,
                        onCheckedChange = { tablet = it },
                    )
                }
            }
        }
    }
}
