# FlowPlan Studio

[![CI](https://github.com/tranquocthai-it/FlowPlan/actions/workflows/ci.yml/badge.svg)](https://github.com/tranquocthai-it/FlowPlan/actions/workflows/ci.yml)
[![CodeQL](https://github.com/tranquocthai-it/FlowPlan/actions/workflows/codeql.yml/badge.svg)](https://github.com/tranquocthai-it/FlowPlan/actions/workflows/codeql.yml)

Ứng dụng web **quản lý lịch trình cá nhân** kèm **Phòng Tập Trung Sâu (Focus Room)** — quản lý sự kiện, việc cần làm, nhiều bộ lịch, cùng trợ lý lịch trình thông minh hiểu tiếng Việt.

## Tính năng

- **Lịch đa chế độ xem** — 5 chế độ xem, kéo-thả để tạo / di chuyển sự kiện trên lưới thời gian, sự kiện lặp lại, nhắc nhở.
- **Bộ lịch của tôi** — nhiều bộ lịch, bật/tắt hiển thị, đổi màu.
- **Việc cần làm** — đánh dấu hoàn thành, nhân bản, xoá có hoàn tác.
- **Trợ lý thông minh**
  - Thêm nhanh bằng câu tiếng Việt tự nhiên (vd: *"Họp nhóm 9h sáng thứ 2 tuần sau"*).
  - **Weekly Time DNA** — phân tích phân bổ thời gian trong tuần.
  - Gợi ý **khung giờ trống** tốt nhất và tự **giải quyết xung đột** lịch.
- **Focus Room** — đồng hồ tập trung, Zen mode, mở trực tiếp từ một sự kiện.
- **Tài khoản người dùng** — đăng ký / đăng nhập, dữ liệu lịch tách riêng cho từng người.
- Giao diện responsive (desktop & mobile).

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Backend | Java 21, Jakarta Servlet 6.1, Embedded Apache Tomcat 11, Jackson |
| Frontend | HTML / CSS / JavaScript thuần (ES modules), GSAP |
| Lưu trữ | File JSON (mặc định) hoặc PostgreSQL / MySQL qua HikariCP |
| Kiểm thử | TestNG + Playwright Java (E2E) |
| Build / Deploy | Maven, Docker, Render.com |

## Cấu trúc thư mục

```
src/
├── main/
│   ├── java/com/flowplan/
│   │   ├── FlowPlanServer.java   # Điểm khởi chạy (Embedded Tomcat)
│   │   ├── config/               # AppConfig (biến môi trường) + AppContext (khởi tạo service & kho lưu trữ)
│   │   ├── filter/               # UTF-8 & CORS cho /api/*
│   │   ├── model/                # Đối tượng dữ liệu
│   │   ├── repository/           # Lưu trữ JSON / JDBC
│   │   ├── service/              # Nghiệp vụ, xác thực, trợ lý lịch thông minh
│   │   ├── servlet/              # REST API
│   │   └── util/
│   └── frontend/                 # Giao diện: index.html + src/ (app/, features/, shared/, styles/), Vite build ra target/webapp
└── test/java/com/flowplan/       # GridTest, ScheduleTest, StudioTest
```

## Chạy dự án

**Yêu cầu:** JDK 21 (không cần cài Maven, dùng Maven Wrapper `./mvnw` hoặc `mvnw.cmd` trên Windows)

```bash
./mvnw compile exec:java
```

Mở trình duyệt tại <http://localhost:8080>.

Lần build đầu Maven tự tải Node vào `target/node` rồi build giao diện bằng Vite ra `target/webapp` (ARCH-11), không
cần cài Node. Chạy lớp `com.flowplan.FlowPlanServer` từ IntelliJ IDEA cũng được, sau khi đã chạy một lần
`./mvnw generate-resources` (hoặc `npm ci && npm run build`) để có `target/webapp`.

Sửa giao diện có tải lại tức thì: chạy backend như trên, rồi `npm run dev` và mở <http://localhost:5173>
(dev server chuyển `/api`, `/docs` sang cổng 8080).

### Chạy bằng Docker

```bash
docker build -t flowplan .
docker run -p 8080:8080 -v flowplan-data:/app/data flowplan
```

## Biến môi trường

| Biến | Mặc định | Mô tả |
|---|---|---|
| `PORT` | `8080` | Cổng HTTP |
| `FLOWPLAN_DATA_DIR` | `./data` | Thư mục lưu dữ liệu JSON |
| `AUTH_REQUIRED` | `true` | Bắt buộc đăng nhập (`false` để tắt) |
| `AUTH_SECRET` | tự sinh vào `data/.auth-secret` | Khoá ký token đăng nhập |
| `DATABASE_URL` / `JDBC_DATABASE_URL` | — | Nếu có, dùng PostgreSQL / MySQL thay cho file JSON |
| `APP_ENV` | — | Đặt `production` khi deploy: bắt buộc có `DATABASE_URL` và `AUTH_SECRET` (≥ 32 ký tự), thiếu thì server không khởi động |
| `APP_TIMEZONE` | `Asia/Ho_Chi_Minh` | Múi giờ dùng khi server tự xác định "hôm nay" |
| `LOG_FORMAT` | `text` | `text` (đọc bằng mắt) hoặc `json` (mỗi dòng một JSON, cho production) |
| `DB_USER`, `DB_PASSWORD` | — | Thông tin đăng nhập database (nếu không có trong URL) |

## REST API

Mọi endpoint nằm dưới `/api/v1`; hợp đồng đầy đủ ở `src/main/resources/openapi.yaml`, xem bằng Swagger UI tại `/docs`.
Đường dẫn `/api/*` khác (API cũ, đã xóa) trả 404.

| Endpoint | Mô tả |
|---|---|
| `GET /api/v1/health` | Kiểm tra trạng thái server |
| `/api/v1/auth/register`, `/login`, `/logout`, `/logout-all`, `/me`, `/profile` | Xác thực, phiên và hồ sơ |
| `/api/v1/events` | CRUD sự kiện; `/{id}/move`, `/duplicate`, `/toggle-complete`, `/exclusions`, `/reset` |
| `/api/v1/calendars` | Bộ lịch; `/{id}/color`, `/{id}/toggle-visibility` |
| `POST /api/v1/assistant/parse` | Phân tích câu tiếng Việt thành sự kiện |
| `GET /api/v1/assistant/insights` | Weekly Time DNA |
| `GET /api/v1/assistant/free-slots` | Tìm khung giờ trống |

## Tài liệu dự án

| File | Nội dung |
|---|---|
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Kiến trúc, các tầng, luồng dữ liệu |
| [`docs/TESTING.md`](docs/TESTING.md) | Chiến lược và cách chạy kiểm thử |
| [`docs/adr/`](docs/adr/) | Các quyết định kiến trúc |
| [`docs/design/`](docs/design/) | Bản thiết kế (kiến trúc đích, tính năng lớn) |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | Quy tắc làm việc, quy trình kiểm soát thay đổi |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | Lỗi, nâng cấp, tính năng theo mức ưu tiên |
| [`docs/TASKS.md`](docs/TASKS.md) | Việc đang làm và tiến độ |
| [`CHANGELOG.md`](CHANGELOG.md) | Lịch sử thay đổi |

## Kiểm thử

```bash
mvn test                    # mở Chrome để trình diễn
mvn test -Dheadless=true    # chạy ẩn, nhanh
```

Bộ test gồm unit test và E2E (Playwright) cho lưới lịch, quản lý sự kiện và Focus Room. Lần chạy đầu Playwright sẽ tự tải trình duyệt.

## Triển khai

Dự án có sẵn `render.yaml` để deploy lên [Render](https://render.com) bằng Docker (health check tại `/api/v1/health`). File này đặt `APP_ENV=production`, nên phải đặt `DATABASE_URL` (vd PostgreSQL miễn phí của Neon hoặc Supabase) thì server mới khởi động; ổ đĩa của Render gói miễn phí bị xóa mỗi lần deploy.
