package me.weishu.kernelsu.ui.component.coui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.theme.CouiTheme
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import me.weishu.kernelsu.modulebanner.ModuleBannerConfig
import me.weishu.kernelsu.ui.component.card.cardSurfaceOpacity
import me.weishu.kernelsu.ui.component.material.folkPressScale
import me.weishu.kernelsu.ui.navigation3.navOrigin
import me.weishu.kernelsu.ui.screen.module.ModuleBannerVisual
import me.weishu.kernelsu.wallpaper.LocalFolkWallpaperTokens

/** A module card on a COUI surface: card colour, feedback, press scaling and the banner behind. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CouiCardFrame(
    banner: ModuleBannerVisual?,
    bannerCacheKey: String?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val shape = CouiPageDefaults.shape
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val bannerZoom = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    val isWallpaperMode = LocalFolkWallpaperTokens.current != null
    val opacity = cardSurfaceOpacity()
    val bannerAlpha = when {
        ModuleBannerConfig.customOpacityEnabled -> ModuleBannerConfig.customOpacity
        isWallpaperMode -> (0.35f + (opacity - 0.2f) * 0.5f).coerceIn(0.25f, 0.6f)
        else -> 0.18f
    }
    val gradientAlpha = if (isWallpaperMode) 0.5f else 0.8f
    val fadeColor = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier
            .fillMaxWidth()
            .folkPressScale(interactionSource)
            .clip(shape)
            .background(colors.card)
            .navOrigin(cornerRadius = shape.radius, color = colors.card, interactionSource = interactionSource)
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
            .couiButtonFeedback(interactionSource = interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch {
                        bannerZoom.animateTo(1.12f, animationSpec = tween(durationMillis = 160))
                        bannerZoom.animateTo(1f, animationSpec = tween(durationMillis = 320))
                    }
                    onLongPress()
                },
            ),
    ) {
        banner?.takeIf { ModuleBannerConfig.policy.active }?.let { image ->
            val model = remember(image.model, bannerCacheKey) {
                if (bannerCacheKey == null) {
                    image.model
                } else {
                    ImageRequest.Builder(context)
                        .data(image.model)
                        .memoryCacheKey(bannerCacheKey)
                        .build()
                }
            }
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = bannerZoom.value
                        scaleY = bannerZoom.value
                    },
                    contentScale = ContentScale.Crop,
                    alpha = bannerAlpha,
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    fadeColor.copy(alpha = 0f),
                                    fadeColor.copy(alpha = gradientAlpha),
                                ),
                                startY = 0f,
                                endY = Float.POSITIVE_INFINITY,
                            ),
                        ),
                )
            }
        }
        content()
    }
}
