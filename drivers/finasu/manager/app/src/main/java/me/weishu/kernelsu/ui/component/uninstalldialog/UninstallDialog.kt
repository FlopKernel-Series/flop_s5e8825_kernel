package me.weishu.kernelsu.ui.component.uninstalldialog

import androidx.compose.runtime.Composable
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin

@Composable
fun UninstallDialog(
    show: Boolean,
    onDismissRequest: () -> Unit
) {
    if (LocalUiSkin.current == UiSkin.COUI) {
        UninstallDialogCoui(show, onDismissRequest)
    } else {
        UninstallDialogMaterial(show, onDismissRequest)
    }
}
