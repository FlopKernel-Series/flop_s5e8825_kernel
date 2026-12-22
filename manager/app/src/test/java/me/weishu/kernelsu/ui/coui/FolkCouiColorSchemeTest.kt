package me.weishu.kernelsu.ui.coui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import me.weishu.kernelsu.wallpaper.FolkWallpaperTokens
import me.weishu.kernelsu.wallpaper.WallpaperMaterial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolkCouiColorSchemeTest {
    private val light = lightColorScheme(primary = Color(0xFF1B6B4A), background = Color(0xFFF8FAF7))
    private val dark = darkColorScheme(primary = Color(0xFF7BD6A8), background = Color(0xFF101412))

    @Test fun accentTracksTheFolkPrimaryExactly() {
        val scheme = folkCouiColorScheme(light, tokens = null, dark = false, amoled = false)
        assertEquals(light.primary, scheme.accent)
        assertEquals(light.primary, scheme.accentOnSurface)
        assertEquals(light.primary, scheme.checkboxAccent)
    }

    @Test fun lightCardsStepUpFromTheBackground() {
        val scheme = folkCouiColorScheme(light, tokens = null, dark = false, amoled = false)
        assertEquals(light.surfaceContainer, scheme.card)
        assertEquals(light.background, scheme.background)
    }

    @Test fun darkCardsUseTheHighContainer() {
        val scheme = folkCouiColorScheme(dark, tokens = null, dark = true, amoled = false)
        assertEquals(dark.surfaceContainerHigh, scheme.card)
    }

    @Test fun amoledCardsStayVisibleOnBlack() {
        val scheme = folkCouiColorScheme(dark, tokens = null, dark = true, amoled = true)
        assertNotEquals(dark.background, scheme.card)
        assertTrue(scheme.card != Color.Black)
    }

    @Test fun wallpaperModeIsTransparentAndUsesTheTokens() {
        val group = WallpaperMaterial(Color(0xFF203028), 0.5f, Color.White, Color.White.copy(alpha = 0.8f))
        val raised = group.copy(alpha = 0.62f)
        val overlay = WallpaperMaterial(Color(0xFF303830), 0.96f, Color.White, Color.White)
        val tokens = FolkWallpaperTokens(
            group = group,
            raised = raised,
            overlay = overlay,
            chrome = group,
            selection = group,
        )
        val scheme = folkCouiColorScheme(light, tokens = tokens, dark = false, amoled = false)
        assertEquals(Color.Transparent, scheme.background)
        assertEquals(group.fill, scheme.card)
        assertEquals(group.contentColor, scheme.onSurface)
        assertEquals(group.supportingColor, scheme.onSurfaceVariant)
        assertEquals(raised.fill, scheme.container)
        assertEquals(overlay.fill, scheme.surface)
        assertEquals(overlay.fill, scheme.menuSurface)
    }
}
