package me.weishu.kernelsu.ui.webui

import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog

@Composable
fun HandleWebUIEventMaterial(
    webUIState: WebUIState,
    fileLauncher: ActivityResultLauncher<Intent>
) {
    when (val event = webUIState.uiEvent) {
        is WebUIEvent.ShowAlert -> {
            val showDialog = remember(event) { mutableStateOf(true) }
            if (showDialog.value) {
                FolkAlertDialog(
                    onDismissRequest = {
                        webUIState.onAlertResult()
                        showDialog.value = false
                    },
                    message = event.message,
                    confirmText = stringResource(R.string.confirm),
                    onConfirm = {
                        webUIState.onAlertResult()
                        showDialog.value = false
                    },
                )
            }
        }

        is WebUIEvent.ShowConfirm -> {
            val showDialog = remember(event) { mutableStateOf(true) }
            if (showDialog.value) {
                FolkAlertDialog(
                    onDismissRequest = {
                        webUIState.onConfirmResult(false)
                        showDialog.value = false
                    },
                    message = event.message,
                    confirmText = stringResource(R.string.confirm),
                    onConfirm = {
                        webUIState.onConfirmResult(true)
                        showDialog.value = false
                    },
                    dismissText = stringResource(android.R.string.cancel),
                    onDismiss = {
                        webUIState.onConfirmResult(false)
                        showDialog.value = false
                    },
                )
            }
        }

        is WebUIEvent.ShowPrompt -> {
            val showDialog = remember(event) { mutableStateOf(true) }
            val state = remember(event) { mutableStateOf(event.defaultValue) }
            if (showDialog.value) {
                FolkAlertDialog(
                    onDismissRequest = {
                        webUIState.onPromptResult(null)
                        showDialog.value = false
                    },
                    confirmText = stringResource(R.string.confirm),
                    onConfirm = {
                        webUIState.onPromptResult(state.value)
                        showDialog.value = false
                    },
                    dismissText = stringResource(android.R.string.cancel),
                    onDismiss = {
                        webUIState.onPromptResult(null)
                        showDialog.value = false
                    },
                    content = {
                        OutlinedTextField(
                            label = { Text(event.message) },
                            value = state.value,
                            onValueChange = { state.value = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                )
            }
        }

        is WebUIEvent.ShowFileChooser -> {
            LaunchedEffect(event) {
                try {
                    fileLauncher.launch(event.intent)
                } catch (_: Exception) {
                    webUIState.onFileChooserResult(null)
                }
            }
        }

        else -> {}
    }
}
