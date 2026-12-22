package me.weishu.kernelsu.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.data.susfs.SusfsCapabilityState
import me.weishu.kernelsu.data.susfs.SusfsErrorKind
import me.weishu.kernelsu.data.susfs.SusfsInputs
import me.weishu.kernelsu.data.susfs.SusfsStatus
import me.weishu.kernelsu.data.susfs.susfsErrorKind
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.material.*
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.viewmodel.SusfsUiState
import me.weishu.kernelsu.ui.viewmodel.SusfsViewModel
import org.json.JSONObject

@Composable
internal fun susfsOperationLabel(status: String): String = stringResource(when (status) {
    "applied" -> R.string.susfs_acknowledged_boot
    "acknowledged_unknown" -> R.string.susfs_acknowledged_unknown
    "unknown" -> R.string.susfs_state_unknown
    "partial" -> R.string.susfs_partial_acknowledged
    "skipped" -> R.string.susfs_skipped
    "failed" -> R.string.susfs_failed
    "pending_reboot" -> R.string.susfs_pending
    "deferred" -> R.string.susfs_deferred
    "idle" -> R.string.susfs_idle
    else -> R.string.susfs_saved
})

internal fun susfsProviderLabelResource(status: SusfsStatus): Int = when {
    status.protocol == "not_detected" -> R.string.susfs_provider_not_detected
    status.protocol == "compatible" && status.implementation == "builtin" -> R.string.susfs_provider_builtin
    status.protocol == "compatible" && status.implementation == "lkm" -> R.string.susfs_provider_lkm
    else -> R.string.susfs_provider_unknown
}

internal fun susfsControllerLabelResource(status: SusfsStatus): Int = when {
    status.pendingOwner != null -> R.string.susfs_owner_pending
    status.ownership == "builtin" -> R.string.susfs_owner_builtin
    status.ownership == "external" -> R.string.susfs_owner_external
    else -> R.string.susfs_owner_unknown
}

internal fun susfsControllerHintResource(status: SusfsStatus): Int = when {
    status.pendingOwner != null -> R.string.susfs_owner_pending_reason
    status.ownership == "builtin" -> R.string.susfs_ownership
    status.ownership == "external" -> R.string.susfs_owner_external_reason
    else -> R.string.susfs_ownership_unconfirmed
}

internal fun susfsOwnershipMessageResource(action: String): Int = when (action) {
    "confirm" -> R.string.susfs_owner_confirm_message
    "cancel" -> R.string.susfs_owner_cancel_message
    else -> R.string.susfs_owner_switch_message
}

internal val susfsPages = listOf(R.string.susfs_overview, R.string.susfs_settings,
    R.string.susfs_tab_paths, R.string.susfs_tab_spoof, R.string.susfs_tab_redirect, R.string.susfs_tab_extensions)

internal data class SusfsShellState(
    val draft: String? = null,
    val draftPreview: String? = null,
    val draftWarnings: String? = null,
    val confirmApplyAfterSave: Boolean = false,
    val ownershipAction: String? = null,
    val restoreSchema1: Boolean = false,
)

internal class SusfsScreenActions(
    val importConfig: () -> Unit,
    val exportConfig: () -> Unit,
    val requestOwnership: (String) -> Unit,
    val dismissOwnership: () -> Unit,
    val confirmOwnership: (String) -> Unit,
    val requestApplyAfterSave: () -> Unit,
    val dismissApplyAfterSave: () -> Unit,
    val applySaved: () -> Unit,
    val requestRestoreSchema1: () -> Unit,
    val dismissRestoreSchema1: () -> Unit,
    val restoreSchema1: () -> Unit,
    val saveDraft: (String) -> Unit,
    val dismissDraft: () -> Unit,
    val dismissUnameApply: () -> Unit,
    val confirmUnameApply: () -> Unit,
)

@Composable
fun SusfsScreen() {
    val vm = viewModel<SusfsViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { susfsPages.size }
    // Keep all six positions outside pager composition: distant pages may be disposed.
    val scrolls = susfsPages.map { rememberScrollState() }
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    var draftPreview by rememberSaveable { mutableStateOf<String?>(null) }
    var draftWarnings by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmApplyAfterSave by rememberSaveable { mutableStateOf(false) }
    var ownershipAction by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreSchema1 by rememberSaveable { mutableStateOf(false) }
    val config = remember(state.config) { state.config?.let(::JSONObject) }
    val writable = state.status.writable && !state.busy && config != null
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(4096)
                        while (buffer.size() <= 128 * 1024) {
                            val count = input.read(chunk, 0, minOf(chunk.size, 128 * 1024 + 1 - buffer.size()))
                            if (count < 0) break
                            buffer.write(chunk, 0, count)
                        }
                        require(buffer.size() <= 128 * 1024) { "Configuration exceeds 128 KiB" }
                        buffer.toByteArray().toString(Charsets.UTF_8)
                    } ?: error("Cannot read configuration")
                }
                var warnings: String? = null
                val preview = runCatching { SusfsInputs.preview(text) }.getOrElse {
                    val response = JSONObject(me.weishu.kernelsu.data.susfs.SusfsRepository().preview(text))
                    warnings = response.optJSONArray("warnings")?.let { values ->
                        List(values.length()) { values.getString(it) }.joinToString("\n")
                    }
                    response.getJSONObject("config")
                }
                draft = text
                draftPreview = preview.toString()
                draftWarnings = warnings
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { vm.message(e.message ?: "Import failed") }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            try {
                // Export a fresh saved file, not the screen's potentially obsolete snapshot.
                val text = me.weishu.kernelsu.data.susfs.SusfsRepository().export()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        ?: error("Cannot write configuration")
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { vm.message(e.message ?: "Export failed") }
        }
    }
    LifecycleResumeEffect(Unit) { vm.refresh(); onPauseOrDispose { } }

    val shell = SusfsShellState(
        draft = draft,
        draftPreview = draftPreview,
        draftWarnings = draftWarnings,
        confirmApplyAfterSave = confirmApplyAfterSave,
        ownershipAction = ownershipAction,
        restoreSchema1 = restoreSchema1,
    )
    val dismissDraft: () -> Unit = {
        draft = null
        draftPreview = null
        draftWarnings = null
    }
    val actions = SusfsScreenActions(
        importConfig = { import.launch(arrayOf("application/json", "text/plain")) },
        exportConfig = { export.launch("finasu-susfs.json") },
        requestOwnership = { ownershipAction = it },
        dismissOwnership = { ownershipAction = null },
        confirmOwnership = { action ->
            when (action) {
                "confirm" -> vm.confirmOwnership()
                "cancel" -> vm.cancelOwnership()
                else -> vm.switchOwnership(action)
            }
            ownershipAction = null
        },
        requestApplyAfterSave = { confirmApplyAfterSave = true },
        dismissApplyAfterSave = { confirmApplyAfterSave = false },
        applySaved = {
            confirmApplyAfterSave = false
            vm.apply()
        },
        requestRestoreSchema1 = { restoreSchema1 = true },
        dismissRestoreSchema1 = { restoreSchema1 = false },
        restoreSchema1 = {
            restoreSchema1 = false
            vm.restoreSchema1()
        },
        saveDraft = { text -> vm.save(text); dismissDraft() },
        dismissDraft = dismissDraft,
        dismissUnameApply = vm::dismissPendingUnameApply,
        confirmUnameApply = vm::confirmPendingUnameApply,
    )

    if (LocalUiSkin.current == UiSkin.COUI) {
        SusfsCoui(
            state = state,
            config = config,
            writable = writable,
            viewModel = vm,
            pager = pager,
            scrolls = scrolls,
            shell = shell,
            actions = actions,
        )
    } else {
        SusfsScreenMaterial(
            state = state,
            config = config,
            writable = writable,
            viewModel = vm,
            pager = pager,
            scrolls = scrolls,
            shell = shell,
            actions = actions,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SusfsScreenMaterial(
    state: SusfsUiState,
    config: JSONObject?,
    writable: Boolean,
    viewModel: SusfsViewModel,
    pager: PagerState,
    scrolls: List<ScrollState>,
    shell: SusfsShellState,
    actions: SusfsScreenActions,
) {
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    ExpressiveScaffold(topBar = {
        LargeFlexibleTopAppBar(
            title = { Text(stringResource(R.string.susfs_title)) },
            navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
            actions = { TextButton(enabled = !state.busy, onClick = viewModel::refresh) { Text(stringResource(R.string.susfs_refresh)) } },
            colors = expressiveTopAppBarColors(), scrollBehavior = scrollBehavior,
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).nestedScroll(scrollBehavior.nestedScrollConnection)) {
            SusfsNavigation(pager.currentPage) { page -> scope.launch { pager.animateScrollToPage(page) } }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            HorizontalPager(state = pager, modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) { page ->
                SusfsPage(scrolls[page]) {
                    SusfsNotice(state, actions.requestApplyAfterSave)
                    when (page) {
                        0 -> SusfsOverview(state, config, writable, viewModel, actions)
                        1 -> {
                            SusfsBasicPage(config, state.status, writable, viewModel)
                            SusfsPriorityUidSection(config, state.status, writable, viewModel)
                            SusfsUnameSection(
                                config,
                                state.status,
                                writable,
                                state.kernelFacts,
                                state.kernelFactsLoading,
                                state.kernelFactsError,
                                viewModel,
                            )
                            SusfsCmdlineSection(
                                config,
                                state.status,
                                writable,
                                state.kernelFacts,
                                state.kernelFactsLoading,
                                state.kernelFactsError,
                                viewModel,
                            )
                        }
                        2 -> {
                            SusfsRuleSection("path", config, state.status, writable, viewModel)
                        }
                        3 -> {
                            SusfsRuleSection("map", config, state.status, writable, viewModel)
                            SusfsRuleSection("kstat", config, state.status, writable, viewModel)
                        }
                        4 -> SusfsRuleSection("redirect", config, state.status, writable, viewModel)
                        5 -> SusfsExtensionsPage(config, state.status, writable, viewModel)
                    }
                }
            }
        }
    }
    shell.ownershipAction?.let { action ->
        FolkAlertDialog(
            title = stringResource(R.string.susfs_owner_confirm_title),
            onDismissRequest = actions.dismissOwnership,
            message = stringResource(susfsOwnershipMessageResource(action)),
            confirmText = stringResource(R.string.susfs_owner_confirm),
            onConfirm = { actions.confirmOwnership(action) },
            confirmEnabled = !state.busy,
            busy = state.busy,
            dismissText = stringResource(R.string.susfs_cancel),
        )
    }
    shell.draft?.let { text ->
        val preview = remember(shell.draftPreview) { JSONObject(checkNotNull(shell.draftPreview)) }
        FolkAlertDialog(
            title = stringResource(R.string.susfs_import_preview),
            onDismissRequest = actions.dismissDraft,
            confirmText = stringResource(R.string.susfs_save),
            onConfirm = { actions.saveDraft(text) },
            confirmEnabled = state.status.canImport,
            busy = state.busy,
            dismissText = stringResource(R.string.susfs_cancel),
            content = {
                Text(stringResource(R.string.susfs_import_counts, preview.getJSONArray("rules").length(),
                    preview.getJSONObject("lkm").getJSONArray("hidden_modules").length(),
                    preview.getJSONObject("lkm").getJSONArray("mount_prefixes").length()))
                Text(stringResource(if (preview.getBoolean("automatic")) R.string.susfs_import_auto_on else R.string.susfs_import_auto_off))
                shell.draftWarnings?.let {
                    Text(stringResource(R.string.susfs_import_converted))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.susfs_import_warning))
            },
        )
    }
    if (state.pendingUnameApply) {
        FolkAlertDialog(
            title = stringResource(R.string.susfs_uts_apply_confirm_title),
            onDismissRequest = viewModel::dismissPendingUnameApply,
            message = stringResource(R.string.susfs_uts_apply_confirm_message),
            confirmText = stringResource(R.string.susfs_uts_apply_confirm_action),
            onConfirm = viewModel::confirmPendingUnameApply,
            busy = state.busy,
            dismissText = stringResource(R.string.susfs_cancel),
        )
    }
    if (shell.confirmApplyAfterSave) {
        FolkAlertDialog(
            title = stringResource(R.string.susfs_apply_saved_title),
            onDismissRequest = actions.dismissApplyAfterSave,
            message = stringResource(R.string.susfs_apply_saved_message),
            confirmText = stringResource(R.string.susfs_apply_saved_action),
            onConfirm = actions.applySaved,
            confirmEnabled = state.status.writable,
            busy = state.busy,
            dismissText = stringResource(R.string.susfs_cancel),
        )
    }
    if (shell.restoreSchema1) {
        FolkAlertDialog(
            title = stringResource(R.string.susfs_restore_schema1_title),
            onDismissRequest = actions.dismissRestoreSchema1,
            message = stringResource(R.string.susfs_restore_schema1_message),
            confirmText = stringResource(R.string.susfs_restore_schema1_action),
            onConfirm = actions.restoreSchema1,
            confirmEnabled = state.status.canImport,
            busy = state.busy,
            destructive = true,
            dismissText = stringResource(R.string.susfs_cancel),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SusfsNavigation(selected: Int, onSelect: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    PrimaryScrollableTabRow(
        selectedTabIndex = selected,
        containerColor = folkTabRowContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        edgePadding = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        susfsPages.forEachIndexed { index, title ->
            Tab(
                selected = selected == index,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onSelect(index)
                },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                text = {
                    Text(
                        text = stringResource(title),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
private fun SusfsPage(scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll).wrapContentWidth(Alignment.CenterHorizontally)
        .widthIn(max = 840.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
}

@Composable
internal fun susfsDisabledReason(status: SusfsStatus, supported: Boolean, writable: Boolean? = null): String? = when {
    status.protocol == "root_unavailable" -> stringResource(R.string.susfs_root)
    status.protocol == "unknown_protocol" -> stringResource(R.string.susfs_readonly)
    status.protocol == "not_detected" -> stringResource(R.string.susfs_absent)
    status.protocol != "compatible" -> stringResource(R.string.susfs_probe)
    status.error != null -> stringResource(R.string.susfs_config_invalid)
    status.ownership == "external" -> stringResource(R.string.susfs_owner_external_reason)
    status.ownership == "unknown" -> stringResource(R.string.susfs_owner_unknown_reason)
    status.pendingOwner != null -> stringResource(R.string.susfs_owner_pending_reason)
    writable == false -> stringResource(R.string.susfs_busy_reason)
    !supported -> stringResource(R.string.susfs_unsupported)
    else -> null
}

@Composable
private fun SusfsNotice(state: SusfsUiState, onApplyAfterSave: () -> Unit) {
    val reason = susfsDisabledReason(state.status, true)
    if (reason != null || state.message != null || state.savedNotice) {
        SegmentedColumn {
            reason?.let { item { SegmentedListItem(headlineContent = { Text(it) },
                supportingContent = state.status.error?.let { detail -> ({ Text(detail) }) },
                leadingContent = { Icon(Icons.Rounded.Info, null) }) } }
            state.message?.let { message ->
                item {
                    SegmentedListItem(
                        headlineContent = { Text(message, color = MaterialTheme.colorScheme.error) },
                        supportingContent = { Text(susfsErrorHint(message)) },
                    )
                }
            }
            if (state.savedNotice) item { SegmentedListItem(headlineContent = { Text(stringResource(R.string.susfs_save_success)) },
                supportingContent = { Text(stringResource(R.string.susfs_save_success_hint)) }) }
            if (state.savedNotice && state.status.writable) item {
                SegmentedListItem(
                    enabled = !state.busy,
                    onClick = onApplyAfterSave,
                    headlineContent = { Text(stringResource(R.string.susfs_apply_saved)) },
                    leadingContent = { Icon(Icons.Rounded.PlayArrow, null) },
                )
            }
        }
    }
}

@Composable
private fun SusfsOverview(
    state: SusfsUiState,
    config: JSONObject?,
    writable: Boolean,
    vm: SusfsViewModel,
    actions: SusfsScreenActions,
) {
    val status = state.status
    val provider = stringResource(susfsProviderLabelResource(status))
    SegmentedColumn(title = stringResource(R.string.susfs_overview)) {
        item { SegmentedListItem(headlineContent = { Text(stringResource(when (status.protocol) {
            "compatible" -> R.string.susfs_compatible
            "not_detected" -> R.string.susfs_absent
            "unknown_protocol" -> R.string.susfs_readonly
            "root_unavailable" -> R.string.susfs_root
            else -> R.string.susfs_probe
        })) }, supportingContent = { Text(listOf(
            stringResource(R.string.susfs_provider_label, provider),
            listOf(status.version, status.variant).filter(String::isNotEmpty).joinToString(" · "),
            if (status.protocol == "compatible" && !status.audited) {
                stringResource(R.string.susfs_unaudited)
            } else "",
        ).filter(String::isNotEmpty).joinToString("\n")) },
            leadingContent = { Icon(Icons.Rounded.VisibilityOff, null) }) }
        if (status.detected && status.management != "idle") item {
            val hint = susfsOperationHintResource(status)
            SegmentedListItem(
                headlineContent = { Text(susfsOperationLabel(status.management)) },
                supportingContent = { hint?.let { Text(stringResource(it)) } },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.ReceiptLong, null) },
            )
        }
        item { SegmentedListItem(headlineContent = { Text(stringResource(susfsControllerLabelResource(status))) },
            supportingContent = { Text(stringResource(susfsControllerHintResource(status))) },
        ) }
        if (status.pendingOwner != null) item { SegmentedListItem(
            enabled = status.switchReady && !state.busy,
            onClick = { actions.requestOwnership("confirm") },
            headlineContent = { Text(stringResource(R.string.susfs_owner_confirm)) },
            supportingContent = { Text(stringResource(if (status.switchReady) R.string.susfs_owner_ready else R.string.susfs_owner_reboot)) },
        ) } else if (status.ownership in setOf("builtin", "external")) item { SegmentedListItem(
            enabled = !state.busy,
            onClick = { actions.requestOwnership(if (status.ownership == "builtin") "external" else "builtin") },
            headlineContent = { Text(stringResource(if (status.ownership == "builtin") R.string.susfs_owner_to_external else R.string.susfs_owner_to_builtin)) },
            supportingContent = { Text(stringResource(R.string.susfs_owner_switch_hint)) },
        ) }
        if (status.pendingOwner != null) item { SegmentedListItem(
            enabled = !state.busy,
            onClick = { actions.requestOwnership("cancel") },
            headlineContent = { Text(stringResource(R.string.susfs_owner_cancel)) },
        ) }
        item { SegmentedListItem(headlineContent = { Text(when {
            config == null -> stringResource(R.string.susfs_config_unavailable)
            !status.configured -> stringResource(R.string.susfs_config_none)
            else -> stringResource(R.string.susfs_saved_counts, config.getJSONArray("rules").length())
        }) }) }
        item { SegmentedSwitchItem(title = stringResource(R.string.susfs_automatic),
            summary = stringResource(R.string.susfs_automatic_hint), checked = status.automatic, enabled = writable,
            onCheckedChange = { value -> vm.change { it.put("automatic", value) } }) }
        item { SegmentedListItem(enabled = writable && !Natives.isSafeMode, onClick = vm::apply,
            headlineContent = { Text(stringResource(R.string.susfs_apply)) },
            supportingContent = { Text(stringResource(if (Natives.isSafeMode) R.string.susfs_safe_mode else R.string.susfs_apply_hint)) },
            leadingContent = { Icon(Icons.Rounded.PlayArrow, null) }) }
    }
    (state.report ?: status.receipt)?.let { report ->
        SegmentedColumn(title = stringResource(R.string.susfs_last_report)) {
            item { SegmentedListItem(headlineContent = { Text(susfsOperationLabel(report.status)) },
                supportingContent = {
                    Text(listOf(
                        stringResource(R.string.susfs_report_counts, report.applied.size,
                            report.failures.size, report.skipped.size, report.deferred.size,
                            report.pendingReboot.size),
                        stringResource(if (state.report == null) R.string.susfs_report_persisted_hint
                            else R.string.susfs_report_hint),
                    ).joinToString("\n"))
                }) }
            report.applied.forEach { key -> item(key = "ok:$key") { SegmentedListItem(
                headlineContent = { Text(susfsOperationName(key)) }, supportingContent = { Text(stringResource(R.string.susfs_acknowledged)) },
                leadingContent = { Icon(Icons.Rounded.CheckCircle, null) }) } }
            report.failures.forEach { (key, error) -> item(key = "error:$key") { SegmentedListItem(
                headlineContent = { Text(susfsOperationName(key)) }, supportingContent = { Text(error, color = MaterialTheme.colorScheme.error) },
                leadingContent = { Icon(Icons.Rounded.ErrorOutline, null) }) } }
            report.skipped.forEach { (key, reason) -> item(key = "skipped:$key") { SegmentedListItem(
                headlineContent = { Text(susfsOperationName(key)) },
                supportingContent = { Text(reason.ifBlank { stringResource(R.string.susfs_skipped) }) },
                leadingContent = { Icon(Icons.Rounded.Block, null) }) } }
            report.deferred.forEach { key -> item(key = "deferred:$key") { SegmentedListItem(
                headlineContent = { Text(susfsOperationName(key)) }, supportingContent = { Text(stringResource(R.string.susfs_deferred)) },
                leadingContent = { Icon(Icons.Rounded.Schedule, null) }) } }
            report.pendingReboot.forEach { key -> item(key = "pending:$key") { SegmentedListItem(
                headlineContent = { Text(susfsOperationName(key)) }, supportingContent = { Text(stringResource(R.string.susfs_pending)) },
                leadingContent = { Icon(Icons.Rounded.Schedule, null) }) } }
        }
    }
    SegmentedColumn(title = stringResource(R.string.susfs_config)) {
        item { SegmentedListItem(enabled = status.canImport && !state.busy, onClick = actions.importConfig,
            headlineContent = { Text(stringResource(R.string.susfs_import)) }, leadingContent = { Icon(Icons.Rounded.FileOpen, null) }) }
        item { SegmentedListItem(enabled = config != null && !state.busy, onClick = actions.exportConfig,
            headlineContent = { Text(stringResource(R.string.susfs_export)) }, leadingContent = { Icon(Icons.Rounded.SaveAlt, null) }) }
        if (status.schema1BackupAvailable) item {
            SegmentedListItem(
                enabled = status.canImport && !state.busy,
                onClick = actions.requestRestoreSchema1,
                headlineContent = { Text(stringResource(R.string.susfs_restore_schema1)) },
                supportingContent = { Text(stringResource(R.string.susfs_restore_schema1_hint)) },
                leadingContent = { Icon(Icons.Rounded.Restore, null) },
            )
        }
    }
    val staticFieldNames = susfsStaticFieldNames(status.capabilities.staticKstatFields)
    SegmentedColumn(title = stringResource(R.string.susfs_capabilities)) {
        item(key = "capability:priority_uid_filter") {
            val state = status.priorityUidState
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.susfs_priority_title)) },
                supportingContent = { Text(stringResource(when (state) {
                    SusfsCapabilityState.Available -> R.string.susfs_available
                    SusfsCapabilityState.Unavailable -> R.string.susfs_unavailable
                    SusfsCapabilityState.Unknown -> R.string.susfs_state_unknown
                })) },
                leadingContent = { Icon(when (state) {
                    SusfsCapabilityState.Available -> Icons.Rounded.CheckCircle
                    SusfsCapabilityState.Unavailable -> Icons.Rounded.Block
                    SusfsCapabilityState.Unknown -> Icons.Rounded.Info
                }, null) },
            )
        }
        val capabilities = listOf(
            Triple(R.string.susfs_hide_mounts, status.capabilities.hideMounts, null),
            Triple(R.string.susfs_logging, status.capabilities.logging, null),
            Triple(R.string.susfs_avc, status.capabilities.avcSpoof, null),
            Triple(R.string.susfs_uname, status.capabilities.uname, null),
            Triple(R.string.susfs_cmdline, status.capabilities.cmdline, null),
            Triple(R.string.susfs_path_rules, status.capabilities.path, null),
            Triple(R.string.susfs_map_rules, status.capabilities.map, null),
            Triple(R.string.susfs_kstat_rules, status.capabilities.dynamicKstat, null),
            Triple(R.string.susfs_clone, status.capabilities.fullClone, null),
            Triple(R.string.susfs_static_title, status.capabilities.staticKstat,
                staticFieldNames.ifEmpty { null }),
            Triple(R.string.susfs_redirect_rules, status.capabilities.redirect,
                status.capabilities.redirectUidSchemes.joinToString().ifEmpty { null }),
            Triple(R.string.susfs_modules, status.capabilities.hiddenModules, null),
            Triple(R.string.susfs_prefixes, status.capabilities.mountPrefixes, null),
        )
        capabilities.forEachIndexed { index, (title, supported, detail) -> item(key = "capability:$index") {
            val unconfirmed = title == R.string.susfs_avc && status.capabilities.avcSpoofUnconfirmed
            SegmentedListItem(
                headlineContent = { Text(stringResource(title)) },
                supportingContent = {
                    Text(listOfNotNull(
                        stringResource(when {
                            supported -> R.string.susfs_available
                            unconfirmed -> R.string.susfs_state_unknown
                            else -> R.string.susfs_unavailable
                        }),
                        detail,
                    ).joinToString(" · "))
                },
                leadingContent = { Icon(
                    when {
                        supported -> Icons.Rounded.CheckCircle
                        unconfirmed -> Icons.Rounded.Info
                        else -> Icons.Rounded.Block
                    },
                    null,
                ) },
            )
        } }
    }
}

@Composable
internal fun susfsStaticFieldNames(fields: List<String>): String {
    val names = mutableListOf<String>()
    for (field in fields) {
        names += when (field) {
            "size" -> stringResource(R.string.susfs_field_size)
            "ctime_sec" -> stringResource(R.string.susfs_field_ctime)
            else -> field
        }
    }
    return names.joinToString()
}

@Composable
internal fun susfsErrorHint(message: String): String = stringResource(when (susfsErrorKind(message)) {
    SusfsErrorKind.Capability -> R.string.susfs_error_capability
    SusfsErrorKind.StaticKstat -> R.string.susfs_error_static
    SusfsErrorKind.PendingReboot -> R.string.susfs_error_reboot
    SusfsErrorKind.Uts -> R.string.susfs_error_uts
    SusfsErrorKind.Ownership -> R.string.susfs_error_ownership
    SusfsErrorKind.Busy -> R.string.susfs_error_busy
    SusfsErrorKind.Timeout -> R.string.susfs_error_timeout
    SusfsErrorKind.Validation -> R.string.susfs_error_validation
    SusfsErrorKind.Root -> R.string.susfs_error_root
    SusfsErrorKind.Unknown -> R.string.susfs_error_hint
})

internal fun susfsOperationHintResource(status: SusfsStatus): Int? = when {
    status.management == "partial" -> R.string.susfs_partial_hint
    status.management == "skipped" -> R.string.susfs_skipped_hint
    status.management == "idle" -> R.string.susfs_idle_hint
    status.management == "deferred" -> R.string.susfs_deferred_hint
    status.management == "saved" && !status.automatic -> R.string.susfs_saved_reboot
    status.management == "saved" || status.management == "pending_reboot" -> null
    status.management == "failed" || status.management == "unknown" -> R.string.susfs_error_hint
    status.implementation == "lkm" -> R.string.susfs_lkm_ack_hint
    else -> R.string.susfs_ack_hint
}

@Composable
internal fun susfsOperationName(key: String): String {
    val prefix = key.substringBefore(':')
    val name = stringResource(when (prefix) {
        "path" -> R.string.susfs_path_rules
        "map" -> R.string.susfs_map_rules
        "kstat" -> R.string.susfs_kstat_rules
        "static_kstat" -> R.string.susfs_static_title
        "redirect" -> R.string.susfs_redirect_rules
        "module" -> R.string.susfs_modules
        "prefix" -> R.string.susfs_prefixes
        "uname" -> R.string.susfs_uname
        "cmdline" -> R.string.susfs_cmdline
        "hide_mounts" -> R.string.susfs_hide_mounts
        "logging" -> R.string.susfs_logging
        "avc_spoof" -> R.string.susfs_avc
        else -> R.string.susfs_rules
    })
    return if (':' in key) "$name · ${key.substringAfter(':')}" else name
}
