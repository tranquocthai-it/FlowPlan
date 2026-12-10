# Kiến trúc FlowPlan Studio

> Cập nhật khi thay đổi tầng, thành phần, luồng dữ liệu hoặc công nghệ. Quyết định lớn ghi thêm ADR trong `docs/adr/`.

## 1. Tổng quan

Ứng dụng web một trang (SPA) phục vụ bởi một tiến trình Java duy nhất: Tomcat nhúng vừa phát
file tĩnh (giao diện) vừa phục vụ REST API `/api/*`. Không dùng framework (Spring); xem ADR 0001.

```
Trình duyệt (HTML/CSS/JS ES modules, GSAP)
        │  fetch JSON, cookie FLOWPLAN_SESSION
        ▼
Embedded Tomcat 11 (FlowPlanServer)
 ├─ DefaultServlet          → src/main/webapp (giao diện)
 ├─ ApiEncodingAndCorsFilter → /api/*  (UTF-8, header)
 └─ Servlet REST            → /api/auth, /api/events, /api/calendars, /api/schedule, /api/health
        │
        ▼
Service (nghiệp vụ)  →  Repository (lưu trữ)  →  File JSON trong data/  hoặc  PostgreSQL / MySQL
```

## 2. Các tầng backend (`src/main/java/com/flowplan`)

| Gói | Trách nhiệm | Quy tắc |
|---|---|---|
| `FlowPlanServer` | Khởi động Tomcat, lấy service từ `AppContext` rồi truyền vào servlet qua constructor | Không chứa nghiệp vụ |
| `config/AppConfig` | Đọc mọi biến môi trường một lần lúc khởi động, kiểm tra và báo đủ lỗi (`InvalidConfigException`) | Điểm duy nhất đọc biến môi trường (ARCH-01) |
| `config/AppContext` | Composition root: dựng service / repository một lần từ `AppConfig` và một `Clock`; mỗi lần `create()` / `inMemory()` là một context độc lập | Mã chính không gọi `getInstance()`; hàm này chỉ còn cho `StudioTest` (ARCH-02) |
| `filter/` | Xử lý chung cho `/api/*` | |
| `servlet/` | Nhận HTTP, đọc / ghi JSON, gọi service, đổi exception thành mã HTTP (`BaseJsonServlet`); `WorkspaceResolver` chọn không gian lịch theo người đăng nhập | Nhận phụ thuộc qua constructor; không truy cập repository trực tiếp |
| `service/` | Nghiệp vụ: lịch (`ScheduleService`), kiểm tra dữ liệu (`ScheduleValidator`), lặp lại và khung giờ (`CalendarEngineService`), Gõ nhanh tiếng Việt + Time DNA (`SmartSchedulerService`), xác thực (`AuthService`), không gian lịch theo người dùng (`UserWorkspaces`) | Không phụ thuộc servlet |
| `repository/` | Lưu trữ: `JsonFileScheduleRepository`, `JsonUserRepository`, `JdbcDataStore` | Chỉ tầng này biết dữ liệu lưu ở đâu |
| `model/` | Đối tượng dữ liệu | Không chứa logic I/O |
| `util/` | Tiện ích (Jackson `JsonMapper`, `UserTime` cho "hôm nay" theo múi giờ người dùng) | `UserTime` là instance truyền vào, không có trạng thái tĩnh |

Luồng phụ thuộc chỉ đi một chiều: `servlet → service → repository → model`.

`architecture/ArchitectureTest` (ArchUnit, chạy trong `mvn verify`) kiểm tra các luật này:

- Servlet / filter chỉ được composition root gọi; service chỉ được servlet gọi; repository chỉ được service gọi.
- Không có phụ thuộc vòng giữa các gói.
- Mã chính không gọi `AppContext.getInstance()`.
- Chỉ `AppConfig` đọc biến môi trường (`FlowPlanServer.main` chuyển `System.getenv()` vào).
- Không gọi `LocalDate.now()`, `LocalDateTime.now()`, `LocalTime.now()`; dùng `UserTime` hoặc `Clock` truyền vào.
- Ghi log qua SLF4J; không dùng `System.out` / `System.err` (trừ lỗi cấu hình lúc khởi động trong `FlowPlanServer.main`) hay `java.util.logging`.

ARCH-06 sẽ siết thêm khi chuyển sang chia gói theo tính năng.

### API v1 (ARCH-05)

- `web/Router` khai báo `method + đường dẫn → handler`; `web/ApiV1Servlet` phục vụ toàn bộ `/api/v1/*`
  (404 khi không có đường dẫn, 405 kèm `Allow` khi sai phương thức).
- `web/v1`: route theo nhóm (`AuthRoutes`, `EventRoutes`, `CalendarRoutes`, `AssistantRoutes`, health trong `ApiV1`)
  và DTO `record` (`EventDto`, `SessionDto`, `WeeklyInsightsDto`, …); model nội bộ không đi thẳng ra API.
- `src/main/resources/openapi.yaml` là hợp đồng, xem bằng Swagger UI tại `/docs` (webjar, không cần CDN). Thêm / sửa route hoặc DTO phải sửa spec cùng PR; `OpenApiContractTest` đỏ nếu
  route, tên trường hay phản hồi thật lệch spec.
- API cũ `/api/*` giữ nguyên tới khi frontend chuyển sang v1 (ARCH-11), rồi xóa ở ARCH-12.
- 23 thao tác: health, tài khoản / phiên, sự kiện, bộ lịch, trợ lý lịch. `resolve-conflict` của API cũ không có bản v1;
  client dùng `POST /events/{id}/move`.

### Log và lỗi API (ARCH-04)

- Log qua SLF4J + Logback (`src/main/resources/logback.xml`); log của Tomcat (java.util.logging) đi qua `jul-to-slf4j`.
  `LOG_FORMAT=text` (mặc định) hoặc `json` (production, mỗi dòng một JSON).
- `filter/RequestIdFilter` gắn mã tra cứu cho mỗi request `/api/*`: nhận `X-Request-Id` hợp lệ từ client hoặc sinh mới,
  đặt vào MDC (mọi dòng log có `requestId`) và header phản hồi; ghi một dòng log truy cập (phương thức, đường dẫn,
  mã HTTP, thời gian; không ghi query string).
- Mọi lỗi API trả `application/problem+json` (RFC 9457, `model/ProblemDetail`): `type`, `title`, `status`, `detail`
  (câu tiếng Việt cho người dùng), `instance`, `requestId`, `field` (trường lỗi, nếu có). Lỗi ngoài dự kiến trả 500
  với câu chung + mã tra cứu; exception đầy đủ chỉ nằm trong log.

## 3. Dữ liệu và người dùng

- Mỗi người dùng có kho lịch riêng: file `data/schedules/<userId>.json` hoặc các dòng có `user_id` trong DB.
- Chọn lưu trữ: có `DATABASE_URL` / `JDBC_DATABASE_URL` → JDBC (HikariCP); không có → file JSON trong `FLOWPLAN_DATA_DIR` (mặc định `./data`).
- Test khởi động server ở chế độ bộ nhớ trong (`server.start(0)`), không đụng `data/`.

## 4. Xác thực

- Mật khẩu băm PBKDF2-HMAC-SHA256 (65.536 vòng, salt 16 byte).
- Token phiên `base64(userId).exp.HMAC` trong cookie `FLOWPLAN_SESSION` (`HttpOnly`, `SameSite=Lax`, `Secure` khi HTTPS).
- Khóa ký lấy từ `AUTH_SECRET`; không có thì sinh vào `data/.auth-secret` (không còn suy ra từ `DATABASE_URL`).
- `FlowPlanServer.main` gọi `AppConfig.fromEnv`; giá trị sai (cổng, múi giờ) hoặc `APP_ENV=production` thiếu database / `AUTH_SECRET` (≥ 32 ký tự) thì dừng ngay, in đủ mọi lỗi. `AppConfig.toString()` không in khóa, mật khẩu, chuỗi kết nối.
- Thời gian: `AuthService` nhận `Clock`; `UserTime` được đặt múi giờ và `Clock` lúc khởi động.
- "Hôm nay" phía server lấy qua `util/UserTime` theo `APP_TIMEZONE` (mặc định `Asia/Ho_Chi_Minh`), không dùng `LocalDate.now()`; client gửi ngày của nó thì ưu tiên ngày đó.
- `AUTH_REQUIRED=false` cho phép dùng không cần đăng nhập (dữ liệu chung của user `default`).
- Đăng nhập sai 5 lần trong 15 phút (cùng email + địa chỉ) thì khóa 15 phút, trả 429 + `Retry-After` (`service/LoginThrottle`, SEC-03).
- `filter/SecurityHeadersFilter` (mọi phản hồi): CSP chỉ cho phép trang + GSAP (jsDelivr), Google Fonts, âm thanh mixkit;
  `nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`; HSTS khi HTTPS. `style-src` còn
  `'unsafe-inline'` vì JS gán style trực tiếp. Thêm nguồn ngoài mới phải sửa CSP, không thì `ContentSecurityPolicyUiTest` đỏ.
- Thứ tự filter: `SecurityHeadersFilter` (`/*`) → `RequestIdFilter` → CORS (`/api/*`).

## 5. Frontend (`src/main/webapp/assets/js`)

| File | Trách nhiệm |
|---|---|
| `app.js` | Trạng thái toàn cục, khởi động, điều phối render |
| `api.js` | Gọi REST API; lỗi đọc từ `detail` của problem+json, giữ `requestId` |
| `auth.js` | Màn hình đăng nhập / đăng ký |
| `time-grid.js` | Lưới tuần / ngày, kéo thả |
| `views.js` | Chế độ Tháng, Năm, Lịch biểu |
| `modals.js` | Modal sự kiện, Gõ nhanh, Insights |
| `calendar-engine.js` | Hàm thuần: ngày, lặp lại, `.ics`, `esc()` chống XSS |
| `focus-room.js` | Phòng Tập Trung |
| `motion.js`, `icons.js`, `preferences.js` | Hiệu ứng, biểu tượng, cài đặt |

Mọi chuỗi người dùng nhập phải qua `esc()` trước khi đưa vào `innerHTML`.

## 6. Triển khai

- `Dockerfile` hai bước (Maven build → JRE 21 alpine), cổng `PORT` (mặc định 8080).
- `render.yaml`: Render, health check `/api/health`, `AUTH_SECRET` tự sinh, `DATABASE_URL` đặt tay.

## 7. Nợ kỹ thuật đã biết

Xem `docs/ROADMAP.md` (mục SEC, TECH). Chính: file frontend lớn, cache-busting `?v=` sửa tay,
chưa có migration DB, `SmartSchedulerService` quá lớn.
