package me.weishu.kernelsu.ui.component.material

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.ui.theme.FolkShape
import me.weishu.kernelsu.wallpaper.LocalFolkWallpaperTokens

object FolkDialogDefaults {
    val Shape = FolkShape.Dialog
    val MaxBodyHeight: Dp = 360.dp
    val MinBodyHeight: Dp = 160.dp

    @Composable
    fun bodyMaxHeight(): Dp = folkDialogBodyMaxHeight(LocalConfiguration.current.screenHeightDp.dp)
}

internal fun folkDialogBodyMaxHeight(screenHeight: Dp): Dp =
    (screenHeight - 200.dp).coerceIn(FolkDialogDefaults.MinBodyHeight, FolkDialogDefaults.MaxBodyHeight)

@Composable
fun FolkAlertDialog(
    title: String? = null,
    onDismissRequest: () -> Unit,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissText: String? = null,
    onDismiss: (() -> Unit)? = null,
    extraActionText: String? = null,
    onExtraAction: (() -> Unit)? = null,
    extraActionEnabled: Boolean = true,
    message: String? = null,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    busy: Boolean = false,
    destructive: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val bodyMaxHeight = FolkDialogDefaults.bodyMaxHeight()
    val containerColor = AlertDialogDefaults.containerColor
    val scrollState = rememberScrollState()
    CompositionLocalProvider(LocalFolkWallpaperTokens provides null) {
        AlertDialog(
            onDismissRequest = { if (!busy) onDismissRequest() },
            containerColor = containerColor,
            title = title?.takeIf { it.isNotBlank() }?.let {
                { Text(text = it, style = MaterialTheme.typography.headlineSmall) }
            },
            text = if (message != null || content != null) {
                {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = bodyMaxHeight),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(end = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (message != null) {
                                Text(text = message, style = MaterialTheme.typography.bodyMedium)
                            }
                            content?.invoke(this)
                        }
                        if (scrollState.value < scrollState.maxValue) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, containerColor),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            } else {
                null
            },
            confirmButton = {
                if (extraActionText != null || confirmText != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (extraActionText != null) {
                            FolkTextButton(
                                onClick = { onExtraAction?.invoke() },
                                enabled = extraActionEnabled && !busy,
                            ) {
                                Text(extraActionText)
                            }
                        }
                        if (confirmText != null) {
                            FolkTextButton(
                                onClick = { onConfirm?.invoke() },
                                enabled = confirmEnabled && !busy,
                                colors = if (destructive) {
                                    ButtonDefaults.textButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error,
                                    )
                                } else {
                                    ButtonDefaults.textButtonColors()
                                },
                            ) {
                                Text(confirmText)
                            }
                        }
                    }
                }
            },
            dismissButton = dismissText?.let {
                {
                    FolkTextButton(
                        onClick = onDismiss ?: onDismissRequest,
                        enabled = dismissEnabled && !busy,
                    ) {
                        Text(it)
                    }
                }
            },
            shape = FolkDialogDefaults.Shape,
        )
    }
}
