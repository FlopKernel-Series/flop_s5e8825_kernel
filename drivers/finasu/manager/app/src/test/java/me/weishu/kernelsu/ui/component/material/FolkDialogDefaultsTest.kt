package me.weishu.kernelsu.ui.component.material

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class FolkDialogDefaultsTest {

    @Test
    fun `body height caps at the portrait maximum`() {
        assertEquals(360.dp, folkDialogBodyMaxHeight(800.dp))
    }

    @Test
    fun `body height shrinks with short windows`() {
        assertEquals(200.dp, folkDialogBodyMaxHeight(400.dp))
    }

    @Test
    fun `body height never drops below the minimum`() {
        assertEquals(160.dp, folkDialogBodyMaxHeight(200.dp))
    }
}
