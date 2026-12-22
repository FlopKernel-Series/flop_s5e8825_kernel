package me.weishu.kernelsu.wallpaper

import android.content.Context
import me.weishu.kernelsu.ui.component.bottombar.BottomBarDestination
import me.weishu.kernelsu.ui.component.bottombar.BottomBarIconConfig
import org.json.JSONObject
import java.io.File

internal object NavIconsAsset : ThemedAssetGroup {
    override val part = ThemePart.NAV_ICONS

    private fun entryName(destination: BottomBarDestination, file: File) =
        "nav_icon_${destination.themeKey}.${file.extension}"

    override fun writeConfig(json: JSONObject) {
        json.put("navIconCustomEnabled", BottomBarIconConfig.isEnabled)
        json.remove("navIcons")
        if (!BottomBarIconConfig.isEnabled) return
        val icons = JSONObject()
        BottomBarDestination.entries.forEach { destination ->
            BottomBarIconConfig.iconFile(destination.name)?.let { file ->
                icons.put(destination.themeKey, entryName(destination, file))
            }
        }
        if (icons.length() > 0) json.put("navIcons", icons)
    }

    override fun currentFiles(context: Context): Map<String, File> {
        if (!BottomBarIconConfig.isEnabled) return emptyMap()
        return buildMap {
            BottomBarDestination.entries.forEach { destination ->
                val file = BottomBarIconConfig.iconFile(destination.name)
                if (file != null && file.length() > 0L) put(entryName(destination, file), file)
            }
        }
    }

    override suspend fun apply(context: Context, json: JSONObject, imported: Map<String, File>) {
        val enabled = json.optBoolean("navIconCustomEnabled", false) ||
            json.optBoolean(BottomBarIconConfig.ENABLED_KEY, false)
        val icons = json.optJSONObject("navIcons")
        BottomBarDestination.entries.forEach { destination ->
            val name = icons?.optString(destination.themeKey).orEmpty()
            val source = if (enabled) imported[name] else null
            if (source != null) {
                BottomBarIconConfig.importIcon(context, destination.name, source)
            }
        }
        BottomBarIconConfig.isEnabled = enabled
        BottomBarIconConfig.notifyChanged()
    }

    override suspend fun reset(context: Context) { BottomBarIconConfig.resetAll() }
}
