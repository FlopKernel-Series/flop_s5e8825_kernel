package me.weishu.kernelsu.ui.component

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.wallpaper.WallpaperManager
import me.weishu.kernelsu.wallpaper.surface.SurfaceRegistry
import me.weishu.kernelsu.wallpaper.surface.SurfaceId
import me.weishu.kernelsu.wallpaper.surface.surfaceAspect

/**
 * Shared image-upload flow for a card surface, used by both the wallpaper settings page and the
 * long-press options dialog.
 *
 * Set [request] to the surface being edited to start it: the photo picker opens, then a small
 * dialog lets the user crop the picture to the card's exact bounds or use it as is. It is a thin
 * wrapper over [ImageCropPickerHost], so surfaces get the same in-app crop the avatar and the
 * wallpaper use. [onPicked] receives the final image; the caller must keep [request] set until then.
 */
@Composable
fun SurfaceImagePickerHost(
    request: SurfaceId?,
    onDismissRequest: () -> Unit,
    onPicked: (SurfaceId, Uri) -> Unit,
) {
    val id = request
    val context = LocalContext.current
    ImageCropPickerHost(
        trigger = id?.value,
        aspect = remember(id) { id?.let { surfaceAspect(it) } ?: 1f },
        onDismissRequest = onDismissRequest,
        onPicked = { uri -> id?.let { onPicked(it, uri) } },
        useOriginal = if (id == SurfaceRegistry.GRID_WORK_CARD) ({ uri ->
            withContext(Dispatchers.IO) {
                WallpaperManager.resolveExtension(context, uri) == ".gif"
            }
        }) else null,
    )
}
