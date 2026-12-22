package me.weishu.kernelsu.ui.coui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CouiCapabilitiesTest {
    @Test fun api31HasNoShaderOrFloatingSurfaces() {
        val caps = CouiCapabilities(sdkInt = 31)
        assertFalse(caps.runtimeShader)
        assertFalse(caps.floatingSurfaces)
        assertFalse(caps.blurSurfaces)
        assertFalse(caps.windowMaterial)
        assertFalse(caps.contourGlow)
        assertFalse(caps.conicProgress)
        assertFalse(caps.nativeNavBar)
        assertFalse(caps.fab)
        assertFalse(caps.topBarButtons)
        assertFalse(caps.topBarSearch)
        assertFalse(caps.chipTab)
        assertFalse(caps.shadows)
    }

    @Test fun api33UnlocksShadersButNotFloatingSurfaces() {
        val caps = CouiCapabilities(sdkInt = 33)
        assertTrue(caps.runtimeShader)
        assertFalse(caps.floatingSurfaces)
        assertTrue(caps.contourGlow)
        assertTrue(caps.conicProgress)
        assertFalse(caps.nativeNavBar)
        assertFalse(caps.topBarSearch)
        assertFalse(caps.shadows)
    }

    @Test fun api34UnlocksFloatingSurfaces() {
        val caps = CouiCapabilities(sdkInt = 34)
        assertTrue(caps.floatingSurfaces)
        assertTrue(caps.nativeNavBar)
        assertTrue(caps.fab)
        assertTrue(caps.topBarButtons)
        assertTrue(caps.topBarSearch)
        assertTrue(caps.chipTab)
        assertTrue(caps.shadows)
    }

    @Test fun blurNeedsAnOpaqueCanvas() {
        assertTrue(CouiCapabilities(sdkInt = 34, opaqueCanvas = true).blurSurfaces)
        assertFalse(CouiCapabilities(sdkInt = 34, opaqueCanvas = false).blurSurfaces)
        assertFalse(CouiCapabilities(sdkInt = 32, opaqueCanvas = true).blurSurfaces)
    }

    @Test fun windowMaterialNeedsAWindowBackdrop() {
        assertTrue(CouiCapabilities(sdkInt = 34, windowBackdrop = true).windowMaterial)
        assertFalse(CouiCapabilities(sdkInt = 34, windowBackdrop = false).windowMaterial)
        assertFalse(CouiCapabilities(sdkInt = 32, windowBackdrop = true).windowMaterial)
    }

    @Test fun lowRamIsReportedWithoutChangingGates() {
        val lowRam = CouiCapabilities(sdkInt = 34, lowRamDevice = true)
        val normal = CouiCapabilities(sdkInt = 34, lowRamDevice = false)
        assertTrue(lowRam.lowRamDevice)
        assertFalse(normal.lowRamDevice)
        assertTrue(lowRam.shadows == normal.shadows)
    }
}
