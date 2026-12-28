package com.zhuzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.bento.AlertLevel
import com.zhuzhang.app.ui.bento.BentoFormat
import com.zhuzhang.app.ui.bento.BentoLogic
import com.zhuzhang.app.ui.components.BentoCard
import com.zhuzhang.app.ui.components.BentoPillButton
import com.zhuzhang.app.ui.components.PillStyle
import com.zhuzhang.app.ui.components.SubBar
import com.zhuzhang.app.ui.components.WaterTank
import com.zhuzhang.app.ui.components.categoryAccentColor
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import kotlin.math.roundToInt

/**
 * 预算水舱：四根水柱（已实付 / 待付 / 待购预扣 / 机动），
 * 预扣比例滑块与涨价压测都是本地模拟，只读真实账目，不写任何数据。
 */
@Composable
fun BudgetScreen(
    uiState: MainUiState,
    onOpenStats: () -> Unit,
    onOpenProjects: () -> Unit,
    onToggleIncludeWishlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val overview = uiState.overview
    val includeWishlist = uiState.config.includeWishlistInRemaining
    val now = remember { System.currentTimeMillis() }

    var reservePct by remember(includeWishlist) { mutableIntStateOf(if (includeWishlist) 100 else 0) }
    var stressOn by remember { androidx.compose.runtime.mutableStateOf(false) }
    var stressPct by remember { mutableIntStateOf(10) }
    var selectedTank by remember { mutableIntStateOf(3) }

    val sim = BentoLogic.simulateBudget(overview, reservePct, if (stressOn) stressPct else 0)
    val overdue = remember(uiState.upcomingPlans, now) {
        BentoLogic.overduePlans(uiState.upcomingPlans, now)
    }
    val alert = BentoLogic.computeHomeAlert(overview, overdue.size, overdue.sumOf { it.plan.amountFen })

    val tankInfos = listOf(
        "已实付 ${MoneyFormat.formatYuan(sim.paidFen)} · 占总预算 ${BentoFormat.percent(sim.fractionOfTotal(sim.paidFen))}，资金已落地。",
        "已签待付 ${MoneyFormat.formatYuan(sim.dueFen)} · 占总预算 ${BentoFormat.percent(sim.fractionOfTotal(sim.dueFen))}，来自未结清项目的合同尾款与待付节点。",
        "待购预扣 ${MoneyFormat.formatYuan(sim.wishlistReservedFen)} · 按待购预估的 $reservePct% 预扣" +
            if (stressOn) "，再模拟上涨 $stressPct%。" else "。",
        if (sim.isOverBudget) {
            "预计超支 ${MoneyFormat.formatYuan(-sim.remainingFen)} · 压减待购或重排预算后再下单。"
        } else {
            "机动剩余 ${MoneyFormat.formatYuan(sim.remainingFen)} · 拖动预扣滑块看它的消长。"
        }
    )

    val nextTwo = uiState.upcomingPlans.take(2)
    val nextTwoSum = nextTwo.sumOf { it.plan.amountFen }
    val monthly = uiState.stats.byMonth.filter { it.paidNetFen > 0L }
    val avgMonthly = if (monthly.isEmpty()) 0L else monthly.sumOf { it.paidNetFen } / monthly.size
    val latestMonth = uiState.stats.byMonth.lastOrNull()
    val monthNote = when {
        latestMonth == null || avgMonthly <= 0L -> "记一笔后显示月均消耗"
        latestMonth.paidNetFen < avgMonthly -> "${latestMonth.yearMonth.monthValue} 月低于月均 ›"
        latestMonth.paidNetFen > avgMonthly -> "${latestMonth.yearMonth.monthValue} 月高于月均 ›"
        else -> "${latestMonth.yearMonth.monthValue} 月与月均持平 ›"
    }

    val canApplyRealSetting = !stressOn &&
        ((reservePct == 100 && !includeWishlist) || (reservePct == 0 && includeWishlist))

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "subbar") {
            SubBar(title = "预算水舱") {
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(p.surface)
                        .clickable(onClick = onOpenStats)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = p.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "看趋势",
                        color = p.accent,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item(key = "tank_title") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "四层资金水舱",
                    color = p.textPrimary,
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "总预算 ${MoneyFormat.formatYuan(overview.totalBudgetFen)}",
                    color = p.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item(key = "tanks") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                val tanks = listOf(
                    TankData("已实付", sim.paidFen, p.green, BentoLogic.lighten(p.green, 0.25f), BentoLogic.darken(p.green, 0.08f)),
                    TankData("待付", sim.dueFen, p.orange, BentoLogic.lighten(p.orange, 0.25f), BentoLogic.darken(p.orange, 0.12f)),
                    TankData("待购", sim.wishlistReservedFen, p.indigo, BentoLogic.lighten(p.indigo, 0.25f), BentoLogic.darken(p.indigo, 0.08f)),
                    TankData(
                        if (sim.isOverBudget) "超支" else "机动",
                        if (sim.isOverBudget) -sim.remainingFen else sim.remainingFen,
                        if (sim.isOverBudget) p.red else p.accent,
                        BentoLogic.lighten(if (sim.isOverBudget) p.red else p.accent, 0.25f),
                        BentoLogic.darken(if (sim.isOverBudget) p.red else p.accent, 0.08f)
                    )
                )
                tanks.forEachIndexed { idx, tank ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTank = idx },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WaterTank(
                            fraction = sim.fractionOfTotal(tank.amountFen),
                            liquidTop = tank.top,
                            liquidBottom = tank.bottom,
                            selected = selectedTank == idx,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = BentoFormat.percent(sim.fractionOfTotal(tank.amountFen)),
                            color = p.textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Text(
                            text = "${tank.label} ${BentoFormat.wan(tank.amountFen)}",
                            color = p.textMuted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item(key = "tank_info") {
            Text(
                text = tankInfos[selectedTank.coerceIn(0, tankInfos.lastIndex)],
                color = p.textSecondary,
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.surface)
                    .padding(horizontal = 13.dp, vertical = 10.dp)
            )
        }

        item(key = "warn_bar") {
            val isDanger = alert?.level == AlertLevel.DANGER || sim.isOverBudget
            val bg = when {
                isDanger -> p.redSoft
                alert != null -> p.orangeSoft
                else -> p.greenSoft
            }
            val fg = when {
                isDanger -> p.redText
                alert != null -> p.orangeText
                else -> p.greenText
            }
            val title = when {
                sim.isOverBudget -> "模拟结果：预计超支 ${MoneyFormat.formatYuan(-sim.remainingFen)}"
                alert != null -> "预警：${alert.title}"
                else -> "预算状态正常"
            }
            val subtitle = when {
                sim.isOverBudget -> "按当前模拟的预扣与涨幅，需要再压减 ${MoneyFormat.formatYuan(-sim.remainingFen)}"
                alert != null -> alert.subtitle
                else -> "机动剩余 ${MoneyFormat.formatYuan(sim.remainingFen)}，占总预算 ${BentoFormat.percent(sim.fractionOfTotal(sim.remainingFen))}"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .border(1.dp, fg.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (alert != null || sim.isOverBudget) p.orange else p.green),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = fg,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = subtitle,
                        color = fg.copy(alpha = 0.85f),
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        item(key = "alloc_panel") {
            BentoCard(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "待购预扣比例",
                            color = p.indigo,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (stressOn) "涨价模拟 +$stressPct%" else "$reservePct%",
                            color = p.textPrimary,
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "机动剩余",
                            color = p.textMuted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = BentoFormat.signedYuan(sim.remainingFen),
                            color = if (sim.isOverBudget) p.redText else p.accent,
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }

                Slider(
                    value = reservePct.toFloat(),
                    onValueChange = { reservePct = it.roundToInt().coerceIn(0, 100) },
                    valueRange = 0f..100f,
                    steps = 19,
                    colors = SliderDefaults.colors(
                        thumbColor = p.surface,
                        activeTrackColor = p.indigo,
                        inactiveTrackColor = p.indigoSoft,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "0% 全部留在手里", color = p.textMuted, fontSize = 10.sp)
                    Text(text = "100% 稳妥占住预算", color = p.textMuted, fontSize = 10.sp)
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(100 to "全预扣", 50 to "半预扣", 0 to "不预扣").forEach { (pct, label) ->
                        val on = !stressOn && reservePct == pct
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (on) p.indigo else p.chipBg)
                                .clickable {
                                    stressOn = false
                                    reservePct = pct
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (on) Color.White else p.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (stressOn) p.red else p.redSoft)
                            .clickable { stressOn = !stressOn },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "涨价压测",
                            color = if (stressOn) Color.White else p.redText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                if (stressOn) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "假设待购上涨",
                            color = p.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        listOf(10, 20, 30).forEach { pct ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(if (stressPct == pct) p.redSoft else p.chipBg)
                                    .clickable { stressPct = pct },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+$pct%",
                                    color = if (stressPct == pct) p.redText else p.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = "待购预估 ${MoneyFormat.formatYuan(overview.wishlistPlannedFen)} → 模拟 ${MoneyFormat.formatYuan(sim.wishlistReservedFen)}",
                        color = p.textMuted,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "模拟测算不会写入账本",
                        color = p.textMuted,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (canApplyRealSetting) {
                        BentoPillButton(
                            text = if (reservePct == 100) "设为实际：全额预扣" else "设为实际：不预扣",
                            onClick = onToggleIncludeWishlist,
                            style = PillStyle.Soft,
                            height = 28.dp,
                            fontSize = 11.sp
                        )
                    }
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
                        .clip(RoundedCornerShape(19.dp))
                        .background(Brush.horizontalGradient(listOf(p.heroStart, p.heroEnd)))
                        .clickable(onClick = onOpenProjects)
                        .padding(horizontal = 13.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = "接下来两笔待付",
                        color = p.heroMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = MoneyFormat.formatYuan(nextTwoSum),
                        color = p.heroText,
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (nextTwo.isEmpty()) {
                            "暂无待付节点"
                        } else {
                            nextTwo.joinToString(" + ") {
                                "${BentoLogic.shortLabel(it.plan.title)} ${BentoFormat.wan(it.plan.amountFen)}"
                            }
                        },
                        color = p.orange,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(19.dp))
                        .background(p.surface)
                        .clickable(onClick = onOpenStats)
                        .padding(horizontal = 13.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = "月均实付消耗",
                        color = p.textMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = MoneyFormat.formatYuan(avgMonthly),
                        color = p.textPrimary,
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = monthNote,
                        color = if (latestMonth != null && avgMonthly > 0L && latestMonth.paidNetFen <= avgMonthly) p.greenText else p.orangeText,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item(key = "category_breakdown") {
            BentoCard(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "分项构成",
                    color = p.textPrimary,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "各大类已实付 / 待付 / 待购，按真实账目汇总",
                    color = p.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                )
                val rows = uiState.stats.byCategory
                if (rows.isEmpty()) {
                    Text(
                        text = "还没有任何分类数据。",
                        color = p.textMuted,
                        fontSize = 12.sp
                    )
                } else {
                    val maxTotal = rows.maxOf { (it.paidFen + it.dueFen + it.wishlistFen).coerceAtLeast(1L) }
                    rows.forEach { stat ->
                        val accent = categoryAccentColor(stat.iconKey, stat.colorHex)
                        val total = stat.paidFen + stat.dueFen + stat.wishlistFen
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = stat.categoryName,
                                        color = p.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = MoneyFormat.formatYuan(stat.paidFen),
                                    color = p.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(p.trackMuted),
                                horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                            ) {
                                val base = maxTotal.toFloat()
                                if (stat.paidFen > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(stat.paidFen.toFloat() / base)
                                            .fillMaxHeight()
                                            .background(p.green)
                                    )
                                }
                                if (stat.dueFen > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(stat.dueFen.toFloat() / base)
                                            .fillMaxHeight()
                                            .background(p.orange)
                                    )
                                }
                                if (stat.wishlistFen > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(stat.wishlistFen.toFloat() / base)
                                            .fillMaxHeight()
                                            .background(p.indigo)
                                    )
                                }
                                val rest = (maxTotal - total).coerceAtLeast(0L)
                                if (rest > 0L) {
                                    Spacer(modifier = Modifier.weight(rest.toFloat() / base))
                                }
                            }
                            val detail = buildString {
                                append("已实付 ${BentoFormat.percent(stat.shareOfPaid)}")
                                if (stat.dueFen > 0L) append(" · 待付 ${MoneyFormat.formatYuan(stat.dueFen)}")
                                if (stat.wishlistFen > 0L) append(" · 待购 ${MoneyFormat.formatYuan(stat.wishlistFen)}")
                            }
                            Text(
                                text = detail,
                                color = p.textMuted,
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class TankData(
    val label: String,
    val amountFen: Long,
    val color: Color,
    val top: Color,
    val bottom: Color
)
