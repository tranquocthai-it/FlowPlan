# ADR 0004: Hợp đồng API v1 (router khai báo, DTO, OpenAPI, problem+json)

- **Ngày:** 2026-12-09
- **Trạng thái:** Đã chấp nhận (2026-12-09)

## Bối cảnh
Servlet trả thẳng model, định tuyến bằng so chuỗi `pathSegments`, lỗi có định dạng riêng, không có version.
Đổi một trường model có thể làm hỏng frontend mà không ai biết.

## Quyết định
- Tiền tố `/api/v1`; router khai báo `method + path → handler`.
- Request / response là `record` DTO riêng, ánh xạ từ / sang domain ở tầng `web`.
- Lỗi theo RFC 9457 `application/problem+json` (`type`, `title`, `status`, `detail`, `errors[]`, `requestId`).
- `openapi.yaml` là nguồn sự thật (đặt ở `src/main/resources` để đóng gói cùng app, 2026-12-10); test hợp đồng kiểm tra phản hồi khớp spec; Swagger UI tại `/docs`.
- API cũ chạy song song tới khi frontend chuyển hết, sau đó xóa theo quy trình xóa trong `CONTRIBUTING.md`.

## Hệ quả
Thêm một lớp ánh xạ DTO; đổi lại API ổn định, có tài liệu, và thay đổi phá vỡ được phát hiện trong CI.
