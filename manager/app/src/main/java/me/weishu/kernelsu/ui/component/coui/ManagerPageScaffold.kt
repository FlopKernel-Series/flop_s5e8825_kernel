package me.weishu.kernelsu.ui.component.coui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.itos.coui.layout.CouiPageDefaults

@Composable
fun ManagerPageScaffold(
    title: String,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    compact: Boolean = false,
    lazyContent: (@Composable (Modifier, PaddingValues) -> Unit)? = null,
    content: @Composable (Modifier) -> Unit,
) {
    val scrollState = rememberScrollState()
    val scrollBehavior = rememberManagerTopBarScrollBehavior()
    val topSpacing = CouiPageDefaults.groupSpacing - LargeTopBarContentSpacing
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    if (compact) {
        ExpressiveScaffold(
            topBar = {
                ManagerTopAppBar(
                    title = title,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    windowInsets = insets,
                )
            },
            snackbarHost = snackbarHost,
            contentWindowInsets = insets,
        ) { padding ->
            content(Modifier.fillMaxSize().padding(padding))
        }
        return
    }

    ExpressiveScaffold(
        topBar = {
            ManagerLargeTopAppBar(
                title = title,
                navigationIcon = navigationIcon,
                actions = actions,
                windowInsets = insets,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = snackbarHost,
        contentWindowInsets = insets,
        topBarScrollBehavior = scrollBehavior,
    ) { padding ->
        val page = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection)
        if (lazyContent != null) {
            val listPadding = remember(padding, topSpacing) {
                object : PaddingValues by padding {
                    override fun calculateTopPadding() = padding.calculateTopPadding() + topSpacing
                }
            }
            lazyContent(page, listPadding)
        } else {
            content(page.managerVerticalScroll(scrollState, Modifier.padding(padding).padding(top = topSpacing)))
        }
    }
}
