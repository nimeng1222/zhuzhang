package com.zhuzhang.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetConfigDao {
    @Query("SELECT * FROM budget_config WHERE id = 1")
    fun observeConfig(): Flow<BudgetConfigEntity?>

    @Query("SELECT * FROM budget_config WHERE id = 1")
    suspend fun getConfig(): BudgetConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: BudgetConfigEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC, id DESC")
    suspend fun getAll(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getById(id: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: ProjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(projects: List<ProjectEntity>)

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE projects SET vendorName = :newName WHERE vendorName = :oldName")
    suspend fun renameVendorInProjects(oldName: String, newName: String)

    @Query("UPDATE projects SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun reassignCategory(oldCategoryId: Long, newCategoryId: Long)

    @Query("DELETE FROM projects")
    suspend fun deleteAll()
}

@Dao
interface PaymentPlanDao {
    @Query("SELECT * FROM payment_plans ORDER BY sortOrder ASC, dueDate ASC, id ASC")
    fun observeAll(): Flow<List<PaymentPlanEntity>>

    @Query("SELECT * FROM payment_plans ORDER BY sortOrder ASC, dueDate ASC, id ASC")
    suspend fun getAll(): List<PaymentPlanEntity>

    @Query("SELECT * FROM payment_plans WHERE projectId = :projectId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByProject(projectId: Long): List<PaymentPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: PaymentPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(plans: List<PaymentPlanEntity>)

    @Update
    suspend fun update(plan: PaymentPlanEntity)

    @Delete
    suspend fun delete(plan: PaymentPlanEntity)

    @Query("DELETE FROM payment_plans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM payment_plans")
    suspend fun deleteAll()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paidAt DESC, id DESC")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY paidAt DESC, id DESC")
    suspend fun getAll(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun getById(id: Long): PaymentEntity?

    @Query("SELECT * FROM payments WHERE projectId = :projectId ORDER BY paidAt DESC, id DESC")
    suspend fun getByProject(projectId: Long): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(payments: List<PaymentEntity>)

    @Update
    suspend fun update(payment: PaymentEntity)

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM payments WHERE projectId = :projectId")
    suspend fun deleteByProjectId(projectId: Long)

    @Query("UPDATE payments SET projectId = :projectId, type = :type, affectsContract = :affectsContract, categoryId = :categoryId WHERE id IN (:paymentIds)")
    suspend fun assignToProject(
        paymentIds: List<Long>,
        projectId: Long,
        type: String,
        affectsContract: Boolean,
        categoryId: Long
    )

    @Query("UPDATE payments SET projectId = NULL, type = CASE WHEN type = 'REFUND' THEN 'REFUND' ELSE 'LOOSE' END WHERE id = :paymentId")
    suspend fun detachFromProject(paymentId: Long)

    @Query("UPDATE payments SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun reassignCategory(oldCategoryId: Long, newCategoryId: Long)

    @Query("UPDATE payments SET vendorName = :vendorName WHERE id IN (:paymentIds)")
    suspend fun assignVendorToPayments(paymentIds: List<Long>, vendorName: String)

    @Query("UPDATE payments SET vendorName = :newName WHERE vendorName = :oldName")
    suspend fun renameVendorInPayments(oldName: String, newName: String)

    @Query("UPDATE payments SET vendorName = '' WHERE id = :paymentId")
    suspend fun clearVendorFromPayment(paymentId: Long)

    @Query("SELECT * FROM payments WHERE depositRefundPaymentId = :refundPaymentId")
    suspend fun findDepositsByRefundPaymentId(refundPaymentId: Long): List<PaymentEntity>

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}

@Dao
interface WishlistDao {
    @Query("SELECT * FROM wishlist_items ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<WishlistItemEntity>>

    @Query("SELECT * FROM wishlist_items ORDER BY createdAt DESC, id DESC")
    suspend fun getAll(): List<WishlistItemEntity>

    @Query("SELECT * FROM wishlist_items WHERE id = :id")
    suspend fun getById(id: Long): WishlistItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: WishlistItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WishlistItemEntity>)

    @Update
    suspend fun update(item: WishlistItemEntity)

    @Query("DELETE FROM wishlist_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE wishlist_items SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun reassignCategory(oldCategoryId: Long, newCategoryId: Long)

    @Query("DELETE FROM wishlist_items")
    suspend fun deleteAll()
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTags(tags: List<TagEntity>)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTagById(id: Long)

    @Query("SELECT * FROM project_tags")
    fun observeProjectTags(): Flow<List<ProjectTagCrossRef>>

    @Query("SELECT * FROM project_tags")
    suspend fun getProjectTags(): List<ProjectTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProjectTags(refs: List<ProjectTagCrossRef>)

    @Query("DELETE FROM project_tags WHERE projectId = :projectId")
    suspend fun clearProjectTags(projectId: Long)

    @Query("SELECT * FROM payment_tags")
    fun observePaymentTags(): Flow<List<PaymentTagCrossRef>>

    @Query("SELECT * FROM payment_tags")
    suspend fun getPaymentTags(): List<PaymentTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPaymentTags(refs: List<PaymentTagCrossRef>)

    @Query("DELETE FROM payment_tags WHERE paymentId = :paymentId")
    suspend fun clearPaymentTags(paymentId: Long)

    @Query("DELETE FROM project_tags")
    suspend fun deleteAllProjectTags()

    @Query("DELETE FROM payment_tags")
    suspend fun deleteAllPaymentTags()

    @Query("DELETE FROM tags")
    suspend fun deleteAllTags()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments ORDER BY createdAt DESC, id DESC")
    suspend fun getAll(): List<AttachmentEntity>

    @Query("SELECT * FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId ORDER BY createdAt DESC")
    suspend fun getByOwner(ownerType: String, ownerId: Long): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attachment: AttachmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(attachments: List<AttachmentEntity>)

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId")
    suspend fun deleteByOwner(ownerType: String, ownerId: Long)

    @Query("DELETE FROM attachments")
    suspend fun deleteAll()
}

@Dao
interface VendorDao {
    @Query("SELECT * FROM vendors ORDER BY name ASC")
    fun observeAll(): Flow<List<VendorEntity>>

    @Query("SELECT * FROM vendors ORDER BY name ASC")
    suspend fun getAll(): List<VendorEntity>

    @Query("SELECT * FROM vendors WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): VendorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(vendor: VendorEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(vendors: List<VendorEntity>)

    @Update
    suspend fun update(vendor: VendorEntity)

    @Query("DELETE FROM vendors WHERE name = :name")
    suspend fun deleteByName(name: String)

    @Query("DELETE FROM vendors")
    suspend fun deleteAll()
}
