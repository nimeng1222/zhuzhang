package com.zhuzhang.app.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.zhuzhang.app.data.export.BackupCodec
import com.zhuzhang.app.data.export.BackupSnapshot
import com.zhuzhang.app.data.export.SpreadsheetExporter
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.AttachmentOwnerType
import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.DefaultSeedData
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentTagCrossRef
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.PlanStatus
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.ProjectStatus
import com.zhuzhang.app.data.local.ProjectTagCrossRef
import com.zhuzhang.app.data.local.TagEntity
import com.zhuzhang.app.data.local.VendorEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import com.zhuzhang.app.data.local.ZhuZhangDatabase
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.domain.AccountingEngine
import com.zhuzhang.app.domain.MoneyFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.ZoneId

class ZhuZhangRepository(
    private val db: ZhuZhangDatabase,
    val attachmentManager: AttachmentManager
) {
    private val configDao = db.budgetConfigDao()
    private val categoryDao = db.categoryDao()
    private val projectDao = db.projectDao()
    private val planDao = db.paymentPlanDao()
    private val paymentDao = db.paymentDao()
    private val wishlistDao = db.wishlistDao()
    private val tagDao = db.tagDao()
    private val attachmentDao = db.attachmentDao()
    private val vendorDao = db.vendorDao()

    val budgetConfig: Flow<BudgetConfigEntity> = configDao.observeConfig().map { it ?: BudgetConfigEntity() }
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val projects: Flow<List<ProjectEntity>> = projectDao.observeAll()
    val paymentPlans: Flow<List<PaymentPlanEntity>> = planDao.observeAll()
    val payments: Flow<List<PaymentEntity>> = paymentDao.observeAll()
    val wishlistItems: Flow<List<WishlistItemEntity>> = wishlistDao.observeAll()
    val tags: Flow<List<TagEntity>> = tagDao.observeAllTags()
    val projectTags: Flow<List<ProjectTagCrossRef>> = tagDao.observeProjectTags()
    val paymentTags: Flow<List<PaymentTagCrossRef>> = tagDao.observePaymentTags()
    val attachments: Flow<List<AttachmentEntity>> = attachmentDao.observeAll()
    val vendors: Flow<List<VendorEntity>> = vendorDao.observeAll()

    suspend fun ensureInitialized() {
        db.withTransaction {
            if (configDao.getConfig() == null) {
                configDao.upsert(BudgetConfigEntity())
            }
            if (categoryDao.getAll().isEmpty()) {
                categoryDao.insertAll(DefaultSeedData.defaultCategories)
            }
        }
    }

    suspend fun saveBudgetConfig(config: BudgetConfigEntity) {
        configDao.upsert(config.copy(id = 1, updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveCategory(category: CategoryEntity): Long {
        return if (category.id == 0L) categoryDao.insert(category) else {
            categoryDao.update(category)
            category.id
        }
    }

    suspend fun deleteCategory(categoryId: Long) {
        db.withTransaction {
            val all = categoryDao.getAll()
            val remaining = all.filter { it.id != categoryId }
            if (remaining.isEmpty()) return@withTransaction
            val fallback = remaining.find { it.name == "杂项零星" } ?: remaining.first()
            projectDao.reassignCategory(categoryId, fallback.id)
            paymentDao.reassignCategory(categoryId, fallback.id)
            wishlistDao.reassignCategory(categoryId, fallback.id)
            categoryDao.deleteById(categoryId)
        }
    }

    suspend fun ensureTag(name: String): Long {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty())
        val existing = tagDao.findByName(cleaned)
        if (existing != null) return existing.id
        val inserted = tagDao.insertTag(TagEntity(name = cleaned))
        return if (inserted > 0) inserted else tagDao.findByName(cleaned)!!.id
    }

    suspend fun deleteTag(tagId: Long) {
        tagDao.deleteTagById(tagId)
    }

    suspend fun saveProject(
        project: ProjectEntity,
        tagNames: List<String> = emptyList(),
        newImageUris: List<Uri> = emptyList()
    ): Long {
        val importedPaths = newImageUris.map { attachmentManager.importFromUri(it) }
        return try {
            db.withTransaction {
                val now = System.currentTimeMillis()
                val projectId = if (project.id == 0L) {
                    projectDao.insert(project.copy(createdAt = now, updatedAt = now))
                } else {
                    projectDao.update(project.copy(updatedAt = now))
                    project.id
                }

                tagDao.clearProjectTags(projectId)
                val tagIds = tagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { ensureTag(it) }
                if (tagIds.isNotEmpty()) {
                    tagDao.insertProjectTags(tagIds.map { ProjectTagCrossRef(projectId, it) })
                }

                for (path in importedPaths) {
                    attachmentDao.insert(
                        AttachmentEntity(
                            ownerType = AttachmentOwnerType.PROJECT.name,
                            ownerId = projectId,
                            relativePath = path
                        )
                    )
                }
                projectId
            }
        } catch (t: Throwable) {
            importedPaths.forEach { attachmentManager.deleteFileQuietly(it) }
            throw t
        }
    }

    suspend fun setProjectSettled(projectId: Long, settled: Boolean) {
        val proj = projectDao.getById(projectId) ?: return
        val now = System.currentTimeMillis()
        projectDao.update(
            proj.copy(
                status = if (settled) ProjectStatus.SETTLED.name else ProjectStatus.ACTIVE.name,
                settledAt = if (settled) now else null,
                updatedAt = now
            )
        )
    }

    suspend fun deleteProject(projectId: Long, deleteChildPayments: Boolean) {
        val projAtts = attachmentDao.getByOwner(AttachmentOwnerType.PROJECT.name, projectId)
        val childPayments = paymentDao.getByProject(projectId)
        val childAtts = if (deleteChildPayments) {
            childPayments.flatMap { attachmentDao.getByOwner(AttachmentOwnerType.PAYMENT.name, it.id) }
        } else {
            emptyList()
        }

        db.withTransaction {
            if (deleteChildPayments) {
                childPayments.forEach {
                    attachmentDao.deleteByOwner(AttachmentOwnerType.PAYMENT.name, it.id)
                }
                paymentDao.deleteByProjectId(projectId)
            } else {
                childPayments.forEach { paymentDao.detachFromProject(it.id) }
            }
            attachmentDao.deleteByOwner(AttachmentOwnerType.PROJECT.name, projectId)
            projectDao.deleteById(projectId)
        }

        (projAtts + childAtts).forEach { attachmentManager.deleteFileQuietly(it.relativePath) }
    }

    suspend fun savePaymentPlan(plan: PaymentPlanEntity): Long {
        return db.withTransaction {
            val id = if (plan.id == 0L) planDao.insert(plan) else {
                planDao.update(plan)
                plan.id
            }
            projectDao.getById(plan.projectId)?.let {
                projectDao.update(it.copy(updatedAt = System.currentTimeMillis()))
            }
            id
        }
    }

    suspend fun deletePaymentPlan(planId: Long) {
        planDao.deleteById(planId)
    }

    suspend fun savePayment(
        payment: PaymentEntity,
        tagNames: List<String> = emptyList(),
        newImageUris: List<Uri> = emptyList(),
        fulfillingPlanId: Long? = null
    ): Long {
        val importedPaths = newImageUris.map { attachmentManager.importFromUri(it) }
        return try {
            db.withTransaction {
                val now = System.currentTimeMillis()
                val normalized = if (payment.projectId == null && payment.paymentTypeEnum() != PaymentType.REFUND) {
                    payment.copy(type = PaymentType.LOOSE.name)
                } else {
                    payment
                }

                val paymentId = if (normalized.id == 0L) {
                    paymentDao.insert(normalized.copy(createdAt = now))
                } else {
                    paymentDao.update(normalized)
                    normalized.id
                }

                tagDao.clearPaymentTags(paymentId)
                val tagIds = tagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { ensureTag(it) }
                if (tagIds.isNotEmpty()) {
                    tagDao.insertPaymentTags(tagIds.map { PaymentTagCrossRef(paymentId, it) })
                }

                for (path in importedPaths) {
                    attachmentDao.insert(
                        AttachmentEntity(
                            ownerType = AttachmentOwnerType.PAYMENT.name,
                            ownerId = paymentId,
                            relativePath = path
                        )
                    )
                }

                if (fulfillingPlanId != null) {
                    val allPlans = planDao.getAll()
                    allPlans.find { it.id == fulfillingPlanId }?.let { plan ->
                        planDao.update(
                            plan.copy(
                                status = PlanStatus.PAID.name,
                                linkedPaymentId = paymentId
                            )
                        )
                    }
                }

                normalized.projectId?.let { pid ->
                    projectDao.getById(pid)?.let { proj ->
                        projectDao.update(proj.copy(updatedAt = now))
                    }
                }

                paymentId
            }
        } catch (t: Throwable) {
            importedPaths.forEach { attachmentManager.deleteFileQuietly(it) }
            throw t
        }
    }

    suspend fun deletePayment(paymentId: Long) {
        val atts = attachmentDao.getByOwner(AttachmentOwnerType.PAYMENT.name, paymentId)
        db.withTransaction {
            // If this payment fulfilled a plan, restore plan to PENDING
            planDao.getAll().filter { it.linkedPaymentId == paymentId }.forEach { plan ->
                planDao.update(plan.copy(status = PlanStatus.PENDING.name, linkedPaymentId = null))
            }
            // If this payment was a deposit refund, restore the original deposit to pending
            paymentDao.findDepositsByRefundPaymentId(paymentId).forEach { deposit ->
                paymentDao.update(deposit.copy(depositRefunded = false, depositRefundPaymentId = null))
            }
            attachmentDao.deleteByOwner(AttachmentOwnerType.PAYMENT.name, paymentId)
            paymentDao.deleteById(paymentId)
        }
        atts.forEach { attachmentManager.deleteFileQuietly(it.relativePath) }
    }

    /**
     * Confirms refund of a pending deposit, inserting a real REFUND payment and marking the deposit refunded.
     */
    suspend fun refundDeposit(
        depositId: Long,
        actualRefundFen: Long,
        refundedAt: Long,
        paymentMethod: String,
        payer: String,
        note: String
    ): Long {
        return db.withTransaction {
            val deposit = paymentDao.getById(depositId) ?: error("未找到对应押金记录")
            val refundLabel = "退回·${deposit.stageLabel.ifBlank { "押金" }}"
            val refundNote = buildString {
                if (actualRefundFen < deposit.amountFen) {
                    append("原押金 ${MoneyFormat.formatYuan(deposit.amountFen)}，实退 ${MoneyFormat.formatYuan(actualRefundFen)}")
                }
                if (note.isNotBlank()) {
                    if (isNotEmpty()) append("；")
                    append(note.trim())
                }
            }
            val refundId = paymentDao.insert(
                PaymentEntity(
                    projectId = deposit.projectId,
                    categoryId = deposit.categoryId,
                    type = PaymentType.REFUND.name,
                    stageLabel = refundLabel,
                    amountFen = actualRefundFen,
                    affectsContract = deposit.affectsContract,
                    paidAt = refundedAt,
                    paymentMethod = paymentMethod,
                    payer = payer,
                    vendorName = deposit.vendorName,
                    note = refundNote
                )
            )
            paymentDao.update(
                deposit.copy(
                    depositRefunded = true,
                    depositRefundPaymentId = refundId
                )
            )
            deposit.projectId?.let { pid ->
                projectDao.getById(pid)?.let { proj ->
                    projectDao.update(proj.copy(updatedAt = System.currentTimeMillis()))
                }
            }
            refundId
        }
    }

    /**
     * Batch-assigns loose (or any selected) payments into an existing project,
     * either counting against the original contract or as contract add-ons.
     */
    suspend fun assignPaymentsToProject(
        paymentIds: List<Long>,
        projectId: Long,
        asAddon: Boolean
    ) {
        if (paymentIds.isEmpty()) return
        db.withTransaction {
            val project = projectDao.getById(projectId) ?: return@withTransaction
            val targetType = if (asAddon) PaymentType.ADDON.name else PaymentType.CONTRACT.name
            val affectsContract = !asAddon
            for (pid in paymentIds) {
                val existing = paymentDao.getById(pid) ?: continue
                if (existing.paymentTypeEnum() == PaymentType.REFUND) {
                    paymentDao.update(
                        existing.copy(
                            projectId = projectId,
                            categoryId = project.categoryId,
                            affectsContract = affectsContract
                        )
                    )
                } else {
                    paymentDao.update(
                        existing.copy(
                            projectId = projectId,
                            categoryId = project.categoryId,
                            type = targetType,
                            affectsContract = affectsContract
                        )
                    )
                }
            }
            projectDao.update(project.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun detachPaymentFromProject(paymentId: Long) {
        db.withTransaction {
            val existing = paymentDao.getById(paymentId) ?: return@withTransaction
            val newType = if (existing.paymentTypeEnum() == PaymentType.REFUND) {
                PaymentType.REFUND.name
            } else {
                PaymentType.LOOSE.name
            }
            paymentDao.update(existing.copy(projectId = null, type = newType))
        }
    }

    // ---- Vendor Grouping & Profiles ----

    suspend fun saveVendorProfile(oldName: String?, vendor: VendorEntity): String {
        val cleanedNew = vendor.name.trim()
        require(cleanedNew.isNotEmpty()) { "商家名称不能为空" }
        db.withTransaction {
            val cleanedOld = oldName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanedOld != null && cleanedOld != cleanedNew) {
                paymentDao.renameVendorInPayments(cleanedOld, cleanedNew)
                projectDao.renameVendorInProjects(cleanedOld, cleanedNew)
                vendorDao.deleteByName(cleanedOld)
            }
            val existingTarget = vendorDao.findByName(cleanedNew)
            val isMergingIntoOtherStore = cleanedOld != null && cleanedOld != cleanedNew && existingTarget != null
            if (existingTarget != null) {
                vendorDao.update(
                    if (isMergingIntoOtherStore) {
                        existingTarget.copy(
                            contact = vendor.contact.trim().ifBlank { existingTarget.contact },
                            phone = vendor.phone.trim().ifBlank { existingTarget.phone },
                            address = vendor.address.trim().ifBlank { existingTarget.address },
                            note = vendor.note.trim().ifBlank { existingTarget.note }
                        )
                    } else {
                        // Editing the same store directly: allow clearing fields cleanly!
                        existingTarget.copy(
                            contact = vendor.contact.trim(),
                            phone = vendor.phone.trim(),
                            address = vendor.address.trim(),
                            note = vendor.note.trim()
                        )
                    }
                )
            } else {
                vendorDao.upsert(
                    vendor.copy(
                        id = 0L,
                        name = cleanedNew,
                        contact = vendor.contact.trim(),
                        phone = vendor.phone.trim(),
                        address = vendor.address.trim(),
                        note = vendor.note.trim()
                    )
                )
            }
        }
        return cleanedNew
    }

    suspend fun assignVendorToPayments(
        paymentIds: List<Long>,
        vendorName: String,
        contact: String = "",
        phone: String = "",
        address: String = "",
        note: String = ""
    ) {
        val cleaned = vendorName.trim()
        if (paymentIds.isEmpty() || cleaned.isEmpty()) return
        db.withTransaction {
            val existing = vendorDao.findByName(cleaned)
            if (existing == null) {
                vendorDao.upsert(
                    VendorEntity(
                        name = cleaned,
                        contact = contact.trim(),
                        phone = phone.trim(),
                        address = address.trim(),
                        note = note.trim()
                    )
                )
            } else if (contact.isNotBlank() || phone.isNotBlank() || address.isNotBlank() || note.isNotBlank()) {
                vendorDao.update(
                    existing.copy(
                        contact = contact.trim().ifBlank { existing.contact },
                        phone = phone.trim().ifBlank { existing.phone },
                        address = address.trim().ifBlank { existing.address },
                        note = note.trim().ifBlank { existing.note }
                    )
                )
            }
            paymentDao.assignVendorToPayments(paymentIds, cleaned)
        }
    }

    suspend fun clearVendorFromPayment(paymentId: Long) {
        paymentDao.clearVendorFromPayment(paymentId)
    }

    suspend fun dissolveVendorGroup(vendorName: String) {
        val cleaned = vendorName.trim()
        if (cleaned.isEmpty()) return
        db.withTransaction {
            paymentDao.renameVendorInPayments(cleaned, "")
            projectDao.renameVendorInProjects(cleaned, "")
            vendorDao.deleteByName(cleaned)
        }
    }

    suspend fun addAttachments(ownerType: AttachmentOwnerType, ownerId: Long, uris: List<Uri>) {
        val paths = uris.map { attachmentManager.importFromUri(it) }
        try {
            db.withTransaction {
                for (path in paths) {
                    attachmentDao.insert(
                        AttachmentEntity(
                            ownerType = ownerType.name,
                            ownerId = ownerId,
                            relativePath = path
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            paths.forEach { attachmentManager.deleteFileQuietly(it) }
            throw t
        }
    }

    suspend fun deleteAttachment(attachment: AttachmentEntity) {
        attachmentDao.deleteById(attachment.id)
        attachmentManager.deleteFileQuietly(attachment.relativePath)
    }

    suspend fun saveWishlistItem(
        item: WishlistItemEntity,
        newImageUris: List<Uri> = emptyList()
    ): Long {
        val importedPaths = newImageUris.map { attachmentManager.importFromUri(it) }
        return try {
            db.withTransaction {
                val id = if (item.id == 0L) wishlistDao.insert(item) else {
                    wishlistDao.update(item)
                    item.id
                }
                for (path in importedPaths) {
                    attachmentDao.insert(
                        AttachmentEntity(
                            ownerType = AttachmentOwnerType.WISHLIST.name,
                            ownerId = id,
                            relativePath = path
                        )
                    )
                }
                id
            }
        } catch (t: Throwable) {
            importedPaths.forEach { attachmentManager.deleteFileQuietly(it) }
            throw t
        }
    }

    suspend fun deleteWishlistItem(id: Long) {
        val atts = attachmentDao.getByOwner(AttachmentOwnerType.WISHLIST.name, id)
        db.withTransaction {
            attachmentDao.deleteByOwner(AttachmentOwnerType.WISHLIST.name, id)
            wishlistDao.deleteById(id)
        }
        atts.forEach { attachmentManager.deleteFileQuietly(it.relativePath) }
    }

    suspend fun convertWishlistToProject(
        wishlistId: Long,
        projectName: String,
        categoryId: Long,
        contractTotalFen: Long?,
        vendorName: String,
        note: String
    ): Long {
        val wishAtts = attachmentDao.getByOwner(AttachmentOwnerType.WISHLIST.name, wishlistId)
        val copiedPaths = wishAtts.mapNotNull { attachmentManager.duplicateFile(it.relativePath) }
        return try {
            db.withTransaction {
                val now = System.currentTimeMillis()
                val projId = projectDao.insert(
                    ProjectEntity(
                        name = projectName,
                        categoryId = categoryId,
                        contractTotalFen = contractTotalFen,
                        vendorName = vendorName,
                        note = note,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                for (path in copiedPaths) {
                    attachmentDao.insert(
                        AttachmentEntity(
                            ownerType = AttachmentOwnerType.PROJECT.name,
                            ownerId = projId,
                            relativePath = path
                        )
                    )
                }
                wishlistDao.getById(wishlistId)?.let { item ->
                    wishlistDao.update(
                        item.copy(
                            status = WishlistStatus.CONVERTED.name,
                            convertedType = "PROJECT",
                            convertedTargetId = projId
                        )
                    )
                }
                projId
            }
        } catch (t: Throwable) {
            copiedPaths.forEach { attachmentManager.deleteFileQuietly(it) }
            throw t
        }
    }

    suspend fun convertWishlistToPayment(
        wishlistId: Long,
        amountFen: Long,
        categoryId: Long,
        stageLabel: String,
        paidAt: Long,
        paymentMethod: String,
        payer: String,
        vendorName: String,
        note: String
    ): Long {
        val wishAtts = attachmentDao.getByOwner(AttachmentOwnerType.WISHLIST.name, wishlistId)
        val copiedPaths = wishAtts.mapNotNull { attachmentManager.duplicateFile(it.relativePath) }
        return try {
            db.withTransaction {
                val paymentId = paymentDao.insert(
                    PaymentEntity(
                        projectId = null,
                        categoryId = categoryId,
                        type = PaymentType.LOOSE.name,
                        stageLabel = stageLabel,
                        amountFen = amountFen,
                        paidAt = paidAt,
                        paymentMethod = paymentMethod,
                        payer = payer,
                        vendorName = vendorName,
                        note = note
                    )
                )
                for (path in copiedPaths) {
                    attachmentDao.insert(
                        AttachmentEntity(
                            ownerType = AttachmentOwnerType.PAYMENT.name,
                            ownerId = paymentId,
                            relativePath = path
                        )
                    )
                }
                wishlistDao.getById(wishlistId)?.let { item ->
                    wishlistDao.update(
                        item.copy(
                            status = WishlistStatus.CONVERTED.name,
                            convertedType = "PAYMENT",
                            convertedTargetId = paymentId
                        )
                    )
                }
                paymentId
            }
        } catch (t: Throwable) {
            copiedPaths.forEach { attachmentManager.deleteFileQuietly(it) }
            throw t
        }
    }

    // ---- Backup & Export ----

    suspend fun exportZipBackup(outputStream: OutputStream): Int = withContext(Dispatchers.IO) {
        val snapshot = BackupSnapshot(
            budgetConfig = configDao.getConfig() ?: BudgetConfigEntity(),
            categories = categoryDao.getAll(),
            projects = projectDao.getAll(),
            paymentPlans = planDao.getAll(),
            payments = paymentDao.getAll(),
            wishlistItems = wishlistDao.getAll(),
            tags = tagDao.getAllTags(),
            projectTags = tagDao.getProjectTags(),
            paymentTags = tagDao.getPaymentTags(),
            attachments = attachmentDao.getAll(),
            vendors = vendorDao.getAll()
        )
        BackupCodec.writeZipBackup(snapshot, attachmentManager.attachmentsDir, outputStream)
    }

    suspend fun restoreZipBackup(inputStream: InputStream): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val liveDir = attachmentManager.attachmentsDir
        val parentDir = liveDir.parentFile ?: liveDir
        val staged = BackupCodec.extractZipToStaging(inputStream, parentDir)
        val s = staged.snapshot
        try {
            db.withTransaction {
                attachmentDao.deleteAll()
                tagDao.deleteAllPaymentTags()
                tagDao.deleteAllProjectTags()
                planDao.deleteAll()
                paymentDao.deleteAll()
                wishlistDao.deleteAll()
                projectDao.deleteAll()
                tagDao.deleteAllTags()
                vendorDao.deleteAll()
                categoryDao.deleteAll()

                configDao.upsert(s.budgetConfig.copy(id = 1))
                categoryDao.insertAll(s.categories.ifEmpty { DefaultSeedData.defaultCategories })
                tagDao.insertAllTags(s.tags)
                vendorDao.insertAll(s.vendors)
                projectDao.insertAll(s.projects)
                planDao.insertAll(s.paymentPlans)
                paymentDao.insertAll(s.payments)
                wishlistDao.insertAll(s.wishlistItems)
                tagDao.insertProjectTags(s.projectTags)
                tagDao.insertPaymentTags(s.paymentTags)
                attachmentDao.insertAll(s.attachments)
            }
            // Only replace live attachment images AFTER DB transaction committed cleanly!
            BackupCodec.commitStagingDir(staged.stagingDir, liveDir)
            s.payments.size to staged.restoredImagesCount
        } catch (t: Throwable) {
            BackupCodec.discardStagingDir(staged.stagingDir)
            throw t
        }
    }

    suspend fun exportExcelWorkbook(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val config = configDao.getConfig() ?: BudgetConfigEntity()
        val cats = categoryDao.getAll()
        val projs = projectDao.getAll()
        val plans = planDao.getAll()
        val pays = paymentDao.getAll()
        val wishes = wishlistDao.getAll()
        val allVendors = vendorDao.getAll()
        val allTags = tagDao.getAllTags().associateBy { it.id }
        val pTags = tagDao.getProjectTags().groupBy { it.projectId }
        val atts = attachmentDao.getAll().filter { it.ownerType == AttachmentOwnerType.PROJECT.name }.groupBy { it.ownerId }
        val catMap = cats.associateBy { it.id }
        val paysByProj = pays.filter { it.projectId != null }.groupBy { it.projectId!! }
        val plansByProj = plans.groupBy { it.projectId }

        val summaries = projs.map { p ->
            AccountingEngine.computeProjectSummary(
                project = p,
                category = catMap[p.categoryId],
                tags = pTags[p.id].orEmpty().mapNotNull { allTags[it.tagId] },
                payments = paysByProj[p.id].orEmpty(),
                plans = plansByProj[p.id].orEmpty(),
                attachments = atts[p.id].orEmpty()
            )
        }
        val vendorSummaries = AccountingEngine.computeVendorSummaries(allVendors, summaries, pays)
        val overview = AccountingEngine.computeBudgetOverview(config, summaries, pays, wishes)
        SpreadsheetExporter.exportExcel(outputStream, config, overview, cats, summaries, pays, wishes, vendorSummaries)
    }

    suspend fun exportCsv(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        SpreadsheetExporter.exportPaymentsCsv(
            outputStream = outputStream,
            categories = categoryDao.getAll(),
            projects = projectDao.getAll(),
            payments = paymentDao.getAll()
        )
    }

    /**
     * Seeds realistic renovation demo data (Windows, Decoration Company, Kitchen Cabinets, Loose items, Wishlist)
     * so the user can explore immediately, and can clear everything cleanly with one tap.
     */
    suspend fun loadDemoData() {
        db.withTransaction {
            val cats = categoryDao.getAll().ifEmpty {
                categoryDao.insertAll(DefaultSeedData.defaultCategories)
                categoryDao.getAll()
            }
            fun catId(name: String) = cats.find { it.name == name }?.id ?: cats.first().id
            fun daysAgo(days: Long): Long = LocalDate.now().minusDays(days)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            fun daysLater(days: Long): Long = LocalDate.now().plusDays(days)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

            configDao.upsert(
                BudgetConfigEntity(
                    bookName = "新家装修账本",
                    totalBudgetFen = 30000000L, // 30万
                    includeWishlistInRemaining = true
                )
            )

            // 1. 全屋断桥铝窗户（合同 3万：定金 5千已付、中期 1万已付、尾款 1.5万待付）
            val windowId = projectDao.insert(
                ProjectEntity(
                    name = "全屋断桥铝窗户",
                    categoryId = catId("门窗定制"),
                    contractTotalFen = 3000000L,
                    vendorName = "森鹰系统门窗",
                    vendorContact = "王经理",
                    vendorPhone = "13800138910",
                    note = "三玻两腔中空隔音玻璃，含10年五金质保"
                )
            )
            paymentDao.insert(
                PaymentEntity(
                    projectId = windowId,
                    categoryId = catId("门窗定制"),
                    type = PaymentType.CONTRACT.name,
                    stageLabel = "定金（初尺签单）",
                    amountFen = 500000L,
                    paidAt = daysAgo(45),
                    paymentMethod = "微信支付",
                    payer = "伴侣",
                    vendorName = "森鹰系统门窗",
                    note = "初尺确认窗型后付定金"
                )
            )
            paymentDao.insert(
                PaymentEntity(
                    projectId = windowId,
                    categoryId = catId("门窗定制"),
                    type = PaymentType.CONTRACT.name,
                    stageLabel = "中期款（窗框进场）",
                    amountFen = 1000000L,
                    paidAt = daysAgo(15),
                    paymentMethod = "银行卡",
                    payer = "我",
                    vendorName = "森鹰系统门窗",
                    note = "窗框已进场验收无划痕"
                )
            )
            planDao.insert(
                PaymentPlanEntity(
                    projectId = windowId,
                    title = "尾款",
                    amountFen = 1500000L,
                    triggerCondition = "玻璃安装打胶验收合格后",
                    dueDate = daysLater(20),
                    sortOrder = 1
                )
            )

            // 2. 装修公司半包（合同 12万 + 水电增项 4500）
            val decoId = projectDao.insert(
                ProjectEntity(
                    name = "筑家装饰（半包施工）",
                    categoryId = catId("硬装施工"),
                    contractTotalFen = 12000000L,
                    vendorName = "筑家装饰工程",
                    vendorContact = "李工长",
                    vendorPhone = "13900139220",
                    note = "按3-3-3-1四期付款节点"
                )
            )
            paymentDao.insert(
                PaymentEntity(
                    projectId = decoId,
                    categoryId = catId("硬装施工"),
                    type = PaymentType.CONTRACT.name,
                    stageLabel = "首期开工款（30%）",
                    amountFen = 3600000L,
                    paidAt = daysAgo(60),
                    paymentMethod = "对公转账",
                    payer = "我",
                    vendorName = "筑家装饰工程"
                )
            )
            paymentDao.insert(
                PaymentEntity(
                    projectId = decoId,
                    categoryId = catId("硬装施工"),
                    type = PaymentType.CONTRACT.name,
                    stageLabel = "水电验收款（30%）",
                    amountFen = 3600000L,
                    paidAt = daysAgo(28),
                    paymentMethod = "对公转账",
                    payer = "我",
                    vendorName = "筑家装饰工程"
                )
            )
            paymentDao.insert(
                PaymentEntity(
                    projectId = decoId,
                    categoryId = catId("硬装施工"),
                    type = PaymentType.ADDON.name,
                    stageLabel = "水电增项（加改电位）",
                    amountFen = 450000L,
                    affectsContract = false,
                    paidAt = daysAgo(26),
                    paymentMethod = "微信支付",
                    payer = "我",
                    vendorName = "筑家装饰工程",
                    note = "客厅背景墙与岛台新增插座和网线"
                )
            )
            planDao.insertAll(
                listOf(
                    PaymentPlanEntity(
                        projectId = decoId,
                        title = "泥木验收款（30%）",
                        amountFen = 3600000L,
                        triggerCondition = "贴砖与吊顶验收通过",
                        dueDate = daysLater(12),
                        sortOrder = 1
                    ),
                    PaymentPlanEntity(
                        projectId = decoId,
                        title = "竣工尾款（10%）",
                        amountFen = 1200000L,
                        triggerCondition = "全屋油漆与整体验收后",
                        dueDate = daysLater(45),
                        sortOrder = 2
                    )
                )
            )

            // 3. 全屋瓷砖（已结清 + 退余砖退款）
            val tileId = projectDao.insert(
                ProjectEntity(
                    name = "全屋柔光砖（含加工）",
                    categoryId = catId("主材建材"),
                    status = ProjectStatus.SETTLED.name,
                    contractTotalFen = 2200000L,
                    vendorName = "简一建材展厅",
                    vendorContact = "周姐",
                    vendorPhone = "13600136888",
                    settledAt = daysAgo(8)
                )
            )
            paymentDao.insertAll(
                listOf(
                    PaymentEntity(
                        projectId = tileId,
                        categoryId = catId("主材建材"),
                        type = PaymentType.CONTRACT.name,
                        stageLabel = "定金",
                        amountFen = 300000L,
                        paidAt = daysAgo(40),
                        paymentMethod = "支付宝",
                        payer = "伴侣",
                        vendorName = "简一建材展厅"
                    ),
                    PaymentEntity(
                        projectId = tileId,
                        categoryId = catId("主材建材"),
                        type = PaymentType.CONTRACT.name,
                        stageLabel = "送货全款结算",
                        amountFen = 1900000L,
                        paidAt = daysAgo(18),
                        paymentMethod = "银行卡",
                        payer = "我",
                        vendorName = "简一建材展厅"
                    ),
                    PaymentEntity(
                        projectId = tileId,
                        categoryId = catId("主材建材"),
                        type = PaymentType.REFUND.name,
                        stageLabel = "退多出的6片瓷砖",
                        amountFen = 120000L,
                        affectsContract = true,
                        paidAt = daysAgo(8),
                        paymentMethod = "微信支付",
                        payer = "我",
                        vendorName = "简一建材展厅",
                        note = "整箱未拆退回门店"
                    )
                )
            )

            // 4. 零星支出（演示同店多笔消费自动聚合）
            vendorDao.upsert(
                VendorEntity(
                    name = "红星五金建材店",
                    contact = "陈老板",
                    phone = "13700137666",
                    address = "红星美凯龙西区2楼B12",
                    note = "水电五金、胶类小件都在他家拿货，多退少补"
                )
            )
            paymentDao.insertAll(
                listOf(
                    PaymentEntity(
                        projectId = null,
                        categoryId = catId("厨卫洁具"),
                        type = PaymentType.LOOSE.name,
                        stageLabel = "潜水艇角阀 & 防臭地漏",
                        amountFen = 68000L,
                        paidAt = daysAgo(5),
                        paymentMethod = "微信支付",
                        payer = "伴侣",
                        vendorName = "红星五金建材店",
                        note = "全屋8个角阀 + 3个长条地漏"
                    ),
                    PaymentEntity(
                        projectId = null,
                        categoryId = catId("主材建材"),
                        type = PaymentType.LOOSE.name,
                        stageLabel = "防霉美容胶 + 门吸五金",
                        amountFen = 26000L,
                        paidAt = daysAgo(2),
                        paymentMethod = "微信支付",
                        payer = "我",
                        vendorName = "红星五金建材店",
                        note = "补买3支MS防霉胶与4个磁吸门吸"
                    ),
                    PaymentEntity(
                        projectId = null,
                        categoryId = catId("杂项零星"),
                        type = PaymentType.LOOSE.name,
                        stageLabel = "物业装修垃圾清运费",
                        amountFen = 180000L,
                        paidAt = daysAgo(62),
                        paymentMethod = "支付宝",
                        payer = "我",
                        vendorName = "小区物业中心"
                    ),
                    PaymentEntity(
                        projectId = null,
                        categoryId = catId("杂项零星"),
                        type = PaymentType.LOOSE.name,
                        stageLabel = "物业装修押金",
                        amountFen = 300000L,
                        paidAt = daysAgo(62),
                        paymentMethod = "银行卡",
                        payer = "我",
                        vendorName = "小区物业中心",
                        note = "竣工验收无违规拆改后凭收据退回",
                        isDeposit = true
                    )
                )
            )

            // 5. 待购清单
            wishlistDao.insertAll(
                listOf(
                    WishlistItemEntity(
                        name = "美的 508L 零嵌冰箱",
                        categoryId = catId("家电设备"),
                        estimatedAmountFen = 650000L,
                        note = "双十一/国补可盯一下好价"
                    ),
                    WishlistItemEntity(
                        name = "全屋定制衣柜 + 橱柜",
                        categoryId = catId("全屋定制"),
                        estimatedAmountFen = 4200000L,
                        note = "预计约 35 投影平，板材选 ENF 级"
                    ),
                    WishlistItemEntity(
                        name = "客厅直排布艺沙发",
                        categoryId = catId("家具软装"),
                        estimatedAmountFen = 950000L,
                        note = "尺寸 3.2 米左右，猫抓布"
                    )
                )
            )
        }
    }

    suspend fun clearAllUserData() {
        db.withTransaction {
            attachmentDao.deleteAll()
            tagDao.deleteAllPaymentTags()
            tagDao.deleteAllProjectTags()
            planDao.deleteAll()
            paymentDao.deleteAll()
            wishlistDao.deleteAll()
            projectDao.deleteAll()
            tagDao.deleteAllTags()
            vendorDao.deleteAll()
        }
        attachmentManager.clearAllFiles()
    }
}
