package me.weishu.kernelsu.ui.util.module

import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.weishu.kernelsu.R
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShortcutIconTest {
    @Test
    fun fallbackUsesTheFinaSuIcon() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fallback = Shortcut.defaultIconBitmap(context)
        val fina = checkNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher_default))
        val legacy = checkNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher_kernelsu))

        assertTrue(fallback.sameAs(fina.toBitmap(fallback.width, fallback.height)))
        assertFalse(fallback.sameAs(legacy.toBitmap(fallback.width, fallback.height)))
    }
}
