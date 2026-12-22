package me.weishu.kernelsu.ui.component.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.InputDialog as CouiInputDialog
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog

/**
 * A one-field text editor for settings rows whose value is free-form text.
 *
 * It deliberately does not dismiss itself: the caller validates the value and closes the dialog
 * only when it accepts, so an invalid entry keeps the dialog open with the text still in place.
 */
@Composable
internal fun TextInputDialog(
    visible: MutableState<Boolean>,
    title: String,
    label: String,
    initialValue: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    maxLength: Int = Int.MAX_VALUE,
) {
    if (LocalUiSkin.current == UiSkin.COUI) {
        val state = rememberTextFieldState(initialValue)
        LaunchedEffect(visible.value) {
            if (visible.value) state.setTextAndPlaceCursorAtEnd(initialValue)
        }
        val text = state.text
        val backdrop = rememberCouiWindowBackdrop()
        CouiInputDialog(
            state = state,
            onDismissRequest = onDismiss,
            confirmAction = CouiDialogAction(
                text = stringResource(android.R.string.ok),
                onClick = { onConfirm(text.trim().toString()) },
                enabled = text.isNotBlank() && text.trim().length <= maxLength,
            ),
            title = title,            placeholder = label,
            dismissAction = CouiDialogAction(
                text = stringResource(android.R.string.cancel),
                onClick = onDismiss,
            ),
            backdrop = backdrop,
            material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
                CouiDialogDefaults.material(CouiTheme.isDark)
            } else null,
            inputTransformation = InputTransformation {
                if (length > maxLength) revertAllChanges()
            },
            visible = visible.value,
            dark = CouiTheme.isDark,
        )
        return
    }

    var value by remember { mutableStateOf(initialValue) }
    LaunchedEffect(visible.value) {
        if (visible.value) value = initialValue
    }
    if (visible.value) {
        FolkAlertDialog(
            title = title,
            onDismissRequest = onDismiss,
            confirmText = stringResource(android.R.string.ok),
            onConfirm = { onConfirm(value.trim()) },
            confirmEnabled = value.isNotBlank() && value.trim().length <= maxLength,
            dismissText = stringResource(android.R.string.cancel),
            content = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.length <= maxLength || it.length < value.length) value = it },
                    label = { Text(label) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }
}
