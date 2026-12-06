# Ngày Yêu Lite

Ứng dụng đếm ngày yêu nhẹ cho Android: **không quảng cáo, không xin quyền nào, không dùng mạng**.

## Tính năng (v1.2)
- Giao diện **Material 3** tông hồng tình yêu, tự đổi sáng/tối theo hệ thống
- **Chuỗi lửa 🔥**: điểm danh mỗi ngày (trong app hoặc ngay trên widget), xem 7 ngày trong tuần, kỷ lục, mốc 3/7/14/30/50/100/365 ngày...
- **Lời chúc** hơn 180 câu (vi + en), đổi theo buổi trong ngày, thứ trong tuần, chuỗi 🔥, ngày lễ (Valentine, 8/3, 20/10, Giáng sinh, năm mới, Tết 2026-2035), sinh nhật, kỷ niệm tháng/năm, mốc 100/520/1314 ngày. Nút "Lời chúc khác" để đổi câu
- **7 widget**: Cặp đôi 4x2, Số ngày 2x2, Chuỗi lửa 4x2 (nút điểm danh một chạm), Lời chúc 4x2 (nút ↻), Mốc sắp tới 2x2 (vòng đếm ngược), Thanh gọn 4x1, Khung ảnh 4x3
- 3 kiểu nền widget (*Tuỳ chọn → Kiểu nền widget*): Pastel mềm, Hồng đậm, Ảnh nền. Pastel tự đổi màu theo chế độ tối
- Thêm widget thẳng từ app (*Tuỳ chọn → Thêm widget ra màn hình chính*)
- Ảnh đại diện, tên, giới tính, tuổi, cung hoàng đạo; nhật ký ngắn; khoá PIN; sao lưu/khôi phục JSON (kèm ảnh và chuỗi)
- Mặc định tiếng Việt, đổi sang English trong *Tuỳ chọn → Ngôn ngữ*

## Chữ ký cố định
Mọi bản build (máy bạn hay GitHub Actions) đều ký bằng `app/lovelite.jks`, nên APK mới **cài đè được** lên bản cũ mà không mất dữ liệu.
- **Giữ kỹ file `app/lovelite.jks`** (và mật khẩu trong `app/build.gradle.kts`). Mất khoá là không cập nhật đè được nữa.
- Repo công khai thì ai cũng thấy khoá này. Muốn riêng tư: đặt biến môi trường / GitHub Secrets `LOVELITE_KEYSTORE`, `LOVELITE_STORE_PASSWORD`, `LOVELITE_KEY_ALIAS`, `LOVELITE_KEY_PASSWORD`.
- Lần đầu chuyển sang khoá này, bản đã cài (ký bằng khoá debug cũ) phải gỡ ra cài lại. Hãy **Sao lưu** trong app trước.

## Build
GitHub Actions tự build khi push lên `main` (tab **Actions → Build APK → Artifacts**).
Hoặc cục bộ: `gradle :app:assembleRelease` (JDK 17, Android SDK 34).
Thư viện: AndroidX AppCompat + Material Components (R8 cắt gọn).
