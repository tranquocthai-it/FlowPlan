# Chiến lược kiểm thử

## 1. Bộ test môn Kiểm thử nâng cao (giữ nguyên cấu trúc)

| File | Chức năng | Test giao diện (Playwright) | Unit test |
|---|---|---|---|
| `GridTest` | Lưới lịch | TC-GRID-01, 02, 04, 10 | TC-GRID-09 |
| `ScheduleTest` | Quản lý lịch | TC-SCHEDULE-01, 03, 08, 09 | TC-SCHEDULE-02 |
| `StudioTest` | Studio / Focus Room | TC-STUDIO-01, 02, 05, 08 | TC-STUDIO-06 |

Quy tắc:

- Mỗi file đúng **4 test giao diện + 1 unit test**. Unit test có tên kết thúc bằng `Unit` (không mở trình duyệt).
- Mã TC nằm trong `description` của `@Test`; không đổi mã khi sửa test.
- Phần dùng chung (server, trình duyệt, dữ liệu mẫu, hàm tiện ích) nằm trong `BaseUiTest`.
- Thời gian cố định `2026-12-01T08:30` qua `window.__FLOWPLAN_TEST_NOW__`; dữ liệu mẫu nạp lại trước mỗi test.

## 2. Cách chạy

```bash
mvn test                               # mở Chrome thật, chậm 2 giây mỗi thao tác (trình diễn)
mvn test -Dheadless=true               # chạy ẩn, nhanh (CI) — 15 test môn học + test dự án
mvn test -Dheadless=true -DslowMo=300  # tùy chỉnh độ trễ
mvn test -Dtest=GridTest               # một file
mvn test -Dtest='GridTest,ScheduleTest,StudioTest'  # chỉ bộ test môn học
npm test                               # chỉ unit test JS (Vitest + jsdom); mvn test cũng chạy, -DskipTests bỏ qua
```

Test PostgreSQL (`JdbcDataStoreIntegrationTest`, `RelationalEventsIntegrationTest`, ARCH-09) chạy bằng Testcontainers khi máy có Docker (CI luôn có).
Không có Docker thì test này được bỏ qua, hoặc chỉ định một PostgreSQL sẵn có:

```bash
mvn test -Dtest='*IntegrationTest' -Dflowplan.test.postgres=jdbc:postgresql://localhost:5432/ \
    -Dflowplan.test.postgres.user=postgres -Dflowplan.test.postgres.password=...
```

## 3. Test bổ sung cho dự án

Đã có:

| File | Loại | Nội dung |
|---|---|---|
| `auth/web/UserTimeZoneTest` | HTTP thật (đồng hồ cố định) | "Hôm nay" theo múi giờ người dùng: đăng ký kèm múi giờ, mặc định máy chủ, đổi trong hồ sơ, múi giờ sai trả 400 (ARCH-08) |
| `persistence/JdbcDataStoreIntegrationTest` | Tích hợp (PostgreSQL 16 thật) | Flyway tạo schema cho database trống; database cũ được đánh mốc V1 rồi nâng cấp, giữ dữ liệu; database đã có cột mới vẫn nâng cấp được; khởi động lần hai không chạy lại; lưu / đọc tài khoản, sự kiện (ARCH-09) |
| `persistence/RelationalEventsIntegrationTest` | Tích hợp (PostgreSQL 16 thật) | V3 chuyển sự kiện cũ từ `payload` sang cột thật không mất trường nào, có index `(user_id, start_date)`; lưu bằng version cũ bị từ chối; `saveItems` lỗi một bản thì hoàn tác cả lô; xóa sự kiện / bộ lịch xóa luôn ngày ngoại lệ (ARCH-09) |
| `schedule/infrastructure/JsonFileOptimisticLockTest` | Unit | Chế độ file JSON: version bắt đầu 0 và tăng mỗi lần lưu, version cũ bị từ chối, không gửi version thì ghi đè (ARCH-09) |
| `shared/http/StaticAssetsTest` | HTTP thật | `index.html` trỏ tới bundle có mã băm, không còn `?v=` / script CDN, `no-cache`; bundle cache một năm `immutable`; CSP `script-src 'self'` (ARCH-11, TECH-01) |
| `schedule/web/EventOccurrenceApiTest` | HTTP thật | Bỏ / khôi phục một buổi lặp; ngày sai trả 400; tạo lại giữ trạng thái hoàn thành và ngày ngoại lệ; tạo kèm mã đang có trả 409, mã đã xóa thì tạo lại đúng mã (ARCH-11) |
| `schedule/web/EventVersionApiTest` | HTTP thật | `PUT /api/v1/events/{id}` kèm version cũ trả 409 problem+json, dữ liệu không bị ghi đè (ARCH-09) |
| `schedule/application/CalendarEngineServiceTest` | Unit (chốt hành vi) | Bung lịch: một ngày, bộ lịch ẩn, nhiều ngày bắt đầu trước khoảng, ngày bị tách, lặp tuần / ngày làm việc / tháng ngày 31 / năm, hạn lặp, ngày đã xong (ARCH-08) |
| `schedule/domain/RecurrenceTest` | Unit | Đọc mã lặp (trống, lạ), ngày khớp quy tắc (ARCH-08) |
| `schedule/domain/TimeRangeTest` | Unit | Khung giờ bận đọc khoan dung như trước, chồng lấn, không tràn qua nửa đêm (ARCH-08) |
| `schedule/domain/CalendarItemTypedTest` | Unit | Đọc ngày / lặp / giờ theo kiểu; JSON không thêm trường (ARCH-08) |
| `assistant/application/VietnameseScheduleParserTest` | Unit | Câu quá 300 ký tự bị từ chối; chuỗi lặp gây chậm regex vẫn phân tích nhanh; buổi sáng / chiều / tối và dấu thừa hai đầu tiêu đề (ARCH-07, CodeQL ReDoS) |
| `assistant/application/FreeSlotFinderTest` | Unit | Khe rảnh bỏ qua giờ bận và khe quá ngắn; khung gỡ xung đột gần nhất; ngày kín lịch không có khung (ARCH-07) |
| `assistant/application/TimeDnaAnalyzerTest` | Unit | Hai việc trùng giờ thành xung đột kèm khung gợi ý; ngày từ 6 giờ bị đánh dấu quá tải (ARCH-07) |
| `assistant/application/SmartSchedulerServiceTest` | Unit (không trình duyệt) | Bộ phân tích Gõ nhanh: ngày, giờ, lặp, địa điểm, task, Unicode NFD; hồi quy BUG-01 (TEST-01) |
| `auth/application/AuthServiceSessionTest` | Unit (đồng hồ giả) | Gia hạn phiên giữ lựa chọn "Ghi nhớ", không vượt hạn tối đa (SEC-06) |
| `architecture/ArchitectureTest` | Kiến trúc (ArchUnit) | Phân tầng trong từng tính năng, domain không biết servlet / JDBC, `shared` không phụ thuộc tính năng, schedule không phụ thuộc auth / assistant, chỉ filter xác thực đọc token, không vòng, không service locator, chỉ `AppConfig` đọc env, không gọi giờ hệ thống trực tiếp, log qua SLF4J, servlet chỉ nằm trong `shared.http` (ARCH-03, ARCH-04, ARCH-06, ARCH-10, ARCH-12) |
| `shared/http/RouterTest` | Unit | Router khớp đường dẫn, tham số, ưu tiên route khai báo trước, 404 / 405 (ARCH-05) |
| `config/OpenApiContractTest` | Hợp đồng API (HTTP thật) | 23 thao tác `/api/v1`: route, trường DTO và phản hồi thật (cả trường lồng nhau) khớp `openapi.yaml` (ARCH-05) |
| `shared/http/DocsServletTest` | HTTP thật | `/docs` trả Swagger UI và spec, từ chối đường dẫn ngoài danh sách (ARCH-05) |
| `auth/application/TokenVersionTest` | Unit (đồng hồ cố định) | Đăng xuất mọi nơi thu hồi mọi token, gia hạn không cứu token đã thu hồi, token 4 phần cũ tính là phiên bản 0 (SEC-07) |
| `auth/web/AuthenticationFilterTest` | HTTP thật (bắt buộc đăng nhập) | Chưa đăng nhập: API dữ liệu v1 trả 401 problem+json, health và `auth/me` vẫn mở; `logout-all` thu hồi phiên thiết bị khác; `logout-all` cần đăng nhập (ARCH-10, SEC-07) |
| `auth/application/LoginThrottleTest` | Unit | Khóa sau 5 lần sai, hết khóa sau 15 phút, đúng mật khẩu xóa bộ đếm, khác địa chỉ không bị khóa (SEC-03) |
| `shared/http/filter/SecurityHeadersTest` | HTTP thật | CSP và header bảo mật trên trang / API / docs; chỉ `/docs` được style inline (TECH-03); HSTS chỉ khi HTTPS; đăng nhập bị khóa trả 429 (ARCH-10, SEC-03) |
| `regression/ContentSecurityPolicyUiTest` | Giao diện | Trang chính, Gõ nhanh, Insights và `/docs` không bị CSP chặn (ARCH-10) |
| `regression/InlineStyleCspRegressionTest` | Giao diện | Server gửi `style-src` không `'unsafe-inline'`; đi qua 5 chế độ lịch, Tasks, tìm kiếm, popover, modal, Gõ nhanh, Trợ lý, thêm bộ lịch, Phòng Tập Trung dưới CSP đó: không vi phạm CSP, thẻ sự kiện vẫn đúng vị trí, không còn style động chưa áp (TECH-03) |
| `shared/ui/dom.test.js` (JS) | Unit (Vitest + jsdom) | `dyn()` không sinh `style=`; `setHtml()` đặt style qua CSSOM rồi gỡ thuộc tính tạm; giá trị lạ không chèn được khai báo khác; bỏ qua null (TECH-03) |
| `shared/http/LegacyApiRemovedTest` | HTTP thật | 9 đường API cũ (`/api/health`, `/api/auth/*`, `/api/events`, `/api/calendars`, `/api/schedule/*`) trả 404 problem+json; tạo sự kiện qua đường cũ không ghi gì, `/api/v1` vẫn chạy (ARCH-12) |
| `shared/http/ApiErrorResponseTest` | API (HTTP thật) | Lỗi 500 (đồng hồ hỏng giả lập) không lộ chi tiết, log có `requestId`; JSON hỏng trả 400; 404 / 400 dạng problem+json; header `X-Request-Id` (ARCH-04, SEC-08) |
| `config/CompositionRootTest` | Unit | Hai context độc lập, không gian người dùng mới và "hôm nay" dùng `Clock` truyền vào (ARCH-02) |
| `config/AppConfigTest` | Unit | Đọc biến môi trường, giá trị mặc định, báo đủ lỗi; production thiếu database / `AUTH_SECRET` thì không khởi động; không lộ bí mật (ARCH-01, SEC-01, SEC-09) |
| `shared/time/UserTimeTest` | Unit (đồng hồ cố định) | "Hôm nay" theo múi giờ người dùng, không theo UTC của máy chủ (BUG-05) |
| `shared/storage/AtomicJsonFileTest` | Unit | Ghi nguyên tử, `.bak`, lỗi giữa chừng không làm hỏng file cũ (SEC-02) |
| `schedule/infrastructure/JsonFileStorageRegressionTest` | Unit (file tạm) | Hồi quy SEC-02: file JSON hỏng được giữ lại, khôi phục từ `.bak` |
| `regression/ApiV1FrontendRegressionTest` | Giao diện | Tải trang, xóa một buổi lặp + Hoàn tác, Gõ nhanh, Time DNA, khe rảnh chỉ gọi `/api/v1`; sửa sự kiện đã bị đổi ở nơi khác thì hộp thoại báo xung đột, không ghi đè (ARCH-11) |
| `regression/AccountMenuRegressionTest` | Giao diện (server bắt buộc đăng nhập, 2 trình duyệt) | "Đăng xuất mọi nơi" đưa máy này về màn đăng nhập và thu hồi phiên ở máy khác; đổi múi giờ trong menu lưu vào hồ sơ (ARCH-11, SEC-07) |
| `shared/store.test.js` (JS) | Unit (Vitest) | Store: một đối tượng `state`, `set` gộp thay đổi và chỉ báo khóa vừa đổi, `update`, hủy đăng ký (ARCH-11) |
| `features/calendar/items.test.js` (JS) | Unit (Vitest) | `upsertItem` thay đúng bản cùng mã (giữ thứ tự, không sửa mảng cũ) hoặc thêm lên đầu; `removeItem` (ARCH-11) |
| `shared/api/client.test.js` (JS) | Unit (Vitest + jsdom) | Gọi `/api/v1`, gửi `version` khi sửa; 409 ném lỗi với câu của server + phát `flowplan:conflict`; 401 ngoài nhóm auth phát `flowplan:unauthorized`; 204 trả `null` (ARCH-11) |
| `shared/calendar-engine.test.js` (JS) | Unit (Vitest) | Chốt hành vi trước khi chuyển chỗ: `esc()` chống chèn HTML, đầu tuần Thứ Hai và cộng ngày qua tháng, bung lặp tuần bỏ ngày đã tách (ARCH-11) |
| `regression/QuickAddRegressionTest` | Giao diện (Playwright, kế thừa `BaseUiTest`) | Hồi quy Gõ nhanh: BUG-01 mốc ngày, BUG-02 gợi ý bộ lịch, BUG-03 không mô tả tự sinh, BUG-04 dropdown không đè chip |

Dự kiến (giai đoạn 3):

| Tầng | Công cụ | Đặt ở |
|---|---|---|
| Unit Java | TestNG | cùng package với lớp được test, vd `src/test/java/com/flowplan/schedule/application/` |
| Hồi quy giao diện | Playwright, kế thừa `BaseUiTest` | `src/test/java/com/flowplan/regression/` |
| Unit JS | Vitest + jsdom | cạnh file nguồn trong `src/main/frontend/src`, tên `*.test.js` (có từ ARCH-11) |
| Tích hợp API | `HttpClient` / REST Assured, server in-memory | `src/test/java/com/flowplan/api/` |
| Tích hợp DB | Testcontainers + PostgreSQL | `src/test/java/com/flowplan/<tính năng>/infrastructure/` |
| Khả năng truy cập | axe-core qua Playwright | `src/test/java/com/flowplan/a11y/` |

Không thêm test vào 3 file môn học; test mới đặt ở các package trên.

## 4. Quy tắc viết test

- Cấu trúc Arrange / Act / Assert; mỗi test độc lập, không phụ thuộc thứ tự chạy.
- Sửa lỗi phải kèm test tái hiện lỗi (đỏ trước, xanh sau).
- Không sửa assertion của test cũ để "cho qua"; nếu hành vi đổi có chủ đích, ghi lý do trong PR.
- Không bỏ qua (`skip`, `enabled = false`) test đang lỗi để CI xanh.
