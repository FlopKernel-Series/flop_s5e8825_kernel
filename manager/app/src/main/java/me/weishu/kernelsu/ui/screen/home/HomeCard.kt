package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.material.TonalCard
import me.weishu.kernelsu.ui.coui.cardStep
import me.weishu.kernelsu.ui.theme.ColorMode
import me.weishu.kernelsu.ui.theme.FolkShape
import me.weishu.kernelsu.ui.theme.LocalColorMode
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.wallpaper.WallpaperSurfaceRole
import me.weishu.kernelsu.wallpaper.surface.SurfaceBounds
import me.weishu.kernelsu.wallpaper.surface.SurfaceConfig
import me.weishu.kernelsu.wallpaper.surface.SurfaceId

/** A full-width tonal surface, the one shape every card on the home screen shares. */
@Composable
internal fun HomeCard(
    modifier: Modifier = Modifier,
    containerColor: Color = homeNeutralCardColor(),
    contentColor: Color = contentColorFor(containerColor),
    wallpaperRole: WallpaperSurfaceRole? =
        if (isNeutralCardColor(containerColor)) WallpaperSurfaceRole.Group else null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable () -> Unit,
) {
    TonalCard(
        modifier = modifier,
        containerColor = containerColor,
        contentColor = contentColor,
        wallpaperRole = wallpaperRole,
        shape = homeCardShape(),
        onClick = onClick,
        onLongClick = onLongClick,
        interactionSource = interactionSource,
        navOriginRadius = homeCardCornerRadius(),
        content = content,
    )
}

@Composable
internal fun isCouiHomeSkin(): Boolean = LocalUiSkin.current == UiSkin.COUI

@Composable
internal fun homeNeutralCardColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (isCouiHomeSkin()) {
        cardStep(scheme, isInDarkTheme(), ColorMode.fromValue(LocalColorMode.current).isAmoled)
    } else {
        scheme.surfaceBright
    }
}

@Composable
private fun isNeutralCardColor(color: Color): Boolean =
    color == MaterialTheme.colorScheme.surfaceBright || color == homeNeutralCardColor()

@Composable
private fun homeCardShape(): Shape =
    if (isCouiHomeSkin()) CouiPageDefaults.shape else FolkShape.Corner20

@Composable
private fun homeCardCornerRadius(): Dp =
    if (isCouiHomeSkin()) 24.dp else 20.dp

/**
 * The content colour to use while the enclosing [HomeTileCard] paints a photo behind its content,
 * or null when the card is opaque. Nested rows fall back to the semantic on-surface colours.
 */
internal val LocalHomeTileCardContentColor = staticCompositionLocalOf<Color?> { null }

/**
 * One card of the Focus board: the icon-and-title header, a hairline, then the rows. The action
 * button in the header is the card's only control. When [background] carries an image the card
 * paints it behind the content and drops to white-on-photo colours.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeTileCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconRes: Int? = null,
    action: (@Composable () -> Unit)? = null,
    background: SurfaceConfig? = null,
    onLongClick: (() -> Unit)? = null,
    surfaceId: SurfaceId? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backgroundUri = background?.imageUri?.takeIf { it.isNotEmpty() }
    val photo = rememberSurfacePhoto(backgroundUri)
    // Only drop to the photo palette once the bitmap is actually decoded; until then the card keeps
    // its opaque semantic colours instead of white text over nothing.
    val overImage = background != null && backgroundUri != null && photo.ready
    val photoContentColor = if (overImage) photo.contentColor(background, isInDarkTheme()) else null
    val containerColor = if (overImage) Color.Transparent else homeNeutralCardColor()
    HomeCard(
        modifier = modifier,
        containerColor = containerColor,
        contentColor = photoContentColor ?: contentColorFor(containerColor),
        wallpaperRole = if (overImage) null else WallpaperSurfaceRole.Group,
        onLongClick = onLongClick,
    ) {
        Box(
            modifier = if (surfaceId != null) {
                Modifier.onSizeChanged { SurfaceBounds.report(surfaceId, it.width, it.height) }
            } else {
                Modifier
            },
        ) {
            if (background != null && backgroundUri != null) {
                SurfaceBackgroundImage(
                    photo = photo,
                    surface = background,
                    modifier = Modifier.matchParentSize(),
                )
            }
            CompositionLocalProvider(LocalHomeTileCardContentColor provides photoContentColor) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val headerIconModifier = Modifier.size(32.dp)
                        val headerIconTint = photoContentColor ?: MaterialTheme.colorScheme.primary
                        when {
                            iconRes != null -> Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                modifier = headerIconModifier,
                                tint = headerIconTint,
                            )

                            icon != null -> Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = headerIconModifier,
                                tint = headerIconTint,
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            modifier = Modifier.weight(1f),
                        )
                        if (action != null) {
                            action()
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = photoContentColor?.copy(alpha = 0.3f)
                            ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        content()
                    }
                }
            }
        }
    }
}
