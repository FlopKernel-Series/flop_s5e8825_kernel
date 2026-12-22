package me.weishu.kernelsu.ui.component.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.theme.FolkType
import me.weishu.kernelsu.wallpaper.LocalFolkWallpaperTokens

@Composable
internal fun FirstRunGuideCoui(
    currentPage: Int,
    previous: (() -> Unit)?,
    next: () -> Unit,
    onDismiss: () -> Unit,
    picker: @Composable () -> Unit,
) {
    val isLast = currentPage == GuidePageCount - 1
    val backdrop = rememberCouiWindowBackdrop()

    val nextLabel = stringResource(if (isLast) R.string.guide_start else R.string.guide_next)
    val prevLabel = stringResource(R.string.guide_prev)
    val skipLabel = stringResource(R.string.guide_skip)

    CompositionLocalProvider(LocalFolkWallpaperTokens provides null) {
        CouiDialog(
            visible = true,
            onDismissRequest = previous ?: onDismiss,
            title = null,
            message = null,
            actionRows = listOf(
                buildList {
                    if (previous != null) {
                        add(
                            CouiDialogAction(
                                text = prevLabel,
                                onClick = previous,
                                style = CouiButtonStyle.Secondary,
                            )
                        )
                    }
                    add(
                        CouiDialogAction(
                            text = skipLabel,
                            onClick = onDismiss,
                            style = CouiButtonStyle.Secondary,
                        )
                    )
                    add(
                        CouiDialogAction(
                            text = nextLabel,
                            onClick = next,
                            style = CouiButtonStyle.Primary,
                        )
                    )
                },
            ),
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = false,
            ),
            backdrop = backdrop,
            material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
                CouiDialogDefaults.material(CouiTheme.isDark)
            } else {
                null
            },
        ) {
            GuideContentCoui(currentPage, picker)
        }
    }
}

@Composable
private fun GuideContentCoui(currentPage: Int, picker: @Composable () -> Unit) {
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    AnimatedContent(
        targetState = currentPage,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 20.dp)
            .heightIn(max = 380.dp)
            .verticalScroll(rememberScrollState()),
        transitionSpec = {
            val forward = targetState > initialState
            (slideInHorizontally(slide) { width ->
                if (forward) width else -width
            } + fadeIn(fade)).togetherWith(
                slideOutHorizontally(slide) { width ->
                    if (forward) -width else width
                } + fadeOut(fade),
            )
        },
        label = "guide-page",
    ) { page ->
        when (page) {
            SkinPickerPage -> picker()
            0 -> GuidePageCoui(
                page = page,
                title = stringResource(R.string.guide_welcome_title),
                description = stringResource(R.string.guide_welcome_desc),
                icon = { GuideIconCoui(Icons.Outlined.AutoAwesome) },
            )

            1 -> GuidePageCoui(
                page = page,
                title = stringResource(R.string.guide_repo_title),
                description = stringResource(R.string.guide_repo_desc),
                icon = { GuideIconCoui(painterResource(R.drawable.github)) },
            ) {
                LinkBlockCoui(
                    url = stringResource(R.string.guide_repo_url),
                    action = stringResource(R.string.guide_repo_action),
                )
            }

            2 -> GuidePageCoui(
                page = page,
                title = stringResource(R.string.guide_features_title),
                description = stringResource(R.string.guide_features_desc),
                icon = { GuideIconCoui(Icons.Outlined.Extension) },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FeatureRowCoui(stringResource(R.string.guide_feature_zygisk))
                    FeatureRowCoui(stringResource(R.string.guide_feature_sui))
                    FeatureRowCoui(stringResource(R.string.guide_feature_nomount))
                    FeatureRowCoui(stringResource(R.string.guide_feature_mount))
                }
            }

            else -> GuidePageCoui(
                page = page,
                title = stringResource(R.string.guide_docs_title),
                description = stringResource(R.string.guide_docs_desc),
                icon = { GuideIconCoui(Icons.AutoMirrored.Outlined.MenuBook) },
            ) {
                LinkBlockCoui(
                    url = stringResource(R.string.home_learn_finasu_url),
                    action = stringResource(R.string.guide_docs_action),
                )
            }
        }
    }
}

@Composable
private fun GuidePageCoui(
    page: Int,
    title: String,
    description: String,
    icon: @Composable () -> Unit,
    content: (@Composable () -> Unit)? = null,
) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(colors.card, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides CouiTheme.colorScheme.controlAccent,
                content = icon,
            )
        }
        Text(
            text = title,
            modifier = Modifier.padding(top = 16.dp),
            style = FolkType.Title.copy(
                fontSize = 19.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.title,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            modifier = Modifier.padding(top = 8.dp),
            style = FolkType.Summary,
            color = colors.summary,
            textAlign = TextAlign.Center,
        )
        content?.let {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            ) {
                it()
            }
        }
        Spacer(Modifier.height(16.dp))
        PageIndicatorCoui(currentPage = page, modifier = Modifier.padding(bottom = 12.dp))
    }
}

@Composable
private fun GuideIconCoui(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        modifier = Modifier.size(32.dp),
    )
}

@Composable
private fun GuideIconCoui(painter: Painter) {
    Icon(
        painter = painter,
        contentDescription = null,
        modifier = Modifier.size(32.dp),
    )
}

@Composable
private fun FeatureRowCoui(text: String) {
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = CouiTheme.colorScheme.controlAccent,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = FolkType.Summary,
            color = colors.title,
        )
    }
}

@Composable
private fun LinkBlockCoui(url: String, action: String) {
    val uriHandler = LocalUriHandler.current
    val target = if (url.startsWith("https://")) url else "https://$url"

    SegmentedColumn {
        item {
            SegmentedListItem(
                onClick = { uriHandler.openUri(target) },
                headlineContent = {
                    Text(
                        text = url,
                        style = FolkType.Machine,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingContent = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = action,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun PageIndicatorCoui(currentPage: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(GuidePageCount) { page ->
            val selected = page == currentPage
            Box(
                Modifier
                    .size(if (selected) 8.dp else 6.dp)
                    .background(
                        color = if (selected) {
                            CouiTheme.colorScheme.controlAccent
                        } else {
                            CouiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        },
                        shape = CircleShape,
                    ),
            )
        }
    }
}
