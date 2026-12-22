package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itos.coui.icons.CouiIcons
import me.weishu.kernelsu.ui.util.useFullFeaturedLayout
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.SurfaceOptionsDialog
import me.weishu.kernelsu.ui.component.material.LocalWallpaperSupportingColor
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.wallpaper.WallpaperSurfaceRole
import me.weishu.kernelsu.wallpaper.surface.SurfaceBounds
import me.weishu.kernelsu.wallpaper.surface.SurfaceConfig
import me.weishu.kernelsu.wallpaper.surface.SurfaceRegistry
import me.weishu.kernelsu.wallpaper.surface.SurfaceStore

/**
 * DashboardUI: one wide hero banner over the counters and the system facts.
 *
 * The facts card is the one every layout ends with; here it always sits under the horizontal pair
 * of counters, so the board reads the same on a phone and on a tablet.
 */
@Composable
internal fun DashboardHomeContent(
    state: HomeUiState,
    actions: HomeActions,
    superuserCount: Int,
    moduleEnabledCount: Int,
) {
    val fullFeatured = useFullFeaturedLayout()
    Column(verticalArrangement = Arrangement.spacedBy(TileSpacing)) {
        DashboardHeroCard(
            state = state,
            actions = actions,
            surface = previewSurface(SurfaceRegistry.DASHBOARD_HERO, SurfaceStore.config(SurfaceRegistry.DASHBOARD_HERO)),
        )
        if (fullFeatured && state.ksuVersion != null) {
            CountCardPair(
                superuserCount = superuserCount,
                moduleEnabledCount = moduleEnabledCount,
                onOpenSuperUser = actions.onOpenSuperUser,
                onOpenModule = actions.onOpenModule,
                layout = CountCardLayout.Horizontal,
                emphasis = CountCardEmphasis.Value,
            )
        }
        InfoCard(
            systemInfo = state.systemInfo,
            kernelHook = state.kernelHook.takeIf { state.ksuVersion != null },
            susfs = state.susfs,
            zygiskProvider = state.zygiskProvider,
            mount = state.mount,
            onSusfs = actions.onSusfs,
        )
    }
}

/**
 * The Dashboard banner: the state icon and title over the three facts the hero was built to carry
 * (the working version, the kernel and SELinux).
 *
 * It is a plain card, exactly like the ones under it: the state is read from the icon and the
 * wording, so the surface never has to switch to an accent role.
 */
@Composable
private fun DashboardHeroCard(
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    surface: SurfaceConfig,
) {
    val ksuActive = state.ksuVersion != null
    val notInstalled = !ksuActive && state.kernelVersion.isGKI()
    val hookFailed = state.kernelHook.failed

    val statusIcon = if (isCouiHomeSkin()) {
        when {
            ksuActive && hookFailed -> CouiIcons.Filled.ShieldFlash
            ksuActive -> CouiIcons.Filled.ShieldCheck
            else -> CouiIcons.Outlined.Info
        }
    } else when {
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
    val jailbreak = notInstalled && state.isSELinuxPermissive
    val backgroundUri = surface.imageUri.takeIf { surface.hasImage }
    val photo = rememberSurfacePhoto(backgroundUri)
    // Once the bitmap is decoded, drop to the photo palette; before that keep the opaque card.
    val overImage = backgroundUri != null && photo.ready
    val photoContentColor = if (overImage) photo.contentColor(surface, isInDarkTheme()) else null
    val subColor = photoContentColor?.copy(alpha = 0.8f)
        ?: LocalWallpaperSupportingColor.current
        ?: MaterialTheme.colorScheme.onSurfaceVariant
    var showOptions by remember { mutableStateOf(false) }

    HomeCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = if (overImage) Color.Transparent else homeNeutralCardColor(),
        contentColor = photoContentColor ?: MaterialTheme.colorScheme.onSurface,
        wallpaperRole = if (overImage) null else WallpaperSurfaceRole.Group,
        onClick = {
            if (!state.isLateLoadMode) {
                actions.onInstallClick()
            }
        },
        onLongClick = { showOptions = true },
    ) {
        Box(
            modifier = Modifier.onSizeChanged {
                SurfaceBounds.report(SurfaceRegistry.DASHBOARD_HERO, it.width, it.height)
            },
        ) {
            if (backgroundUri != null) {
                SurfaceBackgroundImage(
                    photo = photo,
                    surface = surface,
                    modifier = Modifier.matchParentSize(),
                )
            }
            CompositionLocalProvider(LocalHomeTileCardContentColor provides photoContentColor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (isCouiHomeSkin()) 20.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isCouiHomeSkin()) 16.dp else 20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = statusTitle,
                            modifier = Modifier.size(if (isCouiHomeSkin()) 28.dp else 36.dp),
                            tint = if (overImage) Color.White else MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = statusTitle, style = FolkType.Title)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = statusSummary,
                                style = FolkType.Summary,
                                color = subColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (jailbreak) {
                            Spacer(Modifier.width(16.dp))
                            StatusJailbreakButton(onClick = actions.onJailbreakClick)
                        }
                    }
                    val stateTexts = statusStateTexts(state)
                    if (stateTexts.isNotEmpty()) {
                        Text(
                            text = stateTexts.joinToString(" · ") { (label, value) -> "${label}: $value" },
                            style = FolkType.Caption,
                            color = subColor,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        HeroFact(
                            label = stringResource(R.string.module_version),
                            value = if (ksuActive) "${state.ksuVersion}-${state.kernelUAPIVersion}" else "—",
                            modifier = Modifier.weight(1f),
                        )
                        HeroFact(
                            label = stringResource(R.string.home_kernel),
                            value = state.systemInfo.kernelVersion,
                            modifier = Modifier.weight(1f),
                        )
                        HeroFact(
                            label = stringResource(R.string.home_selinux_status),
                            value = selinuxDisplayName(state.systemInfo.selinuxStatus),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (showOptions) {
        SurfaceOptionsDialog(
            surfaceId = SurfaceRegistry.DASHBOARD_HERO,
            onDismiss = { showOptions = false },
        )
    }
}

/** One label over its value, the column unit of the hero banner. */
@Composable
private fun HeroFact(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = FolkType.Caption,
            color = LocalHomeTileCardContentColor.current?.copy(alpha = 0.8f)
                ?: LocalWallpaperSupportingColor.current
                ?: MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = FolkType.Summary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
