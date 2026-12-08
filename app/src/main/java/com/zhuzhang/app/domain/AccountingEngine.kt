package com.zhuzhang.app.domain

import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.PlanStatus
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.TagEntity
import com.zhuzhang.app.data.local.VendorEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import java.time.YearMonth

data class ProjectSummary(
    val project: ProjectEntity,
    val category: CategoryEntity?,
    val tags: List<TagEntity>,
    val payments: List<PaymentEntity>,
    val plans: List<PaymentPlanEntity>,
    val attachments: List<AttachmentEntity>,
    val contractPaidNetFen: Long,
    val addonNetFen: Long,
    val totalPaidNetFen: Long,
    val remainingDueFen: Long,
    val pendingPlansCount: Int,
    val pendingPlansTotalFen: Long,
    val progressFraction: Float
) {
    val totalExpectedFen: Long
        get() = if (project.isSettled()) {
            totalPaidNetFen
        } else {
            totalPaidNetFen + remainingDueFen
        }
}

data class BudgetOverview(
    val totalBudgetFen: Long,
    val paidTotalFen: Long,
    val committedDueFen: Long,
    val wishlistPlannedFen: Long,
    val includeWishlistInRemaining: Boolean,
    val remainingWithWishlistFen: Long,
    val remainingWithoutWishlistFen: Long
) {
    val effectiveRemainingFen: Long
        get() = if (includeWishlistInRemaining) remainingWithWishlistFen else remainingWithoutWishlistFen

    val isOverBudget: Boolean
        get() = effectiveRemainingFen < 0L

    val allocatedTotalFen: Long
        get() = paidTotalFen + committedDueFen + if (includeWishlistInRemaining) wishlistPlannedFen else 0L

    val usagePercent: Float
        get() = if (totalBudgetFen <= 0L) 0f else (allocatedTotalFen.toFloat() / totalBudgetFen.toFloat()) * 100f

    val paidBarFraction: Float
        get() = segmentFraction(paidTotalFen)

    val dueBarFraction: Float
        get() = segmentFraction(committedDueFen)

    val wishlistBarFraction: Float
        get() = if (includeWishlistInRemaining) segmentFraction(wishlistPlannedFen) else 0f

    private fun segmentFraction(amount: Long): Float {
        val denominator = maxOf(totalBudgetFen, allocatedTotalFen, 1L)
        return (amount.coerceAtLeast(0L).toFloat() / denominator.toFloat()).coerceIn(0f, 1f)
    }
}

data class CategoryStat(
    val categoryId: Long,
    val categoryName: String,
    val colorHex: String,
    val iconKey: String,
    val paidFen: Long,
    val dueFen: Long,
    val wishlistFen: Long,
    val shareOfPaid: Float
) {
    val committedFen: Long get() = paidFen + dueFen
}

data class MonthlyStat(
    val yearMonth: YearMonth,
    val paidNetFen: Long,
    val paymentCount: Int
)

data class GroupAmountStat(
    val label: String,
    val paidNetFen: Long,
    val count: Int,
    val share: Float
)

data class UpcomingPlanItem(
    val plan: PaymentPlanEntity,
    val project: ProjectEntity,
    val category: CategoryEntity?
)

data class VendorSummary(
    val name: String,
    val profile: VendorEntity?,
    val contact: String,
    val phone: String,
    val address: String,
    val note: String,
    val payments: List<PaymentEntity>,
    val loosePaymentsCount: Int,
    val projects: List<ProjectSummary>,
    val totalPaidNetFen: Long,
    val remainingDueFen: Long,
    val lastPaidAt: Long?
)

data class StatsSnapshot(
    val byCategory: List<CategoryStat>,
    val byMonth: List<MonthlyStat>,
    val byPayer: List<GroupAmountStat>,
    val byMethod: List<GroupAmountStat>,
    val byVendor: List<GroupAmountStat>,
    val topProjects: List<ProjectSummary>
)

object AccountingEngine {

    /**
     * Signed contribution of a single payment to total paid amount.
     * REFUND reduces paid total; all other payment types increase paid total.
     */
    fun signedPaymentFen(payment: PaymentEntity): Long {
        return when (payment.paymentTypeEnum()) {
            PaymentType.REFUND -> -payment.amountFen
            PaymentType.CONTRACT, PaymentType.ADDON, PaymentType.LOOSE -> payment.amountFen
        }
    }

    fun computeProjectSummary(
        project: ProjectEntity,
        category: CategoryEntity?,
        tags: List<TagEntity>,
        payments: List<PaymentEntity>,
        plans: List<PaymentPlanEntity>,
        attachments: List<AttachmentEntity>
    ): ProjectSummary {
        var contractPaidNet = 0L
        var addonNet = 0L

        for (p in payments) {
            when (p.paymentTypeEnum()) {
                PaymentType.CONTRACT -> contractPaidNet += p.amountFen
                PaymentType.ADDON -> addonNet += p.amountFen
                PaymentType.LOOSE -> {
                    if (p.affectsContract) contractPaidNet += p.amountFen else addonNet += p.amountFen
                }
                PaymentType.REFUND -> {
                    if (p.affectsContract) contractPaidNet -= p.amountFen else addonNet -= p.amountFen
                }
            }
        }

        val totalPaidNet = contractPaidNet + addonNet
        val pendingPlans = plans.filter { it.status == PlanStatus.PENDING.name }
        val pendingPlansTotal = pendingPlans.sumOf { it.amountFen }

        val remainingDue = when {
            project.isSettled() -> 0L
            project.contractTotalFen != null -> (project.contractTotalFen - contractPaidNet).coerceAtLeast(0L)
            else -> pendingPlansTotal
        }

        val progress = when {
            project.isSettled() -> 1f
            project.contractTotalFen != null && project.contractTotalFen > 0L ->
                (contractPaidNet.toFloat() / project.contractTotalFen.toFloat()).coerceIn(0f, 1f)
            totalPaidNet + remainingDue > 0L ->
                (totalPaidNet.toFloat() / (totalPaidNet + remainingDue).toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

        val sortedPayments = payments.sortedWith(compareByDescending<PaymentEntity> { it.paidAt }.thenByDescending { it.id })
        val sortedPlans = plans.sortedWith(
            compareBy<PaymentPlanEntity> {
                when (it.status) {
                    PlanStatus.PENDING.name -> 0
                    PlanStatus.PAID.name -> 1
                    else -> 2
                }
            }.thenBy { it.dueDate ?: Long.MAX_VALUE }.thenBy { it.sortOrder }.thenBy { it.id }
        )

        return ProjectSummary(
            project = project,
            category = category,
            tags = tags,
            payments = sortedPayments,
            plans = sortedPlans,
            attachments = attachments,
            contractPaidNetFen = contractPaidNet,
            addonNetFen = addonNet,
            totalPaidNetFen = totalPaidNet,
            remainingDueFen = remainingDue,
            pendingPlansCount = pendingPlans.size,
            pendingPlansTotalFen = pendingPlansTotal,
            progressFraction = progress
        )
    }

    fun computeBudgetOverview(
        config: BudgetConfigEntity,
        projectSummaries: List<ProjectSummary>,
        allPayments: List<PaymentEntity>,
        wishlistItems: List<WishlistItemEntity>
    ): BudgetOverview {
        val paidTotal = allPayments.sumOf { signedPaymentFen(it) }
        val committedDue = projectSummaries
            .filter { !it.project.isSettled() }
            .sumOf { it.remainingDueFen }
        val wishlistPlanned = wishlistItems
            .filter { it.status == WishlistStatus.PLANNED.name }
            .sumOf { it.estimatedAmountFen }

        val remainingWithoutWishlist = config.totalBudgetFen - paidTotal - committedDue
        val remainingWithWishlist = remainingWithoutWishlist - wishlistPlanned

        return BudgetOverview(
            totalBudgetFen = config.totalBudgetFen,
            paidTotalFen = paidTotal,
            committedDueFen = committedDue,
            wishlistPlannedFen = wishlistPlanned,
            includeWishlistInRemaining = config.includeWishlistInRemaining,
            remainingWithWishlistFen = remainingWithWishlist,
            remainingWithoutWishlistFen = remainingWithoutWishlist
        )
    }

    fun computeUpcomingPlans(
        projectSummaries: List<ProjectSummary>
    ): List<UpcomingPlanItem> {
        return projectSummaries
            .filter { !it.project.isSettled() }
            .flatMap { summary ->
                summary.plans
                    .filter { it.status == PlanStatus.PENDING.name }
                    .map { plan ->
                        UpcomingPlanItem(
                            plan = plan,
                            project = summary.project,
                            category = summary.category
                        )
                    }
            }
            .sortedWith(
                compareBy<UpcomingPlanItem> { it.plan.dueDate ?: Long.MAX_VALUE }
                    .thenBy { it.plan.sortOrder }
                    .thenBy { it.plan.id }
            )
    }

    fun computeVendorSummaries(
        vendors: List<VendorEntity>,
        projectSummaries: List<ProjectSummary>,
        allPayments: List<PaymentEntity>
    ): List<VendorSummary> {
        val profileMap = vendors.associateBy { it.name.trim() }
        val projVendorById = projectSummaries.associate { it.project.id to it.project.vendorName.trim() }

        fun effectiveVendorName(payment: PaymentEntity): String {
            val direct = payment.vendorName.trim()
            if (direct.isNotEmpty()) return direct
            return payment.projectId?.let { projVendorById[it] }.orEmpty()
        }

        val paymentsByVendor = allPayments
            .mapNotNull { p ->
                val vn = effectiveVendorName(p)
                if (vn.isEmpty()) null else vn to p
            }
            .groupBy({ it.first }, { it.second })

        val projectsByVendor = projectSummaries
            .filter { it.project.vendorName.trim().isNotEmpty() }
            .groupBy { it.project.vendorName.trim() }

        val allNames = (profileMap.keys + paymentsByVendor.keys + projectsByVendor.keys)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        return allNames.map { name ->
            val profile = profileMap[name]
            val vProjects = projectsByVendor[name].orEmpty()
            val vPayments = paymentsByVendor[name].orEmpty()
                .sortedWith(compareByDescending<PaymentEntity> { it.paidAt }.thenByDescending { it.id })
            val looseCount = vPayments.count { it.projectId == null }
            val totalPaid = vPayments.sumOf { signedPaymentFen(it) }
            val remainingDue = vProjects.filter { !it.project.isSettled() }.sumOf { it.remainingDueFen }

            val fallbackContact = vProjects.firstNotNullOfOrNull { it.project.vendorContact.trim().takeIf { c -> c.isNotEmpty() } }.orEmpty()
            val fallbackPhone = vProjects.firstNotNullOfOrNull { it.project.vendorPhone.trim().takeIf { ph -> ph.isNotEmpty() } }.orEmpty()

            VendorSummary(
                name = name,
                profile = profile,
                contact = profile?.contact?.ifBlank { fallbackContact } ?: fallbackContact,
                phone = profile?.phone?.ifBlank { fallbackPhone } ?: fallbackPhone,
                address = profile?.address.orEmpty(),
                note = profile?.note.orEmpty(),
                payments = vPayments,
                loosePaymentsCount = looseCount,
                projects = vProjects,
                totalPaidNetFen = totalPaid,
                remainingDueFen = remainingDue,
                lastPaidAt = vPayments.firstOrNull()?.paidAt
            )
        }.sortedWith(
            compareByDescending<VendorSummary> { it.totalPaidNetFen + it.remainingDueFen }
                .thenByDescending { it.payments.size }
                .thenBy { it.name }
        )
    }

    fun computeStats(
        categories: List<CategoryEntity>,
        projectSummaries: List<ProjectSummary>,
        allPayments: List<PaymentEntity>,
        wishlistItems: List<WishlistItemEntity>
    ): StatsSnapshot {
        val catMap = categories.associateBy { it.id }

        val paidByCat = mutableMapOf<Long, Long>()
        for (p in allPayments) {
            paidByCat[p.categoryId] = (paidByCat[p.categoryId] ?: 0L) + signedPaymentFen(p)
        }

        val dueByCat = mutableMapOf<Long, Long>()
        for (ps in projectSummaries) {
            if (!ps.project.isSettled() && ps.remainingDueFen > 0L) {
                dueByCat[ps.project.categoryId] = (dueByCat[ps.project.categoryId] ?: 0L) + ps.remainingDueFen
            }
        }

        val wishByCat = mutableMapOf<Long, Long>()
        for (w in wishlistItems) {
            if (w.status == WishlistStatus.PLANNED.name) {
                wishByCat[w.categoryId] = (wishByCat[w.categoryId] ?: 0L) + w.estimatedAmountFen
            }
        }

        val allCatIds = (paidByCat.keys + dueByCat.keys + wishByCat.keys).distinct()
        val totalPositivePaid = paidByCat.values.filter { it > 0L }.sum().coerceAtLeast(1L)

        val byCategory = allCatIds.map { catId ->
            val cat = catMap[catId]
            val paid = paidByCat[catId] ?: 0L
            val due = dueByCat[catId] ?: 0L
            val wish = wishByCat[catId] ?: 0L
            CategoryStat(
                categoryId = catId,
                categoryName = cat?.name ?: "未分类",
                colorHex = cat?.colorHex ?: "#9DA7B8",
                iconKey = cat?.iconKey ?: "more",
                paidFen = paid,
                dueFen = due,
                wishlistFen = wish,
                shareOfPaid = if (paid > 0L) paid.toFloat() / totalPositivePaid.toFloat() else 0f
            )
        }.sortedByDescending { it.paidFen + it.dueFen }

        val byMonth = allPayments
            .groupBy { DateFormatters.toYearMonth(it.paidAt) }
            .map { (ym, list) ->
                MonthlyStat(
                    yearMonth = ym,
                    paidNetFen = list.sumOf { signedPaymentFen(it) },
                    paymentCount = list.size
                )
            }
            .sortedBy { it.yearMonth }

        val byPayer = computeGroupStats(allPayments) { it.payer.ifBlank { "未填写" } }
        val byMethod = computeGroupStats(allPayments) { it.paymentMethod.ifBlank { "未填写" } }
        val projVendorById = projectSummaries.associate { it.project.id to it.project.vendorName.trim() }
        val byVendor = computeGroupStats(allPayments) { pay ->
            pay.vendorName.trim().ifBlank {
                pay.projectId?.let { projVendorById[it] }.orEmpty().ifBlank { "未填商家" }
            }
        }

        val topProjects = projectSummaries
            .sortedByDescending { it.totalPaidNetFen + it.remainingDueFen }

        return StatsSnapshot(
            byCategory = byCategory,
            byMonth = byMonth,
            byPayer = byPayer,
            byMethod = byMethod,
            byVendor = byVendor,
            topProjects = topProjects
        )
    }

    private fun computeGroupStats(
        payments: List<PaymentEntity>,
        keySelector: (PaymentEntity) -> String
    ): List<GroupAmountStat> {
        val grouped = payments.groupBy(keySelector)
        val totals = grouped.mapValues { (_, list) -> list.sumOf { signedPaymentFen(it) } }
        val positiveSum = totals.values.filter { it > 0L }.sum().coerceAtLeast(1L)
        return grouped.map { (label, list) ->
            val net = totals[label] ?: 0L
            GroupAmountStat(
                label = label,
                paidNetFen = net,
                count = list.size,
                share = if (net > 0L) net.toFloat() / positiveSum.toFloat() else 0f
            )
        }.sortedByDescending { it.paidNetFen }
    }
}
