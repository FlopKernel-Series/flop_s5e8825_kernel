package me.weishu.kernelsu.ui.component.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.itos.coui.checkbox.Checkbox
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiSingleChoiceItem
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.dialog.SingleChoiceDialog
import com.itos.coui.textfield.TextField as CouiTextField
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.profile.Capabilities
import me.weishu.kernelsu.profile.Groups
import me.weishu.kernelsu.toRawFlags
import me.weishu.kernelsu.toRootProfileFlags
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedTextField

@Composable
fun RootProfileConfigCoui(
    modifier: Modifier = Modifier,
    profile: Natives.Profile,
    onProfileChange: (Natives.Profile) -> Unit,
    enabled: Boolean = true,
) {
    SegmentedColumn(modifier = modifier) {
        if (enabled) {
            item {
                SegmentedTextField(
                    value = profile.uid.toString(),
                    onValueChange = {
                        onProfileChange(profile.copy(uid = it.toIntOrNull() ?: 0, rootUseDefault = false))
                    },
                    label = "UID",
                    singleLine = true,
                )
            }
            item {
                SegmentedTextField(
                    value = profile.gid.toString(),
                    onValueChange = {
                        onProfileChange(profile.copy(gid = it.toIntOrNull() ?: 0, rootUseDefault = false))
                    },
                    label = "GID",
                    singleLine = true,
                )
            }
        } else {
            item {
                ProfileValueRow(label = "UID", value = profile.uid.toString())
            }
            item {
                ProfileValueRow(label = "GID", value = profile.gid.toString())
            }
        }

        item {
            GroupsRowCoui(
                enabled = enabled,
                selected = profile.groups.mapNotNull { gid -> Groups.entries.find { it.gid == gid } },
                onSelectionChange = { selection ->
                    onProfileChange(
                        profile.copy(
                            groups = selection.map { it.gid },
                            rootUseDefault = false,
                        )
                    )
                },
            )
        }

        item {
            CapsRowCoui(
                enabled = enabled,
                selected = profile.capabilities,
                onSelectionChange = { selection ->
                    onProfileChange(
                        profile.copy(
                            capabilities = selection.map { it.cap },
                            rootUseDefault = false,
                        )
                    )
                },
            )
        }

        item {
            NamespaceRowCoui(
                enabled = enabled,
                namespace = profile.namespace,
                onNamespaceChange = {
                    onProfileChange(profile.copy(namespace = it, rootUseDefault = false))
                },
            )
        }

        item {
            FlagsRowCoui(
                enabled = enabled,
                selected = profile.flags.toRootProfileFlags(),
                onSelectionChange = {
                    onProfileChange(profile.copy(flags = it.toRawFlags()))
                },
            )
        }

        item {
            SelinuxRowCoui(
                enabled = enabled,
                context = profile.context,
                rules = profile.rules,
                onConfirm = { domain, rules ->
                    onProfileChange(profile.copy(context = domain, rules = rules, rootUseDefault = false))
                },
            )
        }
    }
}

@Composable
private fun ProfileValueRow(label: String, value: String) {
    SegmentedListItem(
        headlineContent = { Text(label) },
        supportingContent = { Text(value) },
    )
}

@Composable
private fun GroupsRowCoui(
    enabled: Boolean,
    selected: List<Groups>,
    onSelectionChange: (Set<Groups>) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }

    val groups = remember {
        Groups.entries.sortedWith(
            compareBy<Groups> {
                when (it) {
                    Groups.ROOT -> 0
                    Groups.SYSTEM -> 1
                    Groups.SHELL -> 2
                    else -> Int.MAX_VALUE
                }
            }
                .then(compareBy { it.name })
        )
    }

    MultiSelectCouiDialog(
        visible = showDialog,
        title = stringResource(R.string.profile_groups),
        message = "${selected.size} / 32",
        items = groups,
        selected = selected.toSet(),
        maxSelection = 32,
        itemTitle = { it.display },
        itemSubtitle = { it.desc },
        onSelectionChange = onSelectionChange,
        onDismiss = { showDialog = false },
    )

    SegmentedListItem(
        onClick = if (enabled) {
            { showDialog = true }
        } else null,
        headlineContent = { Text(stringResource(R.string.profile_groups)) },
        supportingContent = {
            Text(if (selected.isEmpty()) "None" else selected.joinToString(", ") { it.display })
        },
    )
}

@Composable
private fun CapsRowCoui(
    enabled: Boolean,
    selected: List<Int>,
    onSelectionChange: (Set<Capabilities>) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }

    val selectedCaps = remember(selected) {
        selected.mapNotNull { cap -> Capabilities.entries.find { it.cap == cap } }
    }
    val capabilities = remember { Capabilities.entries.sortedBy { it.display } }

    MultiSelectCouiDialog(
        visible = showDialog,
        title = "Capabilities",
        message = "${selectedCaps.size} / ${Capabilities.entries.size}",
        items = capabilities,
        selected = selectedCaps.toSet(),
        maxSelection = Int.MAX_VALUE,
        itemTitle = { it.display },
        itemSubtitle = { null },
        onSelectionChange = onSelectionChange,
        onDismiss = { showDialog = false },
    )

    SegmentedListItem(
        onClick = if (enabled) {
            { showDialog = true }
        } else null,
        headlineContent = { Text(stringResource(R.string.profile_capabilities)) },
        supportingContent = {
            Text(if (selectedCaps.isEmpty()) "None" else selectedCaps.joinToString(", ") { it.display })
        },
    )
}

@Composable
private fun FlagsRowCoui(
    enabled: Boolean,
    selected: List<Natives.Profile.RootProfileFlag>,
    onSelectionChange: (List<Natives.Profile.RootProfileFlag>) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }

    val selectedFlags = remember(selected) {
        selected.mapNotNull { flag ->
            Natives.Profile.RootProfileFlag.entries.find { it.ordinal == flag.ordinal }
        }
    }
    val flags = remember { Natives.Profile.RootProfileFlag.entries.sortedBy { it.display } }

    MultiSelectCouiDialog(
        visible = showDialog,
        title = stringResource(R.string.profile_flags),
        message = "${selectedFlags.size} / ${Natives.Profile.RootProfileFlag.entries.size}",
        items = flags,
        selected = selectedFlags.toSet(),
        maxSelection = Int.MAX_VALUE,
        itemTitle = { it.display },
        itemSubtitle = { null },
        onSelectionChange = { onSelectionChange(it.toList()) },
        onDismiss = { showDialog = false },
    )

    SegmentedListItem(
        onClick = if (enabled) {
            { showDialog = true }
        } else null,
        headlineContent = { Text(stringResource(R.string.profile_flags)) },
        supportingContent = {
            Text(if (selectedFlags.isEmpty()) "None" else selectedFlags.joinToString(", ") { it.display })
        },
    )
}

@Composable
private fun NamespaceRowCoui(
    enabled: Boolean,
    namespace: Int,
    onNamespaceChange: (Int) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }

    val inheritedLabel = stringResource(R.string.profile_namespace_inherited)
    val globalLabel = stringResource(R.string.profile_namespace_global)
    val individualLabel = stringResource(R.string.profile_namespace_individual)
    val options = listOf(
        0 to inheritedLabel,
        1 to globalLabel,
        2 to individualLabel,
    )
    val selectedLabel = options.firstOrNull { it.first == namespace }?.second ?: inheritedLabel

    SingleChoiceDialog(
        visible = showDialog,
        title = stringResource(R.string.profile_namespace),
        items = options.map { (value, label) -> CouiSingleChoiceItem(value, label) },
        selectedValue = namespace,
        onItemSelected = {
            onNamespaceChange(it)
            showDialog = false
        },
        onDismissRequest = { showDialog = false },
        dark = CouiTheme.isDark,
    )

    SegmentedListItem(
        onClick = if (enabled) {
            { showDialog = true }
        } else null,
        headlineContent = { Text(stringResource(R.string.profile_namespace)) },
        supportingContent = { Text(selectedLabel) },
    )
}

@Composable
private fun SelinuxRowCoui(
    enabled: Boolean,
    context: String,
    rules: String,
    onConfirm: (String, String) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }

    SelinuxDialogCoui(
        visible = showDialog,
        domain = context,
        rules = rules,
        onConfirm = { domain, newRules ->
            onConfirm(domain, newRules)
            showDialog = false
        },
        onDismiss = { showDialog = false },
    )

    SegmentedListItem(
        onClick = if (enabled) {
            { showDialog = true }
        } else null,
        headlineContent = { Text(stringResource(R.string.profile_selinux_context)) },
        supportingContent = { Text(context.ifEmpty { "—" }) },
    )
}

@Composable
private fun SelinuxDialogCoui(
    visible: Boolean,
    domain: String,
    rules: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var currentDomain by remember(visible) { mutableStateOf(domain) }
    var currentRules by remember(visible) { mutableStateOf(rules) }

    val isDomainValid = remember(currentDomain) {
        currentDomain.matches(Regex("^[a-z_]+:[a-z0-9_]+:[a-z0-9_]+(:[a-z0-9_]+)?$"))
    }
    val isRulesValid = rememberSepolicyValidation(currentRules, visible) == true
    val confirmText = stringResource(R.string.confirm)
    val cancelText = stringResource(android.R.string.cancel)

    CouiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.profile_selinux_context),
        confirmAction = CouiDialogAction(
            text = confirmText,
            enabled = isDomainValid && isRulesValid,
            onClick = { onConfirm(currentDomain, currentRules) },
        ),
        dismissAction = CouiDialogAction(text = cancelText, onClick = onDismiss),
        dark = CouiTheme.isDark,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CouiTextField(
                modifier = Modifier.fillMaxWidth(),
                value = currentDomain,
                onValueChange = { currentDomain = it },
                title = stringResource(R.string.profile_selinux_domain),
                minLines = 1,
                maxLines = 1,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Next,
                ),
                dark = CouiTheme.isDark,
            )
            CouiTextField(
                modifier = Modifier.fillMaxWidth(),
                value = currentRules,
                onValueChange = { currentRules = it },
                title = stringResource(R.string.profile_selinux_rules),
                minLines = 3,
                maxLines = 8,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                dark = CouiTheme.isDark,
            )
        }
    }
}

@Composable
private fun <T> MultiSelectCouiDialog(
    visible: Boolean,
    title: String,
    message: String,
    items: List<T>,
    selected: Set<T>,
    maxSelection: Int,
    itemTitle: (T) -> String,
    itemSubtitle: ((T) -> String?)?,
    onSelectionChange: (Set<T>) -> Unit,
    onDismiss: () -> Unit,
) {
    val confirmText = stringResource(R.string.confirm)
    val cancelText = stringResource(android.R.string.cancel)
    val summaryColor = CouiTheme.colorScheme.onSurfaceVariant

    CouiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        confirmAction = CouiDialogAction(text = confirmText, onClick = onDismiss),
        dismissAction = CouiDialogAction(text = cancelText, onClick = onDismiss),
        dark = CouiTheme.isDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            items.forEach { item ->
                val checked = item in selected
                val canToggle = checked || selected.size < maxSelection
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = canToggle) {
                            onSelectionChange(if (checked) selected - item else selected + item)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = checked, enabled = canToggle)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = itemTitle(item))
                        itemSubtitle?.invoke(item)?.let { subtitle ->
                            Text(
                                text = subtitle,
                                color = summaryColor,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}
