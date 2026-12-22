package me.weishu.kernelsu.ui.component.uninstalldialog

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.LocalCouiListSurface
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.flash.FlashIt
import me.weishu.kernelsu.ui.screen.flash.UninstallType
import me.weishu.kernelsu.ui.screen.flash.UninstallType.PERMANENT
import me.weishu.kernelsu.ui.screen.flash.UninstallType.RESTORE_STOCK_IMAGE

@Composable
internal fun UninstallDialogCoui(
    show: Boolean,
    onDismissRequest: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val resources = LocalResources.current
    val options = listOf(PERMANENT, RESTORE_STOCK_IMAGE)
    val runType = remember { mutableStateOf<UninstallType?>(null) }

    val confirmDialog = rememberConfirmDialog(
        onConfirm = {
            onDismissRequest()
            runType.value?.let { type ->
                when (type) {
                    PERMANENT -> navigator.push(Route.Flash(FlashIt.FlashUninstall))
                    RESTORE_STOCK_IMAGE -> navigator.push(Route.Flash(FlashIt.FlashRestore))
                    else -> Unit
                }
            }
            runType.value = null
        },
        onDismiss = { runType.value = null },
    )

    val backdrop = rememberCouiWindowBackdrop()
    CouiDialog(
        visible = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.settings_uninstall),
        confirmAction = CouiDialogAction(
            text = stringResource(android.R.string.cancel),
            onClick = onDismissRequest,
            enabled = show,
        ),
        backdrop = backdrop,
        material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
            CouiDialogDefaults.material(CouiTheme.isDark)
        } else null,
    ) {
        CompositionLocalProvider(LocalCouiListSurface provides true) {
            val titleIndent = CouiPageDefaults.rowPadding + CouiPageDefaults.iconSize + CouiPageDefaults.iconSpacing
            options.forEachIndexed { index, type ->
                if (index > 0) CouiDivider(startIndent = titleIndent)
                SegmentedListItem(
                    onClick = {
                        runType.value = type
                        confirmDialog.showConfirm(
                            title = resources.getString(type.title),
                            content = resources.getString(type.message),
                        )
                    },
                    headlineContent = { Text(stringResource(type.title)) },
                    supportingContent = { Text(stringResource(type.message)) },
                    leadingContent = { Icon(type.icon, null) },
                )
            }
        }
    }
}
