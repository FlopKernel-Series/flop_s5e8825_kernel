package me.weishu.kernelsu.ui.screen.uts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itos.coui.checkbox.Checkbox as CouiCheckbox
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.uts.UtsTarget
import me.weishu.kernelsu.data.uts.UtsTargetApp
import me.weishu.kernelsu.ui.component.AppIconImage
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedItem
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.SegmentedTextField
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle

@Composable
fun TargetAppSheetCoui(
    visible: MutableState<Boolean>,
    apps: List<UtsTargetApp>,
    selectedTargets: List<UtsTarget>,
    loading: Boolean,
    maxTargets: Int,
    title: String,
    countText: @Composable (Int, Int) -> String,
    onConfirm: (List<UtsTarget>) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var selected by remember(selectedTargets) {
        mutableStateOf(selectedTargets.associateBy { it.uid })
    }
    val allApps = remember(apps, selectedTargets) {
        val loadedUids = apps.mapTo(mutableSetOf()) { it.uid }
        apps + selectedTargets
            .filter { it.uid !in loadedUids }
            .map { target ->
                UtsTargetApp(
                    label = target.packageName,
                    packageName = target.packageName,
                    uid = target.uid,
                    isSystem = false,
                    packageInfo = null,
                    missing = true,
                )
            }
    }
    val visibleApps = remember(allApps, query, showSystemApps) {
        allApps.filter { app ->
            (app.missing || showSystemApps || !app.isSystem) &&
                (query.isBlank() ||
                    app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true))
        }
    }
    val summaryColor = CouiTheme.colorScheme.onSurfaceVariant
    val initialUids = remember(selectedTargets) { selectedTargets.mapTo(mutableSetOf()) { it.uid } }
    val closeSheet: () -> Unit = {
        visible.value = false
        if (selected.keys != initialUids) onConfirm(selected.values.toList())
    }

    BottomSheet(
        visible = visible,
        onDismissRequest = closeSheet,
        scrollableContent = false,
        titleContent = { Text(title, style = rememberCouiTextStyle(CouiTextKind.SheetTitle)) },
        leadingButton = CouiSheetButton(
            onClick = closeSheet,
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
                text = countText(selected.size, maxTargets),
                modifier = Modifier.fillMaxWidth(),
                color = summaryColor,
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                textAlign = TextAlign.Center,
            )

            SegmentedColumn {
                item {
                    SegmentedTextField(
                        label = stringResource(R.string.uts_view_search_apps),
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                    )
                }
                item {
                    SegmentedSwitchItem(
                        title = stringResource(R.string.uts_view_show_system_apps),
                        checked = showSystemApps,
                        onCheckedChange = { showSystemApps = it },
                    )
                }
            }

            if (loading) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    itemsIndexed(visibleApps, key = { _, app -> app.uid }) { index, app ->
                        val checked = selected.containsKey(app.uid)
                        val canSelect = checked || selected.size < maxTargets
                        SegmentedItem(index = index, count = visibleApps.size) {
                            SegmentedListItem(
                                checked = checked,
                                enabled = canSelect,
                                onCheckedChange = {
                                    selected = selected.toMutableMap().apply {
                                        if (checked) {
                                            remove(app.uid)
                                        } else if (size < maxTargets) {
                                            put(
                                                app.uid,
                                                UtsTarget(
                                                    packageName = app.packageName,
                                                    uid = app.uid,
                                                ),
                                            )
                                        }
                                    }
                                },
                                leadingContent = {
                                    app.packageInfo?.let { packageInfo ->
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
                                headlineContent = {
                                    Text(
                                        text = app.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = stringResource(
                                            if (app.missing) {
                                                R.string.uts_view_target_missing
                                            } else {
                                                R.string.uts_view_target_app_summary
                                            },
                                            app.packageName,
                                            app.uid,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingContent = {
                                    CouiCheckbox(checked = checked, enabled = canSelect)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
