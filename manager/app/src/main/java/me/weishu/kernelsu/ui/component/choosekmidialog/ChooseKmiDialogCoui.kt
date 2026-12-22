package me.weishu.kernelsu.ui.component.choosekmidialog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiSingleChoiceItem
import com.itos.coui.dialog.SingleChoiceDialog
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.util.getCurrentKmi
import me.weishu.kernelsu.ui.util.getSupportedKmis

@Composable
fun ChooseKmiDialogCoui(
    show: Boolean,
    onDismissRequest: () -> Unit,
    onSelected: (String?) -> Unit,
) {
    if (!show) return

    val supportedKmis by produceState(initialValue = emptyList()) {
        value = getSupportedKmis()
    }
    val currentKmi by produceState(initialValue = "") {
        value = getCurrentKmi()
    }
    var selectedKmi by remember { mutableStateOf("") }

    LaunchedEffect(show, currentKmi, supportedKmis) {
        if (!show || selectedKmi in supportedKmis) return@LaunchedEffect
        selectedKmi = when {
            currentKmi in supportedKmis -> currentKmi
            else -> supportedKmis.firstOrNull().orEmpty()
        }
    }

    if (supportedKmis.isEmpty()) return

    val currentLabel = stringResource(R.string.current_device_kmi)

    SingleChoiceDialog(
        visible = true,
        title = stringResource(R.string.select_kmi),
        items = supportedKmis.map { kmi ->
            CouiSingleChoiceItem(
                value = kmi,
                text = if (kmi == currentKmi) "$kmi ($currentLabel)" else kmi,
            )
        },
        selectedValue = selectedKmi,
        onItemSelected = { selectedKmi = it },
        onDismissRequest = onDismissRequest,
        actionRows = listOf(
            listOf(
                CouiDialogAction(stringResource(android.R.string.cancel), onDismissRequest),
                CouiDialogAction(
                    text = stringResource(R.string.confirm),
                    onClick = {
                        onSelected(selectedKmi)
                        onDismissRequest()
                    },
                    enabled = supportedKmis.contains(selectedKmi),
                ),
            ),
        ),
        dark = CouiTheme.isDark,
    )
}
