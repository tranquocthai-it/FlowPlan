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

## Ghi chú thực hiện (ARCH-11, 2026-12-10)
- Phần 1: giao diện gọi `/api/v1`. Phần 2: Vite qua `frontend-maven-plugin`, mã nguồn ở `src/main/frontend`.
- Phần 3: `app/` (khởi động, điều phối), `features/{auth,calendar,assistant,focus}`, `shared/{api,ui}`, `shared/store.js`.
  Chế độ Tasks nằm trong `features/calendar/views.js` vì dùng chung bộ bung lịch, chưa tách thư mục riêng.
- Ranh giới import kiểm bằng ESLint `no-restricted-imports` thay vì chỉ quy ước.
- CSS tách thành các file theo khối trong `styles/` (giữ nguyên thứ tự cascade, `responsive.css` đứng sau), chưa
  chuyển về cạnh từng tính năng: nhiều quy tắc responsive ghi đè chéo nhiều khối, tách tiếp cần kiểm giao diện kỹ.
- JSDoc + `@ts-check` chưa bật; làm cùng việc chuyển dần sang TypeScript nếu cần.
