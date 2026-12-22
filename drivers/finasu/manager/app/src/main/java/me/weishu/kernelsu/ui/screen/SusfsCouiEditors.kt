package me.weishu.kernelsu.ui.screen

import androidx.compose.foundation.layout.*import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.checkbox.Checkbox as CouiCheckbox
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiTheme
import com.itos.coui.segmentbutton.SegmentedControl
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.boot.KernelFacts
import me.weishu.kernelsu.data.model.AppInfo
import me.weishu.kernelsu.data.susfs.SusfsCapabilityState
import me.weishu.kernelsu.data.susfs.SusfsInputs
import me.weishu.kernelsu.data.susfs.SusfsStatus
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.coui.LocalCouiListSurface
import me.weishu.kernelsu.ui.component.coui.ManagerEmptyState
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedDropdownItem
import me.weishu.kernelsu.ui.component.coui.SegmentedItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedRadioItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.SegmentedTextField
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.kernel.BootSlotSourceCoui
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel
import me.weishu.kernelsu.ui.viewmodel.SusfsViewModel
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun SusfsBasicPageCoui(config: JSONObject?, status: SusfsStatus, writable: Boolean, vm: SusfsViewModel) {
    val avcUnconfirmed = status.capabilities.avcSpoofUnconfirmed
    val options = listOf(
        Triple("hide_mounts", R.string.susfs_hide_mounts, status.capabilities.hideMounts),
        Triple("logging", R.string.susfs_logging, status.capabilities.logging),
        Triple("avc_spoof", R.string.susfs_avc, status.capabilities.avcSpoof || avcUnconfirmed),
    )
    val settings = config?.optJSONObject("settings")
    fun modeOf(key: String) = if (settings == null || settings.isNull(key)) 0 else if (settings.optBoolean(key)) 1 else 2
    val labels = listOf(R.string.susfs_unmanaged, R.string.susfs_on, R.string.susfs_off).map { stringResource(it) }
    SegmentedColumn(
        title = stringResource(R.string.susfs_settings),
        footer = stringResource(R.string.susfs_three_state_hint),
    ) {
        options.forEach { (key, title, supported) ->
            item(key = key) {
                val mode = modeOf(key)
                val reason = susfsDisabledReason(status, supported, writable)
                SegmentedDropdownItem(
                    title = stringResource(title),
                    summary = when {
                        key == "avc_spoof" && avcUnconfirmed -> stringResource(R.string.susfs_state_unknown)
                        reason != null -> reason
                        else -> null
                    },
                    items = labels,
                    enabled = writable && (supported || mode != 0),
                    selectedIndex = mode,
                    onItemSelected = { index ->
                        vm.change { json ->
                            json.getJSONObject("settings").put(key, when (index) { 1 -> true; 2 -> false; else -> JSONObject.NULL })
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun SusfsUnameSectionCoui(
    config: JSONObject?,
    status: SusfsStatus,
    writable: Boolean,
    kernelFacts: KernelFacts?,
    kernelFactsLoading: Boolean,
    kernelFactsError: String?,
    vm: SusfsViewModel,
) {
    var editing by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var release by remember { mutableStateOf("default") }
    var version by remember { mutableStateOf("default") }
    var draftSourceSlot by remember { mutableStateOf<String?>(null) }
    var draftSourceIdentity by remember { mutableStateOf<String?>(null) }
    val uname = config?.optJSONObject("settings")?.optJSONObject("uname")
    val supported = status.capabilities.uname
    val valid = SusfsInputs.validText(release, 65) && SusfsInputs.validText(version, 65)
    LaunchedEffect(editing) {
        if (editing) {
            release = uname?.optString("release") ?: "default"
            version = uname?.optString("version") ?: "default"
            draftSourceSlot = null
            draftSourceIdentity = null
            tab = 0
        }
    }
    SegmentedColumn(title = stringResource(R.string.susfs_uname)) {
        item {
            SegmentedListItem(
                enabled = writable && supported,
                onClick = { editing = true },
                headlineContent = { Text(stringResource(R.string.susfs_uname)) },
                supportingContent = {
                    Text(susfsDisabledReason(status, supported, writable) ?: if (uname == null) {
                        stringResource(R.string.susfs_unmanaged)
                    } else {
                        "${stringResource(R.string.susfs_release)}: ${uname.optString("release")}\n${stringResource(R.string.susfs_version)}: ${uname.optString("version")}"
                    })
                },
            )
        }
        item {
            SegmentedListItem(
                enabled = writable && supported,
                onClick = {
                    vm.change { it.getJSONObject("settings").put("uname", JSONObject().put("release", "default").put("version", "default")) }
                },
                headlineContent = { Text(stringResource(R.string.susfs_restore_uname)) },
                supportingContent = { Text(stringResource(R.string.susfs_restore_hint)) },
            )
        }
    }
    SusfsFormCoui(
        visible = editing,
        title = stringResource(R.string.susfs_uname),
        valid = writable && valid,
        onSave = {
            vm.change { it.getJSONObject("settings").put("uname", JSONObject().put("release", release).put("version", version)) }
            editing = false
        },
        onDismiss = { editing = false },
    ) {
        SusfsEditorTabsCoui(
            labels = listOf(stringResource(R.string.susfs_editor_manual), stringResource(R.string.susfs_editor_slot)),
            selected = tab,
            onSelect = { tab = it },
        )
        if (tab == 0) {
            UnderlinedTextField(
                value = release,
                onValueChange = {
                    release = it
                    draftSourceSlot = null
                    draftSourceIdentity = null
                },
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.susfs_release),
                clearable = false,
                minLines = 1,
                maxLines = 1,
            )
            UnderlinedTextField(
                value = version,
                onValueChange = {
                    version = it
                    draftSourceSlot = null
                    draftSourceIdentity = null
                },
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.susfs_version),
                clearable = false,
                minLines = 1,
                maxLines = 1,
            )
            if (release.isNotEmpty() && version.isNotEmpty() && !valid) {
                Text(
                    stringResource(R.string.susfs_uname_invalid),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        } else {
            BootSlotSourceCoui(
                facts = kernelFacts,
                loading = kernelFactsLoading,
                error = kernelFactsError,
                onRefresh = vm::refresh,
                onUseKernel = { slot ->
                    release = slot.release!!.value
                    version = slot.version!!.value
                    draftSourceSlot = slot.id
                    draftSourceIdentity = slot.sourceIdentity
                    tab = 0
                },
                draftSourceSlot = draftSourceSlot,
                draftSourceIdentity = draftSourceIdentity,
            )
        }
    }
}

@Composable
internal fun SusfsCmdlineSectionCoui(
    config: JSONObject?,
    status: SusfsStatus,
    writable: Boolean,
    kernelFacts: KernelFacts?,
    kernelFactsLoading: Boolean,
    kernelFactsError: String?,
    vm: SusfsViewModel,
) {
    var editing by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var draftSourceSlot by remember { mutableStateOf<String?>(null) }
    var draftSourceIdentity by remember { mutableStateOf<String?>(null) }
    val settings = config?.optJSONObject("settings")
    val value = if (settings == null || settings.isNull("cmdline")) "" else settings.optString("cmdline")
    val managed = settings != null && !settings.isNull("cmdline")
    val supported = status.capabilities.cmdline
    val valid = SusfsInputs.validCmdline(text)
    LaunchedEffect(editing) {
        if (editing) {
            text = value
            draftSourceSlot = null
            draftSourceIdentity = null
            tab = 0
        }
    }
    SegmentedColumn(title = stringResource(R.string.susfs_cmdline)) {
        item {
            SegmentedListItem(
                enabled = writable && supported,
                onClick = { editing = true },
                headlineContent = { Text(stringResource(R.string.susfs_cmdline)) },
                supportingContent = {
                    Text(susfsDisabledReason(status, supported, writable) ?: when {
                        !managed -> stringResource(R.string.susfs_unmanaged)
                        value.isEmpty() -> stringResource(R.string.susfs_restore_cmdline)
                        else -> value
                    })
                },
            )
        }
        item {
            SegmentedListItem(
                enabled = writable && supported,
                onClick = { vm.change { it.getJSONObject("settings").put("cmdline", "") } },
                headlineContent = { Text(stringResource(R.string.susfs_restore_cmdline)) },
                supportingContent = { Text(stringResource(R.string.susfs_restore_cmdline_hint)) },
            )
        }
    }
    SusfsFormCoui(
        visible = editing,
        title = stringResource(R.string.susfs_cmdline),
        valid = writable && valid,
        onSave = {
            vm.change { it.getJSONObject("settings").put("cmdline", text) }
            editing = false
        },
        onDismiss = { editing = false },
    ) {
        SusfsEditorTabsCoui(
            labels = listOf(stringResource(R.string.susfs_editor_manual), stringResource(R.string.susfs_editor_presets)),
            selected = tab,
            onSelect = { tab = it },
        )
        if (tab == 0) {
            UnderlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    draftSourceSlot = null
                    draftSourceIdentity = null
                },
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.susfs_cmdline),
                clearable = false,
                minLines = 3,
            )
            if (text.isNotEmpty() && !valid) {
                Text(
                    stringResource(R.string.susfs_text_invalid),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        } else {
            BootSlotSourceCoui(
                facts = kernelFacts,
                loading = kernelFactsLoading,
                error = kernelFactsError,
                onRefresh = vm::refresh,
                onUseCmdline = { slotId, source ->
                    text = source.value
                    draftSourceSlot = slotId
                    draftSourceIdentity = kernelFacts?.slot(slotId)?.sourceIdentity
                    tab = 0
                },
                onUseBootconfig = { slotId, source ->
                    text = source.value
                    draftSourceSlot = slotId
                    draftSourceIdentity = kernelFacts?.slot(slotId)?.sourceIdentity
                    tab = 0
                },
                draftSourceSlot = draftSourceSlot,
                draftSourceIdentity = draftSourceIdentity,
            )
        }
    }
}

@Composable
internal fun SusfsRuleSectionCoui(
    kind: String,
    config: JSONObject?,
    status: SusfsStatus,
    writable: Boolean,
    vm: SusfsViewModel,
) {
    var editing by remember { mutableStateOf(false) }
    var original by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var editingStatic by remember { mutableStateOf(false) }
    var batchAdding by remember { mutableStateOf(false) }
    val addingApp = remember { mutableStateOf(false) }
    val supported = when (kind) {
        "path" -> status.capabilities.path
        "map" -> status.capabilities.map
        "kstat" -> status.capabilities.dynamicKstat
        else -> status.capabilities.redirect
    }
    val hint = when (kind) {
        "path" -> R.string.susfs_path_hint
        "map" -> R.string.susfs_map_hint
        "kstat" -> R.string.susfs_kstat_hint
        else -> R.string.susfs_redirect_hint
    }
    val rules = config?.optJSONArray("rules") ?: JSONArray()
    val entries = (0 until rules.length()).map { rules.getJSONObject(it) }.filter {
        it.getString("kind") == kind || (kind == "kstat" && it.getString("kind") == "static_kstat")
    }
    val footer = listOfNotNull(
        stringResource(hint),
        stringResource(R.string.susfs_removal_hint).takeIf { entries.isNotEmpty() },
    ).joinToString("\n")
    SegmentedColumn(title = stringResource(ruleTitle(kind)), footer = footer) {
        item(visible = kind == "kstat") {
            SegmentedListItem(
                enabled = writable && status.capabilities.staticKstat,
                onClick = {
                    original = null
                    editingStatic = true
                },
                headlineContent = { Text(stringResource(R.string.susfs_static_add)) },
                supportingContent = if (status.capabilities.staticKstat) null else {
                    { Text(stringResource(R.string.susfs_static_unsupported)) }
                },
                leadingContent = { Icon(Icons.Rounded.Add, null) },
            )
        }
        item {
            SegmentedListItem(
                enabled = writable && supported,
                onClick = {
                    original = null
                    editing = true
                },
                headlineContent = { Text(stringResource(R.string.susfs_add_rule)) },
                supportingContent = susfsDisabledReason(status, supported, writable)?.let { reason -> { Text(reason) } },
                leadingContent = { Icon(Icons.Rounded.Add, null) },
            )
        }
        item(visible = kind == "path") {
            SegmentedListItem(
                enabled = writable && supported,
                onClick = { addingApp.value = true },
                headlineContent = { Text(stringResource(R.string.susfs_app_path_add)) },
                supportingContent = {
                    Text(susfsDisabledReason(status, supported, writable)
                        ?: stringResource(R.string.susfs_app_path_hint))
                },
                leadingContent = { Icon(Icons.Filled.Apps, null) },
            )
        }
        item(visible = kind != "kstat") {
            SegmentedListItem(
                enabled = writable && supported,
                onClick = { batchAdding = true },
                headlineContent = { Text(stringResource(R.string.susfs_batch_add)) },
                supportingContent = susfsDisabledReason(status, supported, writable)?.let { reason -> { Text(reason) } },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
            )
        }
        entries.forEach { rule ->
            item(key = rule.getString("path")) {
                val fields = rule.optJSONObject("fields")
                val staticSupported = rule.getString("kind") != "static_kstat" ||
                    (status.capabilities.staticKstat && fields != null && fields.keys().asSequence().all {
                        it in status.capabilities.staticKstatFields || fields.isNull(it)
                    })
                SegmentedListItem(
                    enabled = writable && supported && staticSupported,
                    onClick = {
                        original = rule.toString()
                        if (rule.getString("kind") == "static_kstat") editingStatic = true else editing = true
                    },
                    headlineContent = { Text(rule.getString("path")) },
                    supportingContent = if (kind == "map") null else {
                        {
                            Text(when (kind) {
                                "path" -> stringResource(if (rule.optBoolean("looping")) R.string.susfs_loop else R.string.susfs_path_once)
                                "kstat" -> if (rule.getString("kind") == "static_kstat") {
                                    stringResource(R.string.susfs_static_title)
                                } else {
                                    stringResource(if (rule.optBoolean("full_clone")) R.string.susfs_clone else R.string.susfs_kstat_normal)
                                }
                                else -> "→ ${rule.getString("destination")}\n${susfsUidLabel(rule.optInt("uid_scheme"))}"
                            })
                        }
                    },
                    trailingContent = {
                        CouiButton(
                            text = stringResource(R.string.susfs_remove),
                            onClick = { deleting = rule.toString() },
                            enabled = writable,
                            style = CouiButtonStyle.Secondary,
                        )
                    },
                )
            }
        }
        item(visible = entries.isEmpty()) {
            SegmentedListItem(headlineContent = { Text(stringResource(R.string.susfs_empty)) })
        }
    }
    SusfsRuleDialogCoui(
        visible = editing,
        kind = kind,
        original = original,
        status = status,
        writable = writable && supported,
        onDismiss = { editing = false },
        onSave = { replacement ->
            val expected = original
            vm.change { SusfsInputs.replaceRule(it, expected, replacement) }
            editing = false
        },
    )
    SusfsStaticKstatDialogCoui(
        visible = editingStatic,
        original = original,
        status = status,
        writable = writable && status.capabilities.staticKstat,
        onDismiss = { editingStatic = false },
        onSave = { replacement ->
            val expected = original
            vm.change {
                it.put("schema", 2)
                SusfsInputs.replaceRule(it, expected, replacement)
            }
            editingStatic = false
        },
    )
    SusfsBatchRuleDialogCoui(
        visible = batchAdding,
        kind = kind,
        schemes = status.capabilities.redirectUidSchemes,
        writable = writable && supported,
        onDismiss = { batchAdding = false },
        onSave = { additions ->
            vm.change { SusfsInputs.addRules(it, additions) }
            batchAdding = false
        },
    )
    SusfsAppPathDialogCoui(
        visible = addingApp,
        config = config,
        writable = writable && supported,
        onDismiss = { addingApp.value = false },
        onSave = { additions ->
            vm.change { SusfsInputs.addRules(it, additions) }
            addingApp.value = false
        },
    )
    var lastDeleting by remember { mutableStateOf<String?>(null) }
    SideEffect { if (deleting != null) lastDeleting = deleting }
    val deleteTarget = deleting ?: lastDeleting
    val deletePath = remember(deleteTarget) {
        deleteTarget?.let { runCatching { JSONObject(it).getString("path") }.getOrNull() }
    }
    SusfsConfirmDialogCoui(
        visible = deleting != null,
        title = stringResource(R.string.susfs_remove),
        message = deletePath.orEmpty(),
        confirmText = stringResource(R.string.susfs_remove),
        confirmEnabled = writable,
        destructive = true,
        onConfirm = {
            deleting?.let { text -> vm.change { SusfsInputs.replaceRule(it, text, null) } }
            deleting = null
        },
        onDismiss = { deleting = null },
    )
}

@Composable
internal fun SusfsExtensionsPageCoui(config: JSONObject?, status: SusfsStatus, writable: Boolean, vm: SusfsViewModel) {
    SusfsExtensionSectionCoui("hidden_modules", R.string.susfs_modules, config, status, writable, vm)
    SusfsExtensionSectionCoui("mount_prefixes", R.string.susfs_prefixes, config, status, writable, vm)
}

@Composable
private fun SusfsExtensionSectionCoui(
    key: String,
    title: Int,
    config: JSONObject?,
    status: SusfsStatus,
    writable: Boolean,
    vm: SusfsViewModel,
) {
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var value by remember { mutableStateOf("") }
    val enabled = writable && if (key == "hidden_modules") status.capabilities.hiddenModules
        else status.capabilities.mountPrefixes
    val array = config?.optJSONObject("lkm")?.optJSONArray(key) ?: JSONArray()
    val valid = if (key == "hidden_modules") value.length in 1..63 && value.all {
        it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '_'
    } else SusfsInputs.validPath(value)
    LaunchedEffect(adding) {
        if (adding) value = ""
    }
    SegmentedColumn(
        title = stringResource(title),
        footer = stringResource(if (key == "hidden_modules") R.string.susfs_module_hint else R.string.susfs_prefix_hint),
    ) {
        item {
            SegmentedListItem(
                enabled = enabled,
                onClick = { adding = true },
                headlineContent = { Text(stringResource(R.string.susfs_add_entry)) },
                supportingContent = susfsDisabledReason(status, enabled, writable)?.let { reason -> { Text(reason) } },
                leadingContent = { Icon(Icons.Rounded.Add, null) },
            )
        }
        for (index in 0 until array.length()) {
            val entry = array.getString(index)
            item(key = entry) {
                SegmentedListItem(
                    headlineContent = { Text(entry) },
                    trailingContent = {
                        CouiButton(
                            text = stringResource(R.string.susfs_remove),
                            onClick = { deleting = entry },
                            enabled = writable,
                            style = CouiButtonStyle.Secondary,
                        )
                    },
                )
            }
        }
        item(visible = array.length() == 0) {
            SegmentedListItem(headlineContent = { Text(stringResource(R.string.susfs_empty)) })
        }
    }
    SusfsFormCoui(
        visible = adding,
        title = stringResource(title),
        valid = enabled && valid,
        onSave = {
            vm.change {
                val current = it.getJSONObject("lkm").getJSONArray(key)
                require((0 until current.length()).none { index -> current.getString(index) == value }) { "Duplicate entry" }
                current.put(value)
            }
            adding = false
        },
        onDismiss = { adding = false },
    ) {
        UnderlinedTextField(
            value = value,
            onValueChange = { value = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = if (key == "hidden_modules") "module_id" else "/system/example",
            clearable = false,
            minLines = 1,
            maxLines = 1,
        )
        if (value.isNotEmpty() && !valid) {
            Text(
                stringResource(if (key == "hidden_modules") R.string.susfs_module_hint else R.string.susfs_path_invalid),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    var lastDeleting by remember { mutableStateOf<String?>(null) }
    SideEffect { if (deleting != null) lastDeleting = deleting }
    SusfsConfirmDialogCoui(
        visible = deleting != null,
        title = stringResource(R.string.susfs_remove),
        message = (deleting ?: lastDeleting).orEmpty(),
        confirmText = stringResource(R.string.susfs_remove),
        confirmEnabled = writable,
        destructive = true,
        onConfirm = {
            deleting?.let { entry ->
                vm.change {
                    val current = it.getJSONObject("lkm").getJSONArray(key)
                    val index = (0 until current.length()).firstOrNull { index -> current.getString(index) == entry }
                        ?: error("Entry changed elsewhere; refresh before editing")
                    current.remove(index)
                }
            }
            deleting = null
        },
        onDismiss = { deleting = null },
    )
}

@Composable
internal fun SusfsPriorityUidSectionCoui(config: JSONObject?, status: SusfsStatus, writable: Boolean, vm: SusfsViewModel) {
    val editing = remember { mutableStateOf(false) }
    var stop by remember { mutableStateOf(false) }
    val settings = config?.optJSONObject("settings")
    val values = settings?.optJSONArray("priority_uid_filter")
    val names = remember(values?.toString()) {
        values?.let { array -> (0 until array.length()).map { array.getString(it) }.toSet() }
    }
    if (!status.showPriorityUidFilter(names != null)) return
    val supported = status.priorityUidState == SusfsCapabilityState.Available
    val accepted = stringResource(R.string.susfs_priority_unverified)
    val footer = listOf(
        stringResource(R.string.susfs_priority_hint),
        stringResource(R.string.susfs_priority_unverified),
    ).joinToString("\n")
    SegmentedColumn(title = stringResource(R.string.susfs_priority_title), footer = footer) {
        item {
            SegmentedListItem(
                onClick = { editing.value = true },
                enabled = config != null,
                headlineContent = { Text(stringResource(R.string.susfs_priority_apps)) },
                supportingContent = {
                    Text(if (status.priorityUidState == SusfsCapabilityState.Unknown) {
                        stringResource(R.string.susfs_state_unknown)
                    } else {
                        susfsDisabledReason(status, supported, writable)
                            ?: if (names == null) stringResource(R.string.susfs_unmanaged)
                            else stringResource(R.string.susfs_priority_count, names.size)
                    })
                },
            )
        }
        item(visible = names != null) {
            SegmentedListItem(
                onClick = { stop = true },
                enabled = writable && supported,
                headlineContent = { Text(stringResource(R.string.susfs_priority_stop)) },
                supportingContent = { Text(stringResource(R.string.susfs_priority_stop_hint)) },
            )
        }
        status.receipt?.let { receipt ->
            val key = "priority_uid_filter"
            val result = when {
                key in receipt.failures -> receipt.failures[key]
                key in receipt.applied -> accepted
                key in receipt.skipped -> receipt.skipped[key]
                else -> null
            }
            item(visible = result != null) {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.susfs_priority_result)) },
                    supportingContent = { Text(result.orEmpty()) },
                )
            }
        }
    }
    SusfsConfirmDialogCoui(
        visible = stop,
        title = stringResource(R.string.susfs_priority_stop),
        message = stringResource(R.string.susfs_priority_stop_hint),
        confirmText = stringResource(R.string.susfs_priority_stop),
        onConfirm = {
            vm.change { it.getJSONObject("settings").put("priority_uid_filter", JSONObject.NULL) }
            stop = false
        },
        onDismiss = { stop = false },
    )
    SusfsPriorityPickerCoui(
        visible = editing,
        initial = names.orEmpty(),
        editable = writable && supported,
        onDismiss = { editing.value = false },
        onSave = { selected ->
            vm.change { it.getJSONObject("settings").put("priority_uid_filter", JSONArray(selected.sorted())) }
            editing.value = false
        },
    )
}

@Composable
private fun SusfsPriorityPickerCoui(
    visible: MutableState<Boolean>,
    initial: Set<String>,
    editable: Boolean,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    var selected by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppInfo>?>(null) }
    var error by remember { mutableStateOf(false) }
    val toggleApp: (String) -> Unit = { packageName ->
        selected = if (packageName in selected) selected - packageName else selected + packageName
    }
    LaunchedEffect(visible.value) {
        if (!visible.value) return@LaunchedEffect
        selected = initial
        query = ""
        apps = null
        error = false
        try {
            val loader = SuperUserViewModel()
            loader.fetchAppList()
            loader.uiState.value.error?.let { throw it }
            apps = SuperUserViewModel.apps
                .filter { !it.special && it.packageInfo.applicationInfo != null }
                .distinctBy { it.packageName }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            error = true
        }
    }
    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(stringResource(R.string.susfs_priority_apps), style = rememberCouiTextStyle(CouiTextKind.SheetTitle))
        },
        leadingButton = CouiSheetButton(onClick = onDismiss, label = stringResource(R.string.susfs_cancel)),
        trailingButton = CouiSheetButton(
            onClick = { onSave(selected) },
            label = stringResource(R.string.susfs_save),
            enabled = editable && apps != null && !error,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.susfs_priority_count, selected.size),
                modifier = Modifier.fillMaxWidth(),
                color = CouiTheme.colorScheme.onSurfaceVariant,
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            )
            SegmentedColumn {
                item {
                    SegmentedTextField(
                        label = stringResource(R.string.susfs_priority_search),
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                    )
                }
                item {
                    SegmentedSwitchItem(
                        title = stringResource(R.string.show_system_apps),
                        checked = showSystemApps,
                        onCheckedChange = { showSystemApps = it },
                    )
                }
            }
            PriorityAppPickerContentCoui(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                apps = apps,
                error = error,
                selected = selected,
                saved = initial,
                query = query,
                showSystemApps = showSystemApps,
                editable = editable,
                onToggle = toggleApp,
            )
        }
    }
}

@Composable
private fun PriorityAppPickerContentCoui(
    modifier: Modifier = Modifier,
    apps: List<AppInfo>?,
    error: Boolean,
    selected: Set<String>,
    saved: Set<String>,
    query: String,
    showSystemApps: Boolean,
    editable: Boolean,
    onToggle: (String) -> Unit,
) {
    when {
        error -> ManagerEmptyState(
            icon = Icons.Outlined.ErrorOutline,
            title = stringResource(R.string.susfs_priority_load_error),
            modifier = modifier,
        )

        apps == null -> Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        else -> {
            val installedPackages = apps.mapTo(mutableSetOf()) { it.packageName }
            val missing = (selected - installedPackages).filter {
                it.contains(query, ignoreCase = true)
            }.sorted()
            val visible = priorityPickerApps(apps, saved, query, showSystemApps)
            if (missing.isEmpty() && visible.isEmpty()) {
                ManagerEmptyState(
                    icon = Icons.Outlined.SearchOff,
                    title = stringResource(R.string.susfs_priority_empty),
                    modifier = modifier,
                )
            } else {
                val rowCount = missing.size + visible.size
                LazyColumn(
                    modifier = modifier,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 4.dp),
                ) {
                    itemsIndexed(missing, key = { _, name -> "missing:$name" }) { index, name ->
                        SegmentedItem(index = index, count = rowCount) {
                            SegmentedListItem(
                                checked = true,
                                enabled = editable,
                                onCheckedChange = { onToggle(name) },
                                headlineContent = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(stringResource(R.string.susfs_priority_missing)) },
                                trailingContent = {
                                    CouiCheckbox(checked = true, enabled = editable)
                                },
                            )
                        }
                    }
                    itemsIndexed(visible, key = { _, app -> app.packageName }) { index, app ->
                        val checked = app.packageName in selected
                        SegmentedItem(index = missing.size + index, count = rowCount) {
                            SegmentedListItem(
                                checked = checked,
                                enabled = editable,
                                onCheckedChange = { onToggle(app.packageName) },
                                leadingContent = {
                                    AppIconImage(
                                        modifier = Modifier.size(48.dp),
                                        packageInfo = app.packageInfo,
                                        label = app.label,
                                    )
                                },
                                headlineContent = { Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(app.packageName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                trailingContent = {
                                    CouiCheckbox(checked = checked, enabled = editable)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SusfsEditorTabsCoui(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SegmentedControl(
        modifier = Modifier.fillMaxWidth(),
        labels = labels,
        selectedIndex = selected,
        onSelected = onSelect,
        dark = CouiTheme.isDark,
    )
}

@Composable
private fun SusfsDialogRows(content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalCouiListSurface provides true) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SusfsToggleRowCoui(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, modifier = Modifier.weight(1f))
        CouiSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            dark = CouiTheme.isDark,
        )
    }
}

@Composable
private fun SusfsFormCoui(
    visible: Boolean,
    title: String,
    valid: Boolean,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backdrop = rememberCouiWindowBackdrop()
    val scroll = rememberScrollState()
    LaunchedEffect(visible) {
        if (visible) scroll.scrollTo(0)
    }
    CouiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        confirmAction = CouiDialogAction(stringResource(R.string.susfs_save), onSave, enabled = valid),
        dismissAction = CouiDialogAction(stringResource(R.string.susfs_cancel), onDismiss),
        backdrop = backdrop,
        material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
            CouiDialogDefaults.material(CouiTheme.isDark)
        } else {
            null
        },
    ) {
        Column(
            Modifier
                .padding(horizontal = CouiDialogDefaults.contentPadding)
                .heightIn(max = 360.dp)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun SusfsRuleDialogCoui(
    visible: Boolean,
    kind: String,
    original: String?,
    status: SusfsStatus,
    writable: Boolean,
    onDismiss: () -> Unit,
    onSave: (JSONObject) -> Unit,
) {
    val rule = remember(original) { original?.let { runCatching { JSONObject(it) }.getOrNull() } }
    var path by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var looping by remember { mutableStateOf(false) }
    var clone by remember { mutableStateOf(false) }
    var uid by remember { mutableIntStateOf(0) }
    val cloneSupported = status.capabilities.fullClone
    LaunchedEffect(visible, original) {
        if (visible) {
            path = rule?.optString("path").orEmpty()
            destination = rule?.optString("destination").orEmpty()
            looping = rule?.optBoolean("looping") ?: false
            clone = rule?.optBoolean("full_clone") ?: false
            uid = rule?.optInt("uid_scheme") ?: 0
        }
    }
    val valid = SusfsInputs.validPath(path) && (kind != "redirect" ||
        (SusfsInputs.validPath(destination) && destination != path &&
            uid in status.capabilities.redirectUidSchemes)) &&
        (kind != "kstat" || !clone || cloneSupported)
    SusfsFormCoui(
        visible = visible,
        title = stringResource(if (original == null) R.string.susfs_add_rule else R.string.susfs_edit_rule),
        valid = writable && valid,
        onSave = {
            val result = JSONObject().put("kind", kind).put("path", path)
            when (kind) {
                "path" -> result.put("looping", looping)
                "kstat" -> result.put("full_clone", clone)
                "redirect" -> result.put("destination", destination).put("uid_scheme", uid)
            }
            onSave(result)
        },
        onDismiss = onDismiss,
    ) {
        UnderlinedTextField(
            value = path,
            onValueChange = { path = it },
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.susfs_path),
            placeholder = "/data/local/tmp/example",
            clearable = false,
            minLines = 1,
            maxLines = 1,
        )
        if (path.isNotEmpty() && !SusfsInputs.validPath(path)) {
            Text(
                stringResource(R.string.susfs_path_invalid),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (kind == "redirect") {
            UnderlinedTextField(
                value = destination,
                onValueChange = { destination = it },
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.susfs_destination),
                clearable = false,
                minLines = 1,
                maxLines = 1,
            )
            Text(
                stringResource(R.string.susfs_uid_selection),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            SusfsDialogRows {
                status.capabilities.redirectUidSchemes.forEach { value ->
                    SegmentedRadioItem(
                        title = susfsUidLabel(value),
                        selected = uid == value,
                        highlightSelected = false,
                        onClick = { uid = value },
                    )
                }
            }        }
        if (kind == "path") {
            SusfsToggleRowCoui(stringResource(R.string.susfs_loop), looping) { looping = it }
        }
        if (kind == "kstat") {
            SusfsToggleRowCoui(
                stringResource(R.string.susfs_clone),
                clone,
                enabled = cloneSupported || clone,
            ) { clone = it && cloneSupported }
        }
    }
}

@Composable
private fun SusfsBatchRuleDialogCoui(
    visible: Boolean,
    kind: String,
    schemes: List<Int>,
    writable: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<JSONObject>) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var uid by remember { mutableIntStateOf(0) }
    var looping by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            text = ""
            uid = schemes.firstOrNull() ?: 0
            looping = false
        }
    }
    val parsed = remember(kind, text, uid, looping) {
        runCatching { SusfsInputs.batchRules(kind, text, uid, looping, schemes.toSet()) }
    }
    SusfsFormCoui(
        visible = visible,
        title = stringResource(R.string.susfs_batch_add),
        valid = writable && parsed.isSuccess,
        onSave = { onSave(parsed.getOrThrow()) },
        onDismiss = onDismiss,
    ) {
        UnderlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.susfs_batch_input),
            placeholder = if (kind == "redirect") "/source -> /destination\n/source2 -> /destination2"
            else "/data/local/tmp/example\n/system/example",
            clearable = false,
            minLines = 5,
        )
        parsed.fold(
            onSuccess = {
                Text(
                    stringResource(R.string.susfs_batch_count, it.size),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            onFailure = {
                if (text.isNotBlank()) {
                    Text(
                        stringResource(R.string.susfs_batch_invalid, it.message.orEmpty()),
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )
        if (kind == "redirect") {
            Text(
                stringResource(R.string.susfs_uid_selection),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            SusfsDialogRows {
                schemes.forEach { value ->
                    SegmentedRadioItem(
                        title = susfsUidLabel(value),
                        selected = uid == value,
                        highlightSelected = false,
                        onClick = { uid = value },
                    )
                }
            }
        }
        if (kind == "path") {
            SusfsToggleRowCoui(stringResource(R.string.susfs_loop), looping) { looping = it }
        }
    }
}

@Composable
private fun SusfsAppPathDialogCoui(
    visible: MutableState<Boolean>,
    config: JSONObject?,
    writable: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<JSONObject>) -> Unit,
) {
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppInfo>?>(null) }
    var error by remember { mutableStateOf(false) }
    val existing = remember(config?.toString()) { config?.let(SusfsInputs::appPathPackages).orEmpty() }
    val remaining = remember(config?.toString()) { config?.let(SusfsInputs::remainingRules) ?: 0 }
    val additions = remember(selected) { selected.flatMap { SusfsInputs.appPathRules(it) } }
    LaunchedEffect(visible.value) {
        if (!visible.value) return@LaunchedEffect
        selected = emptySet()
        query = ""
        apps = null
        error = false
        try {
            apps = susfsAppPathApps(existing)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            error = true
        }
    }
    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        scrollableContent = false,
        titleContent = {
            Text(stringResource(R.string.susfs_app_path_add), style = rememberCouiTextStyle(CouiTextKind.SheetTitle))
        },
        leadingButton = CouiSheetButton(onClick = onDismiss, label = stringResource(R.string.susfs_cancel)),
        trailingButton = CouiSheetButton(
            onClick = { onSave(additions) },
            label = stringResource(R.string.susfs_save),
            enabled = writable && additions.isNotEmpty() && additions.size <= remaining,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.susfs_app_path_selected, selected.size),
                modifier = Modifier.fillMaxWidth(),
                color = CouiTheme.colorScheme.onSurfaceVariant,
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            )
            SegmentedColumn {
                item {
                    SegmentedTextField(
                        label = stringResource(R.string.susfs_priority_search),
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                    )
                }
            }
            Text(
                text = stringResource(R.string.susfs_app_path_scope),
                color = CouiTheme.colorScheme.onSurfaceVariant,
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            )
            PriorityAppPickerContentCoui(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                apps = apps,
                error = error,
                selected = selected,
                saved = emptySet(),
                query = query,
                showSystemApps = false,
                editable = writable,
                onToggle = { packageName ->
                    selected = if (packageName in selected) selected - packageName else selected + packageName
                },
            )
        }
    }
}

@Composable
private fun SusfsStaticKstatDialogCoui(
    visible: Boolean,
    original: String?,
    status: SusfsStatus,
    writable: Boolean,
    onDismiss: () -> Unit,
    onSave: (JSONObject) -> Unit,
) {
    val rule = remember(original) { original?.let { runCatching { JSONObject(it) }.getOrNull() } }
    val supported = status.capabilities.staticKstatFields
    var path by remember { mutableStateOf("") }
    val inputs = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(visible, original) {
        if (visible) {
            path = rule?.optString("path").orEmpty()
            inputs.clear()
            val fields = rule?.optJSONObject("fields")
            supported.forEach { field ->
                inputs[field] = fields?.opt(field)?.takeUnless { it == JSONObject.NULL }?.toString().orEmpty()
            }
        }
    }
    val entered = inputs.filterValues(String::isNotBlank)
    val valid = SusfsInputs.validPath(path) && entered.isNotEmpty() &&
        entered.all { (field, value) -> SusfsInputs.validStaticKstatValue(field, value) }
    SusfsFormCoui(
        visible = visible,
        title = stringResource(R.string.susfs_static_title),
        valid = writable && valid,
        onSave = {
            val values = JSONObject()
            entered.forEach { (field, value) -> values.put(field, value.toLong()) }
            onSave(JSONObject().put("kind", "static_kstat").put("path", path).put("fields", values))
        },
        onDismiss = onDismiss,
    ) {
        UnderlinedTextField(
            value = path,
            onValueChange = { path = it },
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.susfs_path),
            clearable = false,
            minLines = 1,
            maxLines = 1,
        )
        supported.forEach { field ->
            UnderlinedTextField(
                value = inputs[field].orEmpty(),
                onValueChange = { inputs[field] = it },
                modifier = Modifier.fillMaxWidth(),
                title = staticKstatFieldLabel(field),
                clearable = false,
                minLines = 1,
                maxLines = 1,
            )
        }
    }
}
