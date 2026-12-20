package com.mymoney.app.core.backup

import com.google.gson.GsonBuilder
import com.mymoney.app.data.local.entity.CategoryEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.data.local.entity.WalletEntity
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.domain.model.WalletType
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest

class BackupValidationTest {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    private fun buildValidBackupJson(): String {
        val payload = MyMoneyBackupPayload(
            schemaVersion = 1,
            exportedAtMillis = 1797193985000L,
            wallets = listOf(
                WalletEntity(1L, "Tiền mặt", WalletType.CASH.name, 2_000_000L, 21166L, "", 0xFF2866D9L, "wallet", false, 1L)
            ),
            categories = listOf(
                CategoryEntity(1L, "Ăn uống", TransactionType.EXPENSE.name, "ESSENTIAL", "restaurant", 0xFFFB7185L, true)
            ),
            transactions = listOf(
                TransactionEntity(
                    id = 1L,
                    type = TransactionType.EXPENSE.name,
                    title = "Ăn sáng",
                    dateEpochDay = 21166L,
                    startTimeMinutes = 7 * 60,
                    endTimeMinutes = 7 * 60 + 30,
                    categoryId = 1L,
                    walletId = 1L,
                    expectedAmount = null,
                    actualAmount = 30_000L,
                    note = "",
                    receiptUri = null,
                    isDeleted = false,
                    deletedAtMillis = null,
                    createdAtMillis = 1L,
                    updatedAtMillis = 1L,
                    recurringRuleId = null
                )
            ),
            incomePayments = emptyList(),
            walletTransfers = emptyList(),
            budgets = emptyList(),
            recurringTransactions = emptyList(),
            pendingRecurringItems = emptyList(),
            auditLogs = emptyList()
        )
        val payloadJson = gson.toJson(payload)
        val digest = MessageDigest.getInstance("SHA-256").digest(payloadJson.toByteArray(Charsets.UTF_8))
        val checksum = digest.joinToString("") { "%02x".format(it) }
        return gson.toJson(MyMoneyBackupEnvelope(checksumSha256 = checksum, payload = payload))
    }

    private fun validateStandalone(json: String): BackupValidationResult {
        if (json.isBlank()) return BackupValidationResult(false, "File sao lưu rỗng")
        return try {
            val env = gson.fromJson(json, MyMoneyBackupEnvelope::class.java)
                ?: return BackupValidationResult(false, "Cấu trúc JSON không hợp lệ")
            if (env.magic != MyMoneyBackupEnvelope.MAGIC_HEADER) {
                return BackupValidationResult(false, "Sai định dạng MyMoney")
            }
            if (env.schemaVersion != 1) {
                return BackupValidationResult(false, "Phiên bản không hỗ trợ")
            }
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(gson.toJson(env.payload).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            if (!digest.equals(env.checksumSha256, ignoreCase = true)) {
                return BackupValidationResult(false, "Checksum không khớp")
            }
            BackupValidationResult(
                isValid = true,
                schemaVersion = env.schemaVersion,
                exportedAtMillis = env.payload.exportedAtMillis,
                walletCount = env.payload.wallets.size,
                transactionCount = env.payload.transactions.size,
                categoryCount = env.payload.categories.size,
                envelope = env
            )
        } catch (e: Exception) {
            BackupValidationResult(false, e.message)
        }
    }

    @Test
    fun `valid backup json passes validation and preserves roundtrip counts`() {
        val json = buildValidBackupJson()
        val result = validateStandalone(json)
        assertTrue(result.isValid)
        assertEquals(1, result.walletCount)
        assertEquals(1, result.transactionCount)
        assertEquals(1, result.categoryCount)
        assertEquals(30_000L, result.envelope?.payload?.transactions?.first()?.actualAmount)
    }

    @Test
    fun `corrupted or tampered backup json is rejected safely`() {
        assertFalse(validateStandalone("").isValid)
        assertFalse(validateStandalone("{invalid json").isValid)

        val valid = buildValidBackupJson()
        // Tamper amount from 30000 to 99999 without updating SHA-256 checksum
        val tampered = valid.replace("30000", "99999")
        val tamperedRes = validateStandalone(tampered)
        assertFalse(tamperedRes.isValid)
        assertEquals("Checksum không khớp", tamperedRes.errorMessage)

        // Unsupported version
        val badHeader = valid.replace("MYMONEY_BACKUP_V1", "UNKNOWN_APP")
        assertFalse(validateStandalone(badHeader).isValid)
    }
}
