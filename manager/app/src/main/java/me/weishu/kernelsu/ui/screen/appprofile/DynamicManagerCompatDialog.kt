package me.weishu.kernelsu.ui.screen.appprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.textfield.UnderlinedTextField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.coui.rememberCouiTextStyle
import me.weishu.kernelsu.ui.component.material.FolkAlertDialog
import me.weishu.kernelsu.ui.component.material.FolkTextButton
import me.weishu.kernelsu.ui.util.KsuCli
import org.json.JSONObject

internal data class VersionDraft(val uapi: String = "", val version: String = "", val full: String = "") {
    val validNumbers get() = valid(uapi) && valid(version)
    val validFull get() = full.toByteArray().size <= 63 && full.none { it == '\u0000' || it == '\r' || it == '\n' }

    private fun valid(s: String) = s.isEmpty() || (s.all { it in '0'..'9' } && s.toUIntOrNull()?.let { it > 0u } == true)

    fun json(): JSONObject = JSONObject().put("uapi", uapi.ifEmpty { "0" }.toLong())
        .put("version", version.ifEmpty { "0" }.toLong()).put("full", full)
}

private fun JSONObject.fields() = VersionDraft(
    getLong("uapi").takeUnless { it == 0L }?.toString().orEmpty(),
    getLong("version").takeUnless { it == 0L }?.toString().orEmpty(),
    getString("full"),
)

private data class Versions(val revision: Long, val values: VersionDraft, val defaults: VersionDraft)

@Composable
internal fun dynamicCompatEditor(uid: Int): Pair<String, () -> Unit>? {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf<Versions?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val visible = remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(VersionDraft()) }

    suspend fun request(update: JSONObject? = null) {
        error = null
        try {
            val response = KsuCli.dynamicCompat(uid, update) ?: return
            current = Versions(response.getLong("revision"), response.getJSONObject("values").fields(), response.getJSONObject("defaults").fields())
            visible.value = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: e.javaClass.simpleName
        } finally {
            saving = false
        }
    }
    LaunchedEffect(attempt) { request() }
    val data = current ?: return error?.let { "${stringResource(R.string.network_retry)} · $it" to { attempt += 1 } }
    val code = stringResource(R.string.dynamic_compat_code)
    val custom = stringResource(R.string.dynamic_compat_custom)
    val summary = listOfNotNull(
        data.values.uapi.takeIf { it.isNotEmpty() }?.let { "UAPI $it" },
        data.values.version.takeIf { it.isNotEmpty() }?.let { "$code $it" },
        custom.takeIf { data.values.full.isNotEmpty() },
    ).joinToString(" · ").ifEmpty { stringResource(R.string.profile_default) }
    val coui = LocalUiSkin.current == UiSkin.COUI
    val title = stringResource(R.string.dynamic_compat)
    val enabled = !saving && draft != data.values && draft.validNumbers && draft.validFull
    val resetLabel = stringResource(R.string.profile_restore_default)
    val canReset = !saving && draft != VersionDraft()
    val reset = { draft = VersionDraft() }
    val dismiss = {
        if (!saving) {
            visible.value = false
            if (error != null) attempt += 1
        }
    }
    val save: () -> Unit = {
        if (enabled && !saving) {
            saving = true
            val update = JSONObject().put("revision", data.revision).put("values", draft.json())
            scope.launch { request(update) }
        }
    }
    val content: @Composable () -> Unit = {
        Column(
            if (coui) {
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 16.dp)
            } else {
                Modifier.fillMaxWidth()
            },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.dynamic_compat_hint))
            @Composable
            fun field(label: String, value: String, hint: String, change: (String) -> Unit) {
                if (coui) {
                    UnderlinedTextField(value = value, onValueChange = change, title = label, placeholder = hint,
                        modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 1, clearable = false)
                } else {
                    OutlinedTextField(value, change, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true,
                        label = { Text(label) }, placeholder = { Text(hint) })
                }
            }
            field("UAPI", draft.uapi, data.defaults.uapi) { if (!saving) draft = draft.copy(uapi = it) }
            field(code, draft.version, data.defaults.version) { if (!saving) draft = draft.copy(version = it) }
            field(stringResource(R.string.dynamic_compat_full), draft.full, data.defaults.full) { if (!saving) draft = draft.copy(full = it) }
            val message = when {
                !draft.validNumbers -> stringResource(R.string.dynamic_compat_number)
                !draft.validFull -> stringResource(R.string.dynamic_compat_length)
                else -> error
            }
            if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
        }
    }
    if (coui) {
        BottomSheet(
            visible = visible,
            onDismissRequest = dismiss,
            titleContent = {
                Text(
                    text = title,
                    style = rememberCouiTextStyle(CouiTextKind.SheetTitle),
                    modifier = Modifier.padding(top = 8.dp),
                )
            },
            leadingButton = CouiSheetButton(
                onClick = reset,
                label = resetLabel,
                enabled = canReset,
            ),
            trailingButton = CouiSheetButton(
                onClick = save,
                label = stringResource(R.string.profile_save),
                enabled = enabled,
            ),
        ) { content() }
    } else if (visible.value) {
        FolkAlertDialog(
            title = title,
            onDismissRequest = dismiss,
            confirmText = stringResource(R.string.profile_save),
            onConfirm = save,
            confirmEnabled = enabled,
            busy = saving,
            dismissText = stringResource(R.string.profile_cancel),
            content = {
                content()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    FolkTextButton(onClick = reset, enabled = canReset) { Text(resetLabel) }
                }
            },
        )
    }
    return summary to { draft = data.values; error = null; visible.value = true }
}
