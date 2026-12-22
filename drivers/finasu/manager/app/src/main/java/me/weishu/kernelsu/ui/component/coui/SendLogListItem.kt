package me.weishu.kernelsu.ui.component.coui

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.itos.coui.sheet.BottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.dialog.rememberLoadingDialog
import me.weishu.kernelsu.ui.util.getBugreportFile
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private tailrec fun Context.findComponentActivity(): ComponentActivity? {
    return when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.findComponentActivity()
        else -> null
    }
}

@Composable
internal fun SendLogListItem(snackbarHostState: SnackbarHostState) {
    val context = LocalContext.current
    val activity = context.findComponentActivity()
    val logSaved = stringResource(R.string.log_saved)
    val saveLog = stringResource(R.string.save_log)
    val sendLog = stringResource(R.string.send_log)
    val loadingDialog = rememberLoadingDialog()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val exportBugreportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/gzip")
    ) { uri: Uri? ->
        if (uri == null) {
            return@rememberLauncherForActivityResult
        }
        val lifecycleScope = activity?.lifecycleScope ?: scope
        lifecycleScope.launch {
            loadingDialog.show()
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        getBugreportFile(context).inputStream().use {
                            it.copyTo(output)
                        }
                    }
                }
            } finally {
                loadingDialog.hide()
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(logSaved)
        }
    }
    val save: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH_mm")
        val current = LocalDateTime.now().format(formatter)
        exportBugreportLauncher.launch("KernelSU_bugreport_${current}.tar.gz")
    }
    val share: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        scope.launch {
            val bugreport = loadingDialog.withLoading {
                withContext(Dispatchers.IO) {
                    getBugreportFile(context)
                }
            }

            val uri: Uri = FileProvider.getUriForFile(
                context, "${BuildConfig.APPLICATION_ID}.fileprovider", bugreport
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_STREAM, uri)
                setDataAndType(uri, "application/gzip")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(shareIntent, sendLog))
        }
    }

    val sheetVisible = remember { mutableStateOf(false) }
    Box {
        CouiListItem(
            onClick = { sheetVisible.value = true },
            headlineContent = { Text(sendLog) },
            leadingContent = {
                Icon(Icons.Filled.Description, contentDescription = null)
            },
            trailingContent = { ManagerNextIcon() },
        )
        BottomSheet(
            visible = sheetVisible,
            onDismissRequest = { sheetVisible.value = false },
            titleContent = { Text(sendLog) },
        ) {
            CouiCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                CouiListItem(
                    onClick = {
                        sheetVisible.value = false
                        save()
                    },
                    headlineContent = { Text(saveLog) },
                    leadingContent = { Icon(Icons.Filled.Save, contentDescription = null) },
                )
                CouiListItem(
                    onClick = {
                        sheetVisible.value = false
                        share()
                    },
                    headlineContent = { Text(sendLog) },
                    leadingContent = { Icon(Icons.Filled.Share, contentDescription = null) },
                )
            }
        }
    }
}
