# ADR 0002: Composition root và truyền phụ thuộc qua constructor

- **Ngày:** 2026-12-09
- **Trạng thái:** Đã chấp nhận (2026-12-09)

## Bối cảnh
Servlet tự lấy service qua `AppContext.getInstance()` (Service Locator, singleton tĩnh). Phụ thuộc bị ẩn,
khó test riêng từng phần, các bộ test dùng chung trạng thái tĩnh.

## Các lựa chọn
1. Giữ `AppContext` singleton.
2. Dùng thư viện DI (Guice, Dagger).
3. DI thủ công: một composition root (`Main`) tạo mọi đối tượng và truyền qua constructor.

## Quyết định
Chọn 3. Dự án nhỏ, đồ thị phụ thuộc đơn giản; DI thủ công rõ ràng, không cần thêm thư viện,
và phù hợp ADR 0001.

## Hệ quả
- Servlet / route nhận service qua constructor; test dựng được server với repository giả.
- `AppContext` bị xóa ở ARCH-12. ArchUnit cấm gọi `getInstance()` ngoài `Main`.
