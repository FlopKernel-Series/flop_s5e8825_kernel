package me.weishu.kernelsu.ui.component.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.util.listAppProfileTemplates
import me.weishu.kernelsu.ui.util.setSepolicy
import me.weishu.kernelsu.ui.viewmodel.getTemplateInfoById

@Composable
fun AppProfileConfig(
    modifier: Modifier = Modifier,
    fixedName: Boolean,
    enabled: Boolean,
    profile: Natives.Profile,
    onProfileChange: (Natives.Profile) -> Unit,
) {
    if (LocalUiSkin.current == UiSkin.COUI) {
        AppProfileConfigCoui(
            modifier = modifier,
            fixedName = fixedName,
            enabled = enabled,
            profile = profile,
            onProfileChange = onProfileChange
        )
    } else {
        AppProfileConfigMaterial(
            modifier = modifier,
            fixedName = fixedName,
            enabled = enabled,
            profile = profile,
            onProfileChange = onProfileChange
        )
    }
}

@Composable
fun RootProfileConfig(
    modifier: Modifier = Modifier,
    fixedName: Boolean,
    enabled: Boolean = true,
    profile: Natives.Profile,
    onProfileChange: (Natives.Profile) -> Unit,
) {
    if (LocalUiSkin.current == UiSkin.COUI) {
        RootProfileConfigCoui(
            modifier = modifier,
            enabled = enabled,
            profile = profile,
            onProfileChange = onProfileChange
        )
    } else {
        RootProfileConfigMaterial(
            modifier = modifier,
            enabled = enabled,
            profile = profile,
            onProfileChange = onProfileChange
        )
    }
}

@Composable
fun TemplateConfig(
    modifier: Modifier = Modifier,
    profile: Natives.Profile,
    onViewTemplate: (id: String) -> Unit = {},
    onManageTemplate: () -> Unit = {},
    onProfileChange: (Natives.Profile) -> Unit
) {
    val route = LocalNavigator.current.current()
    var profileTemplates by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(route) {
        profileTemplates = withContext(Dispatchers.IO) { listAppProfileTemplates() }
    }
    if (LocalUiSkin.current == UiSkin.COUI) {
        TemplateConfigCoui(
            profile = profile,
            profileTemplates = profileTemplates,
            onViewTemplate = onViewTemplate,
            onManageTemplate = onManageTemplate,
            onProfileChange = onProfileChange
        )
    } else {
        TemplateConfigMaterial(
            profile = profile,
            profileTemplates = profileTemplates,
            onViewTemplate = onViewTemplate,
            onManageTemplate = onManageTemplate,
            onProfileChange = onProfileChange
        )
    }
}

internal suspend fun loadTemplateProfile(profile: Natives.Profile, id: String): Natives.Profile? =
    withContext(Dispatchers.IO) {
        val template = getTemplateInfoById(id) ?: return@withContext null
        if (!setSepolicy(id, template.rules.joinToString("\n"))) return@withContext null
        profile.copy(
            rootTemplate = id,
            rootUseDefault = false,
            uid = template.uid,
            gid = template.gid,
            groups = template.groups,
            capabilities = template.capabilities,
            context = template.context,
            namespace = template.namespace,
        )
    }
