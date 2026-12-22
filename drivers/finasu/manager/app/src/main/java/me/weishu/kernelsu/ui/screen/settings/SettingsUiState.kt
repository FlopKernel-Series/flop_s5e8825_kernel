package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.runtime.Immutable
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import me.weishu.kernelsu.data.model.FolkMountMode
import me.weishu.kernelsu.data.model.FolkMountStatus
import me.weishu.kernelsu.data.model.FolkZygiskStatus
import me.weishu.kernelsu.data.model.FeatureChange
import me.weishu.kernelsu.data.model.HomeLayoutStyle
import me.weishu.kernelsu.data.model.HomeBadge
import me.weishu.kernelsu.data.model.LayoutVariant
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.data.model.NomountStatus
import me.weishu.kernelsu.data.model.SupportLinksStyle
import me.weishu.kernelsu.data.model.SuiStatus
import me.weishu.kernelsu.data.themestore.ThemeStoreMode

@Immutable
data class SettingsUiState(
    val checkUpdate: Boolean = true,
    val checkPatchUpdate: Boolean = true,
    val checkModuleUpdate: Boolean = true,
    val githubMirror: Boolean = false,
    val themeMode: Int = 0,
    val keyColor: Int = 0,
    val colorStyle: String = PaletteStyle.TonalSpot.name,
    val colorSpec: String = ColorSpec.SpecVersion.SPEC_2025.name,
    val enablePredictiveBack: Boolean = false,
    val enableNavigationBadge: Boolean = true,
    val pageScale: Float = 1.0f,
    val moduleDescriptionMaxLines: Int = 4,
    val enableWebDebugging: Boolean = false,
    val homeLayoutStyle: String = HomeLayoutStyle.DEFAULT,
    val statsTopLayout: String = "list",
    val listWorkingCardModeHidden: Boolean = false,
    val homeBadge: HomeBadge = HomeBadge.Automatic,
    val homeBadgeText: String = "",
    val supportLinksStyle: String = SupportLinksStyle.DEFAULT,
    val supportLinksCustomTitle: String = "",
    val supportLinksCustomSubtitle: String = "",
    val supportLinksCustomUrl: String = "",
    val themeStoreMode: String = ThemeStoreMode.UNSET,
    val layoutVariant: String = LayoutVariant.M3E,
    val uiSkin: String = UiSkin.MATERIAL,
    val hideHomeFingerprint: Boolean = false,
    val hideHomeZygisk: Boolean = false,
    val hideHomeSusfs: Boolean = false,
    val hideHomeMount: Boolean = false,
    val hideHomeKernelFullVersion: Boolean = false,
    val hideHomeHookType: Boolean = false,
    val hookTypeAvailable: Boolean = false,
    val kernelFullVersionAvailable: Boolean = false,

    // Su Compat
    val suCompatStatus: String = "",
    val suCompatMode: Int = 0, // 0: enable default, 1: disable until reboot, 2: disable always
    val isSuEnabled: Boolean = false,

    // Kernel Umount
    val kernelUmountStatus: String = "",
    val kernelUmountValue: Long? = null,
    val kernelUmountPersistValue: Long? = null,
    val externalFeatureChanges: List<FeatureChange> = emptyList(),
    val isKernelUmountWriting: Boolean = false,

    // SELinux Hide
    val selinuxHideStatus: String = "",
    val isSelinuxHideEnabled: Boolean = false,

    // Mount View Filter
    val mountViewFilterStatus: String = "",
    val isMountViewFilterEnabled: Boolean = false,
    val isMountViewFilterWriting: Boolean = false,

    // SELinux Mode
    val selinuxMode: String = "",
    val isSELinuxModeWriting: Boolean = false,

    // SU Log
    val sulogStatus: String = "",
    val avcSpoofStatus: String = "",
    val isAvcSpoofEnabled: Boolean = false,
    val isAvcSpoofWriting: Boolean = false,
    val isSulogEnabled: Boolean = false,

    // Folk Mount
    val folkMountStatus: FolkMountStatus? = null,
    val isFolkMountLoading: Boolean = false,
    val isFolkMountWriting: Boolean = false,
    val folkMountReadError: Boolean = false,
    // NoMount backend
    val nomountStatus: NomountStatus? = null,
    val isNomountLoading: Boolean = true,
    val nomountReadError: Boolean = false,
    val folkZygiskStatus: FolkZygiskStatus? = null,
    val isFolkZygiskLoading: Boolean = true,
    val folkZygiskReadError: Boolean = false,
    val isFolkZygiskWriting: Boolean = false,
    /** Whether the kernel reports a usable SUSFS: gates the home card's SUSFS row switch. */
    val susfsDetected: Boolean = false,
    // Sui extension
    val suiStatus: SuiStatus? = null,
    val isSuiLoading: Boolean = true,
    val suiReadError: Boolean = false,
    val isSuiWriting: Boolean = false,
    val suiManagementAvailable: Boolean? = null,

    // Umount Modules
    val isDefaultUmountModules: Boolean = false,

    // ADB Root
    val adbRootStatus: String = "",
    val isAdbRootEnabled: Boolean = false,
    val isBootHideEnabled: Boolean = false,
    val shellSuAdbOnlyStatus: String = "",
    val isShellSuAdbOnlyEnabled: Boolean = false,

    val isLkmMode: Boolean = false,
    val isLateLoadMode: Boolean = false,

    // Auto Jailbreak
    val autoJailbreak: Boolean = false,

    // Soft Reboot
    val useSoftReboot: Boolean = false,

    // Dynamic Manager
    val allowAnyDynamicManager: Boolean = false,
    val isDynamicManagerAvailable: Boolean = true
)

internal fun canChangeKernelUmount(status: String, value: Long?, writing: Boolean): Boolean =
    status == "supported" && value != null && !writing

@Immutable
data class SettingsScreenActions(
    val onSetCheckUpdate: (Boolean) -> Unit,
    val onSetCheckPatchUpdate: (Boolean) -> Unit,
    val onSetCheckModuleUpdate: (Boolean) -> Unit,
    val onSetGithubMirror: (Boolean) -> Unit,
    val onOpenTheme: () -> Unit,
    val onOpenLanguage: () -> Unit,
    val onOpenWallpaper: () -> Unit,
    val onOpenGallery: () -> Unit,
    val onOpenThemeStore: () -> Unit,
    val onOpenProfileTemplate: () -> Unit,
    val onSetSuCompatMode: (Int) -> Unit,
    val onSetKernelUmountEnabled: (Boolean) -> Unit,
    val onOpenUmountPaths: () -> Unit,
    val onSetSelinuxHideEnabled: (Boolean) -> Unit,
    val onSetMountViewFilterEnabled: (Boolean) -> Unit,
    val onSetSELinuxMode: (Boolean) -> Unit,
    val onSetSulogEnabled: (Boolean) -> Unit,
    val onSetAvcSpoofEnabled: (Boolean) -> Unit,
    val onSetFolkMountMode: (FolkMountMode) -> Unit,
    val onOpenNomount: () -> Unit,
    val onOpenFolkZygisk: () -> Unit,
    val onSetFolkZygiskEnabled: (Boolean) -> Unit,
    val onSetSuiEnabled: (Boolean) -> Unit,
    val onRepairSui: () -> Unit,
    val onManageSuiPermissions: () -> Unit,
    val onSetAdbRootEnabled: (Boolean) -> Unit,
    val onSetBootHideEnabled: (Boolean) -> Unit,
    val onSetShellSuAdbOnlyEnabled: (Boolean) -> Unit,
    val onOpenUtsView: () -> Unit,
    val onOpenNetIsolate: () -> Unit,
    val onSetDefaultUmountModules: (Boolean) -> Unit,
    val onSetEnableWebDebugging: (Boolean) -> Unit,
    val onSetHomeLayoutStyle: (String) -> Unit,
    val onSetStatsTopLayout: (String) -> Unit,
    val onSetListWorkingCardModeHidden: (Boolean) -> Unit,
    val onSetHomeBadge: (HomeBadge, String) -> Unit,
    val onSetSupportLinksStyle: (String) -> Unit,
    val onSetSupportLinksCustomTitle: (String) -> Unit,
    val onSetSupportLinksCustomSubtitle: (String) -> Unit,
    val onSetSupportLinksCustomUrl: (String) -> Unit,
    val onSetThemeStoreMode: (String) -> Unit,
    val onSetLayoutVariant: (String) -> Unit,
    val onSetUiSkin: (String) -> Unit,
    val onSetHideHomeFingerprint: (Boolean) -> Unit,
    val onSetHideHomeZygisk: (Boolean) -> Unit,
    val onSetHideHomeSusfs: (Boolean) -> Unit,
    val onSetHideHomeMount: (Boolean) -> Unit,
    val onSetHideHomeKernelFullVersion: (Boolean) -> Unit,
    val onSetHideHomeHookType: (Boolean) -> Unit,
    val onSetEnableNavigationBadge: (Boolean) -> Unit,
    val onSetEnablePredictiveBack: (Boolean) -> Unit,
    val onSetPageScale: (Float) -> Unit,
    val onSetModuleDescriptionMaxLines: (Int) -> Unit,
    val onSetAutoJailbreak: (Boolean) -> Unit,
    val onSetUseSoftReboot: (Boolean) -> Unit,
    val onSetAllowAnyDynamicManager: (Boolean) -> Unit,
    val onOpenCategory: (String) -> Unit,
    val onOpenAbout: () -> Unit,
)
