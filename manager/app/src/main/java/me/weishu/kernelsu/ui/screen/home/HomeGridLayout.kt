package me.weishu.kernelsu.ui.screen.home

import android.animation.ValueAnimator
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline as CouiHelpOutline
import androidx.compose.material.icons.outlined.Block as CouiBlock
import androidx.compose.material.icons.outlined.CheckCircle as CouiCheckCircle
import androidx.compose.material.icons.outlined.Warning as CouiWarning
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.ui.util.useFullFeaturedLayout
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.SurfaceOptionsDialog
import me.weishu.kernelsu.ui.component.material.LocalWallpaperSupportingColor
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.ui.theme.FolkShape
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.ui.util.contrastRatio
import me.weishu.kernelsu.wallpaper.AnimatedFileImage
import me.weishu.kernelsu.wallpaper.WallpaperConfig
import me.weishu.kernelsu.wallpaper.WallpaperManager
import me.weishu.kernelsu.wallpaper.isAnimatedImageFile
import me.weishu.kernelsu.wallpaper.surface.SurfaceBounds
import me.weishu.kernelsu.wallpaper.surface.SurfaceConfig
import me.weishu.kernelsu.wallpaper.surface.SurfaceRegistry
import me.weishu.kernelsu.wallpaper.surface.SurfaceFlag

/** The gap between the tiles of the two-column grid. */
private val GridTileSpacing = 12.dp

/**
 * The two-column grid: a hero status card on the left with the two count cards stacked on the
 * right. Unavailable counts keep their place so changes in capability do not rearrange the grid.
 */
@Composable
internal fun GridHomeContent(
    state: HomeUiState,
    actions: HomeActions,
    superuserCount: Int,
    moduleEnabledCount: Int,
) {
    val countsAvailable = useFullFeaturedLayout() && state.isRootAvailable
    if (isCouiHomeSkin() && !isWideLayout(withOrientation = true)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val squareHeight = ((maxWidth - GridTileSpacing) / 2).coerceAtLeast(0.dp)
            GridHomeTiles(
                state, actions, superuserCount, moduleEnabledCount, countsAvailable,
                modifier = Modifier.heightIn(min = squareHeight),
            )
        }
    } else {
        GridHomeTiles(state, actions, superuserCount, moduleEnabledCount, countsAvailable)
    }
}

@Composable
private fun GridHomeTiles(
    state: HomeUiState,
    actions: HomeActions,
    superuserCount: Int,
    moduleEnabledCount: Int,
    countsAvailable: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(GridTileSpacing)
    ) {
        GridStatusCard(
            state = state,
            actions = actions,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        CountCardPair(
            superuserCount = superuserCount,
            moduleEnabledCount = moduleEnabledCount,
            onOpenSuperUser = actions.onOpenSuperUser,
            onOpenModule = actions.onOpenModule,
            layout = CountCardLayout.Vertical,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            pairSpacing = GridTileSpacing,
            // Keep enough room for the label and value in each tile.
            contentPadding = PaddingValues(18.dp),
            emphasis = CountCardEmphasis.Value,
            available = countsAvailable,
        )
    }
}

/**
 * The grid hero card. The status icon sits in the top corner while the state title and its mode
 * tag sit against the bottom edge, so the card reads as a tile rather than a list row.
 */
@Composable
private fun GridStatusCard(
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val ksuActive = state.ksuVersion != null
    val notInstalled = !ksuActive && state.kernelVersion.isGKI()
    val hookFailed = state.kernelHook.failed

    val workCardSurface = previewSurface(SurfaceRegistry.GRID_WORK_CARD, WallpaperConfig.workCardSurface)
    val workCardPhoto = rememberSurfacePhoto(workCardSurface.imageUri.takeIf { workCardSurface.hasImage })
    val workCardStyle = HomeWorkCardControl.style(
        layout = HomeWorkCardLayout.Grid,
        working = ksuActive && !hookFailed,
        surface = workCardSurface,
        photo = workCardPhoto,
        unavailable = !ksuActive,
    )
    val containerColor = workCardStyle.containerColor
    val contentColor = workCardStyle.contentColor ?: contentColorFor(containerColor)
    val backgroundUri = workCardStyle.workCardBackgroundUri

    val interactionSource = remember { MutableInteractionSource() }
    val reduceMotion = !ValueAnimator.areAnimatorsEnabled()
    val pressed by interactionSource.collectIsPressedAsState()
    var longPressActive by remember { mutableStateOf(false) }
    var petCount by remember { mutableStateOf(0) }
    val petBounce = remember { Animatable(0f) }
    val heldDeformation by animateFloatAsState(
        targetValue = if (backgroundUri != null && !reduceMotion) {
            if (longPressActive) 0.16f else if (pressed) 0.045f else 0f
        } else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f),
        label = "workCardHeldDeformation",
    )

    LaunchedEffect(petCount, reduceMotion, backgroundUri) {
        if (petCount > 0 && !reduceMotion && backgroundUri != null) {
            petBounce.snapTo(0.14f)
            petBounce.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = 180f))
        } else {
            petBounce.snapTo(0f)
        }
    }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release || interaction is PressInteraction.Cancel) {
                longPressActive = false
            }
        }
    }

    val statusIcon = when {
        ksuActive && hookFailed -> Icons.Rounded.Warning
        ksuActive -> Icons.Rounded.CheckCircle
        notInstalled -> Icons.Rounded.Warning
        else -> Icons.Rounded.Block
    }
    val couiStatusIcon = when {
        ksuActive && hookFailed -> Icons.Outlined.CouiWarning
        ksuActive -> Icons.Outlined.CouiCheckCircle
        notInstalled -> Icons.AutoMirrored.Outlined.CouiHelpOutline
        else -> Icons.Outlined.CouiBlock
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
    val workingMode = workingModeLabel(state)
    val badgeOverride = rememberHomeThemeSettings().badgeOverride

    var showWorkCardOptions by remember { mutableStateOf(false) }

    HomeCard(
        modifier = modifier,
        containerColor = containerColor,
        contentColor = contentColor,
        wallpaperRole = workCardStyle.wallpaperRole,
        interactionSource = interactionSource,
        onClick = {
            if (notInstalled && !state.isLateLoadMode) {
                actions.onInstallClick()
            } else if (backgroundUri != null) {
                petCount++
            }
        },
        onLongClick = {
            longPressActive = true
            showWorkCardOptions = true
        },
    ) {
        Box(
            modifier = Modifier
                // Size the image's actual parent, not only the outer Card's Column.
                .then(
                    if (isCouiHomeSkin() && !isWideLayout(withOrientation = true)) Modifier
                    else Modifier.heightIn(min = 160.dp)
                )
                .fillMaxSize()
                .onSizeChanged { SurfaceBounds.report(SurfaceRegistry.GRID_WORK_CARD, it.width, it.height) },
        ) {
            if (backgroundUri != null) {
                SurfaceBackgroundImage(
                    photo = workCardPhoto,
                    surface = workCardSurface,
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            val deformation = heldDeformation + petBounce.value
                            scaleX = 1f + deformation * 0.7f
                            scaleY = 1f - deformation
                        },
                )
            }
            if (isCouiHomeSkin()) {
                val titleColor = LocalContentColor.current
                val summaryColor = when {
                    backgroundUri != null -> titleColor.copy(alpha = 0.7f)
                    workCardStyle.wallpaperRole != null -> LocalWallpaperSupportingColor.current ?: titleColor
                    else -> titleColor.copy(alpha = 0.75f).compositeOver(containerColor).let {
                        if (contrastRatio(it.toArgb(), containerColor.toArgb()) >= 4.5) it else titleColor
                    }
                }
                val watermarkTint = when {
                    backgroundUri != null -> titleColor.copy(alpha = 0.5f)
                    ksuActive && hookFailed && workCardStyle.wallpaperRole != null ->
                        MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    ksuActive && !hookFailed && workCardStyle.wallpaperRole == null ->
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.8f).let {
                            if (contrastRatio(it.compositeOver(containerColor).toArgb(), containerColor.toArgb()) >= 2.0) it
                            else titleColor.copy(alpha = 0.24f)
                        }
                    else -> titleColor.copy(alpha = 0.24f)
                }
                if (!workCardSurface.hasFlag(SurfaceFlag.HideIcon)) {
                    Box(Modifier.matchParentSize(), contentAlignment = Alignment.BottomEnd) {
                        Icon(
                            imageVector = couiStatusIcon,
                            contentDescription = statusTitle,
                            tint = watermarkTint,
                            modifier = Modifier.offset(x = 38.dp, y = 45.dp).size(170.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                ) {
                    if (!workCardSurface.hasFlag(SurfaceFlag.HideText)) {
                        Text(
                            text = statusTitle,
                            style = FolkType.Title.copy(
                                fontSize = 20.sp,
                                lineHeight = 26.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = titleColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = statusSummary,
                            style = FolkType.Caption.copy(fontWeight = FontWeight.Medium),
                            color = summaryColor,
                        )
                    }
                    if (workingMode.isNotEmpty()) {
                        if (!workCardSurface.hasFlag(SurfaceFlag.HideMode)) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "<${badgeOverride ?: workingMode}>",
                                style = FolkType.Caption.copy(fontWeight = FontWeight.Medium),
                                color = summaryColor,
                            )
                        }
                    } else if (notInstalled && state.isSELinuxPermissive) {
                        Spacer(Modifier.height(10.dp))
                        StatusJailbreakButton(onClick = actions.onJailbreakClick)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!workCardSurface.hasFlag(SurfaceFlag.HideText)) {
                        Text(
                            text = statusTitle,
                            style = FolkType.Title
                        )
                    }
                    if (workingMode.isNotEmpty()) {
                        if (!workCardSurface.hasFlag(SurfaceFlag.HideMode)) {
                            HomeModeBadge(badgeOverride ?: workingMode)
                        }
                    } else if (notInstalled && state.isSELinuxPermissive) {
                        StatusJailbreakButton(onClick = actions.onJailbreakClick)
                    }
                }
                if (!workCardSurface.hasFlag(SurfaceFlag.HideIcon)) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = statusTitle,
                        tint = contentColor,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(48.dp)
                    )
                }
            }
            if (backgroundUri != null && reduceMotion && pressed) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(
                            width = if (longPressActive) 3.dp else 2.dp,
                            color = contentColor.copy(alpha = if (longPressActive) 1f else 0.8f),
                            shape = FolkShape.Corner20,
                        )
                )
            }
        }
    }

    if (showWorkCardOptions) {
        SurfaceOptionsDialog(
            surfaceId = SurfaceRegistry.GRID_WORK_CARD,
            onDismiss = { showWorkCardOptions = false },
        )
    }
}
