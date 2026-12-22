package me.weishu.kernelsu.ui.screen

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.AppInfo
import me.weishu.kernelsu.data.susfs.SusfsCapabilityState
import me.weishu.kernelsu.data.susfs.SusfsStatus
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.EmptyState
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog
import me.weishu.kernelsu.ui.component.material.FolkFilledTonalButton
import me.weishu.kernelsu.ui.component.material.FolkIconButton
import me.weishu.kernelsu.ui.component.material.FolkTextButton
import me.weishu.kernelsu.ui.component.material.SegmentedColumn
import me.weishu.kernelsu.ui.component.material.SegmentedItem
import me.weishu.kernelsu.ui.component.material.SegmentedListItem
import me.weishu.kernelsu.ui.component.material.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.material.SegmentedTextField
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel
import me.weishu.kernelsu.ui.viewmodel.SusfsViewModel
import me.weishu.kernelsu.wallpaper.LocalFolkWallpaperTokens
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun SusfsPriorityUidSection(config: JSONObject?, status: SusfsStatus, writable: Boolean, vm: SusfsViewModel) {
    var editing by remember { mutableStateOf(false) }
    var stop by remember { mutableStateOf(false) }
    val settings = config?.optJSONObject("settings")
    val values = settings?.optJSONArray("priority_uid_filter")
    val names = remember(values?.toString()) {
        values?.let { array -> (0 until array.length()).map { array.getString(it) }.toSet() }
    }
    if (!status.showPriorityUidFilter(names != null)) return
    val supported = status.priorityUidState == SusfsCapabilityState.Available
    val accepted = stringResource(R.string.susfs_priority_unverified)
    SegmentedColumn(title = stringResource(R.string.susfs_priority_title)) {
        item {
            SegmentedListItem(onClick = { editing = true }, enabled = config != null,
                headlineContent = { Text(stringResource(R.string.susfs_priority_apps)) },
                supportingContent = { Text(if (status.priorityUidState == SusfsCapabilityState.Unknown)
                    stringResource(R.string.susfs_state_unknown) else susfsDisabledReason(status, supported, writable)
                    ?: if (names == null) stringResource(R.string.susfs_unmanaged)
                    else stringResource(R.string.susfs_priority_count, names.size)) })
        }
        if (names != null) item {
            SegmentedListItem(onClick = { stop = true }, enabled = writable && supported,
                headlineContent = { Text(stringResource(R.string.susfs_priority_stop)) },
                supportingContent = { Text(stringResource(R.string.susfs_priority_stop_hint)) })
        }
        item { SegmentedListItem(headlineContent = { Text(stringResource(R.string.susfs_priority_hint)) },
            supportingContent = { Text(stringResource(R.string.susfs_priority_unverified)) }) }
        status.receipt?.let { receipt ->
            val key = "priority_uid_filter"
            val result = when {
                key in receipt.failures -> receipt.failures[key]
                key in receipt.applied -> accepted
                key in receipt.skipped -> receipt.skipped[key]
                else -> null
            }
            if (result != null) item { SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.susfs_priority_result)) },
                supportingContent = { Text(result) }) }
        }
    }
    if (stop) FolkAlertDialog(
        title = stringResource(R.string.susfs_priority_stop),
        onDismissRequest = { stop = false },
        message = stringResource(R.string.susfs_priority_stop_hint),
        confirmText = stringResource(R.string.susfs_priority_stop),
        onConfirm = {
            vm.change { it.getJSONObject("settings").put("priority_uid_filter", JSONObject.NULL) }
            stop = false
        },
        dismissText = stringResource(android.R.string.cancel),
    )
    if (editing) SusfsPriorityPicker(names.orEmpty(), writable && supported, { editing = false }) { selected ->
        vm.change { it.getJSONObject("settings").put("priority_uid_filter", JSONArray(selected.sorted())) }
        editing = false
    }
}

@Composable
private fun SusfsPriorityPicker(
    initial: Set<String>,
    editable: Boolean,
    dismiss: () -> Unit,
    save: (Set<String>) -> Unit,
) {
    var selected by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppInfo>?>(null) }
    var error by remember { mutableStateOf(false) }
    val toggleApp: (String) -> Unit = { packageName ->
        selected = if (packageName in selected) {
            selected - packageName
        } else {
            selected + packageName
        }
    }
    LaunchedEffect(Unit) {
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
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        CompositionLocalProvider(LocalFolkWallpaperTokens provides null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.susfs_priority_apps),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = stringResource(R.string.susfs_priority_count, selected.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FolkIconButton(onClick = dismiss) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                    }
                }

                SegmentedColumn(
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    item {
                        PrioritySearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = stringResource(R.string.susfs_priority_search),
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

                Text(
                    text = stringResource(R.string.susfs_priority_shared),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                )

                PriorityAppPickerContent(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    apps = apps,
                    error = error,
                    selected = selected,
                    saved = initial,
                    query = query,
                    showSystemApps = showSystemApps,
                    editable = editable,
                    onToggle = toggleApp,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FolkTextButton(onClick = dismiss) {
                        Text(stringResource(R.string.susfs_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    FolkFilledTonalButton(
                        enabled = editable && apps != null && !error,
                        onClick = { save(selected) },
                    ) {
                        Text(stringResource(R.string.susfs_save))
                    }
                }
            }
        }
    }
}

@Composable
internal fun PrioritySearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val focusManager = LocalFocusManager.current
    SegmentedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingContent = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingContent = if (value.isEmpty()) {
            null
        } else {
            {
                FolkIconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = null)
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        singleLine = true,
    )
}

@Composable
internal fun PriorityAppPickerContent(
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
        error -> EmptyState(
            icon = Icons.Outlined.ErrorOutline,
            title = stringResource(R.string.susfs_priority_load_error),
            modifier = modifier,
        )

        apps == null -> Box(modifier, contentAlignment = Alignment.Center) {
            LoadingIndicator()
        }

        else -> {
            val installedPackages = apps.mapTo(mutableSetOf()) { it.packageName }
            val missing = (selected - installedPackages).filter {
                it.contains(query, ignoreCase = true)
            }.sorted()
            val visible = priorityPickerApps(apps, saved, query, showSystemApps)
            if (missing.isEmpty() && visible.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.SearchOff,
                    title = stringResource(R.string.susfs_priority_empty),
                    modifier = modifier,
                )
            } else {
                val rowCount = missing.size + visible.size
                LazyColumn(
                    modifier = modifier,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(
                        bottom = 4.dp,
                    ),
                ) {
                    itemsIndexed(missing, key = { _, name -> "missing:$name" }) { index, name ->
                        SegmentedItem(index = index, count = rowCount) {
                            SegmentedListItem(
                                selected = true,
                                enabled = editable,
                                onClick = { onToggle(name) },
                                headlineContent = {
                                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    Text(stringResource(R.string.susfs_priority_missing))
                                },
                                trailingContent = {
                                    Checkbox(
                                        checked = true,
                                        enabled = editable,
                                        onCheckedChange = { onToggle(name) },
                                    )
                                },
                            )
                        }
                    }
                    itemsIndexed(visible, key = { _, app -> app.packageName }) { index, app ->
                        val checked = app.packageName in selected
                        SegmentedItem(index = missing.size + index, count = rowCount) {
                            SegmentedListItem(
                                selected = checked,
                                enabled = editable,
                                onClick = { onToggle(app.packageName) },
                                leadingContent = {
                                    AppIconImage(
                                        modifier = Modifier.size(48.dp),
                                        packageInfo = app.packageInfo,
                                        label = app.label,
                                    )
                                },
                                headlineContent = {
                                    Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    Text(app.packageName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                trailingContent = {
                                    Checkbox(
                                        checked = checked,
                                        enabled = editable,
                                        onCheckedChange = { onToggle(app.packageName) },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun priorityPickerApps(
    apps: List<AppInfo>,
    saved: Set<String>,
    query: String,
    showSystemApps: Boolean,
): List<AppInfo> = apps.asSequence()
    .filter { showSystemApps || !it.isSystemApp }
    .filter {
        query.isBlank() ||
            it.label.contains(query, ignoreCase = true) ||
            it.packageName.contains(query, ignoreCase = true)
    }
    .sortedWith(
        compareByDescending<AppInfo> { it.packageName in saved }
            .thenBy { it.label.lowercase() }
            .thenBy { it.packageName },
    )
    .toList()

private val AppInfo.isSystemApp: Boolean
    get() = packageInfo.applicationInfo?.flags?.and(ApplicationInfo.FLAG_SYSTEM) != 0
