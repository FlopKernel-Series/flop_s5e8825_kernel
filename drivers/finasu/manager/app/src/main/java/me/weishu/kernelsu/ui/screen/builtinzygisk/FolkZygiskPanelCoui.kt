package me.weishu.kernelsu.ui.screen.builtinzygisk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.theme.CouiTheme
import java.text.DateFormat
import java.util.Date
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.FolkZygiskStatus
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.navigation3.LocalNavigator

@Composable
internal fun FolkZygiskPanelCoui(
    state: FolkZygiskPanelUiState,
    onRefresh: () -> Unit,
    onApply: (PanelAction) -> Unit,
    onExport: () -> Unit,
    onCopy: () -> Unit,
) {
    val navigator = LocalNavigator.current
    var pendingAction by remember { mutableStateOf<PanelAction?>(null) }
    val unknown = stringResource(R.string.selinux_status_unknown)
    val status = state.status
    val panel = state.panel
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    pendingAction?.let { action ->
        CouiDialog(
            visible = true,
            onDismissRequest = { pendingAction = null },
            title = stringResource(action.title),
            message = stringResource(action.consequence),
            confirmAction = CouiDialogAction(
                text = stringResource(R.string.confirm),
                onClick = {
                    pendingAction = null
                    onApply(action)
                },
            ),
            dismissAction = CouiDialogAction(
                text = stringResource(android.R.string.cancel),
                onClick = { pendingAction = null },
            ),
            dark = CouiTheme.isDark,
        ) {}
    }

    ManagerPageScaffold(
        title = stringResource(R.string.settings_folk_zygisk),
        navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
        actions = {
            ManagerTopBarButton(onClick = onRefresh, enabled = !state.busy) {
                Icon(Icons.Filled.Refresh, stringResource(R.string.nomount_refresh))
            }
        },
    ) { modifier ->
        Column(
            modifier = modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatusSectionCoui(state, status, panel, unknown)
            if (panel != null) {
                ModuleSectionCoui(panel)
                if (panel.actions.isNotEmpty()) {
                    ActionSectionCoui(panel.actions, state.busy) { pendingAction = it }
                }
            }
            DiagnosticsSectionCoui(hasStatus = panel != null, onExport, onCopy)
        }
    }
}

@Composable
private fun StatusSectionCoui(
    state: FolkZygiskPanelUiState,
    status: FolkZygiskStatus?,
    panel: PanelState?,
    unknown: String,
) {
    val phase = panel?.phase
    val hint = when (phase) {
        Phase.External -> stringResource(phase.hint, status!!.externalProviders.joinToString())
        Phase.Protected -> stringResource(phase.hint, status!!.startupFailures)
        null -> stringResource(if (state.readError) R.string.folkzygisk_read_error else R.string.folkzygisk_loading)
        else -> stringResource(phase.hint)
    }
    val footer = listOfNotNull(
        hint,
        state.checked?.let { stringResource(R.string.fz_checked, DateFormat.getDateTimeInstance().format(Date(it))) },
        status?.takeIf { !state.readError && (it.startupBlocked || it.startupFailures > 0 || it.startupFailureCode != null) }?.let {
            stringResource(R.string.fz_failures, it.startupFailures, it.startupFailureCode ?: unknown)
        },
        status?.startupFailureCode?.takeUnless { state.readError }?.let { stringResource(failureHint(it)) },
        state.message?.let { stringResource(it) },
    ).joinToString("\n")
    val nextBoot = status?.let {
        stringResource(if (it.enabled) R.string.folkzygisk_next_enabled else R.string.folkzygisk_next_disabled)
    }

    SegmentedColumn(footer = footer) {
        item {
            SegmentedListItem(
                headlineContent = { Text(stringResource(phase?.title ?: R.string.folkzygisk_unverified)) },
                supportingContent = nextBoot?.let { { Text(it) } },
                leadingContent = { Icon(Icons.Filled.Code, null) },
            )
        }
        if (status != null) {
            item { InfoRowCoui(Icons.Filled.Tag, stringResource(R.string.home_version), status.engineVersion ?: unknown) }
            item {
                InfoRowCoui(
                    Icons.Filled.FolderOpen,
                    stringResource(R.string.fz_asset),
                    when (status.matchesAssets) {
                        true -> stringResource(R.string.fz_match)
                        false -> stringResource(R.string.fz_update)
                        null -> unknown
                    },
                )
            }
            item(visible = status.pendingRestart || status.rebootRequired == true) {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.folkzygisk_reboot_required)) },
                    leadingContent = { Icon(Icons.Filled.RestartAlt, null) },
                )
            }
            for (abi in panel?.abis.orEmpty()) item(key = abi.bits) {
                InfoRowCoui(
                    Icons.Filled.Memory,
                    stringResource(R.string.fz_abi, abi.bits),
                    listOfNotNull(
                        stringResource(abi.label),
                        abi.reason,
                        stringResource(
                            R.string.fz_pids,
                            abi.daemonPid?.toString() ?: unknown,
                            abi.zygotePid?.toString() ?: unknown,
                        ),
                    ).joinToString("\n"),
                )
            }
        }
    }
}

@Composable
private fun ModuleSectionCoui(panel: PanelState) {
    SegmentedColumn(title = stringResource(R.string.module)) {
        if (panel.modules.isEmpty()) item {
            InfoRowCoui(Icons.Filled.Extension, stringResource(R.string.settings_folk_zygisk), stringResource(R.string.fz_no_modules))
        } else for (module in panel.modules) item(key = module.title) {
            InfoRowCoui(Icons.Filled.Extension, module.title, stringResource(R.string.fz_module_bits, module.abis))
        }
    }
}

@Composable
private fun ActionSectionCoui(
    actions: List<PanelAction>,
    busy: Boolean,
    onAction: (PanelAction) -> Unit,
) {
    SegmentedColumn(title = stringResource(R.string.action)) {
        for (action in actions) item(key = action.name) {
            SegmentedListItem(
                enabled = !busy,
                onClick = { onAction(action) },
                headlineContent = { Text(stringResource(action.title)) },
                supportingContent = { Text(stringResource(action.consequence)) },
                leadingContent = { Icon(action.icon, null) },
            )
        }
    }
}

@Composable
private fun DiagnosticsSectionCoui(hasStatus: Boolean, onExport: () -> Unit, onCopy: () -> Unit) {
    SegmentedColumn(title = stringResource(R.string.uts_view_diagnostics)) {
        item {
            SegmentedListItem(
                onClick = onExport,
                headlineContent = { Text(stringResource(R.string.save_log)) },
                supportingContent = { Text(stringResource(R.string.fz_log_hint)) },
                leadingContent = { Icon(Icons.Filled.Save, null) },
            )
        }
        item(visible = hasStatus) {
            SegmentedListItem(
                onClick = onCopy,
                headlineContent = { Text(stringResource(R.string.fz_copy)) },
                supportingContent = { Text(stringResource(R.string.fz_copy_hint)) },
                leadingContent = { Icon(Icons.Filled.ContentCopy, null) },
            )
        }
    }
}

@Composable
private fun InfoRowCoui(icon: ImageVector, title: String, value: String) {
    SegmentedListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(value) },
        leadingContent = { Icon(icon, null) },
    )
}
