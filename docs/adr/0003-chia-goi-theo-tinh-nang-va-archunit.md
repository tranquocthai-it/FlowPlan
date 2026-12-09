# ADR 0003: Chia gói theo tính năng, phân tầng bên trong, kiểm tra bằng ArchUnit

- **Ngày:** 2026-12-09
- **Trạng thái:** Đã chấp nhận (2026-12-09)

## Bối cảnh
Code chia theo tầng kỹ thuật (`servlet/`, `service/`, `repository/`). Khi thêm tính năng, phải sửa rải rác
nhiều gói; `SmartSchedulerService` gánh nhiều việc (parser, thống kê, khung giờ). Luật phân tầng chỉ nằm trên giấy.

## Các lựa chọn
1. Giữ chia theo tầng.
2. Chia theo tính năng (`auth`, `schedule`, `assistant`), mỗi tính năng có `web / application / domain / infrastructure`.

## Quyết định
Chọn 2, kèm ArchUnit trong bộ test để luật phụ thuộc được máy kiểm tra:
`web → application → domain`, `infrastructure → domain`, `domain` chỉ dùng JDK, không phụ thuộc vòng giữa tính năng.

## Hệ quả
- Thay đổi một tính năng gói gọn trong một thư mục.
- Thêm một bước chuyển gói lớn (ARCH-06); cần làm khi đã có test API bảo vệ.
