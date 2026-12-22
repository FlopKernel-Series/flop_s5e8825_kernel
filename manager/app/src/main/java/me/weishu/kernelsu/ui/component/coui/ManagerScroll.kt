package me.weishu.kernelsu.ui.component.coui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.itos.coui.scroll.couiVerticalScroll
import com.itos.coui.scroll.rememberCouiOverscrollEffect

@Composable
internal fun rememberManagerOverscrollEffect() = rememberCouiOverscrollEffect()

@Composable
internal fun Modifier.managerVerticalScroll(state: ScrollState, padding: Modifier = Modifier) =
    couiVerticalScroll(state).then(padding)
