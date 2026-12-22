package me.weishu.kernelsu.ui.screen

import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.effect.CouiContour
import com.itos.coui.effect.CouiContourStyle
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.SpotlightPreset
import com.itos.coui.effect.rememberCouiSpotlight
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import kotlinx.coroutines.launch
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.susfs.SusfsCapabilityState
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.CouiLinearProgressIndicator
import me.weishu.kernelsu.ui.component.coui.ManagerLargeTopAppBar
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.viewmodel.SusfsUiState
import me.weishu.kernelsu.ui.viewmodel.SusfsViewModel
import org.json.JSONObject

@Composable
internal fun SusfsCoui(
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
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val scrollBehavior = rememberManagerTopBarScrollBehavior()

    ExpressiveScaffold(
        topBar = {
            ManagerLargeTopAppBar(
                title = stringResource(R.string.susfs_title),
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                actions = {
                    ManagerTopBarButton(onClick = viewModel::refresh, enabled = !state.busy) {
                        Icon(Icons.Rounded.Refresh, stringResource(R.string.susfs_refresh))
                    }
                },
                windowInsets = insets,
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = insets,
        topBarScrollBehavior = scrollBehavior,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            SusfsTabsCoui(pager.currentPage) { page ->
                scope.launch { pager.animateScrollToPage(page) }
            }
            if (state.busy) CouiLinearProgressIndicator()
            HorizontalPager(state = pager, modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) { page ->
                SusfsPageCoui(scrolls[page], bottomInset) {
                    SusfsNoticeCoui(state, actions.requestApplyAfterSave)
                    when (page) {
                        0 -> SusfsOverviewCoui(state, config, writable, viewModel, actions)
                        1 -> {
                            SusfsBasicPageCoui(config, state.status, writable, viewModel)
                            SusfsPriorityUidSectionCoui(config, state.status, writable, viewModel)
                            SusfsUnameSectionCoui(
                                config,
                                state.status,
                                writable,
                                state.kernelFacts,
                                state.kernelFactsLoading,
                                state.kernelFactsError,
                                viewModel,
                            )
                            SusfsCmdlineSectionCoui(
                                config,
                                state.status,
                                writable,
                                state.kernelFacts,
                                state.kernelFactsLoading,
                                state.kernelFactsError,
                                viewModel,
                            )
                        }
                        2 -> SusfsRuleSectionCoui("path", config, state.status, writable, viewModel)
                        3 -> {
                            SusfsRuleSectionCoui("map", config, state.status, writable, viewModel)
                            SusfsRuleSectionCoui("kstat", config, state.status, writable, viewModel)
                        }
                        4 -> SusfsRuleSectionCoui("redirect", config, state.status, writable, viewModel)
                        5 -> SusfsExtensionsPageCoui(config, state.status, writable, viewModel)
                    }
                }
            }
        }
    }
    SusfsShellDialogsCoui(state, shell, actions)
}

@Composable
private fun SusfsTabsCoui(selected: Int, onSelect: (Int) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) {
        val layout = listState.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.index == selected }
        val fullyVisible = item != null &&
            item.offset >= layout.viewportStartOffset &&
            item.offset + item.size <= layout.viewportEndOffset
        if (!fullyVisible && selected in susfsPages.indices) listState.animateScrollToItem(selected)
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(susfsPages) { index, title ->
            SusfsTabCoui(
                title = stringResource(title),
                selected = index == selected,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun SusfsTabCoui(title: String, selected: Boolean, onClick: () -> Unit) {
    val dark = CouiTheme.isDark
    val colors = CouiTheme.colorSchemeFor(dark)
    val surface = if (selected) colors.controlAccent else if (dark) Color(0x1AFFFFFF) else Color(0x14000000)
    val glow = LocalCouiContourGlowEnabled.current
    val contour = remember(glow) {
        if (glow && Build.VERSION.SDK_INT >= 33) CouiContour(style = CouiContourStyle.Button) else null
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val (lightInput, drawLight) = rememberCouiSpotlight(
        interactive = true,
        preset = if (selected) SpotlightPreset.OpaqueMedium1 else SpotlightPreset.OpaqueMedium2,
        dark = dark,
        cancelOnConsumedMove = true,
    )
    Box(
        Modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .then(lightInput)
            .clip(CouiCapsuleShape)
            .drawWithContent {
                drawRect(surface)
                if (contour != null && Build.VERSION.SDK_INT >= 33) {
                    paint.shader = contour.shader(
                        size = size,
                        density = density,
                        radiusPx = size.minDimension / 2f,
                        cornerWeight = if (size.width == size.height) 2f else 1f,
                        surfaceColor = Color.Transparent,
                        innerGlowAlpha = if (selected) .1f else if (dark) .01f else .05f,
                        lineAlpha = if (selected) {
                            if (dark) .25f else .3f
                        } else {
                            if (dark) .1f else .8f
                        },
                        effectAlpha = 1f,
                        lineWidthPx = (if (selected) 2.5f else 3f) * density,
                    )
                    drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
                }
                drawContent()
                drawLight?.invoke(this)
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = if (selected) Color.White else colors.onSurface,
            style = rememberCouiTextStyle(CouiTextKind.ItemTitle),
        )
    }
}

@Composable
private fun SusfsPageCoui(scroll: ScrollState, bottomInset: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
        Spacer(Modifier.height(24.dp + bottomInset))
    }
}

@Composable
private fun SusfsNoticeCoui(state: SusfsUiState, onApplyAfterSave: () -> Unit) {
    val reason = susfsDisabledReason(state.status, true)
    if (reason == null && state.message == null && !state.savedNotice) return
    SegmentedColumn {
        item(visible = reason != null) {
            SegmentedListItem(
                headlineContent = { Text(reason.orEmpty()) },
                supportingContent = state.status.error?.let { detail -> ({ Text(detail) }) },
            )
        }
        item(visible = state.message != null) {
            SegmentedListItem(
                headlineContent = { Text(state.message.orEmpty(), color = MaterialTheme.colorScheme.error) },
                supportingContent = state.message?.let { message -> ({ Text(susfsErrorHint(message)) }) },
            )
        }
        item(visible = state.savedNotice) {
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.susfs_save_success)) },
                supportingContent = { Text(stringResource(R.string.susfs_save_success_hint)) },
            )
        }
        item(visible = state.savedNotice && state.status.writable) {
            SegmentedListItem(
                enabled = !state.busy,
                onClick = onApplyAfterSave,
                headlineContent = { Text(stringResource(R.string.susfs_apply_saved)) },
            )
        }
    }
}

@Composable
private fun SusfsOverviewCoui(
    state: SusfsUiState,
    config: JSONObject?,
    writable: Boolean,
    vm: SusfsViewModel,
    actions: SusfsScreenActions,
) {
    val status = state.status
    val provider = stringResource(susfsProviderLabelResource(status))
    SegmentedColumn(title = stringResource(R.string.susfs_overview)) {
        item {
            SegmentedListItem(
                headlineContent = {
                    Text(stringResource(when (status.protocol) {
                        "compatible" -> R.string.susfs_compatible
                        "not_detected" -> R.string.susfs_absent
                        "unknown_protocol" -> R.string.susfs_readonly
                        "root_unavailable" -> R.string.susfs_root
                        else -> R.string.susfs_probe
                    }))
                },
                supportingContent = {
                    Text(listOf(
                        stringResource(R.string.susfs_provider_label, provider),
                        listOf(status.version, status.variant).filter(String::isNotEmpty).joinToString(" · "),
                        if (status.protocol == "compatible" && !status.audited) {
                            stringResource(R.string.susfs_unaudited)
                        } else "",
                    ).filter(String::isNotEmpty).joinToString("\n"))
                },
            )
        }
        item(visible = status.detected && status.management != "idle") {
            val hint = susfsOperationHintResource(status)
            SegmentedListItem(
                headlineContent = { Text(susfsOperationLabel(status.management)) },
                supportingContent = { hint?.let { Text(stringResource(it)) } },
            )
        }
        item {
            SegmentedListItem(
                headlineContent = { Text(stringResource(susfsControllerLabelResource(status))) },
                supportingContent = { Text(stringResource(susfsControllerHintResource(status))) },
            )
        }
        item(visible = status.pendingOwner != null) {
            SegmentedListItem(
                enabled = status.switchReady && !state.busy,
                onClick = { actions.requestOwnership("confirm") },
                headlineContent = { Text(stringResource(R.string.susfs_owner_confirm)) },
                supportingContent = { Text(stringResource(if (status.switchReady) R.string.susfs_owner_ready else R.string.susfs_owner_reboot)) },
            )
        }
        item(visible = status.pendingOwner == null && status.ownership in setOf("builtin", "external")) {
            SegmentedListItem(
                enabled = !state.busy,
                onClick = { actions.requestOwnership(if (status.ownership == "builtin") "external" else "builtin") },
                headlineContent = { Text(stringResource(if (status.ownership == "builtin") R.string.susfs_owner_to_external else R.string.susfs_owner_to_builtin)) },
                supportingContent = { Text(stringResource(R.string.susfs_owner_switch_hint)) },
            )
        }
        item(visible = status.pendingOwner != null) {
            SegmentedListItem(
                enabled = !state.busy,
                onClick = { actions.requestOwnership("cancel") },
                headlineContent = { Text(stringResource(R.string.susfs_owner_cancel)) },
            )
        }
        item {
            SegmentedSwitchItem(
                title = stringResource(R.string.susfs_automatic),
                summary = stringResource(R.string.susfs_automatic_hint),
                checked = status.automatic,
                enabled = writable,
                onCheckedChange = { value -> vm.change { it.put("automatic", value) } },
            )
        }
        item {
            SegmentedListItem(
                enabled = writable && !Natives.isSafeMode,
                onClick = vm::apply,
                headlineContent = { Text(stringResource(R.string.susfs_apply)) },
                supportingContent = { Text(stringResource(if (Natives.isSafeMode) R.string.susfs_safe_mode else R.string.susfs_apply_hint)) },
            )
        }
    }
    SegmentedColumn(title = stringResource(R.string.susfs_config)) {
        item {
            SegmentedListItem(
                enabled = status.canImport && !state.busy,
                onClick = actions.importConfig,
                headlineContent = { Text(stringResource(R.string.susfs_import)) },
            )
        }
        item {
            SegmentedListItem(
                enabled = config != null && !state.busy,
                onClick = actions.exportConfig,
                headlineContent = { Text(stringResource(R.string.susfs_export)) },
            )
        }
        item(visible = status.schema1BackupAvailable) {
            SegmentedListItem(
                enabled = status.canImport && !state.busy,
                onClick = actions.requestRestoreSchema1,
                headlineContent = { Text(stringResource(R.string.susfs_restore_schema1)) },
                supportingContent = { Text(stringResource(R.string.susfs_restore_schema1_hint)) },
            )
        }
        item {
            SegmentedListItem(headlineContent = {
                Text(when {
                    config == null -> stringResource(R.string.susfs_config_unavailable)
                    !status.configured -> stringResource(R.string.susfs_config_none)
                    else -> stringResource(R.string.susfs_saved_counts, config.getJSONArray("rules").length())
                })
            })
        }
    }
    (state.report ?: status.receipt)?.let { report ->
        SegmentedColumn(title = stringResource(R.string.susfs_last_report)) {
            item {
                SegmentedListItem(
                    headlineContent = { Text(susfsOperationLabel(report.status)) },
                    supportingContent = {
                        Text(listOf(
                            stringResource(R.string.susfs_report_counts, report.applied.size,
                                report.failures.size, report.skipped.size, report.deferred.size,
                                report.pendingReboot.size),
                            stringResource(if (state.report == null) R.string.susfs_report_persisted_hint
                                else R.string.susfs_report_hint),
                        ).joinToString("\n"))
                    },
                )
            }
            report.applied.forEach { key ->
                item(key = "ok:$key") {
                    SegmentedListItem(
                        headlineContent = { Text(susfsOperationName(key)) },
                        supportingContent = { Text(stringResource(R.string.susfs_acknowledged)) },
                    )
                }
            }
            report.failures.forEach { (key, error) ->
                item(key = "error:$key") {
                    SegmentedListItem(
                        headlineContent = { Text(susfsOperationName(key)) },
                        supportingContent = { Text(error, color = MaterialTheme.colorScheme.error) },
                    )
                }
            }
            report.skipped.forEach { (key, reason) ->
                item(key = "skipped:$key") {
                    SegmentedListItem(
                        headlineContent = { Text(susfsOperationName(key)) },
                        supportingContent = { Text(reason.ifBlank { stringResource(R.string.susfs_skipped) }) },
                    )
                }
            }
            report.deferred.forEach { key ->
                item(key = "deferred:$key") {
                    SegmentedListItem(
                        headlineContent = { Text(susfsOperationName(key)) },
                        supportingContent = { Text(stringResource(R.string.susfs_deferred)) },
                    )
                }
            }
            report.pendingReboot.forEach { key ->
                item(key = "pending:$key") {
                    SegmentedListItem(
                        headlineContent = { Text(susfsOperationName(key)) },
                        supportingContent = { Text(stringResource(R.string.susfs_pending)) },
                    )
                }
            }
        }
    }
    val staticFieldNames = susfsStaticFieldNames(status.capabilities.staticKstatFields)
    SegmentedColumn(title = stringResource(R.string.susfs_capabilities)) {
        item(key = "capability:priority_uid_filter") {
            val capability = status.priorityUidState
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.susfs_priority_title)) },
                trailingContent = {
                    Text(stringResource(when (capability) {
                        SusfsCapabilityState.Available -> R.string.susfs_available
                        SusfsCapabilityState.Unavailable -> R.string.susfs_unavailable
                        SusfsCapabilityState.Unknown -> R.string.susfs_state_unknown
                    }))
                },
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
        capabilities.forEachIndexed { index, (title, supported, detail) ->
            item(key = "capability:$index") {
                val unconfirmed = title == R.string.susfs_avc && status.capabilities.avcSpoofUnconfirmed
                SegmentedListItem(
                    headlineContent = { Text(stringResource(title)) },
                    supportingContent = detail?.let { text -> ({ Text(text) }) },
                    trailingContent = {
                        Text(stringResource(when {
                            supported -> R.string.susfs_available
                            unconfirmed -> R.string.susfs_state_unknown
                            else -> R.string.susfs_unavailable
                        }))
                    },
                )
            }
        }
    }
}

@Composable
private fun SusfsShellDialogsCoui(
    state: SusfsUiState,
    shell: SusfsShellState,
    actions: SusfsScreenActions,
) {
    val ownership = shell.ownershipAction
    var lastOwnership by remember { mutableStateOf("confirm") }
    SideEffect { if (ownership != null) lastOwnership = ownership }
    SusfsConfirmDialogCoui(
        visible = ownership != null,
        title = stringResource(R.string.susfs_owner_confirm_title),
        message = stringResource(susfsOwnershipMessageResource(lastOwnership)),
        confirmText = stringResource(R.string.susfs_owner_confirm),
        confirmEnabled = !state.busy,
        onConfirm = {
            ownership?.let(actions.confirmOwnership)
        },
        onDismiss = actions.dismissOwnership,
    )

    val previewText = shell.draftPreview
    var lastPreview by remember { mutableStateOf<String?>(null) }
    SideEffect { if (previewText != null) lastPreview = previewText }
    val preview = remember(lastPreview) { lastPreview?.let { runCatching { JSONObject(it) }.getOrNull() } }
    SusfsImportPreviewDialogCoui(
        visible = shell.draft != null,
        preview = preview,
        warnings = shell.draftWarnings,
        confirmEnabled = state.status.canImport && !state.busy,
        onConfirm = { shell.draft?.let(actions.saveDraft) },
        onDismiss = actions.dismissDraft,
    )

    SusfsConfirmDialogCoui(
        visible = state.pendingUnameApply,
        title = stringResource(R.string.susfs_uts_apply_confirm_title),
        message = stringResource(R.string.susfs_uts_apply_confirm_message),
        confirmText = stringResource(R.string.susfs_uts_apply_confirm_action),
        confirmEnabled = !state.busy,
        onConfirm = actions.confirmUnameApply,
        onDismiss = actions.dismissUnameApply,
    )

    SusfsConfirmDialogCoui(
        visible = shell.confirmApplyAfterSave,
        title = stringResource(R.string.susfs_apply_saved_title),
        message = stringResource(R.string.susfs_apply_saved_message),
        confirmText = stringResource(R.string.susfs_apply_saved_action),
        confirmEnabled = state.status.writable && !state.busy,
        onConfirm = actions.applySaved,
        onDismiss = actions.dismissApplyAfterSave,
    )

    SusfsConfirmDialogCoui(
        visible = shell.restoreSchema1,
        title = stringResource(R.string.susfs_restore_schema1_title),
        message = stringResource(R.string.susfs_restore_schema1_message),
        confirmText = stringResource(R.string.susfs_restore_schema1_action),
        confirmEnabled = state.status.canImport && !state.busy,
        onConfirm = actions.restoreSchema1,
        onDismiss = actions.dismissRestoreSchema1,
    )
}

@Composable
internal fun SusfsConfirmDialogCoui(
    visible: Boolean,
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
) {
    val backdrop = rememberCouiWindowBackdrop()
    CouiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        confirmAction = CouiDialogAction(
            text = confirmText,
            onClick = onConfirm,
            enabled = confirmEnabled,
            colors = if (destructive) {
                CouiButtonDefaults.primaryColors().copy(
                    surface = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                )
            } else {
                CouiButtonDefaults.primaryColors()
            },
        ),
        dismissAction = CouiDialogAction(stringResource(R.string.susfs_cancel), onDismiss),
        backdrop = backdrop,
        material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
            CouiDialogDefaults.material(CouiTheme.isDark)
        } else {
            null
        },
    )
}

@Composable
private fun SusfsImportPreviewDialogCoui(
    visible: Boolean,
    preview: JSONObject?,
    warnings: String?,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val backdrop = rememberCouiWindowBackdrop()
    CouiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.susfs_import_preview),
        confirmAction = CouiDialogAction(stringResource(R.string.susfs_save), onConfirm, enabled = confirmEnabled),
        dismissAction = CouiDialogAction(stringResource(R.string.susfs_cancel), onDismiss),
        backdrop = backdrop,
        material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
            CouiDialogDefaults.material(CouiTheme.isDark)
        } else {
            null
        },
    ) {
        if (preview != null) {
            Column(
                Modifier
                    .padding(horizontal = CouiDialogDefaults.contentPadding)
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.susfs_import_counts, preview.getJSONArray("rules").length(),
                    preview.getJSONObject("lkm").getJSONArray("hidden_modules").length(),
                    preview.getJSONObject("lkm").getJSONArray("mount_prefixes").length()))
                Text(stringResource(if (preview.getBoolean("automatic")) R.string.susfs_import_auto_on else R.string.susfs_import_auto_off))
                warnings?.let {
                    Text(stringResource(R.string.susfs_import_converted))
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.susfs_import_warning))
            }
        }
    }
}
