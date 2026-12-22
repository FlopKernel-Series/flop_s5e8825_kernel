package me.weishu.kernelsu.ui.screen

import android.content.pm.ApplicationInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.model.AppInfo
import me.weishu.kernelsu.ui.util.RootShell
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel

internal suspend fun susfsAppPathApps(existing: Set<String>): List<AppInfo> {
    val loader = SuperUserViewModel()
    loader.fetchAppList()
    loader.uiState.value.error?.let { throw it }
    val installed = withContext(Dispatchers.IO) {
        val output = mutableListOf<String>()
        val shell = RootShell.awaitRoot()
        val result = shell.newJob()
            .add("find /data/media/0/Android/data -mindepth 1 -maxdepth 1 -type d")
            .to(output)
            .exec()
        check(result.isSuccess) { "Unable to read app data directories" }
        output.map { it.trim().trimEnd('/').substringAfterLast('/') }
            .filter(String::isNotEmpty)
            .toSet()
    }
    return SuperUserViewModel.apps.asSequence()
        .filter { !it.special && it.packageInfo.applicationInfo != null }
        .filter { ((it.packageInfo.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) == 0 }
        .filter { it.packageName in installed && it.packageName !in existing }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
        .toList()
}
