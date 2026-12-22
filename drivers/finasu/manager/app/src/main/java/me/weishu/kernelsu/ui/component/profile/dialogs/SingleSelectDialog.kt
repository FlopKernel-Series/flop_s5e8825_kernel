package me.weishu.kernelsu.ui.component.profile.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog
import me.weishu.kernelsu.ui.component.material.SegmentedColumn
import me.weishu.kernelsu.ui.component.material.SegmentedRadioItem

@Composable
fun <T> SingleSelectDialog(
    title: String,
    items: List<T>,
    selectedItem: T,
    itemTitle: (T) -> String,
    onConfirm: (T) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(selectedItem) }

    FolkAlertDialog(
        title = title,
        onDismissRequest = onDismiss,
        confirmText = stringResource(R.string.confirm),
        onConfirm = {
            onConfirm(selected)
            onDismiss()
        },
        dismissText = stringResource(android.R.string.cancel),
        content = {
            SegmentedColumn(
                content = items.map { item ->
                    {
                        SegmentedRadioItem(
                            title = itemTitle(item),
                            selected = selected == item,
                            onClick = { selected = item }
                        )
                    }
                }
            )
        },
    )
}
