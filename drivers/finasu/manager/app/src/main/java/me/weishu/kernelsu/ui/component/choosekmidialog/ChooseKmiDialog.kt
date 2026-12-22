package me.weishu.kernelsu.ui.component.choosekmidialog

import androidx.compose.runtime.Composable
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin

@Composable
fun ChooseKmiDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    onSelected: (String?) -> Unit
) {
    if (LocalUiSkin.current == UiSkin.COUI) {
        ChooseKmiDialogCoui(show, onDismissRequest, onSelected)
    } else {
        ChooseKmiDialogMaterial(show, onDismissRequest, onSelected)
    }
}
