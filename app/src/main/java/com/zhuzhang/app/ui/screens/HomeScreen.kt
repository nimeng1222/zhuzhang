package com.zhuzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.UpcomingPlanItem
import com.zhuzhang.app.ui.bento.AlertLevel
import com.zhuzhang.app.ui.bento.BentoFormat
import com.zhuzhang.app.ui.bento.BentoLogic
import com.zhuzhang.app.ui.components.BentoBadge
import com.zhuzhang.app.ui.components.BentoCard
import com.zhuzhang.app.ui.components.BentoPillButton
import com.zhuzhang.app.ui.components.BentoSheet
import com.zhuzhang.app.ui.components.BudgetRings
import com.zhuzhang.app.ui.components.PillStyle
import com.zhuzhang.app.ui.components.RoundIconButton
import com.zhuzhang.app.ui.components.Sparkline
import com.zhuzhang.app.ui.components.TicketCut
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

private val STAGE_NAMES = listOf("开工", "水电", "泥木", "油漆", "安装", "软装")

@Composable
fun HomeScreen(
    uiState: MainUiState,
    hasUpdateAvailable: Boolean,
    constructionStage: Int,
    onOpenSettings: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenShareReport: () -> Unit,
    onToggleThemeQuick: () -> Unit,
    onToggleIncludeWishlist: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenProjects: (scrollToWishlist: Boolean) -> Unit,
    onOpenProject: (Long) -> Unit,
    onAddWishlist: () -> Unit,
    onConfirmPlan: (PaymentPlanEntity) -> Unit,
    onRefundDeposit: (PaymentEntity) -> Unit,
    onEditPayment: (PaymentEntity) -> Unit,
    onQuickAddPayment: () -> Unit,
    onLoadDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val overview = uiState.overview
    val now = remember { System.currentTimeMillis() }
    var showBookMenu by remember { mutableStateOf(false) }

    val overdue = remember(uiState.upcomingPlans, now) {
        BentoLogic.overduePlans(uiState.upcomingPlans, now)
    }
    val overdueIds = remember(overdue) { overdue.map { it.plan.id }.toSet() }
    val alert = remember(overview, overdue) {
        BentoLogic.computeHomeAlert(overview, overdue.size, overdue.sumOf { it.plan.amountFen })
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "icbar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(p.surface)
                        .clickable { showBookMenu = true }
                        .padding(start = 9.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(Modifier.size(5.dp).clip(RoundedCornerShape(1.5.dp)).background(p.accent))
                            Box(Modifier.size(5.dp).clip(RoundedCornerShape(1.5.dp)).background(p.orange))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(Modifier.size(5.dp).clip(RoundedCornerShape(1.5.dp)).background(p.green))
                            Box(Modifier.size(5.dp).clip(RoundedCornerShape(1.5.dp)).background(p.indigo))
                        }
                    }
                    Text(
                        text = uiState.config.bookName.ifBlank { "新家装修账本" },
                        color = p.textPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 190.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = "账本菜单",
                        tint = p.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    RoundIconButton(
                        icon = Icons.Rounded.BarChart,
                        contentDescription = "统计图表",
                        onClick = onOpenStats
                    )
                    RoundIconButton(
                        icon = Icons.Rounded.Notifications,
                        contentDescription = "预算预警",
                        onClick = onOpenBudget,
                        badge = alert != null || hasUpdateAvailable
                    )
                }
            }
        }

        if (uiState.isCompletelyEmpty) {
            item(key = "welcome_empty") {
                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = p.accent)
                        Text(
                            text = "欢迎使用「筑账」",
                            color = p.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "先记第一笔账，或载入一套示例账本体验（包含窗户定金/中期/尾款、装修公司增项、退瓷砖退款、待购冰箱等），体验完可随时在设置里清空。",
                        color = p.textSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BentoPillButton(
                            text = "载入示例体验",
                            onClick = onLoadDemoData,
                            height = 34.dp,
                            modifier = Modifier.weight(1f)
                        )
                        BentoPillButton(
                            text = "直接记第一笔",
                            onClick = onQuickAddPayment,
                            style = PillStyle.Soft,
                            height = 34.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (alert != null) {
            item(key = "alert_banner") {
                val isDanger = alert.level == AlertLevel.DANGER
                val gradient = if (isDanger) {
                    listOf(p.red, BentoLogic.darken(p.red, 0.18f))
                } else {
                    listOf(p.warnStart, p.warnEnd)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(21.dp))
                        .background(Brush.horizontalGradient(gradient))
                        .clickable(onClick = onOpenBudget)
                        .padding(horizontal = 11.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = p.warnText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = alert.title,
                            color = p.warnText,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = alert.subtitle,
                            color = p.warnText.copy(alpha = 0.88f),
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "处理",
                            color = if (isDanger) p.redText else p.orangeText,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item(key = "bento_main") {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val narrow = maxWidth < 340.dp
                val ringsCard = @Composable { cardModifier: Modifier ->
                    BentoCard(
                        modifier = cardModifier,
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 11.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clickable(onClick = onOpenBudget)
                        ) {
                            BudgetRings(
                                paidFraction = overview.paidTotalFen.toFloat() / overview.totalBudgetFen.coerceAtLeast(1L).toFloat(),
                                dueFraction = overview.committedDueFen.toFloat() / overview.totalBudgetFen.coerceAtLeast(1L).toFloat(),
                                wishFraction = if (overview.includeWishlistInRemaining) {
                                    overview.wishlistPlannedFen.toFloat() / overview.totalBudgetFen.coerceAtLeast(1L).toFloat()
                                } else 0f,
                                centerText = BentoFormat.percent(overview.usagePercent / 100f),
                                centerCaption = "占用",
                                modifier = Modifier.size(132.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenBudget),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (overview.isOverBudget) "超支金额" else "机动余额",
                                color = p.textMuted,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (overview.includeWishlistInRemaining) p.greenSoft else p.chipBg)
                                    .clickable(onClick = onToggleIncludeWishlist)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (overview.includeWishlistInRemaining) "含待购" else "不含待购",
                                    color = if (overview.includeWishlistInRemaining) p.greenText else p.textSecondary,
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = MoneyFormat.formatYuan(
                                if (overview.isOverBudget) -overview.effectiveRemainingFen else overview.effectiveRemainingFen
                            ),
                            color = if (overview.isOverBudget) p.redText else p.textPrimary,
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clickable(onClick = onOpenBudget)
                        )
                        Spacer(Modifier.height(9.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            MetricTile(
                                label = "已实付",
                                value = BentoFormat.wan(overview.paidTotalFen),
                                bg = p.greenSoft,
                                fg = p.greenText,
                                onClick = onOpenLedger,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "待付",
                                value = BentoFormat.wan(overview.committedDueFen),
                                bg = p.orangeSoft,
                                fg = p.orangeText,
                                onClick = { onOpenProjects(false) },
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "待购",
                                value = BentoFormat.wan(overview.wishlistPlannedFen),
                                bg = p.indigoSoft,
                                fg = p.indigo,
                                onClick = { onOpenProjects(true) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (narrow) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ringsCard(Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DepositTile(
                                uiState = uiState,
                                now = now,
                                onRefund = onRefundDeposit,
                                onOpen = onEditPayment,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            WishTile(
                                uiState = uiState,
                                onOpen = { onOpenProjects(true) },
                                onAdd = onAddWishlist,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ringsCard(Modifier.weight(7f))
                        Column(
                            modifier = Modifier
                                .weight(5f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (uiState.pendingDeposits.isNotEmpty()) {
                                DepositTile(
                                    uiState = uiState,
                                    now = now,
                                    onRefund = onRefundDeposit,
                                    onOpen = onEditPayment,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            WishTile(
                                uiState = uiState,
                                onOpen = { onOpenProjects(true) },
                                onAdd = onAddWishlist,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item(key = "tickets") {
            val tickets = uiState.upcomingPlans.take(2)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (tickets.isEmpty()) {
                    BentoCard(onClick = { onOpenProjects(false) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "暂无待付节点",
                                    color = p.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "在项目里排好「中期款 / 尾款」，这里会提前提醒",
                                    color = p.textMuted,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        tickets.forEachIndexed { idx, item ->
                            PlanTicketCard(
                                item = item,
                                accent = if (idx == 0) p.orange else p.accent,
                                isOverdue = overdueIds.contains(item.plan.id),
                                onOpen = { onOpenProject(item.project.id) },
                                onConfirm = { onConfirmPlan(item.plan) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        if (tickets.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    if (uiState.upcomingPlans.size > 2) {
                        Text(
                            text = "还有 ${uiState.upcomingPlans.size - 2} 笔待付节点 ›",
                            color = p.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.End)
                                .clip(CircleShape)
                                .clickable { onOpenProjects(false) }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        item(key = "trend") {
            val monthly = uiState.stats.byMonth
            val latest = monthly.lastOrNull()
            val prev = if (monthly.size >= 2) monthly[monthly.size - 2] else null
            val rangeText = if (monthly.size >= 2) {
                "${monthly.first().yearMonth.monthValue}–${latest!!.yearMonth.monthValue}月"
            } else {
                "近月"
            }
            val headline = latest?.let {
                "${it.yearMonth.monthValue}月净实付 ${MoneyFormat.formatYuan(it.paidNetFen)}"
            } ?: "还没有实付记录"
            val deltaText = when {
                latest == null -> "记一笔后这里会出现趋势"
                prev == null -> "共 ${latest.paymentCount} 笔实付"
                latest.paidNetFen < prev.paidNetFen ->
                    "比 ${prev.yearMonth.monthValue} 月少花 ${MoneyFormat.formatYuan(prev.paidNetFen - latest.paidNetFen)}"
                latest.paidNetFen > prev.paidNetFen ->
                    "比 ${prev.yearMonth.monthValue} 月多花 ${MoneyFormat.formatYuan(latest.paidNetFen - prev.paidNetFen)}"
                else -> "与 ${prev.yearMonth.monthValue} 月持平"
            }
            val deltaColor = when {
                prev == null || latest == null -> p.heroMuted
                latest.paidNetFen <= prev.paidNetFen -> p.green
                else -> p.orange
            }
            val sparkValues = monthly.takeLast(6).map { it.paidNetFen }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(Brush.horizontalGradient(listOf(p.heroStart, p.heroEnd)))
                    .clickable(onClick = onOpenStats)
                    .padding(horizontal = 15.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "净支出趋势 · $rangeText",
                        color = p.heroMuted,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = headline,
                        color = p.heroText,
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = deltaText,
                        color = deltaColor,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (sparkValues.isNotEmpty()) {
                    Sparkline(
                        values = sparkValues,
                        lineColor = p.sky,
                        highlightIndex = sparkValues.lastIndex,
                        modifier = Modifier
                            .width(132.dp)
                            .height(56.dp)
                    )
                }
            }
        }

        item(key = "track") {
            val stage = constructionStage.coerceIn(0, STAGE_NAMES.lastIndex)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(p.surface)
                    .clickable { onOpenProjects(false) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BentoBadge(
                        text = "${STAGE_NAMES[stage]}阶段",
                        bg = p.accentSoft,
                        fg = p.accent
                    )
                    Text(
                        text = "${uiState.activeProjects.size} 个进行中项目 · 第 ${stage + 1} / ${STAGE_NAMES.size} 阶段",
                        color = p.textPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    STAGE_NAMES.forEachIndexed { idx, _ ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (idx <= stage) p.accent else p.trackMuted)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = p.textMuted,
                        modifier = Modifier
                            .padding(start = 3.dp)
                            .size(16.dp)
                    )
                }
            }
        }
    }

    if (showBookMenu) {
        BentoSheet(onDismiss = { showBookMenu = false }) {
            Text(
                text = uiState.config.bookName.ifBlank { "新家装修账本" },
                color = p.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "总预算 ${MoneyFormat.formatYuan(overview.totalBudgetFen)} · ${uiState.payments.size} 笔流水 · ${uiState.projectSummaries.size} 个项目",
                color = p.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
            )
            MenuRow(
                icon = Icons.Rounded.Settings,
                title = "账本与预算设置",
                subtitle = "账本名、总预算、大类、付款方式与付款人",
                onClick = { showBookMenu = false; onOpenSettings() }
            )
            HorizontalDivider(color = p.border)
            MenuRow(
                icon = Icons.Rounded.PhotoLibrary,
                title = "凭证图库",
                subtitle = "共 ${uiState.galleryItems.size} 张合同 / 发票 / 截图",
                onClick = { showBookMenu = false; onOpenGallery() }
            )
            HorizontalDivider(color = p.border)
            MenuRow(
                icon = Icons.Rounded.Share,
                title = "进度长图",
                subtitle = "离线生成高清长图，发给家人",
                onClick = { showBookMenu = false; onOpenShareReport() }
            )
            HorizontalDivider(color = p.border)
            MenuRow(
                icon = if (p.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                title = if (p.isDark) "切换到浅色外观" else "切换到深色外观",
                subtitle = "当前：${if (p.isDark) "深色" else "浅色"}",
                onClick = { onToggleThemeQuick() }
            )
            if (hasUpdateAvailable) {
                HorizontalDivider(color = p.border)
                MenuRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "有新版本可用",
                    subtitle = "前往设置里查看并更新",
                    onClick = { showBookMenu = false; onOpenSettings() }
                )
            }
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(p.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = p.accent, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = p.textMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 9.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = value,
            color = ZhuZhangTheme.palette.textPrimary,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun DepositTile(
    uiState: MainUiState,
    now: Long,
    onRefund: (PaymentEntity) -> Unit,
    onOpen: (PaymentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val deposits = uiState.pendingDeposits
    val oldest = deposits.minByOrNull { it.paidAt } ?: return
    val days = ((now - oldest.paidAt) / 86_400_000L).coerceAtLeast(0L)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(p.depositTileStart, p.depositTileEnd)))
            .clickable { onOpen(oldest) }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = p.depositTileSub,
                    modifier = Modifier.size(15.dp)
                )
            }
            BentoBadge(
                text = if (deposits.size > 1) "${deposits.size} 笔 · 已押 $days 天" else "已押 $days 天",
                bg = Color.White.copy(alpha = 0.6f),
                fg = p.depositTileSub
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = MoneyFormat.formatYuan(uiState.pendingDepositsTotalFen),
                    color = p.depositTileText,
                    fontSize = 21.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "待退押金",
                    color = p.depositTileSub,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { onRefund(oldest) }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "退回",
                    color = p.orangeText,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun WishTile(
    uiState: MainUiState,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val count = uiState.plannedWishlistItems.size
    val total = uiState.overview.wishlistPlannedFen
    val hasItems = count > 0
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                if (hasItems) Brush.linearGradient(listOf(p.wishTileStart, p.wishTileEnd))
                else Brush.linearGradient(listOf(p.surface, p.surface))
            )
            .then(if (hasItems) Modifier else Modifier.border(1.dp, p.border, RoundedCornerShape(22.dp)))
            .clickable { if (hasItems) onOpen() else onAdd() }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (hasItems) Color.White.copy(alpha = 0.55f) else p.indigoSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ShoppingBag,
                    contentDescription = null,
                    tint = if (hasItems) p.wishTileSub else p.indigo,
                    modifier = Modifier.size(15.dp)
                )
            }
            if (hasItems) {
                BentoBadge(
                    text = "$count 件待购",
                    bg = Color.White.copy(alpha = 0.55f),
                    fg = p.wishTileSub
                )
            }
        }
        Column {
            if (hasItems) {
                Text(
                    text = BentoFormat.wan(total),
                    color = p.wishTileText,
                    fontSize = 21.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "查看待购",
                        color = p.wishTileSub,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = p.wishTileSub,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else {
                Text(
                    text = "还没有待购",
                    color = p.textPrimary,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "先记下大件预估价，占住预算 ›",
                    color = p.textMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

@Composable
private fun PlanTicketCard(
    item: UpcomingPlanItem,
    accent: Color,
    isOverdue: Boolean,
    onOpen: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val plan = item.plan
    val isFinal = plan.title.contains("尾款") || plan.title.contains("竣工")
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(p.surface)
            .clickable(onClick = onOpen)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .background(accent)
        )
        Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 11.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BentoBadge(
                    text = when {
                        isOverdue -> "已过期"
                        isFinal -> "计划尾款"
                        else -> "待付节点"
                    },
                    bg = when {
                        isOverdue -> p.redSoft
                        isFinal -> p.accentSoft
                        else -> p.orangeSoft
                    },
                    fg = when {
                        isOverdue -> p.redText
                        isFinal -> p.accent
                        else -> p.orangeText
                    }
                )
                Text(
                    text = plan.dueDate?.let { DateFormatters.formatMonthDay(it) } ?: "待定",
                    color = if (isOverdue) p.redText else p.textMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Text(
                text = plan.title,
                color = p.textPrimary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 7.dp)
            )
            Text(
                text = MoneyFormat.formatYuan(plan.amountFen),
                color = p.textPrimary,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TicketCut(notchColor = p.canvas, modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.project.vendorName.ifBlank { item.project.name },
                    color = p.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                BentoPillButton(
                    text = "确认已付",
                    onClick = onConfirm,
                    height = 24.dp,
                    fontSize = 10.5.sp
                )
            }
        }
    }
}
