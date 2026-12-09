# Quy tắc làm việc

Áp dụng cho mọi thay đổi trong repo, kể cả khi chỉ có một người phát triển.

## 1. Luồng Git (GitHub Flow)

- `main` luôn build được và chạy được. Không commit thẳng lên `main` khi đã bật bảo vệ nhánh.
- Mỗi việc một nhánh: `<loại>/<mã>-<mô-tả-ngắn>`, ví dụ `fix/BUG-01-weekday-anchor`.
- Commit theo [Conventional Commits](https://www.conventionalcommits.org/):
  `<loại>(<phạm vi>): <mô tả>`. Loại: `feat`, `fix`, `refactor`, `test`, `docs`, `chore`, `ci`, `perf`, `style`.
- Commit chỉ đứng tên chủ dự án. Không `Co-Authored-By`.
- Merge bằng squash, xóa nhánh sau khi merge. Phiên bản theo SemVer, gắn tag `vX.Y.Z`.

## 2. Phân loại thay đổi

| Mức | Ví dụ | Bắt buộc |
|---|---|---|
| Nhỏ | Sửa chữ, CSS cục bộ, lỗi trong một hàm | Issue + PR |
| Vừa | Đổi hành vi một chức năng, thêm màn hình hoặc endpoint | + phân tích ảnh hưởng, kế hoạch test |
| Lớn | Đổi API / dữ liệu / kiến trúc, thêm thư viện, xóa chức năng | + bản thiết kế `docs/design/`, ADR |

## 3. Trước khi thêm, sửa hoặc xóa chức năng

1. **Tạo Issue**: lý do, phạm vi (làm gì / không làm gì), tiêu chí chấp nhận "Khi … thì …".
2. **Phân loại** theo bảng trên.
3. **Phân tích ảnh hưởng** theo ma trận ở mục 6; ghi danh sách file, endpoint, màn hình, test bị ảnh hưởng.
4. **Thiết kế trước**: hợp đồng API, migration dữ liệu, phác giao diện nếu đụng UI.
5. **Chốt mốc chuẩn**: chạy toàn bộ test (phải xanh), chụp ảnh các màn hình sẽ đổi, liệt kê test cần viết / sửa / giữ nguyên.

Lưu ý riêng:

- **Thêm**: tính năng làm qua nhiều PR thì bật tắt bằng cờ (feature flag), mặc định tắt trên production.
- **Sửa**: giữ tương thích ngược (API cũ chạy, dữ liệu cũ đọc được); bắt buộc phá vỡ thì tăng version API.
- **Xóa**: 3 bước: (1) đánh dấu ngừng hỗ trợ, ẩn khỏi giao diện; (2) chuyển / dọn dữ liệu;
  (3) bản phát hành sau mới xóa code, test, tài liệu. Endpoint đã xóa trả `410 Gone`.

## 4. Trong khi làm

- Mỗi commit một bước nhỏ và build được.
- Sửa lỗi: viết test tái hiện lỗi trước (đỏ), sửa xong (xanh).
- Chỉ đổi đúng phạm vi của Issue. Thấy việc khác thì mở Issue mới.
- Phạm vi phình ra: dừng, cập nhật Issue và phân tích ảnh hưởng rồi mới làm tiếp.

## 5. Sau khi thêm, sửa hoặc xóa chức năng

1. Tự kiểm tra: `mvn verify` xanh, lint sạch, thử tay luồng vừa đổi và các luồng chính.
2. Hồi quy: test cũ phải xanh mà không sửa assertion; test cũ nào phải sửa thì ghi lý do vào PR.
3. Giao diện: ảnh trước / sau ở 1440px, 768px, 375px, nền sáng và tối; thử bằng bàn phím.
4. Mở PR theo mẫu, điền đủ checklist ảnh hưởng; để vài giờ rồi tự đọc lại diff.
5. CI xanh mới merge.
6. Cập nhật tài liệu trong cùng PR: README, `docs/ARCHITECTURE.md`, OpenAPI, ADR, `CHANGELOG.md`, `docs/ROADMAP.md`, `docs/TASKS.md`.
7. Phát hành: staging + smoke test (health, đăng nhập, tạo sự kiện) rồi mới gắn tag lên production.
8. Theo dõi 24–48 giờ; lỗi nghiêm trọng thì deploy lại tag trước. Migration DB phải có script đảo ngược.
9. Đóng Issue, ghi `CHANGELOG.md`.

## 6. Ma trận ảnh hưởng

| Khu vực | Câu hỏi | Cách kiểm tra |
|---|---|---|
| Code | Lớp, hàm, module nào gọi tới phần bị đổi? | Find Usages, `grep` |
| Kiến trúc | Có phá phân tầng servlet → service → repository? Thêm thư viện / dịch vụ ngoài? | So với `docs/ARCHITECTURE.md`; viết ADR |
| API | Endpoint, tham số, mã lỗi có đổi? | Test tích hợp API |
| Dữ liệu | Cấu trúc JSON / bảng có đổi? Dữ liệu cũ còn đọc được? | Migration + test trên bản sao dữ liệu |
| Chức năng khác | Chức năng nào dùng chung code / dữ liệu này? | Toàn bộ test hồi quy, thử tay |
| UI/UX | Bố cục, chữ, màu, hiệu ứng, mobile, nền tối? | Ảnh trước / sau |
| Khả năng truy cập | Còn dùng được bằng bàn phím, trình đọc màn hình? | axe, phím Tab / Esc |
| Bảo mật | Đầu vào mới, quyền truy cập, dữ liệu nhạy cảm? | Escape, phân quyền theo user |
| Hiệu năng | Thêm truy vấn, vòng lặp lớn, file tải về lớn? | Lighthouse, đo thời gian API |
| Tài liệu và test môn học | Tài liệu cần sửa? Bộ test môn học còn đúng 4 + 1 mỗi file? | Đọc lại, `mvn test` |

## 7. Definition of Done

- [ ] Format và lint sạch, không có cảnh báo mới
- [ ] Có test cho phần mới, hoặc test hồi quy cho lỗi vừa sửa
- [ ] `mvn verify` xanh trên CI
- [ ] Đã tự review diff trong PR
- [ ] Tài liệu và `docs/TASKS.md` đã cập nhật
- [ ] Đã thử tay trên trình duyệt (desktop và điện thoại nếu đụng UI)
