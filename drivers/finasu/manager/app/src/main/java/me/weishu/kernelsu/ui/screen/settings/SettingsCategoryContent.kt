package me.weishu.kernelsu.ui.screen.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Adb
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.LabelOff
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.FolkMountMode
import me.weishu.kernelsu.data.model.FolkMountProvider
import me.weishu.kernelsu.data.model.HomeLayoutStyle
import me.weishu.kernelsu.data.model.HomeBadge
import me.weishu.kernelsu.data.model.LayoutVariant
import me.weishu.kernelsu.data.model.NomountDriverState
import me.weishu.kernelsu.data.model.SupportLinksStyle
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.data.themestore.ThemeStoreMode
import me.weishu.kernelsu.ui.component.KsuIsValid
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.folkMountWarningText
import me.weishu.kernelsu.ui.component.settings.SettingsColumn
import me.weishu.kernelsu.ui.component.settings.SettingsDropdown
import me.weishu.kernelsu.ui.component.settings.SettingsItem
import me.weishu.kernelsu.ui.component.settings.SettingsSwitch
import me.weishu.kernelsu.ui.component.settings.TextInputDialog
import me.weishu.kernelsu.ui.screen.nomount.nomountUnavailableReason
import me.weishu.kernelsu.ui.theme.FontConfig
import me.weishu.kernelsu.ui.theme.FontMode
import me.weishu.kernelsu.ui.util.LauncherIconUtils

/**
 * Contents of each settings category, split out of the old flat hub. Every function emits its own
 * [SettingsColumn] groups; the hosting screen owns the scroll container, so these stay layout-free
 * and mirror each other's spacing.
 */

private val GroupModifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp)

/** Which text of the custom home card the shared text dialog is currently editing. */
private enum class SupportLinksCustomField { TITLE, SUBTITLE, URL }

/** Whether [value] is a link the home card can safely hand to the browser. */
internal fun isSupportedLinkUrl(value: String): Boolean =
    Uri.parse(value.trim()).scheme?.lowercase() in setOf("http", "https")

@Composable
fun GeneralCategoryContent(uiState: SettingsUiState, actions: SettingsScreenActions) {
    KsuIsValid {
        SettingsColumn(
            modifier = GroupModifier,
            content = listOf(
                {
                    SettingsSwitch(
                        icon = Icons.Filled.SystemUpdate,
                        title = stringResource(id = R.string.settings_check_update),
                        summary = stringResource(id = R.string.settings_check_update_summary),
                        checked = uiState.checkUpdate,
                        onCheckedChange = actions.onSetCheckUpdate
                    )
                },
                {
                    SettingsSwitch(
                        icon = Icons.Filled.SystemUpdateAlt,
                        title = stringResource(R.string.settings_check_patch_update),
                        summary = stringResource(R.string.settings_check_patch_update_summary),
                        checked = uiState.checkPatchUpdate,
                        onCheckedChange = actions.onSetCheckPatchUpdate,
                    )
                },
                {
                    SettingsSwitch(
                        icon = Icons.Filled.SystemUpdateAlt,
                        title = stringResource(id = R.string.settings_module_check_update),
                        summary = stringResource(id = R.string.settings_check_update_summary),
                        checked = uiState.checkModuleUpdate,
                        onCheckedChange = actions.onSetCheckModuleUpdate
                    )
                },
                {
                    SettingsSwitch(
                        icon = Icons.Filled.Speed,
                        title = stringResource(id = R.string.settings_github_mirror),
                        summary = stringResource(id = R.string.settings_github_mirror_summary),
                        checked = uiState.githubMirror,
                        onCheckedChange = actions.onSetGithubMirror
                    )
                }
            )
        )
    }

    val profileTemplate = stringResource(id = R.string.settings_profile_template)
    KsuIsValid {
        SettingsColumn(
            modifier = GroupModifier,
            content = listOf {
                SettingsItem(
                    onClick = actions.onOpenProfileTemplate,
                    headlineContent = { Text(profileTemplate) },
                    supportingContent = { Text(stringResource(id = R.string.settings_profile_template_summary)) },
                    leadingContent = { Icon(Icons.Filled.Description, profileTemplate) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                )
            }
        )
    }

    val appLanguage = stringResource(id = R.string.settings_app_language)
    SettingsColumn(
        modifier = GroupModifier,
        content = listOf {
            SettingsItem(
                onClick = actions.onOpenLanguage,
                headlineContent = { Text(appLanguage) },
                supportingContent = { Text(stringResource(id = R.string.settings_app_language_summary)) },
                leadingContent = { Icon(Icons.Filled.Translate, appLanguage) },
                trailingContent = {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            )
        }
    )
}

internal fun LazyListScope.appearanceCategoryContent(uiState: SettingsUiState, actions: SettingsScreenActions) {
    item("appearance") { AppearanceSettings(uiState, actions) }
    item("layout") { AppearanceLayoutSettings(uiState, actions) }
    item("title") { AdvancedTitleSettings(modifier = GroupModifier) }
    item("home-info") { AppearanceHomeInfo(uiState, actions) }
    item("density") { DisplayDensitySection(uiState, actions) }
}

@Composable
private fun AppearanceSettings(uiState: SettingsUiState, actions: SettingsScreenActions) {
    val context = LocalContext.current
    var launcherIconStyle by remember { mutableStateOf(LauncherIconUtils.currentStyle(context)) }
    val launcherIconLabels = LauncherIconUtils.styles.associateWith { style ->
        stringResource(
            when (style) {
                LauncherIconUtils.STYLE_GEOMETRY -> R.string.launcher_icon_style_geometry
                LauncherIconUtils.STYLE_KERNELSU -> R.string.launcher_icon_style_kernelsu
                else -> R.string.launcher_icon_style_default
            }
        )
    }

    val scope = rememberCoroutineScope()
    val fontRestoreTitle = stringResource(R.string.font_restore_default)
    val fontRestoreBody = stringResource(R.string.font_restore_default_confirm)
    val fontConfirm = stringResource(R.string.font_confirm)
    val fontCancel = stringResource(R.string.font_cancel)
    val fontRestoreConfirm = rememberConfirmDialog(onConfirm = {
        FontConfig.clearFont(context)
        Toast.makeText(context, R.string.font_restored, Toast.LENGTH_SHORT).show()
    })
    val pickFontLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) { FontConfig.saveFontFile(context, uri) }
            Toast.makeText(
                context,
                if (ok) R.string.font_applied else R.string.font_apply_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    SettingsColumn(
        modifier = GroupModifier,
        content = buildList {
            add {
                SettingsItem(
                    onClick = actions.onOpenTheme,
                    headlineContent = { Text(stringResource(id = R.string.settings_theme)) },
                    supportingContent = { Text(stringResource(id = R.string.settings_theme_summary)) },
                    leadingContent = { Icon(Icons.Filled.Palette, stringResource(id = R.string.settings_theme)) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                )
            }
            add {
                val supportedUiSkins = UiSkin.supported
                val uiSkinItems = supportedUiSkins.map { skin ->
                    stringResource(
                        when (skin) {
                            UiSkin.COUI -> R.string.settings_ui_skin_coui
                            else -> R.string.settings_ui_skin_material
                        }
                    )
                }
                val selectedUiSkin = supportedUiSkins.indexOf(uiState.uiSkin).coerceAtLeast(0)
                SettingsDropdown(
                    icon = Icons.Rounded.Layers,
                    title = stringResource(id = R.string.settings_ui_skin),
                    summary = stringResource(id = R.string.settings_ui_skin_summary),
                    items = uiSkinItems,
                    selectedIndex = selectedUiSkin,
                    onItemSelected = { index ->
                        actions.onSetUiSkin(supportedUiSkins.getOrElse(index) { UiSkin.MATERIAL })
                    },
                )
            }
            add {
                SettingsItem(
                    onClick = actions.onOpenWallpaper,
                    headlineContent = { Text(stringResource(id = R.string.wallpaper_title)) },
                    supportingContent = { Text(stringResource(id = R.string.settings_wallpaper_summary)) },
                    leadingContent = { Icon(Icons.Filled.Wallpaper, stringResource(id = R.string.wallpaper_title)) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                )
            }
            add {
                val fontModes = FontMode.entries
                val fontModeItems = fontModes.map { mode ->
                    stringResource(
                        when (mode) {
                            FontMode.APP_DEFAULT -> R.string.font_mode_app
                            FontMode.SYSTEM_DEFAULT -> R.string.font_mode_system
                            FontMode.CUSTOM -> R.string.font_mode_custom
                        }
                    )
                }
                val selectedFontMode = fontModes.indexOf(FontConfig.fontMode).coerceAtLeast(0)
                SettingsDropdown(
                    icon = Icons.Filled.FontDownload,
                    title = stringResource(id = R.string.font_title),
                    items = fontModeItems,
                    selectedIndex = selectedFontMode,
                    onItemSelected = { index ->
                        val mode = fontModes.getOrElse(index) { FontMode.SYSTEM_DEFAULT }
                        FontConfig.setFontMode(context, mode)
                        if (mode == FontMode.CUSTOM && FontConfig.customFontFilename == null) {
                            pickFontLauncher.launch("*/*")
                        }
                    }
                )
            }
            if (FontConfig.fontMode == FontMode.CUSTOM) {
                add {
                    val customFontFilename = FontConfig.customFontFilename
                    SettingsItem(
                        onClick = { pickFontLauncher.launch("*/*") },
                        headlineContent = { Text(stringResource(R.string.font_select_file)) },
                        supportingContent = customFontFilename?.let { filename -> { Text(filename) } },
                        leadingContent = { Icon(Icons.Filled.FontDownload, null) },
                    )
                }
                if (FontConfig.customFontFilename != null) {
                    add {
                        SettingsItem(
                            onClick = {
                                fontRestoreConfirm.showConfirm(
                                    title = fontRestoreTitle,
                                    content = fontRestoreBody,
                                    confirm = fontConfirm,
                                    dismiss = fontCancel,
                                )
                            },
                            headlineContent = { Text(stringResource(R.string.font_restore_default)) },
                            leadingContent = { Icon(Icons.Filled.Delete, null) },
                        )
                    }
                }
            }
            add {
                SettingsItem(
                    onClick = actions.onOpenThemeStore,
                    headlineContent = { Text(stringResource(id = R.string.theme_store_title)) },
                    supportingContent = { Text(stringResource(id = R.string.theme_store_subtitle)) },
                    leadingContent = { Icon(Icons.Filled.ShoppingBag, stringResource(id = R.string.theme_store_title)) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                )
            }
            add {
                val storeModeValues = listOf(ThemeStoreMode.BUILTIN, ThemeStoreMode.COMPAT)
                val storeModeItems = storeModeValues.map { mode ->
                    stringResource(
                        when (mode) {
                            ThemeStoreMode.COMPAT -> R.string.theme_store_mode_compat
                            else -> R.string.theme_store_mode_builtin
                        }
                    )
                }
                val selectedStoreMode =
                    storeModeValues.indexOf(ThemeStoreMode.normalize(uiState.themeStoreMode))
                        .coerceAtLeast(0)
                SettingsDropdown(
                    icon = Icons.Filled.Language,
                    title = stringResource(id = R.string.settings_theme_store_mode),
                    summary = stringResource(id = R.string.settings_theme_store_mode_summary),
                    items = storeModeItems,
                    selectedIndex = selectedStoreMode,
                    onItemSelected = { index ->
                        actions.onSetThemeStoreMode(
                            storeModeValues.getOrElse(index) { ThemeStoreMode.BUILTIN }
                        )
                    }
                )
            }
            add {
                val launcherIconItems = LauncherIconUtils.styles.map { style ->
                    launcherIconLabels[style] ?: style
                }
                val selectedLauncherIcon = LauncherIconUtils.styles
                    .indexOf(launcherIconStyle)
                    .coerceAtLeast(0)
                SettingsDropdown(
                    icon = Icons.Filled.Apps,
                    title = stringResource(id = R.string.settings_launcher_icon),
                    items = launcherIconItems,
                    selectedIndex = selectedLauncherIcon,
                    onItemSelected = { index ->
                        val style = LauncherIconUtils.styles.getOrElse(index) {
                            LauncherIconUtils.STYLE_DEFAULT
                        }
                        if (LauncherIconUtils.setStyle(context, style)) {
                            launcherIconStyle = style
                        }
                    }
                )
            }
        }
    )
}

@Composable
private fun AppearanceLayoutSettings(uiState: SettingsUiState, actions: SettingsScreenActions) {
    val context = LocalContext.current
    // Layout gathers the home screen's shape, the search pages' title treatment and the bottom
    // card, so everything that reshapes a page sits together. The three text rows below the card
    // picker only apply to the custom card, so they appear alongside it.
    var editingCustomField by rememberSaveable { mutableStateOf<SupportLinksCustomField?>(null) }
    val customFieldEditorVisible = rememberSaveable { mutableStateOf(false) }
    val homeBadgeEditorVisible = rememberSaveable { mutableStateOf(false) }
    val customCardSelected = uiState.supportLinksStyle == SupportLinksStyle.CUSTOM
    SettingsColumn(
        modifier = GroupModifier,
        title = stringResource(R.string.settings_section_layout),
    ) {
        item {
            val supportedHomeLayouts = HomeLayoutStyle.supported
            val homeLayoutItems = supportedHomeLayouts.map { style ->
                stringResource(
                    when (style) {
                        HomeLayoutStyle.GRID -> R.string.settings_home_layout_grid
                        HomeLayoutStyle.FOCUS -> R.string.settings_home_layout_focus
                        HomeLayoutStyle.DASHBOARD -> R.string.settings_home_layout_dashboard
                        HomeLayoutStyle.STATS -> R.string.settings_home_layout_stats
                        else -> R.string.settings_home_layout_circle
                    }
                )
            }
            val selectedHomeLayout =
                supportedHomeLayouts.indexOf(uiState.homeLayoutStyle).coerceAtLeast(0)
            SettingsDropdown(
                icon = Icons.Filled.GridView,
                title = stringResource(id = R.string.settings_home_layout),
                summary = stringResource(id = R.string.settings_home_layout_summary),
                items = homeLayoutItems,
                selectedIndex = selectedHomeLayout,
                onItemSelected = { index ->
                    actions.onSetHomeLayoutStyle(
                        supportedHomeLayouts.getOrElse(index) { HomeLayoutStyle.DEFAULT }
                    )
                }
            )
        }
        item(visible = uiState.homeLayoutStyle == HomeLayoutStyle.STATS) {
            val statsTopItems = listOf(
                stringResource(R.string.settings_stats_top_layout_list),
                stringResource(R.string.settings_stats_top_layout_grid),
            )
            SettingsDropdown(
                icon = Icons.Rounded.SpaceDashboard,
                title = stringResource(id = R.string.settings_stats_top_layout),
                items = statsTopItems,
                selectedIndex = if (uiState.statsTopLayout == "grid") 1 else 0,
                onItemSelected = { index ->
                    actions.onSetStatsTopLayout(if (index == 1) "grid" else "list")
                }
            )
        }
        item(
            visible = uiState.homeLayoutStyle == HomeLayoutStyle.CIRCLE ||
                (uiState.homeLayoutStyle == HomeLayoutStyle.STATS && uiState.statsTopLayout != "grid")
        ) {
            SettingsSwitch(
                icon = Icons.AutoMirrored.Rounded.LabelOff,
                title = stringResource(id = R.string.settings_home_hide_status_tag),
                summary = stringResource(id = R.string.settings_home_hide_status_tag_summary),
                checked = uiState.listWorkingCardModeHidden,
                onCheckedChange = actions.onSetListWorkingCardModeHidden
            )
        }
        item {
            val badges = HomeBadge.entries
            SettingsDropdown(
                icon = Icons.AutoMirrored.Filled.Label,
                title = stringResource(R.string.settings_home_badge),
                summary = stringResource(R.string.settings_home_badge_summary),
                items = badges.map { badge ->
                    badge.label ?: stringResource(
                        if (badge == HomeBadge.Automatic) R.string.settings_folk_mount_mode_auto
                        else R.string.settings_home_title_custom,
                    )
                },
                selectedIndex = uiState.homeBadge.ordinal,
                onItemSelected = { index ->
                    val badge = badges[index]
                    if (badge == HomeBadge.Custom) homeBadgeEditorVisible.value = true
                    else actions.onSetHomeBadge(badge, "")
                },
            )
        }
        if (uiState.uiSkin != UiSkin.COUI) {
            item {
                val supportedLayoutVariants = LayoutVariant.supported
                val layoutVariantItems = supportedLayoutVariants.map { variant ->
                    stringResource(
                        when (variant) {
                            LayoutVariant.M3E -> R.string.settings_layout_variant_m3e
                            else -> R.string.settings_layout_variant_traditional
                        }
                    )
                }
                val selectedLayoutVariant =
                    supportedLayoutVariants.indexOf(uiState.layoutVariant).coerceAtLeast(0)
                SettingsDropdown(
                    icon = Icons.Rounded.SpaceDashboard,
                    title = stringResource(id = R.string.settings_layout_variant),
                    summary = stringResource(id = R.string.settings_layout_variant_summary),
                    items = layoutVariantItems,
                    selectedIndex = selectedLayoutVariant,
                    onItemSelected = { index ->
                        actions.onSetLayoutVariant(
                            supportedLayoutVariants.getOrElse(index) { LayoutVariant.M3E }
                        )
                    }
                )
            }
        }
        item {
            val supportedSupportLinks = SupportLinksStyle.supported
            val supportLinksItems = supportedSupportLinks.map { style ->
                stringResource(
                    when (style) {
                        SupportLinksStyle.LEGACY -> R.string.settings_support_links_legacy
                        SupportLinksStyle.CUSTOM -> R.string.settings_support_links_custom
                        SupportLinksStyle.HIDDEN -> R.string.settings_support_links_hidden
                        else -> R.string.settings_support_links_finasu
                    }
                )
            }
            val selectedSupportLinks =
                supportedSupportLinks.indexOf(uiState.supportLinksStyle).coerceAtLeast(0)
            SettingsDropdown(
                icon = Icons.Filled.Info,
                title = stringResource(id = R.string.settings_support_links),
                summary = stringResource(id = R.string.settings_support_links_summary),
                items = supportLinksItems,
                selectedIndex = selectedSupportLinks,
                onItemSelected = { index ->
                    actions.onSetSupportLinksStyle(
                        supportedSupportLinks.getOrElse(index) { SupportLinksStyle.DEFAULT }
                    )
                }
            )
        }
        item(visible = customCardSelected) {
            SettingsItem(
                onClick = {
                    editingCustomField = SupportLinksCustomField.TITLE
                    customFieldEditorVisible.value = true
                },
                headlineContent = { Text(stringResource(R.string.settings_support_links_custom_title)) },
                supportingContent = {
                    Text(
                        uiState.supportLinksCustomTitle.ifBlank {
                            stringResource(R.string.settings_support_links_custom_title_summary)
                        }
                    )
                },
                leadingContent = { Icon(Icons.Rounded.TextFields, null) },
            )
        }
        item(visible = customCardSelected && uiState.uiSkin != UiSkin.COUI) {
            SettingsItem(
                onClick = {
                    editingCustomField = SupportLinksCustomField.SUBTITLE
                    customFieldEditorVisible.value = true
                },
                headlineContent = { Text(stringResource(R.string.settings_support_links_custom_subtitle)) },
                supportingContent = {
                    Text(
                        uiState.supportLinksCustomSubtitle.ifBlank {
                            stringResource(R.string.settings_support_links_custom_subtitle_summary)
                        }
                    )
                },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.Notes, null) },
            )
        }
        item(visible = customCardSelected) {
            SettingsItem(
                onClick = {
                    editingCustomField = SupportLinksCustomField.URL
                    customFieldEditorVisible.value = true
                },
                headlineContent = { Text(stringResource(R.string.settings_support_links_custom_url)) },
                supportingContent = {
                    Text(
                        uiState.supportLinksCustomUrl.ifBlank {
                            stringResource(R.string.settings_support_links_custom_url_summary)
                        }
                    )
                },
                leadingContent = { Icon(Icons.Rounded.Link, null) },
            )
        }
    }

    TextInputDialog(
        visible = homeBadgeEditorVisible,
        title = stringResource(R.string.settings_home_badge),
        label = stringResource(R.string.settings_home_title_custom),
        initialValue = uiState.homeBadgeText,
        maxLength = 12,
        onConfirm = { text ->
            actions.onSetHomeBadge(HomeBadge.Custom, text.replace('\n', ' ').replace('\r', ' '))
            homeBadgeEditorVisible.value = false
        },
        onDismiss = { homeBadgeEditorVisible.value = false },
    )

    val customField = editingCustomField ?: SupportLinksCustomField.TITLE
    TextInputDialog(
        visible = customFieldEditorVisible,
        title = stringResource(
            when (customField) {
                SupportLinksCustomField.TITLE -> R.string.settings_support_links_custom_title
                SupportLinksCustomField.SUBTITLE -> R.string.settings_support_links_custom_subtitle
                SupportLinksCustomField.URL -> R.string.settings_support_links_custom_url
            }
        ),
        label = stringResource(
            when (customField) {
                SupportLinksCustomField.TITLE -> R.string.settings_support_links_custom_title_summary
                SupportLinksCustomField.SUBTITLE -> R.string.settings_support_links_custom_subtitle_summary
                SupportLinksCustomField.URL -> R.string.settings_support_links_custom_url_summary
            }
        ),
        initialValue = when (customField) {
            SupportLinksCustomField.TITLE -> uiState.supportLinksCustomTitle
            SupportLinksCustomField.SUBTITLE -> uiState.supportLinksCustomSubtitle
            SupportLinksCustomField.URL -> uiState.supportLinksCustomUrl
        },
        onConfirm = { value ->
            when (customField) {
                SupportLinksCustomField.TITLE -> {
                    actions.onSetSupportLinksCustomTitle(value)
                    customFieldEditorVisible.value = false
                }
                SupportLinksCustomField.SUBTITLE -> {
                    actions.onSetSupportLinksCustomSubtitle(value)
                    customFieldEditorVisible.value = false
                }
                SupportLinksCustomField.URL -> {
                    // A malformed link would silently do nothing on the home screen, so refuse it here.
                    if (isSupportedLinkUrl(value)) {
                        actions.onSetSupportLinksCustomUrl(value)
                        customFieldEditorVisible.value = false
                    } else {
                        Toast.makeText(
                            context,
                            R.string.settings_support_links_custom_url_invalid,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        },
        onDismiss = { customFieldEditorVisible.value = false },
    )
}

@Composable
private fun AppearanceHomeInfo(uiState: SettingsUiState, actions: SettingsScreenActions) {
    // Optional rows only, mirroring FP: shortcuts to existing facts stay visible everywhere.
    val zygiskRowPresent = uiState.folkZygiskStatus?.providesImplementation() == true
    SettingsColumn(
        modifier = GroupModifier,
        title = stringResource(R.string.settings_home_info),
    ) {
        item {
            SettingsSwitch(
                icon = Icons.Filled.Fingerprint,
                title = stringResource(R.string.settings_hide_home_fingerprint),
                summary = stringResource(R.string.settings_hide_home_fingerprint_summary),
                checked = uiState.hideHomeFingerprint,
                onCheckedChange = actions.onSetHideHomeFingerprint,
            )
        }
        item(visible = zygiskRowPresent) {
            SettingsSwitch(
                icon = Icons.Filled.Vaccines,
                title = stringResource(R.string.settings_hide_home_zygisk),
                summary = stringResource(R.string.settings_hide_home_zygisk_summary),
                checked = uiState.hideHomeZygisk,
                onCheckedChange = actions.onSetHideHomeZygisk,
            )
        }
        item(visible = uiState.susfsDetected) {
            SettingsSwitch(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.settings_hide_home_susfs),
                summary = stringResource(R.string.settings_hide_home_susfs_summary),
                checked = uiState.hideHomeSusfs,
                onCheckedChange = actions.onSetHideHomeSusfs,
            )
        }
        item(visible = uiState.folkMountStatus != null && !uiState.folkMountReadError) {
            SettingsSwitch(
                icon = Icons.Filled.Layers,
                title = stringResource(R.string.settings_hide_home_mount),
                summary = stringResource(R.string.settings_hide_home_mount_summary),
                checked = uiState.hideHomeMount,
                onCheckedChange = actions.onSetHideHomeMount,
            )
        }
        item(visible = uiState.kernelFullVersionAvailable) {
            SettingsSwitch(
                icon = Icons.Filled.DeveloperBoard,
                title = stringResource(R.string.settings_hide_home_kernel_full_version),
                summary = stringResource(R.string.settings_hide_home_kernel_full_version_summary),
                checked = uiState.hideHomeKernelFullVersion,
                onCheckedChange = actions.onSetHideHomeKernelFullVersion,
            )
        }
        item(visible = uiState.hookTypeAvailable) {
            SettingsSwitch(
                icon = Icons.Filled.Tune,
                title = stringResource(R.string.settings_hide_home_hook_type),
                summary = stringResource(R.string.settings_hide_home_hook_type_summary),
                checked = uiState.hideHomeHookType,
                onCheckedChange = actions.onSetHideHomeHookType,
            )
        }
    }
}

@Composable
fun BehaviorCategoryContent(uiState: SettingsUiState, actions: SettingsScreenActions) {
    NavigationSettingsSection(uiState, actions)

    KsuIsValid {
        val suCompatModeItems = listOf(
            stringResource(id = R.string.settings_mode_enable_by_default),
            stringResource(id = R.string.settings_mode_disable_until_reboot),
            stringResource(id = R.string.settings_mode_disable_always),
        )

        SettingsColumn(
            modifier = GroupModifier,
            content = listOf(
                {
                    val suSummary = when (uiState.suCompatStatus) {
                        "forced" -> stringResource(R.string.feature_status_forced_summary)
                        "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                        "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                        else -> stringResource(id = R.string.settings_sucompat_summary)
                    }
                    SettingsDropdown(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = stringResource(id = R.string.settings_sucompat),
                        summary = suSummary,
                        items = suCompatModeItems,
                        enabled = uiState.suCompatStatus == "supported",
                        selectedIndex = uiState.suCompatMode,
                        onItemSelected = actions.onSetSuCompatMode
                    )
                },
                {
                    SettingsSwitch(
                        icon = Icons.Filled.RestartAlt,
                        title = stringResource(id = R.string.settings_soft_reboot),
                        summary = stringResource(id = R.string.settings_soft_reboot_summary),
                        enabled = !uiState.isLateLoadMode,
                        checked = uiState.isLateLoadMode || uiState.useSoftReboot,
                        onCheckedChange = actions.onSetUseSoftReboot
                    )
                },
                {
                    SettingsSwitch(
                        icon = Icons.Filled.DeveloperMode,
                        title = stringResource(id = R.string.enable_web_debugging),
                        summary = stringResource(id = R.string.enable_web_debugging_summary),
                        checked = uiState.enableWebDebugging,
                        onCheckedChange = actions.onSetEnableWebDebugging
                    )
                },
                {
                    SettingsSwitch(
                        icon = Icons.Filled.FlashOn,
                        title = stringResource(id = R.string.settings_auto_jailbreak),
                        summary = stringResource(id = R.string.settings_auto_jailbreak_summary),
                        enabled = uiState.isLateLoadMode,
                        checked = uiState.autoJailbreak,
                        onCheckedChange = actions.onSetAutoJailbreak
                    )
                }
            )
        )
    }

    ModuleCardSettingsSection()
    ModuleBannerSettingsSection()
}

@Composable
fun FunctionCategoryContent(uiState: SettingsUiState, actions: SettingsScreenActions) {
    KsuIsValid {
        if (uiState.externalFeatureChanges.isNotEmpty()) {
            SettingsColumn(
                modifier = GroupModifier,
                content = listOf {
                    SettingsItem(
                        leadingContent = { Icon(Icons.Filled.Warning, null) },
                        headlineContent = { Text(stringResource(R.string.feature_external_changes_title)) },
                        supportingContent = {
                            val details = mutableListOf<String>()
                            for (change in uiState.externalFeatureChanges) {
                                details += "${featureChangeLabel(change.name)}: " +
                                    "${featureChangeValue(change.expected)} → ${featureChangeValue(change.actual)}"
                            }
                            Text(
                                "${details.joinToString("\n")}\n\n" +
                                    stringResource(R.string.feature_external_changes_summary),
                            )
                        },
                    )
                },
            )
        }
        SettingsColumn(
            modifier = GroupModifier,
            content = buildList {
                add {
                    val umountSummary = when (uiState.kernelUmountStatus) {
                        "forced" -> stringResource(R.string.feature_status_forced_summary)
                        "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                        "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                        "supported" -> stringResource(id = R.string.settings_kernel_umount_summary)
                        else -> stringResource(id = R.string.settings_kernel_umount_unknown)
                    }
                    val runtime = when (uiState.kernelUmountValue) {
                        0L -> stringResource(R.string.settings_kernel_umount_off)
                        null -> stringResource(R.string.settings_kernel_umount_value_unknown)
                        else -> stringResource(R.string.settings_kernel_umount_on)
                    }
                    val persisted = when (uiState.kernelUmountPersistValue) {
                        0L -> stringResource(R.string.settings_kernel_umount_off)
                        null -> stringResource(R.string.settings_kernel_umount_value_unknown)
                        else -> stringResource(R.string.settings_kernel_umount_on)
                    }
                    SettingsSwitch(
                        icon = Icons.Filled.LayersClear,
                        title = stringResource(id = R.string.settings_kernel_umount),
                        summary = "$umountSummary\n${stringResource(R.string.settings_kernel_umount_values, runtime, persisted)}",
                        enabled = canChangeKernelUmount(
                            uiState.kernelUmountStatus,
                            uiState.kernelUmountValue,
                            uiState.isKernelUmountWriting,
                        ),
                        checked = uiState.kernelUmountValue?.let { it != 0L } == true,
                        onCheckedChange = actions.onSetKernelUmountEnabled,
                    )
                }
                add {
                    SettingsSwitch(
                        icon = Icons.AutoMirrored.Filled.Rule,
                        title = stringResource(id = R.string.settings_umount_modules_default),
                        summary = stringResource(id = R.string.settings_umount_modules_default_summary),
                        checked = uiState.isDefaultUmountModules,
                        onCheckedChange = actions.onSetDefaultUmountModules,
                    )
                }
                if (uiState.kernelUmountValue?.let { it != 0L } == true) add {
                    SettingsItem(
                        headlineContent = {
                            Text(stringResource(R.string.umount_paths_title))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.umount_paths_summary))
                        },
                        leadingContent = { Icon(Icons.Filled.LayersClear, null) },
                        onClick = actions.onOpenUmountPaths,
                    )
                }
                add {
                    SettingsSwitch(
                        icon = Icons.Filled.PhonelinkLock,
                        title = stringResource(id = R.string.settings_finasu_hide),
                        summary = stringResource(id = R.string.settings_finasu_hide_summary),
                        checked = uiState.isBootHideEnabled,
                        onCheckedChange = actions.onSetBootHideEnabled,
                    )
                }
                add {
                    val mountViewFilterSummary = when (uiState.mountViewFilterStatus) {
                        "forced" -> stringResource(R.string.feature_status_forced_summary)
                        "unsupported" -> stringResource(R.string.feature_status_unsupported_summary)
                        "managed" -> stringResource(R.string.feature_status_managed_summary)
                        "unavailable" -> stringResource(R.string.settings_mount_view_filter_unavailable)
                        else -> stringResource(R.string.settings_mount_view_filter_summary)
                    }
                    SettingsSwitch(
                        icon = Icons.Rounded.VisibilityOff,
                        title = stringResource(R.string.settings_mount_view_filter),
                        summary = mountViewFilterSummary,
                        enabled = uiState.mountViewFilterStatus == "supported" &&
                            !uiState.isMountViewFilterWriting,
                        checked = uiState.isMountViewFilterEnabled,
                        onCheckedChange = actions.onSetMountViewFilterEnabled,
                    )
                }
                add {
                    val avcSpoofSummary = when (uiState.avcSpoofStatus) {
                        "forced" -> stringResource(R.string.feature_status_forced_summary)
                        "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                        "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                        else -> stringResource(id = R.string.settings_avc_spoof_summary)
                    }
                    SettingsSwitch(
                        icon = Icons.Filled.Security,
                        title = stringResource(id = R.string.settings_avc_spoof),
                        summary = avcSpoofSummary,
                        enabled = uiState.avcSpoofStatus == "supported" && !uiState.isAvcSpoofWriting,
                        checked = uiState.isAvcSpoofEnabled,
                        onCheckedChange = actions.onSetAvcSpoofEnabled,
                    )
                }
                add {
                    val sulogSummary = when (uiState.sulogStatus) {
                        "forced" -> stringResource(R.string.feature_status_forced_summary)
                        "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                        "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                        else -> stringResource(id = R.string.settings_sulog_summary)
                    }
                    SettingsSwitch(
                        icon = Icons.AutoMirrored.Filled.Article,
                        title = stringResource(id = R.string.settings_sulog),
                        summary = sulogSummary,
                        enabled = uiState.sulogStatus == "supported",
                        checked = uiState.isSulogEnabled,
                        onCheckedChange = actions.onSetSulogEnabled,
                    )
                }
            },
        )

        // §6.1: hide the dynamic-manager toggle entirely when the kernel cannot support it, instead
        // of offering a switch that does nothing.
        if (uiState.isDynamicManagerAvailable) {
            SettingsColumn(
                modifier = GroupModifier,
                content = listOf {
                    SettingsSwitch(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = stringResource(id = R.string.allow_any_dynamic_manager),
                        summary = stringResource(id = R.string.allow_any_dynamic_manager_summary),
                        checked = uiState.allowAnyDynamicManager,
                        onCheckedChange = actions.onSetAllowAnyDynamicManager
                    )
                }
            )
        }

        SettingsColumn(
            modifier = GroupModifier,
            content = listOf(
                {
                    FolkZygiskStatusItem(uiState, actions)
                },
                {
                    SuiStatusItem(uiState, actions)
                },
                {
                    val folkMountStatus = uiState.folkMountStatus
                    val available = folkMountStatus != null && !uiState.folkMountReadError
                    val mode = folkMountStatus?.configuredMode
                    val modeItems = listOf(
                        stringResource(id = R.string.settings_folk_mount_mode_auto),
                        stringResource(id = R.string.settings_folk_mount_mode_builtin),
                        stringResource(id = R.string.settings_folk_mount_mode_metamodule),
                        stringResource(id = R.string.settings_folk_mount_mode_nomount),
                        stringResource(id = R.string.settings_folk_mount_mode_off),
                    )
                    val summary = when {
                        uiState.isFolkMountLoading ->
                            stringResource(id = R.string.settings_folk_mount_summary)

                        !available ->
                            stringResource(id = R.string.settings_folk_mount_unavailable_summary)

                        else -> {
                            val base = stringResource(
                                id = when (mode) {
                                    FolkMountMode.AUTO -> R.string.settings_folk_mount_mode_auto_summary
                                    FolkMountMode.BUILTIN -> R.string.settings_folk_mount_mode_builtin_summary
                                    FolkMountMode.METAMODULE -> R.string.settings_folk_mount_mode_metamodule_summary
                                    FolkMountMode.NOMOUNT -> R.string.settings_folk_mount_mode_nomount_summary
                                    FolkMountMode.OFF -> R.string.settings_folk_mount_mode_off_summary
                                    null -> R.string.settings_folk_mount_summary
                                }
                            )
                            val bootLine = when (folkMountStatus.bootProvider) {
                                FolkMountProvider.BUILTIN -> stringResource(
                                    id = R.string.settings_folk_mount_boot_provider,
                                    stringResource(id = R.string.settings_folk_mount_provider_builtin)
                                )

                                FolkMountProvider.METAMODULE -> stringResource(
                                    id = R.string.settings_folk_mount_boot_provider,
                                    stringResource(id = R.string.settings_folk_mount_provider_metamodule)
                                )

                                FolkMountProvider.NOMOUNT -> stringResource(
                                    id = R.string.settings_folk_mount_boot_provider,
                                    stringResource(id = R.string.settings_folk_mount_provider_nomount)
                                )

                                FolkMountProvider.NONE -> stringResource(
                                    id = R.string.settings_folk_mount_provider_none
                                )

                                null -> stringResource(id = R.string.settings_folk_mount_boot_provider_unknown)
                            }
                            val compatHint = when {
                                mode == FolkMountMode.BUILTIN && folkMountStatus.metamoduleEnabled ->
                                    stringResource(id = R.string.settings_folk_mount_metamodule_compat_hint)

                                mode == FolkMountMode.NOMOUNT &&
                                    folkMountStatus.bootProvider != null &&
                                    folkMountStatus.bootProvider != FolkMountProvider.NOMOUNT ->
                                    folkMountWarningText(folkMountStatus)
                                        ?: stringResource(
                                            id = R.string.settings_folk_mount_nomount_unavailable_hint
                                        )

                                else -> null
                            }
                            listOfNotNull(
                                base,
                                bootLine,
                                stringResource(id = R.string.settings_folk_mount_reboot_hint),
                                compatHint,
                            ).joinToString("\n")
                        }
                    }
                    SettingsDropdown(
                        icon = Icons.Filled.Layers,
                        title = stringResource(id = R.string.settings_folk_mount),
                        summary = summary,
                        items = if (available) modeItems else emptyList(),
                        enabled = available && !uiState.isFolkMountLoading && !uiState.isFolkMountWriting,
                        selectedIndex = mode?.ordinal ?: 0,
                        onItemSelected = { index ->
                            FolkMountMode.entries.getOrNull(index)?.let(actions.onSetFolkMountMode)
                        }
                    )
                },
                {
                    // NoMount is its own page: the row only reports the driver
                    // and injection state, never a success it did not observe.
                    val nomount = uiState.nomountStatus
                    val nomountSummary = when {
                        uiState.isNomountLoading -> stringResource(R.string.nomount_loading)
                        uiState.nomountReadError -> stringResource(R.string.nomount_read_error)
                        nomount == null -> stringResource(R.string.nomount_loading)
                        // Say why it is unusable and what to do, not just that it is.
                        !nomount.apiOk -> nomountUnavailableReason(nomount) ?: stringResource(
                            id = R.string.nomount_driver_unavailable,
                            stringResource(
                                id = when (nomount.driverState) {
                                    NomountDriverState.ABSENT -> R.string.nomount_driver_absent
                                    NomountDriverState.OUTDATED -> R.string.nomount_driver_outdated
                                    NomountDriverState.READY -> R.string.nomount_driver_ready
                                }
                            )
                        )
                        else -> stringResource(
                            id = R.string.nomount_rules_value,
                            nomount.rulesApplied,
                            nomount.rulesExpected,
                        )
                    }
                    SettingsItem(
                        headlineContent = { Text(stringResource(id = R.string.settings_nomount)) },
                        supportingContent = { Text(nomountSummary) },
                        leadingContent = { Icon(Icons.Filled.Layers, null) },
                        onClick = actions.onOpenNomount,
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        },
                    )
                },
                {
                    // UTS View has enough configuration that a switch in the
                    // settings list would misrepresent it as a single toggle.
                    SettingsItem(
                        headlineContent = { Text(stringResource(id = R.string.settings_uts_view)) },
                        supportingContent = { Text(stringResource(id = R.string.settings_uts_view_summary)) },
                        leadingContent = { Icon(Icons.Rounded.TextFields, null) },
                        onClick = actions.onOpenUtsView,
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        },
                    )
                },
                {
                    SettingsItem(
                        headlineContent = { Text(stringResource(id = R.string.settings_netisolate)) },
                        supportingContent = {
                            Text(stringResource(id = R.string.settings_netisolate_summary))
                        },
                        leadingContent = { Icon(Icons.Filled.WifiOff, null) },
                        onClick = actions.onOpenNetIsolate,
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        },
                    )
                }
            )
        )
    }
}

@Composable
private fun featureChangeLabel(name: String): String = when (name) {
    "su_compat" -> stringResource(R.string.settings_sucompat)
    "kernel_umount" -> stringResource(R.string.settings_kernel_umount)
    "sulog" -> stringResource(R.string.settings_sulog)
    "adb_root" -> stringResource(R.string.settings_adb_root)
    "selinux_hide" -> stringResource(R.string.settings_selinux_hide)
    "avc_spoof" -> stringResource(R.string.settings_avc_spoof)
    "shell_su_adb_only" -> stringResource(R.string.settings_shell_su_adb_only)
    "mount_view_filter" -> stringResource(R.string.settings_mount_view_filter)
    else -> name
}

@Composable
private fun featureChangeValue(value: Long): String = stringResource(
    if (value == 0L) R.string.feature_external_value_off else R.string.feature_external_value_on,
)

@Composable
fun SecurityCategoryContent(uiState: SettingsUiState, actions: SettingsScreenActions) {
    val showSELinuxModeDialog = remember { mutableStateOf(false) }
    KsuIsValid {
        SettingsColumn(
            modifier = GroupModifier,
            content = listOf(
                {
                    val selinuxHideSummary = when (uiState.selinuxHideStatus) {
                        "forced" -> stringResource(R.string.feature_status_forced_summary)
                        "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                        "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                        else -> stringResource(id = R.string.settings_selinux_hide_summary)
                    }
                    SettingsSwitch(
                        icon = Icons.Filled.Security,
                        title = stringResource(id = R.string.settings_selinux_hide),
                        summary = selinuxHideSummary,
                        enabled = uiState.selinuxHideStatus == "supported",
                        checked = uiState.isSelinuxHideEnabled,
                        onCheckedChange = actions.onSetSelinuxHideEnabled
                    )
                },
                {
                    val modeDisplay = when (uiState.selinuxMode) {
                        "Enforcing" -> stringResource(R.string.settings_selinux_mode_enforcing)
                        "Permissive" -> stringResource(R.string.settings_selinux_mode_permissive)
                        "Disabled" -> stringResource(R.string.selinux_status_disabled)
                        else -> stringResource(R.string.selinux_status_unknown)
                    }
                    val modeTitle = stringResource(R.string.settings_selinux_mode)
                    SettingsItem(
                        onClick = { showSELinuxModeDialog.value = true },
                        enabled = !uiState.isSELinuxModeWriting,
                        headlineContent = { Text(modeTitle) },
                        supportingContent = {
                            Text(stringResource(R.string.settings_selinux_current_mode, modeDisplay))
                        },
                        leadingContent = { Icon(Icons.Filled.Lock, modeTitle) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        },
                    )
                },
                {
                    val adbRootSummary = when (uiState.adbRootStatus) {
                        "forced" -> stringResource(R.string.feature_status_forced_summary)
                        "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                        "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                        else -> stringResource(id = R.string.settings_adb_root_summary)
                    }
                    SettingsSwitch(
                        icon = Icons.Filled.Adb,
                        title = stringResource(id = R.string.settings_adb_root),
                        summary = adbRootSummary,
                        enabled = uiState.adbRootStatus == "supported",
                        checked = uiState.isAdbRootEnabled,
                        onCheckedChange = actions.onSetAdbRootEnabled
                    )
                },
                {
                    val summary = when (uiState.shellSuAdbOnlyStatus) {
                        "unsupported" -> stringResource(R.string.feature_status_unsupported_summary)
                        "managed" -> stringResource(R.string.feature_status_managed_summary)
                        "forced" -> stringResource(R.string.feature_status_forced_summary)
                        else -> stringResource(R.string.settings_shell_su_adb_only_summary)
                    }
                    SettingsSwitch(
                        icon = Icons.Filled.VerifiedUser,
                        title = stringResource(R.string.settings_shell_su_adb_only),
                        summary = summary,
                        enabled = uiState.shellSuAdbOnlyStatus == "supported",
                        checked = uiState.isShellSuAdbOnlyEnabled,
                        onCheckedChange = actions.onSetShellSuAdbOnlyEnabled
                    )
                }
            )
        )
    }

    SELinuxModeDialog(
        visible = showSELinuxModeDialog,
        currentMode = uiState.selinuxMode,
        onDismiss = { showSELinuxModeDialog.value = false },
        onConfirm = actions.onSetSELinuxMode,
    )
}
