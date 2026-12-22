package me.weishu.kernelsu.ui.viewmodel

import me.weishu.kernelsu.ui.screen.builtinzygisk.FolkZygiskStore
import me.weishu.kernelsu.ui.screen.builtinzygisk.PanelAction
import android.content.Context
import android.content.SharedPreferences
import android.system.OsConstants
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.data.model.SuiStatus
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.FolkMountMode
import me.weishu.kernelsu.data.model.HomeLayoutStyle
import me.weishu.kernelsu.data.model.HomeBadge
import me.weishu.kernelsu.data.model.LayoutVariant
import me.weishu.kernelsu.data.model.SupportLinksStyle
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.data.repository.KEY_CHECK_PATCH_UPDATE
import me.weishu.kernelsu.data.repository.SETTINGS_PREFS
import me.weishu.kernelsu.data.repository.SettingsRepository
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.data.susfs.SusfsRepository
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.screen.settings.SettingsUiState
import me.weishu.kernelsu.ui.theme.ColorMode

class SettingsViewModel(
    private val repo: SettingsRepository = SettingsRepositoryImpl(),
) : ViewModel() {

    private val prefs = ksuApp.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in observedSettingKeys) {
            _uiState.update(::readObservedSettings)
        }
    }
    private var refreshGeneration = 0
    private var refreshJob: Job? = null
    private var initialized = false

    init {
        prefs.registerOnSharedPreferenceChangeListener(settingsListener)
        _uiState.update(::readObservedSettings)
        viewModelScope.launch {
            FolkZygiskStore.state.collect { snapshot ->
                _uiState.update { it.copy(folkZygiskStatus = snapshot.status, folkZygiskReadError = snapshot.readError,
                    isFolkZygiskLoading = snapshot.checked == null, isFolkZygiskWriting = snapshot.busy) }
            }
        }
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(settingsListener)
    }

    private fun readObservedSettings(state: SettingsUiState): SettingsUiState = state.copy(
        checkPatchUpdate = repo.checkPatchUpdate,
        themeMode = repo.themeMode,
        keyColor = repo.keyColor,
        homeLayoutStyle = repo.homeLayoutStyle,
        statsTopLayout = repo.statsTopLayout,
        listWorkingCardModeHidden = repo.listWorkingCardModeHidden,
        uiSkin = repo.uiSkin,
        colorStyle = repo.colorStyle,
        colorSpec = repo.colorSpec,
    )

    private companion object {
        val observedSettingKeys = setOf(
            KEY_CHECK_PATCH_UPDATE,
            "color_mode",
            "key_color",
            "home_layout_style",
            "stats_top_layout",
            "list_working_card_mode_hidden",
            "ui_skin",
            "color_style",
            "color_spec",
        )
    }

    fun ensureLoaded() {
        if (initialized) return
        initialized = true
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isFolkZygiskWriting || _uiState.value.isKernelUmountWriting) return
        val generation = ++refreshGeneration
        _uiState.update { it.copy(isFolkMountLoading = true) }
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val checkUpdate = repo.checkUpdate
            val checkModuleUpdate = repo.checkModuleUpdate
            val githubMirror = repo.githubMirror
            val enablePredictiveBack = repo.enablePredictiveBack
            val enableNavigationBadge = repo.enableNavigationBadge
            val pageScale = repo.pageScale
            val moduleDescriptionMaxLines = repo.moduleDescriptionMaxLines
            val enableWebDebugging = repo.enableWebDebugging
            val supportLinksStyle = repo.supportLinksStyle
            val supportLinksCustomTitle = repo.supportLinksCustomTitle
            val supportLinksCustomSubtitle = repo.supportLinksCustomSubtitle
            val supportLinksCustomUrl = repo.supportLinksCustomUrl
            val themeStoreMode = repo.themeStoreMode
            val layoutVariant = repo.layoutVariant
            val isLkmMode = repo.isLkmMode()

            val folkMountJob = async { repo.getFolkMountStatus() }
            val nomountJob = async { repo.getNomountStatus() }
            launch { FolkZygiskStore.refresh() }
            val suiJob = async { repo.getSuiStatus() }
            val susfsJob = async {
                try {
                    SusfsRepository().status().detected
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    false
                }
            }

            // Async loading for natives/features
            val suCompatStatus = repo.getSuCompatStatus()
            val suCompatPersistValue = repo.getSuCompatPersistValue()
            val isSuEnabled = repo.isSuEnabled()

            val suCompatMode = when {
                suCompatStatus == "forced" -> if (isSuEnabled) 0 else 2
                suCompatPersistValue == 0L -> 2
                !isSuEnabled -> 1
                else -> 0
            }

            val kernelUmountStatus = repo.getKernelUmountStatus()
            val kernelUmountValue = repo.getKernelUmountValue()
            val kernelUmountPersistValue = repo.getKernelUmountPersistValue()
            val externalFeatureChanges = repo.getExternalFeatureChanges()
            val selinuxHideStatus = repo.getSelinuxHideStatus()
            val isSelinuxHideEnabled = repo.isSelinuxHideEnabled()
            val mountViewFilterStatus = repo.getMountViewFilterStatus()
            val isMountViewFilterEnabled = repo.isMountViewFilterEnabled()
            val selinuxMode = repo.getSELinuxMode()
            val sulogStatus = repo.getSulogStatus()
            val avcSpoofStatus = repo.getAvcSpoofStatus()
            val isAvcSpoofEnabled = repo.isAvcSpoofEnabled()
            val isSulogEnabled = if (sulogStatus == "forced") repo.getSulogValue()?.let { it != 0L } == true
                else repo.getSulogPersistValue() == 1L
            val adbRootStatus = repo.getAdbRootStatus()
            val isAdbRootEnabled = if (adbRootStatus == "forced") repo.getAdbRootValue()?.let { it != 0L } == true
                else repo.getAdbRootPersistValue() == 1L
            val isBootHideEnabled = repo.getBootHideStatus() == "enabled"
            val isDefaultUmountModules = repo.isDefaultUmountModules()
            val shellSuAdbOnlyStatus = repo.getShellSuAdbOnlyStatus()
            val isShellSuAdbOnlyEnabled = if (shellSuAdbOnlyStatus == "forced") {
                repo.getShellSuAdbOnlyValue()?.let { it != 0L } == true
            } else {
                repo.getShellSuAdbOnlyPersistValue() == 1L
            }
            val autoJailbreak = repo.autoJailbreak
            val useSoftReboot = repo.useSoftReboot
            val allowAnyDynamicManager = repo.allowAnyDynamicManager
            val isDynamicManagerAvailable = Natives.isDynamicManagerEnabled()
            val isLateLoadMode = Natives.isLateLoadMode
            val kernelFullVersionAvailable = Natives.isManager && !Natives.getFullVersion().isNullOrBlank()
            val hookTypeAvailable = Natives.isManager

            val folkMountResult = folkMountJob.await()
            val nomountResult = nomountJob.await()
            val suiResult = suiJob.await()

            val susfsDetected = susfsJob.await()

            if (generation != refreshGeneration) return@launch
            val suiManagement = if (suiResult.getOrNull()?.state == SuiStatus.STATE_ENABLED) {
                refreshSuiManagement()
            } else {
                null
            }
            if (generation != refreshGeneration) return@launch
            _uiState.update {
                it.copy(
                    checkUpdate = checkUpdate,
                    checkModuleUpdate = checkModuleUpdate,
                    githubMirror = githubMirror,
                    enablePredictiveBack = enablePredictiveBack,
                    enableNavigationBadge = enableNavigationBadge,
                    pageScale = pageScale,
                    moduleDescriptionMaxLines = moduleDescriptionMaxLines,
                    enableWebDebugging = enableWebDebugging,
                    homeBadge = repo.homeBadge,
                    homeBadgeText = repo.homeBadgeText,
                    supportLinksStyle = supportLinksStyle,
                    supportLinksCustomTitle = supportLinksCustomTitle,
                    supportLinksCustomSubtitle = supportLinksCustomSubtitle,
                    supportLinksCustomUrl = supportLinksCustomUrl,
                    themeStoreMode = themeStoreMode,
                    layoutVariant = layoutVariant,
                    hideHomeFingerprint = repo.hideHomeFingerprint,
                    hideHomeZygisk = repo.hideHomeZygisk,
                    hideHomeSusfs = repo.hideHomeSusfs,
                    hideHomeMount = repo.hideHomeMount,
                    hideHomeKernelFullVersion = repo.hideHomeKernelFullVersion,
                    hideHomeHookType = repo.hideHomeHookType,
                    hookTypeAvailable = hookTypeAvailable,
                    kernelFullVersionAvailable = kernelFullVersionAvailable,
                    susfsDetected = susfsDetected,
                    suCompatStatus = suCompatStatus,
                    suCompatMode = suCompatMode,
                    isSuEnabled = isSuEnabled,
                    adbRootStatus = adbRootStatus,
                    isAdbRootEnabled = isAdbRootEnabled,
                    isBootHideEnabled = isBootHideEnabled,
                    shellSuAdbOnlyStatus = shellSuAdbOnlyStatus,
                    isShellSuAdbOnlyEnabled = isShellSuAdbOnlyEnabled,
                    kernelUmountStatus = kernelUmountStatus,
                    kernelUmountValue = kernelUmountValue,
                    kernelUmountPersistValue = kernelUmountPersistValue,
                    externalFeatureChanges = externalFeatureChanges,
                    selinuxHideStatus = selinuxHideStatus,
                    isSelinuxHideEnabled = isSelinuxHideEnabled,
                    mountViewFilterStatus = mountViewFilterStatus,
                    isMountViewFilterEnabled = isMountViewFilterEnabled,
                    selinuxMode = selinuxMode,
                    sulogStatus = sulogStatus,
                    avcSpoofStatus = avcSpoofStatus,
                    isAvcSpoofEnabled = isAvcSpoofEnabled,
                    isSulogEnabled = isSulogEnabled,
                    isDefaultUmountModules = isDefaultUmountModules,
                    isLkmMode = isLkmMode,
                    autoJailbreak = autoJailbreak,
                    useSoftReboot = useSoftReboot,
                    allowAnyDynamicManager = allowAnyDynamicManager,
                    isDynamicManagerAvailable = isDynamicManagerAvailable,
                    isLateLoadMode = isLateLoadMode,
                    folkMountStatus = folkMountResult.getOrNull(),
                    folkMountReadError = folkMountResult.isFailure,
                    isFolkMountLoading = false,
                    nomountStatus = nomountResult.getOrNull(),
                    nomountReadError = nomountResult.isFailure,
                    isNomountLoading = false,
                    suiStatus = suiResult.getOrNull(),
                    suiReadError = suiResult.isFailure,
                    isSuiLoading = false,
                    suiManagementAvailable = suiManagement,
                )
            }
        }
    }

    fun setFolkZygiskEnabled(enabled: Boolean) {
        viewModelScope.launch {
            FolkZygiskStore.refresh(if (enabled) PanelAction.Enable else PanelAction.Disable)
            FolkZygiskStore.state.value.message?.let { Toast.makeText(ksuApp, it, Toast.LENGTH_LONG).show() }
        }
    }

    fun setSuiEnabled(enabled: Boolean) {
        if (_uiState.value.isSuiWriting || _uiState.value.isSuiLoading) return
        ++refreshGeneration
        _uiState.update { it.copy(isSuiWriting = true) }
        viewModelScope.launch {
            val result = repo.setSuiEnabled(enabled)
            val status = repo.getSuiStatus()
            _uiState.update {
                it.copy(
                    isSuiWriting = false,
                    suiStatus = status.getOrNull(),
                    suiReadError = status.isFailure,
                )
            }
            val message = when {
                result.isFailure -> R.string.sui_write_failed
                enabled -> R.string.sui_reboot_required
                else -> R.string.sui_disable_done
            }
            Toast.makeText(ksuApp, message, Toast.LENGTH_LONG).show()
        }
    }

    fun probeSuiManagement() {
        viewModelScope.launch {
            val message = repo.suiProbeManagement().getOrElse { it.message ?: "probe failed" }
            Log.i("SuiManagement", message)
            Toast.makeText(ksuApp, message, Toast.LENGTH_LONG).show()
        }
    }

    private suspend fun refreshSuiManagement(): Boolean {
        val result = repo.suiProbeManagement()
        Log.i("SuiManagement", result.getOrElse { "unavailable: ${it.message}" })
        return result.isSuccess
    }

    fun repairSui() {
        if (_uiState.value.isSuiWriting) return
        ++refreshGeneration
        _uiState.update { it.copy(isSuiWriting = true) }
        viewModelScope.launch {
            val result = repo.repairSui()
            val status = repo.getSuiStatus()
            _uiState.update {
                it.copy(
                    isSuiWriting = false,
                    suiStatus = status.getOrNull(),
                    suiReadError = status.isFailure,
                )
            }
            Toast.makeText(
                ksuApp,
                if (result.isSuccess) R.string.sui_repair_done else R.string.sui_repair_failed,
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    fun setCheckUpdate(enabled: Boolean) {
        repo.checkUpdate = enabled
        _uiState.update { it.copy(checkUpdate = enabled) }
    }

    fun setCheckPatchUpdate(enabled: Boolean) {
        repo.checkPatchUpdate = enabled
    }

    fun setCheckModuleUpdate(enabled: Boolean) {
        repo.checkModuleUpdate = enabled
        _uiState.update { it.copy(checkModuleUpdate = enabled) }
    }

    fun setGithubMirror(enabled: Boolean) {
        repo.githubMirror = enabled
        _uiState.update { it.copy(githubMirror = enabled) }
    }

    fun setThemeMode(mode: Int) {
        repo.themeMode = mode
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setColorMode(mode: ColorMode) {
        repo.themeMode = mode.value
        _uiState.update { it.copy(themeMode = mode.value) }
    }

    fun setKeyColor(color: Int) {
        repo.keyColor = color
        repo.useSystemDynamicColor = color == 0
        _uiState.update { it.copy(keyColor = color) }
    }

    fun setColorStyle(style: String) {
        repo.colorStyle = style
        repo.colorGenerationMode = "custom"
        _uiState.update { it.copy(colorStyle = style) }
    }

    fun setColorSpec(spec: String) {
        repo.colorSpec = spec
        repo.colorGenerationMode = "custom"
        _uiState.update { it.copy(colorSpec = spec) }
    }

    fun setEnablePredictiveBack(enabled: Boolean) {
        repo.enablePredictiveBack = enabled
        _uiState.update { it.copy(enablePredictiveBack = enabled) }
    }

    fun setEnableNavigationBadge(enabled: Boolean) {
        repo.enableNavigationBadge = enabled
        _uiState.update { it.copy(enableNavigationBadge = enabled) }
    }

    fun setPageScale(scale: Float) {
        repo.pageScale = scale
        _uiState.update { it.copy(pageScale = scale) }
    }

    fun setModuleDescriptionMaxLines(lines: Int) {
        repo.moduleDescriptionMaxLines = lines
        _uiState.update { it.copy(moduleDescriptionMaxLines = lines) }
    }

    fun setEnableWebDebugging(enabled: Boolean) {
        repo.enableWebDebugging = enabled
        _uiState.update { it.copy(enableWebDebugging = enabled) }
    }

    fun setHomeLayoutStyle(style: String) {
        val normalized = HomeLayoutStyle.fromValue(style)
        repo.homeLayoutStyle = normalized
        _uiState.update { it.copy(homeLayoutStyle = normalized) }
    }

    fun setStatsTopLayout(layout: String) {
        val normalized = if (layout == "grid") "grid" else "list"
        repo.statsTopLayout = normalized
        _uiState.update { it.copy(statsTopLayout = normalized) }
    }

    fun setListWorkingCardModeHidden(hidden: Boolean) {
        repo.listWorkingCardModeHidden = hidden
        _uiState.update { it.copy(listWorkingCardModeHidden = hidden) }
    }

    fun setHomeBadge(badge: HomeBadge, customText: String) {
        repo.setHomeBadge(badge, customText)
        _uiState.update { it.copy(homeBadge = badge, homeBadgeText = repo.homeBadgeText) }
    }

    fun setSupportLinksStyle(style: String) {
        val normalized = SupportLinksStyle.fromValue(style)
        repo.supportLinksStyle = normalized
        _uiState.update { it.copy(supportLinksStyle = normalized) }
    }

    fun setSupportLinksCustomTitle(title: String) {
        repo.supportLinksCustomTitle = title
        _uiState.update { it.copy(supportLinksCustomTitle = title) }
    }

    fun setSupportLinksCustomSubtitle(subtitle: String) {
        repo.supportLinksCustomSubtitle = subtitle
        _uiState.update { it.copy(supportLinksCustomSubtitle = subtitle) }
    }

    fun setSupportLinksCustomUrl(url: String) {
        repo.supportLinksCustomUrl = url
        _uiState.update { it.copy(supportLinksCustomUrl = url) }
    }

    fun setThemeStoreMode(mode: String) {
        repo.themeStoreMode = mode
        _uiState.update { it.copy(themeStoreMode = mode) }
    }

    fun setLayoutVariant(variant: String) {
        val normalized = LayoutVariant.fromValue(variant)
        repo.layoutVariant = normalized
        _uiState.update { it.copy(layoutVariant = normalized) }
    }

    fun setUiSkin(skin: String) {
        val normalized = UiSkin.fromValue(skin)
        repo.uiSkin = normalized
        _uiState.update { it.copy(uiSkin = normalized) }
    }

    fun setHideHomeFingerprint(hidden: Boolean) {
        repo.hideHomeFingerprint = hidden
        _uiState.update { it.copy(hideHomeFingerprint = hidden) }
    }

    fun setHideHomeZygisk(hidden: Boolean) {
        repo.hideHomeZygisk = hidden
        _uiState.update { it.copy(hideHomeZygisk = hidden) }
    }

    fun setHideHomeSusfs(hidden: Boolean) {
        repo.hideHomeSusfs = hidden
        _uiState.update { it.copy(hideHomeSusfs = hidden) }
    }

    fun setHideHomeMount(hidden: Boolean) {
        repo.hideHomeMount = hidden
        _uiState.update { it.copy(hideHomeMount = hidden) }
    }

    fun setHideHomeKernelFullVersion(hidden: Boolean) {
        repo.hideHomeKernelFullVersion = hidden
        _uiState.update { it.copy(hideHomeKernelFullVersion = hidden) }
    }

    fun setHideHomeHookType(hidden: Boolean) {
        repo.hideHomeHookType = hidden
        _uiState.update { it.copy(hideHomeHookType = hidden) }
    }

    fun setSuCompatMode(mode: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            when (mode) {
                0 -> if (repo.setSuEnabled(true)) {
                    repo.execKsudFeatureSave()
                    repo.setSuCompatModePref(0)
                    _uiState.update { it.copy(suCompatMode = 0, isSuEnabled = true) }
                }

                1 -> if (repo.setSuEnabled(true)) {
                    repo.execKsudFeatureSave()
                    if (repo.setSuEnabled(false)) {
                        // "Disable until reboot" implies it should be enabled on next boot.
                        // We set the preference to 0 (Enabled) to match the persistent state.
                        repo.setSuCompatModePref(0)
                        _uiState.update { it.copy(suCompatMode = 1, isSuEnabled = false) }
                    }
                }

                2 -> if (repo.setSuEnabled(false)) {
                    repo.execKsudFeatureSave()
                    repo.setSuCompatModePref(2)
                    _uiState.update { it.copy(suCompatMode = 2, isSuEnabled = false) }
                }
            }
        }
    }

    fun setKernelUmountEnabled(enabled: Boolean) {
        if (_uiState.value.isKernelUmountWriting) return
        ++refreshGeneration
        _uiState.update { it.copy(isKernelUmountWriting = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val changed = repo.setKernelUmountEnabled(enabled)
            val saved = changed && repo.execKsudFeatureSave()
            val status = repo.getKernelUmountStatus()
            val value = repo.getKernelUmountValue()
            val persistValue = repo.getKernelUmountPersistValue()
            _uiState.update {
                it.copy(
                    kernelUmountStatus = status,
                    kernelUmountValue = value,
                    kernelUmountPersistValue = persistValue,
                    isKernelUmountWriting = false,
                )
            }
            if (!changed || !saved) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        ksuApp,
                        if (!changed) R.string.settings_kernel_umount_write_failed
                        else R.string.settings_kernel_umount_save_failed,
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
            withContext(Dispatchers.Main) { refresh() }
        }
    }

    fun setSelinuxHideEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val status = repo.setSelinuxHideEnabled(enabled)
            if (status == 0 || status == -OsConstants.EAGAIN) {
                repo.execKsudFeatureSave()
                _uiState.update { it.copy(isSelinuxHideEnabled = enabled) }
            }
            when (status) {
                0 -> {}
                -OsConstants.EAGAIN -> {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(ksuApp, R.string.settings_selinux_hide_reboot_required,
                            Toast.LENGTH_LONG).show()
                    }
                }
                else -> {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(ksuApp, ksuApp.getString(R.string.settings_selinux_hide_failed, status),
                            Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    fun setMountViewFilterEnabled(enabled: Boolean) {
        if (_uiState.value.isMountViewFilterWriting) return
        _uiState.update { it.copy(isMountViewFilterWriting = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = repo.setMountViewFilterEnabled(enabled)
            val status = if (result.isFailure) "unavailable" else repo.getMountViewFilterStatus()
            val actualEnabled = repo.isMountViewFilterEnabled()
            val saved = result.isSuccess && repo.execKsudFeatureSave()
            _uiState.update {
                it.copy(
                    mountViewFilterStatus = status,
                    isMountViewFilterEnabled = actualEnabled,
                    isMountViewFilterWriting = false,
                )
            }
            val message = when {
                result.isFailure -> R.string.settings_mount_view_filter_failed
                !saved -> R.string.settings_mount_view_filter_save_failed
                else -> null
            }
            if (message != null) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(ksuApp, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun setSELinuxMode(enforcing: Boolean) {
        if (_uiState.value.isSELinuxModeWriting) return
        _uiState.update { it.copy(isSELinuxModeWriting = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val success = repo.setSELinuxMode(enforcing)
            val mode = repo.getSELinuxMode()
            _uiState.update { it.copy(selinuxMode = mode, isSELinuxModeWriting = false) }
            if (!success) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(ksuApp, R.string.settings_selinux_mode_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun setAutoJailbreak(enabled: Boolean) {
        repo.autoJailbreak = enabled
        _uiState.update { it.copy(autoJailbreak = enabled) }
    }

    fun setUseSoftReboot(enabled: Boolean) {
        repo.useSoftReboot = enabled
        _uiState.update { it.copy(useSoftReboot = enabled) }
    }

    fun setAllowAnyDynamicManager(enabled: Boolean) {
        repo.allowAnyDynamicManager = enabled
        _uiState.update { it.copy(allowAnyDynamicManager = enabled) }
    }

    fun setAvcSpoofEnabled(enabled: Boolean) {
        if (_uiState.value.isAvcSpoofWriting) return
        _uiState.update { it.copy(isAvcSpoofWriting = true) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (repo.setAvcSpoofEnabled(enabled)) {
                    val saved = repo.execKsudFeatureSave()
                    _uiState.update { it.copy(isAvcSpoofEnabled = repo.isAvcSpoofEnabled()) }
                    if (!saved) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(ksuApp, R.string.settings_avc_spoof_save_failed, Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(ksuApp, R.string.settings_avc_spoof_failed, Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                _uiState.update { it.copy(isAvcSpoofWriting = false) }
            }
        }
    }

    fun setSulogEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setSulogEnabled(enabled)) {
                repo.execKsudFeatureSave()
                _uiState.update { it.copy(isSulogEnabled = enabled) }
            }
        }
    }

    fun setFolkMountMode(mode: FolkMountMode) {
        val state = _uiState.value
        // Ignore taps while unavailable, while loading, or while a write is in flight.
        val status = state.folkMountStatus
            ?: return
        if (state.folkMountReadError || state.isFolkMountLoading || state.isFolkMountWriting) return
        if (!status.shouldWrite(mode)) return

        _uiState.update { it.copy(isFolkMountWriting = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = repo.setFolkMountMode(mode)
            if (result.isSuccess) {
                // Re-read on success; on a failed re-read keep the old status.
                val refreshed = repo.getFolkMountStatus()
                _uiState.update {
                    it.copy(
                        folkMountStatus = refreshed.getOrNull() ?: it.folkMountStatus,
                        folkMountReadError = refreshed.isFailure,
                        isFolkMountWriting = false,
                    )
                }
            } else {
                // Keep the previous selection and surface the failure.
                _uiState.update { it.copy(isFolkMountWriting = false) }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        ksuApp,
                        result.exceptionOrNull()?.message
                            ?: ksuApp.getString(R.string.settings_folk_mount_write_failed),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    fun setAdbRootEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setAdbRootEnabled(enabled)) {
                repo.execKsudFeatureSave()
                _uiState.update { it.copy(isAdbRootEnabled = enabled) }
            }
        }
    }

    fun setBootHideEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setBootHideEnabled(enabled)) {
                _uiState.update { it.copy(isBootHideEnabled = enabled) }
                if (!enabled) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            ksuApp,
                            R.string.settings_finasu_hide_reboot_hint,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } else {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        ksuApp,
                        R.string.settings_finasu_hide_failed,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    fun setShellSuAdbOnlyEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setShellSuAdbOnlyEnabled(enabled)) {
                repo.execKsudFeatureSave()
                _uiState.update { it.copy(isShellSuAdbOnlyEnabled = enabled) }
            }
        }
    }

    fun setDefaultUmountModules(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setDefaultUmountModules(enabled)) {
                _uiState.update { it.copy(isDefaultUmountModules = enabled) }
            }
        }
    }
}
