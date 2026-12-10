# Changelog

Mọi thay đổi đáng chú ý được ghi ở đây. Định dạng theo [Keep a Changelog](https://keepachangelog.com/vi/1.1.0/),
phiên bản theo [Semantic Versioning](https://semver.org/lang/vi/).

## [Chưa phát hành]

### Thêm
- Menu tài khoản: nút "Đăng xuất mọi nơi" và ô chọn múi giờ (lưu vào hồ sơ) (ARCH-11, SEC-07).
- Sửa sự kiện mà nơi khác vừa lưu bản mới hơn thì báo xung đột thay vì ghi đè; lịch tự tải lại bản mới (ARCH-11).
- Khóa lạc quan cho sự kiện: API trả `version`, `PUT /api/v1/events/{id}` kèm `version` cũ nhận 409 thay vì ghi đè bản người khác vừa sửa (ARCH-09, #48).
- Múi giờ riêng cho mỗi tài khoản: trình duyệt gửi khi đăng ký, sửa được qua `PUT /api/v1/auth/profile`; "hôm nay" của trợ lý lịch tính theo múi giờ đó (ARCH-08, #47).
- Đăng xuất mọi nơi: `POST /api/v1/auth/logout-all` thu hồi mọi phiên của tài khoản trên mọi thiết bị (`tokenVersion`, SEC-07, #29).
- Header bảo mật cho mọi phản hồi: Content-Security-Policy, chặn nhúng iframe, `nosniff`, HSTS khi chạy HTTPS (ARCH-10, #49).
- Giấy phép MIT.
- Bộ tài liệu dự án: `CLAUDE.md`, `CONTRIBUTING.md`, `docs/TASKS.md`, `docs/ARCHITECTURE.md`, `docs/TESTING.md`, ADR, mẫu PR / Issue.
- `docs/ROADMAP.md`: danh sách lỗi, nâng cấp và tính năng.
- Test: tùy chọn `-Dheadless` và `-DslowMo`.
- Unit test cho bộ phân tích Gõ nhanh tiếng Việt (TEST-01, #27) và test hồi quy giao diện BUG-01, tách riêng khỏi bộ test môn học.
- Spotless (palantir-java-format) kiểm tra định dạng Java trong `mvn verify`.
- Maven Wrapper, `.gitattributes`, `.editorconfig`; CI GitHub Actions, CodeQL, Dependabot.
- ESLint + Prettier cho JS/CSS frontend, chạy trong CI (job `frontend`); Dependabot theo dõi npm, gom nhóm bản cập nhật.

### Bảo mật
- CSP bỏ `'unsafe-inline'` ở `style-src` cho giao diện: giao diện không còn sinh thuộc tính `style="..."`, style động đặt qua CSSOM; chỉ Swagger UI tại `/docs` còn được style inline (TECH-03, #39).

### Đã xóa
- API cũ ngoài `/api/v1` (`/api/auth`, `/api/events`, `/api/calendars`, `/api/schedule`, `/api/health`): giao diện đã chuyển hết sang `/api/v1`; gọi đường cũ nhận 404 problem+json. Health check của `render.yaml` chuyển sang `/api/v1/health` (ARCH-12, #51).

### Thay đổi
- Mã giao diện chia module theo tính năng (`app/`, `features/`, `shared/`) với store nhỏ thay biến trạng thái toàn cục; ESLint chặn import sai tầng; CSS tách theo khối giao diện; unit test JS bằng Vitest chạy trong Maven (ARCH-11 phần 3, #50).
- Giao diện build bằng Vite (Maven tự tải Node và build ở `generate-resources`): mã nguồn ở `src/main/frontend`, bản build ở `target/webapp`; tên file có mã băm thay cho `?v=` sửa tay, file có mã băm cache một năm; GSAP đóng gói cùng ứng dụng thay vì tải từ CDN, CSP chỉ cho script của chính trang. Bỏ `web.xml` không dùng (ARCH-11 phần 2, TECH-01).
- Giao diện chuyển sang gọi API `/api/v1`; v1 thêm bỏ / khôi phục một buổi lặp (`/events/{id}/exclusions`) và tạo lại sự kiện vừa xóa giữ đúng mã cũ (ARCH-11 phần 1, #50).
- Sự kiện trong PostgreSQL / MySQL lưu ở bảng `fp_events` có cột thật (ngày `DATE`, giờ `TIME`, `version`) và bảng `fp_event_occurrence_overrides` (ngày đã xong, ngày tách chuỗi); migration V3 chuyển dữ liệu từ cột `payload` cũ. Dời một buổi của chuỗi lặp và xóa bộ lịch chạy trong một transaction (ARCH-09 phần 2, #48).
- Schema database do Flyway quản lý (`db/migration`), có test tích hợp trên PostgreSQL thật bằng Testcontainers (ARCH-09 phần 1, #48).
- Lịch tính bằng `LocalDate` với value object `Recurrence`, `TimeRange` thay cho so sánh chuỗi; bỏ hàm định dạng nhãn không dùng phía server (ARCH-08 phần 1, #47).
- Gõ nhanh giới hạn 300 ký tự và bỏ các regex chạy chậm trên dữ liệu người dùng (CodeQL polynomial ReDoS, ARCH-07).
- Trợ lý lịch tách thành `VietnameseScheduleParser`, `TimeDnaAnalyzer`, `FreeSlotFinder`; `SmartSchedulerService` chỉ còn là cửa vào (ARCH-07, #46).
- Xác thực làm một lần trong filter cho `/api/*`; khi bắt buộc đăng nhập, request chưa đăng nhập trả 401 trước khi vào servlet (ARCH-10, #49).
- Code backend chia gói theo tính năng `auth`, `schedule`, `assistant` (mỗi tính năng có web / application / domain / infrastructure) và `shared`; ArchUnit kiểm tra luật mới. Bỏ khai báo servlet cũ không dùng trong `web.xml` (ARCH-06, #45).
- API `/api/v1` (tài khoản, sự kiện, bộ lịch, trợ lý lịch, health): router khai báo, DTO riêng, hợp đồng `openapi.yaml` có test kiểm tra, tài liệu Swagger UI tại `/docs`; API cũ giữ nguyên tới khi frontend chuyển (ARCH-05, #44).
- Log qua SLF4J + Logback, mỗi request API có mã tra cứu `X-Request-Id`; `LOG_FORMAT=json` cho production. Mọi lỗi API trả `application/problem+json` (ARCH-04, #43).
- ArchUnit kiểm tra luật phân tầng trong `mvn verify`; sửa 2 chỗ vi phạm có sẵn: servlet lưu hồ sơ thẳng qua repository, repository gọi ngược tầng service (ARCH-03, #42).
- Servlet nhận service qua constructor từ một composition root; bỏ singleton `AppContext` và trạng thái tĩnh của `UserTime` trong mã chính (ARCH-02, #41).
- Cấu hình đọc một lần vào `AppConfig`, báo đủ lỗi rồi dừng khi sai (ARCH-01, #40).

### Sửa lỗi
- Đăng nhập sai 5 lần liên tiếp thì bị khóa 15 phút (HTTP 429), chống dò mật khẩu (SEC-03, #25).
- Lỗi 500 không còn gửi thông báo nội bộ của Java cho trình duyệt; người dùng nhận câu chung kèm mã tra cứu, chi tiết ghi trong log (SEC-08, #30). Gửi JSON hỏng trả 400 thay vì 500.
- Gõ nhanh gợi ý bộ lịch theo nội dung câu thay vì luôn chọn "Lịch cá nhân" (BUG-02, #21) và không còn tự thêm mô tả "Tạo nhanh từ câu lệnh…" (BUG-03, #22).
- Khi `APP_ENV=production`, server từ chối khởi động nếu thiếu database hoặc `AUTH_SECRET` (≥ 32 ký tự), tránh mất dữ liệu trên hosting miễn phí và khóa ký yếu (SEC-01 #19, SEC-09 #62).
- Server xác định "hôm nay" theo múi giờ Việt Nam (cấu hình qua `APP_TIMEZONE`) thay vì UTC của máy chủ; API không còn dùng mốc cứng 01/12/2026 khi client không gửi ngày (BUG-05, #31).
- Đăng nhập: `/api/auth/me` gia hạn phiên theo đúng lựa chọn "Ghi nhớ", tối đa 30 ngày kể từ lúc đăng nhập; trước đây mọi phiên bị đổi thành 90 ngày và kéo dài mãi (SEC-06, #28).
- Ghi file JSON nguyên tử (file tạm + đổi tên), giữ bản `.bak`; file hỏng được giữ lại và tự khôi phục từ `.bak` thay vì bị coi là rỗng rồi ghi đè (SEC-02, #20).
- Gõ nhanh: "thứ X", "ngày mai"… tính từ hôm nay thay vì ngày đang xem trên lịch (BUG-01, #18).

### Thay đổi
- Cấu hình: `AppConfig` đọc mọi biến môi trường một lần, báo đủ lỗi rồi dừng (thay `StartupChecks`); `APP_TIMEZONE` hoặc `PORT` sai giờ làm server dừng thay vì lặng lẽ dùng mặc định; khóa ký không còn suy ra từ `DATABASE_URL` (ARCH-01, #40).
- "Ghi nhớ đăng nhập" giữ phiên 30 ngày thay vì 90 ngày.
- Nâng cấp thư viện: Tomcat 11, Servlet API 6.1, Jackson 2.23, HikariCP 7, Playwright 1.65, TestNG 7.12, Spotless 3, Maven 3.10.2; GitHub Actions lên bản mới (checkout 7, setup-java 6, codeql-action 4…).
- Sửa `mvn compile exec:java` không chạy được do thiếu Servlet API (scope `provided`) trên classpath.
- Định dạng lại toàn bộ code Java và JS/CSS frontend.
- CodeQL tải Maven trước khi bật bộ theo dõi build (sửa lỗi với codeql-action v4).
- Gõ nhanh tiếng Việt hiểu thêm "giờ", "phút", "từ … đến …", chuẩn hóa Unicode NFC.
- Giao diện modal Gõ nhanh có dropdown chọn bộ lịch.
- Bộ test giao diện dùng chung `BaseUiTest`, ngắn gọn hơn.
