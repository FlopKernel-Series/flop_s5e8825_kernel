package me.weishu.kernelsu.ui.screen.home

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import me.weishu.kernelsu.data.model.HomeBadge
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.ui.theme.LocalThemePreview

internal data class HomeThemeSettings(
    val statsTopLayout: String,
    val listWorkingCardModeHidden: Boolean,
    val badgeOverride: String?,
)

@Composable
internal fun rememberHomeThemeSettings(): HomeThemeSettings {
    val context = LocalContext.current.applicationContext
    val repository = remember { SettingsRepositoryImpl() }
    val preview = LocalThemePreview.current
    fun read() = HomeThemeSettings(
        statsTopLayout = repository.statsTopLayout,
        listWorkingCardModeHidden = repository.listWorkingCardModeHidden,
        badgeOverride = when (val badge = repository.homeBadge) {
            HomeBadge.Custom -> repository.homeBadgeText.takeIf { it.isNotBlank() }
            else -> badge.label
        },
    )
    var settings by remember { mutableStateOf(read()) }
    DisposableEffect(context) {
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "stats_top_layout" || key == "list_working_card_mode_hidden" ||
                key == "home_badge" || key == "home_badge_text"
            ) settings = read()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return settings.copy(
        statsTopLayout = preview?.statsTopLayout ?: settings.statsTopLayout,
        listWorkingCardModeHidden = preview?.listWorkingCardModeHidden
            ?: settings.listWorkingCardModeHidden,
    )
}
