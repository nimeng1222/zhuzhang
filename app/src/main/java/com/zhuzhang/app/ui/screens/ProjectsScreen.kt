package com.zhuzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.ProjectSummary
import com.zhuzhang.app.ui.bento.BentoLogic
import com.zhuzhang.app.ui.bento.MilestoneNode
import com.zhuzhang.app.ui.bento.MilestoneState
import com.zhuzhang.app.ui.components.BentoBadge
import com.zhuzhang.app.ui.components.BentoCard
import com.zhuzhang.app.ui.components.BentoPillButton
import com.zhuzhang.app.ui.components.BentoSectionTitle
import com.zhuzhang.app.ui.components.BentoSheet
import com.zhuzhang.app.ui.components.CategoryGlyph
import com.zhuzhang.app.ui.components.PillStyle
import com.zhuzhang.app.ui.components.RoundIconButton
import com.zhuzhang.app.ui.components.SubBar
import com.zhuzhang.app.ui.components.categoryAccentColor
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

private val STAGE_NAMES = listOf("开工", "水电", "泥木", "油漆", "安装", "软装")
private val STAGE_HINTS = listOf(
    "开工准备与拆改：核对合同、首期款与物业押金",
    "水电阶段：验收后支付水电款，留意增项单",
    "泥木阶段：贴砖、吊顶与找平，验收后付泥木款",
    "油漆阶段：基层处理与面漆，核对材料品牌",
    "安装阶段：门窗、橱柜、卫浴进场安装与验收",
    "软装进场：家具家电入场，核对尾款与质保"
)

@Composable
fun ProjectsScreen(
    uiState: MainUiState,
    constructionStage: Int,
    onStageChange: (Int) -> Unit,
    onOpenProject: (Long) -> Unit,
    onCreateProject: () -> Unit,
    onOpenVendor: (String) -> Unit,
    onCreateVendor: () -> Unit,
    onAddWishlist: () -> Unit,
    onEditWishlist: (WishlistItemEntity) -> Unit,
    onConvertWishlist: (WishlistItemEntity) -> Unit,
    onConfirmPlan: (PaymentPlanEntity) -> Unit,
    onAddPaymentForProject: (Long) -> Unit,
    modifier: Modifier = Modifier,
    scrollToWishlist: Boolean = false,
    onConsumeScroll: () -> Unit = {}
) {
    val p = ZhuZhangTheme.palette
    val listState = rememberLazyListState()
    var showCreateMenu by remember { mutableStateOf(false) }
    var selectedNodes by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    val stage = constructionStage.coerceIn(0, STAGE_NAMES.lastIndex)

    val active = uiState.activeProjects
    val convertedItems = remember(uiState.wishlistItems) {
        uiState.wishlistItems.filter { it.status == WishlistStatus.CONVERTED.name }
    }
    val nextDue = uiState.upcomingPlans.firstOrNull()

    val itemKeys = remember(active, convertedItems.size) {
        buildList {
            add("subbar")
            add("stage_card")
            add("ms_title")
            if (active.isEmpty()) add("ms_empty") else active.forEach { add("ms_${it.project.id}") }
            add("wish_title")
            if (uiState.plannedWishlistItems.isEmpty()) add("wish_empty") else add("wish_row")
            if (convertedItems.isNotEmpty()) {
                add("conv_title")
                convertedItems.forEach { add("conv_${it.id}") }
            }
            add("vendor_title")
            if (uiState.vendorSummaries.isEmpty()) add("vendor_empty") else add("vendor_row")
            add("settled_title")
            if (uiState.settledProjects.isEmpty()) add("settled_empty") else add("settled_row")
        }
    }

    LaunchedEffect(scrollToWishlist, itemKeys) {
        if (scrollToWishlist) {
            val idx = itemKeys.indexOf("wish_title")
            if (idx >= 0) listState.animateScrollToItem(idx)
            onConsumeScroll()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item(key = "subbar") {
            SubBar(title = "工程轨道") {
                RoundIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "新建项目 / 商家 / 待购",
                    onClick = { showCreateMenu = true }
                )
            }
        }

        item(key = "stage_card") {
            BentoCard(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "施工进度",
                        color = p.textPrimary,
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    BentoBadge(
                        text = "第 ${stage + 1} 站 · ${STAGE_NAMES[stage]}",
                        bg = p.accentSoft,
                        fg = p.accent
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(10f / 12f)
                            .padding(top = 11.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(p.trackMuted)
                    )
                    // 进度条：灰色轨道上面只画「已到站」那一段，不铺满
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(10f / 12f)
                            .padding(top = 11.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (STAGE_NAMES.size > 1) stage.toFloat() / (STAGE_NAMES.size - 1).toFloat() else 0f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(p.accent)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        STAGE_NAMES.forEachIndexed { idx, name ->
                            val done = idx < stage
                            val now = idx == stage
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onStageChange(idx) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        now -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(p.orange)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(17.dp)
                                                    .clip(CircleShape)
                                                    .background(p.surface)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(p.orange)
                                            )
                                        }
                                        done -> Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(p.accent)
                                        )
                                        else -> Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(p.surface)
                                                .border(3.dp, p.trackMuted, CircleShape)
                                        )
                                    }
                                }
                                Text(
                                    text = name,
                                    color = if (now) p.accent else p.textMuted,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = if (now) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Text(
                    text = STAGE_HINTS[stage],
                    color = p.textMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (nextDue != null) {
                    Text(
                        text = "下一笔待付：${nextDue.project.name} · ${nextDue.plan.title} ${MoneyFormat.formatYuan(nextDue.plan.amountFen)}" +
                            (nextDue.plan.dueDate?.let { "（预计 ${DateFormatters.formatMonthDay(it)}）" } ?: ""),
                        color = p.orangeText,
                        fontSize = 10.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        item(key = "ms_title") {
            BentoSectionTitle(
                title = "进行中 · 里程碑节点",
                actionText = "点节点查看付款条件",
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }

        if (active.isEmpty()) {
            item(key = "ms_empty") {
                BentoCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    onClick = onCreateProject,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "还没有进行中的项目",
                        color = p.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "把窗户、装修公司、全屋定制这类分多次付款的大项建为项目，定金 / 中期款 / 尾款一目了然。",
                        color = p.textMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            items(active, key = { "ms_${it.project.id}" }) { summary ->
                MilestoneProjectCard(
                    summary = summary,
                    selectedIndex = selectedNodes[summary.project.id],
                    onSelectNode = { idx ->
                        selectedNodes = selectedNodes + (summary.project.id to idx)
                    },
                    onOpen = { onOpenProject(summary.project.id) },
                    onConfirmPlan = onConfirmPlan,
                    onAddPayment = { onAddPaymentForProject(summary.project.id) },
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }

        item(key = "wish_title") {
            BentoSectionTitle(
                title = "待购清单 · ${MoneyFormat.formatYuan(uiState.overview.wishlistPlannedFen)}",
                actionText = "${uiState.plannedWishlistItems.size} 件待买 · 添加",
                onActionClick = onAddWishlist,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }

        if (uiState.plannedWishlistItems.isEmpty()) {
            item(key = "wish_empty") {
                BentoCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    onClick = onAddWishlist,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "还没有预估待购项",
                        color = p.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "还没下单的全屋定制、冰箱、沙发、灯具，先记预估价占住预算；决定下单时点「转购」一键变成项目或单笔支付。",
                        color = p.textMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            item(key = "wish_row") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.plannedWishlistItems, key = { it.id }) { item ->
                        val cat = uiState.categoryById(item.categoryId)
                        val accent = categoryAccentColor(cat?.iconKey ?: "category", cat?.colorHex)
                        Column(
                            modifier = Modifier
                                .width(124.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(p.surface)
                                .border(1.dp, p.border, RoundedCornerShape(16.dp))
                                .clickable { onEditWishlist(item) }
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = cat?.name ?: "未分类",
                                    color = p.textMuted,
                                    fontSize = 9.5.sp,
                                    lineHeight = 13.sp,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = item.name,
                                color = p.textPrimary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Text(
                                text = MoneyFormat.formatYuan(item.estimatedAmountFen),
                                color = p.textPrimary,
                                fontSize = 16.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            BentoPillButton(
                                text = "转购",
                                onClick = { onConvertWishlist(item) },
                                style = PillStyle.Soft,
                                height = 28.dp,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (convertedItems.isNotEmpty()) {
            item(key = "conv_title") {
                BentoSectionTitle(
                    title = "已转入正式记账（${convertedItems.size}）",
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
            items(convertedItems, key = { "conv_${it.id}" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.greenSoft)
                        .clickable { onEditWishlist(item) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = p.greenText,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${item.name}（${if (item.convertedType == "PROJECT") "已转为分期项目" else "已转为单笔实付"}）",
                            color = p.greenText,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "原估 ${MoneyFormat.formatYuan(item.estimatedAmountFen)}",
                        color = p.greenText,
                        fontSize = 10.5.sp,
                        maxLines = 1
                    )
                }
            }
        }

        item(key = "vendor_title") {
            BentoSectionTitle(
                title = "同店商家（${uiState.vendorSummaries.size}）",
                actionText = "新建商家",
                onActionClick = onCreateVendor,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }

        if (uiState.vendorSummaries.isEmpty()) {
            item(key = "vendor_empty") {
                BentoCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, tint = p.accent)
                        Text(
                            text = "暂无商家店铺分组",
                            color = p.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "记零星单笔时填写商家，或在「流水」页多选几笔后点「归为同商家」，同一家店的消费会自动汇总在这里。",
                        color = p.textMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            item(key = "vendor_row") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.vendorSummaries, key = { "v_${it.name}" }) { vendor ->
                        Column(
                            modifier = Modifier
                                .width(168.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(p.surface)
                                .border(1.dp, p.border, RoundedCornerShape(18.dp))
                                .clickable { onOpenVendor(vendor.name) }
                                .padding(12.dp)
                        ) {
                            Text(
                                text = vendor.name,
                                color = p.textPrimary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = MoneyFormat.formatYuan(vendor.totalPaidNetFen),
                                color = p.textPrimary,
                                fontSize = 17.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Text(
                                text = buildString {
                                    append("${vendor.payments.size} 笔消费")
                                    if (vendor.projects.isNotEmpty()) append(" · ${vendor.projects.size} 个项目")
                                    if (vendor.remainingDueFen > 0L) append(" · 待付 ${BentoFormatWan(vendor.remainingDueFen)}")
                                },
                                color = p.textMuted,
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item(key = "settled_title") {
            BentoSectionTitle(
                title = "已结清（${uiState.settledProjects.size}）",
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }

        if (uiState.settledProjects.isEmpty()) {
            item(key = "settled_empty") {
                Text(
                    text = "付完尾款后，可在项目详情页点「标记结清」，自动归档并清零剩余待付。",
                    color = p.textMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }
        } else {
            item(key = "settled_row") {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.settledProjects.forEach { summary ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.greenSoft)
                                .clickable { onOpenProject(summary.project.id) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = p.greenText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "已结清 · ${summary.project.name}（净付 ${MoneyFormat.formatYuan(summary.totalPaidNetFen)}）",
                                    color = p.greenText,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(text = "已归档", color = p.greenText, fontSize = 10.5.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showCreateMenu) {
        BentoSheet(onDismiss = { showCreateMenu = false }) {
            Text(
                text = "新建",
                color = p.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            CreateMenuRow(
                title = "新建项目",
                subtitle = "分多次付款的大项，可排定金 / 中期款 / 尾款节点",
                onClick = { showCreateMenu = false; onCreateProject() }
            )
            CreateMenuRow(
                title = "新建商家 / 店铺",
                subtitle = "同一家店的消费自动归组，方便找店与售后",
                onClick = { showCreateMenu = false; onCreateVendor() }
            )
            CreateMenuRow(
                title = "添加预估待购",
                subtitle = "还没买的大件先记预估价，占住预算",
                onClick = { showCreateMenu = false; onAddWishlist() }
            )
        }
    }
}

private fun BentoFormatWan(fen: Long): String = com.zhuzhang.app.ui.bento.BentoFormat.wan(fen)

@Composable
private fun CreateMenuRow(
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
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = p.textMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun MilestoneProjectCard(
    summary: ProjectSummary,
    selectedIndex: Int?,
    onSelectNode: (Int) -> Unit,
    onOpen: () -> Unit,
    onConfirmPlan: (PaymentPlanEntity) -> Unit,
    onAddPayment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val proj = summary.project
    val nodes = remember(summary) { BentoLogic.buildMilestones(summary) }
    val defaultIndex = remember(nodes) {
        val nextIdx = nodes.indexOfFirst { it.state == MilestoneState.NEXT }
        if (nextIdx >= 0) nextIdx else (nodes.size - 1).coerceAtLeast(0)
    }
    val currentIndex = (selectedIndex ?: defaultIndex).coerceIn(0, (nodes.size - 1).coerceAtLeast(0))
    val selectedNode: MilestoneNode? = nodes.getOrNull(currentIndex)

    BentoCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryGlyph(
                iconKey = summary.category?.iconKey ?: "category",
                colorHex = summary.category?.colorHex
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = proj.name,
                        color = p.textPrimary,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (summary.addonNetFen > 0L) {
                        BentoBadge(
                            text = "增项 ${MoneyFormat.formatYuan(summary.addonNetFen)}",
                            bg = p.orangeSoft,
                            fg = p.orangeText
                        )
                    }
                }
                Text(
                    text = buildString {
                        if (proj.contractTotalFen != null) {
                            append("原合同 ${MoneyFormat.formatYuan(proj.contractTotalFen)} · ")
                        }
                        append("实际已付 ${MoneyFormat.formatYuan(summary.totalPaidNetFen)}")
                    },
                    color = p.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (summary.remainingDueFen > 0L) "待付" else "已付清",
                    color = p.textMuted,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
                Text(
                    text = MoneyFormat.formatYuan(summary.remainingDueFen),
                    color = if (summary.remainingDueFen > 0L) p.orangeText else p.greenText,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }

        if (nodes.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "还没有付款记录或待付节点",
                    color = p.textMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                BentoPillButton(
                    text = "记一笔",
                    onClick = onAddPayment,
                    height = 28.dp,
                    fontSize = 11.sp
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 9.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                nodes.forEachIndexed { idx, node ->
                    val isSelected = idx == currentIndex
                    val (bg, fg) = when {
                        isSelected -> p.accent to p.accentOn
                        node.state == MilestoneState.DONE -> p.greenSoft to p.greenText
                        else -> p.chipBg to p.textMuted
                    }
                    Box(
                        modifier = Modifier
                            .width(78.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(bg)
                            .clickable { onSelectNode(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = node.label,
                            color = fg,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedNode?.note.orEmpty(),
                    color = p.textMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                when {
                    selectedNode == null -> {}
                    selectedNode.state == MilestoneState.DONE || selectedNode.state == MilestoneState.SKIPPED -> {
                        BentoPillButton(
                            text = "查看",
                            onClick = onOpen,
                            style = PillStyle.Neutral,
                            height = 28.dp,
                            fontSize = 11.sp
                        )
                    }
                    selectedNode.plan != null -> {
                        BentoPillButton(
                            text = "确认已付",
                            onClick = { onConfirmPlan(selectedNode.plan) },
                            height = 28.dp,
                            fontSize = 11.sp
                        )
                    }
                    else -> {
                        BentoPillButton(
                            text = "记一笔",
                            onClick = onAddPayment,
                            height = 28.dp,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}
