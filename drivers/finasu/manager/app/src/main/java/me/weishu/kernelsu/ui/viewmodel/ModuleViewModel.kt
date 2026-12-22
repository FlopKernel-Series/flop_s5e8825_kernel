package me.weishu.kernelsu.ui.viewmodel

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.Module
import me.weishu.kernelsu.data.model.ModuleNameOrder
import me.weishu.kernelsu.data.model.ModuleSortFacts
import me.weishu.kernelsu.data.model.ModuleSortGroup
import me.weishu.kernelsu.data.model.ModuleUpdateInfo
import me.weishu.kernelsu.data.model.moduleSortComparator
import me.weishu.kernelsu.data.model.moved
import me.weishu.kernelsu.modulebanner.ApmBannerSlot
import me.weishu.kernelsu.modulebanner.ModuleBannerCache
import me.weishu.kernelsu.data.model.reconcileCustomOrder
import me.weishu.kernelsu.data.repository.ModuleRepository
import me.weishu.kernelsu.data.repository.ModuleRepositoryImpl
import me.weishu.kernelsu.data.repository.SettingsRepository
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.component.SearchStatus
import me.weishu.kernelsu.ui.screen.module.ModuleConfirmDialogState
import me.weishu.kernelsu.ui.screen.module.ModuleConfirmRequest
import me.weishu.kernelsu.ui.screen.module.ModuleEffect
import me.weishu.kernelsu.ui.screen.module.ModuleUiState
import me.weishu.kernelsu.ui.util.PinyinUtil
import me.weishu.kernelsu.ui.util.hasMagisk
import okhttp3.Request
import java.text.Collator
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import me.weishu.kernelsu.ui.util.mutateModuleActivation
import me.weishu.kernelsu.ui.util.uninstallModule as uninstallModuleUtil

class ModuleViewModel(
    private val repo: ModuleRepository = ModuleRepositoryImpl(),
    private val settingsRepo: SettingsRepository = SettingsRepositoryImpl()
) : ViewModel() {

    companion object {
        private const val TAG = "ModuleViewModel"
    }

    private data class ModuleUpdateSignature(
        val updateJson: String,
        val versionCode: Int,
        val enabled: Boolean,
        val update: Boolean,
        val remove: Boolean
    )

    private data class ModuleUpdateCache(
        val signature: ModuleUpdateSignature,
        val info: ModuleUpdateInfo
    )

    private val _uiState = MutableStateFlow(ModuleUiState())
    val uiState: StateFlow<ModuleUiState> = _uiState.asStateFlow()

    // One-shot UI events (toast/snackbar): buffered Channel, never dropped/duplicated/overwritten
    private val _moduleEvent = Channel<ModuleEffect>(Channel.BUFFERED)
    val moduleEvent: Flow<ModuleEffect> = _moduleEvent.receiveAsFlow()

    private val updateInfoMutex = Mutex()
    private var updateInfoCache: MutableMap<String, ModuleUpdateCache> = mutableMapOf()
    private val updateInfoInFlight = mutableSetOf<String>()
    private val searchQuery = MutableStateFlow("")

    private val collator = Collator.getInstance(Locale.getDefault())

    private var fetchJob: Job? = null

    var isNeedRefresh = false
        private set

    init {
        viewModelScope.launchSearchQueryCollector(searchQuery, ::applySearchText)
    }

    fun markNeedRefresh() {
        isNeedRefresh = true
    }

    fun initializePreferences() {
        val enabled = settingsRepo.moduleSortCustomOrderEnabled
        _uiState.update {
            it.copy(
                checkModuleUpdate = settingsRepo.checkModuleUpdate,
                sortGroups = settingsRepo.moduleSortGroups,
                sortEnabledFirst = settingsRepo.moduleSortEnabledFirst,
                sortNameOrder = settingsRepo.moduleSortNameOrder,
                customOrder = settingsRepo.moduleSortCustomOrder,
                customOrderEnabled = enabled,
            )
        }
        updateModuleList()
    }

    fun setSortGroup(group: ModuleSortGroup, selected: Boolean) {
        val newValue = if (selected) {
            _uiState.value.sortGroups + group
        } else {
            _uiState.value.sortGroups - group
        }
        settingsRepo.moduleSortGroups = newValue
        _uiState.update { it.copy(sortGroups = newValue) }
        updateModuleList()
    }

    fun setSortEnabledFirst(enabled: Boolean) {
        settingsRepo.moduleSortEnabledFirst = enabled
        _uiState.update { it.copy(sortEnabledFirst = enabled) }
        updateModuleList()
    }

    fun setSortNameOrder(order: ModuleNameOrder) {
        val newValue = if (_uiState.value.sortNameOrder == order) ModuleNameOrder.Default else order
        settingsRepo.moduleSortNameOrder = newValue
        _uiState.update { it.copy(sortNameOrder = newValue) }
        updateModuleList()
    }

    fun setCustomOrderEnabled(enabled: Boolean) {
        val state = _uiState.value
        if (enabled) {
            val order = state.customOrder.ifEmpty { state.moduleList.map { it.id } }
            if (order != state.customOrder) {
                settingsRepo.moduleSortCustomOrder = order
                _uiState.update { it.copy(customOrder = order) }
            }
        }
        settingsRepo.moduleSortCustomOrderEnabled = enabled
        _uiState.update { it.copy(customOrderEnabled = enabled) }
        updateModuleList()
    }

    fun moveModule(from: Int, to: Int) {
        val state = _uiState.value
        if (!state.customOrderEnabled) return

        val reordered = state.moduleList.moved(from, to)
        if (reordered === state.moduleList) return

        _uiState.update {
            it.copy(moduleList = reordered, customOrder = reordered.map(Module::id))
        }
    }

    fun commitCustomOrder() {
        val state = _uiState.value
        if (!state.customOrderEnabled) return

        val reconciled = reconcileCustomOrder(state.customOrder, state.modules.map { it.id })
        if (reconciled != state.customOrder) {
            _uiState.update { it.copy(customOrder = reconciled) }
        }
        settingsRepo.moduleSortCustomOrder = reconciled
        updateModuleList()
    }

    fun resetCustomOrder() {
        settingsRepo.moduleSortCustomOrder = emptyList()
        settingsRepo.moduleSortCustomOrderEnabled = false
        _uiState.update { it.copy(customOrder = emptyList(), customOrderEnabled = false) }
        updateModuleList()
    }

    fun refreshEnvironmentState() {
        viewModelScope.launch {
            val magiskInstalled = withContext(Dispatchers.IO) { hasMagisk() }
            val isSafeMode = Natives.isSafeMode
            _uiState.update {
                it.copy(
                    magiskInstalled = magiskInstalled,
                    isSafeMode = isSafeMode,
                )
            }
        }
    }

    fun updateSearchStatus(status: SearchStatus) {
        val previous = _uiState.value.searchStatus
        _uiState.update { it.copy(searchStatus = status) }
        if (previous.searchText != status.searchText) {
            searchQuery.value = status.searchText
        }
    }

    fun updateSearchText(text: String) {
        updateSearchStatus(_uiState.value.searchStatus.copy(searchText = text))
    }

    private fun filterModules(modules: List<Module>, text: String): List<Module> {
        if (text.isEmpty()) return emptyList()

        return modules.filter {
            it.id.contains(text, true) || it.name.contains(text, true) ||
                    it.description.contains(text, true) || it.author.contains(text, true) ||
                    PinyinUtil.toPinyin(it.name).contains(text, true)
        }
    }

    private suspend fun applySearchText(text: String) {
        _uiState.update {
            it.copy(
                searchStatus = it.searchStatus.copy(
                    resultStatus = searchLoadingStatusFor(text)
                )
            )
        }

        if (text.isEmpty()) {
            updateModuleList()
            return
        }

        val result = withContext(Dispatchers.IO) {
            val state = _uiState.value
            filterModules(state.modules, text).sortedWith(moduleComparator(state))
        }

        _uiState.update {
            it.copy(
                searchResults = result,
                searchStatus = it.searchStatus.copy(
                    resultStatus = searchResultStatusFor(text, result.isEmpty())
                )
            )
        }
    }

    private fun updateModuleList(resort: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { state ->
                val searchText = state.searchStatus.searchText
                val shorted = if (resort || state.moduleList.isEmpty()) {
                    state.modules.sortedWith(moduleComparator(state))
                } else {
                    val byId = state.modules.associateBy { it.id }
                    val existingIds = state.moduleList.mapTo(HashSet()) { it.id }
                    state.moduleList.mapNotNull { byId[it.id] } + state.modules.filter { it.id !in existingIds }
                }
                val searchResults = filterModules(shorted, searchText)
                state.copy(
                    moduleList = shorted,
                    searchResults = searchResults,
                    searchStatus = state.searchStatus.copy(
                        resultStatus = searchResultStatusFor(searchText, searchResults.isEmpty())
                    )
                )
            }
        }
    }

    private fun Module.toSortFacts() = ModuleSortFacts(
        id = id,
        name = name,
        metaModule = metamodule,
        hasWebUi = hasWebUi,
        hasActionScript = hasActionScript,
        enabled = enabled,
    )

    private fun moduleComparator(state: ModuleUiState): Comparator<Module> {
        return compareBy<Module, ModuleSortFacts>(
            moduleSortComparator(
                collator,
                state.sortGroups,
                state.sortEnabledFirst,
                state.sortNameOrder,
                manualOrder = state.customOrder,
                editing = state.customOrderEnabled,
            ),
        ) { it.toSortFacts() }
    }

    private suspend fun loadModuleList(resort: Boolean): Boolean {
        val zygiskAvailable = settingsRepo.getFolkZygiskStatus().getOrNull()?.providesImplementation()
        val parsedModules = withContext(Dispatchers.IO) { repo.getModules() }.getOrElse {
            Log.e(TAG, "fetchModuleList: ", it)
            return false
        }

        withContext(Dispatchers.Main) {
            _uiState.update {
                it.copy(
                    modules = parsedModules,
                    hasLoaded = true,
                    zygiskAvailable = zygiskAvailable ?: it.zygiskAvailable,
                )
            }
            // Forget banners of modules that are no longer installed.
            ModuleBannerCache.prune(ApmBannerSlot, parsedModules.map { it.id }.toSet())
            // Keep a stored manual order in step with what is installed before re-sorting.
            reconcileStoredCustomOrder(parsedModules)
            // Trigger recalculation of moduleList
            updateModuleList(resort)
            isNeedRefresh = false
        }
        return true
    }

    private fun reconcileStoredCustomOrder(modules: List<Module>) {
        val current = _uiState.value.customOrder
        if (current.isEmpty()) return
        val reconciled = reconcileCustomOrder(current, modules.map { it.id })
        if (reconciled != current) {
            settingsRepo.moduleSortCustomOrder = reconciled
            _uiState.update { it.copy(customOrder = reconciled) }
        }
    }

    fun fetchModuleList(checkUpdate: Boolean = false, resort: Boolean = true) {
        fetchJob?.cancel()
        _uiState.update { it.copy(isRefreshing = true) }
        fetchJob = viewModelScope.launch {
            try {
                val start = SystemClock.elapsedRealtime()

                if (!loadModuleList(resort)) return@launch

                if (checkUpdate) syncModuleUpdateInfo(_uiState.value.modules)

                Log.i(TAG, "load cost: ${SystemClock.elapsedRealtime() - start}, modules: ${_uiState.value.modules.size}")
            } finally {
                if (isActive) _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private fun Module.toSignature(): ModuleUpdateSignature {
        return ModuleUpdateSignature(
            updateJson = updateJson,
            versionCode = versionCode,
            enabled = enabled,
            update = update,
            remove = remove
        )
    }

    suspend fun syncModuleUpdateInfo(modules: List<Module>) {
        if (!_uiState.value.checkModuleUpdate) return

        val modulesToFetch = mutableListOf<Triple<String, Module, ModuleUpdateSignature>>()
        val removedIds = mutableSetOf<String>()

        updateInfoMutex.withLock {
            val ids = modules.map { it.id }.toSet()
            updateInfoCache.keys.filter { it !in ids }.forEach { removedId ->
                removedIds += removedId
                updateInfoCache.remove(removedId)
                updateInfoInFlight.remove(removedId)
            }

            modules.forEach { module ->
                val signature = module.toSignature()
                val cached = updateInfoCache[module.id]
                if ((cached == null || cached.signature != signature) && updateInfoInFlight.add(module.id)) {
                    modulesToFetch += Triple(module.id, module, signature)
                }
            }
        }

        val fetchedEntries = coroutineScope {
            modulesToFetch.map { (id, module, signature) ->
                async {
                    val info = withTimeoutOrNull(5_000L.milliseconds) {
                        withContext(Dispatchers.IO) { checkUpdate(module) }
                    } ?: ModuleUpdateInfo.Empty
                    id to ModuleUpdateCache(signature, info)
                }
            }.awaitAll()
        }

        val changedEntries = mutableListOf<Pair<String, ModuleUpdateInfo>>()
        updateInfoMutex.withLock {
            fetchedEntries.forEach { (id, entry) ->
                val existing = updateInfoCache[id]
                if (existing == null || existing.signature != entry.signature || existing.info != entry.info) {
                    updateInfoCache[id] = entry
                    changedEntries += id to entry.info
                }
                updateInfoInFlight.remove(id)
            }
        }

        if (removedIds.isEmpty() && changedEntries.isEmpty()) {
            return
        }

        withContext(Dispatchers.Main) {
            _uiState.update { state ->
                val newMap = state.updateInfo.toMutableMap()
                removedIds.forEach { newMap.remove(it) }
                changedEntries.forEach { (id, info) ->
                    newMap[id] = info
                }
                state.copy(updateInfo = newMap)
            }
        }
    }

    fun requestUpdateConfirmation(module: Module, updateInfo: ModuleUpdateInfo) {
        viewModelScope.launch {
            val dialogState = buildUpdateConfirmDialogState(module, updateInfo)
            _uiState.update { it.copy(confirmDialogState = dialogState) }
        }
    }

    fun requestUninstallConfirmation(module: Module) {
        val res = ksuApp.resources
        _uiState.update {
            it.copy(
                confirmDialogState = ModuleConfirmDialogState(
                    request = ModuleConfirmRequest.Uninstall(module),
                    title = res.getString(R.string.module),
                    content = (if (module.metamodule) res.getString(R.string.metamodule_uninstall_confirm) else res.getString(R.string.module_uninstall_confirm)).format(
                        module.name
                    ),
                    confirm = res.getString(R.string.uninstall),
                    dismiss = res.getString(android.R.string.cancel),
                )
            )
        }
    }

    fun dismissConfirmRequest() {
        _uiState.update { it.copy(confirmDialogState = null) }
    }

    fun emitEffect(effect: ModuleEffect) {
        _moduleEvent.trySend(effect)
    }

    fun toggleModule(module: Module) {
        viewModelScope.launch {
            val res = ksuApp.resources
            val success = withContext(Dispatchers.IO) {
                mutateModuleActivation(module.id, enable = !module.enabled)
            }
            if (success) {
                fetchModuleList(checkUpdate = true, resort = false)
                emitEffect(ModuleEffect.SnackBar(res.getString(R.string.reboot_to_apply)))
            } else {
                val message = if (module.enabled) R.string.module_failed_to_disable else R.string.module_failed_to_enable
                emitEffect(ModuleEffect.SnackBar(res.getString(message).format(module.name)))
            }
        }
    }

    fun uninstallModule(module: Module) {
        viewModelScope.launch {
            val res = ksuApp.resources
            val success = withContext(Dispatchers.IO) {
                uninstallModuleUtil(module.id)
            }
            if (success) {
                fetchModuleList(checkUpdate = true, resort = false)
            }
            _uiState.update { it.copy(confirmDialogState = null) }
            emitEffect(
                ModuleEffect.SnackBar(
                    res.getString(
                        if (success) R.string.module_uninstall_success else R.string.module_uninstall_failed
                    ).format(module.name)
                )
            )
        }
    }

    fun undoUninstallModule(module: Module) {
        viewModelScope.launch {
            val res = ksuApp.resources
            val success = withContext(Dispatchers.IO) {
                mutateModuleActivation(module.id, undoUninstall = true)
            }
            if (success) {
                fetchModuleList(checkUpdate = true, resort = false)
            }
            emitEffect(
                ModuleEffect.SnackBar(
                    res.getString(
                        if (success) R.string.module_undo_uninstall_success else R.string.module_undo_uninstall_failed
                    ).format(module.name)
                )
            )
        }
    }

    private suspend fun buildUpdateConfirmDialogState(
        module: Module,
        updateInfo: ModuleUpdateInfo,
    ): ModuleConfirmDialogState {
        val res = ksuApp.resources
        val changelogUrl = updateInfo.changelog

        var changelog = ""

        if (changelogUrl.isNotBlank()) {
            withContext(Dispatchers.IO) {
                changelog = runCatching {
                    ksuApp.okhttpClient.newCall(
                        Request.Builder().url(changelogUrl).build()
                    ).execute().body.string()
                }.getOrDefault("")
            }
        }

        return ModuleConfirmDialogState(
            request = ModuleConfirmRequest.Update(
                module = module,
                downloadUrl = updateInfo.downloadUrl,
                fileName = "${module.name}-${updateInfo.version}.zip",
                expectedSize = updateInfo.expectedSize,
                expectedSha256 = updateInfo.expectedSha256,
            ),
            title = if (changelog.isNotBlank()) res.getString(R.string.module_changelog) else res.getString(R.string.module_update),
            content = changelog.ifBlank { res.getString(R.string.module_start_downloading).format(module.name) },
            markdown = changelog.isNotBlank(),
            html = false,
            confirm = res.getString(R.string.module_update),
        )
    }

    private suspend fun checkUpdate(m: Module): ModuleUpdateInfo {
        return repo.checkUpdate(m).getOrDefault(ModuleUpdateInfo.Empty)
    }
}
