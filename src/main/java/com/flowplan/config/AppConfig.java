package com.flowplan.config;

import com.flowplan.shared.time.UserTime;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cấu hình của ứng dụng, đọc một lần từ biến môi trường lúc khởi động (ARCH-01).
 *
 * <p>Đây là nơi duy nhất đọc biến môi trường. Giá trị sai hoặc thiếu (theo chế độ chạy) làm {@link #fromEnv} ném
 * {@link InvalidConfigException} liệt kê đủ mọi lỗi, để server dừng ngay thay vì chạy sai.
 *
 * @param production {@code APP_ENV=production}: bắt buộc database và {@code AUTH_SECRET} ≥ 32 ký tự (SEC-01, SEC-09)
 * @param port {@code PORT}, mặc định 8080
 * @param dataDir {@code FLOWPLAN_DATA_DIR}, mặc định {@code <thư mục làm việc>/data}
 * @param authRequired {@code AUTH_REQUIRED}, mặc định {@code true}
 * @param databaseUrl {@code DATABASE_URL} hoặc {@code JDBC_DATABASE_URL}; {@code null} thì lưu file JSON
 * @param dbUser {@code DB_USER}
 * @param dbPassword {@code DB_PASSWORD}
 * @param authSecret {@code AUTH_SECRET}; {@code null} thì sinh và lưu vào {@code data/.auth-secret}
 * @param zone {@code APP_TIMEZONE}, mặc định {@code Asia/Ho_Chi_Minh} (BUG-05)
 */
public record AppConfig(
        boolean production,
        int port,
        Path dataDir,
        boolean authRequired,
        String databaseUrl,
        String dbUser,
        String dbPassword,
        String authSecret,
        ZoneId zone) {

    public static final int DEFAULT_PORT = 8080;
    public static final int MIN_PRODUCTION_SECRET_LENGTH = 32;
    public static final ZoneId DEFAULT_ZONE = UserTime.DEFAULT_ZONE;

    /** Cấu hình mặc định để chạy ở máy hoặc trong test, không đọc biến môi trường. */
    public static AppConfig local(Path dataDir) {
        return new AppConfig(false, DEFAULT_PORT, dataDir, true, null, null, null, null, DEFAULT_ZONE);
    }

    public static AppConfig fromEnv(Map<String, String> env, Path workDir) {
        List<String> problems = new ArrayList<>();

        boolean production = "production".equals(lower(value(env, "APP_ENV")));

        int port = DEFAULT_PORT;
        String rawPort = value(env, "PORT");
        if (rawPort != null) {
            try {
                port = Integer.parseInt(rawPort);
                if (port < 0 || port > 65_535) {
                    problems.add("PORT phải trong khoảng 0–65535, đang là " + rawPort + ".");
                }
            } catch (NumberFormatException ex) {
                problems.add("PORT phải là số, đang là \"" + rawPort + "\".");
            }
        }

        String rawDataDir = value(env, "FLOWPLAN_DATA_DIR");
        Path dataDir = rawDataDir != null ? Path.of(rawDataDir) : workDir.resolve("data");

        String rawAuth = value(env, "AUTH_REQUIRED");
        boolean authRequired = rawAuth == null || !"false".equals(lower(rawAuth));

        String databaseUrl = value(env, "DATABASE_URL");
        if (databaseUrl == null) {
            databaseUrl = value(env, "JDBC_DATABASE_URL");
        }

        String authSecret = value(env, "AUTH_SECRET");

        ZoneId zone = DEFAULT_ZONE;
        String rawZone = value(env, "APP_TIMEZONE");
        if (rawZone != null) {
            try {
                zone = ZoneId.of(rawZone);
            } catch (DateTimeException ex) {
                problems.add("APP_TIMEZONE không phải múi giờ hợp lệ: \"" + rawZone + "\" (vd Asia/Ho_Chi_Minh).");
            }
        }

        // Logback đọc LOG_FORMAT trực tiếp (logback.xml); ở đây chỉ kiểm tra để giá trị sai không làm mất log.
        String logFormat = value(env, "LOG_FORMAT");
        if (logFormat != null && !"text".equals(logFormat) && !"json".equals(logFormat)) {
            problems.add("LOG_FORMAT chỉ nhận text hoặc json, đang là \"" + logFormat + "\".");
        }

        if (production) {
            if (databaseUrl == null) {
                problems.add("APP_ENV=production cần DATABASE_URL (hoặc JDBC_DATABASE_URL): lưu file JSON trên hosting"
                        + " sẽ mất dữ liệu mỗi lần deploy.");
            }
            if (authSecret == null || authSecret.length() < MIN_PRODUCTION_SECRET_LENGTH) {
                problems.add(
                        "APP_ENV=production cần AUTH_SECRET dài ít nhất " + MIN_PRODUCTION_SECRET_LENGTH + " ký tự.");
            }
        }

        if (!problems.isEmpty()) {
            throw new InvalidConfigException(problems);
        }
        return new AppConfig(
                production,
                port,
                dataDir,
                authRequired,
                databaseUrl,
                value(env, "DB_USER"),
                value(env, "DB_PASSWORD"),
                authSecret,
                zone);
    }

    /** Chế độ lưu trữ cho log khởi động, không lộ chuỗi kết nối. */
    public String storageLabel() {
        return databaseUrl == null ? "json (" + dataDir + ")" : "database";
    }

    @Override
    public String toString() {
        // Không in mật khẩu, khóa ký hay chuỗi kết nối (có thể chứa mật khẩu).
        return "AppConfig[production=" + production + ", port=" + port + ", dataDir=" + dataDir + ", authRequired="
                + authRequired + ", storage=" + (databaseUrl == null ? "json" : "database") + ", zone=" + zone + "]";
    }

    private static String value(Map<String, String> env, String key) {
        String v = env.get(key);
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String lower(String v) {
        return v == null ? null : v.toLowerCase(Locale.ROOT);
    }
}
