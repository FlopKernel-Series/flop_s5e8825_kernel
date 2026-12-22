package me.weishu.kernelsu.wallpaper

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import me.weishu.kernelsu.ksuApp
import com.materialkolor.PaletteStyle
import me.weishu.kernelsu.data.model.HomeLayoutStyle
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.data.repository.SettingsRepository
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.ui.theme.ColorMode
import org.json.JSONObject

/** Protocol names map onto the existing settings repository; no second settings store. */
internal object ThemeSettingsMapping {
    internal const val KEY_COLOR = "finasu_keyColor"
    internal const val LEGACY_KEY_COLOR = "folksu_keyColor"

    // The interface a theme was designed for. Themes without it, and tokens this build does not
    // know, fall back to the app default rather than forcing the other skin on the user.
    internal const val KEY_UI_STYLE = "uiStyle"
    internal const val UI_STYLE_MATERIAL = "material"
    internal const val UI_STYLE_NATIVE = "native"

    // Applied to old/config-only themes. Language is intentionally absent: a missing language
    // field keeps the user's locale, while an explicit empty field resets it.
    val importDefaults: Map<String, Any> = mapOf(
        "customColor" to "indigo", "homeLayoutStyle" to HomeLayoutStyle.CIRCLE, "statsTopLayout" to "list",
        "nightModeEnabled" to true, "nightModeFollowSys" to true, "useSystemDynamicColor" to true,
        "colorGenerationMode" to "classic", "colorStandard" to "MD3_2021",
        "colorStyle" to "TONAL_SPOT", "colorContrast" to "STANDARD",
        "isListWorkingCardModeHidden" to false,
    )

    val colors = linkedMapOf(
        "indigo" to 0xFF4355B9, "blue" to 0xFF0061A4, "light_blue" to 0xFF006493,
        "cyan" to 0xFF006876, "teal" to 0xFF006A60, "green" to 0xFF006E1A,
        "light_green" to 0xFF006C48, "lime" to 0xFF5B6300, "yellow" to 0xFF695F00,
        "amber" to 0xFF785900, "orange" to 0xFF8B5000, "deep_orange" to 0xFFB02F00,
        "red" to 0xFFBB1614, "pink" to 0xFFBC004B, "purple" to 0xFF9A25AE,
        "deep_purple" to 0xFF6F43C0, "brown" to 0xFF9A4522, "blue_grey" to 0xFF00668A,
        "sakura" to 0xFF9B404F, "ink_wash" to 0xFF424242,
    ).mapValues { it.value.toInt() }
    val styles = PaletteStyle.entries.associateBy { style ->
        style.name.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()
    }

    fun write(json: JSONObject, repo: SettingsRepository = SettingsRepositoryImpl()) {
        writeColors(json, repo)
        writeInterface(json, repo)
        writeLanguage(json)
    }

    fun writeColors(json: JSONObject, repo: SettingsRepository = SettingsRepositoryImpl()) {
        val color = colors.entries.firstOrNull { it.value == repo.keyColor }?.key
        json.put("customColor", color ?: "indigo")
        // Arbitrary FinaSU seeds have no FP catalog token. Keep the exact value in an extension.
        json.put(KEY_COLOR, repo.keyColor)
        json.put("useSystemDynamicColor", repo.useSystemDynamicColor)
        json.put("colorGenerationMode", repo.colorGenerationMode)
        json.put("colorStandard", if (repo.colorSpec == "SPEC_2025") "M3E_2025" else "MD3_2021")
        json.put("colorStyle", styles.entries.firstOrNull { it.value.name == repo.colorStyle }?.key ?: "TONAL_SPOT")
        json.put("colorContrast", repo.colorContrast)
    }

    fun writeInterface(json: JSONObject, repo: SettingsRepository = SettingsRepositoryImpl()) {
        val mode = ColorMode.fromValue(repo.themeMode)
        json.put("nightModeEnabled", mode.isDark)
        json.put("nightModeFollowSys", mode.isSystem)
        json.put("statsTopLayout", repo.statsTopLayout)
        json.put("isListWorkingCardModeHidden", repo.listWorkingCardModeHidden)
        json.put(KEY_UI_STYLE, if (repo.uiSkin == UiSkin.COUI) UI_STYLE_NATIVE else UI_STYLE_MATERIAL)
    }

    fun writeLanguage(json: JSONObject) {
        json.put("appLanguage", if (Build.VERSION.SDK_INT >= 33)
            ksuApp.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
            else ksuApp.getSharedPreferences("settings", 0).getString("fpt_app_language", ""))
    }

    fun apply(json: JSONObject, repo: SettingsRepository = SettingsRepositoryImpl()) {
        applyColors(json, repo)
        applyInterface(json, repo)
    }

    fun applyColors(json: JSONObject, repo: SettingsRepository = SettingsRepositoryImpl()) {
        if (json.has("customColor")) colors[json.optString("customColor")]?.let { repo.keyColor = it }
        when {
            json.has(KEY_COLOR) -> repo.keyColor = json.getInt(KEY_COLOR)
            json.has(LEGACY_KEY_COLOR) -> repo.keyColor = json.getInt(LEGACY_KEY_COLOR)
        }
        if (json.has("useSystemDynamicColor")) repo.useSystemDynamicColor = json.getBoolean("useSystemDynamicColor")
        if (json.has("colorGenerationMode")) repo.colorGenerationMode = json.getString("colorGenerationMode")
        if (json.has("colorStandard")) repo.colorSpec = when (json.getString("colorStandard")) {
            "M3E_2025" -> "SPEC_2025"
            else -> "SPEC_2021"
        }
        if (json.has("colorStyle")) styles[json.getString("colorStyle")]?.let { repo.colorStyle = it.name }
        if (json.has("colorContrast")) repo.colorContrast = json.getString("colorContrast")
    }

    fun applyInterface(json: JSONObject, repo: SettingsRepository = SettingsRepositoryImpl()) {
        if (json.has("nightModeEnabled") || json.has("nightModeFollowSys")) {
            val current = ColorMode.fromValue(repo.themeMode)
            repo.themeMode = when {
                json.optBoolean("nightModeFollowSys", current.isSystem) -> ColorMode.SYSTEM.value
                json.optBoolean("nightModeEnabled", current.isDark) -> ColorMode.DARK.value
                else -> ColorMode.LIGHT.value
            }
        }
        if (json.has("statsTopLayout")) repo.statsTopLayout = json.getString("statsTopLayout")
        if (json.has("isListWorkingCardModeHidden")) repo.listWorkingCardModeHidden = json.getBoolean("isListWorkingCardModeHidden")
        repo.uiSkin = when (json.optString(KEY_UI_STYLE)) {
            UI_STYLE_NATIVE -> UiSkin.COUI
            else -> UiSkin.MATERIAL
        }
    }

    /**
     * Restores every setting a theme can carry to the app defaults. Layout and the asset files
     * reset through their own assets, so only the preference-backed values live here.
     */
    fun reset(repo: SettingsRepository = SettingsRepositoryImpl()) {
        repo.themeMode = ColorMode.SYSTEM.value
        repo.keyColor = 0
        repo.useSystemDynamicColor = true
        repo.colorStyle = PaletteStyle.TonalSpot.name
        repo.colorSpec = "SPEC_2025"
        repo.colorGenerationMode = "custom"
        repo.colorContrast = "STANDARD"
        repo.statsTopLayout = "list"
        repo.listWorkingCardModeHidden = false
        repo.uiSkin = UiSkin.MATERIAL
    }

    fun applyLanguage(json: JSONObject) {
        if (!json.has("appLanguage")) return
        ThemeLanguage.setTags(ksuApp, json.getString("appLanguage"))
    }
}
