package me.weishu.kernelsu.ui.screen.settings

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.modulebanner.BannerApiClient
import me.weishu.kernelsu.modulebanner.ModuleBannerConfig
import me.weishu.kernelsu.modulebanner.ModuleCardConfig
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.settings.SettingsColumn
import me.weishu.kernelsu.ui.component.settings.SettingsDropdown
import me.weishu.kernelsu.ui.component.settings.SettingsItem
import me.weishu.kernelsu.ui.component.settings.SettingsSlider
import me.weishu.kernelsu.ui.component.settings.SettingsSwitch
import me.weishu.kernelsu.ui.component.settings.TextInputDialog
import me.weishu.kernelsu.ui.component.material.snapToPercent
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route

private val SectionModifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp)

@Composable
fun ModuleCardSettingsSection() {
    val coui = LocalUiSkin.current == UiSkin.COUI
    SettingsColumn(
        modifier = SectionModifier,
        title = stringResource(R.string.settings_module_display),
    ) {
        item {
            SettingsSwitch(
                icon = Icons.Filled.Description,
                title = stringResource(R.string.module_card_show_more_info),
                summary = stringResource(R.string.module_card_show_more_info_summary),
                checked = ModuleCardConfig.showMoreInfo,
                onCheckedChange = ModuleCardConfig::updateShowMoreInfo,
            )
        }
        item {
            SettingsSwitch(
                icon = Icons.Filled.Layers,
                title = stringResource(R.string.module_card_fold_system),
                summary = stringResource(R.string.module_card_fold_system_summary),
                checked = ModuleCardConfig.foldSystemModule,
                onCheckedChange = ModuleCardConfig::updateFoldSystemModule,
            )
        }
        // COUI cards are always separate, so the joined-group option has nothing to control there.
        if (!coui) {
            item {
                SettingsSwitch(
                    icon = Icons.Filled.GridView,
                    title = stringResource(R.string.module_card_spliced),
                    summary = stringResource(R.string.module_card_spliced_summary),
                    checked = ModuleCardConfig.splicedCardGroup,
                    onCheckedChange = ModuleCardConfig::updateSplicedCardGroup,
                )
            }
        }
        item {
            val styleItems = listOf(
                stringResource(R.string.module_card_style_full),
                stringResource(R.string.module_card_style_icon),
            )
            SettingsDropdown(
                icon = Icons.Filled.Palette,
                title = stringResource(R.string.module_card_button_style),
                summary = stringResource(R.string.module_card_button_style_summary),
                items = styleItems,
                selectedIndex = if (ModuleCardConfig.buttonStyle == ModuleCardConfig.STYLE_ICON_ONLY) 1 else 0,
                onItemSelected = { index ->
                    ModuleCardConfig.updateButtonStyle(
                        if (index == 1) ModuleCardConfig.STYLE_ICON_ONLY else ModuleCardConfig.STYLE_FULL
                    )
                },
            )
        }
    }
}

@Composable
fun ModuleBannerSettingsSection() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val showSourceDialog = remember { mutableStateOf(false) }
    val policy = ModuleBannerConfig.policy
    // API controls follow the same parent gates used by card rendering.
    val apiRowsVisible = policy.apiActive
    val apiConfigured = ModuleBannerConfig.effectiveApiSource.isNotEmpty()

    SettingsColumn(
        modifier = SectionModifier,
        title = stringResource(R.string.settings_module_banner),
    ) {
        // Every switch here is a full-width row that sits right above the opacity slider, so it must
        // not be flipped by a drag aimed at the slider: these rows answer to a real tap only.
        item {
            SettingsSwitch(
                icon = Icons.Filled.Wallpaper,
                title = stringResource(R.string.module_banner_enabled),
                summary = stringResource(R.string.module_banner_enabled_summary),
                checked = ModuleBannerConfig.enabled,
                requireStationaryTap = true,
                onCheckedChange = ModuleBannerConfig::updateEnabled,
            )
        }
        item(visible = ModuleBannerConfig.enabled) {
            SettingsSwitch(
                icon = Icons.Outlined.Cloud,
                title = stringResource(R.string.module_banner_folk),
                summary = stringResource(R.string.module_banner_folk_summary),
                checked = ModuleBannerConfig.folkEnabled,
                requireStationaryTap = true,
                onCheckedChange = ModuleBannerConfig::updateFolkEnabled,
            )
        }
        item(visible = policy.active) {
            SettingsSwitch(
                icon = Icons.Outlined.Cloud,
                title = stringResource(R.string.module_banner_api_mode),
                summary = stringResource(R.string.module_banner_api_mode_summary),
                checked = ModuleBannerConfig.apiModeEnabled,
                requireStationaryTap = true,
                onCheckedChange = ModuleBannerConfig::updateApiModeEnabled,
            )
        }
        item(visible = apiRowsVisible) {
            SettingsItem(
                onClick = { showSourceDialog.value = true },
                leadingContent = { Icon(Icons.Outlined.Cloud, null) },
                headlineContent = { Text(stringResource(R.string.module_banner_api_source)) },
                supportingContent = {
                    Text(
                        if (apiConfigured) ModuleBannerConfig.effectiveApiSource
                        else stringResource(R.string.module_banner_api_source_not_configured)
                    )
                },
            )
        }
        item(visible = apiRowsVisible) {
            SettingsItem(
                onClick = { navigator.push(Route.ApiMarketplace) },
                leadingContent = { Icon(Icons.Outlined.Cloud, null) },
                headlineContent = { Text(stringResource(R.string.module_banner_marketplace)) },
                supportingContent = { Text(stringResource(R.string.module_banner_marketplace_summary)) },
            )
        }
        item(visible = apiRowsVisible) {
            SettingsItem(
                onClick = {
                    BannerApiClient.clearAll(context)
                    ModuleBannerConfig.requestReload()
                    Toast.makeText(context, R.string.module_banner_cache_cleared, Toast.LENGTH_SHORT).show()
                },
                leadingContent = { Icon(Icons.Outlined.Cloud, null) },
                headlineContent = { Text(stringResource(R.string.module_banner_clear_cache)) },
            )
        }
        item(visible = ModuleBannerConfig.enabled) {
            SettingsSwitch(
                icon = Icons.Filled.Wallpaper,
                title = stringResource(R.string.module_banner_custom_opacity),
                summary = stringResource(R.string.module_banner_custom_opacity_summary),
                checked = ModuleBannerConfig.customOpacityEnabled,
                requireStationaryTap = true,
                onCheckedChange = ModuleBannerConfig::updateCustomOpacityEnabled,
            )
        }
        item(visible = ModuleBannerConfig.enabled && ModuleBannerConfig.customOpacityEnabled) {
            SettingsSlider(
                icon = Icons.Filled.Wallpaper,
                title = stringResource(R.string.module_banner_opacity),
                value = ModuleBannerConfig.customOpacity,
                valueRange = 0.1f..1f,
                valueText = { "${(it * 100f).roundToInt()}%" },
                onValueChange = { ModuleBannerConfig.editCustomOpacity(snapToPercent(it)) },
                onValueChangeFinished = { ModuleBannerConfig.persist() },
            )
        }
    }

    BannerApiSourceDialog(
        visible = showSourceDialog,
        onDismiss = { showSourceDialog.value = false },
    )
}

@Composable
private fun BannerApiSourceDialog(
    visible: MutableState<Boolean>,
    onDismiss: () -> Unit,
) {
    TextInputDialog(
        visible = visible,
        title = stringResource(R.string.module_banner_api_source_dialog_title),
        label = stringResource(R.string.module_banner_api_source_hint),
        initialValue = ModuleBannerConfig.apiSource,
        onConfirm = { value ->
            ModuleBannerConfig.updateApiSource(value)
            visible.value = false
        },
        onDismiss = onDismiss,
    )
}
