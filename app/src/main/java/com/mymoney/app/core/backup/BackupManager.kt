package com.mymoney.app.core.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.data.local.MyMoneyDatabase
import com.mymoney.app.data.local.entity.AuditLogEntity
import com.mymoney.app.domain.model.AuditActionType
import com.mymoney.app.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val db: MyMoneyDatabase,
    private val onDataChanged: suspend () -> Unit = {}
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    suspend fun createBackupJsonString(includeReceipts: Boolean = true): String = withContext(Dispatchers.IO) {
        val receiptsMap = if (includeReceipts) collectReceiptsBase64() else emptyMap()
        val payload = MyMoneyBackupPayload(
            schemaVersion = MyMoneyBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = DateUtils.nowMillis(),
            wallets = db.walletDao().getAllWalletsOnce(),
            categories = db.categoryDao().getAllOnce(),
            transactions = db.transactionDao().getAllOnce(),
            incomePayments = db.transactionDao().getAllIncomePaymentsOnce(),
            walletTransfers = db.walletDao().getAllTransfersOnce(),
            budgets = db.budgetDao().getAllOnce(),
            recurringTransactions = db.recurringDao().getAllRulesOnce(),
            pendingRecurringItems = db.recurringDao().getAllPendingOnce(),
            auditLogs = db.auditLogDao().getAllOnce(),
            receiptAttachments = receiptsMap
        )
        val payloadJson = gson.toJson(payload)
        val envelope = MyMoneyBackupEnvelope(
            checksumSha256 = sha256(payloadJson),
            payload = payload
        )
        gson.toJson(envelope)
    }

    suspend fun exportJsonToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val json = createBackupJsonString(includeReceipts = true)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Không thể mở file đích để ghi")
        }
    }

    suspend fun exportCsvToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csv = buildCsvContent()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                // UTF-8 BOM for Vietnamese Excel compatibility
                out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                out.write(csv.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Không thể mở file CSV để ghi")
        }
    }

    suspend fun exportReceiptsZipToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val receiptsDir = File(context.filesDir, "receipts")
            val files = receiptsDir.listFiles()?.filter { it.isFile }.orEmpty()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    val jsonBytes = createBackupJsonString(includeReceipts = false).toByteArray(Charsets.UTF_8)
                    zip.putNextEntry(ZipEntry("mymoney_backup.json"))
                    zip.write(jsonBytes)
                    zip.closeEntry()

                    for (file in files) {
                        zip.putNextEntry(ZipEntry("receipts/${file.name}"))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            } ?: throw IllegalStateException("Không thể tạo file sao lưu ZIP")
            files.size
        }
    }

    suspend fun buildCsvContent(): String = withContext(Dispatchers.IO) {
        val transactions = db.transactionDao().getAllOnce().filter { !it.isDeleted }
        val categories = db.categoryDao().getAllOnce().associateBy { it.id }
        val wallets = db.walletDao().getAllWalletsOnce().associateBy { it.id }

        val sb = StringBuilder()
        sb.appendLine("ID,Ngày,Loại,Nội dung,Danh mục,Ví tiền,Dự kiến (VNĐ),Thực tế (VNĐ),Ghi chú")
        for (tx in transactions) {
            val typeLabel = if (tx.type == TransactionType.INCOME.name) "Thu" else "Chi"
            val catName = tx.categoryId?.let { categories[it]?.name } ?: "Khác"
            val walletName = tx.walletId?.let { wallets[it]?.name } ?: "Không gắn ví"
            val expected = tx.expectedAmount?.toString() ?: ""
            sb.appendLine(
                listOf(
                    tx.id.toString(),
                    DateUtils.formatDate(tx.dateEpochDay),
                    typeLabel,
                    escapeCsv(tx.title),
                    escapeCsv(catName),
                    escapeCsv(walletName),
                    expected,
                    tx.actualAmount.toString(),
                    escapeCsv(tx.note)
                ).joinToString(",")
            )
        }
        sb.toString()
    }

    fun validateBackupJson(jsonString: String): BackupValidationResult {
        if (jsonString.isBlank()) {
            return BackupValidationResult(isValid = false, errorMessage = "File sao lưu rỗng")
        }
        return try {
            val envelope = gson.fromJson(jsonString, MyMoneyBackupEnvelope::class.java)
                ?: return BackupValidationResult(isValid = false, errorMessage = "Cấu trúc JSON không hợp lệ")
            if (envelope.magic != MyMoneyBackupEnvelope.MAGIC_HEADER) {
                return BackupValidationResult(isValid = false, errorMessage = "File không đúng định dạng MyMoney")
            }
            if (envelope.schemaVersion > MyMoneyBackupPayload.CURRENT_SCHEMA_VERSION || envelope.schemaVersion < 1) {
                return BackupValidationResult(
                    isValid = false,
                    errorMessage = "Phiên bản dữ liệu (${envelope.schemaVersion}) không được hỗ trợ"
                )
            }
            @Suppress("SENSELESS_COMPARISON")
            if (envelope.payload == null || envelope.payload.wallets == null || envelope.payload.transactions == null) {
                return BackupValidationResult(isValid = false, errorMessage = "Thiếu dữ liệu bắt buộc trong file sao lưu")
            }
            val expectedChecksum = sha256(gson.toJson(envelope.payload))
            if (!expectedChecksum.equals(envelope.checksumSha256, ignoreCase = true)) {
                return BackupValidationResult(
                    isValid = false,
                    errorMessage = "Mã kiểm tra toàn vẹn (checksum) không khớp — file có thể đã bị hỏng hoặc chỉnh sửa"
                )
            }
            BackupValidationResult(
                isValid = true,
                schemaVersion = envelope.schemaVersion,
                exportedAtMillis = envelope.payload.exportedAtMillis,
                walletCount = envelope.payload.wallets.size,
                transactionCount = envelope.payload.transactions.size,
                categoryCount = envelope.payload.categories.size,
                envelope = envelope
            )
        } catch (e: Exception) {
            BackupValidationResult(
                isValid = false,
                errorMessage = "Không thể đọc file sao lưu: ${e.message ?: "Lỗi định dạng"}"
            )
        }
    }

    suspend fun readAndValidateBackupUri(uri: Uri): BackupValidationResult = withContext(Dispatchers.IO) {
        try {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: return@withContext BackupValidationResult(false, "Không thể mở file đã chọn")
            validateBackupJson(content)
        } catch (e: Exception) {
            BackupValidationResult(false, "Lỗi đọc file: ${e.message}")
        }
    }

    suspend fun restoreFromValidatedBackup(
        envelope: MyMoneyBackupEnvelope,
        autoSaveCurrentCopyFirst: Boolean = true
    ): Result<File?> = withContext(Dispatchers.IO) {
        runCatching {
            val safetyBackupFile = if (autoSaveCurrentCopyFirst) {
                val backupDir = File(context.filesDir, "auto_backups").apply { mkdirs() }
                val safetyFile = File(backupDir, "pre_restore_${DateUtils.nowMillis()}.json")
                safetyFile.writeText(createBackupJsonString(includeReceipts = false), Charsets.UTF_8)
                safetyFile
            } else {
                null
            }

            val payload = envelope.payload
            val now = DateUtils.nowMillis()
            db.withTransaction {
                // Clear child tables first, then parent tables
                db.recurringDao().deleteAllPending()
                db.recurringDao().deleteAllRules()
                db.budgetDao().deleteAll()
                db.walletDao().deleteAllTransfers()
                db.transactionDao().deleteAllIncomePayments()
                db.transactionDao().deleteAll()
                db.categoryDao().deleteAll()
                db.walletDao().deleteAll()
                db.auditLogDao().clearAll()

                payload.wallets.forEach { db.walletDao().insert(it) }
                db.categoryDao().insertAll(payload.categories)
                payload.transactions.forEach { db.transactionDao().insert(it) }
                payload.incomePayments.forEach { db.transactionDao().insertIncomePayment(it) }
                payload.walletTransfers.forEach { db.walletDao().insertTransfer(it) }
                payload.budgets.forEach { db.budgetDao().upsert(it) }
                payload.recurringTransactions.forEach { db.recurringDao().insertRule(it) }
                payload.pendingRecurringItems.forEach { db.recurringDao().insertPendingIgnore(it) }
                db.auditLogDao().insertAll(payload.auditLogs)
                db.auditLogDao().insert(
                    AuditLogEntity(
                        actionType = AuditActionType.RESTORE_BACKUP.name,
                        entitySummary = "Khôi phục dữ liệu sao lưu",
                        details = "${payload.wallets.size} ví • ${payload.transactions.size} giao dịch",
                        createdAtMillis = now
                    )
                )
            }
            restoreReceiptsBase64(payload.receiptAttachments)
            onDataChanged()
            safetyBackupFile
        }
    }

    private fun collectReceiptsBase64(): Map<String, String> {
        val dir = File(context.filesDir, "receipts")
        if (!dir.exists()) return emptyMap()
        val result = mutableMapOf<String, String>()
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.length() <= 2 * 1024 * 1024) {
                result[file.name] = Base64.getEncoder().encodeToString(file.readBytes())
            }
        }
        return result
    }

    private fun restoreReceiptsBase64(map: Map<String, String>) {
        if (map.isEmpty()) return
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        map.forEach { (name, base64) ->
            val safeName = File(name).name
            runCatching {
                val bytes = Base64.getDecoder().decode(base64)
                File(dir, safeName).writeBytes(bytes)
            }
        }
    }

    fun copyReceiptToInternalStorage(sourceUri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, "receipts").apply { mkdirs() }
            val dest = File(dir, "receipt_${DateUtils.nowMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        }.getOrNull()
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(text.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }
}
