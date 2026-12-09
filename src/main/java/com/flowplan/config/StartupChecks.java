package com.flowplan.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Kiểm tra cấu hình trước khi khởi động server (SEC-01, SEC-09).
 *
 * <p>Khi {@code APP_ENV=production}: bắt buộc có database ({@code DATABASE_URL} hoặc {@code JDBC_DATABASE_URL}), vì ổ
 * đĩa của các gói hosting miễn phí bị xóa mỗi lần deploy hoặc khởi động lại, nên lưu file JSON sẽ mất dữ liệu; và bắt
 * buộc {@code AUTH_SECRET} dài ít nhất 32 ký tự, để khóa ký phiên đăng nhập không bị suy ra từ chuỗi khác. Chạy ở máy
 * (không đặt {@code APP_ENV}) thì không bắt buộc gì.
 */
public final class StartupChecks {

    public static final int MIN_SECRET_LENGTH = 32;

    private StartupChecks() {}

    public static boolean isProduction(Map<String, String> env) {
        String value = env.get("APP_ENV");
        return value != null && "production".equals(value.trim().toLowerCase(Locale.ROOT));
    }

    /** Danh sách lỗi cấu hình; rỗng nghĩa là được phép khởi động. */
    public static List<String> problems(Map<String, String> env) {
        List<String> problems = new ArrayList<>();
        if (!isProduction(env)) {
            return problems;
        }
        if (isBlank(env.get("DATABASE_URL")) && isBlank(env.get("JDBC_DATABASE_URL"))) {
            problems.add("APP_ENV=production cần DATABASE_URL (hoặc JDBC_DATABASE_URL): lưu file JSON trên hosting sẽ"
                    + " mất dữ liệu mỗi lần deploy.");
        }
        String secret = env.get("AUTH_SECRET");
        if (secret == null || secret.trim().length() < MIN_SECRET_LENGTH) {
            problems.add("APP_ENV=production cần AUTH_SECRET dài ít nhất " + MIN_SECRET_LENGTH + " ký tự.");
        }
        return problems;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
