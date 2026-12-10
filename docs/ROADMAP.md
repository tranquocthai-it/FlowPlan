# FlowPlan Studio — Danh sách cần sửa & Lộ trình nâng cấp

> File tổng hợp mọi lỗi, việc cần sửa, nâng cấp kỹ thuật và tính năng mới.
> Đánh dấu `[x]` khi xong, ghi commit / ngày vào cột **Ghi chú**.
>
> Lập ngày: 2026-12-08 · Cập nhật: 2026-12-09 (kết quả đánh giá dự án) · Nguồn: chạy thử thực tế trên localhost + đọc code.

## Cách dùng

- **Mã mục**: `BUG-xx` lỗi · `UI-xx` giao diện · `SEC-xx` bảo mật / dữ liệu · `TECH-xx` kỹ thuật · `ARCH-xx` kiến trúc · `TEST-xx` kiểm thử · `FEAT-xx` tính năng mới.
- **Ưu tiên**: 🔴 P0 làm ngay · 🟠 P1 nên làm sớm · 🟡 P2 khi có thời gian · ⚪ P3 ý tưởng.
- **Công sức**: S (< 1 giờ) · M (nửa ngày) · L (1–3 ngày) · XL (> 3 ngày).
- Mỗi mục còn mở có một GitHub Issue (cột **Issue**), gắn nhãn loại / ưu tiên / công sức và milestone theo giai đoạn. PR sửa ghi `Closes #<số>`.
- Khi sửa xong: đánh `[x]`, điền ghi chú, chạy `./mvnw verify -Dheadless=true`.
- Số dòng trong liên kết **Vị trí** có thể lệch sau lần định dạng lại code (2026-12-09); tìm theo tên hàm.

## Bảng tổng quan

| Mã | Ưu tiên | Công sức | Tiêu đề | Trạng thái | Issue |
|---|---|---|---|---|---|
| BUG-01 | 🔴 P0 | S | "Thứ X" trong Gõ nhanh tính sai mốc ngày | ✅ | #18 |
| SEC-01 | 🔴 P0 | M | Mất dữ liệu khi deploy Render free không có DB | ✅ | #19 |
| SEC-02 | 🔴 P0 | S | Ghi file JSON không nguyên tử, dễ hỏng file | ✅ | #20 |
| BUG-02 | 🟠 P1 | S | Gõ nhanh luôn chọn "Lịch cá nhân" | ✅ | #21 |
| BUG-03 | 🟠 P1 | S | Mô tả tự sinh làm rối thẻ sự kiện | ✅ | #22 |
| BUG-04 | 🟠 P1 | S | Dropdown chọn lịch che chip lặp lại | ✅ | #23 |
| UI-01 | 🟠 P1 | M | Lịch tuần trên điện thoại quá chật | ⬜ | #24 |
| SEC-03 | 🟠 P1 | M | Chưa giới hạn số lần đăng nhập sai | ✅ | #25 |
| TECH-01 | 🟠 P1 | M | Cache-busting `?v=` sửa tay, dễ quên | ✅ | #26 |
| TEST-01 | 🟠 P1 | M | Thiếu unit test cho bộ phân tích tiếng Việt | ✅ | #27 |
| TEST-02 | 🟠 P1 | S | Chưa có CI chạy test tự động | ✅ | — |
| SEC-06 | 🟠 P1 | S | `/api/auth/me` luôn gia hạn cookie 90 ngày, bỏ qua lựa chọn "Ghi nhớ" | ✅ | #28 |
| SEC-07 | 🟠 P1 | M | Không thu hồi được phiên đăng nhập (đổi mật khẩu, đăng xuất mọi nơi) | ✅ | #29 |
| SEC-08 | 🟠 P1 | S | Lỗi 500 trả nguyên `ex.getMessage()` cho client | ✅ | #30 |
| BUG-05 | 🟠 P1 | S | Server lấy ngày theo múi giờ máy chủ (UTC trên Render) | ✅ | #31 |
| UI-02 | 🟡 P2 | S | Màu "Lịch cá nhân" trùng màu chủ đạo | ⬜ | #32 |
| UI-03 | 🟡 P2 | M | Sự kiện lặp mỗi ngày lấp đầy chế độ Tháng | ⬜ | #33 |
| UI-04 | 🟡 P2 | M | Ô "Thêm ảnh góc riêng" chiếm chỗ, ít giá trị | ⬜ | #34 |
| SEC-04 | 🟡 P2 | S | CORS mở cho mọi nguồn (`*`) | ⬜ | #35 |
| SEC-05 | 🟡 P2 | M | Chưa có quên mật khẩu | ⬜ | #36 |
| SEC-09 | 🟡 P2 | S | Khóa ký token suy ra từ `DATABASE_URL` khi thiếu `AUTH_SECRET` | ✅ | #62 |
| TECH-04 | 🟡 P2 | M | Ảnh góc riêng lưu base64 (tới 1,5 MB) trong bản ghi người dùng | ⬜ | #37 |
| TECH-02 | 🟡 P2 | M | Media Focus Room tải trực tiếp từ mixkit | ⬜ | #38 |
| TECH-03 | 🟡 P2 | L | File quá lớn, style inline trong JS | ✅ | #39 |
| ARCH-01 | 🟠 P1 | M | `AppConfig` kiểu chặt + `Clock` truyền vào | ✅ | #40 |
| ARCH-02 | 🟠 P1 | M | Composition root, DI qua constructor, bỏ `AppContext.getInstance()` | ✅ | #41 |
| ARCH-03 | 🟠 P1 | S | ArchUnit kiểm tra luật phân tầng | ✅ | #42 |
| ARCH-04 | 🟠 P1 | M | SLF4J + Logback, `requestId`, lỗi `problem+json` | ✅ | #43 |
| ARCH-05 | 🟠 P1 | L | Router khai báo + DTO + `/api/v1` + OpenAPI | ✅ | #44 |
| ARCH-06 | 🟡 P2 | L | Chia gói theo tính năng | ✅ | #45 |
| ARCH-07 | 🟡 P2 | M | Tách `SmartSchedulerService` (parser / insights / slots) | ✅ | #46 |
| ARCH-08 | 🟡 P2 | L | Mô hình miền có kiểu (`LocalDate`, `TimeRange`, `zoneId`) | ✅ | #47 |
| ARCH-09 | 🟡 P2 | L | Flyway + schema quan hệ + migrate dữ liệu | ✅ | #48 |
| ARCH-10 | 🟠 P1 | M | Filter bảo mật: xác thực, rate limit, headers, `tokenVersion` | ✅ | #49 |
| ARCH-11 | 🟡 P2 | XL | Frontend: Vite + module + store, gọi `/api/v1` | ✅ | #50 |
| ARCH-12 | 🟡 P2 | S | Xóa API cũ và `AppContext`, cập nhật tài liệu kiến trúc | ✅ | #51 |
| FEAT-01 | 🟠 P1 | L | PWA: cài lên điện thoại, offline, thông báo đẩy | ⬜ | #52 |
| FEAT-02 | 🟠 P1 | L | Ghép Focus Room với Task + thống kê giờ tập trung | ⬜ | #53 |
| FEAT-03 | 🟡 P2 | M | Kéo task vào khung giờ trống (time-blocking) | ⬜ | #54 |
| FEAT-04 | 🟡 P2 | XL | Đồng bộ hai chiều Google Calendar | ⬜ | #55 |
| FEAT-05 | 🟡 P2 | L | Đăng nhập bằng Google | ⬜ | #56 |
| FEAT-06 | ⚪ P3 | M | Gõ nhanh nhiều sự kiện một lần / gợi ý khi gõ | ⬜ | #57 |
| FEAT-07 | ⚪ P3 | M | Báo cáo tuần / tháng gửi email hoặc xuất PDF | ⬜ | #58 |
| FEAT-08 | ⚪ P3 | L | Chia sẻ lịch / lịch nhóm | ⬜ | #59 |

---

## 1. Lỗi (BUG)

### BUG-01 🔴 "Thứ X" trong Gõ nhanh tính sai mốc ngày
- **Hiện tượng**: Hôm nay Thứ 2 (7/12), gõ "Họp 1:1 thứ 4 10h" → lịch bị xếp vào **16/12** thay vì **9/12**.
- **Nguyên nhân**: modal gửi `state.selectedDate` (ngày đang xem) làm mốc thay vì ngày hôm nay; sau mỗi lần tạo, `selectedDate` lại nhảy theo sự kiện vừa tạo nên mốc trôi dần.
- **Vị trí**:
  - [modals.js:821](../src/main/frontend/src/modals.js:821) — `api.parseNaturalSchedule(val, state.selectedDate)`
  - [app.js:1221](../src/main/frontend/src/app.js:1221) — `state.selectedDate = created.startDate`
- **Cách sửa**: gửi ngày hôm nay (theo giờ GMT+7) làm mốc cho các cụm tương đối (`thứ X`, `ngày mai`, `tuần sau`). Chỉ dùng ngày đang xem khi câu không có thông tin ngày.
- **Hoàn thành khi**: gõ "thứ 4" vào Thứ 2 → luôn ra Thứ 4 cùng tuần, bất kể đang xem tuần nào. Có unit test (xem TEST-01).
- **Ghi chú**: ✅ xong 2026-12-09 — client gửi `baseDate` = hôm nay và `defaultDate` = ngày đang xem; test `SmartSchedulerServiceTest`, `QuickAddRegressionTest`.

### BUG-02 🟠 Gõ nhanh luôn chọn "Lịch cá nhân"
- **Hiện tượng**: mọi sự kiện tạo bằng Gõ nhanh cùng một màu xanh.
- **Vị trí**: [modals.js:715](../src/main/frontend/src/modals.js:715) — `selectedMagicCalId = state.calendars[0]?.id`
- **Cách sửa**: backend trả về `suggestedCalendarId` theo từ khóa (họp/review/khách hàng → Công việc; học/ôn/đồ án → Học tập & Dự án; lễ/sinh nhật → Ngày lễ). Người dùng vẫn đổi được bằng dropdown.
- **Ghi chú**: ✅ xong 2026-12-09 — server trả `suggestedCalendarId` (task → Việc cần làm; từ khóa → Ngày lễ / Học tập / Công việc; còn lại → Lịch cá nhân), modal dùng gợi ý tới khi người dùng chọn tay.

### BUG-03 🟠 Mô tả tự sinh làm rối thẻ sự kiện
- **Hiện tượng**: thẻ sự kiện hiện "Tạo nhanh từ câu lệnh: …".
- **Vị trí**: [modals.js:849](../src/main/frontend/src/modals.js:849)
- **Cách sửa**: để `description` rỗng, hoặc lưu câu gốc vào trường riêng (vd `sourceText`) không hiển thị trên thẻ.
- **Ghi chú**: ✅ xong 2026-12-09 — không còn mô tả tự sinh.

### BUG-04 🟠 Dropdown chọn lịch che chip lặp lại
- **Hiện tượng**: trong modal Gõ nhanh, chip "Hằng tuần vào Thứ Ba" bị dropdown đè lên.
- **Vị trí**: [modals.js:767-785](../src/main/frontend/src/modals.js:767), `.chip-row` ở [style.css:2197](../src/main/frontend/src/styles/style.css:2197)
- **Cách sửa**: cho `.chip-row` xuống dòng (`flex-wrap: wrap`) và không nằm chung hàng / vùng với dropdown; hoặc chuyển dropdown xuống hàng riêng trên màn hình hẹp.
- **Ghi chú**: ✅ 2026-12-09 — không tái hiện được: bố cục modal mới (commit `03ded52`) đặt dropdown ở hàng tiêu đề, chip ở hàng riêng có `flex-wrap`. Thêm test hồi quy kiểm tra không chồng lấn.

### BUG-05 🟠 Server lấy ngày theo múi giờ máy chủ
- **Hiện tượng**: `LocalDate.now()` dùng múi giờ của container (UTC trên Render); người dùng ở Việt Nam (UTC+7) đăng ký từ 0h đến 7h sáng sẽ nhận dữ liệu mẫu lệch một ngày.
- **Vị trí**: `AuthServlet` (đã xóa ở ARCH-12, nay `AuthRoutes`), [JsonFileScheduleRepository.java:158](../src/main/java/com/flowplan/schedule/infrastructure/JsonFileScheduleRepository.java:158)
- **Cách sửa**: client gửi ngày / múi giờ hiện tại, hoặc lưu `zoneId` của người dùng; server dùng `Clock` truyền vào (ARCH-01) thay cho `now()`.
- **Ghi chú**: ✅ xong 2026-12-09 — `util/UserTime` (múi giờ `APP_TIMEZONE`, mặc định `Asia/Ho_Chi_Minh`) thay mọi `LocalDate.now()` và mốc cứng `2026-12-01` khi client không gửi ngày. Test: `UserTimeTest`.

---

## 2. Giao diện (UI)

### UI-01 🟠 Lịch tuần trên điện thoại quá chật
- **Hiện tượng**: 375px chia 7 cột → chữ bị cắt ("Họ… tiến…").
- **Vị trí**: [app.js:50](../src/main/frontend/src/app.js:50) `isCompactViewport`, [time-grid.js](../src/main/frontend/src/time-grid.js)
- **Cách sửa**: màn hình ≤ 640px mặc định xem **Ngày** hoặc thêm chế độ **3 ngày**; vuốt trái/phải để đổi ngày.
- **Ghi chú**:

### UI-02 🟡 Màu "Lịch cá nhân" trùng màu chủ đạo
- **Cách sửa**: đổi màu mặc định của Lịch cá nhân (vd teal / indigo) để sự kiện tách khỏi nút và trạng thái chọn.
- **Ghi chú**:

### UI-03 🟡 Sự kiện lặp mỗi ngày lấp đầy chế độ Tháng
- **Cách sửa**: tùy chọn "Ẩn sự kiện lặp hằng ngày trong chế độ Tháng" hoặc gộp thành "+N sự kiện"; giới hạn số dòng mỗi ô.
- **Ghi chú**:

### UI-04 🟡 Ô "Thêm ảnh góc riêng" chiếm chỗ
- **Vị trí**: [app.js:307](../src/main/frontend/src/app.js:307)
- **Cách sửa**: thay bằng widget "Hôm nay" (việc cần làm + sự kiện sắp tới), hoặc cho thu gọn.
- **Ghi chú**:

---

## 3. Bảo mật & Dữ liệu (SEC)

### SEC-01 🔴 Mất dữ liệu khi deploy Render free không có DB
- **Hiện tượng**: ổ đĩa Render free bị xóa mỗi lần deploy/restart → mất `users.json`, lịch, `.auth-secret`.
- **Vị trí**: [render.yaml](../render.yaml), [AppContext.java](../src/main/java/com/flowplan/config/AppContext.java)
- **Cách sửa**: bắt buộc `DATABASE_URL` khi chạy production (Neon / Supabase PostgreSQL free); log cảnh báo rõ nếu đang dùng JSON trên môi trường deploy; `AUTH_SECRET` luôn lấy từ biến môi trường.
- **Ghi chú**: ✅ xong 2026-12-09 (dự án chưa deploy lần nào) — `config/StartupChecks`: `APP_ENV=production` thiếu `DATABASE_URL` thì không khởi động; `render.yaml` đặt `APP_ENV=production`. Test: `StartupChecksTest`.

### SEC-02 🔴 Ghi file JSON không nguyên tử
- **Vị trí**: [JsonFileScheduleRepository.java:201](../src/main/java/com/flowplan/schedule/infrastructure/JsonFileScheduleRepository.java:201), [JsonUserRepository.java:98](../src/main/java/com/flowplan/auth/infrastructure/JsonUserRepository.java:98)
- **Cách sửa**: ghi ra `*.tmp` rồi `Files.move(tmp, target, ATOMIC_MOVE, REPLACE_EXISTING)`; giữ thêm 1 bản `.bak`.
- **Ghi chú**: ✅ xong 2026-12-09 — `util/AtomicJsonFile`: ghi file tạm + `force` + đổi tên nguyên tử, giữ `.bak`; file hỏng đổi tên `.corrupt-<thời điểm>` rồi nạp từ `.bak` (trước đây file người dùng hỏng bị coi là rỗng và bị ghi đè ở lần lưu sau). Test: `AtomicJsonFileTest`, `JsonFileStorageRegressionTest`.

### SEC-03 🟠 Chưa giới hạn số lần đăng nhập sai
- **Vị trí**: `AuthServlet` (đã xóa ở ARCH-12, nay `AuthRoutes`)
- **Cách sửa**: đếm lần sai theo email + IP; khóa tạm 5–15 phút sau 5 lần sai; trả HTTP 429.
- **Ghi chú**: ✅ 2026-12-10 cùng ARCH-10: `service/LoginThrottle` khóa cặp email + địa chỉ 15 phút sau 5 lần sai trong 15 phút; API cũ và v1 trả 429 + `Retry-After`. Trạng thái trong bộ nhớ (một instance); sau proxy dùng chung một địa chỉ thì thành giới hạn theo email.

### SEC-04 🟡 CORS mở cho mọi nguồn
- **Đánh giá lại (2026-12-09)**: không gửi `Access-Control-Allow-Credentials` nên trang lạ không đọc được dữ liệu kèm cookie; hạ từ P1 xuống P2.
- **Vị trí**: [ApiEncodingAndCorsFilter.java:25](../src/main/java/com/flowplan/shared/http/filter/ApiEncodingAndCorsFilter.java:25)
- **Cách sửa**: frontend và API cùng origin → bỏ header CORS, hoặc chỉ cho phép danh sách origin từ biến môi trường `ALLOWED_ORIGINS`.
- **Ghi chú**:

### SEC-05 🟡 Chưa có quên mật khẩu
- **Cách sửa**: token đặt lại mật khẩu có hạn 30 phút, gửi qua email (SMTP / Resend); đổi mật khẩu trong trang hồ sơ.
- **Ghi chú**:

### SEC-06 🟠 `/api/auth/me` luôn gia hạn cookie 90 ngày
- **Hiện tượng**: mỗi lần tải trang, `/me` cấp lại cookie với `rememberMe = true`, nên người dùng không chọn "Ghi nhớ" vẫn được phiên 90 ngày, và phiên tự kéo dài mãi.
- **Vị trí**: `AuthServlet` (đã xóa ở ARCH-12, nay `AuthRoutes`)
- **Cách sửa**: lưu cờ `rememberMe` trong token; `/me` chỉ gia hạn theo đúng cờ đó và có hạn tối đa tuyệt đối (vd 30 ngày kể từ lúc đăng nhập).
- **Ghi chú**: ✅ xong 2026-12-09 — token mang cờ ghi nhớ và thời điểm đăng nhập; `/me` gia hạn theo đúng cờ, tối đa 30 ngày kể từ lúc đăng nhập ("Ghi nhớ" đổi từ 90 xuống 30 ngày). Token cũ vẫn dùng được. Nguồn: đánh giá 2026-12-09. Test: `AuthServiceSessionTest`.

### SEC-07 🟠 Không thu hồi được phiên đăng nhập
- **Hiện tượng**: token HMAC tự chứa, không có cách vô hiệu hóa khi đổi mật khẩu hoặc đăng xuất mọi thiết bị.
- **Cách sửa**: thêm `tokenVersion` vào người dùng và token; tăng khi đổi mật khẩu / "đăng xuất mọi nơi" (trùng hướng ARCH-10).
- **Ghi chú**: ✅ 2026-12-10 cùng ARCH-10: `tokenVersion` trong tài khoản và token, `POST /api/v1/auth/logout-all` thu hồi mọi phiên. Dự án chưa có chức năng đổi mật khẩu; khi thêm thì gọi `AuthService.logoutEverywhere` sau khi đổi. Nút "Đăng xuất mọi nơi" trong menu tài khoản có từ ARCH-11 phần 1. Nguồn: đánh giá 2026-12-09.

### SEC-08 🟠 Lỗi 500 lộ thông tin nội bộ
- **Vị trí**: [BaseJsonServlet.java:60](../src/main/java/com/flowplan/shared/http/BaseJsonServlet.java:60) trả `"Lỗi hệ thống: " + ex.getMessage()`.
- **Cách sửa**: client chỉ nhận thông báo chung + `requestId`; chi tiết ghi log phía server (làm cùng ARCH-04).
- **Ghi chú xử lý**: ✅ 2026-12-10 cùng ARCH-04: lỗi 500 trả câu chung + mã tra cứu, exception ghi log kèm `requestId`; JSON hỏng trả 400.
- **Ghi chú**: nguồn: đánh giá 2026-12-09.

### SEC-09 🟡 Khóa ký token suy ra từ `DATABASE_URL`
- **Hiện tượng**: thiếu `AUTH_SECRET` nhưng có `DATABASE_URL` thì khóa HMAC là `"flowplan-hmac-" + DATABASE_URL`; lộ chuỗi kết nối DB là giả mạo được cookie.
- **Vị trí**: [AuthService.java](../src/main/java/com/flowplan/auth/application/AuthService.java) `resolveOrCreateSecret`
- **Cách sửa**: production bắt buộc `AUTH_SECRET` (≥ 32 byte), thiếu thì dừng khởi động (cùng ARCH-01). `render.yaml` đã tự sinh `AUTH_SECRET`.
- **Ghi chú**: phát hiện khi làm SEC-02; ✅ xong 2026-12-09 cùng SEC-01 — production thiếu `AUTH_SECRET` (≥ 32 ký tự) thì không khởi động.

---

## 4. Kỹ thuật (TECH)

### TECH-01 🟠 Cache-busting `?v=` sửa tay
- **Hiện tượng**: quên tăng `?v=` → trình duyệt chạy JS/CSS cũ (đã gặp với dropdown Gõ nhanh).
- **Vị trí**: `index.html` và mọi dòng `import ... ?v=` trong `assets/js/*.js` (trước ARCH-11)
- **Cách sửa**: một hằng `APP_VERSION` duy nhất (vd lấy từ `pom.xml` lúc build), hoặc gửi header `Cache-Control: no-cache` cho `.js/.css` khi dev; về lâu dài dùng bundler (Vite) để tự gắn hash.
- **Ghi chú**: ✅ 2026-12-10 cùng ARCH-11 phần 2: Vite gắn mã băm vào tên file, `StaticCacheFilter` cache file có mã băm một năm và `index.html` `no-cache`; test `StaticAssetsTest`.

### TECH-02 🟡 Media Focus Room phụ thuộc mixkit
- **Vị trí**: [focus-room.js](../src/main/frontend/src/focus-room.js) — 11 link `assets.mixkit.co`
- **Cách sửa**: tải file về `webapp/assets/media/` (kiểm tra giấy phép), có ảnh/âm thanh dự phòng khi lỗi mạng.
- **Ghi chú**:

### TECH-04 🟡 Ảnh góc riêng lưu base64 trong bản ghi người dùng
- **Hiện tượng**: `personalPhoto` (tới 1,5 MB base64) nằm trong `UserAccount`, bị đọc / ghi / trả về ở mọi thao tác liên quan đến người dùng.
- **Vị trí**: [UserAccount.java](../src/main/java/com/flowplan/auth/domain/UserAccount.java), `AuthServlet` (đã xóa ở ARCH-12, nay `AuthRoutes`)
- **Cách sửa**: tách ra bảng / file riêng và endpoint `GET /api/v1/me/photo`; nén ảnh phía client trước khi tải lên.
- **Ghi chú**: nguồn: đánh giá 2026-12-09.

### TECH-03 🟡 File quá lớn, style inline trong JS
- **Hiện trạng**: `style.css` ~4.700 dòng, `app.js` ~1.500 dòng, `time-grid.js` ~1.200 dòng; `modals.js` dùng nhiều `style="..."`.
- **Cách sửa**: tách CSS theo khu vực (`sidebar.css`, `grid.css`, `modals.css`, `focus.css`); chuyển style inline thành class; tách `app.js` thành `state.js`, `sidebar.js`, `header.js`.
- **Ghi chú**: ✅ 2026-12-10. Chia file và CSS làm cùng ARCH-11 phần 3. Style inline: khoảng 175 chỗ `style="..."` trong template JS chuyển thành class (`styles/js-views.css`); giá trị chỉ biết lúc chạy (màu bộ lịch, vị trí thẻ) qua `dyn()` + `setHtml()` (`shared/ui/dom.js`), đặt bằng CSSOM. Nhờ đó CSP bỏ `'unsafe-inline'` ở `style-src` (trừ Swagger UI tại `/docs`). ESLint cấm `style=` trong JS. So ảnh 21 màn hình trước / sau: 17 trùng từng pixel, 4 màn còn lại chỉ khác ở hoạt ảnh.

---

## 4b. Kiến trúc (ARCH)

Mục tiêu: nâng kiến trúc lên 9–10/10. Chi tiết, tiêu chí và thứ tự phụ thuộc:
[docs/design/architecture-target.md](design/architecture-target.md); quyết định: ADR 0002–0007 trong [docs/adr/](adr/).
Mỗi mã ARCH là một PR; làm theo thứ tự ARCH-01 → ARCH-12 (ARCH-10 làm được ngay sau ARCH-04).

---

## 5. Kiểm thử (TEST)

### TEST-01 🟠 Unit test cho bộ phân tích tiếng Việt
- **Vị trí**: [SmartSchedulerService.java](../src/main/java/com/flowplan/assistant/application/SmartSchedulerService.java) (trước ARCH-07 khoảng 570 dòng; nay tách thành `VietnameseScheduleParser`, `TimeDnaAnalyzer`, `FreeSlotFinder`)
- **Cần test**: `thứ 2..7`, `chủ nhật`, `ngày mai`, `ngày kia`, `tuần sau`, `14h-15h30`, `14 giờ 30 phút`, `từ 9 đến 11`, `trong 45 phút`, `tại ...`, `lặp hàng tuần`, `mỗi ngày`, `T2-T6`, nhận diện task, chữ có dấu NFC/NFD.
- **Ghi chú**: ✅ xong 2026-12-09 — `src/test/java/com/flowplan/assistant/application/SmartSchedulerServiceTest.java` (32 ca).

### TEST-02 🟠 CI chạy test tự động
- **Cách sửa**: `.github/workflows/ci.yml` chạy `mvn -B test` (cài trình duyệt Playwright) trên mỗi push / PR.
- **Ghi chú**: ✅ xong 2026-12-09 — CI (build + test + Spotless, lint frontend), CodeQL, Dependabot.

---

## 6. Tính năng mới (FEAT)

### FEAT-01 🟠 PWA
- `manifest.json`, icon, service worker cache giao diện; cài lên màn hình chính; xem lịch offline; Web Push nhắc lịch kể cả khi đóng tab.
- **Ghi chú**:

### FEAT-02 🟠 Ghép Focus Room với Task
- Chọn task trước khi bắt đầu phiên → hết phiên hỏi "Đã xong?" → tự đánh dấu hoàn thành.
- Lưu lịch sử phiên (task, thời lượng, không gian) → đưa "giờ tập trung thực tế" vào Time DNA, biểu đồ streak theo ngày.
- **Ghi chú**:

### FEAT-03 🟡 Time-blocking
- Danh sách task chưa xếp giờ ở thanh bên; kéo thả vào khung giờ trống; nút "Tự xếp" dùng `/api/schedule/free-slots`.
- **Ghi chú**:

### FEAT-04 🟡 Đồng bộ Google Calendar
- OAuth Google, đồng bộ hai chiều (hiện chỉ có nhập/xuất `.ics` thủ công trong [calendar-engine.js](../src/main/frontend/src/calendar-engine.js)).
- **Ghi chú**:

### FEAT-05 🟡 Đăng nhập bằng Google
- **Ghi chú**:

### FEAT-06 ⚪ Gõ nhanh nâng cao
- Nhiều sự kiện trong một câu ("Họp 9h, ăn trưa 12h"); gợi ý tự hoàn thành khi gõ; nhập bằng giọng nói (Web Speech API, tiếng Việt).
- **Ghi chú**:

### FEAT-07 ⚪ Báo cáo tuần / tháng
- Tổng hợp giờ theo bộ lịch, task hoàn thành, giờ tập trung; gửi email hoặc xuất PDF.
- **Ghi chú**:

### FEAT-08 ⚪ Chia sẻ lịch / lịch nhóm
- Chia sẻ bộ lịch chỉ xem / chỉnh sửa; mời khách vào sự kiện qua email.
- **Ghi chú**:

---

## 7. Điểm mạnh cần giữ (không phá khi sửa)

- Gõ nhanh tiếng Việt nhận đúng giờ, địa điểm, lặp lại, phân biệt Task.
- Giao diện sáng / tối chăm chút, font Lexend, Thứ 7 / CN màu đỏ, hiệu ứng mượt.
- Dropdown tùy biến `fp-select` ([modals.js:81](../src/main/frontend/src/modals.js:81)).
- Mật khẩu PBKDF2, cookie `HttpOnly` + `SameSite=Lax`, chữ ký HMAC.
- Phòng Tập Trung 3D, 12 không gian, Pomodoro, Zen mode.
- Nhập / xuất `.ics`, thông báo nhắc lịch trên trình duyệt.

## 8. Nhật ký thay đổi

| Ngày | Mã | Việc đã làm | Commit |
|---|---|---|---|
| | | | |
