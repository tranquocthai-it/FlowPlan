# ADR 0007: Logging và khả năng quan sát

- **Ngày:** 2026-12-09
- **Trạng thái:** Đã chấp nhận (2026-12-09)

## Bối cảnh
Log dùng `java.util.logging` thô, không gắn được log với request; lỗi 500 trả nguyên message nội bộ cho trình duyệt.

## Quyết định
- SLF4J + Logback; log dạng chữ khi dev, JSON khi prod.
- Filter `RequestId` gắn `requestId` vào MDC và header `X-Request-Id`; phản hồi lỗi chứa `requestId`, không chứa chi tiết nội bộ.
- Không log mật khẩu, token, nội dung sự kiện.
- `/health/live` (tiến trình sống) và `/health/ready` (kiểm tra DB); Sentry cho lỗi backend và frontend.

## Hệ quả
Tra một lỗi người dùng báo bằng `requestId`; thêm 2 thư viện nhỏ.
