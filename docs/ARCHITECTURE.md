# Kiến trúc FlowPlan Studio

> Cập nhật khi thay đổi tầng, thành phần, luồng dữ liệu hoặc công nghệ. Quyết định lớn ghi thêm ADR trong `docs/adr/`.

## 1. Tổng quan

Ứng dụng web một trang (SPA) phục vụ bởi một tiến trình Java duy nhất: Tomcat nhúng vừa phát
file tĩnh (giao diện) vừa phục vụ REST API `/api/v1`. Không dùng framework (Spring); xem ADR 0001.

```
Trình duyệt (HTML/CSS/JS ES modules do Vite đóng gói, GSAP)
        │  fetch JSON, cookie FLOWPLAN_SESSION
        ▼
Embedded Tomcat 11 (FlowPlanServer)
 ├─ StaticCacheFilter       → /* (file có mã băm cache 1 năm, index.html no-cache)
 ├─ DefaultServlet          → target/webapp (giao diện đã build)
 ├─ ApiEncodingAndCorsFilter → /api/*  (UTF-8, header)
 ├─ ApiV1Servlet            → /api/v1/* (route của auth, schedule, assistant)
 └─ ApiNotFoundServlet      → /api/* còn lại: 404 problem+json (API cũ đã xóa, ARCH-12)
        │
        ▼
Service (nghiệp vụ)  →  Repository (lưu trữ)  →  File JSON trong data/  hoặc  PostgreSQL / MySQL
```

## 2. Gói backend theo tính năng (`src/main/java/com/flowplan`, ARCH-06)

Code chia theo **tính năng**, mỗi tính năng tự có các tầng của nó:

| Gói | Nội dung |
|---|---|
| `FlowPlanServer` | Khởi động Tomcat nhúng, đăng ký servlet / filter, lấy phụ thuộc từ `AppContext` rồi truyền qua constructor |
| `config/` | `AppConfig` (điểm duy nhất đọc biến môi trường, ARCH-01), `AppContext` (composition root, ARCH-02), `ApiV1` (ghép route của các tính năng thành `/api/v1`) |
| `auth/` | Tài khoản và phiên: `domain` (`UserAccount`, `UserRepository`), `application` (`AuthService`, `LoginThrottle`), `infrastructure` (`JsonUserRepository`), `web` (`AuthRoutes`, `AuthenticationFilter`, DTO) |
| `schedule/` | Lịch và sự kiện: `domain` (`CalendarItem`, `UserCalendar`, `ExpandedOccurrence`, `ScheduleRepository`), `application` (`ScheduleService`, `ScheduleValidator`, `CalendarEngineService`, `UserWorkspaces`), `infrastructure` (`JsonFileScheduleRepository`), `web` (`EventRoutes`, `CalendarRoutes`, `WorkspaceResolver`, DTO) |
| `assistant/` | Trợ lý lịch (Gõ nhanh tiếng Việt, Time DNA, khung giờ trống): `domain` (`ParsedSchedule`, `WeeklyTimeDna`, `FreeSlot`, `TimeConflict`), `application` (`VietnameseScheduleParser` cho Gõ nhanh, `TimeDnaAnalyzer` cho thống kê tuần và xung đột, `FreeSlotFinder` cho khe rảnh; `SmartSchedulerService` là cửa vào mỏng cho tầng web, ARCH-07), `web` (`AssistantRoutes`, DTO) |
| `persistence/` | `JdbcDataStore`: lưu chung cho mọi tính năng khi có `DATABASE_URL` |
| `shared/` | Dùng chung, không biết tính năng nào: `error` (exception nghiệp vụ), `http` (`BaseJsonServlet`, `ProblemDetail`, `Router`, `ApiV1Servlet`, `ApiNotFoundServlet`, `DocsServlet`), `http/filter` (3 filter), `json` (`JsonMapper`), `time` (`UserTime`), `storage` (`AtomicJsonFile`) |

Trong mỗi tính năng:

| Tầng | Trách nhiệm | Được gọi bởi |
|---|---|---|
| `web` | Nhận HTTP, đọc / ghi JSON, đổi exception thành problem+json, DTO của API | Chỉ composition root |
| `application` | Nghiệp vụ, điều phối repository | `web`, composition root |
| `domain` | Model và interface repository; không biết servlet, JDBC | Mọi tầng |
| `infrastructure` | Cài đặt repository (file JSON); chỉ tầng này biết dữ liệu lưu ở đâu | Chỉ composition root |

Phụ thuộc giữa tính năng: `assistant` dùng `schedule`; `auth/web` dùng `schedule/application` để tạo không gian lịch
khi đăng ký; `schedule/web` hỏi `auth` ai đang đăng nhập. Lõi `schedule` (domain, application, infrastructure) không
phụ thuộc tính năng khác.

`architecture/ArchitectureTest` (ArchUnit, chạy trong `mvn verify`) kiểm tra các luật này:

- Trong mỗi tính năng `web → application → domain`, `infrastructure → domain`; `web` và `infrastructure` chỉ composition root được gọi.
- `domain` không phụ thuộc `jakarta.*`, JDBC hay HikariCP.
- `shared` không phụ thuộc tính năng, `persistence` hay `config`.
- Lõi `schedule` không phụ thuộc `auth`, `assistant`.
- Không có phụ thuộc vòng giữa các tính năng, cũng như giữa mọi gói con.
- Mã chính không gọi `AppContext.getInstance()` (chỉ còn cho `StudioTest` của bộ test môn học, không sửa được).
- Servlet chỉ nằm trong `shared/http`; tính năng khai báo route trong `*Routes` (ARCH-12).
- Chỉ `AppConfig` đọc biến môi trường (`FlowPlanServer.main` chuyển `System.getenv()` vào).
- Không gọi `LocalDate.now()`, `LocalDateTime.now()`, `LocalTime.now()`; dùng `UserTime` hoặc `Clock` truyền vào.
- Ghi log qua SLF4J; không dùng `System.out` / `System.err` (trừ lỗi cấu hình lúc khởi động trong `FlowPlanServer.main`) hay `java.util.logging`.

Thêm tính năng mới: tạo gói `com.flowplan.<tên>` với các tầng trên, khai báo route trong `<tên>/web/<Tên>Routes`, ghép vào
`config/ApiV1` và dựng phụ thuộc trong `config/AppContext`.

### API v1 (ARCH-05)

- `shared/http/Router` khai báo `method + đường dẫn → handler`; `shared/http/ApiV1Servlet` phục vụ toàn bộ `/api/v1/*`
  (404 khi không có đường dẫn, 405 kèm `Allow` khi sai phương thức).
- Route nằm trong gói `web` của từng tính năng (`AuthRoutes`, `EventRoutes`, `CalendarRoutes`, `AssistantRoutes`), `config/ApiV1`
  ghép lại và thêm health; DTO `record` (`EventDto`, `SessionDto`, `WeeklyInsightsDto`, …); model nội bộ không đi thẳng ra API.
- `src/main/resources/openapi.yaml` là hợp đồng, xem bằng Swagger UI tại `/docs` (webjar, không cần CDN). Thêm / sửa route hoặc DTO phải sửa spec cùng PR; `OpenApiContractTest` đỏ nếu
  route, tên trường hay phản hồi thật lệch spec.
- Frontend chỉ gọi `/api/v1` (ARCH-11 phần 1, test `ApiV1FrontendRegressionTest` giữ điều này). API cũ ngoài `/api/v1`
  đã xóa ở ARCH-12; gọi vào đó nhận 404 problem+json (`LegacyApiRemovedTest`).
- 25 thao tác: health, tài khoản / phiên, sự kiện, bộ lịch, trợ lý lịch. `resolve-conflict` của API cũ không có bản v1;
  client dùng `POST /events/{id}/move`. Bỏ / khôi phục một buổi lặp: `POST /events/{id}/exclusions`,
  `DELETE /events/{id}/exclusions/{date}`. Hoàn tác xóa: `POST /events` kèm `id` cũ (mã đang tồn tại thì 409).

### Log và lỗi API (ARCH-04)

- Log qua SLF4J + Logback (`src/main/resources/logback.xml`); log của Tomcat (java.util.logging) đi qua `jul-to-slf4j`.
  `LOG_FORMAT=text` (mặc định) hoặc `json` (production, mỗi dòng một JSON).
- `shared/http/filter/RequestIdFilter` gắn mã tra cứu cho mỗi request `/api/*`: nhận `X-Request-Id` hợp lệ từ client hoặc sinh mới,
  đặt vào MDC (mọi dòng log có `requestId`) và header phản hồi; ghi một dòng log truy cập (phương thức, đường dẫn,
  mã HTTP, thời gian; không ghi query string).
- Mọi lỗi API trả `application/problem+json` (RFC 9457, `shared/http/ProblemDetail`): `type`, `title`, `status`, `detail`
  (câu tiếng Việt cho người dùng), `instance`, `requestId`, `field` (trường lỗi, nếu có). Lỗi ngoài dự kiến trả 500
  với câu chung + mã tra cứu; exception đầy đủ chỉ nằm trong log.

## 3. Dữ liệu và người dùng

- Mỗi người dùng có kho lịch riêng: file `data/schedules/<userId>.json` hoặc các dòng có `user_id` trong DB.
- Chọn lưu trữ: có `DATABASE_URL` / `JDBC_DATABASE_URL` → JDBC (HikariCP); không có → file JSON trong `FLOWPLAN_DATA_DIR` (mặc định `./data`).
- Test khởi động server ở chế độ bộ nhớ trong (`server.start(0)`), không đụng `data/`.
- Schema database do Flyway quản lý (ARCH-09, ADR 0005): SQL trong `src/main/resources/db/migration`, migration Java
  trong `persistence/migration`; chạy lúc `JdbcDataStore` khởi động. Database tạo trước Flyway được đánh mốc V1.
  Đổi schema = thêm file `V<n>__mo_ta.sql` mới, không sửa file đã phát hành.
- Sự kiện trong database (ARCH-09 phần 2): bảng `fp_events` có cột thật (`start_date DATE`, `start_time TIME`,
  `end_*`, `recurrence`, `completed`, `version`; `guests`, `reminders` là mảng JSON dạng chữ), index
  `(user_id, start_date)`. Ngày đã xong / ngày tách khỏi chuỗi lặp ở `fp_event_occurrence_overrides`
  (`override_type` = `completed` | `excluded`, xóa dây chuyền theo sự kiện). V3 chuyển dữ liệu từ `fp_items.payload`;
  bảng `fp_items` giữ nguyên một bản phát hành làm đường lùi, code không còn ghi vào đó. Đọc / ghi nằm ở
  `persistence/JdbcEvents`, mỗi thao tác của kho chạy trong một transaction.
- Khóa lạc quan: `CalendarItem.version` bắt đầu từ 0, mỗi lần lưu tăng 1. Lưu kèm `version` khác bản đang lưu thì kho
  ném `ConflictException` (API trả 409); không kèm `version` (client cũ) thì ghi đè. Chế độ file JSON theo cùng quy tắc.
  Thao tác nhiều bước dùng `ScheduleRepository.saveItems` và `deleteCalendarWithItems` (tất cả hoặc không gì cả).
- Mô hình lịch có kiểu (ARCH-08): `schedule/domain/Recurrence` (quy tắc lặp, `matches(start, day)`) và `TimeRange`
  (khung giờ bận, `overlaps`). `CalendarItem` vẫn lưu và trả JSON dạng chuỗi (`startDate`, `startTime`, `recurrence`)
  để không đổi file dữ liệu, cột `payload` và API; logic đọc qua `startDay()`, `endDay()`, `recurrenceRule()`,
  `recurrenceUntilDay()`, `busyTime()`. Bộ bung lịch tính bằng `LocalDate`, không so sánh chuỗi ngày. Nhãn hiển thị
  (lặp lại, nhắc nhở, tiêu đề kỳ) do frontend làm.

## 4. Xác thực

- Mật khẩu băm PBKDF2-HMAC-SHA256 (65.536 vòng, salt 16 byte).
- Token phiên `base64(userId).hếtHạn.ghiNhớ.lúcĐăngNhập.tokenVersion.HMAC` trong cookie `FLOWPLAN_SESSION` (`HttpOnly`, `SameSite=Lax`, `Secure` khi HTTPS).
- Khóa ký lấy từ `AUTH_SECRET`; không có thì sinh vào `data/.auth-secret` (không còn suy ra từ `DATABASE_URL`).
- `FlowPlanServer.main` gọi `AppConfig.fromEnv`; giá trị sai (cổng, múi giờ) hoặc `APP_ENV=production` thiếu database / `AUTH_SECRET` (≥ 32 ký tự) thì dừng ngay, in đủ mọi lỗi. `AppConfig.toString()` không in khóa, mật khẩu, chuỗi kết nối.
- Thời gian: `AuthService` nhận `Clock`; `UserTime` được đặt múi giờ và `Clock` lúc khởi động.
- "Hôm nay" phía server lấy qua `shared/time/UserTime`, không dùng `LocalDate.now()`; client gửi ngày của nó thì ưu tiên ngày đó.
- Múi giờ theo người dùng (ARCH-08): tài khoản có `timeZone` (IANA, nhận khi đăng ký từ trình duyệt, sửa trong hồ sơ v1);
  trống thì theo `APP_TIMEZONE` (mặc định `Asia/Ho_Chi_Minh`). Filter xác thực đặt múi giờ vào request
  (`CurrentUser.zone`), route dùng `CurrentUser.today(req, userTime)`. Database: cột `fp_users.time_zone`.
- `AUTH_REQUIRED=false` cho phép dùng không cần đăng nhập (dữ liệu chung của user `default`).
- Đăng nhập sai 5 lần trong 15 phút (cùng email + địa chỉ) thì khóa 15 phút, trả 429 + `Retry-After` (`auth/application/LoginThrottle`, SEC-03).
- `auth/web/AuthenticationFilter` (`/api/*`, ARCH-10) đọc token **một lần**, đặt người dùng vào request: mã người dùng
  qua `shared/http/CurrentUser` (tính năng khác đọc ở đây, không cần biết gói `auth`), tài khoản đầy đủ qua
  `AuthenticationFilter.currentAccount`. Khi `AUTH_REQUIRED=true`, request không có phiên hợp lệ dừng ở 401 problem+json
  trước servlet, trừ health, `auth/me`, `register`, `login`, `logout` của v1. ArchUnit chặn mọi lớp khác gọi
  `AuthService.authenticateRequest`.
- Đăng xuất mọi nơi (SEC-07): mỗi người dùng có `tokenVersion`, token mang số đó; `POST /api/v1/auth/logout-all` tăng số
  này nên mọi token đã cấp (mọi thiết bị) bị từ chối từ request kế tiếp. Token trước SEC-07 (4 phần) tính là 0.
  Database: cột `fp_users.token_version` (Flyway V2).
- `shared/http/filter/SecurityHeadersFilter` (mọi phản hồi): CSP chỉ cho phép script của chính trang, Google Fonts, âm thanh mixkit;
  `nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`; HSTS khi HTTPS. `style-src` không có
  `'unsafe-inline'` (TECH-03), riêng `/docs` (Swagger UI) được phép. Thêm nguồn ngoài mới phải sửa CSP, không thì `ContentSecurityPolicyUiTest` đỏ.
- Thứ tự filter: `SecurityHeadersFilter` (`/*`) → `RequestIdFilter` → CORS → `AuthenticationFilter` (`/api/*`).

## 5. Frontend (`src/main/frontend`)

- Vite (`vite.config.js` ở gốc repo) build `src/main/frontend` ra `target/webapp`; Maven gọi qua
  `frontend-maven-plugin` ở pha `generate-resources` (tự tải Node vào `target/node`). Bỏ qua bằng
  `-Dskip.installnodenpm -Dskip.npm` khi chỉ build Java.
- Tên file build có mã băm (`assets/index-<hash>.js`) nên không còn `?v=` sửa tay (TECH-01); `StaticCacheFilter` cho
  file có mã băm cache một năm (`immutable`), `index.html` dùng `no-cache`.
- GSAP cài qua npm, đóng gói cùng ứng dụng; CSP `script-src 'self'`.
- Server tìm giao diện ở `target/webapp` (chạy từ mã nguồn), `webapp` hoặc `/app/webapp` (Docker); không có thì báo
  lỗi kèm lệnh cần chạy.
- `npm run dev`: dev server Vite cổng 5173, chuyển `/api`, `/docs` sang backend 8080.
- Module theo tính năng + store nhỏ (ADR 0006, ARCH-11 phần 3). `src/main.js` là điểm vào, gọi `bootstrap()`.
- Ranh giới import do ESLint (`no-restricted-imports`) kiểm: `shared/` không import `features/` hay `app/`;
  `features/<x>/` không import `app/` hay tính năng khác. Phần điều phối nằm ở `app/`.
- Trạng thái nằm trong `store` (`shared/store.js`, tạo ở `app/context.js`): `store.set(patch)` chỉ báo cho người
  đăng ký khi giá trị đổi; `state` là bản đọc. Thêm / sửa / xóa sự kiện qua hàm thuần `upsertItem`, `removeItem`.
- Tính năng không gọi thẳng nhau để vẽ lại: dùng `view` (`app/view.js`), `app.js` đăng ký các hàm vẽ khi khởi động.
- Không viết `style="..."` trong template JS (ESLint chặn, CSP chặn): style cố định là class, giá trị động dùng
  `dyn()` + `setHtml()` của `shared/ui/dom.js` (TECH-03).
- Unit test JS (Vitest + jsdom) đặt cạnh file: `*.test.js`; `npm test`, Maven chạy ở pha `test`.

| Thư mục / file | Trách nhiệm |
|---|---|
| `app/app.js` | Khởi động, tải dữ liệu, đăng nhập, phím tắt, nhắc lịch, điều phối vẽ |
| `app/context.js` | `store`, `state`, `prefs`, tham chiếu phần tử DOM dùng chung |
| `app/view.js` | Bus vẽ lại (`view.all`, `view.header`, ...) giữa các tính năng |
| `app/navigation.js`, `app/header.js`, `app/sidebar.js` | Chuyển chế độ / kỳ, header + múi giờ, thanh bên |
| `features/auth/` | Màn hình đăng nhập / đăng ký |
| `features/calendar/` | Lưới tuần / ngày + kéo thả (`time-grid`), Tháng / Năm / Lịch biểu (`views`), popover, modal sự kiện, `items` (hàm thuần) |
| `features/assistant/` | Gõ nhanh, ngăn Trợ lý quỹ thời gian |
| `features/focus/` | Phòng Tập Trung |
| `shared/api/client.js` | Gọi `/api/v1`; lỗi đọc từ `detail` của problem+json, giữ `requestId`; 401 / 409 phát sự kiện `flowplan:unauthorized` / `flowplan:conflict` |
| `shared/calendar-engine.js` | Hàm thuần: ngày, lặp lại, `.ics`, `esc()` chống XSS |
| `shared/store.js`, `shared/preferences.js` | Store, cài đặt lưu ở trình duyệt |
| `shared/ui/` | Biểu tượng, hiệu ứng, custom select, snackbar |
| `shared/ui/dom.js` | Style động không qua thuộc tính `style="..."` (CSP chặn): `dyn({...})` trong template, `setHtml()` gán HTML rồi đặt style qua CSSOM |
| `styles/style.css` | Điểm vào CSS, `@import` các file theo khối (`calendar.css`, `auth.css`, ...) theo đúng thứ tự cascade; `responsive.css` đứng sau các khối nó ghi đè; `js-views.css` (HTML do JS sinh) đứng cuối |

Mọi chuỗi người dùng nhập phải qua `esc()` trước khi đưa vào `innerHTML`.

## 6. Triển khai

- `Dockerfile` hai bước (Maven build → JRE 21 alpine), cổng `PORT` (mặc định 8080).
- `render.yaml`: Render, health check `/api/v1/health`, `AUTH_SECRET` tự sinh, `DATABASE_URL` đặt tay.

## 7. Nợ kỹ thuật đã biết

Xem `docs/ROADMAP.md` (mục SEC, TECH). Frontend đã chia module (ARCH-11); CSS chia theo khối giao diện nhưng vẫn dùng chung biến toàn cục.
