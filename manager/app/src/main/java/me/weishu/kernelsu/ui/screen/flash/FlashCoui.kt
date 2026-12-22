package me.weishu.kernelsu.ui.screen.flash

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.KeyEventBlocker
import me.weishu.kernelsu.ui.component.coui.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.coui.ManagerFloatingActionButton
import me.weishu.kernelsu.ui.component.coui.ManagerTopAppBar
import me.weishu.kernelsu.ui.component.coui.ManagerTopBarButton
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.theme.FolkType

@Composable
internal fun FlashScreenCoui(
    state: FlashUiState,
    actions: FlashScreenActions,
    snackBarHost: SnackbarHostState,
) {
    val scrollState = rememberScrollState()
    val colors = CouiPageDefaults.themeColors(CouiTheme.isDark)
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
            WindowInsets.captionBar.asPaddingValues().calculateBottomPadding()

    if (state.showJailbreakWarning) {
        JailbreakFlashWarningDialog(
            onConfirm = actions.onConfirmJailbreakWarning,
            onDismiss = actions.onDismissJailbreakWarning,
        )
    }

    val title = stringResource(
        when (state.flashingStatus) {
            FlashingStatus.FLASHING -> R.string.flashing
            FlashingStatus.SUCCESS -> R.string.flash_success
            FlashingStatus.FAILED -> R.string.flash_failed
        }
    )

    ExpressiveScaffold(
        topBar = {
            ManagerTopAppBar(
                title = title,
                navigationIcon = { TopBarBackButton(onClick = actions.onBack) },
                actions = {
                    ManagerTopBarButton(onClick = actions.onSaveLog) {
                        Icon(Icons.Filled.Save, stringResource(R.string.save_log))
                    }
                },
                windowInsets = insets,
            )
        },
        snackbarHost = { SnackBarHost(hostState = snackBarHost, modifier = Modifier.safeDrawingPadding()) },
        floatingActionButton = {
            if (state.flashingStatus == FlashingStatus.SUCCESS) {
                val isRebootAction = state.showRebootAction
                ManagerFloatingActionButton(
                    onClick = {
                        if (!state.actionInProgress) {
                            if (isRebootAction) actions.onReboot() else actions.onClose()
                        }
                    },
                    expanded = !state.actionInProgress,
                    icon = {
                        if (state.actionInProgress) {
                            CircularWavyProgressIndicator(modifier = Modifier.size(24.dp))
                        } else if (isRebootAction) {
                            Icon(Icons.Filled.Refresh, null)
                        } else {
                            Icon(Icons.Filled.Close, null)
                        }
                    },
                    label = stringResource(if (isRebootAction) state.rebootLabelRes else R.string.close),
                    modifier = Modifier.padding(bottom = bottomInset),
                )
            }
        },
        contentWindowInsets = insets,
    ) { innerPadding ->
        KeyEventBlocker {
            it.key == Key.VolumeDown || it.key == Key.VolumeUp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState),
        ) {
            LaunchedEffect(state.text) {
                scrollState.animateScrollTo(scrollState.maxValue)
            }
            Spacer(Modifier.height(12.dp))
            SelectionContainer {
                Text(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    text = state.text,
                    style = FolkType.Machine,
                    fontFamily = FontFamily.Monospace,
                    color = colors.title,
                )
            }
            Spacer(Modifier.height(16.dp + 54.dp + bottomInset))
        }
    }
}
