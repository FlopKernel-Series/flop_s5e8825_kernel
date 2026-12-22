package me.weishu.kernelsu.data.model

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import me.weishu.kernelsu.Natives

const val WEBVIEW_ZYGOTE_UID = 1053
const val WEBVIEW_ZYGOTE_PROFILE_KEY = "webview_zygote"

class InstalledPackage(
    val packageInfo: PackageInfo,
    val applicationInfo: ApplicationInfo,
    pm: PackageManager,
) {
    val packageName: String get() = packageInfo.packageName
    val uid: Int get() = applicationInfo.uid
    val label: String by lazy { applicationInfo.loadLabel(pm).toString() }
}

data class AppList(
    val webUIPackages: List<InstalledPackage>,
    val suApps: List<AppInfo>,
    val userIds: List<Int>,
)

@Parcelize
data class AppInfo(
    val label: String,
    val packageInfo: PackageInfo,
    val profile: Natives.Profile?,
    val profileKey: String = packageInfo.packageName,
    val special: Boolean = false,
    val dynamicManagerFlags: Int = 0,
) : Parcelable {
    val packageName: String
        get() = packageInfo.packageName

    val displayIdentifier: String
        get() = if (special) profileKey else packageName
    val uid: Int
        get() = packageInfo.applicationInfo!!.uid

    val isWebViewZygote: Boolean
        get() = special && uid == WEBVIEW_ZYGOTE_UID

    /**
     * Whether the kernel actually honours this app as a dynamic manager. Flags
     * arrive through `normalizeDynamicManagerFlags`, so kernels without an
     * authorized-appid list report trust as a grant.
     */
    val isDynamicManager: Boolean
        get() = dynamicManagerFlags and Natives.DYNAMIC_MANAGER_FLAG_GRANTED != 0
    val isPresetManager: Boolean
        get() = dynamicManagerFlags and Natives.DYNAMIC_MANAGER_FLAG_PRESET != 0

    val allowSu: Boolean
        get() = !isWebViewZygote && profile != null && profile.allowSu
    val hasCustomProfile: Boolean
        get() {
            if (profile == null) {
                return false
            }

            return if (isWebViewZygote) {
                !profile.nonRootUseDefault
            } else if (profile.allowSu) {
                !profile.rootUseDefault
            } else {
                !profile.nonRootUseDefault
            }
        }
}
