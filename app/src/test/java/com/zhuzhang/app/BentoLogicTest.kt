package com.zhuzhang.app

import androidx.compose.ui.graphics.Color
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.PlanStatus
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.domain.BudgetOverview
import com.zhuzhang.app.domain.ProjectSummary
import com.zhuzhang.app.domain.UpcomingPlanItem
import com.zhuzhang.app.ui.bento.AlertLevel
import com.zhuzhang.app.ui.bento.BentoFormat
import com.zhuzhang.app.ui.bento.BentoLogic
import com.zhuzhang.app.ui.bento.BubbleInput
import com.zhuzhang.app.ui.bento.MilestoneState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.sqrt

/**
 * V2 界面纯逻辑单测：格式化、风险横幅、预算模拟（不落库）、气泡排布、时间轴、里程碑。
 */
class BentoLogicTest {

    private val zone: ZoneId = ZoneId.systemDefault()

    private fun millis(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun overview(
        total: Long = 3_000_0000L,
        paid: Long = 1_000_0000L,
        due: Long = 500_0000L,
        wish: Long = 600_0000L,
        include: Boolean = true
    ): BudgetOverview {
        val withWish = total - paid - due - wish
        val withoutWish = total - paid - due
        return BudgetOverview(
            totalBudgetFen = total,
            paidTotalFen = paid,
            committedDueFen = due,
            wishlistPlannedFen = wish,
            includeWishlistInRemaining = include,
            remainingWithWishlistFen = withWish,
            remainingWithoutWishlistFen = withoutWish
        )
    }

    private fun payment(
        id: Long,
        fen: Long,
        type: PaymentType = PaymentType.LOOSE,
        paidAt: Long = millis(LocalDate.of(2026, 12, 15)),
        stage: String = "零星支出"
    ) = PaymentEntity(
        id = id,
        projectId = null,
        categoryId = 1L,
        type = type.name,
        stageLabel = stage,
        amountFen = fen,
        paidAt = paidAt
    )

    private fun plan(
        id: Long,
        title: String,
        fen: Long,
        status: PlanStatus,
        due: LocalDate?,
        order: Int = 0
    ) = PaymentPlanEntity(
        id = id,
        projectId = 1L,
        title = title,
        amountFen = fen,
        dueDate = due?.let { millis(it) },
        status = status.name,
        sortOrder = order
    )

    private fun summary(
        plans: List<PaymentPlanEntity> = emptyList(),
        payments: List<PaymentEntity> = emptyList(),
        remainingDueFen: Long = 0L,
        settled: Boolean = false
    ): ProjectSummary {
        val project = ProjectEntity(
            id = 1L,
            name = "测试项目",
            categoryId = 1L,
            status = if (settled) "SETTLED" else "ACTIVE"
        )
        val paidNet = payments.sumOf { if (it.paymentTypeEnum() == PaymentType.REFUND) -it.amountFen else it.amountFen }
        return ProjectSummary(
            project = project,
            category = CategoryEntity(id = 1L, name = "硬装"),
            tags = emptyList(),
            payments = payments,
            plans = plans,
            attachments = emptyList(),
            contractPaidNetFen = paidNet,
            addonNetFen = 0L,
            totalPaidNetFen = paidNet,
            remainingDueFen = remainingDueFen,
            pendingPlansCount = plans.count { it.status == PlanStatus.PENDING.name },
            pendingPlansTotalFen = plans.filter { it.status == PlanStatus.PENDING.name }.sumOf { it.amountFen },
            progressFraction = 0f
        )
    }

    // ---------- 格式化 ----------

    @Test
    fun wanFormatsCompactAmounts() {
        assertEquals("3.6万", BentoFormat.wan(360_0000L))
        assertEquals("11.8万", BentoFormat.wan(1180_0000L))
        assertEquals("1,260", BentoFormat.wan(12_6000L))
        assertEquals("-3.6万", BentoFormat.wan(-360_0000L))
        assertEquals("0", BentoFormat.wan(0L))
    }

    @Test
    fun percentFormatsOneDecimal() {
        assertEquals("12.5%", BentoFormat.percent(0.125f))
        assertEquals("100%", BentoFormat.percent(1f))
        assertEquals("0%", BentoFormat.percent(0f))
    }

    // ---------- 分类色 ----------

    @Test
    fun categoryAccentUsesIconKeyForDefaultCategories() {
        val light = BentoLogic.categoryAccent("construction", "#C85A32", isDark = false)
        val dark = BentoLogic.categoryAccent("construction", "#C85A32", isDark = true)
        assertEquals(Color(0xFF007AFF), light)
        assertEquals(Color(0xFF4DA3FF), dark)
    }

    @Test
    fun categoryAccentFallsBackToSavedHexForCustomCategories() {
        assertEquals(Color(0xFF12AB34), BentoLogic.categoryAccent("my_custom_icon", "#12AB34", isDark = false))
        // 非法颜色串回退到默认蓝，不抛异常
        assertEquals(Color(0xFF007AFF), BentoLogic.categoryAccent("my_custom_icon", "not-a-color", isDark = true))
    }

    // ---------- 风险横幅 ----------

    @Test
    fun homeAlertReportsOverBudgetFirst() {
        val alert = BentoLogic.computeHomeAlert(
            overview = overview(total = 1_000_0000L),
            overduePlanCount = 2,
            overduePlanFen = 50_0000L
        )
        assertNotNull(alert)
        assertEquals(AlertLevel.DANGER, alert!!.level)
        assertTrue(alert.title.contains("预计超支"))
    }

    @Test
    fun homeAlertReportsOverduePlans() {
        val alert = BentoLogic.computeHomeAlert(overview(), overduePlanCount = 2, overduePlanFen = 36_0000L)
        assertNotNull(alert)
        assertEquals(AlertLevel.WARN, alert!!.level)
        assertTrue(alert.title.contains("2 笔"))
    }

    @Test
    fun homeAlertReportsThinRemaining() {
        // 剩余 90 万 / 300 万 = 30%? 调整为 5%：总额 100 万，已付 90 万，待付 5 万，待购 0
        val thin = overview(total = 100_0000L, paid = 90_0000L, due = 5_0000L, wish = 0L)
        val alert = BentoLogic.computeHomeAlert(thin, overduePlanCount = 0, overduePlanFen = 0L)
        assertNotNull(alert)
        assertEquals(AlertLevel.WARN, alert!!.level)
        assertTrue(alert.title.contains("机动余额"))
    }

    @Test
    fun homeAlertIsNullWhenHealthy() {
        assertNull(BentoLogic.computeHomeAlert(overview(), overduePlanCount = 0, overduePlanFen = 0L))
    }

    @Test
    fun homeAlertIsNullForZeroBudgetWithoutOverrun() {
        val zero = overview(total = 0L, paid = 0L, due = 0L, wish = 0L)
        assertNull(BentoLogic.computeHomeAlert(zero, overduePlanCount = 0, overduePlanFen = 0L))
    }

    @Test
    fun overduePlansOnlyCountsPastDueDates() {
        val today = LocalDate.of(2026, 12, 28)
        val project = ProjectEntity(id = 1L, name = "P", categoryId = 1L)
        val items = listOf(
            UpcomingPlanItem(plan(1, "过期", 10_0000L, PlanStatus.PENDING, today.minusDays(1)), project, null),
            UpcomingPlanItem(plan(2, "今天", 10_0000L, PlanStatus.PENDING, today), project, null),
            UpcomingPlanItem(plan(3, "未排期", 10_0000L, PlanStatus.PENDING, null), project, null)
        )
        val overdue = BentoLogic.overduePlans(items, millis(today))
        assertEquals(1, overdue.size)
        assertEquals("过期", overdue.first().plan.title)
    }

    // ---------- 预算模拟（纯计算，不写账） ----------

    @Test
    fun simulateBudgetRespectsReserveAndStress() {
        val ov = overview()
        val none = BentoLogic.simulateBudget(ov, reservePercent = 0)
        val full = BentoLogic.simulateBudget(ov, reservePercent = 100)
        val half = BentoLogic.simulateBudget(ov, reservePercent = 50)
        val stressed = BentoLogic.simulateBudget(ov, reservePercent = 100, stressPercent = 20)

        assertEquals(0L, none.wishlistReservedFen)
        assertEquals(600_0000L, full.wishlistReservedFen)
        assertEquals(300_0000L, half.wishlistReservedFen)
        assertEquals(720_0000L, stressed.wishlistReservedFen)

        assertEquals(1_500_0000L, none.remainingFen)
        assertEquals(900_0000L, full.remainingFen)
        assertEquals(780_0000L, stressed.remainingFen)
        assertFalse(full.isOverBudget)
        assertTrue(stressed.isOverBudget.not())
    }

    @Test
    fun simulateBudgetClampsOutOfRangeInputs() {
        val ov = overview()
        assertEquals(0L, BentoLogic.simulateBudget(ov, reservePercent = -30).wishlistReservedFen)
        assertEquals(600_0000L, BentoLogic.simulateBudget(ov, reservePercent = 250).wishlistReservedFen)
        // 压测上限 500%
        assertEquals(3600_0000L, BentoLogic.simulateBudget(ov, reservePercent = 100, stressPercent = 900).wishlistReservedFen)
    }

    @Test
    fun simulateBudgetDoesNotMutateOverview() {
        val ov = overview()
        val before = ov.copy()
        BentoLogic.simulateBudget(ov, reservePercent = 70, stressPercent = 30)
        assertEquals(before, ov)
        assertEquals(before.remainingWithWishlistFen, ov.remainingWithWishlistFen)
        assertEquals(before.wishlistPlannedFen, ov.wishlistPlannedFen)
    }

    @Test
    fun simulationFractionIsClamped() {
        val sim = BentoLogic.simulateBudget(overview(), reservePercent = 100)
        assertEquals(1f, sim.fractionOfTotal(sim.totalFen), 0.0001f)
        assertEquals(0f, sim.fractionOfTotal(-1L), 0.0001f)
        assertTrue(sim.fractionOfTotal(sim.paidFen) in 0f..1f)
    }

    // ---------- 气泡排布 ----------

    @Test
    fun packBubblesKeepsBubblesInsideCanvasWithoutOverlap() {
        val items = listOf(
            BubbleInput(1, "硬装", 760_0000L, Color.Blue, ""),
            BubbleInput(2, "门窗", 310_0000L, Color.Green, ""),
            BubbleInput(3, "定制", 180_0000L, Color.Red, ""),
            BubbleInput(4, "家电", 96_0000L, Color.Yellow, ""),
            BubbleInput(5, "软装", 45_0000L, Color.Gray, ""),
            BubbleInput(6, "五金", 12_0000L, Color.Cyan, "")
        )
        val width = 320f
        val height = 220f
        val placed = BentoLogic.packBubbles(items, width, height, minRadius = 14f, maxRadius = 70f, gap = 6f)

        assertEquals(items.size, placed.size)
        // 按金额从大到小
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L), placed.map { it.id })
        // 最大气泡的面积与最大值成正比
        val biggest = placed.first()
        val smallest = placed.last()
        assertTrue(biggest.radius > smallest.radius)
        // 最大气泡取上限半径；最小气泡低于下限，被钳到最小半径
        assertEquals(70f, biggest.radius, 0.01f)
        assertEquals(14f, smallest.radius, 0.01f)
        placed.forEach { b ->
            assertTrue("气泡 ${b.id} 超出画布", b.cx - b.radius >= 0f && b.cx + b.radius <= width)
            assertTrue("气泡 ${b.id} 超出画布", b.cy - b.radius >= 0f && b.cy + b.radius <= height)
        }
        for (i in placed.indices) {
            for (j in i + 1 until placed.size) {
                val a = placed[i]
                val b = placed[j]
                val dist = sqrt((a.cx - b.cx) * (a.cx - b.cx) + (a.cy - b.cy) * (a.cy - b.cy))
                assertTrue("气泡 ${a.id} 与 ${b.id} 重叠", dist >= a.radius + b.radius - 0.01f)
            }
        }
    }

    @Test
    fun packBubblesHandlesEmptyAndDegenerateInput() {
        assertTrue(BentoLogic.packBubbles(emptyList(), 300f, 200f).isEmpty())
        assertTrue(BentoLogic.packBubbles(listOf(BubbleInput(1, "a", 100L, Color.Blue, "")), 0f, 200f).isEmpty())
        // 金额为 0 的分类不参与排布
        assertTrue(BentoLogic.packBubbles(listOf(BubbleInput(1, "a", 0L, Color.Blue, "")), 300f, 200f).isEmpty())
    }

    // ---------- 时间轴 / 热河 ----------

    @Test
    fun monthRibbonShowsFourMonthsAndNetsRefunds() {
        val now = millis(LocalDate.of(2026, 12, 28))
        val payments = listOf(
            payment(1, 30_0000L, paidAt = millis(LocalDate.of(2026, 12, 5))),
            payment(2, 5_0000L, PaymentType.REFUND, paidAt = millis(LocalDate.of(2026, 12, 9))),
            payment(3, 99_0000L, paidAt = millis(LocalDate.of(2026, 11, 20)))
        )
        val ribbon = BentoLogic.monthRibbon(payments, now, pendingDueFen = 12_0000L)
        assertEquals(4, ribbon.labels.size)
        assertEquals(2, ribbon.currentIndex)
        assertEquals(25_0000L, ribbon.currentNetFen)
        assertTrue(ribbon.labels[2].contains("12月"))
        assertTrue(ribbon.upcomingLabel.contains("待付"))
    }

    @Test
    fun heatRowsBucketByFiveDaySegments() {
        val now = millis(LocalDate.of(2026, 12, 28))
        val payments = listOf(
            payment(1, 10_0000L, paidAt = millis(LocalDate.of(2026, 12, 1))),
            payment(2, 20_0000L, paidAt = millis(LocalDate.of(2026, 12, 6))),
            payment(3, 30_0000L, paidAt = millis(LocalDate.of(2026, 12, 31)))
        )
        val rows = BentoLogic.heatRows(payments, now, monthsBack = 2)
        assertEquals(3, rows.size)
        val current = rows.last()
        assertEquals(6, current.buckets.size)
        assertEquals(10_0000L, current.buckets[0])
        assertEquals(20_0000L, current.buckets[1])
        assertEquals(30_0000L, current.buckets[5])
        assertEquals(60_0000L, current.totalFen)
        assertEquals(0L, rows.first().totalFen)
    }

    // ---------- 里程碑 ----------

    @Test
    fun buildMilestonesOrdersPaidThenPending() {
        val plans = listOf(
            plan(1, "中期款", 50_0000L, PlanStatus.PENDING, LocalDate.of(2027, 2, 1)),
            plan(2, "定金", 20_0000L, PlanStatus.PAID, LocalDate.of(2026, 10, 1)),
            plan(3, "尾款", 30_0000L, PlanStatus.PENDING, LocalDate.of(2027, 5, 1)),
            plan(4, "设计费", 5_0000L, PlanStatus.SKIPPED, null)
        )
        val nodes = BentoLogic.buildMilestones(summary(plans = plans))
        assertEquals(listOf(MilestoneState.DONE, MilestoneState.NEXT, MilestoneState.FUTURE, MilestoneState.SKIPPED), nodes.map { it.state })
        assertEquals("定金", nodes[0].plan?.title)
        assertEquals("中期款", nodes[1].plan?.title)
        assertTrue(nodes[1].note.startsWith("下一笔"))
        assertNull(nodes[0].plan?.let { null })
    }

    @Test
    fun buildMilestonesWithoutPlansDerivesFromPayments() {
        val payments = listOf(
            payment(1, 10_0000L, PaymentType.CONTRACT, millis(LocalDate.of(2026, 10, 1)), "定金"),
            payment(2, 30_0000L, PaymentType.CONTRACT, millis(LocalDate.of(2026, 11, 1)), "首期款"),
            payment(3, 2_0000L, PaymentType.REFUND, millis(LocalDate.of(2026, 11, 5)), "退款")
        )
        val nodes = BentoLogic.buildMilestones(summary(payments = payments, remainingDueFen = 40_0000L))
        assertEquals(3, nodes.size)
        assertEquals(MilestoneState.DONE, nodes[0].state)
        assertEquals(MilestoneState.DONE, nodes[1].state)
        assertEquals(MilestoneState.NEXT, nodes[2].state)
        assertNull(nodes[2].plan)
        assertTrue(nodes[2].label.contains("尾款"))
    }

    @Test
    fun buildMilestonesWithoutPlansOrDueHasOnlyPaidNodes() {
        val payments = listOf(payment(1, 10_0000L, PaymentType.CONTRACT, stage = "全款"))
        val nodes = BentoLogic.buildMilestones(summary(payments = payments, remainingDueFen = 0L))
        assertEquals(1, nodes.size)
        assertEquals(MilestoneState.DONE, nodes.first().state)
    }

    @Test
    fun shortLabelTrimsToThreeChars() {
        assertEquals("定金", BentoLogic.shortLabel(" 定金 "))
        assertEquals("水电增", BentoLogic.shortLabel("水电增项款"))
    }

    @Test
    fun ledgerMetaShowsDateAndType() {
        val pay = payment(1, 10_0000L, PaymentType.ADDON)
        val meta = BentoLogic.ledgerMeta(pay)
        assertTrue(meta.contains("·"))
        assertTrue(meta.contains("增项"))
        val deposit = pay.copy(isDeposit = true)
        assertFalse(BentoLogic.ledgerMeta(deposit).contains("·"))
    }
}
