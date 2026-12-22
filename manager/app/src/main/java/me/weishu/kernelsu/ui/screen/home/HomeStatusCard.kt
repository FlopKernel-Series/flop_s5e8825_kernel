package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.material.FolkButton
import me.weishu.kernelsu.ui.component.material.LocalWallpaperSupportingColor
import me.weishu.kernelsu.ui.component.statustag.StatusTag
import me.weishu.kernelsu.ui.theme.FolkType

/**
 * The module states every layout reports, as `label to value` pairs: how the module is loaded and the
 * states that change how it behaves, in a fixed order. The board decides how to draw them. Empty when
 * the module is not loaded, since then it has nothing to report.
 */
@Composable
internal fun statusStateTexts(state: HomeUiState): List<Pair<String, String>> {
    if (state.ksuVersion == null) return emptyList()
    val badgeOverride = rememberHomeThemeSettings().badgeOverride
    return buildList {
        val workingMode = workingModeLabel(state)
        if (workingMode.isNotEmpty()) {
            add(stringResource(R.string.home_running_mode) to (badgeOverride ?: workingMode))
        }
        if (state.isSafeMode) {
            add(stringResource(R.string.safe_mode) to stringResource(R.string.home_state_on))
        }
        if (state.isLateLoadMode) {
            add(stringResource(R.string.jailbreak_mode) to stringResource(R.string.home_state_on))
        }
        if (state.showCustomLkmBadge) {
            add(stringResource(R.string.home_lkm_custom) to stringResource(R.string.home_state_on))
        }
    }
}

@Composable
internal fun kernelHookValue(state: KernelHookState): String {
    val backend = when (state.backend) {
        KernelHookBackend.TRACEPOINT -> stringResource(R.string.home_hook_type_tracepoint)
        KernelHookBackend.SUSFS_INLINE -> stringResource(R.string.home_hook_type_susfs_inline)
        KernelHookBackend.UNKNOWN,
        KernelHookBackend.INVALID -> stringResource(R.string.home_hook_type_unknown)
    }
    return if (state.failed) {
        stringResource(R.string.home_hook_type_failed, backend)
    } else {
        backend
    }
}

/** The install action for a kernel that has the module but never loaded it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StatusInstallButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.install),
) {
    if (isCouiHomeSkin()) {
        CouiButton(
            text = label,
            onClick = onClick,
            modifier = modifier,
            style = CouiButtonStyle.Primary,
        )
        return
    }
    FolkButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = ButtonDefaults.MediumContentPadding,
    ) {
        Text(label)
    }
}

/** The jailbreak action, offered while the module is installed but the kernel refuses to load it. */
@Composable
internal fun StatusJailbreakButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isCouiHomeSkin()) {
        CouiButton(
            text = stringResource(R.string.home_jailbreak),
            onClick = onClick,
            modifier = modifier,
            style = CouiButtonStyle.Secondary,
            colors = CouiButtonDefaults.secondaryColors()
                .copy(content = MaterialTheme.colorScheme.error),
        )
        return
    }
    FolkButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
    ) {
        Text(stringResource(R.string.home_jailbreak))
    }
}

@Composable
internal fun StatusCard(
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val ksuActive = state.ksuVersion != null
    val notInstalled = !ksuActive && state.kernelVersion.isGKI()
    val hookFailed = state.kernelHook.failed

    val workCardStyle = HomeWorkCardControl.style(
        layout = HomeWorkCardLayout.Circle,
        working = ksuActive && !hookFailed,
    )

    val statusIcon = when {
        ksuActive && hookFailed -> Icons.Rounded.Warning
        ksuActive -> Icons.Rounded.CheckCircle
        notInstalled -> Icons.Rounded.Warning
        else -> Icons.Rounded.Block
    }
    val statusTitle = when {
        ksuActive && hookFailed -> kernelHookValue(state.kernelHook)
        ksuActive -> stringResource(R.string.home_working)
        notInstalled -> stringResource(R.string.home_not_installed)
        else -> stringResource(R.string.home_unsupported)
    }
    val statusSummary = when {
        ksuActive -> stringResource(R.string.home_working_version, "${state.ksuVersion}-${state.kernelUAPIVersion}")
        notInstalled -> stringResource(R.string.home_click_to_install)
        else -> stringResource(R.string.home_unsupported_reason)
    }
    val themeSettings = rememberHomeThemeSettings()
    val badge = workingModeLabel(state).takeIf { it.isNotEmpty() && !themeSettings.listWorkingCardModeHidden }
        ?.let { themeSettings.badgeOverride ?: it }
    val statusTrailing: (@Composable () -> Unit)? = if (badge != null) {
        { HomeModeBadge(badge) }
    } else if (notInstalled && state.isSELinuxPermissive) {
        {
            StatusJailbreakButton(onClick = actions.onJailbreakClick)
        }
    } else null

    HomeCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = workCardStyle.containerColor,
        contentColor = workCardStyle.contentColor ?: contentColorFor(workCardStyle.containerColor),
        wallpaperRole = workCardStyle.wallpaperRole,
        onClick = {
            if (!state.isLateLoadMode) {
                actions.onInstallClick()
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isCouiHomeSkin()) 20.dp else 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                statusIcon,
                contentDescription = statusTitle,
                modifier = Modifier.size(if (isCouiHomeSkin()) 28.dp else 24.dp),
            )
            Spacer(Modifier.width(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = statusTitle,
                        style = FolkType.Title
                    )
                    if (ksuActive && state.isSafeMode) {
                        Spacer(Modifier.width(8.dp))
                        StatusTag(
                            label = stringResource(id = R.string.safe_mode),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            backgroundColor = MaterialTheme.colorScheme.errorContainer
                        )
                    }
                    if (ksuActive && state.isLateLoadMode) {
                        Spacer(Modifier.width(8.dp))
                        StatusTag(
                            label = stringResource(id = R.string.jailbreak_mode),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            backgroundColor = MaterialTheme.colorScheme.errorContainer
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = statusSummary,
                        modifier = Modifier.weight(1f, fill = false),
                        style = FolkType.Summary,
                        color = LocalWallpaperSupportingColor.current
                            ?: MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.showCustomLkmBadge) {
                        Spacer(Modifier.width(8.dp))
                        StatusTag(
                            label = stringResource(R.string.home_lkm_custom),
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                        )
                    }
                }
            }
            if (statusTrailing != null) {
                Spacer(Modifier.width(16.dp))
                statusTrailing()
            }
        }
    }
}
