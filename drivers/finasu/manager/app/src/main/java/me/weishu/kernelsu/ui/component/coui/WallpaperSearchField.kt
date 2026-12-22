package me.weishu.kernelsu.ui.component.coui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiFloatingSurface
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.effect.couiFloatingPair
import com.itos.coui.search.CouiSearchBarDefaults
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.CouiTopAppBarButtonDefaults
import me.weishu.kernelsu.ui.coui.CouiIconMapping
import me.weishu.kernelsu.wallpaper.WallpaperMaterial

@Composable
internal fun WallpaperSearchField(
    modifier: Modifier,
    backdrop: CouiBackdrop,
    material: WallpaperMaterial,
    expanded: Boolean,
    progress: Float,
    shadowProgress: Float,
    query: String,
    onQueryChange: (String) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    placeholder: String,
    cancelText: String,
    clearDescription: String,
) {
    val defaults = CouiSearchBarDefaults
    val shape = defaults.shape
    val colors = defaults.colors()
    val textStyle = rememberCouiTextStyle(CouiTextKind.Search)
    val cancelStyle = CouiTheme.typography.body.copy(color = colors.foreground)
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val textMeasurer = rememberTextMeasurer()
    val renderer = if (Build.VERSION.SDK_INT >= 34) {
        remember { runCatching { CouiFloatingRenderer.pair() }.getOrNull() }
    } else null
    val body = if (renderer != null) rememberGraphicsLayer() else null
    val cancel = if (renderer != null) rememberGraphicsLayer() else null
    val focusRequester = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(expanded) {
        if (expanded && focusRequester.requestFocus()) keyboard?.show()
    }

    BoxWithConstraints(
        modifier.fillMaxWidth().height(defaults.height).padding(horizontal = defaults.horizontalMargin),
        contentAlignment = Alignment.CenterStart,
    ) {
        val cancelWidth = with(density) {
            textMeasurer.measure(cancelText, cancelStyle, maxLines = 1).size.width.toDp() + 32.dp
        }.coerceAtMost(maxWidth / 2)
        val bodyWidth = (maxWidth - (cancelWidth + defaults.cancelGap) * progress).coerceAtLeast(1.dp)
        val surfaceModifier = if (Build.VERSION.SDK_INT >= 34 && renderer != null && body != null && cancel != null) {
            val dark = CouiTheme.isDark
            val contour = LocalCouiContourGlowEnabled.current
            val tint = CouiTheme.materialTintFor(dark)
            val materials = remember(dark, tint, material.alpha, density.density) {
                val base = CouiTopAppBarButtonDefaults.systemMaterial(dark, capsule = true)
                val optics = base.copy(
                    themeTint = tint,
                    firstColor = base.firstColor.copy(alpha = base.firstColor.alpha * material.alpha),
                    secondColor = base.secondColor.copy(alpha = base.secondColor.alpha * material.alpha),
                    extension = with(density) { 4.dp.roundToPx() },
                )
                listOf(optics.copy(index = 1), optics)
            }
            val shadowProgressScale = maxOf(shadowProgress, ((progress - .8f) / .2f).coerceIn(0f, 1f)) * material.alpha
            val shadows = remember(dark, density.density, contour, shadowProgressScale) {
                val base = CouiTopAppBarButtonDefaults.shadow(
                    dark, true, density.density, contour, search = true, alphaScale = shadowProgressScale,
                )
                val shadow = base.copy(causticColor = base.causticColor.copy(
                    alpha = base.causticColor.alpha * shadowProgressScale,
                ))
                listOf(shadow, shadow)
            }
            Modifier.couiFloatingPair(
                backdrop = backdrop,
                renderer = renderer,
                materials = materials,
                shadows = shadows,
                shapes = remember(shape) { listOf(shape, shape) },
                contentLayers = remember(body, cancel) { listOf(body, cancel) },
                contourGlowEnabled = contour,
                drawOrder = remember { listOf(1, 0) },
                foregroundComposition = true,
            ) {
                with(density) {
                    val height = defaults.surfaceHeight.toPx()
                    val width = maxWidth.toPx()
                    val y = ((defaults.height - defaults.surfaceHeight) / 2).toPx()
                    val bodyStart = if (rtl) width - bodyWidth.toPx() else 0f
                    val cancelStart = if (rtl) 0f else width - cancelWidth.toPx()
                    listOf(
                        CouiFloatingSurface(Rect(bodyStart, y, bodyStart + bodyWidth.toPx(), y + height)),
                        CouiFloatingSurface(
                            Rect(cancelStart, y, cancelStart + cancelWidth.toPx(), y + height),
                            alpha = progress,
                            visible = progress > 0f,
                        ),
                    )
                }
            }
        } else Modifier

        Box(Modifier.fillMaxSize().then(surfaceModifier)) {
            val bodySurface = Modifier.align(Alignment.CenterStart).width(bodyWidth).height(defaults.surfaceHeight)
                .searchMaterial(body, material, shape)
            val fieldDecoration: @Composable (@Composable () -> Unit) -> Unit = { field ->
                Row(
                    Modifier.fillMaxSize().padding(start = defaults.iconStart, end = defaults.textEnd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(defaults.innerIconSlot), contentAlignment = Alignment.Center) {
                        Icon(CouiIconMapping.search, null, Modifier.size(defaults.iconSize), colors.secondary)
                    }
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) BasicText(placeholder, style = textStyle.copy(color = colors.secondary), maxLines = 1)
                        field()
                    }
                    if (expanded && query.isNotEmpty()) {
                        Box(
                            Modifier.size(defaults.innerIconSlot).clickable(role = Role.Button) { onQueryChange("") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(CouiIconMapping.close, clearDescription, Modifier.size(18.dp), colors.secondary)
                        }
                    }
                }
            }
            if (expanded) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = bodySurface.focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = textStyle.copy(color = colors.foreground),
                    cursorBrush = SolidColor(colors.foreground),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    decorationBox = fieldDecoration,
                )
            } else {
                Box(bodySurface.searchClick(placeholder) { onExpandedChange(true) }) { fieldDecoration {} }
            }
            if (progress > 0f) {
                Box(
                    Modifier.align(Alignment.CenterEnd).width(cancelWidth).height(defaults.surfaceHeight)
                        .graphicsLayer { alpha = if (renderer == null) progress else 1f }
                        .searchMaterial(cancel, material, shape)
                        .searchClick(cancelText, enabled = expanded) {
                            keyboard?.hide()
                            focus.clearFocus()
                            onExpandedChange(false)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(cancelText, style = cancelStyle, maxLines = 1)
                }
            }
        }
    }
}

private fun Modifier.searchMaterial(
    layer: GraphicsLayer?,
    material: WallpaperMaterial,
    shape: androidx.compose.ui.graphics.Shape,
): Modifier = if (layer != null) {
    drawWithContent { layer.record { this@drawWithContent.drawContent() } }.clip(shape)
} else {
    background(material.fill, shape).clip(shape)
}

@Composable
private fun Modifier.searchClick(label: String, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return couiButtonFeedback(interactionSource = interaction, enabled = enabled)
        .semantics { contentDescription = label }
        .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = onClick)
}
