package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.theme.CouiTheme
import com.itos.coui.text.CouiTextKind
import kotlinx.coroutines.flow.first
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.CouiCard
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerNextIcon
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SendLogListItem
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.component.settings.ProfileConfig
import me.weishu.kernelsu.ui.component.settings.ProfileEditSheet
import me.weishu.kernelsu.ui.component.settings.ProfileHeader
import me.weishu.kernelsu.ui.component.settings.SettingsCategory
import me.weishu.kernelsu.ui.component.settings.SettingsCategoryEntry
import me.weishu.kernelsu.ui.component.uninstalldialog.UninstallDialog
import me.weishu.kernelsu.ui.coui.CouiIconMapping
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.screen.settings.search.SettingsHubAction
import me.weishu.kernelsu.ui.screen.settings.search.SettingsSearchTarget
import me.weishu.kernelsu.ui.util.resolveDeviceName

private const val BUG_FEEDBACK_URL = "https://github.com/LyraVoid/FinaSU/issues/new/choose"

@Composable
fun SettingPagerCoui(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
) {
    val snackBarHost = remember { SnackbarHostState() }
    val showUninstallDialog = rememberSaveable { mutableStateOf(false) }
    val showDisclaimerDialog = rememberSaveable { mutableStateOf(false) }
    val showDeveloperInfo = rememberSaveable { mutableStateOf(false) }
    val showProfileEditor = remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var pendingSearchTarget by remember { mutableStateOf<SettingsSearchTarget?>(null) }
    val uriHandler = LocalUriHandler.current
    val navigator = LocalNavigator.current
    val windowInfo = LocalWindowInfo.current

    val onSearchTarget: (SettingsSearchTarget) -> Unit = { target ->
        when (target) {
            is SettingsSearchTarget.Category -> actions.onOpenCategory(target.key)
            is SettingsSearchTarget.Page -> navigator.push(target.route)
            is SettingsSearchTarget.Hub -> when (target.action) {
                SettingsHubAction.BUG_FEEDBACK -> uriHandler.openUri(BUG_FEEDBACK_URL)
                SettingsHubAction.DISCLAIMER -> showDisclaimerDialog.value = true
                SettingsHubAction.SEND_LOG -> Unit
                SettingsHubAction.UNINSTALL -> showUninstallDialog.value = true
            }
        }
    }

    LaunchedEffect(pendingSearchTarget, windowInfo) {
        val target = pendingSearchTarget ?: return@LaunchedEffect
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        pendingSearchTarget = null
        onSearchTarget(target)
    }

    UninstallDialog(
        show = showUninstallDialog.value,
        onDismissRequest = { showUninstallDialog.value = false }
    )

    ProfileEditSheet(
        visible = showProfileEditor,
        onDismiss = { showProfileEditor.value = false },
    )

    ManagerPageScaffold(
        title = stringResource(R.string.settings),
        actions = {
            ManagerTopBarButton(onClick = { searchOpen = true }) {
                Icon(CouiIcons.Outlined.Search, contentDescription = stringResource(R.string.settings_search_hint))
            }
            ManagerTopBarButton(onClick = { showDeveloperInfo.value = true }) {
                Icon(CouiIconMapping.infoOutlined, contentDescription = stringResource(R.string.about))
            }
        },
        snackbarHost = {
            SnackBarHost(
                hostState = snackBarHost,
                modifier = Modifier.padding(bottom = bottomInnerPadding)
            )
        },
    ) { contentModifier ->
        Column(modifier = contentModifier) {
            ProfileHeader(
                nickname = ProfileConfig.nickname.ifBlank { ProfileConfig.DEFAULT_NICKNAME },
                signature = ProfileConfig.signature,
                deviceName = remember { resolveDeviceName() },
                avatarUri = ProfileConfig.avatarUri,
                avatarOpacity = ProfileConfig.avatarOpacity,
                onAvatarClick = { showProfileEditor.value = true },
            )

            val entries = SettingsCategory.entries.map { category ->
                SettingsCategoryEntry(category) { actions.onOpenCategory(category.key) }
            }
            SettingsCategoryGridCoui(
                entries = entries,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 13.dp),
            )

            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                couiDividerStartIndent = settingsDividerStartIndent,
                content = listOf(
                    {
                        SegmentedListItem(
                            onClick = actions.onOpenGallery,
                            headlineContent = { Text(stringResource(id = R.string.settings_wallpaper_gallery)) },
                            leadingContent = { Icon(CouiIconMapping.photo, null) },
                            trailingContent = { ManagerNextIcon() },
                        )
                    },
                    {
                        SegmentedListItem(
                            onClick = { uriHandler.openUri(BUG_FEEDBACK_URL) },
                            headlineContent = { Text(stringResource(id = R.string.settings_bug_feedback)) },
                            leadingContent = { Icon(Icons.Filled.BugReport, null) },
                            trailingContent = { ManagerNextIcon() },
                        )
                    },
                    {
                        SegmentedListItem(
                            onClick = { showDisclaimerDialog.value = true },
                            headlineContent = { Text(stringResource(id = R.string.settings_disclaimer)) },
                            leadingContent = { Icon(CouiIconMapping.shieldCheck, null) },
                            trailingContent = { ManagerNextIcon() },
                        )
                    },
                    {
                        SendLogListItem(snackBarHost)
                    },
                    {
                        SegmentedListItem(
                            onClick = actions.onOpenAbout,
                            headlineContent = { Text(stringResource(id = R.string.about)) },
                            leadingContent = { Icon(CouiIconMapping.infoOutlined, null) },
                            trailingContent = { ManagerNextIcon() },
                        )
                    }
                )
            )

            if (uiState.isLkmMode) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf(
                        {
                            val uninstall = stringResource(id = R.string.settings_uninstall)
                            SegmentedListItem(
                                onClick = { showUninstallDialog.value = true },
                                enabled = !uiState.isLateLoadMode,
                                headlineContent = { Text(uninstall) },
                                leadingContent = { Icon(CouiIconMapping.delete, null) }
                            )
                        }
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Spacer(modifier = Modifier.height(bottomInnerPadding))
        }
    }

    if (searchOpen) {
        SettingsSearchDialog(
            uiState = uiState,
            onDismiss = { searchOpen = false },
            onTarget = { target ->
                searchOpen = false
                pendingSearchTarget = target
            },
        )
    }

    if (showDisclaimerDialog.value) {
        SettingsDisclaimerDialog(showDisclaimerDialog)
    }

    SettingsDeveloperInfo(showDeveloperInfo)
}

private val settingsDividerStartIndent: Dp =
    CouiPageDefaults.rowPadding + CouiPageDefaults.iconSize + CouiPageDefaults.iconSpacing

private const val GRID_COLUMNS = 4

@Composable
private fun SettingsCategoryGridCoui(
    entries: List<SettingsCategoryEntry>,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    CouiCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            entries.chunked(GRID_COLUMNS).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEach { entry ->
                        CategoryCell(entry, colors, Modifier.weight(1f))
                    }
                    repeat(GRID_COLUMNS - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCell(
    entry: SettingsCategoryEntry,
    colors: com.itos.coui.layout.CouiPageColors,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .couiButtonFeedback(
                interactionSource = interactionSource,
                enabled = true,
                list = true,
            )
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                entry.onClick()
            }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = entry.category.icon,
            contentDescription = null,
            tint = colors.title,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(entry.category.titleRes),
            style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            color = colors.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
