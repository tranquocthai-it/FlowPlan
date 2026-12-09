# ADR 0001: Dùng Servlet thuần và Tomcat nhúng thay vì Spring Boot

- **Ngày:** 2026-12-09
- **Trạng thái:** Đã chấp nhận

## Bối cảnh
FlowPlan là dự án cá nhân, một tiến trình phục vụ cả giao diện tĩnh và REST API.
Cần build nhẹ, khởi động nhanh trên Render gói miễn phí, và thể hiện hiểu biết nền tảng Java web.

## Các lựa chọn
1. Spring Boot: hệ sinh thái lớn, DI, validation, security có sẵn; nặng hơn, nhiều "phép màu".
2. Jakarta Servlet 6 + Embedded Tomcat 10.1, DI thủ công qua `AppContext`.

## Quyết định
Chọn lựa chọn 2. Mã nguồn hiện tại đã theo hướng này; chuyển đổi sẽ là viết lại lớn mà chưa có
bộ test bảo vệ đủ dày.

## Hệ quả
- Tự viết router, xử lý lỗi, validation, cấu hình; cần giữ kỷ luật phân tầng (xem `docs/ARCHITECTURE.md`).
- Có thể xem xét lại khi đã có test tích hợp API đầy đủ (giai đoạn 3).
