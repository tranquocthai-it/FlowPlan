# ADR 0006: Frontend dùng Vite, chia module theo tính năng, một store

- **Ngày:** 2026-12-09
- **Trạng thái:** Đã chấp nhận (2026-12-09)

## Bối cảnh
Không có bước build: phải sửa `?v=` bằng tay để phá cache, GSAP và font tải từ CDN. `app.js` khoảng 1.500 dòng
giữ toàn bộ state và gọi `renderAll()`; CSS khoảng 4.900 dòng; nhiều style inline trong JS.

## Các lựa chọn
1. Giữ JS thuần không build.
2. Chuyển sang framework (React / Vue).
3. Giữ JS thuần (không framework) nhưng thêm Vite, chia module, store nhỏ, kiểm tra kiểu bằng JSDoc + `@ts-check`.

## Quyết định
Chọn 3: được lợi ích build (hash, đóng gói, dev server) mà không viết lại giao diện. Cấu trúc
`src/features/{calendar,tasks,assistant,focus,auth}`, `src/shared/{api,store,ui}`; CSS theo tính năng với token biến.
Có thể chuyển dần sang TypeScript sau.

## Hệ quả
Cần Node khi build; Maven gọi Vite qua `frontend-maven-plugin` để giữ một lệnh build duy nhất.
