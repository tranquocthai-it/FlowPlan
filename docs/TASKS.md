# Nhiệm vụ và tiến độ

> File sống, cập nhật sau **mỗi** yêu cầu hoàn thành (AI agent tự cập nhật, không cần nhắc).
> Phiên làm việc mới đọc file này đầu tiên để biết đang ở đâu và làm tiếp gì.
> Danh sách tổng nằm ở `docs/ROADMAP.md`; file này chỉ theo dõi việc đang chạy.

**Cập nhật lần cuối:** 2026-12-09
**Giai đoạn hiện tại:** Giai đoạn 0 — Nền móng repo (đang làm)
**Kế hoạch tổng:** 8 giai đoạn, khoảng 15 tuần (tài liệu "FlowPlan — Quy trình hoàn thiện dự án")

## Đang làm

| Việc | Trạng thái | Ghi chú |
|---|---|---|
| Giai đoạn 0: wrapper, Spotless, CI, CodeQL, Dependabot | Chờ chủ dự án giải nén `flowplan-setup.zip` | 4 file trong `.github/workflows`, `.github/dependabot.yml`, `.mvn/` công cụ AI không được phép ghi |

## Việc tiếp theo (theo thứ tự)

1. Giai đoạn 0: commit wrapper + workflow sau khi chủ dự án giải nén file setup.
2. Giai đoạn 0: Prettier + ESLint cho JS/CSS (đo số lỗi hiện có trước khi bật chặn trong CI).
3. Giai đoạn 0: push lên GitHub để CI chạy lần đầu (cần chủ dự án đồng ý).
4. Giai đoạn 0: chuyển các mục ROADMAP thành GitHub Issue; bật bảo vệ nhánh `main`.
5. Giai đoạn 1: BUG-01 + TEST-01 (test parser trước, rồi sửa mốc ngày).
6. Cập nhật ROADMAP theo kết quả đánh giá 2026-12-09 (hạ SEC-04, thêm lỗi cookie `/me`, thu hồi token,
   lộ thông tin lỗi 500, ảnh base64 trong user, múi giờ server).
7. Sau khi kiến trúc đích được duyệt và giai đoạn 0 xong: bắt đầu ARCH-01 (xem `docs/ROADMAP.md` mục 4b).

## Đang chờ chủ dự án

- Giải nén `flowplan-setup.zip` (ở gốc repo) vào gốc repo rồi xóa file zip; sau đó agent commit `mvnw`, `.mvn/`, `.github/workflows/`, `.github/dependabot.yml`.

- Chọn giấy phép (đề xuất MIT) để thêm file `LICENSE`.
- Quyết định có push các commit local lên GitHub hay chưa.

## Ghi chú cho phiên sau

- Làm việc trên máy chủ dự án qua thư mục `D:\DuAn\FlowPlan`; commit cần quyền xóa file khóa trong `.git`.
- Bộ test chạy ẩn: `./mvnw verify -Dheadless=true` — 15/15 đạt, khoảng 19 giây, Spotless sạch (2026-12-09).
- Công cụ remote không được ghi `.github/workflows/`, `.github/dependabot.yml`, `.mvn/`: chuẩn bị file cho chủ dự án tự đặt vào.
- Chưa push lên GitHub. Nhánh `main` local đi trước `origin/main`.

## Nhật ký (mới nhất ở trên)

| Ngày | Việc đã làm | Commit |
|---|---|---|
| 2026-12-09 | Giai đoạn 0 (phần 1): `.gitattributes`, `.editorconfig`; Spotless + định dạng lại Java; sửa `mvn exec:java`; chuẩn bị CI, CodeQL, Dependabot, Maven Wrapper | `132efdc`, `8643eb5`, `a204c21` |
| 2026-12-09 | Chủ dự án duyệt kiến trúc đích; ADR 0002–0007 chuyển sang Đã chấp nhận | `bdfcba8` |
| 2026-12-09 | Viết thiết kế kiến trúc đích (10 tiêu chí, cấu trúc gói, lộ trình ARCH-01…12) và ADR 0002–0007; thêm mục ARCH vào ROADMAP | `docs: add target architecture design and ADRs 0002-0007` |
| 2026-12-09 | Nhận xét kiến trúc hiện tại (không đổi code); đề xuất đã nằm trong kế hoạch giai đoạn 2 | — |
| 2026-12-09 | Chuyển `ROADMAP.md` vào `docs/`, sửa đường dẫn liên quan; gốc repo chỉ giữ file theo chuẩn GitHub / công cụ | `docs: move ROADMAP into docs/` |
| 2026-12-09 | Dựng bộ tài liệu: CLAUDE.md, CONTRIBUTING.md, CHANGELOG.md, docs/TASKS.md, docs/ARCHITECTURE.md, docs/TESTING.md, ADR 0001, mẫu PR / Issue | `docs: add project documentation set…` |
| 2026-12-09 | Rút gọn bộ test: tách `BaseUiTest`, thêm `-Dheadless` / `-DslowMo` | `6a58bf3` |
| 2026-12-09 | Commit phần code Gõ nhanh, giao diện modal và ROADMAP | `03ded52` |
| 2026-12-09 | Đánh giá dự án và ROADMAP; lập kế hoạch 8 giai đoạn | — |
