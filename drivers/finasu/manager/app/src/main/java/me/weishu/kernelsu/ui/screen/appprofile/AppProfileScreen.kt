package me.weishu.kernelsu.ui.screen.appprofile

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.util.CapabilityRepository
import me.weishu.kernelsu.ui.util.KsuCli
import me.weishu.kernelsu.ui.util.forceStopApp
import me.weishu.kernelsu.ui.util.getSepolicy
import me.weishu.kernelsu.ui.util.launchApp
import me.weishu.kernelsu.ui.util.restartApp
import me.weishu.kernelsu.ui.util.setSepolicy
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel
import me.weishu.kernelsu.ui.viewmodel.getTemplateInfoById

@Composable
fun AppProfileScreen(uid: Int) {
    val navigator = LocalNavigator.current
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val viewModel: SuperUserViewModel = viewModel()
    val appGroupState = remember(uid) {
        derivedStateOf {
            viewModel.uiState.value.groupedApps.find { it.uid == uid } ?: SuperUserViewModel.getGroupedApp(uid)
        }
    }
    val appGroup = appGroupState.value
    val primaryAppInfo = appGroup?.primary
    if (primaryAppInfo == null) {
        LaunchedEffect(Unit) {
            navigator.pop()
        }
        return
    }

    val packageName = primaryAppInfo.profileKey
    val sharedUserId = remember(uid) {
        primaryAppInfo.packageInfo.sharedUserId
            ?: appGroup.apps.firstOrNull { it.packageInfo.sharedUserId != null }?.packageInfo?.sharedUserId
            ?: ""
    }

    val initialProfile = remember(uid, packageName, primaryAppInfo.special) {
        Natives.getAppProfile(packageName, uid).let {
            if (primaryAppInfo.special) it.copy(allowSu = false) else it
        }
    }
    var profile by rememberSaveable(uid, packageName) {
        mutableStateOf(initialProfile)
    }
    val needsRules = initialProfile.allowSu && !primaryAppInfo.special
    var rulesLoaded by rememberSaveable(uid, packageName) { mutableStateOf(!needsRules) }
    val loadedRules = remember(uid, packageName, needsRules) { CompletableDeferred<String>() }
    val saveLock = remember(uid, packageName) { Mutex() }
    LaunchedEffect(loadedRules) {
        val rules = if (rulesLoaded) profile.rules else withContext(Dispatchers.IO) {
            getSepolicy(packageName)
        }
        profile = profile.copy(rules = rules)
        rulesLoaded = true
        loadedRules.complete(rules)
    }

    // Dynamic manager (§5): flags come from the kernel, the switch is gated by the
    // capability probe (§6.1) plus the advanced "allow any app" preference.
    val settingsRepo = remember { SettingsRepositoryImpl() }
    val dynamicManagerAvailable = remember(uid) { Natives.isDynamicManagerEnabled() }
    val allowAnyDynamicManager = remember(uid) { settingsRepo.allowAnyDynamicManager }
    var dynamicManagerFlags by rememberSaveable(uid) { mutableIntStateOf(0) }
    var dynamicManagerChecked by rememberSaveable(uid) { mutableStateOf(false) }
    var dynamicManagerBusy by remember(uid) { mutableStateOf(false) }
    LaunchedEffect(uid) {
        val flags = KsuCli.getDynamicManagerFlagsForUid(uid)
        dynamicManagerFlags = flags
        // Normalized upstream: GRANTED means the kernel honours this app, on
        // kernels without an authorized-appid list trust maps onto it.
        val granted = flags and Natives.DYNAMIC_MANAGER_FLAG_GRANTED != 0
        dynamicManagerChecked = granted
    }

    val isPresetManager = dynamicManagerFlags and Natives.DYNAMIC_MANAGER_FLAG_PRESET != 0
    val showDynamicManagerSwitch = dynamicManagerAvailable && !primaryAppInfo.special &&
            (allowAnyDynamicManager || dynamicManagerChecked || isPresetManager)

    val failToUpdateAppProfile = stringResource(R.string.failed_to_update_app_profile).format(primaryAppInfo.label)
    val failToUpdateSepolicy = stringResource(R.string.failed_to_update_sepolicy).format(primaryAppInfo.label)
    val suNotAllowed = stringResource(R.string.su_not_allowed).format(primaryAppInfo.label)
    val failedToSetDynamicManager = stringResource(R.string.dynamic_manager_set_failed).format(primaryAppInfo.label)
    val failedToDelDynamicManager = stringResource(R.string.dynamic_manager_del_failed).format(primaryAppInfo.label)
    val dynamicManagerSignatureUnavailable = stringResource(R.string.dynamic_manager_signature_unavailable).format(primaryAppInfo.label)

    fun showMessage(message: String) {
        scope.launch {
            snackbarHost.showSnackbar(message)
        }
    }

    val compat = if (showDynamicManagerSwitch && dynamicManagerChecked && KsuCli.dynamicManagerGrantsSupported()) {
        androidx.compose.runtime.key(uid) { dynamicCompatEditor(uid) }
    } else null
    val state = AppProfileUiState(
        uid = uid,
        packageName = packageName,
        profile = profile,
        appGroup = appGroup,
        sharedUserId = sharedUserId,
        isDynamicManager = dynamicManagerChecked,
        showDynamicManagerSwitch = showDynamicManagerSwitch,
        dynamicManagerEnabled = !dynamicManagerBusy,
        compatSummary = compat?.first,
        rulesLoaded = rulesLoaded,
    )

    val actions = AppProfileActions(
        onBack = dropUnlessResumed { navigator.pop() },
        onLaunchApp = ::launchApp,
        onForceStopApp = ::forceStopApp,
        onRestartApp = ::restartApp,
        onViewTemplate = { templateId ->
            scope.launch {
                val info = withContext(Dispatchers.IO) { getTemplateInfoById(templateId) }
                if (info != null && navigator.current() == Route.AppProfile(uid)) {
                    navigator.push(Route.TemplateEditor(info, true))
                }
            }
        },
        onManageTemplate = {
            navigator.push(Route.AppProfileTemplate)
        },
        onProfileChange = { updatedProfile ->
            val awaitingRules = !rulesLoaded
            val previousProfile = profile
            scope.launch {
                saveLock.withLock {
                    val expected = if (awaitingRules) previousProfile.copy(rules = loadedRules.await()) else previousProfile
                    if (profile != expected) return@withLock
                    val profileToSave = when {
                        primaryAppInfo.special -> updatedProfile.copy(allowSu = false)
                        awaitingRules -> updatedProfile.copy(rules = expected.rules)
                        else -> updatedProfile
                    }
                    if (profileToSave.allowSu && uid < 2000 && uid != 1000) {
                        showMessage(suNotAllowed)
                        return@withLock
                    }
                    withContext(NonCancellable) {
                        val error = withContext(Dispatchers.IO) {
                            when {
                                profileToSave.allowSu && !profileToSave.rootUseDefault &&
                                    profileToSave.rules.isNotEmpty() &&
                                    !setSepolicy(profileToSave.name, profileToSave.rules) -> failToUpdateSepolicy
                                !Natives.setAppProfile(profileToSave) -> failToUpdateAppProfile
                                else -> null
                            }
                        }
                        if (error != null) {
                            showMessage(error)
                        } else {
                            profile = profileToSave
                            viewModel.loadAppList()
                        }
                    }
                }
            }
        },
        onCompatClick = { compat?.second?.invoke() },
        onDynamicManagerChange = { checked ->
            scope.launch {
                dynamicManagerBusy = true
                try {
                    if (checked) {
                        // set-uid registers the certificate and authorizes the appid.
                        if (KsuCli.setDynamicManagerUid(uid)) {
                            dynamicManagerChecked = true
                            viewModel.loadAppList(force = true)
                        } else {
                            showMessage(failedToSetDynamicManager)
                        }
                    } else if (KsuCli.dynamicManagerGrantsSupported()) {
                        // Revoke only: the certificate stays registered, so the app
                        // keeps being recognized without being honoured.
                        if (KsuCli.ungrantDynamicManagerUid(uid)) {
                            dynamicManagerChecked = false
                            viewModel.loadAppList(force = true)
                        } else {
                            showMessage(failedToDelDynamicManager)
                        }
                    } else {
                        // Legacy kernel: dropping the signature is the only way to
                        // stop it from making every app that shares it a manager.
                        val signature = KsuCli.getDynamicManagerSignatureForUid(uid)
                        if (signature == null) {
                            showMessage(dynamicManagerSignatureUnavailable)
                            return@launch
                        }
                        if (KsuCli.deleteDynamicManager(signature)) {
                            dynamicManagerChecked = false
                            viewModel.loadAppList(force = true)
                        } else {
                            showMessage(failedToDelDynamicManager)
                        }
                    }
                } finally {
                    dynamicManagerBusy = false
                    // A dynamic grant/revoke can change who is a manager and may temporarily
                    // disturb the shell: re-read identity and re-probe root so the home layout and
                    // navigation stay consistent without restarting the app.
                    CapabilityRepository.refresh()
                }
            }
        },
    )

    if (LocalUiSkin.current == UiSkin.COUI) {
        AppProfileScreenCoui(
            state = state,
            actions = actions,
            snackBarHost = snackbarHost,
        )
    } else {
        AppProfileScreenMaterial(
            state = state,
            actions = actions,
            snackBarHost = snackbarHost,
        )
    }
}
