package me.weishu.kernelsu.ui.screen.templateeditor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedTextField
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton as CouiTopBarBackButton
import me.weishu.kernelsu.ui.component.profile.RootProfileConfigCoui

@Composable
fun TemplateEditorScreenCoui(
    state: TemplateEditorUiState,
    actions: TemplateEditorActions,
) {
    val title = when {
        state.isCreation -> stringResource(R.string.app_profile_template_create)
        state.readOnly -> stringResource(R.string.app_profile_template_view)
        else -> stringResource(R.string.app_profile_template_edit)
    }
    val nameLabel = stringResource(R.string.app_profile_template_name)
    val idLabel = stringResource(R.string.app_profile_template_id)
    val authorLabel = stringResource(R.string.module_author)
    val descriptionLabel = stringResource(R.string.app_profile_template_description)

    ManagerPageScaffold(
        title = title,
        navigationIcon = { CouiTopBarBackButton(onClick = actions.onBack) },
        actions = {
            if (!state.readOnly) {
                ManagerTopBarButton(onClick = actions.onDelete) {
                    Icon(
                        Icons.Filled.DeleteForever,
                        stringResource(R.string.app_profile_template_delete),
                    )
                }
                ManagerTopBarButton(onClick = actions.onSave) {
                    Icon(
                        Icons.Filled.Save,
                        stringResource(R.string.app_profile_template_save),
                    )
                }
            }
        },
        compact = true,
    ) { contentModifier ->
        Column(
            modifier = contentModifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            if (state.titleSummary.isNotBlank()) {
                Text(
                    text = state.titleSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }

            SegmentedColumn(modifier = Modifier.padding(bottom = 13.dp)) {
                if (state.readOnly) {
                    item {
                        SegmentedListItem(
                            headlineContent = { Text(nameLabel) },
                            supportingContent = { Text(state.template.name) },
                        )
                    }
                    item {
                        SegmentedListItem(
                            headlineContent = { Text(authorLabel) },
                            supportingContent = { Text(state.template.author.ifEmpty { "—" }) },
                        )
                    }
                    item {
                        SegmentedListItem(
                            headlineContent = { Text(descriptionLabel) },
                            supportingContent = {
                                Text(state.template.description.ifEmpty { "—" })
                            },
                        )
                    }
                } else {
                    item {
                        TemplateFieldCoui(
                            label = nameLabel,
                            value = state.template.name,
                            onValueChange = actions.onNameChange,
                        )
                    }
                    if (state.isCreation) {
                        item {
                            TemplateFieldCoui(
                                label = idLabel,
                                value = state.template.id,
                                isError = state.idErrorHint.isNotEmpty(),
                                errorHint = state.idErrorHint,
                                onValueChange = actions.onIdChange,
                            )
                        }
                    }
                    item {
                        TemplateFieldCoui(
                            label = authorLabel,
                            value = state.template.author,
                            onValueChange = actions.onAuthorChange,
                        )
                    }
                    item {
                        TemplateFieldCoui(
                            label = descriptionLabel,
                            value = state.template.description,
                            multiline = true,
                            onValueChange = actions.onDescriptionChange,
                        )
                    }
                }
            }

            RootProfileConfigCoui(
                profile = toNativeProfile(state.template),
                onProfileChange = actions.onProfileChange,
                enabled = !state.readOnly,
            )

            Spacer(
                modifier = Modifier.height(
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp
                )
            )
        }
    }
}

@Composable
private fun TemplateFieldCoui(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    errorHint: String = "",
    isError: Boolean = false,
    multiline: Boolean = false,
) {
    SegmentedTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        singleLine = !multiline,
        minLines = 1,
        maxLines = if (multiline) 8 else 1,
        isError = isError,
        supportingContent = if (isError && errorHint.isNotEmpty()) {
            {
                Text(
                    text = errorHint,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        } else {
            null
        },
    )
}
