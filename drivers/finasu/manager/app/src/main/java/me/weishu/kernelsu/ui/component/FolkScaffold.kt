package me.weishu.kernelsu.ui.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.itos.coui.layout.Scaffold as CouiScaffold
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin

/**
 * Window-level scaffold of the main screen. The skin only decides which scaffold draws the frame,
 * so the bar and pager content stay shared.
 */
@Composable
fun FolkScaffold(
    containerColor: Color,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    if (LocalUiSkin.current == UiSkin.COUI) {
        CouiScaffold(
            bottomBar = bottomBar,
            containerColor = containerColor,
            content = content,
        )
    } else {
        Scaffold(
            bottomBar = bottomBar,
            containerColor = containerColor,
            content = content,
        )
    }
}
