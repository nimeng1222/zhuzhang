package com.zhuzhang.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Bathtub
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DoorSliding
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.PlanStatus
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.ProjectSummary
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import com.zhuzhang.app.ui.theme.parseHexColor

fun categoryIconVector(iconKey: String): ImageVector = when (iconKey) {
    "construction" -> Icons.Rounded.Construction
    "layers" -> Icons.Rounded.Layers
    "window" -> Icons.Rounded.Window
    "door_sliding" -> Icons.Rounded.DoorSliding
    "bathtub" -> Icons.Rounded.Bathtub
    "kitchen" -> Icons.Rounded.Kitchen
    "chair" -> Icons.Rounded.Chair
    "architecture" -> Icons.Rounded.Architecture
    "more" -> Icons.Rounded.MoreHoriz
    else -> Icons.Rounded.Category
}

@Composable
fun HeroDarkCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = ZhuZhangTheme.palette
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = if (p.isDark) 4.dp else 10.dp, shape = shape, clip = false)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(p.heroStart, p.heroEnd)
                )
            )
            .border(1.dp, p.heroBorder, shape)
            .padding(18.dp)
    ) {
        Column(content = content)
    }
}

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: Int = 14,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = ZhuZhangTheme.palette
    val shape = RoundedCornerShape(16.dp)
    val baseMod = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(p.surface)
        .border(1.dp, p.border, shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(contentPadding.dp)

    Column(modifier = baseMod, content = content)
}

@Composable
fun StackedProgressBar(
    paidFraction: Float,
    dueFraction: Float,
    planFraction: Float,
    trackColor: Color,
    heightDp: Int = 9,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val paid = paidFraction.coerceIn(0f, 1f)
    val due = dueFraction.coerceIn(0f, (1f - paid).coerceAtLeast(0f))
    val plan = planFraction.coerceIn(0f, (1f - paid - due).coerceAtLeast(0f))

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(CircleShape)
            .background(trackColor),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (paid > 0.005f) {
            Box(
                modifier = Modifier
                    .weight(paid)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(p.paidGreen)
            )
        }
        if (due > 0.005f) {
            Box(
                modifier = Modifier
                    .weight(due)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(p.dueOrange)
            )
        }
        if (plan > 0.005f) {
            Box(
                modifier = Modifier
                    .weight(plan)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(p.plannedSlate)
            )
        }
        val rem = (1f - paid - due - plan).coerceAtLeast(0f)
        if (rem > 0.005f) {
            Spacer(modifier = Modifier.weight(rem))
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            color = p.textPrimary
        )
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelMedium,
                color = p.terracotta,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun CategoryGlyph(
    iconKey: String,
    colorHex: String? = null,
    sizeDp: Int = 34,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val accent = if (colorHex != null) parseHexColor(colorHex, p.terracotta) else p.iconBoxFg
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (p.isDark) accent.copy(alpha = 0.18f) else p.iconBoxBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIconVector(iconKey),
            contentDescription = null,
            tint = if (p.isDark) accent else p.iconBoxFg,
            modifier = Modifier.size((sizeDp * 0.56f).dp)
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun ProjectProgressCard(
    summary: ProjectSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val proj = summary.project
    val isSettled = proj.isSettled()

    SurfaceCard(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = Modifier.weight(1f),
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = proj.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = p.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isSettled) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "已结清",
                                tint = p.paidGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = summary.category?.name ?: "未分类",
                            bg = p.chipBg,
                            fg = p.chipFg
                        )
                        if (summary.addonNetFen > 0L) {
                            StatusPill(
                                text = "增项+${MoneyFormat.formatYuan(summary.addonNetFen, showSymbol = false)}",
                                bg = p.dueOrangeSoft,
                                fg = p.dueOrange
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isSettled) "已结清" else if (summary.remainingDueFen > 0L) "待付尾款" else "累计实付",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted
                )
                Text(
                    text = when {
                        isSettled -> MoneyFormat.formatYuan(summary.totalPaidNetFen)
                        summary.remainingDueFen > 0L -> MoneyFormat.formatYuan(summary.remainingDueFen)
                        else -> MoneyFormat.formatYuan(summary.totalPaidNetFen)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = when {
                        isSettled -> p.paidGreen
                        summary.remainingDueFen > 0L -> p.dueOrange
                        else -> p.textPrimary
                    }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(p.trackMuted)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(summary.progressFraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (isSettled) p.paidGreen else p.paidGreen)
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val leftMeta = buildString {
                append("已付 ${MoneyFormat.formatYuan(summary.totalPaidNetFen)}")
                if (proj.contractTotalFen != null) {
                    append(" / 合同 ${MoneyFormat.formatYuan(proj.contractTotalFen)}")
                } else {
                    append(" · ${summary.payments.size} 笔")
                }
            }
            Text(
                text = leftMeta,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = p.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // Compact stage pills (up to 3)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val paidLabels = summary.payments
                    .filter { it.paymentTypeEnum() != PaymentType.REFUND }
                    .reversed()
                    .take(2)
                paidLabels.forEach { pay ->
                    val shortName = pay.stageLabel.ifBlank { "已付" }.take(4)
                    StatusPill(text = "$shortName✓", bg = p.paidGreenSoft, fg = p.paidGreen)
                }
                val firstPending = summary.plans.firstOrNull { it.status == PlanStatus.PENDING.name }
                if (firstPending != null && !isSettled) {
                    StatusPill(
                        text = "${firstPending.title.take(4)}待付",
                        bg = p.dueOrangeSoft,
                        fg = p.dueOrange
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    epochMillis: Long?,
    onDateSelected: (Long) -> Unit,
    onClear: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    var showPicker by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { showPicker = true },
        shape = RoundedCornerShape(12.dp),
        color = p.chipBg,
        border = BorderStroke(1.dp, p.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = null,
                tint = p.terracotta,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                Text(
                    text = epochMillis?.let { DateFormatters.formatDate(it) } ?: "未指定日期",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = p.textPrimary
                )
            }
            if (epochMillis != null && onClear != null) {
                Text(
                    text = "清除",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onClear)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = DateFormatters.localMillisToUtcPickerMillis(
                epochMillis ?: System.currentTimeMillis()
            )
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utcMillis ->
                        onDateSelected(DateFormatters.utcPickerMillisToLocalMillis(utcMillis))
                    }
                    showPicker = false
                }) {
                    Text("确定", color = p.terracotta, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("取消", color = p.textSecondary)
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
