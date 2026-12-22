package me.weishu.kernelsu.ui.component.coui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.rememberCouiTextStyle as couiTextStyle

/** COUI's metrics over the app font, so the font setting reaches COUI copy. */
@Composable
fun rememberCouiTextStyle(kind: CouiTextKind): TextStyle {
    val style = couiTextStyle(kind)
    val fontFamily = MaterialTheme.typography.bodyLarge.fontFamily ?: return style
    return style.copy(fontFamily = fontFamily)
}
