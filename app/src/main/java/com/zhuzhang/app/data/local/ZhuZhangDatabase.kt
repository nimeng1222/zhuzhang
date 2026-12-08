package com.zhuzhang.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BudgetConfigEntity::class,
        CategoryEntity::class,
        ProjectEntity::class,
        PaymentPlanEntity::class,
        PaymentEntity::class,
        WishlistItemEntity::class,
        TagEntity::class,
        ProjectTagCrossRef::class,
        PaymentTagCrossRef::class,
        AttachmentEntity::class,
        VendorEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class ZhuZhangDatabase : RoomDatabase() {
    abstract fun budgetConfigDao(): BudgetConfigDao
    abstract fun categoryDao(): CategoryDao
    abstract fun projectDao(): ProjectDao
    abstract fun paymentPlanDao(): PaymentPlanDao
    abstract fun paymentDao(): PaymentDao
    abstract fun wishlistDao(): WishlistDao
    abstract fun tagDao(): TagDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun vendorDao(): VendorDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vendors` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `contact` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_vendors_name` ON `vendors` (`name`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `payments` ADD COLUMN `isDeposit` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `payments` ADD COLUMN `depositRefunded` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `payments` ADD COLUMN `depositRefundPaymentId` INTEGER DEFAULT NULL")
            }
        }

        @Volatile
        private var INSTANCE: ZhuZhangDatabase? = null

        fun getInstance(context: Context): ZhuZhangDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZhuZhangDatabase::class.java,
                    "zhuzhang.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build().also { INSTANCE = it }
            }
        }
    }
}

object DefaultSeedData {
    val defaultCategories: List<CategoryEntity> = listOf(
        CategoryEntity(name = "硬装施工", iconKey = "construction", colorHex = "#C85A32", sortOrder = 1),
        CategoryEntity(name = "主材建材", iconKey = "layers", colorHex = "#4CAF88", sortOrder = 2),
        CategoryEntity(name = "门窗定制", iconKey = "window", colorHex = "#3E7B9E", sortOrder = 3),
        CategoryEntity(name = "全屋定制", iconKey = "door_sliding", colorHex = "#9B6B43", sortOrder = 4),
        CategoryEntity(name = "厨卫洁具", iconKey = "bathtub", colorHex = "#4E9A9A", sortOrder = 5),
        CategoryEntity(name = "家电设备", iconKey = "kitchen", colorHex = "#5A6B9C", sortOrder = 6),
        CategoryEntity(name = "家具软装", iconKey = "chair", colorHex = "#B87A56", sortOrder = 7),
        CategoryEntity(name = "设计监理", iconKey = "architecture", colorHex = "#7A6B99", sortOrder = 8),
        CategoryEntity(name = "杂项零星", iconKey = "more", colorHex = "#8C8881", sortOrder = 9)
    )
}
