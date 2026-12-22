package me.weishu.kernelsu.ui.component

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog
import me.weishu.kernelsu.ui.theme.ContinuousCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiTheme
import com.itos.coui.segmentbutton.SegmentedControl
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.coui.SegmentedCheckboxItem
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.screen.themestore.ThemePreviewImageCoui
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import android.app.Activity
import android.os.Build
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.themepreview.ThemePreviewActivity
import me.weishu.kernelsu.wallpaper.PreparedTheme
import me.weishu.kernelsu.wallpaper.ThemeImportService
import me.weishu.kernelsu.wallpaper.ThemeMetadata
import me.weishu.kernelsu.wallpaper.ThemePart
import me.weishu.kernelsu.wallpaper.ThemeSelection

/** Shared picker/store entry point; prepared resources belong to this UI lifetime. */
@Composable
fun rememberThemeImportRequest(onResult: (Result<Unit>) -> Unit): (Uri) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<PreparedTheme?>(null) }
    var busy by remember { mutableStateOf(false) }
    var disposed by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose {
            disposed = true
            if (!busy) pending?.close()
        }
    }
    val isCoui = LocalUiSkin.current == UiSkin.COUI
    val sheetVisible = remember { mutableStateOf(false) }
    var sheetTheme by remember { mutableStateOf<PreparedTheme?>(null) }
    LaunchedEffect(pending) {
        if (pending != null) {
            sheetTheme = pending
            sheetVisible.value = true
        } else {
            sheetVisible.value = false
        }
    }
    val dismiss = {
        if (!busy) {
            pending?.close()
            pending = null
        }
    }
    val apply: (PreparedTheme, ThemeSelection) -> Unit = { theme, selection ->
        if (!busy) scope.launch {
            busy = true
            try {
                val result = ThemeImportService.apply(context.applicationContext, theme, selection)
                onResult(result)
                if (result.isSuccess && Build.VERSION.SDK_INT < 33) (context as? Activity)?.recreate()
            } finally {
                pending = null
                theme.close()
                busy = false
            }
        }
    }
    if (isCoui) {
        ThemeImportSheetCoui(
            visible = sheetVisible,
            theme = pending ?: sheetTheme,
            busy = busy,
            onDismiss = dismiss,
            onPreview = { theme, selection ->
                ThemePreviewActivity.start(context, theme.directory, selection)
            },
            onApply = apply,
        )
    } else {
        pending?.let { theme ->
            ThemeImportDialog(
                theme = theme,
                busy = busy,
                onDismiss = dismiss,
                onPreview = { selection ->
                    ThemePreviewActivity.start(context, theme.directory, selection)
                },
                onApply = { selection -> apply(theme, selection) },
            )
        }
    }
    return { uri ->
        if (!busy) scope.launch {
            busy = true
            try {
                ThemeImportService.prepare(context.applicationContext, uri).onSuccess {
                    pending?.close()
                    pending = it
                }.onFailure { onResult(Result.failure(it)) }
            } finally {
                busy = false
                if (disposed) {
                    pending?.close()
                    pending = null
                }
            }
        }
    }
}

@Composable
private fun ThemeImportDialog(
    theme: PreparedTheme,
    busy: Boolean,
    onDismiss: () -> Unit,
    onPreview: (ThemeSelection) -> Unit,
    onApply: (ThemeSelection) -> Unit,
) {
    var selected by remember(theme) { mutableStateOf(theme.available) }
    val allSelected = selected.size == theme.available.size
    FolkAlertDialog(
        title = stringResource(R.string.fpt_import_title),
        onDismissRequest = onDismiss,
        confirmText = stringResource(R.string.theme_store_apply),
        onConfirm = { onApply(ThemeSelection(selected)) },
        confirmEnabled = selected.isNotEmpty(),
        busy = busy,
        dismissText = stringResource(R.string.theme_store_cancel),
        extraActionText = stringResource(R.string.theme_preview_action),
        onExtraAction = { onPreview(ThemeSelection(selected)) },
        content = {
            theme.previewFile?.let {
                AsyncImage(model = it, contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(160.dp).clip(ContinuousCornerShape(20.dp)))
            }
            ThemeMetadataSummary(theme.metadata)
            Text(stringResource(R.string.fpt_resources, theme.resourceCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (theme.available.isNotEmpty()) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.fpt_parts),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = {
                            selected = if (allSelected) emptySet() else theme.available
                        }) {
                            Text(stringResource(if (allSelected) R.string.fpt_select_none else R.string.fpt_select_all))
                        }
                    }
                    ThemePartOrder.filter { it in theme.available }.forEach { part ->
                        ThemePartRow(part, part in selected) { checked ->
                            selected = if (checked) selected + part else selected - part
                        }
                    }
                }
            }
        },
    )
}

private val ThemePartOrder = listOf(
    ThemePart.COLORS, ThemePart.INTERFACE, ThemePart.MAIN_BACKGROUND, ThemePart.PAGE_BACKGROUNDS,
    ThemePart.SURFACES, ThemePart.FONT, ThemePart.HOME_LAYOUT, ThemePart.NAV_ICONS, ThemePart.MUSIC,
    ThemePart.SOUND, ThemePart.LANGUAGE,
)

@Composable
private fun ThemePartRow(part: ThemePart, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(ContinuousCornerShape(12.dp))
            .selectable(selected = checked, role = Role.Checkbox) { onChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(part.labelRes), style = MaterialTheme.typography.bodyLarge)
            part.noteRes?.let {
                Text(stringResource(it), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Checkbox(checked = checked, onCheckedChange = null)
    }
}

private val ThemePart.labelRes: Int
    get() = when (this) {
        ThemePart.MAIN_BACKGROUND -> R.string.fpt_part_main_background
        ThemePart.PAGE_BACKGROUNDS -> R.string.fpt_part_page_backgrounds
        ThemePart.SURFACES -> R.string.fpt_part_surfaces
        ThemePart.FONT -> R.string.fpt_part_font
        ThemePart.HOME_LAYOUT -> R.string.fpt_part_home_layout
        ThemePart.NAV_ICONS -> R.string.fpt_part_nav_icons
        ThemePart.MUSIC -> R.string.fpt_part_music
        ThemePart.SOUND -> R.string.fpt_part_sound
        ThemePart.COLORS -> R.string.fpt_part_colors
        ThemePart.INTERFACE -> R.string.fpt_part_interface
        ThemePart.LANGUAGE -> R.string.fpt_part_language
    }

private val ThemePart.noteRes: Int?
    get() = when (this) {
        ThemePart.FONT, ThemePart.HOME_LAYOUT -> R.string.fpt_part_replace_note
        ThemePart.LANGUAGE -> R.string.fpt_part_language_note
        else -> null
    }

@Composable
fun ThemeMetadataSummary(metadata: ThemeMetadata, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (metadata.name.isNotBlank()) {
            Text(metadata.name, style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val typeLabel = when (metadata.type) {
                "phone" -> stringResource(R.string.theme_type_phone)
                "tablet" -> stringResource(R.string.theme_type_tablet)
                else -> metadata.type
            }
            Surface(shape = ContinuousCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (metadata.type == "phone" || metadata.type == "tablet") {
                        Icon(if (metadata.type == "tablet") Icons.Default.TabletAndroid else Icons.Default.PhoneAndroid,
                            contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text(typeLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (metadata.version.isNotBlank()) {
                Text(stringResource(R.string.theme_store_version, metadata.version),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (metadata.author.isNotBlank()) {
            ThemeMetadataRow(stringResource(R.string.fpt_author), metadata.author)
        }
        if (metadata.description.isNotBlank()) {
            Text(metadata.description, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ThemeMetadataRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun ThemeMetadataEditor(initial: ThemeMetadata, onDismiss: () -> Unit, onExport: (ThemeMetadata) -> Unit) {
    var metadata by remember(initial) { mutableStateOf(initial) }
    if (LocalUiSkin.current == UiSkin.COUI) {
        ThemeMetadataEditorCoui(
            metadata = metadata,
            onChange = { metadata = it },
            onDismiss = onDismiss,
            onExport = { onExport(metadata) },
        )
        return
    }
    FolkAlertDialog(
        title = stringResource(R.string.wallpaper_export),
        onDismissRequest = onDismiss,
        confirmText = stringResource(R.string.wallpaper_export),
        onConfirm = { onExport(metadata) },
        confirmEnabled = metadata.name.isNotBlank(),
        dismissText = stringResource(R.string.theme_store_cancel),
        content = {
            OutlinedTextField(metadata.name, { metadata = metadata.copy(name = it) },
                label = { Text(stringResource(R.string.fpt_name)) }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            ThemeDeviceTypeSelector(metadata.type) { metadata = metadata.copy(type = it) }
            OutlinedTextField(metadata.version, { metadata = metadata.copy(version = it) },
                label = { Text(stringResource(R.string.fpt_version)) }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(metadata.author, { metadata = metadata.copy(author = it) },
                label = { Text(stringResource(R.string.fpt_author)) }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(metadata.description, { metadata = metadata.copy(description = it) },
                label = { Text(stringResource(R.string.fpt_description)) },
                modifier = Modifier.fillMaxWidth())
        },
    )
}

@Composable
private fun ThemeMetadataEditorCoui(
    metadata: ThemeMetadata,
    onChange: (ThemeMetadata) -> Unit,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
) {
    val backdrop = rememberCouiWindowBackdrop()
    CouiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.wallpaper_export),
        confirmAction = CouiDialogAction(
            text = stringResource(R.string.wallpaper_export),
            onClick = onExport,
            enabled = metadata.name.isNotBlank(),
        ),
        dismissAction = CouiDialogAction(stringResource(R.string.theme_store_cancel), onDismiss),
        backdrop = backdrop,
        material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
            CouiDialogDefaults.material(CouiTheme.isDark)
        } else {
            null
        },
    ) {
        Column(
            Modifier
                .padding(horizontal = CouiDialogDefaults.contentPadding)
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThemeMetadataField(stringResource(R.string.fpt_name), metadata.name) {
                onChange(metadata.copy(name = it))
            }
            ThemeDeviceTypeSelectorCoui(metadata.type) { onChange(metadata.copy(type = it)) }
            ThemeMetadataField(stringResource(R.string.fpt_version), metadata.version) {
                onChange(metadata.copy(version = it))
            }
            ThemeMetadataField(stringResource(R.string.fpt_author), metadata.author) {
                onChange(metadata.copy(author = it))
            }
            ThemeMetadataField(stringResource(R.string.fpt_description), metadata.description, maxLines = 4) {
                onChange(metadata.copy(description = it))
            }
        }
    }
}

@Composable
private fun ThemeMetadataField(
    title: String,
    value: String,
    maxLines: Int = 1,
    onChange: (String) -> Unit,
) {
    UnderlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        title = title,
        clearable = false,
        minLines = 1,
        maxLines = maxLines,
    )
}

@Composable
private fun ThemeDeviceTypeSelectorCoui(type: String, onSelect: (String) -> Unit) {
    val types = listOf(
        "phone" to R.string.theme_type_phone,
        "tablet" to R.string.theme_type_tablet,
    )
    val selected = types.indexOfFirst { it.first == type }.coerceAtLeast(0)
    SegmentedControl(
        modifier = Modifier.fillMaxWidth(),
        labels = types.map { stringResource(it.second) },
        selectedIndex = selected,
        onSelected = { onSelect(types[it].first) },
        dark = CouiTheme.isDark,
    )
}

@Composable
private fun ThemeDeviceTypeSelector(type: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        listOf(
            Triple("phone", Icons.Default.PhoneAndroid, R.string.theme_type_phone),
            Triple("tablet", Icons.Default.TabletAndroid, R.string.theme_type_tablet),
        ).forEachIndexed { index, (value, icon, label) ->
            val isSelected = type == value
            Surface(
                onClick = { onSelect(value) },
                modifier = Modifier.weight(1f).height(56.dp).semantics {
                    role = Role.RadioButton
                    selected = isSelected
                },
                shape = if (index == 0) ContinuousCornerShape(topStart = 16.dp, bottomStart = 16.dp)
                    else ContinuousCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
            ) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                    if (isSelected) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeImportSheetCoui(
    visible: MutableState<Boolean>,
    theme: PreparedTheme?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onPreview: (PreparedTheme, ThemeSelection) -> Unit,
    onApply: (PreparedTheme, ThemeSelection) -> Unit,
) {
    var selected by remember(theme) { mutableStateOf(theme?.available ?: emptySet<ThemePart>()) }
    val available = theme?.available.orEmpty()
    BottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        titleContent = {
            Text(
                text = stringResource(R.string.fpt_import_title),
                style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
            )
        },
        leadingButton = CouiSheetButton(
            onClick = onDismiss,
            label = stringResource(R.string.theme_store_cancel),
            enabled = !busy,
        ),
        trailingButton = CouiSheetButton(
            onClick = { theme?.let { onApply(it, ThemeSelection(selected)) } },
            label = stringResource(R.string.theme_store_apply),
            enabled = !busy && theme != null && selected.isNotEmpty(),
        ),
    ) {
        val item = theme ?: return@BottomSheet
        val metadata = item.metadata
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item.previewFile?.let {
                ThemePreviewImageCoui(model = it, contentDescription = metadata.name)
            }
            if (metadata.name.isNotBlank()) {
                Text(
                    text = metadata.name,
                    style = rememberCouiTextStyle(CouiTextKind.ItemTitle),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (metadata.type == "phone" || metadata.type == "tablet") {
                    Icon(
                        imageVector = if (metadata.type == "tablet") Icons.Default.TabletAndroid
                        else Icons.Default.PhoneAndroid,
                        contentDescription = null,
                        tint = CouiTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(
                            if (metadata.type == "tablet") R.string.theme_type_tablet
                            else R.string.theme_type_phone,
                        ),
                        color = CouiTheme.colorScheme.onSurfaceVariant,
                        style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                    )
                }
                if (metadata.version.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.theme_store_version, metadata.version),
                        color = CouiTheme.colorScheme.onSurfaceVariant,
                        style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                    )
                }
            }
            if (metadata.author.isNotBlank()) {
                Text(
                    text = "${stringResource(R.string.fpt_author)}: ${metadata.author}",
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
            if (metadata.description.isNotBlank()) {
                Text(
                    text = metadata.description,
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                )
            }
            Text(
                text = stringResource(R.string.fpt_resources, item.resourceCount),
                color = CouiTheme.colorScheme.onSurfaceVariant,
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
            )
            if (available.isNotEmpty()) {
                SegmentedColumn(title = stringResource(R.string.fpt_parts)) {
                    ThemePartOrder.filter { it in available }.forEach { part ->
                        item(key = part.name) {
                            SegmentedCheckboxItem(
                                title = stringResource(part.labelRes),
                                summary = part.noteRes?.let { stringResource(it) },
                                checked = part in selected,
                                enabled = !busy,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + part else selected - part
                                },
                            )
                        }
                    }
                }
            }
            CouiButton(
                text = stringResource(R.string.theme_preview_action),
                onClick = { onPreview(item, ThemeSelection(selected)) },
                enabled = !busy,
                style = CouiButtonStyle.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MetadataPreview() { ThemeMetadataSummary(ThemeMetadata("Sample", author = "Author")) }

@Preview(showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MetadataDarkPreview() { ThemeMetadataSummary(ThemeMetadata("Sample", type = "tablet")) }

@Preview
@Composable
private fun EditorPreview() { ThemeMetadataEditor(ThemeMetadata("Sample"), {}, {}) }
