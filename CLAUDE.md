# Hướng dẫn cho AI Agent (Claude Code và các agent khác)

File này được nạp tự động ở đầu mỗi phiên làm việc. Đọc hết trước khi làm bất cứ việc gì.

## 1. Đọc gì trước khi bắt đầu

| Thứ tự | File | Để biết |
|---|---|---|
| 1 | `docs/TASKS.md` | Đang làm gì, việc tiếp theo, phiên trước dừng ở đâu |
| 2 | `CONTRIBUTING.md` | Quy tắc làm việc và quy trình kiểm soát thay đổi |
| 3 | `docs/ROADMAP.md` | Danh sách tổng: lỗi, nâng cấp, tính năng, mức ưu tiên |
| 4 | `docs/ARCHITECTURE.md` | Kiến trúc, các tầng, luồng dữ liệu |
| 5 | `docs/TESTING.md` | Chiến lược kiểm thử, quy tắc bộ test môn học |
| 6 | `docs/adr/` | Các quyết định kiến trúc đã chốt (không tự ý làm ngược) |

## 2. Quy tắc bắt buộc

1. **Cập nhật `docs/TASKS.md` sau mỗi yêu cầu hoàn thành**, chủ động, không hỏi, không đợi nhắc.
   Ghi: việc vừa xong, commit, trạng thái các việc đang mở, việc tiếp theo, ghi chú cho phiên sau.
2. **Commit chỉ đứng tên chủ dự án** (git user đã cấu hình). Không thêm `Co-Authored-By`,
   không ghi tên AI, agent hay người khác trong commit, PR, code hoặc tài liệu.
3. **Không push, không deploy, không xóa dữ liệu** khi chưa được chủ dự án đồng ý rõ ràng.
4. **Mọi thay đổi (thêm / sửa / xóa chức năng) theo quy trình trong `CONTRIBUTING.md`**:
   phân loại, phân tích ảnh hưởng, test, cập nhật tài liệu.
5. **Bộ test môn Kiểm thử nâng cao** (`GridTest`, `ScheduleTest`, `StudioTest`): mỗi file giữ đúng
   4 test giao diện + 1 unit test (tên kết thúc bằng `Unit`), giữ mã TC trong `description`.
   Test bổ sung cho dự án viết ở file / package khác.
6. **Không commit file local hoặc rác**: `target/`, `data/`, `.idea/`, `.smarttomcat/`, `*.log`, file bí mật.
7. Trả lời và viết tài liệu bằng **tiếng Việt**; tên biến, hàm, commit message bằng tiếng Anh.

## 3. Lệnh hay dùng

```bash
./mvnw compile exec:java              # chạy server tại http://localhost:8080 (Windows: mvnw.cmd)
./mvnw test                           # chạy test, mở Chrome thật, chậm để trình diễn
./mvnw test -Dheadless=true           # chạy test ẩn, nhanh
./mvnw verify -Dheadless=true         # như CI: test + kiểm tra định dạng (Spotless)
./mvnw spotless:apply                 # tự định dạng code Java trước khi commit
./mvnw test -Dtest=ScheduleTest       # chạy một file test
npm ci                                # cài ESLint + Prettier (lần đầu)
npm run dev                           # dev server Vite :5173 (chạy kèm backend :8080), tải lại tức thì
npm run build                         # build giao diện ra target/webapp (Maven tự làm ở generate-resources)
npm test                              # unit test JS (Vitest), Maven cũng chạy ở pha test
npm run lint                          # ESLint cho JS frontend (kể cả ranh giới import app/features/shared)
npm run format                        # Prettier định dạng JS/CSS trước khi commit
```

## 4. Khi kết thúc một yêu cầu

- [ ] Test liên quan đã chạy và xanh (ghi rõ nếu chưa chạy được và lý do)
- [ ] Tài liệu bị ảnh hưởng đã cập nhật (README, ARCHITECTURE, ROADMAP, CHANGELOG)
- [ ] `docs/TASKS.md` đã cập nhật
- [ ] Commit theo Conventional Commits, đứng tên chủ dự án
