package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.backup.webdav.WebDavBrowser
import me.weishu.kernelsu.data.backup.webdav.WebDavEntry
import me.weishu.kernelsu.ui.component.coui.ManagerActionButton
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.coui.CouiIconMapping

private val BrowserCouiGroupModifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp)

@Composable
internal fun WebDavBrowserCoui(
    path: String,
    entries: List<WebDavEntry>?,
    error: String?,
    browser: WebDavBrowser,
    authorization: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onDelete: (WebDavEntry) -> Unit,
) {
    var preview by remember { mutableStateOf<WebDavEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<WebDavEntry?>(null) }

    ManagerPageScaffold(
        title = folderTitle(path, stringResource(R.string.backup_webdav_browse)),
        navigationIcon = { TopBarBackButton(onClick = onBack) },
    ) { contentModifier ->
        Column(modifier = contentModifier) {
            SegmentedColumn(modifier = BrowserCouiGroupModifier) {
                when {
                    entries == null -> item {
                        SegmentedListItem(
                            headlineContent = { Text(stringResource(R.string.backup_loading)) },
                        )
                    }

                    error != null -> {
                        item {
                            SegmentedListItem(
                                headlineContent = { Text(stringResource(R.string.backup_webdav_error)) },
                                supportingContent = { Text(error) },
                            )
                        }
                        item {
                            SegmentedListItem(
                                onClick = onRefresh,
                                headlineContent = { Text(stringResource(R.string.backup_retry)) },
                            )
                        }
                    }

                    entries.isEmpty() -> item {
                        SegmentedListItem(
                            headlineContent = { Text(stringResource(R.string.backup_webdav_empty)) },
                        )
                    }

                    else -> entries.forEach { entry ->
                        item(key = entry.relativePath) {
                            SegmentedListItem(
                                onClick = {
                                    if (entry.isCollection) {
                                        onOpenFolder(entry.relativePath)
                                    } else {
                                        preview = entry
                                    }
                                },
                                headlineContent = { Text(entry.name) },
                                supportingContent = if (entry.isCollection) null else {
                                    { Text(describe(entry)) }
                                },
                                leadingContent = {
                                    Icon(
                                        imageVector = if (entry.isCollection) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                    )
                                },
                                trailingContent = if (entry.isCollection) null else {
                                    {
                                        ManagerActionButton(
                                            onClick = { pendingDelete = entry },
                                            modifier = Modifier.size(36.dp),
                                            colors = CouiButtonDefaults.transparentColors(),
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Icon(
                                                imageVector = CouiIconMapping.deleteOutlined,
                                                contentDescription = stringResource(R.string.backup_delete),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
            Spacer(
                modifier = Modifier.height(
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp
                )
            )
        }
    }

    preview?.let { entry ->
        WebDavPreviewSheet(
            entry = entry,
            browser = browser,
            authorization = authorization,
            onDelete = {
                preview = null
                pendingDelete = entry
            },
            onDismiss = { preview = null },
        )
    }

    pendingDelete?.let { entry ->
        CouiDialog(
            visible = true,
            onDismissRequest = { pendingDelete = null },
            title = stringResource(R.string.backup_delete),
            message = stringResource(R.string.backup_delete_confirm, entry.name),
            confirmAction = CouiDialogAction(
                text = stringResource(R.string.confirm),
                onClick = {
                    pendingDelete = null
                    onDelete(entry)
                },
            ),
            dismissAction = CouiDialogAction(
                text = stringResource(R.string.close),
                onClick = { pendingDelete = null },
            ),
            dark = CouiTheme.isDark,
        ) {}
    }
}

@Composable
private fun WebDavPreviewSheet(
    entry: WebDavEntry,
    browser: WebDavBrowser,
    authorization: String,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val kind = remember(entry.relativePath) { previewKindOf(entry.name) }
    var loading by remember(entry.relativePath) { mutableStateOf(true) }
    var text by remember(entry.relativePath) { mutableStateOf<String?>(null) }
    var failure by remember(entry.relativePath) { mutableStateOf<String?>(null) }
    val visible = remember(entry.relativePath) { mutableStateOf(true) }
    val close: () -> Unit = {
        visible.value = false
        onDismiss()
    }

    LaunchedEffect(entry.relativePath) {
        loading = true
        when (kind) {
            WebDavPreviewKind.IMAGE -> loading = false
            WebDavPreviewKind.TEXT -> browser.read(entry.relativePath, PREVIEW_LIMIT).fold(
                onSuccess = { text = it.toString(Charsets.UTF_8); failure = null; loading = false },
                onFailure = { failure = it.message ?: it.toString(); loading = false },
            )
            WebDavPreviewKind.BINARY -> {
                if (entry.name.endsWith(".img")) {
                    browser.read(entry.relativePath.removeSuffix(".img") + ".meta.json")
                        .onSuccess { text = it.toString(Charsets.UTF_8) }
                }
                loading = false
            }
        }
    }

    BottomSheet(
        visible = visible,
        onDismissRequest = close,
        titleContent = {
            Text(
                text = entry.name,
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
                modifier = Modifier.padding(top = 8.dp),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = close,
            label = stringResource(android.R.string.cancel),
        ),
        trailingButton = CouiSheetButton(
            onClick = onDelete,
            label = stringResource(R.string.backup_delete),
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 16.dp),
        ) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                failure != null -> Text(
                    text = failure.orEmpty(),
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                )

                kind == WebDavPreviewKind.IMAGE -> AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(browser.resolve(entry.relativePath))
                        .addHeader("Authorization", authorization)
                        .build(),
                    contentDescription = entry.name,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                )

                text != null -> Box(
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = text.orEmpty(),
                        style = rememberCouiTextStyle(CouiTextKind.ItemSummary)
                            .copy(fontFamily = FontFamily.Monospace),
                    )
                }

                else -> Text(
                    text = stringResource(R.string.backup_preview_unavailable, describe(entry)),
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
