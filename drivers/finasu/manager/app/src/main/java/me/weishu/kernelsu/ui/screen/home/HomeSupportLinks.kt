package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.SupportLinksStyle
import me.weishu.kernelsu.ui.component.material.LocalWallpaperSupportingColor
import me.weishu.kernelsu.ui.component.material.folkPressScale
import me.weishu.kernelsu.ui.theme.FolkType

/**
 * The bottom card of the home screen. [LocalSupportLinksStyle] selects one of several shapes: an
 * introduction to FinaSU, the upstream KernelSU pair, a user-authored card, or nothing at all. Each
 * shape is its own composable so adding a new one touches this dispatcher and [SupportLinksStyle]
 * only.
 */
@Composable
internal fun SupportLinks(
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isCouiHomeSkin()) {
        SupportLinksCoui(onOpenUrl = onOpenUrl, modifier = modifier)
        return
    }
    when (LocalSupportLinksStyle.current) {
        SupportLinksStyle.HIDDEN -> Unit
        SupportLinksStyle.LEGACY -> LegacySupportLinks(onOpenUrl = onOpenUrl, modifier = modifier)
        SupportLinksStyle.CUSTOM -> CustomSupportLinks(onOpenUrl = onOpenUrl, modifier = modifier)
        else -> LearnFinaSuCard(onOpenUrl = onOpenUrl, modifier = modifier)
    }
}

/** COUI shows each entry as a title-only row with a chevron; the subtitle is an M3E detail. */
@Composable
private fun SupportLinksCoui(
    onOpenUrl: (String) -> Unit,
    modifier: Modifier,
) {
    val style = LocalSupportLinksStyle.current
    if (style == SupportLinksStyle.HIDDEN) return
    val custom = LocalSupportLinksCustom.current
    val learnMoreUrl = stringResource(R.string.home_learn_kernelsu_url)
    val finaSuUrl = stringResource(R.string.home_learn_finasu_url)
    val rows = when (style) {
        SupportLinksStyle.LEGACY -> listOf(
            stringResource(R.string.home_support_title) to { onOpenUrl("https://patreon.com/weishu") },
            stringResource(R.string.home_learn_kernelsu) to { onOpenUrl(learnMoreUrl) },
        )

        SupportLinksStyle.CUSTOM -> if (custom.title.isNotBlank() && custom.url.isNotBlank()) {
            listOf(custom.title to { onOpenUrl(custom.url) })
        } else {
            emptyList()
        }

        else -> listOf(stringResource(R.string.home_learn_finasu) to { onOpenUrl(finaSuUrl) })
    }
    if (rows.isEmpty()) return

    HomeCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, (title, onClick) ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = CouiPageDefaults.dividerHeight,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                SupportLinkRowCoui(title = title, onClick = onClick)
            }
        }
    }
}

@Composable
private fun SupportLinkRowCoui(
    title: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val supportingColor = LocalWallpaperSupportingColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .folkPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = FolkType.Title,
            color = supportingColor ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Icon(
            painter = painterResource(R.drawable.manager_coui_next),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = supportingColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The user-authored card. It draws nothing while any of the three fields is blank, so an
 * unfinished configuration degrades to [SupportLinksStyle.HIDDEN] rather than a broken row.
 */
@Composable
private fun CustomSupportLinks(
    onOpenUrl: (String) -> Unit,
    modifier: Modifier,
) {
    val custom = LocalSupportLinksCustom.current
    if (!custom.isRenderable) return

    HomeCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SupportLinkRow(
                icon = Icons.Outlined.Info,
                title = custom.title,
                subtitle = custom.subtitle,
                onClick = { onOpenUrl(custom.url) },
            )
        }
    }
}

/** The upstream KernelSU pair: a donation row and a KernelSU documentation row. */
@Composable
private fun LegacySupportLinks(
    onOpenUrl: (String) -> Unit,
    modifier: Modifier,
) {
    val learnMoreUrl = stringResource(R.string.home_learn_kernelsu_url)

    HomeCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SupportLinkRow(
                icon = Icons.Filled.VolunteerActivism,
                title = stringResource(R.string.home_support_title),
                subtitle = stringResource(R.string.home_support_content),
                onClick = { onOpenUrl("https://patreon.com/weishu") },
            )
            SupportLinkRow(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = stringResource(R.string.home_learn_kernelsu),
                subtitle = stringResource(R.string.home_click_to_learn_kernelsu),
                onClick = { onOpenUrl(learnMoreUrl) },
            )
        }
    }
}

/** A single row that opens the FinaSU website. */
@Composable
private fun LearnFinaSuCard(
    onOpenUrl: (String) -> Unit,
    modifier: Modifier,
) {
    val learnMoreUrl = stringResource(R.string.home_learn_finasu_url)

    HomeCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SupportLinkRow(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.home_learn_finasu),
                subtitle = stringResource(R.string.home_click_to_learn_finasu),
                onClick = { onOpenUrl(learnMoreUrl) },
            )
        }
    }
}

@Composable
private fun SupportLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    // On wallpaper the card material carries its own supporting colour, tuned against the
    // translucent fill; off it we keep the semantic greys.
    val supportingColor = LocalWallpaperSupportingColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .folkPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            modifier = Modifier.size(20.dp),
            tint = supportingColor ?: MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = FolkType.Summary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = FolkType.Caption,
                color = supportingColor ?: MaterialTheme.colorScheme.outline
            )
        }
        Spacer(Modifier.width(12.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = supportingColor ?: MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
