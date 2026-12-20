package com.mymoney.app.domain.model

enum class TransactionType {
    INCOME,
    EXPENSE
}

enum class IncomeStatus {
    UNPAID,
    PARTIALLY_PAID,
    PAID
}

enum class WalletType(val labelVi: String) {
    CASH("Tiền mặt"),
    BANK("Ngân hàng"),
    E_WALLET("Ví điện tử"),
    OTHER("Nguồn khác")
}

enum class CategoryGroup(val labelVi: String) {
    ESSENTIAL("Thiết yếu"),
    PERSONAL("Cá nhân & Giải trí"),
    GROWTH("Sức khỏe & Học tập"),
    OTHER("Khác"),
    INCOME("Thu nhập")
}

enum class RecurrenceFrequency(val labelVi: String) {
    DAILY("Hằng ngày"),
    WEEKLY("Hằng tuần"),
    MONTHLY("Hằng tháng"),
    YEARLY("Hằng năm"),
    CUSTOM_DAYS("Tùy chỉnh (ngày)")
}

enum class PendingStatus {
    PENDING,
    CONFIRMED,
    SKIPPED
}

enum class AuditActionType(val labelVi: String) {
    ADD_TX("Thêm giao dịch"),
    EDIT_TX("Sửa giao dịch"),
    DELETE_TX("Chuyển vào thùng rác"),
    RESTORE_TX("Khôi phục giao dịch"),
    PERMANENT_DELETE_TX("Xóa vĩnh viễn"),
    EDIT_INITIAL_BALANCE("Sửa số dư ban đầu"),
    TRANSFER("Chuyển tiền nội bộ"),
    INCOME_PAYMENT("Nhận thanh toán khoản thu"),
    RESTORE_BACKUP("Khôi phục dữ liệu")
}

enum class CalendarViewMode(val labelVi: String) {
    MONTH("Tháng"),
    WEEK("Tuần"),
    DAY("Ngày")
}

enum class StatsPeriod(val labelVi: String) {
    DAY("Ngày"),
    WEEK("Tuần"),
    MONTH("Tháng"),
    QUARTER("Quý"),
    YEAR("Năm"),
    CUSTOM("Tùy chọn")
}
