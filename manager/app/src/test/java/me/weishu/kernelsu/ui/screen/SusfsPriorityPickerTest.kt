package me.weishu.kernelsu.ui.screen

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import me.weishu.kernelsu.data.model.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class SusfsPriorityPickerTest {
    @Test
    fun savedAppsComeFirst() {
        val apps = listOf(
            app("Alpha", "alpha"),
            app("Beta", "beta"),
            app("Zulu", "zulu"),
        )

        assertEquals(
            listOf("zulu", "alpha", "beta"),
            priorityPickerApps(apps, saved = setOf("zulu"), query = "", showSystemApps = false)
                .map { it.packageName },
        )
    }

    @Test
    fun systemAppsAreHiddenUntilRequested() {
        val apps = listOf(app("User", "user"), app("Settings", "settings", system = true))

        assertEquals(
            listOf("user"),
            priorityPickerApps(apps, saved = emptySet(), query = "", showSystemApps = false)
                .map { it.packageName },
        )
        assertEquals(
            listOf("settings", "user"),
            priorityPickerApps(apps, saved = setOf("settings"), query = "", showSystemApps = true)
                .map { it.packageName },
        )
    }

    private fun app(
        label: String,
        packageName: String,
        system: Boolean = false,
    ) = AppInfo(
        label = label,
        packageInfo = PackageInfo().apply {
            this.packageName = packageName
            applicationInfo = ApplicationInfo().apply {
                flags = if (system) ApplicationInfo.FLAG_SYSTEM else 0
            }
        },
        profile = null,
    )
}
