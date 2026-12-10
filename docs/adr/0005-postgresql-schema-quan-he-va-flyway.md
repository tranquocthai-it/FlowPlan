# ADR 0005: PostgreSQL với schema quan hệ và Flyway migration

- **Ngày:** 2026-12-09
- **Trạng thái:** Đã chấp nhận (2026-12-09)

## Bối cảnh
Bảng `fp_items` lưu cả sự kiện trong cột `payload` (JSON dạng chuỗi), tạo bảng bằng `CREATE TABLE IF NOT EXISTS`.
Mỗi lần đọc tải toàn bộ sự kiện của người dùng rồi lọc bằng Java; không có migration, không có khóa lạc quan.
Chế độ file JSON ghi không nguyên tử và chỉ an toàn trong một tiến trình.

## Quyết định
- Production chỉ dùng PostgreSQL. File JSON giữ cho dev và demo.
- Bảng `users`, `calendars`, `events` (cột thật: `start_date DATE`, `start_time TIME`, `end_*`, `recurrence`,
  `completed`, `version INT`), `event_occurrence_overrides`; index `(user_id, start_date)`.
- Flyway: `V1__baseline.sql`, `V2__migrate_payload.sql` (chuyển dữ liệu cũ, giữ cột `payload` thêm một bản phát hành).
- Cập nhật dùng khóa lạc quan theo `version`; thao tác nhiều bước chạy trong transaction.
- Test tích hợp bằng Testcontainers.

## Hệ quả
Truy vấn theo khoảng ngày nhanh và đúng, đổi schema có kiểm soát; cần Docker khi chạy test tích hợp.

## Ghi chú triển khai (2026-12-10, ARCH-09)
- Tên bảng giữ tiền tố `fp_`: `fp_events`, `fp_event_occurrence_overrides` (`override_type` = `completed` | `excluded`).
- Migration chuyển dữ liệu là `V3__RelationalEvents` (Java, đọc JSON bằng `JsonNode`), vì V2 đã dùng cho cột mới của
  `fp_users`. Bảng `fp_items` giữ nguyên một bản phát hành thay cho việc giữ cột `payload`.
- `guests`, `reminders` lưu dạng mảng JSON trong cột chữ: chưa có truy vấn nào lọc theo chúng.
- Vẫn chạy được trên MySQL (SQL chung); production dùng PostgreSQL như quyết định ở trên.
