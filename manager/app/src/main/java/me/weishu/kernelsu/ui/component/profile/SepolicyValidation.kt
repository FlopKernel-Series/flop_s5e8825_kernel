package me.weishu.kernelsu.ui.component.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.util.isSepolicyValid

@Composable
internal fun rememberSepolicyValidation(rules: String, visible: Boolean = true): Boolean? {
    var valid by remember(rules, visible) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(rules, visible) {
        if (!visible) return@LaunchedEffect
        delay(120)
        valid = withContext(Dispatchers.IO) { isSepolicyValid(rules) }
    }
    return valid
}
