package me.weishu.kernelsu.ui.screen.umount

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.data.umount.UmountPath
import me.weishu.kernelsu.data.umount.UmountPathError
import me.weishu.kernelsu.data.umount.UmountPathsData
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog
import me.weishu.kernelsu.ui.component.material.SegmentedColumn
import me.weishu.kernelsu.ui.component.material.SegmentedListItem
import me.weishu.kernelsu.ui.component.material.TopBarBackButton
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.viewmodel.UmountPathsNotice
import me.weishu.kernelsu.ui.viewmodel.UmountPathsUiState
import me.weishu.kernelsu.ui.viewmodel.UmountPathsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UmountPathsScreen() {
    val viewModel = viewModel<UmountPathsViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    if (LocalUiSkin.current == UiSkin.COUI) {
        UmountPathsCoui(
            state = state,
            onRefresh = viewModel::refresh,
            onAdd = viewModel::add,
            onDelete = viewModel::delete,
            onClear = viewModel::clear,
        )
        return
    }

    val navigator = LocalNavigator.current
    val scrollBehavior = TopAppBarDefaults
        .exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<UmountPath?>(null) }
    var pendingClear by remember { mutableStateOf(false) }

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.umount_paths_title)) },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                actions = {
                    TextButton(
                        onClick = { showAdd = true },
                        enabled = state.canWrite,
                    ) {
                        Text(stringResource(R.string.umount_paths_add))
                    }
                },
                colors = expressiveTopAppBarColors(),
                scrollBehavior = scrollBehavior,
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 16.dp),
        ) {
            RulesSection(
                state = state,
                onRefresh = viewModel::refresh,
                onAdd = { showAdd = true },
                onDelete = { pendingDelete = it },
                onClear = { pendingClear = true },
            )
        }
    }

    if (showAdd) {
        AddPathDialog(
            onDismiss = { showAdd = false },
            onAdd = { path ->
                showAdd = false
                viewModel.add(path)
            },
        )
    }
    pendingDelete?.let { entry ->
        FolkAlertDialog(
            title = stringResource(R.string.umount_paths_delete_title),
            onDismissRequest = { pendingDelete = null },
            message = stringResource(R.string.umount_paths_delete_body, entry.path),
            confirmText = stringResource(R.string.umount_paths_delete),
            onConfirm = {
                pendingDelete = null
                viewModel.delete(entry.path)
            },
            destructive = true,
            dismissText = stringResource(android.R.string.cancel),
        )
    }
    if (pendingClear) {
        FolkAlertDialog(
            title = stringResource(R.string.umount_paths_clear_title),
            onDismissRequest = { pendingClear = false },
            message = stringResource(R.string.umount_paths_clear_body),
            confirmText = stringResource(R.string.umount_paths_clear_confirm),
            onConfirm = {
                pendingClear = false
                viewModel.clear()
            },
            destructive = true,
            dismissText = stringResource(android.R.string.cancel),
        )
    }
}

@Composable
internal fun noticeText(notice: UmountPathsNotice?): String = stringResource(
    when (notice) {
        UmountPathsNotice.ADDED -> R.string.umount_paths_added
        UmountPathsNotice.DELETED -> R.string.umount_paths_deleted
        UmountPathsNotice.CLEARED -> R.string.umount_paths_cleared
        null -> R.string.umount_paths_read_failed
    }
)

@Composable
private fun RulesSection(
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

    SegmentedColumn {
        if (state.custom.isEmpty()) {
            item {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.umount_paths_custom_empty)) },
                    leadingContent = { Icon(Icons.Filled.Add, null) },
                    enabled = state.canWrite,
                    onClick = onAdd,
                )
            }
        } else {
            state.custom.forEach { entry ->
                item {
                    PathRow(
                        entry = entry,
                        actionable = state.canWrite,
                        onClick = { onDelete(entry) },
                    )
                }
            }
            item {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.umount_paths_clear)) },
                    leadingContent = { Icon(Icons.Filled.DeleteSweep, null) },
                    enabled = state.canWrite,
                    onClick = onClear,
                )
            }
        }
        item(visible = state.readError || !state.kernelSupported || !state.configReadable) {
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.umount_paths_refresh)) },
                leadingContent = { Icon(Icons.Filled.Refresh, null) },
                onClick = onRefresh,
            )
        }
    }

    if (messages.isNotEmpty()) {
        Text(
            text = messages.joinToString("\n\n"),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PathRow(entry: UmountPath, actionable: Boolean, onClick: () -> Unit) {
    SegmentedListItem(
        headlineContent = { Text(entry.path) },
        supportingContent = { Text(flagsText(entry.flags)) },
        leadingContent = { Icon(Icons.Filled.LayersClear, null) },
        trailingContent = if (actionable) {
            {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.umount_paths_delete),
                )
            }
        } else {
            null
        },
        enabled = actionable,
        onClick = onClick,
    )
}

@Composable
internal fun flagsText(flags: Int): String = stringResource(
    when (flags) {
        0 -> R.string.umount_paths_flags_standard
        UmountPathsData.MNT_DETACH -> R.string.umount_paths_flags_detach
        else -> R.string.umount_paths_flags_other
    }
)

@Composable
private fun AddPathDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var path by remember { mutableStateOf("") }
    val validation = path.takeIf(String::isNotEmpty)?.let(UmountPathsData::validatePath)
    val errorRes = validation?.let(::validationResource)

    FolkAlertDialog(
        title = stringResource(R.string.umount_paths_add_title),
        onDismissRequest = onDismiss,
        confirmText = stringResource(R.string.umount_paths_save),
        onConfirm = { onAdd(path) },
        confirmEnabled = path.isNotEmpty() && validation == null,
        dismissText = stringResource(android.R.string.cancel),
        content = {
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text(stringResource(R.string.umount_paths_path_label)) },
                singleLine = true,
                isError = errorRes != null,
                supportingText = errorRes?.let {
                    { Text(stringResource(it)) }
                },
            )
            Text(
                text = stringResource(R.string.umount_paths_remove_mode),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(R.string.umount_paths_flags_detach),
                style = MaterialTheme.typography.bodyLarge,
            )
        },
    )
}

internal fun validationResource(error: UmountPathError): Int =
    when (error) {
        UmountPathError.NOT_ABSOLUTE -> R.string.umount_path_invalid_absolute
        UmountPathError.ROOT -> R.string.umount_path_invalid_root
        UmountPathError.TOO_LONG -> R.string.umount_path_invalid_length
        UmountPathError.TRAILING_SLASH -> R.string.umount_path_invalid_trailing_slash
        UmountPathError.EMPTY_SEGMENT -> R.string.umount_path_invalid_empty_segment
        UmountPathError.DOT_SEGMENT -> R.string.umount_path_invalid_segment
        UmountPathError.CONTROL_CHARACTER -> R.string.umount_path_invalid_control
        UmountPathError.FORBIDDEN -> R.string.umount_path_invalid_blacklisted
    }
