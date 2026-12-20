package com.mymoney.app.domain.model

data class Wallet(
    val id: Long = 0,
    val name: String,
    val type: WalletType,
    val initialBalance: Long,
    val startDateEpochDay: Long,
    val note: String = "",
    val colorHex: Long = 0xFF2866D9L,
    val iconName: String = "wallet",
    val isArchived: Boolean = false,
    val createdAtMillis: Long = 0L
)

data class WalletWithBalance(
    val wallet: Wallet,
    val actualIncomeTotal: Long,
    val expenseTotal: Long,
    val transferInTotal: Long,
    val transferOutTotal: Long,
    val currentBalance: Long
)

data class Category(
    val id: Long = 0,
    val name: String,
    val type: TransactionType,
    val group: CategoryGroup = if (type == TransactionType.INCOME) CategoryGroup.INCOME else CategoryGroup.OTHER,
    val iconName: String = "category",
    val colorHex: Long = 0xFF2866D9L,
    val isDefault: Boolean = false
)

data class TransactionRecord(
    val id: Long = 0,
    val type: TransactionType,
    val title: String,
    val dateEpochDay: Long,
    val startTimeMinutes: Int? = null,
    val endTimeMinutes: Int? = null,
    val categoryId: Long?,
    val walletId: Long?,
    val expectedAmount: Long? = null,
    val actualAmount: Long,
    val note: String = "",
    val receiptUri: String? = null,
    val isDeleted: Boolean = false,
    val deletedAtMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val recurringRuleId: Long? = null
)

data class IncomePayment(
    val id: Long = 0,
    val transactionId: Long,
    val amount: Long,
    val paidAtEpochDay: Long,
    val paidAtMillis: Long,
    val walletId: Long?,
    val note: String = ""
)

data class WalletTransfer(
    val id: Long = 0,
    val fromWalletId: Long,
    val toWalletId: Long,
    val amount: Long,
    val dateEpochDay: Long,
    val note: String = "",
    val createdAtMillis: Long = 0L
)

data class Budget(
    val id: Long = 0,
    val name: String,
    val categoryId: Long? = null,
    val categoryGroup: CategoryGroup? = null,
    val yearMonth: String,
    val limitAmount: Long,
    val alert80Sent: Boolean = false,
    val alert100Sent: Boolean = false,
    val alertOverSent: Boolean = false,
    val createdAtMillis: Long = 0L
)

enum class BudgetAlertLevel {
    NORMAL,
    WARNING_80,
    REACHED_100,
    EXCEEDED
}

data class BudgetStatus(
    val budget: Budget,
    val spentAmount: Long,
    val remainingAmount: Long,
    val usagePercent: Int,
    val alertLevel: BudgetAlertLevel,
    val category: Category? = null
)

data class RecurringTransaction(
    val id: Long = 0,
    val type: TransactionType,
    val title: String,
    val amount: Long,
    val expectedAmount: Long? = null,
    val categoryId: Long?,
    val walletId: Long?,
    val frequency: RecurrenceFrequency,
    val intervalValue: Int = 1,
    val anchorDayOfMonth: Int = 1,
    val nextDueEpochDay: Long,
    val isActive: Boolean = true,
    val note: String = "",
    val createdAtMillis: Long = 0L
)

data class PendingRecurringItem(
    val id: Long = 0,
    val recurringRuleId: Long,
    val dueEpochDay: Long,
    val type: TransactionType,
    val title: String,
    val amount: Long,
    val expectedAmount: Long?,
    val categoryId: Long?,
    val walletId: Long?,
    val note: String,
    val status: PendingStatus,
    val createdAtMillis: Long
)

data class AuditLog(
    val id: Long = 0,
    val actionType: AuditActionType,
    val entitySummary: String,
    val details: String,
    val createdAtMillis: Long
)

data class CalendarNote(
    val id: Long = 0,
    val externalEventId: Long? = null,
    val title: String,
    val description: String = "",
    val dateEpochDay: Long,
    val startTimeMinutes: Int? = null,
    val endTimeMinutes: Int? = null,
    val timeLabel: String = "",
    val parsedAmount: Long? = null,
    val isDone: Boolean = false,
    val isDismissed: Boolean = false,
    val convertedTransactionId: Long? = null,
    val createdAtMillis: Long = 0L
)
