# Thiết kế kiến trúc đích (v2)

- **Ngày:** 2026-12-09
- **Trạng thái:** Đề xuất, chờ chủ dự án duyệt
- **Mục tiêu:** đưa kiến trúc từ khoảng 7/10 lên 9–10/10 mà không viết lại từ đầu.
- **Liên quan:** ADR 0001 (giữ Servlet), ADR 0002–0007 (đề xuất trong tài liệu này), `docs/ARCHITECTURE.md` (hiện trạng).

## 1. Tiêu chí chấm điểm

Kiến trúc đạt 9–10 khi đạt được cả 10 tiêu chí dưới đây, và mỗi tiêu chí đều **kiểm chứng được bằng công cụ** chứ không chỉ bằng lời.

| # | Tiêu chí | Hiện trạng | Đích | Cách kiểm chứng |
|---|---|---|---|---|
| 1 | Phụ thuộc rõ ràng | `AppContext.getInstance()` gọi từ servlet (Service Locator) | Một composition root, mọi phụ thuộc truyền qua constructor | Không còn `getInstance()` ngoài `Main`; ArchUnit |
| 2 | Ranh giới module | Chia theo tầng kỹ thuật, service lớn (`SmartSchedulerService` khoảng 570 dòng) | Chia theo tính năng (auth, schedule, calendar, assistant), mỗi tính năng có tầng web / application / domain / infrastructure | ArchUnit cấm phụ thuộc sai chiều và phụ thuộc vòng |
| 3 | Mô hình miền | Ngày giờ là `String`, gọi `LocalDate.now()` trực tiếp (8 chỗ) | `LocalDate`, `LocalTime`, `ZoneId`; thời gian lấy từ `Clock` được truyền vào | Unit test cố định thời gian; grep không còn `now()` ngoài `Clock` |
| 4 | Hợp đồng API | Trả thẳng model, định tuyến bằng so chuỗi, không version | `/api/v1`, DTO dạng `record`, router khai báo, OpenAPI, lỗi `problem+json` | Test hợp đồng so phản hồi với `openapi.yaml` |
| 5 | Lưu trữ | Bảng chỉ có cột `payload` JSON, `CREATE TABLE IF NOT EXISTS`, đọc toàn bộ rồi lọc bằng Java | Schema quan hệ, Flyway migration, index `(user_id, start_date)`, khóa lạc quan (`version`), transaction | Testcontainers PostgreSQL; migration chạy trong CI |
| 6 | Cấu hình và bí mật | `System.getenv` rải rác, khóa ký có thể suy từ `DATABASE_URL` | Một `AppConfig` kiểu chặt, kiểm tra khi khởi động, thiếu biến bắt buộc thì dừng | Unit test cấu hình; khởi động thiếu `AUTH_SECRET` ở prod thì báo lỗi |
| 7 | Bảo mật theo lớp | Kiểm tra đăng nhập trong từng servlet | Chuỗi filter: request id → security headers → giới hạn tần suất → xác thực → servlet; thu hồi token bằng `tokenVersion` | Test API cho 401 / 403 / 429; ZAP baseline |
| 8 | Quan sát được | `java.util.logging`, lỗi 500 lộ message | SLF4J + Logback, log JSON có `requestId`, health liveness / readiness | Test: phản hồi lỗi không chứa chi tiết nội bộ; log có `requestId` |
| 9 | Frontend có cấu trúc | `app.js` khoảng 1.500 dòng giữ toàn bộ state, sửa `?v=` bằng tay, CSS khoảng 4.900 dòng | Vite, module theo tính năng, một store, API client có kiểu (JSDoc + `@ts-check`), CSS theo token | `tsc --noEmit` xanh; không file nào quá 400 dòng |
| 10 | Tự động hóa | Chưa có CI | CI: build, lint, unit, tích hợp, E2E, kiểm tra kiến trúc, quét bảo mật | Badge CI xanh trên README |

## 2. Cấu trúc gói đích (backend)

Chia theo tính năng trước, rồi mới chia theo tầng bên trong mỗi tính năng (kiến trúc phân tầng kiểu Hexagonal, bản gọn).

```
com.flowplan
├── Main.java                    ← composition root: đọc AppConfig, tạo mọi đối tượng, khởi động server
├── config/        AppConfig     ← cấu hình kiểu chặt, kiểm tra khi khởi động
├── platform/                    ← hạ tầng dùng chung, không chứa nghiệp vụ
│   ├── http/      Router, JsonBody, ProblemDetails, filter (RequestId, SecurityHeaders, RateLimit, Auth)
│   ├── db/        DataSourceFactory, Flyway, Tx (transaction)
│   └── time/      Clock được truyền vào
├── auth/
│   ├── web/             AuthRoutes, DTO
│   ├── application/     AuthService (đăng ký, đăng nhập, thu hồi phiên)
│   ├── domain/          User, PasswordHasher, SessionToken
│   └── infrastructure/  JdbcUserRepository, JsonUserRepository
├── schedule/                    ← sự kiện, task, bộ lịch
│   ├── web/  application/  domain/ (CalendarItem, Recurrence, TimeRange)  infrastructure/
└── assistant/                   ← Gõ nhanh tiếng Việt, Time DNA, khung giờ trống
    ├── web/  application/
    └── domain/  parser/ (VietnameseDateParser, TimeParser, LocationParser…)  insights/  slots/
```

Quy tắc phụ thuộc (ArchUnit kiểm tra trong CI):

- `web → application → domain`; `infrastructure → domain` (cài đặt interface do domain khai báo).
- `domain` không phụ thuộc gói nào khác ngoài JDK: không Jackson, không Servlet, không JDBC.
- Tính năng chỉ gọi tính năng khác qua tầng `application`; không có phụ thuộc vòng.
- `platform` không phụ thuộc tính năng nào.

## 3. Các thay đổi chính

1. **Composition root + DI qua constructor (ADR 0002).** `Main` tạo `AppConfig` → repository → service → route rồi đăng ký vào Tomcat. Bỏ `AppContext` singleton. Test có thể dựng server với repository giả.
2. **Chia theo tính năng + ArchUnit (ADR 0003).** Tách `SmartSchedulerService` thành parser (ngày, giờ, địa điểm, lặp lại, loại task), `WeeklyInsights` và `FreeSlotFinder`, mỗi lớp dưới 200 dòng. Chuyển phần định dạng nhãn hiển thị (`getRecurrenceLabel`, `formatHeaderPeriodTitle`) về frontend.
3. **Mô hình miền có kiểu.** `LocalDate` / `LocalTime` thay cho `String`; `TimeRange`, `Recurrence` là value object; `Clock` được truyền vào; người dùng có `zoneId` (mặc định `Asia/Ho_Chi_Minh`).
4. **Hợp đồng API v1 (ADR 0004).** Router khai báo (`GET /api/v1/events/{id}`), DTO `record`, validation tập trung, lỗi theo RFC 9457 `application/problem+json`, `docs/openapi.yaml` hiển thị bằng Swagger UI. API cũ chạy song song tới khi frontend chuyển hết rồi mới xóa (theo quy trình xóa trong CONTRIBUTING).
5. **Lưu trữ quan hệ + Flyway (ADR 0005).** Bảng `users`, `calendars`, `events` với cột thật (`start_date DATE`, `start_time TIME`, `recurrence`, `completed`, `version`); `event_occurrence_overrides` cho các lần lặp bị sửa riêng. Script `V1__baseline.sql`, `V2__migrate_payload.sql` chuyển dữ liệu cũ. Truy vấn theo khoảng ngày thay vì tải tất cả. Chế độ JSON-file chỉ dùng khi dev và demo.
6. **Bảo mật theo lớp.** Filter xác thực đặt `currentUser` vào request; servlet không tự kiểm tra. Có `tokenVersion` để đăng xuất mọi thiết bị; rate limit đăng nhập; header CSP, HSTS.
7. **Quan sát (ADR 0007).** SLF4J + Logback, log JSON ở prod, `requestId` trong MDC và header `X-Request-Id`. Hai endpoint `/health/live` và `/health/ready` (ready có kiểm tra DB).
8. **Frontend (ADR 0006).** Vite build (tự gắn hash, đóng gói GSAP và font), thư mục `src/features/{calendar,tasks,assistant,focus,auth}`, `src/shared/{api,store,ui}`. Store nhỏ có `subscribe` / `dispatch`, render theo vùng thay vì `renderAll()`. CSS chia theo tính năng, dùng biến token (màu, khoảng cách, bo góc).

## 4. Lộ trình chuyển đổi (từng bước, luôn chạy được)

Mỗi dòng là một PR riêng. CI phải xanh, bộ test môn học không đổi, và ứng dụng vẫn chạy được sau mỗi bước (chuyển dần kiểu strangler, không có big-bang).

| Mã | Việc | Phụ thuộc | Công sức |
|---|---|---|---|
| ARCH-01 | `AppConfig` kiểu chặt + fail-fast; `Clock` truyền vào | Giai đoạn 0 (CI) | M |
| ARCH-02 | Composition root `Main`, servlet nhận service qua constructor, bỏ `AppContext.getInstance()` | ARCH-01 | M |
| ARCH-03 | Thêm ArchUnit với luật phân tầng hiện tại (để không xấu đi thêm) | ARCH-02 | S |
| ARCH-04 | SLF4J + Logback, filter `RequestId`, `ProblemDetails` cho mọi lỗi | ARCH-02 | M |
| ARCH-05 | Router khai báo + DTO + `/api/v1` chạy song song API cũ; `openapi.yaml` | ARCH-04 | L |
| ARCH-06 | Chuyển gói sang cấu trúc theo tính năng; siết luật ArchUnit theo mục 2 | ARCH-05 | L |
| ARCH-07 | Tách `SmartSchedulerService` thành parser / insights / slots (dựa trên test TEST-01) | ARCH-06, TEST-01 | M |
| ARCH-08 | Mô hình miền có kiểu (`LocalDate`, `TimeRange`, `Recurrence`, `zoneId`) | ARCH-07 | L |
| ARCH-09 | Flyway + schema quan hệ + migrate dữ liệu `payload`; Testcontainers | ARCH-08 | L |
| ARCH-10 | Filter bảo mật: xác thực, rate limit, security headers, `tokenVersion` | ARCH-04 | M |
| ARCH-11 | Frontend: Vite + tách module + store; chuyển sang gọi `/api/v1` | ARCH-05 | XL |
| ARCH-12 | Xóa API cũ và `AppContext`; cập nhật `docs/ARCHITECTURE.md`, sơ đồ C4 | ARCH-09, ARCH-11 | S |

Tổng khoảng 4–5 tuần nếu làm part-time; chạy cùng giai đoạn 2–3 của kế hoạch tổng.

## 5. Rủi ro và cách giảm

| Rủi ro | Cách giảm |
|---|---|
| Refactor làm hỏng chức năng đang chạy | Có CI và test API trước (ARCH-01 cần giai đoạn 0 xong); mỗi PR nhỏ; E2E môn học chạy mỗi PR |
| Migration làm mất dữ liệu cũ | Sao lưu trước; `V2` giữ cột `payload` một bản phát hành rồi mới xóa; test migration trên bản sao dữ liệu thật |
| Bộ test môn học phải sửa theo | Chỉ sửa phần `BaseUiTest` (khởi động server); giữ nguyên 4 + 1 test và mã TC |
| Phình phạm vi | Mỗi ARCH-xx là một Issue với tiêu chí hoàn thành riêng; việc phát sinh thì mở Issue mới |

## 6. Hoàn thành khi

- 10 tiêu chí ở mục 1 đều có bằng chứng (test, ArchUnit, CI, tài liệu).
- `docs/ARCHITECTURE.md` mô tả đúng kiến trúc mới, có sơ đồ C4 mức Context và Container.
- ADR 0002–0007 chuyển trạng thái sang "Đã chấp nhận".
