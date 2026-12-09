# Changelog

Mọi thay đổi đáng chú ý được ghi ở đây. Định dạng theo [Keep a Changelog](https://keepachangelog.com/vi/1.1.0/),
phiên bản theo [Semantic Versioning](https://semver.org/lang/vi/).

## [Chưa phát hành]

### Thêm
- Giấy phép MIT.
- Bộ tài liệu dự án: `CLAUDE.md`, `CONTRIBUTING.md`, `docs/TASKS.md`, `docs/ARCHITECTURE.md`, `docs/TESTING.md`, ADR, mẫu PR / Issue.
- `docs/ROADMAP.md`: danh sách lỗi, nâng cấp và tính năng.
- Test: tùy chọn `-Dheadless` và `-DslowMo`.
- Spotless (palantir-java-format) kiểm tra định dạng Java trong `mvn verify`.
- Maven Wrapper, `.gitattributes`, `.editorconfig`; CI GitHub Actions, CodeQL, Dependabot.

### Thay đổi
- Sửa `mvn compile exec:java` không chạy được do thiếu Servlet API (scope `provided`) trên classpath.
- Định dạng lại toàn bộ code Java.
- Gõ nhanh tiếng Việt hiểu thêm "giờ", "phút", "từ … đến …", chuẩn hóa Unicode NFC.
- Giao diện modal Gõ nhanh có dropdown chọn bộ lịch.
- Bộ test giao diện dùng chung `BaseUiTest`, ngắn gọn hơn.
