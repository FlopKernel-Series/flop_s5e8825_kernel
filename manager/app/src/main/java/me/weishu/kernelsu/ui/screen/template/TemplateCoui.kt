package me.weishu.kernelsu.ui.screen.template

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu as CouiMenu
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.TemplateInfo
import me.weishu.kernelsu.ui.component.coui.ManagerNextIcon
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton as CouiTopBarBackButton
import me.weishu.kernelsu.ui.component.material.SnackBarHost

@Composable
fun AppProfileTemplateScreenCoui(
    state: TemplateUiState,
    actions: TemplateActions,
    snackBarHost: SnackbarHostState,
) {
    val haptic = LocalHapticFeedback.current
    val pullToRefreshState = rememberPullToRefreshState()

    ManagerPageScaffold(
        title = stringResource(R.string.settings_profile_template),
        navigationIcon = { CouiTopBarBackButton(onClick = actions.onBack) },
        actions = {
            ImportExportButton(
                onImport = actions.onImport,
                onExport = actions.onExport,
            )
        },
        snackbarHost = { SnackBarHost(hostState = snackBarHost) },
        compact = true,
    ) { contentModifier ->
        PullToRefreshBox(
            modifier = contentModifier,
            isRefreshing = state.isRefreshing,
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                actions.onRefresh(true)
            },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    modifier = Modifier.align(Alignment.TopCenter),
                    isRefreshing = state.isRefreshing,
                    state = pullToRefreshState,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                SegmentedColumn(modifier = Modifier.padding(bottom = 13.dp)) {
                    item {
                        SegmentedListItem(
                            onClick = actions.onCreateTemplate,
                            headlineContent = { Text(stringResource(R.string.app_profile_template_create)) },
                            leadingContent = { Icon(Icons.Filled.Add, null) },
                            trailingContent = { ManagerNextIcon() },
                        )
                    }
                }

                when {
                    state.templateList.isNotEmpty() -> SegmentedColumn(
                        modifier = Modifier.padding(bottom = 13.dp),
                    ) {
                        state.templateList.forEach { template ->
                            item(key = template.id) {
                                TemplateItemCoui(
                                    template = template,
                                    onClick = { actions.onOpenTemplate(template) },
                                )
                            }
                        }
                    }

                    state.offline -> SegmentedColumn(
                        modifier = Modifier.padding(bottom = 13.dp),
                    ) {
                        item {
                            SegmentedListItem(
                                onClick = { actions.onRefresh(false) },
                                headlineContent = { Text(stringResource(R.string.network_offline)) },
                                trailingContent = {
                                    Text(
                                        text = stringResource(R.string.network_retry),
                                        color = CouiTheme.colorScheme.accent,
                                    )
                                },
                            )
                        }
                    }

                    !state.isRefreshing -> Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LoadingIndicator()
                    }
                }

                Spacer(
                    modifier = Modifier.height(
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp
                    )
                )
            }
        }
    }
}

@Composable
private fun ImportExportButton(
    onImport: () -> Unit,
    onExport: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val importText = stringResource(R.string.app_profile_import_from_clipboard)
    val exportText = stringResource(R.string.app_profile_export_to_clipboard)

    Box {
        ManagerTopBarButton(onClick = { expanded = true }) {
            Icon(
                Icons.Filled.ContentCopy,
                stringResource(R.string.app_profile_import_export),
            )
        }
        CouiMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = listOf(
                CouiMenuItem(value = 0, text = importText),
                CouiMenuItem(value = 1, text = exportText),
            ),
            onItemClick = { item ->
                expanded = false
                when (item.value) {
                    0 -> onImport()
                    1 -> onExport()
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateItemCoui(
    template: TemplateInfo,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        headlineContent = { Text(template.name) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${template.id}${if (template.author.isEmpty()) "" else "@${template.author}"}")
                Text(template.description)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TagCoui("UID: ${template.uid}")
                    TagCoui("GID: ${template.gid}")
                    TagCoui(template.context)
                    TagCoui(if (template.local) "local" else "remote")
                }
            }
        },
    )
}

@Composable
private fun TagCoui(label: String) {
    val accent = CouiTheme.colorScheme.accent
    Text(
        text = label,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 1.dp),
        color = accent,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
    )
}
