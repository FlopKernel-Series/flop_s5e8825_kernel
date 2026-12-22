package me.weishu.kernelsu.ui.screen.umount

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.umount.UmountPath
import me.weishu.kernelsu.data.umount.UmountPathError
import me.weishu.kernelsu.data.umount.UmountPathsData
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedTextField
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.viewmodel.UmountPathsUiState

@Composable
internal fun UmountPathsCoui(
    state: UmountPathsUiState,
    onRefresh: () -> Unit,
    onAdd: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClear: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val addVisible = rememberSaveable { mutableStateOf(false) }
    var addPath by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<UmountPath?>(null) }
    var pendingClear by remember { mutableStateOf(false) }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val openAdd = {
        if (state.canWrite) {
            addPath = ""
            addVisible.value = true
        }
    }

    ManagerPageScaffold(
        title = stringResource(R.string.umount_paths_title),
        navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
        actions = {
            ManagerTopBarButton(onClick = openAdd, enabled = state.canWrite) {
                Icon(Icons.Filled.Add, stringResource(R.string.umount_paths_add))
            }
        },
        compact = true,
    ) { modifier ->
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 16.dp + bottomInset),
        ) {
            RulesCoui(
                state = state,
                onRefresh = onRefresh,
                onAdd = openAdd,
                onDelete = { pendingDelete = it },
                onClear = { pendingClear = true },
            )
        }
    }

    AddRuleSheetCoui(
        visible = addVisible,
        path = addPath,
        onPathChange = { addPath = it },
        canWrite = state.canWrite,
        onAdd = {
            addVisible.value = false
            onAdd(it)
        },
        onDismiss = { addVisible.value = false },
    )

    CouiDialog(
        visible = pendingDelete != null,
        onDismissRequest = { pendingDelete = null },
        title = stringResource(R.string.umount_paths_delete_title),
        message = stringResource(
            R.string.umount_paths_delete_body,
            pendingDelete?.path.orEmpty(),
        ),
        confirmAction = CouiDialogAction(
            text = stringResource(R.string.umount_paths_delete),
            onClick = {
                pendingDelete?.let { onDelete(it.path) }
                pendingDelete = null
            },
        ),
        dismissAction = CouiDialogAction(
            text = stringResource(android.R.string.cancel),
            onClick = { pendingDelete = null },
        ),
        dark = CouiTheme.isDark,
    ) {}

    CouiDialog(
        visible = pendingClear,
        onDismissRequest = { pendingClear = false },
        title = stringResource(R.string.umount_paths_clear_title),
        message = stringResource(R.string.umount_paths_clear_body),
        confirmAction = CouiDialogAction(
            text = stringResource(R.string.umount_paths_clear_confirm),
            onClick = {
                onClear()
                pendingClear = false
            },
        ),
        dismissAction = CouiDialogAction(
            text = stringResource(android.R.string.cancel),
            onClick = { pendingClear = false },
        ),
        dark = CouiTheme.isDark,
    ) {}
}

@Composable
private fun RulesCoui(
    state: UmountPathsUiState,
    onRefresh: () -> Unit,
    onAdd: () -> Unit,
    onDelete: (UmountPath) -> Unit,
    onClear: () -> Unit,
) {
    val messages = buildList {
        if (!state.kernelSupported) add(stringResource(R.string.umount_paths_kernel_unsupported))
        if (!state.configReadable) add(stringResource(R.string.umount_paths_config_unreadable))
        if (state.readError) add(stringResource(R.string.umount_paths_read_failed))
        if (state.actionError) add(stringResource(R.string.umount_paths_action_failed))
        state.notice?.let { add(noticeText(it)) }
    }

    SegmentedColumn(footer = messages.joinToString("\n\n")) {
        if (state.custom.isEmpty()) {
            item {
                SegmentedListItem(
                    onClick = onAdd,
                    enabled = state.canWrite,
                    headlineContent = { Text(stringResource(R.string.umount_paths_custom_empty)) },
                    leadingContent = { Icon(Icons.Filled.Add, null) },
                )
            }
        } else {
            state.custom.forEach { entry ->
                item(key = "custom-${entry.path}") {
                    PathRowCoui(
                        entry = entry,
                        onDelete = if (state.canWrite) {
                            { onDelete(entry) }
                        } else {
                            null
                        },
                    )
                }
            }
            item {
                SegmentedListItem(
                    onClick = onClear,
                    enabled = state.canWrite,
                    headlineContent = { Text(stringResource(R.string.umount_paths_clear)) },
                    leadingContent = { Icon(Icons.Filled.DeleteSweep, null) },
                )
            }
        }
        item(visible = state.readError || !state.kernelSupported || !state.configReadable) {
            SegmentedListItem(
                onClick = onRefresh,
                headlineContent = { Text(stringResource(R.string.umount_paths_refresh)) },
                leadingContent = { Icon(Icons.Filled.Refresh, null) },
            )
        }
    }
}

@Composable
private fun PathRowCoui(entry: UmountPath, onDelete: (() -> Unit)? = null) {
    SegmentedListItem(
        onClick = onDelete,
        headlineContent = { Text(entry.path) },
        supportingContent = { Text(flagsText(entry.flags)) },
        leadingContent = { Icon(Icons.Filled.LayersClear, null) },
        trailingContent = onDelete?.let {
            {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.umount_paths_delete),
                )
            }
        },
    )
}

@Composable
private fun AddRuleSheetCoui(
    visible: MutableState<Boolean>,
    path: String,
    onPathChange: (String) -> Unit,
    canWrite: Boolean,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val validation = path.takeIf(String::isNotEmpty)?.let(UmountPathsData::validatePath)
    val errorRes = validation?.let(::validationResource)
    val canSave = path.isNotEmpty() && validation == null && canWrite

    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(
                text = stringResource(R.string.umount_paths_add_title),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(android.R.string.cancel),
        ),
        trailingButton = CouiSheetButton(
            onClick = { onAdd(path) },
            label = stringResource(R.string.umount_paths_save),
            enabled = canSave,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SegmentedColumn {
                item {
                    SegmentedTextField(
                        label = stringResource(R.string.umount_paths_path_label),
                        value = path,
                        onValueChange = onPathChange,
                        singleLine = true,
                        placeholder = null,
                        isError = errorRes != null,
                        supportingContent = errorRes?.let {
                            {
                                Text(
                                    text = stringResource(it),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                        leadingContent = { Icon(Icons.Filled.Folder, null) },
                    )
                }
                item {
                    SegmentedListItem(
                        overlineContent = {
                            Text(stringResource(R.string.umount_paths_remove_mode))
                        },
                        headlineContent = {
                            Text(stringResource(R.string.umount_paths_flags_detach))
                        },
                        leadingContent = { Icon(Icons.Filled.LayersClear, null) },
                    )
                }
            }
        }
    }
}
