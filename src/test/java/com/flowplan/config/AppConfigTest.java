package com.flowplan.config;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import java.nio.file.Path;
import java.time.ZoneId;
import java.util.Map;
import org.testng.annotations.Test;

/** Unit test ARCH-01: mọi biến môi trường đọc ở một chỗ, sai thì dừng ngay với đủ lỗi (gồm SEC-01, SEC-09). */
public class AppConfigTest {

    private static final Path WORK_DIR = Path.of("/srv/flowplan");
    private static final String SECRET_32 = "0123456789abcdef0123456789abcdef";

    private static AppConfig load(Map<String, String> env) {
        return AppConfig.fromEnv(env, WORK_DIR);
    }

    @Test(description = "Không đặt biến nào: giá trị mặc định cho chạy ở máy")
    public void defaultsForLocalRun() {
        AppConfig c = load(Map.of());
        assertFalse(c.production());
        assertEquals(c.port(), 8080);
        assertEquals(c.dataDir(), WORK_DIR.resolve("data"));
        assertTrue(c.authRequired());
        assertNull(c.databaseUrl());
        assertNull(c.authSecret());
        assertEquals(c.zone(), ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @Test(description = "Đọc đúng các biến được đặt")
    public void readsEnvironment() {
        AppConfig c = load(Map.of(
                "PORT", "9090",
                "FLOWPLAN_DATA_DIR", "/var/fp",
                "AUTH_REQUIRED", "false",
                "JDBC_DATABASE_URL", "jdbc:postgresql://db/fp",
                "DB_USER", "fp",
                "APP_TIMEZONE", "Europe/Paris"));
        assertEquals(c.port(), 9090);
        assertEquals(c.dataDir(), Path.of("/var/fp"));
        assertFalse(c.authRequired());
        assertEquals(c.databaseUrl(), "jdbc:postgresql://db/fp");
        assertEquals(c.dbUser(), "fp");
        assertEquals(c.zone(), ZoneId.of("Europe/Paris"));
    }

    @Test(description = "Giá trị sai (cổng, múi giờ, định dạng log) báo lỗi ngay, liệt kê đủ mọi lỗi")
    public void invalidValuesFailFastWithAllProblems() {
        InvalidConfigException ex = expectThrows(
                InvalidConfigException.class,
                () -> load(Map.of("PORT", "abc", "APP_TIMEZONE", "Not/AZone", "LOG_FORMAT", "xml")));
        assertEquals(ex.problems().size(), 3, ex.getMessage());
        assertTrue(ex.getMessage().contains("PORT"));
        assertTrue(ex.getMessage().contains("APP_TIMEZONE"));
        assertTrue(ex.getMessage().contains("LOG_FORMAT"));
    }

    @Test(description = "SEC-01 + SEC-09: production thiếu database và AUTH_SECRET thì báo cả hai lỗi")
    public void productionRequiresDatabaseAndSecret() {
        InvalidConfigException ex =
                expectThrows(InvalidConfigException.class, () -> load(Map.of("APP_ENV", "production")));
        assertEquals(ex.problems().size(), 2, ex.getMessage());
        assertTrue(ex.getMessage().contains("DATABASE_URL"));
        assertTrue(ex.getMessage().contains("AUTH_SECRET"));
    }

    @Test(description = "SEC-09: production với AUTH_SECRET quá ngắn bị từ chối")
    public void productionRejectsShortSecret() {
        expectThrows(
                InvalidConfigException.class,
                () -> load(Map.of("APP_ENV", "production", "DATABASE_URL", "postgres://x", "AUTH_SECRET", "short")));
    }

    @Test(description = "Production đủ cấu hình thì khởi động được")
    public void productionFullyConfigured() {
        AppConfig c = load(Map.of("APP_ENV", "PRODUCTION", "DATABASE_URL", "postgres://x", "AUTH_SECRET", SECRET_32));
        assertTrue(c.production());
        assertEquals(c.authSecret(), SECRET_32);
    }

    @Test(description = "toString không lộ khóa ký, mật khẩu, chuỗi kết nối")
    public void toStringHidesSecrets() {
        AppConfig c = load(
                Map.of("DATABASE_URL", "postgres://u:pw@db/fp", "DB_PASSWORD", "pw-123", "AUTH_SECRET", SECRET_32));
        assertFalse(c.toString().contains("pw"), c.toString());
        assertFalse(c.toString().contains(SECRET_32));
    }
}
