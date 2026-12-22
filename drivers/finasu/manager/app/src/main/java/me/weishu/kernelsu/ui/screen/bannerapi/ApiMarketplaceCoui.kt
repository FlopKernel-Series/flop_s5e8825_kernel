package me.weishu.kernelsu.ui.screen.bannerapi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.modulebanner.ApiMarketplaceItem
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.SearchAppBar
import me.weishu.kernelsu.ui.component.coui.SegmentedItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton as CouiTopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.coui.withoutTopPadding
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.viewmodel.ApiMarketplaceViewModel

@Composable
internal fun ApiMarketplaceCoui(
    viewModel: ApiMarketplaceViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val navigator = LocalNavigator.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = rememberManagerTopBarScrollBehavior(sharedSearchSurface = true)
    var searchText by rememberSaveable { mutableStateOf("") }
    var previewItem by remember { mutableStateOf<ApiMarketplaceItem?>(null) }
    val previewVisible = remember { mutableStateOf(false) }

    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val searchResults = remember(viewModel.items, searchText) { viewModel.items.matching(searchText) }
    val noMatches = stringResource(R.string.api_marketplace_no_matches)

    ApiPreviewSheetCoui(
        visible = previewVisible,
        item = previewItem,
        applying = viewModel.applyingUrl != null,
        onApply = {
            previewItem?.let(viewModel::apply)
            previewVisible.value = false
        },
        onDismiss = { previewVisible.value = false },
    )

    ExpressiveScaffold(
        topBarScrollBehavior = scrollBehavior,
        snackbarHost = { SnackBarHost(hostState = snackbarHostState) },
        topBar = {
            SearchAppBar(
                title = stringResource(R.string.api_marketplace_title),
                searchText = searchText,
                onSearchTextChange = { searchText = it },
                onClearClick = { searchText = "" },
                searchPlaceholder = stringResource(R.string.api_marketplace_search_hint),
                navigationIcon = { CouiTopBarBackButton(onClick = { navigator.pop() }) },
                scrollBehavior = scrollBehavior,
                isContentScrolled = { listState.canScrollBackward },
                defaultContent = { topPadding, overlayBottomPadding, _ ->
                    ApiMarketplaceListCoui(
                        items = viewModel.items,
                        applyingUrl = viewModel.applyingUrl,
                        listState = searchListState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            bottom = 16.dp + overlayBottomPadding,
                        ),
                        onPreview = {
                            previewItem = it
                            previewVisible.value = true
                        },
                        onApply = viewModel::apply,
                    )
                },
                searchContent = { topPadding, overlayBottomPadding, _ ->
                    LaunchedEffect(searchText) { searchListState.scrollToItem(0) }
                    if (searchResults.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(top = topPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = noMatches,
                                modifier = Modifier.padding(24.dp),
                                color = CouiTheme.colorScheme.onSurfaceVariant,
                                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        ApiMarketplaceListCoui(
                            items = searchResults,
                            applyingUrl = viewModel.applyingUrl,
                            listState = searchListState,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = topPadding,
                                bottom = 16.dp + overlayBottomPadding,
                            ),
                            onPreview = {
                                previewItem = it
                                previewVisible.value = true
                            },
                            onApply = viewModel::apply,
                        )
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val listTopPadding = innerPadding.calculateTopPadding()
        val showRefreshIndicator = viewModel.isLoading && viewModel.items.isNotEmpty()
        PullToRefreshBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.withoutTopPadding()),
            isRefreshing = showRefreshIndicator,
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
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
                viewModel.isLoading && viewModel.items.isEmpty() -> {
                    LoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                viewModel.errorMessage != null && viewModel.items.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.api_marketplace_error),
                            color = CouiTheme.colorScheme.onSurfaceVariant,
                            style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        CouiButton(
                            text = stringResource(R.string.api_marketplace_retry),
                            onClick = viewModel::refresh,
                        )
                    }
                }

                viewModel.items.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.api_marketplace_empty),
                        modifier = Modifier.align(Alignment.Center),
                        color = CouiTheme.colorScheme.onSurfaceVariant,
                        style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                    )
                }

                else -> {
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
                        itemsIndexed(viewModel.items, key = { _, item -> item.url }) { index, item ->
                            ApiMarketplaceRowCoui(
                                item = item,
                                index = index,
                                count = viewModel.items.size,
                                applying = viewModel.applyingUrl == item.url,
                                onPreview = {
                                    previewItem = item
                                    previewVisible.value = true
                                },
                                onApply = { viewModel.apply(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiMarketplaceListCoui(
    items: List<ApiMarketplaceItem>,
    applyingUrl: String?,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onPreview: (ApiMarketplaceItem) -> Unit,
    onApply: (ApiMarketplaceItem) -> Unit,
) {
    LazyColumn(
        state = listState,
        overscrollEffect = rememberManagerOverscrollEffect(),
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        contentPadding = contentPadding,
    ) {
        itemsIndexed(items, key = { _, item -> item.url }) { index, item ->
            ApiMarketplaceRowCoui(
                item = item,
                index = index,
                count = items.size,
                applying = applyingUrl == item.url,
                onPreview = { onPreview(item) },
                onApply = { onApply(item) },
            )
        }
    }
}

@Composable
private fun ApiMarketplaceRowCoui(
    item: ApiMarketplaceItem,
    index: Int,
    count: Int,
    applying: Boolean,
    onPreview: () -> Unit,
    onApply: () -> Unit,
) {
    val context = LocalContext.current
    SegmentedItem(index = index, count = count) {
        Column {
            if (index > 0) {
                CouiDivider(startIndent = CouiPageDefaults.rowPadding)
            }
            SegmentedListItem(
                onClick = onPreview,
                leadingContent = {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(item.url).crossfade(true).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                },
                headlineContent = {
                    Text(
                        text = item.name.ifBlank { item.url },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = item.localizedDescription().takeIf { it.isNotBlank() }?.let { description ->
                    {
                        Text(
                            text = description,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                trailingContent = {
                    CouiButton(
                        text = stringResource(R.string.api_marketplace_apply),
                        onClick = onApply,
                        enabled = !applying,
                        style = CouiButtonStyle.Secondary,
                    )
                },
            )
        }
    }
}

@Composable
private fun ApiPreviewSheetCoui(
    visible: MutableState<Boolean>,
    item: ApiMarketplaceItem?,
    applying: Boolean,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val summaryStyle = rememberCouiTextStyle(CouiTextKind.ItemSummary)
    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(
                text = item?.name?.ifBlank { item.url }.orEmpty(),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(R.string.close),
        ),
        trailingButton = CouiSheetButton(
            onClick = onApply,
            label = stringResource(R.string.api_marketplace_apply),
            enabled = item != null && !applying,
        ),
    ) {
        if (item != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 16.dp),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(item.url)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(CouiPageDefaults.shape),
                )
                val description = item.localizedDescription()
                if (description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = description, style = summaryStyle)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = item.url,
                    style = summaryStyle,
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
