package com.zhuzhang.app.ui.bento

import androidx.compose.ui.graphics.Color
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.PlanStatus
import com.zhuzhang.app.domain.AccountingEngine
import com.zhuzhang.app.domain.BudgetOverview
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.ProjectSummary
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * V2 界面的纯计算逻辑：不触碰数据库、不写任何账目，全部可在 JVM 单测中验证。
 */
object BentoFormat {

    /** 紧凑金额：≥ 1 万显示「11.8万」，否则显示千分位整数（1260 -> "1,260"）。 */
    fun wan(fen: Long): String {
        val sign = if (fen < 0) "-" else ""
        val absFen = abs(fen)
        val yuan = BigDecimal(absFen).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        if (yuan < BigDecimal(10000)) {
            return sign + MoneyFormat.formatYuan(absFen, showSymbol = false)
        }
        val wanValue = yuan.divide(BigDecimal(10000), 1, RoundingMode.HALF_UP)
        val text = wanValue.stripTrailingZeros().toPlainString()
        return "$sign${text}万"
    }

    fun percent(fraction: Float): String {
        val pct = (fraction * 100f).toBigDecimal().setScale(1, RoundingMode.HALF_UP)
        return pct.stripTrailingZeros().toPlainString() + "%"
    }

    fun signedYuan(fen: Long): String {
        return if (fen < 0) "-${MoneyFormat.formatYuan(-fen)}" else MoneyFormat.formatYuan(fen)
    }
}

/** 风险横幅 / 预警条的文案与级别。 */
enum class AlertLevel { DANGER, WARN }

data class HomeAlert(
    val level: AlertLevel,
    val title: String,
    val subtitle: String
)

/** 预算水舱的模拟结果。纯计算，不落库。 */
data class BudgetSimulation(
    val totalFen: Long,
    val paidFen: Long,
    val dueFen: Long,
    val wishlistPlannedFen: Long,
    val reservePercent: Int,
    val stressPercent: Int,
    val wishlistReservedFen: Long,
    val remainingFen: Long
) {
    val isOverBudget: Boolean get() = remainingFen < 0L

    fun fractionOfTotal(amountFen: Long): Float {
        if (totalFen <= 0L) return 0f
        return (amountFen.toFloat() / totalFen.toFloat()).coerceIn(0f, 1f)
    }
}

/** 分类气泡的输入与排布结果。 */
data class BubbleInput(
    val id: Long,
    val label: String,
    val valueFen: Long,
    val color: Color,
    val detail: String
)

data class PlacedBubble(
    val id: Long,
    val label: String,
    val valueFen: Long,
    val color: Color,
    val detail: String,
    val cx: Float,
    val cy: Float,
    val radius: Float
)

enum class MilestoneState { DONE, NEXT, FUTURE, SKIPPED }

data class MilestoneNode(
    val plan: PaymentPlanEntity?,
    val label: String,
    val note: String,
    val state: MilestoneState
)

data class MonthRibbon(
    val labels: List<String>,
    val currentIndex: Int,
    val currentNetFen: Long,
    val upcomingLabel: String
)

data class HeatRow(
    val yearMonth: YearMonth,
    val buckets: List<Long>,
    val totalFen: Long
)

object BentoLogic {

    /**
     * 分类强调色：默认大类按 iconKey 映射到 V2 语义色（仅展示层，不改数据库里的 colorHex）；
     * 用户自建大类沿用其保存的颜色。
     */
    fun categoryAccent(iconKey: String, colorHex: String, isDark: Boolean): Color {
        val hex = when (iconKey) {
            "construction" -> if (isDark) "#4DA3FF" else "#007AFF"
            "layers" -> if (isDark) "#64D2FF" else "#30B0C7"
            "window" -> if (isDark) "#FF9F0A" else "#FF9500"
            "door_sliding" -> if (isDark) "#7D7AFF" else "#5856D6"
            "bathtub" -> if (isDark) "#30D158" else "#34C759"
            "kitchen" -> if (isDark) "#5AC8FA" else "#32ADE6"
            "chair" -> if (isDark) "#BF5AF2" else "#AF52DE"
            "architecture" -> if (isDark) "#FF6482" else "#FF2D55"
            "more" -> if (isDark) "#98989F" else "#8E8E93"
            else -> return com.zhuzhang.app.ui.theme.parseHexColor(colorHex)
        }
        return com.zhuzhang.app.ui.theme.parseHexColor(hex)
    }

    /** 气泡高光色：与白色混合，用于径向渐变的亮部。 */
    fun lighten(color: Color, amount: Float): Color {
        val a = amount.coerceIn(0f, 1f)
        return Color(
            red = color.red + (1f - color.red) * a,
            green = color.green + (1f - color.green) * a,
            blue = color.blue + (1f - color.blue) * a,
            alpha = color.alpha
        )
    }

    fun darken(color: Color, amount: Float): Color {
        val a = amount.coerceIn(0f, 1f)
        return Color(
            red = color.red * (1f - a),
            green = color.green * (1f - a),
            blue = color.blue * (1f - a),
            alpha = color.alpha
        )
    }

    /**
     * 首页风险横幅。只使用真实账目派生：
     * 1) 预计超支；2) 有已过期未付节点；3) 机动余额不足总预算的 10%。
     */
    fun computeHomeAlert(
        overview: BudgetOverview,
        overduePlanCount: Int,
        overduePlanFen: Long,
        thinRemainingRatio: Float = 0.10f
    ): HomeAlert? {
        if (overview.isOverBudget) {
            return HomeAlert(
                level = AlertLevel.DANGER,
                title = "预计超支 ${MoneyFormat.formatYuan(-overview.effectiveRemainingFen)}",
                subtitle = if (overview.includeWishlistInRemaining) {
                    "已实付 + 待付 + 待购 已超过总预算"
                } else {
                    "已实付 + 待付 已超过总预算"
                }
            )
        }
        if (overduePlanCount > 0) {
            return HomeAlert(
                level = AlertLevel.WARN,
                title = "${overduePlanCount} 笔待付节点已过期",
                subtitle = "合计 ${MoneyFormat.formatYuan(overduePlanFen)}，核对后确认已付或改期"
            )
        }
        if (overview.totalBudgetFen > 0L) {
            val ratio = overview.effectiveRemainingFen.toFloat() / overview.totalBudgetFen.toFloat()
            if (ratio < thinRemainingRatio) {
                return HomeAlert(
                    level = AlertLevel.WARN,
                    title = "机动余额仅剩 ${MoneyFormat.formatYuan(overview.effectiveRemainingFen)}",
                    subtitle = "占总预算 ${BentoFormat.percent(ratio)}，留意后续待付与待购"
                )
            }
        }
        return null
    }

    fun overduePlans(upcomingPlans: List<com.zhuzhang.app.domain.UpcomingPlanItem>, nowMillis: Long): List<com.zhuzhang.app.domain.UpcomingPlanItem> {
        val today = DateFormatters.millisToLocalDate(nowMillis)
        return upcomingPlans.filter { item ->
            val due = item.plan.dueDate ?: return@filter false
            DateFormatters.millisToLocalDate(due).isBefore(today)
        }
    }

    /**
     * 预算模拟：预扣比例 [reservePercent] 作用于待购预估，涨价压测 [stressPercent] 再上浮。
     * 结果只用于展示，绝不写回账本。
     */
    fun simulateBudget(
        overview: BudgetOverview,
        reservePercent: Int,
        stressPercent: Int = 0
    ): BudgetSimulation {
        val reserve = reservePercent.coerceIn(0, 100)
        val stress = stressPercent.coerceIn(0, 500)
        val reserved = BigDecimal(overview.wishlistPlannedFen)
            .multiply(BigDecimal(reserve))
            .divide(BigDecimal(100), 0, RoundingMode.HALF_UP)
            .multiply(BigDecimal(100 + stress))
            .divide(BigDecimal(100), 0, RoundingMode.HALF_UP)
            .toLong()
        val remaining = overview.totalBudgetFen - overview.paidTotalFen - overview.committedDueFen - reserved
        return BudgetSimulation(
            totalFen = overview.totalBudgetFen,
            paidFen = overview.paidTotalFen,
            dueFen = overview.committedDueFen,
            wishlistPlannedFen = overview.wishlistPlannedFen,
            reservePercent = reserve,
            stressPercent = stress,
            wishlistReservedFen = reserved,
            remainingFen = remaining
        )
    }

    /**
     * 统计页「实付星图」的气泡排布：面积与金额成正比，按金额从大到小放置，
     * 第一个（最大）靠左居中，其余在画布内找离中心最近且不重叠的位置。
     */
    fun packBubbles(
        items: List<BubbleInput>,
        width: Float,
        height: Float,
        minRadius: Float = 14f,
        maxRadius: Float = 70f,
        gap: Float = 6f
    ): List<PlacedBubble> {
        if (items.isEmpty() || width <= 0f || height <= 0f) return emptyList()
        val sorted = items.filter { it.valueFen > 0L }.sortedByDescending { it.valueFen }
        if (sorted.isEmpty()) return emptyList()

        val maxValue = sorted.first().valueFen.toFloat()
        val fitMax = min(maxRadius, min(width, height) / 2f - gap)
        val placed = mutableListOf<PlacedBubble>()
        val step = max(3f, min(width, height) / 60f)

        sorted.forEachIndexed { index, item ->
            var radius = (fitMax * sqrt(item.valueFen.toFloat() / maxValue)).coerceAtLeast(minRadius)
            val preferX = if (index == 0) radius + gap else width / 2f
            val preferY = height / 2f
            var chosen: Pair<Float, Float>? = null

            var shrinkTries = 0
            while (chosen == null && shrinkTries < 12) {
                chosen = findSpot(placed, radius, width, height, gap, preferX, preferY, step)
                if (chosen == null) {
                    radius = max(8f, radius * 0.88f)
                    shrinkTries++
                }
            }
            val spot = chosen ?: (preferX.coerceIn(radius, (width - radius).coerceAtLeast(radius)) to preferY)
            placed += PlacedBubble(
                id = item.id,
                label = item.label,
                valueFen = item.valueFen,
                color = item.color,
                detail = item.detail,
                cx = spot.first,
                cy = spot.second,
                radius = radius
            )
        }
        return placed
    }

    private fun findSpot(
        placed: List<PlacedBubble>,
        radius: Float,
        width: Float,
        height: Float,
        gap: Float,
        preferX: Float,
        preferY: Float,
        step: Float
    ): Pair<Float, Float>? {
        val minX = radius + gap
        val maxX = width - radius - gap
        val minY = radius + gap
        val maxY = height - radius - gap
        if (maxX < minX || maxY < minY) return null

        val candidates = mutableListOf<Pair<Float, Float>>()
        var y = minY
        while (y <= maxY + 0.01f) {
            var x = minX
            while (x <= maxX + 0.01f) {
                candidates += x to y
                x += step
            }
            y += step
        }
        if (candidates.isEmpty()) return null
        candidates.sortBy { (cx, cy) -> (cx - preferX) * (cx - preferX) + (cy - preferY) * (cy - preferY) }

        for ((cx, cy) in candidates) {
            val overlaps = placed.any { other ->
                val dx = other.cx - cx
                val dy = other.cy - cy
                val minDist = other.radius + radius + gap
                dx * dx + dy * dy < minDist * minDist
            }
            if (!overlaps) return cx to cy
        }
        return null
    }

    /** 流水页顶部时间轴：近两个月 + 当前月 + 下月待付。 */
    fun monthRibbon(
        payments: List<PaymentEntity>,
        nowMillis: Long,
        pendingDueFen: Long
    ): MonthRibbon {
        val current = DateFormatters.toYearMonth(nowMillis)
        val months = listOf(current.minusMonths(2), current.minusMonths(1), current, current.plusMonths(1))
        val netByMonth = payments.groupBy { DateFormatters.toYearMonth(it.paidAt) }
            .mapValues { (_, list) -> list.sumOf { AccountingEngine.signedPaymentFen(it) } }
        val labels = months.mapIndexed { idx, ym ->
            when {
                idx == 2 -> "${ym.monthValue}月当前"
                idx == 3 && pendingDueFen > 0L -> "${ym.monthValue}月待付 ${BentoFormat.wan(pendingDueFen)}"
                idx == 3 -> "${ym.monthValue}月"
                else -> "${ym.monthValue}月"
            }
        }
        return MonthRibbon(
            labels = labels,
            currentIndex = 2,
            currentNetFen = netByMonth[current] ?: 0L,
            upcomingLabel = labels.last()
        )
    }

    /** 月度热河：每月按 5 天分 6 段（最后一段含月末）。 */
    fun heatRows(
        payments: List<PaymentEntity>,
        nowMillis: Long,
        monthsBack: Int = 2
    ): List<HeatRow> {
        val current = DateFormatters.toYearMonth(nowMillis)
        val months = (0..monthsBack).map { current.minusMonths((monthsBack - it).toLong()) }
        return months.map { ym ->
            val buckets = LongArray(6)
            payments.filter { DateFormatters.toYearMonth(it.paidAt) == ym }.forEach { pay ->
                val day = DateFormatters.millisToLocalDate(pay.paidAt).dayOfMonth
                val idx = ((day - 1) / 5).coerceIn(0, 5)
                buckets[idx] += AccountingEngine.signedPaymentFen(pay)
            }
            HeatRow(
                yearMonth = ym,
                buckets = buckets.map { it.coerceAtLeast(0L) },
                totalFen = buckets.sum()
            )
        }
    }

    /** 里程碑节点：已付计划在前，待付按日期排序，第一笔待付为「下一笔」。 */
    fun buildMilestones(summary: ProjectSummary): List<MilestoneNode> {
        val plans = summary.plans
        if (plans.isEmpty()) {
            val paidNodes = summary.payments
                .filter { it.paymentTypeEnum() != PaymentType.REFUND }
                .sortedWith(compareBy<PaymentEntity> { it.paidAt }.thenBy { it.id })
                .takeLast(3)
                .map { pay ->
                    MilestoneNode(
                        plan = null,
                        label = "${shortLabel(pay.stageLabel.ifBlank { "已付" })} ✓",
                        note = "${pay.stageLabel.ifBlank { "已付" }} ${MoneyFormat.formatYuan(pay.amountFen)} · 已付",
                        state = MilestoneState.DONE
                    )
                }
            val dueNode = if (!summary.project.isSettled() && summary.remainingDueFen > 0L) {
                listOf(
                    MilestoneNode(
                        plan = null,
                        label = "尾款 ${BentoFormat.wan(summary.remainingDueFen)}",
                        note = "合同待付 ${MoneyFormat.formatYuan(summary.remainingDueFen)}（未排节点）",
                        state = MilestoneState.NEXT
                    )
                )
            } else {
                emptyList()
            }
            return paidNodes + dueNode
        }

        val paid = plans.filter { it.status == PlanStatus.PAID.name }
            .sortedWith(compareBy<PaymentPlanEntity> { it.dueDate ?: Long.MAX_VALUE }.thenBy { it.sortOrder }.thenBy { it.id })
        val pending = plans.filter { it.status == PlanStatus.PENDING.name }
            .sortedWith(compareBy<PaymentPlanEntity> { it.dueDate ?: Long.MAX_VALUE }.thenBy { it.sortOrder }.thenBy { it.id })
        val skipped = plans.filter { it.status == PlanStatus.SKIPPED.name }
            .sortedWith(compareBy<PaymentPlanEntity> { it.dueDate ?: Long.MAX_VALUE }.thenBy { it.sortOrder }.thenBy { it.id })

        val nodes = mutableListOf<MilestoneNode>()
        paid.forEach { plan ->
            nodes += MilestoneNode(
                plan = plan,
                label = "${shortLabel(plan.title)} ✓",
                note = "${plan.title} ${MoneyFormat.formatYuan(plan.amountFen)} · 已付",
                state = MilestoneState.DONE
            )
        }
        pending.forEachIndexed { idx, plan ->
            val datePart = plan.dueDate?.let { " · 预计 ${DateFormatters.formatMonthDay(it)}" }.orEmpty()
            nodes += MilestoneNode(
                plan = plan,
                label = "${shortLabel(plan.title)} ${BentoFormat.wan(plan.amountFen)}",
                note = if (idx == 0) {
                    "下一笔：${plan.title} ${MoneyFormat.formatYuan(plan.amountFen)}$datePart"
                } else {
                    "${plan.title} ${MoneyFormat.formatYuan(plan.amountFen)}$datePart"
                },
                state = if (idx == 0) MilestoneState.NEXT else MilestoneState.FUTURE
            )
        }
        skipped.forEach { plan ->
            nodes += MilestoneNode(
                plan = plan,
                label = shortLabel(plan.title),
                note = "${plan.title} ${MoneyFormat.formatYuan(plan.amountFen)} · 已跳过",
                state = MilestoneState.SKIPPED
            )
        }
        return nodes
    }

    fun shortLabel(title: String): String {
        val cleaned = title.trim()
        return if (cleaned.length <= 3) cleaned else cleaned.take(3)
    }

    /** 流水卡片元信息：日期 + 类型。 */
    fun ledgerMeta(pay: PaymentEntity): String {
        val date = DateFormatters.formatMonthDay(pay.paidAt)
        val typeLabel = when (pay.paymentTypeEnum()) {
            PaymentType.CONTRACT -> "分期"
            PaymentType.ADDON -> "增项"
            PaymentType.LOOSE -> "零星"
            PaymentType.REFUND -> "退款"
        }
        return if (pay.isPendingDeposit()) date else "$date · $typeLabel"
    }
}
