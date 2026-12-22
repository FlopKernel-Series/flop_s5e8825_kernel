package me.weishu.kernelsu.ui.webui

import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R

@Composable
fun HandleWebUIEventCoui(
    webUIState: WebUIState,
    fileLauncher: ActivityResultLauncher<Intent>,
) {
    when (val event = webUIState.uiEvent) {
        is WebUIEvent.ShowAlert -> CouiDialog(
            visible = true,
            onDismissRequest = webUIState::onAlertResult,
            message = event.message,
            confirmAction = CouiDialogAction(
                text = stringResource(R.string.confirm),
                onClick = webUIState::onAlertResult,
            ),
            dark = CouiTheme.isDark,
        )

        is WebUIEvent.ShowConfirm -> CouiDialog(
            visible = true,
            onDismissRequest = { webUIState.onConfirmResult(false) },
            message = event.message,
            confirmAction = CouiDialogAction(
                text = stringResource(R.string.confirm),
                onClick = { webUIState.onConfirmResult(true) },
            ),
            dismissAction = CouiDialogAction(
                text = stringResource(android.R.string.cancel),
                onClick = { webUIState.onConfirmResult(false) },
            ),
            dark = CouiTheme.isDark,
        )

        is WebUIEvent.ShowPrompt -> {
            val state = remember(event) { mutableStateOf(event.defaultValue) }
            CouiDialog(
                visible = true,
                onDismissRequest = { webUIState.onPromptResult(null) },
                title = event.message,
                confirmAction = CouiDialogAction(
                    text = stringResource(R.string.confirm),
                    onClick = { webUIState.onPromptResult(state.value) },
                ),
                dismissAction = CouiDialogAction(
                    text = stringResource(android.R.string.cancel),
                    onClick = { webUIState.onPromptResult(null) },
                ),
                dark = CouiTheme.isDark,
            ) {
                UnderlinedTextField(
                    value = state.value,
                    onValueChange = { state.value = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CouiDialogDefaults.contentPadding)
                        .padding(bottom = 16.dp),
                    autoFocus = true,
                    clearable = false,
                )
            }
        }

        is WebUIEvent.ShowFileChooser -> LaunchedEffect(event) {
            try {
                fileLauncher.launch(event.intent)
            } catch (_: Exception) {
                webUIState.onFileChooserResult(null)
            }
        }

        else -> {}
    }
}
