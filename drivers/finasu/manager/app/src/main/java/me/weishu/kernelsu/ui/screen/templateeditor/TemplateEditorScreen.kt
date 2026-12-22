package me.weishu.kernelsu.ui.screen.templateeditor

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.dropUnlessResumed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.toOrdinalList
import me.weishu.kernelsu.toRootProfileFlags
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.util.deleteAppProfileTemplate
import me.weishu.kernelsu.ui.viewmodel.TemplateViewModel

@Composable
fun TemplateEditorScreen(template: TemplateViewModel.TemplateInfo, readOnly: Boolean) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val isCreation = template.id.isBlank()

    var currentTemplate by rememberSaveable { mutableStateOf(template) }
    val scope = rememberCoroutineScope()
    var writing by remember { mutableStateOf(false) }
    val currentId = currentTemplate.id
    var conflictingId by remember(currentId) { mutableStateOf(false) }

    val saveTemplateFailed = stringResource(id = R.string.app_profile_template_save_failed)
    val idConflictError = stringResource(id = R.string.app_profile_template_id_exist)
    val idInvalidError = stringResource(id = R.string.app_profile_template_id_invalid)
    val invalidId = !isValidTemplateId(currentId)
    val idErrorHint = when {
        conflictingId -> idConflictError
        invalidId && currentId != template.id -> idInvalidError
        else -> ""
    }
    LaunchedEffect(currentId, isCreation, readOnly) {
        if (!isCreation || readOnly || invalidId) return@LaunchedEffect
        delay(120)
        conflictingId = withContext(Dispatchers.IO) { isTemplateExist(currentId) }
    }

    fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun finishEditing() {
        if (!readOnly) {
            navigator.setResult("template_edit", true)
        } else {
            navigator.pop()
        }
    }

    fun updateTemplate(updatedTemplate: TemplateViewModel.TemplateInfo) {
        currentTemplate = updatedTemplate
    }

    val uiState = TemplateEditorUiState(
        template = currentTemplate,
        initialTemplate = template,
        readOnly = readOnly,
        isCreation = isCreation,
        idErrorHint = idErrorHint,
    )

    fun saveCurrentTemplate() {
        if (writing) return
        val snapshot = currentTemplate
        val route = navigator.current()
        writing = true
        scope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { saveTemplate(snapshot, isCreation) }
                if (navigator.current() != route) return@launch
                if (saved) navigator.setResult("template_edit", true) else showToast(saveTemplateFailed)
            } finally {
                writing = false
            }
        }
    }

    val actions = TemplateEditorActions(
        onBack = dropUnlessResumed { finishEditing() },
        onDelete = {
            if (!writing) {
                val id = currentTemplate.id
                val route = navigator.current()
                writing = true
                scope.launch {
                    try {
                        val deleted = withContext(Dispatchers.IO) { deleteAppProfileTemplate(id) }
                        if (deleted && navigator.current() == route) navigator.setResult("template_edit", true)
                    } finally {
                        writing = false
                    }
                }
            }
        },
        onSave = ::saveCurrentTemplate,
        onNameChange = { value ->
            updateTemplate(currentTemplate.copy(name = value))
        },
        onIdChange = { value ->
            currentTemplate = currentTemplate.copy(id = value)
        },
        onAuthorChange = { value ->
            updateTemplate(currentTemplate.copy(author = value))
        },
        onDescriptionChange = { value ->
            updateTemplate(currentTemplate.copy(description = value))
        },
        onProfileChange = { profile ->
            updateTemplate(
                currentTemplate.copy(
                    uid = profile.uid,
                    gid = profile.gid,
                    groups = profile.groups,
                    capabilities = profile.capabilities,
                    context = profile.context,
                    namespace = profile.namespace,
                    rules = profile.rules.split("\n"),
                    flags = profile.flags.toRootProfileFlags().toOrdinalList(),
                )
            )
        },
    )

    if (LocalUiSkin.current == UiSkin.COUI) {
        TemplateEditorScreenCoui(state = uiState, actions = actions)
        return
    }

    TemplateEditorScreenMaterial(
        state = uiState,
        actions = actions,
    )
}
