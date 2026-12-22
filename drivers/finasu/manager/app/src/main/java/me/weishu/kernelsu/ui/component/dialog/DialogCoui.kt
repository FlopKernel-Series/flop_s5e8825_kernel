package me.weishu.kernelsu.ui.component.dialog

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.dialog.LoadingDialog as CouiLoadingDialog
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.markdown.MarkdownContent

@Composable
fun LoadingDialogCoui(showDialog: MutableState<Boolean>) {
    val backdrop = rememberCouiWindowBackdrop()
    CouiLoadingDialog(
        visible = showDialog.value,
        message = stringResource(R.string.processing),
        backdrop = backdrop,
        material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
            CouiDialogDefaults.material(CouiTheme.isDark)
        } else null,
    )
}

@Composable
internal fun ConfirmDialogCoui(
    visuals: ConfirmDialogVisuals,
    confirm: () -> Unit,
    dismiss: () -> Unit,
    showDialog: MutableState<Boolean>,
) {
    val close: () -> Unit = {
        dismiss()
        showDialog.value = false
    }
    val accept: () -> Unit = {
        confirm()
        showDialog.value = false
    }
    val confirmText = visuals.confirm ?: stringResource(android.R.string.ok)
    val dismissText = visuals.dismiss ?: stringResource(android.R.string.cancel)
    val backdrop = rememberCouiWindowBackdrop()
    val material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
        CouiDialogDefaults.material(CouiTheme.isDark)
    } else null
    val useMarkdown = visuals.isHtml || visuals.isMarkdown
    CouiDialog(
        visible = showDialog.value,
        onDismissRequest = { if (showDialog.value) close() },
        title = visuals.title,
        message = visuals.content.takeUnless { useMarkdown },
        confirmAction = CouiDialogAction(
            text = confirmText,
            onClick = accept,
            enabled = showDialog.value,
            style = CouiButtonStyle.Primary,
        ),
        dismissAction = CouiDialogAction(dismissText, close, enabled = showDialog.value),
        backdrop = backdrop,
        material = material,
    ) {
        if (useMarkdown) {
            // The dialog measures its content with an unbounded height, which a scrollable child
            // rejects; this gives the markdown its own viewport inside the dialog's height budget.
            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val viewport = (if (landscape) {
                CouiDialogDefaults.landscapeMaxHeight
            } else {
                CouiDialogDefaults.maxHeight
            }) - 160.dp
            visuals.content?.let {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = viewport)
                        .padding(
                            start = CouiDialogDefaults.contentPadding,
                            end = CouiDialogDefaults.contentPadding,
                            top = CouiDialogDefaults.titleBottom,
                            bottom = CouiDialogDefaults.messageBottom,
                        ),
                ) {
                    MarkdownContent(content = it, isMarkdown = !visuals.isHtml)
                }
            }
        }
    }
}
