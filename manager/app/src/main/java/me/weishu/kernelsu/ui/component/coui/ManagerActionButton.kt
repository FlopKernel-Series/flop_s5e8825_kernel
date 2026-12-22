package me.weishu.kernelsu.ui.component.coui

import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.itos.coui.button.CouiButtonColors
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.effect.CouiContour
import com.itos.coui.effect.CouiContourStyle
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.SpotlightPreset
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.effect.rememberCouiSpotlight
import com.itos.coui.motion.couiPressMotion
import com.itos.coui.motion.couiTouchMotion
import com.itos.coui.motion.rememberCouiPressMotion
import com.itos.coui.motion.rememberCouiTouchMotion
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.ui.util.contrastRatio

internal val ManagerTextButtonMinWidth = 80.dp

@Composable
internal fun ManagerActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    style: CouiButtonStyle = CouiButtonStyle.Secondary,
    colors: CouiButtonColors = CouiButtonDefaults.secondaryColors(),
    contentPadding: PaddingValues = PaddingValues(horizontal = CouiButtonDefaults.horizontalPadding, vertical = 4.dp),
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val motion = rememberCouiTouchMotion(enabled)
    val press = rememberCouiPressMotion()
    val dark = CouiTheme.isDark
    val (lightInput, drawLight) = rememberCouiSpotlight(
        interactive = enabled,
        preset = when (style) {
            CouiButtonStyle.Primary -> SpotlightPreset.OpaqueMedium1
            CouiButtonStyle.Secondary -> SpotlightPreset.OpaqueMedium2
            CouiButtonStyle.Transparent -> SpotlightPreset.TransparentMedium1
        },
        dark = dark,
    )
    val contourGlow = LocalCouiContourGlowEnabled.current
    val contour = remember(style, contourGlow) {
        if (contourGlow && Build.VERSION.SDK_INT >= 33) {
            CouiContour(style = CouiContourStyle.Button)
        } else {
            null
        }
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val surface = if (enabled) colors.surface else colors.disabledSurface
    val foreground = when {
        !enabled -> colors.disabledContent
        style == CouiButtonStyle.Primary && surface.alpha == 1f &&
            contrastRatio(surface.toArgb(), colors.content.toArgb()) < 4.5 -> {
            val onAccent = CouiTheme.colorScheme.onAccent
            when {
                contrastRatio(surface.toArgb(), onAccent.toArgb()) >= 4.5 -> onAccent
                contrastRatio(surface.toArgb(), Color.Black.toArgb()) >= 4.5 -> Color.Black
                else -> Color.White
            }
        }
        else -> colors.content
    }
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = CouiButtonDefaults.minHeight, minHeight = CouiButtonDefaults.minHeight)
            .graphicsLayer {
                scaleX = motion.scaleX.value + press.scale.value - 1f
                scaleY = motion.scaleY.value + press.scale.value - 1f
                translationX = motion.translationX.value
                translationY = motion.translationY.value
            }
            .couiTouchMotion(motion, enabled)
            .couiPressMotion(press, enabled)
            .then(lightInput)
            .clip(CouiButtonDefaults.shape)
            .drawWithContent {
                drawRect(surface)
                if (Build.VERSION.SDK_INT >= 33 && contour != null) {
                    val alpha = when (style) {
                        CouiButtonStyle.Primary -> if (dark) (if (enabled) .25f else .05f) else .3f
                        CouiButtonStyle.Secondary -> if (dark) (if (enabled) .1f else .03f) else (if (enabled) .8f else .24f)
                        CouiButtonStyle.Transparent -> if (dark) (if (enabled) .15f else .045f) else (if (enabled) .5f else .15f)
                    }
                    val inner = when (style) {
                        CouiButtonStyle.Primary -> if (enabled) .1f else if (dark) .06f else .04f
                        CouiButtonStyle.Secondary -> if (dark) .01f else .05f
                        CouiButtonStyle.Transparent -> .01f
                    }
                    paint.shader = contour.shader(
                        size,
                        density,
                        size.minDimension / 2f,
                        if (size.width == size.height) 2f else 1f,
                        Color.Transparent,
                        inner,
                        alpha,
                        1f,
                        (if (style == CouiButtonStyle.Primary) 2.5f else 3f) * density,
                    )
                    drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
                }
                drawContent()
                drawLight?.invoke(this)
            }
            .couiButtonFeedback(dark, source, enabled)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides foreground) {
            content()
        }
    }
}
