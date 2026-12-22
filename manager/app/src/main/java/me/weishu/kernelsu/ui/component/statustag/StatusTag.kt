package me.weishu.kernelsu.ui.component.statustag

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin

@Composable
fun StatusTag(
    label: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color,
    contentColor: Color
) {
    if (LocalUiSkin.current == UiSkin.COUI) {
        StatusTagCoui(label, modifier, backgroundColor, contentColor)
    } else {
        StatusTagMaterial(label, modifier, backgroundColor, contentColor)
    }
}
