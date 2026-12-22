package me.weishu.kernelsu.ui.screen.appprofile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionDraftTest {
    @Test
    fun unsignedOrEmpty() {
        for (value in listOf("", "1", "2147483648", "4294967295")) {
            assertTrue(VersionDraft(value, value).validNumbers)
        }
        for (value in listOf("0", "-1", "+2", "1.0", " 1", "4294967296")) {
            assertFalse(VersionDraft(uapi = value).validNumbers)
            assertFalse(VersionDraft(version = value).validNumbers)
        }
    }

    @Test
    fun utf8Boundary() {
        val max = "中".repeat(21)
        assertTrue(VersionDraft(full = max).validFull)
        assertTrue(VersionDraft(full = "'\"").validFull)
        for (value in listOf(max + "a", "a\u0000b", "\r", "\n")) {
            assertFalse(VersionDraft(full = value).validFull)
        }
    }
}
