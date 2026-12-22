package me.weishu.kernelsu.ui.component.bottombar

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.theme.LocalThemePreview
import java.io.File
import kotlin.math.roundToInt

/**
 * Renders a bottom navigation destination icon. Prefers the user-picked custom icon (when custom
 * icons are enabled and an image is set) and falls back to the default Material vector.
 */
@Composable
fun NavBarIcon(
    destination: BottomBarDestination,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    },
) {
    val previewIcons = LocalThemePreview.current?.navIcons
    val revision by BottomBarIconConfig.revision.collectAsState()
    val animationRevision by NavIconAnimationConfig.revision.collectAsState()
    val animation = remember(animationRevision) { NavIconAnimationConfig.animation }
    val customUri = remember(revision, destination, previewIcons) {
        when {
            previewIcons != null -> previewIcons[destination]?.let { Uri.fromFile(it).toString() }
            BottomBarIconConfig.isEnabled -> BottomBarIconConfig.getCustomIconUri(destination.name)
            else -> null
        }
    }

    if (customUri != null) {
        if (CustomNavIcon(customUri, revision, modifier.size(24.dp), stringResource(destination.label))) return
    }

    val outlined = destination.iconNotSelected
    val filled = destination.iconSelected

    when (animation) {
        NavIconAnimation.Morph -> MorphIcon(
            vector = outlined,
            selected = isSelected,
            tint = tint,
            modifier = modifier.size(24.dp),
        )

        NavIconAnimation.Fade -> FilledNavIcon(
            outlined = outlined,
            filled = filled,
            selected = isSelected,
            tint = tint,
            modifier = modifier.size(24.dp),
        )
    }
}

@Composable
internal fun CustomNavIcon(uri: String?, revision: Int, modifier: Modifier, description: String? = null): Boolean {
    val image by produceState<Any?>(initialValue = null, uri, revision) {
        value = null
        if (uri != null) value = withContext(Dispatchers.IO) {
            val parsed = Uri.parse(uri)
            if (BottomBarIconConfig.isGif(parsed)) decodeNavGif(parsed)
            else BottomBarIconConfig.loadIconBitmap(uri)
        }
    }
    when (val loaded = image) {
        is AnimatedImageDrawable -> AnimatedNavIcon(loaded, modifier, description)
        is BitmapDrawable -> Image(loaded.bitmap.asImageBitmap(), description, modifier, contentScale = ContentScale.Crop)
        is Bitmap -> Image(loaded.asImageBitmap(), description, modifier, contentScale = ContentScale.Fit)
        else -> return false
    }
    return true
}

@Composable
private fun AnimatedNavIcon(drawable: AnimatedImageDrawable, modifier: Modifier, description: String?) {
    val view = LocalView.current
    val frame = remember(drawable) { mutableIntStateOf(0) }
    DisposableEffect(drawable, view) {
        drawable.callback = object : Drawable.Callback {
            override fun invalidateDrawable(who: Drawable) { frame.intValue++ }
            override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
                view.postDelayed(what, (`when` - SystemClock.uptimeMillis()).coerceAtLeast(0L))
            }
            override fun unscheduleDrawable(who: Drawable, what: Runnable) {
                view.removeCallbacks(what)
            }
        }
        drawable.start()
        onDispose {
            drawable.stop()
            drawable.callback = null
        }
    }
    Canvas(modifier.semantics { if (description != null) contentDescription = description }) {
        frame.intValue
        val scale = maxOf(size.width / drawable.intrinsicWidth, size.height / drawable.intrinsicHeight)
        val width = (drawable.intrinsicWidth * scale).roundToInt()
        val height = (drawable.intrinsicHeight * scale).roundToInt()
        val left = ((size.width - width) / 2).roundToInt()
        val top = ((size.height - height) / 2).roundToInt()
        drawable.setBounds(left, top, left + width, top + height)
        val canvas = drawContext.canvas.nativeCanvas
        val save = canvas.save()
        canvas.clipRect(0f, 0f, size.width, size.height)
        drawable.draw(canvas)
        canvas.restoreToCount(save)
    }
}

internal fun decodeNavGif(uri: Uri) = runCatching {
    if (uri.scheme == "file") require(File(requireNotNull(uri.path)).length() <= MAX_NAV_GIF_BYTES)
    ImageDecoder.decodeDrawable(ImageDecoder.createSource(ksuApp.contentResolver, uri)) { decoder, info, _ ->
        val (width, height) = info.size.let { it.width to it.height }
        require(width > 0 && height > 0 && width.toLong() * height <= 4_194_304)
        val scale = (192f / maxOf(width, height)).coerceAtMost(1f)
        decoder.setTargetSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
    }
}.getOrNull()

/**
 * Switches between the outlined and the real filled Material glyph.
 *
 * Material's outlined and filled icons have structurally different path data, so a literal path
 * interpolation is not possible; the switch is animated as a short cross-fade with a subtle
 * scale so it still reads as a single transformation.
 */
@Composable
private fun FilledNavIcon(
    outlined: ImageVector,
    filled: ImageVector,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "navIconFill",
    )
    Box(modifier) {
        if (progress < 1f) {
            Icon(
                imageVector = outlined,
                contentDescription = null,
                tint = tint.copy(alpha = tint.alpha * (1f - progress)),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f - OUTLINED_SCALE_LOSS * progress
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
        if (progress > 0f) {
            Icon(
                imageVector = filled,
                contentDescription = null,
                tint = tint.copy(alpha = tint.alpha * progress),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f - OUTLINED_SCALE_LOSS * (1f - progress)
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
    }
}

private const val OUTLINED_SCALE_LOSS = 0.12f
