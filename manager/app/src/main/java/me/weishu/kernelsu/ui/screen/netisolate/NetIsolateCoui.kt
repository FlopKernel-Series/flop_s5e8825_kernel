package me.weishu.kernelsu.ui.screen.netisolate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.radiobutton.RadioButton as CouiRadioButton
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.netisolate.NETISOLATE_MAX_UIDS
import me.weishu.kernelsu.data.netisolate.NetIsolateEvent
import me.weishu.kernelsu.data.netisolate.NetIsolateEvents
import me.weishu.kernelsu.data.netisolate.NetIsolateMode
import me.weishu.kernelsu.data.netisolate.NetIsolatePolicy
import me.weishu.kernelsu.data.netisolate.NetIsolateStatus
import me.weishu.kernelsu.data.netisolate.mode
import me.weishu.kernelsu.data.netisolate.supportsMode
import me.weishu.kernelsu.data.uts.UtsTarget
import me.weishu.kernelsu.data.uts.UtsTargetApp
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedRadioItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.screen.uts.TargetAppSheetCoui
import me.weishu.kernelsu.ui.viewmodel.NetIsolateUiState
import me.weishu.kernelsu.ui.viewmodel.NetIsolateViewModel

@Composable
internal fun NetIsolateCoui(
    state: NetIsolateUiState,
    viewModel: NetIsolateViewModel,
    snackbar: SnackbarHostState,
) {
    val navigator = LocalNavigator.current
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val status = state.status
    val canEdit = state.hasLoaded && status.supported
    val currentMode = status.mode()
    val packageByUid = remember(state.apps) { state.apps.associate { it.uid to it.packageName } }
    val targets = remember(status.uids, packageByUid) {
        status.uids.map { uid ->
            UtsTarget(
                packageName = packageByUid[uid] ?: "UID $uid",
                uid = uid,
            )
        }
    }

    val showTargets = rememberSaveable { mutableStateOf(false) }
    val showPolicies = rememberSaveable { mutableStateOf(false) }
    val showEvents = rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var confirmClearEvents by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(showTargets.value, showPolicies.value, showEvents.value) {
        if (showTargets.value || showPolicies.value || showEvents.value) viewModel.loadApps()
    }
    LaunchedEffect(showEvents.value) {
        if (showEvents.value) viewModel.loadEvents()
    }

    if (confirmClear) {
        ClearDialogCoui(
            title = stringResource(R.string.netisolate_clear),
            message = stringResource(R.string.netisolate_clear_summary),
            confirm = stringResource(R.string.netisolate_clear),
            onConfirm = {
                confirmClear = false
                viewModel.clear()
            },
            onDismiss = { confirmClear = false },
        )
    }
    if (confirmClearEvents) {
        ClearDialogCoui(
            title = stringResource(R.string.netisolate_events_clear),
            message = stringResource(R.string.netisolate_events_clear_confirm),
            confirm = stringResource(R.string.netisolate_events_clear),
            onConfirm = {
                confirmClearEvents = false
                viewModel.clearEvents()
            },
            onDismiss = { confirmClearEvents = false },
        )
    }

    TargetAppSheetCoui(
        visible = showTargets,
        apps = state.apps,
        selectedTargets = targets,
        loading = state.appsLoading || !state.appsLoaded,
        maxTargets = NETISOLATE_MAX_UIDS,
        title = stringResource(R.string.netisolate_target_apps),
        countText = { selected, maximum ->
            stringResource(R.string.netisolate_target_count, selected, maximum)
        },
        onConfirm = {
            showTargets.value = false
            viewModel.setTargets(it)
        },
    )

    NetIsolatePolicySheetCoui(
        visible = showPolicies,
        status = status,
        targets = targets,
        apps = state.apps,
        busy = state.busy,
        onSetPolicy = viewModel::setPolicy,
    )

    NetIsolateEventsSheetCoui(
        visible = showEvents,
        events = state.events,
        loading = state.eventsLoading && !state.eventsLoaded,
        apps = state.apps,
        onClear = { confirmClearEvents = true },
    )

    ManagerPageScaffold(
        title = stringResource(R.string.netisolate_title),
        navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
        snackbarHost = { SnackBarHost(hostState = snackbar) },
    ) { modifier ->
        Column(modifier = modifier.padding(horizontal = 16.dp)) {
            SegmentedColumn {
                item {
                    SegmentedSwitchItem(
                        icon = Icons.Filled.WifiOff,
                        title = stringResource(R.string.netisolate_enable),
                        summary = stringResource(
                            when {
                                !state.hasLoaded || state.loading ->
                                    R.string.netisolate_loading
                                !status.supported -> R.string.netisolate_unsupported
                                status.enabled -> R.string.netisolate_enabled_summary
                                else -> R.string.netisolate_disabled_summary
                            },
                        ),
                        checked = status.enabled,
                        enabled = canEdit,
                        onCheckedChange = viewModel::setEnabled,
                    )
                }
            }

            if (state.hasLoaded) {
                Spacer(Modifier.height(12.dp))
                SegmentedColumn(title = stringResource(R.string.netisolate_mode)) {
                    item {
                        SegmentedRadioItem(
                            title = stringResource(R.string.netisolate_mode_standard),
                            summary = stringResource(
                                if (status.supported) {
                                    R.string.netisolate_mode_standard_summary
                                } else {
                                    R.string.netisolate_unsupported
                                },
                            ),
                            selected = currentMode == NetIsolateMode.Standard,
                            enabled = status.enabled &&
                                status.supportsMode(NetIsolateMode.Standard) &&
                                canEdit,
                            onClick = { viewModel.setMode(NetIsolateMode.Standard) },
                        )
                    }
                    item {
                        SegmentedRadioItem(
                            title = stringResource(R.string.netisolate_mode_loopback),
                            summary = stringResource(
                                if (status.allowLoopbackSupported) {
                                    R.string.netisolate_mode_loopback_summary
                                } else {
                                    R.string.netisolate_allow_loopback_unsupported
                                },
                            ),
                            selected = currentMode == NetIsolateMode.Loopback,
                            enabled = status.enabled &&
                                status.supportsMode(NetIsolateMode.Loopback) &&
                                canEdit,
                            onClick = { viewModel.setMode(NetIsolateMode.Loopback) },
                        )
                    }
                    item {
                        SegmentedRadioItem(
                            title = stringResource(R.string.netisolate_mode_strict),
                            summary = stringResource(
                                if (status.strictSocketSupported) {
                                    R.string.netisolate_mode_strict_summary
                                } else {
                                    R.string.netisolate_strict_socket_unsupported
                                },
                            ),
                            selected = currentMode == NetIsolateMode.Strict,
                            enabled = status.enabled &&
                                status.supportsMode(NetIsolateMode.Strict) &&
                                canEdit,
                            onClick = { viewModel.setMode(NetIsolateMode.Strict) },
                        )
                    }
                }
            }

            if (status.enabled) {
                Spacer(Modifier.height(12.dp))
                SegmentedColumn(title = stringResource(R.string.netisolate_advanced)) {
                    item {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Security,
                            title = stringResource(R.string.netisolate_strict_socket),
                            summary = stringResource(
                                if (status.strictSocketSupported) {
                                    R.string.netisolate_strict_socket_summary
                                } else {
                                    R.string.netisolate_strict_socket_unsupported
                                },
                            ),
                            checked = status.strictSocket,
                            enabled = canEdit && status.strictSocketSupported,
                            onCheckedChange = viewModel::setStrictSocket,
                        )
                    }
                    item {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Info,
                            title = stringResource(R.string.netisolate_allow_loopback),
                            summary = stringResource(
                                when {
                                    !status.allowLoopbackSupported ->
                                        R.string.netisolate_allow_loopback_unsupported
                                    status.strictSocket ->
                                        R.string.netisolate_strict_loopback_conflict
                                    else -> R.string.netisolate_allow_loopback_summary
                                },
                            ),
                            checked = status.allowLoopback,
                            enabled = canEdit &&
                                status.allowLoopbackSupported &&
                                !status.strictSocket,
                            onCheckedChange = viewModel::setAllowLoopback,
                        )
                    }
                    item {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Info,
                            title = stringResource(R.string.netisolate_allow_private_network),
                            summary = stringResource(
                                when {
                                    !status.allowPrivateNetworkSupported ->
                                        R.string.netisolate_allow_private_network_unsupported
                                    status.strictSocket ->
                                        R.string.netisolate_strict_allow_conflict
                                    else ->
                                        R.string.netisolate_allow_private_network_summary
                                },
                            ),
                            checked = status.allowPrivateNetwork,
                            enabled = canEdit &&
                                status.allowPrivateNetworkSupported &&
                                !status.strictSocket,
                            onCheckedChange = viewModel::setAllowPrivateNetwork,
                        )
                    }
                    item {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Info,
                            title = stringResource(R.string.netisolate_allow_local_discovery),
                            summary = stringResource(
                                when {
                                    !status.allowLocalDiscoverySupported ->
                                        R.string.netisolate_allow_local_discovery_unsupported
                                    status.strictSocket ->
                                        R.string.netisolate_strict_allow_conflict
                                    else ->
                                        R.string.netisolate_allow_local_discovery_summary
                                },
                            ),
                            checked = status.allowLocalDiscovery,
                            enabled = canEdit &&
                                status.allowLocalDiscoverySupported &&
                                !status.strictSocket,
                            onCheckedChange = viewModel::setAllowLocalDiscovery,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            SegmentedColumn {
                item {
                    SegmentedListItem(
                        onClick = { showTargets.value = true },
                        enabled = canEdit,
                        headlineContent = { Text(stringResource(R.string.netisolate_target_apps)) },
                        supportingContent = {
                            Text(
                                if (targets.isEmpty()) {
                                    stringResource(R.string.netisolate_no_targets)
                                } else {
                                    stringResource(
                                        R.string.netisolate_target_count,
                                        targets.size,
                                        NETISOLATE_MAX_UIDS,
                                    )
                                },
                            )
                        },
                        leadingContent = { Icon(Icons.Filled.Apps, null) },
                    )
                }
                item(visible = targets.isNotEmpty()) {
                    SegmentedListItem(
                        onClick = { showPolicies.value = true },
                        enabled = canEdit && status.policySupported,
                        headlineContent = { Text(stringResource(R.string.netisolate_app_policies)) },
                        supportingContent = {
                            Text(
                                stringResource(
                                    if (status.policySupported) {
                                        R.string.netisolate_policy_summary
                                    } else {
                                        R.string.netisolate_policy_unsupported
                                    },
                                ),
                            )
                        },
                        leadingContent = { Icon(Icons.Filled.Security, null) },
                    )
                }
            }

            if (!status.supported) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.netisolate_unsupported_summary),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            Spacer(Modifier.height(16.dp))
            SegmentedColumn {
                item {
                    SegmentedListItem(
                        headlineContent = { Text(stringResource(R.string.netisolate_existing_connections)) },
                        leadingContent = { Icon(Icons.Filled.Info, null) },
                    )
                }
                item(visible = status.enabled) {
                    SegmentedListItem(
                        headlineContent = {
                            Text(
                                stringResource(
                                    if (status.allowLoopback) {
                                        R.string.netisolate_allow_loopback_proxy_warning
                                    } else {
                                        R.string.netisolate_loopback_blocked
                                    },
                                ),
                            )
                        },
                        leadingContent = { Icon(Icons.Filled.Security, null) },
                    )
                }
                item(visible = status.enabled) {
                    SegmentedListItem(
                        headlineContent = {
                            Text(
                                stringResource(
                                    if (status.allowPrivateNetwork) {
                                        R.string.netisolate_private_network_allowed
                                    } else {
                                        R.string.netisolate_private_network_blocked
                                    },
                                ),
                            )
                        },
                        leadingContent = { Icon(Icons.Filled.Security, null) },
                    )
                }
                item(visible = status.enabled) {
                    SegmentedListItem(
                        headlineContent = {
                            Text(
                                stringResource(
                                    if (status.allowLocalDiscovery) {
                                        R.string.netisolate_local_discovery_allowed
                                    } else {
                                        R.string.netisolate_local_discovery_blocked
                                    },
                                ),
                            )
                        },
                        leadingContent = { Icon(Icons.Filled.Security, null) },
                    )
                }
                item {
                    SegmentedListItem(
                        headlineContent = { Text(stringResource(R.string.netisolate_manager_exempt)) },
                        leadingContent = { Icon(Icons.Filled.Info, null) },
                    )
                }
                item {
                    SegmentedListItem(
                        headlineContent = {
                            Text(
                                stringResource(
                                    if (status.compatSupported) {
                                        R.string.netisolate_compat_supported
                                    } else {
                                        R.string.netisolate_compat_unsupported
                                    },
                                ),
                            )
                        },
                        leadingContent = { Icon(Icons.Filled.Info, null) },
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            SegmentedColumn {
                item {
                    SegmentedListItem(
                        onClick = { showEvents.value = true },
                        headlineContent = { Text(stringResource(R.string.netisolate_events)) },
                        leadingContent = { Icon(Icons.Filled.History, null) },
                    )
                }
                item {
                    SegmentedListItem(
                        onClick = { confirmClear = true },
                        enabled = state.hasLoaded,
                        headlineContent = {
                            Text(
                                text = stringResource(R.string.netisolate_clear),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        supportingContent = {
                            Text(stringResource(R.string.netisolate_clear_summary))
                        },
                        leadingContent = { Icon(Icons.Filled.DeleteSweep, null) },
                    )
                }
            }
            Spacer(Modifier.height(24.dp + bottomInset))
        }
    }
}

@Composable
private fun ClearDialogCoui(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    CouiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        confirmAction = CouiDialogAction(text = confirm, onClick = onConfirm),
        dismissAction = CouiDialogAction(
            text = stringResource(android.R.string.cancel),
            onClick = onDismiss,
        ),
        dark = CouiTheme.isDark,
    ) {}
}

@Composable
private fun NetIsolatePolicySheetCoui(
    visible: MutableState<Boolean>,
    status: NetIsolateStatus,
    targets: List<UtsTarget>,
    apps: List<UtsTargetApp>,
    busy: Boolean,
    onSetPolicy: (uid: Int, strictSocket: Boolean, allowLoopback: Boolean) -> Unit,
) {
    val appByUid = remember(apps) { apps.associateBy(UtsTargetApp::uid) }
    val policiesByUid = remember(status.policies) {
        status.policies.associateBy(NetIsolatePolicy::uid)
    }
    var expandedUid by rememberSaveable { mutableStateOf<Int?>(null) }
    val orderedTargets = remember(targets) { targets.sortedBy(UtsTarget::uid) }
    val defaultLabel = stringResource(R.string.netisolate_policy_default)
    val loopbackLabel = stringResource(R.string.netisolate_policy_loopback)
    val strictLabel = stringResource(R.string.netisolate_policy_strict)
    val summaryColor = CouiTheme.colorScheme.onSurfaceVariant

    BottomSheet(
        visible = visible,
        onDismissRequest = { visible.value = false },
        scrollableContent = false,
        titleContent = {
            Text(
                text = stringResource(R.string.netisolate_app_policies),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = { visible.value = false },
            label = stringResource(R.string.close),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.netisolate_policy_summary),
                modifier = Modifier.fillMaxWidth(),
                color = summaryColor,
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                textAlign = TextAlign.Center,
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(orderedTargets, key = UtsTarget::uid) { target ->
                    val app = appByUid[target.uid]
                    val policy = policiesByUid[target.uid] ?: NetIsolatePolicy(
                        uid = target.uid,
                        strictSocket = status.strictSocket,
                        allowLoopback = status.allowLoopback,
                    )
                    val expanded = expandedUid == target.uid
                    val policyLabel = when {
                        policy.strictSocket -> strictLabel
                        policy.allowLoopback -> loopbackLabel
                        else -> defaultLabel
                    }

                    SegmentedColumn(modifier = Modifier.padding(bottom = 12.dp)) {
                        item(key = "app-${target.uid}") {
                            SegmentedListItem(
                                selected = expanded,
                                onClick = { expandedUid = if (expanded) null else target.uid },
                                headlineContent = {
                                    Text(
                                        text = app?.label ?: target.packageName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = app?.packageName ?: target.packageName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingContent = {
                                    app?.packageInfo?.let { packageInfo ->
                                        AppIconImage(
                                            packageInfo = packageInfo,
                                            label = app.label,
                                            modifier = Modifier.size(40.dp),
                                        )
                                    } ?: run {
                                        Icon(
                                            imageVector = Icons.Filled.Apps,
                                            contentDescription = null,
                                            modifier = Modifier.size(40.dp),
                                        )
                                    }
                                },
                                trailingContent = {
                                    PolicyTagCoui(
                                        label = policyLabel,
                                        strictSocket = policy.strictSocket,
                                        loopback = policy.allowLoopback,
                                    )
                                },
                            )
                        }
                        item(key = "default-${target.uid}", visible = expanded) {
                            PolicyChoiceCoui(
                                title = defaultLabel,
                                selected = !policy.strictSocket && !policy.allowLoopback,
                                enabled = !busy,
                                onClick = { onSetPolicy(target.uid, false, false) },
                            )
                        }
                        item(key = "loopback-${target.uid}", visible = expanded) {
                            PolicyChoiceCoui(
                                title = loopbackLabel,
                                selected = policy.allowLoopback,
                                enabled = !busy && status.allowLoopbackSupported,
                                onClick = { onSetPolicy(target.uid, false, true) },
                            )
                        }
                        item(key = "strict-${target.uid}", visible = expanded) {
                            PolicyChoiceCoui(
                                title = strictLabel,
                                selected = policy.strictSocket,
                                enabled = !busy &&
                                    status.strictSocketSupported &&
                                    !status.allowPrivateNetwork &&
                                    !status.allowLocalDiscovery,
                                onClick = { onSetPolicy(target.uid, true, false) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyChoiceCoui(
    title: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        enabled = enabled,
        headlineContent = { Text(title) },
        trailingContent = { CouiRadioButton(selected = selected, enabled = enabled) },
    )
}

@Composable
private fun PolicyTagCoui(label: String, strictSocket: Boolean, loopback: Boolean) {
    val scheme = CouiTheme.colorScheme
    val material = MaterialTheme.colorScheme
    val (background, content) = when {
        strictSocket -> material.errorContainer to material.onErrorContainer
        loopback -> material.secondaryContainer to material.onSecondaryContainer
        else -> scheme.accent to scheme.onAccent
    }

    Text(
        text = label,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        color = content,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        maxLines = 1,
    )
}

@Composable
private fun NetIsolateEventsSheetCoui(
    visible: MutableState<Boolean>,
    events: NetIsolateEvents,
    loading: Boolean,
    apps: List<UtsTargetApp>,
    onClear: () -> Unit,
) {
    val appByUid = remember(apps) { apps.associateBy(UtsTargetApp::uid) }
    val summaryColor = CouiTheme.colorScheme.onSurfaceVariant

    BottomSheet(
        visible = visible,
        onDismissRequest = { visible.value = false },
        scrollableContent = false,
        titleContent = {
            Text(
                text = stringResource(R.string.netisolate_events),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = { visible.value = false },
            label = stringResource(R.string.close),
        ),
        trailingButton = CouiSheetButton(
            onClick = onClear,
            label = stringResource(R.string.netisolate_events_clear),
            enabled = events.supported && !loading && events.events.isNotEmpty(),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (events.dropped > 0) {
                Text(
                    text = stringResource(R.string.netisolate_events_dropped, events.dropped),
                    modifier = Modifier.fillMaxWidth(),
                    color = summaryColor,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                    textAlign = TextAlign.Center,
                )
            }

            when {
                loading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                !events.supported -> Text(
                    text = stringResource(R.string.netisolate_events_unsupported),
                    color = summaryColor,
                )

                events.events.isEmpty() -> Text(
                    text = stringResource(R.string.netisolate_events_empty),
                    color = summaryColor,
                )

                else -> {
                    val displayedEvents = events.events.asReversed()
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                        itemsIndexed(
                            displayedEvents,
                            key = { _, event ->
                                "${event.timestampNanos}-${event.uid}-${event.operation}-" +
                                    "${event.address}-${event.port}"
                            },
                        ) { index, event ->
                            SegmentedItem(index = index, count = displayedEvents.size) {
                                NetIsolateEventRowCoui(
                                    event = event,
                                    appLabel = appByUid[event.uid]?.label ?: "UID ${event.uid}",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetIsolateEventRowCoui(event: NetIsolateEvent, appLabel: String) {
    SegmentedListItem(
        headlineContent = {
            Text(
                text = "${formatNetIsolateTime(event.timestampNanos)}  " +
                    "$appLabel  ${event.operation}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = formatNetIsolateEndpoint(event),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}
