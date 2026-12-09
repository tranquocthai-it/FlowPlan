# Nhiệm vụ và tiến độ

> File sống, cập nhật sau **mỗi** yêu cầu hoàn thành (AI agent tự cập nhật, không cần nhắc).
> Phiên làm việc mới đọc file này đầu tiên để biết đang ở đâu và làm tiếp gì.
> Danh sách tổng nằm ở `docs/ROADMAP.md`; file này chỉ theo dõi việc đang chạy.

**Cập nhật lần cuối:** 2026-12-09
**Giai đoạn hiện tại:** Giai đoạn 1 — Sửa lỗi và an toàn dữ liệu (giai đoạn 0 xong 2026-12-09)
**Kế hoạch tổng:** 8 giai đoạn, khoảng 15 tuần (tài liệu "FlowPlan — Quy trình hoàn thiện dự án")

## Đang làm

| Việc | Trạng thái | Ghi chú |
|---|---|---|
| BUG-05 (#31) | PR mở, chờ CI | 3 test mới, tổng 62 test xanh |

## Việc tiếp theo (theo thứ tự)

1. Giai đoạn 1: SEC-01 (#19) bắt buộc DB khi deploy; thử deploy Render với Tomcat 11.
2. Giai đoạn 1: BUG-02, BUG-03, BUG-04 (#21–#23).

## Đang chờ chủ dự án

- Không có.

## Ghi chú cho phiên sau

- Agent làm việc trên bản clone trong container, push nhánh và mở PR trực tiếp; chủ dự án `git pull` để đồng bộ máy (`D:\DuAn\FlowPlan`).
- Test mới của dự án đặt riêng (`com.flowplan.service`, `com.flowplan.regression`), không đụng 3 file môn học (yêu cầu của chủ dự án).
- Bộ test chạy ẩn: `./mvnw verify -Dheadless=true` — 62/62 đạt (15 môn học + 47 dự án, 2026-12-09); trước đó 15/15, khoảng 21 giây, Spotless sạch (2026-12-09). Job CI build mất khoảng 10 phút sau khi nâng Playwright (tải trình duyệt mới).
- Frontend: `npm ci`, `npm run lint`, `npm run format:check` (Node 22). `node_modules/` đã vào `.gitignore`.
- Công cụ remote không được ghi `.github/workflows/`, `.github/dependabot.yml`, `.mvn/` trên máy: chuẩn bị patch cho chủ dự án tự áp.
- Claude GitHub App đã cài cho tài khoản tranquocthai-it (2026-12-09): agent push nhánh, mở và merge PR được. Agent không gửi được lệnh `@dependabot …` (bị bộ lọc chặn): khi PR Dependabot cần rebase hoặc sửa, agent mở PR thay thế rồi đóng PR cũ.
- Quy trình: mỗi thay đổi qua nhánh + PR (squash merge), commit đứng tên tranquocthai-it, không dòng ghi công AI.
- CodeQL Java từng đỏ vì `mvnw` (bản only-script dùng wget) không tải được Maven dưới tracer CodeQL; đã thêm bước `./mvnw -B -q --version` trước `init`.

## Nhật ký (mới nhất ở trên)

| Ngày | Việc đã làm | Commit |
|---|---|---|
| 2026-12-09 | BUG-05: `util/UserTime` theo `APP_TIMEZONE` (mặc định Asia/Ho_Chi_Minh) thay `LocalDate.now()` và mốc cứng `DEFAULT_TODAY` ở servlet; 3 unit test | `fix: use the user's time zone for server-side today` |
| 2026-12-09 | SEC-06: token có cờ ghi nhớ + lúc đăng nhập, `/me` gia hạn đúng cờ, hạn tối đa 30 ngày; `AuthService` nhận `Clock`; token cũ vẫn hợp lệ; 4 unit test | `fix: renew sessions without overriding remember-me` |
| 2026-12-09 | SEC-02: `AtomicJsonFile` (ghi nguyên tử, `.bak`, giữ file hỏng `.corrupt-*`), dùng cho lịch và người dùng; 3 test hồi quy (đỏ trước khi sửa) + 4 unit test. Phát hiện thêm SEC-09 (#62) | `fix: write JSON storage files atomically` |
| 2026-12-09 | Giai đoạn 0 xong (bảo vệ nhánh, dọn nhánh). BUG-01: client gửi hôm nay làm mốc, ngày đang xem chỉ làm ngày mặc định; TEST-01: 32 unit test bộ phân tích; 1 test hồi quy giao diện (đỏ trước khi sửa) | `fix: anchor quick add relative dates to today` |
| 2026-12-09 | Tạo 42 GitHub Issue (#18–#59) từ ROADMAP, nhãn loại / P0–P3 / size, 7 milestone theo giai đoạn 1–7; thêm cột Issue vào ROADMAP | `docs: link roadmap items to GitHub issues` |
| 2026-12-09 | ROADMAP: đánh dấu TEST-02 xong, hạ SEC-04 xuống P2, thêm SEC-06/07/08, BUG-05, TECH-04 từ kết quả đánh giá | `docs: update roadmap with review findings` |
| 2026-12-09 | Xử lý PR Dependabot: merge #11 (Actions); thay #12 bằng #14 (Tomcat 11, Playwright 1.65, Spotless 3, định dạng lại Java; 15/15 test); #13 sửa 5 lỗi luật `no-useless-assignment` của ESLint 10; thay #10 bằng #15 (ESLint 10) | #11, #13, #14, #15 |
| 2026-12-09 | Giai đoạn 0: thêm ESLint + Prettier (đo trước: ESLint 1 lỗi, Prettier 11 file lệch), định dạng lại frontend, job CI `frontend`; sửa CodeQL tải Maven trước tracer; Dependabot gom nhóm và theo dõi npm | `ci: pre-download Maven…`, `build: add ESLint…`, `style: format frontend…`, `ci: lint and format-check…` |
| 2026-12-09 | Đính chính: run đỏ thuộc PR Dependabot #4 (codeql-action v4), không phải `main`; các run xanh trước đó là của các PR Dependabot khác. `main` (`a81d29a`) xanh | — |
| 2026-12-09 | Điều tra run 48239402686: CI xanh; CodeQL Java lỗi tải Maven dưới tracer CodeQL; đưa cách sửa cho chủ dự án | — |
| 2026-12-09 | Thêm `LICENSE` (MIT, đứng tên tranquocthai-it) theo đồng ý của chủ dự án; chủ dự án đã push, CI có 1 workflow đỏ | `docs: add MIT license` |
| 2026-12-09 | Commit Maven Wrapper, CI, CodeQL, Dependabot (chủ dự án tự đặt file vào thư mục được bảo vệ) | `ci: add Maven Wrapper, CI workflow, CodeQL and Dependabot` |
| 2026-12-09 | Giai đoạn 0 (phần 1): `.gitattributes`, `.editorconfig`; Spotless + định dạng lại Java; sửa `mvn exec:java`; chuẩn bị CI, CodeQL, Dependabot, Maven Wrapper | `132efdc`, `8643eb5`, `a204c21` |
| 2026-12-09 | Chủ dự án duyệt kiến trúc đích; ADR 0002–0007 chuyển sang Đã chấp nhận | `bdfcba8` |
| 2026-12-09 | Viết thiết kế kiến trúc đích (10 tiêu chí, cấu trúc gói, lộ trình ARCH-01…12) và ADR 0002–0007; thêm mục ARCH vào ROADMAP | `docs: add target architecture design and ADRs 0002-0007` |
| 2026-12-09 | Nhận xét kiến trúc hiện tại (không đổi code); đề xuất đã nằm trong kế hoạch giai đoạn 2 | — |
| 2026-12-09 | Chuyển `ROADMAP.md` vào `docs/`, sửa đường dẫn liên quan; gốc repo chỉ giữ file theo chuẩn GitHub / công cụ | `docs: move ROADMAP into docs/` |
| 2026-12-09 | Dựng bộ tài liệu: CLAUDE.md, CONTRIBUTING.md, CHANGELOG.md, docs/TASKS.md, docs/ARCHITECTURE.md, docs/TESTING.md, ADR 0001, mẫu PR / Issue | `docs: add project documentation set…` |
| 2026-12-09 | Rút gọn bộ test: tách `BaseUiTest`, thêm `-Dheadless` / `-DslowMo` | `6a58bf3` |
| 2026-12-09 | Commit phần code Gõ nhanh, giao diện modal và ROADMAP | `03ded52` |
| 2026-12-09 | Đánh giá dự án và ROADMAP; lập kế hoạch 8 giai đoạn | — |
