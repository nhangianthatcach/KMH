package com.mymoney.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.data.local.dao.*
import com.mymoney.app.data.local.entity.*
import com.mymoney.app.domain.model.CategoryGroup
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.domain.model.WalletType

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        IncomePaymentEntity::class,
        WalletTransferEntity::class,
        BudgetEntity::class,
        RecurringTransactionEntity::class,
        PendingRecurringEntity::class,
        AuditLogEntity::class,
        CalendarNoteEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class MyMoneyDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringDao(): RecurringDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun calendarNoteDao(): CalendarNoteDao

    companion object {
        const val DATABASE_NAME = "mymoney_database.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `calendar_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `externalEventId` INTEGER,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `timeLabel` TEXT NOT NULL,
                        `parsedAmount` INTEGER,
                        `isDone` INTEGER NOT NULL,
                        `convertedTransactionId` INTEGER,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_calendar_notes_externalEventId` ON `calendar_notes` (`externalEventId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_calendar_notes_dateEpochDay` ON `calendar_notes` (`dateEpochDay`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `startTimeMinutes` INTEGER")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `endTimeMinutes` INTEGER")
                db.execSQL("ALTER TABLE `calendar_notes` ADD COLUMN `startTimeMinutes` INTEGER")
                db.execSQL("ALTER TABLE `calendar_notes` ADD COLUMN `endTimeMinutes` INTEGER")
                db.execSQL("ALTER TABLE `calendar_notes` ADD COLUMN `isDismissed` INTEGER NOT NULL DEFAULT 0")
                DatabaseSeeder.ensureDefaultBankWallet(db)
            }
        }

        fun build(context: Context): MyMoneyDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                MyMoneyDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        DatabaseSeeder.seedInitialData(db)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        DatabaseSeeder.ensureDefaultBankWallet(db)
                    }
                })
                .build()
        }
    }
}

object DatabaseSeeder {
    fun defaultExpenseCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(name = "Ăn uống", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.ESSENTIAL.name, iconName = "restaurant", colorHex = 0xFFFB7185L, isDefault = true),
        CategoryEntity(name = "Di chuyển", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.ESSENTIAL.name, iconName = "directions_car", colorHex = 0xFF38BDF8L, isDefault = true),
        CategoryEntity(name = "Mua sắm", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.PERSONAL.name, iconName = "shopping_bag", colorHex = 0xFFC084FCL, isDefault = true),
        CategoryEntity(name = "Sinh hoạt", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.ESSENTIAL.name, iconName = "home", colorHex = 0xFFFBBF24L, isDefault = true),
        CategoryEntity(name = "Giải trí", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.PERSONAL.name, iconName = "sports_esports", colorHex = 0xFFF472B6L, isDefault = true),
        CategoryEntity(name = "Sức khỏe", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.GROWTH.name, iconName = "favorite", colorHex = 0xFF34D399L, isDefault = true),
        CategoryEntity(name = "Học tập", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.GROWTH.name, iconName = "school", colorHex = 0xFF60A5FAL, isDefault = true),
        CategoryEntity(name = "Quà tặng", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.OTHER.name, iconName = "card_giftcard", colorHex = 0xFFFB923CL, isDefault = true),
        CategoryEntity(name = "Khác", type = TransactionType.EXPENSE.name, groupName = CategoryGroup.OTHER.name, iconName = "category", colorHex = 0xFF94A3B8L, isDefault = true)
    )

    fun defaultIncomeCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(name = "Lương", type = TransactionType.INCOME.name, groupName = CategoryGroup.INCOME.name, iconName = "payments", colorHex = 0xFF4ADE80L, isDefault = true),
        CategoryEntity(name = "Thưởng", type = TransactionType.INCOME.name, groupName = CategoryGroup.INCOME.name, iconName = "emoji_events", colorHex = 0xFF22D3EEL, isDefault = true),
        CategoryEntity(name = "Kinh doanh", type = TransactionType.INCOME.name, groupName = CategoryGroup.INCOME.name, iconName = "storefront", colorHex = 0xFF34D399L, isDefault = true),
        CategoryEntity(name = "Làm thêm", type = TransactionType.INCOME.name, groupName = CategoryGroup.INCOME.name, iconName = "work", colorHex = 0xFFA3E635L, isDefault = true),
        CategoryEntity(name = "Được tặng", type = TransactionType.INCOME.name, groupName = CategoryGroup.INCOME.name, iconName = "redeem", colorHex = 0xFFFACC15L, isDefault = true),
        CategoryEntity(name = "Khác", type = TransactionType.INCOME.name, groupName = CategoryGroup.INCOME.name, iconName = "add_card", colorHex = 0xFF94A3B8L, isDefault = true)
    )

    fun seedInitialData(db: SupportSQLiteDatabase) {
        val now = DateUtils.nowMillis()
        val today = DateUtils.todayEpochDay()

        // Default Cash & Bank Account wallets
        db.execSQL(
            """
            INSERT INTO wallets (name, type, initialBalance, startDateEpochDay, note, colorHex, iconName, isArchived, createdAtMillis)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf<Any>(
                "Tiền mặt",
                WalletType.CASH.name,
                0L,
                today,
                "Ví tiền mặt mặc định",
                0xFF4ADE80L,
                "wallet",
                0,
                now
            )
        )
        db.execSQL(
            """
            INSERT INTO wallets (name, type, initialBalance, startDateEpochDay, note, colorHex, iconName, isArchived, createdAtMillis)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf<Any>(
                "Tài khoản",
                WalletType.BANK.name,
                0L,
                today,
                "Tài khoản ngân hàng mặc định",
                0xFF2866D9L,
                "wallet",
                0,
                now + 1
            )
        )

        val allCategories = defaultExpenseCategories() + defaultIncomeCategories()
        for (cat in allCategories) {
            db.execSQL(
                """
                INSERT INTO categories (name, type, groupName, iconName, colorHex, isDefault)
                VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any>(
                    cat.name,
                    cat.type,
                    cat.groupName,
                    cat.iconName,
                    cat.colorHex,
                    if (cat.isDefault) 1 else 0
                )
            )
        }
    }

    fun ensureDefaultBankWallet(db: SupportSQLiteDatabase) {
        db.query("SELECT COUNT(*) FROM wallets WHERE type = 'BANK' AND isArchived = 0").use { cursor ->
            if (cursor.moveToFirst() && cursor.getInt(0) == 0) {
                val now = DateUtils.nowMillis()
                val today = DateUtils.todayEpochDay()
                db.execSQL(
                    """
                    INSERT INTO wallets (name, type, initialBalance, startDateEpochDay, note, colorHex, iconName, isArchived, createdAtMillis)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf<Any>(
                        "Tài khoản",
                        WalletType.BANK.name,
                        0L,
                        today,
                        "Tài khoản ngân hàng mặc định",
                        0xFF2866D9L,
                        "wallet",
                        0,
                        now
                    )
                )
            }
        }
    }
}
