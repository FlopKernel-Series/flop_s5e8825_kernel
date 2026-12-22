package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.backup.BackupKind
import me.weishu.kernelsu.ui.component.coui.ManagerActionButton
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.coui.CouiIconMapping
import me.weishu.kernelsu.ui.viewmodel.BackupListItem
import me.weishu.kernelsu.ui.viewmodel.BackupListUiState

private val CouiGroupModifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp)

@Composable
internal fun BackupListScreenCoui(
    state: BackupListUiState,
    onBack: () -> Unit,
    onRestore: (BackupListItem) -> Unit,
    onDelete: (BackupListItem) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<BackupListItem?>(null) }

    ManagerPageScaffold(
        title = stringResource(R.string.backup_restore_title),
        navigationIcon = { TopBarBackButton(onClick = onBack) },
    ) { contentModifier ->
        Column(modifier = contentModifier) {
            when {
                state.loading -> BackupMessageRow(stringResource(R.string.backup_loading))

                state.items.isEmpty() -> BackupMessageRow(stringResource(R.string.backup_empty_list))

                else -> BackupKind.entries.forEach { kind ->
                    val group = state.items.filter { it.entry.kind == kind }
                    if (group.isEmpty()) return@forEach
                    SegmentedColumn(
                        modifier = CouiGroupModifier,
                        title = stringResource(kindLabel(kind)),
                    ) {
                        group.forEach { item ->
                            item(key = "${item.target}:${item.entry.relativePath}") {
                                SegmentedListItem(
                                    onClick = { onRestore(item) },
                                    enabled = !state.busy,
                                    headlineContent = { Text(item.entry.displayName) },
                                    supportingContent = { Text(supportingText(item)) },
                                    leadingContent = {
                                        Icon(Icons.Rounded.Restore, contentDescription = null)
                                    },
                                    trailingContent = {
                                        ManagerActionButton(
                                            onClick = { pendingDelete = item },
                                            enabled = !state.busy,
                                            modifier = Modifier.size(36.dp),
                                            colors = CouiButtonDefaults.transparentColors(),
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Icon(
                                                imageVector = CouiIconMapping.deleteOutlined,
                                                contentDescription = stringResource(R.string.backup_delete),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(
                modifier = Modifier.height(
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp
                )
            )
        }
    }

    pendingDelete?.let { item ->
        CouiDialog(
            visible = true,
            onDismissRequest = { pendingDelete = null },
            title = stringResource(R.string.backup_delete),
            message = stringResource(R.string.backup_delete_confirm, item.entry.displayName),
            confirmAction = CouiDialogAction(
                text = stringResource(R.string.confirm),
                onClick = {
                    pendingDelete = null
                    onDelete(item)
                },
            ),
            dismissAction = CouiDialogAction(
                text = stringResource(R.string.close),
                onClick = { pendingDelete = null },
            ),
            dark = CouiTheme.isDark,
        ) {}
    }
}

@Composable
private fun BackupMessageRow(text: String) {
    SegmentedColumn(modifier = CouiGroupModifier) {
        item {
            SegmentedListItem(headlineContent = { Text(text) })
        }
    }
}
