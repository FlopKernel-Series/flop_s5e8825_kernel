package me.weishu.kernelsu.ui.screen.wallpaper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.theme.CouiTheme
import kotlin.math.roundToInt
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.ManagerNextIcon
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.component.settings.SettingsSlider

private val percentage: (Float) -> String = { "${(it * 100).roundToInt()}%" }

@Composable
internal fun WallpaperScreenCoui(
    state: WallpaperUiState,
    actions: WallpaperScreenActions,
    snackbarHostState: SnackbarHostState,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ManagerPageScaffold(
        title = stringResource(R.string.wallpaper_title),
        navigationIcon = { TopBarBackButton(onClick = actions.onBack) },
        snackbarHost = { SnackBarHost(hostState = snackbarHostState) },
    ) { modifier ->
        Column(
            modifier = modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BackgroundSectionCoui(state, actions)
            val mediaVisible = state.videoEnabled || state.hasImage || state.multiBackgroundEnabled
            if (state.enabled && mediaVisible) {
                AppearanceSectionCoui(state, actions)
                SwitchSectionCoui(state, actions)
            }
            SurfaceSettingsHost(state = state, actions = actions)
            InteropSectionCoui(actions)
            Spacer(Modifier.height(8.dp + bottomInset))
        }
    }
}

@Composable
private fun BackgroundSectionCoui(state: WallpaperUiState, actions: WallpaperScreenActions) {
    SegmentedColumn {
        item {
            SegmentedSwitchItem(
                icon = Icons.Filled.Wallpaper,
                title = stringResource(R.string.wallpaper_enable),
                summary = stringResource(R.string.wallpaper_enable_summary),
                checked = state.enabled,
                onCheckedChange = actions.onToggleEnabled,
            )
        }
        if (state.enabled) {
            item {
                SegmentedSwitchItem(
                    icon = Icons.Filled.Movie,
                    title = stringResource(R.string.media_video),
                    checked = state.videoEnabled,
                    onCheckedChange = actions.onToggleVideo,
                )
            }
            if (state.videoEnabled) {
                item {
                    SegmentedListItem(
                        onClick = actions.onPickVideo,
                        headlineContent = { Text(stringResource(R.string.media_select_file)) },
                        supportingContent = {
                            Text(state.videoFilename ?: stringResource(R.string.media_no_file))
                        },
                        leadingContent = { Icon(Icons.Filled.Movie, null) },
                    )
                }
                item {
                    SettingsSlider(
                        title = stringResource(R.string.media_volume),
                        value = state.videoVolume,
                        valueRange = 0f..1f,
                        valueText = percentage,
                        onValueChange = actions.onSetVideoVolume,
                        onValueChangeFinished = { actions.onCommitVideoVolume() },
                    )
                }
                if (state.videoFilename != null) {
                    item { ClearVideoRowCoui(actions.onClearVideo) }
                }
            } else {
                item {
                    SegmentedSwitchItem(
                        icon = Icons.Filled.GridView,
                        title = stringResource(R.string.wallpaper_multi_background_mode),
                        summary = stringResource(R.string.wallpaper_multi_background_mode_summary),
                        checked = state.multiBackgroundEnabled,
                        onCheckedChange = actions.onToggleMultiBackground,
                    )
                }
                if (state.multiBackgroundEnabled) {
                    item {
                        PagePickRowCoui(
                            titleRes = R.string.wallpaper_select_home_background,
                            selected = state.homeBackgroundSelected,
                            enabled = !state.isSaving,
                            onClick = actions.onPickHomeBackground,
                        )
                    }
                    item {
                        PagePickRowCoui(
                            titleRes = R.string.wallpaper_select_plugin_background,
                            selected = state.pluginBackgroundSelected,
                            enabled = !state.isSaving,
                            onClick = actions.onPickPluginBackground,
                        )
                    }
                    item {
                        PagePickRowCoui(
                            titleRes = R.string.wallpaper_select_superuser_background,
                            selected = state.superuserBackgroundSelected,
                            enabled = !state.isSaving,
                            onClick = actions.onPickSuperuserBackground,
                        )
                    }
                    item {
                        PagePickRowCoui(
                            titleRes = R.string.wallpaper_select_module_background,
                            selected = state.moduleBackgroundSelected,
                            enabled = !state.isSaving,
                            onClick = actions.onPickModuleBackground,
                        )
                    }
                    item {
                        PagePickRowCoui(
                            titleRes = R.string.wallpaper_select_settings_background,
                            selected = state.settingsBackgroundSelected,
                            enabled = !state.isSaving,
                            onClick = actions.onPickSettingsBackground,
                        )
                    }
                } else {
                    item {
                        SegmentedListItem(
                            onClick = actions.onPickImage,
                            enabled = !state.isSaving,
                            headlineContent = {
                                Text(
                                    stringResource(
                                        if (state.hasImage) R.string.wallpaper_change
                                        else R.string.wallpaper_pick
                                    )
                                )
                            },
                            leadingContent = { Icon(Icons.Filled.Image, null) },
                            trailingContent = { ManagerNextIcon() },
                        )
                    }
                    if (state.hasImage) {
                        item {
                            SegmentedListItem(
                                onClick = actions.onClear,
                                headlineContent = { Text(stringResource(R.string.wallpaper_clear)) },
                                leadingContent = { Icon(Icons.Filled.Delete, null) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSectionCoui(state: WallpaperUiState, actions: WallpaperScreenActions) {
    SegmentedColumn(title = stringResource(R.string.wallpaper_section_appearance)) {
        if (!state.videoEnabled) {
            item {
                SettingsSlider(
                    icon = Icons.Filled.Opacity,
                    title = stringResource(R.string.wallpaper_opacity),
                    summary = stringResource(R.string.wallpaper_opacity_summary),
                    value = state.opacity,
                    valueRange = 0f..1f,
                    valueText = percentage,
                    onValueChange = actions.onSetOpacity,
                    onValueChangeFinished = { actions.onCommitWallpaper() },
                )
            }
            item {
                SettingsSlider(
                    icon = Icons.Filled.BlurOn,
                    title = stringResource(R.string.wallpaper_blur),
                    summary = stringResource(R.string.wallpaper_blur_summary),
                    value = state.blur,
                    valueRange = 0f..50f,
                    valueText = { "${it.roundToInt()} dp" },
                    onValueChange = actions.onSetBlur,
                    onValueChangeFinished = { actions.onCommitWallpaper() },
                )
            }
        }
        if (state.dualDimEnabled) {
            item {
                SettingsSlider(
                    icon = Icons.Filled.Contrast,
                    title = stringResource(R.string.wallpaper_day_dim),
                    value = state.dayDim,
                    valueRange = 0f..1f,
                    valueText = percentage,
                    onValueChange = actions.onSetDayDim,
                    onValueChangeFinished = { actions.onCommitWallpaper() },
                )
            }
            item {
                SettingsSlider(
                    icon = Icons.Filled.Contrast,
                    title = stringResource(R.string.wallpaper_night_dim),
                    value = state.nightDim,
                    valueRange = 0f..1f,
                    valueText = percentage,
                    onValueChange = actions.onSetNightDim,
                    onValueChangeFinished = { actions.onCommitWallpaper() },
                )
            }
        } else {
            item {
                SettingsSlider(
                    icon = Icons.Filled.Brightness6,
                    title = stringResource(R.string.wallpaper_dim),
                    summary = stringResource(R.string.wallpaper_dim_summary),
                    value = state.dim,
                    valueRange = 0f..1f,
                    valueText = percentage,
                    onValueChange = actions.onSetDim,
                    onValueChangeFinished = { actions.onCommitWallpaper() },
                )
            }
        }
    }
}

@Composable
private fun SwitchSectionCoui(state: WallpaperUiState, actions: WallpaperScreenActions) {
    SegmentedColumn {
        if (!state.videoEnabled) {
            item {
                SegmentedSwitchItem(
                    icon = Icons.Filled.Palette,
                    title = stringResource(R.string.wallpaper_use_color),
                    summary = stringResource(R.string.wallpaper_use_color_summary),
                    checked = state.useWallpaperColor,
                    onCheckedChange = actions.onToggleUseWallpaperColor,
                )
            }
        }
        item {
            SegmentedSwitchItem(
                icon = Icons.Filled.Contrast,
                title = stringResource(R.string.wallpaper_dual_dim),
                summary = stringResource(R.string.wallpaper_dual_dim_summary),
                checked = state.dualDimEnabled,
                onCheckedChange = actions.onToggleDualDim,
            )
        }
    }
}

@Composable
private fun InteropSectionCoui(actions: WallpaperScreenActions) {
    SegmentedColumn(title = stringResource(R.string.wallpaper_section_interop)) {
        item {
            SegmentedListItem(
                onClick = actions.onExport,
                headlineContent = { Text(stringResource(R.string.wallpaper_export)) },
                supportingContent = { Text(stringResource(R.string.wallpaper_export_summary)) },
                leadingContent = { Icon(Icons.Filled.FileDownload, null) },
            )
        }
        item {
            SegmentedListItem(
                onClick = actions.onImport,
                headlineContent = { Text(stringResource(R.string.wallpaper_import)) },
                supportingContent = { Text(stringResource(R.string.wallpaper_import_summary)) },
                leadingContent = { Icon(Icons.Filled.FileUpload, null) },
            )
        }
        item {
            SegmentedListItem(
                onClick = actions.onResetTheme,
                headlineContent = { Text(stringResource(R.string.wallpaper_reset_theme)) },
                supportingContent = { Text(stringResource(R.string.wallpaper_reset_theme_summary)) },
                leadingContent = { Icon(Icons.Filled.RestartAlt, null) },
            )
        }
    }
}

@Composable
private fun PagePickRowCoui(
    titleRes: Int,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        enabled = enabled,
        headlineContent = { Text(stringResource(titleRes)) },
        supportingContent = if (selected) {
            { Text(stringResource(R.string.wallpaper_background_selected)) }
        } else {
            null
        },
        leadingContent = { Icon(Icons.Filled.Image, null) },
        trailingContent = { ManagerNextIcon() },
    )
}

@Composable
private fun ClearVideoRowCoui(onClear: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val title = stringResource(R.string.media_clear)
    SegmentedListItem(
        onClick = { confirm = true },
        headlineContent = { Text(title) },
        leadingContent = { Icon(Icons.Filled.Delete, null) },
    )
    CouiDialog(
        visible = confirm,
        onDismissRequest = { confirm = false },
        title = title,
        message = stringResource(R.string.media_clear_confirm),
        confirmAction = CouiDialogAction(
            text = title,
            onClick = {
                confirm = false
                onClear()
            },
        ),
        dismissAction = CouiDialogAction(
            text = stringResource(android.R.string.cancel),
            onClick = { confirm = false },
        ),
        dark = CouiTheme.isDark,
    ) {}
}
