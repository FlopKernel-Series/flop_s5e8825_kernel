package me.weishu.kernelsu.ui.component.dialog

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.net.toUri
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.material.ExpressiveDialog
import me.weishu.kernelsu.ui.component.material.FolkTextButton

@Composable
fun DownloadDialog(
    show: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (LocalUiSkin.current == UiSkin.COUI) {
        DownloadDialogCoui(show, onConfirm, onDismiss)
    } else {
        DownloadDialogMaterial(show, onConfirm, onDismiss)
    }
}

@Composable
private fun DownloadDialogCoui(
    show: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return

    var url by remember { mutableStateOf("") }
    val backdrop = rememberCouiWindowBackdrop()
    CouiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.download_dialog_title),
        confirmAction = CouiDialogAction(
            text = stringResource(android.R.string.ok),
            onClick = { onConfirm(url.trim()) },
            enabled = isValidUrl(url.trim()),
        ),
        dismissAction = CouiDialogAction(
            text = stringResource(android.R.string.cancel),
            onClick = onDismiss,
        ),
        backdrop = backdrop,
        material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
            CouiDialogDefaults.material(CouiTheme.isDark)
        } else {
            null
        },
    ) {
        UnderlinedTextField(
            value = url,
            onValueChange = { url = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.download_dialog_msg),
            clearable = false,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
    }
}

@Composable
private fun DownloadDialogMaterial(
    show: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return

    var url by remember { mutableStateOf("") }
    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.download_dialog_title)) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = { Text(stringResource(R.string.download_dialog_msg)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            FolkTextButton(
                enabled = isValidUrl(url.trim()),
                onClick = { onConfirm(url.trim()) }
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            FolkTextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

private fun isValidUrl(url: String): Boolean {
    if (url.isEmpty()) return false
    val uri = url.toUri()
    return uri.scheme.equals("https", ignoreCase = true) &&
        !uri.host.isNullOrEmpty() &&
        !uri.path.isNullOrEmpty()
}
