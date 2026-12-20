package com.mymoney.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mymoney.app.domain.model.*

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val initialBalance: Long,
    val startDateEpochDay: Long,
    val note: String,
    val colorHex: Long,
    val iconName: String,
    val isArchived: Boolean,
    val createdAtMillis: Long
) {
    fun toDomain() = Wallet(
        id = id,
        name = name,
        type = runCatching { WalletType.valueOf(type) }.getOrDefault(WalletType.OTHER),
        initialBalance = initialBalance,
        startDateEpochDay = startDateEpochDay,
        note = note,
        colorHex = colorHex,
        iconName = iconName,
        isArchived = isArchived,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(w: Wallet) = WalletEntity(
            id = w.id,
            name = w.name,
            type = w.type.name,
            initialBalance = w.initialBalance,
            startDateEpochDay = w.startDateEpochDay,
            note = w.note,
            colorHex = w.colorHex,
            iconName = w.iconName,
            isArchived = w.isArchived,
            createdAtMillis = w.createdAtMillis
        )
    }
}

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val groupName: String,
    val iconName: String,
    val colorHex: Long,
    val isDefault: Boolean
) {
    fun toDomain(): Category {
        val txType = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE)
        val grp = runCatching { CategoryGroup.valueOf(groupName) }.getOrDefault(
            if (txType == TransactionType.INCOME) CategoryGroup.INCOME else CategoryGroup.OTHER
        )
        return Category(
            id = id,
            name = name,
            type = txType,
            group = grp,
            iconName = iconName,
            colorHex = colorHex,
            isDefault = isDefault
        )
    }

    companion object {
        fun fromDomain(c: Category) = CategoryEntity(
            id = c.id,
            name = c.name,
            type = c.type.name,
            groupName = c.group.name,
            iconName = c.iconName,
            colorHex = c.colorHex,
            isDefault = c.isDefault
        )
    }
}

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("dateEpochDay"),
        Index("type"),
        Index("categoryId"),
        Index("walletId"),
        Index("isDeleted")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val dateEpochDay: Long,
    val startTimeMinutes: Int? = null,
    val endTimeMinutes: Int? = null,
    val categoryId: Long?,
    val walletId: Long?,
    val expectedAmount: Long?,
    val actualAmount: Long,
    val note: String,
    val receiptUri: String?,
    val isDeleted: Boolean,
    val deletedAtMillis: Long?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val recurringRuleId: Long?
) {
    fun toDomain() = TransactionRecord(
        id = id,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
        title = title,
        dateEpochDay = dateEpochDay,
        startTimeMinutes = startTimeMinutes,
        endTimeMinutes = endTimeMinutes,
        categoryId = categoryId,
        walletId = walletId,
        expectedAmount = expectedAmount,
        actualAmount = actualAmount,
        note = note,
        receiptUri = receiptUri,
        isDeleted = isDeleted,
        deletedAtMillis = deletedAtMillis,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        recurringRuleId = recurringRuleId
    )

    companion object {
        fun fromDomain(t: TransactionRecord) = TransactionEntity(
            id = t.id,
            type = t.type.name,
            title = t.title,
            dateEpochDay = t.dateEpochDay,
            startTimeMinutes = t.startTimeMinutes,
            endTimeMinutes = t.endTimeMinutes,
            categoryId = t.categoryId,
            walletId = t.walletId,
            expectedAmount = t.expectedAmount,
            actualAmount = t.actualAmount,
            note = t.note,
            receiptUri = t.receiptUri,
            isDeleted = t.isDeleted,
            deletedAtMillis = t.deletedAtMillis,
            createdAtMillis = t.createdAtMillis,
            updatedAtMillis = t.updatedAtMillis,
            recurringRuleId = t.recurringRuleId
        )
    }
}

@Entity(
    tableName = "income_payments",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("transactionId"), Index("walletId")]
)
data class IncomePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val amount: Long,
    val paidAtEpochDay: Long,
    val paidAtMillis: Long,
    val walletId: Long?,
    val note: String
) {
    fun toDomain() = IncomePayment(
        id = id,
        transactionId = transactionId,
        amount = amount,
        paidAtEpochDay = paidAtEpochDay,
        paidAtMillis = paidAtMillis,
        walletId = walletId,
        note = note
    )

    companion object {
        fun fromDomain(p: IncomePayment) = IncomePaymentEntity(
            id = p.id,
            transactionId = p.transactionId,
            amount = p.amount,
            paidAtEpochDay = p.paidAtEpochDay,
            paidAtMillis = p.paidAtMillis,
            walletId = p.walletId,
            note = p.note
        )
    }
}

@Entity(
    tableName = "wallet_transfers",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromWalletId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["toWalletId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("fromWalletId"), Index("toWalletId"), Index("dateEpochDay")]
)
data class WalletTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromWalletId: Long,
    val toWalletId: Long,
    val amount: Long,
    val dateEpochDay: Long,
    val note: String,
    val createdAtMillis: Long
) {
    fun toDomain() = WalletTransfer(
        id = id,
        fromWalletId = fromWalletId,
        toWalletId = toWalletId,
        amount = amount,
        dateEpochDay = dateEpochDay,
        note = note,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(t: WalletTransfer) = WalletTransferEntity(
            id = t.id,
            fromWalletId = t.fromWalletId,
            toWalletId = t.toWalletId,
            amount = t.amount,
            dateEpochDay = t.dateEpochDay,
            note = t.note,
            createdAtMillis = t.createdAtMillis
        )
    }
}

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("yearMonth"), Index("categoryId")]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long?,
    val categoryGroup: String?,
    val yearMonth: String,
    val limitAmount: Long,
    val alert80Sent: Boolean,
    val alert100Sent: Boolean,
    val alertOverSent: Boolean,
    val createdAtMillis: Long
) {
    fun toDomain() = Budget(
        id = id,
        name = name,
        categoryId = categoryId,
        categoryGroup = categoryGroup?.let { runCatching { CategoryGroup.valueOf(it) }.getOrNull() },
        yearMonth = yearMonth,
        limitAmount = limitAmount,
        alert80Sent = alert80Sent,
        alert100Sent = alert100Sent,
        alertOverSent = alertOverSent,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(b: Budget) = BudgetEntity(
            id = b.id,
            name = b.name,
            categoryId = b.categoryId,
            categoryGroup = b.categoryGroup?.name,
            yearMonth = b.yearMonth,
            limitAmount = b.limitAmount,
            alert80Sent = b.alert80Sent,
            alert100Sent = b.alert100Sent,
            alertOverSent = b.alertOverSent,
            createdAtMillis = b.createdAtMillis
        )
    }
}

@Entity(tableName = "recurring_transactions")
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val amount: Long,
    val expectedAmount: Long?,
    val categoryId: Long?,
    val walletId: Long?,
    val frequency: String,
    val intervalValue: Int,
    val anchorDayOfMonth: Int,
    val nextDueEpochDay: Long,
    val isActive: Boolean,
    val note: String,
    val createdAtMillis: Long
) {
    fun toDomain() = RecurringTransaction(
        id = id,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
        title = title,
        amount = amount,
        expectedAmount = expectedAmount,
        categoryId = categoryId,
        walletId = walletId,
        frequency = runCatching { RecurrenceFrequency.valueOf(frequency) }.getOrDefault(RecurrenceFrequency.MONTHLY),
        intervalValue = intervalValue,
        anchorDayOfMonth = anchorDayOfMonth,
        nextDueEpochDay = nextDueEpochDay,
        isActive = isActive,
        note = note,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(r: RecurringTransaction) = RecurringTransactionEntity(
            id = r.id,
            type = r.type.name,
            title = r.title,
            amount = r.amount,
            expectedAmount = r.expectedAmount,
            categoryId = r.categoryId,
            walletId = r.walletId,
            frequency = r.frequency.name,
            intervalValue = r.intervalValue,
            anchorDayOfMonth = r.anchorDayOfMonth,
            nextDueEpochDay = r.nextDueEpochDay,
            isActive = r.isActive,
            note = r.note,
            createdAtMillis = r.createdAtMillis
        )
    }
}

@Entity(
    tableName = "pending_recurring_items",
    indices = [Index(value = ["recurringRuleId", "dueEpochDay"], unique = true)]
)
data class PendingRecurringEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recurringRuleId: Long,
    val dueEpochDay: Long,
    val type: String,
    val title: String,
    val amount: Long,
    val expectedAmount: Long?,
    val categoryId: Long?,
    val walletId: Long?,
    val note: String,
    val status: String,
    val createdAtMillis: Long
) {
    fun toDomain() = PendingRecurringItem(
        id = id,
        recurringRuleId = recurringRuleId,
        dueEpochDay = dueEpochDay,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
        title = title,
        amount = amount,
        expectedAmount = expectedAmount,
        categoryId = categoryId,
        walletId = walletId,
        note = note,
        status = runCatching { PendingStatus.valueOf(status) }.getOrDefault(PendingStatus.PENDING),
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(p: PendingRecurringItem) = PendingRecurringEntity(
            id = p.id,
            recurringRuleId = p.recurringRuleId,
            dueEpochDay = p.dueEpochDay,
            type = p.type.name,
            title = p.title,
            amount = p.amount,
            expectedAmount = p.expectedAmount,
            categoryId = p.categoryId,
            walletId = p.walletId,
            note = p.note,
            status = p.status.name,
            createdAtMillis = p.createdAtMillis
        )
    }
}

@Entity(tableName = "audit_logs", indices = [Index("createdAtMillis")])
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionType: String,
    val entitySummary: String,
    val details: String,
    val createdAtMillis: Long
) {
    fun toDomain() = AuditLog(
        id = id,
        actionType = runCatching { AuditActionType.valueOf(actionType) }.getOrDefault(AuditActionType.EDIT_TX),
        entitySummary = entitySummary,
        details = details,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(a: AuditLog) = AuditLogEntity(
            id = a.id,
            actionType = a.actionType.name,
            entitySummary = a.entitySummary,
            details = a.details,
            createdAtMillis = a.createdAtMillis
        )
    }
}

@Entity(
    tableName = "calendar_notes",
    indices = [
        Index(value = ["externalEventId"], unique = true),
        Index(value = ["dateEpochDay"])
    ]
)
data class CalendarNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val externalEventId: Long?,
    val title: String,
    val description: String,
    val dateEpochDay: Long,
    val startTimeMinutes: Int? = null,
    val endTimeMinutes: Int? = null,
    val timeLabel: String,
    val parsedAmount: Long?,
    val isDone: Boolean,
    val isDismissed: Boolean = false,
    val convertedTransactionId: Long?,
    val createdAtMillis: Long
) {
    fun toDomain() = CalendarNote(
        id = id,
        externalEventId = externalEventId,
        title = title,
        description = description,
        dateEpochDay = dateEpochDay,
        startTimeMinutes = startTimeMinutes,
        endTimeMinutes = endTimeMinutes,
        timeLabel = timeLabel,
        parsedAmount = parsedAmount,
        isDone = isDone,
        isDismissed = isDismissed,
        convertedTransactionId = convertedTransactionId,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(n: CalendarNote) = CalendarNoteEntity(
            id = n.id,
            externalEventId = n.externalEventId,
            title = n.title,
            description = n.description,
            dateEpochDay = n.dateEpochDay,
            startTimeMinutes = n.startTimeMinutes,
            endTimeMinutes = n.endTimeMinutes,
            timeLabel = n.timeLabel,
            parsedAmount = n.parsedAmount,
            isDone = n.isDone,
            isDismissed = n.isDismissed,
            convertedTransactionId = n.convertedTransactionId,
            createdAtMillis = n.createdAtMillis
        )
    }
}
