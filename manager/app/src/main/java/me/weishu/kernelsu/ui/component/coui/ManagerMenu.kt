package me.weishu.kernelsu.ui.component.coui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu

private val CouiMenuWindowVerticalMargin = 96.dp

/** A menu taller than the window is centred on it and overflows above the screen. */
@Composable
internal fun rememberCouiMenuHeightModifier(): Modifier {
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val density = LocalDensity.current
    return remember(windowHeight, density) {
        if (windowHeight <= 0) {
            Modifier
        } else {
            Modifier.heightIn(
                max = with(density) {
                    (windowHeight - CouiMenuWindowVerticalMargin.roundToPx())
                        .coerceAtLeast(0)
                        .toDp()
                },
            )
        }
    }
}

@Composable
internal fun <T> ManagerTopBarMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<CouiMenuItem<T>>,
    onItemClick: (T) -> Unit,
    trailingGroup: List<CouiMenuItem<T>> = emptyList(),
    buttonContent: @Composable () -> Unit,
) {
    Box {
        ManagerTopBarButton(onClick = { onExpandedChange(true) }, content = buttonContent)
        Menu(
            modifier = rememberCouiMenuHeightModifier(),
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            items = items + trailingGroup.mapIndexed { index, item ->
                item.copy(dividerBefore = index == 0)
            },
            onItemClick = { onItemClick(it.value) },
            showSelectionCheckmark = true,
            offset = DpOffset(0.dp, 4.dp),
        )
    }
}
