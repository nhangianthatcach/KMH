package com.mymoney.app.core.backup

import com.mymoney.app.data.local.entity.*

data class MyMoneyBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appVersion: String = "1.0.0",
    val exportedAtMillis: Long,
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val incomePayments: List<IncomePaymentEntity>,
    val walletTransfers: List<WalletTransferEntity>,
    val budgets: List<BudgetEntity>,
    val recurringTransactions: List<RecurringTransactionEntity>,
    val pendingRecurringItems: List<PendingRecurringEntity>,
    val auditLogs: List<AuditLogEntity>,
    val receiptAttachments: Map<String, String> = emptyMap()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class MyMoneyBackupEnvelope(
    val magic: String = MAGIC_HEADER,
    val schemaVersion: Int = MyMoneyBackupPayload.CURRENT_SCHEMA_VERSION,
    val checksumSha256: String,
    val payload: MyMoneyBackupPayload
) {
    companion object {
        const val MAGIC_HEADER = "MYMONEY_BACKUP_V1"
    }
}

data class BackupValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val schemaVersion: Int = 0,
    val exportedAtMillis: Long = 0L,
    val walletCount: Int = 0,
    val transactionCount: Int = 0,
    val categoryCount: Int = 0,
    val envelope: MyMoneyBackupEnvelope? = null
)
