package com.zhuzhang.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.bento.BentoLogic
import com.zhuzhang.app.ui.components.BentoCard
import com.zhuzhang.app.ui.components.SubBar
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

/**
 * 预算账单：顶部大字先说「预计还能花多少」，下面依次是
 * 装修总预算 / 已经付了 / 合同还要付 / 待购预计花费 / 预计剩余。
 * 金额口径与四层预算一致（已实付、合同待付、待购预估、机动剩余）。
 * 「含待购」开关决定待购预估是否计入；涨价压测等模拟收在折叠的「试算」里，只读不写。
 */
@Composable
fun BudgetScreen(
    uiState: MainUiState,
    onToggleIncludeWishlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val overview = uiState.overview
    val includeWishlist = overview.includeWishlistInRemaining
    val remainingFen = overview.effectiveRemainingFen
    val overBudget = remainingFen < 0L

    var simExpanded by remember { mutableStateOf(false) }
    var reservePct by remember(includeWishlist) { mutableIntStateOf(if (includeWishlist) 100 else 0) }
    var stressPct by remember { mutableIntStateOf(0) }
    val sim = BentoLogic.simulateBudget(overview, reservePct, stressPct)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp)
    ) {
        SubBar(title = "预算")

        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            Text(
                text = if (overBudget) "预计超支" else "预计还能花",
                color = if (overBudget) p.redText else p.textSecondary,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = MoneyFormat.formatYuan(if (overBudget) -remainingFen else remainingFen),
                color = if (overBudget) p.redText else p.textPrimary,
                fontSize = 40.sp,
                lineHeight = 48.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        BentoCard(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            BillRow(
                label = "装修总预算",
                amountFen = overview.totalBudgetFen,
                caption = "账本里设定的预算总额"
            )
            HorizontalDivider(color = p.hairline)
            BillRow(
                label = "已经付了",
                amountFen = overview.paidTotalFen,
                caption = "流水里已记下的实付，退款已冲减"
            )
            HorizontalDivider(color = p.hairline)
            BillRow(
                label = "合同还要付",
                amountFen = overview.committedDueFen,
                caption = "进行中项目还没付的合同款和节点"
            )
            HorizontalDivider(color = p.hairline)
            BillRow(
                label = "待购预计花费",
                amountFen = overview.wishlistPlannedFen,
                caption = if (includeWishlist) "还没买的待购清单预估，已计入" else "还没买的待购清单预估，未计入",
                dimmed = !includeWishlist
            )
            HorizontalDivider(color = p.border, thickness = 1.5.dp)
            BillRow(
                label = "预计剩余",
                amountFen = remainingFen,
                caption = if (includeWishlist) {
                    "总预算 − 已经付了 − 合同还要付 − 待购预计花费"
                } else {
                    "总预算 − 已经付了 − 合同还要付（不含待购）"
                },
                emphasize = true
            )
        }

        Spacer(Modifier.height(10.dp))

        BentoCard(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "含待购",
                    color = p.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = includeWishlist,
                    onCheckedChange = { onToggleIncludeWishlist() }
                )
            }
            Text(
                text = "打开：把「待购预计花费」也算进已经占用的钱。关闭：只算「已经付了」和「合同还要付」。",
                color = p.textSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = if (overview.wishlistPlannedFen > 0L) {
                    "两种算法相差 ${MoneyFormat.formatYuan(overview.wishlistPlannedFen)}：" +
                        "含待购时预计剩余 ${MoneyFormat.formatYuan(overview.remainingWithWishlistFen)}，" +
                        "不含时 ${MoneyFormat.formatYuan(overview.remainingWithoutWishlistFen)}。"
                } else {
                    "现在没有待购项，两种算法结果相同。"
                },
                color = p.textMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        BentoCard(
            modifier = Modifier.padding(horizontal = 14.dp),
            onClick = { simExpanded = !simExpanded },
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "试算（涨价压测）",
                        color = p.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "仅试算，不写入账本",
                        color = p.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (simExpanded) "收起" else "展开",
                    tint = p.textMuted,
                    modifier = Modifier.rotate(if (simExpanded) 180f else 0f)
                )
            }

            if (simExpanded) {
                Spacer(Modifier.height(12.dp))
                Text(text = "待购按多少比例占预算", color = p.textSecondary, fontSize = 12.sp)
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(100 to "全额", 50 to "一半", 0 to "不计").forEach { (pct, label) ->
                        SimChip(text = label, selected = reservePct == pct, onClick = { reservePct = pct })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(text = "假设待购涨价", color = p.textSecondary, fontSize = 12.sp)
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "不涨", 10 to "+10%", 20 to "+20%", 30 to "+30%").forEach { (pct, label) ->
                        SimChip(text = label, selected = stressPct == pct, onClick = { stressPct = pct })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.chipBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "试算结果（不写入账本）",
                        color = p.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "待购占用" + if (stressPct > 0) "（含涨价 $stressPct%）" else "",
                            color = p.textSecondary,
                            fontSize = 13.sp
                        )
                        Text(
                            text = MoneyFormat.formatYuan(sim.wishlistReservedFen),
                            color = p.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (sim.isOverBudget) "试算后超支" else "试算后还能花",
                            color = p.textSecondary,
                            fontSize = 13.sp
                        )
                        Text(
                            text = MoneyFormat.formatYuan(if (sim.isOverBudget) -sim.remainingFen else sim.remainingFen),
                            color = if (sim.isOverBudget) p.redText else p.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BillRow(
    label: String,
    amountFen: Long,
    caption: String,
    emphasize: Boolean = false,
    dimmed: Boolean = false
) {
    val p = ZhuZhangTheme.palette
    val negative = amountFen < 0L
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = label,
                color = if (dimmed) p.textMuted else p.textPrimary,
                fontSize = if (emphasize) 16.sp else 15.sp,
                lineHeight = if (emphasize) 22.sp else 20.sp,
                fontWeight = if (emphasize) FontWeight.Bold else FontWeight.SemiBold
            )
            Text(
                text = caption,
                color = p.textMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Text(
            text = MoneyFormat.formatYuan(amountFen),
            color = when {
                negative -> p.redText
                dimmed -> p.textMuted
                emphasize -> p.accent
                else -> p.textPrimary
            },
            fontSize = if (emphasize) 19.sp else 16.sp,
            fontWeight = if (emphasize) FontWeight.ExtraBold else FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun SimChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(if (selected) p.accent else p.chipBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) p.accentOn else p.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
