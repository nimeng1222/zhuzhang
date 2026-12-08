package com.zhuzhang.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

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

sealed class InstallLaunchResult {
    data object Launched : InstallLaunchResult()
    data object NeedsInstallPermission : InstallLaunchResult()
    data class Failed(val message: String) : InstallLaunchResult()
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
     * Streams APK download to cacheDir/updates/ with progress updates and atomic .part rename.
     */
    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val downloadUrl = release.apkDownloadUrl ?: error("该版本未附带 APK 安装包，请使用浏览器打开下载页")
        val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
        val safeName = (release.apkFileName ?: "zhuzhang-${release.versionName}.apk")
            .replace(Regex("[^a-zA-Z0-9._\\-\\u4e00-\\u9fa5]"), "_")
        val targetFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ZhuZhang-Android")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                error("下载失败（HTTP $code），可改用浏览器打开下载")
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloaded = 0L
            var lastEmitTime = 0L

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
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

    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) {
            return InstallLaunchResult.Failed("安装包文件不存在，请重新下载")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            return InstallLaunchResult.NeedsInstallPermission
        }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        }.getOrElse {
            InstallLaunchResult.Failed("无法拉起系统安装器：${it.message}")
        }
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
