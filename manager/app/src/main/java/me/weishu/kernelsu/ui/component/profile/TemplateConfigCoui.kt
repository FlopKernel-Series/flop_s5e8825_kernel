package me.weishu.kernelsu.ui.component.profile

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReadMore
import androidx.compose.material.icons.filled.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.ManagerActionButton
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.profile.dialogs.SingleSelectDialogCoui

private data class CouiTemplateOption(
    val id: String,
    val name: String
)

@Composable
fun TemplateConfigCoui(
    profile: Natives.Profile,
    profileTemplates: List<String>?,
    onViewTemplate: (id: String) -> Unit = {},
    onManageTemplate: () -> Unit = {},
    onProfileChange: (Natives.Profile) -> Unit
) {
    val showDialog = remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latestProfile = rememberUpdatedState(profile)
    val template = profile.rootTemplate ?: ""
    val noTemplates = profileTemplates?.isEmpty() == true

    val templateOptions = remember(profileTemplates) {
        profileTemplates.orEmpty().map { tid ->
            CouiTemplateOption(tid, tid)
        }
    }

    val selectedTemplate = remember(template, templateOptions) {
        templateOptions.find { it.id == template } ?: templateOptions.firstOrNull()
    }

    if (selectedTemplate != null) {
        SingleSelectDialogCoui(
            title = stringResource(R.string.profile_template),
            items = templateOptions,
            selectedItem = selectedTemplate,
            itemTitle = { it.name },
            onConfirm = { selected ->
                showDialog.value = false
                scope.launch {
                    val updated = loadTemplateProfile(profile, selected.id)
                    if (updated != null && latestProfile.value == profile) onProfileChange(updated)
                }
            },
            onDismiss = { showDialog.value = false },
            visible = showDialog.value,
        )
    }

    val selectedTemplateName = template.ifEmpty { "None" }

    SegmentedColumn(
        modifier = Modifier.padding(horizontal = 16.dp),
        content = buildList {
            add {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.profile_template)) },
                    supportingContent = { Text(selectedTemplateName) },
                    trailingContent = {
                        if (noTemplates) {
                            ManagerActionButton(onClick = onManageTemplate) {
                                Icon(Icons.Filled.Create, contentDescription = stringResource(R.string.settings_profile_template))
                            }
                        }
                    },
                    onClick = {
                        if (templateOptions.isNotEmpty()) {
                            showDialog.value = true
                        }
                    }
                )
            }
            if (template.isNotEmpty()) add {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.app_profile_template_view)) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.ReadMore, contentDescription = null)
                    },
                    onClick = { onViewTemplate(template) }
                )
            }
        }
    )
}
