package me.weishu.kernelsu.ui

import androidx.compose.runtime.staticCompositionLocalOf
import me.weishu.kernelsu.data.model.UiSkin

/**
 * The component skin selected by the user, provided by the app root.
 */
val LocalUiSkin = staticCompositionLocalOf { UiSkin.MATERIAL }
