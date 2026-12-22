package me.weishu.kernelsu.ui.util

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.Parcelable
import android.os.SystemClock
import android.provider.OpenableColumns
import android.system.Os
import android.util.Log
import androidx.core.content.ContextCompat
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ShellUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.core.tasks.BootKernelVersion
import me.weishu.kernelsu.core.tasks.ExtractImage
import me.weishu.kernelsu.core.tasks.ProbeResult
import me.weishu.kernelsu.core.utils.DataSourceChannel
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.data.model.FeatureChange
import me.weishu.kernelsu.data.modulestore.VerifiedDownloads
import me.weishu.kernelsu.data.modulestore.copyForInstall
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * @author weishu
 * @date 2023/1/1.
 */
private const val TAG = "KsuCli"

private fun getKsuDaemonPath(): String {
    return ksuApp.applicationInfo.nativeLibraryDir + File.separator + "libksud.so"
}

private fun String.shellQuote(): String = "'" + replace("'", "'\\''") + "'"

/**
 * Adds the granted bit when the kernel cannot know about it.
 *
 * A kernel without the authorized-appid list treats every trusted signature as a
 * dynamic manager, so the UI has to read the trusted bit there. With the list, a
 * trusted signature only means "recognized" and the granted bit decides.
 */
fun normalizeDynamicManagerFlags(flags: Int): Int {
    if (KsuCli.dynamicManagerGrantsSupported()) {
        return flags
    }
    return if (flags and Natives.DYNAMIC_MANAGER_FLAG_TRUSTED != 0) {
        flags or Natives.DYNAMIC_MANAGER_FLAG_GRANTED
    } else {
        flags
    }
}

data class FlashResult(val code: Int, val err: String, val showReboot: Boolean) {
    constructor(result: Shell.Result, showReboot: Boolean) : this(result.code, result.err.joinToString("\n"), showReboot)
    constructor(result: Shell.Result) : this(result, result.isSuccess)
}

object KsuCli {

    /** A dynamic-manager certificate as reported by `ksud dynamic get-sign --json`. */
    data class DynamicManagerSignature(
        val size: String,
        val hash: String,
    )

    /** Flags for the app owning [uid], or 0 when it is not a tracked candidate. */
    fun getDynamicManagerFlagsForUid(uid: Int): Int {
        val items = runCatching { Natives.getDynamicManagers() }.getOrDefault(IntArray(0))
        val appId = uid % 100000
        var index = 0
        while (index + 1 < items.size) {
            if (items[index] == appId) {
                return normalizeDynamicManagerFlags(items[index + 1])
            }
            index += 2
        }
        return 0
    }

    /**
     * Whether the kernel honours an authorized-appid list. Without it, sharing a
     * registered certificate is enough and the trusted bit is the manager badge.
     * The answer cannot change while the process lives, so probe it once.
     */
    private val grantsSupported: Boolean by lazy {
        runCatching { Natives.isDynamicManagerGrantsEnabled() }.getOrDefault(false)
    }

    fun dynamicManagerGrantsSupported(): Boolean = grantsSupported

    suspend fun dynamicCompat(uid: Int, update: JSONObject? = null): JSONObject? = withContext(Dispatchers.IO) {
        check(CapabilityRepository.currentPrivileged()) { "Permission denied" }
        val stdout = ArrayList<String>()
        val stderr = ArrayList<String>()
        val args = update?.let { " ${it.toString().shellQuote()}" }.orEmpty()
        val result = awaitRootShell().newJob()
            .add("${getKsuDaemonPath()} dynamic compat $uid$args")
            .to(stdout, stderr)
            .exec()
        if (!result.isSuccess) {
            val reason = stderr.joinToString("\n")
            if (update == null && ("E0001:" in reason || "unrecognized subcommand 'compat'" in reason)) {
                return@withContext null
            }
            error(reason.ifBlank { "ksud: ${result.code}" })
        }
        JSONObject(stdout.joinToString("\n"))
    }

    suspend fun getDynamicManagerSignatureForUid(uid: Int): DynamicManagerSignature? =
        withContext(Dispatchers.IO) {
            if (!CapabilityRepository.currentPrivileged()) {
                Log.w(TAG, "refusing dynamic get-sign: no manager identity or ready root")
                return@withContext null
            }
            val stdout = ArrayList<String>()
            val stderr = ArrayList<String>()
            val result = awaitRootShell().newJob()
                .add("${getKsuDaemonPath()} dynamic get-sign --json --uid $uid")
                .to(stdout, stderr)
                .exec()
            if (!result.isSuccess) {
                Log.w(TAG, "dynamic get-sign --uid $uid failed: ${stderr.joinToString("\n")}")
                return@withContext null
            }

            runCatching {
                val v2 = JSONObject(stdout.joinToString("\n")).getJSONObject("v2")
                if (!v2.optBoolean("has", false)) return@runCatching null
                val size = v2.optString("size").takeIf { it.isNotBlank() } ?: return@runCatching null
                val hash = v2.optString("hash").takeIf { it.isNotBlank() } ?: return@runCatching null
                DynamicManagerSignature(size, hash)
            }.getOrElse {
                Log.w(TAG, "Failed to parse dynamic manager signature for uid $uid", it)
                null
            }
        }

    suspend fun setDynamicManagerUid(uid: Int): Boolean = withContext(Dispatchers.IO) {
        // A revocation must be respected: never run a new privileged task on a stale identity.
        if (!CapabilityRepository.currentPrivileged()) {
            Log.w(TAG, "refusing dynamic set-uid $uid: no manager identity or ready root")
            return@withContext false
        }
        val result = awaitRootShell().newJob()
            .add("${getKsuDaemonPath()} dynamic set-uid $uid")
            .exec()
        Log.i(TAG, "dynamic set-uid $uid result: ${result.isSuccess}")
        result.isSuccess
    }

    /** Authorize an appid that is already registered, without touching its signature. */
    suspend fun grantDynamicManagerUid(uid: Int): Boolean = withContext(Dispatchers.IO) {
        if (!CapabilityRepository.currentPrivileged()) {
            Log.w(TAG, "refusing dynamic grant $uid: no manager identity or ready root")
            return@withContext false
        }
        val result = awaitRootShell().newJob()
            .add("${getKsuDaemonPath()} dynamic grant $uid")
            .exec()
        Log.i(TAG, "dynamic grant $uid result: ${result.isSuccess}")
        result.isSuccess
    }

    /** Revoke an appid: it stays recognized, it just stops being a manager. */
    suspend fun ungrantDynamicManagerUid(uid: Int): Boolean = withContext(Dispatchers.IO) {
        if (!CapabilityRepository.currentPrivileged()) {
            Log.w(TAG, "refusing dynamic ungrant $uid: no manager identity or ready root")
            return@withContext false
        }
        val result = awaitRootShell().newJob()
            .add("${getKsuDaemonPath()} dynamic ungrant $uid")
            .exec()
        Log.i(TAG, "dynamic ungrant $uid result: ${result.isSuccess}")
        result.isSuccess
    }

    suspend fun deleteDynamicManager(signature: DynamicManagerSignature): Boolean =
        withContext(Dispatchers.IO) {
            if (!CapabilityRepository.currentPrivileged()) {
                Log.w(TAG, "refusing dynamic del: no manager identity or ready root")
                return@withContext false
            }
            val result = awaitRootShell().newJob()
                .add("${getKsuDaemonPath()} dynamic del ${signature.size} ${signature.hash}")
                .exec()
            Log.i(TAG, "dynamic del ${signature.size} ${signature.hash} result: ${result.isSuccess}")
            result.isSuccess
        }
}

fun getRootShell(globalMnt: Boolean = false): Shell {
    return RootShell.obtain(globalMnt)
}

/**
 * Suspending accessor for privileged commands. It throws when no root shell can be obtained, so a
 * failed probe can never silently run a command on a non-root fallback shell.
 */
suspend fun awaitRootShell(globalMnt: Boolean = false): Shell = RootShell.awaitRoot(globalMnt)

/** Re-probe the cached root shell in the background (recovery entry point). */
fun probeRootShell(globalMnt: Boolean = false) {
    RootShell.probe(globalMnt)
}

inline fun <T> withNewRootShell(
    globalMnt: Boolean = false,
    block: Shell.() -> T
): T {
    return createRootShell(globalMnt).use(block)
}

fun Uri.getFileName(context: Context): String? {
    if (scheme == "file") return path?.let { File(it).name }
    var fileName: String? = null
    val contentResolver: ContentResolver = context.contentResolver
    val cursor: Cursor? = contentResolver.query(this, null, null, null, null)
    cursor?.use {
        if (it.moveToFirst()) {
            fileName = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        }
    }
    return fileName
}

fun createRootShell(globalMnt: Boolean = false): Shell {
    Shell.enableVerboseLogging = BuildConfig.DEBUG
    val builder = Shell.Builder.create()
    return try {
        if (globalMnt) {
            builder.build(getKsuDaemonPath(), "debug", "su", "-g")
        } else {
            builder.build(getKsuDaemonPath(), "debug", "su")
        }
    } catch (e: Throwable) {
        Log.w(TAG, "ksu failed: ", e)
        try {
            if (globalMnt) {
                builder.build("su", "-mm")
            } else {
                builder.build("su")
            }
        } catch (e: Throwable) {
            Log.e(TAG, "su failed: ", e)
            builder.build("/system/bin/sh")
        }
    }
}

fun execKsud(args: String, newShell: Boolean = false, globalMnt: Boolean = false): Boolean {
    return if (newShell) {
        withNewRootShell(globalMnt = globalMnt) {
            ShellUtils.fastCmdResult(this, "${getKsuDaemonPath()} $args")
        }
    } else {
        ShellUtils.fastCmdResult(getRootShell(globalMnt), "${getKsuDaemonPath()} $args")
    }
}

/**
 * Run a ksud command and return the full [Shell.Result] so callers can inspect
 * the exit code and stdout. Callers own the argument string; command tokens must
 * never be user-controlled.
 */
suspend fun execKsudResult(args: String): Shell.Result = withContext(Dispatchers.IO) {
    getRootShell().newJob()
        .add("${getKsuDaemonPath()} $args")
        .to(ArrayList<String>(), ArrayList<String>())
        .exec()
}

suspend fun getFeatureStatus(feature: String): String = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val out = shell.newJob()
        .add("${getKsuDaemonPath()} feature check $feature").to(ArrayList<String>(), null).exec().out
    out.firstOrNull()?.trim().orEmpty()
}

suspend fun getFeatureChanges(): List<FeatureChange> = withContext(Dispatchers.IO) {
    val result = execKsudResult("feature changes")
    if (!result.isSuccess) return@withContext emptyList()
    parseFeatureChanges(result.out.joinToString("\n"))
}

internal fun parseFeatureChanges(output: String): List<FeatureChange> {
    val json = runCatching { JSONObject(output) }.getOrNull() ?: return emptyList()
    val changes = json.optJSONArray("changes") ?: return emptyList()
    return buildList {
        for (index in 0 until changes.length()) {
            val change = changes.optJSONObject(index) ?: continue
            add(
                FeatureChange(
                    id = change.optInt("id"),
                    name = change.optString("name"),
                    expected = change.optLong("expected"),
                    actual = change.optLong("actual"),
                ),
            )
        }
    }
}

suspend fun getFeaturePersistValue(feature: String): Long? = readFeatureValue("--config $feature")

suspend fun getFeatureValue(feature: String): Long? = readFeatureValue(feature)

private suspend fun readFeatureValue(args: String): Long? = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val out = shell.newJob()
        .add("${getKsuDaemonPath()} feature get $args").to(ArrayList<String>(), null).exec().out
    val valueLine = out.firstOrNull { it.trim().startsWith("Value:") } ?: return@withContext null
    valueLine.substringAfter("Value:").trim().toLongOrNull()
}

fun install() {
    val start = SystemClock.elapsedRealtime()
    val libadbroot = File(ksuApp.applicationInfo.nativeLibraryDir, "libadbroot.so").absolutePath
    val result = runCatching {
        execKsud("install --libadbroot $libadbroot --data-path ${ksuApp.applicationInfo.deviceProtectedDataDir}", true)
    }.getOrElse {
        Log.w(TAG, "install failed: ", it)
        false
    }
    Log.w(TAG, "install result: $result, cost: ${SystemClock.elapsedRealtime() - start}ms")
}

fun listModules(): String {
    return runModuleList(getRootShell()).out.joinToString("\n").ifBlank { "[]" }
}

internal suspend fun readModuleList(): String {
    val result = runModuleList(awaitRootShell())
    check(result.isSuccess) { "module list failed: code=${result.code}" }
    return result.out.joinToString("\n")
}

private fun runModuleList(shell: Shell): Shell.Result = shell.newJob()
    .add("${getKsuDaemonPath()} module list").to(ArrayList(), null).exec()

fun getModuleCount(): Int {
    val result = listModules()
    runCatching {
        val array = JSONArray(result)
        return array.length()
    }.getOrElse { return 0 }
}

fun getSuperuserCount(): Int {
    return Natives.getSuperuserCount()
}

fun toggleModule(id: String, enable: Boolean): Boolean {
    val cmd = if (enable) {
        "module enable $id"
    } else {
        "module disable $id"
    }
    val result = execKsud(cmd, true)
    Log.i(TAG, "$cmd result: $result")
    return result
}

fun mutateModuleActivation(
    id: String,
    undoUninstall: Boolean = false,
    enable: Boolean = true,
): Boolean {
    val action = if (undoUninstall) "undo-uninstall" else if (enable) "enable" else "disable"
    val quotedId = "'" + id.replace("'", "'\"'\"'") + "'"
    val cmd = "module $action $quotedId"
    val result = execKsud(cmd, true)
    Log.i(TAG, "$cmd result: $result")
    return result
}

fun undoUninstallModule(id: String): Boolean {
    val cmd = "module undo-uninstall $id"
    val result = execKsud(cmd, true)
    Log.i(TAG, "undo uninstall module $id result: $result")
    return result
}

fun uninstallModule(id: String): Boolean {
    val cmd = "module uninstall $id"
    val result = execKsud(cmd, true)
    Log.i(TAG, "uninstall module $id result: $result")
    return result
}

private fun flashWithIO(
    cmd: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): Shell.Result {

    val executor = ContextCompat.getMainExecutor(ksuApp)
    val stdoutCallback = FlashOutputCollector(executor, onStdout)
    val stderrCallback = FlashOutputCollector(executor, onStderr)

    return withNewRootShell {
        newJob().add(cmd).to(stdoutCallback, stderrCallback).exec()
    }
}

fun flashAnyKernel(
    uri: Uri,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
    inactiveSlot: Boolean = false,
): FlashResult {
    var file: File? = null
    return try {
        check(rootAvailable()) { ksuApp.getString(R.string.install_anykernel_root_required) }
        val archive = File.createTempFile("anykernel3-", ".zip", ksuApp.cacheDir)
        file = archive
        val input = requireNotNull(ksuApp.contentResolver.openInputStream(uri)) {
            ksuApp.getString(R.string.install_anykernel_read_failed)
        }
        input.use { source -> archive.outputStream().use { source.copyTo(it) } }
        val quotedPath = "'" + archive.absolutePath.replace("'", "'\"'\"'") + "'"
        val inactiveArg = if (inactiveSlot) " --inactive-slot" else ""
        val result = flashWithIO(
            "${getKsuDaemonPath()} anykernel3 $quotedPath$inactiveArg",
            onStdout,
            onStderr,
        )
        FlashResult(result, result.isSuccess)
    } catch (e: Exception) {
        onStderr(e.toString())
        FlashResult(-1, e.message ?: ksuApp.getString(R.string.install_anykernel_read_failed), false)
    } finally {
        file?.delete()
    }
}

suspend fun flashModule(
    uri: Uri,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    return flashModuleBatch(listOf(uri), onStdout, onStderr)
}

/** Install every selected archive in order, stopping at the first failure. */
suspend fun flashModuleBatch(
    uris: List<Uri>,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
): FlashResult {
    val files = mutableListOf<File>()
    fun quote(value: String) = "'" + value.replace("'", "'\"'\"'") + "'"
    var needsReboot = false
    return try {
        require(uris.isNotEmpty()) { "No module archives selected" }
        for (uri in uris) {
            val file = File.createTempFile("module-", ".zip", ksuApp.cacheDir)
            files.add(file)
            requireNotNull(ksuApp.contentResolver.openInputStream(uri)) { "Cannot read module archive" }
                .use { source ->
                    val expected = if (uri.scheme == "file") {
                        VerifiedDownloads.expectedFor(File(ksuApp.filesDir, "verified_downloads"), File(requireNotNull(uri.path)))
                    } else null
                    copyForInstall(source, file, expected)
                }
            val result = flashWithIO(
                "${quote(getKsuDaemonPath())} module install ${quote(file.absolutePath)}",
                onStdout, onStderr,
            )
            if (!result.isSuccess) return FlashResult(result, needsReboot)
            needsReboot = moduleNeedsReboot(file) || needsReboot
        }
        FlashResult(0, "", needsReboot)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onStderr(e.toString())
        FlashResult(-1, e.message ?: e.toString(), needsReboot)
    } finally {
        files.forEach { it.delete() }
    }
}

private val MODULE_ID_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9._-]+$")

private fun moduleNeedsReboot(zip: File): Boolean {
    val id = runCatching {
        ZipFile(zip).use { archive ->
            val entry = archive.getEntry("module.prop") ?: return@use null
            archive.getInputStream(entry).reader(Charsets.UTF_8).use { reader ->
                java.util.Properties().apply { load(reader) }.getProperty("id")?.trim()
            }
        }
    }.getOrNull()
    if (id == null || id.length !in 2..64 || !MODULE_ID_REGEX.matches(id)) return true
    val dir = "/data/adb/modules/$id"
    return runCatching {
        !ShellUtils.fastCmdResult(getRootShell(), "[ -d $dir ] && [ ! -e $dir/update ]")
    }.getOrDefault(true)
}

fun runModuleAction(
    moduleId: String, onStdout: (String) -> Unit, onStderr: (String) -> Unit
): Boolean {
    if (!MODULE_ID_REGEX.matches(moduleId)) {
        Log.e(TAG, "runModuleAction: rejecting invalid module id: $moduleId")
        return false
    }
    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStdout(s ?: "")
        }
    }

    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    val result = withNewRootShell(true) {
        newJob().add("${getKsuDaemonPath()} module action '${moduleId}'")
            .to(stdoutCallback, stderrCallback).exec()
    }

    Log.i("KernelSU", "Module runAction result: $result")

    return result.isSuccess
}

fun restoreBoot(
    onStdout: (String) -> Unit, onStderr: (String) -> Unit
): FlashResult {
    val result = flashWithIO("${getKsuDaemonPath()} boot-restore -f", onStdout, onStderr)
    return FlashResult(result)
}

fun uninstallPermanently(
    onStdout: (String) -> Unit, onStderr: (String) -> Unit
): FlashResult {
    val result = flashWithIO("${getKsuDaemonPath()} uninstall --package-name ${BuildConfig.APPLICATION_ID}", onStdout, onStderr)
    return FlashResult(result)
}

@Parcelize
sealed class LkmSelection : Parcelable {
    @Parcelize
    data class LkmUri(val uri: Uri) : LkmSelection()

    @Parcelize
    data class KmiString(val value: String) : LkmSelection()

    @Parcelize
    data object KmiNone : LkmSelection()
}

private fun writeLkmFile(lkm: LkmSelection): File? {
    if (lkm !is LkmSelection.LkmUri) return null
    val file = File(ksuApp.cacheDir, "kernelsu-tmp-lkm.ko")
    ksuApp.contentResolver.openInputStream(lkm.uri)?.use { input ->
        file.outputStream().use { output -> input.copyTo(output) }
    }
    return file
}

private fun bootPatchFlags(
    allowShell: Boolean,
    enableAdb: Boolean,
    forceBackup: Boolean,
): String = buildString {
    if (allowShell) append(" --allow-shell")
    if (enableAdb) append(" --enable-adbd")
    if (forceBackup) append(" --backup")
}

fun installBoot(
    bootUri: Uri?,
    lkm: LkmSelection,
    ota: Boolean,
    partition: String?,
    allowShell: Boolean,
    enableAdb: Boolean,
    forceBackup: Boolean,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
): FlashResult {
    val resolver = ksuApp.contentResolver

    val bootFile = bootUri?.let { uri ->
        with(resolver.openInputStream(uri)) {
            val bootFile = File(ksuApp.cacheDir, "boot.img")
            bootFile.outputStream().use { output ->
                this?.copyTo(output)
            }

            bootFile
        }
    }

    var cmd = "boot-patch"

    cmd += if (bootFile == null) {
        // no boot.img, use -f to flash
        " -f"
    } else {
        " -b ${bootFile.absolutePath}"
    }
    cmd += bootPatchFlags(allowShell, enableAdb, forceBackup)

    if (ota) {
        cmd += " -u"
    }

    val lkmFile = writeLkmFile(lkm)
    if (lkmFile != null) {
        cmd += " -m ${lkmFile.absolutePath}"
    } else if (lkm is LkmSelection.KmiString) {
        cmd += " --kmi ${lkm.value}"
    }

    if (bootFile != null) {
        val downloadsDir =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        cmd += " -o $downloadsDir"
    }

    partition?.let { part ->
        cmd += " --partition $part"
    }

    val result = flashWithIO("${getKsuDaemonPath()} $cmd", onStdout, onStderr)
    Log.i("KernelSU", "install boot result: ${result.isSuccess}")

    bootFile?.delete()
    lkmFile?.delete()

    // if boot uri is empty, it is direct install, when success, we should show reboot button
    val showReboot = bootUri == null && result.isSuccess // we create a temporary val here, to avoid calc showReboot double
    if (showReboot) { // because we decide do not update ksud when startActivity
        install() // install ksud here
    }
    return FlashResult(result, showReboot)
}

fun downloadBoot(
    url: String,
    partition: String,
    lkm: LkmSelection,
    allowShell: Boolean,
    enableAdb: Boolean,
    forceBackup: Boolean,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
): FlashResult {
    val bootFile = File(ksuApp.cacheDir, "download-boot.img")
    var probedKmi: String? = null
    try {
        onStdout("- Downloading and extracting boot image")
        val channel = DataSourceChannel(newDownloadClient(), url)
        val magic = readMagic(channel)
        val image = ExtractImage(bootFile, onStdout)
        // Extract the KMI here while the payload is open. ZipFile closes the
        // channel it is built on, so probe on a separate channel.
        val probeChannel = DataSourceChannel(newDownloadClient(), url)
        probedKmi = try {
            if (magic == "CrAU") {
                ExtractImage.probePayload(
                    probeChannel,
                    withKmi = lkm is LkmSelection.KmiNone,
                    onProgress = onStdout,
                ).kmi
            } else {
                ExtractImage.probe(
                    probeChannel,
                    withKmi = lkm is LkmSelection.KmiNone,
                    onProgress = onStdout,
                ).kmi
            }
        } finally {
            probeChannel.close()
        }
        if (magic == "CrAU") {
            image.consumePayload(channel, partition)
        } else {
            image.consume(channel, partition)
        }
    } catch (e: Exception) {
        bootFile.delete()
        return FlashResult(-1, e.message ?: "Download failed", false)
    }

    // init_boot/vendor_boot carry no kernel, so their KMI comes from the
    // payload's boot probe and must be passed explicitly. A remote download
    // is unrelated to this device, so ksud must not use the local kernel.
    val autoKmi = if (lkm is LkmSelection.KmiNone) {
        (probedKmi ?: BootKernelVersion.parseKmiFromBoot(bootFile))?.also {
            onStdout("- Auto detected KMI: $it")
        }
    } else {
        null
    }
    if (autoKmi == null && lkm is LkmSelection.KmiNone) {
        bootFile.delete()
        return FlashResult(-1, "Failed to determine KMI from the package", false)
    }

    var cmd = "${getKsuDaemonPath()} boot-patch -b ${bootFile.absolutePath}"
    cmd += bootPatchFlags(allowShell, enableAdb, forceBackup)

    val lkmFile = writeLkmFile(lkm)
    if (lkmFile != null) {
        cmd += " -m ${lkmFile.absolutePath}"
    } else if (lkm is LkmSelection.KmiString) {
        cmd += " --kmi ${lkm.value}"
    }
    if (autoKmi != null) cmd += " --kmi $autoKmi"
    cmd += " --partition $partition"
    // ksud defaults to cwd, which is read-only in the su session; use Downloads.
    val downloadsDir =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    cmd += " -o $downloadsDir"

    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStdout(s ?: "")
        }
    }
    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    val result = Shell.getShell().newJob().add(cmd).to(stdoutCallback, stderrCallback).exec()
    lkmFile?.delete()
    bootFile.delete()
    return FlashResult(result, false)
}

suspend fun probeRemoteBootPartitions(url: String): ProbeResult = withContext(Dispatchers.IO) {
    Log.d(TAG, "probe start: $url")
    val channel = DataSourceChannel(newDownloadClient(), url)
    Log.d(TAG, "probe connected, size=${channel.size()}")
    val magic = readMagic(channel)
    Log.d(TAG, "probe magic: $magic")
    // Only list the partitions here; the KMI is extracted later when the
    // payload is downloaded for patching.
    val result = if (magic == "CrAU") {
        ExtractImage.probePayload(channel, withKmi = false)
    } else {
        ExtractImage.probe(channel, withKmi = false)
    }
    Log.d(TAG, "probe partitions: ${result.partitions}")
    result
}

private fun newDownloadClient(): OkHttpClient {
    return OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
}

private fun readMagic(channel: DataSourceChannel): String {
    val buffer = ByteBuffer.allocate(4)
    channel.read(buffer)
    channel.position(0)
    return String(buffer.array(), StandardCharsets.ISO_8859_1)
}

fun reboot(reason: String = "") {
    if (reason == "soft_reboot") {
        execKsud("soft-reboot", true, true)
        return
    }
    val shell = getRootShell()
    if (reason == "recovery") {
        // KEYCODE_POWER = 26, hide incorrect "Factory data reset" message
        ShellUtils.fastCmd(shell, "/system/bin/input keyevent 26")
    }
    ShellUtils.fastCmd(shell, "/system/bin/svc power reboot $reason || /system/bin/reboot $reason")
}

fun rootAvailable(): Boolean {
    return RootShell.isRootAvailable()
}

suspend fun getCurrentKmi(): String = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val cmd = "boot-info current-kmi"
    ShellUtils.fastCmd(shell, "${getKsuDaemonPath()} $cmd")
}

suspend fun getSupportedKmis(): List<String> = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val cmd = "boot-info supported-kmis"
    val out = shell.newJob().add("${getKsuDaemonPath()} $cmd").to(ArrayList(), null).exec().out
    out.filter { it.isNotBlank() }.map { it.trim() }
}

suspend fun isAbDevice(): Boolean = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val cmd = "boot-info is-ab-device"
    ShellUtils.fastCmd(shell, "${getKsuDaemonPath()} $cmd").trim().toBoolean()
}

suspend fun getDefaultPartition(): String = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    if (shell.isRoot) {
        val cmd = "boot-info default-partition"
        ShellUtils.fastCmd(shell, "${getKsuDaemonPath()} $cmd").trim()
    } else {
        if (!Os.uname().release.contains("android12-")) "init_boot" else "boot"
    }
}

suspend fun getSlotSuffix(ota: Boolean): String = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val cmd = if (ota) {
        "boot-info slot-suffix --ota"
    } else {
        "boot-info slot-suffix"
    }
    ShellUtils.fastCmd(shell, "${getKsuDaemonPath()} $cmd").trim()
}

suspend fun getAvailablePartitions(): List<String> = withContext(Dispatchers.IO) {
    val shell = getRootShell()
    val cmd = "boot-info available-partitions"
    val out = shell.newJob().add("${getKsuDaemonPath()} $cmd").to(ArrayList(), null).exec().out
    out.filter { it.isNotBlank() }.map { it.trim() }
}

fun hasMagisk(): Boolean {
    val shell = getRootShell(true)
    val result = shell.newJob().add("which magisk").exec()
    Log.i(TAG, "has magisk: ${result.isSuccess}")
    return result.isSuccess
}

fun isSepolicyValid(rules: String?): Boolean {
    if (rules == null) {
        return true
    }
    val shell = getRootShell()
    val result =
        shell.newJob().add("${getKsuDaemonPath()} sepolicy check ${rules.shellQuote()}").to(ArrayList(), null)
            .exec()
    return result.isSuccess
}

fun getSepolicy(pkg: String): String {
    val shell = getRootShell()
    val result =
        shell.newJob().add("${getKsuDaemonPath()} profile get-sepolicy ${pkg.shellQuote()}").to(ArrayList(), null)
            .exec()
    Log.i(TAG, "code: ${result.code}, out: ${result.out}, err: ${result.err}")
    return result.out.joinToString("\n")
}

fun setSepolicy(pkg: String, rules: String): Boolean {
    val shell = getRootShell()
    val result = shell.newJob().add("${getKsuDaemonPath()} profile set-sepolicy ${pkg.shellQuote()} ${rules.shellQuote()}")
        .to(ArrayList(), null).exec()
    Log.i(TAG, "set sepolicy result: ${result.code}")
    return result.isSuccess
}

fun listAppProfileTemplates(): List<String> {
    val shell = getRootShell()
    return shell.newJob().add("${getKsuDaemonPath()} profile list-templates").to(ArrayList(), null)
        .exec().out
}

fun getAppProfileTemplate(id: String): String {
    val shell = getRootShell()
    return shell.newJob().add("${getKsuDaemonPath()} profile get-template ${id.shellQuote()}")
        .to(ArrayList(), null).exec().out.joinToString("\n")
}

fun setAppProfileTemplate(id: String, template: String): Boolean {
    val shell = getRootShell()
    val cmd = """${getKsuDaemonPath()} profile set-template ${id.shellQuote()} ${template.shellQuote()}"""
    return shell.newJob().add(cmd)
        .to(ArrayList(), null).exec().isSuccess
}

fun deleteAppProfileTemplate(id: String): Boolean {
    val shell = getRootShell()
    return shell.newJob().add("${getKsuDaemonPath()} profile delete-template ${id.shellQuote()}")
        .to(ArrayList(), null).exec().isSuccess
}

fun forceStopApp(packageName: String, userId: Int? = null) {
    val shell = getRootShell()
    val userArg = userId?.let { " --user $it" } ?: ""
    val result = shell.newJob().add("am force-stop$userArg $packageName").exec()
    Log.i(TAG, "force stop $packageName result: $result")
}

fun launchApp(packageName: String, userId: Int? = null) {
    val shell = getRootShell()
    val userArg = userId?.let { " --user $it" } ?: ""
    val result =
        shell.newJob()
            .add("cmd package resolve-activity --brief$userArg $packageName | tail -n 1 | xargs cmd activity start-activity$userArg -n")
            .exec()
    Log.i(TAG, "launch $packageName result: $result")
}

fun restartApp(packageName: String, userId: Int? = null) {
    forceStopApp(packageName, userId)
    launchApp(packageName, userId)
}
