package me.weishu.kernelsu.ui.screen.wallpaper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import com.itos.coui.segmentbutton.SegmentedControl
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.viewmodel.WallpaperGalleryUiState
import me.weishu.kernelsu.ui.viewmodel.WallpaperGalleryViewModel
import me.weishu.kernelsu.wallpaper.gallery.WallpaperDevice
import me.weishu.kernelsu.wallpaper.gallery.WallpaperItem

@Composable
internal fun WallpaperGalleryCoui(
    state: WallpaperGalleryUiState,
    viewModel: WallpaperGalleryViewModel,
    layoutIndex: Int,
    onLayoutIndexChange: (Int) -> Unit,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onDownload: (WallpaperItem) -> Unit,
) {
    var preview by remember { mutableStateOf<WallpaperItem?>(null) }
    val previewVisible = remember { mutableStateOf(false) }
    val showDisplayOptions = remember { mutableStateOf(false) }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    GalleryDisplaySheetCoui(
        visible = showDisplayOptions,
        device = state.device,
        layoutIndex = layoutIndex,
        onDeviceSelected = viewModel::selectDevice,
        onLayoutSelected = onLayoutIndexChange,
        onDismiss = { showDisplayOptions.value = false },
    )
    GalleryPreviewSheetCoui(
        visible = previewVisible,
        item = preview,
        onDownload = { item ->
            onDownload(item)
            previewVisible.value = false
        },
        onDismiss = { previewVisible.value = false },
    )

    ManagerPageScaffold(
        title = stringResource(R.string.settings_wallpaper_gallery),
        compact = true,
        navigationIcon = { TopBarBackButton(onClick = onBack) },
        actions = {
            ManagerTopBarButton(onClick = { showDisplayOptions.value = true }) {
                Icon(Icons.Outlined.Tune, stringResource(R.string.wallpaper_gallery_display_options))
            }
        },
        snackbarHost = { SnackBarHost(hostState = snackbarHostState) },
    ) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = {
                    preview = null
                    viewModel.refresh()
                },
                state = rememberPullToRefreshState(),
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                when {
                    state.loading && state.items.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        GalleryLoadingCoui(stringResource(R.string.wallpaper_gallery_loading))
                    }

                    state.items.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        GalleryEmptyCoui(
                            title = state.error ?: stringResource(R.string.wallpaper_gallery_empty),
                            retryLabel = stringResource(R.string.wallpaper_gallery_retry),
                            onRetry = viewModel::retry,
                        )
                    }

                    layoutIndex == 0 -> WallpaperWaterfall(
                        items = state.items,
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = 16.dp + bottomInset,
                        ),
                        onTap = {
                            preview = it
                            previewVisible.value = true
                        },
                        onLoadMore = viewModel::loadMore,
                        onImageSize = viewModel::recordImageSize,
                    )

                    else -> WallpaperStack(
                        items = state.items,
                        onTap = {
                            preview = it
                            previewVisible.value = true
                        },
                        onLoadMore = viewModel::loadMore,
                        onImageSize = viewModel::recordImageSize,
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryLoadingCoui(text: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LoadingIndicator()
        Text(
            text = text,
            color = CouiTheme.colorScheme.onSurfaceVariant,
            style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
        )
    }
}

@Composable
private fun GalleryEmptyCoui(title: String, retryLabel: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(horizontal = 24.dp),
    ) {
        Text(
            text = title,
            color = CouiTheme.colorScheme.onSurfaceVariant,
            style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            textAlign = TextAlign.Center,
        )
        CouiButton(text = retryLabel, onClick = onRetry)
    }
}

@Composable
private fun GalleryDisplaySheetCoui(
    visible: MutableState<Boolean>,
    device: WallpaperDevice,
    layoutIndex: Int,
    onDeviceSelected: (WallpaperDevice) -> Unit,
    onLayoutSelected: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val devices = WallpaperDevice.entries
    val layoutLabels = listOf(
        stringResource(R.string.wallpaper_gallery_layout_waterfall),
        stringResource(R.string.wallpaper_gallery_layout_stack),
    )
    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(
                text = stringResource(R.string.wallpaper_gallery_display_options),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(R.string.close),
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SegmentedControl(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp),
                labels = devices.map { stringResource(it.labelRes) },
                selectedIndex = devices.indexOf(device),
                onSelected = { onDeviceSelected(devices[it]) },
                dark = CouiTheme.isDark,
            )
            Text(
                text = stringResource(R.string.wallpaper_gallery_display_layout),
                modifier = Modifier.padding(start = 24.dp, top = 24.dp),
                color = CouiTheme.colorScheme.onSurfaceVariant,
                style = rememberCouiTextStyle(CouiTextKind.GroupTitle),
            )
            SegmentedControl(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
                labels = layoutLabels,
                selectedIndex = layoutIndex,
                onSelected = onLayoutSelected,
                dark = CouiTheme.isDark,
            )
        }
    }
}

@Composable
private fun GalleryPreviewSheetCoui(
    visible: MutableState<Boolean>,
    item: WallpaperItem?,
    onDownload: (WallpaperItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val imageMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.65f
    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(
                text = stringResource(R.string.settings_wallpaper_gallery),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(R.string.wallpaper_gallery_cancel),
        ),
        trailingButton = CouiSheetButton(
            onClick = { item?.let(onDownload) },
            label = stringResource(R.string.wallpaper_gallery_download),
            enabled = item != null,
        ),
    ) {
        if (item != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = item.imageUri,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = imageMaxHeight)
                        .clip(CouiPageDefaults.shape),
                )
            }
        }
    }
}
