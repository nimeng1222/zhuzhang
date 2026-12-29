package com.zhuzhang.app.data.update

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipFile

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String) : UpdateCheckResult()
    data object NoReleaseYet : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/** 拉起系统安装界面（ACTION_VIEW）的结果。 */
sealed class InstallLaunchResult {
    data object Launched : InstallLaunchResult()
    data object NeedsInstallPermission : InstallLaunchResult()
    data object NoInstaller : InstallLaunchResult()
    data class Failed(val message: String) : InstallLaunchResult()
}

/** 改走 PackageInstaller 会话的结果。 */
sealed class SessionInstallResult {
    data class Committed(val sessionId: Int) : SessionInstallResult()
    data object NeedsInstallPermission : SessionInstallResult()
    data class Failed(val message: String) : SessionInstallResult()
}

/** 系统安装会话回传的事件，供更新对话框订阅。 */
sealed class UpdateInstallEvent {
    data class NeedsUserAction(val intent: Intent) : UpdateInstallEvent()
    data object Succeeded : UpdateInstallEvent()
    data class Failed(val message: String) : UpdateInstallEvent()
}

object UpdateInstallEvents {
    const val ACTION_INSTALL_RESULT = "com.zhuzhang.app.action.UPDATE_INSTALL_RESULT"

    private val _events = MutableSharedFlow<UpdateInstallEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UpdateInstallEvent> = _events.asSharedFlow()

    internal fun publish(event: UpdateInstallEvent) {
        _events.tryEmit(event)
    }
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        if (detail.isNotBlank()) android.util.Log.i("ZhuzhangUpdate", "install session result: status=$status detail=$detail")
        val event = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm != null) {
                    UpdateInstallEvent.NeedsUserAction(confirm)
                } else {
                    UpdateInstallEvent.Failed("系统没有返回安装确认界面")
                }
            }

            PackageInstaller.STATUS_SUCCESS -> UpdateInstallEvent.Succeeded
            else -> UpdateInstallEvent.Failed(describeSessionFailure(status))
        }
        UpdateInstallEvents.publish(event)
    }
}

/** 系统返回的状态码翻成可读的中文；系统自带的英文详情只写日志，不进对话框。 */
private fun describeSessionFailure(status: Int): String = when (status) {
    PackageInstaller.STATUS_FAILURE_BLOCKED -> "安装被系统拦截，可能开启了安全守护、纯净模式或安装管控"
    PackageInstaller.STATUS_FAILURE_ABORTED -> "安装被中止，可能是在系统窗口里点了取消或拒绝"
    PackageInstaller.STATUS_FAILURE_INVALID -> "安装包无效"
    PackageInstaller.STATUS_FAILURE_CONFLICT -> "与已安装的应用冲突"
    PackageInstaller.STATUS_FAILURE_STORAGE -> "存储空间不足"
    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "与当前系统不兼容"
    PackageInstaller.STATUS_FAILURE_TIMEOUT -> "安装超时"
    else -> "安装失败（代码 $status）"
}

/** 下载文件的结构检查结果（纯 JVM 逻辑，单元测试可覆盖）。 */
data class ApkStructure(
    val entryCount: Int,
    val hasManifest: Boolean,
    val hasDex: Boolean
)

/** 安装包与已装应用的核对结果。 */
sealed class ApkCheckResult {
    data class Ok(val packageName: String, val versionCode: Long) : ApkCheckResult()
    data class Invalid(val reason: String) : ApkCheckResult()
    data class PackageMismatch(val found: String, val expected: String) : ApkCheckResult()
    data object SignatureMismatch : ApkCheckResult()
    data class TooOld(val found: Long, val installed: Long) : ApkCheckResult()

    val isOk: Boolean get() = this is Ok

    /** 对话框里展示的中文原因。 */
    val message: String
        get() = when (this) {
            is Ok -> "安装包校验通过"
            is Invalid -> reason
            is PackageMismatch -> "安装包的包名是「$found」，与已安装的「$expected」不一致"
            SignatureMismatch -> "安装包的签名证书与已安装的筑账不一致"
            is TooOld -> "安装包的版本号（$found）比已安装的（$installed）旧"
        }
}

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L
)

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

object VersionComparator {
    fun normalize(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
    }

    fun parseSegments(raw: String): List<Int> {
        val norm = normalize(raw)
        if (norm.isEmpty()) return listOf(0)
        return norm.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    fun compare(left: String, right: String): Int {
        val a = parseSegments(left)
        val b = parseSegments(right)
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun isNewer(remoteTag: String, currentVersion: String): Boolean {
        return compare(remoteTag, currentVersion) > 0
    }
}

object AppUpdater {
    private val json = Json { ignoreUnknownKeys = true }
    private const val APK_MIME = "application/vnd.android.package-archive"
    private const val MAX_REDIRECTS = 5
    private val DEX_ENTRY = Regex("classes\\d*\\.dex")

    fun repoWebUrl(owner: String, repo: String): String = "https://github.com/$owner/$repo"

    fun parseReleaseJson(rawJson: String): ReleaseInfo {
        val dto = json.decodeFromString<GitHubReleaseDto>(rawJson)
        val apkAsset = dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
        }
        val cleanVersion = VersionComparator.normalize(dto.tagName).ifBlank { dto.tagName }
        return ReleaseInfo(
            tagName = dto.tagName.ifBlank { "v$cleanVersion" },
            versionName = cleanVersion,
            title = dto.name.ifBlank { dto.tagName },
            releaseNotes = dto.body.trim().ifBlank { "包含体验优化与问题修复。" },
            htmlUrl = dto.htmlUrl,
            apkDownloadUrl = apkAsset?.browserDownloadUrl,
            apkFileName = apkAsset?.name,
            apkSizeBytes = apkAsset?.size ?: 0L,
            publishedAt = dto.publishedAt.take(10)
        )
    }

    suspend fun checkLatestRelease(
        owner: String,
        repo: String,
        currentVersion: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val apiUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ZhuZhang-Android/$currentVersion")
            }
            val code = conn.responseCode
            when (code) {
                200 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val release = parseReleaseJson(body)
                    if (VersionComparator.isNewer(release.tagName, currentVersion)) {
                        UpdateCheckResult.UpdateAvailable(release)
                    } else {
                        UpdateCheckResult.UpToDate(currentVersion, release.tagName)
                    }
                }
                404 -> UpdateCheckResult.NoReleaseYet
                403 -> UpdateCheckResult.Error("GitHub API 请求频率受限，请稍后再试或通过浏览器查看")
                else -> UpdateCheckResult.Error("检查更新失败（HTTP $code）")
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("无法连接 GitHub（请检查网络或代理）：${e.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * 下载目录放在 filesDir 下（不是 cacheDir），避免系统清理缓存或省空间时把安装包删掉。
     */
    fun updatesDir(context: Context): File = File(context.filesDir, "updates").apply { if (!exists()) mkdirs() }

    /**
     * Streams APK download to filesDir/updates/ with progress updates and atomic .part rename.
     * 跳转由自己跟随（HttpURLConnection 不跨协议跟随），并在落盘前核对状态码、类型、文件头和大小。
     */
    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val downloadUrl = release.apkDownloadUrl ?: error("该版本未附带 APK 安装包，请使用浏览器打开下载页")
        val safeName = (release.apkFileName ?: "zhuzhang-${release.versionName}.apk")
            .replace(Regex("[^a-zA-Z0-9._\\-\\u4e00-\\u9fa5]"), "_")
        if (!safeName.endsWith(".apk", ignoreCase = true)) {
            error("该版本的安装包文件名异常（${release.apkFileName}），请改用浏览器打开")
        }
        val updatesDir = updatesDir(context)
        val targetFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")
        // 同目录下只保留当前版本：旧的安装包和上次残留的分片先清掉
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.name != safeName && existing.name != partFile.name) existing.delete()
        }

        var conn: HttpURLConnection? = null
        try {
            var current = URL(downloadUrl)
            var hops = 0
            var active = openDownloadConnection(current)
            conn = active
            var code = active.responseCode
            while (code in 300..399) {
                val location = active.getHeaderField("Location")
                active.disconnect()
                conn = null
                if (location.isNullOrBlank()) error("下载跳转缺少目标地址，请改用浏览器打开")
                if (++hops > MAX_REDIRECTS) error("下载跳转次数过多，请改用浏览器打开")
                current = URL(current, location)
                active = openDownloadConnection(current)
                conn = active
                code = active.responseCode
            }
            val connection = active
            if (code != 200) {
                error("下载失败（HTTP $code），可改用浏览器打开")
            }
            val contentType = connection.contentType?.lowercase(Locale.US).orEmpty()
            if (contentType.startsWith("text/")) {
                error("下载到的是网页而不是安装包，可能需要登录或被网络拦截，请改用浏览器打开")
            }
            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloaded = 0L
            var lastEmitTime = 0L

            connection.inputStream.use { input ->
                val head = ByteArray(4)
                var headLen = 0
                while (headLen < head.size) {
                    val read = input.read(head, headLen, head.size - headLen)
                    if (read < 0) break
                    headLen += read
                }
                if (headLen < head.size || head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte()) {
                    error("下载到的不是 APK 安装包（文件头不是 ZIP），可能被网络拦截，请改用浏览器打开")
                }
                FileOutputStream(partFile).use { output ->
                    output.write(head, 0, headLen)
                    downloaded = headLen.toLong()
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 120L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmitTime = now
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            onProgress(downloaded, maxOf(totalBytes, downloaded))
            if (totalBytes > 0L && downloaded != totalBytes) {
                error("下载不完整（$downloaded / $totalBytes 字节），请重新下载")
            }
            if (release.apkSizeBytes > 0L && downloaded != release.apkSizeBytes) {
                error("下载大小与发布记录不符（$downloaded / ${release.apkSizeBytes} 字节），请重新下载")
            }
            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            targetFile
        } catch (t: Throwable) {
            runCatching { if (partFile.exists()) partFile.delete() }
            throw t
        } finally {
            conn?.disconnect()
        }
    }

    private fun openDownloadConnection(url: URL): HttpURLConnection =
        (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "ZhuZhang-Android")
        }

    /**
     * 结构检查：文件头是 ZIP、末尾有中央目录结束记录、每个条目都能解压且 CRC 与目录记录一致，
     * 并且包含 AndroidManifest.xml 和 classes.dex。损坏、截断、网页都会返回 null。
     */
    fun inspectApkStructure(file: File): ApkStructure? {
        if (!file.isFile) return null
        val length = file.length()
        if (length < 4L) return null
        val head = ByteArray(4)
        try {
            RandomAccessFile(file, "r").use { raf -> raf.readFully(head) }
        } catch (e: Exception) {
            return null
        }
        if (head[0] != 0x50.toByte() || head[1] != 0x4B.toByte() || head[2] != 0x03.toByte() || head[3] != 0x04.toByte()) {
            return null
        }
        if (!hasEndOfCentralDirectory(file, length)) return null

        var count = 0
        var hasManifest = false
        var hasDex = false
        try {
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                val buffer = ByteArray(64 * 1024)
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    count++
                    val name = entry.name
                    if (name == "AndroidManifest.xml") hasManifest = true
                    if (DEX_ENTRY.matches(name)) hasDex = true
                    val crc = CRC32()
                    var total = 0L
                    zip.getInputStream(entry).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            crc.update(buffer, 0, read)
                            total += read
                        }
                    }
                    if (total != entry.size) return null
                    if (crc.value != entry.crc) return null
                }
            }
        } catch (e: Exception) {
            return null
        }
        if (count == 0) return null
        return ApkStructure(count, hasManifest, hasDex)
    }

    private fun hasEndOfCentralDirectory(file: File, length: Long): Boolean {
        val window = minOf(length, 65_557L).toInt()
        val tail = ByteArray(window)
        try {
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(length - window)
                raf.readFully(tail)
            }
        } catch (e: Exception) {
            return false
        }
        var i = tail.size - 22
        while (i >= 0) {
            if (tail[i] == 0x50.toByte() && tail[i + 1] == 0x4B.toByte() &&
                tail[i + 2] == 0x05.toByte() && tail[i + 3] == 0x06.toByte()
            ) {
                return true
            }
            i--
        }
        return false
    }

    /**
     * 拉起安装器前的完整校验：文件存在且是有效 APK、包名与已装应用一致、签名证书与已装应用一致、
     * 版本号不比已装应用旧。任何一项不过都返回可读的中文原因，由调用方删除文件并提示重新下载。
     */
    fun verifyApkForInstall(context: Context, apkFile: File): ApkCheckResult {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return ApkCheckResult.Invalid("安装包文件不存在或为空")
        }
        val structure = inspectApkStructure(apkFile)
            ?: return ApkCheckResult.Invalid("不是完整的 APK 安装包（文件损坏或下载不完整）")
        if (!structure.hasManifest || !structure.hasDex) {
            val missing = if (!structure.hasManifest) "AndroidManifest.xml" else "classes.dex"
            return ApkCheckResult.Invalid("不是有效的 APK 安装包（缺少 $missing）")
        }
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = try {
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } catch (e: Exception) {
            null
        } ?: return ApkCheckResult.Invalid("系统无法解析这个安装包")

        val expected = context.packageName
        if (archive.packageName != expected) {
            return ApkCheckResult.PackageMismatch(archive.packageName, expected)
        }
        val installed = try {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(expected, flags)
        } catch (e: Exception) {
            null
        } ?: return ApkCheckResult.Invalid("无法读取已安装应用的信息")

        val installedDigests = signingDigests(installed)
        if (installedDigests.isEmpty() || signingDigests(archive) != installedDigests) {
            return ApkCheckResult.SignatureMismatch
        }
        val archiveVersion = PackageInfoCompat.getLongVersionCode(archive)
        val installedVersion = PackageInfoCompat.getLongVersionCode(installed)
        if (archiveVersion < installedVersion) {
            return ApkCheckResult.TooOld(archiveVersion, installedVersion)
        }
        return ApkCheckResult.Ok(archive.packageName, archiveVersion)
    }

    private fun signingDigests(info: PackageInfo): Set<String> {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            val signers = signingInfo.apkContentsSigners
            if (signers.isNullOrEmpty()) return emptySet()
            signers
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: return emptySet()
        }
        return signatures.map { sha256Hex(it.toByteArray()) }.toSet()
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /**
     * 用 ACTION_VIEW 拉起系统安装界面。URI 同时放在 data 和 ClipData 上，并授予读写权限；
     * 先确认有应用能处理（没有就返回 NoInstaller，由调用方改走 PackageInstaller 会话）。
     */
    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return InstallLaunchResult.Failed("安装包文件不存在或为空，请重新下载")
        }
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !pm.canRequestPackageInstalls()) {
            return InstallLaunchResult.NeedsInstallPermission
        }
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        } catch (e: Exception) {
            return InstallLaunchResult.Failed("无法为安装包生成访问地址：${e.message ?: e.javaClass.simpleName}")
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            clipData = ClipData.newUri(context.contentResolver, apkFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) == null) {
            return InstallLaunchResult.NoInstaller
        }
        return try {
            context.startActivity(intent)
            InstallLaunchResult.Launched
        } catch (e: ActivityNotFoundException) {
            InstallLaunchResult.NoInstaller
        } catch (e: Exception) {
            InstallLaunchResult.Failed("拉起系统安装界面失败：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /**
     * 改走 PackageInstaller 会话：把安装包写进会话并提交，系统会弹出安装确认界面。
     * 结果通过 [UpdateInstallEvents] 回传。
     */
    fun installViaPackageInstaller(context: Context, apkFile: File): SessionInstallResult {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return SessionInstallResult.Failed("安装包文件不存在或为空，请重新下载")
        }
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !pm.canRequestPackageInstalls()) {
            return SessionInstallResult.NeedsInstallPermission
        }
        var session: PackageInstaller.Session? = null
        return try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
            }
            val installer = pm.packageInstaller
            val sessionId = installer.createSession(params)
            val opened = installer.openSession(sessionId)
            session = opened
            opened.openWrite("base.apk", 0, apkFile.length()).use { output ->
                apkFile.inputStream().use { input -> input.copyTo(output) }
                opened.fsync(output)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent(context, UpdateInstallReceiver::class.java)
                    .setAction(UpdateInstallEvents.ACTION_INSTALL_RESULT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            opened.commit(pending.intentSender)
            SessionInstallResult.Committed(sessionId)
        } catch (e: Exception) {
            SessionInstallResult.Failed("系统安装器无法接手这个安装包：${e.message ?: e.javaClass.simpleName}")
        } finally {
            runCatching { session?.close() }
        }
    }

    fun deleteQuietly(file: File?) {
        runCatching { if (file != null && file.exists()) file.delete() }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        }
    }
}
