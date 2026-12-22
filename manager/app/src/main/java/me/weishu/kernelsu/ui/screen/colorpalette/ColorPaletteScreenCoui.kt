package me.weishu.kernelsu.ui.screen.colorpalette

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.theme.LocalCouiDarkTheme
import com.itos.coui.segmentbutton.SegmentedControl
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedDropdownItem
import me.weishu.kernelsu.ui.component.coui.SegmentedRadioItem
import me.weishu.kernelsu.ui.component.coui.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton as CouiTopBarBackButton
import me.weishu.kernelsu.ui.theme.ColorMode
import me.weishu.kernelsu.ui.theme.keyColorOptions

private class CouiThemeModeChoice(
    val mode: ColorMode,
    @StringRes val labelRes: Int,
)

private val themeModeChoices = listOf(
    CouiThemeModeChoice(ColorMode.LIGHT, R.string.settings_theme_mode_light),
    CouiThemeModeChoice(ColorMode.DARK, R.string.settings_theme_mode_dark),
    CouiThemeModeChoice(ColorMode.SYSTEM, R.string.settings_theme_mode_system),
)

@Composable
fun ColorPaletteScreenCoui(
    state: ColorPaletteUiState,
    actions: ColorPaletteScreenActions,
) {
    val currentColorMode = state.currentColorMode
    val activeMode = if (currentColorMode.isAmoled) ColorMode.DARK else currentColorMode
    val monet = state.uiState.keyColor != 0

    val onSelectMode: (ColorMode) -> Unit = { mode ->
        val keepAmoled = mode == ColorMode.DARK && currentColorMode.isAmoled
        actions.onSetColorMode(if (keepAmoled) ColorMode.DARK_AMOLED else mode)
    }

    ManagerPageScaffold(
        title = stringResource(R.string.settings_theme),
        navigationIcon = { CouiTopBarBackButton(onClick = actions.onBack) },
    ) { contentModifier ->
        Column(modifier = contentModifier) {
            ThemeModeSegmentedControl(
                activeMode = activeMode,
                onSelect = onSelectMode,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                title = stringResource(R.string.settings_theme_options),
            ) {
                item {
                    SegmentedSwitchItem(
                        icon = Icons.Rounded.Wallpaper,
                        title = stringResource(R.string.settings_monet),
                        checked = monet,
                        onCheckedChange = { enabled ->
                            actions.onSetKeyColor(
                                if (enabled) {
                                    keyColorOptions.first { it.labelRes == R.string.color_blue }.argb
                                } else {
                                    0
                                }
                            )
                        },
                    )
                }
                item(visible = monet) {
                    SegmentedDropdownItem(
                        icon = Icons.Rounded.Colorize,
                        title = stringResource(R.string.settings_key_color),
                        items = keyColorOptions.map { stringResource(it.labelRes) },
                        selectedIndex = keyColorOptions.indexOfFirst { it.argb == state.uiState.keyColor }
                            .coerceAtLeast(0),
                        onItemSelected = { index ->
                            keyColorOptions.getOrNull(index)?.let { actions.onSetKeyColor(it.argb) }
                        },
                    )
                }
                item(visible = monet) {
                    val styles = PaletteStyle.entries
                    SegmentedDropdownItem(
                        icon = Icons.Rounded.Style,
                        title = stringResource(R.string.settings_color_style),
                        items = styles.map { it.name },
                        selectedIndex = styles.indexOf(state.currentPaletteStyle).coerceAtLeast(0),
                        onItemSelected = { index ->
                            styles.getOrNull(index)?.let { actions.onSetColorStyle(it.name) }
                        },
                    )
                }
                item(visible = monet) {
                    val specs = ColorSpec.SpecVersion.entries
                    SegmentedDropdownItem(
                        icon = Icons.Rounded.DesignServices,
                        title = stringResource(R.string.settings_color_spec),
                        items = specs.map { spec ->
                            when (spec) {
                                ColorSpec.SpecVersion.SPEC_2021 -> stringResource(R.string.color_standard_md3_2021)
                                ColorSpec.SpecVersion.SPEC_2025 -> stringResource(R.string.color_standard_m3e_2025)
                            }
                        },
                        selectedIndex = specs.indexOf(state.currentColorSpec).coerceAtLeast(0),
                        onItemSelected = { index ->
                            specs.getOrNull(index)?.let { actions.onSetColorSpec(it.name) }
                        },
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp
                )
            )
        }
    }
}

@Composable
private fun ThemeModeSegmentedControl(
    activeMode: ColorMode,
    onSelect: (ColorMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedControl(
        modifier = modifier.fillMaxWidth(),
        labels = themeModeChoices.map { stringResource(it.labelRes) },
        selectedIndex = themeModeChoices.indexOfFirst { it.mode == activeMode }.coerceAtLeast(0),
        onSelected = { index ->
            themeModeChoices.getOrNull(index)?.let { onSelect(it.mode) }
        },
        dark = LocalCouiDarkTheme.current == true,
    )
}
