# KMH (MyMoney) — Ứng dụng Quản lý Thu Chi Cá nhân Offline

Ứng dụng Android quản lý thu chi & công việc cá nhân hoạt động **100% offline**, thiết kế Dark Mode tối giản lấy cảm hứng từ **Xiaomi Calendar** (HyperOS), xây dựng bằng **Kotlin + Jetpack Compose + Material 3 + Room Database**.

## Tải & cài đặt khi đổi điện thoại
1. Mở mục **Releases** ở cột bên phải của trang GitHub này (hoặc kéo xuống phần Releases trên điện thoại).
2. Tải file **`KMH-v1.0.0.apk`** về điện thoại Android (Android 10 / API 29 trở lên).
3. Chạm vào file `.apk` vừa tải → cho phép cài ứng dụng từ nguồn này → bấm **Cài đặt**.
4. Nếu có file sao lưu từ máy cũ (JSON/ZIP), vào **Cài đặt → Sao lưu & Khôi phục** để nhập lại toàn bộ dữ liệu.

## Tính năng chính
1. **Lịch thu chi (màn hình chính):**
   - Vuốt trái/phải đổi Tháng / Tuần / Ngày, quay nhanh về Hôm nay, đồng bộ ghi chú từ Lịch Xiaomi.
   - Bộ chọn **Thu / Chi / Thực tế**:
     - **Thu**: hiện tên công việc (xám = chưa về tiền, xanh = đã về tiền).
     - **Chi**: hiện tên khoản chi.
     - **Thực tế**: dòng xám = tổng có thể nhận (tính cả tiền chưa về) trừ chi; dòng xanh = thực nhận trừ chi.
   - Chạm ngày mở bảng chi tiết; kéo xuống cuối danh sách để xem tổng thu & tổng chi ngày đó.
2. **Nhập liệu siêu nhanh:**
   - Gợi ý số tiền thông minh (`2` → `20k`, `200k`, `2tr`; `18` → `18k`, `180k`, `1tr8`).
   - Gợi ý theo tên việc (tự điền giờ, tiền, nguồn tiền, danh mục của lần gần nhất).
   - Chọn khung giờ nhanh bằng lưới giờ `00–23` + khung giờ hay dùng 1 chạm + cộng thời lượng (`+1h`…`+8h`).
   - Nút **Đã nhận đủ** 1 chạm ngay trên thẻ việc chưa nhận & **Lặp lại việc** (ngày khác / hằng tuần).
3. **Tab Chờ tiền:**
   - Nhắc từng việc chưa điền tiền / chưa nhận tiền.
   - **Vuốt phải**: nhận đủ · **Vuốt trái**: để sau · **Chọn nhiều**: đánh dấu đã nhận đủ hàng loạt.
4. **Thống kê, Ví tiền, Danh mục, Ngân sách & Bảo mật:**
   - Tách rõ **Tiền mặt** và **Tài khoản**, chuyển tiền nội bộ nguyên tử, biểu đồ thống kê lấy trực tiếp từ Room.
   - Khóa PIN (PBKDF2) + sinh trắc học, Thùng rác khôi phục, Lịch sử thao tác, Xuất/Nhập JSON, CSV, PDF, ZIP.

## Tự build từ source code
1. Mở thư mục bằng **Android Studio** (JDK 17+).
2. Chạy unit test & build:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleRelease
   ```
3. Để ký bản Release bằng keystore riêng, tạo file `signing.properties` ở thư mục gốc (đã được `.gitignore`):
   ```properties
   storeFile=keystore/mymoney-release.jks
   storePassword=YOUR_PASSWORD
   keyAlias=YOUR_ALIAS
   keyPassword=YOUR_KEY_PASSWORD
   ```
   *(Hoặc truyền qua biến môi trường `MYMONEY_STORE_PASSWORD`, `MYMONEY_KEY_ALIAS`, `MYMONEY_KEY_PASSWORD`.)*
