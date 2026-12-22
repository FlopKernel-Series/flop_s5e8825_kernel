package me.weishu.kernelsu.ui.component.coui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.drawCouiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.search.CouiSearchBarState
import com.itos.coui.search.SearchBar as CouiSearchBar
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.search.rememberCouiSearchBarState
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.CouiCollapsingAppBarDefaults
import com.itos.coui.topappbar.CouiCollapsingAppBarState
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.TopAppBarSurface
import me.weishu.kernelsu.R
import me.weishu.kernelsu.wallpaper.LocalCouiWallpaperBackdrop
import me.weishu.kernelsu.wallpaper.LocalFolkWallpaperTokens
import kotlin.math.roundToInt

@Composable
fun SearchAppBar(
    title: String,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    onClearClick: () -> Unit,
    searchPlaceholder: String = stringResource(R.string.manager_search_hint),
    navigationIcon: @Composable (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    scrollBehavior: ManagerTopBarScrollBehavior? = null,
    compactCoui: Boolean = false,
    isContentScrolled: () -> Boolean = { false },
    defaultContent: @Composable BoxScope.(topPadding: Dp, bottomPadding: Dp, closeSearch: () -> Unit) -> Unit = { _, _, _ -> },
    searchContent: @Composable BoxScope.(topPadding: Dp, bottomPadding: Dp, closeSearch: () -> Unit) -> Unit = { _, _, _ -> },
) {
    val toolbarBackdrop = checkNotNull(LocalManagerCouiBodyBackdrop.current)
    val chromeFill = LocalFolkWallpaperTokens.current?.chrome?.fill
    val searchDensity = LocalDensity.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    // The resting field and the overlay live in different windows.
    var restingSearchBounds by remember { mutableStateOf<Rect?>(null) }
    var expandedSearchBounds by remember { mutableStateOf<Rect?>(null) }
    val overlayReady = expandedSearchBounds != null && restingSearchBounds != null
    val targetExpanded = expanded && overlayReady
    val searchState = rememberCouiSearchBarState(targetExpanded)
    val transition = updateTransition(targetExpanded, label = "searchOverlay")
    val progress by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 280, easing = FastOutSlowInEasing) },
        label = "searchPosition",
    ) { if (it) 1f else 0f }
    val showOverlay = expanded || transition.currentState || transition.isRunning || searchState.active
    val trackBounds = if (showOverlay) {
        Modifier.onGloballyPositioned { restingSearchBounds = it.searchBoundsOnScreen() }
    } else Modifier

    val closeSearch: () -> Unit = {
        if (expanded) {
            expanded = false
            onClearClick()
        }
    }
    val onExpandedChange: (Boolean) -> Unit = { open ->
        if (open) expanded = true else closeSearch()
    }
    val cancelText = stringResource(android.R.string.cancel)
    val clearText = stringResource(R.string.manager_search_clear)
    val horizontalInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val sharedState = scrollBehavior?.takeIf { it.sharedSearchSurface }?.coui?.state
    // Keep the fade inside the space before the first card at rest.
    val compactBlurExtension = CompactSearchListSpacing - 2.dp
    val searchField: @Composable () -> Unit = {
        val liftProgress by animateFloatAsState(if (isContentScrolled()) 1f else 0f, label = "searchLift")
        Box(
            Modifier.fillMaxWidth().windowInsetsPadding(horizontalInsets)
                .offset { IntOffset(0, -(4.dp * liftProgress).roundToPx()) }
                .padding(bottom = 4.dp),
        ) {
            ManagerSearchField(
                backdrop = toolbarBackdrop,
                modifier = trackBounds.graphicsLayer { alpha = if (showOverlay && overlayReady) 0f else 1f },
                state = rememberCouiSearchBarState(expanded = false),
                query = "",
                onQueryChange = {},
                onExpandedChange = onExpandedChange,
                placeholder = searchPlaceholder,
                cancelText = cancelText,
                clearDescription = clearText,
                shadowProgress = liftProgress,
            )
        }
    }
    if (compactCoui) {
        ManagerCouiCompactHeader(
            backdrop = toolbarBackdrop,
            title = { ManagerCompactTitle(title) },
            navigationIcon = { navigationIcon?.invoke() },
            actions = { actions() },
            belowTitle = searchField,
        )
    } else if (sharedState != null) {
        val density = LocalDensity.current
        val expandedHeight = CouiTopAppBarDefaults.expandedHeight
        val collapsedHeight = CouiTopAppBarDefaults.collapsedHeight
        TopAppBarSurface(
            modifier = Modifier.fillMaxWidth(),
            backdrop = toolbarBackdrop,
            referenceBlurRadius = with(density) { 30f.toDp() },
            bottomExtension = compactBlurExtension,
            gradientSpeed = 3f,
            gradientColor = chromeFill ?: Color.Unspecified,
            topExtension = {
                with(density) {
                    ((expandedHeight.roundToPx() - collapsedHeight.roundToPx()) * sharedState.collapsedFraction).toDp()
                }
            },
        ) {
            Column {
                CouiSearchHeaderTitle(sharedState, title, navigationIcon, actions)
                searchField()
            }
        }
    }

    if (showOverlay) {
        Dialog(
            onDismissRequest = closeSearch,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            val window = (LocalView.current.parent as DialogWindowProvider).window
            DisposableEffect(window) {
                window.setDimAmount(0f)
                window.setWindowAnimations(0)
                onDispose {
                    restingSearchBounds = null
                    expandedSearchBounds = null
                }
            }
            val background = CouiTheme.colorScheme.background
            // The moving capsule still needs the page behind the translucent overlay.
            val wallpaper = LocalCouiWallpaperBackdrop.current
            val backdrop = rememberCouiBackdrop(parent = if (chromeFill == null) toolbarBackdrop else null)
            val density = LocalDensity.current
            ProvideCouiMenuBackdrop { windowSource ->
                Scaffold(
                    Modifier.fillMaxSize().then(windowSource)
                        .windowInsetsPadding(horizontalInsets)
                        .imePadding(),
                    topBar = {
                        TopAppBarSurface(
                            modifier = Modifier.fillMaxWidth(),
                            backdrop = backdrop,
                            bottomExtension = compactBlurExtension,
                            backgroundAlpha = progress,
                            gradientColor = chromeFill ?: background,
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                                    .padding(top = 8.dp, bottom = 1.dp),
                            ) {
                                Box(Modifier.fillMaxWidth().onGloballyPositioned {
                                    expandedSearchBounds = it.searchBoundsOnScreen()
                                }) {
                                    val resting = restingSearchBounds
                                    val destination = expandedSearchBounds
                                    val travel = if (resting != null && destination != null) {
                                        val remaining = 1f - progress
                                        with(density) {
                                            Modifier.absolutePadding(
                                                left = ((resting.left - destination.left).coerceAtLeast(0f) * remaining).toDp(),
                                                top = ((resting.top - destination.top).coerceAtLeast(0f) * remaining).toDp(),
                                                right = ((destination.right - resting.right).coerceAtLeast(0f) * remaining).toDp(),
                                            )
                                        }
                                    } else Modifier
                                    Box(travel.fillMaxWidth()) {
                                        CompositionLocalProvider(LocalDensity provides searchDensity) {
                                            ManagerSearchField(
                                                backdrop = backdrop,
                                                modifier = Modifier.graphicsLayer { alpha = if (overlayReady) 1f else 0f },
                                                state = searchState,
                                                query = searchText,
                                                onQueryChange = {
                                                    if (it.isEmpty()) onClearClick() else onSearchTextChange(it)
                                                },
                                                onExpandedChange = onExpandedChange,
                                                placeholder = searchPlaceholder,
                                                cancelText = cancelText,
                                                clearDescription = clearText,
                                                progress = progress,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { padding ->
                    Box(
                        Modifier.fillMaxSize().couiBackdrop(backdrop)
                            .then(if (chromeFill == null) Modifier.background(background.copy(alpha = progress)) else Modifier)
                            .consumeWindowInsets(padding)
                    ) {
                        if (chromeFill != null) {
                            SearchWallpaperCanvas(Modifier.matchParentSize(), wallpaper) { progress }
                        }
                        val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        val topPadding = padding.calculateTopPadding() + CompactSearchListSpacing
                        if (targetExpanded) {
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = searchState.resultsAlpha }) {
                                if (searchText.isNotEmpty()) searchContent(topPadding, bottomPadding, closeSearch)
                                else defaultContent(topPadding, bottomPadding, closeSearch)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SearchWallpaperCanvas(
    modifier: Modifier,
    wallpaper: CouiBackdrop? = LocalCouiWallpaperBackdrop.current,
    alpha: () -> Float = { 1f },
) {
    val fill = LocalFolkWallpaperTokens.current?.group?.tint ?: CouiTheme.colorScheme.background
    Box(
        modifier.graphicsLayer { this.alpha = alpha() }
            .background(fill)
            .then(
                if (wallpaper == null) Modifier else Modifier.drawCouiBackdrop(
                    backdrop = wallpaper,
                    shape = { RectangleShape },
                    effects = {},
                )
            )
    )
}

@Composable
private fun ManagerSearchField(
    modifier: Modifier,
    backdrop: CouiBackdrop,
    state: CouiSearchBarState,
    query: String,
    onQueryChange: (String) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    placeholder: String,
    cancelText: String,
    clearDescription: String,
    shadowProgress: Float = 0f,
    progress: Float = 0f,
) {
    val material = LocalFolkWallpaperTokens.current?.raised
    if (material == null) {
        CouiSearchBar(
            modifier = modifier,
            state = state,
            query = query,
            onQueryChange = onQueryChange,
            onExpandedChange = onExpandedChange,
            placeholder = placeholder,
            cancelText = cancelText,
            clearDescription = clearDescription,
            shadowProgress = shadowProgress,
        )
    } else {
        WallpaperSearchField(
            modifier, backdrop, material, state.expanded, progress, shadowProgress,
            query, onQueryChange, onExpandedChange, placeholder, cancelText, clearDescription,
        )
    }
}

private fun LayoutCoordinates.searchBoundsOnScreen(): Rect = Rect(positionOnScreen(), size.toSize())

private val searchHeaderTitleEasing = CubicBezierEasing(.33f, 0f, .67f, 1f)

@Composable
private fun CouiSearchHeaderTitle(
    state: CouiCollapsingAppBarState,
    title: String,
    navigationIcon: (@Composable () -> Unit)?,
    actions: (@Composable () -> Unit)?,
) {
    val colors = CouiTopAppBarDefaults.colors()
    val compactStyle = CouiTopAppBarDefaults.titleTextStyle()
    val baseTitleStyle = rememberCouiTextStyle(CouiTextKind.HomeTitle).copy(
        fontFamily = compactStyle.fontFamily,
        fontWeight = compactStyle.fontWeight,
    )
    val density = LocalDensity.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    var titleWidthPx by remember { mutableStateOf<Int?>(null) }
    val fittedSize = rememberFittedTitleSize(
        text = title,
        base = baseTitleStyle,
        maxWidth = titleWidthPx?.let { with(density) { it.toDp() } }
            ?: (screenWidth - 44.dp).coerceAtLeast(1.dp),
        maxHeight = (CouiTopAppBarDefaults.expandedHeight -
            CouiCollapsingAppBarDefaults.titleOnlyTop).coerceAtLeast(1.dp),
        minSize = LargeTitleMinSize,
    )
    val titleStyle = if (fittedSize == baseTitleStyle.fontSize) baseTitleStyle
        else baseTitleStyle.withScaledFontSize(fittedSize)
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    // Keep the COUI large title and button placement inside the shared search surface.
    Layout(
        modifier = Modifier.windowInsetsPadding(insets),
        content = {
            CompositionLocalProvider(LocalManagerCouiToolbar provides true) {
                Box {
                    CompositionLocalProvider(LocalContentColor provides colors.navigationIconColor) { navigationIcon?.invoke() }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CompositionLocalProvider(LocalContentColor provides colors.actionIconColor) { actions?.invoke() }
                }
            }
            Box(
                Modifier.semantics { heading() }
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        if (state.collapsedFraction == 0f) {
                            val width = coordinates.size.width
                            if (width > 0 && titleWidthPx != width) titleWidthPx = width
                        }
                    },
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides colors.titleColor,
                    LocalTextStyle provides titleStyle,
                ) {
                    Text(
                        text = title,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
    ) { children, constraints ->
        val width = constraints.maxWidth
        val expandedHeight = CouiTopAppBarDefaults.expandedHeight.roundToPx()
        val collapsedHeight = CouiTopAppBarDefaults.collapsedHeight.roundToPx()
        val offset = (expandedHeight - collapsedHeight) * state.collapsedFraction
        val height = constraints.constrainHeight((expandedHeight - offset).roundToInt())
        val buttonRowHeight = minOf(height, collapsedHeight)
        val edge = 12.dp.roundToPx().coerceAtMost(width / 2)
        val gap = 8.dp.roundToPx()
        val available = width - 2 * edge
        val navigation = children[0].measure(Constraints(maxWidth = available, maxHeight = buttonRowHeight))
        val action = children[1].measure(Constraints(maxWidth = available - navigation.width, maxHeight = buttonRowHeight))
        val progress = searchHeaderTitleEasing.transform(state.collapsedFraction)
        val compactScale = compactStyle.fontSize.toPx() / titleStyle.fontSize.toPx()
        val scale = 1f + (compactScale - 1f) * progress
        val arc = .8f * progress * progress * (1f - progress) * (1f - progress)
        val start = CouiCollapsingAppBarDefaults.titleStart.toPx()
        val compactStart = edge + navigation.width + gap
        val titleX = start + (compactStart - start) * (progress + arc)
        val titleWidth = ((width - titleX - edge - action.width - gap).coerceAtLeast(0f) / scale).roundToInt()
        val titleNode = children[2].measure(Constraints(maxWidth = titleWidth, maxHeight = (height / scale).toInt()))
        val expandedTitleY = CouiCollapsingAppBarDefaults.titleOnlyTop.toPx()
        val compactTitleY = (collapsedHeight - titleNode.height * scale) / 2f
        val titleY = expandedTitleY + (compactTitleY - expandedTitleY) * (progress - arc)
        val titleOrigin = TransformOrigin(if (layoutDirection == LayoutDirection.Rtl) 1f else 0f, 0f)
        layout(width, height) {
            navigation.placeRelative(edge, (buttonRowHeight - navigation.height) / 2, zIndex = 1f)
            action.placeRelative(width - edge - action.width, (buttonRowHeight - action.height) / 2, zIndex = 1f)
            titleNode.placeRelativeWithLayer(titleX.roundToInt(), titleY.roundToInt().coerceAtLeast(0)) {
                scaleX = scale
                scaleY = scale
                transformOrigin = titleOrigin
                clip = true
            }
        }
    }
}
