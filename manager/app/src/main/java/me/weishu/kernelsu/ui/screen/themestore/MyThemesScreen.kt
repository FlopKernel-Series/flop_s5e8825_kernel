package me.weishu.kernelsu.ui.screen.themestore

import android.net.Uri
import me.weishu.kernelsu.ui.component.rememberThemeImportRequest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.LayoutVariant
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.data.themestore.LocalTheme
import me.weishu.kernelsu.ui.LocalLayoutVariant
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog
import me.weishu.kernelsu.ui.component.material.SearchAppBar
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.component.material.TopBarBackButton
import me.weishu.kernelsu.ui.component.material.rememberSearchAppBarScrollBehavior
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.ui.viewmodel.ThemeStoreViewModel

/**
 * The local theme library: everything already downloaded into app storage, each entry applyable
 * with a tap and removable with a long press. Applying goes through
 * [ThemeStoreViewModel.applyTheme], i.e. the same `.fpt` importer the rest of the app uses.
 */
@Composable
fun MyThemesScreen() {
    val navigator = LocalNavigator.current
    val viewModel = viewModel<ThemeStoreViewModel>()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val m3eLayout = LocalLayoutVariant.current == LayoutVariant.M3E
    val searchBarScrollBehavior = rememberSearchAppBarScrollBehavior(scrollBehavior)
    val gridState = rememberLazyStaggeredGridState()

    val appliedMessage = stringResource(R.string.theme_store_applied)
    val applyFailedMessage = stringResource(R.string.theme_store_apply_failed)
    val requestImport = rememberThemeImportRequest { result ->
        scope.launch { snackbarHostState.showSnackbar(if (result.isSuccess) appliedMessage else
            "$applyFailedMessage: ${result.exceptionOrNull()?.message.orEmpty()}") }
    }

    if (LocalUiSkin.current == UiSkin.COUI) {
        MyThemesCoui(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
            onApplyTheme = { theme -> requestImport(Uri.fromFile(File(theme.localPath))) },
        )
        return
    }

    var selectedTheme by remember { mutableStateOf<LocalTheme?>(null) }
    var deleteTheme by remember { mutableStateOf<LocalTheme?>(null) }

    ExpressiveScaffold(
        topBar = {
            SearchAppBar(
                snackbarHostState = snackbarHostState,
                largeTitle = m3eLayout,
                topSearch = !m3eLayout,
                collapsibleSearch = m3eLayout,
                searchPlaceholder = stringResource(R.string.my_themes_search_hint),
                title = { Text(stringResource(R.string.my_themes_title)) },
                searchText = viewModel.localSearchQuery,
                onSearchTextChange = viewModel::onLocalSearchQueryChange,
                onClearClick = { viewModel.onLocalSearchQueryChange("") },
                scrollBehavior = if (m3eLayout) searchBarScrollBehavior else null,
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                searchContent = { bottomPadding, _ ->
                    MyThemeResults(
                        themes = viewModel.filteredLocalThemes,
                        contentPadding = searchContentPadding(bottomPadding),
                        onSelect = { selectedTheme = it },
                        onDelete = { deleteTheme = it },
                    )
                },
                defaultContent = { bottomPadding, _ ->
                    MyThemeResults(
                        themes = viewModel.filteredLocalThemes,
                        contentPadding = searchContentPadding(bottomPadding),
                        onSelect = { selectedTheme = it },
                        onDelete = { deleteTheme = it },
                    )
                },
            )
        },
        snackbarHost = { SnackBarHost(hostState = snackbarHostState) },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            if (viewModel.filteredLocalThemes.isEmpty()) {
                EmptyThemes(
                    message = stringResource(
                        if (viewModel.localThemes.isEmpty()) R.string.my_themes_empty
                        else R.string.theme_store_empty,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PullToRefreshBox(
                    modifier = Modifier.fillMaxSize(),
                    isRefreshing = viewModel.isRefreshingLocal,
                    onRefresh = { viewModel.loadLocalThemes() },
                    state = pullToRefreshState,
                    indicator = {
                        PullToRefreshDefaults.LoadingIndicator(
                            modifier = Modifier.align(Alignment.TopCenter),
                            isRefreshing = viewModel.isRefreshingLocal,
                            state = pullToRefreshState,
                        )
                    },
                ) {
                    MyThemeResults(
                        themes = viewModel.filteredLocalThemes,
                        contentPadding = PaddingValues(16.dp),
                        modifier = if (m3eLayout) {
                            Modifier
                                .fillMaxSize()
                                .nestedScroll(searchBarScrollBehavior.nestedScrollConnection)
                        } else {
                            Modifier.fillMaxSize()
                        },
                        gridState = gridState,
                        onSelect = { selectedTheme = it },
                        onDelete = { deleteTheme = it },
                    )
                }
            }
        }
    }

    val detail = selectedTheme
    if (detail != null) {
        FolkAlertDialog(
            title = detail.name,
            onDismissRequest = { selectedTheme = null },
            confirmText = stringResource(R.string.theme_store_apply),
            onConfirm = {
                scope.launch {
                    requestImport(Uri.fromFile(File(detail.localPath)))
                }
                selectedTheme = null
            },
            dismissText = stringResource(R.string.theme_store_cancel),
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.theme_store_author, detail.author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (detail.version.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.theme_store_version, detail.version),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (detail.description.isNotBlank()) {
                    Text(detail.description, style = MaterialTheme.typography.bodyMedium)
                }
            },
        )
    }

    val toDelete = deleteTheme
    if (toDelete != null) {
        FolkAlertDialog(
            title = stringResource(R.string.my_themes_delete_title),
            onDismissRequest = { deleteTheme = null },
            message = stringResource(R.string.my_themes_delete_message, toDelete.name),
            confirmText = stringResource(R.string.my_themes_delete),
            onConfirm = {
                viewModel.deleteTheme(toDelete)
                deleteTheme = null
            },
            destructive = true,
            dismissText = stringResource(R.string.theme_store_cancel),
        )
    }
}

@Composable
private fun MyThemeResults(
    themes: List<LocalTheme>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    onSelect: (LocalTheme) -> Unit,
    onDelete: (LocalTheme) -> Unit,
) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(128.dp),
        modifier = modifier.fillMaxSize(),
        state = gridState,
        contentPadding = contentPadding,
        verticalItemSpacing = 12.dp,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(themes, key = { it.id }) { theme ->
            ThemePreviewCard(
                name = theme.name,
                model = File(theme.previewImagePath).takeIf { it.exists() }
                    ?: theme.previewUrl.takeIf { it.isNotBlank() },
                onClick = { onSelect(theme) },
                onLongClick = { onDelete(theme) },
            )
        }
    }
}
