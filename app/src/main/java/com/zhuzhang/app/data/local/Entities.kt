package com.zhuzhang.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class ProjectStatus { ACTIVE, SETTLED }
enum class PlanStatus { PENDING, PAID, SKIPPED }
enum class PaymentType { CONTRACT, ADDON, REFUND, LOOSE }
enum class WishlistStatus { PLANNED, CONVERTED, DROPPED }
enum class AttachmentOwnerType { PROJECT, PAYMENT, WISHLIST }

@Serializable
@Entity(tableName = "budget_config")
data class BudgetConfigEntity(
    @PrimaryKey val id: Int = 1,
    val bookName: String = "新家装修账本",
    val totalBudgetFen: Long = 30000000L, // 默认 ¥300,000
    val includeWishlistInRemaining: Boolean = true,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val customPaymentMethods: String = "微信支付,支付宝,银行卡,信用卡,现金,对公转账",
    val customPayers: String = "我,伴侣,父母",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun paymentMethodList(): List<String> =
        customPaymentMethods.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    fun payerList(): List<String> =
        customPayers.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    fun themeModeEnum(): ThemeMode =
        runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM)
}

@Serializable
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "category",
    val colorHex: String = "#C85A32",
    val sortOrder: Int = 0,
    val isArchived: Boolean = false
)

@Serializable
@Entity(
    tableName = "projects",
    indices = [Index("categoryId"), Index("status")]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val status: String = ProjectStatus.ACTIVE.name,
    val contractTotalFen: Long? = null,
    val vendorName: String = "",
    val vendorContact: String = "",
    val vendorPhone: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val settledAt: Long? = null
) {
    fun isSettled(): Boolean = status == ProjectStatus.SETTLED.name
}

@Serializable
@Entity(
    tableName = "payment_plans",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId"), Index("status")]
)
data class PaymentPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val title: String,
    val amountFen: Long,
    val triggerCondition: String = "",
    val dueDate: Long? = null,
    val status: String = PlanStatus.PENDING.name,
    val linkedPaymentId: Long? = null,
    val sortOrder: Int = 0
)

@Serializable
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("projectId"), Index("categoryId"), Index("paidAt")]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val categoryId: Long,
    val type: String = PaymentType.LOOSE.name,
    val stageLabel: String = "",
    val amountFen: Long,
    val affectsContract: Boolean = true,
    val paidAt: Long = System.currentTimeMillis(),
    val paymentMethod: String = "微信支付",
    val payer: String = "我",
    val vendorName: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isDeposit: Boolean = false,
    val depositRefunded: Boolean = false,
    val depositRefundPaymentId: Long? = null
) {
    fun paymentTypeEnum(): PaymentType =
        runCatching { PaymentType.valueOf(type) }.getOrDefault(PaymentType.LOOSE)

    fun isPendingDeposit(): Boolean =
        isDeposit && !depositRefunded && paymentTypeEnum() != PaymentType.REFUND
}

@Serializable
@Entity(
    tableName = "wishlist_items",
    indices = [Index("categoryId"), Index("status")]
)
data class WishlistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val estimatedAmountFen: Long,
    val status: String = WishlistStatus.PLANNED.name,
    val convertedType: String? = null,
    val convertedTargetId: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Serializable
@Entity(
    tableName = "project_tags",
    primaryKeys = ["projectId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("tagId")]
)
data class ProjectTagCrossRef(
    val projectId: Long,
    val tagId: Long
)

@Serializable
@Entity(
    tableName = "payment_tags",
    primaryKeys = ["paymentId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = PaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("tagId")]
)
data class PaymentTagCrossRef(
    val paymentId: Long,
    val tagId: Long
)

@Serializable
@Entity(
    tableName = "attachments",
    indices = [Index("ownerType", "ownerId")]
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerType: String,
    val ownerId: Long,
    val relativePath: String,
    val caption: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "vendors",
    indices = [Index(value = ["name"], unique = true)]
)
data class VendorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val contact: String = "",
    val phone: String = "",
    val address: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
