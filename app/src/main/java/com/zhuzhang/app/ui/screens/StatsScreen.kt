package com.zhuzhang.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.domain.CategoryStat
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.MonthlyStat
import com.zhuzhang.app.ui.components.SectionHeader
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import com.zhuzhang.app.ui.theme.parseHexColor
import java.util.Locale

@Composable
fun StatsScreen(
    uiState: MainUiState,
    onOpenProject: (Long) -> Unit,
    onOpenVendor: (String) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenShareReport: () -> Unit,
    onOpenSettings: () -> Unit,
    onExportZip: (Uri) -> Unit,
    onRestoreZip: (Uri) -> Unit,
    onExportExcel: (Uri) -> Unit,
    onExportCsv: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val stats = uiState.stats
    var groupTab by remember { mutableIntStateOf(0) } // 0: 付款人, 1: 付款方式, 2: 商家店铺
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val zipExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) onExportZip(uri) }

    val zipRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) pendingRestoreUri = uri }

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri -> if (uri != null) onExportExcel(uri) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportCsv(uri) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "stats_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "统计与数据",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = p.textPrimary
                    )
                    Text(
                        text = "共 ${uiState.projectSummaries.size} 个项目 · ${uiState.payments.size} 笔实付流水",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textMuted
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(p.chipBg)
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(15.dp))
                    Text("设置与词典", style = MaterialTheme.typography.labelMedium, color = p.textPrimary)
                }
            }
        }

        // Quick Feature Hub: Photo Gallery & Shareable Long Report Image
        item(key = "stats_tools_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SurfaceCard(
                    onClick = onOpenGallery,
                    contentPadding = 13,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.paidGreenSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = p.paidGreen, modifier = Modifier.size(19.dp))
                        }
                        Column {
                            Text("凭证图库", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                            Text("共 ${uiState.galleryItems.size} 张照片", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        }
                    }
                }

                SurfaceCard(
                    onClick = onOpenShareReport,
                    contentPadding = 13,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.terracottaSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(19.dp))
                        }
                        Column {
                            Text("进度长图", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                            Text("发微信给家人看", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        }
                    }
                }
            }
        }

        // Category Donut & Breakdown
        item(key = "cat_chart") {
            SurfaceCard(contentPadding = 16) {
                Text("大类支出占比", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Spacer(Modifier.height(12.dp))

                val positiveCats = stats.byCategory.filter { it.paidFen > 0L }
                if (positiveCats.isEmpty()) {
                    Text("记录几笔支出后，这里会展示各类目占比环形图与明细。", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        DonutChart(
                            items = positiveCats,
                            totalText = MoneyFormat.formatCompact(uiState.overview.paidTotalFen),
                            modifier = Modifier.size(132.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            positiveCats.take(5).forEach { stat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(stat.colorHex))
                                        )
                                        Text(
                                            text = stat.categoryName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = p.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = String.format(Locale.US, "%.0f%%", stat.shareOfPaid * 100f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = p.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = p.border)
                    Spacer(Modifier.height(10.dp))

                    stats.byCategory.forEach { stat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(stat.colorHex))
                                )
                                Column {
                                    Text(stat.categoryName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = p.textPrimary)
                                    val sub = buildString {
                                        if (stat.dueFen > 0L) append("待付 ${MoneyFormat.formatYuan(stat.dueFen)}")
                                        if (stat.wishlistFen > 0L) {
                                            if (isNotEmpty()) append(" · ")
                                            append("待购 ${MoneyFormat.formatYuan(stat.wishlistFen)}")
                                        }
                                        if (isEmpty()) append("无待付尾款")
                                    }
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                }
                            }
                            Text(
                                text = MoneyFormat.formatYuan(stat.paidFen),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = p.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Monthly Spending Trend
        if (stats.byMonth.isNotEmpty()) {
            item(key = "monthly_chart") {
                SurfaceCard(contentPadding = 16) {
                    Text("月度实付趋势", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    Spacer(Modifier.height(12.dp))
                    MonthlyBarChart(stats.byMonth.takeLast(6))
                }
            }
        }

        // Project Top Spend
        if (stats.topProjects.isNotEmpty()) {
            item(key = "top_projects") {
                SurfaceCard(contentPadding = 16) {
                    Text("项目投入排行（已付 + 待付）", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    val maxVal = stats.topProjects.maxOf { (it.totalPaidNetFen + it.remainingDueFen).coerceAtLeast(1L) }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        stats.topProjects.take(6).forEach { summary ->
                            val total = summary.totalPaidNetFen + summary.remainingDueFen
                            val ratio = (total.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenProject(summary.project.id) }
                                    .padding(vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = summary.project.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = MoneyFormat.formatYuan(total),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = p.textPrimary
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(p.trackMuted)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(p.terracotta)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Payer & Payment Method Breakdown
        if (uiState.payments.isNotEmpty()) {
            item(key = "payer_method") {
                SurfaceCard(contentPadding = 16) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("出资与商家统计", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(p.chipBg)
                                .padding(2.dp)
                        ) {
                            listOf(0 to "付款人", 1 to "渠道", 2 to "商家").forEach { (idx, lbl) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (groupTab == idx) p.surface else Color.Transparent)
                                        .clickable { groupTab = idx }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (groupTab == idx) p.textPrimary else p.textMuted)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val rows = when (groupTab) {
                        0 -> stats.byPayer
                        1 -> stats.byMethod
                        else -> stats.byVendor
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { r ->
                            val clickableVendor = groupTab == 2 && r.label != "未填商家"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .let { if (clickableVendor) it.clickable { onOpenVendor(r.label) } else it }
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${r.label}（${r.count} 笔）${if (clickableVendor) " ›" else ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (clickableVendor) p.terracotta else p.textPrimary
                                )
                                Text(
                                    text = "${MoneyFormat.formatYuan(r.paidNetFen)} · ${String.format(Locale.US, "%.0f%%", r.share * 100f)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = p.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Data Export & Full ZIP Backup Section
        item(key = "backup_header") {
            SectionHeader(title = "数据导出与本地备份")
        }

        item(key = "backup_card") {
            SurfaceCard(contentPadding = 0) {
                ActionRow(
                    icon = Icons.Rounded.Backup,
                    title = "一键完整备份（.zip，含全部凭证图片）",
                    subtitle = "导出全量账本与图片到本地或网盘，换机零丢失",
                    accentColor = p.terracotta,
                    onClick = {
                        val stamp = DateFormatters.formatFileTimestamp()
                        zipExportLauncher.launch("筑账完整备份_$stamp.zip")
                    }
                )
                HorizontalDivider(color = p.border)
                ActionRow(
                    icon = Icons.Rounded.Restore,
                    title = "从备份包恢复（.zip）",
                    subtitle = "选择之前导出的筑账备份包还原数据与凭证照片",
                    accentColor = p.paidGreen,
                    onClick = {
                        zipRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    }
                )
                HorizontalDivider(color = p.border)
                ActionRow(
                    icon = Icons.Rounded.TableChart,
                    title = "导出 Excel 对账单（.xlsx）",
                    subtitle = "含 5 张表：预算总览、项目进度、支付明细、待购清单、商家汇总",
                    accentColor = p.dueOrange,
                    onClick = {
                        val stamp = DateFormatters.formatFileTimestamp()
                        excelExportLauncher.launch("筑账装修对账单_$stamp.xlsx")
                    }
                )
                HorizontalDivider(color = p.border)
                ActionRow(
                    icon = Icons.Rounded.Description,
                    title = "导出支付明细表格（.csv）",
                    subtitle = "轻量纯文本表格（UTF-8 BOM，WPS/Excel 直接打开不乱码）",
                    accentColor = p.plannedSlate,
                    onClick = {
                        val stamp = DateFormatters.formatFileTimestamp()
                        csvExportLauncher.launch("筑账支付明细_$stamp.csv")
                    }
                )
            }
        }
    }

    val restoreUri = pendingRestoreUri
    if (restoreUri != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("确认从备份包恢复？") },
            text = { Text("恢复将覆盖手机中当前的全部记账数据和凭证照片。建议先导出一份当前备份以防误操作。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestoreUri = null
                    onRestoreZip(restoreUri)
                }) {
                    Text("确认恢复", color = p.terracotta, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun DonutChart(
    items: List<CategoryStat>,
    totalText: String,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val strokeWidth = 22.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            var startAngle = -90f
            items.forEach { stat ->
                val sweep = (stat.shareOfPaid * 360f).coerceAtLeast(2f)
                drawArc(
                    color = parseHexColor(stat.colorHex),
                    startAngle = startAngle,
                    sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("已实付", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            Text(
                text = totalText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = p.textPrimary
            )
        }
    }
}

@Composable
private fun MonthlyBarChart(months: List<MonthlyStat>) {
    val p = ZhuZhangTheme.palette
    val maxVal = months.maxOfOrNull { it.paidNetFen.coerceAtLeast(1L) } ?: 1L

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(145.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        months.forEach { m ->
            val fraction = (m.paidNetFen.coerceAtLeast(0L).toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = MoneyFormat.formatCompact(m.paidNetFen),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = p.textMuted,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .height((95f * fraction).dp)
                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                        .background(p.terracotta)
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "${m.yearMonth.monthValue}月",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textSecondary
                )
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.textMuted)
        }
    }
}
