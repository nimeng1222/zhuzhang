package com.zhuzhang.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.domain.AccountingEngine
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.bento.BentoFormat
import com.zhuzhang.app.ui.bento.BentoLogic
import com.zhuzhang.app.ui.bento.BubbleInput
import com.zhuzhang.app.ui.components.BentoCard
import com.zhuzhang.app.ui.components.MiniDonut
import com.zhuzhang.app.ui.components.SegmentedPill
import com.zhuzhang.app.ui.components.StackedShareBar
import com.zhuzhang.app.ui.components.SubBar
import com.zhuzhang.app.ui.components.categoryAccentColor
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenVendor: (String) -> Unit,
    onOpenLedger: () -> Unit,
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
    val now = remember { System.currentTimeMillis() }
    var rankView by remember { mutableStateOf(false) }
    var groupTab by remember { mutableIntStateOf(0) } // 0: 付款人, 1: 渠道, 2: 商家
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

    val positiveCats = stats.byCategory.filter { it.paidFen > 0L }
    val projNameMap = remember(uiState.projectSummaries) {
        uiState.projectSummaries.associate { it.project.id to it.project.name }
    }

    val bubbleInputs = remember(positiveCats, uiState.payments, projNameMap) {
        positiveCats.map { stat ->
            val parts = uiState.payments
                .filter { it.categoryId == stat.categoryId && it.paymentTypeEnum() != PaymentType.REFUND }
                .groupBy { pay -> pay.projectId?.let { projNameMap[it] } ?: "零星单笔" }
                .mapValues { (_, list) -> list.sumOf { it.amountFen } }
                .entries
                .sortedByDescending { it.value }
                .take(2)
                .joinToString(" + ") { "${it.key} ${MoneyFormat.formatYuan(it.value)}" }
            BubbleInput(
                id = stat.categoryId,
                label = stat.categoryName.take(2),
                valueFen = stat.paidFen,
                color = BentoLogic.categoryAccent(stat.iconKey, stat.colorHex, p.isDark),
                detail = "${stat.categoryName} · ${MoneyFormat.formatYuan(stat.paidFen)}（${BentoFormat.percent(stat.shareOfPaid)}）" +
                    if (parts.isNotBlank()) " · $parts" else ""
            )
        }
    }
    var selectedBubbleId by remember(bubbleInputs) { mutableStateOf(bubbleInputs.firstOrNull()?.id) }

    val heatRows = remember(uiState.payments, now) { BentoLogic.heatRows(uiState.payments, now) }
    val heatMax = heatRows.flatMap { it.buckets }.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val heatPeakMonth = heatRows.maxByOrNull { it.totalFen }?.yearMonth
    val positiveMonths = stats.byMonth.filter { it.paidNetFen > 0L }
    val avgMonthly = if (positiveMonths.isEmpty()) 0L else positiveMonths.sumOf { it.paidNetFen } / positiveMonths.size

    val topPayer = stats.byPayer.firstOrNull()
    val secondPayer = stats.byPayer.getOrNull(1)
    val methodTop = stats.byMethod.take(3)
    val methodOtherShare = (1f - methodTop.sumOf { it.share.toDouble() }.toFloat()).coerceAtLeast(0f)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "subbar") {
            SubBar(
                title = "数据星图",
                leadingIcon = Icons.Rounded.Home,
                onTitleClick = onBack
            ) {
                SegmentedPill(
                    options = listOf(false to "星图", true to "排行"),
                    selected = rankView,
                    onSelect = { rankView = it }
                )
            }
        }

        item(key = "star_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(p.heroStart, p.heroEnd)))
                    .padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 12.dp)
            ) {
                if (bubbleInputs.isEmpty()) {
                    Text(
                        text = "实付星图",
                        color = p.heroMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "记几笔支出后，这里会出现按金额排布的分类星图。",
                        color = p.heroText,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(vertical = 26.dp)
                    )
                } else if (!rankView) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "实付星图 · 点选分类查看净额",
                            color = p.heroMuted,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "已实付 ${MoneyFormat.formatYuan(uiState.overview.paidTotalFen)}",
                            color = p.sky,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val density = LocalDensity.current
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(212.dp)
                    ) {
                        val widthPx = with(density) { maxWidth.toPx() }
                        val heightPx = with(density) { 212.dp.toPx() }
                        val placed = remember(bubbleInputs, widthPx, heightPx) {
                            BentoLogic.packBubbles(bubbleInputs, widthPx, heightPx)
                        }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawOval(
                                color = Color.White.copy(alpha = 0.08f),
                                topLeft = Offset(size.width * 0.045f, size.height * 0.13f),
                                size = androidx.compose.ui.geometry.Size(size.width * 0.91f, size.height * 0.74f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                        floatArrayOf(3.dp.toPx(), 5.dp.toPx())
                                    )
                                )
                            )
                            drawOval(
                                color = Color.White.copy(alpha = 0.06f),
                                topLeft = Offset(size.width * 0.16f, size.height * 0.25f),
                                size = androidx.compose.ui.geometry.Size(size.width * 0.68f, size.height * 0.5f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                            )
                        }
                        placed.forEach { bubble ->
                            val isSelected = bubble.id == selectedBubbleId
                            val diameterDp = with(density) { (bubble.radius * 2f).toDp() }
                            val radiusDp = with(density) { bubble.radius.toDp() }
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (bubble.cx - bubble.radius).roundToInt(),
                                            (bubble.cy - bubble.radius).roundToInt()
                                        )
                                    }
                                    .size(diameterDp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                BentoLogic.lighten(bubble.color, 0.38f),
                                                BentoLogic.darken(bubble.color, 0.12f)
                                            ),
                                            center = Offset(bubble.radius * 0.64f, bubble.radius * 0.56f),
                                            radius = bubble.radius * 1.5f
                                        )
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(3.dp, Color.White, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { selectedBubbleId = bubble.id },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (radiusDp >= 15.dp) {
                                        Text(
                                            text = bubble.label,
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontSize = if (radiusDp >= 30.dp) 12.sp else 9.sp,
                                            lineHeight = if (radiusDp >= 30.dp) 15.sp else 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                    if (radiusDp >= 22.dp) {
                                        Text(
                                            text = BentoFormat.wan(bubble.valueFen),
                                            color = Color.White,
                                            fontSize = if (radiusDp >= 30.dp) 17.sp else 10.sp,
                                            lineHeight = if (radiusDp >= 30.dp) 21.sp else 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "点击气泡看明细",
                            color = Color.White.copy(alpha = 0.45f),
                            fontSize = 10.sp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 8.dp)
                        )
                    }
                    val selectedDetail = placedDetail(bubbleInputs, selectedBubbleId)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 9.dp)
                    ) {
                        Text(
                            text = selectedDetail,
                            color = p.heroText.copy(alpha = 0.92f),
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "实付金额排行（含已扣退款）",
                            color = p.heroMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${positiveCats.size} 大类",
                            color = p.sky,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val maxPaid = positiveCats.maxOfOrNull { it.paidFen }?.coerceAtLeast(1L) ?: 1L
                    positiveCats.forEachIndexed { idx, stat ->
                        val accent = categoryAccentColor(stat.iconKey, stat.colorHex)
                        Column(modifier = Modifier.padding(bottom = if (idx == positiveCats.lastIndex) 4.dp else 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = stat.categoryName, color = p.heroText, fontSize = 12.sp)
                                Text(
                                    text = MoneyFormat.formatYuan(stat.paidFen),
                                    color = p.heroText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((stat.paidFen.toFloat() / maxPaid.toFloat()).coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "heat") {
            BentoCard(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "月度支出热河",
                        color = p.textPrimary,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "按每月 5 天分段",
                        color = p.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(9.dp))
                heatRows.forEach { row ->
                    val isPeak = row.yearMonth == heatPeakMonth && row.totalFen > 0L
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${row.yearMonth.monthValue}月",
                            color = if (isPeak) p.orangeText else p.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp)
                        )
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            row.buckets.forEach { value ->
                                val intensity = (value.toFloat() / heatMax.toFloat()).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(p.accent.copy(alpha = 0.05f + 0.89f * intensity))
                                )
                            }
                        }
                        Text(
                            text = BentoFormat.wan(row.totalFen),
                            color = if (isPeak) p.orangeText else p.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(52.dp)
                        )
                    }
                }
                val last = heatRows.lastOrNull()
                val prev = if (heatRows.size >= 2) heatRows[heatRows.size - 2] else null
                val compareText = when {
                    last == null || last.totalFen <= 0L -> "近三个月还没有实付"
                    prev == null || prev.totalFen <= 0L -> "上月无实付，暂无对比"
                    last.totalFen <= prev.totalFen -> {
                        val pct = ((prev.totalFen - last.totalFen).toFloat() / prev.totalFen.toFloat())
                        "比 ${prev.yearMonth.monthValue} 月回落 ${BentoFormat.percent(pct)}"
                    }
                    else -> {
                        val pct = ((last.totalFen - prev.totalFen).toFloat() / prev.totalFen.toFloat())
                        "比 ${prev.yearMonth.monthValue} 月上升 ${BentoFormat.percent(pct)}"
                    }
                }
                val isDown = last != null && prev != null && prev.totalFen > 0L && last.totalFen <= prev.totalFen
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "月均实付 ${MoneyFormat.formatYuan(avgMonthly)}",
                        color = p.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = compareText,
                        color = if (isDown) p.greenText else p.orangeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item(key = "mini_two") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(122.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(p.surface)
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "谁出的钱", color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(text = "出资", color = p.textMuted, fontSize = 10.sp)
                    }
                    if (topPayer == null) {
                        Text(text = "暂无数据", color = p.textMuted, fontSize = 11.sp)
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MiniDonut(
                                shares = listOf(topPayer.share to p.accent, (1f - topPayer.share).coerceAtLeast(0f) to p.orangeSoft),
                                trackColor = p.orangeSoft,
                                modifier = Modifier.size(46.dp)
                            )
                            Column {
                                Text(
                                    text = "${BentoFormat.percent(topPayer.share)} ${topPayer.label}",
                                    color = p.textPrimary,
                                    fontSize = 10.5.sp,
                                    lineHeight = 16.sp
                                )
                                if (secondPayer != null) {
                                    Text(
                                        text = "${secondPayer.label} ${BentoFormat.percent(secondPayer.share)}",
                                        color = p.textMuted,
                                        fontSize = 10.5.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${topPayer.label}付 ${MoneyFormat.formatYuan(topPayer.paidNetFen)}",
                            color = p.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(122.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(p.surface)
                        .clickable(onClick = onOpenLedger)
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "怎么付的", color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(text = "明细 ›", color = p.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (methodTop.isEmpty()) {
                        Text(text = "暂无数据", color = p.textMuted, fontSize = 11.sp)
                    } else {
                        val colors = listOf(p.accent, p.green, p.orange)
                        StackedShareBar(
                            shares = methodTop.mapIndexed { idx, stat -> stat.share to colors[idx] } +
                                if (methodOtherShare > 0.01f) listOf(methodOtherShare to p.trackMuted) else emptyList()
                        )
                        Column {
                            Text(
                                text = "${methodTop[0].label} ${BentoFormat.percent(methodTop[0].share)}",
                                color = p.textPrimary,
                                fontSize = 10.5.sp,
                                lineHeight = 16.sp
                            )
                            val restText = methodTop.drop(1).mapIndexed { idx, stat ->
                                "${stat.label} ${BentoFormat.percent(stat.share)}"
                            } + if (methodOtherShare > 0.01f) listOf("其他 ${BentoFormat.percent(methodOtherShare)}") else emptyList()
                            Text(
                                text = restText.joinToString(" · ").ifBlank { "仅一种渠道" },
                                color = p.textSecondary,
                                fontSize = 10.5.sp,
                                lineHeight = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (stats.topProjects.isNotEmpty()) {
            item(key = "top_projects") {
                BentoCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "项目投入排行",
                        color = p.textPrimary,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "已付 + 待付",
                        color = p.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                    )
                    val maxVal = stats.topProjects.maxOf { (it.totalPaidNetFen + it.remainingDueFen).coerceAtLeast(1L) }
                    stats.topProjects.take(6).forEach { summary ->
                        val total = summary.totalPaidNetFen + summary.remainingDueFen
                        val ratio = (total.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenProject(summary.project.id) }
                                .padding(vertical = 5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = summary.project.name,
                                    color = p.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = MoneyFormat.formatYuan(total),
                                    color = p.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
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
                                        .background(p.accent)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.payments.isNotEmpty()) {
            item(key = "group_stats") {
                BentoCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "分组统计",
                            color = p.textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        SegmentedPill(
                            options = listOf(0 to "付款人", 1 to "渠道", 2 to "商家"),
                            selected = groupTab,
                            onSelect = { groupTab = it }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val rows = when (groupTab) {
                        0 -> stats.byPayer
                        1 -> stats.byMethod
                        else -> stats.byVendor
                    }
                    rows.forEach { r ->
                        val clickableVendor = groupTab == 2 && r.label != "未填商家"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .then(if (clickableVendor) Modifier.clickable { onOpenVendor(r.label) } else Modifier)
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${r.label}（${r.count} 笔）${if (clickableVendor) " ›" else ""}",
                                color = if (clickableVendor) p.accent else p.textPrimary,
                                fontSize = 12.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${MoneyFormat.formatYuan(r.paidNetFen)} · ${BentoFormat.percent(r.share)}",
                                color = p.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        item(key = "tools") {
            BentoCard(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                ActionRow(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "凭证图库",
                    subtitle = "共 ${uiState.galleryItems.size} 张合同 / 发票 / 截图",
                    accentColor = p.green,
                    onClick = onOpenGallery
                )
                HorizontalDivider(color = p.border)
                ActionRow(
                    icon = Icons.Rounded.Share,
                    title = "进度长图",
                    subtitle = "离线生成高清长图，发给家人",
                    accentColor = p.accent,
                    onClick = onOpenShareReport
                )
                HorizontalDivider(color = p.border)
                ActionRow(
                    icon = Icons.Rounded.Settings,
                    title = "设置与词典",
                    subtitle = "账本名、总预算、大类、付款方式与付款人",
                    accentColor = p.indigo,
                    onClick = onOpenSettings
                )
            }
        }

        item(key = "backup") {
            BentoCard(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = "数据导出与本地备份",
                    color = p.textPrimary,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 4.dp)
                )
                ActionRow(
                    icon = Icons.Rounded.Backup,
                    title = "一键完整备份（.zip，含全部凭证图片）",
                    subtitle = "导出全量账本与图片到本地或网盘，换机零丢失",
                    accentColor = p.accent,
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
                    accentColor = p.green,
                    onClick = {
                        zipRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    }
                )
                HorizontalDivider(color = p.border)
                ActionRow(
                    icon = Icons.Rounded.TableChart,
                    title = "导出 Excel 对账单（.xlsx）",
                    subtitle = "含 5 张表：预算总览、项目进度、支付明细、待购清单、商家汇总",
                    accentColor = p.orange,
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
                    accentColor = p.indigo,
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
                    Text("确认恢复", color = p.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("取消") }
            }
        )
    }
}

private fun placedDetail(inputs: List<BubbleInput>, selectedId: Long?): String {
    return inputs.firstOrNull { it.id == selectedId }?.detail
        ?: inputs.firstOrNull()?.detail.orEmpty()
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
                .clip(RoundedCornerShape(11.dp))
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = p.textPrimary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, color = p.textMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
    }
}
