package com.zhuzhang.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.ThemeMode
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.domain.AccountingEngine
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.components.HeroDarkCard
import com.zhuzhang.app.ui.components.ProjectProgressCard
import com.zhuzhang.app.ui.components.SectionHeader
import com.zhuzhang.app.ui.components.StackedProgressBar
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: MainUiState,
    hasUpdateAvailable: Boolean,
    onOpenSettings: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenShareReport: () -> Unit,
    onToggleThemeQuick: () -> Unit,
    onToggleIncludeWishlist: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onGoToProjectsTab: (initialSubTab: Int) -> Unit,
    onGoToWishlistTab: () -> Unit,
    onGoToLedgerTab: () -> Unit,
    onAddWishlist: () -> Unit,
    onConfirmPlan: (PaymentPlanEntity) -> Unit,
    onRefundDeposit: (PaymentEntity) -> Unit,
    onEditPayment: (PaymentEntity) -> Unit,
    onConvertWishlist: (WishlistItemEntity) -> Unit,
    onQuickAddPayment: () -> Unit,
    onLoadDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val overview = uiState.overview

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = uiState.config.bookName.ifBlank { "新家装修账本" },
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.ExtraBold),
                            color = p.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "编辑账本与预算",
                            tint = p.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    val usageText = String.format(Locale.US, "%.1f%%", overview.usagePercent)
                    Text(
                        text = if (overview.includeWishlistInRemaining) {
                            "已规划占用总预算 $usageText（含待付及待购）"
                        } else {
                            "已使用总预算 $usageText（已实付 + 已签待付）"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textMuted
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(onClick = onOpenGallery, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "凭证图库",
                            tint = p.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onOpenShareReport, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "生成进度长图",
                            tint = p.terracotta,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onToggleThemeQuick, modifier = Modifier.size(38.dp)) {
                        val isDarkNow = p.isDark
                        Icon(
                            imageVector = if (isDarkNow) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "切换浅色/暗黑模式",
                            tint = p.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "设置与关于版本",
                                tint = p.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (hasUpdateAvailable) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(p.terracotta)
                            )
                        }
                    }
                }
            }
        }

        // Signature Style D Hero Dark Budget Card
        item(key = "hero_budget") {
            HeroDarkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = if (overview.isOverBudget) "预计已超支" else if (overview.includeWishlistInRemaining) "真正剩余机动预算" else "剩余预算（不含待购）",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (overview.isOverBudget) p.overrunRed else p.heroMuted
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = MoneyFormat.formatYuan(
                                if (overview.isOverBudget) -overview.effectiveRemainingFen else overview.effectiveRemainingFen
                            ),
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (overview.isOverBudget) p.overrunRed else p.heroText
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("总预算 ✎", style = MaterialTheme.typography.labelSmall, color = p.heroMuted)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = MoneyFormat.formatYuan(overview.totalBudgetFen),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = p.heroText
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                StackedProgressBar(
                    paidFraction = overview.paidBarFraction,
                    dueFraction = overview.dueBarFraction,
                    planFraction = overview.wishlistBarFraction,
                    trackColor = p.heroTrack,
                    heightDp = 10
                )

                Spacer(Modifier.height(12.dp))

                HorizontalDivider(color = p.heroDivider, thickness = 1.dp)

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroMetricItem(
                        label = "已实付 ›",
                        amount = MoneyFormat.formatYuan(overview.paidTotalFen),
                        dotColor = p.paidGreen,
                        onClick = onGoToLedgerTab,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricItem(
                        label = "已签待付 ›",
                        amount = MoneyFormat.formatYuan(overview.committedDueFen),
                        dotColor = p.dueOrange,
                        onClick = { onGoToProjectsTab(0) },
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricItem(
                        label = "待购预估 ›",
                        amount = MoneyFormat.formatYuan(overview.wishlistPlannedFen),
                        dotColor = p.plannedSlate,
                        onClick = onGoToWishlistTab,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Toggle whether wishlist counts toward remaining budget
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "不含待购剩 ${MoneyFormat.formatYuan(overview.remainingWithoutWishlistFen)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.heroMuted
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (overview.includeWishlistInRemaining) p.terracotta.copy(alpha = 0.25f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                1.dp,
                                if (overview.includeWishlistInRemaining) p.terracotta else p.heroDivider,
                                CircleShape
                            )
                            .clickable(onClick = onToggleIncludeWishlist)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (overview.includeWishlistInRemaining) "已计入待购预估 ✓" else "未计入待购预估",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.heroText
                        )
                    }
                }
            }
        }

        // First-launch welcome & demo card when completely empty
        if (uiState.isCompletelyEmpty) {
            item(key = "welcome_empty") {
                SurfaceCard(contentPadding = 18) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = p.terracotta)
                        Text("欢迎使用「筑账」", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "你可以直接点击右下角记第一笔账，或先载入一套真实装修示例账本（包含窗户定金/中期/尾款、装修公司增项、退瓷砖退款、待购冰箱等），体验完随时可一键清空。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onLoadDemoData,
                            colors = ButtonDefaults.buttonColors(containerColor = p.terracotta, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("载入示例体验", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onQuickAddPayment,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("直接记第一笔", color = p.textPrimary)
                        }
                    }
                }
            }
        }

        // Pending Deposits Reminder Section (Never forget to get property/vendor deposits back!)
        if (uiState.pendingDeposits.isNotEmpty()) {
            item(key = "sec_deposits") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Savings, contentDescription = null, tint = p.dueOrange, modifier = Modifier.size(16.dp))
                        Text(
                            text = "待退押金提醒（${uiState.pendingDeposits.size} 笔）",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = p.textPrimary
                        )
                    }
                    Text(
                        text = "共 ${MoneyFormat.formatYuan(uiState.pendingDepositsTotalFen)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.dueOrange
                    )
                }
            }
            items(uiState.pendingDeposits, key = { "dep_${it.id}" }) { dep ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = p.dueCardBg,
                    border = BorderStroke(1.dp, p.dueOrange.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditPayment(dep) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dep.stageLabel.ifBlank { "待退押金" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = listOf(
                                    DateFormatters.formatDate(dep.paidAt),
                                    dep.vendorName.takeIf { it.isNotBlank() },
                                    dep.note.takeIf { it.isNotBlank() }
                                ).filterNotNull().joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = p.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = MoneyFormat.formatYuan(dep.amountFen),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = p.dueOrange
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(p.paidGreen)
                                    .clickable { onRefundDeposit(dep) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "确认已退",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Pending Payment Plans (actionable!)
        if (uiState.upcomingPlans.isNotEmpty()) {
            item(key = "sec_upcoming") {
                SectionHeader(
                    title = "近期待付计划（${uiState.upcomingPlans.size} 笔）",
                    actionText = "看全部项目 ›",
                    onActionClick = { onGoToProjectsTab(0) }
                )
            }
            items(uiState.upcomingPlans.take(3), key = { "plan_${it.plan.id}" }) { upcoming ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = p.dueCardBg,
                    border = BorderStroke(1.dp, p.dueOrange.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenProject(upcoming.project.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${upcoming.project.name} · ${upcoming.plan.title}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            val sub = buildString {
                                if (upcoming.plan.dueDate != null) {
                                    append("预计 ${DateFormatters.formatMonthDay(upcoming.plan.dueDate)}")
                                }
                                if (upcoming.plan.triggerCondition.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(upcoming.plan.triggerCondition)
                                }
                                if (isEmpty()) append("待付计划节点")
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = p.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.width(10.dp))

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = MoneyFormat.formatYuan(upcoming.plan.amountFen),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = p.dueOrange
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(p.terracotta)
                                    .clickable { onConfirmPlan(upcoming.plan) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "确认已付",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Projects
        if (uiState.activeProjects.isNotEmpty()) {
            item(key = "sec_projects") {
                SectionHeader(
                    title = "进行中项目（${uiState.activeProjects.size} 项）",
                    actionText = "全部项目 ›",
                    onActionClick = { onGoToProjectsTab(0) }
                )
            }
            items(uiState.activeProjects.take(4), key = { "proj_${it.project.id}" }) { summary ->
                ProjectProgressCard(
                    summary = summary,
                    onClick = { onOpenProject(summary.project.id) }
                )
            }
        }

        // Always-visible Dedicated Pre-purchase Wishlist Section
        item(key = "sec_wishlist_home") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "预估待购清单（${uiState.plannedWishlistItems.size} 项）",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = p.textPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(p.terracottaSoft)
                            .clickable(onClick = onAddWishlist)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(13.dp))
                        Text("添待购", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.terracotta)
                    }
                    Text(
                        text = "全部 ›",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.terracotta,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onGoToWishlistTab)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }

        item(key = "wishlist_home_card") {
            if (uiState.plannedWishlistItems.isEmpty()) {
                SurfaceCard(onClick = onAddWishlist, contentPadding = 14) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.plannedSlateSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = p.plannedSlate, modifier = Modifier.size(19.dp))
                            }
                            Column {
                                Text("提前记下还没买的大件预估价", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                                Text("如家电、沙发、全屋定制，占住预算防超支，买了直接一键转记账", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                            }
                        }
                    }
                }
            } else {
                SurfaceCard(contentPadding = 0) {
                    val wishPreview = uiState.plannedWishlistItems.take(3)
                    wishPreview.forEachIndexed { idx, wish ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConvertWishlist(wish) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = wish.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = p.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${uiState.categoryById(wish.categoryId)?.name ?: "未分类"}${if (wish.note.isNotBlank()) " · ${wish.note}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "估 ${MoneyFormat.formatYuan(wish.estimatedAmountFen)}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = p.plannedSlate
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(p.terracottaSoft)
                                        .clickable { onConvertWishlist(wish) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("转购买", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.terracotta)
                                }
                            }
                        }
                        if (idx < wishPreview.lastIndex) HorizontalDivider(color = p.border)
                    }
                }
            }
        }

        // Recent Loose Expenses
        if (uiState.loosePayments.isNotEmpty()) {
            item(key = "sec_misc") {
                SectionHeader(
                    title = "最近零星单笔",
                    actionText = "全部明细 ›",
                    onActionClick = onGoToLedgerTab
                )
            }
            item(key = "misc_card") {
                SurfaceCard(contentPadding = 0) {
                    val loosePreview = uiState.loosePayments.take(3)
                    loosePreview.forEachIndexed { idx, pay ->
                        val signed = AccountingEngine.signedPaymentFen(pay)
                        val isRefund = pay.paymentTypeEnum() == PaymentType.REFUND
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditPayment(pay) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pay.stageLabel.ifBlank { "零星支出" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = p.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("零星单笔 · ${DateFormatters.formatMonthDay(pay.paidAt)}")
                                        if (pay.vendorName.isNotBlank()) append(" · ${pay.vendorName}")
                                        else if (pay.paymentMethod.isNotBlank()) append(" · ${pay.paymentMethod}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.textMuted
                                )
                            }
                            Text(
                                text = if (isRefund) "+${MoneyFormat.formatYuan(pay.amountFen)}" else MoneyFormat.formatYuan(signed),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isRefund) p.paidGreen else p.textPrimary
                            )
                        }
                        if (idx < loosePreview.lastIndex) HorizontalDivider(color = p.border)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricItem(
    label: String,
    amount: String,
    dotColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = p.heroMuted)
        }
        Text(
            text = amount,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = p.heroText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
