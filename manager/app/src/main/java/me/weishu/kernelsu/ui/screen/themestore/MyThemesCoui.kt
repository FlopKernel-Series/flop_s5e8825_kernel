package me.weishu.kernelsu.ui.screen.themestore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.io.File
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.themestore.LocalTheme
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton as CouiTopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.viewmodel.ThemeStoreViewModel

@Composable
internal fun MyThemesCoui(
    viewModel: ThemeStoreViewModel,
    snackbarHostState: SnackbarHostState,
    onApplyTheme: (LocalTheme) -> Unit,
) {
    val navigator = LocalNavigator.current
    val haptics = LocalHapticFeedback.current
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyStaggeredGridState()
    val searchListState = rememberLazyStaggeredGridState()
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)

    var selectedTheme by remember { mutableStateOf<LocalTheme?>(null) }
    val detailVisible = remember { mutableStateOf(false) }
    var deleteTheme by remember { mutableStateOf<LocalTheme?>(null) }

    val emptyMessage = stringResource(
        if (viewModel.localThemes.isEmpty()) R.string.my_themes_empty else R.string.theme_store_empty,
    )

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        snackbarHost = { SnackBarHost(hostState = snackbarHostState) },
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.my_themes_title),
                searchText = viewModel.localSearchQuery,
                onSearchTextChange = viewModel::onLocalSearchQueryChange,
                onClearClick = { viewModel.onLocalSearchQueryChange("") },
                searchPlaceholder = stringResource(R.string.my_themes_search_hint),
                navigationIcon = { CouiTopBarBackButton(onClick = { navigator.pop() }) },
                scrollBehavior = scrollBehavior,
                isContentScrolled = { listState.canScrollBackward },
                defaultContent = { topPadding, overlayBottomPadding, _ ->
                    MyThemesGridCoui(
                        themes = viewModel.filteredLocalThemes,
                        gridState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + overlayBottomPadding,
                        ),
                        emptyMessage = emptyMessage,
                        onSelect = {
                            selectedTheme = it
                            detailVisible.value = true
                        },
                        onDelete = { deleteTheme = it },
                    )
                },
                searchContent = { topPadding, overlayBottomPadding, _ ->
                    MyThemesGridCoui(
                        themes = viewModel.filteredLocalThemes,
                        gridState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + overlayBottomPadding,
                        ),
                        emptyMessage = emptyMessage,
                        onSelect = {
                            selectedTheme = it
                            detailVisible.value = true
                        },
                        onDelete = { deleteTheme = it },
                    )
                },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val listTopPadding = innerPadding.calculateTopPadding()
        if (viewModel.filteredLocalThemes.isEmpty()) {
            EmptyThemesCoui(
                message = emptyMessage,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        } else {
            PullToRefreshBox(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding.withoutTopPadding()),
                isRefreshing = viewModel.isRefreshingLocal,
                onRefresh = {
                    haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    viewModel.loadLocalThemes()
                },
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = listTopPadding),
                        isRefreshing = viewModel.isRefreshingLocal,
                        state = pullToRefreshState,
                    )
                },
            ) {
                MyThemesGridCoui(
                    themes = viewModel.filteredLocalThemes,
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
                    emptyMessage = emptyMessage,
                    onSelect = {
                        selectedTheme = it
                        detailVisible.value = true
                    },
                    onDelete = { deleteTheme = it },
                )
            }
        }
    }

    MyThemeDetailSheetCoui(
        visible = detailVisible,
        theme = selectedTheme,
        previewModel = selectedTheme?.let { theme ->
            File(theme.previewImagePath).takeIf { it.exists() }
                ?: theme.previewUrl.takeIf { it.isNotBlank() }
        },
        onApply = {
            selectedTheme?.let(onApplyTheme)
            detailVisible.value = false
        },
        onDismiss = { detailVisible.value = false },
    )

    val toDelete = deleteTheme
    CouiDialog(
        visible = toDelete != null,
        onDismissRequest = { deleteTheme = null },
        title = stringResource(R.string.my_themes_delete_title),
        message = stringResource(R.string.my_themes_delete_message, toDelete?.name.orEmpty()),
        confirmAction = CouiDialogAction(
            text = stringResource(R.string.my_themes_delete),
            onClick = {
                toDelete?.let(viewModel::deleteTheme)
                deleteTheme = null
            },
        ),
        dismissAction = CouiDialogAction(
            text = stringResource(R.string.theme_store_cancel),
            onClick = { deleteTheme = null },
        ),
        dark = CouiTheme.isDark,
    ) {}
}

@Composable
private fun MyThemesGridCoui(
    themes: List<LocalTheme>,
    contentPadding: PaddingValues,
    gridState: LazyStaggeredGridState,
    emptyMessage: String,
    onSelect: (LocalTheme) -> Unit,
    onDelete: (LocalTheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (themes.isEmpty()) {
        EmptyThemesCoui(
            message = emptyMessage,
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
            ThemePreviewCardCoui(
                name = theme.name,
                model = File(theme.previewImagePath).takeIf { it.exists() }
                    ?: theme.previewUrl.takeIf { it.isNotBlank() },
                onClick = { onSelect(theme) },
                onLongClick = { onDelete(theme) },
            )
        }
    }
}

@Composable
private fun MyThemeDetailSheetCoui(
    visible: MutableState<Boolean>,
    theme: LocalTheme?,
    previewModel: Any?,
    onApply: () -> Unit,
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
        trailingButton = CouiSheetButton(
            onClick = onApply,
            label = stringResource(R.string.theme_store_apply),
        ),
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
            if (item.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = item.description,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
        }
    }
}
