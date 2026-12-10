package com.flowplan.shared.http;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Phản hồi lỗi theo RFC 9457 ({@code application/problem+json}), dùng cho mọi lỗi của API (ARCH-04).
 *
 * <p>{@code detail} là câu tiếng Việt cho người dùng, không chứa chi tiết nội bộ. {@code requestId} trùng header
 * {@code X-Request-Id} và MDC trong log, để tra lỗi người dùng báo. {@code field} là trường dữ liệu bị lỗi (nếu có).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProblemDetail(
        String type, String title, int status, String detail, String instance, String requestId, String field) {

    public static final String MEDIA_TYPE = "application/problem+json";

    public static ProblemDetail of(int status, String detail, String instance, String requestId, String field) {
        return new ProblemDetail("about:blank", titleFor(status), status, detail, instance, requestId, field);
    }

    static String titleFor(int status) {
        return switch (status) {
            case 400 -> "Yêu cầu không hợp lệ";
            case 401 -> "Chưa đăng nhập";
            case 403 -> "Không có quyền";
            case 404 -> "Không tìm thấy";
            case 405 -> "Phương thức không được hỗ trợ";
            case 409 -> "Xung đột dữ liệu";
            case 429 -> "Quá nhiều yêu cầu";
            default -> status >= 500 ? "Lỗi máy chủ" : "Lỗi yêu cầu";
        };
    }
}
