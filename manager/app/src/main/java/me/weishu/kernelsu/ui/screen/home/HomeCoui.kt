package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.CouiPageDefaults
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.HomeMetrics
import me.weishu.kernelsu.media.MusicConfig
import me.weishu.kernelsu.media.MusicManager
import me.weishu.kernelsu.ui.component.HomeTitleImage
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.LargeTopBarContentSpacing
import me.weishu.kernelsu.ui.component.coui.LocalManagerCouiBodyBackdrop
import me.weishu.kernelsu.ui.component.coui.ManagerCouiCompactHeader
import me.weishu.kernelsu.ui.component.coui.ManagerLargeTopAppBar
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.managerVerticalScroll
import me.weishu.kernelsu.ui.component.coui.rememberManagerTopBarScrollBehavior
import me.weishu.kernelsu.ui.component.homeTitleImageFile
import me.weishu.kernelsu.ui.component.material.PreviewTopBarNavigation
import me.weishu.kernelsu.ui.component.rebootlistpopup.RebootListPopup

@Composable
fun HomePagerCoui(
    state: HomeUiState,
    actions: HomeActions,
    bottomInnerPadding: Dp,
    superuserCount: Int = 0,
    moduleEnabledCount: Int = 0,
    pluginEnabledCount: Int = 0,
    metrics: HomeMetrics = HomeMetrics(),
) {
    val scrollState = rememberScrollState()
    val titleImage = homeTitleImageFile() != null
    val scrollBehavior = if (titleImage) null else rememberManagerTopBarScrollBehavior()
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val compactHeight = TopAppBarDefaults.TopAppBarExpandedHeight

    ExpressiveScaffold(
        topBar = {
            if (titleImage) {
                ManagerCouiCompactHeader(
                    backdrop = checkNotNull(LocalManagerCouiBodyBackdrop.current),
                    title = { HomeTitleImage() },
                    navigationIcon = { PreviewTopBarNavigation() },
                    actions = { HomeCouiActions(state = state, actions = actions) },
                    windowInsets = insets,
                    height = compactHeight,
                    alignHomeTitle = true,
                    belowTitle = {},
                )
            } else {
                ManagerLargeTopAppBar(
                    title = { HomeTitleImage() },
                    navigationIcon = { PreviewTopBarNavigation() },
                    actions = { HomeCouiActions(state = state, actions = actions) },
                    windowInsets = insets,
                    scrollBehavior = scrollBehavior,
                    collapsedHeight = compactHeight,
                    collapsedTitleStyle = MaterialTheme.typography.titleLarge,
                )
            }
        },
        contentWindowInsets = insets,
        topBarScrollBehavior = scrollBehavior,
    ) { padding ->
        val homePadding = if (scrollBehavior == null) padding else remember(padding, scrollBehavior) {
            object : PaddingValues by padding {
                override fun calculateTopPadding(): Dp {
                    val expandedFraction = 1f - scrollBehavior.coui.state.collapsedFraction
                    return (padding.calculateTopPadding() - LargeTopBarContentSpacing +
                        CouiPageDefaults.groupSpacing * expandedFraction).coerceAtLeast(0.dp)
                }
            }
        }
        HomeBody(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (scrollBehavior == null) Modifier
                    else Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                )
                .managerVerticalScroll(
                    scrollState,
                    Modifier.padding(homePadding),
                )
                .padding(horizontal = 16.dp),
            state = state,
            actions = actions,
            bottomInnerPadding = bottomInnerPadding,
            superuserCount = superuserCount,
            moduleEnabledCount = moduleEnabledCount,
            pluginEnabledCount = pluginEnabledCount,
            metrics = metrics,
        )
    }
}

@Composable
private fun HomeCouiActions(state: HomeUiState, actions: HomeActions) {
    if (state.susfs.detected) {
        ManagerTopBarButton(onClick = actions.onSusfs) {
            Icon(Icons.Rounded.VisibilityOff, stringResource(R.string.susfs_title))
        }
    }
    if (MusicConfig.isMusicEnabled && MusicConfig.getMusicFile(LocalContext.current) != null) {
        val playing by MusicManager.isPlaying.collectAsStateWithLifecycle()
        ManagerTopBarButton(onClick = { MusicManager.toggle() }) {
            Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(if (playing) R.string.media_pause else R.string.media_play),
            )
        }
    }
    ManagerTopBarButton(
        onClick = actions.onInstallClick,
        enabled = !state.isLateLoadMode,
    ) {
        Icon(
            imageVector = Icons.Filled.AutoFixHigh,
            contentDescription = stringResource(R.string.install),
        )
    }
    RebootListPopup()
}
