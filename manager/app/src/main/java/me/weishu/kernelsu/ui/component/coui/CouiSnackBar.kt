package me.weishu.kernelsu.ui.component.coui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.text.CouiTextKind
import com.itos.coui.theme.CouiTheme

/**
 * The COUI stand-in for a snackbar: one inverted capsule of text over the page, with the action on
 * its trailing edge when the message carries one.
 */
@Composable
internal fun CouiSnackBarHost(
    modifier: Modifier = Modifier,
    hostState: SnackbarHostState,
) {
    val data = hostState.currentSnackbarData
    var message by remember { mutableStateOf("") }
    var actionLabel by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(data) {
        if (data == null) return@LaunchedEffect
        message = data.visuals.message
        actionLabel = data.visuals.actionLabel
    }
    val colors = CouiTheme.colorScheme
    AnimatedVisibility(
        visible = data != null,
        modifier = modifier.fillMaxWidth(),
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 480.dp)
                .clip(CouiPageDefaults.shape)
                .background(colors.onSurface)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = message,
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                color = colors.surface,
                modifier = Modifier.weight(1f),
            )
            actionLabel?.let { label ->
                Text(
                    text = label,
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary),
                    color = colors.controlAccent,
                    modifier = Modifier.clickable { data?.performAction() },
                )
            }
        }
    }
}
