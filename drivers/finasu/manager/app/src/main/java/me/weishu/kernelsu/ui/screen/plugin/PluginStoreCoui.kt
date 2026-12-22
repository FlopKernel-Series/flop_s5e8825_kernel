package me.weishu.kernelsu.ui.screen.plugin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.pluginstore.StorePlugin
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerDownloadButton
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.SegmentedItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.theme.FolkType

@Composable
fun PluginStoreScreenCoui(
    uiState: PluginStoreUiState,
    actions: PluginStoreActions,
) {
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)

    LaunchedEffect(uiState.error) {
        val message = uiState.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        actions.onErrorShown()
    }

    LaunchedEffect(uiState.notice, uiState.noticeArg) {
        val notice = uiState.notice ?: return@LaunchedEffect
        val arg = uiState.noticeArg
        val message = if (arg == null) resources.getString(notice) else resources.getString(notice, arg)
        snackbarHostState.showSnackbar(message)
        actions.onNoticeShown()
    }

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.plugin_store),
                searchText = uiState.searchText,
                onSearchTextChange = actions.onSearchTextChange,
                onClearClick = actions.onClearSearch,
                searchPlaceholder = stringResource(R.string.plugin_search_hint),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarBackButton(onClick = actions.onBack) },
                searchContent = { topPadding, bottomPadding, closeSearch ->
                    if (uiState.searchResults.isEmpty()) {
                        StoreMessageStateCoui(
                            icon = Icons.Outlined.SearchOff,
                            title = stringResource(R.string.plugin_store_no_matches),
                        )
                    } else {
                        StorePluginListCoui(
                            plugins = uiState.searchResults,
                            installing = uiState.installing,
                            listState = searchListState,
                            topPadding = topPadding,
                            bottomPadding = bottomPadding,
                            onInstall = {
                                closeSearch()
                                actions.onInstall(it)
                            },
                        )
                    }
                },
            )
        },
        snackbarHost = {
            SnackBarHost(hostState = snackbarHostState)
        },
        contentWindowInsets = WindowInsets.systemBars
            .add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val listTopPadding = innerPadding.calculateTopPadding()
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        when {
            uiState.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                LoadingIndicator()
            }

            uiState.error != null && uiState.plugins.isEmpty() -> StoreMessageStateCoui(
                icon = Icons.Outlined.CloudOff,
                title = uiState.error,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            )

            else -> PullToRefreshBox(
                modifier = Modifier.fillMaxSize().padding(innerPadding.withoutTopPadding()),
                isRefreshing = uiState.isRefreshing,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    actions.onRefresh()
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
                StorePluginListCoui(
                    plugins = uiState.plugins,
                    installing = uiState.installing,
                    listState = listState,
                    topPadding = listTopPadding,
                    bottomPadding = bottomInset,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    onInstall = actions.onInstall,
                )
            }
        }
    }
}

@Composable
private fun StorePluginListCoui(
    plugins: List<StorePlugin>,
    installing: Set<String>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    onInstall: (StorePlugin) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    LazyColumn(
        state = listState,
        modifier = modifier,
        overscrollEffect = rememberManagerOverscrollEffect(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = 16.dp + bottomPadding,
        ),
    ) {
        if (plugins.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.plugin_store_empty),
                        style = FolkType.Summary,
                        color = colors.summary,
                    )
                }
            }
        }
        items(
            items = plugins,
            key = { plugin -> plugin.downloadUrl },
            contentType = { "store-plugin" },
        ) { entry ->
            SegmentedItem(index = 0, count = 1) {
                StorePluginRowCoui(
                    plugin = entry,
                    installing = entry.name in installing,
                    onInstall = { onInstall(entry) },
                )
            }
        }
    }
}

@Composable
private fun StorePluginRowCoui(
    plugin: StorePlugin,
    installing: Boolean,
    onInstall: () -> Unit,
) {
    SegmentedListItem(
        headlineContent = {
            Text(
                text = plugin.name,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Column {
                if (plugin.version.isNotBlank()) {
                    Text(plugin.version)
                }
                if (plugin.description.isNotBlank()) {
                    Text(
                        text = plugin.description,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        trailingContent = {
            ManagerDownloadButton(onClick = onInstall, enabled = !installing) {
                if (installing) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = stringResource(R.string.install),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        },
    )
}

@Composable
private fun StoreMessageStateCoui(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = colors.summary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = FolkType.Summary,
                color = colors.summary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
