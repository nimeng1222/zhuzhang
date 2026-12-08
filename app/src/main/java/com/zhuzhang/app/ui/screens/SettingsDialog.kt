package com.zhuzhang.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.ThemeMode
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.components.StatusPill
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.state.UpdateUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import com.zhuzhang.app.ui.theme.parseHexColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    updateState: UpdateUiState,
    onBack: () -> Unit,
    onSaveConfig: (BudgetConfigEntity) -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (Long) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onLoadDemoData: () -> Unit,
    onClearAllData: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    val context = LocalContext.current
    val cfg = uiState.config

    var bookName by remember { mutableStateOf(cfg.bookName) }
    var budgetText by remember { mutableStateOf(MoneyFormat.fenToEditString(cfg.totalBudgetFen)) }
    var themeMode by remember { mutableStateOf(cfg.themeModeEnum()) }
    var methodsText by remember { mutableStateOf(cfg.customPaymentMethods) }
    var payersText by remember { mutableStateOf(cfg.customPayers) }
    var newCategoryName by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showLoadDemoConfirm by remember { mutableStateOf(false) }
    var pendingDeleteCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val colorCycle = listOf("#C85A32", "#4CAF88", "#3E7B9E", "#9B6B43", "#4E9A9A", "#5A6B9C", "#B87A56", "#7A6B99")

    fun currentSnapshot() = listOf(
        bookName.trim(),
        budgetText.trim(),
        themeMode.name,
        methodsText.trim(),
        payersText.trim()
    ).joinToString("|")

    var savedBaseline by remember { mutableStateOf(currentSnapshot()) }
    val hasUnsavedChanges = currentSnapshot() != savedBaseline

    fun attemptBack() {
        if (hasUnsavedChanges) showDiscardConfirm = true else onBack()
    }

    BackHandler {
        attemptBack()
    }

    fun submit(andReturn: Boolean) {
        val fen = MoneyFormat.parseYuanToFen(budgetText)
        if (fen == null || fen <= 0L) {
            errorMsg = "请输入有效的总预算金额"
            return
        }
        onSaveConfig(
            cfg.copy(
                bookName = bookName.trim().ifBlank { "新家装修账本" },
                totalBudgetFen = fen,
                themeMode = themeMode.name,
                customPaymentMethods = methodsText.trim(),
                customPayers = payersText.trim()
            )
        )
        savedBaseline = currentSnapshot()
        if (andReturn) onBack()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = p.canvas
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.navBg)
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { attemptBack() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = p.textPrimary)
            }
            Text("账本与预算设置", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
        }
        HorizontalDivider(color = p.border)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SurfaceCard(contentPadding = 14) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = bookName,
                        onValueChange = { bookName = it },
                        label = { Text("账本名称（如 阳光城120平新家）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it; errorMsg = null },
                        label = { Text("装修总预算（元）") },
                        prefix = { Text("¥ ", fontWeight = FontWeight.Bold, color = p.terracotta) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Text("界面主题（摩登陶土黑卡风）", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.chipBg)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            ThemeMode.SYSTEM to "跟随系统",
                            ThemeMode.LIGHT to "浅色模式",
                            ThemeMode.DARK to "暗黑模式"
                        ).forEach { (mode, label) ->
                            val sel = themeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) p.terracotta else Color.Transparent)
                                    .clickable { themeMode = mode }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (sel) Color.White else p.textSecondary)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = methodsText,
                        onValueChange = { methodsText = it },
                        label = { Text("付款方式选项（逗号分隔）") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = payersText,
                        onValueChange = { payersText = it },
                        label = { Text("付款人选项（逗号分隔）") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = p.overrunRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            SurfaceCard(contentPadding = 14) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("自定义装修大类", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = { Text("新增大类（如 智能家居 / 封阳台）") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        IconButton(
                            onClick = {
                                val cleaned = newCategoryName.trim()
                                if (cleaned.isNotEmpty()) {
                                    val color = colorCycle[uiState.categories.size % colorCycle.size]
                                    onSaveCategory(
                                        CategoryEntity(
                                            name = cleaned,
                                            iconKey = "category",
                                            colorHex = color,
                                            sortOrder = uiState.categories.size + 1
                                        )
                                    )
                                    newCategoryName = ""
                                }
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.terracottaSoft)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "添加大类", tint = p.terracotta)
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.categories.forEach { cat ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(p.chipBg)
                                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(cat.colorHex))
                                )
                                Text(cat.name, style = MaterialTheme.typography.labelSmall, color = p.textPrimary)
                                if (uiState.categories.size > 1) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "删除大类",
                                        tint = p.textMuted,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { pendingDeleteCategory = cat }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SurfaceCard(contentPadding = 14) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("账本数据工具", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (uiState.isCompletelyEmpty) {
                                    onLoadDemoData()
                                    onBack()
                                } else {
                                    showLoadDemoConfirm = true
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("载入示例数据", color = p.textPrimary)
                        }
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("清空全部数据", color = p.overrunRed)
                        }
                    }
                }
            }

            // About & Online Version Update Card
            SurfaceCard(contentPadding = 14) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(18.dp))
                            Text("关于筑账", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                text = "v${updateState.currentVersion} (${updateState.currentVersionCode})",
                                bg = p.chipBg,
                                fg = p.textPrimary
                            )
                            if (updateState.availableRelease != null) {
                                StatusPill(
                                    text = "有新版本",
                                    bg = p.terracottaSoft,
                                    fg = p.terracotta
                                )
                            }
                        }
                    }

                    Text(
                        text = "纯本地离线装修记账本 · 账单与凭证照片仅保存在本机，仅检查更新时连接 GitHub Releases。",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textMuted
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.chipBg)
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateState.repoUrl)))
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("GitHub 开源仓库", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            Text(
                                text = "${updateState.repoOwner}/${updateState.repoName}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = p.textPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "打开 GitHub",
                            tint = p.terracotta,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (updateState.lastCheckMessage != null) {
                        Text(
                            text = updateState.lastCheckMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (updateState.availableRelease != null) p.terracotta else p.textMuted
                        )
                    }

                    val hasUpdate = updateState.availableRelease != null
                    OutlinedButton(
                        enabled = !updateState.isChecking,
                        onClick = {
                            if (hasUpdate) onOpenUpdateDialog() else onCheckForUpdates()
                        },
                        border = BorderStroke(1.dp, if (hasUpdate) p.terracotta else p.border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (updateState.isChecking) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = p.terracotta,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text("正在检查更新…", color = p.textSecondary)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = if (hasUpdate) p.terracotta else p.textPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = if (hasUpdate) "发现新版本 ${updateState.availableRelease?.tagName} · 立即更新" else "检查在线更新",
                                color = if (hasUpdate) p.terracotta else p.textPrimary,
                                fontWeight = if (hasUpdate) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        HorizontalDivider(color = p.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.navBg)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { submit(andReturn = false) },
                border = BorderStroke(1.dp, p.terracotta),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .height(48.dp)
            ) {
                Text("保存", color = p.terracotta, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { submit(andReturn = true) },
                colors = ButtonDefaults.buttonColors(containerColor = p.terracotta, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.58f)
                    .height(48.dp)
            ) {
                Text("保存并返回", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            }
        }
    }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("不保存并返回？") },
            text = { Text("你有修改尚未保存，直接返回将放弃这些改动。") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    onBack()
                }) {
                    Text("不保存返回", color = p.overrunRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("继续编辑") }
            }
        )
    }

    pendingDeleteCategory?.let { cat ->
        val refCount = uiState.projectSummaries.count { it.project.categoryId == cat.id } +
            uiState.payments.count { it.categoryId == cat.id } +
            uiState.wishlistItems.count { it.categoryId == cat.id }
        val fallbackName = uiState.categories.filter { it.id != cat.id }
            .let { list -> list.find { it.name == "杂项零星" } ?: list.firstOrNull() }?.name ?: "其他"

        AlertDialog(
            onDismissRequest = { pendingDeleteCategory = null },
            title = { Text("删除大类「${cat.name}」？") },
            text = {
                Text(
                    if (refCount > 0) {
                        "该大类下有 $refCount 条关联记录（项目/支付/待购），删除后这些记录会自动归入「$fallbackName」，金额不会丢失。"
                    } else {
                        "确认删除大类「${cat.name}」吗？"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCategory(cat.id)
                    pendingDeleteCategory = null
                }) {
                    Text("确认删除", color = p.overrunRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCategory = null }) { Text("取消") }
            }
        )
    }

    if (showLoadDemoConfirm) {
        AlertDialog(
            onDismissRequest = { showLoadDemoConfirm = false },
            title = { Text("确认载入示例数据？") },
            text = { Text("当前账本已有记录。载入示例将追加一批示例项目与流水，并将总预算和账本名重置为默认值（¥300,000）。建议先做一次 ZIP 备份。") },
            confirmButton = {
                TextButton(onClick = {
                    showLoadDemoConfirm = false
                    onLoadDemoData()
                    onBack()
                }) {
                    Text("仍然载入", color = p.terracotta, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLoadDemoConfirm = false }) { Text("取消") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("确认清空全部记账数据？") },
            text = { Text("这将删除所有项目、支付流水、待付计划、待购清单及凭证照片（保留预设大类和总预算设定），不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    onClearAllData()
                    onBack()
                }) {
                    Text("确认清空", color = p.overrunRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            }
        )
    }
}
