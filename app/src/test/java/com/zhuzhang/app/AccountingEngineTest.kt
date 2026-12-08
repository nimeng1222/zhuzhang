package com.zhuzhang.app

import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.PlanStatus
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.ProjectStatus
import com.zhuzhang.app.data.local.VendorEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import com.zhuzhang.app.domain.AccountingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingEngineTest {

    private val catHard = CategoryEntity(id = 1, name = "硬装施工")
    private val catWindow = CategoryEntity(id = 2, name = "门窗定制")
    private val catAppliance = CategoryEntity(id = 3, name = "家电设备")

    @Test
    fun addonDoesNotReduceOriginalContractRemainingBalance() {
        // 装修公司合同 12万，已付首期 4万 + 水电增项 5000
        // 预期：实际已付 4.5万，原合同待付仍为 8万（而非 7.5万！）
        val project = ProjectEntity(
            id = 10,
            name = "装修公司",
            categoryId = 1,
            contractTotalFen = 12_000_000L
        )
        val payments = listOf(
            PaymentEntity(
                id = 1, projectId = 10, categoryId = 1,
                type = PaymentType.CONTRACT.name, stageLabel = "首期款",
                amountFen = 4_000_000L, affectsContract = true
            ),
            PaymentEntity(
                id = 2, projectId = 10, categoryId = 1,
                type = PaymentType.ADDON.name, stageLabel = "水电增项",
                amountFen = 500_000L, affectsContract = false
            )
        )

        val summary = AccountingEngine.computeProjectSummary(
            project = project,
            category = catHard,
            tags = emptyList(),
            payments = payments,
            plans = emptyList(),
            attachments = emptyList()
        )

        assertEquals(4_000_000L, summary.contractPaidNetFen)
        assertEquals(500_000L, summary.addonNetFen)
        assertEquals(4_500_000L, summary.totalPaidNetFen)
        assertEquals(8_000_000L, summary.remainingDueFen)
        assertEquals(12_500_000L, summary.totalExpectedFen)
    }

    @Test
    fun settledProjectHasZeroRemainingEvenIfPaidLessThanContract() {
        // 合同 22,000，实付 22,000，退多余瓷砖 1,200，手动标记已结清 -> 待付必须为 0
        val project = ProjectEntity(
            id = 20,
            name = "全屋瓷砖",
            categoryId = 1,
            status = ProjectStatus.SETTLED.name,
            contractTotalFen = 2_200_000L
        )
        val payments = listOf(
            PaymentEntity(id = 1, projectId = 20, categoryId = 1, type = PaymentType.CONTRACT.name, amountFen = 2_200_000L),
            PaymentEntity(id = 2, projectId = 20, categoryId = 1, type = PaymentType.REFUND.name, amountFen = 120_000L, affectsContract = true)
        )

        val summary = AccountingEngine.computeProjectSummary(
            project, catHard, emptyList(), payments, emptyList(), emptyList()
        )

        assertEquals(2_080_000L, summary.totalPaidNetFen)
        assertEquals(0L, summary.remainingDueFen)
        assertEquals(1f, summary.progressFraction, 0.001f)
    }

    @Test
    fun projectWithoutContractTotalUsesPendingPlansForRemainingDue() {
        val project = ProjectEntity(
            id = 30,
            name = "窗户",
            categoryId = 2,
            contractTotalFen = null
        )
        val payments = listOf(
            PaymentEntity(id = 1, projectId = 30, categoryId = 2, type = PaymentType.CONTRACT.name, amountFen = 500_000L)
        )
        val plans = listOf(
            PaymentPlanEntity(id = 1, projectId = 30, title = "中期款", amountFen = 1_000_000L, status = PlanStatus.PENDING.name),
            PaymentPlanEntity(id = 2, projectId = 30, title = "尾款", amountFen = 1_500_000L, status = PlanStatus.PENDING.name),
            PaymentPlanEntity(id = 3, projectId = 30, title = "定金", amountFen = 500_000L, status = PlanStatus.PAID.name)
        )

        val summary = AccountingEngine.computeProjectSummary(
            project, catWindow, emptyList(), payments, plans, emptyList()
        )

        assertEquals(500_000L, summary.totalPaidNetFen)
        assertEquals(2_500_000L, summary.remainingDueFen)
        assertEquals(2, summary.pendingPlansCount)
        assertEquals(500_000f / 3_000_000f, summary.progressFraction, 0.001f)
    }

    @Test
    fun fourTierBudgetOverviewCalculatesRemainingAndOverrunAccurately() {
        val config = BudgetConfigEntity(
            totalBudgetFen = 30_000_000L, // 30万
            includeWishlistInRemaining = true
        )
        val proj = ProjectEntity(id = 1, name = "窗户", categoryId = 2, contractTotalFen = 3_000_000L)
        val p1 = PaymentEntity(id = 1, projectId = 1, categoryId = 2, type = PaymentType.CONTRACT.name, amountFen = 1_500_000L)
        val p2 = PaymentEntity(id = 2, projectId = null, categoryId = 1, type = PaymentType.LOOSE.name, amountFen = 200_000L)
        val p3 = PaymentEntity(id = 3, projectId = null, categoryId = 1, type = PaymentType.REFUND.name, amountFen = 50_000L)
        val allPayments = listOf(p1, p2, p3)

        val summary = AccountingEngine.computeProjectSummary(proj, catWindow, emptyList(), listOf(p1), emptyList(), emptyList())
        val wishlist = listOf(
            WishlistItemEntity(id = 1, name = "冰箱", categoryId = 3, estimatedAmountFen = 650_000L, status = WishlistStatus.PLANNED.name),
            WishlistItemEntity(id = 2, name = "已买电视", categoryId = 3, estimatedAmountFen = 500_000L, status = WishlistStatus.CONVERTED.name)
        )

        val overview = AccountingEngine.computeBudgetOverview(config, listOf(summary), allPayments, wishlist)

        // Paid = 15,000 + 2,000 - 500 = 16,500 yuan = 1,650,000 fen
        assertEquals(1_650_000L, overview.paidTotalFen)
        // Due = 15,000 yuan = 1,500,000 fen
        assertEquals(1_500_000L, overview.committedDueFen)
        // Wishlist planned (converted excluded!) = 6,500 yuan = 650,000 fen
        assertEquals(650_000L, overview.wishlistPlannedFen)
        assertEquals(26_200_000L, overview.remainingWithWishlistFen)
        assertEquals(26_850_000L, overview.remainingWithoutWishlistFen)
        assertFalse(overview.isOverBudget)

        // Over budget check
        val tightConfig = config.copy(totalBudgetFen = 3_000_000L)
        val tightOverview = AccountingEngine.computeBudgetOverview(tightConfig, listOf(summary), allPayments, wishlist)
        assertTrue(tightOverview.isOverBudget)
        assertEquals(-800_000L, tightOverview.effectiveRemainingFen)
    }

    @Test
    fun statsSnapshotGroupsByCategoryPayerAndMethod() {
        val p1 = PaymentEntity(id = 1, categoryId = 1, type = PaymentType.LOOSE.name, amountFen = 100_000L, payer = "我", paymentMethod = "微信支付")
        val p2 = PaymentEntity(id = 2, categoryId = 2, type = PaymentType.LOOSE.name, amountFen = 300_000L, payer = "伴侣", paymentMethod = "银行卡")
        val stats = AccountingEngine.computeStats(
            categories = listOf(catHard, catWindow, catAppliance),
            projectSummaries = emptyList(),
            allPayments = listOf(p1, p2),
            wishlistItems = emptyList()
        )
        assertEquals(2, stats.byCategory.size)
        assertEquals("门窗定制", stats.byCategory.first().categoryName)
        assertEquals(0.75f, stats.byCategory.first().shareOfPaid, 0.001f)
        assertEquals("伴侣", stats.byPayer.first().label)
        assertEquals("银行卡", stats.byMethod.first().label)
    }

    @Test
    fun vendorSummariesGroupLoosePaymentsAndProjectPaymentsUnderSameStore() {
        val storeProfile = VendorEntity(
            id = 1,
            name = "红星五金店",
            contact = "陈老板",
            phone = "13700137666",
            address = "2楼B12"
        )
        val proj = ProjectEntity(
            id = 5,
            name = "门锁安装",
            categoryId = 2,
            contractTotalFen = 200_000L,
            vendorName = "红星五金店"
        )
        val pLoose1 = PaymentEntity(id = 1, projectId = null, categoryId = 1, type = PaymentType.LOOSE.name, stageLabel = "角阀", amountFen = 50_000L, vendorName = "红星五金店")
        val pLoose2 = PaymentEntity(id = 2, projectId = null, categoryId = 1, type = PaymentType.LOOSE.name, stageLabel = "地漏", amountFen = 30_000L, vendorName = "红星五金店")
        val pRefund = PaymentEntity(id = 3, projectId = null, categoryId = 1, type = PaymentType.REFUND.name, stageLabel = "退角阀", amountFen = 10_000L, vendorName = "红星五金店")
        // Project payment with blank payment.vendorName should inherit project's vendorName!
        val pProj = PaymentEntity(id = 4, projectId = 5, categoryId = 2, type = PaymentType.CONTRACT.name, stageLabel = "定金", amountFen = 80_000L, vendorName = "")

        val projSummary = AccountingEngine.computeProjectSummary(proj, catWindow, emptyList(), listOf(pProj), emptyList(), emptyList())
        val vendors = AccountingEngine.computeVendorSummaries(
            vendors = listOf(storeProfile),
            projectSummaries = listOf(projSummary),
            allPayments = listOf(pLoose1, pLoose2, pRefund, pProj)
        )

        assertEquals(1, vendors.size)
        val v = vendors.first()
        assertEquals("红星五金店", v.name)
        assertEquals("陈老板", v.contact)
        assertEquals("2楼B12", v.address)
        assertEquals(4, v.payments.size)
        assertEquals(3, v.loosePaymentsCount)
        assertEquals(1, v.projects.size)
        // Net paid = 500 + 300 - 100 + 800 = 1500 yuan = 150_000 fen
        assertEquals(150_000L, v.totalPaidNetFen)
        // Remaining due on project = 2000 - 800 = 1200 yuan = 120_000 fen
        assertEquals(120_000L, v.remainingDueFen)
    }

    @Test
    fun depositTrackingAndRefundNetAccounting() {
        val pendingDeposit = PaymentEntity(
            id = 1,
            projectId = null,
            categoryId = 1,
            type = PaymentType.LOOSE.name,
            stageLabel = "物业装修押金",
            amountFen = 300_000L,
            isDeposit = true,
            depositRefunded = false
        )
        assertTrue(pendingDeposit.isPendingDeposit())

        val refundedDeposit = pendingDeposit.copy(depositRefunded = true, depositRefundPaymentId = 2)
        val partialRefund = PaymentEntity(
            id = 2,
            projectId = null,
            categoryId = 1,
            type = PaymentType.REFUND.name,
            stageLabel = "退回·物业装修押金",
            amountFen = 280_000L
        )
        assertFalse(refundedDeposit.isPendingDeposit())

        val overview = AccountingEngine.computeBudgetOverview(
            config = BudgetConfigEntity(totalBudgetFen = 10_000_000L),
            projectSummaries = emptyList(),
            allPayments = listOf(refundedDeposit, partialRefund),
            wishlistItems = emptyList()
        )
        // Paid 3000 - refunded 2800 = net 200 yuan (20_000 fen)
        assertEquals(20_000L, overview.paidTotalFen)
    }
}
