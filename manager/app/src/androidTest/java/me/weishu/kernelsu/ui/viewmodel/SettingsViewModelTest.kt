package me.weishu.kernelsu.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.weishu.kernelsu.data.model.HomeLayoutStyle
import me.weishu.kernelsu.data.model.UiSkin
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsViewModelTest {
    @Test
    fun themePreferencesUpdateWithoutRefreshingKernelStatus() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val prefs = instrumentation.targetContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val previousSkin = prefs.getString("ui_skin", null)
        val previousLayout = prefs.getString("home_layout_style", null)
        val owner = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
        lateinit var viewModel: SettingsViewModel

        try {
            prefs.edit()
                .putString("ui_skin", UiSkin.MATERIAL)
                .putString("home_layout_style", HomeLayoutStyle.GRID)
                .apply()
            instrumentation.runOnMainSync {
                viewModel = ViewModelProvider(owner)[SettingsViewModel::class.java]
            }
            assertEquals(UiSkin.MATERIAL, viewModel.uiState.value.uiSkin)
            assertEquals(HomeLayoutStyle.GRID, viewModel.uiState.value.homeLayoutStyle)

            prefs.edit()
                .putString("ui_skin", UiSkin.COUI)
                .putString("home_layout_style", HomeLayoutStyle.DEFAULT)
                .apply()
            instrumentation.waitForIdleSync()

            assertEquals(UiSkin.COUI, viewModel.uiState.value.uiSkin)
            assertEquals(HomeLayoutStyle.DEFAULT, viewModel.uiState.value.homeLayoutStyle)
        } finally {
            instrumentation.runOnMainSync { owner.viewModelStore.clear() }
            prefs.edit()
                .putString("ui_skin", previousSkin)
                .putString("home_layout_style", previousLayout)
                .apply()
        }
    }
}
