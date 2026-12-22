package me.weishu.kernelsu.ui.screen.install

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.theme.LocalCouiDarkTheme
import com.itos.coui.segmentbutton.SegmentedControl
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.ManagerActionButton
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.SegmentedCheckboxItem
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedDropdownItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedRadioItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.util.LkmSelection

@Composable
internal fun InstallScreenCoui(
    uiState: InstallUiState,
    actions: InstallScreenActions,
    snackBarHost: SnackbarHostState,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ManagerPageScaffold(
        title = stringResource(R.string.install),
        navigationIcon = { TopBarBackButton(onClick = actions.onBack) },
        snackbarHost = {
            SnackBarHost(hostState = snackBarHost, modifier = Modifier.safeDrawingPadding())
        },
    ) { modifier ->
        Column(
            modifier = modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            InstallModePickerCoui(uiState.installMode, actions.onSelectMode)
            when (uiState.installMode) {
                InstallMode.Lkm -> LkmInstallContentCoui(uiState, actions)
                InstallMode.AnyKernel -> AnyKernelInstallContentCoui(uiState, actions)
            }
            CouiButton(
                text = stringResource(R.string.install_next),
                onClick = actions.onNext,
                enabled = uiState.installMethod != null &&
                        (uiState.installMethod !is InstallMethod.AnyKernel || uiState.installMethod.uri != null),
                modifier = Modifier.fillMaxWidth(),
                style = CouiButtonStyle.Primary,
            )
            Spacer(Modifier.height(8.dp + bottomInset))
        }
    }
}

@Composable
private fun InstallModePickerCoui(
    selectedMode: InstallMode,
    onSelectMode: (InstallMode) -> Unit,
) {
    val modes = listOf(InstallMode.Lkm, InstallMode.AnyKernel)
    SegmentedControl(
        modifier = Modifier.fillMaxWidth(),
        labels = listOf(
            stringResource(R.string.install_mode_lkm),
            stringResource(R.string.install_mode_anykernel),
        ),
        selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0),
        onSelected = { index -> modes.getOrNull(index)?.let(onSelectMode) },
        dark = LocalCouiDarkTheme.current == true,
    )
}

@Composable
private fun LkmInstallContentCoui(
    uiState: InstallUiState,
    actions: InstallScreenActions,
) {
    SelectInstallMethodCoui(uiState, actions)

    SegmentedColumn {
        val isDownload = uiState.installMethod is InstallMethod.DownloadFile
        val partitionItems = if (isDownload) {
            uiState.remoteDisplayPartitions
        } else {
            uiState.displayPartitions
        }
        val partitionIndex = if (isDownload) {
            uiState.remotePartitionSelectionIndex
        } else {
            uiState.partitionSelectionIndex
        }
        if (partitionItems.isNotEmpty()) item {
            SegmentedDropdownItem(
                icon = Icons.Filled.Edit,
                title = if (isDownload) {
                    stringResource(R.string.install_select_partition)
                } else {
                    "${stringResource(R.string.install_select_partition)} (${uiState.slotSuffix})"
                },
                items = partitionItems,
                selectedIndex = partitionIndex,
                enabled = uiState.canSelectPartition,
                onItemSelected = actions.onSelectPartition,
            )
        }
        if (uiState.canForceBackup) item {
            SegmentedCheckboxItem(
                title = stringResource(R.string.install_force_backup),
                summary = stringResource(R.string.install_force_backup_summary),
                checked = uiState.forceBackup,
                onCheckedChange = actions.onSelectForceBackup,
            )
        }
        item {
            val lkmName = (uiState.lkmSelection as? LkmSelection.LkmUri)?.uri?.lastPathSegment
            SegmentedListItem(
                leadingContent = {
                    Icon(Icons.AutoMirrored.Filled.DriveFileMove, null)
                },
                headlineContent = { Text(stringResource(R.string.install_upload_lkm_file)) },
                supportingContent = lkmName?.let { name ->
                    { Text(stringResource(R.string.selected_lkm, name)) }
                },
                trailingContent = {
                    if (lkmName != null) {
                        ManagerActionButton(
                            onClick = actions.onClearLkm,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(android.R.string.cancel),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                },
                onClick = actions.onUploadLkm,
            )
        }
    }

    SegmentedColumn {
        item {
            val rotation by animateFloatAsState(
                targetValue = if (uiState.advancedOptionsShown) 180f else 0f,
                label = "RotationAnimation",
            )
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.advanced_options)) },
                trailingContent = {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = stringResource(R.string.expand),
                        modifier = Modifier.graphicsLayer { rotationZ = rotation },
                    )
                },
                onClick = actions.onAdvancedOptionsClicked,
            )
        }
        item(visible = uiState.advancedOptionsShown) {
            SegmentedSwitchItem(
                title = stringResource(R.string.allow_shell),
                summary = stringResource(R.string.allow_shell_summary),
                checked = uiState.allowShell,
                onCheckedChange = actions.onSelectAllowShell,
            )
        }
        item(visible = uiState.advancedOptionsShown) {
            SegmentedSwitchItem(
                title = stringResource(R.string.enable_adb),
                summary = stringResource(R.string.enable_adb_summary),
                checked = uiState.enableAdb,
                onCheckedChange = actions.onSelectEnableAdb,
            )
        }
        item(visible = uiState.advancedOptionsShown) {
            SegmentedSwitchItem(
                title = stringResource(R.string.install_backup_before_flash),
                summary = stringResource(R.string.install_backup_before_flash_summary),
                checked = uiState.backupBeforeFlash,
                onCheckedChange = actions.onSelectBackupBeforeFlash,
            )
        }
    }
}

@Composable
private fun AnyKernelInstallContentCoui(
    uiState: InstallUiState,
    actions: InstallScreenActions,
) {
    if (!uiState.anyKernelAvailable) {
        SegmentedColumn {
            item {
                SegmentedListItem(
                    leadingContent = { Icon(Icons.Filled.Warning, null) },
                    headlineContent = { Text(stringResource(R.string.install_mode_anykernel)) },
                    supportingContent = { Text(stringResource(R.string.install_anykernel_root_required)) },
                )
            }
        }
        return
    }

    SegmentedColumn {
        item {
            SegmentedListItem(
                leadingContent = { Icon(Icons.Filled.FileUpload, null) },
                headlineContent = { Text(stringResource(R.string.install_anykernel)) },
                supportingContent = {
                    Text(
                        uiState.anyKernelFileName?.let {
                            stringResource(
                                R.string.install_anykernel_file_summary,
                                it,
                                uiState.anyKernelSizeLabel
                                    ?: stringResource(R.string.install_anykernel_size_unknown),
                            )
                        } ?: stringResource(R.string.install_anykernel_summary)
                    )
                },
                onClick = actions.onSelectAnyKernel,
            )
        }
        if (uiState.showAnyKernelSlotSelector) {
            item {
                SegmentedDropdownItem(
                    icon = Icons.Filled.Edit,
                    title = stringResource(R.string.install_anykernel_target_slot),
                    items = uiState.anyKernelSlotOptions,
                    selectedIndex = uiState.anyKernelSlotIndex,
                    onItemSelected = actions.onSelectAnyKernelSlot,
                )
            }
        }
    }
    SegmentedColumn {
        item {
            SegmentedListItem(
                leadingContent = { Icon(Icons.Filled.Warning, null) },
                headlineContent = { Text(stringResource(R.string.install_mode_anykernel)) },
                supportingContent = { Text(stringResource(R.string.install_anykernel_page_hint)) },
            )
        }
    }
}

@Composable
private fun SelectInstallMethodCoui(
    uiState: InstallUiState,
    actions: InstallScreenActions,
) {
    val confirmDialog = rememberConfirmDialog(
        onConfirm = { actions.onSelectMethod(InstallMethod.DirectInstallToInactiveSlot) },
        onDismiss = null,
    )
    val dialogTitle = stringResource(android.R.string.dialog_alert_title)
    val dialogContent = stringResource(R.string.install_inactive_slot_warning)

    key(uiState.installMethodOptions.size) {
        SegmentedColumn(
            content = uiState.installMethodOptions.map { option ->
                {
                    SegmentedRadioItem(
                        title = stringResource(option.label),
                        summary = option.summary,
                        selected = option.javaClass == uiState.installMethod?.javaClass,
                        onClick = {
                            when (option) {
                                is InstallMethod.AnyKernel -> actions.onSelectAnyKernel()
                                is InstallMethod.SelectFile -> actions.onSelectBootImage()
                                is InstallMethod.DownloadFile -> actions.onDownloadFile()
                                is InstallMethod.DirectInstall -> actions.onSelectMethod(option)
                                is InstallMethod.DirectInstallToInactiveSlot ->
                                    confirmDialog.showConfirm(dialogTitle, dialogContent)
                            }
                        },
                    )
                }
            }
        )
    }
}
