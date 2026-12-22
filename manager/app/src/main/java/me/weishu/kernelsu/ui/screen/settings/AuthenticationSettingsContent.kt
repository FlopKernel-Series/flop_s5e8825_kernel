package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.security.SecurityTarget
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.component.security.BiometricAuthenticator
import me.weishu.kernelsu.ui.component.security.LocalAppAuthenticator
import me.weishu.kernelsu.ui.component.settings.SettingsColumn
import me.weishu.kernelsu.ui.component.settings.SettingsSwitch

/** One fingerprint switch gates the confirmation required by the actions below it. */
@Composable
fun AuthenticationSettingsContent() {
    val repository = ksuApp.securityRepository
    val state by repository.state.collectAsStateWithLifecycle()
    val authenticator = LocalAppAuthenticator.current
    val scope = rememberCoroutineScope()
    var writing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(repository) { repository.initialize() }

    val supported = remember { BiometricAuthenticator.isSupported(ksuApp) }
    val editable = state.loaded && !state.storageError && !writing

    fun write(block: suspend () -> Boolean) {
        if (writing) return
        writing = true
        failed = false
        scope.launch {
            try {
                if (!block()) failed = true
            } finally {
                writing = false
            }
        }
    }

    SettingsColumn(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
        content = listOf {
            SettingsSwitch(
                title = stringResource(R.string.security_biometric_title),
                summary = when {
                    !supported -> stringResource(R.string.security_biometric_unavailable)
                    failed -> stringResource(R.string.security_storage_error)
                    else -> stringResource(R.string.security_biometric_summary)
                },
                checked = state.config.enabled,
                enabled = editable && supported,
                onCheckedChange = { enabled -> write { authenticator.setEnabled(enabled) } },
            )
        },
    )

    if (state.config.enabled) {
        SettingsColumn(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
            title = stringResource(R.string.security_targets_section),
            content = SecurityTarget.entries.map { target ->
                {
                    SettingsSwitch(
                        title = stringResource(target.titleRes),
                        summary = if (failed) stringResource(R.string.security_storage_error) else null,
                        checked = state.config.isProtected(target),
                        enabled = editable,
                        onCheckedChange = { wanted ->
                            write { authenticator.setTargetProtected(target, wanted) }
                        },
                    )
                }
            },
        )
    }
}
