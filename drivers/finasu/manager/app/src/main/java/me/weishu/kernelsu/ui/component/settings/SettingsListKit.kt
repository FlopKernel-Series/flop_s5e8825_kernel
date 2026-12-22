package me.weishu.kernelsu.ui.component.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.slider.Slider as CouiSlider
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.coui.CouiListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn as CouiSegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedDropdownItem as CouiSegmentedDropdownItem
import me.weishu.kernelsu.ui.component.coui.SegmentedItemContainer as CouiSegmentedItemContainer
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem as CouiSegmentedListItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem as CouiSegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.SegmentedTextField as CouiSegmentedTextField
import me.weishu.kernelsu.ui.component.material.SegmentedColumn
import me.weishu.kernelsu.ui.component.material.defaultSegmentedColors
import me.weishu.kernelsu.ui.component.material.SegmentedDropdownItem
import me.weishu.kernelsu.ui.component.material.SegmentedItemContainer
import me.weishu.kernelsu.ui.component.material.SegmentedListItem
import me.weishu.kernelsu.ui.component.material.SegmentedSliderItem
import me.weishu.kernelsu.ui.component.material.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.material.SegmentedTextField
import me.weishu.kernelsu.ui.component.material.SliderTrackConfig

private val coui: Boolean
    @Composable get() = LocalUiSkin.current == UiSkin.COUI

/**
 * The settings list vocabulary, dispatched by skin. The Material implementations are used as-is
 * for the M3E skin; the COUI ones render the same rows on the COUI skin.
 */

@Composable
fun SettingsColumn(
    modifier: Modifier = Modifier,
    title: String = "",
    visibleLen: Int = 0,
    content: List<@Composable () -> Unit>,
    couiDividerStartIndent: Dp = CouiPageDefaults.rowPadding,
) {
    if (coui) {
        CouiSegmentedColumn(
            modifier = modifier,
            title = title,
            visibleLen = visibleLen,
            content = content,
            couiDividerStartIndent = couiDividerStartIndent,
        )
    } else {
        SegmentedColumn(modifier = modifier, title = title, visibleLen = visibleLen, content = content)
    }
}

@Composable
fun SettingsColumn(
    modifier: Modifier = Modifier,
    title: String = "",
    content: SettingsColumnScope.() -> Unit,
) {
    val entries = SettingsColumnScope().apply(content).entries
    if (coui) {
        CouiSegmentedColumn(
            modifier = modifier,
            title = title,
            content = entries.filter { it.visible }.map { it.content },
        )
    } else {
        SegmentedColumn(modifier = modifier, title = title) {
            entries.forEach { entry ->
                item(key = entry.key, visible = entry.visible, content = entry.content)
            }
        }
    }
}

class SettingsColumnScope {
    internal data class Entry(
        val key: Any?,
        val visible: Boolean,
        val content: @Composable () -> Unit,
    )

    internal val entries = mutableListOf<Entry>()

    fun item(
        key: Any? = null,
        visible: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        entries.add(Entry(key ?: entries.size, visible, content))
    }
}

@Composable
fun SettingsItem(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    colors: ListItemColors = defaultSegmentedColors(),
    interactionSource: MutableInteractionSource? = null,
    headlineContent: @Composable () -> Unit,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
) {
    if (coui) {
        CouiSegmentedListItem(
            modifier = modifier,
            onClick = onClick,
            onLongClick = onLongClick,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource,
            headlineContent = headlineContent,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
        )
    } else {
        SegmentedListItem(
            modifier = modifier,
            onClick = onClick,
            onLongClick = onLongClick,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource,
            headlineContent = headlineContent,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
        )
    }
}

@Composable
fun SettingsItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ListItemColors = defaultSegmentedColors(),
    interactionSource: MutableInteractionSource? = null,
    headlineContent: @Composable () -> Unit,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    if (coui) {
        CouiSegmentedListItem(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource,
            headlineContent = headlineContent,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            onLongClick = onLongClick,
        )
    } else {
        SegmentedListItem(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource,
            headlineContent = headlineContent,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            onLongClick = onLongClick,
        )
    }
}

@Composable
fun SettingsItem(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ListItemColors = defaultSegmentedColors(),
    interactionSource: MutableInteractionSource? = null,
    headlineContent: @Composable () -> Unit,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    highlightSelected: Boolean = true,
) {
    if (coui) {
        CouiSegmentedListItem(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource,
            headlineContent = headlineContent,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            onLongClick = onLongClick,
            highlightSelected = highlightSelected,
        )
    } else {
        SegmentedListItem(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource,
            headlineContent = headlineContent,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            onLongClick = onLongClick,
        )
    }
}

@Composable
fun SettingsSwitch(
    icon: ImageVector? = null,
    title: String,
    summary: String? = null,
    colors: ListItemColors = defaultSegmentedColors(),
    checked: Boolean,
    enabled: Boolean = true,
    requireStationaryTap: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    if (coui) {
        CouiSegmentedSwitchItem(
            icon = icon,
            title = title,
            summary = summary,
            colors = colors,
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    } else {
        SegmentedSwitchItem(
            icon = icon,
            title = title,
            summary = summary,
            colors = colors,
            checked = checked,
            enabled = enabled,
            requireStationaryTap = requireStationaryTap,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
fun SettingsDropdown(
    icon: ImageVector? = null,
    title: String,
    summary: String? = null,
    items: List<String>,
    colors: ListItemColors = defaultSegmentedColors(),
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
) {
    if (coui) {
        CouiSegmentedDropdownItem(
            icon = icon,
            title = title,
            summary = summary,
            items = items,
            colors = colors,
            enabled = enabled,
            onClick = onClick,
            selectedIndex = selectedIndex,
            onItemSelected = onItemSelected,
        )
    } else {
        SegmentedDropdownItem(
            icon = icon,
            title = title,
            summary = summary,
            items = items,
            colors = colors,
            enabled = enabled,
            onClick = onClick,
            selectedIndex = selectedIndex,
            onItemSelected = onItemSelected,
        )
    }
}

@Composable
fun SettingsRadio(
    title: String,
    summary: String? = null,
    colors: ListItemColors = defaultSegmentedColors(),
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (coui) {
        me.weishu.kernelsu.ui.component.coui.SegmentedRadioItem(
            title = title,
            summary = summary,
            colors = colors,
            selected = selected,
            enabled = enabled,
            onClick = onClick,
        )
    } else {
        me.weishu.kernelsu.ui.component.material.SegmentedRadioItem(
            title = title,
            summary = summary,
            colors = colors,
            selected = selected,
            enabled = enabled,
            onClick = onClick,
        )
    }
}

@Composable
fun SettingsCheckbox(
    title: String,
    summary: String? = null,
    colors: ListItemColors = defaultSegmentedColors(),
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    if (coui) {
        me.weishu.kernelsu.ui.component.coui.SegmentedCheckboxItem(
            title = title,
            summary = summary,
            colors = colors,
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    } else {
        me.weishu.kernelsu.ui.component.material.SegmentedCheckboxItem(
            title = title,
            summary = summary,
            colors = colors,
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
fun SettingsSlider(
    icon: ImageVector? = null,
    title: String,
    summary: String? = null,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: (Float) -> String,
    colors: ListItemColors = defaultSegmentedColors(),
    enabled: Boolean = true,
    discreteSteps: Int = 19,
    onValueChange: ((Float) -> Unit)? = null,
    onValueChangeFinished: (Float) -> Unit,
) {
    if (!coui) {
        SegmentedSliderItem(
            icon = icon,
            title = title,
            summary = summary,
            value = value,
            valueRange = valueRange,
            valueText = valueText,
            colors = colors,
            enabled = enabled,
            discreteSteps = discreteSteps,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
        )
        return
    }
    var localValue by remember(valueRange) { mutableStateOf(value) }
    LaunchedEffect(value) { localValue = value }
    Column(Modifier.fillMaxWidth()) {
        CouiListItem(
            enabled = enabled,
            leadingContent = icon?.let { vector -> { Icon(vector, contentDescription = null) } },
            headlineContent = { Text(title) },
            supportingContent = summary?.let { { Text(it) } },
            trailingContent = { Text(valueText(localValue)) },
        )
        CouiSlider(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            value = localValue,
            onValueChange = {
                localValue = it
                onValueChange?.invoke(it)
            },
            valueRange = valueRange,
            steps = discreteSteps,
            showTickMarks = SliderTrackConfig.isDiscrete,
            enabled = enabled,
            dark = CouiTheme.isDark,
            onValueChangeFinished = { onValueChangeFinished(localValue) },
        )
    }
}

@Composable
fun SettingsItemContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (coui) {
        CouiSegmentedItemContainer(modifier = modifier, content = content)
    } else {
        SegmentedItemContainer(modifier = modifier, content = content)
    }
}

@Composable
fun SettingsTextField(
    modifier: Modifier = Modifier,
    label: String = "",
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    colors: ListItemColors = defaultSegmentedColors(),
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    cursorBrush: Brush = SolidColor(MaterialTheme.colorScheme.primary),
    placeholder: @Composable (() -> Unit)? = { Text("-") },
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
) {
    if (coui) {
        CouiSegmentedTextField(
            modifier = modifier,
            label = label,
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = readOnly,
            colors = colors,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            visualTransformation = visualTransformation,
            onTextLayout = onTextLayout,
            interactionSource = interactionSource,
            cursorBrush = cursorBrush,
            placeholder = placeholder,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            isError = isError,
        )
    } else {
        SegmentedTextField(
            modifier = modifier,
            label = label,
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = readOnly,
            colors = colors,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            visualTransformation = visualTransformation,
            onTextLayout = onTextLayout,
            interactionSource = interactionSource,
            cursorBrush = cursorBrush,
            placeholder = placeholder,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            isError = isError,
        )
    }
}
