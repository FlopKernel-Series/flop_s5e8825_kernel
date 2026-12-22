package me.weishu.kernelsu.ui.screen.bannerapi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.LayoutVariant
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.modulebanner.ApiMarketplaceItem
import me.weishu.kernelsu.ui.LocalLayoutVariant
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog
import me.weishu.kernelsu.ui.component.material.SearchAppBar
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.component.material.TonalCard
import me.weishu.kernelsu.ui.component.material.TopBarBackButton
import me.weishu.kernelsu.ui.component.material.rememberSearchAppBarScrollBehavior
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.theme.FolkShape
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.ui.viewmodel.ApiMarketplaceViewModel

@Composable
fun ApiMarketplaceScreen() {
    val navigator = LocalNavigator.current
    val viewModel = viewModel<ApiMarketplaceViewModel>()
    val context = LocalContext.current
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val pullToRefreshState = rememberPullToRefreshState()

    val appliedMessage = stringResource(R.string.api_marketplace_applied)
    val verifyFailedMessage = stringResource(R.string.api_marketplace_verify_failed)

    LaunchedEffect(viewModel.appliedUrl) {
        if (viewModel.appliedUrl != null) {
            snackbarHostState.showSnackbar(appliedMessage)
            viewModel.consumeApplied()
        }
    }
    LaunchedEffect(viewModel.applyError) {
        if (viewModel.applyError != null) {
            snackbarHostState.showSnackbar(verifyFailedMessage)
            viewModel.consumeApplyError()
        }
    }

    if (LocalUiSkin.current == UiSkin.COUI) {
        ApiMarketplaceCoui(viewModel, snackbarHostState)
        return
    }

    var previewItem by remember { mutableStateOf<ApiMarketplaceItem?>(null) }
    var searchText by rememberSaveable { mutableStateOf("") }
    val m3eLayout = LocalLayoutVariant.current == LayoutVariant.M3E
    val topAppBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val searchBarScrollBehavior = rememberSearchAppBarScrollBehavior(topAppBarScrollBehavior)
    val searchResults = remember(viewModel.items, searchText) { viewModel.items.matching(searchText) }

    ExpressiveScaffold(
        topBar = {
            SearchAppBar(
                snackbarHostState = snackbarHostState,
                largeTitle = m3eLayout,
                topSearch = !m3eLayout,
                collapsibleSearch = m3eLayout,
                searchPlaceholder = stringResource(R.string.api_marketplace_search_hint),
                title = { Text(stringResource(R.string.api_marketplace_title)) },
                searchText = searchText,
                onSearchTextChange = { searchText = it },
                onClearClick = { searchText = "" },
                scrollBehavior = if (m3eLayout) searchBarScrollBehavior else null,
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                searchContent = { bottomPadding, _ ->
                    if (searchResults.isEmpty()) {
                        Text(
                            text = stringResource(R.string.api_marketplace_no_matches),
                            style = FolkType.Summary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        ApiMarketplaceList(
                            items = searchResults,
                            applyingUrl = viewModel.applyingUrl,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 24.dp + bottomPadding,
                            ),
                            onPreview = { previewItem = it },
                            onApply = viewModel::apply,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackBarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            val items = viewModel.items
            when {
                viewModel.isLoading && items.isEmpty() -> {
                    LoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                viewModel.errorMessage != null && items.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.api_marketplace_error),
                            style = FolkType.Summary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = viewModel::refresh) {
                            Text(stringResource(R.string.api_marketplace_retry))
                        }
                    }
                }

                items.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.api_marketplace_empty),
                        style = FolkType.Summary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                else -> {
                    PullToRefreshBox(
                        isRefreshing = viewModel.isLoading,
                        onRefresh = viewModel::refresh,
                        state = pullToRefreshState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        ApiMarketplaceList(
                            items = items,
                            applyingUrl = viewModel.applyingUrl,
                            modifier = if (m3eLayout) {
                                Modifier
                                    .fillMaxSize()
                                    .nestedScroll(searchBarScrollBehavior.nestedScrollConnection)
                            } else {
                                Modifier.fillMaxSize()
                            },
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 24.dp,
                            ),
                            onPreview = { previewItem = it },
                            onApply = viewModel::apply,
                        )
                    }
                }
            }
        }
    }

    previewItem?.let { item ->
        FolkAlertDialog(
            title = item.name.ifBlank { item.url },
            onDismissRequest = { previewItem = null },
            confirmText = stringResource(R.string.api_marketplace_apply),
            onConfirm = {
                viewModel.apply(item)
                previewItem = null
            },
            confirmEnabled = viewModel.applyingUrl == null,
            dismissText = stringResource(android.R.string.cancel),
            content = {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data("${item.url}?t=${System.currentTimeMillis()}")
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(FolkShape.Corner16),
                )
                val description = item.localizedDescription()
                if (description.isNotBlank()) {
                    Text(text = description, style = FolkType.Summary)
                }
                Text(
                    text = item.url,
                    style = FolkType.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
    }
}

@Composable
private fun ApiMarketplaceList(
    items: List<ApiMarketplaceItem>,
    applyingUrl: String?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    onPreview: (ApiMarketplaceItem) -> Unit,
    onApply: (ApiMarketplaceItem) -> Unit,
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(13.dp),
        contentPadding = contentPadding,
    ) {
        items(items, key = { it.url }) { item ->
            ApiMarketplaceItemCard(
                item = item,
                isApplying = applyingUrl == item.url,
                onPreview = { onPreview(item) },
                onApply = { onApply(item) },
            )
        }
    }
}

internal fun List<ApiMarketplaceItem>.matching(query: String): List<ApiMarketplaceItem> {
    val text = query.trim()
    if (text.isEmpty()) return this
    return filter {
        it.name.contains(text, ignoreCase = true) ||
            it.url.contains(text, ignoreCase = true) ||
            it.description.contains(text, ignoreCase = true) ||
            it.descriptionEn.contains(text, ignoreCase = true)
    }
}

@Composable
private fun ApiMarketplaceItemCard(
    item: ApiMarketplaceItem,
    isApplying: Boolean,
    onPreview: () -> Unit,
    onApply: () -> Unit,
) {
    val context = LocalContext.current
    TonalCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onPreview,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(item.url).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(72.dp)
                    .height(72.dp)
                    .clip(FolkShape.Corner12),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name.ifBlank { item.url },
                    style = FolkType.Title,
                )
                val description = item.localizedDescription()
                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = FolkType.Summary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(enabled = !isApplying, onClick = onApply) {
                Text(stringResource(R.string.api_marketplace_apply))
            }
        }
    }
}
