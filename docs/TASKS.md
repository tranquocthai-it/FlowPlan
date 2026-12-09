# Nhiệm vụ và tiến độ

> File sống, cập nhật sau **mỗi** yêu cầu hoàn thành (AI agent tự cập nhật, không cần nhắc).
> Phiên làm việc mới đọc file này đầu tiên để biết đang ở đâu và làm tiếp gì.
> Danh sách tổng nằm ở `docs/ROADMAP.md`; file này chỉ theo dõi việc đang chạy.

**Cập nhật lần cuối:** 2026-12-09
**Giai đoạn hiện tại:** Giai đoạn 0 — Nền móng repo (gần xong: còn bảo vệ nhánh, GitHub Issue)
**Kế hoạch tổng:** 8 giai đoạn, khoảng 15 tuần (tài liệu "FlowPlan — Quy trình hoàn thiện dự án")

## Đang làm

| Việc | Trạng thái | Ghi chú |
|---|---|---|
| Giai đoạn 0: ESLint + Prettier, sửa CodeQL, gom nhóm Dependabot | Xong ở local, chờ chủ dự án push | ESLint ban đầu: 1 lỗi (biến thừa `totalHeight`, đã xóa); Prettier: 11/12 file lệch định dạng, đã định dạng lại; test 15/15 đạt |

## Việc tiếp theo (theo thứ tự)

1. Giai đoạn 0: bật bảo vệ nhánh `main` (bắt buộc job CI, CodeQL, frontend xanh) trên GitHub.
2. Giai đoạn 0: chuyển các mục ROADMAP thành GitHub Issue.
3. Giai đoạn 1: BUG-01 + TEST-01 (test parser trước, rồi sửa mốc ngày).
4. Cập nhật ROADMAP theo kết quả đánh giá 2026-12-09 (hạ SEC-04, thêm lỗi cookie `/me`, thu hồi token,
   lộ thông tin lỗi 500, ảnh base64 trong user, múi giờ server).
5. Sau khi giai đoạn 0 xong: bắt đầu ARCH-01 (xem `docs/ROADMAP.md` mục 4b).

## Đang chờ chủ dự án

- Áp các commit (`git am`) và push `main`; sau đó comment `@dependabot rebase` trên PR #4.
- Merge lần lượt các PR Dependabot đang xanh (#1–#3, #5–#9), chờ CI xanh giữa mỗi lần. Từ tuần sau Dependabot gom thành 3 PR nhóm (maven, actions, npm).

## Ghi chú cho phiên sau

- Làm việc trên máy chủ dự án qua thư mục `D:\DuAn\FlowPlan`; commit cần quyền xóa file khóa trong `.git`.
- Bộ test chạy ẩn: `./mvnw verify -Dheadless=true` — 15/15 đạt, khoảng 21 giây, Spotless sạch (2026-12-09).
- Frontend: `npm ci`, `npm run lint`, `npm run format:check` (Node 22). `node_modules/` đã vào `.gitignore`.
- Công cụ remote không được ghi `.github/workflows/`, `.github/dependabot.yml`, `.mvn/` trên máy: chuẩn bị patch cho chủ dự án tự áp.
- GitHub đã liên kết; agent chỉ đọc được (push, merge, comment bị từ chối 403 vì GitHub App Claude chưa cài cho repo).
- CodeQL Java từng đỏ vì `mvnw` (bản only-script dùng wget) không tải được Maven dưới tracer CodeQL; đã thêm bước `./mvnw -B -q --version` trước `init`.

## Nhật ký (mới nhất ở trên)

| Ngày | Việc đã làm | Commit |
|---|---|---|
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
