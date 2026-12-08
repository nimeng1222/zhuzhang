package com.zhuzhang.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.data.update.AppUpdater
import com.zhuzhang.app.data.update.InstallLaunchResult
import com.zhuzhang.app.ui.state.UpdateUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@Composable
fun UpdateDialog(
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val release = updateState.availableRelease ?: return
    val p = ZhuZhangTheme.palette
    val context = LocalContext.current
    var needsInstallPermissionPrompt by remember(release.tagName) { mutableStateOf(false) }

    fun triggerInstall() {
        val file = updateState.downloadedApkFile ?: return
        when (val res = AppUpdater.launchApkInstaller(context, file)) {
            InstallLaunchResult.Launched -> {
                needsInstallPermissionPrompt = false
            }
            InstallLaunchResult.NeedsInstallPermission -> {
                needsInstallPermissionPrompt = true
            }
            is InstallLaunchResult.Failed -> {
                onFeedback(res.message)
            }
        }
    }

    // Automatically launch system installer once download finishes
    LaunchedEffect(updateState.downloadedApkFile) {
        if (updateState.downloadedApkFile != null) {
            triggerInstall()
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!updateState.isDownloading) onDismiss()
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("发现新版本 ${release.tagName}", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(text = "当前 v${updateState.currentVersion}", bg = p.chipBg, fg = p.chipFg)
                    Text("→", color = p.textMuted, style = MaterialTheme.typography.labelSmall)
                    StatusPill(text = "最新 ${release.tagName}", bg = p.terracottaSoft, fg = p.terracotta)
                    if (release.apkSizeBytes > 0L) {
                        StatusPill(text = AppUpdater.formatFileSize(release.apkSizeBytes), bg = p.chipBg, fg = p.textMuted)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (release.publishedAt.isNotBlank()) {
                    Text(
                        text = "发布日期：${release.publishedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }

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

                if (updateState.isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val frac = updateState.downloadFraction
                        if (frac != null) {
                            LinearProgressIndicator(
                                progress = { frac },
                                color = p.terracotta,
                                trackColor = p.trackMuted,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        } else {
                            LinearProgressIndicator(
                                color = p.terracotta,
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
                } else if (updateState.downloadedApkFile != null) {
                    Text(
                        text = "安装包已就绪，点击下方「立即安装」即可无损覆盖升级（保留全部本地账单）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.paidGreen
                    )
                }

                if (needsInstallPermissionPrompt) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.dueOrangeSoft)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "首次在应用内更新需授权「允许安装未知应用」，开启后返回再点「立即安装」即可。",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.dueOrange
                        )
                        TextButton(onClick = { AppUpdater.openUnknownSourcesSettings(context) }) {
                            Text("前往开启安装权限 ›", color = p.terracotta, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (updateState.errorMessage != null) {
                    Text(
                        text = updateState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = p.overrunRed
                    )
                }
            }
        },
        confirmButton = {
            when {
                updateState.isDownloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text("取消下载", color = p.overrunRed, fontWeight = FontWeight.Bold)
                    }
                }
                updateState.downloadedApkFile != null -> {
                    TextButton(onClick = { triggerInstall() }) {
                        Text("立即安装", color = p.terracotta, fontWeight = FontWeight.Bold)
                    }
                }
                release.apkDownloadUrl != null -> {
                    TextButton(onClick = onStartDownload) {
                        Text("立即下载更新", color = p.terracotta, fontWeight = FontWeight.Bold)
                    }
                }
                else -> {
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))) }
                        onDismiss()
                    }) {
                        Text("前往 GitHub 下载", color = p.terracotta, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            Row {
                if (release.htmlUrl.isNotBlank() && !updateState.isDownloading) {
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))) }
                    }) {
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
