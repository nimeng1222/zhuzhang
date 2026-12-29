package com.zhuzhang.app.ui.components

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zhuzhang.app.data.update.AppUpdater
import com.zhuzhang.app.data.update.InstallLaunchResult
import com.zhuzhang.app.data.update.SessionInstallResult
import com.zhuzhang.app.data.update.UpdateInstallEvent
import com.zhuzhang.app.data.update.UpdateInstallEvents
import com.zhuzhang.app.ui.state.UpdateUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 用生命周期判断 App 是否在前台（比窗口焦点稳：无窗口的模拟器上窗口永远拿不到焦点）。
 */
private fun Activity.isResumedNow(): Boolean =
    (this as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true

/**
 * 在线更新对话框。
 *
 * 下载完成后的状态、失败原因和出路都放在更新内容上方，不随说明滚动，也不会只发 snackbar：
 * - 拉起安装器前先校验安装包（结构、包名、签名），不通过就删除并提示重新下载；
 * - ACTION_VIEW 拉起后确认安装界面是否真的弹出，没弹出就给出重试、改用系统安装器、浏览器下载三条出路；
 * - 下载完成时如果 App 不在前台，等回到前台再自动拉起（后台启动 Activity 会被系统静默丢弃）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateDialog(
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallAttempted: () -> Unit,
    onInvalidApk: (String) -> Unit
) {
    val release = updateState.availableRelease ?: return
    val p = ZhuZhangTheme.palette
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner: LifecycleOwner = (activity as? LifecycleOwner) ?: LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var installing by remember { mutableStateOf(false) }
    var installProblem by remember { mutableStateOf<String?>(null) }
    var sessionNotice by remember { mutableStateOf<String?>(null) }
    var needsPermission by remember { mutableStateOf(false) }
    var autoLaunchPending by remember { mutableStateOf(false) }
    var autoLaunchConsumed by remember { mutableStateOf(false) }

    val apkFile = updateState.downloadedApkFile
    val apkReady = apkFile != null && !updateState.isDownloading

    fun openReleasePage() {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { installProblem = "无法打开浏览器：${it.message ?: it.javaClass.simpleName}" }
    }

    suspend fun install(file: File, viaSession: Boolean) {
        installing = true
        installProblem = null
        sessionNotice = null
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                needsPermission = true
                return
            }
            needsPermission = false
            val check = withContext(Dispatchers.IO) { AppUpdater.verifyApkForInstall(context, file) }
            if (!check.isOk) {
                onInvalidApk(check.message)
                return
            }
            if (!viaSession) {
                when (val result = AppUpdater.launchApkInstaller(context, file)) {
                    InstallLaunchResult.Launched -> {
                        delay(1_500)
                        if (activity != null && activity.isResumedNow()) {
                            installProblem = "系统安装界面没有弹出，可能被系统或安全软件拦截。"
                        }
                        return
                    }

                    InstallLaunchResult.NeedsInstallPermission -> {
                        needsPermission = true
                        return
                    }

                    InstallLaunchResult.NoInstaller -> {
                        sessionNotice = "系统里没有能直接打开安装包的应用，已改用系统安装器。"
                    }

                    is InstallLaunchResult.Failed -> {
                        installProblem = result.message
                        return
                    }
                }
            }
            when (val result = withContext(Dispatchers.IO) { AppUpdater.installViaPackageInstaller(context, file) }) {
                is SessionInstallResult.Committed -> {
                    val prefix = sessionNotice?.plus(" ") ?: ""
                    sessionNotice = "${prefix}已交给系统安装器，请在弹出的窗口里确认安装。"
                }

                SessionInstallResult.NeedsInstallPermission -> needsPermission = true
                is SessionInstallResult.Failed -> installProblem = result.message
            }
        } finally {
            installing = false
        }
    }

    fun requestInstall(viaSession: Boolean) {
        val file = apkFile ?: return
        if (installing) return
        scope.launch { install(file, viaSession) }
    }

    // 下载完成自动拉起一次；App 不在前台时先记下，回到前台再拉起。
    // key 只用 apkFile：把 installAttempted 当 key 的话，标记它会触发重组并取消正在执行的 install()。
    LaunchedEffect(apkFile) {
        val file = apkFile
        if (file == null) {
            autoLaunchConsumed = false
            return@LaunchedEffect
        }
        if (autoLaunchConsumed || updateState.installAttempted || installing) return@LaunchedEffect
        autoLaunchConsumed = true
        onInstallAttempted()
        if (activity == null || activity.isResumedNow()) {
            install(file, viaSession = false)
        } else {
            autoLaunchPending = true
        }
    }

    DisposableEffect(lifecycleOwner, apkFile) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            val file = apkFile
            if (autoLaunchPending && file != null && !installing) {
                autoLaunchPending = false
                scope.launch { install(file, viaSession = false) }
            }
            if (needsPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                context.packageManager.canRequestPackageInstalls()
            ) {
                needsPermission = false
                sessionNotice = "已开启安装权限，点「立即安装」即可。"
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 系统安装会话的结果
    LaunchedEffect(Unit) {
        UpdateInstallEvents.events.collect { event ->
            when (event) {
                is UpdateInstallEvent.NeedsUserAction -> {
                    // 新系统会自己弹出确认窗口；只有我们仍在前台（说明没弹出）时才代为拉起
                    if (activity == null || activity.isResumedNow()) {
                        runCatching { context.startActivity(event.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            .onFailure { installProblem = "无法打开安装确认界面：${it.message ?: it.javaClass.simpleName}" }
                    }
                }

                UpdateInstallEvent.Succeeded -> {
                    installProblem = null
                    sessionNotice = "系统已完成安装。"
                }

                is UpdateInstallEvent.Failed -> {
                    sessionNotice = null
                    installProblem = event.message
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!updateState.isDownloading && !installing) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("发现新版本 ${release.tagName}", style = MaterialTheme.typography.titleLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(text = "当前 v${updateState.currentVersion}", bg = p.chipBg, fg = p.chipFg)
                    Text("→", color = p.textMuted, style = MaterialTheme.typography.labelSmall)
                    StatusPill(text = "最新 ${release.tagName}", bg = p.accentSoft, fg = p.accent)
                    if (release.apkSizeBytes > 0L) {
                        StatusPill(text = AppUpdater.formatFileSize(release.apkSizeBytes), bg = p.chipBg, fg = p.textMuted)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (release.publishedAt.isNotBlank()) {
                    Text(
                        text = "发布日期：${release.publishedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }

                // —— 状态区：放在更新内容之前，不随说明滚动 ——
                when {
                    updateState.isDownloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val frac = updateState.downloadFraction
                            if (frac != null) {
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = p.accent,
                                    trackColor = p.trackMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = p.accent,
                                    trackColor = p.trackMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                            val progressLabel = buildString {
                                append("正在下载安装包 ")
                                append(AppUpdater.formatFileSize(updateState.downloadedBytes))
                                if (updateState.totalBytes > 0L) {
                                    append(" / ${AppUpdater.formatFileSize(updateState.totalBytes)}")
                                    val pct = ((updateState.downloadedBytes * 100L) / updateState.totalBytes).coerceIn(0L, 100L)
                                    append(" ($pct%)")
                                }
                            }
                            Text(progressLabel, style = MaterialTheme.typography.labelSmall, color = p.textSecondary)
                        }
                    }

                    installing -> Text(
                        text = "正在校验安装包并打开系统安装界面…",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textSecondary
                    )

                    apkReady -> Text(
                        text = "安装包已就绪，点「立即安装」即可无损覆盖升级（保留全部本地账单）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.green
                    )
                }

                if (needsPermission && !updateState.isDownloading) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.orangeSoft)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "首次在应用内更新需授权「允许安装未知应用」，开启后返回再点「立即安装」即可。",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.orange
                        )
                        TextButton(
                            onClick = { AppUpdater.openUnknownSourcesSettings(context) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("前往开启安装权限 ›", color = p.accent, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "如果系统设置里没有这个开关，或开启后仍无法安装，请在浏览器下载后手动安装。",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.textMuted
                        )
                    }
                }

                sessionNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.accentSoft)
                            .padding(10.dp)
                    )
                }

                installProblem?.let { problem ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.redSoft)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "安装没有成功：$problem",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.redText
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { requestInstall(viaSession = false) },
                                enabled = apkReady && !installing,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("重试", color = p.accent, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = { requestInstall(viaSession = true) },
                                enabled = apkReady && !installing,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("改用系统安装器", color = p.accent, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = { openReleasePage() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("浏览器下载", color = p.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = "手动安装：用浏览器下载 ${release.apkFileName ?: "安装包"}，在系统文件管理器里打开它，选择覆盖安装；不要卸载旧版。",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.textMuted
                        )
                    }
                }

                updateState.errorMessage?.let { message ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.redSoft)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = message, style = MaterialTheme.typography.bodySmall, color = p.redText)
                        Text(
                            text = "可以点「立即下载更新」重新下载，或在浏览器打开下载页手动安装。",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.textMuted
                        )
                    }
                }

                // —— 更新内容：可滚动，状态区永远留在上面 ——
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.chipBg)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("更新内容", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textPrimary
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        },
        confirmButton = {
            when {
                updateState.isDownloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text("取消下载", color = p.red, fontWeight = FontWeight.Bold)
                    }
                }

                apkReady -> {
                    TextButton(
                        onClick = { requestInstall(viaSession = false) },
                        enabled = !installing
                    ) {
                        Text(
                            text = if (installing) "正在打开…" else "立即安装",
                            color = p.accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                release.apkDownloadUrl != null -> {
                    TextButton(onClick = onStartDownload) {
                        Text("立即下载更新", color = p.accent, fontWeight = FontWeight.Bold)
                    }
                }

                else -> {
                    TextButton(onClick = {
                        openReleasePage()
                        onDismiss()
                    }) {
                        Text("前往 GitHub 下载", color = p.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            Row {
                if (release.htmlUrl.isNotBlank() && !updateState.isDownloading) {
                    TextButton(onClick = { openReleasePage() }) {
                        Text("浏览器打开", color = p.textSecondary)
                    }
                }
                if (!updateState.isDownloading) {
                    TextButton(onClick = onDismiss) {
                        Text("稍后再说", color = p.textMuted)
                    }
                }
            }
        }
    )
}
