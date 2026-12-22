package me.weishu.kernelsu.ui.component

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog
import me.weishu.kernelsu.ui.component.material.snapToPercent
import me.weishu.kernelsu.ui.component.settings.SettingsColumn
import me.weishu.kernelsu.ui.screen.wallpaper.SurfaceCallbacks
import me.weishu.kernelsu.ui.screen.wallpaper.surfaceRows
import me.weishu.kernelsu.wallpaper.WallpaperConfig
import me.weishu.kernelsu.wallpaper.WallpaperManager
import me.weishu.kernelsu.wallpaper.surface.SurfaceId
import me.weishu.kernelsu.wallpaper.surface.SurfaceRegistry
import me.weishu.kernelsu.wallpaper.surface.SurfaceStore

/**
 * The long-press editor for any registered surface: the same controls as the settings panel,
 * wrapped in a dialog and wired straight to [SurfaceStore].
 *
 * Picking an image here goes through [SurfaceImagePickerHost], so the user gets the same
 * crop-to-fit choice as the settings panel and the stored file matches the card exactly.
 *
 * The rows come from the surface descriptor, so the dialog and the settings panel can never drift
 * apart.
 */
@Composable
fun SurfaceOptionsDialog(
    surfaceId: SurfaceId,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val descriptor = SurfaceRegistry.descriptor(surfaceId) ?: return

    var request by remember(surfaceId) { mutableStateOf<SurfaceId?>(null) }
    var isSaving by remember(surfaceId) { mutableStateOf(false) }

    SurfaceImagePickerHost(
        request = request,
        onDismissRequest = { request = null },
        onPicked = { id, uri ->
            request = null
            isSaving = true
            scope.launch {
                try {
                    if (!WallpaperManager.saveSurfaceImage(context, id, uri)) {
                        Toast.makeText(context, R.string.wallpaper_save_failed, Toast.LENGTH_LONG).show()
                    }
                } finally {
                    isSaving = false
                }
            }
        },
    )
    if (request != null) return

    val callbacks = SurfaceCallbacks(
        onToggle = { field, value ->
            SurfaceStore.update(surfaceId) { it.withToggle(field, value) }
            WallpaperConfig.save(context)
        },
        onFlagChange = { flag, value ->
            SurfaceStore.update(surfaceId) { it.withFlag(flag, value) }
            WallpaperConfig.save(context)
        },
        onSlider = { field, value ->
            SurfaceStore.update(surfaceId) { it.withScalar(field, snapToPercent(value).coerceIn(0f, 1f)) }
        },
        onSliderCommit = { WallpaperConfig.save(context) },
        onPickImage = { if (!isSaving) request = surfaceId },
        onClearImage = {
            if (!isSaving) scope.launch { WallpaperManager.clearSurfaceImage(context, surfaceId) }
        },
    )
    val rows = surfaceRows(descriptor, SurfaceStore.config(surfaceId), callbacks)

    if (LocalUiSkin.current == UiSkin.COUI) {
        val visible = remember(surfaceId) { mutableStateOf(true) }
        val close: () -> Unit = {
            if (!isSaving) {
                visible.value = false
                onDismiss()
            }
        }
        BottomSheet(
            visible = visible,
            onDismissRequest = close,
            titleContent = {
                Text(
                    text = stringResource(descriptor.titleRes),
                    style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
                    modifier = Modifier.padding(top = 8.dp),
                )
            },
            leadingButton = CouiSheetButton(
                onClick = close,
                label = stringResource(android.R.string.cancel),
                enabled = !isSaving,
            ),
            trailingButton = CouiSheetButton(
                onClick = close,
                label = stringResource(android.R.string.ok),
                enabled = !isSaving,
            ),
        ) {
            if (isSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                SettingsColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp, bottom = 16.dp),
                    content = rows,
                )
            }
        }
        return
    }

    FolkAlertDialog(
        title = stringResource(descriptor.titleRes),
        onDismissRequest = onDismiss,
        confirmText = stringResource(android.R.string.ok),
        onConfirm = onDismiss,
        confirmEnabled = !isSaving,
        busy = isSaving,
        content = {
            if (isSaving) {
                CircularProgressIndicator()
            } else {
                SettingsColumn(content = rows)
            }
        },
    )
}
