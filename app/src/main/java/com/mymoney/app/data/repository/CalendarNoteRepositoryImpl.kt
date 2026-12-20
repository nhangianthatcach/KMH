package com.mymoney.app.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.data.local.MyMoneyDatabase
import com.mymoney.app.data.local.entity.AuditLogEntity
import com.mymoney.app.data.local.entity.CalendarNoteEntity
import com.mymoney.app.data.local.entity.IncomePaymentEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.domain.calculator.CalendarNoteParser
import com.mymoney.app.domain.model.AuditActionType
import com.mymoney.app.domain.model.CalendarNote
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.domain.repository.CalendarNoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class CalendarNoteRepositoryImpl(
    private val context: Context,
    private val db: MyMoneyDatabase,
    private val onDataChanged: suspend () -> Unit = {}
) : CalendarNoteRepository {

    private val noteDao = db.calendarNoteDao()
    private val txDao = db.transactionDao()
    private val auditDao = db.auditLogDao()

    override fun observeNotes(): Flow<List<CalendarNote>> =
        noteDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun importDeviceCalendarEvents(autoCreateIncomeForAmounts: Boolean): Int =
        withContext(Dispatchers.IO) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CALENDAR
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                throw SecurityException("Chưa được cấp quyền đọc Lịch điện thoại (READ_CALENDAR)")
            }

            val projection = arrayOf(
                CalendarContract.Events._ID,
                CalendarContract.Events.TITLE,
                CalendarContract.Events.DESCRIPTION,
                CalendarContract.Events.DTSTART,
                CalendarContract.Events.DTEND,
                CalendarContract.Events.ALL_DAY,
                CalendarContract.Events.DELETED
            )

            val rawEvents = mutableListOf<CalendarNoteEntity>()
            val now = DateUtils.nowMillis()

            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                "${CalendarContract.Events.DELETED} = 0",
                null,
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events._ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.TITLE)
                val descIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DESCRIPTION)
                val startIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTEND)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.ALL_DAY)

                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(idIdx)
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isBlank()) continue
                    val desc = cursor.getString(descIdx)?.trim().orEmpty()
                    val dtStart = cursor.getLong(startIdx)
                    val dtEnd = if (cursor.isNull(endIdx)) null else cursor.getLong(endIdx)
                    val allDay = cursor.getInt(allDayIdx) == 1
                    val timing = CalendarNoteParser.eventToTiming(dtStart, dtEnd, allDay)
                    val parsedAmount = CalendarNoteParser.parseAmountFromNote(title, desc)
                    val isDone = CalendarNoteParser.isDoneEvent(title, desc)

                    rawEvents.add(
                        CalendarNoteEntity(
                            externalEventId = eventId,
                            title = title,
                            description = desc,
                            dateEpochDay = timing.epochDay,
                            startTimeMinutes = timing.startTimeMinutes,
                            endTimeMinutes = timing.endTimeMinutes,
                            timeLabel = timing.timeLabel,
                            parsedAmount = parsedAmount,
                            isDone = isDone,
                            isDismissed = false,
                            convertedTransactionId = null,
                            createdAtMillis = now
                        )
                    )
                }
            }

            var importedCount = 0
            db.withTransaction {
                val defaultWalletId = db.walletDao().getAllWalletsOnce().firstOrNull()?.id
                val incomeOtherCatId = db.categoryDao().getAllOnce()
                    .firstOrNull { it.type == TransactionType.INCOME.name && it.name == "Khác" }?.id

                for (note in rawEvents) {
                    val extId = note.externalEventId
                    val existing = if (extId != null) noteDao.getByExternalId(extId) else null
                    if (existing != null && extId != null) {
                        // Refresh start/end time & title for existing synced events without overwriting converted status
                        noteDao.updateByExternalId(
                            externalId = extId,
                            title = note.title,
                            description = note.description,
                            dateEpochDay = note.dateEpochDay,
                            startTimeMinutes = note.startTimeMinutes,
                            endTimeMinutes = note.endTimeMinutes,
                            timeLabel = note.timeLabel,
                            parsedAmount = note.parsedAmount,
                            isDone = note.isDone
                        )
                        continue
                    }

                    val insertedNoteId = noteDao.insertIgnore(note)
                    if (insertedNoteId > 0L) {
                        importedCount++
                        if (autoCreateIncomeForAmounts && note.parsedAmount != null && note.parsedAmount > 0L) {
                            val actual = if (note.isDone) note.parsedAmount else 0L
                            val txId = txDao.insert(
                                TransactionEntity(
                                    type = TransactionType.INCOME.name,
                                    title = note.title,
                                    dateEpochDay = note.dateEpochDay,
                                    startTimeMinutes = note.startTimeMinutes,
                                    endTimeMinutes = note.endTimeMinutes,
                                    categoryId = incomeOtherCatId,
                                    walletId = defaultWalletId,
                                    expectedAmount = note.parsedAmount,
                                    actualAmount = actual,
                                    note = buildString {
                                        append("Từ Lịch")
                                        if (note.timeLabel.isNotBlank()) append(" (${note.timeLabel})")
                                        if (note.description.isNotBlank()) append(" • ${note.description}")
                                    },
                                    receiptUri = null,
                                    isDeleted = false,
                                    deletedAtMillis = null,
                                    createdAtMillis = now,
                                    updatedAtMillis = now,
                                    recurringRuleId = null
                                )
                            )
                            if (actual > 0L) {
                                txDao.insertIncomePayment(
                                    IncomePaymentEntity(
                                        transactionId = txId,
                                        amount = actual,
                                        paidAtEpochDay = note.dateEpochDay,
                                        paidAtMillis = now,
                                        walletId = defaultWalletId,
                                        note = "Đồng bộ từ Lịch (Done)"
                                    )
                                )
                            }
                            noteDao.markConverted(insertedNoteId, txId)
                        }
                    }
                }
                if (importedCount > 0) {
                    auditDao.insert(
                        AuditLogEntity(
                            actionType = AuditActionType.ADD_TX.name,
                            entitySummary = "Đồng bộ Lịch điện thoại",
                            details = "Đã nhập $importedCount ghi chú/sự kiện từ Lịch Xiaomi",
                            createdAtMillis = now
                        )
                    )
                }
            }
            if (importedCount > 0) onDataChanged()
            importedCount
        }

    override suspend fun addNote(
        title: String,
        description: String,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?
    ): Long {
        require(title.isNotBlank()) { "Vui lòng nhập nội dung ghi chú" }
        val now = DateUtils.nowMillis()
        return noteDao.insertIgnore(
            CalendarNoteEntity(
                externalEventId = null,
                title = title.trim(),
                description = description.trim(),
                dateEpochDay = dateEpochDay,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                timeLabel = DateUtils.formatTimeRange(startTimeMinutes, endTimeMinutes),
                parsedAmount = CalendarNoteParser.parseAmountFromNote(title, description),
                isDone = CalendarNoteParser.isDoneEvent(title, description),
                isDismissed = false,
                convertedTransactionId = null,
                createdAtMillis = now
            )
        )
    }

    override suspend fun dismissNote(noteId: Long) {
        noteDao.markDismissed(noteId)
    }

    override suspend fun deleteNote(id: Long) {
        noteDao.deleteById(id)
    }

    override suspend fun markConverted(noteId: Long, transactionId: Long) {
        noteDao.markConverted(noteId, transactionId)
    }
}
