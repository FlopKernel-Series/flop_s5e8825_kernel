package me.weishu.kernelsu.ui.component.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin

@Composable
internal fun GuideSkinPicker(selected: String, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            stringResource(R.string.guide_skin_title),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (skin in listOf(UiSkin.MATERIAL, UiSkin.COUI)) {
                val coui = skin == UiSkin.COUI
                val checked = selected == skin
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                        .background(if (checked) colors.primary.copy(alpha = 0.12f) else colors.surfaceContainerLow)
                        .selectable(checked, role = Role.RadioButton) { onSelect(skin) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SkinPreview(coui)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (coui) stringResource(R.string.settings_ui_skin_coui) else "M3E",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                        )
                        Text(
                            stringResource(if (coui) R.string.guide_skin_coui else R.string.guide_skin_m3e),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    RadioButton(selected = checked, onClick = null)
                }
            }
        }
        Text(
            stringResource(R.string.guide_skin_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SkinPreview(coui: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.width(46.dp).clip(RoundedCornerShape(9.dp)).background(colors.surface).padding(top = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.padding(start = 5.dp).width(if (coui) 18.dp else 25.dp)
                .height(4.dp).background(colors.primary, CircleShape),
        )
        Column(
            Modifier.padding(horizontal = 4.dp).clip(RoundedCornerShape(5.dp)),
            verticalArrangement = Arrangement.spacedBy(if (coui) 1.dp else 3.dp),
        ) {
            repeat(3) {
                Box(
                    Modifier.fillMaxWidth().height(8.dp)
                        .background(colors.onSurface.copy(alpha = 0.16f), if (coui) RectangleShape else CircleShape),
                )
            }
        }
        Box(
            Modifier.padding(horizontal = if (coui) 6.dp else 0.dp, vertical = if (coui) 3.dp else 0.dp)
                .fillMaxWidth().height(if (coui) 8.dp else 10.dp)
                .background(colors.primary, if (coui) CircleShape else RectangleShape),
        )
    }
}
