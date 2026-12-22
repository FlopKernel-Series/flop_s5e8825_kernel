package me.weishu.kernelsu.ui.themepreview

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.component.bottombar.BottomBarDestination
import me.weishu.kernelsu.ui.component.bottombar.FloatingBarConfig
import me.weishu.kernelsu.ui.component.bottombar.NavBarVisibilityConfig
import me.weishu.kernelsu.ui.component.bottombar.NavMode
import me.weishu.kernelsu.ui.component.bottombar.NavModeConfig
import me.weishu.kernelsu.ui.theme.ThemeController
import me.weishu.kernelsu.ui.theme.ThemePreviewSnapshot
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ThemePreviewNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    private val tabs get() = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    @Test
    fun previewFollowsVisibleTabsAndFloatingSwipeHide() {
        val mode = NavModeConfig.mode
        val style = FloatingBarConfig.style
        val autoHide = FloatingBarConfig.autoHide
        val swipeHide = FloatingBarConfig.swipeHide
        val plugin = BottomBarDestination.Plugin
        val visible = NavBarVisibilityConfig.isVisible(plugin)
        try {
            NavModeConfig.mode = NavMode.Floating
            FloatingBarConfig.style = FloatingBarConfig.Style.Drawer
            FloatingBarConfig.autoHide = false
            FloatingBarConfig.swipeHide = true
            NavBarVisibilityConfig.setVisible(plugin, false)
            val count = NavBarVisibilityConfig.visibleDestinations().size
            val snapshot = ThemePreviewSnapshot("Preview", ThemeController.getAppSettings())
            compose.setContent { ThemePreviewContent(snapshot, UiSkin.MATERIAL) {} }
            tabs.assertCountEquals(count)
            compose.onRoot().performTouchInput { swipeUp() }
            tabs.assertCountEquals(0)
            compose.onRoot().performTouchInput { swipeDown() }
            tabs.assertCountEquals(count)
            tabs[count - 1].performClick().assertIsSelected()
            NavModeConfig.mode = NavMode.Bottom
            compose.onRoot().performTouchInput { swipeUp() }
            tabs.assertCountEquals(count)
        } finally {
            NavBarVisibilityConfig.setVisible(plugin, visible)
            NavModeConfig.mode = mode
            FloatingBarConfig.style = style
            FloatingBarConfig.autoHide = autoHide
            FloatingBarConfig.swipeHide = swipeHide
        }
    }

    @Test
    fun couiPreviewCanRevealTheAutoHiddenBar() {
        val autoHide = FloatingBarConfig.autoHide
        val showing = mutableStateOf(true)
        try {
            FloatingBarConfig.autoHide = false
            val count = NavBarVisibilityConfig.visibleDestinations().size
            val snapshot = ThemePreviewSnapshot("Preview", ThemeController.getAppSettings())
            compose.setContent { if (showing.value) ThemePreviewContent(snapshot, UiSkin.COUI) {} }
            tabs.assertCountEquals(count)
            FloatingBarConfig.autoHide = true
            compose.waitUntil(6_000) { tabs.fetchSemanticsNodes().isEmpty() }
            compose.onRoot().performTouchInput { swipeDown() }
            tabs.assertCountEquals(count)
        } finally {
            FloatingBarConfig.autoHide = autoHide
            compose.runOnIdle { showing.value = false }
            compose.waitForIdle()
        }
    }
}
