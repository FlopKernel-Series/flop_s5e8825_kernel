package me.weishu.kernelsu.ui.component.bottombar.coui

import android.os.Build
import android.util.Log
import android.view.HapticFeedbackConstants
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiFloatingSurface
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.SpotlightPreset
import com.itos.coui.effect.couiFloatingSurface
import com.itos.coui.effect.couiNavigationFeedback
import com.itos.coui.effect.rememberCouiSpotlight
import com.itos.coui.motion.couiPressMotion
import com.itos.coui.motion.couiTouchMotion
import com.itos.coui.motion.rememberCouiPressMotion
import com.itos.coui.motion.rememberCouiTouchMotion
import com.itos.coui.navigation.CouiNavigationBarDefaults
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.ui.LocalMainPagerState
import me.weishu.kernelsu.ui.component.MorphDigits
import me.weishu.kernelsu.ui.component.bottombar.BadgeTone
import me.weishu.kernelsu.ui.component.bottombar.BottomBarDestination
import me.weishu.kernelsu.ui.component.bottombar.NavBadge
import me.weishu.kernelsu.ui.component.bottombar.NavBarIcon
import me.weishu.kernelsu.ui.component.bottombar.NavModeConfig
import me.weishu.kernelsu.ui.component.bottombar.NavigationBadgeState
import me.weishu.kernelsu.ui.component.bottombar.badgeFor
import me.weishu.kernelsu.ui.util.useFullFeaturedLayout
import me.weishu.kernelsu.wallpaper.LocalFolkWallpaperTokens

val CouiFloatingBarReservedHeight: Dp = 96.dp

private val BarHeight = 52.dp
private val ItemHeight = 52.dp
private val ItemSpacing = 8.dp
private val BarHorizontalPadding = 8.dp
private val BarHorizontalMargin = 16.dp

@Composable
internal fun CouiFloatingBar(
    navigationBadge: NavigationBadgeState,
    onUserInteraction: () -> Unit,
    backdrop: CouiBackdrop?,
    modifier: Modifier = Modifier,
) {
    if (!useFullFeaturedLayout()) return
    val mainPagerState = LocalMainPagerState.current
    val destinations = mainPagerState.destinations
    if (destinations.isEmpty()) return
    val wallpaper = LocalFolkWallpaperTokens.current?.group?.let {
        it.copy(alpha = 0.16f + 0.82f * it.alpha)
    }

    val renderer = remember {
        if (Build.VERSION.SDK_INT >= 34) {
            runCatching { CouiFloatingRenderer.standalone() }
                .onFailure { Log.w("CouiFloatingBar", "Unable to initialize the navigation renderer", it) }
                .getOrNull()
        } else {
            null
        }
    }
    val onSelect: (BottomBarDestination) -> Unit = { destination ->
        if (destination != mainPagerState.selectedDestination) {
            onUserInteraction()
            mainPagerState.animateToDestination(destination)
            me.weishu.kernelsu.media.MediaFeedback.navigation()
        }
    }

    if (Build.VERSION.SDK_INT >= 34 && backdrop != null && renderer != null) {
        CouiFloatingCapsule(
            destinations = destinations,
            selectedIndex = mainPagerState.selectedPage,
            navigationBadge = navigationBadge,
            onSelect = onSelect,
            backdrop = backdrop,
            renderer = renderer,
            wallpaperOpacity = wallpaper?.alpha,
            modifier = modifier,
        )
    } else {
        CouiStaticCapsule(
            destinations = destinations,
            selectedIndex = mainPagerState.selectedPage,
            navigationBadge = navigationBadge,
            onSelect = onSelect,
            modifier = modifier,
            wallpaperFill = wallpaper?.fill,
            floating = true,
        )
    }
}

@Composable
internal fun CouiFixedBar(
    navigationBadge: NavigationBadgeState,
    modifier: Modifier = Modifier,
) {
    if (!useFullFeaturedLayout()) return
    val mainPagerState = LocalMainPagerState.current
    val destinations = mainPagerState.destinations
    if (destinations.isEmpty()) return
    CouiStaticCapsule(
        destinations = destinations,
        selectedIndex = mainPagerState.selectedPage,
        navigationBadge = navigationBadge,
        onSelect = { destination ->
            if (destination != mainPagerState.selectedDestination) {
                mainPagerState.animateToDestination(destination)
                me.weishu.kernelsu.media.MediaFeedback.navigation()
            }
        },
        modifier = modifier,
    )
}

@RequiresApi(34)
@Composable
private fun CouiFloatingCapsule(
    destinations: List<BottomBarDestination>,
    selectedIndex: Int,
    navigationBadge: NavigationBadgeState,
    onSelect: (BottomBarDestination) -> Unit,
    backdrop: CouiBackdrop,
    renderer: CouiFloatingRenderer,
    wallpaperOpacity: Float?,
    modifier: Modifier = Modifier,
) {
    val dark = CouiTheme.isDark
    val density = LocalDensity.current
    val style = CouiNavigationBarDefaults.transparentActionStyle(dark)
    val base = style.material
    val opacity = wallpaperOpacity ?: 1f
    val material = base.copy(
        index = 1,
        extension = with(density) { 4.dp.roundToPx() },
        firstColor = base.firstColor.copy(alpha = base.firstColor.alpha * opacity),
        secondColor = base.secondColor.copy(alpha = base.secondColor.alpha * opacity),
    )
    val contour = LocalCouiContourGlowEnabled.current
    val shadow = style.shadow.copy(
        color = if (contour) Color(0x2D000000) else style.shadow.color,
        layout = Rect(0f, 0f, 0f, with(density) { 4.9.dp.toPx() }),
        sdf = with(density) { 10.4.dp.toPx() },
        smoothCorner = true,
    )
    val layer = rememberGraphicsLayer()
    val motion = rememberCouiTouchMotion(expanded = true)
    val press = rememberCouiPressMotion()
    val (spotlightInput, drawSpotlight) = rememberCouiSpotlight(
        interactive = true,
        preset = SpotlightPreset.OpaqueSmall2,
        dark = dark,
        color = material.lightColor,
    )
    var bounds by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.tappableElement.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            )
            .padding(
                start = BarHorizontalMargin,
                end = BarHorizontalMargin,
                top = 16.dp,
                bottom = if (WindowInsets.tappableElement.getBottom(density) > 0) 16.dp else 24.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val width = (
            ItemHeight * destinations.size +
                ItemSpacing * (destinations.size - 1) +
                BarHorizontalPadding * 2
            ).coerceAtMost(maxWidth)
        Box(
            modifier = Modifier
                .width(width)
                .height(BarHeight)
                .onSizeChanged { bounds = it }
                .couiFloatingSurface(
                    backdrop = backdrop,
                    renderer = renderer,
                    material = material,
                    shadow = shadow,
                    shape = CouiCapsuleShape,
                    contentLayer = layer,
                    contourGlowEnabled = contour,
                    foregroundComposition = false,
                    beforeContent = null,
                ) {
                    CouiFloatingSurface(
                        bounds = Rect(
                            offset = Offset(motion.translationX.value, motion.translationY.value),
                            size = bounds.toSize(),
                        ),
                        scaleX = motion.scaleX.value + press.scale.value - 1f,
                        scaleY = motion.scaleY.value + press.scale.value - 1f,
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = motion.translationX.value
                        translationY = motion.translationY.value
                        scaleX = motion.scaleX.value + press.scale.value - 1f
                        scaleY = motion.scaleY.value + press.scale.value - 1f
                    }
                    .couiTouchMotion(motion, expanded = true)
                    .couiPressMotion(press)
                    .then(spotlightInput)
                    .drawWithContent { layer.record { this@drawWithContent.drawContent() } }
                    .clip(CouiCapsuleShape)
                    .drawBehind { drawSpotlight?.invoke(this) },
            ) {
                CouiNavRow(
                    destinations = destinations,
                    selectedIndex = selectedIndex,
                    navigationBadge = navigationBadge,
                    onSelect = onSelect,
                )
            }
        }
    }
}

@Composable
private fun CouiStaticCapsule(
    destinations: List<BottomBarDestination>,
    selectedIndex: Int,
    navigationBadge: NavigationBadgeState,
    onSelect: (BottomBarDestination) -> Unit,
    modifier: Modifier = Modifier,
    wallpaperFill: Color? = null,
    floating: Boolean = false,
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.tappableElement.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            )
            .padding(
                start = BarHorizontalMargin,
                end = BarHorizontalMargin,
                top = 16.dp,
                bottom = if (WindowInsets.tappableElement.getBottom(density) > 0) 16.dp else 24.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val width = (
            ItemHeight * destinations.size +
                ItemSpacing * (destinations.size - 1) +
                BarHorizontalPadding * 2
            ).coerceAtMost(maxWidth)
        Surface(
            modifier = Modifier
                .width(width)
                .height(BarHeight),
            shape = CouiCapsuleShape,
            color = wallpaperFill ?: CouiTheme.colorScheme.card,
            shadowElevation = if (floating) 8.dp else 0.dp,
        ) {
            CouiNavRow(
                destinations = destinations,
                selectedIndex = selectedIndex,
                navigationBadge = navigationBadge,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun CouiNavRow(
    destinations: List<BottomBarDestination>,
    selectedIndex: Int,
    navigationBadge: NavigationBadgeState,
    onSelect: (BottomBarDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = CouiTheme.isDark
    val selectedColor = (if (dark) Color.White else Color.Black).copy(alpha = 230f / 255f)
    val unselectedColor = (if (dark) Color.White else Color.Black).copy(alpha = 184f / 255f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val view = LocalView.current
    val revision by NavModeConfig.revision.collectAsStateWithLifecycle()
    val hideLabels = remember(revision) { NavModeConfig.hideLabels }
    var preview by remember { mutableIntStateOf(-1) }
    val latestSelected by rememberUpdatedState(selectedIndex)
    val latestSelect by rememberUpdatedState(onSelect)
    var rowCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(BarHeight)
            .selectableGroup()
            .onGloballyPositioned { rowCoordinates = it }
            .pointerInput(destinations.size, rtl, view) {
                fun indexAt(x: Float): Int {
                    val width = rowCoordinates?.size?.width?.toFloat()?.takeIf { it > 0f } ?: size.width.toFloat()
                    val index = (x * destinations.size / width).toInt().coerceIn(destinations.indices)
                    return if (rtl) destinations.lastIndex - index else index
                }
                var downIndex = -1
                var leftDownItem = false
                fun updatePreview(index: Int) {
                    if (index != downIndex) leftDownItem = true
                    if (index == preview) return
                    preview = index
                    if (leftDownItem) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val index = indexAt(offset.x)
                        downIndex = index
                        leftDownItem = false
                        preview = index
                    },
                    onDragEnd = {
                        val target = preview
                        preview = -1
                        downIndex = -1
                        leftDownItem = false
                        if (target in destinations.indices && target != latestSelected) {
                            latestSelect(destinations[target])
                        }
                    },
                    onDragCancel = {
                        preview = -1
                        downIndex = -1
                        leftDownItem = false
                    },
                    onHorizontalDrag = { change, _ -> updatePreview(indexAt(change.position.x)) },
                )
            }
            .padding(horizontal = BarHorizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(ItemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        destinations.forEachIndexed { index, destination ->
            val selected = index == selectedIndex
            val active = index == (if (preview >= 0) preview else selectedIndex)
            val tint = if (active) selectedColor else unselectedColor
            val label = stringResource(destination.label)
            val interactionSource = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(ItemHeight)
                    .selectable(
                        selected = selected,
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(destination) },
                    )
                    .then(if (hideLabels) Modifier.semantics { contentDescription = label } else Modifier)
                    .couiNavigationFeedback(dark, interactionSource)
                    .padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(24.dp)) {
                    NavBarIcon(destination, active, tint = tint)
                    badgeFor(destination, navigationBadge)?.let { badge ->
                        CouiNavBadge(
                            badge = badge,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 8.dp, y = (-4).dp),
                        )
                    }
                }
                if (!hideLabels) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = tint,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CouiNavBadge(badge: NavBadge, modifier: Modifier = Modifier) {
    val containerColor = when (badge.tone) {
        BadgeTone.Alert -> MaterialTheme.colorScheme.error
        BadgeTone.Accent -> CouiTheme.colorScheme.accent
    }
    val contentColor = when (badge.tone) {
        BadgeTone.Alert -> MaterialTheme.colorScheme.onError
        BadgeTone.Accent -> CouiTheme.colorScheme.onAccent
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        MorphDigits(
            value = badge.count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 10.sp),
            color = contentColor,
        )
    }
}
